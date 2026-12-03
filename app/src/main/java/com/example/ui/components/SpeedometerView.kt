package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.data.telemetry.compassDirectionAr
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SpeedometerCard(
    speedKmh: Int,
    rpm: Int,
    speedLimitKmh: Int,
    odometerKm: Double,
    tripKm: Double,
    compassBearingDeg: Float,
    style: SpeedometerStyle,
    size: SpeedometerSize,
    barColor: Color = LocalCockpitAccent.current.primary,
    onSelectStyle: (SpeedometerStyle) -> Unit,
    onSelectSize: (SpeedometerSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    var showCustomizeControls by remember { mutableStateOf(false) }

    val animatedSpeed by animateFloatAsState(
        targetValue = speedKmh.toFloat().coerceIn(0f, 220f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "speed_anim"
    )
    val animatedRpm by animateFloatAsState(
        targetValue = rpm.toFloat().coerceIn(0f, 7000f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "rpm_anim"
    )
    val widthFraction by animateFloatAsState(
        targetValue = when (size) {
            SpeedometerSize.SMALL -> 0.72f
            SpeedometerSize.MEDIUM -> 0.88f
            SpeedometerSize.LARGE -> 1.0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "speedometer_card_scale"
    )
    val isOverLimit = speedKmh > speedLimitKmh
    val headingText = "${compassDirectionAr(compassBearingDeg)} ${compassBearingDeg.toInt() % 360}°"

    Surface(
        modifier = modifier,
        color = CockpitCard,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverLimit) StatusCritical.copy(alpha = 0.7f) else CockpitOutline
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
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
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = "عداد السرعة",
                        tint = barColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = style.titleAr,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                // Direct interactive speedometer settings icon for changing both Size & Style
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showCustomizeControls = !showCustomizeControls }
                        .testTag("switch_speedometer_button"),
                    color = if (showCustomizeControls) accent.primary else CockpitCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (showCustomizeControls) accent.primary else CockpitOutline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "تخصيص حجم ونوع العداد",
                            tint = if (showCustomizeControls) ObsidianBlack else accent.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "الحجم والنوع",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (showCustomizeControls) ObsidianBlack else TextPrimary
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showCustomizeControls) {
                Surface(
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("حجم العداد:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SpeedometerSize.entries.forEach { sizeOpt ->
                                val active = sizeOpt == size
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectSize(sizeOpt) },
                                    color = if (active) accent.primary else CockpitCard,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                        Text(
                                            text = sizeOpt.labelAr,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) ObsidianBlack else TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Text("نوع العداد:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SpeedometerStyle.entries.forEach { styleOpt ->
                                val active = styleOpt == style
                                val label = when (styleOpt) {
                                    SpeedometerStyle.CLASSIC_ANALOG -> "كلاسيكي"
                                    SpeedometerStyle.DIGITAL_SPORT -> "رقمي"
                                    SpeedometerStyle.MINIMAL_HUD -> "بسيط"
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectStyle(styleOpt) },
                                    color = if (active) accent.primary else CockpitCard,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) ObsidianBlack else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .aspectRatio(1.12f)
                    .testTag("speedometer_canvas"),
                contentAlignment = Alignment.Center
            ) {
                when (style) {
                    SpeedometerStyle.CLASSIC_ANALOG -> ClassicAnalogSpeedometer(
                        speed = animatedSpeed,
                        rpm = animatedRpm,
                        speedLimit = speedLimitKmh,
                        accentColor = barColor,
                        secondaryColor = accent.secondary,
                        isOverLimit = isOverLimit,
                        headingText = headingText
                    )

                    SpeedometerStyle.DIGITAL_SPORT -> DigitalSportSpeedometer(
                        speed = animatedSpeed,
                        rpm = animatedRpm,
                        speedLimit = speedLimitKmh,
                        accentColor = barColor,
                        isOverLimit = isOverLimit,
                        headingText = headingText
                    )

                    SpeedometerStyle.MINIMAL_HUD -> MinimalHudSpeedometer(
                        speed = animatedSpeed,
                        speedLimit = speedLimitKmh,
                        accentColor = barColor,
                        isOverLimit = isOverLimit,
                        headingText = headingText
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricChip(
                    label = "المسافة الكلية (ODO)",
                    value = "${String.format("%,.0f", odometerKm)} كم",
                    accentColor = accent.primary
                )
                MetricChip(
                    label = "الرحلة (TRIP)",
                    value = "${String.format("%.1f", tripKm)} كم",
                    accentColor = accent.secondary
                )
            }
        }
    }
}

@Composable
private fun MetricChip(label: String, value: String, accentColor: Color) {
    Surface(
        color = CockpitCardElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CockpitOutline)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )
        }
    }
}

