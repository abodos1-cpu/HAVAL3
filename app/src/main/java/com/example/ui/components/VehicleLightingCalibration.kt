package com.example.ui.components

import androidx.compose.runtime.Immutable

internal enum class VehicleWheelRimStyle {
    HAVAL_H9_2022_OEM_PHOTO,
    HAVAL_H9_2026_TURBINE,
    TOYOTA_PRADO_12_SPOKE,
    JEEP_CHEROKEE_5_Y_SPOKE,
    KIA_OPTIMA_10_SPOKE_SPORT
}

/**
 * Vehicle-specific automotive optical lamp silhouettes so every model renders its true factory
 * headlamp, DRL, fog lamp, taillight, and turn-signal shape instead of a generic rectangle.
 */
internal enum class LampShape {
    ROUND_PROJECTOR,
    ROUND_HALO_RING,
    HOLLOW_SQUARE_RING,
    VERTICAL_C_BAR,
    SLEEK_WING_LEFT,
    SLEEK_WING_RIGHT,
    SWEPT_HEADLAMP_LEFT,
    SWEPT_HEADLAMP_RIGHT,
    SLIM_LED_STRIP;

    fun mirroredHorizontal(): LampShape = when (this) {
        SLEEK_WING_LEFT -> SLEEK_WING_RIGHT
        SLEEK_WING_RIGHT -> SLEEK_WING_LEFT
        SWEPT_HEADLAMP_LEFT -> SWEPT_HEADLAMP_RIGHT
        SWEPT_HEADLAMP_RIGHT -> SWEPT_HEADLAMP_LEFT
        else -> this
    }
}

@Immutable
internal data class LampRect(
    val u: Float,
    val v: Float,
    val wFrac: Float,
    val hFrac: Float,
    val shape: LampShape = LampShape.SLIM_LED_STRIP
)

@Immutable
internal data class LineAnchor(
    val u1: Float,
    val v1: Float,
    val u2: Float,
    val v2: Float
)

@Immutable
internal data class PointAnchor(
    val u: Float,
    val v: Float
)

@Immutable
internal data class WheelOverlaySpec(
    val u: Float,
    val v: Float,
    val rxFracOfW: Float,
    val ryFracOfH: Float,
    val isSpareWheel: Boolean = false
)

@Immutable
internal data class SideWheelPair(
    val rearU: Float,
    val frontU: Float,
    val hubV: Float,
    val rimH: Float
)

/**
 * Pixel-calibrated lighting and wheel anchor map for each catalog vehicle model + color across
 * all 5 studio base poses (FRONT, FRONT_SIDE, SIDE, REAR_SIDE, REAR).
 *
 * Coordinate conventions (normalized 0..1 within the fitted car bitmap):
 * - FRONT: viewer-left (u < 0.5) is the vehicle's RIGHT side; viewer-right (u > 0.5) is LEFT.
 * - FRONT_SIDE: stored in canonical LEFT-facing orientation (nose on left, rear on right).
 *   If a raw color cutout faces right (e.g. haval_h9_2026 black), the renderer mirrors u -> 1 - u.
 * - SIDE: faces RIGHT (rear on left, nose on right).
 * - REAR_SIDE: faces RIGHT (rear tailgate on left, near side facing viewer).
 * - REAR: viewer-left (u < 0.5) is the vehicle's LEFT side; viewer-right (u > 0.5) is RIGHT.
 */
@Immutable
internal data class VehicleLightingCalibration(
    val modelId: String,
    val wheelRimStyle: VehicleWheelRimStyle,
    // FRONT
    val frontHeadLeft: LampRect,
    val frontHeadRight: LampRect,
    val frontDrlLeft: LineAnchor?,
    val frontDrlRight: LineAnchor?,
    val frontFogLeft: LampRect,
    val frontFogRight: LampRect,
    val frontSignalLeft: LampRect,
    val frontSignalRight: LampRect,
    val frontMirrorLeft: PointAnchor,
    val frontMirrorRight: PointAnchor,
    // FRONT_SIDE (canonical left-facing)
    val frontSideNearHead: LampRect,
    val frontSideNearDrl: LineAnchor? = null,
    val frontSideFarHead: LampRect,
    val frontSideNearFog: LampRect,
    val frontSideTailPeek: LampRect,
    val frontSideNearSignal: LampRect,
    val frontSideNearMirror: PointAnchor,
    val frontSideFarSignal: LampRect,
    val frontSideWheels: List<WheelOverlaySpec>,
    // SIDE (faces right)
    val sideHead: LampRect,
    val sideHeadDrl: LineAnchor? = null,
    val sideTail: LampRect,
    val sideTailPillar: LineAnchor? = null,
    val sideFrontSignal: LampRect,
    val sideMirror: PointAnchor,
    val sideRearSignal: LampRect,
    val sideWheels: SideWheelPair,
    // REAR_SIDE (faces right, rear on left)
    val rearSideNearTails: List<LampRect>,
    val rearSideFarTails: List<LampRect>,
    val rearSideNearPillar: LineAnchor? = null,
    val rearSideFarPillar: LineAnchor? = null,
    val rearSideThirdBrake: LineAnchor,
    val rearSideNearSignal: LampRect,
    val rearSideNearMirror: PointAnchor,
    val rearSideFarSignal: LampRect,
    val rearSideWheels: List<WheelOverlaySpec>,
    // REAR
    val rearLeftTails: List<LampRect>,
    val rearRightTails: List<LampRect>,
    val rearLeftPillar: LineAnchor? = null,
    val rearRightPillar: LineAnchor? = null,
    val rearThirdBrake: LineAnchor,
    val rearLeftSignal: LampRect,
    val rearRightSignal: LampRect,
    val rearSpareWheel: WheelOverlaySpec? = null
)

/**
 * Returns true when a model+color's raw `front_side` PNG cutout faces RIGHT instead of the
 * canonical LEFT orientation (`car_h9_2026_black_front_side.png`).
 */
internal fun isFrontSideRawFacingRight(
    vehicleModelId: String,
    vehicleColorId: String
): Boolean = vehicleModelId == "haval_h9_2026" && vehicleColorId.equals("black", ignoreCase = true)

// =================================================================================================
// 1. HAVAL H9 2022–2024 (Black, White, Grey have distinct rear_side & front_side photo crops)
// =================================================================================================

