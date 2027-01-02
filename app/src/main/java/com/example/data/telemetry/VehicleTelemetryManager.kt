package com.example.data.telemetry

import android.annotation.SuppressLint
import android.app.UiModeManager
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Display
import android.view.Surface
import com.example.data.preferences.HeadlightSourceMode
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class DriveGear(val symbol: String, val labelAr: String) {
    PARK("P", "توقف"),
    REVERSE("R", "رجوع"),
    NEUTRAL("N", "حياد"),
    DRIVE("D", "قيادة"),
    FOUR_HIGH("4H", "دفع رباعي"),
    FOUR_LOW("4L", "دبل ثقيل")
}

data class TireInfo(
    val id: String,
    val labelAr: String,
    val pressurePsi: Int,
    val tempC: Int,
    val pressurePsiExact: Float = pressurePsi.toFloat()
) {
    val isLow: Boolean get() = pressurePsi < 30
    val isCriticalLow: Boolean get() = pressurePsi <= 25
    val isHigh: Boolean get() = pressurePsi > 40
    val isWarning: Boolean get() = isLow || isHigh
}

enum class TurnSignalState(val id: String, val labelAr: String) {
    NONE("none", "متوقف"),
    LEFT("left", "إشارة يسار"),
    RIGHT("right", "إشارة يمين"),
    HAZARD("hazard", "فلشر الخطر")
}

object DrivingDynamicsDetector {
    /**
     * Evaluates whether the vehicle is actively decelerating/braking from GPS speed delta
     * and optional linear accelerometer magnitude (m/s^2). Returns (isBraking, intensity 0..1).
     */
    fun evaluateBraking(
        prevSpeedKmh: Int,
        currentSpeedKmh: Int,
        dtSec: Double,
        linearAccelMagnitudeMs2: Float = 0f
    ): Pair<Boolean, Float> {
        val safeDt = if (dtSec.isFinite() && dtSec in 0.2..4.5) dtSec else 0.0
        val gpsDecelKmhPerSec = if (safeDt > 0.0 && prevSpeedKmh > currentSpeedKmh) {
            ((prevSpeedKmh - currentSpeedKmh) / safeDt).toFloat()
        } else {
            0f
        }
        val gpsBrakeIntensity = if (gpsDecelKmhPerSec >= 3.2f && prevSpeedKmh >= 5) {
            ((gpsDecelKmhPerSec - 2.5f) / 14.0f).coerceIn(0.35f, 1f)
        } else {
            0f
        }
        val sensorBrakeIntensity = if (
            currentSpeedKmh >= 4 &&
            linearAccelMagnitudeMs2.isFinite() &&
            linearAccelMagnitudeMs2 >= 1.55f
        ) {
            ((linearAccelMagnitudeMs2 - 1.2f) / 3.5f).coerceIn(0.35f, 1f)
        } else {
            0f
        }
        val intensity = maxOf(gpsBrakeIntensity, sensorBrakeIntensity)
        return (intensity > 0f) to intensity
    }

    /**
     * Detects left/right turning from GPS course bearing rate (deg/sec) while moving.
     */
    fun evaluateTurnSignal(
        prevBearingDeg: Float?,
        currentBearingDeg: Float?,
        dtSec: Double,
        speedKmh: Int
    ): TurnSignalState {
        if (prevBearingDeg == null || currentBearingDeg == null) return TurnSignalState.NONE
        if (!prevBearingDeg.isFinite() || !currentBearingDeg.isFinite()) return TurnSignalState.NONE
        if (speedKmh < 6 || !dtSec.isFinite() || dtSec !in 0.25..4.0) return TurnSignalState.NONE
        var diff = (currentBearingDeg - prevBearingDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        val rateDegPerSec = diff / dtSec.toFloat()
        return when {
            rateDegPerSec >= 7.5f -> TurnSignalState.RIGHT
            rateDegPerSec <= -7.5f -> TurnSignalState.LEFT
            else -> TurnSignalState.NONE
        }
    }
}

data class BrakeLightResult(
    val isBraking: Boolean,
    val intensity: Float
)

/**
 * Automatic rear brake/stop light controller with strict priority:
 * - Priority 1 (OBD2 live speed + throttle `0111` when `hasFreshObdSpeed == true`):
 *   - ON immediately when (a) `obdSpeedKmh == 0` while engine is running (`rpm > 300`) and throttle
 *     is released, OR (b) `obdSpeedKmh` drops by `>= 4 km/h` within ~0.8s while throttle is released (`< 18%`).
 *   - OFF immediately when throttle increases (`>= 18%`) OR speed accelerates (`+2 km/h`).
 * - Priority 2 (GPS fallback when `!hasFreshObdSpeed`):
 *   - ON on GPS deceleration (`>= 5 km/h` drop) OR full stop (`gpsSpeedKmh == 0` after moving),
 *     with a clean 1.2s debounce, and OFF immediately when speed accelerates (`+2 km/h`).
 */
class AutoBrakeLightController {
    private data class SpeedSample(val timeMs: Long, val speedKmh: Int)

    private val obdWindow = ArrayDeque<SpeedSample>()
    private val gpsWindow = ArrayDeque<SpeedSample>()

    private var lastThrottlePercent: Int? = null
    private var obdBrakingActive: Boolean = false
    private var obdBrakeHoldUntilMs: Long = 0L
    private var obdMinSpeedWhileBraking: Int = Int.MAX_VALUE
    private var obdBrakeIntensity: Float = 0f

    private var gpsHasMovedSinceStop: Boolean = false
    private var gpsBrakeHoldUntilMs: Long = 0L
    private var gpsBrakingActive: Boolean = false
    private var gpsMinSpeedWhileBraking: Int = Int.MAX_VALUE
    private var gpsBrakeIntensity: Float = 0f

    fun reset() {
        obdWindow.clear()
        gpsWindow.clear()
        lastThrottlePercent = null
        obdBrakingActive = false
        obdBrakeHoldUntilMs = 0L
        obdMinSpeedWhileBraking = Int.MAX_VALUE
        obdBrakeIntensity = 0f
        gpsHasMovedSinceStop = false
        gpsBrakeHoldUntilMs = 0L
        gpsBrakingActive = false
        gpsMinSpeedWhileBraking = Int.MAX_VALUE
        gpsBrakeIntensity = 0f
    }

    fun clearObdState() {
        obdWindow.clear()
        lastThrottlePercent = null
        obdBrakingActive = false
        obdBrakeHoldUntilMs = 0L
        obdMinSpeedWhileBraking = Int.MAX_VALUE
        obdBrakeIntensity = 0f
    }

    fun onObdSample(
        obdSpeedKmh: Int,
        rpm: Int,
        throttlePercent: Int?,
        nowMillis: Long
    ): BrakeLightResult {
        val speed = obdSpeedKmh.coerceAtLeast(0)
        val prevThrottle = lastThrottlePercent
        if (throttlePercent != null) {
            lastThrottlePercent = throttlePercent
        }
        val effectiveThrottle = throttlePercent ?: prevThrottle
        val throttleReleased = effectiveThrottle == null || effectiveThrottle < 18
        val throttlePressedOrIncreased = throttlePercent != null && (
            throttlePercent >= 18 && (
                obdBrakingActive ||
                    (prevThrottle != null && throttlePercent > prevThrottle) ||
                    prevThrottle == null
                )
            )

        obdWindow.addLast(SpeedSample(nowMillis, speed))
        while (obdWindow.size > 1 && (nowMillis - obdWindow.first().timeMs) > 850L) {
            obdWindow.removeFirst()
        }
        val prevSpeed = if (obdWindow.size >= 2) obdWindow[obdWindow.size - 2].speedKmh else speed
        val maxSpeedInWindow = obdWindow.maxOfOrNull { it.speedKmh } ?: speed
        val dropInWindow = maxSpeedInWindow - speed

        val speedAccelerated = (obdBrakingActive && speed - obdMinSpeedWhileBraking >= 2) ||
            (speed - prevSpeed >= 2)

        // Immediate OFF when throttle increases / presses OR speed accelerates (+2 km/h)
        if (throttlePressedOrIncreased || speedAccelerated) {
            obdBrakingActive = false
            obdBrakeHoldUntilMs = 0L
            obdMinSpeedWhileBraking = Int.MAX_VALUE
            obdBrakeIntensity = 0f
            return BrakeLightResult(false, 0f)
        }

        // Priority 1(a): Stopped (0 km/h) with engine running (rpm > 300) and throttle released
        if (speed == 0 && rpm > 300 && throttleReleased) {
            obdBrakingActive = true
            obdMinSpeedWhileBraking = 0
            obdBrakeHoldUntilMs = nowMillis + 800L
            obdBrakeIntensity = 0.72f
            return BrakeLightResult(true, obdBrakeIntensity)
        }

        // Priority 1(b): Speed drops >= 4 km/h within ~0.8s while throttle is released (< 18%)
        if (speed < prevSpeed && dropInWindow >= 4 && throttleReleased) {
            val intensity = (0.45f + ((dropInWindow - 4) / 14f)).coerceIn(0.45f, 1.0f)
            obdBrakingActive = true
            obdMinSpeedWhileBraking = minOf(obdMinSpeedWhileBraking, speed)
            obdBrakeHoldUntilMs = nowMillis + 800L
            obdBrakeIntensity = intensity
            return BrakeLightResult(true, intensity)
        }

        // Short continuity hold while still decelerating with throttle released
        if (obdBrakingActive && speed > 0 && throttleReleased && nowMillis <= obdBrakeHoldUntilMs) {
            obdMinSpeedWhileBraking = minOf(obdMinSpeedWhileBraking, speed)
            return BrakeLightResult(true, obdBrakeIntensity.coerceAtLeast(0.45f))
        }

        obdBrakingActive = false
        obdBrakeHoldUntilMs = 0L
        obdMinSpeedWhileBraking = Int.MAX_VALUE
        obdBrakeIntensity = 0f
        return BrakeLightResult(false, 0f)
    }

