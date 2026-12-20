package com.example.data.telemetry

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class RoadHazardType(
    val id: String,
    val labelAr: String,
    val shortTitleAr: String,
    val spokenAlertAr: String,
    val defaultSpeedLimitKmh: Int? = null
) {
    SPEED_BUMP(
        id = "speed_bump",
        labelAr = "مطب قوي",
        shortTitleAr = "مطب قوي أمامك",
        spokenAlertAr = "انتبه، مطب قوي أمامك"
    ),
    POTHOLE_UNPAVED(
        id = "pothole",
        labelAr = "حفرة / ردمية",
        shortTitleAr = "حفرة أو ردمية أمامك",
        spokenAlertAr = "انتبه، حفرة أو ردمية أمامك"
    ),
    SPEED_CAMERA(
        id = "camera",
        labelAr = "كاميرا / ساهر",
        shortTitleAr = "كاميرا سرعة أمامك",
        spokenAlertAr = "انتبه، كاميرا رصد سرعة أمامك",
        defaultSpeedLimitKmh = 100
    ),
    ROAD_DANGER(
        id = "hazard",
        labelAr = "منعطف / خطر",
        shortTitleAr = "منطقة خطر أمامك",
        spokenAlertAr = "انتبه، منطقة خطر على الطريق أمامك"
    );

    companion object {
        fun fromId(id: String?): RoadHazardType =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: SPEED_BUMP
    }
}

data class RoadHazardPoint(
    val id: String,
    val type: RoadHazardType,
    val labelAr: String,
    val latitude: Double,
    val longitude: Double,
    val bearingDeg: Float? = null,
    val bidirectional: Boolean = false,
    val speedLimitKmh: Int? = null,
    val streetHintAr: String = "",
    val savedAtMillis: Long = System.currentTimeMillis()
)

data class RoadHazardGpsSample(
    val latitude: Double,
    val longitude: Double,
    val bearingDeg: Float?,
    val speedKmh: Int,
    val timestampMillis: Long
)

data class ActiveRoadHazardAlert(
    val hazard: RoadHazardPoint,
    val distanceMeters: Int,
    val warningRadiusMeters: Int,
    val isOverCameraLimit: Boolean,
    val shouldPlayAudioNow: Boolean,
    val alertEventToken: Long
)

data class PendingQuickHazardCapture(
    val hazardId: String,
    val type: RoadHazardType,
    val bidirectional: Boolean,
    val speedLimitKmh: Int?,
    val appliedBackOffsetMeters: Int,
    val capturedAtMillis: Long
)

/**
 * Keeps a rolling 12-second GPS breadcrumb buffer in memory so that when the driver taps
 * "Save Hazard" 2-3 seconds AFTER crossing a speed bump or pothole, the saved point is
 * automatically back-offset onto the actual hazard coordinates.
 */
class RoadHazardTrackBuffer(
    private val maxAgeMillis: Long = 12_000L,
    private val maxSamples: Int = 24
) {
    private val lock = Any()
    private val samples = ArrayDeque<RoadHazardGpsSample>()

    fun record(sample: RoadHazardGpsSample) {
        if (!sample.latitude.isFinite() || !sample.longitude.isFinite()) return
        synchronized(lock) {
            val last = samples.lastOrNull()
            if (last != null) {
                val moved = OffRoadNavigationMath.haversineDistanceMeters(
                    last.latitude,
                    last.longitude,
                    sample.latitude,
                    sample.longitude
                )
                if (moved < 2.0 && (sample.timestampMillis - last.timestampMillis) < 900L) {
                    return
                }
            }
            samples.addLast(sample)
            val cutoff = sample.timestampMillis - maxAgeMillis
            while (samples.size > maxSamples || (samples.size > 1 && samples.first().timestampMillis < cutoff)) {
                samples.removeFirst()
            }
        }
    }

    /**
     * Resolves the best hazard coordinate using Smart Back-Offset when moving >= 15 km/h.
     * Returns Triple(lat, lon, appliedOffsetMeters).
     */
    fun resolveCaptureCoordinate(
        currentLat: Double,
        currentLon: Double,
        currentBearingDeg: Float?,
        speedKmh: Int,
        enableBackOffset: Boolean
    ): Triple<Double, Double, Int> {
        if (!enableBackOffset || speedKmh < 15) {
            return Triple(currentLat, currentLon, 0)
        }

        // Target ~2 seconds of reaction time back along the road, clamped between 22m and 42m.
        val desiredBackMeters = ((speedKmh / 3.6) * 1.9).coerceIn(22.0, 42.0)

        synchronized(lock) {
            if (samples.size >= 2) {
                var bestSample: RoadHazardGpsSample? = null
                var bestDiff = Double.POSITIVE_INFINITY
                var bestDist = 0.0
                for (i in samples.lastIndex downTo 0) {
                    val s = samples[i]
                    val d = OffRoadNavigationMath.haversineDistanceMeters(
                        currentLat,
                        currentLon,
                        s.latitude,
                        s.longitude
                    )
                    if (d.isFinite() && d in 14.0..75.0) {
                        val diff = abs(d - desiredBackMeters)
                        if (diff < bestDiff) {
                            bestDiff = diff
                            bestSample = s
                            bestDist = d
                        }
                    }
                }
                if (bestSample != null) {
                    return Triple(bestSample.latitude, bestSample.longitude, bestDist.roundToInt())
                }
            }
        }

        // Fallback: mathematically project backwards along the opposite bearing if buffer was sparse.
        if (currentBearingDeg != null && currentBearingDeg.isFinite()) {
            val reverseBearing = ((currentBearingDeg + 180f) % 360f + 360f) % 360f
            val (lat, lon) = RoadHazardRadarMath.projectPointMeters(
                latDeg = currentLat,
                lonDeg = currentLon,
                bearingDeg = reverseBearing.toDouble(),
                distanceMeters = desiredBackMeters
            )
            return Triple(lat, lon, desiredBackMeters.roundToInt())
        }

        return Triple(currentLat, currentLon, 0)
    }

    fun clear() {
        synchronized(lock) {
            samples.clear()
        }
    }
}

