package com.example.ui

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.apps.DeviceAppsLoader
import com.example.data.apps.InstalledAppInfo
import com.example.data.audio.CarAudioEngine
import com.example.data.audio.MusicPlayerState
import com.example.data.local.AppDatabase
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.MaintenanceRepository
import com.example.data.local.ServiceHistoryEntity
import com.example.data.preferences.CockpitPreferencesRepository
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.ScreenDimensionMode
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.TirePressureUnit
import com.example.data.telemetry.SystemConnectivityMonitor
import com.example.data.telemetry.SystemConnectivityState
import com.example.data.telemetry.VehicleTelemetryManager
import com.example.data.telemetry.VehicleTelemetryState
import com.example.data.weather.WeatherPresets
import com.example.data.weather.WeatherService
import com.example.data.weather.WeatherUiState
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CockpitAccentTheme
import com.example.ui.theme.CockpitBackgroundScene
import com.example.ui.theme.ReadyThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CockpitDestination(val route: String, val labelAr: String) {
    COCKPIT("cockpit", "الرئيسية"),
    APPS("apps", "التطبيقات"),
    NAVIGATION("navigation", "الخرائط"),
    MEDIA("media", "الموسيقى"),
    MAINTENANCE("maintenance", "الصيانة"),
    VEHICLE("vehicle", "السيارة"),
    CUSTOMIZE("customize", "الإعدادات")
}

data class MaintenanceCardModel(
    val entity: MaintenanceItemEntity,
    val distanceDrivenKm: Double,
    val remainingKm: Double,
    val consumedPercent: Int,
    val remainingPercent: Int
) {
    val statusLevel: MaintenanceStatusLevel
        get() = when {
            consumedPercent >= 90 -> MaintenanceStatusLevel.CRITICAL
            consumedPercent >= 75 -> MaintenanceStatusLevel.WARNING
            else -> MaintenanceStatusLevel.OPTIMAL
        }
}

enum class MaintenanceStatusLevel { OPTIMAL, WARNING, CRITICAL }

data class ClockDateState(
    val timeText: String = "00:00",
    val periodAr: String = "ص",
    val dateTextAr: String = ""
)

data class CockpitUiState(
    val settings: CockpitSettings = CockpitSettings(),
    val telemetry: VehicleTelemetryState = VehicleTelemetryState(),
    val connectivity: SystemConnectivityState = SystemConnectivityState(),
    val music: MusicPlayerState = MusicPlayerState(),
    val weather: WeatherUiState = WeatherUiState.Loading,
    val clockDate: ClockDateState = ClockDateState(),
    val maintenanceCards: List<MaintenanceCardModel> = emptyList(),
    val serviceHistory: List<ServiceHistoryEntity> = emptyList(),
    val deviceApps: List<InstalledAppInfo> = emptyList(),
    val isDeviceAppsLoading: Boolean = true,
    val hasLocationPermission: Boolean = false
)

class CockpitViewModel(application: Application) : AndroidViewModel(application) {
    private val prefsRepo = CockpitPreferencesRepository(application)
    private val db = AppDatabase.getInstance(application)
    private val maintenanceRepo = MaintenanceRepository(db.maintenanceDao())
    private val weatherService = WeatherService()
    private val audioEngine = CarAudioEngine(application, viewModelScope)
    private val connectivityMonitor = SystemConnectivityMonitor(application)

    private val telemetryManager = VehicleTelemetryManager(
        context = application,
        scope = viewModelScope,
        onDistanceTraveledKm = { delta ->
            viewModelScope.launch { prefsRepo.addDistanceKm(delta) }
        }
    )

    private val weatherFlow = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    private val clockFlow = MutableStateFlow(buildClockDateState())
    private val locationPermissionFlow = MutableStateFlow(false)
    private val deviceAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val deviceAppsLoadingFlow = MutableStateFlow(true)
    private var toneGenerator: ToneGenerator? = null
    private var lastHandledStreetEventId: Long = 0L
    private var lastOverspeedBeepMillis: Long = 0L
    private var wasOverSpeedLimit: Boolean = false

