package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.OilBarrel
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.ServiceHistoryEntity
import com.example.ui.MaintenanceCardModel
import com.example.ui.MaintenanceStatusLevel
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MaintenanceSummaryCard(
    odometerKm: Double,
    cards: List<MaintenanceCardModel>,
    onResetItem: (MaintenanceItemEntity, String) -> Unit,
    onOpenFullMaintenance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    var pendingResetItem by remember { mutableStateOf<MaintenanceCardModel?>(null) }

    Surface(
        modifier = modifier.testTag("maintenance_summary_card"),
        color = CockpitCard,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, CockpitOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        imageVector = Icons.Rounded.Build,
                        contentDescription = "حالة الصيانة",
                        tint = accent.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "صيانة هافال H9",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenFullMaintenance)
                        .testTag("open_full_maintenance_button"),
                    color = accent.primarySoft,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "التفاصيل (${String.format("%,.0f", odometerKm)} كم)",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent.primary
                        )
                    }
                }
            }

            cards.forEach { card ->
                val statusColor = statusColorFor(card.statusLevel, accent.primary)
                Surface(
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CockpitOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    imageVector = iconForMaintenance(card.entity.id),
                                    contentDescription = card.entity.titleAr,
                                    tint = statusColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = card.entity.titleAr,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "مستهلك ${card.consumedPercent}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = statusColor
                                )
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { pendingResetItem = card }
                                        .testTag("quick_reset_${card.entity.id}"),
                                    color = accent.primarySoft,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RestartAlt,
                                            contentDescription = "إعادة تعيين",
                                            tint = accent.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "إعادة تعيين",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent.primary
                                        )
                                    }
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (card.consumedPercent / 100f).coerceIn(0f, 1f) },
                            color = statusColor,
                            trackColor = CockpitOutline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "المقطوع: ${String.format("%,.0f", card.distanceDrivenKm)} كم",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "المتبقي: ${String.format("%,.0f", card.remainingKm)} كم",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    pendingResetItem?.let { item ->
        ConfirmResetDialog(
            item = item.entity,
            odometerKm = odometerKm,
            onDismiss = { pendingResetItem = null },
            onConfirm = {
                onResetItem(item.entity, "إعادة تعيين بعد الصيانة عند ${String.format("%,.0f", odometerKm)} كم")
                pendingResetItem = null
            }
        )
    }
}

