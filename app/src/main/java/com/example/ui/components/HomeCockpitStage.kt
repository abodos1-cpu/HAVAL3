package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.SpeedometerStyle
import com.example.data.weather.WeatherPresets
import com.example.ui.ClockDateState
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
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeCockpitStage(
    state: CockpitUiState,
    isWide: Boolean,
    onCycleSpeedometerStyle: () -> Unit,
    onCycleStreetSpeedLimit: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onNavigate: (CockpitDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val cityName = WeatherPresets.findById(state.settings.selectedCityId).nameAr
    val isOverSpeedLimit = state.telemetry.speedKmh > state.settings.speedLimitKmh

    if (isWide) {
        // Exact split-screen layout from reference image: Left Haval H9 Hero (~35%) + Right Interactive Night Map (~65%)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianBlack)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Side: User's Black Haval H9 + City Label + Quick Telemetry Pills
                    VehicleHeroSidePanel(
                        state = state,
                        cityName = cityName,
                        onNavigate = onNavigate,
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                    )

                    // Right Side: Large Interactive Night City Map + Floating Clock + Floating Speedometer & Speed Limit Sign
                    InteractiveMapHeroCanvas(
                        state = state,
                        isOverSpeedLimit = isOverSpeedLimit,
                        onCycleSpeedometerStyle = onCycleSpeedometerStyle,
                        onCycleStreetSpeedLimit = onCycleStreetSpeedLimit,
                        onRequestLocationPermission = onRequestLocationPermission,
                        modifier = Modifier
                            .weight(0.65f)
                            .fillMaxHeight()
                    )
                }

                // Glowing diagonal light divider between Car panel and Interactive Map
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val splitX = size.width * 0.35f
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accent.primary.copy(alpha = 0.0f),
                                accent.primary.copy(alpha = 0.85f),
                                accent.primary.copy(alpha = 0.0f)
                            )
                        ),
                        start = Offset(splitX + 10.dp.toPx(), 0f),
                        end = Offset(splitX - 10.dp.toPx(), size.height),
                        strokeWidth = 2.5.dp.toPx()
                    )
                }
            }
        }
    } else {
        // Portrait / Compact adaptive layout preserving both large Interactive Map and Haval H9 Hero side-by-side/stacked
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                InteractiveMapHeroCanvas(
                    state = state,
                    isOverSpeedLimit = isOverSpeedLimit,
                    onCycleSpeedometerStyle = onCycleSpeedometerStyle,
                    onCycleStreetSpeedLimit = onCycleStreetSpeedLimit,
                    onRequestLocationPermission = onRequestLocationPermission,
                    modifier = Modifier.fillMaxSize()
                )
            }

            VehicleHeroSidePanel(
                state = state,
                cityName = cityName,
                onNavigate = onNavigate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(20.dp))
            )
        }
    }
}

