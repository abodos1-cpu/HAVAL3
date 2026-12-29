package com.example.data.telemetry

import com.example.data.preferences.CockpitPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class InclinometerCalibrationState(
    val isCalibrating: Boolean = false,
    val progress: Float = 0f,
    val sampleCount: Int = 0,
    val statusTextAr: String = ""
)

/**
 * Self-contained controller for Off-Road 4x4 state and calculations:
 * waypoints, offline GPS breadcrumb trail, fuel guard tracking, incline peaks,
 * 2-second averaged 3D/angular calibration, sand-exit deflation reminder, and checklist state.
 */
class OffRoadStateController(
    private val scope: CoroutineScope,
    private val prefsRepo: CockpitPreferencesRepository,
    private val telemetryState: StateFlow<VehicleTelemetryState>,
    private val onPlayTiltWarningBeep: () -> Unit,
    private val onSandExitReminderTriggered: () -> Unit,
    private val provideLatestDisplayGravityVector: () -> FloatArray? = { null },
    private val onApply3DCalibrationToTelemetry: (Float, Float, Float) -> Unit = { _, _, _ -> },
    private val onTiltDangerAlert: (TiltDangerKind) -> Unit = { onPlayTiltWarningBeep() }
) {
    private val isOffRoadModeActiveFlow = MutableStateFlow(false)

    private val calibrationStateFlow = MutableStateFlow(InclinometerCalibrationState())
    val calibrationState: StateFlow<InclinometerCalibrationState> = calibrationStateFlow.asStateFlow()
    private var calibrationJob: Job? = null

    private val waypointsFlow = MutableStateFlow<List<OffRoadWaypoint>>(emptyList())
    val waypoints: StateFlow<List<OffRoadWaypoint>> = waypointsFlow.asStateFlow()

    private val activeWaypointIdFlow = MutableStateFlow<String?>(null)
    val activeWaypointId: StateFlow<String?> = activeWaypointIdFlow.asStateFlow()

    private val trailPointsFlow = MutableStateFlow<List<OffRoadTrailPoint>>(emptyList())
    val trailPoints: StateFlow<List<OffRoadTrailPoint>> = trailPointsFlow.asStateFlow()

    private val peakPitchDegFlow = MutableStateFlow(0f)
    val peakPitchDeg: StateFlow<Float> = peakPitchDegFlow.asStateFlow()

    private val peakRollDegFlow = MutableStateFlow(0f)
    val peakRollDeg: StateFlow<Float> = peakRollDegFlow.asStateFlow()

    private val checkedChecklistIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    val checkedChecklistIds: StateFlow<Set<String>> = checkedChecklistIdsFlow.asStateFlow()

    private val showSandExitReminderBannerFlow = MutableStateFlow(false)
    val showSandExitReminderBanner: StateFlow<Boolean> = showSandExitReminderBannerFlow.asStateFlow()

    private val selectedTerrainFlow = MutableStateFlow(HavalTerrainId.SOFT_SAND)
    val selectedTerrain: StateFlow<HavalTerrainId> = selectedTerrainFlow.asStateFlow()

    private val fuelInputModeFlow = MutableStateFlow(OffRoadFuelInputMode.DASHBOARD_RANGE_KM)
    val fuelInputMode: StateFlow<OffRoadFuelInputMode> = fuelInputModeFlow.asStateFlow()

    private val dashboardRangeInitialKmFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_DASHBOARD_RANGE_KM)
    val dashboardRangeInitialKm: StateFlow<Float> = dashboardRangeInitialKmFlow.asStateFlow()

    private val dashboardRangeRemainingKmFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_DASHBOARD_RANGE_KM)
    val dashboardRangeRemainingKm: StateFlow<Float> = dashboardRangeRemainingKmFlow.asStateFlow()

    private val remainingLitersInitialFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_REMAINING_LITERS)
    val remainingLitersInitial: StateFlow<Float> = remainingLitersInitialFlow.asStateFlow()

    private val remainingLitersFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_REMAINING_LITERS)
    val remainingLiters: StateFlow<Float> = remainingLitersFlow.asStateFlow()

    private val fuelAutoDecrementEnabledFlow = MutableStateFlow(true)
    val fuelAutoDecrementEnabled: StateFlow<Boolean> = fuelAutoDecrementEnabledFlow.asStateFlow()

    private val fuelGpsDrivenKmFlow = MutableStateFlow(0f)
    val fuelGpsDrivenKm: StateFlow<Float> = fuelGpsDrivenKmFlow.asStateFlow()

    private val manualFuelPercentFlow = MutableStateFlow(75)
    val manualFuelPercent: StateFlow<Int> = manualFuelPercentFlow.asStateFlow()
    private var manualFuelPercentExact: Float = 75f

    private val tankLitersFlow = MutableStateFlow(OffRoadFuelGuardCalculator.DEFAULT_HAVAL_H9_TANK_LITERS)
    val tankLiters: StateFlow<Int> = tankLitersFlow.asStateFlow()

    private val fuelMultiplierFlow = MutableStateFlow(SandFuelMultiplier.HEAVY_SAND)
    val fuelMultiplier: StateFlow<SandFuelMultiplier> = fuelMultiplierFlow.asStateFlow()

    private val sandExitReminderTracker = SandExitReminderTracker()
    private val fuelGpsTracker = OffRoadFuelGpsTracker()
    private var lastTiltBeepMillis: Long = 0L
    private var lastTrailPersistMillis: Long = 0L
    private var lastFuelPersistMillis: Long = 0L
    private var lastFuelPersistedDrivenKm: Float = 0f

    private data class OffRoadTrackingConfig(
        val pitchOffsetDeg: Float,
        val rollOffsetDeg: Float,
        val swapAxes: Boolean,
        val invertPitch: Boolean,
        val invertRoll: Boolean,
        val rollDangerDeg: Float,
        val pitchDangerDeg: Float,
        val audibleAlertEnabled: Boolean,
        val trailRecordingEnabled: Boolean
    )

    fun startObserving() {
        scope.launch(Dispatchers.IO) {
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
            waypointsFlow.value = hydratedWaypoints
            activeWaypointIdFlow.value = hydratedWaypoints.firstOrNull()?.id
            trailPointsFlow.value = OffRoadNavigationMath.deserializeTrailPoints(initial.offRoadTrailJson)
            fuelInputModeFlow.value = OffRoadFuelInputMode.fromId(initial.offRoadFuelInputModeId)
            dashboardRangeInitialKmFlow.value = initial.offRoadDashboardRangeInitialKm
            dashboardRangeRemainingKmFlow.value = initial.offRoadDashboardRangeRemainingKm
            remainingLitersInitialFlow.value = initial.offRoadRemainingLitersInitial
            remainingLitersFlow.value = initial.offRoadRemainingLiters
            manualFuelPercentFlow.value = initial.offRoadManualFuelPercent
            manualFuelPercentExact = initial.offRoadManualFuelPercent.toFloat()
            tankLitersFlow.value = initial.offRoadTankLiters
            fuelMultiplierFlow.value = SandFuelMultiplier.fromId(initial.offRoadFuelMultiplierId)
            fuelAutoDecrementEnabledFlow.value = initial.offRoadFuelAutoDecrementEnabled
            fuelGpsDrivenKmFlow.value = initial.offRoadFuelGpsDrivenKm
            lastFuelPersistedDrivenKm = initial.offRoadFuelGpsDrivenKm
        }

        scope.launch(Dispatchers.Default) {
            val trackingConfigFlow = prefsRepo.settingsFlow
                .map { s ->
                    OffRoadTrackingConfig(
                        pitchOffsetDeg = s.offRoadPitchOffsetDeg,
                        rollOffsetDeg = s.offRoadRollOffsetDeg,
                        swapAxes = s.inclinometerSwapAxes,
                        invertPitch = s.inclinometerInvertPitch,
                        invertRoll = s.inclinometerInvertRoll,
                        rollDangerDeg = s.inclinometerRollDangerDeg,
                        pitchDangerDeg = s.inclinometerPitchDangerDeg,
                        audibleAlertEnabled = s.inclinometerAudibleAlertEnabled && s.offRoadTiltAudioAlarmEnabled,
                        trailRecordingEnabled = s.offRoadTrailRecordingEnabled
                    )
                }
                .distinctUntilChanged()

            combine(
                telemetryState,
                trackingConfigFlow,
                isOffRoadModeActiveFlow
            ) { telemetry, cfg, offRoadActive ->
                Triple(telemetry, cfg, offRoadActive)
            }.collect { (telemetry, cfg, offRoadActive) ->
                val now = System.currentTimeMillis()

                val (calPitchSigned, calRollSigned) = OffRoadInclinometerMath.resolveCalibratedAndTransformedTilt(
                    rawPitchDeg = telemetry.pitchDeg,
                    rawRollDeg = telemetry.rollDeg,
                    isUsing3DGravityCalibration = telemetry.isUsing3DGravityCalibration,
                    pitchOffsetDeg = cfg.pitchOffsetDeg,
                    rollOffsetDeg = cfg.rollOffsetDeg,
                    swapAxes = cfg.swapAxes,
                    invertPitch = cfg.invertPitch,
                    invertRoll = cfg.invertRoll
                )
                val calPitch = abs(calPitchSigned)
                val calRoll = abs(calRollSigned)
                if (calPitch > peakPitchDegFlow.value) {
                    peakPitchDegFlow.value = calPitch
                }
                if (calRoll > peakRollDegFlow.value) {
                    peakRollDegFlow.value = calRoll
                }

                // Voice + tone rollover/pitch danger warning when active in Off-Road mode (6-second cooldown)
                val dangerKind = OffRoadNavigationMath.evaluateTiltDangerKind(
                    pitchDeg = calPitchSigned,
                    rollDeg = calRollSigned,
                    rollDangerDeg = cfg.rollDangerDeg,
                    pitchDangerDeg = cfg.pitchDangerDeg
                )
                if (offRoadActive && cfg.audibleAlertEnabled && dangerKind != TiltDangerKind.NONE) {
                    if (now - lastTiltBeepMillis >= 6_000L) {
                        lastTiltBeepMillis = now
                        onTiltDangerAlert(dangerKind)
                    }
                }

                // 100% Offline GPS Breadcrumb Trail recording (every >= 15 meters)
                if (cfg.trailRecordingEnabled) {
                    val lat = telemetry.latitude
                    val lon = telemetry.longitude
                    if (lat != null && lon != null && OffRoadNavigationMath.shouldAppendTrailPoint(trailPointsFlow.value, lat, lon)) {
                        val updated = OffRoadNavigationMath.appendTrailPointBounded(
                            points = trailPointsFlow.value,
                            point = OffRoadTrailPoint(
                                latitude = lat,
                                longitude = lon,
                                altitudeMeters = telemetry.altitudeMeters,
                                timestampMillis = now
                            )
                        )
                        trailPointsFlow.value = updated
                        if (now - lastTrailPersistMillis >= 6_000L || updated.size <= 2) {
                            lastTrailPersistMillis = now
                            val json = OffRoadNavigationMath.serializeTrailPoints(updated)
                            scope.launch(Dispatchers.IO) {
                                prefsRepo.saveOffRoadTrailJson(json)
                            }
                        }
                    }
                }

                // Automatic GPS fuel decrement while driving off-road (when not connected to live OBD-II)
                val shouldAutoDecrementFuel = !telemetry.isObdConnected &&
                    fuelAutoDecrementEnabledFlow.value &&
                    (offRoadActive || cfg.trailRecordingEnabled)
                if (shouldAutoDecrementFuel) {
                    val lat = telemetry.latitude
                    val lon = telemetry.longitude
                    if (lat != null && lon != null) {
                        val step = fuelGpsTracker.onGpsFix(
                            latitude = lat,
                            longitude = lon,
                            speedKmh = telemetry.speedKmh,
                            multiplier = fuelMultiplierFlow.value,
                            tankLiters = tankLitersFlow.value,
                            timestampMillis = now
                        )
                        if (step != null) {
                            val newDrivenKm = fuelGpsDrivenKmFlow.value + step.deltaRealKm
                            val newRemainingDashKm = (dashboardRangeRemainingKmFlow.value - step.roadEquivalentBurnedKm)
                                .coerceIn(0f, OffRoadFuelGuardCalculator.MAX_DASHBOARD_RANGE_KM)
                            val newRemainingLiters = (remainingLitersFlow.value - step.litersBurned)
                                .coerceIn(0f, OffRoadFuelGuardCalculator.MAX_REMAINING_LITERS)
                            manualFuelPercentExact = (manualFuelPercentExact - step.burnedTankPercent)
                                .coerceIn(0f, 100f)
                            val newManualPct = manualFuelPercentExact.roundToInt().coerceIn(0, 100)

                            fuelGpsDrivenKmFlow.value = newDrivenKm
                            dashboardRangeRemainingKmFlow.value = newRemainingDashKm
                            remainingLitersFlow.value = newRemainingLiters
                            manualFuelPercentFlow.value = newManualPct

                            val movedEnough = (newDrivenKm - lastFuelPersistedDrivenKm) >= 0.5f
                            val timeElapsed = (now - lastFuelPersistMillis) >= 8_000L
                            if (movedEnough || timeElapsed) {
                                lastFuelPersistMillis = now
                                lastFuelPersistedDrivenKm = newDrivenKm
                                scope.launch(Dispatchers.IO) {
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
                    fuelGpsTracker.reset()
                }
            }
        }
    }

    fun onSandExitSpeedSample(sandTireModeEnabled: Boolean, speedKmh: Int, nowMillis: Long): Boolean {
        val triggered = sandExitReminderTracker.onSample(sandTireModeEnabled, speedKmh, nowMillis)
        if (triggered) {
            showSandExitReminderBannerFlow.value = true
            onSandExitReminderTriggered()
        }
        return triggered
    }

    fun calibrateOffRoadTiltNow() {
        calibrationJob?.cancel()
        calibrationJob = scope.launch(Dispatchers.Default) {
            val totalSamples = 25
            val stepDelayMs = 80L // 25 * 80ms = 2.0 seconds averaging window
            var sumGx = 0.0
            var sumGy = 0.0
            var sumGz = 0.0
            var gravitySamples = 0
            var sumPitch = 0.0
            var sumRoll = 0.0
            var angleSamples = 0

            val initialSource = telemetryState.value.inclinometerSource
            val isExternalOrGps = initialSource == InclinometerSource.EXTERNAL_BLUETOOTH_IMU ||
                initialSource == InclinometerSource.PHONE_WIFI_BRIDGE ||
                initialSource == InclinometerSource.GPS_SLOPE_FALLBACK

            calibrationStateFlow.value = InclinometerCalibrationState(
                isCalibrating = true,
                progress = 0.04f,
                sampleCount = 0,
                statusTextAr = "جاري التصفير... ثبت السيارة"
            )

            for (i in 1..totalSamples) {
                val tel = telemetryState.value
                if (!isExternalOrGps) {
                    val gVec = provideLatestDisplayGravityVector()
                    if (gVec != null && gVec.size >= 3 &&
                        gVec[0].isFinite() && gVec[1].isFinite() && gVec[2].isFinite()
                    ) {
                        sumGx += gVec[0].toDouble()
                        sumGy += gVec[1].toDouble()
                        sumGz += gVec[2].toDouble()
                        gravitySamples++
                    }
                }
                if (tel.pitchDeg.isFinite() && tel.rollDeg.isFinite()) {
                    sumPitch += tel.pitchDeg.toDouble()
                    sumRoll += tel.rollDeg.toDouble()
                    angleSamples++
                }

                val progress = i.toFloat() / totalSamples.toFloat()
                calibrationStateFlow.value = InclinometerCalibrationState(
                    isCalibrating = true,
                    progress = progress,
                    sampleCount = i,
                    statusTextAr = "جاري التصفير... ثبت السيارة (${(progress * 100f).roundToInt()}%)"
                )
                if (i < totalSamples) {
                    delay(stepDelayMs)
                }
            }

            if (!isExternalOrGps && gravitySamples >= 5) {
                val avgGx = (sumGx / gravitySamples).toFloat()
                val avgGy = (sumGy / gravitySamples).toFloat()
                val avgGz = (sumGz / gravitySamples).toFloat()
                onApply3DCalibrationToTelemetry(avgGx, avgGy, avgGz)
                prefsRepo.setOffRoad3DCalibration(avgGx, avgGy, avgGz)
                prefsRepo.setOffRoadCalibration(0f, 0f)
            } else if (angleSamples > 0) {
                val avgPitch = (sumPitch / angleSamples).toFloat()
                val avgRoll = (sumRoll / angleSamples).toFloat()
                if (!isExternalOrGps) {
                    onApply3DCalibrationToTelemetry(0f, 0f, 0f)
                    prefsRepo.setOffRoad3DCalibration(0f, 0f, 0f)
                }
                prefsRepo.setOffRoadCalibration(avgPitch, avgRoll)
            }

            calibrationStateFlow.value = InclinometerCalibrationState(
                isCalibrating = false,
                progress = 1f,
                sampleCount = totalSamples,
                statusTextAr = "تم التصفير بدقة (متوسط ثانيتين) ✓"
            )
            delay(2_000L)
            calibrationStateFlow.value = InclinometerCalibrationState()
        }
    }

    fun resetOffRoadCalibration() {
        calibrationJob?.cancel()
        calibrationJob = null
        calibrationStateFlow.value = InclinometerCalibrationState()
        onApply3DCalibrationToTelemetry(0f, 0f, 0f)
        scope.launch {
            prefsRepo.setOffRoadCalibration(0f, 0f)
            prefsRepo.setOffRoad3DCalibration(0f, 0f, 0f)
        }
    }

    fun saveCurrentLocationAsCamp(labelAr: String = "موقع المخيم / السيارة"): Boolean {
        val tel = telemetryState.value
        val lat = tel.latitude
        val lon = tel.longitude
        if (lat == null || lon == null || !lat.isFinite() || !lon.isFinite()) {
            return false
        }
        scope.launch {
            prefsRepo.setCampWaypoint(lat, lon, labelAr)
        }
        return true
    }

    fun clearSavedCampLocation() {
        scope.launch { prefsRepo.clearCampWaypoint() }
    }

    fun setOffRoadModeActive(active: Boolean) {
        isOffRoadModeActiveFlow.value = active
    }

    fun setOffRoadSandTireModeEnabled(enabled: Boolean) {
        if (!enabled) {
            sandExitReminderTracker.reset()
            showSandExitReminderBannerFlow.value = false
        }
        scope.launch { prefsRepo.setOffRoadSandTireModeEnabled(enabled) }
    }

    fun setOffRoadNightVisionEnabled(enabled: Boolean) {
        scope.launch { prefsRepo.setOffRoadNightVisionEnabled(enabled) }
    }

    fun setOffRoadTiltAudioAlarmEnabled(enabled: Boolean) {
        scope.launch { prefsRepo.setOffRoadTiltAudioAlarmEnabled(enabled) }
    }

    fun resetOffRoadPeakTilt() {
        peakPitchDegFlow.value = 0f
        peakRollDegFlow.value = 0f
    }

    fun saveOffRoadWaypointPreset(preset: OffRoadWaypointPreset): Boolean {
        val tel = telemetryState.value
        val lat = tel.latitude
        val lon = tel.longitude
        if (lat == null || lon == null || !lat.isFinite() || !lon.isFinite()) {
            return false
        }
        val now = System.currentTimeMillis()
        val existingCount = waypointsFlow.value.count { it.presetId == preset.id }
        val label = if (existingCount == 0) preset.labelAr else "${preset.labelAr} #${existingCount + 1}"
        val newWp = OffRoadWaypoint(
            id = "${preset.id}_$now",
            labelAr = label,
            presetId = preset.id,
            latitude = lat,
            longitude = lon,
            savedAtMillis = now
        )
        val updated = (listOf(newWp) + waypointsFlow.value).take(OffRoadNavigationMath.MAX_SAVED_WAYPOINTS)
        waypointsFlow.value = updated
        activeWaypointIdFlow.value = newWp.id
        val json = OffRoadNavigationMath.serializeWaypoints(updated)
        scope.launch(Dispatchers.IO) {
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
        val updated = (listOf(newWp) + waypointsFlow.value).take(OffRoadNavigationMath.MAX_SAVED_WAYPOINTS)
        waypointsFlow.value = updated
        activeWaypointIdFlow.value = newWp.id
        val json = OffRoadNavigationMath.serializeWaypoints(updated)
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadWaypointsJson(json)
            prefsRepo.setCampWaypoint(latitude, longitude, cleanLabel)
        }
        return true
    }

    fun setOffRoadSelectedTerrain(terrain: HavalTerrainId) {
        selectedTerrainFlow.value = terrain
    }

    fun setOffRoadFuelInputMode(mode: OffRoadFuelInputMode) {
        fuelInputModeFlow.value = mode
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(inputModeId = mode.id)
        }
    }

    fun setOffRoadDashboardRangeKm(rangeKm: Float, resetGpsCounter: Boolean = true) {
        val clamped = rangeKm.takeIf { it.isFinite() }
            ?.coerceIn(0f, OffRoadFuelGuardCalculator.MAX_DASHBOARD_RANGE_KM)
            ?: OffRoadFuelGuardCalculator.DEFAULT_DASHBOARD_RANGE_KM
        dashboardRangeInitialKmFlow.value = clamped
        dashboardRangeRemainingKmFlow.value = clamped
        if (resetGpsCounter) {
            fuelGpsDrivenKmFlow.value = 0f
            lastFuelPersistedDrivenKm = 0f
            fuelGpsTracker.reset()
        }
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(
                inputModeId = OffRoadFuelInputMode.DASHBOARD_RANGE_KM.id,
                dashboardRangeInitialKm = clamped,
                dashboardRangeRemainingKm = clamped,
                gpsDrivenKm = if (resetGpsCounter) 0f else fuelGpsDrivenKmFlow.value
            )
        }
        fuelInputModeFlow.value = OffRoadFuelInputMode.DASHBOARD_RANGE_KM
    }

    fun adjustOffRoadDashboardRangeKm(deltaKm: Float) {
        val next = (dashboardRangeRemainingKmFlow.value + deltaKm)
            .coerceIn(0f, OffRoadFuelGuardCalculator.MAX_DASHBOARD_RANGE_KM)
        val nextInitial = maxOf(dashboardRangeInitialKmFlow.value, next)
        dashboardRangeRemainingKmFlow.value = next
        dashboardRangeInitialKmFlow.value = nextInitial
        scope.launch(Dispatchers.IO) {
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
        remainingLitersInitialFlow.value = clamped
        remainingLitersFlow.value = clamped
        fuelInputModeFlow.value = OffRoadFuelInputMode.REMAINING_LITERS
        if (resetGpsCounter) {
            fuelGpsDrivenKmFlow.value = 0f
            lastFuelPersistedDrivenKm = 0f
            fuelGpsTracker.reset()
        }
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(
                inputModeId = OffRoadFuelInputMode.REMAINING_LITERS.id,
                remainingLitersInitial = clamped,
                remainingLiters = clamped,
                gpsDrivenKm = if (resetGpsCounter) 0f else fuelGpsDrivenKmFlow.value
            )
        }
    }

    fun adjustOffRoadRemainingLiters(deltaLiters: Float) {
        val next = (remainingLitersFlow.value + deltaLiters)
            .coerceIn(0f, OffRoadFuelGuardCalculator.MAX_REMAINING_LITERS)
        val nextInitial = maxOf(remainingLitersInitialFlow.value, next)
        remainingLitersFlow.value = next
        remainingLitersInitialFlow.value = nextInitial
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(
                remainingLitersInitial = nextInitial,
                remainingLiters = next
            )
        }
    }

    fun setOffRoadFuelAutoDecrementEnabled(enabled: Boolean) {
        fuelAutoDecrementEnabledFlow.value = enabled
        if (!enabled) fuelGpsTracker.reset()
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(autoDecrementEnabled = enabled)
        }
    }

    fun setOffRoadManualFuelPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        manualFuelPercentFlow.value = clamped
        manualFuelPercentExact = clamped.toFloat()
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(manualFuelPercent = clamped)
        }
    }

    fun setOffRoadTankLiters(liters: Int) {
        val clamped = liters.coerceIn(40, 180)
        tankLitersFlow.value = clamped
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(tankLiters = clamped)
        }
    }

    fun setOffRoadFuelMultiplier(multiplier: SandFuelMultiplier) {
        fuelMultiplierFlow.value = multiplier
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadFuelState(multiplierId = multiplier.id)
        }
    }

    fun selectActiveOffRoadWaypoint(id: String) {
        if (waypointsFlow.value.any { it.id == id }) {
            activeWaypointIdFlow.value = id
        }
    }

    fun deleteOffRoadWaypoint(id: String) {
        val updated = waypointsFlow.value.filterNot { it.id == id }
        waypointsFlow.value = updated
        if (activeWaypointIdFlow.value == id) {
            activeWaypointIdFlow.value = updated.firstOrNull()?.id
        }
        val json = OffRoadNavigationMath.serializeWaypoints(updated)
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveOffRoadWaypointsJson(json)
            if (updated.isEmpty()) {
                prefsRepo.clearCampWaypoint()
            }
        }
    }

    fun setOffRoadTrailRecordingEnabled(enabled: Boolean) {
        if (enabled && trailPointsFlow.value.isEmpty()) {
            val tel = telemetryState.value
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
                trailPointsFlow.value = seeded
                val json = OffRoadNavigationMath.serializeTrailPoints(seeded)
                scope.launch(Dispatchers.IO) { prefsRepo.saveOffRoadTrailJson(json) }
            }
        } else if (!enabled && trailPointsFlow.value.isNotEmpty()) {
            val json = OffRoadNavigationMath.serializeTrailPoints(trailPointsFlow.value)
            scope.launch(Dispatchers.IO) { prefsRepo.saveOffRoadTrailJson(json) }
        }
        scope.launch { prefsRepo.setOffRoadTrailRecordingEnabled(enabled) }
    }

    fun clearOffRoadTrail() {
        trailPointsFlow.value = emptyList()
        scope.launch(Dispatchers.IO) {
            prefsRepo.setOffRoadTrailRecordingEnabled(false)
            prefsRepo.saveOffRoadTrailJson("")
        }
    }

    fun targetOffRoadTrailStartAsWaypoint(): Boolean {
        val start = trailPointsFlow.value.firstOrNull() ?: return false
        val startId = "trail_start_pin"
        val startWp = OffRoadWaypoint(
            id = startId,
            labelAr = "بداية مسار العودة",
            presetId = OffRoadWaypointPreset.ASPHALT_ENTRY.id,
            latitude = start.latitude,
            longitude = start.longitude,
            savedAtMillis = start.timestampMillis
        )
        val filtered = waypointsFlow.value.filterNot { it.id == startId }
        val updated = (listOf(startWp) + filtered).take(OffRoadNavigationMath.MAX_SAVED_WAYPOINTS)
        waypointsFlow.value = updated
        activeWaypointIdFlow.value = startId
        val json = OffRoadNavigationMath.serializeWaypoints(updated)
        scope.launch(Dispatchers.IO) { prefsRepo.saveOffRoadWaypointsJson(json) }
        return true
    }

    fun toggleOffRoadChecklistItem(id: String) {
        val cur = checkedChecklistIdsFlow.value
        checkedChecklistIdsFlow.value = if (id in cur) cur - id else cur + id
    }

    fun resetOffRoadChecklist() {
        checkedChecklistIdsFlow.value = emptySet()
    }

    fun dismissSandExitReminderBanner() {
        showSandExitReminderBannerFlow.value = false
    }
}
