package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.telemetry.OffRoadNavigationMath
import com.example.data.telemetry.OffRoadTrailPoint
import com.example.data.telemetry.OffRoadWaypoint
import com.example.data.telemetry.OffRoadWaypointResult
import com.example.data.telemetry.compassDirectionAr
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

data class OffRoadPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val accent: Color,
    val accentSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val safe: Color,
    val caution: Color,
    val danger: Color,
    val qibla: Color,
    val waypoint: Color,
    val trail: Color,
    val isNightVision: Boolean
)

fun resolveOffRoadPalette(nightVisionEnabled: Boolean, themeAccent: Color): OffRoadPalette {
    return if (nightVisionEnabled) {
        OffRoadPalette(
            bgTop = Color(0xFF0A0101),
            bgBottom = Color(0xFF170404),
            surface = Color(0xFF1E0606),
            surfaceElevated = Color(0xFF2B0A0A),
            border = Color(0xFF6B1E1E),
            accent = Color(0xFFFF453A),
            accentSoft = Color(0x33FF453A),
            textPrimary = Color(0xFFFFD9D5),
            textSecondary = Color(0xFFCA837C),
            safe = Color(0xFFFF9F0A),
            caution = Color(0xFFFF6B35),
            danger = Color(0xFFFF2D20),
            qibla = Color(0xFFFF9F0A),
            waypoint = Color(0xFFFF5E3A),
            trail = Color(0xFFFF453A),
            isNightVision = true
        )
    } else {
        OffRoadPalette(
            bgTop = Color(0xFF060B11),
            bgBottom = Color(0xFF0D1723),
            surface = Color(0xFF101C2A),
            surfaceElevated = Color(0xFF162536),
            border = Color(0xFF284058),
            accent = themeAccent,
            accentSoft = themeAccent.copy(alpha = 0.18f),
            textPrimary = Color(0xFFF3F7FB),
            textSecondary = Color(0xFF9CB1C6),
            safe = Color(0xFF10B981),
            caution = Color(0xFFF59E0B),
            danger = Color(0xFFEF4444),
            qibla = Color(0xFF34D399),
            waypoint = Color(0xFF38BDF8),
            trail = Color(0xFF38BDF8),
            isNightVision = false
        )
    }
}

@Composable
private fun rememberSmoothContinuousAngle(targetDeg: Float): Float {
    var continuousTarget by remember { mutableFloatStateOf(targetDeg) }
    val normalizedTarget = OffRoadNavigationMath.normalizeAngleDeg(targetDeg)
    val currentMod = OffRoadNavigationMath.normalizeAngleDeg(continuousTarget)
    var diff = normalizedTarget - currentMod
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    if (abs(diff) > 0.05f) {
        continuousTarget += diff
    }
    val animated by animateFloatAsState(
        targetValue = continuousTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "offroad_compass_angle"
    )
    return animated
}

/**
 * Large 360-degree tactical rotating Compass Rose with Arabic cardinals, degree ticks,
 * integrated Qibla marker, and active offline waypoint guidance pointer.
 */
