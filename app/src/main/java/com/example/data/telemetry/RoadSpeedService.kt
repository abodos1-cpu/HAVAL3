package com.example.data.telemetry

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

data class RoadSpeedInfo(
    val streetName: String? = null,
    val speedLimitKmh: Int? = null,
    val sourceLabelAr: String = "GPS"
)

private data class RoadPoint(val lat: Double, val lon: Double)

private data class SegmentMatch(
    val distanceMeters: Float,
    val segmentBearingDeg: Float?
)

fun parseOsmMaxSpeedKmh(rawMaxSpeed: String?, highwayType: String?): Int? {
    val raw = rawMaxSpeed?.trim().orEmpty()
    if (raw.isNotEmpty()) {
        val numericMatch = Regex("""(\d{2,3})""").find(raw)
        if (numericMatch != null) {
            val value = numericMatch.groupValues[1].toIntOrNull()
            if (value != null && value in 10..200) {
                return if (raw.contains("mph", ignoreCase = true)) {
                    (value * 1.60934).toInt().coerceIn(20, 180)
                } else {
                    value
                }
            }
        }
        val lower = raw.lowercase(Locale.US)
        when {
            lower.contains("motorway") -> return 120
            lower.contains("trunk") || lower.contains("rural") -> return 100
            lower.contains("urban") -> return 60
            lower.contains("living") || lower.contains("walk") -> return 30
        }
    }

    return when (highwayType?.lowercase(Locale.US)) {
        "motorway", "motorway_link" -> 120
        "trunk", "trunk_link" -> 100
        "primary", "primary_link" -> 80
        "secondary", "secondary_link" -> 70
        "tertiary", "tertiary_link" -> 60
        "unclassified" -> 50
        "residential", "living_street" -> 40
        "service", "track" -> 30
        else -> null
    }
}

