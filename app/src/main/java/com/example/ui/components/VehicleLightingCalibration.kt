package com.example.ui.components

import androidx.compose.runtime.Immutable

internal enum class VehicleWheelRimStyle {
    HAVAL_H9_2022_OEM_PHOTO,
    HAVAL_H9_2026_TURBINE,
    TOYOTA_PRADO_12_SPOKE,
    JEEP_CHEROKEE_5_Y_SPOKE,
    KIA_OPTIMA_10_SPOKE_SPORT
}

@Immutable
internal data class LampRect(
    val u: Float,
    val v: Float,
    val wFrac: Float,
    val hFrac: Float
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
 * Pixel-calibrated lighting and wheel anchor map for a catalog vehicle model+color across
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
 * canonical LEFT orientation (currently `car_h9_2026_black_front_side.png`).
 */
internal fun isFrontSideRawFacingRight(
    vehicleModelId: String,
    vehicleColorId: String
): Boolean = vehicleModelId == "haval_h9_2026" && vehicleColorId.equals("black", ignoreCase = true)

private val CALIBRATION_HAVAL_H9_2022 = VehicleLightingCalibration(
    modelId = "haval_h9_2022",
    wheelRimStyle = VehicleWheelRimStyle.HAVAL_H9_2022_OEM_PHOTO,
    // FRONT
    frontHeadLeft = LampRect(0.115f, 0.388f, 0.118f, 0.072f),
    frontHeadRight = LampRect(0.885f, 0.388f, 0.118f, 0.072f),
    frontDrlLeft = LineAnchor(0.064f, 0.436f, 0.200f, 0.448f),
    frontDrlRight = LineAnchor(0.936f, 0.436f, 0.800f, 0.448f),
    frontFogLeft = LampRect(0.088f, 0.625f, 0.056f, 0.044f),
    frontFogRight = LampRect(0.912f, 0.625f, 0.056f, 0.044f),
    frontSignalLeft = LampRect(0.158f, 0.395f, 0.078f, 0.058f),
    frontSignalRight = LampRect(0.842f, 0.395f, 0.078f, 0.058f),
    frontMirrorLeft = PointAnchor(0.045f, 0.252f),
    frontMirrorRight = PointAnchor(0.955f, 0.252f),
    // FRONT_SIDE
    frontSideNearHead = LampRect(0.385f, 0.405f, 0.082f, 0.068f),
    frontSideFarHead = LampRect(0.042f, 0.400f, 0.048f, 0.056f),
    frontSideNearFog = LampRect(0.382f, 0.620f, 0.044f, 0.040f),
    frontSideTailPeek = LampRect(0.968f, 0.290f, 0.022f, 0.058f),
    frontSideNearSignal = LampRect(0.355f, 0.412f, 0.068f, 0.058f),
    frontSideNearMirror = PointAnchor(0.708f, 0.258f),
    frontSideFarSignal = LampRect(0.042f, 0.402f, 0.044f, 0.052f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.556f, v = 0.774f, rxFracOfW = 0.044f, ryFracOfH = 0.120f),
        WheelOverlaySpec(u = 0.922f, v = 0.692f, rxFracOfW = 0.027f, ryFracOfH = 0.090f)
    ),
    // SIDE
    sideHead = LampRect(0.936f, 0.428f, 0.044f, 0.072f),
    sideTail = LampRect(0.082f, 0.382f, 0.042f, 0.112f),
    sideTailPillar = LineAnchor(0.114f, 0.188f, 0.090f, 0.315f),
    sideFrontSignal = LampRect(0.930f, 0.445f, 0.040f, 0.062f),
    sideMirror = PointAnchor(0.675f, 0.305f),
    sideRearSignal = LampRect(0.078f, 0.432f, 0.038f, 0.068f),
    sideWheels = SideWheelPair(rearU = 0.258f, frontU = 0.822f, hubV = 0.774f, rimH = 0.118f),
    // REAR_SIDE
    rearSideNearTails = listOf(LampRect(0.348f, 0.382f, 0.056f, 0.114f)),
    rearSideFarTails = listOf(LampRect(0.038f, 0.390f, 0.042f, 0.105f)),
    rearSideNearPillar = LineAnchor(0.362f, 0.165f, 0.354f, 0.315f),
    rearSideFarPillar = LineAnchor(0.076f, 0.205f, 0.044f, 0.325f),
    rearSideThirdBrake = LineAnchor(0.158f, 0.072f, 0.248f, 0.062f),
    rearSideNearSignal = LampRect(0.344f, 0.432f, 0.054f, 0.072f),
    rearSideNearMirror = PointAnchor(0.858f, 0.338f),
    rearSideFarSignal = LampRect(0.036f, 0.432f, 0.040f, 0.068f),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.552f, v = 0.785f, rxFracOfW = 0.044f, ryFracOfH = 0.118f),
        WheelOverlaySpec(u = 0.928f, v = 0.735f, rxFracOfW = 0.027f, ryFracOfH = 0.094f),
        WheelOverlaySpec(u = 0.146f, v = 0.398f, rxFracOfW = 0.052f, ryFracOfH = 0.124f, isSpareWheel = true)
    ),
    // REAR
    rearLeftTails = listOf(LampRect(0.096f, 0.415f, 0.072f, 0.118f)),
    rearRightTails = listOf(LampRect(0.904f, 0.415f, 0.072f, 0.118f)),
    rearLeftPillar = LineAnchor(0.142f, 0.195f, 0.106f, 0.345f),
    rearRightPillar = LineAnchor(0.858f, 0.195f, 0.894f, 0.345f),
    rearThirdBrake = LineAnchor(0.395f, 0.084f, 0.605f, 0.084f),
    rearLeftSignal = LampRect(0.096f, 0.454f, 0.068f, 0.074f),
    rearRightSignal = LampRect(0.904f, 0.454f, 0.068f, 0.074f),
    rearSpareWheel = WheelOverlaySpec(u = 0.542f, v = 0.452f, rxFracOfW = 0.132f, ryFracOfH = 0.132f, isSpareWheel = true)
)

