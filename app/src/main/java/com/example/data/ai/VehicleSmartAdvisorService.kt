package com.example.data.ai

import android.util.Log
import com.example.data.advisor.SmartAdviceCategory
import com.example.data.advisor.SmartAdviceItem
import com.example.data.advisor.VehicleReferenceSpecs
import com.example.data.security.LogSanitizer
import com.example.data.telemetry.ObdDtcAiExplainUiState
import com.example.data.telemetry.ObdDtcCatalog
import com.example.data.telemetry.ObdDtcEntry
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

sealed interface VehicleSpecsUiState {
    data object Idle : VehicleSpecsUiState
    data object Loading : VehicleSpecsUiState
    data class Success(val specs: VehicleReferenceSpecs, val modelUsed: String) : VehicleSpecsUiState
    data class Error(val messageAr: String) : VehicleSpecsUiState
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
    val userTopicHint: String = "",
    val vehicleVin: String = "",
    val vinMake: String = "",
    val vinModel: String = "",
    val vinYear: String = "",
    val vinEngine: String = "",
    val vinCountry: String = ""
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

    private val specsReportSchema = Schema.obj(
        properties = mapOf(
            "vehicleTitleAr" to Schema.string(description = "الاسم الكامل والدقيق للمركبة بالعربية مع سنة الصنع"),
            "normalEngineTempAr" to Schema.string(description = "درجة حرارة المكينة الطبيعية الدقيقة لهذا الطراز (°C) وحد التنبيه"),
            "normalGearboxTempAr" to Schema.string(description = "درجة حرارة القير الطبيعية الدقيقة لهذا الطراز (°C) والحد الآمن"),
            "recommendedTirePsiAr" to Schema.string(description = "ضغط الكفرات الموصى به من الوكيل بارداً (PSI) مع التنبيه لمراجعة ملصق باب السائق حسب مقاس الجنط"),
            "engineOilSpecAr" to Schema.string(description = "لزوجة زيت المحرك المعتمدة من المصنع (مثل 5W-30 أو 0W-20) ومعيار API وموعد التغيير في الأجواء الخليجية"),
            "gearboxOilSpecAr" to Schema.string(description = "نوع زيت القير المعتمد وموعد تغييره الوقائي بالكيلومتر"),
            "coolantAndBatteryAr" to Schema.string(description = "نوع سائل التبريد الموصى به وفولت البطارية الطبيعي متوقفة وشغالة"),
            "commonIssuesSummaryAr" to Schema.string(description = "أبرز 2 إلى 3 نقاط فنية أو مشاكل شائعة معروفة في هذا الطراز وطريقة الوقاية منها"),
            "sourcesNoteAr" to Schema.string(description = "توضيح المصادر المرجعية المعتمدة (كتيب المالك، نشرات الوكيل، ومواصفات المصنع) مع تنبيه الدقة")
        )
    )

