package com.fulfillment.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fulfillment.app.data.local.JournalDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fulfillment_prefs")

enum class FocusSource {
    NONE,
    MANUAL,
    SCHEDULE,
    CALENDAR
}

data class FocusSettings(
    val manualFocusActive: Boolean = false,
    val manualFocusEndTimeMs: Long = 0L,
    val activeFocusSource: FocusSource = FocusSource.NONE,
    val activeFocusLabel: String = "",
    val alwaysBlockShortForm: Boolean = false,
    val allowIgPostsInFocus: Boolean = true,
    val allowLongYtInFocus: Boolean = true,
    val calendarAutoPromptEnabled: Boolean = true,
    val calendarLeadMinutes: Int = 15,
    val breathingDelaySeconds: Int = 5,
    val dailyUnlockGoal: Int = 50,
    val dailyScreenTimeGoalMinutes: Int = 180,
    val tempBypassUntilMs: Long = 0L,
    val requireJournalOnBreak: Boolean = true,
    val journalDestination: JournalDestination = JournalDestination.GOOGLE_KEEP,
    val notionToken: String = "",
    val notionParentId: String = "",
    val userDisplayName: String = "You",
    val strictModeEnabled: Boolean = false,
    val dailyFocusGoalMinutes: Int = 60,
    val userId: String = "",
    val userPhoneNumber: String = "",
    val supabaseUrl: String = "",
    val supabaseAnonKey: String = ""
) {
    val isSupabaseConfigured: Boolean
        get() = supabaseUrl.isNotBlank() && supabaseAnonKey.isNotBlank()
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val MANUAL_FOCUS_ACTIVE = booleanPreferencesKey("manual_focus_active")
        val MANUAL_FOCUS_END_TIME_MS = longPreferencesKey("manual_focus_end_time_ms")
        val ACTIVE_FOCUS_SOURCE = stringPreferencesKey("active_focus_source")
        val ACTIVE_FOCUS_LABEL = stringPreferencesKey("active_focus_label")
        val ALWAYS_BLOCK_SHORT_FORM = booleanPreferencesKey("always_block_short_form")
        val ALLOW_IG_POSTS = booleanPreferencesKey("allow_ig_posts")
        val ALLOW_LONG_YT = booleanPreferencesKey("allow_long_yt")
        val CALENDAR_AUTO_PROMPT = booleanPreferencesKey("calendar_auto_prompt")
        val CALENDAR_LEAD_MINUTES = intPreferencesKey("calendar_lead_minutes")
        val BREATHING_DELAY_SECONDS = intPreferencesKey("breathing_delay_seconds")
        val DAILY_UNLOCK_GOAL = intPreferencesKey("daily_unlock_goal")
        val DAILY_SCREEN_GOAL_MINS = intPreferencesKey("daily_screen_goal_mins")
        val TEMP_BYPASS_UNTIL_MS = longPreferencesKey("temp_bypass_until_ms")
        val REQUIRE_JOURNAL_ON_BREAK = booleanPreferencesKey("require_journal_on_break")
        val JOURNAL_DESTINATION = stringPreferencesKey("journal_destination")
        val NOTION_TOKEN = stringPreferencesKey("notion_token")
        val NOTION_PARENT_ID = stringPreferencesKey("notion_parent_id")
        val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val STRICT_MODE_ENABLED = booleanPreferencesKey("strict_mode_enabled")
        val DAILY_FOCUS_GOAL_MINS = intPreferencesKey("daily_focus_goal_mins")
        val USER_ID = stringPreferencesKey("user_id")
        val USER_PHONE_NUMBER = stringPreferencesKey("user_phone_number")
        val SUPABASE_URL = stringPreferencesKey("supabase_url")
        val SUPABASE_ANON_KEY = stringPreferencesKey("supabase_anon_key")
    }

    val settingsFlow: Flow<FocusSettings> = context.dataStore.data.map { prefs ->
        FocusSettings(
            manualFocusActive = prefs[Keys.MANUAL_FOCUS_ACTIVE] ?: false,
            manualFocusEndTimeMs = prefs[Keys.MANUAL_FOCUS_END_TIME_MS] ?: 0L,
            activeFocusSource = runCatching {
                FocusSource.valueOf(prefs[Keys.ACTIVE_FOCUS_SOURCE] ?: FocusSource.NONE.name)
            }.getOrDefault(FocusSource.NONE),
            activeFocusLabel = prefs[Keys.ACTIVE_FOCUS_LABEL] ?: "",
            alwaysBlockShortForm = prefs[Keys.ALWAYS_BLOCK_SHORT_FORM] ?: false,
            allowIgPostsInFocus = prefs[Keys.ALLOW_IG_POSTS] ?: true,
            allowLongYtInFocus = prefs[Keys.ALLOW_LONG_YT] ?: true,
            calendarAutoPromptEnabled = prefs[Keys.CALENDAR_AUTO_PROMPT] ?: true,
            calendarLeadMinutes = prefs[Keys.CALENDAR_LEAD_MINUTES] ?: 15,
            breathingDelaySeconds = prefs[Keys.BREATHING_DELAY_SECONDS] ?: 5,
            dailyUnlockGoal = prefs[Keys.DAILY_UNLOCK_GOAL] ?: 50,
            dailyScreenTimeGoalMinutes = prefs[Keys.DAILY_SCREEN_GOAL_MINS] ?: 180,
            tempBypassUntilMs = prefs[Keys.TEMP_BYPASS_UNTIL_MS] ?: 0L,
            requireJournalOnBreak = prefs[Keys.REQUIRE_JOURNAL_ON_BREAK] ?: true,
            journalDestination = runCatching {
                JournalDestination.valueOf(prefs[Keys.JOURNAL_DESTINATION] ?: JournalDestination.GOOGLE_KEEP.name)
            }.getOrDefault(JournalDestination.GOOGLE_KEEP),
            notionToken = prefs[Keys.NOTION_TOKEN] ?: "",
            notionParentId = prefs[Keys.NOTION_PARENT_ID] ?: "",
            userDisplayName = prefs[Keys.USER_DISPLAY_NAME] ?: "You",
            strictModeEnabled = prefs[Keys.STRICT_MODE_ENABLED] ?: false,
            dailyFocusGoalMinutes = prefs[Keys.DAILY_FOCUS_GOAL_MINS] ?: 60,
            userId = prefs[Keys.USER_ID] ?: "",
            userPhoneNumber = prefs[Keys.USER_PHONE_NUMBER] ?: "",
            supabaseUrl = prefs[Keys.SUPABASE_URL] ?: "",
            supabaseAnonKey = prefs[Keys.SUPABASE_ANON_KEY] ?: ""
        )
    }

    suspend fun startFocusSession(
        source: FocusSource,
        label: String,
        endTimeMs: Long = 0L
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MANUAL_FOCUS_ACTIVE] = true
            prefs[Keys.MANUAL_FOCUS_END_TIME_MS] = endTimeMs
            prefs[Keys.ACTIVE_FOCUS_SOURCE] = source.name
            prefs[Keys.ACTIVE_FOCUS_LABEL] = label
            prefs[Keys.TEMP_BYPASS_UNTIL_MS] = 0L
        }
    }

    suspend fun stopManualFocusSession() {
        context.dataStore.edit { prefs ->
            prefs[Keys.MANUAL_FOCUS_ACTIVE] = false
            prefs[Keys.MANUAL_FOCUS_END_TIME_MS] = 0L
            prefs[Keys.ACTIVE_FOCUS_SOURCE] = FocusSource.NONE.name
            prefs[Keys.ACTIVE_FOCUS_LABEL] = ""
        }
    }

    suspend fun setAlwaysBlockShortForm(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALWAYS_BLOCK_SHORT_FORM] = enabled }
    }

    suspend fun setAllowIgPostsInFocus(allowed: Boolean) {
        context.dataStore.edit { it[Keys.ALLOW_IG_POSTS] = allowed }
    }

    suspend fun setAllowLongYtInFocus(allowed: Boolean) {
        context.dataStore.edit { it[Keys.ALLOW_LONG_YT] = allowed }
    }

    suspend fun setCalendarAutoPromptEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CALENDAR_AUTO_PROMPT] = enabled }
    }

    suspend fun setCalendarLeadMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.CALENDAR_LEAD_MINUTES] = minutes.coerceIn(5, 60) }
    }

    suspend fun setBreathingDelaySeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.BREATHING_DELAY_SECONDS] = seconds.coerceIn(0, 15) }
    }

    suspend fun setDailyGoals(unlockGoal: Int, screenTimeMinutesGoal: Int) {
        context.dataStore.edit {
            it[Keys.DAILY_UNLOCK_GOAL] = unlockGoal.coerceAtLeast(1)
            it[Keys.DAILY_SCREEN_GOAL_MINS] = screenTimeMinutesGoal.coerceAtLeast(15)
        }
    }

    suspend fun grantTempBypass(durationMs: Long) {
        context.dataStore.edit {
            it[Keys.TEMP_BYPASS_UNTIL_MS] = System.currentTimeMillis() + durationMs
        }
    }

    suspend fun setRequireJournalOnBreak(required: Boolean) {
        context.dataStore.edit { it[Keys.REQUIRE_JOURNAL_ON_BREAK] = required }
    }

    suspend fun setJournalDestination(destination: JournalDestination) {
        context.dataStore.edit { it[Keys.JOURNAL_DESTINATION] = destination.name }
    }

    suspend fun setNotionCredentials(token: String, parentId: String) {
        context.dataStore.edit {
            it[Keys.NOTION_TOKEN] = token.trim()
            it[Keys.NOTION_PARENT_ID] = parentId.trim()
        }
    }

    suspend fun setUserDisplayName(name: String) {
        context.dataStore.edit {
            it[Keys.USER_DISPLAY_NAME] = name.trim().ifBlank { "You" }
        }
    }

    suspend fun setStrictModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STRICT_MODE_ENABLED] = enabled }
    }

    suspend fun setDailyFocusGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DAILY_FOCUS_GOAL_MINS] = minutes.coerceAtLeast(15) }
    }

    suspend fun getOrCreateUserId(): String {
        val current = context.dataStore.data.first()[Keys.USER_ID]
        if (!current.isNullOrBlank()) return current
        val generated = "usr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        context.dataStore.edit { prefs ->
            if (prefs[Keys.USER_ID].isNullOrBlank()) {
                prefs[Keys.USER_ID] = generated
            }
        }
        return context.dataStore.data.first()[Keys.USER_ID] ?: generated
    }

    suspend fun setSupabaseConfig(url: String, anonKey: String, phoneNumber: String) {
        context.dataStore.edit {
            it[Keys.SUPABASE_URL] = url.trim().trimEnd('/')
            it[Keys.SUPABASE_ANON_KEY] = anonKey.trim()
            it[Keys.USER_PHONE_NUMBER] = phoneNumber.trim()
        }
    }
}
