package com.fulfillment.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_stats")
data class DailyStatsEntity(
    @PrimaryKey
    val dateKey: String, // yyyy-MM-dd
    val unlockCount: Int = 0,
    val reelsSwipeCount: Int = 0,
    val shortsSwipeCount: Int = 0,
    val otherShortFormSwipeCount: Int = 0,
    val blockedAttemptCount: Int = 0,
    val focusMinutes: Int = 0
) {
    val totalShortFormSwipes: Int
        get() = reelsSwipeCount + shortsSwipeCount + otherShortFormSwipeCount

    val estimatedSavedMinutes: Int
        get() = blockedAttemptCount * 3
}

@Entity(tableName = "swipe_logs")
data class SwipeLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val dateKey: String,
    val packageName: String,
    val platform: String, // "IG_REELS", "YT_SHORTS", "TIKTOK", "FB_REELS", "SNAP_SPOTLIGHT", "OTHER"
    val timestampMs: Long,
    val wasBlocked: Boolean
)

@Entity(tableName = "focus_schedules")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val startMinuteOfDay: Int, // 0..1439
    val endMinuteOfDay: Int,   // 0..1439 (if < startMinuteOfDay, spans midnight)
    val daysOfWeekMask: Int,   // Bit 0 = Monday .. Bit 6 = Sunday (1..127)
    val isEnabled: Boolean = true,
    val blockShortFormOnly: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class AppRuleMode {
    ALLOW,
    BLOCK_SHORT_FORM_ONLY,
    BLOCK_ENTIRE_APP
}

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val ruleMode: AppRuleMode,
    val allowLongFormContent: Boolean = true,
    val dailyLimitMinutes: Int = 0, // 0 = no limit
    val isShortFormCapable: Boolean = false
)

enum class CalendarPromptStatus {
    PENDING,
    NOTIFIED,
    ACCEPTED,
    SNOOZED,
    DISMISSED
}

@Entity(tableName = "calendar_prompts")
data class CalendarPromptEntity(
    @PrimaryKey
    val eventKey: String, // "${eventId}_${instanceStartMs}"
    val eventId: Long,
    val title: String,
    val calendarName: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val status: CalendarPromptStatus = CalendarPromptStatus.PENDING,
    val updatedAtMs: Long = System.currentTimeMillis()
)

enum class JournalDestination {
    NOTION,
    GOOGLE_KEEP,
    LOCAL_FILE
}

enum class JournalSyncStatus {
    LOCAL_ONLY,
    SYNCED_NOTION,
    SHARED_GOOGLE_KEEP,
    PENDING_SYNC,
    SYNC_FAILED
}

@Entity(tableName = "break_journal_entries")
data class BreakJournalEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val dateKey: String, // yyyy-MM-dd
    val timestampMs: Long,
    val focusLabel: String,
    val reason: String,
    val reflectionNote: String,
    val breakMinutes: Int,
    val destination: JournalDestination,
    val syncStatus: JournalSyncStatus = JournalSyncStatus.LOCAL_ONLY
)

@Entity(tableName = "daily_journal_targets")
data class DailyJournalTargetEntity(
    @PrimaryKey
    val dateKey: String, // yyyy-MM-dd (ensures 1 file / 1 Notion page per date)
    val localFilePath: String = "",
    val notionPageId: String = "",
    val lastUpdatedMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_groups")
data class StudyGroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val remoteId: String = "",
    val name: String,
    val subject: String,
    val inviteCode: String,
    val dailyGoalMinutes: Int = 120,
    val isJoined: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class InviteStatus {
    JOINED,
    INVITED_VIA_CONTACT
}

@Entity(tableName = "study_group_members")
data class StudyGroupMemberEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val groupId: Long,
    val userId: String = "",
    val displayName: String,
    val phoneNumber: String,
    val phoneHash: String = "",
    val isCurrentUser: Boolean = false,
    val inviteStatus: InviteStatus = InviteStatus.INVITED_VIA_CONTACT,
    val todayFocusMinutes: Int = 0,
    val todayScreenMinutes: Int = 0,
    val isFocusingNow: Boolean = false
)

@Entity(tableName = "leaderboard_entries")
data class LeaderboardEntryEntity(
    @PrimaryKey
    val userId: String,
    val displayName: String,
    val phoneNormalized: String = "",
    val phoneHash: String = "",
    val isCurrentUser: Boolean = false,
    val isActiveUser: Boolean = true,
    val isInContacts: Boolean = false,
    val focusMinutesToday: Int = 0,
    val screenMinutesToday: Int = 0,
    val focusStreakDays: Int = 1,
    val currentStatusLabel: String = "Focusing"
)
