package com.example.data.telemetry

import android.os.Build
import kotlinx.coroutines.CancellationException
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
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException

enum class PhoneBridgeRole(val id: String, val labelAr: String) {
    OFF("off", "متوقف"),
    RECEIVER("receiver", "شاشة السيارة (استقبال)"),
    SENDER("sender", "الجوال (إرسال الحساس)")
}

data class PhoneTiltBridgeState(
    val role: PhoneBridgeRole = PhoneBridgeRole.OFF,
    val localIpAddress: String? = null,
    val targetHostIp: String = "",
    val connectedPeerLabel: String? = null,
    val isLiveConnected: Boolean = false,
    val lastPitchDeg: Float = 0f,
    val lastRollDeg: Float = 0f,
    val packetCount: Long = 0L,
    val statusMessageAr: String = "جاهز للربط عبر نفس شبكة Wi-Fi أو نقطة الاتصال"
)

/**
 * Real low-latency LAN UDP bridge enabling a driver's smartphone (running this same app in Sender
 * mode) to stream gyro-stabilized Pitch & Roll at 25Hz directly to the car Android head unit
 * (running in Receiver mode) with automatic LAN discovery and optional direct IP entry.
 */
class PhoneTiltBridgeManager(
    private val scope: CoroutineScope,
    private val onRemoteTiltSample: (pitchDeg: Float, rollDeg: Float) -> Unit,
    private val provideLocalTiltSample: () -> Pair<Float, Float>
) {
    private val _state = MutableStateFlow(PhoneTiltBridgeState())
    val state: StateFlow<PhoneTiltBridgeState> = _state.asStateFlow()

    private var activeJob: Job? = null
    @Volatile
    private var activeSocket: DatagramSocket? = null

    fun refreshLocalIp() {
        scope.launch(Dispatchers.IO) {
            val ip = detectLocalIpv4Address()
            _state.update { it.copy(localIpAddress = ip) }
        }
    }

    fun startReceiver() {
        stop()
        val ip = detectLocalIpv4Address()
        _state.value = PhoneTiltBridgeState(
            role = PhoneBridgeRole.RECEIVER,
            localIpAddress = ip,
            statusMessageAr = if (ip != null) {
                "شاشة السيارة جاهزة للاستقبال على $ip — افتح التطبيق على الجوال واختر «إرسال من الجوال»"
            } else {
                "شغّل نقطة الاتصال أو Wi-Fi بين الجوال والشاشة ثم أعد المحاولة"
            }
        )

        activeJob = scope.launch(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(ExternalTiltPacketParser.PHONE_BRIDGE_PORT).apply {
                    reuseAddress = true
                    soTimeout = 700
                }
                activeSocket = socket

                val buf = ByteArray(256)
                var lastPacketMillis = 0L
                var count = 0L

                while (isActive) {
                    val packet = DatagramPacket(buf, buf.size)
                    try {
                        socket.receive(packet)
                        val text = String(packet.data, packet.offset, packet.length, Charsets.UTF_8).trim()
                        val senderIp = packet.address?.hostAddress ?: "جوال"

                        if (text.startsWith(ExternalTiltPacketParser.PHONE_DISCOVER_MAGIC)) {
                            val reply = "${ExternalTiltPacketParser.PHONE_HOST_PREFIX}${Build.MODEL ?: "شاشة السيارة"}"
                            val replyBytes = reply.toByteArray(Charsets.UTF_8)
                            val replyPacket = DatagramPacket(
                                replyBytes,
                                replyBytes.size,
                                packet.address,
                                packet.port
                            )
                            runCatching { socket.send(replyPacket) }
                            continue
                        }

                        val parsed = ExternalTiltPacketParser.parsePhoneBridgePacket(text)
                        if (parsed != null) {
                            val (pitch, roll) = parsed
                            lastPacketMillis = System.currentTimeMillis()
                            count++
                            onRemoteTiltSample(pitch, roll)
                            if (count == 1L || count % 3L == 0L) {
                                _state.update {
                                    it.copy(
                                        localIpAddress = it.localIpAddress ?: detectLocalIpv4Address(),
                                        connectedPeerLabel = senderIp,
                                        isLiveConnected = true,
                                        lastPitchDeg = pitch,
                                        lastRollDeg = roll,
                                        packetCount = count,
                                        statusMessageAr = "متصل مباشر بحساس الجوال ($senderIp) ✓"
                                    )
                                }
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        val now = System.currentTimeMillis()
                        if (lastPacketMillis > 0L && (now - lastPacketMillis) > 2_500L && _state.value.isLiveConnected) {
                            _state.update {
                                it.copy(
                                    isLiveConnected = false,
                                    statusMessageAr = "بانتظار استئناف إرسال الجوال على ${it.localIpAddress ?: "الشبكة المحلية"}…"
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLiveConnected = false,
                        statusMessageAr = "تعذر فتح منفذ الاستقبال: ${e.message ?: "تأكد من تفعيل Wi-Fi"}"
                    )
                }
            } finally {
                runCatching { socket?.close() }
                if (activeSocket === socket) activeSocket = null
            }
        }
    }

    fun startSender(manualTargetIp: String = "") {
        stop()
        val cleanIp = manualTargetIp.trim()
        _state.value = PhoneTiltBridgeState(
            role = PhoneBridgeRole.SENDER,
            localIpAddress = detectLocalIpv4Address(),
            targetHostIp = cleanIp,
            statusMessageAr = if (cleanIp.isNotEmpty()) {
                "جاري الإرسال المباشر إلى شاشة السيارة ($cleanIp)…"
            } else {
                "جاري البحث التلقائي عن شاشة السيارة على نفس الشبكة…"
            }
        )

        activeJob = scope.launch(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket().apply {
                    broadcast = true
                    soTimeout = 350
                }
                activeSocket = socket

                var resolvedAddress: InetAddress? = if (cleanIp.isNotEmpty()) {
                    runCatching { InetAddress.getByName(cleanIp) }.getOrNull()
                } else {
                    null
                }
                var hostLabel: String? = cleanIp.takeIf { it.isNotEmpty() }

                var seq = 0L
                val discoverBuf = ByteArray(256)
                var lastDiscoverAttemptMillis = 0L

                while (isActive) {
                    if (resolvedAddress == null) {
                        val now = System.currentTimeMillis()
                        if (now - lastDiscoverAttemptMillis >= 1_200L) {
                            lastDiscoverAttemptMillis = now
                            sendDiscoveryBroadcasts(socket)
                            try {
                                val resp = DatagramPacket(discoverBuf, discoverBuf.size)
                                socket.receive(resp)
                                val msg = String(resp.data, resp.offset, resp.length, Charsets.UTF_8).trim()
                                if (msg.startsWith(ExternalTiltPacketParser.PHONE_HOST_PREFIX)) {
                                    resolvedAddress = resp.address
                                    val remoteName = msg.removePrefix(ExternalTiltPacketParser.PHONE_HOST_PREFIX).trim()
                                        .ifBlank { resp.address.hostAddress ?: "شاشة السيارة" }
                                    hostLabel = "${resp.address.hostAddress} ($remoteName)"
                                    _state.update {
                                        it.copy(
                                            targetHostIp = resp.address.hostAddress.orEmpty(),
                                            connectedPeerLabel = hostLabel,
                                            isLiveConnected = true,
                                            statusMessageAr = "تم العثور على شاشة السيارة وجاري بث الميلان المباشر ✓"
                                        )
                                    }
                                }
                            } catch (_: SocketTimeoutException) {
                                _state.update {
                                    it.copy(
                                        isLiveConnected = false,
                                        statusMessageAr = "بانتظار شاشة السيارة… تأكد من تفعيل «استقبال على الشاشة» أو أدخل عنوان IP يدوياً"
                                    )
                                }
                            }
                        } else {
                            delay(150L)
                        }
                        continue
                    }

                    val (pitch, roll) = provideLocalTiltSample()
                    seq++
                    val payload = ExternalTiltPacketParser.formatPhoneBridgePacket(pitch, roll, seq)
                    val bytes = payload.toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(
                        bytes,
                        bytes.size,
                        resolvedAddress,
                        ExternalTiltPacketParser.PHONE_BRIDGE_PORT
                    )
                    runCatching { socket.send(packet) }

                    if (seq == 1L || seq % 5L == 0L) {
                        _state.update {
                            it.copy(
                                connectedPeerLabel = hostLabel,
                                isLiveConnected = true,
                                lastPitchDeg = pitch,
                                lastRollDeg = roll,
                                packetCount = seq,
                                statusMessageAr = "جاري بث حساس الجوال إلى ${hostLabel ?: "شاشة السيارة"} ✓"
                            )
                        }
                    }
                    delay(40L) // 25Hz responsive live tilt stream
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLiveConnected = false,
                        statusMessageAr = "تعذر البث عبر الشبكة: ${e.message ?: "تحقق من اتصال Wi-Fi"}"
                    )
                }
            } finally {
                runCatching { socket?.close() }
                if (activeSocket === socket) activeSocket = null
            }
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        val sock = activeSocket
        activeSocket = null
        runCatching { sock?.close() }
        _state.update {
            it.copy(
                role = PhoneBridgeRole.OFF,
                isLiveConnected = false,
                connectedPeerLabel = null,
                statusMessageAr = "متوقف — اختر استقبال (للشاشة) أو إرسال (للجوال)"
            )
        }
    }

    private fun sendDiscoveryBroadcasts(socket: DatagramSocket) {
        val bytes = ExternalTiltPacketParser.PHONE_DISCOVER_MAGIC.toByteArray(Charsets.UTF_8)
        val targets = linkedSetOf<InetAddress>()
        runCatching { targets.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces != null && ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                iface.interfaceAddresses.forEach { ifaceAddr ->
                    ifaceAddr.broadcast?.let { targets.add(it) }
                }
            }
        }
        targets.forEach { addr ->
            runCatching {
                socket.send(DatagramPacket(bytes, bytes.size, addr, ExternalTiltPacketParser.PHONE_BRIDGE_PORT))
            }
        }
    }

    private fun detectLocalIpv4Address(): String? {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            var fallback: String? = null
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            if (iface.name.startsWith("wlan") || iface.name.startsWith("ap")) {
                                return ip
                            }
                            if (fallback == null) fallback = ip
                        }
                    }
                }
            }
            fallback
        }.getOrNull()
    }

    fun release() {
        stop()
    }
}
