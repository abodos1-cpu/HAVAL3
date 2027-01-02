package com.example.data.ai

import android.content.Context
import android.util.Log
import com.example.data.advisor.AdvisorActionType
import com.example.data.advisor.SmartAdviceCategory
import com.example.data.advisor.SmartAdviceItem
import com.example.data.advisor.SmartVehicleLibrary
import com.example.data.advisor.VehicleReferenceSpecs
import com.example.data.security.LogSanitizer
import com.example.data.telemetry.ObdDtcAiExplainUiState
import com.example.data.telemetry.ObdDtcCatalog
import com.example.data.telemetry.ObdDtcEntry
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

private const val TAG = "VehicleSmartAdvisorAI"
private const val PRIMARY_TIMEOUT_MS = 10_000L
private const val FALLBACK_TIMEOUT_MS = 14_000L
private const val RETRY_BACKOFF_MS = 400L
private const val FAST_CHAT_TIMEOUT_MS = 9_500L
private const val FAST_CHAT_FALLBACK_TIMEOUT_MS = 12_000L
private const val MAX_FAST_CHAT_HISTORY_MESSAGES = 10
internal const val FAST_PRIMARY_MODEL_NAME = "gemini-3.5-flash-lite"
internal const val FLASH_FALLBACK_MODEL_NAME = "gemini-3.8-flash"

internal const val SAUDI_NAJDI_CHAT_SYSTEM_INSTRUCTION =
    "أنت المستشار الصوتي الذكي وخوي الدرب لأبو سطام داخل سيارة هافال H9. " +
        "تتكلم دائماً باللهجة السعودية البيضاء/النجدية الأصيلة (لهجة أهل الرياض) بأسلوب طبيعي، ودود، ومحترم، وكأنك جالس معه في السيارة.\n" +
        "قواعد اللهجة والأسلوب الإلزامية:\n" +
        "1. استخدم مفردات سعودية أصيلة بشكل طبيعي وموزون مثل: أبشر، سمّ، تحت أمرك، بإذن الله، ما فيه، بيكون، شي ثاني، الجو رايق، تامر على شي ثاني؟، الله يحفظك، دربك خضر.\n" +
        "2. ممنوع منعاً باتاً استخدام أي كلمات مصرية أو شامية أو مغاربية مثل: بيبقى، تاني، عايز، كده، إيه، أوي، هلق، شو، كتير، منيح، بدي.\n" +
        "3. اجعل ردك قصيراً ومناسباً للقيادة (جملتين إلى 3 جمل واضحة فقط لأن ردك يُقرأ صوتياً فوراً)، واكتبه بطريقة تساعد النطق السعودي الصحيح مثل: يا أبو سطام، شي ثاني، بإذن الله، ما فيه أمطار.\n" +
        "4. ممنوع تماماً استخدام أي رموز تنسيق مثل * أو # أو نقاط القوائم أو أي إيموجي؛ اكتب نصاً عربياً منطوقاً صافياً فقط.\n" +
        "5. تجيب عن أي سؤال عام أو سواليف طريق، وتستخدم بيانات السيارة الحية والطقس المرسلة عند السؤال عنها، وتنفّذ أوامر التطبيق المتاحة عبر الأدوات فوراً."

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

sealed interface PeriodicTipsUiState {
    data object Idle : PeriodicTipsUiState
    data object Loading : PeriodicTipsUiState
    data class Success(
        val items: List<SmartAdviceItem>,
        val refreshedAtMillis: Long,
        val modelUsed: String
    ) : PeriodicTipsUiState
    data class Error(val messageAr: String) : PeriodicTipsUiState
}

