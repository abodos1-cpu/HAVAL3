package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RawRes
import com.example.R
import com.example.data.advisor.AthkarKind
import com.example.data.security.LogSanitizer
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "AthkarVoicePlayer"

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
 * Selects the bundled offline Sheikh MP3 clip for an Athkar event.
 * Both resources include a 600ms silent lead-in so car head-unit amplifiers never clip the start.
 */
@RawRes
internal fun resolveAthkarRawRes(athkarKind: AthkarKind?, rawText: String): Int {
    return when (athkarKind) {
        AthkarKind.SCREEN_POWER -> R.raw.athkar_screen_power_clip
        AthkarKind.EXIT_HOME -> R.raw.athkar_exit_home_clip
        AthkarKind.RIDING -> R.raw.athkar_riding_clip
        AthkarKind.TRAVEL -> R.raw.athkar_travel_clip
        null -> {
            val clean = rawText.trim()
            when {
                clean.contains("سفرنا") || clean.contains("السفر") -> R.raw.athkar_travel_clip
                clean.contains("سخر لنا") || clean.contains("مقرنين") -> R.raw.athkar_riding_clip
                clean == "بسم الله توكلت على الله" ||
                    (clean.contains("توكلت على الله") && !clean.contains("ولا حول")) ->
                    R.raw.athkar_screen_power_clip
                else -> R.raw.athkar_exit_home_clip
            }
        }
    }
}

internal data class QueuedAthkarClip(
    @RawRes val rawResId: Int,
    val kind: AthkarKind?,
    val triggerKey: String
)

internal enum class AthkarEnqueueOutcome {
    PLAY_NOW,
    QUEUED,
    IGNORED_DUPLICATE
}

/**
 * Pure-Kotlin, thread-safe sequential queue for Athkar audio clips.
 * Prevents automatic triggers (such as Home Exit Athkar and Screen Power Athkar) from
 * cutting each other off mid-recitation while allowing immediate manual playback.
 */
internal class AthkarPlaybackQueue(
    private val maxPending: Int = 4
) {
    private val lock = Any()
    private var activeClip: QueuedAthkarClip? = null
    private val pending = ArrayDeque<QueuedAthkarClip>()

    fun submit(clip: QueuedAthkarClip, queueIfBusy: Boolean): AthkarEnqueueOutcome {
        synchronized(lock) {
            if (!queueIfBusy) {
                pending.clear()
                activeClip = clip
                return AthkarEnqueueOutcome.PLAY_NOW
            }
            val current = activeClip
            if (current == null) {
                activeClip = clip
                return AthkarEnqueueOutcome.PLAY_NOW
            }
            val isDuplicate = if (clip.kind != null) {
                current.kind == clip.kind || pending.any { it.kind == clip.kind }
            } else {
                current.rawResId == clip.rawResId || pending.any { it.rawResId == clip.rawResId }
            }
            if (isDuplicate) {
                return AthkarEnqueueOutcome.IGNORED_DUPLICATE
            }
            if (pending.size >= maxPending) {
                pending.removeFirst()
            }
            pending.addLast(clip)
            return AthkarEnqueueOutcome.QUEUED
        }
    }

    fun onCurrentFinished(): QueuedAthkarClip? {
        synchronized(lock) {
            val next = if (pending.isEmpty()) null else pending.removeFirst()
            activeClip = next
            return next
        }
    }

    fun clear() {
        synchronized(lock) {
            pending.clear()
            activeClip = null
        }
    }

    fun isPlayingKind(kind: AthkarKind): Boolean = synchronized(lock) {
        activeClip?.kind == kind
    }

    fun isActiveOrQueuedKind(kind: AthkarKind): Boolean = synchronized(lock) {
        activeClip?.kind == kind || pending.any { it.kind == kind }
    }

    fun isActive(): Boolean = synchronized(lock) {
        activeClip != null
    }

    fun activeKind(): AthkarKind? = synchronized(lock) {
        activeClip?.kind
    }

    fun pendingCount(): Int = synchronized(lock) {
        pending.size
    }
}