private val CALIBRATION_HAVAL_H9_2026_BLACK = VehicleLightingCalibration(
    modelId = "haval_h9_2026",
    wheelRimStyle = VehicleWheelRimStyle.HAVAL_H9_2026_TURBINE,
    // FRONT (signature round-in-square LED headlamps + horizontal DRL bar + lower rectangular fogs)
    frontHeadLeft = LampRect(0.122f, 0.492f, 0.112f, 0.118f),
    frontHeadRight = LampRect(0.878f, 0.492f, 0.112f, 0.118f),
    frontDrlLeft = LineAnchor(0.070f, 0.492f, 0.174f, 0.492f),
    frontDrlRight = LineAnchor(0.930f, 0.492f, 0.826f, 0.492f),
    frontFogLeft = LampRect(0.105f, 0.708f, 0.064f, 0.036f),
    frontFogRight = LampRect(0.895f, 0.708f, 0.064f, 0.036f),
    frontSignalLeft = LampRect(0.122f, 0.492f, 0.088f, 0.074f),
    frontSignalRight = LampRect(0.878f, 0.492f, 0.088f, 0.074f),
    frontMirrorLeft = PointAnchor(0.062f, 0.285f),
    frontMirrorRight = PointAnchor(0.938f, 0.285f),
    // FRONT_SIDE (black canonical left-facing; mirrored in renderer because raw PNG faces right)
    frontSideNearHead = LampRect(0.252f, 0.462f, 0.068f, 0.116f),
    frontSideFarHead = LampRect(0.030f, 0.458f, 0.024f, 0.086f),
    frontSideNearFog = LampRect(0.215f, 0.678f, 0.058f, 0.036f),
    frontSideTailPeek = LampRect(0.985f, 0.415f, 0.018f, 0.068f),
    frontSideNearSignal = LampRect(0.252f, 0.462f, 0.064f, 0.086f),
    frontSideNearMirror = PointAnchor(0.578f, 0.276f),
    frontSideFarSignal = LampRect(0.030f, 0.458f, 0.024f, 0.072f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.402f, v = 0.778f, rxFracOfW = 0.060f, ryFracOfH = 0.142f),
        WheelOverlaySpec(u = 0.888f, v = 0.722f, rxFracOfW = 0.042f, ryFracOfH = 0.118f)
    ),
    // SIDE (faces right)
    sideHead = LampRect(0.952f, 0.494f, 0.040f, 0.112f),
    sideTail = LampRect(0.064f, 0.435f, 0.030f, 0.144f),
    sideFrontSignal = LampRect(0.952f, 0.494f, 0.036f, 0.080f),
    sideMirror = PointAnchor(0.648f, 0.312f),
    sideRearSignal = LampRect(0.064f, 0.448f, 0.028f, 0.070f),
    sideWheels = SideWheelPair(rearU = 0.228f, frontU = 0.814f, hubV = 0.776f, rimH = 0.132f),
    // REAR_SIDE (twin stacked square LED taillight cubes per side)
    rearSideNearTails = listOf(
        LampRect(0.376f, 0.398f, 0.054f, 0.074f),
        LampRect(0.376f, 0.500f, 0.054f, 0.074f)
    ),
    rearSideFarTails = listOf(
        LampRect(0.022f, 0.402f, 0.028f, 0.070f),
        LampRect(0.022f, 0.496f, 0.028f, 0.070f)
    ),
    rearSideThirdBrake = LineAnchor(0.135f, 0.068f, 0.245f, 0.060f),
    rearSideNearSignal = LampRect(0.376f, 0.452f, 0.054f, 0.072f),
    rearSideNearMirror = PointAnchor(0.855f, 0.310f),
    rearSideFarSignal = LampRect(0.022f, 0.450f, 0.028f, 0.068f),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.556f, v = 0.794f, rxFracOfW = 0.050f, ryFracOfH = 0.136f),
        WheelOverlaySpec(u = 0.930f, v = 0.735f, rxFracOfW = 0.032f, ryFracOfH = 0.108f)
    ),
    // REAR (twin stacked square LED taillight cubes per side)
    rearLeftTails = listOf(
        LampRect(0.094f, 0.402f, 0.064f, 0.074f),
        LampRect(0.094f, 0.502f, 0.064f, 0.074f)
    ),
    rearRightTails = listOf(
        LampRect(0.906f, 0.402f, 0.064f, 0.074f),
        LampRect(0.906f, 0.502f, 0.064f, 0.074f)
    ),
    rearThirdBrake = LineAnchor(0.395f, 0.088f, 0.605f, 0.088f),
    rearLeftSignal = LampRect(0.094f, 0.455f, 0.064f, 0.076f),
    rearRightSignal = LampRect(0.906f, 0.455f, 0.064f, 0.076f)
)

