package com.example.data.telemetry

import java.net.URLDecoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// =====================================================================
// 1) Haval H9 2022 4x4 Terrain & Diff-Lock Field Advisor
// =====================================================================

enum class HavalTerrainId(val id: String, val titleAr: String, val badgeAr: String) {
    SOFT_SAND("soft_sand", "رمل ناعم وتطعيس", "SAND / 4H"),
    DEEP_SAND("deep_sand", "رباضة ورمل هيّال", "4L + دفلوك"),
    STUCK_RECOVERY("stuck_recovery", "فك التغريز الآمن", "خطة إنقاذ"),
    MUD_SABKHA("mud_sabkha", "طين وسبخة", "MUD / 4L"),
    ROCKS_VALLEY("rocks_valley", "صخور وشعبان", "4L تحكم"),
    STEEP_DESCENT("steep_descent", "منحدر ونزول حاد", "4L + HDC")
}

data class HavalTerrainAdvice(
    val terrain: HavalTerrainId,
    val driveModeAr: String,
    val espSettingAr: String,
    val diffLockAr: String,
    val tirePsiAr: String,
    val gearboxTipAr: String,
    val maxSpeedAr: String,
    val stepsAr: List<String>,
    val warningAr: String
)

object HavalH9TerrainAdvisor {
    val profiles: List<HavalTerrainAdvice> = listOf(
        HavalTerrainAdvice(
            terrain = HavalTerrainId.SOFT_SAND,
            driveModeAr = "وضع الرمل (SAND) — أو دبل ثقيل 4L للطعوس العالية",
            espSettingAr = "افصل مانع الانزلاق (ESP OFF) بضغطة مطولة 4 ثوانٍ",
            diffLockAr = "الدفلوك مغلق للقيادة السريعة؛ الخلفي فقط إذا بطأت بالصعود (< 20 كم/س)",
            tirePsiAr = "15 – 18 PSI (الأربع كفرات متساوية)",
            gearboxTipAr = "استخدم التبديل اليدوي (M2 / M3) في قير ZF للحفاظ على العزم",
            maxSpeedAr = "حتى 60 كم/س بالرمل المفتوح",
            stepsAr = listOf(
                "نسّم الكفرات الأربع إلى 15–18 PSI قبل دخول الرمل وليس بعد التغريز.",
                "فعّل وضع الرمل (SAND) وافصل ESP لتجنب كتم عزم التيربو.",
                "حافظ على سلاسة الدعس وتجنب اللف الحاد المفاجئ حتى لا ينفصخ الكفر.",
                "راقب حرارة قير ZF أعلى الشاشة؛ إذا وصلت 100°C خذ استراحة تبريد على N."
            ),
            warningAr = "لا تقُد بسرعة فوق 60 كم/س والكفرات منسّمة حتى لا يسخن جدار الكفر."
        ),
        HavalTerrainAdvice(
            terrain = HavalTerrainId.DEEP_SAND,
            driveModeAr = "دبل ثقيل 4L (توقّف تماماً وحوّل القير على N ثم شغّل 4L)",
            espSettingAr = "مفصول تلقائياً مع 4L — تأكد من ظهور لمبة ESP OFF",
            diffLockAr = "شغّل الدفلوك الخلفي أولاً؛ الأمامي فقط والدركسون مستقيم 100%",
            tirePsiAr = "12 – 15 PSI (نزول إضافي للرباضة الشديدة)",
            gearboxTipAr = "قير ZF يدوي (M2 / M3) — دعس ثابت بدون تقطيع",
            maxSpeedAr = "أقل من 35 كم/س مع 4L (وأقل من 15 كم/س مع الدفلوك الأمامي)",
            stepsAr = listOf(
                "اقرأ الأرض أمامك وتجنب الرمل الداكن الناعم المفكك (الرباضة).",
                "إذا حسيت السيارة تثقل، خفف الدعس ولا تحفر مكانك — أرجع على نفس أثرك.",
                "مع تشغيل الدفلوك الأمامي، ممنوع لف الدركسون بقوة حتى لا ينكسر العكس."
            ),
            warningAr = "افصل الدفلوك الأمامي والخلفي فور تجاوز المنطقة الصعبة."
        ),
        HavalTerrainAdvice(
            terrain = HavalTerrainId.STUCK_RECOVERY,
            driveModeAr = "4L + الدفلوك الخلفي (مع قير N أثناء التفعيل)",
            espSettingAr = "ESP مفصول بالكامل",
            diffLockAr = "الدفلوك الخلفي أساسي؛ أضف الأمامي فقط إذا الدركسون مستقيم تماماً",
            tirePsiAr = "12 – 14 PSI مؤقتاً للخروج ثم ارفعه لاحقاً",
            gearboxTipAr = "تبديل هادئ بين D و R (توقف تام قبل التبديل لحماية قير ZF)",
            maxSpeedAr = "خروج بطيء ومتدرج (< 10 كم/س)",
            stepsAr = listOf(
                "توقف عن الدعس فوراً! الدعس المستمر يدفن بطن السيارة ويعلّق الشاصي.",
                "نزّل ضغط الكفرات إلى 12–14 PSI، وأزِح الرمل من أمام الكفرات وتحت الدفرنس.",
                "ضع صاجات التغريز أو فرشة/أغصان تحت الكفرات الدافعة إن وجدت.",
                "حوّل القير لـ N ثم فعّل 4L + الدفلوك الخلفي، وتقدم ببطء وثبات للخارج.",
                "فور الخروج لأرض صلبة، افصل الدفلوك ثم ارجع لوضع القيادة الطبيعي."
            ),
            warningAr = "ممنوع التبديل السريع بين D و R والسيارة تتحرك — قد يضر كلتشات قير ZF."
        ),
        HavalTerrainAdvice(
            terrain = HavalTerrainId.MUD_SABKHA,
            driveModeAr = "وضع الطين (MUD) — أو 4L إذا الطين عميق",
            espSettingAr = "افصل ESP للسماح للكفرات بتفريغ الطين من النقشة",
            diffLockAr = "الدفلوك الخلفي عند انزلاق أحد الكفرات (< 25 كم/س)",
            tirePsiAr = "20 – 24 PSI (لا تنسم بقوة في السبخة الزلقة)",
            gearboxTipAr = "دعس متوازن ومستمر وتجنب التوقف وسط الطين",
            maxSpeedAr = "20 – 40 كم/س بحذر",
            stepsAr = listOf(
                "افحص عمق السبخة أو الطين على قدميك قبل الدخول — السبخة غدّارة تحت القشرة.",
                "امشِ على أثر واضح وتجنب الفرامل المفاجئة لأن السيارة قد تزحف جانبياً.",
                "بعد الخروج من السبخة، اغسل بطن السيارة والرديتر بالماء العذب لإزالة الأملاح."
            ),
            warningAr = "السبخة المالحة تسبب صدأ سريع — لا تترك الطين المالح على الشاصي والرديتر."
        ),
        HavalTerrainAdvice(
            terrain = HavalTerrainId.ROCKS_VALLEY,
            driveModeAr = "دبل ثقيل 4L (لأقصى تحكم وفرملة محرك)",
            espSettingAr = "اترك نظام التحكم بالجر نشطاً ليساعد عند ارتفاع كفر عن الأرض",
            diffLockAr = "الدفلوك الخلفي عند تعليق كفر بالهواء فقط",
            tirePsiAr = "24 – 28 PSI (يحمي الجدار الجانبي من الشقوق الحادة)",
            gearboxTipAr = "يدوي M1 أو M2 للزحف البطيء بدون تسخين الفرامل",
            maxSpeedAr = "5 – 15 كم/س",
            stepsAr = listOf(
                "امشِ بالكفر فوق الصخرة نفسها وليس بين الصخور حتى لا تضرب البطن والدفرنس.",
                "استعن بمراقب خارجي (خويّك) عند الصخور المرتفعة والزوايا العمياء.",
                "لا تضع أصابع الإبهام داخل طارة الدركسون لأن الصخور قد ترد الطارة فجأة."
            ),
            warningAr = "لا تنسم الكفرات تحت 22 PSI في المناطق الصخرية الحادة لتجنب شق الجنب."
        ),
        HavalTerrainAdvice(
            terrain = HavalTerrainId.STEEP_DESCENT,
            driveModeAr = "4L + تفعيل زر مساعد النزول (HDC)",
            espSettingAr = "مشغّل (يساعد في توازن الكبح)",
            diffLockAr = "مفصول تماماً للحفاظ على استجابة التوجيه",
            tirePsiAr = "حسب السطح (16–18 للرملي / 26 للصخري)",
            gearboxTipAr = "يدوي M1 أو M2 لفرملة المحرك — ارفع رجلك عن الفرامل ودع HDC يعمل",
            maxSpeedAr = "5 – 12 كم/س",
            stepsAr = listOf(
                "انزل بشكل مستقيم تماماً عمودي على الميلان — النزول المائل يعرضك للانقلاب!",
                "راقب مقياس الميلان الجانبي؛ إذا اقترب من 25° وجّه مقدمة السيارة لأسفل المنحدر.",
                "إذا بدأت الخلفية تزحف، لمسة بنزين خفيفة جداً تستقيم بها السيارة أكثر من الفرامل."
            ),
            warningAr = "ممنوع الضغط المفاجئ والقوي على الفرامل وسط منحدر رملي أو حصوي حاد."
        )
    )

