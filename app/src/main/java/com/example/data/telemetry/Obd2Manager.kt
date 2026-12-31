package com.example.data.telemetry

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.UUID

enum class ObdAdapterType(
    val id: String,
    val titleAr: String,
    val subtitleAr: String
) {
    AUTO_SMART("auto", "تلقائي ذكي (الكل)", "يتعرف على vLinker و OBDLink و ELM327 و BLE و Wi-Fi تلقائياً"),
    ELM327_V15("elm327_15", "ELM327 v1.5 بلوتوث", "يدعم القطع القياسية عبر SPP Bluetooth"),
    VLINKER_OBDLINK("vlinker", "vLinker / OBDLink", "مثالي لهافال H9 لقراءة المحرك والقير والإطارات"),
    BLE_GATT("ble", "OBD-II BLE (4.0/5.0)", "مثل Veepeak و Vgate iCar BLE بدون اقتران قديم"),
    WIFI_TCP("wifi", "قطعة OBD-II واي فاي", "اتصال مباشر عبر 192.168.0.10:35000");

    companion object {
        fun fromId(id: String): ObdAdapterType =
            entries.firstOrNull { it.id == id } ?: AUTO_SMART
    }
}

enum class ObdConnectionStatus(val labelAr: String) {
    DISCONNECTED("بدون قطعة (وضع قياسي)"),
    SCANNING("جاري البحث عن قطعة OBD..."),
    CONNECTING("جاري الاتصال بكمبيوتر السيارة..."),
    CONNECTED("متصل بكمبيوتر السيارة مباشر"),
    ERROR("تعذر الاتصال بالقطعة — يعمل بالوضع القياسي")
}

data class ObdDeviceCandidate(
    val name: String,
    val address: String,
    val adapterType: ObdAdapterType,
    val isBonded: Boolean
)

data class TpmsQuadReading(
    val flPsi: Int,
    val frPsi: Int,
    val rlPsi: Int,
    val rrPsi: Int,
    val flTempC: Int = 32,
    val frTempC: Int = 32,
    val rlTempC: Int = 32,
    val rrTempC: Int = 32
)

data class TcuCanTarget(
    val header: String,
    val rxFilter: String,
    val labelAr: String
)

data class CachedTcuConfig(
    val header: String,
    val rxFilter: String,
    val pid: String
) {
    val isValid: Boolean
        get() = header.isNotBlank() && rxFilter.isNotBlank() && pid.isNotBlank()
}

val HAVAL_TCU_CAN_TARGETS: List<TcuCanTarget> = listOf(
    TcuCanTarget(header = "7E1", rxFilter = "7E9", labelAr = "وحدة القير TCU الأساسية"),
    TcuCanTarget(header = "7E2", rxFilter = "7EA", labelAr = "وحدة القير البديلة"),
    TcuCanTarget(header = "7E0", rxFilter = "7E8", labelAr = "كمبيوتر المحرك ECM (ZF 8HP)")
)

val GEARBOX_TEMP_CANDIDATE_PIDS: List<String> = listOf(
    "221940",
    "221E1C",
    "2211B3",
    "224650",
    "221004",
    "22F405",
    "01FE"
)

sealed interface GearboxDiagnosticUiState {
    data object Idle : GearboxDiagnosticUiState
    data object Scanning : GearboxDiagnosticUiState
    data class Found(
        val tempC: Int,
        val header: String,
        val rxFilter: String,
        val pid: String,
        val rawHex: String
    ) : GearboxDiagnosticUiState

    data class NotFound(
        val closestHeader: String?,
        val closestRxFilter: String?,
        val closestPid: String?,
        val closestRawHex: String?,
        val messageAr: String
    ) : GearboxDiagnosticUiState

    data class Error(val messageAr: String) : GearboxDiagnosticUiState
}

val HAVAL_BCM_CAN_TARGETS: List<TcuCanTarget> = listOf(
    TcuCanTarget(header = "740", rxFilter = "748", labelAr = "وحدة الهيكل BCM الأساسية (740→748)"),
    TcuCanTarget(header = "726", rxFilter = "72E", labelAr = "وحدة الهيكل BCM البديلة (726→72E)")
)

val BCM_LIGHTING_CANDIDATE_PIDS: List<String> = listOf(
    "22B001",
    "22B002",
    "224010",
    "223001",
    "222010",
    "220101"
)

data class BcmLightingState(
    val headlightsOn: Boolean? = null,
    val turnSignal: TurnSignalState? = null
)

data class BcmDiagnosticProbeEntry(
    val header: String,
    val rxFilter: String,
    val pid: String,
    val rawHex: String,
    val parsedHeadlightsOn: Boolean? = null,
    val parsedTurnSignal: TurnSignalState? = null
)

sealed interface BcmDiagnosticUiState {
    data object Idle : BcmDiagnosticUiState
    data object Scanning : BcmDiagnosticUiState
    data class Completed(
        val entries: List<BcmDiagnosticProbeEntry>,
        val summaryAr: String
    ) : BcmDiagnosticUiState

    data class Error(val messageAr: String) : BcmDiagnosticUiState
}

data class ObdLiveSnapshot(
    val status: ObdConnectionStatus = ObdConnectionStatus.DISCONNECTED,
    val activeAdapterType: ObdAdapterType = ObdAdapterType.AUTO_SMART,
    val connectedDeviceName: String? = null,
    val connectedAddress: String? = null,
    val chipIdentifier: String? = null,
    val speedKmh: Int? = null,
    val rpm: Int? = null,
    val engineTempC: Int? = null,
    val gearboxTempC: Int? = null,
    val batteryVolts: Float? = null,
    val fuelPercent: Int? = null,
    val tpmsReading: TpmsQuadReading? = null,
    val obdHeadlightsOn: Boolean? = null,
    val obdTurnSignal: TurnSignalState? = null,
    val lastDataMillis: Long = 0L,
    val lastErrorAr: String? = null
) {
    val isConnected: Boolean get() = status == ObdConnectionStatus.CONNECTED
    val hasFreshEngineTemp: Boolean get() = isConnected && engineTempC != null
    val hasFreshGearboxTemp: Boolean get() = isConnected && gearboxTempC != null
    val hasFreshTpms: Boolean get() = isConnected && tpmsReading != null
    val hasFreshBcmLights: Boolean get() = isConnected && (obdHeadlightsOn != null || obdTurnSignal != null)
}

// =====================================================================
// Pure Kotlin Protocol Parsers (ELM327 / OBD-II + HAVAL H9 GWM/ZF CAN)
// =====================================================================

private const val MAX_OBD_RESPONSE_BYTES = 4096

/**
 * Parses and validates that [rawHost] is strictly a private RFC 1918 car LAN IPv4 address:
 * - 192.168.0.0/16 (most Wi-Fi OBD-II adapters, e.g. 192.168.0.10)
 * - 10.0.0.0/8
 * - 172.16.0.0/12
 * Blocks public domains, public IPs, loopback (127.0.0.0/8), link-local/metadata (169.254.0.0/16),
 * and network/broadcast host addresses (.0 / .255).
 */
internal fun parsePrivateCarLanIpv4Bytes(rawHost: String): ByteArray? {
    val host = rawHost.trim()
    if (host.isEmpty() || host.length > 15) return null
    val parts = host.split('.')
    if (parts.size != 4) return null
    val octets = IntArray(4)
    for (i in 0 until 4) {
        val part = parts[i]
        if (part.isEmpty() || part.length > 3 || !part.all(Char::isDigit)) return null
        if (part.length > 1 && part.startsWith('0')) return null
        val value = part.toIntOrNull() ?: return null
        if (value !in 0..255) return null
        octets[i] = value
    }
    val o0 = octets[0]
    val o1 = octets[1]
    val o3 = octets[3]
    if (o3 == 0 || o3 == 255) return null
    val isPrivateLan = (o0 == 192 && o1 == 168) ||
        (o0 == 10) ||
        (o0 == 172 && o1 in 16..31)
    if (!isPrivateLan) return null
    return byteArrayOf(
        octets[0].toByte(),
        octets[1].toByte(),
        octets[2].toByte(),
        octets[3].toByte()
    )
}

