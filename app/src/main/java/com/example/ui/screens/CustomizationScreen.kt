package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.TextFormat
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.CockpitFontFamilyPreset
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.CockpitTextColorPreset
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.ScreenDimensionMode
import com.example.data.preferences.SpeedometerBarColorPreset
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.TirePressureUnit
import com.example.data.preferences.TopIconsAlignment
import com.example.data.preferences.WeatherEffectPreviewMode
import com.example.data.preferences.WeatherIconStyle
import com.example.data.preferences.WeatherScreenEffectStyle
import com.example.data.preferences.resolveHudGlassColor
import com.example.data.advisor.VehicleDocumentType
import com.example.data.backup.BackupRestoreUiState
import com.example.data.telemetry.BcmDiagnosticUiState
import com.example.data.telemetry.GearboxDiagnosticUiState
import com.example.data.telemetry.ObdAdapterType
import com.example.data.telemetry.ObdLiveSnapshot
import com.example.data.telemetry.TpmsDiscoveryUiState
import com.example.data.update.ApkDownloadResult
import com.example.data.update.ApkInstallUiState
import com.example.data.update.UpdateCheckState
import com.example.ui.CockpitDestination
import com.example.ui.components.AppUpdateCard
import com.example.ui.components.AutoDayNightSettingsCard
import com.example.ui.components.BackupRestoreSettingsCard
import com.example.ui.components.CockpitLayoutEditorContent
import com.example.ui.components.Interactive3DHavalCarView
import com.example.ui.components.LauncherUtils
import com.example.ui.components.Obd2ConnectionCard
import com.example.ui.components.ScenicBackgroundCanvas
import com.example.ui.components.ScreenDimensionsControlsBody
import com.example.ui.components.ScreenMetricsInfo
import com.example.ui.components.TravelRestAndDocumentsSettingsCard
import com.example.ui.theme.CockpitAccentTheme
import com.example.ui.theme.CockpitBackgroundScene
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.DockBarMode
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.LocalCockpitUiStyle
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ReadyThemePreset
import com.example.ui.theme.ReadyThemePresets
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.TabColorSwatches
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ThemeDecoratedIcon
import com.example.ui.theme.fontFamilyForPreset
import com.example.ui.theme.themeSurfaceDecorator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun CustomizationScreen(
    settings: CockpitSettings,
    screenMetrics: ScreenMetricsInfo,
    selectedSection: CustomizationSection = CustomizationSection.DEFAULT,
    onSelectSection: (CustomizationSection) -> Unit = {},
    isEditLayoutMode: Boolean,
    onToggleEditLayoutMode: (Boolean) -> Unit,
    onSetDockTabVisible: (String, Boolean) -> Unit,
    onMoveDockTab: (String, Int) -> Unit,
    onSetHomeWidgetVisible: (String, Boolean) -> Unit,
    onMoveHomeMiddleWidget: (String, Int) -> Unit = { _, _ -> },
    onMoveHomeBottomTile: (String, Int) -> Unit = { _, _ -> },
    onSetTopIconVisible: (String, Boolean) -> Unit,
    onMoveTopIcon: (String, Int) -> Unit = { _, _ -> },
    onResetLayoutToDefault: () -> Unit,
    onNavigate: (CockpitDestination) -> Unit,
    onTripScaleChange: (Float) -> Unit,
    onToggleTripBackgroundTracking: (Boolean) -> Unit = {},
    onResetAllTrips: () -> Unit,
    onApplyReadyThemePreset: (ReadyThemePreset) -> Unit,
    onSelectBackgroundScene: (CockpitBackgroundScene) -> Unit = {},
    onSelectAccentTheme: (CockpitAccentTheme) -> Unit,
    onSetTabColor: (String, Color) -> Unit,
    onSetAllTabsColor: (Color) -> Unit,
    onSetCustomAccentColor: (Color?) -> Unit = {},
    onSetTopIconsColor: (Color?) -> Unit = {},
    onSetMiddleIconsColor: (Color?) -> Unit = {},
    onSetBottomBarUnifiedColor: (Color?) -> Unit = {},
    onSetUnifiedAllColors: (Color) -> Unit = {},
    onResetCustomColorsToDefault: () -> Unit = {},
    onHudBackgroundStyleChange: (HudBackgroundStyle) -> Unit,
    onAllTransparencyChange: (Float) -> Unit,
    onHudBackgroundAlphaChange: (Float) -> Unit,
    onTabBackgroundAlphaChange: (Float) -> Unit,
    onCompassScaleChange: (Float) -> Unit,
    onUpdateVehicleName: (String) -> Unit,
    onOpenVehicleSelector: () -> Unit = {},
    onToggleReactiveDrivingEffects: (Boolean) -> Unit = {},
    onSelectSpeedometerStyle: (SpeedometerStyle) -> Unit,
    onSelectSpeedometerSize: (SpeedometerSize) -> Unit,
    onSpeedometerCustomScaleChange: (Float) -> Unit,
    onSelectSpeedometerBarColor: (SpeedometerBarColorPreset) -> Unit = {},
    onSelectWeatherIconStyle: (WeatherIconStyle) -> Unit = {},
    onSelectWeatherScreenEffectStyle: (WeatherScreenEffectStyle) -> Unit = {},
    onSelectWeatherEffectPreviewMode: (WeatherEffectPreviewMode) -> Unit = {},
    onSelectScreenMode: (ScreenDimensionMode) -> Unit,
    onToggleAutoUiScale: (Boolean) -> Unit,
    onManualUiScaleChange: (Float) -> Unit,
    onCarSplitRatioChange: (Float) -> Unit,
    onScreenMarginChange: (Int) -> Unit,
    onLeftDockSafePaddingChange: (Int) -> Unit = {},
    onToggleTopBarAutoMode: (Boolean) -> Unit,
    onSelectTopBarAlignment: (TopIconsAlignment) -> Unit,
    onTopBarScaleChange: (Float) -> Unit,
    onMiddleBarScaleChange: (Float) -> Unit = {},
    onBottomBarScaleChange: (Float) -> Unit = {},
    onAllBarsScaleChange: (Float) -> Unit = {},
    onResetBarsScaleToDefault: () -> Unit = {},
    onResetScreenDimensionsAuto: () -> Unit,
    onSelectFontFamily: (CockpitFontFamilyPreset) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onToggleBoldText: (Boolean) -> Unit,
    onSelectFontColor: (CockpitTextColorPreset) -> Unit,
    onEyeComfortChange: (Float) -> Unit,
    onPressureUnitChange: (TirePressureUnit) -> Unit,
    onSpeedLimitChange: (Int) -> Unit,
    onToggleGpsAutoSpeedLimit: (Boolean) -> Unit,
    onToggleOverspeedAlert: (Boolean) -> Unit = {},
    onToggleSpeedAlertSound: (Boolean) -> Unit,
    onEngineTempWarningChange: (Int) -> Unit = {},
    onGearboxTempWarningChange: (Int) -> Unit = {},
    onTirePressureAlertPsiChange: (Int) -> Unit = {},
    onToggleTireTest: () -> Unit = {},
    obdSnapshot: ObdLiveSnapshot = ObdLiveSnapshot(),
    onToggleObdAutoConnect: (Boolean) -> Unit = {},
    onSelectObdAdapterType: (ObdAdapterType) -> Unit = {},
    onOpenObdDevicePicker: () -> Unit = {},
    onAutoConnectObdNow: () -> Unit = {},
    onDisconnectObd: () -> Unit = {},
    gearboxDiagnosticState: GearboxDiagnosticUiState = GearboxDiagnosticUiState.Idle,
    onDiagnoseGearboxTemp: () -> Unit = {},
    rawObdSpeedKmhProvider: () -> Int? = { obdSnapshot.speedKmh },
    calibratedSpeedKmhProvider: () -> Int = { obdSnapshot.speedKmh ?: 0 },
    onSpeedCalibrationPercentChange: (Float) -> Unit = {},
    onSpeedCalibrationOffsetChange: (Int) -> Unit = {},
    onResetSpeedCalibration: () -> Unit = {},
    effectiveHeadlightsOn: Boolean = false,
    activeHeadlightsSourceAr: String = "وقت الغروب",
    activeTurnSignalSourceAr: String = "GPS",
    bcmDiagnosticState: BcmDiagnosticUiState = BcmDiagnosticUiState.Idle,
    onDiagnoseBcmLights: () -> Unit = {},
    onSelectLightSourceMode: (String) -> Unit = {},
    onToggleObdTurnSignalSync: (Boolean) -> Unit = {},
    onToggleCanbusListener: (Boolean) -> Unit = {},
    tpmsDiscoveryState: TpmsDiscoveryUiState = TpmsDiscoveryUiState.Idle,
    onDiscoverAndBindTpms: (Int) -> Unit = {},
    onSelectNextTpmsCandidate: () -> Unit = {},
    onClearBoundTpms: () -> Unit = {},
    onQuickTestTpms220210: () -> Unit = {},
    appUpdateState: UpdateCheckState = UpdateCheckState.Idle,
    apkInstallState: ApkInstallUiState = ApkInstallUiState.Idle,
    onCheckAndInstallOneTap: () -> Unit = {},
    onCheckUpdatesOnly: () -> Unit = {},
    onDirectDownloadUpdate: (String?) -> Unit = {},
    onInstallUpdateFallback: (ApkDownloadResult.ReadyToInstall) -> Unit = {},
    hasLocationPermission: Boolean = false,
    hasGpsLock: Boolean = false,
    onOpenSmartLibrary: () -> Unit = {},
    onOpenVinDialog: () -> Unit = {},
    onTriggerTestSmartBanner: () -> Unit = {},
    onToggleSmartTips: (Boolean) -> Unit = {},
    onToggleSmartAiAuto: (Boolean) -> Unit = {},
    onToggleSmartAdvisorVoiceReply: (Boolean) -> Unit = {},
    onSelectSmartAdvisorVoice: (String) -> Unit = {},
    lastPuckVoiceStatusAr: String = "",
    onTestSmartAdvisorPuckVoice: () -> Unit = {},
    onSmartIntervalChange: (Int) -> Unit = {},
    onToggleAthkarStartup: (Boolean) -> Unit = {},
    onToggleAthkarScreenAudio: (Boolean) -> Unit = {},
    onToggleAthkarScreenBanner: (Boolean) -> Unit = {},
    onSaveHomeLocation: () -> Boolean = { false },
    onClearHomeLocation: () -> Unit = {},
    onRequestLocationPermission: () -> Unit = {},
    isNightTimeNow: Boolean = false,
    sunriseTextAr: String = "",
    maghribTextAr: String = "",
    nextSolarTransitionLabelAr: String = "",
    onSolarDayBrightnessChange: (Float) -> Unit = {},
    onSolarNightBrightnessChange: (Float) -> Unit = {},
    onToggleAutoDayNight: (Boolean) -> Unit = {},
    onAutoNightEyeComfortChange: (Float) -> Unit = {},
    onToggleAutoDayNightSwitchBg: (Boolean) -> Unit = {},
    onSelectAutoDayScene: (CockpitBackgroundScene) -> Unit = {},
    onSelectAutoNightScene: (CockpitBackgroundScene) -> Unit = {},
    onToggleTravelRest: (Boolean) -> Unit = {},
    onSelectTravelRestInterval: (Int) -> Unit = {},
    onSaveVehicleDocument: (VehicleDocumentType, String) -> Unit = { _, _ -> },
    backupRestoreState: BackupRestoreUiState = BackupRestoreUiState.Idle,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onToggleHelpInquiryBadge: (Boolean) -> Unit = {},
    onStartFullInteractiveTour: () -> Unit = {},
    onOpenTapExplainMode: () -> Unit = {},
    onOpenGuideAtStep: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val context = LocalContext.current
    val cardGlassColor = resolveHudGlassColor(
        style = settings.hudBackgroundStyle,
        accent = accent,
        alpha = (settings.hudBackgroundAlpha + 0.44f).coerceIn(0.45f, 0.88f)
    )
    var selectedTabRoute by remember { mutableStateOf(CockpitDestination.APPS.route) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var draftVehicleName by remember(settings.vehicleName) { mutableStateOf(settings.vehicleName) }

    val editableTabs = remember {
        listOf(
            CockpitDestination.APPS to "التطبيقات",
            CockpitDestination.NAVIGATION to "الخرائط",
            CockpitDestination.MEDIA to "القرآن",
            CockpitDestination.MAINTENANCE to "الصيانة",
            CockpitDestination.VEHICLE to "السيارة",
            CockpitDestination.CUSTOMIZE to "الإعدادات",
            CockpitDestination.PHONE to "الاتصال"
        )
    }
    val sceneRows = remember {
        val featuredCities = listOf(
            CockpitBackgroundScene.RIYADH_TOWERS,
            CockpitBackgroundScene.ALULA_ELEPHANT_ROCK,
            CockpitBackgroundScene.DUBAI_BURJ_SKYLINE,
            CockpitBackgroundScene.ISTANBUL_BOSPHORUS,
            CockpitBackgroundScene.PARIS_EIFFEL
        )
        val remainingScenes = CockpitBackgroundScene.entries.filterNot { it in featuredCities }
        (featuredCities + remainingScenes).chunked(3)
    }
    val selectedSubTabsBySection = remember { mutableStateMapOf<CustomizationSection, SettingsSubTab>() }
    val currentSubTabs = remember(selectedSection) { selectedSection.subTabs() }
    val activeSubTab = selectedSubTabsBySection[selectedSection]
        ?.takeIf { it.section == selectedSection }
        ?: selectedSection.defaultSubTab()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    val trimmedSearch = searchQuery.trim()
    val isSearchActive = trimmedSearch.isNotEmpty()
    val matchedCardKeys = remember(trimmedSearch) {
        SettingsSearchHelper.matchingCardKeys(trimmedSearch)
    }

    fun showCard(key: SettingsCardKey): Boolean =
        SettingsSearchHelper.isCardVisible(
            card = key,
            selectedSection = selectedSection,
            selectedSubTab = activeSubTab,
            searchQuery = trimmedSearch,
            matchedKeys = matchedCardKeys
        )

    val isDefaultLauncher by produceState(initialValue = false, context) {
        value = withContext(Dispatchers.IO) {
            LauncherUtils.isDefaultHomeLauncher(context)
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(selectedSection, activeSubTab, isSearchActive) {
        listState.scrollToItem(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("customization_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Pinned Search + Main Tabs + Nested Inner Sub-Tabs Header (zero-scroll direct access)
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.42f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_navigation_header")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Live Search Input + Dedicated Inquiry (?) Toggle Icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "بحث في الإعدادات",
                                tint = accent.primary
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("settings_search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "مسح البحث",
                                        tint = textColors.secondary
                                    )
                                }
                            }
                        },
                        placeholder = {
                            Text(
                                text = "ابحث في الإعدادات (الشرح، الشاصي، الأذكار، الثيم، OBD...)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColors.secondary
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent.primary,
                            unfocusedBorderColor = CockpitOutline,
                            focusedTextColor = textColors.heading,
                            unfocusedTextColor = textColors.primary,
                            focusedContainerColor = CockpitCardElevated.copy(alpha = 0.72f),
                            unfocusedContainerColor = CockpitCardElevated.copy(alpha = 0.56f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("settings_search_input")
                    )

                    // Special Inquiry (?) Icon in Settings: activating turns ON all-tabs inquiry & starts explaining all tabs
                    val inquiryActive = settings.helpInquiryBadgeEnabled
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                val next = !inquiryActive
                                onToggleHelpInquiryBadge(next)
                            }
                            .testTag("settings_header_inquiry_button"),
                        color = if (inquiryActive) StatusOptimal.copy(alpha = 0.22f) else accent.primary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = 1.4.dp,
                            color = if (inquiryActive) StatusOptimal else accent.primary
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Help,
                                contentDescription = "تفعيل أيقونة الاستعلام وشرح جميع التبويبات",
                                tint = if (inquiryActive) StatusOptimal else accent.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = if (inquiryActive) "استعلام: مفعّل" else "استعلام (?)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (inquiryActive) StatusOptimal else textColors.primary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Level 1: Main 6 Category Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CustomizationSection.entries.forEach { section ->
                        val isSelected = !isSearchActive && selectedSection == section
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (searchQuery.isNotEmpty()) searchQuery = ""
                                    onSelectSection(section)
                                }
                                .testTag("customization_tab_${section.id}"),
                            color = if (isSelected) accent.primary else CockpitCardElevated.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accent.primary else CockpitOutline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = section.icon,
                                    contentDescription = section.titleAr,
                                    tint = if (isSelected) ObsidianBlack else accent.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = section.titleAr,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) ObsidianBlack else textColors.heading,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Level 2: Inner Sub-Tabs for the Active Section (or live Search status bar)
                if (isSearchActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "نتائج البحث عن «$trimmedSearch»: ${matchedCardKeys.size} قسم",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { searchQuery = "" }
                                .testTag("settings_cancel_search_button"),
                            color = accent.primarySoft,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "إلغاء البحث",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent.primary
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("settings_subtabs_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        currentSubTabs.forEach { subTab ->
                            val isSubSelected = subTab == activeSubTab
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedSubTabsBySection[selectedSection] = subTab
                                    }
                                    .testTag("settings_subtab_${subTab.id}"),
                                color = if (isSubSelected) {
                                    accent.primarySoft
                                } else {
                                    ObsidianBlack.copy(alpha = 0.34f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isSubSelected) 1.5.dp else 1.dp,
                                    color = if (isSubSelected) accent.primary else CockpitOutline.copy(alpha = 0.72f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = subTab.icon,
                                        contentDescription = subTab.titleAr,
                                        tint = if (isSubSelected) accent.primary else textColors.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = subTab.titleAr,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSubSelected) FontWeight.ExtraBold else FontWeight.Medium
                                        ),
                                        color = if (isSubSelected) accent.primary else textColors.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("customization_items_list"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        if (isSearchActive && matchedCardKeys.isEmpty()) {
            item(key = "settings_search_empty") {
                Surface(
                    color = cardGlassColor,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, CockpitOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_empty_state")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = accent.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "لم نجد إعداداً يطابق «$trimmedSearch»",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = textColors.heading
                        )
                        Text(
                            text = "جرّب البحث بكلمة أخرى أو اختر أحد الاختصارات السريعة:",
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.secondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SettingsSearchHelper.QUICK_SEARCH_SUGGESTIONS.forEach { suggestion ->
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { searchQuery = suggestion },
                                    color = CockpitCardElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f))
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = accent.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // TAB 1: Vehicle Identity & Smart Advisor
        if (showCard(SettingsCardKey.VEHICLE_HERO)) {
        // Vehicle Hero Banner with Editable Vehicle Name
        item(key = "vehicle_hero_banner") {
        Surface(
            color = CockpitCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.primary.copy(alpha = 0.22f),
                                ObsidianBlack
                            ),
                            radius = 520f
                        )
                    )
            ) {
                Interactive3DHavalCarView(
                    yawDeg = settings.carYawDeg,
                    pitchDeg = settings.carPitchDeg,
                    accentColor = accent.middleIconColor,
                    contentDescription = settings.vehicleName,
                    vehicleModelId = settings.selectedVehicleModelId,
                    vehicleColorId = settings.selectedVehicleColorId,
                    enableDragRotation = false,
                    showTurntableRing = true,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBlack.copy(alpha = 0.88f),
                                    ObsidianBlack.copy(alpha = 0.20f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    draftVehicleName = settings.vehicleName
                                    showEditNameDialog = true
                                }
                                .testTag("settings_edit_vehicle_name"),
                            color = CockpitCardElevated.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = settings.vehicleName.ifBlank { "هافال H9 بلاك إيديشن" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = accent.primary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "تعديل اسم السيارة",
                                    tint = accent.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenVehicleSelector)
                                .testTag("settings_open_vehicle_selector"),
                            color = accent.primary.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.75f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DirectionsCar,
                                    contentDescription = "تغيير السيارة واللون",
                                    tint = accent.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "تغيير السيارة",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = textColors.primary
                                )
                            }
                        }
                    }
                    Text(
                        text = "اضغط ثانيتين على الشعار العلوي لتغيير الشركة والموديل واللون، أو خصّص الواجهة أدناه",
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColors.primary
                    )
                }
            }
        }
        }
        item(key = "vehicle_display_mode_and_reactive_card") {
            Surface(
                color = cardGlassColor,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_car_display_mode_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "التفاعل الحي لإضاءة وحركة السيارة",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = textColors.heading
                    )
                    Text(
                        text = "تشغيل الأنوار الليلية تلقائياً عند الغروب مع الإنارة الخلفية والفرامل والإشارات ودوران الجنوط على صور سيارتك",
                        style = MaterialTheme.typography.bodySmall,
                        color = textColors.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تفاعل السيارة مع القيادة",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = textColors.heading
                            )
                            Text(
                                text = "لمبات الفرامل عند التهدئة • إشارات الانعطاف • الأنوار الليلية • حركة الكفرات مع المشي",
                                style = MaterialTheme.typography.labelSmall,
                                color = textColors.secondary
                            )
                        }
                        Switch(
                            checked = settings.carReactiveDrivingEffectsEnabled,
                            onCheckedChange = onToggleReactiveDrivingEffects,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBlack,
                                checkedTrackColor = accent.primary
                            ),
                            modifier = Modifier.testTag("settings_car_reactive_switch")
                        )
                    }
                }
            }
        }
        } // end VEHICLE_HERO

        // TAB 1 -> SubTab 2: Smart Vehicle Library, VIN & Gemini AI Coach
        if (showCard(SettingsCardKey.SMART_COACH_VIN)) {
            item(key = "smart_coach_vin_card") {
                SmartCoachAndVinSettingsCard(
                    settings = settings,
                    cardGlassColor = cardGlassColor,
                    onOpenSmartLibrary = onOpenSmartLibrary,
                    onOpenVinDialog = onOpenVinDialog,
                    onTriggerTestSmartBanner = onTriggerTestSmartBanner,
                    onToggleSmartTips = onToggleSmartTips,
                    onToggleSmartAiAuto = onToggleSmartAiAuto,
                    onToggleSmartAdvisorVoiceReply = onToggleSmartAdvisorVoiceReply,
                    onSelectSmartAdvisorVoice = onSelectSmartAdvisorVoice,
                    lastPuckVoiceStatusAr = lastPuckVoiceStatusAr,
                    onTestSmartAdvisorPuckVoice = onTestSmartAdvisorPuckVoice,
                    onSmartIntervalChange = onSmartIntervalChange
                )
            }
        } // end SMART_COACH_VIN

        // TAB 1 -> SubTab 3: Athkar Audio & Home GPS Location
        if (showCard(SettingsCardKey.ATHKAR_HOME)) {
            item(key = "athkar_home_card") {
                AthkarAndHomeLocationSettingsCard(
                    settings = settings,
                    cardGlassColor = cardGlassColor,
                    hasLocationPermission = hasLocationPermission,
                    hasGpsLock = hasGpsLock,
                    onToggleAthkarStartup = onToggleAthkarStartup,
                    onToggleAthkarScreenAudio = onToggleAthkarScreenAudio,
                    onToggleAthkarScreenBanner = onToggleAthkarScreenBanner,
                    onSaveHomeLocation = onSaveHomeLocation,
                    onClearHomeLocation = onClearHomeLocation,
                    onRequestLocationPermission = onRequestLocationPermission
                )
            }
        } // end ATHKAR_HOME

        // TAB 6: Android Car Home Launcher Mode & Instant Revert
        if (showCard(SettingsCardKey.HOME_LAUNCHER)) {
        item(key = "home_launcher_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.52f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_launcher_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, tint = accent.primary, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = "التشغيل كشاشة رئيسية بديلة للسيارة",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = textColors.heading
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(accent.primary.copy(alpha = 0.20f))
                )
                Text(
                    text = if (isDefaultLauncher) {
                        "الحالة الحالية: هذا التطبيق معيّن الآن كالشاشة الرئيسية الافتراضية. يمكنك العودة للشاشة الأصلية في أي وقت."
                    } else {
                        "يمكنك تعيين car-launcher كواجهة رئيسية عند الضغط على زر الهوم في شاشة السيارة، والعودة للشاشة الأصلية بضغطة زر."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isDefaultLauncher) accent.primary else textColors.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { LauncherUtils.openHomeLauncherSettings(context) }
                            .testTag("set_default_launcher_button"),
                        color = accent.primary,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = "تعيين كشاشة رئيسية", tint = ObsidianBlack, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDefaultLauncher) "تغيير الشاشة الافتراضية" else "تعيين كشاشة رئيسية",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = ObsidianBlack
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { LauncherUtils.returnToStockHomeLauncher(context) }
                            .testTag("return_stock_launcher_button"),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = "العودة للشاشة الأصلية", tint = accent.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "العودة للشاشة الأصلية",
                                style = MaterialTheme.typography.labelLarge,
                                color = textColors.primary
                            )
                        }
                    }
                }
            }
        }
        }
        } // end HOME_LAUNCHER

        // TAB 6: Fast JSON Backup & Restore
        if (showCard(SettingsCardKey.BACKUP_RESTORE)) {
        item(key = "backup_restore_card") {
            BackupRestoreSettingsCard(
                backupState = backupRestoreState,
                cardGlassColor = cardGlassColor,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup
            )
        }
        } // end BACKUP_RESTORE

        // TAB 6: In-App Auto-Updater (one-tap download & install)
        if (showCard(SettingsCardKey.APP_UPDATES)) {
        item(key = "app_update_card") {
            AppUpdateCard(
                cardGlassColor = cardGlassColor,
                updateState = appUpdateState,
                installUiState = apkInstallState,
                onCheckAndInstallOneTap = onCheckAndInstallOneTap,
                onCheckOnly = onCheckUpdatesOnly,
                onDirectDownloadAndInstall = onDirectDownloadUpdate,
                onInstallViaFallback = onInstallUpdateFallback
            )
        }
        } // end APP_UPDATES

        // TAB 6: Interactive App Guide & All-Tabs Inquiry (?) Icon
        if (showCard(SettingsCardKey.INTERACTIVE_GUIDE)) {
        item(key = "interactive_guide_card") {
            com.example.ui.components.InteractiveGuideSettingsCard(
                helpInquiryBadgeEnabled = settings.helpInquiryBadgeEnabled,
                cardGlassColor = cardGlassColor,
                onToggleHelpInquiryBadge = onToggleHelpInquiryBadge,
                onStartFullInteractiveTour = onStartFullInteractiveTour,
                onOpenTapExplainMode = onOpenTapExplainMode,
                onOpenGuideAtStep = onOpenGuideAtStep
            )
        }
        } // end INTERACTIVE_GUIDE

        // TAB 1: OBD-II Multi-Adapter Connection (Auto-Connect)
        if (showCard(SettingsCardKey.OBD2_CONNECTION)) {
        item(key = "obd2_connection_card") {
            Obd2ConnectionCard(
                settings = settings,
                obdSnapshot = obdSnapshot,
                onToggleAutoConnect = onToggleObdAutoConnect,
                onSelectAdapterType = onSelectObdAdapterType,
                onOpenDevicePicker = onOpenObdDevicePicker,
                onAutoConnectNow = onAutoConnectObdNow,
                onDisconnect = onDisconnectObd,
                gearboxDiagnosticState = gearboxDiagnosticState,
                onDiagnoseGearboxTemp = onDiagnoseGearboxTemp,
                rawObdSpeedKmhProvider = rawObdSpeedKmhProvider,
                calibratedSpeedKmhProvider = calibratedSpeedKmhProvider,
                onSpeedCalibrationPercentChange = onSpeedCalibrationPercentChange,
                onSpeedCalibrationOffsetChange = onSpeedCalibrationOffsetChange,
                onResetSpeedCalibration = onResetSpeedCalibration,
                effectiveHeadlightsOn = effectiveHeadlightsOn,
                activeHeadlightsSourceAr = activeHeadlightsSourceAr,
                activeTurnSignalSourceAr = activeTurnSignalSourceAr,
                bcmDiagnosticState = bcmDiagnosticState,
                onDiagnoseBcmLights = onDiagnoseBcmLights,
                onSelectLightSourceMode = onSelectLightSourceMode,
                onToggleObdTurnSignalSync = onToggleObdTurnSignalSync,
                onToggleCanbusListener = onToggleCanbusListener,
                tpmsDiscoveryState = tpmsDiscoveryState,
                onDiscoverAndBindTpms = onDiscoverAndBindTpms,
                onSelectNextTpmsCandidate = onSelectNextTpmsCandidate,
                onClearBoundTpms = onClearBoundTpms,
                onQuickTestTpms220210 = onQuickTestTpms220210
            )
        }
        } // end OBD2_CONNECTION

        // TAB 4: Screen Dimensions, Top Bar Alignment/Size/Auto Mode & All-Screen Adaptation
        if (showCard(SettingsCardKey.SCREEN_DIMENSIONS)) {
        item(key = "screen_dimensions_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("screen_dimensions_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AspectRatio, contentDescription = null, tint = accent.primary, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = "أبعاد الشاشة وأيقونات الشريط العلوي",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = textColors.heading
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(accent.primary.copy(alpha = 0.20f))
                )

                ScreenDimensionsControlsBody(
                    settings = settings,
                    metrics = screenMetrics,
                    onSelectMode = onSelectScreenMode,
                    onToggleAutoScale = onToggleAutoUiScale,
                    onManualScaleChange = onManualUiScaleChange,
                    onCarSplitChange = onCarSplitRatioChange,
                    onMarginChange = onScreenMarginChange,
                    onLeftDockSafePaddingChange = onLeftDockSafePaddingChange,
                    onToggleTopBarAutoMode = onToggleTopBarAutoMode,
                    onSelectTopBarAlignment = onSelectTopBarAlignment,
                    onTopBarScaleChange = onTopBarScaleChange,
                    onResetAuto = onResetScreenDimensionsAuto
                )
            }
        }
        }
        } // end SCREEN_DIMENSIONS

        // TAB 4: Easy Tab & Icon Management + Quick Navigation
        if (showCard(SettingsCardKey.LAYOUT_EDITOR)) {
        item(key = "settings_layout_editor_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_layout_editor_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, tint = accent.primary, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = "تعديل التبويبات والأيقونات والتنقل السهل",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = textColors.heading
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(accent.primary.copy(alpha = 0.20f))
                )

                CockpitLayoutEditorContent(
                    settings = settings,
                    isEditLayoutMode = isEditLayoutMode,
                    onToggleEditLayoutMode = onToggleEditLayoutMode,
                    onSetDockTabVisible = onSetDockTabVisible,
                    onMoveDockTab = onMoveDockTab,
                    onSetHomeWidgetVisible = onSetHomeWidgetVisible,
                    onMoveHomeMiddleWidget = onMoveHomeMiddleWidget,
                    onMoveHomeBottomTile = onMoveHomeBottomTile,
                    onSetTopIconVisible = onSetTopIconVisible,
                    onMoveTopIcon = onMoveTopIcon,
                    onNavigate = onNavigate,
                    onResetLayout = onResetLayoutToDefault
                )
            }
        }
        }
        } // end LAYOUT_EDITOR

        // TAB 2 -> SubTab 1 (or All): 15 Full UI + Icon + Shape Themes (independent from background photos)
        if (showCard(SettingsCardKey.THEMES_PRESETS)) {
            item(key = "themes_presets_header") {
                Surface(
                    color = cardGlassColor,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, CockpitOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("themes_presets_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionHeaderWithSave(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "ثيمات كاملة بأشكال وتبويبات وأيقونات مختلفة (${ReadyThemePresets.presets.size} ثيماً)",
                            saveTag = "save_themes_button",
                            toastText = "تم حفظ الثيم المختار ✓"
                        )
                        Text(
                            text = "يغيّر شكل التبويبات وحزمة الأيقونات والعداد والألوان والخط بالكامل — دون تغيير صورة الخلفية:",
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.secondary
                        )
                    }
                }
            }

            items(ReadyThemePresets.presets, key = { "preset_${it.id}" }) { preset ->
                val active = preset.uiStylePreset == settings.uiStylePreset &&
                    preset.accent == settings.accentTheme &&
                    preset.speedometerStyle == settings.speedometerStyle &&
                    preset.hudBackgroundStyle == settings.hudBackgroundStyle
                val presetCardShape = preset.uiStylePreset.cardShape(compact = false)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 76.dp)
                        .clip(presetCardShape)
                        .clickable { onApplyReadyThemePreset(preset) }
                        .testTag("preset_${preset.id}"),
                    color = if (active) preset.accent.primarySoft else CockpitCardElevated,
                    shape = presetCardShape,
                    border = BorderStroke(
                        if (active) 1.8.dp else preset.uiStylePreset.borderWidthDp.dp,
                        if (active) preset.accent.primary else preset.accent.primary.copy(alpha = 0.28f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .themeSurfaceDecorator(
                                mode = preset.uiStylePreset.surfaceDecoratorMode,
                                highlightColor = preset.accent.primary,
                                isActive = active
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            ThemeUiStyleMiniPreview(preset = preset)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = preset.titleAr,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = fontFamilyForPreset(preset.fontFamilyPreset)
                                    ),
                                    color = textColors.heading
                                )
                                Text(
                                    text = "${preset.subtitleAr} • ${preset.uiStylePreset.shapeMode.labelAr}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textColors.secondary
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            preset.tabColors.take(3).forEach { c ->
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                )
                            }
                            if (active) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.Rounded.Check, contentDescription = "مفعل", tint = preset.accent.primary)
                            }
                        }
                    }
                }
            }
        }

        // TAB 3: Unified Color Customization for ALL 15 Themes + Top / Middle / Bottom Bars Together
        if (showCard(SettingsCardKey.UNIFIED_THEME_COLORS)) {
            item(key = "unified_theme_colors_card") {
                UnifiedThemeAndBarsColorCard(
                    settings = settings,
                    cardGlassColor = cardGlassColor,
                    onSetCustomAccentColor = onSetCustomAccentColor,
                    onSetTopIconsColor = onSetTopIconsColor,
                    onSetMiddleIconsColor = onSetMiddleIconsColor,
                    onSetBottomBarUnifiedColor = onSetBottomBarUnifiedColor,
                    onSetUnifiedAllColors = onSetUnifiedAllColors,
                    onResetCustomColorsToDefault = onResetCustomColorsToDefault
                )
            }
        }

        // TAB 4: Unified Icon & Tab Size Controls for ALL 15 Themes (Top / Middle / Bottom Bars + All Together)
        if (showCard(SettingsCardKey.UNIFIED_BARS_SIZE)) {
            item(key = "unified_bars_size_card") {
                UnifiedBarsIconAndTabSizeCard(
                    settings = settings,
                    cardGlassColor = cardGlassColor,
                    onTopBarScaleChange = onTopBarScaleChange,
                    onMiddleBarScaleChange = onMiddleBarScaleChange,
                    onBottomBarScaleChange = onBottomBarScaleChange,
                    onAllBarsScaleChange = onAllBarsScaleChange,
                    onResetBarsScaleToDefault = onResetBarsScaleToDefault
                )
            }
        }

        // TAB 2 -> SubTab 2 (or All): Independent 15 Background Photos Switcher
        if (showCard(SettingsCardKey.BACKGROUND_SCENES)) {
            item(key = "background_scenes_header") {
                Surface(
                    color = cardGlassColor,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("background_scenes_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionHeaderWithSave(
                            icon = Icons.Rounded.Wallpaper,
                            title = "صور الخلفية فقط (${CockpitBackgroundScene.entries.size} صورة متنوعة)",
                            saveTag = "save_background_scene_button",
                            toastText = "تم حفظ صورة الخلفية ✓"
                        )
                        Text(
                            text = "تغيّر صورة الخلفية فقط دون تغيير شكل التبويبات أو الأيقونات أو الألوان أو العداد:",
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.secondary
                        )
                    }
                }
            }

            itemsIndexed(sceneRows, key = { idx, _ -> "scene_row_$idx" }) { _, rowScenes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowScenes.forEach { scene ->
                        val selected = scene == settings.backgroundScene
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectBackgroundScene(scene) }
                                .testTag("scene_option_${scene.id}"),
                            color = if (selected) accent.primarySoft else CockpitCardElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent.primary else CockpitOutline)
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    ScenicBackgroundCanvas(
                                        scene = scene,
                                        subtleScrimAlpha = 0.05f,
                                        isThumbnail = true
                                    )
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(accent.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "مختارة",
                                                tint = ObsidianBlack,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = scene.titleAr,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) accent.primary else textColors.heading,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    repeat(3 - rowScenes.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // TAB 2: Auto Day/Night Mode by Sunrise & Maghrib
        if (showCard(SettingsCardKey.AUTO_DAY_NIGHT)) {
        item(key = "auto_day_night_card") {
            AutoDayNightSettingsCard(
                settings = settings,
                isNightTimeNow = isNightTimeNow,
                sunriseTextAr = sunriseTextAr,
                maghribTextAr = maghribTextAr,
                nextTransitionLabelAr = nextSolarTransitionLabelAr,
                cardGlassColor = cardGlassColor,
                onToggleEnabled = onToggleAutoDayNight,
                onDayBrightnessChange = onSolarDayBrightnessChange,
                onNightBrightnessChange = onSolarNightBrightnessChange,
                onNightEyeComfortChange = onAutoNightEyeComfortChange,
                onToggleSwitchBackground = onToggleAutoDayNightSwitchBg,
                onSelectDayScene = onSelectAutoDayScene,
                onSelectNightScene = onSelectAutoNightScene
            )
        }
        } // end AUTO_DAY_NIGHT

        // TAB 3: Typography, Boldness & Font Color Customization
        if (showCard(SettingsCardKey.TYPOGRAPHY)) {
        item(key = "typography_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("typography_customization_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeaderWithSave(
                    icon = Icons.Rounded.TextFormat,
                    title = "الخطوط ووضوح العناوين وتلوين الخط",
                    saveTag = "save_typography_button",
                    toastText = "تم حفظ إعدادات الخطوط والألوان ✓"
                )

                Text("نوع الخط:", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CockpitFontFamilyPreset.entries.forEach { preset ->
                        val active = preset == settings.fontFamilyPreset
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectFontFamily(preset) }
                                .testTag("font_family_${preset.id}"),
                            color = if (active) accent.primary else CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.labelAr,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = fontFamilyForPreset(preset),
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (active) ObsidianBlack else textColors.primary
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.FormatSize, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "حجم الخطوط والعناوين: ${(settings.fontScaleMultiplier * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = textColors.primary
                    )
                }
                Slider(
                    value = settings.fontScaleMultiplier.coerceIn(0.95f, 1.40f),
                    onValueChange = onFontScaleChange,
                    valueRange = 0.95f..1.40f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_font_scale_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("تعريض الخط وتوضيح التفاصيل", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                        Text("يجعل عناوين التبويبات والأزرار أسمك وأوضح أثناء القيادة", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                    }
                    Switch(
                        checked = settings.boldTextEnabled,
                        onCheckedChange = onToggleBoldText,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBlack,
                            checkedTrackColor = accent.primary
                        ),
                        modifier = Modifier.testTag("settings_bold_text_switch")
                    )
                }

                Text("لون الكتابات والعناوين:", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CockpitTextColorPreset.entries.forEach { preset ->
                        val active = preset == settings.fontColorPreset
                        val previewColor = if (preset == CockpitTextColorPreset.THEME_HARMONY) accent.primary else preset.swatchColor
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectFontColor(preset) }
                                .padding(4.dp)
                                .testTag("font_color_${preset.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(previewColor),
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(Icons.Rounded.Check, contentDescription = "مختار", tint = ObsidianBlack)
                                }
                            }
                            Text(
                                text = preset.labelAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) accent.primary else textColors.secondary
                            )
                        }
                    }
                }
            }
        }
        }
        } // end TYPOGRAPHY

        // TAB 3: Customize Colors of All Tabs
        if (showCard(SettingsCardKey.TAB_COLORS)) {
        item(key = "tab_colors_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeaderWithSave(
                    icon = Icons.Rounded.Tab,
                    title = "تعديل ألوان جميع التبويبات",
                    saveTag = "save_tab_colors_button",
                    toastText = "تم حفظ ألوان التبويبات ✓"
                )

                Text("اختر تبويباً لتعديل لونه أو وحّد لون الجميع:", style = MaterialTheme.typography.bodyMedium, color = textColors.secondary)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    editableTabs.forEach { (dest, label) ->
                        val isEditing = dest.route == selectedTabRoute
                        val currentTabColor = settings.tabColors.colorForRoute(dest.route)
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedTabRoute = dest.route }
                                .testTag("edit_tab_${dest.route}"),
                            color = if (isEditing) currentTabColor.copy(alpha = 0.22f) else CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (isEditing) currentTabColor else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(currentTabColor)
                                )
                                Text(label, style = MaterialTheme.typography.labelLarge, color = textColors.primary)
                            }
                        }
                    }
                }

                Text("لون التبويب المحدد:", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TabColorSwatches.swatches.forEach { swatch ->
                        val active = settings.tabColors.colorForRoute(selectedTabRoute) == swatch.color
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSetTabColor(selectedTabRoute, swatch.color) }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(swatch.color),
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = ObsidianBlack)
                                }
                            }
                            Text(swatch.nameAr, style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                        }
                    }
                }

                Text("توحيد لون جميع التبويبات معاً:", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TabColorSwatches.swatches.forEach { swatch ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSetAllTabsColor(swatch.color) },
                            color = CockpitCardElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, swatch.color.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatch.color)
                                )
                                Text(swatch.nameAr, style = MaterialTheme.typography.labelSmall, color = textColors.primary)
                            }
                        }
                    }
                }
            }
        }
        }
        } // end TAB_COLORS

        // TAB 3: Transparency & HUD/Tab Glass Backgrounds
        if (showCard(SettingsCardKey.TRANSPARENCY_EYE_COMFORT)) {
        item(key = "transparency_card") {
        val combinedAlpha = ((settings.hudBackgroundAlpha + settings.tabBackgroundAlpha) / 2f).coerceIn(0.05f, 0.85f)
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("transparency_and_backgrounds_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeaderWithSave(
                    icon = Icons.Rounded.Layers,
                    title = "شفافية الكل وخلفيات العداد والأيقونات",
                    saveTag = "save_transparency_button",
                    toastText = "تم حفظ الشفافية والخلفيات ✓"
                )

                Text(
                    text = "تعديل الشفافية للكل معاً: ${(combinedAlpha * 100).toInt()}% (قيمة أقل = شفافية أعلى للخلفية)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColors.secondary
                )
                Slider(
                    value = combinedAlpha,
                    onValueChange = onAllTransparencyChange,
                    valueRange = 0.05f..0.85f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_all_transparency_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "شفاف جداً" to 0.14f,
                        "زجاجي متوازن" to 0.28f,
                        "واضح متوسط" to 0.48f
                    ).forEach { (label, presetAlpha) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAllTransparencyChange(presetAlpha) },
                            color = CockpitCardElevated.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f))
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(label, style = MaterialTheme.typography.labelLarge, color = textColors.primary)
                            }
                        }
                    }
                }

                Text(
                    text = "شفافية العداد والأيقونات والشريط العلوي: ${(settings.hudBackgroundAlpha * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
                Slider(
                    value = settings.hudBackgroundAlpha.coerceIn(0.05f, 0.85f),
                    onValueChange = onHudBackgroundAlphaChange,
                    valueRange = 0.05f..0.85f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_hud_transparency_slider")
                )

                Text(
                    text = "شفافية التبويبات السفلية: ${(settings.tabBackgroundAlpha * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
                Slider(
                    value = settings.tabBackgroundAlpha.coerceIn(0.05f, 0.88f),
                    onValueChange = onTabBackgroundAlphaChange,
                    valueRange = 0.05f..0.88f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_tab_transparency_slider")
                )

                Text("لون ونمط الخلفية الزجاجية:", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudBackgroundStyle.entries.forEach { bgStyle ->
                        val active = bgStyle == settings.hudBackgroundStyle
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onHudBackgroundStyleChange(bgStyle) }
                                .testTag("settings_hud_bg_${bgStyle.id}"),
                            color = if (active) accent.primarySoft else bgStyle.swatchColor.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (active) accent.primary else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(if (bgStyle == HudBackgroundStyle.THEME_HARMONY) accent.primary else bgStyle.swatchColor)
                                )
                                Text(bgStyle.labelAr, style = MaterialTheme.typography.labelLarge, color = textColors.primary)
                            }
                        }
                    }
                }
            }
        }
        }
        } // end TRANSPARENCY_EYE_COMFORT

        // TAB 3: General Accent Theme
        if (showCard(SettingsCardKey.ACCENT_THEME)) {
        item(key = "accent_theme_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeaderWithSave(
                    icon = Icons.Rounded.ColorLens,
                    title = "لون الإضاءة العامة للتطبيق",
                    saveTag = "save_accent_theme_button",
                    toastText = "تم حفظ لون الإضاءة ✓"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CockpitAccentTheme.entries.forEach { theme ->
                        val active = theme == settings.accentTheme
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectAccentTheme(theme) }
                                .testTag("theme_option_${theme.id}"),
                            color = if (active) theme.primarySoft else CockpitCardElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (active) theme.primary else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(theme.primary)
                                )
                                Text(theme.titleAr, style = MaterialTheme.typography.labelLarge, color = textColors.primary)
                            }
                        }
                    }
                }
            }
        }
        }
        } // end ACCENT_THEME

        // TAB 5: Weather Icon Style & Full-Screen Atmospheric Effects
        if (showCard(SettingsCardKey.WEATHER_VISUALS)) {
        item(key = "weather_visuals_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.42f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("weather_visuals_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeaderWithSave(
                    icon = Icons.Rounded.WbSunny,
                    title = "أشكال أيقونة الطقس ومؤثرات الشاشة",
                    saveTag = "save_weather_visuals_button",
                    toastText = "تم حفظ شكل ومؤثرات الطقس ✓"
                )

                Text(
                    text = "شكل أيقونة الطقس والحرارة (${WeatherIconStyle.entries.size} أشكال):",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
                WeatherIconStyle.entries.forEach { style ->
                    val active = style == settings.weatherIconStyle
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectWeatherIconStyle(style) }
                            .testTag("weather_icon_style_${style.id}"),
                        color = if (active) accent.primarySoft else CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(style.titleAr, style = MaterialTheme.typography.titleMedium, color = textColors.heading)
                                Text(style.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = textColors.secondary)
                            }
                            if (active) {
                                Icon(Icons.Rounded.Check, contentDescription = "مختار", tint = accent.primary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "مؤثرات الطقس المرئية على كامل الشاشة (مطر، غيوم، غبار):",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
                WeatherScreenEffectStyle.entries.forEach { effect ->
                    val active = effect == settings.weatherScreenEffectStyle
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectWeatherScreenEffectStyle(effect) }
                            .testTag("weather_effect_style_${effect.id}"),
                        color = if (active) accent.primarySoft else CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(effect.titleAr, style = MaterialTheme.typography.titleMedium, color = textColors.heading)
                                Text(effect.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = textColors.secondary)
                            }
                            if (active) {
                                Icon(Icons.Rounded.Check, contentDescription = "مختار", tint = accent.primary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "تجربة ومعاينة الأجواء على الشاشة:",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeatherEffectPreviewMode.entries.forEach { mode ->
                        val active = mode == settings.weatherEffectPreviewMode
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectWeatherEffectPreviewMode(mode) }
                                .testTag("weather_preview_mode_${mode.id}"),
                            color = if (active) accent.primarySoft else CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (active) accent.primary else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (active) {
                                    Icon(Icons.Rounded.Check, contentDescription = "مختار", tint = accent.primary, modifier = Modifier.size(16.dp))
                                }
                                Text(mode.labelAr, style = MaterialTheme.typography.labelLarge, color = textColors.primary)
                            }
                        }
                    }
                }
            }
        }
        }
        } // end WEATHER_VISUALS

        // TAB 5: Speedometer Style & Size + Compass Size + Trip Scale
        if (showCard(SettingsCardKey.SPEEDOMETER)) {
        item(key = "speedometer_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeaderWithSave(
                    icon = Icons.Rounded.Speed,
                    title = "حجم ونمط عداد السرعة والبوصلة",
                    saveTag = "save_speedometer_settings_button",
                    toastText = "تم حفظ إعدادات العدادات ✓"
                )

                Text("الحجم المرن لعداد السرعة: ${(settings.speedometerCustomScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                Slider(
                    value = settings.speedometerCustomScale.coerceIn(0.40f, 5.00f),
                    onValueChange = onSpeedometerCustomScaleChange,
                    valueRange = 0.40f..5.00f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_speed_custom_scale_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpeedometerSize.entries.forEach { sizeOpt ->
                        val selected = sizeOpt == settings.speedometerSize
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectSpeedometerSize(sizeOpt) }
                                .testTag("speed_size_${sizeOpt.id}"),
                            color = if (selected) accent.primary else CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) accent.primary else CockpitOutline)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = sizeOpt.labelAr,
                                    color = if (selected) ObsidianBlack else textColors.primary,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                Text("نمط العداد (${SpeedometerStyle.entries.size} أشكال احترافية):", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                SpeedometerStyle.entries.forEach { style ->
                    val active = style == settings.speedometerStyle
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSpeedometerStyle(style) }
                            .testTag("speed_style_${style.id}"),
                        color = if (active) accent.primarySoft else CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(style.titleAr, style = MaterialTheme.typography.titleMedium, color = textColors.heading)
                                Text(style.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = textColors.secondary)
                            }
                            if (active) {
                                Icon(Icons.Rounded.Check, contentDescription = "مختار", tint = accent.primary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text("لون شريط عداد السرعة:", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpeedometerBarColorPreset.entries.forEach { preset ->
                        val active = preset == settings.speedometerBarColorPreset
                        val swatchColor = preset.resolveColor(accent.primary)
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectSpeedometerBarColor(preset) }
                                .testTag("settings_speed_bar_color_${preset.id}"),
                            color = if (active) swatchColor.copy(alpha = 0.22f) else CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (active) swatchColor else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                )
                                Text(preset.labelAr, style = MaterialTheme.typography.labelLarge, color = textColors.primary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "حجم البوصلة المباشرة: ${(settings.compassCustomScale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = textColors.primary
                    )
                }
                Slider(
                    value = settings.compassCustomScale.coerceIn(0.70f, 1.65f),
                    onValueChange = onCompassScaleChange,
                    valueRange = 0.70f..1.65f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_compass_scale_slider")
                )

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Route, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "حجم عداد الرحلات: ${(settings.tripCustomScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = textColors.primary
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onResetAllTrips),
                        color = accent.primarySoft,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = accent.primary, modifier = Modifier.size(16.dp))
                            Text("تصفير الرحلات", style = MaterialTheme.typography.labelSmall, color = accent.primary)
                        }
                    }
                }
                Slider(
                    value = settings.tripCustomScale.coerceIn(0.75f, 1.55f),
                    onValueChange = onTripScaleChange,
                    valueRange = 0.75f..1.55f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_trip_scale_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("حساب عداد الرحلات في الخلفية", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                        Text("يستمر بحساب المسافة والوقت تلقائياً حتى عند تصغير التطبيق أو إغلاقه", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                    }
                    Switch(
                        checked = settings.tripBackgroundTrackingEnabled,
                        onCheckedChange = onToggleTripBackgroundTracking,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBlack,
                            checkedTrackColor = accent.primary
                        ),
                        modifier = Modifier.testTag("settings_trip_bg_tracking_switch")
                    )
                }
            }
        }
        }
        } // end SPEEDOMETER

        // TAB 5: GPS Speed Limit Alert, 10s Alarm / 30s Banner & Tire Units
        if (showCard(SettingsCardKey.ALERTS_UNITS)) {
        item(key = "alerts_units_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeaderWithSave(
                    icon = Icons.Rounded.Brightness4,
                    title = "تنبيه السرعة GPS والمنبه وراحة العين",
                    saveTag = "save_alerts_and_units_button",
                    toastText = "تم حفظ إعدادات التنبيه والوحدات ✓"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("نطاق السرعة التلقائي من GPS الشارع", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                        Text("يقرأ سرعة الطريق واسم الشارع تلقائياً عند دخوله", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                    }
                    Switch(
                        checked = settings.gpsAutoSpeedLimit,
                        onCheckedChange = onToggleGpsAutoSpeedLimit,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBlack,
                            checkedTrackColor = accent.primary
                        ),
                        modifier = Modifier.testTag("settings_gps_auto_speed_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                        Column {
                            Text("تفعيل تنبيهات تجاوز سرعة الشارع", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                            Text("إظهار التنبيه المرئي والمنبه عند تخطي سرعة الشارع — يمكنك إلغاء الخاصية بالكامل من هنا", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                        }
                    }
                    Switch(
                        checked = settings.overspeedAlertEnabled,
                        onCheckedChange = onToggleOverspeedAlert,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBlack,
                            checkedTrackColor = accent.primary
                        ),
                        modifier = Modifier.testTag("settings_overspeed_alert_enabled_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (settings.overspeedAlertEnabled) accent.primary else textColors.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                "منبه صوتي (5 ثوانٍ) عند تجاوز السرعة فقط",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (settings.overspeedAlertEnabled) textColors.heading else textColors.secondary
                            )
                            Text("إشعار دخول الشارع يظهر بصمت بدون نغمة تنبيه، والتنبيه الصوتي مخصص للسرعة فقط", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                        }
                    }
                    Switch(
                        checked = settings.speedAlertSoundEnabled,
                        onCheckedChange = onToggleSpeedAlertSound,
                        enabled = settings.overspeedAlertEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBlack,
                            checkedTrackColor = accent.primary
                        ),
                        modifier = Modifier.testTag("settings_alert_sound_switch")
                    )
                }

                Text(
                    text = "تعتيم ليلي دافئ (تقليل الضوء الأزرق): ${(settings.eyeComfortLevel * 200).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColors.secondary
                )
                Slider(
                    value = settings.eyeComfortLevel,
                    onValueChange = onEyeComfortChange,
                    valueRange = 0f..0.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    )
                )

                Text(
                    text = "الحد اليدوي / الافتراضي لتجاوز السرعة: ${settings.speedLimitKmh} كم/س",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColors.secondary
                )
                Slider(
                    value = settings.speedLimitKmh.toFloat(),
                    onValueChange = { onSpeedLimitChange(it.toInt()) },
                    valueRange = 40f..180f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    )
                )

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("وحدة قياس ضغط الإطارات", style = MaterialTheme.typography.titleMedium, color = textColors.heading)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TirePressureUnit.entries.forEach { unit ->
                            val selected = unit == settings.tirePressureUnit
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPressureUnitChange(unit) },
                                color = if (selected) accent.primary else CockpitCardElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) accent.primary else CockpitOutline)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unit.label,
                                        color = if (selected) ObsidianBlack else textColors.primary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
        } // end ALERTS_UNITS

        // TAB 5: Official Vehicle Documents & Travel Rest Reminder
        if (showCard(SettingsCardKey.TRAVEL_DOCUMENTS)) {
        item(key = "travel_documents_card") {
            TravelRestAndDocumentsSettingsCard(
                settings = settings,
                cardGlassColor = cardGlassColor,
                onToggleTravelRest = onToggleTravelRest,
                onSelectTravelRestInterval = onSelectTravelRestInterval,
                onSaveVehicleDocument = onSaveVehicleDocument
            )
        }
        } // end TRAVEL_DOCUMENTS

        // TAB 5: Engine / Gearbox Temp & Tire Pressure Safety Alerts
        if (showCard(SettingsCardKey.SAFETY_THRESHOLDS)) {
        item(key = "safety_thresholds_card") {
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.42f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("safety_alerts_thresholds_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SectionHeaderWithSave(
                    icon = Icons.Rounded.Warning,
                    title = "تنبيهات حرارة المكينة والقير وضغط الإطارات",
                    saveTag = "save_safety_thresholds_button",
                    toastText = "تم حفظ حدود التنبيه والأمان ✓"
                )

                Text(
                    text = "تنبهات الحرارة والسرعة لمدة 5 ثوانٍ، بينما تنبيه ضغط الإطارات يستمر بالصوت والشاشة حتى الإغلاق اليدوي.",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )

                // Engine Temp Threshold Control
                AlertThresholdStepperControl(
                    icon = Icons.Rounded.Thermostat,
                    title = "تحذير حرارة المكينة",
                    subtitle = "تنبيه 5 ثوانٍ عند وصول الحرارة إلى ${settings.engineTempWarningC}°C",
                    valueText = "${settings.engineTempWarningC}°C",
                    value = settings.engineTempWarningC.toFloat(),
                    valueRange = 85f..125f,
                    accentColor = if (settings.engineTempWarningC <= 105) accent.primary else StatusCritical,
                    sliderTag = "settings_engine_temp_warn_slider",
                    minusTag = "settings_engine_temp_warn_minus",
                    plusTag = "settings_engine_temp_warn_plus",
                    onDecrement = { onEngineTempWarningChange((settings.engineTempWarningC - 1).coerceIn(85, 125)) },
                    onIncrement = { onEngineTempWarningChange((settings.engineTempWarningC + 1).coerceIn(85, 125)) },
                    onValueChange = { onEngineTempWarningChange(it.roundToInt().coerceIn(85, 125)) }
                )

                // Gearbox Temp Threshold Control
                AlertThresholdStepperControl(
                    icon = Icons.Rounded.Thermostat,
                    title = "تحذير حرارة القير",
                    subtitle = "تنبيه 5 ثوانٍ عند وصول حرارة القير إلى ${settings.gearboxTempWarningC}°C",
                    valueText = "${settings.gearboxTempWarningC}°C",
                    value = settings.gearboxTempWarningC.toFloat(),
                    valueRange = 85f..125f,
                    accentColor = if (settings.gearboxTempWarningC <= 105) accent.primary else StatusCritical,
                    sliderTag = "settings_gearbox_temp_warn_slider",
                    minusTag = "settings_gearbox_temp_warn_minus",
                    plusTag = "settings_gearbox_temp_warn_plus",
                    onDecrement = { onGearboxTempWarningChange((settings.gearboxTempWarningC - 1).coerceIn(85, 125)) },
                    onIncrement = { onGearboxTempWarningChange((settings.gearboxTempWarningC + 1).coerceIn(85, 125)) },
                    onValueChange = { onGearboxTempWarningChange(it.roundToInt().coerceIn(85, 125)) }
                )

                // Tire Pressure Alert Threshold Control
                AlertThresholdStepperControl(
                    icon = Icons.Rounded.TireRepair,
                    title = "تحذير انخفاض ضغط الإطارات",
                    subtitle = "المسموح 30+ PSI • ينبه عند ${settings.tirePressureAlertPsi} PSI فأقل (يستمر حتى الإغلاق اليدوي)",
                    valueText = "${settings.tirePressureAlertPsi} PSI",
                    value = settings.tirePressureAlertPsi.toFloat(),
                    valueRange = 20f..29f,
                    accentColor = StatusCritical,
                    sliderTag = "settings_tire_alert_psi_slider",
                    minusTag = "settings_tire_alert_psi_minus",
                    plusTag = "settings_tire_alert_psi_plus",
                    onDecrement = { onTirePressureAlertPsiChange((settings.tirePressureAlertPsi - 1).coerceIn(20, 29)) },
                    onIncrement = { onTirePressureAlertPsiChange((settings.tirePressureAlertPsi + 1).coerceIn(20, 29)) },
                    onValueChange = { onTirePressureAlertPsiChange(it.roundToInt().coerceIn(20, 29)) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onEngineTempWarningChange(105)
                                onGearboxTempWarningChange(105)
                                onTirePressureAlertPsiChange(25)
                                Toast.makeText(context, "تم ضبط القيم الموصى بها (105°C / 25 PSI) ✓", Toast.LENGTH_SHORT).show()
                            }
                            .testTag("settings_reset_safety_thresholds_button"),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.55f))
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                            Text(
                                text = "الافتراضي (105°C / 25 PSI)",
                                style = MaterialTheme.typography.labelLarge,
                                color = StatusOptimal
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleTireTest)
                            .testTag("settings_test_tire_alert_button"),
                        color = StatusCritical.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.65f))
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                            Text(
                                text = "اختبار تنبيه الإطارات",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = StatusCritical
                            )
                        }
                    }
                }
            }
        }
        }
        } // end SAFETY_THRESHOLDS
        } // end LazyColumn
    } // end root Column

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = CockpitCard,
            titleContentColor = textColors.heading,
            textContentColor = textColors.secondary,
            title = { Text("تعديل اسم السيارة", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftVehicleName,
                        onValueChange = { draftVehicleName = it },
                        singleLine = true,
                        label = { Text("اسم السيارة") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent.primary,
                            unfocusedBorderColor = CockpitOutline,
                            focusedTextColor = textColors.primary,
                            unfocusedTextColor = textColors.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = { draftVehicleName = "هافال H9 بلاك إيديشن" }) {
                        Text("استعادة الافتراضي", color = accent.primary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateVehicleName(draftVehicleName)
                        Toast.makeText(context, "تم حفظ اسم السيارة ✓", Toast.LENGTH_SHORT).show()
                        showEditNameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = ObsidianBlack
                    )
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "حفظ", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("إلغاء", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun AlertThresholdStepperControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    sliderTag: String,
    minusTag: String,
    plusTag: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onValueChange: (Float) -> Unit
) {
    val textColors = LocalCockpitTextColors.current
    Surface(
        color = CockpitCardElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onDecrement)
                            .testTag(minusTag),
                        color = CockpitCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Remove, contentDescription = "إنقاص $title", tint = textColors.primary)
                        }
                    }
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = accentColor
                    )
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onIncrement)
                            .testTag(plusTag),
                        color = CockpitCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "زيادة $title", tint = textColors.primary)
                        }
                    }
                }
            }

            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = CockpitOutline
                ),
                modifier = Modifier.testTag(sliderTag)
            )
        }
    }
}

