package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.advisor.VehicleDocumentType
import com.example.data.backup.BackupRestoreUiState
import com.example.data.preferences.CockpitSettings
import com.example.ui.theme.CockpitBackgroundScene
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import kotlin.math.roundToInt

/**
 * Feature 3: Auto Day/Night Mode synced with Sunrise & Maghrib astronomical calculation,
 * including automatic window screen brightness (day/night) without WRITE_SETTINGS permission.
 */
@Composable
fun AutoDayNightSettingsCard(
    settings: CockpitSettings,
    isNightTimeNow: Boolean,
    sunriseTextAr: String,
    maghribTextAr: String,
    nextTransitionLabelAr: String = "",
    cardGlassColor: Color,
    onToggleEnabled: (Boolean) -> Unit,
    onDayBrightnessChange: (Float) -> Unit = {},
    onNightBrightnessChange: (Float) -> Unit = {},
    onNightEyeComfortChange: (Float) -> Unit,
    onToggleSwitchBackground: (Boolean) -> Unit,
    onSelectDayScene: (CockpitBackgroundScene) -> Unit,
    onSelectNightScene: (CockpitBackgroundScene) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("auto_day_night_settings_card"),
        shape = RoundedCornerShape(24.dp),
        color = cardGlassColor,
        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Brightness6,
                        contentDescription = "الوضع الليلي التلقائي",
                        tint = accent.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "الوضع الليلي والنهاري التلقائي حسب الشمس",
                            style = MaterialTheme.typography.titleMedium,
                            color = textColors.heading,
                            fontWeight = FontWeight.Bold
                        )
                        val solarSummary = if (sunriseTextAr.isNotBlank() && maghribTextAr.isNotBlank()) {
                            "الشروق $sunriseTextAr • المغرب $maghribTextAr • الآن: ${if (isNightTimeNow) "ليلي" else "نهاري"}"
                        } else {
                            "يحول الشاشة والسطوع تلقائياً عند غروب الشمس ويعيدها عند الشروق"
                        }
                        Text(
                            text = solarSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.secondary
                        )
                    }
                }
                Switch(
                    checked = settings.autoDayNightEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("auto_day_night_switch"),
                    colors = SwitchDefaults.colors(checkedThumbColor = accent.primary)
                )
            }

            if (nextTransitionLabelAr.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("solar_next_transition_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "وقت التحويل القادم",
                            tint = accent.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = nextTransitionLabelAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.heading,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (settings.autoDayNightEnabled) {
                // Day Screen Brightness Slider (window.attributes.screenBrightness: 25%..100%)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BrightnessHigh,
                                contentDescription = "سطوع النهار",
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "سطوع الشاشة نهاراً (الشروق حتى المغرب)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColors.heading
                            )
                        }
                        Text(
                            text = "${(settings.solarDayBrightness * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = settings.solarDayBrightness.coerceIn(0.25f, 1.0f),
                        onValueChange = onDayBrightnessChange,
                        valueRange = 0.25f..1.0f,
                        modifier = Modifier.testTag("solar_day_brightness_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = accent.primary,
                            activeTrackColor = accent.primary
                        )
                    )
                }

                // Night Screen Brightness Slider (window.attributes.screenBrightness: 15%..85%)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BrightnessLow,
                                contentDescription = "سطوع الليل",
                                tint = Color(0xFF93C5FD),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "سطوع الشاشة ليلاً (المغرب حتى الشروق)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColors.heading
                            )
                        }
                        Text(
                            text = "${(settings.solarNightBrightness * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = settings.solarNightBrightness.coerceIn(0.15f, 0.85f),
                        onValueChange = onNightBrightnessChange,
                        valueRange = 0.15f..0.85f,
                        modifier = Modifier.testTag("solar_night_brightness_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = accent.primary,
                            activeTrackColor = accent.primary
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "درجة دفء وراحة العين ليلاً (بعد المغرب)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColors.heading
                        )
                        Text(
                            text = "${(settings.autoNightEyeComfortLevel * 200f).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = settings.autoNightEyeComfortLevel,
                        onValueChange = onNightEyeComfortChange,
                        valueRange = 0.10f..0.50f,
                        modifier = Modifier.testTag("auto_night_eye_comfort_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = accent.primary,
                            activeTrackColor = accent.primary
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تبديل صورة الخلفية تلقائياً بين النهار والليل",
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColors.heading,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "اختر خلفية للنهار وخلفية مريحة هادئة لليل",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColors.secondary
                        )
                    }
                    Switch(
                        checked = settings.autoDayNightSwitchBackground,
                        onCheckedChange = onToggleSwitchBackground,
                        modifier = Modifier.testTag("auto_day_night_bg_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = accent.primary)
                    )
                }

                if (settings.autoDayNightSwitchBackground) {
                    val quickScenes = CockpitBackgroundScene.entries.take(10)
                    Text(
                        text = "خلفية النهار (${settings.autoDayBackgroundScene.titleAr}):",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent.primary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickScenes.forEach { scene ->
                            val selected = settings.autoDayBackgroundScene == scene
                            OutlinedButton(
                                onClick = { onSelectDayScene(scene) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent.primary else Color(0xFF334155)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = scene.titleAr,
                                    color = if (selected) accent.primary else Color(0xFFCBD5E1),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    Text(
                        text = "خلفية الليل (${settings.autoNightBackgroundScene.titleAr}):",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent.primary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickScenes.forEach { scene ->
                            val selected = settings.autoNightBackgroundScene == scene
                            OutlinedButton(
                                onClick = { onSelectNightScene(scene) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent.primary else Color(0xFF334155)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = scene.titleAr,
                                    color = if (selected) accent.primary else Color(0xFFCBD5E1),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Feature 5: Highway Travel Rest Reminder + Official Vehicle Documents card inside Settings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TravelRestAndDocumentsSettingsCard(
    settings: CockpitSettings,
    cardGlassColor: Color,
    onToggleTravelRest: (Boolean) -> Unit,
    onSelectTravelRestInterval: (Int) -> Unit,
    onSaveVehicleDocument: (VehicleDocumentType, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("travel_rest_settings_card"),
            shape = RoundedCornerShape(24.dp),
            color = cardGlassColor,
            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.42f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Coffee,
                            contentDescription = "تذكير الاستراحة على السفر",
                            tint = accent.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "تذكير الاستراحة والقهوة في السفر الطويل",
                                style = MaterialTheme.typography.titleMedium,
                                color = textColors.heading,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ينبهك بلطف بعد قيادة متواصلة، ويعيد التصفير تلقائياً بعد التوقف 10 دقائق",
                                style = MaterialTheme.typography.bodySmall,
                                color = textColors.secondary
                            )
                        }
                    }
                    Switch(
                        checked = settings.travelRestReminderEnabled,
                        onCheckedChange = onToggleTravelRest,
                        modifier = Modifier.testTag("travel_rest_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = accent.primary)
                    )
                }

                if (settings.travelRestReminderEnabled) {
                    Text(
                        text = "مدة القيادة المتواصلة قبل التنبيه (${settings.travelRestIntervalMinutes} دقيقة):",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(60 to "ساعة", 90 to "ساعة ونصف", 120 to "ساعتان", 150 to "ساعتان ونصف", 180 to "3 ساعات").forEach { (mins, label) ->
                            val selected = settings.travelRestIntervalMinutes == mins
                            OutlinedButton(
                                onClick = { onSelectTravelRestInterval(mins) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) accent.primary else Color(0xFF334155)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) accent.primary else Color(0xFFCBD5E1),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        VehicleDocumentsCard(
            istimaraExpiryIso = settings.istimaraExpiryIso,
            insuranceExpiryIso = settings.insuranceExpiryIso,
            fahasExpiryIso = settings.fahasExpiryIso,
            onSaveDocumentDate = onSaveVehicleDocument
        )
    }
}

/**
 * Feature 6: Fast JSON Backup & Restore (SAF Zero-Permission) card in Settings -> System & Updates.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupRestoreSettingsCard(
    backupState: BackupRestoreUiState,
    cardGlassColor: Color,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val isWorking = backupState is BackupRestoreUiState.Working

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_restore_settings_card"),
        shape = RoundedCornerShape(24.dp),
        color = cardGlassColor,
        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Backup,
                    contentDescription = "النسخ الاحتياطي والاستعادة",
                    tint = accent.primary,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = "النسخ الاحتياطي والاستعادة السريعة (JSON)",
                        style = MaterialTheme.typography.titleMedium,
                        color = textColors.heading,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "احفظ جميع إعدادات الشاشة والثيم والوثائق وسجلات الصيانة في ملف واحد واستعدها على أي شاشة أخرى بضغطة زر",
                        style = MaterialTheme.typography.bodySmall,
                        color = textColors.secondary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onExportBackup,
                    enabled = !isWorking,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("export_backup_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = Color(0xFF0A0F18)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isWorking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF0A0F18)
                        )
                    } else {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("حفظ نسخة احتياطية (تصدير)", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onImportBackup,
                    enabled = !isWorking,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("import_backup_button"),
                    border = BorderStroke(1.2.dp, accent.primary.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("استعادة من ملف نسخة احتياطية", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }

            when (backupState) {
                BackupRestoreUiState.Idle -> Unit
                BackupRestoreUiState.Working -> {
                    Text(
                        text = "جاري معالجة ملف النسخة الاحتياطية...",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCaution
                    )
                }
                is BackupRestoreUiState.Success -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusOptimal, modifier = Modifier.size(18.dp))
                        Text(backupState.messageAr, style = MaterialTheme.typography.bodySmall, color = StatusOptimal)
                    }
                }
                is BackupRestoreUiState.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusCritical, modifier = Modifier.size(18.dp))
                        Text(backupState.messageAr, style = MaterialTheme.typography.bodySmall, color = StatusCritical)
                    }
                }
            }
        }
    }
}

/**
 * Quick action row for VehicleTelemetryScreen to open OBD2 DTC Scanner & Off-Road Mode.
 */
@Composable
fun VehicleProToolsActionRow(
    isObdConnected: Boolean,
    hasSavedCamp: Boolean,
    onOpenDtcScanner: () -> Unit,
    onOpenOffRoadMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 74.dp)
                .testTag("open_obd_dtc_scanner_card"),
            onClick = onOpenDtcScanner,
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF10192A).copy(alpha = 0.90f),
            border = BorderStroke(1.2.dp, accent.primary.copy(alpha = 0.50f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Build,
                    contentDescription = "فحص أعطال OBD2",
                    tint = accent.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "فحص أعطال OBD2",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isObdConnected) "فحص ومسح الأكواد + شرح AI" else "بحث فوري بالأكواد + شرح AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isObdConnected) StatusOptimal else Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 74.dp)
                .testTag("open_offroad_mode_card"),
            onClick = onOpenOffRoadMode,
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF10192A).copy(alpha = 0.90f),
            border = BorderStroke(1.2.dp, StatusOptimal.copy(alpha = 0.50f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terrain,
                    contentDescription = "وضع البر والكشتات",
                    tint = StatusOptimal,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "وضع البر (Off-Road)",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasSavedCamp) "ميزان الميلان • موقع المخيم محفوظ" else "ميزان الميلان، الارتفاع، وحفظ المخيم",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusOptimal,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
