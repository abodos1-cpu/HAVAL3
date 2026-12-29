package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.CockpitSettings
import com.example.data.prayer.PrayerId
import com.example.data.prayer.PrayerTimesUiState
import com.example.data.telemetry.FuelGuardStatus
import com.example.data.telemetry.HavalTerrainId
import com.example.data.telemetry.InclinometerCalibrationState
import com.example.data.telemetry.InclinometerMountMode
import com.example.data.telemetry.InclinometerSource
import com.example.data.telemetry.OffRoadChecklistGroup
import com.example.data.telemetry.OffRoadFuelGuardCalculator
import com.example.data.telemetry.OffRoadFuelInputMode
import com.example.data.telemetry.OffRoadInclinometerMath
import com.example.data.telemetry.OffRoadNavigationMath
import com.example.data.telemetry.OffRoadTrailPoint
import com.example.data.telemetry.OffRoadWaypoint
import com.example.data.telemetry.OffRoadWaypointPreset
import com.example.data.telemetry.OffRoadWaypointResult
import com.example.data.telemetry.SandFuelMultiplier
import com.example.data.telemetry.TiltDangerKind
import com.example.data.telemetry.TiltSafetyLevel
import com.example.data.telemetry.VehicleTelemetryState
import com.example.data.telemetry.formatCoordinatesCompact
import com.example.ui.theme.LocalCockpitAccent
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class OffRoadDeckTab(val id: String, val labelAr: String, val icon: ImageVector) {
    TERRAIN("terrain", "مرشد H9", Icons.Rounded.Tune),
    TRAIL("trail", "مسار العودة", Icons.Rounded.Route),
    WAYPOINTS("waypoints", "نقاط البر وSOS", Icons.Rounded.Place),
    FUEL("fuel", "وقود العودة", Icons.Rounded.LocalGasStation),
    CHECKLIST("checklist", "قائمة التطعيس", Icons.Rounded.Checklist)
}

