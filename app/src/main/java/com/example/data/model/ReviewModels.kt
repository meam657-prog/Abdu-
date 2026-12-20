package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ReviewVerdict(val key: String, val labelAr: String) {
    AUTHENTIC("authentic", "منتج أصلي"),
    MIXED("mixed", "تجربة متوسطة"),
    SUSPICIOUS("suspicious", "مشتبه به / مقلّد");

    companion object {
        fun fromKey(key: String?): ReviewVerdict {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AUTHENTIC
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ProductReview(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val productKey: String = "",
    val productName: String = "",
    val brand: String = "",
    val barcode: String = "",
    val rating: Long = 5L,
    val verdict: String = ReviewVerdict.AUTHENTIC.key,
    val comment: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val verdictEnum: ReviewVerdict
        get() = ReviewVerdict.fromKey(verdict)
}

fun buildProductKey(barcode: String?, productName: String): String {
    val digits = barcode?.filter { it.isDigit() }.orEmpty()
    if (digits.length >= 8) return digits.take(32)
    val cleaned = productName.trim().lowercase().replace(Regex("\\s+"), "_")
    return cleaned.ifBlank { "general_product" }.take(120)
}

sealed interface ReviewsUiState {
    data object Loading : ReviewsUiState
    data class Success(val reviews: List<ProductReview>) : ReviewsUiState
    data class Error(val message: String) : ReviewsUiState
}
