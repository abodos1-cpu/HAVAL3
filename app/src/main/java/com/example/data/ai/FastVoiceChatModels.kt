package com.example.data.ai

import com.example.data.advisor.AdvisorActionType
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.Locale

data class FastChatMessage(
    val id: String,
    val isUser: Boolean,
    val textAr: String,
    val actionBadgeAr: String = "",
    val isStreaming: Boolean = false,
    val isLocalFastPath: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class FastChatToolExecutionResult(
    val replyAr: String,
    val actionStatusAr: String = ""
)

data class FastChatResult(
    val fullReplyAr: String,
    val executedActionType: AdvisorActionType = AdvisorActionType.NONE,
    val executedActionParams: Map<String, String> = emptyMap(),
    val actionStatusAr: String = "",
    val modelUsed: String = "",
    val errorMessageAr: String? = null
)

/**
 * Incremental sentence boundary splitter for ultra-low-latency streaming TTS.
 * Emits the first speakable Arabic sentence as soon as a punctuation delimiter
 * (`.`, `،`, `؟`, `!`, or newline) arrives, without waiting for the entire LLM response.
 */
class SentenceStreamSplitter(
    private val minCharsForCommaFirstSentence: Int = 6,
    private val minCharsForCommaLater: Int = 18,
    private val minCharsForHardBreak: Int = 4
) {
    private val buffer = StringBuilder()
    private var emittedCount = 0

    fun appendChunk(chunk: String): List<String> {
        if (chunk.isEmpty()) return emptyList()
        val ready = mutableListOf<String>()
        for (ch in chunk) {
            buffer.append(ch)
            val isHardBreak = ch == '.' || ch == '؟' || ch == '?' || ch == '!' || ch == '\n'
            val isCommaBreak = ch == '،' || ch == ','
            if (isHardBreak || isCommaBreak) {
                val candidate = cleanForSpeech(buffer.toString())
                val minLen = when {
                    isHardBreak -> minCharsForHardBreak
                    emittedCount == 0 -> minCharsForCommaFirstSentence
                    else -> minCharsForCommaLater
                }
                if (candidate.length >= minLen) {
                    ready += candidate
                    buffer.clear()
                    emittedCount++
                }
            }
        }
        return ready
    }

    fun flush(): String? {
        val remaining = cleanForSpeech(buffer.toString())
        buffer.clear()
        return remaining.takeIf { it.isNotEmpty() }
    }

    companion object {
        internal fun cleanForSpeech(raw: String): String {
            return raw
                .replace("**", "")
                .replace("__", "")
                .replace("`", "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}

/**
 * Firebase AI Function Declarations wired to `fastChatModel` so natural Saudi-dialect requests
 * invoke real cockpit screens, Quran radio controls, themes, telemetry readouts, and navigation.
 */
internal fun buildFastChatFunctionDeclarations(): List<FunctionDeclaration> = listOf(
    FunctionDeclaration(
        name = "open_screen",
        description = "فتح شاشة داخل تطبيق هافال H9 مثل الخرائط أو الصيانة أو القرآن أو وضع البر الأوف-رود أو التخصيص أو الرئيسية.",
        parameters = mapOf(
            "screen" to Schema.enumeration(
                values = listOf("maps", "maintenance", "quran", "offroad", "customize", "home"),
                description = "اسم الشاشة المطلوب فتحها"
            ),
            "destination" to Schema.string(
                description = "وجهة اختيارية عند فتح الخرائط (مثل أقرب محطة بنزين أو الرياض)",
                nullable = true
            )
        ),
        optionalParameters = listOf("destination")
    ),
    FunctionDeclaration(
        name = "close_offroad",
        description = "إغلاق وضع البر / الأوف-رود والعودة للواجهة الرئيسية.",
        parameters = emptyMap()
    ),
    FunctionDeclaration(
        name = "control_quran_radio",
        description = "تشغيل أو إيقاف إذاعة القرآن الكريم المباشرة داخل السيارة.",
        parameters = mapOf(
            "action" to Schema.enumeration(
                values = listOf("play", "stop"),
                description = "play للتشغيل أو stop للإيقاف"
            )
        )
    ),
    FunctionDeclaration(
        name = "change_theme",
        description = "تغيير خلفية وثيم شاشة السيارة بين الرياض أو الصحراء أو العلا أو الثيم الليلي.",
        parameters = mapOf(
            "theme" to Schema.enumeration(
                values = listOf("riyadh", "desert", "alula", "night"),
                description = "الثيم المطلوب: riyadh للرياض، desert للصحراء، alula للعلا، night لليلي"
            )
        )
    ),
    FunctionDeclaration(
        name = "read_vehicle_status",
        description = "قراءة البيانات الحية للسيارة الآن مثل حرارة المحرك، حرارة القير، ضغط الإطارات، أو جهد البطارية.",
        parameters = mapOf(
            "metric" to Schema.enumeration(
                values = listOf("all", "engine_temp", "gearbox_temp", "tires", "battery"),
                description = "المقياس المطلوب قراءته"
            )
        ),
        optionalParameters = listOf("metric")
    ),
    FunctionDeclaration(
        name = "read_prayer_time",
        description = "قراءة وقت الصلاة القادمة والوقت المتبقي لها.",
        parameters = emptyMap()
    ),
    FunctionDeclaration(
        name = "read_weather",
        description = "قراءة حالة الطقس الحالية وتوقعات الساعات القادمة.",
        parameters = emptyMap()
    ),
    FunctionDeclaration(
        name = "run_obd_scan",
        description = "فحص أعطال كمبيوتر السيارة OBD2.",
        parameters = emptyMap()
    ),
    FunctionDeclaration(
        name = "play_athkar",
        description = "تشغيل أذكار القيادة أو دعاء السفر والركوب.",
        parameters = mapOf(
            "athkarKind" to Schema.enumeration(
                values = listOf("startup", "travel", "exit_home"),
                description = "نوع الذكر"
            )
        ),
        optionalParameters = listOf("athkarKind")
    ),
    FunctionDeclaration(
        name = "toggle_day_night",
        description = "تبديل الوضع النهاري والليلي التلقائي للشاشة.",
        parameters = emptyMap()
    ),
    FunctionDeclaration(
        name = "call_contact",
        description = "فتح شاشة الاتصال الهاتفي بشخص أو رقم.",
        parameters = mapOf(
            "contactName" to Schema.string(description = "اسم الشخص", nullable = true),
            "phoneNumber" to Schema.string(description = "رقم الهاتف إن وُجد", nullable = true)
        ),
        optionalParameters = listOf("contactName", "phoneNumber")
    ),
    FunctionDeclaration(
        name = "send_whatsapp",
        description = "تجهيز وإرسال رسالة واتساب.",
        parameters = mapOf(
            "contactName" to Schema.string(description = "اسم المستلم", nullable = true),
            "phoneNumber" to Schema.string(description = "رقم المستلم", nullable = true),
            "messageText" to Schema.string(description = "نص الرسالة", nullable = true)
        ),
        optionalParameters = listOf("contactName", "phoneNumber", "messageText")
    )
)

internal fun mapFunctionCallToAdvisorAction(
    name: String,
    args: Map<String, JsonElement>
): Pair<AdvisorActionType, Map<String, String>> {
    fun strArg(key: String): String =
        (args[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    return when (name.trim().lowercase(Locale.US)) {
        "open_screen" -> {
            val screen = strArg("screen").lowercase(Locale.US)
            val destination = strArg("destination")
            when (screen) {
                "maps" -> AdvisorActionType.NAVIGATE_MAPS to buildMap {
                    if (destination.isNotBlank()) put("query", destination)
                }
                "maintenance" -> AdvisorActionType.OPEN_MAINTENANCE to emptyMap()
                "quran" -> AdvisorActionType.OPEN_QURAN to emptyMap()
                "offroad" -> AdvisorActionType.OPEN_OFFROAD to emptyMap()
                "customize" -> AdvisorActionType.OPEN_CUSTOMIZATION to emptyMap()
                "home" -> AdvisorActionType.OPEN_HOME to emptyMap()
                else -> AdvisorActionType.NONE to emptyMap()
            }
        }
        "close_offroad" -> AdvisorActionType.CLOSE_OFFROAD to emptyMap()
        "control_quran_radio" -> {
            val act = strArg("action").lowercase(Locale.US)
            if (act == "stop") {
                AdvisorActionType.STOP_QURAN to emptyMap()
            } else {
                AdvisorActionType.PLAY_QURAN to emptyMap()
            }
        }
        "change_theme" -> {
            val theme = strArg("theme").lowercase(Locale.US)
            val sceneId = when (theme) {
                "riyadh" -> "riyadh_towers"
                "desert" -> "desert"
                "alula" -> "alula_elephant_rock"
                "night" -> "obsidian_sky"
                else -> "riyadh_towers"
            }
            AdvisorActionType.CHANGE_THEME to mapOf("sceneId" to sceneId, "themeKey" to theme)
        }
        "read_vehicle_status" -> {
            val metric = strArg("metric").lowercase(Locale.US).ifBlank { "all" }
            AdvisorActionType.READ_TELEMETRY to mapOf("metric" to metric)
        }
        "read_prayer_time" -> AdvisorActionType.READ_PRAYER_TIME to emptyMap()
        "read_weather" -> AdvisorActionType.READ_WEATHER to emptyMap()
        "run_obd_scan" -> AdvisorActionType.RUN_OBD_SCAN to emptyMap()
        "play_athkar" -> {
            val kind = strArg("athkarKind").ifBlank { "startup" }
            AdvisorActionType.PLAY_ATHKAR to mapOf("athkarKind" to kind)
        }
        "toggle_day_night" -> AdvisorActionType.TOGGLE_DAY_NIGHT to emptyMap()
        "call_contact" -> AdvisorActionType.CALL_CONTACT to buildMap {
            strArg("contactName").takeIf { it.isNotBlank() }?.let { put("contactName", it) }
            strArg("phoneNumber").takeIf { it.isNotBlank() }?.let { put("phoneNumber", it) }
        }
        "send_whatsapp" -> AdvisorActionType.SEND_WHATSAPP to buildMap {
            strArg("contactName").takeIf { it.isNotBlank() }?.let { put("contactName", it) }
            strArg("phoneNumber").takeIf { it.isNotBlank() }?.let { put("phoneNumber", it) }
            strArg("messageText").takeIf { it.isNotBlank() }?.let { put("messageText", it) }
        }
        else -> AdvisorActionType.NONE to emptyMap()
    }
}
