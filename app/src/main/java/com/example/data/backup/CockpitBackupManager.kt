package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.advisor.VehicleDocumentsEvaluator
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.ServiceHistoryEntity
import com.example.data.preferences.CockpitFontFamilyPreset
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.CockpitTextColorPreset
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.ScreenDimensionMode
import com.example.data.preferences.SpeedometerBarColorPreset
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.TirePressureUnit
import com.example.data.preferences.VehicleBrand
import com.example.data.preferences.VehicleColorOption
import com.example.data.preferences.WeatherIconStyle
import com.example.data.preferences.WeatherScreenEffectStyle
import com.example.data.preferences.normalizeDockKeys
import com.example.data.preferences.resolveVehicleModel
import com.example.data.telemetry.ObdAdapterType
import com.example.data.telemetry.isValidObdWifiHost
import com.example.ui.theme.CockpitAccentTheme
import com.example.ui.theme.CockpitBackgroundScene
import com.example.ui.theme.CockpitUiStylePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

data class CockpitBackupPayload(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val settings: CockpitSettings,
    val maintenanceItems: List<MaintenanceItemEntity>,
    val serviceHistory: List<ServiceHistoryEntity>
)

sealed interface BackupRestoreUiState {
    data object Idle : BackupRestoreUiState
    data object Working : BackupRestoreUiState
    data class Success(val messageAr: String) : BackupRestoreUiState
    data class Error(val messageAr: String) : BackupRestoreUiState
}

/**
 * Pure JSON serializer/validator & zero-permission Storage Access Framework (SAF) helper
 * for backing up and restoring CockpitSettings + Maintenance items & service history.
 */
object CockpitBackupManager {
    const val BACKUP_FORMAT_ID = "haval_h9_cockpit_backup"
    const val SCHEMA_VERSION = 1
    const val MAX_BACKUP_BYTES = 512 * 1024 // 512 KB strict safety cap
    private const val MAX_ITEMS = 120
    private const val MAX_HISTORY = 250