    fun adviceFor(id: HavalTerrainId): HavalTerrainAdvice =
        profiles.firstOrNull { it.terrain == id } ?: profiles.first()
}

// =====================================================================
// 2) Offline Coordinate & Google Maps URL Parser (Friend's Location)
// =====================================================================

data class ParsedOffRoadCoordinate(
    val latitude: Double,
    val longitude: Double,
    val sourceFormatAr: String
)

object OffRoadCoordinateParser {

    private val ARABIC_DIGITS_MAP = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '،' to ',', '٫' to '.', '−' to '-', '–' to '-'
    )

    private fun normalizeInput(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            sb.append(ARABIC_DIGITS_MAP[ch] ?: ch)
        }
        val normalized = sb.toString().trim()
        return runCatching {
            if (normalized.contains("%2C", ignoreCase = true) || normalized.contains("%20")) {
                URLDecoder.decode(normalized, "UTF-8")
            } else {
                normalized
            }
        }.getOrDefault(normalized)
    }

    private fun isValidCoord(lat: Double, lon: Double): Boolean {
        if (!lat.isFinite() || !lon.isFinite()) return false
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return false
        if (abs(lat) < 0.0001 && abs(lon) < 0.0001) return false
        return true
    }

    /**
     * Parses any common coordinate string offline:
     * - Google Maps URLs (?q=lat,lon, /@lat,lon, query=lat,lon, !3dlat!4dlon, geo:lat,lon)
     * - DMS format (24°42'49"N 46°40'31"E)
     * - Decimal degrees (24.7136, 46.6753 or 24.7136 46.6753 or Arabic numerals)
     */
    fun parse(rawInput: String): ParsedOffRoadCoordinate? {
        val text = normalizeInput(rawInput)
        if (text.isBlank() || text.length > 1000) return null

        // 1. Google Maps embedded !3d<lat>!4d<lon>
        val bangRegex = Regex("""!3d(-?\d{1,2}\.\d+)!4d(-?\d{1,3}\.\d+)""")
        bangRegex.find(text)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lon = m.groupValues[2].toDoubleOrNull()
            if (lat != null && lon != null && isValidCoord(lat, lon)) {
                return ParsedOffRoadCoordinate(lat, lon, "رابط خرائط جوجل")
            }
        }

        // 2. Google Maps query/center/at patterns: ?q=lat,lon | query=lat,lon | @lat,lon | ll=lat,lon | geo:lat,lon
        val urlPairRegex = Regex(
            """(?:[?&](?:q|query|ll|center)=|@|geo:)\s*(-?\d{1,2}(?:\.\d+)?)\s*,\s*(-?\d{1,3}(?:\.\d+)?)""",
            RegexOption.IGNORE_CASE
        )
        urlPairRegex.find(text)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lon = m.groupValues[2].toDoubleOrNull()
            if (lat != null && lon != null && isValidCoord(lat, lon)) {
                return ParsedOffRoadCoordinate(lat, lon, "رابط خرائط جوجل / Geo")
            }
        }

        // 3. DMS (Degrees Minutes Seconds): e.g. 24°42'49.2"N 46°40'31.0"E
        val dmsRegex = Regex(
            """(\d{1,2})\s*[°º]\s*(\d{1,2})\s*['′’]\s*(\d{1,2}(?:\.\d+)?)\s*["″”]?\s*([NSns])\s*[,;\s]+\s*(\d{1,3})\s*[°º]\s*(\d{1,2})\s*['′’]\s*(\d{1,2}(?:\.\d+)?)\s*["″”]?\s*([EWew])"""
        )
        dmsRegex.find(text)?.let { m ->
            val latD = m.groupValues[1].toDoubleOrNull() ?: return@let
            val latM = m.groupValues[2].toDoubleOrNull() ?: return@let
            val latS = m.groupValues[3].toDoubleOrNull() ?: return@let
            val latH = m.groupValues[4].uppercase(Locale.US)
            val lonD = m.groupValues[5].toDoubleOrNull() ?: return@let
            val lonM = m.groupValues[6].toDoubleOrNull() ?: return@let
            val lonS = m.groupValues[7].toDoubleOrNull() ?: return@let
            val lonH = m.groupValues[8].uppercase(Locale.US)
            if (latM < 60.0 && latS < 60.0 && lonM < 60.0 && lonS < 60.0) {
                var lat = latD + (latM / 60.0) + (latS / 3600.0)
                var lon = lonD + (lonM / 60.0) + (lonS / 3600.0)
                if (latH == "S") lat = -lat
                if (lonH == "W") lon = -lon
                if (isValidCoord(lat, lon)) {
                    return ParsedOffRoadCoordinate(lat, lon, "إحداثيات درجات (DMS)")
                }
            }
        }

        // 4. Plain decimal degrees (with optional N/S/E/W suffixes)
        val decimalPairRegex = Regex(
            """(-?\d{1,2}\.\d+)\s*°?\s*([NSns])?\s*[,;\s/]+\s*(-?\d{1,3}\.\d+)\s*°?\s*([EWew])?"""
        )
        decimalPairRegex.find(text)?.let { m ->
            var lat = m.groupValues[1].toDoubleOrNull() ?: return@let
            val latDir = m.groupValues[2].uppercase(Locale.US)
            var lon = m.groupValues[3].toDoubleOrNull() ?: return@let
            val lonDir = m.groupValues[4].uppercase(Locale.US)
            if (latDir == "S" && lat > 0) lat = -lat
            if (lonDir == "W" && lon > 0) lon = -lon
            if (isValidCoord(lat, lon)) {
                return ParsedOffRoadCoordinate(lat, lon, "إحداثيات عشرية GPS")
            }
        }

        return null
    }
}

