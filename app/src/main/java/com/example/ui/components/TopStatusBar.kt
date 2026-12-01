package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.resolveHudGlassColor
import com.example.data.telemetry.SystemConnectivityState
import com.example.data.telemetry.compassDirectionAr
import com.example.data.telemetry.formatCoordinatesCompact
import com.example.data.weather.WeatherPresets
import com.example.data.weather.WeatherUiState
import com.example.ui.ClockDateState
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TopStatusBar(
    clockDate: ClockDateState,
    weather: WeatherUiState,
    connectivity: SystemConnectivityState,
    compassBearingDeg: Float,
    hasLiveCompassSensor: Boolean,
    compassScale: Float,
    hudBackgroundStyle: HudBackgroundStyle,
    hudBackgroundAlpha: Float,
    isMiniMapOpen: Boolean,
    hasGpsLock: Boolean,
    latitude: Double?,
    longitude: Double?,
    selectedCityId: String,
    isCompact: Boolean,
    canNavigateBack: Boolean,
    isEditLayoutMode: Boolean = false,
    showTopCompass: Boolean = true,
    showTopWeather: Boolean = true,
    showTopDimensions: Boolean = true,
    showTopConnectivity: Boolean = true,
    showTopMiniMap: Boolean = true,
    onBackToHome: () -> Unit,
    onOpenScreenDimensions: () -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onCompassScaleChange: (Float) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onToggleMiniMap: () -> Unit,
    onSelectWeatherCity: (String) -> Unit,
    onRefreshWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val glassColor = resolveHudGlassColor(hudBackgroundStyle, accent, hudBackgroundAlpha)
    var showCityPicker by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        glassColor.copy(alpha = (hudBackgroundAlpha + 0.14f).coerceAtMost(0.78f)),
                        glassColor.copy(alpha = (hudBackgroundAlpha * 0.65f).coerceAtLeast(0.04f))
                    )
                )
            )
            .drawBehind {
                drawLine(
                    color = accent.primary.copy(alpha = 0.30f),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
    ) {
        if (isCompact) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HavalLogoHeader(
                            canNavigateBack = canNavigateBack,
                            accentColor = accent.primary,
                            onClick = onBackToHome
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${clockDate.timeText} ${if (clockDate.periodAr == "ص") "AM" else "PM"}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = TextPrimary,
                                modifier = Modifier.testTag("top_clock_block")
                            )
                            if (showTopWeather) {
                                ProfessionalWeatherPill(
                                    weather = weather,
                                    surfaceColor = glassColor,
                                    onClick = { showCityPicker = true }
                                )
                            }
                        }
                    }
                }
                if (showTopConnectivity || showTopMiniMap) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiveConnectivityStatusCluster(
                                clockDate = clockDate,
                                connectivity = connectivity,
                                hasGpsLock = hasGpsLock,
                                isMiniMapOpen = isMiniMapOpen,
                                surfaceColor = glassColor,
                                compact = true,
                                showConnectivity = showTopConnectivity,
                                showMiniMap = showTopMiniMap,
                                onRequestLocationPermission = onRequestLocationPermission,
                                onToggleMiniMap = onToggleMiniMap
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showTopCompass) {
                        LiveCompassIndicator(
                            bearingDeg = compassBearingDeg,
                            hasLiveSensor = hasLiveCompassSensor,
                            hasGpsLock = hasGpsLock,
                            latitude = latitude,
                            longitude = longitude,
                            compassScale = compassScale,
                            surfaceColor = glassColor,
                            accentColor = accent.primary,
                            onScaleChange = onCompassScaleChange,
                            onRequestLocationPermission = onRequestLocationPermission,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LayoutCustomizeButton(
                            accentColor = accent.primary,
                            surfaceColor = glassColor,
                            isActive = isEditLayoutMode,
                            onClick = onOpenLayoutEditor
                        )
                        if (showTopDimensions) {
                            ScreenDimensionsButton(
                                accentColor = accent.primary,
                                surfaceColor = glassColor,
                                onClick = onOpenScreenDimensions
                            )
                        }
                    }
                }
            }
        } else {
            // Wide Car Head Unit Header: < HAVAL on left, Resizable GPS Compass+Coords + Layout/Dimensions center, Single Weather + Clock + Live Connectivity + Mini Map popup on right
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HavalLogoHeader(
                        canNavigateBack = canNavigateBack,
                        accentColor = accent.primary,
                        onClick = onBackToHome
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showTopCompass) {
                            LiveCompassIndicator(
                                bearingDeg = compassBearingDeg,
                                hasLiveSensor = hasLiveCompassSensor,
                                hasGpsLock = hasGpsLock,
                                latitude = latitude,
                                longitude = longitude,
                                compassScale = compassScale,
                                surfaceColor = glassColor,
                                accentColor = accent.primary,
                                onScaleChange = onCompassScaleChange,
                                onRequestLocationPermission = onRequestLocationPermission
                            )
                        }
                        if (showTopDimensions) {
                            ScreenDimensionsButton(
                                accentColor = accent.primary,
                                surfaceColor = glassColor,
                                onClick = onOpenScreenDimensions
                            )
                        }
                        LayoutCustomizeButton(
                            accentColor = accent.primary,
                            surfaceColor = glassColor,
                            isActive = isEditLayoutMode,
                            onClick = onOpenLayoutEditor
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showTopWeather) {
                            ProfessionalWeatherPill(
                                weather = weather,
                                surfaceColor = glassColor,
                                onClick = { showCityPicker = true }
                            )
                        }
                        LiveConnectivityStatusCluster(
                            clockDate = clockDate,
                            connectivity = connectivity,
                            hasGpsLock = hasGpsLock,
                            isMiniMapOpen = isMiniMapOpen,
                            surfaceColor = glassColor,
                            compact = false,
                            showConnectivity = showTopConnectivity,
                            showMiniMap = showTopMiniMap,
                            onRequestLocationPermission = onRequestLocationPermission,
                            onToggleMiniMap = onToggleMiniMap
                        )
                    }
                }
            }
        }
    }

    if (showCityPicker) {
        WeatherCityDialog(
            selectedCityId = selectedCityId,
            hasGpsLock = hasGpsLock,
            onDismiss = { showCityPicker = false },
            onSelectCity = { cityId ->
                onSelectWeatherCity(cityId)
                showCityPicker = false
            },
            onRefresh = {
                onRefreshWeather()
                showCityPicker = false
            }
        )
    }
}