private val CALIBRATION_HAVAL_H9_2022_BLACK = VehicleLightingCalibration(
    modelId = "haval_h9_2022",
    wheelRimStyle = VehicleWheelRimStyle.HAVAL_H9_2022_OEM_PHOTO,
    // FRONT (img_h9_angle_front)
    frontHeadLeft = LampRect(0.125f, 0.392f, 0.140f, 0.088f, LampShape.SWEPT_HEADLAMP_LEFT),
    frontHeadRight = LampRect(0.875f, 0.392f, 0.140f, 0.088f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontDrlLeft = LineAnchor(0.064f, 0.425f, 0.200f, 0.445f),
    frontDrlRight = LineAnchor(0.936f, 0.425f, 0.800f, 0.445f),
    frontFogLeft = LampRect(0.088f, 0.625f, 0.044f, 0.042f, LampShape.ROUND_PROJECTOR),
    frontFogRight = LampRect(0.912f, 0.625f, 0.044f, 0.042f, LampShape.ROUND_PROJECTOR),
    frontSignalLeft = LampRect(0.166f, 0.392f, 0.056f, 0.042f, LampShape.SLIM_LED_STRIP),
    frontSignalRight = LampRect(0.834f, 0.392f, 0.056f, 0.042f, LampShape.SLIM_LED_STRIP),
    frontMirrorLeft = PointAnchor(0.050f, 0.252f),
    frontMirrorRight = PointAnchor(0.950f, 0.252f),
    // FRONT_SIDE (img_h9_angle_front_side)
    frontSideNearHead = LampRect(0.388f, 0.402f, 0.128f, 0.080f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontSideNearDrl = LineAnchor(0.312f, 0.452f, 0.456f, 0.388f),
    frontSideFarHead = LampRect(0.042f, 0.402f, 0.036f, 0.056f, LampShape.ROUND_PROJECTOR),
    frontSideNearFog = LampRect(0.386f, 0.628f, 0.034f, 0.038f, LampShape.ROUND_PROJECTOR),
    frontSideTailPeek = LampRect(0.972f, 0.295f, 0.018f, 0.072f, LampShape.SLIM_LED_STRIP),
    frontSideNearSignal = LampRect(0.348f, 0.410f, 0.054f, 0.040f, LampShape.SLIM_LED_STRIP),
    frontSideNearMirror = PointAnchor(0.706f, 0.258f),
    frontSideFarSignal = LampRect(0.042f, 0.404f, 0.032f, 0.044f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.562f, v = 0.780f, rxFracOfW = 0.044f, ryFracOfH = 0.122f),
        WheelOverlaySpec(u = 0.924f, v = 0.692f, rxFracOfW = 0.028f, ryFracOfH = 0.092f)
    ),
    // SIDE (img_h9_angle_side)
    sideHead = LampRect(0.935f, 0.432f, 0.054f, 0.068f, LampShape.SWEPT_HEADLAMP_RIGHT),
    sideTail = LampRect(0.082f, 0.370f, 0.044f, 0.124f, LampShape.VERTICAL_C_BAR),
    sideTailPillar = LineAnchor(0.114f, 0.185f, 0.090f, 0.308f),
    sideFrontSignal = LampRect(0.932f, 0.440f, 0.038f, 0.046f, LampShape.SLIM_LED_STRIP),
    sideMirror = PointAnchor(0.674f, 0.308f),
    sideRearSignal = LampRect(0.075f, 0.425f, 0.032f, 0.046f, LampShape.SLIM_LED_STRIP),
    sideWheels = SideWheelPair(rearU = 0.256f, frontU = 0.820f, hubV = 0.774f, rimH = 0.120f),
    // REAR_SIDE (img_user_haval_h9)
    rearSideNearTails = listOf(LampRect(0.348f, 0.365f, 0.060f, 0.124f, LampShape.VERTICAL_C_BAR)),
    rearSideFarTails = listOf(LampRect(0.036f, 0.375f, 0.034f, 0.108f, LampShape.VERTICAL_C_BAR)),
    rearSideNearPillar = LineAnchor(0.362f, 0.160f, 0.352f, 0.295f),
    rearSideFarPillar = LineAnchor(0.078f, 0.195f, 0.042f, 0.310f),
    rearSideThirdBrake = LineAnchor(0.155f, 0.074f, 0.248f, 0.066f),
    rearSideNearSignal = LampRect(0.340f, 0.428f, 0.046f, 0.046f, LampShape.SLIM_LED_STRIP),
    rearSideNearMirror = PointAnchor(0.858f, 0.340f),
    rearSideFarSignal = LampRect(0.032f, 0.425f, 0.028f, 0.042f, LampShape.SLIM_LED_STRIP),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.552f, v = 0.785f, rxFracOfW = 0.044f, ryFracOfH = 0.122f),
        WheelOverlaySpec(u = 0.928f, v = 0.736f, rxFracOfW = 0.028f, ryFracOfH = 0.095f),
        WheelOverlaySpec(u = 0.146f, v = 0.398f, rxFracOfW = 0.052f, ryFracOfH = 0.126f, isSpareWheel = true)
    ),
    // REAR (img_h9_angle_rear)
    rearLeftTails = listOf(LampRect(0.092f, 0.382f, 0.074f, 0.116f, LampShape.VERTICAL_C_BAR)),
    rearRightTails = listOf(LampRect(0.908f, 0.382f, 0.074f, 0.116f, LampShape.VERTICAL_C_BAR)),
    rearLeftPillar = LineAnchor(0.140f, 0.185f, 0.106f, 0.318f),
    rearRightPillar = LineAnchor(0.860f, 0.185f, 0.894f, 0.318f),
    rearThirdBrake = LineAnchor(0.398f, 0.082f, 0.602f, 0.082f),
    rearLeftSignal = LampRect(0.092f, 0.452f, 0.058f, 0.042f, LampShape.SLIM_LED_STRIP),
    rearRightSignal = LampRect(0.908f, 0.452f, 0.058f, 0.042f, LampShape.SLIM_LED_STRIP),
    rearSpareWheel = WheelOverlaySpec(u = 0.542f, v = 0.452f, rxFracOfW = 0.136f, ryFracOfH = 0.136f, isSpareWheel = true)
)

