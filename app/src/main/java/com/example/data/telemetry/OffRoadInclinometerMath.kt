package com.example.data.telemetry

import android.view.Surface
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

enum class InclinometerSource(
    val id: String,
    val labelAr: String,
    val isHardware: Boolean
) {
    EXTERNAL_BLUETOOTH_IMU("bt_imu", "حساس خارجي مباشر (بلوتوث)", true),
    PHONE_WIFI_BRIDGE("phone_wifi", "حساس الجوال المرتبط (Wi-Fi)", true),
    HARDWARE_COMPLEMENTARY_GYRO("gyro_comp", "حساس مدمج + فلتر جيروسكوب", true),
    HARDWARE_GAME_ROTATION("game_rot", "حساس ميلان 3D (مدمج)", true),
    HARDWARE_ROTATION("rot_vec", "حساس دوران مباشر", true),
    HARDWARE_GRAVITY("gravity", "حساس الجاذبية المباشر", true),
    HARDWARE_ACCELEROMETER("accel", "حساس التسارع (G-Sensor)", true),
    GPS_SLOPE_FALLBACK("gps_slope", "حساب الصعود عبر GPS", false),
    NONE("none", "لا يوجد حساس ميلان بالشاشة", false)
}

enum class InclinometerPreferredMode(val id: String, val labelAr: String, val subtitleAr: String) {
    AUTO_SMART("auto", "تلقائي ذكي", "يختار تلقائياً أفضل مصدر متاح (بلوتوث ← جوال ← شاشة ← GPS)"),
    BUILT_IN_IMU("builtin", "حساس الشاشة المدمج", "يقرأ من الحساسات الداخلية للشاشة مع فلتر الجيروسكوب"),
    PHONE_BRIDGE("phone", "ربط حساس الجوال", "يستقبل الميلان لحظياً من الجوال عبر نقطة الاتصال أو Wi-Fi"),
    BLUETOOTH_IMU("bluetooth", "حساس بلوتوث خارجي", "يتصل بحساس ميلان سداسي المحاور (WT901 / BWT61 / BLE)"),
    GPS_SLOPE_ONLY("gps", "حساب الصعود عبر GPS", "يحسب زاوية الصعود والنزول أثناء الحركة من ارتفاع الأقمار الصناعية")
}

enum class InclinometerMountMode(val id: String, val labelAr: String) {
    AUTO("auto", "تلقائي"),
    DASHBOARD_UPRIGHT("upright", "طبلون عمودي"),
    FLAT_CONSOLE("flat", "مسطح");

    fun next(): InclinometerMountMode = when (this) {
        AUTO -> DASHBOARD_UPRIGHT
        DASHBOARD_UPRIGHT -> FLAT_CONSOLE
        FLAT_CONSOLE -> AUTO
    }
}

data class DeviceSensorInventory(
    val hasGyroscope: Boolean = false,
    val hasGameRotation: Boolean = false,
    val hasRotationVector: Boolean = false,
    val hasGravity: Boolean = false,
    val hasAccelerometer: Boolean = false,
    val hasBarometer: Boolean = false,
    val hasMagnetometer: Boolean = false
) {
    val hasAnyBuiltInTiltSensor: Boolean
        get() = hasGameRotation || hasRotationVector || hasGravity || hasAccelerometer
}

data class TiltAngleReading(
    val pitchDeg: Float,
    val rollDeg: Float,
    val resolvedMountMode: InclinometerMountMode
)

/**
 * 3D reference gravity vector captured while the vehicle is parked on level ground.
 * Builds a true vehicle-aligned orthonormal frame (Right, Forward, Up) so angled dashboard
 * installations have zero Pitch/Roll cross-axis coupling.
 */
data class InclinometerCalibration3D(
    val refGx: Float = 0f,
    val refGy: Float = 0f,
    val refGz: Float = 0f
) {
    val isValid: Boolean
        get() {
            if (!refGx.isFinite() || !refGy.isFinite() || !refGz.isFinite()) return false
            val mag = sqrt((refGx * refGx + refGy * refGy + refGz * refGz).toDouble()).toFloat()
            return mag.isFinite() && mag >= 0.5f
        }
}

/**
 * Complementary Gyroscope + Gravity filter with dynamic linear-acceleration & braking rejection.
 * Eliminates false uphill/downhill spikes during hard gas/braking or rough sand washboard bumps,
 * while delivering ultra-fast, low-latency response when a gyroscope is present.
 */
