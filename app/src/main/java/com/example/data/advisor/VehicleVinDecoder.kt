package com.example.data.advisor

import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.data.security.BoundedHttpReader
import com.example.data.security.LogSanitizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private const val TAG = "VehicleVinDecoder"
private const val NHTSA_TIMEOUT_MS = 7_000

@Immutable
data class VinDecodeResult(
    val normalizedVin: String,
    val isValidFormat: Boolean,
    val errorAr: String? = null,
    val makeEn: String = "",
    val makeAr: String = "",
    val model: String = "",
    val modelYear: String = "",
    val engineSummary: String = "",
    val driveType: String = "",
    val fuelType: String = "",
    val countryAr: String = "",
    val isModelConfirmedByRegistry: Boolean = false,
    val sourceLabelAr: String = "",
    val matchedBuiltInModelId: String? = null,
    val matchedBuiltInBrandId: String? = null
) {
    val displayTitleAr: String
        get() {
            val brand = makeAr.ifBlank { makeEn }
            return listOf(brand, model, modelYear)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .trim()
        }
}

@Immutable
data class VehicleReferenceSpecs(
    val vehicleTitleAr: String,
    val normalEngineTempAr: String,
    val normalGearboxTempAr: String,
    val recommendedTirePsiAr: String,
    val engineOilSpecAr: String,
    val gearboxOilSpecAr: String,
    val coolantAndBatteryAr: String,
    val commonIssuesSummaryAr: String,
    val sourcesNoteAr: String,
    val isAiVerifiedForVin: Boolean = false
) {
    fun toJsonString(): String = buildString {
        append('{')
        append("\"vehicleTitleAr\":\""); append(jsonEscape(vehicleTitleAr)); append("\",")
        append("\"normalEngineTempAr\":\""); append(jsonEscape(normalEngineTempAr)); append("\",")
        append("\"normalGearboxTempAr\":\""); append(jsonEscape(normalGearboxTempAr)); append("\",")
        append("\"recommendedTirePsiAr\":\""); append(jsonEscape(recommendedTirePsiAr)); append("\",")
        append("\"engineOilSpecAr\":\""); append(jsonEscape(engineOilSpecAr)); append("\",")
        append("\"gearboxOilSpecAr\":\""); append(jsonEscape(gearboxOilSpecAr)); append("\",")
        append("\"coolantAndBatteryAr\":\""); append(jsonEscape(coolantAndBatteryAr)); append("\",")
        append("\"commonIssuesSummaryAr\":\""); append(jsonEscape(commonIssuesSummaryAr)); append("\",")
        append("\"sourcesNoteAr\":\""); append(jsonEscape(sourcesNoteAr)); append("\",")
        append("\"isAiVerifiedForVin\":"); append(isAiVerifiedForVin)
        append('}')
    }

    companion object {
        fun fromJsonStringOrNull(raw: String?): VehicleReferenceSpecs? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val fields = parseFlatJsonFields(raw)
                val engineTemp = fields["normalEngineTempAr"].orEmpty().trim()
                val tirePsi = fields["recommendedTirePsiAr"].orEmpty().trim()
                if (engineTemp.isBlank() || tirePsi.isBlank()) return null
                VehicleReferenceSpecs(
                    vehicleTitleAr = fields["vehicleTitleAr"].orEmpty().trim(),
                    normalEngineTempAr = engineTemp,
                    normalGearboxTempAr = fields["normalGearboxTempAr"].orEmpty().trim(),
                    recommendedTirePsiAr = tirePsi,
                    engineOilSpecAr = fields["engineOilSpecAr"].orEmpty().trim(),
                    gearboxOilSpecAr = fields["gearboxOilSpecAr"].orEmpty().trim(),
                    coolantAndBatteryAr = fields["coolantAndBatteryAr"].orEmpty().trim(),
                    commonIssuesSummaryAr = fields["commonIssuesSummaryAr"].orEmpty().trim(),
                    sourcesNoteAr = fields["sourcesNoteAr"].orEmpty().trim(),
                    isAiVerifiedForVin = fields["isAiVerifiedForVin"]?.equals("true", ignoreCase = true) ?: true
                )
            }.getOrNull()
        }
    }
}