    fun onGpsSample(
        gpsSpeedKmh: Int,
        nowMillis: Long,
        linearAccelMagnitudeMs2: Float = 0f
    ): BrakeLightResult {
        val speed = gpsSpeedKmh.coerceAtLeast(0)
        gpsWindow.addLast(SpeedSample(nowMillis, speed))
        while (gpsWindow.size > 1 && (nowMillis - gpsWindow.first().timeMs) > 1_800L) {
            gpsWindow.removeFirst()
        }
        val prevSpeed = if (gpsWindow.size >= 2) gpsWindow[gpsWindow.size - 2].speedKmh else speed
        val maxSpeedInWindow = gpsWindow.maxOfOrNull { it.speedKmh } ?: speed
        val dropInWindow = maxSpeedInWindow - speed

        if (speed >= 5) {
            gpsHasMovedSinceStop = true
        }

        val speedAccelerated = (gpsBrakingActive && speed - gpsMinSpeedWhileBraking >= 2) ||
            (speed - prevSpeed >= 2)

        if (speedAccelerated) {
            gpsBrakingActive = false
            gpsBrakeHoldUntilMs = 0L
            gpsMinSpeedWhileBraking = Int.MAX_VALUE
            gpsBrakeIntensity = 0f
            return BrakeLightResult(false, 0f)
        }

        // Full stop after moving
        if (speed == 0 && gpsHasMovedSinceStop) {
            gpsBrakingActive = true
            gpsMinSpeedWhileBraking = 0
            gpsBrakeHoldUntilMs = nowMillis + 1_200L
            gpsBrakeIntensity = 0.68f
            return BrakeLightResult(true, gpsBrakeIntensity)
        }

        // GPS deceleration >= 5 km/h drop (or linear accelerometer braking assist)
        val gpsSpeedDecel = speed < prevSpeed && dropInWindow >= 5
        val sensorDecel = speed >= 4 &&
            linearAccelMagnitudeMs2.isFinite() &&
            linearAccelMagnitudeMs2 >= 1.55f &&
            speed <= prevSpeed
        if (gpsSpeedDecel || sensorDecel) {
            val dropIntensity = if (gpsSpeedDecel) {
                (0.45f + ((dropInWindow - 5) / 14f)).coerceIn(0.45f, 1.0f)
            } else {
                0f
            }
            val sensorIntensity = if (sensorDecel) {
                ((linearAccelMagnitudeMs2 - 1.2f) / 3.5f).coerceIn(0.35f, 1f)
            } else {
                0f
            }
            val intensity = maxOf(dropIntensity, sensorIntensity).coerceIn(0.40f, 1.0f)
            gpsBrakingActive = true
            gpsMinSpeedWhileBraking = minOf(gpsMinSpeedWhileBraking, speed)
            gpsBrakeHoldUntilMs = nowMillis + 1_200L
            gpsBrakeIntensity = intensity
            return BrakeLightResult(true, intensity)
        }

        // Clean 1.2s debounce hold after GPS deceleration trigger
        if (gpsBrakingActive && nowMillis <= gpsBrakeHoldUntilMs) {
            gpsMinSpeedWhileBraking = minOf(gpsMinSpeedWhileBraking, speed)
            return BrakeLightResult(true, gpsBrakeIntensity.coerceAtLeast(0.45f))
        }

        gpsBrakingActive = false
        gpsBrakeHoldUntilMs = 0L
        gpsMinSpeedWhileBraking = Int.MAX_VALUE
        gpsBrakeIntensity = 0f
        return BrakeLightResult(false, 0f)
    }
}

/**
 * Automatic Left / Right turn signal controller driven by live speed (OBD2 first -> GPS fallback)
 * and real-time heading/bearing (or gyro yaw) delta:
 * - Triggers LEFT (`<= -12°`) or RIGHT (`>= +12°`) on a sustained turn while moving `>= 6 km/h`.
 * - Cancels cleanly once heading stabilizes (`< 4°` change for `1.5s`).
 */
class AutoTurnSignalController(
    private val minSpeedKmh: Int = 6,
    private val triggerTurnDeg: Float = 12f,
    private val stableThresholdDeg: Float = 4f,
    private val stableCancelDurationMs: Long = 1_500L,
    private val turnWindowMs: Long = 2_800L
) {
    private data class HeadingSample(val timeMs: Long, val headingDeg: Float)

    private val history = ArrayDeque<HeadingSample>()
    private var activeSignal: TurnSignalState = TurnSignalState.NONE
    private var stableAnchorHeadingDeg: Float? = null
    private var stableSinceMs: Long? = null

    val currentSignal: TurnSignalState get() = activeSignal

    fun reset() {
        history.clear()
        activeSignal = TurnSignalState.NONE
        stableAnchorHeadingDeg = null
        stableSinceMs = null
    }

    private fun signedAngleDelta(fromDeg: Float, toDeg: Float): Float {
        var diff = (toDeg - fromDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    fun onHeadingSample(
        headingDeg: Float,
        speedKmh: Int,
        nowMillis: Long
    ): TurnSignalState {
        if (!headingDeg.isFinite()) return activeSignal
        val normalized = ((headingDeg % 360f) + 360f) % 360f

        history.addLast(HeadingSample(nowMillis, normalized))
        while (history.size > 1 && (nowMillis - history.first().timeMs) > turnWindowMs) {
            history.removeFirst()
        }

        val cumulativeDelta = computeSustainedDeltaDeg()

        if (activeSignal == TurnSignalState.NONE) {
            if (speedKmh < minSpeedKmh) {
                while (history.size > 1) history.removeFirst()
                return TurnSignalState.NONE
            }
            if (cumulativeDelta >= triggerTurnDeg) {
                activeSignal = TurnSignalState.RIGHT
                stableAnchorHeadingDeg = normalized
                stableSinceMs = nowMillis
            } else if (cumulativeDelta <= -triggerTurnDeg) {
                activeSignal = TurnSignalState.LEFT
                stableAnchorHeadingDeg = normalized
                stableSinceMs = nowMillis
            }
            return activeSignal
        }

        if (speedKmh >= minSpeedKmh) {
            if (activeSignal == TurnSignalState.LEFT && cumulativeDelta >= triggerTurnDeg) {
                activeSignal = TurnSignalState.RIGHT
                stableAnchorHeadingDeg = normalized
                stableSinceMs = nowMillis
                return activeSignal
            } else if (activeSignal == TurnSignalState.RIGHT && cumulativeDelta <= -triggerTurnDeg) {
                activeSignal = TurnSignalState.LEFT
                stableAnchorHeadingDeg = normalized
                stableSinceMs = nowMillis
                return activeSignal
            }
        }

        val anchor = stableAnchorHeadingDeg
        if (anchor == null) {
            stableAnchorHeadingDeg = normalized
            stableSinceMs = nowMillis
            return activeSignal
        }

        val driftFromAnchor = abs(signedAngleDelta(anchor, normalized))
        if (driftFromAnchor < stableThresholdDeg) {
            val since = stableSinceMs ?: nowMillis.also { stableSinceMs = it }
            if ((nowMillis - since) >= stableCancelDurationMs) {
                activeSignal = TurnSignalState.NONE
                stableAnchorHeadingDeg = null
                stableSinceMs = null
                history.clear()
                history.addLast(HeadingSample(nowMillis, normalized))
            }
        } else {
            stableAnchorHeadingDeg = normalized
            stableSinceMs = nowMillis
        }
        return activeSignal
    }

    fun tickStabilityCheck(nowMillis: Long): TurnSignalState {
        val since = stableSinceMs
        if (activeSignal != TurnSignalState.NONE && since != null && (nowMillis - since) >= stableCancelDurationMs) {
            activeSignal = TurnSignalState.NONE
            stableAnchorHeadingDeg = null
            stableSinceMs = null
        }
        return activeSignal
    }

    private fun computeSustainedDeltaDeg(): Float {
        if (history.size < 2) return 0f
        var total = 0f
        var direction = 0
        for (i in history.size - 1 downTo 1) {
            val step = signedAngleDelta(history[i - 1].headingDeg, history[i].headingDeg)
            if (abs(step) < 1.0f) continue
            val stepDir = if (step > 0f) 1 else -1
            if (direction == 0) {
                direction = stepDir
                total += step
            } else if (stepDir == direction) {
                total += step
            } else {
                break
            }
        }
        return total
    }
}

data class VehicleTelemetryState(
    val speedKmh: Int = 0,
    val rawObdSpeedKmh: Int? = null,
    val rpm: Int = 750,
    val engineTempC: Int = 88,
    val gearboxTempC: Int = 78,
    val gear: DriveGear = DriveGear.PARK,
    val batteryVolts: Float = 14.1f,
    val fuelPercent: Int = 74,
    val compassBearingDeg: Float = 0f,
    val hasLiveCompassSensor: Boolean = false,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val hasInclinometerSensor: Boolean = false,
    val inclinometerSource: InclinometerSource = InclinometerSource.NONE,
    val inclinometerPreferredMode: InclinometerPreferredMode = InclinometerPreferredMode.AUTO_SMART,
    val inclinometerMountMode: InclinometerMountMode = InclinometerMountMode.AUTO,
    val resolvedInclinometerMountMode: InclinometerMountMode = InclinometerMountMode.DASHBOARD_UPRIGHT,
    val antiVibrationTiltFilterEnabled: Boolean = true,
    val isUsing3DGravityCalibration: Boolean = false,
    val longitudinalAccelMs2: Float = 0f,
    val sensorInventory: DeviceSensorInventory = DeviceSensorInventory(),
    val altitudeMeters: Double? = null,
    val barometricPressureHpa: Float? = null,
    val hasBarometerSensor: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val hasGpsLock: Boolean = false,
    val isDemoSimulationActive: Boolean = false,
    val isBraking: Boolean = false,
    val brakeIntensity: Float = 0f,
    val turnSignal: TurnSignalState = TurnSignalState.NONE,
    val isHazardFlasherActive: Boolean = false,
    val systemHeadlightsOn: Boolean = false,
    val canbusHeadlightsOn: Boolean? = null,
    val obdHeadlightsOn: Boolean? = null,
    val effectiveHeadlightsOn: Boolean = false,
    val activeHeadlightsSourceAr: String = "وقت الغروب",
    val canbusTurnSignal: TurnSignalState = TurnSignalState.NONE,
    val obdTurnSignal: TurnSignalState? = null,
    val activeTurnSignalSourceAr: String = "GPS",
    val frontLeftTire: TireInfo = TireInfo("FL", "أمامي يسار", 35, 33),
    val frontRightTire: TireInfo = TireInfo("FR", "أمامي يمين", 35, 34),
    val rearLeftTire: TireInfo = TireInfo("RL", "خلفي يسار", 34, 32),
    val rearRightTire: TireInfo = TireInfo("RR", "خلفي يمين", 34, 32),
    val spareTirePsi: Int = 36,
    val currentStreetName: String? = null,
    val gpsRoadSpeedLimitKmh: Int? = null,
    val roadSpeedSourceAr: String = "يدوي",
    val showStreetEntryAlert: Boolean = false,
    val streetEntryEventId: Long = 0L,
    val isObdConnected: Boolean = false,
    val obdStatusLabelAr: String = "بدون قطعة (وضع قياسي)",
    val hasLiveEngineTemp: Boolean = false,
    val hasLiveGearboxTemp: Boolean = false,
    val hasLiveTpms: Boolean = false,
    val isTpmsCachedFromStorage: Boolean = false
)

data class ResolvedHeadlightsResult(
    val headlightsOn: Boolean,
    val activeSourceAr: String
)

data class ResolvedTurnSignalResult(
    val turnSignal: TurnSignalState,
    val activeSourceAr: String
)

fun resolveEffectiveHeadlights(
    lightSourceMode: String,
    systemHeadlightsOn: Boolean,
    hasObservedSystemIllTransition: Boolean,
    canbusHeadlightsOn: Boolean?,
    obdHeadlightsOn: Boolean?,
    isObdConnected: Boolean,
    gpsSunsetNightNow: Boolean,
    canbusSourceLabelAr: String = "كانبس الشاشة",
    ambientLightDarkNow: Boolean? = null
): ResolvedHeadlightsResult {
    return when (HeadlightSourceMode.fromId(lightSourceMode)) {
        HeadlightSourceMode.GPS_SUNSET -> ResolvedHeadlightsResult(
            headlightsOn = gpsSunsetNightNow,
            activeSourceAr = "وقت الغروب"
        )

        HeadlightSourceMode.SYSTEM_ILL -> if (canbusHeadlightsOn != null) {
            ResolvedHeadlightsResult(
                headlightsOn = canbusHeadlightsOn,
                activeSourceAr = canbusSourceLabelAr
            )
        } else {
            ResolvedHeadlightsResult(
                headlightsOn = systemHeadlightsOn,
                activeSourceAr = "شاشة السيارة"
            )
        }

        HeadlightSourceMode.OBD2 -> if (isObdConnected && obdHeadlightsOn != null) {
            ResolvedHeadlightsResult(
                headlightsOn = obdHeadlightsOn,
                activeSourceAr = "OBD2"
            )
        } else {
            ResolvedHeadlightsResult(
                headlightsOn = gpsSunsetNightNow || ambientLightDarkNow == true,
                activeSourceAr = if (!gpsSunsetNightNow && ambientLightDarkNow == true) {
                    "حساس الإضاءة (احتياطي)"
                } else {
                    "وقت الغروب (احتياطي)"
                }
            )
        }

        HeadlightSourceMode.AUTO -> when {
            canbusHeadlightsOn != null -> ResolvedHeadlightsResult(
                headlightsOn = canbusHeadlightsOn,
                activeSourceAr = canbusSourceLabelAr
            )
            systemHeadlightsOn || hasObservedSystemIllTransition -> ResolvedHeadlightsResult(
                headlightsOn = systemHeadlightsOn,
                activeSourceAr = "شاشة السيارة"
            )
            isObdConnected && obdHeadlightsOn != null -> ResolvedHeadlightsResult(
                headlightsOn = obdHeadlightsOn,
                activeSourceAr = "OBD2"
            )
            gpsSunsetNightNow -> ResolvedHeadlightsResult(
                headlightsOn = true,
                activeSourceAr = "وقت الغروب"
            )
            ambientLightDarkNow == true -> ResolvedHeadlightsResult(
                headlightsOn = true,
                activeSourceAr = "حساس الإضاءة"
            )
            else -> ResolvedHeadlightsResult(
                headlightsOn = false,
                activeSourceAr = "وقت الغروب"
            )
        }
    }
}

fun resolveEffectiveTurnSignal(
    isManualHazardOn: Boolean,
    canbusListenerEnabled: Boolean,
    canbusTurnSignal: TurnSignalState,
    hasReceivedCanbusSignal: Boolean,
    canbusSourceLabelAr: String,
    obdTurnSignalSyncEnabled: Boolean,
    isObdConnected: Boolean,
    obdTurnSignal: TurnSignalState?,
    gpsTurnSignal: TurnSignalState,
    autoTurnSourceLabelAr: String = "GPS"
): ResolvedTurnSignalResult {
    return when {
        isManualHazardOn -> ResolvedTurnSignalResult(
            turnSignal = TurnSignalState.HAZARD,
            activeSourceAr = "فلشر يدوي"
        )
        canbusListenerEnabled && canbusTurnSignal != TurnSignalState.NONE -> ResolvedTurnSignalResult(
            turnSignal = canbusTurnSignal,
            activeSourceAr = canbusSourceLabelAr
        )
        obdTurnSignalSyncEnabled && isObdConnected && obdTurnSignal != null && obdTurnSignal != TurnSignalState.NONE -> ResolvedTurnSignalResult(
            turnSignal = obdTurnSignal,
            activeSourceAr = "OBD2"
        )
        gpsTurnSignal != TurnSignalState.NONE -> ResolvedTurnSignalResult(
            turnSignal = gpsTurnSignal,
            activeSourceAr = autoTurnSourceLabelAr
        )
        else -> {
            val standbySource = when {
                canbusListenerEnabled && hasReceivedCanbusSignal -> canbusSourceLabelAr
                obdTurnSignalSyncEnabled && isObdConnected && obdTurnSignal != null -> "OBD2"
                else -> autoTurnSourceLabelAr
            }
            ResolvedTurnSignalResult(
                turnSignal = TurnSignalState.NONE,
                activeSourceAr = standbySource
            )
        }
    }
}

/**
 * Lightweight observer for head-unit / Android AI Box night-mode illumination (ILL wire -> UI_MODE_NIGHT).
 */
class SystemIlluminationObserver(
    private val context: Context,
    private val onNightModeChanged: (Boolean) -> Unit
) {
    @Volatile
    private var isRegistered: Boolean = false
    @Volatile
    private var lastReportedNight: Boolean = readConfigNightModeFast()

    private val componentCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            val isNight = (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            if (isNight != lastReportedNight) {
                lastReportedNight = isNight
                onNightModeChanged(isNight)
            }
        }

        override fun onLowMemory() = Unit
    }

    fun readConfigNightModeFast(): Boolean = runCatching {
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }.getOrDefault(false)

    fun readCurrentSystemNightMode(): Boolean {
        if (readConfigNightModeFast()) return true
        return runCatching {
            val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            uiModeManager?.nightMode == UiModeManager.MODE_NIGHT_YES
        }.getOrDefault(false)
    }

    @Synchronized
    fun start() {
        if (isRegistered) return
        lastReportedNight = readCurrentSystemNightMode()
        runCatching {
            context.applicationContext.registerComponentCallbacks(componentCallbacks)
            isRegistered = true
        }
    }

    @Synchronized
    fun stop() {
        if (!isRegistered) return
        runCatching {
            context.applicationContext.unregisterComponentCallbacks(componentCallbacks)
        }
        isRegistered = false
    }
}

fun compassDirectionAr(degrees: Float): String {
    val normalized = ((degrees % 360f) + 360f) % 360f
    return when {
        normalized < 22.5f || normalized >= 337.5f -> "شمال"
        normalized < 67.5f -> "شمال شرق"
        normalized < 112.5f -> "شرق"
        normalized < 157.5f -> "جنوب شرق"
        normalized < 202.5f -> "جنوب"
        normalized < 247.5f -> "جنوب غرب"
        normalized < 292.5f -> "غرب"
        else -> "شمال غرب"
    }
}

fun formatCoordinatesCompact(lat: Double?, lon: Double?): String {
    if (lat == null || lon == null) return "بانتظار GPS"
    val latDir = if (lat >= 0.0) "N" else "S"
    val lonDir = if (lon >= 0.0) "E" else "W"
    return "${String.format(java.util.Locale.US, "%.4f", abs(lat))}°$latDir, ${String.format(java.util.Locale.US, "%.4f", abs(lon))}°$lonDir"
}

/**
 * Applies dashboard speedometer calibration to a raw OBD-II speed reading.
 * Critical invariant: when [rawSpeedKmh] is <= 0, calibrated speed is ALWAYS 0
 * so a stationary car never displays a phantom non-zero speed from fixed offset.
 */
fun computeCalibratedSpeedKmh(
    rawSpeedKmh: Int,
    calibrationPercent: Float,
    calibrationOffsetKmh: Int
): Int {
    if (rawSpeedKmh <= 0) return 0
    val safePercent = if (calibrationPercent.isFinite()) calibrationPercent.coerceIn(-10f, 10f) else 0f
    val safeOffset = calibrationOffsetKmh.coerceIn(-8, 8)
    return (rawSpeedKmh * (1f + safePercent / 100f) + safeOffset)
        .roundToInt()
        .coerceAtLeast(0)
}

/**
 * Resolves the active cockpit speedometer reading from OBD-II and GPS sources:
 * - Uses calibrated OBD-II speed ONLY when [hasFreshObdSpeed] is true and [obdRawSpeedKmh] is non-null.
 * - NEVER freezes speed simply because OBD-II is connected: immediately falls back to GPS speed
 *   ([stabilizedGpsSpeedKmh]) whenever fresh `010D` frames are unavailable or stale (>= 2500ms).
 */
fun resolveEffectiveCockpitSpeedKmh(
    hasFreshObdSpeed: Boolean,
    obdRawSpeedKmh: Int?,
    calibrationPercent: Float,
    calibrationOffsetKmh: Int,
    stabilizedGpsSpeedKmh: Int
): Int {
    if (hasFreshObdSpeed && obdRawSpeedKmh != null) {
        return computeCalibratedSpeedKmh(
            rawSpeedKmh = obdRawSpeedKmh,
            calibrationPercent = calibrationPercent,
            calibrationOffsetKmh = calibrationOffsetKmh
        )
    }
    return stabilizedGpsSpeedKmh.coerceAtLeast(0)
}

class VehicleTelemetryManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onDistanceTraveledKm: (Double) -> Unit
) {
    private val _state = MutableStateFlow(VehicleTelemetryState())
    val state: StateFlow<VehicleTelemetryState> = _state.asStateFlow()

    private var locationManager: LocationManager? = null
    private var fusedLocationClient: FusedLocationProviderClient? = null
    private var sensorManager: SensorManager? = null
    private var lastLocation: Location? = null
    private var lastHighAccuracyFixMillis: Long = 0L
    private var lastGpsMoveMillis: Long = 0L

    // Speed anti-dropout smoothing (prevents brief drops to 0 while driving)
    private var lastNonZeroSpeedKmh: Int = 0
    private var lastNonZeroSpeedMillis: Long = 0L
    private var consecutiveZeroSpeedCount: Int = 0

    // Street anti-flicker hysteresis
    private var pendingStreetName: String? = null
    private var pendingStreetHits: Int = 0

    private var demoJob: Job? = null
    private val roadSpeedService = RoadSpeedService(context)
    private var lastRoadLookupLat: Double? = null
    private var lastRoadLookupLon: Double? = null
    private var lastRoadLookupMillis: Long = 0L
    private var roadLookupJob: Job? = null
    private var streetAlertHideJob: Job? = null
    private var compassSensorThread: HandlerThread? = null

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private val sensorRotMatrix = FloatArray(9)
    private val sensorInclinationMatrix = FloatArray(9)
    private val sensorOrientation = FloatArray(3)
    private val distanceScratch = FloatArray(1)
    private var hasGravity = false
    private var hasMagnetic = false
    private var smoothedAzimuth = 0f
    private var hasSmoothedAzimuth = false
    private var smoothedPitch = 0f
    private var smoothedRoll = 0f
    private var hasSmoothedTilt = false
    private val complementaryFilter = ComplementaryTiltFilter()
    @Volatile
    private var lastLocalFilteredPitchDeg = 0f
    @Volatile
    private var lastLocalFilteredRollDeg = 0f
    @Volatile
    private var lastGyroSampleMillis = 0L
    @Volatile
    private var lastRawAccelMagMs2: Float? = null
    @Volatile
    private var lastPhoneBridgeSampleMillis = 0L
    @Volatile
    private var lastBluetoothTiltSampleMillis = 0L
    @Volatile
    private var preferredInclinometerMode: InclinometerPreferredMode = InclinometerPreferredMode.AUTO_SMART
    @Volatile
    private var antiVibrationFilterEnabled: Boolean = true
    @Volatile
    private var speedCalibrationPercent: Float = 0f
    @Volatile
    private var speedCalibrationOffsetKmh: Int = 0
    @Volatile
    private var lastRawObdSpeedKmh: Int? = null
    @Volatile
    private var lastObdSpeedMillis: Long = 0L
    @Volatile
    private var latestStabilizedGpsSpeedKmh: Int = 0

    private fun isObdSpeedFreshNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val raw = lastRawObdSpeedKmh ?: return false
        val ts = lastObdSpeedMillis
        return _state.value.isObdConnected && raw >= 0 && ts > 0L && (nowMillis - ts) < 2500L
    }
    private var lastCompassUiEmitMillis = 0L
    private var lastTiltUiEmitMillis = 0L
    private var lastBarometerUiEmitMillis = 0L
    @Volatile
    private var activeHardwareImuPriority = 0
    @Volatile
    private var lastHardwareImuMillis = 0L
    @Volatile
    private var requestedMountMode: InclinometerMountMode = InclinometerMountMode.AUTO
    @Volatile
    private var resolvedMountMode: InclinometerMountMode = InclinometerMountMode.DASHBOARD_UPRIGHT
    private var slopeAnchorLocation: Location? = null
    private var slopeAnchorAltitudeMeters: Double? = null
    @Volatile
    private var lastLinearDecelPeakMs2 = 0f
    @Volatile
    private var lastLinearDecelMillis = 0L
    private var lastGpsDynamicsSpeedKmh = 0
    private var lastGpsDynamicsBearingDeg: Float? = null
    private var lastGpsDynamicsTimeMillis = 0L
    private var lastBrakeActiveUntilMillis = 0L
    private var lastTurnActiveUntilMillis = 0L
    private var heldTurnSignal: TurnSignalState = TurnSignalState.NONE
    private val autoBrakeLightController = AutoBrakeLightController()
    private val autoTurnSignalController = AutoTurnSignalController()
    private var gyroYawIntegratedHeadingDeg: Float = 0f
    private var lastGyroYawTimestampNs: Long = 0L
    @Volatile
    private var isManualHazardOn = false

