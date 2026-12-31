package com.example.data.telemetry

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

data class CanbusSignalUpdate(
    val turnSignal: TurnSignalState? = null,
    val headlightsOn: Boolean? = null,
    val sourceLabelAr: String = "كانبس الشاشة"
)

/**
 * Pure-Kotlin parser for common standalone Android head-unit Canbus broadcasts:
 * - FYT / Syu (e.g. UIS7862 / Mekede / Teyes / Navifly)
 * - TS10 / Topway / Forfan
 * - MTC / HCT / Rockchip PX5/PX6 / generic Car Canbus bridges
 */
object CanbusIntentParser {
    val SUPPORTED_ACTIONS: List<String> = listOf(
        // FYT / Syu
        "com.syu.ms.canbus.report",
        "com.syu.canbus.action.SIGNAL",
        "com.fyt.canbus.action.LIGHT",
        "com.fyt.action.ILL",
        // TS10 / Topway / TW
        "com.ts.MainUI.action.CANBUS_DATA",
        "com.ts.canbus.action.TURN_SIGNAL",
        "com.ts.canbus.action.ILL",
        "com.tw.action.CANBUS",
        // MTC / HCT / Generic Android Head-Unit Canbus
        "com.microntek.canbusdisplay",
        "com.microntek.ill",
        "com.hct.canbus.action.DATA",
        "com.android.canbus.action.CAR_INFO",
        "com.car.canbus.action.SIGNAL",
        "android.intent.action.CAR_ILL_CHANGED",
        "android.intent.action.HEADLIGHT_STATE_CHANGED",
        "android.intent.action.TURN_SIGNAL_CHANGED"
    )

    private val HEADLIGHT_KEYS = setOf(
        "ill",
        "illumination",
        "ill_state",
        "ill_on",
        "headlight",
        "headlights",
        "headlight_on",
        "night_mode",
        "nightmode",
        "lamp",
        "light",
        "small_light",
        "low_beam",
        "car_light",
        "backlight_night"
    )

    private val COMBINED_TURN_KEYS = setOf(
        "turn_signal",
        "turnsignal",
        "turn",
        "turn_state",
        "turn_light",
        "blinker",
        "indicator",
        "direction"
    )

    private val LEFT_TURN_KEYS = setOf(
        "turn_left",
        "left_turn",
        "left_signal",
        "left_blinker",
        "left_light",
        "left"
    )

    private val RIGHT_TURN_KEYS = setOf(
        "turn_right",
        "right_turn",
        "right_signal",
        "right_blinker",
        "right_light",
        "right"
    )

    private val HAZARD_KEYS = setOf(
        "hazard",
        "hazard_light",
        "hazard_on",
        "double_flash",
        "emergency_flash",
        "warning_light"
    )

    fun parsePayload(action: String?, extras: Map<String, Any?>): CanbusSignalUpdate? {
        if (extras.isEmpty()) return null
        val normalizedExtras = HashMap<String, Any?>(extras.size)
        for ((k, v) in extras) {
            normalizedExtras[k.trim().lowercase(Locale.US)] = v
        }

        // 1. Parse headlights / ILL state
        var headlights: Boolean? = null
        for (key in HEADLIGHT_KEYS) {
            if (normalizedExtras.containsKey(key)) {
                val parsed = parseBooleanSignal(normalizedExtras[key])
                if (parsed != null) {
                    headlights = parsed
                    break
                }
            }
        }
        // Special action-scoped fallback when action explicitly indicates ILL with generic "state"/"value"/"status"
        if (headlights == null && action != null) {
            val lowerAction = action.lowercase(Locale.US)
            if (lowerAction.contains("ill") || lowerAction.contains("headlight") || lowerAction.contains("light")) {
                val genericVal = normalizedExtras["state"] ?: normalizedExtras["value"] ?: normalizedExtras["status"]
                headlights = parseBooleanSignal(genericVal)
            }
        }

        // 2. Parse turn signals (separate flags take priority when present, else combined enum/int)
        var leftFlag: Boolean? = null
        for (key in LEFT_TURN_KEYS) {
            if (normalizedExtras.containsKey(key)) {
                leftFlag = parseBooleanSignal(normalizedExtras[key])
                if (leftFlag != null) break
            }
        }
        var rightFlag: Boolean? = null
        for (key in RIGHT_TURN_KEYS) {
            if (normalizedExtras.containsKey(key)) {
                rightFlag = parseBooleanSignal(normalizedExtras[key])
                if (rightFlag != null) break
            }
        }
        var hazardFlag: Boolean? = null
        for (key in HAZARD_KEYS) {
            if (normalizedExtras.containsKey(key)) {
                hazardFlag = parseBooleanSignal(normalizedExtras[key])
                if (hazardFlag != null) break
            }
        }

        var turnSignal: TurnSignalState? = when {
            hazardFlag == true -> TurnSignalState.HAZARD
            leftFlag == true && rightFlag == true -> TurnSignalState.HAZARD
            leftFlag == true -> TurnSignalState.LEFT
            rightFlag == true -> TurnSignalState.RIGHT
            leftFlag == false || rightFlag == false || hazardFlag == false -> TurnSignalState.NONE
            else -> null
        }

        if (turnSignal == null) {
            for (key in COMBINED_TURN_KEYS) {
                if (normalizedExtras.containsKey(key)) {
                    val parsed = parseCombinedTurnSignal(normalizedExtras[key])
                    if (parsed != null) {
                        turnSignal = parsed
                        break
                    }
                }
            }
        }

        if (turnSignal == null && action != null && action.lowercase(Locale.US).contains("turn")) {
            val genericVal = normalizedExtras["state"] ?: normalizedExtras["value"] ?: normalizedExtras["status"]
            turnSignal = parseCombinedTurnSignal(genericVal)
        }

        if (headlights == null && turnSignal == null) return null

        val sourceLabel = when {
            action == null -> "كانبس الشاشة"
            action.contains("syu", ignoreCase = true) || action.contains("fyt", ignoreCase = true) -> "كانبس FYT/Syu"
            action.contains(".ts.", ignoreCase = true) || action.contains(".tw.", ignoreCase = true) -> "كانبس TS10/Topway"
            action.contains("microntek", ignoreCase = true) || action.contains("hct", ignoreCase = true) -> "كانبس MTC"
            else -> "كانبس الشاشة"
        }

        return CanbusSignalUpdate(
            turnSignal = turnSignal,
            headlightsOn = headlights,
            sourceLabelAr = sourceLabel
        )
    }

