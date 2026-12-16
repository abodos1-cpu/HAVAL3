package com.example.data.audio

import android.content.Context
import android.util.Log
import com.example.data.advisor.AthkarKind
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiAthkarTts"
private const val TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
private const val TTS_REQUEST_TIMEOUT_MS = 30_000L
private const val CACHE_DIR_NAME = "athkar_human_audio"
private const val CACHE_VERSION_PREFIX = "v2"
internal const val DEFAULT_PCM_SAMPLE_RATE_HZ = 24_000
internal const val DEFAULT_LEAD_IN_SILENCE_MS = 700
internal const val DEFAULT_TAIL_SILENCE_MS = 350

sealed interface AthkarAudioFetchResult {
    data class Success(val file: File, val fromCache: Boolean) : AthkarAudioFetchResult
    data class Failure(val messageAr: String, val isOffline: Boolean = false) : AthkarAudioFetchResult
}

internal data class PaddedAudioOutput(
    val bytes: ByteArray,
    val extension: String
)

/**
 * Pure WAV/PCM audio post-processor that bakes clean digital lead-in silence (700ms) and
 * trailing silence (350ms) directly into the playable WAV file so car head-unit amplifiers
 * and Bluetooth DSPs never clip the opening ("بسم الله") or closing syllable.
 */
internal object WavAudioPostProcessor {

