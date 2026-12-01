package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.preferences.resolveHudGlassColor
import com.example.ui.CockpitDestination
import com.example.ui.CockpitUiState
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class BottomDockTab(
    val destination: CockpitDestination,
    val titleAr: String,
    val icon: ImageVector,
    val badgeText: String,
    val tabColor: Color
)

@Composable
fun BottomCarbonDock(
    currentDestination: CockpitDestination,
    state: CockpitUiState,
    onSelect: (CockpitDestination) -> Unit,
    onOpenLayoutEditor: () -> Unit = {},
    modifier: Modifier = Modifier,
    isShortScreen: Boolean = false
) {
    val context = LocalContext.current
    val accent = LocalCockpitAccent.current
    val tabColors = state.settings.tabColors
    val tabAlpha = state.settings.tabBackgroundAlpha.coerceIn(0.05f, 0.88f)
    val glassBase = resolveHudGlassColor(
        style = state.settings.hudBackgroundStyle,
        accent = accent,
        alpha = tabAlpha
    )
    val oilRemaining = state.maintenanceCards.firstOrNull { it.entity.id == "engine_oil" }?.remainingPercent ?: 100

    fun launchGoogleMapsOrFallback() {
        val lat = state.telemetry.latitude
        val lon = state.telemetry.longitude
        val uri = if (lat != null && lon != null) {
            Uri.parse("geo:$lat,$lon?q=$lat,$lon")
        } else {
            Uri.parse("geo:0,0?q=")
        }
        val mapsIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(mapsIntent)
        } catch (_: Exception) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
            } else {
                Toast.makeText(
                    context,
                    "خرائط قوقل غير مثبتة — تم فتح الخريطة الداخلية",
                    Toast.LENGTH_SHORT
                ).show()
                onSelect(CockpitDestination.NAVIGATION)
            }
        }
    }

    val allTabsByRoute = mapOf(
        CockpitDestination.APPS.route to BottomDockTab(
            destination = CockpitDestination.APPS,
            titleAr = "التطبيقات",
            icon = Icons.Rounded.Apps,
            badgeText = "${state.deviceApps.size} تطبيق",
            tabColor = tabColors.apps
        ),
        CockpitDestination.NAVIGATION.route to BottomDockTab(
            destination = CockpitDestination.NAVIGATION,
            titleAr = "الخرائط",
            icon = Icons.Rounded.Map,
            badgeText = "قوقل ماب",
            tabColor = tabColors.navigation
        ),
        CockpitDestination.MEDIA.route to BottomDockTab(
            destination = CockpitDestination.MEDIA,
            titleAr = "الموسيقى",
            icon = Icons.Rounded.MusicNote,
            badgeText = state.music.currentTrack.title,
            tabColor = tabColors.media
        ),
        CockpitDestination.MAINTENANCE.route to BottomDockTab(
            destination = CockpitDestination.MAINTENANCE,
            titleAr = "الصيانة",
            icon = Icons.Rounded.Build,
            badgeText = "الزيت $oilRemaining%",
            tabColor = tabColors.maintenance
        ),
        CockpitDestination.VEHICLE.route to BottomDockTab(
            destination = CockpitDestination.VEHICLE,
            titleAr = "السيارة",
            icon = Icons.Rounded.DirectionsCar,
            badgeText = "${state.telemetry.engineTempC}°C • ${state.telemetry.frontLeftTire.pressurePsi} PSI",
            tabColor = tabColors.vehicle
        ),
        CockpitDestination.CUSTOMIZE.route to BottomDockTab(
            destination = CockpitDestination.CUSTOMIZE,
            titleAr = "الإعدادات",
            icon = Icons.Rounded.Settings,
            badgeText = "الثيمات والشفافية",
            tabColor = tabColors.customize
        )
    )
    val tabs = state.settings.visibleDockTabs.mapNotNull { allTabsByRoute[it] }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 10.dp, vertical = if (isShortScreen) 4.dp else 8.dp)
        ) {
            val fitAllTabs = maxWidth >= 560.dp || tabs.size <= 3

            if (tabs.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenLayoutEditor)
                        .testTag("bottom_dock_empty_customize"),
                    color = glassBase,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "إضافة وتعديل التبويبات السفلية +",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent.primary
                        )
                    }
                }
            } else if (fitAllTabs) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEach { tab ->
                        DockTabItem(
                            tab = tab,
                            isSelected = currentDestination == tab.destination,
                            isShortScreen = isShortScreen,
                            glassBaseColor = glassBase,
                            tabAlpha = tabAlpha,
                            onClick = {
                                if (tab.destination == CockpitDestination.NAVIGATION) {
                                    launchGoogleMapsOrFallback()
                                } else if (currentDestination == tab.destination) {
                                    onSelect(CockpitDestination.COCKPIT)
                                } else {
                                    onSelect(tab.destination)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEach { tab ->
                        DockTabItem(
                            tab = tab,
                            isSelected = currentDestination == tab.destination,
                            isShortScreen = isShortScreen,
                            glassBaseColor = glassBase,
                            tabAlpha = tabAlpha,
                            onClick = {
                                if (tab.destination == CockpitDestination.NAVIGATION) {
                                    launchGoogleMapsOrFallback()
                                } else if (currentDestination == tab.destination) {
                                    onSelect(CockpitDestination.COCKPIT)
                                } else {
                                    onSelect(tab.destination)
                                }
                            },
                            modifier = Modifier.width(98.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockTabItem(
    tab: BottomDockTab,
    isSelected: Boolean,
    isShortScreen: Boolean,
    glassBaseColor: Color,
    tabAlpha: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabColor = tab.tabColor
    val borderBrush = Brush.verticalGradient(
        colors = if (isSelected) {
            listOf(tabColor.copy(alpha = 0.92f), tabColor.copy(alpha = 0.28f))
        } else {
            listOf(tabColor.copy(alpha = 0.48f), Color.White.copy(alpha = 0.12f))
        }
    )

    Surface(
        modifier = modifier
            .heightIn(min = if (isShortScreen) 60.dp else 74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("bottom_dock_${tab.destination.route}"),
        color = Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderBrush)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = if (isSelected) {
                            listOf(
                                tabColor.copy(alpha = (tabAlpha * 0.55f + 0.12f).coerceAtMost(0.45f)),
                                glassBaseColor.copy(alpha = (tabAlpha + 0.14f).coerceAtMost(0.88f))
                            )
                        } else {
                            listOf(
                                glassBaseColor.copy(alpha = tabAlpha),
                                glassBaseColor.copy(alpha = (tabAlpha * 0.78f).coerceAtLeast(0.04f))
                            )
                        }
                    )
                )
                .drawBehind {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                tabColor.copy(alpha = if (isSelected) 0.95f else 0.50f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(0f, 1.dp.toPx()),
                        end = Offset(size.width, 1.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                .padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.titleAr,
                    tint = if (isSelected) tabColor else tabColor.copy(alpha = 0.90f),
                    modifier = Modifier.size(23.dp)
                )
                Text(
                    text = tab.titleAr,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (isSelected) tabColor else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