// =====================================================================
// 3) Offline QR Payload & Emergency SOS / Recovery Message Formatter
// =====================================================================

enum class OffRoadSosSituation(val id: String, val labelAr: String, val isEmergency: Boolean) {
    SHARE_LOCATION("share_camp", "مشاركة موقع كشتة", false),
    STUCK_SAND("stuck_sand", "غراز بالرمل", true),
    FLAT_TIRE("flat_tire", "بنشر / كفر", true),
    BATTERY_FAULT("battery_fault", "بطارية / عطل", true),
    FUEL_LOW("fuel_low", "انقطاع بنزين", true)
}

object OffRoadSosFormatter {

    fun buildGoogleMapsUrl(lat: Double, lon: Double): String =
        String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lon)

    fun buildShareMessageAr(
        vehicleName: String,
        locationTitleAr: String,
        lat: Double,
        lon: Double,
        altitudeMeters: Double?,
        situation: OffRoadSosSituation,
        nearestCampSummaryAr: String? = null
    ): String {
        val dms = OffRoadNavigationMath.formatCoordinatesDms(lat, lon)
        val dec = String.format(Locale.US, "%.6f, %.6f", lat, lon)
        val url = buildGoogleMapsUrl(lat, lon)
        val altLine = altitudeMeters?.takeIf { it.isFinite() }?.let { "الارتفاع: ${it.roundToInt()} م\n" }.orEmpty()
        val campLine = nearestCampSummaryAr?.takeIf { it.isNotBlank() }?.let { "أقرب نقطة محفوظة: $it\n" }.orEmpty()
        val header = if (situation.isEmergency) {
            "🚨 نداء فزعة / طوارئ بر — ${situation.labelAr}"
        } else {
            "📍 مشاركة موقع ($locationTitleAr)"
        }
        return buildString {
            appendLine(header)
            appendLine("السيارة: ${vehicleName.ifBlank { "هافال H9 2022" }}")
            appendLine("الموقع: $locationTitleAr")
            appendLine("إحداثيات GPS: $dec")
            appendLine("إحداثيات DMS: $dms")
            if (altLine.isNotEmpty()) append(altLine)
            if (campLine.isNotEmpty()) append(campLine)
            append("خرائط جوجل: $url")
        }.trim()
    }
}

