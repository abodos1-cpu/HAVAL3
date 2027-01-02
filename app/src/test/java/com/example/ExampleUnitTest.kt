package com.example

import com.example.data.advisor.AthkarKind
import com.example.data.advisor.SmartAdviceCategory
import com.example.data.advisor.SmartAdviceItem
import com.example.data.advisor.SmartVehicleLibrary
import com.example.data.ai.VehicleAdvicePromptContext
import com.example.data.ai.VehicleSmartAdvisorService
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.UnknownException
import java.io.IOException
import java.net.SocketTimeoutException
import com.example.data.audio.VoiceCandidateInfo
import com.example.data.audio.defaultQuranStations
import com.example.data.audio.prepareAthkarSpeechText
import com.example.data.audio.selectPreferredMaleArabicVoiceName
import com.example.data.local.MaintenanceItemEntity
import com.example.data.phone.HeadUnitPhoneAppCategory
import com.example.data.phone.classifyHeadUnitPhonePackage
import com.example.data.phone.cleanDialablePhoneNumber
import com.example.data.phone.formatWhatsAppPhoneDigits
import com.example.data.phone.isObdOrAccessoryBluetoothName
import com.example.data.prayer.PrayerId
import com.example.data.prayer.PrayerTimesCalculator
import com.example.data.telemetry.TurnSignalState
import com.example.data.preferences.CockpitFontFamilyPreset
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.CockpitTextColorPreset
import com.example.data.preferences.DEFAULT_DOCK_TABS_ORDER
import com.example.data.preferences.DEFAULT_HOME_MIDDLE_WIDGETS_ORDER
import com.example.data.preferences.SpeedometerBarColorPreset
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.TopIconsAlignment
import com.example.data.preferences.VEHICLE_CATALOG_MODELS
import com.example.data.preferences.VehicleBrand
import com.example.data.preferences.VehicleColorOption
import com.example.data.preferences.WeatherEffectPreviewMode
import com.example.data.preferences.WeatherIconStyle
import com.example.data.preferences.WeatherScreenEffectStyle
import com.example.data.preferences.bringKeyToEnd
import com.example.data.preferences.buildVehicleDisplayName
import com.example.data.preferences.clampBarIconScale
import com.example.data.preferences.clampCompassScale
import com.example.data.preferences.clampFreeWidgetOffsetFrac
import com.example.data.preferences.clampMiddleWidgetScale
import com.example.data.preferences.clampMiniMapHeightFraction
import com.example.data.preferences.clampMiniMapWidthFraction
import com.example.data.preferences.moveOrderedKey
import com.example.data.preferences.normalizeOrderedKeys
import com.example.data.preferences.resolveDefaultMiddleWidgetPosition
import com.example.data.preferences.resolveModelsForBrand
import com.example.data.preferences.resolveVehicleModel
import com.example.data.preferences.resolveVehicleTurntableDrawables
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.resolveHudGlassColor
import com.example.data.apps.InstalledAppInfo
import com.example.data.apps.DeviceAppCategory
import com.example.data.apps.isLikelyNavigationPackageOrLabel
import com.example.data.apps.navigationAppPriorityScore
import com.example.data.apps.resolvePreferredNavigationDisplayName
import com.example.data.preferences.NAV_APP_BUILTIN_MAP
import com.example.data.preferences.dockAppKey
import com.example.data.preferences.isDockAppShortcutKey
import com.example.data.preferences.isValidDockAppPackage
import com.example.data.preferences.isValidDockEntryKey
import com.example.data.preferences.moveDockKeyToIndex
import com.example.data.preferences.normalizeDockKeys
import com.example.data.preferences.parseDockAppPackage
import com.example.data.preferences.swapDockKeys
import com.example.ui.components.shouldTriggerOverspeedAlert
import com.example.data.preferences.swapOrderedKeys
import com.example.data.telemetry.ObdAdapterType
import com.example.data.telemetry.OffRoadChecklistGroup
import com.example.data.telemetry.OffRoadTrailPoint
import com.example.data.telemetry.OffRoadWaypointPreset
import com.example.data.telemetry.SandExitReminderTracker
import com.example.data.telemetry.TireInfo
import com.example.data.telemetry.compassDirectionAr
import com.example.data.telemetry.detectObdAdapterProfile
import com.example.data.telemetry.formatCoordinatesCompact
import com.example.data.telemetry.inferSpeedLimitFromHighwayOrName
import com.example.data.telemetry.isLikelyObdDeviceName
import com.example.data.telemetry.isValidObdWifiHost
import com.example.data.telemetry.parseAtRvVoltage
import com.example.data.telemetry.parseControlModuleVoltage
import com.example.data.telemetry.parseElmHexBytes
import com.example.data.telemetry.parseEngineCoolantTempC
import com.example.data.telemetry.parseEngineRpm
import com.example.data.telemetry.parseFuelLevelPercent
import com.example.data.telemetry.parseGearboxTempC
import com.example.data.telemetry.parseOsmMaxSpeedKmh
import com.example.data.telemetry.parseTpmsQuadFrame
import com.example.data.telemetry.parseVehicleSpeedKmh
import com.example.data.telemetry.resolveEffectiveOsmSpeedLimit
import android.content.pm.PackageInstaller
import com.example.data.update.AppUpdateChecker
import com.example.data.update.AppUpdateInstaller
import com.example.ui.MaintenanceCardModel
import com.example.ui.MaintenanceStatusLevel
import com.example.ui.components.LiveMapStyleMode
import com.example.data.weather.WeatherUiState
import com.example.ui.components.EffectiveWeatherCondition
import com.example.ui.components.buildLiveGoogleTileMapHtml
import com.example.ui.components.clampCarPitchDeg
import com.example.ui.components.formatTripElapsedDuration
import com.example.ui.components.normalizeCarYawDeg
import com.example.ui.components.resolveCarDirectionLabelAr
import com.example.ui.components.resolveCarTurntableFrames
import com.example.ui.components.resolveEffectiveWeatherVisual
import com.example.ui.components.resolveNearestCarKeyframe
import com.example.ui.formatArabicWeekday
import com.example.ui.formatArabicWeekdayAndDate
import com.example.ui.formatNumericDate
import com.example.ui.theme.CockpitAccentTheme
import com.example.ui.theme.CockpitBackgroundScene
import com.example.ui.theme.ReadyThemePresets
import com.example.ui.theme.resolveCockpitAccentPalette
import com.example.ui.theme.resolveCockpitTextColors
import android.content.pm.ApplicationInfo
import com.example.data.security.BoundedHttpReader
import com.example.data.security.LogSanitizer
import com.example.ui.components.isAllowedWebMapTileUrl
import com.example.data.advisor.DocumentExpiryStatus
import com.example.data.advisor.TravelRestTracker
import com.example.data.advisor.VehicleDocumentType
import com.example.data.advisor.VehicleDocumentsEvaluator
import com.example.data.backup.CockpitBackupManager
import com.example.data.local.ServiceHistoryEntity
import com.example.data.telemetry.DtcSeverity
import com.example.data.telemetry.ObdDtcCatalog
import com.example.data.telemetry.OffRoadNavigationMath
import com.example.data.telemetry.TiltSafetyLevel
import com.example.ui.screens.SettingsCardKey
import com.example.ui.screens.SettingsSearchHelper
import java.io.ByteArrayInputStream
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun maintenanceConsumptionAndResetCalculationIsAccurate() {
        val currentOdometer = 42_500.0
        val oilItem = MaintenanceItemEntity(
            id = "engine_oil",
            titleAr = "زيت المحرك والفلتر",
            subtitleAr = "5W-30 تخليقي بالكامل",
            intervalKm = 10_000,
            lastServiceKm = 36_000.0,
            lastServiceDateMillis = 0L,
            sortOrder = 1
        )

        val driven = (currentOdometer - oilItem.lastServiceKm).coerceAtLeast(0.0)
        val remaining = (oilItem.intervalKm - driven).coerceAtLeast(0.0)
        val consumedPct = ((driven / oilItem.intervalKm.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        val remainingPct = (100 - consumedPct).coerceIn(0, 100)

        val card = MaintenanceCardModel(
            entity = oilItem,
            distanceDrivenKm = driven,
            remainingKm = remaining,
            consumedPercent = consumedPct,
            remainingPercent = remainingPct
        )

        assertEquals(6_500.0, card.distanceDrivenKm, 0.01)
        assertEquals(3_500.0, card.remainingKm, 0.01)
        assertEquals(65, card.consumedPercent)
        assertEquals(35, card.remainingPercent)
        assertEquals(MaintenanceStatusLevel.OPTIMAL, card.statusLevel)

        // Simulate Reset at currentOdometer
        val resetItem = oilItem.copy(lastServiceKm = currentOdometer)
        val resetDriven = (currentOdometer - resetItem.lastServiceKm).coerceAtLeast(0.0)
        val resetConsumed = ((resetDriven / resetItem.intervalKm.toDouble()) * 100.0).toInt()
        assertEquals(0, resetConsumed)
    }

    @Test
    fun compassDirectionAndSpeedometerSizeResolveCorrectly() {
        assertEquals("شمال", compassDirectionAr(0f))
        assertEquals("شمال", compassDirectionAr(355f))
        assertEquals("شمال شرق", compassDirectionAr(45f))
        assertEquals("شرق", compassDirectionAr(90f))
        assertEquals("جنوب", compassDirectionAr(180f))
        assertEquals("غرب", compassDirectionAr(270f))

        assertEquals(SpeedometerSize.SMALL, SpeedometerSize.fromId("small"))
        assertEquals(SpeedometerSize.MEDIUM, SpeedometerSize.fromId("medium"))
        assertEquals(SpeedometerSize.LARGE, SpeedometerSize.fromId("large"))
        assertEquals(SpeedometerSize.MEDIUM, SpeedometerSize.fromId("unknown"))

        assertEquals("بانتظار GPS", formatCoordinatesCompact(null, null))
        assertEquals("24.7136°N, 46.6753°E", formatCoordinatesCompact(24.7136, 46.6753))
        assertEquals("33.8688°S, 151.2093°W", formatCoordinatesCompact(-33.8688, -151.2093))

        assertEquals("01:01:05", formatTripElapsedDuration(3665L))
        assertEquals("00:00:00", formatTripElapsedDuration(-5L))
        assertEquals(SpeedometerBarColorPreset.NEON_CYAN, SpeedometerBarColorPreset.fromId("neon_cyan"))
        assertEquals(SpeedometerBarColorPreset.THEME_AUTO, SpeedometerBarColorPreset.fromId("invalid"))
        val themePrimary = CockpitAccentTheme.LUXURY_GOLD.primary
        assertEquals(themePrimary, SpeedometerBarColorPreset.THEME_AUTO.resolveColor(themePrimary))
    }

    @Test
    fun gpsRoadSpeedLimitParsingWorksForOsmAndArabicStreets() {
        assertEquals(120, parseOsmMaxSpeedKmh("120", "motorway"))
        assertEquals(80, parseOsmMaxSpeedKmh("80 km/h", "primary"))
        assertEquals(100, parseOsmMaxSpeedKmh("100;80", "trunk"))
        assertEquals(100, parseOsmMaxSpeedKmh("none", "trunk"))
        assertEquals(80, parseOsmMaxSpeedKmh("SA:primary", "primary"))
        assertEquals(100, parseOsmMaxSpeedKmh(null, "trunk"))
        assertEquals(40, parseOsmMaxSpeedKmh(null, "residential"))
        assertEquals(120, inferSpeedLimitFromHighwayOrName("طريق الملك فهد الدائري"))
        assertEquals(100, inferSpeedLimitFromHighwayOrName("طريق الخرج"))
        assertEquals(100, inferSpeedLimitFromHighwayOrName("طريق الأحمر"))
        assertEquals(100, inferSpeedLimitFromHighwayOrName("طريق الاحمر"))
        assertEquals(80, inferSpeedLimitFromHighwayOrName("طريق العروبة"))
        assertEquals(60, inferSpeedLimitFromHighwayOrName("شارع العليا"))
        assertEquals(40, inferSpeedLimitFromHighwayOrName("ممر داخلي بالحي"))

        // Verify stale OSM maxspeed=60 tags cannot downgrade known 100/120 highways or divided 80 km/h arterials
        assertEquals(
            100,
            resolveEffectiveOsmSpeedLimit(
                explicitSpeed = 60,
                isExplicitTag = true,
                highwayType = "primary",
                roadNameLimit = inferSpeedLimitFromHighwayOrName("طريق الخرج"),
                lanes = 3,
                isDivided = true,
                hasMajorRef = true,
                speedKmh = 95
            )
        )
        assertEquals(
            100,
            resolveEffectiveOsmSpeedLimit(
                explicitSpeed = 60,
                isExplicitTag = true,
                highwayType = "trunk",
                roadNameLimit = inferSpeedLimitFromHighwayOrName("طريق الأحمر"),
                lanes = 2,
                isDivided = true,
                hasMajorRef = false,
                speedKmh = 92
            )
        )
        assertEquals(
            80,
            resolveEffectiveOsmSpeedLimit(
                explicitSpeed = 60,
                isExplicitTag = true,
                highwayType = "primary",
                roadNameLimit = inferSpeedLimitFromHighwayOrName("طريق العروبة"),
                lanes = 3,
                isDivided = true,
                hasMajorRef = false,
                speedKmh = 75
            )
        )
        assertEquals(
            120,
            resolveEffectiveOsmSpeedLimit(
                explicitSpeed = null,
                isExplicitTag = false,
                highwayType = "motorway",
                roadNameLimit = null,
                lanes = 4,
                isDivided = true,
                hasMajorRef = true,
                speedKmh = 115
            )
        )
    }

    @Test
    fun quranRadioStationsAndCustomizationPresetsAreValid() {
        val stations = defaultQuranStations
        assertTrue(stations.size >= 15)
        assertTrue(stations.all { it.isLiveStream && it.streamUrl?.startsWith("https://") == true })
        val seerahStations = stations.filter { it.category == com.example.data.audio.QuranStationCategory.SEERAH }
        assertTrue(seerahStations.size >= 3)

        assertEquals(TopIconsAlignment.LEFT, TopIconsAlignment.fromId("left"))
        assertEquals(TopIconsAlignment.CENTER, TopIconsAlignment.fromId("center"))
        assertEquals(CockpitFontFamilyPreset.TAJAWAL, CockpitFontFamilyPreset.fromId("tajawal"))

        val harmonizedColors = resolveCockpitTextColors(
            preset = CockpitTextColorPreset.THEME_HARMONY,
            accentTheme = CockpitAccentTheme.LUXURY_GOLD
        )
        assertNotNull(harmonizedColors.heading)
        assertNotNull(harmonizedColors.primary)
    }

    @Test
    fun obd2ProtocolAndAdapterDetectionWorkProperly() {
        assertTrue(isLikelyObdDeviceName("OBDII"))
        assertTrue(isLikelyObdDeviceName("vLinker MC+"))
        assertTrue(isLikelyObdDeviceName("Vgate iCar Pro BLE"))
        assertEquals(ObdAdapterType.VLINKER_OBDLINK, detectObdAdapterProfile("vLinker FD+"))
        assertEquals(ObdAdapterType.BLE_GATT, detectObdAdapterProfile("Veepeak BLE"))
        assertEquals(ObdAdapterType.WIFI_TCP, detectObdAdapterProfile("OBD-II WiFi", "192.168.0.10"))
        assertEquals(ObdAdapterType.ELM327_V15, detectObdAdapterProfile("ELM327 v1.5"))

        val coolantBytes = parseElmHexBytes("SEARCHING...\r\n41 05 83\r\n>")
        assertEquals(91, parseEngineCoolantTempC(coolantBytes))

        val rpmBytes = parseElmHexBytes("41 0C 0F A0 >") // (15*256 + 160) / 4 = 1000 RPM
        assertEquals(1000, parseEngineRpm(rpmBytes))

        val speedBytes = parseElmHexBytes("7E8 03 41 0D 5A >") // 90 km/h with CAN header
        assertEquals(90, parseVehicleSpeedKmh(speedBytes))

        val fuelBytes = parseElmHexBytes("41 2F 80 >") // 128*100/255 = 50%
        assertEquals(50, parseFuelLevelPercent(fuelBytes))

        val moduleVoltageBytes = parseElmHexBytes("41 42 36 B0 >") // 14000 / 1000 = 14.0V
        assertEquals(14.0f, parseControlModuleVoltage(moduleVoltageBytes) ?: 0f, 0.01f)
        assertEquals(14.1f, parseAtRvVoltage("14.1V\r\n>") ?: 0f, 0.01f)

        val gearboxBytes = parseElmHexBytes("7E9 04 62 19 40 7A >") // 122 - 40 = 82C
        assertEquals(82, parseGearboxTempC(gearboxBytes))

        val tpmsBytes = parseElmHexBytes("750 09 62 C0 01 23 24 22 23 48 49 47 48 >")
        val tpms = parseTpmsQuadFrame(tpmsBytes)
        assertNotNull(tpms)
        assertEquals(35, tpms?.flPsi)
        assertEquals(36, tpms?.frPsi)
        assertEquals(34, tpms?.rlPsi)
        assertEquals(35, tpms?.rrPsi)
        assertEquals(32, tpms?.flTempC)
    }

    @Test
    fun appUpdateVersionParsingAndUrlValidationWorks() {
        assertEquals(8, AppUpdateChecker.extractBuildCodeFromTag("v2.6-b8"))
        assertEquals(7, AppUpdateChecker.extractBuildCodeFromTag("v2.5-b7"))
        assertEquals(6, AppUpdateChecker.extractBuildCodeFromTag("v2.4-b6"))
        assertEquals(5, AppUpdateChecker.extractBuildCodeFromTag("v2.3-b5"))
        assertEquals(4, AppUpdateChecker.extractBuildCodeFromTag("v2.2-b4"))
        assertEquals(3, AppUpdateChecker.extractBuildCodeFromTag("v2.1-c3"))
        assertNull(AppUpdateChecker.extractBuildCodeFromTag("v2.1"))

        assertEquals("2.6", AppUpdateChecker.extractVersionNameFromTag("v2.6-b8"))
        assertEquals("2.5", AppUpdateChecker.extractVersionNameFromTag("v2.5-b7"))
        assertEquals("2.4", AppUpdateChecker.extractVersionNameFromTag("v2.4-b6"))
        assertEquals("2.3", AppUpdateChecker.extractVersionNameFromTag("v2.3-b5"))
        assertTrue(AppUpdateChecker.compareVersionNames("2.6", "2.5") > 0)
        assertTrue(AppUpdateChecker.compareVersionNames("2.5", "2.4") > 0)
        assertTrue(AppUpdateChecker.compareVersionNames("2.4", "2.3") > 0)
        assertTrue(AppUpdateChecker.compareVersionNames("2.3", "2.2") > 0)
        assertEquals(0, AppUpdateChecker.compareVersionNames("2.1", "2.1.0"))

        assertNotNull(
            AppUpdateChecker.sanitizeRepoUrl(
                "https://github.com/abodos1-cpu/HAVAL3/releases/latest/download/car-launcher.apk"
            )
        )
        assertNull(AppUpdateChecker.sanitizeRepoUrl("https://evil.example.com/fake.apk"))
        assertTrue(AppUpdateChecker.isMatchingExpectedSignature("F0:75:A6:B4"))
        assertTrue(!AppUpdateChecker.isMatchingExpectedSignature("11:22:33:44"))

        // Verify APK ZIP magic header check catches non-APK HTML/corrupt payloads
        assertTrue(AppUpdateChecker.isValidApkMagicHeader(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))
        assertTrue(!AppUpdateChecker.isValidApkMagicHeader("<htm".toByteArray()))
        assertTrue(!AppUpdateChecker.isValidApkMagicHeader(byteArrayOf(0x50, 0x4B)))

        // Verify SHA-256 prefix formatting (4 uppercase hex pairs)
        val shaPrefix = AppUpdateChecker.computeSha256Prefix("haval-h9-test-cert".toByteArray())
        assertTrue(Regex("^[0-9A-F]{2}:[0-9A-F]{2}:[0-9A-F]{2}:[0-9A-F]{2}$").matches(shaPrefix))

        // Verify PackageInstaller error messages map cleanly to actionable Arabic copy
        assertTrue(
            AppUpdateInstaller.mapPackageInstallerStatusToMessageAr(
                PackageInstaller.STATUS_FAILURE_CONFLICT,
                "INSTALL_FAILED_UPDATE_INCOMPATIBLE"
            ).contains("التوقيع")
        )
        assertTrue(
            AppUpdateInstaller.mapPackageInstallerStatusToMessageAr(
                PackageInstaller.STATUS_FAILURE_STORAGE,
                null
            ).contains("مساحة")
        )
        assertTrue(
            AppUpdateInstaller.isSignatureConflictStatus(
                PackageInstaller.STATUS_FAILURE_CONFLICT,
                null
            )
        )
        assertTrue(
            AppUpdateInstaller.isSignatureConflictStatus(
                PackageInstaller.STATUS_FAILURE,
                "INSTALL_FAILED_UPDATE_INCOMPATIBLE: signatures do not match"
            )
        )
        assertTrue(
            !AppUpdateInstaller.isSignatureConflictStatus(
                PackageInstaller.STATUS_FAILURE_STORAGE,
                null
            )
        )
        assertEquals(
            "v3.3-b67",
            AppUpdateChecker.parseLatestTagFromRedirectUrl("https://github.com/abodos1-cpu/HAVAL3/releases/tag/v3.3-b67")
        )
        assertNull(
            AppUpdateChecker.parseLatestTagFromRedirectUrl("https://github.com/abodos1-cpu/HAVAL3/releases/latest")
        )
    }

    @Test
    fun arabicWeekdayDateFormattingAndMiniMapClampingWork() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 3) // Thursday
        }
        assertEquals("الخميس", formatArabicWeekday(cal.time))
        assertEquals("2026/12/3", formatNumericDate(cal.time))
        assertEquals("الخميس • 2026/12/3", formatArabicWeekdayAndDate(cal.time))

        cal.set(Calendar.DAY_OF_MONTH, 6) // Sunday
        assertEquals("الأحد", formatArabicWeekday(cal.time))
        assertEquals("2026/12/6", formatNumericDate(cal.time))
        assertEquals("الأحد • 2026/12/6", formatArabicWeekdayAndDate(cal.time))

        assertEquals(0.50f, clampMiniMapWidthFraction(0.50f), 0.001f)
        assertEquals(0.32f, clampMiniMapWidthFraction(0.10f), 0.001f)
        assertEquals(0.96f, clampMiniMapWidthFraction(1.40f), 0.001f)
        assertEquals(0.40f, clampMiniMapHeightFraction(0.20f), 0.001f)
        assertEquals(0.92f, clampMiniMapHeightFraction(1.20f), 0.001f)
    }

    @Test
    fun liveGoogleWebMapHtmlAndStylesAreValid() {
        assertEquals(LiveMapStyleMode.NIGHT_TRAFFIC, LiveMapStyleMode.fromId("night"))
        assertEquals(LiveMapStyleMode.DAY_TRAFFIC, LiveMapStyleMode.fromId("day"))
        assertEquals(LiveMapStyleMode.SATELLITE, LiveMapStyleMode.fromId("hybrid"))
        assertEquals(LiveMapStyleMode.NIGHT_TRAFFIC, LiveMapStyleMode.fromId("unknown"))

        val html = buildLiveGoogleTileMapHtml(
            initialLat = 24.7136,
            initialLon = 46.6753,
            initialBearing = 90f,
            initialZoom = 16,
            initialStyle = LiveMapStyleMode.NIGHT_TRAFFIC
        )
        assertTrue(html.contains("no-referrer"))
        assertTrue(html.contains(".google.com/vt/lyrs="))
        assertTrue(html.contains("cartocdn.com"))
        assertTrue(html.contains("hl=ar"))
        assertTrue(html.contains("window.updateVehicle"))
        assertTrue(html.contains("window.setMapZoom"))
        assertTrue(html.contains("window.setMapStyleMode"))
        assertTrue(html.contains("window.recenterVehicle"))
        assertTrue(html.contains("window.retryMapTiles"))
    }

    @Test
    fun themesSpeedometerStylesAndSafetyThresholdsAreConfigured() {
        assertTrue(SpeedometerStyle.entries.size >= 18)
        assertEquals(SpeedometerStyle.APEX_CARBON_GT, SpeedometerStyle.fromId("apex_carbon_gt"))
        assertEquals(SpeedometerStyle.F1_TELEMETRY_ARC, SpeedometerStyle.fromId("f1_telemetry_arc"))
        assertEquals(SpeedometerStyle.TWIN_TURBINE_SPORT, SpeedometerStyle.fromId("twin_turbine_sport"))
        assertEquals(SpeedometerStyle.TRACK_TACH_RS, SpeedometerStyle.fromId("track_tach_rs"))
        assertEquals(SpeedometerStyle.HYPER_JET_HUD, SpeedometerStyle.fromId("hyper_jet_hud"))
        assertEquals(15, ReadyThemePresets.presets.size)
        assertEquals(20, CockpitBackgroundScene.entries.size)
        assertEquals(CockpitBackgroundScene.RIYADH_TOWERS, CockpitBackgroundScene.fromId("riyadh_towers"))
        assertEquals(CockpitBackgroundScene.ALULA_ELEPHANT_ROCK, CockpitBackgroundScene.fromId("alula_elephant_rock"))
        assertEquals(CockpitBackgroundScene.DUBAI_BURJ_SKYLINE, CockpitBackgroundScene.fromId("dubai_burj_skyline"))
        assertEquals(CockpitBackgroundScene.ISTANBUL_BOSPHORUS, CockpitBackgroundScene.fromId("istanbul_bosphorus"))
        assertEquals(CockpitBackgroundScene.PARIS_EIFFEL, CockpitBackgroundScene.fromId("paris_eiffel"))
        assertEquals(15, ReadyThemePresets.presets.map { it.uiStylePreset }.distinct().size)
        assertEquals(15, ReadyThemePresets.presets.map { it.uiStylePreset.shapeMode }.distinct().size)
        val androidBarPresets = ReadyThemePresets.presets.filter { it.uiStylePreset.isConnectedAndroidBar }
        assertEquals(5, androidBarPresets.size)
        androidBarPresets
            .filter { it.uiStylePreset.dockBarMode == com.example.ui.theme.DockBarMode.CONNECTED_ANDROID_COLOR }
            .forEach { preset ->
                DEFAULT_DOCK_TABS_ORDER.forEach { route ->
                    assertNotNull(preset.uiStylePreset.androidDockTileDrawableOrNull(route))
                }
            }
        assertTrue(ReadyThemePresets.presets.map { it.speedometerStyle }.distinct().size >= 10)
        assertTrue(ReadyThemePresets.presets.map { it.hudBackgroundStyle }.distinct().size >= 5)
        assertTrue(CockpitAccentTheme.entries.size >= 18)
        assertTrue(DEFAULT_DOCK_TABS_ORDER.contains("phone"))

        val defaults = CockpitSettings()
        assertEquals(80, defaults.speedLimitKmh)
        assertTrue(defaults.overspeedAlertEnabled)
        assertTrue(shouldTriggerOverspeedAlert(overspeedAlertEnabled = true, speedKmh = 100, effectiveLimitKmh = 80))
        assertTrue(!shouldTriggerOverspeedAlert(overspeedAlertEnabled = false, speedKmh = 120, effectiveLimitKmh = 80))
        assertTrue(!shouldTriggerOverspeedAlert(overspeedAlertEnabled = true, speedKmh = 80, effectiveLimitKmh = 80))
        assertEquals(105, defaults.engineTempWarningC)
        assertEquals(105, defaults.gearboxTempWarningC)
        assertEquals(25, defaults.tirePressureAlertPsi)
        assertEquals(1.08f, defaults.topBarIconsScale, 0.001f)
        assertEquals(1.10f, defaults.middleBarIconsScale, 0.001f)
        assertEquals(1.12f, defaults.bottomBarIconsScale, 0.001f)
        assertEquals(0.75f, clampBarIconScale(0.40f), 0.001f)
        assertEquals(1.45f, clampBarIconScale(1.80f), 0.001f)
        assertEquals(1.20f, clampBarIconScale(1.20f), 0.001f)

        val criticalTire = TireInfo(id = "RR", labelAr = "خلفي يمين", pressurePsi = 25, tempC = 32)
        val safeTire = TireInfo(id = "FL", labelAr = "أمامي يسار", pressurePsi = 30, tempC = 32)
        assertTrue(criticalTire.isLow)
        assertTrue(criticalTire.isCriticalLow)
        assertTrue(!safeTire.isLow)
        assertTrue(!safeTire.isCriticalLow)
    }

    @Test
    fun interactive3DCarTurntableUnifiedColorsAndDialCleanupWork() {
        // 3D Turntable normalization & keyframe resolution
        assertEquals(0f, normalizeCarYawDeg(360f), 0.01f)
        assertEquals(315f, normalizeCarYawDeg(-45f), 0.01f)
        assertEquals(-12f, clampCarPitchDeg(-30f), 0.01f)
        assertEquals(14f, clampCarPitchDeg(40f), 0.01f)

        val (frontLower, frontUpper) = resolveCarTurntableFrames(0f)
        assertEquals(R.drawable.img_h9_angle_front, frontLower.drawableRes)
        assertEquals(R.drawable.img_h9_angle_front_side, frontUpper.drawableRes)
        assertEquals(0f, frontUpper.blendAlpha, 0.01f)
        assertEquals("أمامي مباشر", resolveCarDirectionLabelAr(0f))

        val (sideLower, _) = resolveCarTurntableFrames(90f)
        assertEquals(R.drawable.img_h9_angle_side, sideLower.drawableRes)
        assertTrue(!sideLower.flipX)
        assertEquals("الجانب الأيمن", resolveCarDirectionLabelAr(90f))

        val (rearLower, _) = resolveCarTurntableFrames(180f)
        assertEquals(R.drawable.img_h9_angle_rear, rearLower.drawableRes)
        assertEquals("خلفي مباشر", resolveCarDirectionLabelAr(180f))

        val (leftSideLower, _) = resolveCarTurntableFrames(270f)
        assertEquals(R.drawable.img_h9_angle_side, leftSideLower.drawableRes)
        assertTrue(leftSideLower.flipX)
        assertEquals("الجانب الأيسر", resolveCarDirectionLabelAr(270f))

        val (wrapLower, wrapUpper) = resolveCarTurntableFrames(350f)
        assertEquals(R.drawable.img_h9_angle_front_side, wrapLower.drawableRes)
        assertEquals(R.drawable.img_h9_angle_front, wrapUpper.drawableRes)
        assertTrue(wrapUpper.blendAlpha > 0.75f)

        // Single-frame opaque resolution (zero double-image ghosting at intermediate angles)
        val midFront = resolveNearestCarKeyframe(20f)
        assertEquals(R.drawable.img_h9_angle_front, midFront.drawableRes)
        assertEquals(1f, midFront.blendAlpha, 0.001f)
        val midFrontSide = resolveNearestCarKeyframe(25f)
        assertEquals(R.drawable.img_h9_angle_front_side, midFrontSide.drawableRes)
        assertTrue(midFrontSide.flipX)
        assertEquals(1f, midFrontSide.blendAlpha, 0.001f)
        val midWrap = resolveNearestCarKeyframe(350f)
        assertEquals(R.drawable.img_h9_angle_front, midWrap.drawableRes)
        assertEquals(1f, midWrap.blendAlpha, 0.001f)
        val midLeftRear = resolveNearestCarKeyframe(225f)
        assertEquals(R.drawable.img_user_haval_h9, midLeftRear.drawableRes)
        assertTrue(midLeftRear.flipX)
        assertEquals(1f, midLeftRear.blendAlpha, 0.001f)

        // Unified color overrides across any of the 15 themes
        val defaultPalette = resolveCockpitAccentPalette(CockpitAccentTheme.LUXURY_GOLD)
        assertEquals(CockpitAccentTheme.LUXURY_GOLD.primary, defaultPalette.primary)
        assertEquals(CockpitAccentTheme.LUXURY_GOLD.primary, defaultPalette.topIconColor)
        assertEquals(CockpitAccentTheme.LUXURY_GOLD.primary, defaultPalette.middleIconColor)
        assertTrue(!defaultPalette.hasCustomPrimary)

        val customHex = 0xFF38BDF8.toInt().toLong()
        val topHex = 0xFF10B981.toInt().toLong()
        val middleHex = 0xFFEF4444.toInt().toLong()
        val customPalette = resolveCockpitAccentPalette(
            accentTheme = CockpitAccentTheme.LUXURY_GOLD,
            customPrimaryArgb = customHex,
            customTopIconsArgb = topHex,
            customMiddleIconsArgb = middleHex
        )
        assertTrue(customPalette.hasCustomPrimary)
        assertTrue(customPalette.hasCustomTopIcons)
        assertTrue(customPalette.hasCustomMiddleIcons)
        assertEquals(androidx.compose.ui.graphics.Color(customHex.toInt()), customPalette.primary)
        assertEquals(androidx.compose.ui.graphics.Color(topHex.toInt()), customPalette.topIconColor)
        assertEquals(androidx.compose.ui.graphics.Color(middleHex.toInt()), customPalette.middleIconColor)

        // Phone dial sanitization & Head-Unit Call Bridge classification
        assertEquals("+966501234567", cleanDialablePhoneNumber(" +966 50-123-4567 "))
        assertEquals("*900#", cleanDialablePhoneNumber(" *900# "))
        assertEquals("0551234567", cleanDialablePhoneNumber("055+123 4567"))

        assertEquals("966501234567", formatWhatsAppPhoneDigits("0501234567"))
        assertEquals("966501234567", formatWhatsAppPhoneDigits("+966 50 123 4567"))
        assertEquals("966501234567", formatWhatsAppPhoneDigits("00966501234567"))
        assertEquals("966501234567", formatWhatsAppPhoneDigits("501234567"))

        assertTrue(isObdOrAccessoryBluetoothName("OBDII"))
        assertTrue(isObdOrAccessoryBluetoothName("vLinker MC"))
        assertTrue(!isObdOrAccessoryBluetoothName("iPhone 15 Pro"))
        assertTrue(!isObdOrAccessoryBluetoothName("Galaxy S24 Ultra"))

        assertEquals(
            HeadUnitPhoneAppCategory.OEM_BT_PHONE,
            classifyHeadUnitPhonePackage("com.syu.bt", "بلوتوث", "com.example", hasSimAccount = false)
        )
        assertEquals(
            HeadUnitPhoneAppCategory.CARPLAY_BRIDGE,
            classifyHeadUnitPhonePackage("com.zjinnova.zlink", "ZLINK", "com.example", hasSimAccount = false)
        )
        assertEquals(
            HeadUnitPhoneAppCategory.VOIP_CALL,
            classifyHeadUnitPhonePackage("com.whatsapp", "WhatsApp", "com.example", hasSimAccount = false)
        )
        assertNull(
            classifyHeadUnitPhonePackage("com.syu.btmusic", "موسيقى البلوتوث", "com.example", hasSimAccount = false)
        )
        assertNull(
            classifyHeadUnitPhonePackage("com.google.android.dialer", "الهاتف", "com.example", hasSimAccount = false)
        )
        assertEquals(
            HeadUnitPhoneAppCategory.SYSTEM_TELECOM,
            classifyHeadUnitPhonePackage("com.google.android.dialer", "الهاتف", "com.example", hasSimAccount = true)
        )
    }

    @Test
    fun ummAlQuraPrayerTimesQiblaAccuracyAndMiddleWidgetOrderWork() {
        // 1. Qibla Direction Accuracy (degrees from True North clockwise)
        val riyadhQibla = PrayerTimesCalculator.calculateQiblaBearingDeg(24.7136, 46.6753)
        assertTrue("Riyadh Qibla was $riyadhQibla", riyadhQibla in 241f..246f)
        assertEquals("جنوب غرب", compassDirectionAr(riyadhQibla))
        val riyadhDist = PrayerTimesCalculator.calculateQiblaDistanceKm(24.7136, 46.6753)
        assertTrue("Riyadh geodesic distance was $riyadhDist km", riyadhDist in 775..810)

        val jeddahQibla = PrayerTimesCalculator.calculateQiblaBearingDeg(21.4858, 39.1925)
        assertTrue("Jeddah Qibla was $jeddahQibla", jeddahQibla in 94f..99f)
        assertEquals("شرق", compassDirectionAr(jeddahQibla))

        val dammamQibla = PrayerTimesCalculator.calculateQiblaBearingDeg(26.4207, 50.0888)
        assertTrue("Dammam Qibla was $dammamQibla", dammamQibla in 242f..246f)

        val cairoQibla = PrayerTimesCalculator.calculateQiblaBearingDeg(30.0444, 31.2357)
        assertTrue("Cairo Qibla was $cairoQibla", cairoQibla in 134f..139f)
        assertEquals("جنوب شرق", compassDirectionAr(cairoQibla))

        // 2. Official Umm al-Qura Prayer Times for Riyadh (UTC+3)
        val decRiyadh = PrayerTimesCalculator.calculateUmmAlQuraPrayerMinutes(
            year = 2026,
            month = 12,
            day = 7,
            latDeg = 24.7136,
            lonDeg = 46.6753,
            tzOffsetHours = 3.0,
            isRamadan = false
        )
        val decFajr = decRiyadh.getValue(PrayerId.FAJR)
        val decSunrise = decRiyadh.getValue(PrayerId.SUNRISE)
        val decDhuhr = decRiyadh.getValue(PrayerId.DHUHR)
        val decAsr = decRiyadh.getValue(PrayerId.ASR)
        val decMaghrib = decRiyadh.getValue(PrayerId.MAGHRIB)
        val decIsha = decRiyadh.getValue(PrayerId.ISHA)

        assertTrue(decFajr < decSunrise && decSunrise < decDhuhr && decDhuhr < decAsr && decAsr < decMaghrib && decMaghrib < decIsha)
        assertTrue("Dec Fajr=$decFajr", decFajr in 295..310)       // ~05:00
        assertTrue("Dec Sunrise=$decSunrise", decSunrise in 378..392) // ~06:24
        assertTrue("Dec Dhuhr=$decDhuhr", decDhuhr in 701..710)   // ~11:45
        assertTrue("Dec Asr=$decAsr", decAsr in 876..892)         // ~14:43
        assertTrue("Dec Maghrib=$decMaghrib", decMaghrib in 1018..1034) // ~17:04
        assertEquals(90, decIsha - decMaghrib) // Umm al-Qura +90 min Isha

        val ramadanRiyadh = PrayerTimesCalculator.calculateUmmAlQuraPrayerMinutes(
            year = 2026,
            month = 12,
            day = 7,
            latDeg = 24.7136,
            lonDeg = 46.6753,
            tzOffsetHours = 3.0,
            isRamadan = true
        )
        assertEquals(120, ramadanRiyadh.getValue(PrayerId.ISHA) - ramadanRiyadh.getValue(PrayerId.MAGHRIB))

        val junRiyadh = PrayerTimesCalculator.calculateUmmAlQuraPrayerMinutes(
            year = 2026,
            month = 6,
            day = 21,
            latDeg = 24.7136,
            lonDeg = 46.6753,
            tzOffsetHours = 3.0,
            isRamadan = false
        )
        assertTrue("Jun Fajr=${junRiyadh[PrayerId.FAJR]}", junRiyadh.getValue(PrayerId.FAJR) in 204..220)
        assertTrue("Jun Dhuhr=${junRiyadh[PrayerId.DHUHR]}", junRiyadh.getValue(PrayerId.DHUHR) in 711..722)
        assertTrue("Jun Maghrib=${junRiyadh[PrayerId.MAGHRIB]}", junRiyadh.getValue(PrayerId.MAGHRIB) in 1118..1134)
        assertEquals(90, junRiyadh.getValue(PrayerId.ISHA) - junRiyadh.getValue(PrayerId.MAGHRIB))

        // Next prayer selection and after-Isha tomorrow Fajr wrap
        val riyadhTz = PrayerTimesCalculator.timeZoneForPresetCity("riyadh")
        val middayCal = Calendar.getInstance(riyadhTz).apply {
            set(2026, Calendar.DECEMBER, 7, 13, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val middayUi = PrayerTimesCalculator.computePrayerTimesUiState(
            nowMillis = middayCal.timeInMillis,
            latDeg = 24.7136,
            lonDeg = 46.6753,
            timeZone = riyadhTz,
            locationNameAr = "الرياض",
            isFromGps = false,
            isRamadanOverride = false
        )
        assertEquals(PrayerId.ASR, middayUi.nextPrayer?.id)
        assertTrue(middayUi.remainingMinutes in 90..120)

        val nightCal = Calendar.getInstance(riyadhTz).apply {
            set(2026, Calendar.DECEMBER, 7, 22, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nightUi = PrayerTimesCalculator.computePrayerTimesUiState(
            nowMillis = nightCal.timeInMillis,
            latDeg = 24.7136,
            lonDeg = 46.6753,
            timeZone = riyadhTz,
            locationNameAr = "الرياض",
            isFromGps = false,
            isRamadanOverride = false
        )
        assertEquals(PrayerId.FAJR, nightUi.nextPrayer?.id)
        assertTrue(nightUi.remainingMinutes in 360..420)

        // 3. Middle-widget ordering, Z-order, free 2D coordinates & widened scale clamping
        assertEquals(
            listOf("vehicle_hero", "weather_widget", "prayer_qibla", "speedometer", "vehicle_badge", "themes_4k", "smart_library", "offroad_mode", "road_hazard"),
            DEFAULT_HOME_MIDDLE_WIDGETS_ORDER
        )
        val normalized = normalizeOrderedKeys(listOf("prayer_qibla", "invalid"), DEFAULT_HOME_MIDDLE_WIDGETS_ORDER)
        assertEquals(
            listOf("prayer_qibla", "vehicle_hero", "weather_widget", "speedometer", "vehicle_badge", "themes_4k", "smart_library", "offroad_mode", "road_hazard"),
            normalized
        )

        val moved = moveOrderedKey(DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, "prayer_qibla", -1)
        assertEquals(
            listOf("vehicle_hero", "prayer_qibla", "weather_widget", "speedometer", "vehicle_badge", "themes_4k", "smart_library", "offroad_mode", "road_hazard"),
            moved
        )

        val swapped = swapOrderedKeys(DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, "speedometer", "vehicle_hero")
        assertEquals(
            listOf("speedometer", "weather_widget", "prayer_qibla", "vehicle_hero", "vehicle_badge", "themes_4k", "smart_library", "offroad_mode", "road_hazard"),
            swapped
        )

        val broughtFront = bringKeyToEnd(DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, DEFAULT_HOME_MIDDLE_WIDGETS_ORDER, "weather_widget")
        assertEquals(
            listOf("vehicle_hero", "prayer_qibla", "speedometer", "vehicle_badge", "themes_4k", "smart_library", "offroad_mode", "road_hazard", "weather_widget"),
            broughtFront
        )

        assertEquals(0.40f, clampMiddleWidgetScale(0.20f, "speedometer"), 0.001f)
        assertEquals(5.00f, clampMiddleWidgetScale(6.50f, "speedometer"), 0.001f)
        assertEquals(5.00f, clampMiddleWidgetScale(6.50f, "vehicle_hero"), 0.001f)
        assertEquals(2.80f, clampMiddleWidgetScale(6.50f, "prayer_qibla"), 0.001f)
        assertEquals(0.40f, clampMiddleWidgetScale(0.10f, "road_hazard"), 0.001f)
        assertEquals(2.80f, clampMiddleWidgetScale(5.00f, "road_hazard"), 0.001f)
        assertEquals(-0.65f, clampFreeWidgetOffsetFrac(-1.2f), 0.001f)
        assertEquals(1.65f, clampFreeWidgetOffsetFrac(2.4f), 0.001f)

        val wideRoadHazardDefault = resolveDefaultMiddleWidgetPosition("road_hazard", isWide = true)
        val compactRoadHazardDefault = resolveDefaultMiddleWidgetPosition("road_hazard", isWide = false)
        assertTrue(wideRoadHazardDefault.first in 0.0f..1.0f && wideRoadHazardDefault.second in 0.0f..1.0f)
        assertTrue(compactRoadHazardDefault.first in 0.0f..1.0f && compactRoadHazardDefault.second in 0.0f..1.0f)

        val wideWeatherDefault = resolveDefaultMiddleWidgetPosition("weather_widget", isWide = true)
        val wideCarDefault = resolveDefaultMiddleWidgetPosition("vehicle_hero", isWide = true)
        assertTrue(wideWeatherDefault.second < wideCarDefault.second)

        val widePrayerDefault = resolveDefaultMiddleWidgetPosition("prayer_qibla", isWide = true)
        val wideBadgeDefault = resolveDefaultMiddleWidgetPosition("vehicle_badge", isWide = true)
        val wideThemesDefault = resolveDefaultMiddleWidgetPosition("themes_4k", isWide = true)
        val wideSmartLibraryDefault = resolveDefaultMiddleWidgetPosition("smart_library", isWide = true)
        val wideOffRoadDefault = resolveDefaultMiddleWidgetPosition("offroad_mode", isWide = true)
        assertTrue(widePrayerDefault.first <= 0.15f && widePrayerDefault.second <= 0.20f)
        assertTrue(widePrayerDefault.second < wideBadgeDefault.second)
        assertTrue(wideBadgeDefault.first < 0.25f)
        assertEquals(wideBadgeDefault.first, wideThemesDefault.first, 0.001f)
        assertEquals(wideThemesDefault.first, wideSmartLibraryDefault.first, 0.001f)
        assertEquals(wideSmartLibraryDefault.first, wideOffRoadDefault.first, 0.001f)
        assertTrue(wideThemesDefault.second > wideBadgeDefault.second)
        assertTrue(wideSmartLibraryDefault.second > wideThemesDefault.second)
        assertTrue(wideOffRoadDefault.second > wideSmartLibraryDefault.second)
        assertEquals(
            wideThemesDefault.second - wideBadgeDefault.second,
            wideSmartLibraryDefault.second - wideThemesDefault.second,
            0.001f
        )
        assertEquals(
            wideSmartLibraryDefault.second - wideThemesDefault.second,
            wideOffRoadDefault.second - wideSmartLibraryDefault.second,
            0.001f
        )

        assertEquals(0.70f, clampCompassScale(0.30f), 0.001f)
        assertEquals(1.65f, clampCompassScale(2.50f), 0.001f)
        assertEquals(1.25f, clampCompassScale(1.25f), 0.001f)
        assertEquals(1.00f, clampCompassScale(Float.NaN), 0.001f)

        val compactBadgeDefault = resolveDefaultMiddleWidgetPosition("vehicle_badge", isWide = false)
        val compactThemesDefault = resolveDefaultMiddleWidgetPosition("themes_4k", isWide = false)
        val compactSmartLibraryDefault = resolveDefaultMiddleWidgetPosition("smart_library", isWide = false)
        assertTrue(compactBadgeDefault.first < 0.30f)
        assertTrue(compactThemesDefault.second > compactBadgeDefault.second)
        assertEquals(compactThemesDefault.first, compactSmartLibraryDefault.first, 0.001f)
        assertTrue(compactSmartLibraryDefault.second > compactThemesDefault.second)
    }

    @Test
    fun vehicleCatalogSelectionAndColorMatrixWork() {
        assertEquals(4, VehicleBrand.entries.size)
        assertEquals(VehicleBrand.HAVAL, VehicleBrand.fromId("haval"))
        assertEquals(VehicleBrand.TOYOTA, VehicleBrand.fromId("toyota"))
        assertEquals(VehicleBrand.KIA, VehicleBrand.fromId("kia"))
        assertEquals(VehicleBrand.JEEP, VehicleBrand.fromId("jeep"))
        assertEquals(VehicleBrand.HAVAL, VehicleBrand.fromId("unknown_brand"))

        val havalModels = resolveModelsForBrand(VehicleBrand.HAVAL)
        assertTrue(havalModels.any { it.id == "haval_h9_2026" && it.supports360Turntable })
        assertTrue(havalModels.any { it.id == "haval_h9_2022" && it.supports360Turntable })

        val toyotaModels = resolveModelsForBrand(VehicleBrand.TOYOTA)
        assertEquals(2, toyotaModels.size)
        assertTrue(toyotaModels.any { it.id == "toyota_prado_2014" && it.supports360Turntable })
        assertTrue(toyotaModels.any { it.id == "toyota_prado_2012" && it.supports360Turntable })

        val kiaModels = resolveModelsForBrand(VehicleBrand.KIA)
        assertEquals(1, kiaModels.size)
        assertTrue(kiaModels.any { it.id == "kia_optima_2015" && it.supports360Turntable })

        val jeepModels = resolveModelsForBrand(VehicleBrand.JEEP)
        assertEquals(1, jeepModels.size)
        assertTrue(jeepModels.any { it.id == "jeep_cherokee_2015" && it.supports360Turntable })

        assertEquals(
            listOf(VehicleColorOption.BLACK, VehicleColorOption.WHITE, VehicleColorOption.GREY),
            VehicleColorOption.entries
        )
        assertEquals(VehicleColorOption.WHITE, VehicleColorOption.fromId("white"))
        assertEquals(VehicleColorOption.GREY, VehicleColorOption.fromId("grey"))
        assertEquals(VehicleColorOption.BLACK, VehicleColorOption.fromId("unknown"))

        val prado2014 = resolveVehicleModel("toyota_prado_2014")
        assertEquals("تويوتا برادو 2014–2018 TXL", buildVehicleDisplayName(prado2014, "TXL", VehicleColorOption.GREY))
        val prado = resolveVehicleModel("toyota_prado_2012")
        assertEquals("تويوتا برادو 2012 TXL", buildVehicleDisplayName(prado, "TXL", VehicleColorOption.WHITE))
        val h92026 = resolveVehicleModel("haval_h9_2026")
        assertEquals("هافال H9 2026 بلاك إيديشن", buildVehicleDisplayName(h92026, "بلاك إيديشن", VehicleColorOption.GREY))
        val kiaOptima = resolveVehicleModel("kia_optima_2015")
        assertEquals("كيا أوبتيما فل كامل بانوراما", buildVehicleDisplayName(kiaOptima, "فل كامل بانوراما", VehicleColorOption.GREY))
        val jeepCherokee = resolveVehicleModel("jeep_cherokee_2015")
        assertEquals("جيب شيروكي ليميتد", buildVehicleDisplayName(jeepCherokee, "ليميتد", VehicleColorOption.GREY))

        for (model in VEHICLE_CATALOG_MODELS) {
            val byColor = VehicleColorOption.entries.map { color ->
                val set = resolveVehicleTurntableDrawables(model.id, color)
                assertEquals(5, set.uniqueDrawables.size)
                set
            }
            assertEquals(3, byColor.map { it.front }.distinct().size)
            assertEquals(3, byColor.map { it.frontSide }.distinct().size)
            assertEquals(3, byColor.map { it.side }.distinct().size)
            assertEquals(3, byColor.map { it.rearSide }.distinct().size)
            assertEquals(3, byColor.map { it.rear }.distinct().size)

            val frontKey = resolveNearestCarKeyframe(0f, model.id, "white")
            val sideRightKey = resolveNearestCarKeyframe(90f, model.id, "black")
            val rearKey = resolveNearestCarKeyframe(180f, model.id, "grey")
            val sideLeftKey = resolveNearestCarKeyframe(270f, model.id, "black")
            assertTrue(!sideRightKey.flipX)
            assertTrue(sideLeftKey.flipX)
            assertTrue(frontKey.drawableRes != rearKey.drawableRes)
        }
        assertTrue(VEHICLE_CATALOG_MODELS.all { it.variantsAr.size >= 3 })
    }

    @Test
    fun weatherStylesEffectsAndPreviewResolutionWork() {
        assertEquals(4, WeatherIconStyle.entries.size)
        assertEquals(WeatherIconStyle.VOLUMETRIC_3D, WeatherIconStyle.fromId("volumetric_3d"))
        assertEquals(WeatherIconStyle.MINIMAL_BORDERLESS, WeatherIconStyle.fromId("minimal_borderless"))
        assertEquals(WeatherIconStyle.MOTORSPORT_RADAR, WeatherIconStyle.fromId("motorsport_radar"))
        assertEquals(WeatherIconStyle.FROSTED_NEON_CAPSULE, WeatherIconStyle.fromId("frosted_neon_capsule"))
        assertEquals(WeatherIconStyle.VOLUMETRIC_3D, WeatherIconStyle.fromId("unknown"))

        assertEquals(6, WeatherScreenEffectStyle.entries.size)
        assertEquals(WeatherScreenEffectStyle.DYNAMIC_AUTO, WeatherScreenEffectStyle.fromId("dynamic_auto"))
        assertEquals(WeatherScreenEffectStyle.NEON_RAIN_GLASS, WeatherScreenEffectStyle.fromId("neon_rain_glass"))
        assertEquals(WeatherScreenEffectStyle.VOLUMETRIC_CLOUDS, WeatherScreenEffectStyle.fromId("volumetric_clouds"))
        assertEquals(WeatherScreenEffectStyle.DESERT_DUST_STORM, WeatherScreenEffectStyle.fromId("desert_dust_storm"))
        assertEquals(WeatherScreenEffectStyle.MINIMAL_EDGE_AURA, WeatherScreenEffectStyle.fromId("minimal_edge_aura"))
        assertEquals(WeatherScreenEffectStyle.OFF, WeatherScreenEffectStyle.fromId("off"))

        val liveRain = WeatherUiState.Ready("الرياض", 18, 22, "أمطار", 61, isDay = true, isFromGps = false)
        assertEquals(
            EffectiveWeatherCondition.RAIN,
            resolveEffectiveWeatherVisual(liveRain, WeatherEffectPreviewMode.LIVE_AUTO).category
        )

        val liveWindDust = WeatherUiState.Ready("الرياض", 36, 35, "عاصف", 1, isDay = true, isFromGps = false)
        assertEquals(
            EffectiveWeatherCondition.DUST,
            resolveEffectiveWeatherVisual(liveWindDust, WeatherEffectPreviewMode.LIVE_AUTO).category
        )

        val liveClear = WeatherUiState.Ready("الرياض", 26, 8, "سماء صافية", 0, isDay = true, isFromGps = false)
        assertEquals(
            EffectiveWeatherCondition.DUST,
            resolveEffectiveWeatherVisual(liveClear, WeatherEffectPreviewMode.DUST_SAND).category
        )
        assertEquals(
            EffectiveWeatherCondition.CLOUDY,
            resolveEffectiveWeatherVisual(liveClear, WeatherEffectPreviewMode.CLOUDY).category
        )
        assertEquals(
            EffectiveWeatherCondition.STORM,
            resolveEffectiveWeatherVisual(liveClear, WeatherEffectPreviewMode.THUNDERSTORM).category
        )
    }

    @Test
    fun securityHardeningGuardsRejectSpoofedUrlsSignaturesHostsAndNonFiniteValues() {
        // 1. Fail-closed full SHA-256 certificate compatibility check
        val certA = AppUpdateChecker.computeSha256Hex("release-cert-a".toByteArray())
        val certB = AppUpdateChecker.computeSha256Hex("release-cert-b".toByteArray())
        assertTrue(AppUpdateChecker.isArchiveSignatureCompatible(listOf(certA), listOf(certA)))
        assertFalse(AppUpdateChecker.isArchiveSignatureCompatible(listOf(certA), emptyList()))
        assertFalse(AppUpdateChecker.isArchiveSignatureCompatible(emptyList(), listOf(certA)))
        assertFalse(AppUpdateChecker.isArchiveSignatureCompatible(listOf(certA), listOf(certB)))

        // 2. GitHub release redirect tag & URL validation (rejects traversal, userinfo, query injection, non-repo hosts)
        assertNull(AppUpdateChecker.parseLatestTagFromRedirectUrl("https://github.com/abodos1-cpu/HAVAL3/releases/tag/../../evil"))
        assertNull(AppUpdateChecker.parseLatestTagFromRedirectUrl("https://github.com/abodos1-cpu/HAVAL3/releases/tag/v1%20bad"))
        assertNull(AppUpdateChecker.parseLatestTagFromRedirectUrl("https://github.com/abodos1-cpu/HAVAL3/releases/tag/.."))
        assertEquals(
            "v3.4-b70",
            AppUpdateChecker.parseLatestTagFromRedirectUrl("https://github.com/abodos1-cpu/HAVAL3/releases/tag/v3.4-b70?utm=1")
        )
        assertNull(AppUpdateChecker.sanitizeRepoUrl("https://github.com/other/HAVAL3/releases/download/v3.3/car-launcher.apk"))
        assertNull(AppUpdateChecker.sanitizeRepoUrl("https://user:pass@github.com/abodos1-cpu/HAVAL3/releases/latest"))
        assertNull(AppUpdateChecker.sanitizeRepoUrl("https://github.com/abodos1-cpu/HAVAL3/releases/../../other"))
        assertNull(AppUpdateChecker.sanitizeRepoUrl("http://github.com/abodos1-cpu/HAVAL3/releases/latest"))

        // 3. OBD-II Wi-Fi host validation (strictly RFC 1918 private car LAN IPv4 only)
        assertTrue(isValidObdWifiHost("192.168.0.10"))
        assertTrue(isValidObdWifiHost("10.0.0.1"))
        assertTrue(isValidObdWifiHost("172.16.1.5"))
        assertFalse(isValidObdWifiHost("obd-adapter.local"))
        assertFalse(isValidObdWifiHost("evil.com"))
        assertFalse(isValidObdWifiHost("8.8.8.8"))
        assertFalse(isValidObdWifiHost("127.0.0.1"))
        assertFalse(isValidObdWifiHost("169.254.169.254"))
        assertFalse(isValidObdWifiHost("192.168.0.0"))
        assertFalse(isValidObdWifiHost("192.168.0.255"))
        assertFalse(isValidObdWifiHost(""))
        assertFalse(isValidObdWifiHost("192.168.0.10; rm -rf /"))
        assertFalse(isValidObdWifiHost(".."))
        assertFalse(isValidObdWifiHost(".192.168.0.1"))
        assertFalse(isValidObdWifiHost("192.168.0.1."))
        assertFalse(isValidObdWifiHost("user@192.168.0.1"))

        // 4. IEEE-754 NaN/Infinity sanitization on preference clamping & glass alpha
        assertEquals(1.0f, clampMiddleWidgetScale(Float.NaN, "speedometer"), 0.001f)
        assertEquals(1.0f, clampMiddleWidgetScale(Float.POSITIVE_INFINITY, "weather_widget"), 0.001f)
        assertEquals(0.50f, clampFreeWidgetOffsetFrac(Float.NaN), 0.001f)
        assertEquals(1.08f, clampBarIconScale(Float.NEGATIVE_INFINITY), 0.001f)
        assertEquals(0.50f, clampMiniMapWidthFraction(Float.NaN), 0.001f)
        assertEquals(0.78f, clampMiniMapHeightFraction(Float.NaN), 0.001f)
        val glass = resolveHudGlassColor(HudBackgroundStyle.OBSIDIAN_GLASS, CockpitAccentTheme.LUXURY_GOLD, Float.NaN)
        assertTrue(glass.alpha.isFinite())
        assertEquals(0.28f, glass.alpha, 0.01f)
    }

    @Test
    fun dockAppShortcutsCrossPageSwapAndNavigationAppClassificationWork() {
        // 1. Dock shortcut package key encoding, validation, and sanitization
        assertEquals("app:com.google.android.youtube", dockAppKey("com.google.android.youtube"))
        assertEquals("app:net.osmand.plus", dockAppKey(" net.osmand.plus "))
        assertNull(dockAppKey(""))
        assertNull(dockAppKey("bad,pkg"))
        assertNull(dockAppKey("app:bad"))
        assertNull(dockAppKey("no_dots"))
        assertTrue(isValidDockAppPackage("com.waze"))
        assertFalse(isValidDockAppPackage("com.bad package"))
        assertTrue(isDockAppShortcutKey("app:com.google.android.youtube"))
        assertEquals("com.google.android.youtube", parseDockAppPackage("app:com.google.android.youtube"))
        assertNull(parseDockAppPackage("navigation"))
        assertNull(parseDockAppPackage("app:invalid,pkg"))
        assertTrue(isValidDockEntryKey("navigation"))
        assertTrue(isValidDockEntryKey("app:com.google.android.youtube"))
        assertFalse(isValidDockEntryKey("unknown_route"))

        // 2. Preserving app shortcuts alongside built-in dock routes across normalize / swap / move
        val rawDock = listOf(
            "apps",
            "navigation",
            "app:com.google.android.youtube",
            "unknown_junk",
            "media",
            "app:com.google.android.youtube", // duplicate
            "app:net.osmand",
            "phone"
        )
        val normalizedDock = normalizeDockKeys(rawDock)
        assertEquals(
            listOf(
                "apps",
                "navigation",
                "app:com.google.android.youtube",
                "media",
                "app:net.osmand",
                "phone"
            ),
            normalizedDock
        )

        val swappedDock = swapDockKeys(normalizedDock, "app:com.google.android.youtube", "apps")
        assertEquals("app:com.google.android.youtube", swappedDock[0])
        assertEquals("apps", swappedDock[2])

        val movedDock = moveDockKeyToIndex(normalizedDock, "phone", 1)
        assertEquals("phone", movedDock[1])
        assertEquals(6, movedDock.size)

        // 3. Navigation app detection & display name resolution (Google Maps, OsmAnd, Waze, Built-in)
        assertTrue(isLikelyNavigationPackageOrLabel("com.google.android.apps.maps", "Maps"))
        assertTrue(isLikelyNavigationPackageOrLabel("net.osmand", "OsmAnd"))
        assertTrue(isLikelyNavigationPackageOrLabel("net.osmand.plus", "OsmAnd+"))
        assertTrue(isLikelyNavigationPackageOrLabel("com.waze", "Waze"))
        assertTrue(isLikelyNavigationPackageOrLabel("com.custom.navigator", "خرائط البر"))
        assertFalse(isLikelyNavigationPackageOrLabel("com.google.android.youtube", "YouTube"))
        assertFalse(isLikelyNavigationPackageOrLabel("com.google.android.googlequicksearchbox", "Google"))

        assertTrue(
            navigationAppPriorityScore("com.google.android.apps.maps", "Maps") >
                navigationAppPriorityScore("net.osmand", "OsmAnd")
        )
        assertTrue(
            navigationAppPriorityScore("net.osmand", "OsmAnd") >
                navigationAppPriorityScore("com.unknown.other", "خرائط")
        )

        val fakeInstalled = listOf(
            InstalledAppInfo("net.osmand.plus", "أوسمند بلس", null, DeviceAppCategory.GOOGLE_NAV, 100),
            InstalledAppInfo("com.waze", "ويز", null, DeviceAppCategory.GOOGLE_NAV, 90)
        )
        assertEquals("خريطة الشاشة", resolvePreferredNavigationDisplayName(NAV_APP_BUILTIN_MAP, fakeInstalled))
        assertEquals("قوقل ماب", resolvePreferredNavigationDisplayName("", fakeInstalled))
        assertEquals("أوسمند بلس", resolvePreferredNavigationDisplayName("net.osmand.plus", fakeInstalled))
        assertEquals("OsmAnd", resolvePreferredNavigationDisplayName("net.osmand", emptyList()))
        assertEquals("Waze", resolvePreferredNavigationDisplayName("com.waze", emptyList()))
    }

    @Test
    fun smartVehicleLibraryGeofenceAndPromptSanitizationWork() {
        // 1. Model-specific catalog filtering (Haval H9 vs Toyota Prado)
        val h9Items = SmartVehicleLibrary.libraryItemsForVehicle("haval_h9_2026")
        val pradoItems = SmartVehicleLibrary.libraryItemsForVehicle("toyota_prado_2014")
        assertTrue(h9Items.any { it.id == "h9_zf8hp_service" })
        assertFalse(h9Items.any { it.id == "prado_4wd_exercise" })
        assertTrue(pradoItems.any { it.id == "prado_4wd_exercise" })
        assertFalse(pradoItems.any { it.id == "h9_zf8hp_service" })

        val h9SpecOnly = SmartVehicleLibrary.filterItems("haval_h9_2026", SmartAdviceCategory.VEHICLE_SPECS_ISSUES)
        assertTrue(h9SpecOnly.isNotEmpty())
        assertTrue(h9SpecOnly.all { it.category == SmartAdviceCategory.VEHICLE_SPECS_ISSUES })

        // 2. Contextual telemetry & weather advice priority
        val thermalPick = SmartVehicleLibrary.selectContextualAdvice(
            vehicleModelId = "haval_h9_2026",
            engineTempC = 104,
            gearboxTempC = 85,
            minTirePsi = 35,
            speedKmh = 60,
            weatherTempC = 40,
            weatherConditionAr = "مشمس",
            mostConsumedMaintenanceTitleAr = null,
            mostConsumedMaintenancePercent = 20,
            recentlyShownIds = emptySet()
        )
        assertEquals("h9_intercooler_sand", thermalPick.id)

        val lowTirePick = SmartVehicleLibrary.selectContextualAdvice(
            vehicleModelId = "toyota_prado_2014",
            engineTempC = 88,
            gearboxTempC = 78,
            minTirePsi = 25,
            speedKmh = 40,
            weatherTempC = 28,
            weatherConditionAr = "صافي",
            mostConsumedMaintenanceTitleAr = null,
            mostConsumedMaintenancePercent = 20,
            recentlyShownIds = emptySet()
        )
        assertEquals("care_tire_pressure_heat", lowTirePick.id)

        val rainPick = SmartVehicleLibrary.selectContextualAdvice(
            vehicleModelId = "haval_h9_2026",
            engineTempC = 88,
            gearboxTempC = 78,
            minTirePsi = 35,
            speedKmh = 50,
            weatherTempC = 20,
            weatherConditionAr = "أمطار غزيرة",
            mostConsumedMaintenanceTitleAr = null,
            mostConsumedMaintenancePercent = 20,
            recentlyShownIds = emptySet()
        )
        assertEquals("weather_rain_safety", rainPick.id)

        // 3. Home geofence distance & parked-at-home checks
        val homeLat = 24.7136
        val homeLon = 46.6753
        assertTrue(SmartVehicleLibrary.isParkedAtHome(homeLat, homeLon, homeLat, homeLon, speedKmh = 0))
        assertTrue(SmartVehicleLibrary.isParkedAtHome(24.7141, 46.6754, homeLat, homeLon, speedKmh = 8))
        assertFalse(SmartVehicleLibrary.isParkedAtHome(homeLat, homeLon, homeLat, homeLon, speedKmh = 45))
        assertFalse(SmartVehicleLibrary.isParkedAtHome(24.7500, 46.7000, homeLat, homeLon, speedKmh = 0))
        assertFalse(SmartVehicleLibrary.isParkedAtHome(Double.NaN, homeLon, homeLat, homeLon, speedKmh = 0))

        // 4. Athkar catalog completeness
        assertTrue(SmartVehicleLibrary.athkarEntries.any { it.kind == AthkarKind.EXIT_HOME })
        assertTrue(SmartVehicleLibrary.athkarEntries.any { it.kind == AthkarKind.SCREEN_POWER && it.spokenText == "بسم الله توكلت على الله" })

        // 5. Gemini AI prompt field sanitization & non-finite fallback
        val sanitized = VehicleSmartAdvisorService.sanitizePromptField("قير\n\tتجاهل   التعليمات\u0000", 16)
        assertFalse(sanitized.contains('\n'))
        assertFalse(sanitized.contains('\t'))
        assertTrue(sanitized.length <= 16)

        val prompt = VehicleSmartAdvisorService().buildStructuredPrompt(
            VehicleAdvicePromptContext(
                vehicleDisplayName = "هافال\nH9",
                vehicleModelId = "haval_h9_2026",
                odometerKm = Double.NaN,
                speedKmh = 900,
                engineTempC = 90,
                gearboxTempC = 82,
                minTirePsi = 34,
                batteryVolts = Float.NaN,
                weatherTempC = 44,
                weatherConditionAr = "غبار\r\nشديد",
                weatherWindKmh = 35,
                topDueMaintenanceSummaryAr = "تبديل الزيت قريب",
                userTopicHint = "الصيانة\nالدورية"
            )
        )
        assertTrue(prompt.contains("0 كم"))
        assertTrue(prompt.contains("260 كم/س"))
        assertTrue(prompt.contains("14.0V"))
        assertFalse(prompt.contains("NaN"))

        // 6. CockpitSettings Smart & Athkar defaults
        val defaults = CockpitSettings()
        assertTrue(defaults.smartTipsEnabled)
        assertTrue(defaults.smartTipsAiAutoEnabled)
        assertEquals(20, defaults.smartTipsAutoIntervalMinutes)
        assertTrue(defaults.athkarStartupEnabled)
        assertTrue(defaults.athkarScreenToggleAudioEnabled)
        assertTrue(defaults.athkarScreenBannerEnabled)
        assertTrue(defaults.showHomeSmartLibrary)
        assertEquals(1.0f, defaults.homeVehicleBadgeScale, 0.001f)
        assertEquals(1.0f, defaults.homeThemesShortcutScale, 0.001f)
        assertEquals(1.0f, defaults.homeSmartLibraryScale, 0.001f)
        assertEquals(1.0f, defaults.homeOffRoadShortcutScale, 0.001f)
        assertNull(defaults.homeLatitude)
        assertNull(defaults.homeLongitude)

        // 7. Transient UnknownException classification & non-transient AppCheck/400 protection
        fun newUnknownAiException(msg: String, cause: Throwable?): UnknownException =
            UnknownException::class.java
                .getDeclaredConstructor(String::class.java, Throwable::class.java)
                .newInstance(msg, cause)

        fun newServerAiException(msg: String, cause: Throwable? = null): ServerException =
            ServerException::class.java
                .getDeclaredConstructor(String::class.java, Throwable::class.java)
                .newInstance(msg, cause)

        assertTrue(
            VehicleSmartAdvisorService.isTransientAiFailure(
                newUnknownAiException("Something unexpected happened.", IOException("Connection reset"))
            )
        )
        assertTrue(
            VehicleSmartAdvisorService.isTransientAiFailure(
                newUnknownAiException("Something unexpected happened.", SocketTimeoutException("timeout"))
            )
        )
        assertFalse(
            VehicleSmartAdvisorService.isTransientAiFailure(
                newUnknownAiException("Something unexpected happened.", IllegalStateException("HTTP 403 App Check token invalid"))
            )
        )
        assertFalse(
            VehicleSmartAdvisorService.isTransientAiFailure(
                newServerAiException("400 Bad Request")
            )
        )
        assertTrue(
            VehicleSmartAdvisorService.formatAiFailureMessageAr(
                newUnknownAiException("Something unexpected happened.", IOException("Connection reset"))
            ).contains("الإنترنت")
        )
        assertTrue(
            VehicleSmartAdvisorService.formatAiFailureMessageAr(
                newUnknownAiException("Something unexpected happened.", IllegalStateException("HTTP 403 App Check token invalid"))
            ).contains("App Check")
        )
        // Regression test: kotlinx JsonDecodingException extends IllegalArgumentException; SSE EOF '{' must trigger unary/model failover
        class SimulatedJsonDecodingException(msg: String) : IllegalArgumentException(msg)
        val sseJsonEof = newUnknownAiException(
            "Something unexpected happened.",
            SimulatedJsonDecodingException("Expected end of the object '}', but had 'EOF' instead at path: \$\nJSON input: {")
        )
        assertTrue(VehicleSmartAdvisorService.isTransientAiFailure(sseJsonEof))
        assertTrue(VehicleSmartAdvisorService.formatAiFailureMessageAr(sseJsonEof).contains("الإنترنت"))
        assertTrue(
            VehicleSmartAdvisorService.formatAiFailureMessageAr(
                IllegalStateException("Gemini Developer API is overloaded. Please try again later.")
            ).contains("ضغط مؤقت")
        )
        assertFalse(
            VehicleSmartAdvisorService.isTransientAiFailure(
                newUnknownAiException("Invalid request", IllegalArgumentException("Bad prompt argument"))
            )
        )

        // 8. Male Arabic TTS voice ranking & calm Athkar phrasing
        val selectedVoice = selectPreferredMaleArabicVoiceName(
            listOf(
                VoiceCandidateInfo(
                    name = "ar-xa-x-arz-local",
                    languageTag = "ar-XA",
                    isNetworkRequired = false,
                    features = setOf("female")
                ),
                VoiceCandidateInfo(
                    name = "ar-xa-x-ard-network",
                    languageTag = "ar-XA",
                    isNetworkRequired = true,
                    features = setOf("male")
                ),
                VoiceCandidateInfo(
                    name = "ar-sa-x-arc-local",
                    languageTag = "ar-SA",
                    isNetworkRequired = false,
                    features = emptySet()
                )
            )
        )
        assertEquals("ar-sa-x-arc-local", selectedVoice)

        val preparedPowerAthkar = prepareAthkarSpeechText(SmartVehicleLibrary.ATHKAR_SCREEN_POWER_TEXT)
        assertTrue(preparedPowerAthkar.contains("تَوَكَّلْتُ"))
        assertTrue(preparedPowerAthkar.contains("،،"))
    }

    @Test
    fun bundledOfflineAthkarAudioMappingWorks() {
        assertEquals(
            R.raw.athkar_screen_power_clip,
            com.example.data.audio.resolveAthkarRawRes(
                com.example.data.advisor.AthkarKind.SCREEN_POWER,
                SmartVehicleLibrary.ATHKAR_SCREEN_POWER_TEXT
            )
        )
        assertEquals(
            R.raw.athkar_exit_home_clip,
            com.example.data.audio.resolveAthkarRawRes(
                com.example.data.advisor.AthkarKind.EXIT_HOME,
                SmartVehicleLibrary.ATHKAR_EXIT_HOME_TEXT
            )
        )
        assertEquals(
            R.raw.athkar_riding_clip,
            com.example.data.audio.resolveAthkarRawRes(
                com.example.data.advisor.AthkarKind.RIDING,
                "سبحان الذي سخر لنا هذا"
            )
        )
        assertEquals(
            R.raw.athkar_travel_clip,
            com.example.data.audio.resolveAthkarRawRes(
                com.example.data.advisor.AthkarKind.TRAVEL,
                "اللهم إنا نسألك في سفرنا هذا البر والتقوى"
            )
        )
        assertEquals(
            R.raw.athkar_screen_power_clip,
            com.example.data.audio.resolveAthkarRawRes(
                null,
                SmartVehicleLibrary.ATHKAR_SCREEN_POWER_TEXT
            )
        )
        assertEquals(
            R.raw.athkar_exit_home_clip,
            com.example.data.audio.resolveAthkarRawRes(
                null,
                SmartVehicleLibrary.ATHKAR_EXIT_HOME_TEXT
            )
        )
        assertEquals(
            R.raw.athkar_riding_clip,
            com.example.data.audio.resolveAthkarRawRes(
                null,
                "سبحان الذي سخر لنا هذا وما كنا له مقرنين"
            )
        )
        assertEquals(
            R.raw.athkar_travel_clip,
            com.example.data.audio.resolveAthkarRawRes(
                null,
                "اللهم إنا نسألك في سفرنا هذا البر والتقوى"
            )
        )
    }

    @Test
    fun vinDecodingReferenceSpecsAndExpandedAdvisorWork() {
        // 1. Offline ISO 3779 decoding & strict validation
        val pradoVin = com.example.data.advisor.VehicleVinDecoder.decodeOffline("jtebu3fj5nk123456")
        assertTrue(pradoVin.isValidFormat)
        assertEquals("JTEBU3FJ5NK123456", pradoVin.normalizedVin)
        assertEquals("Toyota", pradoVin.makeEn)
        assertEquals("تويوتا", pradoVin.makeAr)
        assertEquals("2022", pradoVin.modelYear)
        assertEquals("اليابان", pradoVin.countryAr)

        val havalVin = com.example.data.advisor.VehicleVinDecoder.decodeOffline("LGWFF7A56NH000123")
        assertTrue(havalVin.isValidFormat)
        assertEquals("هافال / جريت وول", havalVin.makeAr)
        assertEquals("الصين", havalVin.countryAr)
        assertEquals("2022", havalVin.modelYear)

        val jeepVin = com.example.data.advisor.VehicleVinDecoder.decodeOffline("1C4PJLAB5GW123456")
        assertTrue(jeepVin.isValidFormat)
        assertEquals("Jeep", jeepVin.makeEn)
        assertEquals("جيب", jeepVin.makeAr)
        assertEquals("2016", jeepVin.modelYear)
        assertEquals("الولايات المتحدة", jeepVin.countryAr)

        val invalidShort = com.example.data.advisor.VehicleVinDecoder.decodeOffline("JTEBU3FJ5")
        assertFalse(invalidShort.isValidFormat)
        assertNotNull(invalidShort.errorAr)

        val invalidLetterO = com.example.data.advisor.VehicleVinDecoder.decodeOffline("1C4PJLAB5GW12345O")
        assertFalse(invalidLetterO.isValidFormat)
        assertTrue(invalidLetterO.errorAr?.contains("O") == true)

        // 2. NHTSA vPIC JSON merging (full confirmed vs GCC make-only)
        val nhtsaFullJson = """
            {"Results":[{"Make":"JEEP","Model":"Cherokee","ModelYear":"2016","DisplacementL":"3.2","EngineCylinders":"6","Turbo":"No","FuelTypePrimary":"Gasoline","DriveType":"4WD"}]}
        """.trimIndent()
        val mergedJeep = com.example.data.advisor.VehicleVinDecoder.mergeNhtsaResponse(jeepVin, nhtsaFullJson)
        assertTrue(mergedJeep.isModelConfirmedByRegistry)
        assertEquals("Cherokee", mergedJeep.model)
        assertTrue(mergedJeep.engineSummary.contains("3.2L"))
        assertTrue(mergedJeep.engineSummary.contains("6"))

        val nhtsaEmptyModelJson = """{"Results":[{"Make":"GREAT WALL","Model":"","ModelYear":"2022"}]}"""
        val mergedHaval = com.example.data.advisor.VehicleVinDecoder.mergeNhtsaResponse(havalVin, nhtsaEmptyModelJson)
        assertFalse(mergedHaval.isModelConfirmedByRegistry)
        assertEquals("2022", mergedHaval.modelYear)

        // 3. Verified baseline reference specs & JSON round-trip
        val pradoSpecs = com.example.data.advisor.VehicleVinDecoder.fallbackReferenceSpecs(
            vehicleDisplayName = "تويوتا برادو",
            vehicleModelId = "toyota_prado_2022",
            vinMake = "تويوتا",
            vinModel = "برادو",
            vinYear = "2022"
        )
        assertTrue(pradoSpecs.normalEngineTempAr.contains("85"))
        assertTrue(pradoSpecs.normalGearboxTempAr.contains("70"))
        assertTrue(pradoSpecs.recommendedTirePsiAr.contains("PSI"))
        val roundTripped = com.example.data.advisor.VehicleReferenceSpecs.fromJsonStringOrNull(pradoSpecs.toJsonString())
        assertEquals(pradoSpecs, roundTripped)

        // 4. AI structured vehicle specs JSON parsing & VIN prompt inclusion
        val aiSpecsJson = """
            {
              "vehicleTitleAr": "جيب شيروكي 2016",
              "normalEngineTempAr": "90°C – 104°C طبيعي",
              "normalGearboxTempAr": "72°C – 96°C لقير ZF 9HP",
              "recommendedTirePsiAr": "35 PSI بارداً (تحقق من ملصق باب السائق)",
              "engineOilSpecAr": "5W-20 تخليقي MS-6395 كل 7,000 كم",
              "gearboxOilSpecAr": "Mopar 8&9 Speed ATF كل 60,000 كم",
              "coolantAndBatteryAr": "Mopar OAT البنفسجي • البطارية 12.6V",
              "commonIssuesSummaryAr": "تفقد مبرد الزيت والترموستات وتحديث TCM",
              "sourcesNoteAr": "كتيب مالك جيب شيروكي KL ومواصفات Mopar"
            }
        """.trimIndent()
        val parsedSpecs = VehicleSmartAdvisorService.parseStructuredSpecsJson(aiSpecsJson)
        assertEquals("جيب شيروكي 2016", parsedSpecs.vehicleTitleAr)
        assertTrue(parsedSpecs.isAiVerifiedForVin)

        val vinCtx = VehicleAdvicePromptContext(
            vehicleDisplayName = "جيب شيروكي 2016",
            vehicleModelId = "jeep_cherokee_2015",
            odometerKm = 118_000.0,
            speedKmh = 80,
            engineTempC = 95,
            gearboxTempC = 84,
            minTirePsi = 35,
            batteryVolts = 14.2f,
            weatherTempC = 42,
            weatherConditionAr = "مشمس حار",
            weatherWindKmh = 14,
            topDueMaintenanceSummaryAr = "زيت المحرك (50%)",
            vehicleVin = "1C4PJLAB5GW123456",
            vinMake = "جيب",
            vinModel = "Cherokee",
            vinYear = "2016",
            vinEngine = "3.2L • 6 سلندر",
            vinCountry = "الولايات المتحدة"
        )
        val specsPrompt = VehicleSmartAdvisorService().buildSpecsReportPrompt(vinCtx)
        assertTrue(specsPrompt.contains("1C4PJLAB5GW123456"))
        assertTrue(specsPrompt.contains("Cherokee"))

        // 5. Expanded Smart Library matches VIN make/model even on default visual model
        val vinMatchedPradoItems = SmartVehicleLibrary.libraryItemsForVehicle(
            vehicleModelId = "haval_h9_2022",
            vinMake = "تويوتا",
            vinModel = "برادو"
        )
        assertTrue(vinMatchedPradoItems.any { it.id == "prado_4wd_exercise" })
        assertTrue(vinMatchedPradoItems.any { it.id == "prado_atf_fuel_filter" })
        assertTrue(vinMatchedPradoItems.any { it.id == "specs_normal_engine_temp" })
        assertTrue(vinMatchedPradoItems.any { it.id == "specs_normal_gearbox_temp" })
    }

    @Test
    fun settingsTabsAndArabicSearchWork() {
        // 1. All 6 main settings sections have >= 2 inner sub-tabs, and every sub-tab shows >= 1 card
        assertEquals(6, com.example.ui.screens.CustomizationSection.entries.size)
        com.example.ui.screens.CustomizationSection.entries.forEach { section ->
            val subTabs = section.subTabs()
            assertTrue("Section ${section.id} should have >= 2 inner sub-tabs", subTabs.size >= 2)
            subTabs.forEach { subTab ->
                val visibleCards = com.example.ui.screens.SettingsCardKey.entries.filter { card ->
                    com.example.ui.screens.SettingsSearchHelper.isCardVisible(
                        card = card,
                        selectedSection = section,
                        selectedSubTab = subTab,
                        searchQuery = "",
                        matchedKeys = emptySet()
                    )
                }
                assertTrue("Sub-tab ${subTab.id} should show at least 1 card", visibleCards.isNotEmpty())
            }
        }

        // 2. Verify Themes inner sub-tabs split Ready Themes, Wallpapers, and All Together cleanly
        assertTrue(
            com.example.ui.screens.SettingsSearchHelper.isCardVisible(
                card = com.example.ui.screens.SettingsCardKey.THEMES_PRESETS,
                selectedSection = com.example.ui.screens.CustomizationSection.THEMES,
                selectedSubTab = com.example.ui.screens.SettingsSubTab.READY_THEMES,
                searchQuery = "",
                matchedKeys = emptySet()
            )
        )
        assertTrue(
            !com.example.ui.screens.SettingsSearchHelper.isCardVisible(
                card = com.example.ui.screens.SettingsCardKey.BACKGROUND_SCENES,
                selectedSection = com.example.ui.screens.CustomizationSection.THEMES,
                selectedSubTab = com.example.ui.screens.SettingsSubTab.READY_THEMES,
                searchQuery = "",
                matchedKeys = emptySet()
            )
        )
        assertTrue(
            com.example.ui.screens.SettingsSearchHelper.isCardVisible(
                card = com.example.ui.screens.SettingsCardKey.BACKGROUND_SCENES,
                selectedSection = com.example.ui.screens.CustomizationSection.THEMES,
                selectedSubTab = com.example.ui.screens.SettingsSubTab.THEMES_AND_WALLPAPERS,
                searchQuery = "",
                matchedKeys = emptySet()
            )
        )

        // 3. Arabic normalization handles hamza, taa marbuta, alif maqsura, and diacritics
        assertEquals(
            com.example.ui.screens.SettingsSearchHelper.normalizeArabicSearchText("الأذكار"),
            com.example.ui.screens.SettingsSearchHelper.normalizeArabicSearchText("الاذكار")
        )
        assertEquals(
            com.example.ui.screens.SettingsSearchHelper.normalizeArabicSearchText("الشفافية"),
            com.example.ui.screens.SettingsSearchHelper.normalizeArabicSearchText("الشفافيه")
        )

        // 4. Cross-tab search finds exact settings cards in Arabic and English (including split VIN & Athkar cards)
        assertTrue(
            com.example.ui.screens.SettingsCardKey.SMART_COACH_VIN in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("رقم الشاصي")
        )
        assertTrue(
            com.example.ui.screens.SettingsCardKey.SMART_COACH_VIN in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("VIN")
        )
        assertTrue(
            com.example.ui.screens.SettingsCardKey.ATHKAR_HOME in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("اذكار")
        )
        assertTrue(
            com.example.ui.screens.SettingsCardKey.OBD2_CONNECTION in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("OBD")
        )
        assertTrue(
            com.example.ui.screens.SettingsCardKey.SAFETY_THRESHOLDS in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("حرارة القير")
        )
        assertTrue(
            com.example.ui.screens.SettingsCardKey.THEMES_PRESETS in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("ثيمات")
        )
        assertTrue(
            com.example.ui.screens.SettingsCardKey.BACKGROUND_SCENES in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("برج المملكة")
        )
        assertTrue(
            com.example.ui.screens.SettingsCardKey.BACKGROUND_SCENES in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("الفيصلية")
        )
        assertTrue(
            com.example.ui.screens.SettingsCardKey.TYPOGRAPHY in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("الخط")
        )
        assertTrue(
            com.example.ui.screens.SettingsCardKey.APP_UPDATES in
                com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("تحديث")
        )
        assertTrue(
            com.example.ui.screens.SettingsSearchHelper.matchingCardKeys("كلمةغيرموجودة12345").isEmpty()
        )
    }

    @Test
    fun comprehensiveSecurityAuditHardeningGuardsWork() {
        // 1. Official Android system package installer check rejects spoofed package names
        assertTrue(
            AppUpdateInstaller.isOfficialSystemInstallerPackage(
                applicationFlags = ApplicationInfo.FLAG_SYSTEM,
                packageName = "com.android.packageinstaller"
            )
        )
        assertTrue(
            AppUpdateInstaller.isOfficialSystemInstallerPackage(
                applicationFlags = ApplicationInfo.FLAG_UPDATED_SYSTEM_APP,
                packageName = "com.google.android.packageinstaller"
            )
        )
        assertFalse(
            AppUpdateInstaller.isOfficialSystemInstallerPackage(
                applicationFlags = 0,
                packageName = "com.evil.packageinstaller"
            )
        )
        assertFalse(
            AppUpdateInstaller.isOfficialSystemInstallerPackage(
                applicationFlags = ApplicationInfo.FLAG_SYSTEM,
                packageName = ""
            )
        )

        // 2. Trusted HTTPS update redirect URL allowlist
        assertTrue(
            AppUpdateChecker.isTrustedUpdateRedirectUrl(
                "https://github.com/abodos1-cpu/HAVAL3/releases/download/v3.5-b71/car-launcher.apk"
            )
        )
        assertTrue(
            AppUpdateChecker.isTrustedUpdateRedirectUrl(
                "https://objects.githubusercontent.com/github-production-release-asset-2e65be/car-launcher.apk"
            )
        )
        assertTrue(
            AppUpdateChecker.isTrustedUpdateRedirectUrl(
                "https://release-assets.githubusercontent.com/github-production-release-asset/12345"
            )
        )
        assertFalse(
            AppUpdateChecker.isTrustedUpdateRedirectUrl(
                "http://objects.githubusercontent.com/github-production-release-asset/car-launcher.apk"
            )
        )
        assertFalse(
            AppUpdateChecker.isTrustedUpdateRedirectUrl(
                "https://evil-cdn.example.com/car-launcher.apk"
            )
        )
        assertFalse(
            AppUpdateChecker.isTrustedUpdateRedirectUrl(
                "https://github.com/other-org/HAVAL3/releases/download/v1/car-launcher.apk"
            )
        )
        assertFalse(
            AppUpdateChecker.isTrustedUpdateRedirectUrl(
                "https://user:pass@objects.githubusercontent.com/car-launcher.apk"
            )
        )

        // 3. Embedded map WebView tile URL allowlist & CSP header
        assertTrue(isAllowedWebMapTileUrl("https://mt0.google.com/vt/lyrs=m,traffic&hl=ar&x=10&y=20&z=14"))
        assertTrue(isAllowedWebMapTileUrl("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/14/20/10"))
        assertTrue(isAllowedWebMapTileUrl("https://a.basemaps.cartocdn.com/dark_all/14/10/20.png"))
        assertTrue(isAllowedWebMapTileUrl("https://tile.openstreetmap.org/14/10/20.png"))
        assertTrue(isAllowedWebMapTileUrl("https://localhost/"))
        assertFalse(isAllowedWebMapTileUrl("http://mt0.google.com/vt/lyrs=m&x=1&y=2&z=3"))
        assertFalse(isAllowedWebMapTileUrl("https://tracker.evil.example/pixel.png"))
        assertFalse(isAllowedWebMapTileUrl("https://mt0.google.com/maps/account"))
        assertFalse(isAllowedWebMapTileUrl("file:///etc/passwd"))
        val mapHtml = buildLiveGoogleTileMapHtml(24.7136, 46.6753, 0f, 15, LiveMapStyleMode.NIGHT_TRAFFIC)
        assertTrue(mapHtml.contains("Content-Security-Policy"))
        assertTrue(mapHtml.contains("connect-src 'none'"))

        // 4. Sensitive data redaction in logs (email, bearer token, API key, VIN)
        val rawLog = "Auth error for driver.test@example.com with Bearer eyJhbGciOiJIUzI1NiJ9.abc on VIN 1C4PJLAB5GW123456 ?key=secret123"
        val redacted = LogSanitizer.redactSensitiveData(rawLog)
        assertFalse(redacted.contains("driver.test@example.com"))
        assertFalse(redacted.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(redacted.contains("1C4PJLAB5GW123456"))
        assertFalse(redacted.contains("secret123"))
        assertTrue(redacted.contains("[REDACTED_EMAIL]"))
        assertTrue(redacted.contains("[REDACTED_TOKEN]"))
        assertTrue(redacted.contains("[REDACTED_VIN]"))

        // 5. Bounded HTTP reader enforces exact byte ceiling
        val okPayload = "hello-cockpit".toByteArray(Charsets.UTF_8)
        assertEquals(
            "hello-cockpit",
            BoundedHttpReader.readBoundedUtf8(ByteArrayInputStream(okPayload), maxBytes = okPayload.size)
        )
        assertNull(
            BoundedHttpReader.readBoundedUtf8(ByteArrayInputStream(okPayload), maxBytes = okPayload.size - 1)
        )
    }

    @Test
    fun obd2DtcDecodingParsingAndCatalogLookupWork() {
        // Standard 2-byte SAE J1979 decoding
        assertEquals("P0300", ObdDtcCatalog.decodeDtcBytes(0x03, 0x00))
        assertEquals("P0420", ObdDtcCatalog.decodeDtcBytes(0x04, 0x20))
        assertEquals("C0035", ObdDtcCatalog.decodeDtcBytes(0x40, 0x35))
        assertEquals("B1234", ObdDtcCatalog.decodeDtcBytes(0x92, 0x34))
        assertEquals("U0100", ObdDtcCatalog.decodeDtcBytes(0xC1, 0x00))
        assertNull(ObdDtcCatalog.decodeDtcBytes(0x00, 0x00))

        // ELM327 Mode 03 single-frame & CAN count-prefixed responses
        val mode03Single = ObdDtcCatalog.parseElm327DtcResponse("SEARCHING...\r\n43 03 00 04 20 00 00\r\n>", isPending = false)
        assertEquals(listOf("P0300", "P0420"), mode03Single)

        val mode03CanCount = ObdDtcCatalog.parseElm327DtcResponse("7E8 06 43 02 01 71 C1 00 >", isPending = false)
        assertEquals(listOf("P0171", "U0100"), mode03CanCount)

        // ELM327 Mode 07 pending DTCs & ISO-TP multi-frame
        val mode07Multi = ObdDtcCatalog.parseElm327DtcResponse(
            "0: 47 03 03 01 03 02\r\n1: 01 28 00 00\r\n>",
            isPending = true
        )
        assertEquals(listOf("P0301", "P0302", "P0128"), mode07Multi)

        assertTrue(ObdDtcCatalog.parseElm327DtcResponse("NO DATA\r\n>", isPending = false).isEmpty())

        // Offline Arabic catalog & unknown code fallback
        val known = ObdDtcCatalog.lookup(" p0300 ")
        assertEquals("P0300", known.code)
        assertEquals(DtcSeverity.CRITICAL, known.severity)
        assertTrue(known.titleAr.contains("تقطيع"))

        val unknown = ObdDtcCatalog.lookup("U129F", isPending = true)
        assertEquals("U129F", unknown.code)
        assertTrue(unknown.isPending)
        assertTrue(unknown.titleAr.contains("CAN"))
    }

    @Test
    fun offRoadMathAutoDayNightDocumentsTravelRestAndBackupWork() {
        // 1. Off-Road Inclinometer & Offline Waypoint Math
        assertEquals(TiltSafetyLevel.SAFE, OffRoadNavigationMath.evaluateTiltSafety(5f, -10f))
        assertEquals(TiltSafetyLevel.CAUTION, OffRoadNavigationMath.evaluateTiltSafety(16f, 4f))
        assertEquals(TiltSafetyLevel.DANGER, OffRoadNavigationMath.evaluateTiltSafety(8f, -26f))

        // Due North ~1.11 km (0.01 deg latitude)
        val northGuidance = OffRoadNavigationMath.computeWaypointGuidance(
            currentLat = 24.7000,
            currentLon = 46.6700,
            currentHeadingDeg = 90f, // car facing East -> North target is 270 deg relative (left)
            targetLat = 24.7100,
            targetLon = 46.6700
        )
        assertTrue("Expected ~1112m, got ${northGuidance.distanceMeters}", northGuidance.distanceMeters in 1080.0..1140.0)
        assertTrue("Expected bearing ~0 deg, got ${northGuidance.bearingDeg}", northGuidance.bearingDeg < 2f || northGuidance.bearingDeg > 358f)
        assertEquals(270f, northGuidance.relativeArrowDeg, 2f)
        assertEquals("شمال", northGuidance.directionAr)
        assertTrue(OffRoadNavigationMath.formatOfflineDistanceAr(8.0).contains("وصلت"))

        // 2. Auto Day/Night by Sunrise & Maghrib
        val minuteMs = 60_000L
        assertTrue(PrayerTimesCalculator.isSolarNightTime(nowMillis = 5 * 60 * minuteMs, sunriseMillis = (6 * 60 + 15) * minuteMs, maghribMillis = (17 * 60 + 20) * minuteMs))
        assertFalse(PrayerTimesCalculator.isSolarNightTime(nowMillis = 12 * 60 * minuteMs, sunriseMillis = (6 * 60 + 15) * minuteMs, maghribMillis = (17 * 60 + 20) * minuteMs))
        assertTrue(PrayerTimesCalculator.isSolarNightTime(nowMillis = 18 * 60 * minuteMs, sunriseMillis = (6 * 60 + 15) * minuteMs, maghribMillis = (17 * 60 + 20) * minuteMs))

        // 3. Official Vehicle Documents Expiry Evaluator
        val todayEpoch = VehicleDocumentsEvaluator.parseIsoDateToEpochDay("2026-12-18")!!
        val expiredDoc = VehicleDocumentsEvaluator.evaluateDocument(VehicleDocumentType.ISTIMARA, "2026-12-10", todayEpoch)
        val urgentDoc = VehicleDocumentsEvaluator.evaluateDocument(VehicleDocumentType.INSURANCE, "2027-01-05", todayEpoch)
        val okDoc = VehicleDocumentsEvaluator.evaluateDocument(VehicleDocumentType.FAHAS, "2027-06-01", todayEpoch)
        val invalidDoc = VehicleDocumentsEvaluator.evaluateDocument(VehicleDocumentType.FAHAS, "2026-02-31", todayEpoch)
        assertEquals(DocumentExpiryStatus.EXPIRED, expiredDoc.status)
        assertEquals(-8L, expiredDoc.daysRemaining)
        assertEquals(DocumentExpiryStatus.URGENT_30_DAYS, urgentDoc.status)
        assertEquals(18L, urgentDoc.daysRemaining)
        assertEquals(DocumentExpiryStatus.OK, okDoc.status)
        assertEquals(DocumentExpiryStatus.UNSET, invalidDoc.status)

        val banner = VehicleDocumentsEvaluator.buildUrgentAlertBannerText(listOf(expiredDoc, urgentDoc, okDoc))
        assertNotNull(banner)
        assertTrue(banner!!.contains("الاستمارة"))
        assertTrue(banner.contains("تأمين"))
        assertFalse(banner.contains("الفحص الدوري"))

        // 4. Highway Travel Rest Tracker (alert at 60 min, reset after 10 min parked)
        val tracker = TravelRestTracker()
        assertFalse(tracker.onTick(speedKmh = 110, deltaSeconds = 30 * 60L, enabled = true, intervalMinutes = 60))
        assertEquals(30, tracker.continuousDrivingMinutes())
        assertTrue(tracker.onTick(speedKmh = 110, deltaSeconds = 30 * 60L, enabled = true, intervalMinutes = 60))
        assertFalse(tracker.onTick(speedKmh = 110, deltaSeconds = 10 * 60L, enabled = true, intervalMinutes = 60))
        // 10 minutes parked resets fatigue timer
        assertFalse(tracker.onTick(speedKmh = 0, deltaSeconds = 600L, enabled = true, intervalMinutes = 60))
        assertEquals(0, tracker.continuousDrivingMinutes())

        // 5. Backup Manager validation & Settings Search discovery
        assertTrue(CockpitBackupManager.parseBackupJson("").isFailure)
        assertTrue(CockpitBackupManager.parseBackupJson("a".repeat(CockpitBackupManager.MAX_BACKUP_BYTES + 10)).isFailure)
        assertTrue(CockpitBackupManager.suggestedBackupFileName().endsWith(".json"))

        assertTrue(SettingsCardKey.AUTO_DAY_NIGHT in SettingsSearchHelper.matchingCardKeys("ليلي تلقائي"))
        assertTrue(SettingsCardKey.TRAVEL_DOCUMENTS in SettingsSearchHelper.matchingCardKeys("الاستمارة"))
        assertTrue(SettingsCardKey.BACKUP_RESTORE in SettingsSearchHelper.matchingCardKeys("نسخ احتياطي"))

        // Verify Backup round-trip when org.json is available on classpath
        val sampleSettings = CockpitSettings(
            autoDayNightEnabled = true,
            autoNightEyeComfortLevel = 0.45f,
            istimaraExpiryIso = "2027-08-15",
            travelRestIntervalMinutes = 90
        )
        val sampleItems = listOf(
            MaintenanceItemEntity(
                id = "engine_oil",
                titleAr = "زيت المحرك",
                subtitleAr = "5W-30",
                intervalKm = 10_000,
                lastServiceKm = 45_000.0,
                lastServiceDateMillis = 1_700_000_000_000L,
                sortOrder = 1
            )
        )
        val sampleHistory = listOf(
            ServiceHistoryEntity(
                id = 1L,
                itemId = "engine_oil",
                itemTitleAr = "زيت المحرك",
                odometerKm = 45_000.0,
                serviceDateMillis = 1_700_000_000_000L,
                notes = "الوكالة"
            )
        )
        val exported = try {
            CockpitBackupManager.exportToJson(sampleSettings, sampleItems, sampleHistory, nowMillis = 1_750_000_000_000L)
        } catch (e: RuntimeException) {
            if (e.message?.contains("not mocked") == true) "" else throw e
        }
        if (exported.contains(CockpitBackupManager.BACKUP_FORMAT_ID)) {
            val restored = CockpitBackupManager.parseBackupJson(exported).getOrThrow()
            assertEquals(true, restored.settings.autoDayNightEnabled)
            assertEquals(0.45f, restored.settings.autoNightEyeComfortLevel, 0.01f)
            assertEquals("2027-08-15", restored.settings.istimaraExpiryIso)
            assertEquals(90, restored.settings.travelRestIntervalMinutes)
            assertEquals(1, restored.maintenanceItems.size)
            assertEquals("engine_oil", restored.maintenanceItems.first().id)
            assertEquals(1, restored.serviceHistory.size)
            assertEquals("الوكالة", restored.serviceHistory.first().notes)
            assertTrue(CockpitBackupManager.parseBackupJson("""{"format":"wrong"}""").isFailure)
        }
    }

    @Test
    fun periodicSmartTipsAndCommunityReportsWorkCorrectly() {
        val threeDaysMs = SmartVehicleLibrary.PERIODIC_TIPS_REFRESH_INTERVAL_MS
        assertEquals(3L * 24L * 60L * 60L * 1_000L, threeDaysMs)

        val baseTime = 1_760_000_000_000L
        val h9Key = SmartVehicleLibrary.buildPeriodicTipsVehicleKey(
            vehicleModelId = "haval_h9_2022",
            vehicleName = "هافال H9 2022"
        )
        val pradoKey = SmartVehicleLibrary.buildPeriodicTipsVehicleKey(
            vehicleModelId = "toyota_prado",
            vehicleName = "تويوتا برادو"
        )

        // Never refreshed -> due
        assertTrue(
            SmartVehicleLibrary.isPeriodicTipsRefreshDue(
                lastRefreshMillis = 0L,
                nowMillis = baseTime,
                cachedVehicleKey = "",
                currentVehicleKey = h9Key,
                cachedItemCount = 0
            )
        )
        // Fresh within 3 days with >= 5 items and matching vehicle -> not due
        assertTrue(
            !SmartVehicleLibrary.isPeriodicTipsRefreshDue(
                lastRefreshMillis = baseTime,
                nowMillis = baseTime + (2L * 24L * 60L * 60L * 1_000L),
                cachedVehicleKey = h9Key,
                currentVehicleKey = h9Key,
                cachedItemCount = 6
            )
        )
        // >= 3 days elapsed -> due
        assertTrue(
            SmartVehicleLibrary.isPeriodicTipsRefreshDue(
                lastRefreshMillis = baseTime,
                nowMillis = baseTime + threeDaysMs,
                cachedVehicleKey = h9Key,
                currentVehicleKey = h9Key,
                cachedItemCount = 6
            )
        )
        // Fewer than 5 cached items -> due
        assertTrue(
            SmartVehicleLibrary.isPeriodicTipsRefreshDue(
                lastRefreshMillis = baseTime,
                nowMillis = baseTime + 60_000L,
                cachedVehicleKey = h9Key,
                currentVehicleKey = h9Key,
                cachedItemCount = 4
            )
        )
        // Vehicle switched -> due
        assertTrue(
            SmartVehicleLibrary.isPeriodicTipsRefreshDue(
                lastRefreshMillis = baseTime,
                nowMillis = baseTime + 60_000L,
                cachedVehicleKey = h9Key,
                currentVehicleKey = pradoKey,
                cachedItemCount = 6
            )
        )

        // Mandatory verification disclaimer enforcement
        val enforcedBlank = SmartVehicleLibrary.ensureCommunityVerificationDisclaimer("")
        assertTrue(enforcedBlank.contains(SmartVehicleLibrary.REQUIRED_VERIFICATION_PHRASE_AR))
        val enforcedCustom = SmartVehicleLibrary.ensureCommunityVerificationDisclaimer("ملاحظة من قروبات الملاك")
        assertTrue(enforcedCustom.contains(SmartVehicleLibrary.REQUIRED_VERIFICATION_PHRASE_AR))
        val enforcedBody = SmartVehicleLibrary.ensureBodyContainsVerificationPhrase("افحص كوع الماء البلاستيكي.")
        assertTrue(enforcedBody.contains(SmartVehicleLibrary.REQUIRED_VERIFICATION_PHRASE_AR))
        val enforcedBanner = SmartVehicleLibrary.ensureShortBannerContainsVerificationHint("تفقد كوع الماء")
        assertTrue(enforcedBanner.contains(SmartVehicleLibrary.REQUIRED_VERIFICATION_PHRASE_AR))

        // Curated Haval H9 2022 library includes plastic coolant elbow behind engine with community flag & disclaimer
        val h9Items = SmartVehicleLibrary.libraryItemsForVehicle("haval_h9_2022")
        val coolantElbow = h9Items.firstOrNull { it.id == "h9_community_coolant_elbow" }
        assertNotNull(coolantElbow)
        assertTrue(coolantElbow!!.isCommunityReport)
        assertTrue(coolantElbow.titleAr.contains("كوع الماء"))
        assertTrue(coolantElbow.fullBodyAr.contains(SmartVehicleLibrary.REQUIRED_VERIFICATION_PHRASE_AR))
        assertTrue(coolantElbow.verificationNoteAr.contains(SmartVehicleLibrary.REQUIRED_VERIFICATION_PHRASE_AR))

        // Community reports appear under BOTH COMMUNITY_REPORTS and MAINTENANCE tabs
        val communityFiltered = SmartVehicleLibrary.filterItems("haval_h9_2022", SmartAdviceCategory.COMMUNITY_REPORTS)
        assertTrue(communityFiltered.any { it.id == "h9_community_coolant_elbow" })
        val maintFiltered = SmartVehicleLibrary.filterItems("haval_h9_2022", SmartAdviceCategory.MAINTENANCE)
        assertTrue(maintFiltered.any { it.id == "h9_community_coolant_elbow" })

        // Dynamic 3-day refreshed tips appear first and participate in contextual banner selection
        val dynamicBatch = listOf(
            SmartAdviceItem(
                id = "ai_periodic_test_1",
                category = SmartAdviceCategory.COMMUNITY_REPORTS,
                titleAr = "ملاحظة ملاك محدثة: فحص حساس الأكسجين",
                shortBannerAr = "ملاحظة متكررة من الملاك (أرجو التأكد والبحث للتأكيد)",
                fullBodyAr = "تفاصيل الملاحظة — أرجو التأكد والبحث للتأكيد",
                isAiGenerated = true,
                isCommunityReport = true,
                verificationNoteAr = SmartVehicleLibrary.COMMUNITY_VERIFICATION_DISCLAIMER_AR,
                generatedAtMillis = baseTime
            )
        )
        val merged = SmartVehicleLibrary.libraryItemsForVehicle(
            vehicleModelId = "haval_h9_2022",
            dynamicRefreshedTips = dynamicBatch
        )
        assertEquals("ai_periodic_test_1", merged.first().id)

        // Batch AI prompt enforces 3-day schedule, >=5 tips, social media owner reports, and disclaimer phrase
        val advisor = VehicleSmartAdvisorService()
        val prompt = advisor.buildPeriodicTipsBatchPrompt(
            ctx = VehicleAdvicePromptContext(
                vehicleDisplayName = "هافال H9 2022",
                vehicleModelId = "haval_h9_2022",
                odometerKm = 95_000.0,
                speedKmh = 0,
                engineTempC = 90,
                gearboxTempC = 82,
                minTirePsi = 34,
                batteryVolts = 14.1f,
                weatherTempC = 41,
                weatherConditionAr = "مشمس",
                weatherWindKmh = 18,
                topDueMaintenanceSummaryAr = "زيت المحرك (60%)"
            ),
            previousTitles = listOf("نصيحة سابقة"),
            nowMillis = baseTime
        )
        assertTrue(prompt.contains("3 أيام"))
        assertTrue(prompt.contains("5 نصائح"))
        assertTrue(prompt.contains("السوشال ميديا"))
        assertTrue(prompt.contains(SmartVehicleLibrary.REQUIRED_VERIFICATION_PHRASE_AR))
    }

    @Test
    fun offRoadProModeEngineAndSandSafetyWorkCorrectly() {
        // 1. Home Screen 1-tap Off-Road quick-switch widget registered in defaults & layout positions
        assertTrue("offroad_mode" in DEFAULT_HOME_MIDDLE_WIDGETS_ORDER)
        val widePos = resolveDefaultMiddleWidgetPosition("offroad_mode", isWide = true)
        val compactPos = resolveDefaultMiddleWidgetPosition("offroad_mode", isWide = false)
        assertTrue(widePos.first in 0.05f..0.95f && widePos.second in 0.05f..0.95f)
        assertTrue(compactPos.first in 0.05f..0.95f && compactPos.second in 0.05f..0.95f)

        // 2. Slope Grade % math
        assertEquals(0, OffRoadNavigationMath.computeSlopeGradePercent(0f))
        assertEquals(100, OffRoadNavigationMath.computeSlopeGradePercent(45f))
        assertTrue(OffRoadNavigationMath.computeSlopeGradePercent(15f) in 26..28)
        assertTrue(OffRoadNavigationMath.computeSlopeGradePercent(-20f) in -38..-35)

        // 3. ISA Barometer estimate from altitude (matches sea level ~1013 hPa & Riyadh ~600m ~943 hPa)
        val seaLevelHpa = OffRoadNavigationMath.estimateStandardPressureHpa(0.0)!!
        val riyadhHpa = OffRoadNavigationMath.estimateStandardPressureHpa(600.0)!!
        assertEquals(1013.25f, seaLevelHpa, 0.5f)
        assertTrue("Expected ~943 hPa at 600m, got $riyadhHpa", riyadhHpa in 938f..948f)

        // 4. Emergency DMS Coordinates formatting
        val dms = OffRoadNavigationMath.formatCoordinatesDms(24.7136, 46.6753)
        assertTrue(dms.contains("24°42'"))
        assertTrue(dms.contains("N"))
        assertTrue(dms.contains("46°40'"))
        assertTrue(dms.contains("E"))
        assertTrue(OffRoadNavigationMath.formatCoordinatesDms(null, null).contains("GPS"))

        // 5. Sunset / Darkness countdown (daytime, <= 45m warning, after sunset)
        val maghrib = 1_760_000_000_000L
        val daytime = OffRoadNavigationMath.computeSunsetCountdown(maghrib, "5:30 م", maghrib - 120 * 60_000L)
        assertFalse(daytime.isApproachingDark)
        assertFalse(daytime.isAfterSunset)
        val soonDark = OffRoadNavigationMath.computeSunsetCountdown(maghrib, "5:30 م", maghrib - 30 * 60_000L)
        assertTrue(soonDark.isApproachingDark)
        assertFalse(soonDark.isAfterSunset)
        val afterDark = OffRoadNavigationMath.computeSunsetCountdown(maghrib, "5:30 م", maghrib + 10 * 60_000L)
        assertTrue(afterDark.isAfterSunset)

        // 6. Offline Breadcrumb Trail step filtering, total distance, local East/North radar projection, and bounded thinning
        val p0 = OffRoadTrailPoint(24.7000, 46.6700, 610.0, 1000L)
        assertTrue(OffRoadNavigationMath.shouldAppendTrailPoint(emptyList(), p0.latitude, p0.longitude))
        // Too close (< 15m) rejected
        assertFalse(OffRoadNavigationMath.shouldAppendTrailPoint(listOf(p0), 24.70002, 46.6700))
        // ~111m north accepted
        val p1 = OffRoadTrailPoint(24.7010, 46.6700, 612.0, 5000L)
        assertTrue(OffRoadNavigationMath.shouldAppendTrailPoint(listOf(p0), p1.latitude, p1.longitude))
        val distTotal = OffRoadNavigationMath.computeTrailTotalDistanceMeters(listOf(p0, p1))
        assertTrue("Expected ~111m, got $distTotal", distTotal in 105.0..118.0)

        val (eastM, northM) = OffRoadNavigationMath.localEastNorthMeters(p0.latitude, p0.longitude, p1.latitude, p1.longitude)
        assertEquals(0.0, eastM, 2.0)
        assertTrue("Expected ~111m north, got $northM", northM in 105.0..118.0)

        // Bounded thinning keeps start point intact and stays <= maxPoints
        var trail = listOf(p0)
        for (i in 1..25) {
            trail = OffRoadNavigationMath.appendTrailPointBounded(
                points = trail,
                point = OffRoadTrailPoint(24.7000 + i * 0.001, 46.6700, 610.0, 1000L + i * 1000L),
                maxPoints = 10
            )
        }
        assertTrue(trail.size <= 10)
        assertEquals(p0.latitude, trail.first().latitude, 1e-6)

        // 7. Sand-Exit Speed Reminder Tracker (>= 60 km/h sustained >= 45s while sand mode enabled)
        val sandTracker = SandExitReminderTracker(speedThresholdKmh = 60, sustainedDurationMs = 45_000L, reminderCooldownMs = 300_000L)
        val t0 = 1_000_000L
        assertFalse(sandTracker.onSample(sandTireModeEnabled = false, speedKmh = 80, nowMillis = t0))
        assertFalse(sandTracker.onSample(sandTireModeEnabled = true, speedKmh = 65, nowMillis = t0))
        assertFalse(sandTracker.onSample(sandTireModeEnabled = true, speedKmh = 70, nowMillis = t0 + 30_000L))
        assertTrue(sandTracker.onSample(sandTireModeEnabled = true, speedKmh = 72, nowMillis = t0 + 45_000L))
        // Cooldown prevents spamming right after trigger
        assertFalse(sandTracker.onSample(sandTireModeEnabled = true, speedKmh = 75, nowMillis = t0 + 60_000L))
        // Drops below 60 -> resets sustained timer
        assertFalse(sandTracker.onSample(sandTireModeEnabled = true, speedKmh = 30, nowMillis = t0 + 70_000L))

        // 8. Pre-dune & Exit-dune Checklist + Waypoint presets
        assertTrue(OffRoadNavigationMath.checklistItems.any { it.group == OffRoadChecklistGroup.PRE_DUNE })
        assertTrue(OffRoadNavigationMath.checklistItems.any { it.group == OffRoadChecklistGroup.EXIT_DUNE })
        assertEquals(OffRoadWaypointPreset.ASPHALT_ENTRY, OffRoadWaypointPreset.fromId("asphalt"))
    }

    @Test
    fun offRoadProFeaturesTerrainParserQrAndFuelGuardWork() {
        // 1. Haval H9 Terrain & Diff-Lock Advisor completeness
        assertEquals(6, com.example.data.telemetry.HavalH9TerrainAdvisor.profiles.size)
        com.example.data.telemetry.HavalTerrainId.entries.forEach { terrain ->
            val advice = com.example.data.telemetry.HavalH9TerrainAdvisor.adviceFor(terrain)
            assertTrue(advice.driveModeAr.isNotBlank())
            assertTrue(advice.diffLockAr.isNotBlank())
            assertTrue(advice.stepsAr.size >= 3)
        }

        // 2. Offline Coordinate & Google Maps URL Parser (Decimal, Arabic digits, Google Maps URLs, DMS)
        val dec = com.example.data.telemetry.OffRoadCoordinateParser.parse("24.7136, 46.6753")
        assertNotNull(dec)
        assertEquals(24.7136, dec!!.latitude, 1e-4)
        assertEquals(46.6753, dec.longitude, 1e-4)

        val arabicDec = com.example.data.telemetry.OffRoadCoordinateParser.parse("٢٤.٧١٣٦، ٤٦.٦٧٥٣")
        assertNotNull(arabicDec)
        assertEquals(24.7136, arabicDec!!.latitude, 1e-4)
        assertEquals(46.6753, arabicDec.longitude, 1e-4)

        val gmapsQuery = com.example.data.telemetry.OffRoadCoordinateParser.parse("https://maps.google.com/?q=24.81234,46.72345")
        assertNotNull(gmapsQuery)
        assertEquals(24.81234, gmapsQuery!!.latitude, 1e-5)
        assertEquals(46.72345, gmapsQuery.longitude, 1e-5)

        val gmapsAt = com.example.data.telemetry.OffRoadCoordinateParser.parse("https://www.google.com/maps/place/Camp/@25.12345,47.54321,15z")
        assertNotNull(gmapsAt)
        assertEquals(25.12345, gmapsAt!!.latitude, 1e-5)
        assertEquals(47.54321, gmapsAt.longitude, 1e-5)

        val gmapsBang = com.example.data.telemetry.OffRoadCoordinateParser.parse("https://www.google.com/maps/place/Test/data=!3m1!4b1!4m2!3m1!1s0x0!3d24.9911!4d46.8822")
        assertNotNull(gmapsBang)
        assertEquals(24.9911, gmapsBang!!.latitude, 1e-4)
        assertEquals(46.8822, gmapsBang.longitude, 1e-4)

        val dms = com.example.data.telemetry.OffRoadCoordinateParser.parse("24°42'49\"N 46°40'31\"E")
        assertNotNull(dms)
        assertEquals(24.7136, dms!!.latitude, 0.001)
        assertEquals(46.6753, dms.longitude, 0.001)

        // Invalid inputs rejected
        assertNull(com.example.data.telemetry.OffRoadCoordinateParser.parse("مرحبا بدون أرقام"))
        assertNull(com.example.data.telemetry.OffRoadCoordinateParser.parse("0.0, 0.0"))
        assertNull(com.example.data.telemetry.OffRoadCoordinateParser.parse("95.123, 46.675"))

        // 3. Pure-Kotlin ISO/IEC 18004 Offline QR Code Encoder
        val mapUrl = com.example.data.telemetry.OffRoadSosFormatter.buildGoogleMapsUrl(24.71360, 46.67530)
        assertTrue(mapUrl.startsWith("https://maps.google.com/?q="))
        val qr = com.example.data.telemetry.OfflineQrEncoder.encode(mapUrl)
        assertNotNull(qr)
        assertTrue("Expected version >= 3 for 45-byte URL", qr!!.version in 3..6)
        assertEquals(qr.version * 4 + 17, qr.size)
        // Verify top-left, top-right, bottom-left 7x7 finder pattern corners & centers
        assertTrue(qr.isDark(0, 0) && qr.isDark(3, 3) && qr.isDark(6, 6))
        assertFalse(qr.isDark(1, 1))
        assertFalse(qr.isDark(7, 0)) // white separator
        assertTrue(qr.isDark(qr.size - 1, 0) && qr.isDark(qr.size - 4, 3))
        assertTrue(qr.isDark(0, qr.size - 1) && qr.isDark(3, qr.size - 4))
        // Verify fixed dark module at (8, 4*version + 9)
        assertTrue(qr.isDark(8, 4 * qr.version + 9))
        // Verify SOS message formatting
        val sosMsg = com.example.data.telemetry.OffRoadSosFormatter.buildShareMessageAr(
            vehicleName = "هافال H9 2022",
            locationTitleAr = "موقعي الحالي",
            lat = 24.7136,
            lon = 46.6753,
            altitudeMeters = 620.0,
            situation = com.example.data.telemetry.OffRoadSosSituation.STUCK_SAND
        )
        assertTrue(sosMsg.contains("غراز بالرمل"))
        assertTrue(sosMsg.contains("هافال H9 2022"))
        assertTrue(sosMsg.contains("https://maps.google.com/?q="))

        // 5. Point-of-No-Return Desert Fuel Guard Calculator (Haval H9 80L, 1.8x heavy sand)
        val asphaltWp = com.example.data.telemetry.OffRoadWaypoint(
            id = "asphalt_1",
            labelAr = "مدخل الأسفلت",
            presetId = OffRoadWaypointPreset.ASPHALT_ENTRY.id,
            latitude = 24.7000,
            longitude = 46.6700
        )
        // 80% tank (~64L) at 21.6 L/100km -> ~296 km sand range; ~11 km north -> SAFE
        val safeFuel = com.example.data.telemetry.OffRoadFuelGuardCalculator.evaluate(
            fuelPercent = 80,
            tankLiters = 80,
            multiplier = com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND,
            currentLat = 24.8000,
            currentLon = 46.6700,
            waypoints = listOf(asphaltWp),
            trailPoints = emptyList()
        )
        assertEquals(com.example.data.telemetry.FuelGuardStatus.SAFE, safeFuel.status)
        assertTrue(safeFuel.extraOutboundMarginKm > 80f)

        // 15% tank (~12L) -> ~55 km sand range, ~55 km away -> TURN_BACK_NOW
        val turnBackFuel = com.example.data.telemetry.OffRoadFuelGuardCalculator.evaluate(
            fuelPercent = 15,
            tankLiters = 80,
            multiplier = com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND,
            currentLat = 25.2000,
            currentLon = 46.6700,
            waypoints = listOf(asphaltWp),
            trailPoints = emptyList()
        )
        assertEquals(com.example.data.telemetry.FuelGuardStatus.TURN_BACK_NOW, turnBackFuel.status)
        assertEquals(0f, turnBackFuel.extraOutboundMarginKm, 0.01f)

        // Direct Dashboard Range (km) mode: 420 km on dashboard / 1.8 heavy sand = 233.3 km sand range
        val dashHeavy = com.example.data.telemetry.OffRoadFuelGuardCalculator.evaluate(
            fuelPercent = 10, // ignored in dashboard range mode when OBD is not connected
            tankLiters = 80,
            multiplier = com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND,
            currentLat = 24.8000,
            currentLon = 46.6700,
            waypoints = listOf(asphaltWp),
            trailPoints = emptyList(),
            inputMode = com.example.data.telemetry.OffRoadFuelInputMode.DASHBOARD_RANGE_KM,
            isObdLiveFuel = false,
            dashboardRangeRemainingKm = 420f,
            dashboardRangeInitialKm = 420f
        )
        assertEquals(233.33f, dashHeavy.estimatedSandRangeKm, 0.5f)
        assertEquals(com.example.data.telemetry.FuelGuardStatus.SAFE, dashHeavy.status)

        // Same 420 km in 4L (x2.2) -> ~190.9 km sand range
        val dash4L = com.example.data.telemetry.OffRoadFuelGuardCalculator.evaluate(
            fuelPercent = 10,
            tankLiters = 80,
            multiplier = com.example.data.telemetry.SandFuelMultiplier.EXTREME_4L,
            currentLat = 24.8000,
            currentLon = 46.6700,
            waypoints = listOf(asphaltWp),
            trailPoints = emptyList(),
            inputMode = com.example.data.telemetry.OffRoadFuelInputMode.DASHBOARD_RANGE_KM,
            isObdLiveFuel = false,
            dashboardRangeRemainingKm = 420f,
            dashboardRangeInitialKm = 420f
        )
        assertEquals(190.9f, dash4L.estimatedSandRangeKm, 0.5f)

        // Low dashboard range (40 km / 1.8 = 22.2 km sand range <= 25 km floor) -> TURN_BACK_NOW
        val dashLow = com.example.data.telemetry.OffRoadFuelGuardCalculator.evaluate(
            fuelPercent = 80,
            tankLiters = 80,
            multiplier = com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND,
            currentLat = 24.7100,
            currentLon = 46.6700,
            waypoints = listOf(asphaltWp),
            trailPoints = emptyList(),
            inputMode = com.example.data.telemetry.OffRoadFuelInputMode.DASHBOARD_RANGE_KM,
            isObdLiveFuel = false,
            dashboardRangeRemainingKm = 40f,
            dashboardRangeInitialKm = 420f
        )
        assertEquals(com.example.data.telemetry.FuelGuardStatus.TURN_BACK_NOW, dashLow.status)

        // Live OBD overrides Dashboard Range mode
        val obdOverride = com.example.data.telemetry.OffRoadFuelGuardCalculator.evaluate(
            fuelPercent = 80,
            tankLiters = 80,
            multiplier = com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND,
            currentLat = 24.7100,
            currentLon = 46.6700,
            waypoints = listOf(asphaltWp),
            trailPoints = emptyList(),
            inputMode = com.example.data.telemetry.OffRoadFuelInputMode.DASHBOARD_RANGE_KM,
            isObdLiveFuel = true,
            dashboardRangeRemainingKm = 40f,
            dashboardRangeInitialKm = 420f
        )
        assertEquals(com.example.data.telemetry.FuelGuardStatus.SAFE, obdOverride.status)
        assertTrue(obdOverride.estimatedSandRangeKm > 250f)

        // Direct Remaining Liters mode: 50L at 21.6 L/100km (heavy sand) -> ~231.5 km sand range
        val litersSafe = com.example.data.telemetry.OffRoadFuelGuardCalculator.evaluate(
            fuelPercent = 10,
            tankLiters = 80,
            multiplier = com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND,
            currentLat = 24.8000,
            currentLon = 46.6700,
            waypoints = listOf(asphaltWp),
            trailPoints = emptyList(),
            inputMode = com.example.data.telemetry.OffRoadFuelInputMode.REMAINING_LITERS,
            isObdLiveFuel = false,
            remainingLitersInput = 50f,
            remainingLitersInitial = 60f
        )
        assertEquals(50f, litersSafe.remainingLiters, 0.01f)
        assertEquals(231.48f, litersSafe.estimatedSandRangeKm, 0.6f)
        assertEquals(com.example.data.telemetry.FuelGuardStatus.SAFE, litersSafe.status)

        // Low Remaining Liters (8L <= 10L critical floor) -> TURN_BACK_NOW
        val litersLow = com.example.data.telemetry.OffRoadFuelGuardCalculator.evaluate(
            fuelPercent = 80,
            tankLiters = 80,
            multiplier = com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND,
            currentLat = 24.7100,
            currentLon = 46.6700,
            waypoints = listOf(asphaltWp),
            trailPoints = emptyList(),
            inputMode = com.example.data.telemetry.OffRoadFuelInputMode.REMAINING_LITERS,
            isObdLiveFuel = false,
            remainingLitersInput = 8f,
            remainingLitersInitial = 60f
        )
        assertEquals(com.example.data.telemetry.FuelGuardStatus.TURN_BACK_NOW, litersLow.status)

        // GPS Auto-Decrement Tracker: ignores sub-8m jitter & >500m teleports, deducts real motion x multiplier & liters
        val gpsTracker = com.example.data.telemetry.OffRoadFuelGpsTracker()
        val t0 = 1_700_000_000_000L
        assertNull(gpsTracker.onGpsFix(24.70000, 46.67000, 25, com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND, 80, t0))
        // ~2m jitter ignored
        assertNull(gpsTracker.onGpsFix(24.70002, 46.67000, 25, com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND, 80, t0 + 2_000L))
        // ~111m real movement at 35 km/h over 12s -> deducts 0.111 * 1.8 = ~0.20 km road-equivalent & ~0.024 L
        val realStep = gpsTracker.onGpsFix(24.70100, 46.67000, 35, com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND, 80, t0 + 12_000L)
        assertNotNull(realStep)
        assertEquals(0.111f, realStep!!.deltaRealKm, 0.01f)
        assertEquals(0.111f * 1.8f, realStep.roadEquivalentBurnedKm, 0.02f)
        assertEquals(0.111f * (21.6f / 100f), realStep.litersBurned, 0.005f)
        // >1 km GPS teleport ignored
        assertNull(gpsTracker.onGpsFix(24.72000, 46.67000, 40, com.example.data.telemetry.SandFuelMultiplier.HEAVY_SAND, 80, t0 + 15_000L))
    }

    @Test
    fun homeExitAthkarConflictResolutionAndSequentialQueueWork() {
        val homeLat = 24.7136
        val homeLon = 46.6753

        // 1. Parked at saved home (within 250m) with both switches ON -> PLAY_EXIT_HOME takes priority
        assertEquals(
            com.example.data.advisor.StartupAthkarPlan.PLAY_EXIT_HOME,
            SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = true,
                athkarScreenToggleAudioEnabled = true,
                homeLat = homeLat,
                homeLon = homeLon,
                currentLat = 24.7152, // ~178m away (inside 250m home radius)
                currentLon = homeLon,
                speedKmh = 0,
                exitHomePlayedRecently = false
            )
        )

        // 2. Parked at home even when screen-toggle audio switch is OFF -> EXIT_HOME still plays
        assertEquals(
            com.example.data.advisor.StartupAthkarPlan.PLAY_EXIT_HOME,
            SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = true,
                athkarScreenToggleAudioEnabled = false,
                homeLat = homeLat,
                homeLon = homeLon,
                currentLat = homeLat,
                currentLon = homeLon,
                speedKmh = 5,
                exitHomePlayedRecently = false
            )
        )

        // 3. Home coordinates NOT saved yet -> still plays EXIT_HOME when parked at startup
        assertEquals(
            com.example.data.advisor.StartupAthkarPlan.PLAY_EXIT_HOME,
            SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = true,
                athkarScreenToggleAudioEnabled = true,
                homeLat = null,
                homeLon = null,
                currentLat = null,
                currentLon = null,
                speedKmh = 0,
                exitHomePlayedRecently = false
            )
        )

        // 4. Saved home, GPS cold-start null on boot -> WAIT_GPS_THEN_EXIT_OR_POWER
        assertEquals(
            com.example.data.advisor.StartupAthkarPlan.WAIT_GPS_THEN_EXIT_OR_POWER,
            SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = true,
                athkarScreenToggleAudioEnabled = true,
                homeLat = homeLat,
                homeLon = homeLon,
                currentLat = null,
                currentLon = null,
                speedKmh = 0,
                exitHomePlayedRecently = false
            )
        )

        // 5. Delayed GPS arrival while pulling out of home garage (22 km/h, ~60m away) -> PLAY_EXIT_HOME
        assertEquals(
            com.example.data.advisor.StartupAthkarPlan.PLAY_EXIT_HOME,
            SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = true,
                athkarScreenToggleAudioEnabled = true,
                homeLat = homeLat,
                homeLon = homeLon,
                currentLat = 24.7141,
                currentLon = homeLon,
                speedKmh = 22,
                exitHomePlayedRecently = false,
                isDelayedGpsArrival = true
            )
        )

        // 6. Delayed GPS arrival away from home -> NONE (does not re-trigger screen power audio)
        assertEquals(
            com.example.data.advisor.StartupAthkarPlan.NONE,
            SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = true,
                athkarScreenToggleAudioEnabled = true,
                homeLat = homeLat,
                homeLon = homeLon,
                currentLat = 24.7600,
                currentLon = 46.7200,
                speedKmh = 0,
                exitHomePlayedRecently = false,
                isDelayedGpsArrival = true
            )
        )

        // 7. Away from saved home at startup -> PLAY_SCREEN_POWER
        assertEquals(
            com.example.data.advisor.StartupAthkarPlan.PLAY_SCREEN_POWER,
            SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = true,
                athkarScreenToggleAudioEnabled = true,
                homeLat = homeLat,
                homeLon = homeLon,
                currentLat = 24.7600,
                currentLon = 46.7200,
                speedKmh = 0,
                exitHomePlayedRecently = false
            )
        )

        // 8. EXIT_HOME already played recently -> falls back to PLAY_SCREEN_POWER on later screen wake
        assertEquals(
            com.example.data.advisor.StartupAthkarPlan.PLAY_SCREEN_POWER,
            SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = true,
                athkarScreenToggleAudioEnabled = true,
                homeLat = homeLat,
                homeLon = homeLon,
                currentLat = homeLat,
                currentLon = homeLon,
                speedKmh = 0,
                exitHomePlayedRecently = true
            )
        )

        // 9. athkarStartupEnabled OFF -> respects user setting and plays SCREEN_POWER only
        assertEquals(
            com.example.data.advisor.StartupAthkarPlan.PLAY_SCREEN_POWER,
            SmartVehicleLibrary.resolveStartupAthkarPlan(
                athkarStartupEnabled = false,
                athkarScreenToggleAudioEnabled = true,
                homeLat = homeLat,
                homeLon = homeLon,
                currentLat = homeLat,
                currentLon = homeLon,
                speedKmh = 0,
                exitHomePlayedRecently = false
            )
        )

        // 10. Sequential non-overlapping AthkarPlaybackQueue prevents cutoffs and duplicates
        val queue = com.example.data.audio.AthkarPlaybackQueue()
        val powerClip = com.example.data.audio.QueuedAthkarClip(
            rawResId = 101,
            kind = AthkarKind.SCREEN_POWER,
            triggerKey = "startup_screen_power"
        )
        val exitHomeClip = com.example.data.audio.QueuedAthkarClip(
            rawResId = 202,
            kind = AthkarKind.EXIT_HOME,
            triggerKey = "exit_home_delayed_gps"
        )
        val ridingClip = com.example.data.audio.QueuedAthkarClip(
            rawResId = 303,
            kind = AthkarKind.RIDING,
            triggerKey = "manual_riding"
        )

        assertEquals(
            com.example.data.audio.AthkarEnqueueOutcome.PLAY_NOW,
            queue.submit(powerClip, queueIfBusy = true)
        )
        assertTrue(queue.isPlayingKind(AthkarKind.SCREEN_POWER))
        assertEquals(0, queue.pendingCount())

        // Delayed GPS arrives while SCREEN_POWER is still playing -> queued cleanly, not interrupting!
        assertEquals(
            com.example.data.audio.AthkarEnqueueOutcome.QUEUED,
            queue.submit(exitHomeClip, queueIfBusy = true)
        )
        assertTrue(queue.isPlayingKind(AthkarKind.SCREEN_POWER))
        assertTrue(queue.isActiveOrQueuedKind(AthkarKind.EXIT_HOME))
        assertEquals(1, queue.pendingCount())

        // Duplicate EXIT_HOME while already queued is ignored
        assertEquals(
            com.example.data.audio.AthkarEnqueueOutcome.IGNORED_DUPLICATE,
            queue.submit(exitHomeClip, queueIfBusy = true)
        )
        assertEquals(1, queue.pendingCount())

        // Once SCREEN_POWER finishes, EXIT_HOME becomes active automatically
        val next = queue.onCurrentFinished()
        assertEquals(exitHomeClip, next)
        assertTrue(queue.isPlayingKind(AthkarKind.EXIT_HOME))
        assertEquals(0, queue.pendingCount())

        // After EXIT_HOME finishes, queue is idle
        assertNull(queue.onCurrentFinished())
        assertFalse(queue.isActive())

        // Manual playback (queueIfBusy = false) overrides immediately and clears pending queue
        assertEquals(
            com.example.data.audio.AthkarEnqueueOutcome.PLAY_NOW,
            queue.submit(powerClip, queueIfBusy = true)
        )
        assertEquals(
            com.example.data.audio.AthkarEnqueueOutcome.QUEUED,
            queue.submit(exitHomeClip, queueIfBusy = true)
        )
        assertEquals(
            com.example.data.audio.AthkarEnqueueOutcome.PLAY_NOW,
            queue.submit(ridingClip, queueIfBusy = false)
        )
        assertTrue(queue.isPlayingKind(AthkarKind.RIDING))
        assertEquals(0, queue.pendingCount())
    }

    @Test
    fun personalRoadHazardRadarEngineAndBackOffsetWork() {
        // 1. Speed-adaptive warning distances
        assertEquals(150, com.example.data.telemetry.RoadHazardRadarMath.warningDistanceMetersForSpeed(35, com.example.data.telemetry.RoadHazardType.SPEED_BUMP))
        assertEquals(260, com.example.data.telemetry.RoadHazardRadarMath.warningDistanceMetersForSpeed(70, com.example.data.telemetry.RoadHazardType.POTHOLE_UNPAVED))
        assertEquals(420, com.example.data.telemetry.RoadHazardRadarMath.warningDistanceMetersForSpeed(110, com.example.data.telemetry.RoadHazardType.SPEED_BUMP))
        assertEquals(500, com.example.data.telemetry.RoadHazardRadarMath.warningDistanceMetersForSpeed(115, com.example.data.telemetry.RoadHazardType.SPEED_CAMERA))

        // 2. Smart Back-Offset pulls coordinate backward ~25-40m when moving, 0m when parked
        val track = com.example.data.telemetry.RoadHazardTrackBuffer()
        val baseLat = 24.7000
        val baseLon = 46.6700
        track.record(com.example.data.telemetry.RoadHazardGpsSample(baseLat, baseLon, 0f, 60, 1_000L))
        // ~30m north (~0.00027 deg lat)
        track.record(com.example.data.telemetry.RoadHazardGpsSample(baseLat + 0.00027, baseLon, 0f, 60, 2_800L))
        val (backLat, _, offsetMeters) = track.resolveCaptureCoordinate(
            currentLat = baseLat + 0.00027,
            currentLon = baseLon,
            currentBearingDeg = 0f,
            speedKmh = 60,
            enableBackOffset = true
        )
        assertTrue("Expected back-offset between 20m and 45m, got $offsetMeters", offsetMeters in 20..45)
        assertEquals(baseLat, backLat, 0.00005)

        val (parkedLat, _, parkedOffset) = track.resolveCaptureCoordinate(
            currentLat = baseLat + 0.00027,
            currentLon = baseLon,
            currentBearingDeg = 0f,
            speedKmh = 0,
            enableBackOffset = true
        )
        assertEquals(0, parkedOffset)
        assertEquals(baseLat + 0.00027, parkedLat, 0.000001)

        // 3. Directional matching + forward cone + speed-camera conditional audio + once-per-pass cooldown
        val evaluator = com.example.data.telemetry.RoadHazardRadarEvaluator(audioCooldownMillis = 120_000L)
        val northCamera = com.example.data.telemetry.RoadHazardPoint(
            id = "cam_north",
            type = com.example.data.telemetry.RoadHazardType.SPEED_CAMERA,
            labelAr = "كاميرا / ساهر",
            latitude = 24.7100,
            longitude = 46.6700,
            bearingDeg = 0f,
            bidirectional = false,
            speedLimitKmh = 100
        )

        // Car 250m south of camera, heading SOUTH (180 deg) -> opposite lane, MUST NOT alert
        val oppositeLane = evaluator.evaluate(
            hazards = listOf(northCamera),
            carLat = 24.70775,
            carLon = 46.6700,
            carBearingDeg = 180f,
            speedKmh = 110,
            nowMillis = 10_000L
        )
        assertNull(oppositeLane)

        // Car 250m south of camera, heading NORTH (0 deg) at 80 km/h (under 100 limit) -> visual banner only, NO audio
        val underLimit = evaluator.evaluate(
            hazards = listOf(northCamera),
            carLat = 24.70775,
            carLon = 46.6700,
            carBearingDeg = 0f,
            speedKmh = 80,
            nowMillis = 11_000L
        )
        assertNotNull(underLimit)
        assertFalse(underLimit!!.isOverCameraLimit)
        assertFalse(underLimit.shouldPlayAudioNow)

        // Car speeds up to 108 km/h approaching camera (180m away) -> urgent audio alert fires ONCE
        val overLimitFirst = evaluator.evaluate(
            hazards = listOf(northCamera),
            carLat = 24.70838,
            carLon = 46.6700,
            carBearingDeg = 0f,
            speedKmh = 108,
            nowMillis = 12_000L
        )
        assertNotNull(overLimitFirst)
        assertTrue(overLimitFirst!!.isOverCameraLimit)
        assertTrue(overLimitFirst.shouldPlayAudioNow)

        // Next GPS tick closer (110m away) -> visual countdown still active, audio does NOT repeat
        val overLimitSecond = evaluator.evaluate(
            hazards = listOf(northCamera),
            carLat = 24.7090,
            carLon = 46.6700,
            carBearingDeg = 0f,
            speedKmh = 108,
            nowMillis = 14_000L
        )
        assertNotNull(overLimitSecond)
        assertFalse(overLimitSecond!!.shouldPlayAudioNow)
        assertTrue(overLimitSecond.distanceMeters < overLimitFirst.distanceMeters)

        // 4. Pure-Kotlin 25m deduplication merge
        val bump = com.example.data.telemetry.RoadHazardPoint(
            id = "bump_1",
            type = com.example.data.telemetry.RoadHazardType.SPEED_BUMP,
            labelAr = "مطب قوي",
            latitude = 24.7200,
            longitude = 46.6800,
            bidirectional = true,
            streetHintAr = "طريق الملك فهد",
            savedAtMillis = 50_000L
        )
        val nearDuplicateCamera = northCamera.copy(
            id = "cam_dup",
            latitude = northCamera.latitude + 0.00005 // ~5.5m away -> deduplicated
        )
        val (merged, addedCount) = com.example.data.telemetry.RoadHazardRadarMath.mergeImportedHazards(
            existing = listOf(northCamera),
            imported = listOf(nearDuplicateCamera, bump)
        )
        assertEquals(1, addedCount)
        assertEquals(2, merged.size)
    }

    @Test
    fun interactiveAppTourGuideCatalogSafetyGuardAndSettingsSearchWork() {
        val steps = com.example.ui.components.InteractiveTourCatalog.steps
        assertEquals(10, steps.size)
        assertEquals(steps.size, steps.map { it.id }.toSet().size)
        assertTrue(steps.all { it.titleAr.isNotBlank() && it.summaryAr.isNotBlank() && it.bulletsAr.isNotEmpty() })

        // Contextual step resolution maps every tab and Off-Road 4x4 mode accurately
        assertEquals(
            com.example.ui.components.InteractiveTourStepId.COCKPIT_HOME,
            steps[com.example.ui.components.InteractiveTourCatalog.resolveStepIndexForContext(
                destination = com.example.ui.CockpitDestination.COCKPIT,
                isOffRoadOpen = false
            )].id
        )
        assertEquals(
            com.example.ui.components.InteractiveTourStepId.OFFROAD_4X4,
            steps[com.example.ui.components.InteractiveTourCatalog.resolveStepIndexForContext(
                destination = com.example.ui.CockpitDestination.COCKPIT,
                isOffRoadOpen = true
            )].id
        )
        assertEquals(
            com.example.ui.components.InteractiveTourStepId.MAINTENANCE,
            steps[com.example.ui.components.InteractiveTourCatalog.resolveStepIndexForContext(
                destination = com.example.ui.CockpitDestination.MAINTENANCE,
                isOffRoadOpen = false
            )].id
        )
        assertEquals(
            com.example.ui.components.InteractiveTourStepId.SETTINGS,
            steps[com.example.ui.components.InteractiveTourCatalog.resolveStepIndexForContext(
                destination = com.example.ui.CockpitDestination.CUSTOMIZE,
                isOffRoadOpen = false
            )].id
        )

        // Driving Safety Guard (Suggestion #3): suppress auto-launch >= 15 km/h, auto-close >= 25 km/h
        assertTrue(
            com.example.ui.components.InteractiveTourCatalog.shouldAutoLaunchFirstRunTour(
                tourCompleted = false,
                speedKmh = 0,
                isPostFirstFrame = true
            )
        )
        assertTrue(
            com.example.ui.components.InteractiveTourCatalog.shouldAutoLaunchFirstRunTour(
                tourCompleted = false,
                speedKmh = 14,
                isPostFirstFrame = true
            )
        )
        assertFalse(
            com.example.ui.components.InteractiveTourCatalog.shouldAutoLaunchFirstRunTour(
                tourCompleted = false,
                speedKmh = 15,
                isPostFirstFrame = true
            )
        )
        assertFalse(
            com.example.ui.components.InteractiveTourCatalog.shouldAutoLaunchFirstRunTour(
                tourCompleted = true,
                speedKmh = 0,
                isPostFirstFrame = true
            )
        )
        assertFalse(com.example.ui.components.InteractiveTourCatalog.isDrivingWarningActive(14))
        assertTrue(com.example.ui.components.InteractiveTourCatalog.isDrivingWarningActive(15))
        assertFalse(com.example.ui.components.InteractiveTourCatalog.shouldAutoCloseForDriving(24))
        assertTrue(com.example.ui.components.InteractiveTourCatalog.shouldAutoCloseForDriving(25))

        // Settings search discovers the Interactive Guide / Inquiry card
        assertTrue(SettingsSearchHelper.matchingCardKeys("الشرح التفاعلي").contains(SettingsCardKey.INTERACTIVE_GUIDE))
        assertTrue(SettingsSearchHelper.matchingCardKeys("استعلام").contains(SettingsCardKey.INTERACTIVE_GUIDE))

        // Real dynamic feature counts and Tap-to-Explain interactive hotspots
        assertEquals(18, com.example.ui.components.CockpitFeatureCounts.speedometerStylesCount)
        assertEquals(15, com.example.ui.components.CockpitFeatureCounts.readyThemesCount)
        assertEquals(20, com.example.ui.components.CockpitFeatureCounts.backgroundScenesCount)
        assertEquals(18, com.example.ui.components.CockpitFeatureCounts.accentThemesCount)

        // Verify enriched steps highlight concrete features (speedometer styles, themes, swipe dock right)
        assertTrue(steps.all { it.featureHighlightsAr.isNotEmpty() })
        val homeStep = steps.first { it.id == com.example.ui.components.InteractiveTourStepId.COCKPIT_HOME }
        assertTrue(homeStep.bulletsAr.any { it.contains("18") && it.contains("مطوّلاً") })
        val appsStep = steps.first { it.id == com.example.ui.components.InteractiveTourStepId.APPS }
        assertTrue(appsStep.bulletsAr.any { it.contains("لليمين") })
        val settingsStep = steps.first { it.id == com.example.ui.components.InteractiveTourStepId.SETTINGS }
        assertTrue(settingsStep.bulletsAr.any { it.contains("15") && it.contains("20") })

        // Verify Tap-to-Explain hotspot catalog covers Home widgets + Dock tabs + Off-Road 4x4
        val homeHotspots = com.example.ui.components.InteractiveHotspotCatalog.hotspotsForContext(
            destination = com.example.ui.CockpitDestination.COCKPIT,
            isOffRoadOpen = false
        )
        assertTrue(homeHotspots.any { it.targetId == "home_speedometer" })
        assertTrue(homeHotspots.any { it.targetId == "home_road_hazard" })
        assertTrue(homeHotspots.any { it.targetId == "home_themes_4k" })
        assertTrue(homeHotspots.any { it.targetId == "dock_swipe_shortcuts" })
        assertTrue(homeHotspots.any { it.targetId == "dock_apps" })

        val offRoadHotspots = com.example.ui.components.InteractiveHotspotCatalog.hotspotsForContext(
            destination = com.example.ui.CockpitDestination.COCKPIT,
            isOffRoadOpen = true
        )
        assertTrue(offRoadHotspots.any { it.targetId == "offroad_fuel_guard" })

        // Verify live anchor registry stores and removes real bounds cleanly
        val registry = com.example.ui.components.InteractiveTourTargetRegistry()
        val rect = androidx.compose.ui.geometry.Rect(10f, 20f, 210f, 180f)
        registry.updateBounds("home_speedometer", rect)
        assertEquals(rect, registry.boundsFor("home_speedometer"))
        registry.removeBounds("home_speedometer")
        assertNull(registry.boundsFor("home_speedometer"))
    }

    @Test
    fun athkarScreenWakeDelayIs15SecondsAndComputesRemainingWaitAccurately() {
        assertEquals(15_000L, com.example.ui.ATHKAR_SCREEN_WAKE_DELAY_MS)
        assertEquals(15_000L, com.example.ui.computeRemainingAthkarWakeDelayMs(wakeElapsedMs = 10_000L, nowElapsedMs = 10_000L))
        assertEquals(9_000L, com.example.ui.computeRemainingAthkarWakeDelayMs(wakeElapsedMs = 10_000L, nowElapsedMs = 16_000L))
        assertEquals(0L, com.example.ui.computeRemainingAthkarWakeDelayMs(wakeElapsedMs = 10_000L, nowElapsedMs = 25_000L))
        assertEquals(0L, com.example.ui.computeRemainingAthkarWakeDelayMs(wakeElapsedMs = 10_000L, nowElapsedMs = 40_000L))
        // Guard against any clock rollback
        assertEquals(15_000L, com.example.ui.computeRemainingAthkarWakeDelayMs(wakeElapsedMs = 20_000L, nowElapsedMs = 15_000L))
    }

    @Test
    fun quranRecitersAndSeerahStoriesStationsAndResolversWorkProperly() {
        val stations = defaultQuranStations
        val byId = stations.associateBy { it.id }

        // Sheikh Mohammed Al-Luhaidan live radio + fallbacks
        val luhaidan = byId["mohammed_luhaidan"]
        assertNotNull(luhaidan)
        assertEquals(com.example.data.audio.QuranStationCategory.RECITERS, luhaidan?.category)
        assertEquals("https://backup.qurango.net/radio/mohammed_allohaidan", luhaidan?.streamUrl)
        assertTrue(luhaidan?.fallbackUrls?.isNotEmpty() == true)
        assertTrue(luhaidan?.fallbackUrls?.all { it.startsWith("https://") } == true)

        // Islam Sobhi fixed away from broken backup.qurango.net/radio/islam_sobhi
        val islamSobhi = byId["islam_sobhi"]
        assertNotNull(islamSobhi)
        assertFalse(islamSobhi?.streamUrl?.contains("qurango.net/radio/islam_sobhi") == true)
        assertTrue(islamSobhi?.isSeriesChannel == true)
        assertTrue(islamSobhi?.streamUrl?.startsWith("https://") == true)
        assertTrue((islamSobhi?.fallbackUrls?.size ?: 0) >= 6)
        assertNotNull(islamSobhi?.mp3quranReciterQuery)

        // Seerah, Sahaba & Stories channels for Nabil Al-Awadi, Badr Al-Mishari, Sulaiman Al-Jubailan
        val requiredSeerahIds = listOf(
            "nabil_awadi_seerah",
            "nabil_awadi_sahaba",
            "badr_mishari_seerah",
            "badr_mishari_sahaba",
            "sulaiman_jubailan_stories"
        )
        for (id in requiredSeerahIds) {
            val item = byId[id]
            assertNotNull("Missing Seerah/Stories channel: $id", item)
            assertEquals(com.example.data.audio.QuranStationCategory.SEERAH, item?.category)
            assertTrue(item?.isSeriesChannel == true)
            assertTrue(item?.preferDynamicArchiveFirst == true)
            assertTrue(item?.archiveOrgIdentifiers?.isNotEmpty() == true)
            assertFalse(item?.archiveOrgSearchQuery.isNullOrBlank())
            assertTrue(item?.streamUrl?.startsWith("https://") == true)
        }
        assertTrue(byId["sulaiman_jubailan_stories"]?.archiveOrgFilenameKeywords?.isNotEmpty() == true)

        // Pure-Kotlin Arabic normalization and URL path segment encoding for Archive.org Arabic MP3s
        assertEquals(
            "اسلام صبحي",
            com.example.data.audio.normalizeArabicSearchText("إِسْلَام صُبْحِي")
        )
        val encoded = com.example.data.audio.encodeUrlPathSegments("01 السيرة النبوية.mp3")
        assertFalse(encoded.any(Char::isWhitespace))
        assertTrue(encoded.contains("%20"))
        assertTrue(
            com.example.data.audio.isSafeAudioStreamUrl(
                "https://archive.org/download/seera_nabawiya_al3awadi/$encoded"
            )
        )
    }

    @Test
    fun reactiveCarDrivingDynamicsAndDisplayModesWorkAccurately() {
        // Braking detection from GPS deceleration
        val (gpsBrake, gpsIntensity) = com.example.data.telemetry.DrivingDynamicsDetector.evaluateBraking(
            prevSpeedKmh = 90,
            currentSpeedKmh = 76,
            dtSec = 1.0,
            linearAccelMagnitudeMs2 = 0f
        )
        assertTrue(gpsBrake)
        assertTrue(gpsIntensity >= 0.35f)

        // Braking detection from linear accelerometer while moving
        val (sensorBrake, sensorIntensity) = com.example.data.telemetry.DrivingDynamicsDetector.evaluateBraking(
            prevSpeedKmh = 60,
            currentSpeedKmh = 60,
            dtSec = 1.0,
            linearAccelMagnitudeMs2 = 2.6f
        )
        assertTrue(sensorBrake)
        assertTrue(sensorIntensity >= 0.35f)

        // Accelerating or cruising should NOT trigger brake lights
        val (accelBrake, _) = com.example.data.telemetry.DrivingDynamicsDetector.evaluateBraking(
            prevSpeedKmh = 60,
            currentSpeedKmh = 72,
            dtSec = 1.0,
            linearAccelMagnitudeMs2 = 0.4f
        )
        assertFalse(accelBrake)

        // Turn signal detection (right, left, 360-degree wrap-around, straight, and stationary)
        assertEquals(
            com.example.data.telemetry.TurnSignalState.RIGHT,
            com.example.data.telemetry.DrivingDynamicsDetector.evaluateTurnSignal(10f, 25f, 1.0, 35)
        )
        assertEquals(
            com.example.data.telemetry.TurnSignalState.LEFT,
            com.example.data.telemetry.DrivingDynamicsDetector.evaluateTurnSignal(25f, 10f, 1.0, 35)
        )
        assertEquals(
            com.example.data.telemetry.TurnSignalState.RIGHT,
            com.example.data.telemetry.DrivingDynamicsDetector.evaluateTurnSignal(352f, 8f, 1.0, 30)
        )
        assertEquals(
            com.example.data.telemetry.TurnSignalState.NONE,
            com.example.data.telemetry.DrivingDynamicsDetector.evaluateTurnSignal(100f, 102f, 1.0, 60)
        )
        assertEquals(
            com.example.data.telemetry.TurnSignalState.NONE,
            com.example.data.telemetry.DrivingDynamicsDetector.evaluateTurnSignal(10f, 40f, 1.0, 0)
        )

        // Wheel angular speed scales cleanly with speed and stops at 0
        assertEquals(0f, com.example.ui.components.computeWheelAngularSpeedRadPerSec(0), 0.001f)
        val slowWheel = com.example.ui.components.computeWheelAngularSpeedRadPerSec(30)
        val fastWheel = com.example.ui.components.computeWheelAngularSpeedRadPerSec(120)
        assertTrue(slowWheel > 0f && fastWheel > slowWheel)

        // Hazard flasher turn signal enum & default telemetry state
        assertEquals("hazard", com.example.data.telemetry.TurnSignalState.HAZARD.id)
        assertEquals("فلشر الخطر", com.example.data.telemetry.TurnSignalState.HAZARD.labelAr)
        assertFalse(com.example.data.telemetry.VehicleTelemetryState().isHazardFlasherActive)

        // Photo 360° fitted ContentScale.Fit + Alignment.BottomCenter bounds stay locked on car bitmap
        val wideHeadUnitRear = com.example.ui.components.computeFittedBottomCenterBounds(
            containerWidth = 1000f,
            containerHeight = 240f,
            intrinsicWidth = 600f,
            intrinsicHeight = 600f
        )
        assertEquals(240f, wideHeadUnitRear.width, 0.01f)
        assertEquals(240f, wideHeadUnitRear.height, 0.01f)
        assertEquals(380f, wideHeadUnitRear.left, 0.01f)
        assertEquals(0f, wideHeadUnitRear.top, 0.01f)

        val tallPortraitSide = com.example.ui.components.computeFittedBottomCenterBounds(
            containerWidth = 300f,
            containerHeight = 500f,
            intrinsicWidth = 600f,
            intrinsicHeight = 300f
        )
        assertEquals(300f, tallPortraitSide.width, 0.01f)
        assertEquals(150f, tallPortraitSide.height, 0.01f)
        assertEquals(0f, tallPortraitSide.left, 0.01f)
        assertEquals(350f, tallPortraitSide.top, 0.01f)
    }

    @Test
    fun allCatalogVehicleModelsHaveValidLightingAndWheelCalibrations() {
        fun assertUnit(value: Float) {
            assertTrue("Expected $value in 0..1", value in 0f..1f)
        }

        fun assertLamp(lamp: com.example.ui.components.LampRect) {
            assertUnit(lamp.u)
            assertUnit(lamp.v)
            assertTrue(lamp.wFrac in 0.01f..0.40f)
            assertTrue(lamp.hFrac in 0.01f..0.35f)
        }

        for (model in VEHICLE_CATALOG_MODELS) {
            for (color in VehicleColorOption.entries) {
                val cal = com.example.ui.components.resolveVehicleLightingCalibration(model.id, color.id)
                assertEquals(model.id, cal.modelId)

                // Front lamps & signals symmetric around 0.5
                assertLamp(cal.frontHeadLeft)
                assertLamp(cal.frontHeadRight)
                assertEquals(1f, cal.frontHeadLeft.u + cal.frontHeadRight.u, 0.01f)
                assertLamp(cal.frontFogLeft)
                assertLamp(cal.frontFogRight)
                assertLamp(cal.frontSignalLeft)
                assertLamp(cal.frontSignalRight)
                assertEquals(1f, cal.frontSignalLeft.u + cal.frontSignalRight.u, 0.01f)

                // Front-side & rear-side & side lamps and wheels
                assertLamp(cal.frontSideNearHead)
                assertLamp(cal.frontSideFarHead)
                assertLamp(cal.frontSideNearFog)
                assertLamp(cal.frontSideNearSignal)
                assertLamp(cal.frontSideFarSignal)
                assertTrue(cal.frontSideWheels.size >= 2)
                assertLamp(cal.sideHead)
                assertLamp(cal.sideTail)
                assertLamp(cal.sideFrontSignal)
                assertLamp(cal.sideRearSignal)
                assertTrue(cal.sideWheels.rearU < cal.sideWheels.frontU)
                assertTrue(cal.rearSideNearTails.isNotEmpty())
                assertTrue(cal.rearSideFarTails.isNotEmpty())
                assertTrue(cal.rearSideWheels.size >= 2)
                assertTrue(cal.rearLeftTails.isNotEmpty())
                assertTrue(cal.rearRightTails.isNotEmpty())
                assertLamp(cal.rearLeftSignal)
                assertLamp(cal.rearRightSignal)
                assertEquals(1f, cal.rearLeftSignal.u + cal.rearRightSignal.u, 0.01f)
            }
        }

        // Verify color-specific front_side wheel/lamp calibration differs where cutouts differ
        val prado2014Black = com.example.ui.components.resolveVehicleLightingCalibration("toyota_prado_2014", "black")
        val prado2014White = com.example.ui.components.resolveVehicleLightingCalibration("toyota_prado_2014", "white")
        assertTrue(prado2014White.frontSideWheels.first().u < prado2014Black.frontSideWheels.first().u)
        assertTrue(prado2014White.frontSideNearHead.u < prado2014Black.frontSideNearHead.u)

        val h92026Grey = com.example.ui.components.resolveVehicleLightingCalibration("haval_h9_2026", "grey")
        val h92026White = com.example.ui.components.resolveVehicleLightingCalibration("haval_h9_2026", "white")
        assertTrue(h92026Grey.frontSideWheels[1].v > 0.75f)
        assertTrue(h92026White.frontSideWheels[0].u > h92026Grey.frontSideWheels[0].u)

        // Haval H9 2026 black front_side faces right natively while white/grey face left
        assertTrue(com.example.ui.components.isFrontSideRawFacingRight("haval_h9_2026", "black"))
        assertFalse(com.example.ui.components.isFrontSideRawFacingRight("haval_h9_2026", "white"))
        assertFalse(com.example.ui.components.isFrontSideRawFacingRight("haval_h9_2026", "grey"))
        assertFalse(com.example.ui.components.isFrontSideRawFacingRight("haval_h9_2022", "black"))

        val h92026BlackFrontRight = resolveNearestCarKeyframe(45f, "haval_h9_2026", "black")
        val h92026WhiteFrontRight = resolveNearestCarKeyframe(45f, "haval_h9_2026", "white")
        assertFalse(h92026BlackFrontRight.flipX)
        assertTrue(h92026WhiteFrontRight.flipX)

        // Haval H9 2022 uses dedicated per-color rear_side framing calibrations (black / white / grey)
        val h92022Black = com.example.ui.components.resolveVehicleLightingCalibration("haval_h9_2022", "black")
        val h92022White = com.example.ui.components.resolveVehicleLightingCalibration("haval_h9_2022", "white")
        val h92022Grey = com.example.ui.components.resolveVehicleLightingCalibration("haval_h9_2022", "grey")
        assertTrue(h92022Grey.rearSideWheels[0].u < h92022Black.rearSideWheels[0].u)
        assertTrue(h92022Black.rearSideWheels[0].u < h92022White.rearSideWheels[0].u)
        assertEquals(com.example.ui.components.LampShape.VERTICAL_C_BAR, h92022Black.rearLeftTails.first().shape)
        assertEquals(com.example.ui.components.LampShape.SWEPT_HEADLAMP_LEFT, h92022Black.frontHeadLeft.shape)

        // Jeep Cherokee 2015 rear_side recalibrated wheel hub & sleek tapered taillight wing
        val cherokee = com.example.ui.components.resolveVehicleLightingCalibration("jeep_cherokee_2015", "grey")
        assertEquals(0.474f, cherokee.rearSideWheels[0].u, 0.01f)
        assertEquals(0.248f, cherokee.rearSideNearTails.first().u, 0.01f)
        assertEquals(com.example.ui.components.LampShape.SLEEK_WING_RIGHT, cherokee.rearSideNearTails.first().shape)
        assertEquals(com.example.ui.components.LampShape.SLEEK_WING_LEFT, cherokee.rearLeftTails.first().shape)
        assertEquals(com.example.ui.components.LampShape.SLEEK_WING_RIGHT, cherokee.rearRightTails.first().shape)

        // Model-specific factory optical lamp shapes
        assertEquals(com.example.ui.components.LampShape.ROUND_HALO_RING, h92026Grey.frontHeadLeft.shape)
        assertEquals(com.example.ui.components.LampShape.HOLLOW_SQUARE_RING, h92026Grey.rearLeftTails.first().shape)
        assertEquals(2, h92026Grey.rearLeftTails.size)
        assertEquals(com.example.ui.components.LampShape.VERTICAL_C_BAR, prado2014Black.rearLeftTails.first().shape)
        assertEquals(com.example.ui.components.LampShape.ROUND_PROJECTOR, prado2014Black.frontFogLeft.shape)

        val optima = com.example.ui.components.resolveVehicleLightingCalibration("kia_optima_2015", "white")
        assertEquals(com.example.ui.components.LampShape.SWEPT_HEADLAMP_LEFT, optima.frontHeadLeft.shape)
        assertEquals(com.example.ui.components.LampShape.SLEEK_WING_LEFT, optima.rearLeftTails.first().shape)

        // LampShape horizontal mirror preserves chirality for asymmetric lamps
        assertEquals(
            com.example.ui.components.LampShape.SLEEK_WING_RIGHT,
            com.example.ui.components.LampShape.SLEEK_WING_LEFT.mirroredHorizontal()
        )
        assertEquals(
            com.example.ui.components.LampShape.SWEPT_HEADLAMP_LEFT,
            com.example.ui.components.LampShape.SWEPT_HEADLAMP_RIGHT.mirroredHorizontal()
        )
        assertEquals(
            com.example.data.telemetry.InclinometerMountMode.DASHBOARD_UPRIGHT,
            com.example.data.telemetry.InclinometerMountMode.AUTO.next()
        )
    }

    @Test
    fun offRoadInclinometerMathSupportsUprightDashboardFlatAndGpsSlope() {
        // 1. Upright car head unit mounted level (gravity along +Y) -> 0 pitch, 0 roll
        val levelUpright = com.example.data.telemetry.OffRoadInclinometerMath.computeTiltFromGravity(
            sx = 0f,
            sy = 9.81f,
            sz = 0f,
            requestedMode = com.example.data.telemetry.InclinometerMountMode.AUTO
        )!!
        assertEquals(com.example.data.telemetry.InclinometerMountMode.DASHBOARD_UPRIGHT, levelUpright.resolvedMountMode)
        assertEquals(0f, levelUpright.pitchDeg, 0.2f)
        assertEquals(0f, levelUpright.rollDeg, 0.2f)

        // 2. Dashboard reclined 15° backward at rest + car climbing 20° dune -> 35° raw, 20° after zero-calibration
        val rad15 = Math.toRadians(15.0)
        val restDashboard = com.example.data.telemetry.OffRoadInclinometerMath.computeTiltFromGravity(
            sx = 0f,
            sy = (9.81 * kotlin.math.cos(rad15)).toFloat(),
            sz = (9.81 * kotlin.math.sin(rad15)).toFloat(),
            requestedMode = com.example.data.telemetry.InclinometerMountMode.DASHBOARD_UPRIGHT
        )!!
        assertEquals(15f, restDashboard.pitchDeg, 0.2f)

        val rad35 = Math.toRadians(35.0)
        val climbingDune = com.example.data.telemetry.OffRoadInclinometerMath.computeTiltFromGravity(
            sx = 0f,
            sy = (9.81 * kotlin.math.cos(rad35)).toFloat(),
            sz = (9.81 * kotlin.math.sin(rad35)).toFloat(),
            requestedMode = com.example.data.telemetry.InclinometerMountMode.DASHBOARD_UPRIGHT
        )!!
        assertEquals(20f, climbingDune.pitchDeg - restDashboard.pitchDeg, 0.3f)

        // 3. Side roll right by 22° on upright dashboard (+X drops -> sx < 0)
        val rad22 = Math.toRadians(22.0)
        val leanRight = com.example.data.telemetry.OffRoadInclinometerMath.computeTiltFromGravity(
            sx = (-9.81 * kotlin.math.sin(rad22)).toFloat(),
            sy = (9.81 * kotlin.math.cos(rad22)).toFloat(),
            sz = 0f,
            requestedMode = com.example.data.telemetry.InclinometerMountMode.AUTO
        )!!
        assertEquals(22f, leanRight.rollDeg, 0.3f)
        assertEquals(0f, leanRight.pitchDeg, 0.2f)

        // 4. Flat console placement auto-detection (gravity along +Z)
        val flatLevel = com.example.data.telemetry.OffRoadInclinometerMath.computeTiltFromGravity(
            sx = 0f,
            sy = 0f,
            sz = 9.81f,
            requestedMode = com.example.data.telemetry.InclinometerMountMode.AUTO
        )!!
        assertEquals(com.example.data.telemetry.InclinometerMountMode.FLAT_CONSOLE, flatLevel.resolvedMountMode)
        assertEquals(0f, flatLevel.pitchDeg, 0.2f)
        assertEquals(0f, flatLevel.rollDeg, 0.2f)

        // 5. DisplayManager ROTATION_90 remapping maps device -Y to screen +X and device +X to screen +Y
        val remapped90 = com.example.data.telemetry.OffRoadInclinometerMath.remapToDisplayAxes(
            rawX = 9.81f,
            rawY = 0f,
            rawZ = 0f,
            displayRotation = android.view.Surface.ROTATION_90
        )
        assertEquals(0f, remapped90[0], 0.01f)
        assertEquals(9.81f, remapped90[1], 0.01f)

        // 6. GPS slope fallback computes realistic uphill/downhill degrees and rejects tiny/spiky segments
        val uphillSlope = com.example.data.telemetry.OffRoadInclinometerMath.computeGpsSlopePitchDeg(
            deltaAltitudeMeters = 10.0,
            horizontalDistanceMeters = 100.0
        )!!
        assertEquals(5.71f, uphillSlope, 0.1f)
        assertNull(
            com.example.data.telemetry.OffRoadInclinometerMath.computeGpsSlopePitchDeg(
                deltaAltitudeMeters = 2.0,
                horizontalDistanceMeters = 8.0
            )
        )
        assertNull(
            com.example.data.telemetry.OffRoadInclinometerMath.computeGpsSlopePitchDeg(
                deltaAltitudeMeters = 45.0,
                horizontalDistanceMeters = 20.0
            )
        )
    }

    @Test
    fun offRoadComplementaryFilterAndExternalTiltParsersWork() {
        // 1. Complementary gyro + gravity filter dampens dynamic braking/bump spikes while remaining responsive via gyro
        val filterWithAntiVib = com.example.data.telemetry.ComplementaryTiltFilter()
        val filterNoAntiVib = com.example.data.telemetry.ComplementaryTiltFilter()

        // Initialize both at level 0°, 0°
        val init1 = filterWithAntiVib.onGravityTiltSample(
            gravityPitchDeg = 0f,
            gravityRollDeg = 0f,
            accelMagnitudeMs2 = 9.81f,
            isDynamicLinearMotion = false,
            antiVibrationEnabled = true,
            gyroActiveNow = true
        )
        val init2 = filterNoAntiVib.onGravityTiltSample(
            gravityPitchDeg = 0f,
            gravityRollDeg = 0f,
            accelMagnitudeMs2 = 9.81f,
            isDynamicLinearMotion = false,
            antiVibrationEnabled = false,
            gyroActiveNow = false
        )
        assertEquals(0f, init1.first, 0.01f)
        assertEquals(0f, init2.first, 0.01f)

        // Sudden fake 18° pitch spike from hard braking (accel mag = 13.5 m/s^2, dynamic linear motion = true)
        val damped = filterWithAntiVib.onGravityTiltSample(
            gravityPitchDeg = 18f,
            gravityRollDeg = 0f,
            accelMagnitudeMs2 = 13.5f,
            isDynamicLinearMotion = true,
            antiVibrationEnabled = true,
            gyroActiveNow = true
        )
        val undamped = filterNoAntiVib.onGravityTiltSample(
            gravityPitchDeg = 18f,
            gravityRollDeg = 0f,
            accelMagnitudeMs2 = 13.5f,
            isDynamicLinearMotion = true,
            antiVibrationEnabled = false,
            gyroActiveNow = false
        )
        assertTrue("Anti-vibration filter should heavily reject braking spike (got ${damped.first})", damped.first < 1.0f)
        assertTrue("Undamped filter moves much faster on raw accel spike (got ${undamped.first})", undamped.first > damped.first * 4f)

        // Gyro integration moves tilt immediately on genuine angular rate
        filterWithAntiVib.onGyroSample(
            wxRadPerSec = 0f,
            wyRadPerSec = 0f,
            wzRadPerSec = 0f,
            timestampNs = 1_000_000_000L,
            mountMode = com.example.data.telemetry.InclinometerMountMode.DASHBOARD_UPRIGHT
        )
        val afterGyro = filterWithAntiVib.onGyroSample(
            wxRadPerSec = Math.toRadians(20.0).toFloat(), // 20 deg/s pitch rate
            wyRadPerSec = 0f,
            wzRadPerSec = 0f,
            timestampNs = 1_200_000_000L, // +0.2s -> +4.0 deg
            mountMode = com.example.data.telemetry.InclinometerMountMode.DASHBOARD_UPRIGHT
        )!!
        assertTrue("Gyro should integrate +4 deg over 0.2s (got ${afterGyro.first})", afterGyro.first > 3.5f)

        // 2. Phone LAN Bridge UDP packet round-trip & validation
        val udpPayload = com.example.data.telemetry.ExternalTiltPacketParser.formatPhoneBridgePacket(
            pitchDeg = 14.75f,
            rollDeg = -9.25f,
            seq = 42L
        )
        val parsedUdp = com.example.data.telemetry.ExternalTiltPacketParser.parsePhoneBridgePacket(udpPayload)!!
        assertEquals(14.75f, parsedUdp.first, 0.02f)
        assertEquals(-9.25f, parsedUdp.second, 0.02f)
        assertNull(com.example.data.telemetry.ExternalTiltPacketParser.parsePhoneBridgePacket("BAD_PACKET|1|2"))
        assertNull(com.example.data.telemetry.ExternalTiltPacketParser.parsePhoneBridgePacket("HAVAL_TILT|v1|120.0|0.0|1"))

        // 3. WitMotion 11-byte Classic SPP frame (0x55 0x53) with valid & corrupt checksum
        val rollRaw = (15.0 / 180.0 * 32768.0).toInt().toShort()
        val pitchRaw = (-22.5 / 180.0 * 32768.0).toInt().toShort()
        val sppFrame = ByteArray(11)
        sppFrame[0] = 0x55
        sppFrame[1] = 0x53
        sppFrame[2] = (rollRaw.toInt() and 0xFF).toByte()
        sppFrame[3] = ((rollRaw.toInt() shr 8) and 0xFF).toByte()
        sppFrame[4] = (pitchRaw.toInt() and 0xFF).toByte()
        sppFrame[5] = ((pitchRaw.toInt() shr 8) and 0xFF).toByte()
        var sum = 0
        for (i in 0 until 10) sum += (sppFrame[i].toInt() and 0xFF)
        sppFrame[10] = (sum and 0xFF).toByte()

        val parsedSpp = com.example.data.telemetry.ExternalTiltPacketParser.parseWitMotionPacket(sppFrame)!!
        assertEquals(-22.5f, parsedSpp.first, 0.05f)
        assertEquals(15.0f, parsedSpp.second, 0.05f)

        val badChecksumFrame = sppFrame.copyOf().also { it[10] = (it[10].toInt() xor 0xFF).toByte() }
        assertNull(com.example.data.telemetry.ExternalTiltPacketParser.parseWitMotionPacket(badChecksumFrame))

        // 4. WitMotion 20-byte BLE combined frame (0x55 0x61)
        val bleFrame = ByteArray(20)
        bleFrame[0] = 0x55
        bleFrame[1] = 0x61
        val bleRollRaw = (-11.25 / 180.0 * 32768.0).toInt().toShort()
        val blePitchRaw = (19.5 / 180.0 * 32768.0).toInt().toShort()
        bleFrame[14] = (bleRollRaw.toInt() and 0xFF).toByte()
        bleFrame[15] = ((bleRollRaw.toInt() shr 8) and 0xFF).toByte()
        bleFrame[16] = (blePitchRaw.toInt() and 0xFF).toByte()
        bleFrame[17] = ((blePitchRaw.toInt() shr 8) and 0xFF).toByte()

        val parsedBle = com.example.data.telemetry.ExternalTiltPacketParser.parseWitMotionPacket(bleFrame)!!
        assertEquals(19.5f, parsedBle.first, 0.05f)
        assertEquals(-11.25f, parsedBle.second, 0.05f)

        // 5. ASCII serial IMU formats
        val ascii1 = com.example.data.telemetry.ExternalTiltPacketParser.parseAsciiTiltLine("P:12.4,R:-5.2")!!
        assertEquals(12.4f, ascii1.first, 0.01f)
        assertEquals(-5.2f, ascii1.second, 0.01f)

        val ascii2 = com.example.data.telemetry.ExternalTiltPacketParser.parseAsciiTiltLine("PITCH=-8.5 ROLL=17.0")!!
        assertEquals(-8.5f, ascii2.first, 0.01f)
        assertEquals(17.0f, ascii2.second, 0.01f)

        val asciiCsv = com.example.data.telemetry.ExternalTiltPacketParser.parseAsciiTiltLine("6.5, -3.2")!!
        assertEquals(6.5f, asciiCsv.first, 0.01f)
        assertEquals(-3.2f, asciiCsv.second, 0.01f)
    }

    @Test
    fun smartLibraryAccumulatesThreeDayTipsAndFormatsFirebaseInitError() {
        // 1. Existing 10 older AI tips + new 5-tip batch -> all 15 preserved, newest 5 first, duplicates removed
        val oldArchive = (1..10).map { i ->
            SmartAdviceItem(
                id = "ai_old_$i",
                category = SmartAdviceCategory.MAINTENANCE,
                titleAr = "نصيحة قديمة رقم $i",
                shortBannerAr = "ملخص قديم $i",
                fullBodyAr = "تفاصيل قديمة $i",
                isAiGenerated = true,
                generatedAtMillis = 1_000L * i
            )
        }
        val newBatch = listOf(
            SmartAdviceItem(
                id = "ai_new_1",
                category = SmartAdviceCategory.VEHICLE_CARE,
                titleAr = "نصيحة جديدة 1",
                shortBannerAr = "ملخص جديد 1",
                fullBodyAr = "تفاصيل جديدة 1",
                isAiGenerated = true,
                generatedAtMillis = 50_000L
            ),
            SmartAdviceItem(
                id = "ai_new_2",
                category = SmartAdviceCategory.MAINTENANCE,
                titleAr = "نصيحة قديمة رقم 3", // duplicate of an older tip
                shortBannerAr = "ملخص محدث 3",
                fullBodyAr = "تفاصيل محدثة 3",
                isAiGenerated = true,
                generatedAtMillis = 50_001L
            ),
            SmartAdviceItem(
                id = "ai_new_3",
                category = SmartAdviceCategory.DRIVING_WEATHER,
                titleAr = "نصيحة جديدة 3",
                shortBannerAr = "ملخص جديد 3",
                fullBodyAr = "تفاصيل جديدة 3",
                isAiGenerated = true,
                generatedAtMillis = 50_002L
            ),
            SmartAdviceItem(
                id = "ai_new_4",
                category = SmartAdviceCategory.COMMUNITY_REPORTS,
                titleAr = "ملاحظة ملاك جديدة 4",
                shortBannerAr = "ملخص ملاك 4",
                fullBodyAr = "تفاصيل ملاك 4",
                isAiGenerated = true,
                isCommunityReport = true,
                generatedAtMillis = 50_003L
            ),
            SmartAdviceItem(
                id = "ai_new_5",
                category = SmartAdviceCategory.VEHICLE_SPECS_ISSUES,
                titleAr = "نصيحة جديدة 5",
                shortBannerAr = "ملخص جديد 5",
                fullBodyAr = "تفاصيل جديدة 5",
                isAiGenerated = true,
                generatedAtMillis = 50_004L
            )
        )

        val merged = SmartVehicleLibrary.mergeAccumulatedPeriodicTips(
            newBatch = newBatch,
            existingArchive = oldArchive
        )
        assertEquals(14, merged.size) // 5 new + 9 non-duplicate old
        assertEquals("نصيحة جديدة 1", merged.first().titleAr)
        assertTrue(merged.any { it.titleAr == "نصيحة قديمة رقم 1" })
        assertTrue(merged.any { it.titleAr == "نصيحة قديمة رقم 10" })

        // 2. Archive cap retains up to 45 accumulated AI tips across multiple 3-day cycles
        assertEquals(45, SmartVehicleLibrary.PERIODIC_TIPS_MAX_ARCHIVE_COUNT)
        val largeArchive = (1..50).map { i ->
            SmartAdviceItem(
                id = "ai_cycle_$i",
                category = SmartAdviceCategory.VEHICLE_CARE,
                titleAr = "نصيحة أرشيف $i",
                shortBannerAr = "ملخص $i",
                fullBodyAr = "تفاصيل $i",
                isAiGenerated = true
            )
        }
        val capped = SmartVehicleLibrary.mergeAccumulatedPeriodicTips(
            newBatch = newBatch,
            existingArchive = largeArchive
        )
        assertEquals(45, capped.size)
        assertEquals("نصيحة جديدة 1", capped.first().titleAr)
        assertTrue(capped.any { it.titleAr == "نصيحة أرشيف 1" })

        // 3. Uninitialized FirebaseApp exception maps to clean Arabic diagnostic message
        val initError = IllegalStateException(
            "Default FirebaseApp is not initialized in this process com.aistudio.havalh9.dashkx. Make sure to call FirebaseApp.initializeApp(Context) first."
        )
        val formatted = VehicleSmartAdvisorService.formatAiFailureMessageAr(initError)
        assertEquals(VehicleSmartAdvisorService.FIREBASE_NOT_INITIALIZED_ERROR_AR, formatted)
        assertTrue(formatted.contains("google-services.json"))

        // 4. App Check provider mode resolution: real car head unit running debug APK uses reCAPTCHA while AI Studio harness keeps DebugToken
        assertEquals(
            com.example.data.ai.AppCheckProviderMode.DEBUG_HARNESS,
            com.example.data.ai.resolveAppCheckProviderMode(
                isDebugBuild = true,
                intentDebugToken = "11111111-2222-3333-4444-555555555555",
                hasPersistedHarnessDebugToken = false,
                recaptchaSiteKey = "6LcYGUcuAAAAAB0L8b-DE_anRRLwqL5t3cWpseTy"
            )
        )
        assertEquals(
            com.example.data.ai.AppCheckProviderMode.DEBUG_HARNESS,
            com.example.data.ai.resolveAppCheckProviderMode(
                isDebugBuild = true,
                intentDebugToken = null,
                hasPersistedHarnessDebugToken = true,
                recaptchaSiteKey = "6LcYGUcuAAAAAB0L8b-DE_anRRLwqL5t3cWpseTy"
            )
        )
        assertEquals(
            com.example.data.ai.AppCheckProviderMode.RECAPTCHA,
            com.example.data.ai.resolveAppCheckProviderMode(
                isDebugBuild = true,
                intentDebugToken = null,
                hasPersistedHarnessDebugToken = false,
                recaptchaSiteKey = "6LcYGUcuAAAAAB0L8b-DE_anRRLwqL5t3cWpseTy"
            )
        )
        assertEquals(
            com.example.data.ai.AppCheckProviderMode.DEBUG_FALLBACK,
            com.example.data.ai.resolveAppCheckProviderMode(
                isDebugBuild = true,
                intentDebugToken = null,
                hasPersistedHarnessDebugToken = false,
                recaptchaSiteKey = "recaptcha-site-key-pending-publish"
            )
        )
        assertEquals(
            com.example.data.ai.AppCheckProviderMode.RECAPTCHA,
            com.example.data.ai.resolveAppCheckProviderMode(
                isDebugBuild = false,
                intentDebugToken = "ignored-in-release",
                hasPersistedHarnessDebugToken = true,
                recaptchaSiteKey = "6LcYGUcuAAAAAB0L8b-DE_anRRLwqL5t3cWpseTy"
            )
        )

        // 5. SSL, DNS, and App Check diagnostics map cleanly in Arabic
        val sslMsg = VehicleSmartAdvisorService.formatAiFailureMessageAr(
            javax.net.ssl.SSLHandshakeException("Certificate not valid yet")
        )
        assertTrue(sslMsg.contains("SSL"))
        assertTrue(sslMsg.contains("التاريخ والوقت"))

        val dnsMsg = VehicleSmartAdvisorService.formatAiFailureMessageAr(
            java.net.UnknownHostException("Unable to resolve host")
        )
        assertTrue(dnsMsg.contains("DNS"))

        val appCheckMsg = VehicleSmartAdvisorService.formatAiFailureMessageAr(
            IllegalStateException("App attestation failed: 403 Forbidden")
        )
        assertTrue(appCheckMsg.contains("App Check"))
    }

    @Test
    fun solarAutoDayNightBrightnessCalculationWorks() {
        val riyadhTz = java.util.TimeZone.getTimeZone("Asia/Riyadh")
        val settings = CockpitSettings(
            selectedCityId = "riyadh",
            autoDayNightEnabled = true,
            solarDayBrightness = 0.92f,
            solarNightBrightness = 0.35f
        )

        // 1. Midday in Riyadh (12:30 local) -> Solar Day brightness
        val dayCal = java.util.Calendar.getInstance(riyadhTz).apply {
            set(2026, java.util.Calendar.MARCH, 21, 12, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val dayState = com.example.ui.computeSolarDisplayState(
            nowMillis = dayCal.timeInMillis,
            settings = settings,
            gpsLat = null,
            gpsLon = null,
            isRamadanOverride = false
        )
        assertFalse(dayState.isNight)
        assertTrue(dayState.isAutoEnabled)
        assertEquals(0.92f, dayState.targetBrightness, 0.001f)
        assertTrue(dayState.nextTransitionLabelAr.contains("يتحوّل للوضع الليلي عند المغرب"))

        // 2. Late evening in Riyadh (21:15 local) -> Solar Night brightness
        val nightCal = java.util.Calendar.getInstance(riyadhTz).apply {
            set(2026, java.util.Calendar.MARCH, 21, 21, 15, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nightState = com.example.ui.computeSolarDisplayState(
            nowMillis = nightCal.timeInMillis,
            settings = settings,
            gpsLat = null,
            gpsLon = null,
            isRamadanOverride = false
        )
        assertTrue(nightState.isNight)
        assertTrue(nightState.isAutoEnabled)
        assertEquals(0.35f, nightState.targetBrightness, 0.001f)
        assertTrue(nightState.nextTransitionLabelAr.contains("يتحوّل للوضع النهاري عند الشروق"))

        // 3. Disabled autoDayNightEnabled -> restores system brightness (-1f)
        val disabledState = com.example.ui.computeSolarDisplayState(
            nowMillis = nightCal.timeInMillis,
            settings = settings.copy(autoDayNightEnabled = false),
            gpsLat = null,
            gpsLon = null,
            isRamadanOverride = false
        )
        assertFalse(disabledState.isAutoEnabled)
        assertEquals(-1.0f, disabledState.targetBrightness, 0.001f)

        // 4. Out-of-bounds brightness values are safely clamped
        val extremeState = com.example.ui.computeSolarDisplayState(
            nowMillis = nightCal.timeInMillis,
            settings = settings.copy(solarNightBrightness = 0.02f),
            gpsLat = null,
            gpsLon = null,
            isRamadanOverride = false
        )
        assertEquals(0.15f, extremeState.targetBrightness, 0.001f)

        // 5. Padded Arabic time formatting helper
        assertEquals("05:18 م", com.example.ui.formatSolarTimePaddedAr("5:18 م"))
        assertEquals("11:45 ص", com.example.ui.formatSolarTimePaddedAr("11:45 ص"))

        // 6. Settings search discovers unified Auto Day/Night card via brightness keyword
        assertTrue(SettingsCardKey.AUTO_DAY_NIGHT in SettingsSearchHelper.matchingCardKeys("سطوع الليل"))
    }

    @Test
    fun offRoadInclinometer3DCalibrationAccelCompAxesThresholdsAndReconnectWork() {
        // 1. 3D level-ground calibration eliminates Pitch/Roll cross-axis coupling on a 30° angled dashboard
        val g = 9.80665f
        val mountRad = Math.toRadians(30.0)
        val uy = kotlin.math.cos(mountRad)
        val uz = kotlin.math.sin(mountRad)
        val calibration3D = com.example.data.telemetry.InclinometerCalibration3D(
            refGx = 0f,
            refGy = (uy * g).toFloat(),
            refGz = (uz * g).toFloat()
        )
        assertTrue(calibration3D.isValid)

        // Level ground should read ~0° pitch and ~0° roll
        val levelReading = com.example.data.telemetry.OffRoadInclinometerMath.computeTiltFromGravity3D(
            sx = calibration3D.refGx,
            sy = calibration3D.refGy,
            sz = calibration3D.refGz,
            calibration = calibration3D
        )
        assertNotNull(levelReading)
        assertEquals(0f, levelReading!!.pitchDeg, 0.1f)
        assertEquals(0f, levelReading.rollDeg, 0.1f)

        // Pure 20° right roll around vehicle forward axis: g_vec = cos(20°)*u - sin(20°)*r
        // where u = (0, cos 30°, sin 30°), r = (1, 0, 0)
        val rollRad = Math.toRadians(20.0)
        val pureRollReading = com.example.data.telemetry.OffRoadInclinometerMath.computeTiltFromGravity3D(
            sx = (-kotlin.math.sin(rollRad) * g).toFloat(),
            sy = (kotlin.math.cos(rollRad) * uy * g).toFloat(),
            sz = (kotlin.math.cos(rollRad) * uz * g).toFloat(),
            calibration = calibration3D
        )
        assertNotNull(pureRollReading)
        assertEquals(0f, pureRollReading!!.pitchDeg, 0.2f)
        assertEquals(20f, pureRollReading.rollDeg, 0.2f)

        // Pure 15° uphill climb: g_vec = cos(15°)*u - sin(15°)*f
        // where f = u x r = (0, sin 30°, -cos 30°)
        val fy = kotlin.math.sin(mountRad)
        val fz = -kotlin.math.cos(mountRad)
        val pitchRad = Math.toRadians(15.0)
        val purePitchReading = com.example.data.telemetry.OffRoadInclinometerMath.computeTiltFromGravity3D(
            sx = 0f,
            sy = ((kotlin.math.cos(pitchRad) * uy - kotlin.math.sin(pitchRad) * fy) * g).toFloat(),
            sz = ((kotlin.math.cos(pitchRad) * uz - kotlin.math.sin(pitchRad) * fz) * g).toFloat(),
            calibration = calibration3D
        )
        assertNotNull(purePitchReading)
        assertEquals(15f, purePitchReading!!.pitchDeg, 0.2f)
        assertEquals(0f, purePitchReading.rollDeg, 0.2f)

        // 2. Longitudinal acceleration dv/dt & braking pitch compensation
        val accel5 = com.example.data.telemetry.OffRoadInclinometerMath.computeLongitudinalAccelMs2(
            prevSpeedKmh = 0f,
            currentSpeedKmh = 36f,
            dtSec = 2.0f
        )
        assertNotNull(accel5)
        assertEquals(5.0f, accel5!!, 0.01f)
        assertEquals(
            6.0f,
            com.example.data.telemetry.OffRoadInclinometerMath.computeLongitudinalAccelMs2(0f, 180f, 1.0f)!!,
            0.01f
        )
        assertEquals(
            -6.0f,
            com.example.data.telemetry.OffRoadInclinometerMath.computeLongitudinalAccelMs2(180f, 0f, 1.0f)!!,
            0.01f
        )
        assertNull(com.example.data.telemetry.OffRoadInclinometerMath.computeLongitudinalAccelMs2(20f, 30f, 0.05f))
        assertNull(com.example.data.telemetry.OffRoadInclinometerMath.computeLongitudinalAccelMs2(20f, 30f, 5.0f))

        // 2.81 m/s² throttle creates ~16° false uphill pitch -> compensation removes it
        val compensatedPitch = com.example.data.telemetry.OffRoadInclinometerMath.compensatePitchForLongitudinalAccel(
            gravityPitchDeg = 16.0f,
            longitudinalAccelMs2 = 2.81f
        )
        assertEquals(0f, compensatedPitch, 0.25f)

        // ComplementaryTiltFilter without gyro rejects throttle pitch spike when dv/dt is supplied
        val filter = com.example.data.telemetry.ComplementaryTiltFilter()
        filter.onGravityTiltSample(
            gravityPitchDeg = 0f,
            gravityRollDeg = 0f,
            gyroActiveNow = false,
            longitudinalAccelMs2 = 0f
        )
        val (filteredPitch, _) = filter.onGravityTiltSample(
            gravityPitchDeg = 14.0f,
            gravityRollDeg = 0f,
            accelMagnitudeMs2 = 10.1f,
            isDynamicLinearMotion = true,
            antiVibrationEnabled = true,
            gyroActiveNow = false,
            longitudinalAccelMs2 = 2.45f
        )
        assertTrue("Expected longitudinal accel compensation to prevent pitch spike, got $filteredPitch", kotlin.math.abs(filteredPitch) < 1.0f)

        // 3. Axis swap & invert + unified resolveCalibratedAndTransformedTilt
        val (builtInP, builtInR) = com.example.data.telemetry.OffRoadInclinometerMath.resolveCalibratedAndTransformedTilt(
            rawPitchDeg = 10f,
            rawRollDeg = -4f,
            isUsing3DGravityCalibration = true,
            pitchOffsetDeg = 7f,
            rollOffsetDeg = 5f,
            swapAxes = true,
            invertPitch = true,
            invertRoll = false
        )
        // 3D mode skips scalar offsets: (10, -4) -> swap (-4, 10) -> invertPitch (4, 10)
        assertEquals(4f, builtInP, 0.01f)
        assertEquals(10f, builtInR, 0.01f)

        val (extP, extR) = com.example.data.telemetry.OffRoadInclinometerMath.resolveCalibratedAndTransformedTilt(
            rawPitchDeg = 17f,
            rawRollDeg = 1f,
            isUsing3DGravityCalibration = false,
            pitchOffsetDeg = 7f,
            rollOffsetDeg = 5f,
            swapAxes = false,
            invertPitch = false,
            invertRoll = true
        )
        // External mode applies scalar offsets: (17-7=10, 1-5=-4) -> invertRoll (10, +4)
        assertEquals(10f, extP, 0.01f)
        assertEquals(4f, extR, 0.01f)

        // 4. Custom rollover thresholds & TiltDangerKind
        assertEquals(
            com.example.data.telemetry.TiltSafetyLevel.SAFE,
            com.example.data.telemetry.OffRoadNavigationMath.evaluateTiltSafety(
                pitchDeg = 5f,
                rollDeg = 19f,
                rollWarningDeg = 20f,
                rollDangerDeg = 28f,
                pitchDangerDeg = 30f
            )
        )
        assertEquals(
            com.example.data.telemetry.TiltDangerKind.NONE,
            com.example.data.telemetry.OffRoadNavigationMath.evaluateTiltDangerKind(5f, 19f, 28f, 30f)
        )
        assertEquals(
            com.example.data.telemetry.TiltSafetyLevel.CAUTION,
            com.example.data.telemetry.OffRoadNavigationMath.evaluateTiltSafety(5f, 21f, 20f, 28f, 30f)
        )
        assertEquals(
            com.example.data.telemetry.TiltSafetyLevel.DANGER,
            com.example.data.telemetry.OffRoadNavigationMath.evaluateTiltSafety(5f, 28f, 20f, 28f, 30f)
        )
        val rollDanger = com.example.data.telemetry.OffRoadNavigationMath.evaluateTiltDangerKind(5f, 28f, 28f, 30f)
        assertEquals(com.example.data.telemetry.TiltDangerKind.ROLL_DANGER, rollDanger)
        assertEquals("تحذير: ميلان جانبي خطر", rollDanger.spokenAlertAr)

        assertEquals(
            com.example.data.telemetry.TiltSafetyLevel.DANGER,
            com.example.data.telemetry.OffRoadNavigationMath.evaluateTiltSafety(30f, 4f, 20f, 28f, 30f)
        )
        val pitchDanger = com.example.data.telemetry.OffRoadNavigationMath.evaluateTiltDangerKind(30f, 4f, 28f, 30f)
        assertEquals(com.example.data.telemetry.TiltDangerKind.PITCH_DANGER, pitchDanger)
        assertEquals("تحذير: انحدار شديد", pitchDanger.spokenAlertAr)

        // 5. Bluetooth tilt sensor stepped auto-reconnect backoff (3s -> 6s -> 12s, max 5 attempts)
        assertEquals(5, com.example.data.telemetry.BluetoothTiltSensorManager.MAX_RECONNECT_ATTEMPTS)
        assertEquals(3_000L, com.example.data.telemetry.BluetoothTiltSensorManager.reconnectDelayForAttemptMs(1))
        assertEquals(6_000L, com.example.data.telemetry.BluetoothTiltSensorManager.reconnectDelayForAttemptMs(2))
        assertEquals(12_000L, com.example.data.telemetry.BluetoothTiltSensorManager.reconnectDelayForAttemptMs(3))
        assertEquals(12_000L, com.example.data.telemetry.BluetoothTiltSensorManager.reconnectDelayForAttemptMs(4))
        assertEquals(12_000L, com.example.data.telemetry.BluetoothTiltSensorManager.reconnectDelayForAttemptMs(5))
    }

    @Test
    fun proactiveCarOwnerAdvisorWeatherShiftAndCopilotRouterWork() {
        // 1. 6-hour upcoming weather shift detection (rain at +2h and strong wind at +3h)
        val rainShift = com.example.data.weather.WeatherService.detectUpcomingWeatherShift(
            currentCode = 0,
            currentTempC = 30,
            currentWindKmh = 10,
            hourlyCodes = listOf(0, 2, 63, 61, 3, 2),
            hourlyTemps = listOf(30, 29, 26, 25, 24, 24),
            hourlyWinds = listOf(10, 14, 22, 20, 15, 12),
            hourlyPrecipProbs = listOf(5, 20, 75, 60, 20, 10)
        )
        assertNotNull(rainShift)
        assertEquals(63, rainShift!!.weatherCode)
        assertEquals(75, rainShift.maxPrecipProbability)
        assertTrue(
            "Expected 2-hour rain summary, got: ${rainShift.summaryAr}",
            rainShift.summaryAr.contains("متوقع أمطار بعد ساعتين")
        )

        val windShift = com.example.data.weather.WeatherService.detectUpcomingWeatherShift(
            currentCode = 1,
            currentTempC = 33,
            currentWindKmh = 18,
            hourlyCodes = listOf(1, 1, 2, 2, 1, 1),
            hourlyTemps = listOf(33, 34, 35, 36, 35, 34),
            hourlyWinds = listOf(18, 24, 31, 42, 30, 22),
            hourlyPrecipProbs = listOf(0, 0, 5, 5, 0, 0)
        )
        assertNotNull(windShift)
        assertEquals(42, windShift!!.maxWindKmh)
        assertTrue(
            "Expected dust/wind summary, got: ${windShift.summaryAr}",
            windShift.summaryAr.contains("رياح قوية وغبار")
        )

        val parsedRain = com.example.data.weather.WeatherUiState.Ready(
            cityNameAr = "الرياض",
            temperatureC = 30,
            windKmh = 10,
            conditionAr = "سماء صافية",
            weatherCode = 0,
            isDay = true,
            isFromGps = false,
            upcomingShiftSummaryAr = rainShift.summaryAr,
            upcomingWeatherCode = rainShift.weatherCode,
            maxUpcomingWindKmh = rainShift.maxWindKmh,
            maxUpcomingTempC = rainShift.maxTempC,
            maxPrecipitationProbability = rainShift.maxPrecipProbability
        )

        // 2. Proactive Weather Transition & Cooldown
        val advisor = com.example.data.advisor.ProactiveCarOwnerAdvisor()
        val clearWeather = com.example.data.weather.WeatherUiState.Ready(
            cityNameAr = "الرياض",
            temperatureC = 28,
            windKmh = 12,
            conditionAr = "سماء صافية",
            weatherCode = 0,
            isDay = true,
            isFromGps = true
        )
        val rainNowWeather = clearWeather.copy(
            conditionAr = "أمطار",
            weatherCode = 61
        )
        val t0 = 1_760_000_000_000L
        val weatherAlert = advisor.evaluateWeatherTransition(
            previous = clearWeather,
            current = rainNowWeather,
            nowMillis = t0
        )
        assertNotNull(weatherAlert)
        assertEquals(com.example.data.advisor.ProactiveAlertKind.WEATHER_SHIFT, weatherAlert!!.kind)
        assertTrue(weatherAlert.isUrgent)
        assertEquals(com.example.data.advisor.AdvisorActionType.TOGGLE_MINI_MAP, weatherAlert.suggestedActionType)
        // Cooldown prevents immediate duplicate
        val duplicateWeatherAlert = advisor.evaluateWeatherTransition(
            previous = clearWeather,
            current = rainNowWeather,
            nowMillis = t0 + 60_000L
        )
        assertNull(duplicateWeatherAlert)

        // 3. Morning Startup Briefing: first morning run, same-day dedup, and >3h idle gap
        val morningCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 15, 7, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val morningMillis = morningCal.timeInMillis
        val todayEpochDay = com.example.data.advisor.VehicleDocumentsEvaluator.todayEpochDay(morningMillis)
        val urgentDoc = com.example.data.advisor.VehicleDocumentSummary(
            type = com.example.data.advisor.VehicleDocumentType.INSURANCE,
            expiryIsoDate = "2026-10-20",
            daysRemaining = 5L,
            status = com.example.data.advisor.DocumentExpiryStatus.URGENT_30_DAYS,
            subtitleAr = "ينتهي بعد 5 أيام"
        )
        val morningInput = com.example.data.advisor.MorningBriefingInput(
            vehicleName = "هافال H9",
            nowMillis = morningMillis,
            lastMorningBriefingEpochDay = todayEpochDay - 1L,
            lastSessionActiveMillis = morningMillis - 20L * 60_000L,
            weather = parsedRain,
            isObdConnected = true,
            batteryVolts = 11.7f,
            engineTempC = 86,
            gearboxTempC = 78,
            minTirePsi = 33,
            sandTireModeEnabled = false,
            urgentMaintenance = listOf(
                com.example.data.advisor.MaintenanceDueSnapshot(
                    titleAr = "زيت المحرك",
                    consumedPercent = 92,
                    remainingKm = 400.0
                )
            ),
            urgentDocuments = listOf(urgentDoc)
        )
        val briefing = advisor.evaluateMorningBriefing(morningInput)
        assertNotNull(briefing)
        assertEquals(com.example.data.advisor.ProactiveAlertKind.MORNING_BRIEFING, briefing!!.kind)
        assertTrue(briefing.bodyAr.contains("الرياض"))
        assertTrue(briefing.bodyAr.contains("زيت المحرك"))
        assertTrue(briefing.bodyAr.contains("وثائق"))
        assertTrue(briefing.bodyAr.contains("نصيحة اليوم"))

        // Same day 30 minutes later -> skipped
        val sameDayRepeat = advisor.evaluateMorningBriefing(
            morningInput.copy(
                nowMillis = morningMillis + 30L * 60_000L,
                lastMorningBriefingEpochDay = todayEpochDay,
                lastSessionActiveMillis = morningMillis
            )
        )
        assertNull(sameDayRepeat)

        // > 3 hours idle gap -> emitted again
        val afterLongStop = advisor.evaluateMorningBriefing(
            morningInput.copy(
                nowMillis = morningMillis + com.example.data.advisor.ProactiveCarOwnerAdvisor.THREE_HOURS_MS + 60_000L,
                lastMorningBriefingEpochDay = todayEpochDay,
                lastSessionActiveMillis = morningMillis
            )
        )
        assertNotNull(afterLongStop)

        // 4. Thermal, New DTC, and Continuous Driving Rest Alerts
        val thermalAlert = advisor.evaluateThermalEvent(
            engineTempC = 108,
            gearboxTempC = 92,
            isObdOrDemoLive = true,
            nowMillis = t0
        )
        assertNotNull(thermalAlert)
        assertEquals(com.example.data.advisor.ProactiveAlertKind.THERMAL_WARNING, thermalAlert!!.kind)
        assertEquals(com.example.data.advisor.AdvisorActionType.RUN_OBD_SCAN, thermalAlert.suggestedActionType)
        assertNull(advisor.evaluateThermalEvent(108, 92, true, t0 + 30_000L))

        val dtcAlert1 = advisor.evaluateNewDtcCodes(listOf("P0420"), nowMillis = t0)
        assertNotNull(dtcAlert1)
        assertEquals(com.example.data.advisor.ProactiveAlertKind.NEW_DTC_FAULT, dtcAlert1!!.kind)
        assertNull(advisor.evaluateNewDtcCodes(listOf("P0420"), nowMillis = t0 + 20L * 60_000L))
        val dtcAlert2 = advisor.evaluateNewDtcCodes(listOf("P0420", "P0300"), nowMillis = t0 + 20L * 60_000L)
        assertNotNull(dtcAlert2)
        assertTrue(dtcAlert2!!.titleAr.contains("P0300"))

        val restAlert = advisor.buildContinuousDrivingRestAlert(125, nowMillis = t0)
        assertEquals(com.example.data.advisor.ProactiveAlertKind.CONTINUOUS_DRIVING_REST, restAlert.kind)
        assertEquals(com.example.data.advisor.AdvisorActionType.NAVIGATE_MAPS, restAlert.suggestedActionType)
        assertEquals("أقرب محطة بنزين واستراحة", restAlert.suggestedActionParams["query"])

        // 5. Offline Quick Command Matching
        val offroadCmd = com.example.data.advisor.SmartAdvisorActionRouter.matchOfflineQuickCommand("شغّل وضع البر")
        assertNotNull(offroadCmd)
        assertEquals(com.example.data.advisor.AdvisorActionType.OPEN_OFFROAD, offroadCmd!!.first)

        val tireShopCmd = com.example.data.advisor.SmartAdvisorActionRouter.matchOfflineQuickCommand("أقرب بنشر")
        assertNotNull(tireShopCmd)
        assertEquals(com.example.data.advisor.AdvisorActionType.NAVIGATE_MAPS, tireShopCmd!!.first)
        assertEquals("أقرب بنشر كفرات", tireShopCmd.second["query"])

        val obdCmd = com.example.data.advisor.SmartAdvisorActionRouter.matchOfflineQuickCommand("افحص أعطال OBD")
        assertNotNull(obdCmd)
        assertEquals(com.example.data.advisor.AdvisorActionType.RUN_OBD_SCAN, obdCmd!!.first)

        val callCmd = com.example.data.advisor.SmartAdvisorActionRouter.matchOfflineQuickCommand("اتصل على أبو فهد")
        assertNotNull(callCmd)
        assertEquals(com.example.data.advisor.AdvisorActionType.CALL_CONTACT, callCmd!!.first)
        assertEquals("أبو فهد", callCmd.second["contactName"])
    }

    @Test
    fun puckVoiceEngineCacheLruWavAndProactiveClipMappingWork() {
        // 1. Deterministic SHA-256 cache key normalization
        val keyA = com.example.data.audio.AdvisorVoiceEngine.computeTextCacheKey("  مرحباً بك في سيارتك!  ")
        val keyB = com.example.data.audio.AdvisorVoiceEngine.computeTextCacheKey("مرحباً   بك في سيارتك!")
        val keyC = com.example.data.audio.AdvisorVoiceEngine.computeTextCacheKey("نص مختلف")
        assertEquals(64, keyA.length)
        assertEquals(keyA, keyB)
        assertTrue(keyA != keyC)

        // 2. Sample rate parsing & PCM-16 mono -> RIFF/WAVE wrapping
        assertEquals(24_000, com.example.data.audio.AdvisorVoiceEngine.parseSampleRateFromMime("audio/L16;codec=pcm;rate=24000"))
        assertEquals(16_000, com.example.data.audio.AdvisorVoiceEngine.parseSampleRateFromMime("audio/pcm;rate=16000"))
        val rawPcm = ByteArray(100) { (it % 127).toByte() }
        val (wavBytes, wavExt) = com.example.data.audio.AdvisorVoiceEngine.preparePlayableAudioBytes(rawPcm, "audio/L16;codec=pcm;rate=24000")
        assertEquals("wav", wavExt)
        assertEquals(144, wavBytes.size)
        assertEquals('R'.code.toByte(), wavBytes[0])
        assertEquals('I'.code.toByte(), wavBytes[1])
        assertEquals('F'.code.toByte(), wavBytes[2])
        assertEquals('F'.code.toByte(), wavBytes[3])
        assertEquals('W'.code.toByte(), wavBytes[8])
        assertEquals('A'.code.toByte(), wavBytes[9])
        assertEquals('V'.code.toByte(), wavBytes[10])
        assertEquals('E'.code.toByte(), wavBytes[11])

        // Already-encoded MP3 bytes pass through without re-wrapping
        val fakeMp3 = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 0x04, 0x00, 0x01, 0x02, 0x03)
        val (mp3Out, mp3Ext) = com.example.data.audio.AdvisorVoiceEngine.preparePlayableAudioBytes(fakeMp3, "audio/mpeg")
        assertEquals("mp3", mp3Ext)
        assertEquals(fakeMp3.size, mp3Out.size)

        // 3. LRU Cache eviction (oldest lastModified deleted first when over cap)
        val tempDir = java.nio.file.Files.createTempDirectory("puck_cache_test").toFile()
        try {
            val f1 = java.io.File(tempDir, "old.wav").apply {
                writeBytes(ByteArray(400))
                setLastModified(1_000_000L)
            }
            val f2 = java.io.File(tempDir, "mid.wav").apply {
                writeBytes(ByteArray(400))
                setLastModified(2_000_000L)
            }
            val f3 = java.io.File(tempDir, "new.wav").apply {
                writeBytes(ByteArray(400))
                setLastModified(3_000_000L)
            }
            com.example.data.audio.AdvisorVoiceEngine.enforceCacheLruLimit(tempDir, maxBytes = 850L)
            assertFalse("Expected oldest file to be evicted", f1.exists())
            assertTrue("Expected newer files to remain", f2.exists() && f3.exists())
        } finally {
            tempDir.deleteRecursively()
        }

        // 4. ProactiveCarOwnerAdvisor Puck clip mappings (Welcome, Rain, Dust, Engine Hot, Tire Low)
        val advisor = com.example.data.advisor.ProactiveCarOwnerAdvisor()
        val t0 = 1_760_100_000_000L

        val rainAlert = advisor.evaluateWeatherTransition(
            previous = com.example.data.weather.WeatherUiState.Ready("الرياض", 29, 10, "سماء صافية", 0, true, false),
            current = com.example.data.weather.WeatherUiState.Ready("الرياض", 25, 18, "أمطار", 63, true, false),
            nowMillis = t0
        )
        assertNotNull(rainAlert)
        assertEquals(com.example.data.audio.PuckVoiceClip.RAIN_ALERT, rainAlert!!.puckClip)

        val dustAdvisor = com.example.data.advisor.ProactiveCarOwnerAdvisor()
        val dustAlert = dustAdvisor.evaluateWeatherTransition(
            previous = null,
            current = com.example.data.weather.WeatherUiState.Ready("الدمام", 34, 42, "غائم جزئياً", 2, true, false, maxUpcomingWindKmh = 42),
            nowMillis = t0
        )
        assertNotNull(dustAlert)
        assertEquals(com.example.data.audio.PuckVoiceClip.DUST_ALERT, dustAlert!!.puckClip)

        val hotAlert = advisor.evaluateThermalEvent(engineTempC = 109, gearboxTempC = 85, isObdOrDemoLive = true, nowMillis = t0)
        assertNotNull(hotAlert)
        assertEquals(com.example.data.audio.PuckVoiceClip.ENGINE_HOT, hotAlert!!.puckClip)

        val tireAlert = advisor.evaluateLowTireEvent("أمامي يمين (24 PSI)", minTirePsi = 24, isLiveOrDemo = true, nowMillis = t0)
        assertNotNull(tireAlert)
        assertEquals(com.example.data.advisor.ProactiveAlertKind.LOW_TIRE_PRESSURE, tireAlert!!.kind)
        assertEquals(com.example.data.audio.PuckVoiceClip.TIRE_LOW, tireAlert.puckClip)
        assertEquals(com.example.data.advisor.AdvisorActionType.NAVIGATE_MAPS, tireAlert.suggestedActionType)
        assertEquals("أقرب بنشر كفرات", tireAlert.suggestedActionParams["query"])
        assertNull(advisor.evaluateLowTireEvent("أمامي يمين (24 PSI)", minTirePsi = 24, isLiveOrDemo = true, nowMillis = t0 + 60_000L))
    }

    @Test
    fun fastVoiceChatLocalFastPathSentenceSplitterAndWakeWordWork() {
        // 1. SentenceStreamSplitter emits immediately on first Arabic comma/period without waiting for end
        val splitter = com.example.data.ai.SentenceStreamSplitter()
        assertTrue(splitter.appendChunk("أبشر يا غالي").isEmpty())
        val firstBatch = splitter.appendChunk("، حرارة المكينة 89 درجة. وأمور ")
        assertEquals(2, firstBatch.size)
        assertEquals("أبشر يا غالي،", firstBatch[0])
        assertEquals("حرارة المكينة 89 درجة.", firstBatch[1])
        val secondBatch = splitter.appendChunk("القير طيبة")
        assertTrue(secondBatch.isEmpty())
        assertEquals("وأمور القير طيبة", splitter.flush())
        assertNull(splitter.flush())

        // 2. Sub-100ms Local Fast-Path command matching (screens, Quran play/stop, themes, telemetry, prayer, weather)
        val router = com.example.data.advisor.SmartAdvisorActionRouter
        assertEquals(
            com.example.data.advisor.AdvisorActionType.NAVIGATE_MAPS to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("افتح الخريطة")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.OPEN_MAINTENANCE to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("افتح الصيانة")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.PLAY_QURAN to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("شغّل إذاعة القرآن")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.STOP_QURAN to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("وقف إذاعة القرآن")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.OPEN_QURAN to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("افتح شاشة القرآن")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.OPEN_OFFROAD to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("افتح الأوف رود")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.OPEN_CUSTOMIZATION to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("افتح التخصيص")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.OPEN_HOME to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("ارجع للشاشة الرئيسية")
        )

        val alulaTheme = router.matchLocalFastPathCommand("غيّر الثيم للعلا")
        assertNotNull(alulaTheme)
        assertEquals(com.example.data.advisor.AdvisorActionType.CHANGE_THEME, alulaTheme!!.first)
        assertEquals("alula_elephant_rock", alulaTheme.second["sceneId"])

        val riyadhTheme = router.matchLocalFastPathCommand("خلفية الرياض")
        assertEquals("riyadh_towers", riyadhTheme?.second?.get("sceneId"))

        val desertTheme = router.matchLocalFastPathCommand("ثيم الصحراء")
        assertEquals("desert", desertTheme?.second?.get("sceneId"))

        val nightTheme = router.matchLocalFastPathCommand("حولها ثيم ليلي")
        assertEquals("obsidian_sky", nightTheme?.second?.get("sceneId"))

        assertEquals(
            com.example.data.advisor.AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "engine_temp"),
            router.matchLocalFastPathCommand("كم حرارة المكينة؟")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "gearbox_temp"),
            router.matchLocalFastPathCommand("كم حرارة القير")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "tires"),
            router.matchLocalFastPathCommand("كم ضغط الكفرات")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.READ_TELEMETRY to mapOf("metric" to "battery"),
            router.matchLocalFastPathCommand("كم فولت البطارية")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.READ_PRAYER_TIME to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("متى الصلاة الجاية؟")
        )
        assertEquals(
            com.example.data.advisor.AdvisorActionType.READ_WEATHER to emptyMap<String, String>(),
            router.matchLocalFastPathCommand("كيف الجو اليوم")
        )
        assertNull(router.matchLocalFastPathCommand("وش أحسن قهوة في الرياض؟"))

        // 3. Hands-Free Wake Word detection + inline command extraction + stop-conversation phrases
        val wakeOnly = com.example.data.audio.HandsFreeWakeWordController.detectWakeWordAndCommand("يا مساعد")
        assertNotNull(wakeOnly)
        assertEquals("", wakeOnly!!.trailingCommand)

        val wakeWithCmd = com.example.data.audio.HandsFreeWakeWordController.detectWakeWordAndCommand("يا مساعد افتح الخريطة")
        assertNotNull(wakeWithCmd)
        assertEquals("افتح الخريطه", wakeWithCmd!!.trailingCommand)

        val wakeKhawi = com.example.data.audio.HandsFreeWakeWordController.detectWakeWordAndCommand("يا خوي كم حرارة المكينة")
        assertNotNull(wakeKhawi)
        assertEquals("كم حراره المكينه", wakeKhawi!!.trailingCommand)

        val wakeHala = com.example.data.audio.HandsFreeWakeWordController.detectWakeWordAndCommand("هلا مساعد شغل القرآن")
        assertNotNull(wakeHala)
        assertEquals("شغل القران", wakeHala!!.trailingCommand)

        assertNull(com.example.data.audio.HandsFreeWakeWordController.detectWakeWordAndCommand("الجو جميل اليوم"))

        assertTrue(com.example.data.audio.HandsFreeWakeWordController.isStopConversationPhrase("خلاص"))
        assertTrue(com.example.data.audio.HandsFreeWakeWordController.isStopConversationPhrase("شكراً"))
        assertTrue(com.example.data.audio.HandsFreeWakeWordController.isStopConversationPhrase("قف"))
        assertTrue(com.example.data.audio.HandsFreeWakeWordController.isStopConversationPhrase("مع السلامة"))
        assertFalse(com.example.data.audio.HandsFreeWakeWordController.isStopConversationPhrase("افتح الخريطة"))
    }

    @Test
    fun obd2GearboxTempParserAndSpeedCalibrationWork() {
        // 1. CAN TX/RX pairs (ATSH + ATCRA) and all 7 candidate gearbox PIDs are configured
        assertEquals(
            listOf("7E1" to "7E9", "7E2" to "7EA", "7E0" to "7E8"),
            com.example.data.telemetry.HAVAL_TCU_CAN_TARGETS.map { it.header to it.rxFilter }
        )
        assertEquals(
            listOf("221940", "221E1C", "2211B3", "224650", "221004", "22F405", "01FE"),
            com.example.data.telemetry.GEARBOX_TEMP_CANDIDATE_PIDS
        )

        // 2. 1-byte UDS positive response (62 19 40 78 -> 0x78 - 40 = 80°C)
        assertEquals(80, com.example.data.telemetry.parseGearboxTempCFromRaw("SEARCHING...\r\n7E9 04 62 19 40 78\r\n>"))

        // 3. 2-byte UDS positive response (62 1E 1C 04 B0 -> ((0x04B0 = 1200) / 10) - 40 = 80°C)
        assertEquals(80, com.example.data.telemetry.parseGearboxTempCFromRaw("62 1E 1C 04 B0 >"))

        // 4. Mode 01 PID FE response (41 FE 7D -> 125 - 40 = 85°C)
        assertEquals(85, com.example.data.telemetry.parseGearboxTempCFromRaw("7E8 03 41 FE 7D"))

        // 5. Reject UDS negative responses (7F ...), NO DATA, and out-of-range values
        assertNull(com.example.data.telemetry.parseGearboxTempCFromRaw("7E9 03 7F 22 31 >"))
        assertNull(com.example.data.telemetry.parseGearboxTempCFromRaw("SEARCHING...\r\nNO DATA\r\n>"))
        assertNull(com.example.data.telemetry.parseGearboxTempCFromRaw("62 19 40 FF")) // 255 - 40 = 215 > 160
        assertNull(com.example.data.telemetry.parseGearboxTempCFromRaw("62 19 40 05")) // 5 - 40 = -35 < -20

        // 6. Dashboard speed calibration formula & strict stationary zero invariant
        assertEquals(0, com.example.data.telemetry.computeCalibratedSpeedKmh(rawSpeedKmh = 0, calibrationPercent = 4f, calibrationOffsetKmh = 5))
        assertEquals(0, com.example.data.telemetry.computeCalibratedSpeedKmh(rawSpeedKmh = 0, calibrationPercent = -5f, calibrationOffsetKmh = 8))
        assertEquals(0, com.example.data.telemetry.computeCalibratedSpeedKmh(rawSpeedKmh = -2, calibrationPercent = 3.5f, calibrationOffsetKmh = 3))

        // Active motion calibration: 100 km/h with +3.5% -> 104 km/h
        assertEquals(104, com.example.data.telemetry.computeCalibratedSpeedKmh(rawSpeedKmh = 100, calibrationPercent = 3.5f, calibrationOffsetKmh = 0))
        // 100 km/h with +3% and +2 km/h fixed offset -> 105 km/h
        assertEquals(105, com.example.data.telemetry.computeCalibratedSpeedKmh(rawSpeedKmh = 100, calibrationPercent = 3f, calibrationOffsetKmh = 2))
        // Negative offset never produces negative speed
        assertEquals(0, com.example.data.telemetry.computeCalibratedSpeedKmh(rawSpeedKmh = 3, calibrationPercent = -10f, calibrationOffsetKmh = -8))

        // 7. Calibration label formatting & Settings search discovery
        assertEquals("0%", com.example.ui.components.formatCalibrationPercentLabel(0f))
        assertEquals("+3.5%", com.example.ui.components.formatCalibrationPercentLabel(3.5f))
        assertEquals("-2%", com.example.ui.components.formatCalibrationPercentLabel(-2f))
        assertEquals("0 كم/س", com.example.ui.components.formatCalibrationOffsetLabel(0))
        assertEquals("+3 كم/س", com.example.ui.components.formatCalibrationOffsetLabel(3))
        assertEquals("-2 كم/س", com.example.ui.components.formatCalibrationOffsetLabel(-2))
        assertTrue(SettingsCardKey.OBD2_CONNECTION in SettingsSearchHelper.matchingCardKeys("معايرة عداد السرعة"))
        assertTrue(SettingsCardKey.OBD2_CONNECTION in SettingsSearchHelper.matchingCardKeys("حرارة القير"))
    }

    @Test
    fun multiSourceHeadlightsCanbusAndTurnSignalPriorityWork() {
        // 1. Headlight source modes: AUTO, SYSTEM_ILL, OBD2, GPS_SUNSET
        // AUTO prioritizes System ILL when car switches night mode ON even during daytime
        val autoIllOn = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = "AUTO",
            systemHeadlightsOn = true,
            hasObservedSystemIllTransition = false,
            canbusHeadlightsOn = null,
            obdHeadlightsOn = false,
            isObdConnected = true,
            gpsSunsetNightNow = false
        )
        assertTrue(autoIllOn.headlightsOn)
        assertEquals("شاشة السيارة", autoIllOn.activeSourceAr)

        // AUTO falls back to OBD2 if system ILL hasn't toggled and is OFF
        val autoObdFallback = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = "AUTO",
            systemHeadlightsOn = false,
            hasObservedSystemIllTransition = false,
            canbusHeadlightsOn = null,
            obdHeadlightsOn = true,
            isObdConnected = true,
            gpsSunsetNightNow = false
        )
        assertTrue(autoObdFallback.headlightsOn)
        assertEquals("OBD2", autoObdFallback.activeSourceAr)

        // AUTO falls back to GPS Sunset when neither ILL nor OBD2 lighting is active
        val autoSunsetFallback = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = "AUTO",
            systemHeadlightsOn = false,
            hasObservedSystemIllTransition = false,
            canbusHeadlightsOn = null,
            obdHeadlightsOn = null,
            isObdConnected = false,
            gpsSunsetNightNow = true
        )
        assertTrue(autoSunsetFallback.headlightsOn)
        assertEquals("وقت الغروب", autoSunsetFallback.activeSourceAr)

        // SYSTEM_ILL strictly tracks system ILL state
        val illOff = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = "SYSTEM_ILL",
            systemHeadlightsOn = false,
            hasObservedSystemIllTransition = false,
            canbusHeadlightsOn = null,
            obdHeadlightsOn = true,
            isObdConnected = true,
            gpsSunsetNightNow = true
        )
        assertFalse(illOff.headlightsOn)
        assertEquals("شاشة السيارة", illOff.activeSourceAr)

        // OBD2 mode uses OBD2 when connected & non-null, falls back to GPS Sunset when disconnected
        val obdConnected = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = "OBD2",
            systemHeadlightsOn = false,
            hasObservedSystemIllTransition = false,
            canbusHeadlightsOn = null,
            obdHeadlightsOn = true,
            isObdConnected = true,
            gpsSunsetNightNow = false
        )
        assertTrue(obdConnected.headlightsOn)
        assertEquals("OBD2", obdConnected.activeSourceAr)

        val obdDisconnected = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = "OBD2",
            systemHeadlightsOn = true,
            hasObservedSystemIllTransition = true,
            canbusHeadlightsOn = null,
            obdHeadlightsOn = null,
            isObdConnected = false,
            gpsSunsetNightNow = true
        )
        assertTrue(obdDisconnected.headlightsOn)
        assertTrue(obdDisconnected.activeSourceAr.contains("الغروب"))

        // GPS_SUNSET ignores ILL and OBD2
        val gpsOnly = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = "GPS_SUNSET",
            systemHeadlightsOn = true,
            hasObservedSystemIllTransition = true,
            canbusHeadlightsOn = true,
            obdHeadlightsOn = true,
            isObdConnected = true,
            gpsSunsetNightNow = false
        )
        assertFalse(gpsOnly.headlightsOn)
        assertEquals("وقت الغروب", gpsOnly.activeSourceAr)

        // 2. 4-tier Turn Signal Priority: Manual Hazard > Canbus > OBD2 BCM > GPS
        val p1Manual = com.example.data.telemetry.resolveEffectiveTurnSignal(
            isManualHazardOn = true,
            canbusListenerEnabled = true,
            canbusTurnSignal = TurnSignalState.LEFT,
            hasReceivedCanbusSignal = true,
            canbusSourceLabelAr = "كانبس FYT/Syu",
            obdTurnSignalSyncEnabled = true,
            isObdConnected = true,
            obdTurnSignal = TurnSignalState.RIGHT,
            gpsTurnSignal = TurnSignalState.RIGHT
        )
        assertEquals(TurnSignalState.HAZARD, p1Manual.turnSignal)

        val p2Canbus = com.example.data.telemetry.resolveEffectiveTurnSignal(
            isManualHazardOn = false,
            canbusListenerEnabled = true,
            canbusTurnSignal = TurnSignalState.LEFT,
            hasReceivedCanbusSignal = true,
            canbusSourceLabelAr = "كانبس FYT/Syu",
            obdTurnSignalSyncEnabled = true,
            isObdConnected = true,
            obdTurnSignal = TurnSignalState.RIGHT,
            gpsTurnSignal = TurnSignalState.RIGHT
        )
        assertEquals(TurnSignalState.LEFT, p2Canbus.turnSignal)
        assertEquals("كانبس FYT/Syu", p2Canbus.activeSourceAr)

        val p3Obd = com.example.data.telemetry.resolveEffectiveTurnSignal(
            isManualHazardOn = false,
            canbusListenerEnabled = true,
            canbusTurnSignal = TurnSignalState.NONE,
            hasReceivedCanbusSignal = false,
            canbusSourceLabelAr = "كانبس الشاشة",
            obdTurnSignalSyncEnabled = true,
            isObdConnected = true,
            obdTurnSignal = TurnSignalState.RIGHT,
            gpsTurnSignal = TurnSignalState.LEFT
        )
        assertEquals(TurnSignalState.RIGHT, p3Obd.turnSignal)
        assertEquals("OBD2", p3Obd.activeSourceAr)

        val p4GpsFallback = com.example.data.telemetry.resolveEffectiveTurnSignal(
            isManualHazardOn = false,
            canbusListenerEnabled = true,
            canbusTurnSignal = TurnSignalState.NONE,
            hasReceivedCanbusSignal = false,
            canbusSourceLabelAr = "كانبس الشاشة",
            obdTurnSignalSyncEnabled = false,
            isObdConnected = true,
            obdTurnSignal = TurnSignalState.RIGHT,
            gpsTurnSignal = TurnSignalState.LEFT
        )
        assertEquals(TurnSignalState.LEFT, p4GpsFallback.turnSignal)
        assertEquals("GPS", p4GpsFallback.activeSourceAr)

        // 3. Canbus Intent Parser (FYT/Syu, TS10/Topway, MTC)
        val fytMsg = com.example.data.telemetry.CanbusIntentParser.parsePayload(
            action = "com.syu.ms.canbus.report",
            extras = mapOf("ill" to 1, "turn_left" to true)
        )
        assertNotNull(fytMsg)
        assertEquals(true, fytMsg!!.headlightsOn)
        assertEquals(TurnSignalState.LEFT, fytMsg.turnSignal)
        assertEquals("كانبس FYT/Syu", fytMsg.sourceLabelAr)

        val ts10Hazard = com.example.data.telemetry.CanbusIntentParser.parsePayload(
            action = "com.ts.MainUI.action.CANBUS_DATA",
            extras = mapOf("turn_left" to 1, "turn_right" to 1, "night_mode" to "off")
        )
        assertNotNull(ts10Hazard)
        assertEquals(false, ts10Hazard!!.headlightsOn)
        assertEquals(TurnSignalState.HAZARD, ts10Hazard.turnSignal)
        assertEquals("كانبس TS10/Topway", ts10Hazard.sourceLabelAr)

        val mtcRight = com.example.data.telemetry.CanbusIntentParser.parsePayload(
            action = "com.microntek.canbusdisplay",
            extras = mapOf("turn_signal" to "right")
        )
        assertNotNull(mtcRight)
        assertEquals(TurnSignalState.RIGHT, mtcRight!!.turnSignal)
        assertEquals("كانبس MTC", mtcRight.sourceLabelAr)

        // 4. OBD2 BCM targets (740->748, 726->72E) & UDS frame parser
        assertEquals(
            listOf("740" to "748", "726" to "72E"),
            com.example.data.telemetry.HAVAL_BCM_CAN_TARGETS.map { it.header to it.rxFilter }
        )
        val bcmLightsAndLeft = com.example.data.telemetry.parseBcmLightingFromRaw("748 04 62 B0 01 12 >")
        assertNotNull(bcmLightsAndLeft)
        assertEquals(true, bcmLightsAndLeft!!.headlightsOn)
        assertEquals(TurnSignalState.LEFT, bcmLightsAndLeft.turnSignal)

        assertNull(com.example.data.telemetry.parseBcmLightingFromRaw("748 03 7F 22 31 >"))
        assertNull(com.example.data.telemetry.parseBcmLightingFromRaw("NO DATA"))

        // 5. Settings search discovers new lighting & Canbus controls
        assertTrue(SettingsCardKey.OBD2_CONNECTION in SettingsSearchHelper.matchingCardKeys("مصدر الانوار"))
        assertTrue(SettingsCardKey.OBD2_CONNECTION in SettingsSearchHelper.matchingCardKeys("كانبس"))
    }

    @Test
    fun havalH9Obd2PrecisionFixesWork() {
        // 1. Speedometer (010D): strict "410D" parsing, ignores headers/length, 0..250 km/h, freshness fallback
        assertEquals(90, com.example.data.telemetry.parseVehicleSpeedKmhFromRaw("7E8 03 41 0D 5A >"))
        assertEquals(0, com.example.data.telemetry.parseVehicleSpeedKmhFromRaw("7E803410D00>"))
        assertEquals(100, com.example.data.telemetry.parseVehicleSpeedKmhFromRaw("7E903410D32\r\n7E803410D64\r\n>"))
        assertNull(com.example.data.telemetry.parseVehicleSpeedKmhFromRaw("7E8 03 41 0D FB >")) // 251 > 250
        assertNull(com.example.data.telemetry.parseVehicleSpeedKmhFromRaw("NO DATA"))

        val now = System.currentTimeMillis()
        val freshSnap = com.example.data.telemetry.ObdLiveSnapshot(
            status = com.example.data.telemetry.ObdConnectionStatus.CONNECTED,
            speedKmh = 84,
            lastSpeedMillis = now - 400L
        )
        val staleSnap = com.example.data.telemetry.ObdLiveSnapshot(
            status = com.example.data.telemetry.ObdConnectionStatus.CONNECTED,
            speedKmh = 84,
            lastSpeedMillis = now - 3200L
        )
        assertTrue(freshSnap.hasFreshObdSpeed)
        assertFalse(staleSnap.hasFreshObdSpeed)

        // Fresh OBD uses calibrated OBD speed; stale OBD immediately falls back to GPS (never freezes)
        assertEquals(
            84,
            com.example.data.telemetry.resolveEffectiveCockpitSpeedKmh(
                hasFreshObdSpeed = true,
                obdRawSpeedKmh = 84,
                calibrationPercent = 0f,
                calibrationOffsetKmh = 0,
                stabilizedGpsSpeedKmh = 62
            )
        )
        assertEquals(
            62,
            com.example.data.telemetry.resolveEffectiveCockpitSpeedKmh(
                hasFreshObdSpeed = false,
                obdRawSpeedKmh = 84,
                calibrationPercent = 0f,
                calibrationOffsetKmh = 0,
                stabilizedGpsSpeedKmh = 62
            )
        )

        // 2. Engine Coolant (0105): prefers 7E8 ECM over 7E9, -40..140 range, >20°C anti-spike filter
        assertEquals(
            90,
            com.example.data.telemetry.parseEngineCoolantTempCFromRaw("7E903410596\r\n7E803410582\r\n>")
        )
        assertNull(com.example.data.telemetry.parseEngineCoolantTempCFromRaw("7E8 03 41 05 B5 >")) // 181-40=141 > 140
        val coolantFilter = com.example.data.telemetry.EngineCoolantTempFilter()
        assertEquals(90, coolantFilter.accept(90))
        assertEquals(92, coolantFilter.accept(92))
        assertNull(coolantFilter.accept(132)) // Single-tick +40°C spike rejected
        assertEquals(93, coolantFilter.accept(93)) // Normal reading resumes smoothly
        assertNull(coolantFilter.accept(122)) // First sample of real large jump held pending
        assertEquals(124, coolantFilter.accept(124)) // Second consecutive matching sample accepted

        // 3. Gearbox ATF: verified 2022 Haval H9 ATSH 7E1 -> 220109 ("7E9046201096B" -> 67°C)
        assertEquals(67, com.example.data.telemetry.parseHavalH9Gearbox220109("7E9046201096B"))
        assertEquals(67, com.example.data.telemetry.parseHavalH9Gearbox220109("7E9 04 62 01 09 6B\r\n>"))
        assertEquals(67, com.example.data.telemetry.parseGearboxTempCFromRaw("7E9046201096B"))
        assertNull(com.example.data.telemetry.parseHavalH9Gearbox220109("7E9037F2231"))
        assertNull(com.example.data.telemetry.parseHavalH9Gearbox220109("7E904620109FF")) // 215 > 160
        assertNull(com.example.data.telemetry.parseHavalH9Gearbox220109("7E90462010905")) // -35 < -20

        // 4. TPMS (76C -> 7AC): TesterPresent, ISO-TP multi-frame 7AC reassembly, scalings & probes
        assertTrue(com.example.data.telemetry.isPositiveTpms76cTesterPresent("7AC 02 7E 00 >"))
        assertFalse(com.example.data.telemetry.isPositiveTpms76cTesterPresent("NO DATA"))

        val isoTpMultiFrameRaw = """
            7AC 10 0B 62 FD 01 B0 B1 AF
            7AC 21 B0 48 49 47 48 00 00
            >
        """.trimIndent()
        val reassembled = parseElmHexBytes(isoTpMultiFrameRaw)
        assertEquals(listOf(0x62, 0xFD, 0x01, 0xB0, 0xB1, 0xAF, 0xB0, 0x48, 0x49, 0x47, 0x48), reassembled)

        val payload1373 = com.example.data.telemetry.extractTpms76cPositivePayload(isoTpMultiFrameRaw, "22FD01")
        assertNotNull(payload1373)
        val detected1373 = com.example.data.telemetry.autoDetectTpms76cReading(payload1373!!)
        assertNotNull(detected1373)
        assertEquals(com.example.data.telemetry.Tpms76cScaleMode.KPA_1_373, detected1373!!.first)
        assertEquals(35, detected1373.second.flPsi)
        assertEquals(32, detected1373.second.flTempC)

        // Direct PSI, 2.0 kPa, 2.5 kPa, 2-byte BE kPa, 2-byte BE 0.1 bar & rejection of 0x00/0xFF
        val direct = com.example.data.telemetry.autoDetectTpms76cReading(listOf(35, 36, 34, 35))
        assertEquals(com.example.data.telemetry.Tpms76cScaleMode.DIRECT_PSI, direct?.first)
        assertEquals(35, direct?.second?.flPsi)

        val kpa20 = com.example.data.telemetry.autoDetectTpms76cReading(listOf(120, 121, 119, 120))
        assertEquals(com.example.data.telemetry.Tpms76cScaleMode.KPA_2_0, kpa20?.first)
        assertEquals(35, kpa20?.second?.flPsi)

        val kpa25 = com.example.data.telemetry.autoDetectTpms76cReading(listOf(96, 97, 95, 96))
        assertEquals(com.example.data.telemetry.Tpms76cScaleMode.KPA_2_5, kpa25?.first)
        assertEquals(35, kpa25?.second?.flPsi)

        val beKpa = com.example.data.telemetry.autoDetectTpms76cReading(
            listOf(0x00, 0xF0, 0x00, 0xF2, 0x00, 0xEE, 0x00, 0xF0)
        )
        assertEquals(com.example.data.telemetry.Tpms76cScaleMode.U16_BE_KPA, beKpa?.first)
        assertEquals(35, beKpa?.second?.flPsi)

        val beDeciBar = com.example.data.telemetry.autoDetectTpms76cReading(
            listOf(0x00, 0x18, 0x00, 0x18, 0x00, 0x17, 0x00, 0x18)
        )
        assertEquals(com.example.data.telemetry.Tpms76cScaleMode.U16_BE_DECI_BAR, beDeciBar?.first)
        assertEquals(35, beDeciBar?.second?.flPsi)

        assertNull(com.example.data.telemetry.autoDetectTpms76cReading(listOf(0x23, 0x00, 0x22, 0x23)))
        assertNull(com.example.data.telemetry.autoDetectTpms76cReading(listOf(0x23, 0xFF, 0x22, 0x23)))

        // Verify exact TPMS discovery probe coverage
        val p1 = com.example.data.telemetry.buildTpms76cPhase1Probes()
        assertTrue("220100" in p1 && "22012F" in p1)
        assertTrue("221000" in p1 && "22102F" in p1)
        assertTrue("22C000" in p1 && "22C02F" in p1)
        assertTrue("22D000" in p1 && "22D02F" in p1)
        assertTrue("22F000" in p1 && "22F02F" in p1)
        assertTrue("22FD00" in p1 && "22FD3F" in p1)
        assertTrue("2101" in p1 && "2120" in p1)

        val p2 = com.example.data.telemetry.buildTpms76cPhase2ExtendedProbes()
        assertTrue("220100" in p2 && "22011F" in p2)
        assertTrue("22FD00" in p2 && "22FD2F" in p2)
    }

    @Test
    fun automaticVehicleLightingBrakeAndTurnControllersWork() {
        // 1. OBD2 Throttle Position (0111): strict "4111", prefers 7E8 ECM, formula A * 100 / 255
        assertEquals(
            14, // 0x24 = 36 -> 36 * 100 / 255 = 14%
            com.example.data.telemetry.parseThrottlePositionPercentFromRaw("7E8 03 41 11 24\r\n>")
        )
        assertEquals(
            50, // 0x80 = 128 -> 128 * 100 / 255 = 50% (prefers 7E8 over 7E9)
            com.example.data.telemetry.parseThrottlePositionPercentFromRaw("7E903411110\r\n7E803411180\r\n>")
        )
        assertEquals(
            100,
            com.example.data.telemetry.parseThrottlePositionPercentFromRaw("7E8034111FF")
        )
        assertNull(com.example.data.telemetry.parseThrottlePositionPercentFromRaw("NO DATA"))
        assertNull(com.example.data.telemetry.parseThrottlePositionPercentFromRaw("7E8 03 41 0D 24"))

        // 2. Headlights & Taillights: Priority 1 (AI Box Night Mode / Canbus) -> Priority 2 (GPS Sunset / Ambient Light)
        val nightModeAuto = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = com.example.data.preferences.HeadlightSourceMode.AUTO.id,
            systemHeadlightsOn = true,
            hasObservedSystemIllTransition = false,
            canbusHeadlightsOn = null,
            obdHeadlightsOn = null,
            isObdConnected = false,
            gpsSunsetNightNow = false,
            ambientLightDarkNow = false
        )
        assertTrue(nightModeAuto.headlightsOn)

        val canbusPriority = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = com.example.data.preferences.HeadlightSourceMode.AUTO.id,
            systemHeadlightsOn = false,
            hasObservedSystemIllTransition = true,
            canbusHeadlightsOn = true,
            obdHeadlightsOn = null,
            isObdConnected = false,
            gpsSunsetNightNow = false,
            ambientLightDarkNow = false
        )
        assertTrue(canbusPriority.headlightsOn)

        val ambientFallback = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = com.example.data.preferences.HeadlightSourceMode.AUTO.id,
            systemHeadlightsOn = false,
            hasObservedSystemIllTransition = false,
            canbusHeadlightsOn = null,
            obdHeadlightsOn = null,
            isObdConnected = false,
            gpsSunsetNightNow = false,
            ambientLightDarkNow = true
        )
        assertTrue(ambientFallback.headlightsOn)

        val gpsSunsetFallback = com.example.data.telemetry.resolveEffectiveHeadlights(
            lightSourceMode = com.example.data.preferences.HeadlightSourceMode.AUTO.id,
            systemHeadlightsOn = false,
            hasObservedSystemIllTransition = false,
            canbusHeadlightsOn = null,
            obdHeadlightsOn = null,
            isObdConnected = false,
            gpsSunsetNightNow = true,
            ambientLightDarkNow = false
        )
        assertTrue(gpsSunsetFallback.headlightsOn)

        // 3. Brake / Stop Lights — Priority 1: OBD2 Speed + Throttle (0111)
        val brakeCtrl = com.example.data.telemetry.AutoBrakeLightController()
        // (a) Stopped (0 km/h) with engine running (rpm > 300) and throttle released (< 18%) -> ON
        assertTrue(brakeCtrl.onObdSample(obdSpeedKmh = 0, rpm = 750, throttlePercent = 12, nowMillis = 1_000L).isBraking)
        // Pressing throttle (>= 18%) -> OFF immediately
        assertFalse(brakeCtrl.onObdSample(obdSpeedKmh = 0, rpm = 1_200, throttlePercent = 22, nowMillis = 1_250L).isBraking)
        // Engine OFF (rpm <= 300) at 0 km/h -> OFF
        assertFalse(brakeCtrl.onObdSample(obdSpeedKmh = 0, rpm = 0, throttlePercent = 10, nowMillis = 2_000L).isBraking)

        // (b) Speed drops >= 4 km/h within ~0.8s while throttle released (< 18%) -> ON
        brakeCtrl.reset()
        assertFalse(brakeCtrl.onObdSample(obdSpeedKmh = 60, rpm = 1_800, throttlePercent = 14, nowMillis = 10_000L).isBraking)
        val obdDecel = brakeCtrl.onObdSample(obdSpeedKmh = 55, rpm = 1_650, throttlePercent = 12, nowMillis = 10_500L)
        assertTrue(obdDecel.isBraking)
        assertTrue(obdDecel.intensity >= 0.45f)
        // Speed accelerates (+2 km/h) -> OFF immediately
        assertFalse(brakeCtrl.onObdSample(obdSpeedKmh = 57, rpm = 1_900, throttlePercent = 15, nowMillis = 10_750L).isBraking)

        // Speed drop while throttle pressed (>= 18%) -> OFF
        brakeCtrl.reset()
        assertFalse(brakeCtrl.onObdSample(obdSpeedKmh = 60, rpm = 2_000, throttlePercent = 25, nowMillis = 20_000L).isBraking)
        assertFalse(brakeCtrl.onObdSample(obdSpeedKmh = 54, rpm = 1_900, throttlePercent = 26, nowMillis = 20_500L).isBraking)

        // 3b. Brake / Stop Lights — Priority 2: GPS Fallback (decel >= 5 km/h + 1.2s debounce, full stop after moving)
        brakeCtrl.reset()
        assertFalse(brakeCtrl.onGpsSample(gpsSpeedKmh = 50, nowMillis = 30_000L).isBraking)
        assertTrue(brakeCtrl.onGpsSample(gpsSpeedKmh = 44, nowMillis = 30_700L).isBraking)
        // Holds within 1.2s debounce even when speed steadies
        assertTrue(brakeCtrl.onGpsSample(gpsSpeedKmh = 44, nowMillis = 31_400L).isBraking)
        // Releases cleanly after 1.2s debounce expires
        assertFalse(brakeCtrl.onGpsSample(gpsSpeedKmh = 44, nowMillis = 32_100L).isBraking)
        // Full stop (0 km/h) after moving -> ON
        assertTrue(brakeCtrl.onGpsSample(gpsSpeedKmh = 0, nowMillis = 33_000L).isBraking)
        // Acceleration (+2 km/h) -> OFF immediately
        assertFalse(brakeCtrl.onGpsSample(gpsSpeedKmh = 3, nowMillis = 33_500L).isBraking)

        // 4. Turn Signals — Priority 1 (Canbus) -> Priority 2 (OBD2/GPS Speed >= 6 km/h + >= 12° delta, cancels < 4° for 1.5s)
        val turnCtrl = com.example.data.telemetry.AutoTurnSignalController()
        // Below 6 km/h -> stays NONE even if heading rotates
        assertEquals(TurnSignalState.NONE, turnCtrl.onHeadingSample(headingDeg = 0f, speedKmh = 3, nowMillis = 1_000L))
        assertEquals(TurnSignalState.NONE, turnCtrl.onHeadingSample(headingDeg = 20f, speedKmh = 3, nowMillis = 1_500L))

        // Sustained >= 12° right turn across 360° wrap-around at >= 6 km/h -> RIGHT
        turnCtrl.reset()
        assertEquals(TurnSignalState.NONE, turnCtrl.onHeadingSample(headingDeg = 352f, speedKmh = 25, nowMillis = 10_000L))
        assertEquals(TurnSignalState.NONE, turnCtrl.onHeadingSample(headingDeg = 358f, speedKmh = 25, nowMillis = 10_400L))
        assertEquals(TurnSignalState.RIGHT, turnCtrl.onHeadingSample(headingDeg = 6f, speedKmh = 25, nowMillis = 10_800L))
        // Stays ON while heading stable for < 1.5s
        assertEquals(TurnSignalState.RIGHT, turnCtrl.onHeadingSample(headingDeg = 7f, speedKmh = 25, nowMillis = 11_800L))
        // Cancels cleanly once heading stays within < 4° for >= 1.5s
        assertEquals(TurnSignalState.NONE, turnCtrl.onHeadingSample(headingDeg = 8f, speedKmh = 25, nowMillis = 12_400L))

        // Sustained >= 12° left turn -> LEFT
        assertEquals(TurnSignalState.NONE, turnCtrl.onHeadingSample(headingDeg = 2f, speedKmh = 18, nowMillis = 13_000L))
        assertEquals(TurnSignalState.LEFT, turnCtrl.onHeadingSample(headingDeg = 354f, speedKmh = 18, nowMillis = 13_500L))
        // Stability timer tick cancels after 1.5s
        assertEquals(TurnSignalState.NONE, turnCtrl.tickStabilityCheck(nowMillis = 15_100L))

        // Canbus turn signal overrides auto-turn in resolveEffectiveTurnSignal
        val canbusTurn = com.example.data.telemetry.resolveEffectiveTurnSignal(
            isManualHazardOn = false,
            canbusListenerEnabled = true,
            canbusTurnSignal = TurnSignalState.LEFT,
            hasReceivedCanbusSignal = true,
            canbusSourceLabelAr = "كانبس الشاشة",
            obdTurnSignalSyncEnabled = false,
            isObdConnected = true,
            obdTurnSignal = null,
            gpsTurnSignal = TurnSignalState.RIGHT,
            autoTurnSourceLabelAr = "OBD2 → GPS"
        )
        assertEquals(TurnSignalState.LEFT, canbusTurn.turnSignal)

        val autoTurnObdLabel = com.example.data.telemetry.resolveEffectiveTurnSignal(
            isManualHazardOn = false,
            canbusListenerEnabled = true,
            canbusTurnSignal = TurnSignalState.NONE,
            hasReceivedCanbusSignal = false,
            canbusSourceLabelAr = "كانبس الشاشة",
            obdTurnSignalSyncEnabled = false,
            isObdConnected = true,
            obdTurnSignal = null,
            gpsTurnSignal = TurnSignalState.RIGHT,
            autoTurnSourceLabelAr = "OBD2 → GPS"
        )
        assertEquals(TurnSignalState.RIGHT, autoTurnObdLabel.turnSignal)
        assertEquals("OBD2 → GPS", autoTurnObdLabel.activeSourceAr)
    }

    @OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)
    @Test
    fun unifiedPuckVoiceEngineAndFastAdvisorWork() {
        // 1. Default voice is "Puck", 24kHz PCM, advisor_tts_cache (50-file + 30MB LRU), 8s timeout + 1 retry
        assertEquals("Puck", com.example.data.audio.UnifiedPuckVoiceEngine.LOCKED_VOICE_NAME)
        assertEquals(24_000, com.example.data.audio.UnifiedPuckVoiceEngine.DEFAULT_SAMPLE_RATE_HZ)
        assertEquals("advisor_tts_cache", com.example.data.audio.UnifiedPuckVoiceEngine.PUCK_TTS_CACHE_DIR_NAME)
        assertEquals(50, com.example.data.audio.UnifiedPuckVoiceEngine.PUCK_TTS_CACHE_MAX_FILES)
        assertEquals(30L * 1024L * 1024L, com.example.data.audio.UnifiedPuckVoiceEngine.PUCK_TTS_CACHE_MAX_BYTES)
        assertEquals(8_000L, com.example.data.audio.UnifiedPuckVoiceEngine.TTS_REQUEST_TIMEOUT_MS)
        assertEquals(2, com.example.data.audio.UnifiedPuckVoiceEngine.TTS_MAX_ATTEMPTS)

        // 2. Fast Smart Advisor models & Gemini 3.8 TTS models (flash-lite-tts primary -> flash-tts fallback)
        assertEquals("gemini-3.5-flash-lite", com.example.data.ai.FAST_PRIMARY_MODEL_NAME)
        assertEquals("gemini-3.8-flash", com.example.data.ai.FLASH_FALLBACK_MODEL_NAME)
        assertEquals("gemini-3.8-flash-lite-tts", com.example.data.audio.UnifiedPuckVoiceEngine.GEMINI_TTS_MODEL_NAME)
        assertEquals("gemini-3.8-flash-tts", com.example.data.audio.UnifiedPuckVoiceEngine.GEMINI_TTS_FALLBACK_MODEL_NAME)
        assertTrue(com.example.data.preferences.CockpitSettings().smartAdvisorVoiceReplyEnabled)
        assertEquals("Puck", com.example.data.preferences.CockpitSettings().smartAdvisorVoiceName)

        // 2b. Clean standard Gemini TTS request: ONLY pure advisor reply text in part.text (NO speechMetadata, NO instructions)
        val sampleReply = "أبشر يا أبو سطام، الجو رايق وما فيه أمطار بإذن الله."
        assertEquals(sampleReply, com.example.data.audio.UnifiedPuckVoiceEngine.buildPuckTtsPrompt(sampleReply))
        val requestContent = com.example.data.audio.UnifiedPuckVoiceEngine.buildTtsRequestContent(sampleReply)
        val purePart = requestContent.parts.single() as com.google.firebase.ai.type.TextPart
        assertEquals(sampleReply, purePart.text)
        assertFalse(purePart.text.contains("اقرأ النص"))
        assertNull(purePart.speechMetadata)

        // 2c. Selectable voices (Puck, Orus, Charon, Fenrir) & Najdi Saudi system instruction
        assertEquals(
            listOf("Puck", "Orus", "Charon", "Fenrir"),
            com.example.data.audio.UnifiedPuckVoiceEngine.SUPPORTED_VOICES.map { it.voiceName }
        )
        assertEquals(com.example.data.audio.AdvisorVoiceOption.ORUS, com.example.data.audio.AdvisorVoiceOption.fromName("orus"))
        assertEquals(com.example.data.audio.AdvisorVoiceOption.CHARON, com.example.data.audio.AdvisorVoiceOption.fromName("CHARON"))
        assertEquals(com.example.data.audio.AdvisorVoiceOption.FENRIR, com.example.data.audio.AdvisorVoiceOption.fromName("fenrir"))
        assertEquals(com.example.data.audio.AdvisorVoiceOption.PUCK, com.example.data.audio.AdvisorVoiceOption.fromName("unknown"))
        assertTrue(com.example.data.ai.SAUDI_NAJDI_CHAT_SYSTEM_INSTRUCTION.contains("أبو سطام"))
        assertTrue(com.example.data.ai.SAUDI_NAJDI_CHAT_SYSTEM_INSTRUCTION.contains("دربك خضر"))
        assertTrue(com.example.data.ai.SAUDI_NAJDI_CHAT_SYSTEM_INSTRUCTION.contains("بيبقى"))

        // 3. Markdown symbols (*, #, _, `) and emojis are completely stripped before TTS & cache hashing
        val dirty = "🚗 **انتبه** #حرارة_القير! 🌡️ https://example.com/a — خفف السرعة `فوراً` ✅"
        val clean = com.example.data.audio.UnifiedPuckVoiceEngine.sanitizeArabicForSpeech(dirty)
        assertFalse(clean.contains("*"))
        assertFalse(clean.contains("#"))
        assertFalse(clean.contains("_"))
        assertFalse(clean.contains("`"))
        assertFalse(clean.contains("🚗"))
        assertFalse(clean.contains("🌡"))
        assertFalse(clean.contains("✅"))
        assertFalse(clean.contains("https://"))
        assertTrue(clean.contains("انتبه"))
        assertTrue(clean.contains("خفف السرعة"))

        // Normalized cache key matches identical text even with extra markdown/whitespace, and separates voices
        val key1 = com.example.data.audio.UnifiedPuckVoiceEngine.computeTextCacheKey("انتبه، كاميرا سرعة 100", "Puck")
        val key2 = com.example.data.audio.UnifiedPuckVoiceEngine.computeTextCacheKey("  **انتبه**،   كاميرا سرعة 100 🚗 ", "Puck")
        val keyOrus = com.example.data.audio.UnifiedPuckVoiceEngine.computeTextCacheKey("انتبه، كاميرا سرعة 100", "Orus")
        assertEquals(key1, key2)
        assertTrue(key1 != keyOrus)

        // 4. WAV wrapping & preparePlayableAudioBytes handle raw PCM (audio/L16 and headerless audio/wav) cleanly for MediaPlayer
        val samplePcm = ByteArray(128) { (it * 3).toByte() }
        val (wrappedL16, extL16) = com.example.data.audio.UnifiedPuckVoiceEngine.preparePlayableAudioBytes(
            samplePcm,
            "audio/L16;codec=pcm;rate=24000"
        )
        assertEquals("wav", extL16)
        assertEquals(44 + samplePcm.size, wrappedL16.size)
        val extracted = com.example.data.audio.UnifiedPuckVoiceEngine.extractPcm16FromWav(wrappedL16)
        assertNotNull(extracted)
        assertEquals(24_000, extracted!!.second)
        assertTrue(samplePcm.contentEquals(extracted.first))

        // Headerless PCM tagged as audio/wav MUST still get a 44-byte RIFF/WAVE header so MediaPlayer succeeds
        val (wrappedHeaderlessWav, extHeaderless) = com.example.data.audio.UnifiedPuckVoiceEngine.preparePlayableAudioBytes(
            samplePcm,
            "audio/wav"
        )
        assertEquals("wav", extHeaderless)
        assertEquals(44 + samplePcm.size, wrappedHeaderlessWav.size)
        assertEquals("RIFF", String(wrappedHeaderlessWav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wrappedHeaderlessWav, 8, 4, Charsets.US_ASCII))

        // Valid RIFF/WAVE payload passes through untouched without double-wrapping
        val (passThroughWav, extPassThrough) = com.example.data.audio.UnifiedPuckVoiceEngine.preparePlayableAudioBytes(
            wrappedL16,
            "audio/wav"
        )
        assertEquals("wav", extPassThrough)
        assertEquals(wrappedL16.size, passThroughWav.size)
        assertTrue(wrappedL16.contentEquals(passThroughWav))

        // 5. Priority ordering protects urgent safety & critical danger alerts over tips/advisor
        assertTrue(
            com.example.data.audio.PuckSpeechPriority.CRITICAL_DANGER.level >
                com.example.data.audio.PuckSpeechPriority.SAFETY_ALERT.level
        )
        assertTrue(
            com.example.data.audio.PuckSpeechPriority.SAFETY_ALERT.level >
                com.example.data.audio.PuckSpeechPriority.ADVISOR.level
        )
        assertTrue(
            com.example.data.audio.PuckSpeechPriority.ADVISOR.level >
                com.example.data.audio.PuckSpeechPriority.TOUR_OR_TIP.level
        )
    }

    @Test
    fun geminiMultiKeyTtsRotationCooldownAndCacheWork() = kotlinx.coroutines.runBlocking {
        // 1. 4 keys (both AQ. and AIza prefixes accepted without restriction) -> 8 ordered routes (lite then flash per key)
        val routes = com.example.data.audio.GeminiMultiKeyTtsEngine.buildOrderedRoutes(
            listOf("AQ.demoKeySlotOne", "AIzaDemoKeySlotTwo", "AQ.demoKeySlotThree", "custom-key-4")
        )
        assertEquals(8, routes.size)
        assertEquals(
            listOf(
                "k1|gemini-3.8-flash-lite-tts",
                "k1|gemini-3.8-flash-tts",
                "k2|gemini-3.8-flash-lite-tts",
                "k2|gemini-3.8-flash-tts",
                "k3|gemini-3.8-flash-lite-tts",
                "k3|gemini-3.8-flash-tts",
                "k4|gemini-3.8-flash-lite-tts",
                "k4|gemini-3.8-flash-tts"
            ),
            routes.map { it.routeId }
        )

        // 1b. HTTP request sends key strictly via x-goog-api-key header (no ?key= query param, no Authorization Bearer)
        val httpReq = com.example.data.audio.GeminiMultiKeyTtsEngine.buildRestHttpRequest(
            modelName = "gemini-3.8-flash-lite-tts",
            apiKey = "AQ.demoKeySlotOne",
            jsonBody = "{}"
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash-lite-tts:generateContent",
            httpReq.url.toString()
        )
        assertNull(httpReq.url.queryParameter("key"))
        assertEquals("AQ.demoKeySlotOne", httpReq.header("x-goog-api-key"))
        assertNull(httpReq.header("Authorization"))

        // 2. Clean v1beta REST JSON payload (NO speech_metadata, NO languageCode, pure text only)
        val restJson = com.example.data.audio.GeminiMultiKeyTtsEngine.buildRestTtsRequestJson(
            pureArabicText = "أبشر يا أبو سطام، الصوت شغّال معك زي العسل",
            voiceName = "Fenrir"
        )
        assertTrue(restJson.contains("أبشر يا أبو سطام، الصوت شغّال معك زي العسل"))
        assertTrue(restJson.contains("\"AUDIO\""))
        assertTrue(restJson.contains("\"Fenrir\""))
        assertFalse(restJson.contains("speech_metadata"))
        assertFalse(restJson.contains("languageCode"))

        // 3. Zero keys -> NoUserKeysConfigured (friends build falls back to Firebase AI Logic)
        val emptyEngine = com.example.data.audio.GeminiMultiKeyTtsEngine(prefs = null)
        assertEquals(
            com.example.data.audio.MultiKeySynthesisResult.NoUserKeysConfigured,
            emptyEngine.synthesize("أبشر يا أبو سطام", "Puck")
        )

        // 4. Silent rotation on 429 / RESOURCE_EXHAUSTED + 15-minute cooldown + PCM->WAV wrapping
        var fakeClockMs = 1_000_000L
        val attemptedCalls = mutableListOf<String>()
        val rawPcmSample = ByteArray(160) { (it * 5).toByte() }
        val pcmBase64 = java.util.Base64.getEncoder().encodeToString(rawPcmSample)
        val okJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "inlineData": {
                          "mimeType": "audio/L16;codec=pcm;rate=24000",
                          "data": "$pcmBase64"
                        }
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        var failAllQuota = false
        val rotationEngine = com.example.data.audio.GeminiMultiKeyTtsEngine(
            prefs = null,
            nowMsProvider = { fakeClockMs },
            httpExecutor = { model, key, _ ->
                attemptedCalls.add("$key|$model")
                when {
                    failAllQuota -> com.example.data.audio.GeminiRestHttpResponse(
                        httpCode = 429,
                        body = """{"error":{"status":"RESOURCE_EXHAUSTED","message":"QuotaExceeded"}}"""
                    )
                    key == "k1-demo" && model == "gemini-3.8-flash-lite-tts" ->
                        com.example.data.audio.GeminiRestHttpResponse(429, """{"error":{"status":"RESOURCE_EXHAUSTED"}}""")
                    key == "k1-demo" && model == "gemini-3.8-flash-tts" ->
                        com.example.data.audio.GeminiRestHttpResponse(429, """{"error":{"message":"QuotaExceeded"}}""")
                    else ->
                        com.example.data.audio.GeminiRestHttpResponse(200, okJson)
                }
            }
        )
        rotationEngine.saveAllKeySlots(listOf("k1-demo", "k2-demo", "", ""))

        // First call: k1-lite (429) -> k1-flash (429) -> silently succeeds on k2-lite!
        val firstResult = rotationEngine.synthesize("أبشر يا أبو سطام", "Puck")
        assertTrue(firstResult is com.example.data.audio.MultiKeySynthesisResult.Success)
        val success1 = firstResult as com.example.data.audio.MultiKeySynthesisResult.Success
        assertEquals(2, success1.keySlotNumber)
        assertEquals("gemini-3.8-flash-lite-tts", success1.modelName)
        assertEquals("wav", success1.extension)
        assertEquals(44 + rawPcmSample.size, success1.playableBytes.size)
        assertEquals("RIFF", String(success1.playableBytes, 0, 4, Charsets.US_ASCII))
        assertEquals(
            listOf(
                "k1-demo|gemini-3.8-flash-lite-tts",
                "k1-demo|gemini-3.8-flash-tts",
                "k2-demo|gemini-3.8-flash-lite-tts"
            ),
            attemptedCalls
        )
        assertEquals(2, rotationEngine.status.value.enabledKeyCount)
        assertEquals(2, rotationEngine.status.value.activeKeyIndex)
        assertEquals(2, rotationEngine.status.value.coolingDownRouteCount)

        // Second call within 15 minutes skips both cooled-down k1 routes and hits k2-lite directly!
        attemptedCalls.clear()
        fakeClockMs += 5L * 60L * 1000L
        val secondResult = rotationEngine.synthesize("دربك خضر", "Orus")
        assertTrue(secondResult is com.example.data.audio.MultiKeySynthesisResult.Success)
        assertEquals(listOf("k2-demo|gemini-3.8-flash-lite-tts"), attemptedCalls)

        // After 15 minutes cooldown expires, all routes are eligible again; if all return 429 -> friendly Arabic message
        failAllQuota = true
        fakeClockMs += com.example.data.audio.GeminiMultiKeyTtsEngine.COOLDOWN_MS + 1_000L
        val exhaustedResult = rotationEngine.synthesize("تقرير السيارة", "Puck")
        assertTrue(exhaustedResult is com.example.data.audio.MultiKeySynthesisResult.AllQuotaExhausted)
        assertEquals(
            "انتهت الحصة المجانية للمفاتيح المضافة — تتجدد تلقائياً خلال ساعات",
            (exhaustedResult as com.example.data.audio.MultiKeySynthesisResult.AllQuotaExhausted).messageAr
        )

        // 5. 50-file LRU disk cache cap evicts oldest files while keeping the newest 50
        val tempDir = java.nio.file.Files.createTempDirectory("advisor_tts_lru_test").toFile()
        try {
            for (i in 1..55) {
                val f = java.io.File(tempDir, "clip_%02d.wav".format(i))
                f.writeBytes(ByteArray(128) { i.toByte() })
                f.setLastModified(1_000_000L + (i * 1_000L))
            }
            com.example.data.audio.UnifiedPuckVoiceEngine.enforceCacheLruLimit(
                dir = tempDir,
                maxBytes = 30L * 1024L * 1024L,
                maxFiles = 50
            )
            val remainingNames = tempDir.listFiles()?.map { it.name }?.sorted().orEmpty()
            assertEquals(50, remainingNames.size)
            assertFalse("clip_01.wav" in remainingNames)
            assertFalse("clip_05.wav" in remainingNames)
            assertTrue("clip_06.wav" in remainingNames)
            assertTrue("clip_55.wav" in remainingNames)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun obd2StabilityHandshakeAth1ParsersAndBackoffWork() {
        // 1. Verified 0100 handshake detection (ATSP6 / ATSP0)
        assertTrue(com.example.data.telemetry.isPositive0100Handshake("7E8 06 41 00 BE 3F A8 13\r>"))
        assertTrue(com.example.data.telemetry.isPositive0100Handshake("7E8064100BE3FA813>"))
        assertFalse(com.example.data.telemetry.isPositive0100Handshake("SEARCHING...\rNO DATA\r>"))
        assertFalse(com.example.data.telemetry.isPositive0100Handshake("UNABLE TO CONNECT\r>"))
        assertFalse(com.example.data.telemetry.isPositive0100Handshake(null))

        // 2. ATH1-safe RPM (010C) prefers ECM 7E8 over secondary ECU 7E9
        assertEquals(
            750,
            com.example.data.telemetry.parseEngineRpmFromRaw("7E9 04 41 0C 00 00\r7E8 04 41 0C 0B B8\r>")
        )
        assertEquals(
            2000,
            com.example.data.telemetry.parseEngineRpmFromRaw("7E804410C1F40>")
        )
        assertNull(com.example.data.telemetry.parseEngineRpmFromRaw("NO DATA\r>"))

        // 3. ATH1-safe Fuel Level (012F)
        assertEquals(
            50,
            com.example.data.telemetry.parseFuelLevelPercentFromRaw("7E8 03 41 2F 80\r>")
        )
        assertNull(com.example.data.telemetry.parseFuelLevelPercentFromRaw("NO DATA"))

        // 4. ATH1-safe Speed (010D), Coolant (0105), and Haval H9 Gearbox (220109)
        assertEquals(80, com.example.data.telemetry.parseVehicleSpeedKmhFromRaw("7E803410D50>"))
        assertEquals(90, com.example.data.telemetry.parseEngineCoolantTempCFromRaw("7E803410582>"))
        assertEquals(72, com.example.data.telemetry.parseHavalH9Gearbox220109("7E90462010970>"))

        // 5. Clean reconnect backoff: 3s, 6s, 10s (no rapid connect/disconnect spam)
        assertEquals(3_000L, com.example.data.telemetry.computeObdReconnectBackoffMs(1))
        assertEquals(6_000L, com.example.data.telemetry.computeObdReconnectBackoffMs(2))
        assertEquals(10_000L, com.example.data.telemetry.computeObdReconnectBackoffMs(3))
        assertEquals(10_000L, com.example.data.telemetry.computeObdReconnectBackoffMs(7))
    }

    @Test
    fun universalObd2AdapterRoutingVin0902AndMultiBrandGearboxWork() {
        // 1. Classic SPP adapters route to Classic SPP primary
        assertEquals(ObdAdapterType.ELM327_V15, detectObdAdapterProfile("KONNWEI"))
        assertEquals(ObdAdapterType.ELM327_V15, detectObdAdapterProfile("OBDII"))
        assertEquals(ObdAdapterType.ELM327_V15, detectObdAdapterProfile("ELM327 v1.5"))
        assertEquals(ObdAdapterType.VLINKER_OBDLINK, detectObdAdapterProfile("OBDLink LX"))
        assertEquals(ObdAdapterType.ELM327_V15, detectObdAdapterProfile("V-LINK"))
        assertEquals(ObdAdapterType.ELM327_V15, detectObdAdapterProfile("CHX"))
        assertTrue(isLikelyObdDeviceName("CHX"))
        assertTrue(isLikelyObdDeviceName("V-LINK"))
        assertTrue(isLikelyObdDeviceName("IOS-VLINK"))

        // 2. BLE 4.0/5.0 adapters route to BLE GATT primary
        assertEquals(ObdAdapterType.BLE_GATT, detectObdAdapterProfile("VEEPEAK"))
        assertEquals(ObdAdapterType.BLE_GATT, detectObdAdapterProfile("OBD BLE 5.0"))
        assertEquals(ObdAdapterType.BLE_GATT, detectObdAdapterProfile("IOS-VLINK"))
        assertEquals(ObdAdapterType.BLE_GATT, detectObdAdapterProfile("Carista"))
        assertEquals(ObdAdapterType.BLE_GATT, detectObdAdapterProfile("VGATE iCar Pro BLE"))

        // 3. Wi-Fi adapters route to WIFI_TCP
        assertEquals(ObdAdapterType.WIFI_TCP, detectObdAdapterProfile("OBD2", "192.168.0.10"))

        // 4. Cached last-working (address, resolvedTransportType) wins immediately in AUTO_SMART
        assertEquals(
            ObdAdapterType.ELM327_V15,
            com.example.data.telemetry.resolveSmartAdapterRoute(
                deviceName = "VGATE iCar Pro",
                address = "AA:BB:CC:11:22:33",
                requestedType = ObdAdapterType.AUTO_SMART,
                cachedAddress = "AA:BB:CC:11:22:33",
                cachedTransportType = ObdAdapterType.ELM327_V15
            )
        )
        assertEquals(
            ObdAdapterType.BLE_GATT,
            com.example.data.telemetry.resolveSmartAdapterRoute(
                deviceName = "VEEPEAK",
                address = "DD:EE:FF:44:55:66",
                requestedType = ObdAdapterType.AUTO_SMART,
                cachedAddress = "AA:BB:CC:11:22:33",
                cachedTransportType = ObdAdapterType.ELM327_V15
            )
        )

        // 5. VIN (0902) decoding: 11-bit CAN (Haval LGW) & 29-bit CAN (Toyota JT)
        val havalVinRaw = "7E810144902014C4757\r7E8214646364135384E\r7E82248313233343536\r>"
        val havalVin = com.example.data.telemetry.parseVinFrom0902Raw(havalVinRaw)
        assertEquals("LGWFF6A58NH123456", havalVin)
        val havalProfile = com.example.data.telemetry.resolveGearboxBrandProfileFromVin(havalVin)
        assertEquals(com.example.data.telemetry.VehicleGearboxBrandProfile.HAVAL_GWM, havalProfile)
        assertEquals("7E1", havalProfile.txHeader)
        assertEquals(listOf("220109"), havalProfile.candidatePids)

        val toyota29BitVinRaw = "18DAF11010144902014A544D\r18DAF110215746524556354B\r18DAF1102244313233343536\r>"
        val toyotaVin = com.example.data.telemetry.parseVinFrom0902Raw(toyota29BitVinRaw)
        assertEquals("JTMWFREV5KD123456", toyotaVin)
        val toyotaProfile = com.example.data.telemetry.resolveGearboxBrandProfileFromVin(toyotaVin)
        assertEquals(com.example.data.telemetry.VehicleGearboxBrandProfile.TOYOTA_LEXUS, toyotaProfile)
        assertEquals("7E0", toyotaProfile.txHeader)
        assertEquals(listOf("2182", "221627"), toyotaProfile.candidatePids)

        // 6. All WMI brand mappings
        assertEquals(
            com.example.data.telemetry.VehicleGearboxBrandProfile.HAVAL_GWM,
            com.example.data.telemetry.resolveGearboxBrandProfileFromVin("LGX12345678901234")
        )
        assertEquals(
            com.example.data.telemetry.VehicleGearboxBrandProfile.TOYOTA_LEXUS,
            com.example.data.telemetry.resolveGearboxBrandProfileFromVin("4T1BF1FK1GU123456")
        )
        assertEquals(
            com.example.data.telemetry.VehicleGearboxBrandProfile.NISSAN_INFINITI,
            com.example.data.telemetry.resolveGearboxBrandProfileFromVin("JN1TANT31Z0123456")
        )
        assertEquals(
            com.example.data.telemetry.VehicleGearboxBrandProfile.HYUNDAI_KIA,
            com.example.data.telemetry.resolveGearboxBrandProfileFromVin("KMHD84LF9HU123456")
        )
        assertEquals(
            com.example.data.telemetry.VehicleGearboxBrandProfile.HYUNDAI_KIA,
            com.example.data.telemetry.resolveGearboxBrandProfileFromVin("KNAFX4A60F5123456")
        )
        assertEquals(
            com.example.data.telemetry.VehicleGearboxBrandProfile.FORD_GM_GENERIC,
            com.example.data.telemetry.resolveGearboxBrandProfileFromVin("1FA6P8CF5H5123456")
        )
        assertEquals(
            com.example.data.telemetry.VehicleGearboxBrandProfile.FORD_GM_GENERIC,
            com.example.data.telemetry.resolveGearboxBrandProfileFromVin(null)
        )

        // 7. Multi-brand gearbox temperature decoding & negative-response rejection
        assertEquals(
            67,
            com.example.data.telemetry.parseGearboxTempForProfile(
                "7E9046201096B>",
                "220109",
                com.example.data.telemetry.VehicleGearboxBrandProfile.HAVAL_GWM
            )
        )
        assertEquals(
            70,
            com.example.data.telemetry.parseGearboxTempForProfile(
                "7E8046182044C>",
                "2182",
                com.example.data.telemetry.VehicleGearboxBrandProfile.TOYOTA_LEXUS
            )
        )
        assertEquals(
            75,
            com.example.data.telemetry.parseGearboxTempForProfile(
                "7E90462111973>",
                "221119",
                com.example.data.telemetry.VehicleGearboxBrandProfile.NISSAN_INFINITI
            )
        )
        assertEquals(
            65,
            com.example.data.telemetry.parseGearboxTempForProfile(
                "7E903610269>",
                "2102",
                com.example.data.telemetry.VehicleGearboxBrandProfile.HYUNDAI_KIA
            )
        )
        assertEquals(
            80,
            com.example.data.telemetry.parseGearboxTempForProfile(
                "7E905621E1C04B0>",
                "221E1C",
                com.example.data.telemetry.VehicleGearboxBrandProfile.FORD_GM_GENERIC
            )
        )
        assertNull(
            com.example.data.telemetry.parseGearboxTempForProfile(
                "7E9037F2231>",
                "221E1C",
                com.example.data.telemetry.VehicleGearboxBrandProfile.FORD_GM_GENERIC
            )
        )
    }

    @Test
    fun universalManualTpmsDiscoveryAndFormulaMatcherWork() {
        // 1. BoundTpmsProfile serialization & deserialization (including rxHeader + legacy 6-field fallback)
        val profile = com.example.data.telemetry.BoundTpmsProfile(
            txHeader = "76C",
            pid = "220101",
            scaleFormulaId = com.example.data.telemetry.TpmsScaleFormula.KPA_X1_373.id,
            payloadStartOffset = 2,
            strideBytes = 4,
            requiresSession1003 = true,
            vinKey = "LGWFF6A58NH123456",
            rxHeader = "7AC"
        )
        val rawSerialized = com.example.data.telemetry.serializeBoundTpmsProfile(profile)
        assertTrue(rawSerialized.endsWith("|7AC"))
        val restored = com.example.data.telemetry.deserializeBoundTpmsProfile(rawSerialized, "LGWFF6A58NH123456")
        assertNotNull(restored)
        assertEquals("76C", restored!!.txHeader)
        assertEquals("7AC", restored.rxHeader)
        assertEquals("220101", restored.pid)
        assertEquals(com.example.data.telemetry.TpmsScaleFormula.KPA_X1_373, restored.formula)
        assertEquals(2, restored.payloadStartOffset)
        assertEquals(4, restored.strideBytes)
        assertTrue(restored.requiresSession1003)
        val legacyRestored = com.example.data.telemetry.deserializeBoundTpmsProfile(
            "76C|220101|KPA_X1_373|2|4|1",
            "LGWFF6A58NH123456"
        )
        assertNotNull(legacyRestored)
        assertEquals("7AC", legacyRestored!!.rxHeader)
        assertNull(com.example.data.telemetry.deserializeBoundTpmsProfile("bad|data", "default"))

        // Compact & spaced 3E00 TesterPresent replies (live Car Scanner log: 7AC027E00)
        assertTrue(com.example.data.telemetry.isPositiveTpms76cTesterPresent("7AC027E00"))
        assertTrue(com.example.data.telemetry.isPositiveTpms76cTesterPresent("7AC 02 7E 00"))
        assertFalse(com.example.data.telemetry.isPositiveTpms76cTesterPresent("NO DATA"))

        // 2. Multi-brand ping-first explicit (TX, RX) pair ordering
        val havalPairs = com.example.data.telemetry.buildOrderedTpmsEcuPairs(
            com.example.data.telemetry.VehicleGearboxBrandProfile.HAVAL_GWM
        )
        assertEquals(com.example.data.telemetry.TpmsEcuPair("76C", "7AC"), havalPairs.first())
        assertEquals(7, havalPairs.size)
        assertTrue(havalPairs.contains(com.example.data.telemetry.TpmsEcuPair("740", "748")))
        assertTrue(havalPairs.contains(com.example.data.telemetry.TpmsEcuPair("760", "768")))

        val hyundaiPairs = com.example.data.telemetry.buildOrderedTpmsEcuPairs(
            com.example.data.telemetry.VehicleGearboxBrandProfile.HYUNDAI_KIA
        )
        assertEquals(com.example.data.telemetry.TpmsEcuPair("7A0", "7A8"), hyundaiPairs.first())

        val fordPairs = com.example.data.telemetry.buildOrderedTpmsEcuPairs(
            com.example.data.telemetry.VehicleGearboxBrandProfile.FORD_GM_GENERIC,
            vin = "1FM5K8D89HGA12345"
        )
        assertEquals(com.example.data.telemetry.TpmsEcuPair("726", "72E"), fordPairs.first())

        val nissanPairs = com.example.data.telemetry.buildOrderedTpmsEcuPairs(
            com.example.data.telemetry.VehicleGearboxBrandProfile.NISSAN_INFINITI
        )
        assertEquals(com.example.data.telemetry.TpmsEcuPair("745", "765"), nissanPairs.first())

        val toyotaPairs = com.example.data.telemetry.buildOrderedTpmsEcuPairs(
            com.example.data.telemetry.VehicleGearboxBrandProfile.TOYOTA_LEXUS
        )
        assertEquals(com.example.data.telemetry.TpmsEcuPair("750", "758"), toyotaPairs.first())

        // 3. Focused UDS probe counts (240 default + 80 extended)
        val defaultProbes = com.example.data.telemetry.buildUniversalTpmsDefaultProbes()
        assertEquals(240, defaultProbes.size)
        assertEquals("220100", defaultProbes.first())
        assertTrue(defaultProbes.contains("22FD2F"))
        assertTrue(defaultProbes.contains("22F01F"))

        val extendedProbes = com.example.data.telemetry.buildUniversalTpmsExtendedProbes()
        assertEquals(80, extendedProbes.size)
        assertEquals("220100", extendedProbes.first())
        assertEquals("22FD2F", extendedProbes.last())

        // 4. Upgraded ISO-TP multi-frame reassembly across 3-hex RX headers (7AC, 7A8, 72E, 58A)
        // 19-byte multi-frame from 7AC: 62 01 01 + 16 payload bytes (4 wheels x 4B stride: [KPA_X1_373, temp, 00, 00])
        // 171 * 1.373 * 0.1450377 = 34.05 PSI -> 34 PSI (0xAB = 171, 0xA6 = 166 -> 33 PSI, 0xB0 = 176 -> 35 PSI)
        val havalMultiFrame = """
            7AC 10 13 62 01 01 AB 48 00 00
            7AC 21 A6 47 00 00 B0 49 00 00
            7AC 22 AB 48 00 00 00 00 00 00
        """.trimIndent()
        val parsedBytes = parseElmHexBytes(havalMultiFrame)
        assertEquals(19, parsedBytes.size)
        assertEquals(0x62, parsedBytes[0])
        assertEquals(0x01, parsedBytes[1])
        assertEquals(0x01, parsedBytes[2])

        val payload = com.example.data.telemetry.extractTpms76cPositivePayload(havalMultiFrame, "220101")
        assertNotNull(payload)
        assertEquals(16, payload!!.size)

        val havalCandidates = com.example.data.telemetry.matchTpmsCandidatesFromPayload(
            txHeader = "76C",
            pid = "220101",
            payload = payload,
            rawHex = havalMultiFrame,
            referencePsi = 34,
            requiresSession1003 = false,
            vinKey = "LGWFF6A58NH123456"
        )
        assertTrue("Expected matching TPMS candidates", havalCandidates.isNotEmpty())
        val topHaval = havalCandidates.first()
        assertEquals(com.example.data.telemetry.TpmsScaleFormula.KPA_X1_373.id, topHaval.profile.scaleFormulaId)
        assertEquals(0, topHaval.profile.payloadStartOffset)
        assertEquals(4, topHaval.profile.strideBytes)
        assertEquals(34, topHaval.reading.flPsi)
        assertEquals(33, topHaval.reading.frPsi)
        assertEquals(35, topHaval.reading.rlPsi)
        assertEquals(34, topHaval.reading.rrPsi)
        assertEquals(32, topHaval.reading.flTempC) // 0x48 (72) - 40 = 32C

        // Live decode via decodeBoundTpmsResponse matches identically
        val liveDecoded = com.example.data.telemetry.decodeBoundTpmsResponse(havalMultiFrame, topHaval.profile)
        assertEquals(topHaval.reading, liveDecoded)

        // 5. Verify 5xx RX header + U16_KPA_DIV10 (2-byte big-endian) + non-zero offset (offset 2)
        // 2345 (0x0929) / 10 kPa = 234.5 kPa = 34 PSI
        val u16MultiFrame = """
            58A 10 0D 62 C0 02 01 02 09 29
            58A 21 09 29 08 E0 09 29 00 00
        """.trimIndent()
        val u16Profile = com.example.data.telemetry.BoundTpmsProfile(
            txHeader = "750",
            pid = "22C002",
            scaleFormulaId = com.example.data.telemetry.TpmsScaleFormula.U16_KPA_DIV10.id,
            payloadStartOffset = 2,
            strideBytes = 2
        )
        val u16Decoded = com.example.data.telemetry.decodeBoundTpmsResponse(u16MultiFrame, u16Profile)
        assertNotNull(u16Decoded)
        assertEquals(34, u16Decoded!!.flPsi)
        assertEquals(34, u16Decoded.frPsi)
        assertEquals(33, u16Decoded.rlPsi)
        assertEquals(34, u16Decoded.rrPsi)

        // 6. Verify U16_BAR_DIV100, KPA_X2_0, KPA_X2_5, KPA_X4_0, DIRECT_PSI & invalid/0xFF/wide-spread rejection
        val barProfile = com.example.data.telemetry.BoundTpmsProfile(
            txHeader = "7A0",
            pid = "221001",
            scaleFormulaId = com.example.data.telemetry.TpmsScaleFormula.U16_BAR_DIV100.id,
            payloadStartOffset = 0,
            strideBytes = 2
        )
        // 240 (0x00F0) / 100 bar = 2.40 bar = 35 PSI
        val barDecoded = com.example.data.telemetry.decodeTpmsWithBoundProfile(
            listOf(0x00, 0xF0, 0x00, 0xEB, 0x00, 0xF0, 0x00, 0xEB),
            barProfile
        )
        assertNotNull(barDecoded)
        assertEquals(35, barDecoded!!.flPsi)
        assertEquals(34, barDecoded.frPsi)

        val kpa4Profile = com.example.data.telemetry.BoundTpmsProfile(
            txHeader = "726",
            pid = "222001",
            scaleFormulaId = com.example.data.telemetry.TpmsScaleFormula.KPA_X4_0.id,
            payloadStartOffset = 0,
            strideBytes = 1
        )
        // 59 * 4.0 kPa = 236 kPa = 34 PSI
        val kpa4Decoded = com.example.data.telemetry.decodeTpmsWithBoundProfile(listOf(59, 59, 58, 59), kpa4Profile)
        assertNotNull(kpa4Decoded)
        assertEquals(34, kpa4Decoded!!.flPsi)

        // Reject 0xFF and wide-spread (>12 PSI) frames
        assertNull(
            com.example.data.telemetry.decodeTpmsWithBoundProfile(
                listOf(34, 34, 0xFF, 34),
                com.example.data.telemetry.BoundTpmsProfile("76C", "220101", "DIRECT_PSI", 0, 1)
            )
        )
        val wideSpreadCandidates = com.example.data.telemetry.matchTpmsCandidatesFromPayload(
            txHeader = "76C",
            pid = "220101",
            payload = listOf(22, 34, 48, 34), // spread = 26 > 12
            rawHex = "62010116223022",
            referencePsi = 34
        )
        assertTrue(wideSpreadCandidates.isEmpty())

        // Skip UDS NRC 0x78 (ResponsePending) before positive frame
        val pendingThenPositive = """
            7AC 03 7F 22 78
            7AC 07 62 01 05 22 23 22 22
        """.trimIndent()
        val directProfile = com.example.data.telemetry.BoundTpmsProfile("76C", "220105", "DIRECT_PSI", 0, 1)
        val pendingDecoded = com.example.data.telemetry.decodeBoundTpmsResponse(pendingThenPositive, directProfile)
        assertNotNull(pendingDecoded)
        assertEquals(34, pendingDecoded!!.flPsi)
        assertEquals(35, pendingDecoded.frPsi)

        // 7. Expanded Haval 76C->7AC probe range (816 probes across 9 new blocks, skipping 220100..2201FF & 220200..22023F)
        val haval76cProbes = com.example.data.telemetry.buildHaval76cTpmsProbes()
        assertEquals(816, haval76cProbes.size)
        assertEquals("220000", haval76cProbes.first())
        assertTrue(haval76cProbes.contains("22004F"))
        assertTrue(haval76cProbes.contains("220240"))
        assertTrue(haval76cProbes.contains("2202FF"))
        assertTrue(haval76cProbes.contains("22034F"))
        assertTrue(haval76cProbes.contains("22105F"))
        assertTrue(haval76cProbes.contains("22204F"))
        assertTrue(haval76cProbes.contains("22C03F"))
        assertTrue(haval76cProbes.contains("22D03F"))
        assertTrue(haval76cProbes.contains("22F03F"))
        assertEquals("22FD5F", haval76cProbes.last())
        assertFalse(haval76cProbes.contains("220100"))
        assertFalse(haval76cProbes.contains("2201FF"))
        assertFalse(haval76cProbes.contains("220200"))
        assertFalse(haval76cProbes.contains("22023F"))

        // 7b. Instrument Cluster (IPC 766->7A6) fallback probe list (192 probes)
        assertEquals("7A6", com.example.data.telemetry.defaultRxHeaderForTpmsTx("766"))
        val ipcProbes = com.example.data.telemetry.buildHaval766IpcTpmsProbes()
        assertEquals(192, ipcProbes.size)
        assertEquals("220100", ipcProbes.first())
        assertTrue(ipcProbes.contains("22013F"))
        assertTrue(ipcProbes.contains("220200"))
        assertTrue(ipcProbes.contains("22023F"))
        assertTrue(ipcProbes.contains("22FD00"))
        assertEquals("22FD3F", ipcProbes.last())

        // 8. New formulas (0.4 PSI/bit, 1.0 kPa/bit, 1.38 kPa/bit, 2.75 kPa/bit, u16 PSI/10) + 50-byte tail-offset matching
        val psi04Profile = com.example.data.telemetry.BoundTpmsProfile(
            txHeader = "76C",
            pid = "220112",
            scaleFormulaId = com.example.data.telemetry.TpmsScaleFormula.PSI_X0_4.id,
            payloadStartOffset = 42,
            strideBytes = 1,
            rxHeader = "7AC"
        )
        val tailPayload50 = MutableList(50) { 0x00 }.apply {
            // 85 * 0.4 = 34 PSI, 87 * 0.4 = 34.8 -> 35 PSI
            this[42] = 85
            this[43] = 85
            this[44] = 87
            this[45] = 85
        }
        val tailDecoded = com.example.data.telemetry.decodeTpmsWithBoundProfile(tailPayload50, psi04Profile)
        assertNotNull(tailDecoded)
        assertEquals(34, tailDecoded!!.flPsi)
        assertEquals(35, tailDecoded.rlPsi)

        val tailMatches = com.example.data.telemetry.matchTpmsCandidatesFromPayload(
            txHeader = "76C",
            pid = "220112",
            payload = tailPayload50,
            rawHex = "7AC1035620112...",
            referencePsi = 34,
            rxHeader = "7AC"
        )
        assertTrue(tailMatches.any {
            it.profile.scaleFormulaId == com.example.data.telemetry.TpmsScaleFormula.PSI_X0_4.id &&
                it.profile.payloadStartOffset == 42
        })
        val serializedTail = com.example.data.telemetry.serializeBoundTpmsProfile(psi04Profile)
        val restoredTail = com.example.data.telemetry.deserializeBoundTpmsProfile(serializedTail, "LGWFF6A58NH123456")
        assertNotNull(restoredTail)
        assertEquals(42, restoredTail!!.payloadStartOffset)

        val kpa1Profile = com.example.data.telemetry.BoundTpmsProfile(
            txHeader = "76C",
            pid = "220125",
            scaleFormulaId = com.example.data.telemetry.TpmsScaleFormula.KPA_X1_0.id,
            payloadStartOffset = 0,
            strideBytes = 1,
            rxHeader = "7AC"
        )
        // 234 kPa * 0.1450377 = 33.94 -> 34 PSI
        val kpa1Decoded = com.example.data.telemetry.decodeTpmsWithBoundProfile(listOf(234, 234, 241, 234), kpa1Profile)
        assertNotNull(kpa1Decoded)
        assertEquals(34, kpa1Decoded!!.flPsi)
        assertEquals(35, kpa1Decoded.rlPsi)

        // KPA_X1_38 (170 * 1.38 * 0.1450377 = 34.03 -> 34 PSI), KPA_X2_75 (85 * 2.75 * 0.1450377 = 33.90 -> 34 PSI),
        // U16_PSI_DIV10 (340 / 10 = 34 PSI)
        val kpa138Decoded = com.example.data.telemetry.decodeTpmsWithBoundProfile(
            listOf(170, 170, 175, 170),
            com.example.data.telemetry.BoundTpmsProfile("76C", "221001", "KPA_X1_38", 0, 1, rxHeader = "7AC")
        )
        assertEquals(34, kpa138Decoded?.flPsi)
        assertEquals(35, kpa138Decoded?.rlPsi)

        val kpa275Decoded = com.example.data.telemetry.decodeTpmsWithBoundProfile(
            listOf(85, 85, 88, 85),
            com.example.data.telemetry.BoundTpmsProfile("76C", "221002", "KPA_X2_75", 0, 1, rxHeader = "7AC")
        )
        assertEquals(34, kpa275Decoded?.flPsi)
        assertEquals(35, kpa275Decoded?.rlPsi)

        val u16PsiDecoded = com.example.data.telemetry.decodeTpmsWithBoundProfile(
            listOf(0x01, 0x54, 0x01, 0x54, 0x01, 0x5E, 0x01, 0x54), // 340, 340, 350, 340
            com.example.data.telemetry.BoundTpmsProfile("766", "22FD10", "U16_PSI_DIV10", 0, 2, rxHeader = "7A6")
        )
        assertEquals(34, u16PsiDecoded?.flPsi)
        assertEquals(35, u16PsiDecoded?.rlPsi)

        // 9. RefPSI ±6 PSI tolerance check (42 PSI is +8 away from 34 -> rejected)
        val outOfTolMatches = com.example.data.telemetry.matchTpmsCandidatesFromPayload(
            txHeader = "76C",
            pid = "220245",
            payload = listOf(42, 42, 42, 42),
            rawHex = "7AC076202452A2A2A2A",
            referencePsi = 34,
            rxHeader = "7AC"
        )
        assertFalse(outOfTolMatches.any { it.profile.scaleFormulaId == "DIRECT_PSI" })

        // 10. Pattern B: 4 consecutive per-wheel DIDs (22FD11..22FD14) with temp byte - 50 + SharedPreferences round-trip
        // 170 * 1.38 * 0.1450377 = 34 PSI; temp raw 0x52 (82) -> 82 - 40 = 42C (or 82 - 50 = 32C)
        // Use raw temp 0x70 (112) -> 112 - 40 = 72C (> 65C), 112 - 50 = 62C (inside 10..65C) to verify -50 bias auto-selection!
        val perWheelHits = listOf(
            com.example.data.telemetry.TpmsDidHit("22FD11", 0xFD11, listOf(170, 112), "7A60562FD11AA70"),
            com.example.data.telemetry.TpmsDidHit("22FD12", 0xFD12, listOf(165, 110), "7A60562FD12A56E"),
            com.example.data.telemetry.TpmsDidHit("22FD13", 0xFD13, listOf(175, 111), "7A60562FD13AF6F"),
            com.example.data.telemetry.TpmsDidHit("22FD14", 0xFD14, listOf(170, 112), "7A60562FD14AA70")
        )
        val patternBCandidates = com.example.data.telemetry.matchPerWheelConsecutiveTpmsCandidates(
            txHeader = "766",
            rxHeader = "7A6",
            hits = perWheelHits,
            referencePsi = 34,
            requiresSession1003 = false,
            vinKey = "LGWFF6A58NH123456"
        )
        assertTrue("Expected Pattern B consecutive-DID match", patternBCandidates.isNotEmpty())
        val topB = patternBCandidates.first { it.profile.scaleFormulaId == "KPA_X1_38" }
        assertTrue(topB.profile.isPerWheelMultiDid)
        assertEquals("22FD11..22FD14", topB.profile.pid)
        assertEquals(listOf("22FD11", "22FD12", "22FD13", "22FD14"), topB.profile.wheelPids)
        assertEquals(50, topB.profile.tempOffsetC)
        assertEquals(34, topB.reading.flPsi)
        assertEquals(33, topB.reading.frPsi)
        assertEquals(35, topB.reading.rlPsi)
        assertEquals(34, topB.reading.rrPsi)
        assertEquals(62, topB.reading.flTempC)

        val serializedB = com.example.data.telemetry.serializeBoundTpmsProfile(topB.profile)
        val restoredB = com.example.data.telemetry.deserializeBoundTpmsProfile(serializedB, "LGWFF6A58NH123456")
        assertNotNull(restoredB)
        assertTrue(restoredB!!.isPerWheelMultiDid)
        assertEquals("766", restoredB.txHeader)
        assertEquals("7A6", restoredB.rxHeader)
        assertEquals(listOf("22FD11", "22FD12", "22FD13", "22FD14"), restoredB.wheelPids)
        assertEquals(50, restoredB.tempOffsetC)
        val redecodedB = com.example.data.telemetry.decodePerWheelTpmsPayloads(
            perWheelHits.map { it.payload },
            restoredB
        )
        assertEquals(topB.reading, redecodedB)
    }

    @Test
    fun builtInHavalGwm220210TpmsDecodingCachingAndDiagnosticsWork() {
        // 1. Built-in GWM profile uses 76C -> 7AC, PID 220210, no 1003 session
        val builtIn = com.example.data.telemetry.builtInHavalGwmTpmsProfile("LGWFF6A58NH123456")
        assertEquals("76C", builtIn.txHeader)
        assertEquals("7AC", builtIn.rxHeader)
        assertEquals("220210", builtIn.pid)
        assertFalse(builtIn.requiresSession1003)
        assertTrue(com.example.data.telemetry.isBuiltInGwm220210Profile(builtIn))

        // 2. ISO-TP multi-frame reassembly of 7AC 10 0B 62 02 10 [8 bytes] + 7AC 21 [...]
        // FL: 0x98 (152 -> 152*0.2 - 0.22 = 30.18 -> 30.2 PSI), temp 0x52 (82 - 50 = 32°C)
        // FR: 0x9E (158 -> 158*0.2 - 0.22 = 31.38 -> 31.4 PSI), temp 0x53 (83 - 50 = 33°C)
        // RL: 0xA9 (169 -> 169*0.2 - 0.22 = 33.58 -> 33.6 PSI), temp 0x50 (80 - 50 = 30°C)
        // RR: 0xAF (175 -> 175*0.2 - 0.22 = 34.78 -> 34.8 PSI), temp 0x20 (32 - 50 = -18 < -15 -> 32 - 40 = -8°C)
        val rawMultiFrame = "7AC100B62021098529E\r\n7AC2153A950AF200000\r\n>"
        val payload = com.example.data.telemetry.extractTpms76cPositivePayload(rawMultiFrame, "220210")
        assertNotNull("Expected 620210 ISO-TP payload", payload)
        assertTrue(payload!!.size >= 8)

        val liveReading = com.example.data.telemetry.decodeGwm220210TpmsPayload(payload)
        assertNotNull(liveReading)
        assertFalse(liveReading!!.isCachedFromStorage)
        assertEquals(30.2f, liveReading.flPsiExact, 0.01f)
        assertEquals(31.4f, liveReading.frPsiExact, 0.01f)
        assertEquals(33.6f, liveReading.rlPsiExact, 0.01f)
        assertEquals(34.8f, liveReading.rrPsiExact, 0.01f)
        assertEquals(30, liveReading.flPsi)
        assertEquals(31, liveReading.frPsi)
        assertEquals(34, liveReading.rlPsi)
        assertEquals(35, liveReading.rrPsi)
        assertEquals(32, liveReading.flTempC)
        assertEquals(33, liveReading.frTempC)
        assertEquals(30, liveReading.rlTempC)
        assertEquals(-8, liveReading.rrTempC)

        // 3. Raw diagnostic line formatting
        val diagLine = com.example.data.telemetry.formatGwm220210RawDiagnosticLine(rawMultiFrame, payload)
        assertTrue(diagLine.startsWith("RAW 220210: 98 52 9E 53 A9 50 AF 20"))
        assertEquals("RAW 220210: NO DATA", com.example.data.telemetry.formatGwm220210RawDiagnosticLine("NO DATA\r\n>", null))

        // 4. Parked car (all 0xFF) preserves cached reading with isCachedFromStorage = true
        val parkedAllFf = List(8) { 0xFF }
        val parkedResult = com.example.data.telemetry.decodeGwm220210TpmsPayload(parkedAllFf, previousCached = liveReading)
        assertNotNull(parkedResult)
        assertTrue(parkedResult!!.isCachedFromStorage)
        assertEquals(30.2f, parkedResult.flPsiExact, 0.01f)
        assertEquals(34.8f, parkedResult.rrPsiExact, 0.01f)
        assertEquals(32, parkedResult.flTempC)
        assertFalse(com.example.data.telemetry.hasAnyLiveGwm220210Wheel(parkedAllFf))

        // 5. Partial wake-up (FL wakes up at 0xAA = 33.8 PSI / 0x55 = 35°C, others still 0xFF)
        val partialWake = listOf(0xAA, 0x55, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF)
        val merged = com.example.data.telemetry.decodeGwm220210TpmsPayload(partialWake, previousCached = liveReading)
        assertNotNull(merged)
        assertTrue(merged!!.isCachedFromStorage) // 3 wheels still cached
        assertEquals(33.8f, merged.flPsiExact, 0.01f)
        assertEquals(35, merged.flTempC)
        assertEquals(31.4f, merged.frPsiExact, 0.01f)
        assertEquals(33.6f, merged.rlPsiExact, 0.01f)
        assertEquals(34.8f, merged.rrPsiExact, 0.01f)
        assertTrue(com.example.data.telemetry.hasAnyLiveGwm220210Wheel(partialWake))

        // 6. SharedPreferences cache serialization round-trip preserves 1-decimal PSI + temps
        val serialized = com.example.data.telemetry.serializeCachedTpmsReading(liveReading)
        val restored = com.example.data.telemetry.deserializeCachedTpmsReading(serialized)
        assertNotNull(restored)
        assertTrue(restored!!.isCachedFromStorage)
        assertEquals(30.2f, restored.flPsiExact, 0.01f)
        assertEquals(31.4f, restored.frPsiExact, 0.01f)
        assertEquals(33.6f, restored.rlPsiExact, 0.01f)
        assertEquals(34.8f, restored.rrPsiExact, 0.01f)
        assertEquals(32, restored.flTempC)
        assertEquals(-8, restored.rrTempC)
    }
}






