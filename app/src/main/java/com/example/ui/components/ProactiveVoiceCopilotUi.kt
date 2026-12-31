package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot
import kotlin.math.roundToInt
import com.example.data.advisor.AdvisorActionType
import com.example.data.advisor.PendingAdvisorCallConfirmation
import com.example.data.advisor.ProactiveAdvisorAlert
import com.example.data.advisor.ProactiveAlertKind
import com.example.data.ai.AdvisorCommandUiState
import com.example.data.audio.VoiceRecognizerUiState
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

/**
 * Proactive "Expert Car Owner" alert card overlay shown cleanly on top of the cockpit HUD
 * for morning startup briefings, 6-hour weather shifts, thermal warnings, new DTCs, and rest alerts.
 */
@Composable
fun ProactiveAdvisorCardOverlay(
    alert: ProactiveAdvisorAlert?,
    settings: CockpitSettings,
    onSpeakAlert: (ProactiveAdvisorAlert) -> Unit,
    onExecuteAction: (ProactiveAdvisorAlert) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = alert != null,
        enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { -it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
        modifier = modifier
    ) {
        if (alert != null) {
            val accent = LocalCockpitAccent.current
            val textColors = LocalCockpitTextColors.current
            val highlight = when {
                alert.isUrgent -> StatusCritical
                alert.kind == ProactiveAlertKind.WEATHER_SHIFT -> StatusCaution
                alert.kind == ProactiveAlertKind.MORNING_BRIEFING -> accent.primary
                else -> accent.secondary
            }
            val glassColor = resolveHudGlassColor(
                style = settings.hudBackgroundStyle,
                accent = accent,
                alpha = (settings.hudBackgroundAlpha + 0.62f).coerceIn(0.82f, 0.96f)
            )
            val icon = when (alert.kind) {
                ProactiveAlertKind.MORNING_BRIEFING -> Icons.Rounded.WbSunny
                ProactiveAlertKind.WEATHER_SHIFT -> Icons.Rounded.Cloud
                ProactiveAlertKind.THERMAL_WARNING -> Icons.Rounded.WarningAmber
                ProactiveAlertKind.LOW_TIRE_PRESSURE -> Icons.Rounded.TireRepair
                ProactiveAlertKind.NEW_DTC_FAULT -> Icons.Rounded.Build
                ProactiveAlertKind.CONTINUOUS_DRIVING_REST -> Icons.Rounded.Coffee
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 660.dp)
                        .testTag("proactive_advisor_card"),
                    color = glassColor,
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 12.dp,
                    border = BorderStroke(1.5.dp, highlight.copy(alpha = 0.85f))
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        highlight.copy(alpha = 0.16f),
                                        Color.Transparent,
                                        ObsidianBlack.copy(alpha = 0.30f)
                                    )
                                )
                            )
                            .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(highlight.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = alert.kind.badgeAr,
                                    tint = highlight,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = alert.kind.badgeAr,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = highlight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = alert.titleAr,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = textColors.heading,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { onSpeakAlert(alert) },
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("proactive_advisor_speak_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "قراءة التنبيه صوتياً",
                                    tint = highlight
                                )
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("proactive_advisor_dismiss_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إغلاق توصية المستشار",
                                    tint = textColors.secondary
                                )
                            }
                        }

                        Text(
                            text = alert.bodyAr,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            color = textColors.primary,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onExecuteAction(alert) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = highlight,
                                    contentColor = if (alert.isUrgent) Color.White else ObsidianBlack
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("proactive_advisor_action_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = alert.suggestedActionLabelAr.ifBlank { "تنفيذ الاقتراح" },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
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
 * Floating Arabic Voice Co-Pilot microphone button on the main cockpit screen.
 * Tapping opens the Smart Advisor and immediately starts Arabic voice listening.
 */
@Composable
fun FloatingVoiceCopilotButton(
    voiceState: VoiceRecognizerUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val isListening = voiceState is VoiceRecognizerUiState.Listening
    val pulseScale = if (isListening) {
        val infiniteTransition = rememberInfiniteTransition(label = "voice_mic_pulse")
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "voice_mic_scale"
        ).value
    } else {
        1f
    }
    val ringColor = if (isListening) StatusCritical else accent.primary

    Box(
        modifier = modifier.size(60.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(ringColor.copy(alpha = if (isListening) 0.28f else 0.14f))
        )
        Surface(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag("floating_voice_copilot_button"),
            shape = CircleShape,
            color = ObsidianBlack.copy(alpha = 0.86f),
            shadowElevation = 10.dp,
            border = BorderStroke(1.6.dp, ringColor.copy(alpha = 0.92f))
        ) {
            Box(
                modifier = Modifier.background(
                    Brush.radialGradient(
                        colors = listOf(
                            ringColor.copy(alpha = 0.26f),
                            Color.Transparent
                        )
                    )
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isListening) "إيقاف الاستماع الصوتي" else "تحدث مع مستشار السيارة الذكي",
                    tint = ringColor,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}

/**
 * Full-screen non-blocking overlay that lets the user freely drag the floating Smart Advisor
 * mic button anywhere on screen by finger, clamps it safely within bounds, and persists its
 * normalized (xFrac, yFrac) position while keeping single-tap activation instant.
 */
@Composable
fun DraggableFloatingVoiceCopilotOverlay(
    visible: Boolean,
    voiceState: VoiceRecognizerUiState,
    savedXFrac: Float?,
    savedYFrac: Float?,
    onCommitPosition: (Float, Float) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    val parentIsRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentOnCommit by rememberUpdatedState(onCommitPosition)

    // Force LTR coordinate space on BoxWithConstraints itself so Alignment.TopStart is physical (0,0)
    // and IntOffset(topLeftX, topLeftY) + finger drag deltas align 1:1 without RTL double-offsetting.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.TopStart
        ) {
            val density = LocalDensity.current
            val maxWpx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val maxHpx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val buttonSizeDp = 60.dp
            val buttonSizePx = with(density) { buttonSizeDp.toPx() }
            val halfBtnPx = buttonSizePx / 2f
            val safeEdgePx = with(density) { 8.dp.toPx() }
            val defaultStartPx = with(density) { 14.dp.toPx() }
            val defaultBottomPx = with(density) { 86.dp.toPx() }

            val minCenterX = (halfBtnPx + safeEdgePx).coerceAtMost(maxWpx / 2f)
            val maxCenterX = (maxWpx - halfBtnPx - safeEdgePx).coerceAtLeast(minCenterX)
            val minCenterY = (halfBtnPx + safeEdgePx).coerceAtMost(maxHpx / 2f)
            val maxCenterY = (maxHpx - halfBtnPx - safeEdgePx).coerceAtLeast(minCenterY)

            val defaultCenterX = if (parentIsRtl) {
                (maxWpx - defaultStartPx - halfBtnPx).coerceIn(minCenterX, maxCenterX)
            } else {
                (defaultStartPx + halfBtnPx).coerceIn(minCenterX, maxCenterX)
            }
            val defaultCenterY = (maxHpx - defaultBottomPx - halfBtnPx).coerceIn(minCenterY, maxCenterY)

            val resolvedXFrac = savedXFrac ?: (defaultCenterX / maxWpx)
            val resolvedYFrac = savedYFrac ?: (defaultCenterY / maxHpx)

            var liveXFrac by remember(savedXFrac, if (savedXFrac == null) maxWpx else 0f) {
                mutableFloatStateOf(resolvedXFrac)
            }
            var liveYFrac by remember(savedYFrac, if (savedYFrac == null) maxHpx else 0f) {
                mutableFloatStateOf(resolvedYFrac)
            }
            var isDragging by remember { mutableStateOf(false) }

            val centerXpx = (liveXFrac * maxWpx).coerceIn(minCenterX, maxCenterX)
            val centerYpx = (liveYFrac * maxHpx).coerceIn(minCenterY, maxCenterY)
            val topLeftX = (centerXpx - halfBtnPx).roundToInt()
            val topLeftY = (centerYpx - halfBtnPx).roundToInt()

            val dragScale by animateFloatAsState(
                targetValue = if (isDragging) 1.12f else 1f,
                animationSpec = tween(durationMillis = 120),
                label = "floating_advisor_drag_scale"
            )

            Box(
                modifier = Modifier
                    .offset { IntOffset(topLeftX, topLeftY) }
            ) {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    FloatingVoiceCopilotButton(
                        voiceState = voiceState,
                        onClick = onClick,
                        modifier = Modifier
                            .scale(dragScale)
                            .pointerInput(maxWpx, maxHpx) {
                                val touchSlop = viewConfiguration.touchSlop
                                awaitEachGesture {
                                    val down = awaitFirstDown(
                                        requireUnconsumed = false,
                                        pass = PointerEventPass.Initial
                                    )
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    var draggingStarted = false
                                    try {
                                        do {
                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                            val activeChange = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull { it.pressed }
                                            if (activeChange != null && activeChange.pressed) {
                                                val delta = activeChange.positionChange()
                                                if (!draggingStarted) {
                                                    totalDx += delta.x
                                                    totalDy += delta.y
                                                    if (hypot(totalDx, totalDy) > touchSlop) {
                                                        draggingStarted = true
                                                        isDragging = true
                                                        val nextX = (liveXFrac * maxWpx + totalDx)
                                                            .coerceIn(minCenterX, maxCenterX)
                                                        val nextY = (liveYFrac * maxHpx + totalDy)
                                                            .coerceIn(minCenterY, maxCenterY)
                                                        liveXFrac = nextX / maxWpx
                                                        liveYFrac = nextY / maxHpx
                                                        activeChange.consume()
                                                    }
                                                } else {
                                                    if (delta != Offset.Zero) {
                                                        val nextX = (liveXFrac * maxWpx + delta.x)
                                                            .coerceIn(minCenterX, maxCenterX)
                                                        val nextY = (liveYFrac * maxHpx + delta.y)
                                                            .coerceIn(minCenterY, maxCenterY)
                                                        liveXFrac = nextX / maxWpx
                                                        liveYFrac = nextY / maxHpx
                                                    }
                                                    activeChange.consume()
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })
                                    } finally {
                                        if (draggingStarted) {
                                            isDragging = false
                                            val finalX = (liveXFrac * maxWpx).coerceIn(minCenterX, maxCenterX) / maxWpx
                                            val finalY = (liveYFrac * maxHpx).coerceIn(minCenterY, maxCenterY) / maxHpx
                                            currentOnCommit(finalX, finalY)
                                        }
                                    }
                                }
                            }
                    )
                }
            }
        }
    }
}

private data class QuickCopilotChip(
    val id: String,
    val labelAr: String,
    val icon: ImageVector,
    val onTrigger: () -> Unit
)

/**
 * Hands-Free Co-Pilot Command Center displayed prominently inside SmartVehicleLibraryDialog:
 * - Arabic SpeechRecognizer mic button + live partial transcript
 * - Voice reply TTS mute/unmute toggle
 * - 6 one-tap quick commands («تقرير السيارة الآن»، «توقعات الجو»، «افحص OBD»، «أقرب محطة»، «أقرب بنشر»، «شغّل وضع البر»)
 * - Structured JSON reply + execution badge + safe 1-tap Call Confirmation bar
 */
@Composable
fun HandsFreeCopilotCommandCard(
    isInternetConnected: Boolean,
    voiceReplyEnabled: Boolean,
    voiceState: VoiceRecognizerUiState,
    commandState: AdvisorCommandUiState,
    pendingCallConfirmation: PendingAdvisorCallConfirmation?,
    onToggleVoiceReply: (Boolean) -> Unit,
    onStartVoiceListening: () -> Unit,
    onStopVoiceListening: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onTriggerVehicleReportNow: () -> Unit,
    onTriggerWeatherForecastNow: () -> Unit,
    onExecuteQuickAction: (AdvisorActionType, Map<String, String>, String) -> Unit,
    onOpenWebSearchExternal: (String) -> Unit,
    onConfirmPendingCall: (PendingAdvisorCallConfirmation) -> Unit,
    onDismissPendingCall: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    var commandInput by rememberSaveable { mutableStateOf("") }
    val isListening = voiceState is VoiceRecognizerUiState.Listening
    val isBusy = commandState is AdvisorCommandUiState.Loading || commandState is AdvisorCommandUiState.Streaming

    val quickChips = listOf(
        QuickCopilotChip(
            id = "report_now",
            labelAr = "تقرير السيارة الآن",
            icon = Icons.Rounded.DirectionsCar,
            onTrigger = onTriggerVehicleReportNow
        ),
        QuickCopilotChip(
            id = "weather_6h",
            labelAr = "توقعات الجو",
            icon = Icons.Rounded.Cloud,
            onTrigger = onTriggerWeatherForecastNow
        ),
        QuickCopilotChip(
            id = "obd_scan",
            labelAr = "افحص OBD",
            icon = Icons.Rounded.Build,
            onTrigger = {
                onExecuteQuickAction(
                    AdvisorActionType.RUN_OBD_SCAN,
                    emptyMap(),
                    "جاري فتح فاحص أعطال OBD2 الآن."
                )
            }
        ),
        QuickCopilotChip(
            id = "nearest_gas",
            labelAr = "أقرب محطة",
            icon = Icons.Rounded.LocalGasStation,
            onTrigger = {
                onExecuteQuickAction(
                    AdvisorActionType.NAVIGATE_MAPS,
                    mapOf("query" to "أقرب محطة بنزين"),
                    "جاري توجيهك لأقرب محطة بنزين عبر الخرائط."
                )
            }
        ),
        QuickCopilotChip(
            id = "nearest_tire",
            labelAr = "أقرب بنشر",
            icon = Icons.Rounded.TireRepair,
            onTrigger = {
                onExecuteQuickAction(
                    AdvisorActionType.NAVIGATE_MAPS,
                    mapOf("query" to "أقرب بنشر كفرات"),
                    "جاري البحث عن أقرب بنشر كفرات وتوجيهك إليه."
                )
            }
        ),
        QuickCopilotChip(
            id = "open_offroad",
            labelAr = "شغّل وضع البر",
            icon = Icons.Rounded.Explore,
            onTrigger = {
                onExecuteQuickAction(
                    AdvisorActionType.OPEN_OFFROAD,
                    emptyMap(),
                    "أبشر، تم تشغيل وضع البر والدفع الرباعي."
                )
            }
        )
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("copilot_command_center_card"),
        color = CockpitCard,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.4.dp,
            color = if (isListening) StatusCritical.copy(alpha = 0.85f) else accent.primary.copy(alpha = 0.72f)
        )
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.primary.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Header row: Co-Pilot title + TTS Mute toggle + Mic action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.primary.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SmartToy,
                            contentDescription = null,
                            tint = accent.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "المساعد الصوتي الخبير (Co-Pilot)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = textColors.heading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isInternetConnected) {
                                "أوامر صوتية وتنفيذ فوري داخل وخارج التطبيق"
                            } else {
                                "وضع دون اتصال — أوامر السيارة السريعة متاحة"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = textColors.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { onToggleVoiceReply(!voiceReplyEnabled) },
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("copilot_tts_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (voiceReplyEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = if (voiceReplyEnabled) "كتم الرد الصوتي" else "تفعيل الرد الصوتي",
                            tint = if (voiceReplyEnabled) StatusOptimal else textColors.secondary
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (isListening) onStopVoiceListening() else onStartVoiceListening()
                            }
                            .testTag("copilot_mic_button"),
                        color = if (isListening) StatusCritical else accent.primary,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (isListening) "إيقاف الاستماع" else "تحدث الآن",
                                tint = if (isListening) Color.White else ObsidianBlack,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isListening) "يستمع…" else "تحدث الآن",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (isListening) Color.White else ObsidianBlack
                            )
                        }
                    }
                }
            }

            // Live SpeechRecognizer feedback bar
            when (voiceState) {
                is VoiceRecognizerUiState.Listening -> {
                    Surface(
                        color = StatusCritical.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("copilot_voice_listening_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = StatusCritical,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = voiceState.partialText.ifBlank { "تحدث بأمرك الآن… (مثال: ودني أقرب محطة، شغّل وضع البر، وش حالة سيارتي)" },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = textColors.heading,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                is VoiceRecognizerUiState.Processing -> {
                    Text(
                        text = "تم التقاط الأمر: «${voiceState.recognizedText}»",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent.primary
                    )
                }
                is VoiceRecognizerUiState.Error -> {
                    Surface(
                        color = StatusCaution.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatusCaution.copy(alpha = 0.50f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MicOff,
                                contentDescription = null,
                                tint = StatusCaution,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = voiceState.messageAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColors.primary
                            )
                        }
                    }
                }
                is VoiceRecognizerUiState.Idle -> Unit
            }

            // One-tap Quick Command Chips (exact 6 requested shortcuts)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { chip ->
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isBusy) { chip.onTrigger() }
                            .testTag("copilot_quick_${chip.id}"),
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = chip.icon,
                                contentDescription = null,
                                tint = accent.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = chip.labelAr,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = textColors.heading
                            )
                        }
                    }
                }
            }

            // Direct Text / Command input row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    singleLine = true,
                    label = { Text("اطلب أمراً أو اسأل أي سؤال (مثال: ودني أقرب ورشة، شغّل القرآن، اتصل على…)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent.primary,
                        unfocusedBorderColor = CockpitOutline,
                        focusedTextColor = textColors.primary,
                        unfocusedTextColor = textColors.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copilot_command_input")
                )

                Button(
                    onClick = {
                        val trimmed = commandInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onSubmitCommand(trimmed)
                            commandInput = ""
                        }
                    },
                    enabled = !isBusy && commandInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = ObsidianBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("copilot_send_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ObsidianBlack
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "تنفيذ الأمر",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Safe quick confirmation bar for CALL_CONTACT before placing any phone call
            if (pendingCallConfirmation != null) {
                Surface(
                    color = StatusOptimal.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.3.dp, StatusOptimal.copy(alpha = 0.72f)),
                    modifier = Modifier.testTag("copilot_call_confirmation_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = StatusOptimal,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تأكيد الاتصال: ${pendingCallConfirmation.displayName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = textColors.heading
                            )
                            Text(
                                text = pendingCallConfirmation.phoneNumber,
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusOptimal
                            )
                        }
                        Button(
                            onClick = { onConfirmPendingCall(pendingCallConfirmation) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusOptimal,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("copilot_confirm_call_button")
                        ) {
                            Text("اتصال الآن", fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = onDismissPendingCall,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("copilot_cancel_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إلغاء الاتصال",
                                tint = textColors.secondary
                            )
                        }
                    }
                }
            }

            // Structured Co-Pilot Response Output
            when (commandState) {
                is AdvisorCommandUiState.Idle -> Unit
                is AdvisorCommandUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent.primary)
                        Text(
                            text = "جاري معالجة الأمر وتجهيز الرد…",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent.primary
                        )
                    }
                }
                is AdvisorCommandUiState.Streaming -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent.primary)
                        Text(
                            text = "المساعد يجهّز الرد والإجراء (${commandState.partialChars} حرف)…",
                            style = MaterialTheme.typography.labelMedium,
                            color = textColors.primary
                        )
                    }
                }
                is AdvisorCommandUiState.Success -> {
                    val resp = commandState.response
                    Surface(
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, StatusOptimal.copy(alpha = 0.58f)),
                        modifier = Modifier.testTag("copilot_response_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = StatusOptimal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = commandState.actionStatusAr.ifBlank { "رد المستشار الخبير" },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = StatusOptimal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onSpeakText(resp.replyAr) },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("copilot_replay_tts_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "إعادة قراءة الرد صوتياً",
                                        tint = accent.primary
                                    )
                                }
                            }

                            Text(
                                text = resp.replyAr,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = textColors.heading
                            )

                            val searchQuery = resp.actionParams["query"]
                            if (resp.actionType == AdvisorActionType.WEB_SEARCH && !searchQuery.isNullOrBlank()) {
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenWebSearchExternal(searchQuery) }
                                        .testTag("copilot_open_web_search_button"),
                                    color = accent.primary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = accent.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "فتح نتائج البحث في المتصفح: $searchQuery",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = accent.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is AdvisorCommandUiState.Error -> {
                    Surface(
                        color = StatusCritical.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.58f))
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
                                text = commandState.messageAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColors.primary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val retry = commandInput.trim()
                                    if (retry.isNotEmpty()) onSubmitCommand(retry)
                                },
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