    private fun parseBooleanSignal(value: Any?): Boolean? = when (value) {
        is Boolean -> value
        is Number -> when (value.toInt()) {
            0 -> false
            in 1..255 -> true
            else -> null
        }
        is String -> when (value.trim().lowercase(Locale.US)) {
            "1", "true", "on", "yes", "night", "active", "high", "enabled" -> true
            "0", "false", "off", "no", "day", "inactive", "low", "disabled" -> false
            else -> null
        }
        else -> null
    }

    private fun parseCombinedTurnSignal(value: Any?): TurnSignalState? = when (value) {
        is Number -> when (value.toInt()) {
            0 -> TurnSignalState.NONE
            1 -> TurnSignalState.LEFT
            2 -> TurnSignalState.RIGHT
            3 -> TurnSignalState.HAZARD
            else -> null
        }
        is String -> when (value.trim().lowercase(Locale.US)) {
            "0", "none", "off", "cancel", "clear" -> TurnSignalState.NONE
            "1", "left", "turn_left", "l" -> TurnSignalState.LEFT
            "2", "right", "turn_right", "r" -> TurnSignalState.RIGHT
            "3", "hazard", "both", "double", "emergency", "all", "lr" -> TurnSignalState.HAZARD
            else -> null
        }
        else -> null
    }
}

/**
 * Lightweight, dynamically registered Canbus BroadcastReceiver for standalone Android head units.
 * Registers only when [setEnabled(true)] is called, unregisters cleanly on disable/release,
 * and enforces a 2.5-second safety timeout on active turn signals so stale broadcasts never stick.
 */
class CanbusSignalReceiver(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onSignalReceived: (CanbusSignalUpdate) -> Unit,
    private val onTurnSignalTimeout: () -> Unit
) {
    companion object {
        const val TURN_SIGNAL_TIMEOUT_MS: Long = 2_500L
    }

    @Volatile
    private var isRegistered: Boolean = false
    private var turnSignalTimeoutJob: Job? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val bundle = intent.extras ?: return
            val keySet = runCatching { bundle.keySet() }.getOrNull() ?: return
            if (keySet.isEmpty()) return

            val extrasMap = HashMap<String, Any?>(keySet.size)
            for (key in keySet) {
                @Suppress("DEPRECATION")
                extrasMap[key] = runCatching { bundle.get(key) }.getOrNull()
            }

            val update = CanbusIntentParser.parsePayload(action, extrasMap) ?: return
            if (update.turnSignal != null) {
                turnSignalTimeoutJob?.cancel()
                if (update.turnSignal != TurnSignalState.NONE) {
                    turnSignalTimeoutJob = scope.launch {
                        delay(TURN_SIGNAL_TIMEOUT_MS)
                        onTurnSignalTimeout()
                    }
                }
            }
            onSignalReceived(update)
        }
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled) {
            registerIfNeeded()
        } else {
            unregisterIfNeeded()
        }
    }

    @Synchronized
    private fun registerIfNeeded() {
        if (isRegistered) return
        val filter = IntentFilter().apply {
            CanbusIntentParser.SUPPORTED_ACTIONS.forEach { addAction(it) }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            isRegistered = true
        }
    }

    @Synchronized
    private fun unregisterIfNeeded() {
        turnSignalTimeoutJob?.cancel()
        turnSignalTimeoutJob = null
        if (!isRegistered) return
        runCatching {
            context.unregisterReceiver(receiver)
        }
        isRegistered = false
        onTurnSignalTimeout()
    }

    fun release() {
        unregisterIfNeeded()
    }
}
