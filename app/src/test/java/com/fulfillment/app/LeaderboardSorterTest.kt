package com.fulfillment.app

import com.fulfillment.app.data.local.LeaderboardEntryEntity
import com.fulfillment.app.domain.LeaderboardAudience
import com.fulfillment.app.domain.LeaderboardMetric
import com.fulfillment.app.domain.LeaderboardSorter
import org.junit.Assert.assertEquals
import org.junit.Test

class LeaderboardSorterTest {

    private val sampleEntries = listOf(
        LeaderboardEntryEntity("self", "You", isCurrentUser = true, isActiveUser = true, isInContacts = true, focusMinutesToday = 120, screenMinutesToday = 90),
        LeaderboardEntryEntity("u1", "Global Top", isActiveUser = true, isInContacts = false, focusMinutesToday = 240, screenMinutesToday = 150),
        LeaderboardEntryEntity("u2", "Friend A", isActiveUser = true, isInContacts = true, focusMinutesToday = 180, screenMinutesToday = 60),
        LeaderboardEntryEntity("u3", "Inactive", isActiveUser = false, isInContacts = false, focusMinutesToday = 300, screenMinutesToday = 20)
    )

    @Test
    fun `all active users sorted by most focus time excludes inactive users`() {
        val ranked = LeaderboardSorter.filterAndRank(
            sampleEntries,
            LeaderboardAudience.ALL_ACTIVE_USERS,
            LeaderboardMetric.MOST_FOCUS_TIME
        )
        assertEquals(listOf("u1", "u2", "self"), ranked.map { it.userId })
    }

    @Test
    fun `contacts only filter excludes non-contact global users`() {
        val ranked = LeaderboardSorter.filterAndRank(
            sampleEntries,
            LeaderboardAudience.CONTACTS_ONLY,
            LeaderboardMetric.MOST_FOCUS_TIME
        )
        assertEquals(listOf("u2", "self"), ranked.map { it.userId })
    }

    @Test
    fun `least screen time ranks lowest screen minutes first`() {
        val ranked = LeaderboardSorter.filterAndRank(
            sampleEntries,
            LeaderboardAudience.ALL_ACTIVE_USERS,
            LeaderboardMetric.LEAST_SCREEN_TIME
        )
        assertEquals(listOf("u2", "self", "u1"), ranked.map { it.userId })
    }

    @Test
    fun `phone normalization keeps last 10 digits`() {
        assertEquals("9876543210", LeaderboardSorter.normalizePhone("+91 98765-43210"))
    }
}