private val CALIBRATION_HAVAL_H9_2026_GREY = CALIBRATION_HAVAL_H9_2026_BLACK.copy(
    frontSideNearHead = LampRect(0.236f, 0.468f, 0.064f, 0.114f),
    frontSideFarHead = LampRect(0.028f, 0.462f, 0.024f, 0.084f),
    frontSideNearFog = LampRect(0.204f, 0.672f, 0.056f, 0.034f),
    frontSideTailPeek = LampRect(0.984f, 0.425f, 0.018f, 0.064f),
    frontSideNearSignal = LampRect(0.236f, 0.468f, 0.060f, 0.082f),
    frontSideNearMirror = PointAnchor(0.562f, 0.278f),
    frontSideFarSignal = LampRect(0.028f, 0.462f, 0.022f, 0.072f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.376f, v = 0.782f, rxFracOfW = 0.058f, ryFracOfH = 0.145f),
        WheelOverlaySpec(u = 0.876f, v = 0.772f, rxFracOfW = 0.044f, ryFracOfH = 0.132f)
    )
)

private val CALIBRATION_HAVAL_H9_2026_WHITE = CALIBRATION_HAVAL_H9_2026_BLACK.copy(
    frontSideNearHead = LampRect(0.318f, 0.485f, 0.080f, 0.128f),
    frontSideFarHead = LampRect(0.030f, 0.478f, 0.026f, 0.098f),
    frontSideNearFog = LampRect(0.295f, 0.715f, 0.064f, 0.038f),
    frontSideTailPeek = LampRect(0.984f, 0.405f, 0.018f, 0.068f),
    frontSideNearSignal = LampRect(0.318f, 0.485f, 0.072f, 0.088f),
    frontSideNearMirror = PointAnchor(0.635f, 0.285f),
    frontSideFarSignal = LampRect(0.030f, 0.478f, 0.024f, 0.078f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.480f, v = 0.775f, rxFracOfW = 0.058f, ryFracOfH = 0.142f),
        WheelOverlaySpec(u = 0.910f, v = 0.695f, rxFracOfW = 0.036f, ryFracOfH = 0.115f)
    )
)

