package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Gs1PrefixDatabase
import com.example.data.ImageUtils
import com.example.data.ProductOriginAiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.ScanHistoryRepository
import com.example.data.model.AnalysisUiState
import com.example.data.model.AuthenticityLevel
import com.example.data.model.ProductOriginResult
import com.example.data.model.ScanSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ProductOriginVM"

enum class HistoryFilter(val labelAr: String) {
    ALL("الكل"),
    VERIFIED("موثوق"),
    MIXED("متعدد"),
    CAUTION("تحذير"),
    FAVORITES("المفضلة")
}

class ProductOriginViewModel(application: Application) : AndroidViewModel(application) {

    private val aiRepository = ProductOriginAiRepository()
    private val historyRepository = ScanHistoryRepository(
        AppDatabase.getInstance(application).scanRecordDao()
    )

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _selectedProduct = MutableStateFlow<ProductOriginResult?>(null)
    val selectedProduct: StateFlow<ProductOriginResult?> = _selectedProduct.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    private val _historySearch = MutableStateFlow("")
    val historySearch: StateFlow<String> = _historySearch.asStateFlow()

    private var activeInspectionJob: Job? = null

    val allHistory: StateFlow<List<ProductOriginResult>> = historyRepository.allRecords
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredHistory: StateFlow<List<ProductOriginResult>> = combine(
        allHistory,
        _historyFilter,
        _historySearch
    ) { items, filter, query ->
        val q = query.trim().lowercase()
        items.filter { item ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.VERIFIED -> item.authenticityLevel == AuthenticityLevel.VERIFIED
                HistoryFilter.MIXED -> item.authenticityLevel == AuthenticityLevel.MIXED
                HistoryFilter.CAUTION -> item.authenticityLevel == AuthenticityLevel.CAUTION ||
                    item.authenticityLevel == AuthenticityLevel.UNKNOWN
                HistoryFilter.FAVORITES -> item.isFavorite
            }
            val matchesQuery = q.isEmpty() ||
                item.productName.lowercase().contains(q) ||
                item.brand.lowercase().contains(q) ||
                item.originCountry.lowercase().contains(q) ||
                item.manufacturingCountry.lowercase().contains(q) ||
                item.barcode.orEmpty().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun setHistorySearch(query: String) {
        _historySearch.value = query
    }

    fun openProductDetail(product: ProductOriginResult) {
        _selectedProduct.value = product
    }

    fun clearAnalysis() {
        activeInspectionJob?.cancel()
        _analysisState.value = AnalysisUiState.Idle
    }

    fun inspectBarcode(
        rawCode: String,
        detectedFormat: String? = null,
        source: ScanSource = ScanSource.CAMERA_BARCODE,
        onCompleted: (ProductOriginResult) -> Unit = {}
    ) {
        val cleaned = rawCode.trim()
        if (cleaned.isEmpty()) return

        activeInspectionJob?.cancel()
        val barcodeInfo = Gs1PrefixDatabase.decodeBarcode(cleaned, detectedFormat)
        _analysisState.value = AnalysisUiState.Loading(
            statusMessage = "تمت قراءة الرمز • جاري التحقق من أصل المنتج...",
            barcodePreview = barcodeInfo
        )

        activeInspectionJob = viewModelScope.launch {
            try {
                val result = aiRepository.inspectBarcode(barcodeInfo, source)
                val savedId = historyRepository.saveRecord(result)
                val persisted = result.copy(id = savedId)
                _selectedProduct.value = persisted
                _analysisState.value = AnalysisUiState.Success(persisted)
                onCompleted(persisted)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Barcode analysis timed out", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = "انتهت مهلة الاتصال بخدمة التحليل. يرجى المحاولة مرة أخرى.",
                    barcodePreview = barcodeInfo
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Barcode analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = friendlyErrorMessage(e),
                    barcodePreview = barcodeInfo
                )
            }
        }
    }

    fun inspectQuery(
        query: String,
        onCompleted: (ProductOriginResult) -> Unit = {}
    ) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return

        val maybeBarcode = if (trimmed.length in 8..14 && trimmed.all { it.isDigit() }) {
            Gs1PrefixDatabase.decodeBarcode(trimmed)
        } else null

        activeInspectionJob?.cancel()
        _analysisState.value = AnalysisUiState.Loading(
            statusMessage = if (maybeBarcode != null) {
                "جاري فحص الباركود وبيانات المنشأ..."
            } else {
                "جاري البحث وتحليل أصل \"$trimmed\"..."
            },
            barcodePreview = maybeBarcode
        )

