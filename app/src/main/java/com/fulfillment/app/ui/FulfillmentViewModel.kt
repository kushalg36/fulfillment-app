package com.fulfillment.app.ui

import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fulfillment.app.FulfillmentApp
import com.fulfillment.app.data.JournalSubmissionResult
import com.fulfillment.app.data.local.AppRuleEntity
import com.fulfillment.app.data.local.AppRuleMode
import com.fulfillment.app.data.local.BreakJournalEntryEntity
import com.fulfillment.app.data.local.CalendarPromptEntity
import com.fulfillment.app.data.local.CalendarPromptStatus
import com.fulfillment.app.data.local.DailyStatsEntity
import com.fulfillment.app.data.local.FocusScheduleEntity
import com.fulfillment.app.data.local.JournalDestination
import com.fulfillment.app.data.local.LeaderboardEntryEntity
import com.fulfillment.app.data.local.StudyGroupEntity
import com.fulfillment.app.data.local.StudyGroupMemberEntity
import com.fulfillment.app.data.preferences.FocusSettings
import com.fulfillment.app.data.preferences.FocusSource
import com.fulfillment.app.domain.ActiveFocusState
import com.fulfillment.app.domain.DateTimeUtils
import com.fulfillment.app.domain.FocusPolicyEngine
import com.fulfillment.app.domain.LeaderboardAudience
import com.fulfillment.app.domain.LeaderboardMetric
import com.fulfillment.app.domain.LeaderboardSorter
import com.fulfillment.app.service.CalendarSyncManager
import com.fulfillment.app.service.ContactsHelper
import com.fulfillment.app.service.DailyUsageBreakdown
import com.fulfillment.app.service.DeviceContact
import com.fulfillment.app.service.FocusScheduleManager
import com.fulfillment.app.service.GoogleKeepBridge
import com.fulfillment.app.service.NotionJournalClient
import com.fulfillment.app.service.PermissionHelper
import com.fulfillment.app.service.PermissionStatus
import com.fulfillment.app.service.SupabaseSyncClient
import com.fulfillment.app.service.UsageStatsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledAppOption(
    val packageName: String,
    val appName: String
)

data class FulfillmentUiState(
    val focusState: ActiveFocusState = ActiveFocusState(false, FocusSource.NONE, "", 0L),
    val settings: FocusSettings = FocusSettings(),
    val todayStats: DailyStatsEntity = DailyStatsEntity(DateTimeUtils.todayKey()),
    val recentStats: List<DailyStatsEntity> = emptyList(),
    val schedules: List<FocusScheduleEntity> = emptyList(),
    val appRules: List<AppRuleEntity> = emptyList(),
    val calendarPrompts: List<CalendarPromptEntity> = emptyList(),
    val journalEntries: List<BreakJournalEntryEntity> = emptyList(),
    val studyGroups: List<StudyGroupEntity> = emptyList(),
    val studyGroupMembers: List<StudyGroupMemberEntity> = emptyList(),
    val leaderboardEntries: List<LeaderboardEntryEntity> = emptyList(),
    val leaderboardAudience: LeaderboardAudience = LeaderboardAudience.ALL_ACTIVE_USERS,
    val leaderboardMetric: LeaderboardMetric = LeaderboardMetric.MOST_FOCUS_TIME,
    val deviceContacts: List<DeviceContact> = emptyList(),
    val todayUsage: DailyUsageBreakdown = DailyUsageBreakdown(0L, emptyList()),
    val weeklyUsage: DailyUsageBreakdown = DailyUsageBreakdown(0L, emptyList()),
    val permissions: PermissionStatus = PermissionStatus(false, false, false, false, false, false),
    val installedApps: List<InstalledAppOption> = emptyList(),
    val isSyncingCalendar: Boolean = false,
    val lastJournalFeedback: String? = null,
    val streakDays: Int = 0,
    val isSyncingCommunity: Boolean = false,
    val communityFeedback: String? = null,
    val notionTestFeedback: String? = null,
    val supabaseTestFeedback: String? = null
) {
    val estimatedSavedMinutes: Int
        get() = todayStats.estimatedSavedMinutes

    val rankedLeaderboard: List<LeaderboardEntryEntity>
        get() = LeaderboardSorter.filterAndRank(
            entries = leaderboardEntries,
            audience = leaderboardAudience,
            metric = leaderboardMetric
        )
}

class FulfillmentViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as FulfillmentApp).repository
    private val appContext = application.applicationContext

    private val todayUsageFlow = MutableStateFlow(DailyUsageBreakdown(0L, emptyList()))
    private val weeklyUsageFlow = MutableStateFlow(DailyUsageBreakdown(0L, emptyList()))
    private val permissionsFlow = MutableStateFlow(PermissionHelper.getStatus(appContext))
    private val installedAppsFlow = MutableStateFlow<List<InstalledAppOption>>(emptyList())
    private val syncingCalendarFlow = MutableStateFlow(false)
    private val audienceFlow = MutableStateFlow(LeaderboardAudience.ALL_ACTIVE_USERS)
    private val metricFlow = MutableStateFlow(LeaderboardMetric.MOST_FOCUS_TIME)
    private val contactsFlow = MutableStateFlow<List<DeviceContact>>(emptyList())
    private val journalFeedbackFlow = MutableStateFlow<String?>(null)
    private val syncingCommunityFlow = MutableStateFlow(false)
    private val communityFeedbackFlow = MutableStateFlow<String?>(null)
    private val notionTestFeedbackFlow = MutableStateFlow<String?>(null)
    private val supabaseTestFeedbackFlow = MutableStateFlow<String?>(null)

    private val coreDataFlow = combine(
        repo.activeFocusStateFlow,
        repo.settingsFlow,
        repo.observeTodayStats(),
        repo.observeRecentStats(7),
        repo.schedulesFlow
    ) { focusState, settings, todayStats, recentStats, schedules ->
        CoreDataBundle(focusState, settings, todayStats, recentStats, schedules)
    }

    private val secondaryDataFlow = combine(
        repo.appRulesFlow,
        repo.observeUpcomingCalendarPrompts(),
        todayUsageFlow,
        weeklyUsageFlow,
        permissionsFlow
    ) { rules, calPrompts, todayUsage, weeklyUsage, perms ->
        SecondaryDataBundle(rules, calPrompts, todayUsage, weeklyUsage, perms)
    }

    private val socialDataFlow = combine(
        repo.journalEntriesFlow,
        repo.studyGroupsFlow,
        repo.studyGroupMembersFlow,
        repo.leaderboardFlow,
        audienceFlow
    ) { journals, groups, members, leaderboard, audience ->
        SocialDataBundle(journals, groups, members, leaderboard, audience)
    }

    private val socialMetaFlow = combine(
        metricFlow,
        contactsFlow,
        installedAppsFlow,
        syncingCalendarFlow,
        journalFeedbackFlow
    ) { metric, contacts, installed, syncing, feedback ->
        SocialMetaBundle(metric, contacts, installed, syncing, feedback)
    }

    private val extraMetaFlow = combine(
        repo.observeFocusStreakDays(),
        syncingCommunityFlow,
        communityFeedbackFlow,
        notionTestFeedbackFlow,
        supabaseTestFeedbackFlow
    ) { streak, syncingCommunity, communityFeedback, notionTest, supaTest ->
        ExtraMetaBundle(streak, syncingCommunity, communityFeedback, notionTest, supaTest)
    }

    val uiState: StateFlow<FulfillmentUiState> = combine(
        coreDataFlow,
        secondaryDataFlow,
        socialDataFlow,
        socialMetaFlow,
        extraMetaFlow
    ) { core, sec, social, meta, extra ->
        FulfillmentUiState(
            focusState = core.focusState,
            settings = core.settings,
            todayStats = core.todayStats,
            recentStats = core.recentStats,
            schedules = core.schedules,
            appRules = sec.rules,
            calendarPrompts = sec.calendarPrompts,
            journalEntries = social.journals,
            studyGroups = social.groups,
            studyGroupMembers = social.members,
            leaderboardEntries = social.leaderboard,
            leaderboardAudience = social.audience,
            leaderboardMetric = meta.metric,
            deviceContacts = meta.contacts,
            todayUsage = sec.todayUsage,
            weeklyUsage = sec.weeklyUsage,
            permissions = sec.permissions,
            installedApps = meta.installed,
            isSyncingCalendar = meta.syncing,
            lastJournalFeedback = meta.feedback,
            streakDays = extra.streakDays,
            isSyncingCommunity = extra.syncingCommunity,
            communityFeedback = extra.communityFeedback,
            notionTestFeedback = extra.notionTest,
            supabaseTestFeedback = extra.supabaseTest
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FulfillmentUiState()
    )

    init {
        refreshSystemData()
        loadInstalledApps()
    }

    fun refreshSystemData() {
        permissionsFlow.value = PermissionHelper.getStatus(appContext)
        viewModelScope.launch(Dispatchers.IO) {
            val today = UsageStatsHelper.getTodayUsage(appContext)
            val week = UsageStatsHelper.getUsageForLastDays(appContext, 7)
            todayUsageFlow.value = today
            weeklyUsageFlow.value = week

            val contacts = if (PermissionHelper.hasContactsPermission(appContext)) {
                ContactsHelper.loadContacts(appContext).also { contactsFlow.value = it }
            } else {
                emptyList()
            }

            val screenMinsToday = (today.totalScreenTimeMs / 60_000L).toInt()
            repo.syncCurrentUserSocialStats(screenMinsToday, contacts)

            if (PermissionHelper.hasCalendarPermission(appContext)) {
                CalendarSyncManager.syncUpcomingEventsAndSchedulePrompts(appContext, repo)
            }
            if (contacts.isNotEmpty()) {
                repo.markMatchedContactsOnLeaderboard(contacts)
            }
        }
    }

    private fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = appContext.packageManager
            val apps = pm.getInstalledApplications(0)
                .filter { info ->
                    info.packageName != appContext.packageName &&
                        pm.getLaunchIntentForPackage(info.packageName) != null &&
                        (info.flags and ApplicationInfo.FLAG_SYSTEM) == 0
                }
                .map { info ->
                    InstalledAppOption(
                        packageName = info.packageName,
                        appName = pm.getApplicationLabel(info).toString()
                    )
                }
                .sortedBy { it.appName.lowercase() }
            installedAppsFlow.value = apps
        }
    }

    fun startFocusSession(minutes: Int, label: String = "Deep Focus") {
        viewModelScope.launch {
            repo.startTimedFocus(minutes = minutes, label = label, source = FocusSource.MANUAL)
            if (minutes > 0) {
                FocusScheduleManager.scheduleSessionEnd(
                    appContext,
                    System.currentTimeMillis() + minutes * 60_000L
                )
            } else {
                FocusScheduleManager.cancelSessionEnd(appContext)
            }
            val screenMinsToday = (todayUsageFlow.value.totalScreenTimeMs / 60_000L).toInt()
            repo.syncCurrentUserSocialStats(screenMinsToday, contactsFlow.value)
        }
    }

    fun stopFocusSessionWithoutJournal() {
        viewModelScope.launch {
            val (focusState, settings, _) = repo.getCurrentFocusSnapshot()
            if (!FocusPolicyEngine.canBypassOrStopFocus(focusState, settings)) {
                return@launch
            }
            repo.stopFocus()
            FocusScheduleManager.cancelSessionEnd(appContext)
            val screenMinsToday = (todayUsageFlow.value.totalScreenTimeMs / 60_000L).toInt()
            repo.syncCurrentUserSocialStats(screenMinsToday, contactsFlow.value)
        }
    }

    fun submitBreakJournal(
        focusLabel: String,
        reason: String,
        reflectionNote: String,
        breakMinutes: Int,
        destination: JournalDestination,
        endSessionCompletely: Boolean,
        onComplete: (JournalSubmissionResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repo.recordBreakJournalAndTakeBreak(
                focusLabel = focusLabel,
                reason = reason,
                reflectionNote = reflectionNote,
                breakMinutes = breakMinutes,
                destinationOverride = destination,
                endSessionCompletely = endSessionCompletely
            )
            if (endSessionCompletely) {
                FocusScheduleManager.cancelSessionEnd(appContext)
            }
            journalFeedbackFlow.value = result.statusMessage
            onComplete(result)
        }
    }

    fun clearJournalFeedback() {
        journalFeedbackFlow.value = null
    }

    fun shareTodayJournalToKeep() {
        viewModelScope.launch {
            val today = DateTimeUtils.todayKey()
            val entries = repo.journalEntriesFlow.first().filter { it.dateKey == today }
            if (entries.isNotEmpty()) {
                GoogleKeepBridge.launchShareToKeep(appContext, today, entries)
            }
        }
    }

    fun setAllowIgPostsInFocus(allowed: Boolean) {
        viewModelScope.launch { repo.preferences.setAllowIgPostsInFocus(allowed) }
    }

    fun setAllowLongYtInFocus(allowed: Boolean) {
        viewModelScope.launch { repo.preferences.setAllowLongYtInFocus(allowed) }
    }

    fun setAlwaysBlockShortForm(enabled: Boolean) {
        viewModelScope.launch { repo.preferences.setAlwaysBlockShortForm(enabled) }
    }

    fun setBreathingDelay(seconds: Int) {
        viewModelScope.launch { repo.preferences.setBreathingDelaySeconds(seconds) }
    }

    fun setRequireJournalOnBreak(required: Boolean) {
        viewModelScope.launch { repo.preferences.setRequireJournalOnBreak(required) }
    }

    fun setJournalDestination(destination: JournalDestination) {
        viewModelScope.launch { repo.preferences.setJournalDestination(destination) }
    }

    fun saveNotionCredentials(token: String, parentId: String) {
        viewModelScope.launch {
            repo.preferences.setNotionCredentials(token, parentId)
        }
    }

    fun saveUserDisplayName(name: String) {
        viewModelScope.launch {
            repo.preferences.setUserDisplayName(name)
            val screenMinsToday = (todayUsageFlow.value.totalScreenTimeMs / 60_000L).toInt()
            repo.syncCurrentUserSocialStats(screenMinsToday, contactsFlow.value)
        }
    }

    fun setStrictModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.preferences.setStrictModeEnabled(enabled)
        }
    }

    fun saveSupabaseConfig(url: String, anonKey: String, phoneNumber: String) {
        viewModelScope.launch {
            repo.preferences.setSupabaseConfig(url, anonKey, phoneNumber)
            supabaseTestFeedbackFlow.value = "Supabase settings saved."
            refreshCommunityLeaderboard()
        }
    }

    fun testSupabaseConnection(url: String, anonKey: String) {
        viewModelScope.launch {
            supabaseTestFeedbackFlow.value = "Testing Supabase..."
            val res = SupabaseSyncClient.testConnection(url, anonKey)
            supabaseTestFeedbackFlow.value = res.message
        }
    }

    fun testNotionConnection(token: String, parentId: String) {
        viewModelScope.launch {
            notionTestFeedbackFlow.value = "Testing Notion..."
            val res = NotionJournalClient.testConnection(token, parentId)
            notionTestFeedbackFlow.value = res.message
        }
    }

    fun refreshCommunityLeaderboard() {
        viewModelScope.launch {
            syncingCommunityFlow.value = true
            val screenMinsToday = (todayUsageFlow.value.totalScreenTimeMs / 60_000L).toInt()
            val err = withContext(Dispatchers.IO) {
                repo.syncCurrentUserSocialStats(screenMinsToday, contactsFlow.value)
            }
            communityFeedbackFlow.value = err ?: if (uiState.value.settings.isSupabaseConfigured) {
                "Leaderboard & groups synced with Supabase."
            } else {
                null
            }
            syncingCommunityFlow.value = false
        }
    }

    fun clearCommunityFeedback() {
        communityFeedbackFlow.value = null
    }

    fun setLeaderboardAudience(audience: LeaderboardAudience) {
        audienceFlow.value = audience
    }

    fun setLeaderboardMetric(metric: LeaderboardMetric) {
        metricFlow.value = metric
    }

    fun createStudyGroup(name: String, subject: String, dailyGoalMinutes: Int) {
        viewModelScope.launch {
            val group = repo.createStudyGroup(name, subject, dailyGoalMinutes)
            communityFeedbackFlow.value = "Created \"${group.name}\" (Code: ${group.inviteCode})"
        }
    }

    fun joinStudyGroupByCode(code: String) {
        viewModelScope.launch {
            val (_, msg) = repo.joinStudyGroupByCode(code)
            communityFeedbackFlow.value = msg
        }
    }

    fun inviteContactToGroup(group: StudyGroupEntity, contact: DeviceContact) {
        viewModelScope.launch {
            repo.inviteContactToGroup(group, contact)
            ContactsHelper.sendStudyGroupInvite(appContext, contact, group.name, group.inviteCode)
        }
    }

    fun shareGroupInviteCode(group: StudyGroupEntity) {
        ContactsHelper.shareGroupInviteCode(appContext, group.name, group.inviteCode)
    }

    fun saveSchedule(
        name: String,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int,
        daysMask: Int,
        blockShortFormOnly: Boolean
    ) {
        viewModelScope.launch {
            repo.upsertSchedule(
                FocusScheduleEntity(
                    name = name.ifBlank { "Focus Block" },
                    startMinuteOfDay = startMinuteOfDay,
                    endMinuteOfDay = endMinuteOfDay,
                    daysOfWeekMask = if (daysMask == 0) 0b1111111 else daysMask,
                    isEnabled = true,
                    blockShortFormOnly = blockShortFormOnly
                )
            )
            FocusScheduleManager.rescheduleAll(appContext, repo)
        }
    }

    fun toggleSchedule(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled) {
                val (focusState, settings, _) = repo.getCurrentFocusSnapshot()
                val active = focusState.activeSchedule
                if (active != null && active.id == id && !FocusPolicyEngine.canModifySchedule(active, focusState, settings)) {
                    return@launch
                }
            }
            repo.setScheduleEnabled(id, enabled)
            FocusScheduleManager.rescheduleAll(appContext, repo)
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            val (focusState, settings, _) = repo.getCurrentFocusSnapshot()
            val active = focusState.activeSchedule
            if (active != null && active.id == id && !FocusPolicyEngine.canModifySchedule(active, focusState, settings)) {
                return@launch
            }
            repo.deleteSchedule(id)
            FocusScheduleManager.rescheduleAll(appContext, repo)
        }
    }

    fun updateAppRuleMode(packageName: String, appName: String, mode: AppRuleMode, isShortFormCapable: Boolean) {
        viewModelScope.launch {
            repo.updateAppRuleMode(packageName, appName, mode, isShortFormCapable)
        }
    }

    fun setCalendarAutoPrompt(enabled: Boolean) {
        viewModelScope.launch {
            repo.preferences.setCalendarAutoPromptEnabled(enabled)
            if (enabled) syncCalendarNow()
        }
    }

    fun setCalendarLeadMinutes(minutes: Int) {
        viewModelScope.launch {
            repo.preferences.setCalendarLeadMinutes(minutes)
            syncCalendarNow()
        }
    }

    fun syncCalendarNow() {
        viewModelScope.launch {
            syncingCalendarFlow.value = true
            withContext(Dispatchers.IO) {
                CalendarSyncManager.syncUpcomingEventsAndSchedulePrompts(appContext, repo)
            }
            syncingCalendarFlow.value = false
        }
    }

    fun acceptCalendarPrompt(prompt: CalendarPromptEntity) {
        viewModelScope.launch {
            repo.updateCalendarPromptStatus(prompt.eventKey, CalendarPromptStatus.ACCEPTED)
            val endMs = if (prompt.endTimeMs > System.currentTimeMillis()) {
                prompt.endTimeMs
            } else {
                System.currentTimeMillis() + 30 * 60_000L
            }
            repo.startFocusUntil(endMs, prompt.title, FocusSource.CALENDAR)
            FocusScheduleManager.scheduleSessionEnd(appContext, endMs)
        }
    }

    fun dismissCalendarPrompt(prompt: CalendarPromptEntity) {
        viewModelScope.launch {
            repo.updateCalendarPromptStatus(prompt.eventKey, CalendarPromptStatus.DISMISSED)
        }
    }

    private data class CoreDataBundle(
        val focusState: ActiveFocusState,
        val settings: FocusSettings,
        val todayStats: DailyStatsEntity,
        val recentStats: List<DailyStatsEntity>,
        val schedules: List<FocusScheduleEntity>
    )

    private data class SecondaryDataBundle(
        val rules: List<AppRuleEntity>,
        val calendarPrompts: List<CalendarPromptEntity>,
        val todayUsage: DailyUsageBreakdown,
        val weeklyUsage: DailyUsageBreakdown,
        val permissions: PermissionStatus
    )

    private data class SocialDataBundle(
        val journals: List<BreakJournalEntryEntity>,
        val groups: List<StudyGroupEntity>,
        val members: List<StudyGroupMemberEntity>,
        val leaderboard: List<LeaderboardEntryEntity>,
        val audience: LeaderboardAudience
    )

    private data class SocialMetaBundle(
        val metric: LeaderboardMetric,
        val contacts: List<DeviceContact>,
        val installed: List<InstalledAppOption>,
        val syncing: Boolean,
        val feedback: String?
    )

    private data class ExtraMetaBundle(
        val streakDays: Int,
        val syncingCommunity: Boolean,
        val communityFeedback: String?,
        val notionTest: String?,
        val supabaseTest: String?
    )
}