    // Multi-source headlights & turn signals (AI Box ILL / Canbus / OBD2 BCM / GPS Sunset / Ambient Light)
    @Volatile
    private var lightSourceMode: String = HeadlightSourceMode.AUTO.id
    @Volatile
    private var obdTurnSignalSyncEnabled: Boolean = false
    @Volatile
    private var canbusListenerEnabled: Boolean = true
    @Volatile
    private var systemHeadlightsOn: Boolean = false
    @Volatile
    private var initialSystemHeadlightsSample: Boolean? = null
    @Volatile
    private var hasObservedSystemIllTransition: Boolean = false
    @Volatile
    private var gpsSunsetNightNow: Boolean = false
    @Volatile
    private var ambientLightDarkNow: Boolean? = null
    @Volatile
    private var canbusHeadlightsOn: Boolean? = null
    @Volatile
    private var canbusTurnSignal: TurnSignalState = TurnSignalState.NONE
    @Volatile
    private var hasReceivedCanbusSignal: Boolean = false
    @Volatile
    private var canbusSourceLabelAr: String = "كانبس الشاشة"
    @Volatile
    private var latestObdHeadlightsOn: Boolean? = null
    @Volatile
    private var latestObdTurnSignal: TurnSignalState? = null

    private val systemIlluminationObserver = SystemIlluminationObserver(
        context = context,
        onNightModeChanged = { isNight -> updateSystemUiNightMode(isNight) }
    )

    private val canbusSignalReceiver = CanbusSignalReceiver(
        context = context,
        scope = scope,
        onSignalReceived = { update -> applyCanbusSignal(update) },
        onTurnSignalTimeout = { clearCanbusTurnSignal() }
    )

    init {
        val fastNight = systemIlluminationObserver.readConfigNightModeFast()
        systemHeadlightsOn = fastNight
        initialSystemHeadlightsSample = fastNight
        recomputeLightingAndTurnSignals()
        scope.launch(Dispatchers.Default) {
            systemIlluminationObserver.start()
            val fullNight = systemIlluminationObserver.readCurrentSystemNightMode()
            if (fullNight != systemHeadlightsOn) {
                systemHeadlightsOn = fullNight
                initialSystemHeadlightsSample = fullNight
                recomputeLightingAndTurnSignals()
            }
        }
    }

    // 3D level-ground gravity reference + latest display-aligned gravity sample for 2-second averaging
    @Volatile
    private var calibration3D = InclinometerCalibration3D()
    @Volatile
    private var latestDisplayGravityVec: FloatArray? = null
    @Volatile
    private var latestDisplayGravityMillis: Long = 0L

