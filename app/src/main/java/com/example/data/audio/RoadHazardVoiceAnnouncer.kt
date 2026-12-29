package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.telemetry.ActiveRoadHazardAlert
import com.example.data.telemetry.RoadHazardType
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HAZARD_AUDIO_TAG = "RoadHazardAnnouncer"

/**
 * Announces approaching personal road hazards using a distinct warning tone plus optional
 * offline Arabic TextToSpeech. Never interrupts active Athkar recitations and gently ducks
 * background media audio while announcing.
 */
class RoadHazardVoiceAnnouncer(
    context: Context,
    private val scope: CoroutineScope,
    private val isAthkarBusy: () -> Boolean,
    private val onSpeechDuckActive: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val isReleased = AtomicBoolean(false)
    private val ttsLock = Any()
    private var tts: TextToSpeech? = null
    @Volatile
    private var isTtsReady: Boolean = false
    @Volatile
    private var isArabicAvailable: Boolean = false

    private val toneLock = Any()
    private var toneGenerator: ToneGenerator? = null
    private var focusRequest: AudioFocusRequest? = null
    private var focusReleaseJob: Job? = null

    private fun ensureTtsInitialized() {
        if (isReleased.get()) return
        synchronized(ttsLock) {
            if (tts != null) return
            runCatching {
                tts = TextToSpeech(appContext) { status ->
                    if (isReleased.get()) return@TextToSpeech
                    if (status == TextToSpeech.SUCCESS) {
                        synchronized(ttsLock) {
                            val engine = tts ?: return@TextToSpeech
                            val arLocale = Locale.forLanguageTag("ar-SA")
                            val langRes = engine.setLanguage(arLocale)
                            val fallbackRes = if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                                engine.setLanguage(Locale.forLanguageTag("ar"))
                            } else {
                                langRes
                            }
                            isArabicAvailable = fallbackRes != TextToSpeech.LANG_MISSING_DATA &&
                                fallbackRes != TextToSpeech.LANG_NOT_SUPPORTED
                            engine.setSpeechRate(1.06f)
                            engine.setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build()
                            )
                            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {
                                    onSpeechDuckActive(true)
                                }

                                override fun onDone(utteranceId: String?) {
                                    finishFocus()
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) {
                                    finishFocus()
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    finishFocus()
                                }
                            })
                            isTtsReady = true
                        }
                    }
                }
            }.onFailure {
                Log.w(HAZARD_AUDIO_TAG, "TTS initialization skipped on this device")
            }
        }
    }

    fun announceApproachingHazard(alert: ActiveRoadHazardAlert, voiceEnabled: Boolean) {
        if (isReleased.get()) return
        // Never interrupt an active Athkar recitation — visual HUD banner still displays silently.
        if (isAthkarBusy()) return

        ensureTtsInitialized()

        scope.launch(Dispatchers.Default) {
            if (isReleased.get() || isAthkarBusy()) return@launch
            requestDuckFocus()
            onSpeechDuckActive(true)

            playDistinctHazardChime(alert)

            if (voiceEnabled && isTtsReady && isArabicAvailable && !isAthkarBusy()) {
                delay(280L)
                val spoken = buildSpokenAlertArabic(alert)
                val spoke = synchronized(ttsLock) {
                    val engine = tts
                    if (engine != null && !isReleased.get()) {
                        runCatching {
                            engine.speak(
                                spoken,
                                TextToSpeech.QUEUE_FLUSH,
                                null,
                                "road_hazard_${alert.alertEventToken}"
                            ) == TextToSpeech.SUCCESS
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                }
                if (spoke) {
                    scheduleSafetyRelease(5_500L)
                    return@launch
                }
            }

            scheduleSafetyRelease(900L)
        }
    }

    fun announceRolloverDanger(spokenArabic: String) {
        if (isReleased.get() || isAthkarBusy()) return
        val cleanText = spokenArabic.trim()
        if (cleanText.isEmpty()) return

        ensureTtsInitialized()

        scope.launch(Dispatchers.Default) {
            if (isReleased.get() || isAthkarBusy()) return@launch
            requestDuckFocus()
            onSpeechDuckActive(true)

            synchronized(toneLock) {
                runCatching {
                    val gen = toneGenerator ?: ToneGenerator(AudioManager.STREAM_ALARM, 95).also {
                        toneGenerator = it
                    }
                    gen.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 420)
                }
            }

            if (isTtsReady && isArabicAvailable && !isAthkarBusy()) {
                delay(260L)
                val spoke = synchronized(ttsLock) {
                    val engine = tts
                    if (engine != null && !isReleased.get()) {
                        runCatching {
                            engine.speak(
                                cleanText,
                                TextToSpeech.QUEUE_FLUSH,
                                null,
                                "offroad_rollover_${System.currentTimeMillis()}"
                            ) == TextToSpeech.SUCCESS
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                }
                if (spoke) {
                    scheduleSafetyRelease(4_500L)
                    return@launch
                }
            }

            scheduleSafetyRelease(950L)
        }
    }

    /**
     * Speaks a Smart Car-Owner Advisor response or proactive alert aloud in Arabic (ar-SA),
     * gently ducking media audio and avoiding interruption of active Athkar recitations.
     */
    fun speakAdvisorResponse(spokenArabic: String) {
        if (isReleased.get() || isAthkarBusy()) return
        val cleanText = spokenArabic
            .replace(Regex("[*_#`•—–]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(520)
        if (cleanText.isEmpty()) return

        ensureTtsInitialized()

        scope.launch(Dispatchers.Default) {
            if (isReleased.get() || isAthkarBusy()) return@launch
            // Give cold TTS engine a brief window to finish initializing on first invocation
            var waitedMs = 0L
            while (!isTtsReady && waitedMs < 1_800L && !isReleased.get()) {
                delay(150L)
                waitedMs += 150L
            }
            if (isReleased.get() || isAthkarBusy() || !isTtsReady || !isArabicAvailable) return@launch

            requestDuckFocus()
            onSpeechDuckActive(true)
            val spoke = synchronized(ttsLock) {
                val engine = tts
                if (engine != null && !isReleased.get()) {
                    runCatching {
                        engine.speak(
                            cleanText,
                            TextToSpeech.QUEUE_FLUSH,
                            null,
                            "smart_advisor_${System.currentTimeMillis()}"
                        ) == TextToSpeech.SUCCESS
                    }.getOrDefault(false)
                } else {
                    false
                }
            }
            if (spoke) {
                // Estimate generous safety release based on Arabic speech duration
                val estimatedMs = (cleanText.length * 75L).coerceIn(4_500L, 28_000L)
                scheduleSafetyRelease(estimatedMs)
            } else {
                scheduleSafetyRelease(400L)
            }
        }
    }

    fun stopAdvisorSpeech() {
        synchronized(ttsLock) {
            runCatching { tts?.stop() }
        }
        finishFocus()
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

    private fun scheduleSafetyRelease(delayMs: Long) {
        focusReleaseJob?.cancel()
        focusReleaseJob = scope.launch(Dispatchers.Default) {
            delay(delayMs)
            finishFocus()
        }
    }

    private fun requestDuckFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .build().also { focusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        }
    }

    private fun finishFocus() {
        focusReleaseJob?.cancel()
        onSpeechDuckActive(false)
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        focusReleaseJob?.cancel()
        synchronized(ttsLock) {
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            isTtsReady = false
        }
        synchronized(toneLock) {
            runCatching { toneGenerator?.release() }
            toneGenerator = null
        }
        finishFocus()
    }
}