@Composable
private fun SettingsTopicSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    showTopDivider: Boolean = true,
    tag: String
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (showTopDivider) 14.dp else 4.dp, bottom = 2.dp)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showTopDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.primary.copy(alpha = 0.85f),
                                accent.primary.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.primary.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = accent.primary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColors.secondary
                )
            }
        }
    }
}

@Composable
private fun SectionHeaderWithSave(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    saveTag: String,
    toastText: String
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = textColors.heading
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
                    }
                    .testTag(saveTag),
                color = accent.primary,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "حفظ", tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                    Text(
                        text = "حفظ",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ObsidianBlack
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(accent.primary.copy(alpha = 0.20f))
        )
    }
}

@Composable
private fun ThemeUiStyleMiniPreview(preset: ReadyThemePreset) {
    val style = preset.uiStylePreset
    val glassBg = resolveHudGlassColor(
        style = preset.hudBackgroundStyle,
        accent = preset.accent,
        alpha = (preset.hudBackgroundAlpha + 0.36f).coerceIn(0.45f, 0.90f)
    )
    val outerShape = if (style.dockBarMode == DockBarMode.CONNECTED_ANDROID_LINE) {
        RoundedCornerShape(22.dp)
    } else if (style.isConnectedAndroidBar) {
        RoundedCornerShape(14.dp)
    } else {
        style.cardShape(compact = true)
    }

    if (style.isConnectedAndroidBar) {
        val sampleRoutes = listOf(
            "navigation" to style.iconSet.navigation,
            "phone" to style.iconSet.phone,
            "apps" to style.iconSet.apps
        )
        Surface(
            modifier = Modifier.size(width = 104.dp, height = 56.dp),
            color = glassBg,
            shape = outerShape,
            border = BorderStroke(1.dp, preset.accent.primary.copy(alpha = 0.58f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    color = Color.Black.copy(alpha = 0.32f),
                    shape = RoundedCornerShape(if (style.dockBarMode == DockBarMode.CONNECTED_ANDROID_LINE) 17.dp else 11.dp),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        sampleRoutes.forEachIndexed { idx, (route, iconVector) ->
                            val tileRes = style.androidDockTileDrawableOrNull(route)
                            Box(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (tileRes != null) {
                                    androidx.compose.foundation.Image(
                                        painter = androidx.compose.ui.res.painterResource(id = tileRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = iconVector,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (idx < sampleRoutes.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(18.dp)
                                        .background(Color.White.copy(alpha = 0.22f))
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val miniTabShape = style.cardShape(compact = true)
    val sampleIcons = listOf(
        style.iconSet.apps to preset.tabColors.getOrElse(0) { preset.accent.primary },
        style.iconSet.navigation to preset.tabColors.getOrElse(1) { preset.accent.secondary },
        style.iconSet.phone to preset.tabColors.getOrElse(2) { preset.accent.primary }
    )

    Surface(
        modifier = Modifier.size(width = 104.dp, height = 56.dp),
        color = glassBg,
        shape = outerShape,
        border = BorderStroke(style.borderWidthDp.dp, preset.accent.primary.copy(alpha = 0.68f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .themeSurfaceDecorator(
                    mode = style.surfaceDecoratorMode,
                    highlightColor = preset.accent.primary,
                    isActive = true
                )
                .padding(horizontal = 5.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                sampleIcons.forEach { (iconVector, color) ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        color = color.copy(alpha = 0.14f),
                        shape = miniTabShape,
                        border = BorderStroke(0.8.dp, color.copy(alpha = 0.55f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .themeSurfaceDecorator(
                                    mode = style.surfaceDecoratorMode,
                                    highlightColor = color,
                                    isActive = true
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            ThemeDecoratedIcon(
                                imageVector = iconVector,
                                contentDescription = null,
                                tint = color,
                                badgeMode = style.iconBadgeMode,
                                iconSize = 17.dp,
                                containerSize = 25.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedThemeAndBarsColorCard(
    settings: CockpitSettings,
    cardGlassColor: Color,
    onSetCustomAccentColor: (Color?) -> Unit,
    onSetTopIconsColor: (Color?) -> Unit,
    onSetMiddleIconsColor: (Color?) -> Unit,
    onSetBottomBarUnifiedColor: (Color?) -> Unit,
    onSetUnifiedAllColors: (Color) -> Unit,
    onResetCustomColorsToDefault: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val context = LocalContext.current

    // 0 = All together, 1 = Theme Accent, 2 = Top Bar, 3 = Middle Tiles & Speedo, 4 = Bottom Bar
    var targetZone by remember { mutableIntStateOf(0) }

    val activeZoneColor = when (targetZone) {
        1 -> accent.primary
        2 -> accent.topIconColor
        3 -> accent.middleIconColor
        4 -> settings.bottomBarUnifiedColorArgb?.let { Color(it.toInt()) } ?: accent.primary
        else -> accent.primary
    }

    val hsvArray = remember { FloatArray(3) }
    android.graphics.Color.colorToHSV(activeZoneColor.toArgb(), hsvArray)
    var hueDeg by remember(targetZone, activeZoneColor) { mutableFloatStateOf(hsvArray[0]) }
    var brightnessVal by remember(targetZone, activeZoneColor) {
        mutableFloatStateOf(hsvArray[2].coerceIn(0.40f, 0.96f))
    }

    val applyToTarget: (Color) -> Unit = { chosen ->
        when (targetZone) {
            0 -> onSetUnifiedAllColors(chosen)
            1 -> onSetCustomAccentColor(chosen)
            2 -> onSetTopIconsColor(chosen)
            3 -> onSetMiddleIconsColor(chosen)
            4 -> onSetBottomBarUnifiedColor(chosen)
        }
    }

    val richSwatches = remember {
        listOf(
            "ذهبي" to Color(0xFFE5B84B),
            "عسلي" to Color(0xFFF59E0B),
            "رمال" to Color(0xFFD4A373),
            "أبيض لؤلؤي" to Color(0xFFF8FAFC),
            "أحمر رياضي" to Color(0xFFEF4444),
            "وردي كرزي" to Color(0xFFF43F5E),
            "سماوي" to Color(0xFF38BDF8),
            "أزرق ملكي" to Color(0xFF3B82F6),
            "تركواز" to Color(0xFF00E5FF),
            "أخضر زمردي" to Color(0xFF10B981),
            "أخضر نعناعي" to Color(0xFF34D399),
            "بنفسجي" to Color(0xFFA855F7),
            "لافندر" to Color(0xFFC084FC),
            "نحاسي" to Color(0xFFEA580C),
            "تيتانيوم" to Color(0xFF94A3B8),
            "نيون ليموني" to Color(0xFFA3E635)
        )
    }

    val hasAnyOverride = settings.customAccentColorArgb != null ||
        settings.topIconsColorArgb != null ||
        settings.middleIconsColorArgb != null ||
        settings.bottomBarUnifiedColorArgb != null

    Surface(
        color = cardGlassColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, accent.primary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unified_color_editor_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeaderWithSave(
                icon = Icons.Rounded.Palette,
                title = "تعديل ألوان الثيمات والأيقونات (السفلية والعلوية والوسطية)",
                saveTag = "save_unified_colors_button",
                toastText = "تم حفظ ألوان الثيم والأيقونات ✓"
            )

            Text(
                text = "عدّل لون جميع الثيمات الـ 15 ولون أيقونات الشريط العلوي والوسطي والسفلي معاً بضغطة واحدة أو كل قسم على حدة:",
                style = MaterialTheme.typography.bodySmall,
                color = textColors.secondary
            )

            // Target selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to "الكل معاً (الثيم + الأيقونات)",
                    1 to "لون الثيم العام",
                    2 to "الأيقونات العلوية",
                    3 to "الأيقونات الوسطية والعداد",
                    4 to "الأيقونات السفلية"
                ).forEach { (idx, label) ->
                    val chosen = targetZone == idx
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { targetZone = idx }
                            .testTag("color_target_$idx"),
                        color = if (chosen) accent.primary else CockpitCardElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (chosen) accent.primary else CockpitOutline)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (chosen) ObsidianBlack else textColors.heading
                            )
                        }
                    }
                }
            }

            // Live Zone Preview Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val bottomSwatch = settings.bottomBarUnifiedColorArgb?.let { Color(it.toInt()) } ?: accent.primary
                listOf(
                    "العلوية" to accent.topIconColor,
                    "الوسطية" to accent.middleIconColor,
                    "السفلية" to bottomSwatch
                ).forEach { (zoneName, zoneColor) ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = CockpitCardElevated.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, zoneColor.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(zoneColor)
                            )
                            Text(
                                text = zoneName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = textColors.primary
                            )
                        }
                    }
                }
            }

            // 16 Quick Rich Color Swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                richSwatches.forEachIndexed { idx, (nameAr, swatchColor) ->
                    val isSelected = activeZoneColor.toArgb() == swatchColor.toArgb()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                applyToTarget(swatchColor)
                                Toast.makeText(context, "تم تطبيق اللون ($nameAr) ✓", Toast.LENGTH_SHORT).show()
                            }
                            .padding(4.dp)
                            .testTag("unified_swatch_$idx")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(swatchColor),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "مختار",
                                    tint = if (swatchColor.luminance() > 0.5f) ObsidianBlack else Color.White
                                )
                            }
                        }
                        Text(
                            text = nameAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) accent.primary else textColors.secondary
                        )
                    }
                }
            }

            // Free Custom Color Sliders (Hue + Brightness)
            val customPreviewColor = Color.hsv(
                hue = hueDeg.coerceIn(0f, 360f),
                saturation = 0.86f,
                value = brightnessVal.coerceIn(0.40f, 0.96f)
            )

            Text(
                text = "تدرج لوني حر (اختر أي درجة لون تناسبك):",
                style = MaterialTheme.typography.labelSmall,
                color = textColors.secondary
            )
            Slider(
                value = hueDeg,
                onValueChange = { hueDeg = it },
                valueRange = 0f..360f,
                colors = SliderDefaults.colors(
                    thumbColor = customPreviewColor,
                    activeTrackColor = customPreviewColor,
                    inactiveTrackColor = CockpitOutline
                ),
                modifier = Modifier.testTag("unified_hue_slider")
            )

            Text(
                text = "درجة السطوع: ${(brightnessVal * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = textColors.secondary
            )
            Slider(
                value = brightnessVal,
                onValueChange = { brightnessVal = it },
                valueRange = 0.40f..0.96f,
                colors = SliderDefaults.colors(
                    thumbColor = customPreviewColor,
                    activeTrackColor = customPreviewColor,
                    inactiveTrackColor = CockpitOutline
                ),
                modifier = Modifier.testTag("unified_value_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            applyToTarget(customPreviewColor)
                            Toast.makeText(context, "تم تطبيق اللون المخصص ✓", Toast.LENGTH_SHORT).show()
                        }
                        .testTag("apply_custom_hsv_color_button"),
                    color = customPreviewColor,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ColorLens,
                            contentDescription = "تطبيق اللون المخصص",
                            tint = if (customPreviewColor.luminance() > 0.5f) ObsidianBlack else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (targetZone == 0) "تطبيق على الكل معاً" else "تطبيق على القسم المحدد",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (customPreviewColor.luminance() > 0.5f) ObsidianBlack else Color.White
                        )
                    }
                }

                if (hasAnyOverride) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onResetCustomColorsToDefault()
                                Toast.makeText(context, "تمت استعادة ألوان الثيم الافتراضية ✓", Toast.LENGTH_SHORT).show()
                            }
                            .testTag("reset_custom_colors_button"),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "استعادة ألوان الثيم الافتراضية",
                                tint = accent.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "الافتراضي",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = textColors.heading
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedBarsIconAndTabSizeCard(
    settings: CockpitSettings,
    cardGlassColor: Color,
    onTopBarScaleChange: (Float) -> Unit,
    onMiddleBarScaleChange: (Float) -> Unit,
    onBottomBarScaleChange: (Float) -> Unit,
    onAllBarsScaleChange: (Float) -> Unit,
    onResetBarsScaleToDefault: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val context = LocalContext.current

    val topScale = settings.topBarIconsScale.coerceIn(0.75f, 1.45f)
    val middleScale = settings.middleBarIconsScale.coerceIn(0.75f, 1.45f)
    val bottomScale = settings.bottomBarIconsScale.coerceIn(0.75f, 1.45f)
    val avgScale = ((topScale + middleScale + bottomScale) / 3f).coerceIn(0.75f, 1.45f)

    val sizePresets = listOf(
        "صغير (85%)" to 0.85f,
        "متوسط (105%)" to 1.05f,
        "كبير (120%)" to 1.20f,
        "ضخم (135%)" to 1.35f
    )

    Surface(
        color = cardGlassColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, accent.primary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bars_icon_size_editor_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeaderWithSave(
                icon = Icons.Rounded.FormatSize,
                title = "حجم الأيقونات والتبويبات لجميع الثيمات الـ 15",
                saveTag = "save_bars_size_button",
                toastText = "تم حفظ أحجام الأيقونات والتبويبات ✓"
            )

            Text(
                text = "تحكّم في تكبير أو تصغير أيقونات وتبويبات الشريط العلوي والوسطي والسفلي معاً أو كل شريط على حدة:",
                style = MaterialTheme.typography.bodySmall,
                color = textColors.secondary
            )

            // Quick global size presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sizePresets.forEachIndexed { idx, (label, presetValue) ->
                    val chosen = kotlin.math.abs(topScale - presetValue) < 0.04f &&
                        kotlin.math.abs(middleScale - presetValue) < 0.04f &&
                        kotlin.math.abs(bottomScale - presetValue) < 0.04f
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onAllBarsScaleChange(presetValue)
                                Toast.makeText(context, "تم تطبيق حجم: $label ✓", Toast.LENGTH_SHORT).show()
                            }
                            .testTag("bars_size_preset_$idx"),
                        color = if (chosen) accent.primary else CockpitCardElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (chosen) accent.primary else CockpitOutline)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (chosen) ObsidianBlack else textColors.heading
                            )
                        }
                    }
                }
            }

            // Master All-Bars Slider
            Text(
                text = "التحكم العام لجميع الأشرطة معاً: ${(avgScale * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent.primary
            )
            Slider(
                value = avgScale,
                onValueChange = onAllBarsScaleChange,
                valueRange = 0.75f..1.45f,
                colors = SliderDefaults.colors(
                    thumbColor = accent.primary,
                    activeTrackColor = accent.primary,
                    inactiveTrackColor = CockpitOutline
                ),
                modifier = Modifier.testTag("all_bars_scale_slider")
            )

            // Top Bar Icons Slider
            Text(
                text = "الشريط العلوي (الساعة / GPS / الخريطة / الاتصال): ${(topScale * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = textColors.secondary
            )
            Slider(
                value = topScale,
                onValueChange = onTopBarScaleChange,
                valueRange = 0.75f..1.45f,
                colors = SliderDefaults.colors(
                    thumbColor = accent.topIconColor,
                    activeTrackColor = accent.topIconColor,
                    inactiveTrackColor = CockpitOutline
                ),
                modifier = Modifier.testTag("top_bar_scale_direct_slider")
            )

            // Middle Bar Icons & Tiles Slider
            Text(
                text = "الشريط الوسطي (الرحلة / الحرارة / الإطارات / الثيمات): ${(middleScale * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = textColors.secondary
            )
            Slider(
                value = middleScale,
                onValueChange = onMiddleBarScaleChange,
                valueRange = 0.75f..1.45f,
                colors = SliderDefaults.colors(
                    thumbColor = accent.middleIconColor,
                    activeTrackColor = accent.middleIconColor,
                    inactiveTrackColor = CockpitOutline
                ),
                modifier = Modifier.testTag("middle_bar_scale_slider")
            )

            // Bottom Bar Icons & Tabs Slider
            Text(
                text = "الشريط السفلي (التطبيقات / الخرائط / القرآن / الاتصال): ${(bottomScale * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = textColors.secondary
            )
            Slider(
                value = bottomScale,
                onValueChange = onBottomBarScaleChange,
                valueRange = 0.75f..1.45f,
                colors = SliderDefaults.colors(
                    thumbColor = accent.primary,
                    activeTrackColor = accent.primary,
                    inactiveTrackColor = CockpitOutline
                ),
                modifier = Modifier.testTag("bottom_bar_scale_slider")
            )

            // Reset to recommended enlarged defaults
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onResetBarsScaleToDefault()
                        Toast.makeText(context, "تمت استعادة الحجم الافتراضي المكبّر ✓", Toast.LENGTH_SHORT).show()
                    }
                    .testTag("reset_bars_size_button"),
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
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "استعادة الأحجام الافتراضية",
                        tint = accent.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "استعادة الحجم الافتراضي المكبّر",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = textColors.heading
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartCoachAndVinSettingsCard(
    settings: CockpitSettings,
    cardGlassColor: Color,
    onOpenSmartLibrary: () -> Unit,
    onOpenVinDialog: () -> Unit,
    onTriggerTestSmartBanner: () -> Unit,
    onToggleSmartTips: (Boolean) -> Unit,
    onToggleSmartAiAuto: (Boolean) -> Unit,
    onToggleSmartAdvisorVoiceReply: (Boolean) -> Unit,
    onSelectSmartAdvisorVoice: (String) -> Unit,
    lastPuckVoiceStatusAr: String,
    onTestSmartAdvisorPuckVoice: () -> Unit,
    onSmartIntervalChange: (Int) -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val context = LocalContext.current
    val hasSavedVin = settings.vehicleVin.isNotBlank()
    val vinSummary = listOf(settings.vinDecodedMake, settings.vinDecodedModel, settings.vinDecodedYear)
        .filter { it.isNotBlank() }
        .joinToString(" ")

    Surface(
        color = cardGlassColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, accent.primary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_coach_athkar_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeaderWithSave(
                icon = Icons.Rounded.SmartToy,
                title = "رقم الشاصي والمستشار الذكي (AI)",
                saveTag = "save_smart_coach_button",
                toastText = "تم حفظ إعدادات المستشار الذكي ✓"
            )

            // Vehicle VIN registration status card (optional)
            Surface(
                color = CockpitCardElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    if (hasSavedVin) StatusOptimal.copy(alpha = 0.55f) else accent.primary.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenVinDialog)
                    .testTag("settings_vin_profile_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                (if (hasSavedVin) StatusOptimal else accent.primary).copy(alpha = 0.16f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = "رقم الشاصي",
                            tint = if (hasSavedVin) StatusOptimal else accent.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasSavedVin) "رقم الشاصي (VIN) مسجل ومفعّل ✓" else "رقم الشاصي (VIN) — اختياري",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (hasSavedVin) StatusOptimal else textColors.heading
                        )
                        Text(
                            text = if (hasSavedVin) {
                                buildString {
                                    append(settings.vehicleVin)
                                    if (vinSummary.isNotBlank()) append(" • $vinSummary")
                                }
                            } else {
                                "أدخل رقم الشاصي لتفعيل المواصفات الدقيقة (حرارة المكينة، القير، وضغط الكفرات)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = textColors.secondary
                        )
                    }
                    Surface(
                        color = accent.primary.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (hasSavedVin) "تعديل" else "إدخال",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = accent.primary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenSmartLibrary,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_smart_library_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("فتح المكتبة ومستشار AI", fontWeight = FontWeight.Bold)
                }

                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onTriggerTestSmartBanner()
                            Toast.makeText(context, "تم إظهار إشعار نصيحة لمدة 5 ثوانٍ ✓", Toast.LENGTH_SHORT).show()
                        }
                        .testTag("settings_trigger_5s_banner_button"),
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = "تجربة شعار 5 ثوانٍ", tint = accent.primary, modifier = Modifier.size(18.dp))
                        Text("تجربة 5ث", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = accent.primary)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("شعار النصائح الذكية التلقائي (5 ثوانٍ)", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                    Text("يظهر تلقائياً مع إمكانية إغلاقه بالضغط على × أو فتحه لإكمال القراءة", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                }
                Switch(
                    checked = settings.smartTipsEnabled,
                    onCheckedChange = onToggleSmartTips,
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = accent.primary),
                    modifier = Modifier.testTag("settings_smart_tips_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("توليد نصائح بالذكاء الاصطناعي (Gemini AI)", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                    Text("تخصيص النصائح آلياً حسب نوع سيارتك والحرارة والطقس عند توفر الإنترنت", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                }
                Switch(
                    checked = settings.smartTipsAiAutoEnabled,
                    onCheckedChange = onToggleSmartAiAuto,
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = accent.primary),
                    modifier = Modifier.testTag("settings_smart_ai_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("صوت المستشار الذكي (محرك Puck الهجين)", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                    Text("تشغيل التنبيهات الحرجة بدون إنترنت ونطق ردود وتقارير المستشار بصوت Puck مع كاش محلي", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                }
                Switch(
                    checked = settings.smartAdvisorVoiceReplyEnabled,
                    onCheckedChange = onToggleSmartAdvisorVoiceReply,
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = accent.primary),
                    modifier = Modifier.testTag("settings_smart_advisor_voice_switch")
                )
            }

            val activeVoiceOption = com.example.data.audio.AdvisorVoiceOption.fromName(settings.smartAdvisorVoiceName)

            Surface(
                color = CockpitCardElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "نبرة صوت المستشار (لهجة سعودية نجدية)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = textColors.heading
                        )
                        Text(
                            text = "اختر النبرة الأنسب لك بين Puck الافتراضي أو Orus و Charon لنبرة رجالية أرزن",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColors.secondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.data.audio.AdvisorVoiceOption.entries.forEach { option ->
                            val selected = option == activeVoiceOption
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onSelectSmartAdvisorVoice(option.voiceName) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) accent.primary.copy(alpha = 0.22f) else CockpitCard,
                                    contentColor = if (selected) accent.primary else textColors.primary
                                ),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent.primary else CockpitOutline
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_advisor_voice_${option.voiceName.lowercase()}")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = option.labelAr,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = option.subtitleAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) accent.primary else textColors.secondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onTestSmartAdvisorPuckVoice,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.primary.copy(alpha = 0.2f),
                            contentColor = accent.primary
                        ),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_test_puck_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = "اختبار صوت المستشار (${activeVoiceOption.voiceName})",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "اختبار صوت المستشار (${activeVoiceOption.voiceName})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    val voiceStatusColor = when {
                        lastPuckVoiceStatusAr.startsWith("خطأ") || lastPuckVoiceStatusAr.contains("لا يوجد اتصال") -> StatusCritical
                        lastPuckVoiceStatusAr.startsWith("تم") -> StatusOptimal
                        lastPuckVoiceStatusAr.startsWith("جاري") -> accent.primary
                        else -> textColors.secondary
                    }
                    Text(
                        text = lastPuckVoiceStatusAr.ifBlank {
                            "الحالة: جاهز للاختبار — يستخدم ${activeVoiceOption.voiceName} (gemini-3.8-flash-tts • ar-SA)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = voiceStatusColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_puck_voice_status_text")
                    )
                }
            }

            Text(
                text = "الفاصل الزمني بين النصائح الدورية: ${settings.smartTipsAutoIntervalMinutes} دقيقة",
                style = MaterialTheme.typography.labelLarge,
                color = textColors.primary
            )
            Slider(
                value = settings.smartTipsAutoIntervalMinutes.coerceIn(5, 120).toFloat(),
                onValueChange = { onSmartIntervalChange(it.roundToInt().coerceIn(5, 120)) },
                valueRange = 5f..120f,
                colors = SliderDefaults.colors(
                    thumbColor = accent.primary,
                    activeTrackColor = accent.primary,
                    inactiveTrackColor = CockpitOutline
                ),
                modifier = Modifier.testTag("settings_smart_interval_slider")
            )
        }
    }
}