internal fun jsonEscape(value: String): String = buildString(value.length + 8) {
    for (ch in value) {
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(ch)
        }
    }
}

internal fun parseFlatJsonFields(rawJson: String): Map<String, String> {
    val result = LinkedHashMap<String, String>()
    val regex = Regex(
        "\"([^\"\\\\]+)\"\\s*:\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|(true|false|-?\\d+(?:\\.\\d+)?))"
    )
    for (match in regex.findAll(rawJson)) {
        val key = match.groupValues[1]
        val strVal = match.groupValues[2]
        val primitiveVal = match.groupValues[3]
        if (key !in result) {
            result[key] = if (primitiveVal.isNotEmpty()) {
                primitiveVal
            } else {
                unescapeJsonString(strVal)
            }
        }
    }
    return result
}

private fun unescapeJsonString(raw: String): String = buildString(raw.length) {
    var i = 0
    while (i < raw.length) {
        val c = raw[i]
        if (c == '\\' && i + 1 < raw.length) {
            when (val next = raw[i + 1]) {
                '"' -> { append('"'); i += 2 }
                '\\' -> { append('\\'); i += 2 }
                '/' -> { append('/'); i += 2 }
                'n' -> { append('\n'); i += 2 }
                'r' -> { append('\r'); i += 2 }
                't' -> { append('\t'); i += 2 }
                'u' -> {
                    if (i + 5 < raw.length) {
                        val hex = raw.substring(i + 2, i + 6)
                        hex.toIntOrNull(16)?.let { append(it.toChar()) }
                        i += 6
                    } else {
                        append(c); i++
                    }
                }
                else -> { append(next); i += 2 }
            }
        } else {
            append(c)
            i++
        }
    }
}

object VehicleVinDecoder {

    private val VALID_VIN_REGEX = Regex("^[A-HJ-NPR-Z0-9]{17}$")

    private val MODEL_YEAR_CODES: Map<Char, Int> = mapOf(
        'A' to 2010, 'B' to 2011, 'C' to 2012, 'D' to 2013, 'E' to 2014,
        'F' to 2015, 'G' to 2016, 'H' to 2017, 'J' to 2018, 'K' to 2019,
        'L' to 2020, 'M' to 2021, 'N' to 2022, 'P' to 2023, 'R' to 2024,
        'S' to 2025, 'T' to 2026, 'V' to 2027, 'W' to 2028, 'X' to 2029,
        'Y' to 2030, '1' to 2001, '2' to 2002, '3' to 2003, '4' to 2004,
        '5' to 2005, '6' to 2006, '7' to 2007, '8' to 2008, '9' to 2009
    )