@Composable
private fun VehicleHeroSidePanel(
    state: CockpitUiState,
    cityName: String,
    onNavigate: (CockpitDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val oilRemaining = state.maintenanceCards.firstOrNull { it.entity.id == "engine_oil" }?.remainingPercent ?: 100

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF07101F), Color(0xFF04070D))
                    )
                )
        ) {
            // User's Black Haval H9 Photograph blended seamlessly
            Image(
                painter = painterResource(id = R.drawable.img_user_haval_h9),
                contentDescription = "سيارتي هافال H9 الأسود",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 18.dp, bottom = 26.dp)
            )

            // Smooth vignette blend edges
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF060B14).copy(alpha = 0.82f),
                                Color.Transparent,
                                Color(0xFF060B14).copy(alpha = 0.90f)
                            )
                        )
                    )
            )

            // Top City / Landmark & Vehicle Title
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = "هافال H9 • $cityName",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "العداد: ${String.format("%,.0f", state.settings.odometerKm)} كم",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.primary
                )
            }

            // Bottom Quick Telemetry Strip (Engine Temp, Gearbox Temp, TPMS, Maintenance)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MiniVehicleBadge(
                    icon = Icons.Rounded.DeviceThermostat,
                    label = "محرك/قير",
                    value = "${state.telemetry.engineTempC}° / ${state.telemetry.gearboxTempC}°",
                    accentColor = accent.primary,
                    onClick = { onNavigate(CockpitDestination.VEHICLE) },
                    modifier = Modifier.weight(1f)
                )
                MiniVehicleBadge(
                    icon = Icons.Rounded.TireRepair,
                    label = "الإطارات",
                    value = "${state.telemetry.frontLeftTire.pressurePsi} PSI",
                    accentColor = StatusOptimal,
                    onClick = { onNavigate(CockpitDestination.VEHICLE) },
                    modifier = Modifier.weight(1f)
                )
                MiniVehicleBadge(
                    icon = Icons.Rounded.Build,
                    label = "الزيت",
                    value = "$oilRemaining%",
                    accentColor = accent.secondary,
                    onClick = { onNavigate(CockpitDestination.APPS_MAINTENANCE) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MiniVehicleBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = Color(0xCC0D1422),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(icon, contentDescription = label, tint = accentColor, modifier = Modifier.size(13.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InteractiveMapHeroCanvas(
    state: CockpitUiState,
    isOverSpeedLimit: Boolean,
    onCycleSpeedometerStyle: () -> Unit,
    onCycleStreetSpeedLimit: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    var zoom by remember { mutableFloatStateOf(1.15f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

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

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .background(Color(0xFF090C12))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        panOffset += dragAmount
                    }
                }
                .testTag("interactive_map_background")
        ) {
            // Golden-lit Night Aerial City Map matching reference screenshot
            GoldenNightAerialMapCanvas(
                bearingDeg = state.telemetry.compassBearingDeg,
                accentColor = accent.primary,
                zoomScale = zoom,
                panOffset = panOffset,
                modifier = Modifier.fillMaxSize()
            )

            // Top-Left GPS & Overspeed Alert Banner
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (!state.hasLocationPermission) onRequestLocationPermission()
                            },
                        color = Color(0xD90B111C),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GpsFixed,
                                contentDescription = "حالة نظام تحديد المواقع",
                                tint = if (state.telemetry.hasGpsLock) StatusOptimal else accent.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            val gpsText = when {
                                state.telemetry.hasGpsLock && state.telemetry.latitude != null ->
                                    "GPS نشط (${String.format("%.3f", state.telemetry.latitude)}, ${String.format("%.3f", state.telemetry.longitude)})"
                                state.hasLocationPermission -> "جاري التقاط إشارة GPS..."
                                else -> "اضغط لتفعيل GPS المباشر"
                            }
                            Text(
                                text = gpsText,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }

                    AnimatedVisibility(visible = isOverSpeedLimit) {
                        Surface(
                            color = StatusCritical.copy(alpha = pulseAlpha),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.65f)),
                            modifier = Modifier.testTag("overspeed_warning_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Warning, contentDescription = "تحذير تجاوز السرعة", tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "تحذير: تجاوزت السرعة القصوى (${state.settings.speedLimitKmh} كم/س)!",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Floating Glass Analog+Digital Clock Card (Top-Right, matching reference image)
            FloatingClockWidget(
                clockDate = state.clockDate,
                accentColor = accent.primary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )

            // Floating Map Zoom & Recenter buttons (Bottom-Right)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MapControlCircleButton(
                    icon = Icons.Rounded.Add,
                    description = "تكبير الخريطة",
                    onClick = { zoom = (zoom + 0.25f).coerceAtMost(2.5f) }
                )
                MapControlCircleButton(
                    icon = Icons.Rounded.Remove,
                    description = "تصغير الخريطة",
                    onClick = { zoom = (zoom - 0.25f).coerceAtLeast(0.65f) }
                )
                MapControlCircleButton(
                    icon = Icons.Rounded.MyLocation,
                    description = "إعادة تمركز الخريطة",
                    tint = accent.primary,
                    onClick = {
                        panOffset = Offset.Zero
                        zoom = 1.15f
                    }
                )
            }

            // Floating Speedometer + Red Road Speed Limit Sign (Bottom-Left, matching reference image!)
            FloatingSpeedometerOverlay(
                speedKmh = state.telemetry.speedKmh,
                speedLimitKmh = state.settings.speedLimitKmh,
                style = state.settings.speedometerStyle,
                isOverLimit = isOverSpeedLimit,
                pulseAlpha = pulseAlpha,
                accentColor = accent.primary,
                onCycleSpeedometerStyle = onCycleSpeedometerStyle,
                onCycleStreetSpeedLimit = onCycleStreetSpeedLimit,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            )
        }
    }
}