    // Longitudinal vehicle acceleration dv/dt (m/s^2) from OBD or GPS speed for pitch compensation
    private val longAccelLock = Any()
    @Volatile
    private var estimatedLongitudinalAccelMs2: Float = 0f
    @Volatile
    private var lastLongAccelUpdateMillis: Long = 0L
    private var lastObdSpeedForAccelKmh: Float? = null
    private var lastObdSpeedForAccelMillis: Long = 0L
    private var lastGpsSpeedForAccelKmh: Float? = null
    private var lastGpsSpeedForAccelMillis: Long = 0L

    fun setInclinometerMountMode(mode: InclinometerMountMode) {
        requestedMountMode = mode
        if (mode != InclinometerMountMode.AUTO) {
            resolvedMountMode = mode
        }
        hasSmoothedTilt = false
        complementaryFilter.reset()
        _state.update {
            it.copy(
                inclinometerMountMode = mode,
                resolvedInclinometerMountMode = resolvedMountMode
            )
        }
    }

    fun setInclinometerPreferredMode(mode: InclinometerPreferredMode) {
        preferredInclinometerMode = mode
        _state.update { it.copy(inclinometerPreferredMode = mode) }
    }

    fun setAntiVibrationTiltFilterEnabled(enabled: Boolean) {
        antiVibrationFilterEnabled = enabled
        complementaryFilter.reset()
        _state.update { it.copy(antiVibrationTiltFilterEnabled = enabled) }
    }

    fun setInclinometer3DCalibration(refGx: Float, refGy: Float, refGz: Float) {
        val next = InclinometerCalibration3D(refGx, refGy, refGz)
        if (next == calibration3D) return
        calibration3D = next
        hasSmoothedTilt = false
        complementaryFilter.reset()
        val isBuiltInActive = _state.value.inclinometerSource !in setOf(
            InclinometerSource.EXTERNAL_BLUETOOTH_IMU,
            InclinometerSource.PHONE_WIFI_BRIDGE,
            InclinometerSource.GPS_SLOPE_FALLBACK,
            InclinometerSource.NONE
        )
        _state.update {
            it.copy(isUsing3DGravityCalibration = next.isValid && isBuiltInActive)
        }
    }

    /**
     * Returns a defensive copy of the most recent display-aligned gravity vector (if fresh within 2s)
     * for 2-second averaged 3D level-ground calibration.
     */
    fun getLatestDisplayGravityVector(): FloatArray? {
        val vec = latestDisplayGravityVec ?: return null
        val age = System.currentTimeMillis() - latestDisplayGravityMillis
        if (age > 2_000L || vec.size < 3) return null
        return vec.copyOf()
    }

    private fun updateLongitudinalAccelSample(speedKmh: Float, now: Long, fromObd: Boolean) {
        if (!speedKmh.isFinite() || speedKmh < 0f) return
        synchronized(longAccelLock) {
            val prevSpeed: Float?
            val prevTime: Long
            if (fromObd) {
                prevSpeed = lastObdSpeedForAccelKmh
                prevTime = lastObdSpeedForAccelMillis
                lastObdSpeedForAccelKmh = speedKmh
                lastObdSpeedForAccelMillis = now
            } else {
                prevSpeed = lastGpsSpeedForAccelKmh
                prevTime = lastGpsSpeedForAccelMillis
                lastGpsSpeedForAccelKmh = speedKmh
                lastGpsSpeedForAccelMillis = now
            }

            if (prevSpeed == null || prevTime <= 0L || now <= prevTime) {
                if (speedKmh < 1.5f) {
                    estimatedLongitudinalAccelMs2 = 0f
                    lastLongAccelUpdateMillis = now
                }
                return
            }
            val dtSec = ((now - prevTime) / 1000.0).toFloat()
            val rawAccel = OffRoadInclinometerMath.computeLongitudinalAccelMs2(
                prevSpeedKmh = prevSpeed,
                currentSpeedKmh = speedKmh,
                dtSec = dtSec
            )
            if (rawAccel != null) {
                // Zero out low-speed GPS/OBD quantization noise when nearly stopped
                val effectiveRaw = if (speedKmh < 2f && prevSpeed < 2f) 0f else rawAccel
                val smoothed = estimatedLongitudinalAccelMs2 * 0.55f + effectiveRaw * 0.45f
                estimatedLongitudinalAccelMs2 = if (abs(smoothed) < 0.06f) 0f else smoothed.coerceIn(-6f, 6f)
                lastLongAccelUpdateMillis = now
            } else if (dtSec > 3.5f || speedKmh < 1.5f) {
                estimatedLongitudinalAccelMs2 = 0f
                lastLongAccelUpdateMillis = now
            }
        }
    }

    private fun activeLongitudinalAccelMs2(now: Long): Float {
        val age = now - lastLongAccelUpdateMillis
        if (age > 2_200L) return 0f
        val cur = estimatedLongitudinalAccelMs2
        return if (cur.isFinite()) cur.coerceIn(-6f, 6f) else 0f
    }

    fun getCurrentLocalFilteredTilt(): Pair<Float, Float> =
        lastLocalFilteredPitchDeg to lastLocalFilteredRollDeg

    fun applyPhoneBridgeTilt(pitchDeg: Float, rollDeg: Float) {
        if (!pitchDeg.isFinite() || !rollDeg.isFinite()) return
        val now = System.currentTimeMillis()
        lastPhoneBridgeSampleMillis = now
        val mode = preferredInclinometerMode
        if (mode == InclinometerPreferredMode.BUILT_IN_IMU ||
            mode == InclinometerPreferredMode.BLUETOOTH_IMU ||
            mode == InclinometerPreferredMode.GPS_SLOPE_ONLY
        ) {
            return
        }
        // In AUTO_SMART mode, external Bluetooth IMU takes priority if actively streaming
        if (mode == InclinometerPreferredMode.AUTO_SMART && (now - lastBluetoothTiltSampleMillis) < 2_500L) {
            return
        }
        val clampedP = pitchDeg.coerceIn(-89f, 89f)
        val clampedR = rollDeg.coerceIn(-89f, 89f)
        if (_state.value.isDemoSimulationActive) return
        _state.update {
            it.copy(
                pitchDeg = clampedP,
                rollDeg = clampedR,
                hasInclinometerSensor = true,
                inclinometerSource = InclinometerSource.PHONE_WIFI_BRIDGE,
                isUsing3DGravityCalibration = false
            )
        }
    }

    fun applyExternalBluetoothTilt(pitchDeg: Float, rollDeg: Float) {
        if (!pitchDeg.isFinite() || !rollDeg.isFinite()) return
        val now = System.currentTimeMillis()
        lastBluetoothTiltSampleMillis = now
        val mode = preferredInclinometerMode
        if (mode == InclinometerPreferredMode.BUILT_IN_IMU ||
            mode == InclinometerPreferredMode.PHONE_BRIDGE ||
            mode == InclinometerPreferredMode.GPS_SLOPE_ONLY
        ) {
            return
        }
        val clampedP = pitchDeg.coerceIn(-89f, 89f)
        val clampedR = rollDeg.coerceIn(-89f, 89f)
        if (_state.value.isDemoSimulationActive) return
        _state.update {
            it.copy(
                pitchDeg = clampedP,
                rollDeg = clampedR,
                hasInclinometerSensor = true,
                inclinometerSource = InclinometerSource.EXTERNAL_BLUETOOTH_IMU,
                isUsing3DGravityCalibration = false
            )
        }
    }

    private fun emitBuiltInTiltIfAllowed(
        now: Long,
        pitchDeg: Float,
        rollDeg: Float,
        source: InclinometerSource,
        mountMode: InclinometerMountMode
    ) {
        if (!pitchDeg.isFinite() || !rollDeg.isFinite()) return
        val current = _state.value
        if (current.isDemoSimulationActive) return
        val mode = preferredInclinometerMode
        if (mode == InclinometerPreferredMode.PHONE_BRIDGE ||
            mode == InclinometerPreferredMode.BLUETOOTH_IMU ||
            mode == InclinometerPreferredMode.GPS_SLOPE_ONLY
        ) {
            return
        }
        if (mode == InclinometerPreferredMode.AUTO_SMART) {
            val bluetoothActive = (now - lastBluetoothTiltSampleMillis) < 2_500L
            val phoneBridgeActive = (now - lastPhoneBridgeSampleMillis) < 2_500L
            if (bluetoothActive || phoneBridgeActive) return
        }
        val clampedP = pitchDeg.coerceIn(-89f, 89f)
        val clampedR = rollDeg.coerceIn(-89f, 89f)
        val using3D = calibration3D.isValid
        val aLong = activeLongitudinalAccelMs2(now)
        val sourceChanged = !current.hasInclinometerSensor ||
            current.inclinometerSource != source ||
            current.resolvedInclinometerMountMode != mountMode ||
            current.isUsing3DGravityCalibration != using3D
        val tiltChanged = abs(clampedP - current.pitchDeg) >= 0.25f ||
            abs(clampedR - current.rollDeg) >= 0.25f
        if (sourceChanged || (tiltChanged && (now - lastTiltUiEmitMillis) >= 55L)) {
            lastTiltUiEmitMillis = now
            _state.update {
                it.copy(
                    pitchDeg = clampedP,
                    rollDeg = clampedR,
                    hasInclinometerSensor = true,
                    inclinometerSource = source,
                    resolvedInclinometerMountMode = mountMode,
                    isUsing3DGravityCalibration = using3D,
                    longitudinalAccelMs2 = aLong
                )
            }
        }
    }

    private fun currentDisplayRotation(): Int {
        return try {
            val dm = context.getSystemService(DisplayManager::class.java)
            dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        } catch (_: Exception) {
            Surface.ROTATION_0
        }
    }

    fun toggleHazardFlasher(): Boolean {
        val next = !isManualHazardOn
        setHazardFlasher(next)
        return next
    }

    fun setHazardFlasher(enabled: Boolean) {
        isManualHazardOn = enabled
        recomputeLightingAndTurnSignals()
    }

    fun setLightingAndSignalConfig(
        lightSourceMode: String,
        obdTurnSignalSyncEnabled: Boolean,
        canbusListenerEnabled: Boolean
    ) {
        this.lightSourceMode = HeadlightSourceMode.normalizeId(lightSourceMode)
        this.obdTurnSignalSyncEnabled = obdTurnSignalSyncEnabled
        this.canbusListenerEnabled = canbusListenerEnabled
        canbusSignalReceiver.setEnabled(canbusListenerEnabled)
        if (!canbusListenerEnabled) {
            canbusTurnSignal = TurnSignalState.NONE
            canbusHeadlightsOn = null
        }
        recomputeLightingAndTurnSignals()
    }

    fun updateSystemUiNightMode(isNightMode: Boolean) {
        val baseline = initialSystemHeadlightsSample
        if (baseline == null) {
            initialSystemHeadlightsSample = isNightMode
        } else if (isNightMode != baseline) {
            hasObservedSystemIllTransition = true
        }
        if (systemHeadlightsOn == isNightMode && _state.value.systemHeadlightsOn == isNightMode) {
            return
        }
        systemHeadlightsOn = isNightMode
        recomputeLightingAndTurnSignals()
    }

    fun updateGpsSunsetNightState(isNightNow: Boolean) {
        if (gpsSunsetNightNow == isNightNow) return
        gpsSunsetNightNow = isNightNow
        recomputeLightingAndTurnSignals()
    }

    private fun applyCanbusSignal(update: CanbusSignalUpdate) {
        hasReceivedCanbusSignal = true
        canbusSourceLabelAr = update.sourceLabelAr
        update.headlightsOn?.let { canbusHeadlightsOn = it }
        update.turnSignal?.let { canbusTurnSignal = it }
        recomputeLightingAndTurnSignals()
    }

    private fun clearCanbusTurnSignal() {
        if (canbusTurnSignal == TurnSignalState.NONE) return
        canbusTurnSignal = TurnSignalState.NONE
        recomputeLightingAndTurnSignals()
    }

