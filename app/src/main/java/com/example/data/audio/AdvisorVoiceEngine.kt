package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val ADVISOR_VOICE_TAG = "AdvisorVoiceEngine"
private const val PUCK_VOICE_NAME = "Puck"
private const val PUCK_LANGUAGE_CODE = "ar-SA"
private const val GEMINI_TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
private const val GEMINI_TTS_TIMEOUT_MS = 14_000L
private const val PUCK_CACHE_DIR_NAME = "puck_voice_cache"
internal const val PUCK_CACHE_MAX_BYTES = 15L * 1024L * 1024L // 15 MB LRU cap

/**
 * Bundled zero-latency offline "Puck" Arabic voice alerts stored in res/raw/.
 */
enum class PuckVoiceClip(val rawResId: Int, val rawName: String) {
    WELCOME(R.raw.voice_puck_welcome, "voice_puck_welcome"),
    ROLLOVER_DANGER(R.raw.voice_puck_rollover_danger, "voice_puck_rollover_danger"),
    ENGINE_HOT(R.raw.voice_puck_engine_hot, "voice_puck_engine_hot"),
    TIRE_LOW(R.raw.voice_puck_tire_low, "voice_puck_tire_low"),
    RAIN_ALERT(R.raw.voice_puck_rain_alert, "voice_puck_rain_alert"),
    DUST_ALERT(R.raw.voice_puck_dust_alert, "voice_puck_dust_alert")
}

/**
 * Hybrid 3-tier permanent voice engine using the "Puck" voice persona:
 *  - Priority 1 (Offline res/raw): Instant bundled Puck MP3 playback via MediaPlayer with transient
 *    audio focus (AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK) so background radio/music ducks cleanly.
 *  - Priority 2 (Cloud Gemini TTS "Puck" + 15 MB SHA-256 LRU disk cache): Checks
 *    cacheDir/puck_voice_cache first for instant offline replay; otherwise synthesizes Arabic
 *    speech via Firebase AI Logic (gemini-3.1-flash-tts-preview, voiceName = "Puck", ar-SA),
 *    caches locally with 15 MB LRU eviction, and plays via MediaPlayer.
 *  - Priority 3 (Offline Android TTS fallback): Seamless fallback to Android TextToSpeech (ar-SA)
 *    when offline or if cloud synthesis fails/times out.
 */
