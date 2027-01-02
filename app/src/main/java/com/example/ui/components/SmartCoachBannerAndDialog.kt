package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.advisor.AdvisorActionType
import com.example.data.advisor.AthkarEntry
import com.example.data.advisor.AthkarKind
import com.example.data.advisor.PendingAdvisorCallConfirmation
import com.example.data.advisor.SmartAdviceCategory
import com.example.data.advisor.SmartAdviceItem
import com.example.data.advisor.SmartVehicleLibrary
import com.example.data.ai.AdvisorCommandUiState
import com.example.data.ai.AiAdviceUiState
import com.example.data.ai.FastChatMessage
import com.example.data.ai.PeriodicTipsUiState
import com.example.data.ai.VehicleSpecsUiState
import com.example.data.audio.HandsFreeVoiceUiState
import com.example.data.audio.VoiceRecognizerUiState
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.resolveHudGlassColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.SmartCoachBannerState
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import com.example.ui.theme.StatusCaution

@Composable
fun SmartFiveSecondBannerOverlay(
    banner: SmartCoachBannerState?,
    settings: CockpitSettings,
    onDismiss: () -> Unit,
    onReadMore: () -> Unit,
    onSpeakAthkar: (AthkarEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = banner != null,
        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { -it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
        modifier = modifier
    ) {
        if (banner != null) {
            val accent = LocalCockpitAccent.current
            val textColors = LocalCockpitTextColors.current
            val isWarning = banner.adviceItem?.isWarning == true
            val isCommunity = banner.adviceItem?.isCommunityReport == true
            val isAi = banner.adviceItem?.isAiGenerated == true
            val badgeAccent = when {
                isWarning -> StatusCritical
                isCommunity -> StatusCaution
                banner.isAthkar -> StatusOptimal
                banner.isVinReminder -> accent.primary
                isAi -> accent.secondary
                else -> accent.primary
            }
            val glassColor = resolveHudGlassColor(
                style = settings.hudBackgroundStyle,
                accent = accent,
                alpha = (settings.hudBackgroundAlpha + 0.56f).coerceIn(0.76f, 0.94f)
            )
            val progressAnim = remember(banner.eventToken) { Animatable(1f) }
            LaunchedEffect(banner.eventToken, banner.durationMs) {
                progressAnim.snapTo(1f)
                progressAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = banner.durationMs.coerceIn(2_000L, 12_000L).toInt(),
                        easing = LinearEasing
                    )
                )
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .testTag("smart_five_second_banner"),
                    color = glassColor,
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.5.dp, badgeAccent.copy(alpha = 0.85f))
                ) {
                    Column(
                        modifier = Modifier.background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    badgeAccent.copy(alpha = 0.14f),
                                    Color.Transparent,
                                    ObsidianBlack.copy(alpha = 0.28f)
                                )
                            )
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(badgeAccent.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        isWarning -> Icons.Rounded.WarningAmber
                                        isCommunity -> Icons.Rounded.Groups
                                        banner.isAthkar -> Icons.Rounded.NotificationsActive
                                        banner.isVinReminder -> Icons.Rounded.QrCode2
                                        isAi -> Icons.Rounded.AutoAwesome
                                        else -> Icons.Rounded.Lightbulb
                                    },
                                    contentDescription = banner.shortTextAr,
                                    tint = badgeAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onReadMore)
                                    .padding(vertical = 4.dp, horizontal = 4.dp)
                                    .testTag("smart_banner_card"),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (isCommunity) {
                                    Text(
                                        text = "ملاحظة متكررة من ملاك السيارة • أرجو التأكد والبحث للتأكيد",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = StatusCaution,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val displayContent = banner.shortTextAr.ifBlank { banner.titleAr }
                                Text(
                                    text = displayContent,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = if (banner.isAthkar) 22.sp else 18.sp,
                                        lineHeight = if (banner.isAthkar) 31.sp else 25.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = textColors.heading,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (banner.isAthkar && banner.athkarEntry != null) {
                                IconButton(
                                    onClick = { onSpeakAthkar(banner.athkarEntry) },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("smart_banner_speak_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "تكرار الصوت",
                                        tint = StatusOptimal
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("smart_banner_dismiss_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إغلاق الإشعار",
                                    tint = textColors.secondary
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progressAnim.value.coerceIn(0f, 1f) },
                            color = badgeAccent,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SmartVehicleLibraryDialog(
    settings: CockpitSettings,
    hasLocationPermission: Boolean,
    hasGpsLock: Boolean,
    isInternetConnected: Boolean,
    aiAdviceState: AiAdviceUiState,
    selectedAdvice: SmartAdviceItem?,
    onSelectAdvice: (SmartAdviceItem?) -> Unit,
    onShowAdviceBanner: (SmartAdviceItem) -> Unit,
    onShowNextBannerNow: () -> Unit,
    onAskGeminiAdvice: (String) -> Unit,
    onSpeakAthkar: (AthkarEntry) -> Unit,
    playingAthkarKind: AthkarKind? = null,
    onSaveHomeLocation: () -> Boolean,
    onClearHomeLocation: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onDismiss: () -> Unit,
    vehicleSpecsState: VehicleSpecsUiState = VehicleSpecsUiState.Idle,
    onOpenVinDialog: () -> Unit = {},
    onRefreshVehicleSpecs: () -> Unit = {},
    periodicTipsState: PeriodicTipsUiState = PeriodicTipsUiState.Idle,
    refreshedPeriodicTips: List<SmartAdviceItem> = emptyList(),
    onRefreshPeriodicTips: () -> Unit = {},
    voiceState: VoiceRecognizerUiState = VoiceRecognizerUiState.Idle,
    copilotCommandState: AdvisorCommandUiState = AdvisorCommandUiState.Idle,
    pendingCallConfirmation: PendingAdvisorCallConfirmation? = null,
    onToggleVoiceReply: (Boolean) -> Unit = {},
    onStartVoiceListening: () -> Unit = {},
    onStopVoiceListening: () -> Unit = {},
    onSubmitCopilotCommand: (String) -> Unit = {},
    onSpeakAdvisorText: (String) -> Unit = {},
    onTriggerVehicleReportNow: () -> Unit = {},
    onTriggerWeatherForecastNow: () -> Unit = {},
    onExecuteQuickAction: (AdvisorActionType, Map<String, String>, String) -> Unit = { _, _, _ -> },
    onOpenWebSearchExternal: (String) -> Unit = {},
    onConfirmPendingCall: (PendingAdvisorCallConfirmation) -> Unit = {},
    onDismissPendingCall: () -> Unit = {},
    initialTab: Int = 0,
    onSelectTab: (Int) -> Unit = {},
    fastChatMessages: List<FastChatMessage> = emptyList(),
    isFastChatStreaming: Boolean = false,
    handsFreeVoiceState: HandsFreeVoiceUiState = HandsFreeVoiceUiState(),
    onToggleWakeWord: (Boolean) -> Unit = {},
    onSendLiveVoiceMessage: (String) -> Unit = {},
    onClearFastChat: () -> Unit = {},
    lastVoiceStatusAr: String = ""
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val context = LocalContext.current
    var selectedCategory by rememberSaveable { mutableStateOf(SmartAdviceCategory.ALL) }
    var customAiTopic by rememberSaveable { mutableStateOf("") }
    var activeTab by rememberSaveable { mutableStateOf(initialTab.coerceIn(0, 1)) }
    LaunchedEffect(initialTab) {
        activeTab = initialTab.coerceIn(0, 1)
    }

    val libraryItems = remember(
        settings.selectedVehicleModelId,
        settings.vinDecodedMake,
        settings.vinDecodedModel,
        selectedCategory,
        refreshedPeriodicTips
    ) {
        SmartVehicleLibrary.filterItems(
            vehicleModelId = settings.selectedVehicleModelId,
            category = selectedCategory,
            vinMake = settings.vinDecodedMake,
            vinModel = settings.vinDecodedModel,
            dynamicRefreshedTips = refreshedPeriodicTips
        )
    }

    val dialogGlass = resolveHudGlassColor(
        style = settings.hudBackgroundStyle,
        accent = accent,
        alpha = (settings.hudBackgroundAlpha + 0.60f).coerceIn(0.84f, 0.96f)
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 840.dp)
                    .heightIn(max = 660.dp)
                    .testTag("smart_library_dialog"),
                color = dialogGlass,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.3.dp, accent.primary.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top Sticky Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianBlack.copy(alpha = 0.55f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(accent.primary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = "المكتبة الذكية",
                                    tint = accent.primary
                                )
                            }
                            Column {
                                Text(
                                    text = "المكتبة الذكية والأذكار — ${settings.vehicleName.ifBlank { "هافال H9" }}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = textColors.heading,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "نصائح الصيانة، أسرار طرازك، أذكار السيارة، ومستشار Gemini الذكي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColors.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onShowNextBannerNow()
                                        onDismiss()
                                    }
                                    .testTag("library_trigger_5s_banner_button"),
                                color = accent.primarySoft,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = "إظهار شعار 5 ثوانٍ",
                                        tint = accent.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "شعار 5ث",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = accent.primary
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("smart_library_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إغلاق المكتبة الذكية",
                                    tint = textColors.primary
                                )
                            }
                        }
                    }

                    // 2-Tab Switcher: Live Voice Assistant ("المساعد الصوتي المباشر") + Library & Tips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianBlack.copy(alpha = 0.35f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isLiveVoiceSelected = activeTab == 1
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    activeTab = 1
                                    onSelectTab(1)
                                }
                                .testTag("smart_library_tab_live_voice"),
                            color = if (isLiveVoiceSelected) accent.primary else ObsidianBlack.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (isLiveVoiceSelected) accent.primary else accent.primary.copy(alpha = 0.40f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "المساعد الصوتي المباشر",
                                    tint = if (isLiveVoiceSelected) ObsidianBlack else accent.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "المساعد الصوتي المباشر",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (isLiveVoiceSelected) ObsidianBlack else textColors.heading,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (handsFreeVoiceState.isWakeWordEnabled || handsFreeVoiceState.isLiveSessionActive) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isLiveVoiceSelected) ObsidianBlack else StatusOptimal)
                                    )
                                }
                            }
                        }

                        val isLibrarySelected = activeTab == 0
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    activeTab = 0
                                    onSelectTab(0)
                                }
                                .testTag("smart_library_tab_library"),
                            color = if (isLibrarySelected) accent.primary else ObsidianBlack.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (isLibrarySelected) accent.primary else Color.White.copy(alpha = 0.18f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = "المكتبة والنصائح والأذكار",
                                    tint = if (isLibrarySelected) ObsidianBlack else textColors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "المكتبة والنصائح والأذكار",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (isLibrarySelected) ObsidianBlack else textColors.heading,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (activeTab == 1) {
                        LiveVoiceAdvisorChatTab(
                            messages = fastChatMessages,
                            isStreaming = isFastChatStreaming,
                            isInternetConnected = isInternetConnected,
                            voiceReplyEnabled = settings.smartAdvisorVoiceReplyEnabled,
                            wakeWordEnabled = settings.wakeWordAutoListenEnabled,
                            handsFreeState = handsFreeVoiceState,
                            onToggleVoiceReply = onToggleVoiceReply,
                            onToggleWakeWord = onToggleWakeWord,
                            onStartListening = onStartVoiceListening,
                            onStopListening = onStopVoiceListening,
                            onSendMessage = onSendLiveVoiceMessage,
                            onSpeakText = onSpeakAdvisorText,
                            onClearChat = onClearFastChat,
                            lastVoiceStatusAr = lastVoiceStatusAr,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    } else {
                    // Main Scrollable Body (All Existing Advisor, VIN Specs, Athkar & Encyclopedia Sections)
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1. Full Reader Card (when an item was clicked from 5s banner, library, or AI)
                        if (selectedAdvice != null) {
                            item(key = "reader_detail_${selectedAdvice.id}") {
                                SmartAdviceFullReaderCard(
                                    advice = selectedAdvice,
                                    onShowFiveSecBanner = {
                                        onShowAdviceBanner(selectedAdvice)
                                        onDismiss()
                                    },
                                    onCloseReader = { onSelectAdvice(null) }
                                )
                            }
                        }

                        // 1.5 Hands-Free Arabic Voice Co-Pilot & One-Tap Quick Commands
                        item(key = "hands_free_copilot_panel") {
                            HandsFreeCopilotCommandCard(
                                isInternetConnected = isInternetConnected,
                                voiceReplyEnabled = settings.smartAdvisorVoiceReplyEnabled,
                                voiceState = voiceState,
                                commandState = copilotCommandState,
                                pendingCallConfirmation = pendingCallConfirmation,
                                onToggleVoiceReply = onToggleVoiceReply,
                                onStartVoiceListening = onStartVoiceListening,
                                onStopVoiceListening = onStopVoiceListening,
                                onSubmitCommand = onSubmitCopilotCommand,
                                onSpeakText = onSpeakAdvisorText,
                                onTriggerVehicleReportNow = onTriggerVehicleReportNow,
                                onTriggerWeatherForecastNow = onTriggerWeatherForecastNow,
                                onExecuteQuickAction = onExecuteQuickAction,
                                onOpenWebSearchExternal = onOpenWebSearchExternal,
                                onConfirmPendingCall = onConfirmPendingCall,
                                onDismissPendingCall = onDismissPendingCall
                            )
                        }

                        // 2. Accurate Multi-Source Vehicle Reference Specs Card (VIN-linked)
                        item(key = "vehicle_reference_specs_panel") {
                            VehicleReferenceSpecsCard(
                                settings = settings,
                                isInternetConnected = isInternetConnected,
                                specsState = vehicleSpecsState,
                                onOpenVinDialog = onOpenVinDialog,
                                onRefreshVehicleSpecs = onRefreshVehicleSpecs
                            )
                        }

                        // 3. Live Gemini AI Smart Advisor Card
                        item(key = "gemini_ai_advisor_panel") {
                            GeminiSmartAdvisorCard(
                                isInternetConnected = isInternetConnected,
                                aiAdviceState = aiAdviceState,
                                customTopic = customAiTopic,
                                onCustomTopicChange = { customAiTopic = it },
                                onAskGemini = onAskGeminiAdvice,
                                onReadFullAdvice = { item -> onSelectAdvice(item) },
                                onShowAsFiveSecBanner = { item ->
                                    onShowAdviceBanner(item)
                                    onDismiss()
                                }
                            )
                        }

                        // 3. Athkar & Home Location Card
                        item(key = "athkar_home_card") {
                            AthkarAndHomeLocationCard(
                                settings = settings,
                                hasLocationPermission = hasLocationPermission,
                                hasGpsLock = hasGpsLock,
                                playingAthkarKind = playingAthkarKind,
                                onSpeakAthkar = onSpeakAthkar,
                                onSaveHomeLocation = {
                                    if (!hasLocationPermission) {
                                        onRequestLocationPermission()
                                        Toast.makeText(context, "يرجى منح صلاحية الموقع (GPS) أولاً", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val saved = onSaveHomeLocation()
                                        Toast.makeText(
                                            context,
                                            if (saved) "تم حفظ موقع المنزل ✓ سيظهر الدعاء عند التوقف بالمنزل" else "بانتظار التقاط إشارة GPS الحالية…",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                onClearHomeLocation = {
                                    onClearHomeLocation()
                                    Toast.makeText(context, "تم مسح موقع المنزل المحفوظ", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }

                        // 4. Auto-Refreshing Every-3-Days Tips & Recurring Owner Reports Status Card
                        item(key = "periodic_tips_status_card") {
                            PeriodicTipsRefreshStatusCard(
                                lastRefreshMillis = settings.periodicTipsLastRefreshMillis,
                                cachedCount = refreshedPeriodicTips.size,
                                isInternetConnected = isInternetConnected,
                                periodicTipsState = periodicTipsState,
                                onRefreshNow = onRefreshPeriodicTips
                            )
                        }

                        // 5. Smart Curated Vehicle Library Header + Category Filter Chips
                        item(key = "smart_library_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsCar,
                                        contentDescription = null,
                                        tint = accent.primary
                                    )
                                    Text(
                                        text = "موسوعة النصائح وملاحظات الصيانة (${libraryItems.size})",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = textColors.heading
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SmartAdviceCategory.entries.forEach { category ->
                                        val chosen = category == selectedCategory
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { selectedCategory = category }
                                                .testTag("library_cat_${category.id}"),
                                            color = if (chosen) accent.primary else CockpitCardElevated,
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (chosen) accent.primary else CockpitOutline
                                            )
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = category.labelAr,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = if (chosen) ObsidianBlack else textColors.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 6. Library Cards
                        items(libraryItems, key = { it.id }) { item ->
                            val isSelected = selectedAdvice?.id == item.id
                            val catColor = if (item.isCommunityReport) StatusCaution else categoryAccentColor(item.category, accent.primary)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onSelectAdvice(item) }
                                    .testTag("library_advice_${item.id}"),
                                color = when {
                                    isSelected -> catColor.copy(alpha = 0.16f)
                                    item.isCommunityReport -> StatusCaution.copy(alpha = 0.08f)
                                    else -> CockpitCardElevated.copy(alpha = 0.88f)
                                },
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(
                                    width = if (isSelected || item.isCommunityReport) 1.4.dp else 1.dp,
                                    color = when {
                                        isSelected -> catColor
                                        item.isCommunityReport -> StatusCaution.copy(alpha = 0.55f)
                                        else -> CockpitOutline
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(catColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (item.isCommunityReport) Icons.Rounded.Groups else categoryIcon(item.category),
                                            contentDescription = item.category.labelAr,
                                            tint = catColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (item.isCommunityReport) "ملاحظة ملاك" else item.category.labelAr,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = catColor
                                            )
                                            if (item.isAiGenerated && item.generatedAtMillis > 0L) {
                                                Surface(
                                                    color = accent.secondary.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(999.dp)
                                                ) {
                                                    Text(
                                                        text = "محدّثة AI",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = accent.secondary,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (item.actionHintAr.isNotBlank()) {
                                                Text(
                                                    text = "• ${item.actionHintAr}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = textColors.secondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.titleAr,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = textColors.heading
                                        )
                                        Text(
                                            text = item.shortBannerAr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textColors.secondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.isCommunityReport) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.WarningAmber,
                                                    contentDescription = null,
                                                    tint = StatusCaution,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "ملاحظة متكررة من السوشال ميديا — أرجو التأكد والبحث للتأكيد",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = StatusCaution,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Text(
                                            text = "اضغط لإكمال قراءة النصيحة كاملة ←",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = accent.primary
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            onShowAdviceBanner(item)
                                            onDismiss()
                                        },
                                        modifier = Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("preview_banner_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsActive,
                                            contentDescription = "عرض كشعار 5 ثوانٍ",
                                            tint = accent.primary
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
    }
}

@Composable
private fun SmartAdviceFullReaderCard(
    advice: SmartAdviceItem,
    onShowFiveSecBanner: () -> Unit,
    onCloseReader: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val highlightColor = if (advice.isWarning) StatusCritical else accent.primary

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_reader_detail_card"),
        color = CockpitCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, highlightColor.copy(alpha = 0.78f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = highlightColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = advice.category.labelAr,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = highlightColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (advice.isAiGenerated) {
                        Surface(
                            color = accent.secondary.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "Gemini AI (${advice.modelTag ?: "Smart"})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent.secondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onCloseReader,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("close_reader_detail_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "العودة للقائمة",
                        tint = textColors.secondary
                    )
                }
            }

            Text(
                text = advice.titleAr,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = textColors.heading
            )

            Text(
                text = advice.fullBodyAr,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                color = textColors.primary
            )

            if (advice.isCommunityReport) {
                Surface(
                    color = StatusCaution.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, StatusCaution.copy(alpha = 0.72f)),
                    modifier = Modifier.testTag("community_verification_callout")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "تنبيه التحقق والبحث",
                            tint = StatusCaution,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = SmartVehicleLibrary.ensureCommunityVerificationDisclaimer(advice.verificationNoteAr),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = 20.sp
                            ),
                            color = StatusCaution
                        )
                    }
                }
            }

            if (advice.actionHintAr.isNotBlank()) {
                Surface(
                    color = highlightColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, highlightColor.copy(alpha = 0.40f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = highlightColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "الخلاصة العملية: ${advice.actionHintAr}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = highlightColor
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onShowFiveSecBanner,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reader_show_banner_button")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إظهار كشعار 5 ثوانٍ", fontWeight = FontWeight.Bold)
                }

                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCloseReader),
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CockpitOutline)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "إغلاق القراءة",
                            style = MaterialTheme.typography.labelLarge,
                            color = textColors.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiSmartAdvisorCard(
    isInternetConnected: Boolean,
    aiAdviceState: AiAdviceUiState,
    customTopic: String,
    onCustomTopicChange: (String) -> Unit,
    onAskGemini: (String) -> Unit,
    onReadFullAdvice: (SmartAdviceItem) -> Unit,
    onShowAsFiveSecBanner: (SmartAdviceItem) -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val isBusy = aiAdviceState is AiAdviceUiState.Loading || aiAdviceState is AiAdviceUiState.Streaming

    val quickTopics = remember {
        listOf(
            "تحليل حالة سيارتي الآن",
            "حرارة المكينة والقير الطبيعية لسيارتي",
            "ضغط الكفرات الموصى به وزيت المحرك",
            "أهم مشاكل طرازي وكيف أتجنبها",
            "جدول الصيانة الدورية الأنسب لعداد سيارتي",
            "نصيحة تجهيز للسفر والجو الحار"
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gemini_ai_advisor_card"),
        color = CockpitCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.2.dp, accent.secondary.copy(alpha = 0.62f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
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
                    Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = accent.secondary)
                    Text(
                        text = "المستشار الذكي بالذكاء الاصطناعي (Gemini AI)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = textColors.heading
                    )
                }
                Surface(
                    color = if (isInternetConnected) StatusOptimal.copy(alpha = 0.16f) else StatusCaution.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (isInternetConnected) "متصل" else "بلا إنترنت",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isInternetConnected) StatusOptimal else StatusCaution,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "يقرأ نوع سيارتك، عداد المسافات، حرارة المكينة والقير، الإطارات، الصيانة، وحالة الطقس لإنتاج نصيحة حقيقية مخصصة لسيارتك:",
                style = MaterialTheme.typography.bodySmall,
                color = textColors.secondary
            )

            OutlinedTextField(
                value = customTopic,
                onValueChange = onCustomTopicChange,
                singleLine = true,
                label = { Text("سؤال أو موضوع اختياري (مثال: زيت القير، التطعيس، حرارة المحرك)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent.secondary,
                    unfocusedBorderColor = CockpitOutline,
                    focusedTextColor = textColors.primary,
                    unfocusedTextColor = textColors.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gemini_topic_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickTopics.forEachIndexed { idx, prompt ->
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isBusy) {
                                onCustomTopicChange(prompt)
                                onAskGemini(prompt)
                            }
                            .testTag("gemini_quick_topic_$idx"),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accent.secondary.copy(alpha = 0.42f))
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelMedium,
                                color = textColors.primary
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onAskGemini(customTopic) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.secondary,
                    contentColor = ObsidianBlack
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ask_gemini_advice_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ObsidianBlack
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جاري تحليل سيارتك بالذكاء الاصطناعي…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("توليد نصيحة ذكية مخصصة الآن", fontWeight = FontWeight.Bold)
                }
            }

            when (aiAdviceState) {
                is AiAdviceUiState.Idle -> Unit
                is AiAdviceUiState.Loading -> {
                    Text(
                        text = "يتم الآن فحص القراءات وتجهيز التوصية عبر Firebase AI…",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.secondary
                    )
                }
                is AiAdviceUiState.Streaming -> {
                    Surface(
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accent.secondary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent.secondary)
                            Text(
                                text = "جاري كتابة التحليل الذكي (${aiAdviceState.partialText.length} حرف)...",
                                style = MaterialTheme.typography.labelMedium,
                                color = textColors.primary
                            )
                        }
                    }
                }
                is AiAdviceUiState.Success -> {
                    Surface(
                        color = StatusOptimal.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusOptimal, modifier = Modifier.size(18.dp))
                                Text(
                                    text = aiAdviceState.advice.titleAr,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = textColors.heading
                                )
                            }
                            Text(
                                text = aiAdviceState.advice.shortBannerAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColors.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onReadFullAdvice(aiAdviceState.advice) },
                                    color = accent.primary,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text(
                                            text = "قراءة النصيحة كاملة",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = ObsidianBlack
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onShowAsFiveSecBanner(aiAdviceState.advice) },
                                    color = CockpitCardElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.55f))
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(
                                            text = "عرض 5ث",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = StatusOptimal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is AiAdviceUiState.Error -> {
                    Surface(
                        color = StatusCritical.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.60f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusCritical)
                            Text(
                                text = aiAdviceState.messageAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColors.primary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onAskGemini(customTopic) },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "إعادة المحاولة", tint = accent.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AthkarAndHomeLocationCard(
    settings: CockpitSettings,
    hasLocationPermission: Boolean,
    hasGpsLock: Boolean,
    playingAthkarKind: AthkarKind?,
    onSpeakAthkar: (AthkarEntry) -> Unit,
    onSaveHomeLocation: () -> Unit,
    onClearHomeLocation: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val hasSavedHome = settings.homeLatitude != null && settings.homeLongitude != null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("athkar_library_card"),
        color = CockpitCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.2.dp, StatusOptimal.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, tint = StatusOptimal)
                Text(
                    text = "أذكار القيادة وموقع المنزل (مع القراءة الصوتية)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = textColors.heading
                )
            }

            Surface(
                color = CockpitCardElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (hasSavedHome) StatusOptimal.copy(alpha = 0.55f) else CockpitOutline
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (hasSavedHome) {
                            "موقع المنزل محفوظ ✓ — عند تشغيل الشاشة والسيارة واقفة عند المنزل سيظهر دعاء الخروج من المنزل تلقائياً، وفي كل تشغيل وإطفاء للشاشة يقرأ (بسم الله توكلت على الله)."
                        } else {
                            "احفظ موقع المنزل عندما تكون السيارة واقفة عند البيت ليظهر دعاء الخروج من المنزل تلقائياً عند التشغيل:"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasSavedHome) StatusOptimal else textColors.secondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSaveHomeLocation,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusOptimal,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("library_save_home_button")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    !hasLocationPermission -> "تفعيل صلاحية GPS"
                                    !hasGpsLock -> "تحديد موقعي الحالي كمنزل"
                                    else -> "حفظ موقعي الحالي كمنزل"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (hasSavedHome) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onClearHomeLocation)
                                    .testTag("library_clear_home_button"),
                                color = CockpitCard,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "مسح موقع المنزل",
                                        tint = StatusCritical,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "مسح",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StatusCritical
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SmartVehicleLibrary.athkarEntries.forEach { entry ->
                Surface(
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CockpitOutline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = entry.titleAr,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent.primary
                            )
                            Text(
                                text = entry.arabicText,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = textColors.heading
                            )
                            Text(
                                text = entry.contextNoteAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColors.secondary
                            )
                        }
                        val isPlayingThis = playingAthkarKind == entry.kind
                        val btnTint = if (isPlayingThis) StatusCritical else StatusOptimal
                        Surface(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSpeakAthkar(entry) }
                                .testTag("athkar_play_${entry.kind.id}"),
                            color = btnTint.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, btnTint.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlayingThis) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlayingThis) "إيقاف ${entry.titleAr}" else "تشغيل صوت ${entry.titleAr}",
                                    tint = btnTint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isPlayingThis) "إيقاف" else "استماع",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = btnTint
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodicTipsRefreshStatusCard(
    lastRefreshMillis: Long,
    cachedCount: Int,
    isInternetConnected: Boolean,
    periodicTipsState: PeriodicTipsUiState,
    onRefreshNow: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val isLoading = periodicTipsState is PeriodicTipsUiState.Loading
    val effectiveRefreshedAt = (periodicTipsState as? PeriodicTipsUiState.Success)?.refreshedAtMillis
        ?.takeIf { it > 0L } ?: lastRefreshMillis
    val formattedDate = remember(effectiveRefreshedAt) {
        if (effectiveRefreshedAt <= 0L) {
            "لم يتم التحديث بعد"
        } else {
            runCatching {
                SimpleDateFormat("yyyy/MM/dd • hh:mm a", Locale.forLanguageTag("ar")).format(Date(effectiveRefreshedAt))
            }.getOrDefault("محدّث")
        }
    }
    val countdownAr = remember(effectiveRefreshedAt) {
        SmartVehicleLibrary.nextRefreshCountdownAr(
            lastRefreshMillis = effectiveRefreshedAt,
            nowMillis = System.currentTimeMillis()
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("periodic_tips_status_card"),
        color = CockpitCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.2.dp, StatusCaution.copy(alpha = 0.58f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = StatusCaution
                    )
                    Column {
                        Text(
                            text = "توليد تلقائي بالذكاء الاصطناعي: 5 نصائح جديدة كل 3 أيام",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = textColors.heading
                        )
                        Text(
                            text = "آخر تحديث: $formattedDate • $countdownAr",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColors.secondary
                        )
                    }
                }

                Button(
                    onClick = onRefreshNow,
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = ObsidianBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("refresh_periodic_tips_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ObsidianBlack
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("جاري التحديث…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث النصائح الدورية الآن",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("تحديث الآن", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = StatusOptimal.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (cachedCount > 0) {
                            "$cachedCount نصيحة ذكية محفوظة (القديم يبقى ويتكرر)"
                        } else {
                            "5 نصائح جديدة كل 3 أيام (القديم يبقى ويتكرر)"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = StatusOptimal,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                if (!isInternetConnected) {
                    Surface(
                        color = StatusCaution.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "وضع دون اتصال",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = StatusCaution,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Surface(
                color = StatusCaution.copy(alpha = 0.10f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StatusCaution.copy(alpha = 0.42f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = StatusCaution,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "الملاحظات المتكررة من ملاك السيارة على السوشال ميديا تُضاف ضمن الصيانة للمساعدة الوقائية — أرجو التأكد والبحث للتأكيد.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 18.sp
                        ),
                        color = StatusCaution
                    )
                }
            }

            if (periodicTipsState is PeriodicTipsUiState.Error) {
                Surface(
                    color = StatusCritical.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = StatusCritical,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = periodicTipsState.messageAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = textColors.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

private fun categoryIcon(category: SmartAdviceCategory) = when (category) {
    SmartAdviceCategory.COMMUNITY_REPORTS -> Icons.Rounded.Groups
    SmartAdviceCategory.MAINTENANCE -> Icons.Rounded.Build
    SmartAdviceCategory.VEHICLE_CARE -> Icons.Rounded.Lightbulb
    SmartAdviceCategory.VEHICLE_SPECS_ISSUES -> Icons.Rounded.DirectionsCar
    SmartAdviceCategory.DRIVING_WEATHER -> Icons.Rounded.WbSunny
    SmartAdviceCategory.ALL -> Icons.AutoMirrored.Rounded.MenuBook
}

private fun categoryAccentColor(category: SmartAdviceCategory, defaultAccent: Color): Color = when (category) {
    SmartAdviceCategory.COMMUNITY_REPORTS -> StatusCaution
    SmartAdviceCategory.MAINTENANCE -> Color(0xFF38BDF8)
    SmartAdviceCategory.VEHICLE_CARE -> StatusOptimal
    SmartAdviceCategory.VEHICLE_SPECS_ISSUES -> defaultAccent
    SmartAdviceCategory.DRIVING_WEATHER -> StatusCaution
    SmartAdviceCategory.ALL -> defaultAccent
}
