package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.advisor.DocumentExpiryStatus
import com.example.data.advisor.VehicleDocumentSummary
import com.example.data.advisor.VehicleDocumentType
import com.example.data.advisor.VehicleDocumentsEvaluator
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VehicleDocumentsCard(
    istimaraExpiryIso: String,
    insuranceExpiryIso: String,
    fahasExpiryIso: String,
    onSaveDocumentDate: (VehicleDocumentType, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val summaries = remember(istimaraExpiryIso, insuranceExpiryIso, fahasExpiryIso) {
        VehicleDocumentsEvaluator.evaluateAll(
            istimaraIso = istimaraExpiryIso,
            insuranceIso = insuranceExpiryIso,
            fahasIso = fahasExpiryIso
        )
    }

    var editingDoc by remember { mutableStateOf<VehicleDocumentSummary?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vehicle_documents_card"),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0E1624).copy(alpha = 0.86f),
        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Badge,
                    contentDescription = "وثائق السيارة الرسمية",
                    tint = accent.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "وثائق السيارة الرسمية (تذكير تلقائي قبل 30 يوماً)",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اضغط على أي وثيقة لتسجيل أو تحديث تاريخ انتهائها",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                summaries.forEach { summary ->
                    val statusColor = when (summary.status) {
                        DocumentExpiryStatus.EXPIRED -> StatusCritical
                        DocumentExpiryStatus.URGENT_30_DAYS -> StatusCaution
                        DocumentExpiryStatus.OK -> StatusOptimal
                        DocumentExpiryStatus.UNSET -> Color(0xFF94A3B8)
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .clickable { editingDoc = summary }
                            .testTag("vehicle_doc_${summary.type.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF131E31),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when (summary.status) {
                                        DocumentExpiryStatus.EXPIRED, DocumentExpiryStatus.URGENT_30_DAYS -> Icons.Default.Warning
                                        DocumentExpiryStatus.OK -> Icons.Default.CheckCircle
                                        DocumentExpiryStatus.UNSET -> Icons.Default.CalendarMonth
                                    },
                                    contentDescription = summary.type.titleAr,
                                    tint = statusColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = summary.type.titleAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = summary.subtitleAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (summary.expiryIsoDate.isNotBlank()) {
                                Text(
                                    text = summary.expiryIsoDate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingDoc?.let { target ->
        VehicleDocumentDateEditorDialog(
            doc = target,
            onSave = { newIso ->
                onSaveDocumentDate(target.type, newIso)
                editingDoc = null
            },
            onDismiss = { editingDoc = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleDocumentDateEditorDialog(
    doc: VehicleDocumentSummary,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    var isoText by remember(doc.type) { mutableStateOf(doc.expiryIsoDate) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun addMonthsFromToday(months: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, months)
        return VehicleDocumentsEvaluator.formatIsoDateFromYmd(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1624),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Text(
                text = "تاريخ انتهاء ${doc.type.titleAr}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "أدخل التاريخ بصيغة YYYY-MM-DD (ميلادي) أو اختر مدة سريعة من اليوم:",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8)
                )
                OutlinedTextField(
                    value = isoText,
                    onValueChange = {
                        isoText = it.trim().take(10)
                        errorMsg = null
                    },
                    placeholder = { Text("مثال: 2027-06-15", color = Color(0xFF64748B)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vehicle_doc_date_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = accent.primary,
                        unfocusedBorderColor = Color(0xFF334155)
                    )
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "+6 أشهر" to 6,
                        "+1 سنة" to 12,
                        "+3 سنوات" to 36
                    ).forEach { (label, months) ->
                        OutlinedButton(
                            onClick = {
                                isoText = addMonthsFromToday(months)
                                errorMsg = null
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(label, color = accent.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                errorMsg?.let { err ->
                    Text(err, color = StatusCritical, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = isoText.trim()
                    if (trimmed.isEmpty()) {
                        onSave("")
                    } else if (VehicleDocumentsEvaluator.parseIsoDateToEpochDay(trimmed) == null) {
                        errorMsg = "صيغة التاريخ غير صحيحة — استخدم YYYY-MM-DD مثل 2027-06-15"
                    } else {
                        onSave(trimmed)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("vehicle_doc_save_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.primary,
                    contentColor = Color(0xFF0A0F18)
                )
            ) {
                Text("حفظ التاريخ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (doc.expiryIsoDate.isNotBlank()) {
                    TextButton(
                        onClick = { onSave("") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("مسح", color = StatusCritical)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء", color = Color(0xFF94A3B8))
                }
            }
        }
    )
}