@Composable
fun OffRoadCockpitScreen(
    telemetry: VehicleTelemetryState,
    settings: CockpitSettings,
    prayerTimes: PrayerTimesUiState,
    vehicleNameAr: String,
    waypoints: List<OffRoadWaypoint>,
    activeWaypointId: String?,
    trailPoints: List<OffRoadTrailPoint>,
    peakPitchDeg: Float,
    peakRollDeg: Float,
    checkedChecklistIds: Set<String>,
    showSandExitReminderBanner: Boolean,
    selectedTerrain: HavalTerrainId,
    fuelInputMode: OffRoadFuelInputMode,
    dashboardRangeInitialKm: Float,
    dashboardRangeRemainingKm: Float,
    remainingLitersInitial: Float,
    remainingLiters: Float,
    fuelAutoDecrementEnabled: Boolean,
    fuelGpsDrivenKm: Float,
    manualFuelPercent: Int,
    tankLiters: Int,
    fuelMultiplier: SandFuelMultiplier,
    onExitToNormalMode: () -> Unit,
    onToggleNightVision: (Boolean) -> Unit,
    onToggleSandTireMode: (Boolean) -> Unit,
    onToggleTiltAudioAlarm: (Boolean) -> Unit,
    onCalibrateZero: () -> Unit,
    onResetPeakTilt: () -> Unit,
    onCycleInclinometerMountMode: () -> Unit = {},
    onOpenInclinometerHub: () -> Unit = {},
    onSaveWaypointPreset: (OffRoadWaypointPreset) -> Unit,
    onImportCoordinateWaypoint: (labelAr: String, lat: Double, lon: Double) -> Unit,
    onSelectActiveWaypoint: (String) -> Unit,
    onDeleteWaypoint: (String) -> Unit,
    onToggleTrailRecording: (Boolean) -> Unit,
    onClearTrail: () -> Unit,
    onTargetTrailStart: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onResetChecklist: () -> Unit,
    onDismissSandExitReminder: () -> Unit,
    onSelectTerrain: (HavalTerrainId) -> Unit,
    onChangeFuelInputMode: (OffRoadFuelInputMode) -> Unit,
    onSetDashboardRangeKm: (Float) -> Unit,
    onAdjustDashboardRangeKm: (Float) -> Unit,
    onSetRemainingLiters: (Float) -> Unit,
    onAdjustRemainingLiters: (Float) -> Unit,
    onToggleFuelAutoDecrement: (Boolean) -> Unit,
    onChangeManualFuelPercent: (Int) -> Unit,
    onChangeTankLiters: (Int) -> Unit,
    onChangeFuelMultiplier: (SandFuelMultiplier) -> Unit,
    calibrationState: InclinometerCalibrationState = InclinometerCalibrationState(),
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExitToNormalMode)

    val accent = LocalCockpitAccent.current
    val palette = remember(settings.offRoadNightVisionEnabled, accent.primary) {
        resolveOffRoadPalette(settings.offRoadNightVisionEnabled, accent.primary)
    }
    var selectedTab by remember { mutableStateOf(OffRoadDeckTab.TRAIL) }
    var showQrShareDialog by remember { mutableStateOf(false) }

    val (calibratedPitch, calibratedRoll) = OffRoadInclinometerMath.resolveCalibratedAndTransformedTilt(
        rawPitchDeg = telemetry.pitchDeg,
        rawRollDeg = telemetry.rollDeg,
        isUsing3DGravityCalibration = telemetry.isUsing3DGravityCalibration,
        pitchOffsetDeg = settings.offRoadPitchOffsetDeg,
        rollOffsetDeg = settings.offRoadRollOffsetDeg,
        swapAxes = settings.inclinometerSwapAxes,
        invertPitch = settings.inclinometerInvertPitch,
        invertRoll = settings.inclinometerInvertRoll
    )
    val tiltSafety = OffRoadNavigationMath.evaluateTiltSafety(
        pitchDeg = calibratedPitch,
        rollDeg = calibratedRoll,
        rollWarningDeg = settings.inclinometerRollWarningDeg,
        rollDangerDeg = settings.inclinometerRollDangerDeg,
        pitchDangerDeg = settings.inclinometerPitchDangerDeg
    )
    val tiltDangerKind = OffRoadNavigationMath.evaluateTiltDangerKind(
        pitchDeg = calibratedPitch,
        rollDeg = calibratedRoll,
        rollDangerDeg = settings.inclinometerRollDangerDeg,
        pitchDangerDeg = settings.inclinometerPitchDangerDeg
    )
    val slopeGradePct = OffRoadNavigationMath.computeSlopeGradePercent(calibratedPitch)

    val activeWaypoint = remember(waypoints, activeWaypointId) {
        waypoints.firstOrNull { it.id == activeWaypointId } ?: waypoints.firstOrNull()
    }
    val activeGuidance = remember(telemetry.latitude, telemetry.longitude, telemetry.compassBearingDeg, activeWaypoint) {
        val lat = telemetry.latitude
        val lon = telemetry.longitude
        if (lat != null && lon != null && activeWaypoint != null) {
            OffRoadNavigationMath.computeWaypointGuidance(
                currentLat = lat,
                currentLon = lon,
                currentHeadingDeg = telemetry.compassBearingDeg,
                targetLat = activeWaypoint.latitude,
                targetLon = activeWaypoint.longitude
            )
        } else null
    }

    val maghribEntry = remember(prayerTimes.entries) {
        prayerTimes.entries.firstOrNull { it.id == PrayerId.MAGHRIB }
    }
    val sunsetInfo = remember(maghribEntry?.epochMillis, prayerTimes.maghribFormattedAr) {
        OffRoadNavigationMath.computeSunsetCountdown(
            maghribEpochMillis = maghribEntry?.epochMillis,
            maghribFormattedAr = prayerTimes.maghribFormattedAr,
            nowMillis = System.currentTimeMillis()
        )
    }

    val effectiveBaroHpa = telemetry.barometricPressureHpa
        ?: OffRoadNavigationMath.estimateStandardPressureHpa(telemetry.altitudeMeters)
    val baroSourceLabel = if (telemetry.hasBarometerSensor && telemetry.barometricPressureHpa != null) {
        "حساس بارومتر مباشر"
    } else if (effectiveBaroHpa != null) {
        "تقديري من الارتفاع"
    } else {
        "بانتظار GPS"
    }

    val qiblaBearing = prayerTimes.qibla.bearingDeg.takeIf { it.isFinite() }

    val effectiveFuelPct = if (telemetry.isObdConnected) telemetry.fuelPercent else manualFuelPercent
    val fuelGuardReport = remember(
        effectiveFuelPct,
        tankLiters,
        fuelMultiplier,
        fuelInputMode,
        telemetry.isObdConnected,
        dashboardRangeRemainingKm,
        dashboardRangeInitialKm,
        remainingLiters,
        remainingLitersInitial,
        fuelGpsDrivenKm,
        telemetry.latitude,
        telemetry.longitude,
        waypoints,
        trailPoints
    ) {
        OffRoadFuelGuardCalculator.evaluate(
            fuelPercent = effectiveFuelPct,
            tankLiters = tankLiters,
            multiplier = fuelMultiplier,
            currentLat = telemetry.latitude,
            currentLon = telemetry.longitude,
            waypoints = waypoints,
            trailPoints = trailPoints,
            inputMode = fuelInputMode,
            isObdLiveFuel = telemetry.isObdConnected,
            dashboardRangeRemainingKm = dashboardRangeRemainingKm,
            dashboardRangeInitialKm = dashboardRangeInitialKm,
            remainingLitersInput = remainingLiters,
            remainingLitersInitial = remainingLitersInitial,
            gpsDrivenSinceResetKm = fuelGpsDrivenKm
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)))
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("offroad_fullscreen_cockpit")
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 700.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (isWide) 14.dp else 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1) Top Bar: 1-tap Return to Normal Mode + Pro Toggles + 1-Tap QR/SOS
                    OffRoadTopActionBar(
                        hasGpsLock = telemetry.hasGpsLock,
                        nightVisionEnabled = settings.offRoadNightVisionEnabled,
                        sandTireModeEnabled = settings.offRoadSandTireModeEnabled,
                        tiltAudioAlarmEnabled = settings.offRoadTiltAudioAlarmEnabled,
                        palette = palette,
                        onExitToNormalMode = onExitToNormalMode,
                        onOpenQrSos = { showQrShareDialog = true },
                        onToggleNightVision = onToggleNightVision,
                        onToggleSandTireMode = onToggleSandTireMode,
                        onToggleTiltAudioAlarm = onToggleTiltAudioAlarm
                    )

                    // Point-of-No-Return Fuel Alert Banner
                    if (fuelGuardReport.status == FuelGuardStatus.TURN_BACK_NOW) {
                        OffRoadFuelTurnBackBanner(
                            report = fuelGuardReport,
                            palette = palette,
                            onOpenFuelTab = { selectedTab = OffRoadDeckTab.FUEL }
                        )
                    }

                    // Sand-exit safety alert banner (sustained >= 60 km/h while deflated)
                    if (showSandExitReminderBanner) {
                        OffRoadSandExitBanner(
                            palette = palette,
                            onDisableSandMode = {
                                onToggleSandTireMode(false)
                                onDismissSandExitReminder()
                            },
                            onDismiss = onDismissSandExitReminder
                        )
                    }

                    // 2) Live 4x4 Sand Telemetry Strip (Engine, Gearbox, 4 Tires, Battery)
                    OffRoadLiveTelemetryStrip(
                        telemetry = telemetry,
                        settings = settings,
                        palette = palette
                    )

                    // 3) Main Tactical Stage: Digital Speedometer + Large 360° Compass Rose + Dual Inclinometers
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Right column (RTL): Digital Speedometer + Altitude/Baro/Sunset
                            OffRoadSpeedAndEnvironmentPanel(
                                telemetry = telemetry,
                                slopeGradePct = slopeGradePct,
                                baroHpa = effectiveBaroHpa,
                                baroSourceLabel = baroSourceLabel,
                                sunsetLabel = sunsetInfo.labelAr,
                                sunsetDetail = sunsetInfo.detailAr,
                                sunsetWarning = sunsetInfo.isApproachingDark,
                                palette = palette,
                                modifier = Modifier.weight(1.05f)
                            )

                            // Center Hero: Large 360° Tactical Compass Rose + Active Waypoint Banner
                            OffRoadCompassHeroCard(
                                headingDeg = telemetry.compassBearingDeg,
                                qiblaBearingDeg = qiblaBearing,
                                activeWaypoint = activeWaypoint,
                                activeGuidance = activeGuidance,
                                palette = palette,
                                dialSize = 236.dp,
                                modifier = Modifier.weight(1.18f)
                            )

                            // Left column (RTL): Pitch/Roll Dual Inclinometers + Peak Max + Zero Calibrate
                            OffRoadInclinometerPanel(
                                pitchDeg = calibratedPitch,
                                rollDeg = calibratedRoll,
                                peakPitchDeg = peakPitchDeg,
                                peakRollDeg = peakRollDeg,
                                tiltSafety = tiltSafety,
                                tiltDangerKind = tiltDangerKind,
                                rollWarningDeg = settings.inclinometerRollWarningDeg,
                                rollDangerDeg = settings.inclinometerRollDangerDeg,
                                pitchDangerDeg = settings.inclinometerPitchDangerDeg,
                                isUsing3DCalibration = telemetry.isUsing3DGravityCalibration,
                                calibrationState = calibrationState,
                                inclinometerSource = telemetry.inclinometerSource,
                                mountMode = telemetry.inclinometerMountMode,
                                resolvedMountMode = telemetry.resolvedInclinometerMountMode,
                                palette = palette,
                                onCalibrateZero = onCalibrateZero,
                                onResetPeakTilt = onResetPeakTilt,
                                onCycleMountMode = onCycleInclinometerMountMode,
                                onOpenInclinometerHub = onOpenInclinometerHub,
                                modifier = Modifier.weight(1.05f)
                            )
                        }
                    } else {
                        OffRoadCompassHeroCard(
                            headingDeg = telemetry.compassBearingDeg,
                            qiblaBearingDeg = qiblaBearing,
                            activeWaypoint = activeWaypoint,
                            activeGuidance = activeGuidance,
                            palette = palette,
                            dialSize = 220.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OffRoadSpeedAndEnvironmentPanel(
                            telemetry = telemetry,
                            slopeGradePct = slopeGradePct,
                            baroHpa = effectiveBaroHpa,
                            baroSourceLabel = baroSourceLabel,
                            sunsetLabel = sunsetInfo.labelAr,
                            sunsetDetail = sunsetInfo.detailAr,
                            sunsetWarning = sunsetInfo.isApproachingDark,
                            palette = palette,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OffRoadInclinometerPanel(
                            pitchDeg = calibratedPitch,
                            rollDeg = calibratedRoll,
                            peakPitchDeg = peakPitchDeg,
                            peakRollDeg = peakRollDeg,
                            tiltSafety = tiltSafety,
                            tiltDangerKind = tiltDangerKind,
                            rollWarningDeg = settings.inclinometerRollWarningDeg,
                            rollDangerDeg = settings.inclinometerRollDangerDeg,
                            pitchDangerDeg = settings.inclinometerPitchDangerDeg,
                            isUsing3DCalibration = telemetry.isUsing3DGravityCalibration,
                            calibrationState = calibrationState,
                            inclinometerSource = telemetry.inclinometerSource,
                            mountMode = telemetry.inclinometerMountMode,
                            resolvedMountMode = telemetry.resolvedInclinometerMountMode,
                            palette = palette,
                            onCalibrateZero = onCalibrateZero,
                            onResetPeakTilt = onResetPeakTilt,
                            onCycleMountMode = onCycleInclinometerMountMode,
                            onOpenInclinometerHub = onOpenInclinometerHub,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // 4) Interactive Bottom Tactical Deck: H9 Advisor | Trail Radar | Waypoints & SOS | Fuel Guard | 4x4 Checklist
                    OffRoadBottomDeckTabs(
                        selectedTab = selectedTab,
                        selectedTerrainBadge = selectedTerrain.badgeAr,
                        trailCount = trailPoints.size,
                        isRecordingTrail = settings.offRoadTrailRecordingEnabled,
                        waypointsCount = waypoints.size,
                        fuelStatus = fuelGuardReport.status,
                        fuelRangeKm = fuelGuardReport.estimatedSandRangeKm.roundToInt(),
                        checklistDoneCount = checkedChecklistIds.size,
                        palette = palette,
                        onSelectTab = { selectedTab = it }
                    )

                    when (selectedTab) {
                        OffRoadDeckTab.TERRAIN -> OffRoadTerrainAdvisorTabContent(
                            selectedTerrain = selectedTerrain,
                            isWide = isWide,
                            palette = palette,
                            onSelectTerrain = onSelectTerrain
                        )

                        OffRoadDeckTab.TRAIL -> OffRoadTrailTabContent(
                            telemetry = telemetry,
                            trailPoints = trailPoints,
                            waypoints = waypoints,
                            activeWaypointId = activeWaypoint?.id,
                            isRecording = settings.offRoadTrailRecordingEnabled,
                            isWide = isWide,
                            palette = palette,
                            onToggleRecording = onToggleTrailRecording,
                            onClearTrail = onClearTrail,
                            onTargetTrailStart = onTargetTrailStart
                        )

                        OffRoadDeckTab.WAYPOINTS -> OffRoadWaypointsAndSosTabContent(
                            telemetry = telemetry,
                            waypoints = waypoints,
                            activeWaypointId = activeWaypoint?.id,
                            palette = palette,
                            onSavePreset = onSaveWaypointPreset,
                            onImportCoordinate = onImportCoordinateWaypoint,
                            onOpenQrSos = { showQrShareDialog = true },
                            onSelectWaypoint = onSelectActiveWaypoint,
                            onDeleteWaypoint = onDeleteWaypoint
                        )

                        OffRoadDeckTab.FUEL -> OffRoadFuelGuardTabContent(
                            report = fuelGuardReport,
                            isObdLiveFuel = telemetry.isObdConnected,
                            selectedInputMode = fuelInputMode,
                            selectedMultiplier = fuelMultiplier,
                            autoDecrementEnabled = fuelAutoDecrementEnabled,
                            hasGpsLock = telemetry.hasGpsLock,
                            palette = palette,
                            onChangeInputMode = onChangeFuelInputMode,
                            onSetDashboardRangeKm = onSetDashboardRangeKm,
                            onAdjustDashboardRangeKm = onAdjustDashboardRangeKm,
                            onSetRemainingLiters = onSetRemainingLiters,
                            onAdjustRemainingLiters = onAdjustRemainingLiters,
                            onToggleAutoDecrement = onToggleFuelAutoDecrement,
                            onChangeFuelPercent = onChangeManualFuelPercent,
                            onChangeTankLiters = onChangeTankLiters,
                            onChangeMultiplier = onChangeFuelMultiplier
                        )

                        OffRoadDeckTab.CHECKLIST -> OffRoadChecklistTabContent(
                            checkedIds = checkedChecklistIds,
                            palette = palette,
                            onToggleItem = onToggleChecklistItem,
                            onResetChecklist = onResetChecklist
                        )
                    }
                }
            }

            // Soft pulsing red screen-edge rollover/pitch danger vignette (non-touchable)
            if (tiltSafety == TiltSafetyLevel.DANGER) {
                OffRoadRolloverDangerEdgePulseOverlay(
                    dangerColor = palette.danger,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (showQrShareDialog) {
                OffRoadQrShareDialog(
                    telemetry = telemetry,
                    activeWaypoint = activeWaypoint,
                    vehicleNameAr = vehicleNameAr,
                    palette = palette,
                    onDismiss = { showQrShareDialog = false }
                )
            }
        }
    }
}

@Composable
private fun OffRoadRolloverDangerEdgePulseOverlay(
    dangerColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "offroad_rollover_edge_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rollover_edge_alpha"
    )

    Canvas(
        modifier = modifier.testTag("offroad_rollover_danger_edge_pulse")
    ) {
        val edgeThickness = (size.minDimension * 0.085f).coerceIn(22.dp.toPx(), 64.dp.toPx())
        val strong = dangerColor.copy(alpha = pulseAlpha)
        val transparent = Color.Transparent

        // Top edge glow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(strong, transparent),
                startY = 0f,
                endY = edgeThickness
            ),
            topLeft = Offset.Zero,
            size = Size(size.width, edgeThickness)
        )
        // Bottom edge glow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(transparent, strong),
                startY = size.height - edgeThickness,
                endY = size.height
            ),
            topLeft = Offset(0f, size.height - edgeThickness),
            size = Size(size.width, edgeThickness)
        )
        // Left edge glow
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(strong, transparent),
                startX = 0f,
                endX = edgeThickness
            ),
            topLeft = Offset.Zero,
            size = Size(edgeThickness, size.height)
        )
        // Right edge glow
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(transparent, strong),
                startX = size.width - edgeThickness,
                endX = size.width
            ),
            topLeft = Offset(size.width - edgeThickness, 0f),
            size = Size(edgeThickness, size.height)
        )
        // Crisp pulsing inner frame stroke
        drawRect(
            color = dangerColor.copy(alpha = (pulseAlpha * 1.25f).coerceAtMost(0.92f)),
            style = Stroke(width = 4.dp.toPx())
        )
    }
}

