package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.TirePressureUnit
import com.example.ui.theme.CockpitAccentTheme
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CustomizationScreen(
    settings: CockpitSettings,
    onSelectAccentTheme: (CockpitAccentTheme) -> Unit,
    onSelectSpeedometerStyle: (SpeedometerStyle) -> Unit,
    onEyeComfortChange: (Float) -> Unit,
    onPressureUnitChange: (TirePressureUnit) -> Unit,
    onSpeedLimitChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("customization_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Black Haval H9 Hero Banner
        Surface(
            color = CockpitCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_user_haval_h9),
                    contentDescription = "هافال H9 باللون الأسود",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBlack.copy(alpha = 0.90f),
                                    ObsidianBlack.copy(alpha = 0.35f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp)
                ) {
                    Text(
                        text = "HAVAL H9 BLACK EDITION",
                        style = MaterialTheme.typography.titleLarge,
                        color = accent.primary
                    )
                    Text(
                        text = "تخصيص إضاءة المقصورة، شكل العداد، وراحة العين الليلية",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }

        // Color Theme Customization
        Surface(
            color = CockpitCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = accent.primary)
                    Text("تخصيص ألوان الإضاءة المحيطية", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CockpitAccentTheme.entries.forEach { theme ->
                        val active = theme == settings.accentTheme
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectAccentTheme(theme) }
                                .testTag("theme_option_${theme.id}"),
                            color = if (active) theme.primarySoft else CockpitCardElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (active) theme.primary else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(theme.primary)
                                    )
                                    Column {
                                        Text(theme.titleAr, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(theme.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                }
                                if (active) {
                                    Icon(Icons.Rounded.Check, contentDescription = "مختار", tint = theme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Speedometer Style Customization
        Surface(
            color = CockpitCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = accent.primary)
                    Text("نمط عداد السرعة", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                SpeedometerStyle.entries.forEach { style ->
                    val active = style == settings.speedometerStyle
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSpeedometerStyle(style) }
                            .testTag("speed_style_${style.id}"),
                        color = if (active) accent.primarySoft else CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(style.titleAr, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(style.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            if (active) {
                                Icon(Icons.Rounded.Check, contentDescription = "مختار", tint = accent.primary)
                            }
                        }
                    }
                }
            }
        }

        // Eye Comfort & Units
        Surface(
            color = CockpitCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Brightness4, contentDescription = null, tint = accent.primary)
                    Text("فلتر راحة العين وإعدادات التنبيه", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Text(
                    text = "تعتيم ليلي دافئ (تقليل الضوء الأزرق): ${(settings.eyeComfortLevel * 200).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Slider(
                    value = settings.eyeComfortLevel,
                    onValueChange = onEyeComfortChange,
                    valueRange = 0f..0.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    )
                )

                Text(
                    text = "تنبيه تجاوز السرعة: ${settings.speedLimitKmh} كم/س",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Slider(
                    value = settings.speedLimitKmh.toFloat(),
                    onValueChange = { onSpeedLimitChange(it.toInt()) },
                    valueRange = 60f..180f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    )
                )

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("وحدة قياس ضغط الإطارات", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TirePressureUnit.entries.forEach { unit ->
                            val selected = unit == settings.tirePressureUnit
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPressureUnitChange(unit) },
                                color = if (selected) accent.primary else CockpitCardElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) accent.primary else CockpitOutline)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unit.label,
                                        color = if (selected) ObsidianBlack else TextPrimary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
