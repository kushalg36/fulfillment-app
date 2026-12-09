package com.fulfillment.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        DailyStatsEntity::class,
        SwipeLogEntity::class,
        FocusScheduleEntity::class,
        AppRuleEntity::class,
        CalendarPromptEntity::class,
        BreakJournalEntryEntity::class,
        DailyJournalTargetEntity::class,
        StudyGroupEntity::class,
        StudyGroupMemberEntity::class,
        LeaderboardEntryEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class FulfillmentDatabase : RoomDatabase() {
    abstract fun dailyStatsDao(): DailyStatsDao
    abstract fun focusScheduleDao(): FocusScheduleDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun calendarPromptDao(): CalendarPromptDao
    abstract fun breakJournalDao(): BreakJournalDao
    abstract fun studyGroupDao(): StudyGroupDao
    abstract fun leaderboardDao(): LeaderboardDao

    companion object {
        @Volatile
        private var INSTANCE: FulfillmentDatabase? = null

        fun getInstance(context: Context): FulfillmentDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): FulfillmentDatabase {
            return Room.databaseBuilder(
                context,
                FulfillmentDatabase::class.java,
                "fulfillment.db"
            )
                .fallbackToDestructiveMigration()
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaults(getInstance(context))
                        }
                    }
                })
                .build()
        }

        private val seedMutex = kotlinx.coroutines.sync.Mutex()
        @Volatile
        private var seeded = false

        suspend fun ensureSeeded(db: FulfillmentDatabase) {
            if (seeded) return
            seedMutex.lock()
            try {
                if (!seeded) {
                    seedDefaults(db)
                    seeded = true
                }
            } finally {
                seedMutex.unlock()
            }
        }

        suspend fun seedDefaults(db: FulfillmentDatabase) {
            db.appRuleDao().insertDefaults(defaultAppRules())
            if (db.focusScheduleDao().countSchedules() == 0) {
                db.focusScheduleDao().upsertSchedule(
                    FocusScheduleEntity(
                        name = "Deep Work Morning",
                        startMinuteOfDay = 9 * 60,
                        endMinuteOfDay = 12 * 60,
                        daysOfWeekMask = 0b0011111, // Mon-Fri
                        isEnabled = false,
                        blockShortFormOnly = true
                    )
                )
                db.focusScheduleDao().upsertSchedule(
                    FocusScheduleEntity(
                        name = "Night Wind-Down",
                        startMinuteOfDay = 22 * 60,
                        endMinuteOfDay = 7 * 60,
                        daysOfWeekMask = 0b1111111, // Daily
                        isEnabled = false,
                        blockShortFormOnly = true
                    )
                )
            }

            if (db.leaderboardDao().countEntries() == 0) {
                db.leaderboardDao().upsertEntries(defaultCommunityLeaderboard())
            }
            if (db.studyGroupDao().getAllGroups().isEmpty()) {
                val groupId = db.studyGroupDao().insertGroup(
                    StudyGroupEntity(
                        name = "Deep Work Cohort",
                        subject = "Distraction-Free Study",
                        inviteCode = "FULFILL-101",
                        dailyGoalMinutes = 120,
                        isJoined = true
                    )
                )
                db.studyGroupDao().insertMembers(
                    listOf(
                        StudyGroupMemberEntity(
                            groupId = groupId,
                            userId = "self",
                            displayName = "You",
                            phoneNumber = "self",
                            isCurrentUser = true,
                            inviteStatus = InviteStatus.JOINED,
                            todayFocusMinutes = 0,
                            todayScreenMinutes = 0,
                            isFocusingNow = false
                        )
                    )
                )
            }
        }

        fun defaultCommunityLeaderboard(): List<LeaderboardEntryEntity> = listOf(
            LeaderboardEntryEntity(
                userId = "self",
                displayName = "You",
                isCurrentUser = true,
                isActiveUser = true,
                isInContacts = true,
                focusMinutesToday = 0,
                screenMinutesToday = 0,
                focusStreakDays = 0,
                currentStatusLabel = "Ready"
            )
        )

        fun defaultAppRules(): List<AppRuleEntity> = listOf(
            AppRuleEntity(
                packageName = "com.instagram.android",
                appName = "Instagram",
                ruleMode = AppRuleMode.BLOCK_SHORT_FORM_ONLY,
                allowLongFormContent = true,
                isShortFormCapable = true
            ),
            AppRuleEntity(
                packageName = "com.google.android.youtube",
                appName = "YouTube",
                ruleMode = AppRuleMode.BLOCK_SHORT_FORM_ONLY,
                allowLongFormContent = true,
                isShortFormCapable = true
            ),
            AppRuleEntity(
                packageName = "com.zhiliaoapp.musically",
                appName = "TikTok",
                ruleMode = AppRuleMode.BLOCK_ENTIRE_APP,
                allowLongFormContent = false,
                isShortFormCapable = true
            ),
            AppRuleEntity(
                packageName = "com.ss.android.ugc.trill",
                appName = "TikTok (Global)",
                ruleMode = AppRuleMode.BLOCK_ENTIRE_APP,
                allowLongFormContent = false,
                isShortFormCapable = true
            ),
            AppRuleEntity(
                packageName = "com.snapchat.android",
                appName = "Snapchat",
                ruleMode = AppRuleMode.BLOCK_SHORT_FORM_ONLY,
                allowLongFormContent = true,
                isShortFormCapable = true
            ),
            AppRuleEntity(
                packageName = "com.facebook.katana",
                appName = "Facebook",
                ruleMode = AppRuleMode.BLOCK_SHORT_FORM_ONLY,
                allowLongFormContent = true,
                isShortFormCapable = true
            ),
            AppRuleEntity(
                packageName = "com.reddit.frontpage",
                appName = "Reddit",
                ruleMode = AppRuleMode.BLOCK_SHORT_FORM_ONLY,
                allowLongFormContent = true,
                isShortFormCapable = true
            )
        )
    }
}
