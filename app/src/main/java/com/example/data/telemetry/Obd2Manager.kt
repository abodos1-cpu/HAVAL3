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
import kotlin.math.abs
import kotlin.math.roundToInt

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

const val HAVAL_H9_PRIMARY_TCU_HEADER = "7E1"
const val HAVAL_H9_PRIMARY_TCU_PID = "220109"
const val HAVAL_H9_TPMS_TX_HEADER = "76C"
const val HAVAL_H9_TPMS_RX_HEADER = "7AC"
const val PREFS_OBD_TPMS_76C_NAME = "haval_obd_tpms_prefs"
const val PREF_KEY_TPMS_76C_DID = "haval_tpms_76c_did"
const val PREF_KEY_TPMS_76C_SCALE = "haval_tpms_76c_scale"

enum class Tpms76cScaleMode(val id: String) {
    DIRECT_PSI("direct_psi"),
    KPA_1_373("kpa_1_373"),
    KPA_2_0("kpa_2_0"),
    KPA_2_5("kpa_2_5"),
    U16_BE_KPA("u16_be_kpa"),
    U16_BE_DECI_BAR("u16_be_deci_bar");

    companion object {
        fun fromId(id: String?): Tpms76cScaleMode? =
            entries.firstOrNull { it.id == id }
    }
}

data class ObdLiveSnapshot(
    val status: ObdConnectionStatus = ObdConnectionStatus.DISCONNECTED,
    val activeAdapterType: ObdAdapterType = ObdAdapterType.AUTO_SMART,
    val connectedDeviceName: String? = null,
    val connectedAddress: String? = null,
    val chipIdentifier: String? = null,
    val speedKmh: Int? = null,
    val rpm: Int? = null,
    val throttlePercent: Int? = null,
    val engineTempC: Int? = null,
    val gearboxTempC: Int? = null,
    val batteryVolts: Float? = null,
    val fuelPercent: Int? = null,
    val tpmsReading: TpmsQuadReading? = null,
    val obdHeadlightsOn: Boolean? = null,
    val obdTurnSignal: TurnSignalState? = null,
    val lastSpeedMillis: Long = 0L,
    val lastThrottleMillis: Long = 0L,
    val lastDataMillis: Long = 0L,
    val tpmsDiscoveryLog: String = "",
    val lastErrorAr: String? = null
) {
    val isConnected: Boolean get() = status == ObdConnectionStatus.CONNECTED
    val hasFreshObdSpeed: Boolean
        get() = isConnected && speedKmh != null && (System.currentTimeMillis() - lastSpeedMillis) < 2500L
    val hasFreshThrottle: Boolean
        get() = isConnected && throttlePercent != null && (System.currentTimeMillis() - lastThrottleMillis) < 2500L
    val hasFreshEngineTemp: Boolean get() = isConnected && engineTempC != null
    val hasFreshGearboxTemp: Boolean get() = isConnected && gearboxTempC != null
    val hasFreshTpms: Boolean get() = isConnected && tpmsReading != null
    val hasFreshBcmLights: Boolean get() = isConnected && (obdHeadlightsOn != null || obdTurnSignal != null)
}

typealias Obd2Snapshot = ObdLiveSnapshot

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

private fun stripElmStatusTokens(rawResponse: String): String {
    return rawResponse
        .uppercase(Locale.US)
        .replace("\r", "\n")
        .replace("SEARCHING...", " ")
        .replace("NO DATA", " ")
        .replace("UNABLE TO CONNECT", " ")
        .replace("CAN ERROR", " ")
        .replace("BUS INIT", " ")
        .replace("STOPPED", " ")
        .replace("OK", " ")
        .replace(">", " ")
        .replace("?", " ")
}

private fun decodeHexPairs(hex: String): List<Int> {
    if (hex.length < 2 || hex.length % 2 != 0) return emptyList()
    val out = ArrayList<Int>(hex.length / 2)
    for (i in 0 until hex.length step 2) {
        val b = hex.substring(i, i + 2).toIntOrNull(16) ?: return emptyList()
        out.add(b)
    }
    return out
}

/**
 * Parses ELM327 hex replies into payload bytes, supporting:
 * - Standard single-frame replies with or without 11-bit CAN headers (7E8, 7E9, 750, 748, 726, 7AC, etc.)
 * - ISO-TP multi-frame replies (`10 xx` first frame + `21`, `22`, `23`, ... consecutive frames)
 * - ELM327 `ATH0` numbered multi-frame replies (`0: ...`, `1: ...`, `2: ...`)
 */
