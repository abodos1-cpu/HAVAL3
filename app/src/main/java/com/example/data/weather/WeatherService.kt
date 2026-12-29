package com.example.data.weather

import com.example.data.security.BoundedHttpReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class WeatherCity(
    val id: String,
    val nameAr: String,
    val lat: Double,
    val lon: Double
)

object WeatherPresets {
    val cities = listOf(
        WeatherCity("riyadh", "الرياض", 24.7136, 46.6753),
        WeatherCity("jeddah", "جدة", 21.4858, 39.1925),
        WeatherCity("dammam", "الدمام", 26.4207, 50.0888),
        WeatherCity("dubai", "دبي", 25.2048, 55.2708),
        WeatherCity("kuwait", "الكويت", 29.3759, 47.9774),
        WeatherCity("cairo", "القاهرة", 30.0444, 31.2357)
    )

    fun findById(id: String): WeatherCity = cities.firstOrNull { it.id == id } ?: cities.first()
}

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Ready(
        val cityNameAr: String,
        val temperatureC: Int,
        val windKmh: Int,
        val conditionAr: String,
        val weatherCode: Int,
        val isDay: Boolean,
        val isFromGps: Boolean,
        val upcomingShiftSummaryAr: String? = null,
        val upcomingWeatherCode: Int? = null,
        val maxUpcomingWindKmh: Int = 0,
        val maxUpcomingTempC: Int? = null,
        val maxPrecipitationProbability: Int = 0
    ) : WeatherUiState

    data class Error(val cityNameAr: String, val messageAr: String) : WeatherUiState
}

data class UpcomingWeatherShift(
    val summaryAr: String,
    val weatherCode: Int,
    val hoursAhead: Int,
    val maxWindKmh: Int,
    val maxTempC: Int?,
    val maxPrecipProbability: Int
)

