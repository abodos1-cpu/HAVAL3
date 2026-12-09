package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.update.AppUpdateChecker
import com.example.data.update.UpdateCheckState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("car-launcher", appName)
    }

    @Test
    fun appUpdateReleaseJsonParsingWorks() {
        val newerReleaseJson = """
            {
              "tag_name": "v3.3-b16",
              "html_url": "https://github.com/abodos1-cpu/HAVAL3/releases/tag/v3.3-b16",
              "body": "تحديث جديد",
              "assets": [
                {
                  "name": "car-launcher.apk",
                  "browser_download_url": "https://github.com/abodos1-cpu/HAVAL3/releases/download/v3.3-b16/car-launcher.apk"
                }
              ]
            }
        """.trimIndent()
        val updateAvailable = AppUpdateChecker.parseReleaseJson(newerReleaseJson, "3.3", 15)
        assertTrue(updateAvailable is UpdateCheckState.UpdateAvailable)
        val avail = updateAvailable as UpdateCheckState.UpdateAvailable
        assertEquals(16, avail.latestVersionCode)
        assertEquals(
            "https://github.com/abodos1-cpu/HAVAL3/releases/download/v3.3-b16/car-launcher.apk",
            avail.apkDownloadUrl
        )

        val sameReleaseJson = """
            {
              "tag_name": "v3.3-b15",
              "html_url": "https://github.com/abodos1-cpu/HAVAL3/releases/tag/v3.3-b15",
              "assets": []
            }
        """.trimIndent()
        val upToDate = AppUpdateChecker.parseReleaseJson(sameReleaseJson, "3.3", 15)
        assertTrue(upToDate is UpdateCheckState.UpToDate)
    }

    @Test
    fun apkFileProviderUriAndInstallStatusReceiverWork() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updatesDir = java.io.File(context.cacheDir, "updates").apply { mkdirs() }
        val dummyApk = java.io.File(updatesDir, "car-launcher.apk").apply {
            writeText("PK\u0003\u0004dummy-apk")
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            dummyApk
        )
        assertTrue(uri.toString().contains("apk_updates/car-launcher.apk"))

        val receiver = com.example.data.update.ApkInstallStatusReceiver()
        val testIntent = android.content.Intent("${context.packageName}.ACTION_APK_INSTALL_STATUS").apply {
            putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_SUCCESS)
        }
        receiver.onReceive(context, testIntent)
        val emitted = com.example.data.update.ApkInstallStatusBus.events.replayCache.lastOrNull()
        assertEquals(
            android.content.pm.PackageInstaller.STATUS_SUCCESS,
            emitted?.getIntExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, -1)
        )
    }
}