fun isValidObdWifiHost(rawHost: String): Boolean = parsePrivateCarLanIpv4Bytes(rawHost) != null

fun isLikelyObdDeviceName(name: String?): Boolean {
    val n = name?.trim()?.lowercase(Locale.US) ?: return false
    if (n.isEmpty()) return false
    val keywords = listOf(
        "obd", "elm", "vlinker", "vgate", "icar", "veepeak", "konnwei",
        "obdlink", "bafx", "carista", "foxwell", "launch", "thinkdiag",
        "scan", "canbus", "gwm", "haval", "ancel", "viecar", "kw90"
    )
    return keywords.any { n.contains(it) }
}

fun detectObdAdapterProfile(deviceName: String?, address: String? = null): ObdAdapterType {
    val n = deviceName?.trim()?.lowercase(Locale.US).orEmpty()
    val addr = address?.trim()?.lowercase(Locale.US).orEmpty()
    if (addr.contains(".") || n.contains("wifi") || n.contains("wi-fi")) {
        return ObdAdapterType.WIFI_TCP
    }
    return when {
        n.contains("vlinker") || n.contains("obdlink") || n.contains("stpx") || n.contains("mx+") ->
            ObdAdapterType.VLINKER_OBDLINK
        n.contains("ble") || n.contains("veepeak") || n.contains("ios") || n.contains("icar pro") ->
            ObdAdapterType.BLE_GATT
        else -> ObdAdapterType.ELM327_V15
    }
}

fun parseElmHexBytes(rawResponse: String): List<Int> {
    if (rawResponse.isBlank()) return emptyList()
    val cleaned = rawResponse
        .uppercase(Locale.US)
        .replace("SEARCHING...", " ")
        .replace("NO DATA", " ")
        .replace("UNABLE TO CONNECT", " ")
        .replace("CAN ERROR", " ")
        .replace("BUS INIT", " ")
        .replace("STOPPED", " ")
        .replace("OK", " ")
        .replace(">", " ")

    val hexTokens = mutableListOf<Int>()
    for (line in cleaned.lines()) {
        var compact = line.replace(" ", "").trim()
        // Ignore non-hex status lines or 3-char CAN header prefix when ATH1 is active (e.g., 7E804410564, 7480462B00112)
        if (compact.length >= 9 && (compact.startsWith("7E") || compact.startsWith("75") || compact.startsWith("74") || compact.startsWith("72"))) {
            compact = compact.drop(3)
            // Drop ISO-TP single-frame length byte if matched (e.g. 04 41 ...)
            if (compact.length >= 6 && compact.startsWith("0")) {
                compact = compact.drop(2)
            }
        }
        val hexOnly = compact.filter { it in '0'..'9' || it in 'A'..'F' }
        if (hexOnly.length < 4 || hexOnly.length % 2 != 0) continue
        for (i in 0 until hexOnly.length step 2) {
            hexOnly.substring(i, i + 2).toIntOrNull(16)?.let { hexTokens.add(it) }
        }
        if (hexTokens.isNotEmpty()) break
    }
    return hexTokens
}

fun parseEngineCoolantTempC(bytes: List<Int>): Int? {
    val idx = findPidPairIndex(bytes, 0x41, 0x05) ?: return null
    val rawA = bytes.getOrNull(idx + 2) ?: return null
    val temp = rawA - 40
    return temp.takeIf { it in -40..150 }
}

fun parseEngineRpm(bytes: List<Int>): Int? {
    val idx = findPidPairIndex(bytes, 0x41, 0x0C) ?: return null
    val a = bytes.getOrNull(idx + 2) ?: return null
    val b = bytes.getOrNull(idx + 3) ?: return null
    val rpm = ((a * 256) + b) / 4
    return rpm.takeIf { it in 0..9000 }
}

fun parseVehicleSpeedKmh(bytes: List<Int>): Int? {
    val idx = findPidPairIndex(bytes, 0x41, 0x0D) ?: return null
    val a = bytes.getOrNull(idx + 2) ?: return null
    return a.takeIf { it in 0..255 }
}

fun parseFuelLevelPercent(bytes: List<Int>): Int? {
    val idx = findPidPairIndex(bytes, 0x41, 0x2F) ?: return null
    val a = bytes.getOrNull(idx + 2) ?: return null
    return ((a * 100) / 255).coerceIn(0, 100)
}

fun parseControlModuleVoltage(bytes: List<Int>): Float? {
    val idx = findPidPairIndex(bytes, 0x41, 0x42) ?: return null
    val a = bytes.getOrNull(idx + 2) ?: return null
    val b = bytes.getOrNull(idx + 3) ?: return null
    val volts = ((a * 256) + b) / 1000f
    return volts.takeIf { it in 7.0f..18.0f }
}

fun parseAtRvVoltage(rawResponse: String): Float? {
    val match = Regex("""(\d{1,2}\.\d{1,2})\s*V?""", RegexOption.IGNORE_CASE).find(rawResponse)
        ?: return null
    val v = match.groupValues[1].toFloatOrNull() ?: return null
    return v.takeIf { it in 7.0f..18.5f }
}

/**
 * Sanitizes raw ELM327 text by stripping prompts, SEARCHING..., NO DATA, bus errors,
 * and extra whitespace so hex parsers and diagnostics work on clean frames.
 */
fun sanitizeObdRawHexResponse(rawResponse: String): String {
    if (rawResponse.isBlank()) return ""
    return rawResponse
        .uppercase(Locale.US)
        .replace("\r", "\n")
        .lines()
        .map { line ->
            line.replace("SEARCHING...", "")
                .replace("NO DATA", "")
                .replace("UNABLE TO CONNECT", "")
                .replace("CAN ERROR", "")
                .replace("BUS INIT", "")
                .replace("STOPPED", "")
                .replace("OK", "")
                .replace(">", "")
                .replace("?", "")
                .trim()
        }
        .filter { it.isNotEmpty() }
        .joinToString(" | ")
}

/**
 * Returns true if the parsed OBD/UDS frame is a negative response (Service 0x7F).
 */
fun isNegativeUdsResponse(bytes: List<Int>): Boolean {
    if (bytes.isEmpty()) return false
    if (bytes[0] == 0x7F) return true
    for (i in 0 until bytes.size - 2) {
        if (bytes[i] == 0x7F && (bytes[i + 1] == 0x22 || bytes[i + 1] == 0x01 || bytes[i + 1] == 0x21)) {
            return true
        }
    }
    return false
}

/**
 * Parses Gearbox / Transmission fluid temperature (ATF) from raw ELM327 text after stripping
 * SEARCHING..., NO DATA, whitespace, and rejecting 7F negative responses.
 */
fun parseGearboxTempCFromRaw(rawResponse: String): Int? {
    val sanitized = sanitizeObdRawHexResponse(rawResponse)
    if (sanitized.isBlank()) return null
    val bytes = parseElmHexBytes(sanitized)
    if (bytes.isEmpty() || isNegativeUdsResponse(bytes)) return null
    return parseGearboxTempC(bytes)
}

/**
 * Parses Gearbox / Transmission fluid temperature from SAE Mode 01 (PID FE: 41 FE AA) or
 * UDS Mode 22 (62 XX YY AA or 62 XX YY AA BB) used on ZF 8HP (HAVAL H9) and standard TCU modules.
 * Supports:
 * - 1-byte encoding: AA - 40
 * - 2-byte encoding: ((A * 256 + B) / 10) - 40
 * Strictly validates the realistic ATF temperature range (-20..160°C) and rejects 7F negative frames.
 */