    fun suggestedBackupFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        return String.format(java.util.Locale.US, "haval_h9_backup_%04d%02d%02d.json", y, m, d)
    }

    fun exportToJson(
        settings: CockpitSettings,
        maintenanceItems: List<MaintenanceItemEntity>,
        serviceHistory: List<ServiceHistoryEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT_ID)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAtMillis", nowMillis)
            put("settings", serializeSettings(settings))
            put(
                "maintenanceItems",
                JSONArray().apply {
                    maintenanceItems.take(MAX_ITEMS).forEach { item ->
                        put(
                            JSONObject().apply {
                                put("id", item.id)
                                put("titleAr", item.titleAr)
                                put("subtitleAr", item.subtitleAr)
                                put("intervalKm", item.intervalKm)
                                put("lastServiceKm", item.lastServiceKm)
                                put("lastServiceDateMillis", item.lastServiceDateMillis)
                                put("sortOrder", item.sortOrder)
                                put("isCustom", item.isCustom)
                            }
                        )
                    }
                }
            )
            put(
                "serviceHistory",
                JSONArray().apply {
                    serviceHistory.take(MAX_HISTORY).forEach { entry ->
                        put(
                            JSONObject().apply {
                                put("itemId", entry.itemId)
                                put("itemTitleAr", entry.itemTitleAr)
                                put("odometerKm", entry.odometerKm)
                                put("serviceDateMillis", entry.serviceDateMillis)
                                put("notes", entry.notes)
                            }
                        )
                    }
                }
            )
        }
        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<CockpitBackupPayload> {
        val bytes = rawJson.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("ملف النسخة الاحتياطية فارغ."))
        }
        if (bytes.size > MAX_BACKUP_BYTES) {
            return Result.failure(IllegalArgumentException("حجم الملف أكبر من الحد المسموح (512 كيلوبايت)."))
        }
        return try {
            val root = JSONObject(rawJson)
            val format = root.optString("format", "")
            if (format != BACKUP_FORMAT_ID) {
                return Result.failure(IllegalArgumentException("هذا الملف ليس نسخة احتياطية صالحة لتطبيق الشاشة."))
            }
            val version = root.optInt("schemaVersion", 0)
            if (version < 1 || version > SCHEMA_VERSION) {
                return Result.failure(IllegalArgumentException("إصدار النسخة الاحتياطية غير مدعوم (v$version)."))
            }
            val settingsObj = root.optJSONObject("settings")
                ?: return Result.failure(IllegalArgumentException("بيانات الإعدادات مفقودة في الملف."))

            val settings = parseSettings(settingsObj)
            val itemsArray = root.optJSONArray("maintenanceItems") ?: JSONArray()
            val parsedItems = mutableListOf<MaintenanceItemEntity>()
            val seenIds = mutableSetOf<String>()
            for (i in 0 until itemsArray.length().coerceAtMost(MAX_ITEMS)) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim().take(64)
                val title = obj.optString("titleAr", "").trim().take(80)
                if (id.isEmpty() || title.isEmpty() || !seenIds.add(id)) continue
                val rawLastKm = obj.optDouble("lastServiceKm", 0.0)
                val safeLastKm = if (rawLastKm.isFinite() && rawLastKm >= 0.0) rawLastKm else 0.0
                parsedItems.add(
                    MaintenanceItemEntity(
                        id = id,
                        titleAr = title,
                        subtitleAr = obj.optString("subtitleAr", "").trim().take(120),
                        intervalKm = obj.optInt("intervalKm", 10_000).coerceIn(500, 200_000),
                        lastServiceKm = safeLastKm,
                        lastServiceDateMillis = obj.optLong("lastServiceDateMillis", 0L).coerceAtLeast(0L),
                        sortOrder = obj.optInt("sortOrder", i + 1).coerceIn(0, 1000),
                        isCustom = obj.optBoolean("isCustom", false)
                    )
                )
            }

            val historyArray = root.optJSONArray("serviceHistory") ?: JSONArray()
            val parsedHistory = mutableListOf<ServiceHistoryEntity>()
            for (i in 0 until historyArray.length().coerceAtMost(MAX_HISTORY)) {
                val obj = historyArray.optJSONObject(i) ?: continue
                val itemId = obj.optString("itemId", "").trim().take(64)
                val itemTitle = obj.optString("itemTitleAr", "").trim().take(80)
                if (itemId.isEmpty() || itemTitle.isEmpty()) continue
                val rawOdo = obj.optDouble("odometerKm", 0.0)
                val safeOdo = if (rawOdo.isFinite() && rawOdo >= 0.0) rawOdo else 0.0
                parsedHistory.add(
                    ServiceHistoryEntity(
                        id = 0L,
                        itemId = itemId,
                        itemTitleAr = itemTitle,
                        odometerKm = safeOdo,
                        serviceDateMillis = obj.optLong("serviceDateMillis", 0L).coerceAtLeast(0L),
                        notes = obj.optString("notes", "").trim().take(240)
                    )
                )
            }

            Result.success(
                CockpitBackupPayload(
                    schemaVersion = version,
                    exportedAtMillis = root.optLong("exportedAtMillis", 0L).coerceAtLeast(0L),
                    settings = settings,
                    maintenanceItems = parsedItems,
                    serviceHistory = parsedHistory
                )
            )
        } catch (_: Exception) {
            Result.failure(IllegalArgumentException("تعذر قراءة ملف النسخة الاحتياطية — تأكد أنه ملف JSON سليم."))
        }
    }

    suspend fun writeToUri(context: Context, uri: Uri, jsonContent: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val bytes = jsonContent.toByteArray(Charsets.UTF_8)
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: return@withContext Result.failure(IllegalStateException("تعذر فتح ملف الحفظ."))
                stream.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                Result.success(Unit)
            } catch (_: Exception) {
                Result.failure(IllegalStateException("فشل حفظ ملف النسخة الاحتياطية في الموقع المختار."))
            }
        }

    suspend fun readBoundedFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalStateException("تعذر قراءة الملف المختار."))
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var totalRead = 0
                stream.use { input ->
                    while (true) {
                        val count = input.read(buffer)
                        if (count <= 0) break
                        totalRead += count
                        if (totalRead > MAX_BACKUP_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("حجم الملف أكبر من الحد المسموح (512 كيلوبايت).")
                            )
                        }
                        output.write(buffer, 0, count)
                    }
                }
                Result.success(output.toString(Charsets.UTF_8.name()))
            } catch (_: Exception) {
                Result.failure(IllegalStateException("تعذر فتح ملف النسخة الاحتياطية."))
            }
        }

    private fun serializeSettings(s: CockpitSettings): JSONObject = JSONObject().apply {
        put("odometerKm", s.odometerKm)
        put("tripKm", s.tripKm)
        put("tripBKm", s.tripBKm)
        put("tripElapsedSeconds", s.tripElapsedSeconds)
        put("backgroundScene", s.backgroundScene.id)
        put("uiStylePreset", s.uiStylePreset.id)
        put("accentTheme", s.accentTheme.id)
        put("speedometerStyle", s.speedometerStyle.id)
        put("speedometerSize", s.speedometerSize.id)
        put("speedometerBarColorPreset", s.speedometerBarColorPreset.id)
        put("eyeComfortLevel", s.eyeComfortLevel.toDouble())
        put("selectedCityId", s.selectedCityId)
        put("tirePressureUnit", s.tirePressureUnit.id)
        put("speedLimitKmh", s.speedLimitKmh)
        put("screenDimensionMode", s.screenDimensionMode.id)
        put("autoUiScale", s.autoUiScale)
        put("manualUiScale", s.manualUiScale.toDouble())
        put("vehicleName", s.vehicleName)
        put("hudBackgroundStyle", s.hudBackgroundStyle.id)
        put("hudBackgroundAlpha", s.hudBackgroundAlpha.toDouble())
        put("tabBackgroundAlpha", s.tabBackgroundAlpha.toDouble())
        put("fontFamilyPreset", s.fontFamilyPreset.id)
        put("fontScaleMultiplier", s.fontScaleMultiplier.toDouble())
        put("boldTextEnabled", s.boldTextEnabled)
        put("fontColorPreset", s.fontColorPreset.id)
        put("gpsAutoSpeedLimit", s.gpsAutoSpeedLimit)
        put("overspeedAlertEnabled", s.overspeedAlertEnabled)
        put("speedAlertSoundEnabled", s.speedAlertSoundEnabled)
        put("engineTempWarningC", s.engineTempWarningC)
        put("gearboxTempWarningC", s.gearboxTempWarningC)
        put("tirePressureAlertPsi", s.tirePressureAlertPsi)
        put("selectedVehicleBrandId", s.selectedVehicleBrandId)
        put("selectedVehicleModelId", s.selectedVehicleModelId)
        put("selectedVehicleVariantAr", s.selectedVehicleVariantAr)
        put("selectedVehicleColorId", s.selectedVehicleColorId)
        put("carReactiveDrivingEffectsEnabled", s.carReactiveDrivingEffectsEnabled)
        put("weatherIconStyle", s.weatherIconStyle.id)
        put("weatherScreenEffectStyle", s.weatherScreenEffectStyle.id)
        put("smartTipsEnabled", s.smartTipsEnabled)
        put("smartTipsAiAutoEnabled", s.smartTipsAiAutoEnabled)
        put("smartTipsAutoIntervalMinutes", s.smartTipsAutoIntervalMinutes)
        put("athkarStartupEnabled", s.athkarStartupEnabled)
        put("athkarScreenToggleAudioEnabled", s.athkarScreenToggleAudioEnabled)
        put("athkarScreenBannerEnabled", s.athkarScreenBannerEnabled)
        put("obdAutoConnect", s.obdAutoConnect)
        put("obdAdapterType", s.obdAdapterType.id)
        put("obdWifiHost", s.obdWifiHost)
        put("obdWifiPort", s.obdWifiPort)
        put("cachedTcuHeader", s.cachedTcuHeader)
        put("cachedTcuRxFilter", s.cachedTcuRxFilter)
        put("cachedTcuPid", s.cachedTcuPid)
        put("speedCalibrationPercent", s.speedCalibrationPercent.toDouble())
        put("speedCalibrationOffsetKmh", s.speedCalibrationOffsetKmh)
        put("lightSourceMode", com.example.data.preferences.HeadlightSourceMode.normalizeId(s.lightSourceMode))
        put("obdTurnSignalSyncEnabled", s.obdTurnSignalSyncEnabled)
        put("canbusListenerEnabled", s.canbusListenerEnabled)
        put("vehicleVin", s.vehicleVin)
        put("vinDecodedMake", s.vinDecodedMake)
        put("vinDecodedModel", s.vinDecodedModel)
        put("vinDecodedYear", s.vinDecodedYear)
        put("vinDecodedEngine", s.vinDecodedEngine)
        put("vinDecodedCountry", s.vinDecodedCountry)
        put("autoDayNightEnabled", s.autoDayNightEnabled)
        put("autoNightEyeComfortLevel", s.autoNightEyeComfortLevel.toDouble())
        put("autoDayNightSwitchBackground", s.autoDayNightSwitchBackground)
        put("autoDayBackgroundScene", s.autoDayBackgroundScene.id)
        put("autoNightBackgroundScene", s.autoNightBackgroundScene.id)
        put("solarDayBrightness", s.solarDayBrightness.toDouble())
        put("solarNightBrightness", s.solarNightBrightness.toDouble())
        put("istimaraExpiryIso", s.istimaraExpiryIso)
        put("insuranceExpiryIso", s.insuranceExpiryIso)
        put("fahasExpiryIso", s.fahasExpiryIso)
        put("travelRestReminderEnabled", s.travelRestReminderEnabled)
        put("travelRestIntervalMinutes", s.travelRestIntervalMinutes)
        put("offRoadPitchOffsetDeg", s.offRoadPitchOffsetDeg.toDouble())
        put("offRoadRollOffsetDeg", s.offRoadRollOffsetDeg.toDouble())
        put("offRoadRefGx", s.offRoadRefGx.toDouble())
        put("offRoadRefGy", s.offRoadRefGy.toDouble())
        put("offRoadRefGz", s.offRoadRefGz.toDouble())
        put("inclinometerSwapAxes", s.inclinometerSwapAxes)
        put("inclinometerInvertPitch", s.inclinometerInvertPitch)
        put("inclinometerInvertRoll", s.inclinometerInvertRoll)
        put("inclinometerRollWarningDeg", s.inclinometerRollWarningDeg.toDouble())
        put("inclinometerRollDangerDeg", s.inclinometerRollDangerDeg.toDouble())
        put("inclinometerPitchDangerDeg", s.inclinometerPitchDangerDeg.toDouble())
        put("inclinometerAudibleAlertEnabled", s.inclinometerAudibleAlertEnabled)
        put("btTiltLastDeviceAddress", s.btTiltLastDeviceAddress)
        put("btTiltLastDeviceName", s.btTiltLastDeviceName)
        put("btTiltLastDeviceIsBle", s.btTiltLastDeviceIsBle)
        s.homeLatitude?.let { put("homeLatitude", it) }
        s.homeLongitude?.let { put("homeLongitude", it) }
        s.campLatitude?.let { put("campLatitude", it) }
        s.campLongitude?.let { put("campLongitude", it) }
        put("campLabelAr", s.campLabelAr)
        put("roadHazardsJson", s.roadHazardsJson.take(65_536))
        put("roadHazardRadarEnabled", s.roadHazardRadarEnabled)
        put("roadHazardVoiceEnabled", s.roadHazardVoiceEnabled)
        put("roadHazardBackOffsetEnabled", s.roadHazardBackOffsetEnabled)
        put("visibleDockTabs", JSONArray(s.visibleDockTabs))
    }

    private fun parseSettings(o: JSONObject): CockpitSettings {
        val defaults = CockpitSettings()
        fun safeDouble(key: String, fallback: Double): Double {
            val v = o.optDouble(key, fallback)
            return if (v.isFinite()) v else fallback
        }
        fun safeFloat(key: String, fallback: Float): Float {
            val v = o.optDouble(key, fallback.toDouble()).toFloat()
            return if (v.isFinite()) v else fallback
        }
        fun safeIsoDate(key: String): String {
            val raw = o.optString(key, "").trim().take(10)
            return if (VehicleDocumentsEvaluator.parseIsoDateToEpochDay(raw) != null) raw else ""
        }

        val homeLat = if (o.has("homeLatitude") && !o.isNull("homeLatitude")) o.optDouble("homeLatitude", Double.NaN) else Double.NaN
        val homeLon = if (o.has("homeLongitude") && !o.isNull("homeLongitude")) o.optDouble("homeLongitude", Double.NaN) else Double.NaN
        val validHome = homeLat.isFinite() && homeLon.isFinite() && homeLat in -90.0..90.0 && homeLon in -180.0..180.0

        val campLat = if (o.has("campLatitude") && !o.isNull("campLatitude")) o.optDouble("campLatitude", Double.NaN) else Double.NaN
        val campLon = if (o.has("campLongitude") && !o.isNull("campLongitude")) o.optDouble("campLongitude", Double.NaN) else Double.NaN
        val validCamp = campLat.isFinite() && campLon.isFinite() && campLat in -90.0..90.0 && campLon in -180.0..180.0

        val dockList = o.optJSONArray("visibleDockTabs")?.let { arr ->
            val list = mutableListOf<String>()
            for (i in 0 until arr.length().coerceAtMost(20)) {
                arr.optString(i, "").takeIf { it.isNotBlank() }?.let { list.add(it) }
            }
            normalizeDockKeys(list).takeIf { it.isNotEmpty() }
        } ?: defaults.visibleDockTabs

        val rawWifiHost = o.optString("obdWifiHost", defaults.obdWifiHost).trim()

        return defaults.copy(
            odometerKm = safeDouble("odometerKm", defaults.odometerKm).coerceAtLeast(0.0),
            tripKm = safeDouble("tripKm", defaults.tripKm).coerceAtLeast(0.0),
            tripBKm = safeDouble("tripBKm", defaults.tripBKm).coerceAtLeast(0.0),
            tripElapsedSeconds = o.optLong("tripElapsedSeconds", defaults.tripElapsedSeconds).coerceAtLeast(0L),
            backgroundScene = CockpitBackgroundScene.fromId(o.optString("backgroundScene", defaults.backgroundScene.id)),
            uiStylePreset = CockpitUiStylePreset.fromId(o.optString("uiStylePreset", defaults.uiStylePreset.id)),
            accentTheme = CockpitAccentTheme.fromId(o.optString("accentTheme", defaults.accentTheme.id)),
            speedometerStyle = SpeedometerStyle.fromId(o.optString("speedometerStyle", defaults.speedometerStyle.id)),
            speedometerSize = SpeedometerSize.fromId(o.optString("speedometerSize", defaults.speedometerSize.id)),
            speedometerBarColorPreset = SpeedometerBarColorPreset.fromId(o.optString("speedometerBarColorPreset", defaults.speedometerBarColorPreset.id)),
            eyeComfortLevel = safeFloat("eyeComfortLevel", defaults.eyeComfortLevel).coerceIn(0f, 0.5f),
            selectedCityId = o.optString("selectedCityId", defaults.selectedCityId).trim().take(32).ifBlank { "riyadh" },
            tirePressureUnit = TirePressureUnit.fromId(o.optString("tirePressureUnit", defaults.tirePressureUnit.id)),
            speedLimitKmh = o.optInt("speedLimitKmh", defaults.speedLimitKmh).coerceIn(40, 200),
            screenDimensionMode = ScreenDimensionMode.fromId(o.optString("screenDimensionMode", defaults.screenDimensionMode.id)),
            autoUiScale = o.optBoolean("autoUiScale", defaults.autoUiScale),
            manualUiScale = safeFloat("manualUiScale", defaults.manualUiScale).coerceIn(0.82f, 1.20f),
            vehicleName = o.optString("vehicleName", defaults.vehicleName).trim().take(48).ifBlank { defaults.vehicleName },
            hudBackgroundStyle = HudBackgroundStyle.fromId(o.optString("hudBackgroundStyle", defaults.hudBackgroundStyle.id)),
            hudBackgroundAlpha = safeFloat("hudBackgroundAlpha", defaults.hudBackgroundAlpha).coerceIn(0.05f, 0.85f),
            tabBackgroundAlpha = safeFloat("tabBackgroundAlpha", defaults.tabBackgroundAlpha).coerceIn(0.05f, 0.88f),
            fontFamilyPreset = CockpitFontFamilyPreset.fromId(o.optString("fontFamilyPreset", defaults.fontFamilyPreset.id)),
            fontScaleMultiplier = safeFloat("fontScaleMultiplier", defaults.fontScaleMultiplier).coerceIn(0.92f, 1.36f),
            boldTextEnabled = o.optBoolean("boldTextEnabled", defaults.boldTextEnabled),
            fontColorPreset = CockpitTextColorPreset.fromId(o.optString("fontColorPreset", defaults.fontColorPreset.id)),
            gpsAutoSpeedLimit = o.optBoolean("gpsAutoSpeedLimit", defaults.gpsAutoSpeedLimit),
            overspeedAlertEnabled = o.optBoolean("overspeedAlertEnabled", defaults.overspeedAlertEnabled),
            speedAlertSoundEnabled = o.optBoolean("speedAlertSoundEnabled", defaults.speedAlertSoundEnabled),
            engineTempWarningC = o.optInt("engineTempWarningC", defaults.engineTempWarningC).coerceIn(80, 130),
            gearboxTempWarningC = o.optInt("gearboxTempWarningC", defaults.gearboxTempWarningC).coerceIn(80, 130),
            tirePressureAlertPsi = o.optInt("tirePressureAlertPsi", defaults.tirePressureAlertPsi).coerceIn(18, 29),
            selectedVehicleBrandId = VehicleBrand.fromId(o.optString("selectedVehicleBrandId", defaults.selectedVehicleBrandId)).id,
            selectedVehicleModelId = resolveVehicleModel(o.optString("selectedVehicleModelId", defaults.selectedVehicleModelId)).id,
            selectedVehicleVariantAr = o.optString("selectedVehicleVariantAr", defaults.selectedVehicleVariantAr).trim().take(48).ifBlank { defaults.selectedVehicleVariantAr },
            selectedVehicleColorId = VehicleColorOption.fromId(o.optString("selectedVehicleColorId", defaults.selectedVehicleColorId)).id,
            carReactiveDrivingEffectsEnabled = o.optBoolean(
                "carReactiveDrivingEffectsEnabled",
                defaults.carReactiveDrivingEffectsEnabled
            ),
            weatherIconStyle = WeatherIconStyle.fromId(o.optString("weatherIconStyle", defaults.weatherIconStyle.id)),
            weatherScreenEffectStyle = WeatherScreenEffectStyle.fromId(o.optString("weatherScreenEffectStyle", defaults.weatherScreenEffectStyle.id)),
            smartTipsEnabled = o.optBoolean("smartTipsEnabled", defaults.smartTipsEnabled),
            smartTipsAiAutoEnabled = o.optBoolean("smartTipsAiAutoEnabled", defaults.smartTipsAiAutoEnabled),
            smartTipsAutoIntervalMinutes = o.optInt("smartTipsAutoIntervalMinutes", defaults.smartTipsAutoIntervalMinutes).coerceIn(5, 120),
            athkarStartupEnabled = o.optBoolean("athkarStartupEnabled", defaults.athkarStartupEnabled),
            athkarScreenToggleAudioEnabled = o.optBoolean("athkarScreenToggleAudioEnabled", defaults.athkarScreenToggleAudioEnabled),
            athkarScreenBannerEnabled = o.optBoolean("athkarScreenBannerEnabled", defaults.athkarScreenBannerEnabled),
            obdAutoConnect = o.optBoolean("obdAutoConnect", defaults.obdAutoConnect),
            obdAdapterType = ObdAdapterType.fromId(o.optString("obdAdapterType", defaults.obdAdapterType.id)),
            obdWifiHost = rawWifiHost.takeIf(::isValidObdWifiHost) ?: defaults.obdWifiHost,
            obdWifiPort = o.optInt("obdWifiPort", defaults.obdWifiPort).coerceIn(1, 65535),
            cachedTcuHeader = o.optString("cachedTcuHeader", "").trim().uppercase().take(8),
            cachedTcuRxFilter = o.optString("cachedTcuRxFilter", "").trim().uppercase().take(8),
            cachedTcuPid = o.optString("cachedTcuPid", "").trim().uppercase().take(12),
            speedCalibrationPercent = safeFloat("speedCalibrationPercent", 0f).coerceIn(-10f, 10f),
            speedCalibrationOffsetKmh = o.optInt("speedCalibrationOffsetKmh", 0).coerceIn(-8, 8),
            lightSourceMode = com.example.data.preferences.HeadlightSourceMode.normalizeId(
                o.optString("lightSourceMode", defaults.lightSourceMode)
            ),
            obdTurnSignalSyncEnabled = o.optBoolean("obdTurnSignalSyncEnabled", defaults.obdTurnSignalSyncEnabled),
            canbusListenerEnabled = o.optBoolean("canbusListenerEnabled", defaults.canbusListenerEnabled),
            vehicleVin = o.optString("vehicleVin", "").trim().take(17),
            vinDecodedMake = o.optString("vinDecodedMake", "").trim().take(48),
            vinDecodedModel = o.optString("vinDecodedModel", "").trim().take(48),
            vinDecodedYear = o.optString("vinDecodedYear", "").trim().take(8),
            vinDecodedEngine = o.optString("vinDecodedEngine", "").trim().take(64),
            vinDecodedCountry = o.optString("vinDecodedCountry", "").trim().take(40),
            autoDayNightEnabled = o.optBoolean("autoDayNightEnabled", defaults.autoDayNightEnabled),
            autoNightEyeComfortLevel = safeFloat("autoNightEyeComfortLevel", defaults.autoNightEyeComfortLevel).coerceIn(0.10f, 0.50f),
            autoDayNightSwitchBackground = o.optBoolean("autoDayNightSwitchBackground", defaults.autoDayNightSwitchBackground),
            autoDayBackgroundScene = CockpitBackgroundScene.fromId(o.optString("autoDayBackgroundScene", defaults.autoDayBackgroundScene.id)),
            autoNightBackgroundScene = CockpitBackgroundScene.fromId(o.optString("autoNightBackgroundScene", defaults.autoNightBackgroundScene.id)),
            solarDayBrightness = safeFloat("solarDayBrightness", defaults.solarDayBrightness).coerceIn(0.25f, 1.0f),
            solarNightBrightness = safeFloat("solarNightBrightness", defaults.solarNightBrightness).coerceIn(0.15f, 0.85f),
            istimaraExpiryIso = safeIsoDate("istimaraExpiryIso"),
            insuranceExpiryIso = safeIsoDate("insuranceExpiryIso"),
            fahasExpiryIso = safeIsoDate("fahasExpiryIso"),
            travelRestReminderEnabled = o.optBoolean("travelRestReminderEnabled", defaults.travelRestReminderEnabled),
            travelRestIntervalMinutes = o.optInt("travelRestIntervalMinutes", defaults.travelRestIntervalMinutes).coerceIn(30, 240),
            offRoadPitchOffsetDeg = safeFloat("offRoadPitchOffsetDeg", 0f).coerceIn(-85f, 85f),
            offRoadRollOffsetDeg = safeFloat("offRoadRollOffsetDeg", 0f).coerceIn(-85f, 85f),
            offRoadRefGx = safeFloat("offRoadRefGx", 0f).coerceIn(-25f, 25f),
            offRoadRefGy = safeFloat("offRoadRefGy", 0f).coerceIn(-25f, 25f),
            offRoadRefGz = safeFloat("offRoadRefGz", 0f).coerceIn(-25f, 25f),
            inclinometerSwapAxes = o.optBoolean("inclinometerSwapAxes", defaults.inclinometerSwapAxes),
            inclinometerInvertPitch = o.optBoolean("inclinometerInvertPitch", defaults.inclinometerInvertPitch),
            inclinometerInvertRoll = o.optBoolean("inclinometerInvertRoll", defaults.inclinometerInvertRoll),
            inclinometerRollWarningDeg = safeFloat("inclinometerRollWarningDeg", defaults.inclinometerRollWarningDeg).coerceIn(10f, 35f),
            inclinometerRollDangerDeg = safeFloat("inclinometerRollDangerDeg", defaults.inclinometerRollDangerDeg).coerceIn(15f, 42f),
            inclinometerPitchDangerDeg = safeFloat("inclinometerPitchDangerDeg", defaults.inclinometerPitchDangerDeg).coerceIn(15f, 42f),
            inclinometerAudibleAlertEnabled = o.optBoolean("inclinometerAudibleAlertEnabled", defaults.inclinometerAudibleAlertEnabled),
            offRoadTiltAudioAlarmEnabled = o.optBoolean("inclinometerAudibleAlertEnabled", defaults.offRoadTiltAudioAlarmEnabled),
            btTiltLastDeviceAddress = o.optString("btTiltLastDeviceAddress", "").trim().take(32),
            btTiltLastDeviceName = o.optString("btTiltLastDeviceName", "").trim().take(64),
            btTiltLastDeviceIsBle = o.optBoolean("btTiltLastDeviceIsBle", false),
            homeLatitude = if (validHome) homeLat else null,
            homeLongitude = if (validHome) homeLon else null,
            campLatitude = if (validCamp) campLat else null,
            campLongitude = if (validCamp) campLon else null,
            campLabelAr = o.optString("campLabelAr", defaults.campLabelAr).trim().take(40).ifBlank { defaults.campLabelAr },
            roadHazardsJson = o.optString("roadHazardsJson", "").take(65_536),
            roadHazardRadarEnabled = o.optBoolean("roadHazardRadarEnabled", defaults.roadHazardRadarEnabled),
            roadHazardVoiceEnabled = o.optBoolean("roadHazardVoiceEnabled", defaults.roadHazardVoiceEnabled),
            roadHazardBackOffsetEnabled = o.optBoolean("roadHazardBackOffsetEnabled", defaults.roadHazardBackOffsetEnabled),
            visibleDockTabs = dockList
        )
    }
}
