package com.example.data.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState

    data class UpToDate(
        val currentVersionName: String,
        val currentVersionCode: Int,
        val latestTag: String,
        val apkDownloadUrl: String,
        val releasePageUrl: String
    ) : UpdateCheckState

    data class UpdateAvailable(
        val currentVersionName: String,
        val currentVersionCode: Int,
        val latestVersionName: String,
        val latestVersionCode: Int?,
        val releaseTag: String,
        val releaseNotes: String,
        val apkDownloadUrl: String,
        val releasePageUrl: String
    ) : UpdateCheckState

    data class NoReleasesYet(
        val releasesPageUrl: String
    ) : UpdateCheckState

    data class Error(
        val messageAr: String
    ) : UpdateCheckState
}

object AppUpdateChecker {
    const val GITHUB_OWNER = "abodos1-cpu"
    const val GITHUB_REPO = "HAVAL3"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val DIRECT_LATEST_APK_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest/download/car-launcher.apk"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val EXPECTED_SIGNING_SHA256_PREFIX = "F0:75:A6:B4"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkLatestRelease(
        currentVersionName: String,
        currentVersionCode: Int
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "car-launcher-haval-h9")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext UpdateCheckState.NoReleasesYet(RELEASES_PAGE_URL)
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckState.Error(
                        "تعذر الاتصال بـ GitHub حالياً (رمز ${response.code}). تأكد من اتصال الإنترنت."
                    )
                }
                val rawBody = response.body?.string().orEmpty()
                if (rawBody.isBlank()) {
                    return@withContext UpdateCheckState.Error("استجابة فارغة من خادم التحديثات.")
                }

                parseReleaseJson(
                    rawJson = rawBody,
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode
                )
            }
        } catch (_: Exception) {
            UpdateCheckState.Error("تعذر فحص التحديثات. تحقق من اتصال الإنترنت في شاشة السيارة.")
        }
    }

    internal fun parseReleaseJson(
        rawJson: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): UpdateCheckState {
        val json = JSONObject(rawJson)
        val tagName = json.optString("tag_name", "").trim()
        val htmlUrl = sanitizeRepoUrl(json.optString("html_url", "")) ?: RELEASES_PAGE_URL
        val notes = json.optString("body", "").trim()

        var apkUrl: String? = null
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "")
                if (assetName.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = sanitizeRepoUrl(downloadUrl)
                    if (apkUrl != null) break
                }
            }
        }
        val resolvedApkUrl = apkUrl ?: DIRECT_LATEST_APK_URL

        val remoteCode = extractBuildCodeFromTag(tagName)
        val remoteVersionName = extractVersionNameFromTag(tagName).ifBlank { currentVersionName }

        val isNewer = when {
            remoteCode != null -> remoteCode > currentVersionCode
            else -> compareVersionNames(remoteVersionName, currentVersionName) > 0
        }

        return if (isNewer) {
            UpdateCheckState.UpdateAvailable(
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                latestVersionName = remoteVersionName,
                latestVersionCode = remoteCode,
                releaseTag = tagName.ifBlank { remoteVersionName },
                releaseNotes = notes,
                apkDownloadUrl = resolvedApkUrl,
                releasePageUrl = htmlUrl
            )
        } else {
            UpdateCheckState.UpToDate(
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                latestTag = tagName.ifBlank { "v$currentVersionName" },
                apkDownloadUrl = resolvedApkUrl,
                releasePageUrl = htmlUrl
            )
        }
    }

    internal fun extractBuildCodeFromTag(tag: String): Int? {
        val match = Regex("(?i)(?:-b|-c)(\\d+)$").find(tag.trim()) ?: return null
        return match.groupValues.getOrNull(1)?.toIntOrNull()
    }

    internal fun extractVersionNameFromTag(tag: String): String {
        return tag.trim()
            .removePrefix("v")
            .removePrefix("V")
            .replace(Regex("(?i)(?:-b|-c)\\d+$"), "")
            .trim()
    }

    internal fun compareVersionNames(remote: String, local: String): Int {
        val rParts = remote.split('.').mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val lParts = local.split('.').mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    internal fun sanitizeRepoUrl(url: String): String? {
        val trimmed = url.trim()
        return if (
            trimmed.startsWith("https://github.com/$GITHUB_OWNER/$GITHUB_REPO/") ||
            trimmed == "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
        ) {
            trimmed
        } else {
            null
        }
    }

    @Suppress("DEPRECATION")
    fun getInstalledSigningSha256Prefix(context: Context): String? {
        return try {
            val pm = context.packageManager
            val rawBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val sigs = signingInfo?.apkContentsSigners ?: signingInfo?.signingCertificateHistory
                sigs?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            }
            val bytes = rawBytes ?: return null
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            digest.take(4).joinToString(":") { b -> "%02X".format(b) }
        } catch (_: Exception) {
            null
        }
    }

    fun isMatchingExpectedSignature(prefix: String?): Boolean =
        prefix != null && prefix.equals(EXPECTED_SIGNING_SHA256_PREFIX, ignoreCase = true)
}
