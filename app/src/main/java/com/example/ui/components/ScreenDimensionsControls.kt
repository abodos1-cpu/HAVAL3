package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.ScreenDimensionMode
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

data class ScreenMetricsInfo(
    val rawWidthDp: Int,
    val rawHeightDp: Int,
    val effectiveScale: Float,
    val isWideActive: Boolean
)

@Composable
fun ScreenDimensionsDialog(
    settings: CockpitSettings,
    metrics: ScreenMetricsInfo,
    onSelectMode: (ScreenDimensionMode) -> Unit,
    onToggleAutoScale: (Boolean) -> Unit,
    onManualScaleChange: (Float) -> Unit,
    onCarSplitChange: (Float) -> Unit,
    onMarginChange: (Int) -> Unit,
    onResetAuto: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = CockpitCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AspectRatio, contentDescription = null, tint = accent.primary)
                    Text("أبعاد ومقاس الشاشة", style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ScreenDimensionsControlsBody(
                        settings = settings,
                        metrics = metrics,
                        onSelectMode = onSelectMode,
                        onToggleAutoScale = onToggleAutoScale,
                        onManualScaleChange = onManualScaleChange,
                        onCarSplitChange = onCarSplitChange,
                        onMarginChange = onMarginChange,
                        onResetAuto = onResetAuto
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("تم", color = accent.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

@Composable
fun ScreenDimensionsControlsBody(
    settings: CockpitSettings,
    metrics: ScreenMetricsInfo,
    onSelectMode: (ScreenDimensionMode) -> Unit,
    onToggleAutoScale: (Boolean) -> Unit,
    onManualScaleChange: (Float) -> Unit,
    onCarSplitChange: (Float) -> Unit,
    onMarginChange: (Int) -> Unit,
    onResetAuto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Detected live screen resolution badge
        Surface(
            color = CockpitCardElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoMode, contentDescription = null, tint = accent.primary, modifier = Modifier.size(20.dp))
                    Column {
                        Text("مقاس الشاشة المكتشف تلقائياً", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(
                            text = "${metrics.rawWidthDp} × ${metrics.rawHeightDp} dp • تكبير ${(metrics.effectiveScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = ChakraPetchFontFamily),
                            color = TextPrimary
                        )
                    }
                }
                Text(
                    text = if (metrics.isWideActive) "وضع أفقي" else "وضع طولي",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent.primary
                )
            }
        }

        // Layout Mode Chips
        Text("وضع تخطيط الشاشة:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScreenDimensionMode.entries.forEach { mode ->
                val active = mode == settings.screenDimensionMode
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("screen_mode_${mode.id}"),
                    color = if (active) accent.primary else CockpitCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = mode.titleAr,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (active) ObsidianBlack else TextPrimary
                        )
                    }
                }
            }
        }

        // Auto vs Manual UI Zoom Scale
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("تحجيم تلقائي لجميع الشاشات", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("يضبط حجم الأزرار والنصوص تلقائياً حسب أبعاد الشاشة", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Switch(
                checked = settings.autoUiScale,
                onCheckedChange = onToggleAutoScale,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBlack,
                    checkedTrackColor = accent.primary
                ),
                modifier = Modifier.testTag("auto_ui_scale_switch")
            )
        }

        val sliderScale = if (settings.autoUiScale) metrics.effectiveScale else settings.manualUiScale
        Text(
            text = "مقياس أبعاد الواجهة: ${(sliderScale * 100).roundToInt()}% ${if (settings.autoUiScale) "(تلقائي)" else "(يدوي)"}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Slider(
            value = sliderScale,
            onValueChange = onManualScaleChange,
            valueRange = 0.82f..1.20f,
            colors = SliderDefaults.colors(
                thumbColor = accent.primary,
                activeTrackColor = accent.primary,
                inactiveTrackColor = CockpitOutline
            ),
            modifier = Modifier.testTag("ui_scale_slider")
        )

        // Car Hero vs Telemetry Width Ratio
        Text(
            text = "توازن عرض السيارة مقابل العدادات: ${(settings.carSplitRatio * 100).roundToInt()}% / ${((1f - settings.carSplitRatio) * 100).roundToInt()}%",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Slider(
            value = settings.carSplitRatio,
            onValueChange = onCarSplitChange,
            valueRange = 0.36f..0.64f,
            colors = SliderDefaults.colors(
                thumbColor = accent.primary,
                activeTrackColor = accent.primary,
                inactiveTrackColor = CockpitOutline
            ),
            modifier = Modifier.testTag("car_split_ratio_slider")
        )

        // Screen Edge Margin
        Text(
            text = "هوامش حواف الشاشة: ${settings.screenMarginDp} dp",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Slider(
            value = settings.screenMarginDp.toFloat(),
            onValueChange = { onMarginChange(it.roundToInt()) },
            valueRange = 0f..28f,
            colors = SliderDefaults.colors(
                thumbColor = accent.primary,
                activeTrackColor = accent.primary,
                inactiveTrackColor = CockpitOutline
            ),
            modifier = Modifier.testTag("screen_margin_slider")
        )

        OutlinedButton(
            onClick = onResetAuto,
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("reset_screen_dimensions_auto")
        ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text("استعادة التكيف التلقائي القياسي", color = accent.primary)
        }
    }
}