@Composable
private fun OffRoadTopActionBar(
    hasGpsLock: Boolean,
    nightVisionEnabled: Boolean,
    sandTireModeEnabled: Boolean,
    tiltAudioAlarmEnabled: Boolean,
    palette: OffRoadPalette,
    onExitToNormalMode: () -> Unit,
    onOpenQrSos: () -> Unit,
    onToggleNightVision: (Boolean) -> Unit,
    onToggleSandTireMode: (Boolean) -> Unit,
    onToggleTiltAudioAlarm: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1-Tap Quick Switch back to Normal Home Cockpit
        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onExitToNormalMode)
                .testTag("offroad_exit_to_normal_button"),
            color = palette.accent,
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "العودة للوضع العادي",
                    tint = Color(0xFF0A0D12),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "الوضع العادي",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF0A0D12),
                    maxLines = 1
                )
            }
        }

        // Title + GPS pill
        Surface(
            color = palette.surfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, palette.border)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Terrain, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                Text(
                    text = "وضع البر 4x4",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.textPrimary,
                    maxLines = 1
                )
                Surface(
                    color = if (hasGpsLock) palette.safe.copy(alpha = 0.20f) else palette.caution.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GpsFixed,
                            contentDescription = "حالة GPS",
                            tint = if (hasGpsLock) palette.safe else palette.caution,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (hasGpsLock) "GPS" else "بحث GPS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (hasGpsLock) palette.safe else palette.caution
                        )
                    }
                }
            }
        }

        // 1-Tap Offline QR & SOS Share Button
        OffRoadHeaderToggleChip(
            labelAr = "QR / فزعة",
            icon = Icons.Rounded.QrCode2,
            active = true,
            activeColor = palette.danger,
            palette = palette,
            tag = "offroad_topbar_qr_sos_button",
            onClick = onOpenQrSos
        )

        // Sand Tire Deflation Mode Toggle (15-18 PSI)
        OffRoadHeaderToggleChip(
            labelAr = if (sandTireModeEnabled) "التنسيم: نشط (15-18)" else "وضع التنسيم",
            icon = Icons.Rounded.TireRepair,
            active = sandTireModeEnabled,
            activeColor = palette.caution,
            palette = palette,
            tag = "offroad_sand_mode_toggle",
            onClick = { onToggleSandTireMode(!sandTireModeEnabled) }
        )

        // Night-Vision Red Mode Toggle
        OffRoadHeaderToggleChip(
            labelAr = if (nightVisionEnabled) "ليلي أحمر: نشط" else "رؤية ليلية",
            icon = Icons.Rounded.NightlightRound,
            active = nightVisionEnabled,
            activeColor = Color(0xFFFF3B30),
            palette = palette,
            tag = "offroad_night_vision_toggle",
            onClick = { onToggleNightVision(!nightVisionEnabled) }
        )

        // Tilt Audio Warning Toggle
        OffRoadHeaderToggleChip(
            labelAr = if (tiltAudioAlarmEnabled) "صوت الميلان" else "الصوت صامت",
            icon = if (tiltAudioAlarmEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
            active = tiltAudioAlarmEnabled,
            activeColor = palette.safe,
            palette = palette,
            tag = "offroad_tilt_alarm_toggle",
            onClick = { onToggleTiltAudioAlarm(!tiltAudioAlarmEnabled) }
        )
    }
}