object RoadHazardRadarMath {
    const val MAX_SAVED_HAZARDS = 120
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val MAX_HEADING_DIFF_DEG = 55f
    private const val MAX_FORWARD_CONE_DEG = 65f

    /**
     * Speed-adaptive warning distance:
     * - Neighborhoods (<= 45 km/h): 150m
     * - City roads (46..85 km/h): 260m (320m for speed cameras)
     * - Highways (> 85 km/h): 420m (500m for speed cameras)
     */
    fun warningDistanceMetersForSpeed(speedKmh: Int, type: RoadHazardType): Int {
        val safeSpeed = speedKmh.coerceAtLeast(0)
        return when {
            safeSpeed <= 45 -> if (type == RoadHazardType.SPEED_CAMERA) 200 else 150
            safeSpeed <= 85 -> if (type == RoadHazardType.SPEED_CAMERA) 320 else 260
            else -> if (type == RoadHazardType.SPEED_CAMERA) 500 else 420
        }
    }

    fun shortestAngleDiffDegrees(aDeg: Float, bDeg: Float): Float {
        val normA = ((aDeg % 360f) + 360f) % 360f
        val normB = ((bDeg % 360f) + 360f) % 360f
        val diff = abs(normA - normB)
        return if (diff > 180f) 360f - diff else diff
    }

    fun isHeadingAligned(
        hazard: RoadHazardPoint,
        currentBearingDeg: Float?,
        toleranceDeg: Float = MAX_HEADING_DIFF_DEG
    ): Boolean {
        if (hazard.bidirectional || hazard.bearingDeg == null || currentBearingDeg == null) {
            return true
        }
        if (!hazard.bearingDeg.isFinite() || !currentBearingDeg.isFinite()) return true
        return shortestAngleDiffDegrees(hazard.bearingDeg, currentBearingDeg) <= toleranceDeg
    }

    /**
     * Ensures the hazard lies in front of the vehicle rather than behind it or on a parallel road.
     */
    fun isHazardInFrontCone(
        carLat: Double,
        carLon: Double,
        carBearingDeg: Float?,
        hazardLat: Double,
        hazardLon: Double,
        distanceMeters: Double,
        coneHalfAngleDeg: Float = MAX_FORWARD_CONE_DEG
    ): Boolean {
        if (distanceMeters <= 30.0) return true
        if (carBearingDeg == null || !carBearingDeg.isFinite()) return true
        val bearingToHazard = OffRoadNavigationMath.initialBearingDeg(
            fromLat = carLat,
            fromLon = carLon,
            toLat = hazardLat,
            toLon = hazardLon
        )
        return shortestAngleDiffDegrees(carBearingDeg, bearingToHazard) <= coneHalfAngleDeg
    }

    fun projectPointMeters(
        latDeg: Double,
        lonDeg: Double,
        bearingDeg: Double,
        distanceMeters: Double
    ): Pair<Double, Double> {
        val angularDist = distanceMeters / EARTH_RADIUS_METERS
        val brng = Math.toRadians(bearingDeg)
        val lat1 = Math.toRadians(latDeg)
        val lon1 = Math.toRadians(lonDeg)

        val lat2 = asin(
            sin(lat1) * cos(angularDist) +
                cos(lat1) * sin(angularDist) * cos(brng)
        )
        val lon2 = lon1 + atan2(
            sin(brng) * sin(angularDist) * cos(lat1),
            cos(angularDist) - sin(lat1) * sin(lat2)
        )
        return Pair(Math.toDegrees(lat2), Math.toDegrees(lon2))
    }

