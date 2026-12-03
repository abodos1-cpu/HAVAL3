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
    ),
    AURORA_PEAKS(
        id = "aurora_peaks",
        titleAr = "الشفق القطبي",
        subtitleAr = "قمم جبلية تحت أضواء الشفق الأخضر",
        skyTop = Color(0xFF030B10),
        skyBottom = Color(0xFF082422),
        horizonGlow = Color(0xFF34E8B6),
        terrainDark = Color(0xFF040D11),
        terrainMid = Color(0xFF0D2C2B)
    ),
    RAIN_ASPHALT(
        id = "rain_asphalt",
        titleAr = "طريق المطر الليلي",
        subtitleAr = "إسفلت ليلي هادئ وانعكاسات ناعمة",
        skyTop = Color(0xFF05080F),
        skyBottom = Color(0xFF0F1929),
        horizonGlow = Color(0xFF60A5FA),
        terrainDark = Color(0xFF070A10),
        terrainMid = Color(0xFF142136)
    ),
    COSMIC_NEBULA(
        id = "cosmic_nebula",
        titleAr = "سديم المجرة",
        subtitleAr = "سماء كونية بنفسجية فوق التلال الداكنة",
        skyTop = Color(0xFF080614),
        skyBottom = Color(0xFF1A1233),
        horizonGlow = Color(0xFFC084FC),
        terrainDark = Color(0xFF090712),
        terrainMid = Color(0xFF1E1736)
    ),
    AMBER_CANYON(
        id = "amber_canyon",
        titleAr = "وادي الغروب العنبر",
        subtitleAr = "أخاديد صحراوية مع توهج غسق دافئ",
        skyTop = Color(0xFF070B14),
        skyBottom = Color(0xFF211610),
        horizonGlow = Color(0xFFF59E0B),
        terrainDark = Color(0xFF120B08),
        terrainMid = Color(0xFF2C1B12)
    ),
    EMERALD_LAKE(
        id = "emerald_lake",
        titleAr = "بحيرة القمر الزمردية",
        subtitleAr = "بحيرة جبلية هادئة وضباب أخضر ليلي",
        skyTop = Color(0xFF040A0D),
        skyBottom = Color(0xFF0C1F1D),
        horizonGlow = Color(0xFF6EE7B7),
        terrainDark = Color(0xFF050D0D),
        terrainMid = Color(0xFF112A27)
    ),
    ROYAL_CARBON(
        id = "royal_carbon",
        titleAr = "كربون الشامبانيا",
        subtitleAr = "نسيج كربون فاخر وإضاءة دافئة ناعمة",
        skyTop = Color(0xFF050609),
        skyBottom = Color(0xFF16130E),
        horizonGlow = Color(0xFFF3D58D),
        terrainDark = Color(0xFF0A0A0D),
        terrainMid = Color(0xFF1E1B16)
    ),
    NIGHT_HIGHWAY(
        id = "night_highway",
        titleAr = "طريق الليل السريع",
        subtitleAr = "مسار مفتوح ليلي تحت نجوم هادئة",
        skyTop = Color(0xFF040814),
        skyBottom = Color(0xFF0B1C36),
        horizonGlow = Color(0xFF38BDF8),
        terrainDark = Color(0xFF050912),
        terrainMid = Color(0xFF0F2544)
    ),
    SAPPHIRE_HORIZON(
        id = "sapphire_horizon",
        titleAr = "أفق الياقوت",
        subtitleAr = "أمواج ليلية عميقة وتوهج أزرق مريح",
        skyTop = Color(0xFF040A16),
        skyBottom = Color(0xFF0B253A),
        horizonGlow = Color(0xFF67E8F9),
        terrainDark = Color(0xFF061321),
        terrainMid = Color(0xFF10324B)
    ),
    VOLCANIC_EMBER(
        id = "volcanic_ember",
        titleAr = "جمر الغسق",
        subtitleAr = "ظلال بازلتية مع دفء أحمر برتقالي هادئ",
        skyTop = Color(0xFF0A060A),
        skyBottom = Color(0xFF241013),
        horizonGlow = Color(0xFFF87171),
        terrainDark = Color(0xFF0E0709),
        terrainMid = Color(0xFF2B1216)
    ),
    SAKURA_NIGHT(
        id = "sakura_night",
        titleAr = "أمسية الساكورا",
        subtitleAr = "غسق وردي بنفسجي ناعم ومريح للعين",
        skyTop = Color(0xFF0A0714),
        skyBottom = Color(0xFF21132A),
        horizonGlow = Color(0xFFF9A8D4),
        terrainDark = Color(0xFF0D0814),
        terrainMid = Color(0xFF291834)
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
    ),
    AURORA_MINT(
        id = "aurora_mint",
        titleAr = "نعناعي قطبي",
        subtitleAr = "أخضر شفق مضيء مريح للقيادة",
        primary = Color(0xFF34E8B6),
        primarySoft = Color(0x3334E8B6),
        secondary = Color(0xFF22D3EE),
        glow = Color(0xFF10B981)
    ),
    SAPPHIRE_MIST(
        id = "sapphire_mist",
        titleAr = "ياقوتي ضبابي",
        subtitleAr = "أزرق سماوي هادئ للرحلات الليلية",
        primary = Color(0xFF60A5FA),
        primarySoft = Color(0x3360A5FA),
        secondary = Color(0xFF38BDF8),
        glow = Color(0xFF3B82F6)
    ),
    AMETHYST_DUSK(
        id = "amethyst_dusk",
        titleAr = "أرجواني كوني",
        subtitleAr = "بنفسجي ناعم متوازن التباين",
        primary = Color(0xFFC084FC),
        primarySoft = Color(0x33C084FC),
        secondary = Color(0xFF818CF8),
        glow = Color(0xFFA855F7)
    ),
    SUNSET_BRONZE(
        id = "sunset_bronze",
        titleAr = "برونزي الغسق",
        subtitleAr = "عنبر دافئ مريح للعين ليلاً",
        primary = Color(0xFFFBBF24),
        primarySoft = Color(0x33FBBF24),
        secondary = Color(0xFFFB923C),
        glow = Color(0xFFF59E0B)
    ),
    SAGE_FOREST(
        id = "sage_forest",
        titleAr = "أخضر ضبابي",
        subtitleAr = "درجة هادئة مستوحاة من الطبيعة",
        primary = Color(0xFF6EE7B7),
        primarySoft = Color(0x336EE7B7),
        secondary = Color(0xFF2DD4BF),
        glow = Color(0xFF34D399)
    ),
    CHAMPAGNE_SILK(
        id = "champagne_silk",
        titleAr = "شامبانيا حريري",
        subtitleAr = "فخامة هادئة بدرجات ذهبية ناعمة",
        primary = Color(0xFFF3D58D),
        primarySoft = Color(0x33F3D58D),
        secondary = Color(0xFFCBD5E1),
        glow = Color(0xFFE5B84B)
    ),
    ELECTRIC_COBALT(
        id = "electric_cobalt",
        titleAr = "كوبالت ليلي",
        subtitleAr = "أزرق ساطع متناغم مع البنفسجي",
        primary = Color(0xFF38BDF8),
        primarySoft = Color(0x3338BDF8),
        secondary = Color(0xFFA78BFA),
        glow = Color(0xFF0EA5E9)
    ),
    PEARL_AQUA(
        id = "pearl_aqua",
        titleAr = "أكوا لؤلؤي",
        subtitleAr = "سماوي مائي بارد ومريح",
        primary = Color(0xFF67E8F9),
        primarySoft = Color(0x3367E8F9),
        secondary = Color(0xFF93C5FD),
        glow = Color(0xFF22D3EE)
    ),
    WARM_RUBY(
        id = "warm_ruby",
        titleAr = "ياقوت دافئ",
        subtitleAr = "أحمر مخملي ناعم لا يجهد العين",
        primary = Color(0xFFF87171),
        primarySoft = Color(0x33F87171),
        secondary = Color(0xFFFB923C),
        glow = Color(0xFFEF4444)
    ),
    SAKURA_ROSE(
        id = "sakura_rose",
        titleAr = "وردي ساكورا",
        subtitleAr = "درجة وردية هادئة أنيقة",
        primary = Color(0xFFF9A8D4),
        primarySoft = Color(0x33F9A8D4),
        secondary = Color(0xFFC4B5FD),
        glow = Color(0xFFF472B6)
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
        ),
        ReadyThemePreset(
            id = "aurora_peaks_pro",
            titleAr = "الشفق القطبي 4K",
            subtitleAr = "أضواء شفق أخضر زمردي فوق قمم جبلية هادئة",
            scene = CockpitBackgroundScene.AURORA_PEAKS,
            accent = CockpitAccentTheme.AURORA_MINT,
            tabColors = listOf(
                Color(0xFF34E8B6),
                Color(0xFF22D3EE),
                Color(0xFF6EE7B7),
                Color(0xFF34E8B6),
                Color(0xFFCBD5E1)
            )
        ),
        ReadyThemePreset(
            id = "rain_asphalt_pro",
            titleAr = "طريق المطر الليلي 4K",
            subtitleAr = "طريق ليلي ناعم مريح للعين بألوان ياقوتية",
            scene = CockpitBackgroundScene.RAIN_ASPHALT,
            accent = CockpitAccentTheme.SAPPHIRE_MIST,
            tabColors = listOf(
                Color(0xFF60A5FA),
                Color(0xFF38BDF8),
                Color(0xFF93C5FD),
                Color(0xFF60A5FA),
                Color(0xFFCBD5E1)
            )
        ),
        ReadyThemePreset(
            id = "cosmic_nebula_pro",
            titleAr = "سديم المجرة 4K",
            subtitleAr = "أفق مجري داكن مريح للقيادة الليلية",
            scene = CockpitBackgroundScene.COSMIC_NEBULA,
            accent = CockpitAccentTheme.AMETHYST_DUSK,
            tabColors = listOf(
                Color(0xFFC084FC),
                Color(0xFF818CF8),
                Color(0xFFF9A8D4),
                Color(0xFFC084FC),
                Color(0xFFCBD5E1)
            )
        ),
        ReadyThemePreset(
            id = "amber_canyon_pro",
            titleAr = "وادي الغروب العنبر 4K",
            subtitleAr = "أخاديد الغسق الدافئة بتفاصيل واضحة",
            scene = CockpitBackgroundScene.AMBER_CANYON,
            accent = CockpitAccentTheme.SUNSET_BRONZE,
            tabColors = listOf(
                Color(0xFFFBBF24),
                Color(0xFFFB923C),
                Color(0xFFE5B84B),
                Color(0xFFFBBF24),
                Color(0xFF94A3B8)
            )
        ),
        ReadyThemePreset(
            id = "emerald_lake_pro",
            titleAr = "بحيرة القمر الزمردية 4K",
            subtitleAr = "انعكاس قمر وضباب غابات مريح للعين",
            scene = CockpitBackgroundScene.EMERALD_LAKE,
            accent = CockpitAccentTheme.SAGE_FOREST,
            tabColors = listOf(
                Color(0xFF6EE7B7),
                Color(0xFF2DD4BF),
                Color(0xFF34D399),
                Color(0xFF6EE7B7),
                Color(0xFFCBD5E1)
            )
        ),
        ReadyThemePreset(
            id = "royal_carbon_luxury",
            titleAr = "كربون الشامبانيا الفاخر",
            subtitleAr = "نسيج كربون داكن مع بريق شامبانيا دافئ",
            scene = CockpitBackgroundScene.ROYAL_CARBON,
            accent = CockpitAccentTheme.CHAMPAGNE_SILK,
            tabColors = listOf(
                Color(0xFFF3D58D),
                Color(0xFFE5B84B),
                Color(0xFFCBD5E1),
                Color(0xFFF3D58D),
                Color(0xFF94A3B8)
            )
        ),
        ReadyThemePreset(
            id = "night_highway_cruise",
            titleAr = "طريق الليل السريع",
            subtitleAr = "إضاءة طرق سريعة حديثة وتباين مريح",
            scene = CockpitBackgroundScene.NIGHT_HIGHWAY,
            accent = CockpitAccentTheme.ELECTRIC_COBALT,
            tabColors = listOf(
                Color(0xFF38BDF8),
                Color(0xFFA78BFA),
                Color(0xFF60A5FA),
                Color(0xFF38BDF8),
                Color(0xFFE2E8F0)
            )
        ),
        ReadyThemePreset(
            id = "sapphire_horizon_calm",
            titleAr = "أفق الياقوت الهادئ",
            subtitleAr = "تدرجات زرقاء عميقة وموجات ناعمة",
            scene = CockpitBackgroundScene.SAPPHIRE_HORIZON,
            accent = CockpitAccentTheme.PEARL_AQUA,
            tabColors = listOf(
                Color(0xFF67E8F9),
                Color(0xFF93C5FD),
                Color(0xFF2DD4BF),
                Color(0xFF67E8F9),
                Color(0xFFCBD5E1)
            )
        ),
        ReadyThemePreset(
            id = "volcanic_ember_warm",
            titleAr = "جمر الغسق الدافئ",
            subtitleAr = "تباين ليلي مريح بألوان ياقوتية وبرتقالية",
            scene = CockpitBackgroundScene.VOLCANIC_EMBER,
            accent = CockpitAccentTheme.WARM_RUBY,
            tabColors = listOf(
                Color(0xFFF87171),
                Color(0xFFFB923C),
                Color(0xFFFBBF24),
                Color(0xFFF87171),
                Color(0xFFCBD5E1)
            )
        ),
        ReadyThemePreset(
            id = "sakura_night_zen",
            titleAr = "أمسية الساكورا الهادئة",
            subtitleAr = "ألوان مسائية ناعمة ومريحة أثناء القيادة",
            scene = CockpitBackgroundScene.SAKURA_NIGHT,
            accent = CockpitAccentTheme.SAKURA_ROSE,
            tabColors = listOf(
                Color(0xFFF9A8D4),
                Color(0xFFC4B5FD),
                Color(0xFF818CF8),
                Color(0xFFF9A8D4),
                Color(0xFFE2E8F0)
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