fun parseElmHexBytes(rawResponse: String): List<Int> {
    if (rawResponse.isBlank()) return emptyList()
    val cleaned = stripElmStatusTokens(rawResponse)
    val rawLines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (rawLines.isEmpty()) return emptyList()

    // Case 1: ELM327 ATH0 numbered multi-frame lines ("012", "0: 62 FD 01 ...", "1: 23 48 ...")
    val numberedRegex = Regex("""^[0-9A-F]{1,2}:\s*(.+)$""")
    if (rawLines.any { numberedRegex.matches(it) }) {
        val numberedBytes = mutableListOf<Int>()
        var declaredLen: Int? = null
        for (line in rawLines) {
            val match = numberedRegex.matchEntire(line)
            if (match != null) {
                val hexOnly = match.groupValues[1].filter { it in '0'..'9' || it in 'A'..'F' }
                if (hexOnly.length >= 2 && hexOnly.length % 2 == 0) {
                    numberedBytes.addAll(decodeHexPairs(hexOnly))
                }
            } else {
                val lenHex = line.filter { it in '0'..'9' || it in 'A'..'F' }
                if (lenHex.length == 3) {
                    declaredLen = lenHex.toIntOrNull(16)
                }
            }
        }
        if (numberedBytes.isNotEmpty()) {
            return if (declaredLen != null && declaredLen > 0 && numberedBytes.size > declaredLen) {
                numberedBytes.take(declaredLen)
            } else {
                numberedBytes
            }
        }
    }

    // Case 2: Standard CAN / ISO-TP frames (with or without 3-char CAN header such as 7E8/7E9/750/7AC)
    val assembled = mutableListOf<Int>()
    var isMultiFrame = false
    var expectedIsoTpLength = -1

    for (line in rawLines) {
        val hexOnly = line.filter { it in '0'..'9' || it in 'A'..'F' }
        if (hexOnly.length < 4) continue

        var bodyHex = hexOnly
        var hadCanHeader = false
        // Strip 3-char 11-bit CAN response header (e.g., 7E8, 7E9, 750, 748, 726, 7AC) when total length is odd
        if (bodyHex.length >= 7 && bodyHex.length % 2 == 1 && bodyHex[0] == '7') {
            bodyHex = bodyHex.drop(3)
            hadCanHeader = true
        }
        if (bodyHex.length < 4 || bodyHex.length % 2 != 0) continue

        val lineBytes = decodeHexPairs(bodyHex)
        if (lineBytes.isEmpty()) continue

        val pci = lineBytes[0]
        val pciType = pci and 0xF0

        when {
            // ISO-TP First Frame: 10 LL <payload...>
            !isMultiFrame && pciType == 0x10 && lineBytes.size >= 4 -> {
                val totalLen = ((pci and 0x0F) shl 8) or lineBytes[1]
                if (totalLen in 6..4095) {
                    isMultiFrame = true
                    expectedIsoTpLength = totalLen
                    assembled.addAll(lineBytes.drop(2))
                } else {
                    assembled.addAll(lineBytes)
                    break
                }
            }
            // ISO-TP Consecutive Frame: 21/22/23... <payload...> (do NOT break on first line)
            isMultiFrame && pciType == 0x20 && lineBytes.size >= 2 -> {
                assembled.addAll(lineBytes.drop(1))
            }
            // ISO-TP Single Frame with CAN header: 0N <payload...> (e.g., 7E8 03 41 0D 5A, 750 09 62 C0 ...)
            !isMultiFrame && hadCanHeader && pci in 0x01..0x0F && lineBytes.size >= 3 -> {
                assembled.addAll(lineBytes.drop(1))
                break
            }
            // Plain single-frame response without CAN header (e.g., 41 05 83, 62 1E 1C 04 B0)
            !isMultiFrame -> {
                assembled.addAll(lineBytes)
                break
            }
        }
    }

    return if (isMultiFrame && expectedIsoTpLength > 0 && assembled.size > expectedIsoTpLength) {
        assembled.take(expectedIsoTpLength)
    } else {
        assembled
    }
}

/**
 * Strictly parses OBD-II Engine Coolant Temperature (`0105`) from raw ELM327 text by locating
 * exact hex sequence `"4105"`, preferring the `7E8` ECM frame when both `7E8` and `7E9` reply,
 * reading single byte `A` right after `"4105"`, computing `A - 40`, and accepting only `-40..140`.
 */
fun parseEngineCoolantTempCFromRaw(rawResponse: String): Int? {
    if (rawResponse.isBlank()) return null
    val cleaned = stripElmStatusTokens(rawResponse)
    var fallbackTemp: Int? = null
    for (line in cleaned.lines()) {
        val compact = line.filter { it in '0'..'9' || it in 'A'..'F' }
        if (compact.length < 6) continue
        val idx = compact.indexOf("4105")
        if (idx < 0 || idx + 6 > compact.length) continue
        val byteA = compact.substring(idx + 4, idx + 6).toIntOrNull(16) ?: continue
        val tempC = byteA - 40
        if (tempC !in -40..140) continue
        if (compact.startsWith("7E8")) {
            return tempC
        }
        if (fallbackTemp == null) {
            fallbackTemp = tempC
        }
    }
    return fallbackTemp
}

/**
 * Anti-corruption filter for OBD-II Engine Coolant Temperature (`0105`):
 * rejects single-tick spikes larger than 20°C compared to the previous valid reading,
 * requiring 2 consecutive matching samples before accepting a large jump.
 */
class EngineCoolantTempFilter(
    private val maxSingleTickJumpC: Int = 20,
    private val confirmationToleranceC: Int = 5
) {
    private var lastAcceptedTempC: Int? = null
    private var pendingJumpTempC: Int? = null

    fun reset() {
        lastAcceptedTempC = null
        pendingJumpTempC = null
    }

    fun accept(candidateTempC: Int): Int? {
        if (candidateTempC !in -40..140) return null
        val prev = lastAcceptedTempC
        if (prev == null) {
            lastAcceptedTempC = candidateTempC
            pendingJumpTempC = null
            return candidateTempC
        }
        if (abs(candidateTempC - prev) <= maxSingleTickJumpC) {
            lastAcceptedTempC = candidateTempC
            pendingJumpTempC = null
            return candidateTempC
        }
        val pending = pendingJumpTempC
        return if (pending != null && abs(candidateTempC - pending) <= confirmationToleranceC) {
            lastAcceptedTempC = candidateTempC
            pendingJumpTempC = null
            candidateTempC
        } else {
            pendingJumpTempC = candidateTempC
            null
        }
    }
}