class ComplementaryTiltFilter {
    private var hasInitialized = false
    private var fusedPitchDeg = 0f
    private var fusedRollDeg = 0f
    private var lastGyroTimestampNs = 0L
    private var hasFreshGyro = false

    fun reset() {
        hasInitialized = false
        fusedPitchDeg = 0f
        fusedRollDeg = 0f
        lastGyroTimestampNs = 0L
        hasFreshGyro = false
    }

    /**
     * Integrates display-aligned gyroscope angular velocity (rad/s) for instant lag-free rotation.
     * Display axes: +X = screen right, +Y = screen top, +Z = out of screen toward driver.
     */
    fun onGyroSample(
        wxRadPerSec: Float,
        wyRadPerSec: Float,
        wzRadPerSec: Float,
        timestampNs: Long,
        mountMode: InclinometerMountMode
    ): Pair<Float, Float>? {
        if (!wxRadPerSec.isFinite() || !wyRadPerSec.isFinite() || !wzRadPerSec.isFinite()) return null
        if (!hasInitialized) return null
        if (lastGyroTimestampNs <= 0L) {
            lastGyroTimestampNs = timestampNs
            hasFreshGyro = true
            return fusedPitchDeg to fusedRollDeg
        }
        val dtSec = ((timestampNs - lastGyroTimestampNs) / 1_000_000_000.0).toFloat()
        lastGyroTimestampNs = timestampNs
        if (dtSec !in 0.0005f..0.25f) return fusedPitchDeg to fusedRollDeg

        hasFreshGyro = true
        // Right-hand rule mapping from display gyro axes to (pitchRate, rollRate):
        // Upright dashboard: nose-up climb rotates +Z toward +Y (around +X axis -> +wx),
        // right-side roll rotates +Y toward +X (around -Z axis -> -wz).
        // Flat console: nose-up climb rotates +Y toward +Z (around +X axis -> +wx),
        // right-side roll rotates +Z toward +X (around +Y axis -> +wy).
        val pitchRateDeg = Math.toDegrees(wxRadPerSec.toDouble()).toFloat()
        val rollRateDeg = if (mountMode == InclinometerMountMode.FLAT_CONSOLE) {
            Math.toDegrees(wyRadPerSec.toDouble()).toFloat()
        } else {
            Math.toDegrees((-wzRadPerSec).toDouble()).toFloat()
        }

        fusedPitchDeg = (fusedPitchDeg + pitchRateDeg * dtSec).coerceIn(-89f, 89f)
        fusedRollDeg = (fusedRollDeg + rollRateDeg * dtSec).coerceIn(-89f, 89f)
        return fusedPitchDeg to fusedRollDeg
    }

    /**
     * Blends gravity-derived tilt into the fused state, dynamically attenuating accelerometer
     * influence whenever linear acceleration, braking, or bump shocks distort |a| away from 1g,
     * and subtracting measured longitudinal dv/dt acceleration from pitch to eliminate fake
     * uphill/downhill spikes during throttle and braking (especially without a gyroscope).
     */
    fun onGravityTiltSample(
        gravityPitchDeg: Float,
        gravityRollDeg: Float,
        accelMagnitudeMs2: Float? = null,
        isDynamicLinearMotion: Boolean = false,
        antiVibrationEnabled: Boolean = true,
        gyroActiveNow: Boolean = hasFreshGyro,
        longitudinalAccelMs2: Float = 0f
    ): Pair<Float, Float> {
        if (!gravityPitchDeg.isFinite() || !gravityRollDeg.isFinite()) {
            return fusedPitchDeg to fusedRollDeg
        }
        val safeALong = if (longitudinalAccelMs2.isFinite()) {
            longitudinalAccelMs2.coerceIn(-6f, 6f)
        } else {
            0f
        }
        val effectiveGravityPitchDeg = if (antiVibrationEnabled && abs(safeALong) > 0.05f) {
            OffRoadInclinometerMath.compensatePitchForLongitudinalAccel(gravityPitchDeg, safeALong)
        } else {
            gravityPitchDeg
        }

        if (!hasInitialized) {
            fusedPitchDeg = effectiveGravityPitchDeg.coerceIn(-89f, 89f)
            fusedRollDeg = gravityRollDeg.coerceIn(-89f, 89f)
            hasInitialized = true
            return fusedPitchDeg to fusedRollDeg
        }

        val gDeviation = if (accelMagnitudeMs2 != null && accelMagnitudeMs2.isFinite()) {
            abs(accelMagnitudeMs2 - 9.80665f)
        } else {
            0f
        }
        val linearAccelActive = abs(safeALong) >= 0.85f
        val highDisturbance = antiVibrationEnabled && (isDynamicLinearMotion || linearAccelActive || gDeviation > 1.35f)
        val mediumDisturbance = antiVibrationEnabled && !highDisturbance && gDeviation > 0.55f

        val gravityWeight = when {
            !antiVibrationEnabled -> 0.42f
            gyroActiveNow && highDisturbance -> 0.012f
            gyroActiveNow && mediumDisturbance -> 0.035f
            gyroActiveNow -> 0.075f
            highDisturbance -> 0.045f
            mediumDisturbance -> 0.12f
            else -> 0.28f
        }

        fusedPitchDeg = (fusedPitchDeg + (effectiveGravityPitchDeg - fusedPitchDeg) * gravityWeight).coerceIn(-89f, 89f)
        fusedRollDeg = (fusedRollDeg + (gravityRollDeg - fusedRollDeg) * gravityWeight).coerceIn(-89f, 89f)
        return fusedPitchDeg to fusedRollDeg
    }
}

