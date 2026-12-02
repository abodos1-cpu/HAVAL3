package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.resolveHudGlassColor
import com.example.data.weather.WeatherPresets
import com.example.ui.CockpitDestination
import com.example.ui.CockpitUiState
import com.example.ui.MaintenanceReminderBanner
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeCockpitStage(
    state: CockpitUiState,
    isWide: Boolean,
    carSplitRatio: Float = 0.50f,
    isShortScreen: Boolean = false,
    isEditLayoutMode: Boolean = false,
    onExitEditLayoutMode: () -> Unit = {},
    onOpenLayoutEditor: () -> Unit = {},
    onToggleHomeWidget: (String, Boolean) -> Unit = { _, _ -> },
    onCycleSpeedometerStyle: () -> Unit,
    onSelectSpeedometerStyle: (SpeedometerStyle) -> Unit,
    onSelectSpeedometerSize: (SpeedometerSize) -> Unit,
    onSetSpeedometerScale: (Float) -> Unit,
    onSetTripScale: (Float) -> Unit,
    onResetTripA: () -> Unit,
    onResetTripB: () -> Unit,
    onResetAllTrips: () -> Unit,
    onResetAllIncludingOdometer: () -> Unit,
    onSelectHudBackgroundStyle: (HudBackgroundStyle) -> Unit,
    onHudBackgroundAlphaChange: (Float) -> Unit,
    onCompassScaleChange: (Float) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onUpdateVehicleName: (String) -> Unit,
    onCycleStreetSpeedLimit: () -> Unit,
    onToggleGpsAutoSpeedLimit: (Boolean) -> Unit = {},
    onToggleSpeedAlertSound: (Boolean) -> Unit = {},
    onStopAlertTone: () -> Unit = {},
    onDismissAlerts: () -> Unit = {},
    onNavigate: (CockpitDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val settings = state.settings
    val telemetry = state.telemetry
    val hudAlpha = settings.hudBackgroundAlpha.coerceIn(0.03f, 0.90f)
    val glassColor = resolveHudGlassColor(
        style = settings.hudBackgroundStyle,
        accent = accent,
        alpha = hudAlpha
    )
    val cityName = WeatherPresets.findById(settings.selectedCityId).nameAr
    val isGpsLimitActive = settings.gpsAutoSpeedLimit && telemetry.gpsRoadSpeedLimitKmh != null
    val effectiveSpeedLimitKmh = if (isGpsLimitActive) {
        telemetry.gpsRoadSpeedLimitKmh!!
    } else {
        settings.speedLimitKmh
    }
    val isOverSpeedLimit = telemetry.speedKmh > effectiveSpeedLimitKmh && telemetry.speedKmh > 0

    val animatedCarWeight by animateFloatAsState(
        targetValue = carSplitRatio.coerceIn(0.38f, 0.62f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "car_split_ratio"
    )

    val pulseTransition = rememberInfiniteTransition(label = "overspeed_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.96f,
        animationSpec = infiniteRepeatable(
            animation = tween(520),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val hasAnyBottomTile = settings.showTileEngineTemp ||
        settings.showHomeTripMeter ||
        settings.showTileTirePressure ||
        settings.showTileMaintenance

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
    ) {
        val stageHeight = maxHeight
        val stagePadding = if (isShortScreen || stageHeight < 420.dp) 6.dp else 8.dp
        val verticalGap = if (isShortScreen || stageHeight < 420.dp) 5.dp else 7.dp
        val fitFactor = if (isWide) {
            (stageHeight.value / 375f).coerceIn(0.76f, 1.0f)
        } else {
            (stageHeight.value / 620f).coerceIn(0.74f, 1.0f)
        }
        val fittedTripScale = (settings.tripCustomScale * fitFactor).coerceIn(0.75f, 1.35f)
        val fittedSpeedScale = (settings.speedometerCustomScale * fitFactor).coerceIn(0.80f, 1.55f)

        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(visible = isEditLayoutMode) {
                HomeEditModeBar(
                    state = state,
                    accentColor = accent.primary,
                    glassColor = glassColor,
                    onAddWidget = { key -> onToggleHomeWidget(key, true) },
                    onOpenLayoutEditor = onOpenLayoutEditor,
                    onDone = onExitEditLayoutMode,
                    modifier = Modifier.padding(horizontal = stagePadding, vertical = 4.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(stagePadding),
                    verticalArrangement = Arrangement.spacedBy(verticalGap)
                ) {
                    if (isWide) {
                        // Wide Car Screen: Top Stage = Car Hero (left) + Huge Borderless Blended Speedometer (right)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(stagePadding),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (settings.showHomeVehicleHero) {
                                    EditableHomeSlot(
                                        isEditMode = isEditLayoutMode,
                                        accentColor = accent.primary,
                                        onRemove = { onToggleHomeWidget("vehicle_hero", false) },
                                        modifier = Modifier
                                            .weight(animatedCarWeight)
                                            .fillMaxHeight()
                                    ) {
                                        VehicleHeroPanel(
                                            state = state,
                                            cityName = cityName,
                                            glassColor = glassColor,
                                            onOpenThemes = { onNavigate(CockpitDestination.CUSTOMIZE) },
                                            onCompassScaleChange = onCompassScaleChange,
                                            onRequestLocationPermission = onRequestLocationPermission,
                                            onUpdateVehicleName = onUpdateVehicleName,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                if (settings.showHomeSpeedometer) {
                                    val rightWeight = if (settings.showHomeVehicleHero) (1f - animatedCarWeight) else 1f
                                    EditableHomeSlot(
                                        isEditMode = isEditLayoutMode,
                                        accentColor = accent.primary,
                                        onRemove = { onToggleHomeWidget("speedometer", false) },
                                        modifier = Modifier
                                            .weight(rightWeight)
                                            .fillMaxHeight()
                                    ) {
                                        HomeSpeedometerWidget(
                                            speedKmh = telemetry.speedKmh,
                                            speedLimitKmh = effectiveSpeedLimitKmh,
                                            isGpsLimitActive = isGpsLimitActive,
                                            currentStreetName = telemetry.currentStreetName,
                                            gpsAutoSpeedLimit = settings.gpsAutoSpeedLimit,
                                            speedAlertSoundEnabled = settings.speedAlertSoundEnabled,
                                            style = settings.speedometerStyle,
                                            size = settings.speedometerSize,
                                            customScale = fittedSpeedScale,
                                            isOverLimit = isOverSpeedLimit,
                                            pulseAlpha = pulseAlpha,
                                            accentColor = accent.primary,
                                            secondaryAccentColor = accent.secondary,
                                            glassColor = glassColor,
                                            hudBackgroundStyle = settings.hudBackgroundStyle,
                                            hudBackgroundAlpha = hudAlpha,
                                            onCycleSpeedometerStyle = onCycleSpeedometerStyle,
                                            onSelectSpeedometerStyle = onSelectSpeedometerStyle,
                                            onSelectSpeedometerSize = onSelectSpeedometerSize,
                                            onSetSpeedometerScale = onSetSpeedometerScale,
                                            onSelectHudBackgroundStyle = onSelectHudBackgroundStyle,
                                            onHudBackgroundAlphaChange = onHudBackgroundAlphaChange,
                                            onCycleStreetSpeedLimit = onCycleStreetSpeedLimit,
                                            onToggleGpsAutoSpeedLimit = onToggleGpsAutoSpeedLimit,
                                            onToggleSpeedAlertSound = onToggleSpeedAlertSound,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Compact Portrait Fixed Stage: Car Hero + Huge Borderless Speedometer
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(verticalGap),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (settings.showHomeVehicleHero) {
                                    EditableHomeSlot(
                                        isEditMode = isEditLayoutMode,
                                        accentColor = accent.primary,
                                        onRemove = { onToggleHomeWidget("vehicle_hero", false) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(0.92f)
                                    ) {
                                        VehicleHeroPanel(
                                            state = state,
                                            cityName = cityName,
                                            glassColor = glassColor,
                                            onOpenThemes = { onNavigate(CockpitDestination.CUSTOMIZE) },
                                            onCompassScaleChange = onCompassScaleChange,
                                            onRequestLocationPermission = onRequestLocationPermission,
                                            onUpdateVehicleName = onUpdateVehicleName,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                if (settings.showHomeSpeedometer) {
                                    EditableHomeSlot(
                                        isEditMode = isEditLayoutMode,
                                        accentColor = accent.primary,
                                        onRemove = { onToggleHomeWidget("speedometer", false) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1.08f)
                                    ) {
                                        HomeSpeedometerWidget(
                                            speedKmh = telemetry.speedKmh,
                                            speedLimitKmh = effectiveSpeedLimitKmh,
                                            isGpsLimitActive = isGpsLimitActive,
                                            currentStreetName = telemetry.currentStreetName,
                                            gpsAutoSpeedLimit = settings.gpsAutoSpeedLimit,
                                            speedAlertSoundEnabled = settings.speedAlertSoundEnabled,
                                            style = settings.speedometerStyle,
                                            size = settings.speedometerSize,
                                            customScale = fittedSpeedScale,
                                            isOverLimit = isOverSpeedLimit,
                                            pulseAlpha = pulseAlpha,
                                            accentColor = accent.primary,
                                            secondaryAccentColor = accent.secondary,
                                            glassColor = glassColor,
                                            hudBackgroundStyle = settings.hudBackgroundStyle,
                                            hudBackgroundAlpha = hudAlpha,
                                            onCycleSpeedometerStyle = onCycleSpeedometerStyle,
                                            onSelectSpeedometerStyle = onSelectSpeedometerStyle,
                                            onSelectSpeedometerSize = onSelectSpeedometerSize,
                                            onSetSpeedometerScale = onSetSpeedometerScale,
                                            onSelectHudBackgroundStyle = onSelectHudBackgroundStyle,
                                            onHudBackgroundAlphaChange = onHudBackgroundAlphaChange,
                                            onCycleStreetSpeedLimit = onCycleStreetSpeedLimit,
                                            onToggleGpsAutoSpeedLimit = onToggleGpsAutoSpeedLimit,
                                            onToggleSpeedAlertSound = onToggleSpeedAlertSound,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Strip: Engine/Gear Temp + Compact Trip Meter right beside it + Tire Pressure + Maintenance
                    if (hasAnyBottomTile) {
                        HomeBottomTelemetryStrip(
                            state = state,
                            isWide = isWide,
                            fittedTripScale = fittedTripScale,
                            hudAlpha = hudAlpha,
                            glassColor = glassColor,
                            isEditLayoutMode = isEditLayoutMode,
                            onRemoveWidget = { key -> onToggleHomeWidget(key, false) },
                            onSetTripScale = onSetTripScale,
                            onResetTripA = onResetTripA,
                            onResetTripB = onResetTripB,
                            onResetAllTrips = onResetAllTrips,
                            onResetAllIncludingOdometer = onResetAllIncludingOdometer,
                            onNavigate = onNavigate,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Floating GPS Street Entry, Overspeed & Maintenance Reminder Overlay (30s duration + 10s loud alarm)
                SpeedAndStreetAlertOverlay(
                    isOverSpeedLimit = isOverSpeedLimit || state.overspeedAlertActive,
                    showStreetEntryAlert = telemetry.showStreetEntryAlert,
                    currentStreetName = telemetry.currentStreetName,
                    currentSpeedKmh = telemetry.speedKmh,
                    speedLimitKmh = effectiveSpeedLimitKmh,
                    isGpsLimitActive = isGpsLimitActive,
                    maintenanceAlert = state.activeMaintenanceAlert,
                    isAlertTonePlaying = state.isAlertTonePlaying,
                    pulseAlpha = pulseAlpha,
                    accentColor = accent.primary,
                    glassColor = glassColor,
                    onStopAlertTone = onStopAlertTone,
                    onDismissAlerts = onDismissAlerts,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = stagePadding, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun EditableHomeSlot(
    isEditMode: Boolean,
    accentColor: Color,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        content()
        if (isEditMode) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onRemove),
                color = StatusCritical,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
                shadowElevation = 6.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "إزالة العنصر من الشاشة",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeEditModeBar(
    state: CockpitUiState,
    accentColor: Color,
    glassColor: Color,
    onAddWidget: (String) -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = state.settings
    val hiddenWidgets = buildList {
        if (!s.showHomeVehicleHero) add("vehicle_hero" to "السيارة")
        if (!s.showHomeSpeedometer) add("speedometer" to "عداد السرعة")
        if (!s.showHomeTripMeter) add("trip_meter" to "عداد الرحلات")
        if (!s.showTileEngineTemp) add("tile_engine_temp" to "حرارة المحرك")
        if (!s.showTileTirePressure) add("tile_tire_pressure" to "ضغط الإطارات")
        if (!s.showTileMaintenance) add("tile_maintenance" to "الصيانة")
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            color = glassColor.copy(alpha = 0.88f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.2.dp, accentColor),
            modifier = modifier
                .fillMaxWidth()
                .testTag("home_edit_mode_bar")
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (hiddenWidgets.isEmpty()) "اضغط ✕ لإزالة أي عنصر" else "إضافة:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
                hiddenWidgets.forEach { (key, label) ->
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onAddWidget(key) }
                            .testTag("add_hidden_widget_$key"),
                        color = accentColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                            Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenLayoutEditor),
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CockpitOutline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                        Text("التبويبات والشريط", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
                Surface(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDone),
                    color = accentColor,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = "تم", tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                        Text("تم", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = ObsidianBlack)
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleHeroPanel(
    state: CockpitUiState,
    cityName: String,
    glassColor: Color,
    onOpenThemes: () -> Unit,
    onCompassScaleChange: (Float) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onUpdateVehicleName: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    var showEditNameDialog by remember { mutableStateOf(false) }
    var draftVehicleName by remember(state.settings.vehicleName) {
        mutableStateOf(state.settings.vehicleName)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(modifier = modifier.clip(RoundedCornerShape(20.dp))) {
            // Soft ambient horizon glow behind the transparent Haval H9 matching active 4K theme
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.primary.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(0.5f, 0.72f),
                            radius = 650f
                        )
                    )
            )

            // Realistic soft elliptical contact shadow under the wheels so the cutout SUV sits naturally on any 4K scene
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
            ) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.68f),
                            Color.Black.copy(alpha = 0.34f),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.width * 0.52f
                    ),
                    topLeft = Offset.Zero,
                    size = size
                )
            }

            // Transparent cutout Black Haval H9 PNG seamlessly blended onto the 4K backdrop
            val heroContext = LocalContext.current
            val heroImageRequest = remember(heroContext) {
                ImageRequest.Builder(heroContext)
                    .data(R.drawable.img_user_haval_h9)
                    .allowHardware(false)
                    .crossfade(250)
                    .build()
            }
            AsyncImage(
                model = heroImageRequest,
                contentDescription = "سيارتي ${state.settings.vehicleName}",
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 56.dp, start = 6.dp, end = 6.dp, bottom = 6.dp)
            )

            // Top Editable Vehicle Badge + Themes 4K + Integrated Live Compass HUD with Coordinates
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                draftVehicleName = state.settings.vehicleName
                                showEditNameDialog = true
                            }
                            .testTag("edit_vehicle_name_button"),
                        color = glassColor.copy(alpha = (glassColor.alpha + 0.14f).coerceAtMost(0.88f)),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = state.settings.vehicleName.ifBlank { "هافال H9 بلاك إيديشن" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$cityName • ${String.format("%,.0f", state.settings.odometerKm)} كم",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent.primary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "تعديل اسم السيارة",
                                tint = accent.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenThemes)
                            .testTag("open_themes_shortcut"),
                        color = glassColor.copy(alpha = (glassColor.alpha + 0.16f).coerceAtMost(0.88f)),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.50f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wallpaper,
                                contentDescription = "فتح الثيمات",
                                tint = accent.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "الثيمات 4K",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }

                if (state.settings.showTopCompass) {
                    LiveCompassIndicator(
                        bearingDeg = state.telemetry.compassBearingDeg,
                        hasLiveSensor = state.telemetry.hasLiveCompassSensor,
                        hasGpsLock = state.telemetry.hasGpsLock,
                        latitude = state.telemetry.latitude,
                        longitude = state.telemetry.longitude,
                        compassScale = state.settings.compassCustomScale,
                        surfaceColor = glassColor,
                        accentColor = accent.primary,
                        onScaleChange = onCompassScaleChange,
                        onRequestLocationPermission = onRequestLocationPermission,
                        modifier = Modifier.align(Alignment.Start)
                    )
                }
            }
        }
    }

    if (showEditNameDialog) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            AlertDialog(
                onDismissRequest = { showEditNameDialog = false },
                containerColor = CockpitCard,
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = { Text("تعديل اسم السيارة", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "أدخل الاسم الذي ترغب بعرضه في الشاشة الرئيسية:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        OutlinedTextField(
                            value = draftVehicleName,
                            onValueChange = { draftVehicleName = it },
                            singleLine = true,
                            label = { Text("اسم السيارة") },
                            placeholder = { Text("مثال: هافال H9 بلاك إيديشن") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent.primary,
                                unfocusedBorderColor = CockpitOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedLabelColor = accent.primary,
                                unfocusedLabelColor = TextSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vehicle_name_input")
                        )
                        TextButton(
                            onClick = { draftVehicleName = "هافال H9 بلاك إيديشن" }
                        ) {
                            Text("استعادة الافتراضي", color = accent.primary)
                        }
                    }
                },
                confirmButton = {
                    val dialogCtx = LocalContext.current
                    TextButton(
                        onClick = {
                            onUpdateVehicleName(draftVehicleName)
                            android.widget.Toast.makeText(dialogCtx, "تم حفظ اسم السيارة ✓", android.widget.Toast.LENGTH_SHORT).show()
                            showEditNameDialog = false
                        }
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "حفظ", tint = accent.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حفظ", color = accent.primary, fontWeight = FontWeight.Bold)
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
}

@Composable
private fun SpeedAndStreetAlertOverlay(
    isOverSpeedLimit: Boolean,
    showStreetEntryAlert: Boolean,
    currentStreetName: String?,
    currentSpeedKmh: Int,
    speedLimitKmh: Int,
    isGpsLimitActive: Boolean,
    maintenanceAlert: MaintenanceReminderBanner?,
    isAlertTonePlaying: Boolean,
    pulseAlpha: Float,
    accentColor: Color,
    glassColor: Color,
    onStopAlertTone: () -> Unit,
    onDismissAlerts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showAny = isOverSpeedLimit || maintenanceAlert != null || (showStreetEntryAlert && !currentStreetName.isNullOrBlank())
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AnimatedVisibility(visible = showAny, modifier = modifier) {
            when {
                isOverSpeedLimit -> {
                    Surface(
                        color = StatusCritical.copy(alpha = pulseAlpha),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier.testTag("overspeed_warning_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = "تحذير تجاوز السرعة",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "تنبيه: تجاوزت السرعة المحددة ($speedLimitKmh كم/س)!",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White
                                )
                                Text(
                                    text = buildString {
                                        if (!currentStreetName.isNullOrBlank()) {
                                            append("الشارع: $currentStreetName • ")
                                        }
                                        append("سرعتك الحالية: $currentSpeedKmh كم/س")
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = ChakraPetchFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White.copy(alpha = 0.94f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isAlertTonePlaying) {
                                Surface(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onStopAlertTone),
                                    color = Color.Black.copy(alpha = 0.35f),
                                    shape = CircleShape
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.VolumeOff, contentDescription = "كتم المنبه", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onDismissAlerts),
                                color = Color.Black.copy(alpha = 0.35f),
                                shape = CircleShape
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق التنبيه", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                maintenanceAlert != null -> {
                    val bg = if (maintenanceAlert.isCritical) StatusCritical.copy(alpha = 0.92f) else glassColor.copy(alpha = 0.92f)
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.4.dp, if (maintenanceAlert.isCritical) Color.White else accentColor),
                        shadowElevation = 8.dp,
                        modifier = Modifier.testTag("maintenance_reminder_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Build,
                                contentDescription = "تذكير الصيانة",
                                tint = if (maintenanceAlert.isCritical) Color.White else accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = maintenanceAlert.titleAr,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White
                                )
                                Text(
                                    text = maintenanceAlert.detailAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (maintenanceAlert.isCritical) Color.White.copy(alpha = 0.92f) else accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isAlertTonePlaying) {
                                Surface(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onStopAlertTone),
                                    color = Color.Black.copy(alpha = 0.35f),
                                    shape = CircleShape
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.VolumeOff, contentDescription = "كتم المنبه", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onDismissAlerts),
                                color = Color.Black.copy(alpha = 0.35f),
                                shape = CircleShape
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق التنبيه", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                !currentStreetName.isNullOrBlank() -> {
                    Surface(
                        color = glassColor.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.85f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.testTag("street_entry_alert_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = "تنبيه دخول شارع",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "دخول: $currentStreetName",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isGpsLimitActive) {
                                        "السرعة المحددة بالشارع (GPS): $speedLimitKmh كم/س"
                                    } else {
                                        "نطاق السرعة المضبوط: $speedLimitKmh كم/س"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = ChakraPetchFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = accentColor
                                )
                            }
                            if (isAlertTonePlaying) {
                                Surface(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onStopAlertTone),
                                    color = Color.Black.copy(alpha = 0.25f),
                                    shape = CircleShape
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.VolumeOff, contentDescription = "كتم المنبه", tint = accentColor, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onDismissAlerts),
                                color = Color.Black.copy(alpha = 0.25f),
                                shape = CircleShape
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = TextPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSpeedometerWidget(
    speedKmh: Int,
    speedLimitKmh: Int,
    isGpsLimitActive: Boolean,
    currentStreetName: String?,
    gpsAutoSpeedLimit: Boolean,
    speedAlertSoundEnabled: Boolean,
    style: SpeedometerStyle,
    size: SpeedometerSize,
    customScale: Float,
    isOverLimit: Boolean,
    pulseAlpha: Float,
    accentColor: Color,
    secondaryAccentColor: Color,
    glassColor: Color,
    hudBackgroundStyle: HudBackgroundStyle,
    hudBackgroundAlpha: Float,
    onCycleSpeedometerStyle: () -> Unit,
    onSelectSpeedometerStyle: (SpeedometerStyle) -> Unit,
    onSelectSpeedometerSize: (SpeedometerSize) -> Unit,
    onSetSpeedometerScale: (Float) -> Unit,
    onSelectHudBackgroundStyle: (HudBackgroundStyle) -> Unit,
    onHudBackgroundAlphaChange: (Float) -> Unit,
    onCycleStreetSpeedLimit: () -> Unit,
    onToggleGpsAutoSpeedLimit: (Boolean) -> Unit,
    onToggleSpeedAlertSound: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var dragScale by remember(customScale) { mutableFloatStateOf(customScale.coerceIn(0.80f, 1.65f)) }
    var isResizing by remember { mutableStateOf(false) }
    val activeScale = dragScale.coerceIn(0.80f, 1.65f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val animatedSpeed by animateFloatAsState(
        targetValue = speedKmh.toFloat().coerceIn(0f, 220f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "floating_speed"
    )
    val gaugeColor = if (isOverLimit) StatusCritical else accentColor
    val gaugeBrush = remember(gaugeColor, secondaryAccentColor, isOverLimit) {
        Brush.linearGradient(
            colors = if (isOverLimit) {
                listOf(StatusCritical, Color(0xFFFF8A65))
            } else {
                listOf(gaugeColor, secondaryAccentColor, gaugeColor)
            }
        )
    }

    // Borderless, Open-Canvas Speedometer seamlessly blended with the 4K scenic backdrop
    BoxWithConstraints(
        modifier = modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    var pinchActive = false
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoom = event.calculateZoom()
                            if (abs(zoom - 1f) > 0.004f) {
                                pinchActive = true
                                isResizing = true
                                dragScale = (dragScale * zoom).coerceIn(0.80f, 1.65f)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (pinchActive) {
                        isResizing = false
                        onSetSpeedometerScale(dragScale)
                    }
                }
            }
            .testTag("floating_speedometer_overlay"),
        contentAlignment = Alignment.Center
    ) {
        val maxAvail = min(maxWidth * 0.90f, maxHeight * 0.88f).coerceAtLeast(148.dp)
        val rawTargetDial = (maxAvail * 0.84f * activeScale.coerceIn(0.80f, 1.35f)).coerceIn(148.dp, maxAvail)
        val dialSize by animateDpAsState(
            targetValue = rawTargetDial,
            animationSpec = spring(stiffness = if (isResizing) Spring.StiffnessHigh else Spring.StiffnessMediumLow),
            label = "borderless_dial_size"
        )
        val speedFontSp = (dialSize.value * 0.30f).coerceIn(42f, 88f).sp
        val unitFontSp = (dialSize.value * 0.058f).coerceIn(11f, 16f).sp
        val signSize by animateDpAsState(
            targetValue = (50f * activeScale.coerceIn(0.85f, 1.25f)).dp,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "sign_size"
        )

        // Wide ambient radial halo fading cleanly to transparent (zero borders or rectangular box)
        Box(
            modifier = Modifier
                .size(dialSize * 1.18f)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            (if (isOverLimit) StatusCritical else accentColor).copy(alpha = 0.20f),
                            secondaryAccentColor.copy(alpha = 0.07f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Subtle floating Resize & Tune buttons at top corner (zero enclosing box)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .pointerInput(isRtl) {
                        detectDragGestures(
                            onDragStart = { isResizing = true },
                            onDragEnd = {
                                isResizing = false
                                onSetSpeedometerScale(dragScale)
                            },
                            onDragCancel = {
                                isResizing = false
                                onSetSpeedometerScale(dragScale)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val horizontalDir = if (isRtl) -1f else 1f
                                val delta = (-dragAmount.y + dragAmount.x * horizontalDir) / 230f
                                dragScale = (dragScale + delta).coerceIn(0.80f, 1.65f)
                            }
                        )
                    }
                    .testTag("speedometer_drag_resize_handle"),
                shape = CircleShape,
                color = if (isResizing) accentColor else Color.Black.copy(alpha = 0.24f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "اسحب لتكبير أو تصغير عداد السرعة",
                        tint = if (isResizing) ObsidianBlack else accentColor.copy(alpha = 0.90f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable { showCustomizeDialog = true }
                    .testTag("speedometer_tune_button"),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.24f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "إعدادات عداد السرعة والتنبيه",
                        tint = accentColor.copy(alpha = 0.90f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // Giant Borderless Dial + Street Name + GPS Road Speed Sign
        Box(
            modifier = Modifier
                .size(dialSize)
                .clip(CircleShape)
                .clickable(onClick = onCycleSpeedometerStyle)
                .testTag("switch_speedometer_button"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val d = this.size.minDimension * 0.94f
                val r = d / 2f
                val c = Offset(this.size.width / 2f, this.size.height * 0.50f)
                val tl = Offset(c.x - r, c.y - r)
                val arcSize = Size(d, d)

                if (style == SpeedometerStyle.DIGITAL_SPORT) {
                    val segs = 22
                    val activeSegs = ((animatedSpeed / 220f) * segs).toInt()
                    for (i in 0 until segs) {
                        if (i < activeSegs) {
                            drawArc(
                                brush = gaugeBrush,
                                startAngle = 145f + i * (250f / segs) + 1.4f,
                                sweepAngle = (250f / segs) - 2.8f,
                                useCenter = false,
                                topLeft = tl,
                                size = arcSize,
                                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Butt)
                            )
                        } else {
                            drawArc(
                                color = Color.White.copy(alpha = 0.16f),
                                startAngle = 145f + i * (250f / segs) + 1.4f,
                                sweepAngle = (250f / segs) - 2.8f,
                                useCenter = false,
                                topLeft = tl,
                                size = arcSize,
                                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Butt)
                            )
                        }
                    }
                } else if (style == SpeedometerStyle.MINIMAL_HUD) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.12f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = 4.5.dp.toPx())
                    )
                    drawArc(
                        brush = gaugeBrush,
                        startAngle = -90f,
                        sweepAngle = (animatedSpeed / 220f) * 360f,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                    )
                } else {
                    drawArc(
                        color = Color.White.copy(alpha = 0.16f),
                        startAngle = 145f,
                        sweepAngle = 250f,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = gaugeBrush,
                        startAngle = 145f,
                        sweepAngle = (animatedSpeed / 220f) * 250f,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    for (i in 0..16) {
                        val rad = (145f + (i / 16f) * 250f) * (PI / 180.0)
                        val outer = r - 11.dp.toPx()
                        val inner = outer - if (i % 2 == 0) 7.dp.toPx() else 4.dp.toPx()
                        drawLine(
                            color = if (i >= 13) StatusCritical.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.55f),
                            start = Offset(c.x + (cos(rad) * inner).toFloat(), c.y + (sin(rad) * inner).toFloat()),
                            end = Offset(c.x + (cos(rad) * outer).toFloat(), c.y + (sin(rad) * outer).toFloat()),
                            strokeWidth = if (i % 2 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Text(
                    text = "${animatedSpeed.toInt()}",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = ChakraPetchFontFamily,
                        fontSize = speedFontSp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.80f),
                            offset = Offset(0f, 3f),
                            blurRadius = 18f
                        )
                    ),
                    color = if (isOverLimit) StatusCritical else Color.White
                )
                Text(
                    text = "كم/س",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = unitFontSp,
                        fontWeight = FontWeight.Bold,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 8f
                        )
                    ),
                    color = accentColor
                )
            }

            // Road Speed Limit Sign nestled seamlessly at bottom mouth of dial
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(signSize)
                        .clip(CircleShape)
                        .clickable(onClick = onCycleStreetSpeedLimit)
                        .testTag("road_speed_limit_sign"),
                    shape = CircleShape,
                    color = Color.White,
                    border = BorderStroke(4.5.dp, Color(0xFFDC2626))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "$speedLimitKmh",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = (16f * activeScale.coerceIn(0.85f, 1.25f)).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color(0xFF0F172A)
                        )
                        if (isGpsLimitActive) {
                            Text(
                                text = "GPS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFFDC2626)
                            )
                        }
                    }
                }
            }
        }

        // Subtle Floating Street Name & Speed Zone Chip at bottom-start (no heavy box)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.30f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("street_speed_zone_chip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isGpsLimitActive) Icons.Rounded.GpsFixed else Icons.Rounded.LocationOn,
                    contentDescription = "الشارع ونطاق السرعة",
                    tint = if (isOverLimit) StatusCritical else accentColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (!currentStreetName.isNullOrBlank()) {
                        "$currentStreetName • $speedLimitKmh كم/س"
                    } else {
                        "نطاق السرعة: $speedLimitKmh كم/س"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = ChakraPetchFontFamily,
                        fontFeatureSettings = "tnum",
                        fontSize = 10.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isResizing) {
            Surface(
                color = accentColor,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = "${(activeScale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = ChakraPetchFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ObsidianBlack,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }

    if (showCustomizeDialog) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            AlertDialog(
                onDismissRequest = { showCustomizeDialog = false },
                containerColor = CockpitCard,
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = {
                    Text(
                        text = "تخصيص عداد السرعة والتنبيه (${(activeScale * 100).toInt()}%)",
                        style = MaterialTheme.typography.titleMedium,
                        color = accentColor
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("speedometer_inline_customizer")
                    ) {
                        Text("الحجم:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SpeedometerSize.entries.forEach { sizeOpt ->
                                val selected = sizeOpt == size
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectSpeedometerSize(sizeOpt) }
                                        .testTag("home_speed_size_${sizeOpt.id}"),
                                    color = if (selected) accentColor else CockpitCardElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) accentColor else CockpitOutline)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = sizeOpt.labelAr,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) ObsidianBlack else TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Text("النمط:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SpeedometerStyle.entries.forEach { styleOpt ->
                                val selected = styleOpt == style
                                val shortLabel = when (styleOpt) {
                                    SpeedometerStyle.CLASSIC_ANALOG -> "كلاسيكي"
                                    SpeedometerStyle.DIGITAL_SPORT -> "رقمي"
                                    SpeedometerStyle.MINIMAL_HUD -> "بسيط"
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectSpeedometerStyle(styleOpt) }
                                        .testTag("home_speed_style_${styleOpt.id}"),
                                    color = if (selected) accentColor else CockpitCardElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) accentColor else CockpitOutline)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = shortLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) ObsidianBlack else TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        // GPS Auto Speed Limit & Sound Alert toggles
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
                                Icon(Icons.Rounded.GpsFixed, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                                Text("تحديد سرعة الشارع تلقائياً بـ GPS", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            }
                            Switch(
                                checked = gpsAutoSpeedLimit,
                                onCheckedChange = onToggleGpsAutoSpeedLimit,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = accentColor
                                )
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
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                                Text("منبه صوتي عند دخول الشارع وتجاوز السرعة", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            }
                            Switch(
                                checked = speedAlertSoundEnabled,
                                onCheckedChange = onToggleSpeedAlertSound,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = accentColor
                                )
                            )
                        }

                        Text(
                            text = "شفافية باقي الأيقونات: ${(hudBackgroundAlpha * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Slider(
                            value = hudBackgroundAlpha.coerceIn(0.05f, 0.85f),
                            onValueChange = onHudBackgroundAlphaChange,
                            valueRange = 0.05f..0.85f,
                            colors = SliderDefaults.colors(
                                thumbColor = accentColor,
                                activeTrackColor = accentColor,
                                inactiveTrackColor = CockpitOutline
                            ),
                            modifier = Modifier.testTag("home_hud_alpha_slider")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HudBackgroundStyle.entries.forEach { bgStyle ->
                                val selected = bgStyle == hudBackgroundStyle
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectHudBackgroundStyle(bgStyle) }
                                        .testTag("home_hud_bg_${bgStyle.id}"),
                                    color = if (selected) accentColor else bgStyle.swatchColor.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) accentColor else CockpitOutline)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = bgStyle.labelAr,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) ObsidianBlack else TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    val speedDialogCtx = LocalContext.current
                    TextButton(
                        onClick = {
                            android.widget.Toast.makeText(speedDialogCtx, "تم حفظ إعدادات عداد السرعة ✓", android.widget.Toast.LENGTH_SHORT).show()
                            showCustomizeDialog = false
                        }
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "حفظ", tint = accentColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حفظ", color = accentColor, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}

private data class QuickTileData(
    val key: String,
    val icon: ImageVector,
    val title: String,
    val value: String,
    val color: Color,
    val onClick: () -> Unit
)

@Composable
private fun HomeBottomTelemetryStrip(
    state: CockpitUiState,
    isWide: Boolean,
    fittedTripScale: Float,
    hudAlpha: Float,
    glassColor: Color,
    isEditLayoutMode: Boolean,
    onRemoveWidget: (String) -> Unit,
    onSetTripScale: (Float) -> Unit,
    onResetTripA: () -> Unit,
    onResetTripB: () -> Unit,
    onResetAllTrips: () -> Unit,
    onResetAllIncludingOdometer: () -> Unit,
    onNavigate: (CockpitDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabColors = state.settings.tabColors
    val settings = state.settings
    val oilRemaining = state.maintenanceCards.firstOrNull { it.entity.id == "engine_oil" }?.remainingPercent ?: 100
    val accent = LocalCockpitAccent.current

    val engineTile = if (settings.showTileEngineTemp) {
        QuickTileData(
            key = "tile_engine_temp",
            icon = Icons.Rounded.DeviceThermostat,
            title = "حرارة المحرك/القير",
            value = "${state.telemetry.engineTempC}°C / ${state.telemetry.gearboxTempC}°C",
            color = tabColors.vehicle,
            onClick = { onNavigate(CockpitDestination.VEHICLE) }
        )
    } else null

    val tireTile = if (settings.showTileTirePressure) {
        QuickTileData(
            key = "tile_tire_pressure",
            icon = Icons.Rounded.TireRepair,
            title = "ضغط الإطارات",
            value = "${state.telemetry.frontLeftTire.pressurePsi} PSI",
            color = StatusOptimal,
            onClick = { onNavigate(CockpitDestination.VEHICLE) }
        )
    } else null

    val maintTile = if (settings.showTileMaintenance) {
        QuickTileData(
            key = "tile_maintenance",
            icon = Icons.Rounded.Build,
            title = "تذكير الصيانة",
            value = "الزيت $oilRemaining% متبقي",
            color = tabColors.maintenance,
            onClick = { onNavigate(CockpitDestination.MAINTENANCE) }
        )
    } else null

    @Composable
    fun TripSlot(slotModifier: Modifier) {
        EditableHomeSlot(
            isEditMode = isEditLayoutMode,
            accentColor = accent.primary,
            onRemove = { onRemoveWidget("trip_meter") },
            modifier = slotModifier
        ) {
            HomeTripMeterWidget(
                tripKm = settings.tripKm,
                tripBKm = settings.tripBKm,
                odometerKm = settings.odometerKm,
                customScale = fittedTripScale,
                accentColor = accent.primary,
                secondaryAccentColor = accent.secondary,
                glassColor = glassColor,
                hudBackgroundAlpha = hudAlpha,
                onSetTripScale = onSetTripScale,
                onResetTripA = onResetTripA,
                onResetTripB = onResetTripB,
                onResetAllTrips = onResetAllTrips,
                onResetAllIncludingOdometer = onResetAllIncludingOdometer,
                compactStrip = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    @Composable
    fun StatSlot(tile: QuickTileData, slotModifier: Modifier) {
        EditableHomeSlot(
            isEditMode = isEditLayoutMode,
            accentColor = accent.primary,
            onRemove = { onRemoveWidget(tile.key) },
            modifier = slotModifier
        ) {
            QuickStatTile(
                icon = tile.icon,
                title = tile.title,
                value = tile.value,
                color = tile.color,
                glassColor = glassColor,
                onClick = tile.onClick,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        if (isWide) {
            // Single compact bottom strip: [Engine Temp] [Compact Trip Meter] [Tire Pressure] [Maintenance]
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                engineTile?.let { StatSlot(it, Modifier.weight(1f)) }
                if (settings.showHomeTripMeter) {
                    TripSlot(Modifier.weight(1.15f))
                }
                tireTile?.let { StatSlot(it, Modifier.weight(0.95f)) }
                maintTile?.let { StatSlot(it, Modifier.weight(1f)) }
            }
        } else {
            // Portrait: 2x2 grid with Engine Temp + Compact Trip Meter paired right beside each other!
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (engineTile != null || settings.showHomeTripMeter) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        engineTile?.let { StatSlot(it, Modifier.weight(1f)) }
                        if (settings.showHomeTripMeter) {
                            TripSlot(Modifier.weight(1f))
                        }
                    }
                }
                if (tireTile != null || maintTile != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tireTile?.let { StatSlot(it, Modifier.weight(1f)) }
                        maintTile?.let { StatSlot(it, Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStatTile(
    icon: ImageVector,
    title: String,
    value: String,
    color: Color,
    glassColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColors = LocalCockpitTextColors.current
    Surface(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = glassColor.copy(alpha = (glassColor.alpha + 0.10f).coerceAtMost(0.86f)),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(14.dp))
                Text(title, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = textColors.heading, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = textColors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