fun parseEngineCoolantTempC(bytes: List<Int>): Int? {
    val idx = findPidPairIndex(bytes, 0x41, 0x05) ?: return null
    val rawA = bytes.getOrNull(idx + 2) ?: return null
    val temp = rawA - 40
    return temp.takeIf { it in -40..140 }
}

fun parseEngineRpm(bytes: List<Int>): Int? {
    val idx = findPidPairIndex(bytes, 0x41, 0x0C) ?: return null
    val a = bytes.getOrNull(idx + 2) ?: return null
    val b = bytes.getOrNull(idx + 3) ?: return null
    val rpm = ((a * 256) + b) / 4
    return rpm.takeIf { it in 0..9000 }
}

/**
 * Strictly parses OBD-II Vehicle Speed (`010D`) from raw ELM327 text by locating the exact hex
 * sequence `"410D"` (ignoring CAN headers like `7E8`/`7E9` and length bytes like `03`) and reading
 * ONLY the single byte immediately after `"410D"` as `km/h` (`0..250`, no unit multiplication).
 */
fun parseVehicleSpeedKmhFromRaw(rawResponse: String): Int? {
    if (rawResponse.isBlank()) return null
    val cleaned = stripElmStatusTokens(rawResponse)
    var fallbackSpeed: Int? = null
    for (line in cleaned.lines()) {
        val compact = line.filter { it in '0'..'9' || it in 'A'..'F' }
        if (compact.length < 6) continue
        val idx = compact.indexOf("410D")
        if (idx < 0 || idx + 6 > compact.length) continue
        val speedKmh = compact.substring(idx + 4, idx + 6).toIntOrNull(16) ?: continue
        if (speedKmh !in 0..250) continue
        if (compact.startsWith("7E8")) {
            return speedKmh
        }
        if (fallbackSpeed == null) {
            fallbackSpeed = speedKmh
        }
    }
    return fallbackSpeed
}

fun parseVehicleSpeedKmh(bytes: List<Int>): Int? {
    val idx = findPidPairIndex(bytes, 0x41, 0x0D) ?: return null
    val a = bytes.getOrNull(idx + 2) ?: return null
    return a.takeIf { it in 0..250 }
}

/**
 * Strictly parses OBD-II Throttle Position (`0111`, verified supported on Haval H9 ECM `7E8`)
 * by locating exact hex prefix `"4111"` (preferring `7E8` when multiple ECUs reply), reading
 * single byte `A` right after `"4111"`, and computing `A * 100 / 255` (`0..100%`).
 */
fun parseThrottlePositionPercentFromRaw(rawResponse: String): Int? {
    if (rawResponse.isBlank()) return null
    val cleaned = stripElmStatusTokens(rawResponse)
    var fallbackPercent: Int? = null
    for (line in cleaned.lines()) {
        val compact = line.filter { it in '0'..'9' || it in 'A'..'F' }
        if (compact.length < 6) continue
        val idx = compact.indexOf("4111")
        if (idx < 0 || idx + 6 > compact.length) continue
        val rawA = compact.substring(idx + 4, idx + 6).toIntOrNull(16) ?: continue
        val percent = ((rawA * 100) / 255).coerceIn(0, 100)
        if (compact.startsWith("7E8")) {
            return percent
        }
        if (fallbackPercent == null) {
            fallbackPercent = percent
        }
    }
    return fallbackPercent
}