/**
 * Parses real external Bluetooth inclinometer binary/ASCII frames and LAN Phone Bridge UDP packets.
 * Supports:
 * - WitMotion Classic SPP 11-byte angle packets (0x55 0x53 ...) [BWT61CL / BWT901CL / WT901C]
 * - WitMotion BLE 20-byte combined packets (0x55 0x61 ...) [WT901BLECL / WT9011DCL]
 * - ASCII serial IMU lines ("P:12.4,R:-5.2", "PITCH=12.4 ROLL=-5.2", "12.4,-5.2")
 * - Haval Phone Sensor Bridge UDP packets ("HAVAL_TILT|v1|<pitch>|<roll>|<seq>")
 */
object ExternalTiltPacketParser {
    const val PHONE_BRIDGE_PORT = 48765
    const val PHONE_DISCOVER_MAGIC = "HAVAL_TILT_DISCOVER"
    const val PHONE_HOST_PREFIX = "HAVAL_TILT_HOST|"
    const val PHONE_PACKET_PREFIX = "HAVAL_TILT|v1|"

    fun formatPhoneBridgePacket(pitchDeg: Float, rollDeg: Float, seq: Long): String {
        val p = if (pitchDeg.isFinite()) pitchDeg.coerceIn(-89f, 89f) else 0f
        val r = if (rollDeg.isFinite()) rollDeg.coerceIn(-89f, 89f) else 0f
        return String.format(Locale.US, "%s%.2f|%.2f|%d", PHONE_PACKET_PREFIX, p, r, seq)
    }

