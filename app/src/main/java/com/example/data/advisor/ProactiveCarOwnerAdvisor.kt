package com.example.data.advisor

import com.example.data.audio.PuckVoiceClip
import com.example.data.weather.WeatherService
import com.example.data.weather.WeatherUiState
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Structured action types that the Smart Car-Owner Advisor & Co-Pilot can recommend or execute
 * inside the cockpit app or via external Android apps.
 */
enum class AdvisorActionType(val id: String, val labelAr: String) {
    NONE("NONE", "متابعة"),
    OPEN_OFFROAD("OPEN_OFFROAD", "تشغيل وضع البر"),
    CLOSE_OFFROAD("CLOSE_OFFROAD", "إغلاق وضع البر"),
    TOGGLE_MINI_MAP("TOGGLE_MINI_MAP", "تبديل الخريطة المصغرة"),
    RUN_OBD_SCAN("RUN_OBD_SCAN", "فحص أعطال OBD2"),
    PLAY_ATHKAR("PLAY_ATHKAR", "تشغيل أذكار القيادة"),
    PLAY_QURAN("PLAY_QURAN", "تشغيل إذاعة القرآن"),
    STOP_QURAN("STOP_QURAN", "إيقاف إذاعة القرآن"),
    OPEN_QURAN("OPEN_QURAN", "فتح شاشة القرآن"),
    OPEN_HOME("OPEN_HOME", "العودة للشاشة الرئيسية"),
    CHANGE_THEME("CHANGE_THEME", "تغيير ثيم الشاشة"),
    READ_TELEMETRY("READ_TELEMETRY", "قراءة حالة السيارة"),
    READ_PRAYER_TIME("READ_PRAYER_TIME", "قراءة وقت الصلاة القادمة"),
    READ_WEATHER("READ_WEATHER", "قراءة حالة الطقس"),
    TOGGLE_DAY_NIGHT("TOGGLE_DAY_NIGHT", "تبديل الوضع النهاري/الليلي"),
    OPEN_MAINTENANCE("OPEN_MAINTENANCE", "فتح سجل الصيانة"),
    OPEN_CUSTOMIZATION("OPEN_CUSTOMIZATION", "فتح الإعدادات والتخصيص"),
    NAVIGATE_MAPS("NAVIGATE_MAPS", "فتح الملاحة والخريطة"),
    CALL_CONTACT("CALL_CONTACT", "اتصال هاتفي"),
    SEND_WHATSAPP("SEND_WHATSAPP", "إرسال رسالة واتساب"),
    WEB_SEARCH("WEB_SEARCH", "بحث سريع");

    companion object {
        val allIds: List<String> = entries.map { it.id }

        fun fromId(raw: String?): AdvisorActionType {
            val clean = raw?.trim()?.uppercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: NONE
        }
    }
}

enum class ProactiveAlertKind(val badgeAr: String) {
    MORNING_BRIEFING("تقرير بداية التشغيل"),
    WEATHER_SHIFT("تغيّر جوي متوقع"),
    THERMAL_WARNING("تنبيه حرارة السيارة"),
    LOW_TIRE_PRESSURE("تنبيه ضغط الإطارات"),
    NEW_DTC_FAULT("كود عطل OBD2 جديد"),
    CONTINUOUS_DRIVING_REST("توصية استراحة القيادة")
}

data class ProactiveAdvisorAlert(
    val id: String,
    val kind: ProactiveAlertKind,
    val titleAr: String,
    val bodyAr: String,
    val spokenSummaryAr: String,
    val suggestedActionLabelAr: String,
    val suggestedActionType: AdvisorActionType,
    val suggestedActionParams: Map<String, String> = emptyMap(),
    val isUrgent: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val puckClip: PuckVoiceClip? = null,
    val speakDynamicAfterClip: Boolean = false
)

data class MaintenanceDueSnapshot(
    val titleAr: String,
    val consumedPercent: Int,
    val remainingKm: Double
)

data class MorningBriefingInput(
    val vehicleName: String,
    val nowMillis: Long,
    val lastMorningBriefingEpochDay: Long,
    val lastSessionActiveMillis: Long,
    val weather: WeatherUiState.Ready?,
    val isObdConnected: Boolean,
    val batteryVolts: Float,
    val engineTempC: Int,
    val gearboxTempC: Int,
    val minTirePsi: Int,
    val sandTireModeEnabled: Boolean,
    val urgentMaintenance: List<MaintenanceDueSnapshot>,
    val urgentDocuments: List<VehicleDocumentSummary>
)

