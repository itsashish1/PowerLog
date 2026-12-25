package com.example.myapplication.powerlog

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.PowerLogCharcoal
import com.example.myapplication.ui.theme.PowerLogGlassShadow
import com.example.myapplication.ui.theme.PowerLogGreen
import com.example.myapplication.ui.theme.PowerLogMuted
import com.example.myapplication.ui.theme.PowerLogOffDot
import com.example.myapplication.ui.theme.PowerLogRed
import com.example.myapplication.ui.theme.PowerLogTheme
import com.example.myapplication.ui.theme.PowerLogWhite

@Composable
fun LogScreen(
    summaries: Map<LogRange, LogRangeSummary> = LogRange.entries.associateWith {
        PowerLogSampleData.summaryFor(it)
    },
    initialDateFilter: DateFilter = DateFilter(),
    onConsumeInitialDateFilter: () -> Unit = {},
    onExportCsv: (LogRange, LogRangeSummary) -> Unit = { _, _ -> },
    onSendToKeep: (LogRange, LogRangeSummary) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var selectedRange by remember { mutableStateOf(LogRange.Day) }
    var dateFilter by remember { mutableStateOf(DateFilter()) }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(initialDateFilter) {
        if (initialDateFilter.isActive) {
            selectedRange = LogRange.Life
            dateFilter = initialDateFilter
            onConsumeInitialDateFilter()
        }
    }

    val rawSummary = summaries[selectedRange]
        ?: LogRangeSummary(totalOn = "00h 00m", totalOff = "00h 00m", groups = emptyList())
    val summary = remember(rawSummary, dateFilter) {
        SmsParser.filterSummaryByDate(rawSummary, dateFilter)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + Date Filter Badge
        item(key = "log_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Log",
                        color = PowerLogCharcoal,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.6).sp,
                    )
                    Text(
                        text = if (dateFilter.isActive) "Filtered range" else "${selectedRange.label} history",
                        color = PowerLogMuted,
                        fontSize = 12.sp,
                    )
                }
                DateFilterBadge(
                    filter = dateFilter,
                    onOpenPicker = { showDatePicker = true },
                    onClear = { dateFilter = DateFilter() },
                )
            }
        }

        // Glass Segmented Control: Day / Week / Month / Life
        item(key = "log_tabs") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                elevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LogRange.entries.forEach { range ->
                        val isSelected = !dateFilter.isActive && range == selectedRange
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (isSelected) {
                                        Modifier.shadow(
                                            elevation = 6.dp,
                                            shape = RoundedCornerShape(14.dp),
                                            ambientColor = PowerLogGlassShadow,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) PowerLogCharcoal else Color.Transparent,
                                )
                                .clickable {
                                    dateFilter = DateFilter()
                                    selectedRange = range
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = range.label,
                                color = if (isSelected) PowerLogWhite else PowerLogMuted,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Total MOTOR ON / MOTOR OFF Glass Summary Cards + Power reference bar
        item(key = "log_summary") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SummaryGlassCard(
                        icon = PowerLogIcons.Pump,
                        label = "MOTOR ON",
                        value = summary.totalMotorOn,
                        iconTint = PowerLogGreen,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryGlassCard(
                        icon = PowerLogIcons.Power,
                        label = "MOTOR OFF",
                        value = summary.totalMotorOff,
                        iconTint = PowerLogRed,
                        modifier = Modifier.weight(1f),
                    )
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    elevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = PowerLogIcons.Bolt,
                                contentDescription = null,
                                tint = PowerLogGreen,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Power ON",
                                color = PowerLogMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = summary.totalOn,
                                color = PowerLogCharcoal,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = PowerLogIcons.Power,
                                contentDescription = null,
                                tint = PowerLogOffDot,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Power OFF",
                                color = PowerLogMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = summary.totalOff,
                                color = PowerLogCharcoal,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
            }
        }

        // Glass Export Action Buttons
        item(key = "log_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassActionButton(
                    text = "Export CSV",
                    icon = PowerLogIcons.Download,
                    onClick = { onExportCsv(selectedRange, summary) },
                    modifier = Modifier.weight(1f),
                )
                GlassActionButton(
                    text = "Send to Google Keep",
                    icon = PowerLogIcons.Share,
                    onClick = { onSendToKeep(selectedRange, summary) },
                    modifier = Modifier.weight(1.35f),
                )
            }
        }

        // Date-grouped session glass cards
        if (summary.groups.isEmpty()) {
            item(key = "empty_${selectedRange}_${dateFilter.startMillis}") {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    elevation = 10.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 28.dp),
                    ) {
                        Text(
                            text = "No sessions in this range",
                            color = PowerLogCharcoal,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (dateFilter.isActive) {
                                "Try clearing or changing your selected date filter."
                            } else {
                                "Set your controller SMS number in Settings and tap Scan past SMS."
                            },
                            color = PowerLogMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        } else {
            items(
                items = summary.groups,
                key = { "group_${selectedRange}_${it.dateHeader}" },
            ) { group ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = group.dateHeader,
                        trailing = group.summary,
                    )
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        elevation = 12.dp,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            group.sessions.forEachIndexed { index, session ->
                                IntervalRow(interval = session)
                                if (index < group.sessions.lastIndex) {
                                    PowerLogHairline(modifier = Modifier.padding(horizontal = 18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        PowerLogDateRangeDialog(
            currentFilter = dateFilter,
            onDismiss = { showDatePicker = false },
            onApply = { filter ->
                if (filter.isActive) {
                    selectedRange = LogRange.Life
                }
                dateFilter = filter
            },
        )
    }
}

@Composable
private fun SummaryGlassCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        elevation = 12.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    color = PowerLogMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                color = PowerLogCharcoal,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.7).sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
private fun GlassActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.height(46.dp),
        cornerRadius = 15.dp,
        elevation = 8.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PowerLogCharcoal,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = text,
                color = PowerLogCharcoal,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(name = "Log Glass Screen", showSystemUi = true, device = "spec:width=412dp,height=915dp,dpi=420")
@Composable
private fun LogScreenPreview() {
    PowerLogTheme {
        GlassBackdrop {
            LogScreen()
        }
    }
}