private fun normalizeArabicRoadName(streetName: String): String {
    val stripped = streetName
        .replace(Regex("[\u064B-\u065F\u0670]"), "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ى', 'ي')
        .replace('ة', 'ه')
        .trim()
        .lowercase(Locale("ar"))
    return stripped.replace(Regex("\\s+"), " ")
}

private val HIGHWAY_100_KEYWORDS_AR = listOf(
    "الخرج",
    "الاحمر",
    "الافلاج",
    "حوطه",
    "الدلم",
    "خريص",
    "الثمامه",
    "الجنادريه",
    "صلبوخ",
    "الحاير",
    "الحائر",
    "ديراب",
    "القديه",
    "العيينه",
    "الجبيل",
    "الاحساء",
    "بقيق",
    "الهفوف",
    "رماح",
    "المجمعه",
    "المزاحميه",
    "ضرما",
    "القويعيه",
    "وادي الدواسر",
    "ساجر",
    "شقراء",
    "الدوادمي",
    "الملك سلمان",
    "الملك عبدالله",
    "الملك عبدالعزيز",
    "انس بن مالك",
    "عثمان بن عفان",
    "خالد بن الوليد",
    "تركي الاول",
    "امتداد",
    "المحوري",
    "طريق المطار"
)

private val HIGHWAY_100_KEYWORDS_EN = listOf(
    "kharj",
    "ahmar",
    "aflaj",
    "hawtah",
    "dilam",
    "khurais",
    "thumama",
    "janadriyah",
    "salboukh",
    "ha'ir",
    "hair",
    "dirab",
    "qiddiya",
    "jubail",
    "ahsa",
    "abqaiq",
    "hofuf",
    "king salman",
    "king abdullah",
    "king abdulaziz",
    "airport road",
    "trunk"
)

fun inferSpeedLimitFromHighwayOrName(streetName: String?): Int? {
    val rawName = streetName?.trim() ?: return null
    if (rawName.isEmpty()) return null
    val norm = normalizeArabicRoadName(rawName)
    val lowerEn = rawName.lowercase(Locale.US)
    return when {
        norm.contains("سريع") || norm.contains("دائري") || norm.contains("اوسطي") ||
            lowerEn.contains("motorway") || lowerEn.contains("expressway") ||
            lowerEn.contains("freeway") || lowerEn.contains("ring road") -> 120

        HIGHWAY_100_KEYWORDS_AR.any { norm.contains(it) } ||
            HIGHWAY_100_KEYWORDS_EN.any { lowerEn.contains(it) } -> 100

        norm.contains("طريق") || lowerEn.contains("highway") ||
            lowerEn.contains("boulevard") || lowerEn.contains("rd") || lowerEn.contains("road") -> 80

        norm.contains("شارع") || lowerEn.contains("avenue") ||
            lowerEn.contains("street") || Regex("""\bst\b""").containsMatchIn(lowerEn) -> 60

        norm.contains("حي") || norm.contains("ممر") ||
            lowerEn.contains("lane") || lowerEn.contains("alley") -> 40

        else -> 60
    }
}

class RoadSpeedService(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    private data class OsmRoadCandidate(
        val streetName: String?,
        val speedLimitKmh: Int?,
        val isExplicitMaxSpeed: Boolean
    )

    suspend fun lookupRoadInfo(
        lat: Double,
        lon: Double,
        bearingDeg: Float? = null,
        speedKmh: Int = 0
    ): RoadSpeedInfo? = withContext(Dispatchers.IO) {
        val osmInfo = queryOverpassRoad(lat, lon, bearingDeg, speedKmh)
        val geocoderStreet = if (osmInfo?.streetName.isNullOrBlank()) {
            queryGeocoderStreetName(lat, lon)
        } else {
            null
        }

        val resolvedStreet = osmInfo?.streetName?.takeIf { it.isNotBlank() }
            ?: geocoderStreet?.takeIf { it.isNotBlank() }

        val inferredFromName = inferSpeedLimitFromHighwayOrName(resolvedStreet)
        val resolvedLimit = when {
            osmInfo?.isExplicitMaxSpeed == true && osmInfo.speedLimitKmh != null -> osmInfo.speedLimitKmh
            osmInfo?.speedLimitKmh != null && inferredFromName != null -> maxOf(osmInfo.speedLimitKmh, inferredFromName)
            osmInfo?.speedLimitKmh != null -> osmInfo.speedLimitKmh
            else -> inferredFromName
        }

        if (resolvedStreet == null && resolvedLimit == null) {
            null
        } else {
            RoadSpeedInfo(
                streetName = resolvedStreet,
                speedLimitKmh = resolvedLimit,
                sourceLabelAr = if (osmInfo?.isExplicitMaxSpeed == true) "GPS • خرائط الطرق" else "GPS • نطاق الشارع"
            )
        }
    }

    private fun queryOverpassRoad(
        lat: Double,
        lon: Double,
        bearingDeg: Float?,
        speedKmh: Int
    ): OsmRoadCandidate? {
        val searchRadius = if (speedKmh >= 50) 56 else 42
        val query = "[out:json][timeout:5];way(around:$searchRadius,$lat,$lon)[highway~\"^(motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|motorway_link|trunk_link|primary_link|secondary_link|tertiary_link|service)$\"];out tags geom 25;"
        val encoded = URLEncoder.encode(query, "UTF-8")
        val endpoints = listOf(
            "https://overpass-api.de/api/interpreter?data=$encoded",
            "https://overpass.kumi.systems/api/interpreter?data=$encoded"
        )

        for (url in endpoints) {
            val candidate = fetchOverpassCandidate(url, lat, lon, bearingDeg, speedKmh)
            if (candidate != null) return candidate
        }
        return null
    }

    private fun fetchOverpassCandidate(
        url: String,
        lat: Double,
        lon: Double,
        bearingDeg: Float?,
        speedKmh: Int
    ): OsmRoadCandidate? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "HavalH9Cockpit/2.8")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val root = JSONObject(body)
                val elements = root.optJSONArray("elements") ?: return null

                var bestScore = Float.MAX_VALUE
                var bestStreet: String? = null
                var bestSpeed: Int? = null
                var bestIsExplicit = false

                for (i in 0 until elements.length()) {
                    val obj = elements.optJSONObject(i) ?: continue
                    val tags = obj.optJSONObject("tags") ?: continue
                    val highway = tags.optString("highway").takeIf { it.isNotBlank() }?.lowercase(Locale.US) ?: continue
                    if (highway in NON_DRIVABLE_HIGHWAYS) continue

                    val nameAr = tags.optString("name:ar").takeIf { it.isNotBlank() }
                    val nameDefault = tags.optString("name").takeIf { it.isNotBlank() }
                    val refCode = tags.optString("ref").takeIf { it.isNotBlank() }
                    val street = nameAr ?: nameDefault ?: refCode

                    val maxSpeedRaw = tags.optString("maxspeed").takeIf { it.isNotBlank() }
                        ?: tags.optString("maxspeed:forward").takeIf { it.isNotBlank() }
                        ?: tags.optString("maxspeed:backward").takeIf { it.isNotBlank() }
                        ?: tags.optString("maxspeed:advisory").takeIf { it.isNotBlank() }

                    val explicitSpeed = if (maxSpeedRaw != null) parseOsmMaxSpeedKmh(maxSpeedRaw, null) else null
                    val lanes = tags.optString("lanes").toIntOrNull() ?: 0
                    val isDivided = tags.optString("oneway").equals("yes", ignoreCase = true) ||
                        tags.optString("dual_carriageway").equals("yes", ignoreCase = true)

                    val roadNameLimit = inferSpeedLimitFromHighwayOrName(street)
                    val classSpeed = when (highway) {
                        "motorway" -> 120
                        "motorway_link", "trunk" -> 100
                        "trunk_link" -> 80
                        "primary" -> if (lanes >= 3 || isDivided || (roadNameLimit != null && roadNameLimit >= 100)) 100 else 80
                        "primary_link" -> 70
                        "secondary" -> maxOf(if (lanes >= 3) 80 else 70, roadNameLimit ?: 0)
                        "secondary_link" -> 60
                        "tertiary" -> maxOf(60, if (roadNameLimit != null && roadNameLimit >= 80) roadNameLimit else 0)
                        "tertiary_link", "unclassified" -> if (roadNameLimit != null && roadNameLimit >= 80) roadNameLimit else 50
                        else -> parseOsmMaxSpeedKmh(null, highway)
                    }
                    val speed = explicitSpeed ?: classSpeed

                    val geomMatch = findClosestSegment(lat, lon, obj.optJSONArray("geometry"))
                    val distMeters = geomMatch?.distanceMeters ?: 24f

                    // Ignore far-away streets when closer candidate likely exists
                    if (distMeters > 48f && bestStreet != null) continue

                    val hierarchyScore = highwayHierarchyBias(highway, speedKmh)
                    val bearingScore = computeBearingScore(
                        vehicleBearing = bearingDeg,
                        segmentBearing = geomMatch?.segmentBearingDeg,
                        speedKmh = speedKmh
                    )
                    val nameBonus = if (street != null) -3f else 6f
                    val speedBonus = if (explicitSpeed != null) -3f else 0f

                    val totalScore = distMeters + hierarchyScore + bearingScore + nameBonus + speedBonus
                    if (totalScore < bestScore) {
                        bestScore = totalScore
                        bestStreet = street
                        bestSpeed = speed
                        bestIsExplicit = explicitSpeed != null
                    }
                }

                if (bestStreet != null || bestSpeed != null) {
                    OsmRoadCandidate(
                        streetName = bestStreet,
                        speedLimitKmh = bestSpeed,
                        isExplicitMaxSpeed = bestIsExplicit
                    )
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun highwayHierarchyBias(highway: String, speedKmh: Int): Float = when {
        speedKmh >= 75 -> when (highway) {
            "motorway", "trunk" -> -22f
            "primary" -> -16f
            "motorway_link", "trunk_link" -> -8f
            "secondary" -> -4f
            "primary_link", "secondary_link" -> 2f
            "tertiary", "tertiary_link" -> 12f
            "unclassified" -> 24f
            "residential", "living_street" -> 36f
            "service", "track" -> 48f
            else -> 12f
        }
        speedKmh >= 50 -> when (highway) {
            "motorway", "trunk" -> -15f
            "primary" -> -11f
            "motorway_link", "trunk_link", "secondary" -> -6f
            "primary_link", "secondary_link", "tertiary" -> 0f
            "unclassified" -> 10f
            "residential", "living_street" -> 22f
            "service", "track" -> 36f
            else -> 6f
        }
        else -> when (highway) {
            "motorway", "trunk" -> -9f
            "motorway_link", "trunk_link" -> -4f
            "primary" -> -6f
            "primary_link" -> -2f
            "secondary" -> -3.5f
            "tertiary" -> -1f
            "unclassified" -> 3f
            "residential", "living_street" -> 8f
            "service", "track" -> 20f
            else -> 5f
        }
    }

    private fun computeBearingScore(
        vehicleBearing: Float?,
        segmentBearing: Float?,
        speedKmh: Int
    ): Float {
        if (vehicleBearing == null || segmentBearing == null || speedKmh < 8) return 0f
        val diff = abs(((vehicleBearing - segmentBearing + 540f) % 360f) - 180f)
        val bidirectionalDiff = min(diff, 180f - diff)
        return when {
            bidirectionalDiff <= 22f -> -11f // Strongly aligned with vehicle direction
            bidirectionalDiff <= 40f -> -4f
            bidirectionalDiff >= 58f -> 20f  // Likely perpendicular cross street at intersection
            else -> 4f
        }
    }

    private fun findClosestSegment(lat: Double, lon: Double, geomArray: JSONArray?): SegmentMatch? {
        if (geomArray == null || geomArray.length() == 0) return null
        val points = ArrayList<RoadPoint>(geomArray.length())
        for (i in 0 until geomArray.length()) {
            val pt = geomArray.optJSONObject(i) ?: continue
            val pLat = pt.optDouble("lat", Double.NaN)
            val pLon = pt.optDouble("lon", Double.NaN)
            if (!pLat.isNaN() && !pLon.isNaN()) {
                points.add(RoadPoint(pLat, pLon))
            }
        }
        if (points.isEmpty()) return null
        if (points.size == 1) {
            val res = FloatArray(1)
            Location.distanceBetween(lat, lon, points[0].lat, points[0].lon, res)
            return SegmentMatch(res[0], null)
        }

        val metersPerLat = 111_132.0
        val metersPerLon = 111_320.0 * cos(lat * (PI / 180.0)).coerceAtLeast(0.1)

        var bestDist = Float.MAX_VALUE
        var bestBearing: Float? = null

        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val ax = (a.lon - lon) * metersPerLon
            val ay = (a.lat - lat) * metersPerLat
            val bx = (b.lon - lon) * metersPerLon
            val by = (b.lat - lat) * metersPerLat

            val dx = bx - ax
            val dy = by - ay
            val lenSq = dx * dx + dy * dy
            val t = if (lenSq > 1e-6) {
                (-(ax * dx + ay * dy) / lenSq).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val projX = ax + t * dx
            val projY = ay + t * dy
            val dist = hypot(projX, projY).toFloat()

            if (dist < bestDist) {
                bestDist = dist
                if (lenSq > 1.0) {
                    val segRad = atan2(dx, dy) // East from North = bearing
                    val deg = ((Math.toDegrees(segRad).toFloat() % 360f) + 360f) % 360f
                    bestBearing = deg
                }
            }
        }
        return SegmentMatch(bestDist, bestBearing)
    }

    private suspend fun queryGeocoderStreetName(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        return try {
            val geocoder = Geocoder(context, Locale("ar"))
            val addresses: List<Address> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(lat, lon, 3) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(emptyList())
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 3).orEmpty()
            }
            addresses.firstNotNullOfOrNull { addr ->
                addr.thoroughfare?.takeIf { it.isNotBlank() }
                    ?: addr.featureName?.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() || ch == '+' || ch == '-' } }
            } ?: addresses.firstOrNull()?.subLocality?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        val NON_DRIVABLE_HIGHWAYS = setOf(
            "footway",
            "pedestrian",
            "steps",
            "path",
            "cycleway",
            "bridleway",
            "corridor",
            "construction",
            "proposed"
        )
    }
}