    // WMI (first 3 chars) -> Pair(English Make, Arabic Make) covering Gulf, Chinese, Japanese, Korean, US & EU vehicles
    private val WMI_MAKE_MAP: Map<String, Pair<String, String>> = mapOf(
        // Great Wall / Haval / Tank
        "LGW" to ("Haval / Great Wall" to "هافال / جريت وول"),
        // Toyota & Lexus
        "JTE" to ("Toyota" to "تويوتا"),
        "JTD" to ("Toyota" to "تويوتا"),
        "JTM" to ("Toyota" to "تويوتا"),
        "JTN" to ("Toyota" to "تويوتا"),
        "JTK" to ("Toyota" to "تويوتا"),
        "JTL" to ("Toyota" to "تويوتا"),
        "JT2" to ("Toyota" to "تويوتا"),
        "JT3" to ("Toyota" to "تويوتا"),
        "4T1" to ("Toyota" to "تويوتا"),
        "4T3" to ("Toyota" to "تويوتا"),
        "5TD" to ("Toyota" to "تويوتا"),
        "5TF" to ("Toyota" to "تويوتا"),
        "2T1" to ("Toyota" to "تويوتا"),
        "MR0" to ("Toyota" to "تويوتا"),
        "MHF" to ("Toyota" to "تويوتا"),
        "NMT" to ("Toyota" to "تويوتا"),
        "JTH" to ("Lexus" to "لكزس"),
        "JTJ" to ("Lexus" to "لكزس"),
        "2T2" to ("Lexus" to "لكزس"),
        // Kia & Hyundai & Genesis
        "KNA" to ("Kia" to "كيا"),
        "KNB" to ("Kia" to "كيا"),
        "KNC" to ("Kia" to "كيا"),
        "KND" to ("Kia" to "كيا"),
        "KNE" to ("Kia" to "كيا"),
        "5XX" to ("Kia" to "كيا"),
        "5XY" to ("Kia" to "كيا"),
        "3KP" to ("Kia" to "كيا"),
        "U5Y" to ("Kia" to "كيا"),
        "KMH" to ("Hyundai" to "هيونداي"),
        "KM8" to ("Hyundai" to "هيونداي"),
        "KMF" to ("Hyundai" to "هيونداي"),
        "5NM" to ("Hyundai" to "هيونداي"),
        "5NP" to ("Hyundai" to "هيونداي"),
        "MAL" to ("Hyundai" to "هيونداي"),
        "TMA" to ("Hyundai" to "هيونداي"),
        "KMT" to ("Genesis" to "جينيسيس"),
        // Jeep / Dodge / RAM / Chrysler
        "1C4" to ("Jeep" to "جيب"),
        "1J4" to ("Jeep" to "جيب"),
        "1J8" to ("Jeep" to "جيب"),
        "ZAC" to ("Jeep" to "جيب"),
        "1C3" to ("Chrysler / Dodge" to "كرايسلر / دودج"),
        "2C3" to ("Dodge / Chrysler" to "دودج / كرايسلر"),
        "1C6" to ("RAM" to "رام"),
        "3C6" to ("RAM" to "رام"),
        "2B3" to ("Dodge" to "دودج"),
        "3C4" to ("Dodge" to "دودج"),
        // Ford / Lincoln
        "1FA" to ("Ford" to "فورد"),
        "1FB" to ("Ford" to "فورد"),
        "1FM" to ("Ford" to "فورد"),
        "1FT" to ("Ford" to "فورد"),
        "2FM" to ("Ford" to "فورد"),
        "3FA" to ("Ford" to "فورد"),
        "MAJ" to ("Ford" to "فورد"),
        "WF0" to ("Ford" to "فورد"),
        "5LM" to ("Lincoln" to "لينكون"),
        // GM (Chevrolet, GMC, Cadillac)
        "1G1" to ("Chevrolet" to "شيفروليه"),
        "1GC" to ("Chevrolet" to "شيفروليه"),
        "1GN" to ("Chevrolet" to "شيفروليه"),
        "2G1" to ("Chevrolet" to "شيفروليه"),
        "3GN" to ("Chevrolet" to "شيفروليه"),
        "3GC" to ("Chevrolet" to "شيفروليه"),
        "KL1" to ("Chevrolet" to "شيفروليه"),
        "1GT" to ("GMC" to "جي إم سي"),
        "1GK" to ("GMC" to "جي إم سي"),
        "3GT" to ("GMC" to "جي إم سي"),
        "1G6" to ("Cadillac" to "كاديلاك"),
        "1GY" to ("Cadillac" to "كاديلاك"),
        // Nissan / Infiniti
        "JN1" to ("Nissan" to "نيسان"),
        "JN8" to ("Nissan" to "نيسان"),
        "JN6" to ("Nissan" to "نيسان"),
        "1N4" to ("Nissan" to "نيسان"),
        "1N6" to ("Nissan" to "نيسان"),
        "5N1" to ("Nissan" to "نيسان"),
        "3N1" to ("Nissan" to "نيسان"),
        "MNT" to ("Nissan" to "نيسان"),
        "JNK" to ("Infiniti" to "إنفينيتي"),
        "JNR" to ("Infiniti" to "إنفينيتي"),
        // Honda / Mazda / Mitsubishi / Subaru / Suzuki / Isuzu
        "JHM" to ("Honda" to "هوندا"),
        "1HG" to ("Honda" to "هوندا"),
        "2HG" to ("Honda" to "هوندا"),
        "5J6" to ("Honda" to "هوندا"),
        "MRH" to ("Honda" to "هوندا"),
        "JM1" to ("Mazda" to "مازدا"),
        "JM3" to ("Mazda" to "مازدا"),
        "JM7" to ("Mazda" to "مازدا"),
        "JA3" to ("Mitsubishi" to "ميتسوبيشي"),
        "JA4" to ("Mitsubishi" to "ميتسوبيشي"),
        "JMB" to ("Mitsubishi" to "ميتسوبيشي"),
        "MMB" to ("Mitsubishi" to "ميتسوبيشي"),
        "JF1" to ("Subaru" to "سوبارو"),
        "JF2" to ("Subaru" to "سوبارو"),
        "JS2" to ("Suzuki" to "سوزوكي"),
        "JS3" to ("Suzuki" to "سوزوكي"),
        "MA3" to ("Suzuki" to "سوزوكي"),
        "JAA" to ("Isuzu" to "إيسوزو"),
        "MP1" to ("Isuzu" to "إيسوزو"),
        // Popular Chinese Brands in Saudi / GCC
        "LS4" to ("Changan" to "شانجان"),
        "LS5" to ("Changan" to "شانجان"),
        "LS6" to ("Changan" to "شانجان"),
        "LB3" to ("Geely" to "جيلي"),
        "L6T" to ("Geely" to "جيلي"),
        "LVV" to ("Chery / Jetour" to "شيري / جيتور"),
        "LNN" to ("Chery / Jetour" to "شيري / جيتور"),
        "HJ4" to ("Jetour" to "جيتور"),
        "LSJ" to ("MG" to "إم جي"),
        "LGX" to ("BYD" to "بي واي دي"),
        "LC0" to ("BYD" to "بي واي دي"),
        "LVR" to ("GAC" to "جي إيه سي"),
        "LMG" to ("GAC" to "جي إيه سي"),
        "LFV" to ("FAW / Hongqi" to "هونشي / فاو"),
        "LNB" to ("BAIC" to "بايك"),
        "LJ1" to ("JAC" to "جاك"),
        // European Luxury & Mainstream
        "WDB" to ("Mercedes-Benz" to "مرسيدس بنز"),
        "WDD" to ("Mercedes-Benz" to "مرسيدس بنز"),
        "WDC" to ("Mercedes-Benz" to "مرسيدس بنز"),
        "W1K" to ("Mercedes-Benz" to "مرسيدس بنز"),
        "W1N" to ("Mercedes-Benz" to "مرسيدس بنز"),
        "4JG" to ("Mercedes-Benz" to "مرسيدس بنز"),
        "WBA" to ("BMW" to "بي إم دبليو"),
        "WBS" to ("BMW" to "بي إم دبليو"),
        "5UX" to ("BMW" to "بي إم دبليو"),
        "WAU" to ("Audi" to "أودي"),
        "WA1" to ("Audi" to "أودي"),
        "WP0" to ("Porsche" to "بورش"),
        "WP1" to ("Porsche" to "بورش"),
        "WVW" to ("Volkswagen" to "فولكس واجن"),
        "WV1" to ("Volkswagen" to "فولكس واجن"),
        "SAL" to ("Land Rover" to "لاند روفر"),
        "YV1" to ("Volvo" to "فولفو"),
        "VF1" to ("Renault" to "رينو"),
        "VF3" to ("Peugeot" to "بيجو"),
        "5YJ" to ("Tesla" to "تسلا"),
        "7SA" to ("Tesla" to "تسلا")
    )

