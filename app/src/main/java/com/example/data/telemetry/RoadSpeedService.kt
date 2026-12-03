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

fun inferSpeedLimitFromHighwayOrName(streetName: String?): Int? {
    val name = streetName?.trim()?.lowercase(Locale("ar")) ?: return null
    if (name.isEmpty()) return null
    return when {
        name.contains("سريع") || name.contains("دائري") ||
            name.contains("motorway") || name.contains("expressway") ||
            name.contains("freeway") || name.contains("ring road") -> 120

        name.contains("طريق") || name.contains("highway") || name.contains("boulevard") -> 80
        name.contains("شارع") || name.contains("avenue") || name.contains("street") || name.contains("st") -> 60
        name.contains("حي") || name.contains("ممر") || name.contains("lane") || name.contains("alley") -> 40
        else -> 60
    }
}

class RoadSpeedService(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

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

        val resolvedLimit = osmInfo?.speedLimitKmh
            ?: inferSpeedLimitFromHighwayOrName(resolvedStreet)

        if (resolvedStreet == null && resolvedLimit == null) {
            null
        } else {
            RoadSpeedInfo(
                streetName = resolvedStreet,
                speedLimitKmh = resolvedLimit,
                sourceLabelAr = if (osmInfo?.speedLimitKmh != null) "GPS • خرائط الطرق" else "GPS • نطاق الشارع"
            )
        }
    }

    private fun queryOverpassRoad(
        lat: Double,
        lon: Double,
        bearingDeg: Float?,
        speedKmh: Int
    ): RoadSpeedInfo? {
        return try {
            val query = "[out:json][timeout:4];way(around:38,$lat,$lon)[highway];out tags geom 10;"
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://overpass-api.de/api/interpreter?data=$encoded"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "HavalH9Cockpit/2.1")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val root = JSONObject(body)
                val elements = root.optJSONArray("elements") ?: return null

                var bestScore = Float.MAX_VALUE
                var bestStreet: String? = null
                var bestSpeed: Int? = null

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
                    val speed = parseOsmMaxSpeedKmh(maxSpeedRaw, highway)

                    val geomMatch = findClosestSegment(lat, lon, obj.optJSONArray("geometry"))
                    val distMeters = geomMatch?.distanceMeters ?: 22f

                    // Ignore far-away streets when closer candidate likely exists
                    if (distMeters > 34f && bestStreet != null) continue

                    val hierarchyScore = highwayHierarchyBias(highway)
                    val bearingScore = computeBearingScore(
                        vehicleBearing = bearingDeg,
                        segmentBearing = geomMatch?.segmentBearingDeg,
                        speedKmh = speedKmh
                    )
                    val nameBonus = if (street != null) -3f else 6f
                    val speedBonus = if (maxSpeedRaw != null) -2f else 0f

                    val totalScore = distMeters + hierarchyScore + bearingScore + nameBonus + speedBonus
                    if (totalScore < bestScore) {
                        bestScore = totalScore
                        bestStreet = street ?: bestStreet
                        bestSpeed = speed ?: bestSpeed
                    }
                }

                if (bestStreet != null || bestSpeed != null) {
                    RoadSpeedInfo(streetName = bestStreet, speedLimitKmh = bestSpeed)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun highwayHierarchyBias(highway: String): Float = when (highway) {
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