    /**
     * Parses a Haval Phone Bridge UDP packet and returns (pitchDeg, rollDeg) or null if invalid.
     */
    fun parsePhoneBridgePacket(raw: String): Pair<Float, Float>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith(PHONE_PACKET_PREFIX)) return null
        val parts = trimmed.removePrefix(PHONE_PACKET_PREFIX).split('|')
        if (parts.size < 2) return null
        val pitch = parts[0].toFloatOrNull() ?: return null
        val roll = parts[1].toFloatOrNull() ?: return null
        if (!pitch.isFinite() || !roll.isFinite()) return null
        if (pitch !in -90f..90f || roll !in -90f..90f) return null
        return pitch to roll
    }

    /**
     * Parses WitMotion binary IMU packets:
     * - 11-byte angle frame (0x55, 0x53, rollL, rollH, pitchL, pitchH, yawL, yawH, vL, vH, checksum)
     * - 20-byte BLE combined frame (0x55, 0x61, ..., rollL@14, rollH@15, pitchL@16, pitchH@17, yawL@18, yawH@19)
     * Returns (pitchDeg, rollDeg) in [-89, 89], or null if unrecognized/corrupt.
     */
    fun parseWitMotionPacket(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): Pair<Float, Float>? {
        if (offset < 0 || length < 11 || offset + length > bytes.size) return null
        if (bytes[offset] != 0x55.toByte()) return null

        val frameType = bytes[offset + 1].toInt() and 0xFF
        return when {
            frameType == 0x53 && length >= 11 -> {
                var sum = 0
                for (i in 0 until 10) {
                    sum += (bytes[offset + i].toInt() and 0xFF)
                }
                val expectedChecksum = sum and 0xFF
                val actualChecksum = bytes[offset + 10].toInt() and 0xFF
                if (expectedChecksum != actualChecksum) return null

                val rollRaw = ((bytes[offset + 3].toInt() shl 8) or (bytes[offset + 2].toInt() and 0xFF)).toShort()
                val pitchRaw = ((bytes[offset + 5].toInt() shl 8) or (bytes[offset + 4].toInt() and 0xFF)).toShort()
                val rollDeg = (rollRaw / 32768.0 * 180.0).toFloat().coerceIn(-89f, 89f)
                val pitchDeg = (pitchRaw / 32768.0 * 180.0).toFloat().coerceIn(-89f, 89f)
                pitchDeg to rollDeg
            }
            frameType == 0x61 && length >= 20 -> {
                val rollRaw = ((bytes[offset + 15].toInt() shl 8) or (bytes[offset + 14].toInt() and 0xFF)).toShort()
                val pitchRaw = ((bytes[offset + 17].toInt() shl 8) or (bytes[offset + 16].toInt() and 0xFF)).toShort()
                val rollDeg = (rollRaw / 32768.0 * 180.0).toFloat().coerceIn(-89f, 89f)
                val pitchDeg = (pitchRaw / 32768.0 * 180.0).toFloat().coerceIn(-89f, 89f)
                pitchDeg to rollDeg
            }
            else -> null
        }
    }

    private val PITCH_REGEX = Regex("""(?i)(?:pitch|p)\s*[:=]\s*([-+]?\d+(?:\.\d+)?)""")
    private val ROLL_REGEX = Regex("""(?i)(?:roll|r)\s*[:=]\s*([-+]?\d+(?:\.\d+)?)""")
    private val CSV_PAIR_REGEX = Regex("""^\s*([-+]?\d+(?:\.\d+)?)\s*[,;\s]\s*([-+]?\d+(?:\.\d+)?)\s*$""")

    /**
     * Parses ASCII serial tilt sentences from DIY ESP32/Arduino/Bluetooth IMU modules.
     */
    fun parseAsciiTiltLine(line: String): Pair<Float, Float>? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        parsePhoneBridgePacket(trimmed)?.let { return it }

        val pMatch = PITCH_REGEX.find(trimmed)
        val rMatch = ROLL_REGEX.find(trimmed)
        if (pMatch != null && rMatch != null) {
            val p = pMatch.groupValues[1].toFloatOrNull()
            val r = rMatch.groupValues[1].toFloatOrNull()
            if (p != null && r != null && p.isFinite() && r.isFinite() && p in -90f..90f && r in -90f..90f) {
                return p.coerceIn(-89f, 89f) to r.coerceIn(-89f, 89f)
            }
        }

        val csv = CSV_PAIR_REGEX.matchEntire(trimmed)
        if (csv != null) {
            val p = csv.groupValues[1].toFloatOrNull()
            val r = csv.groupValues[2].toFloatOrNull()
            if (p != null && r != null && p.isFinite() && r.isFinite() && p in -90f..90f && r in -90f..90f) {
                return p.coerceIn(-89f, 89f) to r.coerceIn(-89f, 89f)
            }
        }
        return null
    }
}

/**
 * Gimbal-lock-free 3D vehicle inclinometer math supporting:
 * 1. Upright / angled car dashboard head units (landscape or portrait, any DisplayManager rotation)
 * 2. Flat console / table placement
 * 3. GPS + Barometer elevation slope pitch fallback when the car head unit lacks an IMU chip
 */
object OffRoadInclinometerMath {

    /**
     * Remaps a raw Android device-frame gravity/up or gyro vector into the current display-aligned frame:
     * +X = screen right, +Y = screen top, +Z = out of screen toward driver.
     */
    fun remapToDisplayAxes(
        rawX: Float,
        rawY: Float,
        rawZ: Float,
        displayRotation: Int
    ): FloatArray {
        return when (displayRotation) {
            Surface.ROTATION_90 -> floatArrayOf(-rawY, rawX, rawZ)
            Surface.ROTATION_180 -> floatArrayOf(-rawX, -rawY, rawZ)
            Surface.ROTATION_270 -> floatArrayOf(rawY, -rawX, rawZ)
            else -> floatArrayOf(rawX, rawY, rawZ)
        }
    }

