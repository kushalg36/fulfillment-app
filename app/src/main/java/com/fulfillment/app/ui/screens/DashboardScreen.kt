package com.fulfillment.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fulfillment.app.data.local.BreakJournalEntryEntity
import com.fulfillment.app.data.local.CalendarPromptStatus
import com.fulfillment.app.data.local.JournalDestination
import com.fulfillment.app.data.preferences.FocusSource
import com.fulfillment.app.domain.DateTimeUtils
import com.fulfillment.app.ui.FulfillmentUiState
import com.fulfillment.app.ui.theme.FulfillmentColors
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    state: FulfillmentUiState,
    onStartFocus: (minutes: Int, label: String) -> Unit,
    onStopFocusWithoutJournal: () -> Unit,
    onSubmitBreakJournal: (
        focusLabel: String,
        reason: String,
        reflectionNote: String,
        breakMinutes: Int,
        destination: JournalDestination,
        endSessionCompletely: Boolean
    ) -> Unit,
    onShareTodayJournalToKeep: () -> Unit,
    onDismissJournalFeedback: () -> Unit,
    onToggleAllowIgPosts: (Boolean) -> Unit,
    onToggleAllowLongYt: (Boolean) -> Unit,
    onToggleAlwaysBlock: (Boolean) -> Unit,
    onAcceptCalendarPrompt: (com.fulfillment.app.data.local.CalendarPromptEntity) -> Unit,
    onDismissCalendarPrompt: (com.fulfillment.app.data.local.CalendarPromptEntity) -> Unit,
    onOpenPermissionsSetup: () -> Unit
) {
    var selectedPresetMinutes by remember { mutableIntStateOf(25) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showBreakJournalDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.focusState.isFocusActive, state.focusState.endsAtMs) {
        while (state.focusState.isFocusActive) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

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
                        text = "Fulfillment",
                        style = MaterialTheme.typography.headlineMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = "Mindful focus • Zero brainrot",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                }
                StatusBadge(isFocusActive = state.focusState.isFocusActive)
            }
        }

        if (!state.permissions.allCoreGranted) {
            item {
                PermissionAlertBanner(onClick = onOpenPermissionsSetup)
            }
        }

        state.lastJournalFeedback?.let { msg ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = FulfillmentColors.MintSoft),
                    border = BorderStroke(1.dp, FulfillmentColors.MintPrimary),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, tint = FulfillmentColors.MintPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(msg, modifier = Modifier.weight(1f), color = FulfillmentColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = onDismissJournalFeedback) {
                            Text("OK", color = FulfillmentColors.MintPrimary)
                        }
                    }
                }
            }
        }

        item {
            FocusHeroCard(
                state = state,
                nowMs = nowMs,
                selectedPresetMinutes = selectedPresetMinutes,
                onSelectPreset = { selectedPresetMinutes = it },
                onStartFocus = onStartFocus,
                onTakeBreakOrStop = {
                    if (state.settings.requireJournalOnBreak) {
                        showBreakJournalDialog = true
                    } else {
                        onStopFocusWithoutJournal()
                    }
                }
            )
        }

        // Next upcoming calendar event prompt banner (within next 60 mins)
        val nextPrompt = state.calendarPrompts.firstOrNull { prompt ->
            prompt.status != CalendarPromptStatus.ACCEPTED &&
                prompt.status != CalendarPromptStatus.DISMISSED &&
                prompt.startTimeMs - System.currentTimeMillis() in -5 * 60_000L..60 * 60_000L
        }
        if (nextPrompt != null && !state.focusState.isFocusActive) {
            item {
                CalendarUpcomingBanner(
                    title = nextPrompt.title,
                    startTimeMs = nextPrompt.startTimeMs,
                    endTimeMs = nextPrompt.endTimeMs,
                    onFocusClick = { onAcceptCalendarPrompt(nextPrompt) },
                    onDismissClick = { onDismissCalendarPrompt(nextPrompt) }
                )
            }
        }

        item {
            Text(
                text = "Today's Mindful Telemetry",
                style = MaterialTheme.typography.titleMedium,
                color = FulfillmentColors.TextPrimary
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.LockOpen,
                        label = "Unlocks Today",
                        value = "${state.todayStats.unlockCount}",
                        subtext = "Goal < ${state.settings.dailyUnlockGoal}",
                        accent = FulfillmentColors.AmberWarning
                    )
                    MetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.SwipeUp,
                        label = "Reels & Shorts Swipes",
                        value = "${state.todayStats.totalShortFormSwipes}",
                        subtext = "IG ${state.todayStats.reelsSwipeCount} • YT ${state.todayStats.shortsSwipeCount}",
                        accent = FulfillmentColors.CoralAlert
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val screenFormatted = if (state.permissions.usageStatsGranted) {
                        DateTimeUtils.formatDurationHoursDecimal(state.todayUsage.totalScreenTimeMs)
                    } else {
                        "Grant access"
                    }
                    val minsFormatted = if (state.permissions.usageStatsGranted) {
                        DateTimeUtils.formatDurationMinutes(state.todayUsage.totalScreenTimeMs / 60_000L)
                    } else {
                        "Usage permission needed"
                    }
                    MetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.HourglassTop,
                        label = "Screen Hours",
                        value = screenFormatted,
                        subtext = minsFormatted,
                        accent = FulfillmentColors.SkyInfo
                    )
                    MetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Block,
                        label = "Brainrot Blocked",
                        value = "${state.todayStats.blockedAttemptCount}",
                        subtext = "~${state.estimatedSavedMinutes}m saved • ${state.streakDays}d streak",
                        accent = FulfillmentColors.MintPrimary
                    )
                }
            }
        }

        item {
            ProductiveAllowancesCard(
                allowIgPosts = state.settings.allowIgPostsInFocus,
                allowLongYt = state.settings.allowLongYtInFocus,
                alwaysBlockShortForm = state.settings.alwaysBlockShortForm,
                onToggleAllowIgPosts = onToggleAllowIgPosts,
                onToggleAllowLongYt = onToggleAllowLongYt,
                onToggleAlwaysBlock = onToggleAlwaysBlock
            )
        }

        val todayKey = DateTimeUtils.todayKey()
        val todayEntries = state.journalEntries.filter { it.dateKey == todayKey }
        if (todayEntries.isNotEmpty()) {
            item {
                TodayBreakJournalCard(
                    dateKey = todayKey,
                    entries = todayEntries,
                    onShareToKeep = onShareTodayJournalToKeep
                )
            }
        }
    }

    if (showBreakJournalDialog) {
        BreakJournalDialog(
            focusLabel = state.focusState.label.ifBlank { "Focus Mode" },
            defaultDestination = state.settings.journalDestination,
            isScheduleActive = state.focusState.source == FocusSource.SCHEDULE,
            onDismiss = { showBreakJournalDialog = false },
            onSubmit = { reason, reflection, breakMinutes, destination, endSessionCompletely ->
                onSubmitBreakJournal(
                    state.focusState.label.ifBlank { "Focus Mode" },
                    reason,
                    reflection,
                    breakMinutes,
                    destination,
                    endSessionCompletely
                )
                showBreakJournalDialog = false
            }
        )
    }
}

