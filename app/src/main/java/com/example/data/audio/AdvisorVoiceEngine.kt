package com.example.data.audio

import android.content.Context
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

internal const val PUCK_CACHE_MAX_BYTES = UnifiedPuckVoiceEngine.PUCK_TTS_CACHE_MAX_BYTES

/**
 * Facade delegating 100% of spoken output to the app-wide [UnifiedPuckVoiceEngine] singleton
 * locked exclusively to Gemini TTS voice `"Puck"` (`ar-SA`) with zero Android `TextToSpeech`.
 */
class AdvisorVoiceEngine(
    context: Context,
    scope: CoroutineScope,
    isOnline: () -> Boolean,
    isAthkarBusy: () -> Boolean,
    onSpeechDuckActive: (Boolean) -> Unit
) {
    private val unifiedEngine: UnifiedPuckVoiceEngine = UnifiedPuckVoiceEngine.getInstance(context).also {
        it.configure(
            scope = scope,
            isOnline = isOnline,
            isAthkarBusy = isAthkarBusy,
            onSpeechDuckActive = onSpeechDuckActive
        )
    }

    val isSpeaking: StateFlow<Boolean> = unifiedEngine.isSpeaking
    val lastVoiceStatusAr: StateFlow<String> = unifiedEngine.lastVoiceStatusAr
    val selectedVoiceOption: StateFlow<AdvisorVoiceOption> = unifiedEngine.selectedVoiceOption

    fun setVoiceName(voiceName: String) {
        unifiedEngine.setVoiceName(voiceName)
    }

    fun playBundledClip(
        clip: PuckVoiceClip,
        fallbackSpokenTextAr: String = "",
        allowOverAthkar: Boolean = false,
        priority: PuckSpeechPriority = if (allowOverAthkar) PuckSpeechPriority.CRITICAL_DANGER else PuckSpeechPriority.SAFETY_ALERT
    ) {
        unifiedEngine.playBundledClip(
            clip = clip,
            fallbackSpokenTextAr = fallbackSpokenTextAr,
            priority = priority,
            allowOverAthkar = allowOverAthkar
        )
    }

    fun speakAlertOrText(
        spokenTextAr: String,
        bundledClip: PuckVoiceClip? = null,
        speakDynamicAfterClip: Boolean = false,
        allowOverAthkar: Boolean = false,
        priority: PuckSpeechPriority = if (allowOverAthkar) PuckSpeechPriority.CRITICAL_DANGER else PuckSpeechPriority.ADVISOR
    ) {
        unifiedEngine.speak(
            textAr = spokenTextAr,
            priority = priority,
            bundledClip = bundledClip,
            speakDynamicAfterClip = speakDynamicAfterClip,
            allowOverAthkar = allowOverAthkar
        )
    }

    fun speakText(
        spokenTextAr: String,
        allowOverAthkar: Boolean = false,
        @Suppress("UNUSED_PARAMETER") fastLiveMode: Boolean = false,
        priority: PuckSpeechPriority = PuckSpeechPriority.ADVISOR,
        onComplete: (() -> Unit)? = null
    ) {
        unifiedEngine.speak(
            textAr = spokenTextAr,
            priority = priority,
            allowOverAthkar = allowOverAthkar,
            onComplete = onComplete
        )
    }

    fun beginStreamedSpeechSession(
        allowOverAthkar: Boolean = true,
        onAllDone: (() -> Unit)? = null
    ) {
        unifiedEngine.beginStreamedSpeechSession(
            priority = PuckSpeechPriority.ADVISOR,
            allowOverAthkar = allowOverAthkar,
            onAllDone = onAllDone
        )
    }

    fun enqueueStreamedSentence(sentenceAr: String) {
        unifiedEngine.enqueueStreamedSentence(sentenceAr)
    }

    fun finishStreamedSpeechSession() {
        unifiedEngine.finishStreamedSpeechSession()
    }

    fun playWakeChimeAndAck(
        ackTextAr: String = "هلا، آمرني",
        onDone: () -> Unit
    ) {
        unifiedEngine.playWakeChimeAndAck(ackTextAr = ackTextAr, onDone = onDone)
    }

    fun stop() {
        unifiedEngine.stop()
    }

    fun release() {
        unifiedEngine.stopAndResetSession()
    }

    companion object {
        internal fun sanitizeForSpeech(raw: String): String =
            UnifiedPuckVoiceEngine.sanitizeArabicForSpeech(raw)

        internal fun buildPuckTtsPrompt(arabicText: String): String =
            UnifiedPuckVoiceEngine.buildPuckTtsPrompt(arabicText)

        internal fun computeTextCacheKey(
            text: String,
            voiceName: String = UnifiedPuckVoiceEngine.LOCKED_VOICE_NAME
        ): String =
            UnifiedPuckVoiceEngine.computeTextCacheKey(text, voiceName)

        internal fun findCachedAudioFile(dir: File, cacheKey: String): File? =
            UnifiedPuckVoiceEngine.findCachedAudioFile(dir, cacheKey)

        internal fun enforceCacheLruLimit(dir: File, maxBytes: Long = PUCK_CACHE_MAX_BYTES) =
            UnifiedPuckVoiceEngine.enforceCacheLruLimit(dir, maxBytes)

        internal fun preparePlayableAudioBytes(rawBytes: ByteArray, mimeType: String): Pair<ByteArray, String> =
            UnifiedPuckVoiceEngine.preparePlayableAudioBytes(rawBytes, mimeType)

        internal fun parseSampleRateFromMime(mimeType: String): Int =
            UnifiedPuckVoiceEngine.parseSampleRateFromMime(mimeType)

        internal fun wrapPcm16MonoAsWav(pcmData: ByteArray, sampleRateHz: Int = UnifiedPuckVoiceEngine.DEFAULT_SAMPLE_RATE_HZ): ByteArray =
            UnifiedPuckVoiceEngine.wrapPcm16MonoAsWav(pcmData, sampleRateHz)
    }
}
