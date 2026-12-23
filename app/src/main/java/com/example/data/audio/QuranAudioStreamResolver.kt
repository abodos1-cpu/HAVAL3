package com.example.data.audio

import com.example.data.security.BoundedHttpReader
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

private val ARABIC_DIACRITICS_REGEX = Regex("[\u064B-\u065F\u0670\u0640]")
private val NATURAL_NUMBER_REGEX = Regex("\\d+")

private val POPULAR_SURAH_ORDER = listOf(
    18, 19, 36, 55, 56, 67, 78, 12, 14, 25, 31, 50, 1, 2, 3, 20, 21, 32, 39, 44, 53, 73, 75, 87
)

internal fun normalizeArabicSearchText(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
        .replace(ARABIC_DIACRITICS_REGEX, "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ٱ', 'ا')
        .replace('ة', 'ه')
        .replace('ى', 'ي')
        .lowercase()
        .trim()
}

internal fun encodeUrlPathSegments(relativePath: String): String {
    return relativePath
        .trimStart('/')
        .split('/')
        .filter { it.isNotEmpty() }
        .joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8")
                .replace("+", "%20")
                .replace("%28", "(")
                .replace("%29", ")")
        }
}

private fun naturalNumericSortKey(name: String): Pair<Int, String> {
    val firstNumber = NATURAL_NUMBER_REGEX.find(name)?.value?.toIntOrNull() ?: Int.MAX_VALUE
    return firstNumber to name.lowercase()
}

/**
 * Parses MP3Quran API v3 reciters JSON (`https://www.mp3quran.net/api/v3/reciters?language=ar`)
 * and returns ordered, validated HTTPS MP3 surah URLs for the matching reciter.
 */
