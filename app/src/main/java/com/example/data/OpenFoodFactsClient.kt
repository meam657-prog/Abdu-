package com.example.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "OpenFoodFactsClient"

data class OpenFoodFactsMetadata(
    val productName: String?,
    val brands: String?,
    val categories: String?,
    val countries: String?,
    val manufacturingPlaces: String?,
    val origins: String?,
    val quantity: String?
)

class OpenFoodFactsClient {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchByBarcode(barcode: String): OpenFoodFactsMetadata? = withContext(Dispatchers.IO) {
        val digits = barcode.trim().filter { it.isDigit() }
        if (digits.length < 8) return@withContext null

        val url = "https://world.openfoodfacts.org/api/v2/product/$digits.json" +
            "?fields=product_name,product_name_ar,brands,categories,countries,manufacturing_places,origins,quantity"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "ProductOriginAndroid/1.0 (https://example.com)")
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@withContext null
                val root = JSONObject(body)
                if (root.optInt("status", 0) != 1) return@withContext null
                val product = root.optJSONObject("product") ?: return@withContext null

                val nameAr = product.optString("product_name_ar").takeIf { it.isNotBlank() }
                val nameEn = product.optString("product_name").takeIf { it.isNotBlank() }

                OpenFoodFactsMetadata(
                    productName = nameAr ?: nameEn,
                    brands = product.optString("brands").takeIf { it.isNotBlank() },
                    categories = product.optString("categories").takeIf { it.isNotBlank() },
                    countries = product.optString("countries").takeIf { it.isNotBlank() },
                    manufacturingPlaces = product.optString("manufacturing_places").takeIf { it.isNotBlank() },
                    origins = product.optString("origins").takeIf { it.isNotBlank() },
                    quantity = product.optString("quantity").takeIf { it.isNotBlank() }
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "OpenFoodFacts lookup skipped for $digits: ${e.message}")
            null
        }
    }
}