/**
 * Proactive "Expert Car Owner" engine that observes real vehicle telemetry, weather transitions,
 * maintenance schedules, official documents, and driving duration to produce concise, non-intrusive
 * Arabic alerts with smart cooldowns and direct executable actions.
 */
class ProactiveCarOwnerAdvisor {
    private val lastAlertMillisByKind = HashMap<ProactiveAlertKind, Long>()
    private var lastWeatherShiftSignature: String? = null
    private var lastSeenDtcCodes: Set<String> = emptySet()

    private fun isOnCooldown(kind: ProactiveAlertKind, nowMillis: Long, cooldownMs: Long): Boolean {
        val last = lastAlertMillisByKind[kind] ?: return false
        return (nowMillis - last) in 0 until cooldownMs
    }

    private fun markEmitted(kind: ProactiveAlertKind, nowMillis: Long) {
        lastAlertMillisByKind[kind] = nowMillis
    }

    /**
     * Generates a morning startup briefing (once per local day between 05:00 and 11:30, OR after
     * a real stop/park gap > 3 hours) combining current + 6h weather, OBD/battery/TPMS, due
     * maintenance, expiring documents, and one practical car-owner driving tip.
     */
    fun evaluateMorningBriefing(
        input: MorningBriefingInput,
        force: Boolean = false
    ): ProactiveAdvisorAlert? {
        val cal = Calendar.getInstance().apply { timeInMillis = input.nowMillis }
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val todayEpochDay = VehicleDocumentsEvaluator.todayEpochDay(input.nowMillis)

        val isMorningWindow = minuteOfDay in (5 * 60)..(11 * 60 + 30)
        val isFirstMorningRunToday = isMorningWindow && input.lastMorningBriefingEpochDay != todayEpochDay
        val idleGapMillis = if (input.lastSessionActiveMillis > 0L) {
            input.nowMillis - input.lastSessionActiveMillis
        } else {
            0L
        }
        val resumedAfterLongStop = idleGapMillis > THREE_HOURS_MS &&
            !isOnCooldown(ProactiveAlertKind.MORNING_BRIEFING, input.nowMillis, THREE_HOURS_MS)

        if (!force && !isFirstMorningRunToday && !resumedAfterLongStop) {
            return null
        }

        val vehicleLabel = input.vehicleName.trim().ifBlank { "سيارتك" }
        val greeting = if (isMorningWindow) "صباح الخير، تقرير $vehicleLabel اليوم:" else "مرحباً، ملخص جاهزية $vehicleLabel:"
        val lines = mutableListOf<String>()

        // 1. Weather now + 6-hour outlook
        val w = input.weather
        if (w != null) {
            val shiftPart = w.upcomingShiftSummaryAr?.let { " — $it" }.orEmpty()
            lines += "الطقس في ${w.cityNameAr}: ${w.conditionAr} ${w.temperatureC}°م (رياح ${w.windKmh} كم/س)$shiftPart"
        }

        // 2. OBD2 / Battery / TPMS summary
        val telemetryParts = mutableListOf<String>()
        if (input.isObdConnected) {
            telemetryParts += "OBD2 متصل (المكينة ${input.engineTempC}°م، القير ${input.gearboxTempC}°م)"
        }
        if (input.batteryVolts.isFinite() && input.batteryVolts > 5f) {
            val voltsStr = String.format(Locale.US, "%.1f", input.batteryVolts)
            val battTag = when {
                input.batteryVolts < 11.9f -> "ضعيفة!"
                input.batteryVolts >= 13.4f -> "ممتازة"
                else -> "جيدة"
            }
            telemetryParts += "البطارية ${voltsStr}V ($battTag)"
        }
        if (input.minTirePsi in 10..65) {
            val lowThreshold = if (input.sandTireModeEnabled) 14 else 29
            val tireNote = if (input.minTirePsi < lowThreshold) "منخفض — افحص الهواء!" else "متوازن"
            telemetryParts += "أقل كفر ${input.minTirePsi} PSI ($tireNote)"
        }
        if (telemetryParts.isNotEmpty()) {
            lines += telemetryParts.joinToString(" • ")
        }

        // 3. Nearest due maintenance
        val topDueMaint = input.urgentMaintenance
            .filter { it.consumedPercent >= 80 || it.remainingKm <= 1_000.0 }
            .maxByOrNull { it.consumedPercent }
        if (topDueMaint != null) {
            val remKm = topDueMaint.remainingKm.roundToInt()
            lines += if (remKm <= 0) {
                "صيانة مستحقة الآن: ${topDueMaint.titleAr} (تجاوزت الموعد)"
            } else {
                "صيانة قريبة: ${topDueMaint.titleAr} (متبقي $remKm كم)"
            }
        }

        // 4. Urgent official documents
        val urgentDocText = VehicleDocumentsEvaluator.buildUrgentAlertBannerText(input.urgentDocuments)
        if (!urgentDocText.isNullOrBlank()) {
            lines += "وثائق تحتاج تجديد: $urgentDocText"
        }

        // 5. Practical car-owner driving tip + best action
        val (tipAr, actionLabelAr, actionType, actionParams) = pickMorningTipAndAction(
            weather = w,
            minTirePsi = input.minTirePsi,
            sandTireModeEnabled = input.sandTireModeEnabled,
            batteryVolts = input.batteryVolts,
            hasDueMaint = topDueMaint != null,
            hasUrgentDoc = !urgentDocText.isNullOrBlank(),
            isObdConnected = input.isObdConnected
        )
        lines += "نصيحة اليوم: $tipAr"

        markEmitted(ProactiveAlertKind.MORNING_BRIEFING, input.nowMillis)

        val body = lines.joinToString("\n")
        val spoken = buildString {
            append(greeting).append(" ")
            if (w != null) {
                append("الجو ${w.conditionAr} ${w.temperatureC} درجة")
                w.upcomingShiftSummaryAr?.let { append("، و$it") }
                append(". ")
            }
            if (topDueMaint != null) {
                append("تنبيه صيانة: ${topDueMaint.titleAr}. ")
            }
            if (!urgentDocText.isNullOrBlank()) {
                append("تنبيه وثائق: $urgentDocText. ")
            }
            append(tipAr)
        }

        return ProactiveAdvisorAlert(
            id = "morning_briefing_${todayEpochDay}_${input.nowMillis}",
            kind = ProactiveAlertKind.MORNING_BRIEFING,
            titleAr = if (isMorningWindow) "تقرير الصباح — $vehicleLabel" else "تقرير جاهزية $vehicleLabel",
            bodyAr = body,
            spokenSummaryAr = spoken,
            suggestedActionLabelAr = actionLabelAr,
            suggestedActionType = actionType,
            suggestedActionParams = actionParams,
            isUrgent = topDueMaint != null && topDueMaint.remainingKm <= 0.0 ||
                input.urgentDocuments.any { it.status == DocumentExpiryStatus.EXPIRED },
            createdAtMillis = input.nowMillis,
            puckClip = PuckVoiceClip.WELCOME,
            speakDynamicAfterClip = true
        )
    }

