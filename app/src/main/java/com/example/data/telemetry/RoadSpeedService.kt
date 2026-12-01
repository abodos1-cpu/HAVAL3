package com.example.data.telemetry

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class RoadSpeedInfo(
    val streetName: String? = null,
    val speedLimitKmh: Int? = null,
    val sourceLabelAr: String = "GPS"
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

    suspend fun lookupRoadInfo(lat: Double, lon: Double): RoadSpeedInfo? = withContext(Dispatchers.IO) {
        val osmInfo = queryOverpassRoad(lat, lon)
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

    private fun queryOverpassRoad(lat: Double, lon: Double): RoadSpeedInfo? {
        return try {
            val query = "[out:json][timeout:4];way(around:50,$lat,$lon)[highway];out tags 3;"
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://overpass-api.de/api/interpreter?data=$encoded"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "HavalH9Cockpit/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val root = JSONObject(body)
                val elements = root.optJSONArray("elements") ?: return null

                var bestStreet: String? = null
                var bestSpeed: Int? = null

                for (i in 0 until elements.length()) {
                    val tags = elements.optJSONObject(i)?.optJSONObject("tags") ?: continue
                    val highway = tags.optString("highway").takeIf { it.isNotBlank() } ?: continue
                    if (highway in setOf("footway", "pedestrian", "steps", "path", "cycleway")) continue

                    val nameAr = tags.optString("name:ar").takeIf { it.isNotBlank() }
                    val nameDefault = tags.optString("name").takeIf { it.isNotBlank() }
                    val refCode = tags.optString("ref").takeIf { it.isNotBlank() }
                    val street = nameAr ?: nameDefault ?: refCode

                    val maxSpeedRaw = tags.optString("maxspeed").takeIf { it.isNotBlank() }
                    val speed = parseOsmMaxSpeedKmh(maxSpeedRaw, highway)

                    if (bestStreet == null && street != null) bestStreet = street
                    if (bestSpeed == null && speed != null) bestSpeed = speed

                    // Prefer ways that have both explicit street name and speed
                    if (street != null && speed != null) {
                        bestStreet = street
                        bestSpeed = speed
                        break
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

    private suspend fun queryGeocoderStreetName(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        return try {
            val geocoder = Geocoder(context, Locale("ar"))
            val addresses: List<Address> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(emptyList())
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1).orEmpty()
            }
            val addr = addresses.firstOrNull() ?: return null
            addr.thoroughfare?.takeIf { it.isNotBlank() }
                ?: addr.featureName?.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() || ch == '+' || ch == '-' } }
                ?: addr.subLocality?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}