private val CALIBRATION_TOYOTA_PRADO_2014_BLACK = VehicleLightingCalibration(
    modelId = "toyota_prado_2014",
    wheelRimStyle = VehicleWheelRimStyle.TOYOTA_PRADO_12_SPOKE,
    // FRONT (teardrop LED DRL headlights + round bumper fogs)
    frontHeadLeft = LampRect(0.145f, 0.478f, 0.130f, 0.090f),
    frontHeadRight = LampRect(0.855f, 0.478f, 0.130f, 0.090f),
    frontDrlLeft = LineAnchor(0.195f, 0.495f, 0.238f, 0.585f),
    frontDrlRight = LineAnchor(0.805f, 0.495f, 0.762f, 0.585f),
    frontFogLeft = LampRect(0.088f, 0.692f, 0.048f, 0.044f),
    frontFogRight = LampRect(0.912f, 0.692f, 0.048f, 0.044f),
    frontSignalLeft = LampRect(0.108f, 0.440f, 0.070f, 0.058f),
    frontSignalRight = LampRect(0.892f, 0.440f, 0.070f, 0.058f),
    frontMirrorLeft = PointAnchor(0.048f, 0.268f),
    frontMirrorRight = PointAnchor(0.952f, 0.268f),
    // FRONT_SIDE (black 3/4 framing)
    frontSideNearHead = LampRect(0.405f, 0.425f, 0.104f, 0.086f),
    frontSideFarHead = LampRect(0.045f, 0.405f, 0.044f, 0.064f),
    frontSideNearFog = LampRect(0.428f, 0.660f, 0.040f, 0.040f),
    frontSideTailPeek = LampRect(0.978f, 0.305f, 0.020f, 0.060f),
    frontSideNearSignal = LampRect(0.442f, 0.412f, 0.064f, 0.054f),
    frontSideNearMirror = PointAnchor(0.715f, 0.250f),
    frontSideFarSignal = LampRect(0.045f, 0.405f, 0.040f, 0.052f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.568f, v = 0.785f, rxFracOfW = 0.058f, ryFracOfH = 0.142f),
        WheelOverlaySpec(u = 0.922f, v = 0.675f, rxFracOfW = 0.034f, ryFracOfH = 0.115f)
    ),
    // SIDE (faces right)
    sideHead = LampRect(0.940f, 0.455f, 0.048f, 0.080f),
    sideTail = LampRect(0.045f, 0.355f, 0.042f, 0.125f),
    sideFrontSignal = LampRect(0.935f, 0.448f, 0.042f, 0.064f),
    sideMirror = PointAnchor(0.652f, 0.305f),
    sideRearSignal = LampRect(0.045f, 0.388f, 0.038f, 0.064f),
    sideWheels = SideWheelPair(rearU = 0.214f, frontU = 0.818f, hubV = 0.790f, rimH = 0.134f),
    // REAR_SIDE (boxy C-shaped red taillights)
    rearSideNearTails = listOf(LampRect(0.342f, 0.365f, 0.066f, 0.142f)),
    rearSideFarTails = listOf(LampRect(0.025f, 0.365f, 0.038f, 0.132f)),
    rearSideThirdBrake = LineAnchor(0.145f, 0.082f, 0.205f, 0.078f),
    rearSideNearSignal = LampRect(0.342f, 0.398f, 0.058f, 0.070f),
    rearSideNearMirror = PointAnchor(0.848f, 0.285f),
    rearSideFarSignal = LampRect(0.025f, 0.398f, 0.036f, 0.066f),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.520f, v = 0.798f, rxFracOfW = 0.054f, ryFracOfH = 0.140f),
        WheelOverlaySpec(u = 0.920f, v = 0.702f, rxFracOfW = 0.032f, ryFracOfH = 0.112f)
    ),
    // REAR
    rearLeftTails = listOf(LampRect(0.078f, 0.355f, 0.080f, 0.152f)),
    rearRightTails = listOf(LampRect(0.922f, 0.355f, 0.080f, 0.152f)),
    rearThirdBrake = LineAnchor(0.425f, 0.072f, 0.575f, 0.072f),
    rearLeftSignal = LampRect(0.078f, 0.375f, 0.072f, 0.072f),
    rearRightSignal = LampRect(0.922f, 0.375f, 0.072f, 0.072f)
)

