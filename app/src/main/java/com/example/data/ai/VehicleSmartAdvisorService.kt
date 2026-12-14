package com.example.data.ai

import android.util.Log
import com.example.data.advisor.SmartAdviceCategory
import com.example.data.advisor.SmartAdviceItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val TAG = "VehicleSmartAdvisorAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiAdviceUiState {
    data object Idle : AiAdviceUiState
    data object Loading : AiAdviceUiState
    data class Streaming(val partialText: String) : AiAdviceUiState
    data class Success(val advice: SmartAdviceItem, val modelUsed: String) : AiAdviceUiState
    data class Error(val messageAr: String) : AiAdviceUiState
}

data class VehicleAdvicePromptContext(
    val vehicleDisplayName: String,
    val vehicleModelId: String,
    val odometerKm: Double,
    val speedKmh: Int,
    val engineTempC: Int,
    val gearboxTempC: Int,
    val minTirePsi: Int,
    val batteryVolts: Float,
    val weatherTempC: Int?,
    val weatherConditionAr: String?,
    val weatherWindKmh: Int?,
    val topDueMaintenanceSummaryAr: String,
    val userTopicHint: String = ""
)

class VehicleSmartAdvisorService {

    private val adviceSchema = Schema.obj(
        properties = mapOf(
            "titleAr" to Schema.string(description = "عنوان عربي واضح ومختصر للنصيحة الذكية"),
            "categoryId" to Schema.enumeration(
                values = listOf("maintenance", "vehicle_care", "vehicle_specs_issues", "driving_weather"),
                description = "تصنيف النصيحة"
            ),
            "shortBannerAr" to Schema.string(description = "ملخص عربي مختصر في سطر واحد أو سطرين مناسب لشعار مدته 5 ثوانٍ على شاشة السيارة"),
            "fullBodyAr" to Schema.string(description = "شرح تفصيلي عملي بالعربية يشمل السبب والخطوات العملية والمشاكل التي ينبغي تجنبها"),
            "actionHintAr" to Schema.string(description = "توصية سريعة أو موعد صيانة مقترح بالعربية"),
            "isWarning" to Schema.boolean(description = "true إذا كان هناك تنبيه حراري أو صيانة أو إطارات عاجلة")
        )
    )

    private val sharedSystemInstruction = content {
        text(
            "أنت مستشار سيارات ذكي متخصص في الصيانة الوقائية، العناية بالسيارات، " +
                "وأنظمة الدفع الرباعي والتيربو خصوصاً في الأجواء الخليجية الحارة والصحراوية. " +
                "اكتب دائماً باللغة العربية الواضحة والعملية، ووجّه النصيحة بدقة حسب نوع السيارة " +
                "وحالة العدادات والطقس المرسلة لك دون اختلاق قراءات غير موجودة."
        )
    }

