package com.fulfillment.app.data

import android.content.Context
import com.fulfillment.app.data.local.AppRuleEntity
import com.fulfillment.app.data.local.AppRuleMode
import com.fulfillment.app.data.local.BreakJournalEntryEntity
import com.fulfillment.app.data.local.CalendarPromptEntity
import com.fulfillment.app.data.local.CalendarPromptStatus
import com.fulfillment.app.data.local.DailyJournalTargetEntity
import com.fulfillment.app.data.local.DailyStatsEntity
import com.fulfillment.app.data.local.FocusScheduleEntity
import com.fulfillment.app.data.local.FulfillmentDatabase
import com.fulfillment.app.data.local.InviteStatus
import com.fulfillment.app.data.local.JournalDestination
import com.fulfillment.app.data.local.JournalSyncStatus
import com.fulfillment.app.data.local.LeaderboardEntryEntity
import com.fulfillment.app.data.local.StudyGroupEntity
import com.fulfillment.app.data.local.StudyGroupMemberEntity
import com.fulfillment.app.data.local.SwipeLogEntity
import com.fulfillment.app.data.preferences.FocusSettings
import com.fulfillment.app.data.preferences.FocusSource
import com.fulfillment.app.data.preferences.PreferencesRepository
import com.fulfillment.app.domain.ActiveFocusState
import com.fulfillment.app.domain.DailyJournalFileAppender
import com.fulfillment.app.domain.DateTimeUtils
import com.fulfillment.app.domain.FocusPolicyEngine
import com.fulfillment.app.domain.FocusStreakCalculator
import com.fulfillment.app.domain.PhoneHashUtils
import com.fulfillment.app.domain.ShortFormContentDetector
import com.fulfillment.app.service.DeviceContact
import com.fulfillment.app.service.GoogleKeepBridge
import com.fulfillment.app.service.NotionJournalClient
import com.fulfillment.app.service.RemoteUserRecord
import com.fulfillment.app.service.SupabaseSyncClient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.io.File

data class JournalSubmissionResult(
    val entryId: Long,
    val dateKey: String,
    val localFilePath: String,
    val statusMessage: String,
    val syncStatus: JournalSyncStatus
)

class FulfillmentRepository(private val context: Context) {

    private val db = FulfillmentDatabase.getInstance(context)
    private val dailyStatsDao = db.dailyStatsDao()
    private val scheduleDao = db.focusScheduleDao()
    private val appRuleDao = db.appRuleDao()
    private val calendarPromptDao = db.calendarPromptDao()
    private val breakJournalDao = db.breakJournalDao()
    private val studyGroupDao = db.studyGroupDao()
    private val leaderboardDao = db.leaderboardDao()
    val preferences = PreferencesRepository(context)

    val settingsFlow: Flow<FocusSettings> = preferences.settingsFlow
    val schedulesFlow: Flow<List<FocusScheduleEntity>> = scheduleDao.observeAllSchedules()
    val appRulesFlow: Flow<List<AppRuleEntity>> = appRuleDao.observeAllRules()
    val journalEntriesFlow: Flow<List<BreakJournalEntryEntity>> = breakJournalDao.observeAllEntries()
    val studyGroupsFlow: Flow<List<StudyGroupEntity>> = studyGroupDao.observeAllGroups()
    val studyGroupMembersFlow: Flow<List<StudyGroupMemberEntity>> = studyGroupDao.observeAllMembers()
    val leaderboardFlow: Flow<List<LeaderboardEntryEntity>> = leaderboardDao.observeActiveLeaderboard()

