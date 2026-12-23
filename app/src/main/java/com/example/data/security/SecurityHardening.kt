package com.example.data.security

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import okhttp3.ResponseBody

/**
 * Redacts personally identifiable information (emails, bearer/API tokens, and 17-char VINs)
 * before writing diagnostic logs or surfacing error text.
 */
object LogSanitizer {
    private val EMAIL_REGEX = Regex(
        """[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}"""
    )
    private val BEARER_TOKEN_REGEX = Regex(
        """(?i)(bearer\s+)[A-Za-z0-9._\-~+/]+=*"""
    )
    private val API_KEY_PARAM_REGEX = Regex(
        """(?i)([?&](?:api_?key|key|token|access_token|auth|secret)=)[^&\s]+"""
    )
    private val GOOGLE_API_KEY_REGEX = Regex(
        """AIza[0-9A-Za-z_\-]{20,}"""
    )
    private val VIN_REGEX = Regex(
        """\b[A-HJ-NPR-Z0-9]{17}\b"""
    )

    fun redactSensitiveData(raw: String?, maxLength: Int = 512): String {
        if (raw.isNullOrBlank()) return ""
        var sanitized = raw
            .replace(EMAIL_REGEX, "[REDACTED_EMAIL]")
            .replace(BEARER_TOKEN_REGEX, "$1[REDACTED_TOKEN]")
            .replace(API_KEY_PARAM_REGEX, "$1[REDACTED_TOKEN]")
            .replace(GOOGLE_API_KEY_REGEX, "[REDACTED_KEY]")
            .replace(VIN_REGEX, "[REDACTED_VIN]")
            .replace(Regex("""[\r\n\t]+"""), " ")
            .trim()
        if (maxLength > 0 && sanitized.length > maxLength) {
            sanitized = sanitized.take(maxLength) + "…"
        }
        return sanitized
    }

    fun safeThrowableSummary(throwable: Throwable?): String {
        if (throwable == null) return "unknown"
        val type = throwable::class.java.simpleName.ifBlank { "Error" }
        val msg = redactSensitiveData(throwable.message, maxLength = 240)
        return if (msg.isNotEmpty()) "$type: $msg" else type
    }
}

/**
 * Safely reads UTF-8 HTTP payloads with a strict maximum byte ceiling so oversized
 * or malformed upstream responses cannot cause memory pressure or UI stuttering.
 */
object BoundedHttpReader {
    const val WEATHER_MAX_BYTES = 64 * 1024          // 64 KB
    const val NOMINATIM_MAX_BYTES = 128 * 1024       // 128 KB
    const val VIN_DECODER_MAX_BYTES = 256 * 1024     // 256 KB
    const val OVERPASS_MAX_BYTES = 512 * 1024        // 512 KB
    const val GITHUB_RELEASE_MAX_BYTES = 512 * 1024  // 512 KB
    const val AUDIO_CATALOG_MAX_BYTES = 2 * 1024 * 1024 // 2 MB

    /**
     * Reads up to [maxBytes] from [input]. Returns `null` if the stream exceeds [maxBytes].
     */
    fun readBoundedUtf8(input: InputStream, maxBytes: Int): String? {
        require(maxBytes > 0) { "maxBytes must be positive" }
        val out = ByteArrayOutputStream(minOf(maxBytes, 8 * 1024))
        val buffer = ByteArray(8 * 1024)
        var totalRead = 0
        while (true) {
            val remaining = (maxBytes - totalRead) + 1
            val toRead = minOf(buffer.size, remaining)
            val count = input.read(buffer, 0, toRead)
            if (count == -1) break
            totalRead += count
            if (totalRead > maxBytes) {
                return null
            }
            out.write(buffer, 0, count)
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    /**
     * Reads an OkHttp [ResponseBody] with a strict [maxBytes] cap, rejecting oversized
     * `Content-Length` headers early before allocating memory.
     */
    fun readBoundedUtf8(body: ResponseBody?, maxBytes: Int): String? {
        if (body == null) return null
        val declaredLen = body.contentLength()
        if (declaredLen > maxBytes.toLong()) {
            return null
        }
        return body.byteStream().use { stream ->
            readBoundedUtf8(stream, maxBytes)
        }
    }
}
