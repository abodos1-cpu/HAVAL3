package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.advisor.SmartAdviceCategory
import com.example.data.ai.VehicleSmartAdvisorService
import com.example.data.audio.AthkarVoicePlayer
import com.example.data.audio.isSafeAudioStreamUrl
import com.example.data.audio.isSafeLocalAudioUri
import com.example.data.update.ApkInstallStatusBus
import com.example.data.update.ApkInstallStatusReceiver
import com.example.data.update.AppUpdateChecker
import com.example.data.update.AppUpdateInstaller
import com.example.data.update.UpdateCheckState
import com.example.ui.components.isAllowedWebMapNavigation
import com.example.ui.components.isAllowedWebMapOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        val updatesDir = java.io.File(context.filesDir, "updates").apply { mkdirs() }
        val dummyApk = java.io.File(updatesDir, "car-launcher.apk").apply {
            writeText("PK\u0003\u0004dummy-apk")
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            dummyApk
        )
        assertTrue(uri.toString().contains("apk_files/car-launcher.apk"))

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

        // Spoofed/mismatched action broadcast must be ignored
        val spoofIntent = Intent("com.evil.SPOOFED_ACTION").apply {
            putExtra("spoof_marker", "untrusted_payload")
        }
        receiver.onReceive(context, spoofIntent)
        assertTrue(
            ApkInstallStatusBus.events.replayCache.none {
                it.getStringExtra("spoof_marker") == "untrusted_payload"
            }
        )
    }

    @Test
    fun webMapConfinementAudioSchemesAndInstallerFileGuardsWork() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // WebView origin and navigation confinement
        assertTrue(isAllowedWebMapOrigin("https://localhost"))
        assertTrue(isAllowedWebMapOrigin("https://localhost/"))
        assertFalse(isAllowedWebMapOrigin("http://localhost"))
        assertFalse(isAllowedWebMapOrigin("https://localhost:8080"))
        assertFalse(isAllowedWebMapOrigin("https://evil.com"))
        assertFalse(isAllowedWebMapOrigin("file:///"))

        assertTrue(isAllowedWebMapNavigation(Uri.parse("https://localhost/index.html")))
        assertFalse(isAllowedWebMapNavigation(Uri.parse("https://evil.example/phish")))
        assertFalse(isAllowedWebMapNavigation(Uri.parse("file:///etc/passwd")))
        assertFalse(isAllowedWebMapNavigation(Uri.parse("javascript:alert(1)")))

        // Audio HTTPS & URI scheme validation
        assertTrue(isSafeAudioStreamUrl("https://backup.qurango.net/radio/makkah"))
        assertFalse(isSafeAudioStreamUrl("http://insecure.example/stream.mp3"))
        assertFalse(isSafeAudioStreamUrl("file:///sdcard/evil.mp3"))
        assertFalse(isSafeAudioStreamUrl("https://example.com/a b.mp3"))

        assertTrue(isSafeLocalAudioUri(Uri.parse("content://media/external/audio/media/42")))
        assertTrue(isSafeLocalAudioUri(Uri.parse("android.resource://com.example/raw/bell")))
        assertFalse(isSafeLocalAudioUri(Uri.parse("file:///data/data/com.example/files/secret")))
        assertFalse(isSafeLocalAudioUri(Uri.parse("http://example.com/audio.mp3")))

        // APK filename sanitization & file:// prompt intent rejection
        assertEquals("car-launcher-v3.4.apk", AppUpdateInstaller.sanitizeExportFileName("../../car-launcher-v3.4"))
        assertEquals("update_1.apk", AppUpdateInstaller.sanitizeExportFileName("../evil dir/update?1.apk"))

        val unsafePrompt = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("file:///sdcard/Download/fake.apk"), AppUpdateInstaller.APK_MIME_TYPE)
        }
        assertFalse(AppUpdateInstaller.isSafePackageInstallerPromptIntent(context, unsafePrompt))
    }

    @Test
    fun smartAdvisorJsonParsingAndAthkarDebounceWork() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val validJson = """
            {
              "titleAr": "حافظ على زيت القير",
              "categoryId": "maintenance",
              "shortBannerAr": "تبديل زيت قير H9 كل 60 ألف كم يمنع الحرارة",
              "fullBodyAr": "تفاصيل الصيانة الوقائية لناقل الحركة ZF 8HP.",
              "actionHintAr": "افحص مستوى الزيت",
              "isWarning": true
            }
        """.trimIndent()

        val parsed = VehicleSmartAdvisorService.parseStructuredAdviceJson(validJson, "gemini-4-hydrogen")
        assertEquals("حافظ على زيت القير", parsed.titleAr)
        assertEquals(SmartAdviceCategory.MAINTENANCE, parsed.category)
        assertTrue(parsed.isWarning)
        assertTrue(parsed.isAiGenerated)
        assertEquals("gemini-4-hydrogen", parsed.modelTag)

        var threwOnEmpty = false
        try {
            VehicleSmartAdvisorService.parseStructuredAdviceJson(
                """{"titleAr":"","shortBannerAr":"x","fullBodyAr":"y"}""",
                "gemini-4-hydrogen"
            )
        } catch (_: IllegalArgumentException) {
            threwOnEmpty = true
        }
        assertTrue(threwOnEmpty)

        val player = AthkarVoicePlayer(
            context = context,
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined),
            onSpeechDuckActive = {}
        )
        assertTrue(player.shouldAcceptTrigger("screen_power_on", nowElapsedMs = 5_000L))
        assertFalse(player.shouldAcceptTrigger("screen_power_on", nowElapsedMs = 5_500L))
        assertTrue(player.shouldAcceptTrigger("screen_power_off", nowElapsedMs = 5_600L))
        assertTrue(player.shouldAcceptTrigger("screen_power_off", nowElapsedMs = 7_000L))
        player.release()
    }

    @Test
    fun homeExitAndScreenPowerRawAudioAssetsAndPlayerQueueWork() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Verify exact raw resource mapping for Home Exit Athkar vs Screen Power Athkar
        assertEquals(
            R.raw.athkar_exit_home_clip,
            com.example.data.audio.resolveAthkarRawRes(
                com.example.data.advisor.AthkarKind.EXIT_HOME,
                com.example.data.advisor.SmartVehicleLibrary.ATHKAR_EXIT_HOME_TEXT
            )
        )
        assertEquals(
            R.raw.athkar_screen_power_clip,
            com.example.data.audio.resolveAthkarRawRes(
                com.example.data.advisor.AthkarKind.SCREEN_POWER,
                com.example.data.advisor.SmartVehicleLibrary.ATHKAR_SCREEN_POWER_TEXT
            )
        )
        assertEquals(
            R.raw.athkar_exit_home_clip,
            com.example.data.audio.resolveAthkarRawRes(
                null,
                com.example.data.advisor.SmartVehicleLibrary.ATHKAR_EXIT_HOME_TEXT
            )
        )
        assertEquals(
            R.raw.athkar_screen_power_clip,
            com.example.data.audio.resolveAthkarRawRes(
                null,
                com.example.data.advisor.SmartVehicleLibrary.ATHKAR_SCREEN_POWER_TEXT
            )
        )

        // 2. Verify all 4 bundled Sheikh MP3 resources open cleanly via Android Resources with valid audio bytes
        val expectedRawClips = listOf(
            R.raw.athkar_exit_home_clip to 200_000L,
            R.raw.athkar_screen_power_clip to 50_000L,
            R.raw.athkar_riding_clip to 200_000L,
            R.raw.athkar_travel_clip to 200_000L
        )
        for ((resId, minBytes) in expectedRawClips) {
            val afd = context.resources.openRawResourceFd(resId)
            assertTrue("Expected non-null AssetFileDescriptor for raw resource $resId", afd != null)
            afd.use { descriptor ->
                assertTrue(
                    "Expected audio clip $resId length >= $minBytes bytes, got ${descriptor.length}",
                    descriptor.length >= minBytes
                )
            }
        }

        // 3. Verify AthkarVoicePlayer handles queued EXIT_HOME after SCREEN_POWER cleanly without crash
        val job = kotlinx.coroutines.SupervisorJob()
        val testScope = kotlinx.coroutines.CoroutineScope(job + kotlinx.coroutines.Dispatchers.Default)
        val player = AthkarVoicePlayer(
            context = context,
            scope = testScope,
            onSpeechDuckActive = {}
        )
        player.speakArabic(
            text = com.example.data.advisor.SmartVehicleLibrary.ATHKAR_SCREEN_POWER_TEXT,
            triggerKey = "startup_screen_power",
            debounceMs = 0L,
            athkarKind = com.example.data.advisor.AthkarKind.SCREEN_POWER,
            queueIfBusy = true
        )
        player.speakArabic(
            text = com.example.data.advisor.SmartVehicleLibrary.ATHKAR_EXIT_HOME_TEXT,
            triggerKey = "exit_home_delayed_gps",
            debounceMs = 0L,
            athkarKind = com.example.data.advisor.AthkarKind.EXIT_HOME,
            queueIfBusy = true
        )
        player.stopPlayback()
        assertFalse(player.isCurrentlyPlaying())
        assertEquals(0, player.pendingQueueSize())
        player.release()
        job.cancel()
    }

    @Test
    fun roadHazardShareableJsonAndVoiceFormattingWork() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val camera = com.example.data.telemetry.RoadHazardPoint(
            id = "cam_1",
            type = com.example.data.telemetry.RoadHazardType.SPEED_CAMERA,
            labelAr = "كاميرا / ساهر",
            latitude = 24.7100,
            longitude = 46.6700,
            bearingDeg = 15f,
            bidirectional = false,
            speedLimitKmh = 100,
            streetHintAr = "طريق الملك فهد",
            savedAtMillis = 123_456L
        )
        val bump = com.example.data.telemetry.RoadHazardPoint(
            id = "bump_1",
            type = com.example.data.telemetry.RoadHazardType.SPEED_BUMP,
            labelAr = "مطب قوي",
            latitude = 24.7200,
            longitude = 46.6800,
            bidirectional = true,
            savedAtMillis = 223_456L
        )

        val packJson = com.example.data.telemetry.RoadHazardRadarMath.buildShareablePackJson(listOf(camera, bump))
        val parsed = com.example.data.telemetry.RoadHazardRadarMath.deserializeHazards(packJson)
        assertEquals(2, parsed.size)
        assertEquals(com.example.data.telemetry.RoadHazardType.SPEED_CAMERA, parsed[0].type)
        assertEquals(100, parsed[0].speedLimitKmh)
        assertEquals("طريق الملك فهد", parsed[0].streetHintAr)
        assertTrue(parsed[1].bidirectional)

        val job = kotlinx.coroutines.SupervisorJob()
        val announcer = com.example.data.audio.RoadHazardVoiceAnnouncer(
            context = context,
            scope = kotlinx.coroutines.CoroutineScope(job + kotlinx.coroutines.Dispatchers.Unconfined),
            isAthkarBusy = { false },
            onSpeechDuckActive = {}
        )
        val spoken = announcer.buildSpokenAlertArabic(
            com.example.data.telemetry.ActiveRoadHazardAlert(
                hazard = camera,
                distanceMeters = 285,
                warningRadiusMeters = 500,
                isOverCameraLimit = true,
                shouldPlayAudioNow = true,
                alertEventToken = 1L
            )
        )
        assertTrue(spoken.contains("كاميرا سرعة 100"))
        assertTrue(spoken.contains("300 متر"))
        announcer.release()
        job.cancel()
    }

    @Test
    fun weatherSixHourJsonAndCopilotCommandJsonParsingWork() {
        // 1. Open-Meteo 6-hour JSON parsing (rain at +2h and strong wind at +3h)
        val rainJson = """
            {
              "current": {
                "temperature_2m": 30.2,
                "weather_code": 0,
                "wind_speed_10m": 10.4,
                "is_day": 1
              },
              "hourly": {
                "temperature_2m": [30.0, 29.0, 26.0, 25.0, 24.0, 24.0],
                "weather_code": [0, 2, 63, 61, 3, 2],
                "wind_speed_10m": [10.0, 14.0, 22.0, 20.0, 15.0, 12.0],
                "precipitation_probability": [5, 20, 75, 60, 20, 10]
              }
            }
        """.trimIndent()
        val parsedRain = com.example.data.weather.WeatherService.parseOpenMeteoWeatherJson(
            body = rainJson,
            cityNameAr = "الرياض",
            isFromGps = false
        )
        assertEquals(30, parsedRain.temperatureC)
        assertEquals(0, parsedRain.weatherCode)
        assertEquals(63, parsedRain.upcomingWeatherCode)
        assertEquals(75, parsedRain.maxPrecipitationProbability)
        assertTrue(
            "Expected 2-hour rain summary, got: ${parsedRain.upcomingShiftSummaryAr}",
            parsedRain.upcomingShiftSummaryAr?.contains("متوقع أمطار بعد ساعتين") == true
        )

        val windJson = """
            {
              "current": {
                "temperature_2m": 33.0,
                "weather_code": 1,
                "wind_speed_10m": 18.0,
                "is_day": 1
              },
              "hourly": {
                "temperature_2m": [33.0, 34.0, 35.0, 36.0, 35.0, 34.0],
                "weather_code": [1, 1, 2, 2, 1, 1],
                "wind_speed_10m": [18.0, 24.0, 31.0, 42.0, 30.0, 22.0],
                "precipitation_probability": [0, 0, 5, 5, 0, 0]
              }
            }
        """.trimIndent()
        val parsedWind = com.example.data.weather.WeatherService.parseOpenMeteoWeatherJson(
            body = windJson,
            cityNameAr = "الدمام",
            isFromGps = true
        )
        assertEquals(42, parsedWind.maxUpcomingWindKmh)
        assertTrue(
            "Expected dust/wind summary, got: ${parsedWind.upcomingShiftSummaryAr}",
            parsedWind.upcomingShiftSummaryAr?.contains("رياح قوية وغبار") == true
        )

        // 2. Gemini Structured Co-Pilot Command JSON parsing
        val navResp = VehicleSmartAdvisorService.parseStructuredCommandJson(
            rawJson = """{"replyAr":"جاري فتح الملاحة لأقرب محطة بنزين.","actionType":"NAVIGATE_MAPS","query":"أقرب محطة بنزين"}""",
            modelUsed = "gemini-4-hydrogen",
            userQuery = "أقرب محطة"
        )
        assertEquals(com.example.data.advisor.AdvisorActionType.NAVIGATE_MAPS, navResp.actionType)
        assertEquals("أقرب محطة بنزين", navResp.actionParams["query"])

        val callResp = VehicleSmartAdvisorService.parseStructuredCommandJson(
            rawJson = """{"replyAr":"تأكيد الاتصال بأبو محمد.","actionType":"CALL_CONTACT","contactName":"أبو محمد","phoneNumber":"0551234567"}""",
            modelUsed = "gemini-4-hydrogen",
            userQuery = "اتصل على أبو محمد"
        )
        assertEquals(com.example.data.advisor.AdvisorActionType.CALL_CONTACT, callResp.actionType)
        assertEquals("أبو محمد", callResp.actionParams["contactName"])
        assertEquals("0551234567", callResp.actionParams["phoneNumber"])

        val unknownResp = VehicleSmartAdvisorService.parseStructuredCommandJson(
            rawJson = """{"replyAr":"الوضع طبيعي وممتاز.","actionType":"UNKNOWN_ACTION"}""",
            modelUsed = "gemini-4-hydrogen",
            userQuery = "كيف السيارة؟"
        )
        assertEquals(com.example.data.advisor.AdvisorActionType.NONE, unknownResp.actionType)
    }

    @Test
    fun bundledPuckVoiceRawResourcesOpenCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clips = com.example.data.audio.PuckVoiceClip.entries
        assertEquals(6, clips.size)
        for (clip in clips) {
            val afd = context.resources.openRawResourceFd(clip.rawResId)
            assertTrue("Expected raw clip ${clip.rawName} to exist", afd != null)
            afd.use { descriptor ->
                assertTrue(
                    "Expected ${clip.rawName} size >= 20KB, got ${descriptor.length}",
                    descriptor.length >= 20_000L
                )
            }
        }
    }
}
