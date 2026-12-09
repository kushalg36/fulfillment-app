package com.fulfillment.app

import com.fulfillment.app.data.local.DailyStatsEntity
import com.fulfillment.app.domain.FocusStreakCalculator
import com.fulfillment.app.domain.PhoneHashUtils
import com.fulfillment.app.service.RemoteUserRecord
import com.fulfillment.app.service.SupabaseSyncClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusStreakAndHashTest {

    @Test
    fun `computes consecutive focus streak across days and estimates time saved`() {
        val stats = listOf(
            DailyStatsEntity(dateKey = "2026-12-09", focusMinutes = 35, blockedAttemptCount = 4),
            DailyStatsEntity(dateKey = "2026-12-08", focusMinutes = 25, blockedAttemptCount = 2),
            DailyStatsEntity(dateKey = "2026-12-07", focusMinutes = 40, blockedAttemptCount = 1),
            DailyStatsEntity(dateKey = "2026-12-05", focusMinutes = 60, blockedAttemptCount = 3)
        )
        assertEquals(3, FocusStreakCalculator.currentStreakDays(stats, todayKey = "2026-12-09", minFocusMinutes = 10))
        assertEquals(12, FocusStreakCalculator.estimatedMinutesSaved(stats.first()))
    }

    @Test
    fun `phone normalization and SHA-256 hash are consistent across formatting`() {
        val hashA = PhoneHashUtils.sha256NormalizedPhone("+91 98765-43210")
        val hashB = PhoneHashUtils.sha256NormalizedPhone("9876543210")
        assertEquals(64, hashA.length)
        assertEquals(hashA, hashB)
    }

    @Test
    fun `supabase user parser and contact matcher convert remote records accurately`() {
        val json = """
            [
              {
                "user_id": "usr_123",
                "display_name": "Aarav",
                "phone_hash": "${PhoneHashUtils.sha256NormalizedPhone("9876543210")}",
                "focus_minutes_today": 145,
                "screen_minutes_today": 70,
                "focus_streak_days": 5,
                "is_focusing_now": true,
                "current_status_label": "Focusing",
                "is_active_user": true,
                "last_active_date": "2026-12-09"
              }
            ]
        """.trimIndent()

        val parsed: List<RemoteUserRecord> = SupabaseSyncClient.parseUsersArray(json)
        assertEquals(1, parsed.size)
        val contactMap = mapOf(PhoneHashUtils.sha256NormalizedPhone("+919876543210") to "Aarav (Contact)")
        val entity = SupabaseSyncClient.toLeaderboardEntity(parsed.first(), currentUserId = "usr_me", contactNamesByHash = contactMap)

        assertTrue(entity.isInContacts)
        assertEquals("Aarav (Contact)", entity.displayName)
        assertEquals(145, entity.focusMinutesToday)
        assertEquals(70, entity.screenMinutesToday)
    }
}