    private val RATE_REGEX = Regex("rate\\s*=\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private val CHANNELS_REGEX = Regex("channels\\s*=\\s*(\\d+)", RegexOption.IGNORE_CASE)

    fun buildPaddedAudio(
        rawBytes: ByteArray,
        mimeType: String,
        leadInMs: Int = DEFAULT_LEAD_IN_SILENCE_MS,
        tailMs: Int = DEFAULT_TAIL_SILENCE_MS
    ): PaddedAudioOutput {
        val lowerMime = mimeType.trim().lowercase(Locale.US)

        // 1. Standard RIFF/WAVE container returned by Gemini TTS
        if (isRiffWave(rawBytes)) {
            val parsed = parseRiffWave(rawBytes)
            if (parsed != null && parsed.audioFormat == 1 && parsed.bitsPerSample in setOf(8, 16, 24, 32)) {
                val padded = wrapPcmWithSilenceWav(
                    pcmBytes = parsed.pcmData,
                    sampleRate = parsed.sampleRate,
                    channels = parsed.channels,
                    bitsPerSample = parsed.bitsPerSample,
                    leadInMs = leadInMs,
                    tailMs = tailMs
                )
                return PaddedAudioOutput(padded, "wav")
            }
            return PaddedAudioOutput(rawBytes, "wav")
        }

        // 2. Encoded compressed container (MP3 / OGG / M4A / AAC)
        if (lowerMime.contains("mpeg") || lowerMime.contains("mp3") || isMp3Header(rawBytes)) {
            return PaddedAudioOutput(rawBytes, "mp3")
        }
        if (lowerMime.contains("ogg") || lowerMime.contains("opus")) {
            return PaddedAudioOutput(rawBytes, "ogg")
        }
        if (lowerMime.contains("mp4") || lowerMime.contains("aac") || lowerMime.contains("m4a")) {
            return PaddedAudioOutput(rawBytes, "m4a")
        }

        // 3. Raw Linear PCM (e.g. audio/L16;codec=pcm;rate=24000 or audio/pcm)
        val sampleRate = RATE_REGEX.find(lowerMime)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(8_000, 96_000) ?: DEFAULT_PCM_SAMPLE_RATE_HZ
        val channels = CHANNELS_REGEX.find(lowerMime)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(1, 2) ?: 1

        val pcmData = if (lowerMime.contains("endian=big") || lowerMime.contains("pcm_s16be")) {
            swapInt16Endianness(rawBytes)
        } else {
            rawBytes
        }

        val padded = wrapPcmWithSilenceWav(
            pcmBytes = pcmData,
            sampleRate = sampleRate,
            channels = channels,
            bitsPerSample = 16,
            leadInMs = leadInMs,
            tailMs = tailMs
        )
        return PaddedAudioOutput(padded, "wav")
    }

    internal fun wrapPcmWithSilenceWav(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
        leadInMs: Int,
        tailMs: Int
    ): ByteArray {
        val bytesPerSample = (bitsPerSample / 8).coerceAtLeast(1)
        val blockAlign = (channels * bytesPerSample).coerceAtLeast(1)
        val leadFrames = ((sampleRate.toLong() * leadInMs.coerceAtLeast(0)) / 1_000L).toInt()
        val tailFrames = ((sampleRate.toLong() * tailMs.coerceAtLeast(0)) / 1_000L).toInt()
        val leadBytes = leadFrames * blockAlign
        val tailBytes = tailFrames * blockAlign
        // Align PCM length to blockAlign so MediaPlayer never sees a truncated frame
        val alignedPcmLen = (pcmBytes.size / blockAlign) * blockAlign
        val dataSize = leadBytes + alignedPcmLen + tailBytes
        val byteRate = sampleRate * blockAlign

        val out = ByteArray(44 + dataSize)
        val header = ByteBuffer.wrap(out, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
        header.put('R'.code.toByte()).put('I'.code.toByte()).put('F'.code.toByte()).put('F'.code.toByte())
        header.putInt(36 + dataSize)
        header.put('W'.code.toByte()).put('A'.code.toByte()).put('V'.code.toByte()).put('E'.code.toByte())
        header.put('f'.code.toByte()).put('m'.code.toByte()).put('t'.code.toByte()).put(' '.code.toByte())
        header.putInt(16) // PCM fmt chunk size
        header.putShort(1.toShort()) // AudioFormat = 1 (PCM)
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign.toShort())
        header.putShort(bitsPerSample.toShort())
        header.put('d'.code.toByte()).put('a'.code.toByte()).put('t'.code.toByte()).put('a'.code.toByte())
        header.putInt(dataSize)

        // Lead-in zero bytes are already 0x00 in newly allocated ByteArray
        System.arraycopy(pcmBytes, 0, out, 44 + leadBytes, alignedPcmLen)
        // Tail zero bytes are also already 0x00
        return out
    }

    private fun isRiffWave(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()
    }

    private fun isMp3Header(bytes: ByteArray): Boolean {
        if (bytes.size < 3) return false
        if (bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
            return true
        }
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        return b0 == 0xFF && (b1 and 0xE0) == 0xE0
    }

    private data class ParsedWave(
        val audioFormat: Int,
        val channels: Int,
        val sampleRate: Int,
        val bitsPerSample: Int,
        val pcmData: ByteArray
    )

    private fun parseRiffWave(bytes: ByteArray): ParsedWave? {
        if (bytes.size < 44) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var audioFormat = -1
        var channels = 1
        var sampleRate = DEFAULT_PCM_SAMPLE_RATE_HZ
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(pos + 4).coerceAtLeast(0)
            val payloadStart = pos + 8
            if (id == "fmt " && payloadStart + 16 <= bytes.size) {
                audioFormat = buf.getShort(payloadStart).toInt() and 0xFFFF
                channels = buf.getShort(payloadStart + 2).toInt() and 0xFFFF
                sampleRate = buf.getInt(payloadStart + 4)
                bitsPerSample = buf.getShort(payloadStart + 14).toInt() and 0xFFFF
            } else if (id == "data" && payloadStart <= bytes.size) {
                dataOffset = payloadStart
                dataSize = chunkSize.coerceAtMost(bytes.size - payloadStart)
                break
            }
            val paddedChunkSize = if (chunkSize % 2 == 1) chunkSize + 1 else chunkSize
            val nextPos = payloadStart + paddedChunkSize
            if (nextPos <= pos) break
            pos = nextPos
        }

        if (audioFormat != 1 || dataOffset < 0 || dataSize <= 0 || sampleRate !in 8_000..96_000) {
            return null
        }
        val pcm = bytes.copyOfRange(dataOffset, dataOffset + dataSize)
        return ParsedWave(
            audioFormat = audioFormat,
            channels = channels.coerceIn(1, 2),
            sampleRate = sampleRate,
            bitsPerSample = bitsPerSample,
            pcmData = pcm
        )
    }

