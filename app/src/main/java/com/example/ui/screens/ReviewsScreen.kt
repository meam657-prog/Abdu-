package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ProductReview
import com.example.data.model.ReviewVerdict
import com.example.data.model.ReviewsUiState
import com.example.data.model.buildProductKey
import com.example.ui.components.AddReviewBottomSheet
import com.example.ui.components.BarcodeLtrText
import com.example.ui.components.GlassGoogleSignInCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.StarRatingDisplay
import com.example.ui.theme.LocalStatusColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ReviewFilter(val labelAr: String) {
    ALL("الكل"),
    AUTHENTIC("منتج أصلي"),
    MIXED("متوسطة"),
    SUSPICIOUS("مشتبه به"),
    MINE("مراجعاتي")
}

@Composable
fun ReviewsScreen(
    isSignedIn: Boolean,
    currentUserId: String?,
    reviewsState: ReviewsUiState,
    isSubmitting: Boolean,
    onAuthSuccess: () -> Unit,
    onSignOut: () -> Unit,
    onCreateReview: (
        productKey: String,
        productName: String,
        brand: String?,
        barcode: String?,
        rating: Int,
        verdict: ReviewVerdict,
        comment: String,
        onDone: () -> Unit
    ) -> Unit,
    onUpdateReview: (
        reviewId: String,
        rating: Int,
        verdict: ReviewVerdict,
        comment: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteReview: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var editingReview by remember { mutableStateOf<ProductReview?>(null) }
    var deletingReview by remember { mutableStateOf<ProductReview?>(null) }
    var selectedFilter by rememberSaveable { mutableStateOf(ReviewFilter.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    if (showAddSheet) {
        AddReviewBottomSheet(
            isSubmitting = isSubmitting,
            onDismiss = { showAddSheet = false },
            onSubmit = { name, brand, barcode, rating, verdict, comment ->
                onCreateReview(
                    buildProductKey(barcode.ifBlank { null }, name),
                    name,
                    brand.ifBlank { null },
                    barcode.ifBlank { null },
                    rating,
                    verdict,
                    comment
                ) { showAddSheet = false }
            }
        )
    }

    editingReview?.let { review ->
        AddReviewBottomSheet(
            initialProductName = review.productName,
            initialBrand = review.brand,
            initialBarcode = review.barcode,
            initialRating = review.rating.toInt(),
            initialVerdict = review.verdictEnum,
            initialComment = review.comment,
            isEditing = true,
            lockProductInfo = true,
            isSubmitting = isSubmitting,
            onDismiss = { editingReview = null },
            onSubmit = { _, _, _, rating, verdict, comment ->
                onUpdateReview(review.id, rating, verdict, comment) {
                    editingReview = null
                }
            }
        )
    }

    deletingReview?.let { review ->
        AlertDialog(
            onDismissRequest = { deletingReview = null },
            title = { Text("حذف المراجعة") },
            text = { Text("هل تريد حذف تقييمك لمنتج \"${review.productName}\"؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteReview(review.id)
                        deletingReview = null
                    },
                    modifier = Modifier.testTag("confirm_delete_review_button")
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingReview = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "التقييمات والمراجعات",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "تجارب المستخدمين الحقيقية حول أصالة المنتجات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSignedIn) {
                        GlassSurface(shape = CircleShape) {
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("reviews_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "تسجيل الخروج",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!isSignedIn) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassGoogleSignInCard(
                        title = "شارك تجربتك مع أصالة المنتجات",
                        subtitle = "سجّل الدخول بحساب Google لقراءة تقييمات المجتمع وإضافة تقييمك بالنجوم وتعليقك حول جودة ومنشأ المنتجات.",
                        onAuthSuccess = onAuthSuccess
                    )
                }
            } else {
                when (reviewsState) {
                    is ReviewsUiState.Loading -> {
                        item {
                            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                    }

                    is ReviewsUiState.Error -> {
                        item {
                            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "تعذر تحميل المراجعات",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = LocalStatusColors.current.cautionFg
                                    )
                                    Text(
                                        text = reviewsState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    is ReviewsUiState.Success -> {
                        val allReviews = reviewsState.reviews
                        val averageRating = if (allReviews.isNotEmpty()) {
                            allReviews.map { it.rating.toDouble() }.average()
                        } else 0.0

                        // Glass Summary Stats Card
                        item {
                            GlassSurface(
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (allReviews.isEmpty()) "—" else String.format(Locale.US, "%.1f", averageRating),
                                            style = MaterialTheme.typography.displayLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        StarRatingDisplay(rating = averageRating.toInt(), starSize = 18.dp)
                                        Text(
                                            text = "${allReviews.size} مراجعة موثقة",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { showAddSheet = true },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.testTag("add_review_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("أضف تقييمك")
                                    }
                                }
                            }
                        }

                        // Search + Filters
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reviews_search_input"),
                                placeholder = { Text("ابحث في مراجعات المنتجات...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                )
                            )
                        }

                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ReviewFilter.entries) { filter ->
                                    FilterChip(
                                        selected = selectedFilter == filter,
                                        onClick = { selectedFilter = filter },
                                        label = { Text(filter.labelAr) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("review_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        val filtered = allReviews.filter { rev ->
                            val q = searchQuery.trim().lowercase()
                            val matchesFilter = when (selectedFilter) {
                                ReviewFilter.ALL -> true
                                ReviewFilter.AUTHENTIC -> rev.verdictEnum == ReviewVerdict.AUTHENTIC
                                ReviewFilter.MIXED -> rev.verdictEnum == ReviewVerdict.MIXED
                                ReviewFilter.SUSPICIOUS -> rev.verdictEnum == ReviewVerdict.SUSPICIOUS
                                ReviewFilter.MINE -> rev.userId == currentUserId
                            }
                            val matchesSearch = q.isEmpty() ||
                                rev.productName.lowercase().contains(q) ||
                                rev.brand.lowercase().contains(q) ||
                                rev.comment.lowercase().contains(q) ||
                                rev.barcode.contains(q)
                            matchesFilter && matchesSearch
                        }

                        if (filtered.isEmpty()) {
                            item {
                                GlassSurface(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.RateReview,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Text(
                                            text = if (allReviews.isEmpty()) {
                                                "كن أول من يقيّم أصالة منتج!"
                                            } else {
                                                "لا توجد مراجعات مطابقة"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "شارك الآخرين تجربتك لتساعدهم في تمييز المنتجات الأصلية من المقلّدة.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { review ->
                                GlassReviewCard(
                                    review = review,
                                    isOwner = review.userId == currentUserId,
                                    onEdit = { editingReview = review },
                                    onDelete = { deletingReview = review }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlassReviewCard(
    review: ProductReview,
    isOwner: Boolean,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalStatusColors.current
    val (verdictFg, verdictBg) = when (review.verdictEnum) {
        ReviewVerdict.AUTHENTIC -> palette.verifiedFg to palette.verifiedBg
        ReviewVerdict.MIXED -> palette.mixedFg to palette.mixedBg
        ReviewVerdict.SUSPICIOUS -> palette.cautionFg to palette.cautionBg
    }

    GlassSurface(
        shape = RoundedCornerShape(22.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = review.authorName.take(1).ifBlank { "م" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            text = review.authorName.ifBlank { "مستخدم موثق" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val dateText = review.createdAt?.toDate()?.let {
                            SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("ar")).format(it)
                        } ?: "الآن"
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isOwner && (onEdit != null || onDelete != null)) {
                    Row {
                        if (onEdit != null) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.testTag("edit_review_${review.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "تعديل المراجعة",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("delete_review_${review.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "حذف المراجعة",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Product Name & Barcode Tag
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = review.productName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (review.brand.isNotBlank()) {
                        Text(
                            text = review.brand,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (review.barcode.isNotBlank()) {
                        BarcodeLtrText(text = review.barcode, fontSizeSp = 11)
                    }
                }
            }

            // Stars + Verdict
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StarRatingDisplay(rating = review.rating.toInt(), starSize = 17.dp)
                Surface(
                    color = verdictBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = review.verdictEnum.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = verdictFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = review.comment,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