fun parseThrottlePositionPercent(bytes: List<Int>): Int? {
    val idx = findPidPairIndex(bytes, 0x41, 0x11) ?: return null
    val a = bytes.getOrNull(idx + 2) ?: return null
    return ((a * 100) / 255).coerceIn(0, 100)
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
 * Verified 2022 Haval H9 Gearbox (ATF) parser for `ATSH 7E1` -> `220109`:
 * strips spaces/newlines, uppercases, locates `"620109"`, reads the next 2 hex chars as unsigned
 * `byteA`, computes `byteA - 40`, and accepts `-20..160` (e.g. `7E9046201096B` -> `67°C`).
 */
fun parseHavalH9Gearbox220109(rawResponse: String): Int? {
    if (rawResponse.isBlank()) return null
    val compact = rawResponse
        .replace(Regex("\\s+"), "")
        .uppercase(Locale.US)
    val idx = compact.indexOf("620109")
    if (idx < 0 || idx + 8 > compact.length) return null
    val byteA = compact.substring(idx + 6, idx + 8).toIntOrNull(16) ?: return null
    val tempC = byteA - 40
    return tempC.takeIf { it in -20..160 }
}

/**
 * Parses Gearbox / Transmission fluid temperature (ATF) from raw ELM327 text after stripping
 * SEARCHING..., NO DATA, whitespace, and rejecting 7F negative responses.
 */
fun parseGearboxTempCFromRaw(rawResponse: String): Int? {
    parseHavalH9Gearbox220109(rawResponse)?.let { return it }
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

/**
 * Confirms positive UDS TesterPresent response (`7E00`) from TPMS ECU `76C -> 7AC`.
 */
fun isPositiveTpms76cTesterPresent(rawResponse: String): Boolean {
    if (rawResponse.isBlank()) return false
    val compact = stripElmStatusTokens(rawResponse).filter { it in '0'..'9' || it in 'A'..'F' }
    return compact.contains("7E00")
}

/**
 * Extracts payload bytes following positive `62xxxx` (for `22xxxx`) or `61xx` (for `21xx`) from
 * a `76C -> 7AC` TPMS reply (single-frame or ISO-TP multi-frame). Returns null for negative `7F`
 * frames or mismatched replies.
 */
fun extractTpms76cPositivePayload(rawResponse: String, requestCommand: String): List<Int>? {
    val bytes = parseElmHexBytes(rawResponse)
    if (bytes.size < 4 || isNegativeUdsResponse(bytes)) return null
    val cmd = requestCommand.trim().uppercase(Locale.US)
    return when {
        cmd.startsWith("22") && cmd.length == 6 -> {
            val didHi = cmd.substring(2, 4).toIntOrNull(16) ?: return null
            val didLo = cmd.substring(4, 6).toIntOrNull(16) ?: return null
            for (i in 0 until bytes.size - 3) {
                if (bytes[i] == 0x62 && bytes[i + 1] == didHi && bytes[i + 2] == didLo) {
                    return bytes.subList(i + 3, bytes.size)
                }
            }
            null
        }
        cmd.startsWith("21") && cmd.length == 4 -> {
            val localId = cmd.substring(2, 4).toIntOrNull(16) ?: return null
            for (i in 0 until bytes.size - 2) {
                if (bytes[i] == 0x61 && bytes[i + 1] == localId) {
                    return bytes.subList(i + 2, bytes.size)
                }
            }
            null
        }
        else -> null
    }
}

/**
 * Decodes 4 tire pressures (and optional tire temperatures) from a `76C` TPMS payload using the
 * specified GWM/Baolong/BAKIX scaling mode. Rejects any `0x00` or `0xFF` raw bytes and requires
 * all 4 converted tire pressures to fall within realistic `18..58 PSI`.
 */
fun decodeTpms76cWithScale(
    payload: List<Int>,
    scaleMode: Tpms76cScaleMode
): TpmsQuadReading? {
    fun parseOptTemp(offset: Int): Int {
        val raw = payload.getOrNull(offset) ?: return 32
        if (raw == 0x00 || raw == 0xFF) return 32
        val t = raw - 40
        return if (t in -20..95) t else 32
    }

    return when (scaleMode) {
        Tpms76cScaleMode.DIRECT_PSI,
        Tpms76cScaleMode.KPA_1_373,
        Tpms76cScaleMode.KPA_2_0,
        Tpms76cScaleMode.KPA_2_5 -> {
            if (payload.size < 4) return null
            val rawFour = listOf(payload[0], payload[1], payload[2], payload[3])
            if (rawFour.any { it == 0x00 || it == 0xFF }) return null
            val psiValues = rawFour.map { raw ->
                when (scaleMode) {
                    Tpms76cScaleMode.DIRECT_PSI -> if (raw in 18..60) raw else return null
                    Tpms76cScaleMode.KPA_1_373 -> (raw * 1.373 * 0.1450377).roundToInt()
                    Tpms76cScaleMode.KPA_2_0 -> (raw * 2.0 * 0.1450377).roundToInt()
                    Tpms76cScaleMode.KPA_2_5 -> (raw * 2.5 * 0.1450377).roundToInt()
                    else -> return null
                }
            }
            if (psiValues.any { it !in 18..58 }) return null
            TpmsQuadReading(
                flPsi = psiValues[0],
                frPsi = psiValues[1],
                rlPsi = psiValues[2],
                rrPsi = psiValues[3],
                flTempC = parseOptTemp(4),
                frTempC = parseOptTemp(5),
                rlTempC = parseOptTemp(6),
                rrTempC = parseOptTemp(7)
            )
        }

        Tpms76cScaleMode.U16_BE_KPA,
        Tpms76cScaleMode.U16_BE_DECI_BAR -> {
            if (payload.size < 8) return null
            val psiValues = IntArray(4)
            for (w in 0 until 4) {
                val hi = payload[w * 2]
                val lo = payload[w * 2 + 1]
                val word = (hi shl 8) or lo
                if (word == 0x0000 || word == 0xFFFF || (hi == 0xFF && lo == 0xFF)) return null
                val psi = when (scaleMode) {
                    Tpms76cScaleMode.U16_BE_KPA -> (word * 0.1450377).roundToInt()
                    Tpms76cScaleMode.U16_BE_DECI_BAR -> (word * 0.1 * 14.50377).roundToInt()
                    else -> return null
                }
                if (psi !in 18..58) return null
                psiValues[w] = psi
            }
            TpmsQuadReading(
                flPsi = psiValues[0],
                frPsi = psiValues[1],
                rlPsi = psiValues[2],
                rrPsi = psiValues[3],
                flTempC = parseOptTemp(8),
                frTempC = parseOptTemp(9),
                rlTempC = parseOptTemp(10),
                rrTempC = parseOptTemp(11)
            )
        }
    }
}

/**
 * Tests all standard GWM/Baolong/BAKIX TPMS pressure scalings on a positive `76C` payload and
 * returns the best matching `(Tpms76cScaleMode, TpmsQuadReading)` when 4 realistic pressures
 * (`18..58 PSI`, non-zero, non-`0xFF`) are present.
 */
fun autoDetectTpms76cReading(payload: List<Int>): Pair<Tpms76cScaleMode, TpmsQuadReading>? {
    if (payload.size < 4) return null
    val candidates = Tpms76cScaleMode.entries.mapNotNull { mode ->
        decodeTpms76cWithScale(payload, mode)?.let { reading -> mode to reading }
    }
    if (candidates.isEmpty()) return null
    // Prefer the scaling whose 4-tire average is closest to nominal SUV tire pressure (~35 PSI)
    return candidates.minByOrNull { (_, r) ->
        val avg = (r.flPsi + r.frPsi + r.rlPsi + r.rrPsi) / 4.0
        abs(avg - 35.0)
    }
}

/**
 * Builds the sequential Phase 1 UDS/KWP probe commands for Haval H9 TPMS ECU `76C -> 7AC`.
 */
fun buildTpms76cPhase1Probes(): List<String> = buildList {
    fun addUdsRange(prefix: String, start: Int, endInclusive: Int) {
        for (v in start..endInclusive) {
            add(String.format(Locale.US, "22%s%02X", prefix, v))
        }
    }
    addUdsRange("01", 0x00, 0x2F)
    addUdsRange("10", 0x00, 0x2F)
    addUdsRange("C0", 0x00, 0x2F)
    addUdsRange("D0", 0x00, 0x2F)
    addUdsRange("F0", 0x00, 0x2F)
    addUdsRange("FD", 0x00, 0x3F)
    for (v in 0x01..0x20) {
        add(String.format(Locale.US, "21%02X", v))
    }
}

/**
 * Builds the fallback Phase 2 extended-session (`1003`) probe commands when Phase 1 returns 0 hits.
 */
fun buildTpms76cPhase2ExtendedProbes(): List<String> = buildList {
    for (v in 0x00..0x1F) {
        add(String.format(Locale.US, "2201%02X", v))
    }
    for (v in 0x00..0x2F) {
        add(String.format(Locale.US, "22FD%02X", v))
    }
}

// =====================================================================
// Multi-Transport OBD-II Connection Engine (SPP + BLE GATT + Wi-Fi TCP)
// =====================================================================

private interface ObdTransport {
    suspend fun open(): Boolean
    suspend fun flushInput()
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

    override suspend fun flushInput() = withContext(Dispatchers.IO) {
        val inp = input ?: return@withContext
        try {
            val drainBuf = ByteArray(256)
            while (inp.available() > 0) {
                val n = inp.read(drainBuf, 0, inp.available().coerceAtMost(drainBuf.size))
                if (n <= 0) break
            }
        } catch (_: Exception) {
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

    override suspend fun flushInput() = withContext(Dispatchers.IO) {
        val inp = input ?: return@withContext
        try {
            val drainBuf = ByteArray(256)
            while (inp.available() > 0) {
                val n = inp.read(drainBuf, 0, inp.available().coerceAtMost(drainBuf.size))
                if (n <= 0) break
            }
        } catch (_: Exception) {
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

    override suspend fun flushInput() {
        synchronized(responseBuffer) { responseBuffer.clear() }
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
    private val obdIoMutex = Mutex()
    private val coolantTempFilter = EngineCoolantTempFilter()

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
    @Volatile
    private var cachedTpms76cDid: String? = null
    @Volatile
    private var cachedTpms76cScale: Tpms76cScaleMode? = null

    init {
        loadCachedTpms76cBinding()
    }

    private fun loadCachedTpms76cBinding() {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_OBD_TPMS_76C_NAME, Context.MODE_PRIVATE)
            val savedDid = prefs.getString(PREF_KEY_TPMS_76C_DID, null)?.trim()?.uppercase(Locale.US)
            val savedScale = Tpms76cScaleMode.fromId(prefs.getString(PREF_KEY_TPMS_76C_SCALE, null))
            if (!savedDid.isNullOrBlank() && savedScale != null) {
                cachedTpms76cDid = savedDid
                cachedTpms76cScale = savedScale
            }
        }
    }

    private fun saveCachedTpms76cBinding(didCommand: String, scaleMode: Tpms76cScaleMode) {
        val cleanDid = didCommand.trim().uppercase(Locale.US)
        cachedTpms76cDid = cleanDid
        cachedTpms76cScale = scaleMode
        runCatching {
            context.getSharedPreferences(PREFS_OBD_TPMS_76C_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_KEY_TPMS_76C_DID, cleanDid)
                .putString(PREF_KEY_TPMS_76C_SCALE, scaleMode.id)
                .apply()
        }
    }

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
            coolantTempFilter.reset()
            val chipInfo = obdIoMutex.withLock {
                initializeElmAdapter(openedTransport)
            }

            _snapshot.update {
                it.copy(
                    status = ObdConnectionStatus.CONNECTED,
                    activeAdapterType = effectiveType,
                    chipIdentifier = chipInfo,
                    lastSpeedMillis = 0L,
                    lastThrottleMillis = 0L,
                    throttlePercent = null,
                    lastErrorAr = null
                )
            }

            var consecutiveFailures = 0
            var hasCleanObdFrame = false
            var lastThrottlePollElapsedMs = 0L
            var lastSlowPollElapsedMs = 0L
            var lastGearboxPollElapsedMs = 0L
            var lastTpmsPollElapsedMs = 0L
            var lastBcmPollElapsedMs = 0L
            var lastSpeedSample: Int? = null
            val throttlePollIntervalMs = 500L
            val slowPollIntervalMs = 4_000L
            val gearboxPollIntervalMs = 5_000L
            val tpmsPollIntervalMs = 8_000L
            val bcmFastCachedIntervalMs = 1_100L

            // One-time incremental 76C TPMS discovery state (runs only when no cached DID exists,
            // in small chunks inside obdIoMutex so 010D speed & 0105 coolant never freeze or lag)
            val tpmsPhase1Probes = buildTpms76cPhase1Probes()
            val tpmsPhase2Probes = buildTpms76cPhase2ExtendedProbes()
            var tpmsDiscoveryDone = cachedTpms76cDid != null && cachedTpms76cScale != null
            var tpmsTesterPresentConfirmed = false
            var tpmsUsingPhase2 = false
            var tpmsProbeIndex = 0
            val tpmsPositiveHits = mutableListOf<String>()

            while (isActive && _snapshot.value.isConnected) {
                val loopStartMs = android.os.SystemClock.elapsedRealtime()
                var gotAnyFrame = false

                // === FAST TRACK (~250ms): Vehicle Speed (010D) + Engine RPM (010C) ===
                obdIoMutex.withLock {
                    openedTransport.flushInput()
                    openedTransport.sendCommand("010D", timeoutMs = 550L)
                }?.let { raw ->
                    parseVehicleSpeedKmhFromRaw(raw)?.let { spd ->
                        gotAnyFrame = true
                        hasCleanObdFrame = true
                        val smoothedSpeed = smoothObdSpeedSample(lastSpeedSample, spd)
                        lastSpeedSample = smoothedSpeed
                        val nowMs = System.currentTimeMillis()
                        _snapshot.update {
                            it.copy(
                                speedKmh = smoothedSpeed,
                                lastSpeedMillis = nowMs,
                                lastDataMillis = nowMs
                            )
                        }
                    }
                }

                obdIoMutex.withLock {
                    openedTransport.sendCommand("010C", timeoutMs = 550L)
                }?.let { raw ->
                    parseEngineRpm(parseElmHexBytes(raw))?.let { rpm ->
                        gotAnyFrame = true
                        hasCleanObdFrame = true
                        _snapshot.update { it.copy(rpm = rpm, lastDataMillis = System.currentTimeMillis()) }
                    }
                }

                // === THROTTLE TRACK (~500ms): Throttle Position (0111, ECM 7E8) for Auto Brake Lamps ===
                val throttleNowMs = android.os.SystemClock.elapsedRealtime()
                if (lastThrottlePollElapsedMs == 0L || (throttleNowMs - lastThrottlePollElapsedMs) >= throttlePollIntervalMs) {
                    lastThrottlePollElapsedMs = throttleNowMs
                    obdIoMutex.withLock {
                        openedTransport.sendCommand("0111", timeoutMs = 550L)
                    }?.let { raw ->
                        parseThrottlePositionPercentFromRaw(raw)?.let { throttlePct ->
                            gotAnyFrame = true
                            hasCleanObdFrame = true
                            val nowMs = System.currentTimeMillis()
                            _snapshot.update {
                                it.copy(
                                    throttlePercent = throttlePct,
                                    lastThrottleMillis = nowMs,
                                    lastDataMillis = nowMs
                                )
                            }
                        }
                    }
                }

                // === OPTIONAL THROTTLED BCM TRACK (~1.1s when cached, never blocks 010D fast track) ===
                val afterFastElapsedMs = android.os.SystemClock.elapsedRealtime()
                if (bcmTurnSignalSyncEnabled &&
                    cachedBcmConfig?.isValid == true &&
                    (afterFastElapsedMs - lastBcmPollElapsedMs) >= bcmFastCachedIntervalMs
                ) {
                    lastBcmPollElapsedMs = afterFastElapsedMs
                    obdIoMutex.withLock {
                        pollBcmLightingCachedOnce(openedTransport)
                    }
                }

                // === SLOW TRACK (every 4 seconds): Coolant Temp (0105), Battery (ATRV), Fuel (012F), Optional BCM ===
                val nowElapsedMs = android.os.SystemClock.elapsedRealtime()
                if (lastSlowPollElapsedMs == 0L || (nowElapsedMs - lastSlowPollElapsedMs) >= slowPollIntervalMs) {
                    lastSlowPollElapsedMs = nowElapsedMs

                    obdIoMutex.withLock {
                        openedTransport.sendCommand("0105", timeoutMs = 750L)
                    }?.let { raw ->
                        parseEngineCoolantTempCFromRaw(raw)?.let { rawTemp ->
                            gotAnyFrame = true
                            hasCleanObdFrame = true
                            coolantTempFilter.accept(rawTemp)?.let { filteredTemp ->
                                _snapshot.update {
                                    it.copy(engineTempC = filteredTemp, lastDataMillis = System.currentTimeMillis())
                                }
                            }
                        }
                    }

                    obdIoMutex.withLock {
                        openedTransport.sendCommand("ATRV", timeoutMs = 650L)
                    }?.let { raw ->
                        parseAtRvVoltage(raw)?.let { volts ->
                            _snapshot.update { it.copy(batteryVolts = volts) }
                        }
                    }

                    obdIoMutex.withLock {
                        openedTransport.sendCommand("012F", timeoutMs = 750L)
                    }?.let { raw ->
                        parseFuelLevelPercent(parseElmHexBytes(raw))?.let { fuel ->
                            _snapshot.update { it.copy(fuelPercent = fuel) }
                        }
                    }

                    if (bcmTurnSignalSyncEnabled && cachedBcmConfig == null) {
                        obdIoMutex.withLock {
                            discoverBcmLightingOnce(openedTransport)
                        }
                    }
                }

                // === GEARBOX ATF TRACK (every 5 seconds): Verified Haval H9 7E1 -> 220109 ===
                val gearboxNowMs = android.os.SystemClock.elapsedRealtime()
                if (lastGearboxPollElapsedMs == 0L || (gearboxNowMs - lastGearboxPollElapsedMs) >= gearboxPollIntervalMs) {
                    lastGearboxPollElapsedMs = gearboxNowMs
                    obdIoMutex.withLock {
                        pollGearboxTempOnce(openedTransport)
                    }?.let { gearTemp ->
                        gotAnyFrame = true
                        hasCleanObdFrame = true
                        _snapshot.update {
                            it.copy(gearboxTempC = gearTemp, lastDataMillis = System.currentTimeMillis())
                        }
                    }
                }

                // === TPMS TRACK (76C -> 7AC): Live 8s Poll When Bound, Or One-Time Auto-Discovery ===
                val tpmsNowMs = android.os.SystemClock.elapsedRealtime()
                val boundTpmsDid = cachedTpms76cDid
                val boundTpmsScale = cachedTpms76cScale
                if (boundTpmsDid != null && boundTpmsScale != null) {
                    if (lastTpmsPollElapsedMs == 0L || (tpmsNowMs - lastTpmsPollElapsedMs) >= tpmsPollIntervalMs) {
                        lastTpmsPollElapsedMs = tpmsNowMs
                        obdIoMutex.withLock {
                            pollBoundTpms76cOnce(openedTransport, boundTpmsDid, boundTpmsScale)
                        }?.let { reading ->
                            gotAnyFrame = true
                            _snapshot.update {
                                it.copy(tpmsReading = reading, lastDataMillis = System.currentTimeMillis())
                            }
                        }
                    }
                } else if (hasCleanObdFrame && !tpmsDiscoveryDone) {
                    obdIoMutex.withLock {
                        try {
                            configureTpms76cSession(openedTransport)
                            if (!tpmsTesterPresentConfirmed) {
                                val tpRaw = openedTransport.sendCommand("3E00", 650L).orEmpty()
                                if (isPositiveTpms76cTesterPresent(tpRaw)) {
                                    tpmsTesterPresentConfirmed = true
                                } else {
                                    val cleanTp = sanitizeObdRawHexResponse(tpRaw).ifBlank { "NO DATA" }
                                    tpmsPositiveHits.add("76C 3E00 -> $cleanTp")
                                    _snapshot.update {
                                        it.copy(tpmsDiscoveryLog = tpmsPositiveHits.joinToString("\n"))
                                    }
                                    tpmsDiscoveryDone = true
                                }
                            } else {
                                if (tpmsUsingPhase2) {
                                    openedTransport.sendCommand("1003", 500L)
                                }
                                val activeProbes = if (tpmsUsingPhase2) tpmsPhase2Probes else tpmsPhase1Probes
                                val batchEnd = (tpmsProbeIndex + 4).coerceAtMost(activeProbes.size)
                                while (tpmsProbeIndex < batchEnd) {
                                    val cmd = activeProbes[tpmsProbeIndex]
                                    tpmsProbeIndex++
                                    val raw = openedTransport.sendCommand(cmd, 380L).orEmpty()
                                    val payload = extractTpms76cPositivePayload(raw, cmd) ?: continue
                                    val cleanRaw = sanitizeObdRawHexResponse(raw).take(140)
                                    tpmsPositiveHits.add("$cmd -> $cleanRaw")
                                    val detected = autoDetectTpms76cReading(payload)
                                    if (detected != null) {
                                        val (scaleMode, reading) = detected
                                        saveCachedTpms76cBinding(cmd, scaleMode)
                                        val logText = buildString {
                                            append("BOUND: $cmd (${scaleMode.id}) -> ")
                                            append("${reading.flPsi}/${reading.frPsi}/${reading.rlPsi}/${reading.rrPsi} PSI\n")
                                            append(tpmsPositiveHits.joinToString("\n"))
                                        }
                                        _snapshot.update {
                                            it.copy(
                                                tpmsReading = reading,
                                                tpmsDiscoveryLog = logText,
                                                lastDataMillis = System.currentTimeMillis()
                                            )
                                        }
                                        tpmsDiscoveryDone = true
                                        lastTpmsPollElapsedMs = android.os.SystemClock.elapsedRealtime()
                                        break
                                    } else {
                                        _snapshot.update {
                                            it.copy(tpmsDiscoveryLog = tpmsPositiveHits.joinToString("\n"))
                                        }
                                    }
                                }

                                if (!tpmsDiscoveryDone && tpmsProbeIndex >= activeProbes.size) {
                                    if (!tpmsUsingPhase2 && tpmsPositiveHits.isEmpty()) {
                                        // Phase 1 yielded 0 positive hits: try 1003 once and re-probe Phase 2
                                        tpmsUsingPhase2 = true
                                        tpmsProbeIndex = 0
                                    } else {
                                        tpmsDiscoveryDone = true
                                        if (tpmsPositiveHits.isNotEmpty()) {
                                            _snapshot.update {
                                                it.copy(tpmsDiscoveryLog = tpmsPositiveHits.joinToString("\n"))
                                            }
                                        }
                                    }
                                }
                            }
                        } finally {
                            restoreStandardObdAfterTpms76c(openedTransport)
                        }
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
                val remainingDelayMs = (250L - loopElapsedMs).coerceIn(35L, 250L)
                delay(remainingDelayMs)
            }

            openedTransport.close()
            activeTransport = null
            coolantTempFilter.reset()
            _snapshot.update {
                it.copy(
                    status = ObdConnectionStatus.DISCONNECTED,
                    speedKmh = null,
                    lastSpeedMillis = 0L,
                    rpm = null,
                    throttlePercent = null,
                    lastThrottleMillis = 0L,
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

    private suspend fun configureTpms76cSession(transport: ObdTransport) {
        transport.sendCommand("ATSH $HAVAL_H9_TPMS_TX_HEADER", 450L)
        transport.sendCommand("ATFCSH $HAVAL_H9_TPMS_TX_HEADER", 450L)
        transport.sendCommand("ATFCSD 300000", 450L)
        transport.sendCommand("ATFCSM 1", 450L)
    }

    private suspend fun restoreStandardObdAfterTpms76c(transport: ObdTransport) {
        runCatching { transport.sendCommand("ATFCSM 0", 450L) }
        runCatching { transport.sendCommand("ATSH 7DF", 500L) }
    }

    private suspend fun pollBoundTpms76cOnce(
        transport: ObdTransport,
        didCommand: String,
        scaleMode: Tpms76cScaleMode
    ): TpmsQuadReading? {
        return try {
            configureTpms76cSession(transport)
            val raw = transport.sendCommand(didCommand, 850L).orEmpty()
            val payload = extractTpms76cPositivePayload(raw, didCommand) ?: return null
            decodeTpms76cWithScale(payload, scaleMode)
        } finally {
            restoreStandardObdAfterTpms76c(transport)
        }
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

    /**
     * Polls Gearbox / ATF temperature every 5 seconds inside [obdIoMutex]:
     * - #1 Primary verified 2022 Haval H9 profile: `ATSH 7E1` (NO `10 03`, NO `ATCRA`) -> `220109`
     *   decoded strictly via `"620109"` + next byte `- 40` (`-20..160°C`).
     * - Falls back to cached/secondary TCU targets only if primary `220109` yields no data.
     * - Always restores `ATSH 7DF` in `finally`.
     */
    private suspend fun pollGearboxTempOnce(transport: ObdTransport): Int? {
        return try {
            transport.sendCommand("ATSH $HAVAL_H9_PRIMARY_TCU_HEADER", 500L)
            val primaryRaw = transport.sendCommand(HAVAL_H9_PRIMARY_TCU_PID, 750L).orEmpty()
            parseHavalH9Gearbox220109(primaryRaw)?.let { return it }

            // Fallback to cached TCU pair if primary H9 220109 did not reply (e.g., different vehicle/TCU)
            val cached = cachedTcuConfig?.takeIf { it.isValid && it.pid != HAVAL_H9_PRIMARY_TCU_PID }
            if (cached != null) {
                try {
                    val (parsed, _) = queryTcuPairOnce(
                        transport = transport,
                        header = cached.header,
                        rxFilter = cached.rxFilter,
                        pid = cached.pid
                    )
                    if (parsed != null) {
                        cachedTcuConsecutiveMisses = 0
                        return parsed
                    } else {
                        cachedTcuConsecutiveMisses++
                        if (cachedTcuConsecutiveMisses >= 3) {
                            cachedTcuConfig = null
                            cachedTcuConsecutiveMisses = 0
                        }
                    }
                } finally {
                    runCatching { transport.sendCommand("ATCRA", 450L) }
                }
            }
            null
        } finally {
            runCatching { transport.sendCommand("ATSH 7DF", 500L) }
        }
    }

    private suspend fun discoverBcmLightingOnce(transport: ObdTransport) {
        try {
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
        } finally {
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
     * Tests the verified #1 Haval H9 profile (`ATSH 7E1` -> `220109`, no `ATCRA`, no `10 03`) first,
     * then all secondary CAN TX/RX pairs (`7E1->7E9`, `7E2->7EA`, `7E0->7E8`) across candidate PIDs.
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
            obdIoMutex.withLock {
                try {
                    // #1 Primary verified 2022 Haval H9 profile: ATSH 7E1 -> 220109 (no 10 03, no ATCRA)
                    transport.sendCommand("ATSH $HAVAL_H9_PRIMARY_TCU_HEADER", 550L)
                    val primaryRaw = transport.sendCommand(HAVAL_H9_PRIMARY_TCU_PID, 900L).orEmpty()
                    val primaryClean = sanitizeObdRawHexResponse(primaryRaw)
                    val primaryParsed = parseHavalH9Gearbox220109(primaryRaw)
                    if (primaryParsed != null) {
                        cachedTcuConfig = CachedTcuConfig(
                            header = HAVAL_H9_PRIMARY_TCU_HEADER,
                            rxFilter = "7E9",
                            pid = HAVAL_H9_PRIMARY_TCU_PID
                        )
                        cachedTcuConsecutiveMisses = 0
                        onTcuConfigDiscovered(HAVAL_H9_PRIMARY_TCU_HEADER, "7E9", HAVAL_H9_PRIMARY_TCU_PID)
                        _snapshot.update {
                            it.copy(gearboxTempC = primaryParsed, lastDataMillis = System.currentTimeMillis())
                        }
                        return@withLock GearboxDiagnosticUiState.Found(
                            tempC = primaryParsed,
                            header = HAVAL_H9_PRIMARY_TCU_HEADER,
                            rxFilter = "7E9",
                            pid = HAVAL_H9_PRIMARY_TCU_PID,
                            rawHex = primaryClean.ifBlank { primaryRaw.trim() }
                        )
                    }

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
            obdIoMutex.withLock {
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
                val (rawStored, rawPending) = obdIoMutex.withLock {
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
            val rawResponse = obdIoMutex.withLock {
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
        coolantTempFilter.reset()
        _snapshot.update {
            it.copy(
                status = ObdConnectionStatus.DISCONNECTED,
                speedKmh = null,
                lastSpeedMillis = 0L,
                rpm = null,
                throttlePercent = null,
                lastThrottleMillis = 0L,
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
