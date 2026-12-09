package com.fulfillment.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyStatsDao {
    @Query("SELECT * FROM daily_stats WHERE dateKey = :dateKey")
    fun observeStatsForDate(dateKey: String): Flow<DailyStatsEntity?>

    @Query("SELECT * FROM daily_stats WHERE dateKey = :dateKey")
    suspend fun getStatsForDate(dateKey: String): DailyStatsEntity?

    @Query("SELECT * FROM daily_stats ORDER BY dateKey DESC LIMIT :limit")
    fun observeRecentStats(limit: Int = 7): Flow<List<DailyStatsEntity>>

    @Query("SELECT * FROM daily_stats ORDER BY dateKey DESC")
    suspend fun getAllStatsDesc(): List<DailyStatsEntity>

    @Query("SELECT * FROM daily_stats ORDER BY dateKey DESC")
    fun observeAllStatsDesc(): Flow<List<DailyStatsEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(stats: DailyStatsEntity)

    @Query("UPDATE daily_stats SET unlockCount = unlockCount + 1 WHERE dateKey = :dateKey")
    suspend fun incrementUnlocks(dateKey: String)

    @Query("UPDATE daily_stats SET reelsSwipeCount = reelsSwipeCount + 1 WHERE dateKey = :dateKey")
    suspend fun incrementReelsSwipes(dateKey: String)

    @Query("UPDATE daily_stats SET shortsSwipeCount = shortsSwipeCount + 1 WHERE dateKey = :dateKey")
    suspend fun incrementShortsSwipes(dateKey: String)

    @Query("UPDATE daily_stats SET otherShortFormSwipeCount = otherShortFormSwipeCount + 1 WHERE dateKey = :dateKey")
    suspend fun incrementOtherShortFormSwipes(dateKey: String)

    @Query("UPDATE daily_stats SET blockedAttemptCount = blockedAttemptCount + 1 WHERE dateKey = :dateKey")
    suspend fun incrementBlockedAttempts(dateKey: String)

    @Query("UPDATE daily_stats SET focusMinutes = focusMinutes + :minutes WHERE dateKey = :dateKey")
    suspend fun addFocusMinutes(dateKey: String, minutes: Int)

    @Insert
    suspend fun insertSwipeLog(log: SwipeLogEntity)

    @Query("SELECT * FROM swipe_logs WHERE dateKey = :dateKey ORDER BY timestampMs DESC")
    fun observeSwipeLogsForDate(dateKey: String): Flow<List<SwipeLogEntity>>
}

@Dao
interface FocusScheduleDao {
    @Query("SELECT * FROM focus_schedules ORDER BY startMinuteOfDay ASC")
    fun observeAllSchedules(): Flow<List<FocusScheduleEntity>>

    @Query("SELECT COUNT(*) FROM focus_schedules")
    suspend fun countSchedules(): Int

    @Query("SELECT * FROM focus_schedules WHERE isEnabled = 1")
    suspend fun getEnabledSchedules(): List<FocusScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(schedule: FocusScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: FocusScheduleEntity)

    @Query("DELETE FROM focus_schedules WHERE id = :id")
    suspend fun deleteScheduleById(id: Long)

