package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.telemetry.FuelGuardStatus
import com.example.data.telemetry.HavalH9TerrainAdvisor
import com.example.data.telemetry.HavalTerrainId
import com.example.data.telemetry.OffRoadCoordinateParser
import com.example.data.telemetry.OffRoadFuelGuardReport
import com.example.data.telemetry.OffRoadFuelInputMode
import com.example.data.telemetry.OffRoadNavigationMath
import com.example.data.telemetry.OffRoadSosFormatter
import com.example.data.telemetry.OffRoadSosSituation
import com.example.data.telemetry.OffRoadWaypoint
import com.example.data.telemetry.OfflineQrEncoder
import com.example.data.telemetry.SandFuelMultiplier
import com.example.data.telemetry.VehicleTelemetryState
import com.example.data.telemetry.formatCoordinatesCompact
import java.util.Locale
import kotlin.math.roundToInt

// =====================================================================
// Feature 1: Haval H9 2022 4x4 Terrain & Diff-Lock Advisor Tab
// =====================================================================

@Composable
fun OffRoadTerrainAdvisorTabContent(
    selectedTerrain: HavalTerrainId,
    isWide: Boolean,
    palette: OffRoadPalette,
    onSelectTerrain: (HavalTerrainId) -> Unit
) {
    val advice = remember(selectedTerrain) { HavalH9TerrainAdvisor.adviceFor(selectedTerrain) }
    val isRecovery = selectedTerrain == HavalTerrainId.STUCK_RECOVERY

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offroad_terrain_advisor_panel"),
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, if (isRecovery) palette.danger.copy(alpha = 0.7f) else palette.border)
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "مرشد الدبل لهافال H9",
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "مرشد الدبل والدفلوك — هافال H9 2022",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary
                    )
                }
                Surface(
                    color = if (isRecovery) palette.danger.copy(alpha = 0.22f) else palette.accentSoft,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = advice.terrain.badgeAr,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isRecovery) palette.danger else palette.accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // 6 Terrain Selector Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HavalTerrainId.entries.forEach { item ->
                    val selected = item == selectedTerrain
                    val chipColor = if (item == HavalTerrainId.STUCK_RECOVERY) palette.danger else palette.accent
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTerrain(item) }
                            .testTag("offroad_terrain_chip_${item.id}"),
                        color = if (selected) chipColor else palette.surfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, if (selected) chipColor else palette.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (item == HavalTerrainId.STUCK_RECOVERY) Icons.Rounded.Warning else Icons.Rounded.Terrain,
                                contentDescription = item.titleAr,
                                tint = if (selected) Color(0xFF0A0D12) else chipColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = item.titleAr,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) Color(0xFF0A0D12) else palette.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Key H9 Settings Grid (Drive Mode, ESP, Diff-Lock, Tire PSI, ZF Gearbox, Max Speed)
            val cards = listOf(
                Triple("وضع فرّار التضاريس", advice.driveModeAr, Icons.Rounded.DirectionsCar),
                Triple("مانع الانزلاق (ESP)", advice.espSettingAr, Icons.Rounded.Shield),
                Triple("الدفلوك (الخلفي / الأمامي)", advice.diffLockAr, Icons.Rounded.Settings),
                Triple("ضغط الإطارات الموصى", advice.tirePsiAr, Icons.Rounded.TireRepair),
                Triple("توجيه قير ZF (8 سرعات)", advice.gearboxTipAr, Icons.Rounded.Tune),
                Triple("السرعة الآمنة", advice.maxSpeedAr, Icons.Rounded.Speed)
            )

            if (isWide) {
                cards.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (title, body, icon) ->
                            TerrainSpecTile(
                                titleAr = title,
                                bodyAr = body,
                                icon = icon,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                cards.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (title, body, icon) ->
                            TerrainSpecTile(
                                titleAr = title,
                                bodyAr = body,
                                icon = icon,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Tactical Field Steps
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.surfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isRecovery) "خطوات فك التغريز الآمن بالترتيب:" else "خطوات القيادة الميدانية المثالية:",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.accent
                    )
                    advice.stepsAr.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            // Critical H9 Safety Caution Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.caution.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.caution)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = "تنبيه هام", tint = palette.caution, modifier = Modifier.size(18.dp))
                    Text(
                        text = advice.warningAr,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun TerrainSpecTile(
    titleAr: String,
    bodyAr: String,
    icon: ImageVector,
    palette: OffRoadPalette,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(icon, contentDescription = titleAr, tint = palette.accent, modifier = Modifier.size(15.dp))
                Text(
                    text = titleAr,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = bodyAr,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
        }
    }
}

// =====================================================================
// Feature 2: Quick Coordinate / Google Maps URL Import Card
// =====================================================================

@Composable
fun OffRoadQuickCoordinateImportCard(
    palette: OffRoadPalette,
    onAddCoordinateTarget: (labelAr: String, lat: Double, lon: Double) -> Unit
) {
    val context = LocalContext.current
    var labelInput by remember { mutableStateOf("") }
    var coordInput by remember { mutableStateOf("") }
    var parseErrorAr by remember { mutableStateOf<String?>(null) }

    val parsedPreview = remember(coordInput) {
        if (coordInput.isBlank()) null else OffRoadCoordinateParser.parse(coordInput)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedLabelColor = palette.accent,
        unfocusedLabelColor = palette.textSecondary,
        cursorColor = palette.accent
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offroad_quick_coordinate_import_card"),
        color = palette.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, palette.accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.AddLocationAlt, contentDescription = "إضافة إحداثية خويّك", tint = palette.accent, modifier = Modifier.size(20.dp))
                Text(
                    text = "توجيه لإحداثية خويّك أو رابط خرائط جوجل (أوفلاين)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.textPrimary
                )
            }
            Text(
                text = "الصق رابط Google Maps أو إحداثيات (مثل 24.7136, 46.6753 أو DMS) وسيقفل عليها سهم البوصلة الكبيرة تلقائياً.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it.take(36) },
                    label = { Text("الاسم (اختياري)") },
                    placeholder = { Text("مخيم أبو سطام / خويّي") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("offroad_coord_label_input")
                )
                OutlinedTextField(
                    value = coordInput,
                    onValueChange = {
                        coordInput = it
                        parseErrorAr = null
                    },
                    label = { Text("الإحداثية أو الرابط") },
                    placeholder = { Text("24.7136, 46.6753 أو رابط خرائط") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("offroad_coord_value_input")
                )
            }

            if (parsedPreview != null) {
                Surface(
                    color = palette.safe.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.safe.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "تم التعرف (${parsedPreview.sourceFormatAr}): ${formatCoordinatesCompact(parsedPreview.latitude, parsedPreview.longitude)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.safe,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else if (parseErrorAr != null) {
                Text(
                    text = parseErrorAr.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.danger
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
                            if (clipText.isNotEmpty()) {
                                coordInput = clipText
                                parseErrorAr = null
                            } else {
                                Toast.makeText(context, "الحافظة فارغة حالياً", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .testTag("offroad_coord_paste_button"),
                    color = palette.surfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "لصق من الحافظة", tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("لصق من الحافظة", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val parsed = OffRoadCoordinateParser.parse(coordInput)
                            if (parsed != null) {
                                val finalLabel = labelInput.trim().ifBlank { "إحداثية خويّك" }
                                onAddCoordinateTarget(finalLabel, parsed.latitude, parsed.longitude)
                                coordInput = ""
                                labelInput = ""
                                parseErrorAr = null
                                Toast.makeText(context, "تم قفل البوصلة على «$finalLabel» ✓", Toast.LENGTH_SHORT).show()
                            } else {
                                parseErrorAr = "صيغة غير مفهومة — الصق إحداثية (مثل 24.7136, 46.6753) أو رابط خرائط جوجل يحتوي أرقام الإحداثيات."
                            }
                        }
                        .testTag("offroad_coord_lock_button"),
                    color = palette.accent,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = "تثبيت وتوجيه البوصلة", tint = Color(0xFF0A0D12), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("توجيه البوصلة للهدف", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color(0xFF0A0D12))
                    }
                }
            }
        }
    }
}

// =====================================================================
// Feature 3: Offline QR Code & Emergency SOS / Recovery Dialog
// =====================================================================

@Composable
fun OffRoadQrShareDialog(
    telemetry: VehicleTelemetryState,
    activeWaypoint: OffRoadWaypoint?,
    vehicleNameAr: String,
    palette: OffRoadPalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var shareActiveWaypoint by remember(activeWaypoint?.id) {
        mutableStateOf(telemetry.latitude == null && activeWaypoint != null)
    }
    var selectedSituation by remember { mutableStateOf(OffRoadSosSituation.SHARE_LOCATION) }

    val targetLat = if (shareActiveWaypoint && activeWaypoint != null) activeWaypoint.latitude else telemetry.latitude
    val targetLon = if (shareActiveWaypoint && activeWaypoint != null) activeWaypoint.longitude else telemetry.longitude
    val locationTitle = if (shareActiveWaypoint && activeWaypoint != null) activeWaypoint.labelAr else "موقعي الحالي (GPS)"

    val qrUrl = remember(targetLat, targetLon) {
        if (targetLat != null && targetLon != null) {
            OffRoadSosFormatter.buildGoogleMapsUrl(targetLat, targetLon)
        } else null
    }
    val qrMatrix = remember(qrUrl) {
        qrUrl?.let { OfflineQrEncoder.encode(it) }
    }
    val nearestCampSummary = remember(activeWaypoint, telemetry.latitude, telemetry.longitude, shareActiveWaypoint) {
        if (!shareActiveWaypoint && activeWaypoint != null && telemetry.latitude != null && telemetry.longitude != null) {
            val dist = OffRoadNavigationMath.haversineDistanceMeters(
                telemetry.latitude, telemetry.longitude, activeWaypoint.latitude, activeWaypoint.longitude
            )
            "${activeWaypoint.labelAr} (${OffRoadNavigationMath.formatOfflineDistanceAr(dist)})"
        } else null
    }
    val shareMessage = remember(vehicleNameAr, locationTitle, targetLat, targetLon, telemetry.altitudeMeters, selectedSituation, nearestCampSummary) {
        if (targetLat != null && targetLon != null) {
            OffRoadSosFormatter.buildShareMessageAr(
                vehicleName = vehicleNameAr,
                locationTitleAr = locationTitle,
                lat = targetLat,
                lon = targetLon,
                altitudeMeters = if (shareActiveWaypoint) null else telemetry.altitudeMeters,
                situation = selectedSituation,
                nearestCampSummaryAr = nearestCampSummary
            )
        } else ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 760.dp)
                    .testTag("offroad_qr_sos_dialog"),
                color = palette.bgBottom,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, if (selectedSituation.isEmergency) palette.danger else palette.accent)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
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
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = "رمز QR ومشاركة الطوارئ",
                                tint = if (selectedSituation.isEmergency) palette.danger else palette.accent,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "مشاركة الموقع بالباركود QR ورسالة الفزعة (أوفلاين)",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "امسح الرمز بكاميرا أي جوال لأخذ الموقع فوراً بدون إنترنت",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("offroad_qr_dialog_close")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = palette.textPrimary)
                        }
                    }

                    // Source Toggle: My Current GPS vs Active Saved Waypoint
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { shareActiveWaypoint = false }
                                .testTag("offroad_qr_source_gps"),
                            color = if (!shareActiveWaypoint) palette.accent else palette.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (!shareActiveWaypoint) palette.accent else palette.border)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                                Text(
                                    text = "موقعي الحالي (GPS)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (!shareActiveWaypoint) Color(0xFF0A0D12) else palette.textPrimary
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = activeWaypoint != null) { shareActiveWaypoint = true }
                                .testTag("offroad_qr_source_waypoint"),
                            color = if (shareActiveWaypoint && activeWaypoint != null) palette.waypoint else palette.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (shareActiveWaypoint && activeWaypoint != null) palette.waypoint else palette.border)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                                Text(
                                    text = activeWaypoint?.let { "الهدف: ${it.labelAr}" } ?: "لا يوجد هدف محفوظ",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (shareActiveWaypoint && activeWaypoint != null) Color(0xFF0A0D12) else palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Emergency Situation Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OffRoadSosSituation.entries.forEach { sit ->
                            val selected = sit == selectedSituation
                            val color = if (sit.isEmergency) palette.danger else palette.safe
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedSituation = sit }
                                    .testTag("offroad_sos_situation_${sit.id}"),
                                color = if (selected) color else palette.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) color else palette.border)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(
                                        text = sit.labelAr,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) Color(0xFF0A0D12) else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    // QR Canvas + Message Summary
                    if (qrMatrix != null && targetLat != null && targetLon != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // High-contrast white QR Card with 4-module quiet zone for instant camera scan
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(2.dp, palette.accent)
                            ) {
                                OfflineQrCodeCanvas(
                                    matrix = qrMatrix,
                                    sizeDp = 188.dp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = palette.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, palette.border)
                                ) {
                                    Text(
                                        text = shareMessage,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textPrimary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                clipboard?.setPrimaryClip(ClipData.newPlainText("Off-Road SOS", shareMessage))
                                                Toast.makeText(context, "تم نسخ رسالة الموقع والفزعة ✓", Toast.LENGTH_SHORT).show()
                                            }
                                            .testTag("offroad_qr_copy_message_button"),
                                        color = palette.surfaceElevated,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, palette.accent)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ الرسالة", tint = palette.accent, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("نسخ الرسالة", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                                        }
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, shareMessage)
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                runCatching {
                                                    context.startActivity(Intent.createChooser(sendIntent, "مشاركة موقع البر / فزعة"))
                                                }.onFailure {
                                                    Toast.makeText(context, "استخدم زر النسخ لمشاركة الإحداثيات", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .testTag("offroad_qr_share_intent_button"),
                                        color = if (selectedSituation.isEmergency) palette.danger else palette.accent,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = "إرسال واتساب أو SMS", tint = Color(0xFF0A0D12), modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("إرسال واتساب/SMS", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color(0xFF0A0D12))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = palette.caution.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.caution)
                        ) {
                            Text(
                                text = "بانتظار إشارة GPS لتوليد باركود QR الخاص بموقعك — يمكنك اختيار هدف محفوظ بالأعلى إذا كان متوفراً.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineQrCodeCanvas(
    matrix: com.example.data.telemetry.OfflineQrMatrix,
    sizeDp: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val quietModules = 4
        val totalModules = matrix.size + quietModules * 2
        val modulePx = size.minDimension / totalModules.toFloat()
        val offsetX = (size.width - modulePx * totalModules) / 2f
        val offsetY = (size.height - modulePx * totalModules) / 2f

        drawRect(color = Color.White, size = size)

        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.isDark(x, y)) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(
                            x = offsetX + (x + quietModules) * modulePx,
                            y = offsetY + (y + quietModules) * modulePx
                        ),
                        size = Size(modulePx + 0.4f, modulePx + 0.4f)
                    )
                }
            }
        }
    }
}

