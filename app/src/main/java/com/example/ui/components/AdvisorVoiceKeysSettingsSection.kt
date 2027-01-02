package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.audio.AdvisorVoiceOption
import com.example.data.audio.GeminiKeyPoolStatus
import com.example.data.audio.GeminiMultiKeyTtsEngine
import com.example.ui.theme.CockpitCard
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal

/**
 * Smart Advisor Voice & Multi-Key Rotation settings panel:
 * - Voice selection (`Puck` default, `Orus`, `Charon`, `Fenrir`)
 * - 4 masked local SharedPreferences API key inputs (zero hardcoded keys in APK)
 * - Active key count & currently active key/model summary line
 * - "اختبار الصوت الآن" button with real-time playback/diagnostic status
 */
@Composable
fun AdvisorVoiceKeysSettingsSection(
    selectedVoiceName: String,
    keyPoolStatus: GeminiKeyPoolStatus,
    lastVoiceStatusAr: String,
    onSelectVoice: (String) -> Unit,
    onSaveApiKeys: (List<String>) -> Unit,
    onTestVoiceNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val context = LocalContext.current
    val activeVoiceOption = AdvisorVoiceOption.fromName(selectedVoiceName)

    val keyDrafts = remember {
        mutableStateListOf("", "", "", "")
    }
    val keyRevealed = remember {
        mutableStateListOf(false, false, false, false)
    }

    LaunchedEffect(keyPoolStatus.slots) {
        for (i in 0 until GeminiMultiKeyTtsEngine.MAX_KEY_SLOTS) {
            val saved = keyPoolStatus.slots.getOrElse(i) { "" }
            if (keyDrafts[i] != saved) {
                keyDrafts[i] = saved
            }
        }
    }

    val hasUnsavedKeyChanges = (0 until GeminiMultiKeyTtsEngine.MAX_KEY_SLOTS).any { idx ->
        keyDrafts[idx].trim() != keyPoolStatus.slots.getOrElse(idx) { "" }.trim()
    }

    Surface(
        color = CockpitCardElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Voice Picker (Puck, Orus, Charon, Fenrir)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "نبرة صوت المستشار (لهجة سعودية نجدية)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = textColors.heading
                )
                Text(
                    text = "اختر الصوت المفضل بين Puck الافتراضي أو Orus و Charon و Fenrir",
                    style = MaterialTheme.typography.labelSmall,
                    color = textColors.secondary
                )
            }

            val voicePairs = remember { AdvisorVoiceOption.entries.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                voicePairs.forEach { rowOptions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowOptions.forEach { option ->
                            val selected = option == activeVoiceOption
                            OutlinedButton(
                                onClick = { onSelectVoice(option.voiceName) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) accent.primary.copy(alpha = 0.22f) else CockpitCard,
                                    contentColor = if (selected) accent.primary else textColors.primary
                                ),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent.primary else CockpitOutline
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_advisor_voice_${option.voiceName.lowercase()}")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (option == AdvisorVoiceOption.PUCK) "${option.labelAr} (افتراضي)" else option.labelAr,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = option.subtitleAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) accent.primary else textColors.secondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Multi-Key Rotation Section (4 Local Masked SharedPreferences Slots)
            Surface(
                color = CockpitCard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CockpitOutline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = "مفاتيح Gemini الصوتية",
                            tint = accent.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "مفاتيح Google AI Studio للصوت (تدوير تلقائي حتى 8 حصص مجانية)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = textColors.heading
                        )
                    }
                    Text(
                        text = "تُحفظ المفاتيح محلياً على جهازك فقط ولا تُدمج في التطبيق؛ وإذا تركتها فارغة يعمل الصوت تلقائياً على حصة Firebase AI المجانية.",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColors.secondary
                    )

                    for (slotIndex in 0 until GeminiMultiKeyTtsEngine.MAX_KEY_SLOTS) {
                        val slotNumber = slotIndex + 1
                        val isSlotActive = keyPoolStatus.activeKeyIndex == slotNumber
                        val isSlotFilled = keyDrafts[slotIndex].isNotBlank()
                        OutlinedTextField(
                            value = keyDrafts[slotIndex],
                            onValueChange = { keyDrafts[slotIndex] = it },
                            label = {
                                val suffix = when {
                                    isSlotActive && isSlotFilled -> " • نشط"
                                    isSlotFilled -> " • مفعّل"
                                    else -> " (اختياري)"
                                }
                                Text("مفتاح Gemini #$slotNumber$suffix")
                            },
                            placeholder = { Text("الصق مفتاح Google AI Studio (AQ... أو AIza...)") },
                            singleLine = true,
                            visualTransformation = if (keyRevealed[slotIndex]) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (slotIndex == 3) ImeAction.Done else ImeAction.Next
                            ),
                            trailingIcon = {
                                IconButton(
                                    onClick = { keyRevealed[slotIndex] = !keyRevealed[slotIndex] },
                                    modifier = Modifier.testTag("settings_gemini_key_${slotNumber}_toggle_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (keyRevealed[slotIndex]) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (keyRevealed[slotIndex]) {
                                            "إخفاء مفتاح Gemini #$slotNumber"
                                        } else {
                                            "إظهار مفتاح Gemini #$slotNumber"
                                        },
                                        tint = textColors.secondary
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent.primary,
                                unfocusedBorderColor = if (isSlotActive && isSlotFilled) StatusOptimal.copy(alpha = 0.7f) else CockpitOutline,
                                focusedLabelColor = accent.primary,
                                unfocusedLabelColor = textColors.secondary,
                                focusedTextColor = textColors.heading,
                                unfocusedTextColor = textColors.primary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_gemini_key_${slotNumber}_input")
                        )
                    }

                    Button(
                        onClick = {
                            onSaveApiKeys(keyDrafts.toList())
                            val enabledCount = keyDrafts.count { it.trim().isNotBlank() }
                            val toastMsg = if (enabledCount > 0) {
                                "تم حفظ $enabledCount مفاتيح محلياً بنجاح ✓"
                            } else {
                                "تم مسح المفاتيح — سيعمل الصوت تلقائياً عبر Firebase AI ✓"
                            }
                            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hasUnsavedKeyChanges) accent.primary else accent.primary.copy(alpha = 0.24f),
                            contentColor = if (hasUnsavedKeyChanges) ObsidianBlack else accent.primary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_save_gemini_keys_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = "حفظ مفاتيح Gemini",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasUnsavedKeyChanges) "حفظ المفاتيح الآن" else "حفظ المفاتيح محلياً",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    // Active Key Count & Active Key Line
                    Text(
                        text = keyPoolStatus.buildStatusSummaryAr(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (keyPoolStatus.hasAnyUserKey) StatusOptimal else accent.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_gemini_keys_status_summary")
                    )
                }
            }

            // 3. Test Voice Now Button
            Button(
                onClick = {
                    if (hasUnsavedKeyChanges) {
                        onSaveApiKeys(keyDrafts.toList())
                    }
                    onTestVoiceNow()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.primary.copy(alpha = 0.2f),
                    contentColor = accent.primary
                ),
                border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_test_puck_voice_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = "اختبار الصوت الآن",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "اختبار الصوت الآن (${activeVoiceOption.voiceName})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }

            val voiceStatusColor = when {
                lastVoiceStatusAr.startsWith("خطأ") ||
                    lastVoiceStatusAr.contains("لا يوجد اتصال") ||
                    lastVoiceStatusAr.contains("انتهت الحصة") -> StatusCritical
                lastVoiceStatusAr.startsWith("تم") -> StatusOptimal
                lastVoiceStatusAr.startsWith("جاري") -> accent.primary
                else -> textColors.secondary
            }
            Text(
                text = lastVoiceStatusAr.ifBlank {
                    "الحالة: جاهز — يستخدم ${activeVoiceOption.voiceName} مع كاش محلي (50 عبارة)"
                },
                style = MaterialTheme.typography.labelMedium,
                color = voiceStatusColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_puck_voice_status_text")
            )
        }
    }
}
