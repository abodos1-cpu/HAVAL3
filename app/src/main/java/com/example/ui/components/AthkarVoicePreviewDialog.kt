package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.advisor.AthkarKind
import com.example.data.audio.AthkarSpeechScripts
import com.example.data.audio.AthkarVoicePersona
import com.example.data.audio.AthkarVoicePreviewState
import com.example.data.preferences.CockpitSettings
import com.example.data.preferences.resolveHudGlassColor
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal

@Composable
fun AthkarVoicePreviewDialog(
    settings: CockpitSettings,
    previewState: AthkarVoicePreviewState,
    onSelectSampleKind: (AthkarKind) -> Unit,
    onPreviewVoice: (AthkarVoicePersona, AthkarKind) -> Unit,
    onStopPreview: () -> Unit,
    onConfirmVoice: (AthkarVoicePersona) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val savedPersona = AthkarVoicePersona.fromId(settings.selectedAthkarVoiceId)
    var stagedVoiceId by rememberSaveable(savedPersona.id) { mutableStateOf(savedPersona.id) }
    val stagedPersona = AthkarVoicePersona.fromId(stagedVoiceId)

    val dialogGlass = resolveHudGlassColor(
        style = settings.hudBackgroundStyle,
        accent = accent,
        alpha = (settings.hudBackgroundAlpha + 0.62f).coerceIn(0.86f, 0.97f)
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 820.dp)
                    .heightIn(max = 650.dp)
                    .testTag("athkar_voice_preview_dialog"),
                color = dialogGlass,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.3.dp, StatusOptimal.copy(alpha = 0.68f))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(StatusOptimal.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = StatusOptimal,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "معاينة واختيار صوت الأذكار",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = textColors.heading
                            )
                            Text(
                                text = "أصوات رجالية عربية بشرية هادئة وعميقة — استمع للمقطع واختر الصوت الأنسب ثم اضغط اعتماد",
                                style = MaterialTheme.typography.bodySmall,
                                color = textColors.secondary
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("athkar_voice_close_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق نافذة الأصوات",
                                tint = textColors.primary
                            )
                        }
                    }

                    HorizontalDivider(color = CockpitOutline.copy(alpha = 0.6f))

                    // Sample Dhikr selector + current vowelled script preview
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "اختر الذكر الذي تريد سماعه في المعاينة:",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = accent.primary
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(AthkarKind.entries, key = { it.id }) { kind ->
                                val isSelected = previewState.selectedSampleKind == kind
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectSampleKind(kind) }
                                        .testTag("athkar_sample_chip_${kind.id}"),
                                    color = if (isSelected) StatusOptimal.copy(alpha = 0.22f) else CockpitCard,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (isSelected) 1.4.dp else 1.dp,
                                        color = if (isSelected) StatusOptimal else CockpitOutline
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = kind.labelAr,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) StatusOptimal else textColors.primary
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = CockpitCard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CockpitOutline.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = AthkarSpeechScripts.vowelledScriptFor(previewState.selectedSampleKind),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = textColors.heading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }

                        if (!previewState.errorMessageAr.isNullOrBlank()) {
                            Surface(
                                color = StatusCritical.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = StatusCritical,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = previewState.errorMessageAr,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = StatusCritical,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        if (!previewState.precacheStatusAr.isNullOrBlank()) {
                            Surface(
                                color = StatusOptimal.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StatusOptimal.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (previewState.isPrecachingAll) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = StatusOptimal
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDone,
                                            contentDescription = null,
                                            tint = StatusOptimal,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Text(
                                        text = previewState.precacheStatusAr,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = StatusOptimal
                                    )
                                }
                            }
                        }
                    }

                    // Voice Persona List
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(AthkarVoicePersona.entries, key = { it.id }) { persona ->
                            val isStaged = stagedVoiceId == persona.id
                            val isSavedCurrent = savedPersona.id == persona.id
                            val isThisLoading = previewState.isLoadingAudio && previewState.previewingVoiceId == persona.id
                            val isThisPlaying = previewState.isPlayingAudio && previewState.previewingVoiceId == persona.id
                            val isCachedForSample = previewState.cachedVoiceIds.contains(persona.id)

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { stagedVoiceId = persona.id }
                                    .testTag("athkar_voice_card_${persona.id}"),
                                color = if (isStaged) CockpitCardElevated else CockpitCard,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(
                                    width = if (isStaged) 1.7.dp else 1.dp,
                                    color = when {
                                        isThisPlaying -> StatusOptimal
                                        isStaged -> accent.primary
                                        else -> CockpitOutline
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isStaged) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.RadioButtonUnchecked
                                        },
                                        contentDescription = if (isStaged) "محدد" else "غير محدد",
                                        tint = if (isStaged) accent.primary else textColors.secondary,
                                        modifier = Modifier.size(24.dp)
                                    )

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = persona.titleAr,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = textColors.heading,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Text(
                                            text = persona.subtitleAr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textColors.secondary
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = accent.primary.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = persona.badgeAr,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = accent.primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            if (isSavedCurrent) {
                                                Surface(
                                                    color = StatusOptimal.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = "معتمد حالياً ✓",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = StatusOptimal,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            if (isCachedForSample) {
                                                Surface(
                                                    color = CockpitCard,
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(0.8.dp, CockpitOutline)
                                                ) {
                                                    Text(
                                                        text = "جاهز بدون إنترنت",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = textColors.secondary,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Preview / Stop button (guaranteed >= 48.dp touch target)
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                stagedVoiceId = persona.id
                                                if (isThisPlaying || isThisLoading) {
                                                    onStopPreview()
                                                } else {
                                                    onPreviewVoice(persona, previewState.selectedSampleKind)
                                                }
                                            }
                                            .testTag("athkar_voice_preview_${persona.id}"),
                                        color = if (isThisPlaying) {
                                            StatusCritical.copy(alpha = 0.18f)
                                        } else {
                                            StatusOptimal.copy(alpha = 0.18f)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.1.dp,
                                            if (isThisPlaying) StatusCritical.copy(alpha = 0.65f)
                                            else StatusOptimal.copy(alpha = 0.65f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            when {
                                                isThisLoading -> {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp,
                                                        color = StatusOptimal
                                                    )
                                                    Text(
                                                        text = "تحميل…",
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = StatusOptimal
                                                    )
                                                }
                                                isThisPlaying -> {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Stop,
                                                        contentDescription = "إيقاف المعاينة",
                                                        tint = StatusCritical,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = "إيقاف",
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = StatusCritical
                                                    )
                                                }
                                                else -> {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PlayArrow,
                                                        contentDescription = "معاينة صوت ${persona.titleAr}",
                                                        tint = StatusOptimal,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = "معاينة",
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = StatusOptimal
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(6.dp)) }
                    }

                    HorizontalDivider(color = CockpitOutline.copy(alpha = 0.6f))

                    // Bottom Action Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onConfirmVoice(stagedPersona) },
                            enabled = !previewState.isPrecachingAll,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusOptimal,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("athkar_voice_confirm_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "اعتماد (${stagedPersona.titleAr.substringBefore(" (")}) وتجهيز الأذكار",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onDismiss)
                                .testTag("athkar_voice_close_button"),
                            color = CockpitCard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CockpitOutline)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "إغلاق",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = textColors.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
