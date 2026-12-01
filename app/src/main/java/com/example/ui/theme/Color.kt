package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Deep eye-comfortable obsidian & navy-carbon surfaces
val ObsidianBlack = Color(0xFF06090F)
val CockpitSurface = Color(0xFF0B1018)
val CockpitCard = Color(0xFF0F1622)
val CockpitCardElevated = Color(0xFF151F2E)
val CockpitOutline = Color(0xFF223044)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

// Semantic status colors
val StatusOptimal = Color(0xFF34D399)
val StatusCaution = Color(0xFFFBBF24)
val StatusCritical = Color(0xFFEF4444)
val StatusCool = Color(0xFF38BDF8)

enum class CockpitBackgroundScene(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val skyTop: Color,
    val skyBottom: Color,
    val horizonGlow: Color,
    val terrainDark: Color,
    val terrainMid: Color
) {
    SANDS(
        id = "sands",
        titleAr = "الرمال",
        subtitleAr = "كثبان رملية ذهبية هادئة",
        skyTop = Color(0xFF090A0F),
        skyBottom = Color(0xFF1F170E),
        horizonGlow = Color(0xFFD4A044),
        terrainDark = Color(0xFF120C06),
        terrainMid = Color(0xFF2E2012)
    ),
    DESERT(
        id = "desert",
        titleAr = "الصحراء",
        subtitleAr = "صحراء ليلية مرصعة بالنجوم",
        skyTop = Color(0xFF060812),
        skyBottom = Color(0xFF1E1310),
        horizonGlow = Color(0xFFC26D3A),
        terrainDark = Color(0xFF100A08),
        terrainMid = Color(0xFF2B1912)
    ),
    CITY(
        id = "city",
        titleAr = "المدينة",
        subtitleAr = "أفق المدينة وأضواء المساء",
        skyTop = Color(0xFF050914),
        skyBottom = Color(0xFF0F1B30),
        horizonGlow = Color(0xFF22D3EE),
        terrainDark = Color(0xFF060A12),
        terrainMid = Color(0xFF132036)
    ),
    SNOW(
        id = "snow",
        titleAr = "الثلج",
        subtitleAr = "قمم ثلجية وسماء قطبية",
        skyTop = Color(0xFF070D18),
        skyBottom = Color(0xFF14253B),
        horizonGlow = Color(0xFF7DD3FC),
        terrainDark = Color(0xFF0B1420),
        terrainMid = Color(0xFF1D324A)
    ),
    FOREST(
        id = "forest",
        titleAr = "الغابات",
        subtitleAr = "غابات صنوبرية وضباب هادئ",
        skyTop = Color(0xFF050C0A),
        skyBottom = Color(0xFF0D211B),
        horizonGlow = Color(0xFF34D399),
        terrainDark = Color(0xFF050D0A),
        terrainMid = Color(0xFF112921)
    ),
    BEACH(
        id = "beach",
        titleAr = "الشاطئ",
        subtitleAr = "ساحل مسائي وأمواج هادئة",
        skyTop = Color(0xFF060B14),
        skyBottom = Color(0xFF0D2230),
        horizonGlow = Color(0xFF2DD4BF),
        terrainDark = Color(0xFF061119),
        terrainMid = Color(0xFF112D3C)
    );

    companion object {
        fun fromId(id: String): CockpitBackgroundScene =
            entries.firstOrNull { it.id == id } ?: SANDS
    }
}

enum class CockpitAccentTheme(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val primary: Color,
    val primarySoft: Color,
    val secondary: Color,
    val glow: Color
) {
    LUXURY_GOLD(
        id = "luxury_gold",
        titleAr = "ذهبي رملي فاخر",
        subtitleAr = "ذهب دافئ متناسق مع الرمال",
        primary = Color(0xFFE5B84B),
        primarySoft = Color(0x33E5B84B),
        secondary = Color(0xFFD99B4E),
        glow = Color(0xFFD4AF37)
    ),
    CYAN_CARBON(
        id = "cyan_carbon",
        titleAr = "أزرق كربوني ليلي",
        subtitleAr = "إضاءة سيان ثلجية مع كربون",
        primary = Color(0xFF22D3EE),
        primarySoft = Color(0x2E22D3EE),
        secondary = Color(0xFF38BDF8),
        glow = Color(0xFF06B6D4)
    ),
    COPPER_DESERT(
        id = "copper_desert",
        titleAr = "نحاسي صحراوي",
        subtitleAr = "برونزي دافئ لرحلات البر",
        primary = Color(0xFFF59E0B),
        primarySoft = Color(0x33F59E0B),
        secondary = Color(0xFFFB923C),
        glow = Color(0xFFD97706)
    ),
    ARCTIC_FROST(
        id = "arctic_frost",
        titleAr = "أزرق ثلجي صافي",
        subtitleAr = "أزرق جليدي هادئ للعين",
        primary = Color(0xFF7DD3FC),
        primarySoft = Color(0x337DD3FC),
        secondary = Color(0xFF93C5FD),
        glow = Color(0xFF38BDF8)
    ),
    EMERALD_COMFORT(
        id = "emerald_comfort",
        titleAr = "زمردي الغابات",
        subtitleAr = "أخضر طبيعي مريح للعين",
        primary = Color(0xFF34D399),
        primarySoft = Color(0x3334D399),
        secondary = Color(0xFF6EE7B7),
        glow = Color(0xFF10B981)
    ),
    OCEAN_TEAL(
        id = "ocean_teal",
        titleAr = "فيروزي ساحلي",
        subtitleAr = "تدرج بحري أنيق وهادئ",
        primary = Color(0xFF2DD4BF),
        primarySoft = Color(0x332DD4BF),
        secondary = Color(0xFF5EEAD4),
        glow = Color(0xFF14B8A6)
    ),
    CRIMSON_SPORT(
        id = "crimson_sport",
        titleAr = "قرمزي رياضي",
        subtitleAr = "طابع دفع رباعي جريء",
        primary = Color(0xFFFB7185),
        primarySoft = Color(0x33FB7185),
        secondary = Color(0xFFFDA4AF),
        glow = Color(0xFFE11D48)
    ),
    TITANIUM_SILVER(
        id = "titanium_silver",
        titleAr = "تيتانيوم فضي",
        subtitleAr = "رمادي معدني فخم",
        primary = Color(0xFFCBD5E1),
        primarySoft = Color(0x33CBD5E1),
        secondary = Color(0xFF94A3B8),
        glow = Color(0xFFE2E8F0)
    );

    companion object {
        fun fromId(id: String): CockpitAccentTheme =
            entries.firstOrNull { it.id == id } ?: LUXURY_GOLD
    }
}