@Composable
fun TacticalCompassRoseDial(
    headingDeg: Float,
    qiblaBearingDeg: Float?,
    waypointGuidance: OffRoadWaypointResult?,
    activeWaypointLabel: String?,
    palette: OffRoadPalette,
    size: Dp = 232.dp,
    modifier: Modifier = Modifier
) {
    val smoothHeading = rememberSmoothContinuousAngle(headingDeg)
    val normalizedHeading = OffRoadNavigationMath.normalizeAngleDeg(headingDeg)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRing = radius * 0.94f
            val tickOuter = radius * 0.88f
            val innerRing = radius * 0.56f

            // Tactical radial backdrop
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.surfaceElevated,
                        palette.surface,
                        palette.bgTop
                    ),
                    center = center,
                    radius = outerRing
                ),
                radius = outerRing,
                center = center
            )

            // Outer bezel rings
            drawCircle(
                color = palette.border,
                radius = outerRing,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )
            drawCircle(
                color = palette.accent.copy(alpha = 0.35f),
                radius = outerRing - 5.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = palette.border.copy(alpha = 0.55f),
                radius = innerRing,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Rotating compass dial (rotates opposite to heading so current heading is always at 12 o'clock)
            rotate(degrees = -smoothHeading, pivot = center) {
                for (deg in 0 until 360 step 5) {
                    val isCardinal = deg % 90 == 0
                    val isMajor = deg % 30 == 0
                    val rad = Math.toRadians((deg - 90).toDouble())
                    val tickLen = when {
                        isCardinal -> 14.dp.toPx()
                        isMajor -> 10.dp.toPx()
                        deg % 15 == 0 -> 7.dp.toPx()
                        else -> 4.dp.toPx()
                    }
                    val tickColor = when {
                        deg == 0 -> palette.danger
                        isCardinal -> palette.accent
                        isMajor -> palette.textPrimary.copy(alpha = 0.85f)
                        else -> palette.textSecondary.copy(alpha = 0.45f)
                    }
                    val strokeW = when {
                        deg == 0 -> 3.2.dp.toPx()
                        isCardinal -> 2.4.dp.toPx()
                        isMajor -> 1.6.dp.toPx()
                        else -> 1.dp.toPx()
                    }
                    val start = Offset(
                        center.x + (tickOuter - tickLen) * cos(rad).toFloat(),
                        center.y + (tickOuter - tickLen) * sin(rad).toFloat()
                    )
                    val end = Offset(
                        center.x + tickOuter * cos(rad).toFloat(),
                        center.y + tickOuter * sin(rad).toFloat()
                    )
                    drawLine(
                        color = tickColor,
                        start = start,
                        end = end,
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }

                // North pointer triangle on the rotating ring
                val northTip = Offset(center.x, center.y - outerRing + 2.dp.toPx())
                val northPath = Path().apply {
                    moveTo(northTip.x, northTip.y)
                    lineTo(northTip.x - 6.dp.toPx(), northTip.y + 11.dp.toPx())
                    lineTo(northTip.x + 6.dp.toPx(), northTip.y + 11.dp.toPx())
                    close()
                }
                drawPath(northPath, color = palette.danger)

                // Cardinal Arabic letters + subtle degree numbers (drawn upright inside rotating canvas)
                val labelRadius = tickOuter - 25.dp.toPx()
                val textPaint = Paint().apply {
                    isAntiAlias = true
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.DEFAULT_BOLD
                    textSize = (radius * 0.145f).coerceIn(13.sp.toPx(), 18.sp.toPx())
                }
                val cardinals = listOf(
                    0 to "ش",
                    90 to "شر",
                    180 to "ج",
                    270 to "غ"
                )
                cardinals.forEach { (deg, label) ->
                    val rad = Math.toRadians((deg - 90).toDouble())
                    val x = center.x + labelRadius * cos(rad).toFloat()
                    val y = center.y + labelRadius * sin(rad).toFloat()
                    textPaint.color = if (deg == 0) palette.danger.toArgb() else palette.textPrimary.toArgb()
                    drawContext.canvas.nativeCanvas.apply {
                        save()
                        rotate(smoothHeading, x, y)
                        drawText(label, x, y + textPaint.textSize * 0.35f, textPaint)
                        restore()
                    }
                }

                // Integrated Qibla beacon on compass rim
                if (qiblaBearingDeg != null && qiblaBearingDeg.isFinite()) {
                    val qRad = Math.toRadians((qiblaBearingDeg - 90f).toDouble())
                    val qOuter = outerRing - 10.dp.toPx()
                    val qPos = Offset(
                        center.x + qOuter * cos(qRad).toFloat(),
                        center.y + qOuter * sin(qRad).toFloat()
                    )
                    drawCircle(
                        color = palette.qibla.copy(alpha = 0.28f),
                        radius = 8.dp.toPx(),
                        center = qPos
                    )
                    drawCircle(
                        color = palette.qibla,
                        radius = 4.2.dp.toPx(),
                        center = qPos
                    )
                }

                // Integrated Active Waypoint Bearing Arrow on rotating ring
                if (waypointGuidance != null) {
                    rotate(degrees = waypointGuidance.bearingDeg, pivot = center) {
                        val arrowTipY = center.y - outerRing + 3.dp.toPx()
                        val arrowBaseY = center.y - innerRing - 4.dp.toPx()
                        drawLine(
                            color = palette.waypoint.copy(alpha = 0.45f),
                            start = Offset(center.x, arrowBaseY),
                            end = Offset(center.x, arrowTipY + 12.dp.toPx()),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val wpChevron = Path().apply {
                            moveTo(center.x, arrowTipY)
                            lineTo(center.x - 8.5.dp.toPx(), arrowTipY + 16.dp.toPx())
                            lineTo(center.x, arrowTipY + 12.dp.toPx())
                            lineTo(center.x + 8.5.dp.toPx(), arrowTipY + 16.dp.toPx())
                            close()
                        }
                        drawPath(wpChevron, color = palette.waypoint)
                    }
                }
            }

            // Fixed top lubber line (vehicle nose / straight-ahead reference)
            val lubberY = center.y - outerRing - 4.dp.toPx()
            val lubberPath = Path().apply {
                moveTo(center.x, lubberY + 10.dp.toPx())
                lineTo(center.x - 6.dp.toPx(), lubberY)
                lineTo(center.x + 6.dp.toPx(), lubberY)
                close()
            }
            drawPath(lubberPath, color = palette.accent)

            // Center inner tactical hub
            drawCircle(
                color = palette.bgTop.copy(alpha = 0.92f),
                radius = innerRing - 3.dp.toPx(),
                center = center
            )
            drawCircle(
                color = palette.accent.copy(alpha = 0.55f),
                radius = innerRing - 3.dp.toPx(),
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        // Crisp center digital compass readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${normalizedHeading.roundToInt()}°",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 30.sp
                ),
                color = palette.textPrimary
            )
            Text(
                text = compassDirectionAr(normalizedHeading),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.accent
            )
            if (waypointGuidance != null && !activeWaypointLabel.isNullOrBlank()) {
                Text(
                    text = waypointGuidance.distanceFormattedAr,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.waypoint
                )
            }
        }
    }
}