fun parseGearboxTempC(bytes: List<Int>): Int? {
    if (bytes.isEmpty() || isNegativeUdsResponse(bytes)) return null
    val udsIdx = findUdsDidIndex(bytes)
    if (udsIdx != null) {
        val a = bytes.getOrNull(udsIdx + 3) ?: return null
        val b = bytes.getOrNull(udsIdx + 4)
        // Check 2-byte scaled formula ((A * 256 + B) / 10) - 40 first when 2 data bytes are present
        if (b != null) {
            val twoByteTemp = ((a * 256 + b) / 10) - 40
            if (twoByteTemp in -20..160) return twoByteTemp
        }
        // Standard 1-byte offset formula (A - 40)
        val oneByteTemp = a - 40
        if (oneByteTemp in -20..160) return oneByteTemp
    }
    val mode01Idx = findPidPairIndex(bytes, 0x41, 0xFE)
    if (mode01Idx != null) {
        val a = bytes.getOrNull(mode01Idx + 2) ?: return null
        val b = bytes.getOrNull(mode01Idx + 3)
        if (b != null) {
            val twoByteTemp = ((a * 256 + b) / 10) - 40
            if (twoByteTemp in -20..160) return twoByteTemp
        }
        val oneByteTemp = a - 40
        if (oneByteTemp in -20..160) return oneByteTemp
    }
    return null
}

/**
 * Light speed-change smoothing that prevents single-sample sensor flicker without adding lag:
 * - Always snaps immediately to 0 when the car is stationary.
 * - Passes normal acceleration/deceleration through directly while damping ±1 km/h jitter.
 */
internal fun smoothObdSpeedSample(previousSpeedKmh: Int?, rawSpeedKmh: Int): Int {
    val cleanRaw = rawSpeedKmh.coerceIn(0, 255)
    if (cleanRaw == 0 || previousSpeedKmh == null) return cleanRaw
    val delta = cleanRaw - previousSpeedKmh
    return when {
        kotlin.math.abs(delta) >= 2 -> cleanRaw
        else -> cleanRaw
    }
}

/**
 * Parses experimental GWM / HAVAL BCM UDS lighting & turn-signal frames (62 XX YY D0 [D1 ...]).
 * Rejects negative responses (7F ..) and NO DATA.
 * Bit mapping (baseline GWM BCM):
 * - D0 bit 0/1 (0x03): Parking / Low-beam headlights active
 * - D0 bit 4 (0x10): Left turn indicator, bit 5 (0x20): Right turn indicator, bit 6 (0x40): Hazard
 * - Optional D1 bit 0/1 fallback if D0 turn bits are 0 and D1 carries indicator flags.
 */
fun parseBcmLightingFromRaw(raw: String): BcmLightingState? {
    val cleaned = sanitizeObdRawHexResponse(raw)
    if (cleaned.isEmpty()) return null
    val bytes = parseElmHexBytes(cleaned)
    if (bytes.isEmpty() || isNegativeUdsResponse(bytes)) return null
    val udsIdx = findUdsDidIndex(bytes) ?: return null
    if (bytes.size < udsIdx + 4) return null

    val d0 = bytes[udsIdx + 3]
    val d1 = bytes.getOrNull(udsIdx + 4)
    val headlightsOn = (d0 and 0x03) != 0
    val leftD0 = (d0 and 0x10) != 0
    val rightD0 = (d0 and 0x20) != 0
    val hazardD0 = (d0 and 0x40) != 0

    val turnSignal = when {
        hazardD0 || (leftD0 && rightD0) -> TurnSignalState.HAZARD
        leftD0 -> TurnSignalState.LEFT
        rightD0 -> TurnSignalState.RIGHT
        d1 != null && (d1 and 0x03) == 0x03 -> TurnSignalState.HAZARD
        d1 != null && (d1 and 0x01) != 0 -> TurnSignalState.LEFT
        d1 != null && (d1 and 0x02) != 0 -> TurnSignalState.RIGHT
        else -> TurnSignalState.NONE
    }
    return BcmLightingState(
        headlightsOn = headlightsOn,
        turnSignal = turnSignal
    )
}

/**
 * Parses GWM / HAVAL UDS TPMS response (62 xx yy P_FL P_FR P_RL P_RR [T_FL T_FR T_RL T_RR]).
 * Supports both raw PSI bytes (20..60) and GWM kPa/0.145 scaled bytes (e.g., byte * 2 -> kPa -> PSI).
 */
fun parseTpmsQuadFrame(bytes: List<Int>): TpmsQuadReading? {
    val udsIdx = findUdsDidIndex(bytes) ?: return null
    if (bytes.size < udsIdx + 7) return null
    val p1 = scaleTpmsByteToPsi(bytes[udsIdx + 3]) ?: return null
    val p2 = scaleTpmsByteToPsi(bytes[udsIdx + 4]) ?: return null
    val p3 = scaleTpmsByteToPsi(bytes[udsIdx + 5]) ?: return null
    val p4 = scaleTpmsByteToPsi(bytes[udsIdx + 6]) ?: return null

    fun parseWheelTemp(offset: Int): Int {
        val raw = bytes.getOrNull(udsIdx + offset) ?: return 32
        val t = raw - 40
        return if (t in 0..90) t else 32
    }

    return TpmsQuadReading(
        flPsi = p1,
        frPsi = p2,
        rlPsi = p3,
        rrPsi = p4,
        flTempC = parseWheelTemp(7),
        frTempC = parseWheelTemp(8),
        rlTempC = parseWheelTemp(9),
        rrTempC = parseWheelTemp(10)
    )
}

private fun scaleTpmsByteToPsi(rawByte: Int): Int? {
    if (rawByte == 0xFF || rawByte == 0) return null
    // Some BCM modules encode direct PSI (15..65); GWM CAN often encodes 1.38 kPa/bit or 2 kPa/bit
    return when {
        rawByte in 15..62 -> rawByte
        rawByte in 70..220 -> (rawByte * 2.0 * 0.145038).toInt().coerceIn(15, 65)
        else -> null
    }
}

private fun findPidPairIndex(bytes: List<Int>, serviceByte: Int, pidByte: Int): Int? {
    for (i in 0 until bytes.size - 2) {
        if (bytes[i] == serviceByte && bytes[i + 1] == pidByte) return i
    }
    return null
}

private fun findUdsDidIndex(bytes: List<Int>): Int? {
    for (i in 0 until bytes.size - 3) {
        if (bytes[i] == 0x62) return i
    }
    return null
}

// =====================================================================
// Multi-Transport OBD-II Connection Engine (SPP + BLE GATT + Wi-Fi TCP)
// =====================================================================

private interface ObdTransport {
    suspend fun open(): Boolean
    suspend fun sendCommand(command: String, timeoutMs: Long = 1600L): String?
    fun close()
}

