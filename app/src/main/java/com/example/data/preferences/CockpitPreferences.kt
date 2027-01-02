package com.example.data.preferences

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.ui.graphics.lerp
import com.example.data.telemetry.ObdAdapterType
import com.example.data.telemetry.isValidObdWifiHost
import com.example.ui.theme.CockpitAccentPalette
import com.example.ui.theme.CockpitAccentTheme
import com.example.ui.theme.CockpitBackgroundScene
import com.example.ui.theme.CockpitUiStylePreset
import com.example.ui.theme.ReadyThemePreset
import com.example.ui.theme.ReadyThemePresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private fun finiteFloat(value: Float, fallback: Float): Float =
    if (value.isFinite()) value else fallback

private fun finiteDouble(value: Double, fallback: Double): Double =
    if (value.isFinite()) value else fallback

private val Context.cockpitDataStore by preferencesDataStore(name = "haval_h9_prefs")

enum class SpeedometerStyle(val id: String, val titleAr: String, val subtitleAr: String, val shortLabelAr: String) {
    CLASSIC_ANALOG("classic_analog", "كلاسيكي بعقرب", "عداد دائري تقليدي مع RPM", "كلاسيكي"),
    DIGITAL_SPORT("digital_sport", "رقمي رياضي", "قوس مضيء وأرقام عريضة", "رقمي"),
    MINIMAL_HUD("minimal_hud", "بسيط مريح للعين", "عرض ليلي هادئ بدون تشتيت", "بسيط"),
    CYBER_TURBINE("cyber_turbine", "توربيني مستقبلي", "شفرات توربينية وحلقات مزدوجة", "توربيني"),
    STEALTH_HUD("stealth_hud", "HUD طيران ليلي", "خطوط طيران وتوجيه فائق الوضوح", "طيران"),
    GT_TWIN_RING("gt_twin_ring", "GT سباق مزدوج", "حلقتان للسرعة وعزم المحرك", "GT"),
    CHRONO_GOLD("chrono_gold", "كرونو فاخر", "مؤشر ساعات ميكانيكية فخمة", "كرونو"),
    NEON_ARC_PRO("neon_arc_pro", "نيون أرك برو", "أقواس متوهجة ثلاثية الطبقات", "نيون"),
    OFFROAD_4X4("offroad_4x4", "دفع رباعي H9", "بوصلة طرق وعرة وإطار مدرع", "4x4"),
    LINEAR_HORIZON("linear_horizon", "أفقي حديث", "مسار سرعة عريض سريع القراءة", "أفقي"),
    VECTOR_HEX("vector_hex", "سداسي تكنولوجي", "إطار سداسي هندسي وإضاءة مركزة", "سداسي"),
    RPM_SHIFT_PRO("rpm_shift_pro", "تبديل السرعات برو", "مؤشرات تصاعدية للسرعة والضغط", "برو"),
    RETRO_APEX("retro_apex", "كلاسيكي ريترو", "لمسة عدادات الثمانينات الرياضية", "ريترو"),
    APEX_CARBON_GT("apex_carbon_gt", "GT كاربون سبورت", "إطار سباقي مزدوج وأقواس عالية التباين", "كاربون GT"),
    F1_TELEMETRY_ARC("f1_telemetry_arc", "فورمولا F1 تليمترية", "مؤشر تبديل أيرو وشريط سباق احترافي", "فورمولا F1"),
    TWIN_TURBINE_SPORT("twin_turbine_sport", "توربو مزدوج سبورت", "حلقات توربو متقابلة وعقرب سباق حاد", "توربو سبورت"),
    TRACK_TACH_RS("track_tach_rs", "تراك RS حلبات", "عداد تاكوميتر رياضي مع منطقة الخطر الحمراء", "تراك RS"),
    HYPER_JET_HUD("hyper_jet_hud", "هايبر جيت رياضي", "أجنحة سرعة ديناميكية ومؤشرات هجومية", "هايبر جيت");

    companion object {
        fun fromId(id: String): SpeedometerStyle =
            entries.firstOrNull { it.id == id } ?: CLASSIC_ANALOG
    }
}

enum class SpeedometerSize(val id: String, val labelAr: String, val scale: Float) {
    SMALL("small", "صغير", 0.84f),
    MEDIUM("medium", "متوسط", 1.0f),
    LARGE("large", "كبير", 1.24f);

