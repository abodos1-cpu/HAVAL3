package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.view.WindowManager
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.advisor.AdvisorActionType
import com.example.data.advisor.AthkarEntry
import com.example.data.advisor.AthkarKind
import com.example.data.advisor.MaintenanceDueSnapshot
import com.example.data.advisor.MorningBriefingInput
import com.example.data.advisor.PendingAdvisorCallConfirmation
import com.example.data.advisor.ProactiveAdvisorAlert
import com.example.data.advisor.ProactiveCarOwnerAdvisor
import com.example.data.advisor.SmartAdviceItem
import com.example.data.advisor.SmartAdvisorActionRouter
import com.example.data.advisor.SmartVehicleLibrary
import com.example.data.advisor.StartupAthkarPlan
import com.example.data.advisor.TravelRestTracker
import com.example.data.advisor.VehicleDocumentType
import com.example.data.advisor.VehicleDocumentsEvaluator
import com.example.data.advisor.VehicleVinDecoder
import com.example.data.ai.AdvisorCommandResponse
import com.example.data.ai.AdvisorCommandUiState
import com.example.data.ai.AiAdviceUiState
import com.example.data.ai.FastChatMessage
import com.example.data.ai.FastChatToolExecutionResult
import com.example.data.ai.PeriodicTipsUiState
import com.example.data.ai.SentenceStreamSplitter
import com.example.data.ai.VehicleAdvicePromptContext
import com.example.data.ai.VehicleSmartAdvisorService
import com.example.data.ai.VehicleSpecsUiState
import com.example.data.backup.BackupRestoreUiState
import com.example.data.backup.CockpitBackupManager
import com.example.ui.components.VinDecodeUiState
import com.example.data.apps.DeviceAppsLoader
import com.example.data.apps.InstalledAppInfo
import com.example.data.audio.AdvisorVoiceEngine
import com.example.data.audio.AthkarVoicePlayer
import com.example.data.audio.CarAudioEngine
import com.example.data.audio.HandsFreeVoiceMode
import com.example.data.audio.HandsFreeVoiceUiState
import com.example.data.audio.HandsFreeWakeWordController
import com.example.data.audio.PuckSpeechPriority
import com.example.data.audio.PuckVoiceClip
import com.example.data.audio.MusicPlayerState
import com.example.data.audio.QuranStationCategory
import com.example.data.audio.RoadHazardVoiceAnnouncer
import com.example.data.audio.UnifiedPuckVoiceEngine
import com.example.data.audio.VoiceCommandRecognizer
import com.example.data.audio.VoiceRecognizerUiState
import com.example.data.local.AppDatabase
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.MaintenanceRepository
import com.example.data.local.ServiceHistoryEntity
import com.example.data.prayer.PrayerId
import com.example.data.prayer.PrayerTimesCalculator
import com.example.data.prayer.PrayerTimesUiState
import com.example.data.preferences.CockpitFontFamilyPreset
import com.example.data.preferences.CockpitPreferencesRepository
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.CockpitTextColorPreset
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.ScreenDimensionMode
import com.example.data.preferences.SpeedometerBarColorPreset
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.TirePressureUnit
import com.example.data.preferences.TopIconsAlignment
import com.example.data.preferences.WeatherEffectPreviewMode
import com.example.data.preferences.WeatherIconStyle
import com.example.data.preferences.WeatherScreenEffectStyle
import com.example.data.telemetry.BcmDiagnosticUiState
import com.example.data.telemetry.BluetoothTiltDeviceItem
import com.example.data.telemetry.BluetoothTiltSensorManager
import com.example.data.telemetry.BluetoothTiltSensorState
import com.example.data.telemetry.GearboxDiagnosticUiState
import com.example.data.telemetry.HavalTerrainId
import com.example.data.telemetry.InclinometerCalibrationState
import com.example.data.telemetry.InclinometerMountMode
import com.example.data.telemetry.InclinometerPreferredMode
import com.example.data.telemetry.Obd2Manager
import com.example.data.telemetry.ObdAdapterType
import com.example.data.telemetry.OffRoadFuelInputMode
import com.example.data.telemetry.OffRoadStateController
import com.example.data.telemetry.TiltDangerKind
import com.example.data.telemetry.PhoneTiltBridgeManager
import com.example.data.telemetry.PhoneTiltBridgeState
import com.example.data.telemetry.SandFuelMultiplier
import com.example.data.telemetry.ObdDeviceCandidate
import com.example.data.telemetry.ObdDtcAiExplainUiState
import com.example.data.telemetry.ObdDtcCatalog
import com.example.data.telemetry.ObdDtcClearUiState
import com.example.data.telemetry.ObdDtcScanUiState
import com.example.data.telemetry.ObdLiveSnapshot
import com.example.data.telemetry.TpmsDiscoveryProgress
import com.example.data.telemetry.TpmsDiscoveryUiState
import com.example.data.telemetry.OffRoadTrailPoint
import com.example.data.telemetry.OffRoadWaypoint
import com.example.data.telemetry.OffRoadWaypointPreset
import com.example.data.telemetry.ActiveRoadHazardAlert
import com.example.data.telemetry.PendingQuickHazardCapture
import com.example.data.telemetry.RoadHazardGpsSample
import com.example.data.telemetry.RoadHazardPoint
import com.example.data.telemetry.RoadHazardRadarEvaluator
import com.example.data.telemetry.RoadHazardRadarMath
import com.example.data.telemetry.RoadHazardTrackBuffer
import com.example.data.telemetry.RoadHazardType
import com.example.data.telemetry.ScreenPowerStateReceiver
import com.example.data.telemetry.SystemConnectivityMonitor
import com.example.data.telemetry.SystemConnectivityState
import com.example.data.telemetry.TripTrackerService
import com.example.data.telemetry.VehicleTelemetryManager
import com.example.data.telemetry.VehicleTelemetryState
import com.example.data.weather.WeatherPresets
import com.example.data.weather.WeatherService
import com.example.data.weather.WeatherUiState
import com.example.data.update.ApkDownloadResult
import com.example.data.update.ApkInstallUiState
import com.example.data.update.AppUpdateController
import com.example.data.update.UpdateCheckState
import com.example.ui.components.shouldTriggerOverspeedAlert
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import com.example.ui.theme.CockpitAccentTheme
import com.example.ui.theme.CockpitBackgroundScene
import com.example.ui.theme.ReadyThemePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatArabicWeekday(date: Date = Date()): String {
    val cal = Calendar.getInstance().apply { time = date }
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SUNDAY -> "الأحد"
        Calendar.MONDAY -> "الإثنين"
        Calendar.TUESDAY -> "الثلاثاء"
        Calendar.WEDNESDAY -> "الأربعاء"
        Calendar.THURSDAY -> "الخميس"
        Calendar.FRIDAY -> "الجمعة"
        Calendar.SATURDAY -> "السبت"
        else -> ""
    }
}

fun formatNumericDate(date: Date = Date()): String =
    SimpleDateFormat("yyyy/M/d", Locale.US).format(date)

fun formatArabicWeekdayAndDate(date: Date = Date()): String {
    val weekdayAr = formatArabicWeekday(date)
    val dateStr = formatNumericDate(date)
    return if (weekdayAr.isNotEmpty()) "$weekdayAr • $dateStr" else dateStr
}

enum class CockpitDestination(val route: String, val labelAr: String) {
    COCKPIT("cockpit", "الرئيسية"),
    APPS("apps", "التطبيقات"),
    NAVIGATION("navigation", "الخرائط"),
    MEDIA("media", "القرآن"),
    MAINTENANCE("maintenance", "الصيانة"),
    VEHICLE("vehicle", "السيارة"),
    CUSTOMIZE("customize", "الإعدادات"),
    PHONE("phone", "الاتصال")
}

@Immutable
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

@Immutable
data class ClockDateState(
    val timeText: String = "00:00",
    val periodAr: String = "ص",
    val weekdayAr: String = "",
    val numericDateText: String = "",
    val dateTextAr: String = "",
    val minuteBucket: Long = 0L
)

@Immutable
data class MaintenanceReminderBanner(
    val id: String,
    val titleAr: String,
    val detailAr: String,
    val isCritical: Boolean
)

@Immutable
data class SmartCoachBannerState(
    val id: String,
    val isAthkar: Boolean,
    val titleAr: String,
    val shortTextAr: String,
    val adviceItem: SmartAdviceItem? = null,
    val athkarEntry: AthkarEntry? = null,
    val durationMs: Long = 5_000L,
    val eventToken: Long = 0L,
    val isVinReminder: Boolean = false
)

@Immutable
data class AppUpdateUiBundle(
    val checkState: UpdateCheckState = UpdateCheckState.Idle,
    val installState: ApkInstallUiState = ApkInstallUiState.Idle,
    val isBannerDismissed: Boolean = false
)

@Immutable
data class SolarDisplayState(
    val isNight: Boolean = false,
    val targetBrightness: Float = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE,
    val nextTransitionLabelAr: String = "",
    val isAutoEnabled: Boolean = false
)

@Immutable
data class PendingAdvisorActionEvent(
    val token: Long,
    val actionType: AdvisorActionType,
    val actionParams: Map<String, String> = emptyMap(),
    val replyAr: String = ""
)

internal fun formatSolarTimePaddedAr(rawTimeAr: String): String {
    val trimmed = rawTimeAr.trim()
    if (trimmed.isEmpty()) return ""
    val colonIdx = trimmed.indexOf(':')
    return if (colonIdx == 1 && trimmed[0].isDigit()) {
        "0$trimmed"
    } else {
        trimmed
    }
}

internal fun computeSolarDisplayState(
    nowMillis: Long,
    settings: CockpitSettings,
    gpsLat: Double?,
    gpsLon: Double?,
    isRamadanOverride: Boolean? = null
): SolarDisplayState {
    val presetCity = WeatherPresets.findById(settings.selectedCityId)
    val useGpsCoord = (settings.selectedCityId == "gps" && gpsLat != null && gpsLon != null)
    val effectiveLat = if (useGpsCoord && gpsLat != null) gpsLat else presetCity.lat
    val effectiveLon = if (useGpsCoord && gpsLon != null) gpsLon else presetCity.lon
    val locationLabel = if (useGpsCoord) "موقعي الحالي" else presetCity.nameAr
    val targetTz = if (useGpsCoord) TimeZone.getDefault() else PrayerTimesCalculator.timeZoneForPresetCity(settings.selectedCityId)

    val prayerState = PrayerTimesCalculator.computePrayerTimesUiState(
        nowMillis = nowMillis,
        latDeg = effectiveLat,
        lonDeg = effectiveLon,
        timeZone = targetTz,
        locationNameAr = locationLabel,
        isFromGps = useGpsCoord,
        isRamadanOverride = isRamadanOverride
    )
    val sunriseEntry = prayerState.entries.firstOrNull { it.id == PrayerId.SUNRISE }
    val maghribEntry = prayerState.entries.firstOrNull { it.id == PrayerId.MAGHRIB }
    val isNight = if (sunriseEntry != null && maghribEntry != null) {
        PrayerTimesCalculator.isSolarNightTime(
            nowMillis = nowMillis,
            sunriseMillis = sunriseEntry.epochMillis,
            maghribMillis = maghribEntry.epochMillis
        )
    } else {
        prayerState.isNightTimeNow
    }

    val sunrisePadded = formatSolarTimePaddedAr(prayerState.sunriseFormattedAr)
    val maghribPadded = formatSolarTimePaddedAr(prayerState.maghribFormattedAr)
    val nextTransitionLabelAr = if (isNight) {
        if (sunrisePadded.isNotBlank()) {
            "يتحوّل للوضع النهاري عند الشروق $sunrisePadded"
        } else {
            "الوضع الليلي نشط حتى الشروق"
        }
    } else {
        if (maghribPadded.isNotBlank()) {
            "يتحوّل للوضع الليلي عند المغرب $maghribPadded"
        } else {
            "الوضع النهاري نشط حتى المغرب"
        }
    }

    val autoEnabled = settings.autoDayNightEnabled
    val targetBrightness = if (!autoEnabled) {
        WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    } else if (isNight) {
        settings.solarNightBrightness.coerceIn(0.15f, 0.85f)
    } else {
        settings.solarDayBrightness.coerceIn(0.25f, 1.0f)
    }

    return SolarDisplayState(
        isNight = isNight,
        targetBrightness = targetBrightness,
        nextTransitionLabelAr = nextTransitionLabelAr,
        isAutoEnabled = autoEnabled
    )
}

@Immutable
data class CockpitUiState(
    val settings: CockpitSettings = CockpitSettings(),
    val telemetry: VehicleTelemetryState = VehicleTelemetryState(),
    val connectivity: SystemConnectivityState = SystemConnectivityState(),
    val music: MusicPlayerState = MusicPlayerState(),
    val weather: WeatherUiState = WeatherUiState.Loading,
    val prayerTimes: PrayerTimesUiState = PrayerTimesUiState(),
    val clockDate: ClockDateState = ClockDateState(),
    val maintenanceCards: List<MaintenanceCardModel> = emptyList(),
    val serviceHistory: List<ServiceHistoryEntity> = emptyList(),
    val deviceApps: List<InstalledAppInfo> = emptyList(),
    val isDeviceAppsLoading: Boolean = true,
    val hasLocationPermission: Boolean = false,
    val overspeedAlertActive: Boolean = false,
    val engineTempAlertActive: Boolean = false,
    val gearboxTempAlertActive: Boolean = false,
    val tirePressureAlertActive: Boolean = false,
    val lowTireAlertSummaryAr: String = "",
    val activeMaintenanceAlert: MaintenanceReminderBanner? = null,
    val isAlertTonePlaying: Boolean = false,
    val liveTripElapsedSeconds: Long = 0L,
    val isBackgroundTripTrackerRunning: Boolean = false,
    val obdSnapshot: ObdLiveSnapshot = ObdLiveSnapshot(),
    val obdDevices: List<ObdDeviceCandidate> = emptyList(),
    val appUpdate: AppUpdateUiBundle = AppUpdateUiBundle(),
    val activeSmartBanner: SmartCoachBannerState? = null,
    val aiAdviceState: AiAdviceUiState = AiAdviceUiState.Idle,
    val selectedSmartAdviceForReader: SmartAdviceItem? = null,
    val isSmartLibraryDialogOpen: Boolean = false
)

internal const val ATHKAR_SCREEN_WAKE_DELAY_MS: Long = 15_000L

internal fun computeRemainingAthkarWakeDelayMs(
    wakeElapsedMs: Long,
    nowElapsedMs: Long,
    requiredDelayMs: Long = ATHKAR_SCREEN_WAKE_DELAY_MS
): Long {
    val elapsed = (nowElapsedMs - wakeElapsedMs).coerceAtLeast(0L)
    return (requiredDelayMs - elapsed).coerceAtLeast(0L)
}

class CockpitViewModel(application: Application) : AndroidViewModel(application) {
    private val prefsRepo = CockpitPreferencesRepository(application)
    private val db = AppDatabase.getInstance(application)
    private val maintenanceRepo = MaintenanceRepository(db.maintenanceDao())
    private val weatherService = WeatherService()
    private val audioEngine = CarAudioEngine(application, viewModelScope)
    private val connectivityMonitor = SystemConnectivityMonitor(application)
    private val obd2Manager = Obd2Manager(
        context = application,
        scope = viewModelScope,
        onTcuConfigDiscovered = { header, rxFilter, pid ->
            viewModelScope.launch(Dispatchers.IO) {
                prefsRepo.setCachedTcuConfig(
                    header = header,
                    rxFilter = rxFilter,
                    pid = pid
                )
            }
        }
    )
    private val smartAdvisorService = VehicleSmartAdvisorService(application)
    private val athkarVoicePlayer = AthkarVoicePlayer(
        context = application,
        scope = viewModelScope,
        onSpeechDuckActive = { ducked -> audioEngine.setTransientDuck(ducked) }
    )
    val playingAthkarKind: StateFlow<AthkarKind?> = athkarVoicePlayer.currentlyPlayingKind
    private val unifiedPuckVoiceEngine = UnifiedPuckVoiceEngine.getInstance(application).also {
        it.configure(
            scope = viewModelScope,
            isOnline = { connectivityMonitor.state.value.isInternetConnected },
            isAthkarBusy = { athkarVoicePlayer.isCurrentlyPlaying() },
            onSpeechDuckActive = { ducked -> audioEngine.setTransientDuck(ducked) }
        )
    }
    val lastPuckVoiceStatusAr: StateFlow<String> = unifiedPuckVoiceEngine.lastVoiceStatusAr
    val geminiKeyPoolStatus: StateFlow<com.example.data.audio.GeminiKeyPoolStatus> =
        unifiedPuckVoiceEngine.keyPoolStatus
    private val roadHazardVoiceAnnouncer = RoadHazardVoiceAnnouncer(
        context = application,
        scope = viewModelScope,
        isAthkarBusy = { athkarVoicePlayer.isCurrentlyPlaying() },
        onSpeechDuckActive = { ducked -> audioEngine.setTransientDuck(ducked) }
    )
    private val advisorVoiceEngine = AdvisorVoiceEngine(
        context = application,
        scope = viewModelScope,
        isOnline = { connectivityMonitor.state.value.isInternetConnected },
        isAthkarBusy = { athkarVoicePlayer.isCurrentlyPlaying() },
        onSpeechDuckActive = { ducked -> audioEngine.setTransientDuck(ducked) }
    )
    private val screenPowerReceiver = ScreenPowerStateReceiver(
        context = application,
        onScreenOn = { scheduleScreenTurnedOnAthkar() },
        onScreenOff = {
            screenOnAthkarJob?.cancel()
            viewModelScope.launch(Dispatchers.Default) { handleScreenTurnedOff() }
        }
    )

    private val telemetryManager = VehicleTelemetryManager(
        context = application,
        scope = viewModelScope,
        onDistanceTraveledKm = { delta ->
            val shouldWriteHere = telemetryManagerStateIsDemo() || !TripTrackerService.isRunning.value
            if (shouldWriteHere) {
                viewModelScope.launch { prefsRepo.addDistanceKm(delta) }
            }
        }
    )

    private val phoneTiltBridgeManager = PhoneTiltBridgeManager(
        scope = viewModelScope,
        onRemoteTiltSample = { pitchDeg, rollDeg ->
            telemetryManager.applyPhoneBridgeTilt(pitchDeg, rollDeg)
        },
        provideLocalTiltSample = {
            telemetryManager.getCurrentLocalFilteredTilt()
        }
    )
    val phoneTiltBridgeState: StateFlow<PhoneTiltBridgeState> = phoneTiltBridgeManager.state

    private val bluetoothTiltSensorManager = BluetoothTiltSensorManager(
        context = application,
        scope = viewModelScope,
        onBluetoothTiltSample = { pitchDeg, rollDeg ->
            telemetryManager.applyExternalBluetoothTilt(pitchDeg, rollDeg)
        },
        onDeviceConnectedPersisted = { item ->
            viewModelScope.launch(Dispatchers.IO) {
                prefsRepo.saveLastBluetoothTiltDevice(
                    address = item.address,
                    name = item.name,
                    isBle = item.isBle
                )
            }
        }
    )
    val bluetoothTiltSensorState: StateFlow<BluetoothTiltSensorState> = bluetoothTiltSensorManager.state

    private fun telemetryManagerStateIsDemo(): Boolean =
        telemetryManager.state.value.isDemoSimulationActive

    private val weatherFlow = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    private val clockFlow = MutableStateFlow(buildClockDateState())
    private val locationPermissionFlow = MutableStateFlow(false)
    private val deviceAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val deviceAppsLoadingFlow = MutableStateFlow(true)