    /**
     * Monitors live weather changes compared against the previous reading AND upcoming 6-hour forecast.
     * Triggers an actionable car-owner warning when weather shifts from clear/mild to rain, storm,
     * fog, strong wind (>35 km/h), extreme heat (>45°C), or overcast buildup.
     */
    fun evaluateWeatherTransition(
        previous: WeatherUiState.Ready?,
        current: WeatherUiState.Ready,
        nowMillis: Long = System.currentTimeMillis()
    ): ProactiveAdvisorAlert? {
        val prevCode = previous?.weatherCode
        val currCode = current.weatherCode
        val upcomingCode = current.upcomingWeatherCode
        val upcomingSummary = current.upcomingShiftSummaryAr

        val actualCodeShiftToSevere = prevCode != null && prevCode != currCode && (
            WeatherService.isRainOrStormCode(currCode) ||
                WeatherService.isFogCode(currCode) ||
                (prevCode <= 1 && currCode == 3)
            )
        val liveSevereNow = WeatherService.isStormCode(currCode) ||
            WeatherService.isRainOrStormCode(currCode) ||
            WeatherService.isFogCode(currCode) ||
            current.windKmh > 35 ||
            current.temperatureC > 45

        val upcomingSevere = !upcomingSummary.isNullOrBlank() ||
            current.maxUpcomingWindKmh > 35 ||
            (current.maxUpcomingTempC != null && current.maxUpcomingTempC > 45) ||
            (upcomingCode != null && (WeatherService.isRainOrStormCode(upcomingCode) || WeatherService.isFogCode(upcomingCode)))

        if (!actualCodeShiftToSevere && !liveSevereNow && !upcomingSevere) {
            return null
        }

        val signature = "${currCode}_${upcomingCode ?: -1}_${current.windKmh > 35}_${current.maxUpcomingWindKmh > 35}_${current.temperatureC > 45}_${upcomingSummary.orEmpty()}"
        if (signature == lastWeatherShiftSignature &&
            isOnCooldown(ProactiveAlertKind.WEATHER_SHIFT, nowMillis, WEATHER_SHIFT_COOLDOWN_MS)
        ) {
            return null
        }
        if (isOnCooldown(ProactiveAlertKind.WEATHER_SHIFT, nowMillis, WEATHER_MIN_GAP_MS)) {
            return null
        }

        val isRainOrStorm = WeatherService.isRainOrStormCode(currCode) ||
            (upcomingCode != null && WeatherService.isRainOrStormCode(upcomingCode)) ||
            current.maxPrecipitationProbability >= 50
        val isFog = WeatherService.isFogCode(currCode) ||
            (upcomingCode != null && WeatherService.isFogCode(upcomingCode))
        val isStrongWind = current.windKmh > 35 || current.maxUpcomingWindKmh > 35
        val isExtremeHeat = current.temperatureC > 45 || (current.maxUpcomingTempC ?: 0) > 45

        val headline = when {
            actualCodeShiftToSevere -> "تغيّر الجو الآن إلى ${current.conditionAr}"
            !upcomingSummary.isNullOrBlank() -> upcomingSummary
            isRainOrStorm -> "أمطار نشطة في ${current.cityNameAr}"
            isFog -> "ضباب وتدني رؤية في ${current.cityNameAr}"
            isStrongWind -> "رياح قوية وغبار (${maxOf(current.windKmh, current.maxUpcomingWindKmh)} كم/س)"
            isExtremeHeat -> "موجة حر شديدة (${maxOf(current.temperatureC, current.maxUpcomingTempC ?: current.temperatureC)}°م)"
            else -> "تحوّل جوي قادم في ${current.cityNameAr}"
        }

        val (adviceAr, actionLabelAr, actionType, actionParams) = when {
            isRainOrStorm -> Quad(
                "تأكّد من كفاءة المسّاحات وضغط الكفرات، وخفّف السرعة لتجنب الانزلاق المائي وتجمعات السيول.",
                "فتح الخريطة ومتابعة الطريق",
                AdvisorActionType.TOGGLE_MINI_MAP,
                emptyMap()
            )
            isFog -> Quad(
                "شغّل أنوار الضباب المنخفضة واترك مسافة أمان مضاعفة وتجنب النور العالي.",
                "فتح الخريطة المصغرة",
                AdvisorActionType.TOGGLE_MINI_MAP,
                emptyMap()
            )
            isStrongWind -> Quad(
                "حوّل المكيف لتدوير الهواء الداخلي لحماية فلتر المكيف، وانتبه للرياح الجانبية والغبار على الطرق السريعة.",
                "فحص الصيانة والفلاتر",
                AdvisorActionType.OPEN_MAINTENANCE,
                emptyMap()
            )
            isExtremeHeat -> Quad(
                "راقب حرارة المكينة والقير باستمرار، وتأكّد من ضغط الإطارات ومستوى ماء الرديتر قبل المسافات الطويلة.",
                "فحص حالة السيارة (OBD)",
                AdvisorActionType.RUN_OBD_SCAN,
                emptyMap()
            )
            else -> Quad(
                "الأجواء تتحوّل إلى غائمة — قد تتغير الرؤية أو تتساقط زخات خفيفة، راقب حالة الطريق.",
                "فتح الخريطة",
                AdvisorActionType.TOGGLE_MINI_MAP,
                emptyMap()
            )
        }

        lastWeatherShiftSignature = signature
        markEmitted(ProactiveAlertKind.WEATHER_SHIFT, nowMillis)

        val matchedWeatherClip = when {
            isRainOrStorm -> PuckVoiceClip.RAIN_ALERT
            isStrongWind -> PuckVoiceClip.DUST_ALERT
            else -> null
        }

        return ProactiveAdvisorAlert(
            id = "weather_shift_$nowMillis",
            kind = ProactiveAlertKind.WEATHER_SHIFT,
            titleAr = "تنبيه جوي استباقي: $headline",
            bodyAr = adviceAr,
            spokenSummaryAr = "تنبيه من مستشار السيارة: $headline. $adviceAr",
            suggestedActionLabelAr = actionLabelAr,
            suggestedActionType = actionType,
            suggestedActionParams = actionParams,
            isUrgent = isRainOrStorm || isFog || isStrongWind || isExtremeHeat,
            createdAtMillis = nowMillis,
            puckClip = matchedWeatherClip,
            speakDynamicAfterClip = false
        )
    }

