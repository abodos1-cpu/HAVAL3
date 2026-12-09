package com.example.data.update

import android.app.Activity
import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppUpdateInstaller {
    const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        val appPackageUri = Uri.parse("package:${context.packageName}")
        val needsNewTask = context !is Activity
        val primaryIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, appPackageUri).apply {
            if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(primaryIntent) }.isSuccess) {
            return true
        }
        val appDetailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appPackageUri).apply {
            if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(appDetailsIntent) }.isSuccess) {
            return true
        }
        val fallbackIntent = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
            if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallbackIntent) }.isSuccess
    }

    suspend fun installViaPackageInstallerSession(
        context: Context,
        apkFile: File,
        statusAction: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(apkFile.exists() && apkFile.length() > 0L) {
                "ملف التحديث غير موجود"
            }
            val appContext = context.applicationContext
            val packageInstaller = appContext.packageManager.packageInstaller

            // Clean up any stale abandoned sessions owned by this app
            runCatching {
                packageInstaller.mySessions.forEach { sessionInfo ->
                    if (!sessionInfo.isActive) {
                        packageInstaller.abandonSession(sessionInfo.sessionId)
                    }
                }
            }

            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setAppPackageName(appContext.packageName)
                setSize(apkFile.length())
            }

            val sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)
            try {
                FileInputStream(apkFile).use { input ->
                    session.openWrite("car_launcher_update.apk", 0L, apkFile.length()).use { out ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                        session.fsync(out)
                    }
                }
                val callbackIntent = Intent(appContext, ApkInstallStatusReceiver::class.java).apply {
                    action = statusAction
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pendingIntent = PendingIntent.getBroadcast(
                    appContext,
                    sessionId,
                    callbackIntent,
                    flags
                )
                session.commit(pendingIntent.intentSender)
            } catch (t: Throwable) {
                runCatching { session.abandon() }
                throw t
            }
        }
    }

    @Suppress("DEPRECATION")
    fun installViaFileProviderIntent(
        context: Context,
        apkFile: File,
        launchContext: Context = context
    ): Result<Unit> {
        return runCatching {
            require(apkFile.exists() && apkFile.length() > 0L) {
                "ملف التحديث غير موجود في الذاكرة المؤقتة"
            }
            val appContext = context.applicationContext
            val authority = "${appContext.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(appContext, authority, apkFile)
            val uriClipData = ClipData.newRawUri("car-launcher.apk", contentUri)

            fun buildViewIntent(newTask: Boolean): Intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                clipData = uriClipData
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (newTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            if (launchContext is Activity) {
                if (runCatching { launchContext.startActivity(buildViewIntent(newTask = false)) }.isSuccess) {
                    return@runCatching
                }
            }
            if (runCatching { appContext.startActivity(buildViewIntent(newTask = true)) }.isSuccess) {
                return@runCatching
            }

            fun buildLegacyIntent(newTask: Boolean): Intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = contentUri
                clipData = uriClipData
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (newTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            }

            if (launchContext is Activity) {
                if (runCatching { launchContext.startActivity(buildLegacyIntent(newTask = false)) }.isSuccess) {
                    return@runCatching
                }
            }
            appContext.startActivity(buildLegacyIntent(newTask = true))
        }
    }

    fun mapPackageInstallerStatusToMessageAr(status: Int, rawMessage: String?): String {
        val msgLower = rawMessage.orEmpty().lowercase()
        return when {
            status == PackageInstaller.STATUS_FAILURE_CONFLICT ||
                msgLower.contains("signatures do not match") ||
                msgLower.contains("conflict") ->
                "تعارض في التوقيع الرقمي: النسخة المثبتة على الشاشة موقّعة بمفتاح مختلف عن نسخة GitHub. احذف التطبيق المثبت حالياً مرة واحدة فقط وثبّت النسخة الجديدة، وبعدها سيتثبت كل تحديث مباشرة بدون حذف."

            status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ||
                msgLower.contains("downgrade") ||
                msgLower.contains("version_downgrade") ->
                "إصدار التحديث أقدم من أو غير متوافق مع النسخة المثبتة حالياً على الشاشة (${rawMessage ?: "عدم توافق"})."

            status == PackageInstaller.STATUS_FAILURE_INVALID ->
                "ملف التحديث المحمّل غير مكتمل أو تالف. أعد تحميل التحديث مرة أخرى."

            status == PackageInstaller.STATUS_FAILURE_STORAGE ->
                "مساحة التخزين في شاشة السيارة غير كافية لتثبيت التحديث."

            status == PackageInstaller.STATUS_FAILURE_ABORTED ->
                "تم إلغاء تثبيت التحديث من قِبل النظام أو المستخدم."

            else ->
                "تعذر التثبيت المباشر (${rawMessage ?: "رمز $status"}). جرّب زر (المثبّت البديل) أدناه."
        }
    }
}
