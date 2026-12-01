package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tab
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.HudBackgroundStyle
import com.example.data.preferences.ScreenDimensionMode
import com.example.data.preferences.SpeedometerSize
import com.example.data.preferences.SpeedometerStyle
import com.example.data.preferences.TirePressureUnit
import com.example.data.preferences.resolveHudGlassColor
import com.example.ui.CockpitDestination
import com.example.ui.components.CockpitLayoutEditorContent
import com.example.ui.components.LauncherUtils
import com.example.ui.components.ScenicBackgroundCanvas
import com.example.ui.components.ScreenDimensionsControlsBody
import com.example.ui.components.ScreenMetricsInfo
import com.example.ui.theme.CockpitAccentTheme
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ReadyThemePreset
import com.example.ui.theme.ReadyThemePresets
import com.example.ui.theme.TabColorSwatches
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CustomizationScreen(
    settings: CockpitSettings,
    screenMetrics: ScreenMetricsInfo,
    isEditLayoutMode: Boolean,
    onToggleEditLayoutMode: (Boolean) -> Unit,
    onSetDockTabVisible: (String, Boolean) -> Unit,
    onMoveDockTab: (String, Int) -> Unit,
    onSetHomeWidgetVisible: (String, Boolean) -> Unit,
    onSetTopIconVisible: (String, Boolean) -> Unit,
    onResetLayoutToDefault: () -> Unit,
    onNavigate: (CockpitDestination) -> Unit,
    onTripScaleChange: (Float) -> Unit,
    onResetAllTrips: () -> Unit,
    onApplyReadyThemePreset: (ReadyThemePreset) -> Unit,
    onSelectAccentTheme: (CockpitAccentTheme) -> Unit,
    onSetTabColor: (String, Color) -> Unit,
    onSetAllTabsColor: (Color) -> Unit,
    onHudBackgroundStyleChange: (HudBackgroundStyle) -> Unit,
    onAllTransparencyChange: (Float) -> Unit,
    onHudBackgroundAlphaChange: (Float) -> Unit,
    onTabBackgroundAlphaChange: (Float) -> Unit,
    onCompassScaleChange: (Float) -> Unit,
    onUpdateVehicleName: (String) -> Unit,
    onSelectSpeedometerStyle: (SpeedometerStyle) -> Unit,
    onSelectSpeedometerSize: (SpeedometerSize) -> Unit,
    onSpeedometerCustomScaleChange: (Float) -> Unit,
    onSelectScreenMode: (ScreenDimensionMode) -> Unit,
    onToggleAutoUiScale: (Boolean) -> Unit,
    onManualUiScaleChange: (Float) -> Unit,
    onCarSplitRatioChange: (Float) -> Unit,
    onScreenMarginChange: (Int) -> Unit,
    onResetScreenDimensionsAuto: () -> Unit,
    onEyeComfortChange: (Float) -> Unit,
    onPressureUnitChange: (TirePressureUnit) -> Unit,
    onSpeedLimitChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val cardGlassColor = resolveHudGlassColor(
        style = settings.hudBackgroundStyle,
        accent = accent,
        alpha = (settings.hudBackgroundAlpha + 0.44f).coerceIn(0.45f, 0.88f)
    )
    var selectedTabRoute by remember { mutableStateOf(CockpitDestination.APPS.route) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var draftVehicleName by remember(settings.vehicleName) { mutableStateOf(settings.vehicleName) }

    val editableTabs = listOf(
        CockpitDestination.APPS to "التطبيقات",
        CockpitDestination.NAVIGATION to "الخرائط",
        CockpitDestination.MEDIA to "الموسيقى",
        CockpitDestination.MAINTENANCE to "الصيانة",
        CockpitDestination.VEHICLE to "السيارة",
        CockpitDestination.CUSTOMIZE to "الإعدادات"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("customization_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Black Haval H9 Hero Banner with Editable Vehicle Name
        Surface(
            color = CockpitCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.primary.copy(alpha = 0.22f),
                                ObsidianBlack
                            ),
                            radius = 520f
                        )
                    )
            ) {
                AsyncImage(
                    model = R.drawable.img_user_haval_h9,
                    contentDescription = settings.vehicleName,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterEnd,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBlack.copy(alpha = 0.88f),
                                    ObsidianBlack.copy(alpha = 0.20f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                draftVehicleName = settings.vehicleName
                                showEditNameDialog = true
                            }
                            .testTag("settings_edit_vehicle_name"),
                        color = CockpitCardElevated.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = settings.vehicleName.ifBlank { "هافال H9 بلاك إيديشن" },
                                style = MaterialTheme.typography.titleLarge,
                                color = accent.primary
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "تعديل اسم السيارة",
                                tint = accent.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "اختر ثيم 4K الجاهز المتناسق، أو خصص ألوان التبويبات واسم السيارة وحجم عداد السرعة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }

        if (showEditNameDialog) {
            AlertDialog(
                onDismissRequest = { showEditNameDialog = false },
                containerColor = CockpitCard,
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = { Text("تعديل اسم السيارة", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = draftVehicleName,
                            onValueChange = { draftVehicleName = it },
                            singleLine = true,
                            label = { Text("اسم السيارة") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent.primary,
                                unfocusedBorderColor = CockpitOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(onClick = { draftVehicleName = "هافال H9 بلاك إيديشن" }) {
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

        // 0. Android Car Home Launcher Mode & Instant Revert
        val launcherContext = LocalContext.current
        val isDefaultLauncher = LauncherUtils.isDefaultHomeLauncher(launcherContext)
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.52f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_launcher_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, tint = accent.primary)
                    Text("التشغيل كشاشة رئيسية بديلة للسيارة", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(
                    text = if (isDefaultLauncher) {
                        "الحالة الحالية: هذا التطبيق معيّن الآن كالشاشة الرئيسية الافتراضية. يمكنك العودة للشاشة الأصلية في أي وقت."
                    } else {
                        "يمكنك تعيين التطبيق كواجهة رئيسية عند الضغط على زر الهوم في شاشة السيارة، والعودة للشاشة الأصلية بضغطة زر."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isDefaultLauncher) accent.primary else TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { LauncherUtils.openHomeLauncherSettings(launcherContext) }
                            .testTag("set_default_launcher_button"),
                        color = accent.primary,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = "تعيين كشاشة رئيسية", tint = ObsidianBlack, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDefaultLauncher) "تغيير الشاشة الافتراضية" else "تعيين كشاشة رئيسية",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = ObsidianBlack
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { LauncherUtils.returnToStockHomeLauncher(launcherContext) }
                            .testTag("return_stock_launcher_button"),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = "العودة للشاشة الأصلية", tint = accent.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "العودة للشاشة الأصلية",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // 0.2 Screen Dimensions & Automatic All-Screen Adaptation
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("screen_dimensions_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AspectRatio, contentDescription = null, tint = accent.primary)
                    Text("أبعاد الشاشة والتكيف التلقائي", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                ScreenDimensionsControlsBody(
                    settings = settings,
                    metrics = screenMetrics,
                    onSelectMode = onSelectScreenMode,
                    onToggleAutoScale = onToggleAutoUiScale,
                    onManualScaleChange = onManualUiScaleChange,
                    onCarSplitChange = onCarSplitRatioChange,
                    onMarginChange = onScreenMarginChange,
                    onResetAuto = onResetScreenDimensionsAuto
                )
            }
        }

        // 0.5 Easy Tab & Icon Management + Quick Navigation
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_layout_editor_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, tint = accent.primary)
                    Text("تعديل التبويبات والأيقونات والتنقل السهل", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                CockpitLayoutEditorContent(
                    settings = settings,
                    isEditLayoutMode = isEditLayoutMode,
                    onToggleEditLayoutMode = onToggleEditLayoutMode,
                    onSetDockTabVisible = onSetDockTabVisible,
                    onMoveDockTab = onMoveDockTab,
                    onSetHomeWidgetVisible = onSetHomeWidgetVisible,
                    onSetTopIconVisible = onSetTopIconVisible,
                    onNavigate = onNavigate,
                    onResetLayout = onResetLayoutToDefault
                )
            }
        }

        // 1. Unified 4K Ready-Made Themes (all backgrounds live strictly inside Themes)
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent.primary)
                    Text("ثيمات 4K الجاهزة بألوان متناسقة", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReadyThemePresets.presets.forEach { preset ->
                        val active = preset.scene == settings.backgroundScene && preset.accent == settings.accentTheme
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 68.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onApplyReadyThemePreset(preset) }
                                .testTag("preset_${preset.id}"),
                            color = if (active) preset.accent.primarySoft else CockpitCardElevated,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) preset.accent.primary else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 82.dp, height = 52.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    ) {
                                        ScenicBackgroundCanvas(
                                            scene = preset.scene,
                                            subtleScrimAlpha = 0.08f
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = preset.titleAr,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = preset.subtitleAr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    preset.tabColors.take(3).forEach { c ->
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                        )
                                    }
                                    if (active) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Rounded.Check, contentDescription = "مفعل", tint = preset.accent.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Customize Colors of All Tabs
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Tab, contentDescription = null, tint = accent.primary)
                    Text("تعديل ألوان جميع التبويبات", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Text("اختر تبويباً لتعديل لونه أو وحّد لون الجميع:", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    editableTabs.forEach { (dest, label) ->
                        val isEditing = dest.route == selectedTabRoute
                        val currentTabColor = settings.tabColors.colorForRoute(dest.route)
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedTabRoute = dest.route }
                                .testTag("edit_tab_${dest.route}"),
                            color = if (isEditing) currentTabColor.copy(alpha = 0.22f) else CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (isEditing) currentTabColor else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(currentTabColor)
                                )
                                Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                        }
                    }
                }

                Text("لون التبويب المحدد:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TabColorSwatches.swatches.forEach { swatch ->
                        val active = settings.tabColors.colorForRoute(selectedTabRoute) == swatch.color
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSetTabColor(selectedTabRoute, swatch.color) }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(swatch.color),
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = ObsidianBlack)
                                }
                            }
                            Text(swatch.nameAr, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }

                Text("توحيد لون جميع التبويبات معاً:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TabColorSwatches.swatches.forEach { swatch ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSetAllTabsColor(swatch.color) },
                            color = CockpitCardElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, swatch.color.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatch.color)
                                )
                                Text(swatch.nameAr, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // 2.5 Transparency & HUD/Tab Glass Backgrounds
        val combinedAlpha = ((settings.hudBackgroundAlpha + settings.tabBackgroundAlpha) / 2f).coerceIn(0.05f, 0.85f)
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("transparency_and_backgrounds_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = accent.primary)
                    Text("شفافية الكل وخلفيات العداد والأيقونات والتبويبات", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Text(
                    text = "تعديل الشفافية للكل معاً: ${(combinedAlpha * 100).toInt()}% (قيمة أقل = شفافية أعلى للخلفية)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Slider(
                    value = combinedAlpha,
                    onValueChange = onAllTransparencyChange,
                    valueRange = 0.05f..0.85f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_all_transparency_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "شفاف جداً" to 0.14f,
                        "زجاجي متوازن" to 0.28f,
                        "واضح متوسط" to 0.48f
                    ).forEach { (label, presetAlpha) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAllTransparencyChange(presetAlpha) },
                            color = CockpitCardElevated.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f))
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                        }
                    }
                }

                Text(
                    text = "شفافية العداد والأيقونات والشريط العلوي: ${(settings.hudBackgroundAlpha * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Slider(
                    value = settings.hudBackgroundAlpha.coerceIn(0.05f, 0.85f),
                    onValueChange = onHudBackgroundAlphaChange,
                    valueRange = 0.05f..0.85f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_hud_transparency_slider")
                )

                Text(
                    text = "شفافية التبويبات السفلية: ${(settings.tabBackgroundAlpha * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Slider(
                    value = settings.tabBackgroundAlpha.coerceIn(0.05f, 0.88f),
                    onValueChange = onTabBackgroundAlphaChange,
                    valueRange = 0.05f..0.88f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_tab_transparency_slider")
                )

                Text("لون ونمط الخلفية الزجاجية للعداد والأيقونات والتبويبات:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudBackgroundStyle.entries.forEach { bgStyle ->
                        val active = bgStyle == settings.hudBackgroundStyle
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onHudBackgroundStyleChange(bgStyle) }
                                .testTag("settings_hud_bg_${bgStyle.id}"),
                            color = if (active) accent.primarySoft else bgStyle.swatchColor.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (active) accent.primary else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(if (bgStyle == HudBackgroundStyle.THEME_HARMONY) accent.primary else bgStyle.swatchColor)
                                )
                                Text(bgStyle.labelAr, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // 3. General Accent Theme
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = accent.primary)
                    Text("لون الإضاءة العامة للتطبيق", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CockpitAccentTheme.entries.forEach { theme ->
                        val active = theme == settings.accentTheme
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectAccentTheme(theme) }
                                .testTag("theme_option_${theme.id}"),
                            color = if (active) theme.primarySoft else CockpitCardElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (active) theme.primary else CockpitOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(theme.primary)
                                )
                                Text(theme.titleAr, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // 4. Speedometer Style & Size + Compass Size Customization
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = accent.primary)
                    Text("حجم ونمط عداد السرعة", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Text("الحجم المرن: ${(settings.speedometerCustomScale * 100).toInt()}% (أو اسحب باليد من الشاشة الرئيسية)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Slider(
                    value = settings.speedometerCustomScale.coerceIn(0.75f, 1.65f),
                    onValueChange = onSpeedometerCustomScaleChange,
                    valueRange = 0.75f..1.65f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    )
                )

                Text("أحجام جاهزة سريعة:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpeedometerSize.entries.forEach { sizeOpt ->
                        val active = sizeOpt == settings.speedometerSize
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectSpeedometerSize(sizeOpt) }
                                .testTag("speed_size_${sizeOpt.id}"),
                            color = if (active) accent.primary else CockpitCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                Text(
                                    text = sizeOpt.labelAr,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) ObsidianBlack else TextPrimary
                                )
                            }
                        }
                    }
                }

                Text("نمط العداد:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                SpeedometerStyle.entries.forEach { style ->
                    val active = style == settings.speedometerStyle
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSpeedometerStyle(style) }
                            .testTag("speed_style_${style.id}"),
                        color = if (active) accent.primarySoft else CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (active) accent.primary else CockpitOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(style.titleAr, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(style.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            if (active) {
                                Icon(Icons.Rounded.Check, contentDescription = "مختار", tint = accent.primary)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "حجم البوصلة المباشرة: ${(settings.compassCustomScale * 100).toInt()}% (أو بالتكبير بالإصبعين)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
                Slider(
                    value = settings.compassCustomScale.coerceIn(0.78f, 1.45f),
                    onValueChange = onCompassScaleChange,
                    valueRange = 0.78f..1.45f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_compass_scale_slider")
                )

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Route, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "حجم عداد الرحلات: ${(settings.tripCustomScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onResetAllTrips),
                        color = accent.primarySoft,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = accent.primary, modifier = Modifier.size(16.dp))
                            Text("تصفير الرحلات", style = MaterialTheme.typography.labelSmall, color = accent.primary)
                        }
                    }
                }
                Slider(
                    value = settings.tripCustomScale.coerceIn(0.75f, 1.55f),
                    onValueChange = onTripScaleChange,
                    valueRange = 0.75f..1.55f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    ),
                    modifier = Modifier.testTag("settings_trip_scale_slider")
                )
            }
        }

        // 5. Eye Comfort & Speed Limit & Units
        Surface(
            color = cardGlassColor,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CockpitOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Brightness4, contentDescription = null, tint = accent.primary)
                    Text("فلتر راحة العين وإعدادات التنبيه", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Text(
                    text = "تعتيم ليلي دافئ (تقليل الضوء الأزرق): ${(settings.eyeComfortLevel * 200).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Slider(
                    value = settings.eyeComfortLevel,
                    onValueChange = onEyeComfortChange,
                    valueRange = 0f..0.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    )
                )

                Text(
                    text = "تنبيه تجاوز السرعة القصوى للشارع: ${settings.speedLimitKmh} كم/س",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Slider(
                    value = settings.speedLimitKmh.toFloat(),
                    onValueChange = { onSpeedLimitChange(it.toInt()) },
                    valueRange = 40f..180f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = CockpitOutline
                    )
                )

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("وحدة قياس ضغط الإطارات", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TirePressureUnit.entries.forEach { unit ->
                            val selected = unit == settings.tirePressureUnit
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPressureUnitChange(unit) },
                                color = if (selected) accent.primary else CockpitCardElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) accent.primary else CockpitOutline)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unit.label,
                                        color = if (selected) ObsidianBlack else TextPrimary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
