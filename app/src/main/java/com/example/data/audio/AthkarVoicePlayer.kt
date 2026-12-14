package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "AthkarVoicePlayer"

class AthkarVoicePlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val onSpeechDuckActive: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val lock = Any()
    private val isReleased = AtomicBoolean(false)
    private val isInitializing = AtomicBoolean(false)
    private val utteranceSeq = AtomicLong(0L)

    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false
    @Volatile
    private var pendingUtterance: String? = null

    private var focusReleaseJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private var activeSpeechId: String? = null

    private val lastTriggerLock = Any()
    private var lastTriggerKey: String? = null
    private var lastTriggerElapsedMs: Long = 0L

    internal fun shouldAcceptTrigger(
        triggerKey: String,
        nowElapsedMs: Long,
        minIntervalMs: Long = 1_200L
    ): Boolean {
        synchronized(lastTriggerLock) {
            if (lastTriggerKey == triggerKey && (nowElapsedMs - lastTriggerElapsedMs) < minIntervalMs) {
                return false
            }
            lastTriggerKey = triggerKey
            lastTriggerElapsedMs = nowElapsedMs
            return true
        }
    }

    fun speakArabic(text: String, triggerKey: String, debounceMs: Long = 1_200L) {
        if (isReleased.get()) return
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        if (!shouldAcceptTrigger(triggerKey, nowElapsed, debounceMs)) return

        scope.launch(Dispatchers.Main.immediate) {
            if (isReleased.get()) return@launch
            ensureTtsInitializedAndSpeak(cleanText)
        }
    }

    private fun ensureTtsInitializedAndSpeak(text: String) {
        if (isReleased.get()) return
        val existing = tts
        if (existing != null && ttsReady) {
            speakNowOnMain(existing, text)
            return
        }

        synchronized(lock) {
            pendingUtterance = text
        }

        if (!isInitializing.compareAndSet(false, true)) return

        try {
            var createdTts: TextToSpeech? = null
            createdTts = TextToSpeech(appContext) { status ->
                isInitializing.set(false)
                val engine = createdTts
                if (isReleased.get() || engine == null) {
                    runCatching { engine?.shutdown() }
                    return@TextToSpeech
                }
                if (status == TextToSpeech.SUCCESS) {
                    val configured = configureArabicLocale(engine)
                    if (configured) {
                        configureAudioAttributes(engine)
                        attachProgressListener(engine)
                        tts = engine
                        ttsReady = true
                        val nextToSpeak = synchronized(lock) {
                            val v = pendingUtterance
                            pendingUtterance = null
                            v
                        }
                        if (!nextToSpeak.isNullOrBlank()) {
                            speakNowOnMain(engine, nextToSpeak)
                        }
                    } else {
                        Log.w(TAG, "No Arabic TTS language available on device")
                        ttsReady = false
                        synchronized(lock) { pendingUtterance = null }
                        runCatching { engine.shutdown() }
                    }
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status=$status")
                    ttsReady = false
                    synchronized(lock) { pendingUtterance = null }
                }
            }
        } catch (e: Exception) {
            isInitializing.set(false)
            Log.w(TAG, "Unable to construct TextToSpeech", e)
        }
    }

    private fun configureArabicLocale(engine: TextToSpeech): Boolean {
        val candidates = listOf(
            Locale("ar", "SA"),
            Locale("ar", "AE"),
            Locale("ar")
        )
        for (loc in candidates) {
            val res = runCatching { engine.setLanguage(loc) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                runCatching { engine.setSpeechRate(0.95f) }
                return true
            }
        }
        return false
    }

    private fun configureAudioAttributes(engine: TextToSpeech) {
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
        }
    }

    private fun attachProgressListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                onSpeechDuckActive(true)
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == activeSpeechId) {
                    finishSpeechFocus()
                }
            }

            @Deprecated("Deprecated in Android Lollipop")
            override fun onError(utteranceId: String?) {
                if (utteranceId == activeSpeechId) {
                    finishSpeechFocus()
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == activeSpeechId) {
                    finishSpeechFocus()
                }
            }
        })
    }

    private fun speakNowOnMain(engine: TextToSpeech, text: String) {
        if (isReleased.get()) return
        val id = "athkar_${utteranceSeq.incrementAndGet()}"
        activeSpeechId = id
        requestTransientDuckFocus()
        onSpeechDuckActive(true)

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val result = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, id)
        }.getOrDefault(TextToSpeech.ERROR)

        if (result == TextToSpeech.ERROR) {
            finishSpeechFocus()
            return
        }

        // Safety fallback timeout so ducking/focus always restores even on silent/broken head-unit TTS engines
        focusReleaseJob?.cancel()
        focusReleaseJob = scope.launch {
            try {
                delay(7_500L)
                if (activeSpeechId == id) {
                    finishSpeechFocus()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    private fun requestTransientDuckFocus() {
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
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun finishSpeechFocus() {
        focusReleaseJob?.cancel()
        activeSpeechId = null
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
        finishSpeechFocus()
        synchronized(lock) { pendingUtterance = null }
        val existing = tts
        tts = null
        ttsReady = false
        runCatching { existing?.stop() }
        runCatching { existing?.shutdown() }
    }
}
