package com.fulfillment.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fulfillment.app.domain.DateTimeUtils
import com.fulfillment.app.ui.FulfillmentUiState
import com.fulfillment.app.ui.theme.FulfillmentColors

@Composable
fun StatsScreen(
    state: FulfillmentUiState,
    onRefreshUsage: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit
) {
    var showWeekly by remember { mutableStateOf(false) }
    val usage = if (showWeekly) state.weeklyUsage else state.todayUsage
    val maxAppMs = usage.perAppUsage.maxOfOrNull { it.totalTimeMs }?.coerceAtLeast(1L) ?: 1L

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FulfillmentColors.Background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Usage & Brainrot Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = "Hours spent, phone unlocks & Reels/Shorts swipe-ups",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showWeekly,
                        onClick = { showWeekly = false },
                        label = { Text("Today") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FulfillmentColors.MintSoft,
                            selectedLabelColor = FulfillmentColors.MintPrimary
                        )
                    )
                    FilterChip(
                        selected = showWeekly,
                        onClick = { showWeekly = true },
                        label = { Text("Last 7 Days") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FulfillmentColors.MintSoft,
                            selectedLabelColor = FulfillmentColors.MintPrimary
                        )
                    )
                }
                TextButton(onClick = onRefreshUsage) {
                    Text("Refresh", color = FulfillmentColors.MintPrimary)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
                border = BorderStroke(1.dp, FulfillmentColors.Outline),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Short-Form Swipe-Ups Today",
                        style = MaterialTheme.typography.titleMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    SwipeBreakdownRow("Instagram Reels", state.todayStats.reelsSwipeCount, FulfillmentColors.CoralAlert)
                    SwipeBreakdownRow("YouTube Shorts", state.todayStats.shortsSwipeCount, FulfillmentColors.AmberWarning)
                    SwipeBreakdownRow("TikTok / Spotlight / Other", state.todayStats.otherShortFormSwipeCount, FulfillmentColors.SkyInfo)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Unlocks today: ${state.todayStats.unlockCount}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FulfillmentColors.AmberWarning,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Blocked attempts: ${state.todayStats.blockedAttemptCount}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FulfillmentColors.MintPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Focus streak: ${state.streakDays} day${if (state.streakDays == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FulfillmentColors.SkyInfo,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Est. time saved: ~${state.estimatedSavedMinutes}m",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FulfillmentColors.MintPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
                border = BorderStroke(1.dp, FulfillmentColors.Outline),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showWeekly) "7-Day App Hours" else "Today's App Hours",
                            style = MaterialTheme.typography.titleMedium,
                            color = FulfillmentColors.TextPrimary
                        )
                        Text(
                            text = "Total ${DateTimeUtils.formatDurationHoursDecimal(usage.totalScreenTimeMs)} (${DateTimeUtils.formatDurationMinutes(usage.totalScreenTimeMs / 60_000L)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = FulfillmentColors.MintPrimary
                        )
                    }

                    if (!state.permissions.usageStatsGranted) {
                        Text(
                            text = "Usage Access permission is required to read exact app hours.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FulfillmentColors.AmberWarning
                        )
                        TextButton(onClick = onOpenUsageAccessSettings) {
                            Text("Grant Usage Access", color = FulfillmentColors.MintPrimary)
                        }
                    } else if (usage.perAppUsage.isEmpty()) {
                        Text(
                            text = "No app usage recorded yet in this period.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FulfillmentColors.TextSecondary
                        )
                    }
                }
            }
        }

        if (state.permissions.usageStatsGranted && usage.perAppUsage.isNotEmpty()) {
            items(usage.perAppUsage.take(15), key = { it.packageName }) { app ->
                val fraction = (app.totalTimeMs.toFloat() / maxAppMs.toFloat()).coerceIn(0.03f, 1f)
                val barColor = if (app.isShortFormApp) FulfillmentColors.CoralAlert else FulfillmentColors.MintPrimary
                Card(
                    colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
                    border = BorderStroke(1.dp, FulfillmentColors.Outline),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = FulfillmentColors.TextPrimary
                            )
                            Text(
                                text = "${DateTimeUtils.formatDurationMinutes(app.totalMinutes)} (${DateTimeUtils.formatDurationHoursDecimal(app.totalTimeMs)})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = barColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(50)),
                            color = barColor,
                            trackColor = FulfillmentColors.SurfaceElevated
                        )
                    }
                }
            }
        }

        if (state.recentStats.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Days History",
                    style = MaterialTheme.typography.titleMedium,
                    color = FulfillmentColors.TextPrimary
                )
            }
            items(state.recentStats, key = { it.dateKey }) { day ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
                    border = BorderStroke(1.dp, FulfillmentColors.Outline),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(day.dateKey, color = FulfillmentColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${day.focusMinutes}m focused • ${day.blockedAttemptCount} blocked",
                                style = MaterialTheme.typography.labelMedium,
                                color = FulfillmentColors.TextSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${day.unlockCount} unlocks",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FulfillmentColors.AmberWarning
                            )
                            Text(
                                "${day.totalShortFormSwipes} swipes",
                                style = MaterialTheme.typography.labelMedium,
                                color = FulfillmentColors.CoralAlert
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeBreakdownRow(
    label: String,
    count: Int,
    color: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = FulfillmentColors.TextSecondary)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(FulfillmentColors.SurfaceElevated)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = "$count swipes",
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