private val CALIBRATION_HAVAL_H9_2022_WHITE = CALIBRATION_HAVAL_H9_2022_BLACK.copy(
    // car_h9_2022_white_front
    frontHeadLeft = LampRect(0.134f, 0.416f, 0.142f, 0.088f, LampShape.SWEPT_HEADLAMP_LEFT),
    frontHeadRight = LampRect(0.866f, 0.416f, 0.142f, 0.088f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontDrlLeft = LineAnchor(0.074f, 0.448f, 0.212f, 0.466f),
    frontDrlRight = LineAnchor(0.926f, 0.448f, 0.788f, 0.466f),
    frontFogLeft = LampRect(0.104f, 0.638f, 0.044f, 0.042f, LampShape.ROUND_PROJECTOR),
    frontFogRight = LampRect(0.896f, 0.638f, 0.044f, 0.042f, LampShape.ROUND_PROJECTOR),
    frontSignalLeft = LampRect(0.178f, 0.415f, 0.054f, 0.042f, LampShape.SLIM_LED_STRIP),
    frontSignalRight = LampRect(0.822f, 0.415f, 0.054f, 0.042f, LampShape.SLIM_LED_STRIP),
    frontMirrorLeft = PointAnchor(0.060f, 0.268f),
    frontMirrorRight = PointAnchor(0.940f, 0.268f),
    // car_h9_2022_white_front_side
    frontSideNearHead = LampRect(0.405f, 0.412f, 0.130f, 0.080f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontSideNearDrl = LineAnchor(0.332f, 0.462f, 0.476f, 0.398f),
    frontSideFarHead = LampRect(0.056f, 0.410f, 0.036f, 0.056f, LampShape.ROUND_PROJECTOR),
    frontSideNearFog = LampRect(0.406f, 0.634f, 0.034f, 0.038f, LampShape.ROUND_PROJECTOR),
    frontSideNearSignal = LampRect(0.368f, 0.418f, 0.054f, 0.040f, LampShape.SLIM_LED_STRIP),
    frontSideNearMirror = PointAnchor(0.708f, 0.256f),
    frontSideFarSignal = LampRect(0.056f, 0.412f, 0.032f, 0.044f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.578f, v = 0.782f, rxFracOfW = 0.044f, ryFracOfH = 0.120f),
        WheelOverlaySpec(u = 0.925f, v = 0.692f, rxFracOfW = 0.027f, ryFracOfH = 0.092f)
    ),
    // car_h9_2022_white_side
    sideHead = LampRect(0.934f, 0.436f, 0.054f, 0.068f, LampShape.SWEPT_HEADLAMP_RIGHT),
    sideTail = LampRect(0.080f, 0.365f, 0.044f, 0.124f, LampShape.VERTICAL_C_BAR),
    sideMirror = PointAnchor(0.668f, 0.308f),
    sideWheels = SideWheelPair(rearU = 0.246f, frontU = 0.816f, hubV = 0.775f, rimH = 0.122f),
    // car_h9_2022_white_rear_side (wider tailgate framing than black)
    rearSideNearTails = listOf(LampRect(0.404f, 0.365f, 0.062f, 0.122f, LampShape.VERTICAL_C_BAR)),
    rearSideFarTails = listOf(LampRect(0.040f, 0.375f, 0.034f, 0.110f, LampShape.VERTICAL_C_BAR)),
    rearSideNearPillar = LineAnchor(0.416f, 0.168f, 0.408f, 0.298f),
    rearSideFarPillar = LineAnchor(0.088f, 0.195f, 0.046f, 0.312f),
    rearSideThirdBrake = LineAnchor(0.176f, 0.072f, 0.274f, 0.066f),
    rearSideNearSignal = LampRect(0.396f, 0.435f, 0.048f, 0.046f, LampShape.SLIM_LED_STRIP),
    rearSideNearMirror = PointAnchor(0.878f, 0.322f),
    rearSideFarSignal = LampRect(0.036f, 0.428f, 0.028f, 0.044f, LampShape.SLIM_LED_STRIP),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.594f, v = 0.785f, rxFracOfW = 0.042f, ryFracOfH = 0.118f),
        WheelOverlaySpec(u = 0.938f, v = 0.702f, rxFracOfW = 0.026f, ryFracOfH = 0.094f),
        WheelOverlaySpec(u = 0.136f, v = 0.412f, rxFracOfW = 0.056f, ryFracOfH = 0.130f, isSpareWheel = true)
    ),
    rearSpareWheel = WheelOverlaySpec(u = 0.545f, v = 0.452f, rxFracOfW = 0.136f, ryFracOfH = 0.136f, isSpareWheel = true)
)

private val CALIBRATION_HAVAL_H9_2022_GREY = CALIBRATION_HAVAL_H9_2022_WHITE.copy(
    // car_h9_2022_grey_rear_side (profile shifted leftward compared to black & white)
    rearSideNearTails = listOf(LampRect(0.278f, 0.362f, 0.062f, 0.122f, LampShape.VERTICAL_C_BAR)),
    rearSideFarTails = listOf(LampRect(0.020f, 0.382f, 0.022f, 0.088f, LampShape.VERTICAL_C_BAR)),
    rearSideNearPillar = LineAnchor(0.296f, 0.162f, 0.282f, 0.298f),
    rearSideFarPillar = LineAnchor(0.096f, 0.178f, 0.076f, 0.235f),
    rearSideThirdBrake = LineAnchor(0.132f, 0.078f, 0.218f, 0.072f),
    rearSideNearSignal = LampRect(0.268f, 0.434f, 0.048f, 0.046f, LampShape.SLIM_LED_STRIP),
    rearSideNearMirror = PointAnchor(0.822f, 0.305f),
    rearSideFarSignal = LampRect(0.018f, 0.422f, 0.020f, 0.036f, LampShape.SLIM_LED_STRIP),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.482f, v = 0.780f, rxFracOfW = 0.044f, ryFracOfH = 0.122f),
        WheelOverlaySpec(u = 0.918f, v = 0.695f, rxFracOfW = 0.028f, ryFracOfH = 0.096f),
        WheelOverlaySpec(u = 0.064f, v = 0.412f, rxFracOfW = 0.034f, ryFracOfH = 0.124f, isSpareWheel = true)
    )
)

// =================================================================================================
// 2. HAVAL H9 2026 (Signature Round LED Halo Ring Headlamps + Twin Stacked Square LED Taillights)
// =================================================================================================

