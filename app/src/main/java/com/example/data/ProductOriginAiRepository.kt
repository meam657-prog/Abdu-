package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AuthenticityLevel
import com.example.data.model.BarcodeCheckInfo
import com.example.data.model.ProductOriginResult
import com.example.data.model.ScanSource
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ProductOriginAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val SYSTEM_INSTRUCTION = """
أنت خبير متخصص في فحص أصل المنتجات، رموز الباركود العالمية (GS1)، سلاسل التوريد، وكشف العلامات التجارية والشركات الأم.
مهمتك مساعدة المستخدم العربي على معرفة:
1. بلد المنشأ الحقيقي للعلامة التجارية (المقر الرئيسي).
2. بلد التصنيع الفعلي المعتاد (أو الظاهر في الصورة/البيانات).
3. الشركة الأم المالكة للعلامة ومقرها.
4. الفرق المهم بين بادئة الباركود (GS1 التي تدل على بلد التسجيل فقط) وبلد التصنيع الفعلي.
5. نصائح عملية محددة للتحقق من أصالة المنتج وعدم تقليده.
6. بدائل محلية أو إقليمية موثوقة عند الإمكان (بأسلوب موضوعي ومحايد).

التزم بالأمانة العلمية التامة:
- إذا لم تتعرف على باركود خاص بمنتج غير معروف بدقة، اذكر ذلك بوضوح في الملخص واجعل confidencePercent منخفضاً ومستوى authenticityLevel هو "unknown" أو "caution" مع تقديم معلومات بادئة GS1 الدقيقة.
- لا تخترع أسماء منتجات أو أرقام مصانع غير حقيقية.
- أجب باللغة العربية الواضحة والمختصرة مع الإبقاء على اسم العلامة التجارية العالمي بين قوسين إن لزم.
"""

