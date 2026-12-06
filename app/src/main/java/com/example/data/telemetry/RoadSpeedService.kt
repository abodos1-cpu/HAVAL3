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
        // Handle multi-value tags like "100;80" or "100|80" by taking the primary lane value first
        val primaryToken = raw.split(';', '|', ',').firstOrNull()?.trim().orEmpty()
        val numericMatch = Regex("""(\d{2,3})""").find(primaryToken)
        if (numericMatch != null) {
            val value = numericMatch.groupValues[1].toIntOrNull()
            if (value != null && value in 15..200) {
                return if (primaryToken.contains("mph", ignoreCase = true)) {
                    (value * 1.60934).toInt().coerceIn(20, 180)
                } else {
                    value
                }
            }
        }
        val lower = primaryToken.lowercase(Locale.US)
        when {
            lower == "none" || lower == "signals" || lower == "variable" -> {
                // Fall through to highway type classification
            }
            lower.contains("motorway") -> return 120
            lower.contains("trunk") || lower.contains("rural") -> return 100
            lower.contains("primary") -> return 80
            lower.contains("secondary") -> return 70
            lower.contains("urban") -> {
                return when (highwayType?.lowercase(Locale.US)) {
                    "motorway", "trunk" -> 100
                    "primary", "secondary" -> 80
                    else -> 60
                }
            }
            lower.contains("living") || lower.contains("walk") -> return 30
        }
    }

    return when (highwayType?.lowercase(Locale.US)) {
        "motorway" -> 120
        "motorway_link", "trunk" -> 100
        "trunk_link", "primary" -> 80
        "primary_link", "secondary" -> 70
        "secondary_link", "tertiary" -> 60
        "tertiary_link", "unclassified" -> 50
        "residential", "living_street" -> 40
        "service", "track" -> 30
        else -> null
    }
}

private fun normalizeArabicRoadName(streetName: String): String {
    val stripped = streetName
        .replace(Regex("[\u064B-\u065F\u0670\u0640]"), "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ٱ', 'ا')
        .replace('ى', 'ي')
        .replace('ة', 'ه')
        .replace('ؤ', 'و')
        .replace('ئ', 'ي')
        .trim()
        .lowercase(Locale("ar"))
    return stripped.replace(Regex("\\s+"), " ")
}

private val HIGHWAY_120_KEYWORDS_AR = listOf(
    "السريع",
    "سريع",
    "الدائري",
    "دائري",
    "الأوسطي",
    "اوسطي"
).map(::normalizeArabicRoadName)

private val HIGHWAY_100_KEYWORDS_AR = listOf(
    "الخرج",
    "الأحمر",
    "الأفلاج",
    "ليلى",
    "السليل",
    "حوطة",
    "الحوطة",
    "الدلم",
    "خريص",
    "الثمامة",
    "الجنادرية",
    "صلبوخ",
    "الحائر",
    "ديراب",
    "القدية",
    "العيينة",
    "الجبيل",
    "الدمام",
    "مكة",
    "المدينة",
    "القصيم",
    "الطائف",
    "أبها",
    "خميس مشيط",
    "جدة",
    "ينبع",
    "تبوك",
    "حائل",
    "الأحساء",
    "بقيق",
    "الهفوف",
    "رماح",
    "المجمعة",
    "المزاحمية",
    "ضرما",
    "القويعية",
    "وادي الدواسر",
    "ساجر",
    "شقراء",
    "الدوادمي",
    "الملك فهد",
    "الملك سلمان",
    "الملك عبدالله",
    "الملك عبدالعزيز",
    "الملك خالد",
    "الإمام",
    "موسى بن نصير",
    "أنس بن مالك",
    "عثمان بن عفان",
    "خالد بن الوليد",
    "تركي الأول",
    "مطار",
    "طريق المطار",
    "المحوري",
    "امتداد",
    "الشمالي",
    "الجنوبي",
    "الشرقي",
    "الغربي"
).map(::normalizeArabicRoadName)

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
    "dammam",
    "makkah",
    "mecca",
    "madinah",
    "qassim",
    "jeddah",
    "ahsa",
    "abqaiq",
    "hofuf",
    "king fahd",
    "king salman",
    "king abdullah",
    "king abdulaziz",
    "king khalid",
    "airport road",
    "trunk"
)

private val ARTERIAL_80_KEYWORDS_AR = listOf(
    "طريق",
    "العروبة",
    "التحلية",
    "التخصصي",
    "الثلاثين",
    "الستين",
    "الأربعين",
    "الثمانين",
    "المية",
    "الشباب",
    "الأمير",
    "أبوبكر",
    "الوليد",
    "عمر بن الخطاب",
    "علي بن أبي طالب"
).map(::normalizeArabicRoadName)

