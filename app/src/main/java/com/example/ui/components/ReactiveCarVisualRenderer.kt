package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.telemetry.TurnSignalState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class ReactiveDrivingVisualState(
    val speedKmh: Int = 0,
    val isBraking: Boolean = false,
    val brakeIntensity: Float = 0f,
    val turnSignal: TurnSignalState = TurnSignalState.NONE,
    val headlightsOn: Boolean = false,
    val effectsEnabled: Boolean = true
)

internal class ReactiveCarMotionClock(
    val wheelPhaseRad: MutableFloatState,
    val roadScrollPhase: MutableFloatState,
    val blinkPhase: MutableFloatState
)

/**
 * Pure-Kotlin helper used by the frame loop and unit tests to compute angular wheel velocity
 * (radians per second) for a given vehicle speed in km/h (SUV tire radius ~0.38m).
 */
internal fun computeWheelAngularSpeedRadPerSec(speedKmh: Int): Float {
    if (speedKmh <= 0) return 0f
    val metersPerSec = speedKmh.coerceIn(0, 240) / 3.6f
    return (metersPerSec / 0.38f).coerceIn(0f, 95f)
}

/**
 * Zero-recomposition frame clock for reactive car animations.
 * Completely stops scheduling frames when speed == 0 and no turn signal/hazard is active (0% idle CPU).
 */
@Composable
internal fun rememberReactiveCarMotionClock(
    drivingState: ReactiveDrivingVisualState
): ReactiveCarMotionClock {
    val wheelPhase = remember { mutableFloatStateOf(0f) }
    val roadPhase = remember { mutableFloatStateOf(0f) }
    val blinkPhase = remember { mutableFloatStateOf(0f) }
    val clock = remember { ReactiveCarMotionClock(wheelPhase, roadPhase, blinkPhase) }

    val speedRef = remember { mutableFloatStateOf(drivingState.speedKmh.toFloat()) }
    speedRef.floatValue = drivingState.speedKmh.toFloat()

    val hasTurnSignal = drivingState.turnSignal != TurnSignalState.NONE
    val shouldRunLoop = drivingState.effectsEnabled && (drivingState.speedKmh > 0 || hasTurnSignal)

    LaunchedEffect(shouldRunLoop, hasTurnSignal) {
        if (!shouldRunLoop) {
            blinkPhase.floatValue = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val curSpeed = speedRef.floatValue.toInt()
                    if (curSpeed > 0) {
                        val omega = computeWheelAngularSpeedRadPerSec(curSpeed)
                        val twoPi = (2.0 * PI).toFloat()
                        wheelPhase.floatValue = (wheelPhase.floatValue + omega * dtSec) % twoPi
                        val roadRate = (curSpeed / 58f).coerceIn(0.18f, 3.6f)
                        roadPhase.floatValue = (roadPhase.floatValue + roadRate * dtSec) % 1f
                    }
                    if (hasTurnSignal) {
                        // ~1.45 Hz standard automotive turn signal & hazard cadence (~690ms cycle)
                        blinkPhase.floatValue = (blinkPhase.floatValue + dtSec * 1.45f) % 1f
                    } else if (blinkPhase.floatValue != 0f) {
                        blinkPhase.floatValue = 0f
                    }
                }
                lastNanos = frameNanos
            }
        }
    }
    return clock
}

// ---------------------------------------------------------------------------
// Real Studio Photo 360° Reactive Driving Lighting & Wheel Overlay Canvas
// ---------------------------------------------------------------------------

internal enum class CarPhotoBasePose {
    FRONT,
    FRONT_SIDE,
    SIDE,
    REAR_SIDE,
    REAR
}

internal data class FittedImageBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

/**
 * Computes the exact pixel rectangle where Compose draws an Image with
 * `ContentScale.Fit` and `Alignment.BottomCenter`.
 */
internal fun computeFittedBottomCenterBounds(
    containerWidth: Float,
    containerHeight: Float,
    intrinsicWidth: Float,
    intrinsicHeight: Float
): FittedImageBounds {
    if (containerWidth <= 0f || containerHeight <= 0f ||
        intrinsicWidth <= 0f || intrinsicHeight <= 0f ||
        !intrinsicWidth.isFinite() || !intrinsicHeight.isFinite()
    ) {
        return FittedImageBounds(
            left = 0f,
            top = 0f,
            width = containerWidth.coerceAtLeast(0f),
            height = containerHeight.coerceAtLeast(0f)
        )
    }
    val scale = minOf(containerWidth / intrinsicWidth, containerHeight / intrinsicHeight)
    val fittedW = intrinsicWidth * scale
    val fittedH = intrinsicHeight * scale
    return FittedImageBounds(
        left = (containerWidth - fittedW) * 0.5f,
        top = containerHeight - fittedH,
        width = fittedW,
        height = fittedH
    )
}

/**
 * Draws a high-intensity automotive rounded-square / boxy LED lamp cluster matching
 * real SUV taillight and headlamp housings (outer atmospheric bloom + soft housing glow +
 * vivid rounded-square LED body + blazing inner core).
 */
private fun DrawScope.drawSquareLampCluster(
    center: Offset,
    width: Float,
    height: Float,
    haloRadius: Float,
    haloColor: Color,
    bodyColor: Color,
    coreColor: Color,
    hotCenterColor: Color? = null,
    alphaMultiplier: Float = 1f
) {
    val safeW = width.coerceAtLeast(4f)
    val safeH = height.coerceAtLeast(4f)
    val safeHalo = haloRadius.coerceAtLeast(maxOf(safeW, safeH) * 1.15f)
    val alpha = alphaMultiplier.coerceIn(0f, 1f)

    // 1. Wide outer atmospheric bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                haloColor.copy(alpha = 0.88f * alpha),
                haloColor.copy(alpha = 0.42f * alpha),
                haloColor.copy(alpha = 0.12f * alpha),
                Color.Transparent
            ),
            center = center,
            radius = safeHalo
        ),
        radius = safeHalo,
        center = center
    )

    // 2. Expanded boxy outer housing glow
    val glowW = safeW * 1.52f
    val glowH = safeH * 1.48f
    val glowCorner = CornerRadius(minOf(glowW, glowH) * 0.28f)
    drawRoundRect(
        color = haloColor.copy(alpha = 0.56f * alpha),
        topLeft = Offset(center.x - glowW * 0.5f, center.y - glowH * 0.5f),
        size = Size(glowW, glowH),
        cornerRadius = glowCorner
    )

    // 3. Saturated rounded-square LED lamp housing
    val bodyCorner = CornerRadius(minOf(safeW, safeH) * 0.22f)
    drawRoundRect(
        color = bodyColor.copy(alpha = 0.96f * alpha),
        topLeft = Offset(center.x - safeW * 0.5f, center.y - safeH * 0.5f),
        size = Size(safeW, safeH),
        cornerRadius = bodyCorner
    )

    // 4. High-luminance inner LED square core
    val coreW = safeW * 0.66f
    val coreH = safeH * 0.66f
    val coreCorner = CornerRadius(minOf(coreW, coreH) * 0.22f)
    drawRoundRect(
        color = coreColor.copy(alpha = 0.96f * alpha),
        topLeft = Offset(center.x - coreW * 0.5f, center.y - coreH * 0.5f),
        size = Size(coreW, coreH),
        cornerRadius = coreCorner
    )

    // 5. Optional white-hot / blazing center core for maximum brightness (brakes, signals, headlights)
    if (hotCenterColor != null) {
        val hotW = safeW * 0.36f
        val hotH = safeH * 0.36f
        val hotCorner = CornerRadius(minOf(hotW, hotH) * 0.24f)
        drawRoundRect(
            color = hotCenterColor.copy(alpha = 0.92f * alpha),
            topLeft = Offset(center.x - hotW * 0.5f, center.y - hotH * 0.5f),
            size = Size(hotW, hotH),
            cornerRadius = hotCorner
        )
    }
}

