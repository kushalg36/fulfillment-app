package com.fulfillment.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fulfillment.app.data.local.CalendarPromptEntity
import com.fulfillment.app.data.local.CalendarPromptStatus
import com.fulfillment.app.data.local.FocusScheduleEntity
import com.fulfillment.app.domain.DateTimeUtils
import com.fulfillment.app.ui.FulfillmentUiState
import com.fulfillment.app.ui.theme.FulfillmentColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(
    state: FulfillmentUiState,
    onCreateSchedule: (name: String, startMin: Int, endMin: Int, daysMask: Int, shortFormOnly: Boolean) -> Unit,
    onToggleSchedule: (id: Long, enabled: Boolean) -> Unit,
    onDeleteSchedule: (id: Long) -> Unit,
    onToggleCalendarPrompt: (Boolean) -> Unit,
    onChangeCalendarLeadMinutes: (Int) -> Unit,
    onSyncCalendarNow: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onAcceptCalendarPrompt: (CalendarPromptEntity) -> Unit,
    onDismissCalendarPrompt: (CalendarPromptEntity) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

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
                        text = "Schedules & Calendar",
                        style = MaterialTheme.typography.headlineMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = "Automate Focus Mode & 15-min calendar prompts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FulfillmentColors.MintPrimary,
                        contentColor = FulfillmentColors.Background
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("New", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Text(
                text = "Focus Schedules",
                style = MaterialTheme.typography.titleMedium,
                color = FulfillmentColors.TextPrimary
            )
        }

        if (state.schedules.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
                    border = BorderStroke(1.dp, FulfillmentColors.Outline),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        text = "No schedules yet. Tap + New to automate Focus Mode.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FulfillmentColors.TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(state.schedules, key = { it.id }) { schedule ->
                val isActiveNow = state.focusState.activeSchedule?.id == schedule.id
                val lockedByStrict = state.settings.strictModeEnabled && isActiveNow
                ScheduleItemCard(
                    schedule = schedule,
                    isActiveNow = isActiveNow,
                    lockedByStrict = lockedByStrict,
                    onToggle = { onToggleSchedule(schedule.id, it) },
                    onDelete = { onDeleteSchedule(schedule.id) }
                )
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
                border = BorderStroke(1.dp, FulfillmentColors.Outline),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = FulfillmentColors.SkyInfo)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Calendar Pre-Event Focus Prompt",
                                style = MaterialTheme.typography.titleMedium,
                                color = FulfillmentColors.TextPrimary
                            )
                            Text(
                                text = "Ask ${state.settings.calendarLeadMinutes} mins before planned events if you want to focus",
                                style = MaterialTheme.typography.labelMedium,
                                color = FulfillmentColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = state.settings.calendarAutoPromptEnabled,
                            onCheckedChange = onToggleCalendarPrompt,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = FulfillmentColors.Background,
                                checkedTrackColor = FulfillmentColors.MintPrimary
                            )
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = state.settings.calendarLeadMinutes == mins,
                                onClick = { onChangeCalendarLeadMinutes(mins) },
                                label = { Text("${mins}m before") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FulfillmentColors.MintSoft,
                                    selectedLabelColor = FulfillmentColors.MintPrimary
                                )
                            )
                        }
                    }

                    if (!state.permissions.calendarGranted) {
                        Button(
                            onClick = onRequestCalendarPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FulfillmentColors.SkyInfo,
                                contentColor = FulfillmentColors.Background
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Grant Calendar Access", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onSyncCalendarNow,
                            enabled = !state.isSyncingCalendar,
                            border = BorderStroke(1.dp, FulfillmentColors.Outline),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = FulfillmentColors.MintPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.isSyncingCalendar) "Syncing..." else "Sync Calendar Events",
                                color = FulfillmentColors.MintPrimary
                            )
                        }
                    }
                }
            }
        }

        if (state.permissions.calendarGranted) {
            item {
                Text(
                    text = "Upcoming Calendar Events (Next 24h)",
                    style = MaterialTheme.typography.titleMedium,
                    color = FulfillmentColors.TextPrimary
                )
            }

            if (state.calendarPrompts.isEmpty()) {
                item {
                    Text(
                        text = "No upcoming non-all-day events found in the next 24 hours.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                }
            } else {
                items(state.calendarPrompts, key = { it.eventKey }) { prompt ->
                    CalendarPromptCard(
                        prompt = prompt,
                        onFocus = { onAcceptCalendarPrompt(prompt) },
                        onDismiss = { onDismissCalendarPrompt(prompt) }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateScheduleDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, startMin, endMin, mask, shortFormOnly ->
                onCreateSchedule(name, startMin, endMin, mask, shortFormOnly)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun ScheduleItemCard(
    schedule: FocusScheduleEntity,
    isActiveNow: Boolean,
    lockedByStrict: Boolean,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
        border = BorderStroke(
            1.dp,
            if (schedule.isEnabled) FulfillmentColors.MintPrimary.copy(alpha = 0.5f) else FulfillmentColors.Outline
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (lockedByStrict) Icons.Rounded.Lock else Icons.Rounded.Schedule,
                contentDescription = null,
                tint = if (schedule.isEnabled) FulfillmentColors.MintPrimary else FulfillmentColors.TextSecondary
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = schedule.name + if (isActiveNow) " • Active" else "",
                    style = MaterialTheme.typography.titleMedium,
                    color = FulfillmentColors.TextPrimary
                )
                Text(
                    text = "${DateTimeUtils.formatMinutesOfDay(schedule.startMinuteOfDay)} – ${DateTimeUtils.formatMinutesOfDay(schedule.endMinuteOfDay)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FulfillmentColors.MintPrimary
                )
                Text(
                    text = "${DateTimeUtils.formatDaysMask(schedule.daysOfWeekMask)} • " +
                        (if (schedule.blockShortFormOnly) "Short-form restricted" else "Strict app block") +
                        if (lockedByStrict) " • Locked (Strict Mode)" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (lockedByStrict) FulfillmentColors.AmberWarning else FulfillmentColors.TextSecondary
                )
            }
            IconButton(onClick = onDelete, enabled = !lockedByStrict) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Delete schedule",
                    tint = if (lockedByStrict) FulfillmentColors.Outline else FulfillmentColors.TextSecondary
                )
            }
            Switch(
                checked = schedule.isEnabled,
                enabled = !lockedByStrict,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = FulfillmentColors.Background,
                    checkedTrackColor = FulfillmentColors.MintPrimary
                )
            )
        }
    }
}

