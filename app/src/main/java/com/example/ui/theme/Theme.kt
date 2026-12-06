package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.data.preferences.CockpitFontFamilyPreset
import com.example.data.preferences.CockpitTextColorPreset

@Immutable
data class CockpitTextColors(
    val primary: Color = TextPrimary,
    val heading: Color = TextPrimary,
    val secondary: Color = TextSecondary
)

val LocalCockpitAccent = staticCompositionLocalOf { CockpitAccentTheme.LUXURY_GOLD }
val LocalCockpitTextColors = staticCompositionLocalOf { CockpitTextColors() }
val LocalCockpitUiStyle = staticCompositionLocalOf { CockpitUiStylePreset.CLASSIC_GOLD_PILL }

fun resolveCockpitTextColors(
    preset: CockpitTextColorPreset,
    accentTheme: CockpitAccentTheme
): CockpitTextColors {
    return when (preset) {
        CockpitTextColorPreset.THEME_HARMONY -> CockpitTextColors(
            primary = lerp(Color(0xFFF8FAFC), accentTheme.primary, 0.14f),
            heading = lerp(Color(0xFFF8FAFC), accentTheme.primary, 0.34f),
            secondary = lerp(Color(0xFFCBD5E1), accentTheme.secondary, 0.22f)
        )
        CockpitTextColorPreset.PURE_WHITE -> CockpitTextColors(
            primary = Color(0xFFFFFFFF),
            heading = Color(0xFFFFFFFF),
            secondary = Color(0xFFE2E8F0)
        )
        CockpitTextColorPreset.WARM_GOLD -> CockpitTextColors(
            primary = Color(0xFFFEF3C7),
            heading = Color(0xFFFDE68A),
            secondary = Color(0xFFFCD34D).copy(alpha = 0.84f)
        )
        CockpitTextColorPreset.ICE_CYAN -> CockpitTextColors(
            primary = Color(0xFFE0F2FE),
            heading = Color(0xFF7DD3FC),
            secondary = Color(0xFFBAE6FD).copy(alpha = 0.85f)
        )
        CockpitTextColorPreset.MINT_LIGHT -> CockpitTextColors(
            primary = Color(0xFFD1FAE5),
            heading = Color(0xFF6EE7B7),
            secondary = Color(0xFFA7F3D0).copy(alpha = 0.85f)
        )
        CockpitTextColorPreset.SOFT_ROSE -> CockpitTextColors(
            primary = Color(0xFFFFE4E6),
            heading = Color(0xFFFDA4AF),
            secondary = Color(0xFFFECDD3).copy(alpha = 0.85f)
        )
    }
}

@Composable
fun HavalCockpitTheme(
    accentTheme: CockpitAccentTheme = CockpitAccentTheme.LUXURY_GOLD,
    uiStylePreset: CockpitUiStylePreset = CockpitUiStylePreset.CLASSIC_GOLD_PILL,
    fontFamilyPreset: CockpitFontFamilyPreset = CockpitFontFamilyPreset.CAIRO,
    fontScaleMultiplier: Float = 1.12f,
    boldTextEnabled: Boolean = true,
    fontColorPreset: CockpitTextColorPreset = CockpitTextColorPreset.THEME_HARMONY,
    content: @Composable () -> Unit
) {
    val textColors = remember(fontColorPreset, accentTheme) {
        resolveCockpitTextColors(fontColorPreset, accentTheme)
    }
    val typography = remember(fontFamilyPreset, fontScaleMultiplier, boldTextEnabled) {
        buildCockpitTypography(
            preset = fontFamilyPreset,
            scaleMultiplier = fontScaleMultiplier,
            boldEnabled = boldTextEnabled
        )
    }
    val shapes = remember(uiStylePreset) {
        Shapes(
            small = uiStylePreset.cardShape(compact = true),
            medium = uiStylePreset.cardShape(compact = false),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(28.dp)
        )
    }

    val colorScheme = darkColorScheme(
        primary = accentTheme.primary,
        onPrimary = ObsidianBlack,
        primaryContainer = accentTheme.primarySoft,
        onPrimaryContainer = accentTheme.primary,
        secondary = accentTheme.secondary,
        onSecondary = ObsidianBlack,
        secondaryContainer = CockpitCardElevated,
        onSecondaryContainer = textColors.primary,
        tertiary = StatusCool,
        background = ObsidianBlack,
        onBackground = textColors.primary,
        surface = CockpitSurface,
        onSurface = textColors.primary,
        surfaceVariant = CockpitCard,
        onSurfaceVariant = textColors.secondary,
        outline = CockpitOutline,
        error = StatusCritical,
        onError = ObsidianBlack
    )

    CompositionLocalProvider(
        LocalCockpitAccent provides accentTheme,
        LocalCockpitTextColors provides textColors,
        LocalCockpitUiStyle provides uiStylePreset
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