// =====================================================================
// 5) Point of No Return — Desert Fuel Guard Calculator & GPS Tracker
// =====================================================================

enum class OffRoadFuelInputMode(val id: String, val labelAr: String) {
    DASHBOARD_RANGE_KM("dashboard_km", "مدى الطبلون (كم)"),
    REMAINING_LITERS("remaining_liters", "المتبقي (لتر)"),
    TANK_PERCENT("tank_percent", "نسبة التانكي (%)");

    companion object {
        fun fromId(id: String): OffRoadFuelInputMode =
            entries.firstOrNull { it.id == id } ?: DASHBOARD_RANGE_KM
    }
}

enum class SandFuelMultiplier(val id: String, val labelAr: String, val factor: Float) {
    LIGHT_SAND("light", "بر مفتوح (×1.5)", 1.5f),
    HEAVY_SAND("heavy", "رمل وتطعيس (×1.8)", 1.8f),
    EXTREME_4L("extreme", "دبل ثقيل 4L (×2.2)", 2.2f);

    companion object {
        fun fromId(id: String): SandFuelMultiplier =
            entries.firstOrNull { it.id == id } ?: HEAVY_SAND
    }
}

enum class FuelGuardStatus(val titleAr: String) {
    SAFE("الوقود آمن — يمكنك التعمق"),
    APPROACHING_LIMIT("اقتربت من نقطة اللاعودة — راقب البنزين"),
    TURN_BACK_NOW("وصلت نقطة اللاعودة! ارجع للإسفلت الآن")
}

