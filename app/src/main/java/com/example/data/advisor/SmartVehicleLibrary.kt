package com.example.data.advisor

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class SmartAdviceCategory(val id: String, val labelAr: String) {
    ALL("all", "الكل"),
    COMMUNITY_REPORTS("community_reports", "ملاحظات الملاك"),
    MAINTENANCE("maintenance", "الصيانة الدورية"),
    VEHICLE_CARE("vehicle_care", "العناية بالسيارة"),
    VEHICLE_SPECS_ISSUES("vehicle_specs_issues", "سيارتك ومشاكلها"),
    DRIVING_WEATHER("driving_weather", "القيادة والأجواء");

    companion object {
        fun fromId(id: String): SmartAdviceCategory =
            entries.firstOrNull { it.id == id } ?: VEHICLE_CARE
    }
}

data class SmartAdviceItem(
    val id: String,
    val category: SmartAdviceCategory,
    val titleAr: String,
    val shortBannerAr: String,
    val fullBodyAr: String,
    val actionHintAr: String = "",
    val isWarning: Boolean = false,
    val isAiGenerated: Boolean = false,
    val modelTag: String? = null,
    val isCommunityReport: Boolean = false,
    val verificationNoteAr: String = "",
    val generatedAtMillis: Long = 0L
)

enum class AthkarKind(val id: String, val labelAr: String) {
    EXIT_HOME("exit_home", "دعاء الخروج من المنزل"),
    RIDING("riding", "دعاء الركوب"),
    SCREEN_POWER("screen_power", "ذكر تشغيل وإطفاء الشاشة"),
    TRAVEL("travel", "دعاء السفر")
}

data class AthkarEntry(
    val id: String,
    val kind: AthkarKind,
    val titleAr: String,
    val arabicText: String,
    val spokenText: String,
    val contextNoteAr: String
)

enum class StartupAthkarPlan {
    PLAY_EXIT_HOME,
    WAIT_GPS_THEN_EXIT_OR_POWER,
    PLAY_SCREEN_POWER,
    NONE
}

object SmartVehicleLibrary {

    const val ATHKAR_SCREEN_POWER_TEXT = "بسم الله توكلت على الله"
    const val ATHKAR_EXIT_HOME_TEXT = "بسم الله توكلت على الله، ولا حول ولا قوة إلا بالله"
    const val ATHKAR_RIDING_TEXT = "سُبْحانَ الَّذِي سَخَّرَ لَنَا هَذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ، وَإِنَّا إِلَى رَبِّنَا لَمُنْقَلِبُونَ"
    const val ATHKAR_TRAVEL_TEXT = "اللهم إنا نسألك في سفرنا هذا البر والتقوى، ومن العمل ما ترضى، اللهم هون علينا سفرنا هذا واطوِ عنا بعده"
    const val HOME_RADIUS_METERS = 250.0
    const val PERIODIC_TIPS_REFRESH_INTERVAL_MS = 3L * 24L * 60L * 60L * 1_000L
    const val PERIODIC_TIPS_NEW_BATCH_COUNT = 5
    const val PERIODIC_TIPS_MIN_COUNT = 5
    const val PERIODIC_TIPS_MAX_ARCHIVE_COUNT = 45
    const val PERIODIC_TIPS_MAX_JSON_CHARS = 131_072
    const val REQUIRED_VERIFICATION_PHRASE_AR = "أرجو التأكد والبحث للتأكيد"
    const val COMMUNITY_VERIFICATION_DISCLAIMER_AR =
        "ملاحظة متكررة من تجارب ملاك السيارة على السوشال ميديا — أرجو التأكد والبحث للتأكيد ومراجعة فني مختص قبل التغيير."

    fun ensureCommunityVerificationDisclaimer(noteAr: String): String {
        val cleaned = noteAr.trim()
        return when {
            cleaned.isEmpty() -> COMMUNITY_VERIFICATION_DISCLAIMER_AR
            cleaned.contains(REQUIRED_VERIFICATION_PHRASE_AR) ||
                cleaned.contains("ارجو التاكد والبحث للتاكيد") -> cleaned
            else -> "$cleaned — $REQUIRED_VERIFICATION_PHRASE_AR"
        }
    }

    fun ensureBodyContainsVerificationPhrase(bodyAr: String): String {
        val cleaned = bodyAr.trim()
        return if (
            cleaned.contains(REQUIRED_VERIFICATION_PHRASE_AR) ||
            cleaned.contains("ارجو التاكد والبحث للتاكيد")
        ) {
            cleaned
        } else {
            "$cleaned\n\nتنبيه هام: هذه ملاحظة متكررة ومتداولة بين ملاك السيارة على السوشال ميديا — $REQUIRED_VERIFICATION_PHRASE_AR ومراجعة فني مختص أو الوكيل."
        }
    }

    fun ensureShortBannerContainsVerificationHint(shortBannerAr: String): String {
        val cleaned = shortBannerAr.trim()
        return if (
            cleaned.contains(REQUIRED_VERIFICATION_PHRASE_AR) ||
            cleaned.contains("ارجو التاكد والبحث للتاكيد")
        ) {
            cleaned
        } else {
            "$cleaned ($REQUIRED_VERIFICATION_PHRASE_AR)"
        }
    }

    fun buildPeriodicTipsVehicleKey(
        vehicleModelId: String,
        vehicleVin: String = "",
        vinMake: String = "",
        vinModel: String = "",
        vinYear: String = "",
        vehicleName: String = ""
    ): String {
        val parts = listOf(vehicleModelId, vehicleVin, vinMake, vinModel, vinYear, vehicleName)
            .map { it.trim().lowercase().replace(Regex("\\s+"), " ") }
        return parts.joinToString("|").take(140)
    }

    fun isPeriodicTipsRefreshDue(
        lastRefreshMillis: Long,
        nowMillis: Long,
        cachedVehicleKey: String,
        currentVehicleKey: String,
        cachedItemCount: Int,
        minItemCount: Int = PERIODIC_TIPS_MIN_COUNT,
        refreshIntervalMillis: Long = PERIODIC_TIPS_REFRESH_INTERVAL_MS
    ): Boolean {
        if (lastRefreshMillis <= 0L) return true
        if (cachedItemCount < minItemCount) return true
        if (currentVehicleKey.isNotBlank() && cachedVehicleKey != currentVehicleKey) return true
        if (nowMillis < lastRefreshMillis) return true
        return (nowMillis - lastRefreshMillis) >= refreshIntervalMillis
    }

    fun nextRefreshCountdownAr(
        lastRefreshMillis: Long,
        nowMillis: Long,
        refreshIntervalMillis: Long = PERIODIC_TIPS_REFRESH_INTERVAL_MS
    ): String {
        if (lastRefreshMillis <= 0L || nowMillis < lastRefreshMillis) {
            return "سيتم التحديث التلقائي فور توفر الإنترنت"
        }
        val remainingMs = refreshIntervalMillis - (nowMillis - lastRefreshMillis)
        if (remainingMs <= 0L) return "مستحق للتحديث التلقائي الآن"
        val remainingHours = (remainingMs / (60L * 60L * 1_000L)).coerceAtLeast(1L)
        return when {
            remainingHours >= 48L -> "التحديث القادم خلال ${(remainingHours + 12L) / 24L} أيام"
            remainingHours >= 24L -> "التحديث القادم خلال يوم و${remainingHours - 24L} ساعة"
            else -> "التحديث القادم خلال $remainingHours ساعة"
        }
    }

