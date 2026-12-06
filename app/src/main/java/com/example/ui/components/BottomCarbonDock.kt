package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.resolveHudGlassColor
import com.example.ui.CockpitDestination
import com.example.ui.CockpitUiState
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCritical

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
    onToggleEditLayoutMode: (Boolean) -> Unit = {},
    onMoveDockTab: (String, Int) -> Unit = { _, _ -> },
    onSwapDockTabs: (String, String) -> Unit = { _, _ -> },
    onSetDockTabVisible: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    isShortScreen: Boolean = false,
    isEditLayoutMode: Boolean = false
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
    var selectedSwapRoute by remember(isEditLayoutMode) { mutableStateOf<String?>(null) }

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
        ),
        CockpitDestination.PHONE.route to BottomDockTab(
            destination = CockpitDestination.PHONE,
            titleAr = "الاتصال",
            icon = Icons.Rounded.Call,
            badgeText = if (state.connectivity.isBluetoothConnected) "جوال متصل" else "ربط الجوال",
            tabColor = tabColors.phone
        )
    )
    val tabs = state.settings.visibleDockTabs.mapNotNull { allTabsByRoute[it] }

    fun handleTabTap(tab: BottomDockTab) {
        if (isEditLayoutMode) {
            val currentSwap = selectedSwapRoute
            if (currentSwap == null) {
                selectedSwapRoute = tab.destination.route
            } else if (currentSwap == tab.destination.route) {
                selectedSwapRoute = null
            } else {
                onSwapDockTabs(currentSwap, tab.destination.route)
                selectedSwapRoute = null
            }
            return
        }
        if (tab.destination == CockpitDestination.NAVIGATION) {
            launchGoogleMapsOrFallback()
        } else if (currentDestination == tab.destination) {
            onSelect(CockpitDestination.COCKPIT)
        } else {
            onSelect(tab.destination)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = if (isShortScreen) 2.dp else 4.dp)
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
            } else if (fitAllTabs) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        DockTabItem(
                            tab = tab,
                            isSelected = currentDestination == tab.destination,
                            isShortScreen = isShortScreen,
                            glassBaseColor = glassBase,
                            tabAlpha = tabAlpha,
                            isEditLayoutMode = isEditLayoutMode,
                            isSwapSource = isEditLayoutMode && selectedSwapRoute == tab.destination.route,
                            canMoveEarlier = idx > 0,
                            canMoveLater = idx < tabs.lastIndex,
                            onClick = { handleTabTap(tab) },
                            onLongClick = { onToggleEditLayoutMode(!isEditLayoutMode) },
                            onMoveEarlier = { onMoveDockTab(tab.destination.route, -1) },
                            onMoveLater = { onMoveDockTab(tab.destination.route, 1) },
                            onHideTab = { onSetDockTabVisible(tab.destination.route, false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        DockTabItem(
                            tab = tab,
                            isSelected = currentDestination == tab.destination,
                            isShortScreen = isShortScreen,
                            glassBaseColor = glassBase,
                            tabAlpha = tabAlpha,
                            isEditLayoutMode = isEditLayoutMode,
                            isSwapSource = isEditLayoutMode && selectedSwapRoute == tab.destination.route,
                            canMoveEarlier = idx > 0,
                            canMoveLater = idx < tabs.lastIndex,
                            onClick = { handleTabTap(tab) },
                            onLongClick = { onToggleEditLayoutMode(!isEditLayoutMode) },
                            onMoveEarlier = { onMoveDockTab(tab.destination.route, -1) },
                            onMoveLater = { onMoveDockTab(tab.destination.route, 1) },
                            onHideTab = { onSetDockTabVisible(tab.destination.route, false) },
                            modifier = Modifier.width(if (isEditLayoutMode) 104.dp else 88.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockTabItem(
    tab: BottomDockTab,
    isSelected: Boolean,
    isShortScreen: Boolean,
    glassBaseColor: Color,
    tabAlpha: Float,
    isEditLayoutMode: Boolean,
    isSwapSource: Boolean,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onHideTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabColor = tab.tabColor
    val swapHighlightColor = Color(0xFFFBBF24)
    val accent = LocalCockpitAccent.current
    var dragAccumulatedPx by remember(tab.destination.route, isEditLayoutMode) { mutableFloatStateOf(0f) }

    val borderBrush = Brush.verticalGradient(
        colors = when {
            isSwapSource -> listOf(swapHighlightColor, swapHighlightColor.copy(alpha = 0.65f))
            isEditLayoutMode -> listOf(accent.primary.copy(alpha = 0.85f), tabColor.copy(alpha = 0.35f))
            isSelected -> listOf(tabColor.copy(alpha = 0.92f), tabColor.copy(alpha = 0.28f))
            else -> listOf(tabColor.copy(alpha = 0.48f), Color.White.copy(alpha = 0.12f))
        }
    )

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isShortScreen) 52.dp else 62.dp)
                .graphicsLayer {
                    translationX = if (isEditLayoutMode) (dragAccumulatedPx * 0.22f).coerceIn(-16f, 16f) else 0f
                }
                .clip(RoundedCornerShape(15.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .then(
                    if (isEditLayoutMode) {
                        Modifier.pointerInput(tab.destination.route) {
                            detectHorizontalDragGestures(
                                onDragEnd = { dragAccumulatedPx = 0f },
                                onDragCancel = { dragAccumulatedPx = 0f },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccumulatedPx += dragAmount
                                    // RTL layout: index 0 is on visual right; drag left (negative) = move later (+1), drag right (positive) = move earlier (-1)
                                    val stepThreshold = 46f
                                    if (dragAccumulatedPx <= -stepThreshold) {
                                        onMoveLater()
                                        dragAccumulatedPx = 0f
                                    } else if (dragAccumulatedPx >= stepThreshold) {
                                        onMoveEarlier()
                                        dragAccumulatedPx = 0f
                                    }
                                }
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .testTag("bottom_dock_${tab.destination.route}"),
            color = Color.Transparent,
            shape = RoundedCornerShape(15.dp),
            border = BorderStroke(if (isSwapSource) 2.dp else 1.dp, borderBrush)
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = when {
                                isSwapSource -> listOf(
                                    swapHighlightColor.copy(alpha = 0.28f),
                                    glassBaseColor.copy(alpha = (tabAlpha + 0.18f).coerceAtMost(0.88f))
                                )
                                isSelected -> listOf(
                                    tabColor.copy(alpha = (tabAlpha * 0.55f + 0.12f).coerceAtMost(0.45f)),
                                    glassBaseColor.copy(alpha = (tabAlpha + 0.14f).coerceAtMost(0.88f))
                                )
                                else -> listOf(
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
                                    (if (isSwapSource) swapHighlightColor else tabColor).copy(alpha = if (isSelected || isSwapSource) 0.95f else 0.50f),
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
                        tint = if (isSelected || isSwapSource) tabColor else tabColor.copy(alpha = 0.90f),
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
                    if (isEditLayoutMode) {
                        Text(
                            text = if (isSwapSource) "اختر بديل" else "اسحب/بدّل",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isSwapSource) swapHighlightColor else accent.primary,
                            maxLines = 1
                        )
                    } else if (!isShortScreen) {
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

        if (isEditLayoutMode) {
            if (canMoveEarlier) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(2.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMoveEarlier),
                    color = accent.primary,
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "تقديم التبويب",
                            tint = ObsidianBlack,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            if (canMoveLater) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(2.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMoveLater),
                    color = accent.primary,
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "تأخير التبويب",
                            tint = ObsidianBlack,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onHideTab),
                color = StatusCritical,
                shape = CircleShape
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "إخفاء التبويب",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}
