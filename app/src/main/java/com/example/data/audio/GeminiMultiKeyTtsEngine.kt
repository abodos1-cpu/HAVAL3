package com.example.data.audio

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.BuildConfig
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

private const val MULTI_KEY_TTS_TAG = "GeminiMultiKeyTts"

/**
 * Snapshot of the local 4-slot Gemini API key pool for Advisor Settings & diagnostics.
 * Keys are stored strictly in device-local [SharedPreferences] — never hardcoded in source or APK.
 */
data class GeminiKeyPoolStatus(
    val slots: List<String> = List(GeminiMultiKeyTtsEngine.MAX_KEY_SLOTS) { "" },
    val enabledKeyCount: Int = 0,
    val activeKeyIndex: Int? = null,
    val activeModelName: String = GeminiMultiKeyTtsEngine.PRIMARY_MODEL_NAME,
    val coolingDownRouteCount: Int = 0
) {
    val hasAnyUserKey: Boolean get() = enabledKeyCount > 0

    fun buildStatusSummaryAr(): String {
        if (enabledKeyCount == 0) {
            return "المفاتيح المفعّلة: 0 من 4 • الوضع الحالي: Firebase AI المجاني (وضع الأصدقاء التلقائي)"
        }
        val activeLabel = activeKeyIndex?.let { "مفتاح #$it ($activeModelName)" }
            ?: "مفتاح #${slots.indexOfFirst { it.isNotBlank() } + 1} ($activeModelName)"
        val cooldownSuffix = if (coolingDownRouteCount > 0) {
            " • في التهدئة: $coolingDownRouteCount"
        } else {
            ""
        }
        return "المفاتيح المفعّلة: $enabledKeyCount من 4 • النشط حالياً: $activeLabel$cooldownSuffix"
    }
}

/**
 * Single ordered `(keySlotNumber, modelName)` route in the Multi-Key + Multi-Model pool.
 */
data class GeminiTtsRoute(
    val keySlotNumber: Int,
    val apiKey: String,
    val modelName: String
) {
    val routeId: String get() = "k${keySlotNumber}|$modelName"
}

/**
 * Raw HTTP result returned by the OkHttp REST transport (also injectable for JVM unit tests).
 */
internal data class GeminiRestHttpResponse(
    val httpCode: Int,
    val body: String,
    val networkErrorMessage: String? = null
)

/**
 * Outcome of attempting TTS synthesis via the Multi-Key REST pool.
 */
sealed interface MultiKeySynthesisResult {
    data object NoUserKeysConfigured : MultiKeySynthesisResult

    data class Success(
        val playableBytes: ByteArray,
        val extension: String,
        val keySlotNumber: Int,
        val modelName: String
    ) : MultiKeySynthesisResult

    data class AllQuotaExhausted(
        val messageAr: String = GeminiMultiKeyTtsEngine.ALL_QUOTA_EXHAUSTED_AR
    ) : MultiKeySynthesisResult

    data class Failed(
        val reasonAr: String
    ) : MultiKeySynthesisResult
}

/**
 * Multi-Key + Multi-Model Gemini REST (`v1beta`) TTS rotation engine.
 *
 * - Supports up to 4 user-provided free Google AI Studio API keys stored strictly locally in
 *   `SharedPreferences` (zero hardcoded keys in source code or APK).
 * - For every enabled key, tries `gemini-3.8-flash-lite-tts` first, then `gemini-3.8-flash-tts`
 *   (up to 8 independent free quotas across 4 keys).
 * - Sends the clean standard `v1beta` payload (`responseModalities = ["AUDIO"]`,
 *   `speechConfig.voiceConfig.prebuiltVoiceConfig.voiceName = selectedVoice`, pure advisor reply
 *   text only — zero `speech_metadata`, zero `languageCode`, zero prompt instructions).
 * - On `429` / `RESOURCE_EXHAUSTED` / `QuotaExceeded`, puts that `(key, model)` route into a
 *   15-minute cooldown and silently advances to the next available `(key, model)` in the same
 *   request without surfacing any error to the user.
 * - Automatically wraps raw 24 kHz 16-bit mono PCM (`audio/L16` / `audio/pcm`) in a standard
 *   44-byte RIFF/WAVE header for loud `MediaPlayer` (`USAGE_MEDIA`) playback.
 */
