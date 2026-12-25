package com.example.myapplication.powerlog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.PowerLogCharcoal
import com.example.myapplication.ui.theme.PowerLogGreen
import com.example.myapplication.ui.theme.PowerLogGreenSoft
import com.example.myapplication.ui.theme.PowerLogMuted
import com.example.myapplication.ui.theme.PowerLogRed
import com.example.myapplication.ui.theme.PowerLogRedSoft
import com.example.myapplication.ui.theme.PowerLogWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HairlineColor = Color(0xFFECEFF3)

/**
 * Pure white Muji/Dieter Rams flat surface backdrop (no gradients, no shadows, no clutter).
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PowerLogWhite),
        content = content,
    )
}

/**
 * Clean flat bordered container (1px #ECEFF3 hairline border, zero drop shadow).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    elevation: Dp = 0.dp,
    tintColor: Color = Color.Unspecified,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bg = if (tintColor != Color.Unspecified) tintColor else PowerLogWhite
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, HairlineColor), shape)
            .then(clickMod),
        content = content,
    )
}

@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    val bgColor = if (active) PowerLogCharcoal else PowerLogWhite
    val borderColor = if (active) PowerLogCharcoal else HairlineColor
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), shape)
            .then(clickMod)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        content()
    }
}

@Composable
fun DateFilterBadge(
    filter: DateFilter,
    onOpenPicker: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = if (filter.isActive) {
        val fmt = SimpleDateFormat("dd MMM", Locale.US)
        val start = fmt.format(Date(filter.startMillis!!))
        val end = fmt.format(Date(filter.endMillis!!))
        if (start == end) start else "$start – $end"
    } else {
        "Filter dates"
    }

    GlassPill(
        modifier = modifier,
        active = filter.isActive,
        onClick = onOpenPicker,
    ) {
        Icon(
            imageVector = PowerLogIcons.Calendar,
            contentDescription = "Filter dates",
            tint = if (filter.isActive) PowerLogWhite else PowerLogCharcoal,
            modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (filter.isActive) PowerLogWhite else PowerLogCharcoal,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        if (filter.isActive) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = PowerLogIcons.Close,
                contentDescription = "Clear date filter",
                tint = PowerLogWhite.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(13.dp)
                    .clickable(onClick = onClear),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PowerLogDateRangeDialog(
    currentFilter: DateFilter,
    onDismiss: () -> Unit,
    onApply: (DateFilter) -> Unit,
) {
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = currentFilter.startMillis,
        initialSelectedEndDateMillis = currentFilter.endMillis,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val s = pickerState.selectedStartDateMillis
                    val e = pickerState.selectedEndDateMillis ?: s
                    if (s != null && e != null) {
                        onApply(
                            DateFilter(
                                startMillis = SmsParser.utcPickerMillisToLocalDayStart(s),
                                endMillis = SmsParser.utcPickerMillisToLocalDayStart(e),
                            ),
                        )
                    }
                    onDismiss()
                },
            ) {
                Text("Apply", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row {
                if (currentFilter.isActive) {
                    TextButton(
                        onClick = {
                            onApply(DateFilter())
                            onDismiss()
                        },
                    ) {
                        Text("Reset", color = PowerLogMuted)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = PowerLogMuted)
                }
            }
        },
    ) {
        DateRangePicker(
            state = pickerState,
            title = {
                Text(
                    text = "Filter by date range",
                    color = PowerLogCharcoal,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 24.dp, top = 20.dp),
                )
            },
            showModeToggle = false,
            modifier = Modifier.height(460.dp),
        )
    }
}

@Composable
fun PowerLogHairline(
    modifier: Modifier = Modifier,
    thickness: Dp = 1.dp,
) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = thickness,
        color = HairlineColor,
    )
}

@Composable
fun StatusDot(
    color: Color = PowerLogGreen,
    size: Dp = 6.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
fun SectionHeader(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = Color(0xFF8C95A3),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.9.sp,
            lineHeight = 14.sp,
        )
        if (trailing != null) {
            Text(
                text = trailing,
                color = Color(0xFF8C95A3),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
                lineHeight = 14.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
fun IntervalRow(
    interval: PowerInterval,
    modifier: Modifier = Modifier,
) {
    val isPowerOn = interval.state == IntervalState.ON
    val isMotorOff = interval.detail.contains("Motor OFF", ignoreCase = true)
    val isMotorRunning = isPowerOn && !isMotorOff
    val dotColor = if (isMotorRunning) PowerLogGreen else PowerLogRed
    val pillBg = if (isMotorRunning) PowerLogGreenSoft else PowerLogRedSoft

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(pillBg),
            contentAlignment = Alignment.Center,
        ) {
            StatusDot(
                color = dotColor,
                size = 6.dp,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (isMotorRunning) "ON" else "OFF",
                    color = if (isMotorRunning) PowerLogCharcoal else PowerLogRed,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "${interval.startTime} – ${interval.endTime}",
                    color = PowerLogCharcoal,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = interval.detail,
                color = Color(0xFF8C95A3),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 15.sp,
                maxLines = 1,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = interval.duration,
            color = if (isMotorRunning) PowerLogCharcoal else PowerLogRed,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}