private val CALIBRATION_HAVAL_H9_2026_BLACK = VehicleLightingCalibration(
    modelId = "haval_h9_2026",
    wheelRimStyle = VehicleWheelRimStyle.HAVAL_H9_2026_TURBINE,
    // FRONT
    frontHeadLeft = LampRect(0.124f, 0.490f, 0.104f, 0.114f, LampShape.ROUND_HALO_RING),
    frontHeadRight = LampRect(0.876f, 0.490f, 0.104f, 0.114f, LampShape.ROUND_HALO_RING),
    frontDrlLeft = LineAnchor(0.088f, 0.490f, 0.160f, 0.490f),
    frontDrlRight = LineAnchor(0.912f, 0.490f, 0.840f, 0.490f),
    frontFogLeft = LampRect(0.088f, 0.706f, 0.048f, 0.028f, LampShape.SLIM_LED_STRIP),
    frontFogRight = LampRect(0.912f, 0.706f, 0.048f, 0.028f, LampShape.SLIM_LED_STRIP),
    frontSignalLeft = LampRect(0.124f, 0.490f, 0.096f, 0.102f, LampShape.ROUND_HALO_RING),
    frontSignalRight = LampRect(0.876f, 0.490f, 0.096f, 0.102f, LampShape.ROUND_HALO_RING),
    frontMirrorLeft = PointAnchor(0.056f, 0.285f),
    frontMirrorRight = PointAnchor(0.944f, 0.285f),
    // FRONT_SIDE (black canonical left-facing; renderer mirrors horizontally because raw PNG faces right)
    frontSideNearHead = LampRect(0.252f, 0.462f, 0.060f, 0.110f, LampShape.ROUND_HALO_RING),
    frontSideFarHead = LampRect(0.030f, 0.458f, 0.020f, 0.074f, LampShape.SLIM_LED_STRIP),
    frontSideNearFog = LampRect(0.218f, 0.676f, 0.050f, 0.026f, LampShape.SLIM_LED_STRIP),
    frontSideTailPeek = LampRect(0.985f, 0.425f, 0.014f, 0.064f, LampShape.SLIM_LED_STRIP),
    frontSideNearSignal = LampRect(0.252f, 0.462f, 0.056f, 0.098f, LampShape.ROUND_HALO_RING),
    frontSideNearMirror = PointAnchor(0.578f, 0.272f),
    frontSideFarSignal = LampRect(0.030f, 0.458f, 0.018f, 0.062f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.406f, v = 0.778f, rxFracOfW = 0.056f, ryFracOfH = 0.140f),
        WheelOverlaySpec(u = 0.888f, v = 0.720f, rxFracOfW = 0.042f, ryFracOfH = 0.120f)
    ),
    // SIDE (faces right)
    sideHead = LampRect(0.950f, 0.495f, 0.036f, 0.106f, LampShape.HOLLOW_SQUARE_RING),
    sideTail = LampRect(0.062f, 0.440f, 0.026f, 0.138f, LampShape.HOLLOW_SQUARE_RING),
    sideFrontSignal = LampRect(0.950f, 0.495f, 0.032f, 0.072f, LampShape.SLIM_LED_STRIP),
    sideMirror = PointAnchor(0.648f, 0.312f),
    sideRearSignal = LampRect(0.062f, 0.445f, 0.024f, 0.050f, LampShape.SLIM_LED_STRIP),
    sideWheels = SideWheelPair(rearU = 0.226f, frontU = 0.816f, hubV = 0.775f, rimH = 0.132f),
    // REAR_SIDE (twin stacked hollow square LED taillight cubes per side)
    rearSideNearTails = listOf(
        LampRect(0.376f, 0.396f, 0.048f, 0.070f, LampShape.HOLLOW_SQUARE_RING),
        LampRect(0.376f, 0.496f, 0.048f, 0.072f, LampShape.HOLLOW_SQUARE_RING)
    ),
    rearSideFarTails = listOf(
        LampRect(0.022f, 0.398f, 0.022f, 0.066f, LampShape.HOLLOW_SQUARE_RING),
        LampRect(0.022f, 0.490f, 0.022f, 0.066f, LampShape.HOLLOW_SQUARE_RING)
    ),
    rearSideThirdBrake = LineAnchor(0.135f, 0.068f, 0.245f, 0.060f),
    rearSideNearSignal = LampRect(0.376f, 0.446f, 0.046f, 0.036f, LampShape.SLIM_LED_STRIP),
    rearSideNearMirror = PointAnchor(0.855f, 0.310f),
    rearSideFarSignal = LampRect(0.022f, 0.444f, 0.022f, 0.034f, LampShape.SLIM_LED_STRIP),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.556f, v = 0.798f, rxFracOfW = 0.048f, ryFracOfH = 0.136f),
        WheelOverlaySpec(u = 0.934f, v = 0.732f, rxFracOfW = 0.030f, ryFracOfH = 0.106f)
    ),
    // REAR
    rearLeftTails = listOf(
        LampRect(0.095f, 0.402f, 0.062f, 0.074f, LampShape.HOLLOW_SQUARE_RING),
        LampRect(0.095f, 0.506f, 0.062f, 0.078f, LampShape.HOLLOW_SQUARE_RING)
    ),
    rearRightTails = listOf(
        LampRect(0.905f, 0.402f, 0.062f, 0.074f, LampShape.HOLLOW_SQUARE_RING),
        LampRect(0.905f, 0.506f, 0.062f, 0.078f, LampShape.HOLLOW_SQUARE_RING)
    ),
    rearThirdBrake = LineAnchor(0.395f, 0.088f, 0.605f, 0.088f),
    rearLeftSignal = LampRect(0.095f, 0.454f, 0.056f, 0.034f, LampShape.SLIM_LED_STRIP),
    rearRightSignal = LampRect(0.905f, 0.454f, 0.056f, 0.034f, LampShape.SLIM_LED_STRIP)
)

private val CALIBRATION_HAVAL_H9_2026_GREY = CALIBRATION_HAVAL_H9_2026_BLACK.copy(
    frontSideNearHead = LampRect(0.238f, 0.464f, 0.058f, 0.110f, LampShape.ROUND_HALO_RING),
    frontSideFarHead = LampRect(0.032f, 0.460f, 0.020f, 0.072f, LampShape.SLIM_LED_STRIP),
    frontSideNearFog = LampRect(0.214f, 0.674f, 0.050f, 0.026f, LampShape.SLIM_LED_STRIP),
    frontSideTailPeek = LampRect(0.985f, 0.430f, 0.014f, 0.064f, LampShape.SLIM_LED_STRIP),
    frontSideNearSignal = LampRect(0.238f, 0.464f, 0.054f, 0.098f, LampShape.ROUND_HALO_RING),
    frontSideNearMirror = PointAnchor(0.562f, 0.278f),
    frontSideFarSignal = LampRect(0.032f, 0.460f, 0.018f, 0.062f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.386f, v = 0.780f, rxFracOfW = 0.056f, ryFracOfH = 0.140f),
        WheelOverlaySpec(u = 0.878f, v = 0.772f, rxFracOfW = 0.042f, ryFracOfH = 0.130f)
    )
)

