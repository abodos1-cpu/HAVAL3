package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.R
import com.example.data.ai.ensureFirebaseAppInitialized
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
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
 * Selectable Gemini TTS voices for the Smart Advisor (defaults to [PUCK]).
 */
enum class AdvisorVoiceOption(
    val voiceName: String,
    val labelAr: String,
    val subtitleAr: String
) {
    PUCK("Puck", "Puck", "ودود وحيوي"),
    ORUS("Orus", "Orus", "رجالي رزين"),
    CHARON("Charon", "Charon", "رجالي عميق");

    companion object {
        fun fromName(raw: String?): AdvisorVoiceOption =
            entries.firstOrNull { it.voiceName.equals(raw?.trim(), ignoreCase = true) } ?: PUCK
    }
}

/**
 * Single app-wide voice output engine powered by Gemini TTS (`gemini-3.8-flash-tts` primary,
 * `gemini-3.8-flash-lite-tts` fallback, and Android TTS last-resort fallback) via Firebase AI Logic.
 *
 * Guarantees:
 * 1. `part.text` NEVER contains prompt preambles or instructions — ONLY clean spoken Arabic text.
 *    Saudi Najdi accent & delivery guidance is passed exclusively via `SpeechMetadata(style = ...)`
 *    plus `SpeechConfig(voice = Voice(selectedVoice), languageCode = "ar-SA")`.
 * 2. Instant SHA-256 LRU disk cache (`cacheDir/puck_tts_cache/`, 30 MB cap) replays repeated
 *    alerts, warnings, and phrases immediately via [MediaPlayer] on [AudioAttributes.USAGE_MEDIA],
 *    which plays loudly and reliably on Android AI Boxes (identical to Athkar playback).
 * 3. Default voice is `"Puck"`, with user-selectable `"Orus"` and `"Charon"` in Advisor Settings.
 * 4. Raw 24 kHz 16-bit mono PCM (`audio/L16` or headerless PCM) is always wrapped in a valid
 *    44-byte RIFF/WAVE header before writing to `<sha256>.wav`.
 * 5. Strict single-queue serialization via [Mutex], proper transient ducking via
 *    [AudioFocusRequest] (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` on `USAGE_MEDIA`), clean
 *    [MediaPlayer] / fallback [TextToSpeech] cleanup, and visible diagnostic status via
 *    [lastVoiceStatusAr].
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

    private var activeMediaPlayer: MediaPlayer? = null
    private var fallbackAndroidTts: TextToSpeech? = null
    private val fallbackAndroidTtsReady = AtomicBoolean(false)
    private var focusRequest: AudioFocusRequest? = null
    private var focusHeld: Boolean = false

    private val streamQueueLock = Any()
    private var activeSentenceChannel: Channel<String>? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _lastVoiceStatusAr = MutableStateFlow("")
    val lastVoiceStatusAr: StateFlow<String> = _lastVoiceStatusAr.asStateFlow()

    private val _selectedVoiceOption = MutableStateFlow(AdvisorVoiceOption.PUCK)
    val selectedVoiceOption: StateFlow<AdvisorVoiceOption> = _selectedVoiceOption.asStateFlow()

    private val ttsModelCache = ConcurrentHashMap<String, GenerativeModel>()

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateTtsModel(modelName: String, voiceName: String): GenerativeModel {
        val safeVoice = AdvisorVoiceOption.fromName(voiceName).voiceName
        val key = "$modelName|$safeVoice"
        return ttsModelCache.getOrPut(key) {
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(
                        voice = Voice(safeVoice),
                        languageCode = LOCKED_LANGUAGE_CODE
                    )
                }
            )
        }
    }

    fun setVoiceName(voiceName: String) {
        val option = AdvisorVoiceOption.fromName(voiceName)
        if (_selectedVoiceOption.value != option) {
            _selectedVoiceOption.value = option
        }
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

                        try {
                            if (preChime != null) {
                                acquireSpeechFocus()
                                runCatching { preChime.invoke() }
                                if (preChimeDelayMs > 0L) {
                                    delay(preChimeDelayMs)
                                }
                            }

                            if (!currentCoroutineContext().isActive || playbackAborted.get()) return@withLock
                            if (!effectiveAllowOverAthkar && isAthkarBusyProvider()) return@withLock

                            if (bundledClip != null) {
                                val clipPlayed = playRawResourceSuspend(bundledClip.rawResId)
                                if (clipPlayed) {
                                    _lastVoiceStatusAr.value = "تم تشغيل تنبيه Puck المدمج"
                                }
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
                                val activeVoice = _selectedVoiceOption.value.voiceName
                                val resolved = resolveOrSynthesizePuckFile(sanitized, activeVoice)
                                if (resolved != null && currentCoroutineContext().isActive && !playbackAborted.get()) {
                                    val played = playFileViaMediaPlayerSuspend(resolved.file)
                                    if (played) {
                                        _lastVoiceStatusAr.value = if (resolved.fromCache) {
                                            "تم تشغيل الصوت ($activeVoice • كاش)"
                                        } else {
                                            "تم توليد وتشغيل صوت $activeVoice"
                                        }
                                    }
                                } else if (currentCoroutineContext().isActive && !playbackAborted.get()) {
                                    val androidSpoke = speakWithAndroidTtsFallbackSuspend(sanitized)
                                    if (!androidSpoke &&
                                        playSubtleChimeIfUncachedOffline &&
                                        preChime == null &&
                                        currentCoroutineContext().isActive &&
                                        !playbackAborted.get()
                                    ) {
                                        acquireSpeechFocus()
                                        playSubtleOfflineChimeSuspend()
                                    }
                                }
                            }
                        } finally {
                            stopAndReleaseHardwareLocked()
                            releaseSpeechFocus()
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

                                val activeVoice = _selectedVoiceOption.value.voiceName
                                val resolved = resolveOrSynthesizePuckFile(clean, activeVoice)
                                if (!currentCoroutineContext().isActive || playbackAborted.get()) break

                                if (resolved != null) {
                                    val played = playFileViaMediaPlayerSuspend(resolved.file)
                                    if (played) {
                                        spokeAny = true
                                        _lastVoiceStatusAr.value = if (resolved.fromCache) {
                                            "تم تشغيل الصوت ($activeVoice • كاش)"
                                        } else {
                                            "تم توليد وتشغيل صوت $activeVoice"
                                        }
                                    }
                                } else if (currentCoroutineContext().isActive && !playbackAborted.get()) {
                                    val androidSpoke = speakWithAndroidTtsFallbackSuspend(clean)
                                    if (androidSpoke) {
                                        spokeAny = true
                                    } else if (!spokeAny && !playedOfflineChime) {
                                        playedOfflineChime = true
                                        acquireSpeechFocus()
                                        playSubtleOfflineChimeSuspend()
                                    }
                                }
                            }
                        } finally {
                            stopAndReleaseHardwareLocked()
                            releaseSpeechFocus()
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

    private data class ResolvedPuckFile(
        val file: File,
        val fromCache: Boolean
    )

    private suspend fun resolveOrSynthesizePuckFile(
        sanitizedText: String,
        voiceName: String = _selectedVoiceOption.value.voiceName
    ): ResolvedPuckFile? {
        val safeVoice = AdvisorVoiceOption.fromName(voiceName).voiceName
        val cacheKey = computeTextCacheKey(sanitizedText, safeVoice)

        // 1. Instant SHA-256 disk cache hit (works offline too)
        val cachedFile = findCachedAudioFile(cacheDir, cacheKey)
        if (cachedFile != null && cachedFile.length() > 64L) {
            val playableFile = ensurePlayableMediaFile(cachedFile, cacheKey)
            if (playableFile != null) {
                runCatching { playableFile.setLastModified(System.currentTimeMillis()) }
                return ResolvedPuckFile(file = playableFile, fromCache = true)
            } else {
                runCatching { cachedFile.delete() }
            }
        }

        // 2. Online Gemini TTS via Firebase AI Logic (gemini-3.8-flash-tts -> gemini-3.8-flash-lite-tts)
        if (!isOnlineProvider()) {
            _lastVoiceStatusAr.value = "لا يوجد اتصال بالإنترنت — جاري استخدام الصوت الاحتياطي"
            Log.w(UNIFIED_PUCK_TAG, "Skipping Firebase TTS synthesis: device offline")
            return null
        }

        if (!ensureFirebaseAppInitialized(appContext)) {
            _lastVoiceStatusAr.value = "خطأ Firebase TTS: تعذر تهيئة Firebase في التطبيق"
            Log.e(UNIFIED_PUCK_TAG, "FirebaseApp is not initialized; cannot run Gemini TTS")
            return null
        }

        _lastVoiceStatusAr.value = "جاري توليد صوت $safeVoice عبر Firebase AI..."
        val synthesizedFile = synthesizePuckAudioToCache(sanitizedText, cacheKey, safeVoice) ?: return null
        return ResolvedPuckFile(file = synthesizedFile, fromCache = false)
    }

    /**
     * Ensures any cached audio file is directly playable by [MediaPlayer] (upgrading legacy
     * raw `.pcm` or headerless `.wav` files in cache into valid 44-byte RIFF/WAVE `.wav` files).
     */
    private fun ensurePlayableMediaFile(file: File, cacheKey: String): File? {
        return try {
            if (!file.exists() || file.length() <= 64L) return null
            if (file.extension.equals("pcm", ignoreCase = true)) {
                val rawPcm = file.readBytes()
                val wavBytes = wrapPcm16MonoAsWav(rawPcm, DEFAULT_SAMPLE_RATE_HZ)
                val upgraded = writeBytesAtomically(cacheDir, cacheKey, "wav", wavBytes)
                runCatching { file.delete() }
                return upgraded
            }
            if (file.extension.equals("wav", ignoreCase = true)) {
                val header = ByteArray(12)
                val read = file.inputStream().use { it.read(header) }
                val isValidRiff = read >= 12 &&
                    header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
                    header[8] == 'W'.code.toByte() && header[9] == 'A'.code.toByte() &&
                    header[10] == 'V'.code.toByte() && header[11] == 'E'.code.toByte()
                if (!isValidRiff) {
                    val rawBytes = file.readBytes()
                    val wavBytes = wrapPcm16MonoAsWav(rawBytes, DEFAULT_SAMPLE_RATE_HZ)
                    return writeBytesAtomically(cacheDir, cacheKey, "wav", wavBytes)
                }
            }
            file
        } catch (e: Exception) {
            Log.e(UNIFIED_PUCK_TAG, "Failed validating cached TTS file: ${e.message}", e)
            null
        }
    }

    private fun writeBytesAtomically(dir: File, cacheKey: String, extension: String, bytes: ByteArray): File {
        dir.mkdirs()
        val targetFile = File(dir, "$cacheKey.$extension")
        val tempFile = File(dir, "$cacheKey.tmp")
        FileOutputStream(tempFile).use { fos ->
            fos.write(bytes)
            fos.flush()
        }
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
        enforceCacheLruLimit(dir, PUCK_TTS_CACHE_MAX_BYTES)
        return targetFile
    }

    private suspend fun synthesizePuckAudioToCache(
        sanitizedText: String,
        cacheKey: String,
        voiceName: String
    ): File? = withContext(Dispatchers.IO) {
        val safeVoice = AdvisorVoiceOption.fromName(voiceName).voiceName
        // CRITICAL: part.text contains ONLY the clean advisor reply (never instructions).
        // Saudi Najdi Riyadh accent styling is carried exclusively in part.speechMetadata + speechConfig.languageCode.
        val contentWithMetadata = buildTtsRequestContent(sanitizedText, includeSpeechMetadata = true)
        val contentPureTextOnly = buildTtsRequestContent(sanitizedText, includeSpeechMetadata = false)

        val modelCandidates = listOf(
            GEMINI_TTS_MODEL_NAME to getOrCreateTtsModel(GEMINI_TTS_MODEL_NAME, safeVoice),
            GEMINI_TTS_FALLBACK_MODEL_NAME to getOrCreateTtsModel(GEMINI_TTS_FALLBACK_MODEL_NAME, safeVoice)
        )
        var lastErrorStatusAr = "خطأ Firebase TTS: تعذر توليد الصوت"

        for ((modelIdx, candidate) in modelCandidates.withIndex()) {
            val (modelName, model) = candidate
            var useSpeechMetadata = true
            for (attempt in 0 until TTS_MAX_ATTEMPTS) {
                try {
                    val requestContent = if (useSpeechMetadata) contentWithMetadata else contentPureTextOnly
                    val response = withTimeout(TTS_REQUEST_TIMEOUT_MS) {
                        model.generateContent(requestContent)
                    }
                    val allInlineParts = response.candidates
                        .flatMap { it.content.parts }
                        .filterIsInstance<InlineDataPart>()
                        .filter { it.inlineData.isNotEmpty() }

                    val audioParts = allInlineParts.filter {
                        it.mimeType.startsWith("audio/", ignoreCase = true)
                    }.ifEmpty { allInlineParts }

                    if (audioParts.isEmpty()) {
                        lastErrorStatusAr = "خطأ Firebase TTS ($modelName): لم يُرجع النموذج بيانات صوتية"
                        Log.e(
                            UNIFIED_PUCK_TAG,
                            "Firebase TTS ($modelName) attempt ${attempt + 1} returned no audio InlineDataPart (candidates=${response.candidates.size})"
                        )
                        if (attempt + 1 < TTS_MAX_ATTEMPTS) {
                            delay(TTS_RETRY_BACKOFF_MS)
                            continue
                        }
                        break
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
                        lastErrorStatusAr = "خطأ Firebase TTS ($modelName): حجم الصوت المستلم غير صالح (${playableBytes.size} بايت)"
                        Log.e(UNIFIED_PUCK_TAG, "Firebase TTS ($modelName) produced tiny payload: ${playableBytes.size} bytes")
                        if (attempt + 1 < TTS_MAX_ATTEMPTS) {
                            delay(TTS_RETRY_BACKOFF_MS)
                            continue
                        }
                        break
                    }

                    return@withContext writeBytesAtomically(cacheDir, cacheKey, extension, playableBytes)
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastErrorStatusAr = "خطأ Firebase TTS ($modelName): انتهت المهلة (${TTS_REQUEST_TIMEOUT_MS / 1000} ثوانٍ)"
                    Log.e(UNIFIED_PUCK_TAG, "Firebase TTS ($modelName) timed out (${TTS_REQUEST_TIMEOUT_MS}ms) on attempt ${attempt + 1}", e)
                    if (attempt + 1 < TTS_MAX_ATTEMPTS) {
                        delay(TTS_RETRY_BACKOFF_MS)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val detail = formatShortThrowable(e)
                    val lower = detail.lowercase(Locale.US)
                    lastErrorStatusAr = "خطأ Firebase TTS ($modelName): $detail"
                    Log.e(UNIFIED_PUCK_TAG, "Firebase TTS ($modelName) attempt ${attempt + 1} failed: $detail", e)

                    val isSpeechMetadataRejected = useSpeechMetadata && (
                        lower.contains("speech_metadata") ||
                            lower.contains("speechmetadata") ||
                            lower.contains("unknown name \"style\"") ||
                            (Regex("\\b400\\b").containsMatchIn(lower) && lower.contains("invalid argument"))
                        )
                    if (isSpeechMetadataRejected && attempt + 1 < TTS_MAX_ATTEMPTS) {
                        // Retry immediately with pure text part only (zero instructions in part.text)
                        useSpeechMetadata = false
                        continue
                    }

                    val isModelUnavailable = Regex("\\b404\\b").containsMatchIn(lower) ||
                        lower.contains("not found") ||
                        lower.contains("not supported") ||
                        lower.contains("invalid argument") ||
                        lower.contains("speechconfig")
                    val isAuthOrAppCheck = Regex("\\b(?:401|403)\\b").containsMatchIn(lower) ||
                        lower.contains("app check") ||
                        lower.contains("appcheck") ||
                        lower.contains("permission_denied")

                    if (isAuthOrAppCheck) {
                        _lastVoiceStatusAr.value = lastErrorStatusAr
                        return@withContext null
                    }
                    if (isModelUnavailable && modelIdx + 1 < modelCandidates.size) {
                        // Immediately fail over to secondary TTS model without wasting a retry
                        break
                    }
                    if (attempt + 1 < TTS_MAX_ATTEMPTS) {
                        delay(TTS_RETRY_BACKOFF_MS)
                    }
                }
            }
        }

        _lastVoiceStatusAr.value = lastErrorStatusAr
        null
    }

    private suspend fun playRawResourceSuspend(rawResId: Int): Boolean {
        val completion = CompletableDeferred<Boolean>()
        val started = withContext(Dispatchers.IO) {
            try {
                val afd = appContext.resources.openRawResourceFd(rawResId)
                if (afd == null) {
                    val msg = "خطأ MediaPlayer: تعذر فتح ملف التنبيه المدمج ($rawResId)"
                    _lastVoiceStatusAr.value = msg
                    Log.e(UNIFIED_PUCK_TAG, msg)
                    return@withContext false
                }
                val mp = MediaPlayer()
                mp.setAudioAttributes(buildSpeechAudioAttributes())
                afd.use { d ->
                    mp.setDataSource(d.fileDescriptor, d.startOffset, d.length)
                }
                mp.setOnCompletionListener { player ->
                    releaseMediaPlayerIfActive(player)
                    releaseSpeechFocus()
                    completion.complete(true)
                }
                mp.setOnErrorListener { player, what, extra ->
                    val err = "خطأ MediaPlayer (ملف مدمج): what=$what extra=$extra"
                    _lastVoiceStatusAr.value = err
                    Log.e(UNIFIED_PUCK_TAG, err)
                    releaseMediaPlayerIfActive(player)
                    releaseSpeechFocus()
                    completion.complete(false)
                    true
                }
                mp.prepare()
                synchronized(hardwareLock) {
                    if (playbackAborted.get()) {
                        runCatching { mp.reset() }
                        runCatching { mp.release() }
                        return@withContext false
                    }
                    stopAndReleaseHardwareLocked()
                    activeMediaPlayer = mp
                }
                acquireSpeechFocus()
                mp.start()
                true
            } catch (e: Exception) {
                val err = "خطأ MediaPlayer (ملف مدمج): ${formatShortThrowable(e)}"
                _lastVoiceStatusAr.value = err
                Log.e(UNIFIED_PUCK_TAG, "Failed to play raw Puck clip ($rawResId): ${e.message}", e)
                releaseSpeechFocus()
                false
            }
        }
        if (!started) return false
        return try {
            withTimeout(25_000L) { completion.await() }
        } catch (e: CancellationException) {
            abortActiveHardwarePlayback()
            releaseSpeechFocus()
            if (e is TimeoutCancellationException) {
                _lastVoiceStatusAr.value = "خطأ MediaPlayer: انتهت مهلة تشغيل التنبيه المدمج"
                false
            } else {
                throw e
            }
        }
    }

    private suspend fun playFileViaMediaPlayerSuspend(file: File): Boolean {
        if (!file.exists() || file.length() <= 64L) {
            val err = "خطأ MediaPlayer: ملف الصوت غير موجود أو فارغ"
            _lastVoiceStatusAr.value = err
            Log.e(UNIFIED_PUCK_TAG, "$err (${file.absolutePath})")
            return false
        }
        val completion = CompletableDeferred<Boolean>()
        val started = withContext(Dispatchers.IO) {
            try {
                val mp = MediaPlayer()
                mp.setAudioAttributes(buildSpeechAudioAttributes())
                mp.setDataSource(file.absolutePath)
                mp.setOnCompletionListener { player ->
                    releaseMediaPlayerIfActive(player)
                    releaseSpeechFocus()
                    completion.complete(true)
                }
                mp.setOnErrorListener { player, what, extra ->
                    val err = "خطأ MediaPlayer: what=$what extra=$extra"
                    _lastVoiceStatusAr.value = err
                    Log.e(UNIFIED_PUCK_TAG, "$err file=${file.name}")
                    releaseMediaPlayerIfActive(player)
                    releaseSpeechFocus()
                    completion.complete(false)
                    true
                }
                mp.prepare()
                synchronized(hardwareLock) {
                    if (playbackAborted.get()) {
                        runCatching { mp.reset() }
                        runCatching { mp.release() }
                        return@withContext false
                    }
                    stopAndReleaseHardwareLocked()
                    activeMediaPlayer = mp
                }
                acquireSpeechFocus()
                mp.start()
                true
            } catch (e: Exception) {
                val err = "خطأ MediaPlayer: ${formatShortThrowable(e)}"
                _lastVoiceStatusAr.value = err
                Log.e(UNIFIED_PUCK_TAG, "Failed to play Puck audio file ${file.name}: ${e.message}", e)
                releaseSpeechFocus()
                false
            }
        }
        if (!started) return false
        return try {
            withTimeout(40_000L) { completion.await() }
        } catch (e: CancellationException) {
            abortActiveHardwarePlayback()
            releaseSpeechFocus()
            if (e is TimeoutCancellationException) {
                _lastVoiceStatusAr.value = "خطأ MediaPlayer: انتهت مهلة تشغيل الصوت"
                false
            } else {
                throw e
            }
        }
    }

    /**
     * Last-resort fallback using Android's on-device [TextToSpeech] ONLY when BOTH
     * `gemini-3.8-flash-tts` and `gemini-3.8-flash-lite-tts` fail or the device is offline with no cache.
     * Routes audio through [AudioAttributes.USAGE_MEDIA] so it remains audible on Android AI Boxes.
     */
    private suspend fun speakWithAndroidTtsFallbackSuspend(sanitizedText: String): Boolean {
        val pureText = sanitizeArabicForSpeech(sanitizedText)
        if (pureText.isBlank()) return false

        val tts = ensureAndroidTtsInitialized() ?: return false
        if (!currentCoroutineContext().isActive || playbackAborted.get()) return false

        val utteranceId = "fallback_${UUID.randomUUID()}"
        val completion = CompletableDeferred<Boolean>()
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) {
                if (id == utteranceId) completion.complete(true)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) completion.complete(false)
            }
            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) completion.complete(false)
            }
        })

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        acquireSpeechFocus()
        val enqueueStatus = runCatching {
            tts.setAudioAttributes(buildSpeechAudioAttributes())
            tts.speak(pureText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)

        if (enqueueStatus != TextToSpeech.SUCCESS) {
            releaseSpeechFocus()
            return false
        }

        val ok = try {
            withTimeout(25_000L) { completion.await() }
        } catch (e: CancellationException) {
            runCatching { tts.stop() }
            releaseSpeechFocus()
            if (e is TimeoutCancellationException) false else throw e
        } finally {
            releaseSpeechFocus()
        }

        if (ok) {
            _lastVoiceStatusAr.value = "تم تشغيل الصوت الاحتياطي (Android TTS)"
        }
        return ok
    }

    private suspend fun ensureAndroidTtsInitialized(): TextToSpeech? {
        synchronized(hardwareLock) {
            val existing = fallbackAndroidTts
            if (existing != null && fallbackAndroidTtsReady.get()) {
                return existing
            }
        }
        val initDeferred = CompletableDeferred<TextToSpeech?>()
        var createdTts: TextToSpeech? = null
        try {
            createdTts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = createdTts
                    if (engine != null) {
                        val saudiLocale = Locale("ar", "SA")
                        val saRes = engine.setLanguage(saudiLocale)
                        if (saRes == TextToSpeech.LANG_MISSING_DATA || saRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                            engine.setLanguage(Locale("ar"))
                        }
                        engine.setAudioAttributes(buildSpeechAudioAttributes())
                        engine.setSpeechRate(0.98f)
                        synchronized(hardwareLock) {
                            fallbackAndroidTts = engine
                            fallbackAndroidTtsReady.set(true)
                        }
                        initDeferred.complete(engine)
                    } else {
                        initDeferred.complete(null)
                    }
                } else {
                    initDeferred.complete(null)
                }
            }
        } catch (e: Exception) {
            Log.w(UNIFIED_PUCK_TAG, "Android TTS fallback init failed: ${e.message}")
            return null
        }
        return try {
            withTimeout(3_000L) { initDeferred.await() }
        } catch (e: TimeoutCancellationException) {
            null
        }
    }

    private suspend fun playSubtleOfflineChimeSuspend() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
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
        activeMediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        activeMediaPlayer = null
        fallbackAndroidTts?.let { tts ->
            runCatching { tts.stop() }
        }
    }

    private fun releaseMediaPlayerIfActive(player: MediaPlayer) {
        synchronized(hardwareLock) {
            if (activeMediaPlayer === player) {
                activeMediaPlayer = null
            }
            runCatching { player.reset() }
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

    /**
     * Uses [AudioAttributes.USAGE_MEDIA] + [AudioAttributes.CONTENT_TYPE_SPEECH] (identical to
     * [AthkarVoicePlayer]) so speech routes through the loud Android AI Box media mixer instead of
     * a muted navigation-guidance MCU channel.
     */
    private fun buildSpeechAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    private fun formatShortThrowable(e: Throwable): String {
        val root = generateSequence(e) { it.cause }.take(5).lastOrNull() ?: e
        val name = root.javaClass.simpleName.ifBlank { e.javaClass.simpleName }.take(32)
        val msg = (root.message ?: e.message).orEmpty().trim().replace(Regex("\\s+"), " ").take(110)
        return if (msg.isNotBlank()) "$name: $msg" else name
    }

    companion object {
        const val LOCKED_VOICE_NAME = "Puck"
        const val LOCKED_LANGUAGE_CODE = "ar-SA"
        const val GEMINI_TTS_MODEL_NAME = "gemini-3.8-flash-tts"
        const val GEMINI_TTS_FALLBACK_MODEL_NAME = "gemini-3.8-flash-lite-tts"
        const val SAUDI_NAJDI_SPEECH_STYLE =
            "Speak in an authentic, warm, natural Saudi Najdi Riyadh Arabic accent (ar-SA), " +
                "conversational, friendly, respectful male tone, moderate natural pace."
        const val TTS_CACHE_VERSION = "v2_clean_najdi"
        const val DEFAULT_SAMPLE_RATE_HZ = 24_000
        const val PUCK_TTS_CACHE_DIR_NAME = "puck_tts_cache"
        const val PUCK_TTS_CACHE_MAX_BYTES = 30L * 1024L * 1024L // 30 MB LRU cap
        const val TTS_REQUEST_TIMEOUT_MS = 8_000L
        const val TTS_MAX_ATTEMPTS = 2
        private const val TTS_RETRY_BACKOFF_MS = 350L

        val SUPPORTED_VOICES: List<AdvisorVoiceOption> = AdvisorVoiceOption.entries

        @Volatile
        private var instance: UnifiedPuckVoiceEngine? = null

        fun getInstance(context: Context): UnifiedPuckVoiceEngine {
            return instance ?: synchronized(this) {
                instance ?: UnifiedPuckVoiceEngine(context.applicationContext).also { instance = it }
            }
        }

        /**
         * Strips markdown formatting (`*`, `#`, `_`, `` ` ``, bullets), URLs, and Unicode emojis /
         * pictographs so spoken Arabic sent to Gemini TTS is clean, natural, and cache-normalized.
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

        /**
         * Returns ONLY the cleaned spoken Arabic text with ZERO prompt instructions or preambles
         * so Gemini TTS never speaks instructions out loud.
         */
        internal fun buildPuckTtsPrompt(arabicText: String): String =
            sanitizeArabicForSpeech(arabicText)

        /**
         * Builds the Firebase AI [Content] sent to Gemini TTS:
         * - `part.text` holds ONLY the clean advisor reply (zero instructions).
         * - `part.speechMetadata` holds the Saudi Najdi Riyadh accent/style directive.
         */
        @OptIn(PublicPreviewAPI::class)
        internal fun buildTtsRequestContent(
            arabicText: String,
            includeSpeechMetadata: Boolean = true
        ): Content {
            val pureText = sanitizeArabicForSpeech(arabicText)
            return content("user") {
                if (includeSpeechMetadata) {
                    part(
                        TextPart(
                            text = pureText,
                            speechMetadata = SpeechMetadata(style = SAUDI_NAJDI_SPEECH_STYLE)
                        )
                    )
                } else {
                    part(TextPart(pureText))
                }
            }
        }

        internal fun computeTextCacheKey(
            text: String,
            voiceName: String = LOCKED_VOICE_NAME
        ): String {
            val normalized = sanitizeArabicForSpeech(text)
            val safeVoice = AdvisorVoiceOption.fromName(voiceName).voiceName
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$TTS_CACHE_VERSION|$safeVoice|$LOCKED_LANGUAGE_CODE|$normalized".toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        internal fun findCachedAudioFile(dir: File, cacheKey: String): File? {
            if (!dir.exists()) return null
            val candidates = listOf("wav", "mp3", "ogg", "m4a", "pcm")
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
         * Converts raw PCM (`audio/L16`, `audio/pcm`, or headerless audio even if tagged `wav`)
         * returned by Gemini TTS into a valid 44-byte RIFF/WAVE `.wav` byte array for [MediaPlayer]
         * playback and disk caching; preserves already-encoded RIFF/WAVE, MP3, and OGG streams.
         */
        internal fun preparePlayableAudioBytes(rawBytes: ByteArray, mimeType: String): Pair<ByteArray, String> {
            val lowerMime = mimeType.lowercase(Locale.US)
            if (rawBytes.size >= 12) {
                val isRiffWave = rawBytes[0] == 'R'.code.toByte() && rawBytes[1] == 'I'.code.toByte() &&
                    rawBytes[2] == 'F'.code.toByte() && rawBytes[3] == 'F'.code.toByte() &&
                    rawBytes[8] == 'W'.code.toByte() && rawBytes[9] == 'A'.code.toByte() &&
                    rawBytes[10] == 'V'.code.toByte() && rawBytes[11] == 'E'.code.toByte()
                if (isRiffWave) {
                    return rawBytes to "wav"
                }
            }
            if (rawBytes.size >= 4) {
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
         * Parses a RIFF/WAVE PCM-16 mono byte array back into `(pcmData, sampleRateHz)`.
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
