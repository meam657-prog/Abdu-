package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AuthenticityLevel
import com.example.data.model.ProductOriginResult
import com.example.data.model.ScanSource
import org.json.JSONArray

@Entity(tableName = "scan_history")
data class ScanRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val productName: String,
    val brand: String,
    val category: String,
    val barcode: String?,
    val barcodeFormat: String?,
    val isCheckDigitValid: Boolean?,
    val barcodeCountry: String?,
    val originCountry: String,
    val originCountryCode: String,
    val manufacturingCountry: String,
    val parentCompany: String,
    val authenticityLevel: String,
    val confidencePercent: Int,
    val summary: String,
    val discrepancyNote: String?,
    val authenticityTipsJson: String,
    val alternativesJson: String,
    val source: String,
    val dataSourceNote: String?,
    val timestamp: Long,
    val isFavorite: Boolean
) {
    fun toDomainModel(): ProductOriginResult {
        return ProductOriginResult(
            id = id,
            productName = productName,
            brand = brand,
            category = category,
            barcode = barcode,
            barcodeFormat = barcodeFormat,
            isCheckDigitValid = isCheckDigitValid,
            barcodeCountry = barcodeCountry,
            originCountry = originCountry,
            originCountryCode = originCountryCode,
            manufacturingCountry = manufacturingCountry,
            parentCompany = parentCompany,
            authenticityLevel = AuthenticityLevel.fromKey(authenticityLevel),
            confidencePercent = confidencePercent,
            summary = summary,
            discrepancyNote = discrepancyNote,
            authenticityTips = parseStringList(authenticityTipsJson),
            alternatives = parseStringList(alternativesJson),
            source = ScanSource.fromKey(source),
            dataSourceNote = dataSourceNote,
            timestamp = timestamp,
            isFavorite = isFavorite
        )
    }

    companion object {
        fun fromDomainModel(model: ProductOriginResult): ScanRecordEntity {
            return ScanRecordEntity(
                id = model.id,
                productName = model.productName,
                brand = model.brand,
                category = model.category,
                barcode = model.barcode,
                barcodeFormat = model.barcodeFormat,
                isCheckDigitValid = model.isCheckDigitValid,
                barcodeCountry = model.barcodeCountry,
                originCountry = model.originCountry,
                originCountryCode = model.originCountryCode,
                manufacturingCountry = model.manufacturingCountry,
                parentCompany = model.parentCompany,
                authenticityLevel = model.authenticityLevel.key,
                confidencePercent = model.confidencePercent,
                summary = model.summary,
                discrepancyNote = model.discrepancyNote,
                authenticityTipsJson = JSONArray(model.authenticityTips).toString(),
                alternativesJson = JSONArray(model.alternatives).toString(),
                source = model.source.key,
                dataSourceNote = model.dataSourceNote,
                timestamp = model.timestamp,
                isFavorite = model.isFavorite
            )
        }

        private fun parseStringList(json: String): List<String> {
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { i ->
                    arr.optString(i).takeIf { it.isNotBlank() }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