private class ClassicBluetoothObdTransport(
    private val device: BluetoothDevice
) : ObdTransport {
    private val sppUuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    @SuppressLint("MissingPermission")
    override suspend fun open(): Boolean = withContext(Dispatchers.IO) {
        try {
            val s = try {
                device.createRfcommSocketToServiceRecord(sppUuid).also { it.connect() }
            } catch (_: Exception) {
                device.createInsecureRfcommSocketToServiceRecord(sppUuid).also { it.connect() }
            }
            socket = s
            input = s.inputStream
            output = s.outputStream
            true
        } catch (_: Exception) {
            close()
            false
        }
    }

    override suspend fun sendCommand(command: String, timeoutMs: Long): String? = withContext(Dispatchers.IO) {
        val out = output ?: return@withContext null
        val inp = input ?: return@withContext null
        try {
            while (inp.available() > 0) inp.read()
            out.write("$command\r".toByteArray(Charsets.US_ASCII))
            out.flush()
            readUntilPrompt(inp, timeoutMs)
        } catch (_: Exception) {
            null
        }
    }

    override fun close() {
        try { input?.close() } catch (_: Exception) {}
        try { output?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        input = null
        output = null
        socket = null
    }
}

private class WifiTcpObdTransport(
    private val host: String,
    private val port: Int
) : ObdTransport {
    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    override suspend fun open(): Boolean = withContext(Dispatchers.IO) {
        val ipv4Bytes = parsePrivateCarLanIpv4Bytes(host) ?: return@withContext false
        val inetAddr = runCatching { InetAddress.getByAddress(ipv4Bytes) }.getOrNull()
            ?: return@withContext false
        if (!inetAddr.isSiteLocalAddress ||
            inetAddr.isLoopbackAddress ||
            inetAddr.isLinkLocalAddress ||
            inetAddr.isAnyLocalAddress ||
            inetAddr.isMulticastAddress
        ) {
            return@withContext false
        }
        val candidatePorts = listOf(port.coerceIn(1, 65535), 35000, 23).distinct()
        for (p in candidatePorts) {
            try {
                val s = Socket()
                s.connect(InetSocketAddress(inetAddr, p), 2500)
                s.soTimeout = 1800
                socket = s
                input = s.getInputStream()
                output = s.getOutputStream()
                return@withContext true
            } catch (_: Exception) {
                close()
            }
        }
        false
    }

    override suspend fun sendCommand(command: String, timeoutMs: Long): String? = withContext(Dispatchers.IO) {
        val out = output ?: return@withContext null
        val inp = input ?: return@withContext null
        try {
            while (inp.available() > 0) inp.read()
            out.write("$command\r".toByteArray(Charsets.US_ASCII))
            out.flush()
            readUntilPrompt(inp, timeoutMs)
        } catch (_: Exception) {
            null
        }
    }

    override fun close() {
        try { input?.close() } catch (_: Exception) {}
        try { output?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        input = null
        output = null
        socket = null
    }
}

private class BleGattObdTransport(
    private val context: Context,
    private val device: BluetoothDevice
) : ObdTransport {
    private val knownServices = listOf(
        UUID.fromString("0000FFF0-0000-1000-8000-00805F9B34FB"),
        UUID.fromString("0000FFE0-0000-1000-8000-00805F9B34FB"),
        UUID.fromString("E7810A71-73AE-499D-8C15-FAA9AEF0C3F2")
    )
    private val cccdUuid = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")

    @Volatile
    private var gatt: BluetoothGatt? = null
    @Volatile
    private var writeChar: BluetoothGattCharacteristic? = null
    @Volatile
    private var readyDeferred: CompletableDeferred<Boolean>? = null
    @Volatile
    private var commandDeferred: CompletableDeferred<String>? = null
    private val responseBuffer = StringBuilder()

    @SuppressLint("MissingPermission")
    override suspend fun open(): Boolean = withContext(Dispatchers.IO) {
        val ready = CompletableDeferred<Boolean>()
        readyDeferred = ready
        val cb = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    readyDeferred?.complete(false)
                    commandDeferred?.complete("")
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    readyDeferred?.complete(false)
                    return
                }
                val service = knownServices.firstNotNullOfOrNull { g.getService(it) }
                    ?: g.services.firstOrNull { svc ->
                        svc.characteristics.any { ch ->
                            (ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                                (ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                        }
                    }

                if (service == null) {
                    readyDeferred?.complete(false)
                    return
                }

                val notifyCh = service.characteristics.firstOrNull {
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                        (it.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                }
                val wrCh = service.characteristics.firstOrNull {
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                        (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                } ?: notifyCh

                writeChar = wrCh
                if (notifyCh != null) {
                    g.setCharacteristicNotification(notifyCh, true)
                    val desc = notifyCh.getDescriptor(cccdUuid)
                    if (desc != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            g.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                        } else {
                            @Suppress("DEPRECATION")
                            desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            @Suppress("DEPRECATION")
                            g.writeDescriptor(desc)
                        }
                    }
                }
                readyDeferred?.complete(wrCh != null)
            }

            @Deprecated("Deprecated in Android 13")
            override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION")
                val chunk = ch.value?.toString(Charsets.US_ASCII).orEmpty()
                handleIncomingChunk(chunk)
            }

            override fun onCharacteristicChanged(
                g: BluetoothGatt,
                ch: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                handleIncomingChunk(value.toString(Charsets.US_ASCII))
            }
        }

        gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, false, cb, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, false, cb)
        }

        val ok = withTimeoutOrNull(7000L) { ready.await() } == true
        if (!ok) close()
        ok
    }

    private fun handleIncomingChunk(chunk: String) {
        synchronized(responseBuffer) {
            if (responseBuffer.length + chunk.length > 4096) {
                responseBuffer.clear()
            }
            responseBuffer.append(chunk)
            if (responseBuffer.contains(">")) {
                val full = responseBuffer.toString()
                responseBuffer.clear()
                commandDeferred?.complete(full)
            }
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun sendCommand(command: String, timeoutMs: Long): String? = withContext(Dispatchers.IO) {
        val g = gatt ?: return@withContext null
        val ch = writeChar ?: return@withContext null
        synchronized(responseBuffer) { responseBuffer.clear() }
        val deferred = CompletableDeferred<String>()
        commandDeferred = deferred
        val payload = "$command\r".toByteArray(Charsets.US_ASCII)
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val writeType = if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            } else {
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            }
            g.writeCharacteristic(ch, payload, writeType) == android.bluetooth.BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            ch.value = payload
            @Suppress("DEPRECATION")
            g.writeCharacteristic(ch)
        }
        if (!ok) return@withContext null
        withTimeoutOrNull(timeoutMs) { deferred.await() }
    }

    @SuppressLint("MissingPermission")
    override fun close() {
        val pendingReady = readyDeferred
        readyDeferred = null
        pendingReady?.complete(false)

        val pendingCommand = commandDeferred
        commandDeferred = null
        pendingCommand?.complete("")

        synchronized(responseBuffer) { responseBuffer.clear() }
        val activeGatt = gatt
        gatt = null
        writeChar = null
        try { activeGatt?.disconnect() } catch (_: Exception) {}
        try { activeGatt?.close() } catch (_: Exception) {}
    }
}

private fun readUntilPrompt(input: InputStream, timeoutMs: Long): String {
    val sb = StringBuilder()
    val start = System.currentTimeMillis()
    val buf = ByteArray(128)
    while (System.currentTimeMillis() - start < timeoutMs) {
        val avail = input.available()
        if (avail > 0) {
            val remainingCap = MAX_OBD_RESPONSE_BYTES - sb.length
            if (remainingCap <= 0) break
            val count = input.read(buf, 0, avail.coerceAtMost(buf.size).coerceAtMost(remainingCap))
            if (count > 0) {
                sb.append(String(buf, 0, count, Charsets.US_ASCII))
                if (sb.contains(">") || sb.length >= MAX_OBD_RESPONSE_BYTES) break
            }
        } else {
            Thread.sleep(25)
        }
    }
    return sb.toString()
}

