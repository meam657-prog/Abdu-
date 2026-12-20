package com.example.data.local

import com.example.data.model.ProductOriginResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ScanHistoryRepository(private val dao: ScanRecordDao) {
    val allRecords: Flow<List<ProductOriginResult>> =
        dao.getAllRecords().map { list -> list.map { it.toDomainModel() } }

    fun observeRecord(id: Long): Flow<ProductOriginResult?> =
        dao.getRecordById(id).map { it?.toDomainModel() }

    suspend fun saveRecord(record: ProductOriginResult): Long {
        return dao.insertRecord(ScanRecordEntity.fromDomainModel(record))
    }

    suspend fun setFavorite(id: Long, isFavorite: Boolean) {
        dao.updateFavorite(id, isFavorite)
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
