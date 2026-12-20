package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ReviewVerdict

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddReviewBottomSheet(
    initialProductName: String = "",
    initialBrand: String = "",
    initialBarcode: String = "",
    initialRating: Int = 5,
    initialVerdict: ReviewVerdict = ReviewVerdict.AUTHENTIC,
    initialComment: String = "",
    isEditing: Boolean = false,
    lockProductInfo: Boolean = false,
    isSubmitting: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (
        productName: String,
        brand: String,
        barcode: String,
        rating: Int,
        verdict: ReviewVerdict,
        comment: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var productName by rememberSaveable { mutableStateOf(initialProductName) }
    var brand by rememberSaveable { mutableStateOf(initialBrand) }
    var barcode by rememberSaveable { mutableStateOf(initialBarcode) }
    var rating by rememberSaveable { mutableIntStateOf(initialRating.coerceIn(1, 5)) }
    var verdict by remember { mutableStateOf(initialVerdict) }
    var comment by rememberSaveable { mutableStateOf(initialComment) }

    val ratingLabel = when (rating) {
        5 -> "ممتاز — أصلي وموثوق تماماً"
        4 -> "جيد جداً — تجربة إيجابية"
        3 -> "متوسط — يحتاج مزيداً من التحقق"
        2 -> "ضعيف — شكوك في الجودة أو المنشأ"
        else -> "سيئ — مشتبه في تقليده"
    }

    val isValid = productName.trim().isNotEmpty() && comment.trim().length >= 3

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.RateReview,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isEditing) "تعديل تقييمك ومراجعتك" else "قيّم أصل المنتج وشارك تجربتك",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Star Picker
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StarRatingSelector(
                        rating = rating,
                        onRatingSelected = { rating = it }
                    )
                    Text(
                        text = ratingLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Authenticity Verdict Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "انطباعك عن أصالة المنتج",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReviewVerdict.entries.forEach { option ->
                        FilterChip(
                            selected = verdict == option,
                            onClick = { verdict = option },
                            label = { Text(option.labelAr, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("verdict_chip_${option.key}")
                        )
                    }
                }
            }

            if (!isEditing && !lockProductInfo) {
                OutlinedTextField(
                    value = productName,
                    onValueChange = { productName = it.take(160) },
                    label = { Text("اسم المنتج") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("review_product_name_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it.take(100) },
                        label = { Text("العلامة (اختياري)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it.filter { ch -> ch.isDigit() }.take(14) },
                        label = { Text("الباركود (اختياري)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it.take(600) },
                label = { Text("اكتب تجربتك حول أصالة المنتج...") },
                placeholder = { Text("مثال: العبوة محكمة الغلق وبلد الصنع مطابق للملصق.") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                supportingText = {
                    Text("${comment.length} / 600")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("review_comment_input")
            )

            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = {
                    onSubmit(
                        productName.trim(),
                        brand.trim(),
                        barcode.trim(),
                        rating,
                        verdict,
                        comment.trim()
                    )
                },
                enabled = isValid && !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_review_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        text = if (isEditing) "حفظ التعديلات" else "نشر التقييم والمراجعة",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
