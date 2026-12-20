package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ProductOriginResult
import com.example.data.model.ProductReview
import com.example.data.model.ReviewVerdict
import com.example.data.model.buildProductKey
import com.example.ui.components.AddReviewBottomSheet
import com.example.ui.components.AuthenticityBadge
import com.example.ui.components.BarcodeLtrText
import com.example.ui.components.GlassGoogleSignInCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.OriginFlagMedallion
import com.example.ui.components.StarRatingDisplay
import com.example.ui.theme.LocalStatusColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
    product: ProductOriginResult,
    isSignedIn: Boolean,
    currentUserId: String?,
    productReviews: List<ProductReview>,
    isSubmittingReview: Boolean,
    onAuthSuccess: () -> Unit,
    onSubmitReview: (
        productKey: String,
        productName: String,
        brand: String?,
        barcode: String?,
        rating: Int,
        verdict: ReviewVerdict,
        comment: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteReview: (String) -> Unit,
    onBack: () -> Unit,
    onToggleFavorite: (ProductOriginResult) -> Unit,
    onScanAnother: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val checkedTips = remember(product.id, product.productName) { mutableStateMapOf<Int, Boolean>() }
    var showReviewSheet by remember { mutableStateOf(false) }
    val productKey = remember(product.barcode, product.productName) {
        buildProductKey(product.barcode, product.productName)
    }

    if (showReviewSheet) {
        AddReviewBottomSheet(
            initialProductName = product.productName,
            initialBrand = product.brand,
            initialBarcode = product.barcode.orEmpty(),
            lockProductInfo = true,
            isSubmitting = isSubmittingReview,
            onDismiss = { showReviewSheet = false },
            onSubmit = { name, brand, barcode, rating, verdict, comment ->
                onSubmitReview(
                    productKey,
                    name.ifBlank { product.productName },
                    brand.ifBlank { product.brand },
                    barcode.ifBlank { product.barcode },
                    rating,
                    verdict,
                    comment
                ) { showReviewSheet = false }
            }
        )
    }
    val animatedConfidence by animateFloatAsState(
        targetValue = (product.confidencePercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "confidence_bar"
    )

    val shareReport = {
        val shareText = buildString {
            appendLine("تقرير فحص أصل المنتج:")
            appendLine("المنتج: ${product.productName}")
            appendLine("العلامة التجارية: ${product.brand}")
            appendLine("بلد المنشأ (المقر): ${product.originCountry}")
            appendLine("بلد التصنيع: ${product.manufacturingCountry}")
            if (!product.barcode.isNullOrBlank()) {
                appendLine("الباركود: ${product.barcode}")
                product.barcodeCountry?.let { appendLine("بلد تسجيل الباركود (GS1): $it") }
            }
            appendLine("الشركة الأم: ${product.parentCompany}")
            appendLine("التقييم: ${product.authenticityLevel.labelAr} (${product.confidencePercent}%)")
            appendLine()
            appendLine(product.summary)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة تقرير أصل المنتج"))
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "رجوع"
                        )
                    }
                    Text(
                        text = "تقرير أصل المنتج",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = shareReport,
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "مشاركة التقرير",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onToggleFavorite(product) },
                        modifier = Modifier.testTag("detail_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (product.isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (product.isFavorite) "إزالة من المفضلة" else "حفظ في المفضلة",
                            tint = if (product.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Origin Header Card
                item {
                    GlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OriginFlagMedallion(
                                    countryCode = product.originCountryCode,
                                    size = 62.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.productName,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${product.brand} • ${product.category}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AuthenticityBadge(level = product.authenticityLevel)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = product.source.labelAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Confidence Gauge
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "درجة وضوح وموثوقية البيانات",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${product.confidencePercent}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { animatedConfidence },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.primaryContainer,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }

                // Supply Chain Origin Breakdown
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "سلسلة المنشأ والملكية",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        OriginInfoRow(
                            icon = Icons.Filled.Flag,
                            label = "بلد المنشأ الأصلي (المقر)",
                            value = product.originCountry
                        )
                        OriginInfoRow(
                            icon = Icons.Filled.Factory,
                            label = "بلد التصنيع الفعلي المعتاد",
                            value = product.manufacturingCountry
                        )
                        OriginInfoRow(
                            icon = Icons.Filled.Business,
                            label = "الشركة الأم المالكة",
                            value = product.parentCompany
                        )
                        if (!product.barcodeCountry.isNullOrBlank()) {
                            OriginInfoRow(
                                icon = Icons.Filled.QrCode2,
                                label = "بلد تسجيل الباركود (GS1)",
                                value = product.barcodeCountry
                            )
                        }
                    }
                }

                // Barcode & Check-digit Verification Card
                if (!product.barcode.isNullOrBlank()) {
                    item {
                        val valid = product.isCheckDigitValid
                        val bg = when (valid) {
                            true -> LocalStatusColors.current.verifiedBg
                            false -> LocalStatusColors.current.cautionBg
                            null -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val fg = when (valid) {
                            true -> LocalStatusColors.current.verifiedFg
                            false -> LocalStatusColors.current.cautionFg
                            null -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = bg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (valid == false) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (valid) {
                                            true -> "رقم التحقق للباركود سليم رياضياً"
                                            false -> "تحذير: رقم التحقق غير مطابق (قد يكون غير أصلي أو مقروءاً خطأً)"
                                            null -> "رمز المنتج (${product.barcodeFormat ?: "Barcode"})"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = fg
                                    )
                                    BarcodeLtrText(
                                        text = "${product.barcode} • ${product.barcodeFormat ?: "GS1"}",
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Discrepancy Warning Callout
                if (!product.discrepancyNote.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = LocalStatusColors.current.mixedBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = null,
                                    tint = LocalStatusColors.current.mixedFg,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(22.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "ملاحظة اختلاف المنشأ",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LocalStatusColors.current.mixedFg
                                    )
                                    Text(
                                        text = product.discrepancyNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Summary Card
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "ملخص الفحص",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = product.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!product.dataSourceNote.isNullOrBlank()) {
                                Text(
                                    text = product.dataSourceNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Interactive Authenticity Checklist
                if (product.authenticityTips.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lightbulb,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "قائمة التحقق من الأصالة",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "علّم على الخطوات التي تحققت منها على العبوة الفعلية:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                product.authenticityTips.forEachIndexed { index, tip ->
                                    val isChecked = checkedTips[index] == true
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { checkedTips[index] = !isChecked }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checkedTips[index] = it },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = MaterialTheme.colorScheme.primary
                                            )
                                        )
                                        Text(
                                            text = tip,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isChecked) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Alternatives Section
                if (product.alternatives.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "بدائل معروفة ومقترحة",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                product.alternatives.forEach { alt ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                        )
                                    ) {
                                        Text(
                                            text = alt,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Ratings & Community Authenticity Reviews Section
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RateReview,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "تقييمات المستخدمين لأصالة المنتج",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            if (productReviews.isNotEmpty()) {
                                val avg = productReviews.map { it.rating.toDouble() }.average()
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", avg)} ★ (${productReviews.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (!isSignedIn) {
                            GlassGoogleSignInCard(
                                title = "قيّم هذا المنتج وشارك تجربتك",
                                subtitle = "سجّل الدخول بحساب Google لإضافة تقييمك بالنجوم وتعليقك حول أصالة المنتج وقراءة مراجعات الآخرين.",
                                onAuthSuccess = onAuthSuccess
                            )
                        } else {
                            GlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "هل جرّبت هذا المنتج؟",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (productReviews.isEmpty()) {
                                                "كن أول من يقيّمه بالنجوم!"
                                            } else {
                                                "أضف تجربتك لمساعدة المشترين الآخرين."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { showReviewSheet = true },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("detail_rate_product_button")
                                    ) {
                                        Text("قيّم الآن")
                                    }
                                }
                            }

                            productReviews.forEach { review ->
                                GlassReviewCard(
                                    review = review,
                                    isOwner = review.userId == currentUserId,
                                    onDelete = { onDeleteReview(review.id) }
                                )
                            }
                        }
                    }
                }

                // Scan Another CTA
                item {
                    Button(
                        onClick = onScanAnother,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("detail_scan_another_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "فحص منتج آخر",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun OriginInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    GlassSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
