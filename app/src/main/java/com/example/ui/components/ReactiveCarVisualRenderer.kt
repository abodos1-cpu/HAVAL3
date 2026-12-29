package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
    drivingState: ReactiveDrivingVisualState,
    speedKmhProvider: () -> Int = { drivingState.speedKmh }
): ReactiveCarMotionClock {
    val wheelPhase = remember { mutableFloatStateOf(0f) }
    val roadPhase = remember { mutableFloatStateOf(0f) }
    val blinkPhase = remember { mutableFloatStateOf(0f) }
    val clock = remember { ReactiveCarMotionClock(wheelPhase, roadPhase, blinkPhase) }

    val currentSpeedProvider by rememberUpdatedState(speedKmhProvider)
    val hasTurnSignal = drivingState.turnSignal != TurnSignalState.NONE
    val isMoving by remember(drivingState.effectsEnabled) {
        derivedStateOf { drivingState.effectsEnabled && currentSpeedProvider() > 0 }
    }
    val shouldRunLoop = drivingState.effectsEnabled && (isMoving || hasTurnSignal)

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
                    val curSpeed = currentSpeedProvider()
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
 * Draws a photorealistic automotive lamp tailored to each vehicle's true factory optical silhouette:
 * - Soft feathered radial atmospheric bloom (no harsh flat outer box edges)
 * - Housing-fitted optical lens geometry per [LampShape] (round LED halo rings, twin hollow square
 *   cubes, sculpted vertical C-bars, sleek wraparound wing lenses, dual-projector swept headlamps,
 *   circular bumper projectors, or slim tapered LED blades)
 * - Zero per-frame Path allocations via caller-supplied [scratchPath].
 */
private fun DrawScope.drawRealisticAutomotiveLamp(
    center: Offset,
    width: Float,
    height: Float,
    shape: LampShape,
    haloRadius: Float,
    haloColor: Color,
    bodyColor: Color,
    coreColor: Color,
    hotCenterColor: Color? = null,
    alphaMultiplier: Float = 1f,
    scratchPath: Path
) {
    val safeW = width.coerceAtLeast(4f)
    val safeH = height.coerceAtLeast(4f)
    val halfW = safeW * 0.5f
    val halfH = safeH * 0.5f
    val safeHalo = haloRadius.coerceAtLeast(maxOf(safeW, safeH) * 1.12f)
    val alpha = alphaMultiplier.coerceIn(0f, 1f)
    val minDim = minOf(safeW, safeH)

    // 1. Soft atmospheric radial bloom (smooth falloff, zero rectangular artifact)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                haloColor.copy(alpha = 0.62f * alpha),
                haloColor.copy(alpha = 0.28f * alpha),
                haloColor.copy(alpha = 0.08f * alpha),
                Color.Transparent
            ),
            center = center,
            radius = safeHalo
        ),
        radius = safeHalo,
        center = center
    )

    when (shape) {
        LampShape.ROUND_PROJECTOR -> {
            // Circular optical lens (fog lamps, Jeep mid projectors, far-side projector optics)
            val outerRx = halfW * 1.18f
            val outerRy = halfH * 1.18f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        bodyColor.copy(alpha = 0.90f * alpha),
                        haloColor.copy(alpha = 0.48f * alpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxOf(outerRx, outerRy).coerceAtLeast(2f)
                ),
                topLeft = Offset(center.x - outerRx, center.y - outerRy),
                size = Size(outerRx * 2f, outerRy * 2f)
            )
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (hotCenterColor ?: coreColor).copy(alpha = 0.98f * alpha),
                        coreColor.copy(alpha = 0.92f * alpha),
                        bodyColor.copy(alpha = 0.78f * alpha),
                        haloColor.copy(alpha = 0.22f * alpha)
                    ),
                    center = center,
                    radius = maxOf(halfW, halfH).coerceAtLeast(2f)
                ),
                topLeft = Offset(center.x - halfW, center.y - halfH),
                size = Size(safeW, safeH)
            )
        }

        LampShape.ROUND_HALO_RING -> {
            // Haval H9 2026 signature round LED halo ring + dual inner horizontal LED bars
            val ringRx = halfW * 0.88f
            val ringRy = halfH * 0.88f
            val ringStroke = (minDim * 0.145f).coerceIn(1.6f, 5.2f)

            // Soft interior bowl illumination
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.42f * alpha),
                        bodyColor.copy(alpha = 0.24f * alpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxOf(ringRx, ringRy).coerceAtLeast(2f)
                ),
                topLeft = Offset(center.x - ringRx, center.y - ringRy),
                size = Size(ringRx * 2f, ringRy * 2f)
            )
            // Outer ring bloom
            drawOval(
                color = haloColor.copy(alpha = 0.62f * alpha),
                topLeft = Offset(center.x - ringRx, center.y - ringRy),
                size = Size(ringRx * 2f, ringRy * 2f),
                style = Stroke(width = ringStroke * 2.2f)
            )
            // Crisp saturated LED halo ring
            drawOval(
                color = bodyColor.copy(alpha = 0.96f * alpha),
                topLeft = Offset(center.x - ringRx, center.y - ringRy),
                size = Size(ringRx * 2f, ringRy * 2f),
                style = Stroke(width = ringStroke)
            )
            // Razor-sharp core filament
            drawOval(
                color = (hotCenterColor ?: coreColor).copy(alpha = 0.96f * alpha),
                topLeft = Offset(center.x - ringRx, center.y - ringRy),
                size = Size(ringRx * 2f, ringRy * 2f),
                style = Stroke(width = (ringStroke * 0.46f).coerceAtLeast(0.9f))
            )
            // Dual horizontal inner LED blades inside the circular bezel
            val barHalfW = ringRx * 0.68f
            val barOffY = ringRy * 0.22f
            val barStroke = (ringStroke * 0.85f).coerceIn(1.2f, 3.8f)
            for (dy in listOf(-barOffY, barOffY)) {
                val p1 = Offset(center.x - barHalfW, center.y + dy)
                val p2 = Offset(center.x + barHalfW, center.y + dy)
                drawLine(haloColor.copy(alpha = 0.50f * alpha), p1, p2, barStroke * 1.9f, StrokeCap.Round)
                drawLine((hotCenterColor ?: coreColor).copy(alpha = 0.95f * alpha), p1, p2, barStroke, StrokeCap.Round)
            }
        }

        LampShape.HOLLOW_SQUARE_RING -> {
            // Haval H9 2026 twin stacked rounded-square LED taillight rings
            val corner = CornerRadius(minDim * 0.28f)
            val tubeW = (minDim * 0.22f).coerceIn(1.8f, 5.4f)
            val innerFillAlpha = if (hotCenterColor != null) 0.56f else 0.26f

            // Translucent glowing lens center (intensifies under full braking)
            drawRoundRect(
                color = bodyColor.copy(alpha = innerFillAlpha * alpha),
                topLeft = Offset(center.x - halfW, center.y - halfH),
                size = Size(safeW, safeH),
                cornerRadius = corner
            )
            // Soft outer halo on the square LED light-guide frame
            drawRoundRect(
                color = haloColor.copy(alpha = 0.60f * alpha),
                topLeft = Offset(center.x - halfW, center.y - halfH),
                size = Size(safeW, safeH),
                cornerRadius = corner,
                style = Stroke(width = tubeW * 2.1f)
            )
            // Crisp LED light-guide perimeter
            drawRoundRect(
                color = bodyColor.copy(alpha = 0.98f * alpha),
                topLeft = Offset(center.x - halfW, center.y - halfH),
                size = Size(safeW, safeH),
                cornerRadius = corner,
                style = Stroke(width = tubeW)
            )
            // Luminous inner filament core
            drawRoundRect(
                color = (hotCenterColor ?: coreColor).copy(alpha = 0.94f * alpha),
                topLeft = Offset(center.x - halfW, center.y - halfH),
                size = Size(safeW, safeH),
                cornerRadius = corner,
                style = Stroke(width = (tubeW * 0.45f).coerceAtLeast(1.0f))
            )
        }

        LampShape.VERTICAL_C_BAR -> {
            // Haval H9 2022 & Toyota Prado sculpted vertical SUV taillight cluster
            scratchPath.reset()
            scratchPath.moveTo(center.x - halfW * 0.68f, center.y - halfH)
            scratchPath.lineTo(center.x + halfW * 0.68f, center.y - halfH)
            scratchPath.lineTo(center.x + halfW, center.y + halfH * 0.28f)
            scratchPath.lineTo(center.x + halfW * 0.86f, center.y + halfH)
            scratchPath.lineTo(center.x - halfW * 0.86f, center.y + halfH)
            scratchPath.lineTo(center.x - halfW, center.y + halfH * 0.28f)
            scratchPath.close()

            drawPath(
                path = scratchPath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.92f * alpha),
                        bodyColor.copy(alpha = 0.84f * alpha),
                        haloColor.copy(alpha = 0.44f * alpha)
                    ),
                    center = center,
                    radius = maxOf(halfW, halfH) * 1.15f
                )
            )
            // Bright perimeter LED signature tube
            val tubeW = (minDim * 0.19f).coerceIn(1.5f, 4.4f)
            drawPath(
                path = scratchPath,
                color = coreColor.copy(alpha = 0.88f * alpha),
                style = Stroke(width = tubeW)
            )
            if (hotCenterColor != null) {
                val hotW = safeW * 0.42f
                val hotH = safeH * 0.56f
                drawRoundRect(
                    color = hotCenterColor.copy(alpha = 0.86f * alpha),
                    topLeft = Offset(center.x - hotW * 0.5f, center.y - hotH * 0.5f),
                    size = Size(hotW, hotH),
                    cornerRadius = CornerRadius(hotW * 0.45f)
                )
            }
        }

        LampShape.SLEEK_WING_LEFT, LampShape.SLEEK_WING_RIGHT -> {
            // Jeep Cherokee & Kia Optima tapered horizontal wraparound wing taillights / sleek lamps
            val isLeftOutboard = shape == LampShape.SLEEK_WING_LEFT
            val outerX = if (isLeftOutboard) center.x - halfW else center.x + halfW
            val innerX = if (isLeftOutboard) center.x + halfW else center.x - halfW
            val midX = center.x + (if (isLeftOutboard) -halfW * 0.12f else halfW * 0.12f)

            scratchPath.reset()
            scratchPath.moveTo(outerX, center.y - halfH * 0.92f)
            scratchPath.lineTo(midX, center.y - halfH * 0.86f)
            scratchPath.lineTo(innerX, center.y - halfH * 0.44f)
            scratchPath.lineTo(innerX, center.y + halfH * 0.42f)
            scratchPath.lineTo(midX, center.y + halfH * 0.86f)
            scratchPath.lineTo(outerX, center.y + halfH * 0.78f)
            scratchPath.close()

            // Soft feathered interior lens illumination (translucent so real photo lens detail breathes through)
            drawPath(
                path = scratchPath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        bodyColor.copy(alpha = (if (hotCenterColor != null) 0.86f else 0.58f) * alpha),
                        bodyColor.copy(alpha = (if (hotCenterColor != null) 0.66f else 0.36f) * alpha),
                        haloColor.copy(alpha = 0.24f * alpha)
                    ),
                    center = center,
                    radius = maxOf(halfW, halfH) * 1.15f
                )
            )
            // Signature glowing LED perimeter light-guide around the wing
            val guideW = (minDim * 0.22f).coerceIn(1.6f, 4.6f)
            drawPath(
                path = scratchPath,
                color = haloColor.copy(alpha = 0.52f * alpha),
                style = Stroke(width = guideW * 1.9f)
            )
            drawPath(
                path = scratchPath,
                color = bodyColor.copy(alpha = 0.96f * alpha),
                style = Stroke(width = guideW)
            )
            drawPath(
                path = scratchPath,
                color = (hotCenterColor ?: coreColor).copy(alpha = 0.90f * alpha),
                style = Stroke(width = (guideW * 0.44f).coerceAtLeast(0.9f))
            )
            // Focused luminous inner strip when braking or flashing
            if (hotCenterColor != null) {
                val stripStart = Offset(center.x - halfW * 0.56f, center.y)
                val stripEnd = Offset(center.x + halfW * 0.56f, center.y)
                drawLine(
                    color = hotCenterColor.copy(alpha = 0.85f * alpha),
                    start = stripStart,
                    end = stripEnd,
                    strokeWidth = (safeH * 0.24f).coerceIn(1.5f, 4.8f),
                    cap = StrokeCap.Round
                )
            }
        }

        LampShape.SWEPT_HEADLAMP_LEFT, LampShape.SWEPT_HEADLAMP_RIGHT -> {
            // Realistic multi-optics swept headlamp (H9 2022, Prado 2014/2012, Kia Optima)
            val isLeftOutboard = shape == LampShape.SWEPT_HEADLAMP_LEFT
            val outerX = if (isLeftOutboard) center.x - halfW else center.x + halfW
            val innerX = if (isLeftOutboard) center.x + halfW else center.x - halfW

            scratchPath.reset()
            scratchPath.moveTo(outerX, center.y - halfH * 0.95f)
            scratchPath.lineTo(innerX, center.y - halfH * 0.50f)
            scratchPath.lineTo(innerX, center.y + halfH * 0.72f)
            scratchPath.lineTo(outerX, center.y + halfH * 0.95f)
            scratchPath.close()

            // Soft feathered housing light wash
            drawPath(
                path = scratchPath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        bodyColor.copy(alpha = 0.78f * alpha),
                        haloColor.copy(alpha = 0.42f * alpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxOf(halfW, halfH) * 1.18f
                )
            )

            // Primary circular projector lens (outboard side of headlamp)
            val projCenter = Offset(
                x = center.x + (if (isLeftOutboard) -halfW * 0.24f else halfW * 0.24f),
                y = center.y - halfH * 0.04f
            )
            val projRx = (safeW * 0.28f).coerceAtLeast(3f)
            val projRy = (safeH * 0.42f).coerceAtLeast(3f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (hotCenterColor ?: coreColor).copy(alpha = 0.98f * alpha),
                        coreColor.copy(alpha = 0.92f * alpha),
                        bodyColor.copy(alpha = 0.58f * alpha),
                        Color.Transparent
                    ),
                    center = projCenter,
                    radius = maxOf(projRx, projRy) * 1.35f
                ),
                topLeft = Offset(projCenter.x - projRx * 1.25f, projCenter.y - projRy * 1.25f),
                size = Size(projRx * 2.5f, projRy * 2.5f)
            )

            // Secondary inner high-beam reflector optic
            val secCenter = Offset(
                x = center.x + (if (isLeftOutboard) halfW * 0.32f else -halfW * 0.32f),
                y = center.y + halfH * 0.06f
            )
            val secRx = projRx * 0.78f
            val secRy = projRy * 0.78f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.88f * alpha),
                        bodyColor.copy(alpha = 0.48f * alpha),
                        Color.Transparent
                    ),
                    center = secCenter,
                    radius = maxOf(secRx, secRy) * 1.25f
                ),
                topLeft = Offset(secCenter.x - secRx * 1.2f, secCenter.y - secRy * 1.2f),
                size = Size(secRx * 2.4f, secRy * 2.4f)
            )

            // Subtle photographic horizontal lens flare streak across primary projector
            val flareHalf = safeW * 0.62f
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.72f * alpha),
                        Color.Transparent
                    ),
                    startX = projCenter.x - flareHalf,
                    endX = projCenter.x + flareHalf
                ),
                start = Offset(projCenter.x - flareHalf, projCenter.y),
                end = Offset(projCenter.x + flareHalf, projCenter.y),
                strokeWidth = (safeH * 0.14f).coerceIn(1.2f, 3.2f),
                cap = StrokeCap.Round
            )
        }

        LampShape.SLIM_LED_STRIP -> {
            // Crisp tapered LED blade (turn signals, mirror repeaters, slim LED fog bars)
            val pillCorner = CornerRadius(minDim * 0.48f)
            drawRoundRect(
                color = haloColor.copy(alpha = 0.44f * alpha),
                topLeft = Offset(center.x - halfW * 1.16f, center.y - halfH * 1.22f),
                size = Size(safeW * 1.16f, safeH * 1.22f),
                cornerRadius = CornerRadius(minDim * 0.55f)
            )
            drawRoundRect(
                color = bodyColor.copy(alpha = 0.96f * alpha),
                topLeft = Offset(center.x - halfW, center.y - halfH),
                size = Size(safeW, safeH),
                cornerRadius = pillCorner
            )
            val coreW = safeW * 0.72f
            val coreH = safeH * 0.54f
            drawRoundRect(
                color = (hotCenterColor ?: coreColor).copy(alpha = 0.96f * alpha),
                topLeft = Offset(center.x - coreW * 0.5f, center.y - coreH * 0.5f),
                size = Size(coreW, coreH),
                cornerRadius = CornerRadius(minOf(coreW, coreH) * 0.48f)
            )
        }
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