@Composable
fun MaintenanceDashboardScreen(
    odometerKm: Double,
    tripKm: Double,
    cards: List<MaintenanceCardModel>,
    history: List<ServiceHistoryEntity>,
    onUpdateOdometer: (Double) -> Unit,
    onAddDemoMileage: (Double) -> Unit,
    onResetTrip: () -> Unit,
    onResetItem: (MaintenanceItemEntity, String) -> Unit,
    onUpdateInterval: (MaintenanceItemEntity, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    var showOdometerDialog by remember { mutableStateOf(false) }
    var editingIntervalItem by remember { mutableStateOf<MaintenanceItemEntity?>(null) }
    var pendingResetItem by remember { mutableStateOf<MaintenanceCardModel?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("maintenance_dashboard_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Mileage Tracking Hero Banner
        Surface(
            color = CockpitCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "نظام تتبع المسافات والصيانة",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "حساب المسافات المقطوعة تلقائياً عبر GPS أو يدوياً",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showOdometerDialog = true }
                            .testTag("edit_odometer_button"),
                        color = accent.primary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(18.dp))
                            Text("تعديل العداد", color = ObsidianBlack, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("عداد المسافات الكلي (ODO)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${String.format("%,.0f", odometerKm)} كم",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accent.primary
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("مسافة الرحلة (TRIP)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${String.format("%.1f", tripKm)} كم",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = ChakraPetchFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = TextPrimary
                                )
                            }
                            TextButton(onClick = onResetTrip) {
                                Text("تصفير", color = accent.primary)
                            }
                        }
                    }
                }

                // Quick mileage test buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onAddDemoMileage(100.0) },
                        border = BorderStroke(1.dp, CockpitOutline),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("+100 كم", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = { onAddDemoMileage(500.0) },
                        border = BorderStroke(1.dp, CockpitOutline),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("+500 كم", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = { onAddDemoMileage(1000.0) },
                        border = BorderStroke(1.dp, CockpitOutline),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("+1,000 كم", color = TextPrimary)
                    }
                }
            }
        }

        // Maintenance Item Cards (Oil, Gearbox, Fuel Filter)
        cards.forEach { card ->
            MaintenanceDetailedCard(
                card = card,
                accentColor = accent.primary,
                onResetClick = { pendingResetItem = card },
                onEditIntervalClick = { editingIntervalItem = card.entity }
            )
        }

        // Service History Log
        Surface(
            color = CockpitCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = accent.primary)
                    Text("سجل الصيانات السابقة", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                if (history.isEmpty()) {
                    Text(
                        text = "لم يتم تسجيل عمليات إعادة تعيين بعد. اضغط «إعادة تعيين» بعد إتمام أي صيانة لتوثيقها هنا.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 220.dp)
                    ) {
                        items(history) { entry ->
                            Surface(
                                color = CockpitCardElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CockpitOutline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(entry.itemTitleAr, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                        Text(entry.notes, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${String.format("%,.0f", entry.odometerKm)} كم",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = accent.primary
                                        )
                                        Text(
                                            text = formatArabicDate(entry.serviceDateMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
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

    pendingResetItem?.let { item ->
        ConfirmResetDialog(
            item = item.entity,
            odometerKm = odometerKm,
            onDismiss = { pendingResetItem = null },
            onConfirm = {
                onResetItem(item.entity, "تمت الصيانة عند ${String.format("%,.0f", odometerKm)} كم")
                pendingResetItem = null
            }
        )
    }

    if (showOdometerDialog) {
        EditNumberDialog(
            titleAr = "تحديث عداد المسافات (كم)",
            initialValue = odometerKm.toInt().toString(),
            onDismiss = { showOdometerDialog = false },
            onSave = { value ->
                value.toDoubleOrNull()?.let { onUpdateOdometer(it) }
                showOdometerDialog = false
            }
        )
    }

    editingIntervalItem?.let { item ->
        EditNumberDialog(
            titleAr = "تعديل دورة صيانة: ${item.titleAr} (كم)",
            initialValue = item.intervalKm.toString(),
            onDismiss = { editingIntervalItem = null },
            onSave = { value ->
                value.toIntOrNull()?.let { onUpdateInterval(item, it) }
                editingIntervalItem = null
            }
        )
    }
}

@Composable
private fun MaintenanceDetailedCard(
    card: MaintenanceCardModel,
    accentColor: Color,
    onResetClick: () -> Unit,
    onEditIntervalClick: () -> Unit
) {
    val statusColor = statusColorFor(card.statusLevel, accentColor)
    val statusIcon = when (card.statusLevel) {
        MaintenanceStatusLevel.OPTIMAL -> Icons.Rounded.CheckCircle
        MaintenanceStatusLevel.WARNING -> Icons.Rounded.Warning
        MaintenanceStatusLevel.CRITICAL -> Icons.Rounded.Warning
    }
    val statusText = when (card.statusLevel) {
        MaintenanceStatusLevel.OPTIMAL -> "حالة ممتازة"
        MaintenanceStatusLevel.WARNING -> "اقترب موعد الصيانة"
        MaintenanceStatusLevel.CRITICAL -> "يجب التغيير فوراً"
    }

    Surface(
        color = CockpitCard,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (card.statusLevel == MaintenanceStatusLevel.CRITICAL) StatusCritical else CockpitOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("maintenance_card_${card.entity.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Circular Percentage Ring
            Box(
                modifier = Modifier.size(90.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 8.dp.toPx()
                    drawArc(
                        color = CockpitOutline,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke)
                    )
                    drawArc(
                        color = statusColor,
                        startAngle = -90f,
                        sweepAngle = (card.consumedPercent / 100f) * 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${card.consumedPercent}%",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = statusColor
                    )
                    Text(
                        text = "استهلاك",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(iconForMaintenance(card.entity.id), contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                    Text(card.entity.titleAr, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(card.entity.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(16.dp))
                    Text(
                        text = "$statusText • متبقي ${card.remainingPercent}% (${String.format("%,.0f", card.remainingKm)} كم)",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }

                Text(
                    text = "المقطوع: ${String.format("%,.0f", card.distanceDrivenKm)} من ${String.format("%,d", card.entity.intervalKm)} كم",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onResetClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = ObsidianBlack
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reset_button_${card.entity.id}")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("إعادة تعيين", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = onEditIntervalClick,
                        border = BorderStroke(1.dp, CockpitOutline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("الدورة", color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmResetDialog(
    item: MaintenanceItemEntity,
    odometerKm: Double,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CockpitCard,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("تأكيد إعادة تعيين الصيانة") },
        text = {
            Text("هل تمت صيانة «${item.titleAr}»؟ سيتم تصفير عداد الاستهلاك عند القراءة الحالية (${String.format("%,.0f", odometerKm)} كم) وحفظ العملية في السجل.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalCockpitAccent.current.primary,
                    contentColor = ObsidianBlack
                )
            ) {
                Text("تأكيد وإعادة تعيين")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun EditNumberDialog(
    titleAr: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var input by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CockpitCard,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text(titleAr) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.all { ch -> ch.isDigit() }) input = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("القيمة بالكيلومتر") }
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(input) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalCockpitAccent.current.primary,
                    contentColor = ObsidianBlack
                )
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = TextSecondary)
            }
        }
    )
}

private fun statusColorFor(level: MaintenanceStatusLevel, accentColor: Color): Color = when (level) {
    MaintenanceStatusLevel.OPTIMAL -> StatusOptimal
    MaintenanceStatusLevel.WARNING -> StatusCaution
    MaintenanceStatusLevel.CRITICAL -> StatusCritical
}

private fun iconForMaintenance(id: String): ImageVector = when (id) {
    "engine_oil" -> Icons.Rounded.OilBarrel
    "gearbox_oil" -> Icons.Rounded.Settings
    "fuel_filter" -> Icons.Rounded.LocalGasStation
    else -> Icons.Rounded.Build
}

private fun formatArabicDate(millis: Long): String {
    val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.US)
    return fmt.format(Date(millis))
}
