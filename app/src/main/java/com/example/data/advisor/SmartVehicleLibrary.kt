package com.example.data.advisor

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class SmartAdviceCategory(val id: String, val labelAr: String) {
    ALL("all", "الكل"),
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
    val modelTag: String? = null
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

object SmartVehicleLibrary {

    const val ATHKAR_SCREEN_POWER_TEXT = "بسم الله توكلت على الله"
    const val ATHKAR_EXIT_HOME_TEXT = "بسم الله توكلت على الله، ولا حول ولا قوة إلا بالله"
    const val ATHKAR_RIDING_TEXT = "سُبْحانَ الَّذِي سَخَّرَ لَنَا هَذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ، وَإِنَّا إِلَى رَبِّنَا لَمُنْقَلِبُونَ"
    const val ATHKAR_TRAVEL_TEXT = "اللهم إنا نسألك في سفرنا هذا البر والتقوى، ومن العمل ما ترضى، اللهم هون علينا سفرنا هذا واطوِ عنا بعده"
    const val HOME_RADIUS_METERS = 180.0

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
        )
    )

    private val havalH9Items: List<SmartAdviceItem> = listOf(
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
            fullBodyAr = "للحفاظ على اعتمادية برادو لعشرات السنين: راقب آثار سائل التبريد الوردي حول طرمبة الماء والليات عند الصيانات الدورية، واغسل الشاصي ومجمّع KDSS (إن وجد) من الطين والملح حتى لا تتصلب الصمامات.",
            actionHintAr = "فحص التبريد والشاصي كل صيانة"
        )
    )

    private val kiaOptimaItems: List<SmartAdviceItem> = listOf(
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
        )
    )

    private val jeepCherokeeItems: List<SmartAdviceItem> = listOf(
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
            fullBodyAr = "محركات جيب شيروكي (2.4L Tigershark أو 3.2L Pentastar V6) تحتاج متابعة منتظمة لمستوى الزيت ونظافة سائل التبريد الأصلي (Mopar OAT البنفسجي).\n\nتأكد من عدم خلط أنواع مختلفة من ماء الرديتر، وتفقد كرسي فلتر ومبرد الزيت بحثاً عن أي ترشيح عند كل تبديلة زيت.",
            actionHintAr = "معايرة الزيت وفحص التبريد كل صيانة"
        )
    )

    fun libraryItemsForVehicle(vehicleModelId: String): List<SmartAdviceItem> {
        val modelSpecific = when {
            vehicleModelId.startsWith("toyota_prado", ignoreCase = true) -> pradoItems
            vehicleModelId.startsWith("kia_optima", ignoreCase = true) -> kiaOptimaItems
            vehicleModelId.startsWith("jeep_cherokee", ignoreCase = true) -> jeepCherokeeItems
            else -> havalH9Items
        }
        return modelSpecific + commonItems
    }

    fun filterItems(
        vehicleModelId: String,
        category: SmartAdviceCategory
    ): List<SmartAdviceItem> {
        val all = libraryItemsForVehicle(vehicleModelId)
        return if (category == SmartAdviceCategory.ALL) all else all.filter { it.category == category }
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
        recentlyShownIds: Set<String>
    ): SmartAdviceItem {
        val catalog = libraryItemsForVehicle(vehicleModelId)
        val priorityId = when {
            engineTempC >= 100 || gearboxTempC >= 98 || (weatherTempC != null && weatherTempC >= 43) ->
                if (vehicleModelId.startsWith("haval_h9")) "h9_intercooler_sand" else "weather_heat_alert"
            minTirePsi in 1..29 -> "care_tire_pressure_heat"
            weatherConditionAr?.contains("غبار") == true || weatherConditionAr?.contains("رمال") == true || weatherConditionAr?.contains("عاصف") == true -> "weather_dust_filter"
            weatherConditionAr?.contains("مطر") == true || weatherConditionAr?.contains("أمطار") == true || weatherConditionAr?.contains("رعد") == true -> "weather_rain_safety"
            mostConsumedMaintenancePercent >= 75 -> "maint_oil_discipline"
            speedKmh == 0 && vehicleModelId.startsWith("haval_h9") -> "h9_zf8hp_service"
            else -> null
        }

        if (priorityId != null && priorityId !in recentlyShownIds) {
            catalog.firstOrNull { it.id == priorityId }?.let { return it }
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
        radiusMeters: Double = HOME_RADIUS_METERS
    ): Boolean {
        if (currentLat == null || currentLon == null || homeLat == null || homeLon == null) {
            return false
        }
        if (speedKmh > 12) return false
        val dist = computeDistanceMeters(currentLat, currentLon, homeLat, homeLon)
        return dist.isFinite() && dist <= radiusMeters
    }
}