private val CALIBRATION_TOYOTA_PRADO_2014_LIGHT = CALIBRATION_TOYOTA_PRADO_2014_BLACK.copy(
    // White & Grey Prado 2014 share an identical front_side framing distinct from Black
    frontSideNearHead = LampRect(0.320f, 0.445f, 0.110f, 0.082f),
    frontSideFarHead = LampRect(0.036f, 0.428f, 0.042f, 0.062f),
    frontSideNearFog = LampRect(0.332f, 0.678f, 0.042f, 0.042f),
    frontSideTailPeek = LampRect(0.976f, 0.305f, 0.020f, 0.060f),
    frontSideNearSignal = LampRect(0.368f, 0.415f, 0.064f, 0.050f),
    frontSideNearMirror = PointAnchor(0.635f, 0.268f),
    frontSideFarSignal = LampRect(0.036f, 0.422f, 0.036f, 0.050f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.486f, v = 0.788f, rxFracOfW = 0.056f, ryFracOfH = 0.148f),
        WheelOverlaySpec(u = 0.902f, v = 0.706f, rxFracOfW = 0.036f, ryFracOfH = 0.125f)
    )
)

private val CALIBRATION_TOYOTA_PRADO_2012_BLACK = VehicleLightingCalibration(
    modelId = "toyota_prado_2012",
    wheelRimStyle = VehicleWheelRimStyle.TOYOTA_PRADO_12_SPOKE,
    // FRONT (tall swept halogen/HID headlights + lower round fogs)
    frontHeadLeft = LampRect(0.142f, 0.472f, 0.130f, 0.110f),
    frontHeadRight = LampRect(0.858f, 0.472f, 0.130f, 0.110f),
    frontDrlLeft = LineAnchor(0.082f, 0.510f, 0.198f, 0.502f),
    frontDrlRight = LineAnchor(0.918f, 0.510f, 0.802f, 0.502f),
    frontFogLeft = LampRect(0.082f, 0.695f, 0.048f, 0.044f),
    frontFogRight = LampRect(0.918f, 0.695f, 0.048f, 0.044f),
    frontSignalLeft = LampRect(0.098f, 0.440f, 0.070f, 0.060f),
    frontSignalRight = LampRect(0.902f, 0.440f, 0.070f, 0.060f),
    frontMirrorLeft = PointAnchor(0.092f, 0.262f),
    frontMirrorRight = PointAnchor(0.908f, 0.262f),
    // FRONT_SIDE (black 3/4 framing)
    frontSideNearHead = LampRect(0.462f, 0.455f, 0.108f, 0.102f),
    frontSideFarHead = LampRect(0.068f, 0.435f, 0.048f, 0.074f),
    frontSideNearFog = LampRect(0.480f, 0.692f, 0.042f, 0.042f),
    frontSideTailPeek = LampRect(0.962f, 0.245f, 0.022f, 0.058f),
    frontSideNearSignal = LampRect(0.495f, 0.438f, 0.064f, 0.060f),
    frontSideNearMirror = PointAnchor(0.768f, 0.252f),
    frontSideFarSignal = LampRect(0.068f, 0.435f, 0.042f, 0.056f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.635f, v = 0.765f, rxFracOfW = 0.048f, ryFracOfH = 0.138f),
        WheelOverlaySpec(u = 0.930f, v = 0.595f, rxFracOfW = 0.028f, ryFracOfH = 0.102f)
    ),
    // SIDE (faces right)
    sideHead = LampRect(0.928f, 0.455f, 0.052f, 0.086f),
    sideTail = LampRect(0.052f, 0.345f, 0.044f, 0.132f),
    sideFrontSignal = LampRect(0.922f, 0.448f, 0.044f, 0.066f),
    sideMirror = PointAnchor(0.648f, 0.308f),
    sideRearSignal = LampRect(0.052f, 0.382f, 0.040f, 0.066f),
    sideWheels = SideWheelPair(rearU = 0.215f, frontU = 0.812f, hubV = 0.788f, rimH = 0.132f),
    // REAR_SIDE
    rearSideNearTails = listOf(LampRect(0.355f, 0.358f, 0.068f, 0.142f)),
    rearSideFarTails = listOf(LampRect(0.040f, 0.358f, 0.040f, 0.132f)),
    rearSideThirdBrake = LineAnchor(0.150f, 0.095f, 0.210f, 0.090f),
    rearSideNearSignal = LampRect(0.355f, 0.388f, 0.060f, 0.070f),
    rearSideNearMirror = PointAnchor(0.858f, 0.298f),
    rearSideFarSignal = LampRect(0.040f, 0.388f, 0.038f, 0.066f),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.542f, v = 0.792f, rxFracOfW = 0.052f, ryFracOfH = 0.140f),
        WheelOverlaySpec(u = 0.926f, v = 0.658f, rxFracOfW = 0.030f, ryFracOfH = 0.108f)
    ),
    // REAR
    rearLeftTails = listOf(LampRect(0.078f, 0.365f, 0.078f, 0.160f)),
    rearRightTails = listOf(LampRect(0.922f, 0.365f, 0.078f, 0.160f)),
    rearThirdBrake = LineAnchor(0.422f, 0.080f, 0.578f, 0.080f),
    rearLeftSignal = LampRect(0.078f, 0.395f, 0.072f, 0.074f),
    rearRightSignal = LampRect(0.922f, 0.395f, 0.072f, 0.074f)
)