    private fun recomputeLightingAndTurnSignals() {
        val obdSpeedFresh = isObdSpeedFreshNow()
        val autoTurnSource = if (obdSpeedFresh) "OBD2 → GPS" else "GPS"
        _state.update { current ->
            val resolvedLights = resolveEffectiveHeadlights(
                lightSourceMode = lightSourceMode,
                systemHeadlightsOn = systemHeadlightsOn,
                hasObservedSystemIllTransition = hasObservedSystemIllTransition,
                canbusHeadlightsOn = if (canbusListenerEnabled) canbusHeadlightsOn else null,
                obdHeadlightsOn = latestObdHeadlightsOn,
                isObdConnected = current.isObdConnected,
                gpsSunsetNightNow = gpsSunsetNightNow,
                canbusSourceLabelAr = canbusSourceLabelAr,
                ambientLightDarkNow = ambientLightDarkNow
            )
            val resolvedTurn = resolveEffectiveTurnSignal(
                isManualHazardOn = isManualHazardOn,
                canbusListenerEnabled = canbusListenerEnabled,
                canbusTurnSignal = canbusTurnSignal,
                hasReceivedCanbusSignal = hasReceivedCanbusSignal,
                canbusSourceLabelAr = canbusSourceLabelAr,
                obdTurnSignalSyncEnabled = obdTurnSignalSyncEnabled,
                isObdConnected = current.isObdConnected,
                obdTurnSignal = latestObdTurnSignal,
                gpsTurnSignal = heldTurnSignal,
                autoTurnSourceLabelAr = autoTurnSource
            )
            current.copy(
                systemHeadlightsOn = systemHeadlightsOn,
                canbusHeadlightsOn = if (canbusListenerEnabled) canbusHeadlightsOn else null,
                obdHeadlightsOn = latestObdHeadlightsOn,
                effectiveHeadlightsOn = resolvedLights.headlightsOn,
                activeHeadlightsSourceAr = resolvedLights.activeSourceAr,
                canbusTurnSignal = if (canbusListenerEnabled) canbusTurnSignal else TurnSignalState.NONE,
                obdTurnSignal = latestObdTurnSignal,
                turnSignal = if (current.isDemoSimulationActive && !isManualHazardOn) current.turnSignal else resolvedTurn.turnSignal,
                activeTurnSignalSourceAr = resolvedTurn.activeSourceAr,
                isHazardFlasherActive = isManualHazardOn
            )
        }
    }

