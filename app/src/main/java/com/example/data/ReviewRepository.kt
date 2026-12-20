package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.ProductReview
import com.example.data.model.ReviewVerdict
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ReviewRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("يرجى تسجيل الدخول بحساب Google أولاً.")
        }
        return uid
    }

    fun observePublicReviews(): Flow<List<ProductReview>> = flow {
        val uid = requireUserId()
        val path = "reviews"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProductReview::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProductReviews(productKey: String): Flow<List<ProductReview>> = flow {
        val uid = requireUserId()
        val safeKey = productKey.trim().take(120)
        val path = "reviews"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .whereEqualTo("productKey", safeKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProductReview::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addReview(
        productKey: String,
        productName: String,
        brand: String?,
        barcode: String?,
        rating: Int,
        verdict: ReviewVerdict,
        comment: String
    ): Result<Unit> {
        var docPath = "reviews"
        return try {
            val uid = requireUserId()
            val trimmedName = productName.trim().take(160)
            val trimmedKey = productKey.trim().take(120)
            val trimmedComment = comment.trim().take(600)
            require(trimmedName.isNotEmpty()) { "يرجى إدخال اسم المنتج." }
            require(trimmedKey.isNotEmpty()) { "معرف المنتج غير صالح." }
            require(rating in 1..5) { "التقييم يجب أن يكون بين 1 و5 نجوم." }
            require(trimmedComment.length >= 3) { "يرجى كتابة تعليق لا يقل عن 3 أحرف." }

            val rawDisplayName = auth.currentUser?.displayName?.trim().orEmpty()
            val safeAuthor = if (rawDisplayName.isNotEmpty()) {
                rawDisplayName.split(" ").first().take(80)
            } else {
                "مستخدم موثق"
            }

            val docRef = db.collection("reviews").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "authorName" to safeAuthor,
                "productKey" to trimmedKey,
                "productName" to trimmedName,
                "brand" to brand?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                "barcode" to barcode?.filter { it.isDigit() }?.take(32)?.takeIf { it.isNotEmpty() },
                "rating" to rating.toLong(),
                "verdict" to verdict.key,
                "comment" to trimmedComment,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateReview(
        reviewId: String,
        rating: Int,
        verdict: ReviewVerdict,
        comment: String
    ): Result<Unit> {
        var docPath = "reviews/$reviewId"
        return try {
            requireUserId()
            require(reviewId.isNotBlank()) { "معرّف المراجعة غير صالح." }
            val trimmedComment = comment.trim().take(600)
            require(rating in 1..5) { "التقييم يجب أن يكون بين 1 و5 نجوم." }
            require(trimmedComment.length >= 3) { "يرجى كتابة تعليق لا يقل عن 3 أحرف." }

            val docRef = db.collection("reviews").document(reviewId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "rating" to rating.toLong(),
                    "verdict" to verdict.key,
                    "comment" to trimmedComment,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> {
        var docPath = "reviews/$reviewId"
        return try {
            requireUserId()
            require(reviewId.isNotBlank()) { "معرّف المراجعة غير صالح." }
            val docRef = db.collection("reviews").document(reviewId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