    private val MAKE_AR_BY_EN: Map<String, String> = mapOf(
        "toyota" to "تويوتا",
        "lexus" to "لكزس",
        "haval" to "هافال",
        "great wall" to "هافال / جريت وول",
        "kia" to "كيا",
        "hyundai" to "هيونداي",
        "genesis" to "جينيسيس",
        "jeep" to "جيب",
        "dodge" to "دودج",
        "ram" to "رام",
        "chrysler" to "كرايسلر",
        "ford" to "فورد",
        "lincoln" to "لينكون",
        "chevrolet" to "شيفروليه",
        "gmc" to "جي إم سي",
        "cadillac" to "كاديلاك",
        "nissan" to "نيسان",
        "infiniti" to "إنفينيتي",
        "honda" to "هوندا",
        "mazda" to "مازدا",
        "mitsubishi" to "ميتسوبيشي",
        "subaru" to "سوبارو",
        "suzuki" to "سوزوكي",
        "isuzu" to "إيسوزو",
        "changan" to "شانجان",
        "geely" to "جيلي",
        "chery" to "شيري",
        "jetour" to "جيتور",
        "mg" to "إم جي",
        "byd" to "بي واي دي",
        "gac" to "جي إيه سي",
        "mercedes-benz" to "مرسيدس بنز",
        "bmw" to "بي إم دبليو",
        "audi" to "أودي",
        "porsche" to "بورش",
        "volkswagen" to "فولكس واجن",
        "land rover" to "لاند روفر",
        "volvo" to "فولفو",
        "renault" to "رينو",
        "peugeot" to "بيجو",
        "tesla" to "تسلا"
    )

