package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.telemetry.DtcSeverity
import com.example.data.telemetry.ObdDtcAiExplainUiState
import com.example.data.telemetry.ObdDtcCatalog
import com.example.data.telemetry.ObdDtcClearUiState
import com.example.data.telemetry.ObdDtcEntry
import com.example.data.telemetry.ObdDtcScanUiState
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObdDtcScannerDialog(
    isObdConnected: Boolean,
    obdStatusLabelAr: String,
    scanState: ObdDtcScanUiState,
    clearState: ObdDtcClearUiState,
    aiExplainState: ObdDtcAiExplainUiState,
    onScanNow: () -> Unit,
    onClearCodes: () -> Unit,
    onExplainWithAi: (code: String, isPending: Boolean) -> Unit,
    onClearAiExplanation: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    var manualCodeInput by remember { mutableStateOf("") }
    var manualLookupEntry by remember { mutableStateOf<ObdDtcEntry?>(null) }
    var manualLookupError by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 920.dp)
                .padding(vertical = 12.dp)
                .testTag("obd_dtc_scanner_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF0A101B),
            border = BorderStroke(1.2.dp, accent.primary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF121C2E),
                                Color(0xFF090E18)
                            )
                        )
                    )
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(accent.primary.copy(alpha = 0.16f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = "فحص أعطال OBD2",
                                tint = accent.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "فحص أعطال كمبيوتر السيارة (OBD2 DTC)",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isObdConnected) "متصل مباشرة • $obdStatusLabelAr" else "وضع البحث المحلي متاح دائماً • $obdStatusLabelAr",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isObdConnected) StatusOptimal else StatusCaution
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("obd_dtc_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = Color(0xFFCBD5E1)
                        )
                    }
                }

                // Primary Scan & Clear Actions
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onScanNow,
                        enabled = scanState !is ObdDtcScanUiState.Scanning,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("obd_dtc_scan_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.primary,
                            contentColor = Color(0xFF0A0F18)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (scanState is ObdDtcScanUiState.Scanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF0A0F18)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("جاري الفحص...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("فحص الأكواد الآن (Mode 03/07)", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        enabled = isObdConnected && clearState !is ObdDtcClearUiState.Clearing,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("obd_dtc_clear_button"),
                        border = BorderStroke(
                            1.dp,
                            if (isObdConnected) StatusCritical.copy(alpha = 0.7f) else Color(0xFF334155)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isObdConnected) Color(0xFFFCA5A5) else Color(0xFF64748B)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("مسح الأعطال وإطفاء اللمبة (Mode 04)", fontWeight = FontWeight.SemiBold)
                    }
                }

                // Clear status banner
                when (clearState) {
                    is ObdDtcClearUiState.Clearing -> {
                        DtcStatusBanner(
                            text = "جاري إرسال أمر مسح الأعطال إلى كمبيوتر السيارة...",
                            tint = StatusCaution
                        )
                    }
                    is ObdDtcClearUiState.Success -> {
                        DtcStatusBanner(text = clearState.messageAr, tint = StatusOptimal)
                    }
                    is ObdDtcClearUiState.Error -> {
                        DtcStatusBanner(text = clearState.messageAr, tint = StatusCritical)
                    }
                    ObdDtcClearUiState.Idle -> Unit
                }

                // Live Scan Results Section
                when (scanState) {
                    is ObdDtcScanUiState.Idle -> Unit
                    is ObdDtcScanUiState.Scanning -> {
                        DtcStatusBanner(
                            text = "يتم قراءة الأكواد المسجلة والمعلقة من كمبيوتر المحرك...",
                            tint = accent.primary
                        )
                    }
                    is ObdDtcScanUiState.Error -> {
                        DtcStatusBanner(text = scanState.messageAr, tint = StatusCaution)
                    }
                    is ObdDtcScanUiState.Success -> {
                        val allCodes = scanState.allCodes
                        if (allCodes.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = StatusOptimal.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "سليم",
                                        tint = StatusOptimal,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "لا توجد أعطال مسجلة في كمبيوتر السيارة",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "تم فحص الأكواد الحالية (Mode 03) والمعلقة (Mode 07) بنجاح.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFCBD5E1)
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "الأكواد المكتشفة (${allCodes.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = accent.primary,
                                fontWeight = FontWeight.Bold
                            )
                            allCodes.forEach { entry ->
                                DtcEntryCard(
                                    entry = entry,
                                    accentColor = accent.primary,
                                    onExplainWithAi = { onExplainWithAi(entry.code, entry.isPending) }
                                )
                            }
                        }
                    }
                }

                // Manual Code Lookup (Always Available Offline + AI)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF111A2B),
                    border = BorderStroke(1.dp, Color(0xFF24324A))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "بحث فوري عن أي كود عطل (يعمل حتى بدون قطعة OBD)",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualCodeInput,
                                onValueChange = {
                                    manualCodeInput = it.uppercase().take(6)
                                    manualLookupError = null
                                },
                                placeholder = { Text("مثال: P0420 أو P0300", color = Color(0xFF64748B)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("obd_dtc_manual_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = accent.primary,
                                    unfocusedBorderColor = Color(0xFF334155)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Button(
                                onClick = {
                                    val normalized = ObdDtcCatalog.normalizeDtcCode(manualCodeInput)
                                    if (!ObdDtcCatalog.isValidDtcCode(normalized)) {
                                        manualLookupError = "أدخل كوداً صحيحاً مثل P0420 أو C0035 أو U0100"
                                        manualLookupEntry = null
                                    } else {
                                        manualLookupError = null
                                        manualLookupEntry = ObdDtcCatalog.lookup(normalized)
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("obd_dtc_lookup_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent.primary.copy(alpha = 0.22f),
                                    contentColor = accent.primary
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("فحص الكود", fontWeight = FontWeight.Bold)
                            }
                        }

                        // Quick common DTC chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("P0420", "P0300", "P0171", "P0562", "P0218").forEach { sample ->
                                OutlinedButton(
                                    onClick = {
                                        manualCodeInput = sample
                                        manualLookupError = null
                                        manualLookupEntry = ObdDtcCatalog.lookup(sample)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    border = BorderStroke(1.dp, Color(0xFF334155)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(sample, color = Color(0xFFCBD5E1), fontSize = 13.sp)
                                }
                            }
                        }

                        manualLookupError?.let { err ->
                            Text(err, color = StatusCritical, style = MaterialTheme.typography.bodySmall)
                        }
                        manualLookupEntry?.let { entry ->
                            DtcEntryCard(
                                entry = entry,
                                accentColor = accent.primary,
                                onExplainWithAi = { onExplainWithAi(entry.code, entry.isPending) }
                            )
                        }
                    }
                }

                // Gemini AI Deep Analysis Panel
                when (aiExplainState) {
                    ObdDtcAiExplainUiState.Idle -> Unit
                    ObdDtcAiExplainUiState.Loading -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = accent.primary.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = accent.primary
                                )
                                Text(
                                    text = "جاري تحليل الكود بالمستشار الذكي حسب طراز سيارتك وحرارة المحرك...",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    is ObdDtcAiExplainUiState.Error -> {
                        DtcStatusBanner(text = aiExplainState.messageAr, tint = StatusCaution)
                    }
                    is ObdDtcAiExplainUiState.Success -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("obd_dtc_ai_result_card"),
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF131D30),
                            border = BorderStroke(1.2.dp, accent.primary.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = "تحليل ذكي",
                                            tint = accent.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "تحليل المستشار الذكي لكود ${aiExplainState.code}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = accent.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    TextButton(
                                        onClick = onClearAiExplanation,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("إخفاء", color = Color(0xFF94A3B8))
                                    }
                                }
                                AiSectionBlock("المعنى الفني", aiExplainState.summaryAr)
                                AiSectionBlock("الأسباب الأكثر شيوعاً", aiExplainState.likelyCausesAr)
                                AiSectionBlock("خطوات الفحص العملية", aiExplainState.actionStepsAr)
                                AiSectionBlock("هل القيادة آمنة الآن؟", aiExplainState.safeToDriveAr, highlight = StatusCaution)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = Color(0xFF0E1624),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("تأكيد مسح أكواد الأعطال (Mode 04)", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "سيتم مسح الأكواد المسجلة وإطفاء لمبة المكينة (Check Engine). " +
                        "يُنصح بإجراء المسح والسيارة متوقفة والسويتش على وضع ON فقط. هل تريد المتابعة؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearCodes()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCritical)
                ) {
                    Text("نعم، امسح الأعطال", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء", color = Color(0xFF94A3B8))
                }
            }
        )
    }
}