data class AdvisorCommandResponse(
    val replyAr: String,
    val actionType: AdvisorActionType,
    val actionParams: Map<String, String> = emptyMap(),
    val modelUsed: String = "",
    val userQuery: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed interface AdvisorCommandUiState {
    data object Idle : AdvisorCommandUiState
    data object Loading : AdvisorCommandUiState
    data class Streaming(val partialChars: Int) : AdvisorCommandUiState
    data class Success(
        val response: AdvisorCommandResponse,
        val actionStatusAr: String = ""
    ) : AdvisorCommandUiState
    data class Error(val messageAr: String) : AdvisorCommandUiState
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
    val vinCountry: String = "",
    val weatherUpcomingShiftAr: String? = null,
    val isObdConnected: Boolean = false,
    val urgentDocumentsSummaryAr: String = ""
)

class VehicleSmartAdvisorService(
    private val appContext: Context? = null
) {

    private fun ensureFirebaseReadyErrorAr(): String? {
        val ctx = appContext ?: return null
        return if (ensureFirebaseAppInitialized(ctx)) {
            null
        } else {
            FIREBASE_NOT_INITIALIZED_ERROR_AR
        }
    }

    private val adviceSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "titleAr" to Schema.string(description = "عنوان عربي واضح ومختصر للنصيحة الذكية"),
                "categoryId" to Schema.enumeration(
                    values = listOf("community_reports", "maintenance", "vehicle_care", "vehicle_specs_issues", "driving_weather"),
                    description = "تصنيف النصيحة"
                ),
                "shortBannerAr" to Schema.string(description = "ملخص عربي مختصر في سطر واحد أو سطرين مناسب لشعار مدته 5 ثوانٍ على شاشة السيارة"),
                "fullBodyAr" to Schema.string(description = "شرح تفصيلي عملي بالعربية يشمل السبب والخطوات العملية والمشاكل التي ينبغي تجنبها"),
                "actionHintAr" to Schema.string(description = "توصية سريعة أو موعد صيانة مقترح بالعربية"),
                "isWarning" to Schema.boolean(description = "true إذا كان هناك تنبيه حراري أو صيانة أو إطارات عاجلة"),
                "isCommunityReport" to Schema.boolean(description = "true إذا كانت المعلومة مبنية على ملاحظات متكررة لملاك السيارة على السوشال ميديا"),
                "verificationNoteAr" to Schema.string(description = "عندما يكون isCommunityReport=true يجب كتابة عبارة: ملاحظة متكررة من ملاك السيارة — أرجو التأكد والبحث للتأكيد")
            )
        )
    }

    private val periodicTipsBatchSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "items" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "titleAr" to Schema.string(description = "عنوان عربي واضح ومميز للنصيحة أو الملاحظة"),
                            "categoryId" to Schema.enumeration(
                                values = listOf("community_reports", "maintenance", "vehicle_care", "vehicle_specs_issues", "driving_weather"),
                                description = "تصنيف النصيحة؛ استخدم community_reports لملاحظات الملاك المتكررة من السوشال ميديا"
                            ),
                            "shortBannerAr" to Schema.string(description = "سطر أو سطران مختصران لشعار شاشة السيارة (5 ثوانٍ)"),
                            "fullBodyAr" to Schema.string(description = "شرح عملي ومفيد بالعربية؛ وإن كانت ملاحظة متكررة من الملاك يجب ختمها بعبارة: أرجو التأكد والبحث للتأكيد"),
                            "actionHintAr" to Schema.string(description = "خلاصة عملية قصيرة أو فحص مقترح"),
                            "isWarning" to Schema.boolean(description = "true للتنبيهات الوقائية المهمة أو الأعطال المتكررة الحساسة"),
                            "isCommunityReport" to Schema.boolean(description = "true إذا كانت هذه الملاحظة مجمّعة من تجارب وملاحظات متكررة لملاك نفس السيارة في السوشال ميديا"),
                            "verificationNoteAr" to Schema.string(description = "ملاحظة تحقق للمستخدم تتضمن عبارة (أرجو التأكد والبحث للتأكيد) لكل ملاحظة ملاك")
                        )
                    ),
                    description = "قائمة تحتوي على 5 نصائح عربية جديدة ومختلفة تماماً عن النصائح السابقة: تشمل 3 إلى 4 نصائح صيانة وعناية وقيادة + 1 إلى 2 ملاحظات متكررة من ملاك نفس الطراز"
                )
            )
        )
    }

    private val specsReportSchema by lazy {
        Schema.obj(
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
    }

    private val copilotCommandSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "replyAr" to Schema.string(
                    description = "رد عربي مختصر وودود باللهجة السعودية النجدية (أهل الرياض) موجّه لأبو سطام، من جملتين إلى 3 جمل واضحة مناسبة للنطق الصوتي أثناء القيادة، بدون أي كلمات مصرية أو شامية وبدون رموز ماركداون أو إيموجي"
                ),
                "actionType" to Schema.enumeration(
                    values = AdvisorActionType.allIds,
                    description = "الإجراء التلقائي المطلوب تنفيذه داخل أو خارج التطبيق، أو NONE إذا كان السؤال استفساراً فقط"
                ),
                "query" to Schema.string(
                    description = "عبارة البحث أو الوجهة المطلوبة عند اختيار NAVIGATE_MAPS (مثل: أقرب محطة بنزين، أقرب بنشر، الرياض) أو WEB_SEARCH",
                    nullable = true
                ),
                "contactName" to Schema.string(
                    description = "اسم جهة الاتصال المطلوبة عند اختيار CALL_CONTACT أو SEND_WHATSAPP",
                    nullable = true
                ),
                "phoneNumber" to Schema.string(
                    description = "رقم الهاتف إن ذكره المستخدم مباشرة عند CALL_CONTACT أو SEND_WHATSAPP",
                    nullable = true
                ),
                "messageText" to Schema.string(
                    description = "نص الرسالة الجاهزة بالعربية عند اختيار SEND_WHATSAPP",
                    nullable = true
                ),
                "athkarKind" to Schema.string(
                    description = "نوع الذكر عند PLAY_ATHKAR (مثل travel أو startup أو exit_home)",
                    nullable = true
                )
            ),
            optionalProperties = listOf("query", "contactName", "phoneNumber", "messageText", "athkarKind")
        )
    }

    private val sharedSystemInstruction by lazy {
        content {
            text(
                "أنت مهندس ومستشار سيارات خبير ومعتمد، متخصص في الصيانة الوقائية، المواصفات المصنعية الدقيقة، " +
                    "والأعطال الشائعة للسيارات خصوصاً في الأجواء الخليجية الحارة والصحراوية. " +
                    "قواعد الدقة والأسلوب الصارمة:\n" +
                    "1. اعتمد على المعرفة الموثقة المتطابقة من أكثر من مصدر (كتيب المالك، مواصفات المصنع والوكيل، ونشرات الصيانة التقنية).\n" +
                    "2. لا تختلق أرقاماً أو مواصفات غير مؤكدة أبداً؛ إذا اختلف ضغط الإطارات أو اللزوجة حسب الفئة أو مقاس الجنط فاذكر النطاق الرسمي المعتمد ونبّه للتحقق من ملصق باب السائق أو غطاء المحرك.\n" +
                    "3. خصّص إجابتك بدقة لهوية السيارة (الشركة، الموديل، سنة الصنع، المحرك، ورقم الشاصي إن وجد) وحالة العدادات والطقس المرسلة لك.\n" +
                    "4. التزم في الردود الحوارية والصوتية باللهجة السعودية البيضاء/النجدية (أهل الرياض) بأسلوب ودود ومحترم مع أبو سطام (مثل: أبشر، سمّ، تحت أمرك، بإذن الله، ما فيه، بيكون، شي ثاني، الجو رايق، تامر على شي ثاني؟، الله يحفظك، دربك خضر).\n" +
                    "5. ممنوع منعاً باتاً استخدام أي كلمات مصرية أو شامية أو مغاربية مثل: بيبقى، تاني، عايز، كده، إيه، أوي، هلق، شو، كتير، منيح، بدي.\n" +
                    "6. اكتب دائماً بنص عربي واضح، مختصر، ومناسب تماماً للقراءة الصوتية المباشرة بدون أي رموز ماركداون مثل النجمة أو الهاشتاق وبدون أي إيموجي."
            )
        }
    }

    private fun googleAi() = Firebase.ai(backend = GenerativeBackend.googleAI())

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
        googleAi().generativeModel(
            modelName = FAST_PRIMARY_MODEL_NAME,
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FLASH_FALLBACK_MODEL_NAME,
            generationConfig = buildGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val dtcExplainSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summaryAr" to Schema.string(description = "شرح عربي واضح ومبسط لمعنى كود العطل لهذا الطراز"),
                "likelyCausesAr" to Schema.string(description = "أبرز 3 أسباب محتملة لهذا الكود مرتبة من الأكثر شيوعاً"),
                "actionStepsAr" to Schema.string(description = "الخطوات العملية المقترحة للفحص والإصلاح قبل استبدال قطع غالية"),
                "safeToDriveAr" to Schema.string(description = "تقييم واضح لمدى أمان القيادة حالياً (آمن مؤقتاً / تجنب السرعة العالية / توقف فوراً)")
            )
        )
    }

    private fun buildDtcExplainGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dtcExplainSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySpecsModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FAST_PRIMARY_MODEL_NAME,
            generationConfig = buildSpecsGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackSpecsModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FLASH_FALLBACK_MODEL_NAME,
            generationConfig = buildSpecsGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private fun buildPeriodicTipsGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = periodicTipsBatchSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDtcModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FAST_PRIMARY_MODEL_NAME,
            generationConfig = buildDtcExplainGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackDtcModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FLASH_FALLBACK_MODEL_NAME,
            generationConfig = buildDtcExplainGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val primaryPeriodicTipsModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FAST_PRIMARY_MODEL_NAME,
            generationConfig = buildPeriodicTipsGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackPeriodicTipsModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FLASH_FALLBACK_MODEL_NAME,
            generationConfig = buildPeriodicTipsGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private fun buildCopilotCommandGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = copilotCommandSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryCopilotModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FAST_PRIMARY_MODEL_NAME,
            generationConfig = buildCopilotCommandGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackCopilotModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FLASH_FALLBACK_MODEL_NAME,
            generationConfig = buildCopilotCommandGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fastChatSystemInstruction by lazy {
        content {
            text(SAUDI_NAJDI_CHAT_SYSTEM_INSTRUCTION)
        }
    }

    /**
     * Ultra-low-latency plain-text Saudi-dialect voice chat & function-calling model.
     * Uses gemini-3.5-flash-lite with ThinkingLevel.MINIMAL (and gemini-3.8-flash with
     * ThinkingLevel.LOW fallback), maxOutputTokens = 300, and NO responseMimeType = "application/json"
     * for ~1-2s spoken streaming replies.
     */
    private val fastChatModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FAST_PRIMARY_MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = 300
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = fastChatSystemInstruction,
            tools = listOf(Tool.functionDeclarations(buildFastChatFunctionDeclarations()))
        )
    }

    private val fastChatFallbackModel: GenerativeModel by lazy {
        googleAi().generativeModel(
            modelName = FLASH_FALLBACK_MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = 320
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = fastChatSystemInstruction,
            tools = listOf(Tool.functionDeclarations(buildFastChatFunctionDeclarations()))
        )
    }

    private val fastChatHistoryLock = Any()
    private val fastChatHistory = ArrayDeque<Content>()

    fun clearFastChatHistory() {
        synchronized(fastChatHistoryLock) {
            fastChatHistory.clear()
        }
    }

    fun recordLocalTurnInFastChatHistory(userMessage: String, assistantReply: String) {
        val cleanUser = sanitizePromptField(userMessage, 240)
        val cleanReply = sanitizePromptField(assistantReply, 320)
        if (cleanUser.isBlank() || cleanReply.isBlank()) return
        synchronized(fastChatHistoryLock) {
            fastChatHistory.addLast(content("user") { text(cleanUser) })
            fastChatHistory.addLast(content("model") { text(cleanReply) })
            while (fastChatHistory.size > MAX_FAST_CHAT_HISTORY_MESSAGES) {
                // Pop completed user+model pairs so history always starts with a user turn
                fastChatHistory.removeFirst()
                if (fastChatHistory.firstOrNull()?.role == "model") {
                    fastChatHistory.removeFirst()
                }
            }
        }
    }

    /**
     * Streams a fast Saudi-dialect conversational reply (preserving the last 10 messages)
     * and executes Firebase AI FunctionDeclarations immediately when triggered.
     */
    suspend fun sendFastChatMessage(
        userMessage: String,
        vehicleLiveContext: String,
        onStreamChunk: (String) -> Unit,
        onFunctionCall: suspend (AdvisorActionType, Map<String, String>) -> FastChatToolExecutionResult? = { _, _ -> null }
    ): FastChatResult = withContext(Dispatchers.IO) {
        val cleanUser = sanitizePromptField(userMessage, 260)
        if (cleanUser.isBlank()) {
            return@withContext FastChatResult(
                fullReplyAr = "",
                errorMessageAr = "تكلم أو اكتب سؤالك للمساعد."
            )
        }
        ensureFirebaseReadyErrorAr()?.let { initErr ->
            return@withContext FastChatResult(fullReplyAr = "", errorMessageAr = initErr)
        }

        val safeContext = sanitizePromptField(vehicleLiveContext, 420)
        val promptForTurn = if (safeContext.isNotBlank()) {
            "[بيانات السيارة الحية الآن: $safeContext]\nالسائق: $cleanUser"
        } else {
            cleanUser
        }

        val historySnapshot: List<Content> = synchronized(fastChatHistoryLock) {
            fastChatHistory.toList()
        }

        val candidates = listOf(
            Triple(fastChatModel, FAST_PRIMARY_MODEL_NAME, FAST_CHAT_TIMEOUT_MS),
            Triple(fastChatFallbackModel, FLASH_FALLBACK_MODEL_NAME, FAST_CHAT_FALLBACK_TIMEOUT_MS)
        )

        var lastError: Exception? = null
        var lastModelName = FAST_PRIMARY_MODEL_NAME
        for ((attemptIdx, triple) in candidates.withIndex()) {
            val (model, modelLabel, timeoutMs) = triple
            lastModelName = modelLabel
            try {
                val chat = model.startChat(history = historySnapshot)
                val accumulated = StringBuilder()
                val collectedFunctionCalls = mutableListOf<FunctionCallPart>()

                withTimeout(timeoutMs) {
                    chat.sendMessageStream(promptForTurn).collect { chunk ->
                        currentCoroutineContext().ensureActive()
                        val delta = chunk.text.orEmpty()
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            onStreamChunk(delta)
                        }
                        if (chunk.functionCalls.isNotEmpty()) {
                            collectedFunctionCalls.addAll(chunk.functionCalls)
                        }
                    }
                }

                var executedType = AdvisorActionType.NONE
                var executedParams: Map<String, String> = emptyMap()
                var actionStatusAr = ""

                val firstCall = collectedFunctionCalls.firstOrNull()
                if (firstCall != null) {
                    val (mappedType, mappedParams) = mapFunctionCallToAdvisorAction(
                        name = firstCall.name,
                        args = firstCall.args
                    )
                    if (mappedType != AdvisorActionType.NONE) {
                        executedType = mappedType
                        executedParams = mappedParams
                        val toolResult = onFunctionCall(mappedType, mappedParams)
                        if (toolResult != null) {
                            actionStatusAr = toolResult.actionStatusAr
                            if (accumulated.isBlank() && toolResult.replyAr.isNotBlank()) {
                                accumulated.append(toolResult.replyAr)
                                onStreamChunk(toolResult.replyAr)
                            }
                        }
                    }
                }

                val finalReply = accumulated.toString().trim()
                if (finalReply.isBlank()) {
                    if (attemptIdx == 0) {
                        Log.w(TAG, "$modelLabel returned blank reply; failing over to $FLASH_FALLBACK_MODEL_NAME")
                        continue
                    }
                    return@withContext FastChatResult(
                        fullReplyAr = "",
                        executedActionType = executedType,
                        executedActionParams = executedParams,
                        actionStatusAr = actionStatusAr,
                        modelUsed = modelLabel,
                        errorMessageAr = "ما وصلني رد واضح، جرب تقولها مرة ثانية."
                    )
                }

                recordLocalTurnInFastChatHistory(cleanUser, finalReply)

                return@withContext FastChatResult(
                    fullReplyAr = finalReply,
                    executedActionType = executedType,
                    executedActionParams = executedParams,
                    actionStatusAr = actionStatusAr,
                    modelUsed = modelLabel
                )
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(TAG, "$modelLabel timed out after ${timeoutMs}ms on attempt ${attemptIdx + 1}")
                if (attemptIdx == 0) delay(RETRY_BACKOFF_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(
                    TAG,
                    "$modelLabel attempt ${attemptIdx + 1} failed (${LogSanitizer.safeThrowableSummary(e.cause ?: e)})"
                )
                if (attemptIdx == 0 && isTransientAiFailure(e)) {
                    delay(RETRY_BACKOFF_MS)
                } else {
                    break
                }
            }
        }

        val err = lastError
        FastChatResult(
            fullReplyAr = "",
            modelUsed = lastModelName,
            errorMessageAr = if (err is TimeoutCancellationException) {
                "تأخر الرد شوي بسبب الشبكة، جرب مرة ثانية."
            } else if (err != null) {
                formatAiFailureMessageAr(err)
            } else {
                "تعذر الاتصال بالمساعد حالياً."
            }
        )
    }

    private suspend fun runWithFallbackModels(
        primary: GenerativeModel,
        primaryLabel: String,
        fallback: GenerativeModel,
        fallbackLabel: String,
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val shouldRetryUnary = (e is UnknownException && isTransientAiFailure(e)) ||
                    e is EOFException ||
                    isStreamDecodingCause(e) ||
                    (e.cause != null && (e.cause is EOFException || isStreamDecodingCause(e.cause!!)))
                if (!shouldRetryUnary) throw e
                Log.w(
                    TAG,
                    "$label stream interrupted (${LogSanitizer.safeThrowableSummary(e.cause ?: e)}); retrying unary generateContent"
                )
                model.generateContent(prompt).text.orEmpty()
            }
        }

        // Attempt 1: Primary fast model
        try {
            val result = withTimeout(PRIMARY_TIMEOUT_MS) {
                collectWithUnaryFallback(primary, "Primary($primaryLabel)")
            }
            if (result.isNotBlank()) {
                return result to primaryLabel
            }
            Log.w(TAG, "Primary($primaryLabel) returned blank; failing over to $fallbackLabel")
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary($primaryLabel) timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $fallbackLabel")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(
                TAG,
                "Primary($primaryLabel) hit transient failure (${LogSanitizer.safeThrowableSummary(e)}); backing off before $fallbackLabel"
            )
            delay(RETRY_BACKOFF_MS)
        }

        // Attempt 2: Fast fallback model
        val fallbackResult = withTimeout(FALLBACK_TIMEOUT_MS) {
            collectWithUnaryFallback(fallback, "Fallback($fallbackLabel)")
        }
        return fallbackResult to fallbackLabel
    }

    suspend fun generateVehicleAdvice(
        ctx: VehicleAdvicePromptContext,
        onStreamingChunk: (String) -> Unit
    ): AiAdviceUiState = withContext(Dispatchers.IO) {
        ensureFirebaseReadyErrorAr()?.let { return@withContext AiAdviceUiState.Error(it) }
        val prompt = buildStructuredPrompt(ctx)
        try {
            val (rawJson, modelUsed) = runWithFallbackModels(
                primary = primaryModel,
                primaryLabel = FAST_PRIMARY_MODEL_NAME,
                fallback = fallbackModel,
                fallbackLabel = FLASH_FALLBACK_MODEL_NAME,
                prompt = prompt,
                onStreamText = onStreamingChunk
            )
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
        ensureFirebaseReadyErrorAr()?.let { return@withContext VehicleSpecsUiState.Error(it) }
        val prompt = buildSpecsReportPrompt(ctx)
        try {
            val (rawJson, modelUsed) = runWithFallbackModels(
                primary = primarySpecsModel,
                primaryLabel = FAST_PRIMARY_MODEL_NAME,
                fallback = fallbackSpecsModel,
                fallbackLabel = FLASH_FALLBACK_MODEL_NAME,
                prompt = prompt
            ) {}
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
        ensureFirebaseReadyErrorAr()?.let { return@withContext ObdDtcAiExplainUiState.Error(it) }
        val prompt = buildDtcExplainPrompt(code, offlineEntry, ctx)
        try {
            val (rawJson, modelUsed) = runWithFallbackModels(
                primary = primaryDtcModel,
                primaryLabel = FAST_PRIMARY_MODEL_NAME,
                fallback = fallbackDtcModel,
                fallbackLabel = FLASH_FALLBACK_MODEL_NAME,
                prompt = prompt
            ) {}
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

    suspend fun generatePeriodicTipsAndCommunityAlerts(
        ctx: VehicleAdvicePromptContext,
        previousTitles: List<String> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
        isBackgroundAutoRefresh: Boolean = false
    ): PeriodicTipsUiState = withContext(Dispatchers.IO) {
        ensureFirebaseReadyErrorAr()?.let { return@withContext PeriodicTipsUiState.Error(it) }
        val prompt = buildPeriodicTipsBatchPrompt(ctx, previousTitles, nowMillis)
        try {
            val (rawJson, modelUsed) = runWithFallbackModels(
                primary = primaryPeriodicTipsModel,
                primaryLabel = FAST_PRIMARY_MODEL_NAME,
                fallback = fallbackPeriodicTipsModel,
                fallbackLabel = FLASH_FALLBACK_MODEL_NAME,
                prompt = prompt
            ) {}
            if (rawJson.isBlank()) {
                PeriodicTipsUiState.Error("أعاد الذكاء الاصطناعي استجابة فارغة لتحديث النصائح. حاول مجدداً.")
            } else {
                val items = parseStructuredPeriodicTipsJson(rawJson, modelUsed, nowMillis)
                if (items.size < SmartVehicleLibrary.PERIODIC_TIPS_MIN_COUNT) {
                    PeriodicTipsUiState.Error("عدد النصائح المستلمة أقل من المطلوب (${items.size}). أعد المحاولة لتحديث القائمة.")
                } else {
                    PeriodicTipsUiState.Success(
                        items = items,
                        refreshedAtMillis = nowMillis,
                        modelUsed = modelUsed
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            if (isBackgroundAutoRefresh) {
                Log.w(TAG, "Gemini periodic background tips refresh timed out; will retry later")
            } else {
                Log.e(TAG, "Gemini periodic tips batch timed out")
            }
            PeriodicTipsUiState.Error("انتهت مهلة تحديث النصائح الدورية وملاحظات الملاك. تحقق من الإنترنت وأعد المحاولة.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val summary = LogSanitizer.safeThrowableSummary(e.cause ?: e)
            if (isBackgroundAutoRefresh && isTransientAiFailure(e)) {
                Log.w(TAG, "Gemini periodic background tips temporarily unavailable ($summary); will retry automatically")
            } else {
                Log.e(TAG, "Gemini periodic tips batch failed ($summary)")
            }
            PeriodicTipsUiState.Error(formatAiFailureMessageAr(e))
        }
    }

    /**
     * Executes a Hands-Free Co-Pilot voice or text command using Gemini Structured JSON so the
     * assistant replies as an expert car owner AND returns an executable in-app or external action.
     */
    suspend fun executeCopilotCommand(
        userUtterance: String,
        ctx: VehicleAdvicePromptContext,
        onStreamingChars: (Int) -> Unit = {}
    ): AdvisorCommandUiState = withContext(Dispatchers.IO) {
        val cleanQuery = sanitizePromptField(userUtterance, 240)
        if (cleanQuery.isBlank()) {
            return@withContext AdvisorCommandUiState.Error("اكتب سؤالك أو اضغط الميكروفون وتحدث مع مستشار السيارة.")
        }
        ensureFirebaseReadyErrorAr()?.let { return@withContext AdvisorCommandUiState.Error(it) }
        val prompt = buildCopilotCommandPrompt(cleanQuery, ctx)
        try {
            val (rawJson, modelUsed) = runWithFallbackModels(
                primary = primaryCopilotModel,
                primaryLabel = FAST_PRIMARY_MODEL_NAME,
                fallback = fallbackCopilotModel,
                fallbackLabel = FLASH_FALLBACK_MODEL_NAME,
                prompt = prompt,
                onStreamText = { accumulated -> onStreamingChars(accumulated.length) }
            )
            if (rawJson.isBlank()) {
                AdvisorCommandUiState.Error("أعاد المساعد استجابة فارغة. حاول مرة أخرى.")
            } else {
                val parsed = parseStructuredCommandJson(
                    rawJson = rawJson,
                    modelUsed = modelUsed,
                    userQuery = cleanQuery
                )
                AdvisorCommandUiState.Success(response = parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini co-pilot command timed out")
            AdvisorCommandUiState.Error("انتهت مهلة الاتصال بالمساعد الذكي. تأكد من الإنترنت وأعد المحاولة.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Gemini co-pilot command failed (${LogSanitizer.safeThrowableSummary(e.cause ?: e)})"
            )
            AdvisorCommandUiState.Error(formatAiFailureMessageAr(e))
        }
    }

    internal fun buildCopilotCommandPrompt(
        userUtterance: String,
        ctx: VehicleAdvicePromptContext
    ): String {
        val safeVehicleName = sanitizePromptField(ctx.vehicleDisplayName, 48).ifBlank { "سيارتك" }
        val safeWeatherCond = sanitizePromptField(ctx.weatherConditionAr.orEmpty(), 40).ifBlank { "غير متاح" }
        val safeUpcomingWeather = sanitizePromptField(ctx.weatherUpcomingShiftAr.orEmpty(), 90)
        val safeMaint = sanitizePromptField(ctx.topDueMaintenanceSummaryAr, 120).ifBlank { "الصيانات منتظمة" }
        val safeDocs = sanitizePromptField(ctx.urgentDocumentsSummaryAr, 120)
        val safeOdo = if (ctx.odometerKm.isFinite()) ctx.odometerKm.toLong().coerceAtLeast(0L) else 0L
        val safeVolts = if (ctx.batteryVolts.isFinite()) String.format(java.util.Locale.US, "%.1f", ctx.batteryVolts) else "14.0"

        return buildString {
            appendLine("أنت «مساعد ومستشار قيادة سعودي» لسيارة أبو سطام، ترد باللهجة السعودية البيضاء/النجدية (أهل الرياض) بأسلوب ودود ومختصر (جملتين إلى 3 جمل واضحة) مناسب للنطق الصوتي أثناء القيادة.")
            appendLine("التزم بمفردات سعودية أصيلة مثل (أبشر، سمّ، تحت أمرك، بإذن الله، ما فيه، بيكون، شي ثاني، الجو رايق، تامر على شي ثاني؟، الله يحفظك، دربك خضر)، وممنوع تماماً أي كلمات مصرية أو شامية أو مغاربية (مثل: بيبقى، تاني، عايز، كده، إيه، أوي، هلق، شو، كتير، منيح، بدي).")
            appendLine("بيانات السيارة الحية الآن:")
            appendLine("- السيارة: $safeVehicleName | الممشى: $safeOdo كم | السرعة: ${ctx.speedKmh} كم/س")
            appendLine("- حالة OBD2: ${if (ctx.isObdConnected) "متصل" else "غير متصل"} | حرارة المكينة: ${ctx.engineTempC}°C | حرارة القير: ${ctx.gearboxTempC}°C")
            appendLine("- أقل ضغط كفرات: ${ctx.minTirePsi} PSI | جهد البطارية: ${safeVolts}V")
            appendLine("- الطقس الآن: $safeWeatherCond (${ctx.weatherTempC?.toString() ?: "—"}°C، رياح ${ctx.weatherWindKmh?.toString() ?: "—"} كم/س)")
            if (safeUpcomingWeather.isNotBlank()) {
                appendLine("- توقعات الـ 6 ساعات القادمة: $safeUpcomingWeather")
            }
            appendLine("- أبرز حالة صيانة: $safeMaint")
            if (safeDocs.isNotBlank()) {
                appendLine("- تنبيه وثائق: $safeDocs")
            }
            appendLine()
            appendLine("طلب/سؤال السائق الآن: \"$userUtterance\"")
            appendLine()
            appendLine("قواعد اختيار actionType بدقة:")
            appendLine("- OPEN_OFFROAD: لتشغيل وضع البر / التطعيس / الدبل.")
            appendLine("- CLOSE_OFFROAD: لإغلاق وضع البر والعودة للواجهة الرئيسية.")
            appendLine("- TOGGLE_MINI_MAP: لإظهار أو إخفاء الخريطة المصغرة.")
            appendLine("- RUN_OBD_SCAN: لفحص أعطال OBD2 أو قراءة أكواد الكمبيوتر.")
            appendLine("- PLAY_ATHKAR: لتشغيل أذكار القيادة أو دعاء السفر/الركوب.")
            appendLine("- PLAY_QURAN: لتشغيل إذاعة القرآن الكريم.")
            appendLine("- TOGGLE_DAY_NIGHT: لتبديل الوضع النهاري/الليلي التلقائي.")
            appendLine("- OPEN_MAINTENANCE: لفتح سجل الصيانة وتذكير الزيوت والوثائق.")
            appendLine("- OPEN_CUSTOMIZATION: لفتح الإعدادات أو الثيمات أو التخصيص.")
            appendLine("- NAVIGATE_MAPS: للملاحة لوجهة أو البحث عن أقرب محطة/بنشر/ورشة/مطعم/استراحة (ضع الوجهة في query).")
            appendLine("- CALL_CONTACT: للاتصال بشخص أو رقم (ضع الاسم في contactName والرقم إن وُجد في phoneNumber).")
            appendLine("- SEND_WHATSAPP: لإرسال رسالة واتساب (ضع contactName أو phoneNumber ونص الرسالة الجاهز في messageText).")
            appendLine("- WEB_SEARCH: للأسئلة العامة أو البحث؛ أجب مباشرة في replyAr بإجابة مفيدة ومختصرة وضع عبارة البحث في query.")
            appendLine("- NONE: لتقارير حالة السيارة أو توقعات الطقس أو الأسئلة الفنية التي لا تتطلب فتح شاشة خارجية.")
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

    internal fun buildPeriodicTipsBatchPrompt(
        ctx: VehicleAdvicePromptContext,
        previousTitles: List<String>,
        nowMillis: Long
    ): String {
        val safeVehicleName = sanitizePromptField(ctx.vehicleDisplayName, 48).ifBlank { "السيارة" }
        val safeModelId = sanitizePromptField(ctx.vehicleModelId, 32)
        val safeVin = sanitizePromptField(ctx.vehicleVin, 17)
        val safeVinMake = sanitizePromptField(ctx.vinMake, 40)
        val safeVinModel = sanitizePromptField(ctx.vinModel, 40)
        val safeVinYear = sanitizePromptField(ctx.vinYear, 8)
        val safeVinEngine = sanitizePromptField(ctx.vinEngine, 56)
        val safeOdo = if (ctx.odometerKm.isFinite()) ctx.odometerKm.toLong().coerceAtLeast(0L) else 0L
        val safeWeatherCond = sanitizePromptField(ctx.weatherConditionAr.orEmpty(), 40).ifBlank { "غير متاح" }
        val safeMaint = sanitizePromptField(ctx.topDueMaintenanceSummaryAr, 120).ifBlank { "جميع الصيانات منتظمة" }
        val cycleIndex = (nowMillis / SmartVehicleLibrary.PERIODIC_TIPS_REFRESH_INTERVAL_MS).coerceAtLeast(1L)
        val cleanedPrev = previousTitles
            .map { sanitizePromptField(it, 80) }
            .filter { it.isNotBlank() }
            .take(24)

        return buildString {
            appendLine("أنت تعدّ دفعة «التحديث التلقائي كل 3 أيام» لقسم المكتبة الذكية والصيانة (الدورة رقم #$cycleIndex).")
            appendLine("المطلوب توليد 5 نصائح عربية جديدة ومختلفة تماماً ومخصّصة للسيارة التالية (النصائح القديمة ستبقى محفوظة في المكتبة، لذا قدّم 5 أفكار جديدة كلياً):")
            appendLine("- السيارة: $safeVehicleName ($safeModelId)")
            if (safeVin.isNotBlank()) appendLine("- رقم الشاصي (VIN): $safeVin")
            val vinIdentity = listOf(safeVinMake, safeVinModel, safeVinYear, safeVinEngine).filter { it.isNotBlank() }
            if (vinIdentity.isNotEmpty()) appendLine("- هوية السيارة الدقيقة: ${vinIdentity.joinToString(" | ")}")
            appendLine("- العداد الحالي: $safeOdo كم | حالة الطقس: $safeWeatherCond (${ctx.weatherTempC?.toString() ?: "—"}°C)")
            appendLine("- حرارة المحرك: ${ctx.engineTempC}°C | حرارة القير: ${ctx.gearboxTempC}°C | أقل ضغط إطارات: ${ctx.minTirePsi} PSI")
            appendLine("- حالة الصيانة الأعلى استهلاكاً: $safeMaint")
            appendLine()
            appendLine("توزيع الـ 5 نصائح الجديدة المطلوبة:")
            appendLine("أولاً (3 إلى 4 نصائح): نصائح عامة وصيانة وقائية وعناية بالسيارة وقيادة آمنة متجددة ومختلفة، ومناسبة للممشى الحالي والأجواء الخليجية.")
            appendLine("ثانياً (1 إلى 2 ملاحظة متكررة من ملاك السيارة في السوشال ميديا والمنتديات وقروبات الملاك):")
            appendLine("  - اجمع أشهر المشاكل أو نقاط الضعف الميكانيكية/البلاستيكية/الحساسات التي أجمع وتكرر حديث ملاك هذا الطراز وسنة الصنع عنها على السوشال ميديا وتحتاج فحصاً أو استبدالاً وقائياً ضمن الصيانة.")
            appendLine("  - لا تختلق عيوباً غير معروفة؛ اقتصر على الملاحظات المتكررة المعروفة فعلاً بين ملاك هذا الطراز أو فئة محركه.")
            appendLine("  - لكل ملاحظة ملاك: اجعل categoryId = \"community_reports\" و isCommunityReport = true، واكتب بوضوح داخل fullBodyAr و verificationNoteAr العبارة الإلزامية التالية نصاً: «أرجو التأكد والبحث للتأكيد».")
            if (cleanedPrev.isNotEmpty()) {
                appendLine()
                appendLine("ممنوع تكرار هذه العناوين المحفوظة مسبقاً في أرشيف المكتبة — قدّم 5 زوايا وعناوين جديدة تماماً:")
                cleanedPrev.forEach { appendLine("- $it") }
            }
        }
    }

    companion object {
        internal const val FIREBASE_NOT_INITIALIZED_ERROR_AR =
            "تعذر تهيئة خدمة الذكاء الاصطناعي في هذه النسخة من التطبيق بسبب نقص إعدادات Firebase (google-services.json) أثناء البناء. أعد البناء من AI Studio أو أضف سر GOOGLE_SERVICES_JSON_BASE64 في GitHub."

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
            val rawCategory = SmartAdviceCategory.fromId(catId)
            val isCommunity = json.optBoolean("isCommunityReport", false) ||
                rawCategory == SmartAdviceCategory.COMMUNITY_REPORTS
            val rawVerification = json.optString("verificationNoteAr", "").trim().take(240)

            require(title.isNotEmpty() && shortBanner.isNotEmpty() && fullBody.isNotEmpty()) {
                "Empty required fields in Gemini advice payload"
            }

            return SmartAdviceItem(
                id = "ai_${System.currentTimeMillis()}",
                category = if (rawCategory == SmartAdviceCategory.ALL) SmartAdviceCategory.VEHICLE_CARE else rawCategory,
                titleAr = title,
                shortBannerAr = if (isCommunity) SmartVehicleLibrary.ensureShortBannerContainsVerificationHint(shortBanner) else shortBanner,
                fullBodyAr = if (isCommunity) SmartVehicleLibrary.ensureBodyContainsVerificationPhrase(fullBody) else fullBody,
                actionHintAr = actionHint.ifBlank {
                    if (isCommunity) SmartVehicleLibrary.REQUIRED_VERIFICATION_PHRASE_AR else "موصى به عبر المستشار الذكي"
                },
                isWarning = isWarning,
                isAiGenerated = true,
                modelTag = modelUsed,
                isCommunityReport = isCommunity,
                verificationNoteAr = if (isCommunity) SmartVehicleLibrary.ensureCommunityVerificationDisclaimer(rawVerification) else rawVerification,
                generatedAtMillis = System.currentTimeMillis()
            )
        }

        internal fun parseStructuredPeriodicTipsJson(
            rawJson: String,
            modelUsed: String,
            nowMillis: Long
        ): List<SmartAdviceItem> {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("items")
                ?: throw IllegalArgumentException("Missing items array in Gemini periodic tips payload")
            val seenTitles = HashSet<String>()
            return buildList {
                val limit = arr.length().coerceAtMost(10)
                for (i in 0 until limit) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("titleAr", "").trim().take(130)
                    val shortBanner = obj.optString("shortBannerAr", "").trim().take(220)
                    val fullBody = obj.optString("fullBodyAr", "").trim().take(2200)
                    if (title.isEmpty() || shortBanner.isEmpty() || fullBody.isEmpty()) continue
                    if (!seenTitles.add(title.lowercase())) continue

                    val rawCategory = SmartAdviceCategory.fromId(obj.optString("categoryId", "vehicle_care").trim())
                    val isCommunity = obj.optBoolean("isCommunityReport", false) ||
                        rawCategory == SmartAdviceCategory.COMMUNITY_REPORTS
                    val actionHint = obj.optString("actionHintAr", "").trim().take(150)
                    val verification = obj.optString("verificationNoteAr", "").trim().take(240)

                    add(
                        SmartAdviceItem(
                            id = "ai_periodic_${nowMillis}_$i",
                            category = if (rawCategory == SmartAdviceCategory.ALL) SmartAdviceCategory.VEHICLE_CARE else rawCategory,
                            titleAr = title,
                            shortBannerAr = if (isCommunity) {
                                SmartVehicleLibrary.ensureShortBannerContainsVerificationHint(shortBanner)
                            } else {
                                shortBanner
                            },
                            fullBodyAr = if (isCommunity) {
                                SmartVehicleLibrary.ensureBodyContainsVerificationPhrase(fullBody)
                            } else {
                                fullBody
                            },
                            actionHintAr = actionHint.ifBlank {
                                if (isCommunity) SmartVehicleLibrary.REQUIRED_VERIFICATION_PHRASE_AR else "نصيحة دورية محدّثة"
                            },
                            isWarning = obj.optBoolean("isWarning", false),
                            isAiGenerated = true,
                            modelTag = modelUsed,
                            isCommunityReport = isCommunity,
                            verificationNoteAr = if (isCommunity) {
                                SmartVehicleLibrary.ensureCommunityVerificationDisclaimer(verification)
                            } else {
                                verification
                            },
                            generatedAtMillis = nowMillis
                        )
                    )
                }
            }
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

        internal fun parseStructuredCommandJson(
            rawJson: String,
            modelUsed: String,
            userQuery: String
        ): AdvisorCommandResponse {
            val json = JSONObject(rawJson)
            val replyAr = json.optString("replyAr", "").trim().take(1200)
            require(replyAr.isNotEmpty()) { "Empty replyAr in Gemini co-pilot payload" }

            val actionType = AdvisorActionType.fromId(json.optString("actionType", "NONE"))
            val params = LinkedHashMap<String, String>()
            fun putIfPresent(key: String, maxLen: Int) {
                if (json.has(key) && !json.isNull(key)) {
                    val v = json.optString(key, "").trim().take(maxLen)
                    if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) {
                        params[key] = v
                    }
                }
            }
            putIfPresent("query", 160)
            putIfPresent("contactName", 80)
            putIfPresent("phoneNumber", 32)
            putIfPresent("messageText", 400)
            putIfPresent("athkarKind", 32)

            return AdvisorCommandResponse(
                replyAr = replyAr,
                actionType = actionType,
                actionParams = params,
                modelUsed = modelUsed,
                userQuery = userQuery,
                timestampMillis = System.currentTimeMillis()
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

        private fun buildShortDiagnosticTag(e: Throwable, causes: List<Throwable>): String {
            val mode = currentAppCheckModeLabel()
            val primaryCause = causes.lastOrNull() ?: e
            val typeName = primaryCause.javaClass.simpleName.ifBlank { e.javaClass.simpleName }.take(28)
            val detail = causes.asReversed()
                .mapNotNull { it.message?.trim() }
                .firstOrNull {
                    it.isNotBlank() && !it.equals("Something unexpected happened.", ignoreCase = true)
                }
                ?.let { LogSanitizer.redactSensitiveData(it, maxLength = 72) }
                .orEmpty()
            return if (detail.isNotBlank()) {
                "$mode | $typeName: $detail"
            } else {
                "$mode | $typeName"
            }
        }

        internal fun formatAiFailureMessageAr(e: Throwable): String {
            val causes = generateSequence<Throwable>(e) { it.cause }.take(6).toList()
            val combinedMessages = causes.joinToString(" | ") { it.message.orEmpty() }.lowercase()
            val diagTag = buildShortDiagnosticTag(e, causes)

            if (combinedMessages.contains("default firebaseapp is not initialized") ||
                combinedMessages.contains("firebaseapp.initializeapp")
            ) {
                return FIREBASE_NOT_INITIALIZED_ERROR_AR
            }
            if (combinedMessages.contains("app check") ||
                combinedMessages.contains("appcheck") ||
                combinedMessages.contains("recaptcha") ||
                combinedMessages.contains("attestation") ||
                combinedMessages.contains("permission_denied") ||
                combinedMessages.contains("forbidden") ||
                Regex("\\b403\\b").containsMatchIn(combinedMessages)
            ) {
                return "تعذر التحقق الأمني (App Check) لخدمة الذكاء الاصطناعي ($diagTag)."
            }
            if (Regex("\\b429\\b").containsMatchIn(combinedMessages) ||
                combinedMessages.contains("quota") ||
                combinedMessages.contains("resource exhausted") ||
                combinedMessages.contains("too many requests")
            ) {
                return "تم بلوغ حد الطلبات المؤقت للذكاء الاصطناعي. حاول بعد قليل."
            }
            if (Regex("\\b(?:503|504)\\b").containsMatchIn(combinedMessages) ||
                combinedMessages.contains("overloaded") ||
                combinedMessages.contains("unavailable") ||
                combinedMessages.contains("high demand") ||
                combinedMessages.contains("deadline exceeded")
            ) {
                return "خادم الذكاء الاصطناعي عليه ضغط مؤقت حالياً — يرجى المحاولة مجدداً بعد لحظات."
            }
            if (causes.any { it is SSLException } ||
                combinedMessages.contains("ssl") ||
                combinedMessages.contains("certificate") ||
                combinedMessages.contains("certpath")
            ) {
                return "تعذر تأمين الاتصال بالذكاء الاصطناعي (SSL) — تأكد من ضبط التاريخ والوقت الصحيحين في شاشة السيارة ثم أعد المحاولة ($diagTag)."
            }
            if (causes.any { it is UnknownHostException }) {
                return "تعذر الوصول لخادم الذكاء الاصطناعي (DNS) — تحقق من اتصال الإنترنت في الشاشة وأعد المحاولة."
            }
            if (causes.any {
                    it is ConnectException ||
                        it is SocketTimeoutException ||
                        it is IOException ||
                        isStreamDecodingCause(it)
                }
            ) {
                return "تعذر الاتصال بخدمة الذكاء الاصطناعي مؤقتاً — تحقق من استقرار الإنترنت وأعد المحاولة ($diagTag)."
            }
            if (e is UnknownException) {
                return "حدث انقطاع غير متوقع أثناء الاتصال بخادم الذكاء الاصطناعي ($diagTag). حاول مجدداً."
            }
            val safeLocalized = LogSanitizer.redactSensitiveData(e.localizedMessage, maxLength = 140)
            return if (safeLocalized.isNotBlank()) {
                "تعذر توليد النصيحة الذكية: $safeLocalized"
            } else {
                "تعذر الاتصال بخدمة الذكاء الاصطناعي ($diagTag)."
            }
        }
    }
}