data class OffRoadFuelGuardReport(
    val inputMode: OffRoadFuelInputMode,
    val isObdLiveFuel: Boolean,
    val fuelPercent: Int,
    val tankLiters: Int,
    val remainingLiters: Float,
    val remainingLitersInitial: Float,
    val dashboardRangeRemainingKm: Float,
    val dashboardRangeInitialKm: Float,
    val gpsDrivenSinceResetKm: Float,
    val sandConsumptionLPer100Km: Float,
    val estimatedSandRangeKm: Float,
    val returnDistanceKm: Float,
    val returnReferenceLabelAr: String,
    val safetyReserveKm: Float,
    val requiredForSafeReturnKm: Float,
    val extraOutboundMarginKm: Float,
    val status: FuelGuardStatus,
    val adviceAr: String
)

data class OffRoadFuelGpsStepResult(
    val deltaRealKm: Float,
    val roadEquivalentBurnedKm: Float,
    val litersBurned: Float,
    val burnedTankPercent: Float
)

/**
 * Stateful GPS distance tracker for automatically decrementing manual fuel range / tank %
 * as the vehicle moves off-road (ignores GPS jitter < 8m and teleports > 500m).
 */
class OffRoadFuelGpsTracker {
    private var lastLat: Double? = null
    private var lastLon: Double? = null
    private var lastTimestampMillis: Long = 0L

    fun reset() {
        lastLat = null
        lastLon = null
        lastTimestampMillis = 0L
    }

