package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.update.ApkDownloadResult
import com.example.data.update.AppUpdateChecker
import com.example.data.update.AppUpdateInstaller
import com.example.data.update.UpdateCheckState
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private sealed interface ApkInstallUiState {
    data object Idle : ApkInstallUiState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : ApkInstallUiState
    data class NeedsInstallPermission(val readyApk: ApkDownloadResult.ReadyToInstall) : ApkInstallUiState
    data class Installing(val readyApk: ApkDownloadResult.ReadyToInstall) : ApkInstallUiState
    data object Success : ApkInstallUiState
    data class Failed(
        val messageAr: String,
        val readyApk: ApkDownloadResult.ReadyToInstall? = null
    ) : ApkInstallUiState
}

@Composable
fun AppUpdateCard(
    cardGlassColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val scope = rememberCoroutineScope()

    var updateState by remember { mutableStateOf<UpdateCheckState>(UpdateCheckState.Idle) }
    var installUiState by remember { mutableStateOf<ApkInstallUiState>(ApkInstallUiState.Idle) }
    val statusAction = remember(context) { "${context.packageName}.ACTION_APK_INSTALL_STATUS" }

    val installedSigPrefix = remember(context) { AppUpdateChecker.getInstalledSigningSha256Prefix(context) }
    val hasMatchingSignature = remember(installedSigPrefix) {
        AppUpdateChecker.isMatchingExpectedSignature(installedSigPrefix)
    }

    fun launchInstallFlow(readyApk: ApkDownloadResult.ReadyToInstall) {
        if (!AppUpdateInstaller.canRequestPackageInstalls(context)) {
            installUiState = ApkInstallUiState.NeedsInstallPermission(readyApk)
            return
        }
        installUiState = ApkInstallUiState.Installing(readyApk)
        scope.launch {
            val sessionResult = AppUpdateInstaller.installViaPackageInstallerSession(
                context = context,
                apkFile = readyApk.apkFile,
                statusAction = statusAction
            )
            if (sessionResult.isFailure) {
                val intentFallback = AppUpdateInstaller.installViaFileProviderIntent(context, readyApk.apkFile)
                if (intentFallback.isFailure) {
                    installUiState = ApkInstallUiState.Failed(
                        messageAr = "تعذر تشغيل مثبّت التطبيق على الشاشة: ${intentFallback.exceptionOrNull()?.localizedMessage ?: "خطأ غير معروف"}",
                        readyApk = readyApk
                    )
                }
            }
        }
    }

    fun startDirectDownloadAndInstall(url: String?) {
        if (installUiState is ApkInstallUiState.Downloading) return
        installUiState = ApkInstallUiState.Downloading(0L, -1L)
        scope.launch {
            when (
                val result = AppUpdateChecker.downloadAndVerifyApk(
                    context = context,
                    preferredUrl = url,
                    onProgress = { downloaded, total ->
                        scope.launch(Dispatchers.Main.immediate) {
                            if (installUiState is ApkInstallUiState.Downloading) {
                                installUiState = ApkInstallUiState.Downloading(downloaded, total)
                            }
                        }
                    }
                )
            ) {
                is ApkDownloadResult.Failed -> {
                    installUiState = ApkInstallUiState.Failed(result.messageAr, readyApk = null)
                }
                is ApkDownloadResult.ReadyToInstall -> {
                    launchInstallFlow(result)
                }
            }
        }
    }

    // Listen to Android PackageInstaller session broadcasts cleanly while card is visible
    DisposableEffect(context, statusAction) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                val currentApk = when (val cur = installUiState) {
                    is ApkInstallUiState.Installing -> cur.readyApk
                    is ApkInstallUiState.NeedsInstallPermission -> cur.readyApk
                    is ApkInstallUiState.Failed -> cur.readyApk
                    else -> null
                }

                when (status) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        val confirmIntent = IntentCompat.getParcelableExtra(
                            intent,
                            Intent.EXTRA_INTENT,
                            Intent::class.java
                        )
                        if (confirmIntent != null) {
                            confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            val launched = runCatching { ctx.startActivity(confirmIntent) }
                            if (launched.isFailure && currentApk != null) {
                                val fallback = AppUpdateInstaller.installViaFileProviderIntent(ctx, currentApk.apkFile)
                                if (fallback.isFailure) {
                                    installUiState = ApkInstallUiState.Failed(
                                        messageAr = "تعذر فتح نافذة تأكيد التثبيت على الشاشة.",
                                        readyApk = currentApk
                                    )
                                }
                            }
                        } else if (currentApk != null) {
                            AppUpdateInstaller.installViaFileProviderIntent(ctx, currentApk.apkFile)
                        }
                    }

                    PackageInstaller.STATUS_SUCCESS -> {
                        installUiState = ApkInstallUiState.Success
                    }

                    else -> {
                        installUiState = ApkInstallUiState.Failed(
                            messageAr = AppUpdateInstaller.mapPackageInstallerStatusToMessageAr(status, statusMessage),
                            readyApk = currentApk
                        )
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(statusAction),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // Resume install automatically if user just returned after enabling "Install unknown apps"
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val pending = installUiState as? ApkInstallUiState.NeedsInstallPermission
                if (pending != null && AppUpdateInstaller.canRequestPackageInstalls(context)) {
                    launchInstallFlow(pending.readyApk)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Surface(
        color = cardGlassColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.50f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_update_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = accent.primary
                    )
                    Text(
                        text = "التحديث التلقائي للتطبيق (بدون حذف)",
                        style = MaterialTheme.typography.titleMedium,
                        color = textColors.heading
                    )
                }

                Surface(
                    color = accent.primarySoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Text(
                text = "يفحص مستودع GitHub (${AppUpdateChecker.GITHUB_OWNER}/${AppUpdateChecker.GITHUB_REPO})، ويحمّل ملف APK ويتحقق من سلامته داخل التطبيق، ثم يفتح مثبّت النظام مباشرة بدون أخطاء المتصفح.",
                style = MaterialTheme.typography.bodyMedium,
                color = textColors.secondary
            )

            Surface(
                color = if (hasMatchingSignature) StatusOptimal.copy(alpha = 0.12f) else StatusCaution.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (hasMatchingSignature) StatusOptimal.copy(alpha = 0.55f) else StatusCaution.copy(alpha = 0.70f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (hasMatchingSignature) {
                        "توقيع الحزمة متطابق (${installedSigPrefix}) — التحديثات القادمة تتثبت مباشرة بدون حذف ✓"
                    } else {
                        "تنبيه تعارض التوقيع: النسخة المثبتة حالياً توقيعها مختلف (${installedSigPrefix ?: "غير معروف"}) عن توقيع GitHub الموحد. إذا رفض النظام التحديث، احذف النسخة الحالية مرة واحدة فقط وثبّت الجديدة، وبعدها كل التحديثات القادمة ستتثبت تلقائياً بدون حذف."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasMatchingSignature) StatusOptimal else StatusCaution,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Permanent direct link box with copy + optional external browser fallback
            Surface(
                color = CockpitCardElevated.copy(alpha = 0.85f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CockpitOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "رابط التحديث المباشر الدائم:",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColors.secondary
                        )
                        Text(
                            text = AppUpdateChecker.DIRECT_LATEST_APK_URL,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = accent.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                copyUrlToClipboard(context, AppUpdateChecker.DIRECT_LATEST_APK_URL)
                                Toast.makeText(context, "تم نسخ رابط التحديث المباشر ✓", Toast.LENGTH_SHORT).show()
                            }
                            .testTag("copy_update_link_button"),
                        color = accent.primarySoft,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "نسخ رابط التحديث",
                                tint = accent.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "نسخ",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent.primary
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                openExternalBrowserUrl(context, AppUpdateChecker.RELEASES_PAGE_URL)
                            }
                            .testTag("open_releases_browser_button"),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = "فتح صفحة الإصدارات في المتصفح",
                                tint = textColors.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // GitHub check status banner
            when (val state = updateState) {
                UpdateCheckState.Idle -> Unit

                UpdateCheckState.Checking -> {
                    Surface(
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = accent.primary,
                                strokeWidth = 2.4.dp
                            )
                            Text(
                                text = "جارٍ التحقق من أحدث إصدار في GitHub...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColors.primary
                            )
                        }
                    }
                }

                is UpdateCheckState.UpdateAvailable -> {
                    Surface(
                        color = StatusOptimal.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, StatusOptimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_available_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "يتوفر تحديث جديد: v${state.latestVersionName}" +
                                    (state.latestVersionCode?.let { " (#$it)" } ?: ""),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = StatusOptimal
                            )
                            if (state.releaseNotes.isNotBlank()) {
                                Text(
                                    text = state.releaseNotes,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = textColors.primary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = installUiState !is ApkInstallUiState.Downloading) {
                                        startDirectDownloadAndInstall(state.apkDownloadUrl)
                                    }
                                    .testTag("download_update_apk_button"),
                                color = StatusOptimal,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDownload,
                                        contentDescription = "تنزيل وتثبيت التحديث",
                                        tint = ObsidianBlack,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "تنزيل وتثبيت التحديث الآن",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = ObsidianBlack
                                    )
                                }
                            }
                        }
                    }
                }

                is UpdateCheckState.UpToDate -> {
                    Surface(
                        color = accent.primarySoft,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_uptodate_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StatusOptimal,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "لديك أحدث إصدار متاح (${state.latestTag}).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColors.primary
                            )
                        }
                    }
                }

                is UpdateCheckState.NoReleasesYet -> {
                    Surface(
                        color = StatusCaution.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCaution),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لم يُنشر إصدار في GitHub Releases بعد. بعد رفع التحديث القادم على GitHub سيصبح التحديث التلقائي متاحاً هنا مباشرة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.primary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is UpdateCheckState.Error -> {
                    Surface(
                        color = StatusCritical.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCritical),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.messageAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.primary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // In-app APK download & PackageInstaller feedback panel
            when (val dlState = installUiState) {
                ApkInstallUiState.Idle -> Unit

                is ApkInstallUiState.Downloading -> {
                    val fraction = if (dlState.totalBytes > 0L) {
                        (dlState.downloadedBytes.toFloat() / dlState.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                    val downloadedMb = dlState.downloadedBytes / (1024f * 1024f)
                    val totalMb = if (dlState.totalBytes > 0L) dlState.totalBytes / (1024f * 1024f) else null

                    Surface(
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apk_download_progress_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "جارٍ تنزيل ملف التحديث والتحقق منه...",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = textColors.heading
                                )
                                Text(
                                    text = if (fraction != null && totalMb != null) {
                                        String.format(
                                            Locale.US,
                                            "%d%% (%.1f / %.1f MB)",
                                            (fraction * 100).toInt(),
                                            downloadedMb,
                                            totalMb
                                        )
                                    } else {
                                        String.format(Locale.US, "%.1f MB", downloadedMb)
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = accent.primary
                                )
                            }
                            if (fraction != null) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    color = accent.primary,
                                    trackColor = CockpitOutline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = accent.primary,
                                    trackColor = CockpitOutline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }

                is ApkInstallUiState.NeedsInstallPermission -> {
                    Surface(
                        color = StatusCaution.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, StatusCaution),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apk_install_permission_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "تم تنزيل التحديث بنجاح (v${dlState.readyApk.versionName} #${dlState.readyApk.versionCode}). فعّل إذن (تثبيت التطبيقات غير المعروفة) لهذا التطبيق مرة واحدة وسيبدأ التثبيت تلقائياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = textColors.primary
                            )
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        AppUpdateInstaller.openUnknownSourcesSettings(context)
                                    }
                                    .testTag("grant_install_permission_button"),
                                color = StatusCaution,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Security,
                                        contentDescription = "فتح إعدادات إذن التثبيت",
                                        tint = ObsidianBlack,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "منح إذن التثبيت من الإعدادات",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = ObsidianBlack
                                    )
                                }
                            }
                        }
                    }
                }

                is ApkInstallUiState.Installing -> {
                    Surface(
                        color = accent.primarySoft,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = accent.primary,
                                    strokeWidth = 2.4.dp
                                )
                                Text(
                                    text = "تم التحقق من حزمة APK (v${dlState.readyApk.versionName} #${dlState.readyApk.versionCode}) — وافق على نافذة التثبيت الظاهرة...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textColors.primary
                                )
                            }
                            if (!dlState.readyApk.isSignatureCompatible) {
                                Text(
                                    text = "ملاحظة: توقيع التحديث (${dlState.readyApk.archiveSigPrefix}) يختلف عن النسخة المثبتة (${dlState.readyApk.installedSigPrefix}).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusCaution
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val res = AppUpdateInstaller.installViaFileProviderIntent(context, dlState.readyApk.apkFile)
                                        if (res.isFailure) {
                                            installUiState = ApkInstallUiState.Failed(
                                                messageAr = "تعذر فتح المثبّت البديل: ${res.exceptionOrNull()?.localizedMessage ?: "خطأ"}",
                                                readyApk = dlState.readyApk
                                            )
                                        }
                                    },
                                color = CockpitCardElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CockpitOutline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.InstallMobile,
                                        contentDescription = "فتح بالمثبّت البديل",
                                        tint = accent.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "لم تظهر نافذة التثبيت؟ اضغط لفتح المثبّت البديل",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = textColors.primary
                                    )
                                }
                            }
                        }
                    }
                }

                ApkInstallUiState.Success -> {
                    Surface(
                        color = StatusOptimal.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusOptimal),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StatusOptimal,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "تم تثبيت التحديث بنجاح ✓",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = StatusOptimal
                            )
                        }
                    }
                }

                is ApkInstallUiState.Failed -> {
                    Surface(
                        color = StatusCritical.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCritical),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = dlState.messageAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColors.primary
                            )
                            if (dlState.readyApk != null) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            val fallback = AppUpdateInstaller.installViaFileProviderIntent(
                                                context,
                                                dlState.readyApk.apkFile
                                            )
                                            if (fallback.isFailure) {
                                                Toast.makeText(
                                                    context,
                                                    "تعذر تشغيل المثبّت على الشاشة",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                    color = CockpitCardElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.InstallMobile,
                                            contentDescription = "تثبيت بالمثبّت البديل",
                                            tint = accent.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "تثبيت عبر مثبّت النظام (FileProvider)",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = accent.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = updateState !is UpdateCheckState.Checking) {
                            updateState = UpdateCheckState.Checking
                            scope.launch {
                                updateState = AppUpdateChecker.checkLatestRelease(
                                    currentVersionName = BuildConfig.VERSION_NAME,
                                    currentVersionCode = BuildConfig.VERSION_CODE
                                )
                            }
                        }
                        .testTag("check_updates_button"),
                    color = accent.primary,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "التحقق من التحديثات",
                            tint = ObsidianBlack,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "التحقق من التحديثات",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ObsidianBlack
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = installUiState !is ApkInstallUiState.Downloading) {
                            val resolvedUrl = (updateState as? UpdateCheckState.UpdateAvailable)?.apkDownloadUrl
                                ?: (updateState as? UpdateCheckState.UpToDate)?.apkDownloadUrl
                                ?: AppUpdateChecker.DIRECT_LATEST_APK_URL
                            startDirectDownloadAndInstall(resolvedUrl)
                        }
                        .testTag("direct_apk_download_button"),
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = "تنزيل وتثبيت مباشر",
                            tint = accent.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تنزيل وتثبيت مباشر",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = textColors.primary
                        )
                    }
                }
            }
        }
    }
}

private fun openExternalBrowserUrl(context: Context, url: String) {
    val safeUrl = AppUpdateChecker.sanitizeRepoUrl(url) ?: AppUpdateChecker.RELEASES_PAGE_URL
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "تعذر فتح متصفح التحميل على الجهاز", Toast.LENGTH_SHORT).show()
    }
}

private fun copyUrlToClipboard(context: Context, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("car-launcher-update", url))
}
