package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.telemetry.ActiveRoadHazardAlert
import com.example.data.telemetry.OffRoadNavigationMath
import com.example.data.telemetry.PendingQuickHazardCapture
import com.example.data.telemetry.RoadHazardPoint
import com.example.data.telemetry.RoadHazardRadarMath
import com.example.data.telemetry.RoadHazardType
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

private fun hazardAccentColor(type: RoadHazardType): Color = when (type) {
    RoadHazardType.SPEED_BUMP -> StatusCaution
    RoadHazardType.POTHOLE_UNPAVED -> Color(0xFFFB923C)
    RoadHazardType.SPEED_CAMERA -> StatusCritical
    RoadHazardType.ROAD_DANGER -> Color(0xFFEAB308)
}

private fun hazardIcon(type: RoadHazardType): ImageVector = when (type) {
    RoadHazardType.SPEED_BUMP -> Icons.Rounded.Terrain
    RoadHazardType.POTHOLE_UNPAVED -> Icons.Rounded.ReportProblem
    RoadHazardType.SPEED_CAMERA -> Icons.Rounded.PhotoCamera
    RoadHazardType.ROAD_DANGER -> Icons.Rounded.WarningAmber
}

private fun formatHazardDistanceAr(distanceMeters: Double): String {
    if (!distanceMeters.isFinite()) return "—"
    return if (distanceMeters >= 1000.0) {
        String.format(java.util.Locale.US, "%.1f كم", distanceMeters / 1000.0)
    } else {
        "${distanceMeters.roundToInt()} م"
    }
}

/**
 * Compact driving-safe floating pill on the Home screen:
 * - Primary tap: 1-tap instant capture of current GPS hazard (with Smart Back-Offset).
 * - Secondary badge tap: Opens the Road Hazards Manager dialog.
 */
@Composable
fun RoadHazardQuickActionBar(
    savedCount: Int,
    radarEnabled: Boolean,
    hasGpsLock: Boolean,
    onQuickCaptureHazard: () -> Unit,
    onOpenManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = CockpitSurface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.3.dp,
                    if (hasGpsLock) StatusCaution.copy(alpha = 0.82f) else TextSecondary.copy(alpha = 0.45f)
                ),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onQuickCaptureHazard)
                    .testTag("road_hazard_quick_save_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(StatusCaution.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddLocationAlt,
                            contentDescription = "حفظ مطب أو حفرة أو رادار بضغطة واحدة",
                            tint = StatusCaution,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "حفظ تنبيه",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1
                    )
                }
            }

            Surface(
                color = CockpitSurface.copy(alpha = 0.86f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.2.dp,
                    if (radarEnabled) StatusOptimal.copy(alpha = 0.55f) else TextSecondary.copy(alpha = 0.35f)
                ),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenManager)
                    .testTag("road_hazard_open_manager_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (radarEnabled) StatusOptimal else TextSecondary)
                    )
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "إدارة نقاط التحذير الشخصية",
                        tint = if (radarEnabled) StatusCaution else TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$savedCount",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

/**
 * 6-second driving-safe quick selector shown right after a 1-tap capture so the driver can
 * pick Speed Bump / Pothole / Speed Camera / Hazard (or ignore it and keep eyes on the road).
 */