@Composable
fun LiveCompassIndicator(
    bearingDeg: Float,
    hasLiveSensor: Boolean,
    hasGpsLock: Boolean,
    latitude: Double?,
    longitude: Double?,
    compassScale: Float,
    surfaceColor: Color,
    accentColor: Color,
    onScaleChange: (Float) -> Unit,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val normalizedTarget = ((bearingDeg % 360f) + 360f) % 360f
    var continuousAngle by remember { mutableFloatStateOf(normalizedTarget) }
    var pinchScale by remember(compassScale) { mutableFloatStateOf(compassScale.coerceIn(0.85f, 1.55f)) }
    var showCompassSizeDialog by remember { mutableStateOf(false) }

    val activeScale = pinchScale.coerceIn(0.85f, 1.55f)
    val dialSize by animateDpAsState(
        targetValue = (38f * activeScale).dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "compass_dial_size"
    )

    // Shortest-path angle interpolation so crossing 359° -> 1° rotates smoothly
    val delta = ((normalizedTarget - (continuousAngle % 360f) + 540f) % 360f) - 180f
    val nextAngle = continuousAngle + delta
    SideEffect {
        continuousAngle = nextAngle
    }

    val animatedAngle by animateFloatAsState(
        targetValue = nextAngle,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "live_compass_angle"
    )
    val directionAr = compassDirectionAr(normalizedTarget)
    val degInt = normalizedTarget.roundToInt() % 360
    val coordsText = formatCoordinatesCompact(latitude, longitude)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            modifier = modifier
                .heightIn(min = (48f * activeScale.coerceAtLeast(1f)).dp)
                .clip(RoundedCornerShape(15.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        var zoomed = false
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } >= 2) {
                                val zoom = event.calculateZoom()
                                if (abs(zoom - 1f) > 0.005f) {
                                    zoomed = true
                                    pinchScale = (pinchScale * zoom).coerceIn(0.85f, 1.55f)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                        if (zoomed) {
                            onScaleChange(pinchScale)
                        }
                    }
                }
                .clickable { showCompassSizeDialog = true }
                .testTag("live_compass_indicator"),
            color = surfaceColor,
            shape = RoundedCornerShape(15.dp),
            border = BorderStroke(
                1.dp,
                if (hasGpsLock) StatusOptimal.copy(alpha = 0.55f) else accentColor.copy(alpha = 0.45f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = (10f * activeScale).dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // Rotating Compass Dial (enlarged & resizable)
                Canvas(modifier = Modifier.size(dialSize)) {
                    val radius = size.minDimension / 2f
                    drawCircle(
                        color = Color(0x99080E18),
                        radius = radius
                    )
                    drawCircle(
                        color = (if (hasGpsLock) StatusOptimal else accentColor).copy(alpha = 0.65f),
                        radius = radius - 1.dp.toPx(),
                        style = Stroke(width = 1.6.dp.toPx())
                    )

                    for (i in 0 until 8) {
                        val tickRad = (i * 45.0) * (PI / 180.0)
                        val isNorth = i == 6
                        val outerR = radius - 2.5.dp.toPx()
                        val innerR = outerR - if (i % 2 == 0) 5.dp.toPx() else 2.8.dp.toPx()
                        drawLine(
                            color = if (isNorth) StatusCritical else Color.White.copy(alpha = 0.45f),
                            start = Offset(
                                center.x + (cos(tickRad) * innerR).toFloat(),
                                center.y + (sin(tickRad) * innerR).toFloat()
                            ),
                            end = Offset(
                                center.x + (cos(tickRad) * outerR).toFloat(),
                                center.y + (sin(tickRad) * outerR).toFloat()
                            ),
                            strokeWidth = if (isNorth) 2.2.dp.toPx() else 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    rotate(degrees = animatedAngle, pivot = center) {
                        val tipLen = radius - 5.dp.toPx()
                        val tailLen = radius * 0.42f
                        val halfW = (3.8f * activeScale).dp.toPx()

                        val northArrow = Path().apply {
                            moveTo(center.x, center.y - tipLen)
                            lineTo(center.x + halfW, center.y)
                            lineTo(center.x - halfW, center.y)
                            close()
                        }
                        drawPath(northArrow, color = StatusCritical)

                        val southTail = Path().apply {
                            moveTo(center.x, center.y + tailLen)
                            lineTo(center.x + halfW * 0.8f, center.y)
                            lineTo(center.x - halfW * 0.8f, center.y)
                            close()
                        }
                        drawPath(southTail, color = accentColor.copy(alpha = 0.78f))
                    }

                    drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = center)
                }

                Column(verticalArrangement = Arrangement.Center) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = directionAr,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = (13f * activeScale.coerceIn(0.9f, 1.3f)).sp
                            ),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "${degInt.toString().padStart(3, '0')}°",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = (13f * activeScale.coerceIn(0.9f, 1.3f)).sp
                            ),
                            color = accentColor
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        hasGpsLock -> StatusOptimal
                                        hasLiveSensor -> accentColor
                                        else -> StatusCritical
                                    }
                                )
                        )
                        Text(
                            text = coordsText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = ChakraPetchFontFamily,
                                fontSize = (10f * activeScale.coerceIn(0.9f, 1.25f)).sp
                            ),
                            color = if (latitude != null) TextPrimary else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = "تعديل حجم البوصلة",
                    tint = accentColor.copy(alpha = 0.75f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }

    if (showCompassSizeDialog) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            AlertDialog(
                onDismissRequest = { showCompassSizeDialog = false },
                containerColor = CockpitCard,
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = { Text("تخصيص البوصلة وحجمها", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "حجم البوصلة الحالي: ${(activeScale * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = accentColor
                        )
                        Slider(
                            value = activeScale,
                            onValueChange = {
                                pinchScale = it
                                onScaleChange(it)
                            },
                            valueRange = 0.85f..1.55f,
                            colors = SliderDefaults.colors(
                                thumbColor = accentColor,
                                activeTrackColor = accentColor,
                                inactiveTrackColor = CockpitOutline
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "صغير" to 0.90f,
                                "متوسط" to 1.18f,
                                "كبير" to 1.48f
                            ).forEach { (label, preset) ->
                                val selected = abs(activeScale - preset) < 0.08f
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            pinchScale = preset
                                            onScaleChange(preset)
                                        },
                                    color = if (selected) accentColor else CockpitCardElevated,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            color = if (selected) ObsidianBlack else TextPrimary,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "الإحداثيات: $coordsText",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onRequestLocationPermission()
                            showCompassSizeDialog = false
                        }
                    ) {
                        Text("تفعيل/تحديث GPS", color = accentColor)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCompassSizeDialog = false }) {
                        Text("إغلاق", color = TextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun HavalLogoHeader(
    canNavigateBack: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("haval_header_logo"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = "العودة للشاشة الرئيسية",
            tint = if (canNavigateBack) accentColor else TextSecondary,
            modifier = Modifier.size(26.dp)
        )
        Text(
            text = "HAVAL",
            style = TextStyle(
                fontFamily = ChakraPetchFontFamily,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                letterSpacing = 4.sp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF8FAFC), Color(0xFF94A3B8), Color(0xFFE2E8F0))
                )
            )
        )
    }
}