private object OemHavalRimBitmapCache {
    private val cachedH92022Rim = mutableStateOf<ImageBitmap?>(null)
    @Volatile
    private var loadStarted = false

    fun currentH92022Rim(): ImageBitmap? = cachedH92022Rim.value

    suspend fun ensureLoaded(context: Context) {
        if (cachedH92022Rim.value != null || loadStarted) return
        loadStarted = true
        val appCtx = context.applicationContext
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                BitmapFactory.decodeResource(appCtx.resources, R.drawable.img_h9_2022_oem_rim)?.asImageBitmap()
            }.getOrNull()
        }
        if (decoded != null) {
            cachedH92022Rim.value = decoded
        } else {
            loadStarted = false
        }
    }
}

private data class WheelOverlaySpec(
    val u: Float,
    val v: Float,
    val rxFracOfW: Float,
    val ryFracOfH: Float,
    val isSpareWheel: Boolean = false
)

/**
 * Renders the genuine factory OEM Haval H9 2022 alloy rim photo (img_h9_2022_oem_rim.png)
 * in perspective-matched elliptical coordinates (rx, ry):
 * - Deep charcoal inner barrel + stationary ventilated steel brake disc & caliper visible through
 *   the transparent spoke windows (rolling road wheels)
 * - True 3D perspective rotation (rotates in circular plane first, then foreshortens to rx/ry)
 * - Natural tire-bead edge contact shadow & subtle wheel-arch ambient shading
 * Zero per-frame Path allocations via caller-supplied scratchPath.
 */