    private fun swapInt16Endianness(src: ByteArray): ByteArray {
        val out = src.copyOf()
        var i = 0
        while (i + 1 < out.size) {
            val tmp = out[i]
            out[i] = out[i + 1]
            out[i + 1] = tmp
            i += 2
        }
        return out
    }
}

/**
 * Synthesizes authentic human Arabic/Saudi male Athkar audio via Firebase AI Logic
 * (`gemini-3.1-flash-tts-preview`) and caches padded WAV clips permanently on disk
 * for instant, zero-clipping offline car playback.
 */
class GeminiAthkarTtsService(context: Context) {

    private val cacheDir = File(context.applicationContext.filesDir, CACHE_DIR_NAME).apply {
        if (!exists()) mkdirs()
    }

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val inFlightLocks = ConcurrentHashMap<String, Mutex>()

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateTtsModel(persona: AthkarVoicePersona): GenerativeModel {
        return modelCache.computeIfAbsent(persona.id) {
            Firebase.ai.generativeModel(
                modelName = TTS_MODEL_NAME,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice(persona.geminiVoiceName))
                }
            )
        }
    }

    fun getCachedAudioFile(persona: AthkarVoicePersona, vowelledArabicText: String): File? {
        val baseKey = buildCacheKey(persona, vowelledArabicText)
        for (ext in listOf("wav", "mp3", "ogg", "m4a")) {
            val candidate = File(cacheDir, "$baseKey.$ext")
            if (candidate.exists() && candidate.length() > 2_048L) {
                return candidate
            }
        }
        return null
    }

    fun getCachedVoiceIdsForKind(kind: AthkarKind): Set<String> {
        val script = AthkarSpeechScripts.vowelledScriptFor(kind)
        return AthkarVoicePersona.entries
            .filter { persona -> getCachedAudioFile(persona, script) != null }
            .map { it.id }
            .toSet()
    }

    fun hasAllCoreAthkarCached(persona: AthkarVoicePersona): Boolean {
        return AthkarKind.entries.all { kind ->
            getCachedAudioFile(persona, AthkarSpeechScripts.vowelledScriptFor(kind)) != null
        }
    }

    suspend fun getOrSynthesizeAudio(
        persona: AthkarVoicePersona,
        vowelledArabicText: String,
        forceRefresh: Boolean = false
    ): AthkarAudioFetchResult = withContext(Dispatchers.IO) {
        val cleanText = vowelledArabicText.trim()
        if (cleanText.isEmpty()) {
            return@withContext AthkarAudioFetchResult.Failure("نص الذكر فارغ.")
        }

        if (!forceRefresh) {
            getCachedAudioFile(persona, cleanText)?.let { cached ->
                return@withContext AthkarAudioFetchResult.Success(file = cached, fromCache = true)
            }
        }

        val cacheKey = buildCacheKey(persona, cleanText)
        val mutex = inFlightLocks.computeIfAbsent(cacheKey) { Mutex() }

        mutex.withLock {
            if (!forceRefresh) {
                getCachedAudioFile(persona, cleanText)?.let { cached ->
                    return@withLock AthkarAudioFetchResult.Success(file = cached, fromCache = true)
                }
            }

            try {
                val prompt = buildTtsPrompt(persona, cleanText)
                val model = getOrCreateTtsModel(persona)
                val response = withTimeout(TTS_REQUEST_TIMEOUT_MS) {
                    model.generateContent(prompt)
                }

                val audioParts = extractAudioParts(response.inlineDataParts)
                if (audioParts.isEmpty()) {
                    Log.e(TAG, "Gemini TTS returned no audio inlineDataParts for voice=${persona.id}")
                    return@withLock AthkarAudioFetchResult.Failure(
                        "لم يتم استلام مقطع صوتي من الخادم. أعد المحاولة بعد لحظة."
                    )
                }

                val primaryMime = audioParts.first().mimeType
                val combinedRaw = if (audioParts.size == 1) {
                    audioParts.first().inlineData
                } else {
                    ByteArrayOutputStream().apply {
                        audioParts.forEach { write(it.inlineData) }
                    }.toByteArray()
                }

                if (combinedRaw.size < 256) {
                    return@withLock AthkarAudioFetchResult.Failure(
                        "المقطع الصوتي المستلم غير مكتمل. أعد المحاولة."
                    )
                }

                val padded = WavAudioPostProcessor.buildPaddedAudio(
                    rawBytes = combinedRaw,
                    mimeType = primaryMime,
                    leadInMs = DEFAULT_LEAD_IN_SILENCE_MS,
                    tailMs = DEFAULT_TAIL_SILENCE_MS
                )

                val targetFile = File(cacheDir, "$cacheKey.${padded.extension}")
                val tempFile = File(cacheDir, "$cacheKey.${padded.extension}.tmp")
                tempFile.writeBytes(padded.bytes)
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    targetFile.writeBytes(padded.bytes)
                    tempFile.delete()
                }

                Log.d(
                    TAG,
                    "Synthesized & cached human Athkar audio voice=${persona.id} mime=$primaryMime bytes=${padded.bytes.size}"
                )
                AthkarAudioFetchResult.Success(file = targetFile, fromCache = false)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini TTS request timed out for voice=${persona.id}", e)
                AthkarAudioFetchResult.Failure(
                    "انتهت مهلة تحميل الصوت البشري. تأكد من استقرار الإنترنت وأعد المحاولة.",
                    isOffline = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS synthesis failed for voice=${persona.id}", e)
                val (msg, offline) = formatTtsErrorAr(e)
                AthkarAudioFetchResult.Failure(messageAr = msg, isOffline = offline)
            }
        }
    }

    suspend fun precacheAllAthkarForVoice(
        persona: AthkarVoicePersona,
        onProgress: (completed: Int, total: Int) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val kinds = AthkarKind.entries
        var readyCount = 0
        kinds.forEachIndexed { idx, kind ->
            val script = AthkarSpeechScripts.vowelledScriptFor(kind)
            val res = getOrSynthesizeAudio(persona, script, forceRefresh = false)
            if (res is AthkarAudioFetchResult.Success) {
                readyCount++
            }
            onProgress(idx + 1, kinds.size)
        }
        readyCount
    }

    companion object {
        internal fun buildTtsPrompt(persona: AthkarVoicePersona, vowelledArabicText: String): String {
            return "${persona.deliveryInstruction}\n\n$vowelledArabicText"
        }

        internal fun buildCacheKey(persona: AthkarVoicePersona, vowelledArabicText: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("${persona.id}|${persona.geminiVoiceName}|$vowelledArabicText".toByteArray(Charsets.UTF_8))
            val hex = digest.take(8).joinToString("") { "%02x".format(it) }
            return "${CACHE_VERSION_PREFIX}_${persona.id}_$hex"
        }

        private fun extractAudioParts(parts: List<InlineDataPart>): List<InlineDataPart> {
            return parts.filter { part ->
                part.inlineData.isNotEmpty() && (
                    part.mimeType.startsWith("audio/", ignoreCase = true) ||
                        part.mimeType.isBlank()
                    )
            }
        }

        internal fun formatTtsErrorAr(e: Throwable): Pair<String, Boolean> {
            val causes = generateSequence(e) { it.cause }.take(6).toList()
            val combined = causes.joinToString(" | ") { it.message.orEmpty() }.lowercase(Locale.US)

            if (combined.contains("app check") || combined.contains("appcheck") || Regex("\\b403\\b").containsMatchIn(combined)) {
                return "تعذر التحقق الأمني (App Check) لخدمة الصوت البشري." to false
            }
            if (Regex("\\b429\\b").containsMatchIn(combined) || combined.contains("quota")) {
                return "تم بلوغ الحد المؤقت لخدمة الصوت. حاول مجدداً بعد لحظات." to false
            }
            if (causes.any {
                    it is UnknownHostException ||
                        it is ConnectException ||
                        it is SocketTimeoutException ||
                        it is IOException
                }
            ) {
                return "لا يوجد اتصال مستقر بالإنترنت لتحميل مقطع الصوت البشري — بمجرد تحميله سيعمل بدون إنترنت." to true
            }
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
            return (detail?.let { "تعذر تجهيز الصوت البشري: $it" }
                ?: "تعذر الاتصال بخدمة الصوت البشري حالياً. أعد المحاولة.") to false
        }
    }
}
