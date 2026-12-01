package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "maintenance_items")
data class MaintenanceItemEntity(
    @PrimaryKey val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val intervalKm: Int,
    val lastServiceKm: Double,
    val lastServiceDateMillis: Long,
    val sortOrder: Int,
    val isCustom: Boolean = false
)

@Entity(tableName = "service_history")
data class ServiceHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: String,
    val itemTitleAr: String,
    val odometerKm: Double,
    val serviceDateMillis: Long,
    val notes: String
)
