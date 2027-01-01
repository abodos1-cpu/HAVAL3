package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.CockpitSettings
import com.example.data.telemetry.GearboxDiagnosticUiState
import com.example.data.telemetry.ObdLiveSnapshot
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import java.util.Locale
import kotlin.math.abs

private data class SpeedCalibrationPreset(
    val percent: Float,
    val label: String,
    val tag: String
)

private val SPEED_CALIBRATION_PRESETS = listOf(
    SpeedCalibrationPreset(0f, "0%", "speed_cal_preset_0"),
    SpeedCalibrationPreset(3f, "+3%", "speed_cal_preset_3"),
    SpeedCalibrationPreset(3.5f, "+3.5%", "speed_cal_preset_3_5"),
    SpeedCalibrationPreset(4f, "+4%", "speed_cal_preset_4")
)

internal fun formatCalibrationPercentLabel(percent: Float): String {
    val safe = if (percent.isFinite()) percent.coerceIn(-10f, 10f) else 0f
    if (abs(safe) < 0.05f) return "0%"
    val sign = if (safe > 0f) "+" else "-"
    val absVal = abs(safe)
    val isWhole = abs(absVal - absVal.toInt().toFloat()) < 0.05f
    val num = if (isWhole) {
        absVal.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", absVal)
    }
    return "$sign$num%"
}

internal fun formatCalibrationOffsetLabel(offsetKmh: Int): String {
    val clamped = offsetKmh.coerceIn(-8, 8)
    return when {
        clamped > 0 -> "+$clamped كم/س"
        clamped < 0 -> "$clamped كم/س"
        else -> "0 كم/س"
    }
}