        activeInspectionJob = viewModelScope.launch {
            try {
                val result = aiRepository.inspectProductQuery(trimmed)
                val savedId = historyRepository.saveRecord(result)
                val persisted = result.copy(id = savedId)
                _selectedProduct.value = persisted
                _analysisState.value = AnalysisUiState.Success(persisted)
                onCompleted(persisted)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Query analysis timed out", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = "انتهت مهلة التحليل. يرجى إعادة المحاولة.",
                    barcodePreview = maybeBarcode
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Query analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = friendlyErrorMessage(e),
                    barcodePreview = maybeBarcode
                )
            }
        }
    }

    fun inspectImageUri(
        uri: Uri,
        onCompleted: (ProductOriginResult) -> Unit = {}
    ) {
        activeInspectionJob?.cancel()
        _analysisState.value = AnalysisUiState.Loading(
            statusMessage = "جاري قراءة الصورة وتحليل ملصق المنشأ..."
        )

        activeInspectionJob = viewModelScope.launch {
            try {
                val bitmap = ImageUtils.loadScaledBitmap(getApplication(), uri)
                    ?: throw IllegalArgumentException("تعذر قراءة الصورة المختارة. يرجى اختيار صورة أخرى.")
                val result = aiRepository.inspectProductImage(bitmap)
                val savedId = historyRepository.saveRecord(result)
                val persisted = result.copy(id = savedId)
                _selectedProduct.value = persisted
                _analysisState.value = AnalysisUiState.Success(persisted)
                onCompleted(persisted)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image analysis timed out", e)
                _analysisState.value = AnalysisUiState.Error("انتهت مهلة تحليل الصورة. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(friendlyErrorMessage(e))
            }
        }
    }

    fun inspectBitmap(
        bitmap: Bitmap,
        detectedBarcodeRaw: String? = null,
        detectedFormat: String? = null,
        onCompleted: (ProductOriginResult) -> Unit = {}
    ) {
        val barcodeInfo = detectedBarcodeRaw?.let {
            Gs1PrefixDatabase.decodeBarcode(it, detectedFormat)
        }
        activeInspectionJob?.cancel()
        _analysisState.value = AnalysisUiState.Loading(
            statusMessage = "جاري تحليل اللقطة وفحص تفاصيل الأصالة...",
            barcodePreview = barcodeInfo
        )

        activeInspectionJob = viewModelScope.launch {
            try {
                val result = aiRepository.inspectProductImage(bitmap, barcodeInfo)
                val savedId = historyRepository.saveRecord(result)
                val persisted = result.copy(id = savedId)
                _selectedProduct.value = persisted
                _analysisState.value = AnalysisUiState.Success(persisted)
                onCompleted(persisted)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Bitmap analysis timed out", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = "انتهت مهلة التحليل. يرجى المحاولة مجدداً.",
                    barcodePreview = barcodeInfo
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Bitmap analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(
                    message = friendlyErrorMessage(e),
                    barcodePreview = barcodeInfo
                )
            }
        }
    }

    fun toggleFavorite(product: ProductOriginResult) {
        val next = !product.isFavorite
        viewModelScope.launch {
            if (product.id > 0L) {
                historyRepository.setFavorite(product.id, next)
            }
            if (_selectedProduct.value?.id == product.id) {
                _selectedProduct.value = product.copy(isFavorite = next)
            }
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch {
            historyRepository.deleteById(id)
            if (_selectedProduct.value?.id == id) {
                _selectedProduct.value = null
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
        }
    }

    private fun friendlyErrorMessage(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "app check" in lower || "403" in lower ->
                "تعذر التحقق من صلاحية الاتصال (App Check). تأكد من تحديث التطبيق وإعادة المحاولة."
            "network" in lower || "unable to resolve host" in lower || "timeout" in lower ->
                "لا يوجد اتصال مستقر بالإنترنت. تحقق من الشبكة وأعد المحاولة."
            "429" in lower || "quota" in lower ->
                "الخدمة مزدحمة مؤقتاً. يرجى الانتظار قليلاً والمحاولة مرة أخرى."
            raw.isNotBlank() -> raw
            else -> "حدث خطأ غير متوقع أثناء فحص المنتج. يرجى إعادة المحاولة."
        }
    }
}