class AdvisorVoiceEngine(
    context: Context,
    private val scope: CoroutineScope,
    private val isOnline: () -> Boolean,
    private val isAthkarBusy: () -> Boolean,
    private val onSpeechDuckActive: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    private val cacheDir: File by lazy {
        File(appContext.cacheDir, PUCK_CACHE_DIR_NAME).apply { mkdirs() }
    }

    private val isReleased = AtomicBoolean(false)
    private val playerLock = Any()
    private var activeMediaPlayer: MediaPlayer? = null
    private var activePlaybackJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private var focusReleaseJob: Job? = null

    private val ttsLock = Any()
    private var tts: TextToSpeech? = null
    @Volatile
    private var isTtsReady: Boolean = false
    @Volatile
    private var isArabicTtsAvailable: Boolean = false
    private val pendingTtsUtterances = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    private val streamQueueLock = Any()
    private var activeSentenceChannel: Channel<String>? = null
    @Volatile
    private var keepFocusDuringStreamSession: Boolean = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    @OptIn(PublicPreviewAPI::class)
    private val puckTtsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GEMINI_TTS_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(PUCK_VOICE_NAME),
                    languageCode = PUCK_LANGUAGE_CODE
                )
            }
        )
    }

    /**
     * Priority 1: Immediately plays one of the 6 bundled offline res/raw Puck MP3 clips via
     * MediaPlayer, ducking background music via AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK.
     */
    fun playBundledClip(
        clip: PuckVoiceClip,
        fallbackSpokenTextAr: String = "",
        allowOverAthkar: Boolean = false
    ) {
        if (isReleased.get()) return
        if (!allowOverAthkar && isAthkarBusy()) return

        activePlaybackJob?.cancel()
        activePlaybackJob = scope.launch(Dispatchers.IO) {
            if (isReleased.get() || (!allowOverAthkar && isAthkarBusy())) return@launch
            stopCurrentPlaybackInternal(abandonFocus = false)
            val played = playRawResourceSuspend(clip.rawResId)
            if (!played && fallbackSpokenTextAr.isNotBlank() && !isReleased.get()) {
                speakTextSuspend(fallbackSpokenTextAr)
            }
        }
    }

    /**
     * Hybrid entry point for proactive advisor alerts and morning briefings:
     *  - If a bundled [PuckVoiceClip] is provided, plays it immediately (zero latency, offline).
     *  - If [spokenTextAr] is also provided and [speakDynamicAfterClip] is true, follows seamlessly
     *    with the dynamic Puck voice (cache -> Gemini TTS Puck -> Android TTS fallback).
     */
    fun speakAlertOrText(
        spokenTextAr: String,
        bundledClip: PuckVoiceClip? = null,
        speakDynamicAfterClip: Boolean = false,
        allowOverAthkar: Boolean = false
    ) {
        if (isReleased.get()) return
        if (!allowOverAthkar && isAthkarBusy()) return
        val sanitized = sanitizeForSpeech(spokenTextAr)
        if (bundledClip == null && sanitized.isBlank()) return

        activePlaybackJob?.cancel()
        activePlaybackJob = scope.launch(Dispatchers.IO) {
            if (isReleased.get() || (!allowOverAthkar && isAthkarBusy())) return@launch
            stopCurrentPlaybackInternal(abandonFocus = false)

            if (bundledClip != null) {
                val clipPlayed = playRawResourceSuspend(bundledClip.rawResId)
                if (clipPlayed && !speakDynamicAfterClip) {
                    return@launch
                }
                if (clipPlayed && sanitized.isNotBlank()) {
                    delay(220L)
                }
            }

            if (sanitized.isNotBlank() && !isReleased.get() && (allowOverAthkar || !isAthkarBusy())) {
                speakTextSuspend(sanitized)
            }
        }
    }

    /**
     * Priority 2 -> Priority 3 for any dynamic Arabic text (morning briefing, co-pilot replies,
     * weather advisories, tips):
     *  1. Checks local SHA-256 disk cache (`cacheDir/puck_voice_cache`) for instant offline replay.
     *  2. If uncached & online, calls Gemini TTS (`gemini-3.1-flash-tts-preview`, voice `"Puck"`,
     *     `ar-SA`), saves to cache (enforcing 15 MB LRU cap), and plays via MediaPlayer.
     *  3. On offline or any cloud failure, seamlessly speaks via Android TextToSpeech (`ar-SA`).
     */
    fun speakText(
        spokenTextAr: String,
        allowOverAthkar: Boolean = false,
        fastLiveMode: Boolean = false,
        onComplete: (() -> Unit)? = null
    ) {
        if (isReleased.get()) {
            onComplete?.invoke()
            return
        }
        if (!allowOverAthkar && isAthkarBusy()) {
            onComplete?.invoke()
            return
        }
        val sanitized = sanitizeForSpeech(spokenTextAr)
        if (sanitized.isBlank()) {
            onComplete?.invoke()
            return
        }

        closeStreamChannelInternal()
        activePlaybackJob?.cancel()
        activePlaybackJob = scope.launch(Dispatchers.IO) {
            try {
                if (isReleased.get() || (!allowOverAthkar && isAthkarBusy())) return@launch
                stopCurrentPlaybackInternal(abandonFocus = false)
                speakTextSuspend(sanitized, fastLiveMode = fastLiveMode)
            } finally {
                onComplete?.invoke()
            }
        }
    }

    /**
     * Begins a streamed sentence-by-sentence speech session for live voice chat.
     * As soon as the first sentence arrives from Gemini, call [enqueueStreamedSentence] to begin
     * speaking immediately without waiting for the rest of the reply.
     * Call [finishStreamedSpeechSession] once the text stream ends; [onAllDone] fires after the
     * last queued sentence finishes speaking.
     */
    fun beginStreamedSpeechSession(
        allowOverAthkar: Boolean = true,
        onAllDone: (() -> Unit)? = null
    ) {
        if (isReleased.get()) {
            onAllDone?.invoke()
            return
        }
        closeStreamChannelInternal()
        activePlaybackJob?.cancel()

        val channel = Channel<String>(Channel.UNLIMITED)
        synchronized(streamQueueLock) {
            activeSentenceChannel = channel
            keepFocusDuringStreamSession = true
        }

        activePlaybackJob = scope.launch(Dispatchers.IO) {
            var spokeAny = false
            try {
                if (isReleased.get() || (!allowOverAthkar && isAthkarBusy())) return@launch
                stopCurrentPlaybackInternal(abandonFocus = false)
                for (rawSentence in channel) {
                    if (isReleased.get()) break
                    val clean = sanitizeForSpeech(rawSentence)
                    if (clean.isBlank()) continue
                    if (!spokeAny) {
                        requestDuckFocus()
                        onSpeechDuckActive(true)
                        _isSpeaking.value = true
                        spokeAny = true
                    }
                    speakTextSuspend(clean, fastLiveMode = true)
                }
            } finally {
                synchronized(streamQueueLock) {
                    if (activeSentenceChannel === channel) {
                        activeSentenceChannel = null
                    }
                    keepFocusDuringStreamSession = false
                }
                if (spokeAny) {
                    finishFocus()
                }
                onAllDone?.invoke()
            }
        }
    }

    fun enqueueStreamedSentence(sentenceAr: String) {
        val clean = sanitizeForSpeech(sentenceAr)
        if (clean.isBlank() || isReleased.get()) return
        val ch = synchronized(streamQueueLock) { activeSentenceChannel }
        ch?.trySend(clean)
    }

    fun finishStreamedSpeechSession() {
        val ch = synchronized(streamQueueLock) { activeSentenceChannel }
        ch?.close()
    }

    /**
     * Plays a crisp, low-volume confirmation beep and quick Saudi acknowledgment ("هلا، آمرني")
     * when the hands-free wake word triggers, then invokes [onDone] to open the command mic.
     */
    fun playWakeChimeAndAck(
        ackTextAr: String = "هلا، آمرني",
        onDone: () -> Unit
    ) {
        if (isReleased.get()) {
            onDone()
            return
        }
        closeStreamChannelInternal()
        activePlaybackJob?.cancel()
        activePlaybackJob = scope.launch(Dispatchers.IO) {
            try {
                stopCurrentPlaybackInternal(abandonFocus = false)
                requestDuckFocus()
                onSpeechDuckActive(true)
                runCatching {
                    val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP, 130)
                    delay(160L)
                    tg.release()
                }
                val cleanAck = sanitizeForSpeech(ackTextAr)
                if (cleanAck.isNotBlank() && !isReleased.get()) {
                    speakTextSuspend(cleanAck, fastLiveMode = true)
                }
            } finally {
                onDone()
            }
        }
    }

    private fun closeStreamChannelInternal() {
        synchronized(streamQueueLock) {
            activeSentenceChannel?.close()
            activeSentenceChannel = null
            keepFocusDuringStreamSession = false
        }
    }

    fun stop() {
        closeStreamChannelInternal()
        activePlaybackJob?.cancel()
        activePlaybackJob = null
        stopCurrentPlaybackInternal(abandonFocus = true)
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        closeStreamChannelInternal()
        activePlaybackJob?.cancel()
        activePlaybackJob = null
        stopCurrentPlaybackInternal(abandonFocus = true)
        synchronized(ttsLock) {
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            isTtsReady = false
        }
    }

    private suspend fun speakTextSuspend(
        sanitizedText: String,
        fastLiveMode: Boolean = false
    ) {
        val cacheKey = computeTextCacheKey(sanitizedText)

        // Priority 2A: Local SHA-256 cache hit (works offline & instant!)
        val cachedFile = findCachedAudioFile(cacheDir, cacheKey)
        if (cachedFile != null && cachedFile.length() > 64L) {
            runCatching { cachedFile.setLastModified(System.currentTimeMillis()) }
            if (playFileSuspend(cachedFile)) {
                return
            } else {
                runCatching { cachedFile.delete() }
            }
        }

        // Priority 2B: Live Gemini TTS ("Puck") + save to 15 MB LRU cache
        // Use a tighter timeout in fastLiveMode so live voice chat never feels sluggish.
        if (isOnline() && isFirebaseInitialized()) {
            val timeoutMs = if (fastLiveMode) 4_800L else GEMINI_TTS_TIMEOUT_MS
            val synthesizedFile = synthesizePuckAudioToCache(sanitizedText, cacheKey, timeoutMs)
            if (synthesizedFile != null && !isReleased.get()) {
                if (playFileSuspend(synthesizedFile)) {
                    return
                }
            }
        }

        // Priority 3: Offline Android TextToSpeech (ar-SA) fallback
        if (!isReleased.get()) {
            speakViaAndroidTtsSuspend(sanitizedText)
        }
    }

    private suspend fun synthesizePuckAudioToCache(
        sanitizedText: String,
        cacheKey: String,
        timeoutMs: Long = GEMINI_TTS_TIMEOUT_MS
    ): File? = withContext(Dispatchers.IO) {
        try {
            val prompt = buildPuckTtsPrompt(sanitizedText)
            val response = withTimeout(timeoutMs) {
                puckTtsModel.generateContent(prompt)
            }
            val audioParts = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.filter { it.mimeType.startsWith("audio/", ignoreCase = true) && it.inlineData.isNotEmpty() }
                .orEmpty()

            if (audioParts.isEmpty()) {
                Log.w(ADVISOR_VOICE_TAG, "Gemini TTS returned no audio parts; falling back to Android TTS")
                return@withContext null
            }

            val primaryMime = audioParts.first().mimeType
            val combinedBytes = if (audioParts.size == 1) {
                audioParts.first().inlineData
            } else {
                ByteArrayOutputStream().use { out ->
                    audioParts.forEach { out.write(it.inlineData) }
                    out.toByteArray()
                }
            }

            val (playableBytes, extension) = preparePlayableAudioBytes(combinedBytes, primaryMime)
            if (playableBytes.size < 64) return@withContext null

            cacheDir.mkdirs()
            val targetFile = File(cacheDir, "$cacheKey.$extension")
            val tempFile = File(cacheDir, "$cacheKey.tmp")
            FileOutputStream(tempFile).use { fos ->
                fos.write(playableBytes)
                fos.flush()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            enforceCacheLruLimit(cacheDir, PUCK_CACHE_MAX_BYTES)
            targetFile
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.w(ADVISOR_VOICE_TAG, "Gemini TTS timed out after ${GEMINI_TTS_TIMEOUT_MS}ms; falling back to Android TTS")
                null
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.w(ADVISOR_VOICE_TAG, "Gemini TTS synthesis failed (${e.javaClass.simpleName}); falling back to Android TTS")
            null
        }
    }

    private suspend fun playRawResourceSuspend(rawResId: Int): Boolean {
        val completion = CompletableDeferred<Boolean>()
        val started = withContext(Dispatchers.IO) {
            try {
                val afd = appContext.resources.openRawResourceFd(rawResId) ?: return@withContext false
                requestDuckFocus()
                onSpeechDuckActive(true)
                _isSpeaking.value = true

                val mp = MediaPlayer()
                mp.setAudioAttributes(buildSpeechAudioAttributes())
                afd.use { descriptor ->
                    mp.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
                }
                mp.setOnCompletionListener { player ->
                    releaseMediaPlayerIfActive(player)
                    finishFocus()
                    completion.complete(true)
                }
                mp.setOnErrorListener { player, _, _ ->
                    releaseMediaPlayerIfActive(player)
                    finishFocus()
                    completion.complete(false)
                    true
                }
                mp.prepare()
                synchronized(playerLock) {
                    if (isReleased.get()) {
                        runCatching { mp.release() }
                        return@withContext false
                    }
                    activeMediaPlayer?.let { prev ->
                        runCatching { prev.stop() }
                        runCatching { prev.release() }
                    }
                    activeMediaPlayer = mp
                }
                val durationMs = runCatching { mp.duration.toLong() }.getOrDefault(6_000L)
                scheduleSafetyRelease((durationMs + 1_500L).coerceIn(3_000L, 25_000L))
                mp.start()
                true
            } catch (e: Exception) {
                Log.w(ADVISOR_VOICE_TAG, "Failed to play raw Puck clip ($rawResId): ${e.javaClass.simpleName}")
                finishFocus()
                false
            }
        }
        if (!started) return false
        return try {
            withTimeout(25_000L) { completion.await() }
        } catch (e: CancellationException) {
            stopCurrentPlaybackInternal(abandonFocus = true)
            if (e is TimeoutCancellationException) false else throw e
        }
    }

    private suspend fun playFileSuspend(file: File): Boolean {
        if (!file.exists() || file.length() <= 64L) return false
        val completion = CompletableDeferred<Boolean>()
        val started = withContext(Dispatchers.IO) {
            try {
                requestDuckFocus()
                onSpeechDuckActive(true)
                _isSpeaking.value = true

                val mp = MediaPlayer()
                mp.setAudioAttributes(buildSpeechAudioAttributes())
                mp.setDataSource(file.absolutePath)
                mp.setOnCompletionListener { player ->
                    releaseMediaPlayerIfActive(player)
                    if (!keepFocusDuringStreamSession) finishFocus()
                    completion.complete(true)
                }
                mp.setOnErrorListener { player, _, _ ->
                    releaseMediaPlayerIfActive(player)
                    if (!keepFocusDuringStreamSession) finishFocus()
                    completion.complete(false)
                    true
                }
                mp.prepare()
                synchronized(playerLock) {
                    if (isReleased.get()) {
                        runCatching { mp.release() }
                        return@withContext false
                    }
                    activeMediaPlayer?.let { prev ->
                        runCatching { prev.stop() }
                        runCatching { prev.release() }
                    }
                    activeMediaPlayer = mp
                }
                val durationMs = runCatching { mp.duration.toLong() }.getOrDefault(12_000L)
                scheduleSafetyRelease((durationMs + 2_000L).coerceIn(4_000L, 45_000L))
                mp.start()
                true
            } catch (e: Exception) {
                Log.w(ADVISOR_VOICE_TAG, "Failed to play cached Puck file: ${e.javaClass.simpleName}")
                finishFocus()
                false
            }
        }
        if (!started) return false
        return try {
            withTimeout(45_000L) { completion.await() }
        } catch (e: CancellationException) {
            stopCurrentPlaybackInternal(abandonFocus = true)
            if (e is TimeoutCancellationException) false else throw e
        }
    }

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
                            val arRes = engine.setLanguage(Locale.forLanguageTag(PUCK_LANGUAGE_CODE))
                            val fallbackRes = if (arRes == TextToSpeech.LANG_MISSING_DATA || arRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                                engine.setLanguage(Locale.forLanguageTag("ar"))
                            } else {
                                arRes
                            }
                            isArabicTtsAvailable = fallbackRes != TextToSpeech.LANG_MISSING_DATA &&
                                fallbackRes != TextToSpeech.LANG_NOT_SUPPORTED
                            engine.setSpeechRate(1.04f)
                            engine.setAudioAttributes(buildSpeechAudioAttributes())
                            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {
                                    onSpeechDuckActive(true)
                                    _isSpeaking.value = true
                                }

                                override fun onDone(utteranceId: String?) {
                                    utteranceId?.let { pendingTtsUtterances.remove(it)?.complete(Unit) }
                                    if (!keepFocusDuringStreamSession) finishFocus()
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) {
                                    utteranceId?.let { pendingTtsUtterances.remove(it)?.complete(Unit) }
                                    if (!keepFocusDuringStreamSession) finishFocus()
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    utteranceId?.let { pendingTtsUtterances.remove(it)?.complete(Unit) }
                                    if (!keepFocusDuringStreamSession) finishFocus()
                                }
                            })
                            isTtsReady = true
                        }
                    }
                }
            }.onFailure {
                Log.w(ADVISOR_VOICE_TAG, "Android TTS fallback initialization skipped on this device")
            }
        }
    }

    private suspend fun speakViaAndroidTtsSuspend(sanitizedText: String) {
        ensureTtsInitialized()
        var waitedMs = 0L
        while (!isTtsReady && waitedMs < 1_800L && !isReleased.get()) {
            delay(150L)
            waitedMs += 150L
        }
        if (isReleased.get() || !isTtsReady || !isArabicTtsAvailable) return

        requestDuckFocus()
        onSpeechDuckActive(true)
        _isSpeaking.value = true

        val utteranceId = "advisor_puck_fallback_${System.nanoTime()}"
        val doneDeferred = CompletableDeferred<Unit>()
        pendingTtsUtterances[utteranceId] = doneDeferred

        val spoke = synchronized(ttsLock) {
            val engine = tts
            if (engine != null && !isReleased.get()) {
                runCatching {
                    engine.speak(
                        sanitizedText,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        utteranceId
                    ) == TextToSpeech.SUCCESS
                }.getOrDefault(false)
            } else {
                false
            }
        }
        if (spoke) {
            val estimatedMs = (sanitizedText.length * 85L).coerceIn(4_500L, 28_000L)
            if (!keepFocusDuringStreamSession) {
                scheduleSafetyRelease(estimatedMs)
            }
            try {
                withTimeout(estimatedMs) { doneDeferred.await() }
            } catch (e: CancellationException) {
                pendingTtsUtterances.remove(utteranceId)
                synchronized(ttsLock) { runCatching { tts?.stop() } }
                if (e !is TimeoutCancellationException) throw e
            }
        } else {
            pendingTtsUtterances.remove(utteranceId)
            if (!keepFocusDuringStreamSession) finishFocus()
        }
    }

    private fun stopCurrentPlaybackInternal(abandonFocus: Boolean) {
        synchronized(playerLock) {
            activeMediaPlayer?.let { mp ->
                runCatching { if (mp.isPlaying) mp.stop() }
                runCatching { mp.release() }
            }
            activeMediaPlayer = null
        }
        pendingTtsUtterances.values.forEach { it.complete(Unit) }
        pendingTtsUtterances.clear()
        synchronized(ttsLock) {
            runCatching { tts?.stop() }
        }
        if (abandonFocus) {
            finishFocus()
        }
    }

    private fun releaseMediaPlayerIfActive(player: MediaPlayer) {
        synchronized(playerLock) {
            if (activeMediaPlayer === player) {
                activeMediaPlayer = null
            }
            runCatching { player.release() }
        }
    }

    private fun buildSpeechAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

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
                    .setAudioAttributes(buildSpeechAudioAttributes())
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
        _isSpeaking.value = false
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

    private fun isFirebaseInitialized(): Boolean =
        runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }.getOrDefault(false)

    companion object {
        internal fun sanitizeForSpeech(raw: String): String =
            raw.replace(Regex("[*_#`•—–|]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(520)

        internal fun buildPuckTtsPrompt(arabicText: String): String =
            "اقرأ النص العربي التالي بصوت ودود، واضح، وطبيعي لقائد السيارة بلهجة عربية سليمة بدون إضافة أو حذف أي كلمات:\n$arabicText"

        internal fun computeTextCacheKey(text: String): String {
            val normalized = sanitizeForSpeech(text)
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$PUCK_VOICE_NAME|$PUCK_LANGUAGE_CODE|$normalized".toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        internal fun findCachedAudioFile(dir: File, cacheKey: String): File? {
            if (!dir.exists()) return null
            val candidates = listOf("wav", "mp3", "ogg", "m4a")
            for (ext in candidates) {
                val f = File(dir, "$cacheKey.$ext")
                if (f.exists() && f.isFile && f.length() > 64L) return f
            }
            return null
        }

        /**
         * Enforces the 15 MB disk cache cap using LRU (oldest lastModified deleted first).
         */
        internal fun enforceCacheLruLimit(dir: File, maxBytes: Long = PUCK_CACHE_MAX_BYTES) {
            if (!dir.exists() || !dir.isDirectory) return
            val files = dir.listFiles()
                ?.filter { it.isFile && !it.name.endsWith(".tmp") }
                ?.sortedBy { it.lastModified() }
                ?.toMutableList()
                ?: return

            var totalBytes = files.sumOf { it.length() }
            val iterator = files.iterator()
            while (totalBytes > maxBytes && iterator.hasNext()) {
                val oldest = iterator.next()
                val size = oldest.length()
                if (oldest.delete()) {
                    totalBytes -= size
                }
            }
        }

        /**
         * Converts raw PCM (audio/L16 or audio/pcm) returned by Gemini TTS into a valid RIFF/WAVE
         * byte array playable natively by Android MediaPlayer; preserves already-encoded formats.
         */
        internal fun preparePlayableAudioBytes(rawBytes: ByteArray, mimeType: String): Pair<ByteArray, String> {
            val lowerMime = mimeType.lowercase(Locale.US)
            if (rawBytes.size >= 4) {
                val isRiff = rawBytes[0] == 'R'.code.toByte() && rawBytes[1] == 'I'.code.toByte() &&
                    rawBytes[2] == 'F'.code.toByte() && rawBytes[3] == 'F'.code.toByte()
                if (isRiff || lowerMime.contains("wav")) {
                    return rawBytes to "wav"
                }
                val isId3OrMp3 = (rawBytes[0] == 'I'.code.toByte() && rawBytes[1] == 'D'.code.toByte() && rawBytes[2] == '3'.code.toByte()) ||
                    (rawBytes[0] == 0xFF.toByte() && (rawBytes[1].toInt() and 0xE0) == 0xE0)
                if (isId3OrMp3 || lowerMime.contains("mpeg") || lowerMime.contains("mp3")) {
                    return rawBytes to "mp3"
                }
                val isOgg = rawBytes[0] == 'O'.code.toByte() && rawBytes[1] == 'g'.code.toByte() &&
                    rawBytes[2] == 'g'.code.toByte() && rawBytes[3] == 'S'.code.toByte()
                if (isOgg || lowerMime.contains("ogg") || lowerMime.contains("opus")) {
                    return rawBytes to "ogg"
                }
            }
            val sampleRate = parseSampleRateFromMime(lowerMime)
            return wrapPcm16MonoAsWav(rawBytes, sampleRate) to "wav"
        }

        internal fun parseSampleRateFromMime(mimeType: String): Int {
            val match = Regex("rate=(\\d{4,6})").find(mimeType.lowercase(Locale.US))
            return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8_000, 48_000) ?: 24_000
        }

        internal fun wrapPcm16MonoAsWav(pcmData: ByteArray, sampleRateHz: Int = 24_000): ByteArray {
            val channels = 1
            val bitsPerSample = 16
            val byteRate = sampleRateHz * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val dataSize = pcmData.size
            val chunkSize = 36 + dataSize

            val out = ByteArray(44 + dataSize)
            val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
            buf.put("RIFF".toByteArray(Charsets.US_ASCII))
            buf.putInt(chunkSize)
            buf.put("WAVE".toByteArray(Charsets.US_ASCII))
            buf.put("fmt ".toByteArray(Charsets.US_ASCII))
            buf.putInt(16) // PCM subchunk size
            buf.putShort(1.toShort()) // AudioFormat = 1 (PCM)
            buf.putShort(channels.toShort())
            buf.putInt(sampleRateHz)
            buf.putInt(byteRate)
            buf.putShort(blockAlign.toShort())
            buf.putShort(bitsPerSample.toShort())
            buf.put("data".toByteArray(Charsets.US_ASCII))
            buf.putInt(dataSize)
            System.arraycopy(pcmData, 0, out, 44, dataSize)
            return out
        }
    }
}