@Composable
private fun LiveConnectivityStatusCluster(
    clockDate: ClockDateState,
    connectivity: SystemConnectivityState,
    hasGpsLock: Boolean,
    isMiniMapOpen: Boolean,
    surfaceColor: Color,
    compact: Boolean,
    showConnectivity: Boolean,
    showMiniMap: Boolean,
    onRequestLocationPermission: () -> Unit,
    onToggleMiniMap: () -> Unit
) {
    val context = LocalContext.current

    fun openAndroidSettings(action: String) {
        try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.testTag("top_connectivity_cluster")
    ) {
        if (!compact) {
            Text(
                text = "${clockDate.timeText} ${if (clockDate.periodAr == "ص") "AM" else "PM"}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = TextPrimary,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .testTag("top_clock_block")
            )
        }

        if (showConnectivity) {
            ConnectivityStatusChip(
                icon = Icons.Rounded.GpsFixed,
                label = "GPS",
                isConnected = hasGpsLock,
                surfaceColor = surfaceColor,
                contentDescription = if (hasGpsLock) "GPS متصل" else "GPS غير متصل",
                testTag = "status_gps_chip",
                onClick = onRequestLocationPermission
            )

            ConnectivityStatusChip(
                icon = Icons.Rounded.Language,
                label = "نت",
                isConnected = connectivity.isInternetConnected,
                surfaceColor = surfaceColor,
                contentDescription = if (connectivity.isInternetConnected) "الإنترنت متصل" else "الإنترنت مقطوع",
                testTag = "status_internet_chip",
                onClick = { openAndroidSettings(Settings.ACTION_WIFI_SETTINGS) }
            )

            ConnectivityStatusChip(
                icon = Icons.Rounded.SignalCellularAlt,
                label = "شبكة",
                isConnected = connectivity.isNetworkConnected,
                surfaceColor = surfaceColor,
                contentDescription = if (connectivity.isNetworkConnected) "الشبكة متصلة" else "الشبكة مقطوعة",
                testTag = "status_network_chip",
                onClick = { openAndroidSettings(Settings.ACTION_WIRELESS_SETTINGS) }
            )

            ConnectivityStatusChip(
                icon = Icons.Rounded.Bluetooth,
                label = "بلوتوث",
                isConnected = connectivity.isBluetoothConnected,
                surfaceColor = surfaceColor,
                contentDescription = if (connectivity.isBluetoothConnected) "البلوتوث متصل" else "البلوتوث غير متصل",
                testTag = "status_bluetooth_chip",
                onClick = { openAndroidSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }
            )
        }

        if (showMiniMap) {
            MiniGoogleMapShortcut(
                isConnected = hasGpsLock || connectivity.isInternetConnected,
                isSelected = isMiniMapOpen,
                onClick = onToggleMiniMap
            )
        }
    }
}