private val CALIBRATION_HAVAL_H9_2026_WHITE = CALIBRATION_HAVAL_H9_2026_BLACK.copy(
    frontSideNearHead = LampRect(0.324f, 0.488f, 0.068f, 0.118f, LampShape.ROUND_HALO_RING),
    frontSideFarHead = LampRect(0.030f, 0.478f, 0.022f, 0.080f, LampShape.SLIM_LED_STRIP),
    frontSideNearFog = LampRect(0.304f, 0.715f, 0.056f, 0.030f, LampShape.SLIM_LED_STRIP),
    frontSideTailPeek = LampRect(0.985f, 0.405f, 0.014f, 0.064f, LampShape.SLIM_LED_STRIP),
    frontSideNearSignal = LampRect(0.324f, 0.488f, 0.062f, 0.104f, LampShape.ROUND_HALO_RING),
    frontSideNearMirror = PointAnchor(0.640f, 0.280f),
    frontSideFarSignal = LampRect(0.030f, 0.478f, 0.020f, 0.068f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.488f, v = 0.782f, rxFracOfW = 0.054f, ryFracOfH = 0.138f),
        WheelOverlaySpec(u = 0.912f, v = 0.692f, rxFracOfW = 0.036f, ryFracOfH = 0.116f)
    )
)

// =================================================================================================
// 3. TOYOTA PRADO 2014–2018 (Teardrop LED DRL Headlamps + Round Fogs + Bold Vertical Taillights)
// =================================================================================================

private val CALIBRATION_TOYOTA_PRADO_2014_BLACK = VehicleLightingCalibration(
    modelId = "toyota_prado_2014",
    wheelRimStyle = VehicleWheelRimStyle.TOYOTA_PRADO_12_SPOKE,
    // FRONT
    frontHeadLeft = LampRect(0.148f, 0.476f, 0.140f, 0.090f, LampShape.SWEPT_HEADLAMP_LEFT),
    frontHeadRight = LampRect(0.852f, 0.476f, 0.140f, 0.090f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontDrlLeft = LineAnchor(0.196f, 0.492f, 0.242f, 0.590f),
    frontDrlRight = LineAnchor(0.804f, 0.492f, 0.758f, 0.590f),
    frontFogLeft = LampRect(0.088f, 0.692f, 0.052f, 0.050f, LampShape.ROUND_PROJECTOR),
    frontFogRight = LampRect(0.912f, 0.692f, 0.052f, 0.050f, LampShape.ROUND_PROJECTOR),
    frontSignalLeft = LampRect(0.098f, 0.432f, 0.052f, 0.044f, LampShape.SLIM_LED_STRIP),
    frontSignalRight = LampRect(0.902f, 0.432f, 0.052f, 0.044f, LampShape.SLIM_LED_STRIP),
    frontMirrorLeft = PointAnchor(0.048f, 0.268f),
    frontMirrorRight = PointAnchor(0.952f, 0.268f),
    // FRONT_SIDE (black framing)
    frontSideNearHead = LampRect(0.415f, 0.428f, 0.128f, 0.086f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontSideNearDrl = LineAnchor(0.352f, 0.495f, 0.318f, 0.562f),
    frontSideFarHead = LampRect(0.045f, 0.405f, 0.038f, 0.060f, LampShape.ROUND_PROJECTOR),
    frontSideNearFog = LampRect(0.428f, 0.665f, 0.042f, 0.046f, LampShape.ROUND_PROJECTOR),
    frontSideTailPeek = LampRect(0.978f, 0.305f, 0.018f, 0.068f, LampShape.VERTICAL_C_BAR),
    frontSideNearSignal = LampRect(0.464f, 0.398f, 0.054f, 0.040f, LampShape.SLIM_LED_STRIP),
    frontSideNearMirror = PointAnchor(0.718f, 0.252f),
    frontSideFarSignal = LampRect(0.044f, 0.402f, 0.034f, 0.044f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.570f, v = 0.785f, rxFracOfW = 0.056f, ryFracOfH = 0.142f),
        WheelOverlaySpec(u = 0.924f, v = 0.672f, rxFracOfW = 0.032f, ryFracOfH = 0.114f)
    ),
    // SIDE
    sideHead = LampRect(0.938f, 0.455f, 0.054f, 0.072f, LampShape.SWEPT_HEADLAMP_RIGHT),
    sideTail = LampRect(0.044f, 0.348f, 0.048f, 0.142f, LampShape.VERTICAL_C_BAR),
    sideFrontSignal = LampRect(0.928f, 0.432f, 0.040f, 0.042f, LampShape.SLIM_LED_STRIP),
    sideMirror = PointAnchor(0.652f, 0.305f),
    sideRearSignal = LampRect(0.044f, 0.392f, 0.038f, 0.040f, LampShape.SLIM_LED_STRIP),
    sideWheels = SideWheelPair(rearU = 0.212f, frontU = 0.816f, hubV = 0.798f, rimH = 0.132f),
    // REAR_SIDE
    rearSideNearTails = listOf(LampRect(0.344f, 0.358f, 0.078f, 0.170f, LampShape.VERTICAL_C_BAR)),
    rearSideFarTails = listOf(LampRect(0.025f, 0.352f, 0.036f, 0.140f, LampShape.VERTICAL_C_BAR)),
    rearSideThirdBrake = LineAnchor(0.145f, 0.082f, 0.205f, 0.078f),
    rearSideNearSignal = LampRect(0.342f, 0.398f, 0.062f, 0.044f, LampShape.SLIM_LED_STRIP),
    rearSideNearMirror = PointAnchor(0.848f, 0.285f),
    rearSideFarSignal = LampRect(0.024f, 0.390f, 0.030f, 0.040f, LampShape.SLIM_LED_STRIP),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.520f, v = 0.798f, rxFracOfW = 0.052f, ryFracOfH = 0.136f),
        WheelOverlaySpec(u = 0.922f, v = 0.702f, rxFracOfW = 0.032f, ryFracOfH = 0.112f)
    ),
    // REAR
    rearLeftTails = listOf(LampRect(0.078f, 0.356f, 0.092f, 0.180f, LampShape.VERTICAL_C_BAR)),
    rearRightTails = listOf(LampRect(0.922f, 0.356f, 0.092f, 0.180f, LampShape.VERTICAL_C_BAR)),
    rearThirdBrake = LineAnchor(0.425f, 0.072f, 0.575f, 0.072f),
    rearLeftSignal = LampRect(0.082f, 0.370f, 0.068f, 0.044f, LampShape.SLIM_LED_STRIP),
    rearRightSignal = LampRect(0.918f, 0.370f, 0.068f, 0.044f, LampShape.SLIM_LED_STRIP)
)