@Composable
private fun AthkarAndHomeLocationSettingsCard(
    settings: CockpitSettings,
    cardGlassColor: Color,
    hasLocationPermission: Boolean,
    hasGpsLock: Boolean,
    onToggleAthkarStartup: (Boolean) -> Unit,
    onToggleAthkarScreenAudio: (Boolean) -> Unit,
    onToggleAthkarScreenBanner: (Boolean) -> Unit,
    onSaveHomeLocation: () -> Boolean,
    onClearHomeLocation: () -> Unit,
    onRequestLocationPermission: () -> Unit
) {
    val textColors = LocalCockpitTextColors.current
    val context = LocalContext.current
    val hasSavedHome = settings.homeLatitude != null && settings.homeLongitude != null

    Surface(
        color = cardGlassColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, StatusOptimal.copy(alpha = 0.50f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("athkar_home_settings_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeaderWithSave(
                icon = Icons.Rounded.RecordVoiceOver,
                title = "الأذكار الصوتية وموقع المنزل",
                saveTag = "save_athkar_settings_button",
                toastText = "تم حفظ إعدادات الأذكار وموقع المنزل ✓"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("دعاء الخروج من المنزل عند التوقف بالبيت", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                    Text("يُقرأ صوتياً ويظهر تلقائياً عند تشغيل السيارة بالمنزل (أو قبل تحديد موقع المنزل) دون تعارض مع ذكر الشاشة", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                }
                Switch(
                    checked = settings.athkarStartupEnabled,
                    onCheckedChange = onToggleAthkarStartup,
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = StatusOptimal),
                    modifier = Modifier.testTag("settings_athkar_startup_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("قراءة (بسم الله توكلت على الله) بالصوت دائماً", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                    Text("تُقرأ صوتياً عند كل تشغيل أو إطفاء للشاشة مع خفض صوت الإذاعة مؤقتاً", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                }
                Switch(
                    checked = settings.athkarScreenToggleAudioEnabled,
                    onCheckedChange = onToggleAthkarScreenAudio,
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = StatusOptimal),
                    modifier = Modifier.testTag("settings_athkar_audio_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("إظهار شعار الذكر 10 ثوانٍ عند التشغيل", style = MaterialTheme.typography.titleSmall, color = textColors.heading)
                    Text("عرض نص الذكر أعلى الشاشة بخط كبير لمدة 10 ثوانٍ عند فتحها", style = MaterialTheme.typography.labelSmall, color = textColors.secondary)
                }
                Switch(
                    checked = settings.athkarScreenBannerEnabled,
                    onCheckedChange = onToggleAthkarScreenBanner,
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = StatusOptimal),
                    modifier = Modifier.testTag("settings_athkar_banner_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (!hasLocationPermission) {
                                onRequestLocationPermission()
                                Toast.makeText(context, "يرجى تفعيل صلاحية GPS أولاً", Toast.LENGTH_SHORT).show()
                            } else {
                                val saved = onSaveHomeLocation()
                                Toast.makeText(
                                    context,
                                    if (saved) "تم حفظ موقع المنزل ✓" else if (!hasGpsLock) "بانتظار إشارة GPS الحالية…" else "تعذر قراءة الموقع",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .testTag("settings_save_home_location_button"),
                    color = StatusOptimal.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = StatusOptimal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasSavedHome) "تحديث موقع المنزل" else "تحديد موقع المنزل",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = StatusOptimal
                        )
                    }
                }

                if (hasSavedHome) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onClearHomeLocation()
                                Toast.makeText(context, "تم مسح موقع المنزل", Toast.LENGTH_SHORT).show()
                            }
                            .testTag("settings_clear_home_location_button"),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "مسح موقع المنزل", tint = StatusCritical, modifier = Modifier.size(18.dp))
                            Text("مسح", style = MaterialTheme.typography.labelLarge, color = StatusCritical)
                        }
                    }
                }
            }
        }
    }
}
