package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.core.content.IntentCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.advisor.AthkarEntry
import com.example.data.advisor.AthkarKind
import com.example.data.advisor.SmartAdviceItem
import com.example.data.advisor.SmartVehicleLibrary
import com.example.data.advisor.StartupAthkarPlan
import com.example.data.advisor.TravelRestTracker
import com.example.data.advisor.VehicleDocumentType
import com.example.data.advisor.VehicleDocumentsEvaluator
import com.example.data.advisor.VehicleVinDecoder
import com.example.data.ai.AiAdviceUiState
import com.example.data.ai.PeriodicTipsUiState
import com.example.data.ai.VehicleAdvicePromptContext
import com.example.data.ai.VehicleSmartAdvisorService
import com.example.data.ai.VehicleSpecsUiState
import com.example.data.backup.BackupRestoreUiState
import com.example.data.backup.CockpitBackupManager
import com.example.ui.components.VinDecodeUiState
import com.example.data.apps.DeviceAppsLoader
import com.example.data.apps.InstalledAppInfo
import com.example.data.audio.AthkarVoicePlayer
import com.example.data.audio.CarAudioEngine
import com.example.data.audio.MusicPlayerState
import com.example.data.audio.QuranStationCategory
import com.example.data.audio.RoadHazardVoiceAnnouncer
import com.example.data.local.AppDatabase
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.MaintenanceRepository
import com.example.data.local.ServiceHistoryEntity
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
import com.example.data.telemetry.BluetoothTiltDeviceItem
import com.example.data.telemetry.BluetoothTiltSensorManager
import com.example.data.telemetry.BluetoothTiltSensorState
import com.example.data.telemetry.HavalTerrainId
import com.example.data.telemetry.InclinometerMountMode
import com.example.data.telemetry.InclinometerPreferredMode
import com.example.data.telemetry.Obd2Manager
import com.example.data.telemetry.ObdAdapterType
import com.example.data.telemetry.OffRoadFuelGpsTracker
import com.example.data.telemetry.OffRoadFuelGuardCalculator
import com.example.data.telemetry.OffRoadFuelInputMode
import com.example.data.telemetry.PhoneTiltBridgeManager
import com.example.data.telemetry.PhoneTiltBridgeState
import com.example.data.telemetry.SandFuelMultiplier
import com.example.data.telemetry.ObdDeviceCandidate
import com.example.data.telemetry.ObdDtcAiExplainUiState
import com.example.data.telemetry.ObdDtcCatalog
import com.example.data.telemetry.ObdDtcClearUiState
import com.example.data.telemetry.ObdDtcScanUiState
import com.example.data.telemetry.ObdLiveSnapshot
import com.example.data.telemetry.OffRoadNavigationMath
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
import com.example.data.telemetry.SandExitReminderTracker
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
import com.example.data.update.ApkInstallStatusBus
import com.example.data.update.ApkInstallUiState
import com.example.ui.components.shouldTriggerOverspeedAlert
import com.example.data.update.AppUpdateChecker
import com.example.data.update.AppUpdateInstaller
import com.example.data.update.UpdateCheckState
import java.lang.ref.WeakReference
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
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
    private val obd2Manager = Obd2Manager(application, viewModelScope)
    private val smartAdvisorService = VehicleSmartAdvisorService(application)
    private val athkarVoicePlayer = AthkarVoicePlayer(
        context = application,
        scope = viewModelScope,
        onSpeechDuckActive = { ducked -> audioEngine.setTransientDuck(ducked) }
    )
    val playingAthkarKind: StateFlow<AthkarKind?> = athkarVoicePlayer.currentlyPlayingKind
    private val roadHazardVoiceAnnouncer = RoadHazardVoiceAnnouncer(
        context = application,
        scope = viewModelScope,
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

    private val overspeedAlertActiveFlow = MutableStateFlow(false)
    private val engineTempAlertActiveFlow = MutableStateFlow(false)
    private val gearboxTempAlertActiveFlow = MutableStateFlow(false)
    private val tirePressureAlertActiveFlow = MutableStateFlow(false)
    private val lowTireAlertSummaryFlow = MutableStateFlow("")
    private val activeMaintenanceAlertFlow = MutableStateFlow<MaintenanceReminderBanner?>(null)
    private val isAlertTonePlayingFlow = MutableStateFlow(false)
    private val liveTripExtraSecondsFlow = MutableStateFlow(0L)
    private val appUpdateCheckStateFlow = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    private val apkInstallStateFlow = MutableStateFlow<ApkInstallUiState>(ApkInstallUiState.Idle)
    private val dismissedUpdateBannerTagFlow = MutableStateFlow<String?>(null)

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
    private val backupRestoreStateFlow = MutableStateFlow<BackupRestoreUiState>(BackupRestoreUiState.Idle)
    val backupRestoreState: StateFlow<BackupRestoreUiState> = backupRestoreStateFlow.asStateFlow()
    private val periodicTipsStateFlow = MutableStateFlow<PeriodicTipsUiState>(PeriodicTipsUiState.Idle)
    val periodicTipsState: StateFlow<PeriodicTipsUiState> = periodicTipsStateFlow.asStateFlow()
    private val refreshedPeriodicTipsFlow = MutableStateFlow<List<SmartAdviceItem>>(emptyList())
    val refreshedPeriodicTips: StateFlow<List<SmartAdviceItem>> = refreshedPeriodicTipsFlow.asStateFlow()

    // Standalone Off-Road 4x4 flows (collected only when Off-Road full-screen mode is active)
    private val isOffRoadModeActiveFlow = MutableStateFlow(false)
    private val offRoadWaypointsFlow = MutableStateFlow<List<OffRoadWaypoint>>(emptyList())
    val offRoadWaypoints: StateFlow<List<OffRoadWaypoint>> = offRoadWaypointsFlow.asStateFlow()
    private val activeOffRoadWaypointIdFlow = MutableStateFlow<String?>(null)
    val activeOffRoadWaypointId: StateFlow<String?> = activeOffRoadWaypointIdFlow.asStateFlow()
    private val offRoadTrailPointsFlow = MutableStateFlow<List<OffRoadTrailPoint>>(emptyList())
    val offRoadTrailPoints: StateFlow<List<OffRoadTrailPoint>> = offRoadTrailPointsFlow.asStateFlow()
    private val offRoadPeakPitchDegFlow = MutableStateFlow(0f)
    val offRoadPeakPitchDeg: StateFlow<Float> = offRoadPeakPitchDegFlow.asStateFlow()
    private val offRoadPeakRollDegFlow = MutableStateFlow(0f)
    val offRoadPeakRollDeg: StateFlow<Float> = offRoadPeakRollDegFlow.asStateFlow()
    private val offRoadCheckedChecklistIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    val offRoadCheckedChecklistIds: StateFlow<Set<String>> = offRoadCheckedChecklistIdsFlow.asStateFlow()
    private val showSandExitReminderBannerFlow = MutableStateFlow(false)
    val showSandExitReminderBanner: StateFlow<Boolean> = showSandExitReminderBannerFlow.asStateFlow()
    private val offRoadSelectedTerrainFlow = MutableStateFlow(HavalTerrainId.SOFT_SAND)
    val offRoadSelectedTerrain: StateFlow<HavalTerrainId> = offRoadSelectedTerrainFlow.asStateFlow()
    private val offRoadFuelInputModeFlow = MutableStateFlow(OffRoadFuelInputMode.DASHBOARD_RANGE_KM)
    val offRoadFuelInputMode: StateFlow<OffRoadFuelInputMode> = offRoadFuelInputModeFlow.asStateFlow()
    private val offRoadDashboardRangeInitialKmFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_DASHBOARD_RANGE_KM)
    val offRoadDashboardRangeInitialKm: StateFlow<Float> = offRoadDashboardRangeInitialKmFlow.asStateFlow()
    private val offRoadDashboardRangeRemainingKmFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_DASHBOARD_RANGE_KM)
    val offRoadDashboardRangeRemainingKm: StateFlow<Float> = offRoadDashboardRangeRemainingKmFlow.asStateFlow()
    private val offRoadRemainingLitersInitialFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_REMAINING_LITERS)
    val offRoadRemainingLitersInitial: StateFlow<Float> = offRoadRemainingLitersInitialFlow.asStateFlow()
    private val offRoadRemainingLitersFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_REMAINING_LITERS)
    val offRoadRemainingLiters: StateFlow<Float> = offRoadRemainingLitersFlow.asStateFlow()
    private val offRoadFuelAutoDecrementEnabledFlow = MutableStateFlow(true)
    val offRoadFuelAutoDecrementEnabled: StateFlow<Boolean> = offRoadFuelAutoDecrementEnabledFlow.asStateFlow()
    private val offRoadFuelGpsDrivenKmFlow = MutableStateFlow(0f)
    val offRoadFuelGpsDrivenKm: StateFlow<Float> = offRoadFuelGpsDrivenKmFlow.asStateFlow()
    private val offRoadManualFuelPercentFlow = MutableStateFlow(75)
    val offRoadManualFuelPercent: StateFlow<Int> = offRoadManualFuelPercentFlow.asStateFlow()
    private var offRoadManualFuelPercentExact: Float = 75f
    private val offRoadTankLitersFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_HAVAL_H9_TANK_LITERS)
    val offRoadTankLiters: StateFlow<Int> = offRoadTankLitersFlow.asStateFlow()
    private val offRoadFuelMultiplierFlow = MutableStateFlow(SandFuelMultiplier.HEAVY_SAND)
    val offRoadFuelMultiplier: StateFlow<SandFuelMultiplier> = offRoadFuelMultiplierFlow.asStateFlow()
    private val sandExitReminderTracker = SandExitReminderTracker()
    private val offRoadFuelGpsTracker = OffRoadFuelGpsTracker()
    private var lastOffRoadTiltBeepMillis: Long = 0L
    private var lastOffRoadTrailPersistMillis: Long = 0L
    private var lastOffRoadFuelPersistMillis: Long = 0L
    private var lastOffRoadFuelPersistedDrivenKm: Float = 0f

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

    private val apkStatusAction: String = "${application.packageName}.ACTION_APK_INSTALL_STATUS"

    private val toneLock = Any()
    private var toneGenerator: ToneGenerator? = null
    private var alertToneJob: Job? = null
    private var continuousTireAlarmJob: Job? = null
    private var overspeedLingerJob: Job? = null
    private var engineAlertJob: Job? = null
    private var gearboxAlertJob: Job? = null
    private var maintenanceBannerJob: Job? = null
    private var installSessionWatchdogJob: Job? = null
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
    private var foregroundActivityRef: WeakReference<Activity>? = null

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
        appUpdateCheckStateFlow,
        apkInstallStateFlow,
        dismissedUpdateBannerTagFlow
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
        val clockDate = values[5] as ClockDateState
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
            minuteBucket = clockDate.minuteBucket,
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
            clockDate = clockDate,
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
        viewModelScope.launch {
            ApkInstallStatusBus.events.collect { statusIntent ->
                onPackageInstallerStatusBroadcast(statusIntent)
            }
        }
        viewModelScope.launch(Dispatchers.Default) {
            delay(200L)
            observeSpeedAndStreetAlerts()
            observeVehicleSafetyAlerts()
            observeMaintenanceReminders()
            observeObd2Connection()
            observeBackgroundTripTracker()
        }
        viewModelScope.launch(Dispatchers.IO) {
            val initialSettings = prefsRepo.settingsFlow.first()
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
        runStartupAthkarAndSmartCoachSequence()
        startTravelRestMonitor()
        observePeriodicTipsCacheAndAutoRefresh()
        observeOffRoadPersistenceAndTracking()
        observeRoadHazardRadar()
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
                if (sandExitReminderTracker.onSample(thresholds.sandTireModeEnabled, telemetry.speedKmh, now)) {
                    showSandExitReminderBannerFlow.value = true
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
                }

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
        obd2Manager.disconnect(userInitiated = true)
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

    // In-App GitHub Auto-Updater (shared between Home Cockpit alert banner & Settings card)
    fun checkForAppUpdates(silentIfError: Boolean = false) {
        if (appUpdateCheckStateFlow.value is UpdateCheckState.Checking) return
        if (!silentIfError) {
            appUpdateCheckStateFlow.value = UpdateCheckState.Checking
        }
        viewModelScope.launch {
            val result = AppUpdateChecker.checkLatestRelease(
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE
            )
            if (silentIfError && result is UpdateCheckState.Error && appUpdateCheckStateFlow.value is UpdateCheckState.Idle) {
                return@launch
            }
            appUpdateCheckStateFlow.value = result
        }
    }

    fun setForegroundActivity(activity: Activity?) {
        foregroundActivityRef = activity?.let(::WeakReference)
    }

    private fun resolveLaunchContext(): Context {
        val act = foregroundActivityRef?.get()
        return if (act != null && !act.isFinishing && !act.isDestroyed) {
            act
        } else {
            getApplication<Application>()
        }
    }

    fun triggerOneTapAppUpdate(
        preferredUrl: String? = null,
        checkFirstIfNeeded: Boolean = false
    ) {
        if (apkInstallStateFlow.value is ApkInstallUiState.Downloading) return
        val cachedReady = when (val cur = apkInstallStateFlow.value) {
            is ApkInstallUiState.NeedsInstallPermission -> cur.readyApk
            is ApkInstallUiState.Installing -> cur.readyApk
            else -> null
        }
        if (!checkFirstIfNeeded &&
            cachedReady != null &&
            cachedReady.apkFile.exists() &&
            cachedReady.apkFile.length() > 1_000_000L
        ) {
            val latestAvailableCode = (appUpdateCheckStateFlow.value as? UpdateCheckState.UpdateAvailable)?.latestVersionCode
            if (latestAvailableCode == null || cachedReady.versionCode >= latestAvailableCode) {
                launchReadyApkInstall(cachedReady)
                return
            }
        }

        viewModelScope.launch {
            var targetUrl = preferredUrl
            if (checkFirstIfNeeded && targetUrl == null) {
                appUpdateCheckStateFlow.value = UpdateCheckState.Checking
                val checked = AppUpdateChecker.checkLatestRelease(
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE
                )
                appUpdateCheckStateFlow.value = checked
                when (checked) {
                    is UpdateCheckState.UpdateAvailable -> {
                        if (cachedReady != null &&
                            cachedReady.apkFile.exists() &&
                            cachedReady.apkFile.length() > 1_000_000L &&
                            checked.latestVersionCode != null &&
                            cachedReady.versionCode >= checked.latestVersionCode
                        ) {
                            launchReadyApkInstall(cachedReady)
                            return@launch
                        }
                        targetUrl = checked.apkDownloadUrl
                    }
                    else -> {
                        if (apkInstallStateFlow.value is ApkInstallUiState.Failed) {
                            apkInstallStateFlow.value = ApkInstallUiState.Idle
                        }
                        return@launch
                    }
                }
            } else if (targetUrl == null) {
                targetUrl = (appUpdateCheckStateFlow.value as? UpdateCheckState.UpdateAvailable)?.apkDownloadUrl
                    ?: (appUpdateCheckStateFlow.value as? UpdateCheckState.UpToDate)?.apkDownloadUrl
            }

            apkInstallStateFlow.value = ApkInstallUiState.Downloading(0L, -1L)
            val appCtx = getApplication<Application>()
            when (
                val result = AppUpdateChecker.downloadAndVerifyApk(
                    context = appCtx,
                    preferredUrl = targetUrl,
                    onProgress = { downloaded, total ->
                        if (apkInstallStateFlow.value is ApkInstallUiState.Downloading) {
                            apkInstallStateFlow.value = ApkInstallUiState.Downloading(downloaded, total)
                        }
                    }
                )
            ) {
                is ApkDownloadResult.Failed -> {
                    apkInstallStateFlow.value = ApkInstallUiState.Failed(result.messageAr, readyApk = null)
                }
                is ApkDownloadResult.ReadyToInstall -> {
                    launchReadyApkInstall(result)
                }
            }
        }
    }

    fun launchReadyApkInstall(readyApk: ApkDownloadResult.ReadyToInstall) {
        val appCtx = getApplication<Application>()
        if (!readyApk.isSignatureCompatible) {
            installSessionWatchdogJob?.cancel()
            viewModelScope.launch {
                val savedName = AppUpdateInstaller.exportApkToDownloads(
                    context = appCtx,
                    apkFile = readyApk.apkFile,
                    displayFileName = "car-launcher-v${readyApk.versionName}-b${readyApk.versionCode}.apk"
                )
                val sigDetails = buildString {
                    append("تعارض في التوقيع الرقمي")
                    if (!readyApk.installedSigPrefix.isNullOrBlank() && !readyApk.archiveSigPrefix.isNullOrBlank()) {
                        append(" (المثبّت: ${readyApk.installedSigPrefix} ≠ التحديث: ${readyApk.archiveSigPrefix})")
                    }
                    append(". ")
                    if (savedName != null) {
                        append("تم حفظ ملف التحديث ($savedName) في مجلد التنزيلات (Downloads) — احذف النسخة الحالية مرة واحدة ثم ثبّته من التنزيلات، وبعدها تتثبت التحديثات القادمة تلقائياً بدون حذف.")
                    } else {
                        append("احذف النسخة الحالية مرة واحدة فقط ثم ثبّت النسخة الجديدة، وبعدها تتثبت التحديثات القادمة تلقائياً بدون حذف.")
                    }
                }
                apkInstallStateFlow.value = ApkInstallUiState.Failed(
                    messageAr = sigDetails,
                    readyApk = readyApk,
                    isSignatureConflict = true
                )
            }
            return
        }
        if (!AppUpdateInstaller.canRequestPackageInstalls(appCtx)) {
            apkInstallStateFlow.value = ApkInstallUiState.NeedsInstallPermission(readyApk)
            return
        }
        apkInstallStateFlow.value = ApkInstallUiState.Installing(readyApk)
        installSessionWatchdogJob?.cancel()
        viewModelScope.launch {
            val sessionResult = AppUpdateInstaller.installViaPackageInstallerSession(
                context = appCtx,
                apkFile = readyApk.apkFile,
                statusAction = apkStatusAction
            )
            if (sessionResult.isSuccess) {
                installSessionWatchdogJob?.cancel()
                installSessionWatchdogJob = viewModelScope.launch {
                    delay(5_000L)
                    val cur = apkInstallStateFlow.value
                    if (cur is ApkInstallUiState.Installing && cur.readyApk.apkFile == readyApk.apkFile) {
                        val fallback = AppUpdateInstaller.installViaFileProviderIntent(
                            context = appCtx,
                            apkFile = readyApk.apkFile,
                            launchContext = resolveLaunchContext()
                        )
                        if (fallback.isFailure) {
                            apkInstallStateFlow.value = ApkInstallUiState.Failed(
                                messageAr = "تعذر فتح نافذة تثبيت التطبيق على الشاشة.",
                                readyApk = readyApk
                            )
                        }
                    }
                }
            } else {
                installSessionWatchdogJob?.cancel()
                val intentFallback = AppUpdateInstaller.installViaFileProviderIntent(
                    context = appCtx,
                    apkFile = readyApk.apkFile,
                    launchContext = resolveLaunchContext()
                )
                if (intentFallback.isFailure) {
                    apkInstallStateFlow.value = ApkInstallUiState.Failed(
                        messageAr = "تعذر تشغيل مثبّت التطبيق على الشاشة: ${intentFallback.exceptionOrNull()?.localizedMessage ?: "خطأ غير معروف"}",
                        readyApk = readyApk
                    )
                }
            }
        }
    }

    fun installPendingApkViaSystemChooser(readyApk: ApkDownloadResult.ReadyToInstall) {
        installSessionWatchdogJob?.cancel()
        val appCtx = getApplication<Application>()
        apkInstallStateFlow.value = ApkInstallUiState.Installing(readyApk)
        val res = AppUpdateInstaller.installViaFileProviderIntent(
            context = appCtx,
            apkFile = readyApk.apkFile,
            launchContext = resolveLaunchContext()
        )
        if (res.isFailure) {
            apkInstallStateFlow.value = ApkInstallUiState.Failed(
                messageAr = "تعذر فتح المثبّت البديل: ${res.exceptionOrNull()?.localizedMessage ?: "خطأ"}",
                readyApk = readyApk
            )
        }
    }

    fun resumePendingInstallIfPermitted() {
        val appCtx = getApplication<Application>()
        val pending = apkInstallStateFlow.value as? ApkInstallUiState.NeedsInstallPermission ?: return
        if (AppUpdateInstaller.canRequestPackageInstalls(appCtx)) {
            launchReadyApkInstall(pending.readyApk)
        }
    }

    fun onPackageInstallerStatusBroadcast(intent: Intent) {
        installSessionWatchdogJob?.cancel()
        val appCtx = getApplication<Application>()
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val currentApk = when (val cur = apkInstallStateFlow.value) {
            is ApkInstallUiState.Installing -> cur.readyApk
            is ApkInstallUiState.NeedsInstallPermission -> cur.readyApk
            is ApkInstallUiState.Failed -> cur.readyApk
            else -> null
        }

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                val safeConfirmIntent = confirmIntent?.takeIf {
                    AppUpdateInstaller.isSafePackageInstallerPromptIntent(appCtx, it)
                }?.let { verified ->
                    Intent(verified).apply {
                        removeFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    }
                }
                if (safeConfirmIntent != null) {
                    val fgActivity = foregroundActivityRef?.get()?.takeUnless { it.isFinishing || it.isDestroyed }
                    val launched = if (fgActivity != null) {
                        runCatching { fgActivity.startActivity(Intent(safeConfirmIntent)) }
                    } else {
                        Result.failure(IllegalStateException("no_foreground_activity"))
                    }
                    val finalLaunched = if (launched.isSuccess) {
                        launched
                    } else {
                        val newTaskIntent = Intent(safeConfirmIntent).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { appCtx.startActivity(newTaskIntent) }
                    }
                    if (finalLaunched.isFailure && currentApk != null) {
                        val fallback = AppUpdateInstaller.installViaFileProviderIntent(
                            context = appCtx,
                            apkFile = currentApk.apkFile,
                            launchContext = resolveLaunchContext()
                        )
                        if (fallback.isFailure) {
                            apkInstallStateFlow.value = ApkInstallUiState.Failed(
                                messageAr = "تعذر فتح نافذة تأكيد التثبيت على الشاشة.",
                                readyApk = currentApk
                            )
                        }
                    }
                } else if (currentApk != null) {
                    val fallback = AppUpdateInstaller.installViaFileProviderIntent(
                        context = appCtx,
                        apkFile = currentApk.apkFile,
                        launchContext = resolveLaunchContext()
                    )
                    if (fallback.isFailure) {
                        apkInstallStateFlow.value = ApkInstallUiState.Failed(
                            messageAr = "تعذر التحقق من نافذة التثبيت التلقائي على الشاشة.",
                            readyApk = currentApk
                        )
                    }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                apkInstallStateFlow.value = ApkInstallUiState.Success
            }

            else -> {
                val isConflict = AppUpdateInstaller.isSignatureConflictStatus(status, statusMessage)
                if (isConflict && currentApk != null) {
                    viewModelScope.launch {
                        val savedName = AppUpdateInstaller.exportApkToDownloads(
                            context = appCtx,
                            apkFile = currentApk.apkFile,
                            displayFileName = "car-launcher-v${currentApk.versionName}-b${currentApk.versionCode}.apk"
                        )
                        val msg = if (savedName != null) {
                            "تعارض في التوقيع الرقمي: تم حفظ التحديث ($savedName) في مجلد التنزيلات (Downloads). احذف النسخة الحالية مرة واحدة ثم ثبّت الملف المحفوظ، وبعدها تتثبت التحديثات القادمة مباشرة بدون حذف."
                        } else {
                            AppUpdateInstaller.mapPackageInstallerStatusToMessageAr(status, statusMessage)
                        }
                        apkInstallStateFlow.value = ApkInstallUiState.Failed(
                            messageAr = msg,
                            readyApk = currentApk,
                            isSignatureConflict = true
                        )
                    }
                } else {
                    apkInstallStateFlow.value = ApkInstallUiState.Failed(
                        messageAr = AppUpdateInstaller.mapPackageInstallerStatusToMessageAr(status, statusMessage),
                        readyApk = currentApk,
                        isSignatureConflict = isConflict
                    )
                }
            }
        }
    }

    fun dismissHomeUpdateBanner() {
        val avail = appUpdateCheckStateFlow.value as? UpdateCheckState.UpdateAvailable
        if (avail != null) {
            dismissedUpdateBannerTagFlow.value = avail.releaseTag
        }
        val curInstall = apkInstallStateFlow.value
        if (curInstall is ApkInstallUiState.Failed || curInstall is ApkInstallUiState.Success) {
            apkInstallStateFlow.value = ApkInstallUiState.Idle
        }
    }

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

    fun openSmartLibrary(initialItem: SmartAdviceItem? = null) {
        if (initialItem != null) {
            selectedSmartAdviceFlow.value = initialItem
            dismissSmartBanner()
        }
        isSmartLibraryOpenFlow.value = true
        refreshPeriodicSmartTips(force = false)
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
        val tel = current.telemetry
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
                            modelUsed = modelUsed.ifBlank { "gemini-4-hydrogen" }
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
                            modelUsed = settings.periodicTipsModelUsed.ifBlank { "gemini-4-hydrogen" }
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
        val tel = current.telemetry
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
            vinCountry = current.settings.vinDecodedCountry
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
            }
        }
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
            obdDtcScanStateFlow.value = result.fold(
                onSuccess = { (stored, pending) ->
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
    // Feature 2: Off-Road Mode Calibration & Offline Camp/Car Waypoint
    // =========================================================================

    fun calibrateOffRoadTiltNow() {
        val tel = telemetryManager.state.value
        viewModelScope.launch {
            prefsRepo.setOffRoadCalibration(tel.pitchDeg, tel.rollDeg)
        }
    }

    fun resetOffRoadCalibration() {
        viewModelScope.launch {
            prefsRepo.setOffRoadCalibration(0f, 0f)
        }
    }

    fun cycleOffRoadInclinometerMountMode(): String {
        val next = telemetryManager.state.value.inclinometerMountMode.next()
        setOffRoadInclinometerMountMode(next)
        return next.labelAr
    }

    fun setOffRoadInclinometerMountMode(mode: InclinometerMountMode) {
        telemetryManager.setInclinometerMountMode(mode)
        viewModelScope.launch {
            prefsRepo.setOffRoadCalibration(0f, 0f)
        }
    }

    fun setOffRoadInclinometerPreferredMode(mode: InclinometerPreferredMode) {
        telemetryManager.setInclinometerPreferredMode(mode)
    }

    fun setOffRoadAntiVibrationTiltFilter(enabled: Boolean) {
        telemetryManager.setAntiVibrationTiltFilterEnabled(enabled)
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

    fun disconnectBluetoothTiltDevice() {
        bluetoothTiltSensorManager.disconnect()
    }

    fun saveCurrentLocationAsCamp(labelAr: String = "موقع المخيم / السيارة"): Boolean {
        val tel = telemetryManager.state.value
        val lat = tel.latitude
        val lon = tel.longitude
        if (lat == null || lon == null || !lat.isFinite() || !lon.isFinite()) {
            return false
        }
        viewModelScope.launch {
            prefsRepo.setCampWaypoint(lat, lon, labelAr)
        }
        return true
    }

    fun clearSavedCampLocation() {
        viewModelScope.launch { prefsRepo.clearCampWaypoint() }
    }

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

    private fun observeOffRoadPersistenceAndTracking() {
        viewModelScope.launch(Dispatchers.IO) {
            val initial = prefsRepo.settingsFlow.first()
            val parsedWaypoints = OffRoadNavigationMath.deserializeWaypoints(initial.offRoadWaypointsJson)
            val hydratedWaypoints = if (parsedWaypoints.isNotEmpty()) {
                parsedWaypoints
            } else if (initial.campLatitude != null && initial.campLongitude != null) {
                listOf(
                    OffRoadWaypoint(
                        id = "camp_legacy",
                        labelAr = initial.campLabelAr,
                        presetId = OffRoadWaypointPreset.CAMP.id,
                        latitude = initial.campLatitude,
                        longitude = initial.campLongitude,
                        savedAtMillis = System.currentTimeMillis()
                    )
                )
            } else {
                emptyList()
            }
            offRoadWaypointsFlow.value = hydratedWaypoints
            activeOffRoadWaypointIdFlow.value = hydratedWaypoints.firstOrNull()?.id
            offRoadTrailPointsFlow.value = OffRoadNavigationMath.deserializeTrailPoints(initial.offRoadTrailJson)
            offRoadFuelInputModeFlow.value = OffRoadFuelInputMode.fromId(initial.offRoadFuelInputModeId)
            offRoadDashboardRangeInitialKmFlow.value = initial.offRoadDashboardRangeInitialKm
            offRoadDashboardRangeRemainingKmFlow.value = initial.offRoadDashboardRangeRemainingKm
            offRoadRemainingLitersInitialFlow.value = initial.offRoadRemainingLitersInitial
            offRoadRemainingLitersFlow.value = initial.offRoadRemainingLiters
            offRoadManualFuelPercentFlow.value = initial.offRoadManualFuelPercent
            offRoadManualFuelPercentExact = initial.offRoadManualFuelPercent.toFloat()
            offRoadTankLitersFlow.value = initial.offRoadTankLiters
            offRoadFuelMultiplierFlow.value = SandFuelMultiplier.fromId(initial.offRoadFuelMultiplierId)
            offRoadFuelAutoDecrementEnabledFlow.value = initial.offRoadFuelAutoDecrementEnabled
            offRoadFuelGpsDrivenKmFlow.value = initial.offRoadFuelGpsDrivenKm
            lastOffRoadFuelPersistedDrivenKm = initial.offRoadFuelGpsDrivenKm
        }

        viewModelScope.launch(Dispatchers.Default) {
            combine(
                telemetryManager.state,
                prefsRepo.settingsFlow.map { s ->
                    listOf(
                        s.offRoadPitchOffsetDeg,
                        s.offRoadRollOffsetDeg,
                        s.offRoadTiltAudioAlarmEnabled,
                        s.offRoadTrailRecordingEnabled
                    )
                }.distinctUntilChanged(),
                isOffRoadModeActiveFlow
            ) { telemetry, cfg, offRoadActive ->
                Triple(telemetry, cfg, offRoadActive)
            }.collect { (telemetry, cfg, offRoadActive) ->
                val pitchOffset = cfg[0] as Float
                val rollOffset = cfg[1] as Float
                val tiltAlarmEnabled = cfg[2] as Boolean
                val trailRecording = cfg[3] as Boolean
                val now = System.currentTimeMillis()

                val calPitch = abs(OffRoadNavigationMath.clampTiltDeg(telemetry.pitchDeg - pitchOffset))
                val calRoll = abs(OffRoadNavigationMath.clampTiltDeg(telemetry.rollDeg - rollOffset))
                if (calPitch > offRoadPeakPitchDegFlow.value) {
                    offRoadPeakPitchDegFlow.value = calPitch
                }
                if (calRoll > offRoadPeakRollDegFlow.value) {
                    offRoadPeakRollDegFlow.value = calRoll
                }

                // Audio danger warning when active in Off-Road mode and tilt >= 25 deg
                if (offRoadActive && tiltAlarmEnabled && maxOf(calPitch, calRoll) >= 25f) {
                    if (now - lastOffRoadTiltBeepMillis >= 4_000L) {
                        lastOffRoadTiltBeepMillis = now
                        playShortOffRoadWarningBeep()
                    }
                }

                // 100% Offline GPS Breadcrumb Trail recording (every >= 15 meters)
                if (trailRecording) {
                    val lat = telemetry.latitude
                    val lon = telemetry.longitude
                    if (lat != null && lon != null && OffRoadNavigationMath.shouldAppendTrailPoint(offRoadTrailPointsFlow.value, lat, lon)) {
                        val updated = OffRoadNavigationMath.appendTrailPointBounded(
                            points = offRoadTrailPointsFlow.value,
                            point = OffRoadTrailPoint(
                                latitude = lat,
                                longitude = lon,
                                altitudeMeters = telemetry.altitudeMeters,
                                timestampMillis = now
                            )
                        )
                        offRoadTrailPointsFlow.value = updated
                        if (now - lastOffRoadTrailPersistMillis >= 6_000L || updated.size <= 2) {
                            lastOffRoadTrailPersistMillis = now
                            val json = OffRoadNavigationMath.serializeTrailPoints(updated)
                            viewModelScope.launch(Dispatchers.IO) {
                                prefsRepo.saveOffRoadTrailJson(json)
                            }
                        }
                    }
                }

                // Automatic GPS fuel decrement while driving off-road (when not connected to live OBD-II)
                val shouldAutoDecrementFuel = !telemetry.isObdConnected &&
                    offRoadFuelAutoDecrementEnabledFlow.value &&
                    (offRoadActive || trailRecording)
                if (shouldAutoDecrementFuel) {
                    val lat = telemetry.latitude
                    val lon = telemetry.longitude
                    if (lat != null && lon != null) {
                        val step = offRoadFuelGpsTracker.onGpsFix(
                            latitude = lat,
                            longitude = lon,
                            speedKmh = telemetry.speedKmh,
                            multiplier = offRoadFuelMultiplierFlow.value,
                            tankLiters = offRoadTankLitersFlow.value,
                            timestampMillis = now
                        )
                        if (step != null) {
                            val newDrivenKm = offRoadFuelGpsDrivenKmFlow.value + step.deltaRealKm
                            val newRemainingDashKm = (offRoadDashboardRangeRemainingKmFlow.value - step.roadEquivalentBurnedKm)
                                .coerceIn(0f, OffRoadFuelGuardCalculator.MAX_DASHBOARD_RANGE_KM)
                            val newRemainingLiters = (offRoadRemainingLitersFlow.value - step.litersBurned)
                                .coerceIn(0f, OffRoadFuelGuardCalculator.MAX_REMAINING_LITERS)
                            offRoadManualFuelPercentExact = (offRoadManualFuelPercentExact - step.burnedTankPercent)
                                .coerceIn(0f, 100f)
                            val newManualPct = offRoadManualFuelPercentExact.roundToInt().coerceIn(0, 100)

                            offRoadFuelGpsDrivenKmFlow.value = newDrivenKm
                            offRoadDashboardRangeRemainingKmFlow.value = newRemainingDashKm
                            offRoadRemainingLitersFlow.value = newRemainingLiters
                            offRoadManualFuelPercentFlow.value = newManualPct

                            val movedEnough = (newDrivenKm - lastOffRoadFuelPersistedDrivenKm) >= 0.5f
                            val timeElapsed = (now - lastOffRoadFuelPersistMillis) >= 8_000L
                            if (movedEnough || timeElapsed) {
                                lastOffRoadFuelPersistMillis = now
                                lastOffRoadFuelPersistedDrivenKm = newDrivenKm
                                viewModelScope.launch(Dispatchers.IO) {
                                    prefsRepo.saveOffRoadFuelState(
                                        dashboardRangeRemainingKm = newRemainingDashKm,
                                        remainingLiters = newRemainingLiters,
                                        manualFuelPercent = newManualPct,
                                        gpsDrivenKm = newDrivenKm
                                    )
                                }
                            }
                        }
                    }
                } else {
                    offRoadFuelGpsTracker.reset()
                }
            }
        }
    }

    fun setOffRoadModeActive(active: Boolean) {
        isOffRoadModeActiveFlow.value = active
    }

    fun setOffRoadSandTireModeEnabled(enabled: Boolean) {
        if (!enabled) {
            sandExitReminderTracker.reset()
            showSandExitReminderBannerFlow.value = false
        }
        viewModelScope.launch { prefsRepo.setOffRoadSandTireModeEnabled(enabled) }
    }

    fun setOffRoadNightVisionEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setOffRoadNightVisionEnabled(enabled) }
    }

    fun setOffRoadTiltAudioAlarmEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setOffRoadTiltAudioAlarmEnabled(enabled) }
    }

    fun resetOffRoadPeakTilt() {
        offRoadPeakPitchDegFlow.value = 0f
        offRoadPeakRollDegFlow.value = 0f
    }

    fun saveOffRoadWaypointPreset(preset: OffRoadWaypointPreset): Boolean {
        val tel = telemetryManager.state.value
        val lat = tel.latitude
        val lon = tel.longitude
        if (lat == null || lon == null || !lat.isFinite() || !lon.isFinite()) {
            return false
        }
        val now = System.currentTimeMillis()
        val existingCount = offRoadWaypointsFlow.value.count { it.presetId == preset.id }
        val label = if (existingCount == 0) preset.labelAr else "${preset.labelAr} #${existingCount + 1}"
        val newWp = OffRoadWaypoint(
            id = "${preset.id}_$now",
            labelAr = label,
            presetId = preset.id,
            latitude = lat,
            longitude = lon,
            savedAtMillis = now
        )
        val updated = (listOf(newWp) + offRoadWaypointsFlow.value).take(OffRoadNavigationMath.MAX_SAVED_WAYPOINTS)
        offRoadWaypointsFlow.value = updated
        activeOffRoadWaypointIdFlow.value = newWp.id
        val json = OffRoadNavigationMath.serializeWaypoints(updated)
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadWaypointsJson(json)
            prefsRepo.setCampWaypoint(lat, lon, label)
        }
        return true
    }

    fun addCustomOffRoadWaypoint(labelAr: String, latitude: Double, longitude: Double): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
        val now = System.currentTimeMillis()
        val cleanLabel = labelAr.trim().take(40).ifBlank { "إحداثية خويّك" }
        val newWp = OffRoadWaypoint(
            id = "custom_$now",
            labelAr = cleanLabel,
            presetId = OffRoadWaypointPreset.CUSTOM.id,
            latitude = latitude,
            longitude = longitude,
            savedAtMillis = now
        )
        val updated = (listOf(newWp) + offRoadWaypointsFlow.value).take(OffRoadNavigationMath.MAX_SAVED_WAYPOINTS)
        offRoadWaypointsFlow.value = updated
        activeOffRoadWaypointIdFlow.value = newWp.id
        val json = OffRoadNavigationMath.serializeWaypoints(updated)
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadWaypointsJson(json)
            prefsRepo.setCampWaypoint(latitude, longitude, cleanLabel)
        }
        return true
    }

    fun setOffRoadSelectedTerrain(terrain: HavalTerrainId) {
        offRoadSelectedTerrainFlow.value = terrain
    }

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

    fun setOffRoadFuelInputMode(mode: OffRoadFuelInputMode) {
        offRoadFuelInputModeFlow.value = mode
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(inputModeId = mode.id)
        }
    }

    fun setOffRoadDashboardRangeKm(rangeKm: Float, resetGpsCounter: Boolean = true) {
        val clamped = rangeKm.takeIf { it.isFinite() }
            ?.coerceIn(0f, OffRoadFuelGuardCalculator.MAX_DASHBOARD_RANGE_KM)
            ?: OffRoadFuelGuardCalculator.DEFAULT_DASHBOARD_RANGE_KM
        offRoadDashboardRangeInitialKmFlow.value = clamped
        offRoadDashboardRangeRemainingKmFlow.value = clamped
        if (resetGpsCounter) {
            offRoadFuelGpsDrivenKmFlow.value = 0f
            lastOffRoadFuelPersistedDrivenKm = 0f
            offRoadFuelGpsTracker.reset()
        }
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(
                inputModeId = OffRoadFuelInputMode.DASHBOARD_RANGE_KM.id,
                dashboardRangeInitialKm = clamped,
                dashboardRangeRemainingKm = clamped,
                gpsDrivenKm = if (resetGpsCounter) 0f else offRoadFuelGpsDrivenKmFlow.value
            )
        }
        offRoadFuelInputModeFlow.value = OffRoadFuelInputMode.DASHBOARD_RANGE_KM
    }

    fun adjustOffRoadDashboardRangeKm(deltaKm: Float) {
        val next = (offRoadDashboardRangeRemainingKmFlow.value + deltaKm)
            .coerceIn(0f, OffRoadFuelGuardCalculator.MAX_DASHBOARD_RANGE_KM)
        val nextInitial = maxOf(offRoadDashboardRangeInitialKmFlow.value, next)
        offRoadDashboardRangeRemainingKmFlow.value = next
        offRoadDashboardRangeInitialKmFlow.value = nextInitial
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(
                dashboardRangeInitialKm = nextInitial,
                dashboardRangeRemainingKm = next
            )
        }
    }

    fun setOffRoadRemainingLiters(liters: Float, resetGpsCounter: Boolean = true) {
        val clamped = liters.takeIf { it.isFinite() }
            ?.coerceIn(0f, OffRoadFuelGuardCalculator.MAX_REMAINING_LITERS)
            ?: OffRoadFuelGuardCalculator.DEFAULT_REMAINING_LITERS
        offRoadRemainingLitersInitialFlow.value = clamped
        offRoadRemainingLitersFlow.value = clamped
        offRoadFuelInputModeFlow.value = OffRoadFuelInputMode.REMAINING_LITERS
        if (resetGpsCounter) {
            offRoadFuelGpsDrivenKmFlow.value = 0f
            lastOffRoadFuelPersistedDrivenKm = 0f
            offRoadFuelGpsTracker.reset()
        }
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(
                inputModeId = OffRoadFuelInputMode.REMAINING_LITERS.id,
                remainingLitersInitial = clamped,
                remainingLiters = clamped,
                gpsDrivenKm = if (resetGpsCounter) 0f else offRoadFuelGpsDrivenKmFlow.value
            )
        }
    }

    fun adjustOffRoadRemainingLiters(deltaLiters: Float) {
        val next = (offRoadRemainingLitersFlow.value + deltaLiters)
            .coerceIn(0f, OffRoadFuelGuardCalculator.MAX_REMAINING_LITERS)
        val nextInitial = maxOf(offRoadRemainingLitersInitialFlow.value, next)
        offRoadRemainingLitersFlow.value = next
        offRoadRemainingLitersInitialFlow.value = nextInitial
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(
                remainingLitersInitial = nextInitial,
                remainingLiters = next
            )
        }
    }

    fun setOffRoadFuelAutoDecrementEnabled(enabled: Boolean) {
        offRoadFuelAutoDecrementEnabledFlow.value = enabled
        if (!enabled) offRoadFuelGpsTracker.reset()
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(autoDecrementEnabled = enabled)
        }
    }

    fun setOffRoadManualFuelPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        offRoadManualFuelPercentFlow.value = clamped
        offRoadManualFuelPercentExact = clamped.toFloat()
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(manualFuelPercent = clamped)
        }
    }

    fun setOffRoadTankLiters(liters: Int) {
        val clamped = liters.coerceIn(40, 180)
        offRoadTankLitersFlow.value = clamped
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(tankLiters = clamped)
        }
    }

    fun setOffRoadFuelMultiplier(multiplier: SandFuelMultiplier) {
        offRoadFuelMultiplierFlow.value = multiplier
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(multiplierId = multiplier.id)
        }
    }

    fun selectActiveOffRoadWaypoint(id: String) {
        if (offRoadWaypointsFlow.value.any { it.id == id }) {
            activeOffRoadWaypointIdFlow.value = id
        }
    }

    fun deleteOffRoadWaypoint(id: String) {
        val updated = offRoadWaypointsFlow.value.filterNot { it.id == id }
        offRoadWaypointsFlow.value = updated
        if (activeOffRoadWaypointIdFlow.value == id) {
            activeOffRoadWaypointIdFlow.value = updated.firstOrNull()?.id
        }
        val json = OffRoadNavigationMath.serializeWaypoints(updated)
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadWaypointsJson(json)
            if (updated.isEmpty()) {
                prefsRepo.clearCampWaypoint()
            }
        }
    }

    fun setOffRoadTrailRecordingEnabled(enabled: Boolean) {
        if (enabled && offRoadTrailPointsFlow.value.isEmpty()) {
            val tel = telemetryManager.state.value
            val lat = tel.latitude
            val lon = tel.longitude
            if (lat != null && lon != null && lat.isFinite() && lon.isFinite()) {
                val seeded = listOf(
                    OffRoadTrailPoint(
                        latitude = lat,
                        longitude = lon,
                        altitudeMeters = tel.altitudeMeters,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
                offRoadTrailPointsFlow.value = seeded
                val json = OffRoadNavigationMath.serializeTrailPoints(seeded)
                viewModelScope.launch(Dispatchers.IO) { prefsRepo.saveOffRoadTrailJson(json) }
            }
        } else if (!enabled && offRoadTrailPointsFlow.value.isNotEmpty()) {
            val json = OffRoadNavigationMath.serializeTrailPoints(offRoadTrailPointsFlow.value)
            viewModelScope.launch(Dispatchers.IO) { prefsRepo.saveOffRoadTrailJson(json) }
        }
        viewModelScope.launch { prefsRepo.setOffRoadTrailRecordingEnabled(enabled) }
    }

    fun clearOffRoadTrail() {
        offRoadTrailPointsFlow.value = emptyList()
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.setOffRoadTrailRecordingEnabled(false)
            prefsRepo.saveOffRoadTrailJson("")
        }
    }

    fun targetOffRoadTrailStartAsWaypoint(): Boolean {
        val start = offRoadTrailPointsFlow.value.firstOrNull() ?: return false
        val startId = "trail_start_pin"
        val startWp = OffRoadWaypoint(
            id = startId,
            labelAr = "بداية مسار العودة",
            presetId = OffRoadWaypointPreset.ASPHALT_ENTRY.id,
            latitude = start.latitude,
            longitude = start.longitude,
            savedAtMillis = start.timestampMillis
        )
        val filtered = offRoadWaypointsFlow.value.filterNot { it.id == startId }
        val updated = (listOf(startWp) + filtered).take(OffRoadNavigationMath.MAX_SAVED_WAYPOINTS)
        offRoadWaypointsFlow.value = updated
        activeOffRoadWaypointIdFlow.value = startId
        val json = OffRoadNavigationMath.serializeWaypoints(updated)
        viewModelScope.launch(Dispatchers.IO) { prefsRepo.saveOffRoadWaypointsJson(json) }
        return true
    }

    fun toggleOffRoadChecklistItem(id: String) {
        val cur = offRoadCheckedChecklistIdsFlow.value
        offRoadCheckedChecklistIdsFlow.value = if (id in cur) cur - id else cur + id
    }

    fun resetOffRoadChecklist() {
        offRoadCheckedChecklistIdsFlow.value = emptySet()
    }

    fun dismissSandExitReminderBanner() {
        showSandExitReminderBannerFlow.value = false
    }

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
                    speedKmh = current.telemetry.speedKmh,
                    deltaSeconds = 30L,
                    enabled = s.travelRestReminderEnabled,
                    intervalMinutes = s.travelRestIntervalMinutes
                )
                if (shouldAlert && activeSmartBannerFlow.value == null) {
                    val mins = travelRestTracker.continuousDrivingMinutes()
                    showSmartBanner(
                        SmartCoachBannerState(
                            id = "travel_rest_$nowElapsed",
                            isAthkar = false,
                            titleAr = "تذكير الاستراحة على السفر ☕",
                            shortTextAr = "مضى أكثر من $mins دقيقة من القيادة المتواصلة — يُنصح بالتوقف 10 دقائق للراحة والقهوة وتجديد النشاط.",
                            durationMs = 9_500L
                        )
                    )
                }
            }
        }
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
        screenOnAthkarJob?.cancel()
        delayedHomeExitWatcherJob?.cancel()
        quickHazardCaptureDismissJob?.cancel()
        alertToneJob?.cancel()
        continuousTireAlarmJob?.cancel()
        overspeedLingerJob?.cancel()
        engineAlertJob?.cancel()
        gearboxAlertJob?.cancel()
        maintenanceBannerJob?.cancel()
        installSessionWatchdogJob?.cancel()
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