fun inferSpeedLimitFromHighwayOrName(streetName: String?): Int? {
    val rawName = streetName?.trim() ?: return null
    if (rawName.isEmpty()) return null
    val norm = normalizeArabicRoadName(rawName)
    val lowerEn = rawName.lowercase(Locale.US)
    return when {
        HIGHWAY_120_KEYWORDS_AR.any { norm.contains(it) } ||
            lowerEn.contains("motorway") || lowerEn.contains("expressway") ||
            lowerEn.contains("freeway") || lowerEn.contains("ring road") -> 120

        HIGHWAY_100_KEYWORDS_AR.any { norm.contains(it) } ||
            HIGHWAY_100_KEYWORDS_EN.any { lowerEn.contains(it) } -> 100

        ARTERIAL_80_KEYWORDS_AR.any { norm.contains(it) } ||
            lowerEn.contains("highway") || lowerEn.contains("boulevard") ||
            lowerEn.contains("blvd") || lowerEn.contains("rd") || lowerEn.contains("road") -> 80

        norm.contains("شارع") || lowerEn.contains("avenue") ||
            lowerEn.contains("street") || Regex("""\bst\b""").containsMatchIn(lowerEn) -> 60

        norm.contains("حي") || norm.contains("ممر") || norm.contains("خدمه") ||
            lowerEn.contains("lane") || lowerEn.contains("alley") || lowerEn.contains("service") -> 40

        else -> null
    }
}