data class ReadyThemePreset(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val scene: CockpitBackgroundScene,
    val accent: CockpitAccentTheme,
    val tabColors: List<Color>
)

object ReadyThemePresets {
    val presets = listOf(
        ReadyThemePreset(
            id = "golden_sands",
            titleAr = "الرمال الذهبية 4K (الأساسي)",
            subtitleAr = "كثبان رملية واقعية مع إضاءة ذهبية وعنبرية",
            scene = CockpitBackgroundScene.SANDS,
            accent = CockpitAccentTheme.LUXURY_GOLD,
            tabColors = listOf(
                Color(0xFFE5B84B), // التطبيقات
                Color(0xFFF59E0B), // الخرائط
                Color(0xFFFB923C), // الموسيقى
                Color(0xFFE5B84B), // السيارة
                Color(0xFFCBD5E1)  // الإعدادات
            )
        ),
        ReadyThemePreset(
            id = "desert_safari",
            titleAr = "سفاري الصحراء 4K",
            subtitleAr = "صحراء نجوم واقعية مع ألوان نحاسية وبرونزية",
            scene = CockpitBackgroundScene.DESERT,
            accent = CockpitAccentTheme.COPPER_DESERT,
            tabColors = listOf(
                Color(0xFFF59E0B),
                Color(0xFFFB923C),
                Color(0xFFFB7185),
                Color(0xFFE5B84B),
                Color(0xFF94A3B8)
            )
        ),
        ReadyThemePreset(
            id = "cyber_city",
            titleAr = "أضواء المدينة 4K",
            subtitleAr = "أفق مدينة ليلي واقعي مع سيان ثلجي وأزرق",
            scene = CockpitBackgroundScene.CITY,
            accent = CockpitAccentTheme.CYAN_CARBON,
            tabColors = listOf(
                Color(0xFF22D3EE),
                Color(0xFF38BDF8),
                Color(0xFFA78BFA),
                Color(0xFF22D3EE),
                Color(0xFFCBD5E1)
            )
        ),
        ReadyThemePreset(
            id = "arctic_snow",
            titleAr = "شتاء الثلج 4K",
            subtitleAr = "قمم ثلجية وأضواء قطبية مع أزرق جليدي",
            scene = CockpitBackgroundScene.SNOW,
            accent = CockpitAccentTheme.ARCTIC_FROST,
            tabColors = listOf(
                Color(0xFF7DD3FC),
                Color(0xFF60A5FA),
                Color(0xFFCBD5E1),
                Color(0xFF7DD3FC),
                Color(0xFFA78BFA)
            )
        ),
        ReadyThemePreset(
            id = "emerald_forest",
            titleAr = "هدوء الغابات 4K",
            subtitleAr = "غابات صنوبرية وضباب واقعي مع أخضر مريح",
            scene = CockpitBackgroundScene.FOREST,
            accent = CockpitAccentTheme.EMERALD_COMFORT,
            tabColors = listOf(
                Color(0xFF34D399),
                Color(0xFF2DD4BF),
                Color(0xFF6EE7B7),
                Color(0xFF34D399),
                Color(0xFF94A3B8)
            )
        ),
        ReadyThemePreset(
            id = "midnight_beach",
            titleAr = "شاطئ المساء 4K",
            subtitleAr = "ساحل قمري واقعي مع ألوان فيروزية ومائية",
            scene = CockpitBackgroundScene.BEACH,
            accent = CockpitAccentTheme.OCEAN_TEAL,
            tabColors = listOf(
                Color(0xFF2DD4BF),
                Color(0xFF22D3EE),
                Color(0xFF60A5FA),
                Color(0xFF2DD4BF),
                Color(0xFFE5B84B)
            )
        )
    )
}

data class TabColorSwatch(val nameAr: String, val color: Color)

object TabColorSwatches {
    val swatches = listOf(
        TabColorSwatch("ذهبي", Color(0xFFE5B84B)),
        TabColorSwatch("سيان", Color(0xFF22D3EE)),
        TabColorSwatch("نحاسي", Color(0xFFF59E0B)),
        TabColorSwatch("أزرق", Color(0xFF60A5FA)),
        TabColorSwatch("زمردي", Color(0xFF34D399)),
        TabColorSwatch("فيروزي", Color(0xFF2DD4BF)),
        TabColorSwatch("قرمزي", Color(0xFFFB7185)),
        TabColorSwatch("بنفسجي", Color(0xFFA78BFA)),
        TabColorSwatch("فضي", Color(0xFFCBD5E1))
    )
}
