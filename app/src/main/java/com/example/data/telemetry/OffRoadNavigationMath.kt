package com.example.data.telemetry

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class TiltSafetyLevel(val labelAr: String) {
    SAFE("ميلان آمن"),
    CAUTION("انتبه — ميلان متوسط"),
    DANGER("خطر — ميلان حاد!")
}

enum class TiltDangerKind(val spokenAlertAr: String) {
    NONE(""),
    ROLL_DANGER("تحذير: ميلان جانبي خطر"),
    PITCH_DANGER("تحذير: انحدار شديد")
}

data class OffRoadWaypointResult(
    val distanceMeters: Double,
    val bearingDeg: Float,
    val relativeArrowDeg: Float,
    val directionAr: String,
    val distanceFormattedAr: String
)

enum class OffRoadWaypointPreset(val id: String, val labelAr: String) {
    CAMP("camp", "المخيم"),
    CAR("car", "السيارة"),
    ASPHALT_ENTRY("asphalt", "مدخل الأسفلت"),
    WATER_VALLEY("water", "الشعيب / الماء"),
    CUSTOM("custom", "نقطة برية");

    companion object {
        fun fromId(id: String): OffRoadWaypointPreset =
            entries.firstOrNull { it.id == id } ?: CAMP
    }
}

data class OffRoadWaypoint(
    val id: String,
    val labelAr: String,
    val presetId: String = OffRoadWaypointPreset.CAMP.id,
    val latitude: Double,
    val longitude: Double,
    val savedAtMillis: Long = 0L
)

data class OffRoadTrailPoint(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double? = null,
    val timestampMillis: Long = 0L
)

data class SunsetCountdownInfo(
    val labelAr: String,
    val detailAr: String,
    val isApproachingDark: Boolean,
    val isAfterSunset: Boolean
)

enum class OffRoadChecklistGroup(val labelAr: String) {
    PRE_DUNE("قبل دخول الرمل والتطعيس"),
    EXIT_DUNE("بعد الخروج للإسفلت")
}

data class OffRoadChecklistItem(
    val id: String,
    val group: OffRoadChecklistGroup,
    val titleAr: String,
    val subtitleAr: String
)

class SandExitReminderTracker(
    private val speedThresholdKmh: Int = 60,
    private val sustainedDurationMs: Long = 45_000L,
    private val reminderCooldownMs: Long = 5 * 60_000L
) {
    private var fastStartMillis: Long = 0L
    private var lastAlertMillis: Long = 0L

    fun onSample(sandTireModeEnabled: Boolean, speedKmh: Int, nowMillis: Long): Boolean {
        if (!sandTireModeEnabled) {
            fastStartMillis = 0L
            return false
        }
        if (speedKmh < speedThresholdKmh) {
            fastStartMillis = 0L
            return false
        }
        if (fastStartMillis <= 0L || nowMillis < fastStartMillis) {
            fastStartMillis = nowMillis
            return false
        }
        val sustained = nowMillis - fastStartMillis
        val sinceLastAlert = if (lastAlertMillis > 0L) nowMillis - lastAlertMillis else Long.MAX_VALUE
        if (sustained >= sustainedDurationMs && sinceLastAlert >= reminderCooldownMs) {
            lastAlertMillis = nowMillis
            return true
        }
        return false
    }

    fun reset() {
        fastStartMillis = 0L
        lastAlertMillis = 0L
    }
}

object OffRoadNavigationMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    const val MAX_SAVED_WAYPOINTS = 20
    const val MAX_TRAIL_POINTS = 600
    const val MIN_TRAIL_STEP_METERS = 15.0

    val checklistItems: List<OffRoadChecklistItem> = listOf(
        OffRoadChecklistItem(
            id = "pre_deflate_tires",
            group = OffRoadChecklistGroup.PRE_DUNE,
            titleAr = "تنسيم الإطارات (15–18 PSI)",
            subtitleAr = "وفعّل «وضع التنسيم» بالأعلى لكتم إنذار نقص الهواء مؤقتاً"
        ),
        OffRoadChecklistItem(
            id = "pre_esp_off",
            group = OffRoadChecklistGroup.PRE_DUNE,
            titleAr = "فصل مانع الانزلاق (ESP) واختيار وضع الرمل",
            subtitleAr = "يمنع كتم عزم المحرك أثناء صعود الطعوس"
        ),
        OffRoadChecklistItem(
            id = "pre_save_asphalt",
            group = OffRoadChecklistGroup.PRE_DUNE,
            titleAr = "حفظ «مدخل الأسفلت» وتشغيل مسار العودة",
            subtitleAr = "لضمان العودة الآمنة بدون إنترنت ليلاً أو مع الغبار"
        ),
        OffRoadChecklistItem(
            id = "pre_temps_gear",
            group = OffRoadChecklistGroup.PRE_DUNE,
            titleAr = "التأكد من حرارة القير والمكينة وتثبيت الأغراض",
            subtitleAr = "راقب شريط الحرارة أعلى الشاشة وتجنب تجاوز القير 105°C"
        ),
        OffRoadChecklistItem(
            id = "exit_reinflate",
            group = OffRoadChecklistGroup.EXIT_DUNE,
            titleAr = "إعادة نفخ الإطارات (34–36 PSI)",
            subtitleAr = "قبل القيادة بسرعة عالية على الإسفلت لحماية الجدار الجانبي"
        ),
        OffRoadChecklistItem(
            id = "exit_disengage_4l",
            group = OffRoadChecklistGroup.EXIT_DUNE,
            titleAr = "فصل الدبل الثقيل (4L) والدفلوك وإيقاف وضع التنسيم",
            subtitleAr = "لا تقُد بالدبل الثقيل أو الدفلوك على الإسفلت الجاف"
        ),
        OffRoadChecklistItem(
            id = "exit_clean_radiator",
            group = OffRoadChecklistGroup.EXIT_DUNE,
            titleAr = "تفقد شبك الرديتر والإنتركولر والصاجات السفلية",
            subtitleAr = "إزالة الرمل العالق تحافظ على ثبات الحرارة في الخط"
        )
    )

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

    fun evaluateTiltSafety(
        pitchDeg: Float,
        rollDeg: Float,
        rollWarningDeg: Float,
        rollDangerDeg: Float,
        pitchDangerDeg: Float
    ): TiltSafetyLevel {
        val safeRollWarn = rollWarningDeg.coerceIn(10f, 35f)
        val safeRollDanger = rollDangerDeg.coerceIn(safeRollWarn + 2f, 42f)
        val safePitchDanger = pitchDangerDeg.coerceIn(15f, 42f)
        val safePitchWarn = (safePitchDanger * 0.72f).coerceIn(12f, safePitchDanger - 2f)

        val absRoll = abs(clampTiltDeg(rollDeg))
        val absPitch = abs(clampTiltDeg(pitchDeg))
        return when {
            absRoll >= safeRollDanger || absPitch >= safePitchDanger -> TiltSafetyLevel.DANGER
            absRoll >= safeRollWarn || absPitch >= safePitchWarn -> TiltSafetyLevel.CAUTION
            else -> TiltSafetyLevel.SAFE
        }
    }

    fun evaluateTiltDangerKind(
        pitchDeg: Float,
        rollDeg: Float,
        rollDangerDeg: Float = 28f,
        pitchDangerDeg: Float = 30f
    ): TiltDangerKind {
        val safeRollDanger = rollDangerDeg.coerceIn(15f, 42f)
        val safePitchDanger = pitchDangerDeg.coerceIn(15f, 42f)
        val absRoll = abs(clampTiltDeg(rollDeg))
        val absPitch = abs(clampTiltDeg(pitchDeg))
        return when {
            absRoll >= safeRollDanger -> TiltDangerKind.ROLL_DANGER
            absPitch >= safePitchDanger -> TiltDangerKind.PITCH_DANGER
            else -> TiltDangerKind.NONE
        }
    }

    /**
     * Converts pitch angle in degrees to road/dune slope grade percentage (% Grade = tan(angle) * 100).
     */
    fun computeSlopeGradePercent(pitchDeg: Float): Int {
        val safe = clampTiltDeg(pitchDeg)
        val grade = tan(Math.toRadians(safe.toDouble())) * 100.0
        return if (grade.isFinite()) grade.roundToInt().coerceIn(-100, 100) else 0
    }

    /**
     * Standard ISA sea-level barometric pressure estimate (hPa) from GPS altitude when hardware barometer is unavailable.
     */
    fun estimateStandardPressureHpa(altitudeMeters: Double?): Float? {
        if (altitudeMeters == null || !altitudeMeters.isFinite()) return null
        val clampedAlt = altitudeMeters.coerceIn(-500.0, 8000.0)
        val pressure = 1013.25 * (1.0 - 2.25577e-5 * clampedAlt).pow(5.25588)
        return if (pressure.isFinite()) pressure.toFloat() else null
    }

    /**
     * Formats coordinates into Degrees-Minutes-Seconds (DMS) for emergency radio / desert rescue calls.
     */
    fun formatCoordinatesDms(lat: Double?, lon: Double?): String {
        if (lat == null || lon == null || !lat.isFinite() || !lon.isFinite()) {
            return "بانتظار إشارة GPS"
        }
        fun toDms(value: Double, posDir: Char, negDir: Char): String {
            val dir = if (value >= 0.0) posDir else negDir
            val absVal = abs(value)
            val deg = floor(absVal).toInt()
            val minFloat = (absVal - deg) * 60.0
            val min = floor(minFloat).toInt()
            val sec = ((minFloat - min) * 60.0).roundToInt().coerceIn(0, 59)
            return String.format(Locale.US, "%d°%02d'%02d\"%c", deg, min, sec, dir)
        }
        return "${toDms(lat, 'N', 'S')}  ${toDms(lon, 'E', 'W')}"
    }

    /**
     * Computes countdown until sunset (Maghrib) for desert trip timing before dark.
     */
    fun computeSunsetCountdown(
        maghribEpochMillis: Long?,
        maghribFormattedAr: String,
        nowMillis: Long
    ): SunsetCountdownInfo {
        if (maghribEpochMillis == null || maghribEpochMillis <= 0L) {
            return SunsetCountdownInfo(
                labelAr = "الغروب",
                detailAr = maghribFormattedAr.ifBlank { "—" },
                isApproachingDark = false,
                isAfterSunset = false
            )
        }
        val diffMs = maghribEpochMillis - nowMillis
        if (diffMs <= 0L) {
            return SunsetCountdownInfo(
                labelAr = "غابت الشمس",
                detailAr = "وضع ليلي (المغرب ${maghribFormattedAr.ifBlank { "" }})".trim(),
                isApproachingDark = false,
                isAfterSunset = true
            )
        }
        val totalMinutes = (diffMs / 60_000L).toInt().coerceAtLeast(1)
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        val remainText = when {
            hours > 0 && mins > 0 -> "$hours س $mins د"
            hours > 0 -> "$hours ساعة"
            else -> "$mins دقيقة"
        }
        val approaching = totalMinutes <= 45
        return SunsetCountdownInfo(
            labelAr = if (approaching) "اقترب الغروب!" else "متبقي للغروب",
            detailAr = "$remainText (${maghribFormattedAr.ifBlank { "المغرب" }})",
            isApproachingDark = approaching,
            isAfterSunset = false
        )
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

    fun shouldAppendTrailPoint(
        points: List<OffRoadTrailPoint>,
        newLat: Double,
        newLon: Double,
        minStepMeters: Double = MIN_TRAIL_STEP_METERS
    ): Boolean {
        if (!newLat.isFinite() || !newLon.isFinite()) return false
        if (newLat !in -90.0..90.0 || newLon !in -180.0..180.0) return false
        val last = points.lastOrNull() ?: return true
        val step = haversineDistanceMeters(last.latitude, last.longitude, newLat, newLon)
        return step >= minStepMeters && step <= 25_000.0
    }

    fun appendTrailPointBounded(
        points: List<OffRoadTrailPoint>,
        point: OffRoadTrailPoint,
        maxPoints: Int = MAX_TRAIL_POINTS
    ): List<OffRoadTrailPoint> {
        val next = points + point
        if (next.size <= maxPoints) return next
        // Preserve start point (index 0) and thin oldest half slightly so start-to-current backtrack stays intact
        val preservedStart = next.first()
        val tail = next.drop(1)
        val thinned = buildList(maxPoints) {
            add(preservedStart)
            val keepRecentCount = (maxPoints * 2) / 3
            val olderCount = (tail.size - keepRecentCount).coerceAtLeast(0)
            for (i in 0 until olderCount step 2) {
                add(tail[i])
            }
            addAll(tail.takeLast(keepRecentCount.coerceAtMost(tail.size)))
        }
        return thinned.takeLast(maxPoints)
    }

    fun computeTrailTotalDistanceMeters(points: List<OffRoadTrailPoint>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            val seg = haversineDistanceMeters(prev.latitude, prev.longitude, cur.latitude, cur.longitude)
            if (seg.isFinite() && seg <= 25_000.0) {
                total += seg
            }
        }
        return total
    }

    /**
     * Converts (lat, lon) to local East/North offset in meters relative to (originLat, originLon) for 100% offline radar plotting.
     */
    fun localEastNorthMeters(
        originLat: Double,
        originLon: Double,
        targetLat: Double,
        targetLon: Double
    ): Pair<Double, Double> {
        if (!originLat.isFinite() || !originLon.isFinite() || !targetLat.isFinite() || !targetLon.isFinite()) {
            return 0.0 to 0.0
        }
        val dLatRad = Math.toRadians(targetLat - originLat)
        val dLonRad = Math.toRadians(targetLon - originLon)
        val meanLatRad = Math.toRadians((originLat + targetLat) / 2.0)
        val northMeters = dLatRad * EARTH_RADIUS_METERS
        val eastMeters = dLonRad * EARTH_RADIUS_METERS * cos(meanLatRad)
        return eastMeters to northMeters
    }

    fun serializeWaypoints(waypoints: List<OffRoadWaypoint>): String {
        val arr = JSONArray()
        waypoints.take(MAX_SAVED_WAYPOINTS).forEach { wp ->
            if (wp.latitude.isFinite() && wp.longitude.isFinite()) {
                arr.put(
                    JSONObject().apply {
                        put("id", wp.id.take(64))
                        put("labelAr", wp.labelAr.trim().take(40))
                        put("presetId", wp.presetId.take(24))
                        put("lat", wp.latitude)
                        put("lon", wp.longitude)
                        put("ts", wp.savedAtMillis)
                    }
                )
            }
        }
        return arr.toString()
    }

    fun deserializeWaypoints(rawJson: String): List<OffRoadWaypoint> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || trimmed.length > 32_768) return emptyList()
        return try {
            val arr = JSONArray(trimmed)
            buildList {
                val limit = arr.length().coerceAtMost(MAX_SAVED_WAYPOINTS)
                for (i in 0 until limit) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val lat = obj.optDouble("lat", Double.NaN)
                    val lon = obj.optDouble("lon", Double.NaN)
                    if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
                    val label = obj.optString("labelAr", "").trim().take(40).ifBlank { "نقطة برية" }
                    val id = obj.optString("id", "wp_$i").trim().ifBlank { "wp_$i" }
                    val presetId = OffRoadWaypointPreset.fromId(obj.optString("presetId", "camp")).id
                    add(
                        OffRoadWaypoint(
                            id = id,
                            labelAr = label,
                            presetId = presetId,
                            latitude = lat,
                            longitude = lon,
                            savedAtMillis = obj.optLong("ts", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeTrailPoints(points: List<OffRoadTrailPoint>): String {
        val arr = JSONArray()
        points.takeLast(MAX_TRAIL_POINTS).forEach { pt ->
            if (pt.latitude.isFinite() && pt.longitude.isFinite()) {
                arr.put(
                    JSONObject().apply {
                        put("lat", pt.latitude)
                        put("lon", pt.longitude)
                        if (pt.altitudeMeters != null && pt.altitudeMeters.isFinite()) {
                            put("alt", pt.altitudeMeters)
                        }
                        put("ts", pt.timestampMillis)
                    }
                )
            }
        }
        return arr.toString()
    }

    fun deserializeTrailPoints(rawJson: String): List<OffRoadTrailPoint> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || trimmed.length > 96_000) return emptyList()
        return try {
            val arr = JSONArray(trimmed)
            buildList {
                val limit = arr.length().coerceAtMost(MAX_TRAIL_POINTS)
                for (i in 0 until limit) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val lat = obj.optDouble("lat", Double.NaN)
                    val lon = obj.optDouble("lon", Double.NaN)
                    if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
                    val alt = if (obj.has("alt")) obj.optDouble("alt", Double.NaN).takeIf { it.isFinite() } else null
                    add(
                        OffRoadTrailPoint(
                            latitude = lat,
                            longitude = lon,
                            altitudeMeters = alt,
                            timestampMillis = obj.optLong("ts", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