    private fun observeTodayKey(): Flow<String> = flow {
        var current = DateTimeUtils.todayKey()
        emit(current)
        while (true) {
            delay(30_000L)
            val next = DateTimeUtils.todayKey()
            if (next != current) {
                current = next
                emit(next)
            }
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTodayStats(): Flow<DailyStatsEntity> =
        observeTodayKey().flatMapLatest { today ->
            dailyStatsDao.observeStatsForDate(today).map { it ?: DailyStatsEntity(dateKey = today) }
        }

    fun observeRecentStats(days: Int = 7): Flow<List<DailyStatsEntity>> =
        dailyStatsDao.observeRecentStats(days)

    fun observeFocusStreakDays(): Flow<Int> =
        combine(
            dailyStatsDao.observeAllStatsDesc(),
            observeTodayKey()
        ) { allStats, today ->
            FocusStreakCalculator.currentStreakDays(allStats, todayKey = today)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTodaySwipeLogs(): Flow<List<SwipeLogEntity>> =
        observeTodayKey().flatMapLatest { today ->
            dailyStatsDao.observeSwipeLogsForDate(today)
        }

    suspend fun ensureDatabaseSeeded() {
        FulfillmentDatabase.ensureSeeded(db)
    }

    fun observeUpcomingCalendarPrompts(): Flow<List<CalendarPromptEntity>> =
        calendarPromptDao.observeUpcomingPrompts(System.currentTimeMillis())

    val activeFocusStateFlow: Flow<ActiveFocusState> =
        combine(settingsFlow, schedulesFlow) { settings, schedules ->
            FocusPolicyEngine.resolveFocusState(settings, schedules)
        }

    suspend fun getCurrentFocusSnapshot(): Triple<ActiveFocusState, FocusSettings, List<AppRuleEntity>> {
        ensureDatabaseSeeded()
        val settings = settingsFlow.first()
        val schedules = scheduleDao.getEnabledSchedules()
        val rules = appRuleDao.getAllRules()
        val state = FocusPolicyEngine.resolveFocusState(settings, schedules)
        return Triple(state, settings, rules)
    }

    suspend fun recordDeviceUnlock() {
        val today = DateTimeUtils.todayKey()
        dailyStatsDao.insertIfMissing(DailyStatsEntity(dateKey = today))
        dailyStatsDao.incrementUnlocks(today)
    }

    suspend fun recordShortFormSwipe(
        packageName: String,
        contentType: ShortFormContentDetector.ContentType,
        wasBlocked: Boolean
    ) {
        if (contentType == ShortFormContentDetector.ContentType.NONE) return
        val today = DateTimeUtils.todayKey()
        dailyStatsDao.insertIfMissing(DailyStatsEntity(dateKey = today))

        when (contentType) {
            ShortFormContentDetector.ContentType.IG_REELS -> dailyStatsDao.incrementReelsSwipes(today)
            ShortFormContentDetector.ContentType.YT_SHORTS -> dailyStatsDao.incrementShortsSwipes(today)
            else -> dailyStatsDao.incrementOtherShortFormSwipes(today)
        }

        if (wasBlocked) {
            dailyStatsDao.incrementBlockedAttempts(today)
        }

        dailyStatsDao.insertSwipeLog(
            SwipeLogEntity(
                dateKey = today,
                packageName = packageName,
                platform = contentType.name,
                timestampMs = System.currentTimeMillis(),
                wasBlocked = wasBlocked
            )
        )
    }

    suspend fun recordBlockedAttempt() {
        val today = DateTimeUtils.todayKey()
        dailyStatsDao.insertIfMissing(DailyStatsEntity(dateKey = today))
        dailyStatsDao.incrementBlockedAttempts(today)
    }

    suspend fun addFocusMinutes(minutes: Int) {
        if (minutes <= 0) return
        val today = DateTimeUtils.todayKey()
        dailyStatsDao.insertIfMissing(DailyStatsEntity(dateKey = today))
        dailyStatsDao.addFocusMinutes(today, minutes)
    }

    suspend fun upsertSchedule(schedule: FocusScheduleEntity): Long =
        scheduleDao.upsertSchedule(schedule)

    suspend fun setScheduleEnabled(id: Long, enabled: Boolean) =
        scheduleDao.setScheduleEnabled(id, enabled)

    suspend fun deleteSchedule(id: Long) =
        scheduleDao.deleteScheduleById(id)

    suspend fun upsertAppRule(rule: AppRuleEntity) =
        appRuleDao.upsertRule(rule)

    suspend fun updateAppRuleMode(packageName: String, appName: String, mode: AppRuleMode, isShortFormCapable: Boolean) {
        val existing = appRuleDao.getRule(packageName)
        val updated = existing?.copy(
            ruleMode = mode,
            allowLongFormContent = mode == AppRuleMode.BLOCK_SHORT_FORM_ONLY || mode == AppRuleMode.ALLOW
        ) ?: AppRuleEntity(
            packageName = packageName,
            appName = appName,
            ruleMode = mode,
            allowLongFormContent = mode != AppRuleMode.BLOCK_ENTIRE_APP,
            isShortFormCapable = isShortFormCapable
        )
        appRuleDao.upsertRule(updated)
    }

    suspend fun saveCalendarPromptIfMissing(prompt: CalendarPromptEntity) {
        calendarPromptDao.insertIfMissing(prompt)
    }

    suspend fun getCalendarPrompt(eventKey: String): CalendarPromptEntity? =
        calendarPromptDao.getPrompt(eventKey)

    suspend fun updateCalendarPromptStatus(eventKey: String, status: CalendarPromptStatus) {
        calendarPromptDao.updateStatus(eventKey, status)
    }

    suspend fun updateCalendarPromptDetails(
        eventKey: String,
        title: String,
        calendarName: String,
        startTimeMs: Long,
        endTimeMs: Long
    ) {
        calendarPromptDao.updateEventDetails(eventKey, title, calendarName, startTimeMs, endTimeMs)
    }

    suspend fun pruneExpiredCalendarPrompts() {
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        calendarPromptDao.pruneExpired(cutoff)
    }

    suspend fun startTimedFocus(minutes: Int, label: String, source: FocusSource = FocusSource.MANUAL) {
        val endMs = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        preferences.startFocusSession(source = source, label = label, endTimeMs = endMs)
    }

    suspend fun startFocusUntil(endTimeMs: Long, label: String, source: FocusSource) {
        preferences.startFocusSession(source = source, label = label, endTimeMs = endTimeMs)
    }

    suspend fun stopFocus() {
        preferences.stopManualFocusSession()
    }

    /**
     * Records a Break Journal entry, appends it to the single daily markdown file for today's date,
     * and syncs/shares to Notion (appending to the same daily page) or Google Keep per user preference.
     */
    suspend fun recordBreakJournalAndTakeBreak(
        focusLabel: String,
        reason: String,
        reflectionNote: String,
        breakMinutes: Int,
        destinationOverride: JournalDestination? = null,
        endSessionCompletely: Boolean = false
    ): JournalSubmissionResult {
        val settings = settingsFlow.first()
        val destination = destinationOverride ?: settings.journalDestination
        val nowMs = System.currentTimeMillis()
        val dateKey = DateTimeUtils.dateKeyFor(nowMs)

        val initialEntry = BreakJournalEntryEntity(
            dateKey = dateKey,
            timestampMs = nowMs,
            focusLabel = focusLabel,
            reason = reason.trim().ifBlank { "Mindful Break" },
            reflectionNote = reflectionNote.trim(),
            breakMinutes = breakMinutes.coerceAtLeast(1),
            destination = destination,
            syncStatus = JournalSyncStatus.PENDING_SYNC
        )

        val entryId = breakJournalDao.insertEntry(initialEntry)
        val savedEntry = initialEntry.copy(id = entryId)

        // Always append to the single daily markdown file for `dateKey`
        val journalsDir = File(context.filesDir, "journals")
        val dailyFile = DailyJournalFileAppender.appendEntry(journalsDir, savedEntry)
        val existingTarget = breakJournalDao.getDailyTarget(dateKey) ?: DailyJournalTargetEntity(dateKey = dateKey)
        breakJournalDao.upsertDailyTarget(
            existingTarget.copy(
                localFilePath = dailyFile.absolutePath,
                lastUpdatedMs = nowMs
            )
        )

        // Apply the break / stop Focus Mode
        if (endSessionCompletely) {
            preferences.stopManualFocusSession()
        } else {
            preferences.grantTempBypass(breakMinutes.coerceAtLeast(1) * 60_000L)
        }

        // Sync to preferred destination
        val (finalStatus, statusMessage) = when (destination) {
            JournalDestination.NOTION -> {
                val res = NotionJournalClient.appendOrCreateDailyJournalPage(
                    token = settings.notionToken,
                    parentId = settings.notionParentId,
                    existingPageId = existingTarget.notionPageId,
                    entry = savedEntry
                )
                if (res.success) {
                    if (res.pageId.isNotBlank()) {
                        breakJournalDao.upsertDailyTarget(
                            existingTarget.copy(
                                localFilePath = dailyFile.absolutePath,
                                notionPageId = res.pageId,
                                lastUpdatedMs = System.currentTimeMillis()
                            )
                        )
                    }
                    JournalSyncStatus.SYNCED_NOTION to res.message
                } else {
                    JournalSyncStatus.SYNC_FAILED to "${res.message} (Saved locally to ${dailyFile.name})"
                }
            }

            JournalDestination.GOOGLE_KEEP -> {
                val allToday = breakJournalDao.getEntriesForDate(dateKey)
                GoogleKeepBridge.launchShareToKeep(context, dateKey, allToday)
                JournalSyncStatus.SHARED_GOOGLE_KEEP to "Consolidated $dateKey journal (${allToday.size} entries) ready in Google Keep"
            }

            JournalDestination.LOCAL_FILE -> {
                JournalSyncStatus.LOCAL_ONLY to "Appended to daily file ${dailyFile.name}"
            }
        }

        breakJournalDao.updateSyncStatus(entryId, finalStatus)
        return JournalSubmissionResult(
            entryId = entryId,
            dateKey = dateKey,
            localFilePath = dailyFile.absolutePath,
            statusMessage = statusMessage,
            syncStatus = finalStatus
        )
    }

    suspend fun getDailyJournalText(dateKey: String): String {
        val entries = breakJournalDao.getEntriesForDate(dateKey)
        val (_, body) = GoogleKeepBridge.buildConsolidatedDailyNote(dateKey, entries)
        return body
    }

    suspend fun createStudyGroup(name: String, subject: String, dailyGoalMinutes: Int): StudyGroupEntity {
        ensureDatabaseSeeded()
        val code = "FL-${(1000..9999).random()}"
        val cleanName = name.trim().ifBlank { "Study Sprint" }
        val cleanSubject = subject.trim().ifBlank { "Focused Study" }
        val cleanGoal = dailyGoalMinutes.coerceAtLeast(15)
        val settings = settingsFlow.first()
        val stats = dailyStatsDao.getStatsForDate(DateTimeUtils.todayKey())
        val userId = preferences.getOrCreateUserId()
        val phoneHash = PhoneHashUtils.sha256NormalizedPhone(settings.userPhoneNumber)

        var remoteId = ""
        if (settings.isSupabaseConfigured) {
            val creator = buildRemoteSelfRecord(settings, userId, phoneHash, stats?.focusMinutes ?: 0, 0, false)
            val remoteRes = SupabaseSyncClient.createStudyGroup(
                url = settings.supabaseUrl,
                anonKey = settings.supabaseAnonKey,
                name = cleanName,
                subject = cleanSubject,
                inviteCode = code,
                dailyGoalMinutes = cleanGoal,
                creator = creator
            )
            if (remoteRes.success && remoteRes.data != null) {
                remoteId = remoteRes.data.id
            }
        }

        val group = StudyGroupEntity(
            remoteId = remoteId,
            name = cleanName,
            subject = cleanSubject,
            inviteCode = code,
            dailyGoalMinutes = cleanGoal,
            isJoined = true
        )
        val groupId = studyGroupDao.insertGroup(group)
        studyGroupDao.insertMember(
            StudyGroupMemberEntity(
                groupId = groupId,
                userId = userId,
                displayName = settings.userDisplayName,
                phoneNumber = "self",
                phoneHash = phoneHash,
                isCurrentUser = true,
                inviteStatus = InviteStatus.JOINED,
                todayFocusMinutes = stats?.focusMinutes ?: 0,
                todayScreenMinutes = 0,
                isFocusingNow = false
            )
        )
        return group.copy(id = groupId)
    }

    suspend fun joinStudyGroupByCode(code: String): Pair<StudyGroupEntity?, String> {
        ensureDatabaseSeeded()
        val clean = code.trim().uppercase()
        if (clean.isEmpty()) return null to "Enter a valid invite code."
        val existing = studyGroupDao.getGroupByInviteCode(clean)
        if (existing != null) return existing to "Already a member of ${existing.name}."

        val settings = settingsFlow.first()
        val userId = preferences.getOrCreateUserId()
        val phoneHash = PhoneHashUtils.sha256NormalizedPhone(settings.userPhoneNumber)
        val stats = dailyStatsDao.getStatsForDate(DateTimeUtils.todayKey())

        if (settings.isSupabaseConfigured) {
            val selfRecord = buildRemoteSelfRecord(settings, userId, phoneHash, stats?.focusMinutes ?: 0, 0, false)
            val remoteRes = SupabaseSyncClient.joinStudyGroupByCode(
                url = settings.supabaseUrl,
                anonKey = settings.supabaseAnonKey,
                inviteCode = clean,
                user = selfRecord
            )
            val joinedData = remoteRes.data
            if (remoteRes.success && joinedData != null) {
                val localGroupId = studyGroupDao.insertGroup(
                    StudyGroupEntity(
                        remoteId = joinedData.group.id,
                        name = joinedData.group.name,
                        subject = joinedData.group.subject,
                        inviteCode = joinedData.group.inviteCode,
                        dailyGoalMinutes = joinedData.group.dailyGoalMinutes,
                        isJoined = true
                    )
                )
                joinedData.members.forEach { member ->
                    val isSelf = member.userId == userId
                    studyGroupDao.insertMember(
                        StudyGroupMemberEntity(
                            groupId = localGroupId,
                            userId = member.userId,
                            displayName = member.displayName,
                            phoneNumber = if (isSelf) "self" else member.userId,
                            phoneHash = member.phoneHash,
                            isCurrentUser = isSelf,
                            inviteStatus = member.inviteStatus,
                            todayFocusMinutes = member.todayFocusMinutes,
                            todayScreenMinutes = member.todayScreenMinutes,
                            isFocusingNow = member.isFocusingNow
                        )
                    )
                }
                return studyGroupDao.getGroupByInviteCode(clean) to "Joined ${joinedData.group.name}!"
            }
            return null to remoteRes.message
        }

        // Local fallback when Supabase isn't configured yet
        val joined = StudyGroupEntity(
            name = "Group $clean",
            subject = "Local Study Group",
            inviteCode = clean,
            dailyGoalMinutes = 120,
            isJoined = true
        )
        val groupId = studyGroupDao.insertGroup(joined)
        studyGroupDao.insertMember(
            StudyGroupMemberEntity(
                groupId = groupId,
                userId = userId,
                displayName = settings.userDisplayName,
                phoneNumber = "self",
                phoneHash = phoneHash,
                isCurrentUser = true,
                inviteStatus = InviteStatus.JOINED,
                todayFocusMinutes = stats?.focusMinutes ?: 0
            )
        )
        return joined.copy(id = groupId) to "Joined local group $clean (connect Supabase in Rules for cross-device groups)."
    }

    suspend fun inviteContactToGroup(group: StudyGroupEntity, contact: DeviceContact) {
        val existingMembers = studyGroupDao.getMembersForGroup(group.id)
        val contactHash = PhoneHashUtils.sha256NormalizedPhone(contact.phoneNumber)
        if (existingMembers.any { it.phoneNumber == contact.phoneNumber || (contactHash.isNotEmpty() && it.phoneHash == contactHash) }) {
            return
        }

        val settings = settingsFlow.first()
        var matchedUser: RemoteUserRecord? = null
        if (settings.isSupabaseConfigured && contactHash.isNotEmpty()) {
            val lookup = SupabaseSyncClient.fetchUsersByPhoneHashes(
                url = settings.supabaseUrl,
                anonKey = settings.supabaseAnonKey,
                phoneHashes = listOf(contactHash)
            )
            matchedUser = lookup.data?.firstOrNull()
        }

        val memberUserId = matchedUser?.userId ?: "contact_${contact.normalizedPhone}"
        val status = if (matchedUser != null) InviteStatus.JOINED else InviteStatus.INVITED_VIA_CONTACT

        studyGroupDao.insertMember(
            StudyGroupMemberEntity(
                groupId = group.id,
                userId = memberUserId,
                displayName = contact.name,
                phoneNumber = contact.phoneNumber,
                phoneHash = contactHash,
                isCurrentUser = false,
                inviteStatus = status,
                todayFocusMinutes = matchedUser?.focusMinutesToday ?: 0,
                todayScreenMinutes = matchedUser?.screenMinutesToday ?: 0,
                isFocusingNow = matchedUser?.isFocusingNow ?: false
            )
        )

        if (settings.isSupabaseConfigured && group.remoteId.isNotBlank()) {
            SupabaseSyncClient.inviteMemberToGroup(
                url = settings.supabaseUrl,
                anonKey = settings.supabaseAnonKey,
                remoteGroupId = group.remoteId,
                memberUserId = memberUserId,
                displayName = contact.name,
                phoneHash = contactHash
            )
        }

        if (matchedUser != null) {
            leaderboardDao.upsertEntry(
                LeaderboardEntryEntity(
                    userId = matchedUser.userId,
                    displayName = contact.name,
                    phoneNormalized = contact.normalizedPhone,
                    phoneHash = contactHash,
                    isActiveUser = true,
                    isInContacts = true,
                    focusMinutesToday = matchedUser.focusMinutesToday,
                    screenMinutesToday = matchedUser.screenMinutesToday,
                    focusStreakDays = matchedUser.focusStreakDays,
                    currentStatusLabel = matchedUser.currentStatusLabel
                )
            )
        }
    }

    suspend fun syncCurrentUserSocialStats(
        screenTimeMinutesToday: Int,
        contacts: List<DeviceContact> = emptyList()
    ): String? {
        ensureDatabaseSeeded()
        val settings = settingsFlow.first()
        val today = DateTimeUtils.todayKey()
        val stats = dailyStatsDao.getStatsForDate(today)
        val focusMinutes = stats?.focusMinutes ?: 0
        val allStats = dailyStatsDao.getAllStatsDesc()
        val streakDays = FocusStreakCalculator.currentStreakDays(allStats, today)
        val focusState = FocusPolicyEngine.resolveFocusState(settings, scheduleDao.getEnabledSchedules())
        val userId = preferences.getOrCreateUserId()
        val phoneHash = PhoneHashUtils.sha256NormalizedPhone(settings.userPhoneNumber)

        studyGroupDao.updateCurrentUserStatsAcrossGroups(
            focusMins = focusMinutes,
            screenMins = screenTimeMinutesToday,
            isFocusing = focusState.isFocusActive,
            displayName = settings.userDisplayName
        )

        leaderboardDao.upsertEntry(
            LeaderboardEntryEntity(
                userId = "self",
                displayName = settings.userDisplayName,
                phoneHash = phoneHash,
                isCurrentUser = true,
                isActiveUser = true,
                isInContacts = true,
                focusMinutesToday = focusMinutes,
                screenMinutesToday = screenTimeMinutesToday,
                focusStreakDays = streakDays,
                currentStatusLabel = if (focusState.isFocusActive) "Focusing" else "Ready"
            )
        )

        if (!settings.isSupabaseConfigured) {
            return null
        }

        val selfRecord = buildRemoteSelfRecord(
            settings = settings,
            userId = userId,
            phoneHash = phoneHash,
            focusMinutes = focusMinutes,
            screenMinutes = screenTimeMinutesToday,
            isFocusing = focusState.isFocusActive,
            streakDays = streakDays
        )
        val upsertRes = SupabaseSyncClient.upsertUserStats(
            url = settings.supabaseUrl,
            anonKey = settings.supabaseAnonKey,
            user = selfRecord
        )
        if (!upsertRes.success) {
            return upsertRes.message
        }

        return refreshCommunityFromSupabase(contacts)
    }

    suspend fun refreshCommunityFromSupabase(contacts: List<DeviceContact>): String? {
        val settings = settingsFlow.first()
        if (!settings.isSupabaseConfigured) return "Configure Supabase URL & Anon Key in Rules for live sync."

        val userId = preferences.getOrCreateUserId()
        val contactNamesByHash = contacts.associate {
            PhoneHashUtils.sha256NormalizedPhone(it.phoneNumber) to it.name
        }.filterKeys { it.isNotEmpty() }

        val activeRes = SupabaseSyncClient.fetchActiveLeaderboard(
            url = settings.supabaseUrl,
            anonKey = settings.supabaseAnonKey
        )
        if (!activeRes.success) {
            return activeRes.message
        }

        val remoteUsers = activeRes.data.orEmpty().toMutableList()
        if (contactNamesByHash.isNotEmpty()) {
            val contactMatches = SupabaseSyncClient.fetchUsersByPhoneHashes(
                url = settings.supabaseUrl,
                anonKey = settings.supabaseAnonKey,
                phoneHashes = contactNamesByHash.keys.toList()
            )
            if (contactMatches.success) {
                val existingIds = remoteUsers.mapTo(mutableSetOf()) { it.userId }
                contactMatches.data.orEmpty().forEach { match ->
                    if (match.userId !in existingIds) remoteUsers.add(match)
                }
            }
        }

        val entities = remoteUsers
            .filter { it.userId != userId }
            .map { remote ->
                SupabaseSyncClient.toLeaderboardEntity(
                    remote = remote,
                    currentUserId = userId,
                    contactNamesByHash = contactNamesByHash
                )
            }
        leaderboardDao.replaceRemoteEntries(entities)

        // Sync joined study groups from Supabase
        val groupsRes = SupabaseSyncClient.fetchGroupsForUser(
            url = settings.supabaseUrl,
            anonKey = settings.supabaseAnonKey,
            userId = userId
        )
        if (groupsRes.success) {
            groupsRes.data.orEmpty().forEach { remoteGroup ->
                val existingLocal = studyGroupDao.getGroupByInviteCode(remoteGroup.group.inviteCode)
                val localGroupId = if (existingLocal != null) {
                    if (existingLocal.remoteId.isBlank()) {
                        studyGroupDao.updateRemoteId(existingLocal.id, remoteGroup.group.id)
                    }
                    existingLocal.id
                } else {
                    studyGroupDao.insertGroup(
                        StudyGroupEntity(
                            remoteId = remoteGroup.group.id,
                            name = remoteGroup.group.name,
                            subject = remoteGroup.group.subject,
                            inviteCode = remoteGroup.group.inviteCode,
                            dailyGoalMinutes = remoteGroup.group.dailyGoalMinutes,
                            isJoined = true
                        )
                    )
                }
                studyGroupDao.deleteMembersForGroup(localGroupId)
                remoteGroup.members.forEach { member ->
                    val isSelf = member.userId == userId
                    val contactAlias = member.phoneHash.takeIf { it.isNotBlank() }?.let { contactNamesByHash[it] }
                    studyGroupDao.insertMember(
                        StudyGroupMemberEntity(
                            groupId = localGroupId,
                            userId = member.userId,
                            displayName = if (isSelf) settings.userDisplayName else (contactAlias ?: member.displayName),
                            phoneNumber = if (isSelf) "self" else member.userId,
                            phoneHash = member.phoneHash,
                            isCurrentUser = isSelf,
                            inviteStatus = member.inviteStatus,
                            todayFocusMinutes = member.todayFocusMinutes,
                            todayScreenMinutes = member.todayScreenMinutes,
                            isFocusingNow = member.isFocusingNow
                        )
                    )
                }
            }
        }

        return null
    }

    suspend fun markMatchedContactsOnLeaderboard(contacts: List<DeviceContact>) {
        if (contacts.isEmpty()) return
        val contactPhones = contacts.associateBy { it.normalizedPhone }
        val contactHashes = contacts.associateBy { PhoneHashUtils.sha256NormalizedPhone(it.phoneNumber) }
        val existing = leaderboardDao.getAllEntries()
        val updated = existing.map { entry ->
            val matched = contactPhones[entry.phoneNormalized] ?: contactHashes[entry.phoneHash]
            if (matched != null) {
                entry.copy(
                    isInContacts = true,
                    displayName = matched.name
                )
            } else {
                entry
            }
        }
        leaderboardDao.upsertEntries(updated)
    }

    private fun buildRemoteSelfRecord(
        settings: FocusSettings,
        userId: String,
        phoneHash: String,
        focusMinutes: Int,
        screenMinutes: Int,
        isFocusing: Boolean,
        streakDays: Int = 0
    ): RemoteUserRecord = RemoteUserRecord(
        userId = userId,
        displayName = settings.userDisplayName,
        phoneHash = phoneHash,
        focusMinutesToday = focusMinutes,
        screenMinutesToday = screenMinutes,
        focusStreakDays = streakDays,
        isFocusingNow = isFocusing,
        currentStatusLabel = if (isFocusing) "Focusing" else "Ready",
        isActiveUser = true,
        lastActiveDate = DateTimeUtils.todayKey()
    )
}
