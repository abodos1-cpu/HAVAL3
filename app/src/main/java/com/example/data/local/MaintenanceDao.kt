package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance_items ORDER BY sortOrder ASC, lastServiceDateMillis DESC")
    fun observeMaintenanceItems(): Flow<List<MaintenanceItemEntity>>

    @Query("SELECT * FROM maintenance_items")
    suspend fun getAllItemsOnce(): List<MaintenanceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: MaintenanceItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MaintenanceItemEntity>)

    @Query("DELETE FROM maintenance_items WHERE id = :id")
    suspend fun deleteItemById(id: String)

    @Query("SELECT * FROM service_history ORDER BY serviceDateMillis DESC LIMIT 30")
    fun observeServiceHistory(): Flow<List<ServiceHistoryEntity>>

    @Insert
    suspend fun insertHistory(entry: ServiceHistoryEntity)
}
