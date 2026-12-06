package com.example.data.phone

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

data class HeadUnitBtPhoneApp(
    val packageName: String,
    val label: String
)

data class HeadUnitCallEnvironment(
    val hasSimOrTelecomAccount: Boolean,
    val connectedBtPhoneNames: List<String>,
    val installedBtPhoneApps: List<HeadUnitBtPhoneApp>
)

data class ActiveHfpCallInfo(
    val number: String,
    val deviceName: String
)

sealed class HeadUnitCallResult {
    data class PlacedViaBluetoothHfp(val deviceName: String, val number: String) : HeadUnitCallResult()
    data class PlacedViaSystemTelecom(val number: String) : HeadUnitCallResult()
    data class HandedOffToBtPhoneApp(val appLabel: String, val number: String) : HeadUnitCallResult()
    data class NeedsBluetoothHfpSetup(val number: String, val reasonAr: String) : HeadUnitCallResult()
}

private const val PROFILE_HEADSET_CLIENT = 16
private const val PROFILE_A2DP_SINK = 11

private val SIM_ONLY_DIALER_PACKAGES = setOf(
    "com.android.dialer",
    "com.google.android.dialer",
    "com.samsung.android.dialer",
    "com.android.phone",
    "com.android.server.telecom"
)

private val HEAD_UNIT_BT_PACKAGE_HINTS = listOf(
    "syu.bt",
    "tw.bt",
    "ts.bt",
    "qf.bt",
    "btphone",
    "carbt",
    "xyauto",
    "microntek",
    "autochips",
    "fyt",
    "nwd",
    "hfp",
    "bluetoothphone",
    "ecar",
    "carlink",
    "zlink",
    "tlink"
)

fun cleanDialablePhoneNumber(raw: String): String =
    raw.trim().filterIndexed { idx, ch ->
        ch.isDigit() || ch == '*' || ch == '#' || (ch == '+' && idx == 0)
    }

object HeadUnitCallBridge {

    fun copyNumberToClipboard(context: Context, number: String): Boolean {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText("phone_number", number))
            true
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun loadConnectedBluetoothPhoneNames(context: Context): List<String> {
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
            val adapter = manager.adapter ?: return emptyList()
            val profilesToInspect = listOf(
                BluetoothProfile.HEADSET,
                BluetoothProfile.A2DP,
                PROFILE_HEADSET_CLIENT,
                PROFILE_A2DP_SINK,
                BluetoothProfile.GATT
            )
            val connected = profilesToInspect.flatMap { profile ->
                runCatching { manager.getConnectedDevices(profile) }.getOrDefault(emptyList())
            }
            val bonded = runCatching { adapter.bondedDevices.orEmpty().toList() }.getOrDefault(emptyList())
            (connected.mapNotNull { it.name } + bonded.mapNotNull { it.name })
                .map { it.trim() }
                .filter { name ->
                    name.isNotBlank() &&
                        !name.contains("obd", ignoreCase = true) &&
                        !name.contains("elm", ignoreCase = true) &&
                        !name.contains("vlink", ignoreCase = true) &&
                        !name.contains("vgate", ignoreCase = true)
                }
                .distinct()
                .take(4)
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun detectCallingEnvironment(context: Context): HeadUnitCallEnvironment {
        val hasSim = try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val simReady = tm?.simState == TelephonyManager.SIM_STATE_READY
            val telecomHasAccount = run {
                val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                if (telecom != null) {
                    runCatching {
                        val hasReadPhoneState = ContextCompat.checkSelfPermission(
                            context,
                            android.Manifest.permission.READ_PHONE_STATE
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasReadPhoneState) {
                            telecom.callCapablePhoneAccounts.isNotEmpty()
                        } else {
                            simReady
                        }
                    }.getOrDefault(simReady)
                } else {
                    simReady
                }
            }
            simReady || telecomHasAccount
        } catch (_: Exception) {
            false
        }

        val btPhoneApps = discoverHeadUnitBtPhoneApps(context)
        val phoneNames = loadConnectedBluetoothPhoneNames(context)

        return HeadUnitCallEnvironment(
            hasSimOrTelecomAccount = hasSim,
            connectedBtPhoneNames = phoneNames,
            installedBtPhoneApps = btPhoneApps
        )
    }

