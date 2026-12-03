package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.preferences.SpeedometerStyle
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MultiStyleSpeedometerDialCanvas(
    style: SpeedometerStyle,
    animatedSpeed: Float,
    rpm: Float,
    gaugeBrush: Brush,
    barColor: Color,
    accentColor: Color,
    secondaryColor: Color,
    isOverLimit: Boolean,
    modifier: Modifier = Modifier
) {
    val activeColor = if (isOverLimit) StatusCritical else barColor
    val fraction = (animatedSpeed / 220f).coerceIn(0f, 1f)
    val rpmFraction = (rpm / 7000f).coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val d = size.minDimension * 0.92f
        val r = d / 2f
        val c = Offset(size.width / 2f, size.height * 0.50f)
        val tl = Offset(c.x - r, c.y - r)
        val arcSize = Size(d, d)

        when (style) {
            SpeedometerStyle.CLASSIC_ANALOG -> {
                drawArc(
                    color = Color.White.copy(alpha = 0.16f),
                    startAngle = 145f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = gaugeBrush,
                    startAngle = 145f,
                    sweepAngle = fraction * 250f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawDialTicks(c, r - 11.dp.toPx(), 16, 145f, 250f, activeColor, fraction)
                drawPointerNeedle(c, r - 14.dp.toPx(), 145f + fraction * 250f, activeColor, 2.8.dp.toPx())
            }

            SpeedometerStyle.DIGITAL_SPORT -> {
                val segs = 22
                val activeSegs = (fraction * segs).toInt()
                for (i in 0 until segs) {
                    val startA = 145f + i * (250f / segs) + 1.4f
                    val sweepA = (250f / segs) - 2.8f
                    if (i < activeSegs) {
                        drawArc(
                            brush = gaugeBrush,
                            startAngle = startA,
                            sweepAngle = sweepA,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Butt)
                        )
                    } else {
                        drawArc(
                            color = Color.White.copy(alpha = 0.16f),
                            startAngle = startA,
                            sweepAngle = sweepA,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Butt)
                        )
                    }
                }
            }

            SpeedometerStyle.MINIMAL_HUD -> {
                drawArc(
                    color = Color.White.copy(alpha = 0.12f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 4.5.dp.toPx())
                )
                drawArc(
                    brush = gaugeBrush,
                    startAngle = -90f,
                    sweepAngle = fraction * 360f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )
                val tipRad = (-90f + fraction * 360f) * (PI / 180.0)
                val tip = Offset(c.x + (cos(tipRad) * r).toFloat(), c.y + (sin(tipRad) * r).toFloat())
                drawCircle(activeColor, 5.5.dp.toPx(), tip)
                drawCircle(Color.White, 2.2.dp.toPx(), tip)
            }

            SpeedometerStyle.CYBER_TURBINE -> {
                // Radial turbine blades inside ring + split neon arcs
                for (b in 0 until 12) {
                    val ang = (b * 30.0) * (PI / 180.0)
                    val pIn = Offset(c.x + (cos(ang) * (r * 0.56f)).toFloat(), c.y + (sin(ang) * (r * 0.56f)).toFloat())
                    val pOut = Offset(c.x + (cos(ang + 0.16) * (r * 0.80f)).toFloat(), c.y + (sin(ang + 0.16) * (r * 0.80f)).toFloat())
                    val lit = (b / 12f) <= fraction
                    drawLine(
                        color = if (lit) activeColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                        start = pIn,
                        end = pOut,
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                drawArc(
                    color = Color.White.copy(alpha = 0.14f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 6.dp.toPx())
                )
                drawArc(
                    brush = gaugeBrush,
                    startAngle = 135f,
                    sweepAngle = fraction * 270f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            SpeedometerStyle.STEALTH_HUD -> {
                // Aviation tactical brackets + curved side wings
                val wingR = r * 0.94f
                val wingTl = Offset(c.x - wingR, c.y - wingR)
                val wingSize = Size(wingR * 2f, wingR * 2f)
                drawArc(
                    color = Color.White.copy(alpha = 0.16f),
                    startAngle = 128f,
                    sweepAngle = 104f,
                    useCenter = false,
                    topLeft = wingTl,
                    size = wingSize,
                    style = Stroke(width = 5.dp.toPx())
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.16f),
                    startAngle = 308f,
                    sweepAngle = 104f,
                    useCenter = false,
                    topLeft = wingTl,
                    size = wingSize,
                    style = Stroke(width = 5.dp.toPx())
                )
                val halfSweep = (fraction * 104f).coerceIn(0f, 104f)
                drawArc(
                    brush = gaugeBrush,
                    startAngle = 232f - halfSweep,
                    sweepAngle = halfSweep,
                    useCenter = false,
                    topLeft = wingTl,
                    size = wingSize,
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Butt)
                )
                drawArc(
                    brush = gaugeBrush,
                    startAngle = 308f,
                    sweepAngle = halfSweep,
                    useCenter = false,
                    topLeft = wingTl,
                    size = wingSize,
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Butt)
                )
                // Crosshair reticle ticks
                drawLine(activeColor.copy(alpha = 0.7f), Offset(c.x - r * 0.76f, c.y), Offset(c.x - r * 0.56f, c.y), 2.dp.toPx())
                drawLine(activeColor.copy(alpha = 0.7f), Offset(c.x + r * 0.56f, c.y), Offset(c.x + r * 0.76f, c.y), 2.dp.toPx())
                drawLine(secondaryColor.copy(alpha = 0.5f), Offset(c.x, c.y - r * 0.78f), Offset(c.x, c.y - r * 0.62f), 2.dp.toPx())
            }

            SpeedometerStyle.GT_TWIN_RING -> {
                // Outer speed ring
                drawArc(
                    color = Color.White.copy(alpha = 0.14f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = gaugeBrush,
                    startAngle = 135f,
                    sweepAngle = fraction * 270f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                )
                // Inner racing RPM ring
                val ir = r * 0.78f
                val itl = Offset(c.x - ir, c.y - ir)
                val isize = Size(ir * 2f, ir * 2f)
                drawArc(
                    color = Color.White.copy(alpha = 0.10f),
                    startAngle = 150f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = itl,
                    size = isize,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = if (rpm > 5200f) StatusCaution else secondaryColor,
                    startAngle = 150f,
                    sweepAngle = rpmFraction * 240f,
                    useCenter = false,
                    topLeft = itl,
                    size = isize,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            SpeedometerStyle.CHRONO_GOLD -> {
                // Luxury stepped chronograph watch rings + 36 fine ticks + golden spear needle
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = r,
                    center = c,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.30f),
                    radius = r - 6.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawDialTicks(c, r - 8.dp.toPx(), 28, 135f, 270f, activeColor, fraction)
                drawArc(
                    brush = gaugeBrush,
                    startAngle = 135f,
                    sweepAngle = fraction * 270f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPointerNeedle(c, r - 12.dp.toPx(), 135f + fraction * 270f, activeColor, 3.2.dp.toPx())
            }

            SpeedometerStyle.NEON_ARC_PRO -> {
                // Triple glowing concentric neon arcs
                drawArc(
                    color = activeColor.copy(alpha = 0.16f),
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.14f),
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = gaugeBrush,
                    startAngle = 140f,
                    sweepAngle = fraction * 260f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
                val innerR = r * 0.82f
                drawArc(
                    color = secondaryColor.copy(alpha = 0.65f),
                    startAngle = 140f,
                    sweepAngle = fraction * 260f,
                    useCenter = false,
                    topLeft = Offset(c.x - innerR, c.y - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            SpeedometerStyle.OFFROAD_4X4 -> {
                // Rugged octagon armor frame + chunky 4x4 speed blocks
                drawPolygonFrame(c, r, 8, Color.White.copy(alpha = 0.22f), 2.5.dp.toPx())
                drawPolygonFrame(c, r * 0.90f, 8, activeColor.copy(alpha = 0.28f), 1.5.dp.toPx())
                val segs = 16
                val activeSegs = (fraction * segs).toInt()
                val ringR = r * 0.78f
                val rTl = Offset(c.x - ringR, c.y - ringR)
                val rSize = Size(ringR * 2f, ringR * 2f)
                for (i in 0 until segs) {
                    drawArc(
                        color = if (i < activeSegs) activeColor else Color.White.copy(alpha = 0.14f),
                        startAngle = 140f + i * (260f / segs) + 1.8f,
                        sweepAngle = (260f / segs) - 3.6f,
                        useCenter = false,
                        topLeft = rTl,
                        size = rSize,
                        style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Butt)
                    )
                }
            }

            SpeedometerStyle.LINEAR_HORIZON -> {
                // Futuristic twin horizontal horizon bars (top & bottom) + curved wing caps
                val barW = d * 0.86f
                val barLeft = c.x - barW / 2f
                val topBarY = c.y - r * 0.62f
                val botBarY = c.y + r * 0.56f
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.14f),
                    topLeft = Offset(barLeft, topBarY),
                    size = Size(barW, 10.dp.toPx()),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
                drawRoundRect(
                    brush = gaugeBrush,
                    topLeft = Offset(barLeft, topBarY),
                    size = Size((barW * fraction).coerceAtLeast(6.dp.toPx()), 10.dp.toPx()),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
                // RPM horizon bar below
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.12f),
                    topLeft = Offset(barLeft + barW * 0.10f, botBarY),
                    size = Size(barW * 0.80f, 5.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                drawRoundRect(
                    color = secondaryColor,
                    topLeft = Offset(barLeft + barW * 0.10f, botBarY),
                    size = Size((barW * 0.80f * rpmFraction).coerceAtLeast(4.dp.toPx()), 5.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                // Side framing parentheses
                drawArc(
                    color = activeColor.copy(alpha = 0.45f),
                    startAngle = 145f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = activeColor.copy(alpha = 0.45f),
                    startAngle = -35f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            SpeedometerStyle.VECTOR_HEX -> {
                // Sleek double hexagon frame + sweeping core arc
                drawPolygonFrame(c, r, 6, Color.White.copy(alpha = 0.20f), 2.5.dp.toPx())
                drawPolygonFrame(c, r * 0.88f, 6, activeColor.copy(alpha = 0.72f * (0.35f + fraction * 0.65f)), 3.dp.toPx())
                val ir = r * 0.76f
                drawArc(
                    color = Color.White.copy(alpha = 0.12f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(c.x - ir, c.y - ir),
                    size = Size(ir * 2f, ir * 2f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = gaugeBrush,
                    startAngle = 135f,
                    sweepAngle = fraction * 270f,
                    useCenter = false,
                    topLeft = Offset(c.x - ir, c.y - ir),
                    size = Size(ir * 2f, ir * 2f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            SpeedometerStyle.RPM_SHIFT_PRO -> {
                // Progressive F1-inspired top LED shift light blocks + lower speed arc
                val leds = 14
                val activeLeds = (fraction * leds).toInt()
                for (i in 0 until leds) {
                    val ledColor = when {
                        i >= activeLeds -> Color.White.copy(alpha = 0.15f)
                        i >= 11 -> StatusCritical
                        i >= 8 -> StatusCaution
                        else -> StatusOptimal
                    }
                    drawArc(
                        color = ledColor,
                        startAngle = 195f + i * (150f / leds) + 1.2f,
                        sweepAngle = (150f / leds) - 2.4f,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Butt)
                    )
                }
                val ir = r * 0.84f
                drawArc(
                    brush = gaugeBrush,
                    startAngle = 135f,
                    sweepAngle = fraction * 270f,
                    useCenter = false,
                    topLeft = Offset(c.x - ir, c.y - ir),
                    size = Size(ir * 2f, ir * 2f),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            SpeedometerStyle.RETRO_APEX -> {
                // 80s Synthwedge top arch + glowing dashed horizon base
                val segs = 18
                val activeSegs = (fraction * segs).toInt()
                for (i in 0 until segs) {
                    val segRatio = i / segs.toFloat()
                    val strokeW = (5f + segRatio * 10f).dp.toPx()
                    drawArc(
                        color = if (i < activeSegs) {
                            if (i > 14) StatusCritical else activeColor
                        } else {
                            Color.White.copy(alpha = 0.13f)
                        },
                        startAngle = 165f + i * (210f / segs) + 1.4f,
                        sweepAngle = (210f / segs) - 2.8f,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )
                }
                drawLine(
                    color = secondaryColor.copy(alpha = 0.55f),
                    start = Offset(c.x - r * 0.72f, c.y + r * 0.44f),
                    end = Offset(c.x + r * 0.72f, c.y + r * 0.44f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

private fun DrawScope.drawDialTicks(
    c: Offset,
    outerR: Float,
    count: Int,
    startAngleDeg: Float,
    sweepAngleDeg: Float,
    activeColor: Color,
    fraction: Float
) {
    for (i in 0..count) {
        val ratio = i.toFloat() / count
        val rad = (startAngleDeg + ratio * sweepAngleDeg) * (PI / 180.0)
        val isMajor = i % 2 == 0
        val innerR = outerR - if (isMajor) 7.dp.toPx() else 4.dp.toPx()
        val tickColor = when {
            ratio >= 0.80f -> StatusCritical.copy(alpha = 0.90f)
            ratio <= fraction -> activeColor.copy(alpha = 0.95f)
            else -> Color.White.copy(alpha = 0.45f)
        }
        drawLine(
            color = tickColor,
            start = Offset(c.x + (cos(rad) * innerR).toFloat(), c.y + (sin(rad) * innerR).toFloat()),
            end = Offset(c.x + (cos(rad) * outerR).toFloat(), c.y + (sin(rad) * outerR).toFloat()),
            strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawPointerNeedle(
    c: Offset,
    needleR: Float,
    angleDeg: Float,
    color: Color,
    strokeW: Float
) {
    val rad = angleDeg * (PI / 180.0)
    val startR = needleR * 0.48f
    val start = Offset(c.x + (cos(rad) * startR).toFloat(), c.y + (sin(rad) * startR).toFloat())
    val end = Offset(c.x + (cos(rad) * needleR).toFloat(), c.y + (sin(rad) * needleR).toFloat())
    drawLine(color = color.copy(alpha = 0.90f), start = start, end = end, strokeWidth = strokeW, cap = StrokeCap.Round)
    drawCircle(color = color, radius = 3.5.dp.toPx(), center = end)
    drawCircle(color = ObsidianBlack, radius = 1.4.dp.toPx(), center = end)
}

private fun DrawScope.drawPolygonFrame(
    c: Offset,
    radius: Float,
    sides: Int,
    color: Color,
    strokeW: Float
) {
    val path = Path()
    for (i in 0 until sides) {
        val ang = (-90.0 + i * (360.0 / sides)) * (PI / 180.0)
        val px = c.x + (cos(ang) * radius).toFloat()
        val py = c.y + (sin(ang) * radius).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path = path, color = color, style = Stroke(width = strokeW))
}