    companion object {
        fun fromId(id: String): SpeedometerSize =
            entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

enum class TirePressureUnit(val id: String, val label: String) {
    PSI("PSI", "PSI"),
    BAR("BAR", "BAR");

    companion object {
        fun fromId(id: String): TirePressureUnit =
            entries.firstOrNull { it.id == id } ?: PSI
    }
}

enum class ScreenDimensionMode(val id: String, val titleAr: String, val subtitleAr: String) {
    AUTO("auto", "تلقائي (جميع الشاشات)", "يتكيف آلياً مع عرض وارتفاع أي شاشة"),
    COMPACT("compact", "مضغوط / طولي", "مناسب للشاشات الصغيرة والعمودية"),
    WIDE("wide", "أفقي قياسي", "تقسيم أفقي متوازن لشاشات السيارات"),
    ULTRAWIDE("ultrawide", "عريض كبير", "توزيع موسع للشاشات العريضة 12.3+ بوصة");

    companion object {
        fun fromId(id: String): ScreenDimensionMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class HudBackgroundStyle(val id: String, val labelAr: String, val swatchColor: Color) {
    THEME_HARMONY("theme_harmony", "متناغم مع الثيم", Color(0xFF1A2433)),
    OBSIDIAN_GLASS("obsidian_glass", "زجاجي داكن", Color(0xFF0A0F18)),
    MIDNIGHT_BLUE("midnight_blue", "أزرق ليلي", Color(0xFF0B1C33)),
    WARM_AMBER("warm_amber", "عنبر دافئ", Color(0xFF24170B)),
    EMERALD_TINT("emerald_tint", "زمردي هادئ", Color(0xFF09211B)),
    PURE_CLEAR("pure_clear", "شفاف صافي", Color(0xFF000000));

    companion object {
        fun fromId(id: String): HudBackgroundStyle =
            entries.firstOrNull { it.id == id } ?: THEME_HARMONY
    }
}

enum class TopIconsAlignment(val id: String, val labelAr: String) {
    AUTO("auto", "تلقائي"),
    LEFT("left", "يسار"),
    CENTER("center", "منتصف"),
    RIGHT("right", "يمين");

    companion object {
        fun fromId(id: String): TopIconsAlignment =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class CockpitFontFamilyPreset(val id: String, val labelAr: String) {
    CAIRO("cairo", "القاهرة (Cairo)"),
    TAJAWAL("tajawal", "تجوال (Tajawal)"),
    ALMARAI("almarai", "المراعي (Almarai)"),
    READEX("readex", "ريدكس (Readex Pro)");

    companion object {
        fun fromId(id: String): CockpitFontFamilyPreset =
            entries.firstOrNull { it.id == id } ?: CAIRO
    }
}

enum class CockpitTextColorPreset(val id: String, val labelAr: String, val swatchColor: Color) {
    THEME_HARMONY("theme_harmony", "متناغم مع الثيم", Color(0xFFE5B84B)),
    PURE_WHITE("pure_white", "أبيض ناصع", Color(0xFFFFFFFF)),
    WARM_GOLD("warm_gold", "ذهبي دافئ", Color(0xFFFDE68A)),
    ICE_CYAN("ice_cyan", "أزرق ثلجي", Color(0xFFBAE6FD)),
    MINT_LIGHT("mint_light", "أخضر هادئ", Color(0xFFA7F3D0)),
    SOFT_ROSE("soft_rose", "وردي فاتح", Color(0xFFFECDD3));

    companion object {
        fun fromId(id: String): CockpitTextColorPreset =
            entries.firstOrNull { it.id == id } ?: THEME_HARMONY
    }
}

enum class SpeedometerBarColorPreset(val id: String, val labelAr: String, val swatchColor: Color) {
    THEME_AUTO("theme_auto", "حسب الثيم", Color(0xFFE5B84B)),
    ROYAL_GOLD("royal_gold", "ذهبي ملكي", Color(0xFFE5B84B)),
    NEON_CYAN("neon_cyan", "سماوي نيون", Color(0xFF38BDF8)),
    SPORT_RED("sport_red", "أحمر رياضي", Color(0xFFEF4444)),
    EMERALD("emerald", "أخضر زمردي", Color(0xFF10B981)),
    TURBO_ORANGE("turbo_orange", "برتقالي تيربو", Color(0xFFF97316)),
    ICE_WHITE("ice_white", "أبيض ثلجي", Color(0xFFF8FAFC)),
    ROYAL_PURPLE("royal_purple", "بنفسجي ملكي", Color(0xFFA855F7));

    fun resolveColor(themeAccent: Color): Color =
        if (this == THEME_AUTO) themeAccent else swatchColor

    companion object {
        fun fromId(id: String): SpeedometerBarColorPreset =
            entries.firstOrNull { it.id == id } ?: THEME_AUTO
    }
}

enum class WeatherIconStyle(val id: String, val titleAr: String, val subtitleAr: String) {
    VOLUMETRIC_3D("volumetric_3d", "مجسم 3D ذهبي", "شمس وسحب بارزة ثلاثية الأبعاد بوهج ذهبي"),
    MINIMAL_BORDERLESS("minimal_borderless", "مينيمال مضيء", "أيقونة وحرارة صافية عائمة بدون صندوق أو حدود"),
    MOTORSPORT_RADAR("motorsport_radar", "رادار رياضي", "حلقة اتجاه الرياح وعداد حرارة رقمي"),
    FROSTED_NEON_CAPSULE("frosted_neon_capsule", "كبسولة زجاجية", "إطار زجاجي داكن متوهج بإضاءة الطقس");

    companion object {
        fun fromId(id: String): WeatherIconStyle =
            entries.firstOrNull { it.id == id } ?: VOLUMETRIC_3D
    }
}

enum class HeadlightSourceMode(
    val id: String,
    val titleAr: String,
    val subtitleAr: String
) {
    AUTO("AUTO", "تلقائي (OBD2 → GPS)", "شاشة الوكالة / الكانبس و OBD2 أولاً، ثم وقت الغروب وحساس الإضاءة تلقائياً"),
    SYSTEM_ILL("SYSTEM_ILL", "شاشة السيارة ILL", "ربط مباشر مع الوضع الليلي القادم من شاشة الوكالة / سلك ILL"),
    OBD2("OBD2", "OBD2", "قراءة الأنوار من كمبيوتر السيارة مع رجوع تلقائي للغروب"),
    GPS_SUNSET("GPS_SUNSET", "وقت الغروب", "الوضع الكلاسيكي المعتمد على وقت الشروق والغروب فقط");

    companion object {
        fun fromId(raw: String?): HeadlightSourceMode =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: AUTO

        fun normalizeId(raw: String?): String = fromId(raw).id
    }
}

enum class WeatherScreenEffectStyle(val id: String, val titleAr: String, val subtitleAr: String) {
    DYNAMIC_AUTO("dynamic_auto", "تلقائي حسب الجو", "يتحول تلقائياً للمطر أو الغيوم أو الغبار أو الصحو"),
    NEON_RAIN_GLASS("neon_rain_glass", "مطر وقطرات زجاجية", "خيوط مطر متساقطة ولمعان قطرات على الزجاج"),
    VOLUMETRIC_CLOUDS("volumetric_clouds", "غيوم وضباب متحرك", "طبقات سحب ناعمة وضباب يتحرك في أعلى الشاشة"),
    DESERT_DUST_STORM("desert_dust_storm", "غبار وعاصفة رملية", "ذرات غبار ذهبية وتيارات رياح صحراوية متحركة"),
    MINIMAL_EDGE_AURA("minimal_edge_aura", "هالة حواف الشاشة", "مؤثرات خفيفة عند الأطراف لإبقاء السيارة واضحة"),
    OFF("off", "إيقاف المؤثرات", "إيقاف مؤثرات الطقس على الشاشة");

    companion object {
        fun fromId(id: String): WeatherScreenEffectStyle =
            entries.firstOrNull { it.id == id } ?: DYNAMIC_AUTO
    }
}

enum class WeatherEffectPreviewMode(
    val id: String,
    val labelAr: String,
    val overrideWeatherCode: Int?,
    val overrideWindKmh: Int?,
    val overrideConditionAr: String?
) {
    LIVE_AUTO("live_auto", "تلقائي (الطقس الحقيقي)", null, null, null),
    RAIN("rain", "مطر", 63, 22, "أمطار متوسطة"),
    THUNDERSTORM("storm", "عاصفة رعدية", 95, 34, "عاصفة رعدية"),
    CLOUDY("cloudy", "غيوم", 3, 16, "غائم"),
    DUST_SAND("dust", "غبار وعاصفة رملية", 45, 42, "غبار نشط"),
    CLEAR_SUN("clear", "صحو مشمس", 0, 10, "سماء صافية");

    companion object {
        fun fromId(id: String): WeatherEffectPreviewMode =
            entries.firstOrNull { it.id == id } ?: LIVE_AUTO
    }
}

fun resolveHudGlassColor(
    style: HudBackgroundStyle,
    accent: CockpitAccentTheme,
    alpha: Float
): Color {
    val safeAlpha = finiteFloat(alpha, 0.28f).coerceIn(0.03f, 0.92f)
    val base = when (style) {
        HudBackgroundStyle.THEME_HARMONY -> lerp(Color(0xFF070C14), accent.primary, 0.16f)
        else -> style.swatchColor
    }
    return base.copy(alpha = safeAlpha)
}

fun resolveHudGlassColor(
    style: HudBackgroundStyle,
    accent: CockpitAccentPalette,
    alpha: Float
): Color {
    val safeAlpha = finiteFloat(alpha, 0.28f).coerceIn(0.03f, 0.92f)
    val base = when (style) {
        HudBackgroundStyle.THEME_HARMONY -> lerp(Color(0xFF070C14), accent.primary, 0.16f)
        else -> style.swatchColor
    }
    return base.copy(alpha = safeAlpha)
}

data class TabColorConfig(
    val apps: Color = Color(0xFF38BDF8),
    val navigation: Color = Color(0xFFF59E0B),
    val media: Color = Color(0xFFFB923C),
    val maintenance: Color = Color(0xFFE5B84B),
    val vehicle: Color = Color(0xFFE5B84B),
    val customize: Color = Color(0xFFCBD5E1),
    val phone: Color = Color(0xFF34D399)
) {
    fun colorForRoute(route: String): Color = when (route) {
        "apps" -> apps
        "navigation" -> navigation
        "media" -> media
        "maintenance" -> maintenance
        "vehicle" -> vehicle
        "customize" -> customize
        "phone" -> phone
        else -> apps
    }
}

val DEFAULT_DOCK_TABS_ORDER = listOf(
    "apps",
    "navigation",
    "media",
    "maintenance",
    "vehicle",
    "customize",
    "phone"
)

val DEFAULT_HOME_BOTTOM_TILES_ORDER = listOf(
    "tile_engine_temp",
    "tile_gearbox_temp",
    "tile_tire_pressure",
    "trip_meter",
    "tile_maintenance"
)

val DEFAULT_HOME_MIDDLE_WIDGETS_ORDER = listOf(
    "vehicle_hero",
    "weather_widget",
    "prayer_qibla",
    "speedometer",
    "vehicle_badge",
    "themes_4k",
    "smart_library",
    "offroad_mode",
    "road_hazard"
)

val DEFAULT_TOP_BAR_ICONS_ORDER = listOf(
    "layout_editor",
    "compass",
    "connectivity",
    "mini_map"
)

fun clampMiniMapWidthFraction(value: Float): Float =
    finiteFloat(value, 0.50f).coerceIn(0.32f, 0.96f)
fun clampMiniMapHeightFraction(value: Float): Float =
    finiteFloat(value, 0.78f).coerceIn(0.40f, 0.92f)
fun clampBarIconScale(value: Float): Float =
    finiteFloat(value, 1.08f).coerceIn(0.75f, 1.45f)
fun maxScaleForMiddleWidget(widgetKey: String): Float = when (widgetKey) {
    "speedometer", "vehicle_hero" -> 5.00f
    else -> 2.80f
}

fun clampMiddleWidgetScale(value: Float, widgetKey: String? = null): Float =
    finiteFloat(value, 1.0f).coerceIn(
        0.40f,
        if (widgetKey.isNullOrEmpty()) 5.00f else maxScaleForMiddleWidget(widgetKey)
    )
fun clampFreeWidgetOffsetFrac(value: Float): Float =
    finiteFloat(value, 0.50f).coerceIn(-0.65f, 1.65f)
fun clampFloatingAdvisorPosFrac(value: Float, fallback: Float = 0.08f): Float =
    finiteFloat(value, fallback).coerceIn(0.03f, 0.97f)

fun resolveDefaultMiddleWidgetPosition(widgetKey: String, isWide: Boolean): Pair<Float, Float> {
    return if (isWide) {
        when (widgetKey) {
            "prayer_qibla" -> 0.10f to 0.13f
            "vehicle_badge" -> 0.10f to 0.34f
            "themes_4k" -> 0.10f to 0.49f
            "smart_library" -> 0.10f to 0.64f
            "offroad_mode" -> 0.10f to 0.79f
            "road_hazard" -> 0.84f to 0.12f
            "weather_widget" -> 0.46f to 0.16f
            "vehicle_hero" -> 0.46f to 0.60f
            "speedometer" -> 0.83f to 0.52f
            else -> 0.50f to 0.50f
        }
    } else {
        when (widgetKey) {
            "prayer_qibla" -> 0.22f to 0.08f
            "vehicle_badge" -> 0.20f to 0.22f
            "themes_4k" -> 0.20f to 0.33f
            "smart_library" -> 0.20f to 0.44f
            "offroad_mode" -> 0.20f to 0.55f
            "road_hazard" -> 0.78f to 0.24f
            "weather_widget" -> 0.68f to 0.11f
            "vehicle_hero" -> 0.50f to 0.54f
            "speedometer" -> 0.76f to 0.82f
            else -> 0.50f to 0.50f
        }
    }
}

fun clampCompassScale(value: Float): Float =
    finiteFloat(value, 1.0f).coerceIn(0.70f, 1.65f)

fun bringKeyToEnd(currentList: List<String>, defaults: List<String>, key: String): List<String> {
    val current = normalizeOrderedKeys(currentList, defaults).toMutableList()
    if (key in current && current.lastOrNull() != key) {
        current.remove(key)
        current.add(key)
    }
    return current
}

fun normalizeOrderedKeys(rawList: List<String>, defaults: List<String>): List<String> {
    val parsed = rawList.filter { it in defaults }.distinct()
    return parsed + defaults.filterNot { it in parsed }
}

fun moveOrderedKey(currentList: List<String>, defaults: List<String>, key: String, delta: Int): List<String> {
    val current = normalizeOrderedKeys(currentList, defaults).toMutableList()
    val idx = current.indexOf(key)
    if (idx == -1) return current
    val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
    if (idx != targetIdx) {
        val item = current.removeAt(idx)
        current.add(targetIdx, item)
    }
    return current
}

fun swapOrderedKeys(currentList: List<String>, defaults: List<String>, keyA: String, keyB: String): List<String> {
    val current = normalizeOrderedKeys(currentList, defaults).toMutableList()
    if (keyA == keyB) return current
    val idxA = current.indexOf(keyA)
    val idxB = current.indexOf(keyB)
    if (idxA != -1 && idxB != -1) {
        current[idxA] = keyB
        current[idxB] = keyA
    }
    return current
}

const val NAV_APP_BUILTIN_MAP = "__builtin_map__"
const val DOCK_APP_KEY_PREFIX = "app:"
private val VALID_DOCK_PACKAGE_REGEX = Regex("^[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+$")

fun isDockAppShortcutKey(key: String): Boolean = key.startsWith(DOCK_APP_KEY_PREFIX)

fun isValidDockAppPackage(packageName: String): Boolean {
    val clean = packageName.trim()
    return clean.length in 3..128 &&
        ',' !in clean &&
        ':' !in clean &&
        VALID_DOCK_PACKAGE_REGEX.matches(clean)
}

fun dockAppKey(packageName: String): String? {
    val clean = packageName.trim()
    return if (isValidDockAppPackage(clean)) "$DOCK_APP_KEY_PREFIX$clean" else null
}

fun parseDockAppPackage(key: String): String? {
    if (!isDockAppShortcutKey(key)) return null
    val pkg = key.removePrefix(DOCK_APP_KEY_PREFIX).trim()
    return pkg.takeIf { isValidDockAppPackage(it) }
}

fun isValidDockEntryKey(key: String): Boolean =
    key in DEFAULT_DOCK_TABS_ORDER || parseDockAppPackage(key) != null

fun normalizeDockKeys(rawKeys: List<String>): List<String> =
    rawKeys.map { it.trim() }
        .filter { isValidDockEntryKey(it) }
        .distinct()

fun moveDockKeyToIndex(currentList: List<String>, key: String, targetIndex: Int): List<String> {
    val current = normalizeDockKeys(currentList).toMutableList()
    val idx = current.indexOf(key)
    if (idx == -1) return current
    val safeTarget = targetIndex.coerceIn(0, current.lastIndex)
    if (idx != safeTarget) {
        val item = current.removeAt(idx)
        current.add(safeTarget, item)
    }
    return current
}

fun swapDockKeys(currentList: List<String>, keyA: String, keyB: String): List<String> {
    val current = normalizeDockKeys(currentList).toMutableList()
    if (keyA == keyB) return current
    val idxA = current.indexOf(keyA)
    val idxB = current.indexOf(keyB)
    if (idxA != -1 && idxB != -1) {
        current[idxA] = keyB
        current[idxB] = keyA
    }
    return current
}

data class CockpitSettings(
    val odometerKm: Double = 42_500.0,
    val tripKm: Double = 148.4,
    val tripBKm: Double = 36.2,
    val tripElapsedSeconds: Long = 0L,
    val tripCustomScale: Float = 1.0f,
    val backgroundScene: CockpitBackgroundScene = CockpitBackgroundScene.SANDS,
    val uiStylePreset: CockpitUiStylePreset = CockpitUiStylePreset.CLASSIC_GOLD_PILL,
    val accentTheme: CockpitAccentTheme = CockpitAccentTheme.LUXURY_GOLD,
    val tabColors: TabColorConfig = TabColorConfig(),
    val speedometerStyle: SpeedometerStyle = SpeedometerStyle.CLASSIC_ANALOG,
    val speedometerSize: SpeedometerSize = SpeedometerSize.MEDIUM,
    val speedometerBarColorPreset: SpeedometerBarColorPreset = SpeedometerBarColorPreset.THEME_AUTO,
    val eyeComfortLevel: Float = 0.08f,
    val selectedCityId: String = "riyadh",
    val tirePressureUnit: TirePressureUnit = TirePressureUnit.PSI,
    val speedLimitKmh: Int = 80,
    val screenDimensionMode: ScreenDimensionMode = ScreenDimensionMode.AUTO,
    val autoUiScale: Boolean = true,
    val manualUiScale: Float = 1.0f,
    val carSplitRatio: Float = 0.50f,
    val screenMarginDp: Int = 0,
    val leftDockSafePaddingDp: Int = 0,
    val vehicleName: String = "هافال H9 بلاك إيديشن",
    val speedometerCustomScale: Float = 1.18f,
    val hudBackgroundStyle: HudBackgroundStyle = HudBackgroundStyle.THEME_HARMONY,
    val hudBackgroundAlpha: Float = 0.28f,
    val tabBackgroundAlpha: Float = 0.34f,
    val compassCustomScale: Float = 1.0f,
    val visibleDockTabs: List<String> = DEFAULT_DOCK_TABS_ORDER,
    val homeBottomTilesOrder: List<String> = DEFAULT_HOME_BOTTOM_TILES_ORDER,
    val homeMiddleWidgetsOrder: List<String> = DEFAULT_HOME_MIDDLE_WIDGETS_ORDER,
    val middleWidgetPositions: Map<String, Pair<Float, Float>> = emptyMap(),
    val topBarIconsOrder: List<String> = DEFAULT_TOP_BAR_ICONS_ORDER,
    val showHomeVehicleHero: Boolean = true,
    val showHomeSpeedometer: Boolean = true,
    val showHomePrayerWidget: Boolean = true,
    val showHomeWeatherWidget: Boolean = true,
    val showHomeVehicleBadge: Boolean = true,
    val showHomeThemesShortcut: Boolean = true,
    val showHomeSmartLibrary: Boolean = true,
    val showHomeOffRoadShortcut: Boolean = true,
    val showHomeRoadHazardShortcut: Boolean = true,
    val showHomeTripMeter: Boolean = true,
    val homeCarScale: Float = 1.04f,
    val homePrayerScale: Float = 0.88f,
    val homeWeatherScale: Float = 1.0f,
    val homeVehicleBadgeScale: Float = 1.0f,
    val homeThemesShortcutScale: Float = 1.0f,
    val homeSmartLibraryScale: Float = 1.0f,
    val homeOffRoadShortcutScale: Float = 1.0f,
    val homeRoadHazardShortcutScale: Float = 0.95f,
    val showTileEngineTemp: Boolean = true,
    val showTileGearboxTemp: Boolean = true,
    val showTileTirePressure: Boolean = true,
    val showTileMaintenance: Boolean = true,
    val showTileNavigation: Boolean = false,
    val showTopLayoutEditor: Boolean = true,
    val showTopCompass: Boolean = true,
    val showTopWeather: Boolean = true,
    val showTopDimensions: Boolean = false,
    val showTopConnectivity: Boolean = true,
    val showTopMiniMap: Boolean = true,
    val gpsAutoSpeedLimit: Boolean = true,
    val overspeedAlertEnabled: Boolean = true,
    val speedAlertSoundEnabled: Boolean = true,
    val topBarAutoMode: Boolean = true,
    val topBarIconsAlignment: TopIconsAlignment = TopIconsAlignment.LEFT,
    val topBarIconsScale: Float = 1.08f,
    val middleBarIconsScale: Float = 1.10f,
    val bottomBarIconsScale: Float = 1.12f,
    val fontFamilyPreset: CockpitFontFamilyPreset = CockpitFontFamilyPreset.CAIRO,
    val fontScaleMultiplier: Float = 1.12f,
    val boldTextEnabled: Boolean = true,
    val fontColorPreset: CockpitTextColorPreset = CockpitTextColorPreset.THEME_HARMONY,
    val obdAutoConnect: Boolean = true,
    val obdAdapterType: ObdAdapterType = ObdAdapterType.AUTO_SMART,
    val obdPreferredDeviceName: String = "",
    val obdPreferredDeviceAddress: String = "",
    val obdWifiHost: String = "192.168.0.10",
    val obdWifiPort: Int = 35000,
    val miniMapWidthFraction: Float = 0.50f,
    val miniMapHeightFraction: Float = 0.78f,
    val miniMapAutoLaunchGoogleMaps: Boolean = false,
    val tripBackgroundTrackingEnabled: Boolean = true,
    val engineTempWarningC: Int = 105,
    val gearboxTempWarningC: Int = 105,
    val tirePressureAlertPsi: Int = 25,
    val carYawDeg: Float = 135f,
    val carPitchDeg: Float = 0f,
    val carReactiveDrivingEffectsEnabled: Boolean = true,
    val customAccentColorArgb: Long? = null,
    val topIconsColorArgb: Long? = null,
    val middleIconsColorArgb: Long? = null,
    val bottomBarUnifiedColorArgb: Long? = null,
    val preferredPhoneAppPackage: String = "",
    val preferredNavigationAppPackage: String = "",
    val selectedVehicleBrandId: String = "haval",
    val selectedVehicleModelId: String = "haval_h9_2022",
    val selectedVehicleVariantAr: String = "بلاك إيديشن",
    val selectedVehicleColorId: String = "black",
    val weatherIconStyle: WeatherIconStyle = WeatherIconStyle.VOLUMETRIC_3D,
    val weatherScreenEffectStyle: WeatherScreenEffectStyle = WeatherScreenEffectStyle.DYNAMIC_AUTO,
    val weatherEffectPreviewMode: WeatherEffectPreviewMode = WeatherEffectPreviewMode.LIVE_AUTO,
    val smartTipsEnabled: Boolean = true,
    val smartTipsAiAutoEnabled: Boolean = true,
    val smartTipsAutoIntervalMinutes: Int = 20,
    val athkarStartupEnabled: Boolean = true,
    val athkarScreenToggleAudioEnabled: Boolean = true,
    val athkarScreenBannerEnabled: Boolean = true,
    val homeLatitude: Double? = null,
    val homeLongitude: Double? = null,
    val vehicleVin: String = "",
    val vinDecodedMake: String = "",
    val vinDecodedModel: String = "",
    val vinDecodedYear: String = "",
    val vinDecodedEngine: String = "",
    val vinDecodedCountry: String = "",
    val vinDecodedSource: String = "",
    val vinOnboardingSeen: Boolean = false,
    val vinLastReminderEpochDay: Long = 0L,
    val vinSpecsReportJson: String = "",
    // Off-road inclinometer calibration, multi-waypoints, sand tire mode, night vision & offline trail
    val offRoadPitchOffsetDeg: Float = 0f,
    val offRoadRollOffsetDeg: Float = 0f,
    val offRoadRefGx: Float = 0f,
    val offRoadRefGy: Float = 0f,
    val offRoadRefGz: Float = 0f,
    val inclinometerSwapAxes: Boolean = false,
    val inclinometerInvertPitch: Boolean = false,
    val inclinometerInvertRoll: Boolean = false,
    val inclinometerRollWarningDeg: Float = 20f,
    val inclinometerRollDangerDeg: Float = 28f,
    val inclinometerPitchDangerDeg: Float = 30f,
    val inclinometerAudibleAlertEnabled: Boolean = true,
    val btTiltLastDeviceAddress: String = "",
    val btTiltLastDeviceName: String = "",
    val btTiltLastDeviceIsBle: Boolean = false,
    val smartAdvisorVoiceReplyEnabled: Boolean = true,
    val smartAdvisorVoiceName: String = "Puck",
    val lastMorningBriefingEpochDay: Long = 0L,
    val lastAdvisorSessionMillis: Long = 0L,
    val campLatitude: Double? = null,
    val campLongitude: Double? = null,
    val campLabelAr: String = "موقع المخيم / السيارة",
    val offRoadSandTireModeEnabled: Boolean = false,
    val offRoadNightVisionEnabled: Boolean = false,
    val offRoadTiltAudioAlarmEnabled: Boolean = true,
    val offRoadWaypointsJson: String = "",
    val offRoadTrailJson: String = "",
    val offRoadTrailRecordingEnabled: Boolean = false,
    val offRoadFuelInputModeId: String = "dashboard_km",
    val offRoadDashboardRangeInitialKm: Float = 400f,
    val offRoadDashboardRangeRemainingKm: Float = 400f,
    val offRoadRemainingLitersInitial: Float = 60f,
    val offRoadRemainingLiters: Float = 60f,
    val offRoadManualFuelPercent: Int = 75,
    val offRoadTankLiters: Int = 80,
    val offRoadFuelMultiplierId: String = "heavy",
    val offRoadFuelAutoDecrementEnabled: Boolean = true,
    val offRoadFuelGpsDrivenKm: Float = 0f,
    // Auto Day/Night mode driven by Sunrise & Maghrib (including window brightness)
    val autoDayNightEnabled: Boolean = false,
    val autoNightEyeComfortLevel: Float = 0.36f,
    val autoDayNightSwitchBackground: Boolean = false,
    val autoDayBackgroundScene: CockpitBackgroundScene = CockpitBackgroundScene.SANDS,
    val autoNightBackgroundScene: CockpitBackgroundScene = CockpitBackgroundScene.OBSIDIAN_SKY,
    val solarDayBrightness: Float = 0.92f,
    val solarNightBrightness: Float = 0.35f,
    // Official vehicle documents & highway travel rest reminder
    val istimaraExpiryIso: String = "",
    val insuranceExpiryIso: String = "",
    val fahasExpiryIso: String = "",
    val lastDocumentAlertEpochDay: Long = 0L,
    val travelRestReminderEnabled: Boolean = true,
    val travelRestIntervalMinutes: Int = 120,
    // 3-day auto-refreshing AI tips & recurring owner observations cache
    val periodicTipsJson: String = "",
    // Personal Road Hazard Radar (speed bumps, potholes, unpaved sections, speed cameras)
    val roadHazardsJson: String = "",
    val roadHazardRadarEnabled: Boolean = true,
    val roadHazardVoiceEnabled: Boolean = true,
    val roadHazardBackOffsetEnabled: Boolean = true,
    val interactiveTourCompleted: Boolean = false,
    val helpInquiryBadgeEnabled: Boolean = false,
    val periodicTipsLastRefreshMillis: Long = 0L,
    val periodicTipsVehicleKey: String = "",
    val periodicTipsModelUsed: String = "",
    val floatingAdvisorPosXFrac: Float? = null,
    val floatingAdvisorPosYFrac: Float? = null,
    val wakeWordAutoListenEnabled: Boolean = false,
    // Cached OBD2 Gearbox / TCU CAN target & PID + Speedometer calibration
    val cachedTcuHeader: String = "",
    val cachedTcuRxFilter: String = "",
    val cachedTcuPid: String = "",
    val speedCalibrationPercent: Float = 0f,
    val speedCalibrationOffsetKmh: Int = 0,
    // Multi-source Headlights & Turn Signals (AI Box ILL / Canbus / OBD2 BCM / GPS Sunset)
    val lightSourceMode: String = HeadlightSourceMode.AUTO.id,
    val obdTurnSignalSyncEnabled: Boolean = false,
    val canbusListenerEnabled: Boolean = true
)

class CockpitPreferencesRepository(private val context: Context) {
    private suspend inline fun updatePrefs(crossinline block: (MutablePreferences) -> Unit) {
        withContext(NonCancellable + Dispatchers.IO) {
            context.cockpitDataStore.edit { prefs -> block(prefs) }
        }
    }
    private object Keys {
        val ODOMETER_KM = doublePreferencesKey("odometer_km")
        val TRIP_KM = doublePreferencesKey("trip_km")
        val BACKGROUND_SCENE = stringPreferencesKey("background_scene")
        val UI_STYLE_PRESET = stringPreferencesKey("ui_style_preset")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val TAB_COLOR_APPS = longPreferencesKey("tab_color_apps")
        val TAB_COLOR_MAINT = longPreferencesKey("tab_color_maint")
        val TAB_COLOR_NAV = longPreferencesKey("tab_color_nav")
        val TAB_COLOR_MEDIA = longPreferencesKey("tab_color_media")
        val TAB_COLOR_VEHICLE = longPreferencesKey("tab_color_vehicle")
        val TAB_COLOR_CUSTOM = longPreferencesKey("tab_color_custom")
        val TAB_COLOR_PHONE = longPreferencesKey("tab_color_phone")
        val PHONE_TAB_MIGRATED = booleanPreferencesKey("phone_tab_migrated")
        val SPEEDOMETER_STYLE = stringPreferencesKey("speedometer_style")
        val SPEEDOMETER_SIZE = stringPreferencesKey("speedometer_size")
        val EYE_COMFORT_LEVEL = floatPreferencesKey("eye_comfort_level")
        val SELECTED_CITY_ID = stringPreferencesKey("selected_city_id")
        val TIRE_PRESSURE_UNIT = stringPreferencesKey("tire_pressure_unit")
        val SPEED_LIMIT_KMH = intPreferencesKey("speed_limit_kmh")
        val SCREEN_DIMENSION_MODE = stringPreferencesKey("screen_dimension_mode")
        val AUTO_UI_SCALE = booleanPreferencesKey("auto_ui_scale")
        val MANUAL_UI_SCALE = floatPreferencesKey("manual_ui_scale")
        val CAR_SPLIT_RATIO = floatPreferencesKey("car_split_ratio")
        val SCREEN_MARGIN_DP = intPreferencesKey("screen_margin_dp")
        val LEFT_DOCK_SAFE_PADDING_DP = intPreferencesKey("left_dock_safe_padding_dp")
        val VEHICLE_NAME = stringPreferencesKey("vehicle_name")
        val SPEEDOMETER_CUSTOM_SCALE = floatPreferencesKey("speedometer_custom_scale")
        val HUD_BG_STYLE = stringPreferencesKey("hud_bg_style")
        val HUD_BG_ALPHA = floatPreferencesKey("hud_bg_alpha")
        val TAB_BG_ALPHA = floatPreferencesKey("tab_bg_alpha")
        val COMPASS_CUSTOM_SCALE = floatPreferencesKey("compass_custom_scale")
        val TRIP_B_KM = doublePreferencesKey("trip_b_km")
        val TRIP_ELAPSED_SECONDS = longPreferencesKey("trip_elapsed_seconds")
        val TRIP_CUSTOM_SCALE = floatPreferencesKey("trip_custom_scale")
        val SPEEDOMETER_BAR_COLOR = stringPreferencesKey("speedometer_bar_color")
        val VISIBLE_DOCK_TABS = stringPreferencesKey("visible_dock_tabs")
        val HOME_BOTTOM_TILES_ORDER = stringPreferencesKey("home_bottom_tiles_order")
        val HOME_MIDDLE_WIDGETS_ORDER = stringPreferencesKey("home_middle_widgets_order")
        val TOP_BAR_ICONS_ORDER = stringPreferencesKey("top_bar_icons_order")
        val SHOW_HOME_VEHICLE_HERO = booleanPreferencesKey("show_home_vehicle_hero")
        val SHOW_HOME_SPEEDOMETER = booleanPreferencesKey("show_home_speedometer")
        val SHOW_HOME_PRAYER_WIDGET = booleanPreferencesKey("show_home_prayer_widget")
        val SHOW_HOME_WEATHER_WIDGET = booleanPreferencesKey("show_home_weather_widget")
        val SHOW_HOME_VEHICLE_BADGE = booleanPreferencesKey("show_home_vehicle_badge")
        val SHOW_HOME_THEMES_SHORTCUT = booleanPreferencesKey("show_home_themes_shortcut")
        val SHOW_HOME_SMART_LIBRARY = booleanPreferencesKey("show_home_smart_library")
        val SHOW_HOME_OFFROAD_SHORTCUT = booleanPreferencesKey("show_home_offroad_shortcut")
        val SHOW_HOME_ROAD_HAZARD_SHORTCUT = booleanPreferencesKey("show_home_road_hazard_shortcut")
        val SHOW_HOME_TRIP_METER = booleanPreferencesKey("show_home_trip_meter")
        val HOME_CAR_SCALE = floatPreferencesKey("home_car_scale")
        val HOME_PRAYER_SCALE = floatPreferencesKey("home_prayer_scale")
        val HOME_WEATHER_SCALE = floatPreferencesKey("home_weather_scale")
        val HOME_VEHICLE_BADGE_SCALE = floatPreferencesKey("home_vehicle_badge_scale")
        val HOME_THEMES_SHORTCUT_SCALE = floatPreferencesKey("home_themes_shortcut_scale")
        val HOME_SMART_LIBRARY_SCALE = floatPreferencesKey("home_smart_library_scale")
        val HOME_OFFROAD_SHORTCUT_SCALE = floatPreferencesKey("home_offroad_shortcut_scale")
        val HOME_ROAD_HAZARD_SHORTCUT_SCALE = floatPreferencesKey("home_road_hazard_shortcut_scale")
        val POS_CAR_X = floatPreferencesKey("pos_car_x")
        val POS_CAR_Y = floatPreferencesKey("pos_car_y")
        val POS_SPEED_X = floatPreferencesKey("pos_speed_x")
        val POS_SPEED_Y = floatPreferencesKey("pos_speed_y")
        val POS_PRAYER_X = floatPreferencesKey("pos_prayer_x")
        val POS_PRAYER_Y = floatPreferencesKey("pos_prayer_y")
        val POS_WEATHER_X = floatPreferencesKey("pos_weather_x")
        val POS_WEATHER_Y = floatPreferencesKey("pos_weather_y")
        val POS_VEHICLE_BADGE_X = floatPreferencesKey("pos_vehicle_badge_x")
        val POS_VEHICLE_BADGE_Y = floatPreferencesKey("pos_vehicle_badge_y")
        val POS_THEMES_4K_X = floatPreferencesKey("pos_themes_4k_x")
        val POS_THEMES_4K_Y = floatPreferencesKey("pos_themes_4k_y")
        val POS_SMART_LIBRARY_X = floatPreferencesKey("pos_smart_library_x")
        val POS_SMART_LIBRARY_Y = floatPreferencesKey("pos_smart_library_y")
        val POS_OFFROAD_MODE_X = floatPreferencesKey("pos_offroad_mode_x")
        val POS_OFFROAD_MODE_Y = floatPreferencesKey("pos_offroad_mode_y")
        val POS_ROAD_HAZARD_X = floatPreferencesKey("pos_road_hazard_x")
        val POS_ROAD_HAZARD_Y = floatPreferencesKey("pos_road_hazard_y")
        val SHOW_TILE_ENGINE_TEMP = booleanPreferencesKey("show_tile_engine_temp")
        val SHOW_TILE_GEARBOX_TEMP = booleanPreferencesKey("show_tile_gearbox_temp")
        val SHOW_TILE_TIRE_PRESSURE = booleanPreferencesKey("show_tile_tire_pressure")
        val SHOW_TILE_MAINTENANCE = booleanPreferencesKey("show_tile_maintenance")
        val SHOW_TILE_NAVIGATION = booleanPreferencesKey("show_tile_navigation")
        val SHOW_TOP_LAYOUT_EDITOR = booleanPreferencesKey("show_top_layout_editor")
        val SHOW_TOP_COMPASS = booleanPreferencesKey("show_top_compass")
        val SHOW_TOP_WEATHER = booleanPreferencesKey("show_top_weather")
        val SHOW_TOP_DIMENSIONS = booleanPreferencesKey("show_top_dimensions")
        val SHOW_TOP_CONNECTIVITY = booleanPreferencesKey("show_top_connectivity")
        val SHOW_TOP_MINI_MAP = booleanPreferencesKey("show_top_mini_map")
        val GPS_AUTO_SPEED_LIMIT = booleanPreferencesKey("gps_auto_speed_limit")
        val OVERSPEED_ALERT_ENABLED = booleanPreferencesKey("overspeed_alert_enabled")
        val SPEED_ALERT_SOUND_ENABLED = booleanPreferencesKey("speed_alert_sound_enabled")
        val TOP_BAR_AUTO_MODE = booleanPreferencesKey("top_bar_auto_mode")
        val TOP_BAR_ICONS_ALIGNMENT = stringPreferencesKey("top_bar_icons_alignment")
        val TOP_BAR_ICONS_SCALE = floatPreferencesKey("top_bar_icons_scale")
        val MIDDLE_BAR_ICONS_SCALE = floatPreferencesKey("middle_bar_icons_scale")
        val BOTTOM_BAR_ICONS_SCALE = floatPreferencesKey("bottom_bar_icons_scale")
        val FONT_FAMILY_PRESET = stringPreferencesKey("font_family_preset")
        val FONT_SCALE_MULTIPLIER = floatPreferencesKey("font_scale_multiplier")
        val BOLD_TEXT_ENABLED = booleanPreferencesKey("bold_text_enabled")
        val FONT_COLOR_PRESET = stringPreferencesKey("font_color_preset")
        val OBD_AUTO_CONNECT = booleanPreferencesKey("obd_auto_connect")
        val OBD_ADAPTER_TYPE = stringPreferencesKey("obd_adapter_type")
        val OBD_DEVICE_NAME = stringPreferencesKey("obd_device_name")
        val OBD_DEVICE_ADDRESS = stringPreferencesKey("obd_device_address")
        val OBD_WIFI_HOST = stringPreferencesKey("obd_wifi_host")
        val OBD_WIFI_PORT = intPreferencesKey("obd_wifi_port")
        val MINI_MAP_WIDTH_FRACTION = floatPreferencesKey("mini_map_width_fraction")
        val MINI_MAP_HEIGHT_FRACTION = floatPreferencesKey("mini_map_height_fraction")
        val MINI_MAP_AUTO_LAUNCH_GMAPS = booleanPreferencesKey("mini_map_auto_launch_gmaps")
        val TRIP_BACKGROUND_TRACKING_ENABLED = booleanPreferencesKey("trip_background_tracking_enabled")
        val ENGINE_TEMP_WARNING_C = intPreferencesKey("engine_temp_warning_c")
        val GEARBOX_TEMP_WARNING_C = intPreferencesKey("gearbox_temp_warning_c")
        val TIRE_PRESSURE_ALERT_PSI = intPreferencesKey("tire_pressure_alert_psi")
        val CAR_YAW_DEG = floatPreferencesKey("car_yaw_deg")
        val CAR_PITCH_DEG = floatPreferencesKey("car_pitch_deg")
        val CAR_REACTIVE_DRIVING_EFFECTS_ENABLED = booleanPreferencesKey("car_reactive_driving_effects_enabled")
        val CUSTOM_ACCENT_COLOR_ARGB = longPreferencesKey("custom_accent_color_argb")
        val TOP_ICONS_COLOR_ARGB = longPreferencesKey("top_icons_color_argb")
        val MIDDLE_ICONS_COLOR_ARGB = longPreferencesKey("middle_icons_color_argb")
        val BOTTOM_BAR_UNIFIED_COLOR_ARGB = longPreferencesKey("bottom_bar_unified_color_argb")
        val PREFERRED_PHONE_APP_PACKAGE = stringPreferencesKey("preferred_phone_app_package")
        val PREFERRED_NAVIGATION_APP_PACKAGE = stringPreferencesKey("preferred_navigation_app_package")
        val SELECTED_VEHICLE_BRAND_ID = stringPreferencesKey("selected_vehicle_brand_id")
        val SELECTED_VEHICLE_MODEL_ID = stringPreferencesKey("selected_vehicle_model_id")
        val SELECTED_VEHICLE_VARIANT_AR = stringPreferencesKey("selected_vehicle_variant_ar")
        val SELECTED_VEHICLE_COLOR_ID = stringPreferencesKey("selected_vehicle_color_id")
        val WEATHER_ICON_STYLE = stringPreferencesKey("weather_icon_style")
        val WEATHER_SCREEN_EFFECT_STYLE = stringPreferencesKey("weather_screen_effect_style")
        val WEATHER_EFFECT_PREVIEW_MODE = stringPreferencesKey("weather_effect_preview_mode")
        val SMART_TIPS_ENABLED = booleanPreferencesKey("smart_tips_enabled")
        val SMART_TIPS_AI_AUTO_ENABLED = booleanPreferencesKey("smart_tips_ai_auto_enabled")
        val SMART_TIPS_INTERVAL_MIN = intPreferencesKey("smart_tips_interval_min")
        val ATHKAR_STARTUP_ENABLED = booleanPreferencesKey("athkar_startup_enabled")
        val ATHKAR_SCREEN_AUDIO_ENABLED = booleanPreferencesKey("athkar_screen_audio_enabled")
        val ATHKAR_SCREEN_BANNER_ENABLED = booleanPreferencesKey("athkar_screen_banner_enabled")
        val HOME_LATITUDE = doublePreferencesKey("home_latitude")
        val HOME_LONGITUDE = doublePreferencesKey("home_longitude")
        val VEHICLE_VIN = stringPreferencesKey("vehicle_vin")
        val VIN_DECODED_MAKE = stringPreferencesKey("vin_decoded_make")
        val VIN_DECODED_MODEL = stringPreferencesKey("vin_decoded_model")
        val VIN_DECODED_YEAR = stringPreferencesKey("vin_decoded_year")
        val VIN_DECODED_ENGINE = stringPreferencesKey("vin_decoded_engine")
        val VIN_DECODED_COUNTRY = stringPreferencesKey("vin_decoded_country")
        val VIN_DECODED_SOURCE = stringPreferencesKey("vin_decoded_source")
        val VIN_ONBOARDING_SEEN = booleanPreferencesKey("vin_onboarding_seen")
        val VIN_LAST_REMINDER_EPOCH_DAY = longPreferencesKey("vin_last_reminder_epoch_day")
        val VIN_SPECS_REPORT_JSON = stringPreferencesKey("vin_specs_report_json")
        val OFFROAD_PITCH_OFFSET_DEG = floatPreferencesKey("offroad_pitch_offset_deg")
        val OFFROAD_ROLL_OFFSET_DEG = floatPreferencesKey("offroad_roll_offset_deg")
        val CAMP_LATITUDE = doublePreferencesKey("camp_latitude")
        val CAMP_LONGITUDE = doublePreferencesKey("camp_longitude")
        val CAMP_LABEL_AR = stringPreferencesKey("camp_label_ar")
        val OFFROAD_SAND_TIRE_MODE = booleanPreferencesKey("offroad_sand_tire_mode")
        val OFFROAD_NIGHT_VISION = booleanPreferencesKey("offroad_night_vision")
        val OFFROAD_TILT_AUDIO_ALARM = booleanPreferencesKey("offroad_tilt_audio_alarm")
        val OFFROAD_REF_GX = floatPreferencesKey("offroad_ref_gx")
        val OFFROAD_REF_GY = floatPreferencesKey("offroad_ref_gy")
        val OFFROAD_REF_GZ = floatPreferencesKey("offroad_ref_gz")
        val INCLINOMETER_SWAP_AXES = booleanPreferencesKey("inclinometer_swap_axes")
        val INCLINOMETER_INVERT_PITCH = booleanPreferencesKey("inclinometer_invert_pitch")
        val INCLINOMETER_INVERT_ROLL = booleanPreferencesKey("inclinometer_invert_roll")
        val INCLINOMETER_ROLL_WARNING_DEG = floatPreferencesKey("inclinometer_roll_warning_deg")
        val INCLINOMETER_ROLL_DANGER_DEG = floatPreferencesKey("inclinometer_roll_danger_deg")
        val INCLINOMETER_PITCH_DANGER_DEG = floatPreferencesKey("inclinometer_pitch_danger_deg")
        val INCLINOMETER_AUDIBLE_ALERT_ENABLED = booleanPreferencesKey("inclinometer_audible_alert_enabled")
        val BT_TILT_LAST_ADDRESS = stringPreferencesKey("bt_tilt_last_address")
        val BT_TILT_LAST_NAME = stringPreferencesKey("bt_tilt_last_name")
        val BT_TILT_LAST_IS_BLE = booleanPreferencesKey("bt_tilt_last_is_ble")
        val SMART_ADVISOR_VOICE_REPLY_ENABLED = booleanPreferencesKey("smart_advisor_voice_reply_enabled")
        val SMART_ADVISOR_VOICE_NAME = stringPreferencesKey("smart_advisor_voice_name")
        val LAST_MORNING_BRIEFING_EPOCH_DAY = longPreferencesKey("last_morning_briefing_epoch_day")
        val LAST_ADVISOR_SESSION_MILLIS = longPreferencesKey("last_advisor_session_millis")
        val OFFROAD_WAYPOINTS_JSON = stringPreferencesKey("offroad_waypoints_json")
        val OFFROAD_TRAIL_JSON = stringPreferencesKey("offroad_trail_json")
        val OFFROAD_TRAIL_RECORDING = booleanPreferencesKey("offroad_trail_recording")
        val OFFROAD_FUEL_INPUT_MODE = stringPreferencesKey("offroad_fuel_input_mode")
        val OFFROAD_DASHBOARD_RANGE_INITIAL_KM = floatPreferencesKey("offroad_dashboard_range_initial_km")
        val OFFROAD_DASHBOARD_RANGE_REMAINING_KM = floatPreferencesKey("offroad_dashboard_range_remaining_km")
        val OFFROAD_REMAINING_LITERS_INITIAL = floatPreferencesKey("offroad_remaining_liters_initial")
        val OFFROAD_REMAINING_LITERS = floatPreferencesKey("offroad_remaining_liters")
        val OFFROAD_MANUAL_FUEL_PERCENT = intPreferencesKey("offroad_manual_fuel_percent")
        val OFFROAD_TANK_LITERS = intPreferencesKey("offroad_tank_liters")
        val OFFROAD_FUEL_MULTIPLIER = stringPreferencesKey("offroad_fuel_multiplier")
        val OFFROAD_FUEL_AUTO_DECREMENT = booleanPreferencesKey("offroad_fuel_auto_decrement")
        val OFFROAD_FUEL_GPS_DRIVEN_KM = floatPreferencesKey("offroad_fuel_gps_driven_km")
        val AUTO_DAY_NIGHT_ENABLED = booleanPreferencesKey("auto_day_night_enabled")
        val AUTO_NIGHT_EYE_COMFORT = floatPreferencesKey("auto_night_eye_comfort")
        val AUTO_DAY_NIGHT_SWITCH_BG = booleanPreferencesKey("auto_day_night_switch_bg")
        val AUTO_DAY_BG_SCENE = stringPreferencesKey("auto_day_bg_scene")
        val AUTO_NIGHT_BG_SCENE = stringPreferencesKey("auto_night_bg_scene")
        val SOLAR_DAY_BRIGHTNESS = floatPreferencesKey("solar_day_brightness")
        val SOLAR_NIGHT_BRIGHTNESS = floatPreferencesKey("solar_night_brightness")
        val ISTIMARA_EXPIRY_ISO = stringPreferencesKey("istimara_expiry_iso")
        val INSURANCE_EXPIRY_ISO = stringPreferencesKey("insurance_expiry_iso")
        val FAHAS_EXPIRY_ISO = stringPreferencesKey("fahas_expiry_iso")
        val LAST_DOC_ALERT_EPOCH_DAY = longPreferencesKey("last_doc_alert_epoch_day")
        val TRAVEL_REST_ENABLED = booleanPreferencesKey("travel_rest_enabled")
        val TRAVEL_REST_INTERVAL_MIN = intPreferencesKey("travel_rest_interval_min")
        val PERIODIC_TIPS_JSON = stringPreferencesKey("periodic_tips_json")
        val PERIODIC_TIPS_LAST_REFRESH_MS = longPreferencesKey("periodic_tips_last_refresh_ms")
        val PERIODIC_TIPS_VEHICLE_KEY = stringPreferencesKey("periodic_tips_vehicle_key")
        val PERIODIC_TIPS_MODEL_USED = stringPreferencesKey("periodic_tips_model_used")
        val ROAD_HAZARDS_JSON = stringPreferencesKey("road_hazards_json")
        val ROAD_HAZARD_RADAR_ENABLED = booleanPreferencesKey("road_hazard_radar_enabled")
        val ROAD_HAZARD_VOICE_ENABLED = booleanPreferencesKey("road_hazard_voice_enabled")
        val ROAD_HAZARD_BACK_OFFSET_ENABLED = booleanPreferencesKey("road_hazard_back_offset_enabled")
        val INTERACTIVE_TOUR_COMPLETED = booleanPreferencesKey("interactive_tour_completed")
        val HELP_INQUIRY_BADGE_ENABLED = booleanPreferencesKey("help_inquiry_badge_enabled")
        val FLOATING_ADVISOR_POS_X = floatPreferencesKey("floating_advisor_pos_x")
        val FLOATING_ADVISOR_POS_Y = floatPreferencesKey("floating_advisor_pos_y")
        val WAKE_WORD_AUTO_LISTEN_ENABLED = booleanPreferencesKey("wake_word_auto_listen_enabled")
        val CACHED_TCU_HEADER = stringPreferencesKey("cached_tcu_header")
        val CACHED_TCU_RX_FILTER = stringPreferencesKey("cached_tcu_rx_filter")
        val CACHED_TCU_PID = stringPreferencesKey("cached_tcu_pid")
        val SPEED_CALIBRATION_PERCENT = floatPreferencesKey("speed_calibration_percent")
        val SPEED_CALIBRATION_OFFSET_KMH = intPreferencesKey("speed_calibration_offset_kmh")
        val LIGHT_SOURCE_MODE = stringPreferencesKey("light_source_mode")
        val OBD_TURN_SIGNAL_SYNC_ENABLED = booleanPreferencesKey("obd_turn_signal_sync_enabled")
        val CANBUS_LISTENER_ENABLED = booleanPreferencesKey("canbus_listener_enabled")
    }

    val settingsFlow: Flow<CockpitSettings> = context.cockpitDataStore.data.map { prefs ->
        val accent = CockpitAccentTheme.fromId(
            prefs[Keys.ACCENT_THEME] ?: CockpitAccentTheme.LUXURY_GOLD.id
        )
        val customAccentArgb = prefs[Keys.CUSTOM_ACCENT_COLOR_ARGB]
        val topIconsColorArgb = prefs[Keys.TOP_ICONS_COLOR_ARGB]
        val middleIconsColorArgb = prefs[Keys.MIDDLE_ICONS_COLOR_ARGB]
        val bottomUnifiedColorArgb = prefs[Keys.BOTTOM_BAR_UNIFIED_COLOR_ARGB]
        val effectiveDefaultPrimary = customAccentArgb?.let { Color(it.toInt()) } ?: accent.primary
        val effectiveDefaultSecondary = if (customAccentArgb != null) lerp(effectiveDefaultPrimary, Color.White, 0.26f) else accent.secondary
        val defaultTab = TabColorConfig(
            apps = effectiveDefaultSecondary,
            navigation = Color(0xFFF59E0B),
            media = Color(0xFFFB923C),
            maintenance = effectiveDefaultPrimary,
            vehicle = effectiveDefaultPrimary,
            customize = Color(0xFFCBD5E1),
            phone = Color(0xFF34D399)
        )
        val tabColors = TabColorConfig(
            apps = prefs[Keys.TAB_COLOR_APPS]?.let { Color(it.toInt()) } ?: defaultTab.apps,
            navigation = prefs[Keys.TAB_COLOR_NAV]?.let { Color(it.toInt()) } ?: defaultTab.navigation,
            media = prefs[Keys.TAB_COLOR_MEDIA]?.let { Color(it.toInt()) } ?: defaultTab.media,
            maintenance = prefs[Keys.TAB_COLOR_MAINT]?.let { Color(it.toInt()) } ?: defaultTab.maintenance,
            vehicle = prefs[Keys.TAB_COLOR_VEHICLE]?.let { Color(it.toInt()) } ?: defaultTab.vehicle,
            customize = prefs[Keys.TAB_COLOR_CUSTOM]?.let { Color(it.toInt()) } ?: defaultTab.customize,
            phone = prefs[Keys.TAB_COLOR_PHONE]?.let { Color(it.toInt()) } ?: defaultTab.phone
        )
        val phoneMigrated = prefs[Keys.PHONE_TAB_MIGRATED] ?: false
        val parsedTabs = prefs[Keys.VISIBLE_DOCK_TABS]?.let { raw ->
            if (raw.isEmpty()) emptyList()
            else normalizeDockKeys(raw.split(","))
        } ?: DEFAULT_DOCK_TABS_ORDER
        val visibleTabs = if (!phoneMigrated && "phone" !in parsedTabs) {
            parsedTabs + "phone"
        } else {
            parsedTabs
        }

        val homeTilesOrder = prefs[Keys.HOME_BOTTOM_TILES_ORDER]?.let { raw ->
            val parsed = raw.split(",").filter { it in DEFAULT_HOME_BOTTOM_TILES_ORDER }.distinct()
            parsed + DEFAULT_HOME_BOTTOM_TILES_ORDER.filterNot { it in parsed }
        } ?: DEFAULT_HOME_BOTTOM_TILES_ORDER

        val homeMiddleOrder = prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER]?.let { raw ->
            normalizeOrderedKeys(raw.split(","), DEFAULT_HOME_MIDDLE_WIDGETS_ORDER)
        } ?: DEFAULT_HOME_MIDDLE_WIDGETS_ORDER

        val topIconsOrder = prefs[Keys.TOP_BAR_ICONS_ORDER]?.let { raw ->
            val parsed = raw.split(",").filter { it in DEFAULT_TOP_BAR_ICONS_ORDER }.distinct()
            parsed + DEFAULT_TOP_BAR_ICONS_ORDER.filterNot { it in parsed }
        } ?: DEFAULT_TOP_BAR_ICONS_ORDER

        val freePositions = buildMap {
            val carX = prefs[Keys.POS_CAR_X]
            val carY = prefs[Keys.POS_CAR_Y]
            if (carX != null && carY != null) {
                put("vehicle_hero", clampFreeWidgetOffsetFrac(carX) to clampFreeWidgetOffsetFrac(carY))
            }
            val spdX = prefs[Keys.POS_SPEED_X]
            val spdY = prefs[Keys.POS_SPEED_Y]
            if (spdX != null && spdY != null) {
                put("speedometer", clampFreeWidgetOffsetFrac(spdX) to clampFreeWidgetOffsetFrac(spdY))
            }
            val prayX = prefs[Keys.POS_PRAYER_X]
            val prayY = prefs[Keys.POS_PRAYER_Y]
            if (prayX != null && prayY != null) {
                put("prayer_qibla", clampFreeWidgetOffsetFrac(prayX) to clampFreeWidgetOffsetFrac(prayY))
            }
            val wX = prefs[Keys.POS_WEATHER_X]
            val wY = prefs[Keys.POS_WEATHER_Y]
            if (wX != null && wY != null) {
                put("weather_widget", clampFreeWidgetOffsetFrac(wX) to clampFreeWidgetOffsetFrac(wY))
            }
            val vbX = prefs[Keys.POS_VEHICLE_BADGE_X]
            val vbY = prefs[Keys.POS_VEHICLE_BADGE_Y]
            if (vbX != null && vbY != null) {
                put("vehicle_badge", clampFreeWidgetOffsetFrac(vbX) to clampFreeWidgetOffsetFrac(vbY))
            }
            val thX = prefs[Keys.POS_THEMES_4K_X]
            val thY = prefs[Keys.POS_THEMES_4K_Y]
            if (thX != null && thY != null) {
                put("themes_4k", clampFreeWidgetOffsetFrac(thX) to clampFreeWidgetOffsetFrac(thY))
            }
            val slX = prefs[Keys.POS_SMART_LIBRARY_X]
            val slY = prefs[Keys.POS_SMART_LIBRARY_Y]
            if (slX != null && slY != null) {
                put("smart_library", clampFreeWidgetOffsetFrac(slX) to clampFreeWidgetOffsetFrac(slY))
            }
            val orX = prefs[Keys.POS_OFFROAD_MODE_X]
            val orY = prefs[Keys.POS_OFFROAD_MODE_Y]
            if (orX != null && orY != null) {
                put("offroad_mode", clampFreeWidgetOffsetFrac(orX) to clampFreeWidgetOffsetFrac(orY))
            }
            val rhX = prefs[Keys.POS_ROAD_HAZARD_X]
            val rhY = prefs[Keys.POS_ROAD_HAZARD_Y]
            if (rhX != null && rhY != null) {
                put("road_hazard", clampFreeWidgetOffsetFrac(rhX) to clampFreeWidgetOffsetFrac(rhY))
            }
        }

        CockpitSettings(
            odometerKm = finiteDouble(prefs[Keys.ODOMETER_KM] ?: 42_500.0, 42_500.0).coerceAtLeast(0.0),
            tripKm = finiteDouble(prefs[Keys.TRIP_KM] ?: 148.4, 148.4).coerceAtLeast(0.0),
            tripBKm = finiteDouble(prefs[Keys.TRIP_B_KM] ?: 36.2, 36.2).coerceAtLeast(0.0),
            tripElapsedSeconds = (prefs[Keys.TRIP_ELAPSED_SECONDS] ?: 0L).coerceAtLeast(0L),
            tripCustomScale = finiteFloat(prefs[Keys.TRIP_CUSTOM_SCALE] ?: 1.0f, 1.0f).coerceIn(0.75f, 1.55f),
            backgroundScene = CockpitBackgroundScene.fromId(
                prefs[Keys.BACKGROUND_SCENE] ?: CockpitBackgroundScene.SANDS.id
            ),
            uiStylePreset = CockpitUiStylePreset.fromId(
                prefs[Keys.UI_STYLE_PRESET] ?: CockpitUiStylePreset.CLASSIC_GOLD_PILL.id
            ),
            accentTheme = accent,
            tabColors = tabColors,
            speedometerStyle = SpeedometerStyle.fromId(
                prefs[Keys.SPEEDOMETER_STYLE] ?: SpeedometerStyle.CLASSIC_ANALOG.id
            ),
            speedometerSize = SpeedometerSize.fromId(
                prefs[Keys.SPEEDOMETER_SIZE] ?: SpeedometerSize.MEDIUM.id
            ),
            speedometerBarColorPreset = SpeedometerBarColorPreset.fromId(
                prefs[Keys.SPEEDOMETER_BAR_COLOR] ?: SpeedometerBarColorPreset.THEME_AUTO.id
            ),
            eyeComfortLevel = finiteFloat(prefs[Keys.EYE_COMFORT_LEVEL] ?: 0.08f, 0.08f).coerceIn(0f, 0.5f),
            selectedCityId = prefs[Keys.SELECTED_CITY_ID] ?: "riyadh",
            tirePressureUnit = TirePressureUnit.fromId(
                prefs[Keys.TIRE_PRESSURE_UNIT] ?: TirePressureUnit.PSI.id
            ),
            speedLimitKmh = (prefs[Keys.SPEED_LIMIT_KMH] ?: 80).coerceIn(40, 200),
            screenDimensionMode = ScreenDimensionMode.fromId(
                prefs[Keys.SCREEN_DIMENSION_MODE] ?: ScreenDimensionMode.AUTO.id
            ),
            autoUiScale = prefs[Keys.AUTO_UI_SCALE] ?: true,
            manualUiScale = finiteFloat(prefs[Keys.MANUAL_UI_SCALE] ?: 1.0f, 1.0f).coerceIn(0.82f, 1.20f),
            carSplitRatio = finiteFloat(prefs[Keys.CAR_SPLIT_RATIO] ?: 0.50f, 0.50f).coerceIn(0.36f, 0.64f),
            screenMarginDp = (prefs[Keys.SCREEN_MARGIN_DP] ?: 0).coerceIn(0, 28),
            leftDockSafePaddingDp = (prefs[Keys.LEFT_DOCK_SAFE_PADDING_DP] ?: 0).coerceIn(0, 110),
            vehicleName = prefs[Keys.VEHICLE_NAME]?.trim()?.take(48)?.takeIf { it.isNotBlank() } ?: "هافال H9 بلاك إيديشن",
            speedometerCustomScale = clampMiddleWidgetScale(prefs[Keys.SPEEDOMETER_CUSTOM_SCALE] ?: 1.18f, "speedometer"),
            hudBackgroundStyle = HudBackgroundStyle.fromId(
                prefs[Keys.HUD_BG_STYLE] ?: HudBackgroundStyle.THEME_HARMONY.id
            ),
            hudBackgroundAlpha = finiteFloat(prefs[Keys.HUD_BG_ALPHA] ?: 0.28f, 0.28f).coerceIn(0.05f, 0.85f),
            tabBackgroundAlpha = finiteFloat(prefs[Keys.TAB_BG_ALPHA] ?: 0.34f, 0.34f).coerceIn(0.05f, 0.88f),
            compassCustomScale = clampCompassScale(prefs[Keys.COMPASS_CUSTOM_SCALE] ?: 1.0f),
            visibleDockTabs = visibleTabs,
            homeBottomTilesOrder = homeTilesOrder,
            homeMiddleWidgetsOrder = homeMiddleOrder,
            middleWidgetPositions = freePositions,
            topBarIconsOrder = topIconsOrder,
            showHomeVehicleHero = prefs[Keys.SHOW_HOME_VEHICLE_HERO] ?: true,
            showHomeSpeedometer = prefs[Keys.SHOW_HOME_SPEEDOMETER] ?: true,
            showHomePrayerWidget = prefs[Keys.SHOW_HOME_PRAYER_WIDGET] ?: true,
            showHomeWeatherWidget = prefs[Keys.SHOW_HOME_WEATHER_WIDGET] ?: true,
            showHomeVehicleBadge = prefs[Keys.SHOW_HOME_VEHICLE_BADGE] ?: true,
            showHomeThemesShortcut = prefs[Keys.SHOW_HOME_THEMES_SHORTCUT] ?: true,
            showHomeSmartLibrary = prefs[Keys.SHOW_HOME_SMART_LIBRARY] ?: true,
            showHomeOffRoadShortcut = prefs[Keys.SHOW_HOME_OFFROAD_SHORTCUT] ?: true,
            showHomeRoadHazardShortcut = prefs[Keys.SHOW_HOME_ROAD_HAZARD_SHORTCUT] ?: true,
            showHomeTripMeter = prefs[Keys.SHOW_HOME_TRIP_METER] ?: true,
            homeCarScale = clampMiddleWidgetScale(prefs[Keys.HOME_CAR_SCALE] ?: 1.04f, "vehicle_hero"),
            homePrayerScale = clampMiddleWidgetScale(prefs[Keys.HOME_PRAYER_SCALE] ?: 0.88f, "prayer_qibla"),
            homeWeatherScale = clampMiddleWidgetScale(prefs[Keys.HOME_WEATHER_SCALE] ?: 1.0f, "weather_widget"),
            homeVehicleBadgeScale = clampMiddleWidgetScale(prefs[Keys.HOME_VEHICLE_BADGE_SCALE] ?: 1.0f, "vehicle_badge"),
            homeThemesShortcutScale = clampMiddleWidgetScale(prefs[Keys.HOME_THEMES_SHORTCUT_SCALE] ?: 1.0f, "themes_4k"),
            homeSmartLibraryScale = clampMiddleWidgetScale(prefs[Keys.HOME_SMART_LIBRARY_SCALE] ?: 1.0f, "smart_library"),
            homeOffRoadShortcutScale = clampMiddleWidgetScale(prefs[Keys.HOME_OFFROAD_SHORTCUT_SCALE] ?: 1.0f, "offroad_mode"),
            homeRoadHazardShortcutScale = clampMiddleWidgetScale(prefs[Keys.HOME_ROAD_HAZARD_SHORTCUT_SCALE] ?: 0.95f, "road_hazard"),
            showTileEngineTemp = prefs[Keys.SHOW_TILE_ENGINE_TEMP] ?: true,
            showTileGearboxTemp = prefs[Keys.SHOW_TILE_GEARBOX_TEMP] ?: true,
            showTileTirePressure = prefs[Keys.SHOW_TILE_TIRE_PRESSURE] ?: true,
            showTileMaintenance = prefs[Keys.SHOW_TILE_MAINTENANCE] ?: true,
            showTileNavigation = prefs[Keys.SHOW_TILE_NAVIGATION] ?: false,
            showTopLayoutEditor = prefs[Keys.SHOW_TOP_LAYOUT_EDITOR] ?: true,
            showTopCompass = prefs[Keys.SHOW_TOP_COMPASS] ?: true,
            showTopWeather = prefs[Keys.SHOW_TOP_WEATHER] ?: true,
            showTopDimensions = prefs[Keys.SHOW_TOP_DIMENSIONS] ?: false,
            showTopConnectivity = prefs[Keys.SHOW_TOP_CONNECTIVITY] ?: true,
            showTopMiniMap = prefs[Keys.SHOW_TOP_MINI_MAP] ?: true,
            gpsAutoSpeedLimit = prefs[Keys.GPS_AUTO_SPEED_LIMIT] ?: true,
            overspeedAlertEnabled = prefs[Keys.OVERSPEED_ALERT_ENABLED] ?: true,
            speedAlertSoundEnabled = prefs[Keys.SPEED_ALERT_SOUND_ENABLED] ?: true,
            topBarAutoMode = prefs[Keys.TOP_BAR_AUTO_MODE] ?: true,
            topBarIconsAlignment = TopIconsAlignment.fromId(
                prefs[Keys.TOP_BAR_ICONS_ALIGNMENT] ?: TopIconsAlignment.LEFT.id
            ),
            topBarIconsScale = clampBarIconScale(prefs[Keys.TOP_BAR_ICONS_SCALE] ?: 1.08f),
            middleBarIconsScale = clampBarIconScale(prefs[Keys.MIDDLE_BAR_ICONS_SCALE] ?: 1.10f),
            bottomBarIconsScale = clampBarIconScale(prefs[Keys.BOTTOM_BAR_ICONS_SCALE] ?: 1.12f),
            fontFamilyPreset = CockpitFontFamilyPreset.fromId(
                prefs[Keys.FONT_FAMILY_PRESET] ?: CockpitFontFamilyPreset.CAIRO.id
            ),
            fontScaleMultiplier = finiteFloat(prefs[Keys.FONT_SCALE_MULTIPLIER] ?: 1.12f, 1.12f).coerceIn(0.92f, 1.36f),
            boldTextEnabled = prefs[Keys.BOLD_TEXT_ENABLED] ?: true,
            fontColorPreset = CockpitTextColorPreset.fromId(
                prefs[Keys.FONT_COLOR_PRESET] ?: CockpitTextColorPreset.THEME_HARMONY.id
            ),
            obdAutoConnect = prefs[Keys.OBD_AUTO_CONNECT] ?: true,
            obdAdapterType = ObdAdapterType.fromId(
                prefs[Keys.OBD_ADAPTER_TYPE] ?: ObdAdapterType.AUTO_SMART.id
            ),
            obdPreferredDeviceName = prefs[Keys.OBD_DEVICE_NAME] ?: "",
            obdPreferredDeviceAddress = prefs[Keys.OBD_DEVICE_ADDRESS] ?: "",
            obdWifiHost = prefs[Keys.OBD_WIFI_HOST]?.trim()?.takeIf { isValidObdWifiHost(it) } ?: "192.168.0.10",
            obdWifiPort = (prefs[Keys.OBD_WIFI_PORT] ?: 35000).coerceIn(1, 65535),
            miniMapWidthFraction = clampMiniMapWidthFraction(prefs[Keys.MINI_MAP_WIDTH_FRACTION] ?: 0.50f),
            miniMapHeightFraction = clampMiniMapHeightFraction(prefs[Keys.MINI_MAP_HEIGHT_FRACTION] ?: 0.78f),
            miniMapAutoLaunchGoogleMaps = prefs[Keys.MINI_MAP_AUTO_LAUNCH_GMAPS] ?: false,
            tripBackgroundTrackingEnabled = prefs[Keys.TRIP_BACKGROUND_TRACKING_ENABLED] ?: true,
            engineTempWarningC = (prefs[Keys.ENGINE_TEMP_WARNING_C] ?: 105).coerceIn(80, 130),
            gearboxTempWarningC = (prefs[Keys.GEARBOX_TEMP_WARNING_C] ?: 105).coerceIn(80, 130),
            tirePressureAlertPsi = (prefs[Keys.TIRE_PRESSURE_ALERT_PSI] ?: 25).coerceIn(18, 29),
            carYawDeg = (((finiteFloat(prefs[Keys.CAR_YAW_DEG] ?: 135f, 135f)) % 360f) + 360f) % 360f,
            carPitchDeg = finiteFloat(prefs[Keys.CAR_PITCH_DEG] ?: 0f, 0f).coerceIn(-12f, 14f),
            carReactiveDrivingEffectsEnabled = prefs[Keys.CAR_REACTIVE_DRIVING_EFFECTS_ENABLED] ?: true,
            customAccentColorArgb = customAccentArgb,
            topIconsColorArgb = topIconsColorArgb,
            middleIconsColorArgb = middleIconsColorArgb,
            bottomBarUnifiedColorArgb = bottomUnifiedColorArgb,
            preferredPhoneAppPackage = prefs[Keys.PREFERRED_PHONE_APP_PACKAGE].orEmpty().trim().take(128),
            preferredNavigationAppPackage = prefs[Keys.PREFERRED_NAVIGATION_APP_PACKAGE].orEmpty().trim().take(128),
            selectedVehicleBrandId = VehicleBrand.fromId(prefs[Keys.SELECTED_VEHICLE_BRAND_ID] ?: "haval").id,
            selectedVehicleModelId = resolveVehicleModel(prefs[Keys.SELECTED_VEHICLE_MODEL_ID] ?: "haval_h9_2022").id,
            selectedVehicleVariantAr = prefs[Keys.SELECTED_VEHICLE_VARIANT_AR]?.trim()?.take(48)?.takeIf { it.isNotBlank() } ?: "بلاك إيديشن",
            selectedVehicleColorId = VehicleColorOption.fromId(prefs[Keys.SELECTED_VEHICLE_COLOR_ID] ?: "black").id,
            weatherIconStyle = WeatherIconStyle.fromId(
                prefs[Keys.WEATHER_ICON_STYLE] ?: WeatherIconStyle.VOLUMETRIC_3D.id
            ),
            weatherScreenEffectStyle = WeatherScreenEffectStyle.fromId(
                prefs[Keys.WEATHER_SCREEN_EFFECT_STYLE] ?: WeatherScreenEffectStyle.DYNAMIC_AUTO.id
            ),
            weatherEffectPreviewMode = WeatherEffectPreviewMode.fromId(
                prefs[Keys.WEATHER_EFFECT_PREVIEW_MODE] ?: WeatherEffectPreviewMode.LIVE_AUTO.id
            ),
            smartTipsEnabled = prefs[Keys.SMART_TIPS_ENABLED] ?: true,
            smartTipsAiAutoEnabled = prefs[Keys.SMART_TIPS_AI_AUTO_ENABLED] ?: true,
            smartTipsAutoIntervalMinutes = (prefs[Keys.SMART_TIPS_INTERVAL_MIN] ?: 20).coerceIn(5, 120),
            athkarStartupEnabled = prefs[Keys.ATHKAR_STARTUP_ENABLED] ?: true,
            athkarScreenToggleAudioEnabled = prefs[Keys.ATHKAR_SCREEN_AUDIO_ENABLED] ?: true,
            athkarScreenBannerEnabled = prefs[Keys.ATHKAR_SCREEN_BANNER_ENABLED] ?: true,
            homeLatitude = prefs[Keys.HOME_LATITUDE]?.takeIf {
                it.isFinite() && it in -90.0..90.0 &&
                    prefs[Keys.HOME_LONGITUDE]?.let { lon -> lon.isFinite() && lon in -180.0..180.0 } == true
            },
            homeLongitude = prefs[Keys.HOME_LONGITUDE]?.takeIf {
                it.isFinite() && it in -180.0..180.0 &&
                    prefs[Keys.HOME_LATITUDE]?.let { lat -> lat.isFinite() && lat in -90.0..90.0 } == true
            },
            vehicleVin = prefs[Keys.VEHICLE_VIN].orEmpty().trim().take(17),
            vinDecodedMake = prefs[Keys.VIN_DECODED_MAKE].orEmpty().trim().take(48),
            vinDecodedModel = prefs[Keys.VIN_DECODED_MODEL].orEmpty().trim().take(48),
            vinDecodedYear = prefs[Keys.VIN_DECODED_YEAR].orEmpty().trim().take(8),
            vinDecodedEngine = prefs[Keys.VIN_DECODED_ENGINE].orEmpty().trim().take(64),
            vinDecodedCountry = prefs[Keys.VIN_DECODED_COUNTRY].orEmpty().trim().take(40),
            vinDecodedSource = prefs[Keys.VIN_DECODED_SOURCE].orEmpty().trim().take(64),
            vinOnboardingSeen = prefs[Keys.VIN_ONBOARDING_SEEN] ?: false,
            vinLastReminderEpochDay = (prefs[Keys.VIN_LAST_REMINDER_EPOCH_DAY] ?: 0L).coerceAtLeast(0L),
            vinSpecsReportJson = prefs[Keys.VIN_SPECS_REPORT_JSON].orEmpty(),
            offRoadPitchOffsetDeg = finiteFloat(prefs[Keys.OFFROAD_PITCH_OFFSET_DEG] ?: 0f, 0f).coerceIn(-85f, 85f),
            offRoadRollOffsetDeg = finiteFloat(prefs[Keys.OFFROAD_ROLL_OFFSET_DEG] ?: 0f, 0f).coerceIn(-85f, 85f),
            offRoadRefGx = finiteFloat(prefs[Keys.OFFROAD_REF_GX] ?: 0f, 0f).coerceIn(-25f, 25f),
            offRoadRefGy = finiteFloat(prefs[Keys.OFFROAD_REF_GY] ?: 0f, 0f).coerceIn(-25f, 25f),
            offRoadRefGz = finiteFloat(prefs[Keys.OFFROAD_REF_GZ] ?: 0f, 0f).coerceIn(-25f, 25f),
            inclinometerSwapAxes = prefs[Keys.INCLINOMETER_SWAP_AXES] ?: false,
            inclinometerInvertPitch = prefs[Keys.INCLINOMETER_INVERT_PITCH] ?: false,
            inclinometerInvertRoll = prefs[Keys.INCLINOMETER_INVERT_ROLL] ?: false,
            inclinometerRollWarningDeg = finiteFloat(prefs[Keys.INCLINOMETER_ROLL_WARNING_DEG] ?: 20f, 20f).coerceIn(10f, 35f),
            inclinometerRollDangerDeg = finiteFloat(prefs[Keys.INCLINOMETER_ROLL_DANGER_DEG] ?: 28f, 28f).coerceIn(15f, 42f),
            inclinometerPitchDangerDeg = finiteFloat(prefs[Keys.INCLINOMETER_PITCH_DANGER_DEG] ?: 30f, 30f).coerceIn(15f, 42f),
            inclinometerAudibleAlertEnabled = prefs[Keys.INCLINOMETER_AUDIBLE_ALERT_ENABLED]
                ?: (prefs[Keys.OFFROAD_TILT_AUDIO_ALARM] ?: true),
            btTiltLastDeviceAddress = prefs[Keys.BT_TILT_LAST_ADDRESS].orEmpty().trim().take(32),
            btTiltLastDeviceName = prefs[Keys.BT_TILT_LAST_NAME].orEmpty().trim().take(64),
            btTiltLastDeviceIsBle = prefs[Keys.BT_TILT_LAST_IS_BLE] ?: false,
            smartAdvisorVoiceReplyEnabled = prefs[Keys.SMART_ADVISOR_VOICE_REPLY_ENABLED] ?: true,
            smartAdvisorVoiceName = normalizeSmartAdvisorVoiceName(prefs[Keys.SMART_ADVISOR_VOICE_NAME]),
            lastMorningBriefingEpochDay = (prefs[Keys.LAST_MORNING_BRIEFING_EPOCH_DAY] ?: 0L).coerceAtLeast(0L),
            lastAdvisorSessionMillis = (prefs[Keys.LAST_ADVISOR_SESSION_MILLIS] ?: 0L).coerceAtLeast(0L),
            campLatitude = prefs[Keys.CAMP_LATITUDE]?.takeIf {
                it.isFinite() && it in -90.0..90.0 &&
                    prefs[Keys.CAMP_LONGITUDE]?.let { lon -> lon.isFinite() && lon in -180.0..180.0 } == true
            },
            campLongitude = prefs[Keys.CAMP_LONGITUDE]?.takeIf {
                it.isFinite() && it in -180.0..180.0 &&
                    prefs[Keys.CAMP_LATITUDE]?.let { lat -> lat.isFinite() && lat in -90.0..90.0 } == true
            },
            campLabelAr = prefs[Keys.CAMP_LABEL_AR]?.trim()?.take(40)?.takeIf { it.isNotBlank() } ?: "موقع المخيم / السيارة",
            offRoadSandTireModeEnabled = prefs[Keys.OFFROAD_SAND_TIRE_MODE] ?: false,
            offRoadNightVisionEnabled = prefs[Keys.OFFROAD_NIGHT_VISION] ?: false,
            offRoadTiltAudioAlarmEnabled = prefs[Keys.INCLINOMETER_AUDIBLE_ALERT_ENABLED]
                ?: (prefs[Keys.OFFROAD_TILT_AUDIO_ALARM] ?: true),
            offRoadWaypointsJson = prefs[Keys.OFFROAD_WAYPOINTS_JSON].orEmpty().take(32_768),
            offRoadTrailJson = prefs[Keys.OFFROAD_TRAIL_JSON].orEmpty().take(96_000),
            offRoadTrailRecordingEnabled = prefs[Keys.OFFROAD_TRAIL_RECORDING] ?: false,
            offRoadFuelInputModeId = prefs[Keys.OFFROAD_FUEL_INPUT_MODE] ?: "dashboard_km",
            offRoadDashboardRangeInitialKm = finiteFloat(prefs[Keys.OFFROAD_DASHBOARD_RANGE_INITIAL_KM] ?: 400f, 400f).coerceIn(0f, 1500f),
            offRoadDashboardRangeRemainingKm = finiteFloat(prefs[Keys.OFFROAD_DASHBOARD_RANGE_REMAINING_KM] ?: 400f, 400f).coerceIn(0f, 1500f),
            offRoadRemainingLitersInitial = finiteFloat(prefs[Keys.OFFROAD_REMAINING_LITERS_INITIAL] ?: 60f, 60f).coerceIn(0f, 250f),
            offRoadRemainingLiters = finiteFloat(prefs[Keys.OFFROAD_REMAINING_LITERS] ?: 60f, 60f).coerceIn(0f, 250f),
            offRoadManualFuelPercent = (prefs[Keys.OFFROAD_MANUAL_FUEL_PERCENT] ?: 75).coerceIn(0, 100),
            offRoadTankLiters = (prefs[Keys.OFFROAD_TANK_LITERS] ?: 80).coerceIn(40, 180),
            offRoadFuelMultiplierId = prefs[Keys.OFFROAD_FUEL_MULTIPLIER] ?: "heavy",
            offRoadFuelAutoDecrementEnabled = prefs[Keys.OFFROAD_FUEL_AUTO_DECREMENT] ?: true,
            offRoadFuelGpsDrivenKm = finiteFloat(prefs[Keys.OFFROAD_FUEL_GPS_DRIVEN_KM] ?: 0f, 0f).coerceAtLeast(0f),
            autoDayNightEnabled = prefs[Keys.AUTO_DAY_NIGHT_ENABLED] ?: false,
            autoNightEyeComfortLevel = finiteFloat(prefs[Keys.AUTO_NIGHT_EYE_COMFORT] ?: 0.36f, 0.36f).coerceIn(0.10f, 0.50f),
            autoDayNightSwitchBackground = prefs[Keys.AUTO_DAY_NIGHT_SWITCH_BG] ?: false,
            autoDayBackgroundScene = CockpitBackgroundScene.fromId(
                prefs[Keys.AUTO_DAY_BG_SCENE] ?: CockpitBackgroundScene.SANDS.id
            ),
            autoNightBackgroundScene = CockpitBackgroundScene.fromId(
                prefs[Keys.AUTO_NIGHT_BG_SCENE] ?: CockpitBackgroundScene.OBSIDIAN_SKY.id
            ),
            solarDayBrightness = finiteFloat(prefs[Keys.SOLAR_DAY_BRIGHTNESS] ?: 0.92f, 0.92f).coerceIn(0.25f, 1.0f),
            solarNightBrightness = finiteFloat(prefs[Keys.SOLAR_NIGHT_BRIGHTNESS] ?: 0.35f, 0.35f).coerceIn(0.15f, 0.85f),
            istimaraExpiryIso = prefs[Keys.ISTIMARA_EXPIRY_ISO].orEmpty().trim().take(10),
            insuranceExpiryIso = prefs[Keys.INSURANCE_EXPIRY_ISO].orEmpty().trim().take(10),
            fahasExpiryIso = prefs[Keys.FAHAS_EXPIRY_ISO].orEmpty().trim().take(10),
            lastDocumentAlertEpochDay = (prefs[Keys.LAST_DOC_ALERT_EPOCH_DAY] ?: 0L).coerceAtLeast(0L),
            travelRestReminderEnabled = prefs[Keys.TRAVEL_REST_ENABLED] ?: true,
            travelRestIntervalMinutes = (prefs[Keys.TRAVEL_REST_INTERVAL_MIN] ?: 120).coerceIn(30, 240),
            periodicTipsJson = prefs[Keys.PERIODIC_TIPS_JSON].orEmpty().take(131_072),
            periodicTipsLastRefreshMillis = (prefs[Keys.PERIODIC_TIPS_LAST_REFRESH_MS] ?: 0L).coerceAtLeast(0L),
            periodicTipsVehicleKey = prefs[Keys.PERIODIC_TIPS_VEHICLE_KEY].orEmpty().trim().take(140),
            periodicTipsModelUsed = prefs[Keys.PERIODIC_TIPS_MODEL_USED].orEmpty().trim().take(48),
            roadHazardsJson = prefs[Keys.ROAD_HAZARDS_JSON].orEmpty().take(65_536),
            roadHazardRadarEnabled = prefs[Keys.ROAD_HAZARD_RADAR_ENABLED] ?: true,
            roadHazardVoiceEnabled = prefs[Keys.ROAD_HAZARD_VOICE_ENABLED] ?: true,
            roadHazardBackOffsetEnabled = prefs[Keys.ROAD_HAZARD_BACK_OFFSET_ENABLED] ?: true,
            interactiveTourCompleted = prefs[Keys.INTERACTIVE_TOUR_COMPLETED] ?: false,
            helpInquiryBadgeEnabled = prefs[Keys.HELP_INQUIRY_BADGE_ENABLED] ?: false,
            floatingAdvisorPosXFrac = prefs[Keys.FLOATING_ADVISOR_POS_X]?.takeIf { it.isFinite() }?.let {
                clampFloatingAdvisorPosFrac(it, 0.08f)
            },
            floatingAdvisorPosYFrac = prefs[Keys.FLOATING_ADVISOR_POS_Y]?.takeIf { it.isFinite() }?.let {
                clampFloatingAdvisorPosFrac(it, 0.80f)
            },
            wakeWordAutoListenEnabled = prefs[Keys.WAKE_WORD_AUTO_LISTEN_ENABLED] ?: false,
            cachedTcuHeader = prefs[Keys.CACHED_TCU_HEADER].orEmpty().trim().uppercase().take(8),
            cachedTcuRxFilter = prefs[Keys.CACHED_TCU_RX_FILTER].orEmpty().trim().uppercase().take(8),
            cachedTcuPid = prefs[Keys.CACHED_TCU_PID].orEmpty().trim().uppercase().take(12),
            speedCalibrationPercent = finiteFloat(prefs[Keys.SPEED_CALIBRATION_PERCENT] ?: 0f, 0f).coerceIn(-10f, 10f),
            speedCalibrationOffsetKmh = (prefs[Keys.SPEED_CALIBRATION_OFFSET_KMH] ?: 0).coerceIn(-8, 8),
            lightSourceMode = HeadlightSourceMode.normalizeId(prefs[Keys.LIGHT_SOURCE_MODE]),
            obdTurnSignalSyncEnabled = prefs[Keys.OBD_TURN_SIGNAL_SYNC_ENABLED] ?: false,
            canbusListenerEnabled = prefs[Keys.CANBUS_LISTENER_ENABLED] ?: true
        )
    }

    suspend fun setOdometerKm(value: Double) {
        if (!value.isFinite()) return
        updatePrefs { it[Keys.ODOMETER_KM] = value.coerceAtLeast(0.0) }
    }

    suspend fun addDistanceKm(deltaKm: Double) {
        if (!deltaKm.isFinite() || deltaKm <= 0.0) return
        updatePrefs { prefs ->
            val currentOdo = finiteDouble(prefs[Keys.ODOMETER_KM] ?: 42_500.0, 42_500.0).coerceAtLeast(0.0)
            val currentTrip = finiteDouble(prefs[Keys.TRIP_KM] ?: 148.4, 148.4).coerceAtLeast(0.0)
            val currentTripB = finiteDouble(prefs[Keys.TRIP_B_KM] ?: 36.2, 36.2).coerceAtLeast(0.0)
            prefs[Keys.ODOMETER_KM] = currentOdo + deltaKm
            prefs[Keys.TRIP_KM] = currentTrip + deltaKm
            prefs[Keys.TRIP_B_KM] = currentTripB + deltaKm
        }
    }

    suspend fun resetTrip() {
        updatePrefs {
            it[Keys.TRIP_KM] = 0.0
            it[Keys.TRIP_ELAPSED_SECONDS] = 0L
        }
    }

    suspend fun resetTripB() {
        updatePrefs { it[Keys.TRIP_B_KM] = 0.0 }
    }

    suspend fun resetAllTripMeters() {
        updatePrefs {
            it[Keys.TRIP_KM] = 0.0
            it[Keys.TRIP_B_KM] = 0.0
            it[Keys.TRIP_ELAPSED_SECONDS] = 0L
        }
    }

    suspend fun resetAllMetersIncludingOdometer() {
        updatePrefs {
            it[Keys.TRIP_KM] = 0.0
            it[Keys.TRIP_B_KM] = 0.0
            it[Keys.TRIP_ELAPSED_SECONDS] = 0L
            it[Keys.ODOMETER_KM] = 0.0
        }
    }

    suspend fun addTripElapsedSeconds(deltaSeconds: Long) {
        if (deltaSeconds <= 0L) return
        updatePrefs { prefs ->
            val current = prefs[Keys.TRIP_ELAPSED_SECONDS] ?: 0L
            prefs[Keys.TRIP_ELAPSED_SECONDS] = current + deltaSeconds
        }
    }

    suspend fun setTripCustomScale(scale: Float) {
        updatePrefs { it[Keys.TRIP_CUSTOM_SCALE] = finiteFloat(scale, 1.0f).coerceIn(0.75f, 1.55f) }
    }

    private fun resolveCurrentDockTabs(prefs: MutablePreferences): MutableList<String> {
        val migrated = prefs[Keys.PHONE_TAB_MIGRATED] ?: false
        val current = prefs[Keys.VISIBLE_DOCK_TABS]?.let { raw ->
            if (raw.isEmpty()) emptyList() else normalizeDockKeys(raw.split(","))
        } ?: DEFAULT_DOCK_TABS_ORDER
        val resolved = if (!migrated && "phone" !in current) current + "phone" else current
        return resolved.toMutableList()
    }

    suspend fun setDockTabVisible(route: String, visible: Boolean) {
        if (!isValidDockEntryKey(route)) return
        updatePrefs { prefs ->
            prefs[Keys.PHONE_TAB_MIGRATED] = true
            val current = resolveCurrentDockTabs(prefs)
            val updated = if (visible) {
                if (route in current) current else current + route
            } else {
                current.filterNot { it == route }
            }
            prefs[Keys.VISIBLE_DOCK_TABS] = updated.joinToString(",")
        }
    }

    suspend fun moveDockTab(route: String, delta: Int) {
        updatePrefs { prefs ->
            prefs[Keys.PHONE_TAB_MIGRATED] = true
            val current = resolveCurrentDockTabs(prefs)
            val idx = current.indexOf(route)
            if (idx == -1) return@updatePrefs
            val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
            if (idx != targetIdx) {
                val item = current.removeAt(idx)
                current.add(targetIdx, item)
                prefs[Keys.VISIBLE_DOCK_TABS] = current.joinToString(",")
            }
        }
    }

    suspend fun moveDockTabToIndex(key: String, targetIndex: Int) {
        if (!isValidDockEntryKey(key)) return
        updatePrefs { prefs ->
            prefs[Keys.PHONE_TAB_MIGRATED] = true
            val updated = moveDockKeyToIndex(resolveCurrentDockTabs(prefs), key, targetIndex)
            prefs[Keys.VISIBLE_DOCK_TABS] = updated.joinToString(",")
        }
    }

    suspend fun swapDockTabs(routeA: String, routeB: String) {
        if (routeA == routeB) return
        updatePrefs { prefs ->
            prefs[Keys.PHONE_TAB_MIGRATED] = true
            val updated = swapDockKeys(resolveCurrentDockTabs(prefs), routeA, routeB)
            prefs[Keys.VISIBLE_DOCK_TABS] = updated.joinToString(",")
        }
    }

    suspend fun addDockAppShortcut(packageName: String, targetIndex: Int? = null) {
        val key = dockAppKey(packageName) ?: return
        updatePrefs { prefs ->
            prefs[Keys.PHONE_TAB_MIGRATED] = true
            val current = resolveCurrentDockTabs(prefs)
            if (key in current) {
                if (targetIndex != null) {
                    val moved = moveDockKeyToIndex(current, key, targetIndex)
                    prefs[Keys.VISIBLE_DOCK_TABS] = moved.joinToString(",")
                }
                return@updatePrefs
            }
            val safeIndex = (targetIndex ?: current.size).coerceIn(0, current.size)
            current.add(safeIndex, key)
            prefs[Keys.VISIBLE_DOCK_TABS] = current.joinToString(",")
        }
    }

    suspend fun replaceDockItemWithApp(oldKey: String, packageName: String) {
        val newKey = dockAppKey(packageName) ?: return
        updatePrefs { prefs ->
            prefs[Keys.PHONE_TAB_MIGRATED] = true
            val current = resolveCurrentDockTabs(prefs)
            val oldIdx = current.indexOf(oldKey)
            if (oldIdx == -1) {
                if (newKey !in current) {
                    current.add(newKey)
                }
            } else {
                val existingNewIdx = current.indexOf(newKey)
                if (existingNewIdx != -1) {
                    current[oldIdx] = newKey
                    current[existingNewIdx] = oldKey
                } else {
                    current[oldIdx] = newKey
                }
            }
            prefs[Keys.VISIBLE_DOCK_TABS] = current.joinToString(",")
        }
    }

    suspend fun moveHomeBottomTile(tileKey: String, delta: Int) {
        updatePrefs { prefs ->
            val parsed = prefs[Keys.HOME_BOTTOM_TILES_ORDER]?.let { raw ->
                val list = raw.split(",").filter { it in DEFAULT_HOME_BOTTOM_TILES_ORDER }.distinct()
                list + DEFAULT_HOME_BOTTOM_TILES_ORDER.filterNot { it in list }
            } ?: DEFAULT_HOME_BOTTOM_TILES_ORDER
            val current = parsed.toMutableList()
            val idx = current.indexOf(tileKey)
            if (idx == -1) return@updatePrefs
            val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
            if (idx != targetIdx) {
                val item = current.removeAt(idx)
                current.add(targetIdx, item)
                prefs[Keys.HOME_BOTTOM_TILES_ORDER] = current.joinToString(",")
            }
        }
    }

    suspend fun swapHomeBottomTiles(keyA: String, keyB: String) {
        if (keyA == keyB) return
        updatePrefs { prefs ->
            val parsed = prefs[Keys.HOME_BOTTOM_TILES_ORDER]?.let { raw ->
                val list = raw.split(",").filter { it in DEFAULT_HOME_BOTTOM_TILES_ORDER }.distinct()
                list + DEFAULT_HOME_BOTTOM_TILES_ORDER.filterNot { it in list }
            } ?: DEFAULT_HOME_BOTTOM_TILES_ORDER
            val current = parsed.toMutableList()
            val idxA = current.indexOf(keyA)
            val idxB = current.indexOf(keyB)
            if (idxA != -1 && idxB != -1) {
                current[idxA] = keyB
                current[idxB] = keyA
                prefs[Keys.HOME_BOTTOM_TILES_ORDER] = current.joinToString(",")
            }
        }
    }

    suspend fun moveTopIcon(iconKey: String, delta: Int) {
        updatePrefs { prefs ->
            val parsed = prefs[Keys.TOP_BAR_ICONS_ORDER]?.let { raw ->
                val list = raw.split(",").filter { it in DEFAULT_TOP_BAR_ICONS_ORDER }.distinct()
                list + DEFAULT_TOP_BAR_ICONS_ORDER.filterNot { it in list }
            } ?: DEFAULT_TOP_BAR_ICONS_ORDER
            val current = parsed.toMutableList()
            val idx = current.indexOf(iconKey)
            if (idx == -1) return@updatePrefs
            val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
            if (idx != targetIdx) {
                val item = current.removeAt(idx)
                current.add(targetIdx, item)
                prefs[Keys.TOP_BAR_ICONS_ORDER] = current.joinToString(",")
            }
        }
    }

    suspend fun swapTopIcons(keyA: String, keyB: String) {
        if (keyA == keyB) return
        updatePrefs { prefs ->
            val parsed = prefs[Keys.TOP_BAR_ICONS_ORDER]?.let { raw ->
                val list = raw.split(",").filter { it in DEFAULT_TOP_BAR_ICONS_ORDER }.distinct()
                list + DEFAULT_TOP_BAR_ICONS_ORDER.filterNot { it in list }
            } ?: DEFAULT_TOP_BAR_ICONS_ORDER
            val current = parsed.toMutableList()
            val idxA = current.indexOf(keyA)
            val idxB = current.indexOf(keyB)
            if (idxA != -1 && idxB != -1) {
                current[idxA] = keyB
                current[idxB] = keyA
                prefs[Keys.TOP_BAR_ICONS_ORDER] = current.joinToString(",")
            }
        }
    }

    suspend fun moveHomeMiddleWidget(widgetKey: String, delta: Int) {
        updatePrefs { prefs ->
            val current = prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER]?.split(",") ?: DEFAULT_HOME_MIDDLE_WIDGETS_ORDER
            val updated = moveOrderedKey(current, DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, widgetKey, delta)
            prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER] = updated.joinToString(",")
        }
    }

    private fun positionKeysForMiddleWidget(widgetKey: String): Pair<Preferences.Key<Float>, Preferences.Key<Float>>? = when (widgetKey) {
        "vehicle_hero" -> Keys.POS_CAR_X to Keys.POS_CAR_Y
        "speedometer" -> Keys.POS_SPEED_X to Keys.POS_SPEED_Y
        "prayer_qibla" -> Keys.POS_PRAYER_X to Keys.POS_PRAYER_Y
        "weather_widget" -> Keys.POS_WEATHER_X to Keys.POS_WEATHER_Y
        "vehicle_badge" -> Keys.POS_VEHICLE_BADGE_X to Keys.POS_VEHICLE_BADGE_Y
        "themes_4k" -> Keys.POS_THEMES_4K_X to Keys.POS_THEMES_4K_Y
        "smart_library" -> Keys.POS_SMART_LIBRARY_X to Keys.POS_SMART_LIBRARY_Y
        "offroad_mode" -> Keys.POS_OFFROAD_MODE_X to Keys.POS_OFFROAD_MODE_Y
        "road_hazard" -> Keys.POS_ROAD_HAZARD_X to Keys.POS_ROAD_HAZARD_Y
        else -> null
    }

    suspend fun swapHomeMiddleWidgets(keyA: String, keyB: String, isWide: Boolean = true) {
        if (keyA == keyB) return
        updatePrefs { prefs ->
            val current = prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER]?.split(",") ?: DEFAULT_HOME_MIDDLE_WIDGETS_ORDER
            val updated = swapOrderedKeys(current, DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, keyA, keyB)
            prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER] = updated.joinToString(",")

            val keysA = positionKeysForMiddleWidget(keyA)
            val keysB = positionKeysForMiddleWidget(keyB)
            if (keysA != null && keysB != null) {
                val defaultA = resolveDefaultMiddleWidgetPosition(keyA, isWide)
                val defaultB = resolveDefaultMiddleWidgetPosition(keyB, isWide)
                val posAX = clampFreeWidgetOffsetFrac(prefs[keysA.first] ?: defaultA.first)
                val posAY = clampFreeWidgetOffsetFrac(prefs[keysA.second] ?: defaultA.second)
                val posBX = clampFreeWidgetOffsetFrac(prefs[keysB.first] ?: defaultB.first)
                val posBY = clampFreeWidgetOffsetFrac(prefs[keysB.second] ?: defaultB.second)
                prefs[keysA.first] = posBX
                prefs[keysA.second] = posBY
                prefs[keysB.first] = posAX
                prefs[keysB.second] = posAY
            }
        }
    }

    suspend fun setHomeMiddleWidgetScale(widgetKey: String, scale: Float) {
        when (widgetKey) {
            "speedometer" -> setSpeedometerCustomScale(scale)
            "vehicle_hero" -> updatePrefs { it[Keys.HOME_CAR_SCALE] = clampMiddleWidgetScale(scale, "vehicle_hero") }
            "prayer_qibla" -> updatePrefs { it[Keys.HOME_PRAYER_SCALE] = clampMiddleWidgetScale(scale, "prayer_qibla") }
            "weather_widget" -> updatePrefs { it[Keys.HOME_WEATHER_SCALE] = clampMiddleWidgetScale(scale, "weather_widget") }
            "vehicle_badge" -> updatePrefs { it[Keys.HOME_VEHICLE_BADGE_SCALE] = clampMiddleWidgetScale(scale, "vehicle_badge") }
            "themes_4k" -> updatePrefs { it[Keys.HOME_THEMES_SHORTCUT_SCALE] = clampMiddleWidgetScale(scale, "themes_4k") }
            "smart_library" -> updatePrefs { it[Keys.HOME_SMART_LIBRARY_SCALE] = clampMiddleWidgetScale(scale, "smart_library") }
            "offroad_mode" -> updatePrefs { it[Keys.HOME_OFFROAD_SHORTCUT_SCALE] = clampMiddleWidgetScale(scale, "offroad_mode") }
            "road_hazard" -> updatePrefs { it[Keys.HOME_ROAD_HAZARD_SHORTCUT_SCALE] = clampMiddleWidgetScale(scale, "road_hazard") }
        }
    }

    suspend fun setMiddleWidgetPosition(widgetKey: String, xFrac: Float, yFrac: Float) {
        val sx = clampFreeWidgetOffsetFrac(xFrac)
        val sy = clampFreeWidgetOffsetFrac(yFrac)
        updatePrefs { prefs ->
            when (widgetKey) {
                "vehicle_hero" -> {
                    prefs[Keys.POS_CAR_X] = sx
                    prefs[Keys.POS_CAR_Y] = sy
                }
                "speedometer" -> {
                    prefs[Keys.POS_SPEED_X] = sx
                    prefs[Keys.POS_SPEED_Y] = sy
                }
                "prayer_qibla" -> {
                    prefs[Keys.POS_PRAYER_X] = sx
                    prefs[Keys.POS_PRAYER_Y] = sy
                }
                "weather_widget" -> {
                    prefs[Keys.POS_WEATHER_X] = sx
                    prefs[Keys.POS_WEATHER_Y] = sy
                }
                "vehicle_badge" -> {
                    prefs[Keys.POS_VEHICLE_BADGE_X] = sx
                    prefs[Keys.POS_VEHICLE_BADGE_Y] = sy
                }
                "themes_4k" -> {
                    prefs[Keys.POS_THEMES_4K_X] = sx
                    prefs[Keys.POS_THEMES_4K_Y] = sy
                }
                "smart_library" -> {
                    prefs[Keys.POS_SMART_LIBRARY_X] = sx
                    prefs[Keys.POS_SMART_LIBRARY_Y] = sy
                }
                "offroad_mode" -> {
                    prefs[Keys.POS_OFFROAD_MODE_X] = sx
                    prefs[Keys.POS_OFFROAD_MODE_Y] = sy
                }
                "road_hazard" -> {
                    prefs[Keys.POS_ROAD_HAZARD_X] = sx
                    prefs[Keys.POS_ROAD_HAZARD_Y] = sy
                }
            }
            val current = prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER]?.split(",") ?: DEFAULT_HOME_MIDDLE_WIDGETS_ORDER
            prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER] = bringKeyToEnd(current, DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, widgetKey).joinToString(",")
        }
    }

    suspend fun bringMiddleWidgetToFront(widgetKey: String) {
        updatePrefs { prefs ->
            val current = prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER]?.split(",") ?: DEFAULT_HOME_MIDDLE_WIDGETS_ORDER
            prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER] = bringKeyToEnd(current, DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, widgetKey).joinToString(",")
        }
    }

    suspend fun setFloatingAdvisorPosition(xFrac: Float, yFrac: Float) {
        val sx = clampFloatingAdvisorPosFrac(xFrac, 0.08f)
        val sy = clampFloatingAdvisorPosFrac(yFrac, 0.80f)
        updatePrefs { prefs ->
            prefs[Keys.FLOATING_ADVISOR_POS_X] = sx
            prefs[Keys.FLOATING_ADVISOR_POS_Y] = sy
        }
    }

    suspend fun setWakeWordAutoListenEnabled(enabled: Boolean) {
        updatePrefs { prefs ->
            prefs[Keys.WAKE_WORD_AUTO_LISTEN_ENABLED] = enabled
        }
    }

    suspend fun setHomeWidgetVisible(widgetKey: String, visible: Boolean) {
        updatePrefs { prefs ->
            when (widgetKey) {
                "vehicle_hero" -> prefs[Keys.SHOW_HOME_VEHICLE_HERO] = visible
                "speedometer" -> prefs[Keys.SHOW_HOME_SPEEDOMETER] = visible
                "prayer_qibla" -> prefs[Keys.SHOW_HOME_PRAYER_WIDGET] = visible
                "weather_widget" -> prefs[Keys.SHOW_HOME_WEATHER_WIDGET] = visible
                "vehicle_badge" -> prefs[Keys.SHOW_HOME_VEHICLE_BADGE] = visible
                "themes_4k" -> prefs[Keys.SHOW_HOME_THEMES_SHORTCUT] = visible
                "smart_library" -> prefs[Keys.SHOW_HOME_SMART_LIBRARY] = visible
                "offroad_mode" -> prefs[Keys.SHOW_HOME_OFFROAD_SHORTCUT] = visible
                "road_hazard" -> prefs[Keys.SHOW_HOME_ROAD_HAZARD_SHORTCUT] = visible
                "trip_meter" -> prefs[Keys.SHOW_HOME_TRIP_METER] = visible
                "tile_engine_temp" -> prefs[Keys.SHOW_TILE_ENGINE_TEMP] = visible
                "tile_gearbox_temp" -> prefs[Keys.SHOW_TILE_GEARBOX_TEMP] = visible
                "tile_tire_pressure" -> prefs[Keys.SHOW_TILE_TIRE_PRESSURE] = visible
                "tile_maintenance" -> prefs[Keys.SHOW_TILE_MAINTENANCE] = visible
                "tile_navigation" -> prefs[Keys.SHOW_TILE_NAVIGATION] = visible
            }
        }
    }

    suspend fun setTopIconVisible(iconKey: String, visible: Boolean) {
        updatePrefs { prefs ->
            when (iconKey) {
                "layout_editor" -> prefs[Keys.SHOW_TOP_LAYOUT_EDITOR] = visible
                "compass" -> prefs[Keys.SHOW_TOP_COMPASS] = visible
                "weather" -> prefs[Keys.SHOW_TOP_WEATHER] = visible
                "dimensions" -> prefs[Keys.SHOW_TOP_DIMENSIONS] = visible
                "connectivity" -> prefs[Keys.SHOW_TOP_CONNECTIVITY] = visible
                "mini_map" -> prefs[Keys.SHOW_TOP_MINI_MAP] = visible
            }
        }
    }

    suspend fun resetLayoutToDefault() {
        updatePrefs { prefs ->
            prefs[Keys.PHONE_TAB_MIGRATED] = true
            prefs[Keys.VISIBLE_DOCK_TABS] = DEFAULT_DOCK_TABS_ORDER.joinToString(",")
            prefs[Keys.HOME_BOTTOM_TILES_ORDER] = DEFAULT_HOME_BOTTOM_TILES_ORDER.joinToString(",")
            prefs[Keys.HOME_MIDDLE_WIDGETS_ORDER] = DEFAULT_HOME_MIDDLE_WIDGETS_ORDER.joinToString(",")
            prefs[Keys.TOP_BAR_ICONS_ORDER] = DEFAULT_TOP_BAR_ICONS_ORDER.joinToString(",")
            prefs.remove(Keys.POS_CAR_X)
            prefs.remove(Keys.POS_CAR_Y)
            prefs.remove(Keys.POS_SPEED_X)
            prefs.remove(Keys.POS_SPEED_Y)
            prefs.remove(Keys.POS_PRAYER_X)
            prefs.remove(Keys.POS_PRAYER_Y)
            prefs.remove(Keys.POS_WEATHER_X)
            prefs.remove(Keys.POS_WEATHER_Y)
            prefs.remove(Keys.POS_VEHICLE_BADGE_X)
            prefs.remove(Keys.POS_VEHICLE_BADGE_Y)
            prefs.remove(Keys.POS_THEMES_4K_X)
            prefs.remove(Keys.POS_THEMES_4K_Y)
            prefs.remove(Keys.POS_SMART_LIBRARY_X)
            prefs.remove(Keys.POS_SMART_LIBRARY_Y)
            prefs.remove(Keys.POS_OFFROAD_MODE_X)
            prefs.remove(Keys.POS_OFFROAD_MODE_Y)
            prefs.remove(Keys.POS_ROAD_HAZARD_X)
            prefs.remove(Keys.POS_ROAD_HAZARD_Y)
            prefs.remove(Keys.FLOATING_ADVISOR_POS_X)
            prefs.remove(Keys.FLOATING_ADVISOR_POS_Y)
            prefs[Keys.SHOW_HOME_VEHICLE_HERO] = true
            prefs[Keys.SHOW_HOME_SPEEDOMETER] = true
            prefs[Keys.SHOW_HOME_PRAYER_WIDGET] = true
            prefs[Keys.SHOW_HOME_WEATHER_WIDGET] = true
            prefs[Keys.SHOW_HOME_VEHICLE_BADGE] = true
            prefs[Keys.SHOW_HOME_THEMES_SHORTCUT] = true
            prefs[Keys.SHOW_HOME_SMART_LIBRARY] = true
            prefs[Keys.SHOW_HOME_OFFROAD_SHORTCUT] = true
            prefs[Keys.SHOW_HOME_ROAD_HAZARD_SHORTCUT] = true
            prefs[Keys.SHOW_HOME_TRIP_METER] = true
            prefs[Keys.HOME_CAR_SCALE] = 1.04f
            prefs[Keys.HOME_PRAYER_SCALE] = 0.88f
            prefs[Keys.HOME_WEATHER_SCALE] = 1.0f
            prefs[Keys.HOME_VEHICLE_BADGE_SCALE] = 1.0f
            prefs[Keys.HOME_THEMES_SHORTCUT_SCALE] = 1.0f
            prefs[Keys.HOME_SMART_LIBRARY_SCALE] = 1.0f
            prefs[Keys.HOME_OFFROAD_SHORTCUT_SCALE] = 1.0f
            prefs[Keys.HOME_ROAD_HAZARD_SHORTCUT_SCALE] = 0.95f
            prefs[Keys.SPEEDOMETER_CUSTOM_SCALE] = 1.18f
            prefs[Keys.SHOW_TILE_ENGINE_TEMP] = true
            prefs[Keys.SHOW_TILE_GEARBOX_TEMP] = true
            prefs[Keys.SHOW_TILE_TIRE_PRESSURE] = true
            prefs[Keys.SHOW_TILE_MAINTENANCE] = true
            prefs[Keys.SHOW_TILE_NAVIGATION] = false
            prefs[Keys.SHOW_TOP_LAYOUT_EDITOR] = true
            prefs[Keys.SHOW_TOP_COMPASS] = true
            prefs[Keys.SHOW_TOP_WEATHER] = true
            prefs[Keys.SHOW_TOP_DIMENSIONS] = false
            prefs[Keys.SHOW_TOP_CONNECTIVITY] = true
            prefs[Keys.SHOW_TOP_MINI_MAP] = true
        }
    }

    suspend fun setBackgroundScene(scene: CockpitBackgroundScene) {
        updatePrefs { it[Keys.BACKGROUND_SCENE] = scene.id }
    }

    suspend fun setAccentTheme(theme: CockpitAccentTheme) {
        updatePrefs {
            it[Keys.ACCENT_THEME] = theme.id
            it.remove(Keys.CUSTOM_ACCENT_COLOR_ARGB)
        }
    }

    suspend fun applyReadyThemePreset(preset: ReadyThemePreset) {
        updatePrefs { prefs ->
            prefs[Keys.UI_STYLE_PRESET] = preset.uiStylePreset.id
            prefs[Keys.ACCENT_THEME] = preset.accent.id
            prefs[Keys.SPEEDOMETER_STYLE] = preset.speedometerStyle.id
            prefs[Keys.HUD_BG_STYLE] = preset.hudBackgroundStyle.id
            prefs[Keys.HUD_BG_ALPHA] = preset.hudBackgroundAlpha.coerceIn(0.05f, 0.85f)
            prefs[Keys.TAB_BG_ALPHA] = (preset.hudBackgroundAlpha + 0.06f).coerceIn(0.05f, 0.88f)
            prefs[Keys.SPEEDOMETER_BAR_COLOR] = preset.barColorPreset.id
            prefs[Keys.FONT_FAMILY_PRESET] = preset.fontFamilyPreset.id
            prefs[Keys.FONT_COLOR_PRESET] = preset.fontColorPreset.id
            prefs.remove(Keys.CUSTOM_ACCENT_COLOR_ARGB)
            prefs.remove(Keys.TOP_ICONS_COLOR_ARGB)
            prefs.remove(Keys.MIDDLE_ICONS_COLOR_ARGB)
            prefs.remove(Keys.BOTTOM_BAR_UNIFIED_COLOR_ARGB)
            if (preset.tabColors.size >= 5) {
                prefs[Keys.TAB_COLOR_APPS] = preset.tabColors[0].toArgb().toLong()
                prefs[Keys.TAB_COLOR_NAV] = preset.tabColors[1].toArgb().toLong()
                prefs[Keys.TAB_COLOR_MEDIA] = preset.tabColors[2].toArgb().toLong()
                prefs[Keys.TAB_COLOR_MAINT] = preset.tabColors[0].toArgb().toLong()
                prefs[Keys.TAB_COLOR_VEHICLE] = preset.tabColors[3].toArgb().toLong()
                prefs[Keys.TAB_COLOR_CUSTOM] = preset.tabColors[4].toArgb().toLong()
                prefs[Keys.TAB_COLOR_PHONE] = preset.tabColors[2].toArgb().toLong()
            }
        }
    }

    suspend fun setTabColor(route: String, color: Color) {
        val argb = color.toArgb().toLong()
        updatePrefs { prefs ->
            prefs.remove(Keys.BOTTOM_BAR_UNIFIED_COLOR_ARGB)
            when (route) {
                "apps" -> prefs[Keys.TAB_COLOR_APPS] = argb
                "navigation" -> prefs[Keys.TAB_COLOR_NAV] = argb
                "media" -> prefs[Keys.TAB_COLOR_MEDIA] = argb
                "maintenance" -> prefs[Keys.TAB_COLOR_MAINT] = argb
                "vehicle" -> prefs[Keys.TAB_COLOR_VEHICLE] = argb
                "customize" -> prefs[Keys.TAB_COLOR_CUSTOM] = argb
                "phone" -> prefs[Keys.TAB_COLOR_PHONE] = argb
            }
        }
    }

    suspend fun setAllTabsColor(color: Color) {
        val argb = color.toArgb().toLong()
        updatePrefs { prefs ->
            prefs[Keys.BOTTOM_BAR_UNIFIED_COLOR_ARGB] = argb
            prefs[Keys.TAB_COLOR_APPS] = argb
            prefs[Keys.TAB_COLOR_NAV] = argb
            prefs[Keys.TAB_COLOR_MEDIA] = argb
            prefs[Keys.TAB_COLOR_MAINT] = argb
            prefs[Keys.TAB_COLOR_VEHICLE] = argb
            prefs[Keys.TAB_COLOR_CUSTOM] = argb
            prefs[Keys.TAB_COLOR_PHONE] = argb
        }
    }

    suspend fun setCarOrientation(yawDeg: Float, pitchDeg: Float) {
        val safeYaw = finiteFloat(yawDeg, 135f)
        val normYaw = ((safeYaw % 360f) + 360f) % 360f
        val clampedPitch = finiteFloat(pitchDeg, 0f).coerceIn(-12f, 14f)
        updatePrefs {
            it[Keys.CAR_YAW_DEG] = normYaw
            it[Keys.CAR_PITCH_DEG] = clampedPitch
        }
    }

    suspend fun setCarReactiveDrivingEffectsEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.CAR_REACTIVE_DRIVING_EFFECTS_ENABLED] = enabled }
    }

    suspend fun setCustomAccentColor(color: Color?) {
        updatePrefs { prefs ->
            if (color == null) {
                prefs.remove(Keys.CUSTOM_ACCENT_COLOR_ARGB)
            } else {
                prefs[Keys.CUSTOM_ACCENT_COLOR_ARGB] = color.toArgb().toLong()
                prefs[Keys.SPEEDOMETER_BAR_COLOR] = SpeedometerBarColorPreset.THEME_AUTO.id
            }
        }
    }

    suspend fun setTopIconsColor(color: Color?) {
        updatePrefs { prefs ->
            if (color == null) prefs.remove(Keys.TOP_ICONS_COLOR_ARGB)
            else prefs[Keys.TOP_ICONS_COLOR_ARGB] = color.toArgb().toLong()
        }
    }

    suspend fun setMiddleIconsColor(color: Color?) {
        updatePrefs { prefs ->
            if (color == null) {
                prefs.remove(Keys.MIDDLE_ICONS_COLOR_ARGB)
            } else {
                prefs[Keys.MIDDLE_ICONS_COLOR_ARGB] = color.toArgb().toLong()
                prefs[Keys.SPEEDOMETER_BAR_COLOR] = SpeedometerBarColorPreset.THEME_AUTO.id
            }
        }
    }

    suspend fun setBottomBarUnifiedColor(color: Color?) {
        updatePrefs { prefs ->
            if (color == null) {
                prefs.remove(Keys.BOTTOM_BAR_UNIFIED_COLOR_ARGB)
            } else {
                val argb = color.toArgb().toLong()
                prefs[Keys.BOTTOM_BAR_UNIFIED_COLOR_ARGB] = argb
                prefs[Keys.TAB_COLOR_APPS] = argb
                prefs[Keys.TAB_COLOR_NAV] = argb
                prefs[Keys.TAB_COLOR_MEDIA] = argb
                prefs[Keys.TAB_COLOR_MAINT] = argb
                prefs[Keys.TAB_COLOR_VEHICLE] = argb
                prefs[Keys.TAB_COLOR_CUSTOM] = argb
                prefs[Keys.TAB_COLOR_PHONE] = argb
            }
        }
    }

    suspend fun setUnifiedAllColors(color: Color) {
        val argb = color.toArgb().toLong()
        updatePrefs { prefs ->
            prefs[Keys.CUSTOM_ACCENT_COLOR_ARGB] = argb
            prefs[Keys.TOP_ICONS_COLOR_ARGB] = argb
            prefs[Keys.MIDDLE_ICONS_COLOR_ARGB] = argb
            prefs[Keys.BOTTOM_BAR_UNIFIED_COLOR_ARGB] = argb
            prefs[Keys.SPEEDOMETER_BAR_COLOR] = SpeedometerBarColorPreset.THEME_AUTO.id
            prefs[Keys.TAB_COLOR_APPS] = argb
            prefs[Keys.TAB_COLOR_NAV] = argb
            prefs[Keys.TAB_COLOR_MEDIA] = argb
            prefs[Keys.TAB_COLOR_MAINT] = argb
            prefs[Keys.TAB_COLOR_VEHICLE] = argb
            prefs[Keys.TAB_COLOR_CUSTOM] = argb
            prefs[Keys.TAB_COLOR_PHONE] = argb
        }
    }

    suspend fun resetCustomColorsToThemeDefault() {
        updatePrefs { prefs ->
            prefs.remove(Keys.CUSTOM_ACCENT_COLOR_ARGB)
            prefs.remove(Keys.TOP_ICONS_COLOR_ARGB)
            prefs.remove(Keys.MIDDLE_ICONS_COLOR_ARGB)
            prefs.remove(Keys.BOTTOM_BAR_UNIFIED_COLOR_ARGB)
            val uiStyle = CockpitUiStylePreset.fromId(
                prefs[Keys.UI_STYLE_PRESET] ?: CockpitUiStylePreset.CLASSIC_GOLD_PILL.id
            )
            val matchingPreset = ReadyThemePresets.presets.firstOrNull { it.uiStylePreset == uiStyle }
            if (matchingPreset != null) {
                prefs[Keys.SPEEDOMETER_BAR_COLOR] = matchingPreset.barColorPreset.id
                if (matchingPreset.tabColors.size >= 5) {
                    prefs[Keys.TAB_COLOR_APPS] = matchingPreset.tabColors[0].toArgb().toLong()
                    prefs[Keys.TAB_COLOR_NAV] = matchingPreset.tabColors[1].toArgb().toLong()
                    prefs[Keys.TAB_COLOR_MEDIA] = matchingPreset.tabColors[2].toArgb().toLong()
                    prefs[Keys.TAB_COLOR_MAINT] = matchingPreset.tabColors[0].toArgb().toLong()
                    prefs[Keys.TAB_COLOR_VEHICLE] = matchingPreset.tabColors[3].toArgb().toLong()
                    prefs[Keys.TAB_COLOR_CUSTOM] = matchingPreset.tabColors[4].toArgb().toLong()
                    prefs[Keys.TAB_COLOR_PHONE] = matchingPreset.tabColors[2].toArgb().toLong()
                }
            } else {
                prefs[Keys.SPEEDOMETER_BAR_COLOR] = SpeedometerBarColorPreset.THEME_AUTO.id
                prefs.remove(Keys.TAB_COLOR_APPS)
                prefs.remove(Keys.TAB_COLOR_NAV)
                prefs.remove(Keys.TAB_COLOR_MEDIA)
                prefs.remove(Keys.TAB_COLOR_MAINT)
                prefs.remove(Keys.TAB_COLOR_VEHICLE)
                prefs.remove(Keys.TAB_COLOR_CUSTOM)
                prefs.remove(Keys.TAB_COLOR_PHONE)
            }
        }
    }

    suspend fun setSpeedometerStyle(style: SpeedometerStyle) {
        updatePrefs { it[Keys.SPEEDOMETER_STYLE] = style.id }
    }

    suspend fun setSpeedometerBarColorPreset(preset: SpeedometerBarColorPreset) {
        updatePrefs { it[Keys.SPEEDOMETER_BAR_COLOR] = preset.id }
    }

    suspend fun setSpeedometerSize(size: SpeedometerSize) {
        val mappedScale = when (size) {
            SpeedometerSize.SMALL -> 0.90f
            SpeedometerSize.MEDIUM -> 1.25f
            SpeedometerSize.LARGE -> 1.55f
        }
        updatePrefs {
            it[Keys.SPEEDOMETER_SIZE] = size.id
            it[Keys.SPEEDOMETER_CUSTOM_SCALE] = mappedScale
        }
    }

    suspend fun setSpeedometerCustomScale(scale: Float) {
        val clamped = clampMiddleWidgetScale(scale, "speedometer")
        val nearestSize = when {
            clamped < 1.05f -> SpeedometerSize.SMALL
            clamped > 1.38f -> SpeedometerSize.LARGE
            else -> SpeedometerSize.MEDIUM
        }
        updatePrefs {
            it[Keys.SPEEDOMETER_CUSTOM_SCALE] = clamped
            it[Keys.SPEEDOMETER_SIZE] = nearestSize.id
        }
    }

    suspend fun setVehicleName(name: String) {
        val cleaned = name.trim().take(48).ifEmpty { "هافال H9 بلاك إيديشن" }
        updatePrefs { it[Keys.VEHICLE_NAME] = cleaned }
    }

    suspend fun setHudBackgroundStyle(style: HudBackgroundStyle) {
        updatePrefs { it[Keys.HUD_BG_STYLE] = style.id }
    }

    suspend fun setHudBackgroundAlpha(alpha: Float) {
        updatePrefs { it[Keys.HUD_BG_ALPHA] = finiteFloat(alpha, 0.28f).coerceIn(0.05f, 0.85f) }
    }

    suspend fun setTabBackgroundAlpha(alpha: Float) {
        updatePrefs { it[Keys.TAB_BG_ALPHA] = finiteFloat(alpha, 0.34f).coerceIn(0.05f, 0.88f) }
    }

    suspend fun setAllTransparency(alpha: Float) {
        val clamped = finiteFloat(alpha, 0.28f).coerceIn(0.05f, 0.85f)
        updatePrefs {
            it[Keys.HUD_BG_ALPHA] = clamped
            it[Keys.TAB_BG_ALPHA] = clamped
        }
    }

    suspend fun setCompassCustomScale(scale: Float) {
        updatePrefs { it[Keys.COMPASS_CUSTOM_SCALE] = clampCompassScale(scale) }
    }

    suspend fun setEyeComfortLevel(level: Float) {
        updatePrefs { it[Keys.EYE_COMFORT_LEVEL] = finiteFloat(level, 0.08f).coerceIn(0f, 0.5f) }
    }

    suspend fun setSelectedCityId(cityId: String) {
        updatePrefs { it[Keys.SELECTED_CITY_ID] = cityId }
    }

    suspend fun setTirePressureUnit(unit: TirePressureUnit) {
        updatePrefs { it[Keys.TIRE_PRESSURE_UNIT] = unit.id }
    }

    suspend fun setSpeedLimitKmh(limit: Int) {
        updatePrefs { it[Keys.SPEED_LIMIT_KMH] = limit.coerceIn(40, 200) }
    }

    suspend fun setGpsAutoSpeedLimit(enabled: Boolean) {
        updatePrefs { it[Keys.GPS_AUTO_SPEED_LIMIT] = enabled }
    }

    suspend fun setOverspeedAlertEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.OVERSPEED_ALERT_ENABLED] = enabled }
    }

    suspend fun setSpeedAlertSoundEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.SPEED_ALERT_SOUND_ENABLED] = enabled }
    }

    suspend fun setScreenDimensionMode(mode: ScreenDimensionMode) {
        updatePrefs { it[Keys.SCREEN_DIMENSION_MODE] = mode.id }
    }

    suspend fun setAutoUiScale(auto: Boolean) {
        updatePrefs { it[Keys.AUTO_UI_SCALE] = auto }
    }

    suspend fun setManualUiScale(scale: Float) {
        updatePrefs {
            it[Keys.AUTO_UI_SCALE] = false
            it[Keys.MANUAL_UI_SCALE] = finiteFloat(scale, 1.0f).coerceIn(0.82f, 1.20f)
        }
    }

    suspend fun setCarSplitRatio(ratio: Float) {
        updatePrefs { it[Keys.CAR_SPLIT_RATIO] = finiteFloat(ratio, 0.50f).coerceIn(0.36f, 0.64f) }
    }

    suspend fun setScreenMarginDp(marginDp: Int) {
        updatePrefs { it[Keys.SCREEN_MARGIN_DP] = marginDp.coerceIn(0, 28) }
    }

    suspend fun setLeftDockSafePaddingDp(paddingDp: Int) {
        updatePrefs { it[Keys.LEFT_DOCK_SAFE_PADDING_DP] = paddingDp.coerceIn(0, 110) }
    }

    suspend fun setTopBarAutoMode(auto: Boolean) {
        updatePrefs { it[Keys.TOP_BAR_AUTO_MODE] = auto }
    }

    suspend fun setTopBarIconsAlignment(alignment: TopIconsAlignment) {
        updatePrefs {
            it[Keys.TOP_BAR_ICONS_ALIGNMENT] = alignment.id
            if (alignment != TopIconsAlignment.AUTO) {
                it[Keys.TOP_BAR_AUTO_MODE] = false
            } else {
                it[Keys.TOP_BAR_AUTO_MODE] = true
            }
        }
    }

    suspend fun setTopBarIconsScale(scale: Float) {
        updatePrefs {
            it[Keys.TOP_BAR_AUTO_MODE] = false
            it[Keys.TOP_BAR_ICONS_SCALE] = clampBarIconScale(scale)
        }
    }

    suspend fun setMiddleBarIconsScale(scale: Float) {
        updatePrefs {
            it[Keys.MIDDLE_BAR_ICONS_SCALE] = clampBarIconScale(scale)
        }
    }

    suspend fun setBottomBarIconsScale(scale: Float) {
        updatePrefs {
            it[Keys.BOTTOM_BAR_ICONS_SCALE] = clampBarIconScale(scale)
        }
    }

    suspend fun setAllBarsIconsScale(scale: Float) {
        val clamped = clampBarIconScale(scale)
        updatePrefs {
            it[Keys.TOP_BAR_AUTO_MODE] = false
            it[Keys.TOP_BAR_ICONS_SCALE] = clamped
            it[Keys.MIDDLE_BAR_ICONS_SCALE] = clamped
            it[Keys.BOTTOM_BAR_ICONS_SCALE] = clamped
        }
    }

    suspend fun resetBarsIconsScaleToDefault() {
        updatePrefs {
            it[Keys.TOP_BAR_AUTO_MODE] = true
            it[Keys.TOP_BAR_ICONS_SCALE] = 1.08f
            it[Keys.MIDDLE_BAR_ICONS_SCALE] = 1.10f
            it[Keys.BOTTOM_BAR_ICONS_SCALE] = 1.12f
        }
    }

    suspend fun setFontFamilyPreset(preset: CockpitFontFamilyPreset) {
        updatePrefs { it[Keys.FONT_FAMILY_PRESET] = preset.id }
    }

    suspend fun setFontScaleMultiplier(scale: Float) {
        updatePrefs { it[Keys.FONT_SCALE_MULTIPLIER] = finiteFloat(scale, 1.12f).coerceIn(0.92f, 1.36f) }
    }

    suspend fun setBoldTextEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.BOLD_TEXT_ENABLED] = enabled }
    }

    suspend fun setFontColorPreset(preset: CockpitTextColorPreset) {
        updatePrefs { it[Keys.FONT_COLOR_PRESET] = preset.id }
    }

    suspend fun setObdAutoConnect(enabled: Boolean) {
        updatePrefs { it[Keys.OBD_AUTO_CONNECT] = enabled }
    }

    suspend fun setObdAdapterType(type: ObdAdapterType) {
        updatePrefs { it[Keys.OBD_ADAPTER_TYPE] = type.id }
    }

    suspend fun setObdPreferredDevice(name: String, address: String) {
        updatePrefs {
            it[Keys.OBD_DEVICE_NAME] = name.trim().take(64)
            it[Keys.OBD_DEVICE_ADDRESS] = address.trim().take(64)
        }
    }

    suspend fun setObdWifiEndpoint(host: String, port: Int) {
        val safeHost = host.trim().takeIf { isValidObdWifiHost(it) } ?: "192.168.0.10"
        updatePrefs {
            it[Keys.OBD_WIFI_HOST] = safeHost
            it[Keys.OBD_WIFI_PORT] = port.coerceIn(1, 65535)
        }
    }

    suspend fun setCachedTcuConfig(header: String, rxFilter: String, pid: String) {
        val cleanHeader = header.trim().uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(8)
        val cleanRx = rxFilter.trim().uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(8)
        val cleanPid = pid.trim().uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(12)
        updatePrefs {
            it[Keys.CACHED_TCU_HEADER] = cleanHeader
            it[Keys.CACHED_TCU_RX_FILTER] = cleanRx
            it[Keys.CACHED_TCU_PID] = cleanPid
        }
    }

    suspend fun clearCachedTcuConfig() {
        updatePrefs {
            it[Keys.CACHED_TCU_HEADER] = ""
            it[Keys.CACHED_TCU_RX_FILTER] = ""
            it[Keys.CACHED_TCU_PID] = ""
        }
    }

    suspend fun setSpeedCalibrationPercent(percent: Float) {
        val clamped = finiteFloat(percent, 0f).coerceIn(-10f, 10f)
        val snapped = kotlin.math.round(clamped * 2f) / 2f
        updatePrefs { it[Keys.SPEED_CALIBRATION_PERCENT] = snapped }
    }

    suspend fun setSpeedCalibrationOffsetKmh(offsetKmh: Int) {
        updatePrefs { it[Keys.SPEED_CALIBRATION_OFFSET_KMH] = offsetKmh.coerceIn(-8, 8) }
    }

    suspend fun resetSpeedCalibration() {
        updatePrefs {
            it[Keys.SPEED_CALIBRATION_PERCENT] = 0f
            it[Keys.SPEED_CALIBRATION_OFFSET_KMH] = 0
        }
    }

    suspend fun setLightSourceMode(mode: String) {
        updatePrefs { it[Keys.LIGHT_SOURCE_MODE] = HeadlightSourceMode.normalizeId(mode) }
    }

    suspend fun setObdTurnSignalSyncEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.OBD_TURN_SIGNAL_SYNC_ENABLED] = enabled }
    }

    suspend fun setCanbusListenerEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.CANBUS_LISTENER_ENABLED] = enabled }
    }

    suspend fun resetScreenDimensionsToAuto() {
        updatePrefs {
            it[Keys.SCREEN_DIMENSION_MODE] = ScreenDimensionMode.AUTO.id
            it[Keys.AUTO_UI_SCALE] = true
            it[Keys.MANUAL_UI_SCALE] = 1.0f
            it[Keys.CAR_SPLIT_RATIO] = 0.50f
            it[Keys.SCREEN_MARGIN_DP] = 0
            it[Keys.LEFT_DOCK_SAFE_PADDING_DP] = 0
            it[Keys.TOP_BAR_AUTO_MODE] = true
            it[Keys.TOP_BAR_ICONS_ALIGNMENT] = TopIconsAlignment.LEFT.id
            it[Keys.TOP_BAR_ICONS_SCALE] = 1.08f
            it[Keys.MIDDLE_BAR_ICONS_SCALE] = 1.10f
            it[Keys.BOTTOM_BAR_ICONS_SCALE] = 1.12f
        }
    }

    suspend fun setMiniMapSizeFractions(widthFraction: Float, heightFraction: Float) {
        updatePrefs {
            it[Keys.MINI_MAP_WIDTH_FRACTION] = clampMiniMapWidthFraction(widthFraction)
            it[Keys.MINI_MAP_HEIGHT_FRACTION] = clampMiniMapHeightFraction(heightFraction)
        }
    }

    suspend fun setMiniMapAutoLaunchGoogleMaps(enabled: Boolean) {
        updatePrefs { it[Keys.MINI_MAP_AUTO_LAUNCH_GMAPS] = enabled }
    }

    suspend fun setTripBackgroundTrackingEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.TRIP_BACKGROUND_TRACKING_ENABLED] = enabled }
    }

    suspend fun setEngineTempWarningC(tempC: Int) {
        updatePrefs { it[Keys.ENGINE_TEMP_WARNING_C] = tempC.coerceIn(80, 130) }
    }

    suspend fun setGearboxTempWarningC(tempC: Int) {
        updatePrefs { it[Keys.GEARBOX_TEMP_WARNING_C] = tempC.coerceIn(80, 130) }
    }

    suspend fun setTirePressureAlertPsi(psi: Int) {
        updatePrefs { it[Keys.TIRE_PRESSURE_ALERT_PSI] = psi.coerceIn(18, 29) }
    }

    suspend fun setPreferredPhoneAppPackage(packageName: String) {
        updatePrefs { it[Keys.PREFERRED_PHONE_APP_PACKAGE] = packageName.trim().take(128) }
    }

    suspend fun setPreferredNavigationAppPackage(packageName: String) {
        val clean = packageName.trim().take(128)
        if (clean.isEmpty() || clean == NAV_APP_BUILTIN_MAP || isValidDockAppPackage(clean)) {
            updatePrefs { it[Keys.PREFERRED_NAVIGATION_APP_PACKAGE] = clean }
        }
    }

    suspend fun setSelectedVehicleProfile(
        brandId: String,
        modelId: String,
        variantAr: String,
        colorId: String,
        displayName: String
    ) {
        val brand = VehicleBrand.fromId(brandId)
        val model = resolveVehicleModel(modelId)
        val color = VehicleColorOption.fromId(colorId)
        val safeVariant = variantAr.trim().take(48).ifBlank { model.variantsAr.firstOrNull() ?: "بلاك إيديشن" }
        val safeDisplayName = displayName.trim().take(48).ifBlank { buildVehicleDisplayName(model, safeVariant, color) }
        updatePrefs {
            it[Keys.SELECTED_VEHICLE_BRAND_ID] = brand.id
            it[Keys.SELECTED_VEHICLE_MODEL_ID] = model.id
            it[Keys.SELECTED_VEHICLE_VARIANT_AR] = safeVariant
            it[Keys.SELECTED_VEHICLE_COLOR_ID] = color.id
            it[Keys.VEHICLE_NAME] = safeDisplayName
        }
    }

    suspend fun setWeatherIconStyle(style: WeatherIconStyle) {
        updatePrefs { it[Keys.WEATHER_ICON_STYLE] = style.id }
    }

    suspend fun setWeatherScreenEffectStyle(style: WeatherScreenEffectStyle) {
        updatePrefs { it[Keys.WEATHER_SCREEN_EFFECT_STYLE] = style.id }
    }

    suspend fun setWeatherEffectPreviewMode(mode: WeatherEffectPreviewMode) {
        updatePrefs { it[Keys.WEATHER_EFFECT_PREVIEW_MODE] = mode.id }
    }

    suspend fun setSmartTipsEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.SMART_TIPS_ENABLED] = enabled }
    }

    suspend fun setSmartTipsAiAutoEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.SMART_TIPS_AI_AUTO_ENABLED] = enabled }
    }

    suspend fun setSmartTipsAutoIntervalMinutes(minutes: Int) {
        updatePrefs { it[Keys.SMART_TIPS_INTERVAL_MIN] = minutes.coerceIn(5, 120) }
    }

    suspend fun setAthkarStartupEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.ATHKAR_STARTUP_ENABLED] = enabled }
    }

    suspend fun setAthkarScreenToggleAudioEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.ATHKAR_SCREEN_AUDIO_ENABLED] = enabled }
    }

    suspend fun setAthkarScreenBannerEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.ATHKAR_SCREEN_BANNER_ENABLED] = enabled }
    }

    suspend fun setHomeLocation(latitude: Double, longitude: Double): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
        updatePrefs {
            it[Keys.HOME_LATITUDE] = latitude
            it[Keys.HOME_LONGITUDE] = longitude
        }
        return true
    }

    suspend fun clearHomeLocation() {
        updatePrefs {
            it.remove(Keys.HOME_LATITUDE)
            it.remove(Keys.HOME_LONGITUDE)
        }
    }

    suspend fun saveVehicleVinProfile(
        vin: String,
        make: String,
        model: String,
        year: String,
        engine: String,
        country: String,
        source: String,
        updateVehicleDisplayName: Boolean = true
    ) {
        val cleanVin = com.example.data.advisor.VehicleVinDecoder.normalizeVin(vin)
        val cleanMake = make.trim().take(48)
        val cleanModel = model.trim().take(48)
        val cleanYear = year.trim().take(8)
        val cleanEngine = engine.trim().take(64)
        val cleanCountry = country.trim().take(40)
        val cleanSource = source.trim().take(64)
        val combinedName = listOf(cleanMake, cleanModel, cleanYear)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()
            .take(48)
        updatePrefs {
            it[Keys.VEHICLE_VIN] = cleanVin
            it[Keys.VIN_DECODED_MAKE] = cleanMake
            it[Keys.VIN_DECODED_MODEL] = cleanModel
            it[Keys.VIN_DECODED_YEAR] = cleanYear
            it[Keys.VIN_DECODED_ENGINE] = cleanEngine
            it[Keys.VIN_DECODED_COUNTRY] = cleanCountry
            it[Keys.VIN_DECODED_SOURCE] = cleanSource
            it[Keys.VIN_ONBOARDING_SEEN] = true
            it.remove(Keys.VIN_SPECS_REPORT_JSON)
            if (updateVehicleDisplayName && combinedName.isNotBlank()) {
                it[Keys.VEHICLE_NAME] = combinedName
            }
        }
    }

    suspend fun clearVehicleVinProfile() {
        updatePrefs {
            it.remove(Keys.VEHICLE_VIN)
            it.remove(Keys.VIN_DECODED_MAKE)
            it.remove(Keys.VIN_DECODED_MODEL)
            it.remove(Keys.VIN_DECODED_YEAR)
            it.remove(Keys.VIN_DECODED_ENGINE)
            it.remove(Keys.VIN_DECODED_COUNTRY)
            it.remove(Keys.VIN_DECODED_SOURCE)
            it.remove(Keys.VIN_SPECS_REPORT_JSON)
        }
    }

    suspend fun markVinOnboardingSeen() {
        updatePrefs { it[Keys.VIN_ONBOARDING_SEEN] = true }
    }

    suspend fun markVinReminderShownToday(epochDay: Long) {
        updatePrefs { it[Keys.VIN_LAST_REMINDER_EPOCH_DAY] = epochDay.coerceAtLeast(0L) }
    }

    suspend fun saveVinSpecsReportJson(json: String) {
        updatePrefs { it[Keys.VIN_SPECS_REPORT_JSON] = json.take(4096) }
    }

    suspend fun setOffRoadCalibration(pitchOffsetDeg: Float, rollOffsetDeg: Float) {
        updatePrefs {
            it[Keys.OFFROAD_PITCH_OFFSET_DEG] = finiteFloat(pitchOffsetDeg, 0f).coerceIn(-85f, 85f)
            it[Keys.OFFROAD_ROLL_OFFSET_DEG] = finiteFloat(rollOffsetDeg, 0f).coerceIn(-85f, 85f)
        }
    }

    suspend fun setOffRoad3DCalibration(refGx: Float, refGy: Float, refGz: Float) {
        updatePrefs {
            it[Keys.OFFROAD_REF_GX] = finiteFloat(refGx, 0f).coerceIn(-25f, 25f)
            it[Keys.OFFROAD_REF_GY] = finiteFloat(refGy, 0f).coerceIn(-25f, 25f)
            it[Keys.OFFROAD_REF_GZ] = finiteFloat(refGz, 0f).coerceIn(-25f, 25f)
        }
    }

    suspend fun setInclinometerSwapAxes(enabled: Boolean) {
        updatePrefs { it[Keys.INCLINOMETER_SWAP_AXES] = enabled }
    }

    suspend fun setInclinometerInvertPitch(enabled: Boolean) {
        updatePrefs { it[Keys.INCLINOMETER_INVERT_PITCH] = enabled }
    }

    suspend fun setInclinometerInvertRoll(enabled: Boolean) {
        updatePrefs { it[Keys.INCLINOMETER_INVERT_ROLL] = enabled }
    }

    suspend fun setInclinometerRollWarningDeg(deg: Float) {
        val clampedWarn = finiteFloat(deg, 20f).coerceIn(10f, 35f)
        updatePrefs { prefs ->
            prefs[Keys.INCLINOMETER_ROLL_WARNING_DEG] = clampedWarn
            val curDanger = prefs[Keys.INCLINOMETER_ROLL_DANGER_DEG] ?: 28f
            if (curDanger < clampedWarn + 2f) {
                prefs[Keys.INCLINOMETER_ROLL_DANGER_DEG] = (clampedWarn + 2f).coerceAtMost(42f)
            }
        }
    }

    suspend fun setInclinometerRollDangerDeg(deg: Float) {
        val clampedDanger = finiteFloat(deg, 28f).coerceIn(15f, 42f)
        updatePrefs { prefs ->
            prefs[Keys.INCLINOMETER_ROLL_DANGER_DEG] = clampedDanger
            val curWarn = prefs[Keys.INCLINOMETER_ROLL_WARNING_DEG] ?: 20f
            if (curWarn > clampedDanger - 2f) {
                prefs[Keys.INCLINOMETER_ROLL_WARNING_DEG] = (clampedDanger - 2f).coerceAtLeast(10f)
            }
        }
    }

    suspend fun setInclinometerPitchDangerDeg(deg: Float) {
        updatePrefs { it[Keys.INCLINOMETER_PITCH_DANGER_DEG] = finiteFloat(deg, 30f).coerceIn(15f, 42f) }
    }

    suspend fun setInclinometerAudibleAlertEnabled(enabled: Boolean) {
        updatePrefs {
            it[Keys.INCLINOMETER_AUDIBLE_ALERT_ENABLED] = enabled
            it[Keys.OFFROAD_TILT_AUDIO_ALARM] = enabled
        }
    }

    suspend fun saveLastBluetoothTiltDevice(address: String, name: String, isBle: Boolean) {
        updatePrefs {
            it[Keys.BT_TILT_LAST_ADDRESS] = address.trim().take(32)
            it[Keys.BT_TILT_LAST_NAME] = name.trim().take(64)
            it[Keys.BT_TILT_LAST_IS_BLE] = isBle
        }
    }

    suspend fun setCampWaypoint(latitude: Double, longitude: Double, labelAr: String = "موقع المخيم / السيارة"): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
        val safeLabel = labelAr.trim().take(40).ifBlank { "موقع المخيم / السيارة" }
        updatePrefs {
            it[Keys.CAMP_LATITUDE] = latitude
            it[Keys.CAMP_LONGITUDE] = longitude
            it[Keys.CAMP_LABEL_AR] = safeLabel
        }
        return true
    }

    suspend fun clearCampWaypoint() {
        updatePrefs {
            it.remove(Keys.CAMP_LATITUDE)
            it.remove(Keys.CAMP_LONGITUDE)
            it.remove(Keys.CAMP_LABEL_AR)
        }
    }

    suspend fun setOffRoadSandTireModeEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.OFFROAD_SAND_TIRE_MODE] = enabled }
    }

    suspend fun setOffRoadNightVisionEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.OFFROAD_NIGHT_VISION] = enabled }
    }

    suspend fun setOffRoadTiltAudioAlarmEnabled(enabled: Boolean) {
        updatePrefs {
            it[Keys.OFFROAD_TILT_AUDIO_ALARM] = enabled
            it[Keys.INCLINOMETER_AUDIBLE_ALERT_ENABLED] = enabled
        }
    }

    suspend fun saveOffRoadWaypointsJson(json: String) {
        updatePrefs { it[Keys.OFFROAD_WAYPOINTS_JSON] = json.take(32_768) }
    }

    suspend fun saveOffRoadTrailJson(json: String) {
        updatePrefs { it[Keys.OFFROAD_TRAIL_JSON] = json.take(96_000) }
    }

    suspend fun setOffRoadTrailRecordingEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.OFFROAD_TRAIL_RECORDING] = enabled }
    }

    suspend fun saveOffRoadFuelState(
        inputModeId: String? = null,
        dashboardRangeInitialKm: Float? = null,
        dashboardRangeRemainingKm: Float? = null,
        remainingLitersInitial: Float? = null,
        remainingLiters: Float? = null,
        manualFuelPercent: Int? = null,
        tankLiters: Int? = null,
        multiplierId: String? = null,
        autoDecrementEnabled: Boolean? = null,
        gpsDrivenKm: Float? = null
    ) {
        updatePrefs { prefs ->
            if (inputModeId != null) prefs[Keys.OFFROAD_FUEL_INPUT_MODE] = inputModeId
            if (dashboardRangeInitialKm != null) {
                prefs[Keys.OFFROAD_DASHBOARD_RANGE_INITIAL_KM] = finiteFloat(dashboardRangeInitialKm, 400f).coerceIn(0f, 1500f)
            }
            if (dashboardRangeRemainingKm != null) {
                prefs[Keys.OFFROAD_DASHBOARD_RANGE_REMAINING_KM] = finiteFloat(dashboardRangeRemainingKm, 400f).coerceIn(0f, 1500f)
            }
            if (remainingLitersInitial != null) {
                prefs[Keys.OFFROAD_REMAINING_LITERS_INITIAL] = finiteFloat(remainingLitersInitial, 60f).coerceIn(0f, 250f)
            }
            if (remainingLiters != null) {
                prefs[Keys.OFFROAD_REMAINING_LITERS] = finiteFloat(remainingLiters, 60f).coerceIn(0f, 250f)
            }
            if (manualFuelPercent != null) {
                prefs[Keys.OFFROAD_MANUAL_FUEL_PERCENT] = manualFuelPercent.coerceIn(0, 100)
            }
            if (tankLiters != null) {
                prefs[Keys.OFFROAD_TANK_LITERS] = tankLiters.coerceIn(40, 180)
            }
            if (multiplierId != null) {
                prefs[Keys.OFFROAD_FUEL_MULTIPLIER] = multiplierId
            }
            if (autoDecrementEnabled != null) {
                prefs[Keys.OFFROAD_FUEL_AUTO_DECREMENT] = autoDecrementEnabled
            }
            if (gpsDrivenKm != null) {
                prefs[Keys.OFFROAD_FUEL_GPS_DRIVEN_KM] = finiteFloat(gpsDrivenKm, 0f).coerceAtLeast(0f)
            }
        }
    }

    suspend fun setInteractiveTourCompleted(completed: Boolean) {
        updatePrefs { it[Keys.INTERACTIVE_TOUR_COMPLETED] = completed }
    }

    suspend fun setHelpInquiryBadgeEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.HELP_INQUIRY_BADGE_ENABLED] = enabled }
    }

    suspend fun setAutoDayNightEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.AUTO_DAY_NIGHT_ENABLED] = enabled }
    }

    suspend fun setAutoNightEyeComfortLevel(level: Float) {
        updatePrefs { it[Keys.AUTO_NIGHT_EYE_COMFORT] = finiteFloat(level, 0.36f).coerceIn(0.10f, 0.50f) }
    }

    suspend fun setAutoDayNightSwitchBackground(enabled: Boolean) {
        updatePrefs { it[Keys.AUTO_DAY_NIGHT_SWITCH_BG] = enabled }
    }

    suspend fun setAutoDayBackgroundScene(scene: CockpitBackgroundScene) {
        updatePrefs { it[Keys.AUTO_DAY_BG_SCENE] = scene.id }
    }

    suspend fun setAutoNightBackgroundScene(scene: CockpitBackgroundScene) {
        updatePrefs { it[Keys.AUTO_NIGHT_BG_SCENE] = scene.id }
    }

    suspend fun setSolarDayBrightness(brightness: Float) {
        updatePrefs { it[Keys.SOLAR_DAY_BRIGHTNESS] = finiteFloat(brightness, 0.92f).coerceIn(0.25f, 1.0f) }
    }

    suspend fun setSolarNightBrightness(brightness: Float) {
        updatePrefs { it[Keys.SOLAR_NIGHT_BRIGHTNESS] = finiteFloat(brightness, 0.35f).coerceIn(0.15f, 0.85f) }
    }

    suspend fun setVehicleDocumentExpiry(type: com.example.data.advisor.VehicleDocumentType, isoDate: String) {
        val clean = isoDate.trim().take(10)
        updatePrefs { prefs ->
            val key = when (type) {
                com.example.data.advisor.VehicleDocumentType.ISTIMARA -> Keys.ISTIMARA_EXPIRY_ISO
                com.example.data.advisor.VehicleDocumentType.INSURANCE -> Keys.INSURANCE_EXPIRY_ISO
                com.example.data.advisor.VehicleDocumentType.FAHAS -> Keys.FAHAS_EXPIRY_ISO
            }
            if (clean.isEmpty()) {
                prefs.remove(key)
            } else {
                prefs[key] = clean
            }
        }
    }

    suspend fun markDocumentAlertShownToday(epochDay: Long) {
        updatePrefs { it[Keys.LAST_DOC_ALERT_EPOCH_DAY] = epochDay.coerceAtLeast(0L) }
    }

    suspend fun setTravelRestReminderEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.TRAVEL_REST_ENABLED] = enabled }
    }

    suspend fun setTravelRestIntervalMinutes(minutes: Int) {
        updatePrefs { it[Keys.TRAVEL_REST_INTERVAL_MIN] = minutes.coerceIn(30, 240) }
    }

    suspend fun savePeriodicSmartTips(
        json: String,
        refreshedAtMillis: Long,
        vehicleKey: String,
        modelUsed: String
    ) {
        val boundedJson = json.take(131_072)
        val safeTime = refreshedAtMillis.coerceAtLeast(0L)
        val safeKey = vehicleKey.trim().take(140)
        val safeModel = modelUsed.trim().take(48)
        updatePrefs { prefs ->
            prefs[Keys.PERIODIC_TIPS_JSON] = boundedJson
            prefs[Keys.PERIODIC_TIPS_LAST_REFRESH_MS] = safeTime
            prefs[Keys.PERIODIC_TIPS_VEHICLE_KEY] = safeKey
            prefs[Keys.PERIODIC_TIPS_MODEL_USED] = safeModel
        }
    }

    suspend fun saveRoadHazardsJson(json: String) {
        updatePrefs { it[Keys.ROAD_HAZARDS_JSON] = json.take(65_536) }
    }

    suspend fun setRoadHazardRadarEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.ROAD_HAZARD_RADAR_ENABLED] = enabled }
    }

    suspend fun setRoadHazardVoiceEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.ROAD_HAZARD_VOICE_ENABLED] = enabled }
    }

    suspend fun setRoadHazardBackOffsetEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.ROAD_HAZARD_BACK_OFFSET_ENABLED] = enabled }
    }

    suspend fun applyBackupSettings(restored: CockpitSettings) {
        updatePrefs { prefs ->
            prefs[Keys.ODOMETER_KM] = finiteDouble(restored.odometerKm, 42_500.0).coerceAtLeast(0.0)
            prefs[Keys.TRIP_KM] = finiteDouble(restored.tripKm, 0.0).coerceAtLeast(0.0)
            prefs[Keys.TRIP_B_KM] = finiteDouble(restored.tripBKm, 0.0).coerceAtLeast(0.0)
            prefs[Keys.TRIP_ELAPSED_SECONDS] = restored.tripElapsedSeconds.coerceAtLeast(0L)
            prefs[Keys.BACKGROUND_SCENE] = restored.backgroundScene.id
            prefs[Keys.UI_STYLE_PRESET] = restored.uiStylePreset.id
            prefs[Keys.ACCENT_THEME] = restored.accentTheme.id
            prefs[Keys.SPEEDOMETER_STYLE] = restored.speedometerStyle.id
            prefs[Keys.SPEEDOMETER_SIZE] = restored.speedometerSize.id
            prefs[Keys.SPEEDOMETER_BAR_COLOR] = restored.speedometerBarColorPreset.id
            prefs[Keys.EYE_COMFORT_LEVEL] = finiteFloat(restored.eyeComfortLevel, 0.08f).coerceIn(0f, 0.5f)
            prefs[Keys.SELECTED_CITY_ID] = restored.selectedCityId.trim().take(32).ifBlank { "riyadh" }
            prefs[Keys.TIRE_PRESSURE_UNIT] = restored.tirePressureUnit.id
            prefs[Keys.SPEED_LIMIT_KMH] = restored.speedLimitKmh.coerceIn(40, 200)
            prefs[Keys.SCREEN_DIMENSION_MODE] = restored.screenDimensionMode.id
            prefs[Keys.AUTO_UI_SCALE] = restored.autoUiScale
            prefs[Keys.MANUAL_UI_SCALE] = finiteFloat(restored.manualUiScale, 1.0f).coerceIn(0.82f, 1.20f)
            prefs[Keys.VEHICLE_NAME] = restored.vehicleName.trim().take(48).ifBlank { "هافال H9 بلاك إيديشن" }
            prefs[Keys.HUD_BG_STYLE] = restored.hudBackgroundStyle.id
            prefs[Keys.HUD_BG_ALPHA] = finiteFloat(restored.hudBackgroundAlpha, 0.28f).coerceIn(0.05f, 0.85f)
            prefs[Keys.TAB_BG_ALPHA] = finiteFloat(restored.tabBackgroundAlpha, 0.34f).coerceIn(0.05f, 0.88f)
            prefs[Keys.FONT_FAMILY_PRESET] = restored.fontFamilyPreset.id
            prefs[Keys.FONT_SCALE_MULTIPLIER] = finiteFloat(restored.fontScaleMultiplier, 1.12f).coerceIn(0.92f, 1.36f)
            prefs[Keys.BOLD_TEXT_ENABLED] = restored.boldTextEnabled
            prefs[Keys.FONT_COLOR_PRESET] = restored.fontColorPreset.id
            prefs[Keys.GPS_AUTO_SPEED_LIMIT] = restored.gpsAutoSpeedLimit
            prefs[Keys.OVERSPEED_ALERT_ENABLED] = restored.overspeedAlertEnabled
            prefs[Keys.SPEED_ALERT_SOUND_ENABLED] = restored.speedAlertSoundEnabled
            prefs[Keys.ENGINE_TEMP_WARNING_C] = restored.engineTempWarningC.coerceIn(80, 130)
            prefs[Keys.GEARBOX_TEMP_WARNING_C] = restored.gearboxTempWarningC.coerceIn(80, 130)
            prefs[Keys.TIRE_PRESSURE_ALERT_PSI] = restored.tirePressureAlertPsi.coerceIn(18, 29)
            prefs[Keys.SELECTED_VEHICLE_BRAND_ID] = VehicleBrand.fromId(restored.selectedVehicleBrandId).id
            prefs[Keys.SELECTED_VEHICLE_MODEL_ID] = resolveVehicleModel(restored.selectedVehicleModelId).id
            prefs[Keys.SELECTED_VEHICLE_VARIANT_AR] = restored.selectedVehicleVariantAr.trim().take(48).ifBlank { "بلاك إيديشن" }
            prefs[Keys.SELECTED_VEHICLE_COLOR_ID] = VehicleColorOption.fromId(restored.selectedVehicleColorId).id
            prefs[Keys.CAR_REACTIVE_DRIVING_EFFECTS_ENABLED] = restored.carReactiveDrivingEffectsEnabled
            prefs[Keys.WEATHER_ICON_STYLE] = restored.weatherIconStyle.id
            prefs[Keys.WEATHER_SCREEN_EFFECT_STYLE] = restored.weatherScreenEffectStyle.id
            prefs[Keys.SMART_TIPS_ENABLED] = restored.smartTipsEnabled
            prefs[Keys.SMART_TIPS_AI_AUTO_ENABLED] = restored.smartTipsAiAutoEnabled
            prefs[Keys.SMART_TIPS_INTERVAL_MIN] = restored.smartTipsAutoIntervalMinutes.coerceIn(5, 120)
            prefs[Keys.ATHKAR_STARTUP_ENABLED] = restored.athkarStartupEnabled
            prefs[Keys.ATHKAR_SCREEN_AUDIO_ENABLED] = restored.athkarScreenToggleAudioEnabled
            prefs[Keys.ATHKAR_SCREEN_BANNER_ENABLED] = restored.athkarScreenBannerEnabled
            prefs[Keys.OBD_AUTO_CONNECT] = restored.obdAutoConnect
            prefs[Keys.OBD_ADAPTER_TYPE] = restored.obdAdapterType.id
            prefs[Keys.OBD_WIFI_HOST] = restored.obdWifiHost.trim().takeIf(::isValidObdWifiHost) ?: "192.168.0.10"
            prefs[Keys.OBD_WIFI_PORT] = restored.obdWifiPort.coerceIn(1, 65535)
            prefs[Keys.VEHICLE_VIN] = restored.vehicleVin.trim().take(17)
            prefs[Keys.VIN_DECODED_MAKE] = restored.vinDecodedMake.trim().take(48)
            prefs[Keys.VIN_DECODED_MODEL] = restored.vinDecodedModel.trim().take(48)
            prefs[Keys.VIN_DECODED_YEAR] = restored.vinDecodedYear.trim().take(8)
            prefs[Keys.VIN_DECODED_ENGINE] = restored.vinDecodedEngine.trim().take(64)
            prefs[Keys.VIN_DECODED_COUNTRY] = restored.vinDecodedCountry.trim().take(40)
            prefs[Keys.AUTO_DAY_NIGHT_ENABLED] = restored.autoDayNightEnabled
            prefs[Keys.AUTO_NIGHT_EYE_COMFORT] = finiteFloat(restored.autoNightEyeComfortLevel, 0.36f).coerceIn(0.10f, 0.50f)
            prefs[Keys.AUTO_DAY_NIGHT_SWITCH_BG] = restored.autoDayNightSwitchBackground
            prefs[Keys.AUTO_DAY_BG_SCENE] = restored.autoDayBackgroundScene.id
            prefs[Keys.AUTO_NIGHT_BG_SCENE] = restored.autoNightBackgroundScene.id
            prefs[Keys.SOLAR_DAY_BRIGHTNESS] = finiteFloat(restored.solarDayBrightness, 0.92f).coerceIn(0.25f, 1.0f)
            prefs[Keys.SOLAR_NIGHT_BRIGHTNESS] = finiteFloat(restored.solarNightBrightness, 0.35f).coerceIn(0.15f, 0.85f)
            prefs[Keys.ISTIMARA_EXPIRY_ISO] = restored.istimaraExpiryIso.trim().take(10)
            prefs[Keys.INSURANCE_EXPIRY_ISO] = restored.insuranceExpiryIso.trim().take(10)
            prefs[Keys.FAHAS_EXPIRY_ISO] = restored.fahasExpiryIso.trim().take(10)
            prefs[Keys.TRAVEL_REST_ENABLED] = restored.travelRestReminderEnabled
            prefs[Keys.TRAVEL_REST_INTERVAL_MIN] = restored.travelRestIntervalMinutes.coerceIn(30, 240)
            prefs[Keys.OFFROAD_PITCH_OFFSET_DEG] = finiteFloat(restored.offRoadPitchOffsetDeg, 0f).coerceIn(-85f, 85f)
            prefs[Keys.OFFROAD_ROLL_OFFSET_DEG] = finiteFloat(restored.offRoadRollOffsetDeg, 0f).coerceIn(-85f, 85f)
            prefs[Keys.OFFROAD_REF_GX] = finiteFloat(restored.offRoadRefGx, 0f).coerceIn(-25f, 25f)
            prefs[Keys.OFFROAD_REF_GY] = finiteFloat(restored.offRoadRefGy, 0f).coerceIn(-25f, 25f)
            prefs[Keys.OFFROAD_REF_GZ] = finiteFloat(restored.offRoadRefGz, 0f).coerceIn(-25f, 25f)
            prefs[Keys.INCLINOMETER_SWAP_AXES] = restored.inclinometerSwapAxes
            prefs[Keys.INCLINOMETER_INVERT_PITCH] = restored.inclinometerInvertPitch
            prefs[Keys.INCLINOMETER_INVERT_ROLL] = restored.inclinometerInvertRoll
            prefs[Keys.INCLINOMETER_ROLL_WARNING_DEG] = finiteFloat(restored.inclinometerRollWarningDeg, 20f).coerceIn(10f, 35f)
            prefs[Keys.INCLINOMETER_ROLL_DANGER_DEG] = finiteFloat(restored.inclinometerRollDangerDeg, 28f).coerceIn(15f, 42f)
            prefs[Keys.INCLINOMETER_PITCH_DANGER_DEG] = finiteFloat(restored.inclinometerPitchDangerDeg, 30f).coerceIn(15f, 42f)
            prefs[Keys.INCLINOMETER_AUDIBLE_ALERT_ENABLED] = restored.inclinometerAudibleAlertEnabled
            prefs[Keys.OFFROAD_TILT_AUDIO_ALARM] = restored.inclinometerAudibleAlertEnabled
            prefs[Keys.BT_TILT_LAST_ADDRESS] = restored.btTiltLastDeviceAddress.trim().take(32)
            prefs[Keys.BT_TILT_LAST_NAME] = restored.btTiltLastDeviceName.trim().take(64)
            prefs[Keys.BT_TILT_LAST_IS_BLE] = restored.btTiltLastDeviceIsBle
            val homeLat = restored.homeLatitude
            val homeLon = restored.homeLongitude
            if (homeLat != null && homeLon != null && homeLat in -90.0..90.0 && homeLon in -180.0..180.0) {
                prefs[Keys.HOME_LATITUDE] = homeLat
                prefs[Keys.HOME_LONGITUDE] = homeLon
            } else {
                prefs.remove(Keys.HOME_LATITUDE)
                prefs.remove(Keys.HOME_LONGITUDE)
            }
            val campLat = restored.campLatitude
            val campLon = restored.campLongitude
            if (campLat != null && campLon != null && campLat in -90.0..90.0 && campLon in -180.0..180.0) {
                prefs[Keys.CAMP_LATITUDE] = campLat
                prefs[Keys.CAMP_LONGITUDE] = campLon
                prefs[Keys.CAMP_LABEL_AR] = restored.campLabelAr.trim().take(40).ifBlank { "موقع المخيم / السيارة" }
            } else {
                prefs.remove(Keys.CAMP_LATITUDE)
                prefs.remove(Keys.CAMP_LONGITUDE)
            }
            if (restored.visibleDockTabs.isNotEmpty()) {
                prefs[Keys.PHONE_TAB_MIGRATED] = true
                prefs[Keys.VISIBLE_DOCK_TABS] = normalizeDockKeys(restored.visibleDockTabs).joinToString(",")
            }
            prefs[Keys.ROAD_HAZARDS_JSON] = restored.roadHazardsJson.take(65_536)
            prefs[Keys.ROAD_HAZARD_RADAR_ENABLED] = restored.roadHazardRadarEnabled
            prefs[Keys.ROAD_HAZARD_VOICE_ENABLED] = restored.roadHazardVoiceEnabled
            prefs[Keys.ROAD_HAZARD_BACK_OFFSET_ENABLED] = restored.roadHazardBackOffsetEnabled
            prefs[Keys.INTERACTIVE_TOUR_COMPLETED] = restored.interactiveTourCompleted
            prefs[Keys.HELP_INQUIRY_BADGE_ENABLED] = restored.helpInquiryBadgeEnabled
            prefs[Keys.SMART_ADVISOR_VOICE_REPLY_ENABLED] = restored.smartAdvisorVoiceReplyEnabled
            prefs[Keys.SMART_ADVISOR_VOICE_NAME] = normalizeSmartAdvisorVoiceName(restored.smartAdvisorVoiceName)
            prefs[Keys.CACHED_TCU_HEADER] = restored.cachedTcuHeader.trim().uppercase().take(8)
            prefs[Keys.CACHED_TCU_RX_FILTER] = restored.cachedTcuRxFilter.trim().uppercase().take(8)
            prefs[Keys.CACHED_TCU_PID] = restored.cachedTcuPid.trim().uppercase().take(12)
            prefs[Keys.SPEED_CALIBRATION_PERCENT] = finiteFloat(restored.speedCalibrationPercent, 0f).coerceIn(-10f, 10f)
            prefs[Keys.SPEED_CALIBRATION_OFFSET_KMH] = restored.speedCalibrationOffsetKmh.coerceIn(-8, 8)
            prefs[Keys.LIGHT_SOURCE_MODE] = HeadlightSourceMode.normalizeId(restored.lightSourceMode)
            prefs[Keys.OBD_TURN_SIGNAL_SYNC_ENABLED] = restored.obdTurnSignalSyncEnabled
            prefs[Keys.CANBUS_LISTENER_ENABLED] = restored.canbusListenerEnabled
        }
    }

    suspend fun setSmartAdvisorVoiceReplyEnabled(enabled: Boolean) {
        updatePrefs { it[Keys.SMART_ADVISOR_VOICE_REPLY_ENABLED] = enabled }
    }

    suspend fun setSmartAdvisorVoiceName(voiceName: String) {
        val normalized = normalizeSmartAdvisorVoiceName(voiceName)
        updatePrefs { it[Keys.SMART_ADVISOR_VOICE_NAME] = normalized }
    }

    private fun normalizeSmartAdvisorVoiceName(raw: String?): String = when (raw?.trim()?.lowercase()) {
        "orus" -> "Orus"
        "charon" -> "Charon"
        "fenrir" -> "Fenrir"
        else -> "Puck"
    }

    suspend fun markMorningBriefingShown(epochDay: Long, nowMillis: Long) {
        updatePrefs {
            it[Keys.LAST_MORNING_BRIEFING_EPOCH_DAY] = epochDay.coerceAtLeast(0L)
            it[Keys.LAST_ADVISOR_SESSION_MILLIS] = nowMillis.coerceAtLeast(0L)
        }
    }

    suspend fun recordAdvisorSessionTimestamp(nowMillis: Long) {
        updatePrefs { it[Keys.LAST_ADVISOR_SESSION_MILLIS] = nowMillis.coerceAtLeast(0L) }
    }
}