    /**
     * Computes vehicle Pitch (nose up/down, positive = climbing uphill) and Roll (side lean,
     * positive = leaning right) from a display-aligned proper-acceleration / world-UP vector
     * `(sx, sy, sz)` (as reported by TYPE_ACCELEROMETER, TYPE_GRAVITY, or row 3 of rotation matrix).
     *
     * Returns raw unclamped angles in [-89, +89] so zero-calibration works accurately at ANY
     * dashboard inclination angle without gimbal lock or premature ±45° saturation.
     */
    fun computeTiltFromGravity(
        sx: Float,
        sy: Float,
        sz: Float,
        requestedMode: InclinometerMountMode = InclinometerMountMode.AUTO,
        previousResolvedMode: InclinometerMountMode = InclinometerMountMode.DASHBOARD_UPRIGHT
    ): TiltAngleReading? {
        if (!sx.isFinite() || !sy.isFinite() || !sz.isFinite()) return null
        val norm = sqrt((sx * sx + sy * sy + sz * sz).toDouble()).toFloat()
        if (!norm.isFinite() || norm < 0.05f) return null

        val gx = sx / norm
        val gy = sy / norm
        val gz = sz / norm

        val resolvedMode = when (requestedMode) {
            InclinometerMountMode.DASHBOARD_UPRIGHT -> InclinometerMountMode.DASHBOARD_UPRIGHT
            InclinometerMountMode.FLAT_CONSOLE -> InclinometerMountMode.FLAT_CONSOLE
            InclinometerMountMode.AUTO -> {
                val absY = abs(gy)
                val absZ = abs(gz)
                when {
                    absY >= absZ * 1.15f -> InclinometerMountMode.DASHBOARD_UPRIGHT
                    absZ >= absY * 1.15f -> InclinometerMountMode.FLAT_CONSOLE
                    else -> if (previousResolvedMode == InclinometerMountMode.FLAT_CONSOLE) {
                        InclinometerMountMode.FLAT_CONSOLE
                    } else {
                        InclinometerMountMode.DASHBOARD_UPRIGHT
                    }
                }
            }
        }

        val (rawPitchRad, rawRollRad) = when (resolvedMode) {
            InclinometerMountMode.DASHBOARD_UPRIGHT -> {
                val xyMag = sqrt((gx * gx + gy * gy).toDouble()).coerceAtLeast(0.0001)
                val pitch = atan2(gz.toDouble(), xyMag)
                val roll = atan2((-gx).toDouble(), abs(gy).toDouble().coerceAtLeast(0.0001))
                pitch to roll
            }
            else -> {
                val xzMag = sqrt((gx * gx + gz * gz).toDouble()).coerceAtLeast(0.0001)
                val pitch = atan2(gy.toDouble(), xzMag)
                val roll = atan2((-gx).toDouble(), abs(gz).toDouble().coerceAtLeast(0.0001))
                pitch to roll
            }
        }

        val pitchDeg = Math.toDegrees(rawPitchRad).toFloat().takeIf { it.isFinite() }?.coerceIn(-89f, 89f) ?: 0f
        val rollDeg = Math.toDegrees(rawRollRad).toFloat().takeIf { it.isFinite() }?.coerceIn(-89f, 89f) ?: 0f
        return TiltAngleReading(
            pitchDeg = pitchDeg,
            rollDeg = rollDeg,
            resolvedMountMode = resolvedMode
        )
    }