    // High-frequency live StateFlows isolated from root uiState to minimize Compose recompositions
    val liveTelemetryFlow: StateFlow<VehicleTelemetryState> = telemetryManager.state
    val liveSpeedKmhFlow: StateFlow<Int> = telemetryManager.state
        .map { it.speedKmh }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val liveRawObdSpeedKmhFlow: StateFlow<Int?> = telemetryManager.state
        .map { it.rawObdSpeedKmh }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val liveRpmFlow: StateFlow<Int> = telemetryManager.state
        .map { it.rpm }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 750)
    val liveCompassBearingFlow: StateFlow<Float> = telemetryManager.state
        .map { it.compassBearingDeg }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0f)
    val liveClockDateFlow: StateFlow<ClockDateState> = clockFlow.asStateFlow()

    private val overspeedAlertActiveFlow = MutableStateFlow(false)
    private val engineTempAlertActiveFlow = MutableStateFlow(false)
    private val gearboxTempAlertActiveFlow = MutableStateFlow(false)
    private val tirePressureAlertActiveFlow = MutableStateFlow(false)
    private val lowTireAlertSummaryFlow = MutableStateFlow("")
    private val activeMaintenanceAlertFlow = MutableStateFlow<MaintenanceReminderBanner?>(null)
    private val isAlertTonePlayingFlow = MutableStateFlow(false)
    private val liveTripExtraSecondsFlow = MutableStateFlow(0L)

    // Extracted controllers (Phase 1 ViewModel modularization)
    private val appUpdateController = AppUpdateController(
        application = application,
        scope = viewModelScope
    )
    val appUpdateCheckState: StateFlow<UpdateCheckState> = appUpdateController.checkState
    val apkInstallState: StateFlow<ApkInstallUiState> = appUpdateController.installState

    private val offRoadController = OffRoadStateController(
        scope = viewModelScope,
        prefsRepo = prefsRepo,
        telemetryState = telemetryManager.state,
        onPlayTiltWarningBeep = { playShortOffRoadWarningBeep() },
        onSandExitReminderTriggered = {
            showSmartBanner(
                SmartCoachBannerState(
                    id = "offroad_sand_exit_reminder",
                    isAthkar = false,
                    titleAr = "تذكير وضع التنسيم (نفخ الإطارات)",
                    shortTextAr = "سرعتك تجاوزت 60 كم/س ووضع التنسيم ما زال مفعلاً — تذكّر إعادة نفخ الإطارات (34–36 PSI) وفصل الدبل الثقيل 4L.",
                    durationMs = 9_000L
                )
            )
            playShortOffRoadWarningBeep()
        },
        provideLatestDisplayGravityVector = { telemetryManager.getLatestDisplayGravityVector() },
        onApply3DCalibrationToTelemetry = { gx, gy, gz ->
            telemetryManager.setInclinometer3DCalibration(gx, gy, gz)
        },
        onTiltDangerAlert = { kind ->
            if (kind != TiltDangerKind.NONE) {
                unifiedPuckVoiceEngine.playBundledClip(
                    clip = PuckVoiceClip.ROLLOVER_DANGER,
                    fallbackSpokenTextAr = kind.spokenAlertAr,
                    priority = PuckSpeechPriority.CRITICAL_DANGER,
                    allowOverAthkar = true
                )
            }
        }
    )

    private val activeSmartBannerFlow = MutableStateFlow<SmartCoachBannerState?>(null)
    private val aiAdviceStateFlow = MutableStateFlow<AiAdviceUiState>(AiAdviceUiState.Idle)
    private val selectedSmartAdviceFlow = MutableStateFlow<SmartAdviceItem?>(null)
    private val isSmartLibraryOpenFlow = MutableStateFlow(false)

    // Kept separate from CockpitUiState so VIN modal/specs refreshes never trigger Home/Dock recompositions
    private val settingsLoadedFlow = MutableStateFlow(false)
    val isSettingsLoaded: StateFlow<Boolean> = settingsLoadedFlow.asStateFlow()
    private val isVinDialogOpenFlow = MutableStateFlow(false)
    val isVinDialogOpen: StateFlow<Boolean> = isVinDialogOpenFlow.asStateFlow()
    private val vinDecodeUiStateFlow = MutableStateFlow<VinDecodeUiState>(VinDecodeUiState.Idle)
    val vinDecodeUiState: StateFlow<VinDecodeUiState> = vinDecodeUiStateFlow.asStateFlow()
    private val vehicleSpecsStateFlow = MutableStateFlow<VehicleSpecsUiState>(VehicleSpecsUiState.Idle)
    val vehicleSpecsState: StateFlow<VehicleSpecsUiState> = vehicleSpecsStateFlow.asStateFlow()

    // Separate flows for OBD2 DTC scanner, AI explanation, and Backup/Restore so Home/Dock never recompose
    private val obdDtcScanStateFlow = MutableStateFlow<ObdDtcScanUiState>(ObdDtcScanUiState.Idle)
    val obdDtcScanState: StateFlow<ObdDtcScanUiState> = obdDtcScanStateFlow.asStateFlow()
    private val obdDtcClearStateFlow = MutableStateFlow<ObdDtcClearUiState>(ObdDtcClearUiState.Idle)
    val obdDtcClearState: StateFlow<ObdDtcClearUiState> = obdDtcClearStateFlow.asStateFlow()
    private val obdDtcAiExplainStateFlow = MutableStateFlow<ObdDtcAiExplainUiState>(ObdDtcAiExplainUiState.Idle)
    val obdDtcAiExplainState: StateFlow<ObdDtcAiExplainUiState> = obdDtcAiExplainStateFlow.asStateFlow()
    private val gearboxDiagnosticStateFlow = MutableStateFlow<GearboxDiagnosticUiState>(GearboxDiagnosticUiState.Idle)
    val gearboxDiagnosticState: StateFlow<GearboxDiagnosticUiState> = gearboxDiagnosticStateFlow.asStateFlow()
    private var gearboxDiagnosticJob: Job? = null
    private val bcmDiagnosticStateFlow = MutableStateFlow<BcmDiagnosticUiState>(BcmDiagnosticUiState.Idle)
    val bcmDiagnosticState: StateFlow<BcmDiagnosticUiState> = bcmDiagnosticStateFlow.asStateFlow()
    private var bcmDiagnosticJob: Job? = null
    private val tpmsDiscoveryStateFlow = MutableStateFlow<TpmsDiscoveryUiState>(TpmsDiscoveryUiState.Idle)
    val tpmsDiscoveryState: StateFlow<TpmsDiscoveryUiState> = tpmsDiscoveryStateFlow.asStateFlow()
    private var tpmsDiscoveryJob: Job? = null
    private val backupRestoreStateFlow = MutableStateFlow<BackupRestoreUiState>(BackupRestoreUiState.Idle)
    val backupRestoreState: StateFlow<BackupRestoreUiState> = backupRestoreStateFlow.asStateFlow()
    private val periodicTipsStateFlow = MutableStateFlow<PeriodicTipsUiState>(PeriodicTipsUiState.Idle)
    val periodicTipsState: StateFlow<PeriodicTipsUiState> = periodicTipsStateFlow.asStateFlow()
    private val refreshedPeriodicTipsFlow = MutableStateFlow<List<SmartAdviceItem>>(emptyList())
    val refreshedPeriodicTips: StateFlow<List<SmartAdviceItem>> = refreshedPeriodicTipsFlow.asStateFlow()

    // Standalone Off-Road 4x4 flows (delegated to OffRoadStateController)
    val offRoadCalibrationState: StateFlow<InclinometerCalibrationState> = offRoadController.calibrationState
    val offRoadWaypoints: StateFlow<List<OffRoadWaypoint>> = offRoadController.waypoints
    val activeOffRoadWaypointId: StateFlow<String?> = offRoadController.activeWaypointId
    val offRoadTrailPoints: StateFlow<List<OffRoadTrailPoint>> = offRoadController.trailPoints
    val offRoadPeakPitchDeg: StateFlow<Float> = offRoadController.peakPitchDeg
    val offRoadPeakRollDeg: StateFlow<Float> = offRoadController.peakRollDeg
    val offRoadCheckedChecklistIds: StateFlow<Set<String>> = offRoadController.checkedChecklistIds
    val showSandExitReminderBanner: StateFlow<Boolean> = offRoadController.showSandExitReminderBanner
    val offRoadSelectedTerrain: StateFlow<HavalTerrainId> = offRoadController.selectedTerrain
    val offRoadFuelInputMode: StateFlow<OffRoadFuelInputMode> = offRoadController.fuelInputMode
    val offRoadDashboardRangeInitialKm: StateFlow<Float> = offRoadController.dashboardRangeInitialKm
    val offRoadDashboardRangeRemainingKm: StateFlow<Float> = offRoadController.dashboardRangeRemainingKm
    val offRoadRemainingLitersInitial: StateFlow<Float> = offRoadController.remainingLitersInitial
    val offRoadRemainingLiters: StateFlow<Float> = offRoadController.remainingLiters
    val offRoadFuelAutoDecrementEnabled: StateFlow<Boolean> = offRoadController.fuelAutoDecrementEnabled
    val offRoadFuelGpsDrivenKm: StateFlow<Float> = offRoadController.fuelGpsDrivenKm
    val offRoadManualFuelPercent: StateFlow<Int> = offRoadController.manualFuelPercent
    val offRoadTankLiters: StateFlow<Int> = offRoadController.tankLiters
    val offRoadFuelMultiplier: StateFlow<SandFuelMultiplier> = offRoadController.fuelMultiplier

    // Personal Road Hazard Radar flows (isolated from CockpitUiState to keep HUD updates ultra-light)
    private val roadHazardsFlow = MutableStateFlow<List<RoadHazardPoint>>(emptyList())
    val roadHazards: StateFlow<List<RoadHazardPoint>> = roadHazardsFlow.asStateFlow()
    private val activeRoadHazardAlertFlow = MutableStateFlow<ActiveRoadHazardAlert?>(null)
    val activeRoadHazardAlert: StateFlow<ActiveRoadHazardAlert?> = activeRoadHazardAlertFlow.asStateFlow()
    private val pendingQuickHazardCaptureFlow = MutableStateFlow<PendingQuickHazardCapture?>(null)
    val pendingQuickHazardCapture: StateFlow<PendingQuickHazardCapture?> = pendingQuickHazardCaptureFlow.asStateFlow()
    private val roadHazardTrackBuffer = RoadHazardTrackBuffer()
    private val roadHazardRadarEvaluator = RoadHazardRadarEvaluator()
    private var quickHazardCaptureDismissJob: Job? = null

    private val travelRestTracker = TravelRestTracker()

    // Proactive Car-Owner Advisor & Hands-Free Arabic Co-Pilot (isolated flows to avoid root HUD churn)
    private val proactiveCarOwnerAdvisor = ProactiveCarOwnerAdvisor()
    private val activeProactiveAlertFlow = MutableStateFlow<ProactiveAdvisorAlert?>(null)
    val activeProactiveAlert: StateFlow<ProactiveAdvisorAlert?> = activeProactiveAlertFlow.asStateFlow()
    private val advisorCommandStateFlow = MutableStateFlow<AdvisorCommandUiState>(AdvisorCommandUiState.Idle)
    val advisorCommandState: StateFlow<AdvisorCommandUiState> = advisorCommandStateFlow.asStateFlow()
    private val pendingAdvisorActionFlow = MutableStateFlow<PendingAdvisorActionEvent?>(null)
    val pendingAdvisorAction: StateFlow<PendingAdvisorActionEvent?> = pendingAdvisorActionFlow.asStateFlow()
    private val pendingCallConfirmationFlow = MutableStateFlow<PendingAdvisorCallConfirmation?>(null)
    val pendingCallConfirmation: StateFlow<PendingAdvisorCallConfirmation?> = pendingCallConfirmationFlow.asStateFlow()
    private val voiceCommandRecognizer = VoiceCommandRecognizer(
        context = application,
        onFinalTranscript = { spokenArabic ->
            sendLiveAdvisorMessage(utterance = spokenArabic, autoSpeakReply = true, fromHandsFree = false)
        }
    )
    val voiceRecognizerState: StateFlow<VoiceRecognizerUiState> = voiceCommandRecognizer.state

    // Live Saudi-dialect fast voice chat & Hands-Free Wake Word ("يا مساعد")
    private val smartLibraryInitialTabFlow = MutableStateFlow(0)
    val smartLibraryInitialTab: StateFlow<Int> = smartLibraryInitialTabFlow.asStateFlow()
    private val fastChatMessagesFlow = MutableStateFlow<List<FastChatMessage>>(emptyList())
    val fastChatMessages: StateFlow<List<FastChatMessage>> = fastChatMessagesFlow.asStateFlow()
    private val isFastChatStreamingFlow = MutableStateFlow(false)
    val isFastChatStreaming: StateFlow<Boolean> = isFastChatStreamingFlow.asStateFlow()
    private val fastChatMsgSeq = AtomicLong(0L)
    private var fastChatJob: Job? = null

    private val handsFreeController: HandsFreeWakeWordController = HandsFreeWakeWordController(
        context = application,
        scope = viewModelScope,
        isAdvisorSpeaking = { advisorVoiceEngine.isSpeaking.value },
        onWakeDetectedWithoutCommand = {
            athkarVoicePlayer.stopPlayback()
            roadHazardVoiceAnnouncer.stopAdvisorSpeech()
            advisorVoiceEngine.playWakeChimeAndAck(ackTextAr = "هلا، آمرني") {
                handsFreeController.startActiveCommandListening(fromHandsFree = true)
            }
        },
        onCommandTranscript = { spokenArabic, fromHandsFree ->
            sendLiveAdvisorMessage(
                utterance = spokenArabic,
                autoSpeakReply = true,
                fromHandsFree = fromHandsFree
            )
        },
        onAudioDuckChanged = { duck ->
            audioEngine.setTransientDuck(duck)
        }
    )
    val handsFreeVoiceState: StateFlow<HandsFreeVoiceUiState> = handsFreeController.state

    private val advisorActionSeq = AtomicLong(0L)
    @Volatile
    private var lastReadyWeatherSnapshot: WeatherUiState.Ready? = null
    private var proactiveAlertDismissJob: Job? = null
    private var copilotCommandJob: Job? = null
    private var periodicWeatherWatchJob: Job? = null

    private val toneLock = Any()
    private var toneGenerator: ToneGenerator? = null
    private var alertToneJob: Job? = null
    private var continuousTireAlarmJob: Job? = null
    private var overspeedLingerJob: Job? = null
    private var engineAlertJob: Job? = null
    private var gearboxAlertJob: Job? = null
    private var maintenanceBannerJob: Job? = null
    private var smartBannerTimerJob: Job? = null
    private var smartAdviceSchedulerJob: Job? = null
    private var aiGenerationJob: Job? = null
    private var periodicTipsRefreshJob: Job? = null
    private var lastPeriodicAutoAttemptElapsedMs: Long = 0L
    private var vinDecodeJob: Job? = null
    private var vehicleSpecsJob: Job? = null
    private var vinReminderDelayJob: Job? = null
    private var obdDtcJob: Job? = null
    private var obdDtcAiJob: Job? = null
    private var travelRestMonitorJob: Job? = null

    private val smartBannerSeq = AtomicLong(0L)
    private val recentSmartAdviceLock = Any()
    private val recentSmartAdviceIds = ArrayDeque<String>()
    private val powerAthkarLock = Any()
    private var lastPowerAthkarTriggeredElapsedMs: Long = 0L
    private var lastExitHomeAthkarElapsedMs: Long = 0L
    @Volatile
    private var lastScreenWakeElapsedMs: Long = android.os.SystemClock.elapsedRealtime()
    private var screenOnAthkarJob: Job? = null
    private var delayedHomeExitWatcherJob: Job? = null

    private var lastHandledStreetEventId: Long = 0L
    private var lastOverspeedAlarmMillis: Long = 0L
    @Volatile
    private var wasOverSpeedLimit: Boolean = false
    private var wasEngineOverheated: Boolean = false
    private var lastEngineAlarmMillis: Long = 0L
    private var wasGearboxOverheated: Boolean = false
    private var lastGearboxAlarmMillis: Long = 0L
    private var dismissedTireAlertKey: String? = null
    private val notifiedMaintenanceKeys = mutableSetOf<String>()
    private val prayerCacheLock = Any()
    private var lastPrayerCacheKey: String = ""
    private var lastPrayerCachedState: PrayerTimesUiState = PrayerTimesUiState()

    private fun computePrayerState(
        minuteBucket: Long,
        cityId: String,
        gpsLat: Double?,
        gpsLon: Double?
    ): PrayerTimesUiState {
        val presetCity = WeatherPresets.findById(cityId)
        val useGpsCoord = (cityId == "gps" && gpsLat != null && gpsLon != null)
        val effectiveLat = if (cityId == "gps" && gpsLat != null && gpsLon != null) gpsLat else presetCity.lat
        val effectiveLon = if (cityId == "gps" && gpsLat != null && gpsLon != null) gpsLon else presetCity.lon
        val locationLabel = if (useGpsCoord) "موقعي الحالي" else presetCity.nameAr
        val targetTz = if (useGpsCoord) TimeZone.getDefault() else PrayerTimesCalculator.timeZoneForPresetCity(cityId)
        val safeMillis = if (minuteBucket > 0L) minuteBucket * 60_000L else System.currentTimeMillis()
        val cacheKey = "$minuteBucket|$cityId|${(effectiveLat * 100.0).roundToInt()}|${(effectiveLon * 100.0).roundToInt()}|${targetTz.id}"
        synchronized(prayerCacheLock) {
            if (cacheKey == lastPrayerCacheKey) {
                return lastPrayerCachedState
            }
        }
        val computed = PrayerTimesCalculator.computePrayerTimesUiState(
            nowMillis = safeMillis,
            latDeg = effectiveLat,
            lonDeg = effectiveLon,
            timeZone = targetTz,
            locationNameAr = locationLabel,
            isFromGps = useGpsCoord
        )
        synchronized(prayerCacheLock) {
            lastPrayerCacheKey = cacheKey
            lastPrayerCachedState = computed
        }
        return computed
    }

    private data class AlertUiBundle(
        val overspeedActive: Boolean,
        val engineTempActive: Boolean,
        val gearboxTempActive: Boolean,
        val tirePressureActive: Boolean,
        val lowTireSummary: String,
        val maintenanceBanner: MaintenanceReminderBanner?,
        val isTonePlaying: Boolean,
        val liveTripExtraSec: Long,
        val isTrackerRunning: Boolean,
        val obdSnapshot: ObdLiveSnapshot,
        val obdDevices: List<ObdDeviceCandidate>
    )

    private data class SafetyAlertFlags(
        val overspeedActive: Boolean,
        val engineTempActive: Boolean,
        val gearboxTempActive: Boolean,
        val tirePressureActive: Boolean,
        val lowTireSummary: String
    )

    private val safetyAlertFlagsFlow = combine(
        overspeedAlertActiveFlow,
        engineTempAlertActiveFlow,
        gearboxTempAlertActiveFlow,
        tirePressureAlertActiveFlow,
        lowTireAlertSummaryFlow
    ) { over, eng, gbx, tireActive, tireSummary ->
        SafetyAlertFlags(over, eng, gbx, tireActive, tireSummary)
    }

    private val obdCombinedFlow = combine(
        obd2Manager.snapshot,
        obd2Manager.discoveredDevices,
        TripTrackerService.isRunning
    ) { snap, devs, trackerRunning -> Triple(snap, devs, trackerRunning) }

    private val alertsFlow = combine(
        safetyAlertFlagsFlow,
        activeMaintenanceAlertFlow,
        isAlertTonePlayingFlow,
        liveTripExtraSecondsFlow,
        obdCombinedFlow
    ) { safety, maintenance, tonePlaying, tripExtraSec, obdTriple ->
        AlertUiBundle(
            overspeedActive = safety.overspeedActive,
            engineTempActive = safety.engineTempActive,
            gearboxTempActive = safety.gearboxTempActive,
            tirePressureActive = safety.tirePressureActive,
            lowTireSummary = safety.lowTireSummary,
            maintenanceBanner = maintenance,
            isTonePlaying = tonePlaying,
            liveTripExtraSec = tripExtraSec,
            isTrackerRunning = obdTriple.third,
            obdSnapshot = obdTriple.first,
            obdDevices = obdTriple.second
        )
    }

    private val appUpdateBundleFlow = combine(
        appUpdateController.checkState,
        appUpdateController.installState,
        appUpdateController.dismissedBannerTag
    ) { checkState, installState, dismissedTag ->
        val availableTag = (checkState as? UpdateCheckState.UpdateAvailable)?.releaseTag
        AppUpdateUiBundle(
            checkState = checkState,
            installState = installState,
            isBannerDismissed = availableTag != null && availableTag == dismissedTag
        )
    }

    private data class SmartCoachUiBundle(
        val activeBanner: SmartCoachBannerState?,
        val aiAdviceState: AiAdviceUiState,
        val selectedAdvice: SmartAdviceItem?,
        val isDialogOpen: Boolean
    )

    private val smartCoachBundleFlow = combine(
        activeSmartBannerFlow,
        aiAdviceStateFlow,
        selectedSmartAdviceFlow,
        isSmartLibraryOpenFlow
    ) { banner, aiState, selectedAdvice, isDialogOpen ->
        SmartCoachUiBundle(
            activeBanner = banner,
            aiAdviceState = aiState,
            selectedAdvice = selectedAdvice,
            isDialogOpen = isDialogOpen
        )
    }

    // Strips high-frequency volatile fields (speed, RPM, compass, pitch/roll) from root uiState
    // so sensors/GPS updates do not trigger full-screen recompositions.
    private val lowFrequencyTelemetryFlow = telemetryManager.state
        .map { tel ->
            tel.copy(
                speedKmh = 0,
                rawObdSpeedKmh = null,
                rpm = 750,
                compassBearingDeg = 0f,
                pitchDeg = 0f,
                rollDeg = 0f,
                longitudinalAccelMs2 = 0f
            )
        }
        .distinctUntilChanged()

    private val clockMinuteBucketFlow = clockFlow
        .map { it.minuteBucket }
        .distinctUntilChanged()

    private val gpsCoordForSolarFlow = lowFrequencyTelemetryFlow
        .map { it.latitude to it.longitude }
        .distinctUntilChanged()

    val solarDisplayState: StateFlow<SolarDisplayState> = combine(
        clockMinuteBucketFlow,
        prefsRepo.settingsFlow,
        gpsCoordForSolarFlow
    ) { minuteBucket, settings, gpsCoord ->
        val safeMillis = if (minuteBucket > 0L) minuteBucket * 60_000L else System.currentTimeMillis()
        computeSolarDisplayState(
            nowMillis = safeMillis,
            settings = settings,
            gpsLat = gpsCoord.first,
            gpsLon = gpsCoord.second
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = SolarDisplayState()
        )

    val uiState: StateFlow<CockpitUiState> = combine(
        prefsRepo.settingsFlow,
        lowFrequencyTelemetryFlow,
        connectivityMonitor.state,
        audioEngine.state,
        weatherFlow,
        clockMinuteBucketFlow,
        maintenanceRepo.maintenanceItems,
        maintenanceRepo.serviceHistory,
        locationPermissionFlow,
        deviceAppsFlow,
        deviceAppsLoadingFlow,
        alertsFlow,
        appUpdateBundleFlow,
        smartCoachBundleFlow
    ) { values ->
        val settings = values[0] as CockpitSettings
        if (!settingsLoadedFlow.value) {
            settingsLoadedFlow.value = true
        }
        val telemetry = values[1] as VehicleTelemetryState
        val connectivity = values[2] as SystemConnectivityState
        val music = values[3] as MusicPlayerState
        val weather = values[4] as WeatherUiState
        val minuteBucket = values[5] as Long
        @Suppress("UNCHECKED_CAST")
        val items = values[6] as List<MaintenanceItemEntity>
        @Suppress("UNCHECKED_CAST")
        val history = values[7] as List<ServiceHistoryEntity>
        val hasPerm = values[8] as Boolean
        @Suppress("UNCHECKED_CAST")
        val apps = values[9] as List<InstalledAppInfo>
        val appsLoading = values[10] as Boolean
        val alertBundle = values[11] as AlertUiBundle
        val appUpdateBundle = values[12] as AppUpdateUiBundle
        val smartCoachBundle = values[13] as SmartCoachUiBundle

        val safeOdometerKm = if (settings.odometerKm.isFinite()) settings.odometerKm else 0.0
        val cards = items.map { item ->
            val safeInterval = item.intervalKm.coerceAtLeast(1)
            val driven = (safeOdometerKm - item.lastServiceKm).coerceAtLeast(0.0)
            val remaining = (safeInterval - driven).coerceAtLeast(0.0)
            val consumed = ((driven / safeInterval.toDouble()) * 100.0).toInt().coerceIn(0, 100)
            val remainPct = (100 - consumed).coerceIn(0, 100)
            MaintenanceCardModel(
                entity = item,
                distanceDrivenKm = driven,
                remainingKm = remaining,
                consumedPercent = consumed,
                remainingPercent = remainPct
            )
        }

        val prayerTimes = computePrayerState(
            minuteBucket = minuteBucket,
            cityId = settings.selectedCityId,
            gpsLat = telemetry.latitude,
            gpsLon = telemetry.longitude
        )

        CockpitUiState(
            settings = settings,
            telemetry = telemetry,
            connectivity = connectivity,
            music = music,
            weather = weather,
            prayerTimes = prayerTimes,
            clockDate = ClockDateState(),
            maintenanceCards = cards,
            serviceHistory = history,
            deviceApps = apps,
            isDeviceAppsLoading = appsLoading,
            hasLocationPermission = hasPerm,
            overspeedAlertActive = alertBundle.overspeedActive,
            engineTempAlertActive = alertBundle.engineTempActive,
            gearboxTempAlertActive = alertBundle.gearboxTempActive,
            tirePressureAlertActive = alertBundle.tirePressureActive,
            lowTireAlertSummaryAr = alertBundle.lowTireSummary,
            activeMaintenanceAlert = alertBundle.maintenanceBanner,
            isAlertTonePlaying = alertBundle.isTonePlaying,
            liveTripElapsedSeconds = settings.tripElapsedSeconds + alertBundle.liveTripExtraSec,
            isBackgroundTripTrackerRunning = alertBundle.isTrackerRunning,
            obdSnapshot = alertBundle.obdSnapshot,
            obdDevices = alertBundle.obdDevices,
            appUpdate = appUpdateBundle,
            activeSmartBanner = smartCoachBundle.activeBanner,
            aiAdviceState = smartCoachBundle.aiAdviceState,
            selectedSmartAdviceForReader = smartCoachBundle.selectedAdvice,
            isSmartLibraryDialogOpen = smartCoachBundle.isDialogOpen
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = CockpitUiState()
        )

    init {
        startClockTicker()
        appUpdateController.startObservingInstallStatus()
        viewModelScope.launch(Dispatchers.Default) {
            delay(220L)
            observeSpeedAndStreetAlerts()
            observeVehicleSafetyAlerts()
            observeMaintenanceReminders()
            observeObd2Connection()
            observeBackgroundTripTracker()
            offRoadController.startObserving()
            observeInclinometer3DCalibration()
            observeRoadHazardRadar()
            observeWakeWordPreference()
            runStartupAthkarAndSmartCoachSequence()
            startTravelRestMonitor()
            observePeriodicTipsCacheAndAutoRefresh()
            startProactiveCarOwnerMonitoring()
        }
        viewModelScope.launch(Dispatchers.IO) {
            val initialSettings = prefsRepo.settingsFlow.first()
            telemetryManager.setInclinometer3DCalibration(
                initialSettings.offRoadRefGx,
                initialSettings.offRoadRefGy,
                initialSettings.offRoadRefGz
            )
            if (initialSettings.btTiltLastDeviceAddress.isNotBlank()) {
                bluetoothTiltSensorManager.restoreLastSavedDevice(
                    address = initialSettings.btTiltLastDeviceAddress,
                    name = initialSettings.btTiltLastDeviceName,
                    isBle = initialSettings.btTiltLastDeviceIsBle,
                    autoConnectIfPossible = false
                )
            }
            maintenanceRepo.ensureSeeded(initialSettings.odometerKm)
            delay(750L)
            connectivityMonitor.startMonitoring()
            telemetryManager.startCompassUpdates()
            screenPowerReceiver.register()
            delay(750L)
            obd2Manager.startMonitoring(
                autoConnect = initialSettings.obdAutoConnect,
                adapterType = initialSettings.obdAdapterType,
                savedAddress = initialSettings.obdPreferredDeviceAddress,
                host = initialSettings.obdWifiHost,
                port = initialSettings.obdWifiPort
            )
            refreshWeather()
            delay(1_100L)
            refreshDeviceApps()
            delay(2_800L)
            checkForAppUpdates(silentIfError = true)
        }
    }

    private fun observeWakeWordPreference() {
        viewModelScope.launch(Dispatchers.Default) {
            prefsRepo.settingsFlow
                .map { it.wakeWordAutoListenEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    handsFreeController.setWakeWordEnabled(enabled)
                }
        }
        viewModelScope.launch(Dispatchers.Default) {
            prefsRepo.settingsFlow
                .map { it.smartAdvisorVoiceName }
                .distinctUntilChanged()
                .collect { voiceName ->
                    unifiedPuckVoiceEngine.setVoiceName(voiceName)
                }
        }
    }

    private fun observeInclinometer3DCalibration() {
        viewModelScope.launch(Dispatchers.Default) {
            prefsRepo.settingsFlow
                .map { Triple(it.offRoadRefGx, it.offRoadRefGy, it.offRoadRefGz) }
                .distinctUntilChanged()
                .collect { (gx, gy, gz) ->
                    telemetryManager.setInclinometer3DCalibration(gx, gy, gz)
                }
        }
    }

    private data class ObdConfigKey(
        val autoConnect: Boolean,
        val adapterType: ObdAdapterType,
        val savedAddress: String,
        val host: String,
        val port: Int
    )

    private fun observeObd2Connection() {
        viewModelScope.launch(Dispatchers.Default) {
            obd2Manager.snapshot.collect { snap ->
                telemetryManager.applyObdSnapshot(snap)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.settingsFlow
                .map { s ->
                    ObdConfigKey(
                        autoConnect = s.obdAutoConnect,
                        adapterType = s.obdAdapterType,
                        savedAddress = s.obdPreferredDeviceAddress,
                        host = s.obdWifiHost,
                        port = s.obdWifiPort
                    )
                }
                .distinctUntilChanged()
                .collect { cfg ->
                    obd2Manager.updateConfig(
                        autoConnect = cfg.autoConnect,
                        adapterType = cfg.adapterType,
                        savedAddress = cfg.savedAddress,
                        host = cfg.host,
                        port = cfg.port
                    )
                }
        }
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.settingsFlow
                .map { s -> Triple(s.cachedTcuHeader, s.cachedTcuRxFilter, s.cachedTcuPid) }
                .distinctUntilChanged()
                .collect { (header, rxFilter, pid) ->
                    obd2Manager.setCachedTcuConfig(
                        header = header,
                        rxFilter = rxFilter,
                        pid = pid
                    )
                }
        }
        viewModelScope.launch(Dispatchers.Default) {
            prefsRepo.settingsFlow
                .map { s -> s.speedCalibrationPercent to s.speedCalibrationOffsetKmh }
                .distinctUntilChanged()
                .collect { (percent, offsetKmh) ->
                    telemetryManager.setSpeedCalibration(
                        percent = percent,
                        offsetKmh = offsetKmh
                    )
                }
        }
        viewModelScope.launch(Dispatchers.Default) {
            prefsRepo.settingsFlow
                .map { s -> Triple(s.lightSourceMode, s.obdTurnSignalSyncEnabled, s.canbusListenerEnabled) }
                .distinctUntilChanged()
                .collect { (mode, obdSync, canbusEnabled) ->
                    obd2Manager.setBcmTurnSignalSyncEnabled(obdSync)
                    telemetryManager.setLightingAndSignalConfig(
                        lightSourceMode = mode,
                        obdTurnSignalSyncEnabled = obdSync,
                        canbusListenerEnabled = canbusEnabled
                    )
                }
        }
        viewModelScope.launch(Dispatchers.Default) {
            solarDisplayState
                .map { it.isNight }
                .distinctUntilChanged()
                .collect { isNight ->
                    telemetryManager.updateGpsSunsetNightState(isNight)
                }
        }
    }

    private fun observeBackgroundTripTracker() {
        viewModelScope.launch(Dispatchers.Default) {
            combine(
                locationPermissionFlow,
                prefsRepo.settingsFlow.map { it.tripBackgroundTrackingEnabled }.distinctUntilChanged()
            ) { perm, enabled -> perm to enabled }
                .distinctUntilChanged()
                .collect { (hasPerm, enabled) ->
                    syncBackgroundTripService(hasPerm, enabled)
                }
        }
    }

    private fun syncBackgroundTripService(hasLocationPerm: Boolean, enabled: Boolean) {
        val ctx = getApplication<Application>()
        if (hasLocationPerm && enabled) {
            if (!TripTrackerService.isRunning.value) {
                TripTrackerService.start(ctx)
            }
        } else if (TripTrackerService.isRunning.value) {
            TripTrackerService.stop(ctx)
        }
    }

    private data class SpeedAlertConfig(
        val overspeedAlertEnabled: Boolean,
        val soundEnabled: Boolean,
        val gpsAutoSpeedLimit: Boolean,
        val manualSpeedLimit: Int
    )

    private fun observeSpeedAndStreetAlerts() {
        viewModelScope.launch(Dispatchers.Default) {
            val speedConfigFlow = prefsRepo.settingsFlow
                .map { s ->
                    SpeedAlertConfig(
                        overspeedAlertEnabled = s.overspeedAlertEnabled,
                        soundEnabled = s.speedAlertSoundEnabled,
                        gpsAutoSpeedLimit = s.gpsAutoSpeedLimit,
                        manualSpeedLimit = s.speedLimitKmh
                    )
                }
                .distinctUntilChanged()
            combine(speedConfigFlow, telemetryManager.state) { cfg, telemetry ->
                cfg to telemetry
            }.collect { (cfg, telemetry) ->
                val effectiveLimit = if (cfg.gpsAutoSpeedLimit && telemetry.gpsRoadSpeedLimitKmh != null) {
                    telemetry.gpsRoadSpeedLimitKmh
                } else {
                    cfg.manualSpeedLimit
                }

                // Street entry is now a silent visual notification ONLY (no audio tone on street entry)
                if (telemetry.streetEntryEventId > lastHandledStreetEventId) {
                    lastHandledStreetEventId = telemetry.streetEntryEventId
                }

                if (!cfg.overspeedAlertEnabled) {
                    overspeedLingerJob?.cancel()
                    overspeedAlertActiveFlow.value = false
                    if (wasOverSpeedLimit &&
                        !tirePressureAlertActiveFlow.value &&
                        !engineTempAlertActiveFlow.value &&
                        !gearboxTempAlertActiveFlow.value
                    ) {
                        stopAlertTone()
                    }
                    wasOverSpeedLimit = false
                    return@collect
                }

                // Trigger 5-second loud alarm & 5-second visual warning ONLY when exceeding speed limit
                val isOver = shouldTriggerOverspeedAlert(
                    overspeedAlertEnabled = cfg.overspeedAlertEnabled,
                    speedKmh = telemetry.speedKmh,
                    effectiveLimitKmh = effectiveLimit
                )
                val now = System.currentTimeMillis()
                if (isOver) {
                    overspeedAlertActiveFlow.value = true
                    overspeedLingerJob?.cancel()
                    if ((!wasOverSpeedLimit || now - lastOverspeedAlarmMillis >= 15_000L) && cfg.soundEnabled) {
                        lastOverspeedAlarmMillis = now
                        playLoudFiveSecondAlert()
                        unifiedPuckVoiceEngine.speak(
                            textAr = "انتبه، تجاوزت السرعة المحددة",
                            priority = PuckSpeechPriority.SAFETY_ALERT,
                            allowOverAthkar = false,
                            playSubtleChimeIfUncachedOffline = false
                        )
                    }
                } else if (wasOverSpeedLimit && overspeedAlertActiveFlow.value) {
                    // Keep warning visible for 5 seconds only after dropping below speed limit
                    overspeedLingerJob?.cancel()
                    overspeedLingerJob = viewModelScope.launch {
                        delay(5_000L)
                        overspeedAlertActiveFlow.value = false
                    }
                }
                wasOverSpeedLimit = isOver
            }
        }
    }

    private data class SafetyThresholdsConfig(
        val engineTempWarningC: Int,
        val gearboxTempWarningC: Int,
        val tirePressureAlertPsi: Int,
        val sandTireModeEnabled: Boolean
    )

    private fun observeVehicleSafetyAlerts() {
        viewModelScope.launch(Dispatchers.Default) {
            val safetyThresholdsFlow = prefsRepo.settingsFlow
                .map { s ->
                    SafetyThresholdsConfig(
                        engineTempWarningC = s.engineTempWarningC,
                        gearboxTempWarningC = s.gearboxTempWarningC,
                        tirePressureAlertPsi = s.tirePressureAlertPsi,
                        sandTireModeEnabled = s.offRoadSandTireModeEnabled
                    )
                }
                .distinctUntilChanged()
            combine(safetyThresholdsFlow, telemetryManager.state) { thresholds, telemetry ->
                thresholds to telemetry
            }.collect { (thresholds, telemetry) ->
                val engineTempWarningC = thresholds.engineTempWarningC
                val gearboxTempWarningC = thresholds.gearboxTempWarningC
                val tirePressureAlertPsi = if (thresholds.sandTireModeEnabled) 12 else thresholds.tirePressureAlertPsi
                val now = System.currentTimeMillis()

                // Sand-exit speed reminder: if still in sand deflation mode at >= 60 km/h for >= 45s
                offRoadController.onSandExitSpeedSample(thresholds.sandTireModeEnabled, telemetry.speedKmh, now)

                // 1. Engine Coolant Temperature Warning (default >= 105°C, 5-second visual + audio alert)
                val isEngineHot = telemetry.engineTempC >= engineTempWarningC
                if (isEngineHot) {
                    if (!wasEngineOverheated || now - lastEngineAlarmMillis >= 25_000L) {
                        lastEngineAlarmMillis = now
                        engineTempAlertActiveFlow.value = true
                        engineAlertJob?.cancel()
                        engineAlertJob = viewModelScope.launch {
                            delay(5_000L)
                            engineTempAlertActiveFlow.value = false
                        }
                        playLoudFiveSecondAlert()
                        unifiedPuckVoiceEngine.speak(
                            textAr = "تحذير، حرارة المكينة مرتفعة، خفف السرعة وتوقف بأمان",
                            priority = PuckSpeechPriority.CRITICAL_DANGER,
                            bundledClip = PuckVoiceClip.ENGINE_HOT,
                            speakDynamicAfterClip = false,
                            allowOverAthkar = true,
                            playSubtleChimeIfUncachedOffline = false
                        )
                    }
                } else {
                    engineAlertJob?.cancel()
                    engineTempAlertActiveFlow.value = false
                }
                wasEngineOverheated = isEngineHot

                // 2. Gearbox Fluid Temperature Warning (default >= 105°C, 5-second visual + audio alert)
                val isGearboxHot = telemetry.gearboxTempC >= gearboxTempWarningC
                if (isGearboxHot) {
                    if (!wasGearboxOverheated || now - lastGearboxAlarmMillis >= 25_000L) {
                        lastGearboxAlarmMillis = now
                        gearboxTempAlertActiveFlow.value = true
                        gearboxAlertJob?.cancel()
                        gearboxAlertJob = viewModelScope.launch {
                            delay(5_000L)
                            gearboxTempAlertActiveFlow.value = false
                        }
                        playLoudFiveSecondAlert()
                        unifiedPuckVoiceEngine.speak(
                            textAr = "تحذير، حرارة القير مرتفعة، هدّئ القيادة وافحص التبريد",
                            priority = PuckSpeechPriority.CRITICAL_DANGER,
                            allowOverAthkar = true,
                            playSubtleChimeIfUncachedOffline = false
                        )
                    }
                } else {
                    gearboxAlertJob?.cancel()
                    gearboxTempAlertActiveFlow.value = false
                }
                wasGearboxOverheated = isGearboxHot

                // 3. Tire Pressure Warning (respects Sand Deflation Mode: 12 PSI floor when active)
                val tires = listOf(
                    telemetry.frontLeftTire,
                    telemetry.frontRightTire,
                    telemetry.rearLeftTire,
                    telemetry.rearRightTire
                )
                val lowTires = tires.filter { it.pressurePsi <= tirePressureAlertPsi }
                if (lowTires.isNotEmpty()) {
                    val key = lowTires.map { it.id }.sorted().joinToString(",")
                    lowTireAlertSummaryFlow.value = lowTires.joinToString(" • ") {
                        "${it.labelAr} (${it.pressurePsi} PSI)"
                    }
                    if (key != dismissedTireAlertKey) {
                        tirePressureAlertActiveFlow.value = true
                        startContinuousTireAlarm()
                        val minLowPsi = lowTires.minOf { it.pressurePsi }
                        val lowTireAlert = proactiveCarOwnerAdvisor.evaluateLowTireEvent(
                            lowTiresSummaryAr = lowTireAlertSummaryFlow.value,
                            minTirePsi = minLowPsi,
                            isLiveOrDemo = telemetry.hasLiveTpms || telemetry.isObdConnected || telemetry.isDemoSimulationActive
                        )
                        if (lowTireAlert != null) {
                            emitProactiveAlert(lowTireAlert, autoSpeakIfEnabled = true)
                        }
                    }
                } else {
                    if (tires.all { it.pressurePsi >= 30 } || thresholds.sandTireModeEnabled) {
                        dismissedTireAlertKey = null
                    }
                    stopContinuousTireAlarm()
                    tirePressureAlertActiveFlow.value = false
                    lowTireAlertSummaryFlow.value = ""
                }
            }
        }
    }

    private fun observeMaintenanceReminders() {
        viewModelScope.launch(Dispatchers.Default) {
            combine(
                prefsRepo.settingsFlow.map { it.odometerKm }.distinctUntilChanged(),
                maintenanceRepo.maintenanceItems
            ) { odometerKm, items ->
                odometerKm to items
            }.collect { (odometerKm, items) ->
                if (items.isEmpty()) return@collect
                val safeOdometerKm = if (odometerKm.isFinite()) odometerKm else 0.0
                val alertCards = items.map { item ->
                    val safeInterval = item.intervalKm.coerceAtLeast(1)
                    val driven = (safeOdometerKm - item.lastServiceKm).coerceAtLeast(0.0)
                    val remaining = (safeInterval - driven).coerceAtLeast(0.0)
                    val consumed = ((driven / safeInterval.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                    val remainPct = (100 - consumed).coerceIn(0, 100)
                    MaintenanceCardModel(item, driven, remaining, consumed, remainPct)
                }.filter { it.statusLevel != MaintenanceStatusLevel.OPTIMAL }

                // Clean out keys that returned to OPTIMAL after service reset
                val activeKeys = alertCards.map { "${it.entity.id}_${it.statusLevel.name}" }.toSet()
                notifiedMaintenanceKeys.retainAll(activeKeys)

                val newlyDue = alertCards
                    .sortedByDescending { it.consumedPercent }
                    .firstOrNull { "${it.entity.id}_${it.statusLevel.name}" !in notifiedMaintenanceKeys }

                if (newlyDue != null) {
                    notifiedMaintenanceKeys.add("${newlyDue.entity.id}_${newlyDue.statusLevel.name}")
                    val isCrit = newlyDue.statusLevel == MaintenanceStatusLevel.CRITICAL
                    val detail = if (isCrit) {
                        "تجاوز الاستهلاك ${newlyDue.consumedPercent}% — المتبقي ${String.format(Locale.US, "%,.0f", newlyDue.remainingKm)} كم"
                    } else {
                        "اقترب موعد الصيانة (${newlyDue.consumedPercent}%) — المتبقي ${String.format(Locale.US, "%,.0f", newlyDue.remainingKm)} كم"
                    }
                    triggerMaintenanceReminderAlert(
                        banner = MaintenanceReminderBanner(
                            id = newlyDue.entity.id,
                            titleAr = "تذكير صيانة: ${newlyDue.entity.titleAr}",
                            detailAr = detail,
                            isCritical = isCrit
                        ),
                        playSound = false
                    )
                    if (uiState.value.settings.smartAdvisorVoiceReplyEnabled) {
                        unifiedPuckVoiceEngine.speak(
                            textAr = "تذكير صيانة، ${newlyDue.entity.titleAr}، $detail",
                            priority = if (isCrit) PuckSpeechPriority.SAFETY_ALERT else PuckSpeechPriority.TOUR_OR_TIP,
                            allowOverAthkar = false
                        )
                    }
                }
            }
        }
    }

    private fun triggerMaintenanceReminderAlert(
        banner: MaintenanceReminderBanner,
        playSound: Boolean
    ) {
        activeMaintenanceAlertFlow.value = banner
        maintenanceBannerJob?.cancel()
        maintenanceBannerJob = viewModelScope.launch {
            delay(12_000L)
            activeMaintenanceAlertFlow.value = null
        }
        if (playSound) {
            playLoudFiveSecondAlert()
        }
    }

    private fun getOrCreateToneGeneratorLocked(): ToneGenerator {
        return toneGenerator ?: ToneGenerator(AudioManager.STREAM_ALARM, 100).also {
            toneGenerator = it
        }
    }

    /** Plays a crisp alarm tone on STREAM_ALARM for 5 seconds on overspeed or thermal alerts. */
    fun playLoudFiveSecondAlert() {
        if (continuousTireAlarmJob?.isActive == true) return
        alertToneJob?.cancel()
        alertToneJob = viewModelScope.launch(Dispatchers.Default) {
            isAlertTonePlayingFlow.value = true
            try {
                val startTime = System.currentTimeMillis()
                while (isActive && System.currentTimeMillis() - startTime < 5_000L) {
                    synchronized(toneLock) {
                        getOrCreateToneGeneratorLocked()
                            .startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 460)
                    }
                    delay(580L)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            } finally {
                synchronized(toneLock) {
                    runCatching { toneGenerator?.stopTone() }
                }
                if (continuousTireAlarmJob?.isActive != true) {
                    isAlertTonePlayingFlow.value = false
                }
            }
        }
    }

    /** Plays a persistent alarm loop on STREAM_ALARM for low tire pressure until manually dismissed. */
    private fun startContinuousTireAlarm() {
        if (continuousTireAlarmJob?.isActive == true) return
        alertToneJob?.cancel()
        continuousTireAlarmJob = viewModelScope.launch(Dispatchers.Default) {
            isAlertTonePlayingFlow.value = true
            try {
                while (isActive && tirePressureAlertActiveFlow.value) {
                    synchronized(toneLock) {
                        getOrCreateToneGeneratorLocked()
                            .startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 520)
                    }
                    delay(700L)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            } finally {
                synchronized(toneLock) {
                    runCatching { toneGenerator?.stopTone() }
                }
                isAlertTonePlayingFlow.value = false
            }
        }
    }

    private fun stopContinuousTireAlarm() {
        continuousTireAlarmJob?.cancel()
        continuousTireAlarmJob = null
        if (alertToneJob?.isActive != true) {
            isAlertTonePlayingFlow.value = false
            synchronized(toneLock) {
                runCatching { toneGenerator?.stopTone() }
            }
        }
    }

    fun stopAlertTone() {
        alertToneJob?.cancel()
        continuousTireAlarmJob?.cancel()
        continuousTireAlarmJob = null
        isAlertTonePlayingFlow.value = false
        synchronized(toneLock) {
            runCatching { toneGenerator?.stopTone() }
        }
    }

    fun dismissTirePressureAlert() {
        val telemetry = telemetryManager.state.value
        val threshold = uiState.value.settings.tirePressureAlertPsi
        val lowIds = listOf(
            telemetry.frontLeftTire,
            telemetry.frontRightTire,
            telemetry.rearLeftTire,
            telemetry.rearRightTire
        ).filter { it.pressurePsi <= threshold }
            .map { it.id }
            .sorted()
            .joinToString(",")
        if (lowIds.isNotEmpty()) {
            dismissedTireAlertKey = lowIds
        }
        stopContinuousTireAlarm()
        tirePressureAlertActiveFlow.value = false
    }

    fun dismissActiveAlerts() {
        stopAlertTone()
        overspeedLingerJob?.cancel()
        overspeedAlertActiveFlow.value = false
        engineAlertJob?.cancel()
        engineTempAlertActiveFlow.value = false
        gearboxAlertJob?.cancel()
        gearboxTempAlertActiveFlow.value = false
        if (tirePressureAlertActiveFlow.value) {
            dismissTirePressureAlert()
        }
        maintenanceBannerJob?.cancel()
        activeMaintenanceAlertFlow.value = null
        telemetryManager.dismissStreetEntryAlert()
    }

    fun refreshDeviceApps() {
        viewModelScope.launch {
            deviceAppsLoadingFlow.value = true
            deviceAppsFlow.value = DeviceAppsLoader.loadInstalledApps(getApplication())
            deviceAppsLoadingFlow.value = false
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch(Dispatchers.Default) {
            clockFlow.value = buildClockDateState()
            while (isActive) {
                delay(1000L)
                val next = buildClockDateState()
                if (next != clockFlow.value) {
                    clockFlow.value = next
                }
                val tel = telemetryManager.state.value
                val isDriving = tel.speedKmh > 0 || tel.isDemoSimulationActive || tel.rpm > 1050
                if (TripTrackerService.isRunning.value || !isDriving) {
                    // Flush any accumulated seconds once when stopping or handing off to TripTrackerService,
                    // then stay completely idle so stationary HUD doesn't recompose every second.
                    val pending = liveTripExtraSecondsFlow.value
                    if (pending > 0L) {
                        liveTripExtraSecondsFlow.value = 0L
                        if (!TripTrackerService.isRunning.value) {
                            prefsRepo.addTripElapsedSeconds(pending)
                        }
                    }
                } else {
                    val nextExtra = liveTripExtraSecondsFlow.value + 1L
                    if (nextExtra >= 30L) {
                        liveTripExtraSecondsFlow.value = 0L
                        prefsRepo.addTripElapsedSeconds(nextExtra)
                    } else {
                        liveTripExtraSecondsFlow.value = nextExtra
                    }
                }
            }
        }
    }

    private fun buildClockDateState(): ClockDateState {
        val now = Date()
        val timeFmt = SimpleDateFormat("hh:mm", Locale.US)
        val amPmFmt = SimpleDateFormat("a", Locale.US)
        val isAm = amPmFmt.format(now).equals("AM", ignoreCase = true)
        val weekday = formatArabicWeekday(now)
        val dateNum = formatNumericDate(now)
        return ClockDateState(
            timeText = timeFmt.format(now),
            periodAr = if (isAm) "ص" else "م",
            weekdayAr = weekday,
            numericDateText = dateNum,
            dateTextAr = if (weekday.isNotEmpty()) "$weekday • $dateNum" else dateNum,
            minuteBucket = now.time / 60_000L
        )
    }

    fun onLocationPermissionResult(granted: Boolean) {
        locationPermissionFlow.value = granted
        if (granted) {
            viewModelScope.launch(Dispatchers.Default) {
                telemetryManager.startGpsUpdates()
            }
            refreshWeather()
        }
        viewModelScope.launch(Dispatchers.Default) {
            delay(150L)
            syncBackgroundTripService(granted, uiState.value.settings.tripBackgroundTrackingEnabled)
        }
    }

    fun refreshWeather() {
        viewModelScope.launch {
            val settings = prefsRepo.settingsFlow.first()
            val tel = telemetryManager.state.value
            val presetCity = WeatherPresets.findById(settings.selectedCityId)
            val gpsLat = tel.latitude
            val gpsLon = tel.longitude
            val useGps = settings.selectedCityId == "gps" && gpsLat != null && gpsLon != null

            val lat = if (useGps) gpsLat else presetCity.lat
            val lon = if (useGps) gpsLon else presetCity.lon
            val label = if (useGps) "موقعي الحالي" else presetCity.nameAr

            weatherFlow.value = WeatherUiState.Loading
            val fetched = weatherService.fetchCurrentWeather(lat, lon, label, useGps)
            weatherFlow.value = fetched
            if (fetched is WeatherUiState.Ready) {
                val previous = lastReadyWeatherSnapshot
                lastReadyWeatherSnapshot = fetched
                val shiftAlert = proactiveCarOwnerAdvisor.evaluateWeatherTransition(
                    previous = previous,
                    current = fetched,
                    nowMillis = System.currentTimeMillis()
                )
                if (shiftAlert != null) {
                    emitProactiveAlert(shiftAlert, autoSpeakIfEnabled = false)
                }
            }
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
        liveTripExtraSecondsFlow.value = 0L
        viewModelScope.launch { prefsRepo.resetTrip() }
    }

    fun resetTripBMeter() {
        viewModelScope.launch { prefsRepo.resetTripB() }
    }

    fun resetAllTripMeters() {
        liveTripExtraSecondsFlow.value = 0L
        viewModelScope.launch { prefsRepo.resetAllTripMeters() }
    }

    fun resetAllMetersIncludingOdometer() {
        liveTripExtraSecondsFlow.value = 0L
        viewModelScope.launch { prefsRepo.resetAllMetersIncludingOdometer() }
    }

    fun setTripCustomScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setTripCustomScale(scale) }
    }

    fun setTripBackgroundTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setTripBackgroundTrackingEnabled(enabled)
            syncBackgroundTripService(locationPermissionFlow.value, enabled)
        }
    }

    fun setMiniMapSizeFractions(widthFraction: Float, heightFraction: Float) {
        viewModelScope.launch { prefsRepo.setMiniMapSizeFractions(widthFraction, heightFraction) }
    }

    fun setMiniMapAutoLaunchGoogleMaps(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setMiniMapAutoLaunchGoogleMaps(enabled) }
    }

    fun setDockTabVisible(route: String, visible: Boolean) {
        viewModelScope.launch { prefsRepo.setDockTabVisible(route, visible) }
    }

    fun moveDockTab(route: String, delta: Int) {
        viewModelScope.launch { prefsRepo.moveDockTab(route, delta) }
    }

    fun moveDockTabToIndex(key: String, targetIndex: Int) {
        viewModelScope.launch { prefsRepo.moveDockTabToIndex(key, targetIndex) }
    }

    fun swapDockTabs(routeA: String, routeB: String) {
        viewModelScope.launch { prefsRepo.swapDockTabs(routeA, routeB) }
    }

    fun addDockAppShortcut(packageName: String, targetIndex: Int? = null) {
        viewModelScope.launch { prefsRepo.addDockAppShortcut(packageName, targetIndex) }
    }

    fun replaceDockItemWithApp(oldKey: String, packageName: String) {
        viewModelScope.launch { prefsRepo.replaceDockItemWithApp(oldKey, packageName) }
    }

    fun moveHomeMiddleWidget(widgetKey: String, delta: Int) {
        viewModelScope.launch { prefsRepo.moveHomeMiddleWidget(widgetKey, delta) }
    }

    fun swapHomeMiddleWidgets(keyA: String, keyB: String) {
        viewModelScope.launch { prefsRepo.swapHomeMiddleWidgets(keyA, keyB) }
    }

    fun setHomeMiddleWidgetScale(widgetKey: String, scale: Float) {
        viewModelScope.launch { prefsRepo.setHomeMiddleWidgetScale(widgetKey, scale) }
    }

    fun setMiddleWidgetPosition(widgetKey: String, xFrac: Float, yFrac: Float) {
        viewModelScope.launch { prefsRepo.setMiddleWidgetPosition(widgetKey, xFrac, yFrac) }
    }

    fun setFloatingAdvisorPosition(xFrac: Float, yFrac: Float) {
        viewModelScope.launch { prefsRepo.setFloatingAdvisorPosition(xFrac, yFrac) }
    }

    fun bringMiddleWidgetToFront(widgetKey: String) {
        viewModelScope.launch { prefsRepo.bringMiddleWidgetToFront(widgetKey) }
    }

    fun moveHomeBottomTile(tileKey: String, delta: Int) {
        viewModelScope.launch { prefsRepo.moveHomeBottomTile(tileKey, delta) }
    }

    fun swapHomeBottomTiles(keyA: String, keyB: String) {
        viewModelScope.launch { prefsRepo.swapHomeBottomTiles(keyA, keyB) }
    }

    fun moveTopIcon(iconKey: String, delta: Int) {
        viewModelScope.launch { prefsRepo.moveTopIcon(iconKey, delta) }
    }

    fun swapTopIcons(keyA: String, keyB: String) {
        viewModelScope.launch { prefsRepo.swapTopIcons(keyA, keyB) }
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
            activeMaintenanceAlertFlow.value?.let {
                if (it.id == item.id) activeMaintenanceAlertFlow.value = null
            }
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
            triggerMaintenanceReminderAlert(
                banner = MaintenanceReminderBanner(
                    id = "created_${System.currentTimeMillis()}",
                    titleAr = "تم تفعيل تذكير: $titleAr",
                    detailAr = "سيتم تنبيهك كل ${String.format(Locale.US, "%,d", intervalKm.coerceAtLeast(500))} كم",
                    isCritical = false
                ),
                playSound = false
            )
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

    fun setCarOrientation(yawDeg: Float, pitchDeg: Float) {
        viewModelScope.launch { prefsRepo.setCarOrientation(yawDeg, pitchDeg) }
    }

    fun toggleHazardFlasher() {
        telemetryManager.toggleHazardFlasher()
    }

    fun setHazardFlasher(enabled: Boolean) {
        telemetryManager.setHazardFlasher(enabled)
    }

    fun setCarReactiveDrivingEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setCarReactiveDrivingEffectsEnabled(enabled) }
    }

    fun setCustomAccentColor(color: Color?) {
        viewModelScope.launch { prefsRepo.setCustomAccentColor(color) }
    }

    fun setTopIconsColor(color: Color?) {
        viewModelScope.launch { prefsRepo.setTopIconsColor(color) }
    }

    fun setMiddleIconsColor(color: Color?) {
        viewModelScope.launch { prefsRepo.setMiddleIconsColor(color) }
    }

    fun setBottomBarUnifiedColor(color: Color?) {
        viewModelScope.launch { prefsRepo.setBottomBarUnifiedColor(color) }
    }

    fun setUnifiedAllColors(color: Color) {
        viewModelScope.launch { prefsRepo.setUnifiedAllColors(color) }
    }

    fun resetCustomColorsToThemeDefault() {
        viewModelScope.launch { prefsRepo.resetCustomColorsToThemeDefault() }
    }

    fun selectSpeedometerStyle(style: SpeedometerStyle) {
        viewModelScope.launch { prefsRepo.setSpeedometerStyle(style) }
    }

    fun setSpeedometerBarColorPreset(preset: SpeedometerBarColorPreset) {
        viewModelScope.launch { prefsRepo.setSpeedometerBarColorPreset(preset) }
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

    fun setSelectedVehicleProfile(
        brandId: String,
        modelId: String,
        variantAr: String,
        colorId: String,
        displayName: String
    ) {
        viewModelScope.launch {
            prefsRepo.setSelectedVehicleProfile(
                brandId = brandId,
                modelId = modelId,
                variantAr = variantAr,
                colorId = colorId,
                displayName = displayName
            )
        }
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

    fun setWeatherIconStyle(style: WeatherIconStyle) {
        viewModelScope.launch { prefsRepo.setWeatherIconStyle(style) }
    }

    fun setWeatherScreenEffectStyle(style: WeatherScreenEffectStyle) {
        viewModelScope.launch { prefsRepo.setWeatherScreenEffectStyle(style) }
    }

    fun setWeatherEffectPreviewMode(mode: WeatherEffectPreviewMode) {
        viewModelScope.launch { prefsRepo.setWeatherEffectPreviewMode(mode) }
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

    fun setOverspeedAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setOverspeedAlertEnabled(enabled)
            if (!enabled) {
                overspeedLingerJob?.cancel()
                overspeedAlertActiveFlow.value = false
                wasOverSpeedLimit = false
                if (!tirePressureAlertActiveFlow.value &&
                    !engineTempAlertActiveFlow.value &&
                    !gearboxTempAlertActiveFlow.value
                ) {
                    stopAlertTone()
                }
            }
        }
    }

    fun setSpeedAlertSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSpeedAlertSoundEnabled(enabled)
            if (!enabled && !tirePressureAlertActiveFlow.value) stopAlertTone()
        }
    }

    fun setEngineTempWarningC(tempC: Int) {
        viewModelScope.launch { prefsRepo.setEngineTempWarningC(tempC) }
    }

    fun setGearboxTempWarningC(tempC: Int) {
        viewModelScope.launch { prefsRepo.setGearboxTempWarningC(tempC) }
    }

    fun setTirePressureAlertPsi(psi: Int) {
        viewModelScope.launch { prefsRepo.setTirePressureAlertPsi(psi) }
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

    fun setLeftDockSafePaddingDp(paddingDp: Int) {
        viewModelScope.launch { prefsRepo.setLeftDockSafePaddingDp(paddingDp) }
    }

    fun setTopBarAutoMode(auto: Boolean) {
        viewModelScope.launch { prefsRepo.setTopBarAutoMode(auto) }
    }

    fun setTopBarIconsAlignment(alignment: TopIconsAlignment) {
        viewModelScope.launch { prefsRepo.setTopBarIconsAlignment(alignment) }
    }

    fun setTopBarIconsScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setTopBarIconsScale(scale) }
    }

    fun setMiddleBarIconsScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setMiddleBarIconsScale(scale) }
    }

    fun setBottomBarIconsScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setBottomBarIconsScale(scale) }
    }

    fun setAllBarsIconsScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setAllBarsIconsScale(scale) }
    }

    fun resetBarsIconsScaleToDefault() {
        viewModelScope.launch { prefsRepo.resetBarsIconsScaleToDefault() }
    }

    fun setFontFamilyPreset(preset: CockpitFontFamilyPreset) {
        viewModelScope.launch { prefsRepo.setFontFamilyPreset(preset) }
    }

    fun setFontScaleMultiplier(scale: Float) {
        viewModelScope.launch { prefsRepo.setFontScaleMultiplier(scale) }
    }

    fun setBoldTextEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBoldTextEnabled(enabled) }
    }

    fun setFontColorPreset(preset: CockpitTextColorPreset) {
        viewModelScope.launch { prefsRepo.setFontColorPreset(preset) }
    }

    fun resetScreenDimensionsToAuto() {
        viewModelScope.launch { prefsRepo.resetScreenDimensionsToAuto() }
    }

    // OBD-II Multi-Adapter Controls
    fun onBluetoothPermissionResult(granted: Boolean) {
        if (granted) {
            obd2Manager.refreshBondedDevices()
            if (uiState.value.settings.obdAutoConnect) {
                obd2Manager.tryAutoConnectIfIdle(silentIfNone = true)
            }
        }
    }

    fun setObdAutoConnect(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setObdAutoConnect(enabled) }
    }

    fun setObdAdapterType(type: ObdAdapterType) {
        viewModelScope.launch { prefsRepo.setObdAdapterType(type) }
    }

    fun scanObdDevices() {
        obd2Manager.refreshBondedDevices()
        obd2Manager.startBleDiscovery()
    }

    fun connectObdDevice(device: ObdDeviceCandidate) {
        viewModelScope.launch {
            prefsRepo.setObdPreferredDevice(device.name, device.address)
            val chosenType = uiState.value.settings.obdAdapterType.let {
                if (it == ObdAdapterType.AUTO_SMART) device.adapterType else it
            }
            obd2Manager.connectByAddress(device.address, chosenType)
        }
    }

    fun connectObdWifi(host: String, port: Int) {
        viewModelScope.launch {
            prefsRepo.setObdAdapterType(ObdAdapterType.WIFI_TCP)
            prefsRepo.setObdWifiEndpoint(host, port)
            obd2Manager.connectWifi(host, port)
        }
    }

    fun autoConnectObdNow() {
        obd2Manager.refreshBondedDevices()
        obd2Manager.tryAutoConnectIfIdle(silentIfNone = false)
    }

    fun disconnectObd() {
        gearboxDiagnosticJob?.cancel()
        gearboxDiagnosticStateFlow.value = GearboxDiagnosticUiState.Idle
        bcmDiagnosticJob?.cancel()
        bcmDiagnosticStateFlow.value = BcmDiagnosticUiState.Idle
        tpmsDiscoveryJob?.cancel()
        tpmsDiscoveryStateFlow.value = TpmsDiscoveryUiState.Idle
        obd2Manager.disconnect(userInitiated = true)
    }

    fun discoverAndBindTpms(referencePsi: Int = 34) {
        val safeRef = referencePsi.coerceIn(20, 50)
        tpmsDiscoveryJob?.cancel()
        tpmsDiscoveryStateFlow.value = TpmsDiscoveryUiState.Scanning(
            TpmsDiscoveryProgress(
                statusAr = "جاري البحث عن وحدة حساسات الكفرات (TPMS ECU)..."
            )
        )
        tpmsDiscoveryJob = viewModelScope.launch(Dispatchers.IO) {
            val result = obd2Manager.discoverAndBindTpms(
                referencePsi = safeRef,
                onProgress = { progress ->
                    tpmsDiscoveryStateFlow.value = TpmsDiscoveryUiState.Scanning(progress)
                }
            )
            tpmsDiscoveryStateFlow.value = result
        }
    }

    fun selectNextTpmsCandidate() {
        val current = tpmsDiscoveryStateFlow.value as? TpmsDiscoveryUiState.Bound ?: return
        if (current.candidates.size <= 1) return
        val nextIndex = (current.activeIndex + 1) % current.candidates.size
        val nextCandidate = current.candidates[nextIndex]
        obd2Manager.applyBoundTpmsCandidate(nextCandidate)
        tpmsDiscoveryStateFlow.value = current.copy(
            activeCandidate = nextCandidate,
            activeIndex = nextIndex
        )
    }

    fun clearBoundTpmsProfile() {
        tpmsDiscoveryJob?.cancel()
        obd2Manager.clearBoundTpmsProfile()
        tpmsDiscoveryStateFlow.value = TpmsDiscoveryUiState.Idle
    }

    fun quickTestTpms220210() {
        viewModelScope.launch(Dispatchers.IO) {
            obd2Manager.quickTestGwm220210()
        }
    }

    fun diagnoseGearboxTempSensor() {
        gearboxDiagnosticJob?.cancel()
        gearboxDiagnosticStateFlow.value = GearboxDiagnosticUiState.Scanning
        gearboxDiagnosticJob = viewModelScope.launch(Dispatchers.IO) {
            val result = obd2Manager.diagnoseGearboxTempSensor()
            gearboxDiagnosticStateFlow.value = result
        }
    }

    fun diagnoseBcmLightingAndSignals() {
        bcmDiagnosticJob?.cancel()
        bcmDiagnosticStateFlow.value = BcmDiagnosticUiState.Scanning
        bcmDiagnosticJob = viewModelScope.launch(Dispatchers.IO) {
            val result = obd2Manager.diagnoseBcmLightingAndSignals()
            bcmDiagnosticStateFlow.value = result
        }
    }

    fun setLightSourceMode(mode: String) {
        val current = uiState.value.settings
        telemetryManager.setLightingAndSignalConfig(
            lightSourceMode = mode,
            obdTurnSignalSyncEnabled = current.obdTurnSignalSyncEnabled,
            canbusListenerEnabled = current.canbusListenerEnabled
        )
        viewModelScope.launch { prefsRepo.setLightSourceMode(mode) }
    }

    fun setObdTurnSignalSyncEnabled(enabled: Boolean) {
        val current = uiState.value.settings
        obd2Manager.setBcmTurnSignalSyncEnabled(enabled)
        telemetryManager.setLightingAndSignalConfig(
            lightSourceMode = current.lightSourceMode,
            obdTurnSignalSyncEnabled = enabled,
            canbusListenerEnabled = current.canbusListenerEnabled
        )
        viewModelScope.launch { prefsRepo.setObdTurnSignalSyncEnabled(enabled) }
    }

    fun setCanbusListenerEnabled(enabled: Boolean) {
        val current = uiState.value.settings
        telemetryManager.setLightingAndSignalConfig(
            lightSourceMode = current.lightSourceMode,
            obdTurnSignalSyncEnabled = current.obdTurnSignalSyncEnabled,
            canbusListenerEnabled = enabled
        )
        viewModelScope.launch { prefsRepo.setCanbusListenerEnabled(enabled) }
    }

    fun updateSystemUiNightMode(isNightMode: Boolean) {
        telemetryManager.updateSystemUiNightMode(isNightMode)
    }

    fun setSpeedCalibrationPercent(percent: Float) {
        val snapped = (kotlin.math.round(percent.coerceIn(-10f, 10f) * 2f) / 2f)
        val currentOffset = uiState.value.settings.speedCalibrationOffsetKmh
        telemetryManager.setSpeedCalibration(percent = snapped, offsetKmh = currentOffset)
        viewModelScope.launch {
            prefsRepo.setSpeedCalibrationPercent(snapped)
        }
    }

    fun setSpeedCalibrationOffsetKmh(offsetKmh: Int) {
        val clamped = offsetKmh.coerceIn(-8, 8)
        val currentPercent = uiState.value.settings.speedCalibrationPercent
        telemetryManager.setSpeedCalibration(percent = currentPercent, offsetKmh = clamped)
        viewModelScope.launch {
            prefsRepo.setSpeedCalibrationOffsetKmh(clamped)
        }
    }

    fun resetSpeedCalibration() {
        telemetryManager.setSpeedCalibration(percent = 0f, offsetKmh = 0)
        viewModelScope.launch {
            prefsRepo.resetSpeedCalibration()
        }
    }

    // Quran Radio & Audio Player
    fun selectQuranCategory(category: QuranStationCategory) = audioEngine.selectCategory(category)
    fun togglePlayPause() = audioEngine.togglePlayPause()
    fun nextTrack() = audioEngine.nextTrack()
    fun previousTrack() = audioEngine.previousTrack()
    fun selectTrack(index: Int) = audioEngine.selectTrack(index)
    fun seekMusic(fraction: Float) = audioEngine.seekToFraction(fraction)
    fun setMusicVolume(volume: Float) = audioEngine.setVolume(volume)
    fun toggleMusicShuffle() = audioEngine.toggleShuffle()
    fun toggleMusicRepeat() = audioEngine.toggleRepeat()
    fun addLocalAudioFile(uri: Uri) = audioEngine.addLocalAudioUri(uri)
    fun setPreferredPhoneAppPackage(packageName: String) {
        viewModelScope.launch { prefsRepo.setPreferredPhoneAppPackage(packageName) }
    }

    fun setPreferredNavigationAppPackage(packageName: String) {
        viewModelScope.launch { prefsRepo.setPreferredNavigationAppPackage(packageName) }
    }

    // In-App GitHub Auto-Updater (delegated to AppUpdateController)
    fun checkForAppUpdates(silentIfError: Boolean = false) =
        appUpdateController.checkForAppUpdates(silentIfError)

    fun setForegroundActivity(activity: Activity?) =
        appUpdateController.setForegroundActivity(activity)

    fun triggerOneTapAppUpdate(
        preferredUrl: String? = null,
        checkFirstIfNeeded: Boolean = false
    ) = appUpdateController.triggerOneTapAppUpdate(preferredUrl, checkFirstIfNeeded)

    fun launchReadyApkInstall(readyApk: ApkDownloadResult.ReadyToInstall) =
        appUpdateController.launchReadyApkInstall(readyApk)

    fun installPendingApkViaSystemChooser(readyApk: ApkDownloadResult.ReadyToInstall) =
        appUpdateController.installPendingApkViaSystemChooser(readyApk)

    fun resumePendingInstallIfPermitted() =
        appUpdateController.resumePendingInstallIfPermitted()

    fun onPackageInstallerStatusBroadcast(intent: Intent) =
        appUpdateController.onPackageInstallerStatusBroadcast(intent)

    fun dismissHomeUpdateBanner() =
        appUpdateController.dismissHomeUpdateBanner()

    // =========================================================================
    // Smart Vehicle Advice Library, Gemini AI Coach & Athkar Audio Integration
    // =========================================================================

    private fun shouldRunPowerAthkarNow(minCooldownMs: Long = 3_500L): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        synchronized(powerAthkarLock) {
            if (lastPowerAthkarTriggeredElapsedMs != 0L && (now - lastPowerAthkarTriggeredElapsedMs) < minCooldownMs) {
                return false
            }
            lastPowerAthkarTriggeredElapsedMs = now
            return true
        }
    }

    private fun hasExitHomePlayedRecently(cooldownMs: Long = 15L * 60_000L): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        synchronized(powerAthkarLock) {
            return lastExitHomeAthkarElapsedMs != 0L && (now - lastExitHomeAthkarElapsedMs) < cooldownMs
        }
    }

    private fun tryClaimExitHomeAthkar(cooldownMs: Long = 15L * 60_000L): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        synchronized(powerAthkarLock) {
            if (lastExitHomeAthkarElapsedMs != 0L && (now - lastExitHomeAthkarElapsedMs) < cooldownMs) {
                return false
            }
            lastExitHomeAthkarElapsedMs = now
            return true
        }
    }

    private fun triggerExitHomeAthkar(
        settings: CockpitSettings,
        triggerKey: String,
        queueIfBusy: Boolean
    ): Boolean {
        if (!tryClaimExitHomeAthkar()) return false
        val exitEntry = SmartVehicleLibrary.athkarEntries.first { it.kind == AthkarKind.EXIT_HOME }
        // Home Exit Athkar plays its own audio whenever athkarStartupEnabled is ON,
        // independently of athkarScreenToggleAudioEnabled and without being cut off.
        athkarVoicePlayer.speakArabic(
            text = exitEntry.spokenText,
            triggerKey = triggerKey,
            debounceMs = 1_000L,
            athkarKind = exitEntry.kind,
            queueIfBusy = queueIfBusy
        )
        if (settings.athkarScreenBannerEnabled || settings.athkarStartupEnabled) {
            showSmartBanner(
                SmartCoachBannerState(
                    id = exitEntry.id,
                    isAthkar = true,
                    titleAr = exitEntry.titleAr,
                    shortTextAr = exitEntry.arabicText,
                    athkarEntry = exitEntry,
                    durationMs = 10_000L
                )
            )
        }
        return true
    }

    private fun triggerScreenPowerAthkar(
        settings: CockpitSettings,
        triggerKey: String,
        queueIfBusy: Boolean
    ): Boolean {
        if (!settings.athkarScreenToggleAudioEnabled) return false
        // Never interrupt or conflict with an active or queued Home Exit Athkar recitation.
        if (athkarVoicePlayer.isActiveOrQueuedKind(AthkarKind.EXIT_HOME)) return false
        if (!shouldRunPowerAthkarNow(minCooldownMs = 3_500L)) return false
        val powerEntry = SmartVehicleLibrary.athkarEntries.first { it.kind == AthkarKind.SCREEN_POWER }
        athkarVoicePlayer.speakArabic(
            text = powerEntry.spokenText,
            triggerKey = triggerKey,
            debounceMs = 1_200L,
            athkarKind = powerEntry.kind,
            queueIfBusy = queueIfBusy
        )
        if (settings.athkarScreenBannerEnabled) {
            showSmartBanner(
                SmartCoachBannerState(
                    id = powerEntry.id,
                    isAthkar = true,
                    titleAr = powerEntry.titleAr,
                    shortTextAr = powerEntry.arabicText,
                    athkarEntry = powerEntry,
                    durationMs = 10_000L
                )
            )
        }
        return true
    }

    /**
     * When the car boots inside a shaded garage/carport and GPS takes several seconds to lock,
     * watch up to 90 seconds for the first GPS fix and queue Home Exit Athkar automatically
     * without interrupting any currently playing clip.
     */
    private fun launchDelayedHomeExitWatcher() {
        if (hasExitHomePlayedRecently()) return
        delayedHomeExitWatcherJob?.cancel()
        delayedHomeExitWatcherJob = viewModelScope.launch(Dispatchers.Default) {
            val lockedTel = withTimeoutOrNull(90_000L) {
                telemetryManager.state.first { it.latitude != null && it.longitude != null }
            } ?: return@launch

            val remainingWakeWaitMs = computeRemainingAthkarWakeDelayMs(
                wakeElapsedMs = lastScreenWakeElapsedMs,
                nowElapsedMs = android.os.SystemClock.elapsedRealtime()
            )
            if (remainingWakeWaitMs > 0L) {
                delay(remainingWakeWaitMs)
            }

            val latest = prefsRepo.settingsFlow.first()
            val delayedPlan = SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = latest.athkarStartupEnabled,
                athkarScreenToggleAudioEnabled = latest.athkarScreenToggleAudioEnabled,
                homeLat = latest.homeLatitude,
                homeLon = latest.homeLongitude,
                currentLat = lockedTel.latitude,
                currentLon = lockedTel.longitude,
                speedKmh = lockedTel.speedKmh,
                exitHomePlayedRecently = hasExitHomePlayedRecently(),
                isDelayedGpsArrival = true
            )
            if (delayedPlan == StartupAthkarPlan.PLAY_EXIT_HOME) {
                triggerExitHomeAthkar(
                    settings = latest,
                    triggerKey = "exit_home_delayed_gps",
                    queueIfBusy = true
                )
            }
        }
    }

    private fun runStartupAthkarAndSmartCoachSequence() {
        viewModelScope.launch(Dispatchers.Default) {
            val wakeStartElapsedMs = android.os.SystemClock.elapsedRealtime()
            lastScreenWakeElapsedMs = wakeStartElapsedMs
            val initialSettings = prefsRepo.settingsFlow.first()
            if (initialSettings.athkarStartupEnabled &&
                initialSettings.homeLatitude != null &&
                initialSettings.homeLongitude != null &&
                telemetryManager.state.value.latitude == null
            ) {
                // Use the 15-second post-boot stabilization window to also let car GPS acquire its first fix.
                withTimeoutOrNull(ATHKAR_SCREEN_WAKE_DELAY_MS) {
                    telemetryManager.state.first { it.latitude != null && it.longitude != null }
                }
            }
            val remainingWakeDelayMs = computeRemainingAthkarWakeDelayMs(
                wakeElapsedMs = wakeStartElapsedMs,
                nowElapsedMs = android.os.SystemClock.elapsedRealtime()
            )
            if (remainingWakeDelayMs > 0L) {
                delay(remainingWakeDelayMs)
            }

            val s = prefsRepo.settingsFlow.first()
            val tel = telemetryManager.state.value
            val plan = SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = s.athkarStartupEnabled,
                athkarScreenToggleAudioEnabled = s.athkarScreenToggleAudioEnabled,
                homeLat = s.homeLatitude,
                homeLon = s.homeLongitude,
                currentLat = tel.latitude,
                currentLon = tel.longitude,
                speedKmh = tel.speedKmh,
                exitHomePlayedRecently = hasExitHomePlayedRecently(),
                isDelayedGpsArrival = false
            )

            val athkarShownAtStartup = when (plan) {
                StartupAthkarPlan.PLAY_EXIT_HOME -> {
                    triggerExitHomeAthkar(
                        settings = s,
                        triggerKey = "startup_exit_home",
                        queueIfBusy = true
                    )
                }
                StartupAthkarPlan.WAIT_GPS_THEN_EXIT_OR_POWER -> {
                    val playedPower = triggerScreenPowerAthkar(
                        settings = s,
                        triggerKey = "startup_screen_power",
                        queueIfBusy = true
                    )
                    launchDelayedHomeExitWatcher()
                    playedPower
                }
                StartupAthkarPlan.PLAY_SCREEN_POWER -> {
                    triggerScreenPowerAthkar(
                        settings = s,
                        triggerKey = "startup_screen_power",
                        queueIfBusy = true
                    )
                }
                StartupAthkarPlan.NONE -> false
            }

            delay(if (athkarShownAtStartup) 11_500L else 1_600L)
            val latest = prefsRepo.settingsFlow.first()
            when {
                !latest.vinOnboardingSeen && latest.vehicleVin.isBlank() -> {
                    isVinDialogOpenFlow.value = true
                }
                latest.vehicleVin.isBlank() && showDailyVinReminderBannerIfNeeded(latest) -> {
                    // Once-daily VIN reminder banner shown; skip normal tip right on top of it
                }
                showDailyVehicleDocumentsAlertIfNeeded(latest) -> {
                    // Once-daily official vehicle documents alert shown
                }
                latest.smartTipsEnabled && activeSmartBannerFlow.value == null && !isVinDialogOpenFlow.value -> {
                    showNextSmartBannerNow(preferAiIfOnline = false)
                }
            }
            startSmartAdvicePeriodicScheduler()
        }
    }

    private fun startSmartAdvicePeriodicScheduler() {
        smartAdviceSchedulerJob?.cancel()
        smartAdviceSchedulerJob = viewModelScope.launch(Dispatchers.Default) {
            combine(
                prefsRepo.settingsFlow.map { it.smartTipsEnabled }.distinctUntilChanged(),
                prefsRepo.settingsFlow.map { it.smartTipsAutoIntervalMinutes }.distinctUntilChanged()
            ) { enabled, mins -> enabled to mins }.collectLatest { (enabled, intervalMins) ->
                if (!enabled) return@collectLatest
                while (isActive) {
                    delay(intervalMins.coerceIn(5, 120) * 60_000L)
                    if (!isActive || !uiState.value.settings.smartTipsEnabled) break
                    if (activeSmartBannerFlow.value == null && !isSmartLibraryOpenFlow.value) {
                        // Trigger 3-day 5-tip AI batch automatically if due while online,
                        // and rotate smoothly through all accumulated new + old tips.
                        if (connectivityMonitor.state.value.isInternetConnected) {
                            refreshPeriodicSmartTips(force = false)
                        }
                        showNextSmartBannerNow(preferAiIfOnline = false)
                    }
                }
            }
        }
    }

    private fun scheduleScreenTurnedOnAthkar() {
        val wakeStartElapsedMs = android.os.SystemClock.elapsedRealtime()
        lastScreenWakeElapsedMs = wakeStartElapsedMs
        screenOnAthkarJob?.cancel()
        screenOnAthkarJob = viewModelScope.launch(Dispatchers.Default) {
            val initialSettings = prefsRepo.settingsFlow.first()
            if (initialSettings.athkarStartupEnabled &&
                initialSettings.homeLatitude != null &&
                initialSettings.homeLongitude != null &&
                telemetryManager.state.value.latitude == null
            ) {
                // Allow car GPS to lock during the 15-second screen-wake audio stabilization delay.
                withTimeoutOrNull(ATHKAR_SCREEN_WAKE_DELAY_MS) {
                    telemetryManager.state.first { it.latitude != null && it.longitude != null }
                }
            }
            val remainingWakeDelayMs = computeRemainingAthkarWakeDelayMs(
                wakeElapsedMs = wakeStartElapsedMs,
                nowElapsedMs = android.os.SystemClock.elapsedRealtime()
            )
            if (remainingWakeDelayMs > 0L) {
                delay(remainingWakeDelayMs)
            }
            handleScreenTurnedOn()
        }
    }

    private suspend fun handleScreenTurnedOn() {
        // Never interrupt or override an active or queued Home Exit Athkar recitation.
        if (athkarVoicePlayer.isActiveOrQueuedKind(AthkarKind.EXIT_HOME)) return

        val s = prefsRepo.settingsFlow.first()
        val tel = telemetryManager.state.value
        val plan = SmartVehicleLibrary.resolveStartupAthkarPlan(
            athkarStartupEnabled = s.athkarStartupEnabled,
            athkarScreenToggleAudioEnabled = s.athkarScreenToggleAudioEnabled,
            homeLat = s.homeLatitude,
            homeLon = s.homeLongitude,
            currentLat = tel.latitude,
            currentLon = tel.longitude,
            speedKmh = tel.speedKmh,
            exitHomePlayedRecently = hasExitHomePlayedRecently(),
            isDelayedGpsArrival = false
        )

        val athkarPlayed = when (plan) {
            StartupAthkarPlan.PLAY_EXIT_HOME -> {
                triggerExitHomeAthkar(
                    settings = s,
                    triggerKey = "screen_on_exit_home",
                    queueIfBusy = true
                )
            }
            StartupAthkarPlan.WAIT_GPS_THEN_EXIT_OR_POWER -> {
                val playedPower = triggerScreenPowerAthkar(
                    settings = s,
                    triggerKey = "screen_power_on",
                    queueIfBusy = true
                )
                launchDelayedHomeExitWatcher()
                playedPower
            }
            StartupAthkarPlan.PLAY_SCREEN_POWER -> {
                triggerScreenPowerAthkar(
                    settings = s,
                    triggerKey = "screen_power_on",
                    queueIfBusy = true
                )
            }
            StartupAthkarPlan.NONE -> false
        }
        scheduleDailyVinReminderAfterScreenOn(delayMs = if (athkarPlayed) 11_500L else 2_000L)
    }

    private fun currentLocalEpochDay(): Long {
        val cal = java.util.Calendar.getInstance()
        val year = cal.get(java.util.Calendar.YEAR).toLong()
        val dayOfYear = cal.get(java.util.Calendar.DAY_OF_YEAR).toLong()
        return year * 400L + dayOfYear
    }

    private fun scheduleDailyVinReminderAfterScreenOn(delayMs: Long) {
        vinReminderDelayJob?.cancel()
        vinReminderDelayJob = viewModelScope.launch(Dispatchers.Default) {
            delay(delayMs)
            val latest = prefsRepo.settingsFlow.first()
            if (latest.vehicleVin.isBlank() && latest.vinOnboardingSeen && !isVinDialogOpenFlow.value) {
                showDailyVinReminderBannerIfNeeded(latest)
            }
        }
    }

    private suspend fun showDailyVinReminderBannerIfNeeded(settings: CockpitSettings): Boolean {
        if (settings.vehicleVin.isNotBlank()) return false
        val today = currentLocalEpochDay()
        if (settings.vinLastReminderEpochDay == today) return false
        prefsRepo.markVinReminderShownToday(today)
        showSmartBanner(
            SmartCoachBannerState(
                id = "daily_vin_reminder_$today",
                isAthkar = false,
                isVinReminder = true,
                titleAr = "تذكير رقم الشاصي (VIN)",
                shortTextAr = "أدخل رقم الشاصي لتفعيل المستشار الذكي ومواصفات سيارتك الدقيقة (حرارة المكينة والقير وضغط الكفرات) — اضغط هنا",
                durationMs = 7_500L
            )
        )
        return true
    }

    private suspend fun handleScreenTurnedOff() {
        // Avoid cutting off Home Exit Athkar if the screen briefly flickers during ignition crank.
        if (athkarVoicePlayer.isActiveOrQueuedKind(AthkarKind.EXIT_HOME)) return
        val s = prefsRepo.settingsFlow.first()
        if (s.athkarScreenToggleAudioEnabled) {
            athkarVoicePlayer.speakArabic(
                text = SmartVehicleLibrary.ATHKAR_SCREEN_POWER_TEXT,
                triggerKey = "screen_power_off",
                athkarKind = AthkarKind.SCREEN_POWER,
                queueIfBusy = true
            )
        }
    }

    private fun showSmartBanner(banner: SmartCoachBannerState) {
        val token = smartBannerSeq.incrementAndGet()
        activeSmartBannerFlow.value = banner.copy(eventToken = token)
        smartBannerTimerJob?.cancel()
        smartBannerTimerJob = viewModelScope.launch {
            delay(banner.durationMs.coerceIn(2_000L, 10_000L))
            if (activeSmartBannerFlow.value?.eventToken == token) {
                activeSmartBannerFlow.value = null
            }
        }
    }

    fun dismissSmartBanner() {
        smartBannerTimerJob?.cancel()
        activeSmartBannerFlow.value = null
    }

    fun openSmartLibrary(initialItem: SmartAdviceItem? = null, openLiveVoiceTab: Boolean = false) {
        if (initialItem != null) {
            selectedSmartAdviceFlow.value = initialItem
            dismissSmartBanner()
        }
        smartLibraryInitialTabFlow.value = if (openLiveVoiceTab) 1 else 0
        isSmartLibraryOpenFlow.value = true
        refreshPeriodicSmartTips(force = false)
    }

    fun openLiveVoiceChatDialog() {
        dismissSmartBanner()
        smartLibraryInitialTabFlow.value = 1
        isSmartLibraryOpenFlow.value = true
    }

    fun setSmartLibraryTab(tabIndex: Int) {
        smartLibraryInitialTabFlow.value = tabIndex.coerceIn(0, 1)
    }

    fun openReaderFromActiveBanner() {
        val active = activeSmartBannerFlow.value ?: return
        dismissSmartBanner()
        if (active.isVinReminder) {
            openVinDialog()
            return
        }
        if (active.adviceItem != null) {
            selectedSmartAdviceFlow.value = active.adviceItem
        }
        smartLibraryInitialTabFlow.value = 0
        isSmartLibraryOpenFlow.value = true
    }

    fun closeSmartLibrary() {
        isSmartLibraryOpenFlow.value = false
    }

    fun openVinDialog() {
        dismissSmartBanner()
        vinDecodeUiStateFlow.value = VinDecodeUiState.Idle
        isVinDialogOpenFlow.value = true
    }

    fun dismissVinDialog() {
        isVinDialogOpenFlow.value = false
        vinDecodeJob?.cancel()
        vinDecodeUiStateFlow.value = VinDecodeUiState.Idle
        viewModelScope.launch {
            prefsRepo.markVinOnboardingSeen()
        }
    }

    fun decodeVinInput(rawVin: String) {
        vinDecodeJob?.cancel()
        vinDecodeUiStateFlow.value = VinDecodeUiState.Decoding
        vinDecodeJob = viewModelScope.launch(Dispatchers.IO) {
            val result = VehicleVinDecoder.decodeWithRegistry(rawVin)
            vinDecodeUiStateFlow.value = VinDecodeUiState.Ready(result)
        }
    }

    fun saveVinProfile(
        vin: String,
        make: String,
        model: String,
        year: String,
        engine: String,
        country: String,
        source: String
    ) {
        val normalized = VehicleVinDecoder.normalizeVin(vin)
        isVinDialogOpenFlow.value = false
        vinDecodeUiStateFlow.value = VinDecodeUiState.Idle
        viewModelScope.launch {
            prefsRepo.saveVehicleVinProfile(
                vin = normalized,
                make = make,
                model = model,
                year = year,
                engine = engine,
                country = country,
                source = source
            )
            val composedDisplayName = listOf(make, model, year)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .joinToString(" ")
            if (composedDisplayName.isNotBlank()) {
                prefsRepo.setVehicleName(composedDisplayName)
            }
            if (connectivityMonitor.state.value.isInternetConnected) {
                refreshVehicleSpecsReport()
            }
        }
    }

    fun clearVinProfile() {
        vehicleSpecsJob?.cancel()
        vinDecodeJob?.cancel()
        vinDecodeUiStateFlow.value = VinDecodeUiState.Idle
        vehicleSpecsStateFlow.value = VehicleSpecsUiState.Idle
        isVinDialogOpenFlow.value = false
        viewModelScope.launch {
            prefsRepo.clearVehicleVinProfile()
        }
    }

    fun refreshVehicleSpecsReport() {
        if (!connectivityMonitor.state.value.isInternetConnected) {
            vehicleSpecsStateFlow.value = VehicleSpecsUiState.Error(
                "لا يوجد اتصال بالإنترنت حالياً — يتم عرض المواصفات المرجعية المحفوظة لسيارتك."
            )
            return
        }
        vehicleSpecsJob?.cancel()
        vehicleSpecsStateFlow.value = VehicleSpecsUiState.Loading
        vehicleSpecsJob = viewModelScope.launch(Dispatchers.IO) {
            val ctx = buildVehicleAdvicePromptContext("المواصفات المرجعية الدقيقة لسيارتي")
            val result = smartAdvisorService.generateVehicleSpecsReport(ctx)
            vehicleSpecsStateFlow.value = result
            if (result is VehicleSpecsUiState.Success) {
                prefsRepo.saveVinSpecsReportJson(result.specs.toJsonString())
            }
        }
    }

    fun selectSmartAdviceForReader(item: SmartAdviceItem?) {
        selectedSmartAdviceFlow.value = item
    }

    fun speakAthkarEntry(entry: AthkarEntry) {
        if (athkarVoicePlayer.isPlayingKind(entry.kind)) {
            athkarVoicePlayer.stopPlayback()
            return
        }
        athkarVoicePlayer.speakArabic(
            text = entry.spokenText,
            triggerKey = "manual_${entry.id}",
            debounceMs = 250L,
            athkarKind = entry.kind,
            queueIfBusy = false
        )
    }

    fun showNextSmartBannerNow(preferAiIfOnline: Boolean = false) {
        viewModelScope.launch(Dispatchers.Default) {
            if (preferAiIfOnline && connectivityMonitor.state.value.isInternetConnected) {
                val ctx = buildVehicleAdvicePromptContext()
                val aiResult = smartAdvisorService.generateVehicleAdvice(ctx) { /* background preview unused */ }
                if (aiResult is AiAdviceUiState.Success) {
                    aiAdviceStateFlow.value = aiResult
                    showSmartAdviceAsBanner(aiResult.advice)
                    return@launch
                }
            }
            val picked = pickNextCuratedSmartAdvice()
            showSmartAdviceAsBanner(picked)
        }
    }

    fun showSmartAdviceAsBanner(advice: SmartAdviceItem) {
        showSmartBanner(
            SmartCoachBannerState(
                id = advice.id,
                isAthkar = false,
                titleAr = advice.titleAr,
                shortTextAr = advice.shortBannerAr,
                adviceItem = advice,
                durationMs = 5_000L
            )
        )
    }

    private fun pickNextCuratedSmartAdvice(): SmartAdviceItem {
        val current = uiState.value
        val tel = telemetryManager.state.value
        val minTire = minOf(
            tel.frontLeftTire.pressurePsi,
            tel.frontRightTire.pressurePsi,
            tel.rearLeftTire.pressurePsi,
            tel.rearRightTire.pressurePsi
        )
        val readyWeather = current.weather as? WeatherUiState.Ready
        val topMaint = current.maintenanceCards.maxByOrNull { it.consumedPercent }
        val fullCatalog = SmartVehicleLibrary.libraryItemsForVehicle(
            vehicleModelId = current.settings.selectedVehicleModelId,
            vinMake = current.settings.vinDecodedMake,
            vinModel = current.settings.vinDecodedModel,
            dynamicRefreshedTips = refreshedPeriodicTipsFlow.value
        )
        val recentSet = synchronized(recentSmartAdviceLock) {
            val allIds = fullCatalog.map { it.id }.toSet()
            // Once every tip (both newly generated AI tips and older saved/built-in tips) has been
            // shown in the current pass, reset the cycle keeping only the last tip so old tips
            // naturally repeat periodically without back-to-back duplication.
            if (allIds.isNotEmpty() && allIds.all { it in recentSmartAdviceIds }) {
                val lastShown = recentSmartAdviceIds.lastOrNull()
                recentSmartAdviceIds.clear()
                if (lastShown != null) {
                    recentSmartAdviceIds.addLast(lastShown)
                }
            }
            recentSmartAdviceIds.toSet()
        }
        val chosen = SmartVehicleLibrary.selectContextualAdvice(
            vehicleModelId = current.settings.selectedVehicleModelId,
            engineTempC = tel.engineTempC,
            gearboxTempC = tel.gearboxTempC,
            minTirePsi = minTire,
            speedKmh = tel.speedKmh,
            weatherTempC = readyWeather?.temperatureC,
            weatherConditionAr = readyWeather?.conditionAr,
            mostConsumedMaintenanceTitleAr = topMaint?.entity?.titleAr,
            mostConsumedMaintenancePercent = topMaint?.consumedPercent ?: 0,
            recentlyShownIds = recentSet,
            vinMake = current.settings.vinDecodedMake,
            vinModel = current.settings.vinDecodedModel,
            dynamicRefreshedTips = refreshedPeriodicTipsFlow.value
        )
        val maxHistorySize = (fullCatalog.size.coerceAtLeast(12)).coerceAtMost(80)
        synchronized(recentSmartAdviceLock) {
            recentSmartAdviceIds.remove(chosen.id)
            recentSmartAdviceIds.addLast(chosen.id)
            while (recentSmartAdviceIds.size > maxHistorySize) {
                recentSmartAdviceIds.removeFirst()
            }
        }
        return chosen
    }

    private fun currentPeriodicVehicleKey(settings: CockpitSettings): String =
        SmartVehicleLibrary.buildPeriodicTipsVehicleKey(
            vehicleModelId = settings.selectedVehicleModelId,
            vehicleVin = settings.vehicleVin,
            vinMake = settings.vinDecodedMake,
            vinModel = settings.vinDecodedModel,
            vinYear = settings.vinDecodedYear,
            vehicleName = settings.vehicleName
        )

    private fun observePeriodicTipsCacheAndAutoRefresh() {
        // Hydrate cached 3-day tips asynchronously off the main thread
        viewModelScope.launch(Dispatchers.Default) {
            prefsRepo.settingsFlow
                .map { Triple(it.periodicTipsJson, it.periodicTipsLastRefreshMillis, it.periodicTipsModelUsed) }
                .distinctUntilChanged()
                .collect { (json, refreshedAt, modelUsed) ->
                    val parsed = SmartVehicleLibrary.deserializeDynamicAdviceList(json)
                    refreshedPeriodicTipsFlow.value = parsed
                    if (parsed.isNotEmpty() && periodicTipsStateFlow.value is PeriodicTipsUiState.Idle) {
                        periodicTipsStateFlow.value = PeriodicTipsUiState.Success(
                            items = parsed,
                            refreshedAtMillis = refreshedAt,
                            modelUsed = modelUsed.ifBlank { "gemini-3.5-flash-lite" }
                        )
                    }
                }
        }

        // Wait until cold startup settles before checking 3-day automatic AI refresh,
        // and keep checking periodically (every 6h) in case the car head unit stays asleep without rebooting.
        viewModelScope.launch(Dispatchers.Default) {
            delay(5_500L)
            combine(
                connectivityMonitor.state.map { it.isInternetConnected }.distinctUntilChanged(),
                prefsRepo.settingsFlow.map { currentPeriodicVehicleKey(it) }.distinctUntilChanged()
            ) { online, vehicleKey -> online to vehicleKey }
                .distinctUntilChanged()
                .collectLatest { (online, _) ->
                    if (!online) return@collectLatest
                    while (isActive) {
                        if (connectivityMonitor.state.value.isInternetConnected) {
                            refreshPeriodicSmartTips(force = false)
                        }
                        delay(6L * 60L * 60L * 1_000L)
                    }
                }
        }
    }

    fun refreshPeriodicSmartTips(force: Boolean = true) {
        val online = connectivityMonitor.state.value.isInternetConnected
        if (!online) {
            if (force) {
                periodicTipsStateFlow.value = PeriodicTipsUiState.Error(
                    "لا يوجد اتصال بالإنترنت حالياً — يتم عرض النصائح المحفوظة وملاحظات الملاك."
                )
            }
            return
        }

        if (!force && periodicTipsRefreshJob?.isActive == true) {
            return
        }

        val settings = uiState.value.settings
        val currentVehicleKey = currentPeriodicVehicleKey(settings)
        val cachedItems = refreshedPeriodicTipsFlow.value
        val nowMillis = System.currentTimeMillis()

        if (!force) {
            val due = SmartVehicleLibrary.isPeriodicTipsRefreshDue(
                lastRefreshMillis = settings.periodicTipsLastRefreshMillis,
                nowMillis = nowMillis,
                cachedVehicleKey = settings.periodicTipsVehicleKey,
                currentVehicleKey = currentVehicleKey,
                cachedItemCount = cachedItems.size
            )
            if (!due) return

            val nowElapsed = android.os.SystemClock.elapsedRealtime()
            if (lastPeriodicAutoAttemptElapsedMs > 0L && (nowElapsed - lastPeriodicAutoAttemptElapsedMs) < 5 * 60_000L) {
                return
            }
            lastPeriodicAutoAttemptElapsedMs = nowElapsed
        }

        periodicTipsRefreshJob?.cancel()
        periodicTipsStateFlow.value = PeriodicTipsUiState.Loading
        periodicTipsRefreshJob = viewModelScope.launch(Dispatchers.IO) {
            val previousTitles = cachedItems.map { it.titleAr }
            val ctx = buildVehicleAdvicePromptContext("تحديث النصائح الدورية كل 3 أيام وملاحظات الملاك المتكررة")
            val result = smartAdvisorService.generatePeriodicTipsAndCommunityAlerts(
                ctx = ctx,
                previousTitles = previousTitles,
                nowMillis = System.currentTimeMillis(),
                isBackgroundAutoRefresh = !force
            )
            when (result) {
                is PeriodicTipsUiState.Success -> {
                    val isSameVehicle = settings.periodicTipsVehicleKey.isBlank() ||
                        settings.periodicTipsVehicleKey == currentVehicleKey
                    val accumulated = SmartVehicleLibrary.mergeAccumulatedPeriodicTips(
                        newBatch = result.items,
                        existingArchive = if (isSameVehicle) refreshedPeriodicTipsFlow.value else emptyList()
                    )
                    refreshedPeriodicTipsFlow.value = accumulated
                    periodicTipsStateFlow.value = result.copy(items = accumulated)
                    prefsRepo.savePeriodicSmartTips(
                        json = SmartVehicleLibrary.serializeDynamicAdviceList(accumulated),
                        refreshedAtMillis = result.refreshedAtMillis,
                        vehicleKey = currentVehicleKey,
                        modelUsed = result.modelUsed
                    )
                }
                is PeriodicTipsUiState.Error -> {
                    if (force || refreshedPeriodicTipsFlow.value.isEmpty()) {
                        periodicTipsStateFlow.value = result
                    } else {
                        periodicTipsStateFlow.value = PeriodicTipsUiState.Success(
                            items = refreshedPeriodicTipsFlow.value,
                            refreshedAtMillis = settings.periodicTipsLastRefreshMillis,
                            modelUsed = settings.periodicTipsModelUsed.ifBlank { "gemini-3.5-flash-lite" }
                        )
                    }
                    // On silent background startup refresh, retry once automatically after 45s if server was briefly overloaded
                    if (!force && refreshedPeriodicTipsFlow.value.isEmpty()) {
                        delay(45_000L)
                        if (connectivityMonitor.state.value.isInternetConnected && refreshedPeriodicTipsFlow.value.isEmpty()) {
                            val retryResult = smartAdvisorService.generatePeriodicTipsAndCommunityAlerts(
                                ctx = buildVehicleAdvicePromptContext("إعادة محاولة تحديث النصائح الدورية وملاحظات الملاك"),
                                previousTitles = previousTitles,
                                nowMillis = System.currentTimeMillis(),
                                isBackgroundAutoRefresh = true
                            )
                            if (retryResult is PeriodicTipsUiState.Success) {
                                val accumulated = SmartVehicleLibrary.mergeAccumulatedPeriodicTips(
                                    newBatch = retryResult.items,
                                    existingArchive = refreshedPeriodicTipsFlow.value
                                )
                                refreshedPeriodicTipsFlow.value = accumulated
                                periodicTipsStateFlow.value = retryResult.copy(items = accumulated)
                                prefsRepo.savePeriodicSmartTips(
                                    json = SmartVehicleLibrary.serializeDynamicAdviceList(accumulated),
                                    refreshedAtMillis = retryResult.refreshedAtMillis,
                                    vehicleKey = currentVehicleKey,
                                    modelUsed = retryResult.modelUsed
                                )
                            }
                        }
                    }
                }
                else -> periodicTipsStateFlow.value = result
            }
        }
    }

    private fun buildVehicleAdvicePromptContext(topicHint: String = ""): VehicleAdvicePromptContext {
        val current = uiState.value
        val tel = telemetryManager.state.value
        val readyWeather = current.weather as? WeatherUiState.Ready
        val minTire = minOf(
            tel.frontLeftTire.pressurePsi,
            tel.frontRightTire.pressurePsi,
            tel.rearLeftTire.pressurePsi,
            tel.rearRightTire.pressurePsi
        )
        val topMaint = current.maintenanceCards.maxByOrNull { it.consumedPercent }
        val maintSummary = if (topMaint != null) {
            "${topMaint.entity.titleAr} (مستهلك ${topMaint.consumedPercent}%، متبقي ${topMaint.remainingKm.roundToInt()} كم)"
        } else {
            "جميع بنود الصيانة منتظمة"
        }
        val urgentDocsSummary = VehicleDocumentsEvaluator.buildUrgentAlertBannerText(
            VehicleDocumentsEvaluator.evaluateAll(
                istimaraIso = current.settings.istimaraExpiryIso,
                insuranceIso = current.settings.insuranceExpiryIso,
                fahasIso = current.settings.fahasExpiryIso
            )
        ).orEmpty()
        return VehicleAdvicePromptContext(
            vehicleDisplayName = current.settings.vehicleName,
            vehicleModelId = current.settings.selectedVehicleModelId,
            odometerKm = current.settings.odometerKm,
            speedKmh = tel.speedKmh,
            engineTempC = tel.engineTempC,
            gearboxTempC = tel.gearboxTempC,
            minTirePsi = minTire,
            batteryVolts = tel.batteryVolts,
            weatherTempC = readyWeather?.temperatureC,
            weatherConditionAr = readyWeather?.conditionAr,
            weatherWindKmh = readyWeather?.windKmh,
            topDueMaintenanceSummaryAr = maintSummary,
            userTopicHint = topicHint,
            vehicleVin = current.settings.vehicleVin,
            vinMake = current.settings.vinDecodedMake,
            vinModel = current.settings.vinDecodedModel,
            vinYear = current.settings.vinDecodedYear,
            vinEngine = current.settings.vinDecodedEngine,
            vinCountry = current.settings.vinDecodedCountry,
            weatherUpcomingShiftAr = readyWeather?.upcomingShiftSummaryAr,
            isObdConnected = current.obdSnapshot.isConnected,
            urgentDocumentsSummaryAr = urgentDocsSummary
        )
    }

    fun requestAiSmartAdvice(
        topicHint: String = "",
        showAsBannerWhenReady: Boolean = false
    ) {
        aiGenerationJob?.cancel()
        aiAdviceStateFlow.value = AiAdviceUiState.Loading
        aiGenerationJob = viewModelScope.launch(Dispatchers.IO) {
            val ctx = buildVehicleAdvicePromptContext(topicHint)
            var lastStreamEmitElapsed = 0L
            val finalState = smartAdvisorService.generateVehicleAdvice(ctx) { partial ->
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - lastStreamEmitElapsed >= 180L) {
                    lastStreamEmitElapsed = now
                    aiAdviceStateFlow.value = AiAdviceUiState.Streaming(partial)
                }
            }
            aiAdviceStateFlow.value = finalState
            if (finalState is AiAdviceUiState.Success) {
                selectedSmartAdviceFlow.value = finalState.advice
                val currentSettings = uiState.value.settings
                val mergedArchive = SmartVehicleLibrary.mergeAccumulatedPeriodicTips(
                    newBatch = listOf(finalState.advice),
                    existingArchive = refreshedPeriodicTipsFlow.value
                )
                refreshedPeriodicTipsFlow.value = mergedArchive
                prefsRepo.savePeriodicSmartTips(
                    json = SmartVehicleLibrary.serializeDynamicAdviceList(mergedArchive),
                    refreshedAtMillis = currentSettings.periodicTipsLastRefreshMillis,
                    vehicleKey = currentPeriodicVehicleKey(currentSettings),
                    modelUsed = finalState.modelUsed
                )
                if (showAsBannerWhenReady) {
                    showSmartAdviceAsBanner(finalState.advice)
                }
                if (currentSettings.smartAdvisorVoiceReplyEnabled) {
                    val spokenSummary = buildString {
                        append(finalState.advice.titleAr.trim())
                        val detail = finalState.advice.shortBannerAr.ifBlank { finalState.advice.fullBodyAr }.trim()
                        if (detail.isNotBlank()) {
                            append(". ")
                            append(detail)
                        }
                    }
                    if (spokenSummary.isNotBlank()) {
                        unifiedPuckVoiceEngine.speak(
                            textAr = spokenSummary,
                            priority = PuckSpeechPriority.ADVISOR
                        )
                    }
                }
            }
        }
    }

    fun testSmartAdvisorPuckVoice() {
        unifiedPuckVoiceEngine.speak(
            textAr = "أبشر يا أبو سطام، الصوت شغّال معك زي العسل",
            priority = PuckSpeechPriority.ADVISOR,
            allowOverAthkar = true
        )
    }

    fun saveGeminiTtsApiKeys(keys: List<String>) {
        unifiedPuckVoiceEngine.saveGeminiKeySlots(keys)
    }

    fun setSmartAdvisorVoiceName(voiceName: String) {
        unifiedPuckVoiceEngine.setVoiceName(voiceName)
        viewModelScope.launch { prefsRepo.setSmartAdvisorVoiceName(voiceName) }
    }

    fun setSmartTipsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSmartTipsEnabled(enabled) }
    }

    fun setSmartTipsAiAutoEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSmartTipsAiAutoEnabled(enabled) }
    }

    fun setSmartTipsAutoIntervalMinutes(minutes: Int) {
        viewModelScope.launch { prefsRepo.setSmartTipsAutoIntervalMinutes(minutes) }
    }

    fun setAthkarStartupEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAthkarStartupEnabled(enabled) }
    }

    fun setAthkarScreenToggleAudioEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAthkarScreenToggleAudioEnabled(enabled) }
    }

    fun setAthkarScreenBannerEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAthkarScreenBannerEnabled(enabled) }
    }

    fun saveCurrentLocationAsHome(): Boolean {
        val tel = telemetryManager.state.value
        val lat = tel.latitude
        val lon = tel.longitude
        if (lat == null || lon == null || !lat.isFinite() || !lon.isFinite()) {
            return false
        }
        viewModelScope.launch {
            prefsRepo.setHomeLocation(lat, lon)
        }
        return true
    }

    fun clearSavedHomeLocation() {
        viewModelScope.launch { prefsRepo.clearHomeLocation() }
    }

    // =========================================================================
    // Feature 1: OBD2 DTC Fault Code Scanner & Arabic AI Analyzer
    // =========================================================================

    fun scanObdDtcCodes() {
        obdDtcJob?.cancel()
        obdDtcClearStateFlow.value = ObdDtcClearUiState.Idle
        obdDtcScanStateFlow.value = ObdDtcScanUiState.Scanning
        obdDtcJob = viewModelScope.launch(Dispatchers.IO) {
            val result = obd2Manager.scanDiagnosticTroubleCodes()
            val scannedState = result.fold(
                onSuccess = { (stored, pending) ->
                    val combinedCodes = (stored + pending).map { it.code }
                    proactiveCarOwnerAdvisor.evaluateNewDtcCodes(
                        detectedCodes = combinedCodes,
                        nowMillis = System.currentTimeMillis()
                    )?.let { dtcAlert ->
                        emitProactiveAlert(dtcAlert, autoSpeakIfEnabled = true)
                    }
                    ObdDtcScanUiState.Success(
                        storedCodes = stored,
                        pendingCodes = pending,
                        scannedAtMillis = System.currentTimeMillis()
                    )
                },
                onFailure = { err ->
                    ObdDtcScanUiState.Error(err.message ?: "تعذر فحص أكواد الأعطال عبر OBD2.")
                }
            )
            obdDtcScanStateFlow.value = scannedState
        }
    }

    fun clearObdDtcCodes() {
        obdDtcJob?.cancel()
        obdDtcClearStateFlow.value = ObdDtcClearUiState.Clearing
        obdDtcJob = viewModelScope.launch(Dispatchers.IO) {
            val result = obd2Manager.clearDiagnosticTroubleCodes()
            result.fold(
                onSuccess = {
                    obdDtcClearStateFlow.value = ObdDtcClearUiState.Success(
                        "تم إرسال أمر مسح الأعطال وإطفاء لمبة المكينة (Mode 04) بنجاح."
                    )
                    obdDtcScanStateFlow.value = ObdDtcScanUiState.Success(
                        storedCodes = emptyList(),
                        pendingCodes = emptyList(),
                        scannedAtMillis = System.currentTimeMillis()
                    )
                },
                onFailure = { err ->
                    obdDtcClearStateFlow.value = ObdDtcClearUiState.Error(
                        err.message ?: "تعذر مسح أكواد الأعطال."
                    )
                }
            )
        }
    }

    fun resetObdDtcClearState() {
        obdDtcClearStateFlow.value = ObdDtcClearUiState.Idle
    }

    fun explainDtcCodeWithAi(rawCode: String, isPending: Boolean = false) {
        val code = ObdDtcCatalog.normalizeDtcCode(rawCode)
        if (!ObdDtcCatalog.isValidDtcCode(code)) {
            obdDtcAiExplainStateFlow.value = ObdDtcAiExplainUiState.Error(
                "أدخل كود عطل صحيحاً من 5 خانات مثل P0420 أو P0300."
            )
            return
        }
        if (!connectivityMonitor.state.value.isInternetConnected) {
            obdDtcAiExplainStateFlow.value = ObdDtcAiExplainUiState.Error(
                "لا يوجد اتصال بالإنترنت — يظهر لك الشرح المحلي الفوري للكود $code بدون إنترنت."
            )
            return
        }
        obdDtcAiJob?.cancel()
        obdDtcAiExplainStateFlow.value = ObdDtcAiExplainUiState.Loading
        obdDtcAiJob = viewModelScope.launch(Dispatchers.IO) {
            val offlineEntry = ObdDtcCatalog.lookup(code, isPending = isPending)
            val ctx = buildVehicleAdvicePromptContext("تشخيص كود عطل OBD2: $code")
            obdDtcAiExplainStateFlow.value = smartAdvisorService.explainDtcCodeInArabic(code, offlineEntry, ctx)
        }
    }

    fun clearDtcAiExplanation() {
        obdDtcAiJob?.cancel()
        obdDtcAiExplainStateFlow.value = ObdDtcAiExplainUiState.Idle
    }

    // =========================================================================
    // Feature 2: Off-Road Mode Calibration & Offline Camp/Car Waypoint (delegated to OffRoadStateController)
    // =========================================================================

    fun calibrateOffRoadTiltNow() = offRoadController.calibrateOffRoadTiltNow()

    fun resetOffRoadCalibration() = offRoadController.resetOffRoadCalibration()

    fun cycleOffRoadInclinometerMountMode(): String {
        val next = telemetryManager.state.value.inclinometerMountMode.next()
        setOffRoadInclinometerMountMode(next)
        return next.labelAr
    }

    fun setOffRoadInclinometerMountMode(mode: InclinometerMountMode) {
        telemetryManager.setInclinometerMountMode(mode)
        offRoadController.resetOffRoadCalibration()
    }

    fun setOffRoadInclinometerPreferredMode(mode: InclinometerPreferredMode) {
        telemetryManager.setInclinometerPreferredMode(mode)
    }

    fun setOffRoadAntiVibrationTiltFilter(enabled: Boolean) {
        telemetryManager.setAntiVibrationTiltFilterEnabled(enabled)
    }

    fun setInclinometerSwapAxes(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setInclinometerSwapAxes(enabled) }
    }

    fun setInclinometerInvertPitch(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setInclinometerInvertPitch(enabled) }
    }

    fun setInclinometerInvertRoll(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setInclinometerInvertRoll(enabled) }
    }

    fun setInclinometerRollWarningDeg(deg: Float) {
        viewModelScope.launch { prefsRepo.setInclinometerRollWarningDeg(deg) }
    }

    fun setInclinometerRollDangerDeg(deg: Float) {
        viewModelScope.launch { prefsRepo.setInclinometerRollDangerDeg(deg) }
    }

    fun setInclinometerPitchDangerDeg(deg: Float) {
        viewModelScope.launch { prefsRepo.setInclinometerPitchDangerDeg(deg) }
    }

    fun setInclinometerAudibleAlertEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setInclinometerAudibleAlertEnabled(enabled) }
    }

    fun refreshPhoneTiltBridgeIp() {
        phoneTiltBridgeManager.refreshLocalIp()
    }

    fun startPhoneTiltBridgeReceiver() {
        phoneTiltBridgeManager.startReceiver()
    }

    fun startPhoneTiltBridgeSender(manualTargetIp: String) {
        phoneTiltBridgeManager.startSender(manualTargetIp)
    }

    fun stopPhoneTiltBridge() {
        phoneTiltBridgeManager.stop()
    }

    fun refreshBluetoothTiltDevices() {
        bluetoothTiltSensorManager.refreshPairedDevices()
    }

    fun startBluetoothTiltBleScan() {
        bluetoothTiltSensorManager.startBleScan()
    }

    fun stopBluetoothTiltBleScan() {
        bluetoothTiltSensorManager.stopBleScan()
    }

    fun connectBluetoothTiltDevice(item: BluetoothTiltDeviceItem) {
        bluetoothTiltSensorManager.connectToDevice(item)
    }

    fun connectLastSavedBluetoothTiltDevice() {
        bluetoothTiltSensorManager.connectToLastSavedDevice()
    }

    fun disconnectBluetoothTiltDevice() {
        bluetoothTiltSensorManager.disconnect()
    }

    fun saveCurrentLocationAsCamp(labelAr: String = "موقع المخيم / السيارة"): Boolean =
        offRoadController.saveCurrentLocationAsCamp(labelAr)

    fun clearSavedCampLocation() = offRoadController.clearSavedCampLocation()

    private fun playShortOffRoadWarningBeep() {
        try {
            synchronized(toneLock) {
                val gen = toneGenerator ?: ToneGenerator(AudioManager.STREAM_ALARM, 90).also {
                    toneGenerator = it
                }
                gen.startTone(ToneGenerator.TONE_PROP_BEEP2, 320)
            }
        } catch (_: Exception) {
        }
    }

    fun setOffRoadModeActive(active: Boolean) = offRoadController.setOffRoadModeActive(active)

    fun setOffRoadSandTireModeEnabled(enabled: Boolean) = offRoadController.setOffRoadSandTireModeEnabled(enabled)

    fun setOffRoadNightVisionEnabled(enabled: Boolean) = offRoadController.setOffRoadNightVisionEnabled(enabled)

    fun setOffRoadTiltAudioAlarmEnabled(enabled: Boolean) = offRoadController.setOffRoadTiltAudioAlarmEnabled(enabled)

    fun resetOffRoadPeakTilt() = offRoadController.resetOffRoadPeakTilt()

    fun saveOffRoadWaypointPreset(preset: OffRoadWaypointPreset): Boolean =
        offRoadController.saveOffRoadWaypointPreset(preset)

    fun addCustomOffRoadWaypoint(labelAr: String, latitude: Double, longitude: Double): Boolean =
        offRoadController.addCustomOffRoadWaypoint(labelAr, latitude, longitude)

    fun setOffRoadSelectedTerrain(terrain: HavalTerrainId) = offRoadController.setOffRoadSelectedTerrain(terrain)

    fun markInteractiveTourCompleted(completed: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.setInteractiveTourCompleted(completed)
        }
    }

    fun setHelpInquiryBadgeEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.setHelpInquiryBadgeEnabled(enabled)
        }
    }

    fun setOffRoadFuelInputMode(mode: OffRoadFuelInputMode) = offRoadController.setOffRoadFuelInputMode(mode)

    fun setOffRoadDashboardRangeKm(rangeKm: Float, resetGpsCounter: Boolean = true) =
        offRoadController.setOffRoadDashboardRangeKm(rangeKm, resetGpsCounter)

    fun adjustOffRoadDashboardRangeKm(deltaKm: Float) =
        offRoadController.adjustOffRoadDashboardRangeKm(deltaKm)

    fun setOffRoadRemainingLiters(liters: Float, resetGpsCounter: Boolean = true) =
        offRoadController.setOffRoadRemainingLiters(liters, resetGpsCounter)

    fun adjustOffRoadRemainingLiters(deltaLiters: Float) =
        offRoadController.adjustOffRoadRemainingLiters(deltaLiters)

    fun setOffRoadFuelAutoDecrementEnabled(enabled: Boolean) =
        offRoadController.setOffRoadFuelAutoDecrementEnabled(enabled)

    fun setOffRoadManualFuelPercent(percent: Int) = offRoadController.setOffRoadManualFuelPercent(percent)

    fun setOffRoadTankLiters(liters: Int) = offRoadController.setOffRoadTankLiters(liters)

    fun setOffRoadFuelMultiplier(multiplier: SandFuelMultiplier) = offRoadController.setOffRoadFuelMultiplier(multiplier)

    fun selectActiveOffRoadWaypoint(id: String) = offRoadController.selectActiveOffRoadWaypoint(id)

    fun deleteOffRoadWaypoint(id: String) = offRoadController.deleteOffRoadWaypoint(id)

    fun setOffRoadTrailRecordingEnabled(enabled: Boolean) = offRoadController.setOffRoadTrailRecordingEnabled(enabled)

    fun clearOffRoadTrail() = offRoadController.clearOffRoadTrail()

    fun targetOffRoadTrailStartAsWaypoint(): Boolean = offRoadController.targetOffRoadTrailStartAsWaypoint()

    fun toggleOffRoadChecklistItem(id: String) = offRoadController.toggleOffRoadChecklistItem(id)

    fun resetOffRoadChecklist() = offRoadController.resetOffRoadChecklist()

    fun dismissSandExitReminderBanner() = offRoadController.dismissSandExitReminderBanner()

    // =========================================================================
    // Feature 3: Auto Day/Night Mode by Sunrise & Maghrib
    // =========================================================================

    fun setAutoDayNightEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoDayNightEnabled(enabled) }
    }

    fun setAutoNightEyeComfortLevel(level: Float) {
        viewModelScope.launch { prefsRepo.setAutoNightEyeComfortLevel(level) }
    }

    fun setAutoDayNightSwitchBackground(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoDayNightSwitchBackground(enabled) }
    }

    fun setAutoDayBackgroundScene(scene: CockpitBackgroundScene) {
        viewModelScope.launch { prefsRepo.setAutoDayBackgroundScene(scene) }
    }

    fun setAutoNightBackgroundScene(scene: CockpitBackgroundScene) {
        viewModelScope.launch { prefsRepo.setAutoNightBackgroundScene(scene) }
    }

    fun setSolarDayBrightness(brightness: Float) {
        viewModelScope.launch { prefsRepo.setSolarDayBrightness(brightness) }
    }

    fun setSolarNightBrightness(brightness: Float) {
        viewModelScope.launch { prefsRepo.setSolarNightBrightness(brightness) }
    }

    // =========================================================================
    // Feature 5: Official Vehicle Documents & Highway Travel Rest Reminder
    // =========================================================================

    fun setVehicleDocumentExpiry(type: VehicleDocumentType, isoDate: String) {
        viewModelScope.launch { prefsRepo.setVehicleDocumentExpiry(type, isoDate) }
    }

    fun setTravelRestReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setTravelRestReminderEnabled(enabled) }
    }

    fun setTravelRestIntervalMinutes(minutes: Int) {
        viewModelScope.launch { prefsRepo.setTravelRestIntervalMinutes(minutes) }
    }

    fun resetTravelRestTimer() {
        travelRestTracker.reset()
    }

    private suspend fun showDailyVehicleDocumentsAlertIfNeeded(settings: CockpitSettings): Boolean {
        val today = VehicleDocumentsEvaluator.todayEpochDay()
        if (settings.lastDocumentAlertEpochDay == today) return false
        val summaries = VehicleDocumentsEvaluator.evaluateAll(
            istimaraIso = settings.istimaraExpiryIso,
            insuranceIso = settings.insuranceExpiryIso,
            fahasIso = settings.fahasExpiryIso,
            todayEpochDay = today
        )
        val bannerText = VehicleDocumentsEvaluator.buildUrgentAlertBannerText(summaries) ?: return false
        prefsRepo.markDocumentAlertShownToday(today)
        showSmartBanner(
            SmartCoachBannerState(
                id = "vehicle_docs_alert_$today",
                isAthkar = false,
                titleAr = "تنبيه وثائق السيارة الرسمية",
                shortTextAr = bannerText,
                durationMs = 8_000L
            )
        )
        return true
    }

    private fun startTravelRestMonitor() {
        travelRestMonitorJob?.cancel()
        travelRestMonitorJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(30_000L)
                val current = uiState.value
                val s = current.settings
                if (!s.travelRestReminderEnabled) {
                    travelRestTracker.reset()
                    continue
                }
                val nowElapsed = android.os.SystemClock.elapsedRealtime()
                val shouldAlert = travelRestTracker.onTick(
                    speedKmh = telemetryManager.state.value.speedKmh,
                    deltaSeconds = 30L,
                    enabled = s.travelRestReminderEnabled,
                    intervalMinutes = s.travelRestIntervalMinutes
                )
                if (shouldAlert && activeSmartBannerFlow.value == null) {
                    val mins = travelRestTracker.continuousDrivingMinutes()
                    val restAlert = proactiveCarOwnerAdvisor.buildContinuousDrivingRestAlert(
                        continuousMinutes = mins,
                        nowMillis = System.currentTimeMillis()
                    )
                    emitProactiveAlert(restAlert, autoSpeakIfEnabled = true)
                }
            }
        }
    }

    // =========================================================================
    // Proactive Car-Owner Advisor & Hands-Free Arabic Voice Co-Pilot
    // =========================================================================

    private fun startProactiveCarOwnerMonitoring() {
        // 1. Morning startup briefing (once daily 05:00-11:30 or after > 3h stop) after Athkar settles
        viewModelScope.launch(Dispatchers.Default) {
            delay(11_500L)
            val nowMillis = System.currentTimeMillis()
            val current = uiState.value
            val tel = telemetryManager.state.value
            val minTire = minOf(
                tel.frontLeftTire.pressurePsi,
                tel.frontRightTire.pressurePsi,
                tel.rearLeftTire.pressurePsi,
                tel.rearRightTire.pressurePsi
            )
            val docs = VehicleDocumentsEvaluator.evaluateAll(
                istimaraIso = current.settings.istimaraExpiryIso,
                insuranceIso = current.settings.insuranceExpiryIso,
                fahasIso = current.settings.fahasExpiryIso,
                todayEpochDay = VehicleDocumentsEvaluator.todayEpochDay(nowMillis)
            )
            val maintSnapshots = current.maintenanceCards.map { card ->
                MaintenanceDueSnapshot(
                    titleAr = card.entity.titleAr,
                    consumedPercent = card.consumedPercent,
                    remainingKm = card.remainingKm
                )
            }
            val briefing = proactiveCarOwnerAdvisor.evaluateMorningBriefing(
                input = MorningBriefingInput(
                    vehicleName = current.settings.vehicleName,
                    nowMillis = nowMillis,
                    lastMorningBriefingEpochDay = current.settings.lastMorningBriefingEpochDay,
                    lastSessionActiveMillis = current.settings.lastAdvisorSessionMillis,
                    weather = weatherFlow.value as? WeatherUiState.Ready,
                    isObdConnected = current.obdSnapshot.isConnected,
                    batteryVolts = tel.batteryVolts,
                    engineTempC = tel.engineTempC,
                    gearboxTempC = tel.gearboxTempC,
                    minTirePsi = minTire,
                    sandTireModeEnabled = current.settings.offRoadSandTireModeEnabled,
                    urgentMaintenance = maintSnapshots,
                    urgentDocuments = docs
                ),
                force = false
            )
            if (briefing != null) {
                prefsRepo.markMorningBriefingShown(
                    epochDay = VehicleDocumentsEvaluator.todayEpochDay(nowMillis),
                    nowMillis = nowMillis
                )
                emitProactiveAlert(briefing, autoSpeakIfEnabled = false)
            } else {
                prefsRepo.recordAdvisorSessionTimestamp(nowMillis)
            }
        }

        // 2. Periodic 20-minute weather shift watcher while online
        periodicWeatherWatchJob?.cancel()
        periodicWeatherWatchJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(20L * 60L * 1_000L)
                if (connectivityMonitor.state.value.isInternetConnected) {
                    refreshWeather()
                }
            }
        }

        // 3. Real-time engine & gearbox thermal event watcher (with 10-min cooldown inside advisor)
        viewModelScope.launch(Dispatchers.Default) {
            telemetryManager.state
                .map { Triple(it.engineTempC, it.gearboxTempC, it.isObdConnected || it.isDemoSimulationActive) }
                .distinctUntilChanged()
                .collect { (engC, gearC, isLive) ->
                    val alert = proactiveCarOwnerAdvisor.evaluateThermalEvent(
                        engineTempC = engC,
                        gearboxTempC = gearC,
                        isObdOrDemoLive = isLive,
                        nowMillis = System.currentTimeMillis()
                    )
                    if (alert != null) {
                        emitProactiveAlert(alert, autoSpeakIfEnabled = true)
                    }
                }
        }
    }

    private fun emitProactiveAlert(alert: ProactiveAdvisorAlert, autoSpeakIfEnabled: Boolean) {
        activeProactiveAlertFlow.value = alert
        proactiveAlertDismissJob?.cancel()
        val displayMs = if (alert.kind == com.example.data.advisor.ProactiveAlertKind.MORNING_BRIEFING) 18_000L else 14_000L
        proactiveAlertDismissJob = viewModelScope.launch {
            delay(displayMs)
            if (activeProactiveAlertFlow.value?.id == alert.id) {
                activeProactiveAlertFlow.value = null
            }
        }
        if (autoSpeakIfEnabled && uiState.value.settings.smartAdvisorVoiceReplyEnabled) {
            val priority = when {
                alert.isUrgent && (
                    alert.kind == com.example.data.advisor.ProactiveAlertKind.THERMAL_WARNING ||
                        alert.kind == com.example.data.advisor.ProactiveAlertKind.LOW_TIRE_PRESSURE
                    ) -> PuckSpeechPriority.CRITICAL_DANGER
                alert.isUrgent -> PuckSpeechPriority.SAFETY_ALERT
                else -> PuckSpeechPriority.ADVISOR
            }
            unifiedPuckVoiceEngine.speak(
                textAr = alert.spokenSummaryAr,
                priority = priority,
                bundledClip = alert.puckClip,
                speakDynamicAfterClip = alert.speakDynamicAfterClip,
                allowOverAthkar = priority == PuckSpeechPriority.CRITICAL_DANGER
            )
        }
    }

    fun dismissProactiveAlert() {
        proactiveAlertDismissJob?.cancel()
        activeProactiveAlertFlow.value = null
    }

    fun speakProactiveAlert(alert: ProactiveAdvisorAlert) {
        val priority = if (alert.isUrgent) PuckSpeechPriority.SAFETY_ALERT else PuckSpeechPriority.ADVISOR
        unifiedPuckVoiceEngine.speak(
            textAr = alert.spokenSummaryAr,
            priority = priority,
            bundledClip = alert.puckClip,
            speakDynamicAfterClip = alert.speakDynamicAfterClip,
            allowOverAthkar = false
        )
    }

    fun speakAdvisorText(textAr: String) {
        unifiedPuckVoiceEngine.speak(
            textAr = textAr,
            priority = PuckSpeechPriority.ADVISOR
        )
    }

    fun speakInteractiveTourStep(titleAr: String, summaryAr: String) {
        if (!uiState.value.settings.smartAdvisorVoiceReplyEnabled) return
        val spoken = listOf(titleAr.trim(), summaryAr.trim()).filter { it.isNotEmpty() }.joinToString(". ")
        if (spoken.isBlank()) return
        unifiedPuckVoiceEngine.speak(
            textAr = spoken,
            priority = PuckSpeechPriority.TOUR_OR_TIP,
            allowOverAthkar = false,
            playSubtleChimeIfUncachedOffline = false
        )
    }

    fun stopAdvisorSpeech() {
        unifiedPuckVoiceEngine.stop()
    }

    fun setSmartAdvisorVoiceReplyEnabled(enabled: Boolean) {
        if (!enabled) {
            advisorVoiceEngine.stop()
            roadHazardVoiceAnnouncer.stopAdvisorSpeech()
        }
        viewModelScope.launch { prefsRepo.setSmartAdvisorVoiceReplyEnabled(enabled) }
    }

    fun executeProactiveAlertAction(alert: ProactiveAdvisorAlert) {
        dismissProactiveAlert()
        if (alert.suggestedActionType == AdvisorActionType.NONE) {
            openSmartLibrary()
            return
        }
        dispatchAdvisorAction(
            actionType = alert.suggestedActionType,
            actionParams = alert.suggestedActionParams,
            replyAr = alert.titleAr
        )
    }

    fun startVoiceCopilotListening(
        openDialog: Boolean = true,
        openLiveVoiceTab: Boolean = true
    ) {
        advisorVoiceEngine.stop()
        roadHazardVoiceAnnouncer.stopAdvisorSpeech()
        voiceCommandRecognizer.cancel()
        if (openDialog) {
            smartLibraryInitialTabFlow.value = if (openLiveVoiceTab) 1 else 0
            isSmartLibraryOpenFlow.value = true
        }
        handsFreeController.startActiveCommandListening(fromHandsFree = false)
    }

    fun stopVoiceCopilotListening() {
        voiceCommandRecognizer.stopListening()
        handsFreeController.stopActiveListeningOnly()
    }

    fun cancelVoiceCopilotListening() {
        voiceCommandRecognizer.cancel()
        advisorVoiceEngine.stop()
        handsFreeController.endLiveSessionAndReturnToStandby()
    }

    fun setWakeWordAutoListenEnabled(enabled: Boolean) {
        handsFreeController.setWakeWordEnabled(enabled)
        viewModelScope.launch { prefsRepo.setWakeWordAutoListenEnabled(enabled) }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        handsFreeController.onAppForegroundChanged(inForeground)
    }

    fun clearFastChatConversation() {
        fastChatJob?.cancel()
        isFastChatStreamingFlow.value = false
        fastChatMessagesFlow.value = emptyList()
        smartAdvisorService.clearFastChatHistory()
        handsFreeController.clearError()
    }

    /**
     * Ultra-low-latency Saudi-dialect live voice & text conversation pipeline:
     * 1. Stop phrase check ("خلاص" / "شكراً" / "قف") -> polite close & restore media
     * 2. Local Fast-Path (<0.1s, offline + online) -> instant screen/theme/Quran/telemetry execution
     * 3. Firebase AI `fastChatModel` (gemini-3.5-flash-lite, MINIMAL thinking, 10-msg memory,
     *    Function Calling) -> live streamed bubbles + first-sentence streaming TTS -> 6s live follow-up!
     */
    fun sendLiveAdvisorMessage(
        utterance: String,
        autoSpeakReply: Boolean = true,
        fromHandsFree: Boolean = false
    ) {
        val clean = utterance.trim()
        if (clean.isEmpty()) {
            if (fromHandsFree) handsFreeController.endLiveSessionAndReturnToStandby()
            return
        }
        voiceCommandRecognizer.clearErrorOrReset()
        handsFreeController.clearError()
        fastChatJob?.cancel()

        val shouldSpeak = autoSpeakReply && uiState.value.settings.smartAdvisorVoiceReplyEnabled

        // 1. Check stop-conversation phrase ("خلاص", "شكراً", "قف")
        if (HandsFreeWakeWordController.isStopConversationPhrase(clean)) {
            val byeText = "على الرحب والسعة، درب السلامة إن شاء الله."
            appendFastChatMessage(isUser = true, textAr = clean)
            appendFastChatMessage(
                isUser = false,
                textAr = byeText,
                actionBadgeAr = "انتهت الجلسة",
                isLocalFastPath = true
            )
            if (shouldSpeak) {
                handsFreeController.markAdvisorSpeaking()
                advisorVoiceEngine.speakText(
                    spokenTextAr = byeText,
                    allowOverAthkar = true,
                    fastLiveMode = true
                ) {
                    handsFreeController.endLiveSessionAndReturnToStandby()
                }
            } else {
                handsFreeController.endLiveSessionAndReturnToStandby()
            }
            return
        }

        // 2. Local Fast-Path (< 0.1s) BEFORE hitting cloud AI
        val localMatch = SmartAdvisorActionRouter.matchLocalFastPathCommand(clean)
        if (localMatch != null) {
            val (actionType, params) = localMatch
            val execResult = executeFastAdvisorTool(actionType, params)
            appendFastChatMessage(isUser = true, textAr = clean)
            appendFastChatMessage(
                isUser = false,
                textAr = execResult.replyAr,
                actionBadgeAr = execResult.actionStatusAr,
                isLocalFastPath = true
            )
            smartAdvisorService.recordLocalTurnInFastChatHistory(clean, execResult.replyAr)
            advisorCommandStateFlow.value = AdvisorCommandUiState.Success(
                response = AdvisorCommandResponse(
                    replyAr = execResult.replyAr,
                    actionType = actionType,
                    actionParams = params,
                    modelUsed = "Local Fast-Path",
                    userQuery = clean
                ),
                actionStatusAr = execResult.actionStatusAr
            )
            if (shouldSpeak) {
                handsFreeController.markAdvisorSpeaking()
                advisorVoiceEngine.speakText(
                    spokenTextAr = execResult.replyAr,
                    allowOverAthkar = true,
                    fastLiveMode = true
                ) {
                    handsFreeController.onAdvisorFinishedSpeaking(allowFollowUp = true)
                }
            } else if (fromHandsFree) {
                handsFreeController.onAdvisorFinishedSpeaking(allowFollowUp = true)
            }
            return
        }

        // 3. Offline check before cloud chat
        val isOnline = connectivityMonitor.state.value.isInternetConnected
        if (!isOnline) {
            val offlineMsg = "ما فيه إنترنت حالياً، لكن أقدر أنفذ لك أوامر السيارة المباشرة مثل الخرائط أو القرآن أو الثيمات أو حرارة السيارة."
            appendFastChatMessage(isUser = true, textAr = clean)
            appendFastChatMessage(
                isUser = false,
                textAr = offlineMsg,
                actionBadgeAr = "بدون إنترنت",
                isLocalFastPath = true
            )
            if (shouldSpeak) {
                handsFreeController.markAdvisorSpeaking()
                advisorVoiceEngine.speakText(
                    spokenTextAr = offlineMsg,
                    allowOverAthkar = true,
                    fastLiveMode = true
                ) {
                    handsFreeController.onAdvisorFinishedSpeaking(allowFollowUp = false)
                }
            } else {
                handsFreeController.endLiveSessionAndReturnToStandby()
            }
            return
        }

        // 4. Ultra-low-latency streaming via fastChatModel (gemini-3.5-flash-lite)
        appendFastChatMessage(isUser = true, textAr = clean)
        val assistantMsgId = appendFastChatMessage(
            isUser = false,
            textAr = "",
            isStreaming = true
        )
        isFastChatStreamingFlow.value = true

        fastChatJob = viewModelScope.launch(Dispatchers.IO) {
            val liveContext = buildCompactLiveContextForFastChat()
            val splitter = SentenceStreamSplitter()
            val streamedDisplay = StringBuilder()
            var speechSessionStarted = false

            try {
                val result = smartAdvisorService.sendFastChatMessage(
                    userMessage = clean,
                    vehicleLiveContext = liveContext,
                    onStreamChunk = { delta ->
                        streamedDisplay.append(delta)
                        updateFastChatMessage(
                            id = assistantMsgId,
                            textAr = streamedDisplay.toString(),
                            isStreaming = true
                        )
                        if (shouldSpeak) {
                            val readySentences = splitter.appendChunk(delta)
                            for (sentence in readySentences) {
                                if (!speechSessionStarted) {
                                    speechSessionStarted = true
                                    handsFreeController.markAdvisorSpeaking()
                                    advisorVoiceEngine.beginStreamedSpeechSession(
                                        allowOverAthkar = true
                                    ) {
                                        handsFreeController.onAdvisorFinishedSpeaking(allowFollowUp = true)
                                    }
                                }
                                advisorVoiceEngine.enqueueStreamedSentence(sentence)
                            }
                        }
                    },
                    onFunctionCall = { actionType, params ->
                        executeFastAdvisorTool(actionType, params)
                    }
                )

                val finalText = result.fullReplyAr.ifBlank {
                    result.errorMessageAr ?: "ما وصلني رد واضح، جرب مرة ثانية."
                }
                updateFastChatMessage(
                    id = assistantMsgId,
                    textAr = finalText,
                    actionBadgeAr = result.actionStatusAr,
                    isStreaming = false
                )

                if (result.errorMessageAr == null) {
                    advisorCommandStateFlow.value = AdvisorCommandUiState.Success(
                        response = AdvisorCommandResponse(
                            replyAr = finalText,
                            actionType = result.executedActionType,
                            actionParams = result.executedActionParams,
                            modelUsed = result.modelUsed,
                            userQuery = clean
                        ),
                        actionStatusAr = result.actionStatusAr
                    )
                }

                if (shouldSpeak) {
                    val trailing = splitter.flush()
                    if (!trailing.isNullOrBlank()) {
                        if (!speechSessionStarted) {
                            speechSessionStarted = true
                            handsFreeController.markAdvisorSpeaking()
                            advisorVoiceEngine.beginStreamedSpeechSession(
                                allowOverAthkar = true
                            ) {
                                handsFreeController.onAdvisorFinishedSpeaking(allowFollowUp = true)
                            }
                        }
                        advisorVoiceEngine.enqueueStreamedSentence(trailing)
                    } else if (!speechSessionStarted && finalText.isNotBlank()) {
                        speechSessionStarted = true
                        handsFreeController.markAdvisorSpeaking()
                        advisorVoiceEngine.beginStreamedSpeechSession(
                            allowOverAthkar = true
                        ) {
                            handsFreeController.onAdvisorFinishedSpeaking(allowFollowUp = true)
                        }
                        advisorVoiceEngine.enqueueStreamedSentence(finalText)
                    }

                    if (speechSessionStarted) {
                        advisorVoiceEngine.finishStreamedSpeechSession()
                    } else if (fromHandsFree) {
                        handsFreeController.onAdvisorFinishedSpeaking(allowFollowUp = true)
                    }
                } else if (fromHandsFree) {
                    handsFreeController.onAdvisorFinishedSpeaking(allowFollowUp = true)
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                isFastChatStreamingFlow.value = false
            }
        }
    }

    private fun appendFastChatMessage(
        isUser: Boolean,
        textAr: String,
        actionBadgeAr: String = "",
        isStreaming: Boolean = false,
        isLocalFastPath: Boolean = false
    ): String {
        val id = "fcm_${fastChatMsgSeq.incrementAndGet()}"
        val msg = FastChatMessage(
            id = id,
            isUser = isUser,
            textAr = textAr,
            actionBadgeAr = actionBadgeAr,
            isStreaming = isStreaming,
            isLocalFastPath = isLocalFastPath
        )
        fastChatMessagesFlow.value = (fastChatMessagesFlow.value + msg).takeLast(30)
        return id
    }

    private fun updateFastChatMessage(
        id: String,
        textAr: String,
        actionBadgeAr: String? = null,
        isStreaming: Boolean
    ) {
        fastChatMessagesFlow.value = fastChatMessagesFlow.value.map { msg ->
            if (msg.id == id) {
                msg.copy(
                    textAr = textAr,
                    actionBadgeAr = actionBadgeAr ?: msg.actionBadgeAr,
                    isStreaming = isStreaming
                )
            } else {
                msg
            }
        }
    }

    private fun buildCompactLiveContextForFastChat(): String {
        val current = uiState.value
        val tel = telemetryManager.state.value
        val minTire = minOf(
            tel.frontLeftTire.pressurePsi,
            tel.frontRightTire.pressurePsi,
            tel.rearLeftTire.pressurePsi,
            tel.rearRightTire.pressurePsi
        )
        val weather = weatherFlow.value as? WeatherUiState.Ready
        val nextPrayer = current.prayerTimes.nextPrayer
        val volts = String.format(java.util.Locale.US, "%.1f", tel.batteryVolts)
        return buildString {
            append("السيارة ${current.settings.vehicleName}، السرعة ${tel.speedKmh} كم/س")
            append("، حرارة المكينة ${tel.engineTempC}°م، القير ${tel.gearboxTempC}°م")
            append("، أقل ضغط كفرات $minTire PSI، البطارية ${volts}V")
            if (weather != null) {
                append("، الطقس في ${weather.cityNameAr}: ${weather.conditionAr} ${weather.temperatureC}°م رياح ${weather.windKmh} كم/س")
            }
            if (nextPrayer != null) {
                append("، الصلاة القادمة ${nextPrayer.titleAr} الساعة ${nextPrayer.formattedTime} ${nextPrayer.periodAr} (باقي ${current.prayerTimes.remainingTextAr})")
            }
        }
    }

    private fun executeFastAdvisorTool(
        actionType: AdvisorActionType,
        params: Map<String, String>
    ): FastChatToolExecutionResult {
        val current = uiState.value
        val tel = telemetryManager.state.value
        val minTire = minOf(
            tel.frontLeftTire.pressurePsi,
            tel.frontRightTire.pressurePsi,
            tel.rearLeftTire.pressurePsi,
            tel.rearRightTire.pressurePsi
        )
        val voltsStr = String.format(java.util.Locale.US, "%.1f", tel.batteryVolts)

        return when (actionType) {
            AdvisorActionType.READ_TELEMETRY -> {
                val metric = params["metric"]?.lowercase().orEmpty()
                val reply = when (metric) {
                    "engine_temp" -> {
                        val note = if (tel.engineTempC >= 102) "مرتفعة شوي، خفف الدعسة وشيك عليها." else "وضعها طبيعي وممتاز."
                        "حرارة المكينة الآن ${tel.engineTempC} درجة مئوية، $note"
                    }
                    "gearbox_temp" -> {
                        val note = if (tel.gearboxTempC >= 105) "مرتفعة، يفضل تهدي شوي." else "ممتازة وطبيعية."
                        "حرارة القير الآن ${tel.gearboxTempC} درجة مئوية، $note"
                    }
                    "tires" -> {
                        val note = if (minTire < 28 && !current.settings.offRoadSandTireModeEnabled) "تحتاج تشيك على الهواء." else "أمورها طيبة."
                        "ضغط الكفرات الآن: الأمامي يسار ${tel.frontLeftTire.pressurePsi} ويمين ${tel.frontRightTire.pressurePsi}، والخلفي يسار ${tel.rearLeftTire.pressurePsi} ويمين ${tel.rearRightTire.pressurePsi}، $note"
                    }
                    "battery" -> {
                        val note = if (tel.batteryVolts < 12.2f) "ضعيفة شوي، انتبه لها." else "شحنها ممتاز."
                        "جهد البطارية الآن $voltsStr فولت، $note"
                    }
                    else -> {
                        "حرارة المكينة ${tel.engineTempC} درجة، والقير ${tel.gearboxTempC}، أقل ضغط كفرات $minTire، والبطارية $voltsStr فولت."
                    }
                }
                FastChatToolExecutionResult(replyAr = reply, actionStatusAr = "قراءة فورية من العدادات")
            }

            AdvisorActionType.READ_PRAYER_TIME -> {
                val pt = current.prayerTimes
                val next = pt.nextPrayer
                val reply = if (next != null) {
                    "الصلاة الجاية صلاة ${next.titleAr} في ${pt.locationNameAr} الساعة ${next.formattedTime} ${next.periodAr}، باقي عليها ${pt.remainingTextAr}."
                } else {
                    "مواقيت الصلاة جاري تحديثها لموقعك الحالي."
                }
                FastChatToolExecutionResult(replyAr = reply, actionStatusAr = "مواقيت الصلاة")
            }

            AdvisorActionType.READ_WEATHER -> {
                val weather = weatherFlow.value as? WeatherUiState.Ready
                val reply = if (weather != null) {
                    val shift = weather.upcomingShiftSummaryAr?.let { "، و$it" }.orEmpty()
                    "الجو الآن في ${weather.cityNameAr} ${weather.conditionAr} والحرارة ${weather.temperatureC} درجة، والرياح ${weather.windKmh} كم بالساعة$shift."
                } else {
                    refreshWeather()
                    "جاري تحديث حالة الطقس الآن، لحظات وتكون جاهزة."
                }
                FastChatToolExecutionResult(replyAr = reply, actionStatusAr = "حالة الطقس")
            }

            AdvisorActionType.CHANGE_THEME -> {
                val sceneId = params["sceneId"].orEmpty()
                val scene = CockpitBackgroundScene.fromId(sceneId)
                selectBackgroundScene(scene)
                FastChatToolExecutionResult(
                    replyAr = "أبشر، غيرت لك خلفية الشاشة إلى ${scene.titleAr}.",
                    actionStatusAr = "تم تغيير الثيم: ${scene.titleAr}"
                )
            }

            AdvisorActionType.STOP_QURAN -> {
                val status = prepareAndDispatchAdvisorAction(actionType, params, "")
                FastChatToolExecutionResult(
                    replyAr = "أبشر، وقفت لك إذاعة القرآن الكريم.",
                    actionStatusAr = status
                )
            }

            AdvisorActionType.PLAY_QURAN -> {
                val status = prepareAndDispatchAdvisorAction(actionType, params, "")
                FastChatToolExecutionResult(
                    replyAr = "أبشر، شغلت لك إذاعة القرآن الكريم.",
                    actionStatusAr = status
                )
            }

            AdvisorActionType.OPEN_QURAN -> {
                val status = prepareAndDispatchAdvisorAction(actionType, params, "")
                FastChatToolExecutionResult(
                    replyAr = "أبشر، فتحت لك شاشة القرآن والصوتيات.",
                    actionStatusAr = status
                )
            }

            AdvisorActionType.OPEN_HOME -> {
                val status = prepareAndDispatchAdvisorAction(actionType, params, "")
                FastChatToolExecutionResult(
                    replyAr = "أبشر، رجعنا للشاشة الرئيسية.",
                    actionStatusAr = status
                )
            }

            AdvisorActionType.OPEN_OFFROAD -> {
                val status = prepareAndDispatchAdvisorAction(actionType, params, "")
                FastChatToolExecutionResult(
                    replyAr = "أبشر، فتحت لك وضع البر والأوف-رود، الله يمتعك بالرحلة.",
                    actionStatusAr = status
                )
            }

            AdvisorActionType.CLOSE_OFFROAD -> {
                val status = prepareAndDispatchAdvisorAction(actionType, params, "")
                FastChatToolExecutionResult(
                    replyAr = "أبشر، قفلت وضع البر ورجعنا للواجهة الرئيسية.",
                    actionStatusAr = status
                )
            }

            AdvisorActionType.OPEN_MAINTENANCE -> {
                val status = prepareAndDispatchAdvisorAction(actionType, params, "")
                FastChatToolExecutionResult(
                    replyAr = "أبشر، فتحت لك شاشة الصيانة وتذكير الزيوت.",
                    actionStatusAr = status
                )
            }

            AdvisorActionType.OPEN_CUSTOMIZATION -> {
                val status = prepareAndDispatchAdvisorAction(actionType, params, "")
                FastChatToolExecutionResult(
                    replyAr = "أبشر، فتحت لك شاشة التخصيص والإعدادات.",
                    actionStatusAr = status
                )
            }

            AdvisorActionType.NAVIGATE_MAPS -> {
                val dest = params["query"].orEmpty().trim()
                val reply = if (dest.isNotBlank()) {
                    "أبشر، فتحت لك الملاحة على $dest."
                } else {
                    "أبشر، فتحت لك الخريطة."
                }
                val status = prepareAndDispatchAdvisorAction(actionType, params, reply)
                FastChatToolExecutionResult(replyAr = reply, actionStatusAr = status)
            }

            else -> {
                val reply = "أبشر، تم تنفيذ ${actionType.labelAr}."
                val status = prepareAndDispatchAdvisorAction(actionType, params, reply)
                FastChatToolExecutionResult(replyAr = reply, actionStatusAr = status)
            }
        }
    }

    fun dismissCallConfirmation() {
        pendingCallConfirmationFlow.value = null
    }

    fun consumePendingAdvisorAction(token: Long) {
        if (pendingAdvisorActionFlow.value?.token == token) {
            pendingAdvisorActionFlow.value = null
        }
    }

    fun triggerMorningBriefingNow(autoSpeak: Boolean = true) {
        val nowMillis = System.currentTimeMillis()
        val current = uiState.value
        val tel = telemetryManager.state.value
        val minTire = minOf(
            tel.frontLeftTire.pressurePsi,
            tel.frontRightTire.pressurePsi,
            tel.rearLeftTire.pressurePsi,
            tel.rearRightTire.pressurePsi
        )
        val docs = VehicleDocumentsEvaluator.evaluateAll(
            istimaraIso = current.settings.istimaraExpiryIso,
            insuranceIso = current.settings.insuranceExpiryIso,
            fahasIso = current.settings.fahasExpiryIso,
            todayEpochDay = VehicleDocumentsEvaluator.todayEpochDay(nowMillis)
        )
        val maintSnapshots = current.maintenanceCards.map { card ->
            MaintenanceDueSnapshot(
                titleAr = card.entity.titleAr,
                consumedPercent = card.consumedPercent,
                remainingKm = card.remainingKm
            )
        }
        val report = proactiveCarOwnerAdvisor.evaluateMorningBriefing(
            input = MorningBriefingInput(
                vehicleName = current.settings.vehicleName,
                nowMillis = nowMillis,
                lastMorningBriefingEpochDay = 0L,
                lastSessionActiveMillis = 0L,
                weather = weatherFlow.value as? WeatherUiState.Ready,
                isObdConnected = current.obdSnapshot.isConnected,
                batteryVolts = tel.batteryVolts,
                engineTempC = tel.engineTempC,
                gearboxTempC = tel.gearboxTempC,
                minTirePsi = minTire,
                sandTireModeEnabled = current.settings.offRoadSandTireModeEnabled,
                urgentMaintenance = maintSnapshots,
                urgentDocuments = docs
            ),
            force = true
        ) ?: return

        advisorCommandStateFlow.value = AdvisorCommandUiState.Success(
            response = AdvisorCommandResponse(
                replyAr = "${report.titleAr}\n${report.bodyAr}",
                actionType = report.suggestedActionType,
                actionParams = report.suggestedActionParams,
                modelUsed = "Proactive Owner Engine",
                userQuery = "تقرير السيارة الآن",
                timestampMillis = nowMillis
            ),
            actionStatusAr = "تقرير فوري شامل لسيارتك"
        )
        if (autoSpeak && current.settings.smartAdvisorVoiceReplyEnabled) {
            advisorVoiceEngine.speakAlertOrText(
                spokenTextAr = report.spokenSummaryAr,
                bundledClip = report.puckClip,
                speakDynamicAfterClip = true
            )
        }
    }

    fun showWeatherForecastSummaryInAdvisor(autoSpeak: Boolean = true) {
        val weather = weatherFlow.value as? WeatherUiState.Ready
        if (weather == null) {
            refreshWeather()
            val msg = "جاري تحديث حالة الطقس وتوقعات الـ 6 ساعات القادمة الآن."
            advisorCommandStateFlow.value = AdvisorCommandUiState.Success(
                response = AdvisorCommandResponse(
                    replyAr = msg,
                    actionType = AdvisorActionType.NONE,
                    modelUsed = "Open-Meteo",
                    userQuery = "توقعات الجو"
                ),
                actionStatusAr = "جاري التحديث"
            )
            if (autoSpeak && uiState.value.settings.smartAdvisorVoiceReplyEnabled) {
                advisorVoiceEngine.speakText(msg)
            }
            return
        }
        val shiftText = weather.upcomingShiftSummaryAr
            ?: "الأجواء مستقرة خلال الـ 6 ساعات القادمة بدون تغيّرات حادة (أقصى رياح ${weather.maxUpcomingWindKmh} كم/س)."
        val reply = "الطقس الآن في ${weather.cityNameAr}: ${weather.conditionAr} ${weather.temperatureC}°م، الرياح ${weather.windKmh} كم/س.\nتوقعات الـ 6 ساعات القادمة: $shiftText"
        advisorCommandStateFlow.value = AdvisorCommandUiState.Success(
            response = AdvisorCommandResponse(
                replyAr = reply,
                actionType = AdvisorActionType.NONE,
                modelUsed = "Open-Meteo 6H",
                userQuery = "توقعات الجو"
            ),
            actionStatusAr = "توقعات الـ 6 ساعات القادمة"
        )
        if (autoSpeak && uiState.value.settings.smartAdvisorVoiceReplyEnabled) {
            advisorVoiceEngine.speakText(reply)
        }
    }

    fun submitCopilotCommand(
        utterance: String,
        autoSpeakReply: Boolean = true
    ) {
        val clean = utterance.trim()
        if (clean.isEmpty()) return
        voiceCommandRecognizer.clearErrorOrReset()
        copilotCommandJob?.cancel()

        val isOnline = connectivityMonitor.state.value.isInternetConnected
        if (!isOnline) {
            val offlineMatch = SmartAdvisorActionRouter.matchOfflineQuickCommand(clean)
            if (offlineMatch != null) {
                val (actionType, params) = offlineMatch
                val reply = "أبشر، جاري تنفيذ: ${actionType.labelAr}."
                val status = prepareAndDispatchAdvisorAction(actionType, params, reply)
                advisorCommandStateFlow.value = AdvisorCommandUiState.Success(
                    response = AdvisorCommandResponse(
                        replyAr = reply,
                        actionType = actionType,
                        actionParams = params,
                        modelUsed = "Offline Co-Pilot",
                        userQuery = clean
                    ),
                    actionStatusAr = status
                )
                if (autoSpeakReply && uiState.value.settings.smartAdvisorVoiceReplyEnabled) {
                    advisorVoiceEngine.speakText(reply)
                }
                return
            }
            advisorCommandStateFlow.value = AdvisorCommandUiState.Error(
                "لا يوجد اتصال بالإنترنت حالياً — يمكنك استخدام أوامر التحكم المباشر بالسيارة (وضع البر، فحص OBD، الصيانة، الخريطة)."
            )
            return
        }

        advisorCommandStateFlow.value = AdvisorCommandUiState.Loading
        copilotCommandJob = viewModelScope.launch(Dispatchers.IO) {
            val ctx = buildVehicleAdvicePromptContext(clean)
            var lastStreamEmit = 0L
            val result = smartAdvisorService.executeCopilotCommand(clean, ctx) { chars ->
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - lastStreamEmit >= 160L) {
                    lastStreamEmit = now
                    advisorCommandStateFlow.value = AdvisorCommandUiState.Streaming(chars)
                }
            }
            when (result) {
                is AdvisorCommandUiState.Success -> {
                    val resp = result.response
                    val actionStatus = if (resp.actionType != AdvisorActionType.NONE) {
                        prepareAndDispatchAdvisorAction(resp.actionType, resp.actionParams, resp.replyAr)
                    } else {
                        ""
                    }
                    advisorCommandStateFlow.value = result.copy(actionStatusAr = actionStatus)
                    if (autoSpeakReply && uiState.value.settings.smartAdvisorVoiceReplyEnabled) {
                        advisorVoiceEngine.speakText(resp.replyAr)
                    }
                }
                else -> {
                    advisorCommandStateFlow.value = result
                }
            }
        }
    }

    fun executeQuickAdvisorAction(
        actionType: AdvisorActionType,
        actionParams: Map<String, String> = emptyMap(),
        spokenAckAr: String = ""
    ) {
        val ack = spokenAckAr.ifBlank { "تم تنفيذ: ${actionType.labelAr}" }
        val status = prepareAndDispatchAdvisorAction(actionType, actionParams, ack)
        advisorCommandStateFlow.value = AdvisorCommandUiState.Success(
            response = AdvisorCommandResponse(
                replyAr = ack,
                actionType = actionType,
                actionParams = actionParams,
                modelUsed = "Quick Command",
                userQuery = actionType.labelAr
            ),
            actionStatusAr = status
        )
        if (uiState.value.settings.smartAdvisorVoiceReplyEnabled) {
            advisorVoiceEngine.speakText(ack)
        }
    }

    private fun prepareAndDispatchAdvisorAction(
        actionType: AdvisorActionType,
        actionParams: Map<String, String>,
        replyAr: String
    ): String {
        return when (actionType) {
            AdvisorActionType.NONE -> ""
            AdvisorActionType.PLAY_ATHKAR -> {
                val desiredKind = actionParams["athkarKind"]?.lowercase().orEmpty()
                val entry = SmartVehicleLibrary.athkarEntries.firstOrNull {
                    it.kind.id.equals(desiredKind, ignoreCase = true)
                } ?: SmartVehicleLibrary.athkarEntries.first()
                speakAthkarEntry(entry)
                "تم تشغيل: ${entry.titleAr}"
            }
            AdvisorActionType.PLAY_QURAN -> {
                audioEngine.selectCategory(QuranStationCategory.LIVE_RADIO)
                if (!audioEngine.state.value.isPlaying) {
                    audioEngine.togglePlayPause()
                }
                "تم تشغيل إذاعة القرآن الكريم"
            }
            AdvisorActionType.STOP_QURAN -> {
                if (audioEngine.state.value.isPlaying) {
                    audioEngine.togglePlayPause()
                }
                "تم إيقاف إذاعة القرآن الكريم"
            }
            AdvisorActionType.CHANGE_THEME -> {
                val scene = CockpitBackgroundScene.fromId(actionParams["sceneId"].orEmpty())
                selectBackgroundScene(scene)
                "تم تغيير الثيم إلى ${scene.titleAr}"
            }
            AdvisorActionType.TOGGLE_DAY_NIGHT -> {
                val nextEnabled = !uiState.value.settings.autoDayNightEnabled
                setAutoDayNightEnabled(nextEnabled)
                if (nextEnabled) "تم تفعيل الوضع النهاري/الليلي التلقائي" else "تم إيقاف التبديل التلقائي للوضع الليلي"
            }
            AdvisorActionType.READ_TELEMETRY,
            AdvisorActionType.READ_PRAYER_TIME,
            AdvisorActionType.READ_WEATHER -> {
                actionType.labelAr
            }
            AdvisorActionType.CALL_CONTACT -> {
                val contactName = actionParams["contactName"].orEmpty()
                val rawPhone = actionParams["phoneNumber"].orEmpty()
                val resolved = SmartAdvisorActionRouter.findMatchingContact(
                    context = getApplication(),
                    contactNameQuery = contactName,
                    rawPhoneNumber = rawPhone
                )
                if (resolved != null) {
                    pendingCallConfirmationFlow.value = PendingAdvisorCallConfirmation(
                        displayName = resolved.displayName,
                        phoneNumber = resolved.phoneNumber,
                        originalQuery = contactName.ifBlank { rawPhone }
                    )
                    "بانتظار تأكيد الاتصال بـ ${resolved.displayName}"
                } else {
                    dispatchAdvisorAction(actionType, actionParams, replyAr)
                    "افتح شاشة الهاتف للاتصال بـ ${contactName.ifBlank { "جهة الاتصال" }}"
                }
            }
            else -> {
                dispatchAdvisorAction(actionType, actionParams, replyAr)
                "تم تنفيذ: ${actionType.labelAr}"
            }
        }
    }

    private fun dispatchAdvisorAction(
        actionType: AdvisorActionType,
        actionParams: Map<String, String>,
        replyAr: String
    ) {
        val token = advisorActionSeq.incrementAndGet()
        pendingAdvisorActionFlow.value = PendingAdvisorActionEvent(
            token = token,
            actionType = actionType,
            actionParams = actionParams,
            replyAr = replyAr
        )
    }

    // =========================================================================
    // Feature 6: Fast JSON Backup & Restore (SAF Zero-Permission)
    // =========================================================================

    fun exportBackupToUri(uri: Uri) {
        backupRestoreStateFlow.value = BackupRestoreUiState.Working
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val settings = prefsRepo.settingsFlow.first()
                val items = maintenanceRepo.getAllItemsOnce()
                val history = maintenanceRepo.getAllHistoryOnce()
                val json = CockpitBackupManager.exportToJson(
                    settings = settings,
                    maintenanceItems = items,
                    serviceHistory = history
                )
                val result = CockpitBackupManager.writeToUri(getApplication(), uri, json)
                backupRestoreStateFlow.value = result.fold(
                    onSuccess = {
                        BackupRestoreUiState.Success(
                            "تم حفظ النسخة الاحتياطية بنجاح (${items.size} بند صيانة و ${history.size} سجل)."
                        )
                    },
                    onFailure = { err ->
                        BackupRestoreUiState.Error(err.message ?: "تعذر حفظ ملف النسخة الاحتياطية.")
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                backupRestoreStateFlow.value = BackupRestoreUiState.Error("حدث خطأ أثناء تصدير النسخة الاحتياطية.")
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        backupRestoreStateFlow.value = BackupRestoreUiState.Working
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val readResult = CockpitBackupManager.readBoundedFromUri(getApplication(), uri)
                val rawJson = readResult.getOrElse { err ->
                    backupRestoreStateFlow.value = BackupRestoreUiState.Error(
                        err.message ?: "تعذر قراءة الملف المختار."
                    )
                    return@launch
                }
                val parsed = CockpitBackupManager.parseBackupJson(rawJson).getOrElse { err ->
                    backupRestoreStateFlow.value = BackupRestoreUiState.Error(
                        err.message ?: "ملف النسخة الاحتياطية غير صالح."
                    )
                    return@launch
                }
                prefsRepo.applyBackupSettings(parsed.settings)
                if (parsed.maintenanceItems.isNotEmpty()) {
                    maintenanceRepo.restoreFromBackup(parsed.maintenanceItems, parsed.serviceHistory)
                }
                backupRestoreStateFlow.value = BackupRestoreUiState.Success(
                    "تمت استعادة الإعدادات و ${parsed.maintenanceItems.size} بند صيانة و ${parsed.serviceHistory.size} سجل بنجاح."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                backupRestoreStateFlow.value = BackupRestoreUiState.Error("حدث خطأ أثناء استعادة النسخة الاحتياطية.")
            }
        }
    }

    fun clearBackupRestoreStatus() {
        backupRestoreStateFlow.value = BackupRestoreUiState.Idle
    }

    // =========================================================================
    // Personal Road Hazard Radar (Speed Bumps / Potholes / Unpaved / Cameras)
    // =========================================================================

    private fun observeRoadHazardRadar() {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.settingsFlow
                .map { it.roadHazardsJson }
                .distinctUntilChanged()
                .collect { rawJson ->
                    roadHazardsFlow.value = RoadHazardRadarMath.deserializeHazards(rawJson)
                }
        }

        viewModelScope.launch(Dispatchers.Default) {
            combine(
                telemetryManager.state,
                prefsRepo.settingsFlow.map { s ->
                    s.roadHazardRadarEnabled to s.roadHazardVoiceEnabled
                }.distinctUntilChanged()
            ) { telemetry, flags ->
                Triple(telemetry, flags.first, flags.second)
            }.collect { (telemetry, radarEnabled, voiceEnabled) ->
                val lat = telemetry.latitude
                val lon = telemetry.longitude
                val now = System.currentTimeMillis()
                val effectiveBearing = if (telemetry.speedKmh >= 6 || telemetry.hasLiveCompassSensor) {
                    telemetry.compassBearingDeg
                } else {
                    null
                }

                if (lat != null && lon != null && lat.isFinite() && lon.isFinite()) {
                    roadHazardTrackBuffer.record(
                        RoadHazardGpsSample(
                            latitude = lat,
                            longitude = lon,
                            bearingDeg = effectiveBearing,
                            speedKmh = telemetry.speedKmh,
                            timestampMillis = now
                        )
                    )
                }

                val alert = roadHazardRadarEvaluator.evaluate(
                    hazards = roadHazardsFlow.value,
                    carLat = lat,
                    carLon = lon,
                    carBearingDeg = effectiveBearing,
                    speedKmh = telemetry.speedKmh,
                    nowMillis = now,
                    radarEnabled = radarEnabled
                )
                activeRoadHazardAlertFlow.value = alert
                if (alert != null && alert.shouldPlayAudioNow) {
                    roadHazardVoiceAnnouncer.announceApproachingHazard(
                        alert = alert,
                        voiceEnabled = voiceEnabled
                    )
                }
            }
        }
    }

    private fun scheduleQuickHazardBarAutoDismiss() {
        quickHazardCaptureDismissJob?.cancel()
        quickHazardCaptureDismissJob = viewModelScope.launch {
            delay(6_500L)
            pendingQuickHazardCaptureFlow.value = null
        }
    }

    private fun persistRoadHazards(updated: List<RoadHazardPoint>) {
        val capped = updated.take(RoadHazardRadarMath.MAX_SAVED_HAZARDS)
        roadHazardsFlow.value = capped
        val json = RoadHazardRadarMath.serializeHazards(capped)
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveRoadHazardsJson(json)
        }
    }

    fun quickCaptureRoadHazardNow(): Boolean {
        val tel = telemetryManager.state.value
        val rawLat = tel.latitude
        val rawLon = tel.longitude
        if (rawLat == null || rawLon == null || !rawLat.isFinite() || !rawLon.isFinite()) {
            return false
        }
        val settings = uiState.value.settings
        val movingBearing = if (tel.speedKmh >= 10) tel.compassBearingDeg else null
        val (savedLat, savedLon, offsetMeters) = roadHazardTrackBuffer.resolveCaptureCoordinate(
            currentLat = rawLat,
            currentLon = rawLon,
            currentBearingDeg = movingBearing,
            speedKmh = tel.speedKmh,
            enableBackOffset = settings.roadHazardBackOffsetEnabled
        )
        val now = System.currentTimeMillis()
        val id = "hz_$now"
        val defaultBidirectional = tel.speedKmh < 18
        val newHazard = RoadHazardPoint(
            id = id,
            type = RoadHazardType.SPEED_BUMP,
            labelAr = RoadHazardType.SPEED_BUMP.labelAr,
            latitude = savedLat,
            longitude = savedLon,
            bearingDeg = movingBearing,
            bidirectional = defaultBidirectional,
            speedLimitKmh = null,
            streetHintAr = tel.currentStreetName.orEmpty().trim().take(48),
            savedAtMillis = now
        )
        persistRoadHazards(listOf(newHazard) + roadHazardsFlow.value)
        // Avoid immediately alerting for the point the driver literally just saved
        roadHazardRadarEvaluator.dismissHazardPass(id)
        roadHazardVoiceAnnouncer.playSavedConfirmationChime()

        pendingQuickHazardCaptureFlow.value = PendingQuickHazardCapture(
            hazardId = id,
            type = newHazard.type,
            bidirectional = newHazard.bidirectional,
            speedLimitKmh = newHazard.speedLimitKmh,
            appliedBackOffsetMeters = offsetMeters,
            capturedAtMillis = now
        )
        scheduleQuickHazardBarAutoDismiss()
        return true
    }

    fun updateCapturedHazardType(hazardId: String, type: RoadHazardType) {
        val updated = roadHazardsFlow.value.map { item ->
            if (item.id == hazardId) {
                item.copy(
                    type = type,
                    labelAr = type.labelAr,
                    speedLimitKmh = if (type == RoadHazardType.SPEED_CAMERA) {
                        item.speedLimitKmh ?: type.defaultSpeedLimitKmh
                    } else {
                        null
                    }
                )
            } else {
                item
            }
        }
        persistRoadHazards(updated)
        pendingQuickHazardCaptureFlow.value?.takeIf { it.hazardId == hazardId }?.let { cur ->
            pendingQuickHazardCaptureFlow.value = cur.copy(
                type = type,
                speedLimitKmh = if (type == RoadHazardType.SPEED_CAMERA) {
                    cur.speedLimitKmh ?: type.defaultSpeedLimitKmh
                } else {
                    null
                }
            )
            scheduleQuickHazardBarAutoDismiss()
        }
    }

    fun updateCapturedHazardSpeedLimit(hazardId: String, speedLimitKmh: Int) {
        val safeLimit = speedLimitKmh.coerceIn(30, 140)
        val updated = roadHazardsFlow.value.map { item ->
            if (item.id == hazardId) item.copy(speedLimitKmh = safeLimit) else item
        }
        persistRoadHazards(updated)
        pendingQuickHazardCaptureFlow.value?.takeIf { it.hazardId == hazardId }?.let { cur ->
            pendingQuickHazardCaptureFlow.value = cur.copy(speedLimitKmh = safeLimit)
            scheduleQuickHazardBarAutoDismiss()
        }
    }

    fun toggleRoadHazardBidirectional(hazardId: String) {
        var newBi = false
        val updated = roadHazardsFlow.value.map { item ->
            if (item.id == hazardId) {
                newBi = !item.bidirectional
                item.copy(bidirectional = newBi)
            } else {
                item
            }
        }
        persistRoadHazards(updated)
        pendingQuickHazardCaptureFlow.value?.takeIf { it.hazardId == hazardId }?.let { cur ->
            pendingQuickHazardCaptureFlow.value = cur.copy(bidirectional = newBi)
            scheduleQuickHazardBarAutoDismiss()
        }
    }

    fun deleteRoadHazard(hazardId: String) {
        val updated = roadHazardsFlow.value.filterNot { it.id == hazardId }
        persistRoadHazards(updated)
        roadHazardRadarEvaluator.forgetHazard(hazardId)
        if (activeRoadHazardAlertFlow.value?.hazard?.id == hazardId) {
            activeRoadHazardAlertFlow.value = null
        }
        if (pendingQuickHazardCaptureFlow.value?.hazardId == hazardId) {
            quickHazardCaptureDismissJob?.cancel()
            pendingQuickHazardCaptureFlow.value = null
        }
    }

    fun dismissActiveRoadHazardPass(hazardId: String) {
        roadHazardRadarEvaluator.dismissHazardPass(hazardId)
        if (activeRoadHazardAlertFlow.value?.hazard?.id == hazardId) {
            activeRoadHazardAlertFlow.value = null
        }
    }

    fun dismissQuickHazardCaptureBar() {
        quickHazardCaptureDismissJob?.cancel()
        pendingQuickHazardCaptureFlow.value = null
    }

    fun importRoadHazardsFromJson(rawJson: String): Int {
        val parsed = RoadHazardRadarMath.deserializeHazards(rawJson)
        if (parsed.isEmpty()) return 0
        val (merged, addedCount) = RoadHazardRadarMath.mergeImportedHazards(roadHazardsFlow.value, parsed)
        if (addedCount > 0) {
            persistRoadHazards(merged)
        }
        return addedCount
    }

    fun setRoadHazardRadarEnabled(enabled: Boolean) {
        if (!enabled) activeRoadHazardAlertFlow.value = null
        viewModelScope.launch { prefsRepo.setRoadHazardRadarEnabled(enabled) }
    }

    fun setRoadHazardVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setRoadHazardVoiceEnabled(enabled) }
    }

    fun setRoadHazardBackOffsetEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setRoadHazardBackOffsetEnabled(enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        screenPowerReceiver.unregister()
        smartBannerTimerJob?.cancel()
        smartAdviceSchedulerJob?.cancel()
        aiGenerationJob?.cancel()
        vinDecodeJob?.cancel()
        vehicleSpecsJob?.cancel()
        vinReminderDelayJob?.cancel()
        obdDtcJob?.cancel()
        obdDtcAiJob?.cancel()
        travelRestMonitorJob?.cancel()
        proactiveAlertDismissJob?.cancel()
        copilotCommandJob?.cancel()
        fastChatJob?.cancel()
        periodicWeatherWatchJob?.cancel()
        screenOnAthkarJob?.cancel()
        delayedHomeExitWatcherJob?.cancel()
        quickHazardCaptureDismissJob?.cancel()
        alertToneJob?.cancel()
        continuousTireAlarmJob?.cancel()
        overspeedLingerJob?.cancel()
        engineAlertJob?.cancel()
        gearboxAlertJob?.cancel()
        maintenanceBannerJob?.cancel()
        handsFreeController.release()
        voiceCommandRecognizer.release()
        advisorVoiceEngine.release()
        appUpdateController.release()
        athkarVoicePlayer.release()
        roadHazardVoiceAnnouncer.release()
        obd2Manager.release()
        phoneTiltBridgeManager.release()
        bluetoothTiltSensorManager.release()
        audioEngine.release()
        telemetryManager.release()
        connectivityMonitor.release()
        synchronized(toneLock) {
            runCatching { toneGenerator?.release() }
            toneGenerator = null
        }
    }
}
