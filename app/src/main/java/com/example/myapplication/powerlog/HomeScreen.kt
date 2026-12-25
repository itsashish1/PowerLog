package com.example.myapplication.powerlog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.PowerLogCharcoal
import com.example.myapplication.ui.theme.PowerLogGreen
import com.example.myapplication.ui.theme.PowerLogGreenGlow
import com.example.myapplication.ui.theme.PowerLogGreenSoft
import com.example.myapplication.ui.theme.PowerLogMuted
import com.example.myapplication.ui.theme.PowerLogMutedLight
import com.example.myapplication.ui.theme.PowerLogOffDot
import com.example.myapplication.ui.theme.PowerLogRed
import com.example.myapplication.ui.theme.PowerLogTheme

@Composable
fun HomeScreen(
    uiState: HomeUiState = PowerLogSampleData.home,
    isUsingSampleData: Boolean = true,
    onViewAllClick: () -> Unit = {},
    onOpenGraphClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Minimal Glass Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "PowerLog",
                    color = PowerLogCharcoal,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = "4G GSM ECO · Local SMS monitor",
                    color = PowerLogMuted,
                    fontSize = 12.sp,
                )
            }
            GlassPill {
                StatusDot(
                    color = if (isUsingSampleData) PowerLogMutedLight else PowerLogGreen,
                    size = 6.dp,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isUsingSampleData) "SAMPLE" else "OFFLINE",
                    color = PowerLogCharcoal,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                )
            }
        }

        // Hero Frosted Glass Status Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            elevation = 18.dp,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Soft subtle status glow inside the glass card
                if (uiState.isMotorOn) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                    ) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(PowerLogGreenGlow.copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(size.width * 0.86f, size.height * 0.22f),
                                radius = size.width * 0.52f,
                            ),
                            center = Offset(size.width * 0.86f, size.height * 0.22f),
                            radius = size.width * 0.52f,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (uiState.isMotorOn) PowerLogGreenSoft else Color(0x16DC2626),
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = PowerLogIcons.Pump,
                                contentDescription = null,
                                tint = if (uiState.isMotorOn) PowerLogGreen else PowerLogRed,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (uiState.isMotorOn) "MOTOR ON" else "MOTOR OFF",
                                color = if (uiState.isMotorOn) PowerLogCharcoal else PowerLogRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.9.sp,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFFF3F5F8))
                                .clickable(onClick = onOpenGraphClick)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = PowerLogIcons.Hisab,
                                contentDescription = "Open Hisab",
                                tint = PowerLogCharcoal,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Hisab",
                                color = PowerLogCharcoal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = uiState.heroDuration,
                        color = PowerLogCharcoal,
                        fontSize = 54.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-2.0).sp,
                        lineHeight = 58.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                    PowerLogHairline()
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                StatusDot(color = PowerLogGreen, size = 5.dp)
                                Text(
                                    text = "On",
                                    color = PowerLogMuted,
                                    fontSize = 11.sp,
                                )
                                Text(
                                    text = uiState.todayOnDuration,
                                    color = PowerLogCharcoal,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                StatusDot(color = PowerLogRed, size = 5.dp)
                                Text(
                                    text = "Off",
                                    color = PowerLogMuted,
                                    fontSize = 11.sp,
                                )
                                Text(
                                    text = uiState.offDuration,
                                    color = PowerLogCharcoal,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                        }

                        Text(
                            text = uiState.lastSmsTimestamp,
                            color = PowerLogMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }

        // 2x2 Frosted Glass Metric Tiles with soft shadows
        val rows = uiState.metrics.chunked(2)
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricGlassTile(
                    metric = pair[0],
                    modifier = Modifier.weight(1f),
                )
                if (pair.size > 1) {
                    MetricGlassTile(
                        metric = pair[1],
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Recent intervals section header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = PowerLogIcons.Clock,
                    contentDescription = null,
                    tint = PowerLogMuted,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "RECENT INTERVALS",
                    color = PowerLogMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onViewAllClick)
                    .padding(vertical = 4.dp, horizontal = 6.dp),
            ) {
                Icon(
                    imageVector = PowerLogIcons.Log,
                    contentDescription = null,
                    tint = PowerLogCharcoal,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "View log",
                    color = PowerLogCharcoal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Recent Intervals Glass Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            elevation = 14.dp,
        ) {
            val recent = uiState.recentIntervals.take(3)
            if (recent.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                ) {
                    Text(
                        text = "No SMS alerts found yet",
                        color = PowerLogCharcoal,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Listening for ${uiState.senderLabel}. Tap Scan past SMS in Settings.",
                        color = PowerLogMuted,
                        fontSize = 12.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    recent.forEachIndexed { index, interval ->
                        IntervalRow(interval = interval)
                        if (index < recent.lastIndex) {
                            PowerLogHairline(modifier = Modifier.padding(horizontal = 18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricGlassTile(
    metric: PowerMetric,
    modifier: Modifier = Modifier,
) {
    val icon = when (metric.label.uppercase()) {
        "VOLTAGE" -> PowerLogIcons.Bolt
        "CURRENT" -> PowerLogIcons.Pulse
        "MOTOR" -> PowerLogIcons.Pump
        "TRIP" -> PowerLogIcons.Shield
        "MODE" -> PowerLogIcons.Settings
        "TOTAL RUN" -> PowerLogIcons.Clock
        else -> PowerLogIcons.Bolt
    }
    GlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        elevation = 11.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = PowerLogMuted,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = metric.label,
                    color = PowerLogMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val isMotorStopped = metric.label == "MOTOR" && metric.value.equals("Stopped", ignoreCase = true)
                if (metric.showActiveDot || isMotorStopped) {
                    StatusDot(
                        color = if (isMotorStopped) PowerLogRed else PowerLogGreen,
                        size = 7.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = metric.value,
                    color = PowerLogCharcoal,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}

@Preview(name = "Home Glass Screen", showSystemUi = true, device = "spec:width=412dp,height=915dp,dpi=420")
@Composable
private fun HomeScreenPreview() {
    PowerLogTheme {
        GlassBackdrop {
            HomeScreen()
        }
    }
}
