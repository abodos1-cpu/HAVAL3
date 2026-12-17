package com.example.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale

enum class CustomizationSection(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val icon: ImageVector
) {
    VEHICLE_SMART(
        id = "vehicle_smart",
        titleAr = "السيارة والذكي",
        subtitleAr = "هوية السيارة، رقم الشاصي، المستشار الذكي، الأذكار، وOBD-II",
        icon = Icons.Rounded.DirectionsCar
    ),
    THEMES(
        id = "themes",
        titleAr = "الثيمات والخلفيات",
        subtitleAr = "الثيمات الكاملة الجاهزة وصور الخلفية المستقلة",
        icon = Icons.Rounded.AutoAwesome
    ),
    COLORS_FONTS(
        id = "colors_fonts",
        titleAr = "الألوان والخطوط",
        subtitleAr = "ألوان الأشرطة والتبويبات، الشفافية، راحة العين، ونوع الخط",
        icon = Icons.Rounded.Palette
    ),
    LAYOUT_SCREEN(
        id = "layout_screen",
        titleAr = "الشاشة والترتيب",
        subtitleAr = "أبعاد الشاشة، مقاس الأيقونات، وترتيب وإظهار الأدوات",
        icon = Icons.Rounded.DashboardCustomize
    ),
    GAUGES_SAFETY(
        id = "gauges_safety",
        titleAr = "العدادات والأمان",
        subtitleAr = "عداد السرعة، الطقس والمؤثرات، وتنبيهات السرعة والحرارة والكفرات",
        icon = Icons.Rounded.Speed
    ),
    SYSTEM_UPDATES(
        id = "system_updates",
        titleAr = "النظام والتحديثات",
        subtitleAr = "اللانشر الرئيسي للشاشة وتحديثات التطبيق المباشرة",
        icon = Icons.Rounded.Settings
    );

    companion object {
        val DEFAULT: CustomizationSection = VEHICLE_SMART
    }
}

