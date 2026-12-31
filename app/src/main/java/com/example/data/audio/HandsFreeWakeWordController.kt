package com.example.data.audio

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.data.advisor.SmartAdvisorActionRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

enum class HandsFreeVoiceMode {
    OFF,
    WAKE_STANDBY,
    WAKING,
    ACTIVE_COMMAND,
    FOLLOW_UP,
    SPEAKING,
    PAUSED_FOR_CALL,
    PAUSED_BACKGROUND,
    ERROR
}

data class HandsFreeVoiceUiState(
    val mode: HandsFreeVoiceMode = HandsFreeVoiceMode.OFF,
    val isWakeWordEnabled: Boolean = false,
    val partialText: String = "",
    val rmsDb: Float = 0f,
    val followUpSecondsLeft: Int = 0,
    val statusLabelAr: String = "",
    val errorMessageAr: String = ""
) {
    val isListeningMic: Boolean
        get() = mode == HandsFreeVoiceMode.WAKE_STANDBY ||
            mode == HandsFreeVoiceMode.ACTIVE_COMMAND ||
            mode == HandsFreeVoiceMode.FOLLOW_UP

    val isLiveSessionActive: Boolean
        get() = mode == HandsFreeVoiceMode.WAKING ||
            mode == HandsFreeVoiceMode.ACTIVE_COMMAND ||
            mode == HandsFreeVoiceMode.FOLLOW_UP ||
            mode == HandsFreeVoiceMode.SPEAKING

    val showTopBarIndicator: Boolean
        get() = isWakeWordEnabled || isLiveSessionActive
}

data class WakePhraseMatch(
    val wakePhrase: String,
    val trailingCommand: String
)

/**
 * Unified hands-free voice controller supporting:
 * 1. Continuous foreground wake-word standby ("يا مساعد", "يا خوي", "هلا مساعد")
 * 2. Manual tap-to-talk live conversation
 * 3. Automatic 6-second continuous follow-up after the advisor finishes speaking
 * 4. Automatic safety pause during active phone calls (AudioManager.mode) or backgrounding
 */