@Composable
internal fun ObdGearboxDiagnosticSection(
    settings: CockpitSettings,
    obdSnapshot: ObdLiveSnapshot,
    diagnosticState: GearboxDiagnosticUiState,
    onDiagnoseGearboxTemp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val isScanning = diagnosticState is GearboxDiagnosticUiState.Scanning
    val hasCachedTcu = settings.cachedTcuHeader.isNotBlank() &&
        settings.cachedTcuRxFilter.isNotBlank() &&
        settings.cachedTcuPid.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("obd_gearbox_diagnostic_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CockpitOutline.copy(alpha = 0.55f))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "تشخيص حساس حرارة القير (TCU / ATF)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = textColors.heading
                )
            }
            if (obdSnapshot.hasFreshGearboxTemp && obdSnapshot.gearboxTempC != null) {
                Surface(
                    color = StatusOptimal.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "${obdSnapshot.gearboxTempC}°م مباشر",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = StatusOptimal,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (hasCachedTcu) {
            Surface(
                color = CockpitCardElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "المسار المحفوظ للقير: ${settings.cachedTcuHeader} → ${settings.cachedTcuRxFilter}  •  PID: ${settings.cachedTcuPid}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = accent.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Button(
            onClick = onDiagnoseGearboxTemp,
            enabled = obdSnapshot.isConnected && !isScanning,
            colors = ButtonDefaults.buttonColors(
                containerColor = accent.primarySoft,
                contentColor = accent.primary,
                disabledContainerColor = CockpitCardElevated,
                disabledContentColor = textColors.secondary.copy(alpha = 0.6f)
            ),
            border = BorderStroke(
                1.dp,
                if (obdSnapshot.isConnected) accent.primary.copy(alpha = 0.7f) else CockpitOutline
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("obd_diagnose_gearbox_button")
        ) {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = accent.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "جاري فحص وحدات القير (7E1 / 7E2 / 7E0)...",
                    fontWeight = FontWeight.Bold
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "فحص حرارة القير",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "فحص حرارة القير",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (!obdSnapshot.isConnected && diagnosticState is GearboxDiagnosticUiState.Idle) {
            Text(
                text = "يتفعّل زر الفحص السريع تلقائياً عند اتصال قطعة OBD-II بالسيارة.",
                style = MaterialTheme.typography.labelSmall,
                color = textColors.secondary
            )
        }

        when (diagnosticState) {
            GearboxDiagnosticUiState.Idle,
            GearboxDiagnosticUiState.Scanning -> Unit

            is GearboxDiagnosticUiState.Found -> {
                Surface(
                    color = StatusOptimal.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obd_gearbox_result_found")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StatusOptimal,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "تم العثور على حساس القير بنجاح",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = StatusOptimal
                            )
                        }
                        Text(
                            text = "حرارة زيت القير الحالية: ${diagnosticState.tempC}°م",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = textColors.heading
                        )
                        Text(
                            text = "Header: ${diagnosticState.header} → Rx: ${diagnosticState.rxFilter} | PID: ${diagnosticState.pid}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = textColors.primary
                        )
                        if (diagnosticState.rawHex.isNotBlank()) {
                            Text(
                                text = "Raw Hex: ${diagnosticState.rawHex}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = textColors.secondary
                            )
                        }
                    }
                }
            }

            is GearboxDiagnosticUiState.NotFound -> {
                Surface(
                    color = StatusCaution.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusCaution.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obd_gearbox_result_not_found")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = StatusCaution,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "نتيجة فحص حرارة القير",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = StatusCaution
                            )
                        }
                        Text(
                            text = diagnosticState.messageAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.primary
                        )
                        if (!diagnosticState.closestRawHex.isNullOrBlank()) {
                            Surface(
                                color = CockpitCardElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CockpitOutline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "أقرب رد خام (${diagnosticState.closestHeader.orEmpty()} → ${diagnosticState.closestRxFilter.orEmpty()} | PID ${diagnosticState.closestPid.orEmpty()}):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColors.secondary
                                    )
                                    Text(
                                        text = diagnosticState.closestRawHex,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = accent.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            is GearboxDiagnosticUiState.Error -> {
                Surface(
                    color = StatusCritical.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obd_gearbox_result_error")
                ) {
                    Text(
                        text = diagnosticState.messageAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCritical,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (obdSnapshot.tpmsDiscoveryLog.isNotBlank()) {
            val clipboardManager = LocalClipboardManager.current
            var copiedTpmsLog by remember(obdSnapshot.tpmsDiscoveryLog) { mutableStateOf(false) }
            Surface(
                color = CockpitCardElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("obd_tpms_discovery_log_card")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "سجل فحص حساسات الإطارات TPMS (76C → 7AC)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent.primary,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(obdSnapshot.tpmsDiscoveryLog))
                                copiedTpmsLog = true
                            },
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("obd_tpms_copy_log_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "نسخ سجل TPMS",
                                tint = accent.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (copiedTpmsLog) "تم النسخ" else "نسخ السجل",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent.primary
                            )
                        }
                    }
                    Text(
                        text = obdSnapshot.tpmsDiscoveryLog,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = textColors.secondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun ObdSpeedCalibrationSection(
    settings: CockpitSettings,
    isObdConnected: Boolean,
    rawObdSpeedKmhProvider: () -> Int?,
    calibratedSpeedKmhProvider: () -> Int,
    onSpeedCalibrationPercentChange: (Float) -> Unit,
    onSpeedCalibrationOffsetChange: (Int) -> Unit,
    onResetSpeedCalibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val currentPercent = settings.speedCalibrationPercent.coerceIn(-10f, 10f)
    val currentOffset = settings.speedCalibrationOffsetKmh.coerceIn(-8, 8)
    val hasActiveCalibration = abs(currentPercent) >= 0.05f || currentOffset != 0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("obd_speed_calibration_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CockpitOutline.copy(alpha = 0.55f))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "معايرة عداد السرعة (تطابق الطبلون)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = textColors.heading
                    )
                    Text(
                        text = "يطابق عداد التطبيق مع طبلون السيارة فوراً ويبقى 0 كم/س عند التوقف",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColors.secondary
                    )
                }
            }

            OutlinedButton(
                onClick = onResetSpeedCalibration,
                enabled = hasActiveCalibration,
                border = BorderStroke(
                    1.dp,
                    if (hasActiveCalibration) accent.primary.copy(alpha = 0.7f) else CockpitOutline
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("obd_speed_calibration_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "إعادة ضبط المعايرة",
                    tint = if (hasActiveCalibration) accent.primary else textColors.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "إعادة ضبط (0)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (hasActiveCalibration) accent.primary else textColors.secondary
                )
            }
        }

        // Isolated leaf composable so ~5–6 Hz speed ticks only recompose these 2 readout boxes
        ObdSpeedLiveComparisonRow(
            isObdConnected = isObdConnected,
            rawObdSpeedKmhProvider = rawObdSpeedKmhProvider,
            calibratedSpeedKmhProvider = calibratedSpeedKmhProvider
        )

        // Percentage quick presets (0%, +3%, +3.5%, +4%)
        Text(
            text = "نسبة التطابق السريعة مع الطبلون:",
            style = MaterialTheme.typography.labelSmall,
            color = textColors.secondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SPEED_CALIBRATION_PRESETS.forEach { preset ->
                val isSelected = abs(currentPercent - preset.percent) < 0.05f
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSpeedCalibrationPercentChange(preset.percent) }
                        .testTag(preset.tag),
                    color = if (isSelected) accent.primary else CockpitCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isSelected) accent.primary else CockpitOutline)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isSelected) ObsidianBlack else textColors.primary
                        )
                    }
                }
            }
        }

        // Fine percentage stepper (-10% to +10%, step 0.5%)
        CalibrationStepperRow(
            title = "ضبط دقيق للنسبة (خطوة 0.5%)",
            valueLabel = formatCalibrationPercentLabel(currentPercent),
            canDecrement = currentPercent > -10f + 0.05f,
            canIncrement = currentPercent < 10f - 0.05f,
            onDecrement = { onSpeedCalibrationPercentChange((currentPercent - 0.5f).coerceAtLeast(-10f)) },
            onIncrement = { onSpeedCalibrationPercentChange((currentPercent + 0.5f).coerceAtMost(10f)) },
            minusTag = "speed_cal_pct_minus",
            plusTag = "speed_cal_pct_plus",
            minusContentDescription = "تقليل نسبة معايرة السرعة نصف بالمئة",
            plusContentDescription = "زيادة نسبة معايرة السرعة نصف بالمئة"
        )

        // Fixed offset stepper (-8 to +8 km/h, step 1 km/h)
        CalibrationStepperRow(
            title = "إزاحة ثابتة (كم/س) — أثناء الحركة فقط",
            valueLabel = formatCalibrationOffsetLabel(currentOffset),
            canDecrement = currentOffset > -8,
            canIncrement = currentOffset < 8,
            onDecrement = { onSpeedCalibrationOffsetChange((currentOffset - 1).coerceAtLeast(-8)) },
            onIncrement = { onSpeedCalibrationOffsetChange((currentOffset + 1).coerceAtMost(8)) },
            minusTag = "speed_cal_offset_minus",
            plusTag = "speed_cal_offset_plus",
            minusContentDescription = "تقليل إزاحة السرعة كيلومتر واحد",
            plusContentDescription = "زيادة إزاحة السرعة كيلومتر واحد"
        )
    }
}

