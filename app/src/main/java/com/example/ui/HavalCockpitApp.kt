package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.content.res.Configuration
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.imageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.backup.CockpitBackupManager
import com.example.data.preferences.ScreenDimensionMode
import com.example.data.preferences.resolveHudGlassColor
import com.example.ui.components.BottomCarbonDock
import com.example.ui.components.BottomDockRenderState
import com.example.ui.components.CockpitLayoutEditorDialog
import com.example.ui.components.FloatingMiniMapOverlay
import com.example.ui.components.HomeCockpitStage
import com.example.ui.components.InteractiveAppTourOverlay
import com.example.ui.components.InteractiveHelpInquiryFab
import com.example.ui.components.InteractiveTapExplainOverlay
import com.example.ui.components.InteractiveTourCatalog
import com.example.ui.components.InteractiveTourTargetRegistry
import com.example.ui.components.LocalTourTargetRegistry
import com.example.ui.components.MediaScreen
import com.example.ui.components.tourTarget
import com.example.ui.components.NavigationScreen
import com.example.ui.components.Obd2DevicePickerDialog
import com.example.ui.components.ObdDtcScannerDialog
import com.example.ui.components.OffRoadCockpitScreen
import com.example.ui.components.OffRoadInclinometerHubDialog
import com.example.ui.components.resolveOffRoadPalette
import com.example.ui.components.ScenicBackgroundCanvas
import com.example.ui.components.ScreenDimensionsDialog
import com.example.ui.components.ScreenMetricsInfo
import com.example.ui.components.SmartFiveSecondBannerOverlay
import com.example.ui.components.SmartVehicleLibraryDialog
import com.example.ui.components.TopStatusBar
import com.example.ui.components.VehicleSelectorDialog
import com.example.ui.components.VinRegistrationDialog
import com.example.ui.components.WeatherAtmosphereOverlay
import com.example.ui.screens.CustomizationScreen
import com.example.ui.screens.CustomizationSection
import com.example.ui.screens.DeviceAppsScreen
import com.example.ui.screens.MaintenanceDashboardScreen
import com.example.ui.screens.PhoneDialerScreen
import com.example.ui.screens.VehicleTelemetryScreen
import com.example.ui.theme.HavalCockpitTheme
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.ObsidianBlack
import kotlin.math.roundToInt

