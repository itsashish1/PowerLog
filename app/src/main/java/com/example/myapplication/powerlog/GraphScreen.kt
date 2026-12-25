package com.example.myapplication.powerlog

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.PowerLogCharcoal
import com.example.myapplication.ui.theme.PowerLogDivider
import com.example.myapplication.ui.theme.PowerLogGreen
import com.example.myapplication.ui.theme.PowerLogGreenDark
import com.example.myapplication.ui.theme.PowerLogGreenSoft
import com.example.myapplication.ui.theme.PowerLogMuted
import com.example.myapplication.ui.theme.PowerLogMutedLight
import com.example.myapplication.ui.theme.PowerLogRed
import com.example.myapplication.ui.theme.PowerLogTheme
import com.example.myapplication.ui.theme.PowerLogWhite
import java.util.Locale
import kotlin.math.ceil

@Composable
fun GraphScreen(
    dailyPoints: List<DailyRuntimePoint> = PowerLogSampleData.sampleDailyPoints,
    isUsingSampleData: Boolean = true,
    onOpenDateInLog: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedRange by remember { mutableStateOf(GraphRange.D7) }
    var customFilter by remember { mutableStateOf(DateFilter()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val filteredPoints = remember(dailyPoints, selectedRange, customFilter) {
        when {
            customFilter.isActive -> {
                val s = customFilter.startMillis!!
                val e = customFilter.endMillis!! + 86_399_999L
                dailyPoints.filter { it.dayStartMillis in s..e }
            }
            selectedRange.days != null -> dailyPoints.takeLast(selectedRange.days!!)
            else -> dailyPoints
        }
    }

    var selectedDayMillis by remember(filteredPoints) {
        mutableStateOf(filteredPoints.lastOrNull()?.dayStartMillis)
    }
    val selectedPoint = filteredPoints.firstOrNull { it.dayStartMillis == selectedDayMillis }
        ?: filteredPoints.lastOrNull()

    val totalMotorOnMs = filteredPoints.sumOf { it.motorOnMillis }
    val avgMotorOnMs = if (filteredPoints.isEmpty()) 0L else totalMotorOnMs / filteredPoints.size
    val peakPoint = filteredPoints.maxByOrNull { it.motorOnMillis }
    val maxMotorHours = filteredPoints.maxOfOrNull { it.motorOnMillis / 3_600_000f } ?: 0f
    // Dynamic clean scale rounded to multiple of 3h (min 6h, max 24h) so Motor ON bars stay tall & legible
    val axisMaxHours = (ceil((maxOf(maxMotorHours, 3f) / 3f)).toInt() * 3).coerceIn(6, 24)
    val maxHours = axisMaxHours.toFloat()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item(key = "graph_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = PowerLogIcons.Pump,
                            contentDescription = null,
                            tint = PowerLogGreenDark,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Motor Runtime",
                            color = PowerLogCharcoal,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.6).sp,
                        )
                    }
                    Text(
                        text = "Per-day Motor ON hours",
                        color = PowerLogMuted,
                        fontSize = 12.sp,
                    )
                }
                GlassPill {
                    Icon(
                        imageVector = PowerLogIcons.Calendar,
                        contentDescription = null,
                        tint = if (isUsingSampleData) PowerLogMuted else PowerLogGreenDark,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isUsingSampleData) "SAMPLE" else "${filteredPoints.size} DAYS",
                        color = PowerLogCharcoal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                    )
                }
            }
        }

        // Range & date filter chips
        item(key = "graph_filters") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(GraphRange.D7, GraphRange.D14, GraphRange.D30).forEach { range ->
                    val active = !customFilter.isActive && selectedRange == range
                    GlassPill(
                        active = active,
                        onClick = {
                            customFilter = DateFilter()
                            selectedRange = range
                        },
                    ) {
                        Text(
                            text = range.label,
                            color = if (active) PowerLogWhite else PowerLogCharcoal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                DateFilterBadge(
                    filter = customFilter,
                    onOpenPicker = { showDatePicker = true },
                    onClear = { customFilter = DateFilter() },
                )
            }
        }

        // Summary KPI Glass Cards (Motor ON only)
        item(key = "graph_summary") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 20.dp,
                    elevation = 10.dp,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        LabelWithIcon(
                            icon = PowerLogIcons.Clock,
                            label = "AVG / DAY",
                            tint = PowerLogMuted,
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Text(
                            text = SmsParser.formatDuration(avgMotorOnMs),
                            color = PowerLogCharcoal,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Total ${SmsParser.formatDuration(totalMotorOnMs)}",
                            color = PowerLogMuted,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }

                GlassCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 20.dp,
                    elevation = 10.dp,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        LabelWithIcon(
                            icon = PowerLogIcons.TrendUp,
                            label = "PEAK DAY",
                            tint = PowerLogGreenDark,
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Text(
                            text = peakPoint?.let { SmsParser.formatDuration(it.motorOnMillis) } ?: "00h 00m",
                            color = PowerLogGreenDark,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = peakPoint?.fullDateLabel ?: "No data",
                            color = PowerLogMuted,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }

        // Main Interactive Per-Day MOTOR ON Bar Chart Glass Card
        item(key = "graph_chart") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                elevation = 16.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LabelWithIcon(
                            icon = PowerLogIcons.Pump,
                            label = "MOTOR ON (HOURS)",
                            tint = PowerLogMuted,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            StatusDot(color = PowerLogGreen, size = 7.dp)
                            Text(
                                text = "Motor ON",
                                color = PowerLogMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (filteredPoints.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No motor runtime in selected dates",
                                color = PowerLogMuted,
                                fontSize = 13.sp,
                            )
                        }
                    } else {
                        val barSlotWidth = if (filteredPoints.size <= 7) 44.dp else 38.dp
                        val yTicks = listOf(
                            "${axisMaxHours}h",
                            "${(axisMaxHours * 2) / 3}h",
                            "${axisMaxHours / 3}h",
                            "0h",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            // Dynamic Y-axis labels
                            Column(
                                modifier = Modifier
                                    .width(30.dp)
                                    .height(196.dp)
                                    .padding(bottom = 26.dp, top = 12.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                yTicks.forEach { tick ->
                                    Text(
                                        text = tick,
                                        color = PowerLogMutedLight,
                                        fontSize = 10.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(196.dp),
                            ) {
                                // Horizontal dashed gridlines
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = 26.dp, top = 16.dp),
                                ) {
                                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                                    for (i in 0..3) {
                                        val y = size.height * (i / 3f)
                                        drawLine(
                                            color = PowerLogDivider.copy(alpha = 0.9f),
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = 1.dp.toPx(),
                                            pathEffect = dash,
                                        )
                                    }
                                }

                                // Pure MOTOR ON capsule bars
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    filteredPoints.forEach { point ->
                                        val isSelected = point.dayStartMillis == selectedPoint?.dayStartMillis
                                        val motorHours = point.motorOnMillis / 3_600_000f
                                        val targetOn = (motorHours / maxHours).coerceIn(0f, 1f)
                                        val animOn by animateFloatAsState(
                                            targetValue = targetOn,
                                            animationSpec = tween(durationMillis = 420),
                                            label = "motorBar_${point.dayStartMillis}",
                                        )

                                        Column(
                                            modifier = Modifier
                                                .width(barSlotWidth)
                                                .fillMaxHeight()
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { selectedDayMillis = point.dayStartMillis },
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom,
                                        ) {
                                            Text(
                                                text = if (isSelected || motorHours > 0f) {
                                                    String.format(Locale.US, "%.1fh", motorHours)
                                                } else {
                                                    ""
                                                },
                                                color = if (isSelected) PowerLogGreenDark else PowerLogMuted,
                                                fontSize = 10.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                style = TextStyle(fontFeatureSettings = "tnum"),
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Canvas(
                                                modifier = Modifier
                                                    .width(if (isSelected) 24.dp else 18.dp)
                                                    .weight(1f),
                                            ) {
                                                val totalH = size.height
                                                val radius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                                                drawRoundRect(
                                                    color = Color(0xFFF1F5F9),
                                                    topLeft = Offset(0f, 0f),
                                                    size = Size(size.width, totalH),
                                                    cornerRadius = radius,
                                                )
                                                val barH = (totalH * animOn)
                                                    .coerceAtLeast(if (point.motorOnMillis > 0) 4.dp.toPx() else 0f)
                                                if (barH > 0f) {
                                                    drawRoundRect(
                                                        brush = Brush.verticalGradient(
                                                            colors = if (isSelected) {
                                                                listOf(PowerLogGreen, PowerLogGreenDark)
                                                            } else {
                                                                listOf(
                                                                    PowerLogGreen.copy(alpha = 0.72f),
                                                                    PowerLogGreen.copy(alpha = 0.42f),
                                                                )
                                                            },
                                                        ),
                                                        topLeft = Offset(0f, totalH - barH),
                                                        size = Size(size.width, barH),
                                                        cornerRadius = radius,
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = point.shortLabel,
                                                color = if (isSelected) PowerLogCharcoal else PowerLogMuted,
                                                fontSize = 10.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                style = TextStyle(fontFeatureSettings = "tnum"),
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

        // Selected Day Detail Glass Card
        if (selectedPoint != null) {
            item(key = "selected_day_detail") {
                val selMotorOffMs = ((selectedPoint.powerOnMillis + selectedPoint.powerOffMillis) - selectedPoint.motorOnMillis)
                    .coerceAtLeast(0L)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    elevation = 12.dp,
                    tintColor = Color(0xEBFFFFFF),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PowerLogGreenSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = PowerLogIcons.Calendar,
                                        contentDescription = null,
                                        tint = PowerLogGreenDark,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = selectedPoint.fullDateLabel,
                                        color = PowerLogCharcoal,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                    Text(
                                        text = "${selectedPoint.sessionCount} intervals logged",
                                        color = PowerLogMuted,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            GlassPill(
                                active = false,
                                onClick = { onOpenDateInLog(selectedPoint.dayStartMillis) },
                            ) {
                                Icon(
                                    imageVector = PowerLogIcons.Log,
                                    contentDescription = null,
                                    tint = PowerLogCharcoal,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "View log",
                                    color = PowerLogCharcoal,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        PowerLogHairline()
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MiniStat(
                                icon = PowerLogIcons.Pump,
                                label = "MOTOR ON",
                                value = SmsParser.formatDuration(selectedPoint.motorOnMillis),
                                iconTint = PowerLogGreen,
                            )
                            MiniStat(
                                icon = PowerLogIcons.Power,
                                label = "MOTOR OFF",
                                value = SmsParser.formatDuration(selMotorOffMs),
                                iconTint = PowerLogRed,
                            )
                            MiniStat(
                                icon = PowerLogIcons.Bolt,
                                label = "POWER ON",
                                value = SmsParser.formatDuration(selectedPoint.powerOnMillis),
                                iconTint = PowerLogMuted,
                            )
                        }
                    }
                }
            }
        }

        // Daily Breakdown Section
        if (filteredPoints.isNotEmpty()) {
            item(key = "breakdown_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LabelWithIcon(
                        icon = PowerLogIcons.Calendar,
                        label = "DAILY MOTOR BREAKDOWN",
                        tint = PowerLogMuted,
                    )
                    Text(
                        text = "${filteredPoints.size} days",
                        color = PowerLogMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            items(
                items = filteredPoints.asReversed(),
                key = { "row_${it.dayStartMillis}" },
            ) { point ->
                val isSelected = point.dayStartMillis == selectedPoint?.dayStartMillis
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    elevation = if (isSelected) 12.dp else 6.dp,
                    onClick = { selectedDayMillis = point.dayStartMillis },
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = PowerLogIcons.Pump,
                                    contentDescription = null,
                                    tint = if (point.motorOnMillis > 0) PowerLogGreenDark else PowerLogMutedLight,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = point.fullDateLabel,
                                    color = PowerLogCharcoal,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(PowerLogGreenSoft)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = SmsParser.formatDuration(point.motorOnMillis),
                                    color = PowerLogGreenDark,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val ratio = ((point.motorOnMillis / 3_600_000f) / maxHours).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFFEDF1F5)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(PowerLogGreen, PowerLogGreenDark),
                                        ),
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        PowerLogDateRangeDialog(
            currentFilter = customFilter,
            onDismiss = { showDatePicker = false },
            onApply = { filter ->
                customFilter = filter
                if (filter.isActive) selectedRange = GraphRange.Custom
            },
        )
    }
}

@Composable
private fun LabelWithIcon(icon: ImageVector, label: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = label,
            color = PowerLogMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
        )
    }
}

@Composable
private fun MiniStat(icon: ImageVector, label: String, value: String, iconTint: Color) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                color = PowerLogMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = value,
            color = PowerLogCharcoal,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Preview(name = "Motor Graph Screen", showSystemUi = true, device = "spec:width=412dp,height=915dp,dpi=420")
@Composable
private fun GraphScreenPreview() {
    PowerLogTheme {
        GlassBackdrop {
            GraphScreen()
        }
    }
}
