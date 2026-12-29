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
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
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
import java.util.Locale
import java.util.UUID

data class BluetoothTiltDeviceItem(
    val name: String,
    val address: String,
    val isBle: Boolean,
    val isLikelyImu: Boolean
)

data class BluetoothTiltSensorState(
    val hasBluetoothPermission: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val isScanningBle: Boolean = false,
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val isReconnecting: Boolean = false,
    val reconnectAttempt: Int = 0,
    val maxReconnectAttempts: Int = BluetoothTiltSensorManager.MAX_RECONNECT_ATTEMPTS,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val lastSavedDeviceAddress: String? = null,
    val lastSavedDeviceName: String? = null,
    val lastSavedDeviceIsBle: Boolean = false,
    val availableDevices: List<BluetoothTiltDeviceItem> = emptyList(),
    val lastPitchDeg: Float = 0f,
    val lastRollDeg: Float = 0f,
    val packetCount: Long = 0L,
    val statusMessageAr: String = "جاهز للاتصال بحساس ميلان خارجي (WT901 / BWT61 / BLE)"
)

/**
 * Real external Bluetooth 6-axis Inclinometer client supporting BOTH:
 * - Bluetooth Classic SPP sensors (WitMotion BWT61CL / BWT901CL / HC-05 / ESP32 ASCII)
 * - Bluetooth Low Energy GATT sensors (WitMotion WT901BLECL / WT9011DCL / BLE IMU notify)
 * Includes automatic stepped-backoff reconnection on unintended drops (3s -> 6s -> 12s, max 5 attempts).
 */
class BluetoothTiltSensorManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onBluetoothTiltSample: (pitchDeg: Float, rollDeg: Float) -> Unit,
    private val onDeviceConnectedPersisted: (BluetoothTiltDeviceItem) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val bluetoothManager: BluetoothManager? by lazy {
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    }
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(BluetoothTiltSensorState())
    val state: StateFlow<BluetoothTiltSensorState> = _state.asStateFlow()

    private var sppJob: Job? = null
    private var scanTimeoutJob: Job? = null
    private var reconnectJob: Job? = null
    @Volatile
    private var activeSocket: BluetoothSocket? = null
    @Volatile
    private var activeGatt: BluetoothGatt? = null
    private var activeScanCallback: ScanCallback? = null
    @Volatile
    private var userRequestedDisconnect: Boolean = false
    @Volatile
    private var activeConnectionSessionId: Long = 0L
    @Volatile
    private var lastConnectedItem: BluetoothTiltDeviceItem? = null

    private val discoveredMap = LinkedHashMap<String, BluetoothTiltDeviceItem>()

    private fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun isLikelyImuName(name: String): Boolean {
        val upper = name.uppercase(Locale.US)
        return upper.contains("WT901") ||
            upper.contains("BWT") ||
            upper.contains("WIT") ||
            upper.contains("IMU") ||
            upper.contains("TILT") ||
            upper.contains("INCLIN") ||
            upper.contains("GYRO") ||
            upper.contains("HC-05") ||
            upper.contains("HC-06") ||
            upper.contains("ESP32")
    }

    fun restoreLastSavedDevice(
        address: String,
        name: String,
        isBle: Boolean,
        autoConnectIfPossible: Boolean = false
    ) {
        val cleanAddr = address.trim()
        if (cleanAddr.isEmpty()) return
        val cleanName = name.trim().ifBlank { cleanAddr }
        val item = BluetoothTiltDeviceItem(
            name = cleanName,
            address = cleanAddr,
            isBle = isBle,
            isLikelyImu = true
        )
        if (!discoveredMap.containsKey(cleanAddr)) {
            discoveredMap[cleanAddr] = item
        }
        val sorted = discoveredMap.values.sortedWith(
            compareByDescending<BluetoothTiltDeviceItem> { it.address == cleanAddr }
                .thenByDescending { it.isLikelyImu }
                .thenByDescending { it.isBle }
                .thenBy { it.name.lowercase(Locale.US) }
        )
        _state.update {
            it.copy(
                lastSavedDeviceAddress = cleanAddr,
                lastSavedDeviceName = cleanName,
                lastSavedDeviceIsBle = isBle,
                availableDevices = sorted
            )
        }
        if (autoConnectIfPossible &&
            !_state.value.isConnected &&
            !_state.value.isConnecting &&
            !_state.value.isReconnecting &&
            hasConnectPermission() &&
            bluetoothAdapter?.isEnabled == true
        ) {
            connectToDevice(item)
        }
    }

    fun connectToLastSavedDevice() {
        val cur = _state.value
        val addr = cur.lastSavedDeviceAddress?.takeIf { it.isNotBlank() } ?: return
        val item = BluetoothTiltDeviceItem(
            name = cur.lastSavedDeviceName?.takeIf { it.isNotBlank() } ?: addr,
            address = addr,
            isBle = cur.lastSavedDeviceIsBle,
            isLikelyImu = true
        )
        connectToDevice(item)
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        val adapter = bluetoothAdapter
        val permitted = hasConnectPermission()
        if (adapter == null) {
            _state.update {
                it.copy(
                    hasBluetoothPermission = permitted,
                    isBluetoothEnabled = false,
                    statusMessageAr = "هذا الجهاز لا يدعم البلوتوث"
                )
            }
            return
        }
        if (!permitted) {
            _state.update {
                it.copy(
                    hasBluetoothPermission = false,
                    isBluetoothEnabled = adapter.isEnabled,
                    statusMessageAr = "يلزم منح صلاحية البلوتوث للبحث عن الحساسات الخارجية"
                )
            }
            return
        }
        if (!adapter.isEnabled) {
            _state.update {
                it.copy(
                    hasBluetoothPermission = true,
                    isBluetoothEnabled = false,
                    statusMessageAr = "يرجى تفعيل البلوتوث في شاشة السيارة أولاً"
                )
            }
            return
        }

        val bonded = runCatching { adapter.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        for (dev in bonded) {
            val addr = dev.address ?: continue
            val name = dev.name?.trim().takeUnless { it.isNullOrBlank() } ?: addr
            val isBle = dev.type == BluetoothDevice.DEVICE_TYPE_LE ||
                name.uppercase(Locale.US).contains("BLE")
            discoveredMap[addr] = BluetoothTiltDeviceItem(
                name = name,
                address = addr,
                isBle = isBle,
                isLikelyImu = isLikelyImuName(name)
            )
        }
        val savedAddr = _state.value.lastSavedDeviceAddress
        val sorted = discoveredMap.values.sortedWith(
            compareByDescending<BluetoothTiltDeviceItem> { it.address == savedAddr }
                .thenByDescending { it.isLikelyImu }
                .thenByDescending { it.isBle }
                .thenBy { it.name.lowercase(Locale.US) }
        )
        _state.update {
            it.copy(
                hasBluetoothPermission = true,
                isBluetoothEnabled = true,
                availableDevices = sorted,
                statusMessageAr = if (sorted.isEmpty()) {
                    "لا توجد أجهزة مقترنة — اضغط «بحث BLE» أو أقرن الحساس من إعدادات البلوتوث"
                } else if (!it.isConnected && !it.isConnecting && !it.isReconnecting) {
                    "اختر حساس الميلان الخارجي للاتصال المباشر (${sorted.size} أجهزة)"
                } else {
                    it.statusMessageAr
                }
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleScan() {
        refreshPairedDevices()
        val adapter = bluetoothAdapter ?: return
        if (!hasConnectPermission() || !hasScanPermission() || !adapter.isEnabled) return
        val scanner = adapter.bluetoothLeScanner ?: run {
            _state.update { it.copy(statusMessageAr = "الجهاز لا يدعم البحث السريع BLE — اختر من الأجهزة المقترنة") }
            return
        }

        stopBleScan()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val addr = dev.address ?: return
                val name = result.scanRecord?.deviceName?.trim()
                    ?: runCatching { dev.name?.trim() }.getOrNull()
                    ?: return
                if (name.isBlank()) return
                discoveredMap[addr] = BluetoothTiltDeviceItem(
                    name = name,
                    address = addr,
                    isBle = true,
                    isLikelyImu = isLikelyImuName(name)
                )
                val savedAddr = _state.value.lastSavedDeviceAddress
                val sorted = discoveredMap.values.sortedWith(
                    compareByDescending<BluetoothTiltDeviceItem> { it.address == savedAddr }
                        .thenByDescending { it.isLikelyImu }
                        .thenByDescending { it.isBle }
                        .thenBy { it.name.lowercase(Locale.US) }
                )
                _state.update { it.copy(availableDevices = sorted) }
            }
        }
        activeScanCallback = callback
        runCatching {
            scanner.startScan(callback)
            _state.update {
                it.copy(
                    isScanningBle = true,
                    statusMessageAr = "جاري البحث عن حساسات ميلان BLE القريبة (WT901BLE / WT9011)…"
                )
            }
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isScanningBle = false,
                    statusMessageAr = "تعذر بدء بحث BLE: ${err.message ?: "تحقق من الصلاحيات"}"
                )
            }
        }

        scanTimeoutJob?.cancel()
        scanTimeoutJob = scope.launch {
            delay(8_000L)
            stopBleScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBleScan() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        val cb = activeScanCallback
        activeScanCallback = null
        if (cb != null && hasScanPermission()) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(cb) }
        }
        _state.update {
            if (it.isScanningBle) {
                it.copy(
                    isScanningBle = false,
                    statusMessageAr = if (it.isConnected || it.isReconnecting) it.statusMessageAr else "انتهى البحث — اختر الحساس للاتصال"
                )
            } else {
                it
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(item: BluetoothTiltDeviceItem) {
        stopBleScan()
        closeActiveTransportOnly()
        reconnectJob?.cancel()
        reconnectJob = null
        userRequestedDisconnect = false
        val sessionId = ++activeConnectionSessionId
        lastConnectedItem = item
        connectInternal(item = item, sessionId = sessionId, isReconnectAttempt = false, attemptNumber = 0)
    }

    @SuppressLint("MissingPermission")
    private fun connectInternal(
        item: BluetoothTiltDeviceItem,
        sessionId: Long,
        isReconnectAttempt: Boolean,
        attemptNumber: Int
    ) {
        if (userRequestedDisconnect || sessionId != activeConnectionSessionId) return
        val adapter = bluetoothAdapter ?: return
        if (!hasConnectPermission() || !adapter.isEnabled) {
            if (isReconnectAttempt) {
                scheduleAutoReconnect(item, sessionId, "البلوتوث غير مفعّل")
            } else {
                refreshPairedDevices()
            }
            return
        }
        val remote = runCatching { adapter.getRemoteDevice(item.address) }.getOrNull() ?: return

        _state.update {
            it.copy(
                isConnecting = true,
                isConnected = false,
                isReconnecting = isReconnectAttempt,
                reconnectAttempt = attemptNumber,
                connectedDeviceName = item.name,
                connectedDeviceAddress = item.address,
                packetCount = if (isReconnectAttempt) it.packetCount else 0L,
                statusMessageAr = if (isReconnectAttempt) {
                    "جاري إعادة الاتصال بحساس ${item.name} (محاولة $attemptNumber/$MAX_RECONNECT_ATTEMPTS)…"
                } else {
                    "جاري الاتصال بحساس ${item.name}…"
                }
            )
        }

        if (item.isBle) {
            connectBleGatt(remote, item, sessionId)
        } else {
            connectClassicSpp(remote, item, sessionId)
        }
    }

    private fun markConnectedSuccessfully(item: BluetoothTiltDeviceItem, transportLabel: String) {
        reconnectJob?.cancel()
        reconnectJob = null
        lastConnectedItem = item
        onDeviceConnectedPersisted(item)
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = true,
                isReconnecting = false,
                reconnectAttempt = 0,
                connectedDeviceName = item.name,
                connectedDeviceAddress = item.address,
                lastSavedDeviceAddress = item.address,
                lastSavedDeviceName = item.name,
                lastSavedDeviceIsBle = item.isBle,
                statusMessageAr = "متصل مباشر بحساس ${item.name} ($transportLabel) ✓"
            )
        }
    }

    private fun scheduleAutoReconnect(
        item: BluetoothTiltDeviceItem,
        sessionId: Long,
        reasonAr: String? = null
    ) {
        if (userRequestedDisconnect || sessionId != activeConnectionSessionId) return
        val nextAttempt = _state.value.reconnectAttempt + 1
        if (nextAttempt > MAX_RECONNECT_ATTEMPTS) {
            reconnectJob?.cancel()
            reconnectJob = null
            _state.update {
                it.copy(
                    isConnecting = false,
                    isConnected = false,
                    isReconnecting = false,
                    reconnectAttempt = 0,
                    statusMessageAr = "تعذر إعادة الاتصال بـ ${item.name} بعد $MAX_RECONNECT_ATTEMPTS محاولات — اضغط للاتصال يدوياً"
                )
            }
            return
        }

        val delayMs = reconnectDelayForAttemptMs(nextAttempt)
        val delaySec = (delayMs / 1000L).coerceAtLeast(1L)
        val prefix = if (!reasonAr.isNullOrBlank()) "$reasonAr — " else "انقطع الاتصال بالحساس ${item.name} — "
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                isReconnecting = true,
                reconnectAttempt = nextAttempt,
                statusMessageAr = "${prefix}إعادة الاتصال تلقائياً بعد $delaySec ث (محاولة $nextAttempt/$MAX_RECONNECT_ATTEMPTS)…"
            )
        }

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            if (userRequestedDisconnect || sessionId != activeConnectionSessionId) return@launch
            closeActiveTransportOnly()
            connectInternal(
                item = item,
                sessionId = sessionId,
                isReconnectAttempt = true,
                attemptNumber = nextAttempt
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectBleGatt(device: BluetoothDevice, item: BluetoothTiltDeviceItem, sessionId: Long) {
        var packetCounter = 0L
        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (sessionId != activeConnectionSessionId) {
                    runCatching { gatt.close() }
                    return
                }
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    _state.update {
                        it.copy(
                            isConnecting = true,
                            statusMessageAr = "تم الاتصال بـ ${item.name} — جاري قراءة قنوات الميلان…"
                        )
                    }
                    runCatching { gatt.discoverServices() }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    runCatching { gatt.close() }
                    if (activeGatt === gatt) activeGatt = null
                    if (!userRequestedDisconnect && sessionId == activeConnectionSessionId) {
                        scheduleAutoReconnect(item, sessionId)
                    }
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (sessionId != activeConnectionSessionId || userRequestedDisconnect) return
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    runCatching { gatt.disconnect() }
                    runCatching { gatt.close() }
                    if (activeGatt === gatt) activeGatt = null
                    scheduleAutoReconnect(item, sessionId, "تعذر اكتشاف خدمة الميلان")
                    return
                }
                val allChars = gatt.services.flatMap { it.characteristics }
                val notifyChar = allChars.firstOrNull {
                    it.uuid.toString().lowercase(Locale.US).startsWith("0000ffe4")
                } ?: allChars.firstOrNull {
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                } ?: allChars.firstOrNull {
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                }

                if (notifyChar == null) {
                    _state.update {
                        it.copy(
                            isConnecting = false,
                            isConnected = false,
                            isReconnecting = false,
                            statusMessageAr = "هذا الجهاز لا يبث بيانات ميلان BLE"
                        )
                    }
                    return
                }

                runCatching {
                    gatt.setCharacteristicNotification(notifyChar, true)
                    val cccd = notifyChar.getDescriptor(CCCD_UUID)
                    if (cccd != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                        } else {
                            @Suppress("DEPRECATION")
                            cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            @Suppress("DEPRECATION")
                            gatt.writeDescriptor(cccd)
                        }
                    }
                }
                markConnectedSuccessfully(item, "BLE")
            }

            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (sessionId != activeConnectionSessionId) return
                @Suppress("DEPRECATION")
                val data = characteristic.value ?: return
                handleIncomingBleBytes(data, item.name) { packetCounter++ }
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                if (sessionId != activeConnectionSessionId) return
                handleIncomingBleBytes(value, item.name) { packetCounter++ }
            }
        }

        val gatt = runCatching {
            device.connectGatt(appContext, false, callback, BluetoothDevice.TRANSPORT_LE)
        }.getOrNull()
        if (gatt == null) {
            scheduleAutoReconnect(item, sessionId, "تعذر فتح اتصال BLE مع ${item.name}")
        } else {
            activeGatt = gatt
        }
    }

    private fun handleIncomingBleBytes(
        data: ByteArray,
        deviceName: String,
        nextSeq: () -> Long
    ) {
        val parsed = ExternalTiltPacketParser.parseWitMotionPacket(data)
            ?: ExternalTiltPacketParser.parseAsciiTiltLine(String(data, Charsets.UTF_8))
            ?: return
        val (pitch, roll) = parsed
        val seq = nextSeq() + 1L
        onBluetoothTiltSample(pitch, roll)
        if (seq == 1L || seq % 4L == 0L) {
            _state.update {
                it.copy(
                    isConnecting = false,
                    isConnected = true,
                    isReconnecting = false,
                    reconnectAttempt = 0,
                    lastPitchDeg = pitch,
                    lastRollDeg = roll,
                    packetCount = seq,
                    statusMessageAr = "متصل مباشر بحساس $deviceName ✓"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectClassicSpp(device: BluetoothDevice, item: BluetoothTiltDeviceItem, sessionId: Long) {
        sppJob = scope.launch(Dispatchers.IO) {
            var socket: BluetoothSocket? = null
            var disconnectedUnexpectedly = false
            var failureReasonAr: String? = null
            try {
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                activeSocket = socket
                socket.connect()

                if (userRequestedDisconnect || sessionId != activeConnectionSessionId) return@launch
                markConnectedSuccessfully(item, "SPP")

                val input = socket.inputStream
                val readBuf = ByteArray(128)
                val ring = ByteArray(256)
                var ringLen = 0
                val lineBuilder = StringBuilder()
                var count = 0L

                while (isActive && !userRequestedDisconnect && sessionId == activeConnectionSessionId) {
                    val n = input.read(readBuf)
                    if (n <= 0) {
                        disconnectedUnexpectedly = true
                        break
                    }

                    for (i in 0 until n) {
                        val b = readBuf[i]
                        // 1) Binary WitMotion 11-byte stream framing
                        if (ringLen == 0 && b != 0x55.toByte()) {
                            // Also feed ASCII parser
                        } else {
                            if (ringLen >= ring.size) ringLen = 0
                            ring[ringLen++] = b
                            if (ringLen >= 11) {
                                val parsedBin = ExternalTiltPacketParser.parseWitMotionPacket(ring, 0, 11)
                                if (parsedBin != null) {
                                    count++
                                    onBluetoothTiltSample(parsedBin.first, parsedBin.second)
                                    if (count == 1L || count % 4L == 0L) {
                                        _state.update {
                                            it.copy(
                                                lastPitchDeg = parsedBin.first,
                                                lastRollDeg = parsedBin.second,
                                                packetCount = count
                                            )
                                        }
                                    }
                                    ringLen = 0
                                } else {
                                    // Resync to next 0x55 header
                                    val nextHdr = (1 until ringLen).firstOrNull { ring[it] == 0x55.toByte() }
                                    if (nextHdr != null) {
                                        System.arraycopy(ring, nextHdr, ring, 0, ringLen - nextHdr)
                                        ringLen -= nextHdr
                                    } else {
                                        ringLen = 0
                                    }
                                }
                            }
                        }

                        // 2) ASCII newline-delimited serial IMU parser
                        val ch = (b.toInt() and 0xFF).toChar()
                        if (ch == '\n' || ch == '\r') {
                            if (lineBuilder.isNotEmpty()) {
                                val parsedTxt = ExternalTiltPacketParser.parseAsciiTiltLine(lineBuilder.toString())
                                lineBuilder.setLength(0)
                                if (parsedTxt != null) {
                                    count++
                                    onBluetoothTiltSample(parsedTxt.first, parsedTxt.second)
                                    if (count == 1L || count % 3L == 0L) {
                                        _state.update {
                                            it.copy(
                                                lastPitchDeg = parsedTxt.first,
                                                lastRollDeg = parsedTxt.second,
                                                packetCount = count
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (ch in ' '..'~' && lineBuilder.length < 96) {
                            lineBuilder.append(ch)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                disconnectedUnexpectedly = true
                failureReasonAr = "تعذر الاتصال بالحساس ${item.name}"
            } finally {
                runCatching { socket?.close() }
                if (activeSocket === socket) activeSocket = null
                if (disconnectedUnexpectedly && !userRequestedDisconnect && sessionId == activeConnectionSessionId) {
                    scheduleAutoReconnect(item, sessionId, failureReasonAr)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeActiveTransportOnly() {
        sppJob?.cancel()
        sppJob = null
        val sock = activeSocket
        activeSocket = null
        runCatching { sock?.close() }
        val gatt = activeGatt
        activeGatt = null
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        userRequestedDisconnect = true
        activeConnectionSessionId++
        reconnectJob?.cancel()
        reconnectJob = null
        closeActiveTransportOnly()
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                isReconnecting = false,
                reconnectAttempt = 0,
                connectedDeviceName = null,
                connectedDeviceAddress = null,
                statusMessageAr = "تم فصل الحساس الخارجي — اختر حساس ميلان للاتصال"
            )
        }
    }

    fun release() {
        stopBleScan()
        disconnect()
    }

    companion object {
        const val MAX_RECONNECT_ATTEMPTS = 5
        private val RECONNECT_DELAYS_MS = longArrayOf(3_000L, 6_000L, 12_000L, 12_000L, 12_000L)
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        /**
         * Stepped backoff schedule for unintended Bluetooth tilt sensor disconnects:
         * Attempt 1 -> 3s, Attempt 2 -> 6s, Attempt 3..5 -> 12s.
         */
        fun reconnectDelayForAttemptMs(attemptNumber: Int): Long {
            val idx = (attemptNumber - 1).coerceIn(0, RECONNECT_DELAYS_MS.lastIndex)
            return RECONNECT_DELAYS_MS[idx]
        }
    }
}
