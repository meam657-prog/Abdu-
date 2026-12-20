package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ReviewRepository
import com.example.data.model.ProductReview
import com.example.data.model.ReviewVerdict
import com.example.data.model.ReviewsUiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReviewsViewModel(
    private val repository: ReviewRepository
) : ViewModel() {

    val allReviewsState: StateFlow<ReviewsUiState> = repository.observePublicReviews()
        .map<List<ProductReview>, ReviewsUiState> { ReviewsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(ReviewsUiState.Error(rootError.localizedMessage ?: "تعذر تحميل المراجعات."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ReviewsUiState.Loading
        )

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun submitReview(
        productKey: String,
        productName: String,
        brand: String?,
        barcode: String?,
        rating: Int,
        verdict: ReviewVerdict,
        comment: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.addReview(
                productKey = productKey,
                productName = productName,
                brand = brand,
                barcode = barcode,
                rating = rating,
                verdict = verdict,
                comment = comment
            )
            _isSubmitting.value = false
            result.onSuccess {
                _actionMessage.value = "تم نشر تقييمك بنجاح. شكراً لمساهمتك!"
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "تعذر حفظ التقييم."
            }
        }
    }

    fun updateReview(
        reviewId: String,
        rating: Int,
        verdict: ReviewVerdict,
        comment: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateReview(reviewId, rating, verdict, comment)
            _isSubmitting.value = false
            result.onSuccess {
                _actionMessage.value = "تم تحديث مراجعتك بنجاح."
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "تعذر تحديث المراجعة."
            }
        }
    }

    fun deleteReview(reviewId: String) {
        viewModelScope.launch {
            val result = repository.deleteReview(reviewId)
            result.onSuccess {
                _actionMessage.value = "تم حذف مراجعتك."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "تعذر حذف المراجعة."
            }
        }
    }
}