    val uiState: StateFlow<CockpitUiState> = combine(
        prefsRepo.settingsFlow,
        telemetryManager.state,
        connectivityMonitor.state,
        audioEngine.state,
        weatherFlow,
        clockFlow,
        maintenanceRepo.maintenanceItems,
        maintenanceRepo.serviceHistory,
        locationPermissionFlow,
        deviceAppsFlow,
        deviceAppsLoadingFlow
    ) { values ->
        val settings = values[0] as CockpitSettings
        val telemetry = values[1] as VehicleTelemetryState
        val connectivity = values[2] as SystemConnectivityState
        val music = values[3] as MusicPlayerState
        val weather = values[4] as WeatherUiState
        val clockDate = values[5] as ClockDateState
        @Suppress("UNCHECKED_CAST")
        val items = values[6] as List<MaintenanceItemEntity>
        @Suppress("UNCHECKED_CAST")
        val history = values[7] as List<ServiceHistoryEntity>
        val hasPerm = values[8] as Boolean
        @Suppress("UNCHECKED_CAST")
        val apps = values[9] as List<InstalledAppInfo>
        val appsLoading = values[10] as Boolean

        val cards = items.map { item ->
            val driven = (settings.odometerKm - item.lastServiceKm).coerceAtLeast(0.0)
            val remaining = (item.intervalKm - driven).coerceAtLeast(0.0)
            val consumed = ((driven / item.intervalKm.toDouble()) * 100.0).toInt().coerceIn(0, 100)
            val remainPct = (100 - consumed).coerceIn(0, 100)
            MaintenanceCardModel(
                entity = item,
                distanceDrivenKm = driven,
                remainingKm = remaining,
                consumedPercent = consumed,
                remainingPercent = remainPct
            )
        }

        CockpitUiState(
            settings = settings,
            telemetry = telemetry,
            connectivity = connectivity,
            music = music,
            weather = weather,
            clockDate = clockDate,
            maintenanceCards = cards,
            serviceHistory = history,
            deviceApps = apps,
            isDeviceAppsLoading = appsLoading,
            hasLocationPermission = hasPerm
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CockpitUiState()
    )

    init {
        startClockTicker()
        observeSpeedAndStreetAlerts()
        viewModelScope.launch(Dispatchers.IO) {
            connectivityMonitor.startMonitoring()
            telemetryManager.startCompassUpdates()
            val initialSettings = prefsRepo.settingsFlow.first()
            maintenanceRepo.ensureSeeded(initialSettings.odometerKm)
            delay(180L)
            refreshDeviceApps()
            refreshWeather()
        }
    }

    private fun observeSpeedAndStreetAlerts() {
        viewModelScope.launch(Dispatchers.Default) {
            combine(prefsRepo.settingsFlow, telemetryManager.state) { settings, telemetry ->
                settings to telemetry
            }.collect { (settings, telemetry) ->
                val soundEnabled = settings.speedAlertSoundEnabled
                val effectiveLimit = if (settings.gpsAutoSpeedLimit && telemetry.gpsRoadSpeedLimitKmh != null) {
                    telemetry.gpsRoadSpeedLimitKmh
                } else {
                    settings.speedLimitKmh
                }

                // Audible chime when entering a newly detected street
                if (telemetry.streetEntryEventId > lastHandledStreetEventId) {
                    lastHandledStreetEventId = telemetry.streetEntryEventId
                    if (soundEnabled && telemetry.showStreetEntryAlert && telemetry.currentStreetName != null) {
                        playToneSafe(ToneGenerator.TONE_PROP_BEEP2, 160)
                    }
                }

                // Audible warning alert when exceeding speed limit (on threshold crossing + throttled repeat every 5s)
                val isOver = telemetry.speedKmh > effectiveLimit && telemetry.speedKmh > 0
                val now = System.currentTimeMillis()
                if (isOver) {
                    if ((!wasOverSpeedLimit || now - lastOverspeedBeepMillis >= 5000L) && soundEnabled) {
                        lastOverspeedBeepMillis = now
                        playToneSafe(ToneGenerator.TONE_PROP_ACK, 220)
                    }
                }
                wasOverSpeedLimit = isOver
            }
        }
    }

    private fun playToneSafe(toneType: Int, durationMs: Int) {
        try {
            val tg = toneGenerator ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75).also {
                toneGenerator = it
            }
            tg.startTone(toneType, durationMs)
        } catch (_: Exception) {
        }
    }