    fun discoverHeadUnitBtPhoneApps(context: Context): List<HeadUnitBtPhoneApp> {
        return try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(mainIntent, 0)
            resolved.mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName || pkg in SIM_ONLY_DIALER_PACKAGES) {
                    return@mapNotNull null
                }
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                val pkgLower = pkg.lowercase()
                val labelLower = label.lowercase()
                val matchesPkg = HEAD_UNIT_BT_PACKAGE_HINTS.any { hint -> pkgLower.contains(hint) }
                val matchesLabel = (labelLower.contains("bt") && labelLower.contains("phone")) ||
                    label.contains("بلوتوث") && (label.contains("هاتف") || label.contains("اتصال"))
                if (matchesPkg || matchesLabel) {
                    HeadUnitBtPhoneApp(packageName = pkg, label = label.ifBlank { pkg })
                } else {
                    null
                }
            }.distinctBy { it.packageName }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun launchInstalledBtPhoneApp(context: Context, app: HeadUnitBtPhoneApp, number: String): Boolean {
        val cleaned = cleanDialablePhoneNumber(number)
        if (cleaned.isNotBlank()) {
            copyNumberToClipboard(context, cleaned)
            try {
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleaned)}")).apply {
                    setPackage(app.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (dialIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(dialIntent)
                    return true
                }
            } catch (_: Exception) {
            }
        }
        return try {
            val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null) {
                context.startActivity(launch)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun openSystemPhoneAppUnsafe(context: Context, number: String, useDirectCall: Boolean): Boolean {
        val cleaned = cleanDialablePhoneNumber(number)
        return try {
            val intent = if (cleaned.isNotBlank()) {
                val action = if (useDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
                Intent(action, Uri.parse("tel:${Uri.encode(cleaned)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_DIAL).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}

class HeadUnitBluetoothHfpClient(private val context: Context) {
    private var adapter: BluetoothAdapter? = null
    private var proxy: BluetoothProfile? = null
    private var listener: BluetoothProfile.ServiceListener? = null

    @SuppressLint("MissingPermission")
    fun bind() {
        if (proxy != null) return
        try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
            val btAdapter = manager.adapter ?: return
            adapter = btAdapter
            val serviceListener = object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, p: BluetoothProfile?) {
                    if (profile == PROFILE_HEADSET_CLIENT) {
                        proxy = p
                    }
                }

                override fun onServiceDisconnected(profile: Int) {
                    if (profile == PROFILE_HEADSET_CLIENT) {
                        proxy = null
                    }
                }
            }
            listener = serviceListener
            btAdapter.getProfileProxy(context, serviceListener, PROFILE_HEADSET_CLIENT)
        } catch (_: Throwable) {
        }
    }

    @SuppressLint("MissingPermission")
    fun hasConnectedHfpDevice(): Boolean {
        val activeProxy = proxy ?: return false
        return try {
            activeProxy.connectedDevices.isNotEmpty()
        } catch (_: Throwable) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun dialNumber(number: String): ActiveHfpCallInfo? {
        val cleaned = cleanDialablePhoneNumber(number)
        if (cleaned.isBlank()) return null
        val activeProxy = proxy ?: return null
        return try {
            val devices = activeProxy.connectedDevices
            val device: BluetoothDevice = devices.firstOrNull() ?: return null
            val devName = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "الجوال المرتبط" }
            val proxyClass = activeProxy.javaClass

            val dialStringMethod = runCatching {
                proxyClass.getMethod("dial", BluetoothDevice::class.java, String::class.java)
            }.getOrNull()
            if (dialStringMethod != null) {
                val result = dialStringMethod.invoke(activeProxy, device, cleaned)
                if (result != false) {
                    return ActiveHfpCallInfo(number = cleaned, deviceName = devName)
                }
            }

            val dialUriMethod = runCatching {
                proxyClass.getMethod("dial", BluetoothDevice::class.java, Uri::class.java)
            }.getOrNull()
            if (dialUriMethod != null) {
                val result = dialUriMethod.invoke(activeProxy, device, Uri.parse("tel:$cleaned"))
                if (result != false) {
                    return ActiveHfpCallInfo(number = cleaned, deviceName = devName)
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun terminateActiveCall(): Boolean {
        val activeProxy = proxy ?: return false
        return try {
            val device = activeProxy.connectedDevices.firstOrNull() ?: return false
            val proxyClass = activeProxy.javaClass
            val getCalls = runCatching {
                proxyClass.getMethod("getCurrentCalls", BluetoothDevice::class.java)
            }.getOrNull()
            val calls = (getCalls?.invoke(activeProxy, device) as? List<*>)?.filterNotNull().orEmpty()
            val terminateMethod = proxyClass.methods.firstOrNull {
                it.name == "terminateCall" && it.parameterTypes.size == 2
            }
            if (calls.isNotEmpty() && terminateMethod != null) {
                terminateMethod.invoke(activeProxy, device, calls.first())
                return true
            }
            val rejectMethod = runCatching {
                proxyClass.getMethod("rejectCall", BluetoothDevice::class.java)
            }.getOrNull()
            if (rejectMethod != null) {
                rejectMethod.invoke(activeProxy, device)
                return true
            }
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun release() {
        try {
            val activeProxy = proxy
            if (activeProxy != null) {
                adapter?.closeProfileProxy(PROFILE_HEADSET_CLIENT, activeProxy)
            }
        } catch (_: Throwable) {
        } finally {
            proxy = null
            listener = null
        }
    }
}
