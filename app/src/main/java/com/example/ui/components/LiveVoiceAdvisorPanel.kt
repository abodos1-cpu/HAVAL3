package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.FastChatMessage
import com.example.data.audio.HandsFreeVoiceMode
import com.example.data.audio.HandsFreeVoiceUiState
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal

private val LIVE_VOICE_STARTER_PROMPTS = listOf(
    "كم حرارة المكينة والقير؟",
    "متى الصلاة الجاية؟",
    "كيف الجو الآن؟",
    "افتح الخريطة",
    "شغّل إذاعة القرآن",
    "غيّر الثيم للعلا"
)

/**
 * Compact, high-contrast status indicator displayed in TopStatusBar whenever
 * hands-free wake-word standby ("يا مساعد") or an active voice session is running.
 */
@Composable
fun TopBarHandsFreeVoicePill(
    handsFreeState: HandsFreeVoiceUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!handsFreeState.showTopBarIndicator) return
    val accent = LocalCockpitAccent.current
    val pulseTransition = rememberInfiniteTransition(label = "top_voice_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "top_voice_pulse_scale"
    )

    val (dotColor, borderColor, labelAr) = when (handsFreeState.mode) {
        HandsFreeVoiceMode.ACTIVE_COMMAND -> Triple(
            Color(0xFF38BDF8),
            Color(0xFF38BDF8).copy(alpha = 0.85f),
            "أسمعك…"
        )
        HandsFreeVoiceMode.FOLLOW_UP -> Triple(
            StatusOptimal,
            StatusOptimal.copy(alpha = 0.85f),
            if (handsFreeState.followUpSecondsLeft > 0) "متابعة ${handsFreeState.followUpSecondsLeft}ث" else "متابعة"
        )
        HandsFreeVoiceMode.WAKING -> Triple(
            accent.primary,
            accent.primary.copy(alpha = 0.90f),
            "هلا، آمرني"
        )
        HandsFreeVoiceMode.SPEAKING -> Triple(
            StatusCaution,
            StatusCaution.copy(alpha = 0.85f),
            "يتحدث…"
        )
        HandsFreeVoiceMode.PAUSED_FOR_CALL -> Triple(
            Color(0xFF94A3B8),
            Color(0xFF94A3B8).copy(alpha = 0.55f),
            "مكالمة"
        )
        HandsFreeVoiceMode.WAKE_STANDBY -> Triple(
            StatusOptimal,
            StatusOptimal.copy(alpha = 0.65f),
            "يا مساعد"
        )
        else -> Triple(
            accent.primary,
            accent.primary.copy(alpha = 0.55f),
            "يا مساعد"
        )
    }

    val isPulsing = handsFreeState.isListeningMic ||
        handsFreeState.mode == HandsFreeVoiceMode.SPEAKING ||
        handsFreeState.mode == HandsFreeVoiceMode.WAKING

    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("top_bar_voice_indicator"),
        color = ObsidianBlack.copy(alpha = 0.68f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .scale(if (isPulsing) pulseScale else 1f)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Icon(
                imageVector = if (handsFreeState.mode == HandsFreeVoiceMode.SPEAKING) {
                    Icons.Rounded.GraphicEq
                } else {
                    Icons.Rounded.Mic
                },
                contentDescription = "حالة المساعد الصوتي",
                tint = dotColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = labelAr,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Full-featured "المساعد الصوتي المباشر" tab inside SmartVehicleLibraryDialog:
 * - Instant Saudi-dialect streaming conversation (last 10 messages memory)
 * - Local fast-path (<0.1s) + Firebase AI Function Calling execution badges
 * - Hands-free Wake Word toggle ("الاستماع التلقائي — قل: يا مساعد")
 * - Large automotive Mic button with live transcript & 6s follow-up countdown
 * - Clear conversation button & text input fallback
 */
@Composable
fun LiveVoiceAdvisorChatTab(
    messages: List<FastChatMessage>,
    isStreaming: Boolean,
    isInternetConnected: Boolean,
    voiceReplyEnabled: Boolean,
    wakeWordEnabled: Boolean,
    handsFreeState: HandsFreeVoiceUiState,
    onToggleVoiceReply: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onClearChat: () -> Unit,
    lastVoiceStatusAr: String = "",
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val listState = rememberLazyListState()
    var inputText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(messages.size, messages.lastOrNull()?.textAr?.length) {
        if (messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "live_mic_pulse")
    val micPulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_mic_scale"
    )

    val isMicActive = handsFreeState.mode == HandsFreeVoiceMode.ACTIVE_COMMAND ||
        handsFreeState.mode == HandsFreeVoiceMode.FOLLOW_UP ||
        handsFreeState.mode == HandsFreeVoiceMode.WAKING

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Controls Header Strip: Wake Word Toggle + Voice Reply + Clear Chat
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ObsidianBlack.copy(alpha = 0.45f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                1.dp,
                if (wakeWordEnabled) StatusOptimal.copy(alpha = 0.65f) else accent.primary.copy(alpha = 0.35f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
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
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (wakeWordEnabled) StatusOptimal.copy(alpha = 0.22f)
                                else accent.primary.copy(alpha = 0.16f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Hearing,
                            contentDescription = "الاستماع التلقائي يا مساعد",
                            tint = if (wakeWordEnabled) StatusOptimal else accent.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الاستماع التلقائي (يا مساعد)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = textColors.heading,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (handsFreeState.statusLabelAr.isNotBlank()) {
                                handsFreeState.statusLabelAr
                            } else {
                                "قل «يا مساعد» أو «يا خوي» للتحدث بدون لمس الشاشة"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (wakeWordEnabled) StatusOptimal else textColors.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Switch(
                        checked = wakeWordEnabled,
                        onCheckedChange = onToggleWakeWord,
                        modifier = Modifier.testTag("wake_word_toggle_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = StatusOptimal
                        )
                    )

                    IconButton(
                        onClick = { onToggleVoiceReply(!voiceReplyEnabled) },
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("live_voice_reply_toggle")
                    ) {
                        Icon(
                            imageVector = if (voiceReplyEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = if (voiceReplyEnabled) "كتم صوت الردود" else "تفعيل صوت الردود",
                            tint = if (voiceReplyEnabled) accent.primary else textColors.secondary
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onClearChat)
                            .testTag("clear_fast_chat_button"),
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "مسح المحادثة",
                                tint = textColors.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "مسح المحادثة",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = textColors.primary
                            )
                        }
                    }
                }
            }
        }

        // 1b. Subtle Gemini TTS diagnostic alert (shown only when Gemini voice synthesis fails)
        val hasVoiceError = voiceReplyEnabled &&
            (lastVoiceStatusAr.startsWith("خطأ") ||
                lastVoiceStatusAr.contains("لا يوجد اتصال") ||
                lastVoiceStatusAr.contains("انتهت الحصة"))
        if (hasVoiceError) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_advisor_voice_error_banner"),
                color = StatusCritical.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.48f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "تنبيه صوت المستشار",
                        tint = StatusCritical,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = lastVoiceStatusAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = textColors.heading,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Live Voice Capture / Error Banner (when listening, following up, or error)
        if (isMicActive || handsFreeState.mode == HandsFreeVoiceMode.SPEAKING || handsFreeState.errorMessageAr.isNotBlank()) {
            val isError = handsFreeState.errorMessageAr.isNotBlank() && !isMicActive
            val bannerAccent = when {
                isError -> StatusCritical
                handsFreeState.mode == HandsFreeVoiceMode.FOLLOW_UP -> StatusOptimal
                handsFreeState.mode == HandsFreeVoiceMode.SPEAKING -> StatusCaution
                else -> Color(0xFF38BDF8)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = bannerAccent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (handsFreeState.mode == HandsFreeVoiceMode.SPEAKING) {
                                Icons.Rounded.GraphicEq
                            } else {
                                Icons.Rounded.Mic
                            },
                            contentDescription = null,
                            tint = bannerAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = when {
                                isError -> handsFreeState.errorMessageAr
                                handsFreeState.partialText.isNotBlank() -> "«${handsFreeState.partialText}»"
                                handsFreeState.mode == HandsFreeVoiceMode.FOLLOW_UP ->
                                    "${handsFreeState.statusLabelAr} قل سؤالك أو قل «خلاص»"
                                else -> handsFreeState.statusLabelAr.ifBlank { "أسمعك الآن…" }
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = textColors.heading,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isMicActive || handsFreeState.mode == HandsFreeVoiceMode.SPEAKING) {
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onStopListening)
                                .testTag("live_voice_stop_session_button"),
                            color = StatusCritical.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "إيقاف",
                                    tint = StatusCritical,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "إيقاف",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = StatusCritical
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Scrolling Live Chat Transcript (or Saudi welcome + quick suggestions)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(accent.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "المساعد الصوتي المباشر",
                            tint = accent.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "هلا بك يا راعي الهافال! آمرني أو سولف معي",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = textColors.heading
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isInternetConnected) {
                            "رد فوري بلهجة سعودية + تنفيذ مباشر لأوامر السيارة والخرائط والقرآن والثيمات"
                        } else {
                            "بدون إنترنت: أقدر أنفذ أوامر السيارة والعدادات والقرآن والخرائط فوراً"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = textColors.secondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LIVE_VOICE_STARTER_PROMPTS.forEachIndexed { idx, prompt ->
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSendMessage(prompt) }
                                    .testTag("live_voice_suggestion_$idx"),
                                color = accent.primarySoft,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = accent.primary
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("live_voice_chat_list"),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        FastChatBubbleRow(
                            message = msg,
                            onSpeakText = onSpeakText
                        )
                    }
                }
            }
        }

        // 4. Bottom Interactive Dock: Big Automotive Mic Button + Text Input + Send
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .size(56.dp)
                    .scale(if (isMicActive) micPulseScale else 1f)
                    .clip(CircleShape)
                    .clickable {
                        if (isMicActive || handsFreeState.mode == HandsFreeVoiceMode.SPEAKING) {
                            onStopListening()
                        } else {
                            onStartListening()
                        }
                    }
                    .testTag("live_voice_mic_button"),
                color = when {
                    isMicActive -> StatusCritical
                    handsFreeState.mode == HandsFreeVoiceMode.SPEAKING -> StatusCaution
                    else -> accent.primary
                },
                shape = CircleShape,
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isMicActive || handsFreeState.mode == HandsFreeVoiceMode.SPEAKING) {
                            Icons.Rounded.Stop
                        } else {
                            Icons.Rounded.Mic
                        },
                        contentDescription = if (isMicActive) "إيقاف الاستماع" else "تحدث مع المساعد",
                        tint = ObsidianBlack,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("live_voice_text_input"),
                placeholder = {
                    Text(
                        text = "اكتب سؤالك أو أمرك هنا…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColors.secondary
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty() && !isStreaming) {
                            onSendMessage(trimmed)
                            inputText = ""
                        }
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent.primary,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                    focusedTextColor = textColors.heading,
                    unfocusedTextColor = textColors.heading,
                    focusedContainerColor = ObsidianBlack.copy(alpha = 0.48f),
                    unfocusedContainerColor = ObsidianBlack.copy(alpha = 0.38f)
                )
            )

            Surface(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = inputText.isNotBlank() && !isStreaming) {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendMessage(trimmed)
                            inputText = ""
                        }
                    }
                    .testTag("live_voice_send_button"),
                color = if (inputText.isNotBlank() && !isStreaming) accent.primary else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isStreaming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = accent.primary,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "إرسال",
                            tint = if (inputText.isNotBlank()) ObsidianBlack else textColors.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FastChatBubbleRow(
    message: FastChatMessage,
    onSpeakText: (String) -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 580.dp),
            color = if (message.isUser) {
                accent.primary.copy(alpha = 0.22f)
            } else {
                ObsidianBlack.copy(alpha = 0.62f)
            },
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 4.dp else 18.dp,
                bottomEnd = if (message.isUser) 18.dp else 4.dp
            ),
            border = BorderStroke(
                1.dp,
                if (message.isUser) accent.primary.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f)
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!message.isUser && (message.actionBadgeAr.isNotBlank() || message.isLocalFastPath)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (message.actionBadgeAr.isNotBlank()) {
                            Surface(
                                color = StatusOptimal.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.8.dp, StatusOptimal.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = message.actionBadgeAr,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = StatusOptimal,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (message.isLocalFastPath) {
                            Text(
                                text = "⚡ فوري",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent.primary
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (message.textAr.isBlank() && message.isStreaming) {
                            "جاري الرد…"
                        } else {
                            message.textAr
                        },
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (message.isUser) FontWeight.Bold else FontWeight.Medium,
                            lineHeight = 24.sp
                        ),
                        color = textColors.heading,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (!message.isUser && !message.isStreaming && message.textAr.isNotBlank()) {
                        IconButton(
                            onClick = { onSpeakText(message.textAr) },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "إعادة النطق",
                                tint = accent.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