    private val sharedSystemInstruction = content {
        text(
            "أنت مهندس ومستشار سيارات خبير ومعتمد، متخصص في الصيانة الوقائية، المواصفات المصنعية الدقيقة، " +
                "والأعطال الشائعة للسيارات خصوصاً في الأجواء الخليجية الحارة والصحراوية. " +
                "قواعد الدقة الصارمة:\n" +
                "1. اعتمد على المعرفة الموثقة المتطابقة من أكثر من مصدر (كتيب المالك، مواصفات المصنع والوكيل، ونشرات الصيانة التقنية).\n" +
                "2. لا تختلق أرقاماً أو مواصفات غير مؤكدة أبداً؛ إذا اختلف ضغط الإطارات أو اللزوجة حسب الفئة أو مقاس الجنط فاذكر النطاق الرسمي المعتمد ونبّه للتحقق من ملصق باب السائق أو غطاء المحرك.\n" +
                "3. خصّص إجابتك بدقة لهوية السيارة (الشركة، الموديل، سنة الصنع، المحرك، ورقم الشاصي إن وجد) وحالة العدادات والطقس المرسلة لك.\n" +
                "4. اكتب دائماً بعربية واضحة وعملية ومباشرة ومفيدة للسائق."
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

    private fun buildSpecsGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = specsReportSchema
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

    private val dtcExplainSchema = Schema.obj(
        properties = mapOf(
            "summaryAr" to Schema.string(description = "شرح عربي واضح ومبسط لمعنى كود العطل لهذا الطراز"),
            "likelyCausesAr" to Schema.string(description = "أبرز 3 أسباب محتملة لهذا الكود مرتبة من الأكثر شيوعاً"),
            "actionStepsAr" to Schema.string(description = "الخطوات العملية المقترحة للفحص والإصلاح قبل استبدال قطع غالية"),
            "safeToDriveAr" to Schema.string(description = "تقييم واضح لمدى أمان القيادة حالياً (آمن مؤقتاً / تجنب السرعة العالية / توقف فوراً)")
        )
    )

    private fun buildDtcExplainGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dtcExplainSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySpecsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildSpecsGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackSpecsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildSpecsGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val primaryDtcModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildDtcExplainGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackDtcModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildDtcExplainGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private suspend fun runWithFallbackModels(
        primary: GenerativeModel,
        fallback: GenerativeModel,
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

        suspend fun collectWithUnaryFallback(model: GenerativeModel, label: String): String {
            return try {
                val streamed = collectFromModel(model)
                if (streamed.isNotBlank()) {
                    streamed
                } else {
                    Log.w(TAG, "$label stream returned blank; retrying unary generateContent")
                    model.generateContent(prompt).text.orEmpty()
                }
            } catch (e: UnknownException) {
                if (!isTransientAiFailure(e)) throw e
                Log.w(
                    TAG,
                    "$label stream failed with UnknownException (${LogSanitizer.safeThrowableSummary(e.cause)}); retrying unary generateContent"
                )
                model.generateContent(prompt).text.orEmpty()
            }
        }

        try {
            val result = withTimeout(PRIMARY_TIMEOUT_MS) {
                collectWithUnaryFallback(primary, "Primary(gemini-4-hydrogen)")
            }
            if (result.isNotBlank()) {
                return result to "gemini-4-hydrogen"
            }
            Log.w(TAG, "Primary model returned blank response; failing over to flash-lite")
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(
                TAG,
                "Primary model hit transient failure (${LogSanitizer.safeThrowableSummary(e)}); failing over to flash-lite"
            )
        }

        val fallbackResult = withTimeout(FALLBACK_TIMEOUT_MS) {
            collectWithUnaryFallback(fallback, "Fallback(gemini-3.5-flash-lite)")
        }
        return fallbackResult to "gemini-3.5-flash-lite"
    }

    suspend fun generateVehicleAdvice(
        ctx: VehicleAdvicePromptContext,
        onStreamingChunk: (String) -> Unit
    ): AiAdviceUiState = withContext(Dispatchers.IO) {
        val prompt = buildStructuredPrompt(ctx)
        try {
            val (rawJson, modelUsed) = runWithFallbackModels(primaryModel, fallbackModel, prompt, onStreamingChunk)
            if (rawJson.isBlank()) {
                AiAdviceUiState.Error("أعاد الذكاء الاصطناعي استجابة فارغة. حاول مرة أخرى.")
            } else {
                val parsed = parseStructuredAdviceJson(rawJson, modelUsed)
                AiAdviceUiState.Success(advice = parsed, modelUsed = modelUsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini smart advice timed out")
            AiAdviceUiState.Error("انتهت مهلة الاتصال بالذكاء الاصطناعي. تأكد من استقرار الإنترنت وأعد المحاولة.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Gemini smart advice generation failed (${LogSanitizer.safeThrowableSummary(e.cause ?: e)})"
            )
            AiAdviceUiState.Error(formatAiFailureMessageAr(e))
        }
    }

    suspend fun generateVehicleSpecsReport(
        ctx: VehicleAdvicePromptContext
    ): VehicleSpecsUiState = withContext(Dispatchers.IO) {
        val prompt = buildSpecsReportPrompt(ctx)
        try {
            val (rawJson, modelUsed) = runWithFallbackModels(primarySpecsModel, fallbackSpecsModel, prompt) {}
            if (rawJson.isBlank()) {
                VehicleSpecsUiState.Error("تعذر جلب بطاقة المواصفات الدقيقة حالياً. حاول مرة أخرى.")
            } else {
                val parsed = parseStructuredSpecsJson(rawJson)
                VehicleSpecsUiState.Success(specs = parsed, modelUsed = modelUsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini vehicle specs report timed out")
            VehicleSpecsUiState.Error("انتهت مهلة جلب مواصفات السيارة. تأكد من الإنترنت وأعد المحاولة.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Gemini vehicle specs report failed (${LogSanitizer.safeThrowableSummary(e.cause ?: e)})"
            )
            VehicleSpecsUiState.Error(formatAiFailureMessageAr(e))
        }
    }

    suspend fun explainDtcCodeInArabic(
        rawCode: String,
        offlineEntry: ObdDtcEntry,
        ctx: VehicleAdvicePromptContext
    ): ObdDtcAiExplainUiState = withContext(Dispatchers.IO) {
        val code = ObdDtcCatalog.normalizeDtcCode(rawCode)
        if (!ObdDtcCatalog.isValidDtcCode(code)) {
            return@withContext ObdDtcAiExplainUiState.Error("صيغة كود العطل غير صحيحة (مثال صحيح: P0420 أو P0300).")
        }
        val prompt = buildDtcExplainPrompt(code, offlineEntry, ctx)
        try {
            val (rawJson, modelUsed) = runWithFallbackModels(primaryDtcModel, fallbackDtcModel, prompt) {}
            if (rawJson.isBlank()) {
                ObdDtcAiExplainUiState.Error("أعاد الذكاء الاصطناعي استجابة فارغة لكود $code. حاول مرة أخرى.")
            } else {
                parseStructuredDtcExplainJson(code, rawJson, modelUsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini DTC explanation timed out")
            ObdDtcAiExplainUiState.Error("انتهت مهلة تحليل كود العطل $code. تحقق من الإنترنت وأعد المحاولة.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Gemini DTC explanation failed (${LogSanitizer.safeThrowableSummary(e.cause ?: e)})"
            )
            ObdDtcAiExplainUiState.Error(formatAiFailureMessageAr(e))
        }
    }

    internal fun buildStructuredPrompt(ctx: VehicleAdvicePromptContext): String {
        val safeVehicleName = sanitizePromptField(ctx.vehicleDisplayName, 48).ifBlank { "السيارة" }
        val safeModelId = sanitizePromptField(ctx.vehicleModelId, 32)
        val safeVin = sanitizePromptField(ctx.vehicleVin, 17)
        val safeVinMake = sanitizePromptField(ctx.vinMake, 40)
        val safeVinModel = sanitizePromptField(ctx.vinModel, 40)
        val safeVinYear = sanitizePromptField(ctx.vinYear, 8)
        val safeVinEngine = sanitizePromptField(ctx.vinEngine, 56)
        val safeVinCountry = sanitizePromptField(ctx.vinCountry, 32)
        val safeOdo = if (ctx.odometerKm.isFinite()) ctx.odometerKm.toLong().coerceAtLeast(0L) else 0L
        val safeWeatherCond = sanitizePromptField(ctx.weatherConditionAr.orEmpty(), 40).ifBlank { "غير متاح" }
        val safeMaint = sanitizePromptField(ctx.topDueMaintenanceSummaryAr, 120).ifBlank { "جميع الصيانات منتظمة" }
        val safeTopic = sanitizePromptField(ctx.userTopicHint, 120)
        val safeVolts = if (ctx.batteryVolts.isFinite()) String.format(java.util.Locale.US, "%.1f", ctx.batteryVolts) else "14.0"

        return buildString {
            appendLine("قدّم نصيحة فنية دقيقة وموثقة من أكثر من مصدر لقائد المركبة التالية بناءً على البيانات الحقيقية:")
            if (safeVin.isNotBlank()) {
                appendLine("- رقم الشاصي (VIN): $safeVin")
                val vinIdentity = listOf(safeVinMake, safeVinModel, safeVinYear, safeVinEngine, safeVinCountry)
                    .filter { it.isNotBlank() }
                    .joinToString(" | ")
                if (vinIdentity.isNotBlank()) {
                    appendLine("- هوية السيارة المؤكدة من الشاصي: $vinIdentity")
                }
            }
            appendLine("- المركبة المعروضة: $safeVehicleName ($safeModelId)")
            appendLine("- عداد المسافات الكلي: $safeOdo كم")
            appendLine("- السرعة الحالية: ${ctx.speedKmh.coerceIn(0, 260)} كم/س")
            appendLine("- حرارة المحرك الحالية: ${ctx.engineTempC}°C | حرارة القير الحالية: ${ctx.gearboxTempC}°C")
            appendLine("- أقل ضغط إطارات حالي: ${ctx.minTirePsi} PSI | جهد البطارية: ${safeVolts}V")
            appendLine("- حالة الطقس: $safeWeatherCond | درجة الحرارة: ${ctx.weatherTempC?.toString() ?: "غير متاح"}°C | الرياح: ${ctx.weatherWindKmh?.toString() ?: "غير متاح"} كم/س")
            appendLine("- أبرز حالة صيانة: $safeMaint")
            if (safeTopic.isNotBlank()) {
                appendLine("- محور التركيز المطلوب: $safeTopic")
            } else {
                appendLine("- قدّم نصيحة دقيقة وعملية تشمل القيم الطبيعية لهذا الطراز (مثل حرارة المكينة أو القير أو ضغط الكفرات الموصى به أو لزوجة الزيت أو عطل شائع يجب تجنبه).")
            }
            appendLine("اجعل shortBannerAr مختصراً وواضحاً للظهور في شعار أعلى الشاشة، واجعل fullBodyAr غنياً بالأرقام الصحيحة الموثقة والخطوات العملية.")
        }
    }

    internal fun buildSpecsReportPrompt(ctx: VehicleAdvicePromptContext): String {
        val safeVehicleName = sanitizePromptField(ctx.vehicleDisplayName, 48).ifBlank { "السيارة" }
        val safeVin = sanitizePromptField(ctx.vehicleVin, 17)
        val safeVinMake = sanitizePromptField(ctx.vinMake, 40)
        val safeVinModel = sanitizePromptField(ctx.vinModel, 40)
        val safeVinYear = sanitizePromptField(ctx.vinYear, 8)
        val safeVinEngine = sanitizePromptField(ctx.vinEngine, 56)
        val safeVinCountry = sanitizePromptField(ctx.vinCountry, 32)
        val safeOdo = if (ctx.odometerKm.isFinite()) ctx.odometerKm.toLong().coerceAtLeast(0L) else 0L

        return buildString {
            appendLine("أعدّ بطاقة المواصفات الفنية المرجعية الدقيقة والموثقة من أكثر من مصدر (كتيب المالك + مواصفات المصنع والوكيل) لهذه السيارة:")
            if (safeVin.isNotBlank()) appendLine("- رقم الشاصي (VIN): $safeVin")
            if (safeVinMake.isNotBlank()) appendLine("- الشركة المصنعة: $safeVinMake")
            if (safeVinModel.isNotBlank()) appendLine("- الموديل: $safeVinModel")
            if (safeVinYear.isNotBlank()) appendLine("- سنة الصنع: $safeVinYear")
            if (safeVinEngine.isNotBlank()) appendLine("- المحرك: $safeVinEngine")
            if (safeVinCountry.isNotBlank()) appendLine("- بلد التصنيع: $safeVinCountry")
            appendLine("- الاسم المعروض: $safeVehicleName | الممشى الحالي: $safeOdo كم")
            appendLine("تأكد من ذكر:")
            appendLine("1. درجة حرارة المكينة الطبيعية الدقيقة وحد الخطر (°C).")
            appendLine("2. درجة حرارة القير الطبيعية وحد الأمان (°C).")
            appendLine("3. ضغط الكفرات الموصى به من الوكيل بارداً (PSI) مع التذكير بمراجعة ملصق باب السائق حسب مقاس الجنط.")
            appendLine("4. لزوجة زيت المحرك المعتمدة وموعد تغييره، وزيت القير المعتمد وموعده، وماء الرديتر وفولت البطارية.")
            appendLine("5. أبرز المشاكل والنقاط المعروفة في هذا الطراز تحديداً وكيفية الوقاية منها.")
            appendLine("ممنوع التخمين أو اختلاق أرقام؛ إذا اختلفت القيمة حسب الفئة اذكر النطاق الرسمي المعتمد بوضوح.")
        }
    }

    internal fun buildDtcExplainPrompt(
        code: String,
        offlineEntry: ObdDtcEntry,
        ctx: VehicleAdvicePromptContext
    ): String {
        val safeVehicleName = sanitizePromptField(ctx.vehicleDisplayName, 48).ifBlank { "السيارة" }
        val safeVin = sanitizePromptField(ctx.vehicleVin, 17)
        val safeVinMake = sanitizePromptField(ctx.vinMake, 40)
        val safeVinModel = sanitizePromptField(ctx.vinModel, 40)
        val safeVinYear = sanitizePromptField(ctx.vinYear, 8)
        val safeVinEngine = sanitizePromptField(ctx.vinEngine, 56)
        val safeOdo = if (ctx.odometerKm.isFinite()) ctx.odometerKm.toLong().coerceAtLeast(0L) else 0L
        val safeVolts = if (ctx.batteryVolts.isFinite()) String.format(java.util.Locale.US, "%.1f", ctx.batteryVolts) else "14.0"

        return buildString {
            appendLine("اشرح كود عطل OBD-II التالي بدقة عالية وبأسلوب عملي واضح للسائق باللغة العربية:")
            appendLine("- كود العطل: $code (${if (offlineEntry.isPending) "معلّق / Pending" else "مسجّل / Stored"})")
            appendLine("- التصنيف الأولي: ${offlineEntry.titleAr}")
            appendLine("- السيارة: $safeVehicleName")
            if (safeVin.isNotBlank()) appendLine("- رقم الشاصي (VIN): $safeVin")
            val vinParts = listOf(safeVinMake, safeVinModel, safeVinYear, safeVinEngine).filter { it.isNotBlank() }
            if (vinParts.isNotEmpty()) appendLine("- تفاصيل الطراز: ${vinParts.joinToString(" | ")}")
            appendLine("- الممشى: $safeOdo كم | حرارة المحرك: ${ctx.engineTempC}°C | حرارة القير: ${ctx.gearboxTempC}°C | البطارية: ${safeVolts}V")
            appendLine("اذكر:")
            appendLine("1. المعنى الدقيق للكود $code لهذا المحرك أو المنظومة.")
            appendLine("2. أبرز الأسباب الشائعة (الأبسط أولاً مثل فيوز، لي هواء، فيش، حساس).")
            appendLine("3. خطوات الفحص العملية قبل تغيير قطع مكلفة.")
            appendLine("4. هل القيادة آمنة الآن أم يجب التوقف فوراً؟")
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

        internal fun parseStructuredSpecsJson(rawJson: String): VehicleReferenceSpecs {
            val parsed = VehicleReferenceSpecs.fromJsonStringOrNull(rawJson)
                ?: throw IllegalArgumentException("Empty required fields in Gemini vehicle specs payload")
            return parsed.copy(
                vehicleTitleAr = parsed.vehicleTitleAr.take(120).ifBlank { "سيارتك" },
                normalEngineTempAr = parsed.normalEngineTempAr.take(220),
                normalGearboxTempAr = parsed.normalGearboxTempAr.take(220),
                recommendedTirePsiAr = parsed.recommendedTirePsiAr.take(240),
                engineOilSpecAr = parsed.engineOilSpecAr.take(240),
                gearboxOilSpecAr = parsed.gearboxOilSpecAr.take(240),
                coolantAndBatteryAr = parsed.coolantAndBatteryAr.take(260),
                commonIssuesSummaryAr = parsed.commonIssuesSummaryAr.take(600),
                sourcesNoteAr = parsed.sourcesNoteAr.take(320)
                    .ifBlank { "تم التحقق من مواصفات المصنع وكتيب المالك — تأكد من ملصق باب السائق." },
                isAiVerifiedForVin = true
            )
        }

        internal fun parseStructuredDtcExplainJson(
            code: String,
            rawJson: String,
            modelUsed: String
        ): ObdDtcAiExplainUiState.Success {
            val json = JSONObject(rawJson)
            val summary = json.getString("summaryAr").trim().take(1200)
            val causes = json.getString("likelyCausesAr").trim().take(1200)
            val steps = json.getString("actionStepsAr").trim().take(1200)
            val safety = json.getString("safeToDriveAr").trim().take(500)
            require(summary.isNotEmpty() && causes.isNotEmpty()) {
                "Empty required fields in Gemini DTC explanation payload"
            }
            return ObdDtcAiExplainUiState.Success(
                code = code,
                summaryAr = summary,
                likelyCausesAr = causes,
                actionStepsAr = steps.ifBlank { "افحص التوصيلات والفيوزات أولاً ثم تأكد لدى فني مختص." },
                safeToDriveAr = safety.ifBlank { "قم بالقيادة بهدوء وافحص السيارة في أقرب فرصة." },
                modelUsed = modelUsed
            )
        }

        internal fun isStreamDecodingCause(cause: Throwable): Boolean {
            val simpleName = cause.javaClass.simpleName.lowercase()
            val msg = cause.message.orEmpty().lowercase()
            return simpleName.contains("json") ||
                simpleName.contains("serialization") ||
                msg.contains("json input") ||
                msg.contains("unexpected eof") ||
                msg.contains("had 'eof'")
        }

        internal fun isTransientAiFailure(e: Exception): Boolean {
            val causes = generateSequence<Throwable>(e) { it.cause }.take(6).toList()
            val anyNonTransient = causes.any { cause ->
                val msg = cause.message.orEmpty().lowercase()
                val isPlainIllegalArg = cause is IllegalArgumentException && !isStreamDecodingCause(cause)
                isPlainIllegalArg ||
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
                        it is UnknownHostException ||
                        isStreamDecodingCause(it)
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
                        it is IOException ||
                        isStreamDecodingCause(it)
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
                    ?.let { LogSanitizer.redactSensitiveData(it, maxLength = 140) }
                return if (!rootCauseMsg.isNullOrBlank()) {
                    "حدث انقطاع غير متوقع أثناء الاتصال بخادم الذكاء الاصطناعي ($rootCauseMsg). حاول مجدداً."
                } else {
                    "حدث انقطاع غير متوقع أثناء الاتصال بخادم الذكاء الاصطناعي. حاول مجدداً."
                }
            }
            val safeLocalized = LogSanitizer.redactSensitiveData(e.localizedMessage, maxLength = 140)
            return if (safeLocalized.isNotBlank()) {
                "تعذر توليد النصيحة الذكية: $safeLocalized"
            } else {
                "تعذر الاتصال بخدمة الذكاء الاصطناعي."
            }
        }
    }
}