    /**
     * Merges a newly generated AI batch (5 fresh tips every 3 days, or a manual AI tip) at the top
     * while preserving all previous AI-generated tips so older advice stays in the library and
     * continues rotating periodically without duplicates.
     */
    fun mergeAccumulatedPeriodicTips(
        newBatch: List<SmartAdviceItem>,
        existingArchive: List<SmartAdviceItem>,
        maxArchiveSize: Int = PERIODIC_TIPS_MAX_ARCHIVE_COUNT
    ): List<SmartAdviceItem> {
        val seenTitles = HashSet<String>()
        val result = ArrayList<SmartAdviceItem>(maxArchiveSize.coerceAtLeast(1))
        for (item in newBatch + existingArchive) {
            val normalizedTitle = item.titleAr.trim().lowercase().replace(Regex("\\s+"), " ")
            if (normalizedTitle.isEmpty()) continue
            if (seenTitles.add(normalizedTitle)) {
                result.add(item)
                if (result.size >= maxArchiveSize) break
            }
        }
        return result
    }

    fun serializeDynamicAdviceList(items: List<SmartAdviceItem>): String {
        val arr = JSONArray()
        items.take(PERIODIC_TIPS_MAX_ARCHIVE_COUNT).forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id.take(80))
                put("categoryId", item.category.id)
                put("titleAr", item.titleAr.take(140))
                put("shortBannerAr", item.shortBannerAr.take(240))
                put("fullBodyAr", item.fullBodyAr.take(2200))
                put("actionHintAr", item.actionHintAr.take(160))
                put("isWarning", item.isWarning)
                put("isAiGenerated", item.isAiGenerated)
                put("modelTag", item.modelTag.orEmpty().take(48))
                put("isCommunityReport", item.isCommunityReport)
                put("verificationNoteAr", item.verificationNoteAr.take(260))
                put("generatedAtMillis", item.generatedAtMillis)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserializeDynamicAdviceList(rawJson: String): List<SmartAdviceItem> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || trimmed.length > PERIODIC_TIPS_MAX_JSON_CHARS) return emptyList()
        return try {
            val arr = JSONArray(trimmed)
            buildList {
                val limit = arr.length().coerceAtMost(PERIODIC_TIPS_MAX_ARCHIVE_COUNT)
                for (i in 0 until limit) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("titleAr", "").trim().take(140)
                    val shortBanner = obj.optString("shortBannerAr", "").trim().take(240)
                    val fullBody = obj.optString("fullBodyAr", "").trim().take(2200)
                    if (title.isEmpty() || shortBanner.isEmpty() || fullBody.isEmpty()) continue
                    val rawCategory = SmartAdviceCategory.fromId(obj.optString("categoryId", "vehicle_care"))
                    val isCommunity = obj.optBoolean("isCommunityReport", false) ||
                        rawCategory == SmartAdviceCategory.COMMUNITY_REPORTS
                    val finalVerification = if (isCommunity) {
                        ensureCommunityVerificationDisclaimer(obj.optString("verificationNoteAr", ""))
                    } else {
                        obj.optString("verificationNoteAr", "").trim().take(260)
                    }
                    val finalBody = if (isCommunity) {
                        ensureBodyContainsVerificationPhrase(fullBody)
                    } else {
                        fullBody
                    }
                    val finalBanner = if (isCommunity) {
                        ensureShortBannerContainsVerificationHint(shortBanner)
                    } else {
                        shortBanner
                    }
                    add(
                        SmartAdviceItem(
                            id = obj.optString("id", "ai_periodic_$i").trim().ifBlank { "ai_periodic_$i" },
                            category = if (rawCategory == SmartAdviceCategory.ALL) SmartAdviceCategory.VEHICLE_CARE else rawCategory,
                            titleAr = title,
                            shortBannerAr = finalBanner,
                            fullBodyAr = finalBody,
                            actionHintAr = obj.optString("actionHintAr", "").trim().take(160),
                            isWarning = obj.optBoolean("isWarning", false),
                            isAiGenerated = obj.optBoolean("isAiGenerated", true),
                            modelTag = obj.optString("modelTag", "").trim().ifBlank { null },
                            isCommunityReport = isCommunity,
                            verificationNoteAr = finalVerification,
                            generatedAtMillis = obj.optLong("generatedAtMillis", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    val athkarEntries: List<AthkarEntry> = listOf(
        AthkarEntry(
            id = "athkar_exit_home",
            kind = AthkarKind.EXIT_HOME,
            titleAr = "دعاء الخروج من المنزل",
            arabicText = ATHKAR_EXIT_HOME_TEXT,
            spokenText = ATHKAR_EXIT_HOME_TEXT,
            contextNoteAr = "يظهر تلقائياً عند تشغيل الشاشة إذا كانت السيارة متوقفة عند موقع المنزل المحفوظ"
        ),
        AthkarEntry(
            id = "athkar_screen_toggle",
            kind = AthkarKind.SCREEN_POWER,
            titleAr = "ذكر تشغيل وإطفاء الشاشة",
            arabicText = ATHKAR_SCREEN_POWER_TEXT,
            spokenText = ATHKAR_SCREEN_POWER_TEXT,
            contextNoteAr = "يُقرأ صوتياً ويظهر عند تشغيل الشاشة وإطفائها"
        ),
        AthkarEntry(
            id = "athkar_riding",
            kind = AthkarKind.RIDING,
            titleAr = "دعاء الركوب",
            arabicText = ATHKAR_RIDING_TEXT,
            spokenText = "سبحان الذي سخر لنا هذا وما كنا له مقرنين وإنا إلى ربنا لمنقلبون",
            contextNoteAr = "سنة عند ركوب السيارة وبداية المشوار"
        ),
        AthkarEntry(
            id = "athkar_travel",
            kind = AthkarKind.TRAVEL,
            titleAr = "دعاء السفر والخطوط الطويلة",
            arabicText = ATHKAR_TRAVEL_TEXT,
            spokenText = ATHKAR_TRAVEL_TEXT,
            contextNoteAr = "يُستحب قراءته عند السفر خارج المدينة"
        )
    )

    private val commonItems: List<SmartAdviceItem> = listOf(
        SmartAdviceItem(
            id = "care_turbo_cooldown",
            category = SmartAdviceCategory.VEHICLE_CARE,
            titleAr = "تبريد التيربو بعد المشاوير الطويلة",
            shortBannerAr = "انتظر 45 ثانية قبل إطفاء المحرك بعد السفر أو البر لحماية التيربو",
            fullBodyAr = "بعد القيادة بسرعة عالية أو صعود العقبات والطعوس، تكون حرارة شاحن التيربو مرتفعة جداً. إطفاء المحرك فوراً يوقف دوران الزيت داخل محور التيربو وقد يؤدي إلى تفحم الزيت وتآكل المحاور مع الوقت.\n\nالطريقة الصحيحة: اترك المحرك يعمل على السرعة الخاملة (Idle) مدة 45 إلى 60 ثانية قبل إطفائه، أو قد بهدوء في آخر دقيقتين قبل التوقف.",
            actionHintAr = "التزام يومي بعد الخطوط الطويلة والتطعيس"
        ),
        SmartAdviceItem(
            id = "maint_oil_discipline",
            category = SmartAdviceCategory.MAINTENANCE,
            titleAr = "الالتزام بموعد زيت المحرك والفلتر",
            shortBannerAr = "الالتزام بموعد الزيت التخليقي يحمي التيربو والحساسات من الترسبات",
            fullBodyAr = "محركات التيربو والحقن المباشر تعتمد على نظافة الزيت لتبريد البساتم وتزييت التيربو والـ VVT.\n\nاحرص على استخدام زيت تخليقي بالكامل (Full Synthetic) مطابق للزوجة الموصى بها (عادة 5W-30 أو 0W-20 حسب كتيب سيارتك) مع تغيير فلتر الزيت الأصلي في كل تبديلة، ولا تؤخر الصيانة في الأجواء الحارة والزحام لأن ساعات عمل المحرك في التوقف تستهلك الزيت حتى لو لم تزد الكيلومترات.",
            actionHintAr = "فحص وتبديل كل 7,000 – 10,000 كم"
        ),
        SmartAdviceItem(
            id = "maint_gearbox_fluid",
            category = SmartAdviceCategory.MAINTENANCE,
            titleAr = "زيت القير ليس مدى الحياة",
            shortBannerAr = "تبديل زيت القير والفلتر كل 50–60 ألف كم يمنع نتعة القير وارتفاع حرارته",
            fullBodyAr = "كثير من الوكالات تذكر أن زيت القير لا يحتاج تغيير، لكن في الأجواء الحارة والقيادة في الزحام أو الطرق الوعرة يفقد الزيت لزوجته وخواصه التبريدية.\n\nالتبديل المنتظم (تصريف وتعبئة بالزيت الأصلي المعتمد) كل 50,000 إلى 60,000 كم يحافظ على نعومة التبديلات ويطيل عمر الكلتشات وصمامات البودي فالف.",
            actionHintAr = "مراجعة دورية كل 50,000 – 60,000 كم"
        ),
        SmartAdviceItem(
            id = "care_tire_pressure_heat",
            category = SmartAdviceCategory.VEHICLE_CARE,
            titleAr = "ضغط الإطارات وحرارتها في السفر",
            shortBannerAr = "قِس ضغط الإطارات وهي باردة واضبطه حول 33–36 PSI لتوفير الوقود والأمان",
            fullBodyAr = "انخفاض ضغط الإطارات يرفع حرارة الجدار الجانبي للإطار وقد يسبب انفجاراً مفاجئاً على الخطوط السريعة، كما يزيد استهلاك الوقود ويُتلف حواف النقشة.\n\nتذكر أن الضغط يرتفع طبيعياً 3 إلى 4 PSI بعد القيادة، لذا اضبط الضغط والإطارات باردة صباحاً، وتفقد الإطار الاحتياطي (الاستبنة) كل شهرين.",
            actionHintAr = "الفحص صباحاً قبل السفر وكل أسبوعين"
        ),
        SmartAdviceItem(
            id = "maint_cooling_system",
            category = SmartAdviceCategory.MAINTENANCE,
            titleAr = "نظام التبريد وماء الرديتر الأصلي",
            shortBannerAr = "لا تضف ماءً عادياً للرديتر أبداً — استخدم سائل تبريد أصلي لحماية الطرمبة",
            fullBodyAr = "الماء العادي يسبب صدأً وتكلسات داخل مجاري الألمنيوم في رأس المحرك ومبرد القير ويغلي عند حرارة أقل.\n\nافحص مستوى القربة والليات دورياً قبل الصيف، واغسل شبك الرديتر بالهواء أو الماء اللطيف لإزالة الأتربة والحشرات التي تمنع مرور الهواء، وبدّل ماء الرديتر بالكامل حسب الجدول الموصى به.",
            actionHintAr = "تبديل كامل كل 60,000 كم أو سنتين"
        ),
        SmartAdviceItem(
            id = "care_fuel_system",
            category = SmartAdviceCategory.VEHICLE_CARE,
            titleAr = "حماية البخاخات وطرمبة الوقود",
            shortBannerAr = "لا تترك خزان الوقود ينخفض دائماً عن الربع لتبريد طرمبة البنزين",
            fullBodyAr = "طرمبة الوقود داخل التانكي تعتمد على البنزين نفسه لتبريدها وتقليل سحب الرواسب من القاع.\n\nالاستمرار في القيادة على اللمبة البرتقالية يرفع حرارة الطرمبة ويقصر عمرها. التزم أيضاً بدرجة الأوكتان الموصى بها لمحركك لمنع الصرقعة (Knock) وتراكم الكربون.",
            actionHintAr = "التعبئة عند الربع قبل اللمبة"
        ),
        SmartAdviceItem(
            id = "care_battery_health",
            category = SmartAdviceCategory.VEHICLE_CARE,
            titleAr = "إطالة عمر البطارية في الحر",
            shortBannerAr = "الجهد الطبيعي أثناء عمل المحرك 13.7–14.5 فولت — راقبه قبل ضعف التشغيل",
            fullBodyAr = "الحرارة المرتفعة تسرّع تبخر وتلف خلايا البطارية. إذا لاحظت أن الجهد قبل التشغيل أقل من 12.1V أو أن القراءة أثناء المشي تهبط عن 13.2V فهذا مؤشر مبكر على ضعف البطارية أو الدينمو.\n\nتأكد أيضاً من نظافة أصابع البطارية وشدّها وتفادي تشغيل الشاشة والمكيف طويلاً والسيارة مطفأة.",
            actionHintAr = "مراقبة الفولت من صفحة السيارة"
        ),
        SmartAdviceItem(
            id = "maint_brake_fluid_pads",
            category = SmartAdviceCategory.MAINTENANCE,
            titleAr = "الفحمات وزيت الفرامل",
            shortBannerAr = "زيت الفرامل يمتص الرطوبة كل سنتين — تغييره يمنع إسفنجية الدعسة",
            fullBodyAr = "مع الوقت يمتص زيت الفرامل رطوبة الجو فتقل درجة غليانه، وعند الكبح المتكرر في النزول الطويل قد تفقد الفرامل استجابتها الحادة.\n\nافحص سماكة الفحمات والهوبات مع كل تبديلة زيت وتأكد من تبديل زيت الفرامل (DOT 4) كل سنتين أو 40,000 كم.",
            actionHintAr = "فحص كل 10,000 كم وتبديل الزيت كل سنتين"
        ),
        SmartAdviceItem(
            id = "weather_dust_filter",
            category = SmartAdviceCategory.DRIVING_WEATHER,
            titleAr = "العناية بفلاتر الهواء والمكيف بعد الغبار",
            shortBannerAr = "بعد موجات الغبار نفّض فلتر هواء المحرك والمكيف لثبات العزم والتبريد",
            fullBodyAr = "انسداد فلتر هواء المحرك يخنق السحب ويرفع صرفية البنزين ويجهد التيربو، بينما انسداد فلتر المكيف يضعف دفع الهواء ويرهق الكمبروسر.\n\nبعد العواصف الرملية أو الرحلات البرية، افحص الفلترين واستبدلهما إذا كانا متسخين بشدة ولا تكتفِ بالنفخ المتكرر الذي يوسع مسام الفلتر.",
            actionHintAr = "فحص فوري بعد الغبار والبر"
        ),
        SmartAdviceItem(
            id = "weather_rain_safety",
            category = SmartAdviceCategory.DRIVING_WEATHER,
            titleAr = "القيادة الآمنة في المطر وتجمعات المياه",
            shortBannerAr = "في المطر ضاعف مسافة الأمان وتجنب الفرامل المفاجئة أو السرعة على البرك",
            fullBodyAr = "بداية هطول المطر تخلط الغبار وبقايا الزيوت على الإسفلت فتصبح الطريق أكثر انزلاقاً. خفف السرعة تدريجياً، وتجنب الدخول السريع في تجمعات المياه العميقة التي قد تسبب انزلاقاً مائياً (Hydroplaning) أو تدخل الماء إلى سحب الهواء وحساسات الدفع الرباعي.",
            actionHintAr = "حافظ على عمق نقشة إطارات سليم"
        ),
        SmartAdviceItem(
            id = "weather_heat_alert",
            category = SmartAdviceCategory.DRIVING_WEATHER,
            titleAr = "التعامل مع الحرارة الصيفية العالية",
            shortBannerAr = "في الحر الشديد راقب حرارة المكينة والقير وتجنب التوقف الطويل والمكيف يعمل",
            fullBodyAr = "عند تجاوز الحرارة الخارجية 43°C تزداد الأحمال على الرديتر والمروحة ومبرد القير. إذا اضطررت للتوقف فترات طويلة، راقب عداد الحرارة من الشريط السفلي، وتأكد أن جميع أغطية الرديتر والليات محكمة ولا توجد روائح تهريب.",
            actionHintAr = "مراقبة فورية من التنبيهات الحرارية"
        ),
        SmartAdviceItem(
            id = "specs_normal_engine_temp",
            category = SmartAdviceCategory.VEHICLE_CARE,
            titleAr = "درجة حرارة المكينة الطبيعية ومتى تتوقف فوراً",
            shortBannerAr = "الحرارة الطبيعية للمحرك غالباً 85°C – 100°C وتجاوز 105°C يتطلب التوقف والفحص",
            fullBodyAr = "في معظم السيارات الحديثة يكون النطاق الطبيعي لحرارة سائل تبريد المحرك بين 85 و98 درجة مئوية (وقد تصل إلى 102–104°C في بعض محركات الأنظمة المضغوطة مثل جيب شيروكي).\n\nإذا تجاوزت الحرارة 105°C أثناء السير أو لاحظت صعوداً مستمراً: أطفئ المكيف فوراً، خفّف الحمل وتوقف بمكان آمن، ولا تفتح غطاء الرديتر والمحرك ساخن أبداً لتجنب الحروق.",
            actionHintAr = "راقب القراءة الطبيعية لسيارتك باستمرار"
        ),
        SmartAdviceItem(
            id = "specs_normal_gearbox_temp",
            category = SmartAdviceCategory.VEHICLE_CARE,
            titleAr = "درجة حرارة القير الطبيعية وحد الخطر",
            shortBannerAr = "حرارة القير الطبيعية 70°C – 95°C — تجاوز 108°C يضعف الزيت بسرعة",
            fullBodyAr = "يعمل ناقل الحركة الأوتوماتيكي بأفضل كفاءة عندما تكون حرارة زيته بين 70°C و95°C. عند صعود العقبات أو التطعيس في الصيف قد ترتفع نحو 100–105°C مؤقتاً.\n\nقاعدة ميكانيكية معتمدة: كل ارتفاع زائد فوق 110°C يسرّع أكسدة زيت القير ويؤدي لاهتراء الكلتشات. إذا ارتفعت حرارة القير: هدّئ السرعة أو توقف لدقائق والمحرك يعمل على P أو N لتبريد الزيت عبر المبرد.",
            actionHintAr = "لا تطفئ المحرك فوراً إذا كان القير ساخناً"
        ),
        SmartAdviceItem(
            id = "specs_tire_placard_rotation",
            category = SmartAdviceCategory.MAINTENANCE,
            titleAr = "ضغط الكفرات الموصى به وتدوير الإطارات",
            shortBannerAr = "تدوير الإطارات كل 10,000 كم والالتزام بضغط ملصق باب السائق يضاعف عمرها",
            fullBodyAr = "الضغط الأدق لسيارتك مسجل دائماً على ملصق الوكيل في إطار باب السائق (ويكون غالباً بين 32 و36 PSI بارداً حسب مقاس الجنط والحمولة).\n\nتدوير الإطارات (تبديل الأمامي بالخلفي حسب نمط الدفع) مع ترصيص وميزان الأذرعة كل 10,000 كم يمنع المسحية غير المنتظمة ويحافظ على ثبات السيارة وهدوء الطريق.",
            actionHintAr = "تدوير وميزان كل 10,000 كم"
        ),
        SmartAdviceItem(
            id = "maint_spark_plugs_coils",
            category = SmartAdviceCategory.MAINTENANCE,
            titleAr = "البواجي والكويلات واستقرار العزم والصرفية",
            shortBannerAr = "تأخير تغيير البواجي يرفع صرفية البنزين ويضعف الكويلات ويسبب تفتفة",
            fullBodyAr = "البواجي مسؤولة عن شرارة الاحتراق المثالية داخل المحرك. عند تآكل رأس البوجي تتسع الفتحة فيبذل الكويل جهداً مضاعفاً قد يؤدي لتلفه، وتلاحظ تفتفة عند التوقف أو زيادة واضحة في استهلاك البنزين.\n\nالتزم بنوع البواجي الأصلي الموصى به (إيريديوم غالباً) كل 40,000 كم لمحركات التيربو أو 60,000–80,000 كم لمحركات التنفس الطبيعي.",
            actionHintAr = "فحص وتغيير حسب جدول الوكيل"
        ),
        SmartAdviceItem(
            id = "maint_belts_hoses_summer",
            category = SmartAdviceCategory.MAINTENANCE,
            titleAr = "فحص السيور والليات قبل الصيف والسفر",
            shortBannerAr = "تشقق سير المكينة أو انتفاخ لي الرديتر قد يوقف السيارة فجأة في الخط",
            fullBodyAr = "حرارة الصيف العالية تجفف المطاط مع مرور السنوات. قبل السفر الطويل افتح الكبوت وتفقد بصرياً:\n1. سير المكينة (عدم وجود تشققات أو تآكل أو صفير).\n2. ليات الرديتر (عدم وجود انتفاخ أو تكلسات بيضاء/ملونة عند القفزان).\n3. مستوى زيت الفرامل وماء المساحات وسلامة البطارية.",
            actionHintAr = "فحص بصري سريع قبل كل سفر"
        ),
        SmartAdviceItem(
            id = "care_ac_compressor_tips",
            category = SmartAdviceCategory.VEHICLE_CARE,
            titleAr = "حماية كمبروسر المكيف وثبات التبريد في الظهر",
            shortBannerAr = "أطفئ المكيف قبل إطفاء المحرك وافتح النوافذ دقيقة عند الركوب في الشمس",
            fullBodyAr = "عند ركوب السيارة بعد وقوفها في الشمس، افتح النوافذ دقيقة واحدة مع تشغيل المروحة لطرد الهواء الساخن جداً قبل إغلاقها وتشغيل التبريد، فذلك يقلل الحمل الحراري على الكمبروسر.\n\nواحرص على تنظيف رديتر المكيف الأمامي وتغيير فلتر المكيف كل 15,000–20,000 كم لضمان تبريد قوي ومنع تجمد الثلاجة.",
            actionHintAr = "تغيير فلتر المكيف كل 15–20 ألف كم"
        )
    )

    private val havalH9Items: List<SmartAdviceItem> = listOf(
        SmartAdviceItem(
            id = "h9_community_coolant_elbow",
            category = SmartAdviceCategory.COMMUNITY_REPORTS,
            titleAr = "ملاحظة ملاك هافال H9: كوع الماء البلاستيكي خلف المكينة",
            shortBannerAr = "ملاحظة متكررة من ملاك H9: تفقد كوع الماء البلاستيكي خلف المكينة لتفادي الكسر والتهريب (أرجو التأكد والبحث للتأكيد)",
            fullBodyAr = "من أكثر الملاحظات المتكررة التي أجمع عليها ملاك هافال H9 (خصوصاً موديلات 2020–2022) في مجموعات الملاك والسوشال ميديا أن «كوع الماء البلاستيكي خلف المكينة» (موصل لي التبريد الخلفي) قد يجف أو يتشقق مع حرارة الصيف العالية وكثرة الاستخدام، مما يسبب تهريب ماء رديتر مفاجئ وارتفاع حرارة المحرك.\n\nما يفعله كثير من الملاك وقائياً: فحص منطقة خلف المحرك وأسفله عند كل صيانة للبحث عن آثار تكلّس أو تهريب، وتغيير الكوع البلاستيكي وقائياً عند الممشى المتوسط أو الترقية لقطعة ألمنيوم/مقوّاة متى ما توفرت بمواصفة مطابقة لدى فني موثوق.\n\nتنبيه هام: هذه ملاحظة متكررة ومتداولة من تجارب ملاك السيارة على السوشال ميديا — أرجو التأكد والبحث للتأكيد ومراجعة فني مختص أو الوكيل قبل التغيير.",
            actionHintAr = "فحص كوع الماء خلف المكينة دورياً • أرجو التأكد والبحث للتأكيد",
            isWarning = true,
            isCommunityReport = true,
            verificationNoteAr = COMMUNITY_VERIFICATION_DISCLAIMER_AR
        ),
        SmartAdviceItem(
            id = "h9_community_intercooler_clamps",
            category = SmartAdviceCategory.COMMUNITY_REPORTS,
            titleAr = "ملاحظة ملاك هافال H9: قفزان ليات التيربو والإنتركولر",
            shortBannerAr = "ملاحظة متكررة من ملاك H9: تفقد إحكام قفزان ليات التيربو بعد البر والحر (أرجو التأكد والبحث للتأكيد)",
            fullBodyAr = "أشار عدد من ملاك هافال H9 في قروبات السوشال ميديا إلى أن قفزان ليات الإنتركولر والتيربو قد ترتخي قليلاً مع الاهتزازات في الطرق الوعرة ودورات الحرارة، ما يسبب صفير هواء خفيف أو ضعفاً ملحوظاً في العزم أو إضاءة لمبة المكينة.\n\nالفحص الوقائي السريع عند تبديل الزيت والتأكد من شد القفزان وسلامة الليات يجنبك هذا العطل البسيط.\n\nتنبيه هام: هذه ملاحظة متكررة من تجارب ملاك السيارة على السوشال ميديا — أرجو التأكد والبحث للتأكيد ومراجعة فني مختص.",
            actionHintAr = "فحص شد قفزان التيربو مع الصيانة • أرجو التأكد والبحث للتأكيد",
            isWarning = false,
            isCommunityReport = true,
            verificationNoteAr = COMMUNITY_VERIFICATION_DISCLAIMER_AR
        ),
        SmartAdviceItem(
            id = "h9_zf8hp_service",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "هافال H9: ميزة قير ZF 8 سرعات وصيانته الذهبية",
            shortBannerAr = "قير ZF 8HP في H9 من أقوى القيور — حافظ عليه بتغيير زيته كل 55–60 ألف كم",
            fullBodyAr = "من أبرز نقاط قوة هافال H9 وجود ناقل الحركة الألماني ZF 8HP المعروف بصلابته وسرعة استجابته في الخط والبر.\n\nلتتجنب مشكلة تأخر التبديل أو ارتفاع حرارة القير مع الزمن: استخدم زيت ZF Lifeguard 8 الأصلي أو المكافئ المعتمد، وبدّل الزيت مع الكارتير/الفلتر كل 55,000 إلى 60,000 كم، واحرص على معايرة مستوى الزيت بدقة عند حرارة القير بين 35 و45 درجة مئوية.",
            actionHintAr = "زيت ZF Lifeguard 8 كل 55–60 ألف كم"
        ),
        SmartAdviceItem(
            id = "h9_4wd_diff_oil",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "هافال H9: الدبل والدفرنس وتجنب طقة التحويل",
            shortBannerAr = "شغّل الدبل (4L/الرمال) مرة شهرياً على أرض رملية ولا تستخدمه على الإسفلت الجاف",
            fullBodyAr = "تتمتع هافال H9 بنظام دفع رباعي ذكي (BorgWarner) مع دبل ثقيل وقفل دفرنس خلفي يمنحها قدرة ممتازة في الرمال.\n\nنقاط مهمة تتجنب بها الأعطال:\n1. لا تشغّل الدبل الثقيل 4L أو الدفلوك على الأسفلت الجاف أبداً حتى لا تتلف التروس والعكوس.\n2. عند تحويل القير إلى 4L توقف تماماً وضع القير على N أولاً.\n3. بدّل زيوت الدفرنس الأمامي والخلفي والدبل (Transfer Case) كل 40,000 كم خصوصاً بعد التطعيس أو عبور المياه.",
            actionHintAr = "تغيير زيوت الدبل والدفرنس كل 40,000 كم"
        ),
        SmartAdviceItem(
            id = "h9_octane_turbo_gdi",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "هافال H9: محرك 2.0T الحقن المباشر والبنزين المناسب",
            shortBannerAr = "استخدم بنزين 95 في H9 لتقليل الكربون والحفاظ على عزم التيربو واستقراره",
            fullBodyAr = "محرك هافال H9 سعة 2.0 لتر تيربو بحقن مباشر يولد عزماً قوياً على دورات منخفضة، لكن محركات التيربو GDI حساسة لجودة الوقود في الأجواء الحارة.\n\nلتجنب تفتفة المحرك أو الصرقعة أو انسداد البخاخات: التزم ببنزين 95 قدر الإمكان، ونظّف ثروتل الهواء، وتأكد من إحكام خراطيم التيربو والإنتركولر بعد أعمال الصيانة، وتغيير البواجي الإيريديوم في موعدها (كل 40,000 كم تقريباً).",
            actionHintAr = "بنزين 95 + بواجي كل 40,000 كم"
        ),
        SmartAdviceItem(
            id = "h9_intercooler_sand",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "هافال H9: تنظيف الإنتركولر والرديتر بعد البر",
            shortBannerAr = "بعد التطعيس بالـ H9 نظّف شبك الرديتر والإنتركولر والبطانة لحماية الحرارة",
            fullBodyAr = "أثناء السير في الرمال الناعمة أو الطين، يتراكم الغبار بين شرائح الرديتر ومبرد التيربو (الإنتركولر) في مقدمة هافال H9.\n\nهذا التراكم هو السبب الأكثر شيوعاً لارتفاع حرارة الماء أو القير في الصيف! اغسل المقدمة بضغط ماء معتدل (وليس قوي جداً حتى لا تنثني الزعانف) وتفقد مسامير الصاجات السفلية والبطانات بعد كل رحلة برية.",
            actionHintAr = "فحص وتنظيف الشبك بعد كل كشتة"
        ),
        SmartAdviceItem(
            id = "h9_sunroof_electronics",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "هافال H9: فتحة السقف والحساسات الإلكترونية",
            shortBannerAr = "نظّف مجاري تصريف فتحة السقف وتفقد الحساسات بعد الغسيل لمنع تسرب المياه",
            fullBodyAr = "تضم هافال H9 تجهيزات فاخرة مثل فتحة السقف البانورامية والرادار والكاميرات المحيطية.\n\nلتفادي أعطال غير متوقعة: اطلب نفخ مجاري تصريف فتحة السقف بهواء خفيف قبل موسم الأمطار، وامسح عدسات الكاميرات وحساس الرادار الأمامي من الطين والملح عند ظهور تنبيه مساعد القيادة.",
            actionHintAr = "صيانة وقائية قبل موسم الأمطار"
        )
    )

    private val pradoItems: List<SmartAdviceItem> = listOf(
        SmartAdviceItem(
            id = "prado_community_heater_t_connectors",
            category = SmartAdviceCategory.COMMUNITY_REPORTS,
            titleAr = "ملاحظة ملاك برادو: وصلات وقسامات لي ماء المكيف الحار البلاستيكية",
            shortBannerAr = "ملاحظة متكررة من ملاك برادو: تفقد قسامات ماء الرديتر البلاستيكية مع الممشى العالي (أرجو التأكد والبحث للتأكيد)",
            fullBodyAr = "يتداول عدد من ملاك تويوتا برادو في مجموعات السوشال ميديا ملاحظة حول جفاف وتشقق قسامات (T-Connectors) ليات الماء البلاستيكية القريبة من صدر المكينة بعد سنوات طويلة من الحر، ويوصي بعضهم بفحصها بصرياً عند كل صيانة وتبديلها وقائياً قبل السفر.\n\nتنبيه هام: هذه ملاحظة متكررة من تجارب ملاك السيارة على السوشال ميديا — أرجو التأكد والبحث للتأكيد ومراجعة فني مختص.",
            actionHintAr = "فحص وصلات ليات التبريد • أرجو التأكد والبحث للتأكيد",
            isWarning = true,
            isCommunityReport = true,
            verificationNoteAr = COMMUNITY_VERIFICATION_DISCLAIMER_AR
        ),
        SmartAdviceItem(
            id = "prado_4wd_exercise",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "تويوتا برادو: تفعيل الدبل دورياً وصيانة الأكتويتر",
            shortBannerAr = "شغّل الدبل (4L) بضع دقائق شهرياً على رمل مستوٍ لمنع جمود حساس وموتور الدبل",
            fullBodyAr = "يشتهر تويوتا برادو باعتماديته العالية وشاسيه السُّلم القوي، لكن من المشاكل الشائعة عند إهمال الدبل فترات طويلة تعلّق موتور الدبل (Actuator) أو تأخر التعشيق.\n\nعشّق الدبل الثقيل بضع مئات من الأمتار شهرياً على طريق ترابي مستقيم، وبدّل زيوت الدفرنسات والدبل كل 40,000–50,000 كم.",
            actionHintAr = "تشغيل الدبل شهرياً للحفاظ على سلاسته"
        ),
        SmartAdviceItem(
            id = "prado_cooling_kdss",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "تويوتا برادو: طرمبة الماء وصيانة أسفل الهيكل",
            shortBannerAr = "تفقد طرمبة الماء ومبرد القير ونظّف أسفل الشاصي بعد البر والطرق المالحة",
            fullBodyAr = "للحفاظ على اعتمادية برادو لعشرات السنين: راقب آثار سائل التبريد الوردي (Toyota SLLC) حول طرمبة الماء والليات عند الصيانات الدورية، واغسل الشاصي ومجمّع KDSS (إن وجد) من الطين والملح حتى لا تتصلب الصمامات.",
            actionHintAr = "فحص التبريد والشاصي كل صيانة"
        ),
        SmartAdviceItem(
            id = "prado_atf_fuel_filter",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "تويوتا برادو: زيت القير WS وصفاية البنزين",
            shortBannerAr = "بدّل زيت قير برادو (Toyota ATF WS) كل 50–60 ألف كم وصفاية البنزين كل 60–80 ألف كم",
            fullBodyAr = "ناقل حركة برادو (6 سرعات) عملي جداً لكنه يتعرض لحرارة عالية في البر والزحام. تبديل زيت القير الأصلي Toyota ATF WS (تصريف وتعبئة) كل 50,000–60,000 كم يمنع خشونة التبديلات.\n\nكما أن تغيير صفاية البنزين وتنظيف الثروتل وحساس الهواء (MAF) يحافظان على نشاط العزم وانخفاض صرفية الوقود.",
            actionHintAr = "Toyota ATF WS كل 50–60 ألف كم"
        ),
        SmartAdviceItem(
            id = "prado_suspension_alignment",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "تويوتا برادو: جلد المقصات وضغط الكفرات في البر",
            shortBannerAr = "حافظ على ضغط الكفرات 32–35 PSI على الإسفلت وتفقد جلد المقصات والمساعدات بعد البر",
            fullBodyAr = "وزن برادو المرتفع واستخدامه في الطرق الوعرة يضعان حملاً على جلد المقصات ومسامير التوازن والركب السفلية.\n\nالتزم بضغط الكفرات الموصى به على ملصق باب السائق (غالباً 32–35 PSI بارداً)، وأعد نفخ الإطارات فوراً بعد الخروج من الرمل لحماية الجوانب والجنوط.",
            actionHintAr = "فحص العضلات والميزان كل 20,000 كم"
        )
    )

    private val kiaOptimaItems: List<SmartAdviceItem> = listOf(
        SmartAdviceItem(
            id = "optima_community_oil_and_coupler",
            category = SmartAdviceCategory.COMMUNITY_REPORTS,
            titleAr = "ملاحظة ملاك كيا أوبتيما: معايرة نقص زيت GDI ونجمة الدركسون",
            shortBannerAr = "ملاحظة متكررة من ملاك أوبتيما: راقب عيار الزيت كل 2,000 كم وتفقد نجمة الدركسون (أرجو التأكد والبحث للتأكيد)",
            fullBodyAr = "يتكرر بين ملاك كيا أوبتيما على السوشال ميديا التنبيه بضرورة معايرة مستوى زيت محرك GDI دورياً كل 2,000 كم خصوصاً في الصيف، مع التحقق من تحديثات الوكالة لنظام الحماية (KSDS)، إضافةً إلى فحص نجمة الدركسون عند سماع طقة خفيفة.\n\nتنبيه هام: هذه ملاحظة متكررة من تجارب ملاك السيارة على السوشال ميديا — أرجو التأكد والبحث للتأكيد ومراجعة فني مختص.",
            actionHintAr = "معايرة الزيت دورياً • أرجو التأكد والبحث للتأكيد",
            isWarning = true,
            isCommunityReport = true,
            verificationNoteAr = COMMUNITY_VERIFICATION_DISCLAIMER_AR
        ),
        SmartAdviceItem(
            id = "optima_gdi_oil_care",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "كيا أوبتيما: زيت محرك GDI وتنظيف البخاخات",
            shortBannerAr = "استخدم زيت تخليقي أصلي 5W-30 وغيره بانتظام كل 5–7 آلاف كم لحماية محرك أوبتيما",
            fullBodyAr = "محركات كيا أوبتيما (2.4L GDI / 2.0L) حساسة جداً لنظافة الزيت ومستواه، خاصة في الصيف والزحام.\n\nللحفاظ على هدوء المحرك ومنع التكتكة أو نقص الزيت: استخدم زيتاً تخليقياً بالكامل معتمداً (5W-30 API SP) مع فلتر زيت أصلي من الوكالة، وعاير مستوى الزيت كل 2,000 كم، مع تنظيف البوابة (الثروتل) دورياً.",
            actionHintAr = "زيت تخليقي أصلي + معايرة منتظمة"
        ),
        SmartAdviceItem(
            id = "optima_panoramic_roof_care",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "كيا أوبتيما: صيانة السقف البانورامي والجلد",
            shortBannerAr = "شحّم مجاري السقف البانورامي ونظّف جلد الربل كل 6 شهور لمنع صوت الهواء أو التعليق",
            fullBodyAr = "السقف البانورامي في كيا أوبتيما يمنح السيارة طابعاً فاخراً، لكن الغبار والحرارة العالية تجفف ربل السقف ومجاري الحركة.\n\nنظّف مجاري السقف بقطعة قماش ناعمة وضع شحماً سيليكونياً مخصصاً كل 6 أشهر للحفاظ على سلاسة الفتح والإغلاق ومنع أصوات الهواء على الطرق السريعة.",
            actionHintAr = "تشحيم وتنظيف كل 6 شهور"
        ),
        SmartAdviceItem(
            id = "optima_steering_coupler",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "كيا أوبتيما: نجمة الدركسون وزيت القير SP-IV",
            shortBannerAr = "إذا سمعت طقة خفيفة في الدركسون فهي غالباً نجمة الدركسون (الربلة) وتصليحها بسيط",
            fullBodyAr = "من النقاط المعروفة في كيا أوبتيما تآكل «نجمة الدركسون» (Steering Coupler) مع الحرارة والسنوات مما يسبب طقة أو فضاوة خفيفة عند لف المقود، وتبديلها بقطعة أصلية غير مكلف ويعيد إحكام التوجيه فوراً.\n\nولناقل الحركة، التزم بزيت Hyundai/Kia ATF SP-IV الأصلي كل 50,000–60,000 كم.",
            actionHintAr = "فحص الدركسون + زيت قير SP-IV"
        ),
        SmartAdviceItem(
            id = "optima_ac_cooling_care",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "كيا أوبتيما: بلف الكمبروسر وثبات حرارة المحرك",
            shortBannerAr = "الحرارة الطبيعية لأوبتيما 88–98°C — نظّف رديتر المكيف والمحرك لثبات التبريد صيفاً",
            fullBodyAr = "في أجواء الصيف الحارة، تأكد من نظافة شبك الرديتر الأمامي وعمل مراوح التبريد بالسرعتين بشكل سليم. إذا ضعف تبريد المكيف عند الوقوف فقط، فغالباً السبب اتساخ المكثف الأمامي أو بلف الكمبروسر الإلكتروني وليس الكمبروسر كاملاً.",
            actionHintAr = "فحص المراوح وتنظيف المكثف قبل الصيف"
        )
    )

    private val jeepCherokeeItems: List<SmartAdviceItem> = listOf(
        SmartAdviceItem(
            id = "jeep_community_oil_cooler_housing",
            category = SmartAdviceCategory.COMMUNITY_REPORTS,
            titleAr = "ملاحظة ملاك جيب شيروكي: كرسي مبرد وفلتر الزيت البلاستيكي",
            shortBannerAr = "ملاحظة متكررة من ملاك شيروكي: تفقد كرسي مبرد الزيت من الترشيح في محركات V6 (أرجو التأكد والبحث للتأكيد)",
            fullBodyAr = "يُجمع العديد من ملاك جيب شيروكي (خاصة محرك 3.2L Pentastar V6) في مجموعات الملاك والسوشال ميديا على ضرورة فحص كرسي فلتر ومبرد الزيت البلاستيكي بحثاً عن ترشيح زيت أو ماء في وادي المكينة، كما يتجه كثير منهم للترقية لنسخة ألمنيوم معتمدة عند التلف.\n\nتنبيه هام: هذه ملاحظة متكررة من تجارب ملاك السيارة على السوشال ميديا — أرجو التأكد والبحث للتأكيد ومراجعة فني مختص.",
            actionHintAr = "فحص كرسي مبرد الزيت عند الصيانة • أرجو التأكد والبحث للتأكيد",
            isWarning = true,
            isCommunityReport = true,
            verificationNoteAr = COMMUNITY_VERIFICATION_DISCLAIMER_AR
        ),
        SmartAdviceItem(
            id = "jeep_cherokee_zf9_care",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "جيب شيروكي: قير 9 سرعات ونظام الدفع الرباعي",
            shortBannerAr = "بدّل زيت قير جيب شيروكي ZF 9HP بالزيت الأصلي Mopar كل 60 ألف كم لسلاسة التبديل",
            fullBodyAr = "يعتمد جيب شيروكي KL على ناقل حركة أوتوماتيكي ZF من 9 سرعات ونظام دفع رباعي ذكي (Selec-Terrain).\n\nلتجنب نتعة التبديلات أو تأخر التعشيق: التزم بتبديل زيت القير بالزيت الأصلي المعتمد (Mopar 8&9 Speed ATF) وتحديث برمجة وحدة التحكم (TCM) عند الصيانة، مع فحص زيت وحدة الدفع الخلفي (PTU) دورياً.",
            actionHintAr = "زيت Mopar أصلي كل 60,000 كم"
        ),
        SmartAdviceItem(
            id = "jeep_cherokee_cooling_oil",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "جيب شيروكي: متابعة زيت المحرك ودائرة التبريد",
            shortBannerAr = "عاير زيت المحرك وتفقد مبرد الزيت والترموستات بانتظام للحفاظ على استقرار الحرارة في الصيف",
            fullBodyAr = "محركات جيب شيروكي (2.4L Tigershark أو 3.2L Pentastar V6) تحتاج متابعة منتظمة لمستوى الزيت ونظافة سائل التبريد الأصلي (Mopar OAT البنفسجي).\n\nدرجة حرارة المحرك الطبيعية تتراوح بين 90°C و104°C في نظام التبريد المضغوط؛ تأكد من عدم خلط أنواع مختلفة من ماء الرديتر، وتفقد كرسي فلتر ومبرد الزيت بحثاً عن أي ترشيح عند كل تبديلة زيت.",
            actionHintAr = "معايرة الزيت وفحص التبريد كل صيانة"
        ),
        SmartAdviceItem(
            id = "jeep_cherokee_battery_electronics",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "جيب شيروكي: استقرار البطارية وحساسات الدفع والـ Start/Stop",
            shortBannerAr = "ضعف البطارية في شيروكي قد يظهر لمبات تحذير وهمية — راقب الجهد فوق 12.4V",
            fullBodyAr = "يعتمد جيب شيروكي على شبكة كمبيوترات وحساسات دقيقة (مثل نظام الدفع الرباعي وشرائح الشبك الأمامي النشطة Active Grille Shutters).\n\nعند بداية ضعف البطارية (هبوط الجهد تحت 12.1V قبل التشغيل) قد تظهر رسائل تنبيه متفرقة مثل Service 4WD أو تعطل الإطفاء التلقائي؛ فحص البطارية واستبدالها بالنوع المعتمد (AGM إن وُجد) يحل المشكلة من جذورها.",
            actionHintAr = "فحص البطارية وأصابعها عند أي تنبيه"
        ),
        SmartAdviceItem(
            id = "jeep_cherokee_tires_pt_unit",
            category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
            titleAr = "جيب شيروكي: تساوي مقاس وضغط الكفرات الأربعة",
            shortBannerAr = "احرص على تساوي ضغط الإطارات الأربعة (35–36 PSI) لحماية وحدة الدفع الرباعي PTU",
            fullBodyAr = "في سيارات الدفع الرباعي الذكي مثل جيب شيروكي، وجود فرق واضح في ضغط أو مقاس أحد الإطارات يسبب فرق دوران بين المحاور ويرفع حرارة وحدة نقل الحركة (PTU) والدفرنس الخلفي.\n\nاضبط الإطارات الأربعة باردة حسب ملصق باب السائق (غالباً 35–36 PSI) وبدّل أماكنها بانتظام.",
            actionHintAr = "ضغط متساوٍ + تدوير كل 10,000 كم"
        )
    )

    fun libraryItemsForVehicle(
        vehicleModelId: String,
        vinMake: String = "",
        vinModel: String = "",
        dynamicRefreshedTips: List<SmartAdviceItem> = emptyList()
    ): List<SmartAdviceItem> {
        val combined = "$vehicleModelId $vinMake $vinModel".lowercase()
        val modelSpecific = when {
            combined.contains("prado") || combined.contains("برادو") -> pradoItems
            combined.contains("optima") || combined.contains("k5") || combined.contains("أوبتيما") -> kiaOptimaItems
            combined.contains("cherokee") || combined.contains("شيروكي") -> jeepCherokeeItems
            combined.contains("haval") || combined.contains("h9") -> havalH9Items
            else -> emptyList()
        }
        val merged = dynamicRefreshedTips + modelSpecific + commonItems
        val seenTitles = HashSet<String>()
        return merged.filter { item ->
            val key = item.titleAr.trim().lowercase()
            key.isNotEmpty() && seenTitles.add(key)
        }
    }

    fun filterItems(
        vehicleModelId: String,
        category: SmartAdviceCategory,
        vinMake: String = "",
        vinModel: String = "",
        dynamicRefreshedTips: List<SmartAdviceItem> = emptyList()
    ): List<SmartAdviceItem> {
        val all = libraryItemsForVehicle(
            vehicleModelId = vehicleModelId,
            vinMake = vinMake,
            vinModel = vinModel,
            dynamicRefreshedTips = dynamicRefreshedTips
        )
        return when (category) {
            SmartAdviceCategory.ALL -> all
            SmartAdviceCategory.COMMUNITY_REPORTS -> all.filter {
                it.isCommunityReport || it.category == SmartAdviceCategory.COMMUNITY_REPORTS
            }
            SmartAdviceCategory.MAINTENANCE -> all.filter {
                it.category == SmartAdviceCategory.MAINTENANCE || it.isCommunityReport
            }
            else -> all.filter { it.category == category }
        }
    }

    fun selectContextualAdvice(
        vehicleModelId: String,
        engineTempC: Int,
        gearboxTempC: Int,
        minTirePsi: Int,
        speedKmh: Int,
        weatherTempC: Int?,
        weatherConditionAr: String?,
        mostConsumedMaintenanceTitleAr: String?,
        mostConsumedMaintenancePercent: Int,
        recentlyShownIds: Set<String>,
        vinMake: String = "",
        vinModel: String = "",
        dynamicRefreshedTips: List<SmartAdviceItem> = emptyList()
    ): SmartAdviceItem {
        val catalog = libraryItemsForVehicle(
            vehicleModelId = vehicleModelId,
            vinMake = vinMake,
            vinModel = vinModel,
            dynamicRefreshedTips = dynamicRefreshedTips
        )
        val priorityId = when {
            engineTempC >= 100 ->
                if (vehicleModelId.startsWith("haval_h9")) "h9_intercooler_sand" else "specs_normal_engine_temp"
            gearboxTempC >= 98 -> "specs_normal_gearbox_temp"
            weatherTempC != null && weatherTempC >= 43 ->
                if (vehicleModelId.startsWith("haval_h9")) "h9_intercooler_sand" else "weather_heat_alert"
            minTirePsi in 1..29 -> "care_tire_pressure_heat"
            weatherConditionAr?.contains("غبار") == true || weatherConditionAr?.contains("رمال") == true || weatherConditionAr?.contains("عاصف") == true -> "weather_dust_filter"
            weatherConditionAr?.contains("مطر") == true || weatherConditionAr?.contains("أمطار") == true || weatherConditionAr?.contains("رعد") == true -> "weather_rain_safety"
            mostConsumedMaintenancePercent >= 75 -> "maint_oil_discipline"
            speedKmh == 0 && vehicleModelId.startsWith("haval_h9") -> "h9_community_coolant_elbow"
            else -> null
        }

        if (priorityId != null && priorityId !in recentlyShownIds) {
            catalog.firstOrNull { it.id == priorityId }?.let { return it }
        }

        // First cycle through unseen accumulated AI tips (newest 5 first, then older archived batches),
        // then cycle through unseen built-in vehicle/general tips; once the entire pool has been seen,
        // the caller resets the cycle so both older and newer tips keep repeating periodically.
        val unseenDynamic = dynamicRefreshedTips.filterNot { it.id in recentlyShownIds }
        if (unseenDynamic.isNotEmpty()) {
            return unseenDynamic.first()
        }

        val unseen = catalog.filterNot { it.id in recentlyShownIds }
        return unseen.firstOrNull() ?: catalog.first()
    }

    fun computeDistanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        if (!lat1.isFinite() || !lon1.isFinite() || !lat2.isFinite() || !lon2.isFinite()) {
            return Double.POSITIVE_INFINITY
        }
        val earthRadiusMeters = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2.0).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2.0).pow(2.0)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return earthRadiusMeters * c
    }

    fun isParkedAtHome(
        currentLat: Double?,
        currentLon: Double?,
        homeLat: Double?,
        homeLon: Double?,
        speedKmh: Int,
        radiusMeters: Double = HOME_RADIUS_METERS,
        maxSpeedKmh: Int = 15
    ): Boolean {
        if (currentLat == null || currentLon == null || homeLat == null || homeLon == null) {
            return false
        }
        if (speedKmh > maxSpeedKmh) return false
        val dist = computeDistanceMeters(currentLat, currentLon, homeLat, homeLon)
        return dist.isFinite() && dist <= radiusMeters
    }

    /**
     * Resolves which startup / screen-on Athkar should play without conflict between
     * Home Exit Athkar (`EXIT_HOME`) and Screen Power Athkar (`SCREEN_POWER`).
     */
    fun resolveStartupAthkarPlan(
        athkarStartupEnabled: Boolean,
        athkarScreenToggleAudioEnabled: Boolean,
        homeLat: Double?,
        homeLon: Double?,
        currentLat: Double?,
        currentLon: Double?,
        speedKmh: Int,
        exitHomePlayedRecently: Boolean,
        isDelayedGpsArrival: Boolean = false
    ): StartupAthkarPlan {
        val hasSavedHome = homeLat != null && homeLon != null && homeLat.isFinite() && homeLon.isFinite()
        val hasCurrentGps = currentLat != null && currentLon != null && currentLat.isFinite() && currentLon.isFinite()

        if (athkarStartupEnabled && !exitHomePlayedRecently) {
            if (hasSavedHome) {
                if (!hasCurrentGps) {
                    return if (isDelayedGpsArrival) {
                        StartupAthkarPlan.NONE
                    } else {
                        StartupAthkarPlan.WAIT_GPS_THEN_EXIT_OR_POWER
                    }
                }
                val maxSpeed = if (isDelayedGpsArrival) 35 else 15
                if (isParkedAtHome(currentLat, currentLon, homeLat, homeLon, speedKmh, HOME_RADIUS_METERS, maxSpeed)) {
                    return StartupAthkarPlan.PLAY_EXIT_HOME
                }
            } else if (!isDelayedGpsArrival && speedKmh <= 12) {
                return StartupAthkarPlan.PLAY_EXIT_HOME
            }
        }

        if (isDelayedGpsArrival) {
            return StartupAthkarPlan.NONE
        }

        return if (athkarScreenToggleAudioEnabled) {
            StartupAthkarPlan.PLAY_SCREEN_POWER
        } else {
            StartupAthkarPlan.NONE
        }
    }
}
