package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.audio.CarAudioEngine
import com.example.data.audio.MusicPlayerState
import com.example.data.local.AppDatabase
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.MaintenanceRepository
import com.example.data.local.ServiceHistoryEntity
import com.example.data.preferences.CockpitPreferencesRepository
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.TirePressureUnit
import com.example.data.telemetry.DriveGear
import com.example.data.telemetry.VehicleTelemetryManager
import com.example.data.telemetry.VehicleTelemetryState
import com.example.data.weather.WeatherPresets
import com.example.data.weather.WeatherService
import com.example.data.weather.WeatherUiState
import com.example.ui.theme.CockpitAccentTheme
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
    APPS_MAINTENANCE("maintenance", "التطبيقات"),
    NAVIGATION("navigation", "الخرائط"),
    MEDIA("media", "الموسيقى"),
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
    val music: MusicPlayerState = MusicPlayerState(),
    val weather: WeatherUiState = WeatherUiState.Loading,
    val clockDate: ClockDateState = ClockDateState(),
    val maintenanceCards: List<MaintenanceCardModel> = emptyList(),
    val serviceHistory: List<ServiceHistoryEntity> = emptyList(),
    val hasLocationPermission: Boolean = false
)

class CockpitViewModel(application: Application) : AndroidViewModel(application) {
    private val prefsRepo = CockpitPreferencesRepository(application)
    private val db = AppDatabase.getInstance(application)
    private val maintenanceRepo = MaintenanceRepository(db.maintenanceDao())
    private val weatherService = WeatherService()
    private val audioEngine = CarAudioEngine(application, viewModelScope)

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

    val uiState: StateFlow<CockpitUiState> = combine(
        prefsRepo.settingsFlow,
        telemetryManager.state,
        audioEngine.state,
        weatherFlow,
        clockFlow,
        maintenanceRepo.maintenanceItems,
        maintenanceRepo.serviceHistory,
        locationPermissionFlow
    ) { values ->
        val settings = values[0] as CockpitSettings
        val telemetry = values[1] as VehicleTelemetryState
        val music = values[2] as MusicPlayerState
        val weather = values[3] as WeatherUiState
        val clockDate = values[4] as ClockDateState
        @Suppress("UNCHECKED_CAST")
        val items = values[5] as List<MaintenanceItemEntity>
        @Suppress("UNCHECKED_CAST")
        val history = values[6] as List<ServiceHistoryEntity>
        val hasPerm = values[7] as Boolean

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
            music = music,
            weather = weather,
            clockDate = clockDate,
            maintenanceCards = cards,
            serviceHistory = history,
            hasLocationPermission = hasPerm
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CockpitUiState()
    )

    init {
        viewModelScope.launch {
            val initialSettings = prefsRepo.settingsFlow.first()
            maintenanceRepo.ensureSeeded(initialSettings.odometerKm)
            refreshWeather()
        }
        startClockTicker()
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
    fun selectGear(gear: DriveGear) = telemetryManager.selectGear(gear)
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

    // Customization
    fun selectAccentTheme(theme: CockpitAccentTheme) {
        viewModelScope.launch { prefsRepo.setAccentTheme(theme) }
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

    fun setEyeComfortLevel(level: Float) {
        viewModelScope.launch { prefsRepo.setEyeComfortLevel(level) }
    }

    fun setTirePressureUnit(unit: TirePressureUnit) {
        viewModelScope.launch { prefsRepo.setTirePressureUnit(unit) }
    }

    fun setSpeedLimitKmh(limit: Int) {
        viewModelScope.launch { prefsRepo.setSpeedLimitKmh(limit) }
    }

    fun cycleStreetSpeedLimit() {
        viewModelScope.launch {
            val presets = listOf(40, 60, 80, 100, 120)
            val current = prefsRepo.settingsFlow.first().speedLimitKmh
            val nextIdx = (presets.indexOfFirst { it >= current } + 1) % presets.size
            prefsRepo.setSpeedLimitKmh(presets[nextIdx])
        }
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
    }
}
