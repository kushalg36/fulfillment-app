package com.fulfillment.app.domain

import com.fulfillment.app.data.local.DailyStatsEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Pure-Kotlin calculator for Regain-style Focus Streaks and Estimated Time Saved.
 */
object FocusStreakCalculator {

    private val FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private const val MINUTES_SAVED_PER_BLOCKED_ATTEMPT = 3

    /**
     * Counts consecutive days (ending today or yesterday if today hasn't met the threshold yet)
     * where the user recorded at least [minFocusMinutes] of focus.
     */
    fun currentStreakDays(
        stats: List<DailyStatsEntity>,
        todayKey: String = DateTimeUtils.todayKey(),
        minFocusMinutes: Int = 10
    ): Int {
        if (stats.isEmpty()) return 0
        val byDate = stats.associateBy { it.dateKey }
        val today = runCatching { LocalDate.parse(todayKey, FORMATTER) }.getOrNull() ?: return 0

        val todayQualified = (byDate[todayKey]?.focusMinutes ?: 0) >= minFocusMinutes
        var cursor = if (todayQualified) today else today.minusDays(1)
        var streak = 0

        while (true) {
            val key = cursor.format(FORMATTER)
            val dayStats = byDate[key]
            if (dayStats != null && dayStats.focusMinutes >= minFocusMinutes) {
                streak++
                cursor = cursor.minusDays(1)
            } else {
                break
            }
        }
        return streak
    }

    fun estimatedMinutesSaved(stats: DailyStatsEntity): Int =
        stats.blockedAttemptCount * MINUTES_SAVED_PER_BLOCKED_ATTEMPT
}
