package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Deep eye-comfortable obsidian & navy-carbon surfaces matching the Haval H9 head unit reference
val ObsidianBlack = Color(0xFF06090F)
val CockpitSurface = Color(0xFF0B1018)
val CockpitCard = Color(0xFF0F1622)
val CockpitCardElevated = Color(0xFF151F2E)
val CockpitOutline = Color(0xFF223044)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

// Semantic status colors (tuned for low glare)
val StatusOptimal = Color(0xFF34D399)
val StatusCaution = Color(0xFFFBBF24)
val StatusCritical = Color(0xFFEF4444)
val StatusCool = Color(0xFF38BDF8)

enum class CockpitAccentTheme(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val primary: Color,
    val primarySoft: Color,
    val secondary: Color,
    val glow: Color
) {
    CYAN_CARBON(
        id = "cyan_carbon",
        titleAr = "أزرق كربوني (هافال الأصلي)",
        subtitleAr = "إضاءة سيان ثلجية مع خلفية كربون",
        primary = Color(0xFF22D3EE),
        primarySoft = Color(0x2E22D3EE),
        secondary = Color(0xFF38BDF8),
        glow = Color(0xFF06B6D4)
    ),
    LUXURY_GOLD(
        id = "luxury_gold",
        titleAr = "ذهبي فاخر",
        subtitleAr = "ذهب مطفأ مع تيتانيوم",
        primary = Color(0xFFE5B84B),
        primarySoft = Color(0x33E5B84B),
        secondary = Color(0xFF94A3B8),
        glow = Color(0xFFD4AF37)
    ),
    MIDNIGHT_SAPPHIRE(
        id = "midnight_sapphire",
        titleAr = "أزرق ياقوتي",
        subtitleAr = "إضاءة ليلية هادئة",
        primary = Color(0xFF38BDF8),
        primarySoft = Color(0x3338BDF8),
        secondary = Color(0xFF7DD3FC),
        glow = Color(0xFF0EA5E9)
    ),
    EMERALD_COMFORT(
        id = "emerald_comfort",
        titleAr = "زمردي مريح",
        subtitleAr = "راحة قصوى للعين",
        primary = Color(0xFF34D399),
        primarySoft = Color(0x3334D399),
        secondary = Color(0xFF6EE7B7),
        glow = Color(0xFF10B981)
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
        subtitleAr = "رمادي معدني أنيق",
        primary = Color(0xFFCBD5E1),
        primarySoft = Color(0x33CBD5E1),
        secondary = Color(0xFF94A3B8),
        glow = Color(0xFFE2E8F0)
    );

    companion object {
        fun fromId(id: String): CockpitAccentTheme =
            entries.firstOrNull { it.id == id } ?: CYAN_CARBON
    }
}