@Composable
private fun ObdSpeedLiveComparisonRow(
    isObdConnected: Boolean,
    rawObdSpeedKmhProvider: () -> Int?,
    calibratedSpeedKmhProvider: () -> Int
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val rawSpeed = rawObdSpeedKmhProvider()
    val calibratedSpeed = calibratedSpeedKmhProvider()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = CockpitCardElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "قراءة OBD2 الخام",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
                Text(
                    text = if (isObdConnected && rawSpeed != null) "$rawSpeed كم/س" else "-- كم/س",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = textColors.heading,
                    modifier = Modifier.testTag("obd_raw_speed_value")
                )
            }
        }

        Surface(
            color = accent.primarySoft,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.65f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "السرعة بعد المعايرة (المعروضة في الثيم)",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
                Text(
                    text = "$calibratedSpeed كم/س",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = accent.primary,
                    modifier = Modifier.testTag("obd_calibrated_speed_value")
                )
            }
        }
    }
}

@Composable
private fun CalibrationStepperRow(
    title: String,
    valueLabel: String,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    minusTag: String,
    plusTag: String,
    minusContentDescription: String,
    plusContentDescription: String
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current

    Surface(
        color = CockpitCardElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CockpitOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = textColors.primary,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = canDecrement, onClick = onDecrement)
                        .testTag(minusTag),
                    color = if (canDecrement) accent.primarySoft else CockpitCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (canDecrement) accent.primary.copy(alpha = 0.65f) else CockpitOutline
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = minusContentDescription,
                            tint = if (canDecrement) accent.primary else textColors.secondary.copy(alpha = 0.45f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    ),
                    color = accent.primary
                )

                Surface(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = canIncrement, onClick = onIncrement)
                        .testTag(plusTag),
                    color = if (canIncrement) accent.primarySoft else CockpitCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (canIncrement) accent.primary.copy(alpha = 0.65f) else CockpitOutline
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = plusContentDescription,
                            tint = if (canIncrement) accent.primary else textColors.secondary.copy(alpha = 0.45f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