    /**
     * Checks live engine & gearbox temperatures (when real OBD2 or demo data indicates overheating)
     * with a 10-minute cooldown so the driver isn't spammed while cooling down.
     */
    fun evaluateThermalEvent(
        engineTempC: Int,
        gearboxTempC: Int,
        isObdOrDemoLive: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): ProactiveAdvisorAlert? {
        if (!isObdOrDemoLive) return null
        val engineHot = engineTempC >= 104
        val gearboxHot = gearboxTempC >= 105
        if (!engineHot && !gearboxHot) return null
        if (isOnCooldown(ProactiveAlertKind.THERMAL_WARNING, nowMillis, THERMAL_COOLDOWN_MS)) return null

        markEmitted(ProactiveAlertKind.THERMAL_WARNING, nowMillis)
        val (title, body, spoken) = when {
            engineHot && gearboxHot -> Triple(
                "ارتفاع حرارة المكينة (${engineTempC}°م) والقير (${gearboxTempC}°م)",
                "خفّف الحمل فوراً وأوقف المكيف مؤقتاً، وتوقف بمكان آمن مع ترك المحرك يعمل دقيقتين للتبريد قبل الإطفاء.",
                "تحذير مهم: حرارة المكينة وصلت $engineTempC وحرارة القير $gearboxTempC درجة. خفف السرعة وريّح السيارة فوراً."
            )
            engineHot -> Triple(
                "ارتفاع حرارة المحرك (${engineTempC}°م)",
                "خفّف السرعة وتجنّب الدعس القوي، وتأكد من عمل المراوح وعدم نقص ماء الرديتر عند التوقف بأمان.",
                "تنبيه حرارة: حرارة المكينة وصلت $engineTempC درجة. خفف الحمل وتأكد من التبريد."
            )
            else -> Triple(
                "ارتفاع حرارة القير (${gearboxTempC}°م)",
                "خفّف الضغط على الدواسة خصوصاً بالرمل أو الطلوع، وتوقّف 5 دقائق على وضع N مع تشغيل المحرك ليبرد زيت القير.",
                "تنبيه حرارة القير: وصلت $gearboxTempC درجة. خفف الدعس أو توقف قليلاً على وضع N للتبريد."
            )
        }
        return ProactiveAdvisorAlert(
            id = "thermal_$nowMillis",
            kind = ProactiveAlertKind.THERMAL_WARNING,
            titleAr = title,
            bodyAr = body,
            spokenSummaryAr = spoken,
            suggestedActionLabelAr = "فحص أعطال OBD2",
            suggestedActionType = AdvisorActionType.RUN_OBD_SCAN,
            isUrgent = true,
            createdAtMillis = nowMillis,
            puckClip = PuckVoiceClip.ENGINE_HOT,
            speakDynamicAfterClip = false
        )
    }