class Obd2Manager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onTcuConfigDiscovered: (header: String, rxFilter: String, pid: String) -> Unit = { _, _, _ -> }
) {
    private val _snapshot = MutableStateFlow(ObdLiveSnapshot())
    val snapshot: StateFlow<ObdLiveSnapshot> = _snapshot.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<ObdDeviceCandidate>>(emptyList())
    val discoveredDevices: StateFlow<List<ObdDeviceCandidate>> = _discoveredDevices.asStateFlow()

    private val bluetoothManager: BluetoothManager? by lazy {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    }
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private var connectionJob: Job? = null
    private var autoMonitorJob: Job? = null
    private var bleScanJob: Job? = null
    @Volatile
    private var activeTransport: ObdTransport? = null
    private val transportMutex = Mutex()

    private var preferredAddress: String = ""
    private var preferredType: ObdAdapterType = ObdAdapterType.AUTO_SMART
    private var autoConnectEnabled: Boolean = true
    private var wifiHost: String = "192.168.0.10"
    private var wifiPort: Int = 35000

    @Volatile
    private var cachedTcuConfig: CachedTcuConfig? = null
    @Volatile
    private var cachedTcuConsecutiveMisses: Int = 0
    @Volatile
    private var bcmTurnSignalSyncEnabled: Boolean = false
    @Volatile
    private var cachedBcmConfig: CachedTcuConfig? = null
    @Volatile
    private var cachedBcmConsecutiveMisses: Int = 0

    fun setCachedTcuConfig(header: String, rxFilter: String, pid: String) {
        val cleanH = header.trim().uppercase(Locale.US)
        val cleanRx = rxFilter.trim().uppercase(Locale.US)
        val cleanPid = pid.trim().uppercase(Locale.US)
        if (cleanH.isNotEmpty() && cleanRx.isNotEmpty() && cleanPid.isNotEmpty()) {
            cachedTcuConfig = CachedTcuConfig(cleanH, cleanRx, cleanPid)
            cachedTcuConsecutiveMisses = 0
        } else {
            cachedTcuConfig = null
            cachedTcuConsecutiveMisses = 0
        }
    }

    fun setBcmTurnSignalSyncEnabled(enabled: Boolean) {
        bcmTurnSignalSyncEnabled = enabled
        if (!enabled) {
            cachedBcmConsecutiveMisses = 0
            _snapshot.update { it.copy(obdHeadlightsOn = null, obdTurnSignal = null) }
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (autoConnectEnabled && !_snapshot.value.isConnected && device != null) {
                        @SuppressLint("MissingPermission")
                        val devName = safeDeviceName(device)
                        if (device.address == preferredAddress || isLikelyObdDeviceName(devName)) {
                            connectBluetoothDevice(device, preferredType)
                        }
                    }
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (btState == BluetoothAdapter.STATE_ON && autoConnectEnabled) {
                        tryAutoConnectIfIdle()
                    } else if (btState == BluetoothAdapter.STATE_OFF) {
                        disconnect(userInitiated = false)
                    }
                }
            }
        }
    }

    @Volatile
    private var receiverRegistered = false

    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun startMonitoring(
        autoConnect: Boolean,
        adapterType: ObdAdapterType,
        savedAddress: String,
        host: String,
        port: Int
    ) {
        autoConnectEnabled = autoConnect
        preferredType = adapterType
        preferredAddress = savedAddress
        wifiHost = host.trim().takeIf(::isValidObdWifiHost) ?: "192.168.0.10"
        wifiPort = port.coerceIn(1, 65535)

        if (!receiverRegistered) {
            try {
                val filter = IntentFilter().apply {
                    addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(bluetoothReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    context.registerReceiver(bluetoothReceiver, filter)
                }
                receiverRegistered = true
            } catch (_: Exception) {
            }
        }

        refreshBondedDevices()

        if (autoMonitorJob == null) {
            autoMonitorJob = scope.launch(Dispatchers.IO) {
                while (isActive) {
                    if (autoConnectEnabled &&
                        _snapshot.value.status != ObdConnectionStatus.CONNECTED &&
                        _snapshot.value.status != ObdConnectionStatus.CONNECTING
                    ) {
                        tryAutoConnectIfIdle(silentIfNone = true)
                    }
                    delay(12_000L)
                }
            }
        }
    }

    fun updateConfig(
        autoConnect: Boolean,
        adapterType: ObdAdapterType,
        savedAddress: String,
        host: String,
        port: Int
    ) {
        autoConnectEnabled = autoConnect
        preferredType = adapterType
        preferredAddress = savedAddress
        wifiHost = host.trim().takeIf(::isValidObdWifiHost) ?: "192.168.0.10"
        wifiPort = port.coerceIn(1, 65535)
        if (autoConnectEnabled && !_snapshot.value.isConnected) {
            tryAutoConnectIfIdle(silentIfNone = true)
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshBondedDevices(): List<ObdDeviceCandidate> {
        if (!hasBluetoothPermissions()) return emptyList()
        val adapter = bluetoothAdapter ?: return emptyList()
        val bonded = try {
            adapter.bondedDevices.orEmpty().map { dev ->
                val name = safeDeviceName(dev) ?: "جهاز بلوتوث"
                ObdDeviceCandidate(
                    name = name,
                    address = dev.address,
                    adapterType = detectObdAdapterProfile(name, dev.address),
                    isBonded = true
                )
            }.sortedByDescending { isLikelyObdDeviceName(it.name) }
        } catch (_: Exception) {
            emptyList()
        }

        val currentNonBonded = _discoveredDevices.value.filterNot { d -> bonded.any { it.address == d.address } }
        val merged = bonded + currentNonBonded
        _discoveredDevices.value = merged
        return merged
    }

    @SuppressLint("MissingPermission")
    fun startBleDiscovery() {
        if (!hasBluetoothPermissions()) return
        val scanner = bluetoothAdapter?.bluetoothLeScanner ?: return
        bleScanJob?.cancel()
        _snapshot.update {
            if (!it.isConnected) it.copy(status = ObdConnectionStatus.SCANNING) else it
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val name = safeDeviceName(dev) ?: return
                if (!isLikelyObdDeviceName(name)) return
                val candidate = ObdDeviceCandidate(
                    name = name,
                    address = dev.address,
                    adapterType = ObdAdapterType.BLE_GATT,
                    isBonded = false
                )
                _discoveredDevices.update { list ->
                    if (list.any { it.address == candidate.address }) list else list + candidate
                }
            }
        }

        bleScanJob = scope.launch(Dispatchers.IO) {
            try {
                scanner.startScan(callback)
                delay(6500L)
                scanner.stopScan(callback)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            } finally {
                runCatching { scanner.stopScan(callback) }
                _snapshot.update {
                    if (it.status == ObdConnectionStatus.SCANNING) {
                        it.copy(status = ObdConnectionStatus.DISCONNECTED)
                    } else it
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun tryAutoConnectIfIdle(silentIfNone: Boolean = false) {
        if (_snapshot.value.isConnected || _snapshot.value.status == ObdConnectionStatus.CONNECTING) return

        if (preferredType == ObdAdapterType.WIFI_TCP) {
            connectWifi(wifiHost, wifiPort)
            return
        }

        if (!hasBluetoothPermissions() || bluetoothAdapter?.isEnabled != true) {
            if (!silentIfNone) {
                _snapshot.update {
                    it.copy(
                        status = ObdConnectionStatus.DISCONNECTED,
                        lastErrorAr = "يرجى تفعيل البلوتوث أو منح صلاحية الاتصال بالقطع القريبة"
                    )
                }
            }
            return
        }

        val bonded = try {
            bluetoothAdapter?.bondedDevices.orEmpty()
        } catch (_: Exception) {
            emptySet()
        }

        val target = bonded.firstOrNull { preferredAddress.isNotBlank() && it.address == preferredAddress }
            ?: bonded.firstOrNull { isLikelyObdDeviceName(safeDeviceName(it)) }

        if (target != null) {
            connectBluetoothDevice(target, preferredType)
        } else if (!silentIfNone) {
            _snapshot.update {
                it.copy(
                    status = ObdConnectionStatus.DISCONNECTED,
                    lastErrorAr = "لم يتم العثور على قطعة OBD مقترنة — يعمل التطبيق بالوضع القياسي"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectByAddress(address: String, requestedType: ObdAdapterType = preferredType) {
        if (address.contains(".")) {
            connectWifi(address, wifiPort)
            return
        }
        val dev = try {
            bluetoothAdapter?.getRemoteDevice(address)
        } catch (_: Exception) {
            null
        }
        if (dev != null) {
            connectBluetoothDevice(dev, requestedType)
        }
    }

    fun connectWifi(host: String = wifiHost, port: Int = wifiPort) {
        val cleanHost = host.trim()
        if (!isValidObdWifiHost(cleanHost)) {
            _snapshot.update {
                it.copy(
                    status = ObdConnectionStatus.ERROR,
                    lastErrorAr = "عنوان Wi-Fi OBD يجب أن يكون داخل الشبكة المحلية للسيارة فقط (مثل 192.168.0.10)"
                )
            }
            return
        }
        val cleanPort = port.coerceIn(1, 65535)
        val transport = WifiTcpObdTransport(cleanHost, cleanPort)
        startSession(
            transport = transport,
            fallbackBleTransport = null,
            deviceName = "Wi-Fi OBD ($cleanHost)",
            address = "$cleanHost:$cleanPort",
            adapterType = ObdAdapterType.WIFI_TCP
        )
    }

    @SuppressLint("MissingPermission")
    private fun connectBluetoothDevice(device: BluetoothDevice, requestedType: ObdAdapterType) {
        if (!hasBluetoothPermissions()) return
        val devName = safeDeviceName(device) ?: "قطعة OBD"
        val resolvedType = if (requestedType == ObdAdapterType.AUTO_SMART) {
            detectObdAdapterProfile(devName, device.address)
        } else {
            requestedType
        }
        val primary: ObdTransport = if (resolvedType == ObdAdapterType.BLE_GATT) {
            BleGattObdTransport(context, device)
        } else {
            ClassicBluetoothObdTransport(device)
        }
        val fallbackBle: ObdTransport? = if (resolvedType != ObdAdapterType.BLE_GATT) {
            BleGattObdTransport(context, device)
        } else null

        startSession(
            transport = primary,
            fallbackBleTransport = fallbackBle,
            deviceName = devName,
            address = device.address,
            adapterType = resolvedType
        )
    }

    private fun startSession(
        transport: ObdTransport,
        fallbackBleTransport: ObdTransport?,
        deviceName: String,
        address: String,
        adapterType: ObdAdapterType
    ) {
        disconnect(userInitiated = false)
        connectionJob = scope.launch(Dispatchers.IO) {
            _snapshot.update {
                it.copy(
                    status = ObdConnectionStatus.CONNECTING,
                    activeAdapterType = adapterType,
                    connectedDeviceName = deviceName,
                    connectedAddress = address,
                    lastErrorAr = null
                )
            }

            var openedTransport: ObdTransport? = if (transport.open()) transport else null
            var effectiveType = adapterType
            if (openedTransport == null && fallbackBleTransport != null && fallbackBleTransport.open()) {
                openedTransport = fallbackBleTransport
                effectiveType = ObdAdapterType.BLE_GATT
            }

            if (openedTransport == null) {
                _snapshot.update {
                    it.copy(
                        status = ObdConnectionStatus.ERROR,
                        lastErrorAr = "تعذر الاتصال بـ $deviceName — تأكد من تركيب القطعة وتشغيل السويتش"
                    )
                }
                delay(3500L)
                _snapshot.update {
                    if (it.status == ObdConnectionStatus.ERROR) {
                        it.copy(status = ObdConnectionStatus.DISCONNECTED)
                    } else it
                }
                return@launch
            }

            activeTransport = openedTransport
            val chipInfo = initializeElmAdapter(openedTransport)

            _snapshot.update {
                it.copy(
                    status = ObdConnectionStatus.CONNECTED,
                    activeAdapterType = effectiveType,
                    chipIdentifier = chipInfo,
                    lastErrorAr = null
                )
            }

            var consecutiveFailures = 0
            var lastSlowPollElapsedMs = 0L
            var lastBcmPollElapsedMs = 0L
            var lastSpeedSample: Int? = null
            val slowPollIntervalMs = 4_000L
            val bcmFastCachedIntervalMs = 1_100L

            while (isActive && _snapshot.value.isConnected) {
                val loopStartMs = android.os.SystemClock.elapsedRealtime()
                var gotAnyFrame = false

                // === FAST TRACK (~150–200ms): Vehicle Speed (010D) + Engine RPM (010C) ===
                transportMutex.withLock {
                    openedTransport.sendCommand("010D", timeoutMs = 550L)
                }?.let { raw ->
                    parseVehicleSpeedKmh(parseElmHexBytes(raw))?.let { spd ->
                        gotAnyFrame = true
                        val smoothedSpeed = smoothObdSpeedSample(lastSpeedSample, spd)
                        lastSpeedSample = smoothedSpeed
                        _snapshot.update { it.copy(speedKmh = smoothedSpeed, lastDataMillis = System.currentTimeMillis()) }
                    }
                }

                transportMutex.withLock {
                    openedTransport.sendCommand("010C", timeoutMs = 550L)
                }?.let { raw ->
                    parseEngineRpm(parseElmHexBytes(raw))?.let { rpm ->
                        gotAnyFrame = true
                        _snapshot.update { it.copy(rpm = rpm, lastDataMillis = System.currentTimeMillis()) }
                    }
                }

                // === OPTIONAL THROTTLED BCM TRACK (~1.1s when cached, never blocks 010D fast track) ===
                val afterFastElapsedMs = android.os.SystemClock.elapsedRealtime()
                if (bcmTurnSignalSyncEnabled &&
                    cachedBcmConfig?.isValid == true &&
                    (afterFastElapsedMs - lastBcmPollElapsedMs) >= bcmFastCachedIntervalMs
                ) {
                    lastBcmPollElapsedMs = afterFastElapsedMs
                    transportMutex.withLock {
                        pollBcmLightingCachedOnce(openedTransport)
                    }
                }

                // === SLOW TRACK (every 4 seconds): Coolant Temp, Battery, Fuel, Gearbox ATF & TPMS ===
                val nowElapsedMs = android.os.SystemClock.elapsedRealtime()
                if (lastSlowPollElapsedMs == 0L || (nowElapsedMs - lastSlowPollElapsedMs) >= slowPollIntervalMs) {
                    lastSlowPollElapsedMs = nowElapsedMs

                    transportMutex.withLock {
                        openedTransport.sendCommand("0105", timeoutMs = 750L)
                    }?.let { raw ->
                        parseEngineCoolantTempC(parseElmHexBytes(raw))?.let { temp ->
                            gotAnyFrame = true
                            _snapshot.update { it.copy(engineTempC = temp, lastDataMillis = System.currentTimeMillis()) }
                        }
                    }

                    transportMutex.withLock {
                        openedTransport.sendCommand("ATRV", timeoutMs = 650L)
                    }?.let { raw ->
                        parseAtRvVoltage(raw)?.let { volts ->
                            _snapshot.update { it.copy(batteryVolts = volts) }
                        }
                    }

                    transportMutex.withLock {
                        openedTransport.sendCommand("012F", timeoutMs = 750L)
                    }?.let { raw ->
                        parseFuelLevelPercent(parseElmHexBytes(raw))?.let { fuel ->
                            _snapshot.update { it.copy(fuelPercent = fuel) }
                        }
                    }

                    transportMutex.withLock {
                        pollHavalExtendedModules(openedTransport)
                    }
                }

                if (gotAnyFrame) {
                    consecutiveFailures = 0
                } else {
                    consecutiveFailures++
                    if (consecutiveFailures >= 18) {
                        break
                    }
                }

                val loopElapsedMs = android.os.SystemClock.elapsedRealtime() - loopStartMs
                val remainingDelayMs = (165L - loopElapsedMs).coerceIn(35L, 165L)
                delay(remainingDelayMs)
            }

            openedTransport.close()
            activeTransport = null
            _snapshot.update {
                it.copy(
                    status = ObdConnectionStatus.DISCONNECTED,
                    speedKmh = null,
                    rpm = null,
                    engineTempC = null,
                    gearboxTempC = null,
                    tpmsReading = null,
                    obdHeadlightsOn = null,
                    obdTurnSignal = null
                )
            }
        }
    }

    private suspend fun initializeElmAdapter(transport: ObdTransport): String? {
        transport.sendCommand("ATZ", 2200L)
        val ati = transport.sendCommand("ATI", 1000L)?.trim()?.lines()?.firstOrNull()
        transport.sendCommand("ATE0")
        transport.sendCommand("ATL0")
        transport.sendCommand("ATS0")
        transport.sendCommand("ATH0")
        transport.sendCommand("ATSP0")
        return ati
    }

    private suspend fun queryTcuPairOnce(
        transport: ObdTransport,
        header: String,
        rxFilter: String,
        pid: String,
        timeoutMs: Long = 750L
    ): Pair<Int?, String> {
        transport.sendCommand("ATSH $header", 500L)
        transport.sendCommand("ATCRA $rxFilter", 500L)
        val raw = transport.sendCommand(pid, timeoutMs).orEmpty()
        val parsed = parseGearboxTempCFromRaw(raw)
        return parsed to raw
    }

    private suspend fun resetCanFilterAndHeaderSafely(transport: ObdTransport) {
        runCatching { transport.sendCommand("ATCRA", 500L) }
        runCatching { transport.sendCommand("ATSH 7DF", 500L) }
    }

    private suspend fun pollHavalExtendedModules(transport: ObdTransport) {
        try {
            // 1. Gearbox / ATF temperature using cached (header, rxFilter, pid) first for minimal bus overhead
            var foundGearTemp: Int? = null
            val cached = cachedTcuConfig?.takeIf { it.isValid }
            if (cached != null) {
                val (parsed, _) = queryTcuPairOnce(
                    transport = transport,
                    header = cached.header,
                    rxFilter = cached.rxFilter,
                    pid = cached.pid
                )
                if (parsed != null) {
                    foundGearTemp = parsed
                    cachedTcuConsecutiveMisses = 0
                } else {
                    cachedTcuConsecutiveMisses++
                    if (cachedTcuConsecutiveMisses >= 3) {
                        // Allow automatic rediscovery on next scan if vehicle/ECU changed
                        cachedTcuConfig = null
                        cachedTcuConsecutiveMisses = 0
                    }
                }
            }

            if (foundGearTemp == null && cachedTcuConfig == null) {
                outer@ for (target in HAVAL_TCU_CAN_TARGETS) {
                    transport.sendCommand("ATSH ${target.header}", 500L)
                    transport.sendCommand("ATCRA ${target.rxFilter}", 500L)
                    for (pid in GEARBOX_TEMP_CANDIDATE_PIDS) {
                        val raw = transport.sendCommand(pid, 750L) ?: continue
                        val parsed = parseGearboxTempCFromRaw(raw)
                        if (parsed != null) {
                            foundGearTemp = parsed
                            cachedTcuConfig = CachedTcuConfig(
                                header = target.header,
                                rxFilter = target.rxFilter,
                                pid = pid
                            )
                            cachedTcuConsecutiveMisses = 0
                            onTcuConfigDiscovered(target.header, target.rxFilter, pid)
                            break@outer
                        }
                    }
                }
            }

            if (foundGearTemp != null) {
                _snapshot.update { it.copy(gearboxTempC = foundGearTemp, lastDataMillis = System.currentTimeMillis()) }
            }

            // Reset RX filter before querying BCM / TPMS modules
            transport.sendCommand("ATCRA", 500L)

            // 2. Query BCM / TPMS module on GWM CAN 750 / 726
            var foundTpms: TpmsQuadReading? = null
            val tpmsHeaders = listOf("750", "726")
            val tpmsPids = listOf("22C001", "224001")
            for (hdr in tpmsHeaders) {
                transport.sendCommand("ATSH $hdr", 500L)
                for (pid in tpmsPids) {
                    val raw = transport.sendCommand(pid, 800L) ?: continue
                    val parsed = parseTpmsQuadFrame(parseElmHexBytes(raw))
                    if (parsed != null) {
                        foundTpms = parsed
                        break
                    }
                }
                if (foundTpms != null) break
            }
            if (foundTpms != null) {
                _snapshot.update { it.copy(tpmsReading = foundTpms) }
            }

            // 3. Optional experimental BCM headlights & turn-signal discovery (only when enabled)
            if (bcmTurnSignalSyncEnabled && cachedBcmConfig == null) {
                bcmOuter@ for (target in HAVAL_BCM_CAN_TARGETS) {
                    transport.sendCommand("ATSH ${target.header}", 450L)
                    transport.sendCommand("ATCRA ${target.rxFilter}", 450L)
                    for (pid in BCM_LIGHTING_CANDIDATE_PIDS) {
                        val raw = transport.sendCommand(pid, 550L) ?: continue
                        val parsed = parseBcmLightingFromRaw(raw)
                        if (parsed != null) {
                            cachedBcmConfig = CachedTcuConfig(
                                header = target.header,
                                rxFilter = target.rxFilter,
                                pid = pid
                            )
                            cachedBcmConsecutiveMisses = 0
                            _snapshot.update {
                                it.copy(
                                    obdHeadlightsOn = parsed.headlightsOn,
                                    obdTurnSignal = parsed.turnSignal,
                                    lastDataMillis = System.currentTimeMillis()
                                )
                            }
                            break@bcmOuter
                        }
                    }
                }
            }
        } finally {
            // Always restore RX filter and standard broadcast ECU header before fast-track OBD polling
            resetCanFilterAndHeaderSafely(transport)
        }
    }

    private suspend fun pollBcmLightingCachedOnce(transport: ObdTransport) {
        val cfg = cachedBcmConfig?.takeIf { it.isValid } ?: return
        try {
            transport.sendCommand("ATSH ${cfg.header}", 400L)
            transport.sendCommand("ATCRA ${cfg.rxFilter}", 400L)
            val raw = transport.sendCommand(cfg.pid, 500L).orEmpty()
            val parsed = parseBcmLightingFromRaw(raw)
            if (parsed != null) {
                cachedBcmConsecutiveMisses = 0
                _snapshot.update {
                    it.copy(
                        obdHeadlightsOn = parsed.headlightsOn,
                        obdTurnSignal = parsed.turnSignal,
                        lastDataMillis = System.currentTimeMillis()
                    )
                }
            } else {
                cachedBcmConsecutiveMisses++
                if (cachedBcmConsecutiveMisses >= 4) {
                    cachedBcmConfig = null
                    cachedBcmConsecutiveMisses = 0
                    _snapshot.update { it.copy(obdHeadlightsOn = null, obdTurnSignal = null) }
                }
            }
        } finally {
            resetCanFilterAndHeaderSafely(transport)
        }
    }

    /**
     * On-demand Gearbox / ATF temperature diagnostic scanner invoked by the user from Obd2StatusCard.
     * Tests all CAN TX/RX pairs (7E1->7E9, 7E2->7EA, 7E0->7E8) across all candidate PIDs, caches
     * the discovered pair immediately on success, or returns the closest raw hex reply for calibration.
     */
    suspend fun diagnoseGearboxTempSensor(): GearboxDiagnosticUiState = withContext(Dispatchers.IO) {
        val transport = activeTransport
        if (transport == null || !_snapshot.value.isConnected) {
            return@withContext GearboxDiagnosticUiState.Error(
                "قطعة OBD2 غير متصلة حالياً — قم بالاتصال بكمبيوتر السيارة أولاً ثم اضغط فحص حرارة القير."
            )
        }

        var closestHeader: String? = null
        var closestRxFilter: String? = null
        var closestPid: String? = null
        var closestRawHex: String? = null
        var closestScore = -1

        try {
            transportMutex.withLock {
                try {
                    for (target in HAVAL_TCU_CAN_TARGETS) {
                        transport.sendCommand("ATSH ${target.header}", 550L)
                        transport.sendCommand("ATCRA ${target.rxFilter}", 550L)
                        for (pid in GEARBOX_TEMP_CANDIDATE_PIDS) {
                            val raw = transport.sendCommand(pid, 900L).orEmpty()
                            val cleanRaw = sanitizeObdRawHexResponse(raw)
                            val parsed = parseGearboxTempCFromRaw(raw)
                            if (parsed != null) {
                                cachedTcuConfig = CachedTcuConfig(
                                    header = target.header,
                                    rxFilter = target.rxFilter,
                                    pid = pid
                                )
                                cachedTcuConsecutiveMisses = 0
                                onTcuConfigDiscovered(target.header, target.rxFilter, pid)
                                _snapshot.update {
                                    it.copy(gearboxTempC = parsed, lastDataMillis = System.currentTimeMillis())
                                }
                                return@withLock GearboxDiagnosticUiState.Found(
                                    tempC = parsed,
                                    header = target.header,
                                    rxFilter = target.rxFilter,
                                    pid = pid,
                                    rawHex = cleanRaw.ifBlank { raw.trim() }
                                )
                            }

                            if (cleanRaw.isNotBlank()) {
                                val bytes = parseElmHexBytes(cleanRaw)
                                val score = when {
                                    bytes.contains(0x62) || bytes.contains(0x41) -> 3
                                    bytes.isNotEmpty() && !isNegativeUdsResponse(bytes) -> 2
                                    bytes.isNotEmpty() -> 1
                                    else -> 0
                                }
                                if (score > closestScore) {
                                    closestScore = score
                                    closestHeader = target.header
                                    closestRxFilter = target.rxFilter
                                    closestPid = pid
                                    closestRawHex = cleanRaw.take(120)
                                }
                            }
                        }
                    }

                    GearboxDiagnosticUiState.NotFound(
                        closestHeader = closestHeader,
                        closestRxFilter = closestRxFilter,
                        closestPid = closestPid,
                        closestRawHex = closestRawHex,
                        messageAr = if (closestRawHex != null) {
                            "لم تُطابق الاستجابة معادلة الحرارة القياسية — يظهر أدناه الرد الخام (Raw Hex) لضبط معادلة هذا الموديل بدقة."
                        } else {
                            "لم ترد وحدة القير على أكواد الفحص الحالية — تأكد أن المحرك يعمل وأن القطعة تدعم CAN UDS (مثل vLinker أو ELM327 v1.5 أصلي)."
                        }
                    )
                } finally {
                    resetCanFilterAndHeaderSafely(transport)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            GearboxDiagnosticUiState.Error("تعذر إكمال فحص حساس حرارة القير — تأكد من استقرار اتصال قطعة OBD2.")
        }
    }

    /**
     * On-demand BCM lighting & turn-signal diagnostic scanner for GWM/Haval (740->748, 726->72E).
     * Captures Raw Hex replies so bit positions for headlights and turn indicators can be matched accurately.
     */
    suspend fun diagnoseBcmLightingAndSignals(): BcmDiagnosticUiState = withContext(Dispatchers.IO) {
        val transport = activeTransport
        if (transport == null || !_snapshot.value.isConnected) {
            return@withContext BcmDiagnosticUiState.Error(
                "قطعة OBD2 غير متصلة حالياً — قم بالاتصال بكمبيوتر السيارة أولاً ثم اضغط فحص أنوار وإشارات BCM."
            )
        }

        val capturedEntries = mutableListOf<BcmDiagnosticProbeEntry>()
        try {
            transportMutex.withLock {
                try {
                    for (target in HAVAL_BCM_CAN_TARGETS) {
                        transport.sendCommand("ATSH ${target.header}", 550L)
                        transport.sendCommand("ATCRA ${target.rxFilter}", 550L)
                        for (pid in BCM_LIGHTING_CANDIDATE_PIDS) {
                            val raw = transport.sendCommand(pid, 750L).orEmpty()
                            val cleanRaw = sanitizeObdRawHexResponse(raw)
                            if (cleanRaw.isBlank()) continue
                            val parsed = parseBcmLightingFromRaw(raw)
                            if (parsed != null && cachedBcmConfig == null) {
                                cachedBcmConfig = CachedTcuConfig(
                                    header = target.header,
                                    rxFilter = target.rxFilter,
                                    pid = pid
                                )
                                cachedBcmConsecutiveMisses = 0
                                if (bcmTurnSignalSyncEnabled) {
                                    _snapshot.update {
                                        it.copy(
                                            obdHeadlightsOn = parsed.headlightsOn,
                                            obdTurnSignal = parsed.turnSignal,
                                            lastDataMillis = System.currentTimeMillis()
                                        )
                                    }
                                }
                            }
                            capturedEntries += BcmDiagnosticProbeEntry(
                                header = target.header,
                                rxFilter = target.rxFilter,
                                pid = pid,
                                rawHex = cleanRaw.take(120),
                                parsedHeadlightsOn = parsed?.headlightsOn,
                                parsedTurnSignal = parsed?.turnSignal
                            )
                        }
                    }
                } finally {
                    resetCanFilterAndHeaderSafely(transport)
                }
            }

            if (capturedEntries.isEmpty()) {
                BcmDiagnosticUiState.Completed(
                    entries = emptyList(),
                    summaryAr = "لم ترد وحدة الهيكل BCM (740→748 أو 726→72E) على الأكواد الحالية — شغّل الأنوار أو الإشارة أثناء الفحص وتأكد من دعم القطعة لـ CAN UDS."
                )
            } else {
                val positiveCount = capturedEntries.count { it.parsedHeadlightsOn != null || it.parsedTurnSignal != null }
                val summary = if (positiveCount > 0) {
                    "تم التقاط ${capturedEntries.size} ردود من وحدة BCM ($positiveCount رد قابل للقراءة) — يظهر الرد الخام Raw Hex أدناه لمطابقة البتّات بدقة."
                } else {
                    "تم التقاط ${capturedEntries.size} ردود خام من BCM — يمكنك مقارنة Raw Hex مع تشغيل/إطفاء الأنوار والإشارات لمطابقة البتّات."
                }
                BcmDiagnosticUiState.Completed(
                    entries = capturedEntries.take(8),
                    summaryAr = summary
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            BcmDiagnosticUiState.Error("تعذر إكمال فحص وحدة الهيكل BCM — تأكد من استقرار اتصال قطعة OBD2.")
        }
    }

    /**
     * Reads stored (Mode 03) and pending (Mode 07) OBD-II Diagnostic Trouble Codes over the active transport.
     */
    suspend fun scanDiagnosticTroubleCodes(): Result<Pair<List<ObdDtcEntry>, List<ObdDtcEntry>>> =
        withContext(Dispatchers.IO) {
            val transport = activeTransport
            if (transport == null || !_snapshot.value.isConnected) {
                return@withContext Result.failure(
                    IllegalStateException("قطعة OBD2 غير متصلة حالياً — قم بالاتصال بالسيارة أو استخدم البحث اليدوي بالكود.")
                )
            }
            try {
                val (rawStored, rawPending) = transportMutex.withLock {
                    transport.sendCommand("ATSH 7DF", 600L)
                    val mode03 = transport.sendCommand("03", 3200L).orEmpty()
                    val mode07 = transport.sendCommand("07", 2800L).orEmpty()
                    mode03 to mode07
                }
                val upper03 = rawStored.uppercase(Locale.US)
                if (upper03.contains("UNABLE TO CONNECT") || upper03.contains("CAN ERROR") || upper03.contains("BUS INIT")) {
                    return@withContext Result.failure(
                        IllegalStateException("تعذر قراءة كمبيوتر السيارة — تأكد أن السويتش في وضع التشغيل (ON).")
                    )
                }
                val storedCodes = ObdDtcCatalog.parseElm327DtcResponse(rawStored, isPending = false)
                    .map { ObdDtcCatalog.lookup(it, isPending = false) }
                val storedSet = storedCodes.map { it.code }.toSet()
                val pendingCodes = ObdDtcCatalog.parseElm327DtcResponse(rawPending, isPending = true)
                    .filterNot { it in storedSet }
                    .map { ObdDtcCatalog.lookup(it, isPending = true) }
                Result.success(storedCodes to pendingCodes)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Result.failure(
                    IllegalStateException("حدث خطأ أثناء قراءة أكواد الأعطال من قطعة OBD2. حاول مجدداً.")
                )
            }
        }

    /**
     * Sends OBD-II Mode 04 to clear stored DTCs and turn off the MIL (Check Engine Light).
     */
    suspend fun clearDiagnosticTroubleCodes(): Result<Unit> = withContext(Dispatchers.IO) {
        val transport = activeTransport
        if (transport == null || !_snapshot.value.isConnected) {
            return@withContext Result.failure(
                IllegalStateException("قطعة OBD2 غير متصلة حالياً — تعذر مسح الأعطال.")
            )
        }
        try {
            val rawResponse = transportMutex.withLock {
                transport.sendCommand("ATSH 7DF", 600L)
                transport.sendCommand("04", 3500L).orEmpty()
            }
            val clean = rawResponse.uppercase(Locale.US)
            if (clean.contains("UNABLE TO CONNECT") || clean.contains("ERROR") || clean.contains("?")) {
                return@withContext Result.failure(
                    IllegalStateException("رفض كمبيوتر السيارة أمر المسح — تأكد من توقف السيارة والسويتش على ON.")
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(IllegalStateException("تعذر تنفيذ أمر مسح الأعطال عبر OBD2."))
        }
    }

    fun disconnect(userInitiated: Boolean = true) {
        connectionJob?.cancel()
        connectionJob = null
        bleScanJob?.cancel()
        bleScanJob = null
        activeTransport?.close()
        activeTransport = null
        _snapshot.update {
            it.copy(
                status = ObdConnectionStatus.DISCONNECTED,
                speedKmh = null,
                rpm = null,
                engineTempC = null,
                gearboxTempC = null,
                tpmsReading = null,
                obdHeadlightsOn = null,
                obdTurnSignal = null,
                lastErrorAr = if (userInitiated) null else it.lastErrorAr
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceName(device: BluetoothDevice): String? {
        return try {
            if (hasBluetoothPermissions()) device.name else null
        } catch (_: Exception) {
            null
        }
    }

    fun release() {
        autoMonitorJob?.cancel()
        autoMonitorJob = null
        disconnect(userInitiated = false)
        if (receiverRegistered) {
            try {
                context.unregisterReceiver(bluetoothReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
    }
}