    fun onGpsFix(
        latitude: Double,
        longitude: Double,
        speedKmh: Int,
        multiplier: SandFuelMultiplier,
        tankLiters: Int,
        timestampMillis: Long = System.currentTimeMillis()
    ): OffRoadFuelGpsStepResult? {
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        val prevLat = lastLat
        val prevLon = lastLon
        val prevTs = lastTimestampMillis
        if (prevLat == null || prevLon == null) {
            lastLat = latitude
            lastLon = longitude
            lastTimestampMillis = timestampMillis
            return null
        }

        val distMeters = OffRoadNavigationMath.haversineDistanceMeters(prevLat, prevLon, latitude, longitude)
        // Ignore sub-8m stationary jitter
        if (distMeters < 8.0) return null

        val dtSec = ((timestampMillis - prevTs).coerceAtLeast(500L)) / 1000.0
        val impliedKmh = (distMeters / dtSec) * 3.6
        // Guard against GPS jump/teleport (> 500m single hop or unrealistic > 220 km/h spike)
        if (distMeters > 500.0 || impliedKmh > 220.0) {
            lastLat = latitude
            lastLon = longitude
            lastTimestampMillis = timestampMillis
            return null
        }

        // Require actual vehicle motion (>= 3 km/h reported or >= 20m clear movement)
        if (speedKmh < 3 && distMeters < 20.0) return null

        lastLat = latitude
        lastLon = longitude
        lastTimestampMillis = timestampMillis

        val deltaRealKm = (distMeters / 1000.0).toFloat()
        val roadEquivalentBurnedKm = deltaRealKm * multiplier.factor
        val safeTank = tankLiters.coerceIn(40, 180).toFloat()
        val sandConsumption = OffRoadFuelGuardCalculator.BASE_ROAD_CONSUMPTION_L_PER_100KM * multiplier.factor
        val litersBurned = deltaRealKm * (sandConsumption / 100f)
        val burnedTankPercent = (litersBurned / safeTank) * 100f

        return OffRoadFuelGpsStepResult(
            deltaRealKm = deltaRealKm,
            roadEquivalentBurnedKm = roadEquivalentBurnedKm,
            litersBurned = litersBurned,
            burnedTankPercent = burnedTankPercent
        )
    }
}

object OffRoadFuelGuardCalculator {
    // Haval H9 2022 2.0T highway/normal baseline (~12.0 L/100km)
    const val DEFAULT_HAVAL_H9_TANK_LITERS = 80
    const val DEFAULT_DASHBOARD_RANGE_KM = 400f
    const val MAX_DASHBOARD_RANGE_KM = 1500f
    const val DEFAULT_REMAINING_LITERS = 60f
    const val MAX_REMAINING_LITERS = 250f
    const val BASE_ROAD_CONSUMPTION_L_PER_100KM = 12.0f
    private const val SAFETY_RESERVE_RATIO = 0.18f // 18% desert reserve margin
    private const val MIN_RESERVE_KM = 15f
    private const val SAND_PATH_TORTUOSITY = 1.25f // Straight-line GPS -> dune meandering factor