@Composable
private fun ConnectivityStatusChip(
    icon: ImageVector,
    label: String,
    isConnected: Boolean,
    surfaceColor: Color,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    val statusColor = if (isConnected) StatusOptimal else StatusCritical
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 38.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = surfaceColor,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = statusColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = statusColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MiniGoogleMapShortcut(
    isConnected: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val statusColor = if (isConnected) StatusOptimal else StatusCritical
    Surface(
        modifier = Modifier
            .size(width = 52.dp, height = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .testTag("mini_map_google_shortcut"),
        color = Color(0x990A1624),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(if (isSelected) 2.dp else 1.5.dp, if (isSelected) accent.primary else statusColor.copy(alpha = 0.85f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = Color(0x880C1A2A))
                drawLine(
                    color = Color(0xFF28425E),
                    start = Offset(0f, size.height * 0.34f),
                    end = Offset(size.width, size.height * 0.28f),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    color = Color(0xFF28425E),
                    start = Offset(size.width * 0.30f, 0f),
                    end = Offset(size.width * 0.42f, size.height),
                    strokeWidth = 2.dp.toPx()
                )
                val route = Path().apply {
                    moveTo(size.width * 0.14f, size.height * 0.82f)
                    cubicTo(
                        size.width * 0.36f,
                        size.height * 0.60f,
                        size.width * 0.56f,
                        size.height * 0.42f,
                        size.width * 0.82f,
                        size.height * 0.20f
                    )
                }
                drawPath(
                    path = route,
                    color = statusColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.5.dp.toPx(),
                    center = Offset(size.width * 0.52f, size.height * 0.48f)
                )
                drawCircle(
                    color = statusColor,
                    radius = 2.2.dp.toPx(),
                    center = Offset(size.width * 0.52f, size.height * 0.48f)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0x99060A10))
                    .padding(vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "خريطة",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isSelected) accent.primary else statusColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ProfessionalWeatherPill(
    weather: WeatherUiState,
    surfaceColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("weather_pill"),
        color = surfaceColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f))
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (weather) {
                    is WeatherUiState.Loading -> {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "جاري تحديث الطقس",
                            tint = accent.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "تحديث الطقس...",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }

                    is WeatherUiState.Ready -> {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(accent.primarySoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = weatherIcon(weather.weatherCode, weather.isDay),
                                contentDescription = weather.conditionAr,
                                tint = weatherIconTint(weather.weatherCode, weather.isDay, accent.primary),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "${weather.temperatureC}°C",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = ChakraPetchFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = TextPrimary
                                )
                                Text(
                                    text = weather.cityNameAr,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${weather.conditionAr} • رياح ${weather.windKmh} كم/س",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    is WeatherUiState.Error -> {
                        Icon(
                            imageVector = Icons.Rounded.Cloud,
                            contentDescription = "حالة الطقس",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${weather.cityNameAr} • ${weather.messageAr}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutCustomizeButton(
    accentColor: Color,
    surfaceColor: Color,
    isActive: Boolean,
    onClick: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .testTag("edit_layout_button"),
            color = if (isActive) accentColor else surfaceColor,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accentColor.copy(alpha = if (isActive) 0.9f else 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DashboardCustomize,
                    contentDescription = "تعديل التبويبات والأيقونات",
                    tint = if (isActive) ObsidianBlack else accentColor,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "الواجهة",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isActive) ObsidianBlack else TextPrimary
                )
            }
        }
    }
}

@Composable
private fun ScreenDimensionsButton(
    accentColor: Color,
    surfaceColor: Color,
    onClick: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .testTag("screen_dimensions_button"),
            color = surfaceColor,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AspectRatio,
                    contentDescription = "تعديل أبعاد الشاشة",
                    tint = accentColor,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "الأبعاد",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun WeatherCityDialog(
    selectedCityId: String,
    hasGpsLock: Boolean,
    onDismiss: () -> Unit,
    onSelectCity: (String) -> Unit,
    onRefresh: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = CockpitCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("اختر مدينة الطقس", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasGpsLock) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectCity("gps") },
                            color = if (selectedCityId == "gps") LocalCockpitAccent.current.primarySoft else CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.GpsFixed, contentDescription = null, tint = LocalCockpitAccent.current.primary)
                                Text("الموقع الحالي (GPS)", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    WeatherPresets.cities.forEach { city ->
                        val active = city.id == selectedCityId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectCity(city.id) },
                            color = if (active) LocalCockpitAccent.current.primarySoft else CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(city.nameAr, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                                if (active) {
                                    Text("مختار", color = LocalCockpitAccent.current.primary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onRefresh) {
                    Text("تحديث الآن", color = LocalCockpitAccent.current.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("إغلاق", color = TextSecondary)
                }
            }
        )
    }
}

private fun weatherIcon(code: Int, isDay: Boolean): ImageVector = when (code) {
    0 -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    1, 2, 3 -> Icons.Rounded.Cloud
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Icons.Rounded.Grain
    71, 73, 75 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.Cloud
}

private fun weatherIconTint(code: Int, isDay: Boolean, accentColor: Color): Color = when (code) {
    0 -> if (isDay) Color(0xFFFBBF24) else accentColor
    95, 96, 99 -> Color(0xFFF87171)
    else -> accentColor
}