    /**
     * Emits a proactive low tire pressure alert paired with the instant offline Puck voice clip
     * (`voice_puck_tire_low`) and a one-tap nearest tire shop navigation button.
     */
    fun evaluateLowTireEvent(
        lowTiresSummaryAr: String,
        minTirePsi: Int,
        isLiveOrDemo: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): ProactiveAdvisorAlert? {
        if (!isLiveOrDemo || lowTiresSummaryAr.isBlank() || minTirePsi <= 0) return null
        if (isOnCooldown(ProactiveAlertKind.LOW_TIRE_PRESSURE, nowMillis, TIRE_COOLDOWN_MS)) return null

        markEmitted(ProactiveAlertKind.LOW_TIRE_PRESSURE, nowMillis)
        return ProactiveAdvisorAlert(
            id = "tire_low_$nowMillis",
            kind = ProactiveAlertKind.LOW_TIRE_PRESSURE,
            titleAr = "تنبيه انخفاض ضغط الإطارات ($minTirePsi PSI)",
            bodyAr = "تم رصد انخفاض هواء في: $lowTiresSummaryAr. خفّف السرعة وتوجّه لأقرب بنشر لفحص وتعبئة الكفرات.",
            spokenSummaryAr = "تنبيه مهم: ضغط أحد الإطارات منخفض إلى $minTirePsi. خفف السرعة وتوجه لأقرب بنشر.",
            suggestedActionLabelAr = "أقرب بنشر كفرات",
            suggestedActionType = AdvisorActionType.NAVIGATE_MAPS,
            suggestedActionParams = mapOf("query" to "أقرب بنشر كفرات"),
            isUrgent = true,
            createdAtMillis = nowMillis,
            puckClip = PuckVoiceClip.TIRE_LOW,
            speakDynamicAfterClip = false
        )
    }