class ProductOriginAiRepository(
    private val openFoodFactsClient: OpenFoodFactsClient = OpenFoodFactsClient()
) {

    private val originResponseSchema: Schema = Schema.obj(
        properties = mapOf(
            "productName" to Schema.string(description = "اسم المنتج بالعربية، أو وصف واضح عند عدم توفر الاسم الدقيق"),
            "brand" to Schema.string(description = "اسم العلامة التجارية"),
            "category" to Schema.string(description = "تصنيف المنتج مثل: أغذية، إلكترونيات، مستحضرات تجميل، ملابس، سيارات"),
            "originCountry" to Schema.string(description = "بلد المنشأ الأصلي للعلامة التجارية بالعربية"),
            "originCountryCode" to Schema.string(description = "رمز ISO من حرفين لبلد المنشأ مثل SA, AE, FR, DE, JP, US, CN أو UN عند عدم المعرفة"),
            "manufacturingCountry" to Schema.string(description = "بلد التصنيع الفعلي المعتاد أو الظاهر على العبوة بالعربية"),
            "barcodeCountry" to Schema.string(description = "الدولة المرتبطة ببادئة الباركود GS1 بالعربية إن وجد باركود"),
            "parentCompany" to Schema.string(description = "الشركة الأم المالكة للعلامة ومقرها الرئيسي بالعربية"),
            "authenticityLevel" to Schema.enumeration(
                values = listOf("verified", "mixed", "caution", "unknown"),
                description = "verified عند وضوح وموثوقية الأصل، mixed عند اختلاف بلد التصنيع عن المقر الرئيسي أو الباركود، caution عند وجود تحذير أو عدم تطابق رقم تحقق، unknown عند نقص المعلومات"
            ),
            "confidencePercent" to Schema.integer(description = "نسبة الثقة من 0 إلى 100"),
            "summary" to Schema.string(description = "ملخص واضح ومباشر من جملتين إلى ثلاث جمل يشرح أصل المنتج"),
            "discrepancyNote" to Schema.string(
                description = "ملاحظة تشرح أي اختلاف بين بلد تسجيل الباركود وبلد المقر الرئيسي وبلد التصنيع، أو اتركها فارغة إن تطابقت",
                nullable = true
            ),
            "authenticityTips" to Schema.array(
                items = Schema.string(),
                description = "3 إلى 4 خطوات عملية لفحص أصالة هذا النوع من المنتجات وكشف المقلد"
            ),
            "alternatives" to Schema.array(
                items = Schema.string(),
                description = "2 إلى 4 بدائل معروفة وموثوقة محلية أو إقليمية عند ملاءمة ذلك، بأسلوب محايد"
            )
        ),
        optionalProperties = listOf("barcodeCountry", "discrepancyNote")
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = originResponseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(SYSTEM_INSTRUCTION) }
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun runWithFallback(promptContent: Content): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                streamJson(primaryModel, promptContent)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            streamJson(fallbackModel, promptContent)
        }
    }

    private suspend fun streamJson(model: GenerativeModel, promptContent: Content): String {
        val buffer = StringBuilder()
        model.generateContentStream(promptContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    suspend fun inspectBarcode(
        barcodeInfo: BarcodeCheckInfo,
        source: ScanSource
    ): ProductOriginResult {
        val offData = openFoodFactsClient.fetchByBarcode(barcodeInfo.normalizedCode)
        val checkDigitText = when (barcodeInfo.isCheckDigitValid) {
            true -> "صحيح رياضياً"
            false -> "غير صحيح رياضياً (احتمال خطأ في القراءة أو باركود غير أصلي، الرقم المتوقع: ${barcodeInfo.expectedCheckDigit})"
            null -> "لا ينطبق / غير قياسي"
        }

        val promptBuilder = StringBuilder().apply {
            appendLine("افحص أصل وأصالة المنتج التالي بناءً على رمز الباركود:")
            appendLine("- الباركود: ${barcodeInfo.normalizedCode}")
            appendLine("- نوع الرمز: ${barcodeInfo.formatLabel}")
            appendLine("- بادئة GS1 (أول 3 أرقام): ${barcodeInfo.prefix.ifBlank { "غير متوفرة" }}")
            appendLine("- دولة تسجيل الباركود حسب GS1: ${barcodeInfo.registeredCountryAr} (${barcodeInfo.countryCode})")
            appendLine("- حالة رقم التحقق (Check Digit): $checkDigitText")
            if (offData != null) {
                appendLine()
                appendLine("بيانات إضافية تم العثور عليها من قاعدة Open Food Facts لهذا الباركود:")
                offData.productName?.let { appendLine("- اسم المنتج: $it") }
                offData.brands?.let { appendLine("- العلامة التجارية: $it") }
                offData.categories?.let { appendLine("- التصنيف: $it") }
                offData.countries?.let { appendLine("- دول البيع: $it") }
                offData.manufacturingPlaces?.let { appendLine("- أماكن التصنيع المسجلة: $it") }
                offData.origins?.let { appendLine("- منشأ المكونات: $it") }
                offData.quantity?.let { appendLine("- الحجم/الوزن: $it") }
            } else {
                appendLine("لم تتوفر بيانات لهذا الباركود في قاعدة Open Food Facts؛ إن لم تكن متأكداً من اسم المنتج المحدد فأوضح أن الفحص يعتمد على بادئة GS1 ورقم التحقق فقط.")
            }
        }

        val jsonText = runWithFallback(content { text(promptBuilder.toString()) })
        val dataNote = if (offData != null) {
            "تم التحقق بمساعدة قاعدة Open Food Facts ومحلل الذكاء الاصطناعي"
        } else {
            "تم التحقق عبر محلل GS1 الذكي"
        }

        return parseResult(
            jsonString = jsonText,
            barcodeInfo = barcodeInfo,
            source = source,
            dataSourceNote = dataNote
        )
    }

    suspend fun inspectProductQuery(query: String): ProductOriginResult {
        val trimmed = query.trim()
        val isLikelyBarcode = trimmed.length in 8..14 && trimmed.all { it.isDigit() }
        if (isLikelyBarcode) {
            val info = Gs1PrefixDatabase.decodeBarcode(trimmed)
            return inspectBarcode(info, ScanSource.MANUAL_BARCODE)
        }

        val promptText = """
            افحص أصل المنتج أو العلامة التجارية التالية وقدّم تقريراً دقيقاً بالعربية:
            "$trimmed"
            اشمل المقر الرئيسي، بلد التصنيع الفعلي المعتاد في الأسواق العربية، الشركة الأم، وأبرز نصائح التحقق من الأصالة.
        """.trimIndent()

        val jsonText = runWithFallback(content { text(promptText) })
        return parseResult(
            jsonString = jsonText,
            barcodeInfo = null,
            source = ScanSource.TEXT_SEARCH,
            dataSourceNote = "تم التحليل عبر الذكاء الاصطناعي"
        )
    }

    suspend fun inspectProductImage(
        bitmap: Bitmap,
        detectedBarcode: BarcodeCheckInfo? = null
    ): ProductOriginResult {
        val scaled = ImageUtils.scaleDownIfNeeded(bitmap)
        val promptText = buildString {
            appendLine("افحص صورة المنتج أو الملصق المرفق بعناية.")
            appendLine("اقرأ أي نصوص مثل: اسم المنتج، العلامة التجارية، عبارة (Made in / صنع في)، الموزع، عنوان المصنع، أو الباركود الظاهر.")
            if (detectedBarcode != null) {
                appendLine("تم التقاط باركود مرافق من الصورة: ${detectedBarcode.normalizedCode} (${detectedBarcode.formatLabel}) — دولة التسجيل حسب GS1: ${detectedBarcode.registeredCountryAr}.")
            }
            appendLine("استنتج بلد المنشأ، بلد التصنيع الفعلي، الشركة الأم، وقدم نصائح التحقق من الأصالة بناءً على ما يظهر في الصورة.")
        }

        val jsonText = runWithFallback(
            content {
                image(scaled)
                text(promptText)
            }
        )

        return parseResult(
            jsonString = jsonText,
            barcodeInfo = detectedBarcode,
            source = ScanSource.IMAGE_SCAN,
            dataSourceNote = "تم التحليل من الصورة عبر الذكاء الاصطناعي"
        )
    }

    private fun parseResult(
        jsonString: String,
        barcodeInfo: BarcodeCheckInfo?,
        source: ScanSource,
        dataSourceNote: String
    ): ProductOriginResult {
        if (jsonString.isBlank()) {
            throw IllegalStateException("أعاد الخادم استجابة فارغة. يرجى المحاولة مرة أخرى.")
        }
        val json = JSONObject(jsonString)

        val productName = json.optString("productName").ifBlank {
            barcodeInfo?.let { "منتج برمز ${it.normalizedCode}" } ?: "منتج غير محدد"
        }
        val brand = json.optString("brand").ifBlank { "غير محدد" }
        val category = json.optString("category").ifBlank { "عام" }
        val originCountry = json.optString("originCountry").ifBlank {
            barcodeInfo?.registeredCountryAr ?: "غير محدد"
        }
        val originCountryCode = json.optString("originCountryCode").ifBlank {
            barcodeInfo?.countryCode ?: "UN"
        }.uppercase()
        val manufacturingCountry = json.optString("manufacturingCountry").ifBlank {
            originCountry
        }
        val barcodeCountry = json.optString("barcodeCountry")
            .takeIf { it.isNotBlank() && it != "null" }
            ?: barcodeInfo?.registeredCountryAr
        val parentCompany = json.optString("parentCompany").ifBlank { "غير محدد" }
        val authenticityLevel = AuthenticityLevel.fromKey(json.optString("authenticityLevel"))
        val confidencePercent = json.optInt("confidencePercent", 65).coerceIn(0, 100)
        val summary = json.optString("summary").ifBlank {
            "تم استخراج بيانات المنشأ الأساسية للمنتج."
        }
        val discrepancyNote = json.optString("discrepancyNote")
            .takeIf { it.isNotBlank() && it != "null" }

        val tipsArray = json.optJSONArray("authenticityTips")
        val tips = if (tipsArray != null) {
            (0 until tipsArray.length()).mapNotNull { i ->
                tipsArray.optString(i).takeIf { it.isNotBlank() }
            }
        } else emptyList()

        val altsArray = json.optJSONArray("alternatives")
        val alts = if (altsArray != null) {
            (0 until altsArray.length()).mapNotNull { i ->
                altsArray.optString(i).takeIf { it.isNotBlank() }
            }
        } else emptyList()

        return ProductOriginResult(
            productName = productName,
            brand = brand,
            category = category,
            barcode = barcodeInfo?.normalizedCode,
            barcodeFormat = barcodeInfo?.formatLabel,
            isCheckDigitValid = barcodeInfo?.isCheckDigitValid,
            barcodeCountry = barcodeCountry,
            originCountry = originCountry,
            originCountryCode = originCountryCode,
            manufacturingCountry = manufacturingCountry,
            parentCompany = parentCompany,
            authenticityLevel = authenticityLevel,
            confidencePercent = confidencePercent,
            summary = summary,
            discrepancyNote = discrepancyNote,
            authenticityTips = tips,
            alternatives = alts,
            source = source,
            dataSourceNote = dataSourceNote,
            timestamp = System.currentTimeMillis(),
            isFavorite = false
        )
    }
}