    fun refreshDeviceApps() {
        viewModelScope.launch {
            deviceAppsLoadingFlow.value = true
            deviceAppsFlow.value = DeviceAppsLoader.loadInstalledApps(getApplication())
            deviceAppsLoadingFlow.value = false
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                clockFlow.value = buildClockDateState()
                delay(1000L)
            }
        }
    }

    private fun buildClockDateState(): ClockDateState {
        val now = Date()
        val arLocale = Locale("ar")
        val timeFmt = SimpleDateFormat("hh:mm", Locale.US)
        val amPmFmt = SimpleDateFormat("a", Locale.US)
        val dateFmt = SimpleDateFormat("EEEE، d MMMM yyyy", arLocale)
        val isAm = amPmFmt.format(now).equals("AM", ignoreCase = true)
        return ClockDateState(
            timeText = timeFmt.format(now),
            periodAr = if (isAm) "ص" else "م",
            dateTextAr = dateFmt.format(now)
        )
    }

    fun onLocationPermissionResult(granted: Boolean) {
        locationPermissionFlow.value = granted
        if (granted) {
            telemetryManager.startGpsUpdates()
            refreshWeather()
        }
    }

    fun refreshWeather() {
        viewModelScope.launch {
            val settings = prefsRepo.settingsFlow.first()
            val tel = telemetryManager.state.value
            val presetCity = WeatherPresets.findById(settings.selectedCityId)
            val useGps = settings.selectedCityId == "gps" && tel.latitude != null && tel.longitude != null

            val lat = if (useGps) tel.latitude!! else presetCity.lat
            val lon = if (useGps) tel.longitude!! else presetCity.lon
            val label = if (useGps) "موقعي الحالي" else presetCity.nameAr

            weatherFlow.value = WeatherUiState.Loading
            weatherFlow.value = weatherService.fetchCurrentWeather(lat, lon, label, useGps)
        }
    }

    fun selectWeatherCity(cityId: String) {
        viewModelScope.launch {
            prefsRepo.setSelectedCityId(cityId)
            refreshWeather()
        }
    }

    // Telemetry & Drive Controls
    fun toggleDemoSimulation() = telemetryManager.toggleDemoSimulation()
    fun toggleLowTirePressureDemo() = telemetryManager.toggleLowTirePressureDemo()

    // Mileage & Maintenance
    fun updateOdometer(newKm: Double) {
        viewModelScope.launch { prefsRepo.setOdometerKm(newKm) }
    }

    fun addDemoMileage(km: Double) {
        viewModelScope.launch { prefsRepo.addDistanceKm(km) }
    }

    fun resetTripMeter() {
        viewModelScope.launch { prefsRepo.resetTrip() }
    }

    fun resetTripBMeter() {
        viewModelScope.launch { prefsRepo.resetTripB() }
    }

    fun resetAllTripMeters() {
        viewModelScope.launch { prefsRepo.resetAllTripMeters() }
    }

    fun resetAllMetersIncludingOdometer() {
        viewModelScope.launch { prefsRepo.resetAllMetersIncludingOdometer() }
    }

    fun setTripCustomScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setTripCustomScale(scale) }
    }

    fun setDockTabVisible(route: String, visible: Boolean) {
        viewModelScope.launch { prefsRepo.setDockTabVisible(route, visible) }
    }

    fun moveDockTab(route: String, delta: Int) {
        viewModelScope.launch { prefsRepo.moveDockTab(route, delta) }
    }

    fun setHomeWidgetVisible(widgetKey: String, visible: Boolean) {
        viewModelScope.launch { prefsRepo.setHomeWidgetVisible(widgetKey, visible) }
    }

    fun setTopIconVisible(iconKey: String, visible: Boolean) {
        viewModelScope.launch { prefsRepo.setTopIconVisible(iconKey, visible) }
    }

    fun resetLayoutToDefault() {
        viewModelScope.launch { prefsRepo.resetLayoutToDefault() }
    }

    fun resetMaintenanceItem(item: MaintenanceItemEntity, notes: String) {
        viewModelScope.launch {
            val odo = prefsRepo.settingsFlow.first().odometerKm
            maintenanceRepo.resetMaintenanceItem(item, odo, notes)
        }
    }

    fun updateMaintenanceInterval(item: MaintenanceItemEntity, newIntervalKm: Int) {
        viewModelScope.launch {
            maintenanceRepo.updateInterval(item, newIntervalKm)
        }
    }

    fun addCustomMaintenanceReminder(titleAr: String, subtitleAr: String, intervalKm: Int) {
        viewModelScope.launch {
            val odo = prefsRepo.settingsFlow.first().odometerKm
            maintenanceRepo.addCustomReminder(titleAr, subtitleAr, intervalKm, odo)
        }
    }

    fun updateCustomMaintenanceReminder(
        item: MaintenanceItemEntity,
        newTitleAr: String,
        newSubtitleAr: String,
        newIntervalKm: Int
    ) {
        viewModelScope.launch {
            maintenanceRepo.updateCustomReminder(item, newTitleAr, newSubtitleAr, newIntervalKm)
        }
    }

    fun deleteCustomMaintenanceReminder(id: String) {
        viewModelScope.launch {
            maintenanceRepo.deleteCustomReminder(id)
        }
    }

    // Customization
    fun selectBackgroundScene(scene: CockpitBackgroundScene) {
        viewModelScope.launch { prefsRepo.setBackgroundScene(scene) }
    }

    fun applyReadyThemePreset(preset: ReadyThemePreset) {
        viewModelScope.launch { prefsRepo.applyReadyThemePreset(preset) }
    }

    fun selectAccentTheme(theme: CockpitAccentTheme) {
        viewModelScope.launch { prefsRepo.setAccentTheme(theme) }
    }

    fun setTabColor(route: String, color: Color) {
        viewModelScope.launch { prefsRepo.setTabColor(route, color) }
    }

    fun setAllTabsColor(color: Color) {
        viewModelScope.launch { prefsRepo.setAllTabsColor(color) }
    }

    fun selectSpeedometerStyle(style: SpeedometerStyle) {
        viewModelScope.launch { prefsRepo.setSpeedometerStyle(style) }
    }

    fun cycleSpeedometerStyle() {
        viewModelScope.launch {
            val current = prefsRepo.settingsFlow.first().speedometerStyle
            val styles = SpeedometerStyle.entries
            val next = styles[(styles.indexOf(current) + 1) % styles.size]
            prefsRepo.setSpeedometerStyle(next)
        }
    }

    fun selectSpeedometerSize(size: SpeedometerSize) {
        viewModelScope.launch { prefsRepo.setSpeedometerSize(size) }
    }

    fun setSpeedometerCustomScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setSpeedometerCustomScale(scale) }
    }

    fun setVehicleName(name: String) {
        viewModelScope.launch { prefsRepo.setVehicleName(name) }
    }

    fun setHudBackgroundStyle(style: HudBackgroundStyle) {
        viewModelScope.launch { prefsRepo.setHudBackgroundStyle(style) }
    }

    fun setHudBackgroundAlpha(alpha: Float) {
        viewModelScope.launch { prefsRepo.setHudBackgroundAlpha(alpha) }
    }

    fun setTabBackgroundAlpha(alpha: Float) {
        viewModelScope.launch { prefsRepo.setTabBackgroundAlpha(alpha) }
    }

    fun setAllTransparency(alpha: Float) {
        viewModelScope.launch { prefsRepo.setAllTransparency(alpha) }
    }

    fun setCompassCustomScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setCompassCustomScale(scale) }
    }

    fun setEyeComfortLevel(level: Float) {
        viewModelScope.launch { prefsRepo.setEyeComfortLevel(level) }
    }

    fun setTirePressureUnit(unit: TirePressureUnit) {
        viewModelScope.launch { prefsRepo.setTirePressureUnit(unit) }
    }

    fun setSpeedLimitKmh(limit: Int) {
        viewModelScope.launch { prefsRepo.setSpeedLimitKmh(limit) }
    }

    fun setGpsAutoSpeedLimit(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setGpsAutoSpeedLimit(enabled) }
    }

    fun setSpeedAlertSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSpeedAlertSoundEnabled(enabled) }
    }

    fun cycleStreetSpeedLimit() {
        viewModelScope.launch {
            val presets = listOf(40, 60, 80, 100, 120)
            val current = prefsRepo.settingsFlow.first().speedLimitKmh
            val nextIdx = (presets.indexOfFirst { it >= current } + 1) % presets.size
            prefsRepo.setSpeedLimitKmh(presets[nextIdx])
        }
    }

    fun setScreenDimensionMode(mode: ScreenDimensionMode) {
        viewModelScope.launch { prefsRepo.setScreenDimensionMode(mode) }
    }

    fun setAutoUiScale(auto: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoUiScale(auto) }
    }

    fun setManualUiScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setManualUiScale(scale) }
    }

    fun setCarSplitRatio(ratio: Float) {
        viewModelScope.launch { prefsRepo.setCarSplitRatio(ratio) }
    }

    fun setScreenMarginDp(marginDp: Int) {
        viewModelScope.launch { prefsRepo.setScreenMarginDp(marginDp) }
    }

    fun resetScreenDimensionsToAuto() {
        viewModelScope.launch { prefsRepo.resetScreenDimensionsToAuto() }
    }

    // Music Player
    fun togglePlayPause() = audioEngine.togglePlayPause()
    fun nextTrack() = audioEngine.nextTrack()
    fun previousTrack() = audioEngine.previousTrack()
    fun selectTrack(index: Int) = audioEngine.selectTrack(index)
    fun seekMusic(fraction: Float) = audioEngine.seekToFraction(fraction)
    fun setMusicVolume(volume: Float) = audioEngine.setVolume(volume)
    fun toggleMusicShuffle() = audioEngine.toggleShuffle()
    fun toggleMusicRepeat() = audioEngine.toggleRepeat()
    fun addLocalAudioFile(uri: Uri) = audioEngine.addLocalAudioUri(uri)

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
        telemetryManager.release()
        connectivityMonitor.release()
        try {
            toneGenerator?.release()
            toneGenerator = null
        } catch (_: Exception) {
        }
    }
}