    /**
     * Evaluates safe desert fuel range & Point-of-No-Return relative to the closest asphalt/start reference.
     * Supports:
     * 1) Live OBD-II tank percentage (automatic when OBD connected)
     * 2) Direct Dashboard Range in km ("كم كيلو يمشيني حسب الطبلون") divided by sand multiplier
     * 3) Manual tank percentage + tank liters
     */
    fun evaluate(
        fuelPercent: Int,
        tankLiters: Int = DEFAULT_HAVAL_H9_TANK_LITERS,
        multiplier: SandFuelMultiplier = SandFuelMultiplier.HEAVY_SAND,
        currentLat: Double?,
        currentLon: Double?,
        waypoints: List<OffRoadWaypoint>,
        trailPoints: List<OffRoadTrailPoint>,
        baseRoadConsumptionLPer100Km: Float = BASE_ROAD_CONSUMPTION_L_PER_100KM,
        inputMode: OffRoadFuelInputMode = OffRoadFuelInputMode.TANK_PERCENT,
        isObdLiveFuel: Boolean = false,
        dashboardRangeRemainingKm: Float = DEFAULT_DASHBOARD_RANGE_KM,
        dashboardRangeInitialKm: Float = DEFAULT_DASHBOARD_RANGE_KM,
        remainingLitersInput: Float = DEFAULT_REMAINING_LITERS,
        remainingLitersInitial: Float = DEFAULT_REMAINING_LITERS,
        gpsDrivenSinceResetKm: Float = 0f
    ): OffRoadFuelGuardReport {
        val safeTank = tankLiters.coerceIn(40, 180)
        val sandConsumption = (baseRoadConsumptionLPer100Km * multiplier.factor).coerceAtLeast(8f)
        val useDashboardRange = !isObdLiveFuel && inputMode == OffRoadFuelInputMode.DASHBOARD_RANGE_KM
        val useRemainingLiters = !isObdLiveFuel && inputMode == OffRoadFuelInputMode.REMAINING_LITERS

        val safeDashboardRemainingKm = dashboardRangeRemainingKm
            .takeIf { it.isFinite() }
            ?.coerceIn(0f, MAX_DASHBOARD_RANGE_KM)
            ?: DEFAULT_DASHBOARD_RANGE_KM
        val safeDashboardInitialKm = dashboardRangeInitialKm
            .takeIf { it.isFinite() }
            ?.coerceIn(0f, MAX_DASHBOARD_RANGE_KM)
            ?: safeDashboardRemainingKm
        val safeRemainingLitersInput = remainingLitersInput
            .takeIf { it.isFinite() }
            ?.coerceIn(0f, MAX_REMAINING_LITERS)
            ?: DEFAULT_REMAINING_LITERS
        val safeRemainingLitersInitial = remainingLitersInitial
            .takeIf { it.isFinite() }
            ?.coerceIn(0f, MAX_REMAINING_LITERS)
            ?: safeRemainingLitersInput
        val safeGpsDrivenKm = gpsDrivenSinceResetKm
            .takeIf { it.isFinite() }
            ?.coerceAtLeast(0f)
            ?: 0f

        val estimatedSandRangeKm: Float
        val remainingLiters: Float
        val effectiveFuelPct: Int

        when {
            useDashboardRange -> {
                // Direct dashboard DTE (km on paved road) converted to actual sand range via multiplier
                estimatedSandRangeKm = (safeDashboardRemainingKm / multiplier.factor).coerceAtLeast(0f)
                remainingLiters = ((safeDashboardRemainingKm * baseRoadConsumptionLPer100Km) / 100f)
                    .coerceIn(0f, MAX_REMAINING_LITERS)
                effectiveFuelPct = ((remainingLiters / safeTank.toFloat()) * 100f)
                    .roundToInt()
                    .coerceIn(0, 100)
            }
            useRemainingLiters -> {
                // Direct remaining liters (tank or tank + jerrycans) divided by sand consumption
                remainingLiters = safeRemainingLitersInput
                estimatedSandRangeKm = ((remainingLiters / sandConsumption) * 100f).coerceAtLeast(0f)
                effectiveFuelPct = ((remainingLiters / safeTank.toFloat()) * 100f)
                    .roundToInt()
                    .coerceIn(0, 100)
            }
            else -> {
                effectiveFuelPct = fuelPercent.coerceIn(0, 100)
                remainingLiters = safeTank * (effectiveFuelPct / 100f)
                estimatedSandRangeKm = (remainingLiters / sandConsumption) * 100f
            }
        }

        // Determine best return distance reference:
        // 1. Saved Asphalt Entry waypoint -> 2. Trail Start -> 3. Recorded trail length -> 4. Any saved Camp waypoint
        val trailDistanceKm = (OffRoadNavigationMath.computeTrailTotalDistanceMeters(trailPoints) / 1000.0).toFloat()
        val asphaltWp = waypoints.firstOrNull { it.presetId == OffRoadWaypointPreset.ASPHALT_ENTRY.id }
        val trailStart = trailPoints.firstOrNull()
        val fallbackWp = waypoints.firstOrNull()

        val (returnDistKm, refLabelAr) = when {
            asphaltWp != null && currentLat != null && currentLon != null -> {
                val directKm = (OffRoadNavigationMath.haversineDistanceMeters(
                    currentLat, currentLon, asphaltWp.latitude, asphaltWp.longitude
                ) / 1000.0).toFloat()
                val effective = maxOf(directKm * SAND_PATH_TORTUOSITY, if (trailDistanceKm > 0.2f) trailDistanceKm else directKm)
                effective to "مدخل الأسفلت (${asphaltWp.labelAr})"
            }
            trailStart != null && currentLat != null && currentLon != null -> {
                val directKm = (OffRoadNavigationMath.haversineDistanceMeters(
                    currentLat, currentLon, trailStart.latitude, trailStart.longitude
                ) / 1000.0).toFloat()
                val effective = maxOf(directKm * SAND_PATH_TORTUOSITY, trailDistanceKm)
                effective to "بداية مسار العودة"
            }
            trailDistanceKm > 0.1f -> {
                trailDistanceKm to "مسافة المسار المسجل"
            }
            fallbackWp != null && currentLat != null && currentLon != null -> {
                val directKm = (OffRoadNavigationMath.haversineDistanceMeters(
                    currentLat, currentLon, fallbackWp.latitude, fallbackWp.longitude
                ) / 1000.0).toFloat() * SAND_PATH_TORTUOSITY
                directKm to "نقطة ${fallbackWp.labelAr}"
            }
            else -> 0f to "لم يُحفظ مدخل أسفلت بعد"
        }

        val safetyReserveKm = maxOf(MIN_RESERVE_KM, estimatedSandRangeKm * SAFETY_RESERVE_RATIO)
        val requiredReturnKm = returnDistKm + safetyReserveKm
        val netRemainingAfterReturn = estimatedSandRangeKm - requiredReturnKm
        // Extra outbound distance you can still drive deeper (round-trip = / 2)
        val extraOutboundMarginKm = (netRemainingAfterReturn / 2f).coerceAtLeast(0f)

        val status = when {
            useDashboardRange -> when {
                estimatedSandRangeKm <= 25f || estimatedSandRangeKm <= requiredReturnKm -> FuelGuardStatus.TURN_BACK_NOW
                estimatedSandRangeKm <= 45f || extraOutboundMarginKm <= 12f -> FuelGuardStatus.APPROACHING_LIMIT
                else -> FuelGuardStatus.SAFE
            }
            useRemainingLiters -> when {
                remainingLiters <= 10f || estimatedSandRangeKm <= 25f || estimatedSandRangeKm <= requiredReturnKm -> FuelGuardStatus.TURN_BACK_NOW
                remainingLiters <= 20f || estimatedSandRangeKm <= 45f || extraOutboundMarginKm <= 12f -> FuelGuardStatus.APPROACHING_LIMIT
                else -> FuelGuardStatus.SAFE
            }
            else -> when {
                effectiveFuelPct <= 15 || estimatedSandRangeKm <= requiredReturnKm -> FuelGuardStatus.TURN_BACK_NOW
                effectiveFuelPct <= 28 || extraOutboundMarginKm <= 12f -> FuelGuardStatus.APPROACHING_LIMIT
                else -> FuelGuardStatus.SAFE
            }
        }

        val adviceAr = when (status) {
            FuelGuardStatus.TURN_BACK_NOW ->
                "توقّف عن التعمّق! الوقود المتبقي (${estimatedSandRangeKm.roundToInt()} كم بالرمل) يكاد يكفي فقط للعودة (${returnDistKm.roundToInt()} كم) + الاحتياط."
            FuelGuardStatus.APPROACHING_LIMIT ->
                "انتبه: متبقي هامش تعمّق ${extraOutboundMarginKm.roundToInt()} كم فقط قبل نقطة اللاعودة — خطط للرجوع قريباً."
            FuelGuardStatus.SAFE -> if (returnDistKm > 0.2f) {
                "الوضع آمن: يمكنك التعمّق حتى ${extraOutboundMarginKm.roundToInt()} كم إضافية والرجوع إلى $refLabelAr باحتياط أمان."
            } else {
                "احفظ «مدخل الأسفلت» أو شغّل «مسار العودة» لحساب مسافة الرجوع بدقة — مداك الحالي بالرمل ≈ ${estimatedSandRangeKm.roundToInt()} كم."
            }
        }

        return OffRoadFuelGuardReport(
            inputMode = if (isObdLiveFuel) OffRoadFuelInputMode.TANK_PERCENT else inputMode,
            isObdLiveFuel = isObdLiveFuel,
            fuelPercent = effectiveFuelPct,
            tankLiters = safeTank,
            remainingLiters = remainingLiters,
            remainingLitersInitial = if (useRemainingLiters) safeRemainingLitersInitial else remainingLiters,
            dashboardRangeRemainingKm = if (useDashboardRange) safeDashboardRemainingKm else (estimatedSandRangeKm * multiplier.factor),
            dashboardRangeInitialKm = safeDashboardInitialKm,
            gpsDrivenSinceResetKm = safeGpsDrivenKm,
            sandConsumptionLPer100Km = sandConsumption,
            estimatedSandRangeKm = estimatedSandRangeKm,
            returnDistanceKm = returnDistKm,
            returnReferenceLabelAr = refLabelAr,
            safetyReserveKm = safetyReserveKm,
            requiredForSafeReturnKm = requiredReturnKm,
            extraOutboundMarginKm = extraOutboundMarginKm,
            status = status,
            adviceAr = adviceAr
        )
    }
}
