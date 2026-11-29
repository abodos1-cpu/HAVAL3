package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.telemetry.DriveGear
import com.example.data.weather.WeatherPresets
import com.example.data.weather.WeatherUiState
import com.example.ui.ClockDateState
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TopStatusBar(
    clockDate: ClockDateState,
    weather: WeatherUiState,
    currentGear: DriveGear,
    isDemoMode: Boolean,
    hasGpsLock: Boolean,
    selectedCityId: String,
    isCompact: Boolean,
    canNavigateBack: Boolean,
    onBackToHome: () -> Unit,
    onSelectGear: (DriveGear) -> Unit,
    onToggleDemo: () -> Unit,
    onSelectWeatherCity: (String) -> Unit,
    onRefreshWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    var showCityPicker by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0F18), Color(0xFF060910))
                )
            )
            .drawBehind {
                // Subtle diagonal carbon-fiber weave pattern
                val step = 12.dp.toPx()
                val stripeColor = Color.White.copy(alpha = 0.025f)
                var x = -size.height
                while (x < size.width + size.height) {
                    drawLine(
                        color = stripeColor,
                        start = Offset(x, 0f),
                        end = Offset(x + size.height, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                    x += step
                }
                // Subtle glowing bottom hairline
                drawLine(
                    color = accent.primary.copy(alpha = 0.35f),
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
                            ProfessionalWeatherPill(
                                weather = weather,
                                onClick = { showCityPicker = true }
                            )
                            SystemStatusCluster(clockDate = clockDate, compact = true)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GearStrip(
                        currentGear = currentGear,
                        accentColor = accent.primary,
                        onSelectGear = onSelectGear,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    DemoModeButton(
                        isDemoMode = isDemoMode,
                        accentColor = accent.primary,
                        onClick = onToggleDemo
                    )
                }
            }
        } else {
            // Wide Car Head Unit Header: < HAVAL on left, Gear + Demo center, Weather + Time + WiFi/Signal/Battery on right
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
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
                        GearStrip(
                            currentGear = currentGear,
                            accentColor = accent.primary,
                            onSelectGear = onSelectGear
                        )
                        DemoModeButton(
                            isDemoMode = isDemoMode,
                            accentColor = accent.primary,
                            onClick = onToggleDemo
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfessionalWeatherPill(
                            weather = weather,
                            onClick = { showCityPicker = true }
                        )
                        SystemStatusCluster(clockDate = clockDate, compact = false)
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
private fun SystemStatusCluster(clockDate: ClockDateState, compact: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("top_clock_block")
    ) {
        if (!compact) {
            Text(
                text = "${clockDate.timeText} ${if (clockDate.periodAr == "ص") "AM" else "PM"}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = TextPrimary
            )
        }
        Icon(
            imageVector = Icons.Rounded.Wifi,
            contentDescription = "واي فاي متصل",
            tint = TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Icon(
            imageVector = Icons.Rounded.SignalCellularAlt,
            contentDescription = "قوة الإشارة",
            tint = TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Icon(
            imageVector = Icons.Rounded.BatteryFull,
            contentDescription = "بطارية السيارة",
            tint = StatusOptimal,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun ProfessionalWeatherPill(
    weather: WeatherUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    Surface(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("weather_pill"),
        color = CockpitCardElevated.copy(alpha = 0.9f),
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
private fun GearStrip(
    currentGear: DriveGear,
    accentColor: Color,
    onSelectGear: (DriveGear) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(12.dp))
            .background(CockpitCardElevated.copy(alpha = 0.8f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DriveGear.entries.forEach { gear ->
            val selected = gear == currentGear
            val bg by animateColorAsState(
                targetValue = if (selected) accentColor else Color.Transparent,
                label = "gear_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) Color(0xFF06090F) else TextSecondary,
                label = "gear_fg"
            )
            Box(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg)
                    .clickable { onSelectGear(gear) }
                    .padding(horizontal = 9.dp, vertical = 6.dp)
                    .testTag("gear_${gear.symbol.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = gear.symbol,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = ChakraPetchFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = fg
                )
            }
        }
    }
}

@Composable
private fun DemoModeButton(
    isDemoMode: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            modifier = Modifier
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .testTag("demo_simulation_toggle"),
            color = if (isDemoMode) StatusOptimal.copy(alpha = 0.2f) else CockpitCardElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (isDemoMode) StatusOptimal else CockpitOutline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (isDemoMode) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = "تبديل وضع المحاكاة التجريبية",
                    tint = if (isDemoMode) StatusOptimal else accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isDemoMode) "إيقاف" else "محاكاة",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isDemoMode) StatusOptimal else TextPrimary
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