@Composable
fun RoadHazardQuickTypeBar(
    capture: PendingQuickHazardCapture?,
    onSelectType: (String, RoadHazardType) -> Unit,
    onSelectCameraSpeedLimit: (String, Int) -> Unit,
    onToggleBidirectional: (String) -> Unit,
    onUndoCapture: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = capture != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        val active = capture ?: return@AnimatedVisibility
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                color = CockpitCardElevated.copy(alpha = 0.96f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, StatusCaution.copy(alpha = 0.78f)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .testTag("road_hazard_quick_type_bar")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GpsFixed,
                                contentDescription = null,
                                tint = StatusOptimal,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (active.appliedBackOffsetMeters > 0) {
                                    "تم الحفظ ✓ (تراجع ذكي ${active.appliedBackOffsetMeters}م للخلف)"
                                } else {
                                    "تم حفظ النقطة ✓ — اختر النوع:"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                color = StatusCritical.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onUndoCapture(active.hazardId) }
                                    .testTag("road_hazard_undo_capture_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                                        contentDescription = "تراجع عن الحفظ",
                                        tint = StatusCritical,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "تراجع",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = StatusCritical
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("road_hazard_quick_type_dismiss")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إغلاق",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoadHazardType.entries.forEach { type ->
                            val selected = active.type == type
                            val accent = hazardAccentColor(type)
                            Surface(
                                color = if (selected) accent.copy(alpha = 0.24f) else CockpitSurface.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.8.dp else 1.dp,
                                    color = if (selected) accent else TextSecondary.copy(alpha = 0.30f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectType(active.hazardId, type) }
                                    .testTag("road_hazard_type_${type.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = hazardIcon(type),
                                        contentDescription = type.labelAr,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = type.labelAr,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = if (active.bidirectional) StatusOptimal.copy(alpha = 0.20f) else CockpitSurface.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active.bidirectional) StatusOptimal else TextSecondary.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleBidirectional(active.hazardId) }
                                .testTag("road_hazard_quick_bidirectional_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                                    contentDescription = "تبديل الاتجاه",
                                    tint = if (active.bidirectional) StatusOptimal else TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (active.bidirectional) "كلا الاتجاهين" else "اتجاه السير فقط",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                        }

                        if (active.type == RoadHazardType.SPEED_CAMERA) {
                            listOf(70, 80, 90, 100, 120).forEach { speed ->
                                val isPicked = active.speedLimitKmh == speed
                                Surface(
                                    color = if (isPicked) StatusCritical.copy(alpha = 0.26f) else CockpitSurface.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (isPicked) StatusCritical else TextSecondary.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectCameraSpeedLimit(active.hazardId, speed) }
                                        .testTag("road_hazard_camera_speed_$speed")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "حد $speed",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (isPicked) StatusCritical else TextPrimary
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
}

/**
 * High-contrast live approaching HUD banner showing hazard type, live countdown meters,
 * proximity progress bar, and 1-tap "Removed / Fixed" delete button.
 */
@Composable
fun RoadHazardApproachingBanner(
    alert: ActiveRoadHazardAlert?,
    onDeleteFixedHazard: (String) -> Unit,
    onDismissPass: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = alert != null,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier
    ) {
        val active = alert ?: return@AnimatedVisibility
        val accent = if (active.isOverCameraLimit) StatusCritical else hazardAccentColor(active.hazard.type)
        val progress = (1f - (active.distanceMeters.toFloat() / active.warningRadiusMeters.coerceAtLeast(1).toFloat()))
            .coerceIn(0.08f, 1f)

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                color = ObsidianBlack.copy(alpha = 0.94f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(2.dp, accent),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .testTag("road_hazard_approaching_banner")
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    accent.copy(alpha = 0.22f),
                                    CockpitCardElevated.copy(alpha = 0.94f)
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.24f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = hazardIcon(active.hazard.type),
                                contentDescription = active.hazard.type.labelAr,
                                tint = accent,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = active.hazard.type.shortTitleAr,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                active.hazard.speedLimitKmh?.let { limit ->
                                    Surface(
                                        color = StatusCritical.copy(alpha = 0.24f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, StatusCritical)
                                    ) {
                                        Text(
                                            text = "$limit كم/س",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = StatusCritical,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (active.hazard.streetHintAr.isNotBlank() || active.hazard.labelAr != active.hazard.type.labelAr) {
                                Text(
                                    text = active.hazard.streetHintAr.ifBlank { active.hazard.labelAr },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Live Countdown Distance Pill
                        Surface(
                            color = accent.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, accent)
                        ) {
                            Text(
                                text = "${active.distanceMeters} م",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 22.sp
                                ),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        // 1-tap Delete ("Fixed / Removed")
                        IconButton(
                            onClick = { onDeleteFixedHazard(active.hazard.id) },
                            modifier = Modifier.testTag("road_hazard_banner_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "حذف النقطة إذا تم إصلاحها",
                                tint = TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = { onDismissPass(active.hazard.id) },
                            modifier = Modifier.testTag("road_hazard_banner_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "تجاهل التنبيه",
                                tint = TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        color = accent,
                        trackColor = TextSecondary.copy(alpha = 0.22f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

/**
 * Full offline management dialog for personal Road Hazard points:
 * toggles, nearest-first list, Google Maps peek, direction toggle, delete, and shareable export/import.
 */
@Composable
fun RoadHazardsManagerDialog(
    hazards: List<RoadHazardPoint>,
    currentLat: Double?,
    currentLon: Double?,
    radarEnabled: Boolean,
    voiceEnabled: Boolean,
    backOffsetEnabled: Boolean,
    onToggleRadarEnabled: (Boolean) -> Unit,
    onToggleVoiceEnabled: (Boolean) -> Unit,
    onToggleBackOffsetEnabled: (Boolean) -> Unit,
    onQuickCaptureNow: () -> Unit,
    onToggleHazardBidirectional: (String) -> Unit,
    onDeleteHazard: (String) -> Unit,
    onImportHazardsJson: (String) -> Int,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showImportBox by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    val sortedHazards = remember(hazards, currentLat, currentLon) {
        if (currentLat != null && currentLon != null) {
            hazards.sortedBy {
                OffRoadNavigationMath.haversineDistanceMeters(currentLat, currentLon, it.latitude, it.longitude)
            }
        } else {
            hazards.sortedByDescending { it.savedAtMillis }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                color = CockpitCardElevated,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.5.dp, StatusCaution.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 720.dp)
                    .heightIn(max = 620.dp)
                    .testTag("road_hazards_manager_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(StatusCaution.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = StatusCaution,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "نقاط التحذير الشخصية على الطريق (${hazards.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "رادار GPS محلي بدون إنترنت للمطبات والحفر والرادارات",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("road_hazards_manager_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق",
                                tint = TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Radar toggles row
                    Surface(
                        color = CockpitSurface.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, TextSecondary.copy(alpha = 0.22f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("تفعيل رادار التنبيه التلقائي", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Switch(
                                    checked = radarEnabled,
                                    onCheckedChange = onToggleRadarEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = StatusOptimal),
                                    modifier = Modifier.testTag("road_hazard_radar_enabled_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("التنبيه الصوتي العربي (مع خفض صوت الإذاعة)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Switch(
                                    checked = voiceEnabled,
                                    onCheckedChange = onToggleVoiceEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = StatusOptimal),
                                    modifier = Modifier.testTag("road_hazard_voice_enabled_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("التراجع الذكي عند الحفظ أثناء القيادة", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                    Text("يسحب النقطة 25–40م للخلف لتسجيل مكان المطب الذي عبرته للتو", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Switch(
                                    checked = backOffsetEnabled,
                                    onCheckedChange = onToggleBackOffsetEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = StatusCaution),
                                    modifier = Modifier.testTag("road_hazard_back_offset_switch")
                                )
                            }
                        }
                    }

                    // Action row: Save now / Export / Import
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onQuickCaptureNow()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusCaution,
                                contentColor = ObsidianBlack
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 48.dp)
                                .testTag("road_hazard_manager_capture_now")
                        ) {
                            Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حفظ موقعي الآن", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                if (hazards.isEmpty()) {
                                    Toast.makeText(context, "لا توجد نقاط محفوظة للتصدير بعد", Toast.LENGTH_SHORT).show()
                                } else {
                                    val packJson = RoadHazardRadarMath.buildShareablePackJson(hazards)
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("road_hazards_pack", packJson))
                                    Toast.makeText(context, "تم نسخ حزمة ${hazards.size} نقطة للمشاركة ✓", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("road_hazard_export_pack_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("نسخ للمشاركة", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { showImportBox = !showImportBox },
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp)
                                .testTag("road_hazard_toggle_import_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("استيراد", maxLines = 1)
                        }
                    }

                    AnimatedVisibility(visible = showImportBox) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = importText,
                                onValueChange = { importText = it },
                                placeholder = { Text("الصق نص حزمة النقاط هنا…", color = TextSecondary) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("road_hazard_import_input")
                            )
                            Button(
                                onClick = {
                                    val added = onImportHazardsJson(importText)
                                    if (added > 0) {
                                        Toast.makeText(context, "تمت إضافة $added نقطة بنجاح ✓", Toast.LENGTH_SHORT).show()
                                        importText = ""
                                        showImportBox = false
                                    } else {
                                        Toast.makeText(context, "لم يتم العثور على نقاط جديدة صالحة", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("road_hazard_confirm_import_button")
                            ) {
                                Text("إضافة")
                            }
                        }
                    }

                    // Hazards list or empty state
                    if (sortedHazards.isEmpty()) {
                        Surface(
                            color = CockpitSurface.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddLocationAlt,
                                    contentDescription = null,
                                    tint = StatusCaution,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "لا توجد نقاط تحذير محفوظة بعد",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "اضغط زر «حفظ تنبيه» من الشاشة الرئيسية أثناء مرورك بأي مطب قوي أو حفرة أو رادار، وسيُنبّهك التطبيق تلقائياً قبل الوصول له في كل مشوار.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(sortedHazards, key = { it.id }) { item ->
                                val accent = hazardAccentColor(item.type)
                                val dist = if (currentLat != null && currentLon != null) {
                                    OffRoadNavigationMath.haversineDistanceMeters(
                                        currentLat,
                                        currentLon,
                                        item.latitude,
                                        item.longitude
                                    )
                                } else {
                                    Double.NaN
                                }
                                Surface(
                                    color = CockpitSurface.copy(alpha = 0.80f),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.20f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = hazardIcon(item.type),
                                                contentDescription = item.type.labelAr,
                                                tint = accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = item.labelAr,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                item.speedLimitKmh?.let { limit ->
                                                    Text(
                                                        text = "• حد $limit",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = StatusCritical
                                                    )
                                                }
                                            }
                                            val subtitle = buildString {
                                                if (item.streetHintAr.isNotBlank()) {
                                                    append(item.streetHintAr)
                                                    append(" • ")
                                                }
                                                append("البعد: ")
                                                append(formatHazardDistanceAr(dist))
                                            }
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        // Toggle One-Way vs Both-Ways
                                        Surface(
                                            color = if (item.bidirectional) StatusOptimal.copy(alpha = 0.18f) else CockpitCardElevated,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (item.bidirectional) StatusOptimal.copy(alpha = 0.6f) else TextSecondary.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onToggleHazardBidirectional(item.id) }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (item.bidirectional) "اتجاهين" else "اتجاه واحد",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = TextPrimary
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                val uri = Uri.parse(
                                                    "geo:${item.latitude},${item.longitude}?q=${item.latitude},${item.longitude}(${Uri.encode(item.labelAr)})"
                                                )
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }.onFailure {
                                                    Toast.makeText(context, "تعذر فتح تطبيق الخرائط", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Map,
                                                contentDescription = "عرض الموقع على الخريطة",
                                                tint = StatusOptimal,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { onDeleteHazard(item.id) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "حذف نقطة التحذير",
                                                tint = StatusCritical,
                                                modifier = Modifier.size(20.dp)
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
    }
}
