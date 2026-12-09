package com.fulfillment.app.domain

import com.fulfillment.app.data.local.AppRuleEntity
import com.fulfillment.app.data.local.AppRuleMode
import com.fulfillment.app.data.local.FocusScheduleEntity
import com.fulfillment.app.data.preferences.FocusSettings
import com.fulfillment.app.data.preferences.FocusSource
import java.time.LocalDateTime

data class ActiveFocusState(
    val isFocusActive: Boolean,
    val source: FocusSource,
    val label: String,
    val endsAtMs: Long,
    val activeSchedule: FocusScheduleEntity? = null
)

object FocusPolicyEngine {

    /**
     * Resolves whether Focus Mode is currently active from manual/calendar sessions OR active schedules.
     */
    fun resolveFocusState(
        settings: FocusSettings,
        schedules: List<FocusScheduleEntity>,
        nowEpochMs: Long = System.currentTimeMillis(),
        nowLocal: LocalDateTime = LocalDateTime.now()
    ): ActiveFocusState {
        // 1. Check active manual or calendar session (unless timed session has expired)
        if (settings.manualFocusActive) {
            val notExpired = settings.manualFocusEndTimeMs == 0L || nowEpochMs < settings.manualFocusEndTimeMs
            if (notExpired) {
                return ActiveFocusState(
                    isFocusActive = true,
                    source = if (settings.activeFocusSource == FocusSource.NONE) FocusSource.MANUAL else settings.activeFocusSource,
                    label = settings.activeFocusLabel.ifBlank { "Focus Session" },
                    endsAtMs = settings.manualFocusEndTimeMs
                )
            }
        }

        // 2. Check recurring Focus Schedules
        val activeSchedule = ScheduleEvaluator.findActiveSchedule(schedules, nowLocal)
        if (activeSchedule != null) {
            return ActiveFocusState(
                isFocusActive = true,
                source = FocusSource.SCHEDULE,
                label = activeSchedule.name,
                endsAtMs = 0L,
                activeSchedule = activeSchedule
            )
        }

        return ActiveFocusState(
            isFocusActive = false,
            source = FocusSource.NONE,
            label = "",
            endsAtMs = 0L
        )
    }

    /**
     * Determines whether an entire app launch should be blocked immediately.
     */
    fun shouldBlockEntireApp(
        packageName: String,
        focusState: ActiveFocusState,
        settings: FocusSettings,
        rule: AppRuleEntity?
    ): Boolean {
        if (nowIsBypassed(settings)) return false
        if (!focusState.isFocusActive) return false
        if (rule == null) return false

        // If schedule specifies strict blocking vs short-form only
        if (rule.ruleMode == AppRuleMode.BLOCK_ENTIRE_APP) return true

        // Respect explicit user toggles for IG & YT productivity allowance
        if (packageName == "com.instagram.android" && !settings.allowIgPostsInFocus) {
            return true
        }
        if (packageName == "com.google.android.youtube" && !settings.allowLongYtInFocus) {
            return true
        }

        val scheduleStrict = focusState.activeSchedule?.blockShortFormOnly == false
        return scheduleStrict && rule.ruleMode != AppRuleMode.ALLOW
    }

    /**
     * Determines whether detected short-form content (Reels, Shorts, etc.) should be blocked.
     */
    fun shouldBlockShortForm(
        contentType: ShortFormContentDetector.ContentType,
        focusState: ActiveFocusState,
        settings: FocusSettings,
        rule: AppRuleEntity?
    ): Boolean {
        if (contentType == ShortFormContentDetector.ContentType.NONE) return false
        if (nowIsBypassed(settings)) return false

        val restrictionsActive = focusState.isFocusActive || settings.alwaysBlockShortForm
        if (!restrictionsActive) return false

        // If user specifically created a rule allowing this app completely, respect it
        if (rule?.ruleMode == AppRuleMode.ALLOW) return false

        return true
    }

    /**
     * In Strict Mode, emergency 5-min bypasses and stopping an active session early are locked.
     */
    fun canBypassOrStopFocus(
        focusState: ActiveFocusState,
        settings: FocusSettings
    ): Boolean {
        if (!focusState.isFocusActive) return true
        return !settings.strictModeEnabled
    }

    /**
     * In Strict Mode, an active schedule cannot be disabled or deleted while its window is running.
     */
    fun canModifySchedule(
        schedule: FocusScheduleEntity,
        focusState: ActiveFocusState,
        settings: FocusSettings
    ): Boolean {
        if (!settings.strictModeEnabled) return true
        return focusState.activeSchedule?.id != schedule.id
    }

    private fun nowIsBypassed(settings: FocusSettings, nowMs: Long = System.currentTimeMillis()): Boolean {
        return settings.tempBypassUntilMs > nowMs
    }
}
