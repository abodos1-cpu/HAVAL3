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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.HeadlightSourceMode
import com.example.data.telemetry.BcmDiagnosticUiState
import com.example.data.telemetry.ObdLiveSnapshot
import com.example.data.telemetry.TurnSignalState
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal

@Composable
internal fun ObdLightingAndTurnSignalSection(
    settings: CockpitSettings,
    obdSnapshot: ObdLiveSnapshot,
    effectiveHeadlightsOn: Boolean,
    activeHeadlightsSourceAr: String,
    activeTurnSignalSourceAr: String,
    bcmDiagnosticState: BcmDiagnosticUiState,
    onSelectLightSourceMode: (String) -> Unit,
    onToggleObdTurnSignalSync: (Boolean) -> Unit,
    onToggleCanbusListener: (Boolean) -> Unit,
    onDiagnoseBcmLights: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val selectedMode = HeadlightSourceMode.fromId(settings.lightSourceMode)
    val isScanningBcm = bcmDiagnosticState is BcmDiagnosticUiState.Scanning

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("obd_lighting_source_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CockpitOutline.copy(alpha = 0.55f))
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LightMode,
                contentDescription = null,
                tint = accent.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "مصدر الأنوار وإشارات الانعطاف",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = textColors.heading
                )
                Text(
                    text = "يدعم شاشات الوكالة (AI Box / ILL)، كانبس الشاشة، OBD2، والغروب تلقائياً",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
            }
        }

        // Active live source readout strip
        Surface(
            color = CockpitCardElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
                1.dp,
                if (effectiveHeadlightsOn) accent.primary.copy(alpha = 0.6f) else CockpitOutline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("lighting_active_source_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (effectiveHeadlightsOn) StatusOptimal else textColors.secondary.copy(alpha = 0.5f))
                    )
                    Text(
                        text = "الأنوار: $activeHeadlightsSourceAr (${if (effectiveHeadlightsOn) "مضيئة" else "مطفأة"})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (effectiveHeadlightsOn) StatusOptimal else textColors.primary
                    )
                }
                Text(
                    text = "الإشارات: $activeTurnSignalSourceAr",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent.primary
                )
            }
        }

        // 4-mode headlight source chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeadlightSourceMode.entries.forEach { mode ->
                val isSelected = mode == selectedMode
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectLightSourceMode(mode.id) }
                        .testTag("light_source_mode_${mode.id}"),
                    color = if (isSelected) accent.primary else CockpitCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isSelected) accent.primary else CockpitOutline)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.titleAr,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) ObsidianBlack else textColors.primary
                        )
                    }
                }
            }
        }

        Text(
            text = selectedMode.subtitleAr,
            style = MaterialTheme.typography.labelSmall,
            color = textColors.secondary
        )

        // Experimental OBD2 BCM sync switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "مزامنة الإشارات والأنوار عبر OBD2 (تجريبي)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = textColors.heading
                )
                Text(
                    text = "فحص خفيف لوحدة BCM (740→748 و 726→72E) دون تعطيل سرعة 010D",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
            }
            Switch(
                checked = settings.obdTurnSignalSyncEnabled,
                onCheckedChange = onToggleObdTurnSignalSync,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBlack,
                    checkedTrackColor = accent.primary
                ),
                modifier = Modifier.testTag("obd_turn_signal_sync_switch")
            )
        }

        // On-demand BCM Raw Hex diagnostic button
        Button(
            onClick = onDiagnoseBcmLights,
            enabled = obdSnapshot.isConnected && !isScanningBcm,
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
                .testTag("obd_diagnose_bcm_button")
        ) {
            if (isScanningBcm) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = accent.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "جاري فحص وحدة الهيكل BCM (740 / 726)...",
                    fontWeight = FontWeight.Bold
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "فحص أنوار وإشارات BCM",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "فحص أنوار وإشارات BCM",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        when (bcmDiagnosticState) {
            BcmDiagnosticUiState.Idle,
            BcmDiagnosticUiState.Scanning -> Unit

            is BcmDiagnosticUiState.Completed -> {
                val hasEntries = bcmDiagnosticState.entries.isNotEmpty()
                Surface(
                    color = if (hasEntries) StatusOptimal.copy(alpha = 0.12f) else StatusCaution.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (hasEntries) StatusOptimal.copy(alpha = 0.7f) else StatusCaution.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obd_bcm_result_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = bcmDiagnosticState.summaryAr,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = textColors.primary
                        )
                        bcmDiagnosticState.entries.forEach { entry ->
                            Surface(
                                color = CockpitCardElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CockpitOutline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${entry.header}→${entry.rxFilter} | PID ${entry.pid}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = textColors.secondary
                                    )
                                    Text(
                                        text = entry.rawHex,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = accent.primary
                                    )
                                    if (entry.parsedHeadlightsOn != null || entry.parsedTurnSignal != null) {
                                        val lightLabel = when (entry.parsedHeadlightsOn) {
                                            true -> "أنوار: مضيئة"
                                            false -> "أنوار: مطفأة"
                                            null -> ""
                                        }
                                        val turnLabel = when (entry.parsedTurnSignal) {
                                            TurnSignalState.LEFT -> "إشارة: يسار"
                                            TurnSignalState.RIGHT -> "إشارة: يمين"
                                            TurnSignalState.HAZARD -> "إشارة: فلشر"
                                            TurnSignalState.NONE -> "إشارة: لا يوجد"
                                            null -> ""
                                        }
                                        Text(
                                            text = listOf(lightLabel, turnLabel).filter { it.isNotBlank() }.joinToString("  •  "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusOptimal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            is BcmDiagnosticUiState.Error -> {
                Surface(
                    color = StatusCritical.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bcmDiagnosticState.messageAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCritical,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Canbus broadcast listener toggle for standalone Android head units
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "استقبال بث كانبس الشاشات المستقلة (FYT / TS10 / MTC)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = textColors.heading
                )
                Text(
                    text = "يلتقط إشارات الانعطاف والأنوار من الكانبس مع أمان تلقائي بعد 2.5 ثانية",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
            }
            Switch(
                checked = settings.canbusListenerEnabled,
                onCheckedChange = onToggleCanbusListener,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBlack,
                    checkedTrackColor = accent.primary
                ),
                modifier = Modifier.testTag("canbus_listener_switch")
            )
        }
    }
}
