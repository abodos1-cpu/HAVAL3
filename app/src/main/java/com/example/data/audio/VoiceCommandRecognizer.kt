package com.example.data.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

sealed interface VoiceRecognizerUiState {
    data object Idle : VoiceRecognizerUiState
    data class Listening(val partialText: String = "", val rmsDb: Float = 0f) : VoiceRecognizerUiState
    data class Processing(val recognizedText: String) : VoiceRecognizerUiState
    data class Error(val messageAr: String) : VoiceRecognizerUiState
}

/**
 * Arabic (ar-SA) hands-free SpeechRecognizer controller designed for Android car head units.
 * Runs all SpeechRecognizer operations safely on the main Looper, gracefully reports missing
 * recognition services, and forwards final Arabic transcripts to the Smart Co-Pilot.
 */
class VoiceCommandRecognizer(
    context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val isReleased = AtomicBoolean(false)

    private var speechRecognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow<VoiceRecognizerUiState>(VoiceRecognizerUiState.Idle)
    val state: StateFlow<VoiceRecognizerUiState> = _state.asStateFlow()

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(appContext)
    }.getOrDefault(false)

    fun startListening() {
        if (isReleased.get()) return
        runOnMain {
            if (isReleased.get()) return@runOnMain
            if (!isAvailable()) {
                _state.value = VoiceRecognizerUiState.Error(
                    "خدمة التعرف الصوتي (Google Speech) غير مفعّلة على هذه الشاشة — يمكنك كتابة سؤالك أو استخدام الأزرار السريعة."
                )
                return@runOnMain
            }

            try {
                val recognizer = ensureRecognizerOnMain()
                recognizer.cancel()
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_800L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_400L)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث الآن مع مستشار السيارة…")
                }
                _state.value = VoiceRecognizerUiState.Listening()
                recognizer.startListening(intent)
            } catch (_: SecurityException) {
                _state.value = VoiceRecognizerUiState.Error("يرجى منح صلاحية الميكروفون للاستماع للأوامر الصوتية.")
            } catch (_: Exception) {
                _state.value = VoiceRecognizerUiState.Error("تعذر تشغيل الميكروفون حالياً — حاول مرة أخرى.")
            }
        }
    }

    fun stopListening() {
        runOnMain {
            runCatching { speechRecognizer?.stopListening() }
            if (_state.value is VoiceRecognizerUiState.Listening) {
                val partial = (_state.value as VoiceRecognizerUiState.Listening).partialText.trim()
                if (partial.isNotEmpty()) {
                    _state.value = VoiceRecognizerUiState.Processing(partial)
                } else {
                    _state.value = VoiceRecognizerUiState.Idle
                }
            }
        }
    }

    fun cancel() {
        runOnMain {
            runCatching { speechRecognizer?.cancel() }
            _state.value = VoiceRecognizerUiState.Idle
        }
    }

    fun clearErrorOrReset() {
        if (_state.value is VoiceRecognizerUiState.Error || _state.value is VoiceRecognizerUiState.Processing) {
            _state.value = VoiceRecognizerUiState.Idle
        }
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        runOnMain {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
            _state.value = VoiceRecognizerUiState.Idle
        }
    }

    private fun ensureRecognizerOnMain(): SpeechRecognizer {
        speechRecognizer?.let { return it }
        val created = SpeechRecognizer.createSpeechRecognizer(appContext)
        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (!isReleased.get()) {
                    _state.value = VoiceRecognizerUiState.Listening(partialText = "", rmsDb = 0f)
                }
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) {
                val curr = _state.value
                if (curr is VoiceRecognizerUiState.Listening && rmsdB.isFinite()) {
                    _state.value = curr.copy(rmsDb = rmsdB.coerceIn(0f, 12f))
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                val curr = _state.value
                if (curr is VoiceRecognizerUiState.Listening && curr.partialText.isNotBlank()) {
                    _state.value = VoiceRecognizerUiState.Processing(curr.partialText.trim())
                }
            }

            override fun onError(error: Int) {
                if (isReleased.get()) return
                val messageAr = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "مشكلة في تسجيل الصوت — تأكد من ميكروفون الشاشة."
                    SpeechRecognizer.ERROR_CLIENT -> "تم إيقاف الاستماع."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يلزم تفعيل صلاحية الميكروفون أولاً."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "تعذر التعرف الصوتي لضعف الإنترنت — حاول مجدداً."
                    SpeechRecognizer.ERROR_NO_MATCH -> "لم أتمكن من سماع الأمر بوضوح — اضغط الميكروفون وتحدث مجدداً."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "خدمة الصوت مشغولة لحظياً — أعد المحاولة."
                    SpeechRecognizer.ERROR_SERVER -> "تعذر الاتصال بخدمة التعرف الصوتي حالياً."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "لم يتم التقاط صوت — اضغط الميكروفون وتحدث مباشرة."
                    else -> "تعذر إكمال الأمر الصوتي — حاول مرة أخرى."
                }
                if (error == SpeechRecognizer.ERROR_CLIENT) {
                    _state.value = VoiceRecognizerUiState.Idle
                } else {
                    _state.value = VoiceRecognizerUiState.Error(messageAr)
                }
            }

            override fun onResults(results: Bundle?) {
                if (isReleased.get()) return
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
                if (best.isNotEmpty()) {
                    _state.value = VoiceRecognizerUiState.Processing(best)
                    onFinalTranscript(best)
                } else {
                    _state.value = VoiceRecognizerUiState.Error("لم يتم التقاط كلام واضح — حاول مرة أخرى.")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (isReleased.get()) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { !it.isNullOrBlank() }
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    val currentRms = (_state.value as? VoiceRecognizerUiState.Listening)?.rmsDb ?: 0f
                    _state.value = VoiceRecognizerUiState.Listening(partialText = partial, rmsDb = currentRms)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        speechRecognizer = created
        return created
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
