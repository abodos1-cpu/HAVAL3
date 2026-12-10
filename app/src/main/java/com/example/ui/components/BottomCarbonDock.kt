package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.res.painterResource
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.TabColorConfig
import com.example.data.preferences.resolveHudGlassColor
import com.example.ui.CockpitDestination
import com.example.ui.theme.CockpitUiStylePreset
import com.example.ui.theme.DockBarMode
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.LocalCockpitUiStyle
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.ThemeDecoratedIcon
import com.example.ui.theme.themeSurfaceDecorator

@Immutable
data class BottomDockRenderState(
    val tabColors: TabColorConfig,
    val bottomBarUnifiedColorArgb: Long?,
    val hudBackgroundStyle: HudBackgroundStyle,
    val tabBackgroundAlpha: Float,
    val bottomBarIconsScale: Float,
    val visibleDockTabs: List<String>,
    val deviceAppsCount: Int,
    val currentTrackTitle: String,
    val oilRemainingPercent: Int,
    val engineTempC: Int,
    val frontLeftTirePsi: Int,
    val isBluetoothConnected: Boolean
)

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
    dockState: BottomDockRenderState,
    onSelect: (CockpitDestination) -> Unit,
    onLaunchExternalNavigation: (() -> Unit)? = null,
    onOpenLayoutEditor: () -> Unit = {},
    onMoveDockTab: (String, Int) -> Unit = { _, _ -> },
    onSwapDockTabs: (String, String) -> Unit = { _, _ -> },
    onSetDockTabVisible: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    isShortScreen: Boolean = false,
    isEditLayoutMode: Boolean = false,
    availableWidthDp: Dp = 900.dp
) {
    val context = LocalContext.current
    val accent = LocalCockpitAccent.current
    val uiStyle = LocalCockpitUiStyle.current
    val iconSet = uiStyle.iconSet
    val tabColors = dockState.tabColors
    val unifiedBottomColor = dockState.bottomBarUnifiedColorArgb?.let { Color(it.toInt()) }
    val hasCustomBottomColor = unifiedBottomColor != null
    val tabAlpha = dockState.tabBackgroundAlpha.coerceIn(0.05f, 0.88f)
    val glassBase = resolveHudGlassColor(
        style = dockState.hudBackgroundStyle,
        accent = accent,
        alpha = tabAlpha
    )
    val oilRemaining = dockState.oilRemainingPercent
    val bottomScale = dockState.bottomBarIconsScale.coerceIn(0.75f, 1.45f)
    var selectedSwapRoute by remember(isEditLayoutMode) { mutableStateOf<String?>(null) }

    fun launchGoogleMapsOrFallback() {
        val mapsIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")).apply {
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

    val tabs = remember(dockState, iconSet, unifiedBottomColor) {
        val allTabsByRoute = mapOf(
            CockpitDestination.APPS.route to BottomDockTab(
                destination = CockpitDestination.APPS,
                titleAr = "التطبيقات",
                icon = iconSet.apps,
                badgeText = "${dockState.deviceAppsCount} تطبيق",
                tabColor = unifiedBottomColor ?: tabColors.apps
            ),
            CockpitDestination.NAVIGATION.route to BottomDockTab(
                destination = CockpitDestination.NAVIGATION,
                titleAr = "الخرائط",
                icon = iconSet.navigation,
                badgeText = "قوقل ماب",
                tabColor = unifiedBottomColor ?: tabColors.navigation
            ),
            CockpitDestination.MEDIA.route to BottomDockTab(
                destination = CockpitDestination.MEDIA,
                titleAr = "القرآن",
                icon = iconSet.media,
                badgeText = dockState.currentTrackTitle,
                tabColor = unifiedBottomColor ?: tabColors.media
            ),
            CockpitDestination.MAINTENANCE.route to BottomDockTab(
                destination = CockpitDestination.MAINTENANCE,
                titleAr = "الصيانة",
                icon = iconSet.maintenance,
                badgeText = "الزيت $oilRemaining%",
                tabColor = unifiedBottomColor ?: tabColors.maintenance
            ),
            CockpitDestination.VEHICLE.route to BottomDockTab(
                destination = CockpitDestination.VEHICLE,
                titleAr = "السيارة",
                icon = iconSet.vehicle,
                badgeText = "${dockState.engineTempC}°C • ${dockState.frontLeftTirePsi} PSI",
                tabColor = unifiedBottomColor ?: tabColors.vehicle
            ),
            CockpitDestination.CUSTOMIZE.route to BottomDockTab(
                destination = CockpitDestination.CUSTOMIZE,
                titleAr = "الإعدادات",
                icon = iconSet.customize,
                badgeText = "الثيمات والشفافية",
                tabColor = unifiedBottomColor ?: tabColors.customize
            ),
            CockpitDestination.PHONE.route to BottomDockTab(
                destination = CockpitDestination.PHONE,
                titleAr = "الاتصال",
                icon = iconSet.phone,
                badgeText = if (dockState.isBluetoothConnected) "جوال متصل" else "ربط الجوال",
                tabColor = unifiedBottomColor ?: tabColors.phone
            )
        )
        dockState.visibleDockTabs.mapNotNull { allTabsByRoute[it] }
    }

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
            if (onLaunchExternalNavigation != null) {
                onLaunchExternalNavigation()
            } else {
                launchGoogleMapsOrFallback()
            }
        } else if (currentDestination == tab.destination) {
            onSelect(CockpitDestination.COCKPIT)
        } else {
            onSelect(tab.destination)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = if (isShortScreen) 2.dp else 4.dp)
        ) {
            val fitAllTabs = availableWidthDp >= 560.dp || tabs.size <= 3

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
            } else if (uiStyle.isConnectedAndroidBar) {
                ConnectedAndroidBottomBar(
                    tabs = tabs,
                    uiStyle = uiStyle,
                    currentDestination = currentDestination,
                    isShortScreen = isShortScreen,
                    bottomScale = bottomScale,
                    fitAllTabs = fitAllTabs,
                    glassBaseColor = glassBase,
                    tabAlpha = tabAlpha,
                    unifiedBottomColor = unifiedBottomColor,
                    hasCustomBottomColor = hasCustomBottomColor,
                    isEditLayoutMode = isEditLayoutMode,
                    selectedSwapRoute = selectedSwapRoute,
                    onClickTab = ::handleTabTap,
                    onMoveDockTab = onMoveDockTab,
                    onSetDockTabVisible = onSetDockTabVisible
                )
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
                            bottomScale = bottomScale,
                            glassBaseColor = glassBase,
                            tabAlpha = tabAlpha,
                            isEditLayoutMode = isEditLayoutMode,
                            isSwapSource = isEditLayoutMode && selectedSwapRoute == tab.destination.route,
                            canMoveEarlier = idx > 0,
                            canMoveLater = idx < tabs.lastIndex,
                            onClick = { handleTabTap(tab) },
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
                            bottomScale = bottomScale,
                            glassBaseColor = glassBase,
                            tabAlpha = tabAlpha,
                            isEditLayoutMode = isEditLayoutMode,
                            isSwapSource = isEditLayoutMode && selectedSwapRoute == tab.destination.route,
                            canMoveEarlier = idx > 0,
                            canMoveLater = idx < tabs.lastIndex,
                            onClick = { handleTabTap(tab) },
                            onMoveEarlier = { onMoveDockTab(tab.destination.route, -1) },
                            onMoveLater = { onMoveDockTab(tab.destination.route, 1) },
                            onHideTab = { onSetDockTabVisible(tab.destination.route, false) },
                            modifier = Modifier.width(
                                ((if (isEditLayoutMode) 108f else 94f) * bottomScale.coerceIn(0.88f, 1.28f)).dp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedAndroidBottomBar(
    tabs: List<BottomDockTab>,
    uiStyle: CockpitUiStylePreset,
    currentDestination: CockpitDestination,
    isShortScreen: Boolean,
    bottomScale: Float,
    fitAllTabs: Boolean,
    glassBaseColor: Color,
    tabAlpha: Float,
    unifiedBottomColor: Color? = null,
    hasCustomBottomColor: Boolean = false,
    isEditLayoutMode: Boolean,
    selectedSwapRoute: String?,
    onClickTab: (BottomDockTab) -> Unit,
    onMoveDockTab: (String, Int) -> Unit,
    onSetDockTabVisible: (String, Boolean) -> Unit
) {
    val accent = LocalCockpitAccent.current
    val barHighlightColor = unifiedBottomColor ?: accent.primary
    val barShape = if (uiStyle.dockBarMode == DockBarMode.CONNECTED_ANDROID_LINE) {
        RoundedCornerShape(26.dp)
    } else {
        RoundedCornerShape(18.dp)
    }
    val barAlpha = (tabAlpha + 0.16f).coerceIn(0.24f, 0.88f)
    val scale = bottomScale.coerceIn(0.75f, 1.45f)
    val barHeightMin = ((if (isShortScreen) 58f else 68f) * scale).dp.coerceAtLeast(48.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = barHeightMin)
            .clip(barShape),
        color = Color.Transparent,
        shape = barShape,
        border = BorderStroke(
            width = if (hasCustomBottomColor) 1.4.dp else 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    barHighlightColor.copy(alpha = 0.65f),
                    barHighlightColor.copy(alpha = if (hasCustomBottomColor) 0.45f else 0.20f),
                    barHighlightColor.copy(alpha = 0.65f)
                )
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            glassBaseColor.copy(alpha = barAlpha),
                            glassBaseColor.copy(alpha = (barAlpha * 0.85f).coerceAtLeast(0.16f))
                        )
                    )
                )
        ) {
            val rowModifier = if (fitAllTabs) {
                Modifier.fillMaxWidth()
            } else {
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            }
            Row(
                modifier = rowModifier.padding(horizontal = 4.dp, vertical = if (isShortScreen) 3.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val slotModifier = if (fitAllTabs) {
                        Modifier.weight(1f)
                    } else {
                        Modifier.width(((if (isEditLayoutMode) 104f else 90f) * scale.coerceIn(0.88f, 1.28f)).dp)
                    }
                    ConnectedAndroidTabSlot(
                        tab = tab,
                        uiStyle = uiStyle,
                        isSelected = currentDestination == tab.destination,
                        isShortScreen = isShortScreen,
                        bottomScale = scale,
                        hasCustomBottomColor = hasCustomBottomColor,
                        isEditLayoutMode = isEditLayoutMode,
                        isSwapSource = isEditLayoutMode && selectedSwapRoute == tab.destination.route,
                        canMoveEarlier = idx > 0,
                        canMoveLater = idx < tabs.lastIndex,
                        onClick = { onClickTab(tab) },
                        onMoveEarlier = { onMoveDockTab(tab.destination.route, -1) },
                        onMoveLater = { onMoveDockTab(tab.destination.route, 1) },
                        onHideTab = { onSetDockTabVisible(tab.destination.route, false) },
                        modifier = slotModifier
                    )
                    if (idx < tabs.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(((if (isShortScreen) 32f else 40f) * scale).dp)
                                .background(
                                    if (hasCustomBottomColor) barHighlightColor.copy(alpha = 0.34f)
                                    else Color.White.copy(alpha = 0.16f)
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedAndroidTabSlot(
    tab: BottomDockTab,
    uiStyle: CockpitUiStylePreset,
    isSelected: Boolean,
    isShortScreen: Boolean,
    bottomScale: Float,
    hasCustomBottomColor: Boolean = false,
    isEditLayoutMode: Boolean,
    isSwapSource: Boolean,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onClick: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onHideTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val swapHighlightColor = Color(0xFFFBBF24)
    val slotShape = RoundedCornerShape(14.dp)
    var dragAccumulatedPx by remember(tab.destination.route, isEditLayoutMode) { mutableFloatStateOf(0f) }

    val activeTint = tab.tabColor
    val drawableRes = uiStyle.androidDockTileDrawableOrNull(tab.destination.route)
    val scale = bottomScale.coerceIn(0.75f, 1.45f)
    val textScale = scale.coerceIn(0.84f, 1.28f)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 60),
        label = "android_tab_press"
    )

    Box(
        modifier = modifier
            .heightIn(min = ((if (isShortScreen) 54f else 64f) * scale).dp.coerceAtLeast(48.dp))
            .graphicsLayer {
                translationX = if (isEditLayoutMode) (dragAccumulatedPx * 0.22f).coerceIn(-16f, 16f) else 0f
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(slotShape)
            .background(
                when {
                    isSwapSource -> swapHighlightColor.copy(alpha = 0.24f)
                    isEditLayoutMode -> accent.primary.copy(alpha = 0.08f)
                    isSelected -> activeTint.copy(alpha = 0.16f)
                    hasCustomBottomColor -> activeTint.copy(alpha = 0.07f)
                    else -> Color.Transparent
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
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
            .drawBehind {
                if ((isSelected || hasCustomBottomColor) && !isEditLayoutMode) {
                    val lineW = size.width * if (isSelected) 0.44f else 0.26f
                    val startX = (size.width - lineW) / 2f
                    val y = size.height - 2.dp.toPx()
                    drawLine(
                        color = if (isSelected) activeTint else activeTint.copy(alpha = 0.58f),
                        start = Offset(startX, y),
                        end = Offset(startX + lineW, y),
                        strokeWidth = (if (isSelected) 2.4f else 1.5f).dp.toPx()
                    )
                }
            }
            .testTag("bottom_dock_${tab.destination.route}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = if (isShortScreen) 4.dp else 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isShortScreen) 2.dp else 3.dp)
        ) {
            if (drawableRes != null) {
                Box(
                    modifier = Modifier
                        .size(((if (isShortScreen) 34f else 40f) * scale).dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (hasCustomBottomColor || isSelected) {
                                Modifier.background(activeTint.copy(alpha = if (isSelected) 0.24f else 0.14f))
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = drawableRes),
                        contentDescription = tab.titleAr,
                        modifier = Modifier.size(((if (isShortScreen) 30f else 36f) * scale).dp)
                    )
                }
            } else {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.titleAr,
                    tint = if (isSelected || isSwapSource || hasCustomBottomColor) activeTint else Color.White.copy(alpha = 0.94f),
                    modifier = Modifier.size(((if (isShortScreen) 26f else 31f) * scale).dp)
                )
            }
            Text(
                text = if (isEditLayoutMode) (if (isSwapSource) "اختر بديل" else "اسحب/بدّل") else tab.titleAr,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = ((if (isShortScreen) 11f else 12.2f) * textScale).sp
                ),
                color = when {
                    isSwapSource -> swapHighlightColor
                    isEditLayoutMode -> accent.primary
                    isSelected || hasCustomBottomColor -> activeTint
                    else -> textColors.heading
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isEditLayoutMode) {
            if (canMoveEarlier) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(2.dp)
                        .size(22.dp)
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
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            if (canMoveLater) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(2.dp)
                        .size(22.dp)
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
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(20.dp)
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
                        modifier = Modifier.size(12.dp)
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
    bottomScale: Float,
    glassBaseColor: Color,
    tabAlpha: Float,
    isEditLayoutMode: Boolean,
    isSwapSource: Boolean,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onClick: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onHideTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabColor = tab.tabColor
    val swapHighlightColor = Color(0xFFFBBF24)
    val accent = LocalCockpitAccent.current
    val uiStyle = LocalCockpitUiStyle.current
    val tabShape = uiStyle.cardShape(compact = false)
    val scale = bottomScale.coerceIn(0.75f, 1.45f)
    val textScale = scale.coerceIn(0.84f, 1.25f)
    var dragAccumulatedPx by remember(tab.destination.route, isEditLayoutMode) { mutableFloatStateOf(0f) }

    val borderBrush = remember(isSwapSource, isEditLayoutMode, isSelected, tabColor, accent.primary) {
        Brush.verticalGradient(
            colors = when {
                isSwapSource -> listOf(swapHighlightColor, swapHighlightColor.copy(alpha = 0.65f))
                isEditLayoutMode -> listOf(accent.primary.copy(alpha = 0.85f), tabColor.copy(alpha = 0.35f))
                isSelected -> listOf(tabColor.copy(alpha = 0.92f), tabColor.copy(alpha = 0.28f))
                else -> listOf(tabColor.copy(alpha = 0.48f), Color.White.copy(alpha = 0.12f))
            }
        )
    }
    val bgBrush = remember(isSwapSource, isSelected, tabColor, glassBaseColor, tabAlpha) {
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
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 60),
        label = "dock_tab_press"
    )

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ((if (isShortScreen) 58f else 68f) * scale).dp.coerceAtLeast(48.dp))
                .graphicsLayer {
                    translationX = if (isEditLayoutMode) (dragAccumulatedPx * 0.22f).coerceIn(-16f, 16f) else 0f
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(tabShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick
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
            shape = tabShape,
            border = BorderStroke(if (isSwapSource) 2.dp else uiStyle.borderWidthDp.dp, borderBrush)
        ) {
            Box(
                modifier = Modifier
                    .background(bgBrush)
                    .themeSurfaceDecorator(
                        mode = uiStyle.surfaceDecoratorMode,
                        highlightColor = if (isSwapSource) swapHighlightColor else tabColor,
                        isActive = isSelected || isSwapSource
                    )
                    .padding(horizontal = 5.dp, vertical = if (isShortScreen) 5.dp else 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    ThemeDecoratedIcon(
                        imageVector = tab.icon,
                        contentDescription = tab.titleAr,
                        tint = if (isSelected || isSwapSource) tabColor else tabColor.copy(alpha = 0.92f),
                        badgeMode = uiStyle.iconBadgeMode,
                        iconSize = ((if (isShortScreen) 22f else 25f) * scale).dp,
                        containerSize = ((if (isShortScreen) 30f else 34f) * scale).dp
                    )
                    Text(
                        text = tab.titleAr,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = ((if (isShortScreen) 12.5f else 13.5f) * textScale).sp
                        ),
                        color = if (isSelected) tabColor else LocalCockpitTextColors.current.heading,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isEditLayoutMode) {
                        Text(
                            text = if (isSwapSource) "اختر بديل" else "اسحب/بدّل",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = (9.5f * scale.coerceIn(0.85f, 1.18f)).sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isSwapSource) swapHighlightColor else accent.primary,
                            maxLines = 1
                        )
                    } else if (!isShortScreen) {
                        Text(
                            text = tab.badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = (10.5f * scale.coerceIn(0.84f, 1.20f)).sp
                            ),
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