@Composable
private fun OffRoadHeaderToggleChip(
    labelAr: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    palette: OffRoadPalette,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = if (active) activeColor.copy(alpha = 0.22f) else palette.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, if (active) activeColor else palette.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = labelAr,
                tint = if (active) activeColor else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = labelAr,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (active) palette.textPrimary else palette.textSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OffRoadSandExitBanner(
    palette: OffRoadPalette,
    onDisableSandMode: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offroad_sand_exit_reminder_banner"),
        color = palette.caution.copy(alpha = 0.20f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, palette.caution)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Warning, contentDescription = "تنبيه التنسيم", tint = palette.caution, modifier = Modifier.size(22.dp))
                Column {
                    Text(
                        text = "تنبيه الخروج للإسفلت — وضع التنسيم ما زال مفعلاً!",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "سرعتك تجاوزت 60 كم/س: تذكّر إعادة نفخ الإطارات (34–36 PSI) وفصل الدبل الثقيل 4L.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDisableSandMode),
                    color = palette.caution,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("إيقاف التنسيم", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF0A0D12))
                    }
                }
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss),
                    color = palette.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("إغلاق", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun OffRoadLiveTelemetryStrip(
    telemetry: VehicleTelemetryState,
    settings: CockpitSettings,
    palette: OffRoadPalette
) {
    val engineWarn = telemetry.engineTempC >= settings.engineTempWarningC
    val gearboxWarnThreshold = if (settings.offRoadSandTireModeEnabled) {
        settings.gearboxTempWarningC.coerceAtMost(98)
    } else {
        settings.gearboxTempWarningC
    }
    val gearboxWarn = telemetry.gearboxTempC >= gearboxWarnThreshold
    val tireThreshold = if (settings.offRoadSandTireModeEnabled) 12 else settings.tirePressureAlertPsi
    val minTirePsi = minOf(
        telemetry.frontLeftTire.pressurePsi,
        telemetry.frontRightTire.pressurePsi,
        telemetry.rearLeftTire.pressurePsi,
        telemetry.rearRightTire.pressurePsi
    )
    val tireWarn = minTirePsi <= tireThreshold
    val batteryLow = telemetry.batteryVolts < 12.2f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TelemetryMiniPill(
            icon = Icons.Rounded.DeviceThermostat,
            labelAr = "حرارة المحرك",
            valueText = "${telemetry.engineTempC}°C",
            subText = if (telemetry.hasLiveEngineTemp) "OBD مباشر" else "قياسي",
            accentColor = if (engineWarn) palette.danger else palette.safe,
            palette = palette
        )
        TelemetryMiniPill(
            icon = Icons.Rounded.Settings,
            labelAr = "حرارة القير",
            valueText = "${telemetry.gearboxTempC}°C",
            subText = if (gearboxWarn) "خفّف الدعس!" else "آمن للتطعيس",
            accentColor = if (gearboxWarn) palette.caution else palette.safe,
            palette = palette
        )
        TelemetryMiniPill(
            icon = Icons.Rounded.TireRepair,
            labelAr = if (settings.offRoadSandTireModeEnabled) "الإطارات (تنسيم)" else "ضغط الإطارات",
            valueText = "${telemetry.frontLeftTire.pressurePsi}/${telemetry.frontRightTire.pressurePsi} • ${telemetry.rearLeftTire.pressurePsi}/${telemetry.rearRightTire.pressurePsi}",
            subText = if (settings.offRoadSandTireModeEnabled) "حد التنبيه $tireThreshold PSI" else "PSI (أمامي • خلفي)",
            accentColor = if (tireWarn) palette.danger else if (settings.offRoadSandTireModeEnabled) palette.caution else palette.accent,
            palette = palette
        )
        TelemetryMiniPill(
            icon = Icons.Rounded.BatteryChargingFull,
            labelAr = "البطارية",
            valueText = String.format(Locale.US, "%.1fV", telemetry.batteryVolts),
            subText = if (batteryLow) "جهد منخفض" else "شحن ممتاز",
            accentColor = if (batteryLow) palette.danger else palette.safe,
            palette = palette
        )
    }
}