    /**
     * Emits an expert owner alert when new OBD-II DTC fault codes appear that weren't in the last scan.
     */
    fun evaluateNewDtcCodes(
        detectedCodes: List<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): ProactiveAdvisorAlert? {
        val normalized = detectedCodes.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
        if (normalized.isEmpty()) {
            lastSeenDtcCodes = emptySet()
            return null
        }
        val newlyAppeared = normalized - lastSeenDtcCodes
        lastSeenDtcCodes = normalized
        if (newlyAppeared.isEmpty()) return null
        if (isOnCooldown(ProactiveAlertKind.NEW_DTC_FAULT, nowMillis, DTC_COOLDOWN_MS)) return null

        markEmitted(ProactiveAlertKind.NEW_DTC_FAULT, nowMillis)
        val preview = newlyAppeared.take(3).joinToString("، ")
        val title = if (newlyAppeared.size == 1) {
            "تم رصد كود عطل جديد ($preview)"
        } else {
            "تم رصد ${newlyAppeared.size} أكواد أعطال جديدة ($preview)"
        }
        val body = "افتح فاحص الأعطال لمعرفة الشرح التفصيلي والأسباب المحتملة وما إذا كانت القيادة آمنة الآن."
        return ProactiveAdvisorAlert(
            id = "new_dtc_$nowMillis",
            kind = ProactiveAlertKind.NEW_DTC_FAULT,
            titleAr = title,
            bodyAr = body,
            spokenSummaryAr = "تنبيه من مستشار السيارة: $title. يُنصح بفتح فحص الأعطال لمعرفة السبب.",
            suggestedActionLabelAr = "عرض وشرح الأعطال",
            suggestedActionType = AdvisorActionType.RUN_OBD_SCAN,
            isUrgent = true,
            createdAtMillis = nowMillis
        )
    }

    /**
     * Wraps continuous driving rest notifications (> 2 hours) into a proactive car-owner card
     * with a one-tap "أقرب استراحة ومحطة" navigation button.
     */
    fun buildContinuousDrivingRestAlert(
        continuousMinutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): ProactiveAdvisorAlert {
        markEmitted(ProactiveAlertKind.CONTINUOUS_DRIVING_REST, nowMillis)
        val safeMins = continuousMinutes.coerceAtLeast(30)
        return ProactiveAdvisorAlert(
            id = "driving_rest_$nowMillis",
            kind = ProactiveAlertKind.CONTINUOUS_DRIVING_REST,
            titleAr = "استراحة مقترحة بعد $safeMins دقيقة قيادة",
            bodyAr = "مضى أكثر من $safeMins دقيقة من القيادة المتواصلة — يُنصح بالتوقف 10 دقائق للراحة والقهوة وتفقد حرارة الكفرات.",
            spokenSummaryAr = "تنبيه راحة: مضى أكثر من $safeMins دقيقة من القيادة المتواصلة، يُفضل التوقف عشر دقائق في أقرب محطة.",
            suggestedActionLabelAr = "أقرب محطة واستراحة",
            suggestedActionType = AdvisorActionType.NAVIGATE_MAPS,
            suggestedActionParams = mapOf("query" to "أقرب محطة بنزين واستراحة"),
            isUrgent = false,
            createdAtMillis = nowMillis
        )
    }

