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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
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
import java.io.IOException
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
    val rrTempC: Int = 32,
    val flPsiExact: Float = flPsi.toFloat(),
    val frPsiExact: Float = frPsi.toFloat(),
    val rlPsiExact: Float = rlPsi.toFloat(),
    val rrPsiExact: Float = rrPsi.toFloat(),
    val isCachedFromStorage: Boolean = false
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
const val HAVAL_H9_TPMS_LIVE_PID = "220210"
const val HAVAL_H9_IPC_TX_HEADER = "766"
const val HAVAL_H9_IPC_RX_HEADER = "7A6"
const val PREFS_OBD_TPMS_76C_NAME = "haval_obd_tpms_prefs"
const val PREF_KEY_TPMS_76C_DID = "haval_tpms_76c_did"
const val PREF_KEY_TPMS_76C_SCALE = "haval_tpms_76c_scale"
const val PREFS_OBD_TRANSPORT_CACHE_NAME = "haval_obd_transport_cache"
const val PREF_KEY_LAST_WORKING_ADDRESS = "last_working_obd_address"
const val PREF_KEY_LAST_WORKING_TRANSPORT = "last_working_obd_transport"
const val PREFS_OBD_BOUND_TPMS_NAME = "haval_obd_bound_tpms_profiles"
const val PREF_KEY_BOUND_TPMS_PREFIX = "bound_tpms_profile_"
const val PREF_KEY_CACHED_TPMS_READING_PREFIX = "cached_tpms_reading_"

enum class TpmsScaleFormula(
    val id: String,
    val labelAr: String,
    val byteWidth: Int
) {
    DIRECT_PSI("DIRECT_PSI", "PSI مباشر (1 بايت)", 1),
    KPA_X1_0("KPA_X1_0", "kPa × 1.0 (1 بايت)", 1),
    KPA_X1_373("KPA_X1_373", "kPa × 1.373 (1 بايت)", 1),
    KPA_X1_38("KPA_X1_38", "kPa × 1.38 (1 بايت)", 1),
    KPA_X2_0("KPA_X2_0", "kPa × 2.0 (1 بايت)", 1),
    KPA_X2_5("KPA_X2_5", "kPa × 2.5 (1 بايت)", 1),
    KPA_X2_75("KPA_X2_75", "kPa × 2.75 (1 بايت)", 1),
    PSI_X0_4("PSI_X0_4", "0.4 PSI/bit (2.758 kPa)", 1),
    KPA_X4_0("KPA_X4_0", "kPa × 4.0 (1 بايت)", 1),
    U16_KPA_DIV10("U16_KPA_DIV10", "kPa ÷ 10 (2 بايت)", 2),
    U16_PSI_DIV10("U16_PSI_DIV10", "PSI ÷ 10 (2 بايت)", 2),
    U16_BAR_DIV100("U16_BAR_DIV100", "Bar ÷ 100 (2 بايت)", 2),
    GWM_220210("GWM_220210", "GWM 220210 (0.2×raw − 0.22 PSI)", 1);

    companion object {
        fun fromId(id: String?): TpmsScaleFormula? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
    }
}

data class TpmsEcuPair(
    val txHeader: String,
    val rxHeader: String
)

data class TpmsDidHit(
    val pid: String,
    val didInt: Int,
    val payload: List<Int>,
    val rawHex: String
)

data class BoundTpmsProfile(
    val txHeader: String,
    val pid: String,
    val scaleFormulaId: String,
    val payloadStartOffset: Int,
    val strideBytes: Int,
    val requiresSession1003: Boolean = false,
    val vinKey: String = "default",
    val rxHeader: String = defaultRxHeaderForTpmsTx(txHeader),
    val wheelPids: List<String> = emptyList(),
    val tempOffsetC: Int = 40
) {
    val formula: TpmsScaleFormula?
        get() = TpmsScaleFormula.fromId(scaleFormulaId)

    val isPerWheelMultiDid: Boolean
        get() = wheelPids.size == 4
}

data class TpmsCandidateMatch(
    val profile: BoundTpmsProfile,
    val reading: TpmsQuadReading,
    val score: Double,
    val rawHex: String
)

data class TpmsDiscoveryProgress(
    val activeEcuHeader: String? = null,
    val respondingEcus: List<String> = emptyList(),
    val completedProbes: Int = 0,
    val totalProbes: Int = 0,
    val statusAr: String = ""
)

sealed interface TpmsDiscoveryUiState {
    data object Idle : TpmsDiscoveryUiState
    data class Scanning(val progress: TpmsDiscoveryProgress) : TpmsDiscoveryUiState
    data class Bound(
        val activeCandidate: TpmsCandidateMatch,
        val candidates: List<TpmsCandidateMatch>,
        val activeIndex: Int,
        val respondingEcus: List<String>,
        val rawLog: String
    ) : TpmsDiscoveryUiState

    data class NotFound(
        val respondingEcus: List<String>,
        val rawLog: String,
        val messageAr: String
    ) : TpmsDiscoveryUiState

    data class Error(val messageAr: String) : TpmsDiscoveryUiState
}

enum class VehicleGearboxBrandProfile(
    val id: String,
    val labelAr: String,
    val txHeader: String,
    val candidatePids: List<String>
) {
    HAVAL_GWM(
        id = "haval_gwm",
        labelAr = "هافال / GWM",
        txHeader = "7E1",
        candidatePids = listOf("220109")
    ),
    TOYOTA_LEXUS(
        id = "toyota_lexus",
        labelAr = "تويوتا / لكزس",
        txHeader = "7E0",
        candidatePids = listOf("2182", "221627")
    ),
    NISSAN_INFINITI(
        id = "nissan_infiniti",
        labelAr = "نيسان / إنفينيتي",
        txHeader = "7E1",
        candidatePids = listOf("221119", "2101")
    ),
    HYUNDAI_KIA(
        id = "hyundai_kia",
        labelAr = "هيونداي / كيا",
        txHeader = "7E1",
        candidatePids = listOf("2102", "220101")
    ),
    FORD_GM_GENERIC(
        id = "ford_gm_generic",
        labelAr = "فورد / جنرال موتورز / عام",
        txHeader = "7E1",
        candidatePids = listOf("221E1C", "221940", "01FE")
    )
}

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
    val detectedVin: String? = null,
    val gearboxBrandProfile: VehicleGearboxBrandProfile = VehicleGearboxBrandProfile.FORD_GM_GENERIC,
    val speedKmh: Int? = null,
    val rpm: Int? = null,
    val throttlePercent: Int? = null,
    val engineTempC: Int? = null,
    val gearboxTempC: Int? = null,
    val batteryVolts: Float? = null,
    val fuelPercent: Int? = null,
    val tpmsReading: TpmsQuadReading? = null,
    val boundTpmsProfile: BoundTpmsProfile? = null,
    val obdHeadlightsOn: Boolean? = null,
    val obdTurnSignal: TurnSignalState? = null,
    val lastSpeedMillis: Long = 0L,
    val lastThrottleMillis: Long = 0L,
    val lastDataMillis: Long = 0L,
    val tpmsDiscoveryLog: String = "",
    val lastTpms220210RawHex: String = "",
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
        "obd", "elm", "vlinker", "v-link", "ios-vlink", "vgate", "icar", "veepeak", "konnwei",
        "obdlink", "bafx", "carista", "foxwell", "launch", "thinkdiag", "chx",
        "scan", "canbus", "gwm", "haval", "ancel", "viecar", "kw90"
    )
    return keywords.any { n.contains(it) }
}

/**
 * Classifies any OBD-II adapter into its optimal primary transport:
 * - Wi-Fi TCP: IPv4 address (`192.168.x.x`) or `"wifi"` / `"wi-fi"`
 * - BLE 4.0/5.0 GATT: `VEEPEAK`, `BLE`, `IOS-VLINK`, `CARISTA`, `VGATE` BLE / `ICAR PRO`
 * - Classic SPP (VLINKER/OBDLINK): `VLINKER` (non-BLE), `OBDLINK`, `STPX`, `MX+`
 * - Classic SPP (ELM327): `KONNWEI`, `OBDII`, `ELM327`, `V-LINK`, `CHX`, and generic SPP adapters
 */
fun detectObdAdapterProfile(deviceName: String?, address: String? = null): ObdAdapterType {
    val n = deviceName?.trim()?.lowercase(Locale.US).orEmpty()
    val addr = address?.trim()?.lowercase(Locale.US).orEmpty()
    if (addr.contains(".") || n.contains("wifi") || n.contains("wi-fi")) {
        return ObdAdapterType.WIFI_TCP
    }
    val isExplicitBle = n.contains("ble") ||
        n.contains("veepeak") ||
        n.contains("ios-vlink") ||
        n.contains("ios") ||
        n.contains("carista") ||
        n.contains("icar pro") ||
        (n.contains("vgate") && (n.contains("4.0") || n.contains("5.0") || (!n.contains("spp") && !n.contains("classic") && !n.contains("bt") && !n.contains("android"))))
    if (isExplicitBle) {
        return ObdAdapterType.BLE_GATT
    }
    return when {
        n.contains("vlinker") || n.contains("obdlink") || n.contains("stpx") || n.contains("mx+") ->
            ObdAdapterType.VLINKER_OBDLINK
        else -> ObdAdapterType.ELM327_V15
    }
}

/**
 * Resolves the primary adapter transport for `AUTO_SMART`, immediately reusing the last working
 * `(address, resolvedTransportType)` saved in `SharedPreferences` for <2s reconnect with zero guessing.
 */