    private val fusedLocationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { handleLocationUpdate(it) }
        }
    }

    private val compassSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (_state.value.isDemoSimulationActive) return
            val now = System.currentTimeMillis()
            val gpsLeading = (now - lastGpsMoveMillis) < 4000L && _state.value.speedKmh > 4

            var rawAzimuthDeg: Float? = null
            var rawGravityX: Float? = null
            var rawGravityY: Float? = null
            var rawGravityZ: Float? = null
            var candidateImuSource: InclinometerSource? = null
            var candidateImuPriority = 0

            when (event.sensor.type) {
                Sensor.TYPE_GYROSCOPE -> {
                    if (event.values.size >= 3) {
                        val remappedGyro = OffRoadInclinometerMath.remapToDisplayAxes(
                            rawX = event.values[0],
                            rawY = event.values[1],
                            rawZ = event.values[2],
                            displayRotation = currentDisplayRotation()
                        )
                        if (antiVibrationFilterEnabled) {
                            val fused = complementaryFilter.onGyroSample(
                                wxRadPerSec = remappedGyro[0],
                                wyRadPerSec = remappedGyro[1],
                                wzRadPerSec = remappedGyro[2],
                                timestampNs = event.timestamp,
                                mountMode = resolvedMountMode
                            )
                            if (fused != null) {
                                lastGyroSampleMillis = now
                                lastLocalFilteredPitchDeg = fused.first
                                lastLocalFilteredRollDeg = fused.second
                                emitBuiltInTiltIfAllowed(
                                    now = now,
                                    pitchDeg = fused.first,
                                    rollDeg = fused.second,
                                    source = InclinometerSource.HARDWARE_COMPLEMENTARY_GYRO,
                                    mountMode = resolvedMountMode
                                )
                            }
                        }
                        // Gyro yaw assist for auto turn signals when GPS bearing isn't leading & no compass azimuth
                        val prevYawTs = lastGyroYawTimestampNs
                        lastGyroYawTimestampNs = event.timestamp
                        if (prevYawTs > 0L && (now - lastGpsMoveMillis) >= 1_200L && !hasSmoothedAzimuth) {
                            val dtSec = ((event.timestamp - prevYawTs) / 1_000_000_000.0).toFloat()
                            val wzRad = remappedGyro[2]
                            if (dtSec in 0.002f..0.25f && wzRad.isFinite()) {
                                val yawDeltaDeg = if (abs(wzRad) > 0.045f) {
                                    -Math.toDegrees((wzRad * dtSec).toDouble()).toFloat()
                                } else {
                                    0f
                                }
                                gyroYawIntegratedHeadingDeg = ((gyroYawIntegratedHeadingDeg + yawDeltaDeg) % 360f + 360f) % 360f
                                val liveSpeed = _state.value.speedKmh
                                val prevTurn = heldTurnSignal
                                val nextTurn = autoTurnSignalController.onHeadingSample(
                                    headingDeg = gyroYawIntegratedHeadingDeg,
                                    speedKmh = liveSpeed,
                                    nowMillis = now
                                )
                                if (nextTurn != prevTurn) {
                                    heldTurnSignal = nextTurn
                                    recomputeLightingAndTurnSignals()
                                }
                            }
                        }
                    }
                    return
                }

                Sensor.TYPE_LIGHT -> {
                    val lux = event.values.firstOrNull()
                    if (lux != null && lux.isFinite() && lux >= 0f) {
                        val nextDark = when {
                            lux <= 25f -> true
                            lux >= 80f -> false
                            else -> ambientLightDarkNow ?: false
                        }
                        if (ambientLightDarkNow != nextDark) {
                            ambientLightDarkNow = nextDark
                            recomputeLightingAndTurnSignals()
                        }
                    }
                    return
                }

                Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                    if (event.values.size >= 3) {
                        SensorManager.getRotationMatrixFromVector(sensorRotMatrix, event.values)
                        // Third row of rotation matrix R is world UP [0,0,1] in device coordinates
                        rawGravityX = sensorRotMatrix[6]
                        rawGravityY = sensorRotMatrix[7]
                        rawGravityZ = sensorRotMatrix[8]
                        candidateImuSource = InclinometerSource.HARDWARE_GAME_ROTATION
                        candidateImuPriority = 4
                    }
                }

                Sensor.TYPE_ROTATION_VECTOR -> {
                    if (event.values.size >= 3) {
                        SensorManager.getRotationMatrixFromVector(sensorRotMatrix, event.values)
                        SensorManager.getOrientation(sensorRotMatrix, sensorOrientation)
                        val deg = Math.toDegrees(sensorOrientation[0].toDouble()).toFloat()
                        if (deg.isFinite()) {
                            rawAzimuthDeg = ((deg % 360f) + 360f) % 360f
                        }
                        rawGravityX = sensorRotMatrix[6]
                        rawGravityY = sensorRotMatrix[7]
                        rawGravityZ = sensorRotMatrix[8]
                        candidateImuSource = InclinometerSource.HARDWARE_ROTATION
                        candidateImuPriority = 3
                    }
                }

                Sensor.TYPE_GRAVITY -> {
                    if (event.values.size >= 3) {
                        gravity[0] = event.values[0]
                        gravity[1] = event.values[1]
                        gravity[2] = event.values[2]
                        hasGravity = true
                        rawAzimuthDeg = computeFallbackAzimuth()
                        rawGravityX = gravity[0]
                        rawGravityY = gravity[1]
                        rawGravityZ = gravity[2]
                        candidateImuSource = InclinometerSource.HARDWARE_GRAVITY
                        candidateImuPriority = 2
                    }
                }

                Sensor.TYPE_ACCELEROMETER -> {
                    if (event.values.size >= 3) {
                        val ax = event.values[0]
                        val ay = event.values[1]
                        val az = event.values[2]
                        val rawMag = kotlin.math.sqrt((ax * ax + ay * ay + az * az).toDouble()).toFloat()
                        if (rawMag.isFinite()) {
                            lastRawAccelMagMs2 = rawMag
                        }
                        val alpha = if (hasGravity) 0.22f else 1.0f
                        gravity[0] = alpha * ax + (1f - alpha) * gravity[0]
                        gravity[1] = alpha * ay + (1f - alpha) * gravity[1]
                        gravity[2] = alpha * az + (1f - alpha) * gravity[2]
                        hasGravity = true
                        rawAzimuthDeg = computeFallbackAzimuth()
                        rawGravityX = gravity[0]
                        rawGravityY = gravity[1]
                        rawGravityZ = gravity[2]
                        candidateImuSource = InclinometerSource.HARDWARE_ACCELEROMETER
                        candidateImuPriority = 1
                    }
                }

                Sensor.TYPE_MAGNETIC_FIELD -> {
                    if (event.values.size >= 3) {
                        val alpha = if (hasMagnetic) 0.2f else 1.0f
                        geomagnetic[0] = alpha * event.values[0] + (1f - alpha) * geomagnetic[0]
                        geomagnetic[1] = alpha * event.values[1] + (1f - alpha) * geomagnetic[1]
                        geomagnetic[2] = alpha * event.values[2] + (1f - alpha) * geomagnetic[2]
                        hasMagnetic = true
                        rawAzimuthDeg = computeFallbackAzimuth()
                    }
                }

                Sensor.TYPE_LINEAR_ACCELERATION -> {
                    val ax = event.values.getOrNull(0) ?: 0f
                    val ay = event.values.getOrNull(1) ?: 0f
                    val az = event.values.getOrNull(2) ?: 0f
                    val mag = kotlin.math.sqrt((ax * ax + ay * ay + az * az).toDouble()).toFloat()
                    if (mag.isFinite() && mag in 0f..25f) {
                        val nowLin = System.currentTimeMillis()
                        if (mag >= 1.55f) {
                            lastLinearDecelPeakMs2 = maxOf(lastLinearDecelPeakMs2 * 0.65f, mag)
                            lastLinearDecelMillis = nowLin
                            val curSpeed = _state.value.speedKmh
                            if (!isObdSpeedFreshNow(nowLin) && curSpeed >= 6 && !_state.value.isBraking && lastGpsDynamicsSpeedKmh >= curSpeed) {
                                lastBrakeActiveUntilMillis = nowLin + 1_200L
                                val intensity = ((mag - 1.2f) / 3.5f).coerceIn(0.35f, 1f)
                                _state.update { it.copy(isBraking = true, brakeIntensity = intensity) }
                            }
                        } else if (nowLin - lastLinearDecelMillis > 1_200L) {
                            lastLinearDecelPeakMs2 = 0f
                        }
                    }
                    return
                }

                Sensor.TYPE_PRESSURE -> {
                    val rawHpa = event.values.firstOrNull() ?: return
                    if (rawHpa.isFinite() && rawHpa in 300f..1100f) {
                        val nowBaro = System.currentTimeMillis()
                        val prevHpa = _state.value.barometricPressureHpa
                        val deltaHpa = if (prevHpa != null) abs(rawHpa - prevHpa) else Float.MAX_VALUE
                        if (!_state.value.hasBarometerSensor || (deltaHpa >= 0.3f && nowBaro - lastBarometerUiEmitMillis >= 1000L)) {
                            lastBarometerUiEmitMillis = nowBaro
                            _state.update {
                                it.copy(
                                    barometricPressureHpa = rawHpa,
                                    hasBarometerSensor = true
                                )
                            }
                        }
                    }
                    return
                }
            }

            // Priority arbitration: use highest-quality IMU sensor that is actively emitting valid events;
            // automatically drop down to lower-priority hardware sensor if higher sensor stalls (>1.8s).
            if (candidateImuSource != null && rawGravityX != null && rawGravityY != null && rawGravityZ != null) {
                val higherSensorIsFresh = activeHardwareImuPriority > candidateImuPriority &&
                    (now - lastHardwareImuMillis) < 1_800L
                if (!higherSensorIsFresh) {
                    val remapped = OffRoadInclinometerMath.remapToDisplayAxes(
                        rawX = rawGravityX,
                        rawY = rawGravityY,
                        rawZ = rawGravityZ,
                        displayRotation = currentDisplayRotation()
                    )
                    latestDisplayGravityVec = remapped.copyOf()
                    latestDisplayGravityMillis = now
                    val reading = OffRoadInclinometerMath.computeTiltFromGravity3D(
                        sx = remapped[0],
                        sy = remapped[1],
                        sz = remapped[2],
                        calibration = calibration3D,
                        requestedMode = requestedMountMode,
                        previousResolvedMode = resolvedMountMode
                    )
                    if (reading != null) {
                        activeHardwareImuPriority = candidateImuPriority
                        lastHardwareImuMillis = now
                        resolvedMountMode = reading.resolvedMountMode

                        val gyroFreshNow = antiVibrationFilterEnabled && (now - lastGyroSampleMillis) < 500L
                        val isDynamicLinear = _state.value.isBraking ||
                            ((now - lastLinearDecelMillis) < 900L && lastLinearDecelPeakMs2 >= 1.55f)
                        val aLong = activeLongitudinalAccelMs2(now)
                        val (filteredP, filteredR) = complementaryFilter.onGravityTiltSample(
                            gravityPitchDeg = reading.pitchDeg,
                            gravityRollDeg = reading.rollDeg,
                            accelMagnitudeMs2 = lastRawAccelMagMs2,
                            isDynamicLinearMotion = isDynamicLinear,
                            antiVibrationEnabled = antiVibrationFilterEnabled,
                            gyroActiveNow = gyroFreshNow,
                            longitudinalAccelMs2 = aLong
                        )
                        smoothedPitch = filteredP
                        smoothedRoll = filteredR
                        hasSmoothedTilt = true
                        lastLocalFilteredPitchDeg = filteredP
                        lastLocalFilteredRollDeg = filteredR

                        val effectiveSource = if (gyroFreshNow) {
                            InclinometerSource.HARDWARE_COMPLEMENTARY_GYRO
                        } else {
                            candidateImuSource
                        }
                        emitBuiltInTiltIfAllowed(
                            now = now,
                            pitchDeg = filteredP,
                            rollDeg = filteredR,
                            source = effectiveSource,
                            mountMode = reading.resolvedMountMode
                        )
                    }
                }
            }

            if (!gpsLeading && rawAzimuthDeg != null) {
                val filtered = smoothAngle(rawAzimuthDeg)
                val liveSpeed = _state.value.speedKmh
                val prevTurn = heldTurnSignal
                val nextTurn = if ((now - lastGpsMoveMillis) >= 1_200L) {
                    autoTurnSignalController.onHeadingSample(
                        headingDeg = filtered,
                        speedKmh = liveSpeed,
                        nowMillis = now
                    )
                } else {
                    prevTurn
                }
                val turnChanged = nextTurn != prevTurn
                if (turnChanged) {
                    heldTurnSignal = nextTurn
                }
                val elapsed = now - lastCompassUiEmitMillis
                val changedEnough = abs(angleDelta(filtered, _state.value.compassBearingDeg)) >= 2.0f
                if (!_state.value.hasLiveCompassSensor || turnChanged || (changedEnough && elapsed >= 250L)) {
                    lastCompassUiEmitMillis = now
                    val obdFreshNow = isObdSpeedFreshNow(now)
                    val autoTurnSource = if (obdFreshNow) "OBD2 → GPS" else "GPS"
                    _state.update { cur ->
                        val resolvedTurn = resolveEffectiveTurnSignal(
                            isManualHazardOn = isManualHazardOn,
                            canbusListenerEnabled = canbusListenerEnabled,
                            canbusTurnSignal = canbusTurnSignal,
                            hasReceivedCanbusSignal = hasReceivedCanbusSignal,
                            canbusSourceLabelAr = canbusSourceLabelAr,
                            obdTurnSignalSyncEnabled = obdTurnSignalSyncEnabled,
                            isObdConnected = cur.isObdConnected,
                            obdTurnSignal = latestObdTurnSignal,
                            gpsTurnSignal = heldTurnSignal,
                            autoTurnSourceLabelAr = autoTurnSource
                        )
                        cur.copy(
                            compassBearingDeg = filtered,
                            hasLiveCompassSensor = true,
                            turnSignal = resolvedTurn.turnSignal,
                            activeTurnSignalSourceAr = resolvedTurn.activeSourceAr
                        )
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private fun computeFallbackAzimuth(): Float? {
        if (!hasGravity || !hasMagnetic) return null
        if (!SensorManager.getRotationMatrix(sensorRotMatrix, sensorInclinationMatrix, gravity, geomagnetic)) return null
        SensorManager.getOrientation(sensorRotMatrix, sensorOrientation)
        val deg = Math.toDegrees(sensorOrientation[0].toDouble()).toFloat()
        return ((deg % 360f) + 360f) % 360f
    }

    private fun smoothAngle(target: Float): Float {
        if (!hasSmoothedAzimuth) {
            smoothedAzimuth = target
            hasSmoothedAzimuth = true
            return target
        }
        val delta = angleDelta(target, smoothedAzimuth)
        smoothedAzimuth = ((smoothedAzimuth + delta * 0.28f) % 360f + 360f) % 360f
        return smoothedAzimuth
    }

    private fun angleDelta(target: Float, current: Float): Float {
        var diff = (target - current) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    private fun handleLocationUpdate(location: Location) {
        val now = System.currentTimeMillis()
        val provider = location.provider.orEmpty()
        val accuracy = if (location.hasAccuracy()) location.accuracy else 30f
        val isPrecisionProvider = provider == LocationManager.GPS_PROVIDER || provider == "fused"

        // Reject coarse cell/Wi-Fi network fixes once satellite/fused precision lock is active
        if (!isPrecisionProvider && (now - lastHighAccuracyFixMillis) < 25_000L) {
            return
        }
        // Reject inaccurate satellite outlier spikes once we already have a good lock
        if (lastHighAccuracyFixMillis > 0L && accuracy > 45f) {
            return
        }
        val prev = lastLocation
        if (prev != null && location.time > 0L && prev.time > 0L && location.time < prev.time - 1500L) {
            return
        }

        if (isPrecisionProvider && accuracy <= 35f) {
            lastHighAccuracyFixMillis = now
        }

        val movedMeters = prev?.distanceTo(location) ?: 0f
        val dtSec = if (prev != null && location.time > prev.time) {
            (location.time - prev.time) / 1000.0
        } else {
            0.0
        }

        if (prev != null && accuracy <= 40f && movedMeters in 2.5f..1500.0f) {
            onDistanceTraveledKm(movedMeters / 1000.0)
        }

        // Compute speed from GPS Doppler speed first, then fallback to coordinate velocity if needed
        val rawSpeedKmh: Int = when {
            isPrecisionProvider && location.hasSpeed() && location.speed >= 0.45f -> {
                (location.speed * 3.6f).roundToInt().coerceIn(0, 220)
            }
            prev != null && isPrecisionProvider && dtSec in 0.4..5.0 && accuracy <= 25f &&
                (prev.accuracy <= 25f) && movedMeters in 1.5f..250.0f -> {
                ((movedMeters / dtSec) * 3.6).roundToInt().coerceIn(0, 220)
            }
            else -> 0
        }

        // Anti-dropout hold: prevent speedometer flashing 0 during brief 1-3s GPS signal dips
        val stabilizedSpeedKmh: Int = if (!isPrecisionProvider) {
            _state.value.speedKmh
        } else if (rawSpeedKmh >= 2) {
            consecutiveZeroSpeedCount = 0
            lastNonZeroSpeedKmh = rawSpeedKmh
            lastNonZeroSpeedMillis = now
            rawSpeedKmh
        } else {
            consecutiveZeroSpeedCount++
            val withinHoldWindow = (now - lastNonZeroSpeedMillis) < 3_800L
            if (lastNonZeroSpeedKmh >= 6 && withinHoldWindow && consecutiveZeroSpeedCount < 4) {
                lastNonZeroSpeedKmh
            } else {
                lastNonZeroSpeedKmh = 0
                0
            }
        }

        val movementBearing: Float? = when {
            isPrecisionProvider && location.hasBearing() && stabilizedSpeedKmh >= 3 -> {
                ((location.bearing % 360f) + 360f) % 360f
            }
            isPrecisionProvider && prev != null && movedMeters >= 3.0f -> {
                ((prev.bearingTo(location) % 360f) + 360f) % 360f
            }
            else -> null
        }

        if (movementBearing != null) {
            lastGpsMoveMillis = now
        }

        lastLocation = location

        val validAltitude = if (location.hasAltitude() && location.altitude.isFinite() && location.altitude in -500.0..9000.0) {
            location.altitude
        } else {
            null
        }

        val dynamicsDtSec = if (lastGpsDynamicsTimeMillis > 0L && now > lastGpsDynamicsTimeMillis) {
            (now - lastGpsDynamicsTimeMillis) / 1000.0
        } else {
            dtSec
        }
        val obdSpeedFresh = isObdSpeedFreshNow(now)
        val recentLinearDecel = if (now - lastLinearDecelMillis <= 1_300L) lastLinearDecelPeakMs2 else 0f
        val gpsBrakeResult = if (!obdSpeedFresh) {
            autoBrakeLightController.onGpsSample(
                gpsSpeedKmh = stabilizedSpeedKmh,
                nowMillis = now,
                linearAccelMagnitudeMs2 = recentLinearDecel
            )
        } else {
            null
        }

        val activeSpeedForTurn = if (obdSpeedFresh) _state.value.speedKmh else stabilizedSpeedKmh
        heldTurnSignal = if (movementBearing != null) {
            autoTurnSignalController.onHeadingSample(
                headingDeg = movementBearing,
                speedKmh = activeSpeedForTurn,
                nowMillis = now
            )
        } else {
            autoTurnSignalController.tickStabilityCheck(now)
        }

        if (isPrecisionProvider) {
            latestStabilizedGpsSpeedKmh = stabilizedSpeedKmh
            lastGpsDynamicsSpeedKmh = stabilizedSpeedKmh
            if (movementBearing != null) {
                lastGpsDynamicsBearingDeg = movementBearing
            }
            lastGpsDynamicsTimeMillis = now
            if (!obdSpeedFresh) {
                val preciseSpeedKmh = if (location.hasSpeed() && location.speed >= 0f) {
                    (location.speed * 3.6f).coerceIn(0f, 220f)
                } else {
                    stabilizedSpeedKmh.toFloat()
                }
                updateLongitudinalAccelSample(preciseSpeedKmh, now, fromObd = false)
            }
        }

        // GPS / Barometer elevation slope fallback (when head unit lacks IMU OR user explicitly selects GPS slope mode)
        val hasFreshHardwareImu = activeHardwareImuPriority > 0 && (now - lastHardwareImuMillis) < 5_000L
        val hasFreshExternalTilt = (now - lastBluetoothTiltSampleMillis) < 2_500L || (now - lastPhoneBridgeSampleMillis) < 2_500L
        val allowGpsSlope = preferredInclinometerMode == InclinometerPreferredMode.GPS_SLOPE_ONLY ||
            (preferredInclinometerMode == InclinometerPreferredMode.AUTO_SMART && !hasFreshHardwareImu && !hasFreshExternalTilt)

        var gpsFallbackPitchDeg: Float? = null
        if (allowGpsSlope && isPrecisionProvider && accuracy <= 35f && validAltitude != null) {
            val anchorLoc = slopeAnchorLocation
            val anchorAlt = slopeAnchorAltitudeMeters
            if (anchorLoc == null || anchorAlt == null) {
                slopeAnchorLocation = location
                slopeAnchorAltitudeMeters = validAltitude
            } else {
                val segDist = anchorLoc.distanceTo(location).toDouble()
                if (segDist >= 18.0 && stabilizedSpeedKmh >= 5) {
                    val computedSlope = OffRoadInclinometerMath.computeGpsSlopePitchDeg(
                        deltaAltitudeMeters = validAltitude - anchorAlt,
                        horizontalDistanceMeters = segDist
                    )
                    if (computedSlope != null) {
                        smoothedPitch = if (!hasSmoothedTilt) {
                            hasSmoothedTilt = true
                            computedSlope
                        } else {
                            smoothedPitch + (computedSlope - smoothedPitch) * 0.35f
                        }
                        gpsFallbackPitchDeg = smoothedPitch
                    }
                    slopeAnchorLocation = location
                    slopeAnchorAltitudeMeters = validAltitude
                } else if (stabilizedSpeedKmh < 3) {
                    slopeAnchorLocation = location
                    slopeAnchorAltitudeMeters = validAltitude
                }
            }
        }

        _state.update { current ->
            val updatedBearing = if (movementBearing != null && !current.isDemoSimulationActive) {
                smoothAngle(movementBearing)
            } else {
                current.compassBearingDeg
            }
            val updatedAlt = validAltitude ?: current.altitudeMeters
            if (current.isDemoSimulationActive) {
                current.copy(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    altitudeMeters = updatedAlt,
                    hasGpsLock = true
                )
            } else {
                val computedRpm = if (stabilizedSpeedKmh <= 2) 750 else (1100 + stabilizedSpeedKmh * 28).coerceAtMost(5800)
                val resolvedGpsPitch = if (allowGpsSlope) gpsFallbackPitchDeg else null
                val autoTurnSource = if (obdSpeedFresh) "OBD2 → GPS" else "GPS"
                val resolvedTurn = resolveEffectiveTurnSignal(
                    isManualHazardOn = isManualHazardOn,
                    canbusListenerEnabled = canbusListenerEnabled,
                    canbusTurnSignal = canbusTurnSignal,
                    hasReceivedCanbusSignal = hasReceivedCanbusSignal,
                    canbusSourceLabelAr = canbusSourceLabelAr,
                    obdTurnSignalSyncEnabled = obdTurnSignalSyncEnabled,
                    isObdConnected = current.isObdConnected,
                    obdTurnSignal = latestObdTurnSignal,
                    gpsTurnSignal = heldTurnSignal,
                    autoTurnSourceLabelAr = autoTurnSource
                )
                current.copy(
                    speedKmh = if (obdSpeedFresh) current.speedKmh else stabilizedSpeedKmh,
                    rawObdSpeedKmh = if (obdSpeedFresh) lastRawObdSpeedKmh else null,
                    rpm = if (current.isObdConnected) current.rpm else computedRpm,
                    compassBearingDeg = updatedBearing,
                    hasLiveCompassSensor = current.hasLiveCompassSensor || movementBearing != null,
                    pitchDeg = resolvedGpsPitch ?: current.pitchDeg,
                    inclinometerSource = if (resolvedGpsPitch != null) InclinometerSource.GPS_SLOPE_FALLBACK else current.inclinometerSource,
                    isUsing3DGravityCalibration = if (resolvedGpsPitch != null) false else current.isUsing3DGravityCalibration,
                    longitudinalAccelMs2 = activeLongitudinalAccelMs2(now),
                    altitudeMeters = updatedAlt,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    hasGpsLock = true,
                    isBraking = gpsBrakeResult?.isBraking ?: current.isBraking,
                    brakeIntensity = gpsBrakeResult?.intensity ?: current.brakeIntensity,
                    turnSignal = resolvedTurn.turnSignal,
                    activeTurnSignalSourceAr = resolvedTurn.activeSourceAr,
                    isHazardFlasherActive = isManualHazardOn
                )
            }
        }

        if (accuracy <= 42f) {
            val activeBearing: Float? = movementBearing ?: if (_state.value.hasLiveCompassSensor && stabilizedSpeedKmh >= 5) {
                _state.value.compassBearingDeg
            } else {
                null
            }
            maybeRefreshRoadSpeedInfo(
                lat = location.latitude,
                lon = location.longitude,
                bearingDeg = activeBearing,
                speedKmh = stabilizedSpeedKmh
            )
        }
    }

    fun setSpeedCalibration(percent: Float, offsetKmh: Int) {
        val safePercent = if (percent.isFinite()) percent.coerceIn(-10f, 10f) else 0f
        val safeOffset = offsetKmh.coerceIn(-8, 8)
        speedCalibrationPercent = safePercent
        speedCalibrationOffsetKmh = safeOffset
        val rawSpeed = lastRawObdSpeedKmh
        val obdSpeedFresh = isObdSpeedFreshNow()
        _state.update { current ->
            if (!current.isDemoSimulationActive && obdSpeedFresh && rawSpeed != null) {
                current.copy(
                    speedKmh = computeCalibratedSpeedKmh(rawSpeed, safePercent, safeOffset),
                    rawObdSpeedKmh = rawSpeed
                )
            } else {
                current
            }
        }
    }

    fun applyObdSnapshot(snapshot: ObdLiveSnapshot) {
        val now = System.currentTimeMillis()
        val hasFreshSpeed = snapshot.hasFreshObdSpeed
        val obdBrakeResult = if (hasFreshSpeed && snapshot.speedKmh != null && !_state.value.isDemoSimulationActive) {
            updateLongitudinalAccelSample(snapshot.speedKmh.toFloat(), now, fromObd = true)
            autoBrakeLightController.onObdSample(
                obdSpeedKmh = snapshot.speedKmh,
                rpm = snapshot.rpm ?: _state.value.rpm,
                throttlePercent = if (snapshot.hasFreshThrottle) snapshot.throttlePercent else null,
                nowMillis = now
            )
        } else {
            null
        }
        heldTurnSignal = autoTurnSignalController.tickStabilityCheck(now)
        if (!snapshot.isConnected) {
            lastRawObdSpeedKmh = null
            lastObdSpeedMillis = 0L
            latestObdHeadlightsOn = null
            latestObdTurnSignal = null
            autoBrakeLightController.clearObdState()
        } else {
            if (hasFreshSpeed && snapshot.speedKmh != null) {
                lastRawObdSpeedKmh = snapshot.speedKmh
                lastObdSpeedMillis = snapshot.lastSpeedMillis
            }
            latestObdHeadlightsOn = snapshot.obdHeadlightsOn
            latestObdTurnSignal = snapshot.obdTurnSignal
        }
        val autoTurnSource = if (hasFreshSpeed) "OBD2 → GPS" else "GPS"
        _state.update { current ->
            val resolvedLights = resolveEffectiveHeadlights(
                lightSourceMode = lightSourceMode,
                systemHeadlightsOn = systemHeadlightsOn,
                hasObservedSystemIllTransition = hasObservedSystemIllTransition,
                canbusHeadlightsOn = if (canbusListenerEnabled) canbusHeadlightsOn else null,
                obdHeadlightsOn = latestObdHeadlightsOn,
                isObdConnected = snapshot.isConnected,
                gpsSunsetNightNow = gpsSunsetNightNow,
                canbusSourceLabelAr = canbusSourceLabelAr,
                ambientLightDarkNow = ambientLightDarkNow
            )
            val resolvedTurn = resolveEffectiveTurnSignal(
                isManualHazardOn = isManualHazardOn,
                canbusListenerEnabled = canbusListenerEnabled,
                canbusTurnSignal = canbusTurnSignal,
                hasReceivedCanbusSignal = hasReceivedCanbusSignal,
                canbusSourceLabelAr = canbusSourceLabelAr,
                obdTurnSignalSyncEnabled = obdTurnSignalSyncEnabled,
                isObdConnected = snapshot.isConnected,
                obdTurnSignal = latestObdTurnSignal,
                gpsTurnSignal = heldTurnSignal,
                autoTurnSourceLabelAr = autoTurnSource
            )
            if (current.isDemoSimulationActive) {
                return@update current.copy(
                    isObdConnected = snapshot.isConnected,
                    rawObdSpeedKmh = if (hasFreshSpeed) snapshot.speedKmh else null,
                    obdHeadlightsOn = latestObdHeadlightsOn,
                    obdTurnSignal = latestObdTurnSignal,
                    effectiveHeadlightsOn = resolvedLights.headlightsOn,
                    activeHeadlightsSourceAr = resolvedLights.activeSourceAr,
                    obdStatusLabelAr = if (snapshot.isConnected) {
                        "OBD مباشر • ${snapshot.connectedDeviceName ?: "متصل"}"
                    } else {
                        snapshot.lastErrorAr ?: snapshot.status.labelAr
                    }
                )
            }
            if (!snapshot.isConnected) {
                val gpsFallbackSpeed = if (current.hasGpsLock) latestStabilizedGpsSpeedKmh else current.speedKmh
                val fallbackBrake = if (current.hasGpsLock) {
                    autoBrakeLightController.onGpsSample(gpsSpeedKmh = gpsFallbackSpeed, nowMillis = now)
                } else {
                    BrakeLightResult(false, 0f)
                }
                current.copy(
                    isObdConnected = false,
                    speedKmh = gpsFallbackSpeed,
                    rawObdSpeedKmh = null,
                    isBraking = fallbackBrake.isBraking,
                    brakeIntensity = fallbackBrake.intensity,
                    obdHeadlightsOn = null,
                    obdTurnSignal = null,
                    effectiveHeadlightsOn = resolvedLights.headlightsOn,
                    activeHeadlightsSourceAr = resolvedLights.activeSourceAr,
                    turnSignal = resolvedTurn.turnSignal,
                    activeTurnSignalSourceAr = resolvedTurn.activeSourceAr,
                    obdStatusLabelAr = snapshot.lastErrorAr ?: snapshot.status.labelAr,
                    hasLiveEngineTemp = false,
                    hasLiveGearboxTemp = false,
                    hasLiveTpms = false,
                    isTpmsCachedFromStorage = false
                )
            } else {
                val tpms = snapshot.tpmsReading
                val gpsFallbackSpeed = if (current.hasGpsLock) latestStabilizedGpsSpeedKmh else current.speedKmh
                val effectiveSpeedKmh = resolveEffectiveCockpitSpeedKmh(
                    hasFreshObdSpeed = hasFreshSpeed,
                    obdRawSpeedKmh = snapshot.speedKmh,
                    calibrationPercent = speedCalibrationPercent,
                    calibrationOffsetKmh = speedCalibrationOffsetKmh,
                    stabilizedGpsSpeedKmh = gpsFallbackSpeed
                )
                current.copy(
                    isObdConnected = true,
                    obdStatusLabelAr = "OBD مباشر • ${snapshot.connectedDeviceName ?: "كمبيوتر السيارة"}",
                    hasLiveEngineTemp = snapshot.hasFreshEngineTemp,
                    hasLiveGearboxTemp = snapshot.hasFreshGearboxTemp,
                    hasLiveTpms = snapshot.hasFreshTpms,
                    isTpmsCachedFromStorage = tpms?.isCachedFromStorage == true,
                    obdHeadlightsOn = latestObdHeadlightsOn,
                    obdTurnSignal = latestObdTurnSignal,
                    effectiveHeadlightsOn = resolvedLights.headlightsOn,
                    activeHeadlightsSourceAr = resolvedLights.activeSourceAr,
                    turnSignal = resolvedTurn.turnSignal,
                    activeTurnSignalSourceAr = resolvedTurn.activeSourceAr,
                    isBraking = obdBrakeResult?.isBraking ?: current.isBraking,
                    brakeIntensity = obdBrakeResult?.intensity ?: current.brakeIntensity,
                    speedKmh = effectiveSpeedKmh,
                    rawObdSpeedKmh = if (hasFreshSpeed) snapshot.speedKmh else null,
                    rpm = snapshot.rpm ?: current.rpm,
                    engineTempC = snapshot.engineTempC ?: current.engineTempC,
                    gearboxTempC = snapshot.gearboxTempC ?: current.gearboxTempC,
                    batteryVolts = snapshot.batteryVolts ?: current.batteryVolts,
                    fuelPercent = snapshot.fuelPercent ?: current.fuelPercent,
                    gear = if (effectiveSpeedKmh > 1 && current.gear == DriveGear.PARK) {
                        DriveGear.DRIVE
                    } else {
                        current.gear
                    },
                    frontLeftTire = if (tpms != null) {
                        current.frontLeftTire.copy(
                            pressurePsi = tpms.flPsi,
                            tempC = tpms.flTempC,
                            pressurePsiExact = tpms.flPsiExact
                        )
                    } else current.frontLeftTire,
                    frontRightTire = if (tpms != null) {
                        current.frontRightTire.copy(
                            pressurePsi = tpms.frPsi,
                            tempC = tpms.frTempC,
                            pressurePsiExact = tpms.frPsiExact
                        )
                    } else current.frontRightTire,
                    rearLeftTire = if (tpms != null) {
                        current.rearLeftTire.copy(
                            pressurePsi = tpms.rlPsi,
                            tempC = tpms.rlTempC,
                            pressurePsiExact = tpms.rlPsiExact
                        )
                    } else current.rearLeftTire,
                    rearRightTire = if (tpms != null) {
                        current.rearRightTire.copy(
                            pressurePsi = tpms.rrPsi,
                            tempC = tpms.rrTempC,
                            pressurePsiExact = tpms.rrPsiExact
                        )
                    } else current.rearRightTire
                )
            }
        }
    }

    private fun maybeRefreshRoadSpeedInfo(
        lat: Double,
        lon: Double,
        bearingDeg: Float? = null,
        speedKmh: Int = _state.value.speedKmh
    ) {
        val now = System.currentTimeMillis()
        val prevLat = lastRoadLookupLat
        val prevLon = lastRoadLookupLon
        val distMeters = if (prevLat != null && prevLon != null) {
            synchronized(distanceScratch) {
                Location.distanceBetween(prevLat, prevLon, lat, lon, distanceScratch)
                distanceScratch[0]
            }
        } else {
            Float.MAX_VALUE
        }
        val elapsed = now - lastRoadLookupMillis
        val minRefreshMeters = if (speedKmh >= 50) 75f else 32f
        val minRefreshMs = if (speedKmh >= 50) 4_000L else 6_500L
        if (prevLat != null && distMeters < minRefreshMeters && elapsed < minRefreshMs) return
        if (roadLookupJob?.isActive == true && distMeters < 300f) return

        lastRoadLookupMillis = now

        roadLookupJob?.cancel()
        roadLookupJob = scope.launch(Dispatchers.IO) {
            val info = roadSpeedService.lookupRoadInfo(
                lat = lat,
                lon = lon,
                bearingDeg = bearingDeg,
                speedKmh = speedKmh
            ) ?: return@launch

            lastRoadLookupLat = lat
            lastRoadLookupLon = lon

            val candidateStreet = info.streetName?.trim()?.takeIf { it.isNotEmpty() }
            val newLimit = info.speedLimitKmh
            val oldStreet = _state.value.currentStreetName?.trim()
            val oldLimit = _state.value.gpsRoadSpeedLimitKmh
            val isDowngradingSpeedLimit = newLimit != null && oldLimit != null && newLimit < oldLimit

            // Intersection anti-flicker: require 2 consistent samples before switching onto a slower side/service road
            val confirmedNewStreet: String? = when {
                candidateStreet == null -> null
                oldStreet == null -> {
                    pendingStreetName = null
                    pendingStreetHits = 0
                    candidateStreet
                }
                candidateStreet.equals(oldStreet, ignoreCase = true) -> {
                    pendingStreetName = null
                    pendingStreetHits = 0
                    candidateStreet
                }
                (!isDowngradingSpeedLimit && distMeters >= 65f) || distMeters >= 240f -> {
                    pendingStreetName = null
                    pendingStreetHits = 0
                    candidateStreet
                }
                candidateStreet.equals(pendingStreetName, ignoreCase = true) -> {
                    pendingStreetHits++
                    if (pendingStreetHits >= 2) {
                        pendingStreetName = null
                        pendingStreetHits = 0
                        candidateStreet
                    } else {
                        oldStreet
                    }
                }
                else -> {
                    pendingStreetName = candidateStreet
                    pendingStreetHits = 1
                    oldStreet
                }
            }

            val acceptedSample = candidateStreet == null ||
                confirmedNewStreet == null ||
                confirmedNewStreet.equals(candidateStreet, ignoreCase = true) ||
                candidateStreet.equals(oldStreet, ignoreCase = true)

            val enteredNewStreet = confirmedNewStreet != null &&
                !confirmedNewStreet.equals(oldStreet, ignoreCase = true)

            _state.update { current ->
                current.copy(
                    currentStreetName = confirmedNewStreet ?: current.currentStreetName,
                    gpsRoadSpeedLimitKmh = if (acceptedSample && newLimit != null) {
                        newLimit
                    } else {
                        current.gpsRoadSpeedLimitKmh
                    },
                    roadSpeedSourceAr = if (acceptedSample) info.sourceLabelAr else current.roadSpeedSourceAr,
                    showStreetEntryAlert = if (enteredNewStreet) true else current.showStreetEntryAlert,
                    streetEntryEventId = if (enteredNewStreet) current.streetEntryEventId + 1L else current.streetEntryEventId
                )
            }

            if (enteredNewStreet) {
                streetAlertHideJob?.cancel()
                streetAlertHideJob = scope.launch {
                    delay(8_000L)
                    _state.update { it.copy(showStreetEntryAlert = false) }
                }
            }
        }
    }

    fun dismissStreetEntryAlert() {
        streetAlertHideJob?.cancel()
        _state.update { it.copy(showStreetEntryAlert = false) }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocationUpdate(location)
        }

        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {
            val lm = locationManager
            val anyEnabled = lm != null && (
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                )
            if (!anyEnabled) {
                _state.update { it.copy(hasGpsLock = false) }
            }
        }
        @Deprecated("Deprecated in Android Q")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    fun startCompassUpdates() {
        try {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
            sensorManager = sm
            val thread = compassSensorThread?.takeIf { it.isAlive } ?: HandlerThread("HavalCompassSensor").apply {
                isDaemon = true
                start()
            }.also { compassSensorThread = it }
            val sensorHandler = Handler(thread.looper)

            // Register tilt/inclinometer sensors INDEPENDENTLY of magnetometer (car head units often lack compass)
            // and register fallback sensors alongside virtual rotation vectors in case a ROM's virtual sensor never fires.
            val gyroSensor = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            val gameRotVector = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            val rotVector = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            val gravitySensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
            val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val magnet = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            val pressureSensor = sm.getDefaultSensor(Sensor.TYPE_PRESSURE)

            _state.update {
                it.copy(
                    sensorInventory = DeviceSensorInventory(
                        hasGyroscope = gyroSensor != null,
                        hasGameRotation = gameRotVector != null,
                        hasRotationVector = rotVector != null,
                        hasGravity = gravitySensor != null,
                        hasAccelerometer = accel != null,
                        hasBarometer = pressureSensor != null,
                        hasMagnetometer = magnet != null
                    )
                )
            }

            if (gyroSensor != null) {
                sm.registerListener(compassSensorListener, gyroSensor, SensorManager.SENSOR_DELAY_GAME, sensorHandler)
            }
            if (gameRotVector != null) {
                sm.registerListener(compassSensorListener, gameRotVector, SensorManager.SENSOR_DELAY_GAME, sensorHandler)
            }
            if (rotVector != null) {
                sm.registerListener(compassSensorListener, rotVector, SensorManager.SENSOR_DELAY_UI, sensorHandler)
            }
            if (gravitySensor != null) {
                sm.registerListener(compassSensorListener, gravitySensor, SensorManager.SENSOR_DELAY_GAME, sensorHandler)
            }
            if (accel != null) {
                sm.registerListener(compassSensorListener, accel, SensorManager.SENSOR_DELAY_GAME, sensorHandler)
            }
            if (magnet != null && rotVector == null) {
                sm.registerListener(compassSensorListener, magnet, SensorManager.SENSOR_DELAY_NORMAL, sensorHandler)
            }

            val linearAccel = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            if (linearAccel != null) {
                sm.registerListener(compassSensorListener, linearAccel, SensorManager.SENSOR_DELAY_NORMAL, sensorHandler)
            }
            if (pressureSensor != null) {
                sm.registerListener(compassSensorListener, pressureSensor, SensorManager.SENSOR_DELAY_NORMAL, sensorHandler)
            }
            val lightSensor = sm.getDefaultSensor(Sensor.TYPE_LIGHT)
            if (lightSensor != null) {
                sm.registerListener(compassSensorListener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL, sensorHandler)
            }
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    fun startGpsUpdates() {
        try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
            locationManager = lm

            val gpsLast = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val netLast = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val bestLast = when {
                gpsLast != null && (!gpsLast.hasAccuracy() || gpsLast.accuracy <= 60f) -> gpsLast
                gpsLast != null && netLast != null -> if (gpsLast.time >= netLast.time) gpsLast else netLast
                else -> gpsLast ?: netLast
            }
            if (bestLast != null) {
                handleLocationUpdate(bestLast)
            }

            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    500L,
                    0f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    10_000L,
                    25f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }

            // Fuse with Google Play Services FusedLocationProvider when available on head unit
            try {
                val gmsAvailable = GoogleApiAvailability.getInstance()
                    .isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
                if (gmsAvailable) {
                    val client = fusedLocationClient ?: LocationServices.getFusedLocationProviderClient(context).also {
                        fusedLocationClient = it
                    }
                    val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 600L)
                        .setMinUpdateIntervalMillis(400L)
                        .setMinUpdateDistanceMeters(0f)
                        .build()
                    client.requestLocationUpdates(req, fusedLocationCallback, Looper.getMainLooper())
                }
            } catch (_: Exception) {
            }
        } catch (_: SecurityException) {
            _state.update { it.copy(hasGpsLock = false) }
        } catch (_: Exception) {
        }
    }

    fun toggleDemoSimulation() {
        val next = !_state.value.isDemoSimulationActive
        if (next) {
            startDemoSimulation()
        } else {
            stopDemoSimulation()
        }
    }

    fun toggleLowTirePressureDemo() {
        _state.update { current ->
            val targetPsi = if (current.rearRightTire.pressurePsi < 30) 34 else 24
            current.copy(
                rearRightTire = current.rearRightTire.copy(
                    pressurePsi = targetPsi,
                    tempC = if (targetPsi < 30) 41 else 32
                )
            )
        }
    }

    private fun startDemoSimulation() {
        demoJob?.cancel()
        _state.update {
            it.copy(
                isDemoSimulationActive = true,
                gear = DriveGear.DRIVE
            )
        }
        demoJob = scope.launch {
            var tick = 0
            var simLat = _state.value.latitude ?: 24.7136
            var simLon = _state.value.longitude ?: 46.6753
            var prevDemoSpeed = 0
            while (isActive && _state.value.isDemoSimulationActive) {
                val phase = tick * 0.14
                val speed = (68.0 + 48.0 * sin(phase) + 12.0 * sin(phase * 0.45)).roundToInt().coerceIn(0, 168)
                val rpm = (950 + speed * 29 + (120 * sin(phase * 2.1)).roundToInt()).coerceIn(750, 5600)
                val engineTemp = (89 + (6.0 * sin(phase * 0.25)).roundToInt()).coerceIn(82, 104)
                val gearboxTemp = (78 + (8.0 * sin(phase * 0.2 + 0.8)).roundToInt()).coerceIn(70, 98)
                val bearing = ((_state.value.compassBearingDeg + 3.0f) % 360f)

                val demoDecel = prevDemoSpeed - speed
                val demoBraking = tick > 0 && demoDecel >= 3
                val demoBrakeIntensity = if (demoBraking) (demoDecel / 12f).coerceIn(0.45f, 1f) else 0f
                val demoTurnSignal = when (tick % 28) {
                    in 6..11 -> TurnSignalState.RIGHT
                    in 19..24 -> TurnSignalState.LEFT
                    else -> TurnSignalState.NONE
                }
                prevDemoSpeed = speed

                val rad = Math.toRadians(bearing.toDouble())
                val stepDeg = (speed / 3600.0) * 0.0045
                simLat += cos(rad) * stepDeg
                simLon += sin(rad) * stepDeg

                _state.update { current ->
                    current.copy(
                        speedKmh = speed,
                        rpm = rpm,
                        engineTempC = engineTemp,
                        gearboxTempC = gearboxTemp,
                        compassBearingDeg = bearing,
                        pitchDeg = (9.5 * sin(phase * 0.7)).toFloat(),
                        rollDeg = (12.0 * cos(phase * 0.55)).toFloat(),
                        altitudeMeters = current.altitudeMeters ?: (612.0 + 18.0 * sin(phase * 0.3)),
                        latitude = if (current.hasGpsLock) current.latitude else simLat,
                        longitude = if (current.hasGpsLock) current.longitude else simLon,
                        isBraking = demoBraking,
                        brakeIntensity = demoBrakeIntensity,
                        turnSignal = if (isManualHazardOn) TurnSignalState.HAZARD else demoTurnSignal,
                        isHazardFlasherActive = isManualHazardOn
                    )
                }
                val activeLat = _state.value.latitude ?: simLat
                val activeLon = _state.value.longitude ?: simLon
                if (tick == 0 || tick % 10 == 0) {
                    maybeRefreshRoadSpeedInfo(activeLat, activeLon, bearing, speed)
                }
                if (tick % 2 == 0 && speed > 0) {
                    onDistanceTraveledKm(speed / 3600.0)
                }
                tick++
                delay(500L)
            }
        }
    }

    private fun stopDemoSimulation() {
        demoJob?.cancel()
        _state.update { current ->
            current.copy(
                isDemoSimulationActive = false,
                speedKmh = 0,
                rpm = 750,
                engineTempC = 88,
                gearboxTempC = 78,
                gear = DriveGear.PARK,
                isBraking = false,
                brakeIntensity = 0f,
                turnSignal = if (isManualHazardOn) TurnSignalState.HAZARD else TurnSignalState.NONE,
                isHazardFlasherActive = isManualHazardOn,
                latitude = if (current.hasGpsLock) current.latitude else null,
                longitude = if (current.hasGpsLock) current.longitude else null
            )
        }
    }

    fun release() {
        demoJob?.cancel()
        roadLookupJob?.cancel()
        streetAlertHideJob?.cancel()
        systemIlluminationObserver.stop()
        canbusSignalReceiver.release()
        try {
            sensorManager?.unregisterListener(compassSensorListener)
        } catch (_: Exception) {
        }
        try {
            compassSensorThread?.quitSafely()
            compassSensorThread = null
        } catch (_: Exception) {
        }
        try {
            locationManager?.removeUpdates(locationListener)
        } catch (_: Exception) {
        }
        try {
            fusedLocationClient?.removeLocationUpdates(fusedLocationCallback)
        } catch (_: Exception) {
        }
    }
}