class GeminiMultiKeyTtsEngine internal constructor(
    private val prefs: SharedPreferences?,
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
    private val httpExecutor: ((modelName: String, apiKey: String, jsonBody: String) -> GeminiRestHttpResponse)? = null
) {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        nowMsProvider = { System.currentTimeMillis() },
        httpExecutor = null
    )

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    private val keySlotsLock = Any()
    private val inMemorySlots = MutableList(MAX_KEY_SLOTS) { "" }
    private val routeCooldownUntilMs = ConcurrentHashMap<String, Long>()

    @Volatile
    private var lastActiveKeyIndex: Int? = null

    @Volatile
    private var lastActiveModelName: String = PRIMARY_MODEL_NAME

    private val _status = MutableStateFlow(GeminiKeyPoolStatus())
    val status: StateFlow<GeminiKeyPoolStatus> = _status.asStateFlow()

    init {
        loadSlotsFromPrefs()
    }

    private fun loadSlotsFromPrefs() {
        synchronized(keySlotsLock) {
            val buildDefaults = resolveBuildConfigDefaultSlots()
            for (i in 0 until MAX_KEY_SLOTS) {
                val prefKey = prefKeyForSlot(i)
                val saved = if (prefs != null && prefs.contains(prefKey)) {
                    prefs.getString(prefKey, "")?.trim().orEmpty()
                } else {
                    buildDefaults.getOrElse(i) { "" }
                }
                inMemorySlots[i] = saved
            }
            val firstEnabled = inMemorySlots.indexOfFirst { it.isNotBlank() }
            lastActiveKeyIndex = if (firstEnabled >= 0) firstEnabled + 1 else null
            publishStatusLocked()
        }
    }

    fun getKeySlots(): List<String> = synchronized(keySlotsLock) { inMemorySlots.toList() }

    fun hasAnyUserKey(): Boolean = synchronized(keySlotsLock) {
        inMemorySlots.any { it.isNotBlank() }
    }

    fun saveKeySlot(slotIndex: Int, rawKey: String) {
        if (slotIndex !in 0 until MAX_KEY_SLOTS) return
        val cleaned = rawKey.trim()
        synchronized(keySlotsLock) {
            val previous = inMemorySlots[slotIndex]
            inMemorySlots[slotIndex] = cleaned
            prefs?.edit()?.putString(prefKeyForSlot(slotIndex), cleaned)?.apply()
            if (previous != cleaned) {
                clearCooldownsForSlot(slotIndex + 1)
            }
            syncActiveKeyPointerLocked()
            publishStatusLocked()
        }
    }

    fun saveAllKeySlots(keys: List<String>) {
        synchronized(keySlotsLock) {
            val editor = prefs?.edit()
            for (i in 0 until MAX_KEY_SLOTS) {
                val cleaned = keys.getOrNull(i)?.trim().orEmpty()
                val previous = inMemorySlots[i]
                inMemorySlots[i] = cleaned
                editor?.putString(prefKeyForSlot(i), cleaned)
                if (previous != cleaned) {
                    clearCooldownsForSlot(i + 1)
                }
            }
            editor?.apply()
            syncActiveKeyPointerLocked()
            publishStatusLocked()
        }
    }

    fun clearCooldowns() {
        routeCooldownUntilMs.clear()
        synchronized(keySlotsLock) {
            publishStatusLocked()
        }
    }

    internal fun isRouteCoolingDown(routeId: String, nowMs: Long = nowMsProvider()): Boolean {
        val until = routeCooldownUntilMs[routeId] ?: return false
        if (nowMs >= until) {
            routeCooldownUntilMs.remove(routeId, until)
            return false
        }
        return true
    }

    private fun markRouteCooldown(routeId: String, nowMs: Long = nowMsProvider()) {
        routeCooldownUntilMs[routeId] = nowMs + COOLDOWN_MS
    }

    private fun clearCooldownsForSlot(slotNumber: Int) {
        val prefix = "k${slotNumber}|"
        routeCooldownUntilMs.keys.filter { it.startsWith(prefix) }.forEach {
            routeCooldownUntilMs.remove(it)
        }
    }

    private fun syncActiveKeyPointerLocked() {
        val current = lastActiveKeyIndex
        if (current == null || current !in 1..MAX_KEY_SLOTS || inMemorySlots[current - 1].isBlank()) {
            val firstEnabled = inMemorySlots.indexOfFirst { it.isNotBlank() }
            lastActiveKeyIndex = if (firstEnabled >= 0) firstEnabled + 1 else null
        }
    }

    private fun publishStatusLocked() {
        val now = nowMsProvider()
        val slotsCopy = inMemorySlots.toList()
        val enabledCount = slotsCopy.count { it.isNotBlank() }
        val activeRoutes = buildOrderedRoutes(slotsCopy)
        val coolingCount = activeRoutes.count { isRouteCoolingDown(it.routeId, now) }
        _status.value = GeminiKeyPoolStatus(
            slots = slotsCopy,
            enabledKeyCount = enabledCount,
            activeKeyIndex = if (enabledCount > 0) lastActiveKeyIndex else null,
            activeModelName = lastActiveModelName,
            coolingDownRouteCount = coolingCount
        )
    }

    /**
     * Synthesizes clean Arabic text to playable WAV/audio bytes by rotating across all configured
     * `(key, model)` pairs (`gemini-3.8-flash-lite-tts` then `gemini-3.8-flash-tts` per key).
     *
     * Returns [MultiKeySynthesisResult.NoUserKeysConfigured] when all 4 key slots are blank so the
     * caller seamlessly falls back to Firebase AI Logic (friends build).
     */
    suspend fun synthesize(
        pureArabicText: String,
        voiceName: String
    ): MultiKeySynthesisResult = withContext(Dispatchers.IO) {
        val slots = getKeySlots()
        val allRoutes = buildOrderedRoutes(slots)
        if (allRoutes.isEmpty()) {
            return@withContext MultiKeySynthesisResult.NoUserKeysConfigured
        }

        val cleanText = UnifiedPuckVoiceEngine.sanitizeArabicForSpeech(pureArabicText)
        if (cleanText.isBlank()) {
            return@withContext MultiKeySynthesisResult.Failed("خطأ صوت المستشار: النص المراد نطقه فارغ")
        }

        val safeVoice = AdvisorVoiceOption.fromName(voiceName).voiceName
        val requestJson = buildRestTtsRequestJson(cleanText, safeVoice)
        val invalidKeySlots = HashSet<Int>()
        var sawQuotaOrCooldown = false
        var attemptedAnyRoute = false
        var lastNonQuotaErrorAr: String? = null

        for (route in allRoutes) {
            if (route.keySlotNumber in invalidKeySlots) continue
            val now = nowMsProvider()
            if (isRouteCoolingDown(route.routeId, now)) {
                sawQuotaOrCooldown = true
                continue
            }

            attemptedAnyRoute = true
            val response = executeRestPost(route.modelName, route.apiKey, requestJson)

            if (response.networkErrorMessage != null) {
                logWarn("REST TTS network error on key #${route.keySlotNumber} (${route.modelName}): ${response.networkErrorMessage}")
                lastNonQuotaErrorAr = "خطأ اتصال صوت المستشار: ${response.networkErrorMessage}"
                continue
            }

            if (response.httpCode in 200..299) {
                val parsed = extractInlineAudioFromRestJson(response.body)
                if (parsed != null && parsed.first.isNotEmpty()) {
                    val (playableBytes, extension) = UnifiedPuckVoiceEngine.preparePlayableAudioBytes(
                        rawBytes = parsed.first,
                        mimeType = parsed.second
                    )
                    if (playableBytes.size >= 64) {
                        synchronized(keySlotsLock) {
                            lastActiveKeyIndex = route.keySlotNumber
                            lastActiveModelName = route.modelName
                            publishStatusLocked()
                        }
                        return@withContext MultiKeySynthesisResult.Success(
                            playableBytes = playableBytes,
                            extension = extension,
                            keySlotNumber = route.keySlotNumber,
                            modelName = route.modelName
                        )
                    }
                }
                logWarn("REST TTS returned empty/invalid audio on key #${route.keySlotNumber} (${route.modelName})")
                lastNonQuotaErrorAr = "خطأ صوت المستشار (${route.modelName}): لم يُرجع السيرفر بيانات صوتية"
                continue
            }

            if (isQuotaOrRateLimitError(response.httpCode, response.body)) {
                sawQuotaOrCooldown = true
                markRouteCooldown(route.routeId, nowMsProvider())
                synchronized(keySlotsLock) { publishStatusLocked() }
                logWarn("Quota/429 on key #${route.keySlotNumber} (${route.modelName}) — cooling down 15m and rotating silently")
                continue
            }

            if (isInvalidApiKeyError(response.httpCode, response.body)) {
                invalidKeySlots.add(route.keySlotNumber)
                logWarn("API key #${route.keySlotNumber} rejected (HTTP ${response.httpCode}) — trying next key")
                lastNonQuotaErrorAr = "خطأ صوت المستشار: المفتاح #${route.keySlotNumber} غير صالح أو مرفوض (${response.httpCode})"
                continue
            }

            val shortApiError = extractSafeApiErrorMessage(response.body)
            logWarn("REST TTS HTTP ${response.httpCode} on key #${route.keySlotNumber} (${route.modelName}): $shortApiError")
            lastNonQuotaErrorAr = if (shortApiError.isNotBlank()) {
                "خطأ صوت المستشار (${response.httpCode}): $shortApiError"
            } else {
                "خطأ صوت المستشار: استجابة السيرفر (${response.httpCode})"
            }
        }

        synchronized(keySlotsLock) { publishStatusLocked() }

        if (sawQuotaOrCooldown && (!attemptedAnyRoute || lastNonQuotaErrorAr == null)) {
            return@withContext MultiKeySynthesisResult.AllQuotaExhausted(ALL_QUOTA_EXHAUSTED_AR)
        }
        if (sawQuotaOrCooldown && invalidKeySlots.isEmpty()) {
            return@withContext MultiKeySynthesisResult.AllQuotaExhausted(ALL_QUOTA_EXHAUSTED_AR)
        }
        return@withContext MultiKeySynthesisResult.Failed(
            lastNonQuotaErrorAr ?: ALL_QUOTA_EXHAUSTED_AR
        )
    }

    private fun executeRestPost(
        modelName: String,
        apiKey: String,
        jsonBody: String
    ): GeminiRestHttpResponse {
        httpExecutor?.let { return it.invoke(modelName, apiKey, jsonBody) }
        return try {
            val request = buildRestHttpRequest(modelName, apiKey, jsonBody)
            okHttpClient.newCall(request).execute().use { resp ->
                GeminiRestHttpResponse(
                    httpCode = resp.code,
                    body = resp.body?.string().orEmpty()
                )
            }
        } catch (e: Exception) {
            val safeMsg = sanitizeSecretTokens(e.message ?: e.javaClass.simpleName).take(100)
            GeminiRestHttpResponse(
                httpCode = -1,
                body = "",
                networkErrorMessage = safeMsg
            )
        }
    }

    companion object {
        const val PREFS_NAME = "advisor_gemini_tts_keys"
        const val MAX_KEY_SLOTS = 4
        const val PRIMARY_MODEL_NAME = "gemini-3.8-flash-lite-tts"
        const val FALLBACK_MODEL_NAME = "gemini-3.8-flash-tts"
        const val COOLDOWN_MS = 15L * 60L * 1000L // 15 minutes per (key, model)
        const val GEMINI_V1BETA_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        const val API_KEY_HEADER_NAME = "x-goog-api-key"
        const val ALL_QUOTA_EXHAUSTED_AR = "انتهت الحصة المجانية للمفاتيح المضافة — تتجدد تلقائياً خلال ساعات"

        val ROTATION_MODELS: List<String> = listOf(PRIMARY_MODEL_NAME, FALLBACK_MODEL_NAME)

        private const val CONNECT_TIMEOUT_SECONDS = 8L
        private const val READ_TIMEOUT_SECONDS = 15L
        private const val WRITE_TIMEOUT_SECONDS = 8L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        internal fun prefKeyForSlot(zeroBasedIndex: Int): String = "gemini_key_${zeroBasedIndex + 1}"

        internal fun resolveBuildConfigDefaultSlots(): List<String> = listOf(
            normalizeDefaultSecret(BuildConfig.ADVISOR_TTS_DEFAULT_KEY_1),
            normalizeDefaultSecret(BuildConfig.ADVISOR_TTS_DEFAULT_KEY_2),
            "",
            ""
        )

        private fun normalizeDefaultSecret(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isBlank() ||
                trimmed.equals("null", ignoreCase = true) ||
                trimmed.endsWith("_DEFAULT_VALUE", ignoreCase = true)
            ) {
                return ""
            }
            return trimmed
        }

        /**
         * Builds the OkHttp POST request to `v1beta/models/{model}:generateContent` sending any
         * Google AI Studio key (`AQ.*`, `AIza*`, etc. with no prefix restriction) strictly via
         * the `x-goog-api-key` HTTP header (never `?key=` query param and never `Authorization: Bearer`).
         */
        internal fun buildRestHttpRequest(
            modelName: String,
            apiKey: String,
            jsonBody: String
        ): Request {
            val url = "$GEMINI_V1BETA_BASE_URL/$modelName:generateContent"
            return Request.Builder()
                .url(url)
                .header(API_KEY_HEADER_NAME, apiKey.trim())
                .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                .build()
        }

        private fun sanitizeSecretTokens(raw: String): String = raw
            .replace(Regex("AQ\\.[0-9A-Za-z_.\\-]{12,}"), "***")
            .replace(Regex("AIza[0-9A-Za-z_\\-]{20,}"), "***")
            .replace(Regex("key=[^&\\s]+"), "key=***")

        /**
         * Builds the ordered rotation list: for each enabled key (slots 1..4), tries
         * `gemini-3.8-flash-lite-tts` first and then `gemini-3.8-flash-tts` (up to 8 quotas).
         */
        internal fun buildOrderedRoutes(slots: List<String>): List<GeminiTtsRoute> {
            val routes = ArrayList<GeminiTtsRoute>(MAX_KEY_SLOTS * ROTATION_MODELS.size)
            slots.take(MAX_KEY_SLOTS).forEachIndexed { idx, rawKey ->
                val trimmed = rawKey.trim()
                if (trimmed.isNotBlank()) {
                    for (model in ROTATION_MODELS) {
                        routes.add(
                            GeminiTtsRoute(
                                keySlotNumber = idx + 1,
                                apiKey = trimmed,
                                modelName = model
                            )
                        )
                    }
                }
            }
            return routes
        }

        /**
         * Builds the clean standard Gemini `v1beta` REST request JSON:
         * - `contents[0].parts[0].text` = pure cleaned advisor text ONLY (zero instructions).
         * - `generationConfig.responseModalities` = `["AUDIO"]`.
         * - `generationConfig.speechConfig.voiceConfig.prebuiltVoiceConfig.voiceName` = selected voice.
         * - Strictly ZERO `speech_metadata` and ZERO `languageCode`.
         */
        private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

        private fun logWarn(message: String) {
            runCatching { Log.w(MULTI_KEY_TTS_TAG, message) }
        }

        internal fun buildRestTtsRequestJson(pureArabicText: String, voiceName: String): String {
            val safeVoice = AdvisorVoiceOption.fromName(voiceName).voiceName
            return buildJsonObject {
                putJsonArray("contents") {
                    add(
                        buildJsonObject {
                            put("role", "user")
                            putJsonArray("parts") {
                                add(buildJsonObject { put("text", pureArabicText) })
                            }
                        }
                    )
                }
                putJsonObject("generationConfig") {
                    putJsonArray("responseModalities") {
                        add("AUDIO")
                    }
                    putJsonObject("speechConfig") {
                        putJsonObject("voiceConfig") {
                            putJsonObject("prebuiltVoiceConfig") {
                                put("voiceName", safeVoice)
                            }
                        }
                    }
                }
            }.toString()
        }

        /**
         * Extracts Base64 audio bytes and `mimeType` from a Gemini `v1beta` `generateContent` response.
         */
        internal fun extractInlineAudioFromRestJson(responseJson: String): Pair<ByteArray, String>? {
            if (responseJson.isBlank()) return null
            return try {
                val root = jsonParser.parseToJsonElement(responseJson).jsonObject
                val candidates = root["candidates"]?.jsonArray ?: return null
                val out = ByteArrayOutputStream()
                var detectedMime: String? = null

                for (candElem in candidates) {
                    val content = candElem.jsonObject["content"]?.jsonObject ?: continue
                    val parts = content["parts"]?.jsonArray ?: continue
                    for (partElem in parts) {
                        val partObj = partElem.jsonObject
                        val inline = partObj["inlineData"]?.jsonObject
                            ?: partObj["inline_data"]?.jsonObject
                            ?: continue
                        val b64 = inline["data"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        if (b64.isBlank()) continue
                        val mime = inline["mimeType"]?.jsonPrimitive?.contentOrNull
                            ?.takeIf { it.isNotBlank() }
                            ?: inline["mime_type"]?.jsonPrimitive?.contentOrNull
                                ?.takeIf { it.isNotBlank() }
                            ?: "audio/L16;codec=pcm;rate=24000"
                        val decoded = decodeBase64Clean(b64) ?: continue
                        if (decoded.isNotEmpty()) {
                            if (detectedMime == null) detectedMime = mime
                            out.write(decoded)
                        }
                    }
                    if (out.size() > 0) break
                }

                val bytes = out.toByteArray()
                if (bytes.isEmpty()) null else bytes to (detectedMime ?: "audio/L16;codec=pcm;rate=24000")
            } catch (e: Exception) {
                logWarn("Failed parsing REST TTS JSON response: ${e.message}")
                null
            }
        }

        internal fun isQuotaOrRateLimitError(httpCode: Int, responseBody: String): Boolean {
            if (httpCode == 429) return true
            val lower = responseBody.lowercase(Locale.US)
            return lower.contains("resource_exhausted") ||
                lower.contains("quotaexceeded") ||
                lower.contains("quota_exceeded") ||
                lower.contains("exceeded your current quota") ||
                lower.contains("rate limit")
        }

        internal fun isInvalidApiKeyError(httpCode: Int, responseBody: String): Boolean {
            val lower = responseBody.lowercase(Locale.US)
            return httpCode == 401 ||
                httpCode == 403 ||
                lower.contains("api_key_invalid") ||
                lower.contains("api key not valid") ||
                lower.contains("permission_denied")
        }

        private fun extractSafeApiErrorMessage(responseBody: String): String {
            if (responseBody.isBlank()) return ""
            return runCatching {
                val root = jsonParser.parseToJsonElement(responseBody).jsonObject
                val err = root["error"]?.jsonObject
                val status = err?.get("status")?.jsonPrimitive?.contentOrNull.orEmpty()
                val msg = sanitizeSecretTokens(err?.get("message")?.jsonPrimitive?.contentOrNull.orEmpty())
                    .trim()
                    .take(90)
                when {
                    status.isNotBlank() && msg.isNotBlank() -> "$status: $msg"
                    msg.isNotBlank() -> msg
                    status.isNotBlank() -> status
                    else -> ""
                }
            }.getOrDefault("")
        }

        private fun decodeBase64Clean(rawBase64: String): ByteArray? {
            val normalized = rawBase64.replace(Regex("\\s+"), "")
            val androidDecoded = runCatching {
                android.util.Base64.decode(normalized, android.util.Base64.DEFAULT)
            }.getOrNull()
            if (androidDecoded != null) return androidDecoded
            return runCatching {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O || android.os.Build.VERSION.SDK_INT == 0) {
                    Base64.getDecoder().decode(normalized)
                } else {
                    null
                }
            }.getOrNull()
        }
    }
}