@Composable
private fun CalendarPromptCard(
    prompt: CalendarPromptEntity,
    onFocus: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
        border = BorderStroke(1.dp, FulfillmentColors.Outline),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prompt.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = "${DateTimeUtils.formatEpochTime(prompt.startTimeMs)} – ${DateTimeUtils.formatEpochTime(prompt.endTimeMs)} • ${prompt.calendarName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                }
                val badgeText = when (prompt.status) {
                    CalendarPromptStatus.ACCEPTED -> "Focus Planned"
                    CalendarPromptStatus.DISMISSED -> "Skipped"
                    CalendarPromptStatus.NOTIFIED -> "Prompted"
                    CalendarPromptStatus.SNOOZED -> "Snoozed"
                    CalendarPromptStatus.PENDING -> "15m Reminder Set"
                }
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (prompt.status) {
                        CalendarPromptStatus.ACCEPTED -> FulfillmentColors.MintPrimary
                        CalendarPromptStatus.DISMISSED -> FulfillmentColors.TextSecondary
                        else -> FulfillmentColors.SkyInfo
                    }
                )
            }

            if (prompt.status != CalendarPromptStatus.ACCEPTED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onFocus) {
                        Text("Focus for Event", color = FulfillmentColors.MintPrimary, fontWeight = FontWeight.Bold)
                    }
                    if (prompt.status != CalendarPromptStatus.DISMISSED) {
                        TextButton(onClick = onDismiss) {
                            Text("Skip", color = FulfillmentColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateScheduleDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, startMin: Int, endMin: Int, daysMask: Int, shortFormOnly: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("Study / Deep Work") }
    var startHour by remember { mutableIntStateOf(9) }
    var startMin by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(12) }
    var endMin by remember { mutableIntStateOf(0) }
    var daysMask by remember { mutableIntStateOf(0b0011111) }
    var shortFormOnly by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FulfillmentColors.Surface,
        title = { Text("Create Focus Schedule", color = FulfillmentColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Schedule Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                TimeAdjustRow(
                    label = "Start",
                    hour = startHour,
                    minute = startMin,
                    onHourChange = { startHour = (it + 24) % 24 },
                    onMinuteChange = { startMin = (it + 60) % 60 }
                )
                TimeAdjustRow(
                    label = "End",
                    hour = endHour,
                    minute = endMin,
                    onHourChange = { endHour = (it + 24) % 24 },
                    onMinuteChange = { endMin = (it + 60) % 60 }
                )

                Text("Active Days", style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
                    dayLabels.forEachIndexed { idx, label ->
                        val bit = 1 shl idx
                        val selected = (daysMask and bit) != 0
                        FilterChip(
                            selected = selected,
                            onClick = { daysMask = daysMask xor bit },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FulfillmentColors.MintSoft,
                                selectedLabelColor = FulfillmentColors.MintPrimary
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Short-Form Only", color = FulfillmentColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text("Allow IG posts & long YT", color = FulfillmentColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                    }
                    Switch(
                        checked = shortFormOnly,
                        onCheckedChange = { shortFormOnly = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        startHour * 60 + startMin,
                        endHour * 60 + endMin,
                        daysMask,
                        shortFormOnly
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = FulfillmentColors.MintPrimary,
                    contentColor = FulfillmentColors.Background
                )
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = FulfillmentColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun TimeAdjustRow(
    label: String,
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = FulfillmentColors.TextSecondary, modifier = Modifier.width(48.dp))
        Text(
            text = DateTimeUtils.formatMinutesOfDay(hour * 60 + minute),
            color = FulfillmentColors.TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = { onHourChange(hour - 1) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("-1h")
            }
            OutlinedButton(onClick = { onHourChange(hour + 1) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("+1h")
            }
            OutlinedButton(onClick = { onMinuteChange(minute + 15) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("+15m")
            }
        }
    }
}