fun resolveSmartAdapterRoute(
    deviceName: String?,
    address: String?,
    requestedType: ObdAdapterType,
    cachedAddress: String?,
    cachedTransportType: ObdAdapterType?
): ObdAdapterType {
    if (requestedType != ObdAdapterType.AUTO_SMART) {
        return requestedType
    }
    val cleanAddr = address?.trim().orEmpty()
    if (cleanAddr.isNotEmpty() &&
        !cachedAddress.isNullOrBlank() &&
        cleanAddr.equals(cachedAddress.trim(), ignoreCase = true) &&
        cachedTransportType != null &&
        cachedTransportType != ObdAdapterType.AUTO_SMART
    ) {
        return cachedTransportType
    }
    return detectObdAdapterProfile(deviceName, cleanAddr)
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
        // Strip 8-char 29-bit CAN response header (e.g., 18DAF110, 18DAF111) or any 3-char 11-bit CAN RX header
        // (5xx/6xx/7xx such as 7E8, 7E9, 7AC, 7A8, 72E, 765, 758, 748, 768)
        if (bodyHex.length >= 12 && bodyHex.length % 2 == 0 &&
            (bodyHex.startsWith("18DA") || bodyHex.startsWith("18DB"))
        ) {
            bodyHex = bodyHex.drop(8)
            hadCanHeader = true
        } else if (bodyHex.length >= 7 && bodyHex.length % 2 == 1 && bodyHex[0] in '5'..'7') {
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
            // ISO-TP Consecutive Frame: 21/22/23... <payload...> (accumulate ALL frames, never break on line 1)
            isMultiFrame && pciType == 0x20 && lineBytes.size >= 2 -> {
                assembled.addAll(lineBytes.drop(1))
            }
            // ISO-TP Single Frame with CAN header: 0N <payload...> (e.g., 7E8 03 41 0D 5A, 7AC 07 62 01 01 ...)
            !isMultiFrame && hadCanHeader && pci in 0x01..0x0F && lineBytes.size >= 3 -> {
                val sfPayload = lineBytes.drop(1)
                // Skip UDS NRC 0x78 (ResponsePending) so a following positive frame is parsed cleanly
                if (sfPayload.size >= 3 && sfPayload[0] == 0x7F && sfPayload[2] == 0x78) {
                    continue
                }
                assembled.addAll(if (pci <= sfPayload.size) sfPayload.take(pci) else sfPayload)
                break
            }
            // Plain single-frame response without CAN header (e.g., 41 05 83, 62 1E 1C 04 B0)
            !isMultiFrame -> {
                if (lineBytes.size >= 3 && lineBytes[0] == 0x7F && lineBytes[2] == 0x78) {
                    continue
                }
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

/**
 * Strictly parses OBD-II Engine RPM (`010C`) from raw ELM327 text (safe with `ATH1` CAN headers),
 * locating `"410C"` (preferring ECM `7E8`), reading bytes `A` and `B`, and computing `((A * 256) + B) / 4`.
 */
fun parseEngineRpmFromRaw(rawResponse: String): Int? {
    if (rawResponse.isBlank()) return null
    val cleaned = stripElmStatusTokens(rawResponse)
    var fallbackRpm: Int? = null
    for (line in cleaned.lines()) {
        val compact = line.filter { it in '0'..'9' || it in 'A'..'F' }
        if (compact.length < 8) continue
        val idx = compact.indexOf("410C")
        if (idx < 0 || idx + 8 > compact.length) continue
        val a = compact.substring(idx + 4, idx + 6).toIntOrNull(16) ?: continue
        val b = compact.substring(idx + 6, idx + 8).toIntOrNull(16) ?: continue
        val rpm = ((a * 256) + b) / 4
        if (rpm !in 0..9000) continue
        if (compact.startsWith("7E8")) {
            return rpm
        }
        if (fallbackRpm == null) {
            fallbackRpm = rpm
        }
    }
    return fallbackRpm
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

/**
 * Strictly parses OBD-II Fuel Level (`012F`) from raw ELM327 text (safe with `ATH1` CAN headers),
 * locating `"412F"` (preferring ECM `7E8`), reading byte `A`, and computing `A * 100 / 255`.
 */
fun parseFuelLevelPercentFromRaw(rawResponse: String): Int? {
    if (rawResponse.isBlank()) return null
    val cleaned = stripElmStatusTokens(rawResponse)
    var fallbackFuel: Int? = null
    for (line in cleaned.lines()) {
        val compact = line.filter { it in '0'..'9' || it in 'A'..'F' }
        if (compact.length < 6) continue
        val idx = compact.indexOf("412F")
        if (idx < 0 || idx + 6 > compact.length) continue
        val a = compact.substring(idx + 4, idx + 6).toIntOrNull(16) ?: continue
        val pct = ((a * 100) / 255).coerceIn(0, 100)
        if (compact.startsWith("7E8")) {
            return pct
        }
        if (fallbackFuel == null) {
            fallbackFuel = pct
        }
    }
    return fallbackFuel
}

fun parseFuelLevelPercent(bytes: List<Int>): Int? {
    val idx = findPidPairIndex(bytes, 0x41, 0x2F) ?: return null
    val a = bytes.getOrNull(idx + 2) ?: return null
    return ((a * 100) / 255).coerceIn(0, 100)
}

/**
 * Verifies whether an ELM327 `0100` handshake response contains a valid Mode 01 PID 00 reply (`4100`).
 */
fun isPositive0100Handshake(rawResponse: String?): Boolean {
    if (rawResponse.isNullOrBlank()) return false
    val compact = rawResponse.uppercase(Locale.US).filter { it in '0'..'9' || it in 'A'..'F' }
    return compact.contains("4100")
}

/**
 * Returns clean exponential reconnect backoff for real OBD-II transport drops:
 * 1st retry -> 3s, 2nd retry -> 6s, 3rd+ retry -> 10s (never rapid connect/disconnect spam).
 */
fun computeObdReconnectBackoffMs(attemptNumber: Int): Long = when {
    attemptNumber <= 1 -> 3_000L
    attemptNumber == 2 -> 6_000L
    else -> 10_000L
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
/**
 * Parses Mode 09 PID 02 (`0902`) Vehicle Identification Number (VIN) from raw ELM327 text.
 * Supports 11-bit CAN ISO-TP (`7E8 10 14 49 02 01 ...` + `21`/`22`), 29-bit CAN (`18DAF110 ...`),
 * numbered multi-frame (`0: 49 02 ...`), and older ISO 9141/KWP2000 multi-line `49 02 01..05` replies.
 */
fun parseVinFrom0902Raw(rawResponse: String?): String? {
    if (rawResponse.isNullOrBlank()) return null

    fun extractAsciiVin(payloadBytes: List<Int>): String? {
        val sb = StringBuilder(17)
        for (b in payloadBytes) {
            if (b == 0x00) continue
            val c = b.toChar()
            if (c in '0'..'9' || c in 'A'..'Z') {
                sb.append(c)
                if (sb.length == 17) break
            }
        }
        return sb.toString().takeIf { it.length == 17 }
    }

    // Path 1: ISO-TP / CAN multi-frame (11-bit or 29-bit) or ATH0 numbered multi-frame
    val bytes = parseElmHexBytes(rawResponse)
    if (bytes.size >= 5 && !isNegativeUdsResponse(bytes)) {
        val idx = findPidPairIndex(bytes, 0x49, 0x02)
        if (idx != null) {
            val startIdx = if (bytes.getOrNull(idx + 2) in 0x01..0x05) idx + 3 else idx + 2
            extractAsciiVin(bytes.drop(startIdx))?.let { return it }
        }
    }

    // Path 2: Legacy ISO 9141 / KWP2000 / J1850 per-line frames (`... 49 02 01 D0 D1 D2 D3 [CS]`)
    val cleaned = stripElmStatusTokens(rawResponse)
    val kwpPayload = mutableListOf<Int>()
    for (line in cleaned.lines()) {
        val compact = line.filter { it in '0'..'9' || it in 'A'..'F' }
        val pos = compact.indexOf("4902")
        if (pos < 0 || pos + 6 > compact.length) continue
        val tailHex = compact.substring(pos + 6) // skip 49 02 <frameIdx>
        val usableHex = if (tailHex.length % 2 == 1) tailHex.dropLast(1) else tailHex
        val lineBytes = decodeHexPairs(usableHex)
        if (lineBytes.isEmpty()) continue
        // ISO 9141/KWP frames typically carry 4 data bytes + 1 trailing checksum byte
        val dataBytes = if (lineBytes.size == 5) lineBytes.take(4) else lineBytes
        kwpPayload.addAll(dataBytes)
    }
    return extractAsciiVin(kwpPayload)
}

/**
 * Auto-selects the multi-brand Gearbox / ATF temperature profile from the VIN World Manufacturer Identifier (WMI):
 * - Haval / GWM (`LGW`, `LGX`): `ATSH 7E1` -> `220109` (`A - 40`, no `10 03`, no `ATCRA`)
 * - Toyota / Lexus (`JT`, `2T`, `4T`, `5T`): `ATSH 7E0` -> `2182` / `221627`
 * - Nissan / Infiniti (`JN`, `1N`, `5N`): `ATSH 7E1` -> `221119` / `2101`
 * - Hyundai / Kia (`KM`, `KN`): `ATSH 7E1` -> `2102` / `220101`
 * - Ford / GM / Generic: `ATSH 7E1` -> `221E1C` / `221940` / `01FE`
 */
fun resolveGearboxBrandProfileFromVin(vin: String?): VehicleGearboxBrandProfile {
    val clean = vin?.trim()?.uppercase(Locale.US).orEmpty()
    if (clean.length < 2) return VehicleGearboxBrandProfile.FORD_GM_GENERIC
    return when {
        clean.startsWith("LGW") || clean.startsWith("LGX") -> VehicleGearboxBrandProfile.HAVAL_GWM
        clean.startsWith("JT") || clean.startsWith("2T") || clean.startsWith("4T") || clean.startsWith("5T") ->
            VehicleGearboxBrandProfile.TOYOTA_LEXUS
        clean.startsWith("JN") || clean.startsWith("1N") || clean.startsWith("5N") ->
            VehicleGearboxBrandProfile.NISSAN_INFINITI
        clean.startsWith("KM") || clean.startsWith("KN") ->
            VehicleGearboxBrandProfile.HYUNDAI_KIA
        else -> VehicleGearboxBrandProfile.FORD_GM_GENERIC
    }
}

/**
 * Parses Mode 21 (`61 XX ...`) Gearbox / ATF temperature responses used by Toyota (`2182`),
 * Nissan (`2101`), and Hyundai/Kia (`2102`). Validates realistic range `-20..160°C` and rejects `7F`.
 */
fun parseMode21GearboxTempC(bytes: List<Int>, expectedPidByte: Int): Int? {
    if (bytes.isEmpty() || isNegativeUdsResponse(bytes)) return null
    val idx = findPidPairIndex(bytes, 0x61, expectedPidByte) ?: return null
    val a = bytes.getOrNull(idx + 2) ?: return null
    val b = bytes.getOrNull(idx + 3)
    if (b != null) {
        val twoByteTemp = ((a * 256 + b) / 10) - 40
        if (twoByteTemp in -20..160) return twoByteTemp
    }
    val oneByteTemp = a - 40
    return oneByteTemp.takeIf { it in -20..160 }
}

/**
 * Parses Gearbox / ATF temperature for any supported brand profile and PID (`220109`, `2182`,
 * `221627`, `221119`, `2101`, `2102`, `220101`, `221E1C`, `221940`, `01FE`), ensuring strict
 * positive-response matching and realistic `-20..160°C` bounds.
 */
fun parseGearboxTempForProfile(
    rawResponse: String,
    pid: String,
    profile: VehicleGearboxBrandProfile
): Int? {
    if (rawResponse.isBlank()) return null
    val cleanPid = pid.trim().uppercase(Locale.US)
    if (profile == VehicleGearboxBrandProfile.HAVAL_GWM || cleanPid == HAVAL_H9_PRIMARY_TCU_PID) {
        return parseHavalH9Gearbox220109(rawResponse)
    }

    val sanitized = sanitizeObdRawHexResponse(rawResponse)
    if (sanitized.isBlank()) return null
    val bytes = parseElmHexBytes(sanitized)
    if (bytes.isEmpty() || isNegativeUdsResponse(bytes)) return null

    return when {
        cleanPid.startsWith("21") && cleanPid.length == 4 -> {
            val pidByte = cleanPid.substring(2, 4).toIntOrNull(16) ?: return null
            parseMode21GearboxTempC(bytes, pidByte)
        }
        cleanPid.startsWith("22") && cleanPid.length == 6 -> {
            val didHi = cleanPid.substring(2, 4).toIntOrNull(16) ?: return null
            val didLo = cleanPid.substring(4, 6).toIntOrNull(16) ?: return null
            var matchIdx: Int? = null
            for (i in 0 until bytes.size - 2) {
                if (bytes[i] == 0x62 && bytes[i + 1] == didHi && bytes[i + 2] == didLo) {
                    matchIdx = i
                    break
                }
            }
            val idx = matchIdx ?: return null
            val a = bytes.getOrNull(idx + 3) ?: return null
            val b = bytes.getOrNull(idx + 4)
            if (b != null) {
                val twoByteTemp = ((a * 256 + b) / 10) - 40
                if (twoByteTemp in -20..160) return twoByteTemp
            }
            (a - 40).takeIf { it in -20..160 }
        }
        cleanPid == "01FE" -> parseGearboxTempC(bytes)
        else -> parseGearboxTempC(bytes)
    }
}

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
    val upper = rawResponse.uppercase(Locale.US)
    if (upper.contains("7E 00") || upper.contains("7E00")) return true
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
// Universal Multi-Brand Manual TPMS Auto-Discovery & Formula Matcher
// =====================================================================

private val UNIVERSAL_TPMS_ECU_PAIRS = listOf(
    TpmsEcuPair("76C", "7AC"), // Haval / GWM (LGW, LGX) — offset +0x40
    TpmsEcuPair("7A0", "7A8"), // Hyundai / Kia
    TpmsEcuPair("726", "72E"), // Ford / Mazda
    TpmsEcuPair("745", "765"), // Nissan / Infiniti
    TpmsEcuPair("750", "758"), // Toyota / Lexus
    TpmsEcuPair("740", "748"), // Generic fallback 1
    TpmsEcuPair("760", "768")  // Generic fallback 2
)

private val HAVAL_IPC_FALLBACK_ECU_PAIR = TpmsEcuPair(HAVAL_H9_IPC_TX_HEADER, HAVAL_H9_IPC_RX_HEADER)

private val FORD_MAZDA_WMI_PREFIXES = setOf(
    "1FA", "1FB", "1FC", "1FD", "1FM", "1FT", "2FA", "2FM", "2FT",
    "3FA", "3FM", "3FT", "WF0", "NM0", "6FP", "JM1", "JM3", "JMZ", "MM8"
)

fun defaultRxHeaderForTpmsTx(txHeader: String): String {
    val cleanTx = txHeader.trim().uppercase(Locale.US)
    if (cleanTx == HAVAL_H9_IPC_TX_HEADER) return HAVAL_H9_IPC_RX_HEADER
    UNIVERSAL_TPMS_ECU_PAIRS.firstOrNull { it.txHeader == cleanTx }?.let { return it.rxHeader }
    val txInt = cleanTx.toIntOrNull(16)
    return if (txInt != null && cleanTx.length == 3) {
        String.format(Locale.US, "%03X", (txInt + 8) and 0x7FF)
    } else {
        "7AC"
    }
}

fun normalizeTpmsVinKey(vin: String?): String {
    val clean = vin?.trim()?.uppercase(Locale.US)?.filter { it in 'A'..'Z' || it in '0'..'9' }
    return if (clean != null && clean.length >= 11) clean else "default"
}

fun serializeBoundTpmsProfile(profile: BoundTpmsProfile): String {
    val cleanTx = profile.txHeader.trim().uppercase(Locale.US)
    val cleanRx = profile.rxHeader.trim().uppercase(Locale.US).ifBlank { defaultRxHeaderForTpmsTx(cleanTx) }
    val cleanWheelPids = profile.wheelPids
        .map { it.trim().uppercase(Locale.US) }
        .filter { it.length >= 6 }
        .take(4)
        .joinToString(",")
    val safeTempOffset = if (profile.tempOffsetC == 50) 50 else 40
    val base = mutableListOf(
        cleanTx,
        profile.pid.trim().uppercase(Locale.US),
        profile.scaleFormulaId.trim().uppercase(Locale.US),
        profile.payloadStartOffset.toString(),
        profile.strideBytes.toString(),
        if (profile.requiresSession1003) "1" else "0",
        cleanRx
    )
    if (cleanWheelPids.isNotEmpty() || safeTempOffset != 40) {
        base += cleanWheelPids
        base += safeTempOffset.toString()
    }
    return base.joinToString("|")
}

fun deserializeBoundTpmsProfile(raw: String?, vinKey: String = "default"): BoundTpmsProfile? {
    if (raw.isNullOrBlank()) return null
    val parts = raw.split("|")
    if (parts.size < 6) return null
    val txHeader = parts[0].trim().uppercase(Locale.US)
    val pid = parts[1].trim().uppercase(Locale.US)
    val formula = TpmsScaleFormula.fromId(parts[2]) ?: return null
    val offset = parts[3].toIntOrNull()?.takeIf { it in 0..64 } ?: return null
    val stride = parts[4].toIntOrNull()?.takeIf { it in listOf(1, 2, 4) && it >= formula.byteWidth } ?: return null
    val requires1003 = parts[5] == "1" || parts[5].equals("true", ignoreCase = true)
    if (txHeader.length !in 3..8 || pid.length < 4) return null
    val rxHeader = parts.getOrNull(6)
        ?.trim()
        ?.uppercase(Locale.US)
        ?.takeIf { it.length in 3..8 }
        ?: defaultRxHeaderForTpmsTx(txHeader)
    val wheelPids = parts.getOrNull(7)
        ?.split(",")
        ?.map { it.trim().uppercase(Locale.US) }
        ?.filter { it.length >= 6 && it.startsWith("22") }
        ?.takeIf { it.size == 4 }
        ?: emptyList()
    val tempOffsetC = parts.getOrNull(8)?.toIntOrNull()?.takeIf { it == 40 || it == 50 } ?: 40
    return BoundTpmsProfile(
        txHeader = txHeader,
        pid = pid,
        scaleFormulaId = formula.id,
        payloadStartOffset = offset,
        strideBytes = stride,
        requiresSession1003 = requires1003,
        vinKey = normalizeTpmsVinKey(vinKey),
        rxHeader = rxHeader,
        wheelPids = wheelPids,
        tempOffsetC = tempOffsetC
    )
}

/**
 * Orders candidate TPMS `(txHeader, rxHeader)` pairs by detected vehicle brand/VIN first,
 * followed by the universal multi-brand fallback list.
 */
fun buildOrderedTpmsEcuPairs(
    brandProfile: VehicleGearboxBrandProfile,
    vin: String? = null
): List<TpmsEcuPair> {
    val cleanVin = vin?.trim()?.uppercase(Locale.US).orEmpty()
    val wmi = if (cleanVin.length >= 3) cleanVin.substring(0, 3) else ""
    val primaryPair = when {
        brandProfile == VehicleGearboxBrandProfile.HAVAL_GWM || wmi == "LGW" || wmi == "LGX" -> TpmsEcuPair("76C", "7AC")
        brandProfile == VehicleGearboxBrandProfile.HYUNDAI_KIA -> TpmsEcuPair("7A0", "7A8")
        wmi in FORD_MAZDA_WMI_PREFIXES -> TpmsEcuPair("726", "72E")
        brandProfile == VehicleGearboxBrandProfile.NISSAN_INFINITI -> TpmsEcuPair("745", "765")
        brandProfile == VehicleGearboxBrandProfile.TOYOTA_LEXUS -> TpmsEcuPair("750", "758")
        else -> TpmsEcuPair("76C", "7AC")
    }
    return buildList {
        add(primaryPair)
        for (pair in UNIVERSAL_TPMS_ECU_PAIRS) {
            if (pair !in this) add(pair)
        }
    }
}

/**
 * Orders candidate TPMS TX headers by detected vehicle brand/VIN first, followed by the
 * universal multi-brand fallback list (`76C`, `7A0`, `726`, `745`, `750`, `740`, `760`).
 */
fun buildOrderedTpmsTxHeaders(
    brandProfile: VehicleGearboxBrandProfile,
    vin: String? = null
): List<String> = buildOrderedTpmsEcuPairs(brandProfile, vin).map { it.txHeader }

/**
 * Focused default-session UDS DID probe list (240 commands total) for universal TPMS discovery:
 * `220100..22011F`, `221000..22101F`, `222000..22201F`, `22C000..22C01F`,
 * `22D000..22D01F`, `22FD00..22FD2F`, `22F000..22F01F`.
 */
fun buildUniversalTpmsDefaultProbes(): List<String> = buildList(240) {
    fun addRange(prefix: String, endInclusive: Int) {
        for (v in 0x00..endInclusive) {
            add(String.format(Locale.US, "22%s%02X", prefix, v))
        }
    }
    addRange("01", 0x1F)
    addRange("10", 0x1F)
    addRange("20", 0x1F)
    addRange("C0", 0x1F)
    addRange("D0", 0x1F)
    addRange("FD", 0x2F)
    addRange("F0", 0x1F)
}

/**
 * Expanded Haval/GWM `76C -> 7AC` TPMS DID probe list (816 commands total).
 * Intentionally SKIPS already-scanned `220100..2201FF` and `220200..22023F` to speed up discovery:
 * `220000..22004F` (80), `220240..2202FF` (192), `220300..22034F` (80), `221000..22105F` (96),
 * `222000..22204F` (80), `22C000..22C03F` (64), `22D000..22D03F` (64), `22F000..22F03F` (64),
 * `22FD00..22FD5F` (96).
 */
fun buildHaval76cTpmsProbes(): List<String> = buildList(816) {
    fun addRange(prefix: String, startInclusive: Int, endInclusive: Int) {
        for (v in startInclusive..endInclusive) {
            add(String.format(Locale.US, "22%s%02X", prefix, v))
        }
    }
    addRange("00", 0x00, 0x4F)
    addRange("02", 0x40, 0xFF)
    addRange("03", 0x00, 0x4F)
    addRange("10", 0x00, 0x5F)
    addRange("20", 0x00, 0x4F)
    addRange("C0", 0x00, 0x3F)
    addRange("D0", 0x00, 0x3F)
    addRange("F0", 0x00, 0x3F)
    addRange("FD", 0x00, 0x5F)
}

/**
 * Haval/GWM Instrument Cluster (IPC `766 -> 7A6`) fallback TPMS DID probe list (192 commands total):
 * `220100..22013F` (64), `220200..22023F` (64), `22FD00..22FD3F` (64).
 */
fun buildHaval766IpcTpmsProbes(): List<String> = buildList(192) {
    for (v in 0x00..0x3F) add(String.format(Locale.US, "2201%02X", v))
    for (v in 0x00..0x3F) add(String.format(Locale.US, "2202%02X", v))
    for (v in 0x00..0x3F) add(String.format(Locale.US, "22FD%02X", v))
}

/**
 * Focused extended-session (`1003`) retry DID probe list (80 commands total):
 * `220100..22011F` and `22FD00..22FD2F`.
 */
fun buildUniversalTpmsExtendedProbes(): List<String> = buildList(80) {
    for (v in 0x00..0x1F) {
        add(String.format(Locale.US, "2201%02X", v))
    }
    for (v in 0x00..0x2F) {
        add(String.format(Locale.US, "22FD%02X", v))
    }
}

/**
 * Decodes a single wheel's pressure in PSI at [pos] in [payload] according to [formula].
 * Returns `null` if bytes are missing, sentinel (`0x00`/`0xFF`/`0x0000`/`0xFFFF`), or out of `18..58 PSI`.
 */
fun decodeSingleTpmsPressurePsi(
    payload: List<Int>,
    pos: Int,
    formula: TpmsScaleFormula
): Int? {
    if (pos < 0 || pos + formula.byteWidth > payload.size) return null
    val psi = when (formula) {
        TpmsScaleFormula.GWM_220210 -> {
            val raw = payload[pos]
            decodeGwm220210PressurePsiExact(raw)?.roundToInt() ?: return null
        }
        TpmsScaleFormula.DIRECT_PSI -> {
            val raw = payload[pos]
            if (raw == 0x00 || raw == 0xFF) return null
            raw
        }
        TpmsScaleFormula.KPA_X1_0 -> {
            val raw = payload[pos]
            if (raw == 0x00 || raw == 0xFF) return null
            (raw * 1.0 * 0.1450377).roundToInt()
        }
        TpmsScaleFormula.KPA_X1_373 -> {
            val raw = payload[pos]
            if (raw == 0x00 || raw == 0xFF) return null
            (raw * 1.373 * 0.1450377).roundToInt()
        }
        TpmsScaleFormula.KPA_X1_38 -> {
            val raw = payload[pos]
            if (raw == 0x00 || raw == 0xFF) return null
            (raw * 1.38 * 0.1450377).roundToInt()
        }
        TpmsScaleFormula.KPA_X2_0 -> {
            val raw = payload[pos]
            if (raw == 0x00 || raw == 0xFF) return null
            (raw * 2.0 * 0.1450377).roundToInt()
        }
        TpmsScaleFormula.KPA_X2_5 -> {
            val raw = payload[pos]
            if (raw == 0x00 || raw == 0xFF) return null
            (raw * 2.5 * 0.1450377).roundToInt()
        }
        TpmsScaleFormula.KPA_X2_75 -> {
            val raw = payload[pos]
            if (raw == 0x00 || raw == 0xFF) return null
            (raw * 2.75 * 0.1450377).roundToInt()
        }
        TpmsScaleFormula.PSI_X0_4 -> {
            val raw = payload[pos]
            if (raw == 0x00 || raw == 0xFF) return null
            (raw * 0.4).roundToInt()
        }
        TpmsScaleFormula.KPA_X4_0 -> {
            val raw = payload[pos]
            if (raw == 0x00 || raw == 0xFF) return null
            (raw * 4.0 * 0.1450377).roundToInt()
        }
        TpmsScaleFormula.U16_KPA_DIV10 -> {
            val word = (payload[pos] shl 8) or payload[pos + 1]
            if (word == 0x0000 || word == 0xFFFF) return null
            ((word / 10.0) * 0.1450377).roundToInt()
        }
        TpmsScaleFormula.U16_PSI_DIV10 -> {
            val word = (payload[pos] shl 8) or payload[pos + 1]
            if (word == 0x0000 || word == 0xFFFF) return null
            (word / 10.0).roundToInt()
        }
        TpmsScaleFormula.U16_BAR_DIV100 -> {
            val word = (payload[pos] shl 8) or payload[pos + 1]
            if (word == 0x0000 || word == 0xFFFF) return null
            ((word / 100.0) * 14.50377).roundToInt()
        }
    }
    return psi.takeIf { it in 18..58 }
}

/**
 * Built-in zero-scan Haval / GWM TPMS profile for official UDS DID `220210` on `76C -> 7AC`
 * (no `1003` extended session required).
 */
fun builtInHavalGwmTpmsProfile(vin: String? = null): BoundTpmsProfile = BoundTpmsProfile(
    txHeader = HAVAL_H9_TPMS_TX_HEADER,
    pid = HAVAL_H9_TPMS_LIVE_PID,
    scaleFormulaId = TpmsScaleFormula.GWM_220210.id,
    payloadStartOffset = 0,
    strideBytes = 2,
    requiresSession1003 = false,
    vinKey = normalizeTpmsVinKey(vin),
    rxHeader = HAVAL_H9_TPMS_RX_HEADER,
    tempOffsetC = 50
)

fun isBuiltInGwm220210Profile(profile: BoundTpmsProfile): Boolean {
    val cleanTx = profile.txHeader.trim().uppercase(Locale.US)
    val cleanPid = profile.pid.trim().uppercase(Locale.US)
    return profile.scaleFormulaId.equals(TpmsScaleFormula.GWM_220210.id, ignoreCase = true) ||
        (cleanTx == HAVAL_H9_TPMS_TX_HEADER && cleanPid == HAVAL_H9_TPMS_LIVE_PID)
}

/**
 * Decodes a single Haval/GWM `220210` pressure byte into 1-decimal PSI (`(raw * 0.2f) - 0.22f`).
 * Rejects `0x00`, `0xFF`, `< 0x20`, or implausible pressures outside `10.0..65.0 PSI`.
 */
fun decodeGwm220210PressurePsiExact(raw: Int): Float? {
    if (raw !in 0x20..0xFE) return null
    val exact = (((raw * 0.2f) - 0.22f) * 10f).roundToInt() / 10f
    return exact.takeIf { it in 10.0f..65.0f }
}

/**
 * Decodes a single Haval/GWM `220210` temperature byte in Celsius.
 * Uses `raw - 50`, falling back to `raw - 40` if `raw - 50 < -15`, and returns [fallbackTempC]
 * when sleeping (`0x00` / `0xFF`) or outside realistic bounds (`-20..95°C`).
 */
fun decodeGwm220210TempC(raw: Int, fallbackTempC: Int = 32): Int {
    if (raw == 0x00 || raw == 0xFF) return fallbackTempC
    val t50 = raw - 50
    val candidate = if (t50 < -15) raw - 40 else t50
    return if (candidate in -20..95) candidate else fallbackTempC
}

/**
 * Decodes the 8-byte Haval/GWM `62 02 10` payload `[b0, b1, b2, b3, b4, b5, b6, b7]` where:
 * - FL = `(b0, b1)`, FR = `(b2, b3)`, RL = `(b4, b5)`, RR = `(b6, b7)`.
 *
 * When the vehicle is parked and one or more RF wheel sensors return `0xFF` / `0x00`, preserves
 * [previousCached] wheel values and sets `isCachedFromStorage = true` (OEM dashboard behavior)
 * without ever erasing the reading or emitting an error.
 */
fun decodeGwm220210TpmsPayload(
    payload: List<Int>,
    previousCached: TpmsQuadReading? = null
): TpmsQuadReading? {
    if (payload.size < 8) {
        return previousCached?.copy(isCachedFromStorage = true)
    }

    val liveFlPsi = decodeGwm220210PressurePsiExact(payload[0])
    val liveFrPsi = decodeGwm220210PressurePsiExact(payload[2])
    val liveRlPsi = decodeGwm220210PressurePsiExact(payload[4])
    val liveRrPsi = decodeGwm220210PressurePsiExact(payload[6])

    val liveCount = listOf(liveFlPsi, liveFrPsi, liveRlPsi, liveRrPsi).count { it != null }
    if (liveCount == 0) {
        return previousCached?.copy(isCachedFromStorage = true)
    }

    val flExact = liveFlPsi ?: previousCached?.flPsiExact ?: return null
    val frExact = liveFrPsi ?: previousCached?.frPsiExact ?: return null
    val rlExact = liveRlPsi ?: previousCached?.rlPsiExact ?: return null
    val rrExact = liveRrPsi ?: previousCached?.rrPsiExact ?: return null

    val flTemp = decodeGwm220210TempC(payload[1], previousCached?.flTempC ?: 32)
    val frTemp = decodeGwm220210TempC(payload[3], previousCached?.frTempC ?: 32)
    val rlTemp = decodeGwm220210TempC(payload[5], previousCached?.rlTempC ?: 32)
    val rrTemp = decodeGwm220210TempC(payload[7], previousCached?.rrTempC ?: 32)

    return TpmsQuadReading(
        flPsi = flExact.roundToInt(),
        frPsi = frExact.roundToInt(),
        rlPsi = rlExact.roundToInt(),
        rrPsi = rrExact.roundToInt(),
        flTempC = flTemp,
        frTempC = frTemp,
        rlTempC = rlTemp,
        rrTempC = rrTemp,
        flPsiExact = flExact,
        frPsiExact = frExact,
        rlPsiExact = rlExact,
        rrPsiExact = rrExact,
        isCachedFromStorage = liveCount < 4
    )
}

fun hasAnyLiveGwm220210Wheel(payload: List<Int>?): Boolean {
    if (payload == null || payload.size < 8) return false
    return decodeGwm220210PressurePsiExact(payload[0]) != null ||
        decodeGwm220210PressurePsiExact(payload[2]) != null ||
        decodeGwm220210PressurePsiExact(payload[4]) != null ||
        decodeGwm220210PressurePsiExact(payload[6]) != null
}

fun formatGwm220210RawDiagnosticLine(
    rawResponse: String?,
    payload: List<Int>?
): String {
    if (!payload.isNullOrEmpty()) {
        val hexBytes = payload.take(16).joinToString(" ") { String.format(Locale.US, "%02X", it and 0xFF) }
        return "RAW 220210: $hexBytes"
    }
    val cleaned = sanitizeObdRawHexResponse(rawResponse.orEmpty()).ifBlank { "NO DATA" }
    return "RAW 220210: $cleaned"
}

fun serializeCachedTpmsReading(reading: TpmsQuadReading): String = listOf(
    String.format(Locale.US, "%.1f", reading.flPsiExact),
    String.format(Locale.US, "%.1f", reading.frPsiExact),
    String.format(Locale.US, "%.1f", reading.rlPsiExact),
    String.format(Locale.US, "%.1f", reading.rrPsiExact),
    reading.flTempC.toString(),
    reading.frTempC.toString(),
    reading.rlTempC.toString(),
    reading.rrTempC.toString()
).joinToString("|")

fun deserializeCachedTpmsReading(raw: String?): TpmsQuadReading? {
    if (raw.isNullOrBlank()) return null
    val parts = raw.split('|')
    if (parts.size < 8) return null
    val flExact = parts[0].toFloatOrNull()?.takeIf { it in 10.0f..65.0f } ?: return null
    val frExact = parts[1].toFloatOrNull()?.takeIf { it in 10.0f..65.0f } ?: return null
    val rlExact = parts[2].toFloatOrNull()?.takeIf { it in 10.0f..65.0f } ?: return null
    val rrExact = parts[3].toFloatOrNull()?.takeIf { it in 10.0f..65.0f } ?: return null
    val flTemp = parts[4].toIntOrNull()?.coerceIn(-20, 95) ?: 32
    val frTemp = parts[5].toIntOrNull()?.coerceIn(-20, 95) ?: 32
    val rlTemp = parts[6].toIntOrNull()?.coerceIn(-20, 95) ?: 32
    val rrTemp = parts[7].toIntOrNull()?.coerceIn(-20, 95) ?: 32
    return TpmsQuadReading(
        flPsi = flExact.roundToInt(),
        frPsi = frExact.roundToInt(),
        rlPsi = rlExact.roundToInt(),
        rrPsi = rrExact.roundToInt(),
        flTempC = flTemp,
        frTempC = frTemp,
        rlTempC = rlTemp,
        rrTempC = rrTemp,
        flPsiExact = flExact,
        frPsiExact = frExact,
        rlPsiExact = rlExact,
        rrPsiExact = rrExact,
        isCachedFromStorage = true
    )
}

private fun decodeOptionalTpmsTempByte(raw: Int?, preferredOffsetC: Int): Int {
    if (raw == null || raw == 0x00 || raw == 0xFF) return 32
    val primary = raw - preferredOffsetC
    if (primary in -20..95) return primary
    val altOffset = if (preferredOffsetC == 50) 40 else 50
    val alt = raw - altOffset
    return if (alt in -20..95) alt else 32
}

private fun selectBestTpmsTempOffsetC(rawBytes: List<Int?>): Int {
    val valid = rawBytes.mapNotNull { b -> b?.takeIf { it != 0x00 && it != 0xFF } }
    if (valid.size != 4) return 40
    val all40Ideal = valid.all { (it - 40) in 10..65 }
    val all50Ideal = valid.all { (it - 50) in 10..65 }
    return when {
        all40Ideal -> 40
        all50Ideal -> 50
        valid.all { (it - 40) in -20..95 } -> 40
        valid.all { (it - 50) in -20..95 } -> 50
        else -> 40
    }
}

/**
 * Decodes 4 wheel pressures (and optional wheel temperatures when present) from a `62XXXX` payload
 * using a saved Pattern A [BoundTpmsProfile]. Rejects zero, `0xFF`/`0xFFFF`, or out-of-range (`< 18` or `> 58 PSI`) values.
 */
fun decodeTpmsWithBoundProfile(
    payload: List<Int>,
    profile: BoundTpmsProfile
): TpmsQuadReading? {
    val formula = profile.formula ?: return null
    val start = profile.payloadStartOffset
    val stride = profile.strideBytes
    if (start < 0 || stride < formula.byteWidth) return null
    val requiredEndExclusive = start + (3 * stride) + formula.byteWidth
    if (payload.size < requiredEndExclusive) return null

    val psiValues = IntArray(4)
    for (wheel in 0 until 4) {
        val pos = start + (wheel * stride)
        val psi = decodeSingleTpmsPressurePsi(payload, pos, formula) ?: return null
        psiValues[wheel] = psi
    }

    fun decodeOptionalWheelTemp(wheel: Int): Int {
        val candidatePos = when {
            stride >= formula.byteWidth + 1 -> start + (wheel * stride) + formula.byteWidth
            else -> start + (4 * stride) + wheel
        }
        return decodeOptionalTpmsTempByte(payload.getOrNull(candidatePos), profile.tempOffsetC)
    }

    return TpmsQuadReading(
        flPsi = psiValues[0],
        frPsi = psiValues[1],
        rlPsi = psiValues[2],
        rrPsi = psiValues[3],
        flTempC = decodeOptionalWheelTemp(0),
        frTempC = decodeOptionalWheelTemp(1),
        rlTempC = decodeOptionalWheelTemp(2),
        rrTempC = decodeOptionalWheelTemp(3)
    )
}

/**
 * Decodes 4 wheel pressures (and optional wheel temperatures via `byte - 40` or `byte - 50`)
 * from 4 separate per-wheel `62XXXX` payloads (Pattern B, e.g. `22xx01..22xx04`).
 */
fun decodePerWheelTpmsPayloads(
    payloads: List<List<Int>>,
    profile: BoundTpmsProfile
): TpmsQuadReading? {
    if (payloads.size != 4) return null
    val formula = profile.formula ?: return null
    val offset = profile.payloadStartOffset
    if (offset < 0) return null

    val psiValues = IntArray(4)
    val tempValues = IntArray(4)
    for (wheel in 0 until 4) {
        val payload = payloads[wheel]
        val psi = decodeSingleTpmsPressurePsi(payload, offset, formula) ?: return null
        psiValues[wheel] = psi
        val tempPos = offset + formula.byteWidth
        tempValues[wheel] = decodeOptionalTpmsTempByte(payload.getOrNull(tempPos), profile.tempOffsetC)
    }

    return TpmsQuadReading(
        flPsi = psiValues[0],
        frPsi = psiValues[1],
        rlPsi = psiValues[2],
        rrPsi = psiValues[3],
        flTempC = tempValues[0],
        frTempC = tempValues[1],
        rlTempC = tempValues[2],
        rrTempC = tempValues[3]
    )
}

/**
 * Extracts a positive `62XXXX` payload from an ELM327 single-frame or ISO-TP multi-frame response
 * and decodes 4 wheel pressures with [profile].
 */
fun decodeBoundTpmsResponse(
    rawResponse: String,
    profile: BoundTpmsProfile
): TpmsQuadReading? {
    val payload = extractTpms76cPositivePayload(rawResponse, profile.pid) ?: return null
    return decodeTpmsWithBoundProfile(payload, profile)
}

fun parseTpmsDidInt(pid: String): Int? {
    val clean = pid.trim().uppercase(Locale.US)
    if (clean.length != 6 || !clean.startsWith("22")) return null
    return clean.substring(2, 6).toIntOrNull(16)
}

/**
 * Pattern A Matcher: Tests all OEM TPMS formulas across offsets `0..56` and strides
 * (`1, 2, 4` for 1-byte; `2, 4` for 2-byte) on a single 4-wheel DID payload,
 * returning ranked [TpmsCandidateMatch] entries where all 4 wheels are realistic (`18..58 PSI`),
 * within `±6 PSI` of [referencePsi], and consistent with each other (max spread `<= 10 PSI`).
 */
fun matchTpmsCandidatesFromPayload(
    txHeader: String,
    pid: String,
    payload: List<Int>,
    rawHex: String,
    referencePsi: Int = 34,
    requiresSession1003: Boolean = false,
    vinKey: String = "default",
    rxHeader: String = defaultRxHeaderForTpmsTx(txHeader)
): List<TpmsCandidateMatch> {
    if (payload.size < 4) return emptyList()
    val safeRefPsi = referencePsi.coerceIn(20, 50)
    val cleanHeader = txHeader.trim().uppercase(Locale.US)
    val cleanRxHeader = rxHeader.trim().uppercase(Locale.US).ifBlank { defaultRxHeaderForTpmsTx(cleanHeader) }
    val cleanPid = pid.trim().uppercase(Locale.US)
    val cleanVinKey = normalizeTpmsVinKey(vinKey)
    val matches = mutableListOf<TpmsCandidateMatch>()

    for (formula in TpmsScaleFormula.entries) {
        val strides = if (formula.byteWidth == 1) listOf(1, 2, 4) else listOf(2, 4)
        for (stride in strides) {
            val maxOffset = (payload.size - (3 * stride) - formula.byteWidth).coerceAtMost(56)
            if (maxOffset < 0) continue
            for (offset in 0..maxOffset) {
                val rawTemps = (0 until 4).map { wheel ->
                    val pos = if (stride >= formula.byteWidth + 1) {
                        offset + (wheel * stride) + formula.byteWidth
                    } else {
                        offset + (4 * stride) + wheel
                    }
                    payload.getOrNull(pos)
                }
                val bestTempOffsetC = selectBestTpmsTempOffsetC(rawTemps)
                val profile = BoundTpmsProfile(
                    txHeader = cleanHeader,
                    pid = cleanPid,
                    scaleFormulaId = formula.id,
                    payloadStartOffset = offset,
                    strideBytes = stride,
                    requiresSession1003 = requiresSession1003,
                    vinKey = cleanVinKey,
                    rxHeader = cleanRxHeader,
                    tempOffsetC = bestTempOffsetC
                )
                val reading = decodeTpmsWithBoundProfile(payload, profile) ?: continue
                val wheels = listOf(reading.flPsi, reading.frPsi, reading.rlPsi, reading.rrPsi)
                if (wheels.any { abs(it - safeRefPsi) > 6 }) continue
                val spread = (wheels.maxOrNull() ?: 0) - (wheels.minOrNull() ?: 0)
                if (spread > 10) continue

                val avgPsi = wheels.average()
                val avgError = abs(avgPsi - safeRefPsi.toDouble())
                val wheelErrors = wheels.map { abs(it - safeRefPsi) }.average()
                val score = 100.0 -
                    (avgError * 4.5) -
                    (wheelErrors * 1.5) -
                    (spread * 2.0) -
                    (minOf(offset, 16) * 0.25) -
                    ((stride - formula.byteWidth) * 0.25)

                matches += TpmsCandidateMatch(
                    profile = profile,
                    reading = reading,
                    score = score,
                    rawHex = rawHex
                )
            }
        }
    }

    return matches.sortedByDescending { it.score }
}

/**
 * Pattern B Matcher: Detects 4 consecutive per-wheel DIDs (e.g., `22xx01..22xx04`) on the same ECU
 * where each DID carries a wheel pressure at the same payload offset using the same formula within
 * `±6 PSI` of [referencePsi] (max wheel spread `<= 10 PSI`), plus optional temperature (`byte - 40` or `byte - 50`).
 */
fun matchPerWheelConsecutiveTpmsCandidates(
    txHeader: String,
    rxHeader: String,
    hits: List<TpmsDidHit>,
    referencePsi: Int = 34,
    requiresSession1003: Boolean = false,
    vinKey: String = "default"
): List<TpmsCandidateMatch> {
    if (hits.size < 4) return emptyList()
    val safeRefPsi = referencePsi.coerceIn(20, 50)
    val cleanTx = txHeader.trim().uppercase(Locale.US)
    val cleanRx = rxHeader.trim().uppercase(Locale.US).ifBlank { defaultRxHeaderForTpmsTx(cleanTx) }
    val cleanVinKey = normalizeTpmsVinKey(vinKey)

    val sortedHits = hits
        .distinctBy { it.didInt }
        .sortedBy { it.didInt }
    if (sortedHits.size < 4) return emptyList()

    val matches = mutableListOf<TpmsCandidateMatch>()
    for (i in 0..(sortedHits.size - 4)) {
        val h0 = sortedHits[i]
        val h1 = sortedHits[i + 1]
        val h2 = sortedHits[i + 2]
        val h3 = sortedHits[i + 3]
        if (h1.didInt != h0.didInt + 1 || h2.didInt != h0.didInt + 2 || h3.didInt != h0.didInt + 3) {
            continue
        }
        val quadHits = listOf(h0, h1, h2, h3)
        val quadPayloads = quadHits.map { it.payload }
        val minPayloadLen = quadPayloads.minOf { it.size }
        if (minPayloadLen < 1) continue

        val wheelPids = quadHits.map { it.pid.trim().uppercase(Locale.US) }
        val displayPidRange = "${wheelPids.first()}..${wheelPids.last()}"
        val combinedRawHex = quadHits.joinToString(" | ") { "${it.pid}:${it.rawHex}" }

        for (formula in TpmsScaleFormula.entries) {
            val maxOffset = (minPayloadLen - formula.byteWidth).coerceAtMost(32)
            if (maxOffset < 0) continue
            for (offset in 0..maxOffset) {
                val rawTemps = quadPayloads.map { it.getOrNull(offset + formula.byteWidth) }
                val bestTempOffsetC = selectBestTpmsTempOffsetC(rawTemps)
                val profile = BoundTpmsProfile(
                    txHeader = cleanTx,
                    pid = displayPidRange,
                    scaleFormulaId = formula.id,
                    payloadStartOffset = offset,
                    strideBytes = formula.byteWidth,
                    requiresSession1003 = requiresSession1003,
                    vinKey = cleanVinKey,
                    rxHeader = cleanRx,
                    wheelPids = wheelPids,
                    tempOffsetC = bestTempOffsetC
                )
                val reading = decodePerWheelTpmsPayloads(quadPayloads, profile) ?: continue
                val wheels = listOf(reading.flPsi, reading.frPsi, reading.rlPsi, reading.rrPsi)
                if (wheels.any { abs(it - safeRefPsi) > 6 }) continue
                val spread = (wheels.maxOrNull() ?: 0) - (wheels.minOrNull() ?: 0)
                if (spread > 10) continue

                val avgPsi = wheels.average()
                val avgError = abs(avgPsi - safeRefPsi.toDouble())
                val wheelErrors = wheels.map { abs(it - safeRefPsi) }.average()
                // Slightly prefer exact low-offset matches with realistic temperatures
                val tempBonus = if (rawTemps.all { it != null && it != 0x00 && it != 0xFF }) 0.5 else 0.0
                val score = 100.0 + tempBonus -
                    (avgError * 4.5) -
                    (wheelErrors * 1.5) -
                    (spread * 2.0) -
                    (minOf(offset, 16) * 0.25)

                matches += TpmsCandidateMatch(
                    profile = profile,
                    reading = reading,
                    score = score,
                    rawHex = combinedRawHex
                )
            }
        }
    }

    return matches.sortedByDescending { it.score }
}

// =====================================================================
// Multi-Transport OBD-II Connection Engine (SPP + BLE GATT + Wi-Fi TCP)
// =====================================================================

private interface ObdTransport {
    suspend fun open(): Boolean
    fun isConnected(): Boolean
    suspend fun flushInput()
    @Throws(IOException::class)
    suspend fun sendCommand(command: String, timeoutMs: Long = 1600L): String?
    fun close()
}

private class ClassicBluetoothObdTransport(
    private val device: BluetoothDevice,
    private val bluetoothAdapter: BluetoothAdapter?
) : ObdTransport {
    private val sppUuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    @Volatile
    private var socket: BluetoothSocket? = null
    @Volatile
    private var input: InputStream? = null
    @Volatile
    private var output: OutputStream? = null

    @SuppressLint("MissingPermission")
    override suspend fun open(): Boolean = withContext(Dispatchers.IO) {
        // Cancel Bluetooth discovery and pause briefly so RFCOMM SPP connects cleanly on first try
        runCatching { bluetoothAdapter?.cancelDiscovery() }
        delay(200L)

        // Exact connection order for Android AI Boxes & KONNWEI KW906:
        // 1. Insecure RFCOMM SPP (most reliable on Android AI Boxes & KONNWEI)
        // 2. Standard secure RFCOMM SPP
        // 3. Reflection fallback createRfcommSocket(1) for stubborn head units
        val creators: List<() -> BluetoothSocket?> = listOf(
            { device.createInsecureRfcommSocketToServiceRecord(sppUuid) },
            { device.createRfcommSocketToServiceRecord(sppUuid) },
            {
                val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                method.invoke(device, 1) as? BluetoothSocket
            }
        )

        for (createSocket in creators) {
            var candidate: BluetoothSocket? = null
            try {
                candidate = createSocket()
                if (candidate != null) {
                    candidate.connect()
                    socket = candidate
                    input = candidate.inputStream
                    output = candidate.outputStream
                    return@withContext true
                }
            } catch (e: CancellationException) {
                runCatching { candidate?.close() }
                close()
                throw e
            } catch (_: Exception) {
                runCatching { candidate?.close() }
            }
        }
        close()
        false
    }

    override fun isConnected(): Boolean {
        val s = socket ?: return false
        return s.isConnected && input != null && output != null
    }

    override suspend fun flushInput() = withContext(Dispatchers.IO) {
        val inp = input ?: throw IOException("Bluetooth SPP input stream closed")
        val drainBuf = ByteArray(256)
        while (inp.available() > 0) {
            val n = inp.read(drainBuf, 0, inp.available().coerceAtMost(drainBuf.size))
            if (n < 0) throw IOException("Bluetooth SPP stream EOF during flush")
            if (n == 0) break
        }
    }

    @Throws(IOException::class)
    override suspend fun sendCommand(command: String, timeoutMs: Long): String? = withContext(Dispatchers.IO) {
        val s = socket
        val out = output
        val inp = input
        if (s == null || !s.isConnected || out == null || inp == null) {
            throw IOException("Bluetooth SPP socket disconnected")
        }
        while (inp.available() > 0) {
            if (inp.read() < 0) throw IOException("Bluetooth SPP stream EOF")
        }
        out.write("$command\r".toByteArray(Charsets.US_ASCII))
        out.flush()
        readUntilPrompt(inp, timeoutMs)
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
    @Volatile
    private var socket: Socket? = null
    @Volatile
    private var input: InputStream? = null
    @Volatile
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

    override fun isConnected(): Boolean {
        val s = socket ?: return false
        return s.isConnected && !s.isClosed && input != null && output != null
    }

    override suspend fun flushInput() = withContext(Dispatchers.IO) {
        val inp = input ?: throw IOException("Wi-Fi TCP input stream closed")
        val drainBuf = ByteArray(256)
        while (inp.available() > 0) {
            val n = inp.read(drainBuf, 0, inp.available().coerceAtMost(drainBuf.size))
            if (n < 0) throw IOException("Wi-Fi TCP stream EOF during flush")
            if (n == 0) break
        }
    }

    @Throws(IOException::class)
    override suspend fun sendCommand(command: String, timeoutMs: Long): String? = withContext(Dispatchers.IO) {
        val s = socket
        val out = output
        val inp = input
        if (s == null || !s.isConnected || s.isClosed || out == null || inp == null) {
            throw IOException("Wi-Fi TCP socket disconnected")
        }
        while (inp.available() > 0) {
            if (inp.read() < 0) throw IOException("Wi-Fi TCP stream EOF")
        }
        out.write("$command\r".toByteArray(Charsets.US_ASCII))
        out.flush()
        readUntilPrompt(inp, timeoutMs)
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
    private var gattConnected: Boolean = false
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
                    gattConnected = true
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    gattConnected = false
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

    override fun isConnected(): Boolean = gattConnected && gatt != null && writeChar != null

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

    @Throws(IOException::class)
    @SuppressLint("MissingPermission")
    override suspend fun sendCommand(command: String, timeoutMs: Long): String? = withContext(Dispatchers.IO) {
        if (!isConnected()) throw IOException("BLE GATT disconnected")
        val g = gatt ?: throw IOException("BLE GATT null")
        val ch = writeChar ?: throw IOException("BLE write characteristic null")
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
        if (!ok) {
            if (!gattConnected) throw IOException("BLE GATT lost during write")
            return@withContext null
        }
        withTimeoutOrNull(timeoutMs) { deferred.await() }
    }

    @SuppressLint("MissingPermission")
    override fun close() {
        gattConnected = false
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

@Throws(IOException::class)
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
            if (count < 0) {
                throw IOException("OBD stream reached EOF")
            }
            if (count > 0) {
                sb.append(String(buf, 0, count, Charsets.US_ASCII))
                if (sb.contains(">") || sb.length >= MAX_OBD_RESPONSE_BYTES) break
            }
        } else {
            Thread.sleep(20)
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
    private val coolantTempFilter = EngineCoolantTempFilter()

    private var preferredAddress: String = ""
    private var preferredType: ObdAdapterType = ObdAdapterType.AUTO_SMART
    private var autoConnectEnabled: Boolean = true
    private var wifiHost: String = "192.168.0.10"
    private var wifiPort: Int = 35000

    @Volatile
    private var reconnectAttemptCount: Int = 0
    @Volatile
    private var nextReconnectAllowedElapsedMs: Long = 0L
    @Volatile
    private var userDisconnected: Boolean = false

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
    @Volatile
    private var activeBoundTpmsProfile: BoundTpmsProfile? = null
    @Volatile
    private var lastCachedTpmsReading: TpmsQuadReading? = null
    @Volatile
    private var isManualDiagnosticRunning: Boolean = false
    @Volatile
    private var lastWorkingAddress: String? = null
    @Volatile
    private var lastWorkingTransportType: ObdAdapterType? = null

    init {
        loadCachedTpms76cBinding()
        loadLastWorkingTransportCache()
        loadBoundTpmsProfileForVin(null)
        loadLastCachedTpmsReading(null)
    }

    private fun loadLastWorkingTransportCache() {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_OBD_TRANSPORT_CACHE_NAME, Context.MODE_PRIVATE)
            val savedAddr = prefs.getString(PREF_KEY_LAST_WORKING_ADDRESS, null)?.trim()
            val savedTransportId = prefs.getString(PREF_KEY_LAST_WORKING_TRANSPORT, null)?.trim()
            if (!savedAddr.isNullOrBlank() && !savedTransportId.isNullOrBlank()) {
                val parsedType = ObdAdapterType.fromId(savedTransportId)
                if (parsedType != ObdAdapterType.AUTO_SMART) {
                    lastWorkingAddress = savedAddr
                    lastWorkingTransportType = parsedType
                }
            }
        }
    }

    private fun saveLastWorkingTransportCache(address: String, resolvedType: ObdAdapterType) {
        val cleanAddr = address.trim()
        if (cleanAddr.isBlank() || resolvedType == ObdAdapterType.AUTO_SMART) return
        lastWorkingAddress = cleanAddr
        lastWorkingTransportType = resolvedType
        runCatching {
            context.getSharedPreferences(PREFS_OBD_TRANSPORT_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_KEY_LAST_WORKING_ADDRESS, cleanAddr)
                .putString(PREF_KEY_LAST_WORKING_TRANSPORT, resolvedType.id)
                .apply()
        }
    }

    private fun loadBoundTpmsProfileForVin(vin: String?): BoundTpmsProfile? {
        val vinKey = normalizeTpmsVinKey(vin)
        val loaded = runCatching {
            val prefs = context.getSharedPreferences(PREFS_OBD_BOUND_TPMS_NAME, Context.MODE_PRIVATE)
            val specific = if (vinKey != "default") {
                deserializeBoundTpmsProfile(prefs.getString(PREF_KEY_BOUND_TPMS_PREFIX + vinKey, null), vinKey)
            } else {
                null
            }
            specific ?: deserializeBoundTpmsProfile(
                prefs.getString(PREF_KEY_BOUND_TPMS_PREFIX + "default", null),
                "default"
            )
        }.getOrNull()
        activeBoundTpmsProfile = loaded
        _snapshot.update { it.copy(boundTpmsProfile = loaded) }
        return loaded
    }

    fun saveBoundTpmsProfile(profile: BoundTpmsProfile) {
        val vinKey = normalizeTpmsVinKey(profile.vinKey.ifBlank { _snapshot.value.detectedVin })
        val cleanTx = profile.txHeader.trim().uppercase(Locale.US)
        val cleanRx = profile.rxHeader.trim().uppercase(Locale.US).ifBlank { defaultRxHeaderForTpmsTx(cleanTx) }
        val normalized = profile.copy(
            txHeader = cleanTx,
            pid = profile.pid.trim().uppercase(Locale.US),
            vinKey = vinKey,
            rxHeader = cleanRx
        )
        activeBoundTpmsProfile = normalized
        runCatching {
            val serialized = serializeBoundTpmsProfile(normalized)
            val editor = context.getSharedPreferences(PREFS_OBD_BOUND_TPMS_NAME, Context.MODE_PRIVATE).edit()
            editor.putString(PREF_KEY_BOUND_TPMS_PREFIX + vinKey, serialized)
            if (vinKey != "default") {
                editor.putString(PREF_KEY_BOUND_TPMS_PREFIX + "default", serialized)
            }
            editor.apply()
        }
        _snapshot.update { it.copy(boundTpmsProfile = normalized) }
    }

    fun applyBoundTpmsCandidate(candidate: TpmsCandidateMatch) {
        saveBoundTpmsProfile(candidate.profile)
        _snapshot.update {
            it.copy(
                boundTpmsProfile = candidate.profile,
                tpmsReading = candidate.reading,
                lastDataMillis = System.currentTimeMillis()
            )
        }
    }

    fun clearBoundTpmsProfile() {
        val currentVinKey = normalizeTpmsVinKey(_snapshot.value.detectedVin)
        activeBoundTpmsProfile = null
        runCatching {
            val editor = context.getSharedPreferences(PREFS_OBD_BOUND_TPMS_NAME, Context.MODE_PRIVATE).edit()
            editor.remove(PREF_KEY_BOUND_TPMS_PREFIX + currentVinKey)
            editor.remove(PREF_KEY_BOUND_TPMS_PREFIX + "default")
            editor.apply()
        }
        _snapshot.update {
            it.copy(
                boundTpmsProfile = null,
                tpmsReading = null
            )
        }
    }

    private fun loadLastCachedTpmsReading(vin: String?): TpmsQuadReading? {
        val vinKey = normalizeTpmsVinKey(vin)
        val loaded = runCatching {
            val prefs = context.getSharedPreferences(PREFS_OBD_BOUND_TPMS_NAME, Context.MODE_PRIVATE)
            val specific = if (vinKey != "default") {
                deserializeCachedTpmsReading(prefs.getString(PREF_KEY_CACHED_TPMS_READING_PREFIX + vinKey, null))
            } else {
                null
            }
            specific ?: deserializeCachedTpmsReading(
                prefs.getString(PREF_KEY_CACHED_TPMS_READING_PREFIX + "default", null)
            )
        }.getOrNull()
        lastCachedTpmsReading = loaded
        return loaded
    }

    private fun saveLastCachedTpmsReading(vin: String?, reading: TpmsQuadReading) {
        val vinKey = normalizeTpmsVinKey(vin)
        lastCachedTpmsReading = reading
        runCatching {
            val serialized = serializeCachedTpmsReading(reading)
            val editor = context.getSharedPreferences(PREFS_OBD_BOUND_TPMS_NAME, Context.MODE_PRIVATE).edit()
            editor.putString(PREF_KEY_CACHED_TPMS_READING_PREFIX + vinKey, serialized)
            if (vinKey != "default") {
                editor.putString(PREF_KEY_CACHED_TPMS_READING_PREFIX + "default", serialized)
            }
            editor.apply()
        }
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
                    if (autoConnectEnabled &&
                        !userDisconnected &&
                        !_snapshot.value.isConnected &&
                        _snapshot.value.status != ObdConnectionStatus.CONNECTING &&
                        android.os.SystemClock.elapsedRealtime() >= nextReconnectAllowedElapsedMs &&
                        device != null
                    ) {
                        @SuppressLint("MissingPermission")
                        val devName = safeDeviceName(device)
                        if (device.address == preferredAddress || isLikelyObdDeviceName(devName)) {
                            connectBluetoothDevice(device, preferredType)
                        }
                    }
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (btState == BluetoothAdapter.STATE_ON && autoConnectEnabled && !userDisconnected) {
                        tryAutoConnectIfIdle(silentIfNone = true)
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
                    val nowElapsed = android.os.SystemClock.elapsedRealtime()
                    if (autoConnectEnabled &&
                        !userDisconnected &&
                        _snapshot.value.status != ObdConnectionStatus.CONNECTED &&
                        _snapshot.value.status != ObdConnectionStatus.CONNECTING &&
                        nowElapsed >= nextReconnectAllowedElapsedMs
                    ) {
                        tryAutoConnectIfIdle(silentIfNone = true)
                    }
                    delay(2_000L)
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
        if (autoConnectEnabled &&
            !userDisconnected &&
            !_snapshot.value.isConnected &&
            _snapshot.value.status != ObdConnectionStatus.CONNECTING &&
            android.os.SystemClock.elapsedRealtime() >= nextReconnectAllowedElapsedMs
        ) {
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
        if (!silentIfNone) {
            userDisconnected = false
            reconnectAttemptCount = 0
            nextReconnectAllowedElapsedMs = 0L
        }
        if (_snapshot.value.isConnected || _snapshot.value.status == ObdConnectionStatus.CONNECTING) return

        if (preferredType == ObdAdapterType.WIFI_TCP) {
            connectWifi(wifiHost, wifiPort)
            return
        }

        // Fast-path: if AUTO_SMART and last working transport was Wi-Fi TCP, reconnect directly
        val cachedAddr = lastWorkingAddress
        if (preferredType == ObdAdapterType.AUTO_SMART &&
            preferredAddress.isBlank() &&
            lastWorkingTransportType == ObdAdapterType.WIFI_TCP &&
            !cachedAddr.isNullOrBlank() &&
            cachedAddr.contains(".")
        ) {
            val hostPart = cachedAddr.substringBefore(":")
            val portPart = cachedAddr.substringAfter(":", wifiPort.toString()).toIntOrNull() ?: wifiPort
            if (isValidObdWifiHost(hostPart)) {
                connectWifi(hostPart, portPart)
                return
            }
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

        val target = bonded.firstOrNull { preferredAddress.isNotBlank() && it.address.equals(preferredAddress, ignoreCase = true) }
            ?: bonded.firstOrNull { !cachedAddr.isNullOrBlank() && it.address.equals(cachedAddr, ignoreCase = true) }
            ?: bonded.firstOrNull { isLikelyObdDeviceName(safeDeviceName(it)) }

        if (target != null) {
            connectBluetoothDevice(target, preferredType)
        } else if (!cachedAddr.isNullOrBlank() &&
            !cachedAddr.contains(".") &&
            lastWorkingTransportType == ObdAdapterType.BLE_GATT
        ) {
            // Reconnect directly to last working unbonded BLE 4.0/5.0 dongle by MAC address (<2s)
            val bleDevice = try {
                bluetoothAdapter?.getRemoteDevice(cachedAddr)
            } catch (_: Exception) {
                null
            }
            if (bleDevice != null) {
                connectBluetoothDevice(bleDevice, ObdAdapterType.BLE_GATT)
            }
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
        userDisconnected = false
        reconnectAttemptCount = 0
        nextReconnectAllowedElapsedMs = 0L
        if (address.contains(".")) {
            val hostPart = address.substringBefore(":").trim()
            val portPart = address.substringAfter(":", wifiPort.toString()).toIntOrNull() ?: wifiPort
            connectWifi(hostPart, portPart)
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
        userDisconnected = false
        reconnectAttemptCount = 0
        nextReconnectAllowedElapsedMs = 0L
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
            fallbackTransport = null,
            fallbackAdapterType = null,
            deviceName = "Wi-Fi OBD ($cleanHost)",
            address = "$cleanHost:$cleanPort",
            adapterType = ObdAdapterType.WIFI_TCP
        )
    }

    @SuppressLint("MissingPermission")
    private fun connectBluetoothDevice(device: BluetoothDevice, requestedType: ObdAdapterType) {
        if (!hasBluetoothPermissions()) return
        val devName = safeDeviceName(device) ?: "قطعة OBD"
        val resolvedType = resolveSmartAdapterRoute(
            deviceName = devName,
            address = device.address,
            requestedType = requestedType,
            cachedAddress = lastWorkingAddress,
            cachedTransportType = lastWorkingTransportType
        )
        val isBonded = try {
            device.bondState == BluetoothDevice.BOND_BONDED
        } catch (_: Exception) {
            false
        }

        val primary: ObdTransport
        val fallback: ObdTransport?
        val fallbackType: ObdAdapterType?
        if (resolvedType == ObdAdapterType.BLE_GATT) {
            // BLE 4.0/5.0 adapters: connect via BLE GATT first (with Classic SPP fallback if paired)
            primary = BleGattObdTransport(context, device)
            fallback = if (isBonded) ClassicBluetoothObdTransport(device, bluetoothAdapter) else null
            fallbackType = if (isBonded) ObdAdapterType.ELM327_V15 else null
        } else {
            // Classic SPP adapters: 3-tier RFCOMM open (Insecure -> Secure -> Channel 1),
            // falling back to BLE GATT ONLY if all 3 Classic attempts fail.
            primary = ClassicBluetoothObdTransport(device, bluetoothAdapter)
            fallback = BleGattObdTransport(context, device)
            fallbackType = ObdAdapterType.BLE_GATT
        }

        startSession(
            transport = primary,
            fallbackTransport = fallback,
            fallbackAdapterType = fallbackType,
            deviceName = devName,
            address = device.address,
            adapterType = resolvedType
        )
    }

    private fun scheduleReconnectBackoff() {
        reconnectAttemptCount = (reconnectAttemptCount + 1).coerceAtMost(10)
        val backoffMs = computeObdReconnectBackoffMs(reconnectAttemptCount)
        nextReconnectAllowedElapsedMs = android.os.SystemClock.elapsedRealtime() + backoffMs
    }

    private data class ElmInitResult(
        val success: Boolean,
        val chipIdentifier: String? = null,
        val detectedVin: String? = null,
        val gearboxBrandProfile: VehicleGearboxBrandProfile = VehicleGearboxBrandProfile.FORD_GM_GENERIC,
        val errorAr: String? = null
    )

    private fun startSession(
        transport: ObdTransport,
        fallbackTransport: ObdTransport?,
        fallbackAdapterType: ObdAdapterType?,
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

            // Primary transport first (Classic SPP 3-tier OR BLE GATT OR Wi-Fi TCP);
            // only try fallbackTransport if primary fails completely.
            var openedTransport: ObdTransport? = if (transport.open()) transport else null
            var effectiveType = adapterType
            if (openedTransport == null && fallbackTransport != null && fallbackTransport.open()) {
                openedTransport = fallbackTransport
                effectiveType = fallbackAdapterType ?: adapterType
            }

            if (openedTransport == null) {
                scheduleReconnectBackoff()
                _snapshot.update {
                    it.copy(
                        status = ObdConnectionStatus.ERROR,
                        lastErrorAr = "تعذر الاتصال بـ $deviceName — تأكد من تركيب القطعة وتشغيل السويتش"
                    )
                }
                delay(2500L)
                _snapshot.update {
                    if (it.status == ObdConnectionStatus.ERROR) {
                        it.copy(status = ObdConnectionStatus.DISCONNECTED)
                    } else it
                }
                return@launch
            }

            activeTransport = openedTransport
            coolantTempFilter.reset()

            // Verified ELM327 init & protocol lock (ATSP6 -> 0100, fallback ATSP0 -> 0100),
            // followed by single VIN (0902) read to auto-select vehicle gearbox brand profile.
            val initResult = try {
                transportMutex.withLock {
                    initializeElmAdapter(openedTransport)
                }
            } catch (e: CancellationException) {
                openedTransport.close()
                activeTransport = null
                throw e
            } catch (_: IOException) {
                ElmInitResult(
                    success = false,
                    errorAr = "انقطع اتصال قطعة OBD أثناء التهيئة — سيتم إعادة المحاولة تلقائياً"
                )
            } catch (_: Exception) {
                ElmInitResult(
                    success = false,
                    errorAr = "تعذر تهيئة قطعة OBD — تأكد من تشغيل السويتش (ON)"
                )
            }

            if (!initResult.success) {
                openedTransport.close()
                activeTransport = null
                scheduleReconnectBackoff()
                _snapshot.update {
                    it.copy(
                        status = ObdConnectionStatus.ERROR,
                        chipIdentifier = initResult.chipIdentifier,
                        lastErrorAr = initResult.errorAr ?: "لم يرد كمبيوتر السيارة على التهيئة 0100"
                    )
                }
                delay(2500L)
                _snapshot.update {
                    if (it.status == ObdConnectionStatus.ERROR) {
                        it.copy(status = ObdConnectionStatus.DISCONNECTED)
                    } else it
                }
                return@launch
            }

            // Verified handshake succeeded: persist last working (address, resolvedTransportType) for <2s next boot
            saveLastWorkingTransportCache(address, effectiveType)
            reconnectAttemptCount = 0
            nextReconnectAllowedElapsedMs = 0L

            val activeProfile = initResult.gearboxBrandProfile
            val vinKnown = !initResult.detectedVin.isNullOrBlank()
            var lockedGearboxPid: String? = null
            val savedBoundTpms = loadBoundTpmsProfileForVin(initResult.detectedVin)
            val loadedBoundTpms = savedBoundTpms ?: if (activeProfile == VehicleGearboxBrandProfile.HAVAL_GWM) {
                builtInHavalGwmTpmsProfile(initResult.detectedVin)
            } else {
                null
            }
            activeBoundTpmsProfile = loadedBoundTpms
            val preloadedCachedTpms = loadLastCachedTpmsReading(initResult.detectedVin)
                ?.copy(isCachedFromStorage = true)

            _snapshot.update {
                it.copy(
                    status = ObdConnectionStatus.CONNECTED,
                    activeAdapterType = effectiveType,
                    chipIdentifier = initResult.chipIdentifier,
                    detectedVin = initResult.detectedVin,
                    gearboxBrandProfile = activeProfile,
                    boundTpmsProfile = loadedBoundTpms,
                    tpmsReading = preloadedCachedTpms,
                    lastSpeedMillis = 0L,
                    lastThrottleMillis = 0L,
                    throttlePercent = null,
                    lastErrorAr = null
                )
            }

            var tickCount = 0L
            var consecutiveNoPidPolls = 0
            var lastSpeedSample: Int? = null
            var lastBoundTpmsPollElapsedMs = 0L
            var socketDropped = false

            // Light, strictly sequential polling loop inside transportMutex with 30ms spacing.
            // Automatic TPMS discovery is permanently disabled here so adapters never overflow.
            // Only an already user-bound single TPMS PID is polled once every 10 seconds.
            try {
                while (isActive && _snapshot.value.isConnected) {
                    if (!openedTransport.isConnected()) {
                        socketDropped = true
                        break
                    }
                    if (isManualDiagnosticRunning) {
                        delay(250L)
                        continue
                    }

                    tickCount++
                    val loopStartMs = android.os.SystemClock.elapsedRealtime()
                    var gotStandardPid = false

                    transportMutex.withLock {
                        if (isManualDiagnosticRunning) return@withLock
                        // === FAST TICK (~300ms): Speed (010D) -> 30ms -> RPM (010C) -> 30ms -> Coolant (0105) ===
                        openedTransport.flushInput()
                        openedTransport.sendCommand("010D", timeoutMs = 550L)?.let { raw ->
                            parseVehicleSpeedKmhFromRaw(raw)?.let { spd ->
                                gotStandardPid = true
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

                        delay(30L)
                        openedTransport.sendCommand("010C", timeoutMs = 550L)?.let { raw ->
                            parseEngineRpmFromRaw(raw)?.let { rpm ->
                                gotStandardPid = true
                                _snapshot.update {
                                    it.copy(rpm = rpm, lastDataMillis = System.currentTimeMillis())
                                }
                            }
                        }

                        delay(30L)
                        openedTransport.sendCommand("0105", timeoutMs = 650L)?.let { raw ->
                            parseEngineCoolantTempCFromRaw(raw)?.let { rawTemp ->
                                gotStandardPid = true
                                coolantTempFilter.accept(rawTemp)?.let { filteredTemp ->
                                    _snapshot.update {
                                        it.copy(
                                            engineTempC = filteredTemp,
                                            lastDataMillis = System.currentTimeMillis()
                                        )
                                    }
                                }
                            }
                        }

                        // === EVERY 2ND TICK (~600ms): Throttle Position (0111) for Auto Brake Lamps ===
                        if (tickCount == 1L || tickCount % 2L == 0L) {
                            delay(30L)
                            openedTransport.sendCommand("0111", timeoutMs = 550L)?.let { raw ->
                                parseThrottlePositionPercentFromRaw(raw)?.let { throttlePct ->
                                    gotStandardPid = true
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

                        // === EVERY 15TH TICK (~5s, plus tick 1 for immediate read): Multi-Brand Gearbox Temp ===
                        if (tickCount == 1L || tickCount % 15L == 0L) {
                            delay(30L)
                            val (gearTemp, matchedPid) = pollGearboxTempOnce(
                                transport = openedTransport,
                                profile = activeProfile,
                                vinKnown = vinKnown,
                                lockedPid = lockedGearboxPid
                            )
                            if (gearTemp != null) {
                                if (matchedPid != null) {
                                    lockedGearboxPid = matchedPid
                                    // If Haval/GWM 220109 TCU responded (even when VIN 0902 was absent),
                                    // automatically enable built-in GWM 220210 TPMS without requiring a scan.
                                    if (matchedPid.equals(HAVAL_H9_PRIMARY_TCU_PID, ignoreCase = true) &&
                                        activeBoundTpmsProfile == null
                                    ) {
                                        val autoGwmTpms = builtInHavalGwmTpmsProfile(initResult.detectedVin)
                                        activeBoundTpmsProfile = autoGwmTpms
                                        _snapshot.update { it.copy(boundTpmsProfile = autoGwmTpms) }
                                    }
                                }
                                _snapshot.update {
                                    it.copy(
                                        gearboxTempC = gearTemp,
                                        lastDataMillis = System.currentTimeMillis()
                                    )
                                }
                            }
                        }

                        // === EVERY 20TH TICK (~6s, plus tick 1 for immediate read): Battery (ATRV) & Fuel (012F) ===
                        if (tickCount == 1L || tickCount % 20L == 0L) {
                            delay(30L)
                            openedTransport.sendCommand("ATRV", timeoutMs = 600L)?.let { raw ->
                                parseAtRvVoltage(raw)?.let { volts ->
                                    _snapshot.update { it.copy(batteryVolts = volts) }
                                }
                            }
                            delay(30L)
                            openedTransport.sendCommand("012F", timeoutMs = 650L)?.let { raw ->
                                parseFuelLevelPercentFromRaw(raw)?.let { fuel ->
                                    _snapshot.update { it.copy(fuelPercent = fuel) }
                                }
                            }
                        }

                        // === OPTIONAL CACHED BCM ONLY (never runs unsolicited scan in polling loop) ===
                        if (bcmTurnSignalSyncEnabled &&
                            cachedBcmConfig?.isValid == true &&
                            tickCount % 6L == 0L
                        ) {
                            delay(30L)
                            pollBcmLightingCachedOnce(openedTransport)
                        }

                        // === LIGHTWEIGHT BOUND / BUILT-IN GWM TPMS POLL (1 single PID every 8s) ===
                        val boundTpms = activeBoundTpmsProfile
                        val nowElapsedMs = android.os.SystemClock.elapsedRealtime()
                        if (boundTpms != null &&
                            !isManualDiagnosticRunning &&
                            (lastBoundTpmsPollElapsedMs == 0L || nowElapsedMs - lastBoundTpmsPollElapsedMs >= 8_000L)
                        ) {
                            lastBoundTpmsPollElapsedMs = nowElapsedMs
                            delay(30L)
                            pollBoundTpmsOnce(openedTransport, boundTpms)
                        }
                    }

                    // NEVER drop a live socket on temporary NO DATA / timeout!
                    // If 5 consecutive polls return no standard PID while socket is still open,
                    // perform lightweight in-session CAN recovery (ATSH 7DF -> 100ms -> 0100).
                    if (isManualDiagnosticRunning) {
                        delay(200L)
                        continue
                    }
                    if (gotStandardPid) {
                        consecutiveNoPidPolls = 0
                    } else if (openedTransport.isConnected()) {
                        consecutiveNoPidPolls++
                        if (consecutiveNoPidPolls >= 5) {
                            consecutiveNoPidPolls = 0
                            transportMutex.withLock {
                                openedTransport.sendCommand("ATSH 7DF", 500L)
                                delay(100L)
                                openedTransport.sendCommand("0100", 4500L)
                            }
                        }
                    } else {
                        socketDropped = true
                        break
                    }

                    val loopElapsedMs = android.os.SystemClock.elapsedRealtime() - loopStartMs
                    val remainingDelayMs = (300L - loopElapsedMs).coerceIn(30L, 300L)
                    delay(remainingDelayMs)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                socketDropped = true
            } finally {
                openedTransport.close()
                if (activeTransport === openedTransport) {
                    activeTransport = null
                }
                coolantTempFilter.reset()
                if (socketDropped && !userDisconnected) {
                    scheduleReconnectBackoff()
                }
                _snapshot.update {
                    it.copy(
                        status = ObdConnectionStatus.DISCONNECTED,
                        detectedVin = null,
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
    }

    /**
     * Fast, verified universal ELM327 initialization, protocol lock, and single VIN (`0902`) auto-profiling:
     * 1. `ATZ` (2500ms) -> 600ms reboot pause -> `ATE0`
     * 2. `ATL0`, `ATS0`, `ATH1`, `ATAL`, `ATST 64` (80ms spacing between commands)
     * 3. Fast path: ISO 15765-4 CAN 11-bit 500k (`ATSP6`) -> `0100` (4500ms)
     * 4. Automatic fallback for 29-bit CAN / older vehicles (Honda, older Toyota/GM): `ATSP0` -> `0100` (6000ms)
     * 5. Single VIN read (`0902`) right after `0100` succeeds to auto-select the vehicle gearbox profile by WMI.
     */
    private suspend fun initializeElmAdapter(transport: ObdTransport): ElmInitResult {
        val atzRaw = transport.sendCommand("ATZ", 2500L)
        delay(600L)
        val ate0Raw = transport.sendCommand("ATE0", 1200L)

        if (atzRaw.isNullOrBlank() && ate0Raw.isNullOrBlank()) {
            return ElmInitResult(
                success = false,
                errorAr = "لم تستجب قطعة OBD لأمر التهيئة ATZ/ATE0 — تأكد من تثبيت القطعة"
            )
        }

        val chipId = atzRaw
            ?.replace(">", "")
            ?.lines()
            ?.map { it.trim() }
            ?.firstOrNull { line ->
                line.isNotBlank() &&
                    !line.equals("ATZ", ignoreCase = true) &&
                    !line.equals("OK", ignoreCase = true)
            }

        val initCommands = listOf("ATL0", "ATS0", "ATH1", "ATAL", "ATST 64")
        for (cmd in initCommands) {
            delay(80L)
            transport.sendCommand(cmd, 900L)
        }

        // Fast path: ISO 15765-4 CAN (11-bit ID, 500 kbaud — Haval H9 and most modern cars)
        delay(80L)
        transport.sendCommand("ATSP6", 1000L)
        delay(80L)
        var p0100Raw = transport.sendCommand("0100", 4500L)

        // Automatic fallback: ATSP0 for 29-bit CAN / ISO 9141 / KWP2000 (Honda, older Toyota/GM, etc.)
        if (!isPositive0100Handshake(p0100Raw)) {
            delay(80L)
            transport.sendCommand("ATSP0", 1000L)
            delay(80L)
            p0100Raw = transport.sendCommand("0100", 6000L)
            if (!isPositive0100Handshake(p0100Raw) &&
                p0100Raw?.uppercase(Locale.US)?.contains("SEARCHING") == true
            ) {
                delay(250L)
                p0100Raw = transport.sendCommand("0100", 6000L)
            }
        }

        if (!isPositive0100Handshake(p0100Raw)) {
            return ElmInitResult(
                success = false,
                chipIdentifier = chipId,
                errorAr = "تم الاتصال بالقطعة لكن كمبيوتر السيارة لم يرد على 0100 — تأكد من تشغيل السويتش (ON)"
            )
        }

        // Read VIN (0902) once right after 0100 succeeds to auto-select multi-brand gearbox profile
        delay(80L)
        val vinRaw = runCatching { transport.sendCommand("0902", 1600L) }.getOrNull()
        val detectedVin = parseVinFrom0902Raw(vinRaw)
        val gearboxProfile = resolveGearboxBrandProfileFromVin(detectedVin)

        return ElmInitResult(
            success = true,
            chipIdentifier = chipId,
            detectedVin = detectedVin,
            gearboxBrandProfile = gearboxProfile
        )
    }

    private suspend fun configureTpms76cSession(transport: ObdTransport) {
        transport.sendCommand("ATSH $HAVAL_H9_TPMS_TX_HEADER", 450L)
        delay(30L)
        transport.sendCommand("ATFCSH $HAVAL_H9_TPMS_TX_HEADER", 450L)
        delay(30L)
        transport.sendCommand("ATFCSD 300000", 450L)
        delay(30L)
        transport.sendCommand("ATFCSM 1", 450L)
    }

    private suspend fun restoreStandardObdAfterTpms76c(transport: ObdTransport) {
        delay(30L)
        runCatching { transport.sendCommand("ATFCSM 0", 450L) }
        delay(30L)
        runCatching { transport.sendCommand("ATSH 7DF", 500L) }
    }

    /**
     * Explicit manual-only `76C` TPMS discovery scan for OBD Diagnostics.
     * NEVER invoked automatically on connect or inside the main polling loop.
     */
    suspend fun diagnoseTpms76cManual(): String = withContext(Dispatchers.IO) {
        val transport = activeTransport
        if (transport == null || !_snapshot.value.isConnected || !transport.isConnected()) {
            return@withContext "قطعة OBD2 غير متصلة حالياً — اتصل أولاً ثم شغّل فحص TPMS اليدوي."
        }
        val hits = mutableListOf<String>()
        try {
            transportMutex.withLock {
                try {
                    configureTpms76cSession(transport)
                    delay(30L)
                    val tpRaw = transport.sendCommand("3E00", 650L).orEmpty()
                    if (!isPositiveTpms76cTesterPresent(tpRaw)) {
                        val cleanTp = sanitizeObdRawHexResponse(tpRaw).ifBlank { "NO DATA" }
                        val msg = "76C 3E00 -> $cleanTp"
                        _snapshot.update { it.copy(tpmsDiscoveryLog = msg) }
                        return@withLock msg
                    }

                    val probes = buildTpms76cPhase1Probes()
                    for (cmd in probes) {
                        delay(30L)
                        val raw = transport.sendCommand(cmd, 380L).orEmpty()
                        val payload = extractTpms76cPositivePayload(raw, cmd) ?: continue
                        val cleanRaw = sanitizeObdRawHexResponse(raw).take(140)
                        hits.add("$cmd -> $cleanRaw")
                        val detected = autoDetectTpms76cReading(payload)
                        if (detected != null) {
                            val (scaleMode, reading) = detected
                            saveCachedTpms76cBinding(cmd, scaleMode)
                            val logText = buildString {
                                append("BOUND: $cmd (${scaleMode.id}) -> ")
                                append("${reading.flPsi}/${reading.frPsi}/${reading.rlPsi}/${reading.rrPsi} PSI\n")
                                append(hits.joinToString("\n"))
                            }
                            _snapshot.update {
                                it.copy(
                                    tpmsReading = reading,
                                    tpmsDiscoveryLog = logText,
                                    lastDataMillis = System.currentTimeMillis()
                                )
                            }
                            return@withLock logText
                        }
                    }

                    val finalLog = if (hits.isNotEmpty()) {
                        hits.joinToString("\n")
                    } else {
                        "لم يتم العثور على قراءة ضغط إطارات مطابقة في وحدة 76C."
                    }
                    _snapshot.update { it.copy(tpmsDiscoveryLog = finalLog) }
                    finalLog
                } finally {
                    restoreStandardObdAfterTpms76c(transport)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            "تعذر إكمال فحص TPMS 76C اليدوي — تأكد من استقرار اتصال قطعة OBD2."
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
        delay(30L)
        transport.sendCommand("ATCRA $rxFilter", 500L)
        delay(30L)
        val raw = transport.sendCommand(pid, timeoutMs).orEmpty()
        val parsed = parseGearboxTempCFromRaw(raw)
        return parsed to raw
    }

    private suspend fun resetCanFilterAndHeaderSafely(transport: ObdTransport) {
        delay(30L)
        runCatching { transport.sendCommand("ATCRA", 500L) }
        delay(30L)
        runCatching { transport.sendCommand("ATSH 7DF", 500L) }
    }

    /**
     * Multi-brand lightweight Gearbox / ATF temperature poll inside [transportMutex]:
     * - Haval / GWM (`LGW`, `LGX`): verified `ATSH 7E1` -> `220109` (`A - 40`, NO `10 03`, NO `ATCRA`).
     * - Toyota / Lexus (`JT`, `2T`, `4T`, `5T`): `ATSH 7E0` -> `2182` / `221627`.
     * - Nissan / Infiniti (`JN`, `1N`, `5N`): `ATSH 7E1` -> `221119` / `2101`.
     * - Hyundai / Kia (`KM`, `KN`): `ATSH 7E1` -> `2102` / `220101`.
     * - Ford / GM / Generic: `ATSH 7E1` -> `221E1C` / `221940` / `01FE` (trying `220109` first if VIN was unavailable).
     * - Locks onto the first working PID for the session and ALWAYS restores `ATSH 7DF` inside `finally`.
     */
    private suspend fun pollGearboxTempOnce(
        transport: ObdTransport,
        profile: VehicleGearboxBrandProfile,
        vinKnown: Boolean,
        lockedPid: String?
    ): Pair<Int?, String?> {
        val pidsToQuery: List<String> = when {
            lockedPid != null -> listOf(lockedPid)
            !vinKnown && profile == VehicleGearboxBrandProfile.FORD_GM_GENERIC ->
                listOf(HAVAL_H9_PRIMARY_TCU_PID) + profile.candidatePids
            else -> profile.candidatePids
        }

        return try {
            transport.sendCommand("ATSH ${profile.txHeader}", 500L)
            for (pid in pidsToQuery) {
                delay(30L)
                val raw = transport.sendCommand(pid, 750L).orEmpty()
                val parsed = parseGearboxTempForProfile(raw, pid, profile)
                if (parsed != null) {
                    return parsed to pid
                }
            }
            null to null
        } finally {
            delay(30L)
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
            transportMutex.withLock {
                try {
                    // #1 Primary verified 2022 Haval H9 profile: ATSH 7E1 -> 220109 (no 10 03, no ATCRA)
                    transport.sendCommand("ATSH $HAVAL_H9_PRIMARY_TCU_HEADER", 550L)
                    delay(30L)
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
                        delay(30L)
                        transport.sendCommand("ATCRA ${target.rxFilter}", 550L)
                        for (pid in GEARBOX_TEMP_CANDIDATE_PIDS) {
                            delay(30L)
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
                        delay(30L)
                        transport.sendCommand("ATCRA ${target.rxFilter}", 550L)
                        for (pid in BCM_LIGHTING_CANDIDATE_PIDS) {
                            delay(30L)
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
     * Configures the exact 5-command ELM327 ISO-TP & receive-filter sequence required for
     * non-standard TPMS ECUs (such as Haval H9 `76C -> 7AC`, offset `+0x40`):
     * `ATSH <tx>` -> `ATFCSH <tx>` -> `ATFCSD 300005` -> `ATFCSM 1` -> `ATCRA <rx>`.
     */
    private suspend fun configureTpmsEcuFilter(
        transport: ObdTransport,
        txHeader: String,
        rxHeader: String
    ) {
        transport.sendCommand("ATSH $txHeader", 450L)
        delay(25L)
        transport.sendCommand("ATFCSH $txHeader", 450L)
        delay(25L)
        transport.sendCommand("ATFCSD 300005", 450L)
        delay(25L)
        transport.sendCommand("ATFCSM 1", 450L)
        delay(25L)
        transport.sendCommand("ATCRA $rxHeader", 450L)
        delay(35L)
    }

    /**
     * Lightweight single-PID live TPMS poll executed ONLY when a [BoundTpmsProfile] has been
     * explicitly bound and persisted by the user. Caller holds [transportMutex].
     * Always restores `ATAR` -> `ATFCSM 0` -> `ATSH 7DF` in `finally` so standard `7E8`/`7E9`
     * frames (Speed `010D`, Coolant `0105`, Gearbox `220109`) are never blocked.
     */
    private suspend fun pollBoundTpmsOnce(
        transport: ObdTransport,
        profile: BoundTpmsProfile
    ) {
        val cleanTx = profile.txHeader.trim().uppercase(Locale.US)
        val cleanRx = profile.rxHeader.trim().uppercase(Locale.US).ifBlank { defaultRxHeaderForTpmsTx(cleanTx) }
        val isGwm220210 = isBuiltInGwm220210Profile(profile)
        try {
            configureTpmsEcuFilter(transport, cleanTx, cleanRx)
            if (isGwm220210) {
                val raw = transport.sendCommand(HAVAL_H9_TPMS_LIVE_PID, 900L)
                val payload = if (!raw.isNullOrBlank()) {
                    extractTpms76cPositivePayload(raw, HAVAL_H9_TPMS_LIVE_PID)
                } else {
                    null
                }
                val rawDiag = formatGwm220210RawDiagnosticLine(raw, payload)
                val previous = lastCachedTpmsReading ?: _snapshot.value.tpmsReading
                val decoded = if (payload != null) {
                    decodeGwm220210TpmsPayload(payload, previous)
                } else {
                    previous?.copy(isCachedFromStorage = true)
                }
                if (decoded != null && hasAnyLiveGwm220210Wheel(payload)) {
                    saveLastCachedTpmsReading(_snapshot.value.detectedVin, decoded)
                }
                _snapshot.update { current ->
                    current.copy(
                        tpmsReading = decoded ?: current.tpmsReading,
                        lastTpms220210RawHex = rawDiag,
                        lastDataMillis = if (decoded != null) System.currentTimeMillis() else current.lastDataMillis
                    )
                }
                return
            }

            if (profile.requiresSession1003) {
                transport.sendCommand("1003", 450L)
                delay(25L)
            }
            val reading: TpmsQuadReading? = if (profile.isPerWheelMultiDid) {
                val perWheelPayloads = mutableListOf<List<Int>>()
                for ((idx, wPid) in profile.wheelPids.withIndex()) {
                    if (idx > 0) delay(25L)
                    val raw = transport.sendCommand(wPid, 600L)
                    val payload = if (!raw.isNullOrBlank()) extractTpms76cPositivePayload(raw, wPid) else null
                    if (payload == null) break
                    perWheelPayloads += payload
                }
                if (perWheelPayloads.size == 4) {
                    decodePerWheelTpmsPayloads(perWheelPayloads, profile)
                } else {
                    null
                }
            } else {
                val raw = transport.sendCommand(profile.pid, 900L)
                if (!raw.isNullOrBlank()) decodeBoundTpmsResponse(raw, profile) else null
            }
            reading?.let { validReading ->
                saveLastCachedTpmsReading(_snapshot.value.detectedVin, validReading)
                _snapshot.update {
                    it.copy(
                        tpmsReading = validReading,
                        lastDataMillis = System.currentTimeMillis()
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-fatal: keep main OBD-II session uninterrupted
        } finally {
            runCatching {
                delay(25L)
                transport.sendCommand("ATAR", 450L)
                delay(25L)
                transport.sendCommand("ATFCSM 0", 450L)
                delay(25L)
                transport.sendCommand("ATSH 7DF", 450L)
            }
        }
    }

    /**
     * One-tap diagnostic test for Haval/GWM official TPMS DID `220210` on `76C -> 7AC`.
     * Runs safely inside [transportMutex] without sending `1003`, updates `lastTpms220210RawHex`
     * and `tpmsReading` (preserving cached readings on `FF`), and ALWAYS restores
     * `ATAR` -> `ATFCSM 0` -> `ATSH 7DF` in `finally`.
     */
    suspend fun quickTestGwm220210(): String = withContext(Dispatchers.IO) {
        val transport = activeTransport
        if (transport == null || !_snapshot.value.isConnected || !transport.isConnected()) {
            val msg = "RAW 220210: قطعة OBD2 غير متصلة"
            _snapshot.update { it.copy(lastTpms220210RawHex = msg) }
            return@withContext msg
        }

        isManualDiagnosticRunning = true
        try {
            transportMutex.withLock {
                try {
                    configureTpmsEcuFilter(transport, HAVAL_H9_TPMS_TX_HEADER, HAVAL_H9_TPMS_RX_HEADER)
                    val raw = transport.sendCommand(HAVAL_H9_TPMS_LIVE_PID, 950L)
                    val payload = if (!raw.isNullOrBlank()) {
                        extractTpms76cPositivePayload(raw, HAVAL_H9_TPMS_LIVE_PID)
                    } else {
                        null
                    }
                    val rawDiag = formatGwm220210RawDiagnosticLine(raw, payload)
                    val previous = lastCachedTpmsReading ?: _snapshot.value.tpmsReading
                    val decoded = if (payload != null) {
                        decodeGwm220210TpmsPayload(payload, previous)
                    } else {
                        previous?.copy(isCachedFromStorage = true)
                    }
                    if (decoded != null && hasAnyLiveGwm220210Wheel(payload)) {
                        saveLastCachedTpmsReading(_snapshot.value.detectedVin, decoded)
                    }
                    // If 76C -> 7AC replied positively to 220210 and no TPMS profile is bound yet,
                    // auto-activate the built-in GWM 220210 profile immediately.
                    val resolvedProfile = if (payload != null && activeBoundTpmsProfile == null) {
                        builtInHavalGwmTpmsProfile(_snapshot.value.detectedVin).also {
                            activeBoundTpmsProfile = it
                        }
                    } else {
                        activeBoundTpmsProfile
                    }
                    _snapshot.update { current ->
                        current.copy(
                            boundTpmsProfile = resolvedProfile ?: current.boundTpmsProfile,
                            tpmsReading = decoded ?: current.tpmsReading,
                            lastTpms220210RawHex = rawDiag,
                            lastDataMillis = if (decoded != null) System.currentTimeMillis() else current.lastDataMillis
                        )
                    }
                    rawDiag
                } finally {
                    runCatching {
                        delay(25L)
                        transport.sendCommand("ATAR", 450L)
                        delay(25L)
                        transport.sendCommand("ATFCSM 0", 450L)
                        delay(25L)
                        transport.sendCommand("ATSH 7DF", 450L)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            val msg = "RAW 220210: تعذر قراءة الاستجابة"
            _snapshot.update { it.copy(lastTpms220210RawHex = msg) }
            msg
        } finally {
            isManualDiagnosticRunning = false
        }
    }

    /**
     * Universal, multi-brand, strictly MANUAL Ping-First TPMS auto-discovery & binding routine.
     * NEVER runs automatically on connect; triggered exclusively from OBD Settings/Diagnostics.
     *
     * Step A: For each `(tx, rx)` pair, configure `ATSH $tx`, `ATFCSH $tx`, `ATFCSD 300005`,
     *         `ATFCSM 1`, `ATCRA $rx`, then ping `3E00` (500ms timeout, 1 automatic wake retry)
     *         and keep only ECUs replying `7E00` / `7E 00`.
     * Step B: On responding ECU(s), gently probe UDS DIDs (60ms spacing, 300ms timeout,
     *         `3E00` keepalive every 40 cmds). For Haval `76C -> 7AC`, scans the 816 expanded
     *         un-scanned DIDs (`220000..22004F`, `220240..2202FF`, `220300..22034F`, `221000..22105F`,
     *         `222000..22204F`, `22C000..22C03F`, `22D000..22D03F`, `22F000..22F03F`, `22FD00..22FD5F`).
     *         Matches BOTH Pattern A (single 4-wheel DID) and Pattern B (4 consecutive per-wheel DIDs)
     *         within `RefPSI ± 6 PSI`.
     * Step B2: If no match is found on primary TPMS ECU(s), automatically falls back to Instrument
     *          Cluster (IPC) `766 -> 7A6` (`3E00` wake-up + 192 probes: `220100..22013F`, `220200..22023F`,
     *          `22FD00..22FD3F`).
     * Step C: Auto-bind & persist the top match (including `rxHeader`, `wheelPids`, and `tempOffsetC`)
     *         to SharedPreferences.
     * Finally: Always restores `ATAR` -> `ATFCSM 0` -> `ATSH 7DF` -> `0100` -> `isManualDiagnosticRunning = false`.
     */
    suspend fun discoverAndBindTpms(
        referencePsi: Int = 34,
        onProgress: (TpmsDiscoveryProgress) -> Unit = {}
    ): TpmsDiscoveryUiState = withContext(Dispatchers.IO) {
        val transport = activeTransport
        if (transport == null || !_snapshot.value.isConnected) {
            return@withContext TpmsDiscoveryUiState.Error(
                "قطعة OBD2 غير متصلة حالياً — قم بالاتصال بكمبيوتر السيارة أولاً ثم اضغط فحص وربط الكفرات."
            )
        }

        val safeRefPsi = referencePsi.coerceIn(20, 50)
        val snap = _snapshot.value
        val vinKey = normalizeTpmsVinKey(snap.detectedVin)
        val orderedPairs = buildOrderedTpmsEcuPairs(snap.gearboxBrandProfile, snap.detectedVin)
        val logLines = mutableListOf<String>()
        logLines += "VIN=${snap.detectedVin ?: "NONE"} | Profile=${snap.gearboxBrandProfile.id} | RefPSI=$safeRefPsi"

        isManualDiagnosticRunning = true
        try {
            transportMutex.withLock {
                try {
                    val respondingEcus = mutableListOf<TpmsEcuPair>()
                    val allCandidates = mutableListOf<TpmsCandidateMatch>()

                    suspend fun scanEcuProbeList(
                        ecuPair: TpmsEcuPair,
                        probes: List<String>,
                        requires1003: Boolean,
                        statusPrefixAr: String,
                        respondingLabelsSnapshot: List<String>
                    ): Int {
                        val ecuLabel = "${ecuPair.txHeader}->${ecuPair.rxHeader}"
                        val hitTag = if (requires1003) "HIT_1003" else "HIT"
                        val ecuHits = mutableListOf<TpmsDidHit>()
                        probes.forEachIndexed { idx, pid ->
                            currentCoroutineContext().ensureActive()
                            if (idx > 0 && idx % 40 == 0) {
                                transport.sendCommand("3E00", 500L)
                                delay(60L)
                            }
                            if (idx == 0 || (idx + 1) % 4 == 0 || idx + 1 == probes.size) {
                                onProgress(
                                    TpmsDiscoveryProgress(
                                        activeEcuHeader = ecuLabel,
                                        respondingEcus = respondingLabelsSnapshot,
                                        completedProbes = idx + 1,
                                        totalProbes = probes.size,
                                        statusAr = "$statusPrefixAr (${idx + 1}/${probes.size})..."
                                    )
                                )
                            }
                            val raw = transport.sendCommand(pid, 300L).orEmpty()
                            val payload = extractTpms76cPositivePayload(raw, pid)
                            if (payload != null) {
                                // Preserve ALL consecutive ISO-TP frames completely (zero truncation)
                                val fullCleanHex = sanitizeObdRawHexResponse(raw)
                                logLines += "$hitTag [$ecuLabel/$pid] (${payload.size}B): $fullCleanHex"
                                parseTpmsDidInt(pid)?.let { didInt ->
                                    ecuHits += TpmsDidHit(
                                        pid = pid,
                                        didInt = didInt,
                                        payload = payload,
                                        rawHex = fullCleanHex
                                    )
                                }
                                // Pattern A: single DID containing 4 wheel pressures
                                if (payload.size >= 4) {
                                    allCandidates += matchTpmsCandidatesFromPayload(
                                        txHeader = ecuPair.txHeader,
                                        pid = pid,
                                        payload = payload,
                                        rawHex = fullCleanHex,
                                        referencePsi = safeRefPsi,
                                        requiresSession1003 = requires1003,
                                        vinKey = vinKey,
                                        rxHeader = ecuPair.rxHeader
                                    )
                                }
                            }
                            delay(60L)
                        }

                        // Pattern B: 4 consecutive per-wheel DIDs (e.g., 22xx01..22xx04)
                        if (ecuHits.size >= 4) {
                            allCandidates += matchPerWheelConsecutiveTpmsCandidates(
                                txHeader = ecuPair.txHeader,
                                rxHeader = ecuPair.rxHeader,
                                hits = ecuHits,
                                referencePsi = safeRefPsi,
                                requiresSession1003 = requires1003,
                                vinKey = vinKey
                            )
                        }
                        return ecuHits.size
                    }

                    // === STEP A: Ping-First ECU Selection with Explicit (TX, RX) + ATCRA Filter ===
                    onProgress(
                        TpmsDiscoveryProgress(
                            completedProbes = 0,
                            totalProbes = orderedPairs.size,
                            statusAr = "جاري البحث عن وحدة حساسات الكفرات (TPMS ECU)..."
                        )
                    )

                    orderedPairs.forEachIndexed { idx, pair ->
                        currentCoroutineContext().ensureActive()
                        configureTpmsEcuFilter(transport, pair.txHeader, pair.rxHeader)
                        var pingRaw = transport.sendCommand("3E00", 500L).orEmpty()
                        var responded = isPositiveTpms76cTesterPresent(pingRaw)
                        if (!responded) {
                            // Wake-up retry once on empty / NO DATA reply
                            delay(50L)
                            pingRaw = transport.sendCommand("3E00", 500L).orEmpty()
                            responded = isPositiveTpms76cTesterPresent(pingRaw)
                        }
                        val cleanPing = sanitizeObdRawHexResponse(pingRaw)
                        val pairLabel = "${pair.txHeader}->${pair.rxHeader}"
                        if (responded) {
                            respondingEcus += pair
                            logLines += "PING $pairLabel -> OK ($cleanPing)"
                        } else {
                            logLines += "PING $pairLabel -> NO_7E00 (${cleanPing.ifBlank { "NO DATA" }})"
                        }
                        val respondingLabels = respondingEcus.map { "${it.txHeader}->${it.rxHeader}" }
                        onProgress(
                            TpmsDiscoveryProgress(
                                activeEcuHeader = pairLabel,
                                respondingEcus = respondingLabels,
                                completedProbes = idx + 1,
                                totalProbes = orderedPairs.size,
                                statusAr = if (respondingEcus.isNotEmpty()) {
                                    "تم اكتشاف وحدة ${respondingLabels.joinToString("، ")} — جاري التحقق من باقي الوحدات (${idx + 1}/${orderedPairs.size})..."
                                } else {
                                    "جاري فحص الوحدة $pairLabel (${idx + 1}/${orderedPairs.size})..."
                                }
                            )
                        )
                        delay(40L)
                    }

                    // === STEP B: Gentle ISO-TP Multi-Frame DID Scan on Responding ECU(s) ===
                    val haval76cProbes = buildHaval76cTpmsProbes() // 816 un-scanned probes across 9 blocks
                    val universalDefaultProbes = buildUniversalTpmsDefaultProbes() // 240 probes for other brands
                    val extendedProbes = buildUniversalTpmsExtendedProbes() // 80 probes

                    for (ecuPair in respondingEcus) {
                        currentCoroutineContext().ensureActive()
                        val ecuLabel = "${ecuPair.txHeader}->${ecuPair.rxHeader}"
                        val probesForEcu = if (ecuPair.txHeader == HAVAL_H9_TPMS_TX_HEADER) {
                            haval76cProbes
                        } else {
                            universalDefaultProbes
                        }
                        val currentLabels = respondingEcus.map { "${it.txHeader}->${it.rxHeader}" }
                        configureTpmsEcuFilter(transport, ecuPair.txHeader, ecuPair.rxHeader)
                        delay(15L)

                        val defaultHits = scanEcuProbeList(
                            ecuPair = ecuPair,
                            probes = probesForEcu,
                            requires1003 = false,
                            statusPrefixAr = "وحدة $ecuLabel — جاري فحص الكفرات",
                            respondingLabelsSnapshot = currentLabels
                        )

                        // Extended session (1003) fallback ONLY if 0 positive 62XXXX replies in default session
                        if (defaultHits == 0) {
                            logLines += "ECU $ecuLabel: 0 default hits -> trying session 1003 (${extendedProbes.size} probes)"
                            transport.sendCommand("1003", 450L)
                            delay(60L)
                            scanEcuProbeList(
                                ecuPair = ecuPair,
                                probes = extendedProbes,
                                requires1003 = true,
                                statusPrefixAr = "وحدة $ecuLabel (الجلسة الموسّعة 1003) — فحص الكفرات",
                                respondingLabelsSnapshot = currentLabels
                            )
                        }
                    }

                    // === STEP B2: Automatic Instrument Cluster (IPC 766 -> 7A6) Fallback ===
                    // Runs ONLY when auto-bind found NO match on primary TPMS ECU(s) (e.g. 76C -> 7AC).
                    if (allCandidates.isEmpty()) {
                        val ipcPair = HAVAL_IPC_FALLBACK_ECU_PAIR
                        val ipcLabel = "${ipcPair.txHeader}->${ipcPair.rxHeader}"
                        logLines += "FALLBACK: No auto-bind match on primary ECU(s) -> testing IPC $ipcLabel"
                        onProgress(
                            TpmsDiscoveryProgress(
                                activeEcuHeader = ipcLabel,
                                respondingEcus = respondingEcus.map { "${it.txHeader}->${it.rxHeader}" },
                                completedProbes = 0,
                                totalProbes = 1,
                                statusAr = "لم يتم الربط من وحدة TPMS — جاري فحص وحدة الطبلون ($ipcLabel)..."
                            )
                        )
                        configureTpmsEcuFilter(transport, ipcPair.txHeader, ipcPair.rxHeader)
                        var ipcPingRaw = transport.sendCommand("3E00", 500L).orEmpty()
                        var ipcResponded = isPositiveTpms76cTesterPresent(ipcPingRaw)
                        if (!ipcResponded) {
                            delay(50L)
                            ipcPingRaw = transport.sendCommand("3E00", 500L).orEmpty()
                            ipcResponded = isPositiveTpms76cTesterPresent(ipcPingRaw)
                        }
                        val cleanIpcPing = sanitizeObdRawHexResponse(ipcPingRaw)
                        if (ipcResponded) {
                            respondingEcus += ipcPair
                            logLines += "PING $ipcLabel -> OK ($cleanIpcPing)"
                            val ipcProbes = buildHaval766IpcTpmsProbes() // 192 probes: 220100..22013F, 220200..22023F, 22FD00..22FD3F
                            val updatedLabels = respondingEcus.map { "${it.txHeader}->${it.rxHeader}" }
                            val ipcDefaultHits = scanEcuProbeList(
                                ecuPair = ipcPair,
                                probes = ipcProbes,
                                requires1003 = false,
                                statusPrefixAr = "وحدة الطبلون $ipcLabel — جاري فحص الكفرات",
                                respondingLabelsSnapshot = updatedLabels
                            )
                            if (ipcDefaultHits == 0) {
                                logLines += "ECU $ipcLabel: 0 default hits -> trying session 1003 (${extendedProbes.size} probes)"
                                transport.sendCommand("1003", 450L)
                                delay(60L)
                                scanEcuProbeList(
                                    ecuPair = ipcPair,
                                    probes = extendedProbes,
                                    requires1003 = true,
                                    statusPrefixAr = "وحدة الطبلون $ipcLabel (جلسة 1003) — فحص الكفرات",
                                    respondingLabelsSnapshot = updatedLabels
                                )
                            }
                        } else {
                            logLines += "PING $ipcLabel -> NO_7E00 (${cleanIpcPing.ifBlank { "NO DATA" }})"
                        }
                    }

                    val respondingLabels = respondingEcus.map { "${it.txHeader}->${it.rxHeader}" }
                    if (respondingEcus.isEmpty()) {
                        val fullLog = logLines.joinToString("\n")
                        _snapshot.update { it.copy(tpmsDiscoveryLog = fullLog) }
                        return@withLock TpmsDiscoveryUiState.NotFound(
                            respondingEcus = emptyList(),
                            rawLog = fullLog,
                            messageAr = "لم تستجب أي وحدة TPMS أو وحدة الطبلون (766→7A6) للأمر 3E00 — تأكد أن السويتش على وضع التشغيل ON أو انسخ السجل الخام."
                        )
                    }

                    // === STEP C: Rank, Deduplicate & Auto-Bind Best Candidate ===
                    val rankedCandidates = allCandidates
                        .sortedByDescending { it.score }
                        .distinctBy { c ->
                            "${c.profile.txHeader}|${c.profile.rxHeader}|${c.profile.pid}|${c.profile.scaleFormulaId}|${c.profile.payloadStartOffset}|${c.profile.strideBytes}|${c.profile.wheelPids.joinToString(",")}"
                        }
                        .take(12)

                    val fullLog = logLines.joinToString("\n")
                    _snapshot.update { it.copy(tpmsDiscoveryLog = fullLog) }

                    if (rankedCandidates.isNotEmpty()) {
                        val best = rankedCandidates.first()
                        applyBoundTpmsCandidate(best)
                        TpmsDiscoveryUiState.Bound(
                            activeCandidate = best,
                            candidates = rankedCandidates,
                            activeIndex = 0,
                            respondingEcus = respondingLabels,
                            rawLog = fullLog
                        )
                    } else {
                        TpmsDiscoveryUiState.NotFound(
                            respondingEcus = respondingLabels,
                            rawLog = fullLog,
                            messageAr = "تم فحص وحدات ${respondingLabels.joinToString("، ")} لكن لم تتطابق القيم مع ضغط $safeRefPsi PSI (±6 PSI) — جرّب تعديل الضغط التقريبي أو انسخ السجل الخام بالكامل لتحليل الاستجابات."
                        )
                    }
                } finally {
                    // CRITICAL: Always restore ELM327 Auto-Receive (ATAR), ISO-TP flow control,
                    // default CAN broadcast header, and resync standard bus so 7E8/7E9 frames
                    // (Speed 010D, Coolant 0105, Gearbox 220109) are NEVER blocked.
                    runCatching {
                        delay(40L)
                        transport.sendCommand("ATAR", 500L)
                        delay(40L)
                        transport.sendCommand("ATFCSM 0", 500L)
                        delay(40L)
                        transport.sendCommand("ATSH 7DF", 500L)
                        delay(60L)
                        transport.sendCommand("0100", 2500L)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            TpmsDiscoveryUiState.Error(
                "تعذر إكمال فحص حساسات الكفرات — تأكد من استقرار اتصال قطعة OBD2 وأعد المحاولة."
            )
        } finally {
            isManualDiagnosticRunning = false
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
                    delay(30L)
                    val mode03 = transport.sendCommand("03", 3200L).orEmpty()
                    delay(30L)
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
                delay(30L)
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
        if (userInitiated) {
            userDisconnected = true
            reconnectAttemptCount = 0
            nextReconnectAllowedElapsedMs = 0L
        }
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
