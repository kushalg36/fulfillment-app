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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fulfillment.app.data.local.AppRuleEntity
import com.fulfillment.app.data.local.AppRuleMode
import com.fulfillment.app.data.local.JournalDestination
import com.fulfillment.app.ui.FulfillmentUiState
import com.fulfillment.app.ui.InstalledAppOption
import com.fulfillment.app.ui.theme.FulfillmentColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    state: FulfillmentUiState,
    onUpdateRuleMode: (packageName: String, appName: String, mode: AppRuleMode, isShortFormCapable: Boolean) -> Unit,
    onSetBreathingDelay: (Int) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onToggleRequireJournalOnBreak: (Boolean) -> Unit,
    onSelectJournalDestination: (JournalDestination) -> Unit,
    onSaveNotionConfig: (token: String, parentId: String) -> Unit,
    onTestNotionConnection: (token: String, parentId: String) -> Unit,
    onSaveSupabaseConfig: (url: String, anonKey: String, phone: String) -> Unit,
    onTestSupabaseConnection: (url: String, anonKey: String) -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit
) {
    var showAddAppDialog by remember { mutableStateOf(false) }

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
                        text = "App Rules & Setup",
                        style = MaterialTheme.typography.headlineMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = "Control short-form vs full app restrictions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                }
                Button(
                    onClick = { showAddAppDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FulfillmentColors.MintPrimary,
                        contentColor = FulfillmentColors.Background
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("App", fontWeight = FontWeight.Bold)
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
                        text = "Required Android Permissions",
                        style = MaterialTheme.typography.titleMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    PermissionRow(
                        title = "Accessibility Service",
                        subtitle = "Detects Reels/Shorts & counts swipe-ups",
                        granted = state.permissions.accessibilityEnabled,
                        onAction = onOpenAccessibilitySettings
                    )
                    PermissionRow(
                        title = "Usage Access",
                        subtitle = "Reads hours spent in each app",
                        granted = state.permissions.usageStatsGranted,
                        onAction = onOpenUsageAccessSettings
                    )
                    PermissionRow(
                        title = "Calendar Read Access",
                        subtitle = "Reads events for 15-min pre-event Focus prompts",
                        granted = state.permissions.calendarGranted,
                        onAction = onRequestCalendarPermission
                    )
                    PermissionRow(
                        title = "Contacts Access",
                        subtitle = "Invite friends to Study Groups & filter leaderboard",
                        granted = state.permissions.contactsGranted,
                        onAction = onRequestContactsPermission
                    )
                    PermissionRow(
                        title = "Notifications",
                        subtitle = "Unlocks monitor & Calendar Focus prompts",
                        granted = state.permissions.notificationsGranted,
                        onAction = onRequestNotificationPermission
                    )
                    PermissionRow(
                        title = "Exact Alarms",
                        subtitle = "Fires schedules & 15-min reminders on time",
                        granted = state.permissions.exactAlarmGranted,
                        onAction = onOpenExactAlarmSettings
                    )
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
                    Text(
                        text = "Mindful Pause Delay",
                        style = MaterialTheme.typography.titleMedium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = "Breathing countdown before a 5-minute emergency pass is unlocked",
                        style = MaterialTheme.typography.labelMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 3, 5, 10).forEach { sec ->
                            FilterChip(
                                selected = state.settings.breathingDelaySeconds == sec,
                                onClick = { onSetBreathingDelay(sec) },
                                label = { Text(if (sec == 0) "Instant" else "${sec}s breath") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FulfillmentColors.MintSoft,
                                    selectedLabelColor = FulfillmentColors.MintPrimary
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Strict Mode (Lock Active Focus)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = FulfillmentColors.TextPrimary
                            )
                            Text(
                                text = "Prevents 5-min bypasses and disables turning off active schedules",
                                style = MaterialTheme.typography.labelMedium,
                                color = FulfillmentColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = state.settings.strictModeEnabled,
                            onCheckedChange = onToggleStrictMode,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = FulfillmentColors.Background,
                                checkedTrackColor = FulfillmentColors.CoralAlert
                            )
                        )
                    }
                }
            }
        }

        item {
            BreakJournalSettingsCard(
                requireJournalOnBreak = state.settings.requireJournalOnBreak,
                selectedDestination = state.settings.journalDestination,
                savedNotionToken = state.settings.notionToken,
                savedNotionParentId = state.settings.notionParentId,
                notionTestFeedback = state.notionTestFeedback,
                savedDisplayName = state.settings.userDisplayName,
                onToggleRequireJournal = onToggleRequireJournalOnBreak,
                onSelectDestination = onSelectJournalDestination,
                onSaveNotion = onSaveNotionConfig,
                onTestNotion = onTestNotionConnection,
                onSaveDisplayName = onSaveDisplayName
            )
        }

        item {
            SupabaseSyncSettingsCard(
                savedUrl = state.settings.supabaseUrl,
                savedAnonKey = state.settings.supabaseAnonKey,
                savedPhone = state.settings.userPhoneNumber,
                testFeedback = state.supabaseTestFeedback,
                onSaveSupabase = onSaveSupabaseConfig,
                onTestSupabase = onTestSupabaseConnection
            )
        }

        item {
            Text(
                text = "App Content Policies",
                style = MaterialTheme.typography.titleMedium,
                color = FulfillmentColors.TextPrimary
            )
        }

        items(state.appRules, key = { it.packageName }) { rule ->
            AppRuleCard(
                rule = rule,
                onSelectMode = { mode ->
                    onUpdateRuleMode(rule.packageName, rule.appName, mode, rule.isShortFormCapable)
                }
            )
        }
    }

    if (showAddAppDialog) {
        val existingPkgs = state.appRules.map { it.packageName }.toSet()
        val candidates = state.installedApps.filter { it.packageName !in existingPkgs }
        AddAppRuleDialog(
            apps = candidates,
            onDismiss = { showAddAppDialog = false },
            onSelectApp = { app ->
                onUpdateRuleMode(app.packageName, app.appName, AppRuleMode.BLOCK_ENTIRE_APP, false)
                showAddAppDialog = false
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (granted) FulfillmentColors.MintPrimary else FulfillmentColors.AmberWarning
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = FulfillmentColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
        }
        if (!granted) {
            TextButton(onClick = onAction) {
                Text("Enable", color = FulfillmentColors.MintPrimary, fontWeight = FontWeight.Bold)
            }
        } else {
            Text("Ready", style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.MintPrimary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppRuleCard(
    rule: AppRuleEntity,
    onSelectMode: (AppRuleMode) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
        border = BorderStroke(1.dp, FulfillmentColors.Outline),
        shape = RoundedCornerShape(18.dp)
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
                Column {
                    Text(rule.appName, style = MaterialTheme.typography.titleMedium, color = FulfillmentColors.TextPrimary)
                    Text(rule.packageName, style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (rule.isShortFormCapable) {
                    FilterChip(
                        selected = rule.ruleMode == AppRuleMode.BLOCK_SHORT_FORM_ONLY,
                        onClick = { onSelectMode(AppRuleMode.BLOCK_SHORT_FORM_ONLY) },
                        label = { Text("Block Reels/Shorts Only") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FulfillmentColors.MintSoft,
                            selectedLabelColor = FulfillmentColors.MintPrimary
                        )
                    )
                }
                FilterChip(
                    selected = rule.ruleMode == AppRuleMode.BLOCK_ENTIRE_APP,
                    onClick = { onSelectMode(AppRuleMode.BLOCK_ENTIRE_APP) },
                    label = { Text("Block Full App") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FulfillmentColors.CoralAlert.copy(alpha = 0.2f),
                        selectedLabelColor = FulfillmentColors.CoralAlert
                    )
                )
                FilterChip(
                    selected = rule.ruleMode == AppRuleMode.ALLOW,
                    onClick = { onSelectMode(AppRuleMode.ALLOW) },
                    label = { Text("Allow") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FulfillmentColors.SurfaceElevated,
                        selectedLabelColor = FulfillmentColors.TextPrimary
                    )
                )
            }
        }
    }
}

@Composable
private fun AddAppRuleDialog(
    apps: List<InstalledAppOption>,
    onDismiss: () -> Unit,
    onSelectApp: (InstalledAppOption) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FulfillmentColors.Surface,
        title = { Text("Block Another App in Focus", color = FulfillmentColors.TextPrimary) },
        text = {
            if (apps.isEmpty()) {
                Text(
                    "No additional user-installed apps available to add.",
                    color = FulfillmentColors.TextSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(apps.take(40), key = { it.packageName }) { app ->
                        TextButton(
                            onClick = { onSelectApp(app) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(app.appName, color = FulfillmentColors.TextPrimary, fontWeight = FontWeight.Medium)
                                Text(app.packageName, color = FulfillmentColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = FulfillmentColors.MintPrimary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BreakJournalSettingsCard(
    requireJournalOnBreak: Boolean,
    selectedDestination: JournalDestination,
    savedNotionToken: String,
    savedNotionParentId: String,
    notionTestFeedback: String?,
    savedDisplayName: String,
    onToggleRequireJournal: (Boolean) -> Unit,
    onSelectDestination: (JournalDestination) -> Unit,
    onSaveNotion: (token: String, parentId: String) -> Unit,
    onTestNotion: (token: String, parentId: String) -> Unit,
    onSaveDisplayName: (String) -> Unit
) {
    var notionToken by remember(savedNotionToken) { mutableStateOf(savedNotionToken) }
    var notionParentId by remember(savedNotionParentId) { mutableStateOf(savedNotionParentId) }
    var displayName by remember(savedDisplayName) { mutableStateOf(savedDisplayName) }

    Card(
        colors = CardDefaults.cardColors(containerColor = FulfillmentColors.Surface),
        border = BorderStroke(1.dp, FulfillmentColors.Outline),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Break Journal & Community Profile",
                style = MaterialTheme.typography.titleMedium,
                color = FulfillmentColors.TextPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Require Journal on Focus Break",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = FulfillmentColors.TextPrimary
                    )
                    Text(
                        text = "Appends multiple breaks on the same day into one file/page by date",
                        style = MaterialTheme.typography.labelMedium,
                        color = FulfillmentColors.TextSecondary
                    )
                }
                Switch(
                    checked = requireJournalOnBreak,
                    onCheckedChange = onToggleRequireJournal,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = FulfillmentColors.Background,
                        checkedTrackColor = FulfillmentColors.MintPrimary
                    )
                )
            }

            Text("Preferred Journal Destination", style = MaterialTheme.typography.labelMedium, color = FulfillmentColors.TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    JournalDestination.GOOGLE_KEEP to "Google Keep",
                    JournalDestination.NOTION to "Notion",
                    JournalDestination.LOCAL_FILE to "Local Daily File"
                ).forEach { (dest, label) ->
                    FilterChip(
                        selected = selectedDestination == dest,
                        onClick = { onSelectDestination(dest) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FulfillmentColors.MintSoft,
                            selectedLabelColor = FulfillmentColors.MintPrimary
                        )
                    )
                }
            }

            if (selectedDestination == JournalDestination.NOTION) {
                OutlinedTextField(
                    value = notionToken,
                    onValueChange = { notionToken = it },
                    label = { Text("Notion Integration Secret (ntn_... / secret_...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notionParentId,
                    onValueChange = { notionParentId = it },
                    label = { Text("Notion Parent Page or Database ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSaveNotion(notionToken, notionParentId) },
                        border = BorderStroke(1.dp, FulfillmentColors.MintPrimary)
                    ) {
                        Text("Save Notion", color = FulfillmentColors.MintPrimary)
                    }
                    OutlinedButton(
                        onClick = { onTestNotion(notionToken, notionParentId) },
                        border = BorderStroke(1.dp, FulfillmentColors.SkyInfo)
                    ) {
                        Text("Test Connection", color = FulfillmentColors.SkyInfo)
                    }
                }
                if (!notionTestFeedback.isNullOrBlank()) {
                    Text(
                        text = notionTestFeedback,
                        style = MaterialTheme.typography.labelMedium,
                        color = FulfillmentColors.SkyInfo
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Your Name (Groups & Leaderboard)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = { onSaveDisplayName(displayName) }) {
                    Text("Save", color = FulfillmentColors.MintPrimary)
                }
            }
        }
    }
}

@Composable
private fun SupabaseSyncSettingsCard(
    savedUrl: String,
    savedAnonKey: String,
    savedPhone: String,
    testFeedback: String?,
    onSaveSupabase: (url: String, anonKey: String, phone: String) -> Unit,
    onTestSupabase: (url: String, anonKey: String) -> Unit
) {
    var url by remember(savedUrl) { mutableStateOf(savedUrl) }
    var anonKey by remember(savedAnonKey) { mutableStateOf(savedAnonKey) }
    var phone by remember(savedPhone) { mutableStateOf(savedPhone) }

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
                text = "Supabase Groups & Leaderboard Sync",
                style = MaterialTheme.typography.titleMedium,
                color = FulfillmentColors.TextPrimary
            )
            Text(
                text = "Run supabase/schema.sql in your Supabase project, then enter your credentials below for live multi-user leaderboard & study groups.",
                style = MaterialTheme.typography.labelMedium,
                color = FulfillmentColors.TextSecondary
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Supabase Project URL (https://xxx.supabase.co)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = anonKey,
                onValueChange = { anonKey = it },
                label = { Text("Supabase Anon Key") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Your Phone Number (SHA-256 hashed for contact matching)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSaveSupabase(url, anonKey, phone) },
                    border = BorderStroke(1.dp, FulfillmentColors.MintPrimary)
                ) {
                    Text("Save & Sync", color = FulfillmentColors.MintPrimary)
                }
                OutlinedButton(
                    onClick = { onTestSupabase(url, anonKey) },
                    border = BorderStroke(1.dp, FulfillmentColors.SkyInfo)
                ) {
                    Text("Test Connection", color = FulfillmentColors.SkyInfo)
                }
            }
            if (!testFeedback.isNullOrBlank()) {
                Text(
                    text = testFeedback,
                    style = MaterialTheme.typography.labelMedium,
                    color = FulfillmentColors.SkyInfo
                )
            }
        }
    }
}
