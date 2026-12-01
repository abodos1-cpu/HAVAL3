package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CockpitCardElevated
import com.example.ui.theme.CockpitOutline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs

@Composable
fun HomeTripMeterWidget(
    tripKm: Double,
    tripBKm: Double,
    odometerKm: Double,
    customScale: Float,
    accentColor: Color,
    secondaryAccentColor: Color,
    glassColor: Color,
    hudBackgroundAlpha: Float,
    onSetTripScale: (Float) -> Unit,
    onResetTripA: () -> Unit,
    onResetTripB: () -> Unit,
    onResetAllTrips: () -> Unit,
    onResetAllIncludingOdometer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var dragScale by remember(customScale) { mutableFloatStateOf(customScale.coerceIn(0.75f, 1.55f)) }
    var isResizing by remember { mutableStateOf(false) }
    var showTunePanel by remember { mutableStateOf(false) }
    var confirmOdoReset by remember { mutableStateOf(false) }

    val activeScale = dragScale.coerceIn(0.75f, 1.55f)
    val valueSp = (18f * activeScale).sp
    val odoSp = (15f * activeScale.coerceIn(0.85f, 1.35f)).sp
    val labelSp = (11f * activeScale.coerceIn(0.85f, 1.25f)).sp
    val padHorizontal = (12f * activeScale.coerceIn(0.85f, 1.25f)).dp
    val padVertical = (9f * activeScale.coerceIn(0.85f, 1.25f)).dp

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(visible = showTunePanel) {
                Surface(
                    color = glassColor.copy(alpha = (hudBackgroundAlpha + 0.56f).coerceIn(0.68f, 0.94f)),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trip_meter_tune_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "حجم وتصفير عداد الرحلات (${(activeScale * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelLarge,
                                color = accentColor
                            )
                            Surface(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        confirmOdoReset = false
                                        showTunePanel = false
                                    },
                                color = CockpitCardElevated.copy(alpha = 0.8f),
                                shape = CircleShape
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "إغلاق",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Slider(
                            value = activeScale,
                            onValueChange = {
                                dragScale = it
                                onSetTripScale(it)
                            },
                            valueRange = 0.75f..1.55f,
                            colors = SliderDefaults.colors(
                                thumbColor = accentColor,
                                activeTrackColor = accentColor,
                                inactiveTrackColor = CockpitOutline
                            ),
                            modifier = Modifier.testTag("trip_scale_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "صغير" to 0.85f,
                                "متوسط" to 1.0f,
                                "كبير" to 1.32f
                            ).forEach { (label, preset) ->
                                val selected = abs(activeScale - preset) < 0.08f
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            dragScale = preset
                                            onSetTripScale(preset)
                                        },
                                    color = if (selected) accentColor else CockpitCardElevated.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) accentColor else CockpitOutline)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) ObsidianBlack else TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Text("تصفير العدادات:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onResetTripA()
                                        Toast.makeText(context, "تم تصفير رحلة A", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("reset_trip_a_button"),
                                color = CockpitCardElevated.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text("تصفير رحلة A", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onResetTripB()
                                        Toast.makeText(context, "تم تصفير رحلة B", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("reset_trip_b_button"),
                                color = CockpitCardElevated.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text("تصفير رحلة B", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onResetAllTrips()
                                        Toast.makeText(context, "تم تصفير عدادات الرحلات", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("reset_all_trips_button"),
                                color = accentColor.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f))
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text("تصفير الرحلات (A+B)", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accentColor)
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (!confirmOdoReset) {
                                            confirmOdoReset = true
                                        } else {
                                            onResetAllIncludingOdometer()
                                            confirmOdoReset = false
                                            Toast.makeText(context, "تم تصفير جميع العدادات والإجمالي", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .testTag("reset_odo_and_all_button"),
                                color = if (confirmOdoReset) StatusCritical else CockpitCardElevated.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.65f))
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text(
                                        text = if (confirmOdoReset) "تأكيد تصفير الكل؟" else "تصفير الإجمالي (ODO)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (confirmOdoReset) Color.White else StatusCritical
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            var pinched = false
                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } >= 2) {
                                    val zoom = event.calculateZoom()
                                    if (abs(zoom - 1f) > 0.004f) {
                                        pinched = true
                                        isResizing = true
                                        dragScale = (dragScale * zoom).coerceIn(0.75f, 1.55f)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                            if (pinched) {
                                isResizing = false
                                onSetTripScale(dragScale)
                            }
                        }
                    }
                    .testTag("home_trip_meter_widget"),
                color = glassColor,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = if (isResizing) 2.dp else 1.2.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isResizing) 0.95f else 0.55f),
                            secondaryAccentColor.copy(alpha = 0.35f)
                        )
                    )
                )
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(horizontal = padHorizontal, vertical = padVertical)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    imageVector = Icons.Rounded.Route,
                                    contentDescription = "عداد الرحلات",
                                    tint = accentColor,
                                    modifier = Modifier.size((18f * activeScale.coerceIn(0.9f, 1.3f)).dp)
                                )
                                Text(
                                    text = if (isResizing) "عداد الرحلات (${(activeScale * 100).toInt()}%)" else "عداد الرحلات",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (13f * activeScale.coerceIn(0.88f, 1.3f)).sp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Drag-resize corner handle
                                Surface(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .pointerInput(isRtl) {
                                            detectDragGestures(
                                                onDragStart = { isResizing = true },
                                                onDragEnd = {
                                                    isResizing = false
                                                    onSetTripScale(dragScale)
                                                },
                                                onDragCancel = {
                                                    isResizing = false
                                                    onSetTripScale(dragScale)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val dir = if (isRtl) -1f else 1f
                                                    val delta = (-dragAmount.y + dragAmount.x * dir) / 220f
                                                    dragScale = (dragScale + delta).coerceIn(0.75f, 1.55f)
                                                }
                                            )
                                        }
                                        .testTag("trip_drag_resize_handle"),
                                    color = if (isResizing) accentColor else glassColor.copy(alpha = (hudBackgroundAlpha + 0.18f).coerceAtMost(0.85f)),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInFull,
                                            contentDescription = "اسحب لتغيير حجم عداد الرحلات",
                                            tint = if (isResizing) ObsidianBlack else accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                // Tune / Size & Reset Options
                                Surface(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable { showTunePanel = !showTunePanel }
                                        .testTag("trip_tune_button"),
                                    color = if (showTunePanel) accentColor else glassColor.copy(alpha = (hudBackgroundAlpha + 0.18f).coerceAtMost(0.85f)),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = "تعديل الحجم وخيارات التصفير",
                                            tint = if (showTunePanel) ObsidianBlack else accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                // One-tap Reset Trip Meters button
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onResetAllTrips()
                                            Toast.makeText(context, "تم تصفير عدادات الرحلات", Toast.LENGTH_SHORT).show()
                                        }
                                        .testTag("trip_quick_reset_button"),
                                    color = accentColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RestartAlt,
                                            contentDescription = "تصفير عداد الرحلات",
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "تصفير",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = accentColor
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "رحلة A",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSp),
                                    color = TextSecondary
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", tripKm)} كم",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = ChakraPetchFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = valueSp
                                    ),
                                    color = accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 28.dp)
                                    .background(CockpitOutline.copy(alpha = 0.7f))
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "رحلة B",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSp),
                                    color = TextSecondary
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", tripBKm)} كم",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = ChakraPetchFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = valueSp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(
                                modifier = Modifier
                                    .size(width = 1.dp, height = 28.dp)
                                    .background(CockpitOutline.copy(alpha = 0.7f))
                            )

                            Column(modifier = Modifier.weight(1.1f)) {
                                Text(
                                    text = "الإجمالي ODO",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSp),
                                    color = TextSecondary
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%,.0f", odometerKm)} كم",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = ChakraPetchFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = odoSp
                                    ),
                                    color = TextSecondary,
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
}