class WeatherService {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchCurrentWeather(
        lat: Double,
        lon: Double,
        cityNameAr: String,
        isFromGps: Boolean
    ): WeatherUiState = withContext(Dispatchers.IO) {
        if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            return@withContext WeatherUiState.Error(cityNameAr, "إحداثيات غير صالحة")
        }
        try {
            val url =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,weather_code,wind_speed_10m,is_day" +
                    "&hourly=temperature_2m,weather_code,wind_speed_10m,precipitation_probability&forecast_hours=6"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext WeatherUiState.Error(cityNameAr, "تعذر تحديث الطقس")
                }
                val body = BoundedHttpReader.readBoundedUtf8(
                    response.body,
                    BoundedHttpReader.WEATHER_MAX_BYTES
                ) ?: return@withContext WeatherUiState.Error(cityNameAr, "بيانات غير متوفرة")
                parseOpenMeteoWeatherJson(body, cityNameAr, isFromGps)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            WeatherUiState.Error(cityNameAr, "غير متصل")
        }
    }

    companion object {
        fun mapWmoToArabic(code: Int): String = when (code) {
            0 -> "سماء صافية"
            1, 2 -> "غائم جزئياً"
            3 -> "غائم"
            45, 48 -> "ضباب"
            51, 53, 55, 61, 63, 65 -> "أمطار"
            71, 73, 75 -> "ثلوج"
            80, 81, 82 -> "زخات مطر"
            95, 96, 99 -> "عاصفة رعدية"
            else -> "معتدل"
        }

        fun isRainOrStormCode(code: Int): Boolean =
            code in 51..67 || code in 80..82 || code in 95..99

        fun isStormCode(code: Int): Boolean = code in 95..99

        fun isFogCode(code: Int): Boolean = code == 45 || code == 48

        fun parseOpenMeteoWeatherJson(
            body: String,
            cityNameAr: String,
            isFromGps: Boolean
        ): WeatherUiState.Ready {
            val root = JSONObject(body)
            val current = root.getJSONObject("current")
            val temp = current.getDouble("temperature_2m").toInt()
            val code = current.getInt("weather_code")
            val wind = current.getDouble("wind_speed_10m").toInt().coerceAtLeast(0)
            val isDay = current.optInt("is_day", 1) == 1

            val hourly = root.optJSONObject("hourly")
            val hourlyCodes = mutableListOf<Int>()
            val hourlyTemps = mutableListOf<Int>()
            val hourlyWinds = mutableListOf<Int>()
            val hourlyPrecip = mutableListOf<Int>()

            if (hourly != null) {
                val codesArr = hourly.optJSONArray("weather_code")
                val tempsArr = hourly.optJSONArray("temperature_2m")
                val windsArr = hourly.optJSONArray("wind_speed_10m")
                val precipArr = hourly.optJSONArray("precipitation_probability")
                val count = listOfNotNull(
                    codesArr?.length(),
                    tempsArr?.length(),
                    windsArr?.length(),
                    precipArr?.length()
                ).maxOrNull()?.coerceAtMost(6) ?: 0

                for (i in 0 until count) {
                    if (codesArr != null && i < codesArr.length() && !codesArr.isNull(i)) {
                        hourlyCodes += codesArr.optInt(i, code)
                    }
                    if (tempsArr != null && i < tempsArr.length() && !tempsArr.isNull(i)) {
                        hourlyTemps += tempsArr.optDouble(i, temp.toDouble()).toInt()
                    }
                    if (windsArr != null && i < windsArr.length() && !windsArr.isNull(i)) {
                        hourlyWinds += windsArr.optDouble(i, wind.toDouble()).toInt().coerceAtLeast(0)
                    }
                    if (precipArr != null && i < precipArr.length() && !precipArr.isNull(i)) {
                        hourlyPrecip += precipArr.optInt(i, 0).coerceIn(0, 100)
                    }
                }
            }

            val maxWind = (hourlyWinds + wind).maxOrNull() ?: wind
            val maxTemp = (hourlyTemps + temp).maxOrNull()
            val maxPrecip = hourlyPrecip.maxOrNull() ?: 0
            val shift = detectUpcomingWeatherShift(
                currentCode = code,
                currentTempC = temp,
                currentWindKmh = wind,
                hourlyCodes = hourlyCodes,
                hourlyTemps = hourlyTemps,
                hourlyWinds = hourlyWinds,
                hourlyPrecipProbs = hourlyPrecip
            )

            return WeatherUiState.Ready(
                cityNameAr = cityNameAr,
                temperatureC = temp,
                windKmh = wind,
                conditionAr = mapWmoToArabic(code),
                weatherCode = code,
                isDay = isDay,
                isFromGps = isFromGps,
                upcomingShiftSummaryAr = shift?.summaryAr,
                upcomingWeatherCode = shift?.weatherCode ?: hourlyCodes.lastOrNull(),
                maxUpcomingWindKmh = maxWind,
                maxUpcomingTempC = maxTemp,
                maxPrecipitationProbability = maxPrecip
            )
        }

        internal fun formatHoursAheadAr(hoursAhead: Int): String = when (hoursAhead.coerceIn(1, 6)) {
            1 -> "بعد ساعة"
            2 -> "بعد ساعتين"
            else -> "خلال $hoursAhead ساعات"
        }

        /**
         * Inspects the next 6 hourly Open-Meteo slots to identify meaningful upcoming weather shifts
         * relevant to driving safety (thunderstorms, rain, fog, dust-bearing winds > 35 km/h,
         * extreme heat > 45°C, or clear-to-overcast change).
         */
        fun detectUpcomingWeatherShift(
            currentCode: Int,
            currentTempC: Int,
            currentWindKmh: Int,
            hourlyCodes: List<Int>,
            hourlyTemps: List<Int>,
            hourlyWinds: List<Int>,
            hourlyPrecipProbs: List<Int>
        ): UpcomingWeatherShift? {
            val slotCount = maxOf(
                hourlyCodes.size,
                hourlyTemps.size,
                hourlyWinds.size,
                hourlyPrecipProbs.size
            ).coerceAtMost(6)
            if (slotCount == 0) return null

            val maxWind = (hourlyWinds + currentWindKmh).maxOrNull() ?: currentWindKmh
            val maxTemp = (hourlyTemps + currentTempC).maxOrNull()
            val maxPrecip = hourlyPrecipProbs.maxOrNull() ?: 0

            // Skip slot 0 if it mirrors the current hour, otherwise treat index i as (i + 1) hours ahead when > 0
            val startIdx = if (slotCount > 1) 1 else 0

            // 1. Thunderstorm
            for (i in startIdx until slotCount) {
                val hCode = hourlyCodes.getOrNull(i) ?: continue
                if (isStormCode(hCode)) {
                    val hrs = (i).coerceAtLeast(1)
                    return UpcomingWeatherShift(
                        summaryAr = "متوقع عاصفة رعدية ${formatHoursAheadAr(hrs)}",
                        weatherCode = hCode,
                        hoursAhead = hrs,
                        maxWindKmh = maxWind,
                        maxTempC = maxTemp,
                        maxPrecipProbability = maxPrecip
                    )
                }
            }

            // 2. Rain / high precipitation probability
            for (i in startIdx until slotCount) {
                val hCode = hourlyCodes.getOrNull(i) ?: currentCode
                val precip = hourlyPrecipProbs.getOrNull(i) ?: 0
                if (isRainOrStormCode(hCode) || precip >= 50) {
                    val hrs = (i).coerceAtLeast(1)
                    val effectiveCode = if (isRainOrStormCode(hCode)) hCode else 61
                    val probSuffix = if (precip >= 40) " ($precip%)" else ""
                    return UpcomingWeatherShift(
                        summaryAr = "متوقع أمطار ${formatHoursAheadAr(hrs)}$probSuffix",
                        weatherCode = effectiveCode,
                        hoursAhead = hrs,
                        maxWindKmh = maxWind,
                        maxTempC = maxTemp,
                        maxPrecipProbability = maxPrecip
                    )
                }
            }

            // 3. Fog
            for (i in startIdx until slotCount) {
                val hCode = hourlyCodes.getOrNull(i) ?: continue
                if (isFogCode(hCode)) {
                    val hrs = (i).coerceAtLeast(1)
                    return UpcomingWeatherShift(
                        summaryAr = "متوقع ضباب وتدني رؤية ${formatHoursAheadAr(hrs)}",
                        weatherCode = hCode,
                        hoursAhead = hrs,
                        maxWindKmh = maxWind,
                        maxTempC = maxTemp,
                        maxPrecipProbability = maxPrecip
                    )
                }
            }

            // 4. Strong wind / sand-dust risk (> 35 km/h)
            for (i in startIdx until slotCount) {
                val hWind = hourlyWinds.getOrNull(i) ?: continue
                if (hWind > 35) {
                    val hrs = (i).coerceAtLeast(1)
                    val hCode = hourlyCodes.getOrNull(i) ?: currentCode
                    return UpcomingWeatherShift(
                        summaryAr = "رياح قوية وغبار ${formatHoursAheadAr(hrs)} ($hWind كم/س)",
                        weatherCode = hCode,
                        hoursAhead = hrs,
                        maxWindKmh = maxWind,
                        maxTempC = maxTemp,
                        maxPrecipProbability = maxPrecip
                    )
                }
            }

            // 5. Extreme heat (> 45°C)
            for (i in startIdx until slotCount) {
                val hTemp = hourlyTemps.getOrNull(i) ?: continue
                if (hTemp > 45) {
                    val hrs = (i).coerceAtLeast(1)
                    val hCode = hourlyCodes.getOrNull(i) ?: currentCode
                    return UpcomingWeatherShift(
                        summaryAr = "حرارة شديدة مرتفعة ${formatHoursAheadAr(hrs)} ($hTemp°م)",
                        weatherCode = hCode,
                        hoursAhead = hrs,
                        maxWindKmh = maxWind,
                        maxTempC = maxTemp,
                        maxPrecipProbability = maxPrecip
                    )
                }
            }

            // 6. Clear/sunny -> overcast cloud buildup
            if (currentCode <= 1) {
                for (i in startIdx until slotCount) {
                    val hCode = hourlyCodes.getOrNull(i) ?: continue
                    if (hCode == 3) {
                        val hrs = (i).coerceAtLeast(1)
                        return UpcomingWeatherShift(
                            summaryAr = "تحوّل الجو إلى غائم ${formatHoursAheadAr(hrs)}",
                            weatherCode = hCode,
                            hoursAhead = hrs,
                            maxWindKmh = maxWind,
                            maxTempC = maxTemp,
                            maxPrecipProbability = maxPrecip
                        )
                    }
                }
            }

            return null
        }
    }
}