/**
 * Renders a brand-accurate opaque spinning alloy wheel in perspective-matched elliptical
 * coordinates (rx, ry):
 * - Subtle rotating tire-sidewall tread ticks outside the rim while rolling
 * - Deep charcoal inner barrel + stationary ventilated steel brake disc & caliper visible through
 *   the spoke openings (completely replaces the static photo rim so motion looks genuinely real)
 * - Authentic brand-specific rotating alloy spokes (real OEM photo for Haval H9 2022, 6-blade
 *   turbine for H9 2026, 12-spoke bright silver for Toyota Prado, 5-Y-spoke for Jeep Cherokee,
 *   10-spoke gunmetal/diamond-cut sport for Kia Optima)
 * - Natural tire-bead edge contact shadow & subtle speed-synced metallic sheen
 * Zero per-frame Path allocations via caller-supplied scratchPath.
 */
private fun DrawScope.drawRealisticSpinningAlloyWheel(
    center: Offset,
    rx: Float,
    ry: Float,
    rotationRad: Float,
    rimStyle: VehicleWheelRimStyle,
    isSpareWheel: Boolean,
    isRolling: Boolean,
    motionBlurFrac: Float,
    oemRimPhoto: ImageBitmap?,
    scratchPath: Path
) {
    val minR = minOf(rx, ry).coerceAtLeast(3f)

    fun rimPt(rNorm: Float, angleRad: Float): Offset = Offset(
        x = center.x + cos(angleRad) * rx * rNorm,
        y = center.y + sin(angleRad) * ry * rNorm
    )

    // 0. Subtle rotating rubber tire-sidewall tread cues outside the rim when driving
    if (isRolling && !isSpareWheel) {
        val treadTickCount = 12
        val treadStep = (2.0 * PI / treadTickCount).toFloat()
        val treadStroke = (minR * 0.048f).coerceIn(0.9f, 2.2f)
        for (t in 0 until treadTickCount) {
            val a = rotationRad + t * treadStep
            val pInner = rimPt(1.04f, a)
            val pOuter = rimPt(1.19f, a)
            drawLine(
                color = if (t % 2 == 0) {
                    Color(0xFF94A3B8).copy(alpha = 0.14f)
                } else {
                    Color(0xFF0A0D12).copy(alpha = 0.26f)
                },
                start = pInner,
                end = pOuter,
                strokeWidth = treadStroke,
                cap = StrokeCap.Round
            )
        }
    }

    // 1. Deep gloss-black / charcoal inner wheel barrel (cleanly covers static photo rim)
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
    if (rimStyle == VehicleWheelRimStyle.HAVAL_H9_2022_OEM_PHOTO && oemRimPhoto != null) {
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

    // Brand-Specific Rotating Studio-Lit Metallic Alloy Spokes (natural satin aluminum, zero harsh wireframe lines)
    val silverFaceBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFD5DCE6),
            Color(0xFFA6B2C2),
            Color(0xFF727F90),
            Color(0xFFBDC7D4)
        ),
        start = Offset(center.x - rx, center.y - ry),
        end = Offset(center.x + rx, center.y + ry)
    )
    val brightSilverBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFDFE6EF),
            Color(0xFFB5C0CE),
            Color(0xFF8390A2),
            Color(0xFFC8D2DE)
        ),
        start = Offset(center.x - rx, center.y - ry),
        end = Offset(center.x + rx, center.y + ry)
    )
    val gunmetalPocketColor = Color(0xFF1F2733)
    val edgeHighlightStroke = Stroke(width = (minR * 0.020f).coerceIn(0.45f, 1.05f))

    val lugCount = when (rimStyle) {
        VehicleWheelRimStyle.JEEP_CHEROKEE_5_Y_SPOKE,
        VehicleWheelRimStyle.KIA_OPTIMA_10_SPOKE_SPORT -> 5
        else -> 6
    }

    when (rimStyle) {
        VehicleWheelRimStyle.HAVAL_H9_2026_TURBINE -> {
            val spokeCount = 6
            val stepRad = (2.0 * PI / spokeCount).toFloat()
            for (i in 0 until spokeCount) {
                val baseAngle = rotationRad + i * stepRad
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
                drawPath(path = scratchPath, color = Color(0xFFE2E8F0).copy(alpha = 0.22f), style = edgeHighlightStroke)
            }
        }
        VehicleWheelRimStyle.TOYOTA_PRADO_12_SPOKE -> {
            // Toyota Prado iconic 6-pair (12-spoke) satin-silver SUV alloy wheel
            val pairCount = 6
            val stepRad = (2.0 * PI / pairCount).toFloat()
            for (i in 0 until pairCount) {
                val baseAngle = rotationRad + i * stepRad
                for (side in -1..1 step 2) {
                    val s = side.toFloat()
                    scratchPath.reset()
                    val p0 = rimPt(0.26f, baseAngle + s * 0.05f)
                    val p1 = rimPt(0.92f, baseAngle + s * 0.08f)
                    val p2 = rimPt(0.92f, baseAngle + s * 0.22f)
                    val p3 = rimPt(0.28f, baseAngle + s * 0.21f)
                    scratchPath.moveTo(p0.x, p0.y)
                    scratchPath.lineTo(p1.x, p1.y)
                    scratchPath.lineTo(p2.x, p2.y)
                    scratchPath.lineTo(p3.x, p3.y)
                    scratchPath.close()
                    drawPath(path = scratchPath, brush = brightSilverBrush)
                    drawPath(path = scratchPath, color = Color(0xFFE2E8F0).copy(alpha = 0.24f), style = edgeHighlightStroke)
                }
            }
        }
        VehicleWheelRimStyle.JEEP_CHEROKEE_5_Y_SPOKE -> {
            // Jeep Cherokee 5-split-Y-spoke satin-silver SUV alloy wheel
            val spokeCount = 5
            val stepRad = (2.0 * PI / spokeCount).toFloat()
            for (i in 0 until spokeCount) {
                val baseAngle = rotationRad + i * stepRad
                // Stem from hub to mid-radius
                scratchPath.reset()
                val st0 = rimPt(0.25f, baseAngle - 0.14f)
                val st1 = rimPt(0.54f, baseAngle - 0.12f)
                val st2 = rimPt(0.54f, baseAngle + 0.12f)
                val st3 = rimPt(0.25f, baseAngle + 0.14f)
                scratchPath.moveTo(st0.x, st0.y)
                scratchPath.lineTo(st1.x, st1.y)
                scratchPath.lineTo(st2.x, st2.y)
                scratchPath.lineTo(st3.x, st3.y)
                scratchPath.close()
                drawPath(path = scratchPath, brush = brightSilverBrush)

                // Twin Y-branches flaring out to rim lip
                for (side in -1..1 step 2) {
                    val s = side.toFloat()
                    scratchPath.reset()
                    val y0 = rimPt(0.46f, baseAngle + s * 0.03f)
                    val y1 = rimPt(0.92f, baseAngle + s * 0.17f)
                    val y2 = rimPt(0.92f, baseAngle + s * 0.30f)
                    val y3 = rimPt(0.48f, baseAngle + s * 0.15f)
                    scratchPath.moveTo(y0.x, y0.y)
                    scratchPath.lineTo(y1.x, y1.y)
                    scratchPath.lineTo(y2.x, y2.y)
                    scratchPath.lineTo(y3.x, y3.y)
                    scratchPath.close()
                    drawPath(path = scratchPath, brush = brightSilverBrush)
                    drawPath(path = scratchPath, color = Color(0xFFE2E8F0).copy(alpha = 0.22f), style = edgeHighlightStroke)
                }
            }
        }
        VehicleWheelRimStyle.KIA_OPTIMA_10_SPOKE_SPORT -> {
            // Kia Optima 10-spoke gunmetal & satin-silver sport sedan alloy wheel
            val spokeCount = 10
            val stepRad = (2.0 * PI / spokeCount).toFloat()
            for (i in 0 until spokeCount) {
                val baseAngle = rotationRad + i * stepRad
                scratchPath.reset()
                val k0 = rimPt(0.26f, baseAngle - 0.09f)
                val k1 = rimPt(0.92f, baseAngle - 0.06f)
                val k2 = rimPt(0.92f, baseAngle + 0.07f)
                val k3 = rimPt(0.26f, baseAngle + 0.09f)
                scratchPath.moveTo(k0.x, k0.y)
                scratchPath.lineTo(k1.x, k1.y)
                scratchPath.lineTo(k2.x, k2.y)
                scratchPath.lineTo(k3.x, k3.y)
                scratchPath.close()
                if (i % 2 == 0) {
                    drawPath(path = scratchPath, brush = silverFaceBrush)
                    drawPath(path = scratchPath, color = Color(0xFFE2E8F0).copy(alpha = 0.20f), style = edgeHighlightStroke)
                } else {
                    drawPath(path = scratchPath, color = Color(0xFF525E70))
                }
            }
        }
        VehicleWheelRimStyle.HAVAL_H9_2022_OEM_PHOTO -> {
            // Fallback for Haval H9 2022 while bitmap loads: 6-Twin-Spoke (Split-V) Machined Alloy
            val spokeCount = 6
            val stepRad = (2.0 * PI / spokeCount).toFloat()
            for (i in 0 until spokeCount) {
                val baseAngle = rotationRad + i * stepRad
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
                        color = Color(0xFFE2E8F0).copy(alpha = 0.24f),
                        style = edgeHighlightStroke
                    )
                }
            }
        }
    }

    // 4. Subtle speed-synced concentric alloy motion sheen when driving at highway speed
    if (motionBlurFrac > 0.02f) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFFCBD5E1).copy(alpha = 0.16f * motionBlurFrac),
                    Color(0xFFE2E8F0).copy(alpha = 0.22f * motionBlurFrac),
                    Color.Transparent
                ),
                center = center,
                radius = maxOf(rx, ry).coerceAtLeast(4f)
            ),
            topLeft = Offset(center.x - rx * 0.90f, center.y - ry * 0.90f),
            size = Size(rx * 1.80f, ry * 1.80f)
        )
    }

    // 5. Satin-Aluminum Factory Outer Rim Lip + Soft Tire-Seat Shadow Ring
    val lipStrokeW = (minR * 0.095f).coerceIn(1.4f, 4.0f)
    drawOval(
        color = Color(0xFF1E293B).copy(alpha = 0.78f),
        topLeft = Offset(center.x - rx * 0.90f, center.y - ry * 0.90f),
        size = Size(rx * 1.80f, ry * 1.80f),
        style = Stroke(width = (lipStrokeW * 0.65f).coerceAtLeast(1f))
    )
    drawOval(
        brush = silverFaceBrush,
        topLeft = Offset(center.x - rx * 0.955f, center.y - ry * 0.955f),
        size = Size(rx * 1.91f, ry * 1.91f),
        style = Stroke(width = lipStrokeW)
    )
    drawOval(
        color = Color(0xFF0A0D12).copy(alpha = 0.85f),
        topLeft = Offset(center.x - rx * 1.01f, center.y - ry * 1.01f),
        size = Size(rx * 2.02f, ry * 2.02f),
        style = Stroke(width = (minR * 0.048f).coerceIn(0.9f, 2.2f))
    )

    // 6. Center Lug Bowl (5-lug or 6-lug matched to vehicle brand)
    val bowlRx = rx * 0.29f
    val bowlRy = ry * 0.29f
    val isLightSilverHub = rimStyle == VehicleWheelRimStyle.TOYOTA_PRADO_12_SPOKE ||
        rimStyle == VehicleWheelRimStyle.JEEP_CHEROKEE_5_Y_SPOKE
    drawOval(
        brush = Brush.radialGradient(
            colors = if (isLightSilverHub) {
                listOf(Color(0xFFB5C0CE), Color(0xFF7D8A9C))
            } else {
                listOf(Color(0xFF1A2029), Color(0xFF2B3544))
            },
            center = center,
            radius = maxOf(bowlRx, bowlRy).coerceAtLeast(2f)
        ),
        topLeft = Offset(center.x - bowlRx, center.y - bowlRy),
        size = Size(bowlRx * 2f, bowlRy * 2f)
    )
    drawOval(
        color = Color(0xFF94A3B8).copy(alpha = 0.48f),
        topLeft = Offset(center.x - bowlRx, center.y - bowlRy),
        size = Size(bowlRx * 2f, bowlRy * 2f),
        style = Stroke(width = (minR * 0.026f).coerceIn(0.6f, 1.4f))
    )
    val lugOuterR = (minR * 0.050f).coerceIn(0.9f, 2.6f)
    val lugCoreR = (minR * 0.030f).coerceIn(0.6f, 1.7f)
    val lugStep = (2.0 * PI / lugCount).toFloat()
    for (i in 0 until lugCount) {
        val lugAngle = rotationRad + i * lugStep + (lugStep * 0.5f)
        val lugCenter = rimPt(0.215f, lugAngle)
        drawCircle(color = Color(0xFF0E131A), radius = lugOuterR, center = lugCenter)
        drawCircle(color = Color(0xFFCBD5E1), radius = lugCoreR, center = lugCenter)
    }

    // 7. Center Hub Cap (rotates cleanly with wheel)
    val capRx = rx * 0.140f
    val capRy = ry * 0.140f
    drawOval(
        color = if (isLightSilverHub) Color(0xFF6B7788) else Color(0xFF10151D),
        topLeft = Offset(center.x - capRx, center.y - capRy),
        size = Size(capRx * 2f, capRy * 2f)
    )
    drawOval(
        color = Color(0xFFCBD5E1).copy(alpha = 0.58f),
        topLeft = Offset(center.x - capRx, center.y - capRy),
        size = Size(capRx * 2f, capRy * 2f),
        style = Stroke(width = (minR * 0.024f).coerceIn(0.6f, 1.3f))
    )
    val badgeHalf = 0.088f
    val bLeft = rimPt(badgeHalf, rotationRad + PI.toFloat())
    val bRight = rimPt(badgeHalf, rotationRad)
    drawLine(
        color = Color(0xFFE2E8F0).copy(alpha = 0.78f),
        start = bLeft,
        end = bRight,
        strokeWidth = (minR * 0.034f).coerceIn(0.8f, 1.9f),
        cap = StrokeCap.Round
    )

    // 8. Studio Overhead Wheel-Arch Shadow Integration (blends rotating rim naturally into car photo)
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0A0D12).copy(alpha = if (isSpareWheel) 0.16f else 0.36f),
                Color.Transparent,
                Color(0xFF0A0D12).copy(alpha = 0.20f)
            ),
            startY = center.y - ry,
            endY = center.y + ry
        ),
        topLeft = Offset(center.x - rx, center.y - ry),
        size = Size(rx * 2f, ry * 2f)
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
    vehicleColorId: String = "black",
    accentColor: Color,
    drivingState: ReactiveDrivingVisualState,
    motionClock: ReactiveCarMotionClock,
    speedKmhProvider: () -> Int = { drivingState.speedKmh },
    modifier: Modifier = Modifier
) {
    val isHavalH9 = vehicleModelId == "haval_h9_2022" || vehicleModelId == "haval_h9_2026"
    if (!drivingState.effectsEnabled && !isHavalH9) return

    val cal = remember(vehicleModelId, vehicleColorId) {
        resolveVehicleLightingCalibration(vehicleModelId, vehicleColorId)
    }
    val frontSideFacesRight = isFrontSideRawFacingRight(vehicleModelId, vehicleColorId)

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

        fun fsU(u: Float): Float = if (frontSideFacesRight) 1f - u else u
        fun fsPt(u: Float, v: Float): Offset = imgPt(fsU(u), v)

        fun drawCalibratedLamp(
            lamp: LampRect,
            haloRadius: Float,
            haloColor: Color,
            bodyColor: Color,
            coreColor: Color,
            hotCenterColor: Color? = null,
            alphaMultiplier: Float = 1f,
            mirrorX: Boolean = false
        ) {
            val u = if (mirrorX) 1f - lamp.u else lamp.u
            val resolvedShape = if (mirrorX) lamp.shape.mirroredHorizontal() else lamp.shape
            drawRealisticAutomotiveLamp(
                center = imgPt(u, lamp.v),
                width = bounds.width * lamp.wFrac,
                height = bounds.height * lamp.hFrac,
                shape = resolvedShape,
                haloRadius = haloRadius,
                haloColor = haloColor,
                bodyColor = bodyColor,
                coreColor = coreColor,
                hotCenterColor = hotCenterColor,
                alphaMultiplier = alphaMultiplier,
                scratchPath = reusableRimPath
            )
        }

        val unitScale = minOf(bounds.width, bounds.height)
        val effectsOn = drivingState.effectsEnabled
        val wheelAngle = if (effectsOn) motionClock.wheelPhaseRad.floatValue else 0f
        val roadPhase = motionClock.roadScrollPhase.floatValue
        val liveSpeedKmh = speedKmhProvider()
        val isMoving = effectsOn && liveSpeedKmh > 0
        val brakeActive = effectsOn && drivingState.isBraking
        val brakePower = if (brakeActive) drivingState.brakeIntensity.coerceIn(0.68f, 1f) else 0f
        val headlightsOn = effectsOn && drivingState.headlightsOn
        val isHazard = effectsOn && drivingState.turnSignal == TurnSignalState.HAZARD
        val blinkOn = effectsOn && drivingState.turnSignal != TurnSignalState.NONE &&
            motionClock.blinkPhase.floatValue < 0.56f
        val leftBlink = blinkOn && (drivingState.turnSignal == TurnSignalState.LEFT || isHazard)
        val rightBlink = blinkOn && (drivingState.turnSignal == TurnSignalState.RIGHT || isHazard)

        val isH9Classic2022 = vehicleModelId == "haval_h9_2022"

        // Determine whether the near side (facing viewer in raw image) or far side is blinking
        val frontSideEffectivelyFlipped = isFlippedX xor frontSideFacesRight
        val nearSideBlinking = when (basePose) {
            CarPhotoBasePose.FRONT_SIDE -> if (frontSideEffectivelyFlipped) rightBlink else leftBlink
            CarPhotoBasePose.SIDE -> if (isFlippedX) leftBlink else rightBlink
            CarPhotoBasePose.REAR_SIDE -> if (isFlippedX) leftBlink else rightBlink
            CarPhotoBasePose.FRONT, CarPhotoBasePose.REAR -> false
        }
        val farSideBlinking = when (basePose) {
            CarPhotoBasePose.FRONT_SIDE -> if (frontSideEffectivelyFlipped) leftBlink else rightBlink
            CarPhotoBasePose.REAR_SIDE -> if (isFlippedX) rightBlink else leftBlink
            CarPhotoBasePose.SIDE, CarPhotoBasePose.FRONT, CarPhotoBasePose.REAR -> false
        }

        // 1. Subtle speed streaks on the ground directly beneath the fitted car width
        if (isMoving) {
            val groundY = bounds.top + bounds.height * 0.96f
            val horizontalDir = when (basePose) {
                CarPhotoBasePose.SIDE, CarPhotoBasePose.REAR_SIDE -> -1f
                CarPhotoBasePose.FRONT_SIDE -> if (frontSideFacesRight) -1f else 1f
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

        // 2. Realistic Opaque Spinning Alloy Wheels (always visible on Haval H9 2022 with factory OEM rim;
        //    brand-matched opaque spinning rims replace static rims cleanly on ALL catalog models when moving)
        val shouldDrawWheels = isH9Classic2022 || isMoving
        if (shouldDrawWheels) {
            val wheelSpecs: List<WheelOverlaySpec> = when (basePose) {
                CarPhotoBasePose.SIDE -> {
                    val sw = cal.sideWheels
                    val rimW = (sw.rimH * bounds.height) / bounds.width
                    listOf(
                        WheelOverlaySpec(sw.rearU, sw.hubV, rimW, sw.rimH),
                        WheelOverlaySpec(sw.frontU, sw.hubV, rimW, sw.rimH)
                    )
                }
                CarPhotoBasePose.FRONT_SIDE -> cal.frontSideWheels.map { ws ->
                    if (frontSideFacesRight) ws.copy(u = 1f - ws.u) else ws
                }
                CarPhotoBasePose.REAR_SIDE -> cal.rearSideWheels
                CarPhotoBasePose.REAR -> cal.rearSpareWheel?.let { spare ->
                    val rimW = (spare.ryFracOfH * bounds.height) / bounds.width
                    listOf(spare.copy(rxFracOfW = rimW))
                } ?: emptyList()
                CarPhotoBasePose.FRONT -> emptyList()
            }
            val spinDir = when (basePose) {
                CarPhotoBasePose.FRONT_SIDE -> if (frontSideFacesRight) 1f else -1f
                else -> 1f
            }
            val motionBlurFrac = if (isMoving) ((liveSpeedKmh - 42) / 120f).coerceIn(0f, 0.85f) else 0f

            for (ws in wheelSpecs) {
                val center = imgPt(ws.u, ws.v)
                val rx = (bounds.width * ws.rxFracOfW).coerceAtLeast(3f)
                val ry = (bounds.height * ws.ryFracOfH).coerceAtLeast(3f)
                val effectiveRot = if (ws.isSpareWheel) 0f else wheelAngle * spinDir

                drawRealisticSpinningAlloyWheel(
                    center = center,
                    rx = rx,
                    ry = ry,
                    rotationRad = effectiveRot,
                    rimStyle = cal.wheelRimStyle,
                    isSpareWheel = ws.isSpareWheel,
                    isRolling = isMoving,
                    motionBlurFrac = if (ws.isSpareWheel) 0f else motionBlurFrac,
                    oemRimPhoto = oemRimPhoto,
                    scratchPath = reusableRimPath
                )
            }
        }

        // 3. High-Intensity Night LED Headlights + DRL + Fog Lamps + Forward Beam Cone (active automatically at Maghrib)
        if (headlightsOn) {
            val headHaloR = (unitScale * 0.195f).coerceIn(22f, 58f)
            val fogHaloR = (unitScale * 0.105f).coerceIn(12f, 32f)
            val drlGlowW = (unitScale * 0.030f).coerceIn(3.5f, 8.5f)
            val drlCoreW = (unitScale * 0.015f).coerceIn(2.0f, 4.4f)

            fun drawDrlLine(line: LineAnchor, mirrorX: Boolean = false) {
                val p1 = imgPt(if (mirrorX) 1f - line.u1 else line.u1, line.v1)
                val p2 = imgPt(if (mirrorX) 1f - line.u2 else line.u2, line.v2)
                drawLine(Color(0xFF93C5FD).copy(alpha = 0.74f), p1, p2, drlGlowW, StrokeCap.Round)
                drawLine(Color.White, p1, p2, drlCoreW, StrokeCap.Round)
            }

            when (basePose) {
                CarPhotoBasePose.FRONT -> {
                    drawCalibratedLamp(
                        lamp = cal.frontHeadLeft,
                        haloRadius = headHaloR,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        hotCenterColor = Color.White
                    )
                    drawCalibratedLamp(
                        lamp = cal.frontHeadRight,
                        haloRadius = headHaloR,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        hotCenterColor = Color.White
                    )
                    cal.frontDrlLeft?.let { drawDrlLine(it) }
                    cal.frontDrlRight?.let { drawDrlLine(it) }
                    drawCalibratedLamp(
                        lamp = cal.frontFogLeft,
                        haloRadius = fogHaloR,
                        haloColor = Color(0xFFBAE6FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White
                    )
                    drawCalibratedLamp(
                        lamp = cal.frontFogRight,
                        haloRadius = fogHaloR,
                        haloColor = Color(0xFFBAE6FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White
                    )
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
                    val nearOrigin = fsPt(cal.frontSideNearHead.u, cal.frontSideNearHead.v)
                    val beamDir = if (frontSideFacesRight) 1f else -1f
                    val farTipX = if (frontSideFacesRight) {
                        bounds.left + bounds.width * 1.22f
                    } else {
                        bounds.left - bounds.width * 0.22f
                    }
                    val outerFloorX = if (frontSideFacesRight) {
                        bounds.left + bounds.width * 1.16f
                    } else {
                        bounds.left - bounds.width * 0.16f
                    }
                    val innerFloorX = bounds.left + bounds.width * fsU(0.36f)
                    val beamPath = Path().apply {
                        moveTo(nearOrigin.x, nearOrigin.y)
                        lineTo(farTipX, bounds.top + bounds.height * 0.62f)
                        lineTo(outerFloorX, bounds.top + bounds.height * 0.99f)
                        lineTo(innerFloorX, bounds.top + bounds.height * 0.96f)
                        close()
                    }
                    drawPath(
                        path = beamPath,
                        brush = Brush.horizontalGradient(
                            colors = if (beamDir > 0f) {
                                listOf(Color(0xFFE0F2FE).copy(alpha = 0.44f), Color.Transparent)
                            } else {
                                listOf(Color.Transparent, Color(0xFFE0F2FE).copy(alpha = 0.44f))
                            },
                            startX = minOf(nearOrigin.x, farTipX),
                            endX = maxOf(nearOrigin.x, farTipX)
                        )
                    )
                    drawCalibratedLamp(
                        lamp = cal.frontSideNearHead,
                        haloRadius = headHaloR,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        hotCenterColor = Color.White,
                        mirrorX = frontSideFacesRight
                    )
                    cal.frontSideNearDrl?.let { drawDrlLine(it, mirrorX = frontSideFacesRight) }
                    drawCalibratedLamp(
                        lamp = cal.frontSideFarHead,
                        haloRadius = headHaloR * 0.80f,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        mirrorX = frontSideFacesRight
                    )
                    drawCalibratedLamp(
                        lamp = cal.frontSideNearFog,
                        haloRadius = fogHaloR,
                        haloColor = Color(0xFFBAE6FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        mirrorX = frontSideFacesRight
                    )
                }
                CarPhotoBasePose.SIDE -> {
                    val origin = imgPt(cal.sideHead.u, cal.sideHead.v)
                    val beamLen = bounds.width * 0.34f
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
                    drawCalibratedLamp(
                        lamp = cal.sideHead,
                        haloRadius = headHaloR * 0.92f,
                        haloColor = Color(0xFF93C5FD),
                        bodyColor = Color(0xFFE0F2FE),
                        coreColor = Color.White,
                        hotCenterColor = Color.White
                    )
                    cal.sideHeadDrl?.let { drawDrlLine(it) }
                }
                CarPhotoBasePose.REAR_SIDE, CarPhotoBasePose.REAR -> Unit
            }
        }

        // 4. Rear Taillights: Active with Night Headlights (running lights at Maghrib) AND Blazing Maximum-Brightness Brakes
        if (headlightsOn || brakeActive) {
            val isFullBrake = brakeActive
            val tailAlpha = if (isFullBrake) 1.0f else 0.82f
            val tailHaloColor = if (isFullBrake) Color(0xFFFF0033) else Color(0xFFFF1744)
            val tailBodyColor = if (isFullBrake) Color(0xFFFF1744) else Color(0xFFE10028)
            val tailCoreColor = if (isFullBrake) Color(0xFFFF7A8A) else Color(0xFFFF5252)
            val tailHotColor = if (isFullBrake) Color(0xFFFFEBEE) else null
            val tailHaloScale = if (isFullBrake) (0.165f + 0.055f * brakePower) else 0.115f
            val tailHaloR = (unitScale * tailHaloScale).coerceIn(16f, 54f)
            val pillarStroke = (unitScale * if (isFullBrake) 0.028f else 0.020f).coerceIn(2.6f, 8.2f)

            fun drawUpperTailPillar(pillar: LineAnchor) {
                val topPt = imgPt(pillar.u1, pillar.v1)
                val botPt = imgPt(pillar.u2, pillar.v2)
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

            fun drawThirdBrakeBar(bar: LineAnchor, strokeFrac: Float) {
                val hmStart = imgPt(bar.u1, bar.v1)
                val hmEnd = imgPt(bar.u2, bar.v2)
                val hmW = (unitScale * strokeFrac).coerceIn(2.2f, 6.2f)
                drawLine(Color(0xFFFF0033).copy(alpha = 0.65f), hmStart, hmEnd, hmW * 2.6f, StrokeCap.Round)
                drawLine(Color(0xFFFF1744), hmStart, hmEnd, hmW, StrokeCap.Round)
                drawLine(Color(0xFFFFCDD2), hmStart, hmEnd, hmW * 0.42f, StrokeCap.Round)
            }

            when (basePose) {
                CarPhotoBasePose.REAR -> {
                    cal.rearLeftPillar?.let { drawUpperTailPillar(it) }
                    cal.rearRightPillar?.let { drawUpperTailPillar(it) }
                    for (lamp in cal.rearLeftTails) {
                        drawCalibratedLamp(
                            lamp = lamp,
                            haloRadius = tailHaloR,
                            haloColor = tailHaloColor,
                            bodyColor = tailBodyColor,
                            coreColor = tailCoreColor,
                            hotCenterColor = tailHotColor,
                            alphaMultiplier = tailAlpha
                        )
                    }
                    for (lamp in cal.rearRightTails) {
                        drawCalibratedLamp(
                            lamp = lamp,
                            haloRadius = tailHaloR,
                            haloColor = tailHaloColor,
                            bodyColor = tailBodyColor,
                            coreColor = tailCoreColor,
                            hotCenterColor = tailHotColor,
                            alphaMultiplier = tailAlpha
                        )
                    }
                    if (isFullBrake) {
                        drawThirdBrakeBar(cal.rearThirdBrake, 0.022f)
                    }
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
                    cal.rearSideNearPillar?.let { drawUpperTailPillar(it) }
                    cal.rearSideFarPillar?.let { drawUpperTailPillar(it) }
                    for (lamp in cal.rearSideNearTails) {
                        drawCalibratedLamp(
                            lamp = lamp,
                            haloRadius = tailHaloR,
                            haloColor = tailHaloColor,
                            bodyColor = tailBodyColor,
                            coreColor = tailCoreColor,
                            hotCenterColor = tailHotColor,
                            alphaMultiplier = tailAlpha
                        )
                    }
                    for (lamp in cal.rearSideFarTails) {
                        drawCalibratedLamp(
                            lamp = lamp,
                            haloRadius = tailHaloR * 0.88f,
                            haloColor = tailHaloColor,
                            bodyColor = tailBodyColor,
                            coreColor = tailCoreColor,
                            hotCenterColor = tailHotColor,
                            alphaMultiplier = tailAlpha
                        )
                    }
                    if (isFullBrake) {
                        drawThirdBrakeBar(cal.rearSideThirdBrake, 0.019f)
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
                    cal.sideTailPillar?.let { drawUpperTailPillar(it) }
                    drawCalibratedLamp(
                        lamp = cal.sideTail,
                        haloRadius = tailHaloR * 0.90f,
                        haloColor = tailHaloColor,
                        bodyColor = tailBodyColor,
                        coreColor = tailCoreColor,
                        hotCenterColor = tailHotColor,
                        alphaMultiplier = tailAlpha
                    )
                }
                CarPhotoBasePose.FRONT_SIDE -> {
                    drawCalibratedLamp(
                        lamp = cal.frontSideTailPeek,
                        haloRadius = tailHaloR * 0.48f,
                        haloColor = tailHaloColor,
                        bodyColor = tailBodyColor,
                        coreColor = tailCoreColor,
                        hotCenterColor = tailHotColor,
                        alphaMultiplier = tailAlpha * 0.68f,
                        mirrorX = frontSideFacesRight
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

            fun drawLampTurnSignal(lamp: LampRect, haloPx: Float = sigHaloR, mirrorX: Boolean = false) {
                drawCalibratedLamp(
                    lamp = lamp,
                    haloRadius = haloPx,
                    haloColor = amberHalo,
                    bodyColor = amberBody,
                    coreColor = amberCore,
                    hotCenterColor = amberHot,
                    mirrorX = mirrorX
                )
            }

            fun drawMirrorRepeater(anchor: PointAnchor, mirrorX: Boolean = false) {
                val u = if (mirrorX) 1f - anchor.u else anchor.u
                drawRealisticAutomotiveLamp(
                    center = imgPt(u, anchor.v),
                    width = (unitScale * 0.052f).coerceIn(5.5f, 15f),
                    height = (unitScale * 0.022f).coerceIn(2.6f, 7f),
                    shape = LampShape.SLIM_LED_STRIP,
                    haloRadius = mirrorHaloR,
                    haloColor = amberHalo,
                    bodyColor = amberBody,
                    coreColor = amberCore,
                    hotCenterColor = amberHot,
                    scratchPath = reusableRimPath
                )
            }

            when (basePose) {
                CarPhotoBasePose.FRONT -> {
                    if (rightBlink) {
                        drawLampTurnSignal(cal.frontSignalLeft)
                        drawMirrorRepeater(cal.frontMirrorLeft)
                    }
                    if (leftBlink) {
                        drawLampTurnSignal(cal.frontSignalRight)
                        drawMirrorRepeater(cal.frontMirrorRight)
                    }
                }
                CarPhotoBasePose.REAR -> {
                    if (leftBlink) {
                        drawLampTurnSignal(cal.rearLeftSignal)
                    }
                    if (rightBlink) {
                        drawLampTurnSignal(cal.rearRightSignal)
                    }
                }
                CarPhotoBasePose.FRONT_SIDE -> {
                    if (nearSideBlinking) {
                        drawLampTurnSignal(cal.frontSideNearSignal, mirrorX = frontSideFacesRight)
                        drawMirrorRepeater(cal.frontSideNearMirror, mirrorX = frontSideFacesRight)
                    }
                    if (farSideBlinking) {
                        drawLampTurnSignal(cal.frontSideFarSignal, sigHaloR * 0.85f, mirrorX = frontSideFacesRight)
                    }
                }
                CarPhotoBasePose.SIDE -> {
                    if (nearSideBlinking) {
                        drawLampTurnSignal(cal.sideFrontSignal, sigHaloR * 0.90f)
                        drawMirrorRepeater(cal.sideMirror)
                        drawLampTurnSignal(cal.sideRearSignal, sigHaloR * 0.90f)
                    }
                }
                CarPhotoBasePose.REAR_SIDE -> {
                    if (nearSideBlinking) {
                        drawLampTurnSignal(cal.rearSideNearSignal)
                        drawMirrorRepeater(cal.rearSideNearMirror)
                    }
                    if (farSideBlinking) {
                        drawLampTurnSignal(cal.rearSideFarSignal, sigHaloR * 0.85f)
                    }
                }
            }
        }
    }
}