@Composable
fun HavalCockpitApp(viewModel: CockpitViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Collect high-frequency flows as State<T> WITHOUT reading .value in HavalCockpitApp
    // so speed, RPM, compass, and clock updates only recompose leaf views that invoke the providers.
    val liveSpeedState = viewModel.liveSpeedKmhFlow.collectAsStateWithLifecycle()
    val liveRawObdSpeedState = viewModel.liveRawObdSpeedKmhFlow.collectAsStateWithLifecycle()
    val liveRpmState = viewModel.liveRpmFlow.collectAsStateWithLifecycle()
    val liveCompassState = viewModel.liveCompassBearingFlow.collectAsStateWithLifecycle()
    val liveClockState = viewModel.liveClockDateFlow.collectAsStateWithLifecycle()
    val speedKmhProvider = remember(liveSpeedState) { { liveSpeedState.value } }
    val rawObdSpeedKmhProvider = remember(liveRawObdSpeedState) { { liveRawObdSpeedState.value } }
    val rpmProvider = remember(liveRpmState) { { liveRpmState.value } }
    val compassBearingProvider = remember(liveCompassState) { { liveCompassState.value } }
    val clockDateProvider = remember(liveClockState) { { liveClockState.value } }
    val solarDisplayState by viewModel.solarDisplayState.collectAsStateWithLifecycle()
    val isVinDialogOpen by viewModel.isVinDialogOpen.collectAsStateWithLifecycle()
    val vinDecodeUiState by viewModel.vinDecodeUiState.collectAsStateWithLifecycle()
    val vehicleSpecsState by viewModel.vehicleSpecsState.collectAsStateWithLifecycle()
    val obdDtcScanState by viewModel.obdDtcScanState.collectAsStateWithLifecycle()
    val obdDtcClearState by viewModel.obdDtcClearState.collectAsStateWithLifecycle()
    val obdDtcAiExplainState by viewModel.obdDtcAiExplainState.collectAsStateWithLifecycle()
    val gearboxDiagnosticState by viewModel.gearboxDiagnosticState.collectAsStateWithLifecycle()
    val bcmDiagnosticState by viewModel.bcmDiagnosticState.collectAsStateWithLifecycle()
    val tpmsDiscoveryState by viewModel.tpmsDiscoveryState.collectAsStateWithLifecycle()
    val backupRestoreState by viewModel.backupRestoreState.collectAsStateWithLifecycle()
    val roadHazards by viewModel.roadHazards.collectAsStateWithLifecycle()
    val activeRoadHazardAlert by viewModel.activeRoadHazardAlert.collectAsStateWithLifecycle()
    val pendingQuickHazardCapture by viewModel.pendingQuickHazardCapture.collectAsStateWithLifecycle()
    val isSettingsLoaded by viewModel.isSettingsLoaded.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isSystemNightUiMode = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    LaunchedEffect(isSystemNightUiMode) {
        viewModel.updateSystemUiNightMode(isSystemNightUiMode)
    }
    var currentDestination by rememberSaveable { mutableStateOf(CockpitDestination.COCKPIT) }
    var customizationSection by rememberSaveable { mutableStateOf(CustomizationSection.DEFAULT) }
    var showScreenDimensionsDialog by remember { mutableStateOf(false) }
    val activeProactiveAlert by viewModel.activeProactiveAlert.collectAsStateWithLifecycle()
    val advisorCommandState by viewModel.advisorCommandState.collectAsStateWithLifecycle()
    val voiceRecognizerState by viewModel.voiceRecognizerState.collectAsStateWithLifecycle()
    val handsFreeVoiceState by viewModel.handsFreeVoiceState.collectAsStateWithLifecycle()
    val fastChatMessages by viewModel.fastChatMessages.collectAsStateWithLifecycle()
    val isFastChatStreaming by viewModel.isFastChatStreaming.collectAsStateWithLifecycle()
    val smartLibraryInitialTab by viewModel.smartLibraryInitialTab.collectAsStateWithLifecycle()
    val pendingAdvisorAction by viewModel.pendingAdvisorAction.collectAsStateWithLifecycle()
    val pendingCallConfirmation by viewModel.pendingCallConfirmation.collectAsStateWithLifecycle()
    var showMiniMapOverlay by remember { mutableStateOf(false) }
    var isEditLayoutMode by remember { mutableStateOf(false) }
    var showLayoutEditorDialog by remember { mutableStateOf(false) }
    var showObdDeviceDialog by remember { mutableStateOf(false) }
    var showObdDtcDialog by remember { mutableStateOf(false) }
    var showRoadHazardsManagerDialog by remember { mutableStateOf(false) }
    var isOffRoadModeOpen by rememberSaveable { mutableStateOf(false) }
    var isInteractiveTourOpen by rememberSaveable { mutableStateOf(false) }
    var isTapExplainModeOpen by rememberSaveable { mutableStateOf(false) }
    var interactiveTourStepIndex by rememberSaveable { mutableIntStateOf(0) }
    var isFirstRunTourSession by rememberSaveable { mutableStateOf(false) }
    var hasEvaluatedFirstRunTour by rememberSaveable { mutableStateOf(false) }
    val tourTargetRegistry = remember { InteractiveTourTargetRegistry() }
    var showVehicleSelectorDialog by remember { mutableStateOf(false) }
    var showNavAppPickerDialog by remember { mutableStateOf(false) }
    var isChromeReady by remember { mutableStateOf(false) }
    var isPostFirstFrame by remember { mutableStateOf(false) }
    var isAmbientEffectsReady by remember { mutableStateOf(false) }

    fun openInteractiveTourAtStep(targetIndex: Int, firstRun: Boolean) {
        val safeIdx = targetIndex.coerceIn(0, InteractiveTourCatalog.steps.lastIndex)
        val step = InteractiveTourCatalog.steps[safeIdx]
        showMiniMapOverlay = false
        isEditLayoutMode = false
        isTapExplainModeOpen = false
        isFirstRunTourSession = firstRun
        interactiveTourStepIndex = safeIdx
        currentDestination = step.destination
        isOffRoadModeOpen = step.opensOffRoadContext
        isInteractiveTourOpen = true
    }

    fun openTapExplainForContext(
        targetDestination: CockpitDestination = currentDestination,
        openOffRoad: Boolean = isOffRoadModeOpen
    ) {
        showMiniMapOverlay = false
        isEditLayoutMode = false
        isInteractiveTourOpen = false
        isFirstRunTourSession = false
        currentDestination = targetDestination
        isOffRoadModeOpen = openOffRoad
        isTapExplainModeOpen = true
    }

    LaunchedEffect(isOffRoadModeOpen) {
        viewModel.setOffRoadModeActive(isOffRoadModeOpen)
    }

    LaunchedEffect(
        isSettingsLoaded,
        isAmbientEffectsReady,
        state.settings.interactiveTourCompleted,
        hasEvaluatedFirstRunTour
    ) {
        if (!isSettingsLoaded || !isAmbientEffectsReady || hasEvaluatedFirstRunTour) return@LaunchedEffect
        if (state.settings.interactiveTourCompleted) {
            hasEvaluatedFirstRunTour = true
            return@LaunchedEffect
        }
        viewModel.liveSpeedKmhFlow.collect { liveSpeed ->
            if (hasEvaluatedFirstRunTour) return@collect
            if (
                InteractiveTourCatalog.shouldAutoLaunchFirstRunTour(
                    tourCompleted = viewModel.uiState.value.settings.interactiveTourCompleted,
                    speedKmh = liveSpeed,
                    isPostFirstFrame = isPostFirstFrame
                )
            ) {
                kotlinx.coroutines.delay(750L)
                val latestState = viewModel.uiState.value
                val latestSpeed = viewModel.liveSpeedKmhFlow.value
                if (
                    !isInteractiveTourOpen &&
                    InteractiveTourCatalog.shouldAutoLaunchFirstRunTour(
                        tourCompleted = latestState.settings.interactiveTourCompleted,
                        speedKmh = latestSpeed,
                        isPostFirstFrame = true
                    )
                ) {
                    hasEvaluatedFirstRunTour = true
                    openInteractiveTourAtStep(targetIndex = 0, firstRun = true)
                }
            }
        }
    }

    LaunchedEffect(isInteractiveTourOpen, isTapExplainModeOpen) {
        if (!isInteractiveTourOpen && !isTapExplainModeOpen) return@LaunchedEffect
        viewModel.liveSpeedKmhFlow.collect { liveSpeed ->
            if (
                (isInteractiveTourOpen || isTapExplainModeOpen) &&
                InteractiveTourCatalog.shouldAutoCloseForDriving(liveSpeed)
            ) {
                val wasFirstRun = isFirstRunTourSession
                isInteractiveTourOpen = false
                isTapExplainModeOpen = false
                isFirstRunTourSession = false
                if (wasFirstRun) {
                    viewModel.markInteractiveTourCompleted(true)
                    isOffRoadModeOpen = false
                    currentDestination = CockpitDestination.COCKPIT
                }
                Toast.makeText(
                    context,
                    "تم إغلاق الشرح التفاعلي تلقائياً لسلامتك أثناء القيادة",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        isChromeReady = true
        withFrameNanos { }
        // Yield cleanly so staged HUD chrome commits before background bitmap decodes & 3D car mount
        kotlinx.coroutines.delay(140L)
        withContext(Dispatchers.IO) {
            context.imageLoader
        }
        withFrameNanos { }
        isPostFirstFrame = true
        kotlinx.coroutines.delay(850L)
        isAmbientEffectsReady = true
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val hostActivity = context as? Activity
    var hasAppliedSolarBrightness by remember { mutableStateOf(false) }

    LaunchedEffect(
        hostActivity,
        isSettingsLoaded,
        isPostFirstFrame,
        solarDisplayState.isAutoEnabled,
        solarDisplayState.targetBrightness
    ) {
        if (!isSettingsLoaded || !isPostFirstFrame) return@LaunchedEffect
        if (!solarDisplayState.isAutoEnabled && !hasAppliedSolarBrightness) return@LaunchedEffect
        if (!hasAppliedSolarBrightness) {
            kotlinx.coroutines.delay(300L)
            hasAppliedSolarBrightness = true
        }
        val mainActivity = hostActivity as? com.example.MainActivity
        if (mainActivity != null) {
            mainActivity.applySolarWindowBrightness(
                enabled = solarDisplayState.isAutoEnabled,
                targetBrightness = solarDisplayState.targetBrightness
            )
        } else if (hostActivity != null && !hostActivity.isFinishing && !hostActivity.isDestroyed) {
            val w = hostActivity.window ?: return@LaunchedEffect
            val target = if (solarDisplayState.isAutoEnabled && solarDisplayState.targetBrightness >= 0f) {
                solarDisplayState.targetBrightness.coerceIn(0.15f, 1.0f)
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            val attrs = w.attributes
            if (attrs.screenBrightness != target) {
                attrs.screenBrightness = target
                w.attributes = attrs
            }
        }
    }

    DisposableEffect(lifecycleOwner, hostActivity) {
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            viewModel.setForegroundActivity(hostActivity)
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.setForegroundActivity(hostActivity)
                    viewModel.resumePendingInstallIfPermitted()
                    viewModel.onAppForegroundChanged(true)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.setForegroundActivity(null)
                    viewModel.onAppForegroundChanged(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setForegroundActivity(null)
            viewModel.onAppForegroundChanged(false)
        }
    }

    val bluetoothPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    val hasBluetoothPermissions = remember(context) {
        {
            bluetoothPermissions.all { perm ->
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUri(uri)
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val btGranted = bluetoothPermissions.all { perm -> result[perm] == true }
        viewModel.onBluetoothPermissionResult(btGranted)
        showObdDeviceDialog = true
        if (btGranted) {
            viewModel.scanObdDevices()
        }
    }

    var pendingEnableWakeWordAfterMicGrant by remember { mutableStateOf(false) }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val wasWakeWordRequest = pendingEnableWakeWordAfterMicGrant
        pendingEnableWakeWordAfterMicGrant = false
        if (granted) {
            if (wasWakeWordRequest) {
                viewModel.setWakeWordAutoListenEnabled(true)
            } else {
                viewModel.startVoiceCopilotListening(openDialog = true, openLiveVoiceTab = true)
            }
        } else {
            if (wasWakeWordRequest) {
                viewModel.setWakeWordAutoListenEnabled(false)
            }
            Toast.makeText(
                context,
                "يرجى منح صلاحية الميكروفون لتفعيل الأوامر الصوتية للمستشار الذكي",
                Toast.LENGTH_LONG
            ).show()
            if (!wasWakeWordRequest) {
                viewModel.openLiveVoiceChatDialog()
            }
        }
    }

    val requestMicAndListenAction: (Boolean) -> Unit = remember(context, viewModel, recordAudioPermissionLauncher) {
        { openDialog ->
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                viewModel.startVoiceCopilotListening(openDialog = openDialog, openLiveVoiceTab = true)
            } else {
                pendingEnableWakeWordAfterMicGrant = false
                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val toggleWakeWordAction: (Boolean) -> Unit = remember(context, viewModel, recordAudioPermissionLauncher) {
        { enable ->
            if (!enable) {
                viewModel.setWakeWordAutoListenEnabled(false)
            } else {
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    viewModel.setWakeWordAutoListenEnabled(true)
                } else {
                    pendingEnableWakeWordAfterMicGrant = true
                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1300L)
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            viewModel.onLocationPermissionResult(true)
        }
        if (hasBluetoothPermissions()) {
            viewModel.onBluetoothPermissionResult(true)
        }
    }

    val requestLocationPermissions = remember(permissionLauncher) {
        {
            val perms = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            permissionLauncher.launch(perms)
        }
    }

    val openObdPickerWithPermission = remember(context, viewModel, bluetoothPermissionLauncher) {
        {
            if (hasBluetoothPermissions()) {
                viewModel.scanObdDevices()
                showObdDeviceDialog = true
            } else {
                bluetoothPermissionLauncher.launch(bluetoothPermissions)
            }
        }
    }

    fun openPreferredNavigationApp(queryOverride: String? = null, adjacentSplit: Boolean = false) {
        val currentState = viewModel.uiState.value
        val telemetryNow = currentState.telemetry
        com.example.data.apps.DeviceAppsLoader.launchPreferredNavigationApp(
            context = context,
            preferredPackage = currentState.settings.preferredNavigationAppPackage,
            latitude = telemetryNow.latitude,
            longitude = telemetryNow.longitude,
            queryOverride = queryOverride,
            adjacentSplit = adjacentSplit,
            onOpenBuiltinMap = {
                showMiniMapOverlay = false
                isEditLayoutMode = false
                customizationSection = CustomizationSection.DEFAULT
                currentDestination = CockpitDestination.NAVIGATION
            }
        )
    }

    // Structured Co-Pilot Action Router (executes in-app & external Android actions cleanly once per event token)
    LaunchedEffect(pendingAdvisorAction?.token) {
        val event = pendingAdvisorAction ?: return@LaunchedEffect
        viewModel.consumePendingAdvisorAction(event.token)
        when (event.actionType) {
            com.example.data.advisor.AdvisorActionType.OPEN_OFFROAD -> {
                viewModel.closeSmartLibrary()
                showMiniMapOverlay = false
                isEditLayoutMode = false
                isOffRoadModeOpen = true
            }
            com.example.data.advisor.AdvisorActionType.CLOSE_OFFROAD -> {
                isOffRoadModeOpen = false
            }
            com.example.data.advisor.AdvisorActionType.TOGGLE_MINI_MAP -> {
                viewModel.closeSmartLibrary()
                isOffRoadModeOpen = false
                showMiniMapOverlay = !showMiniMapOverlay
            }
            com.example.data.advisor.AdvisorActionType.RUN_OBD_SCAN -> {
                viewModel.closeSmartLibrary()
                showObdDtcDialog = true
                viewModel.scanObdDtcCodes()
            }
            com.example.data.advisor.AdvisorActionType.OPEN_MAINTENANCE -> {
                viewModel.closeSmartLibrary()
                isOffRoadModeOpen = false
                showMiniMapOverlay = false
                currentDestination = CockpitDestination.MAINTENANCE
            }
            com.example.data.advisor.AdvisorActionType.OPEN_QURAN -> {
                viewModel.closeSmartLibrary()
                isOffRoadModeOpen = false
                showMiniMapOverlay = false
                currentDestination = CockpitDestination.MEDIA
            }
            com.example.data.advisor.AdvisorActionType.OPEN_HOME -> {
                viewModel.closeSmartLibrary()
                isOffRoadModeOpen = false
                showMiniMapOverlay = false
                isEditLayoutMode = false
                customizationSection = CustomizationSection.DEFAULT
                currentDestination = CockpitDestination.COCKPIT
            }
            com.example.data.advisor.AdvisorActionType.OPEN_CUSTOMIZATION -> {
                viewModel.closeSmartLibrary()
                isOffRoadModeOpen = false
                showMiniMapOverlay = false
                customizationSection = CustomizationSection.DEFAULT
                currentDestination = CockpitDestination.CUSTOMIZE
            }
            com.example.data.advisor.AdvisorActionType.NAVIGATE_MAPS -> {
                viewModel.closeSmartLibrary()
                val query = event.actionParams["query"].orEmpty().trim()
                if (query.isBlank()) {
                    isOffRoadModeOpen = false
                    showMiniMapOverlay = false
                    isEditLayoutMode = false
                    currentDestination = CockpitDestination.NAVIGATION
                } else {
                    val tel = viewModel.uiState.value.telemetry
                    com.example.data.advisor.SmartAdvisorActionRouter.launchExternalNavigation(
                        context = context,
                        query = query,
                        latitude = tel.latitude,
                        longitude = tel.longitude,
                        onFallbackOpenPreferred = { fallbackQ ->
                            openPreferredNavigationApp(queryOverride = fallbackQ, adjacentSplit = false)
                        }
                    )
                }
            }
            com.example.data.advisor.AdvisorActionType.CALL_CONTACT -> {
                viewModel.closeSmartLibrary()
                isOffRoadModeOpen = false
                currentDestination = CockpitDestination.PHONE
                val target = event.actionParams["contactName"] ?: event.actionParams["phoneNumber"] ?: ""
                if (target.isNotBlank()) {
                    Toast.makeText(context, "اختر جهة الاتصال ($target) من شاشة الهاتف", Toast.LENGTH_SHORT).show()
                }
            }
            com.example.data.advisor.AdvisorActionType.SEND_WHATSAPP -> {
                val contactName = event.actionParams["contactName"].orEmpty()
                val rawPhone = event.actionParams["phoneNumber"].orEmpty()
                val msgText = event.actionParams["messageText"].orEmpty()
                val resolved = com.example.data.advisor.SmartAdvisorActionRouter.findMatchingContact(
                    context = context,
                    contactNameQuery = contactName,
                    rawPhoneNumber = rawPhone
                )
                val phoneToUse = resolved?.phoneNumber ?: rawPhone
                val launched = com.example.data.advisor.SmartAdvisorActionRouter.launchWhatsAppMessage(
                    context = context,
                    phoneNumber = phoneToUse,
                    messageText = msgText
                )
                if (!launched) {
                    Toast.makeText(context, "تعذر فتح واتساب على هذه الشاشة — تأكد من تثبيته", Toast.LENGTH_SHORT).show()
                }
            }
            com.example.data.advisor.AdvisorActionType.WEB_SEARCH,
            com.example.data.advisor.AdvisorActionType.PLAY_ATHKAR,
            com.example.data.advisor.AdvisorActionType.PLAY_QURAN,
            com.example.data.advisor.AdvisorActionType.STOP_QURAN,
            com.example.data.advisor.AdvisorActionType.CHANGE_THEME,
            com.example.data.advisor.AdvisorActionType.READ_TELEMETRY,
            com.example.data.advisor.AdvisorActionType.READ_PRAYER_TIME,
            com.example.data.advisor.AdvisorActionType.READ_WEATHER,
            com.example.data.advisor.AdvisorActionType.TOGGLE_DAY_NIGHT,
            com.example.data.advisor.AdvisorActionType.NONE -> Unit
        }
    }

    val onBackToHomeAction = remember {
        {
            isEditLayoutMode = false
            customizationSection = CustomizationSection.DEFAULT
            currentDestination = CockpitDestination.COCKPIT
        }
    }
    val onOpenVehicleSelectorAction = remember { { showVehicleSelectorDialog = true } }
    val onOpenLayoutEditorAction = remember { { showLayoutEditorDialog = true } }
    val onToggleDirectEditModeAction = remember {
        {
            isEditLayoutMode = !isEditLayoutMode
            if (isEditLayoutMode) currentDestination = CockpitDestination.COCKPIT
        }
    }
    val onOpenScreenDimensionsAction = remember { { showScreenDimensionsDialog = true } }
    val onLaunchExternalNavigationAction = remember(context, viewModel) {
        { openPreferredNavigationApp(queryOverride = null, adjacentSplit = false) }
    }
    val onDockSelectAction: (CockpitDestination) -> Unit = remember {
        { dest ->
            showMiniMapOverlay = false
            showScreenDimensionsDialog = false
            showLayoutEditorDialog = false
            showObdDeviceDialog = false
            showObdDtcDialog = false
            isOffRoadModeOpen = false
            showVehicleSelectorDialog = false
            showNavAppPickerDialog = false
            isEditLayoutMode = false
            customizationSection = CustomizationSection.DEFAULT
            currentDestination = dest
        }
    }

    BackHandler(
        enabled = showMiniMapOverlay || isEditLayoutMode || currentDestination != CockpitDestination.COCKPIT
    ) {
        when {
            showMiniMapOverlay -> showMiniMapOverlay = false
            isEditLayoutMode -> isEditLayoutMode = false
            else -> {
                customizationSection = CustomizationSection.DEFAULT
                currentDestination = CockpitDestination.COCKPIT
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val isSolarNightActive = solarDisplayState.isAutoEnabled && solarDisplayState.isNight
            val effectiveHudBackgroundAlpha by animateFloatAsState(
                targetValue = if (isSolarNightActive) {
                    (state.settings.hudBackgroundAlpha + 0.14f).coerceIn(0.18f, 0.85f)
                } else {
                    state.settings.hudBackgroundAlpha
                },
                animationSpec = tween(durationMillis = 650),
                label = "solar_hud_glass_alpha"
            )
            val effectiveTabBackgroundAlpha by animateFloatAsState(
                targetValue = if (isSolarNightActive) {
                    (state.settings.tabBackgroundAlpha + 0.12f).coerceIn(0.22f, 0.88f)
                } else {
                    state.settings.tabBackgroundAlpha
                },
                animationSpec = tween(durationMillis = 650),
                label = "solar_tab_glass_alpha"
            )

            HavalCockpitTheme(
                accentTheme = state.settings.accentTheme,
                customAccentColorArgb = state.settings.customAccentColorArgb,
                topIconsColorArgb = state.settings.topIconsColorArgb,
                middleIconsColorArgb = state.settings.middleIconsColorArgb,
                uiStylePreset = state.settings.uiStylePreset,
                fontFamilyPreset = state.settings.fontFamilyPreset,
                fontScaleMultiplier = state.settings.fontScaleMultiplier,
                boldTextEnabled = state.settings.boldTextEnabled,
                fontColorPreset = state.settings.fontColorPreset,
                isSolarNightMode = isSolarNightActive
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    ObsidianBlack,
                                    Color(0xFF090E17),
                                    ObsidianBlack
                                )
                            )
                        )
                ) {
                    val effectiveBackgroundScene = if (
                        state.settings.autoDayNightEnabled &&
                        state.settings.autoDayNightSwitchBackground
                    ) {
                        if (solarDisplayState.isNight) {
                            state.settings.autoNightBackgroundScene
                        } else {
                            state.settings.autoDayBackgroundScene
                        }
                    } else {
                        state.settings.backgroundScene
                    }
                    ScenicBackgroundCanvas(
                        scene = effectiveBackgroundScene,
                        subtleScrimAlpha = if (currentDestination == CockpitDestination.COCKPIT) 0.20f else 0.56f,
                        enableImageLoad = isPostFirstFrame,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (
                        isAmbientEffectsReady &&
                        currentDestination == CockpitDestination.COCKPIT &&
                        !state.isSmartLibraryDialogOpen &&
                        !isVinDialogOpen
                    ) {
                        WeatherAtmosphereOverlay(
                            weather = state.weather,
                            effectStyle = state.settings.weatherScreenEffectStyle,
                            previewMode = state.settings.weatherEffectPreviewMode,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                val rawWidthDp = maxWidth.value.roundToInt()
                val rawHeightDp = maxHeight.value.roundToInt()

                // Automatic optimal UI scale for phones, 7"–10" car head units, 12.3"+ ultrawides, and tablets
                val autoScale = when {
                    maxWidth < 380.dp || maxHeight < 420.dp -> 0.88f
                    maxWidth >= 1120.dp && maxHeight >= 640.dp -> 1.08f
                    else -> 1.0f
                }
                val effectiveScale = if (state.settings.autoUiScale) {
                    autoScale
                } else {
                    state.settings.manualUiScale.coerceIn(0.82f, 1.20f)
                }

                val baseDensity = LocalDensity.current
                val scaledDensity = remember(baseDensity, effectiveScale) {
                    Density(
                        density = baseDensity.density * effectiveScale,
                        fontScale = baseDensity.fontScale
                    )
                }

                val scaledMaxWidth = maxWidth / effectiveScale
                val scaledMaxHeight = maxHeight / effectiveScale

                CompositionLocalProvider(
                    LocalDensity provides scaledDensity,
                    LocalTourTargetRegistry provides if (isTapExplainModeOpen) tourTargetRegistry else null
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.displayCutout)
                            .absolutePadding(left = state.settings.leftDockSafePaddingDp.dp)
                    ) {
                        val isWideScreen = when (state.settings.screenDimensionMode) {
                            ScreenDimensionMode.AUTO -> scaledMaxWidth >= 600.dp
                            ScreenDimensionMode.COMPACT -> false
                            ScreenDimensionMode.WIDE, ScreenDimensionMode.ULTRAWIDE -> true
                        }
                        val isShortScreen = scaledMaxHeight < 500.dp
                        val marginDp = if (state.settings.screenDimensionMode == ScreenDimensionMode.AUTO) {
                            state.settings.screenMarginDp.coerceAtMost(4).dp
                        } else {
                            state.settings.screenMarginDp.dp
                        }
                        val metricsInfo = ScreenMetricsInfo(
                            rawWidthDp = rawWidthDp,
                            rawHeightDp = rawHeightDp,
                            effectiveScale = effectiveScale,
                            isWideActive = isWideScreen
                        )

                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tourTarget("top_status_bar")
                            ) {
                            TopStatusBar(
                                weather = state.weather,
                                connectivity = state.connectivity,
                                hudBackgroundStyle = state.settings.hudBackgroundStyle,
                                hudBackgroundAlpha = effectiveHudBackgroundAlpha,
                                isMiniMapOpen = showMiniMapOverlay,
                                hasGpsLock = state.telemetry.hasGpsLock,
                                isObdConnected = state.telemetry.isObdConnected,
                                selectedCityId = state.settings.selectedCityId,
                                clockDateProvider = clockDateProvider,
                                compassBearingProvider = compassBearingProvider,
                                hasLiveCompassSensor = state.telemetry.hasLiveCompassSensor,
                                latitude = state.telemetry.latitude,
                                longitude = state.telemetry.longitude,
                                compassCustomScale = state.settings.compassCustomScale,
                                showTopCompass = state.settings.showTopCompass,
                                onCompassScaleChange = viewModel::setCompassCustomScale,
                                isCompact = !isWideScreen,
                                canNavigateBack = currentDestination != CockpitDestination.COCKPIT,
                                showTopWeather = state.settings.showTopWeather,
                                showTopDimensions = state.settings.showTopDimensions,
                                showTopConnectivity = state.settings.showTopConnectivity,
                                showTopMiniMap = state.settings.showTopMiniMap,
                                showTopLayoutEditor = state.settings.showTopLayoutEditor,
                                topBarIconsOrder = state.settings.topBarIconsOrder,
                                isEditLayoutMode = isEditLayoutMode,
                                topBarAutoMode = state.settings.topBarAutoMode,
                                topBarIconsAlignment = state.settings.topBarIconsAlignment,
                                topBarIconsScale = state.settings.topBarIconsScale,
                                selectedVehicleBrandId = state.settings.selectedVehicleBrandId,
                                enableLogoBitmap = isPostFirstFrame,
                                onBackToHome = onBackToHomeAction,
                                onOpenVehicleSelector = onOpenVehicleSelectorAction,
                                onOpenLayoutEditor = onOpenLayoutEditorAction,
                                onToggleDirectEditMode = onToggleDirectEditModeAction,
                                onSwapTopIcons = viewModel::swapTopIcons,
                                onOpenScreenDimensions = onOpenScreenDimensionsAction,
                                onRequestLocationPermission = requestLocationPermissions,
                                onOpenObdPicker = openObdPickerWithPermission,
                                onToggleMiniMap = {
                                    val opening = !showMiniMapOverlay
                                    showMiniMapOverlay = opening
                                    if (opening && state.settings.miniMapAutoLaunchGoogleMaps) {
                                        openPreferredNavigationApp(queryOverride = null, adjacentSplit = false)
                                    }
                                },
                                onSelectWeatherCity = viewModel::selectWeatherCity,
                                onRefreshWeather = viewModel::refreshWeather,
                                handsFreeVoiceState = handsFreeVoiceState,
                                onVoiceIndicatorClick = { viewModel.openLiveVoiceChatDialog() }
                            )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clipToBounds()
                                    .padding(horizontal = marginDp, vertical = (marginDp / 2).coerceAtLeast(0.dp))
                            ) {
                                when (currentDestination) {
                                    CockpitDestination.COCKPIT -> {
                                        if (isChromeReady) {
                                            val homeStageState = if (isSolarNightActive) {
                                                remember(state, effectiveHudBackgroundAlpha, effectiveTabBackgroundAlpha) {
                                                    state.copy(
                                                        settings = state.settings.copy(
                                                            hudBackgroundAlpha = effectiveHudBackgroundAlpha,
                                                            tabBackgroundAlpha = effectiveTabBackgroundAlpha
                                                        )
                                                    )
                                                }
                                            } else {
                                                state
                                            }
                                            HomeCockpitStage(
                                            state = homeStageState,
                                            isWide = isWideScreen,
                                            carSplitRatio = state.settings.carSplitRatio,
                                            isShortScreen = isShortScreen,
                                            isEditLayoutMode = isEditLayoutMode,
                                            onEnterEditLayoutMode = { isEditLayoutMode = true },
                                            onExitEditLayoutMode = { isEditLayoutMode = false },
                                            onOpenLayoutEditor = { showLayoutEditorDialog = true },
                                            onResetLayoutToDefault = viewModel::resetLayoutToDefault,
                                            onToggleHomeWidget = viewModel::setHomeWidgetVisible,
                                            onMoveHomeMiddleWidget = viewModel::moveHomeMiddleWidget,
                                            onSwapHomeMiddleWidgets = viewModel::swapHomeMiddleWidgets,
                                            onSetHomeMiddleWidgetScale = viewModel::setHomeMiddleWidgetScale,
                                            onSetMiddleWidgetPosition = viewModel::setMiddleWidgetPosition,
                                            onBringMiddleWidgetToFront = viewModel::bringMiddleWidgetToFront,
                                            onMoveHomeBottomTile = viewModel::moveHomeBottomTile,
                                            onSwapHomeBottomTiles = viewModel::swapHomeBottomTiles,
                                            onCycleSpeedometerStyle = viewModel::cycleSpeedometerStyle,
                                            onSelectSpeedometerStyle = viewModel::selectSpeedometerStyle,
                                            onSelectSpeedometerSize = viewModel::selectSpeedometerSize,
                                            onSetSpeedometerScale = viewModel::setSpeedometerCustomScale,
                                            onSelectSpeedometerBarColor = viewModel::setSpeedometerBarColorPreset,
                                            onSetTripScale = viewModel::setTripCustomScale,
                                            onToggleTripBackgroundTracking = viewModel::setTripBackgroundTrackingEnabled,
                                            onResetTripA = viewModel::resetTripMeter,
                                            onResetTripB = viewModel::resetTripBMeter,
                                            onResetAllTrips = viewModel::resetAllTripMeters,
                                            onResetAllIncludingOdometer = viewModel::resetAllMetersIncludingOdometer,
                                            onSelectHudBackgroundStyle = viewModel::setHudBackgroundStyle,
                                            onHudBackgroundAlphaChange = viewModel::setHudBackgroundAlpha,
                                            onCompassScaleChange = viewModel::setCompassCustomScale,
                                            onSelectWeatherCity = viewModel::selectWeatherCity,
                                            onRefreshWeather = viewModel::refreshWeather,
                                            onSelectWeatherIconStyle = viewModel::setWeatherIconStyle,
                                            onSelectWeatherScreenEffectStyle = viewModel::setWeatherScreenEffectStyle,
                                            onSelectWeatherEffectPreviewMode = viewModel::setWeatherEffectPreviewMode,
                                            onRequestLocationPermission = requestLocationPermissions,
                                            onUpdateVehicleName = viewModel::setVehicleName,
                                            onSetCarOrientation = viewModel::setCarOrientation,
                                            onToggleHazardFlasher = viewModel::toggleHazardFlasher,
                                            onCycleStreetSpeedLimit = viewModel::cycleStreetSpeedLimit,
                                            onToggleGpsAutoSpeedLimit = viewModel::setGpsAutoSpeedLimit,
                                            onToggleOverspeedAlert = viewModel::setOverspeedAlertEnabled,
                                            onToggleSpeedAlertSound = viewModel::setSpeedAlertSoundEnabled,
                                            onStopAlertTone = viewModel::stopAlertTone,
                                            onDismissAlerts = viewModel::dismissActiveAlerts,
                                            onDismissTireAlert = viewModel::dismissTirePressureAlert,
                                            onTriggerOneTapUpdate = { url ->
                                                viewModel.triggerOneTapAppUpdate(
                                                    preferredUrl = url,
                                                    checkFirstIfNeeded = (url == null)
                                                )
                                            },
                                            onInstallUpdateFallback = viewModel::installPendingApkViaSystemChooser,
                                            onDismissUpdateBanner = viewModel::dismissHomeUpdateBanner,
                                            onNavigate = {
                                                isEditLayoutMode = false
                                                customizationSection = CustomizationSection.DEFAULT
                                                currentDestination = it
                                            },
                                            onOpenThemes = {
                                                isEditLayoutMode = false
                                                customizationSection = CustomizationSection.THEMES
                                                currentDestination = CockpitDestination.CUSTOMIZE
                                            },
                                            onOpenSmartLibrary = { viewModel.openSmartLibrary() },
                                            onOpenOffRoadMode = {
                                                isEditLayoutMode = false
                                                isOffRoadModeOpen = true
                                            },
                                            roadHazardsCount = roadHazards.size,
                                            onQuickCaptureRoadHazard = {
                                                if (!state.hasLocationPermission) {
                                                    requestLocationPermissions()
                                                    Toast.makeText(context, "يرجى تفعيل صلاحية GPS أولاً لحفظ نقطة التنبيه", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    val saved = viewModel.quickCaptureRoadHazardNow()
                                                    if (!saved) {
                                                        Toast.makeText(context, "بانتظار إشارة GPS لحفظ موقع التنبيه…", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            onOpenRoadHazardsManager = { showRoadHazardsManagerDialog = true },
                                            availableStageHeightDp = (scaledMaxHeight - 132.dp).coerceAtLeast(220.dp),
                                            availableStageWidthDp = (scaledMaxWidth - state.settings.leftDockSafePaddingDp.dp - marginDp * 2).coerceAtLeast(280.dp),
                                            isPostFirstFrame = isPostFirstFrame,
                                            speedKmhProvider = speedKmhProvider,
                                            rpmProvider = rpmProvider,
                                                compassBearingProvider = compassBearingProvider,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }

                                    CockpitDestination.APPS -> {
                                        DeviceAppsScreen(
                                            apps = state.deviceApps,
                                            isLoading = state.isDeviceAppsLoading,
                                            onRefreshApps = viewModel::refreshDeviceApps,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    CockpitDestination.MAINTENANCE -> {
                                        MaintenanceDashboardScreen(
                                            odometerKm = state.settings.odometerKm,
                                            tripKm = state.settings.tripKm,
                                            cards = state.maintenanceCards,
                                            history = state.serviceHistory,
                                            onUpdateOdometer = viewModel::updateOdometer,
                                            onAddDemoMileage = viewModel::addDemoMileage,
                                            onResetTrip = viewModel::resetTripMeter,
                                            onResetItem = viewModel::resetMaintenanceItem,
                                            onUpdateInterval = viewModel::updateMaintenanceInterval,
                                            onAddCustomReminder = viewModel::addCustomMaintenanceReminder,
                                            onUpdateCustomReminder = viewModel::updateCustomMaintenanceReminder,
                                            onDeleteCustomReminder = viewModel::deleteCustomMaintenanceReminder,
                                            istimaraExpiryIso = state.settings.istimaraExpiryIso,
                                            insuranceExpiryIso = state.settings.insuranceExpiryIso,
                                            fahasExpiryIso = state.settings.fahasExpiryIso,
                                            onSaveVehicleDocument = viewModel::setVehicleDocumentExpiry,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    CockpitDestination.NAVIGATION -> {
                                        NavigationTabHost(
                                            viewModel = viewModel,
                                            hasLocationPermission = state.hasLocationPermission,
                                            isInternetConnected = state.connectivity.isInternetConnected,
                                            preferredNavAppPackage = state.settings.preferredNavigationAppPackage,
                                            deviceApps = state.deviceApps,
                                            onSelectPreferredNavApp = viewModel::setPreferredNavigationAppPackage,
                                            onOpenPreferredNavApp = { query, adjacent ->
                                                openPreferredNavigationApp(queryOverride = query, adjacentSplit = adjacent)
                                            },
                                            onRequestLocationPermission = requestLocationPermissions
                                        )
                                    }

                                    CockpitDestination.MEDIA -> {
                                        MediaScreen(
                                            music = state.music,
                                            onSelectCategory = viewModel::selectQuranCategory,
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onNext = viewModel::nextTrack,
                                            onPrevious = viewModel::previousTrack,
                                            onSelectTrack = viewModel::selectTrack,
                                            onSeek = viewModel::seekMusic,
                                            onVolumeChange = viewModel::setMusicVolume,
                                            onToggleShuffle = viewModel::toggleMusicShuffle,
                                            onToggleRepeat = viewModel::toggleMusicRepeat,
                                            onAddLocalAudio = viewModel::addLocalAudioFile,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    CockpitDestination.VEHICLE -> {
                                        VehicleTelemetryScreen(
                                            state = state,
                                            isWide = isWideScreen,
                                            onSelectSpeedometerStyle = viewModel::selectSpeedometerStyle,
                                            onSelectSpeedometerSize = viewModel::selectSpeedometerSize,
                                            onSetCarOrientation = viewModel::setCarOrientation,
                                            onToggleHazardFlasher = viewModel::toggleHazardFlasher,
                                            onToggleReactiveDrivingEffects = viewModel::setCarReactiveDrivingEffectsEnabled,
                                            onToggleTireTest = viewModel::toggleLowTirePressureDemo,
                                            onToggleObdAutoConnect = viewModel::setObdAutoConnect,
                                            onSelectObdAdapterType = viewModel::setObdAdapterType,
                                            onOpenObdDevicePicker = openObdPickerWithPermission,
                                            onAutoConnectObdNow = viewModel::autoConnectObdNow,
                                            onDisconnectObd = viewModel::disconnectObd,
                                            gearboxDiagnosticState = gearboxDiagnosticState,
                                            onDiagnoseGearboxTemp = viewModel::diagnoseGearboxTempSensor,
                                            rawObdSpeedKmhProvider = rawObdSpeedKmhProvider,
                                            onSpeedCalibrationPercentChange = viewModel::setSpeedCalibrationPercent,
                                            onSpeedCalibrationOffsetChange = viewModel::setSpeedCalibrationOffsetKmh,
                                            onResetSpeedCalibration = viewModel::resetSpeedCalibration,
                                            bcmDiagnosticState = bcmDiagnosticState,
                                            onDiagnoseBcmLights = viewModel::diagnoseBcmLightingAndSignals,
                                            onSelectLightSourceMode = viewModel::setLightSourceMode,
                                            onToggleObdTurnSignalSync = viewModel::setObdTurnSignalSyncEnabled,
                                            onToggleCanbusListener = viewModel::setCanbusListenerEnabled,
                                            tpmsDiscoveryState = tpmsDiscoveryState,
                                            onDiscoverAndBindTpms = viewModel::discoverAndBindTpms,
                                            onSelectNextTpmsCandidate = viewModel::selectNextTpmsCandidate,
                                            onClearBoundTpms = viewModel::clearBoundTpmsProfile,
                                            onQuickTestTpms220210 = viewModel::quickTestTpms220210,
                                            onOpenDtcScanner = { showObdDtcDialog = true },
                                            onOpenOffRoadMode = { isOffRoadModeOpen = true },
                                            speedKmhProvider = speedKmhProvider,
                                            rpmProvider = rpmProvider,
                                            compassBearingProvider = compassBearingProvider,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    CockpitDestination.CUSTOMIZE -> {
                                        CockpitCustomizationTabHost(
                                            state = state,
                                            solarDisplayState = solarDisplayState,
                                            viewModel = viewModel,
                                            gearboxDiagnosticState = gearboxDiagnosticState,
                                            bcmDiagnosticState = bcmDiagnosticState,
                                            tpmsDiscoveryState = tpmsDiscoveryState,
                                            rawObdSpeedKmhProvider = rawObdSpeedKmhProvider,
                                            calibratedSpeedKmhProvider = speedKmhProvider,
                                            screenMetrics = metricsInfo,
                                            selectedSection = customizationSection,
                                            onSelectSection = { customizationSection = it },
                                            isEditLayoutMode = isEditLayoutMode,
                                            onToggleEditLayoutMode = {
                                                isEditLayoutMode = it
                                                if (it) currentDestination = CockpitDestination.COCKPIT
                                            },
                                            onNavigate = {
                                                isEditLayoutMode = false
                                                customizationSection = CustomizationSection.DEFAULT
                                                currentDestination = it
                                            },
                                            onOpenVehicleSelector = { showVehicleSelectorDialog = true },
                                            onOpenObdDevicePicker = openObdPickerWithPermission,
                                            onRequestLocationPermission = requestLocationPermissions,
                                            backupRestoreState = backupRestoreState,
                                            onExportBackup = {
                                                viewModel.clearBackupRestoreStatus()
                                                exportBackupLauncher.launch(CockpitBackupManager.suggestedBackupFileName())
                                            },
                                            onImportBackup = {
                                                viewModel.clearBackupRestoreStatus()
                                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                            },
                                            onToggleHelpInquiryBadge = { enabled ->
                                                viewModel.setHelpInquiryBadgeEnabled(enabled)
                                                if (enabled) {
                                                    openTapExplainForContext(
                                                        targetDestination = CockpitDestination.COCKPIT,
                                                        openOffRoad = false
                                                    )
                                                } else {
                                                    isTapExplainModeOpen = false
                                                    Toast.makeText(
                                                        context,
                                                        "تم إيقاف أيقونة الاستعلام التفاعلي",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            onStartFullInteractiveTour = {
                                                openInteractiveTourAtStep(targetIndex = 0, firstRun = false)
                                            },
                                            onOpenTapExplainMode = {
                                                openTapExplainForContext(
                                                    targetDestination = CockpitDestination.COCKPIT,
                                                    openOffRoad = false
                                                )
                                            },
                                            onOpenGuideAtStep = { stepIdx ->
                                                openInteractiveTourAtStep(targetIndex = stepIdx, firstRun = false)
                                            }
                                        )
                                    }

                                    CockpitDestination.PHONE -> {
                                        PhoneDialerScreen(
                                            connectivity = state.connectivity,
                                            hudBackgroundStyle = state.settings.hudBackgroundStyle,
                                            hudBackgroundAlpha = effectiveHudBackgroundAlpha,
                                            preferredPhoneAppPackage = state.settings.preferredPhoneAppPackage,
                                            onSelectPreferredPhoneApp = viewModel::setPreferredPhoneAppPackage,
                                            onRequestBluetoothPermission = {
                                                bluetoothPermissionLauncher.launch(bluetoothPermissions)
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }

                            val oilRemainingPercent = state.maintenanceCards
                                .firstOrNull { it.entity.id == "engine_oil" }?.remainingPercent ?: 100
                            val dockRenderState = remember(
                                state.settings.tabColors,
                                state.settings.bottomBarUnifiedColorArgb,
                                state.settings.hudBackgroundStyle,
                                effectiveTabBackgroundAlpha,
                                state.settings.bottomBarIconsScale,
                                state.settings.visibleDockTabs,
                                state.deviceApps,
                                state.settings.preferredNavigationAppPackage,
                                state.music.currentTrack.title,
                                oilRemainingPercent,
                                state.telemetry.engineTempC,
                                state.telemetry.frontLeftTire.pressurePsi,
                                state.connectivity.isBluetoothConnected
                            ) {
                                BottomDockRenderState(
                                    tabColors = state.settings.tabColors,
                                    bottomBarUnifiedColorArgb = state.settings.bottomBarUnifiedColorArgb,
                                    hudBackgroundStyle = state.settings.hudBackgroundStyle,
                                    tabBackgroundAlpha = effectiveTabBackgroundAlpha,
                                    bottomBarIconsScale = state.settings.bottomBarIconsScale,
                                    visibleDockTabs = state.settings.visibleDockTabs,
                                    deviceAppsCount = state.deviceApps.size,
                                    currentTrackTitle = state.music.currentTrack.title,
                                    oilRemainingPercent = oilRemainingPercent,
                                    engineTempC = state.telemetry.engineTempC,
                                    frontLeftTirePsi = state.telemetry.frontLeftTire.pressurePsi,
                                    isBluetoothConnected = state.connectivity.isBluetoothConnected,
                                    deviceApps = state.deviceApps,
                                    preferredNavigationAppPackage = state.settings.preferredNavigationAppPackage
                                )
                            }

                            if (isChromeReady) {
                                BottomCarbonDock(
                                    currentDestination = currentDestination,
                                    dockState = dockRenderState,
                                    isShortScreen = isShortScreen,
                                    isEditLayoutMode = isEditLayoutMode,
                                    availableWidthDp = (scaledMaxWidth - state.settings.leftDockSafePaddingDp.dp).coerceAtLeast(240.dp),
                                    onSelect = onDockSelectAction,
                                    onLaunchExternalNavigation = onLaunchExternalNavigationAction,
                                    onSelectPreferredNavApp = viewModel::setPreferredNavigationAppPackage,
                                    onOpenLayoutEditor = onOpenLayoutEditorAction,
                                    onMoveDockTab = viewModel::moveDockTab,
                                    onMoveDockTabToIndex = viewModel::moveDockTabToIndex,
                                    onSwapDockTabs = viewModel::swapDockTabs,
                                    onSetDockTabVisible = viewModel::setDockTabVisible,
                                    onAddDockAppShortcut = viewModel::addDockAppShortcut,
                                    onReplaceDockItemWithApp = viewModel::replaceDockItemWithApp,
                                    modifier = Modifier.zIndex(20f)
                                )
                            }
                        }

                        val activeAccent = LocalCockpitAccent.current
                        val miniMapGlassColor = resolveHudGlassColor(
                            style = state.settings.hudBackgroundStyle,
                            accent = activeAccent,
                            alpha = effectiveHudBackgroundAlpha
                        )
                        val preferredNavLabel = remember(
                            state.settings.preferredNavigationAppPackage,
                            state.deviceApps
                        ) {
                            com.example.data.apps.resolvePreferredNavigationDisplayName(
                                preferredPackage = state.settings.preferredNavigationAppPackage,
                                installedApps = state.deviceApps
                            )
                        }
                        AnimatedVisibility(
                            visible = showMiniMapOverlay,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 62.dp, start = 10.dp, end = 10.dp)
                        ) {
                            FloatingMiniMapOverlayHost(
                                viewModel = viewModel,
                                hasLocationPermission = state.hasLocationPermission,
                                isInternetConnected = state.connectivity.isInternetConnected,
                                surfaceColor = miniMapGlassColor,
                                maxStageWidthDp = (scaledMaxWidth - 20.dp).coerceAtLeast(300.dp),
                                maxStageHeightDp = (scaledMaxHeight - 116.dp).coerceAtLeast(280.dp),
                                widthFraction = state.settings.miniMapWidthFraction,
                                heightFraction = state.settings.miniMapHeightFraction,
                                autoLaunchGoogleMaps = state.settings.miniMapAutoLaunchGoogleMaps,
                                onResizeFractions = viewModel::setMiniMapSizeFractions,
                                onToggleAutoLaunchGoogleMaps = viewModel::setMiniMapAutoLaunchGoogleMaps,
                                onRequestLocationPermission = requestLocationPermissions,
                                onExpandFullMap = {
                                    showMiniMapOverlay = false
                                    currentDestination = CockpitDestination.NAVIGATION
                                },
                                onOpenGoogleMaps = { query, adjacent ->
                                    openPreferredNavigationApp(queryOverride = query, adjacentSplit = adjacent)
                                },
                                preferredNavAppLabel = preferredNavLabel,
                                onOpenNavAppPicker = { showNavAppPickerDialog = true },
                                onDismiss = { showMiniMapOverlay = false }
                            )
                        }

                        if (showScreenDimensionsDialog) {
                            ScreenDimensionsDialog(
                                settings = state.settings,
                                metrics = metricsInfo,
                                onSelectMode = viewModel::setScreenDimensionMode,
                                onToggleAutoScale = viewModel::setAutoUiScale,
                                onManualScaleChange = viewModel::setManualUiScale,
                                onCarSplitChange = viewModel::setCarSplitRatio,
                                onMarginChange = viewModel::setScreenMarginDp,
                                onLeftDockSafePaddingChange = viewModel::setLeftDockSafePaddingDp,
                                onToggleTopBarAutoMode = viewModel::setTopBarAutoMode,
                                onSelectTopBarAlignment = viewModel::setTopBarIconsAlignment,
                                onTopBarScaleChange = viewModel::setTopBarIconsScale,
                                onResetAuto = viewModel::resetScreenDimensionsToAuto,
                                onDismiss = { showScreenDimensionsDialog = false }
                            )
                        }

                        if (showLayoutEditorDialog) {
                            CockpitLayoutEditorDialog(
                                settings = state.settings,
                                isEditLayoutMode = isEditLayoutMode,
                                onToggleEditLayoutMode = {
                                    isEditLayoutMode = it
                                    if (it) currentDestination = CockpitDestination.COCKPIT
                                },
                                onSetDockTabVisible = viewModel::setDockTabVisible,
                                onMoveDockTab = viewModel::moveDockTab,
                                onSetHomeWidgetVisible = viewModel::setHomeWidgetVisible,
                                onMoveHomeMiddleWidget = viewModel::moveHomeMiddleWidget,
                                onMoveHomeBottomTile = viewModel::moveHomeBottomTile,
                                onSetTopIconVisible = viewModel::setTopIconVisible,
                                onMoveTopIcon = viewModel::moveTopIcon,
                                onNavigate = {
                                    showMiniMapOverlay = false
                                    isEditLayoutMode = false
                                    customizationSection = CustomizationSection.DEFAULT
                                    currentDestination = it
                                },
                                onResetLayout = viewModel::resetLayoutToDefault,
                                onDismiss = { showLayoutEditorDialog = false }
                            )
                        }

                        if (showObdDeviceDialog) {
                            Obd2DevicePickerDialog(
                                settings = state.settings,
                                obdSnapshot = state.obdSnapshot,
                                devices = state.obdDevices,
                                onScanDevices = {
                                    if (hasBluetoothPermissions()) {
                                        viewModel.scanObdDevices()
                                    } else {
                                        bluetoothPermissionLauncher.launch(bluetoothPermissions)
                                    }
                                },
                                onSelectDevice = viewModel::connectObdDevice,
                                onConnectWifi = viewModel::connectObdWifi,
                                onSelectAdapterType = viewModel::setObdAdapterType,
                                onToggleAutoConnect = viewModel::setObdAutoConnect,
                                onDisconnect = viewModel::disconnectObd,
                                onDismiss = { showObdDeviceDialog = false }
                            )
                        }

                        if (showVehicleSelectorDialog) {
                            VehicleSelectorDialog(
                                settings = state.settings,
                                onConfirmSelection = viewModel::setSelectedVehicleProfile,
                                onDismiss = { showVehicleSelectorDialog = false }
                            )
                        }

                        if (showNavAppPickerDialog) {
                            com.example.ui.components.NavigationAppPickerDialog(
                                currentPreferredPackage = state.settings.preferredNavigationAppPackage,
                                deviceApps = state.deviceApps,
                                onSelectNavigationApp = viewModel::setPreferredNavigationAppPackage,
                                onLaunchNow = {
                                    openPreferredNavigationApp(queryOverride = null, adjacentSplit = false)
                                },
                                onDismiss = { showNavAppPickerDialog = false }
                            )
                        }

                        SmartFiveSecondBannerOverlay(
                            banner = state.activeSmartBanner,
                            settings = state.settings,
                            onDismiss = viewModel::dismissSmartBanner,
                            onReadMore = viewModel::openReaderFromActiveBanner,
                            onSpeakAthkar = viewModel::speakAthkarEntry,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 62.dp, start = 14.dp, end = 14.dp)
                        )

                        com.example.ui.components.ProactiveAdvisorCardOverlay(
                            alert = if (state.activeSmartBanner == null) activeProactiveAlert else null,
                            settings = state.settings,
                            onSpeakAlert = viewModel::speakProactiveAlert,
                            onExecuteAction = viewModel::executeProactiveAlertAction,
                            onDismiss = viewModel::dismissProactiveAlert,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 64.dp, start = 14.dp, end = 14.dp)
                                .zIndex(82f)
                        )

                        CockpitProOverlaysHost(
                            state = state,
                            viewModel = viewModel,
                            vehicleSpecsState = vehicleSpecsState,
                            isVinDialogOpen = isVinDialogOpen,
                            vinDecodeUiState = vinDecodeUiState,
                            showObdDtcDialog = showObdDtcDialog,
                            obdDtcScanState = obdDtcScanState,
                            obdDtcClearState = obdDtcClearState,
                            obdDtcAiExplainState = obdDtcAiExplainState,
                            voiceState = voiceRecognizerState,
                            copilotCommandState = advisorCommandState,
                            pendingCallConfirmation = pendingCallConfirmation,
                            initialSmartLibraryTab = smartLibraryInitialTab,
                            fastChatMessages = fastChatMessages,
                            isFastChatStreaming = isFastChatStreaming,
                            handsFreeVoiceState = handsFreeVoiceState,
                            onToggleWakeWord = toggleWakeWordAction,
                            onRequestMicAndListen = { requestMicAndListenAction(false) },
                            onOpenWebSearchExternal = { query ->
                                if (!com.example.data.advisor.SmartAdvisorActionRouter.launchWebSearch(context, query)) {
                                    Toast.makeText(context, "تعذر فتح المتصفح على هذه الشاشة", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onConfirmPendingCall = { pending ->
                                viewModel.dismissCallConfirmation()
                                val ok = com.example.data.advisor.SmartAdvisorActionRouter.placeConfirmedCall(
                                    context = context,
                                    phoneNumber = pending.phoneNumber,
                                    preferredPhoneAppPackage = state.settings.preferredPhoneAppPackage
                                )
                                if (!ok) {
                                    Toast.makeText(context, "تعذر بدء الاتصال بـ ${pending.displayName}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDismissObdDtc = {
                                showObdDtcDialog = false
                                viewModel.resetObdDtcClearState()
                            },
                            onRequestLocationPermission = requestLocationPermissions
                        )

                        if (isOffRoadModeOpen) {
                            OffRoadFullScreenHost(
                                state = state,
                                viewModel = viewModel,
                                onExitToNormalMode = { isOffRoadModeOpen = false },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(80f)
                            )
                        }

                        com.example.ui.components.RoadHazardApproachingBanner(
                            alert = activeRoadHazardAlert,
                            onDeleteFixedHazard = { id ->
                                viewModel.deleteRoadHazard(id)
                                Toast.makeText(context, "تم حذف النقطة بنجاح ✓", Toast.LENGTH_SHORT).show()
                            },
                            onDismissPass = viewModel::dismissActiveRoadHazardPass,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 60.dp, start = 14.dp, end = 14.dp)
                                .zIndex(85f)
                        )

                        com.example.ui.components.RoadHazardQuickTypeBar(
                            capture = pendingQuickHazardCapture,
                            onSelectType = viewModel::updateCapturedHazardType,
                            onSelectCameraSpeedLimit = viewModel::updateCapturedHazardSpeedLimit,
                            onToggleBidirectional = viewModel::toggleRoadHazardBidirectional,
                            onUndoCapture = { id ->
                                viewModel.deleteRoadHazard(id)
                                Toast.makeText(context, "تم التراجع وحذف النقطة", Toast.LENGTH_SHORT).show()
                            },
                            onDismiss = viewModel::dismissQuickHazardCaptureBar,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 86.dp, start = 14.dp, end = 14.dp)
                                .zIndex(88f)
                        )

                        if (showRoadHazardsManagerDialog) {
                            com.example.ui.components.RoadHazardsManagerDialog(
                                hazards = roadHazards,
                                currentLat = state.telemetry.latitude,
                                currentLon = state.telemetry.longitude,
                                radarEnabled = state.settings.roadHazardRadarEnabled,
                                voiceEnabled = state.settings.roadHazardVoiceEnabled,
                                backOffsetEnabled = state.settings.roadHazardBackOffsetEnabled,
                                onToggleRadarEnabled = viewModel::setRoadHazardRadarEnabled,
                                onToggleVoiceEnabled = viewModel::setRoadHazardVoiceEnabled,
                                onToggleBackOffsetEnabled = viewModel::setRoadHazardBackOffsetEnabled,
                                onQuickCaptureNow = {
                                    if (!state.hasLocationPermission) {
                                        requestLocationPermissions()
                                        Toast.makeText(context, "يرجى تفعيل صلاحية GPS أولاً", Toast.LENGTH_SHORT).show()
                                    } else if (!viewModel.quickCaptureRoadHazardNow()) {
                                        Toast.makeText(context, "بانتظار إشارة GPS لحفظ موقع التنبيه…", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onToggleHazardBidirectional = viewModel::toggleRoadHazardBidirectional,
                                onDeleteHazard = { id ->
                                    viewModel.deleteRoadHazard(id)
                                    Toast.makeText(context, "تم حذف نقطة التحذير", Toast.LENGTH_SHORT).show()
                                },
                                onImportHazardsJson = viewModel::importRoadHazardsFromJson,
                                onDismiss = { showRoadHazardsManagerDialog = false }
                            )
                        }

                        val effectiveFloatingVoiceState = when {
                            handsFreeVoiceState.mode == com.example.data.audio.HandsFreeVoiceMode.ACTIVE_COMMAND ||
                                handsFreeVoiceState.mode == com.example.data.audio.HandsFreeVoiceMode.FOLLOW_UP ->
                                com.example.data.audio.VoiceRecognizerUiState.Listening(
                                    partialText = handsFreeVoiceState.partialText,
                                    rmsDb = handsFreeVoiceState.rmsDb
                                )
                            else -> voiceRecognizerState
                        }
                        com.example.ui.components.DraggableFloatingVoiceCopilotOverlay(
                            visible = isChromeReady &&
                                !isInteractiveTourOpen &&
                                !isTapExplainModeOpen &&
                                !isEditLayoutMode &&
                                !isOffRoadModeOpen &&
                                currentDestination == CockpitDestination.COCKPIT,
                            voiceState = effectiveFloatingVoiceState,
                            savedXFrac = state.settings.floatingAdvisorPosXFrac,
                            savedYFrac = state.settings.floatingAdvisorPosYFrac,
                            onCommitPosition = viewModel::setFloatingAdvisorPosition,
                            onClick = {
                                if (effectiveFloatingVoiceState is com.example.data.audio.VoiceRecognizerUiState.Listening ||
                                    handsFreeVoiceState.mode == com.example.data.audio.HandsFreeVoiceMode.SPEAKING
                                ) {
                                    viewModel.cancelVoiceCopilotListening()
                                } else {
                                    requestMicAndListenAction(true)
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(92f)
                        )

                        AnimatedVisibility(
                            visible = state.settings.helpInquiryBadgeEnabled &&
                                !isInteractiveTourOpen &&
                                !isTapExplainModeOpen &&
                                !isEditLayoutMode,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = 86.dp, end = 14.dp)
                                .zIndex(92f)
                        ) {
                            InteractiveHelpInquiryFab(
                                onClick = {
                                    openTapExplainForContext(
                                        targetDestination = currentDestination,
                                        openOffRoad = isOffRoadModeOpen
                                    )
                                }
                            )
                        }

                        if (isTapExplainModeOpen) {
                            TapExplainOverlayHost(
                                viewModel = viewModel,
                                currentDestination = currentDestination,
                                isOffRoadOpen = isOffRoadModeOpen,
                                onJumpToTabContext = { targetDest, openOffRoad ->
                                    currentDestination = targetDest
                                    isOffRoadModeOpen = openOffRoad
                                },
                                onSwitchToFullGuidedTour = {
                                    val contextualStep = InteractiveTourCatalog.resolveStepIndexForContext(
                                        destination = currentDestination,
                                        isOffRoadOpen = isOffRoadModeOpen
                                    )
                                    openInteractiveTourAtStep(targetIndex = contextualStep, firstRun = false)
                                },
                                onDismiss = {
                                    isTapExplainModeOpen = false
                                    viewModel.markInteractiveTourCompleted(true)
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(118f)
                            )
                        }

                        if (isInteractiveTourOpen) {
                            InteractiveTourOverlayHost(
                                viewModel = viewModel,
                                stepIndex = interactiveTourStepIndex,
                                isFirstRunMode = isFirstRunTourSession,
                                helpInquiryBadgeEnabled = state.settings.helpInquiryBadgeEnabled,
                                onSelectStepIndex = { nextIdx ->
                                    val safeIdx = nextIdx.coerceIn(0, InteractiveTourCatalog.steps.lastIndex)
                                    interactiveTourStepIndex = safeIdx
                                    val step = InteractiveTourCatalog.steps[safeIdx]
                                    isEditLayoutMode = false
                                    currentDestination = step.destination
                                    isOffRoadModeOpen = step.opensOffRoadContext
                                },
                                onToggleHelpInquiryBadge = viewModel::setHelpInquiryBadgeEnabled,
                                onEnterTapExplainMode = {
                                    val step = InteractiveTourCatalog.steps[
                                        interactiveTourStepIndex.coerceIn(0, InteractiveTourCatalog.steps.lastIndex)
                                    ]
                                    viewModel.markInteractiveTourCompleted(true)
                                    openTapExplainForContext(
                                        targetDestination = step.destination,
                                        openOffRoad = step.opensOffRoadContext
                                    )
                                },
                                onFinishOrDismiss = {
                                    val wasFirstRun = isFirstRunTourSession
                                    isInteractiveTourOpen = false
                                    isFirstRunTourSession = false
                                    viewModel.markInteractiveTourCompleted(true)
                                    if (wasFirstRun) {
                                        isOffRoadModeOpen = false
                                        currentDestination = CockpitDestination.COCKPIT
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(120f)
                            )
                        }
                    }
                }

                val effectiveEyeComfortLevel = if (
                    state.settings.autoDayNightEnabled && solarDisplayState.isNight
                ) {
                    maxOf(state.settings.eyeComfortLevel, state.settings.autoNightEyeComfortLevel)
                } else {
                    state.settings.eyeComfortLevel
                }
                if (effectiveEyeComfortLevel > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFFF9800).copy(alpha = effectiveEyeComfortLevel * 0.14f))
                    )
                }
            }
        }
    }
}

@Composable
private fun CockpitCustomizationTabHost(
    state: CockpitUiState,
    solarDisplayState: SolarDisplayState,
    viewModel: CockpitViewModel,
    gearboxDiagnosticState: com.example.data.telemetry.GearboxDiagnosticUiState,
    bcmDiagnosticState: com.example.data.telemetry.BcmDiagnosticUiState,
    tpmsDiscoveryState: com.example.data.telemetry.TpmsDiscoveryUiState,
    rawObdSpeedKmhProvider: () -> Int?,
    calibratedSpeedKmhProvider: () -> Int,
    screenMetrics: ScreenMetricsInfo,
    selectedSection: CustomizationSection,
    onSelectSection: (CustomizationSection) -> Unit,
    isEditLayoutMode: Boolean,
    onToggleEditLayoutMode: (Boolean) -> Unit,
    onNavigate: (CockpitDestination) -> Unit,
    onOpenVehicleSelector: () -> Unit,
    onOpenObdDevicePicker: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    backupRestoreState: com.example.data.backup.BackupRestoreUiState,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onToggleHelpInquiryBadge: (Boolean) -> Unit,
    onStartFullInteractiveTour: () -> Unit,
    onOpenTapExplainMode: () -> Unit,
    onOpenGuideAtStep: (Int) -> Unit
) {
    val lastPuckVoiceStatusAr by viewModel.lastPuckVoiceStatusAr.collectAsStateWithLifecycle()
    val geminiKeyPoolStatus by viewModel.geminiKeyPoolStatus.collectAsStateWithLifecycle()
    CustomizationScreen(
        settings = state.settings,
        screenMetrics = screenMetrics,
        selectedSection = selectedSection,
        onSelectSection = onSelectSection,
        isEditLayoutMode = isEditLayoutMode,
        onToggleEditLayoutMode = onToggleEditLayoutMode,
        onSetDockTabVisible = viewModel::setDockTabVisible,
        onMoveDockTab = viewModel::moveDockTab,
        onSetHomeWidgetVisible = viewModel::setHomeWidgetVisible,
        onMoveHomeMiddleWidget = viewModel::moveHomeMiddleWidget,
        onMoveHomeBottomTile = viewModel::moveHomeBottomTile,
        onSetTopIconVisible = viewModel::setTopIconVisible,
        onMoveTopIcon = viewModel::moveTopIcon,
        onResetLayoutToDefault = viewModel::resetLayoutToDefault,
        onNavigate = onNavigate,
        onTripScaleChange = viewModel::setTripCustomScale,
        onToggleTripBackgroundTracking = viewModel::setTripBackgroundTrackingEnabled,
        onResetAllTrips = viewModel::resetAllTripMeters,
        onApplyReadyThemePreset = viewModel::applyReadyThemePreset,
        onSelectBackgroundScene = viewModel::selectBackgroundScene,
        onSelectAccentTheme = viewModel::selectAccentTheme,
        onSetTabColor = viewModel::setTabColor,
        onSetAllTabsColor = viewModel::setAllTabsColor,
        onSetCustomAccentColor = viewModel::setCustomAccentColor,
        onSetTopIconsColor = viewModel::setTopIconsColor,
        onSetMiddleIconsColor = viewModel::setMiddleIconsColor,
        onSetBottomBarUnifiedColor = viewModel::setBottomBarUnifiedColor,
        onSetUnifiedAllColors = viewModel::setUnifiedAllColors,
        onResetCustomColorsToDefault = viewModel::resetCustomColorsToThemeDefault,
        onHudBackgroundStyleChange = viewModel::setHudBackgroundStyle,
        onAllTransparencyChange = viewModel::setAllTransparency,
        onHudBackgroundAlphaChange = viewModel::setHudBackgroundAlpha,
        onTabBackgroundAlphaChange = viewModel::setTabBackgroundAlpha,
        onCompassScaleChange = viewModel::setCompassCustomScale,
        onUpdateVehicleName = viewModel::setVehicleName,
        onOpenVehicleSelector = onOpenVehicleSelector,
        onToggleReactiveDrivingEffects = viewModel::setCarReactiveDrivingEffectsEnabled,
        onSelectSpeedometerStyle = viewModel::selectSpeedometerStyle,
        onSelectSpeedometerSize = viewModel::selectSpeedometerSize,
        onSpeedometerCustomScaleChange = viewModel::setSpeedometerCustomScale,
        onSelectSpeedometerBarColor = viewModel::setSpeedometerBarColorPreset,
        onSelectWeatherIconStyle = viewModel::setWeatherIconStyle,
        onSelectWeatherScreenEffectStyle = viewModel::setWeatherScreenEffectStyle,
        onSelectWeatherEffectPreviewMode = viewModel::setWeatherEffectPreviewMode,
        onSelectScreenMode = viewModel::setScreenDimensionMode,
        onToggleAutoUiScale = viewModel::setAutoUiScale,
        onManualUiScaleChange = viewModel::setManualUiScale,
        onCarSplitRatioChange = viewModel::setCarSplitRatio,
        onScreenMarginChange = viewModel::setScreenMarginDp,
        onLeftDockSafePaddingChange = viewModel::setLeftDockSafePaddingDp,
        onToggleTopBarAutoMode = viewModel::setTopBarAutoMode,
        onSelectTopBarAlignment = viewModel::setTopBarIconsAlignment,
        onTopBarScaleChange = viewModel::setTopBarIconsScale,
        onMiddleBarScaleChange = viewModel::setMiddleBarIconsScale,
        onBottomBarScaleChange = viewModel::setBottomBarIconsScale,
        onAllBarsScaleChange = viewModel::setAllBarsIconsScale,
        onResetBarsScaleToDefault = viewModel::resetBarsIconsScaleToDefault,
        onResetScreenDimensionsAuto = viewModel::resetScreenDimensionsToAuto,
        onSelectFontFamily = viewModel::setFontFamilyPreset,
        onFontScaleChange = viewModel::setFontScaleMultiplier,
        onToggleBoldText = viewModel::setBoldTextEnabled,
        onSelectFontColor = viewModel::setFontColorPreset,
        onEyeComfortChange = viewModel::setEyeComfortLevel,
        onPressureUnitChange = viewModel::setTirePressureUnit,
        onSpeedLimitChange = viewModel::setSpeedLimitKmh,
        onToggleGpsAutoSpeedLimit = viewModel::setGpsAutoSpeedLimit,
        onToggleOverspeedAlert = viewModel::setOverspeedAlertEnabled,
        onToggleSpeedAlertSound = viewModel::setSpeedAlertSoundEnabled,
        onEngineTempWarningChange = viewModel::setEngineTempWarningC,
        onGearboxTempWarningChange = viewModel::setGearboxTempWarningC,
        onTirePressureAlertPsiChange = viewModel::setTirePressureAlertPsi,
        onToggleTireTest = viewModel::toggleLowTirePressureDemo,
        obdSnapshot = state.obdSnapshot,
        onToggleObdAutoConnect = viewModel::setObdAutoConnect,
        onSelectObdAdapterType = viewModel::setObdAdapterType,
        onOpenObdDevicePicker = onOpenObdDevicePicker,
        onAutoConnectObdNow = viewModel::autoConnectObdNow,
        onDisconnectObd = viewModel::disconnectObd,
        gearboxDiagnosticState = gearboxDiagnosticState,
        onDiagnoseGearboxTemp = viewModel::diagnoseGearboxTempSensor,
        rawObdSpeedKmhProvider = rawObdSpeedKmhProvider,
        calibratedSpeedKmhProvider = calibratedSpeedKmhProvider,
        onSpeedCalibrationPercentChange = viewModel::setSpeedCalibrationPercent,
        onSpeedCalibrationOffsetChange = viewModel::setSpeedCalibrationOffsetKmh,
        onResetSpeedCalibration = viewModel::resetSpeedCalibration,
        effectiveHeadlightsOn = state.telemetry.effectiveHeadlightsOn,
        activeHeadlightsSourceAr = state.telemetry.activeHeadlightsSourceAr,
        activeTurnSignalSourceAr = state.telemetry.activeTurnSignalSourceAr,
        bcmDiagnosticState = bcmDiagnosticState,
        onDiagnoseBcmLights = viewModel::diagnoseBcmLightingAndSignals,
        onSelectLightSourceMode = viewModel::setLightSourceMode,
        onToggleObdTurnSignalSync = viewModel::setObdTurnSignalSyncEnabled,
        onToggleCanbusListener = viewModel::setCanbusListenerEnabled,
        tpmsDiscoveryState = tpmsDiscoveryState,
        onDiscoverAndBindTpms = viewModel::discoverAndBindTpms,
        onSelectNextTpmsCandidate = viewModel::selectNextTpmsCandidate,
        onClearBoundTpms = viewModel::clearBoundTpmsProfile,
        onQuickTestTpms220210 = viewModel::quickTestTpms220210,
        appUpdateState = state.appUpdate.checkState,
        apkInstallState = state.appUpdate.installState,
        onCheckAndInstallOneTap = {
            viewModel.triggerOneTapAppUpdate(
                preferredUrl = null,
                checkFirstIfNeeded = true
            )
        },
        onCheckUpdatesOnly = {
            viewModel.checkForAppUpdates(silentIfError = false)
        },
        onDirectDownloadUpdate = { url ->
            viewModel.triggerOneTapAppUpdate(
                preferredUrl = url,
                checkFirstIfNeeded = false
            )
        },
        onInstallUpdateFallback = viewModel::installPendingApkViaSystemChooser,
        hasLocationPermission = state.hasLocationPermission,
        hasGpsLock = state.telemetry.hasGpsLock,
        onOpenSmartLibrary = { viewModel.openSmartLibrary() },
        onOpenVinDialog = viewModel::openVinDialog,
        onTriggerTestSmartBanner = { viewModel.showNextSmartBannerNow(preferAiIfOnline = false) },
        onToggleSmartTips = viewModel::setSmartTipsEnabled,
        onToggleSmartAiAuto = viewModel::setSmartTipsAiAutoEnabled,
        onToggleSmartAdvisorVoiceReply = viewModel::setSmartAdvisorVoiceReplyEnabled,
        onSelectSmartAdvisorVoice = viewModel::setSmartAdvisorVoiceName,
        geminiKeyPoolStatus = geminiKeyPoolStatus,
        onSaveGeminiTtsApiKeys = viewModel::saveGeminiTtsApiKeys,
        lastPuckVoiceStatusAr = lastPuckVoiceStatusAr,
        onTestSmartAdvisorPuckVoice = viewModel::testSmartAdvisorPuckVoice,
        onSmartIntervalChange = viewModel::setSmartTipsAutoIntervalMinutes,
        onToggleAthkarStartup = viewModel::setAthkarStartupEnabled,
        onToggleAthkarScreenAudio = viewModel::setAthkarScreenToggleAudioEnabled,
        onToggleAthkarScreenBanner = viewModel::setAthkarScreenBannerEnabled,
        onSaveHomeLocation = viewModel::saveCurrentLocationAsHome,
        onClearHomeLocation = viewModel::clearSavedHomeLocation,
        onRequestLocationPermission = onRequestLocationPermission,
        isNightTimeNow = solarDisplayState.isNight,
        sunriseTextAr = state.prayerTimes.sunriseFormattedAr,
        maghribTextAr = state.prayerTimes.maghribFormattedAr,
        nextSolarTransitionLabelAr = solarDisplayState.nextTransitionLabelAr,
        onSolarDayBrightnessChange = viewModel::setSolarDayBrightness,
        onSolarNightBrightnessChange = viewModel::setSolarNightBrightness,
        onToggleAutoDayNight = viewModel::setAutoDayNightEnabled,
        onAutoNightEyeComfortChange = viewModel::setAutoNightEyeComfortLevel,
        onToggleAutoDayNightSwitchBg = viewModel::setAutoDayNightSwitchBackground,
        onSelectAutoDayScene = viewModel::setAutoDayBackgroundScene,
        onSelectAutoNightScene = viewModel::setAutoNightBackgroundScene,
        onToggleTravelRest = viewModel::setTravelRestReminderEnabled,
        onSelectTravelRestInterval = viewModel::setTravelRestIntervalMinutes,
        onSaveVehicleDocument = viewModel::setVehicleDocumentExpiry,
        backupRestoreState = backupRestoreState,
        onExportBackup = onExportBackup,
        onImportBackup = onImportBackup,
        onToggleHelpInquiryBadge = onToggleHelpInquiryBadge,
        onStartFullInteractiveTour = onStartFullInteractiveTour,
        onOpenTapExplainMode = onOpenTapExplainMode,
        onOpenGuideAtStep = onOpenGuideAtStep,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun CockpitProOverlaysHost(
    state: CockpitUiState,
    viewModel: CockpitViewModel,
    vehicleSpecsState: com.example.data.ai.VehicleSpecsUiState,
    isVinDialogOpen: Boolean,
    vinDecodeUiState: com.example.ui.components.VinDecodeUiState,
    showObdDtcDialog: Boolean,
    obdDtcScanState: com.example.data.telemetry.ObdDtcScanUiState,
    obdDtcClearState: com.example.data.telemetry.ObdDtcClearUiState,
    obdDtcAiExplainState: com.example.data.telemetry.ObdDtcAiExplainUiState,
    voiceState: com.example.data.audio.VoiceRecognizerUiState,
    copilotCommandState: com.example.data.ai.AdvisorCommandUiState,
    pendingCallConfirmation: com.example.data.advisor.PendingAdvisorCallConfirmation?,
    initialSmartLibraryTab: Int,
    fastChatMessages: List<com.example.data.ai.FastChatMessage>,
    isFastChatStreaming: Boolean,
    handsFreeVoiceState: com.example.data.audio.HandsFreeVoiceUiState,
    onToggleWakeWord: (Boolean) -> Unit,
    onRequestMicAndListen: () -> Unit,
    onOpenWebSearchExternal: (String) -> Unit,
    onConfirmPendingCall: (com.example.data.advisor.PendingAdvisorCallConfirmation) -> Unit,
    onDismissObdDtc: () -> Unit,
    onRequestLocationPermission: () -> Unit
) {
    if (state.isSmartLibraryDialogOpen) {
        val periodicTipsState by viewModel.periodicTipsState.collectAsStateWithLifecycle()
        val refreshedPeriodicTips by viewModel.refreshedPeriodicTips.collectAsStateWithLifecycle()
        val playingAthkarKind by viewModel.playingAthkarKind.collectAsStateWithLifecycle()
        val lastVoiceStatusAr by viewModel.lastPuckVoiceStatusAr.collectAsStateWithLifecycle()
        SmartVehicleLibraryDialog(
            settings = state.settings,
            hasLocationPermission = state.hasLocationPermission,
            hasGpsLock = state.telemetry.hasGpsLock,
            isInternetConnected = state.connectivity.isInternetConnected,
            aiAdviceState = state.aiAdviceState,
            selectedAdvice = state.selectedSmartAdviceForReader,
            onSelectAdvice = viewModel::selectSmartAdviceForReader,
            onShowAdviceBanner = viewModel::showSmartAdviceAsBanner,
            onShowNextBannerNow = {
                viewModel.showNextSmartBannerNow(
                    preferAiIfOnline = state.settings.smartTipsAiAutoEnabled
                )
            },
            onAskGeminiAdvice = { topic ->
                viewModel.requestAiSmartAdvice(
                    topicHint = topic,
                    showAsBannerWhenReady = false
                )
            },
            onSpeakAthkar = viewModel::speakAthkarEntry,
            playingAthkarKind = playingAthkarKind,
            onSaveHomeLocation = viewModel::saveCurrentLocationAsHome,
            onClearHomeLocation = viewModel::clearSavedHomeLocation,
            onRequestLocationPermission = onRequestLocationPermission,
            onDismiss = {
                viewModel.cancelVoiceCopilotListening()
                viewModel.closeSmartLibrary()
            },
            vehicleSpecsState = vehicleSpecsState,
            onOpenVinDialog = viewModel::openVinDialog,
            onRefreshVehicleSpecs = viewModel::refreshVehicleSpecsReport,
            periodicTipsState = periodicTipsState,
            refreshedPeriodicTips = refreshedPeriodicTips,
            onRefreshPeriodicTips = { viewModel.refreshPeriodicSmartTips(force = true) },
            voiceState = voiceState,
            copilotCommandState = copilotCommandState,
            pendingCallConfirmation = pendingCallConfirmation,
            onToggleVoiceReply = viewModel::setSmartAdvisorVoiceReplyEnabled,
            onStartVoiceListening = onRequestMicAndListen,
            onStopVoiceListening = viewModel::cancelVoiceCopilotListening,
            onSubmitCopilotCommand = { cmd -> viewModel.sendLiveAdvisorMessage(cmd, autoSpeakReply = true) },
            onSpeakAdvisorText = viewModel::speakAdvisorText,
            onTriggerVehicleReportNow = { viewModel.triggerMorningBriefingNow(autoSpeak = true) },
            onTriggerWeatherForecastNow = { viewModel.showWeatherForecastSummaryInAdvisor(autoSpeak = true) },
            onExecuteQuickAction = viewModel::executeQuickAdvisorAction,
            onOpenWebSearchExternal = onOpenWebSearchExternal,
            onConfirmPendingCall = onConfirmPendingCall,
            onDismissPendingCall = viewModel::dismissCallConfirmation,
            initialTab = initialSmartLibraryTab,
            onSelectTab = viewModel::setSmartLibraryTab,
            fastChatMessages = fastChatMessages,
            isFastChatStreaming = isFastChatStreaming,
            handsFreeVoiceState = handsFreeVoiceState,
            onToggleWakeWord = onToggleWakeWord,
            onSendLiveVoiceMessage = { msg -> viewModel.sendLiveAdvisorMessage(msg, autoSpeakReply = true) },
            onClearFastChat = viewModel::clearFastChatConversation,
            lastVoiceStatusAr = lastVoiceStatusAr
        )
    }

    if (isVinDialogOpen) {
        VinRegistrationDialog(
            settings = state.settings,
            isInternetConnected = state.connectivity.isInternetConnected,
            decodeState = vinDecodeUiState,
            onDecodeVin = viewModel::decodeVinInput,
            onSaveVinProfile = viewModel::saveVinProfile,
            onClearVinProfile = viewModel::clearVinProfile,
            onDismiss = viewModel::dismissVinDialog
        )
    }

    if (showObdDtcDialog) {
        ObdDtcScannerDialog(
            isObdConnected = state.obdSnapshot.isConnected,
            obdStatusLabelAr = state.telemetry.obdStatusLabelAr,
            scanState = obdDtcScanState,
            clearState = obdDtcClearState,
            aiExplainState = obdDtcAiExplainState,
            onScanNow = viewModel::scanObdDtcCodes,
            onClearCodes = viewModel::clearObdDtcCodes,
            onExplainWithAi = viewModel::explainDtcCodeWithAi,
            onClearAiExplanation = viewModel::clearDtcAiExplanation,
            onDismiss = onDismissObdDtc
        )
    }
}

@Composable
private fun OffRoadFullScreenHost(
    state: CockpitUiState,
    viewModel: CockpitViewModel,
    onExitToNormalMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val waypoints by viewModel.offRoadWaypoints.collectAsStateWithLifecycle()
    val activeWaypointId by viewModel.activeOffRoadWaypointId.collectAsStateWithLifecycle()
    val trailPoints by viewModel.offRoadTrailPoints.collectAsStateWithLifecycle()
    val peakPitchDeg by viewModel.offRoadPeakPitchDeg.collectAsStateWithLifecycle()
    val peakRollDeg by viewModel.offRoadPeakRollDeg.collectAsStateWithLifecycle()
    val checkedChecklistIds by viewModel.offRoadCheckedChecklistIds.collectAsStateWithLifecycle()
    val liveTelemetry by viewModel.liveTelemetryFlow.collectAsStateWithLifecycle()
    val showSandExitReminder by viewModel.showSandExitReminderBanner.collectAsStateWithLifecycle()
    val selectedTerrain by viewModel.offRoadSelectedTerrain.collectAsStateWithLifecycle()
    val fuelInputMode by viewModel.offRoadFuelInputMode.collectAsStateWithLifecycle()
    val dashboardRangeInitialKm by viewModel.offRoadDashboardRangeInitialKm.collectAsStateWithLifecycle()
    val dashboardRangeRemainingKm by viewModel.offRoadDashboardRangeRemainingKm.collectAsStateWithLifecycle()
    val remainingLitersInitial by viewModel.offRoadRemainingLitersInitial.collectAsStateWithLifecycle()
    val remainingLiters by viewModel.offRoadRemainingLiters.collectAsStateWithLifecycle()
    val fuelAutoDecrementEnabled by viewModel.offRoadFuelAutoDecrementEnabled.collectAsStateWithLifecycle()
    val fuelGpsDrivenKm by viewModel.offRoadFuelGpsDrivenKm.collectAsStateWithLifecycle()
    val manualFuelPercent by viewModel.offRoadManualFuelPercent.collectAsStateWithLifecycle()
    val tankLiters by viewModel.offRoadTankLiters.collectAsStateWithLifecycle()
    val fuelMultiplier by viewModel.offRoadFuelMultiplier.collectAsStateWithLifecycle()
    val phoneBridgeState by viewModel.phoneTiltBridgeState.collectAsStateWithLifecycle()
    val bluetoothTiltState by viewModel.bluetoothTiltSensorState.collectAsStateWithLifecycle()
    val offRoadCalibrationState by viewModel.offRoadCalibrationState.collectAsStateWithLifecycle()
    var showInclinometerHub by remember { mutableStateOf(false) }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.any { it }
        viewModel.refreshBluetoothTiltDevices()
        Toast.makeText(
            context,
            if (granted) "تم تفعيل صلاحية البلوتوث للحساسات ✓" else "لم يتم منح صلاحية البلوتوث",
            Toast.LENGTH_SHORT
        ).show()
    }

    val vehicleDisplayName = remember(state.settings.vehicleName, state.settings.vinDecodedYear) {
        val base = state.settings.vehicleName.trim().ifBlank { "هافال H9" }
        val year = state.settings.vinDecodedYear.trim()
        if (year.isNotEmpty() && !base.contains(year)) "$base $year" else base
    }
    val accent = LocalCockpitAccent.current
    val offRoadPalette = remember(state.settings.offRoadNightVisionEnabled, accent.primary) {
        resolveOffRoadPalette(state.settings.offRoadNightVisionEnabled, accent.primary)
    }

    OffRoadCockpitScreen(
        telemetry = liveTelemetry,
        settings = state.settings,
        prayerTimes = state.prayerTimes,
        vehicleNameAr = vehicleDisplayName,
        waypoints = waypoints,
        activeWaypointId = activeWaypointId,
        trailPoints = trailPoints,
        peakPitchDeg = peakPitchDeg,
        peakRollDeg = peakRollDeg,
        checkedChecklistIds = checkedChecklistIds,
        showSandExitReminderBanner = showSandExitReminder,
        selectedTerrain = selectedTerrain,
        fuelInputMode = fuelInputMode,
        dashboardRangeInitialKm = dashboardRangeInitialKm,
        dashboardRangeRemainingKm = dashboardRangeRemainingKm,
        remainingLitersInitial = remainingLitersInitial,
        remainingLiters = remainingLiters,
        fuelAutoDecrementEnabled = fuelAutoDecrementEnabled,
        fuelGpsDrivenKm = fuelGpsDrivenKm,
        manualFuelPercent = manualFuelPercent,
        tankLiters = tankLiters,
        fuelMultiplier = fuelMultiplier,
        onExitToNormalMode = onExitToNormalMode,
        onToggleNightVision = viewModel::setOffRoadNightVisionEnabled,
        onToggleSandTireMode = viewModel::setOffRoadSandTireModeEnabled,
        onToggleTiltAudioAlarm = viewModel::setInclinometerAudibleAlertEnabled,
        onCalibrateZero = {
            viewModel.calibrateOffRoadTiltNow()
        },
        onResetPeakTilt = viewModel::resetOffRoadPeakTilt,
        onCycleInclinometerMountMode = {
            val label = viewModel.cycleOffRoadInclinometerMountMode()
            Toast.makeText(context, "وضعية ميزان الميلان: $label", Toast.LENGTH_SHORT).show()
        },
        onOpenInclinometerHub = { showInclinometerHub = true },
        onSaveWaypointPreset = { preset ->
            val ok = viewModel.saveOffRoadWaypointPreset(preset)
            Toast.makeText(
                context,
                if (ok) "تم حفظ «${preset.labelAr}» بدون إنترنت ✓" else "بانتظار إشارة GPS لحفظ الموقع",
                Toast.LENGTH_SHORT
            ).show()
        },
        onImportCoordinateWaypoint = { label, lat, lon ->
            viewModel.addCustomOffRoadWaypoint(label, lat, lon)
        },
        onSelectActiveWaypoint = viewModel::selectActiveOffRoadWaypoint,
        onDeleteWaypoint = viewModel::deleteOffRoadWaypoint,
        onToggleTrailRecording = viewModel::setOffRoadTrailRecordingEnabled,
        onClearTrail = viewModel::clearOffRoadTrail,
        onTargetTrailStart = {
            val ok = viewModel.targetOffRoadTrailStartAsWaypoint()
            if (ok) {
                Toast.makeText(context, "تم توجيه سهم البوصلة لبداية المسار ✓", Toast.LENGTH_SHORT).show()
            }
        },
        onToggleChecklistItem = viewModel::toggleOffRoadChecklistItem,
        onResetChecklist = viewModel::resetOffRoadChecklist,
        onDismissSandExitReminder = viewModel::dismissSandExitReminderBanner,
        onSelectTerrain = viewModel::setOffRoadSelectedTerrain,
        onChangeFuelInputMode = viewModel::setOffRoadFuelInputMode,
        onSetDashboardRangeKm = { km -> viewModel.setOffRoadDashboardRangeKm(km, resetGpsCounter = true) },
        onAdjustDashboardRangeKm = viewModel::adjustOffRoadDashboardRangeKm,
        onSetRemainingLiters = { liters -> viewModel.setOffRoadRemainingLiters(liters, resetGpsCounter = true) },
        onAdjustRemainingLiters = viewModel::adjustOffRoadRemainingLiters,
        onToggleFuelAutoDecrement = viewModel::setOffRoadFuelAutoDecrementEnabled,
        onChangeManualFuelPercent = viewModel::setOffRoadManualFuelPercent,
        onChangeTankLiters = viewModel::setOffRoadTankLiters,
        onChangeFuelMultiplier = viewModel::setOffRoadFuelMultiplier,
        calibrationState = offRoadCalibrationState,
        modifier = modifier
    )

    if (showInclinometerHub) {
        OffRoadInclinometerHubDialog(
            telemetry = liveTelemetry,
            pitchOffsetDeg = state.settings.offRoadPitchOffsetDeg,
            rollOffsetDeg = state.settings.offRoadRollOffsetDeg,
            phoneBridgeState = phoneBridgeState,
            bluetoothState = bluetoothTiltState,
            palette = offRoadPalette,
            onDismiss = { showInclinometerHub = false },
            onCalibrateZero = {
                viewModel.calibrateOffRoadTiltNow()
            },
            onSelectPreferredMode = viewModel::setOffRoadInclinometerPreferredMode,
            onSelectMountMode = viewModel::setOffRoadInclinometerMountMode,
            onToggleAntiVibrationFilter = viewModel::setOffRoadAntiVibrationTiltFilter,
            onRefreshPhoneBridgeIp = viewModel::refreshPhoneTiltBridgeIp,
            onStartPhoneBridgeReceiver = viewModel::startPhoneTiltBridgeReceiver,
            onStartPhoneBridgeSender = viewModel::startPhoneTiltBridgeSender,
            onStopPhoneBridge = viewModel::stopPhoneTiltBridge,
            onRequestBluetoothPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bluetoothPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.BLUETOOTH_CONNECT,
                            Manifest.permission.BLUETOOTH_SCAN
                        )
                    )
                } else {
                    viewModel.refreshBluetoothTiltDevices()
                }
            },
            onRefreshBluetoothDevices = viewModel::refreshBluetoothTiltDevices,
            onStartBluetoothBleScan = viewModel::startBluetoothTiltBleScan,
            onStopBluetoothBleScan = viewModel::stopBluetoothTiltBleScan,
            onConnectBluetoothDevice = viewModel::connectBluetoothTiltDevice,
            onDisconnectBluetoothDevice = viewModel::disconnectBluetoothTiltDevice,
            swapAxes = state.settings.inclinometerSwapAxes,
            invertPitch = state.settings.inclinometerInvertPitch,
            invertRoll = state.settings.inclinometerInvertRoll,
            rollWarningDeg = state.settings.inclinometerRollWarningDeg,
            rollDangerDeg = state.settings.inclinometerRollDangerDeg,
            pitchDangerDeg = state.settings.inclinometerPitchDangerDeg,
            audibleAlertEnabled = state.settings.inclinometerAudibleAlertEnabled,
            calibrationState = offRoadCalibrationState,
            onToggleSwapAxes = viewModel::setInclinometerSwapAxes,
            onToggleInvertPitch = viewModel::setInclinometerInvertPitch,
            onToggleInvertRoll = viewModel::setInclinometerInvertRoll,
            onChangeRollWarningDeg = viewModel::setInclinometerRollWarningDeg,
            onChangeRollDangerDeg = viewModel::setInclinometerRollDangerDeg,
            onChangePitchDangerDeg = viewModel::setInclinometerPitchDangerDeg,
            onToggleAudibleAlert = viewModel::setInclinometerAudibleAlertEnabled,
            onConnectLastSavedBluetoothDevice = viewModel::connectLastSavedBluetoothTiltDevice
        )
    }
}

@Composable
private fun NavigationTabHost(
    viewModel: CockpitViewModel,
    hasLocationPermission: Boolean,
    isInternetConnected: Boolean,
    preferredNavAppPackage: String,
    deviceApps: List<com.example.data.apps.InstalledAppInfo>,
    onSelectPreferredNavApp: (String) -> Unit,
    onOpenPreferredNavApp: (String?, Boolean) -> Unit,
    onRequestLocationPermission: () -> Unit
) {
    val liveTelemetry by viewModel.liveTelemetryFlow.collectAsStateWithLifecycle()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        NavigationScreen(
            telemetry = liveTelemetry,
            hasLocationPermission = hasLocationPermission,
            isInternetConnected = isInternetConnected,
            preferredNavAppPackage = preferredNavAppPackage,
            deviceApps = deviceApps,
            onSelectPreferredNavApp = onSelectPreferredNavApp,
            onOpenPreferredNavApp = onOpenPreferredNavApp,
            onRequestLocationPermission = onRequestLocationPermission
        )
    }
}

@Composable
private fun FloatingMiniMapOverlayHost(
    viewModel: CockpitViewModel,
    hasLocationPermission: Boolean,
    isInternetConnected: Boolean,
    surfaceColor: Color,
    maxStageWidthDp: androidx.compose.ui.unit.Dp,
    maxStageHeightDp: androidx.compose.ui.unit.Dp,
    widthFraction: Float,
    heightFraction: Float,
    autoLaunchGoogleMaps: Boolean,
    onResizeFractions: (Float, Float) -> Unit,
    onToggleAutoLaunchGoogleMaps: (Boolean) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onExpandFullMap: () -> Unit,
    onOpenGoogleMaps: (String?, Boolean) -> Unit,
    preferredNavAppLabel: String,
    onOpenNavAppPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val liveTelemetry by viewModel.liveTelemetryFlow.collectAsStateWithLifecycle()
    FloatingMiniMapOverlay(
        telemetry = liveTelemetry,
        hasLocationPermission = hasLocationPermission,
        isInternetConnected = isInternetConnected,
        surfaceColor = surfaceColor,
        maxStageWidthDp = maxStageWidthDp,
        maxStageHeightDp = maxStageHeightDp,
        widthFraction = widthFraction,
        heightFraction = heightFraction,
        autoLaunchGoogleMaps = autoLaunchGoogleMaps,
        onResizeFractions = onResizeFractions,
        onToggleAutoLaunchGoogleMaps = onToggleAutoLaunchGoogleMaps,
        onRequestLocationPermission = onRequestLocationPermission,
        onExpandFullMap = onExpandFullMap,
        onOpenGoogleMaps = onOpenGoogleMaps,
        preferredNavAppLabel = preferredNavAppLabel,
        onOpenNavAppPicker = onOpenNavAppPicker,
        onDismiss = onDismiss
    )
}

@Composable
private fun TapExplainOverlayHost(
    viewModel: CockpitViewModel,
    currentDestination: CockpitDestination,
    isOffRoadOpen: Boolean,
    onJumpToTabContext: (CockpitDestination, Boolean) -> Unit,
    onSwitchToFullGuidedTour: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liveSpeedKmh by viewModel.liveSpeedKmhFlow.collectAsStateWithLifecycle()
    InteractiveTapExplainOverlay(
        visible = true,
        currentDestination = currentDestination,
        isOffRoadOpen = isOffRoadOpen,
        speedKmh = liveSpeedKmh,
        onJumpToTabContext = onJumpToTabContext,
        onSwitchToFullGuidedTour = onSwitchToFullGuidedTour,
        onDismiss = onDismiss,
        modifier = modifier
    )
}

@Composable
private fun InteractiveTourOverlayHost(
    viewModel: CockpitViewModel,
    stepIndex: Int,
    isFirstRunMode: Boolean,
    helpInquiryBadgeEnabled: Boolean,
    onSelectStepIndex: (Int) -> Unit,
    onToggleHelpInquiryBadge: (Boolean) -> Unit,
    onEnterTapExplainMode: () -> Unit,
    onFinishOrDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liveSpeedKmh by viewModel.liveSpeedKmhFlow.collectAsStateWithLifecycle()
    LaunchedEffect(stepIndex) {
        val safeIdx = stepIndex.coerceIn(0, InteractiveTourCatalog.steps.lastIndex)
        val step = InteractiveTourCatalog.steps[safeIdx]
        viewModel.speakInteractiveTourStep(step.titleAr, step.summaryAr)
    }
    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopAdvisorSpeech()
        }
    }
    InteractiveAppTourOverlay(
        visible = true,
        stepIndex = stepIndex,
        isFirstRunMode = isFirstRunMode,
        speedKmh = liveSpeedKmh,
        helpInquiryBadgeEnabled = helpInquiryBadgeEnabled,
        onSelectStepIndex = onSelectStepIndex,
        onToggleHelpInquiryBadge = onToggleHelpInquiryBadge,
        onEnterTapExplainMode = onEnterTapExplainMode,
        onFinishOrDismiss = onFinishOrDismiss,
        modifier = modifier
    )
}
