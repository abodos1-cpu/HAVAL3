package com.example.data.telemetry

import android.view.Surface
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

enum class InclinometerSource(
    val id: String,
    val labelAr: String,
    val isHardware: Boolean
) {
    HARDWARE_GAME_ROTATION("game_rot", "حساس ميلان 3D (مدمج)", true),
    HARDWARE_ROTATION("rot_vec", "حساس دوران مباشر", true),
    HARDWARE_GRAVITY("gravity", "حساس الجاذبية المباشر", true),
    HARDWARE_ACCELEROMETER("accel", "حساس التسارع (G-Sensor)", true),
    GPS_SLOPE_FALLBACK("gps_slope", "حساب الصعود عبر GPS", false),
    NONE("none", "لا يوجد حساس ميلان بالشاشة", false)
}

enum class InclinometerMountMode(val id: String, val labelAr: String) {
    AUTO("auto", "تلقائي"),
    DASHBOARD_UPRIGHT("upright", "طبلون عمودي"),
    FLAT_CONSOLE("flat", "مسطح");

    fun next(): InclinometerMountMode = when (this) {
        AUTO -> DASHBOARD_UPRIGHT
        DASHBOARD_UPRIGHT -> FLAT_CONSOLE
        FLAT_CONSOLE -> AUTO
    }
}

data class TiltAngleReading(
    val pitchDeg: Float,
    val rollDeg: Float,
    val resolvedMountMode: InclinometerMountMode
)

/**
 * Gimbal-lock-free 3D vehicle inclinometer math supporting:
 * 1. Upright / angled car dashboard head units (landscape or portrait, any DisplayManager rotation)
 * 2. Flat console / table placement
 * 3. GPS + Barometer elevation slope pitch fallback when the car head unit lacks an IMU chip
 */
object OffRoadInclinometerMath {

    /**
     * Remaps a raw Android device-frame gravity/up vector into the current display-aligned frame:
     * +X = screen right, +Y = screen top, +Z = out of screen toward driver.
     */
    fun remapToDisplayAxes(
        rawX: Float,
        rawY: Float,
        rawZ: Float,
        displayRotation: Int
    ): FloatArray {
        return when (displayRotation) {
            Surface.ROTATION_90 -> floatArrayOf(-rawY, rawX, rawZ)
            Surface.ROTATION_180 -> floatArrayOf(-rawX, -rawY, rawZ)
            Surface.ROTATION_270 -> floatArrayOf(rawY, -rawX, rawZ)
            else -> floatArrayOf(rawX, rawY, rawZ)
        }
    }

    /**
     * Computes vehicle Pitch (nose up/down, positive = climbing uphill) and Roll (side lean,
     * positive = leaning right) from a display-aligned proper-acceleration / world-UP vector
     * `(sx, sy, sz)` (as reported by TYPE_ACCELEROMETER, TYPE_GRAVITY, or row 3 of rotation matrix).
     *
     * Returns raw unclamped angles in [-90, +90] so zero-calibration works accurately at ANY
     * dashboard inclination angle without gimbal lock or premature ±45° saturation.
     */
    fun computeTiltFromGravity(
        sx: Float,
        sy: Float,
        sz: Float,
        requestedMode: InclinometerMountMode = InclinometerMountMode.AUTO,
        previousResolvedMode: InclinometerMountMode = InclinometerMountMode.DASHBOARD_UPRIGHT
    ): TiltAngleReading? {
        if (!sx.isFinite() || !sy.isFinite() || !sz.isFinite()) return null
        val norm = sqrt((sx * sx + sy * sy + sz * sz).toDouble()).toFloat()
        if (!norm.isFinite() || norm < 0.05f) return null

        val gx = sx / norm
        val gy = sy / norm
        val gz = sz / norm

        val resolvedMode = when (requestedMode) {
            InclinometerMountMode.DASHBOARD_UPRIGHT -> InclinometerMountMode.DASHBOARD_UPRIGHT
            InclinometerMountMode.FLAT_CONSOLE -> InclinometerMountMode.FLAT_CONSOLE
            InclinometerMountMode.AUTO -> {
                val absY = abs(gy)
                val absZ = abs(gz)
                when {
                    absY >= absZ * 1.15f -> InclinometerMountMode.DASHBOARD_UPRIGHT
                    absZ >= absY * 1.15f -> InclinometerMountMode.FLAT_CONSOLE
                    else -> if (previousResolvedMode == InclinometerMountMode.FLAT_CONSOLE) {
                        InclinometerMountMode.FLAT_CONSOLE
                    } else {
                        InclinometerMountMode.DASHBOARD_UPRIGHT
                    }
                }
            }
        }

        val (rawPitchRad, rawRollRad) = when (resolvedMode) {
            InclinometerMountMode.DASHBOARD_UPRIGHT -> {
                // Upright dashboard screen facing driver:
                // +Y points up toward roof, +X points right, +Z points toward driver (rear of car).
                // Climbing uphill tilts +Z upward -> gz > 0.
                // Leaning right tilts +X downward -> gx < 0, gy > 0.
                val xyMag = sqrt((gx * gx + gy * gy).toDouble()).coerceAtLeast(0.0001)
                val pitch = atan2(gz.toDouble(), xyMag)
                val roll = atan2((-gx).toDouble(), abs(gy).toDouble().coerceAtLeast(0.0001))
                pitch to roll
            }
            else -> {
                // Flat console/table screen facing sky (+Z up, +Y forward, +X right):
                // Climbing uphill tilts +Y upward -> gy > 0.
                // Leaning right tilts +X downward -> gx < 0, gz > 0.
                val xzMag = sqrt((gx * gx + gz * gz).toDouble()).coerceAtLeast(0.0001)
                val pitch = atan2(gy.toDouble(), xzMag)
                val roll = atan2((-gx).toDouble(), abs(gz).toDouble().coerceAtLeast(0.0001))
                pitch to roll
            }
        }

        val pitchDeg = Math.toDegrees(rawPitchRad).toFloat().takeIf { it.isFinite() }?.coerceIn(-89f, 89f) ?: 0f
        val rollDeg = Math.toDegrees(rawRollRad).toFloat().takeIf { it.isFinite() }?.coerceIn(-89f, 89f) ?: 0f
        return TiltAngleReading(
            pitchDeg = pitchDeg,
            rollDeg = rollDeg,
            resolvedMountMode = resolvedMode
        )
    }

    /**
     * Computes real road/dune longitudinal slope (Pitch) in degrees from elevation change over
     * horizontal distance traveled (used as live fallback on head units without an IMU chip).
     */
    fun computeGpsSlopePitchDeg(
        deltaAltitudeMeters: Double,
        horizontalDistanceMeters: Double
    ): Float? {
        if (!deltaAltitudeMeters.isFinite() || !horizontalDistanceMeters.isFinite()) return null
        if (horizontalDistanceMeters < 15.0) return null
        // Reject unrealistic vertical GPS spikes (> 18m jump over a short segment)
        if (abs(deltaAltitudeMeters) > horizontalDistanceMeters * 0.85) return null
        val deg = Math.toDegrees(atan2(deltaAltitudeMeters, horizontalDistanceMeters)).toFloat()
        return if (deg.isFinite()) deg.coerceIn(-35f, 35f) else null
    }
}