private val CALIBRATION_TOYOTA_PRADO_2014_LIGHT = CALIBRATION_TOYOTA_PRADO_2014_BLACK.copy(
    // White & Grey Prado 2014 share an identical front_side framing distinct from Black
    frontSideNearHead = LampRect(0.324f, 0.448f, 0.130f, 0.082f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontSideNearDrl = LineAnchor(0.265f, 0.515f, 0.242f, 0.580f),
    frontSideFarHead = LampRect(0.036f, 0.432f, 0.036f, 0.058f, LampShape.ROUND_PROJECTOR),
    frontSideNearFog = LampRect(0.332f, 0.682f, 0.040f, 0.046f, LampShape.ROUND_PROJECTOR),
    frontSideTailPeek = LampRect(0.976f, 0.305f, 0.018f, 0.068f, LampShape.VERTICAL_C_BAR),
    frontSideNearSignal = LampRect(0.378f, 0.412f, 0.054f, 0.038f, LampShape.SLIM_LED_STRIP),
    frontSideNearMirror = PointAnchor(0.642f, 0.268f),
    frontSideFarSignal = LampRect(0.034f, 0.422f, 0.032f, 0.042f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.488f, v = 0.790f, rxFracOfW = 0.056f, ryFracOfH = 0.144f),
        WheelOverlaySpec(u = 0.902f, v = 0.706f, rxFracOfW = 0.034f, ryFracOfH = 0.120f)
    )
)

// =================================================================================================
// 4. TOYOTA PRADO 2012 (Tall Swept Halogen/HID Headlamps + Round Fogs + Bold Vertical Taillights)
// =================================================================================================

private val CALIBRATION_TOYOTA_PRADO_2012_BLACK = VehicleLightingCalibration(
    modelId = "toyota_prado_2012",
    wheelRimStyle = VehicleWheelRimStyle.TOYOTA_PRADO_12_SPOKE,
    // FRONT
    frontHeadLeft = LampRect(0.140f, 0.472f, 0.145f, 0.118f, LampShape.SWEPT_HEADLAMP_LEFT),
    frontHeadRight = LampRect(0.860f, 0.472f, 0.145f, 0.118f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontDrlLeft = null,
    frontDrlRight = null,
    frontFogLeft = LampRect(0.076f, 0.696f, 0.048f, 0.048f, LampShape.ROUND_PROJECTOR),
    frontFogRight = LampRect(0.924f, 0.696f, 0.048f, 0.048f, LampShape.ROUND_PROJECTOR),
    frontSignalLeft = LampRect(0.086f, 0.425f, 0.048f, 0.052f, LampShape.SLIM_LED_STRIP),
    frontSignalRight = LampRect(0.914f, 0.425f, 0.048f, 0.052f, LampShape.SLIM_LED_STRIP),
    frontMirrorLeft = PointAnchor(0.090f, 0.258f),
    frontMirrorRight = PointAnchor(0.910f, 0.258f),
    // FRONT_SIDE (black framing)
    frontSideNearHead = LampRect(0.464f, 0.455f, 0.140f, 0.112f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontSideFarHead = LampRect(0.068f, 0.435f, 0.044f, 0.076f, LampShape.ROUND_PROJECTOR),
    frontSideNearFog = LampRect(0.482f, 0.692f, 0.042f, 0.046f, LampShape.ROUND_PROJECTOR),
    frontSideTailPeek = LampRect(0.962f, 0.245f, 0.020f, 0.062f, LampShape.VERTICAL_C_BAR),
    frontSideNearSignal = LampRect(0.522f, 0.412f, 0.052f, 0.046f, LampShape.SLIM_LED_STRIP),
    frontSideNearMirror = PointAnchor(0.772f, 0.252f),
    frontSideFarSignal = LampRect(0.066f, 0.425f, 0.036f, 0.048f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.636f, v = 0.768f, rxFracOfW = 0.048f, ryFracOfH = 0.136f),
        WheelOverlaySpec(u = 0.930f, v = 0.595f, rxFracOfW = 0.026f, ryFracOfH = 0.102f)
    ),
    // SIDE
    sideHead = LampRect(0.922f, 0.456f, 0.060f, 0.088f, LampShape.SWEPT_HEADLAMP_RIGHT),
    sideTail = LampRect(0.048f, 0.342f, 0.048f, 0.148f, LampShape.VERTICAL_C_BAR),
    sideFrontSignal = LampRect(0.912f, 0.428f, 0.040f, 0.044f, LampShape.SLIM_LED_STRIP),
    sideMirror = PointAnchor(0.648f, 0.308f),
    sideRearSignal = LampRect(0.048f, 0.382f, 0.040f, 0.042f, LampShape.SLIM_LED_STRIP),
    sideWheels = SideWheelPair(rearU = 0.214f, frontU = 0.812f, hubV = 0.790f, rimH = 0.132f),
    // REAR_SIDE
    rearSideNearTails = listOf(LampRect(0.355f, 0.354f, 0.080f, 0.168f, LampShape.VERTICAL_C_BAR)),
    rearSideFarTails = listOf(LampRect(0.036f, 0.345f, 0.034f, 0.136f, LampShape.VERTICAL_C_BAR)),
    rearSideThirdBrake = LineAnchor(0.148f, 0.095f, 0.205f, 0.092f),
    rearSideNearSignal = LampRect(0.352f, 0.398f, 0.062f, 0.044f, LampShape.SLIM_LED_STRIP),
    rearSideNearMirror = PointAnchor(0.858f, 0.296f),
    rearSideFarSignal = LampRect(0.034f, 0.385f, 0.028f, 0.040f, LampShape.SLIM_LED_STRIP),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.546f, v = 0.792f, rxFracOfW = 0.050f, ryFracOfH = 0.134f),
        WheelOverlaySpec(u = 0.928f, v = 0.656f, rxFracOfW = 0.028f, ryFracOfH = 0.104f)
    ),
    // REAR
    rearLeftTails = listOf(LampRect(0.076f, 0.365f, 0.092f, 0.180f, LampShape.VERTICAL_C_BAR)),
    rearRightTails = listOf(LampRect(0.924f, 0.365f, 0.092f, 0.180f, LampShape.VERTICAL_C_BAR)),
    rearThirdBrake = LineAnchor(0.422f, 0.080f, 0.578f, 0.080f),
    rearLeftSignal = LampRect(0.072f, 0.408f, 0.068f, 0.044f, LampShape.SLIM_LED_STRIP),
    rearRightSignal = LampRect(0.928f, 0.408f, 0.068f, 0.044f, LampShape.SLIM_LED_STRIP)
)

