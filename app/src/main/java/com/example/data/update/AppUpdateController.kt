package com.example.data.update

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

/**
 * Self-contained controller for in-app GitHub release checking, APK downloading,
 * signature verification, PackageInstaller session management, and fallback installation.
 */
class AppUpdateController(
    private val application: Application,
    private val scope: CoroutineScope,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val currentVersionCode: Int = BuildConfig.VERSION_CODE
) {
    private val checkStateFlow = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val checkState: StateFlow<UpdateCheckState> = checkStateFlow.asStateFlow()

    private val installStateFlow = MutableStateFlow<ApkInstallUiState>(ApkInstallUiState.Idle)
    val installState: StateFlow<ApkInstallUiState> = installStateFlow.asStateFlow()

    private val dismissedBannerTagFlow = MutableStateFlow<String?>(null)
    val dismissedBannerTag: StateFlow<String?> = dismissedBannerTagFlow.asStateFlow()

    private val apkStatusAction: String = "${application.packageName}.ACTION_APK_INSTALL_STATUS"
    private var installSessionWatchdogJob: Job? = null
    private var statusBusCollectorJob: Job? = null
    private var foregroundActivityRef: WeakReference<Activity>? = null

    fun startObservingInstallStatus() {
        if (statusBusCollectorJob?.isActive == true) return
        statusBusCollectorJob = scope.launch {
            ApkInstallStatusBus.events.collect { statusIntent ->
                onPackageInstallerStatusBroadcast(statusIntent)
            }
        }
    }

    fun checkForAppUpdates(silentIfError: Boolean = false) {
        if (checkStateFlow.value is UpdateCheckState.Checking) return
        if (!silentIfError) {
            checkStateFlow.value = UpdateCheckState.Checking
        }
        scope.launch {
            val result = AppUpdateChecker.checkLatestRelease(
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode
            )
            if (silentIfError && result is UpdateCheckState.Error && checkStateFlow.value is UpdateCheckState.Idle) {
                return@launch
            }
            checkStateFlow.value = result
        }
    }

    fun setForegroundActivity(activity: Activity?) {
        foregroundActivityRef = activity?.let(::WeakReference)
    }

    private fun resolveLaunchContext(): Context {
        val act = foregroundActivityRef?.get()
        return if (act != null && !act.isFinishing && !act.isDestroyed) {
            act
        } else {
            application
        }
    }

    fun triggerOneTapAppUpdate(
        preferredUrl: String? = null,
        checkFirstIfNeeded: Boolean = false
    ) {
        if (installStateFlow.value is ApkInstallUiState.Downloading) return
        val cachedReady = when (val cur = installStateFlow.value) {
            is ApkInstallUiState.NeedsInstallPermission -> cur.readyApk
            is ApkInstallUiState.Installing -> cur.readyApk
            else -> null
        }
        if (!checkFirstIfNeeded &&
            cachedReady != null &&
            cachedReady.apkFile.exists() &&
            cachedReady.apkFile.length() > 1_000_000L
        ) {
            val latestAvailableCode = (checkStateFlow.value as? UpdateCheckState.UpdateAvailable)?.latestVersionCode
            if (latestAvailableCode == null || cachedReady.versionCode >= latestAvailableCode) {
                launchReadyApkInstall(cachedReady)
                return
            }
        }

        scope.launch {
            var targetUrl = preferredUrl
            if (checkFirstIfNeeded && targetUrl == null) {
                checkStateFlow.value = UpdateCheckState.Checking
                val checked = AppUpdateChecker.checkLatestRelease(
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode
                )
                checkStateFlow.value = checked
                when (checked) {
                    is UpdateCheckState.UpdateAvailable -> {
                        if (cachedReady != null &&
                            cachedReady.apkFile.exists() &&
                            cachedReady.apkFile.length() > 1_000_000L &&
                            checked.latestVersionCode != null &&
                            cachedReady.versionCode >= checked.latestVersionCode
                        ) {
                            launchReadyApkInstall(cachedReady)
                            return@launch
                        }
                        targetUrl = checked.apkDownloadUrl
                    }
                    else -> {
                        if (installStateFlow.value is ApkInstallUiState.Failed) {
                            installStateFlow.value = ApkInstallUiState.Idle
                        }
                        return@launch
                    }
                }
            } else if (targetUrl == null) {
                targetUrl = (checkStateFlow.value as? UpdateCheckState.UpdateAvailable)?.apkDownloadUrl
                    ?: (checkStateFlow.value as? UpdateCheckState.UpToDate)?.apkDownloadUrl
            }

            installStateFlow.value = ApkInstallUiState.Downloading(0L, -1L)
            when (
                val result = AppUpdateChecker.downloadAndVerifyApk(
                    context = application,
                    preferredUrl = targetUrl,
                    onProgress = { downloaded, total ->
                        if (installStateFlow.value is ApkInstallUiState.Downloading) {
                            installStateFlow.value = ApkInstallUiState.Downloading(downloaded, total)
                        }
                    }
                )
            ) {
                is ApkDownloadResult.Failed -> {
                    installStateFlow.value = ApkInstallUiState.Failed(result.messageAr, readyApk = null)
                }
                is ApkDownloadResult.ReadyToInstall -> {
                    launchReadyApkInstall(result)
                }
            }
        }
    }

    fun launchReadyApkInstall(readyApk: ApkDownloadResult.ReadyToInstall) {
        if (!readyApk.isSignatureCompatible) {
            installSessionWatchdogJob?.cancel()
            scope.launch {
                val savedName = AppUpdateInstaller.exportApkToDownloads(
                    context = application,
                    apkFile = readyApk.apkFile,
                    displayFileName = "car-launcher-v${readyApk.versionName}-b${readyApk.versionCode}.apk"
                )
                val sigDetails = buildString {
                    append("تعارض في التوقيع الرقمي")
                    if (!readyApk.installedSigPrefix.isNullOrBlank() && !readyApk.archiveSigPrefix.isNullOrBlank()) {
                        append(" (المثبّت: ${readyApk.installedSigPrefix} ≠ التحديث: ${readyApk.archiveSigPrefix})")
                    }
                    append(". ")
                    if (savedName != null) {
                        append("تم حفظ ملف التحديث ($savedName) في مجلد التنزيلات (Downloads) — احذف النسخة الحالية مرة واحدة ثم ثبّته من التنزيلات، وبعدها تتثبت التحديثات القادمة تلقائياً بدون حذف.")
                    } else {
                        append("احذف النسخة الحالية مرة واحدة فقط ثم ثبّت النسخة الجديدة، وبعدها تتثبت التحديثات القادمة تلقائياً بدون حذف.")
                    }
                }
                installStateFlow.value = ApkInstallUiState.Failed(
                    messageAr = sigDetails,
                    readyApk = readyApk,
                    isSignatureConflict = true
                )
            }
            return
        }
        if (!AppUpdateInstaller.canRequestPackageInstalls(application)) {
            installStateFlow.value = ApkInstallUiState.NeedsInstallPermission(readyApk)
            return
        }
        installStateFlow.value = ApkInstallUiState.Installing(readyApk)
        installSessionWatchdogJob?.cancel()
        scope.launch {
            val sessionResult = AppUpdateInstaller.installViaPackageInstallerSession(
                context = application,
                apkFile = readyApk.apkFile,
                statusAction = apkStatusAction
            )
            if (sessionResult.isSuccess) {
                installSessionWatchdogJob?.cancel()
                installSessionWatchdogJob = scope.launch {
                    delay(5_000L)
                    val cur = installStateFlow.value
                    if (cur is ApkInstallUiState.Installing && cur.readyApk.apkFile == readyApk.apkFile) {
                        val fallback = AppUpdateInstaller.installViaFileProviderIntent(
                            context = application,
                            apkFile = readyApk.apkFile,
                            launchContext = resolveLaunchContext()
                        )
                        if (fallback.isFailure) {
                            installStateFlow.value = ApkInstallUiState.Failed(
                                messageAr = "تعذر فتح نافذة تثبيت التطبيق على الشاشة.",
                                readyApk = readyApk
                            )
                        }
                    }
                }
            } else {
                installSessionWatchdogJob?.cancel()
                val intentFallback = AppUpdateInstaller.installViaFileProviderIntent(
                    context = application,
                    apkFile = readyApk.apkFile,
                    launchContext = resolveLaunchContext()
                )
                if (intentFallback.isFailure) {
                    installStateFlow.value = ApkInstallUiState.Failed(
                        messageAr = "تعذر تشغيل مثبّت التطبيق على الشاشة: ${intentFallback.exceptionOrNull()?.localizedMessage ?: "خطأ غير معروف"}",
                        readyApk = readyApk
                    )
                }
            }
        }
    }

    fun installPendingApkViaSystemChooser(readyApk: ApkDownloadResult.ReadyToInstall) {
        installSessionWatchdogJob?.cancel()
        installStateFlow.value = ApkInstallUiState.Installing(readyApk)
        val res = AppUpdateInstaller.installViaFileProviderIntent(
            context = application,
            apkFile = readyApk.apkFile,
            launchContext = resolveLaunchContext()
        )
        if (res.isFailure) {
            installStateFlow.value = ApkInstallUiState.Failed(
                messageAr = "تعذر فتح المثبّت البديل: ${res.exceptionOrNull()?.localizedMessage ?: "خطأ"}",
                readyApk = readyApk
            )
        }
    }

    fun resumePendingInstallIfPermitted() {
        val pending = installStateFlow.value as? ApkInstallUiState.NeedsInstallPermission ?: return
        if (AppUpdateInstaller.canRequestPackageInstalls(application)) {
            launchReadyApkInstall(pending.readyApk)
        }
    }

    fun onPackageInstallerStatusBroadcast(intent: Intent) {
        installSessionWatchdogJob?.cancel()
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val currentApk = when (val cur = installStateFlow.value) {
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
                val safeConfirmIntent = confirmIntent?.takeIf {
                    AppUpdateInstaller.isSafePackageInstallerPromptIntent(application, it)
                }?.let { verified ->
                    Intent(verified).apply {
                        removeFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    }
                }
                if (safeConfirmIntent != null) {
                    val fgActivity = foregroundActivityRef?.get()?.takeUnless { it.isFinishing || it.isDestroyed }
                    val launched = if (fgActivity != null) {
                        runCatching { fgActivity.startActivity(Intent(safeConfirmIntent)) }
                    } else {
                        Result.failure(IllegalStateException("no_foreground_activity"))
                    }
                    val finalLaunched = if (launched.isSuccess) {
                        launched
                    } else {
                        val newTaskIntent = Intent(safeConfirmIntent).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { application.startActivity(newTaskIntent) }
                    }
                    if (finalLaunched.isFailure && currentApk != null) {
                        val fallback = AppUpdateInstaller.installViaFileProviderIntent(
                            context = application,
                            apkFile = currentApk.apkFile,
                            launchContext = resolveLaunchContext()
                        )
                        if (fallback.isFailure) {
                            installStateFlow.value = ApkInstallUiState.Failed(
                                messageAr = "تعذر فتح نافذة تأكيد التثبيت على الشاشة.",
                                readyApk = currentApk
                            )
                        }
                    }
                } else if (currentApk != null) {
                    val fallback = AppUpdateInstaller.installViaFileProviderIntent(
                        context = application,
                        apkFile = currentApk.apkFile,
                        launchContext = resolveLaunchContext()
                    )
                    if (fallback.isFailure) {
                        installStateFlow.value = ApkInstallUiState.Failed(
                            messageAr = "تعذر التحقق من نافذة التثبيت التلقائي على الشاشة.",
                            readyApk = currentApk
                        )
                    }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                installStateFlow.value = ApkInstallUiState.Success
            }

            else -> {
                val isConflict = AppUpdateInstaller.isSignatureConflictStatus(status, statusMessage)
                if (isConflict && currentApk != null) {
                    scope.launch {
                        val savedName = AppUpdateInstaller.exportApkToDownloads(
                            context = application,
                            apkFile = currentApk.apkFile,
                            displayFileName = "car-launcher-v${currentApk.versionName}-b${currentApk.versionCode}.apk"
                        )
                        val msg = if (savedName != null) {
                            "تعارض في التوقيع الرقمي: تم حفظ التحديث ($savedName) في مجلد التنزيلات (Downloads). احذف النسخة الحالية مرة واحدة ثم ثبّت الملف المحفوظ، وبعدها تتثبت التحديثات القادمة مباشرة بدون حذف."
                        } else {
                            AppUpdateInstaller.mapPackageInstallerStatusToMessageAr(status, statusMessage)
                        }
                        installStateFlow.value = ApkInstallUiState.Failed(
                            messageAr = msg,
                            readyApk = currentApk,
                            isSignatureConflict = true
                        )
                    }
                } else {
                    installStateFlow.value = ApkInstallUiState.Failed(
                        messageAr = AppUpdateInstaller.mapPackageInstallerStatusToMessageAr(status, statusMessage),
                        readyApk = currentApk,
                        isSignatureConflict = isConflict
                    )
                }
            }
        }
    }

    fun dismissHomeUpdateBanner() {
        val avail = checkStateFlow.value as? UpdateCheckState.UpdateAvailable
        if (avail != null) {
            dismissedBannerTagFlow.value = avail.releaseTag
        }
        val curInstall = installStateFlow.value
        if (curInstall is ApkInstallUiState.Failed || curInstall is ApkInstallUiState.Success) {
            installStateFlow.value = ApkInstallUiState.Idle
        }
    }

    fun release() {
        statusBusCollectorJob?.cancel()
        statusBusCollectorJob = null
        installSessionWatchdogJob?.cancel()
        installSessionWatchdogJob = null
        foregroundActivityRef = null
    }
}