    fun normalizeVin(raw: String): String =
        raw.uppercase(Locale.US)
            .replace(Regex("[\\s\\-_]+"), "")
            .take(17)

    fun isValidVinFormat(raw: String): Boolean {
        val norm = normalizeVin(raw)
        return VALID_VIN_REGEX.matches(norm)
    }

    fun decodeCountryAr(firstChar: Char): String = when (firstChar) {
        '1', '4', '5', '7' -> "الولايات المتحدة"
        '2' -> "كندا"
        '3' -> "المكسيك"
        'J' -> "اليابان"
        'K' -> "كوريا الجنوبية"
        'L' -> "الصين"
        'M' -> "تايلاند / الهند"
        'N' -> "تركيا"
        'S' -> "بريطانيا"
        'T' -> "أوروبا الوسطى"
        'U' -> "أوروبا"
        'V' -> "فرنسا / إسبانيا"
        'W' -> "ألمانيا"
        'Y' -> "السويد"
        'Z' -> "إيطاليا"
        '6' -> "أستراليا"
        '8', '9' -> "أمريكا الجنوبية"
        else -> "تصنيع عالمي"
    }

    fun decodeModelYear(vin17: String): String {
        if (vin17.length < 10) return ""
        val yearChar = vin17[9]
        val baseYear = MODEL_YEAR_CODES[yearChar] ?: return ""
        // ISO 3779 rule: if 7th char is a letter, 10th-char cycle is 2010–2039; digits still map cleanly
        return baseYear.toString()
    }

    fun decodeOffline(rawVin: String): VinDecodeResult {
        val norm = normalizeVin(rawVin)
        if (norm.length != 17) {
            return VinDecodeResult(
                normalizedVin = norm,
                isValidFormat = false,
                errorAr = "رقم الشاصي يجب أن يتكون من 17 خانة (حروف إنجليزية وأرقام فقط)."
            )
        }
        if (norm.any { it == 'I' || it == 'O' || it == 'Q' }) {
            return VinDecodeResult(
                normalizedVin = norm,
                isValidFormat = false,
                errorAr = "رقم الشاصي القياسي لا يحتوي على الحروف I أو O أو Q (استخدم الرقم 1 أو 0)."
            )
        }
        if (!VALID_VIN_REGEX.matches(norm)) {
            return VinDecodeResult(
                normalizedVin = norm,
                isValidFormat = false,
                errorAr = "صيغة رقم الشاصي غير صحيحة. تأكد من إدخال حروف إنجليزية وأرقام فقط."
            )
        }

        val wmi = norm.substring(0, 3)
        val makePair = WMI_MAKE_MAP[wmi]
        val makeEn = makePair?.first.orEmpty()
        val makeAr = makePair?.second.orEmpty()
        val year = decodeModelYear(norm)
        val countryAr = decodeCountryAr(norm[0])
        val (matchedBrand, matchedModel) = matchBuiltInVehicle(makeEn, "")

        return VinDecodeResult(
            normalizedVin = norm,
            isValidFormat = true,
            makeEn = makeEn,
            makeAr = makeAr,
            model = "",
            modelYear = year,
            countryAr = countryAr,
            isModelConfirmedByRegistry = false,
            sourceLabelAr = "معيار ISO 3779 العالمي",
            matchedBuiltInBrandId = matchedBrand,
            matchedBuiltInModelId = matchedModel
        )
    }

