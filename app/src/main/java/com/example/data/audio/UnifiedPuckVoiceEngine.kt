package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Build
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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val UNIFIED_PUCK_TAG = "UnifiedPuckVoiceEngine"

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
 * Speech urgency tiers for [UnifiedPuckVoiceEngine]:
 * - [TOUR_OR_TIP]: Interactive tour narration, periodic tips, non-urgent reminders.
 * - [ADVISOR]: Smart Advisor replies, voice chat, weather/vehicle briefings.
 * - [SAFETY_ALERT]: Overspeed warnings, road hazard radar (cameras/bumps/potholes), critical maintenance.
 * - [CRITICAL_DANGER]: Engine/gearbox overheating, rollover danger, critical tire loss (can preempt Athkar).
 */
enum class PuckSpeechPriority(val level: Int) {
    TOUR_OR_TIP(0),
    ADVISOR(1),
    SAFETY_ALERT(2),
    CRITICAL_DANGER(3)
}

/**
 * Single app-wide voice output engine hard-locked to Gemini TTS voice `"Puck"` (`ar-SA`).
 *
 * Guarantees:
 * 1. ONLY `"Puck"` ever speaks across the entire app — Android's robotic `TextToSpeech` is
 *    completely absent and never invoked.
 * 2. Instant SHA-256 LRU disk cache (`cacheDir/puck_tts_cache/`, 30 MB cap) replays repeated
 *    alerts, warnings, and phrases in <50ms via [AudioTrack] (`24000 Hz`, mono, PCM-16), even offline.
 * 3. Uncached phrases online synthesize via Gemini TTS (`gemini-3.1-flash-tts-preview`,
 *    `ResponseModality.AUDIO`, `Voice("Puck")`) with an 8-second timeout + 1 automatic retry.
 * 4. If offline and an uncached phrase is requested, plays a subtle short notification chime
 *    instead of switching to any robotic voice.
 * 5. Strict single-queue serialization via [Mutex], proper transient ducking via
 *    [AudioFocusRequest] (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`), clean [AudioTrack] stop/release
 *    before every utterance, and priority preemption protecting urgent safety alerts and active Athkar.
 */
