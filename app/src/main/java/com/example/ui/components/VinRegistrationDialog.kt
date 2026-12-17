package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OilBarrel
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.advisor.VehicleReferenceSpecs
import com.example.data.advisor.VehicleVinDecoder
import com.example.data.advisor.VinDecodeResult
import com.example.data.ai.VehicleSpecsUiState
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.resolveHudGlassColor
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal

sealed interface VinDecodeUiState {
    data object Idle : VinDecodeUiState
    data object Decoding : VinDecodeUiState
    data class Ready(val result: VinDecodeResult) : VinDecodeUiState
}

@Composable
fun VinRegistrationDialog(
    settings: CockpitSettings,
    isInternetConnected: Boolean,
    decodeState: VinDecodeUiState,
    onDecodeVin: (String) -> Unit,
    onSaveVinProfile: (
        vin: String,
        make: String,
        model: String,
        year: String,
        engine: String,
        country: String,
        source: String
    ) -> Unit,
    onClearVinProfile: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val context = LocalContext.current

    var vinInput by rememberSaveable(settings.vehicleVin) { mutableStateOf(settings.vehicleVin) }
    var draftMake by rememberSaveable(settings.vinDecodedMake) { mutableStateOf(settings.vinDecodedMake) }
    var draftModel by rememberSaveable(settings.vinDecodedModel) { mutableStateOf(settings.vinDecodedModel) }
    var draftYear by rememberSaveable(settings.vinDecodedYear) { mutableStateOf(settings.vinDecodedYear) }
    var draftEngine by rememberSaveable(settings.vinDecodedEngine) { mutableStateOf(settings.vinDecodedEngine) }
    var draftCountry by rememberSaveable(settings.vinDecodedCountry) { mutableStateOf(settings.vinDecodedCountry) }
    var draftSource by rememberSaveable(settings.vinDecodedSource) { mutableStateOf(settings.vinDecodedSource) }

    LaunchedEffect(decodeState) {
        if (decodeState is VinDecodeUiState.Ready && decodeState.result.isValidFormat) {
            val r = decodeState.result
            draftMake = r.makeAr.ifBlank { r.makeEn }
            if (r.model.isNotBlank()) draftModel = r.model
            if (r.modelYear.isNotBlank()) draftYear = r.modelYear
            if (r.engineSummary.isNotBlank()) draftEngine = r.engineSummary
            if (r.countryAr.isNotBlank()) draftCountry = r.countryAr
            draftSource = r.sourceLabelAr
        }
    }

    val normalizedInput = VehicleVinDecoder.normalizeVin(vinInput)
    val isDecoding = decodeState is VinDecodeUiState.Decoding
    val readyResult = (decodeState as? VinDecodeUiState.Ready)?.result
    val hasValidDecoded = readyResult?.isValidFormat == true ||
        (normalizedInput.length == 17 && VehicleVinDecoder.isValidVinFormat(normalizedInput))

    val dialogGlass = resolveHudGlassColor(
        style = settings.hudBackgroundStyle,
        accent = accent,
        alpha = (settings.hudBackgroundAlpha + 0.62f).coerceIn(0.86f, 0.96f)
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 620.dp)
                    .heightIn(max = 640.dp)
                    .testTag("vin_registration_dialog"),
                color = dialogGlass,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.4.dp, accent.primary.copy(alpha = 0.72f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header with mandatory X close button (>= 48.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianBlack.copy(alpha = 0.56f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(accent.primary.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "رقم الشاصي",
                                    tint = accent.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "تفعيل المستشار الذكي برقم الشاصي",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = textColors.heading
                                )
                                Text(
                                    text = "خطوة اختيارية — يمكنك الإغلاق الآن وإدخاله لاحقاً",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColors.secondary
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("vin_dialog_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق نافذة رقم الشاصي",
                                tint = textColors.primary
                            )
                        }
                    }

                    // Scrollable Content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Prompt invitation card
                        Surface(
                            color = accent.primary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.42f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DirectionsCar,
                                    contentDescription = null,
                                    tint = accent.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "لتفعيل المستشار الذكي وتقديم أفضل النصائح لك عن سيارتك ومواصفاتها الدقيقة (حرارة المكينة، القير، وضغط الكفرات)، أدخل رقم الشاصي المكوّن من 17 خانة الموجود في الاستمارة أو أسفل الزجاج الأمامي.",
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                                    color = textColors.primary
                                )
                            }
                        }

                        // VIN Input Field + Decode Trigger
                        OutlinedTextField(
                            value = vinInput,
                            onValueChange = { raw ->
                                vinInput = VehicleVinDecoder.normalizeVin(raw)
                            },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "أيقونة إدخال رقم الشاصي",
                                    tint = accent.primary
                                )
                            },
                            trailingIcon = {
                                Text(
                                    text = "${normalizedInput.length}/17",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (normalizedInput.length == 17) StatusOptimal else textColors.secondary,
                                    modifier = Modifier.padding(end = 10.dp)
                                )
                            },
                            label = { Text("رقم الشاصي (VIN - 17 حرف ورقم إنجليزي)") },
                            placeholder = { Text("مثال: JTEBU3FJ5NK123456") },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = { onDecodeVin(normalizedInput) }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent.primary,
                                unfocusedBorderColor = CockpitOutline,
                                focusedTextColor = textColors.heading,
                                unfocusedTextColor = textColors.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vin_input_field")
                        )

                        Button(
                            onClick = { onDecodeVin(normalizedInput) },
                            enabled = !isDecoding && normalizedInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent.primary,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("vin_decode_button")
                        ) {
                            if (isDecoding) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ObsidianBlack
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري قراءة رقم الشاصي...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isInternetConnected) {
                                        "التعرف على نوع السيارة من رقم الشاصي"
                                    } else {
                                        "فحص رقم الشاصي (بدون إنترنت)"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Validation Error Message
                        if (readyResult != null && !readyResult.isValidFormat && !readyResult.errorAr.isNullOrBlank()) {
                            Surface(
                                color = StatusCritical.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = StatusCritical,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = readyResult.errorAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusCritical
                                    )
                                }
                            }
                        }

                        // Decoded Vehicle Preview & Editable Confirmation Fields
                        if (readyResult?.isValidFormat == true || settings.vehicleVin.isNotBlank()) {
                            val confirmed = readyResult?.isModelConfirmedByRegistry == true
                            Surface(
                                color = CockpitCard,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(
                                    1.2.dp,
                                    if (confirmed) StatusOptimal.copy(alpha = 0.65f) else accent.secondary.copy(alpha = 0.55f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (confirmed) Icons.Rounded.Verified else Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = if (confirmed) StatusOptimal else accent.secondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (confirmed) {
                                                "تم التعرف على سيارتك بنجاح ✓"
                                            } else {
                                                "بيانات الشاصي (تأكد من اسم الموديل لسيارات الخليج/الصين)"
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (confirmed) StatusOptimal else textColors.heading
                                        )
                                    }

                                    if (draftSource.isNotBlank() || draftCountry.isNotBlank()) {
                                        Text(
                                            text = buildString {
                                                if (draftCountry.isNotBlank()) append("بلد الصنع: $draftCountry")
                                                if (draftCountry.isNotBlank() && draftSource.isNotBlank()) append("  •  ")
                                                if (draftSource.isNotBlank()) append("المصدر: $draftSource")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textColors.secondary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = draftMake,
                                            onValueChange = { draftMake = it },
                                            singleLine = true,
                                            label = { Text("الشركة المصنّعة") },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = accent.primary,
                                                unfocusedBorderColor = CockpitOutline,
                                                focusedTextColor = textColors.primary,
                                                unfocusedTextColor = textColors.primary
                                            ),
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .testTag("vin_make_field")
                                        )
                                        OutlinedTextField(
                                            value = draftYear,
                                            onValueChange = { draftYear = it.filter { c -> c.isDigit() }.take(4) },
                                            singleLine = true,
                                            label = { Text("السنة") },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = accent.primary,
                                                unfocusedBorderColor = CockpitOutline,
                                                focusedTextColor = textColors.primary,
                                                unfocusedTextColor = textColors.primary
                                            ),
                                            modifier = Modifier
                                                .weight(0.7f)
                                                .testTag("vin_year_field")
                                        )
                                    }

                                    OutlinedTextField(
                                        value = draftModel,
                                        onValueChange = { draftModel = it },
                                        singleLine = true,
                                        label = { Text("الموديل (مثال: برادو، هافال H9، شيروكي، أوبتيما)") },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accent.primary,
                                            unfocusedBorderColor = CockpitOutline,
                                            focusedTextColor = textColors.primary,
                                            unfocusedTextColor = textColors.primary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("vin_model_field")
                                    )

                                    OutlinedTextField(
                                        value = draftEngine,
                                        onValueChange = { draftEngine = it },
                                        singleLine = true,
                                        label = { Text("المحرك (اختياري، مثال: 4.0L 6 سلندر أو 2.0T)") },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accent.primary,
                                            unfocusedBorderColor = CockpitOutline,
                                            focusedTextColor = textColors.primary,
                                            unfocusedTextColor = textColors.primary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("vin_engine_field")
                                    )
                                }
                            }
                        }

                        // Action Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val offlineFallback = VehicleVinDecoder.decodeOffline(normalizedInput)
                                    if (!offlineFallback.isValidFormat) {
                                        onDecodeVin(normalizedInput)
                                        Toast.makeText(
                                            context,
                                            offlineFallback.errorAr ?: "يرجى إدخال 17 خانة صحيحة لرقم الشاصي",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        return@Button
                                    }
                                    val finalMake = draftMake.trim().ifBlank {
                                        offlineFallback.makeAr.ifBlank { offlineFallback.makeEn }
                                    }
                                    val finalYear = draftYear.trim().ifBlank { offlineFallback.modelYear }
                                    val finalCountry = draftCountry.trim().ifBlank { offlineFallback.countryAr }
                                    val finalSource = draftSource.trim().ifBlank { offlineFallback.sourceLabelAr }
                                    onSaveVinProfile(
                                        offlineFallback.normalizedVin,
                                        finalMake,
                                        draftModel.trim(),
                                        finalYear,
                                        draftEngine.trim(),
                                        finalCountry,
                                        finalSource
                                    )
                                    Toast.makeText(
                                        context,
                                        "تم حفظ رقم الشاصي وتفعيل المستشار الذكي لسيارتك ✓",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                enabled = hasValidDecoded && !isDecoding,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StatusOptimal,
                                    contentColor = ObsidianBlack
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("vin_save_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حفظ وتفعيل المستشار", fontWeight = FontWeight.ExtraBold)
                            }

                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onDismiss)
                                    .testTag("vin_skip_later_button"),
                                color = CockpitCardElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CockpitOutline)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "لاحقاً",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = textColors.secondary
                                    )
                                }
                            }
                        }

                        if (settings.vehicleVin.isNotBlank()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onClearVinProfile()
                                        Toast.makeText(context, "تم مسح رقم الشاصي المحفوظ", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("vin_clear_button"),
                                color = StatusCritical.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.40f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "حذف رقم الشاصي",
                                        tint = StatusCritical,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "حذف رقم الشاصي المسجل (${settings.vehicleVin})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = StatusCritical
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

@Composable
fun VehicleReferenceSpecsCard(
    settings: CockpitSettings,
    isInternetConnected: Boolean,
    specsState: VehicleSpecsUiState,
    onOpenVinDialog: () -> Unit,
    onRefreshVehicleSpecs: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val isLoading = specsState is VehicleSpecsUiState.Loading

    val activeSpecs = remember(
        specsState,
        settings.vinSpecsReportJson,
        settings.vehicleName,
        settings.selectedVehicleModelId,
        settings.vinDecodedMake,
        settings.vinDecodedModel,
        settings.vinDecodedYear
    ) {
        when (specsState) {
            is VehicleSpecsUiState.Success -> specsState.specs
            else -> VehicleReferenceSpecs.fromJsonStringOrNull(settings.vinSpecsReportJson)
                ?: VehicleVinDecoder.fallbackReferenceSpecs(
                    vehicleDisplayName = settings.vehicleName,
                    vehicleModelId = settings.selectedVehicleModelId,
                    vinMake = settings.vinDecodedMake,
                    vinModel = settings.vinDecodedModel,
                    vinYear = settings.vinDecodedYear
                )
        }
    }

    val hasVin = settings.vehicleVin.isNotBlank()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vehicle_reference_specs_card"),
        color = CockpitCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.3.dp,
            color = if (activeSpecs.isAiVerifiedForVin) StatusOptimal.copy(alpha = 0.65f) else accent.primary.copy(alpha = 0.58f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = if (activeSpecs.isAiVerifiedForVin) StatusOptimal else accent.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "المواصفات المرجعية الدقيقة — ${activeSpecs.vehicleTitleAr}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = textColors.heading,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (hasVin) {
                                "رقم الشاصي: ${settings.vehicleVin}"
                            } else {
                                "لم يُدخل رقم الشاصي بعد — أدخله لتخصيص المواصفات 100%"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasVin) StatusOptimal else StatusCaution,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Key Specs Rows (Engine Temp, Gearbox Temp, Tire PSI, Oils, Coolant/Battery)
            SpecMetricRow(
                icon = Icons.Rounded.Thermostat,
                iconTint = StatusCaution,
                label = "حرارة المكينة الطبيعية",
                value = activeSpecs.normalEngineTempAr
            )
            SpecMetricRow(
                icon = Icons.Rounded.Settings,
                iconTint = accent.primary,
                label = "حرارة القير الطبيعية",
                value = activeSpecs.normalGearboxTempAr
            )
            SpecMetricRow(
                icon = Icons.Rounded.TireRepair,
                iconTint = StatusOptimal,
                label = "ضغط الكفرات الموصى به من الوكيل",
                value = activeSpecs.recommendedTirePsiAr
            )
            SpecMetricRow(
                icon = Icons.Rounded.OilBarrel,
                iconTint = accent.secondary,
                label = "زيت المحرك وموعد التغيير",
                value = activeSpecs.engineOilSpecAr
            )
            if (activeSpecs.gearboxOilSpecAr.isNotBlank()) {
                SpecMetricRow(
                    icon = Icons.Rounded.Build,
                    iconTint = accent.primary,
                    label = "زيت القير والدفرنس",
                    value = activeSpecs.gearboxOilSpecAr
                )
            }
            if (activeSpecs.coolantAndBatteryAr.isNotBlank()) {
                SpecMetricRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    iconTint = StatusOptimal,
                    label = "التبريد وجهد البطارية الطبيعي",
                    value = activeSpecs.coolantAndBatteryAr
                )
            }

            if (activeSpecs.commonIssuesSummaryAr.isNotBlank()) {
                Surface(
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CockpitOutline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "نقاط مهم متابعتها في سيارتك:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent.primary
                        )
                        Text(
                            text = activeSpecs.commonIssuesSummaryAr,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            color = textColors.primary
                        )
                    }
                }
            }

            if (activeSpecs.sourcesNoteAr.isNotBlank()) {
                Text(
                    text = "المصادر والتحقق: ${activeSpecs.sourcesNoteAr}",
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 17.sp),
                    color = textColors.secondary
                )
            }

            if (specsState is VehicleSpecsUiState.Error) {
                Text(
                    text = specsState.messageAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusCritical
                )
            }

            // Action Buttons: VIN Entry/Edit + Refresh Verified Specs Online
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenVinDialog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("specs_card_open_vin_button")
                ) {
                    Icon(
                        imageVector = if (hasVin) Icons.Rounded.Edit else Icons.Rounded.QrCode2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasVin) "تعديل رقم الشاصي" else "إدخال رقم الشاصي",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isLoading) { onRefreshVehicleSpecs() }
                        .testTag("specs_card_refresh_ai_button"),
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.secondary.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = accent.secondary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "جاري التحقق...",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = accent.secondary,
                                maxLines = 1
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "تحديث المواصفات بالإنترنت",
                                tint = accent.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isInternetConnected) "تحديث المواصفات بالنت" else "يتطلب إنترنت",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = accent.secondary,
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

@Composable
private fun SpecMetricRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String
) {
    val textColors = LocalCockpitTextColors.current
    Surface(
        color = CockpitCardElevated.copy(alpha = 0.85f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CockpitOutline.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = textColors.secondary
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
                    color = textColors.heading
                )
            }
        }
    }
}
