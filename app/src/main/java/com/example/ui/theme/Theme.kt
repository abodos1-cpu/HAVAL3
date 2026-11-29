package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

val LocalCockpitAccent = staticCompositionLocalOf { CockpitAccentTheme.CYAN_CARBON }

private val CockpitShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HavalCockpitTheme(
    accentTheme: CockpitAccentTheme = CockpitAccentTheme.CYAN_CARBON,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentTheme.primary,
        onPrimary = ObsidianBlack,
        primaryContainer = accentTheme.primarySoft,
        onPrimaryContainer = accentTheme.primary,
        secondary = accentTheme.secondary,
        onSecondary = ObsidianBlack,
        secondaryContainer = CockpitCardElevated,
        onSecondaryContainer = TextPrimary,
        tertiary = StatusCool,
        background = ObsidianBlack,
        onBackground = TextPrimary,
        surface = CockpitSurface,
        onSurface = TextPrimary,
        surfaceVariant = CockpitCard,
        onSurfaceVariant = TextSecondary,
        outline = CockpitOutline,
        error = StatusCritical,
        onError = ObsidianBlack
    )

    CompositionLocalProvider(LocalCockpitAccent provides accentTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = CockpitShapes,
            content = content
        )
    }
}
