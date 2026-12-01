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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.resolveHudGlassColor
import com.example.data.weather.WeatherPresets
import com.example.ui.CockpitDestination
import com.example.ui.CockpitUiState
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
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
    onUpdateVehicleName: (String) -> Unit,
    onCycleStreetSpeedLimit: () -> Unit,
    onNavigate: (CockpitDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val settings = state.settings
    val hudAlpha = settings.hudBackgroundAlpha.coerceIn(0.03f, 0.90f)
    val glassColor = resolveHudGlassColor(
        style = settings.hudBackgroundStyle,
        accent = accent,
        alpha = hudAlpha
    )
    val cityName = WeatherPresets.findById(settings.selectedCityId).nameAr
    val isOverSpeedLimit = state.telemetry.speedKmh > settings.speedLimitKmh
    val animatedCarWeight by animateFloatAsState(
        targetValue = carSplitRatio.coerceIn(0.36f, 0.64f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "car_split_ratio"
    )

    val pulseTransition = rememberInfiniteTransition(label = "overspeed_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val hasAnyQuickTile = settings.showTileEngineTemp ||
        settings.showTileTirePressure ||
        settings.showTileMaintenance ||
        settings.showTileNavigation

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
    ) {
        val stageWidth = maxWidth
        val stageHeight = maxHeight
        val needsWideVerticalScroll = isWide && (stageHeight < 430.dp || isShortScreen && stageHeight < 460.dp)
        val stagePadding = if (isShortScreen) 8.dp else 12.dp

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

            if (isWide) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    val wideModifier = if (needsWideVerticalScroll) {
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(stagePadding)
                    } else {
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(stagePadding)
                    }

                    Row(
                        modifier = wideModifier,
                        horizontalArrangement = Arrangement.spacedBy(stagePadding)
                    ) {
                        if (settings.showHomeVehicleHero) {
                            EditableHomeSlot(
                                isEditMode = isEditLayoutMode,
                                accentColor = accent.primary,
                                onRemove = { onToggleHomeWidget("vehicle_hero", false) },
                                modifier = Modifier
                                    .weight(animatedCarWeight)
                                    .then(
                                        if (needsWideVerticalScroll) Modifier.height(380.dp) else Modifier.fillMaxHeight()
                                    )
                            ) {
                                VehicleHeroPanel(
                                    state = state,
                                    cityName = cityName,
                                    glassColor = glassColor,
                                    onOpenThemes = { onNavigate(CockpitDestination.CUSTOMIZE) },
                                    onUpdateVehicleName = onUpdateVehicleName,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Right Live Telemetry Stage
                        val rightWeight = if (settings.showHomeVehicleHero) (1f - animatedCarWeight) else 1f
                        Column(
                            modifier = Modifier
                                .weight(rightWeight)
                                .then(
                                    if (needsWideVerticalScroll) Modifier else Modifier.fillMaxHeight()
                                ),
                            verticalArrangement = if (needsWideVerticalScroll) {
                                Arrangement.spacedBy(8.dp)
                            } else {
                                Arrangement.SpaceBetween
                            }
                        ) {
                            OverspeedWarningBanner(
                                isOverSpeedLimit = isOverSpeedLimit,
                                speedLimitKmh = settings.speedLimitKmh,
                                pulseAlpha = pulseAlpha
                            )

                            if (settings.showHomeTripMeter) {
                                EditableHomeSlot(
                                    isEditMode = isEditLayoutMode,
                                    accentColor = accent.primary,
                                    onRemove = { onToggleHomeWidget("trip_meter", false) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    HomeTripMeterWidget(
                                        tripKm = settings.tripKm,
                                        tripBKm = settings.tripBKm,
                                        odometerKm = settings.odometerKm,
                                        customScale = settings.tripCustomScale,
                                        accentColor = accent.primary,
                                        secondaryAccentColor = accent.secondary,
                                        glassColor = glassColor,
                                        hudBackgroundAlpha = hudAlpha,
                                        onSetTripScale = onSetTripScale,
                                        onResetTripA = onResetTripA,
                                        onResetTripB = onResetTripB,
                                        onResetAllTrips = onResetAllTrips,
                                        onResetAllIncludingOdometer = onResetAllIncludingOdometer,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            if (settings.showHomeSpeedometer || hasAnyQuickTile) {
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    val stackVertically = settings.speedometerCustomScale > 1.38f && maxWidth < 470.dp
                                    if (stackVertically || !settings.showHomeSpeedometer || !hasAnyQuickTile) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            if (settings.showHomeSpeedometer) {
                                                EditableHomeSlot(
                                                    isEditMode = isEditLayoutMode,
                                                    accentColor = accent.primary,
                                                    onRemove = { onToggleHomeWidget("speedometer", false) }
                                                ) {
                                                    HomeSpeedometerWidget(
                                                        speedKmh = state.telemetry.speedKmh,
                                                        speedLimitKmh = settings.speedLimitKmh,
                                                        style = settings.speedometerStyle,
                                                        size = settings.speedometerSize,
                                                        customScale = settings.speedometerCustomScale,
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
                                                        onCycleStreetSpeedLimit = onCycleStreetSpeedLimit
                                                    )
                                                }
                                            }
                                            if (hasAnyQuickTile) {
                                                HomeQuickTelemetryGrid(
                                                    state = state,
                                                    glassColor = glassColor,
                                                    isEditLayoutMode = isEditLayoutMode,
                                                    onRemoveTile = { key -> onToggleHomeWidget(key, false) },
                                                    onNavigate = onNavigate,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            EditableHomeSlot(
                                                isEditMode = isEditLayoutMode,
                                                accentColor = accent.primary,
                                                onRemove = { onToggleHomeWidget("speedometer", false) }
                                            ) {
                                                HomeSpeedometerWidget(
                                                    speedKmh = state.telemetry.speedKmh,
                                                    speedLimitKmh = settings.speedLimitKmh,
                                                    style = settings.speedometerStyle,
                                                    size = settings.speedometerSize,
                                                    customScale = settings.speedometerCustomScale,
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
                                                    onCycleStreetSpeedLimit = onCycleStreetSpeedLimit
                                                )
                                            }

                                            HomeQuickTelemetryGrid(
                                                state = state,
                                                glassColor = glassColor,
                                                isEditLayoutMode = isEditLayoutMode,
                                                onRemoveTile = { key -> onToggleHomeWidget(key, false) },
                                                onNavigate = onNavigate,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Compact Portrait / Small Screen Adaptive Layout
                val adaptiveHeroHeight = (stageWidth * 0.62f).coerceIn(210.dp, 340.dp)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(stagePadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OverspeedWarningBanner(
                            isOverSpeedLimit = isOverSpeedLimit,
                            speedLimitKmh = settings.speedLimitKmh,
                            pulseAlpha = pulseAlpha
                        )

                        if (settings.showHomeVehicleHero) {
                            EditableHomeSlot(
                                isEditMode = isEditLayoutMode,
                                accentColor = accent.primary,
                                onRemove = { onToggleHomeWidget("vehicle_hero", false) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(adaptiveHeroHeight)
                            ) {
                                VehicleHeroPanel(
                                    state = state,
                                    cityName = cityName,
                                    glassColor = glassColor,
                                    onOpenThemes = { onNavigate(CockpitDestination.CUSTOMIZE) },
                                    onUpdateVehicleName = onUpdateVehicleName,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        if (settings.showHomeTripMeter) {
                            EditableHomeSlot(
                                isEditMode = isEditLayoutMode,
                                accentColor = accent.primary,
                                onRemove = { onToggleHomeWidget("trip_meter", false) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                HomeTripMeterWidget(
                                    tripKm = settings.tripKm,
                                    tripBKm = settings.tripBKm,
                                    odometerKm = settings.odometerKm,
                                    customScale = settings.tripCustomScale,
                                    accentColor = accent.primary,
                                    secondaryAccentColor = accent.secondary,
                                    glassColor = glassColor,
                                    hudBackgroundAlpha = hudAlpha,
                                    onSetTripScale = onSetTripScale,
                                    onResetTripA = onResetTripA,
                                    onResetTripB = onResetTripB,
                                    onResetAllTrips = onResetAllTrips,
                                    onResetAllIncludingOdometer = onResetAllIncludingOdometer,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        if (settings.showHomeSpeedometer) {
                            EditableHomeSlot(
                                isEditMode = isEditLayoutMode,
                                accentColor = accent.primary,
                                onRemove = { onToggleHomeWidget("speedometer", false) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                HomeSpeedometerWidget(
                                    speedKmh = state.telemetry.speedKmh,
                                    speedLimitKmh = settings.speedLimitKmh,
                                    style = settings.speedometerStyle,
                                    size = settings.speedometerSize,
                                    customScale = settings.speedometerCustomScale,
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
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        if (hasAnyQuickTile) {
                            HomeQuickTelemetryGrid(
                                state = state,
                                glassColor = glassColor,
                                isEditLayoutMode = isEditLayoutMode,
                                onRemoveTile = { key -> onToggleHomeWidget(key, false) },
                                onNavigate = onNavigate,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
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
        if (!s.showTileNavigation) add("tile_navigation" to "الخريطة")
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
            // Subtle warm horizon ground reflection matching active 4K theme
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.primary.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = Offset(0.5f, 0.72f),
                            radius = 700f
                        )
                    )
            )

            // Large Black Haval H9 smoothly feathered into the 4K backdrop (decoded off main thread via Coil)
            val heroContext = LocalContext.current
            val heroImageRequest = remember(heroContext) {
                ImageRequest.Builder(heroContext)
                    .data(R.drawable.img_user_haval_h9)
                    .allowHardware(false)
                    .crossfade(300)
                    .build()
            }
            AsyncImage(
                model = heroImageRequest,
                contentDescription = "سيارتي ${state.settings.vehicleName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        // Soft radial + bottom feather mask so the car sits naturally in the 4K scene
                        drawRect(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black,
                                    0.58f to Color.Black,
                                    0.86f to Color.Black.copy(alpha = 0.45f),
                                    1.0f to Color.Transparent
                                ),
                                center = Offset(size.width * 0.50f, size.height * 0.56f),
                                radius = size.maxDimension * 0.56f
                            ),
                            blendMode = BlendMode.DstIn
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.55f),
                                    0.22f to Color.Black,
                                    0.85f to Color.Black,
                                    1.0f to Color.Transparent
                                )
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            )

            // Top Editable Vehicle Badge + Direct Shortcut to 4K Themes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .padding(10.dp),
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
                    TextButton(
                        onClick = {
                            onUpdateVehicleName(draftVehicleName)
                            showEditNameDialog = false
                        }
                    ) {
                        Text("حفظ", color = accent.primary)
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
private fun OverspeedWarningBanner(
    isOverSpeedLimit: Boolean,
    speedLimitKmh: Int,
    pulseAlpha: Float
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AnimatedVisibility(visible = isOverSpeedLimit) {
            Surface(
                color = StatusCritical.copy(alpha = pulseAlpha),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("overspeed_warning_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = "تحذير تجاوز السرعة", tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        text = "تحذير: تجاوزت السرعة القصوى للشارع ($speedLimitKmh كم/س)!",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSpeedometerWidget(
    speedKmh: Int,
    speedLimitKmh: Int,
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
    modifier: Modifier = Modifier
) {
    var showCustomizeMenu by remember { mutableStateOf(false) }
    var dragScale by remember(customScale) { mutableFloatStateOf(customScale.coerceIn(0.75f, 1.65f)) }
    var isResizing by remember { mutableStateOf(false) }
    val activeScale = dragScale.coerceIn(0.75f, 1.65f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val animatedSpeed by animateFloatAsState(
        targetValue = speedKmh.toFloat().coerceIn(0f, 220f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "floating_speed"
    )
    val targetDialWidth = (152f * activeScale).dp
    val targetDialHeight = (122f * activeScale).dp
    val targetSignSize = (54f * activeScale.coerceIn(0.85f, 1.35f)).dp

    val dialWidth by animateDpAsState(
        targetValue = targetDialWidth,
        animationSpec = spring(stiffness = if (isResizing) Spring.StiffnessHigh else Spring.StiffnessMediumLow),
        label = "dial_width"
    )
    val dialHeight by animateDpAsState(
        targetValue = targetDialHeight,
        animationSpec = spring(stiffness = if (isResizing) Spring.StiffnessHigh else Spring.StiffnessMediumLow),
        label = "dial_height"
    )
    val signSize by animateDpAsState(
        targetValue = targetSignSize,
        animationSpec = spring(stiffness = if (isResizing) Spring.StiffnessHigh else Spring.StiffnessMediumLow),
        label = "sign_size"
    )
    val speedFontSp = (34f * activeScale).sp

    val borderCol by animateColorAsState(
        targetValue = when {
            isResizing -> accentColor
            isOverLimit -> StatusCritical.copy(alpha = pulseAlpha)
            else -> accentColor.copy(alpha = 0.52f)
        },
        label = "speed_border"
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

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Inline direct Speedometer Size, Type, Background & Transparency Control Panel
        AnimatedVisibility(visible = showCustomizeMenu) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(
                    color = glassColor.copy(alpha = (hudBackgroundAlpha + 0.56f).coerceIn(0.65f, 0.94f)),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("speedometer_inline_customizer")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تخصيص العداد والخلفية (${(activeScale * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelLarge,
                                color = accentColor
                            )
                            Surface(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { showCustomizeMenu = false },
                                color = CockpitCardElevated.copy(alpha = 0.78f),
                                shape = CircleShape
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // Size selection row
                        Text("الحجم (أو اسحب مقبض التكبير باليد):", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SpeedometerSize.entries.forEach { sizeOpt ->
                                val selected = sizeOpt == size
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectSpeedometerSize(sizeOpt) }
                                        .testTag("home_speed_size_${sizeOpt.id}"),
                                    color = if (selected) accentColor else CockpitCardElevated.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) accentColor else CockpitOutline)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = sizeOpt.labelAr,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) ObsidianBlack else TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        // Type selection row
                        Text("النوع:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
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
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectSpeedometerStyle(styleOpt) }
                                        .testTag("home_speed_style_${styleOpt.id}"),
                                    color = if (selected) accentColor else CockpitCardElevated.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) accentColor else CockpitOutline)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = shortLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) ObsidianBlack else TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        // Background Transparency Slider
                        Text(
                            text = "شفافية الخلفية: ${(hudBackgroundAlpha * 100).toInt()}%",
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

                        // Background Tint / Style Picker
                        Text("لون خلفية العداد والأيقونات:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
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
                                        .heightIn(min = 40.dp)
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
                }
            }
        }

        Surface(
            modifier = Modifier
                .pointerInput(Unit) {
                    // Two-finger pinch gesture on the speedometer to smoothly resize without blocking single-finger scroll/taps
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
                                    dragScale = (dragScale * zoom).coerceIn(0.75f, 1.65f)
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
            color = glassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(
                width = if (isResizing) 2.5.dp else 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        borderCol,
                        secondaryAccentColor.copy(alpha = 0.42f),
                        borderCol.copy(alpha = 0.28f)
                    )
                )
            )
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.22f),
                                secondaryAccentColor.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = dialWidth, height = dialHeight)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onCycleSpeedometerStyle)
                            .testTag("switch_speedometer_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val d = this.size.minDimension * 0.94f
                            val r = d / 2f
                            val c = Offset(this.size.width / 2f, this.size.height * 0.56f)
                            val tl = Offset(c.x - r, c.y - r)
                            val arcSize = Size(d, d)

                            if (style == SpeedometerStyle.DIGITAL_SPORT) {
                                val segs = 18
                                val activeSegs = ((animatedSpeed / 220f) * segs).toInt()
                                for (i in 0 until segs) {
                                    if (i < activeSegs) {
                                        drawArc(
                                            brush = gaugeBrush,
                                            startAngle = 150f + i * (240f / segs) + 1.5f,
                                            sweepAngle = (240f / segs) - 3f,
                                            useCenter = false,
                                            topLeft = tl,
                                            size = arcSize,
                                            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Butt)
                                        )
                                    } else {
                                        drawArc(
                                            color = CockpitOutline.copy(alpha = 0.55f),
                                            startAngle = 150f + i * (240f / segs) + 1.5f,
                                            sweepAngle = (240f / segs) - 3f,
                                            useCenter = false,
                                            topLeft = tl,
                                            size = arcSize,
                                            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Butt)
                                        )
                                    }
                                }
                            } else if (style == SpeedometerStyle.MINIMAL_HUD) {
                                drawArc(
                                    color = CockpitOutline.copy(alpha = 0.35f),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = arcSize,
                                    style = Stroke(width = 4.dp.toPx())
                                )
                                drawArc(
                                    brush = gaugeBrush,
                                    startAngle = -90f,
                                    sweepAngle = (animatedSpeed / 220f) * 360f,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = arcSize,
                                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            } else {
                                drawArc(
                                    color = CockpitOutline.copy(alpha = 0.55f),
                                    startAngle = 150f,
                                    sweepAngle = 240f,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = arcSize,
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    brush = gaugeBrush,
                                    startAngle = 150f,
                                    sweepAngle = (animatedSpeed / 220f) * 240f,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = arcSize,
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                )
                                for (i in 0..12) {
                                    val rad = (150f + (i / 12f) * 240f) * (PI / 180.0)
                                    val outer = r - 9.dp.toPx()
                                    val inner = outer - 5.dp.toPx()
                                    drawLine(
                                        color = if (i >= 10) StatusCritical else TextMuted,
                                        start = Offset(c.x + (cos(rad) * inner).toFloat(), c.y + (sin(rad) * inner).toFloat()),
                                        end = Offset(c.x + (cos(rad) * outer).toFloat(), c.y + (sin(rad) * outer).toFloat()),
                                        strokeWidth = 1.5.dp.toPx()
                                    )
                                }
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            Text(
                                text = "${animatedSpeed.toInt()}",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = ChakraPetchFontFamily,
                                    fontSize = speedFontSp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isOverLimit) StatusCritical else TextPrimary
                            )
                            Text(
                                text = "$speedKmh كم/س",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // Touch Drag-Resize Corner Handle (drag with finger to enlarge/shrink smoothly)
                        Surface(
                            modifier = Modifier
                                .size(42.dp)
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
                                            dragScale = (dragScale + delta).coerceIn(0.75f, 1.65f)
                                        }
                                    )
                                }
                                .testTag("speedometer_drag_resize_handle"),
                            shape = CircleShape,
                            color = if (isResizing) accentColor else glassColor.copy(alpha = (hudBackgroundAlpha + 0.18f).coerceAtMost(0.85f)),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.75f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "اسحب باللمس لتكبير أو تصغير عداد السرعة",
                                    tint = if (isResizing) ObsidianBlack else accentColor,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        // Direct Speedometer Tune Icon (Change Size, Type, Background & Transparency)
                        Surface(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { showCustomizeMenu = !showCustomizeMenu }
                                .testTag("speedometer_tune_button"),
                            shape = CircleShape,
                            color = if (showCustomizeMenu) accentColor else glassColor.copy(alpha = (hudBackgroundAlpha + 0.18f).coerceAtMost(0.85f)),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "تغيير حجم ونوع وخلفية عداد السرعة",
                                    tint = if (showCustomizeMenu) ObsidianBlack else accentColor,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        // Red Road Speed Limit Sign
                        Surface(
                            modifier = Modifier
                                .size(signSize)
                                .clip(CircleShape)
                                .clickable(onClick = onCycleStreetSpeedLimit)
                                .testTag("road_speed_limit_sign"),
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(5.dp, Color(0xFFDC2626))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$speedLimitKmh",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = ChakraPetchFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = (17f * activeScale.coerceIn(0.85f, 1.3f)).sp
                                    ),
                                    color = Color(0xFF0F172A)
                                )
                            }
                        }
                    }
                }

                // Live resize percentage pill shown while dragging or pinching
                if (isResizing) {
                    Surface(
                        color = accentColor,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.align(Alignment.TopStart)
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
private fun HomeQuickTelemetryGrid(
    state: CockpitUiState,
    glassColor: Color,
    isEditLayoutMode: Boolean,
    onRemoveTile: (String) -> Unit,
    onNavigate: (CockpitDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabColors = state.settings.tabColors
    val settings = state.settings
    val oilRemaining = state.maintenanceCards.firstOrNull { it.entity.id == "engine_oil" }?.remainingPercent ?: 100
    val accent = LocalCockpitAccent.current

    val visibleTiles = buildList {
        if (settings.showTileEngineTemp) {
            add(
                QuickTileData(
                    key = "tile_engine_temp",
                    icon = Icons.Rounded.DeviceThermostat,
                    title = "حرارة المحرك/القير",
                    value = "${state.telemetry.engineTempC}°C / ${state.telemetry.gearboxTempC}°C",
                    color = tabColors.vehicle,
                    onClick = { onNavigate(CockpitDestination.VEHICLE) }
                )
            )
        }
        if (settings.showTileTirePressure) {
            add(
                QuickTileData(
                    key = "tile_tire_pressure",
                    icon = Icons.Rounded.TireRepair,
                    title = "ضغط الإطارات",
                    value = "${state.telemetry.frontLeftTire.pressurePsi} PSI",
                    color = StatusOptimal,
                    onClick = { onNavigate(CockpitDestination.VEHICLE) }
                )
            )
        }
        if (settings.showTileMaintenance) {
            add(
                QuickTileData(
                    key = "tile_maintenance",
                    icon = Icons.Rounded.Build,
                    title = "تذكير الصيانة",
                    value = "الزيت $oilRemaining% متبقي",
                    color = tabColors.maintenance,
                    onClick = { onNavigate(CockpitDestination.MAINTENANCE) }
                )
            )
        }
        if (settings.showTileNavigation) {
            add(
                QuickTileData(
                    key = "tile_navigation",
                    icon = Icons.Rounded.Map,
                    title = "خريطة الملاحة",
                    value = "فتح الخريطة",
                    color = tabColors.navigation,
                    onClick = { onNavigate(CockpitDestination.NAVIGATION) }
                )
            )
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            visibleTiles.chunked(2).forEach { rowTiles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowTiles.forEach { tile ->
                        EditableHomeSlot(
                            isEditMode = isEditLayoutMode,
                            accentColor = accent.primary,
                            onRemove = { onRemoveTile(tile.key) },
                            modifier = Modifier.weight(1f)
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
                    if (rowTiles.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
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
    Surface(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = glassColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(14.dp))
                Text(title, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