    /**
     * Decodes a 17-character VIN using ISO 3779 locally + NHTSA vPIC official registry online.
     * Always runs off the main thread with a strict timeout so the cockpit UI never freezes.
     */
    suspend fun decodeWithRegistry(rawVin: String): VinDecodeResult = withContext(Dispatchers.IO) {
        val offline = decodeOffline(rawVin)
        if (!offline.isValidFormat) return@withContext offline

        try {
            val url = URL(
                "https://vpic.nhtsa.dot.gov/api/vehicles/DecodeVinValuesExtended/${offline.normalizedVin}?format=json"
            )
            if (!url.protocol.equals("https", ignoreCase = true)) {
                return@withContext offline
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = NHTSA_TIMEOUT_MS
                readTimeout = NHTSA_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "SmartCockpitVINDecoder/1.0")
            }
            val responseText = try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { stream ->
                        BoundedHttpReader.readBoundedUtf8(
                            stream,
                            BoundedHttpReader.VIN_DECODER_MAX_BYTES
                        )
                    }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }

            if (responseText.isNullOrBlank()) {
                return@withContext offline
            }

            mergeNhtsaResponse(offline, responseText)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(
                TAG,
                "Online NHTSA VIN lookup unavailable (${LogSanitizer.safeThrowableSummary(e)}); returning ISO 3779 result"
            )
            offline
        }
    }

    internal fun mergeNhtsaResponse(offline: VinDecodeResult, rawJson: String): VinDecodeResult {
        return runCatching {
            val fields = parseFlatJsonFields(rawJson)
            if (fields.isEmpty()) return offline

            fun cleanField(key: String): String {
                val value = fields[key].orEmpty().trim()
                return if (value.isBlank() || value.equals("null", true) || value.equals("Not Applicable", true)) {
                    ""
                } else {
                    value
                }
            }

            val apiMakeRaw = cleanField("Make")
            val apiModel = cleanField("Model")
            val apiYear = cleanField("ModelYear")
            val dispL = cleanField("DisplacementL")
            val cylinders = cleanField("EngineCylinders")
            val turbo = cleanField("Turbo")
            val fuelType = cleanField("FuelTypePrimary")
            val driveType = cleanField("DriveType")

            val finalMakeEn = when {
                apiMakeRaw.isNotBlank() -> formatProperCase(apiMakeRaw)
                else -> offline.makeEn
            }
            val finalMakeAr = MAKE_AR_BY_EN[finalMakeEn.lowercase(Locale.US)]
                ?: offline.makeAr.ifBlank { finalMakeEn }
            val finalYear = apiYear.ifBlank { offline.modelYear }

            val engineParts = buildList {
                if (dispL.isNotBlank()) {
                    val num = dispL.toDoubleOrNull()
                    if (num != null && num > 0.4) {
                        add(String.format(Locale.US, "%.1fL", num))
                    }
                }
                if (cylinders.isNotBlank()) {
                    add("${cylinders} سلندر")
                }
                if (turbo.equals("Yes", ignoreCase = true)) {
                    add("تيربو")
                }
            }
            val engineSummary = engineParts.joinToString(" • ")
            val isConfirmed = apiModel.isNotBlank() && finalMakeEn.isNotBlank()
            val (matchedBrand, matchedModel) = matchBuiltInVehicle(finalMakeEn, apiModel)

            offline.copy(
                makeEn = finalMakeEn,
                makeAr = finalMakeAr,
                model = apiModel,
                modelYear = finalYear,
                engineSummary = engineSummary,
                driveType = driveType,
                fuelType = fuelType,
                isModelConfirmedByRegistry = isConfirmed,
                sourceLabelAr = if (isConfirmed) {
                    "سجل NHTSA الرسمي + ISO 3779"
                } else {
                    "معيار ISO 3779 العالمي (يرجى تأكيد اسم الموديل)"
                },
                matchedBuiltInBrandId = matchedBrand,
                matchedBuiltInModelId = matchedModel
            )
        }.getOrDefault(offline)
    }

    internal fun matchBuiltInVehicle(makeEn: String, model: String): Pair<String?, String?> {
        val m = makeEn.lowercase(Locale.US)
        val mod = model.lowercase(Locale.US)
        return when {
            m.contains("haval") || m.contains("great wall") ->
                "haval" to if (mod.isBlank() || mod.contains("h9")) "haval_h9_2022" else null
            m.contains("toyota") ->
                "toyota" to if (mod.contains("prado") || mod.contains("land cruiser prado")) "toyota_prado_2022" else null
            m.contains("kia") ->
                "kia" to if (mod.contains("optima") || mod.contains("k5")) "kia_optima_2015" else null
            m.contains("jeep") ->
                "jeep" to if (mod.contains("cherokee") && !mod.contains("grand")) "jeep_cherokee_2016" else null
            else -> null to null
        }
    }

    private fun formatProperCase(raw: String): String {
        val upper = raw.uppercase(Locale.US)
        if (upper in setOf("GMC", "BMW", "BYD", "GAC", "MG", "RAM", "JAC", "BAIC")) return upper
        return raw.lowercase(Locale.US)
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch -> ch.titlecase(Locale.US) }
            }
    }

    /**
     * Returns verified multi-source baseline reference specs for the active vehicle when an
     * AI-fetched VIN specs report is not yet cached. Never guesses unverified exact PSI without
     * reminding the driver to cross-check the driver door-jamb placard.
     */
    fun fallbackReferenceSpecs(
        vehicleDisplayName: String,
        vehicleModelId: String,
        vinMake: String = "",
        vinModel: String = "",
        vinYear: String = ""
    ): VehicleReferenceSpecs {
        val combined = "$vehicleDisplayName $vehicleModelId $vinMake $vinModel".lowercase(Locale.US)
        val title = listOf(vinMake, vinModel, vinYear)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { vehicleDisplayName.ifBlank { "سيارتك" } }

        return when {
            combined.contains("h9") || combined.contains("haval") -> VehicleReferenceSpecs(
                vehicleTitleAr = title,
                normalEngineTempAr = "88°C – 98°C طبيعي (التنبيه فوق 105°C)",
                normalGearboxTempAr = "70°C – 95°C لقير ZF 8HP (الحد الآمن 105°C)",
                recommendedTirePsiAr = "33 – 36 PSI بارداً (تحقق من ملصق باب السائق حسب مقاس الجنط 17/18)",
                engineOilSpecAr = "5W-30 تخليقي بالكامل (API SP / ACEA C3) كل 7,000 – 10,000 كم",
                gearboxOilSpecAr = "زيت ZF Lifeguard 8 الأصلي كل 60,000 كم (مع الفلتر)",
                coolantAndBatteryAr = "سائل تبريد OAT أصلي • البطارية: 12.4–12.7V متوقفة / 13.8–14.5V شغّالة",
                commonIssuesSummaryAr = "راقب حرارة التيربو وترك المحرك 45 ثانية قبل الإطفاء، نظّف مبرد التيربو والرديتر بعد البر، وتفقد مجاري فتحة السقف وحساسات الرادار.",
                sourcesNoteAr = "مراجع كتيب المالك هافال H9 ومواصفات قير ZF 8HP — تأكد دائماً من ملصق باب السائق لضغط الإطارات.",
                isAiVerifiedForVin = false
            )

            combined.contains("prado") || combined.contains("برادو") -> VehicleReferenceSpecs(
                vehicleTitleAr = title,
                normalEngineTempAr = "85°C – 95°C طبيعي (التنبيه فوق 103°C)",
                normalGearboxTempAr = "70°C – 92°C طبيعي (أقصى آمن في البر 108°C)",
                recommendedTirePsiAr = "32 – 35 PSI بارداً (راجع ملصق باب السائق لوزن الحمولة ومقاس 17/18)",
                engineOilSpecAr = "5W-30 أو 0W-20 تخليقي بالكامل (API SP) كل 8,000 – 10,000 كم",
                gearboxOilSpecAr = "Toyota ATF WS الأصلي كل 50,000 – 60,000 كم + زيوت الدبل والدفرنس كل 40,000 كم",
                coolantAndBatteryAr = "تويوتا Super Long Life الوردي • البطارية: 12.4–12.7V متوقفة / 13.8–14.4V شغّالة",
                commonIssuesSummaryAr = "تشغيل الدبل (4L) دقائق شهرياً يمنع جمود الأكتويتر، وفحص طرمبة الماء وليّات التبريد وفلتر البنزين يحافظ على اعتمادية المحرك.",
                sourcesNoteAr = "مراجع كتيب مالك تويوتا برادو ومعايير الصيانة الخليجية — تأكد من ملصق باب السائق.",
                isAiVerifiedForVin = false
            )

            combined.contains("optima") || combined.contains("k5") || combined.contains("أوبتيما") -> VehicleReferenceSpecs(
                vehicleTitleAr = title,
                normalEngineTempAr = "88°C – 98°C طبيعي (التنبيه فوق 105°C)",
                normalGearboxTempAr = "70°C – 95°C طبيعي (التنبيه فوق 108°C)",
                recommendedTirePsiAr = "34 – 35 PSI بارداً (تأكد من ملصق باب السائق لجنط 16/17/18)",
                engineOilSpecAr = "5W-30 تخليقي بالكامل (API SP / ILSAC GF-6) كل 5,000 – 7,000 كم لمحركات GDI",
                gearboxOilSpecAr = "Hyundai/Kia ATF SP-IV الأصلي كل 50,000 – 60,000 كم",
                coolantAndBatteryAr = "سائل تبريد كيا الأصلي (خالي من السيليكات) • البطارية: 12.4–12.7V / 13.8–14.5V شغّالة",
                commonIssuesSummaryAr = "عاير مستوى زيت محرك GDI كل 2,000 كم، نظّف البوابة والبخاخات دورياً، وشحّم مجاري السقف البانورامي كل 6 شهور.",
                sourcesNoteAr = "مراجع كتيب مالك كيا أوبتيما وتوصيات صيانة محركات GDI — راجع ملصق باب السائق.",
                isAiVerifiedForVin = false
            )

            combined.contains("cherokee") || combined.contains("شيروكي") -> VehicleReferenceSpecs(
                vehicleTitleAr = title,
                normalEngineTempAr = "90°C – 104°C طبيعي لنظام التبريد المضغوط (التنبيه فوق 110°C)",
                normalGearboxTempAr = "72°C – 96°C لقير ZF 9HP (التنبيه فوق 110°C)",
                recommendedTirePsiAr = "35 – 36 PSI بارداً (تأكد من ملصق باب السائق حسب فئة Sport/Latitude/Trailhawk)",
                engineOilSpecAr = "0W-20 (لمحرك 2.4L) أو 5W-20 (لمحرك 3.2L V6) تخليقي MS-6395 كل 7,000 – 8,000 كم",
                gearboxOilSpecAr = "Mopar 8&9 Speed ATF الأصلي كل 60,000 كم + فحص زيت وحدة PTU الخلفية",
                coolantAndBatteryAr = "Mopar OAT البنفسجي (يُمنع خلطه بغيره) • البطارية: 12.5–12.7V / 13.8–14.6V شغّالة",
                commonIssuesSummaryAr = "عاير زيت المحرك بانتظام وتفقد كرسي ومبرد الزيت والترموستات، وتحديث برمجة قير 9 سرعات (TCM) يعالج أي نتعة.",
                sourcesNoteAr = "مراجع كتيب مالك جيب شيروكي KL ومواصفات Mopar — تأكد من ملصق باب السائق.",
                isAiVerifiedForVin = false
            )

            else -> VehicleReferenceSpecs(
                vehicleTitleAr = title,
                normalEngineTempAr = "85°C – 100°C طبيعي لأغلب السيارات (التنبيه فوق 105°C)",
                normalGearboxTempAr = "70°C – 95°C طبيعي أثناء القيادة (التنبيه فوق 108°C)",
                recommendedTirePsiAr = "32 – 36 PSI بارداً (اضبط الضغط بدقة حسب ملصق باب السائق)",
                engineOilSpecAr = "زيت تخليقي بالكامل مطابق لزوجة غطاء المحرك/الكتيب كل 7,000 – 10,000 كم",
                gearboxOilSpecAr = "زيت القير الأصلي المعتمد من الوكيل كل 50,000 – 60,000 كم",
                coolantAndBatteryAr = "ماء رديتر أصلي مخلوط 50/50 • البطارية: 12.4–12.7V متوقفة / 13.8–14.5V شغّالة",
                commonIssuesSummaryAr = "أدخل رقم الشاصي (VIN) واضغط تحديث المواصفات بالإنترنت لجلب بطاقة مواصفات دقيقة ومخصصة بالكامل لسيارتك.",
                sourcesNoteAr = "نطاق قياسي عام — يتحدث تلقائياً لمواصفات سيارتك الدقيقة بعد تأكيد رقم الشاصي والاتصال بالإنترنت.",
                isAiVerifiedForVin = false
            )
        }
    }
}
