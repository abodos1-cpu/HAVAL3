package com.example.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbSunny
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
        subtitleAr = "توحيد الألوان، الخطوط، ألوان التبويبات، الشفافية، والإضاءة",
        icon = Icons.Rounded.Palette
    ),
    LAYOUT_SCREEN(
        id = "layout_screen",
        titleAr = "الشاشة والترتيب",
        subtitleAr = "أبعاد الشاشة، حجم الأيقونات، وترتيب الأدوات",
        icon = Icons.Rounded.DashboardCustomize
    ),
    GAUGES_SAFETY(
        id = "gauges_safety",
        titleAr = "العدادات والأمان",
        subtitleAr = "الطقس والمؤثرات، عداد السرعة والرحلات، التنبيهات، وحدود الأمان",
        icon = Icons.Rounded.Speed
    ),
    SYSTEM_UPDATES(
        id = "system_updates",
        titleAr = "النظام والتحديثات",
        subtitleAr = "الشاشة الرئيسية للسيارة وتحديثات التطبيق المباشرة",
        icon = Icons.Rounded.Settings
    );

    fun subTabs(): List<SettingsSubTab> = SettingsSubTab.forSection(this)

    fun defaultSubTab(): SettingsSubTab = subTabs().first()

    companion object {
        val DEFAULT: CustomizationSection = VEHICLE_SMART
    }
}

enum class SettingsSubTab(
    val id: String,
    val section: CustomizationSection,
    val titleAr: String,
    val icon: ImageVector
) {
    // 1. السيارة والذكي (4 inner tabs)
    VEHICLE_IDENTITY(
        id = "vehicle_identity",
        section = CustomizationSection.VEHICLE_SMART,
        titleAr = "هوية السيارة",
        icon = Icons.Rounded.DirectionsCar
    ),
    VIN_SMART_COACH(
        id = "vin_smart_coach",
        section = CustomizationSection.VEHICLE_SMART,
        titleAr = "الشاصي والمستشار",
        icon = Icons.Rounded.SmartToy
    ),
    ATHKAR_AUDIO(
        id = "athkar_audio",
        section = CustomizationSection.VEHICLE_SMART,
        titleAr = "الأذكار والمنزل",
        icon = Icons.Rounded.RecordVoiceOver
    ),
    OBD2_SENSING(
        id = "obd2_sensing",
        section = CustomizationSection.VEHICLE_SMART,
        titleAr = "اتصال OBD-II",
        icon = Icons.AutoMirrored.Rounded.BluetoothSearching
    ),

    // 2. الثيمات والخلفيات (3 inner tabs)
    READY_THEMES(
        id = "ready_themes",
        section = CustomizationSection.THEMES,
        titleAr = "الثيمات الجاهزة",
        icon = Icons.Rounded.AutoAwesome
    ),
    WALLPAPERS(
        id = "wallpapers",
        section = CustomizationSection.THEMES,
        titleAr = "صور الخلفية",
        icon = Icons.Rounded.Wallpaper
    ),
    THEMES_AND_WALLPAPERS(
        id = "themes_and_wallpapers",
        section = CustomizationSection.THEMES,
        titleAr = "الكل معاً",
        icon = Icons.Rounded.GridView
    ),
    AUTO_DAY_NIGHT(
        id = "auto_day_night",
        section = CustomizationSection.THEMES,
        titleAr = "ليلي/نهاري تلقائي",
        icon = Icons.Rounded.Brightness6
    ),

    // 3. الألوان والخطوط (5 inner tabs)
    UNIFIED_COLORS(
        id = "unified_colors",
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "توحيد الألوان",
        icon = Icons.Rounded.Palette
    ),
    TYPOGRAPHY(
        id = "typography",
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "الخطوط",
        icon = Icons.Rounded.FormatSize
    ),
    TAB_COLORS(
        id = "tab_colors",
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "ألوان التبويبات",
        icon = Icons.Rounded.Tab
    ),
    TRANSPARENCY(
        id = "transparency",
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "الشفافية والزجاج",
        icon = Icons.Rounded.Layers
    ),
    ACCENT_COLOR(
        id = "accent_color",
        section = CustomizationSection.COLORS_FONTS,
        titleAr = "لون الإضاءة",
        icon = Icons.Rounded.ColorLens
    ),

    // 4. الشاشة والترتيب (3 inner tabs)
    SCREEN_DIMENSIONS(
        id = "screen_dimensions",
        section = CustomizationSection.LAYOUT_SCREEN,
        titleAr = "أبعاد الشاشة",
        icon = Icons.Rounded.AspectRatio
    ),
    BARS_ICON_SIZE(
        id = "bars_icon_size",
        section = CustomizationSection.LAYOUT_SCREEN,
        titleAr = "حجم الأيقونات",
        icon = Icons.Rounded.PhotoSizeSelectLarge
    ),
    LAYOUT_EDITOR(
        id = "layout_editor",
        section = CustomizationSection.LAYOUT_SCREEN,
        titleAr = "ترتيب الأدوات",
        icon = Icons.Rounded.Tune
    ),

    // 5. العدادات والأمان (4 inner tabs)
    WEATHER_VISUALS(
        id = "weather_visuals",
        section = CustomizationSection.GAUGES_SAFETY,
        titleAr = "الطقس والمؤثرات",
        icon = Icons.Rounded.WbSunny
    ),
    SPEEDOMETER_TRIPS(
        id = "speedometer_trips",
        section = CustomizationSection.GAUGES_SAFETY,
        titleAr = "السرعة والرحلات",
        icon = Icons.Rounded.Speed
    ),
    SPEED_ALERTS_UNITS(
        id = "speed_alerts_units",
        section = CustomizationSection.GAUGES_SAFETY,
        titleAr = "تنبيه السرعة والوحدات",
        icon = Icons.Rounded.Brightness4
    ),
    SAFETY_THRESHOLDS(
        id = "safety_thresholds",
        section = CustomizationSection.GAUGES_SAFETY,
        titleAr = "حرارة وأمان السيارة",
        icon = Icons.Rounded.Warning
    ),
    TRAVEL_DOCUMENTS(
        id = "travel_documents",
        section = CustomizationSection.GAUGES_SAFETY,
        titleAr = "الوثائق والسفر",
        icon = Icons.Rounded.Badge
    ),

    // 6. النظام والتحديثات (3 inner tabs)
    HOME_LAUNCHER(
        id = "home_launcher",
        section = CustomizationSection.SYSTEM_UPDATES,
        titleAr = "الشاشة الرئيسية",
        icon = Icons.Rounded.Home
    ),
    BACKUP_RESTORE(
        id = "backup_restore",
        section = CustomizationSection.SYSTEM_UPDATES,
        titleAr = "النسخ الاحتياطي",
        icon = Icons.Rounded.Backup
    ),
    APP_UPDATES(
        id = "app_updates",
        section = CustomizationSection.SYSTEM_UPDATES,
        titleAr = "التحديثات",
        icon = Icons.Rounded.SystemUpdate
    ),
    INTERACTIVE_GUIDE(
        id = "interactive_guide",
        section = CustomizationSection.SYSTEM_UPDATES,
        titleAr = "الشرح التفاعلي (?)",
        icon = Icons.AutoMirrored.Rounded.Help
    );

    companion object {
        fun forSection(section: CustomizationSection): List<SettingsSubTab> =
            entries.filter { it.section == section }

        fun findById(id: String?): SettingsSubTab? =
            entries.firstOrNull { it.id == id }
    }
}