    @Query("UPDATE focus_schedules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setScheduleEnabled(id: Long, enabled: Boolean)
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY isShortFormCapable DESC, appName ASC")
    fun observeAllRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAllRules(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName")
    suspend fun getRule(packageName: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaults(rules: List<AppRuleEntity>)
}

@Dao
interface CalendarPromptDao {
    @Query("SELECT * FROM calendar_prompts WHERE endTimeMs >= :nowMs ORDER BY startTimeMs ASC")
    fun observeUpcomingPrompts(nowMs: Long): Flow<List<CalendarPromptEntity>>

    @Query("SELECT * FROM calendar_prompts WHERE eventKey = :eventKey")
    suspend fun getPrompt(eventKey: String): CalendarPromptEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(prompt: CalendarPromptEntity)

    @Query("UPDATE calendar_prompts SET title = :title, calendarName = :calendarName, startTimeMs = :startTimeMs, endTimeMs = :endTimeMs, updatedAtMs = :updatedAtMs WHERE eventKey = :eventKey")
    suspend fun updateEventDetails(
        eventKey: String,
        title: String,
        calendarName: String,
        startTimeMs: Long,
        endTimeMs: Long,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE calendar_prompts SET status = :status, updatedAtMs = :updatedAtMs WHERE eventKey = :eventKey")
    suspend fun updateStatus(eventKey: String, status: CalendarPromptStatus, updatedAtMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM calendar_prompts WHERE endTimeMs < :olderThanMs")
    suspend fun pruneExpired(olderThanMs: Long)
}

@Dao
interface BreakJournalDao {
    @Query("SELECT * FROM break_journal_entries ORDER BY timestampMs DESC")
    fun observeAllEntries(): Flow<List<BreakJournalEntryEntity>>

    @Query("SELECT * FROM break_journal_entries WHERE dateKey = :dateKey ORDER BY timestampMs ASC")
    suspend fun getEntriesForDate(dateKey: String): List<BreakJournalEntryEntity>

    @Query("SELECT * FROM break_journal_entries WHERE dateKey = :dateKey ORDER BY timestampMs ASC")
    fun observeEntriesForDate(dateKey: String): Flow<List<BreakJournalEntryEntity>>

    @Insert
    suspend fun insertEntry(entry: BreakJournalEntryEntity): Long

    @Query("UPDATE break_journal_entries SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, status: JournalSyncStatus)

    @Query("SELECT * FROM daily_journal_targets WHERE dateKey = :dateKey")
    suspend fun getDailyTarget(dateKey: String): DailyJournalTargetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyTarget(target: DailyJournalTargetEntity)
}

@Dao
interface StudyGroupDao {
    @Query("SELECT * FROM study_groups ORDER BY createdAtMs DESC")
    fun observeAllGroups(): Flow<List<StudyGroupEntity>>

    @Query("SELECT * FROM study_groups")
    suspend fun getAllGroups(): List<StudyGroupEntity>

    @Query("SELECT * FROM study_groups WHERE inviteCode = :inviteCode LIMIT 1")
    suspend fun getGroupByInviteCode(inviteCode: String): StudyGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: StudyGroupEntity): Long

    @Query("UPDATE study_groups SET remoteId = :remoteId WHERE id = :localId")
    suspend fun updateRemoteId(localId: Long, remoteId: String)

    @Query("SELECT * FROM study_group_members WHERE groupId = :groupId ORDER BY todayFocusMinutes DESC")
    fun observeMembersForGroup(groupId: Long): Flow<List<StudyGroupMemberEntity>>

    @Query("SELECT * FROM study_group_members ORDER BY todayFocusMinutes DESC")
    fun observeAllMembers(): Flow<List<StudyGroupMemberEntity>>

    @Query("SELECT * FROM study_group_members WHERE groupId = :groupId")
    suspend fun getMembersForGroup(groupId: Long): List<StudyGroupMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: StudyGroupMemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMembers(members: List<StudyGroupMemberEntity>)

    @Query("DELETE FROM study_group_members WHERE groupId = :groupId")
    suspend fun deleteMembersForGroup(groupId: Long)

    @Query("UPDATE study_group_members SET todayFocusMinutes = :focusMins, todayScreenMinutes = :screenMins, isFocusingNow = :isFocusing, displayName = :displayName WHERE isCurrentUser = 1")
    suspend fun updateCurrentUserStatsAcrossGroups(focusMins: Int, screenMins: Int, isFocusing: Boolean, displayName: String)
}

@Dao
interface LeaderboardDao {
    @Query("SELECT * FROM leaderboard_entries WHERE isActiveUser = 1")
    fun observeActiveLeaderboard(): Flow<List<LeaderboardEntryEntity>>

    @Query("SELECT * FROM leaderboard_entries")
    suspend fun getAllEntries(): List<LeaderboardEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(entries: List<LeaderboardEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: LeaderboardEntryEntity)

    @Query("DELETE FROM leaderboard_entries WHERE isCurrentUser = 0")
    suspend fun clearRemoteEntries()

    @Transaction
    suspend fun replaceRemoteEntries(entries: List<LeaderboardEntryEntity>) {
        clearRemoteEntries()
        if (entries.isNotEmpty()) {
            upsertEntries(entries)
        }
    }

    @Query("SELECT COUNT(*) FROM leaderboard_entries")
    suspend fun countEntries(): Int
}