@Composable
private fun StatusBadge(isFocusActive: Boolean) {
    val bgColor by animateColorAsState(
        targetValue = if (isFocusActive) FulfillmentColors.MintSoft else FulfillmentColors.SurfaceElevated,
        label = "badgeBg"
    )
    val dotColor = if (isFocusActive) FulfillmentColors.MintPrimary else FulfillmentColors.TextSecondary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = if (isFocusActive) "Focus On" else "Standby",
            style = MaterialTheme.typography.labelMedium,
            color = if (isFocusActive) FulfillmentColors.MintPrimary else FulfillmentColors.TextSecondary
        )
    }
}

@Composable
private fun PermissionAlertBanner(onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B2113)),
        border = BorderStroke(1.dp, FulfillmentColors.AmberWarning.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = FulfillmentColors.AmberWarning,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Finish Permissions Setup",
                    style = MaterialTheme.typography.titleMedium,
                    color = FulfillmentColors.TextPrimary
                )
                Text(
                    text = "Enable Accessibility, Usage Access & Calendar so Fulfillment can restrict Reels/Shorts and track stats.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FulfillmentColors.TextSecondary
                )
            }
            TextButton(onClick = onClick) {
                Text("Setup", color = FulfillmentColors.AmberWarning, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FocusHeroCard(
    state: FulfillmentUiState,
    nowMs: Long,
    selectedPresetMinutes: Int,
    onSelectPreset: (Int) -> Unit,
    onStartFocus: (Int, String) -> Unit,
    onTakeBreakOrStop: () -> Unit
) {
    val active = state.focusState.isFocusActive
    val borderColor = if (active) FulfillmentColors.MintPrimary else FulfillmentColors.Outline

    Card(
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (active) FulfillmentColors.MintSoft else FulfillmentColors.SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (active) FulfillmentColors.MintPrimary else FulfillmentColors.TextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (active) state.focusState.label.ifBlank { "Focus Mode Active" } else "Ready to Focus",
                        style = MaterialTheme.typography.titleLarge,
                        color = FulfillmentColors.TextPrimary
                    )
                    val subtitle = if (active) {
                        val remainingMs = (state.focusState.endsAtMs - nowMs).coerceAtLeast(0L)
                        when {
                            state.focusState.source == FocusSource.SCHEDULE -> "Scheduled Focus active • Short-form restricted"
                            state.focusState.endsAtMs > 0L -> {
                                val mins = remainingMs / 60_000L
                                val secs = (remainingMs % 60_000L) / 1000L
                                "Ends in %02d:%02d • Reels & Shorts blocked".format(mins, secs)
                            }
                            else -> "Active until turned off • Reels & Shorts blocked"
                        }
                    } else {
                        "Restricts Reels, Shorts & brainrot while keeping productive posts/videos"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (active) FulfillmentColors.MintPrimary else FulfillmentColors.TextSecondary
                    )
                }
            }

            if (!active) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(25 to "25m", 45 to "45m", 60 to "60m", 0 to "Until Off")
                    presets.forEach { (mins, label) ->
                        FilterChip(
                            selected = selectedPresetMinutes == mins,
                            onClick = { onSelectPreset(mins) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FulfillmentColors.MintSoft,
                                selectedLabelColor = FulfillmentColors.MintPrimary
                            )
                        )
                    }
                }

                Button(
                    onClick = {
                        val label = if (selectedPresetMinutes > 0) "${selectedPresetMinutes}m Deep Focus" else "Deep Focus"
                        onStartFocus(selectedPresetMinutes, label)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FulfillmentColors.MintPrimary,
                        contentColor = FulfillmentColors.Background
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Start Focus Mode", fontWeight = FontWeight.Bold)
                }
            } else {
                val strictLocked = state.settings.strictModeEnabled
                OutlinedButton(
                    onClick = onTakeBreakOrStop,
                    enabled = !strictLocked,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (strictLocked) FulfillmentColors.Outline else FulfillmentColors.CoralAlert.copy(alpha = 0.7f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FulfillmentColors.CoralAlert)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            strictLocked -> "Strict Mode Locked Until Session Ends"
                            state.settings.requireJournalOnBreak -> "Write Journal to Take Break / End"
                            state.focusState.source == FocusSource.SCHEDULE -> "Schedule Active (Manage in Schedule Tab)"
                            else -> "End Focus Session"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarUpcomingBanner(
    title: String,
    startTimeMs: Long,
    endTimeMs: Long,
    onFocusClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.SurfaceElevated),
        border = BorderStroke(1.dp, FulfillmentColors.SkyInfo.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = FulfillmentColors.SkyInfo)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Upcoming Event: $title",
                        style = MaterialTheme.typography.titleMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = "${DateTimeUtils.formatEpochTime(startTimeMs)} – ${DateTimeUtils.formatEpochTime(endTimeMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onFocusClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FulfillmentColors.MintPrimary,
                        contentColor = FulfillmentColors.Background
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Focus During Event", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDismissClick) {
                    Text("Not Now", color = FulfillmentColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    subtext: String,
    accent: Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
        border = BorderStroke(1.dp, FulfillmentColors.Outline),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = FulfillmentColors.TextSecondary
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = FulfillmentColors.TextPrimary
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelMedium,
                color = accent.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun ProductiveAllowancesCard(
    allowIgPosts: Boolean,
    allowLongYt: Boolean,
    alwaysBlockShortForm: Boolean,
    onToggleAllowIgPosts: (Boolean) -> Unit,
    onToggleAllowLongYt: (Boolean) -> Unit,
    onToggleAlwaysBlock: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
        border = BorderStroke(1.dp, FulfillmentColors.Outline),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = FulfillmentColors.MintPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Selective Content Controls",
                    style = MaterialTheme.typography.titleMedium,
                    color = FulfillmentColors.TextPrimary
                )
            }

            ToggleRow(
                title = "Allow Instagram Posts & DMs",
                subtitle = "Blocks IG Reels only; feed posts & messages stay accessible",
                checked = allowIgPosts,
                onCheckedChange = onToggleAllowIgPosts
            )
            ToggleRow(
                title = "Allow Long-Form YouTube",
                subtitle = "Blocks YT Shorts only; full-length videos stay accessible",
                checked = allowLongYt,
                onCheckedChange = onToggleAllowLongYt
            )
            ToggleRow(
                title = "Always Restrict Short-Form",
                subtitle = "Block Reels & Shorts even when Focus Mode is off",
                checked = alwaysBlockShortForm,
                onCheckedChange = onToggleAlwaysBlock
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = FulfillmentColors.TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = FulfillmentColors.Background,
                checkedTrackColor = FulfillmentColors.MintPrimary
            )
        )
    }
}

