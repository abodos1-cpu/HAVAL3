package com.example.data.audio

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import com.example.data.telemetry.ActiveRoadHazardAlert
import com.example.data.telemetry.RoadHazardType
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Announces approaching personal road hazards using a distinct warning chime followed by the
 * unified Gemini TTS `"Puck"` voice via [UnifiedPuckVoiceEngine].
 *
 * Completely free of Android's robotic `TextToSpeech` — repeated road hazard warnings replay
 * instantaneously from `cacheDir/puck_tts_cache/` in Puck's voice, and uncached offline alerts
 * play only the distinct warning chime alongside the visual HUD banner.
 */
class RoadHazardVoiceAnnouncer(
    context: Context,
    private val scope: CoroutineScope,
    private val isAthkarBusy: () -> Boolean,
    private val onSpeechDuckActive: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val unifiedVoice: UnifiedPuckVoiceEngine = UnifiedPuckVoiceEngine.getInstance(appContext)

    private val isReleased = AtomicBoolean(false)
    private val toneLock = Any()
    private var toneGenerator: ToneGenerator? = null

    fun announceApproachingHazard(alert: ActiveRoadHazardAlert, voiceEnabled: Boolean) {
        if (isReleased.get()) return
        // Never interrupt an active Athkar recitation — visual HUD banner still displays silently.
        if (isAthkarBusy()) return

        if (voiceEnabled) {
            val spoken = buildSpokenAlertArabic(alert)
            unifiedVoice.speak(
                textAr = spoken,
                priority = PuckSpeechPriority.SAFETY_ALERT,
                allowOverAthkar = false,
                preChime = { playDistinctHazardChime(alert) },
                preChimeDelayMs = 260L,
                playSubtleChimeIfUncachedOffline = false
            )
        } else {
            scope.launch(Dispatchers.Default) {
                if (isReleased.get() || isAthkarBusy()) return@launch
                onSpeechDuckActive(true)
                playDistinctHazardChime(alert)
                kotlinx.coroutines.delay(450L)
                if (!unifiedVoice.isSpeaking.value) {
                    onSpeechDuckActive(false)
                }
            }
        }
    }

    fun announceRolloverDanger(spokenArabic: String) {
        if (isReleased.get()) return
        val cleanText = spokenArabic.trim()
        if (cleanText.isEmpty()) return

        unifiedVoice.speak(
            textAr = cleanText,
            priority = PuckSpeechPriority.CRITICAL_DANGER,
            bundledClip = PuckVoiceClip.ROLLOVER_DANGER,
            speakDynamicAfterClip = false,
            allowOverAthkar = true,
            preChime = { playUrgentRolloverChime() },
            preChimeDelayMs = 240L,
            playSubtleChimeIfUncachedOffline = false
        )
    }

    /**
     * Routes advisor speech cleanly through the unified Puck voice engine.
     */
    fun speakAdvisorResponse(spokenArabic: String) {
        if (isReleased.get() || isAthkarBusy()) return
        val cleanText = UnifiedPuckVoiceEngine.sanitizeArabicForSpeech(spokenArabic)
        if (cleanText.isEmpty()) return

        unifiedVoice.speak(
            textAr = cleanText,
            priority = PuckSpeechPriority.ADVISOR,
            allowOverAthkar = false
        )
    }

    fun stopAdvisorSpeech() {
        unifiedVoice.stop()
    }

    fun playSavedConfirmationChime() {
        if (isReleased.get() || isAthkarBusy()) return
        scope.launch(Dispatchers.Default) {
            synchronized(toneLock) {
                runCatching {
                    val gen = toneGenerator ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85).also {
                        toneGenerator = it
                    }
                    gen.startTone(ToneGenerator.TONE_PROP_ACK, 180)
                }
            }
        }
    }

    private fun playUrgentRolloverChime() {
        synchronized(toneLock) {
            runCatching {
                val gen = toneGenerator ?: ToneGenerator(AudioManager.STREAM_ALARM, 95).also {
                    toneGenerator = it
                }
                gen.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 420)
            }
        }
    }

    private fun playDistinctHazardChime(alert: ActiveRoadHazardAlert) {
        synchronized(toneLock) {
            runCatching {
                val gen = toneGenerator ?: ToneGenerator(AudioManager.STREAM_ALARM, 90).also {
                    toneGenerator = it
                }
                val (toneType, durationMs) = when {
                    alert.isOverCameraLimit -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD to 420
                    alert.hazard.type == RoadHazardType.SPEED_CAMERA -> ToneGenerator.TONE_PROP_BEEP2 to 260
                    alert.hazard.type == RoadHazardType.POTHOLE_UNPAVED -> ToneGenerator.TONE_CDMA_PIP to 300
                    else -> ToneGenerator.TONE_PROP_BEEP2 to 240
                }
                gen.startTone(toneType, durationMs)
            }
        }
    }

    internal fun buildSpokenAlertArabic(alert: ActiveRoadHazardAlert): String {
        val roundedMeters = ((alert.distanceMeters + 25) / 50) * 50
        val distPhrase = when {
            roundedMeters <= 50 -> "أمامك مباشرة"
            else -> "بعد $roundedMeters متر"
        }
        return when (alert.hazard.type) {
            RoadHazardType.SPEED_CAMERA -> {
                val limit = alert.hazard.speedLimitKmh
                if (limit != null) {
                    "انتبه، كاميرا سرعة $limit $distPhrase"
                } else {
                    "انتبه، كاميرا رصد سرعة $distPhrase"
                }
            }
            RoadHazardType.SPEED_BUMP -> "انتبه، مطب قوي $distPhrase"
            RoadHazardType.POTHOLE_UNPAVED -> "انتبه، حفرة أو ردمية $distPhrase"
            RoadHazardType.ROAD_DANGER -> "انتبه، خطر على الطريق $distPhrase"
        }
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        synchronized(toneLock) {
            runCatching { toneGenerator?.release() }
            toneGenerator = null
        }
    }
}
