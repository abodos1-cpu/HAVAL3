package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.CockpitDestination
import com.example.ui.CockpitUiState
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class BottomDockTab(
    val destination: CockpitDestination,
    val titleAr: String,
    val icon: ImageVector,
    val badgeText: String
)

@Composable
fun BottomCarbonDock(
    currentDestination: CockpitDestination,
    state: CockpitUiState,
    onSelect: (CockpitDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val oilRemaining = state.maintenanceCards.firstOrNull { it.entity.id == "engine_oil" }?.remainingPercent ?: 100

    // Exact 5 cards in RTL order matching screenshot: التطبيقات | الخرائط | الموسيقى | السيارة | الإعدادات
    val tabs = listOf(
        BottomDockTab(
            destination = CockpitDestination.APPS_MAINTENANCE,
            titleAr = "التطبيقات",
            icon = Icons.Rounded.Apps,
            badgeText = "الصيانة • الزيت $oilRemaining%"
        ),
        BottomDockTab(
            destination = CockpitDestination.NAVIGATION,
            titleAr = "الخرائط",
            icon = Icons.Rounded.Map,
            badgeText = if (state.telemetry.hasGpsLock) "GPS متصل" else "الملاحة"
        ),
        BottomDockTab(
            destination = CockpitDestination.MEDIA,
            titleAr = "الموسيقى",
            icon = Icons.Rounded.MusicNote,
            badgeText = state.music.currentTrack.title
        ),
        BottomDockTab(
            destination = CockpitDestination.VEHICLE,
            titleAr = "السيارة",
            icon = Icons.Rounded.DirectionsCar,
            badgeText = "${state.telemetry.engineTempC}°C • ${state.telemetry.frontLeftTire.pressurePsi} PSI"
        ),
        BottomDockTab(
            destination = CockpitDestination.CUSTOMIZE,
            titleAr = "الإعدادات",
            icon = Icons.Rounded.Settings,
            badgeText = "الألوان والعداد"
        )
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { tab ->
                val isSelected = currentDestination == tab.destination
                val borderBrush = Brush.verticalGradient(
                    colors = if (isSelected) {
                        listOf(accent.primary, accent.primary.copy(alpha = 0.25f))
                    } else {
                        listOf(accent.primary.copy(alpha = 0.55f), Color(0xFF1A2536))
                    }
                )

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 76.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (isSelected) {
                                onSelect(CockpitDestination.COCKPIT)
                            } else {
                                onSelect(tab.destination)
                            }
                        }
                        .testTag("bottom_dock_${tab.destination.route}"),
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, borderBrush)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    colors = if (isSelected) {
                                        listOf(accent.primarySoft, Color(0xFF0A101A))
                                    } else {
                                        listOf(Color(0xE60E1522), Color(0xF2080C14))
                                    }
                                )
                            )
                            .drawBehind {
                                // Subtle carbon weave diagonal stripes
                                val step = 10.dp.toPx()
                                val stripe = Color.White.copy(alpha = 0.025f)
                                var x = -size.height
                                while (x < size.width + size.height) {
                                    drawLine(
                                        color = stripe,
                                        start = Offset(x, 0f),
                                        end = Offset(x + size.height, size.height),
                                        strokeWidth = 2.dp.toPx()
                                    )
                                    x += step
                                }
                                // Top cyan edge glow
                                drawLine(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            accent.primary.copy(alpha = if (isSelected) 0.95f else 0.55f),
                                            Color.Transparent
                                        )
                                    ),
                                    start = Offset(0f, 1.dp.toPx()),
                                    end = Offset(size.width, 1.dp.toPx()),
                                    strokeWidth = 2.dp.toPx()
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.titleAr,
                                tint = if (isSelected) accent.primary else TextPrimary.copy(alpha = 0.88f),
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = tab.titleAr,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (isSelected) accent.primary else TextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = tab.badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