    /**
     * 3D vehicle-frame tilt calculation using a saved level-ground gravity reference vector
     * `(refGx, refGy, refGz)` in display-aligned coordinates.
     *
     * Constructs an orthonormal right-handed vehicle basis `(Right, Forward, Up)` around the
     * true level-ground UP vector so tilted dashboard screens measure pure Pitch and pure Roll
     * with zero cross-axis leakage. Falls back to [computeTiltFromGravity] if not calibrated.
     */
    fun computeTiltFromGravity3D(
        sx: Float,
        sy: Float,
        sz: Float,
        calibration: InclinometerCalibration3D,
        requestedMode: InclinometerMountMode = InclinometerMountMode.AUTO,
        previousResolvedMode: InclinometerMountMode = InclinometerMountMode.DASHBOARD_UPRIGHT
    ): TiltAngleReading? {
        if (!calibration.isValid) {
            return computeTiltFromGravity(
                sx = sx,
                sy = sy,
                sz = sz,
                requestedMode = requestedMode,
                previousResolvedMode = previousResolvedMode
            )
        }
        if (!sx.isFinite() || !sy.isFinite() || !sz.isFinite()) return null
        val norm = sqrt((sx * sx + sy * sy + sz * sz).toDouble())
        if (!norm.isFinite() || norm < 0.05) return null
        val gx = sx / norm
        val gy = sy / norm
        val gz = sz / norm

        val refNorm = sqrt(
            (calibration.refGx * calibration.refGx +
                calibration.refGy * calibration.refGy +
                calibration.refGz * calibration.refGz).toDouble()
        )
        if (!refNorm.isFinite() || refNorm < 0.05) {
            return computeTiltFromGravity(sx, sy, sz, requestedMode, previousResolvedMode)
        }
        // Vehicle UP unit vector when parked on level ground
        val ux = calibration.refGx / refNorm
        val uy = calibration.refGy / refNorm
        val uz = calibration.refGz / refNorm

        // Screen right reference axis (+X = screen right; fallback to +Y only if screen is sideways)
        val useFallbackRef = abs(ux) >= 0.92
        val rx0 = if (useFallbackRef) 0.0 else 1.0
        val ry0 = if (useFallbackRef) 1.0 else 0.0
        val rz0 = 0.0

        // Orthogonalize Right vector against Up: r = normalize(refRight - (refRight·u)*u)
        val dotRefU = rx0 * ux + ry0 * uy + rz0 * uz
        val rRawX = rx0 - dotRefU * ux
        val rRawY = ry0 - dotRefU * uy
        val rRawZ = rz0 - dotRefU * uz
        val rNorm = sqrt(rRawX * rRawX + rRawY * rRawY + rRawZ * rRawZ)
        if (!rNorm.isFinite() || rNorm < 1e-4) {
            return computeTiltFromGravity(sx, sy, sz, requestedMode, previousResolvedMode)
        }
        val rx = rRawX / rNorm
        val ry = rRawY / rNorm
        val rz = rRawZ / rNorm

        // Vehicle FORWARD unit vector: f = u × r
        // Upright (+Y up, +X right) -> f = (0, 0, -1) into screen toward hood.
        // Flat (+Z up, +X right) -> f = (0, 1, 0) toward top of screen / hood.
        val fx = uy * rz - uz * ry
        val fy = uz * rx - ux * rz
        val fz = ux * ry - uy * rx

        // Project current normalized world-UP vector onto vehicle basis (Right, Forward, Up)
        val gRight = gx * rx + gy * ry + gz * rz
        val gForward = gx * fx + gy * fy + gz * fz
        val gUp = gx * ux + gy * uy + gz * uz

        // Climb uphill (+pitch) tilts world-UP backward (-Forward); right lean (+roll) tilts world-UP left (-Right)
        val urMag = sqrt(gUp * gUp + gRight * gRight).coerceAtLeast(0.0001)
        val pitchRad = atan2(-gForward, urMag)
        val rollRad = atan2(-gRight, abs(gUp).coerceAtLeast(0.0001))

        val pitchDeg = Math.toDegrees(pitchRad).toFloat().takeIf { it.isFinite() }?.coerceIn(-89f, 89f) ?: 0f
        val rollDeg = Math.toDegrees(rollRad).toFloat().takeIf { it.isFinite() }?.coerceIn(-89f, 89f) ?: 0f
        val resolvedMode = when (requestedMode) {
            InclinometerMountMode.DASHBOARD_UPRIGHT -> InclinometerMountMode.DASHBOARD_UPRIGHT
            InclinometerMountMode.FLAT_CONSOLE -> InclinometerMountMode.FLAT_CONSOLE
            InclinometerMountMode.AUTO -> if (abs(uy) >= abs(uz)) {
                InclinometerMountMode.DASHBOARD_UPRIGHT
            } else {
                InclinometerMountMode.FLAT_CONSOLE
            }
        }
        return TiltAngleReading(
            pitchDeg = pitchDeg,
            rollDeg = rollDeg,
            resolvedMountMode = resolvedMode
        )
    }