internal fun parseMp3QuranReciterSurahUrls(
    jsonBody: String,
    queryAr: String,
    maxSurahs: Int = 36
): List<String> {
    if (jsonBody.isBlank() || queryAr.isBlank()) return emptyList()
    val queryTokens = normalizeArabicSearchText(queryAr)
        .split(Regex("\\s+"))
        .filter { it.length >= 2 }
    if (queryTokens.isEmpty()) return emptyList()

    return try {
        val root = JSONObject(jsonBody)
        val reciters = root.optJSONArray("reciters") ?: return emptyList()

        var bestServer: String? = null
        var bestSurahNums: List<Int> = emptyList()

        for (i in 0 until reciters.length()) {
            val reciter = reciters.optJSONObject(i) ?: continue
            val normalizedName = normalizeArabicSearchText(reciter.optString("name", ""))
            if (!queryTokens.all { token -> normalizedName.contains(token) }) continue

            val moshafs = reciter.optJSONArray("moshaf") ?: continue
            for (m in 0 until moshafs.length()) {
                val moshaf = moshafs.optJSONObject(m) ?: continue
                val rawServer = moshaf.optString("server", "").trim()
                val httpsServer = when {
                    rawServer.startsWith("https://", ignoreCase = true) -> rawServer
                    rawServer.startsWith("http://", ignoreCase = true) ->
                        "https://" + rawServer.removePrefix("http://")
                    else -> ""
                }.let { if (it.isNotEmpty() && !it.endsWith("/")) "$it/" else it }
                if (!isSafeAudioStreamUrl("${httpsServer}001.mp3")) continue

                val surahNums = moshaf.optString("surah_list", "")
                    .split(',')
                    .mapNotNull { it.trim().toIntOrNull() }
                    .filter { it in 1..114 }
                    .distinct()
                if (surahNums.size > bestSurahNums.size) {
                    bestServer = httpsServer
                    bestSurahNums = surahNums
                }
            }
        }

        val server = bestServer ?: return emptyList()
        if (bestSurahNums.isEmpty()) return emptyList()

        val priorityRank = POPULAR_SURAH_ORDER.withIndex().associate { it.value to it.index }
        val orderedSurahs = bestSurahNums.sortedWith(
            compareBy<Int> { priorityRank[it] ?: Int.MAX_VALUE }.thenBy { it }
        )

        orderedSurahs
            .take(maxSurahs.coerceAtLeast(1))
            .map { num -> "$server${num.toString().padStart(3, '0')}.mp3" }
            .filter { isSafeAudioStreamUrl(it) }
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Parses Archive.org item metadata JSON (`https://archive.org/metadata/<identifier>`)
 * and extracts naturally ordered HTTPS `.mp3` download URLs.
 */
internal fun parseArchiveOrgMp3Urls(
    identifier: String,
    metadataJson: String,
    filenameKeywords: List<String> = emptyList(),
    maxEpisodes: Int = 60
): List<String> {
    val cleanId = identifier.trim()
    if (cleanId.isEmpty() || cleanId.any(Char::isWhitespace) || metadataJson.isBlank()) {
        return emptyList()
    }
    val normalizedKeywords = filenameKeywords
        .map { normalizeArabicSearchText(it) }
        .filter { it.isNotEmpty() }

    return try {
        val root = JSONObject(metadataJson)
        val files = root.optJSONArray("files") ?: return emptyList()

        data class CandidateFile(val name: String, val title: String, val is64KbDerivative: Boolean)

        val allMp3s = mutableListOf<CandidateFile>()
        for (i in 0 until files.length()) {
            val fileObj = files.optJSONObject(i) ?: continue
            val name = fileObj.optString("name", "").trim()
            if (!name.endsWith(".mp3", ignoreCase = true)) continue
            if (name.startsWith("__MACOSX/", ignoreCase = true)) continue
            val title = fileObj.optString("title", "").trim()
            val format = fileObj.optString("format", "").trim()
            val is64Kb = name.endsWith("_64kb.mp3", ignoreCase = true) ||
                format.equals("64Kbps MP3", ignoreCase = true)
            allMp3s.add(CandidateFile(name = name, title = title, is64KbDerivative = is64Kb))
        }

        if (allMp3s.isEmpty()) return emptyList()

        // Prefer full-quality MP3s when both originals and _64kb derivatives exist.
        val preferredQuality = allMp3s.filterNot { it.is64KbDerivative }.ifEmpty { allMp3s }

        val selectedFiles = if (normalizedKeywords.isEmpty()) {
            preferredQuality
        } else {
            preferredQuality.filter { candidate ->
                val searchable = normalizeArabicSearchText("${candidate.name} ${candidate.title}")
                normalizedKeywords.any { kw -> searchable.contains(kw) }
            }
        }

        val safeId = encodeUrlPathSegments(cleanId)
        selectedFiles
            .sortedWith(compareBy<CandidateFile> { naturalNumericSortKey(it.name).first }
                .thenBy { naturalNumericSortKey(it.name).second })
            .take(maxEpisodes.coerceAtLeast(1))
            .mapNotNull { candidate ->
                val encodedFile = encodeUrlPathSegments(candidate.name)
                val fullUrl = "https://archive.org/download/$safeId/$encodedFile"
                fullUrl.takeIf { isSafeAudioStreamUrl(it) }
            }
            .distinct()
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Parses Archive.org Advanced Search JSON response and extracts audio item identifiers.
 */
internal fun parseArchiveOrgSearchIdentifiers(searchJson: String, maxItems: Int = 6): List<String> {
    if (searchJson.isBlank()) return emptyList()
    return try {
        val root = JSONObject(searchJson)
        val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        val ids = mutableListOf<String>()
        for (i in 0 until docs.length()) {
            val id = docs.optJSONObject(i)?.optString("identifier", "")?.trim().orEmpty()
            if (id.isNotEmpty() && !id.any(Char::isWhitespace)) {
                ids.add(id)
                if (ids.size >= maxItems) break
            }
        }
        ids.distinct()
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Resolves and caches verified HTTPS audio stream URLs for Quran reciters (MP3Quran v3 API)
 * and Islamic Seerah/Stories series (Internet Archive metadata & search APIs).
 */
class QuranAudioStreamResolver {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(9, TimeUnit.SECONDS)
            .build()
    }

    private val resolvedTrackUrlsCache = ConcurrentHashMap<String, List<String>>()
    @Volatile
    private var cachedMp3QuranRecitersJson: String? = null

    fun staticFallbackUrlsFor(track: AudioTrackItem): List<String> {
        return buildList {
            track.streamUrl?.takeIf { isSafeAudioStreamUrl(it) }?.let { add(it) }
            track.fallbackUrls.filter { isSafeAudioStreamUrl(it) }.forEach { add(it) }
        }.distinct()
    }

    suspend fun resolveCandidateUrls(
        track: AudioTrackItem,
        includeDynamicSources: Boolean = true
    ): List<String> = withContext(Dispatchers.IO) {
        val staticUrls = staticFallbackUrlsFor(track)
        if (!includeDynamicSources) return@withContext staticUrls

        resolvedTrackUrlsCache[track.id]?.let { cached ->
            if (cached.isNotEmpty()) return@withContext cached
        }

        val dynamicUrls = mutableListOf<String>()

        if (track.preferDynamicArchiveFirst) {
            if (track.preferArchiveSearchFirst && !track.archiveOrgSearchQuery.isNullOrBlank()) {
                dynamicUrls.addAll(fetchArchiveUrlsViaSearch(track.archiveOrgSearchQuery, maxCollections = 3))
            }
            if (dynamicUrls.isEmpty() && track.archiveOrgIdentifiers.isNotEmpty()) {
                for (identifier in track.archiveOrgIdentifiers) {
                    val found = fetchArchiveItemMp3Urls(identifier, track.archiveOrgFilenameKeywords)
                    if (found.isNotEmpty()) {
                        dynamicUrls.addAll(found)
                        break
                    }
                }
            }
            if (dynamicUrls.isEmpty() && !track.preferArchiveSearchFirst && !track.archiveOrgSearchQuery.isNullOrBlank()) {
                dynamicUrls.addAll(fetchArchiveUrlsViaSearch(track.archiveOrgSearchQuery, maxCollections = 3))
            }
        }

        if (dynamicUrls.isEmpty() && !track.mp3quranReciterQuery.isNullOrBlank()) {
            val recitersJson = fetchMp3QuranRecitersJson()
            if (!recitersJson.isNullOrBlank()) {
                dynamicUrls.addAll(parseMp3QuranReciterSurahUrls(recitersJson, track.mp3quranReciterQuery))
            }
        }

        val merged = if (track.preferDynamicArchiveFirst || track.isSeriesChannel) {
            (dynamicUrls + staticUrls).distinct()
        } else {
            (staticUrls + dynamicUrls).distinct()
        }

        if (dynamicUrls.isNotEmpty()) {
            resolvedTrackUrlsCache[track.id] = merged
        }
        merged
    }

    private fun fetchMp3QuranRecitersJson(): String? {
        cachedMp3QuranRecitersJson?.let { return it }
        val body = fetchBoundedHttpsJson("https://www.mp3quran.net/api/v3/reciters?language=ar")
        if (!body.isNullOrBlank()) {
            cachedMp3QuranRecitersJson = body
        }
        return body
    }

    private fun fetchArchiveItemMp3Urls(
        identifier: String,
        filenameKeywords: List<String>
    ): List<String> {
        val safeId = encodeUrlPathSegments(identifier)
        val metadataUrl = "https://archive.org/metadata/$safeId"
        val body = fetchBoundedHttpsJson(metadataUrl) ?: return emptyList()
        return parseArchiveOrgMp3Urls(
            identifier = identifier,
            metadataJson = body,
            filenameKeywords = filenameKeywords
        )
    }

    private fun fetchArchiveUrlsViaSearch(
        queryAr: String,
        maxCollections: Int = 3
    ): List<String> {
        val encodedQuery = URLEncoder.encode("($queryAr) AND mediatype:(audio)", "UTF-8")
        val searchUrl =
            "https://archive.org/advancedsearch.php?q=$encodedQuery&fl[]=identifier&sort[]=downloads+desc&rows=6&output=json"
        val searchJson = fetchBoundedHttpsJson(searchUrl) ?: return emptyList()
        val identifiers = parseArchiveOrgSearchIdentifiers(searchJson, maxItems = 6)
        val collected = mutableListOf<String>()
        var checked = 0
        for (id in identifiers) {
            if (checked >= maxCollections && collected.isNotEmpty()) break
            checked++
            val urls = fetchArchiveItemMp3Urls(id, filenameKeywords = emptyList())
            if (urls.isNotEmpty()) {
                collected.addAll(urls)
                if (collected.size >= 12) break
            }
        }
        return collected.distinct()
    }

    private fun fetchBoundedHttpsJson(url: String): String? {
        if (!isSafeAudioStreamUrl(url)) return null
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "HavalH9Cockpit/1.0 (Android)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                if (!response.request.url.isHttps) return null
                BoundedHttpReader.readBoundedUtf8(
                    response.body,
                    BoundedHttpReader.AUDIO_CATALOG_MAX_BYTES
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }
}