private val CALIBRATION_TOYOTA_PRADO_2012_LIGHT = CALIBRATION_TOYOTA_PRADO_2012_BLACK.copy(
    frontSideNearHead = LampRect(0.412f, 0.456f, 0.150f, 0.114f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontSideFarHead = LampRect(0.056f, 0.435f, 0.042f, 0.076f, LampShape.ROUND_PROJECTOR),
    frontSideNearFog = LampRect(0.425f, 0.706f, 0.040f, 0.046f, LampShape.ROUND_PROJECTOR),
    frontSideTailPeek = LampRect(0.972f, 0.242f, 0.020f, 0.062f, LampShape.VERTICAL_C_BAR),
    frontSideNearSignal = LampRect(0.478f, 0.408f, 0.052f, 0.046f, LampShape.SLIM_LED_STRIP),
    frontSideNearMirror = PointAnchor(0.760f, 0.242f),
    frontSideFarSignal = LampRect(0.054f, 0.420f, 0.034f, 0.046f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.602f, v = 0.782f, rxFracOfW = 0.052f, ryFracOfH = 0.140f),
        WheelOverlaySpec(u = 0.934f, v = 0.592f, rxFracOfW = 0.028f, ryFracOfH = 0.106f)
    )
)

// =================================================================================================
// 5. JEEP CHEROKEE 2014–2018 (Split-Level DRL Eyebrow + Mid Projectors + Sleek Wraparound Wing Tails)
// =================================================================================================

private val CALIBRATION_JEEP_CHEROKEE_2015 = VehicleLightingCalibration(
    modelId = "jeep_cherokee_2015",
    wheelRimStyle = VehicleWheelRimStyle.JEEP_CHEROKEE_5_Y_SPOKE,
    // FRONT
    frontHeadLeft = LampRect(0.132f, 0.568f, 0.102f, 0.054f, LampShape.ROUND_PROJECTOR),
    frontHeadRight = LampRect(0.868f, 0.568f, 0.102f, 0.054f, LampShape.ROUND_PROJECTOR),
    frontDrlLeft = LineAnchor(0.054f, 0.415f, 0.172f, 0.445f),
    frontDrlRight = LineAnchor(0.946f, 0.415f, 0.828f, 0.445f),
    frontFogLeft = LampRect(0.112f, 0.738f, 0.046f, 0.048f, LampShape.ROUND_PROJECTOR),
    frontFogRight = LampRect(0.888f, 0.738f, 0.046f, 0.048f, LampShape.ROUND_PROJECTOR),
    frontSignalLeft = LampRect(0.105f, 0.428f, 0.112f, 0.036f, LampShape.SLEEK_WING_LEFT),
    frontSignalRight = LampRect(0.895f, 0.428f, 0.112f, 0.036f, LampShape.SLEEK_WING_RIGHT),
    frontMirrorLeft = PointAnchor(0.052f, 0.252f),
    frontMirrorRight = PointAnchor(0.948f, 0.252f),
    // FRONT_SIDE
    frontSideNearHead = LampRect(0.384f, 0.592f, 0.088f, 0.052f, LampShape.ROUND_PROJECTOR),
    frontSideNearDrl = LineAnchor(0.352f, 0.472f, 0.506f, 0.432f),
    frontSideFarHead = LampRect(0.024f, 0.560f, 0.026f, 0.052f, LampShape.ROUND_PROJECTOR),
    frontSideNearFog = LampRect(0.414f, 0.752f, 0.034f, 0.042f, LampShape.ROUND_PROJECTOR),
    frontSideTailPeek = LampRect(0.980f, 0.308f, 0.016f, 0.048f, LampShape.SLIM_LED_STRIP),
    frontSideNearSignal = LampRect(0.476f, 0.442f, 0.072f, 0.032f, LampShape.SLIM_LED_STRIP),
    frontSideNearMirror = PointAnchor(0.736f, 0.280f),
    frontSideFarSignal = LampRect(0.032f, 0.452f, 0.026f, 0.036f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.592f, v = 0.788f, rxFracOfW = 0.062f, ryFracOfH = 0.142f),
        WheelOverlaySpec(u = 0.948f, v = 0.668f, rxFracOfW = 0.030f, ryFracOfH = 0.112f)
    ),
    // SIDE
    sideHead = LampRect(0.970f, 0.602f, 0.032f, 0.058f, LampShape.ROUND_PROJECTOR),
    sideHeadDrl = LineAnchor(0.892f, 0.478f, 0.968f, 0.492f),
    sideTail = LampRect(0.042f, 0.370f, 0.054f, 0.066f, LampShape.SLEEK_WING_LEFT),
    sideFrontSignal = LampRect(0.922f, 0.482f, 0.058f, 0.030f, LampShape.SLIM_LED_STRIP),
    sideMirror = PointAnchor(0.646f, 0.342f),
    sideRearSignal = LampRect(0.040f, 0.370f, 0.044f, 0.042f, LampShape.SLIM_LED_STRIP),
    sideWheels = SideWheelPair(rearU = 0.188f, frontU = 0.806f, hubV = 0.798f, rimH = 0.132f),
    // REAR_SIDE (calibrated directly onto Cherokee's rear hub 0.474 and wraparound wing tail 0.248)
    rearSideNearTails = listOf(LampRect(0.248f, 0.382f, 0.148f, 0.066f, LampShape.SLEEK_WING_RIGHT)),
    rearSideFarTails = listOf(LampRect(0.034f, 0.368f, 0.036f, 0.062f, LampShape.SLEEK_WING_LEFT)),
    rearSideThirdBrake = LineAnchor(0.155f, 0.145f, 0.215f, 0.145f),
    rearSideNearSignal = LampRect(0.245f, 0.380f, 0.110f, 0.036f, LampShape.SLIM_LED_STRIP),
    rearSideNearMirror = PointAnchor(0.840f, 0.332f),
    rearSideFarSignal = LampRect(0.032f, 0.368f, 0.030f, 0.036f, LampShape.SLIM_LED_STRIP),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.474f, v = 0.798f, rxFracOfW = 0.052f, ryFracOfH = 0.132f),
        WheelOverlaySpec(u = 0.922f, v = 0.686f, rxFracOfW = 0.042f, ryFracOfH = 0.106f)
    ),
    // REAR
    rearLeftTails = listOf(LampRect(0.180f, 0.386f, 0.220f, 0.074f, LampShape.SLEEK_WING_LEFT)),
    rearRightTails = listOf(LampRect(0.820f, 0.386f, 0.220f, 0.074f, LampShape.SLEEK_WING_RIGHT)),
    rearThirdBrake = LineAnchor(0.398f, 0.148f, 0.602f, 0.148f),
    rearLeftSignal = LampRect(0.168f, 0.386f, 0.145f, 0.038f, LampShape.SLIM_LED_STRIP),
    rearRightSignal = LampRect(0.832f, 0.386f, 0.145f, 0.038f, LampShape.SLIM_LED_STRIP)
)

// =================================================================================================
// 6. KIA OPTIMA 2014–2015 (Swept Sport Headlamps + LED Brow + Wide Sleek Wraparound Sedan Tails)
// =================================================================================================