    fun serializeHazards(hazards: List<RoadHazardPoint>): String {
        val arr = JSONArray()
        hazards.take(MAX_SAVED_HAZARDS).forEach { h ->
            if (h.latitude.isFinite() && h.longitude.isFinite()) {
                arr.put(
                    JSONObject().apply {
                        put("id", h.id)
                        put("type", h.type.id)
                        put("labelAr", h.labelAr.take(60))
                        put("lat", h.latitude)
                        put("lon", h.longitude)
                        h.bearingDeg?.takeIf { it.isFinite() }?.let { put("bearingDeg", it.toDouble()) }
                        put("bidirectional", h.bidirectional)
                        h.speedLimitKmh?.let { put("speedLimitKmh", it) }
                        if (h.streetHintAr.isNotBlank()) put("streetHintAr", h.streetHintAr.take(60))
                        put("savedAtMillis", h.savedAtMillis)
                    }
                )
            }
        }
        return arr.toString()
    }

    fun deserializeHazards(rawJson: String): List<RoadHazardPoint> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        return try {
            val arr = if (trimmed.startsWith("{")) {
                JSONObject(trimmed).optJSONArray("hazards") ?: return emptyList()
            } else {
                JSONArray(trimmed)
            }
            buildList {
                for (i in 0 until arr.length().coerceAtMost(MAX_SAVED_HAZARDS)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val lat = obj.optDouble("lat", Double.NaN)
                    val lon = obj.optDouble("lon", Double.NaN)
                    if (!lat.isFinite() || !lon.isFinite()) continue
                    if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
                    val type = RoadHazardType.fromId(obj.optString("type"))
                    val id = obj.optString("id").trim().ifBlank { "hz_${i}_${lat.hashCode()}" }
                    val labelAr = obj.optString("labelAr").trim().ifBlank { type.labelAr }
                    val bearing = if (obj.has("bearingDeg") && !obj.isNull("bearingDeg")) {
                        obj.optDouble("bearingDeg", Double.NaN).takeIf { it.isFinite() }?.toFloat()
                    } else {
                        null
                    }
                    val speedLimit = if (obj.has("speedLimitKmh") && !obj.isNull("speedLimitKmh")) {
                        obj.optInt("speedLimitKmh", -1).takeIf { it in 20..160 }
                    } else {
                        null
                    }
                    add(
                        RoadHazardPoint(
                            id = id,
                            type = type,
                            labelAr = labelAr.take(60),
                            latitude = lat,
                            longitude = lon,
                            bearingDeg = bearing,
                            bidirectional = obj.optBoolean("bidirectional", false),
                            speedLimitKmh = speedLimit,
                            streetHintAr = obj.optString("streetHintAr").trim().take(60),
                            savedAtMillis = obj.optLong("savedAtMillis", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun buildShareablePackJson(hazards: List<RoadHazardPoint>): String {
        return JSONObject().apply {
            put("format", "car_launcher_road_hazards_v1")
            put("count", hazards.size.coerceAtMost(MAX_SAVED_HAZARDS))
            put("hazards", JSONArray(serializeHazards(hazards)))
        }.toString()
    }

    /**
     * Merges an imported hazard list with existing hazards while deduplicating points of the
     * same type within 25 meters. Returns Pair(mergedList, addedCount).
     */
    fun mergeImportedHazards(
        existing: List<RoadHazardPoint>,
        imported: List<RoadHazardPoint>
    ): Pair<List<RoadHazardPoint>, Int> {
        val result = existing.toMutableList()
        var added = 0
        for (candidate in imported) {
            val duplicate = result.any { cur ->
                cur.type == candidate.type &&
                    OffRoadNavigationMath.haversineDistanceMeters(
                        cur.latitude,
                        cur.longitude,
                        candidate.latitude,
                        candidate.longitude
                    ) <= 25.0
            }
            if (!duplicate && result.size < MAX_SAVED_HAZARDS) {
                result.add(0, candidate.copy(id = "imp_${candidate.savedAtMillis}_${added}_${result.size}"))
                added++
            }
        }
        return Pair(result.take(MAX_SAVED_HAZARDS), added)
    }
}

/**
 * Stateful real-time radar evaluator:
 * - Tracks previous distance per hazard to ensure the car is genuinely approaching.
 * - Triggers audio alert once per pass (with cooldown) while keeping live distance countdown active.
 * - Applies speed-conditional urgency for speed cameras (`SPEED_CAMERA`).
 */
class RoadHazardRadarEvaluator(
    private val audioCooldownMillis: Long = 120_000L
) {
    private val lock = Any()
    private val lastDistanceById = HashMap<String, Double>()
    private val lastAudioAlertMillisById = HashMap<String, Long>()
    private val dismissedUntilFarIds = HashSet<String>()
    private var eventSeq: Long = 0L

    fun evaluate(
        hazards: List<RoadHazardPoint>,
        carLat: Double?,
        carLon: Double?,
        carBearingDeg: Float?,
        speedKmh: Int,
        nowMillis: Long,
        radarEnabled: Boolean = true
    ): ActiveRoadHazardAlert? {
        if (!radarEnabled || hazards.isEmpty() || carLat == null || carLon == null) return null
        if (!carLat.isFinite() || !carLon.isFinite()) return null
        // Avoid triggering while fully parked unless testing at low creep speed (>= 6 km/h)
        if (speedKmh < 6) return null

        synchronized(lock) {
            var bestHazard: RoadHazardPoint? = null
            var bestDist = Double.POSITIVE_INFINITY
            var bestRadius = 150

            for (hazard in hazards) {
                val dist = OffRoadNavigationMath.haversineDistanceMeters(
                    carLat,
                    carLon,
                    hazard.latitude,
                    hazard.longitude
                )
                if (!dist.isFinite()) continue

                val warningRadius = RoadHazardRadarMath.warningDistanceMetersForSpeed(speedKmh, hazard.type)

                // Clear manual dismissal / pass-through once car is well away from this hazard
                if (dist > warningRadius + 160.0) {
                    dismissedUntilFarIds.remove(hazard.id)
                    lastDistanceById[hazard.id] = dist
                    continue
                }

                val prevDist = lastDistanceById[hazard.id]
                lastDistanceById[hazard.id] = dist

                if (hazard.id in dismissedUntilFarIds) continue
                if (dist > warningRadius.toDouble()) continue

                // Directional alignment check (prevents opposite-lane highway false positives)
                if (!RoadHazardRadarMath.isHeadingAligned(hazard, carBearingDeg)) continue

                // Forward cone check (prevents side-street or behind-car false positives)
                if (!RoadHazardRadarMath.isHazardInFrontCone(
                        carLat = carLat,
                        carLon = carLon,
                        carBearingDeg = carBearingDeg,
                        hazardLat = hazard.latitude,
                        hazardLon = hazard.longitude,
                        distanceMeters = dist
                    )
                ) {
                    continue
                }

                // Approaching check: if we already have a prior sample and car is clearly receding, skip
                if (prevDist != null && dist > prevDist + 14.0 && dist > 35.0) {
                    continue
                }

                if (dist < bestDist) {
                    bestDist = dist
                    bestHazard = hazard
                    bestRadius = warningRadius
                }
            }

            val winner = bestHazard ?: return null
            val limit = winner.speedLimitKmh
            val isOverCameraLimit = winner.type == RoadHazardType.SPEED_CAMERA &&
                limit != null &&
                speedKmh >= (limit - 4)

            val lastAudio = lastAudioAlertMillisById[winner.id]
            val cooldownElapsed = lastAudio == null || (nowMillis - lastAudio) >= audioCooldownMillis
            val wantsAudio = when (winner.type) {
                RoadHazardType.SPEED_CAMERA -> limit == null || isOverCameraLimit
                else -> true
            }
            val shouldPlayAudioNow = wantsAudio && cooldownElapsed
            if (shouldPlayAudioNow) {
                lastAudioAlertMillisById[winner.id] = nowMillis
                eventSeq++
            }

            return ActiveRoadHazardAlert(
                hazard = winner,
                distanceMeters = bestDist.roundToInt().coerceAtLeast(0),
                warningRadiusMeters = bestRadius,
                isOverCameraLimit = isOverCameraLimit,
                shouldPlayAudioNow = shouldPlayAudioNow,
                alertEventToken = eventSeq
            )
        }
    }

    fun dismissHazardPass(hazardId: String) {
        synchronized(lock) {
            dismissedUntilFarIds.add(hazardId)
        }
    }

    fun forgetHazard(hazardId: String) {
        synchronized(lock) {
            lastDistanceById.remove(hazardId)
            lastAudioAlertMillisById.remove(hazardId)
            dismissedUntilFarIds.remove(hazardId)
        }
    }

    fun reset() {
        synchronized(lock) {
            lastDistanceById.clear()
            lastAudioAlertMillisById.clear()
            dismissedUntilFarIds.clear()
        }
    }
}