@Composable
private fun DtcEntryCard(
    entry: ObdDtcEntry,
    accentColor: Color,
    onExplainWithAi: () -> Unit
) {
    val severityColor = when (entry.severity) {
        DtcSeverity.CRITICAL -> StatusCritical
        DtcSeverity.WARNING -> StatusCaution
        DtcSeverity.INFO -> Color(0xFF38BDF8)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0D1524),
        border = BorderStroke(1.dp, severityColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = severityColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, severityColor.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = entry.code,
                            color = severityColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = if (entry.isPending) "معلّق (Pending)" else entry.severity.labelAr,
                        color = severityColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onExplainWithAi,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor.copy(alpha = 0.18f),
                        contentColor = accentColor
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("شرح بالذكاء الاصطناعي", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = entry.titleAr,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = entry.descriptionAr,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFCBD5E1)
            )
            Text(
                text = "التوصية: ${entry.drivingAdviceAr}",
                style = MaterialTheme.typography.bodySmall,
                color = severityColor
            )
        }
    }
}

@Composable
private fun DtcStatusBanner(text: String, tint: Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (tint == StatusOptimal) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(text = text, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AiSectionBlock(title: String, body: String, highlight: Color = Color.White) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFF94A3B8),
            fontWeight = FontWeight.Bold
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = highlight
        )
    }
}