private fun DrawScope.drawOemHavalH9AlloyRim(
    center: Offset,
    rx: Float,
    ry: Float,
    rotationRad: Float,
    is2026TurbineStyle: Boolean,
    isSpareWheel: Boolean,
    motionBlurFrac: Float,
    oemRimPhoto: ImageBitmap?,
    scratchPath: Path
) {
    val minR = minOf(rx, ry).coerceAtLeast(3f)

    fun rimPt(rNorm: Float, angleRad: Float): Offset = Offset(
        x = center.x + cos(angleRad) * rx * rNorm,
        y = center.y + sin(angleRad) * ry * rNorm
    )

    // 1. Deep gloss-black / charcoal inner wheel barrel (cleanly replaces aftermarket dark rim)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF1E2530),
                Color(0xFF0E1218),
                Color(0xFF07090D)
            ),
            center = center,
            radius = maxOf(rx, ry).coerceAtLeast(4f)
        ),
        topLeft = Offset(center.x - rx * 1.01f, center.y - ry * 1.01f),
        size = Size(rx * 2.02f, ry * 2.02f)
    )

    // 2. Stationary ventilated steel brake disc rotor + brake caliper behind spokes (road wheels only)
    if (!isSpareWheel) {
        val rotorRx = rx * 0.72f
        val rotorRy = ry * 0.72f
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF334155).copy(alpha = 0.72f),
                    Color(0xFF64748B).copy(alpha = 0.62f),
                    Color(0xFF475569).copy(alpha = 0.58f),
                    Color(0xFF1E293B).copy(alpha = 0.45f)
                ),
                center = center,
                radius = maxOf(rotorRx, rotorRy).coerceAtLeast(2f)
            ),
            topLeft = Offset(center.x - rotorRx, center.y - rotorRy),
            size = Size(rotorRx * 2f, rotorRy * 2f)
        )
        // Subtle machined brake rotor wear groove
        drawOval(
            color = Color(0xFF94A3B8).copy(alpha = 0.24f),
            topLeft = Offset(center.x - rx * 0.58f, center.y - ry * 0.58f),
            size = Size(rx * 1.16f, ry * 1.16f),
            style = Stroke(width = (minR * 0.03f).coerceIn(0.6f, 1.4f))
        )
        // Stationary gunmetal brake caliper tucked on trailing upper-rear quadrant
        scratchPath.reset()
        val calA0 = -0.62f
        val calA1 = 0.48f
        val p0 = rimPt(0.50f, calA0)
        val p1 = rimPt(0.77f, calA0)
        val p2 = rimPt(0.77f, calA1)
        val p3 = rimPt(0.50f, calA1)
        scratchPath.moveTo(p0.x, p0.y)
        scratchPath.lineTo(p1.x, p1.y)
        scratchPath.lineTo(p2.x, p2.y)
        scratchPath.lineTo(p3.x, p3.y)
        scratchPath.close()
        drawPath(path = scratchPath, color = Color(0xFF334155).copy(alpha = 0.85f))
    }

    // 3. Authentic Factory OEM Haval H9 2022 Real Photo Rim (with true 3D perspective rotation)
    if (!is2026TurbineStyle && oemRimPhoto != null) {
        val safeRy = ry.coerceAtLeast(3f)
        val scaleXRatio = (rx / safeRy).coerceIn(0.16f, 4f)
        val diameter = (safeRy * 2.02f).roundToInt().coerceAtLeast(6)
        val half = diameter / 2
        val rotationDeg = rotationRad * (180f / PI.toFloat())

        withTransform({
            translate(left = center.x, top = center.y)
            scale(scaleX = scaleXRatio, scaleY = 1f, pivot = Offset.Zero)
            rotate(degrees = rotationDeg, pivot = Offset.Zero)
        }) {
            drawImage(
                image = oemRimPhoto,
                dstOffset = IntOffset(-half, -half),
                dstSize = IntSize(diameter, diameter),
                filterQuality = FilterQuality.Medium
            )
        }

        // Subtle studio lighting integration: soft top wheel-arch shade + tire-bead contact rim shadow
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0A0D12).copy(alpha = if (isSpareWheel) 0.14f else 0.28f),
                    Color.Transparent,
                    Color(0xFF0A0D12).copy(alpha = 0.16f)
                ),
                startY = center.y - ry,
                endY = center.y + ry
            ),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f)
        )
        drawOval(
            color = Color(0xFF07090D).copy(alpha = 0.75f),
            topLeft = Offset(center.x - rx * 1.005f, center.y - ry * 1.005f),
            size = Size(rx * 2.01f, ry * 2.01f),
            style = Stroke(width = (minR * 0.055f).coerceIn(1.0f, 2.4f))
        )

        if (motionBlurFrac > 0.02f) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFE2E8F0).copy(alpha = 0.16f * motionBlurFrac),
                        Color(0xFFF8FAFC).copy(alpha = 0.24f * motionBlurFrac),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxOf(rx, ry).coerceAtLeast(4f)
                ),
                topLeft = Offset(center.x - rx * 0.90f, center.y - ry * 0.90f),
                size = Size(rx * 1.80f, ry * 1.80f)
            )
        }
        return
    }

    // Fallback / H9 2026 Factory OEM Dual-Tone Diamond-Cut Spokes (6 symmetric pairs)
    val spokeCount = 6
    val stepRad = (2.0 * PI / spokeCount).toFloat()
    val silverFaceBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFF8FAFC),
            Color(0xFFCBD5E1),
            Color(0xFF94A3B8),
            Color(0xFFE2E8F0)
        ),
        start = Offset(center.x - rx, center.y - ry),
        end = Offset(center.x + rx, center.y + ry)
    )
    val gunmetalPocketColor = Color(0xFF28313E)
    val edgeHighlightStroke = Stroke(width = (minR * 0.025f).coerceIn(0.55f, 1.35f))

    for (i in 0 until spokeCount) {
        val baseAngle = rotationRad + i * stepRad

        if (is2026TurbineStyle) {
            // Haval H9 2026 OEM 6-blade swept diamond-cut turbine spoke
            scratchPath.reset()
            val aInnerLead = baseAngle - 0.14f
            val aInnerTrail = baseAngle + 0.24f
            val aOuterLead = baseAngle + 0.18f
            val aOuterTrail = baseAngle + 0.42f
            val b0 = rimPt(0.28f, aInnerLead)
            val b1 = rimPt(0.91f, aOuterLead)
            val b2 = rimPt(0.91f, aOuterTrail)
            val b3 = rimPt(0.28f, aInnerTrail)
            scratchPath.moveTo(b0.x, b0.y)
            scratchPath.lineTo(b1.x, b1.y)
            scratchPath.lineTo(b2.x, b2.y)
            scratchPath.lineTo(b3.x, b3.y)
            scratchPath.close()
            drawPath(path = scratchPath, color = gunmetalPocketColor)

            // Machined silver leading turbine facet
            scratchPath.reset()
            val s0 = rimPt(0.29f, aInnerLead)
            val s1 = rimPt(0.91f, aOuterLead)
            val s2 = rimPt(0.91f, aOuterLead + 0.13f)
            val s3 = rimPt(0.30f, aInnerLead + 0.12f)
            scratchPath.moveTo(s0.x, s0.y)
            scratchPath.lineTo(s1.x, s1.y)
            scratchPath.lineTo(s2.x, s2.y)
            scratchPath.lineTo(s3.x, s3.y)
            scratchPath.close()
            drawPath(path = scratchPath, brush = silverFaceBrush)
            drawPath(path = scratchPath, color = Color.White.copy(alpha = 0.45f), style = edgeHighlightStroke)
        } else {
            // Haval H9 2022–2024 Iconic Factory OEM 18" 6-Twin-Spoke (Split-V) Machined Alloy
            // 3a. Dark gunmetal recessed structural backing cradle behind the V-pair
            scratchPath.reset()
            val c0 = rimPt(0.26f, baseAngle - 0.24f)
            val c1 = rimPt(0.90f, baseAngle - 0.27f)
            val c2 = rimPt(0.90f, baseAngle + 0.27f)
            val c3 = rimPt(0.26f, baseAngle + 0.24f)
            scratchPath.moveTo(c0.x, c0.y)
            scratchPath.lineTo(c1.x, c1.y)
            scratchPath.lineTo(c2.x, c2.y)
            scratchPath.lineTo(c3.x, c3.y)
            scratchPath.close()
            drawPath(path = scratchPath, color = gunmetalPocketColor.copy(alpha = 0.90f))

            // 3b. Twin diamond-cut machined-aluminum split-V blades fanning out to the rim lip
            for (side in -1..1 step 2) {
                val s = side.toFloat()
                scratchPath.reset()
                val pInnerNear = rimPt(0.28f, baseAngle + s * 0.065f)
                val pOuterNear = rimPt(0.91f, baseAngle + s * 0.125f)
                val pOuterFar = rimPt(0.91f, baseAngle + s * 0.245f)
                val pInnerFar = rimPt(0.30f, baseAngle + s * 0.205f)
                scratchPath.moveTo(pInnerNear.x, pInnerNear.y)
                scratchPath.lineTo(pOuterNear.x, pOuterNear.y)
                scratchPath.lineTo(pOuterFar.x, pOuterFar.y)
                scratchPath.lineTo(pInnerFar.x, pInnerFar.y)
                scratchPath.close()
                drawPath(path = scratchPath, brush = silverFaceBrush)
                drawPath(
                    path = scratchPath,
                    color = Color.White.copy(alpha = 0.48f),
                    style = edgeHighlightStroke
                )
            }
        }
    }

    // 4. Subtle speed-synced concentric alloy motion sheen when driving at highway speed
    if (motionBlurFrac > 0.02f) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFFE2E8F0).copy(alpha = 0.22f * motionBlurFrac),
                    Color(0xFFF8FAFC).copy(alpha = 0.30f * motionBlurFrac),
                    Color.Transparent
                ),
                center = center,
                radius = maxOf(rx, ry).coerceAtLeast(4f)
            ),
            topLeft = Offset(center.x - rx * 0.90f, center.y - ry * 0.90f),
            size = Size(rx * 1.80f, ry * 1.80f)
        )
    }

    // 5. Machined-Aluminum Factory Outer Rim Lip + Subtle Tire-Seat Shadow Ring
    val lipStrokeW = (minR * 0.105f).coerceIn(1.6f, 4.6f)
    drawOval(
        color = Color(0xFF1E293B),
        topLeft = Offset(center.x - rx * 0.90f, center.y - ry * 0.90f),
        size = Size(rx * 1.80f, ry * 1.80f),
        style = Stroke(width = (lipStrokeW * 0.7f).coerceAtLeast(1f))
    )
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFF8FAFC),
                Color(0xFFCBD5E1),
                Color(0xFF94A3B8),
                Color(0xFFE2E8F0)
            ),
            start = Offset(center.x - rx, center.y - ry),
            end = Offset(center.x + rx, center.y + ry)
        ),
        topLeft = Offset(center.x - rx * 0.955f, center.y - ry * 0.955f),
        size = Size(rx * 1.91f, ry * 1.91f),
        style = Stroke(width = lipStrokeW)
    )
    drawOval(
        color = Color(0xFF0A0D12).copy(alpha = 0.85f),
        topLeft = Offset(center.x - rx * 1.01f, center.y - ry * 1.01f),
        size = Size(rx * 2.02f, ry * 2.02f),
        style = Stroke(width = (minR * 0.045f).coerceIn(0.9f, 2.2f))
    )

    // 6. Authentic 6-Lug Center Bowl (Haval H9 6x139.7 Factory Bolt Circle)
    val bowlRx = rx * 0.31f
    val bowlRy = ry * 0.31f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF1B222C), Color(0xFF2D3748)),
            center = center,
            radius = maxOf(bowlRx, bowlRy).coerceAtLeast(2f)
        ),
        topLeft = Offset(center.x - bowlRx, center.y - bowlRy),
        size = Size(bowlRx * 2f, bowlRy * 2f)
    )
    drawOval(
        color = Color(0xFFCBD5E1).copy(alpha = 0.70f),
        topLeft = Offset(center.x - bowlRx, center.y - bowlRy),
        size = Size(bowlRx * 2f, bowlRy * 2f),
        style = Stroke(width = (minR * 0.032f).coerceIn(0.7f, 1.8f))
    )
    val lugOuterR = (minR * 0.056f).coerceIn(1.0f, 3.0f)
    val lugCoreR = (minR * 0.036f).coerceIn(0.7f, 2.0f)
    for (i in 0 until 6) {
        val lugAngle = rotationRad + i * stepRad + (stepRad * 0.5f)
        val lugCenter = rimPt(0.228f, lugAngle)
        drawCircle(color = Color(0xFF0B0F14), radius = lugOuterR, center = lugCenter)
        drawCircle(color = Color(0xFFE2E8F0), radius = lugCoreR, center = lugCenter)
    }

    // 7. Genuine Haval Factory Center Hub Cap (gloss-black disc + chrome bezel + HAVAL badge bar)
    val capRx = rx * 0.145f
    val capRy = ry * 0.145f
    drawOval(
        color = Color(0xFF090C11),
        topLeft = Offset(center.x - capRx, center.y - capRy),
        size = Size(capRx * 2f, capRy * 2f)
    )
    drawOval(
        color = Color(0xFFF1F5F9).copy(alpha = 0.90f),
        topLeft = Offset(center.x - capRx, center.y - capRy),
        size = Size(capRx * 2f, capRy * 2f),
        style = Stroke(width = (minR * 0.030f).coerceIn(0.7f, 1.7f))
    )
    // Signature horizontal Haval center emblem bar (rotates cleanly with hub)
    val badgeHalf = 0.095f
    val bLeft = rimPt(badgeHalf, rotationRad + PI.toFloat())
    val bRight = rimPt(badgeHalf, rotationRad)
    drawLine(
        color = Color(0xFFF8FAFC),
        start = bLeft,
        end = bRight,
        strokeWidth = (minR * 0.042f).coerceIn(0.9f, 2.4f),
        cap = StrokeCap.Round
    )
}