enum class SettingsCardKey(
    val section: CustomizationSection,
    val subTab: SettingsSubTab,
    val titleAr: String,
    val searchKeywords: String
) {
    VEHICLE_HERO(
        section = CustomizationSection.VEHICLE_SMART,
        subTab = SettingsSubTab.VEHICLE_IDENTITY,
        titleAr = "السيارة المعروضة واسم السيارة",
        searchKeywords = "السيارة نوع السيارة موديل السيارة اسم السيارة لون السيارة برادو هافال كيا جيب شيروكي اوبتيما 360 car model brand"
    ),
    SMART_COACH_VIN(
        section = CustomizationSection.VEHICLE_SMART,
        subTab = SettingsSubTab.VIN_SMART_COACH,
        titleAr = "رقم الشاصي والمستشار الذكي (AI)",
        searchKeywords = "رقم الشاصي الشاص vin المستشار الذكي الذكاء الاصطناعي gemini ai المكتبة الذكية نصائح تنبيهات ذكية فاصل زمني"
    ),
    ATHKAR_HOME(
        section = CustomizationSection.VEHICLE_SMART,
        subTab = SettingsSubTab.ATHKAR_AUDIO,
        titleAr = "الأذكار الصوتية وموقع المنزل",
        searchKeywords = "الاذكار اذكار دعاء الخروج من المنزل دعاء الركوب بسم الله توكلت على الله الصوت الصوتي موقع المنزل gps شعار الذكر"
    ),
    OBD2_CONNECTION(
        section = CustomizationSection.VEHICLE_SMART,
        subTab = SettingsSubTab.OBD2_SENSING,
        titleAr = "اتصال OBD-II وحساسات السيارة والأنوار",
        searchKeywords = "obd obd2 او بي دي بلوتوث واي فاي فحص حساسات السيارة elm327 vlinker اتصال قطعة الفحص حرارة القير زيت القير tcu atf معايرة عداد السرعة تطابق الطبلون سرعة الطبلون مصدر الانوار الانوار اشارات الانعطاف الاشارات كانبس canbus ill bcm ai box"
    ),
    THEMES_PRESETS(
        section = CustomizationSection.THEMES,
        subTab = SettingsSubTab.READY_THEMES,
        titleAr = "الثيمات الكاملة الجاهزة",
        searchKeywords = "ثيم ثيمات المظهر اشكال التبويبات الستايل تصميم جاهز themes preset style"
    ),
    BACKGROUND_SCENES(
        section = CustomizationSection.THEMES,
        subTab = SettingsSubTab.WALLPAPERS,
        titleAr = "صور الخلفية المستقلة",
        searchKeywords = "خلفية خلفيات صور الخلفية صحراء ليل مطر طبيعة مدن معالم الرياض برج المملكة الفيصلية طريق الملك فهد العلا صخرة الفيل دبي برج خليفة اسطنبول البوسفور باريس ايفل wallpaper background scene riyadh dubai istanbul paris alula"
    ),
    AUTO_DAY_NIGHT(
        section = CustomizationSection.THEMES,
        subTab = SettingsSubTab.AUTO_DAY_NIGHT,
        titleAr = "الوضع الليلي والنهاري التلقائي حسب الشمس",
        searchKeywords = "ليلي نهاري تلقائي الشروق الغروب المغرب راحة العين السطوع سطوع النهار سطوع الليل اوتو day night auto sunrise sunset solar brightness"
    ),
    UNIFIED_THEME_COLORS(
        section = CustomizationSection.COLORS_FONTS,
        subTab = SettingsSubTab.UNIFIED_COLORS,
        titleAr = "توحيد ألوان الأشرطة والثيم",
        searchKeywords = "توحيد الالوان لون الايقونات الشريط العلوي الشريط الاوسط الشريط السفلي لون موحد colors"
    ),
    TYPOGRAPHY(
        section = CustomizationSection.COLORS_FONTS,
        subTab = SettingsSubTab.TYPOGRAPHY,
        titleAr = "الخطوط ووضوح العناوين وتلوين الخط",
        searchKeywords = "الخط الخطوط حجم الخط نوع الخط عريض بولد لون الخط العناوين font typography bold text"
    ),
    TAB_COLORS(
        section = CustomizationSection.COLORS_FONTS,
        subTab = SettingsSubTab.TAB_COLORS,
        titleAr = "تخصيص لون كل تبويبة",
        searchKeywords = "لون التبويبات الوان التبويبات تبويبة التطبيقات الخرائط القران الصيانة الاتصال tab color"
    ),
    TRANSPARENCY_EYE_COMFORT(
        section = CustomizationSection.COLORS_FONTS,
        subTab = SettingsSubTab.TRANSPARENCY,
        titleAr = "الشفافية ونمط الخلفية الزجاجية",
        searchKeywords = "الشفافية شفاف بطاقات زجاجي داكن سطوع alpha glass transparency"
    ),
    ACCENT_THEME(
        section = CustomizationSection.COLORS_FONTS,
        subTab = SettingsSubTab.ACCENT_COLOR,
        titleAr = "لون الإضاءة الأساسي",
        searchKeywords = "لون الاضاءة الاساسي ذهبي ازرق اخضر احمر بنفسجي accent theme color"
    ),
    SCREEN_DIMENSIONS(
        section = CustomizationSection.LAYOUT_SCREEN,
        subTab = SettingsSubTab.SCREEN_DIMENSIONS,
        titleAr = "أبعاد الشاشة والتكبير والهوامش",
        searchKeywords = "ابعاد الشاشة مقاس الشاشة التكبير التصغير الهوامش تقسيم السيارة شاشة عريضة شريط جانبي scale margin split screen"
    ),
    UNIFIED_BARS_SIZE(
        section = CustomizationSection.LAYOUT_SCREEN,
        subTab = SettingsSubTab.BARS_ICON_SIZE,
        titleAr = "تكبير وتصغير أيقونات الأشرطة",
        searchKeywords = "حجم الايقونات تكبير الايقونات تصغير الايقونات الشريط العلوي الاوسط السفلي bars scale icon size"
    ),
    LAYOUT_EDITOR(
        section = CustomizationSection.LAYOUT_SCREEN,
        subTab = SettingsSubTab.LAYOUT_EDITOR,
        titleAr = "ترتيب وإظهار/إخفاء الأيقونات والتبويبات",
        searchKeywords = "ترتيب الايقونات اخفاء اظهار تحرير التخطيط السحب المباشر اعادة ضبط افتراضي layout editor widgets dock"
    ),
    WEATHER_VISUALS(
        section = CustomizationSection.GAUGES_SAFETY,
        subTab = SettingsSubTab.WEATHER_VISUALS,
        titleAr = "الطقس ومؤثرات الشاشة الجوية",
        searchKeywords = "الطقس الجو مطر غبار غيوم عاصفة ايقونات الطقس مؤثرات الشاشة معاينة weather rain dust clouds"
    ),
    SPEEDOMETER(
        section = CustomizationSection.GAUGES_SAFETY,
        subTab = SettingsSubTab.SPEEDOMETER_TRIPS,
        titleAr = "عداد السرعة والرحلات والبوصلة",
        searchKeywords = "عداد السرعة شكل العداد حجم العداد لون العداد عداد الرحلات تصفير الرحلة البوصلة speedometer trip compass"
    ),
    ALERTS_UNITS(
        section = CustomizationSection.GAUGES_SAFETY,
        subTab = SettingsSubTab.SPEED_ALERTS_UNITS,
        titleAr = "وحدات الضغط وتنبيه السرعة وراحة العين",
        searchKeywords = "تنبيه السرعة سرعة الشارع تلقائي gps صوت التنبيه راحة العين حماية العين ليلي وحدة ضغط الاطارات psi bar kpa speed limit eye comfort"
    ),
    SAFETY_THRESHOLDS(
        section = CustomizationSection.GAUGES_SAFETY,
        subTab = SettingsSubTab.SAFETY_THRESHOLDS,
        titleAr = "حدود تحذير الحرارة والكفرات",
        searchKeywords = "حرارة المكينة حرارة المحرك حرارة القير ضغط الكفرات الاطارات تحذير امان انذار temp gearbox engine tire"
    ),
    TRAVEL_DOCUMENTS(
        section = CustomizationSection.GAUGES_SAFETY,
        subTab = SettingsSubTab.TRAVEL_DOCUMENTS,
        titleAr = "الوثائق الرسمية وتذكير الاستراحة على السفر",
        searchKeywords = "الاستمارة استمارة التامين تامين الفحص الدوري فحص دوري تجديد وثائق السفر استراحة قهوة راحة القيادة istimara insurance fahas rest travel"
    ),
    HOME_LAUNCHER(
        section = CustomizationSection.SYSTEM_UPDATES,
        subTab = SettingsSubTab.HOME_LAUNCHER,
        titleAr = "تعيين التطبيق كواجهة رئيسية (Launcher)",
        searchKeywords = "واجهة رئيسية لانشر افتراضي تشغيل تلقائي شاشة السيارة home launcher default"
    ),
    BACKUP_RESTORE(
        section = CustomizationSection.SYSTEM_UPDATES,
        subTab = SettingsSubTab.BACKUP_RESTORE,
        titleAr = "النسخ الاحتياطي والاستعادة السريعة (JSON)",
        searchKeywords = "نسخ احتياطي نسخة احتياطية تصدير استيراد استعادة حفظ الاعدادات ملف json backup restore export import"
    ),
    APP_UPDATES(
        section = CustomizationSection.SYSTEM_UPDATES,
        subTab = SettingsSubTab.APP_UPDATES,
        titleAr = "التحديثات التلقائية وتنزيل أحدث نسخة",
        searchKeywords = "تحديث تحديثات نسخة جديدة اصدار تنزيل تثبيت apk update version"
    ),
    INTERACTIVE_GUIDE(
        section = CustomizationSection.SYSTEM_UPDATES,
        subTab = SettingsSubTab.INTERACTIVE_GUIDE,
        titleAr = "الدليل التفاعلي وأيقونة الاستعلام (?)",
        searchKeywords = "شرح استعلام مساعدة دليل جولة تفاعلي التبويبات اول مرة علامة استفهام help guide tour inquiry ?"
    )
}

