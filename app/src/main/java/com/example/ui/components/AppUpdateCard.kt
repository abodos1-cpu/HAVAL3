package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.update.AppUpdateChecker
import com.example.data.update.UpdateCheckState
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCockpitAccent
import com.example.ui.theme.LocalCockpitTextColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusOptimal
import kotlinx.coroutines.launch

@Composable
fun AppUpdateCard(
    cardGlassColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = LocalCockpitAccent.current
    val textColors = LocalCockpitTextColors.current
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<UpdateCheckState>(UpdateCheckState.Idle) }
    val installedSigPrefix = remember(context) { AppUpdateChecker.getInstalledSigningSha256Prefix(context) }
    val hasMatchingSignature = remember(installedSigPrefix) {
        AppUpdateChecker.isMatchingExpectedSignature(installedSigPrefix)
    }

    Surface(
        color = cardGlassColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.50f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_update_card")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = accent.primary
                    )
                    Text(
                        text = "التحديث التلقائي للتطبيق (بدون حذف)",
                        style = MaterialTheme.typography.titleMedium,
                        color = textColors.heading
                    )
                }

                Surface(
                    color = accent.primarySoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Text(
                text = "يفحص مستودع GitHub (${AppUpdateChecker.GITHUB_OWNER}/${AppUpdateChecker.GITHUB_REPO}) ويوفر تحميل ملف APK مباشر للتثبيت فوق النسخة الحالية مع حفظ كامل إعداداتك وممشى السيارة.",
                style = MaterialTheme.typography.bodyMedium,
                color = textColors.secondary
            )

            Surface(
                color = if (hasMatchingSignature) StatusOptimal.copy(alpha = 0.12f) else StatusCaution.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (hasMatchingSignature) StatusOptimal.copy(alpha = 0.55f) else StatusCaution.copy(alpha = 0.70f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (hasMatchingSignature) {
                        "توقيع الحزمة متطابق (${installedSigPrefix}) — التحديثات القادمة تتثبت مباشرة بدون حذف ✓"
                    } else {
                        "تنبيه تعارض الحزم: النسخة المثبتة حالياً توقيعها مختلف (${installedSigPrefix ?: "غير معروف"}) عن توقيع GitHub الموحد. إذا ظهر (خطأ الحزم لا تتطابق)، احذف هذه النسخة مرة واحدة فقط وثبّت الملف الجديد، وبعدها كل التحديثات القادمة ستتثبت تلقائياً بدون حذف."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasMatchingSignature) StatusOptimal else StatusCaution,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Permanent direct link box for quick access or copy
            Surface(
                color = CockpitCardElevated.copy(alpha = 0.85f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CockpitOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "رابط التحديث المباشر الدائم:",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColors.secondary
                        )
                        Text(
                            text = AppUpdateChecker.DIRECT_LATEST_APK_URL,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = accent.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                copyUrlToClipboard(context, AppUpdateChecker.DIRECT_LATEST_APK_URL)
                                Toast.makeText(context, "تم نسخ رابط التحديث المباشر ✓", Toast.LENGTH_SHORT).show()
                            }
                            .testTag("copy_update_link_button"),
                        color = accent.primarySoft,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "نسخ رابط التحديث",
                                tint = accent.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "نسخ",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent.primary
                            )
                        }
                    }
                }
            }

            // Status panel based on UpdateCheckState
            when (val state = updateState) {
                UpdateCheckState.Idle -> Unit

                UpdateCheckState.Checking -> {
                    Surface(
                        color = CockpitCardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = accent.primary,
                                strokeWidth = 2.4.dp
                            )
                            Text(
                                text = "جارٍ التحقق من أحدث إصدار في GitHub...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColors.primary
                            )
                        }
                    }
                }

                is UpdateCheckState.UpdateAvailable -> {
                    Surface(
                        color = StatusOptimal.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, StatusOptimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_available_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "يتوفر تحديث جديد: v${state.latestVersionName}" +
                                    (state.latestVersionCode?.let { " (#$it)" } ?: ""),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = StatusOptimal
                            )
                            if (state.releaseNotes.isNotBlank()) {
                                Text(
                                    text = state.releaseNotes,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = textColors.primary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        openUpdateUrl(context, state.apkDownloadUrl)
                                    }
                                    .testTag("download_update_apk_button"),
                                color = StatusOptimal,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDownload,
                                        contentDescription = "تحميل وتثبيت التحديث",
                                        tint = ObsidianBlack,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "تحميل APK وتحديث التطبيق الآن",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = ObsidianBlack
                                    )
                                }
                            }
                        }
                    }
                }

                is UpdateCheckState.UpToDate -> {
                    Surface(
                        color = accent.primarySoft,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_uptodate_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StatusOptimal,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "لديك أحدث إصدار متاح (${state.latestTag}).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColors.primary
                            )
                        }
                    }
                }

                is UpdateCheckState.NoReleasesYet -> {
                    Surface(
                        color = StatusCaution.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCaution),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لم يُنشر إصدار في GitHub Releases بعد. بعد رفع التحديث القادم على GitHub سيصبح التحديث التلقائي متاحاً هنا مباشرة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.primary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is UpdateCheckState.Error -> {
                    Surface(
                        color = StatusCritical.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCritical),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.messageAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColors.primary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = updateState !is UpdateCheckState.Checking) {
                            updateState = UpdateCheckState.Checking
                            scope.launch {
                                updateState = AppUpdateChecker.checkLatestRelease(
                                    currentVersionName = BuildConfig.VERSION_NAME,
                                    currentVersionCode = BuildConfig.VERSION_CODE
                                )
                            }
                        }
                        .testTag("check_updates_button"),
                    color = accent.primary,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "التحقق من التحديثات",
                            tint = ObsidianBlack,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "التحقق من التحديثات",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ObsidianBlack
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            openUpdateUrl(context, AppUpdateChecker.DIRECT_LATEST_APK_URL)
                        }
                        .testTag("direct_apk_download_button"),
                    color = CockpitCardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.primary.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = "تحميل أحدث APK",
                            tint = accent.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تحميل أحدث APK",
                            style = MaterialTheme.typography.labelLarge,
                            color = textColors.primary
                        )
                    }
                }
            }
        }
    }
}

private fun openUpdateUrl(context: Context, url: String) {
    val safeUrl = AppUpdateChecker.sanitizeRepoUrl(url) ?: AppUpdateChecker.RELEASES_PAGE_URL
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "تعذر فتح متصفح التحميل على الجهاز", Toast.LENGTH_SHORT).show()
    }
}

private fun copyUrlToClipboard(context: Context, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("car-launcher-update", url))
}
