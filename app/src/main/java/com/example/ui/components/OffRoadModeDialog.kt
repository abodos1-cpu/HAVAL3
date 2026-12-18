package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.telemetry.OffRoadNavigationMath
import com.example.data.telemetry.TiltSafetyLevel
import com.example.data.telemetry.VehicleTelemetryState
import com.example.data.telemetry.compassDirectionAr
import com.example.data.telemetry.formatCoordinatesCompact
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OffRoadModeDialog(
    telemetry: VehicleTelemetryState,
    pitchOffsetDeg: Float,
    rollOffsetDeg: Float,
    campLatitude: Double?,
    campLongitude: Double?,
    campLabelAr: String,
    onCalibrateZero: () -> Unit,
    onResetCalibration: () -> Unit,
    onSaveCampHere: (labelAr: String) -> Boolean,
    onClearCamp: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val calibratedPitch = OffRoadNavigationMath.clampTiltDeg(telemetry.pitchDeg - pitchOffsetDeg)
    val calibratedRoll = OffRoadNavigationMath.clampTiltDeg(telemetry.rollDeg - rollOffsetDeg)
    val pitchSafety = OffRoadNavigationMath.evaluateTiltSafety(calibratedPitch, 0f)
    val rollSafety = OffRoadNavigationMath.evaluateTiltSafety(0f, calibratedRoll)

    var campStatusFeedback by remember { mutableStateOf<String?>(null) }

    val waypointResult = remember(
        telemetry.latitude,
        telemetry.longitude,
        telemetry.compassBearingDeg,
        campLatitude,
        campLongitude
    ) {
        val curLat = telemetry.latitude
        val curLon = telemetry.longitude
        if (curLat != null && curLon != null && campLatitude != null && campLongitude != null) {
            OffRoadNavigationMath.computeWaypointGuidance(
                currentLat = curLat,
                currentLon = curLon,
                currentHeadingDeg = telemetry.compassBearingDeg,
                targetLat = campLatitude,
                targetLon = campLongitude
            )
        } else {
            null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 980.dp)
                .padding(vertical = 12.dp)
                .testTag("offroad_mode_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF0A101B),
            border = BorderStroke(1.2.dp, accent.primary.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF131D2E),
                                Color(0xFF090E17)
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
                                imageVector = Icons.Default.Terrain,
                                contentDescription = "وضع البر والكشتات",
                                tint = accent.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "وضع البر والكشتات (Off-Road 4x4)",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (telemetry.hasInclinometerSensor) {
                                    "حساسات الميلان والبوصلة والارتفاع تعمل مباشرة بدون إنترنت"
                                } else {
                                    "يقرأ الارتفاع والبوصلة وإحداثيات المخيم عبر GPS بدون إنترنت"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("offroad_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = Color(0xFFCBD5E1)
                        )
                    }
                }

                // Dual Pitch & Roll Inclinometer Gauges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InclinometerGaugeCard(
                        modifier = Modifier.weight(1f),
                        titleAr = "الميلان الجانبي (Roll)",
                        angleDeg = calibratedRoll,
                        safety = rollSafety,
                        isSideProfile = false
                    )
                    InclinometerGaugeCard(
                        modifier = Modifier.weight(1f),
                        titleAr = "الميلان الطولي (Pitch)",
                        angleDeg = calibratedPitch,
                        safety = pitchSafety,
                        isSideProfile = true
                    )
                }

                // Calibration buttons
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCalibrateZero,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("offroad_calibrate_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.primary,
                            contentColor = Color(0xFF0A0F18)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تصفير الميزان على أرض مستوية", fontWeight = FontWeight.Bold)
                    }

                    if (abs(pitchOffsetDeg) > 0.1f || abs(rollOffsetDeg) > 0.1f) {
                        OutlinedButton(
                            onClick = onResetCalibration,
                            modifier = Modifier.heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("استعادة الصفر الأصلي", color = Color(0xFFCBD5E1))
                        }
                    }
                }

                // Compass, Altitude & Coordinates Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OffRoadMetricPill(
                        modifier = Modifier.weight(1f),
                        labelAr = "الارتفاع عن البحر",
                        valueText = telemetry.altitudeMeters?.let { "${it.roundToInt()} م" } ?: "بانتظار GPS",
                        accentColor = accent.primary
                    )
                    OffRoadMetricPill(
                        modifier = Modifier.weight(1f),
                        labelAr = "اتجاه البوصلة",
                        valueText = "${telemetry.compassBearingDeg.roundToInt()}° ${compassDirectionAr(telemetry.compassBearingDeg)}",
                        accentColor = accent.primary
                    )
                    OffRoadMetricPill(
                        modifier = Modifier.weight(1.2f),
                        labelAr = "الإحداثيات",
                        valueText = formatCoordinatesCompact(telemetry.latitude, telemetry.longitude),
                        accentColor = Color(0xFF38BDF8)
                    )
                }

                // 100% Offline Camp / Car Waypoint Finder
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF101929),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    imageVector = Icons.Default.Explore,
                                    contentDescription = "العودة للمخيم",
                                    tint = accent.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "تحديد موقع المخيم / السيارة (بدون إنترنت)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (campLatitude != null && campLongitude != null) {
                                            "محفوظ: $campLabelAr (${formatCoordinatesCompact(campLatitude, campLongitude)})"
                                        } else {
                                            "احفظ موقعك الحالي وسيدلك السهم والمسافة إليه حتى بدون شبكة"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                            }
                        }

                        if (waypointResult != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0A1220), RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Live directional pointer arrow
                                Box(
                                    modifier = Modifier.size(76.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.size(72.dp)) {
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val radius = size.minDimension / 2f - 4f
                                        drawCircle(
                                            color = accent.primary.copy(alpha = 0.25f),
                                            radius = radius,
                                            style = Stroke(width = 3f)
                                        )
                                        rotate(degrees = waypointResult.relativeArrowDeg, pivot = Offset(cx, cy)) {
                                            val arrow = Path().apply {
                                                moveTo(cx, cy - radius + 8f)
                                                lineTo(cx + 15f, cy + 12f)
                                                lineTo(cx, cy + 4f)
                                                lineTo(cx - 15f, cy + 12f)
                                                close()
                                            }
                                            drawPath(arrow, color = accent.primary)
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "المسافة إلى $campLabelAr",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = waypointResult.distanceFormattedAr,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = StatusOptimal,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "الاتجاه الجغرافي: ${waypointResult.bearingDeg.roundToInt()}° (${compassDirectionAr(waypointResult.bearingDeg)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val saved = onSaveCampHere("موقع المخيم")
                                    campStatusFeedback = if (saved) {
                                        "تم حفظ موقع المخيم بنجاح!"
                                    } else {
                                        "بانتظار إشارة GPS لحفظ الإحداثيات الحالية."
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("offroad_save_camp_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StatusOptimal,
                                    contentColor = Color(0xFF06120B)
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("حفظ موقعي كمخيم / نقطة عودة", fontWeight = FontWeight.Bold)
                            }

                            if (campLatitude != null && campLongitude != null) {
                                OutlinedButton(
                                    onClick = {
                                        onClearCamp()
                                        campStatusFeedback = "تم مسح الموقع المحفوظ."
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("offroad_clear_camp_button"),
                                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFFCA5A5),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("مسح الموقع المحفوظ", color = Color(0xFFFCA5A5))
                                }
                            }
                        }

                        campStatusFeedback?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = accent.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InclinometerGaugeCard(
    modifier: Modifier,
    titleAr: String,
    angleDeg: Float,
    safety: TiltSafetyLevel,
    isSideProfile: Boolean
) {
    val safetyColor = when (safety) {
        TiltSafetyLevel.SAFE -> StatusOptimal
        TiltSafetyLevel.CAUTION -> StatusCaution
        TiltSafetyLevel.DANGER -> StatusCritical
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF0F1828),
        border = BorderStroke(1.2.dp, safetyColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = titleAr,
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFFCBD5E1),
                fontWeight = FontWeight.Bold
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f + 4f
                val radius = (size.minDimension * 0.44f).coerceAtLeast(36f)

                // Outer dial ring & horizon line
                drawCircle(
                    color = Color(0xFF1E293B),
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 4f)
                )
                drawLine(
                    color = Color(0xFF334155),
                    start = Offset(cx - radius - 8f, cy),
                    end = Offset(cx + radius + 8f, cy),
                    strokeWidth = 2f
                )
                // Safety arc
                drawArc(
                    color = safetyColor.copy(alpha = 0.35f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )

                // Tilted SUV silhouette
                rotate(degrees = angleDeg.coerceIn(-40f, 40f), pivot = Offset(cx, cy)) {
                    if (isSideProfile) {
                        // Side SUV body (Pitch)
                        drawRoundRect(
                            color = safetyColor.copy(alpha = 0.25f),
                            topLeft = Offset(cx - 46f, cy - 16f),
                            size = Size(92f, 22f),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        drawRoundRect(
                            color = safetyColor,
                            topLeft = Offset(cx - 46f, cy - 16f),
                            size = Size(92f, 22f),
                            cornerRadius = CornerRadius(8f, 8f),
                            style = Stroke(width = 3f)
                        )
                        drawRoundRect(
                            color = safetyColor,
                            topLeft = Offset(cx - 26f, cy - 30f),
                            size = Size(50f, 16f),
                            cornerRadius = CornerRadius(6f, 6f),
                            style = Stroke(width = 2.5f)
                        )
                        drawCircle(color = Color.White, radius = 9f, center = Offset(cx - 28f, cy + 10f))
                        drawCircle(color = Color.White, radius = 9f, center = Offset(cx + 28f, cy + 10f))
                    } else {
                        // Rear/Front SUV body (Roll)
                        drawRoundRect(
                            color = safetyColor.copy(alpha = 0.25f),
                            topLeft = Offset(cx - 32f, cy - 22f),
                            size = Size(64f, 30f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        drawRoundRect(
                            color = safetyColor,
                            topLeft = Offset(cx - 32f, cy - 22f),
                            size = Size(64f, 30f),
                            cornerRadius = CornerRadius(10f, 10f),
                            style = Stroke(width = 3f)
                        )
                        drawRoundRect(
                            color = safetyColor,
                            topLeft = Offset(cx - 24f, cy - 34f),
                            size = Size(48f, 14f),
                            cornerRadius = CornerRadius(6f, 6f),
                            style = Stroke(width = 2.5f)
                        )
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(cx - 34f, cy + 6f),
                            size = Size(12f, 12f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(cx + 22f, cy + 6f),
                            size = Size(12f, 12f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${abs(angleDeg).roundToInt()}°",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = safetyColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = safety.labelAr,
                        color = safetyColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OffRoadMetricPill(
    modifier: Modifier,
    labelAr: String,
    valueText: String,
    accentColor: Color
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0F1828),
        border = BorderStroke(1.dp, Color(0xFF223047))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(labelAr, style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
