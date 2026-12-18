package com.example.data.telemetry

import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class TiltSafetyLevel(val labelAr: String) {
    SAFE("ميلان آمن"),
    CAUTION("انتبه — ميلان متوسط"),
    DANGER("خطر — ميلان حاد!")
}

data class OffRoadWaypointResult(
    val distanceMeters: Double,
    val bearingDeg: Float,
    val relativeArrowDeg: Float,
    val directionAr: String,
    val distanceFormattedAr: String
)

object OffRoadNavigationMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun normalizeAngleDeg(deg: Float): Float = ((deg % 360f) + 360f) % 360f

    fun clampTiltDeg(deg: Float): Float =
        if (deg.isFinite()) deg.coerceIn(-45f, 45f) else 0f

    fun evaluateTiltSafety(pitchDeg: Float, rollDeg: Float): TiltSafetyLevel {
        val maxTilt = maxOf(abs(clampTiltDeg(pitchDeg)), abs(clampTiltDeg(rollDeg)))
        return when {
            maxTilt >= 25f -> TiltSafetyLevel.DANGER
            maxTilt >= 15f -> TiltSafetyLevel.CAUTION
            else -> TiltSafetyLevel.SAFE
        }
    }

    /**
     * Computes great-circle distance in meters using Haversine formula (100% offline).
     */
    fun haversineDistanceMeters(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): Double {
        if (!fromLat.isFinite() || !fromLon.isFinite() || !toLat.isFinite() || !toLon.isFinite()) {
            return 0.0
        }
        val phi1 = Math.toRadians(fromLat)
        val phi2 = Math.toRadians(toLat)
        val dPhi = Math.toRadians(toLat - fromLat)
        val dLambda = Math.toRadians(toLon - fromLon)
        val sinHalfPhi = sin(dPhi / 2.0)
        val sinHalfLambda = sin(dLambda / 2.0)
        val a = sinHalfPhi * sinHalfPhi + cos(phi1) * cos(phi2) * sinHalfLambda * sinHalfLambda
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Computes initial forward bearing in degrees [0, 360) from current position to saved waypoint.
     */
    fun initialBearingDeg(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): Float {
        if (!fromLat.isFinite() || !fromLon.isFinite() || !toLat.isFinite() || !toLon.isFinite()) {
            return 0f
        }
        if (abs(fromLat - toLat) < 1e-7 && abs(fromLon - toLon) < 1e-7) return 0f
        val phi1 = Math.toRadians(fromLat)
        val phi2 = Math.toRadians(toLat)
        val dLambda = Math.toRadians(toLon - fromLon)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val deg = Math.toDegrees(atan2(y, x)).toFloat()
        return normalizeAngleDeg(deg)
    }

    fun formatOfflineDistanceAr(distanceMeters: Double): String {
        val safe = if (distanceMeters.isFinite()) distanceMeters.coerceAtLeast(0.0) else 0.0
        return when {
            safe < 15.0 -> "وصلت للموقع (${safe.roundToInt()} م)"
            safe < 1000.0 -> "${safe.roundToInt()} متر"
            safe < 10_000.0 -> String.format(Locale.US, "%.2f كم", safe / 1000.0)
            else -> String.format(Locale.US, "%.1f كم", safe / 1000.0)
        }
    }

    fun computeWaypointGuidance(
        currentLat: Double,
        currentLon: Double,
        currentHeadingDeg: Float,
        targetLat: Double,
        targetLon: Double
    ): OffRoadWaypointResult {
        val distM = haversineDistanceMeters(currentLat, currentLon, targetLat, targetLon)
        val bearing = initialBearingDeg(currentLat, currentLon, targetLat, targetLon)
        val relative = normalizeAngleDeg(bearing - currentHeadingDeg)
        return OffRoadWaypointResult(
            distanceMeters = distM,
            bearingDeg = bearing,
            relativeArrowDeg = relative,
            directionAr = compassDirectionAr(bearing),
            distanceFormattedAr = formatOfflineDistanceAr(distM)
        )
    }
}
