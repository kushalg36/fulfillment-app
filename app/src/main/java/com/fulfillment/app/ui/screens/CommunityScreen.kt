package com.fulfillment.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fulfillment.app.data.local.InviteStatus
import com.fulfillment.app.data.local.LeaderboardEntryEntity
import com.fulfillment.app.data.local.StudyGroupEntity
import com.fulfillment.app.data.local.StudyGroupMemberEntity
import com.fulfillment.app.domain.DateTimeUtils
import com.fulfillment.app.domain.LeaderboardAudience
import com.fulfillment.app.domain.LeaderboardMetric
import com.fulfillment.app.service.DeviceContact
import com.fulfillment.app.ui.FulfillmentUiState
import com.fulfillment.app.ui.theme.FulfillmentColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityScreen(
    state: FulfillmentUiState,
    onSelectAudience: (LeaderboardAudience) -> Unit,
    onSelectMetric: (LeaderboardMetric) -> Unit,
    onCreateGroup: (name: String, subject: String, goalMinutes: Int) -> Unit,
    onJoinGroup: (inviteCode: String) -> Unit,
    onInviteContact: (group: StudyGroupEntity, contact: DeviceContact) -> Unit,
    onShareGroupCode: (StudyGroupEntity) -> Unit,
    onRefreshCommunity: () -> Unit,
    onClearCommunityFeedback: () -> Unit,
    onRequestContactsPermission: () -> Unit
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Leaderboard, 1 = Study Groups
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showJoinGroupDialog by remember { mutableStateOf(false) }
    var inviteTargetGroup by remember { mutableStateOf<StudyGroupEntity?>(null) }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Groups & Leaderboard",
                        style = MaterialTheme.typography.headlineMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = if (state.settings.isSupabaseConfigured) {
                            "Live Supabase sync active"
                        } else {
                            "Local mode • Connect Supabase in Rules for multi-device sync"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.settings.isSupabaseConfigured) FulfillmentColors.MintPrimary else FulfillmentColors.TextSecondary
                    )
                }
                IconButton(onClick = onRefreshCommunity, enabled = !state.isSyncingCommunity) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Sync leaderboard",
                        tint = FulfillmentColors.MintPrimary
                    )
                }
            }
        }

        state.communityFeedback?.let { feedback ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = FulfillmentColors.SurfaceElevated),
                    border = BorderStroke(1.dp, FulfillmentColors.MintPrimary.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = feedback,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = FulfillmentColors.TextPrimary
                        )
                        TextButton(onClick = onClearCommunityFeedback) {
                            Text("OK", color = FulfillmentColors.MintPrimary)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    leadingIcon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Leaderboard") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FulfillmentColors.MintSoft,
                        selectedLabelColor = FulfillmentColors.MintPrimary
                    )
                )
                FilterChip(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Study Focus Groups (${state.studyGroups.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FulfillmentColors.MintSoft,
                        selectedLabelColor = FulfillmentColors.MintPrimary
                    )
                )
            }
        }

        if (selectedSection == 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
                    border = BorderStroke(1.dp, FulfillmentColors.Outline),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Audience Filter", style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.leaderboardAudience == LeaderboardAudience.ALL_ACTIVE_USERS,
                                onClick = { onSelectAudience(LeaderboardAudience.ALL_ACTIVE_USERS) },
                                leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("All Active Users") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FulfillmentColors.MintSoft,
                                    selectedLabelColor = FulfillmentColors.MintPrimary
                                )
                            )
                            FilterChip(
                                selected = state.leaderboardAudience == LeaderboardAudience.CONTACTS_ONLY,
                                onClick = { onSelectAudience(LeaderboardAudience.CONTACTS_ONLY) },
                                leadingIcon = { Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Contacts Only") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FulfillmentColors.MintSoft,
                                    selectedLabelColor = FulfillmentColors.MintPrimary
                                )
                            )
                        }

                        Text("Rank By", style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.leaderboardMetric == LeaderboardMetric.MOST_FOCUS_TIME,
                                onClick = { onSelectMetric(LeaderboardMetric.MOST_FOCUS_TIME) },
                                label = { Text("Most Focus Time") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FulfillmentColors.MintSoft,
                                    selectedLabelColor = FulfillmentColors.MintPrimary
                                )
                            )
                            FilterChip(
                                selected = state.leaderboardMetric == LeaderboardMetric.LEAST_SCREEN_TIME,
                                onClick = { onSelectMetric(LeaderboardMetric.LEAST_SCREEN_TIME) },
                                label = { Text("Least Screen Time") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FulfillmentColors.MintSoft,
                                    selectedLabelColor = FulfillmentColors.MintPrimary
                                )
                            )
                        }

                        if (state.leaderboardAudience == LeaderboardAudience.CONTACTS_ONLY && !state.permissions.contactsGranted) {
                            OutlinedButton(
                                onClick = onRequestContactsPermission,
                                border = BorderStroke(1.dp, FulfillmentColors.SkyInfo)
                            ) {
                                Icon(Icons.Rounded.Contacts, contentDescription = null, tint = FulfillmentColors.SkyInfo)
                                Spacer(Modifier.width(8.dp))
                                Text("Allow Contacts to Match Friends", color = FulfillmentColors.SkyInfo)
                            }
                        }
                    }
                }
            }

            val ranked = state.rankedLeaderboard
            if (ranked.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
                        border = BorderStroke(1.dp, FulfillmentColors.Outline),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "No contacts on the leaderboard yet. Invite friends from your contacts in Study Focus Groups!",
                            color = FulfillmentColors.TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(ranked, key = { _, entry -> entry.userId }) { index, entry ->
                    LeaderboardRowCard(
                        rank = index + 1,
                        entry = entry,
                        metric = state.leaderboardMetric
                    )
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showCreateGroupDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FulfillmentColors.MintPrimary,
                            contentColor = FulfillmentColors.Background
                        )
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Create Group", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showJoinGroupDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, FulfillmentColors.Outline)
                    ) {
                        Text("Join via Code", color = FulfillmentColors.TextPrimary)
                    }
                }
            }

            if (!state.permissions.contactsGranted) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.SurfaceElevated),
                        border = BorderStroke(1.dp, FulfillmentColors.SkyInfo.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Contacts, contentDescription = null, tint = FulfillmentColors.SkyInfo)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Invite from Contacts", color = FulfillmentColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text("Grant Contacts access to pick friends directly.", style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
                            }
                            TextButton(onClick = onRequestContactsPermission) {
                                Text("Allow", color = FulfillmentColors.SkyInfo, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            items(state.studyGroups, key = { it.id }) { group ->
                val members = state.studyGroupMembers.filter { it.groupId == group.id }
                StudyGroupCard(
                    group = group,
                    members = members,
                    onShareCode = { onShareGroupCode(group) },
                    onInviteFromContacts = {
                        if (!state.permissions.contactsGranted) {
                            onRequestContactsPermission()
                        } else {
                            inviteTargetGroup = group
                        }
                    }
                )
            }
        }
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { name, subject, goal ->
                onCreateGroup(name, subject, goal)
                showCreateGroupDialog = false
            }
        )
    }

    if (showJoinGroupDialog) {
        JoinGroupDialog(
            onDismiss = { showJoinGroupDialog = false },
            onJoin = { code ->
                onJoinGroup(code)
                showJoinGroupDialog = false
            }
        )
    }

    inviteTargetGroup?.let { targetGroup ->
        InviteContactsDialog(
            group = targetGroup,
            contacts = state.deviceContacts,
            alreadyInvitedPhones = state.studyGroupMembers
                .filter { it.groupId == targetGroup.id }
                .map { it.phoneNumber }
                .toSet(),
            onDismiss = { inviteTargetGroup = null },
            onInvite = { contact ->
                onInviteContact(targetGroup, contact)
            }
        )
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    entry: LeaderboardEntryEntity,
    metric: LeaderboardMetric
) {
    val rankColor = when (rank) {
        1 -> FulfillmentColors.MintPrimary
        2 -> FulfillmentColors.SkyInfo
        3 -> FulfillmentColors.AmberWarning
        else -> FulfillmentColors.TextSecondary
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (entry.isCurrentUser) FulfillmentColors.MintSoft.copy(alpha = 0.45f) else FulfillmentColors.Surface
        ),
        border = BorderStroke(
            1.dp,
            if (entry.isCurrentUser) FulfillmentColors.MintPrimary else FulfillmentColors.Outline
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(FulfillmentColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Text("#$rank", color = rankColor, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (entry.isCurrentUser) "${entry.displayName} (You)" else entry.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    if (entry.isInContacts && !entry.isCurrentUser) {
                        Text(
                            text = "• Contact",
                            style = MaterialTheme.typography.labelMedium,
                            color = FulfillmentColors.SkyInfo
                        )
                    }
                }
                Text(
                    text = "${entry.currentStatusLabel} • ${entry.focusStreakDays}d streak",
                    style = MaterialTheme.typography.labelMedium,
                    color = FulfillmentColors.TextSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val primaryMetricText = if (metric == LeaderboardMetric.MOST_FOCUS_TIME) {
                    "${DateTimeUtils.formatDurationMinutes(entry.focusMinutesToday.toLong())} focus"
                } else {
                    "${DateTimeUtils.formatDurationMinutes(entry.screenMinutesToday.toLong())} screen"
                }
                val secondaryMetricText = if (metric == LeaderboardMetric.MOST_FOCUS_TIME) {
                    "${DateTimeUtils.formatDurationMinutes(entry.screenMinutesToday.toLong())} screen"
                } else {
                    "${DateTimeUtils.formatDurationMinutes(entry.focusMinutesToday.toLong())} focus"
                }
                Text(
                    text = primaryMetricText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = FulfillmentColors.MintPrimary
                )
                Text(
                    text = secondaryMetricText,
                    style = MaterialTheme.typography.labelMedium,
                    color = FulfillmentColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun StudyGroupCard(
    group: StudyGroupEntity,
    members: List<StudyGroupMemberEntity>,
    onShareCode: () -> Unit,
    onInviteFromContacts: () -> Unit
) {
    val totalFocusMins = members.sumOf { it.todayFocusMinutes }
    Card(
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
        border = BorderStroke(1.dp, FulfillmentColors.Outline),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(group.name, style = MaterialTheme.typography.titleLarge, color = FulfillmentColors.TextPrimary)
                    Text(
                        text = "${group.subject} • Code: ${group.inviteCode} • Goal: ${DateTimeUtils.formatDurationMinutes(group.dailyGoalMinutes.toLong())}/day",
                        style = MaterialTheme.typography.labelMedium,
                        color = FulfillmentColors.MintPrimary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShareCode) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Share invite code",
                            tint = FulfillmentColors.SkyInfo
                        )
                    }
                    OutlinedButton(
                        onClick = onInviteFromContacts,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FulfillmentColors.MintPrimary)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = FulfillmentColors.MintPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Invite", color = FulfillmentColors.MintPrimary)
                    }
                }
            }

            Text(
                text = "Group Focus Today: ${DateTimeUtils.formatDurationMinutes(totalFocusMins.toLong())} across ${members.size} members",
                style = MaterialTheme.typography.bodyMedium,
                color = FulfillmentColors.TextSecondary
            )

            members.forEach { member ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(FulfillmentColors.SurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (member.isCurrentUser) "${member.displayName} (You)" else member.displayName,
                            color = FulfillmentColors.TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = when {
                                member.isFocusingNow -> "Focusing now"
                                member.inviteStatus == InviteStatus.INVITED_VIA_CONTACT -> "Invited from contacts"
                                else -> "Active member"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (member.isFocusingNow) FulfillmentColors.MintPrimary else FulfillmentColors.TextSecondary
                        )
                    }
                    Text(
                        text = if (member.inviteStatus == InviteStatus.INVITED_VIA_CONTACT && member.todayFocusMinutes == 0) {
                            "Pending"
                        } else {
                            "${DateTimeUtils.formatDurationMinutes(member.todayFocusMinutes.toLong())} focus"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (member.inviteStatus == InviteStatus.INVITED_VIA_CONTACT && member.todayFocusMinutes == 0) {
                            FulfillmentColors.TextSecondary
                        } else {
                            FulfillmentColors.MintPrimary
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateGroupDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, subject: String, goalMinutes: Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Exam / Coding Sprint") }
    var goalHours by remember { mutableIntStateOf(2) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FulfillmentColors.Surface,
        title = { Text("Create Study Focus Group", color = FulfillmentColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Group Name") },
                    placeholder = { Text("e.g., Late Night Coders") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Focus Subject / Goal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daily Target: ${goalHours}h", color = FulfillmentColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { if (goalHours > 1) goalHours-- }) { Text("-1h") }
                        OutlinedButton(onClick = { if (goalHours < 12) goalHours++ }) { Text("+1h") }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, subject, goalHours * 60) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = FulfillmentColors.MintPrimary,
                    contentColor = FulfillmentColors.Background
                )
            ) {
                Text("Create", fontWeight = FontWeight.Bold)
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
private fun JoinGroupDialog(
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FulfillmentColors.Surface,
        title = { Text("Join Study Group", color = FulfillmentColors.TextPrimary) },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Invite Code") },
                placeholder = { Text("e.g., FL-4821") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                enabled = code.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FulfillmentColors.MintPrimary,
                    contentColor = FulfillmentColors.Background
                )
            ) {
                Text("Join", fontWeight = FontWeight.Bold)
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
private fun InviteContactsDialog(
    group: StudyGroupEntity,
    contacts: List<DeviceContact>,
    alreadyInvitedPhones: Set<String>,
    onDismiss: () -> Unit,
    onInvite: (DeviceContact) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(contacts, query) {
        if (query.isBlank()) contacts
        else contacts.filter {
            it.name.contains(query, ignoreCase = true) || it.phoneNumber.contains(query)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FulfillmentColors.Surface,
        title = { Text("Invite Contacts to ${group.name}", color = FulfillmentColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search contacts") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "No contacts found. Make sure contacts permission is granted.",
                        color = FulfillmentColors.TextSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered.take(40), key = { it.normalizedPhone }) { contact ->
                            val invited = contact.phoneNumber in alreadyInvitedPhones
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(FulfillmentColors.SurfaceElevated)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.name, color = FulfillmentColors.TextPrimary, fontWeight = FontWeight.Medium)
                                    Text(contact.phoneNumber, style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
                                }
                                TextButton(
                                    onClick = { onInvite(contact) },
                                    enabled = !invited
                                ) {
                                    Text(
                                        text = if (invited) "Invited" else "Invite",
                                        color = if (invited) FulfillmentColors.TextSecondary else FulfillmentColors.MintPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = FulfillmentColors.MintPrimary)
            }
        }
    )
}