@Composable
private fun ClassicAnalogSpeedometer(
    speed: Float,
    rpm: Float,
    speedLimit: Int,
    accentColor: Color,
    secondaryColor: Color,
    isOverLimit: Boolean,
    headingText: String
) {
    val activeColor = if (isOverLimit) StatusCritical else accentColor

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = size.minDimension * 0.92f
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(diameter, diameter)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(activeColor.copy(alpha = 0.14f), Color.Transparent),
                    center = center,
                    radius = radius * 1.05f
                ),
                radius = radius * 1.05f,
                center = center
            )

            drawArc(
                color = CockpitOutline,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
            )

            val speedSweep = (speed / 220f) * 270f
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(secondaryColor, activeColor, activeColor),
                    center = center
                ),
                startAngle = 135f,
                sweepAngle = speedSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
            )

            val tickCount = 22
            for (i in 0..tickCount) {
                val angleDeg = 135f + (i.toFloat() / tickCount) * 270f
                val angleRad = angleDeg * (PI / 180.0)
                val isMajor = i % 2 == 0
                val outerR = radius - 18.dp.toPx()
                val innerR = outerR - (if (isMajor) 12.dp.toPx() else 6.dp.toPx())
                val start = Offset(
                    center.x + (cos(angleRad) * innerR).toFloat(),
                    center.y + (sin(angleRad) * innerR).toFloat()
                )
                val end = Offset(
                    center.x + (cos(angleRad) * outerR).toFloat(),
                    center.y + (sin(angleRad) * outerR).toFloat()
                )
                val tickThresholdSpeed = (i.toFloat() / tickCount) * 220f
                drawLine(
                    color = if (tickThresholdSpeed <= speed) activeColor else TextMuted.copy(alpha = 0.6f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            val rpmDiameter = diameter * 0.66f
            val rpmRadius = rpmDiameter / 2f
            val rpmTopLeft = Offset(center.x - rpmRadius, center.y - rpmRadius)
            drawArc(
                color = CockpitOutline.copy(alpha = 0.6f),
                startAngle = 155f,
                sweepAngle = 230f,
                useCenter = false,
                topLeft = rpmTopLeft,
                size = Size(rpmDiameter, rpmDiameter),
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )
            val rpmSweep = ((rpm / 7000f).coerceIn(0f, 1f)) * 230f
            drawArc(
                color = if (rpm > 5200f) StatusCaution else secondaryColor,
                startAngle = 155f,
                sweepAngle = rpmSweep,
                useCenter = false,
                topLeft = rpmTopLeft,
                size = Size(rpmDiameter, rpmDiameter),
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )

            val needleAngleRad = (135f + speedSweep) * (PI / 180.0)
            val needleEnd = Offset(
                center.x + (cos(needleAngleRad) * (radius - 26.dp.toPx())).toFloat(),
                center.y + (sin(needleAngleRad) * (radius - 26.dp.toPx())).toFloat()
            )
            drawLine(
                color = activeColor,
                start = center,
                end = needleEnd,
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = activeColor, radius = 7.dp.toPx(), center = center)
            drawCircle(color = CockpitCard, radius = 3.dp.toPx(), center = center)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 64.dp)
        ) {
            Text(
                text = "${speed.toInt()}",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp),
                color = TextPrimary
            )
            Text(
                text = "كم/س • $headingText • الحد $speedLimit",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOverLimit) StatusCritical else TextSecondary
            )
        }
    }
}

@Composable
private fun DigitalSportSpeedometer(
    speed: Float,
    rpm: Float,
    speedLimit: Int,
    accentColor: Color,
    isOverLimit: Boolean,
    headingText: String
) {
    val activeColor = if (isOverLimit) StatusCritical else accentColor

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = size.minDimension * 0.90f
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(diameter, diameter)

            val totalSegments = 28
            val activeSegments = ((speed / 220f) * totalSegments).toInt().coerceIn(0, totalSegments)
            val startDeg = 135f
            val totalSweep = 270f
            val step = totalSweep / totalSegments

            for (i in 0 until totalSegments) {
                val segColor = when {
                    i >= activeSegments -> CockpitOutline.copy(alpha = 0.55f)
                    i > 22 -> StatusCritical
                    i > 17 -> StatusCaution
                    else -> activeColor
                }
                drawArc(
                    color = segColor,
                    startAngle = startDeg + i * step + 1.5f,
                    sweepAngle = step - 3.5f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                color = activeColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "RPM ${rpm.toInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = activeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Text(
                text = "${speed.toInt()}",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 60.sp),
                color = TextPrimary
            )
            Text(
                text = "KM/H  |  $headingText  |  الحد $speedLimit",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOverLimit) StatusCritical else TextSecondary
            )
        }
    }
}

@Composable
private fun MinimalHudSpeedometer(
    speed: Float,
    speedLimit: Int,
    accentColor: Color,
    isOverLimit: Boolean,
    headingText: String
) {
    val activeColor = if (isOverLimit) StatusCritical else accentColor

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = size.minDimension * 0.86f
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)

            drawArc(
                color = CockpitOutline.copy(alpha = 0.35f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = 4.dp.toPx())
            )
            drawArc(
                color = activeColor.copy(alpha = 0.85f),
                startAngle = -90f,
                sweepAngle = (speed / 220f) * 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = headingText,
                style = MaterialTheme.typography.labelLarge,
                color = activeColor
            )
            Text(
                text = "${speed.toInt()}",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 66.sp),
                color = TextPrimary
            )
            Text(
                text = "كم/س • الحد الأقصى $speedLimit",
                style = MaterialTheme.typography.bodyMedium,
                color = if (isOverLimit) StatusCritical else TextSecondary
            )
        }
    }
}