/**
 * Compact, high-contrast 4x4 Pitch or Roll Inclinometer dial with peak memory indicator.
 */
@Composable
fun TacticalInclinometerGauge(
    titleAr: String,
    angleDeg: Float,
    peakAngleDeg: Float,
    isPitch: Boolean,
    palette: OffRoadPalette,
    modifier: Modifier = Modifier,
    warningThresholdDeg: Float = 20f,
    dangerThresholdDeg: Float = 28f
) {
    val safeWarn = warningThresholdDeg.coerceIn(10f, 35f)
    val safeDanger = dangerThresholdDeg.coerceIn(safeWarn + 2f, 42f)
    val clamped = OffRoadNavigationMath.clampTiltDeg(angleDeg)
    val smoothAngle by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "inclinometer_$titleAr"
    )
    val absDeg = abs(clamped)
    val statusColor = when {
        absDeg >= safeDanger -> palette.danger
        absDeg >= safeWarn -> palette.caution
        else -> palette.safe
    }
    val dirLabel = when {
        absDeg < 1.5f -> "مستوي"
        isPitch && clamped > 0f -> "صعود"
        isPitch -> "نزول"
        clamped > 0f -> "ميلان يمين"
        else -> "ميلان يسار"
    }

    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.2.dp, statusColor.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titleAr,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textSecondary
                )
                Text(
                    text = "أعلى ${peakAngleDeg.roundToInt()}°",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent
                )
            }

            Box(
                modifier = Modifier.size(94.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    drawCircle(
                        color = palette.bgTop,
                        radius = r * 0.94f,
                        center = center
                    )
                    drawCircle(
                        color = palette.border,
                        radius = r * 0.94f,
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx())
                    )

                    // Warning and danger tick marks at configured thresholds
                    listOf(-safeDanger, -safeWarn, 0f, safeWarn, safeDanger).forEach { mark ->
                        val tickCol = when {
                            abs(mark) >= safeDanger - 0.1f -> palette.danger
                            abs(mark) >= safeWarn - 0.1f -> palette.caution
                            else -> palette.textSecondary.copy(alpha = 0.5f)
                        }
                        listOf(0f, 180f).forEach { side ->
                            val rad = Math.toRadians((mark + side).toDouble())
                            val p1 = Offset(center.x + (r * 0.78f) * cos(rad).toFloat(), center.y + (r * 0.78f) * sin(rad).toFloat())
                            val p2 = Offset(center.x + (r * 0.92f) * cos(rad).toFloat(), center.y + (r * 0.92f) * sin(rad).toFloat())
                            drawLine(tickCol, p1, p2, strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        }
                    }

                    // Reference horizon
                    drawLine(
                        color = palette.border.copy(alpha = 0.65f),
                        start = Offset(center.x - r * 0.75f, center.y),
                        end = Offset(center.x + r * 0.75f, center.y),
                        strokeWidth = 1.dp.toPx()
                    )

                    // Tilted 4x4 SUV silhouette
                    rotate(degrees = smoothAngle, pivot = center) {
                        // Ground axle line
                        drawLine(
                            color = statusColor,
                            start = Offset(center.x - r * 0.64f, center.y + 12.dp.toPx()),
                            end = Offset(center.x + r * 0.64f, center.y + 12.dp.toPx()),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val bodyPath = Path().apply {
                            if (isPitch) {
                                // Side SUV silhouette
                                moveTo(center.x - 24.dp.toPx(), center.y + 6.dp.toPx())
                                lineTo(center.x - 24.dp.toPx(), center.y - 3.dp.toPx())
                                lineTo(center.x - 14.dp.toPx(), center.y - 13.dp.toPx())
                                lineTo(center.x + 12.dp.toPx(), center.y - 13.dp.toPx())
                                lineTo(center.x + 18.dp.toPx(), center.y - 4.dp.toPx())
                                lineTo(center.x + 25.dp.toPx(), center.y - 2.dp.toPx())
                                lineTo(center.x + 25.dp.toPx(), center.y + 6.dp.toPx())
                                close()
                            } else {
                                // Rear SUV silhouette
                                moveTo(center.x - 20.dp.toPx(), center.y + 6.dp.toPx())
                                lineTo(center.x - 20.dp.toPx(), center.y - 4.dp.toPx())
                                lineTo(center.x - 15.dp.toPx(), center.y - 14.dp.toPx())
                                lineTo(center.x + 15.dp.toPx(), center.y - 14.dp.toPx())
                                lineTo(center.x + 20.dp.toPx(), center.y - 4.dp.toPx())
                                lineTo(center.x + 20.dp.toPx(), center.y + 6.dp.toPx())
                                close()
                            }
                        }
                        drawPath(bodyPath, color = statusColor.copy(alpha = 0.28f))
                        drawPath(bodyPath, color = statusColor, style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round))
                        // Wheels
                        drawCircle(statusColor, radius = 4.dp.toPx(), center = Offset(center.x - 14.dp.toPx(), center.y + 8.dp.toPx()))
                        drawCircle(statusColor, radius = 4.dp.toPx(), center = Offset(center.x + 14.dp.toPx(), center.y + 8.dp.toPx()))
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${absDeg.roundToInt()}°",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = statusColor
                )
                Text(
                    text = dirLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

/**
 * 100% Offline Tactical Breadcrumb Radar Canvas plotting recorded GPS trail points,
 * Start Pin, saved desert waypoints, and live vehicle heading chevron.
 */
@Composable
fun OfflineBreadcrumbRadarCanvas(
    currentLat: Double?,
    currentLon: Double?,
    headingDeg: Float,
    trailPoints: List<OffRoadTrailPoint>,
    waypoints: List<OffRoadWaypoint>,
    activeWaypointId: String?,
    palette: OffRoadPalette,
    modifier: Modifier = Modifier
) {
    val originLat = currentLat ?: trailPoints.lastOrNull()?.latitude
    val originLon = currentLon ?: trailPoints.lastOrNull()?.longitude

    // Compute local East/North coordinates relative to current position (or last trail point)
    val trailOffsets = remember(originLat, originLon, trailPoints) {
        if (originLat == null || originLon == null) emptyList()
        else trailPoints.map { pt ->
            OffRoadNavigationMath.localEastNorthMeters(originLat, originLon, pt.latitude, pt.longitude)
        }
    }
    val waypointOffsets = remember(originLat, originLon, waypoints) {
        if (originLat == null || originLon == null) emptyList()
        else waypoints.map { wp ->
            wp to OffRoadNavigationMath.localEastNorthMeters(originLat, originLon, wp.latitude, wp.longitude)
        }
    }

    val maxExtentMeters = remember(trailOffsets, waypointOffsets) {
        var maxDist = 120.0
        trailOffsets.forEach { (e, n) ->
            maxDist = max(maxDist, max(abs(e), abs(n)) * 1.22)
        }
        waypointOffsets.forEach { (_, pair) ->
            val d = max(abs(pair.first), abs(pair.second)) * 1.22
            if (d <= 25_000.0) maxDist = max(maxDist, d)
        }
        maxDist.coerceIn(100.0, 25_000.0)
    }

    val scaleLabel = remember(maxExtentMeters) {
        if (maxExtentMeters < 1000.0) "نطاق الرادار: ${maxExtentMeters.roundToInt()} م"
        else "نطاق الرادار: ${String.format(java.util.Locale.US, "%.1f", maxExtentMeters / 1000.0)} كم"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(178.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radarR = (size.minDimension / 2f) * 0.92f

            // Background grid rings
            drawCircle(color = palette.bgTop, radius = radarR, center = center)
            listOf(0.33f, 0.66f, 1.0f).forEach { frac ->
                drawCircle(
                    color = palette.border.copy(alpha = if (frac == 1f) 0.85f else 0.42f),
                    radius = radarR * frac,
                    center = center,
                    style = Stroke(width = if (frac == 1f) 1.6.dp.toPx() else 1.dp.toPx())
                )
            }
            // Crosshair
            drawLine(
                color = palette.border.copy(alpha = 0.45f),
                start = Offset(center.x - radarR, center.y),
                end = Offset(center.x + radarR, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = palette.border.copy(alpha = 0.45f),
                start = Offset(center.x, center.y - radarR),
                end = Offset(center.x, center.y + radarR),
                strokeWidth = 1.dp.toPx()
            )

            // North 'ش' label at top
            val nPaint = Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
                textSize = 11.sp.toPx()
                color = palette.danger.toArgb()
            }
            drawContext.canvas.nativeCanvas.drawText("ش", center.x, center.y - radarR + 12.dp.toPx(), nPaint)

            fun toScreen(eastM: Double, northM: Double): Offset {
                val px = center.x + ((eastM / maxExtentMeters) * radarR).toFloat()
                val py = center.y - ((northM / maxExtentMeters) * radarR).toFloat()
                return Offset(px, py)
            }

            // Draw recorded offline breadcrumb trail polyline
            if (trailOffsets.size >= 2) {
                val trailPath = Path()
                trailOffsets.forEachIndexed { idx, (e, n) ->
                    val pt = toScreen(e, n)
                    if (idx == 0) trailPath.moveTo(pt.x, pt.y) else trailPath.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = trailPath,
                    color = palette.trail.copy(alpha = 0.30f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = trailPath,
                    color = palette.trail,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Start Pin of trail
            trailOffsets.firstOrNull()?.let { (e, n) ->
                val startPt = toScreen(e, n)
                drawCircle(color = palette.safe.copy(alpha = 0.30f), radius = 8.dp.toPx(), center = startPt)
                drawCircle(color = palette.safe, radius = 4.5.dp.toPx(), center = startPt)
            }

            // Saved Waypoints dots
            waypointOffsets.forEach { (wp, pair) ->
                val pt = toScreen(pair.first, pair.second)
                val isActive = wp.id == activeWaypointId
                val col = if (isActive) palette.accent else palette.caution
                drawCircle(color = col.copy(alpha = 0.28f), radius = if (isActive) 9.dp.toPx() else 6.dp.toPx(), center = pt)
                drawCircle(color = col, radius = if (isActive) 4.8.dp.toPx() else 3.2.dp.toPx(), center = pt)
            }

            // Vehicle chevron at radar center rotated to live heading
            rotate(degrees = headingDeg, pivot = center) {
                val carPath = Path().apply {
                    moveTo(center.x, center.y - 9.dp.toPx())
                    lineTo(center.x - 6.5.dp.toPx(), center.y + 7.dp.toPx())
                    lineTo(center.x, center.y + 3.dp.toPx())
                    lineTo(center.x + 6.5.dp.toPx(), center.y + 7.dp.toPx())
                    close()
                }
                drawPath(carPath, color = palette.accent)
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
            color = palette.surfaceElevated.copy(alpha = 0.90f),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = scaleLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        if (trailPoints.isEmpty() && currentLat == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                color = palette.surfaceElevated.copy(alpha = 0.90f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "بانتظار إشارة GPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.caution,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}