@Composable
private fun TodayBreakJournalCard(
    dateKey: String,
    entries: List<BreakJournalEntryEntity>,
    onShareToKeep: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
        border = BorderStroke(1.dp, FulfillmentColors.Outline),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Break Journal • $dateKey",
                        style = MaterialTheme.typography.titleMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = "${entries.size} entries appended to today's file",
                        style = MaterialTheme.typography.labelMedium,
                        color = FulfillmentColors.MintPrimary
                    )
                }
                TextButton(onClick = onShareToKeep) {
                    Text("Send to Keep", color = FulfillmentColors.SkyInfo, fontWeight = FontWeight.Bold)
                }
            }

            entries.sortedBy { it.timestampMs }.forEach { entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(FulfillmentColors.SurfaceElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${DateTimeUtils.formatEpochTime(entry.timestampMs)} • ${entry.reason} (${entry.breakMinutes}m)",
                        style = MaterialTheme.typography.labelMedium,
                        color = FulfillmentColors.MintPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (entry.reflectionNote.isNotBlank()) {
                        Text(
                            text = entry.reflectionNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = FulfillmentColors.TextPrimary
                        )
                    }
                    Text(
                        text = "Destination: ${entry.destination.name} (${entry.syncStatus.name})",
                        style = MaterialTheme.typography.labelMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BreakJournalDialog(
    focusLabel: String,
    defaultDestination: JournalDestination,
    isScheduleActive: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        reason: String,
        reflection: String,
        breakMinutes: Int,
        destination: JournalDestination,
        endSessionCompletely: Boolean
    ) -> Unit
) {
    var reason by remember { mutableStateOf("Quick mental reset") }
    var reflection by remember { mutableStateOf("") }
    var breakMinutes by remember { mutableIntStateOf(5) }
    var destination by remember { mutableStateOf(defaultDestination) }
    var endSessionCompletely by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FulfillmentColors.Surface,
        title = {
            Column {
                Text("Break Journal", color = FulfillmentColors.TextPrimary)
                Text(
                    text = "Appended to today's file (${DateTimeUtils.todayKey()}) • $focusLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = FulfillmentColors.TextSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Quick mental reset", "Important message", "Tired / eyes strain", "Task finished").forEach { preset ->
                        FilterChip(
                            selected = reason == preset,
                            onClick = { reason = preset },
                            label = { Text(preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FulfillmentColors.MintSoft,
                                selectedLabelColor = FulfillmentColors.MintPrimary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = reflection,
                    onValueChange = { reflection = it },
                    label = { Text("Write a short reflection before breaking") },
                    placeholder = { Text("Why are you pausing Focus Mode?") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15).forEach { mins ->
                        FilterChip(
                            selected = !endSessionCompletely && breakMinutes == mins,
                            onClick = {
                                endSessionCompletely = false
                                breakMinutes = mins
                            },
                            label = { Text("${mins}m Break") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FulfillmentColors.MintSoft,
                                selectedLabelColor = FulfillmentColors.MintPrimary
                            )
                        )
                    }
                    if (!isScheduleActive) {
                        FilterChip(
                            selected = endSessionCompletely,
                            onClick = { endSessionCompletely = true },
                            label = { Text("End Focus") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FulfillmentColors.CoralAlert.copy(alpha = 0.25f),
                                selectedLabelColor = FulfillmentColors.CoralAlert
                            )
                        )
                    }
                }

                Text("Save & Append To:", style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        JournalDestination.GOOGLE_KEEP to "Google Keep",
                        JournalDestination.NOTION to "Notion",
                        JournalDestination.LOCAL_FILE to "Daily File"
                    ).forEach { (dest, label) ->
                        FilterChip(
                            selected = destination == dest,
                            onClick = { destination = dest },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FulfillmentColors.MintSoft,
                                selectedLabelColor = FulfillmentColors.MintPrimary
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason, reflection, breakMinutes, destination, endSessionCompletely) },
                enabled = reflection.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FulfillmentColors.MintPrimary,
                    contentColor = FulfillmentColors.Background
                )
            ) {
                Text("Save & Take Break", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Stay Focused", color = FulfillmentColors.TextSecondary)
            }
        }
    )
}