private val CALIBRATION_KIA_OPTIMA_2015 = VehicleLightingCalibration(
    modelId = "kia_optima_2015",
    wheelRimStyle = VehicleWheelRimStyle.KIA_OPTIMA_10_SPOKE_SPORT,
    // FRONT
    frontHeadLeft = LampRect(0.172f, 0.502f, 0.165f, 0.086f, LampShape.SWEPT_HEADLAMP_LEFT),
    frontHeadRight = LampRect(0.828f, 0.502f, 0.165f, 0.086f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontDrlLeft = LineAnchor(0.094f, 0.432f, 0.232f, 0.480f),
    frontDrlRight = LineAnchor(0.906f, 0.432f, 0.768f, 0.480f),
    frontFogLeft = LampRect(0.118f, 0.742f, 0.082f, 0.056f, LampShape.SLEEK_WING_LEFT),
    frontFogRight = LampRect(0.882f, 0.742f, 0.082f, 0.056f, LampShape.SLEEK_WING_RIGHT),
    frontSignalLeft = LampRect(0.092f, 0.468f, 0.042f, 0.066f, LampShape.SLIM_LED_STRIP),
    frontSignalRight = LampRect(0.908f, 0.468f, 0.042f, 0.066f, LampShape.SLIM_LED_STRIP),
    frontMirrorLeft = PointAnchor(0.048f, 0.254f),
    frontMirrorRight = PointAnchor(0.952f, 0.254f),
    // FRONT_SIDE
    frontSideNearHead = LampRect(0.340f, 0.514f, 0.165f, 0.084f, LampShape.SWEPT_HEADLAMP_RIGHT),
    frontSideNearDrl = LineAnchor(0.274f, 0.494f, 0.422f, 0.445f),
    frontSideFarHead = LampRect(0.036f, 0.508f, 0.028f, 0.054f, LampShape.ROUND_PROJECTOR),
    frontSideNearFog = LampRect(0.342f, 0.768f, 0.076f, 0.052f, LampShape.SLEEK_WING_RIGHT),
    frontSideTailPeek = LampRect(0.972f, 0.292f, 0.026f, 0.052f, LampShape.SLEEK_WING_RIGHT),
    frontSideNearSignal = LampRect(0.408f, 0.482f, 0.048f, 0.056f, LampShape.SLIM_LED_STRIP),
    frontSideNearMirror = PointAnchor(0.678f, 0.255f),
    frontSideFarSignal = LampRect(0.036f, 0.508f, 0.024f, 0.044f, LampShape.SLIM_LED_STRIP),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.520f, v = 0.768f, rxFracOfW = 0.060f, ryFracOfH = 0.168f),
        WheelOverlaySpec(u = 0.928f, v = 0.648f, rxFracOfW = 0.032f, ryFracOfH = 0.142f)
    ),
    // SIDE
    sideHead = LampRect(0.946f, 0.495f, 0.072f, 0.068f, LampShape.SWEPT_HEADLAMP_RIGHT),
    sideTail = LampRect(0.066f, 0.348f, 0.108f, 0.088f, LampShape.SLEEK_WING_LEFT),
    sideFrontSignal = LampRect(0.922f, 0.472f, 0.044f, 0.042f, LampShape.SLIM_LED_STRIP),
    sideMirror = PointAnchor(0.658f, 0.280f),
    sideRearSignal = LampRect(0.048f, 0.348f, 0.054f, 0.050f, LampShape.SLIM_LED_STRIP),
    sideWheels = SideWheelPair(rearU = 0.220f, frontU = 0.828f, hubV = 0.762f, rimH = 0.165f),
    // REAR_SIDE
    rearSideNearTails = listOf(LampRect(0.326f, 0.366f, 0.205f, 0.104f, LampShape.SLEEK_WING_RIGHT)),
    rearSideFarTails = listOf(LampRect(0.046f, 0.358f, 0.052f, 0.092f, LampShape.SLEEK_WING_LEFT)),
    rearSideThirdBrake = LineAnchor(0.245f, 0.212f, 0.312f, 0.212f),
    rearSideNearSignal = LampRect(0.382f, 0.348f, 0.088f, 0.048f, LampShape.SLIM_LED_STRIP),
    rearSideNearMirror = PointAnchor(0.855f, 0.242f),
    rearSideFarSignal = LampRect(0.042f, 0.355f, 0.042f, 0.046f, LampShape.SLIM_LED_STRIP),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.546f, v = 0.758f, rxFracOfW = 0.048f, ryFracOfH = 0.164f),
        WheelOverlaySpec(u = 0.948f, v = 0.610f, rxFracOfW = 0.032f, ryFracOfH = 0.132f)
    ),
    // REAR
    rearLeftTails = listOf(LampRect(0.180f, 0.376f, 0.250f, 0.108f, LampShape.SLEEK_WING_LEFT)),
    rearRightTails = listOf(LampRect(0.820f, 0.376f, 0.250f, 0.108f, LampShape.SLEEK_WING_RIGHT)),
    rearThirdBrake = LineAnchor(0.435f, 0.210f, 0.565f, 0.210f),
    rearLeftSignal = LampRect(0.104f, 0.362f, 0.072f, 0.048f, LampShape.SLIM_LED_STRIP),
    rearRightSignal = LampRect(0.896f, 0.362f, 0.072f, 0.048f, LampShape.SLIM_LED_STRIP)
)

internal fun resolveVehicleLightingCalibration(
    vehicleModelId: String,
    vehicleColorId: String = "black"
): VehicleLightingCalibration {
    val normColor = vehicleColorId.lowercase()
    return when (vehicleModelId) {
        "haval_h9_2026" -> when (normColor) {
            "grey" -> CALIBRATION_HAVAL_H9_2026_GREY
            "white" -> CALIBRATION_HAVAL_H9_2026_WHITE
            else -> CALIBRATION_HAVAL_H9_2026_BLACK
        }
        "toyota_prado_2014" -> if (normColor == "black") {
            CALIBRATION_TOYOTA_PRADO_2014_BLACK
        } else {
            CALIBRATION_TOYOTA_PRADO_2014_LIGHT
        }
        "toyota_prado_2012" -> if (normColor == "black") {
            CALIBRATION_TOYOTA_PRADO_2012_BLACK
        } else {
            CALIBRATION_TOYOTA_PRADO_2012_LIGHT
        }
        "jeep_cherokee_2015" -> CALIBRATION_JEEP_CHEROKEE_2015
        "kia_optima_2015" -> CALIBRATION_KIA_OPTIMA_2015
        else -> when (normColor) {
            "white" -> CALIBRATION_HAVAL_H9_2022_WHITE
            "grey" -> CALIBRATION_HAVAL_H9_2022_GREY
            else -> CALIBRATION_HAVAL_H9_2022_BLACK
        }
    }
}
