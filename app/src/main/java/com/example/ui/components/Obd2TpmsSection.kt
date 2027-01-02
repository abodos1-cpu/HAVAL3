package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.telemetry.ObdLiveSnapshot
import com.example.data.telemetry.TpmsDiscoveryUiState
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ObdTpmsDiagnosticSection(
    obdSnapshot: ObdLiveSnapshot,
    tpmsDiscoveryState: TpmsDiscoveryUiState,
    onDiscoverAndBindTpms: (Int) -> Unit,
    onSelectNextTpmsCandidate: () -> Unit,
    onClearBoundTpms: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val clipboardManager = LocalClipboardManager.current

    var referencePsi by rememberSaveable { mutableIntStateOf(34) }
    val isScanning = tpmsDiscoveryState is TpmsDiscoveryUiState.Scanning
    val boundState = tpmsDiscoveryState as? TpmsDiscoveryUiState.Bound
    val activeProfile = boundState?.activeCandidate?.profile ?: obdSnapshot.boundTpmsProfile
    val displayedReading = obdSnapshot.tpmsReading ?: boundState?.activeCandidate?.reading
    val effectiveRawLog = when (tpmsDiscoveryState) {
        is TpmsDiscoveryUiState.Bound -> tpmsDiscoveryState.rawLog
        is TpmsDiscoveryUiState.NotFound -> tpmsDiscoveryState.rawLog
        else -> obdSnapshot.tpmsDiscoveryLog
    }
    var copiedRawLog by remember(effectiveRawLog) { mutableStateOf(false) }

    Surface(
        color = CockpitCardElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (activeProfile != null) StatusOptimal.copy(alpha = 0.55f) else CockpitOutline
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("obd_tpms_diagnostic_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = "حساسات ضغط الكفرات",
                        tint = if (activeProfile != null) StatusOptimal else accent.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "فحص وربط حساسات الكفرات (TPMS)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = textColors.heading
                    )
                }

                Surface(
                    color = if (activeProfile != null) {
                        StatusOptimal.copy(alpha = 0.16f)
                    } else {
                        CockpitCard
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (activeProfile != null) StatusOptimal.copy(alpha = 0.65f) else CockpitOutline
                    )
                ) {
                    Text(
                        text = if (activeProfile != null) {
                            "مربوط • ${activeProfile.txHeader}→${activeProfile.rxHeader}"
                        } else {
                            "غير مربوط"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (activeProfile != null) StatusOptimal else textColors.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "فحص يدوي ذكي متعدد الماركات (هافال، تويوتا، نيسان، هيونداي/كيا، فورد، GM) — لا يعمل تلقائياً عند الاتصال للحفاظ على استقرار قطعة OBD2.",
                style = MaterialTheme.typography.bodySmall,
                color = textColors.secondary
            )

            // Reference PSI Stepper (20..50 PSI, default 34, 48.dp touch targets)
            Surface(
                color = CockpitCard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CockpitOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ضغط الكفرات التقريبي (PSI)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = textColors.primary
                        )
                        Text(
                            text = "يُستخدم لمطابقة المعادلة الصحيحة للكفرات الأربع بدقة",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColors.secondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (referencePsi > 20) referencePsi-- },
                            enabled = !isScanning && referencePsi > 20,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f)),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("obd_tpms_ref_psi_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "تقليل الضغط التقريبي",
                                tint = accent.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Text(
                            text = "$referencePsi",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = textColors.heading,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .width(40.dp)
                                .testTag("obd_tpms_ref_psi_value")
                        )

                        OutlinedButton(
                            onClick = { if (referencePsi < 50) referencePsi++ },
                            enabled = !isScanning && referencePsi < 50,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f)),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("obd_tpms_ref_psi_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "زيادة الضغط التقريبي",
                                tint = accent.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Primary manual scan & auto-bind button
            Button(
                onClick = { onDiscoverAndBindTpms(referencePsi) },
                enabled = obdSnapshot.isConnected && !isScanning,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.primary,
                    contentColor = ObsidianBlack,
                    disabledContainerColor = CockpitOutline.copy(alpha = 0.45f),
                    disabledContentColor = textColors.secondary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("obd_tpms_scan_bind_button")
            ) {
                if (isScanning) {
                    CircularProgressIndicator(
                        color = ObsidianBlack,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "جاري الفحص والربط التلقائي...",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "فحص وربط حساسات الكفرات تلقائياً",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
            }

            // Live Progress Display
            if (tpmsDiscoveryState is TpmsDiscoveryUiState.Scanning) {
                val prog = tpmsDiscoveryState.progress
                val fraction = if (prog.totalProbes > 0) {
                    (prog.completedProbes.toFloat() / prog.totalProbes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Surface(
                    color = accent.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obd_tpms_progress_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = prog.statusAr.ifBlank { "جاري فحص وحدات TPMS..." },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = textColors.heading
                        )
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = accent.primary,
                            trackColor = CockpitOutline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                    }
                }
            }

            // Bound / Matched Result Card (persists across reconnects & restarts)
            if (!isScanning && activeProfile != null) {
                Surface(
                    color = StatusOptimal.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obd_tpms_bound_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "تم الربط",
                                tint = StatusOptimal,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "تم ربط الكفرات الأربع تلقائياً!",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = StatusOptimal
                            )
                        }

                        val formulaLabel = activeProfile.formula?.labelAr ?: activeProfile.scaleFormulaId
                        val sessionNote = if (activeProfile.requiresSession1003) " • جلسة 1003" else ""
                        val patternNote = if (activeProfile.isPerWheelMultiDid) " • 4 عناوين" else ""
                        Text(
                            text = "ECU: ${activeProfile.txHeader}→${activeProfile.rxHeader} • PID: ${activeProfile.pid}$patternNote • $formulaLabel$sessionNote",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = textColors.secondary
                        )

                        // 4 Live Wheel PSI Tiles
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TpmsWheelPsiTile(
                                label = "أمامي يسار",
                                psi = displayedReading?.flPsi,
                                modifier = Modifier.weight(1f)
                            )
                            TpmsWheelPsiTile(
                                label = "أمامي يمين",
                                psi = displayedReading?.frPsi,
                                modifier = Modifier.weight(1f)
                            )
                            TpmsWheelPsiTile(
                                label = "خلفي يسار",
                                psi = displayedReading?.rlPsi,
                                modifier = Modifier.weight(1f)
                            )
                            TpmsWheelPsiTile(
                                label = "خلفي يمين",
                                psi = displayedReading?.rrPsi,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (boundState != null && boundState.candidates.size > 1) {
                                OutlinedButton(
                                    onClick = onSelectNextTpmsCandidate,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("obd_tpms_next_candidate_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = "تجربة مرشح آخر",
                                        tint = accent.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "تجربة مرشح آخر (${boundState.activeIndex + 1}/${boundState.candidates.size})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = accent.primary
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onClearBoundTpms,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StatusCaution.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("obd_tpms_unbind_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "إلغاء الربط",
                                    tint = StatusCaution,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "إلغاء الربط / إعادة الفحص",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = StatusCaution
                                )
                            }

                            if (effectiveRawLog.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(effectiveRawLog))
                                        copiedRawLog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CockpitOutline),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("obd_tpms_copy_raw_log_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "نسخ السجل الخام",
                                        tint = textColors.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (copiedRawLog) "تم نسخ السجل بالكامل" else "نسخ السجل الخام بالكامل",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = textColors.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // NotFound feedback + raw log copy
            if (tpmsDiscoveryState is TpmsDiscoveryUiState.NotFound) {
                Surface(
                    color = StatusCaution.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusCaution.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obd_tpms_not_found_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tpmsDiscoveryState.messageAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.primary
                        )
                        if (tpmsDiscoveryState.rawLog.isNotBlank()) {
                            Text(
                                text = tpmsDiscoveryState.rawLog,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = textColors.secondary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(tpmsDiscoveryState.rawLog))
                                    copiedRawLog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("obd_tpms_copy_raw_log_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "نسخ السجل الخام",
                                    tint = accent.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (copiedRawLog) "تم نسخ السجل بالكامل" else "نسخ السجل الخام بالكامل",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent.primary
                                )
                            }
                        }
                    }
                }
            }

            // Error feedback
            if (tpmsDiscoveryState is TpmsDiscoveryUiState.Error) {
                Surface(
                    color = StatusCritical.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obd_tpms_error_card")
                ) {
                    Text(
                        text = tpmsDiscoveryState.messageAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCritical,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TpmsWheelPsiTile(
    label: String,
    psi: Int?,
    modifier: Modifier = Modifier
) {
    val textColors = LocalCockpitTextColors.current
    Surface(
        color = CockpitCard,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (psi != null) StatusOptimal.copy(alpha = 0.45f) else CockpitOutline
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = textColors.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (psi != null) "$psi" else "--",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (psi != null) StatusOptimal else textColors.secondary
            )
            Text(
                text = "PSI",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = textColors.secondary
            )
        }
    }
}
