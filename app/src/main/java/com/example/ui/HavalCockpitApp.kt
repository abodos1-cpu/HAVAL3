package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BottomCarbonDock
import com.example.ui.components.HomeCockpitStage
import com.example.ui.components.MediaScreen
import com.example.ui.components.NavigationScreen
import com.example.ui.components.TopStatusBar
import com.example.ui.screens.CustomizationScreen
import com.example.ui.screens.MaintenanceDashboardScreen
import com.example.ui.screens.VehicleTelemetryScreen
import com.example.ui.theme.HavalCockpitTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusOptimal

@Composable
fun HavalCockpitApp(viewModel: CockpitViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var currentDestination by rememberSaveable { mutableStateOf(CockpitDestination.COCKPIT) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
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
    }

    val requestLocationPermissions = {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    BackHandler(enabled = currentDestination != CockpitDestination.COCKPIT) {
        currentDestination = CockpitDestination.COCKPIT
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HavalCockpitTheme(accentTheme = state.settings.accentTheme) {
            Box(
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
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    val isWideScreen = maxWidth >= 700.dp

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top HAVAL Carbon Status Header
                        TopStatusBar(
                            clockDate = state.clockDate,
                            weather = state.weather,
                            currentGear = state.telemetry.gear,
                            isDemoMode = state.telemetry.isDemoSimulationActive,
                            hasGpsLock = state.telemetry.hasGpsLock,
                            selectedCityId = state.settings.selectedCityId,
                            isCompact = !isWideScreen,
                            canNavigateBack = currentDestination != CockpitDestination.COCKPIT,
                            onBackToHome = { currentDestination = CockpitDestination.COCKPIT },
                            onSelectGear = viewModel::selectGear,
                            onToggleDemo = viewModel::toggleDemoSimulation,
                            onSelectWeatherCity = viewModel::selectWeatherCity,
                            onRefreshWeather = viewModel::refreshWeather
                        )

                        DemoSimulationBanner(
                            visible = state.telemetry.isDemoSimulationActive,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )

                        // Main Center Stage (Full-bleed Split Car + Map on COCKPIT, or scrollable sub-screen)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            AnimatedContent(
                                targetState = currentDestination,
                                label = "cockpit_stage"
                            ) { dest ->
                                when (dest) {
                                    CockpitDestination.COCKPIT -> {
                                        if (isWideScreen) {
                                            HomeCockpitStage(
                                                state = state,
                                                isWide = true,
                                                onCycleSpeedometerStyle = viewModel::cycleSpeedometerStyle,
                                                onCycleStreetSpeedLimit = viewModel::cycleStreetSpeedLimit,
                                                onRequestLocationPermission = requestLocationPermissions,
                                                onNavigate = { currentDestination = it },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .verticalScroll(rememberScrollState())
                                            ) {
                                                HomeCockpitStage(
                                                    state = state,
                                                    isWide = false,
                                                    onCycleSpeedometerStyle = viewModel::cycleSpeedometerStyle,
                                                    onCycleStreetSpeedLimit = viewModel::cycleStreetSpeedLimit,
                                                    onRequestLocationPermission = requestLocationPermissions,
                                                    onNavigate = { currentDestination = it }
                                                )
                                            }
                                        }
                                    }

                                    CockpitDestination.APPS_MAINTENANCE -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            MaintenanceDashboardScreen(
                                                odometerKm = state.settings.odometerKm,
                                                tripKm = state.settings.tripKm,
                                                cards = state.maintenanceCards,
                                                history = state.serviceHistory,
                                                onUpdateOdometer = viewModel::updateOdometer,
                                                onAddDemoMileage = viewModel::addDemoMileage,
                                                onResetTrip = viewModel::resetTripMeter,
                                                onResetItem = viewModel::resetMaintenanceItem,
                                                onUpdateInterval = viewModel::updateMaintenanceInterval
                                            )
                                        }
                                    }

                                    CockpitDestination.NAVIGATION -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            NavigationScreen(
                                                telemetry = state.telemetry,
                                                hasLocationPermission = state.hasLocationPermission,
                                                onRequestLocationPermission = requestLocationPermissions
                                            )
                                        }
                                    }

                                    CockpitDestination.MEDIA -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            MediaScreen(
                                                music = state.music,
                                                onTogglePlayPause = viewModel::togglePlayPause,
                                                onNext = viewModel::nextTrack,
                                                onPrevious = viewModel::previousTrack,
                                                onSelectTrack = viewModel::selectTrack,
                                                onSeek = viewModel::seekMusic,
                                                onVolumeChange = viewModel::setMusicVolume,
                                                onToggleShuffle = viewModel::toggleMusicShuffle,
                                                onToggleRepeat = viewModel::toggleMusicRepeat,
                                                onAddLocalAudio = viewModel::addLocalAudioFile
                                            )
                                        }
                                    }

                                    CockpitDestination.VEHICLE -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            VehicleTelemetryScreen(
                                                state = state,
                                                isWide = isWideScreen,
                                                onCycleSpeedometerStyle = viewModel::cycleSpeedometerStyle,
                                                onToggleTireTest = viewModel::toggleLowTirePressureDemo
                                            )
                                        }
                                    }

                                    CockpitDestination.CUSTOMIZE -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            CustomizationScreen(
                                                settings = state.settings,
                                                onSelectAccentTheme = viewModel::selectAccentTheme,
                                                onSelectSpeedometerStyle = viewModel::selectSpeedometerStyle,
                                                onEyeComfortChange = viewModel::setEyeComfortLevel,
                                                onPressureUnitChange = viewModel::setTirePressureUnit,
                                                onSpeedLimitChange = viewModel::setSpeedLimitKmh
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom 5 Carbon-Fiber Glass Cards (التطبيقات | الخرائط | الموسيقى | السيارة | الإعدادات)
                        BottomCarbonDock(
                            currentDestination = currentDestination,
                            state = state,
                            onSelect = { currentDestination = it }
                        )
                    }
                }

                // Eye-Comfort Warm Night Filter Overlay (non-blocking)
                if (state.settings.eyeComfortLevel > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFFF9800).copy(alpha = state.settings.eyeComfortLevel * 0.14f))
                    )
                }
            }
        }
    }
}

@Composable
private fun DemoSimulationBanner(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = visible, modifier = modifier) {
        Surface(
            color = StatusOptimal.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "وضع المحاكاة التجريبية نشط — يتم محاكاة السرعة وحرارة المحرك والقير للعرض الآمن",
                style = MaterialTheme.typography.labelLarge,
                color = StatusOptimal,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}
