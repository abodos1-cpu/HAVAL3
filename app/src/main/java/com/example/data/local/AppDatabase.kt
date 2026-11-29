package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Database(
    entities = [MaintenanceItemEntity::class, ServiceHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun maintenanceDao(): MaintenanceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "haval_h9_cockpit.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class MaintenanceRepository(private val dao: MaintenanceDao) {
    val maintenanceItems: Flow<List<MaintenanceItemEntity>> = dao.observeMaintenanceItems()
    val serviceHistory: Flow<List<ServiceHistoryEntity>> = dao.observeServiceHistory()

    suspend fun ensureSeeded(currentOdometerKm: Double) {
        if (dao.getAllItemsOnce().isNotEmpty()) return
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L
        val defaults = listOf(
            MaintenanceItemEntity(
                id = "engine_oil",
                titleAr = "زيت المحرك والفلتر",
                subtitleAr = "5W-30 تخليقي بالكامل",
                intervalKm = 10_000,
                lastServiceKm = (currentOdometerKm - 6_400.0).coerceAtLeast(0.0),
                lastServiceDateMillis = now - 74L * dayMs,
                sortOrder = 1
            ),
            MaintenanceItemEntity(
                id = "gearbox_oil",
                titleAr = "زيت القير (ناقل الحركة)",
                subtitleAr = "ناقل حركة ZF 8 سرعات",
                intervalKm = 60_000,
                lastServiceKm = (currentOdometerKm - 24_000.0).coerceAtLeast(0.0),
                lastServiceDateMillis = now - 210L * dayMs,
                sortOrder = 2
            ),
            MaintenanceItemEntity(
                id = "fuel_filter",
                titleAr = "فلتر البنزين",
                subtitleAr = "تنظيف وحماية دورة الوقود",
                intervalKm = 40_000,
                lastServiceKm = (currentOdometerKm - 33_200.0).coerceAtLeast(0.0),
                lastServiceDateMillis = now - 310L * dayMs,
                sortOrder = 3
            )
        )
        dao.upsertAll(defaults)
    }

    suspend fun resetMaintenanceItem(
        item: MaintenanceItemEntity,
        currentOdometerKm: Double,
        notes: String = "تمت الصيانة وإعادة التعيين"
    ) {
        val now = System.currentTimeMillis()
        dao.upsertItem(
            item.copy(
                lastServiceKm = currentOdometerKm,
                lastServiceDateMillis = now
            )
        )
        dao.insertHistory(
            ServiceHistoryEntity(
                itemId = item.id,
                itemTitleAr = item.titleAr,
                odometerKm = currentOdometerKm,
                serviceDateMillis = now,
                notes = notes
            )
        )
    }

    suspend fun updateInterval(item: MaintenanceItemEntity, newIntervalKm: Int) {
        dao.upsertItem(item.copy(intervalKm = newIntervalKm.coerceIn(1000, 150_000)))
    }
}