@Composable
private fun TelemetryMiniPill(
    icon: ImageVector,
    labelAr: String,
    valueText: String,
    subText: String,
    accentColor: Color,
    palette: OffRoadPalette
) {
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = labelAr, tint = accentColor, modifier = Modifier.size(20.dp))
            Column {
                Text(labelAr, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.textPrimary
                )
                Text(subText, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = accentColor)
            }
        }
    }
}

@Composable
private fun OffRoadSpeedAndEnvironmentPanel(
    telemetry: VehicleTelemetryState,
    slopeGradePct: Int,
    baroHpa: Float?,
    baroSourceLabel: String,
    sunsetLabel: String,
    sunsetDetail: String,
    sunsetWarning: Boolean,
    palette: OffRoadPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Big Crisp Digital Speedometer Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("offroad_digital_speedometer"),
            color = palette.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.4.dp, palette.accent.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Speed, contentDescription = "السرعة الرقمية", tint = palette.accent, modifier = Modifier.size(18.dp))
                        Text("السرعة الرقمية", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = palette.textSecondary)
                    }
                    Surface(
                        color = palette.accentSoft,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${telemetry.gear.symbol} • ${telemetry.gear.labelAr}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = telemetry.speedKmh.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 54.sp,
                            lineHeight = 56.sp
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "كم/س",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                Text(
                    text = "RPM ${telemetry.rpm} • ${if (telemetry.isObdConnected) "OBD مباشر" else "GPS مباشر"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        // Altitude + Slope % Grade Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                color = palette.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("الارتفاع", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = telemetry.altitudeMeters?.let { "${it.roundToInt()} م" } ?: "—",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary
                    )
                    Text("عن سطح البحر", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = palette.accent)
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                color = palette.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.border)
            ) {
                val gradePrefix = if (slopeGradePct > 0) "+" else ""
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("نسبة الانحدار", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = "$gradePrefix$slopeGradePct%",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (abs(slopeGradePct) >= 35) palette.caution else palette.textPrimary
                    )
                    Text(
                        text = when {
                            slopeGradePct > 3 -> "صعود طعس"
                            slopeGradePct < -3 -> "نزول منحدر"
                            else -> "أرض مستوية"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.textSecondary
                    )
                }
            }
        }

        // Barometer + Sunset Countdown Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                color = palette.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("الضغط الجوي", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = baroHpa?.let { "${it.roundToInt()} hPa" } ?: "—",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = baroSourceLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                color = if (sunsetWarning) palette.caution.copy(alpha = 0.16f) else palette.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (sunsetWarning) palette.caution else palette.border)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Rounded.WbTwilight,
                            contentDescription = "الغروب",
                            tint = if (sunsetWarning) palette.caution else palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = sunsetLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (sunsetWarning) palette.caution else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = sunsetDetail,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun OffRoadCompassHeroCard(
    headingDeg: Float,
    qiblaBearingDeg: Float?,
    activeWaypoint: OffRoadWaypoint?,
    activeGuidance: OffRoadWaypointResult?,
    palette: OffRoadPalette,
    dialSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("offroad_big_compass_card"),
        color = palette.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.3.dp, palette.accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Explore, contentDescription = "البوصلة الكبيرة", tint = palette.accent, modifier = Modifier.size(18.dp))
                    Text("البوصلة التكتيكية 360°", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = palette.textPrimary)
                }
                if (qiblaBearingDeg != null) {
                    Text(
                        text = "القبلة ${qiblaBearingDeg.roundToInt()}°",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.qibla
                    )
                }
            }

            TacticalCompassRoseDial(
                headingDeg = headingDeg,
                qiblaBearingDeg = qiblaBearingDeg,
                waypointGuidance = activeGuidance,
                activeWaypointLabel = activeWaypoint?.labelAr,
                palette = palette,
                size = dialSize
            )

            // Active Waypoint Guidance Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.surfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (activeGuidance != null) palette.waypoint.copy(alpha = 0.55f) else palette.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeWaypoint != null && activeGuidance != null) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الهدف النشط: ${activeWaypoint.labelAr}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.waypoint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "المسافة: ${activeGuidance.distanceFormattedAr} • ${activeGuidance.directionAr} (${activeGuidance.bearingDeg.roundToInt()}°)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (activeWaypoint != null) {
                        Text(
                            text = "تم حفظ «${activeWaypoint.labelAr}» — بانتظار GPS لحساب السهم والمسافة",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    } else {
                        Text(
                            text = "احفظ نقطة (المخيم / الأسفلت) من الأسفل ليظهر سهم العودة على البوصلة",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OffRoadInclinometerPanel(
    pitchDeg: Float,
    rollDeg: Float,
    peakPitchDeg: Float,
    peakRollDeg: Float,
    tiltSafety: TiltSafetyLevel,
    tiltDangerKind: TiltDangerKind,
    rollWarningDeg: Float,
    rollDangerDeg: Float,
    pitchDangerDeg: Float,
    isUsing3DCalibration: Boolean,
    calibrationState: InclinometerCalibrationState,
    inclinometerSource: InclinometerSource,
    mountMode: InclinometerMountMode,
    resolvedMountMode: InclinometerMountMode,
    palette: OffRoadPalette,
    onCalibrateZero: () -> Unit,
    onResetPeakTilt: () -> Unit,
    onCycleMountMode: () -> Unit,
    onOpenInclinometerHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safetyColor = when (tiltSafety) {
        TiltSafetyLevel.SAFE -> palette.safe
        TiltSafetyLevel.CAUTION -> palette.caution
        TiltSafetyLevel.DANGER -> palette.danger
    }
    val sensorColor = when {
        inclinometerSource.isHardware -> palette.safe
        inclinometerSource == InclinometerSource.GPS_SLOPE_FALLBACK -> palette.caution
        else -> palette.textSecondary
    }
    val mountBadgeText = if (isUsing3DCalibration) {
        "معايرة 3D ✓"
    } else if (mountMode == InclinometerMountMode.AUTO) {
        "الوضع: تلقائي (${resolvedMountMode.labelAr})"
    } else {
        "الوضع: ${mountMode.labelAr}"
    }
    val pitchWarningDeg = (pitchDangerDeg * 0.72f).coerceIn(12f, (pitchDangerDeg - 2f).coerceAtLeast(12f))
    val headerLabel = if (tiltDangerKind != TiltDangerKind.NONE) {
        tiltDangerKind.spokenAlertAr
    } else {
        tiltSafety.labelAr
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = safetyColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.2.dp, safetyColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = safetyColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "خطر ≥ ${rollDangerDeg.roundToInt()}° / ${pitchDangerDeg.roundToInt()}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TacticalInclinometerGauge(
                titleAr = "الميلان الجانبي",
                angleDeg = rollDeg,
                peakAngleDeg = peakRollDeg,
                isPitch = false,
                palette = palette,
                warningThresholdDeg = rollWarningDeg,
                dangerThresholdDeg = rollDangerDeg,
                modifier = Modifier.weight(1f)
            )
            TacticalInclinometerGauge(
                titleAr = "الصعود والنزول",
                angleDeg = pitchDeg,
                peakAngleDeg = peakPitchDeg,
                isPitch = true,
                palette = palette,
                warningThresholdDeg = pitchWarningDeg,
                dangerThresholdDeg = pitchDangerDeg,
                modifier = Modifier.weight(1f)
            )
        }

        if (calibrationState.isCalibrating || calibrationState.statusTextAr.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offroad_calibration_progress_banner"),
                color = palette.accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, palette.accent)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = calibrationState.statusTextAr.ifBlank { "جاري التصفير... ثبت السيارة" },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary
                    )
                    if (calibrationState.isCalibrating) {
                        LinearProgressIndicator(
                            progress = { calibrationState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = palette.accent,
                            trackColor = palette.surface
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onCycleMountMode)
                .testTag("offroad_inclinometer_mount_mode_button"),
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, sensorColor.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = inclinometerSource.labelAr,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = sensorColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = mountBadgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    maxLines = 1
                )
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenInclinometerHub)
                .testTag("offroad_open_inclinometer_hub_button"),
            color = palette.accent.copy(alpha = 0.16f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.2.dp, palette.accent.copy(alpha = 0.72f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sensors,
                    contentDescription = "مصادر الميلان والتجربة",
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "مصادر الميلان والمحاور والتحذيرات",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !calibrationState.isCalibrating, onClick = onCalibrateZero)
                    .testTag("offroad_calibrate_zero_button"),
                color = palette.surfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "تصفير الميزان", tint = palette.accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (calibrationState.isCalibrating) "جاري التصفير..." else "تصفير الميزان",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onResetPeakTilt)
                    .testTag("offroad_reset_peak_button"),
                color = palette.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تصفير الأعلى", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تصفير الأعلى", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun OffRoadBottomDeckTabs(
    selectedTab: OffRoadDeckTab,
    selectedTerrainBadge: String,
    trailCount: Int,
    isRecordingTrail: Boolean,
    waypointsCount: Int,
    fuelStatus: FuelGuardStatus,
    fuelRangeKm: Int,
    checklistDoneCount: Int,
    palette: OffRoadPalette,
    onSelectTab: (OffRoadDeckTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OffRoadDeckTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val badge = when (tab) {
                OffRoadDeckTab.TERRAIN -> selectedTerrainBadge
                OffRoadDeckTab.TRAIL -> if (isRecordingTrail) "● $trailCount" else "$trailCount"
                OffRoadDeckTab.WAYPOINTS -> "$waypointsCount"
                OffRoadDeckTab.FUEL -> "${fuelRangeKm}كم"
                OffRoadDeckTab.CHECKLIST -> "$checklistDoneCount/${OffRoadNavigationMath.checklistItems.size}"
            }
            val fuelAlertBorder = tab == OffRoadDeckTab.FUEL && fuelStatus == FuelGuardStatus.TURN_BACK_NOW
            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(tab) }
                    .testTag("offroad_tab_${tab.id}"),
                color = when {
                    selected -> if (fuelAlertBorder) palette.danger else palette.accent
                    fuelAlertBorder -> palette.danger.copy(alpha = 0.22f)
                    else -> palette.surface
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    width = if (fuelAlertBorder || selected) 1.3.dp else 1.dp,
                    color = when {
                        fuelAlertBorder -> palette.danger
                        selected -> palette.accent
                        else -> palette.border
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.labelAr,
                        tint = if (selected) Color(0xFF0A0D12) else if (fuelAlertBorder) palette.danger else palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${tab.labelAr} ($badge)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) Color(0xFF0A0D12) else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun OffRoadTrailTabContent(
    telemetry: VehicleTelemetryState,
    trailPoints: List<OffRoadTrailPoint>,
    waypoints: List<OffRoadWaypoint>,
    activeWaypointId: String?,
    isRecording: Boolean,
    isWide: Boolean,
    palette: OffRoadPalette,
    onToggleRecording: (Boolean) -> Unit,
    onClearTrail: () -> Unit,
    onTargetTrailStart: () -> Unit
) {
    val totalTrailMeters = remember(trailPoints) {
        OffRoadNavigationMath.computeTrailTotalDistanceMeters(trailPoints)
    }
    val directBackToStartMeters = remember(trailPoints, telemetry.latitude, telemetry.longitude) {
        val start = trailPoints.firstOrNull()
        val lat = telemetry.latitude
        val lon = telemetry.longitude
        if (start != null && lat != null && lon != null) {
            OffRoadNavigationMath.haversineDistanceMeters(lat, lon, start.latitude, start.longitude)
        } else null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        val controls: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "مسار العودة الأثرية (100% بدون إنترنت)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "يرسم أثر سيارتك في الصحراء كل 15 متر لتتبع نفس المسار بالعودة دون شبكة.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("مسافة المسار", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            Text(
                                text = OffRoadNavigationMath.formatOfflineDistanceAr(totalTrailMeters),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.trail
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("للبداية مباشرة", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            Text(
                                text = directBackToStartMeters?.let { OffRoadNavigationMath.formatOfflineDistanceAr(it) } ?: "—",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.safe
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleRecording(!isRecording) }
                            .testTag("offroad_trail_record_button"),
                        color = if (isRecording) palette.danger else palette.safe,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Rounded.Pause else Icons.Rounded.FiberManualRecord,
                                contentDescription = if (isRecording) "إيقاف التسجيل" else "بدء تسجيل الأثر",
                                tint = Color(0xFF0A0D12),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRecording) "إيقاف التسجيل" else "بدء تسجيل الأثر",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color(0xFF0A0D12)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = trailPoints.isNotEmpty(), onClick = onTargetTrailStart)
                            .testTag("offroad_target_trail_start_button"),
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (trailPoints.isNotEmpty()) palette.safe else palette.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = "العودة للبداية", tint = palette.safe, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("توجيه للبداية", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = trailPoints.isNotEmpty(), onClick = onClearTrail)
                            .testTag("offroad_clear_trail_button"),
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "مسح المسار", tint = palette.danger, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OfflineBreadcrumbRadarCanvas(
                    currentLat = telemetry.latitude,
                    currentLon = telemetry.longitude,
                    headingDeg = telemetry.compassBearingDeg,
                    trailPoints = trailPoints,
                    waypoints = waypoints,
                    activeWaypointId = activeWaypointId,
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                controls(Modifier.weight(1.15f))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OfflineBreadcrumbRadarCanvas(
                    currentLat = telemetry.latitude,
                    currentLon = telemetry.longitude,
                    headingDeg = telemetry.compassBearingDeg,
                    trailPoints = trailPoints,
                    waypoints = waypoints,
                    activeWaypointId = activeWaypointId,
                    palette = palette
                )
                controls(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun OffRoadWaypointsAndSosTabContent(
    telemetry: VehicleTelemetryState,
    waypoints: List<OffRoadWaypoint>,
    activeWaypointId: String?,
    palette: OffRoadPalette,
    onSavePreset: (OffRoadWaypointPreset) -> Unit,
    onImportCoordinate: (labelAr: String, lat: Double, lon: Double) -> Unit,
    onOpenQrSos: () -> Unit,
    onSelectWaypoint: (String) -> Unit,
    onDeleteWaypoint: (String) -> Unit
) {
    val context = LocalContext.current
    val dmsCoords = remember(telemetry.latitude, telemetry.longitude) {
        OffRoadNavigationMath.formatCoordinatesDms(telemetry.latitude, telemetry.longitude)
    }
    val decimalCoords = remember(telemetry.latitude, telemetry.longitude) {
        formatCoordinatesCompact(telemetry.latitude, telemetry.longitude)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Emergency DMS / SOS Coordinates + Offline QR Share Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.2.dp, palette.danger.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "إحداثيات الطوارئ (DMS / SOS)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.danger
                    )
                    Text(
                        text = dmsCoords,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "$decimalCoords • الارتفاع: ${telemetry.altitudeMeters?.let { "${it.roundToInt()} م" } ?: "—"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenQrSos)
                            .testTag("offroad_open_qr_sos_button"),
                        color = palette.accent,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = "باركود QR", tint = Color(0xFF0A0D12), modifier = Modifier.size(18.dp))
                            Text("باركود QR", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color(0xFF0A0D12))
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val payload = "موقعي الحالي (طوارئ):\nDMS: $dmsCoords\nGPS: $decimalCoords"
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("SOS Coordinates", payload))
                                Toast.makeText(context, "تم نسخ إحداثيات الطوارئ ✓", Toast.LENGTH_SHORT).show()
                            }
                            .testTag("offroad_copy_sos_button"),
                        color = palette.danger.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.danger)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ الإحداثيات", tint = palette.danger, modifier = Modifier.size(18.dp))
                            Text("نسخ SOS", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                        }
                    }
                }
            }
        }

        // Feature 2: Paste Friend's Coordinate or Google Maps Link Offline
        OffRoadQuickCoordinateImportCard(
            palette = palette,
            onAddCoordinateTarget = onImportCoordinate
        )

        // 1-Tap Preset Save Buttons
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "حفظ موقعك الحالي بضغطة واحدة (تعمل بدون إنترنت):",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        OffRoadWaypointPreset.CAMP,
                        OffRoadWaypointPreset.CAR,
                        OffRoadWaypointPreset.ASPHALT_ENTRY,
                        OffRoadWaypointPreset.WATER_VALLEY
                    ).forEach { preset ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSavePreset(preset) }
                                .testTag("offroad_save_preset_${preset.id}"),
                            color = palette.accentSoft,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.accent)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = preset.labelAr, tint = palette.accent, modifier = Modifier.size(18.dp))
                                Text("حفظ ${preset.labelAr}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                            }
                        }
                    }
                }

                // Saved Waypoints List
                if (waypoints.isEmpty()) {
                    Text(
                        text = "لا توجد نقاط محفوظة بعد — اختر أي زر بالأعلى لحفظ موقعك الحالي والرجوع له بالسهم على البوصلة.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                } else {
                    waypoints.forEach { wp ->
                        val isActive = wp.id == activeWaypointId
                        val guidance = if (telemetry.latitude != null && telemetry.longitude != null) {
                            OffRoadNavigationMath.computeWaypointGuidance(
                                currentLat = telemetry.latitude,
                                currentLon = telemetry.longitude,
                                currentHeadingDeg = telemetry.compassBearingDeg,
                                targetLat = wp.latitude,
                                targetLon = wp.longitude
                            )
                        } else null
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectWaypoint(wp.id) }
                                .testTag("offroad_waypoint_item_${wp.id}"),
                            color = if (isActive) palette.waypoint.copy(alpha = 0.16f) else palette.surfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (isActive) palette.waypoint else palette.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            imageVector = if (wp.presetId == OffRoadWaypointPreset.CAR.id) Icons.Rounded.DirectionsCar else Icons.Rounded.Place,
                                            contentDescription = wp.labelAr,
                                            tint = if (isActive) palette.waypoint else palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (isActive) "${wp.labelAr} (الهدف النشط)" else wp.labelAr,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (guidance != null) {
                                            "المسافة: ${guidance.distanceFormattedAr} • اتجاه ${guidance.directionAr} (${guidance.bearingDeg.roundToInt()}°)"
                                        } else {
                                            formatCoordinatesCompact(wp.latitude, wp.longitude)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isActive) palette.waypoint else palette.textSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteWaypoint(wp.id) },
                                    modifier = Modifier.testTag("offroad_delete_waypoint_${wp.id}")
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف النقطة", tint = palette.danger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OffRoadChecklistTabContent(
    checkedIds: Set<String>,
    palette: OffRoadPalette,
    onToggleItem: (String) -> Unit,
    onResetChecklist: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "قائمة تحقق الكشتة والتطعيس (${checkedIds.size}/${OffRoadNavigationMath.checklistItems.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.textPrimary
                )
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onResetChecklist)
                        .testTag("offroad_reset_checklist_button"),
                    color = palette.surfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("تصفير القائمة", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    }
                }
            }

            OffRoadChecklistGroup.entries.forEach { group ->
                Text(
                    text = group.labelAr,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent
                )
                OffRoadNavigationMath.checklistItems
                    .filter { it.group == group }
                    .forEach { item ->
                        val checked = item.id in checkedIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleItem(item.id) }
                                .testTag("offroad_checklist_${item.id}"),
                            color = if (checked) palette.safe.copy(alpha = 0.14f) else palette.surfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (checked) palette.safe else palette.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = item.titleAr,
                                    tint = if (checked) palette.safe else palette.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.titleAr,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (checked) palette.safe else palette.textPrimary
                                    )
                                    Text(
                                        text = item.subtitleAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
            }
        }
    }
}