class HandsFreeWakeWordController(
    context: Context,
    private val scope: CoroutineScope,
    private val isAdvisorSpeaking: () -> Boolean,
    private val onWakeDetectedWithoutCommand: () -> Unit,
    private val onCommandTranscript: (transcript: String, fromHandsFree: Boolean) -> Unit,
    private val onAudioDuckChanged: (duck: Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val isReleased = AtomicBoolean(false)

    private var speechRecognizer: SpeechRecognizer? = null
    private var wakeWordEnabled: Boolean = false
    private var isForeground: Boolean = true
    private var currentSessionHandsFree: Boolean = false
    private var speechHeardDuringFollowUp: Boolean = false
    private var consecutiveStandbyErrors: Int = 0

    private var followUpCountdownJob: Job? = null
    private var callMonitorJob: Job? = null
    private var standbyRestartRunnable: Runnable? = null
    private var pendingWakeTriggerRunnable: Runnable? = null
    private var pendingWakeMatch: WakePhraseMatch? = null

    private val _state = MutableStateFlow(HandsFreeVoiceUiState())
    val state: StateFlow<HandsFreeVoiceUiState> = _state.asStateFlow()

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(appContext)
    }.getOrDefault(false)

    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun setWakeWordEnabled(enabled: Boolean) {
        if (isReleased.get()) return
        wakeWordEnabled = enabled
        if (enabled) {
            startCallMonitorIfNeeded()
            if (!isForeground) {
                updateState(
                    mode = HandsFreeVoiceMode.PAUSED_BACKGROUND,
                    statusLabelAr = "متوقف مؤقتاً في الخلفية"
                )
                return
            }
            if (!hasRecordAudioPermission()) {
                updateState(
                    mode = HandsFreeVoiceMode.ERROR,
                    statusLabelAr = "يلزم إذن الميكروفون",
                    errorMessageAr = "يرجى منح صلاحية الميكروفون لتفعيل الاستماع التلقائي «يا مساعد»."
                )
                return
            }
            if (!_state.value.isLiveSessionActive) {
                enterWakeStandbyDelayed(delayMs = 150L)
            } else {
                _state.value = _state.value.copy(isWakeWordEnabled = true)
            }
        } else {
            cancelStandbyRestart()
            cancelPendingWakeTrigger()
            if (_state.value.mode == HandsFreeVoiceMode.WAKE_STANDBY ||
                _state.value.mode == HandsFreeVoiceMode.PAUSED_FOR_CALL ||
                _state.value.mode == HandsFreeVoiceMode.PAUSED_BACKGROUND ||
                _state.value.mode == HandsFreeVoiceMode.ERROR
            ) {
                stopCallMonitor()
                cancelRecognizerOnMain()
                onAudioDuckChanged(false)
                updateState(mode = HandsFreeVoiceMode.OFF, statusLabelAr = "")
            } else {
                _state.value = _state.value.copy(isWakeWordEnabled = false)
            }
        }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        if (isReleased.get()) return
        if (isForeground == inForeground) return
        isForeground = inForeground
        if (!inForeground) {
            cancelFollowUpCountdown()
            cancelStandbyRestart()
            cancelPendingWakeTrigger()
            cancelRecognizerOnMain()
            onAudioDuckChanged(false)
            if (wakeWordEnabled) {
                updateState(
                    mode = HandsFreeVoiceMode.PAUSED_BACKGROUND,
                    statusLabelAr = "متوقف في الخلفية"
                )
            } else {
                updateState(mode = HandsFreeVoiceMode.OFF, statusLabelAr = "")
            }
        } else {
            if (wakeWordEnabled && hasRecordAudioPermission() && !isPhoneCallActive(appContext)) {
                enterWakeStandbyDelayed(delayMs = 400L)
            } else if (!wakeWordEnabled && _state.value.mode == HandsFreeVoiceMode.PAUSED_BACKGROUND) {
                updateState(mode = HandsFreeVoiceMode.OFF, statusLabelAr = "")
            }
        }
    }

    /**
     * Starts an immediate active voice command capture (e.g. user tapped the mic button,
     * or after the wake chime + "هلا، آمرني" finished).
     */
    fun startActiveCommandListening(fromHandsFree: Boolean = false) {
        if (isReleased.get()) return
        cancelFollowUpCountdown()
        cancelStandbyRestart()
        cancelPendingWakeTrigger()

        if (!hasRecordAudioPermission()) {
            updateState(
                mode = HandsFreeVoiceMode.ERROR,
                statusLabelAr = "يلزم إذن الميكروفون",
                errorMessageAr = "يرجى منح صلاحية الميكروفون للاستماع للأوامر الصوتية."
            )
            return
        }
        if (!isAvailable()) {
            updateState(
                mode = HandsFreeVoiceMode.ERROR,
                statusLabelAr = "التعرف الصوتي غير متاح",
                errorMessageAr = "خدمة التعرف الصوتي (Google Speech) غير مفعّلة على هذه الشاشة — يمكنك الكتابة في المحادثة."
            )
            return
        }
        if (isPhoneCallActive(appContext)) {
            pauseForPhoneCall()
            return
        }

        currentSessionHandsFree = fromHandsFree || wakeWordEnabled
        startCallMonitorIfNeeded()
        onAudioDuckChanged(true)
        updateState(
            mode = HandsFreeVoiceMode.ACTIVE_COMMAND,
            partialText = "",
            followUpSecondsLeft = 0,
            statusLabelAr = "تفضل، أسمعك الآن…",
            errorMessageAr = ""
        )
        startRecognizerOnMain(isStandby = false, isFollowUp = false)
    }

    fun markAdvisorSpeaking() {
        if (isReleased.get()) return
        cancelFollowUpCountdown()
        cancelStandbyRestart()
        cancelPendingWakeTrigger()
        cancelRecognizerOnMain()
        onAudioDuckChanged(true)
        updateState(
            mode = HandsFreeVoiceMode.SPEAKING,
            partialText = "",
            followUpSecondsLeft = 0,
            statusLabelAr = "المساعد يرد عليك…",
            errorMessageAr = ""
        )
    }

    /**
     * Called right after the advisor finishes speaking a live chat reply.
     * Reopens the mic for a 6-second continuous follow-up window if appropriate.
     */
    fun onAdvisorFinishedSpeaking(allowFollowUp: Boolean = true) {
        if (isReleased.get()) return
        if (!isForeground) {
            onAudioDuckChanged(false)
            updateState(
                mode = if (wakeWordEnabled) HandsFreeVoiceMode.PAUSED_BACKGROUND else HandsFreeVoiceMode.OFF,
                statusLabelAr = if (wakeWordEnabled) "متوقف في الخلفية" else ""
            )
            return
        }
        if (isPhoneCallActive(appContext)) {
            pauseForPhoneCall()
            return
        }
        if (!allowFollowUp || !hasRecordAudioPermission() || !isAvailable()) {
            endLiveSessionAndReturnToStandby()
            return
        }

        speechHeardDuringFollowUp = false
        onAudioDuckChanged(true)
        updateState(
            mode = HandsFreeVoiceMode.FOLLOW_UP,
            partialText = "",
            followUpSecondsLeft = FOLLOW_UP_WINDOW_SECONDS,
            statusLabelAr = "أسمعك للمتابعة (${FOLLOW_UP_WINDOW_SECONDS}ث)…",
            errorMessageAr = ""
        )
        startRecognizerOnMain(isStandby = false, isFollowUp = true)
        startFollowUpCountdown()
    }

    /**
     * Ends any active command/follow-up conversation, restores media volume,
     * and returns to quiet wake-word standby if the wake-word toggle is enabled.
     */
    fun endLiveSessionAndReturnToStandby() {
        if (isReleased.get()) return
        cancelFollowUpCountdown()
        cancelStandbyRestart()
        cancelPendingWakeTrigger()
        cancelRecognizerOnMain()
        onAudioDuckChanged(false)

        if (wakeWordEnabled && isForeground && hasRecordAudioPermission() && !isPhoneCallActive(appContext)) {
            enterWakeStandbyDelayed(delayMs = 350L)
        } else if (wakeWordEnabled && !isForeground) {
            updateState(mode = HandsFreeVoiceMode.PAUSED_BACKGROUND, statusLabelAr = "متوقف في الخلفية")
        } else {
            stopCallMonitor()
            updateState(mode = HandsFreeVoiceMode.OFF, statusLabelAr = "", partialText = "", errorMessageAr = "")
        }
    }

    fun stopActiveListeningOnly() {
        if (isReleased.get()) return
        runOnMain {
            runCatching { speechRecognizer?.stopListening() }
        }
    }

    fun clearError() {
        if (_state.value.mode == HandsFreeVoiceMode.ERROR) {
            if (wakeWordEnabled && isForeground && hasRecordAudioPermission()) {
                enterWakeStandbyDelayed(300L)
            } else {
                updateState(mode = HandsFreeVoiceMode.OFF, statusLabelAr = "", errorMessageAr = "")
            }
        }
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        cancelFollowUpCountdown()
        stopCallMonitor()
        cancelStandbyRestart()
        cancelPendingWakeTrigger()
        onAudioDuckChanged(false)
        runOnMain {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
            _state.value = HandsFreeVoiceUiState()
        }
    }

    private fun startCallMonitorIfNeeded() {
        if (callMonitorJob?.isActive == true) return
        callMonitorJob = scope.launch {
            while (isActive && !isReleased.get()) {
                delay(1_400L)
                if (!wakeWordEnabled && !_state.value.isLiveSessionActive) break
                val inCall = isPhoneCallActive(appContext)
                val currMode = _state.value.mode
                if (inCall && currMode != HandsFreeVoiceMode.PAUSED_FOR_CALL) {
                    pauseForPhoneCall()
                } else if (!inCall && currMode == HandsFreeVoiceMode.PAUSED_FOR_CALL) {
                    if (wakeWordEnabled && isForeground && hasRecordAudioPermission()) {
                        enterWakeStandbyDelayed(450L)
                    } else {
                        updateState(mode = HandsFreeVoiceMode.OFF, statusLabelAr = "")
                    }
                }
            }
        }
    }

    private fun stopCallMonitor() {
        callMonitorJob?.cancel()
        callMonitorJob = null
    }

    private fun pauseForPhoneCall() {
        cancelFollowUpCountdown()
        cancelStandbyRestart()
        cancelPendingWakeTrigger()
        cancelRecognizerOnMain()
        onAudioDuckChanged(false)
        updateState(
            mode = HandsFreeVoiceMode.PAUSED_FOR_CALL,
            partialText = "",
            followUpSecondsLeft = 0,
            statusLabelAr = "متوقف مؤقتاً أثناء المكالمة",
            errorMessageAr = ""
        )
    }

    private fun startFollowUpCountdown() {
        cancelFollowUpCountdown()
        followUpCountdownJob = scope.launch {
            for (sec in FOLLOW_UP_WINDOW_SECONDS downTo 1) {
                if (!isActive || isReleased.get()) return@launch
                if (_state.value.mode != HandsFreeVoiceMode.FOLLOW_UP || speechHeardDuringFollowUp) {
                    return@launch
                }
                _state.value = _state.value.copy(
                    followUpSecondsLeft = sec,
                    statusLabelAr = "أسمعك للمتابعة (${sec}ث)…"
                )
                delay(1_000L)
            }
            if (!isReleased.get() &&
                _state.value.mode == HandsFreeVoiceMode.FOLLOW_UP &&
                !speechHeardDuringFollowUp
            ) {
                endLiveSessionAndReturnToStandby()
            }
        }
    }

    private fun cancelFollowUpCountdown() {
        followUpCountdownJob?.cancel()
        followUpCountdownJob = null
    }

    private fun enterWakeStandbyDelayed(delayMs: Long) {
        cancelStandbyRestart()
        if (isReleased.get() || !wakeWordEnabled || !isForeground) return
        val runnable = Runnable {
            standbyRestartRunnable = null
            if (isReleased.get() || !wakeWordEnabled || !isForeground) return@Runnable
            if (isPhoneCallActive(appContext)) {
                pauseForPhoneCall()
                return@Runnable
            }
            if (isAdvisorSpeaking() || _state.value.isLiveSessionActive) {
                enterWakeStandbyDelayed(900L)
                return@Runnable
            }
            if (!hasRecordAudioPermission() || !isAvailable()) {
                return@Runnable
            }
            onAudioDuckChanged(false)
            updateState(
                mode = HandsFreeVoiceMode.WAKE_STANDBY,
                partialText = "",
                followUpSecondsLeft = 0,
                statusLabelAr = "استماع تلقائي — قل: يا مساعد",
                errorMessageAr = ""
            )
            startRecognizerOnMain(isStandby = true, isFollowUp = false)
        }
        standbyRestartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelStandbyRestart() {
        standbyRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        standbyRestartRunnable = null
    }

    private fun cancelPendingWakeTrigger() {
        pendingWakeTriggerRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingWakeTriggerRunnable = null
        pendingWakeMatch = null
    }

    private fun startRecognizerOnMain(isStandby: Boolean, isFollowUp: Boolean) {
        runOnMain {
            if (isReleased.get()) return@runOnMain
            try {
                val recognizer = ensureRecognizerOnMain()
                recognizer.cancel()
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                        if (isStandby) 1_100L else if (isFollowUp) 1_500L else 1_750L
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                        if (isStandby) 900L else 1_250L
                    )
                }
                recognizer.startListening(intent)
            } catch (_: SecurityException) {
                onAudioDuckChanged(false)
                updateState(
                    mode = HandsFreeVoiceMode.ERROR,
                    statusLabelAr = "يلزم إذن الميكروفون",
                    errorMessageAr = "يرجى منح صلاحية الميكروفون."
                )
            } catch (_: Exception) {
                if (isStandby && wakeWordEnabled) {
                    enterWakeStandbyDelayed(1_500L)
                } else {
                    onAudioDuckChanged(false)
                    updateState(
                        mode = HandsFreeVoiceMode.ERROR,
                        statusLabelAr = "تعذر تشغيل الميكروفون",
                        errorMessageAr = "تعذر تشغيل الميكروفون حالياً — جرب مرة ثانية."
                    )
                }
            }
        }
    }

    private fun cancelRecognizerOnMain() {
        runOnMain {
            runCatching { speechRecognizer?.cancel() }
        }
    }

    private fun ensureRecognizerOnMain(): SpeechRecognizer {
        speechRecognizer?.let { return it }
        val created = SpeechRecognizer.createSpeechRecognizer(appContext)
        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit

            override fun onBeginningOfSpeech() {
                if (_state.value.mode == HandsFreeVoiceMode.FOLLOW_UP) {
                    speechHeardDuringFollowUp = true
                    cancelFollowUpCountdown()
                    _state.value = _state.value.copy(
                        followUpSecondsLeft = 0,
                        statusLabelAr = "أسمعك الآن…"
                    )
                }
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (rmsdB.isFinite() && _state.value.isListeningMic) {
                    _state.value = _state.value.copy(rmsDb = rmsdB.coerceIn(0f, 12f))
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                if (isReleased.get()) return
                val mode = _state.value.mode
                if (mode == HandsFreeVoiceMode.WAKE_STANDBY) {
                    // Silent lightweight auto-restart during wake-word standby
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        updateState(
                            mode = HandsFreeVoiceMode.ERROR,
                            statusLabelAr = "يلزم إذن الميكروفون",
                            errorMessageAr = "يرجى منح صلاحية الميكروفون للاستماع التلقائي."
                        )
                        return
                    }
                    consecutiveStandbyErrors = (consecutiveStandbyErrors + 1).coerceAtMost(6)
                    val backoffMs = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 550L
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1_300L
                        else -> (700L * consecutiveStandbyErrors).coerceAtMost(3_000L)
                    }
                    enterWakeStandbyDelayed(backoffMs)
                    return
                }

                if (mode == HandsFreeVoiceMode.FOLLOW_UP) {
                    if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_CLIENT
                    ) {
                        endLiveSessionAndReturnToStandby()
                        return
                    }
                }

                if (error == SpeechRecognizer.ERROR_CLIENT) {
                    if (mode == HandsFreeVoiceMode.ACTIVE_COMMAND) {
                        endLiveSessionAndReturnToStandby()
                    }
                    return
                }

                val messageAr = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "مشكلة في تسجيل الصوت — تأكد من ميكروفون الشاشة."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يلزم تفعيل صلاحية الميكروفون أولاً."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ضعف في الإنترنت للتعرف الصوتي — حاول مجدداً."
                    SpeechRecognizer.ERROR_NO_MATCH -> "ما سمعتك زين، اضغط الميكروفون وتكلم مرة ثانية."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "خدمة الصوت مشغولة لحظياً — أعد المحاولة."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ما تم التقاط صوت — اضغط الميكروفون وتحدث مباشرة."
                    else -> "تعذر إكمال الاستماع الصوتي — حاول مرة أخرى."
                }
                onAudioDuckChanged(false)
                updateState(
                    mode = HandsFreeVoiceMode.ERROR,
                    partialText = "",
                    followUpSecondsLeft = 0,
                    statusLabelAr = "تعذر الاستماع",
                    errorMessageAr = messageAr
                )
                if (wakeWordEnabled) {
                    enterWakeStandbyDelayed(2_200L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (isReleased.get()) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { !it.isNullOrBlank() }
                    ?.trim()
                    .orEmpty()
                if (partial.isEmpty()) return

                val mode = _state.value.mode
                if (mode == HandsFreeVoiceMode.WAKE_STANDBY) {
                    consecutiveStandbyErrors = 0
                    val wakeMatch = detectWakeWordAndCommand(partial)
                    if (wakeMatch != null) {
                        schedulePendingWakeTrigger(wakeMatch)
                    }
                    return
                }

                if (mode == HandsFreeVoiceMode.FOLLOW_UP) {
                    speechHeardDuringFollowUp = true
                    cancelFollowUpCountdown()
                }
                if (mode == HandsFreeVoiceMode.ACTIVE_COMMAND || mode == HandsFreeVoiceMode.FOLLOW_UP) {
                    _state.value = _state.value.copy(
                        partialText = partial,
                        followUpSecondsLeft = 0,
                        statusLabelAr = "أسمعك الآن…"
                    )
                }
            }

            override fun onResults(results: Bundle?) {
                if (isReleased.get()) return
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val best = matches.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
                val mode = _state.value.mode

                if (mode == HandsFreeVoiceMode.WAKE_STANDBY) {
                    consecutiveStandbyErrors = 0
                    val match = matches.firstNotNullOfOrNull { candidate ->
                        candidate?.let { detectWakeWordAndCommand(it) }
                    }
                    if (match != null) {
                        cancelPendingWakeTrigger()
                        dispatchWakeMatch(match)
                    } else {
                        enterWakeStandbyDelayed(450L)
                    }
                    return
                }

                if (mode == HandsFreeVoiceMode.ACTIVE_COMMAND || mode == HandsFreeVoiceMode.FOLLOW_UP) {
                    cancelFollowUpCountdown()
                    if (best.isBlank()) {
                        endLiveSessionAndReturnToStandby()
                        return
                    }
                    // Strip optional wake phrase prefix if user repeated "يا مساعد ..."
                    val cleanedCommand = detectWakeWordAndCommand(best)?.let { wake ->
                        wake.trailingCommand.ifBlank { best }
                    } ?: best

                    updateState(
                        mode = HandsFreeVoiceMode.SPEAKING,
                        partialText = cleanedCommand,
                        followUpSecondsLeft = 0,
                        statusLabelAr = "جاري التنفيذ والرد…",
                        errorMessageAr = ""
                    )
                    onCommandTranscript(cleanedCommand, currentSessionHandsFree)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        speechRecognizer = created
        return created
    }

    private fun schedulePendingWakeTrigger(match: WakePhraseMatch) {
        pendingWakeMatch = match
        pendingWakeTriggerRunnable?.let { mainHandler.removeCallbacks(it) }
        val delayMs = if (match.trailingCommand.isBlank()) 520L else 780L
        val r = Runnable {
            pendingWakeTriggerRunnable = null
            val latest = pendingWakeMatch ?: return@Runnable
            pendingWakeMatch = null
            if (_state.value.mode == HandsFreeVoiceMode.WAKE_STANDBY) {
                cancelRecognizerOnMain()
                dispatchWakeMatch(latest)
            }
        }
        pendingWakeTriggerRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun dispatchWakeMatch(match: WakePhraseMatch) {
        if (isReleased.get()) return
        currentSessionHandsFree = true
        onAudioDuckChanged(true)
        if (match.trailingCommand.isNotBlank()) {
            updateState(
                mode = HandsFreeVoiceMode.SPEAKING,
                partialText = match.trailingCommand,
                followUpSecondsLeft = 0,
                statusLabelAr = "سمعتك يا غالي…",
                errorMessageAr = ""
            )
            onCommandTranscript(match.trailingCommand, true)
        } else {
            updateState(
                mode = HandsFreeVoiceMode.WAKING,
                partialText = "",
                followUpSecondsLeft = 0,
                statusLabelAr = "هلا، آمرني…",
                errorMessageAr = ""
            )
            onWakeDetectedWithoutCommand()
        }
    }

    private fun updateState(
        mode: HandsFreeVoiceMode,
        partialText: String = _state.value.partialText,
        followUpSecondsLeft: Int = _state.value.followUpSecondsLeft,
        statusLabelAr: String = _state.value.statusLabelAr,
        errorMessageAr: String = ""
    ) {
        _state.value = HandsFreeVoiceUiState(
            mode = mode,
            isWakeWordEnabled = wakeWordEnabled,
            partialText = partialText,
            rmsDb = if (mode == HandsFreeVoiceMode.ACTIVE_COMMAND || mode == HandsFreeVoiceMode.FOLLOW_UP) _state.value.rmsDb else 0f,
            followUpSecondsLeft = followUpSecondsLeft,
            statusLabelAr = statusLabelAr,
            errorMessageAr = errorMessageAr
        )
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        const val FOLLOW_UP_WINDOW_SECONDS = 6

        private val WAKE_PHRASES_NORMALIZED = listOf(
            "هلا يا مساعد",
            "هلا مساعد",
            "يا مساعد",
            "يامساعد",
            "يا خوي",
            "ياخوي"
        )

        private val STOP_PHRASES_NORMALIZED = setOf(
            "خلاص",
            "بس خلاص",
            "خلاص شكرا",
            "لا خلاص",
            "لا شكرا",
            "شكرا",
            "مشكور",
            "يعطيك العافيه",
            "قف",
            "توقف",
            "انتهي",
            "مع السلامه",
            "الله يعطيك العافيه",
            "كفايه",
            "يكفي"
        )

        /**
         * Pure helper that detects Saudi wake phrases ("يا مساعد", "يا خوي", "هلا مساعد")
         * and extracts any inline command spoken right after the wake phrase.
         */
        fun detectWakeWordAndCommand(rawText: String): WakePhraseMatch? {
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return null
            val norm = SmartAdvisorActionRouter.normalizeArabicForSearch(trimmed)
                .replace(Regex("[،,.؟?!:]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            for (phrase in WAKE_PHRASES_NORMALIZED) {
                val idx = norm.indexOf(phrase)
                if (idx >= 0) {
                    val afterNorm = norm.substring(idx + phrase.length).trim()
                    return WakePhraseMatch(
                        wakePhrase = phrase,
                        trailingCommand = afterNorm
                    )
                }
            }
            return null
        }

        /**
         * Pure helper that detects when the driver ends a live hands-free conversation
         * (e.g. "خلاص", "شكراً", "قف", "مع السلامة").
         */
        fun isStopConversationPhrase(rawText: String): Boolean {
            val norm = SmartAdvisorActionRouter.normalizeArabicForSearch(rawText)
                .replace(Regex("[،,.؟?!:]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (norm.isEmpty()) return false
            if (norm in STOP_PHRASES_NORMALIZED) return true
            return norm.startsWith("خلاص ") && norm.length <= 22 ||
                norm.startsWith("شكرا ") && norm.length <= 22
        }

        /**
         * Checks whether the device is currently in an active voice/VoIP call or ringing,
         * using AudioManager.mode (zero dangerous phone permissions required).
         */
        fun isPhoneCallActive(context: Context): Boolean {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            val mode = runCatching { am.mode }.getOrDefault(AudioManager.MODE_NORMAL)
            return mode == AudioManager.MODE_IN_CALL ||
                mode == AudioManager.MODE_IN_COMMUNICATION ||
                mode == AudioManager.MODE_RINGTONE
        }
    }
}