// =====================================================================
// Feature 5: Point-of-No-Return Desert Fuel Guard Tab & Top Alert
// =====================================================================

@Composable
fun OffRoadFuelTurnBackBanner(
    report: OffRoadFuelGuardReport,
    palette: OffRoadPalette,
    onOpenFuelTab: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenFuelTab)
            .testTag("offroad_fuel_turnback_banner"),
        color = palette.danger.copy(alpha = 0.22f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, palette.danger)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.LocalGasStation, contentDescription = "تحذير وقود العودة", tint = palette.danger, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = report.status.titleAr,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "المدى بالرمل ≈ ${report.estimatedSandRangeKm.roundToInt()} كم • العودة المطلوبة ${report.requiredForSafeReturnKm.roundToInt()} كم (شامل الاحتياط)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            Surface(
                color = palette.danger,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "التفاصيل",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF0A0D12),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun OffRoadFuelGuardTabContent(
    report: OffRoadFuelGuardReport,
    isObdLiveFuel: Boolean,
    selectedInputMode: OffRoadFuelInputMode,
    selectedMultiplier: SandFuelMultiplier,
    autoDecrementEnabled: Boolean,
    hasGpsLock: Boolean,
    palette: OffRoadPalette,
    onChangeInputMode: (OffRoadFuelInputMode) -> Unit,
    onSetDashboardRangeKm: (Float) -> Unit,
    onAdjustDashboardRangeKm: (Float) -> Unit,
    onSetRemainingLiters: (Float) -> Unit,
    onAdjustRemainingLiters: (Float) -> Unit,
    onToggleAutoDecrement: (Boolean) -> Unit,
    onChangeFuelPercent: (Int) -> Unit,
    onChangeTankLiters: (Int) -> Unit,
    onChangeMultiplier: (SandFuelMultiplier) -> Unit
) {
    val context = LocalContext.current
    val statusColor = when (report.status) {
        FuelGuardStatus.SAFE -> palette.safe
        FuelGuardStatus.APPROACHING_LIMIT -> palette.caution
        FuelGuardStatus.TURN_BACK_NOW -> palette.danger
    }
    val progressRatio = if (report.estimatedSandRangeKm > 0f) {
        (report.requiredForSafeReturnKm / report.estimatedSandRangeKm).coerceIn(0f, 1f)
    } else 1f

    val isDashboardMode = !isObdLiveFuel && selectedInputMode == OffRoadFuelInputMode.DASHBOARD_RANGE_KM
    val isLitersMode = !isObdLiveFuel && selectedInputMode == OffRoadFuelInputMode.REMAINING_LITERS
    var dashboardInputText by remember(report.dashboardRangeInitialKm) {
        mutableStateOf(report.dashboardRangeRemainingKm.roundToInt().toString())
    }
    var litersInputText by remember(report.remainingLitersInitial) {
        mutableStateOf(report.remainingLiters.roundToInt().toString())
    }

    fun applyTypedDashboardRange() {
        val normalized = normalizeArabicAndPersianDigits(dashboardInputText).trim()
        val parsed = normalized.toFloatOrNull()
        if (parsed != null && parsed in 0f..1500f) {
            onSetDashboardRangeKm(parsed)
            Toast.makeText(
                context,
                "تم اعتماد مدى الطبلون (${parsed.roundToInt()} كم) ← بالرمل ≈ ${(parsed / selectedMultiplier.factor).roundToInt()} كم ✓",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(context, "أدخل رقم الكيلومترات من الطبلون (مثلاً 420)", Toast.LENGTH_SHORT).show()
        }
    }

    fun applyTypedLiters() {
        val normalized = normalizeArabicAndPersianDigits(litersInputText).trim().replace(',', '.')
        val parsed = normalized.toFloatOrNull()
        if (parsed != null && parsed in 0f..250f) {
            onSetRemainingLiters(parsed)
            val sandKm = ((parsed / report.sandConsumptionLPer100Km) * 100f).roundToInt()
            Toast.makeText(
                context,
                "تم اعتماد الوقود (${String.format(Locale.US, "%.1f", parsed)} لتر) ← بالرمل ≈ $sandKm كم ✓",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(context, "أدخل عدد اللترات المتبقية (مثلاً 50 أو 80)", Toast.LENGTH_SHORT).show()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offroad_fuel_guard_panel"),
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.3.dp, statusColor.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Verdict Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = statusColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, statusColor)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.LocalGasStation, contentDescription = "حالة الوقود", tint = statusColor, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = report.status.titleAr,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = statusColor
                        )
                        Text(
                            text = report.adviceAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            // Key Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FuelMetricTile(
                    labelAr = "المدى بالرمل الآن",
                    valueAr = "${report.estimatedSandRangeKm.roundToInt()} كم",
                    subAr = when {
                        isDashboardMode -> "طبلون ${report.dashboardRangeRemainingKm.roundToInt()} كم • ≈ ${String.format(Locale.US, "%.0f", report.remainingLiters)} لتر"
                        isLitersMode -> "${String.format(Locale.US, "%.1f", report.remainingLiters)} لتر متبقي"
                        else -> "${String.format(Locale.US, "%.1f", report.remainingLiters)} لتر متبقي"
                    },
                    color = palette.accent,
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                FuelMetricTile(
                    labelAr = "مسافة العودة الآمنة",
                    valueAr = "${report.requiredForSafeReturnKm.roundToInt()} كم",
                    subAr = "${report.returnReferenceLabelAr} + احتياط",
                    color = statusColor,
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                FuelMetricTile(
                    labelAr = "هامش التعمّق الإضافي",
                    valueAr = "${report.extraOutboundMarginKm.roundToInt()} كم",
                    subAr = "ذهاب وعودة بأمان",
                    color = if (report.extraOutboundMarginKm <= 10f) palette.danger else palette.safe,
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
            }

            // Visual Point-of-No-Return Consumption Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "استهلاك العودة من الوقود المتبقي (${(progressRatio * 100f).roundToInt()}%)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textSecondary
                    )
                    Text(
                        text = if (isDashboardMode) {
                            "معامل الرمل ÷ ${selectedMultiplier.factor} (خصم تلقائي)"
                        } else {
                            "صرفية الرمل ≈ ${String.format(Locale.US, "%.1f", report.sandConsumptionLPer100Km)} لتر/100كم"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.surfaceElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressRatio)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(statusColor)
                    )
                }
            }

            // Sand Multiplier Selector (x1.5 / x1.8 / x2.2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SandFuelMultiplier.entries.forEach { mult ->
                    val selected = mult == selectedMultiplier
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onChangeMultiplier(mult) }
                            .testTag("offroad_fuel_mult_${mult.id}"),
                        color = if (selected) palette.accent else palette.surfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                            Text(
                                text = mult.labelAr,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) Color(0xFF0A0D12) else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Fuel Source Selector (Dashboard Range km vs Tank % — or Live OBD badge)
            if (isObdLiveFuel) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.safe.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.safe.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = "قراءة OBD مباشرة", tint = palette.safe, modifier = Modifier.size(20.dp))
                        Text(
                            text = "البنزين (OBD مباشر من كمبيوتر السيارة): ${report.fuelPercent}% • تانكي ${report.tankLiters} لتر",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OffRoadFuelInputMode.entries.forEach { mode ->
                        val active = mode == selectedInputMode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onChangeInputMode(mode) }
                                .testTag("offroad_fuel_mode_${mode.id}"),
                            color = if (active) palette.accentSoft else palette.surfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (active) palette.accent else palette.border)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = mode.labelAr,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (active) palette.accent else palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (isDashboardMode) {
                // Direct Dashboard Range (km) Entry + Quick Adjusters + GPS Auto-Decrement
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.surfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "أدخل كم كيلو يمشيك البنزين حسب الطبلون:",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "المتبقي: ${report.dashboardRangeRemainingKm.roundToInt()} كم",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = palette.accent
                            )
                        }

                        // Numeric Input + Apply + Full-Tank Refuel Reset
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = dashboardInputText,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it in '٠'..'٩' || it in '۰'..'۹' }.take(4)
                                    dashboardInputText = filtered
                                },
                                singleLine = true,
                                label = { Text("مدى الطبلون (كم)", style = MaterialTheme.typography.labelSmall) },
                                placeholder = { Text("مثلاً 420") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { applyTypedDashboardRange() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = palette.border,
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    focusedLabelColor = palette.accent,
                                    unfocusedLabelColor = palette.textSecondary,
                                    cursorColor = palette.accent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("offroad_dashboard_range_input")
                            )

                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { applyTypedDashboardRange() }
                                    .testTag("offroad_dashboard_range_apply_btn"),
                                color = palette.accent,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = "تطبيق مدى الطبلون", tint = Color(0xFF0A0D12), modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "تطبيق",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color(0xFF0A0D12)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val fullKm = 600f
                                        dashboardInputText = fullKm.roundToInt().toString()
                                        onSetDashboardRangeKm(fullKm)
                                        Toast.makeText(context, "تم تصفير العداد على تانكي فُل (600 كم) ✓", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("offroad_dashboard_range_refuel_btn"),
                                color = palette.safe.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, palette.safe.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "تعبئة بنزين فُل", tint = palette.safe, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "فُل 600",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = palette.safe
                                    )
                                }
                            }
                        }

                        // Quick +/- km Steppers & Common Dashboard Presets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(-50f, -20f, +20f, +50f).forEach { delta ->
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onAdjustDashboardRangeKm(delta)
                                            val updated = (report.dashboardRangeRemainingKm + delta).coerceIn(0f, 1500f)
                                            dashboardInputText = updated.roundToInt().toString()
                                        }
                                        .testTag("offroad_dash_step_${delta.roundToInt()}"),
                                    color = palette.accentSoft,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f))
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(
                                            text = if (delta > 0f) "+${delta.roundToInt()} كم" else "${delta.roundToInt()} كم",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = palette.accent
                                        )
                                    }
                                }
                            }

                            listOf(250f, 400f, 500f).forEach { presetKm ->
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            dashboardInputText = presetKm.roundToInt().toString()
                                            onSetDashboardRangeKm(presetKm)
                                        }
                                        .testTag("offroad_dash_preset_${presetKm.roundToInt()}"),
                                    color = palette.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, palette.border)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "${presetKm.roundToInt()} كم",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        // GPS Auto-Decrement Status & Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleAutoDecrement(!autoDecrementEnabled) }
                                    .testTag("offroad_fuel_auto_decrement_toggle"),
                                color = if (autoDecrementEnabled) palette.safe.copy(alpha = 0.16f) else palette.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (autoDecrementEnabled) palette.safe else palette.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GpsFixed,
                                        contentDescription = "الخصم التلقائي بـ GPS",
                                        tint = if (autoDecrementEnabled) palette.safe else palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (autoDecrementEnabled) "خصم GPS تلقائي: شغّال" else "خصم GPS تلقائي: متوقف",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (autoDecrementEnabled) palette.safe else palette.textSecondary
                                    )
                                }
                            }

                            Text(
                                text = when {
                                    !autoDecrementEnabled -> "المدى ثابت حتى تعدّله يدوياً"
                                    report.gpsDrivenSinceResetKm >= 0.1f ->
                                        "قطعت ${String.format(Locale.US, "%.1f", report.gpsDrivenSinceResetKm)} كم منذ الإدخال (من أصل ${report.dashboardRangeInitialKm.roundToInt()} كم)"
                                    hasGpsLock -> "جاهز — سينقص المدى تلقائياً بمجرد تحرك السيارة"
                                    else -> "بانتظار إشارة GPS للخصم التلقائي أثناء القيادة"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else if (isLitersMode) {
                // Direct Remaining Liters Entry + Quick Adjusters + GPS Auto-Decrement
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.surfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "أدخل كم لتر بنزين متوفر (التانكي / الجراكل):",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "المتبقي: ${String.format(Locale.US, "%.1f", report.remainingLiters)} لتر",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = palette.accent
                            )
                        }

                        // Numeric Liters Input + Apply + Full Tank (80L H9) Reset
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = litersInputText,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it in '٠'..'٩' || it in '۰'..'۹' || it == '.' || it == ',' }.take(5)
                                    litersInputText = filtered
                                },
                                singleLine = true,
                                label = { Text("الوقود المتبقي (لتر)", style = MaterialTheme.typography.labelSmall) },
                                placeholder = { Text("مثلاً 60") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { applyTypedLiters() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = palette.border,
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    focusedLabelColor = palette.accent,
                                    unfocusedLabelColor = palette.textSecondary,
                                    cursorColor = palette.accent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("offroad_liters_range_input")
                            )

                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { applyTypedLiters() }
                                    .testTag("offroad_liters_range_apply_btn"),
                                color = palette.accent,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = "تطبيق اللترات المتبقية", tint = Color(0xFF0A0D12), modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "تطبيق",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color(0xFF0A0D12)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val fullLiters = report.tankLiters.toFloat()
                                        litersInputText = fullLiters.roundToInt().toString()
                                        onSetRemainingLiters(fullLiters)
                                        Toast.makeText(context, "تم تصفير العداد على تانكي فُل (${fullLiters.roundToInt()} لتر) ✓", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("offroad_liters_refuel_btn"),
                                color = palette.safe.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, palette.safe.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "تعبئة تانكي فُل باللتر", tint = palette.safe, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "فُل ${report.tankLiters}ل",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = palette.safe
                                    )
                                }
                            }
                        }

                        // Quick +/- Liters Steppers & Common Presets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(-10f, -5f, +5f, +10f).forEach { delta ->
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onAdjustRemainingLiters(delta)
                                            val updated = (report.remainingLiters + delta).coerceIn(0f, 250f)
                                            litersInputText = updated.roundToInt().toString()
                                        }
                                        .testTag("offroad_liters_step_${delta.roundToInt()}"),
                                    color = palette.accentSoft,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f))
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(
                                            text = if (delta > 0f) "+${delta.roundToInt()} لتر" else "${delta.roundToInt()} لتر",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = palette.accent
                                        )
                                    }
                                }
                            }

                            listOf(20f, 40f, 60f, 80f).forEach { presetL ->
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            litersInputText = presetL.roundToInt().toString()
                                            onSetRemainingLiters(presetL)
                                        }
                                        .testTag("offroad_liters_preset_${presetL.roundToInt()}"),
                                    color = palette.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, palette.border)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "${presetL.roundToInt()} لتر",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        // GPS Auto-Decrement Status & Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleAutoDecrement(!autoDecrementEnabled) }
                                    .testTag("offroad_liters_auto_decrement_toggle"),
                                color = if (autoDecrementEnabled) palette.safe.copy(alpha = 0.16f) else palette.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (autoDecrementEnabled) palette.safe else palette.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GpsFixed,
                                        contentDescription = "الخصم التلقائي باللتر عبر GPS",
                                        tint = if (autoDecrementEnabled) palette.safe else palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (autoDecrementEnabled) "خصم GPS تلقائي: شغّال" else "خصم GPS تلقائي: متوقف",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (autoDecrementEnabled) palette.safe else palette.textSecondary
                                    )
                                }
                            }

                            Text(
                                text = when {
                                    !autoDecrementEnabled -> "اللترات ثابتة حتى تعدّلها يدوياً"
                                    report.gpsDrivenSinceResetKm >= 0.1f ->
                                        "قطعت ${String.format(Locale.US, "%.1f", report.gpsDrivenSinceResetKm)} كم منذ الإدخال (من أصل ${String.format(Locale.US, "%.0f", report.remainingLitersInitial)} لتر)"
                                    hasGpsLock -> "جاهز — سينقص عدد اللترات تلقائياً بمجرد تحرك السيارة"
                                    else -> "بانتظار إشارة GPS للخصم التلقائي أثناء القيادة"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                // Tank % Control (Manual Quick Adjuster when not live OBD) & Tank Size
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isObdLiveFuel) {
                        Surface(
                            color = palette.surfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "نسبة البنزين: ${report.fuelPercent}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary
                                )
                                listOf(-10, -5, +5, +10).forEach { delta ->
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onChangeFuelPercent((report.fuelPercent + delta).coerceIn(5, 100)) }
                                            .testTag("offroad_fuel_step_$delta"),
                                        color = palette.accentSoft,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f))
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                            Text(
                                                text = if (delta > 0) "+$delta%" else "$delta%",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = palette.accent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tank Capacity Quick Selector (Haval H9 80L default)
                    listOf(80 to "تانكي H9 (80ل)", 70 to "70 لتر", 138 to "تانكيين (138ل)").forEach { (liters, label) ->
                        val active = report.tankLiters == liters
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onChangeTankLiters(liters) }
                                .testTag("offroad_tank_size_$liters"),
                            color = if (active) palette.accentSoft else palette.surfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (active) palette.accent else palette.border)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) palette.accent else palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun normalizeArabicAndPersianDigits(input: String): String = buildString(input.length) {
    input.forEach { ch ->
        when (ch) {
            in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
            in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
            else -> append(ch)
        }
    }
}

@Composable
private fun FuelMetricTile(
    labelAr: String,
    valueAr: String,
    subAr: String,
    color: Color,
    palette: OffRoadPalette,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(labelAr, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(valueAr, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = color)
            Text(subAr, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
