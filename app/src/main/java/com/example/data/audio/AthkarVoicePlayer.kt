package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.advisor.AthkarKind
import java.io.File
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
private const val FALLBACK_TTS_LEAD_IN_SILENCE_MS = 650L
private const val ATHKAR_FALLBACK_SPEECH_RATE = 0.72f
private const val ATHKAR_FALLBACK_SPEECH_PITCH = 0.74f
private const val ATHKAR_FOCUS_FALLBACK_TIMEOUT_MS = 22_000L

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

/**
 * Plays Athkar using authentic human Arabic/Saudi male voice clips synthesized via
 * Firebase AI Logic (`gemini-3.1-flash-tts-preview`) with 700ms digital lead-in silence
 * baked into locally cached WAV files so the opening word is never clipped on car head units.
 */
class AthkarVoicePlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val onSpeechDuckActive: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val geminiTtsService = GeminiAthkarTtsService(appContext)
    private val audioManager: AudioManager? by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val mediaLock = Any()
    private var mediaPlayer: MediaPlayer? = null

    private val workerLock = Any()
    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null

    private val isReleased = AtomicBoolean(false)
    private val isInitializingFallbackTts = AtomicBoolean(false)
    private val utteranceSeq = AtomicLong(0L)

    @Volatile
    private var activePlaybackToken: Long = 0L

    @Volatile
    private var activeVoicePersona: AthkarVoicePersona = AthkarVoicePersona.DEFAULT

    @Volatile
    private var fallbackTts: TextToSpeech? = null

    @Volatile
    private var fallbackTtsReady = false

    @Volatile
    private var pendingFallbackUtterance: String? = null

    @Volatile
    private var activeFallbackSpeechId: String? = null

    private var activeSynthesisJob: Job? = null
    private var focusReleaseJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null

    private val lastTriggerLock = Any()
    private var lastTriggerKey: String? = null
    private var lastTriggerElapsedMs: Long = 0L

    fun setSelectedVoicePersona(persona: AthkarVoicePersona) {
        activeVoicePersona = persona
    }

    fun getCachedVoiceIdsForKind(kind: AthkarKind): Set<String> =
        geminiTtsService.getCachedVoiceIdsForKind(kind)

    suspend fun precacheAllAthkarForVoice(
        persona: AthkarVoicePersona,
        onProgress: (completed: Int, total: Int) -> Unit
    ): Int = geminiTtsService.precacheAllAthkarForVoice(persona, onProgress)

    fun warmCacheStartupAthkar(persona: AthkarVoicePersona) {
        if (isReleased.get()) return
        scope.launch(Dispatchers.IO) {
            listOf(AthkarKind.SCREEN_POWER, AthkarKind.EXIT_HOME).forEach { kind ->
                if (isReleased.get()) return@launch
                val script = AthkarSpeechScripts.vowelledScriptFor(kind)
                if (geminiTtsService.getCachedAudioFile(persona, script) == null) {
                    geminiTtsService.getOrSynthesizeAudio(persona, script)
                }
            }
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

    /**
     * Speaks an Athkar entry using the user's approved human Arabic voice (instant from local
     * WAV cache, or synthesized & cached via Gemini 3.1 Flash TTS). Falls back to on-device
     * offline TTS ONLY if completely offline and uncached so automatic reminders never stay silent.
     */
    fun speakArabic(
        text: String,
        triggerKey: String,
        debounceMs: Long = 1_200L,
        athkarKind: AthkarKind? = null,
        personaOverride: AthkarVoicePersona? = null
    ) {
        if (isReleased.get()) return
        val vowelledText = AthkarSpeechScripts.resolveVowelledText(text, athkarKind)
        if (vowelledText.isEmpty()) return

        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        if (!shouldAcceptTrigger(triggerKey, nowElapsed, debounceMs)) return

        val persona = personaOverride ?: activeVoicePersona
        val token = utteranceSeq.incrementAndGet()
        activePlaybackToken = token

        activeSynthesisJob?.cancel()
        activeSynthesisJob = scope.launch(Dispatchers.IO) {
            try {
                // Fast path: already cached on disk -> play immediately with 0ms latency
                val cached = geminiTtsService.getCachedAudioFile(persona, vowelledText)
                if (cached != null) {
                    if (activePlaybackToken == token && !isReleased.get()) {
                        playWavFileWithDucking(
                            file = cached,
                            token = token,
                            onStarted = {},
                            onFinished = {},
                            onPlaybackError = {
                                speakWithOfflineFallback(text, token)
                            }
                        )
                    }
                    return@launch
                }

                // Synthesize authentic human voice via Firebase AI Logic and cache permanently
                when (val result = geminiTtsService.getOrSynthesizeAudio(persona, vowelledText)) {
                    is AthkarAudioFetchResult.Success -> {
                        if (activePlaybackToken == token && !isReleased.get()) {
                            playWavFileWithDucking(
                                file = result.file,
                                token = token,
                                onStarted = {},
                                onFinished = {},
                                onPlaybackError = {
                                    speakWithOfflineFallback(text, token)
                                }
                            )
                        }
                    }
                    is AthkarAudioFetchResult.Failure -> {
                        Log.w(TAG, "Human Athkar audio unavailable (${result.messageAr}); using offline backup")
                        if (activePlaybackToken == token && !isReleased.get()) {
                            speakWithOfflineFallback(text, token)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during Athkar playback", e)
            }
        }
    }

    /**
     * Auditions a specific human Arabic voice persona inside the Voice Preview Dialog.
     * Transparently propagates real network / Firebase AI errors instead of silently faking
     * playback with robotic device TTS.
     */
    fun previewVoicePersona(
        persona: AthkarVoicePersona,
        kind: AthkarKind,
        onLoading: () -> Unit,
        onPlaybackStarted: () -> Unit,
        onPlaybackFinished: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (isReleased.get()) return
        val vowelledText = AthkarSpeechScripts.vowelledScriptFor(kind)
        val token = utteranceSeq.incrementAndGet()
        activePlaybackToken = token

        stopActiveMediaAndFallbackOnly()
        activeSynthesisJob?.cancel()
        onLoading()

        activeSynthesisJob = scope.launch(Dispatchers.IO) {
            try {
                when (val result = geminiTtsService.getOrSynthesizeAudio(persona, vowelledText)) {
                    is AthkarAudioFetchResult.Success -> {
                        if (activePlaybackToken != token || isReleased.get()) return@launch
                        playWavFileWithDucking(
                            file = result.file,
                            token = token,
                            onStarted = {
                                if (activePlaybackToken == token) onPlaybackStarted()
                            },
                            onFinished = {
                                if (activePlaybackToken == token) onPlaybackFinished()
                            },
                            onPlaybackError = { msg ->
                                if (activePlaybackToken == token) onError(msg)
                            }
                        )
                    }
                    is AthkarAudioFetchResult.Failure -> {
                        if (activePlaybackToken == token && !isReleased.get()) {
                            onError(result.messageAr)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice preview failed for persona=${persona.id}", e)
                if (activePlaybackToken == token && !isReleased.get()) {
                    onError("تعذر تشغيل معاينة الصوت حالياً. أعد المحاولة.")
                }
            }
        }
    }

    fun stopPlayback() {
        activePlaybackToken = utteranceSeq.incrementAndGet()
        activeSynthesisJob?.cancel()
        activeSynthesisJob = null
        stopActiveMediaAndFallbackOnly()
        finishSpeechFocus()
    }

    private fun stopActiveMediaAndFallbackOnly() {
        synchronized(mediaLock) {
            val existing = mediaPlayer
            mediaPlayer = null
            if (existing != null) {
                runCatching { existing.setOnCompletionListener(null) }
                runCatching { existing.setOnErrorListener(null) }
                runCatching { if (existing.isPlaying) existing.stop() }
                runCatching { existing.reset() }
                runCatching { existing.release() }
            }
        }
        activeFallbackSpeechId = null
        pendingFallbackUtterance = null
        runCatching { fallbackTts?.stop() }
    }

    private fun playWavFileWithDucking(
        file: File,
        token: Long,
        onStarted: () -> Unit,
        onFinished: () -> Unit,
        onPlaybackError: (String) -> Unit
    ) {
        if (isReleased.get() || activePlaybackToken != token) return
        stopActiveMediaAndFallbackOnly()

        requestTransientDuckFocus()
        onSpeechDuckActive(true)

        val player = MediaPlayer()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        try {
            player.setAudioAttributes(attributes)
            player.setVolume(1.0f, 1.0f)
            player.setDataSource(file.absolutePath)
            player.setOnCompletionListener { mp ->
                releaseMediaPlayerIfSame(mp)
                if (activePlaybackToken == token) {
                    finishSpeechFocus()
                    onFinished()
                }
            }
            player.setOnErrorListener { mp, what, extra ->
                Log.e(TAG, "MediaPlayer error playing Athkar WAV what=$what extra=$extra")
                releaseMediaPlayerIfSame(mp)
                if (activePlaybackToken == token) {
                    finishSpeechFocus()
                    onPlaybackError("تعذر تشغيل ملف الصوت على الجهاز.")
                }
                true
            }
            player.prepare()

            synchronized(mediaLock) {
                if (isReleased.get() || activePlaybackToken != token) {
                    runCatching { player.release() }
                    return
                }
                mediaPlayer = player
                player.start()
            }

            onStarted()

            // Safety timeout matching real audio duration + buffer so audio ducking always restores
            val expectedDurationMs = runCatching { player.duration.toLong() }
                .getOrDefault(12_000L)
                .coerceIn(4_000L, 35_000L) + 2_500L
            scheduleFocusSafetyRelease(token, expectedDurationMs, onFinished)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare/start MediaPlayer for ${file.name}", e)
            runCatching { player.release() }
            if (activePlaybackToken == token) {
                finishSpeechFocus()
                onPlaybackError("تعذر فتح المقطع الصوتي. أعد المحاولة.")
            }
        }
    }

    private fun releaseMediaPlayerIfSame(target: MediaPlayer) {
        synchronized(mediaLock) {
            if (mediaPlayer === target) {
                mediaPlayer = null
            }
        }
        runCatching { target.reset() }
        runCatching { target.release() }
    }

    private fun scheduleFocusSafetyRelease(
        token: Long,
        timeoutMs: Long,
        onTimeoutFinished: () -> Unit = {}
    ) {
        focusReleaseJob?.cancel()
        focusReleaseJob = scope.launch(Dispatchers.Default) {
            try {
                delay(timeoutMs)
                if (activePlaybackToken == token && !isReleased.get()) {
                    stopActiveMediaAndFallbackOnly()
                    finishSpeechFocus()
                    onTimeoutFinished()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    // Emergency offline-only fallback when device has no internet AND no cached human WAV yet
    private fun speakWithOfflineFallback(rawText: String, token: Long) {
        if (isReleased.get() || activePlaybackToken != token) return
        val preparedText = prepareAthkarSpeechText(rawText)
        if (preparedText.isEmpty()) return

        val handler = ensureWorkerHandler() ?: return
        handler.post {
            if (isReleased.get() || activePlaybackToken != token) return@post
            ensureFallbackTtsAndSpeakOnWorker(handler, preparedText, token)
        }
    }

    private fun ensureWorkerHandler(): Handler? {
        if (isReleased.get()) return null
        synchronized(workerLock) {
            if (isReleased.get()) return null
            val existing = workerHandler
            if (existing != null) return existing
            val thread = HandlerThread("AthkarFallbackTtsWorker").apply { start() }
            val handler = Handler(thread.looper)
            workerThread = thread
            workerHandler = handler
            return handler
        }
    }

    private fun ensureFallbackTtsAndSpeakOnWorker(
        handler: Handler,
        preparedText: String,
        token: Long
    ) {
        if (isReleased.get() || activePlaybackToken != token) return
        val existing = fallbackTts
        if (existing != null && fallbackTtsReady) {
            speakFallbackNowOnWorker(existing, preparedText, token)
            return
        }

        pendingFallbackUtterance = preparedText
        if (!isInitializingFallbackTts.compareAndSet(false, true)) return

        try {
            var createdTts: TextToSpeech? = null
            createdTts = TextToSpeech(appContext) { status ->
                handler.post {
                    isInitializingFallbackTts.set(false)
                    val engine = createdTts
                    if (isReleased.get() || engine == null) {
                        runCatching { engine?.shutdown() }
                        return@post
                    }
                    if (status == TextToSpeech.SUCCESS) {
                        val configured = configureArabicReverentMaleVoice(engine)
                        if (configured) {
                            configureFallbackAudioAttributes(engine)
                            attachFallbackProgressListener(engine, handler)
                            fallbackTts = engine
                            fallbackTtsReady = true
                            val nextToSpeak = pendingFallbackUtterance
                            pendingFallbackUtterance = null
                            if (!nextToSpeak.isNullOrBlank() && activePlaybackToken == token) {
                                speakFallbackNowOnWorker(engine, nextToSpeak, token)
                            }
                        } else {
                            fallbackTtsReady = false
                            pendingFallbackUtterance = null
                            runCatching { engine.shutdown() }
                        }
                    } else {
                        fallbackTtsReady = false
                        pendingFallbackUtterance = null
                        runCatching { engine.shutdown() }
                    }
                }
            }
        } catch (e: Exception) {
            isInitializingFallbackTts.set(false)
            Log.w(TAG, "Unable to construct fallback TextToSpeech", e)
        }
    }

    private fun configureArabicReverentMaleVoice(engine: TextToSpeech): Boolean {
        val candidates = listOf(Locale("ar", "SA"), Locale("ar", "AE"), Locale("ar"))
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
        runCatching { engine.setPitch(ATHKAR_FALLBACK_SPEECH_PITCH) }
        runCatching { engine.setSpeechRate(ATHKAR_FALLBACK_SPEECH_RATE) }
        return true
    }

    private fun configureFallbackAudioAttributes(engine: TextToSpeech) {
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
        }
    }

    private fun attachFallbackProgressListener(engine: TextToSpeech, handler: Handler) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId == activeFallbackSpeechId) {
                    onSpeechDuckActive(true)
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == activeFallbackSpeechId) {
                    handler.post {
                        if (utteranceId == activeFallbackSpeechId) {
                            activeFallbackSpeechId = null
                            finishSpeechFocus()
                        }
                    }
                }
            }

            @Deprecated("Deprecated in Android Lollipop")
            override fun onError(utteranceId: String?) {
                if (utteranceId == activeFallbackSpeechId) {
                    handler.post {
                        if (utteranceId == activeFallbackSpeechId) {
                            activeFallbackSpeechId = null
                            finishSpeechFocus()
                        }
                    }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == activeFallbackSpeechId) {
                    handler.post {
                        if (utteranceId == activeFallbackSpeechId) {
                            activeFallbackSpeechId = null
                            finishSpeechFocus()
                        }
                    }
                }
            }
        })
    }

    private fun speakFallbackNowOnWorker(engine: TextToSpeech, preparedText: String, token: Long) {
        if (isReleased.get() || activePlaybackToken != token) return
        val id = "athkar_fb_$token"
        val leadInId = "${id}_leadin"
        activeFallbackSpeechId = id

        runCatching { engine.setPitch(ATHKAR_FALLBACK_SPEECH_PITCH) }
        runCatching { engine.setSpeechRate(ATHKAR_FALLBACK_SPEECH_RATE) }

        requestTransientDuckFocus()
        onSpeechDuckActive(true)

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }

        runCatching {
            engine.playSilentUtterance(FALLBACK_TTS_LEAD_IN_SILENCE_MS, TextToSpeech.QUEUE_FLUSH, leadInId)
        }
        val result = runCatching {
            engine.speak(preparedText, TextToSpeech.QUEUE_ADD, params, id)
        }.getOrDefault(TextToSpeech.ERROR)

        if (result == TextToSpeech.ERROR) {
            activeFallbackSpeechId = null
            finishSpeechFocus()
            return
        }
        scheduleFocusSafetyRelease(token, ATHKAR_FOCUS_FALLBACK_TIMEOUT_MS)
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
        activeSynthesisJob?.cancel()
        focusReleaseJob?.cancel()
        stopActiveMediaAndFallbackOnly()

        val handlerToStop: Handler?
        val threadToQuit: HandlerThread?
        synchronized(workerLock) {
            handlerToStop = workerHandler
            threadToQuit = workerThread
            workerHandler = null
            workerThread = null
        }
        val shutdownBlock: () -> Unit = {
            finishSpeechFocus()
            val existing = fallbackTts
            fallbackTts = null
            fallbackTtsReady = false
            runCatching { existing?.stop() }
            runCatching { existing?.shutdown() }
            runCatching { threadToQuit?.quitSafely() }
        }
        if (handlerToStop != null && handlerToStop.post(shutdownBlock)) {
            return
        }
        scope.launch(Dispatchers.IO) {
            shutdownBlock()
        }
    }
}
