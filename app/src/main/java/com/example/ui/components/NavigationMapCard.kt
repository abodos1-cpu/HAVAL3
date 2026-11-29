package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.telemetry.VehicleTelemetryState
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class NavDestinationPreset(
    val id: String,
    val titleAr: String,
    val distanceKm: String,
    val etaMin: Int,
    val nextTurnAr: String
)

private val navPresets = listOf(
    NavDestinationPreset("home", "المنزل", "14.2 كم", 16, "اتجه يميناً بعد 450 م • طريق الملك فهد"),
    NavDestinationPreset("fuel", "أقرب محطة وقود", "3.4 كم", 5, "استمر للأمام 1.2 كم • مخرج 7"),
    NavDestinationPreset("service", "مركز صيانة هافال", "19.8 كم", 22, "انعطف يساراً بعد 800 م • طريق خريص"),
    NavDestinationPreset("work", "مقر العمل", "11.5 كم", 14, "الطريق سالك • سرعة متوقعة 85 كم/س")
)

@Composable
fun NavigationMapCard(
    telemetry: VehicleTelemetryState,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenFullMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    var selectedPreset by remember { mutableStateOf(navPresets.first()) }

    Surface(
        modifier = modifier.testTag("navigation_map_card"),
        color = CockpitCard,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, CockpitOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = "خريطة الملاحة",
                        tint = accent.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "خريطة الملاحة",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                IconButton(
                    onClick = onOpenFullMap,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("open_full_map_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "توسيع الخريطة",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Turn instruction banner
            Surface(
                color = CockpitCardElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TurnRight,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedPreset.nextTurnAr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "الوجهة: ${selectedPreset.titleAr} • ${selectedPreset.distanceKm} (${selectedPreset.etaMin} دقيقة)",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent.primary
                        )
                    }
                }
            }

            // Interactive Vector Night Map Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                NightAutomotiveMapCanvas(
                    bearingDeg = telemetry.compassBearingDeg,
                    accentColor = accent.primary,
                    zoomScale = 1f,
                    panOffset = Offset.Zero,
                    modifier = Modifier.fillMaxSize()
                )

                // GPS status pill
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clickable {
                            if (!hasLocationPermission) onRequestLocationPermission()
                        },
                    color = ObsidianBlack.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CockpitOutline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GpsFixed,
                            contentDescription = "حالة GPS",
                            tint = if (telemetry.hasGpsLock) StatusOptimal else accent.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                telemetry.hasGpsLock -> "GPS متصل"
                                hasLocationPermission -> "جاري تحديد الموقع"
                                else -> "تفعيل GPS"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Quick destination chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                navPresets.forEach { preset ->
                    val selected = preset.id == selectedPreset.id
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedPreset = preset },
                        color = if (selected) accent.primarySoft else CockpitCardElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selected) accent.primary else CockpitOutline)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.titleAr,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) accent.primary else TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NavigationScreen(
    telemetry: VehicleTelemetryState,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val context = LocalContext.current
    var zoom by remember { mutableFloatStateOf(1.1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedPreset by remember { mutableStateOf(navPresets.first()) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = CockpitCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "نظام الملاحة الليلي - هافال H9",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        val coords = if (telemetry.latitude != null && telemetry.longitude != null) {
                            String.format("%.4f, %.4f", telemetry.latitude, telemetry.longitude)
                        } else {
                            "24.7136, 46.6753 (موقع افتراضي حتى تفعيل GPS)"
                        }
                        Text(
                            text = coords,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextSecondary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!hasLocationPermission) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onRequestLocationPermission),
                                color = accent.primary,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("تفعيل GPS", color = ObsidianBlack, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val query = Uri.encode(selectedPreset.titleAr)
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$query"))
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                    }
                                },
                            color = CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                                Text("فتح في خرائط جوجل", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Large Interactive Night Map
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                panOffset += dragAmount
                            }
                        }
                ) {
                    NightAutomotiveMapCanvas(
                        bearingDeg = telemetry.compassBearingDeg,
                        accentColor = accent.primary,
                        zoomScale = zoom,
                        panOffset = panOffset,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Speed + Compass overlay
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        color = ObsidianBlack.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CockpitOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${telemetry.speedKmh} كم/س",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = ChakraPetchFontFamily),
                                color = accent.primary
                            )
                            Icon(Icons.Rounded.Explore, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${telemetry.compassBearingDeg.toInt()}°",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }

                    // Map Zoom & Recenter controls
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { zoom = (zoom + 0.25f).coerceAtMost(2.5f) },
                            color = ObsidianBlack.copy(alpha = 0.86f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, CockpitOutline)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Add, contentDescription = "تكبير الخريطة", tint = TextPrimary)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { zoom = (zoom - 0.25f).coerceAtLeast(0.6f) },
                            color = ObsidianBlack.copy(alpha = 0.86f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, CockpitOutline)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Remove, contentDescription = "تصغير الخريطة", tint = TextPrimary)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    panOffset = Offset.Zero
                                    zoom = 1.1f
                                },
                            color = accent.primary,
                            shape = CircleShape
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = "إعادة التمركز", tint = ObsidianBlack)
                            }
                        }
                    }
                }

                // Destination selector row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    navPresets.forEach { preset ->
                        val active = preset.id == selectedPreset.id
                        val icon = when (preset.id) {
                            "home" -> Icons.Rounded.Home
                            "fuel" -> Icons.Rounded.LocalGasStation
                            "work" -> Icons.Rounded.Work
                            else -> Icons.AutoMirrored.Rounded.DirectionsBike
                        }
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedPreset = preset },
                            color = if (active) accent.primarySoft else CockpitCardElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = if (active) accent.primary else TextSecondary, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(preset.titleAr, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                    Text("${preset.distanceKm} • ${preset.etaMin} د", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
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
private fun NightAutomotiveMapCanvas(
    bearingDeg: Float,
    accentColor: Color,
    zoomScale: Float,
    panOffset: Offset,
    modifier: Modifier = Modifier
) {
    GoldenNightAerialMapCanvas(
        bearingDeg = bearingDeg,
        accentColor = accentColor,
        zoomScale = zoomScale,
        panOffset = panOffset,
        modifier = modifier
    )
}