    /**
     * Computes vehicle longitudinal acceleration `a_long = dv/dt` in m/s² from consecutive OBD or GPS
     * speed readings, clamped to [-6, +6] m/s² to reject outlier spikes.
     */
    fun computeLongitudinalAccelMs2(
        prevSpeedKmh: Float,
        currentSpeedKmh: Float,
        dtSec: Float
    ): Float? {
        if (!prevSpeedKmh.isFinite() || !currentSpeedKmh.isFinite() || !dtSec.isFinite()) return null
        if (dtSec !in 0.15f..3.5f) return null
        if (prevSpeedKmh < 0f || currentSpeedKmh < 0f) return null
        val dvMs = (currentSpeedKmh - prevSpeedKmh) / 3.6f
        val accelMs2 = dvMs / dtSec
        return if (accelMs2.isFinite()) accelMs2.coerceIn(-6f, 6f) else null
    }

    /**
     * Removes apparent uphill/downhill pitch distortion caused by longitudinal vehicle acceleration
     * (`a_long > 0` during throttle creates false uphill; `a_long < 0` during braking creates false downhill).
     */
    fun compensatePitchForLongitudinalAccel(
        gravityPitchDeg: Float,
        longitudinalAccelMs2: Float
    ): Float {
        if (!gravityPitchDeg.isFinite()) return 0f
        val safeA = if (longitudinalAccelMs2.isFinite()) longitudinalAccelMs2.coerceIn(-6f, 6f) else 0f
        val fakePitchDeg = Math.toDegrees(atan2(safeA.toDouble(), 9.80665)).toFloat()
        return (gravityPitchDeg - fakePitchDeg).coerceIn(-89f, 89f)
    }

    /**
     * Applies user axis swap (Pitch ↔ Roll) and sign inversion uniformly across all tilt sources.
     */
    fun applyAxisTransform(
        pitchDeg: Float,
        rollDeg: Float,
        swapAxes: Boolean,
        invertPitch: Boolean,
        invertRoll: Boolean
    ): Pair<Float, Float> {
        val safeP = if (pitchDeg.isFinite()) pitchDeg else 0f
        val safeR = if (rollDeg.isFinite()) rollDeg else 0f
        val swappedP = if (swapAxes) safeR else safeP
        val swappedR = if (swapAxes) safeP else safeR
        val finalP = if (invertPitch) -swappedP else swappedP
        val finalR = if (invertRoll) -swappedR else swappedR
        return finalP to finalR
    }

    /**
     * Unified tilt calibration + axis transform pipeline for all 4 inclinometer sources:
     * - Built-in IMU with active 3D gravity calibration already has zeroing baked into the 3D basis.
     * - External Bluetooth IMU, Phone Wi-Fi Bridge, and GPS Slope apply scalar angular zero offsets.
     * - Axis swap & pitch/roll inversions apply identically to every source.
     */
    fun resolveCalibratedAndTransformedTilt(
        rawPitchDeg: Float,
        rawRollDeg: Float,
        isUsing3DGravityCalibration: Boolean,
        pitchOffsetDeg: Float,
        rollOffsetDeg: Float,
        swapAxes: Boolean,
        invertPitch: Boolean,
        invertRoll: Boolean
    ): Pair<Float, Float> {
        val zeroedP = if (isUsing3DGravityCalibration) rawPitchDeg else (rawPitchDeg - pitchOffsetDeg)
        val zeroedR = if (isUsing3DGravityCalibration) rawRollDeg else (rawRollDeg - rollOffsetDeg)
        val (txP, txR) = applyAxisTransform(
            pitchDeg = zeroedP,
            rollDeg = zeroedR,
            swapAxes = swapAxes,
            invertPitch = invertPitch,
            invertRoll = invertRoll
        )
        return OffRoadNavigationMath.clampTiltDeg(txP) to OffRoadNavigationMath.clampTiltDeg(txR)
    }

    /**
     * Computes real road/dune longitudinal slope (Pitch) in degrees from elevation change over
     * horizontal distance traveled (used as live fallback on head units without an IMU chip).
     */
    fun computeGpsSlopePitchDeg(
        deltaAltitudeMeters: Double,
        horizontalDistanceMeters: Double
    ): Float? {
        if (!deltaAltitudeMeters.isFinite() || !horizontalDistanceMeters.isFinite()) return null
        if (horizontalDistanceMeters < 15.0) return null
        if (abs(deltaAltitudeMeters) > horizontalDistanceMeters * 0.85) return null
        val deg = Math.toDegrees(atan2(deltaAltitudeMeters, horizontalDistanceMeters)).toFloat()
        return if (deg.isFinite()) deg.coerceIn(-35f, 35f) else null
    }
}