private val CALIBRATION_TOYOTA_PRADO_2012_LIGHT = CALIBRATION_TOYOTA_PRADO_2012_BLACK.copy(
    // White & Grey Prado 2012 share an identical front_side framing distinct from Black
    frontSideNearHead = LampRect(0.405f, 0.455f, 0.122f, 0.106f),
    frontSideFarHead = LampRect(0.052f, 0.435f, 0.044f, 0.074f),
    frontSideNearFog = LampRect(0.422f, 0.708f, 0.042f, 0.042f),
    frontSideTailPeek = LampRect(0.972f, 0.242f, 0.020f, 0.058f),
    frontSideNearSignal = LampRect(0.462f, 0.420f, 0.064f, 0.056f),
    frontSideNearMirror = PointAnchor(0.745f, 0.245f),
    frontSideFarSignal = LampRect(0.052f, 0.428f, 0.038f, 0.054f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.598f, v = 0.782f, rxFracOfW = 0.056f, ryFracOfH = 0.146f),
        WheelOverlaySpec(u = 0.930f, v = 0.595f, rxFracOfW = 0.030f, ryFracOfH = 0.110f)
    )
)

private val CALIBRATION_JEEP_CHEROKEE_2015 = VehicleLightingCalibration(
    modelId = "jeep_cherokee_2015",
    wheelRimStyle = VehicleWheelRimStyle.JEEP_CHEROKEE_5_Y_SPOKE,
    // FRONT (iconic split-level Cherokee front: upper slim LED DRL/turn eyebrow + mid main headlamp + lower fogs)
    frontHeadLeft = LampRect(0.138f, 0.576f, 0.112f, 0.066f),
    frontHeadRight = LampRect(0.862f, 0.576f, 0.112f, 0.066f),
    frontDrlLeft = LineAnchor(0.052f, 0.418f, 0.170f, 0.446f),
    frontDrlRight = LineAnchor(0.948f, 0.418f, 0.830f, 0.446f),
    frontFogLeft = LampRect(0.108f, 0.745f, 0.054f, 0.050f),
    frontFogRight = LampRect(0.892f, 0.745f, 0.054f, 0.050f),
    frontSignalLeft = LampRect(0.105f, 0.432f, 0.105f, 0.050f),
    frontSignalRight = LampRect(0.895f, 0.432f, 0.105f, 0.050f),
    frontMirrorLeft = PointAnchor(0.052f, 0.252f),
    frontMirrorRight = PointAnchor(0.948f, 0.252f),
    // FRONT_SIDE (faces left — identical across black/white/grey)
    frontSideNearHead = LampRect(0.382f, 0.592f, 0.088f, 0.068f),
    frontSideNearDrl = LineAnchor(0.352f, 0.468f, 0.505f, 0.432f),
    frontSideFarHead = LampRect(0.028f, 0.558f, 0.032f, 0.064f),
    frontSideNearFog = LampRect(0.412f, 0.752f, 0.040f, 0.044f),
    frontSideTailPeek = LampRect(0.980f, 0.305f, 0.020f, 0.050f),
    frontSideNearSignal = LampRect(0.468f, 0.445f, 0.090f, 0.046f),
    frontSideNearMirror = PointAnchor(0.735f, 0.278f),
    frontSideFarSignal = LampRect(0.032f, 0.452f, 0.032f, 0.042f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.594f, v = 0.788f, rxFracOfW = 0.064f, ryFracOfH = 0.145f),
        WheelOverlaySpec(u = 0.948f, v = 0.665f, rxFracOfW = 0.032f, ryFracOfH = 0.115f)
    ),
    // SIDE (faces right)
    sideHead = LampRect(0.972f, 0.605f, 0.038f, 0.070f),
    sideHeadDrl = LineAnchor(0.900f, 0.482f, 0.972f, 0.498f),
    sideTail = LampRect(0.042f, 0.368f, 0.056f, 0.076f),
    sideFrontSignal = LampRect(0.932f, 0.488f, 0.064f, 0.040f),
    sideMirror = PointAnchor(0.648f, 0.345f),
    sideRearSignal = LampRect(0.042f, 0.368f, 0.052f, 0.058f),
    sideWheels = SideWheelPair(rearU = 0.192f, frontU = 0.808f, hubV = 0.798f, rimH = 0.136f),
    // REAR_SIDE (high horizontal wraparound red taillights)
    rearSideNearTails = listOf(LampRect(0.308f, 0.388f, 0.155f, 0.078f)),
    rearSideFarTails = listOf(LampRect(0.042f, 0.372f, 0.052f, 0.072f)),
    rearSideThirdBrake = LineAnchor(0.175f, 0.148f, 0.252f, 0.148f),
    rearSideNearSignal = LampRect(0.312f, 0.388f, 0.125f, 0.056f),
    rearSideNearMirror = PointAnchor(0.868f, 0.332f),
    rearSideFarSignal = LampRect(0.042f, 0.372f, 0.046f, 0.054f),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.538f, v = 0.802f, rxFracOfW = 0.052f, ryFracOfH = 0.135f),
        WheelOverlaySpec(u = 0.938f, v = 0.675f, rxFracOfW = 0.042f, ryFracOfH = 0.108f)
    ),
    // REAR (high horizontal wraparound red taillights)
    rearLeftTails = listOf(LampRect(0.172f, 0.392f, 0.205f, 0.078f)),
    rearRightTails = listOf(LampRect(0.828f, 0.392f, 0.205f, 0.078f)),
    rearThirdBrake = LineAnchor(0.398f, 0.150f, 0.602f, 0.150f),
    rearLeftSignal = LampRect(0.162f, 0.392f, 0.155f, 0.056f),
    rearRightSignal = LampRect(0.838f, 0.392f, 0.155f, 0.056f)
)