class UnifiedPuckVoiceEngine private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val internalScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val audioManager: AudioManager? by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val cacheDir: File by lazy {
        File(appContext.cacheDir, PUCK_TTS_CACHE_DIR_NAME).apply { mkdirs() }
    }

    @Volatile
    private var callerScope: CoroutineScope? = null

    @Volatile
    private var isOnlineProvider: () -> Boolean = { true }

    @Volatile
    private var isAthkarBusyProvider: () -> Boolean = { false }

    @Volatile
    private var onSpeechDuckActiveCallback: (Boolean) -> Unit = {}

    private val playbackMutex = Mutex()
    private val stateLock = Any()
    private val hardwareLock = Any()

    private var activeUtteranceJob: Job? = null
    private val activePriorityLevel = AtomicInteger(-1)
    private val playbackAborted = AtomicBoolean(false)

    private var activeAudioTrack: AudioTrack? = null
    private var activeMediaPlayer: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var focusHeld: Boolean = false

    private val streamQueueLock = Any()
    private var activeSentenceChannel: Channel<String>? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    @OptIn(PublicPreviewAPI::class)
    private val puckTtsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GEMINI_TTS_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(LOCKED_VOICE_NAME),
                    languageCode = LOCKED_LANGUAGE_CODE
                )
            }
        )
    }

    private fun effectiveScope(): CoroutineScope = callerScope ?: internalScope

    /**
     * Binds lifecycle/runtime hooks from the active cockpit ViewModel without replacing the
     * app-wide singleton queue or disk cache.
     */
    fun configure(
        scope: CoroutineScope? = null,
        isOnline: (() -> Boolean)? = null,
        isAthkarBusy: (() -> Boolean)? = null,
        onSpeechDuckActive: ((Boolean) -> Unit)? = null
    ) {
        if (scope != null) callerScope = scope
        if (isOnline != null) isOnlineProvider = isOnline
        if (isAthkarBusy != null) isAthkarBusyProvider = isAthkarBusy
        if (onSpeechDuckActive != null) onSpeechDuckActiveCallback = onSpeechDuckActive
    }

    /**
     * Primary unified speech entry point for the entire app.
     */
    fun speak(
        textAr: String,
        priority: PuckSpeechPriority = PuckSpeechPriority.ADVISOR,
        bundledClip: PuckVoiceClip? = null,
        speakDynamicAfterClip: Boolean = false,
        allowOverAthkar: Boolean = (priority == PuckSpeechPriority.CRITICAL_DANGER),
        preChime: (() -> Unit)? = null,
        preChimeDelayMs: Long = 0L,
        playSubtleChimeIfUncachedOffline: Boolean = true,
        onComplete: (() -> Unit)? = null
    ) {
        val effectiveAllowOverAthkar = allowOverAthkar || priority == PuckSpeechPriority.CRITICAL_DANGER
        if (!effectiveAllowOverAthkar && isAthkarBusyProvider()) {
            onComplete?.invoke()
            return
        }

        val sanitized = sanitizeArabicForSpeech(textAr)
        if (bundledClip == null && sanitized.isBlank() && preChime == null) {
            onComplete?.invoke()
            return
        }

        val jobToLaunch: Job? = synchronized(stateLock) {
            val currentPriority = activePriorityLevel.get()
            if (currentPriority > priority.level && activeUtteranceJob?.isActive == true) {
                // Do not let a lower-priority tip or advisor reply interrupt an urgent safety alert
                return@synchronized null
            }

            closeStreamChannelInternal()
            playbackAborted.set(true)
            activeUtteranceJob?.cancel()
            abortActiveHardwarePlayback()
            activePriorityLevel.set(priority.level)

            effectiveScope().launch(Dispatchers.IO) {
                try {
                    playbackMutex.withLock {
                        if (!effectiveAllowOverAthkar && isAthkarBusyProvider()) return@withLock
                        playbackAborted.set(false)
                        stopAndReleaseHardwareLocked()

                        var acquiredFocus = false
                        try {
                            if (preChime != null) {
                                acquireSpeechFocus()
                                acquiredFocus = true
                                runCatching { preChime.invoke() }
                                if (preChimeDelayMs > 0L) {
                                    delay(preChimeDelayMs)
                                }
                            }

                            if (!currentCoroutineContext().isActive || playbackAborted.get()) return@withLock
                            if (!effectiveAllowOverAthkar && isAthkarBusyProvider()) return@withLock

                            if (bundledClip != null) {
                                if (!acquiredFocus) {
                                    acquireSpeechFocus()
                                    acquiredFocus = true
                                }
                                val clipPlayed = playRawResourceSuspend(bundledClip.rawResId)
                                if (clipPlayed && !speakDynamicAfterClip) {
                                    return@withLock
                                }
                                if (clipPlayed && sanitized.isNotBlank()) {
                                    delay(180L)
                                }
                            }

                            if (sanitized.isNotBlank() &&
                                currentCoroutineContext().isActive &&
                                !playbackAborted.get() &&
                                (effectiveAllowOverAthkar || !isAthkarBusyProvider())
                            ) {
                                val audioPayload = resolveOrSynthesizePuckAudio(sanitized)
                                if (audioPayload != null && currentCoroutineContext().isActive && !playbackAborted.get()) {
                                    if (!acquiredFocus) {
                                        acquireSpeechFocus()
                                        acquiredFocus = true
                                    }
                                    playResolvedAudioSuspend(audioPayload)
                                } else if (playSubtleChimeIfUncachedOffline &&
                                    preChime == null &&
                                    currentCoroutineContext().isActive &&
                                    !playbackAborted.get()
                                ) {
                                    if (!acquiredFocus) {
                                        acquireSpeechFocus()
                                        acquiredFocus = true
                                    }
                                    playSubtleOfflineChimeSuspend()
                                }
                            }
                        } finally {
                            stopAndReleaseHardwareLocked()
                            if (acquiredFocus) {
                                releaseSpeechFocus()
                            }
                        }
                    }
                } finally {
                    synchronized(stateLock) {
                        if (activeUtteranceJob === coroutineContext[Job]) {
                            activePriorityLevel.set(-1)
                        }
                    }
                    onComplete?.invoke()
                }
            }.also { activeUtteranceJob = it }
        }

        if (jobToLaunch == null) {
            onComplete?.invoke()
        }
    }

    /**
     * Plays one of the 6 bundled offline res/raw Puck clips immediately (zero latency, offline).
     */
    fun playBundledClip(
        clip: PuckVoiceClip,
        fallbackSpokenTextAr: String = "",
        priority: PuckSpeechPriority = PuckSpeechPriority.SAFETY_ALERT,
        allowOverAthkar: Boolean = (priority == PuckSpeechPriority.CRITICAL_DANGER)
    ) {
        speak(
            textAr = fallbackSpokenTextAr,
            priority = priority,
            bundledClip = clip,
            speakDynamicAfterClip = false,
            allowOverAthkar = allowOverAthkar,
            playSubtleChimeIfUncachedOffline = false
        )
    }

    /**
     * Plays a crisp wake confirmation beep followed by a cached/synthesized Puck acknowledgment
     * ("هلا، آمرني"), then invokes [onDone] to open the voice command microphone.
     */
    fun playWakeChimeAndAck(
        ackTextAr: String = "هلا، آمرني",
        onDone: () -> Unit
    ) {
        speak(
            textAr = ackTextAr,
            priority = PuckSpeechPriority.ADVISOR,
            allowOverAthkar = true,
            preChime = {
                runCatching {
                    val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP, 130)
                    Thread.sleep(150L)
                    tg.release()
                }
            },
            preChimeDelayMs = 40L,
            playSubtleChimeIfUncachedOffline = false,
            onComplete = onDone
        )
    }

    /**
     * Begins a streamed sentence-by-sentence speech session for live Smart Advisor voice chat.
     * Preempted immediately if a [PuckSpeechPriority.SAFETY_ALERT] or [PuckSpeechPriority.CRITICAL_DANGER] arrives.
     */
    fun beginStreamedSpeechSession(
        priority: PuckSpeechPriority = PuckSpeechPriority.ADVISOR,
        allowOverAthkar: Boolean = true,
        onAllDone: (() -> Unit)? = null
    ) {
        if (!allowOverAthkar && isAthkarBusyProvider()) {
            onAllDone?.invoke()
            return
        }

        val launched: Job? = synchronized(stateLock) {
            val currentPriority = activePriorityLevel.get()
            if (currentPriority > priority.level && activeUtteranceJob?.isActive == true) {
                return@synchronized null
            }

            closeStreamChannelInternal()
            playbackAborted.set(true)
            activeUtteranceJob?.cancel()
            abortActiveHardwarePlayback()
            activePriorityLevel.set(priority.level)

            val channel = Channel<String>(Channel.UNLIMITED)
            synchronized(streamQueueLock) {
                activeSentenceChannel = channel
            }

            effectiveScope().launch(Dispatchers.IO) {
                var spokeAny = false
                var playedOfflineChime = false
                try {
                    playbackMutex.withLock {
                        if (!allowOverAthkar && isAthkarBusyProvider()) return@withLock
                        playbackAborted.set(false)
                        stopAndReleaseHardwareLocked()

                        try {
                            for (rawSentence in channel) {
                                if (!currentCoroutineContext().isActive || playbackAborted.get()) break
                                val clean = sanitizeArabicForSpeech(rawSentence)
                                if (clean.isBlank()) continue

                                val audioPayload = resolveOrSynthesizePuckAudio(clean)
                                if (!currentCoroutineContext().isActive || playbackAborted.get()) break

                                if (audioPayload != null) {
                                    if (!spokeAny) {
                                        acquireSpeechFocus()
                                        spokeAny = true
                                    }
                                    playResolvedAudioSuspend(audioPayload)
                                } else if (!spokeAny && !playedOfflineChime) {
                                    playedOfflineChime = true
                                    acquireSpeechFocus()
                                    spokeAny = true
                                    playSubtleOfflineChimeSuspend()
                                }
                            }
                        } finally {
                            stopAndReleaseHardwareLocked()
                            if (spokeAny) {
                                releaseSpeechFocus()
                            }
                        }
                    }
                } finally {
                    synchronized(streamQueueLock) {
                        if (activeSentenceChannel === channel) {
                            activeSentenceChannel = null
                        }
                    }
                    synchronized(stateLock) {
                        if (activeUtteranceJob === coroutineContext[Job]) {
                            activePriorityLevel.set(-1)
                        }
                    }
                    onAllDone?.invoke()
                }
            }.also { activeUtteranceJob = it }
        }

        if (launched == null) {
            onAllDone?.invoke()
        }
    }

    fun enqueueStreamedSentence(sentenceAr: String) {
        val clean = sanitizeArabicForSpeech(sentenceAr)
        if (clean.isBlank()) return
        val ch = synchronized(streamQueueLock) { activeSentenceChannel }
        ch?.trySend(clean)
    }

    fun finishStreamedSpeechSession() {
        val ch = synchronized(streamQueueLock) { activeSentenceChannel }
        ch?.close()
    }

    fun stop() {
        synchronized(stateLock) {
            closeStreamChannelInternal()
            playbackAborted.set(true)
            activeUtteranceJob?.cancel()
            activeUtteranceJob = null
            activePriorityLevel.set(-1)
            abortActiveHardwarePlayback()
        }
        releaseSpeechFocus()
    }

    /**
     * Stops playback and resets transient hooks (safe for ViewModel `onCleared` while preserving
     * the app-wide singleton and disk cache for subsequent sessions).
     */
    fun stopAndResetSession() {
        stop()
        callerScope = null
    }

    private fun closeStreamChannelInternal() {
        synchronized(streamQueueLock) {
            activeSentenceChannel?.close()
            activeSentenceChannel = null
        }
    }

    private sealed interface ResolvedPuckAudio {
        data class Pcm(val pcmBytes: ByteArray, val sampleRateHz: Int) : ResolvedPuckAudio
        data class EncodedFile(val file: File) : ResolvedPuckAudio
    }

    private suspend fun resolveOrSynthesizePuckAudio(sanitizedText: String): ResolvedPuckAudio? {
        val cacheKey = computeTextCacheKey(sanitizedText)

        // 1. Instant SHA-256 disk cache hit (<50ms, works offline)
        val cachedFile = findCachedAudioFile(cacheDir, cacheKey)
        if (cachedFile != null && cachedFile.length() > 64L) {
            runCatching { cachedFile.setLastModified(System.currentTimeMillis()) }
            val resolved = loadCachedFileAsPlayable(cachedFile)
            if (resolved != null) {
                return resolved
            } else {
                runCatching { cachedFile.delete() }
            }
        }

        // 2. Online Gemini TTS ("Puck") with 8s timeout + 1 automatic retry
        if (!isOnlineProvider() || !isFirebaseInitialized()) {
            return null
        }

        val synthesizedFile = synthesizePuckAudioToCache(sanitizedText, cacheKey) ?: return null
        return loadCachedFileAsPlayable(synthesizedFile)
    }

    private fun loadCachedFileAsPlayable(file: File): ResolvedPuckAudio? {
        return try {
            if (!file.exists() || file.length() <= 64L) return null
            if (file.extension.equals("wav", ignoreCase = true) || file.extension.equals("pcm", ignoreCase = true)) {
                val bytes = file.readBytes()
                val extracted = extractPcm16FromWav(bytes)
                if (extracted != null && extracted.first.size >= 32) {
                    ResolvedPuckAudio.Pcm(extracted.first, extracted.second)
                } else if (file.extension.equals("pcm", ignoreCase = true) && bytes.size >= 32) {
                    ResolvedPuckAudio.Pcm(bytes, DEFAULT_SAMPLE_RATE_HZ)
                } else {
                    ResolvedPuckAudio.EncodedFile(file)
                }
            } else {
                ResolvedPuckAudio.EncodedFile(file)
            }
        } catch (e: Exception) {
            Log.w(UNIFIED_PUCK_TAG, "Failed reading cached Puck file: ${e.javaClass.simpleName}")
            null
        }
    }

    private suspend fun synthesizePuckAudioToCache(
        sanitizedText: String,
        cacheKey: String
    ): File? = withContext(Dispatchers.IO) {
        val prompt = buildPuckTtsPrompt(sanitizedText)
        for (attempt in 0 until TTS_MAX_ATTEMPTS) {
            try {
                val response = withTimeout(TTS_REQUEST_TIMEOUT_MS) {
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
                    Log.w(UNIFIED_PUCK_TAG, "Gemini TTS attempt ${attempt + 1} returned no audio parts")
                    if (attempt + 1 < TTS_MAX_ATTEMPTS) {
                        delay(TTS_RETRY_BACKOFF_MS)
                        continue
                    }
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
                if (playableBytes.size < 64) {
                    if (attempt + 1 < TTS_MAX_ATTEMPTS) {
                        delay(TTS_RETRY_BACKOFF_MS)
                        continue
                    }
                    return@withContext null
                }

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
                enforceCacheLruLimit(cacheDir, PUCK_TTS_CACHE_MAX_BYTES)
                return@withContext targetFile
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(UNIFIED_PUCK_TAG, "Gemini TTS timed out (${TTS_REQUEST_TIMEOUT_MS}ms) on attempt ${attempt + 1}")
                if (attempt + 1 < TTS_MAX_ATTEMPTS) {
                    delay(TTS_RETRY_BACKOFF_MS)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase(Locale.US)
                val isNonRetryable = Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg) ||
                    msg.contains("app check") || msg.contains("appcheck")
                Log.w(UNIFIED_PUCK_TAG, "Gemini TTS attempt ${attempt + 1} failed (${e.javaClass.simpleName})")
                if (!isNonRetryable && attempt + 1 < TTS_MAX_ATTEMPTS) {
                    delay(TTS_RETRY_BACKOFF_MS)
                } else {
                    return@withContext null
                }
            }
        }
        null
    }

    private suspend fun playResolvedAudioSuspend(audio: ResolvedPuckAudio): Boolean {
        return when (audio) {
            is ResolvedPuckAudio.Pcm -> playPcmViaAudioTrackSuspend(audio.pcmBytes, audio.sampleRateHz)
            is ResolvedPuckAudio.EncodedFile -> playFileViaMediaPlayerSuspend(audio.file)
        }
    }

    /**
     * Streams 16-bit mono PCM (24,000 Hz default) via [AudioTrack] with navigation-guidance speech
     * attributes, yielding immediately on cancellation or preemption and always releasing hardware.
     */
    private suspend fun playPcmViaAudioTrackSuspend(
        pcmBytes: ByteArray,
        sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ
    ): Boolean = withContext(Dispatchers.IO) {
        val alignedLength = pcmBytes.size and 1.inv() // 16-bit PCM = 2 bytes per frame
        if (alignedLength < 32) return@withContext false

        val safeRate = sampleRateHz.coerceIn(8_000, 48_000)
        val minBuf = AudioTrack.getMinBufferSize(
            safeRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4_096)
        val trackBufferBytes = maxOf(minBuf * 2, 8_192)

        var track: AudioTrack? = null
        try {
            val builtTrack = AudioTrack.Builder()
                .setAudioAttributes(buildSpeechAudioAttributes())
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(safeRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(trackBufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (builtTrack.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { builtTrack.release() }
                return@withContext false
            }

            synchronized(hardwareLock) {
                if (playbackAborted.get()) {
                    runCatching { builtTrack.release() }
                    return@withContext false
                }
                stopAndReleaseHardwareLocked()
                activeAudioTrack = builtTrack
                track = builtTrack
            }

            builtTrack.play()

            var offset = 0
            val chunkSize = 4_096
            while (offset < alignedLength && currentCoroutineContext().isActive && !playbackAborted.get()) {
                val toWrite = minOf(chunkSize, alignedLength - offset)
                val written = builtTrack.write(pcmBytes, offset, toWrite, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    Log.w(UNIFIED_PUCK_TAG, "AudioTrack write error code=$written")
                    return@withContext false
                }
                if (written == 0) {
                    delay(10L)
                } else {
                    offset += written
                }
            }

            // Allow tail frames buffered in AudioTrack HAL to finish playing cleanly without clipping
            if (currentCoroutineContext().isActive && !playbackAborted.get()) {
                val totalFrames = alignedLength / 2
                val maxDrainWaitMs = ((trackBufferBytes.toLong() * 1_000L) / (safeRate.toLong() * 2L) + 180L)
                    .coerceIn(120L, 650L)
                val drainStart = System.currentTimeMillis()
                while (currentCoroutineContext().isActive && !playbackAborted.get()) {
                    val head = runCatching { builtTrack.playbackHeadPosition }.getOrDefault(totalFrames)
                    if (head >= totalFrames - 128) break
                    if (System.currentTimeMillis() - drainStart >= maxDrainWaitMs) break
                    delay(20L)
                }
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(UNIFIED_PUCK_TAG, "AudioTrack playback failed (${e.javaClass.simpleName})")
            false
        } finally {
            synchronized(hardwareLock) {
                val target = track
                if (target != null) {
                    if (activeAudioTrack === target) {
                        activeAudioTrack = null
                    }
                    runCatching {
                        if (target.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            target.pause()
                            target.flush()
                            target.stop()
                        }
                    }
                    runCatching { target.release() }
                }
            }
        }
    }

    private suspend fun playRawResourceSuspend(rawResId: Int): Boolean {
        val completion = CompletableDeferred<Boolean>()
        val started = withContext(Dispatchers.IO) {
            try {
                val afd = appContext.resources.openRawResourceFd(rawResId) ?: return@withContext false
                val mp = MediaPlayer()
                mp.setAudioAttributes(buildSpeechAudioAttributes())
                afd.use { d ->
                    mp.setDataSource(d.fileDescriptor, d.startOffset, d.length)
                }
                mp.setOnCompletionListener { player ->
                    releaseMediaPlayerIfActive(player)
                    completion.complete(true)
                }
                mp.setOnErrorListener { player, _, _ ->
                    releaseMediaPlayerIfActive(player)
                    completion.complete(false)
                    true
                }
                mp.prepare()
                synchronized(hardwareLock) {
                    if (playbackAborted.get()) {
                        runCatching { mp.release() }
                        return@withContext false
                    }
                    stopAndReleaseHardwareLocked()
                    activeMediaPlayer = mp
                }
                mp.start()
                true
            } catch (e: Exception) {
                Log.w(UNIFIED_PUCK_TAG, "Failed to play raw Puck clip ($rawResId): ${e.javaClass.simpleName}")
                false
            }
        }
        if (!started) return false
        return try {
            withTimeout(25_000L) { completion.await() }
        } catch (e: CancellationException) {
            abortActiveHardwarePlayback()
            if (e is TimeoutCancellationException) false else throw e
        }
    }

    private suspend fun playFileViaMediaPlayerSuspend(file: File): Boolean {
        if (!file.exists() || file.length() <= 64L) return false
        val completion = CompletableDeferred<Boolean>()
        val started = withContext(Dispatchers.IO) {
            try {
                val mp = MediaPlayer()
                mp.setAudioAttributes(buildSpeechAudioAttributes())
                mp.setDataSource(file.absolutePath)
                mp.setOnCompletionListener { player ->
                    releaseMediaPlayerIfActive(player)
                    completion.complete(true)
                }
                mp.setOnErrorListener { player, _, _ ->
                    releaseMediaPlayerIfActive(player)
                    completion.complete(false)
                    true
                }
                mp.prepare()
                synchronized(hardwareLock) {
                    if (playbackAborted.get()) {
                        runCatching { mp.release() }
                        return@withContext false
                    }
                    stopAndReleaseHardwareLocked()
                    activeMediaPlayer = mp
                }
                mp.start()
                true
            } catch (e: Exception) {
                Log.w(UNIFIED_PUCK_TAG, "Failed to play encoded Puck file: ${e.javaClass.simpleName}")
                false
            }
        }
        if (!started) return false
        return try {
            withTimeout(40_000L) { completion.await() }
        } catch (e: CancellationException) {
            abortActiveHardwarePlayback()
            if (e is TimeoutCancellationException) false else throw e
        }
    }

    private suspend fun playSubtleOfflineChimeSuspend() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
            try {
                tg.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
                delay(160L)
            } finally {
                runCatching { tg.release() }
            }
        }
    }

    private fun abortActiveHardwarePlayback() {
        synchronized(hardwareLock) {
            stopAndReleaseHardwareLocked()
        }
    }

    private fun stopAndReleaseHardwareLocked() {
        activeAudioTrack?.let { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                    track.stop()
                }
            }
            runCatching { track.release() }
        }
        activeAudioTrack = null

        activeMediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        activeMediaPlayer = null
    }

    private fun releaseMediaPlayerIfActive(player: MediaPlayer) {
        synchronized(hardwareLock) {
            if (activeMediaPlayer === player) {
                activeMediaPlayer = null
            }
            runCatching { player.release() }
        }
    }

    private fun acquireSpeechFocus() {
        _isSpeaking.value = true
        onSpeechDuckActiveCallback(true)
        val am = audioManager ?: return
        synchronized(hardwareLock) {
            if (focusHeld) return
            focusHeld = true
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val req = focusRequest ?: AudioFocusRequest.Builder(
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                    )
                        .setAudioAttributes(buildSpeechAudioAttributes())
                        .setAcceptsDelayedFocusGain(false)
                        .build()
                        .also { focusRequest = it }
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
    }

    private fun releaseSpeechFocus() {
        _isSpeaking.value = false
        onSpeechDuckActiveCallback(false)
        val am = audioManager ?: return
        synchronized(hardwareLock) {
            if (!focusHeld) return
            focusHeld = false
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    focusRequest?.let { am.abandonAudioFocusRequest(it) }
                } else {
                    @Suppress("DEPRECATION")
                    am.abandonAudioFocus(null)
                }
            }
        }
    }

    private fun buildSpeechAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    private fun isFirebaseInitialized(): Boolean =
        runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }.getOrDefault(false)

    companion object {
        const val LOCKED_VOICE_NAME = "Puck"
        const val LOCKED_LANGUAGE_CODE = "ar-SA"
        const val GEMINI_TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
        const val DEFAULT_SAMPLE_RATE_HZ = 24_000
        const val PUCK_TTS_CACHE_DIR_NAME = "puck_tts_cache"
        const val PUCK_TTS_CACHE_MAX_BYTES = 30L * 1024L * 1024L // 30 MB LRU cap
        const val TTS_REQUEST_TIMEOUT_MS = 8_000L
        const val TTS_MAX_ATTEMPTS = 2
        private const val TTS_RETRY_BACKOFF_MS = 350L

        @Volatile
        private var instance: UnifiedPuckVoiceEngine? = null

        fun getInstance(context: Context): UnifiedPuckVoiceEngine {
            return instance ?: synchronized(this) {
                instance ?: UnifiedPuckVoiceEngine(context.applicationContext).also { instance = it }
            }
        }

        /**
         * Strips markdown formatting (`*`, `#`, `_`, `` ` ``, bullets), URLs, and Unicode emojis /
         * pictographs so spoken Arabic sent to Gemini TTS `"Puck"` is clean, natural, and cache-normalized.
         */
        fun sanitizeArabicForSpeech(raw: String): String {
            if (raw.isBlank()) return ""
            val withoutUrls = raw.replace(Regex("https?://\\S+"), " ")
            val withoutMarkdown = withoutUrls.replace(Regex("[*_#`~•▪▸►—–|\\[\\]<>]"), " ")
            val sb = StringBuilder(withoutMarkdown.length)
            var i = 0
            while (i < withoutMarkdown.length) {
                val cp = withoutMarkdown.codePointAt(i)
                val charCount = Character.charCount(cp)
                val isEmojiOrSymbol = cp in 0x1F000..0x1FAFF ||
                    cp in 0x2600..0x27BF ||
                    cp in 0x2300..0x23FF ||
                    cp == 0xFE0F ||
                    cp == 0xFE0E ||
                    cp == 0x200D
                if (!isEmojiOrSymbol) {
                    sb.appendCodePoint(cp)
                } else {
                    sb.append(' ')
                }
                i += charCount
            }
            return sb.toString()
                .replace(Regex("\\s+"), " ")
                .replace(Regex("\\s+([،.,؟!:;])"), "$1")
                .trim()
                .take(520)
        }

        internal fun buildPuckTtsPrompt(arabicText: String): String =
            "اقرأ النص العربي التالي بصوت ودود، واضح، وطبيعي لقائد السيارة بلهجة عربية سليمة بدون إضافة أو حذف أي كلمات:\n$arabicText"

        internal fun computeTextCacheKey(text: String): String {
            val normalized = sanitizeArabicForSpeech(text)
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$LOCKED_VOICE_NAME|$LOCKED_LANGUAGE_CODE|$normalized".toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        internal fun findCachedAudioFile(dir: File, cacheKey: String): File? {
            if (!dir.exists()) return null
            val candidates = listOf("wav", "pcm", "mp3", "ogg", "m4a")
            for (ext in candidates) {
                val f = File(dir, "$cacheKey.$ext")
                if (f.exists() && f.isFile && f.length() > 64L) return f
            }
            return null
        }

        /**
         * Enforces the 30 MB disk cache cap using LRU (oldest lastModified deleted first).
         */
        internal fun enforceCacheLruLimit(dir: File, maxBytes: Long = PUCK_TTS_CACHE_MAX_BYTES) {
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
         * byte array for disk caching and instant AudioTrack PCM playback; preserves encoded formats.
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
            return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8_000, 48_000)
                ?: DEFAULT_SAMPLE_RATE_HZ
        }

        internal fun wrapPcm16MonoAsWav(pcmData: ByteArray, sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ): ByteArray {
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
            buf.putInt(16)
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

        /**
         * Parses a RIFF/WAVE PCM-16 mono byte array back into `(pcmData, sampleRateHz)` for direct
         * zero-overhead [AudioTrack] streaming.
         */
        internal fun extractPcm16FromWav(wavBytes: ByteArray): Pair<ByteArray, Int>? {
            if (wavBytes.size < 44) return null
            if (wavBytes[0] != 'R'.code.toByte() || wavBytes[1] != 'I'.code.toByte() ||
                wavBytes[2] != 'F'.code.toByte() || wavBytes[3] != 'F'.code.toByte() ||
                wavBytes[8] != 'W'.code.toByte() || wavBytes[9] != 'A'.code.toByte() ||
                wavBytes[10] != 'V'.code.toByte() || wavBytes[11] != 'E'.code.toByte()
            ) {
                return null
            }
            val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
            var sampleRate = DEFAULT_SAMPLE_RATE_HZ
            var audioFormat = 1
            var offset = 12
            while (offset + 8 <= wavBytes.size) {
                val id = String(wavBytes, offset, 4, Charsets.US_ASCII)
                val size = buf.getInt(offset + 4).coerceAtLeast(0)
                val bodyStart = offset + 8
                if (id == "fmt " && bodyStart + 16 <= wavBytes.size) {
                    audioFormat = buf.getShort(bodyStart).toInt() and 0xFFFF
                    sampleRate = buf.getInt(bodyStart + 4).coerceIn(8_000, 48_000)
                } else if (id == "data") {
                    if (audioFormat != 1) return null
                    val available = (wavBytes.size - bodyStart).coerceAtLeast(0)
                    val len = if (size > 0) minOf(size, available) else available
                    if (len < 32) return null
                    val pcm = ByteArray(len)
                    System.arraycopy(wavBytes, bodyStart, pcm, 0, len)
                    return pcm to sampleRate
                }
                val paddedSize = size + (size and 1)
                val next = bodyStart + paddedSize
                if (next <= offset) break
                offset = next
            }
            return null
        }
    }
}