class RoadSpeedService(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private data class OsmRoadCandidate(
        val streetName: String?,
        val speedLimitKmh: Int?,
        val isExplicitMaxSpeed: Boolean,
        val highwayType: String?
    )

    private data class CachedOverpassTile(
        val centerLat: Double,
        val centerLon: Double,
        val fetchedAtMillis: Long,
        val elements: JSONArray
    )

    private var cachedTile: CachedOverpassTile? = null
    private var lastNominatimLat: Double? = null
    private var lastNominatimLon: Double? = null
    private var lastNominatimStreet: String? = null
    private var lastNominatimMillis: Long = 0L

    suspend fun lookupRoadInfo(
        lat: Double,
        lon: Double,
        bearingDeg: Float? = null,
        speedKmh: Int = 0
    ): RoadSpeedInfo? = withContext(Dispatchers.IO) {
        val osmInfo = queryOverpassRoad(lat, lon, bearingDeg, speedKmh)
        val geocoderStreet = if (osmInfo?.streetName.isNullOrBlank()) {
            queryGeocoderStreetName(lat, lon) ?: queryNominatimStreetName(lat, lon)
        } else {
            null
        }

        val resolvedStreet = osmInfo?.streetName?.takeIf { it.isNotBlank() }
            ?: geocoderStreet?.takeIf { it.isNotBlank() }

        val inferredFromName = inferSpeedLimitFromHighwayOrName(resolvedStreet)
        val isServiceRoad = osmInfo?.highwayType in setOf("service", "track", "residential", "living_street")
        val resolvedLimit = when {
            osmInfo?.isExplicitMaxSpeed == true && osmInfo.speedLimitKmh != null -> osmInfo.speedLimitKmh
            osmInfo?.speedLimitKmh != null && inferredFromName != null -> {
                if (isServiceRoad && speedKmh < 55) osmInfo.speedLimitKmh
                else maxOf(osmInfo.speedLimitKmh, inferredFromName)
            }
            osmInfo?.speedLimitKmh != null -> osmInfo.speedLimitKmh
            inferredFromName != null -> inferredFromName
            resolvedStreet != null -> if (speedKmh >= 75) 100 else 60
            else -> null
        }

        if (resolvedStreet == null && resolvedLimit == null) {
            null
        } else {
            RoadSpeedInfo(
                streetName = resolvedStreet,
                speedLimitKmh = resolvedLimit,
                sourceLabelAr = when {
                    osmInfo?.isExplicitMaxSpeed == true -> "GPS • لوحة الطريق"
                    osmInfo != null -> "GPS • تصنيف الطريق"
                    else -> "GPS • اسم الشارع"
                }
            )
        }
    }

    private fun queryOverpassRoad(
        lat: Double,
        lon: Double,
        bearingDeg: Float?,
        speedKmh: Int
    ): OsmRoadCandidate? {
        val now = System.currentTimeMillis()
        val tile = cachedTile
        if (tile != null && (now - tile.fetchedAtMillis) < 90_000L) {
            val res = FloatArray(1)
            Location.distanceBetween(tile.centerLat, tile.centerLon, lat, lon, res)
            if (res[0] <= 210f) {
                evaluateElements(tile.elements, lat, lon, bearingDeg, speedKmh)?.let { return it }
            }
        }

        // Fetch 280m around current position so subsequent driving ticks evaluate offline from tile cache
        val searchRadius = 280
        val query = "[out:json][timeout:6];way(around:$searchRadius,$lat,$lon)[highway~\"^(motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|motorway_link|trunk_link|primary_link|secondary_link|tertiary_link|service)$\"];out tags geom 55;"
        val encoded = URLEncoder.encode(query, "UTF-8")
        val endpoints = listOf(
            "https://overpass-api.de/api/interpreter?data=$encoded",
            "https://overpass.kumi.systems/api/interpreter?data=$encoded",
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter?data=$encoded"
        )

        for (url in endpoints) {
            val elements = fetchOverpassElements(url)
            if (elements != null && elements.length() > 0) {
                cachedTile = CachedOverpassTile(lat, lon, now, elements)
                val evaluated = evaluateElements(elements, lat, lon, bearingDeg, speedKmh)
                if (evaluated != null) return evaluated
            }
        }
        return null
    }

    private fun fetchOverpassElements(url: String): JSONArray? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "HavalH9Cockpit/2.9")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val root = JSONObject(body)
                root.optJSONArray("elements")
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun evaluateElements(
        elements: JSONArray,
        lat: Double,
        lon: Double,
        bearingDeg: Float?,
        speedKmh: Int
    ): OsmRoadCandidate? {
        var bestScore = Float.MAX_VALUE
        var bestStreet: String? = null
        var bestSpeed: Int? = null
        var bestIsExplicit = false
        var bestHighway: String? = null

        val maxAcceptableDistanceMeters = if (speedKmh >= 50) 65f else 52f

        for (i in 0 until elements.length()) {
            val obj = elements.optJSONObject(i) ?: continue
            val tags = obj.optJSONObject("tags") ?: continue
            val highway = tags.optString("highway").takeIf { it.isNotBlank() }?.lowercase(Locale.US) ?: continue
            if (highway in NON_DRIVABLE_HIGHWAYS) continue

            val geomMatch = findClosestSegment(lat, lon, obj.optJSONArray("geometry"))
            val distMeters = geomMatch?.distanceMeters ?: 28f

            // Wide multi-lane highways may have a center median 30-50m from outer lanes, whereas small streets shouldn't match from afar
            val wayDistLimit = if (highway in MAJOR_HIGHWAYS) maxAcceptableDistanceMeters else 36f
            if (distMeters > wayDistLimit && bestStreet != null) continue

            val nameAr = tags.optString("name:ar").takeIf { it.isNotBlank() }
                ?: tags.optString("official_name:ar").takeIf { it.isNotBlank() }
                ?: tags.optString("alt_name:ar").takeIf { it.isNotBlank() }
            val nameDefault = tags.optString("name").takeIf { it.isNotBlank() }
                ?: tags.optString("alt_name").takeIf { it.isNotBlank() }
            val refCode = tags.optString("ref").takeIf { it.isNotBlank() }
            val street = nameAr ?: nameDefault ?: refCode

            val maxSpeedRaw = tags.optString("maxspeed").takeIf { it.isNotBlank() }
                ?: tags.optString("maxspeed:forward").takeIf { it.isNotBlank() }
                ?: tags.optString("maxspeed:backward").takeIf { it.isNotBlank() }
                ?: tags.optString("zone:maxspeed").takeIf { it.isNotBlank() }
                ?: tags.optString("source:maxspeed").takeIf { it.isNotBlank() }
                ?: tags.optString("maxspeed:advisory").takeIf { it.isNotBlank() }

            val explicitSpeed = if (maxSpeedRaw != null) parseOsmMaxSpeedKmh(maxSpeedRaw, highway) else null
            val isExplicitTag = explicitSpeed != null &&
                tags.optString("maxspeed").takeIf { it.isNotBlank() } != null &&
                Regex("""\d{2,3}""").containsMatchIn(tags.optString("maxspeed"))

            val lanes = tags.optString("lanes").toIntOrNull()
                ?: tags.optString("lanes:forward").toIntOrNull()
                ?: 0
            val isDivided = tags.optString("oneway").equals("yes", ignoreCase = true) ||
                tags.optString("dual_carriageway").equals("yes", ignoreCase = true)

            val roadNameLimit = inferSpeedLimitFromHighwayOrName(street)
            val classSpeed = when (highway) {
                "motorway" -> 120
                "motorway_link" -> 80
                "trunk" -> if (lanes >= 4) 120 else 100
                "trunk_link" -> 80
                "primary" -> when {
                    roadNameLimit != null && roadNameLimit >= 100 -> roadNameLimit
                    lanes >= 3 || isDivided -> 100
                    else -> 80
                }
                "primary_link" -> 70
                "secondary" -> maxOf(if (lanes >= 3 || isDivided) 80 else 70, roadNameLimit ?: 0)
                "secondary_link" -> 60
                "tertiary" -> maxOf(if (lanes >= 3 || isDivided) 70 else 60, roadNameLimit ?: 0)
                "tertiary_link", "unclassified" -> if (roadNameLimit != null && roadNameLimit >= 80) roadNameLimit else 50
                else -> parseOsmMaxSpeedKmh(null, highway)
            }
            val speed = explicitSpeed ?: classSpeed

            val hierarchyScore = highwayHierarchyBias(highway, speedKmh)
            val bearingScore = computeBearingScore(
                vehicleBearing = bearingDeg,
                segmentBearing = geomMatch?.segmentBearingDeg,
                speedKmh = speedKmh
            )
            val nameBonus = if (street != null) -4f else 6f
            val speedBonus = if (isExplicitTag) -4f else 0f

            val totalScore = distMeters + hierarchyScore + bearingScore + nameBonus + speedBonus
            if (totalScore < bestScore) {
                bestScore = totalScore
                bestStreet = street
                bestSpeed = speed
                bestIsExplicit = isExplicitTag
                bestHighway = highway
            }
        }

        return if (bestStreet != null || bestSpeed != null) {
            OsmRoadCandidate(
                streetName = bestStreet,
                speedLimitKmh = bestSpeed,
                isExplicitMaxSpeed = bestIsExplicit,
                highwayType = bestHighway
            )
        } else {
            null
        }
    }

    private fun highwayHierarchyBias(highway: String, speedKmh: Int): Float = when {
        speedKmh >= 75 -> when (highway) {
            "motorway", "trunk" -> -28f
            "primary" -> -20f
            "motorway_link", "trunk_link" -> -10f
            "secondary" -> -6f
            "primary_link", "secondary_link" -> 4f
            "tertiary", "tertiary_link" -> 16f
            "unclassified" -> 30f
            "residential", "living_street" -> 48f
            "service", "track" -> 70f
            else -> 16f
        }
        speedKmh >= 50 -> when (highway) {
            "motorway", "trunk" -> -19f
            "primary" -> -14f
            "motorway_link", "trunk_link", "secondary" -> -8f
            "primary_link", "secondary_link", "tertiary" -> 0f
            "unclassified" -> 14f
            "residential", "living_street" -> 30f
            "service", "track" -> 50f
            else -> 8f
        }
        else -> when (highway) {
            "motorway", "trunk" -> -10f
            "primary" -> -7f
            "motorway_link", "trunk_link" -> -4f
            "secondary" -> -4f
            "primary_link" -> -2f
            "tertiary" -> -1f
            "unclassified" -> 4f
            "residential", "living_street" -> 10f
            "service", "track" -> 26f
            else -> 6f
        }
    }

    private fun computeBearingScore(
        vehicleBearing: Float?,
        segmentBearing: Float?,
        speedKmh: Int
    ): Float {
        if (vehicleBearing == null || segmentBearing == null || speedKmh < 6) return 0f
        val diff = abs(((vehicleBearing - segmentBearing + 540f) % 360f) - 180f)
        val bidirectionalDiff = min(diff, 180f - diff)
        return when {
            bidirectionalDiff <= 24f -> -14f // Aligned with vehicle direction
            bidirectionalDiff <= 42f -> -5f
            bidirectionalDiff >= 58f -> 24f  // Cross-street / perpendicular intersection
            else -> 5f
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

    private fun queryNominatimStreetName(lat: Double, lon: Double): String? {
        val now = System.currentTimeMillis()
        val prevLat = lastNominatimLat
        val prevLon = lastNominatimLon
        if (prevLat != null && prevLon != null && (now - lastNominatimMillis) < 12_000L) {
            val res = FloatArray(1)
            Location.distanceBetween(prevLat, prevLon, lat, lon, res)
            if (res[0] < 80f) return lastNominatimStreet
        }
        return try {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&zoom=17&accept-language=ar"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "HavalH9Cockpit/2.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val json = JSONObject(body)
                val address = json.optJSONObject("address")
                val road = address?.optString("road")?.takeIf { it.isNotBlank() }
                    ?: address?.optString("highway")?.takeIf { it.isNotBlank() }
                    ?: json.optString("name").takeIf { it.isNotBlank() }
                lastNominatimLat = lat
                lastNominatimLon = lon
                lastNominatimMillis = now
                lastNominatimStreet = road
                road
            }
        } catch (_: Exception) {
            null
        }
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
        val MAJOR_HIGHWAYS = setOf(
            "motorway",
            "motorway_link",
            "trunk",
            "trunk_link",
            "primary",
            "primary_link",
            "secondary"
        )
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
