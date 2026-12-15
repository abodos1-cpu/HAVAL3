package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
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
private const val LEAD_IN_SILENCE_MS = 450L
private const val ATHKAR_SPEECH_RATE = 0.74f
private const val ATHKAR_SPEECH_PITCH = 0.76f
private const val ATHKAR_FOCUS_FALLBACK_TIMEOUT_MS = 14_000L

internal data class VoiceCandidateInfo(
    val name: String,
    val languageTag: String,
    val isNetworkRequired: Boolean = false,
    val features: Set<String> = emptySet()
)

internal fun prepareAthkarSpeechText(rawText: String): String {
    val clean = rawText.trim()
    if (clean.isEmpty()) return ""
    return when (clean) {
        "بسم الله توكلت على الله" ->
            "بسمِ الله،، تَوَكَّلْتُ على الله."
        "بسم الله توكلت على الله، ولا حول ولا قوة إلا بالله" ->
            "بسمِ الله،، تَوَكَّلْتُ على الله،، ولا حولَ ولا قوَّةَ إلا بالله."
        else -> {
            val normalizedCommas = clean
                .replace("، ", "،، ")
                .replace(", ", "،، ")
            if (normalizedCommas.endsWith(".") || normalizedCommas.endsWith("،")) {
                normalizedCommas
            } else {
                "$normalizedCommas."
            }
        }
    }
}

internal fun selectPreferredMaleArabicVoiceName(candidates: List<VoiceCandidateInfo>): String? {
    if (candidates.isEmpty()) return null

    val maleTokens = listOf(
        "male", "-m-", "_m_", "x-arc", "x-ard", "tarik", "maged", "majid",
        "naayf", "hamed", "zayd", "omar", "fahd", "khaled", "salman", "hassan"
    )
    val femaleTokens = listOf(
        "female", "woman", "-f-", "_f_", "x-arz", "x-are", "x-ara",
        "laila", "salma", "hoda", "zeina", "fatima", "nora", "mariam", "rana", "amira", "sara"
    )

    var bestName: String? = null
    var bestScore = Int.MIN_VALUE

    for (voice in candidates) {
        val lang = voice.languageTag.trim().lowercase(Locale.US).replace('_', '-')
        if (!lang.startsWith("ar")) continue

        val lowerName = voice.name.lowercase(Locale.US)
        val lowerFeatures = voice.features.joinToString(" ") { it.lowercase(Locale.US) }
        val combinedMeta = "$lowerName $lowerFeatures"

        var score = 0
        if (lang == "ar-sa" || lang.startsWith("ar-sa-")) score += 30
        else if (lang == "ar-xa" || lang.startsWith("ar-xa-")) score += 24
        else if (lang == "ar-ae" || lang == "ar-kw" || lang == "ar-qa") score += 20
        else if (lang == "ar-eg") score += 12
        else score += 6

        if (!voice.isNetworkRequired) {
            score += 22
        }
        if (maleTokens.any { token -> combinedMeta.contains(token) }) {
            score += 120
        }
        if (femaleTokens.any { token -> combinedMeta.contains(token) }) {
            score -= 140
        }

        if (score > bestScore) {
            bestScore = score
            bestName = voice.name
        }
    }

    return bestName
}

class AthkarVoicePlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val onSpeechDuckActive: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val workerLock = Any()
    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null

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

    @Volatile
    private var activeSpeechId: String? = null

    private val lastTriggerLock = Any()
    private var lastTriggerKey: String? = null
    private var lastTriggerElapsedMs: Long = 0L

    private fun ensureWorkerHandler(): Handler? {
        if (isReleased.get()) return null
        synchronized(workerLock) {
            if (isReleased.get()) return null
            val existing = workerHandler
            if (existing != null) return existing
            val thread = HandlerThread("AthkarTtsWorker").apply { start() }
            val handler = Handler(thread.looper)
            workerThread = thread
            workerHandler = handler
            return handler
        }
    }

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
        val preparedText = prepareAthkarSpeechText(text)
        if (preparedText.isEmpty()) return

        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        if (!shouldAcceptTrigger(triggerKey, nowElapsed, debounceMs)) return

        val handler = ensureWorkerHandler() ?: return
        handler.post {
            if (isReleased.get()) return@post
            ensureTtsInitializedAndSpeakOnWorker(handler, preparedText)
        }
    }

    private fun ensureTtsInitializedAndSpeakOnWorker(handler: Handler, preparedText: String) {
        if (isReleased.get()) return
        val existing = tts
        if (existing != null && ttsReady) {
            speakNowOnWorker(existing, preparedText)
            return
        }

        pendingUtterance = preparedText
        if (!isInitializing.compareAndSet(false, true)) return

        try {
            var createdTts: TextToSpeech? = null
            createdTts = TextToSpeech(appContext) { status ->
                handler.post {
                    isInitializing.set(false)
                    val engine = createdTts
                    if (isReleased.get() || engine == null) {
                        runCatching { engine?.shutdown() }
                        return@post
                    }
                    if (status == TextToSpeech.SUCCESS) {
                        val configured = configureArabicReverentMaleVoice(engine)
                        if (configured) {
                            configureAudioAttributes(engine)
                            attachProgressListener(engine, handler)
                            tts = engine
                            ttsReady = true
                            val nextToSpeak = pendingUtterance
                            pendingUtterance = null
                            if (!nextToSpeak.isNullOrBlank()) {
                                speakNowOnWorker(engine, nextToSpeak)
                            }
                        } else {
                            Log.w(TAG, "No Arabic TTS language available on device")
                            ttsReady = false
                            pendingUtterance = null
                            runCatching { engine.shutdown() }
                        }
                    } else {
                        Log.w(TAG, "TextToSpeech init failed with status=$status")
                        ttsReady = false
                        pendingUtterance = null
                        runCatching { engine.shutdown() }
                    }
                }
            }
        } catch (e: Exception) {
            isInitializing.set(false)
            Log.w(TAG, "Unable to construct TextToSpeech", e)
        }
    }

    private fun configureArabicReverentMaleVoice(engine: TextToSpeech): Boolean {
        val candidates = listOf(
            Locale("ar", "SA"),
            Locale("ar", "AE"),
            Locale("ar")
        )
        var languageConfigured = false
        for (loc in candidates) {
            val res = runCatching { engine.setLanguage(loc) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                languageConfigured = true
                break
            }
        }
        if (!languageConfigured) return false

        runCatching {
            val voices = engine.voices.orEmpty()
            val candidateDtos = voices.map { v ->
                VoiceCandidateInfo(
                    name = v.name.orEmpty(),
                    languageTag = v.locale?.toLanguageTag().orEmpty(),
                    isNetworkRequired = v.isNetworkConnectionRequired,
                    features = v.features?.map { it.toString() }?.toSet().orEmpty()
                )
            }
            val preferredName = selectPreferredMaleArabicVoiceName(candidateDtos)
            if (!preferredName.isNullOrBlank()) {
                voices.firstOrNull { it.name == preferredName }?.let { chosen ->
                    engine.setVoice(chosen)
                }
            }
        }

        // Calm, unhurried, slightly deep vocal tone for clear & reverent Athkar recitation
        runCatching { engine.setPitch(ATHKAR_SPEECH_PITCH) }
        runCatching { engine.setSpeechRate(ATHKAR_SPEECH_RATE) }
        return true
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

    private fun attachProgressListener(engine: TextToSpeech, handler: Handler) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId == activeSpeechId) {
                    onSpeechDuckActive(true)
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == activeSpeechId) {
                    handler.post {
                        if (utteranceId == activeSpeechId) {
                            finishSpeechFocusOnWorker()
                        }
                    }
                }
            }

            @Deprecated("Deprecated in Android Lollipop")
            override fun onError(utteranceId: String?) {
                if (utteranceId == activeSpeechId) {
                    handler.post {
                        if (utteranceId == activeSpeechId) {
                            finishSpeechFocusOnWorker()
                        }
                    }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == activeSpeechId) {
                    handler.post {
                        if (utteranceId == activeSpeechId) {
                            finishSpeechFocusOnWorker()
                        }
                    }
                }
            }
        })
    }

    private fun speakNowOnWorker(engine: TextToSpeech, preparedText: String) {
        if (isReleased.get()) return
        val id = "athkar_${utteranceSeq.incrementAndGet()}"
        val leadInId = "${id}_leadin"
        activeSpeechId = id

        // Re-apply reverent male cadence in case vendor TTS resets engine params across utterances
        runCatching { engine.setPitch(ATHKAR_SPEECH_PITCH) }
        runCatching { engine.setSpeechRate(ATHKAR_SPEECH_RATE) }

        requestTransientDuckFocusOnWorker()
        onSpeechDuckActive(true)

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }

        // Pre-warm stream & ducking for 450ms so the first word ("بسم الله") is never clipped on head units
        runCatching {
            engine.playSilentUtterance(LEAD_IN_SILENCE_MS, TextToSpeech.QUEUE_FLUSH, leadInId)
        }

        val result = runCatching {
            engine.speak(preparedText, TextToSpeech.QUEUE_ADD, params, id)
        }.getOrDefault(TextToSpeech.ERROR)

        if (result == TextToSpeech.ERROR) {
            finishSpeechFocusOnWorker()
            return
        }

        // Safety fallback timeout so ducking/focus always restores even on silent/broken head-unit TTS engines
        focusReleaseJob?.cancel()
        focusReleaseJob = scope.launch(Dispatchers.Default) {
            try {
                delay(ATHKAR_FOCUS_FALLBACK_TIMEOUT_MS)
                if (activeSpeechId == id && !isReleased.get()) {
                    workerHandler?.post {
                        if (activeSpeechId == id) {
                            finishSpeechFocusOnWorker()
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    private fun requestTransientDuckFocusOnWorker() {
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

    private fun finishSpeechFocusOnWorker() {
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
        focusReleaseJob?.cancel()
        pendingUtterance = null
        val handlerToStop: Handler?
        val threadToQuit: HandlerThread?
        synchronized(workerLock) {
            handlerToStop = workerHandler
            threadToQuit = workerThread
            workerHandler = null
            workerThread = null
        }
        val shutdownBlock: () -> Unit = {
            finishSpeechFocusOnWorker()
            val existing = tts
            tts = null
            ttsReady = false
            runCatching { existing?.stop() }
            runCatching { existing?.shutdown() }
            runCatching { threadToQuit?.quitSafely() }
        }
        if (handlerToStop != null && handlerToStop.post(shutdownBlock)) {
            return
        }
        // Fallback when release() happens before workerThread was ever started
        scope.launch(Dispatchers.IO) {
            shutdownBlock()
        }
    }
}
