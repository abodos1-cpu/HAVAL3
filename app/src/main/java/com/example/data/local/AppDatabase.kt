package com.example.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.Flow

class AppDatabase private constructor(
    context: Context
) : SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    private val dbWriteLock = Any()
    private val daoInstance: MaintenanceDao by lazy { MaintenanceDao(this, dbWriteLock) }

    override fun onCreate(db: SQLiteDatabase) {
        ensureTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        ensureTables(db)
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE `maintenance_items` ADD COLUMN `isCustom` INTEGER NOT NULL DEFAULT 0")
            } catch (_: Exception) {
                // Column already exists if previously created by Room v2
            }
        }
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        ensureTables(db)
    }

    fun maintenanceDao(): MaintenanceDao = daoInstance

    private fun ensureTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `maintenance_items` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `titleAr` TEXT NOT NULL,
                `subtitleAr` TEXT NOT NULL,
                `intervalKm` INTEGER NOT NULL,
                `lastServiceKm` REAL NOT NULL,
                `lastServiceDateMillis` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `isCustom` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `service_history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `itemId` TEXT NOT NULL,
                `itemTitleAr` TEXT NOT NULL,
                `odometerKm` REAL NOT NULL,
                `serviceDateMillis` INTEGER NOT NULL,
                `notes` TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    companion object {
        private const val DATABASE_NAME = "haval_h9_cockpit.db"
        private const val DATABASE_VERSION = 2

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppDatabase(context.applicationContext).also { INSTANCE = it }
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
                sortOrder = 1,
                isCustom = false
            ),
            MaintenanceItemEntity(
                id = "gearbox_oil",
                titleAr = "زيت القير (ناقل الحركة)",
                subtitleAr = "ناقل حركة ZF 8 سرعات",
                intervalKm = 60_000,
                lastServiceKm = (currentOdometerKm - 24_000.0).coerceAtLeast(0.0),
                lastServiceDateMillis = now - 210L * dayMs,
                sortOrder = 2,
                isCustom = false
            ),
            MaintenanceItemEntity(
                id = "fuel_filter",
                titleAr = "فلتر البنزين",
                subtitleAr = "تنظيف وحماية دورة الوقود",
                intervalKm = 40_000,
                lastServiceKm = (currentOdometerKm - 33_200.0).coerceAtLeast(0.0),
                lastServiceDateMillis = now - 310L * dayMs,
                sortOrder = 3,
                isCustom = false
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
        dao.upsertItem(item.copy(intervalKm = newIntervalKm.coerceIn(500, 200_000)))
    }

    suspend fun addCustomReminder(
        titleAr: String,
        subtitleAr: String,
        intervalKm: Int,
        currentOdometerKm: Double
    ) {
        val existingCount = dao.getAllItemsOnce().size
        val now = System.currentTimeMillis()
        val entity = MaintenanceItemEntity(
            id = "custom_$now",
            titleAr = titleAr.trim(),
            subtitleAr = subtitleAr.trim().ifEmpty { "تذكير صيانة مخصص" },
            intervalKm = intervalKm.coerceIn(500, 200_000),
            lastServiceKm = currentOdometerKm,
            lastServiceDateMillis = now,
            sortOrder = 10 + existingCount,
            isCustom = true
        )
        dao.upsertItem(entity)
    }

    suspend fun updateCustomReminder(
        item: MaintenanceItemEntity,
        newTitleAr: String,
        newSubtitleAr: String,
        newIntervalKm: Int
    ) {
        dao.upsertItem(
            item.copy(
                titleAr = newTitleAr.trim().ifEmpty { item.titleAr },
                subtitleAr = newSubtitleAr.trim().ifEmpty { "تذكير صيانة مخصص" },
                intervalKm = newIntervalKm.coerceIn(500, 200_000)
            )
        )
    }

    suspend fun deleteCustomReminder(id: String) {
        dao.deleteItemById(id)
    }
}