object SettingsSearchHelper {

    val QUICK_SEARCH_SUGGESTIONS: List<String> = listOf(
        "الشرح التفاعلي",
        "ليلي تلقائي",
        "الاستمارة",
        "نسخ احتياطي",
        "رقم الشاصي",
        "الأذكار",
        "الثيمات",
        "صور الخلفية",
        "OBD",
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
                "${card.titleAr} ${card.subTab.titleAr} ${card.section.titleAr} ${card.section.subtitleAr} ${card.searchKeywords}"
            )
            tokens.all { token -> haystack.contains(token) }
        }.toSet()
    }

    fun isCardVisible(
        card: SettingsCardKey,
        selectedSection: CustomizationSection,
        selectedSubTab: SettingsSubTab,
        searchQuery: String,
        matchedKeys: Set<SettingsCardKey>
    ): Boolean {
        if (searchQuery.isNotBlank()) {
            return card in matchedKeys
        }
        if (card.section != selectedSection) return false
        if (selectedSection == CustomizationSection.THEMES && selectedSubTab == SettingsSubTab.THEMES_AND_WALLPAPERS) {
            return card == SettingsCardKey.THEMES_PRESETS || card == SettingsCardKey.BACKGROUND_SCENES
        }
        return card.subTab == selectedSubTab
    }
}