private val CALIBRATION_KIA_OPTIMA_2015 = VehicleLightingCalibration(
    modelId = "kia_optima_2015",
    wheelRimStyle = VehicleWheelRimStyle.KIA_OPTIMA_10_SPOKE_SPORT,
    // FRONT (swept headlights with top LED DRL brow + wide fog lamps)
    frontHeadLeft = LampRect(0.165f, 0.502f, 0.155f, 0.088f),
    frontHeadRight = LampRect(0.835f, 0.502f, 0.155f, 0.088f),
    frontDrlLeft = LineAnchor(0.092f, 0.435f, 0.232f, 0.482f),
    frontDrlRight = LineAnchor(0.908f, 0.435f, 0.768f, 0.482f),
    frontFogLeft = LampRect(0.118f, 0.742f, 0.086f, 0.066f),
    frontFogRight = LampRect(0.882f, 0.742f, 0.086f, 0.066f),
    frontSignalLeft = LampRect(0.105f, 0.468f, 0.074f, 0.064f),
    frontSignalRight = LampRect(0.895f, 0.468f, 0.074f, 0.064f),
    frontMirrorLeft = PointAnchor(0.052f, 0.252f),
    frontMirrorRight = PointAnchor(0.948f, 0.252f),
    // FRONT_SIDE (faces left — identical across black/white/grey)
    frontSideNearHead = LampRect(0.342f, 0.512f, 0.155f, 0.086f),
    frontSideNearDrl = LineAnchor(0.278f, 0.495f, 0.425f, 0.445f),
    frontSideFarHead = LampRect(0.038f, 0.505f, 0.034f, 0.062f),
    frontSideNearFog = LampRect(0.342f, 0.768f, 0.082f, 0.064f),
    frontSideTailPeek = LampRect(0.968f, 0.292f, 0.028f, 0.056f),
    frontSideNearSignal = LampRect(0.405f, 0.488f, 0.072f, 0.064f),
    frontSideNearMirror = PointAnchor(0.672f, 0.255f),
    frontSideFarSignal = LampRect(0.038f, 0.505f, 0.032f, 0.052f),
    frontSideWheels = listOf(
        WheelOverlaySpec(u = 0.520f, v = 0.768f, rxFracOfW = 0.062f, ryFracOfH = 0.172f),
        WheelOverlaySpec(u = 0.928f, v = 0.648f, rxFracOfW = 0.034f, ryFracOfH = 0.145f)
    ),
    // SIDE (faces right)
    sideHead = LampRect(0.952f, 0.498f, 0.070f, 0.078f),
    sideTail = LampRect(0.068f, 0.352f, 0.105f, 0.095f),
    sideFrontSignal = LampRect(0.922f, 0.478f, 0.050f, 0.056f),
    sideMirror = PointAnchor(0.658f, 0.278f),
    sideRearSignal = LampRect(0.052f, 0.352f, 0.062f, 0.068f),
    sideWheels = SideWheelPair(rearU = 0.220f, frontU = 0.828f, hubV = 0.765f, rimH = 0.168f),
    // REAR_SIDE (wide sleek horizontal sedan taillights)
    rearSideNearTails = listOf(LampRect(0.325f, 0.368f, 0.205f, 0.112f)),
    rearSideFarTails = listOf(LampRect(0.048f, 0.358f, 0.054f, 0.095f)),
    rearSideThirdBrake = LineAnchor(0.245f, 0.212f, 0.312f, 0.212f),
    rearSideNearSignal = LampRect(0.338f, 0.362f, 0.135f, 0.072f),
    rearSideNearMirror = PointAnchor(0.855f, 0.242f),
    rearSideFarSignal = LampRect(0.048f, 0.358f, 0.048f, 0.068f),
    rearSideWheels = listOf(
        WheelOverlaySpec(u = 0.545f, v = 0.755f, rxFracOfW = 0.052f, ryFracOfH = 0.168f),
        WheelOverlaySpec(u = 0.945f, v = 0.612f, rxFracOfW = 0.036f, ryFracOfH = 0.135f)
    ),
    // REAR
    rearLeftTails = listOf(LampRect(0.178f, 0.375f, 0.245f, 0.115f)),
    rearRightTails = listOf(LampRect(0.822f, 0.375f, 0.245f, 0.115f)),
    rearThirdBrake = LineAnchor(0.435f, 0.212f, 0.565f, 0.212f),
    rearLeftSignal = LampRect(0.108f, 0.368f, 0.105f, 0.074f),
    rearRightSignal = LampRect(0.892f, 0.368f, 0.105f, 0.074f)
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
        else -> CALIBRATION_HAVAL_H9_2022
    }
}