/**
 * Pixel-calibrated DrawScope-only overlay drawn INSIDE the exact same graphicsLayer
 * as the car Image. All coordinates (u, v in 0..1) map strictly to the fitted car bitmap
 * rectangle, guaranteeing exact alignment with factory OEM Haval H9 alloy wheels,
 * headlights, night rear tail lamps, blazing boxy brake lamps, and boxy turn signals /
 * hazard flashers on any screen aspect ratio.
 */
@Composable
internal fun Photo360ReactiveOverlayCanvas(
    basePose: CarPhotoBasePose,
    isFlippedX: Boolean,
    intrinsicSize: Size,
    vehicleModelId: String,
    accentColor: Color,
    drivingState: ReactiveDrivingVisualState,
    motionClock: ReactiveCarMotionClock,
    modifier: Modifier = Modifier
) {
    val isHavalH9 = vehicleModelId == "haval_h9_2022" || vehicleModelId == "haval_h9_2026"
    if (!drivingState.effectsEnabled && !isHavalH9) return

    val context = LocalContext.current
    LaunchedEffect(vehicleModelId) {
        if (vehicleModelId == "haval_h9_2022") {
            OemHavalRimBitmapCache.ensureLoaded(context)
        }
    }
    val oemRimPhoto = if (vehicleModelId == "haval_h9_2022") {
        OemHavalRimBitmapCache.currentH92022Rim()
    } else {
        null
    }
    val reusableRimPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas

        val bounds = computeFittedBottomCenterBounds(
            containerWidth = w,
            containerHeight = h,
            intrinsicWidth = intrinsicSize.width,
            intrinsicHeight = intrinsicSize.height
        )
        if (bounds.width <= 4f || bounds.height <= 4f) return@Canvas

        fun imgPt(u: Float, v: Float): Offset = Offset(
            x = bounds.left + bounds.width * u,
            y = bounds.top + bounds.height * v
        )

        val unitScale = minOf(bounds.width, bounds.height)
        val effectsOn = drivingState.effectsEnabled
        val wheelAngle = if (effectsOn) motionClock.wheelPhaseRad.floatValue else 0f
        val roadPhase = motionClock.roadScrollPhase.floatValue
        val isMoving = effectsOn && drivingState.speedKmh > 0
        val brakeActive = effectsOn && drivingState.isBraking
        val brakePower = if (brakeActive) drivingState.brakeIntensity.coerceIn(0.68f, 1f) else 0f
        val headlightsOn = effectsOn && drivingState.headlightsOn
        val isHazard = effectsOn && drivingState.turnSignal == TurnSignalState.HAZARD
        val blinkOn = effectsOn && drivingState.turnSignal != TurnSignalState.NONE &&
            motionClock.blinkPhase.floatValue < 0.56f
        val leftBlink = blinkOn && (drivingState.turnSignal == TurnSignalState.LEFT || isHazard)
        val rightBlink = blinkOn && (drivingState.turnSignal == TurnSignalState.RIGHT || isHazard)

        val isH9New2026 = vehicleModelId == "haval_h9_2026"
        val isH9Classic2022 = vehicleModelId == "haval_h9_2022"

        // Determine whether the near side (facing viewer in unflipped base image) or far side is blinking
        val nearSideBlinking = when (basePose) {
            CarPhotoBasePose.FRONT_SIDE -> if (isFlippedX) rightBlink else leftBlink
            CarPhotoBasePose.SIDE -> if (isFlippedX) leftBlink else rightBlink
            CarPhotoBasePose.REAR_SIDE -> if (isFlippedX) leftBlink else rightBlink
            CarPhotoBasePose.FRONT, CarPhotoBasePose.REAR -> false
        }
        val farSideBlinking = when (basePose) {
            CarPhotoBasePose.FRONT_SIDE -> if (isFlippedX) leftBlink else rightBlink
            CarPhotoBasePose.REAR_SIDE -> if (isFlippedX) rightBlink else leftBlink
            CarPhotoBasePose.SIDE, CarPhotoBasePose.FRONT, CarPhotoBasePose.REAR -> false
        }

        // 1. Subtle speed streaks on the ground directly beneath the fitted car width
        if (isMoving) {
            val groundY = bounds.top + bounds.height * 0.96f
            val horizontalDir = when (basePose) {
                CarPhotoBasePose.SIDE, CarPhotoBasePose.REAR_SIDE -> -1f
                CarPhotoBasePose.FRONT_SIDE -> 1f
                CarPhotoBasePose.FRONT, CarPhotoBasePose.REAR -> 0f
            }
            for (i in 0..3) {
                val frac = ((i * 0.25f) + roadPhase) % 1f
                val alpha = (sin(frac * PI).toFloat() * 0.36f).coerceIn(0f, 0.36f)
                if (horizontalDir != 0f) {
                    val uStart = if (horizontalDir > 0f) (0.04f + frac * 0.84f) else (0.96f - frac * 0.84f)
                    val xStart = bounds.left + bounds.width * uStart
                    val len = bounds.width * 0.10f * horizontalDir
                    drawLine(
                        color = accentColor.copy(alpha = alpha),
                        start = Offset(xStart, groundY + (i % 2) * 3.dp.toPx()),
                        end = Offset(xStart + len, groundY + (i % 2) * 3.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                } else {
                    val spread = 0.14f + frac * 0.32f
                    val yPos = bounds.top + bounds.height * (0.90f + frac * 0.10f)
                    drawLine(
                        color = accentColor.copy(alpha = alpha),
                        start = Offset(bounds.left + bounds.width * (0.5f - spread), yPos),
                        end = Offset(bounds.left + bounds.width * (0.5f + spread), yPos),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 2. Authentic Factory OEM Haval H9 Alloy Wheels (always visible on Haval H9 + spins smoothly when moving)
        //    For other catalog models (Toyota/Kia/Jeep), show subtle translucent spinning alloy spokes only while driving.
        val shouldDrawOemHavalRims = isH9Classic2022 || (isH9New2026 && isMoving)
        if (shouldDrawOemHavalRims || isMoving) {
            val wheelSpecs: List<WheelOverlaySpec> = when (basePose) {
                CarPhotoBasePose.SIDE -> {
                    val rearU = if (isH9New2026) 0.232f else 0.258f
                    val frontU = if (isH9New2026) 0.816f else 0.822f
                    val vHub = if (isH9New2026) 0.768f else 0.774f
                    val rimH = if (isH9New2026) 0.122f else 0.118f
                    val rimW = (rimH * bounds.height) / bounds.width
                    listOf(
                        WheelOverlaySpec(rearU, vHub, rimW, rimH),
                        WheelOverlaySpec(frontU, vHub, rimW, rimH)
                    )
                }
                CarPhotoBasePose.FRONT_SIDE -> listOf(
                    WheelOverlaySpec(u = 0.556f, v = 0.774f, rxFracOfW = 0.044f, ryFracOfH = 0.120f),
                    WheelOverlaySpec(u = 0.922f, v = 0.692f, rxFracOfW = 0.027f, ryFracOfH = 0.090f)
                )
                CarPhotoBasePose.REAR_SIDE -> buildList {
                    add(WheelOverlaySpec(u = 0.552f, v = 0.785f, rxFracOfW = 0.044f, ryFracOfH = 0.118f))
                    add(WheelOverlaySpec(u = 0.928f, v = 0.735f, rxFracOfW = 0.027f, ryFracOfH = 0.094f))
                    if (isH9Classic2022) {
                        // Matching stationary OEM factory rim on the tailgate-mounted spare tire
                        add(WheelOverlaySpec(u = 0.146f, v = 0.398f, rxFracOfW = 0.052f, ryFracOfH = 0.124f, isSpareWheel = true))
                    }
                }
                CarPhotoBasePose.REAR -> if (isH9Classic2022) {
                    // Matching stationary OEM factory rim inside rear-mounted spare tire
                    val rimH = 0.132f
                    val rimW = (rimH * bounds.height) / bounds.width
                    listOf(
                        WheelOverlaySpec(u = 0.542f, v = 0.452f, rxFracOfW = rimW, ryFracOfH = rimH, isSpareWheel = true)
                    )
                } else {
                    emptyList()
                }
                CarPhotoBasePose.FRONT -> emptyList()
            }
            // In unflipped base image: SIDE & REAR_SIDE face RIGHT (clockwise = +1), FRONT_SIDE faces LEFT (-1)
            val spinDir = if (basePose == CarPhotoBasePose.FRONT_SIDE) -1f else 1f
            val motionBlurFrac = if (isMoving) ((drivingState.speedKmh - 42) / 120f).coerceIn(0f, 0.85f) else 0f

            for (ws in wheelSpecs) {
                val center = imgPt(ws.u, ws.v)
                val rx = (bounds.width * ws.rxFracOfW).coerceAtLeast(3f)
                val ry = (bounds.height * ws.ryFracOfH).coerceAtLeast(3f)
                val effectiveRot = if (ws.isSpareWheel) 0f else wheelAngle * spinDir

                if (shouldDrawOemHavalRims) {
                    drawOemHavalH9AlloyRim(
                        center = center,
                        rx = rx,
                        ry = ry,
                        rotationRad = effectiveRot,
                        is2026TurbineStyle = isH9New2026,
                        isSpareWheel = ws.isSpareWheel,
                        motionBlurFrac = if (ws.isSpareWheel) 0f else motionBlurFrac,
                        oemRimPhoto = oemRimPhoto,
                        scratchPath = reusableRimPath
                    )
                } else if (!ws.isSpareWheel) {
                    // Non-Haval models: subtle translucent alloy motion overlay while driving
                    drawOval(
                        color = Color(0xFFE2E8F0).copy(alpha = 0.30f),
                        topLeft = Offset(center.x - rx, center.y - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = (unitScale * 0.009f).coerceIn(1.2f, 2.4f))
                    )
                    val spokeCount = 6
                    val spokeWidth = (unitScale * 0.011f).coerceIn(1.3f, 2.8f)
                    for (s in 0 until spokeCount) {
                        val a = effectiveRot + s * ((2.0 * PI).toFloat() / spokeCount)
                        val end = Offset(
                            x = center.x + cos(a) * rx * 0.92f,
                            y = center.y + sin(a) * ry * 0.92f
                        )
                        drawLine(
                            color = Color(0xFFF1F5F9).copy(alpha = if (s % 2 == 0) 0.58f else 0.36f),
                            start = center,
                            end = end,
                            strokeWidth = spokeWidth,
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(
                        color = Color.White.copy(alpha = 0.48f),
                        radius = (minOf(rx, ry) * 0.16f).coerceIn(1.5f, 3.8f),
                        center = center
                    )
                }
            }
        }

        // 3. High-Intensity Night LED Headlights + DRL + Fog Lamps + Forward Beam Cone
        if (headlightsOn) {
            val headHaloR = (unitScale * 0.195f).coerceIn(22f, 58f)
            val fogHaloR = (unitScale * 0.105f).coerceIn(12f, 32f)
            when (basePose) {
                CarPhotoBasePose.FRONT -> {
                    val lampW = bounds.width * 0.118f
                    val lampH = bounds.height * 0.072f
                    drawSquareLampCluster(
                        center = imgPt(0.115f, 0.388f),
                        width = lampW,
                        height = lampH,
                        haloRadius = headHaloR,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        hotCenterColor = Color.White
                    )
                    drawSquareLampCluster(
                        center = imgPt(0.885f, 0.388f),
                        width = lampW,
                        height = lampH,
                        haloRadius = headHaloR,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        hotCenterColor = Color.White
                    )
                    // High-intensity LED DRL signature strips
                    val drlGlowW = (unitScale * 0.030f).coerceIn(3.5f, 8.5f)
                    val drlCoreW = (unitScale * 0.015f).coerceIn(2.0f, 4.4f)
                    for (pair in listOf(
                        imgPt(0.064f, 0.436f) to imgPt(0.200f, 0.448f),
                        imgPt(0.936f, 0.436f) to imgPt(0.800f, 0.448f)
                    )) {
                        drawLine(Color(0xFF93C5FD).copy(alpha = 0.72f), pair.first, pair.second, drlGlowW, StrokeCap.Round)
                        drawLine(Color.White, pair.first, pair.second, drlCoreW, StrokeCap.Round)
                    }
                    // Bright rounded-square fog lamps
                    val fogW = bounds.width * 0.056f
                    val fogH = bounds.height * 0.044f
                    drawSquareLampCluster(
                        center = imgPt(0.088f, 0.625f),
                        width = fogW,
                        height = fogH,
                        haloRadius = fogHaloR,
                        haloColor = Color(0xFFBAE6FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White
                    )
                    drawSquareLampCluster(
                        center = imgPt(0.912f, 0.625f),
                        width = fogW,
                        height = fogH,
                        haloRadius = fogHaloR,
                        haloColor = Color(0xFFBAE6FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White
                    )
                    // Luminous ground light pool in front of bumper
                    val floorCenter = imgPt(0.50f, 0.96f)
                    val floorRx = bounds.width * 0.68f
                    val floorRy = bounds.height * 0.10f
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFE0F2FE).copy(alpha = 0.44f),
                                Color(0xFF93C5FD).copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            center = floorCenter,
                            radius = floorRx.coerceAtLeast(1f)
                        ),
                        topLeft = Offset(floorCenter.x - floorRx, floorCenter.y - floorRy),
                        size = Size(floorRx * 2f, floorRy * 2f)
                    )
                }
                CarPhotoBasePose.FRONT_SIDE -> {
                    val nearOrigin = imgPt(0.385f, 0.405f)
                    // Strong forward-left headlight light pool on the ground
                    val beamPath = Path().apply {
                        moveTo(nearOrigin.x, nearOrigin.y)
                        lineTo(bounds.left - bounds.width * 0.22f, bounds.top + bounds.height * 0.62f)
                        lineTo(bounds.left - bounds.width * 0.16f, bounds.top + bounds.height * 0.99f)
                        lineTo(bounds.left + bounds.width * 0.36f, bounds.top + bounds.height * 0.96f)
                        close()
                    }
                    drawPath(
                        path = beamPath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color(0xFFE0F2FE).copy(alpha = 0.44f)),
                            startX = bounds.left - bounds.width * 0.22f,
                            endX = nearOrigin.x
                        )
                    )
                    drawSquareLampCluster(
                        center = nearOrigin,
                        width = bounds.width * 0.082f,
                        height = bounds.height * 0.068f,
                        haloRadius = headHaloR,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        hotCenterColor = Color.White
                    )
                    drawSquareLampCluster(
                        center = imgPt(0.042f, 0.400f),
                        width = bounds.width * 0.048f,
                        height = bounds.height * 0.056f,
                        haloRadius = headHaloR * 0.80f,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White
                    )
                    drawSquareLampCluster(
                        center = imgPt(0.382f, 0.620f),
                        width = bounds.width * 0.044f,
                        height = bounds.height * 0.040f,
                        haloRadius = fogHaloR,
                        haloColor = Color(0xFFBAE6FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White
                    )
                }
                CarPhotoBasePose.SIDE -> {
                    val headU = if (isH9New2026) 0.948f else 0.936f
                    val headV = if (isH9New2026) 0.490f else 0.428f
                    val origin = imgPt(headU, headV)
                    val beamLen = bounds.width * 0.34f
                    // Wide soft outer LED beam cone
                    val outerBeam = Path().apply {
                        moveTo(origin.x, origin.y - unitScale * 0.032f)
                        lineTo(origin.x + beamLen, origin.y - unitScale * 0.20f)
                        lineTo(origin.x + beamLen, bounds.top + bounds.height * 0.99f)
                        lineTo(origin.x, origin.y + unitScale * 0.055f)
                        close()
                    }
                    drawPath(
                        path = outerBeam,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFE0F2FE).copy(alpha = 0.56f),
                                Color(0xFF93C5FD).copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            startX = origin.x,
                            endX = origin.x + beamLen
                        )
                    )
                    // Bright inner focused beam core
                    val innerBeam = Path().apply {
                        moveTo(origin.x, origin.y - unitScale * 0.014f)
                        lineTo(origin.x + beamLen * 0.78f, origin.y - unitScale * 0.06f)
                        lineTo(origin.x + beamLen * 0.78f, bounds.top + bounds.height * 0.88f)
                        lineTo(origin.x, origin.y + unitScale * 0.025f)
                        close()
                    }
                    drawPath(
                        path = innerBeam,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.52f), Color.Transparent),
                            startX = origin.x,
                            endX = origin.x + beamLen * 0.78f
                        )
                    )
                    drawSquareLampCluster(
                        center = origin,
                        width = bounds.width * 0.044f,
                        height = bounds.height * 0.072f,
                        haloRadius = headHaloR * 0.92f,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        hotCenterColor = Color.White
                    )
                }
                CarPhotoBasePose.REAR_SIDE, CarPhotoBasePose.REAR -> Unit
            }
        }

        // 4. Rear Taillights: Active with Night Headlights (running lights) AND Blazing Maximum-Brightness Brakes
        if (headlightsOn || brakeActive) {
            val isFullBrake = brakeActive
            val tailAlpha = if (isFullBrake) 1.0f else 0.80f
            val tailHaloColor = if (isFullBrake) Color(0xFFFF0033) else Color(0xFFFF1744)
            val tailBodyColor = if (isFullBrake) Color(0xFFFF1744) else Color(0xFFE10028)
            val tailCoreColor = if (isFullBrake) Color(0xFFFF7A8A) else Color(0xFFFF5252)
            val tailHotColor = if (isFullBrake) Color(0xFFFFEBEE) else null
            val tailHaloScale = if (isFullBrake) (0.165f + 0.055f * brakePower) else 0.115f
            val tailHaloR = (unitScale * tailHaloScale).coerceIn(16f, 54f)
            val pillarStroke = (unitScale * if (isFullBrake) 0.028f else 0.020f).coerceIn(2.6f, 8.2f)

            fun drawUpperTailPillar(topPt: Offset, botPt: Offset) {
                drawLine(
                    color = tailHaloColor.copy(alpha = (if (isFullBrake) 0.72f else 0.45f) * tailAlpha),
                    start = topPt,
                    end = botPt,
                    strokeWidth = pillarStroke * 2.2f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = tailBodyColor.copy(alpha = 0.96f * tailAlpha),
                    start = topPt,
                    end = botPt,
                    strokeWidth = pillarStroke,
                    cap = StrokeCap.Round
                )
                if (isFullBrake) {
                    drawLine(
                        color = Color(0xFFFFCDD2).copy(alpha = 0.85f),
                        start = topPt,
                        end = botPt,
                        strokeWidth = pillarStroke * 0.42f,
                        cap = StrokeCap.Round
                    )
                }
            }

            when (basePose) {
                CarPhotoBasePose.REAR -> {
                    if (isH9New2026) {
                        // H9 2026: Twin stacked rounded-square LED taillight cubes per side
                        val cubeW = bounds.width * 0.064f
                        val cubeH = bounds.height * 0.074f
                        for (sideU in listOf(0.094f, 0.906f)) {
                            drawSquareLampCluster(
                                center = imgPt(sideU, 0.402f),
                                width = cubeW,
                                height = cubeH,
                                haloRadius = tailHaloR,
                                haloColor = tailHaloColor,
                                bodyColor = tailBodyColor,
                                coreColor = tailCoreColor,
                                hotCenterColor = tailHotColor,
                                alphaMultiplier = tailAlpha
                            )
                            drawSquareLampCluster(
                                center = imgPt(sideU, 0.502f),
                                width = cubeW,
                                height = cubeH,
                                haloRadius = tailHaloR * 0.92f,
                                haloColor = tailHaloColor,
                                bodyColor = tailBodyColor,
                                coreColor = tailCoreColor,
                                hotCenterColor = tailHotColor,
                                alphaMultiplier = tailAlpha
                            )
                        }
                    } else {
                        // H9 2022: Boxy rounded-square lower/mid taillight housing + upper red LED pillar
                        val sqW = bounds.width * 0.072f
                        val sqH = bounds.height * 0.118f
                        drawUpperTailPillar(imgPt(0.142f, 0.195f), imgPt(0.106f, 0.345f))
                        drawUpperTailPillar(imgPt(0.858f, 0.195f), imgPt(0.894f, 0.345f))
                        drawSquareLampCluster(
                            center = imgPt(0.096f, 0.415f),
                            width = sqW,
                            height = sqH,
                            haloRadius = tailHaloR,
                            haloColor = tailHaloColor,
                            bodyColor = tailBodyColor,
                            coreColor = tailCoreColor,
                            hotCenterColor = tailHotColor,
                            alphaMultiplier = tailAlpha
                        )
                        drawSquareLampCluster(
                            center = imgPt(0.904f, 0.415f),
                            width = sqW,
                            height = sqH,
                            haloRadius = tailHaloR,
                            haloColor = tailHaloColor,
                            bodyColor = tailBodyColor,
                            coreColor = tailCoreColor,
                            hotCenterColor = tailHotColor,
                            alphaMultiplier = tailAlpha
                        )
                    }
                    // Blazing 3rd high-mount brake light under rear spoiler (only on braking)
                    if (isFullBrake) {
                        val hmStart = imgPt(0.395f, 0.084f)
                        val hmEnd = imgPt(0.605f, 0.084f)
                        val hmW = (unitScale * 0.022f).coerceIn(2.6f, 6.2f)
                        drawLine(Color(0xFFFF0033).copy(alpha = 0.65f), hmStart, hmEnd, hmW * 2.6f, StrokeCap.Round)
                        drawLine(Color(0xFFFF1744), hmStart, hmEnd, hmW, StrokeCap.Round)
                        drawLine(Color(0xFFFFCDD2), hmStart, hmEnd, hmW * 0.42f, StrokeCap.Round)
                    }
                    // Crimson light reflection directly beneath rear bumper (matched to car width)
                    val rx = bounds.width * if (isFullBrake) 0.68f else 0.56f
                    val ry = bounds.height * if (isFullBrake) 0.105f else 0.075f
                    val floorPt = imgPt(0.50f, 0.96f)
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF1744).copy(alpha = if (isFullBrake) 0.58f else 0.30f),
                                Color(0xFFFF0033).copy(alpha = if (isFullBrake) 0.24f else 0.10f),
                                Color.Transparent
                            ),
                            center = floorPt,
                            radius = rx.coerceAtLeast(1f)
                        ),
                        topLeft = Offset(floorPt.x - rx, floorPt.y - ry),
                        size = Size(rx * 2f, ry * 2f)
                    )
                }
                CarPhotoBasePose.REAR_SIDE -> {
                    // Near-side boxy taillight block + upper pillar + far-side boxy taillight block
                    if (!isH9New2026) {
                        drawUpperTailPillar(imgPt(0.362f, 0.165f), imgPt(0.354f, 0.315f))
                        drawUpperTailPillar(imgPt(0.076f, 0.205f), imgPt(0.044f, 0.325f))
                    }
                    drawSquareLampCluster(
                        center = imgPt(0.348f, 0.382f),
                        width = bounds.width * 0.056f,
                        height = bounds.height * 0.114f,
                        haloRadius = tailHaloR,
                        haloColor = tailHaloColor,
                        bodyColor = tailBodyColor,
                        coreColor = tailCoreColor,
                        hotCenterColor = tailHotColor,
                        alphaMultiplier = tailAlpha
                    )
                    drawSquareLampCluster(
                        center = imgPt(0.038f, 0.390f),
                        width = bounds.width * 0.042f,
                        height = bounds.height * 0.105f,
                        haloRadius = tailHaloR * 0.88f,
                        haloColor = tailHaloColor,
                        bodyColor = tailBodyColor,
                        coreColor = tailCoreColor,
                        hotCenterColor = tailHotColor,
                        alphaMultiplier = tailAlpha
                    )
                    if (isFullBrake) {
                        val hmStart = imgPt(0.158f, 0.072f)
                        val hmEnd = imgPt(0.248f, 0.062f)
                        val hmW = (unitScale * 0.019f).coerceIn(2.2f, 5.2f)
                        drawLine(Color(0xFFFF0033).copy(alpha = 0.60f), hmStart, hmEnd, hmW * 2.5f, StrokeCap.Round)
                        drawLine(Color(0xFFFF1744), hmStart, hmEnd, hmW, StrokeCap.Round)
                        drawLine(Color(0xFFFFCDD2), hmStart, hmEnd, hmW * 0.42f, StrokeCap.Round)
                    }
                    val rx = bounds.width * if (isFullBrake) 0.36f else 0.28f
                    val ry = bounds.height * if (isFullBrake) 0.095f else 0.070f
                    val floorPt = imgPt(0.22f, 0.92f)
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF1744).copy(alpha = if (isFullBrake) 0.54f else 0.26f),
                                Color.Transparent
                            ),
                            center = floorPt,
                            radius = rx.coerceAtLeast(1f)
                        ),
                        topLeft = Offset(floorPt.x - rx, floorPt.y - ry),
                        size = Size(rx * 2f, ry * 2f)
                    )
                }
                CarPhotoBasePose.SIDE -> {
                    val midU = if (isH9New2026) 0.066f else 0.082f
                    val midV = if (isH9New2026) 0.435f else 0.382f
                    if (!isH9New2026) {
                        drawUpperTailPillar(imgPt(0.114f, 0.188f), imgPt(0.090f, 0.315f))
                    }
                    drawSquareLampCluster(
                        center = imgPt(midU, midV),
                        width = bounds.width * 0.042f,
                        height = bounds.height * 0.112f,
                        haloRadius = tailHaloR * 0.90f,
                        haloColor = tailHaloColor,
                        bodyColor = tailBodyColor,
                        coreColor = tailCoreColor,
                        hotCenterColor = tailHotColor,
                        alphaMultiplier = tailAlpha
                    )
                }
                CarPhotoBasePose.FRONT_SIDE -> {
                    drawSquareLampCluster(
                        center = imgPt(0.968f, 0.290f),
                        width = bounds.width * 0.028f,
                        height = bounds.height * 0.068f,
                        haloRadius = tailHaloR * 0.58f,
                        haloColor = tailHaloColor,
                        bodyColor = tailBodyColor,
                        coreColor = tailCoreColor,
                        hotCenterColor = tailHotColor,
                        alphaMultiplier = tailAlpha * 0.85f
                    )
                }
                CarPhotoBasePose.FRONT -> Unit
            }
        }

        // 5. High-Intensity Boxy / Rounded-Square Amber Turn Signals & Hazard Flashers (LEFT, RIGHT, HAZARD)
        if (leftBlink || rightBlink) {
            val sigHaloR = (unitScale * 0.145f).coerceIn(16f, 46f)
            val mirrorHaloR = (unitScale * 0.082f).coerceIn(10f, 26f)
            val amberHalo = Color(0xFFFF6D00)
            val amberBody = Color(0xFFFF9100)
            val amberCore = Color(0xFFFFD54F)
            val amberHot = Color(0xFFFFF8E1)

            fun drawLampTurnSignal(pt: Offset, wPx: Float, hPx: Float, haloPx: Float = sigHaloR) {
                drawSquareLampCluster(
                    center = pt,
                    width = wPx,
                    height = hPx,
                    haloRadius = haloPx,
                    haloColor = amberHalo,
                    bodyColor = amberBody,
                    coreColor = amberCore,
                    hotCenterColor = amberHot
                )
            }

            fun drawMirrorRepeater(pt: Offset) {
                drawSquareLampCluster(
                    center = pt,
                    width = (unitScale * 0.056f).coerceIn(6f, 16f),
                    height = (unitScale * 0.026f).coerceIn(3f, 8f),
                    haloRadius = mirrorHaloR,
                    haloColor = amberHalo,
                    bodyColor = amberBody,
                    coreColor = amberCore,
                    hotCenterColor = amberHot
                )
            }

            when (basePose) {
                CarPhotoBasePose.FRONT -> {
                    val lampW = bounds.width * 0.078f
                    val lampH = bounds.height * 0.058f
                    if (rightBlink) {
                        drawLampTurnSignal(imgPt(0.158f, 0.395f), lampW, lampH)
                        drawMirrorRepeater(imgPt(0.045f, 0.252f))
                    }
                    if (leftBlink) {
                        drawLampTurnSignal(imgPt(0.842f, 0.395f), lampW, lampH)
                        drawMirrorRepeater(imgPt(0.955f, 0.252f))
                    }
                }
                CarPhotoBasePose.REAR -> {
                    val lampW = bounds.width * 0.068f
                    val lampH = bounds.height * 0.074f
                    val sigV = if (isH9New2026) 0.495f else 0.454f
                    if (leftBlink) {
                        drawLampTurnSignal(imgPt(0.096f, sigV), lampW, lampH)
                    }
                    if (rightBlink) {
                        drawLampTurnSignal(imgPt(0.904f, sigV), lampW, lampH)
                    }
                }
                CarPhotoBasePose.FRONT_SIDE -> {
                    if (nearSideBlinking) {
                        drawLampTurnSignal(imgPt(0.355f, 0.412f), bounds.width * 0.068f, bounds.height * 0.058f)
                        drawMirrorRepeater(imgPt(0.708f, 0.258f))
                    }
                    if (farSideBlinking) {
                        drawLampTurnSignal(imgPt(0.042f, 0.402f), bounds.width * 0.044f, bounds.height * 0.052f, sigHaloR * 0.85f)
                    }
                }
                CarPhotoBasePose.SIDE -> {
                    if (nearSideBlinking) {
                        val headU = if (isH9New2026) 0.946f else 0.930f
                        val headV = if (isH9New2026) 0.505f else 0.445f
                        val mirrorU = if (isH9New2026) 0.648f else 0.675f
                        val mirrorV = if (isH9New2026) 0.315f else 0.305f
                        val tailU = if (isH9New2026) 0.066f else 0.078f
                        val tailV = if (isH9New2026) 0.475f else 0.432f
                        drawLampTurnSignal(imgPt(headU, headV), bounds.width * 0.040f, bounds.height * 0.062f, sigHaloR * 0.90f)
                        drawMirrorRepeater(imgPt(mirrorU, mirrorV))
                        drawLampTurnSignal(imgPt(tailU, tailV), bounds.width * 0.038f, bounds.height * 0.068f, sigHaloR * 0.90f)
                    }
                }
                CarPhotoBasePose.REAR_SIDE -> {
                    if (nearSideBlinking) {
                        drawLampTurnSignal(imgPt(0.344f, 0.432f), bounds.width * 0.054f, bounds.height * 0.072f)
                        drawMirrorRepeater(imgPt(0.858f, 0.338f))
                    }
                    if (farSideBlinking) {
                        drawLampTurnSignal(imgPt(0.036f, 0.432f), bounds.width * 0.040f, bounds.height * 0.068f, sigHaloR * 0.85f)
                    }
                }
            }
        }
    }
}
