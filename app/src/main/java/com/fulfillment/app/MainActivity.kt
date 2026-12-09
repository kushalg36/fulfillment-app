package com.fulfillment.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fulfillment.app.service.PermissionHelper
import com.fulfillment.app.ui.FulfillmentViewModel
import com.fulfillment.app.ui.screens.CommunityScreen
import com.fulfillment.app.ui.screens.DashboardScreen
import com.fulfillment.app.ui.screens.RulesScreen
import com.fulfillment.app.ui.screens.ScheduleScreen
import com.fulfillment.app.ui.screens.StatsScreen
import com.fulfillment.app.ui.theme.FulfillmentColors
import com.fulfillment.app.ui.theme.FulfillmentTheme

class MainActivity : ComponentActivity() {

    private val viewModel: FulfillmentViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FulfillmentTheme {
                FulfillmentRoot(viewModel = viewModel)
            }
        }
    }
}

private enum class NavTab(val label: String, val icon: ImageVector) {
    FOCUS("Focus", Icons.Rounded.Shield),
    STATS("Stats", Icons.Rounded.BarChart),
    GROUPS("Groups", Icons.Rounded.Groups),
    SCHEDULE("Schedule", Icons.Rounded.CalendarMonth),
    RULES("Rules", Icons.Rounded.Tune)
}

@Composable
private fun FulfillmentRoot(viewModel: FulfillmentViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemData()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSystemData()
        if (granted) viewModel.syncCalendarNow()
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemData()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemData()
    }

    val tabs = NavTab.entries

    Scaffold(
        containerColor = FulfillmentColors.Background,
        bottomBar = {
            NavigationBar(
                containerColor = FulfillmentColors.Surface,
                contentColor = FulfillmentColors.TextPrimary
            ) {
                tabs.forEachIndexed { idx, tab ->
                    NavigationBarItem(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = FulfillmentColors.MintPrimary,
                            selectedTextColor = FulfillmentColors.MintPrimary,
                            indicatorColor = FulfillmentColors.MintSoft,
                            unselectedIconColor = FulfillmentColors.TextSecondary,
                            unselectedTextColor = FulfillmentColors.TextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (tabs[selectedTabIndex]) {
                NavTab.FOCUS -> DashboardScreen(
                    state = state,
                    onStartFocus = viewModel::startFocusSession,
                    onStopFocusWithoutJournal = viewModel::stopFocusSessionWithoutJournal,
                    onSubmitBreakJournal = { label, reason, note, mins, dest, endSession ->
                        viewModel.submitBreakJournal(label, reason, note, mins, dest, endSession)
                    },
                    onShareTodayJournalToKeep = viewModel::shareTodayJournalToKeep,
                    onDismissJournalFeedback = viewModel::clearJournalFeedback,
                    onToggleAllowIgPosts = viewModel::setAllowIgPostsInFocus,
                    onToggleAllowLongYt = viewModel::setAllowLongYtInFocus,
                    onToggleAlwaysBlock = viewModel::setAlwaysBlockShortForm,
                    onAcceptCalendarPrompt = viewModel::acceptCalendarPrompt,
                    onDismissCalendarPrompt = viewModel::dismissCalendarPrompt,
                    onOpenPermissionsSetup = { selectedTabIndex = NavTab.RULES.ordinal }
                )

                NavTab.STATS -> StatsScreen(
                    state = state,
                    onRefreshUsage = viewModel::refreshSystemData,
                    onOpenUsageAccessSettings = {
                        context.startActivity(PermissionHelper.usageAccessSettingsIntent(context))
                    }
                )

                NavTab.GROUPS -> CommunityScreen(
                    state = state,
                    onSelectAudience = viewModel::setLeaderboardAudience,
                    onSelectMetric = viewModel::setLeaderboardMetric,
                    onCreateGroup = viewModel::createStudyGroup,
                    onJoinGroup = viewModel::joinStudyGroupByCode,
                    onInviteContact = viewModel::inviteContactToGroup,
                    onShareGroupCode = viewModel::shareGroupInviteCode,
                    onRefreshCommunity = viewModel::refreshCommunityLeaderboard,
                    onClearCommunityFeedback = viewModel::clearCommunityFeedback,
                    onRequestContactsPermission = {
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }
                )

                NavTab.SCHEDULE -> ScheduleScreen(
                    state = state,
                    onCreateSchedule = viewModel::saveSchedule,
                    onToggleSchedule = viewModel::toggleSchedule,
                    onDeleteSchedule = viewModel::deleteSchedule,
                    onToggleCalendarPrompt = viewModel::setCalendarAutoPrompt,
                    onChangeCalendarLeadMinutes = viewModel::setCalendarLeadMinutes,
                    onSyncCalendarNow = viewModel::syncCalendarNow,
                    onRequestCalendarPermission = {
                        calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                    },
                    onAcceptCalendarPrompt = viewModel::acceptCalendarPrompt,
                    onDismissCalendarPrompt = viewModel::dismissCalendarPrompt
                )

                NavTab.RULES -> RulesScreen(
                    state = state,
                    onUpdateRuleMode = viewModel::updateAppRuleMode,
                    onSetBreathingDelay = viewModel::setBreathingDelay,
                    onToggleStrictMode = viewModel::setStrictModeEnabled,
                    onToggleRequireJournalOnBreak = viewModel::setRequireJournalOnBreak,
                    onSelectJournalDestination = viewModel::setJournalDestination,
                    onSaveNotionConfig = viewModel::saveNotionCredentials,
                    onTestNotionConnection = viewModel::testNotionConnection,
                    onSaveSupabaseConfig = viewModel::saveSupabaseConfig,
                    onTestSupabaseConnection = viewModel::testSupabaseConnection,
                    onSaveDisplayName = viewModel::saveUserDisplayName,
                    onOpenAccessibilitySettings = {
                        context.startActivity(PermissionHelper.accessibilitySettingsIntent())
                    },
                    onOpenUsageAccessSettings = {
                        context.startActivity(PermissionHelper.usageAccessSettingsIntent(context))
                    },
                    onRequestCalendarPermission = {
                        calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                    },
                    onRequestContactsPermission = {
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenExactAlarmSettings = {
                        context.startActivity(PermissionHelper.exactAlarmSettingsIntent(context))
                    }
                )
            }
        }
    }
}
