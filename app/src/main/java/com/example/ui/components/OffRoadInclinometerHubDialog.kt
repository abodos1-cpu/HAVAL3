package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.telemetry.BluetoothTiltDeviceItem
import com.example.data.telemetry.BluetoothTiltSensorState
import com.example.data.telemetry.DeviceSensorInventory
import com.example.data.telemetry.InclinometerCalibrationState
import com.example.data.telemetry.InclinometerMountMode
import com.example.data.telemetry.InclinometerPreferredMode
import com.example.data.telemetry.OffRoadInclinometerMath
import com.example.data.telemetry.PhoneBridgeRole
import com.example.data.telemetry.PhoneTiltBridgeState
import com.example.data.telemetry.VehicleTelemetryState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OffRoadInclinometerHubDialog(
    telemetry: VehicleTelemetryState,
    pitchOffsetDeg: Float,
    rollOffsetDeg: Float,
    phoneBridgeState: PhoneTiltBridgeState,
    bluetoothState: BluetoothTiltSensorState,
    palette: OffRoadPalette,
    onDismiss: () -> Unit,
    onCalibrateZero: () -> Unit,
    onSelectPreferredMode: (InclinometerPreferredMode) -> Unit,
    onSelectMountMode: (InclinometerMountMode) -> Unit,
    onToggleAntiVibrationFilter: (Boolean) -> Unit,
    onRefreshPhoneBridgeIp: () -> Unit,
    onStartPhoneBridgeReceiver: () -> Unit,
    onStartPhoneBridgeSender: (manualIp: String) -> Unit,
    onStopPhoneBridge: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRefreshBluetoothDevices: () -> Unit,
    onStartBluetoothBleScan: () -> Unit,
    onStopBluetoothBleScan: () -> Unit,
    onConnectBluetoothDevice: (BluetoothTiltDeviceItem) -> Unit,
    onDisconnectBluetoothDevice: () -> Unit,
    swapAxes: Boolean = false,
    invertPitch: Boolean = false,
    invertRoll: Boolean = false,
    rollWarningDeg: Float = 20f,
    rollDangerDeg: Float = 28f,
    pitchDangerDeg: Float = 30f,
    audibleAlertEnabled: Boolean = true,
    calibrationState: InclinometerCalibrationState = InclinometerCalibrationState(),
    onToggleSwapAxes: (Boolean) -> Unit = {},
    onToggleInvertPitch: (Boolean) -> Unit = {},
    onToggleInvertRoll: (Boolean) -> Unit = {},
    onChangeRollWarningDeg: (Float) -> Unit = {},
    onChangeRollDangerDeg: (Float) -> Unit = {},
    onChangePitchDangerDeg: (Float) -> Unit = {},
    onToggleAudibleAlert: (Boolean) -> Unit = {},
    onConnectLastSavedBluetoothDevice: () -> Unit = {}
) {
    var manualHostIp by rememberSaveable { mutableStateOf(phoneBridgeState.targetHostIp) }

    LaunchedEffect(Unit) {
        onRefreshPhoneBridgeIp()
        onRefreshBluetoothDevices()
    }

    val (calibratedPitch, calibratedRoll) = OffRoadInclinometerMath.resolveCalibratedAndTransformedTilt(
        rawPitchDeg = telemetry.pitchDeg,
        rawRollDeg = telemetry.rollDeg,
        isUsing3DGravityCalibration = telemetry.isUsing3DGravityCalibration,
        pitchOffsetDeg = pitchOffsetDeg,
        rollOffsetDeg = rollOffsetDeg,
        swapAxes = swapAxes,
        invertPitch = invertPitch,
        invertRoll = invertRoll
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 760.dp)
                    .fillMaxHeight(0.92f)
                    .testTag("offroad_inclinometer_hub_dialog"),
                color = palette.bgBottom,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.4.dp, palette.accent.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sensors,
                                contentDescription = "مصادر الميلان",
                                tint = palette.accent,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "مركز مصادر الميلان والتجربة",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "جرّب كل الطرق المتاحة: جسر الجوال + حساس بلوتوث + فلتر الجيروسكوب",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("offroad_tilt_hub_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق",
                                tint = palette.textPrimary
                            )
                        }
                    }

                    // Live Reading Preview Strip
                    LiveTiltPreviewCard(
                        pitchDeg = calibratedPitch,
                        rollDeg = calibratedRoll,
                        activeSourceLabel = telemetry.inclinometerSource.labelAr,
                        isHardwareActive = telemetry.inclinometerSource.isHardware,
                        isUsing3DCalibration = telemetry.isUsing3DGravityCalibration,
                        calibrationState = calibrationState,
                        palette = palette,
                        onCalibrateZero = onCalibrateZero
                    )

                    // Scrollable Content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1) Active Preferred Source Mode
                        HubSectionCard(
                            titleAr = "1) اختيار مصدر الميلان النشط",
                            icon = Icons.Rounded.Tune,
                            palette = palette
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                InclinometerPreferredMode.entries.forEach { mode ->
                                    val selected = telemetry.inclinometerPreferredMode == mode
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectPreferredMode(mode) }
                                            .testTag("offroad_tilt_mode_${mode.id}"),
                                        color = if (selected) palette.accent.copy(alpha = 0.18f) else palette.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            if (selected) 1.5.dp else 1.dp,
                                            if (selected) palette.accent else palette.border
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = mode.labelAr,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = if (selected) palette.accent else palette.textPrimary
                                                )
                                                Text(
                                                    text = mode.subtitleAr,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textSecondary
                                                )
                                            }
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "مختار",
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 2) Built-in Hardware Diagnostics + Complementary Gyro Anti-Vibration Filter
                        HubSectionCard(
                            titleAr = "2) التحسين: فلتر الجيروسكوب وحساسات الجهاز المدمجة",
                            icon = Icons.Rounded.Sensors,
                            palette = palette
                        ) {
                            SensorInventoryGrid(
                                inventory = telemetry.sensorInventory,
                                palette = palette
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            if (!telemetry.sensorInventory.hasAnyBuiltInTiltSensor) {
                                Surface(
                                    color = palette.caution.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, palette.caution.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "تنبيه الفحص: هذا الجهاز لا يحتوي على حساس ميلان/تسارع داخلي، لذا استخدم «ربط حساس الجوال» أو «حساس البلوتوث الخارجي» بالأسفل للحصول على قراءة فورية دقيقة.",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.caution,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // Anti-vibration gyro-gravity complementary filter toggle
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (telemetry.antiVibrationTiltFilterEnabled) palette.safe.copy(alpha = 0.6f) else palette.border
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "فلتر الجيروسكوب ومنع اهتزاز المطبات والتسارع",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = "يدمج الجيروسكوب مع الجاذبية ويخفف القفزات الوهمية أثناء الفرامل أو التسارع أو المطبات",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = telemetry.antiVibrationTiltFilterEnabled,
                                        onCheckedChange = onToggleAntiVibrationFilter,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color(0xFF0A0D12),
                                            checkedTrackColor = palette.safe
                                        ),
                                        modifier = Modifier.testTag("offroad_antivibration_filter_switch")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Mount mode selector
                            Text(
                                text = "وضعية تثبيت الشاشة / الجهاز:",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InclinometerMountMode.entries.forEach { mount ->
                                    val active = telemetry.inclinometerMountMode == mount
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectMountMode(mount) }
                                            .testTag("offroad_mount_mode_${mount.id}"),
                                        color = if (active) palette.accent.copy(alpha = 0.20f) else palette.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, if (active) palette.accent else palette.border)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = mount.labelAr,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (active) palette.accent else palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3) Option 1: Phone LAN UDP Bridge (Receiver + Sender in same app)
                        HubSectionCard(
                            titleAr = "3) الخيار الأول: ربط حساس الجوال عبر الشبكة المحلية",
                            icon = Icons.Rounded.PhoneAndroid,
                            palette = palette
                        ) {
                            Text(
                                text = "ثبّت التطبيق على شاشة السيارة وعلى جوالك ضمن نفس شبكة Wi-Fi أو نقطة الاتصال: اختر «استقبال» في شاشة السيارة، و«إرسال من الجوال» في جوالك.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            // Local IP & status banner
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (phoneBridgeState.isLiveConnected) palette.safe else palette.border
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Wifi,
                                                contentDescription = "عنوان الشبكة",
                                                tint = if (phoneBridgeState.localIpAddress != null) palette.safe else palette.caution,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "عنوان هذا الجهاز: ${phoneBridgeState.localIpAddress ?: "غير متصل بـ Wi-Fi"}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = palette.textPrimary
                                            )
                                        }
                                        IconButton(
                                            onClick = onRefreshPhoneBridgeIp,
                                            modifier = Modifier.testTag("offroad_phone_bridge_refresh_ip_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "تحديث العنوان",
                                                tint = palette.accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = phoneBridgeState.statusMessageAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (phoneBridgeState.isLiveConnected) palette.safe else palette.textSecondary
                                    )
                                    if (phoneBridgeState.packetCount > 0L) {
                                        Text(
                                            text = "حزم البيانات: ${phoneBridgeState.packetCount} • صعود ${String.format(Locale.US, "%.1f°", phoneBridgeState.lastPitchDeg)} • جانبي ${String.format(Locale.US, "%.1f°", phoneBridgeState.lastRollDeg)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = palette.accent
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Optional manual host IP input for Sender mode
                            OutlinedTextField(
                                value = manualHostIp,
                                onValueChange = { manualHostIp = it },
                                singleLine = true,
                                label = {
                                    Text(
                                        text = "عنوان شاشة السيارة (اختياري لوضع الإرسال، اتركه فارغاً للبحث التلقائي)",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                placeholder = {
                                    Text("مثال: 192.168.43.15", style = MaterialTheme.typography.labelSmall)
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = palette.border,
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    focusedLabelColor = palette.accent,
                                    unfocusedLabelColor = palette.textSecondary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("offroad_phone_bridge_ip_input")
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val isReceiver = phoneBridgeState.role == PhoneBridgeRole.RECEIVER
                                val isSender = phoneBridgeState.role == PhoneBridgeRole.SENDER

                                HubActionButton(
                                    labelAr = if (isReceiver) "الاستقبال نشط ✓" else "استقبال (شاشة السيارة)",
                                    icon = Icons.Rounded.Wifi,
                                    active = isReceiver,
                                    accentColor = palette.safe,
                                    palette = palette,
                                    tag = "offroad_phone_bridge_receiver_button",
                                    onClick = onStartPhoneBridgeReceiver,
                                    modifier = Modifier.weight(1f)
                                )
                                HubActionButton(
                                    labelAr = if (isSender) "الإرسال نشط ✓" else "إرسال (الجوال)",
                                    icon = Icons.Rounded.PhoneAndroid,
                                    active = isSender,
                                    accentColor = palette.accent,
                                    palette = palette,
                                    tag = "offroad_phone_bridge_sender_button",
                                    onClick = { onStartPhoneBridgeSender(manualHostIp.trim()) },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (phoneBridgeState.role != PhoneBridgeRole.OFF) {
                                Spacer(modifier = Modifier.height(6.dp))
                                HubActionButton(
                                    labelAr = "إيقاف جسر الجوال",
                                    icon = Icons.Rounded.StopCircle,
                                    active = false,
                                    accentColor = palette.danger,
                                    palette = palette,
                                    tag = "offroad_phone_bridge_stop_button",
                                    onClick = onStopPhoneBridge,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // 4) Option 2: External Bluetooth 6-Axis IMU Sensor (SPP + BLE)
                        HubSectionCard(
                            titleAr = "4) الخيار الثاني: حساس ميلان بلوتوث خارجي 6 محاور",
                            icon = if (bluetoothState.isConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                            palette = palette
                        ) {
                            Text(
                                text = "يدعم حساسات الميلان البلوتوث الاحترافية مثل WitMotion WT901BLECL و BWT61CL وحساسات ESP32/HC-05 التسلسلية مباشرة دون تعقيد.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            // Status strip
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        bluetoothState.isConnected -> palette.safe
                                        bluetoothState.isConnecting || bluetoothState.isReconnecting || bluetoothState.isScanningBle -> palette.caution
                                        else -> palette.border
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = bluetoothState.statusMessageAr,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (bluetoothState.isConnected) palette.safe else palette.textPrimary
                                    )
                                    if (bluetoothState.isConnected || bluetoothState.packetCount > 0L) {
                                        Text(
                                            text = "القراءة المباشرة: صعود ${String.format(Locale.US, "%.1f°", bluetoothState.lastPitchDeg)} • جانبي ${String.format(Locale.US, "%.1f°", bluetoothState.lastRollDeg)} • حزم: ${bluetoothState.packetCount}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = palette.accent
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (!bluetoothState.hasBluetoothPermission) {
                                HubActionButton(
                                    labelAr = "منح صلاحية البلوتوث للبحث والربط",
                                    icon = Icons.Rounded.Bluetooth,
                                    active = true,
                                    accentColor = palette.accent,
                                    palette = palette,
                                    tag = "offroad_bt_request_permission_button",
                                    onClick = onRequestBluetoothPermission,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HubActionButton(
                                        labelAr = "تحديث المقترنة",
                                        icon = Icons.Rounded.Refresh,
                                        active = false,
                                        accentColor = palette.accent,
                                        palette = palette,
                                        tag = "offroad_bt_refresh_paired_button",
                                        onClick = onRefreshBluetoothDevices,
                                        modifier = Modifier.weight(1f)
                                    )
                                    HubActionButton(
                                        labelAr = if (bluetoothState.isScanningBle) "إيقاف البحث..." else "بحث BLE",
                                        icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
                                        active = bluetoothState.isScanningBle,
                                        accentColor = palette.caution,
                                        palette = palette,
                                        tag = "offroad_bt_ble_scan_button",
                                        onClick = {
                                            if (bluetoothState.isScanningBle) {
                                                onStopBluetoothBleScan()
                                            } else {
                                                onStartBluetoothBleScan()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (bluetoothState.isConnected || bluetoothState.isConnecting || bluetoothState.isReconnecting) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    HubActionButton(
                                        labelAr = if (bluetoothState.isReconnecting) {
                                            "فصل وإلغاء إعادة الاتصال التلقائي"
                                        } else {
                                            "قطع اتصال حساس البلوتوث"
                                        },
                                        icon = Icons.Rounded.StopCircle,
                                        active = false,
                                        accentColor = palette.danger,
                                        palette = palette,
                                        tag = "offroad_bt_disconnect_button",
                                        onClick = onDisconnectBluetoothDevice,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else if (!bluetoothState.lastSavedDeviceAddress.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    HubActionButton(
                                        labelAr = "اتصال سريع بآخر حساس: ${bluetoothState.lastSavedDeviceName ?: bluetoothState.lastSavedDeviceAddress}",
                                        icon = Icons.Rounded.BluetoothConnected,
                                        active = true,
                                        accentColor = palette.safe,
                                        palette = palette,
                                        tag = "offroad_bt_reconnect_last_button",
                                        onClick = onConnectLastSavedBluetoothDevice,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (bluetoothState.availableDevices.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        bluetoothState.availableDevices.take(12).forEach { device ->
                                            val isThisConnected = bluetoothState.isConnected &&
                                                bluetoothState.connectedDeviceAddress == device.address
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { onConnectBluetoothDevice(device) }
                                                    .testTag("offroad_bt_device_${device.address}"),
                                                color = if (isThisConnected) palette.safe.copy(alpha = 0.16f) else palette.surface,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        isThisConnected -> palette.safe
                                                        device.isLikelyImu -> palette.accent.copy(alpha = 0.65f)
                                                        else -> palette.border
                                                    }
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = device.name,
                                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                                color = palette.textPrimary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (device.isLikelyImu) {
                                                                Surface(
                                                                    color = palette.accent.copy(alpha = 0.22f),
                                                                    shape = RoundedCornerShape(6.dp)
                                                                ) {
                                                                    Text(
                                                                        text = "حساس ميلان",
                                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                                        color = palette.accent,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Text(
                                                            text = "${device.address} • ${if (device.isBle) "BLE" else "SPP كلاسيكي"}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.textSecondary
                                                        )
                                                    }
                                                    Text(
                                                        text = if (isThisConnected) "متصل ✓" else "اتصال",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                        color = if (isThisConnected) palette.safe else palette.accent
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 5) Axis Swap & Invert Controls (applied uniformly to all 4 inclinometer sources)
                        HubSectionCard(
                            titleAr = "5) ضبط المحاور والاتجاه (لجميع المصادر)",
                            icon = Icons.Rounded.SwapHoriz,
                            palette = palette
                        ) {
                            Text(
                                text = "إذا كانت الشاشة أو حساس البلوتوث مركّباً باتجاه مقلوب أو جانبي، عدّل المحاور هنا لتتطابق القراءة مع حركة السيارة الحقيقية.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HubToggleRow(
                                    titleAr = "تبديل المحاور (الصعود ↔ الجانبي)",
                                    subtitleAr = "يبادل بين Pitch و Roll عند تثبيت الحساس بزاوية 90°",
                                    checked = swapAxes,
                                    palette = palette,
                                    tag = "offroad_hub_swap_axes_switch",
                                    onCheckedChange = onToggleSwapAxes
                                )
                                HubToggleRow(
                                    titleAr = "عكس الصعود / النزول (Pitch)",
                                    subtitleAr = "يعكس إشارة الصعود والنزول إذا ظهرت معكوسة",
                                    checked = invertPitch,
                                    palette = palette,
                                    tag = "offroad_hub_invert_pitch_switch",
                                    onCheckedChange = onToggleInvertPitch
                                )
                                HubToggleRow(
                                    titleAr = "عكس الميلان الجانبي (Roll)",
                                    subtitleAr = "يعكس اتجاه اليمين واليسار إذا ظهر معكوساً",
                                    checked = invertRoll,
                                    palette = palette,
                                    tag = "offroad_hub_invert_roll_switch",
                                    onCheckedChange = onToggleInvertRoll
                                )
                            }
                        }

                        // 6) Rollover & Steep Slope Warning Thresholds + Voice Alert
                        HubSectionCard(
                            titleAr = "6) تحذيرات زاوية الانقلاب والانحدار والصوت",
                            icon = Icons.Rounded.Warning,
                            palette = palette
                        ) {
                            HubToggleRow(
                                titleAr = "التحذير الصوتي والنبض الأحمر عند الخطر",
                                subtitleAr = "ينطق «تحذير: ميلان جانبي خطر» أو «تحذير: انحدار شديد» مع نبض أحمر على حواف الشاشة",
                                checked = audibleAlertEnabled,
                                palette = palette,
                                tag = "offroad_hub_audible_alert_switch",
                                onCheckedChange = onToggleAudibleAlert
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            ThresholdSliderRow(
                                titleAr = "تحذير الميلان الجانبي (أصفر)",
                                valueDeg = rollWarningDeg,
                                valueRange = 10f..35f,
                                accentColor = palette.caution,
                                palette = palette,
                                tag = "offroad_hub_roll_warn_slider",
                                onValueChange = onChangeRollWarningDeg
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            val minRollDanger = (rollWarningDeg + 2f).coerceIn(15f, 40f)
                            ThresholdSliderRow(
                                titleAr = "خطر الميلان الجانبي (أحمر + صوت)",
                                valueDeg = rollDangerDeg.coerceIn(minRollDanger, 42f),
                                valueRange = minRollDanger..42f,
                                accentColor = palette.danger,
                                palette = palette,
                                tag = "offroad_hub_roll_danger_slider",
                                onValueChange = onChangeRollDangerDeg
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            ThresholdSliderRow(
                                titleAr = "خطر الصعود والنزول (أحمر + صوت)",
                                valueDeg = pitchDangerDeg.coerceIn(15f, 42f),
                                valueRange = 15f..42f,
                                accentColor = palette.danger,
                                palette = palette,
                                tag = "offroad_hub_pitch_danger_slider",
                                onValueChange = onChangePitchDangerDeg
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTiltPreviewCard(
    pitchDeg: Float,
    rollDeg: Float,
    activeSourceLabel: String,
    isHardwareActive: Boolean,
    isUsing3DCalibration: Boolean,
    calibrationState: InclinometerCalibrationState,
    palette: OffRoadPalette,
    onCalibrateZero: () -> Unit
) {
    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isHardwareActive) palette.safe.copy(alpha = 0.65f) else palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = buildString {
                            append("المصدر الفعّال الآن: ")
                            append(activeSourceLabel)
                            if (isUsing3DCalibration) append(" • معايرة 3D ✓")
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (isHardwareActive) palette.safe else palette.caution,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "الصعود/النزول: ${formatSignedAngle(pitchDeg)}  •  الميلان الجانبي: ${formatSignedAngle(rollDeg)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.textPrimary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !calibrationState.isCalibrating, onClick = onCalibrateZero)
                        .testTag("offroad_hub_calibrate_zero_button"),
                    color = palette.accent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.accent)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "تصفير الميزان",
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (calibrationState.isCalibrating) "جاري..." else "تصفير",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                    }
                }
            }

            if (calibrationState.isCalibrating || calibrationState.statusTextAr.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = calibrationState.statusTextAr.ifBlank { "جاري التصفير... ثبت السيارة" },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent
                    )
                    if (calibrationState.isCalibrating) {
                        LinearProgressIndicator(
                            progress = { calibrationState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = palette.accent,
                            trackColor = palette.surface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubToggleRow(
    titleAr: String,
    subtitleAr: String,
    checked: Boolean,
    palette: OffRoadPalette,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (checked) palette.accent.copy(alpha = 0.65f) else palette.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleAr,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Text(
                    text = subtitleAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF0A0D12),
                    checkedTrackColor = palette.accent
                ),
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

@Composable
private fun ThresholdSliderRow(
    titleAr: String,
    valueDeg: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    palette: OffRoadPalette,
    tag: String,
    onValueChange: (Float) -> Unit
) {
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titleAr,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Surface(
                    color = accentColor.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${valueDeg.roundToInt()}°",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Slider(
                value = valueDeg.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { onValueChange(it.roundToInt().toFloat()) },
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = palette.border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(tag)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SensorInventoryGrid(
    inventory: DeviceSensorInventory,
    palette: OffRoadPalette
) {
    val items = listOf(
        "جيروسكوب" to inventory.hasGyroscope,
        "دوران ثلاثي الأبعاد" to (inventory.hasGameRotation || inventory.hasRotationVector),
        "الجاذبية" to inventory.hasGravity,
        "التسارع" to inventory.hasAccelerometer,
        "بارومتر" to inventory.hasBarometer,
        "بوصلة" to inventory.hasMagnetometer
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { (label, available) ->
            Surface(
                color = if (available) palette.safe.copy(alpha = 0.15f) else palette.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (available) palette.safe.copy(alpha = 0.55f) else palette.border)
            ) {
                Text(
                    text = if (available) "$label ✓" else "$label ✕",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (available) palette.safe else palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun HubSectionCard(
    titleAr: String,
    icon: ImageVector,
    palette: OffRoadPalette,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surfaceElevated.copy(alpha = 0.72f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = titleAr,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = titleAr,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun HubActionButton(
    labelAr: String,
    icon: ImageVector,
    active: Boolean,
    accentColor: Color,
    palette: OffRoadPalette,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = if (active) accentColor.copy(alpha = 0.22f) else palette.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, if (active) accentColor else accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = labelAr,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = labelAr,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (active) accentColor else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatSignedAngle(deg: Float): String {
    val clean = if (abs(deg) < 0.05f) 0f else deg
    val sign = if (clean > 0f) "+" else ""
    return "$sign${String.format(Locale.US, "%.1f°", clean)}"
}
