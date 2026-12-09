package com.fulfillment.app.domain

import com.fulfillment.app.data.local.LeaderboardEntryEntity

enum class LeaderboardMetric {
    MOST_FOCUS_TIME,
    LEAST_SCREEN_TIME
}

enum class LeaderboardAudience {
    ALL_ACTIVE_USERS,
    CONTACTS_ONLY
}

object LeaderboardSorter {

    fun filterAndRank(
        entries: List<LeaderboardEntryEntity>,
        audience: LeaderboardAudience,
        metric: LeaderboardMetric
    ): List<LeaderboardEntryEntity> {
        val filtered = when (audience) {
            LeaderboardAudience.ALL_ACTIVE_USERS -> entries.filter { it.isActiveUser }
            LeaderboardAudience.CONTACTS_ONLY -> entries.filter { it.isInContacts || it.isCurrentUser }
        }

        return when (metric) {
            LeaderboardMetric.MOST_FOCUS_TIME -> filtered.sortedWith(
                compareByDescending<LeaderboardEntryEntity> { it.focusMinutesToday }
                    .thenBy { it.screenMinutesToday }
                    .thenByDescending { it.focusStreakDays }
            )
            LeaderboardMetric.LEAST_SCREEN_TIME -> filtered.sortedWith(
                compareBy<LeaderboardEntryEntity> { it.screenMinutesToday }
                    .thenByDescending { it.focusMinutesToday }
                    .thenByDescending { it.focusStreakDays }
            )
        }
    }

    fun normalizePhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }
}