    private fun buildGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = adviceSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private suspend fun runWithFallback(
        prompt: String,
        onStreamText: (String) -> Unit
    ): Pair<String, String> {
        suspend fun collectFromModel(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamText(buffer.toString())
                }
            }
            return buffer.toString()
        }

        try {
            val result = withTimeout(PRIMARY_TIMEOUT_MS) { collectFromModel(primaryModel) }
            if (result.isNotBlank()) {
                return result to "gemini-4-hydrogen"
            }
            Log.w(TAG, "Primary model returned blank stream; failing over to flash-lite")
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure (${e.javaClass.simpleName}); failing over to flash-lite", e)
        }

        val fallbackResult = withTimeout(FALLBACK_TIMEOUT_MS) {
            try {
                val streamed = collectFromModel(fallbackModel)
                if (streamed.isNotBlank()) streamed else fallbackModel.generateContent(prompt).text.orEmpty()
            } catch (e: UnknownException) {
                if (!isTransientAiFailure(e)) throw e
                Log.w(TAG, "Fallback stream hit UnknownException; retrying unary generateContent", e)
                fallbackModel.generateContent(prompt).text.orEmpty()
            }
        }
        return fallbackResult to "gemini-3.5-flash-lite"
    }

    suspend fun generateVehicleAdvice(
        ctx: VehicleAdvicePromptContext,
        onStreamingChunk: (String) -> Unit
    ): AiAdviceUiState = withContext(Dispatchers.IO) {
        val prompt = buildStructuredPrompt(ctx)
        try {
            val (rawJson, modelUsed) = runWithFallback(prompt, onStreamingChunk)
            if (rawJson.isBlank()) {
                AiAdviceUiState.Error("أعاد الذكاء الاصطناعي استجابة فارغة. حاول مرة أخرى.")
            } else {
                val parsed = parseStructuredAdviceJson(rawJson, modelUsed)
                AiAdviceUiState.Success(advice = parsed, modelUsed = modelUsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini smart advice timed out", e)
            AiAdviceUiState.Error("انتهت مهلة الاتصال بالذكاء الاصطناعي. تأكد من استقرار الإنترنت وأعد المحاولة.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Gemini smart advice generation failed (cause=${e.cause?.javaClass?.simpleName}: ${e.cause?.message})",
                e
            )
            AiAdviceUiState.Error(formatAiFailureMessageAr(e))
        }
    }

    internal fun buildStructuredPrompt(ctx: VehicleAdvicePromptContext): String {
        val safeVehicleName = sanitizePromptField(ctx.vehicleDisplayName, 48).ifBlank { "هافال H9" }
        val safeModelId = sanitizePromptField(ctx.vehicleModelId, 32)
        val safeOdo = if (ctx.odometerKm.isFinite()) ctx.odometerKm.toLong().coerceAtLeast(0L) else 0L
        val safeWeatherCond = sanitizePromptField(ctx.weatherConditionAr.orEmpty(), 40).ifBlank { "غير متاح" }
        val safeMaint = sanitizePromptField(ctx.topDueMaintenanceSummaryAr, 120).ifBlank { "جميع الصيانات منتظمة" }
        val safeTopic = sanitizePromptField(ctx.userTopicHint, 100)
        val safeVolts = if (ctx.batteryVolts.isFinite()) String.format(java.util.Locale.US, "%.1f", ctx.batteryVolts) else "14.0"

        return buildString {
            appendLine("قدّم نصيحة ذكية مخصصة لقائد المركبة التالية بناءً على البيانات الحقيقية:")
            appendLine("- المركبة: $safeVehicleName ($safeModelId)")
            appendLine("- عداد المسافات الكلي: $safeOdo كم")
            appendLine("- السرعة الحالية: ${ctx.speedKmh.coerceIn(0, 260)} كم/س")
            appendLine("- حرارة المحرك: ${ctx.engineTempC}°C | حرارة القير: ${ctx.gearboxTempC}°C")
            appendLine("- أقل ضغط إطارات: ${ctx.minTirePsi} PSI | البطارية: ${safeVolts}V")
            appendLine("- حالة الطقس: $safeWeatherCond | درجة الحرارة: ${ctx.weatherTempC?.toString() ?: "غير متاح"}°C | الرياح: ${ctx.weatherWindKmh?.toString() ?: "غير متاح"} كم/س")
            appendLine("- أبرز حالة صيانة: $safeMaint")
            if (safeTopic.isNotBlank()) {
                appendLine("- محور التركيز المطلوب: $safeTopic")
            } else {
                appendLine("- قدّم مزيجاً ذكياً بين العناية بالسيارة، الالتزام بالصيانة الدورية، أو نقطة قوة/مشكلة معروفة في هذا الطراز لتجنبها.")
            }
            appendLine("اجعل shortBannerAr مختصراً ومفيداً جداً للظهور في شعار أعلى الشاشة لمدة 5 ثوانٍ، واجعل fullBodyAr غنياً ومفصلاً عند الضغط لقراءة المزيد.")
        }
    }

    companion object {
        internal fun sanitizePromptField(raw: String, maxLen: Int): String {
            return raw
                .replace(Regex("[\\r\\n\\t\\p{Cntrl}]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(maxLen)
        }

        internal fun parseStructuredAdviceJson(rawJson: String, modelUsed: String): SmartAdviceItem {
            val json = JSONObject(rawJson)
            val title = json.getString("titleAr").trim().take(120)
            val catId = json.optString("categoryId", "vehicle_care").trim()
            val shortBanner = json.getString("shortBannerAr").trim().take(200)
            val fullBody = json.getString("fullBodyAr").trim().take(3500)
            val actionHint = json.optString("actionHintAr", "").trim().take(140)
            val isWarning = json.optBoolean("isWarning", false)

            require(title.isNotEmpty() && shortBanner.isNotEmpty() && fullBody.isNotEmpty()) {
                "Empty required fields in Gemini advice payload"
            }

            return SmartAdviceItem(
                id = "ai_${System.currentTimeMillis()}",
                category = SmartAdviceCategory.fromId(catId),
                titleAr = title,
                shortBannerAr = shortBanner,
                fullBodyAr = fullBody,
                actionHintAr = actionHint.ifBlank { "موصى به عبر المستشار الذكي" },
                isWarning = isWarning,
                isAiGenerated = true,
                modelTag = modelUsed
            )
        }

        internal fun isTransientAiFailure(e: Exception): Boolean {
            val causes = generateSequence<Throwable>(e) { it.cause }.take(6).toList()
            val anyNonTransient = causes.any { cause ->
                val msg = cause.message.orEmpty().lowercase()
                cause is IllegalArgumentException ||
                    cause is SecurityException ||
                    msg.contains("app check") ||
                    msg.contains("appcheck") ||
                    NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)
            }
            if (anyNonTransient) return false

            return when (e) {
                is RequestTimeoutException,
                is QuotaExceededException -> true
                is ServerException -> {
                    val msg = e.message.orEmpty().lowercase()
                    TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> msg.contains(phrase) }
                }
                is UnknownException -> true
                else -> causes.any {
                    it is IOException ||
                        it is ConnectException ||
                        it is SocketTimeoutException ||
                        it is UnknownHostException
                }
            }
        }

        internal fun formatAiFailureMessageAr(e: Throwable): String {
            val causes = generateSequence<Throwable>(e) { it.cause }.take(6).toList()
            val combinedMessages = causes.joinToString(" | ") { it.message.orEmpty() }.lowercase()

            if (combinedMessages.contains("app check") ||
                combinedMessages.contains("appcheck") ||
                Regex("\\b403\\b").containsMatchIn(combinedMessages)
            ) {
                return "تعذر التحقق الأمني (App Check) لخدمة الذكاء الاصطناعي."
            }
            if (Regex("\\b429\\b").containsMatchIn(combinedMessages) ||
                combinedMessages.contains("quota")
            ) {
                return "تم بلوغ حد الطلبات المؤقت للذكاء الاصطناعي. حاول بعد قليل."
            }
            if (causes.any {
                    it is UnknownHostException ||
                        it is ConnectException ||
                        it is SocketTimeoutException ||
                        it is IOException
                }
            ) {
                return "تعذر الاتصال بخدمة الذكاء الاصطناعي مؤقتاً — تحقق من استقرار الإنترنت وأعد المحاولة."
            }
            if (e is UnknownException) {
                val rootCauseMsg = causes.drop(1)
                    .mapNotNull { it.localizedMessage?.trim() }
                    .firstOrNull {
                        it.isNotBlank() && !it.equals("Something unexpected happened.", ignoreCase = true)
                    }
                return if (rootCauseMsg != null) {
                    "حدث انقطاع غير متوقع أثناء الاتصال بخادم الذكاء الاصطناعي ($rootCauseMsg). حاول مجدداً."
                } else {
                    "حدث انقطاع غير متوقع أثناء الاتصال بخادم الذكاء الاصطناعي. حاول مجدداً."
                }
            }
            return e.localizedMessage
                ?.takeIf { it.isNotBlank() }
                ?.let { "تعذر توليد النصيحة الذكية: $it" }
                ?: "تعذر الاتصال بخدمة الذكاء الاصطناعي."
        }
    }
}
