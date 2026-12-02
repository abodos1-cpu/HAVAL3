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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MenuBook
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
import com.example.ui.theme.LocalCockpitTextColors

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
    isShortScreen: Boolean = false,
    isEditLayoutMode: Boolean = false
) {
    val context = LocalContext.current
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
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
            titleAr = "القرآن",
            icon = Icons.Rounded.MenuBook,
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
                .padding(horizontal = 10.dp, vertical = if (isShortScreen) 3.dp else 6.dp)
        ) {
            val fitAllTabs = maxWidth >= 520.dp || tabs.size <= 3

            if (tabs.isEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenLayoutEditor)
                            .testTag("bottom_dock_empty_customize"),
                        color = glassBase,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "إضافة وتعديل التبويبات السفلية +",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent.primary
                            )
                        }
                    }
                    DockLayoutEditorButton(
                        isEditLayoutMode = isEditLayoutMode,
                        isShortScreen = isShortScreen,
                        glassBaseColor = glassBase,
                        tabAlpha = tabAlpha,
                        accentColor = accent.primary,
                        onClick = onOpenLayoutEditor,
                        modifier = Modifier.widthIn(min = 82.dp)
                    )
                }
            } else if (fitAllTabs) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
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
                    DockLayoutEditorButton(
                        isEditLayoutMode = isEditLayoutMode,
                        isShortScreen = isShortScreen,
                        glassBaseColor = glassBase,
                        tabAlpha = tabAlpha,
                        accentColor = accent.primary,
                        onClick = onOpenLayoutEditor,
                        modifier = Modifier.weight(0.86f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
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
                            modifier = Modifier.width(88.dp)
                        )
                    }
                    DockLayoutEditorButton(
                        isEditLayoutMode = isEditLayoutMode,
                        isShortScreen = isShortScreen,
                        glassBaseColor = glassBase,
                        tabAlpha = tabAlpha,
                        accentColor = accent.primary,
                        onClick = onOpenLayoutEditor,
                        modifier = Modifier.width(80.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DockLayoutEditorButton(
    isEditLayoutMode: Boolean,
    isShortScreen: Boolean,
    glassBaseColor: Color,
    tabAlpha: Float,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderBrush = Brush.verticalGradient(
        colors = if (isEditLayoutMode) {
            listOf(accentColor.copy(alpha = 0.95f), accentColor.copy(alpha = 0.35f))
        } else {
            listOf(accentColor.copy(alpha = 0.55f), Color.White.copy(alpha = 0.14f))
        }
    )

    Surface(
        modifier = modifier
            .heightIn(min = if (isShortScreen) 52.dp else 62.dp)
            .clip(RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .testTag("edit_layout_button"),
        color = Color.Transparent,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, borderBrush)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = if (isEditLayoutMode) {
                            listOf(
                                accentColor.copy(alpha = (tabAlpha * 0.55f + 0.14f).coerceAtMost(0.45f)),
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
                                accentColor.copy(alpha = if (isEditLayoutMode) 0.95f else 0.55f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(0f, 1.dp.toPx()),
                        end = Offset(size.width, 1.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                .padding(horizontal = 5.dp, vertical = if (isShortScreen) 6.dp else 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DashboardCustomize,
                    contentDescription = "تعديل الواجهة والأيقونات",
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "الواجهة",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (isEditLayoutMode) accentColor else LocalCockpitTextColors.current.heading,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isShortScreen) {
                    Text(
                        text = "تخصيص",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalCockpitTextColors.current.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
            .heightIn(min = if (isShortScreen) 52.dp else 62.dp)
            .clip(RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .testTag("bottom_dock_${tab.destination.route}"),
        color = Color.Transparent,
        shape = RoundedCornerShape(15.dp),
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
                .padding(horizontal = 5.dp, vertical = if (isShortScreen) 6.dp else 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.titleAr,
                    tint = if (isSelected) tabColor else tabColor.copy(alpha = 0.90f),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = tab.titleAr,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (isSelected) tabColor else LocalCockpitTextColors.current.heading,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isShortScreen) {
                    Text(
                        text = tab.badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalCockpitTextColors.current.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