/**
 * Plays Athkar using the user's bundled offline Sheikh MP3 audio resources (`res/raw`).
 *
 * Hardened for Android car head units:
 * - Uses `AudioAttributes.USAGE_MEDIA` so MCU navigation mixers never mute or stall playback.
 * - Serializes all MediaPlayer lifecycle transitions on a dedicated background dispatcher.
 * - Offloads all `stop()`/`reset()`/`release()` calls to a separate async teardown pool so
 *   Main-thread callbacks (`OnCompletionListener`/`OnErrorListener`) NEVER freeze or deadlock.
 * - Uses `prepareAsync()` with prepare + playback-progress watchdogs and one automatic retry.
 */
class AthkarVoicePlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val onSpeechDuckActive: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? by lazy {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val playerExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "AthkarAudioWorker").apply { isDaemon = true }
    }
    private val playerDispatcher = playerExecutor.asCoroutineDispatcher()
    private val teardownExecutor = Executors.newCachedThreadPool { r ->
        Thread(r, "AthkarAudioTeardown").apply { isDaemon = true }
    }

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    private val playbackQueue = AthkarPlaybackQueue()
    private val _currentlyPlayingKind = MutableStateFlow<AthkarKind?>(null)
    val currentlyPlayingKind: StateFlow<AthkarKind?> = _currentlyPlayingKind.asStateFlow()

    private val isReleased = AtomicBoolean(false)
    private val utteranceSeq = AtomicLong(0L)

    @Volatile
    private var activePlaybackToken: Long = 0L

    private var activePlayJob: Job? = null
    private var prepareWatchdogJob: Job? = null
    private var stallWatchdogJob: Job? = null
    private var focusReleaseJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null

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

    fun isPlayingKind(kind: AthkarKind): Boolean = playbackQueue.isPlayingKind(kind)

    fun isActiveOrQueuedKind(kind: AthkarKind): Boolean = playbackQueue.isActiveOrQueuedKind(kind)

    fun isCurrentlyPlaying(): Boolean = playbackQueue.isActive()

    internal fun pendingQueueSize(): Int = playbackQueue.pendingCount()

    private fun launchOnPlayerDispatcher(block: suspend () -> Unit): Job? {
        if (isReleased.get()) return null
        return try {
            scope.launch(playerDispatcher) {
                if (!isReleased.get()) {
                    block()
                }
            }
        } catch (_: RejectedExecutionException) {
            null
        }
    }

    /**
     * Releases any stale/finished MediaPlayer off the Main thread and off [playerDispatcher]
     * so sluggish car head-unit Audio HAL teardown can never hang the UI or subsequent clips.
     */
    private fun teardownPlayerAsync(player: MediaPlayer?) {
        if (player == null) return
        try {
            teardownExecutor.execute {
                runCatching { player.setOnPreparedListener(null) }
                runCatching { player.setOnCompletionListener(null) }
                runCatching { player.setOnErrorListener(null) }
                runCatching { if (player.isPlaying) player.stop() }
                runCatching { player.reset() }
                runCatching { player.release() }
            }
        } catch (_: RejectedExecutionException) {
            runCatching { player.release() }
        }
    }

    /**
     * Plays the authentic bundled Sheikh audio clip for the requested Athkar trigger.
     * When [queueIfBusy] is true, an active recitation is never cut off; the new clip plays
     * automatically right after the current clip finishes.
     */
    fun speakArabic(
        text: String,
        triggerKey: String,
        debounceMs: Long = 1_200L,
        athkarKind: AthkarKind? = null,
        queueIfBusy: Boolean = false
    ) {
        if (isReleased.get()) return
        if (athkarKind == null && text.isBlank()) return

        val nowElapsed = SystemClock.elapsedRealtime()
        if (!shouldAcceptTrigger(triggerKey, nowElapsed, debounceMs)) return

        val rawResId = resolveAthkarRawRes(athkarKind, text)
        val clip = QueuedAthkarClip(
            rawResId = rawResId,
            kind = athkarKind,
            triggerKey = triggerKey
        )

        when (playbackQueue.submit(clip, queueIfBusy = queueIfBusy)) {
            AthkarEnqueueOutcome.IGNORED_DUPLICATE,
            AthkarEnqueueOutcome.QUEUED -> return
            AthkarEnqueueOutcome.PLAY_NOW -> startClipPlayback(clip, delayBeforeStartMs = 0L, attempt = 0)
        }
    }

    private fun startClipPlayback(clip: QueuedAthkarClip, delayBeforeStartMs: Long, attempt: Int) {
        if (isReleased.get()) return
        val token = utteranceSeq.incrementAndGet()
        activePlaybackToken = token
        _currentlyPlayingKind.value = clip.kind

        cancelWatchdogs()
        activePlayJob?.cancel()
        activePlayJob = launchOnPlayerDispatcher {
            try {
                if (delayBeforeStartMs > 0L) {
                    delay(delayBeforeStartMs)
                }
                if (isReleased.get() || activePlaybackToken != token) return@launchOnPlayerDispatcher
                prepareAndStartBundledClip(clip = clip, token = token, attempt = attempt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error playing bundled Athkar clip (${LogSanitizer.safeThrowableSummary(e)})")
                handlePlaybackFailureOrRetry(clip, token, attempt)
            }
        }
    }

    private fun handlePlaybackFailureOrRetry(clip: QueuedAthkarClip, token: Long, attempt: Int) {
        if (isReleased.get() || activePlaybackToken != token) return
        if (attempt < 1) {
            Log.w(TAG, "Retrying Athkar clip resId=${clip.rawResId} after transient audio HAL hiccup")
            startClipPlayback(clip = clip, delayBeforeStartMs = 280L, attempt = attempt + 1)
        } else {
            onClipPlaybackEnded(token)
        }
    }

    private fun onClipPlaybackEnded(token: Long) {
        if (isReleased.get() || activePlaybackToken != token) return
        cancelWatchdogs()
        val nextClip = playbackQueue.onCurrentFinished()
        if (nextClip != null) {
            startClipPlayback(nextClip, delayBeforeStartMs = 450L, attempt = 0)
        } else {
            _currentlyPlayingKind.value = null
            finishSpeechFocus()
        }
    }

    fun stopPlayback() {
        playbackQueue.clear()
        _currentlyPlayingKind.value = null
        activePlaybackToken = utteranceSeq.incrementAndGet()
        cancelWatchdogs()
        activePlayJob?.cancel()
        activePlayJob = null
        detachAndTeardownActivePlayer()
        finishSpeechFocus()
    }

    private fun cancelWatchdogs() {
        prepareWatchdogJob?.cancel()
        prepareWatchdogJob = null
        stallWatchdogJob?.cancel()
        stallWatchdogJob = null
    }

    private fun detachAndTeardownActivePlayer() {
        val existing = mediaPlayer
        mediaPlayer = null
        teardownPlayerAsync(existing)
    }

    private fun prepareAndStartBundledClip(
        clip: QueuedAthkarClip,
        token: Long,
        attempt: Int
    ) {
        if (isReleased.get() || activePlaybackToken != token) return
        detachAndTeardownActivePlayer()

        requestTransientDuckFocus()
        onSpeechDuckActive(true)

        val player = MediaPlayer()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        var afdToClose: android.content.res.AssetFileDescriptor? = null
        try {
            player.setAudioAttributes(attributes)
            player.setVolume(1.0f, 1.0f)

            val afd = appContext.resources.openRawResourceFd(clip.rawResId)
                ?: throw IllegalStateException("Missing raw Athkar audio resource: ${clip.rawResId}")
            afdToClose = afd
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                player.setDataSource(afd)
            } else {
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }

            player.setOnPreparedListener { preparedMp ->
                // Lightweight Main-Looper callback: immediately dispatch start onto worker thread
                if (isReleased.get() || activePlaybackToken != token) {
                    teardownPlayerAsync(preparedMp)
                    return@setOnPreparedListener
                }
                prepareWatchdogJob?.cancel()
                launchOnPlayerDispatcher {
                    if (isReleased.get() || activePlaybackToken != token || mediaPlayer !== preparedMp) {
                        teardownPlayerAsync(preparedMp)
                        return@launchOnPlayerDispatcher
                    }
                    try {
                        preparedMp.setVolume(1.0f, 1.0f)
                        preparedMp.start()
                        val durationMs = runCatching { preparedMp.duration.toLong() }
                            .getOrDefault(14_000L)
                            .coerceIn(4_000L, 120_000L)
                        scheduleFocusSafetyRelease(token, durationMs + 3_000L)
                        scheduleStallRecoveryCheck(preparedMp, clip, token, attempt, durationMs)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to start prepared Athkar clip (${LogSanitizer.safeThrowableSummary(e)})")
                        if (mediaPlayer === preparedMp) mediaPlayer = null
                        teardownPlayerAsync(preparedMp)
                        handlePlaybackFailureOrRetry(clip, token, attempt)
                    }
                }
            }

            player.setOnCompletionListener { completedMp ->
                if (mediaPlayer === completedMp) {
                    mediaPlayer = null
                }
                teardownPlayerAsync(completedMp)
                launchOnPlayerDispatcher {
                    onClipPlaybackEnded(token)
                }
            }

            player.setOnErrorListener { erroredMp, what, extra ->
                Log.e(TAG, "MediaPlayer error playing bundled Athkar clip what=$what extra=$extra")
                if (mediaPlayer === erroredMp) {
                    mediaPlayer = null
                }
                teardownPlayerAsync(erroredMp)
                launchOnPlayerDispatcher {
                    handlePlaybackFailureOrRetry(clip, token, attempt)
                }
                true
            }

            if (isReleased.get() || activePlaybackToken != token) {
                teardownPlayerAsync(player)
                return
            }
            mediaPlayer = player
            schedulePrepareTimeout(player, clip, token, attempt)
            player.prepareAsync()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare bundled Athkar clip resId=${clip.rawResId} (${LogSanitizer.safeThrowableSummary(e)})")
            if (mediaPlayer === player) mediaPlayer = null
            teardownPlayerAsync(player)
            handlePlaybackFailureOrRetry(clip, token, attempt)
        } finally {
            runCatching { afdToClose?.close() }
        }
    }

    private fun schedulePrepareTimeout(
        targetPlayer: MediaPlayer,
        clip: QueuedAthkarClip,
        token: Long,
        attempt: Int
    ) {
        prepareWatchdogJob?.cancel()
        prepareWatchdogJob = scope.launch(Dispatchers.Default) {
            try {
                delay(3_500L)
                if (activePlaybackToken == token && !isReleased.get()) {
                    launchOnPlayerDispatcher {
                        if (activePlaybackToken == token && mediaPlayer === targetPlayer) {
                            Log.w(TAG, "Athkar MediaPlayer prepareAsync timed out for resId=${clip.rawResId}")
                            mediaPlayer = null
                            teardownPlayerAsync(targetPlayer)
                            handlePlaybackFailureOrRetry(clip, token, attempt)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun scheduleStallRecoveryCheck(
        targetPlayer: MediaPlayer,
        clip: QueuedAthkarClip,
        token: Long,
        attempt: Int,
        durationMs: Long
    ) {
        stallWatchdogJob?.cancel()
        if (durationMs < 3_500L) return
        stallWatchdogJob = scope.launch(Dispatchers.Default) {
            try {
                delay(2_600L)
                if (activePlaybackToken == token && !isReleased.get()) {
                    launchOnPlayerDispatcher {
                        if (activePlaybackToken != token || mediaPlayer !== targetPlayer) return@launchOnPlayerDispatcher
                        val posMs = runCatching { targetPlayer.currentPosition }.getOrDefault(-1)
                        val playing = runCatching { targetPlayer.isPlaying }.getOrDefault(false)
                        if (!playing || posMs <= 50) {
                            Log.w(TAG, "Athkar playback stalled at pos=$posMs playing=$playing; recovering")
                            mediaPlayer = null
                            teardownPlayerAsync(targetPlayer)
                            handlePlaybackFailureOrRetry(clip, token, attempt)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun scheduleFocusSafetyRelease(token: Long, timeoutMs: Long) {
        focusReleaseJob?.cancel()
        focusReleaseJob = scope.launch(Dispatchers.Default) {
            try {
                delay(timeoutMs)
                if (activePlaybackToken == token && !isReleased.get()) {
                    launchOnPlayerDispatcher {
                        if (activePlaybackToken == token && !isReleased.get()) {
                            detachAndTeardownActivePlayer()
                            onClipPlaybackEnded(token)
                        }
                    }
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
                            .setUsage(AudioAttributes.USAGE_MEDIA)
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
        focusReleaseJob = null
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
        playbackQueue.clear()
        _currentlyPlayingKind.value = null
        cancelWatchdogs()
        activePlayJob?.cancel()
        focusReleaseJob?.cancel()
        detachAndTeardownActivePlayer()
        finishSpeechFocus()
        runCatching { playerExecutor.shutdownNow() }
        runCatching { teardownExecutor.shutdownNow() }
    }
}
