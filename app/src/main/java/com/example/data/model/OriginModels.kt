package com.example.data.model

enum class AuthenticityLevel(val key: String, val labelAr: String) {
    VERIFIED("verified", "أصل موثوق"),
    MIXED("mixed", "منشأ متعدد"),
    CAUTION("caution", "يحتاج تحقق"),
    UNKNOWN("unknown", "غير مؤكد");

    companion object {
        fun fromKey(key: String?): AuthenticityLevel {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: UNKNOWN
        }
    }
}

enum class ScanSource(val key: String, val labelAr: String) {
    CAMERA_BARCODE("camera_barcode", "مسح باركود"),
    MANUAL_BARCODE("manual_barcode", "إدخال باركود"),
    IMAGE_SCAN("image_scan", "فحص صورة"),
    TEXT_SEARCH("text_search", "بحث بالاسم");

    companion object {
        fun fromKey(key: String?): ScanSource {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: TEXT_SEARCH
        }
    }
}

data class BarcodeCheckInfo(
    val normalizedCode: String,
    val formatLabel: String,
    val prefix: String,
    val registeredCountryAr: String,
    val countryCode: String,
    val flagEmoji: String,
    val isCheckDigitValid: Boolean?,
    val expectedCheckDigit: Int?
)

data class ProductOriginResult(
    val id: Long = 0L,
    val productName: String,
    val brand: String,
    val category: String,
    val barcode: String? = null,
    val barcodeFormat: String? = null,
    val isCheckDigitValid: Boolean? = null,
    val barcodeCountry: String? = null,
    val originCountry: String,
    val originCountryCode: String,
    val manufacturingCountry: String,
    val parentCompany: String,
    val authenticityLevel: AuthenticityLevel,
    val confidencePercent: Int,
    val summary: String,
    val discrepancyNote: String? = null,
    val authenticityTips: List<String> = emptyList(),
    val alternatives: List<String> = emptyList(),
    val source: ScanSource = ScanSource.TEXT_SEARCH,
    val dataSourceNote: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false
)

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Loading(
        val statusMessage: String,
        val barcodePreview: BarcodeCheckInfo? = null
    ) : AnalysisUiState
    data class Success(val result: ProductOriginResult) : AnalysisUiState
    data class Error(
        val message: String,
        val barcodePreview: BarcodeCheckInfo? = null
    ) : AnalysisUiState
}
