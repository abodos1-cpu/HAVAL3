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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

    fun pendingCount(): Int = synchronized(lock) {
        pending.size
    }
}

/**
 * Plays Athkar using the user's bundled offline Sheikh MP3 audio resources (`res/raw`).
 * Works 100% offline with zero robotic TTS or network dependency, gently ducks media audio
 * during playback, and supports conflict-free sequential queuing for automatic triggers.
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

    private val mediaLock = Any()
    private var mediaPlayer: MediaPlayer? = null

    private val playbackQueue = AthkarPlaybackQueue()

    private val isReleased = AtomicBoolean(false)
    private val utteranceSeq = AtomicLong(0L)

    @Volatile
    private var activePlaybackToken: Long = 0L

    private var activePlayJob: Job? = null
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
            AthkarEnqueueOutcome.PLAY_NOW -> startClipPlayback(clip, delayBeforeStartMs = 0L)
        }
    }

    private fun startClipPlayback(clip: QueuedAthkarClip, delayBeforeStartMs: Long) {
        if (isReleased.get()) return
        val token = utteranceSeq.incrementAndGet()
        activePlaybackToken = token

        activePlayJob?.cancel()
        activePlayJob = scope.launch(Dispatchers.IO) {
            try {
                if (delayBeforeStartMs > 0L) {
                    delay(delayBeforeStartMs)
                }
                playBundledRawClipWithDucking(rawResId = clip.rawResId, token = token)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error playing bundled Athkar clip (${LogSanitizer.safeThrowableSummary(e)})")
                onClipPlaybackEnded(token)
            }
        }
    }

    private fun onClipPlaybackEnded(token: Long) {
        if (isReleased.get() || activePlaybackToken != token) return
        val nextClip = playbackQueue.onCurrentFinished()
        if (nextClip != null) {
            startClipPlayback(nextClip, delayBeforeStartMs = 450L)
        } else {
            finishSpeechFocus()
        }
    }

    fun stopPlayback() {
        playbackQueue.clear()
        activePlaybackToken = utteranceSeq.incrementAndGet()
        activePlayJob?.cancel()
        activePlayJob = null
        stopActiveMediaOnly()
        finishSpeechFocus()
    }

    private fun stopActiveMediaOnly() {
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
    }

    private fun playBundledRawClipWithDucking(
        @RawRes rawResId: Int,
        token: Long
    ) {
        if (isReleased.get() || activePlaybackToken != token) return
        stopActiveMediaOnly()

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

            val afd = appContext.resources.openRawResourceFd(rawResId)
                ?: throw IllegalStateException("Missing raw Athkar audio resource: $rawResId")
            afd.use { descriptor ->
                player.setDataSource(
                    descriptor.fileDescriptor,
                    descriptor.startOffset,
                    descriptor.length
                )
            }

            player.setOnCompletionListener { mp ->
                releaseMediaPlayerIfSame(mp)
                onClipPlaybackEnded(token)
            }
            player.setOnErrorListener { mp, what, extra ->
                Log.e(TAG, "MediaPlayer error playing bundled Athkar clip what=$what extra=$extra")
                releaseMediaPlayerIfSame(mp)
                onClipPlaybackEnded(token)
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

            val expectedDurationMs = runCatching { player.duration.toLong() }
                .getOrDefault(12_000L)
                .coerceIn(4_000L, 120_000L) + 2_500L
            scheduleFocusSafetyRelease(token, expectedDurationMs)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare/start bundled Athkar clip resId=$rawResId (${LogSanitizer.safeThrowableSummary(e)})")
            runCatching { player.release() }
            onClipPlaybackEnded(token)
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

    private fun scheduleFocusSafetyRelease(token: Long, timeoutMs: Long) {
        focusReleaseJob?.cancel()
        focusReleaseJob = scope.launch(Dispatchers.Default) {
            try {
                delay(timeoutMs)
                if (activePlaybackToken == token && !isReleased.get()) {
                    stopActiveMediaOnly()
                    onClipPlaybackEnded(token)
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
        activePlayJob?.cancel()
        focusReleaseJob?.cancel()
        stopActiveMediaOnly()
        finishSpeechFocus()
    }
}
