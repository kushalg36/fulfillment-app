package com.fulfillment.app

import com.fulfillment.app.data.local.AppRuleEntity
import com.fulfillment.app.data.local.AppRuleMode
import com.fulfillment.app.data.local.FocusScheduleEntity
import com.fulfillment.app.data.preferences.FocusSettings
import com.fulfillment.app.data.preferences.FocusSource
import com.fulfillment.app.domain.FocusPolicyEngine
import com.fulfillment.app.domain.ShortFormContentDetector.ContentType
import com.fulfillment.app.domain.SwipeCounterTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusPolicyAndSwipeTest {

    @Test
    fun `blocks Reels and Shorts in Focus Mode while allowing IG app and YT app`() {
        val settings = FocusSettings(
            manualFocusActive = true,
            manualFocusEndTimeMs = 0L,
            activeFocusSource = FocusSource.MANUAL,
            activeFocusLabel = "Deep Work",
            allowIgPostsInFocus = true,
            allowLongYtInFocus = true
        )
        val state = FocusPolicyEngine.resolveFocusState(settings, emptyList())
        val igRule = AppRuleEntity("com.instagram.android", "Instagram", AppRuleMode.BLOCK_SHORT_FORM_ONLY, true, 0, true)
        val ytRule = AppRuleEntity("com.google.android.youtube", "YouTube", AppRuleMode.BLOCK_SHORT_FORM_ONLY, true, 0, true)

        assertFalse(FocusPolicyEngine.shouldBlockEntireApp("com.instagram.android", state, settings, igRule))
        assertFalse(FocusPolicyEngine.shouldBlockEntireApp("com.google.android.youtube", state, settings, ytRule))

        assertTrue(FocusPolicyEngine.shouldBlockShortForm(ContentType.IG_REELS, state, settings, igRule))
        assertTrue(FocusPolicyEngine.shouldBlockShortForm(ContentType.YT_SHORTS, state, settings, ytRule))
    }

    @Test
    fun `blocks entire IG or YT if user disables productive allowances`() {
        val settings = FocusSettings(
            manualFocusActive = true,
            activeFocusSource = FocusSource.MANUAL,
            allowIgPostsInFocus = false,
            allowLongYtInFocus = false
        )
        val state = FocusPolicyEngine.resolveFocusState(settings, emptyList())
        val igRule = AppRuleEntity("com.instagram.android", "Instagram", AppRuleMode.BLOCK_SHORT_FORM_ONLY, true, 0, true)
        val ytRule = AppRuleEntity("com.google.android.youtube", "YouTube", AppRuleMode.BLOCK_SHORT_FORM_ONLY, true, 0, true)

        assertTrue(FocusPolicyEngine.shouldBlockEntireApp("com.instagram.android", state, settings, igRule))
        assertTrue(FocusPolicyEngine.shouldBlockEntireApp("com.google.android.youtube", state, settings, ytRule))
    }

    @Test
    fun `swipe counter debounces rapid scroll events into one swipe`() {
        val tracker = SwipeCounterTracker(debounceWindowMs = 600L)
        // Initial enter
        assertFalse(tracker.onScrollEvent("com.instagram.android", ContentType.IG_REELS, 0, 0, 1, 1000L))
        // First swipe up (fromIndex advances)
        assertTrue(tracker.onScrollEvent("com.instagram.android", ContentType.IG_REELS, 1000, 1, 2, 2000L))
        // Rapid duplicate event within 600ms
        assertFalse(tracker.onScrollEvent("com.instagram.android", ContentType.IG_REELS, 1500, 2, 3, 2200L))
        // Next swipe after debounce window
        assertTrue(tracker.onScrollEvent("com.instagram.android", ContentType.IG_REELS, 2500, 3, 4, 3000L))
        assertEquals(true, true)
    }

    @Test
    fun `swipe counter catches 0 to 1 ViewPager2 page progression`() {
        val tracker = SwipeCounterTracker(debounceWindowMs = 600L)
        assertFalse(tracker.onScrollEvent("com.google.android.youtube", ContentType.YT_SHORTS, 0, 0, 0, 1000L))
        assertTrue(tracker.onScrollEvent("com.google.android.youtube", ContentType.YT_SHORTS, 0, 0, 1, 2000L))
    }

    @Test
    fun `strict mode locks early bypass and active schedule edits`() {
        val schedule = FocusScheduleEntity(
            id = 42L,
            name = "Exam Prep",
            startMinuteOfDay = 0,
            endMinuteOfDay = 23 * 60 + 59,
            daysOfWeekMask = 0b1111111,
            isEnabled = true
        )
        val settings = FocusSettings(strictModeEnabled = true)
        val state = FocusPolicyEngine.resolveFocusState(settings, listOf(schedule))

        assertFalse(FocusPolicyEngine.canBypassOrStopFocus(state, settings))
        assertFalse(FocusPolicyEngine.canModifySchedule(schedule, state, settings))

        val relaxedSettings = settings.copy(strictModeEnabled = false)
        assertTrue(FocusPolicyEngine.canBypassOrStopFocus(state, relaxedSettings))
        assertTrue(FocusPolicyEngine.canModifySchedule(schedule, state, relaxedSettings))
    }
}