    private data class Quad(
        val tipAr: String,
        val actionLabelAr: String,
        val actionType: AdvisorActionType,
        val actionParams: Map<String, String>
    )

    private fun pickMorningTipAndAction(
        weather: WeatherUiState.Ready?,
        minTirePsi: Int,
        sandTireModeEnabled: Boolean,
        batteryVolts: Float,
        hasDueMaint: Boolean,
        hasUrgentDoc: Boolean,
        isObdConnected: Boolean
    ): Quad {
        val lowTireThreshold = if (sandTireModeEnabled) 14 else 29
        return when {
            minTirePsi in 10 until lowTireThreshold -> Quad(
                "ضغط أحد الكفرات منخفض ($minTirePsi PSI) — مرّ أقرب بنشر لتعبئة الهواء قبل السرعات العالية.",
                "أقرب بنشر",
                AdvisorActionType.NAVIGATE_MAPS,
                mapOf("query" to "أقرب بنشر كفرات")
            )
            weather != null && (WeatherService.isRainOrStormCode(weather.weatherCode) ||
                (weather.upcomingWeatherCode != null && WeatherService.isRainOrStormCode(weather.upcomingWeatherCode))) -> Quad(
                "توجد أمطار حالية أو متوقعة — اترك مسافة أمان مضاعفة وتأكد من كفاءة المسّاحات.",
                "فتح الخريطة",
                AdvisorActionType.TOGGLE_MINI_MAP,
                emptyMap()
            )
            weather != null && (weather.windKmh > 35 || weather.maxUpcomingWindKmh > 35) -> Quad(
                "رياح نشطة وغبار متوقع — استخدم تدوير الهواء الداخلي للمكيف وحافظ على ثبات المقود.",
                "توقعات الجو",
                AdvisorActionType.NONE,
                emptyMap()
            )
            hasDueMaint || hasUrgentDoc -> Quad(
                "راجع جدول الصيانة والوثائق لتفادي أي تأخير أو غرامة.",
                "فتح الصيانة والوثائق",
                AdvisorActionType.OPEN_MAINTENANCE,
                emptyMap()
            )
            batteryVolts in 5f..11.89f -> Quad(
                "جهد البطارية منخفض قليلاً — تجنب تشغيل الأحمال العالية والمحرك مطفأ وافحص الدينمو.",
                "فحص OBD2",
                AdvisorActionType.RUN_OBD_SCAN,
                emptyMap()
            )
            weather != null && weather.temperatureC >= 40 -> Quad(
                "الجو حار اليوم (${weather.temperatureC}°م) — تجنب الضغط المفاجئ على المحرك أول 3 دقائق وتابع الحرارة.",
                if (isObdConnected) "فحص OBD2" else "فتح الصيانة",
                if (isObdConnected) AdvisorActionType.RUN_OBD_SCAN else AdvisorActionType.OPEN_MAINTENANCE,
                emptyMap()
            )
            else -> Quad(
                "امنح المحرك 30 ثانية لتستقر دورة الزيت ثم تحرّك بسلاسة أول كيلومترين لإطالة عمر القير والتيربو.",
                "فحص السيارة",
                AdvisorActionType.RUN_OBD_SCAN,
                emptyMap()
            )
        }
    }

    companion object {
        const val THREE_HOURS_MS = 3L * 60L * 60L * 1_000L
        private const val WEATHER_SHIFT_COOLDOWN_MS = 35L * 60L * 1_000L
        private const val WEATHER_MIN_GAP_MS = 10L * 60L * 1_000L
        private const val THERMAL_COOLDOWN_MS = 10L * 60L * 1_000L
        private const val TIRE_COOLDOWN_MS = 10L * 60L * 1_000L
        private const val DTC_COOLDOWN_MS = 15L * 60L * 1_000L
    }
}