enum class SettingsCardKey(
    val section: CustomizationSection,
    val titleAr: String,
    val searchKeywords: String
) {
    VEHICLE_HERO(
        section = CustomizationSection.VEHICLE_SMART,
        titleAr = "السيارة المعروضة واسم السيارة",
        searchKeywords = "السيارة نوع السيارة موديل السيارة اسم السيارة لون السيارة برادو هافال كيا جيب شيروكي اوبتيما 360 car model brand"
    ),
    SMART_COACH_ATHKAR(
        section = CustomizationSection.VEHICLE_SMART,
        titleAr = "رقم الشاصي والمستشار الذكي والأذكار",
        searchKeywords = "رقم الشاصي الشاص vin المستشار الذكي الذكاء الاصطناعي gemini ai المكتبة الذكية نصائح الاذكار اذكار دعاء المنزل الموقع الصوتي تنبيهات ذكية"
    ),
    OBD2_CONNECTION(
        section = CustomizationSection.VEHICLE_SMART,
        titleAr = "اتصال OBD-II وحساسات السيارة",
        searchKeywords = "obd obd2 او بي دي بلوتوث واي فاي فحص حساسات السيارة elm327 vlinker اتصال قطعة الفحص"
    ),
    THEMES_PRESETS(
        section = CustomizationSection.THEMES,
        titleAr = "الثيمات الكاملة الجاهزة",
        searchKeywords = "ثيم ثيمات المظهر اشكال التبويبات الستايل تصميم جاهز themes preset style"
    ),
    BACKGROUND_SCENES(
        section = CustomizationSection.THEMES,
        titleAr = "صور الخلفية المستقلة",
        searchKeywords = "خلفية خلفيات صور الخلفية صحراء ليل مطر طبيعة wallpaper background scene"
    ),
    UNIFIED_THEME_COLORS(
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "توحيد ألوان الأشرطة والثيم",
        searchKeywords = "توحيد الالوان لون الايقونات الشريط العلوي الشريط الاوسط الشريط السفلي لون موحد colors"
    ),
    TYPOGRAPHY(
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "الخطوط ووضوح العناوين وتلوين الخط",
        searchKeywords = "الخط الخطوط حجم الخط نوع الخط عريض بولد لون الخط العناوين font typography bold text"
    ),
    TAB_COLORS(
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "تخصيص لون كل تبويبة",
        searchKeywords = "لون التبويبات الوان التبويبات تبويبة التطبيقات الخرائط القران الصيانة الاتصال tab color"
    ),
    TRANSPARENCY_EYE_COMFORT(
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "الشفافية ونمط الخلفية وراحة العين",
        searchKeywords = "الشفافية شفاف بطاقات زجاجي داكن راحة العين حماية العين سطوع ليلي alpha glass eye comfort"
    ),
    ACCENT_THEME(
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "لون الإضاءة الأساسي",
        searchKeywords = "لون الاضاءة الاساسي ذهبي ازرق اخضر احمر بنفسجي accent theme color"
    ),
    SCREEN_DIMENSIONS(
        section = CustomizationSection.LAYOUT_SCREEN,
        titleAr = "أبعاد الشاشة والتكبير والهوامش",
        searchKeywords = "ابعاد الشاشة مقاس الشاشة التكبير التصغير الهوامش تقسيم السيارة شاشة عريضة شريط جانبي scale margin split screen"
    ),
    UNIFIED_BARS_SIZE(
        section = CustomizationSection.LAYOUT_SCREEN,
        titleAr = "تكبير وتصغير أيقونات الأشرطة",
        searchKeywords = "حجم الايقونات تكبير الايقونات تصغير الايقونات الشريط العلوي الاوسط السفلي bars scale icon size"
    ),
    LAYOUT_EDITOR(
        section = CustomizationSection.LAYOUT_SCREEN,
        titleAr = "ترتيب وإظهار/إخفاء الأيقونات والتبويبات",
        searchKeywords = "ترتيب الايقونات اخفاء اظهار تحرير التخطيط السحب المباشر اعادة ضبط افتراضي layout editor widgets dock"
    ),
    WEATHER_VISUALS(
        section = CustomizationSection.GAUGES_SAFETY,
        titleAr = "الطقس ومؤثرات الشاشة الجوية",
        searchKeywords = "الطقس الجو مطر غبار غيوم عاصفة ايقونات الطقس مؤثرات الشاشة معاينة weather rain dust clouds"
    ),
    SPEEDOMETER(
        section = CustomizationSection.GAUGES_SAFETY,
        titleAr = "عداد السرعة والرحلات والبوصلة",
        searchKeywords = "عداد السرعة شكل العداد حجم العداد لون العداد عداد الرحلات تصفير الرحلة البوصلة speedometer trip compass"
    ),
    ALERTS_UNITS(
        section = CustomizationSection.GAUGES_SAFETY,
        titleAr = "وحدات الضغط وتنبيه السرعة",
        searchKeywords = "تنبيه السرعة سرعة الشارع تلقائي gps صوت التنبيه وحدة ضغط الاطارات psi bar kpa speed limit"
    ),
    SAFETY_THRESHOLDS(
        section = CustomizationSection.GAUGES_SAFETY,
        titleAr = "حدود تحذير الحرارة والكفرات",
        searchKeywords = "حرارة المكينة حرارة المحرك حرارة القير ضغط الكفرات الاطارات تحذير امان انذار temp gearbox engine tire"
    ),
    HOME_LAUNCHER(
        section = CustomizationSection.SYSTEM_UPDATES,
        titleAr = "تعيين التطبيق كواجهة رئيسية (Launcher)",
        searchKeywords = "واجهة رئيسية لانشر افتراضي تشغيل تلقائي شاشة السيارة home launcher default"
    ),
    APP_UPDATES(
        section = CustomizationSection.SYSTEM_UPDATES,
        titleAr = "التحديثات التلقائية وتنزيل أحدث نسخة",
        searchKeywords = "تحديث تحديثات نسخة جديدة اصدار تنزيل تثبيت apk update version"
    )
}

object SettingsSearchHelper {

    val QUICK_SEARCH_SUGGESTIONS: List<String> = listOf(
        "رقم الشاصي",
        "الثيمات",
        "الخطوط",
        "الشفافية",
        "عداد السرعة",
        "OBD",
        "الأذكار",
        "التحديثات"
    )

    fun normalizeArabicSearchText(raw: String): String {
        val cleaned = raw
            .lowercase(Locale.ROOT)
            .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "") // strip Arabic diacritics & tatweel
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .replace(Regex("[^\\p{L}\\p{N}\\s-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned
    }

    fun matchingCardKeys(query: String): Set<SettingsCardKey> {
        val normQuery = normalizeArabicSearchText(query)
        if (normQuery.isBlank()) return emptySet()
        val tokens = normQuery.split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptySet()

        return SettingsCardKey.entries.filter { card ->
            val haystack = normalizeArabicSearchText(
                "${card.titleAr} ${card.section.titleAr} ${card.section.subtitleAr} ${card.searchKeywords}"
            )
            tokens.all { token -> haystack.contains(token) }
        }.toSet()
    }

    fun isCardVisible(
        card: SettingsCardKey,
        selectedSection: CustomizationSection,
        searchQuery: String,
        matchedKeys: Set<SettingsCardKey>
    ): Boolean {
        return if (searchQuery.isNotBlank()) {
            card in matchedKeys
        } else {
            card.section == selectedSection
        }
    }
}