@Composable
private fun FloatingClockWidget(
    clockDate: ClockDateState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("floating_map_clock"),
        color = Color(0xD90E1624),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Minimalist analog clock icon matching reference
            Canvas(modifier = Modifier.size(34.dp)) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.7f),
                    style = Stroke(width = 1.6.dp.toPx())
                )
                drawLine(
                    color = TextPrimary,
                    start = center,
                    end = Offset(center.x, center.y - size.minDimension * 0.28f),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = accentColor,
                    start = center,
                    end = Offset(center.x + size.minDimension * 0.24f, center.y + size.minDimension * 0.12f),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            Column {
                Text(
                    text = "${clockDate.timeText} ${if (clockDate.periodAr == "ص") "AM" else "PM"}",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = ChakraPetchFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
                Text(
                    text = clockDate.dateTextAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun FloatingSpeedometerOverlay(
    speedKmh: Int,
    speedLimitKmh: Int,
    style: SpeedometerStyle,
    isOverLimit: Boolean,
    pulseAlpha: Float,
    accentColor: Color,
    onCycleSpeedometerStyle: () -> Unit,
    onCycleStreetSpeedLimit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedSpeed by animateFloatAsState(
        targetValue = speedKmh.toFloat().coerceIn(0f, 220f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "floating_speed"
    )
    val borderCol by animateColorAsState(
        targetValue = if (isOverLimit) StatusCritical.copy(alpha = pulseAlpha) else accentColor.copy(alpha = 0.45f),
        label = "speed_border"
    )
    val gaugeColor = if (isOverLimit) StatusCritical else accentColor

    Surface(
        modifier = modifier.testTag("floating_speedometer_overlay"),
        color = Color(0xE00C1320),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.5.dp, borderCol)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Speedometer dial (tap to cycle between Classic, Digital Sport, Minimal HUD!)
            Box(
                modifier = Modifier
                    .size(width = 132.dp, height = 104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onCycleSpeedometerStyle)
                    .testTag("switch_speedometer_button"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val d = size.minDimension * 0.94f
                    val r = d / 2f
                    val c = Offset(size.width / 2f, size.height * 0.56f)
                    val tl = Offset(c.x - r, c.y - r)
                    val arcSize = Size(d, d)

                    if (style == SpeedometerStyle.DIGITAL_SPORT) {
                        val segs = 18
                        val activeSegs = ((animatedSpeed / 220f) * segs).toInt()
                        for (i in 0 until segs) {
                            drawArc(
                                color = if (i < activeSegs) gaugeColor else CockpitOutline,
                                startAngle = 150f + i * (240f / segs) + 1.5f,
                                sweepAngle = (240f / segs) - 3f,
                                useCenter = false,
                                topLeft = tl,
                                size = arcSize,
                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Butt)
                            )
                        }
                    } else {
                        drawArc(
                            color = CockpitOutline,
                            startAngle = 150f,
                            sweepAngle = 240f,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = gaugeColor,
                            startAngle = 150f,
                            sweepAngle = (animatedSpeed / 220f) * 240f,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                        if (style == SpeedometerStyle.CLASSIC_ANALOG) {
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
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    Text(
                        text = "${animatedSpeed.toInt()}",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = ChakraPetchFontFamily,
                            fontSize = 30.sp,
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

            // Classic Red-Ring Road Speed Limit Sign (tap to cycle 40 / 60 / 80 / 100 / 120)
            Surface(
                modifier = Modifier
                    .size(56.dp)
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
                            fontSize = 20.sp
                        ),
                        color = Color(0xFF0F172A)
                    )
                }
            }
        }
    }
}

@Composable
private fun MapControlCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        color = Color(0xD90E1522),
        shape = CircleShape,
        border = BorderStroke(1.dp, CockpitOutline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun GoldenNightAerialMapCanvas(
    bearingDeg: Float,
    accentColor: Color,
    zoomScale: Float,
    panOffset: Offset,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        // Deep aerial night city ground
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF15171E), Color(0xFF080A0F)),
                center = Offset(size.width * 0.55f, size.height * 0.48f),
                radius = size.maxDimension * 0.85f
            )
        )

        val w = size.width
        val h = size.height
        val cx = w * 0.54f + panOffset.x
        val cy = h * 0.52f + panOffset.y

        // Warm golden-amber illuminated city grid blocks (matching the aerial Riyadh night map!)
        val gridSpacing = 48.dp.toPx() * zoomScale
        val blockRoadGlow = Color(0xFFD97706).copy(alpha = 0.24f)
        val blockRoadCore = Color(0xFFFBBF24).copy(alpha = 0.42f)

        var gx = (cx % gridSpacing) - gridSpacing
        while (gx < w + gridSpacing) {
            drawLine(blockRoadGlow, Offset(gx, 0f), Offset(gx, h), strokeWidth = 5.dp.toPx())
            drawLine(blockRoadCore, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.2.dp.toPx())
            gx += gridSpacing
        }
        var gy = (cy % gridSpacing) - gridSpacing
        while (gy < h + gridSpacing) {
            drawLine(blockRoadGlow, Offset(0f, gy), Offset(w, gy), strokeWidth = 5.dp.toPx())
            drawLine(blockRoadCore, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.2.dp.toPx())
            gy += gridSpacing
        }

        // Major golden-lit arterial highways & interchanges
        val highwayGlow = Color(0xFFF59E0B).copy(alpha = 0.34f)
        val highwayCore = Color(0xFFFDE68A).copy(alpha = 0.78f)
        val arteries = listOf(
            Offset(cx - 320 * zoomScale, cy - 220 * zoomScale) to Offset(cx + 320 * zoomScale, cy + 200 * zoomScale),
            Offset(cx - 280 * zoomScale, cy + 210 * zoomScale) to Offset(cx + 340 * zoomScale, cy - 190 * zoomScale),
            Offset(cx - 90 * zoomScale, 0f) to Offset(cx + 110 * zoomScale, h)
        )
        arteries.forEach { (start, end) ->
            drawLine(highwayGlow, start, end, strokeWidth = 12.dp.toPx(), cap = StrokeCap.Round)
            drawLine(highwayCore, start, end, strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
        }

        // Glowing circular highway interchange ring
        drawCircle(
            color = highwayGlow,
            radius = 52.dp.toPx() * zoomScale,
            center = Offset(cx + 50 * zoomScale, cy - 45 * zoomScale),
            style = Stroke(width = 9.dp.toPx())
        )
        drawCircle(
            color = highwayCore,
            radius = 52.dp.toPx() * zoomScale,
            center = Offset(cx + 50 * zoomScale, cy - 45 * zoomScale),
            style = Stroke(width = 2.dp.toPx())
        )

        // Glowing Cyan Navigation Route Path (exact match to screenshot's glowing cyan route!)
        val routePath = Path().apply {
            moveTo(cx - 34 * zoomScale, cy + 120 * zoomScale)
            lineTo(cx + 76 * zoomScale, cy + 88 * zoomScale)
            lineTo(cx + 38 * zoomScale, cy - 28 * zoomScale)
            lineTo(cx - 18 * zoomScale, cy - 170 * zoomScale)
        }
        drawPath(
            path = routePath,
            color = accentColor.copy(alpha = 0.32f),
            style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = routePath,
            color = accentColor,
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Cyan Vehicle Arrow on the route
        val carPos = Offset(cx + 68 * zoomScale, cy + 62 * zoomScale)
        rotate(degrees = -22f + (bearingDeg % 30f), pivot = carPos) {
            drawCircle(
                color = accentColor.copy(alpha = 0.25f),
                radius = 18.dp.toPx(),
                center = carPos
            )
            val arrow = Path().apply {
                moveTo(carPos.x, carPos.y - 13.dp.toPx())
                lineTo(carPos.x + 10.dp.toPx(), carPos.y + 10.dp.toPx())
                lineTo(carPos.x, carPos.y + 5.dp.toPx())
                lineTo(carPos.x - 10.dp.toPx(), carPos.y + 10.dp.toPx())
                close()
            }
            drawPath(arrow, color = accentColor)
        }
    }
}
