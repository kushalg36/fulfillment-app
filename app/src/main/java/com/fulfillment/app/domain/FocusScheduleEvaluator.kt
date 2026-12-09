package com.fulfillment.app.domain

import com.fulfillment.app.data.local.FocusScheduleEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object DateTimeUtils {
    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val DISPLAY_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a")

    fun todayKey(zoneId: ZoneId = ZoneId.systemDefault()): String =
        LocalDate.now(zoneId).format(DATE_FORMATTER)

    fun dateKeyFor(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().format(DATE_FORMATTER)

    fun formatMinutesOfDay(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val hour24 = normalized / 60
        val minute = normalized % 60
        val period = if (hour24 < 12) "AM" else "PM"
        val hour12 = when (val h = hour24 % 12) {
            0 -> 12
            else -> h
        }
        return "%d:%02d %s".format(hour12, minute, period)
    }

    fun formatEpochTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime().format(TIME_FORMATTER)

    fun formatEpochDate(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().format(DISPLAY_DATE_FORMATTER)

    fun formatDurationMinutes(totalMinutes: Long): String {
        if (totalMinutes <= 0) return "0m"
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun formatDurationHoursDecimal(totalMillis: Long): String {
        val hours = totalMillis / 3_600_000.0
        return "%.1fh".format(hours)
    }

    fun dayBit(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1) // Mon=1 -> bit 0

    fun formatDaysMask(mask: Int): String {
        if (mask == 0b1111111) return "Every day"
        if (mask == 0b0011111) return "Weekdays"
        if (mask == 0b1100000) return "Weekends"
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val selected = labels.filterIndexed { index, _ -> (mask and (1 shl index)) != 0 }
        return if (selected.isEmpty()) "No days" else selected.joinToString(", ")
    }
}

object ScheduleEvaluator {

    /**
     * Checks whether [schedule] is active at [now] (supporting overnight windows such as 22:00 -> 07:00).
     */
    fun isScheduleActiveAt(schedule: FocusScheduleEntity, now: LocalDateTime): Boolean {
        if (!schedule.isEnabled) return false
        val currentMinute = now.hour * 60 + now.minute
        val start = schedule.startMinuteOfDay
        val end = schedule.endMinuteOfDay

        return if (start == end) {
            // 24-hour schedule on selected days
            isDaySelected(schedule.daysOfWeekMask, now.dayOfWeek)
        } else if (start < end) {
            isDaySelected(schedule.daysOfWeekMask, now.dayOfWeek) &&
                currentMinute in start until end
        } else {
            // Overnight schedule: e.g. 22:00 -> 07:00
            // Part A: today >= start (started today)
            // Part B: today < end (started yesterday)
            val startedToday = isDaySelected(schedule.daysOfWeekMask, now.dayOfWeek) && currentMinute >= start
            val yesterday = now.minusDays(1).dayOfWeek
            val startedYesterday = isDaySelected(schedule.daysOfWeekMask, yesterday) && currentMinute < end
            startedToday || startedYesterday
        }
    }

    fun findActiveSchedule(
        schedules: List<FocusScheduleEntity>,
        now: LocalDateTime = LocalDateTime.now()
    ): FocusScheduleEntity? = schedules.firstOrNull { isScheduleActiveAt(it, now) }

    /**
     * Computes the next boundary instant (start or end) across all enabled schedules after [nowEpochMs].
     */
    fun nextBoundaryEpochMs(
        schedules: List<FocusScheduleEntity>,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val enabled = schedules.filter { it.isEnabled }
        if (enabled.isEmpty()) return null

        val now = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDateTime()
        var earliest: Long? = null

        for (dayOffset in 0..7) {
            val date = now.toLocalDate().plusDays(dayOffset.toLong())
            for (schedule in enabled) {
                if (!isDaySelected(schedule.daysOfWeekMask, date.dayOfWeek)) continue

                val startCandidate = date.atTime(schedule.startMinuteOfDay / 60, schedule.startMinuteOfDay % 60)
                    .atZone(zoneId).toInstant().toEpochMilli()
                if (startCandidate > nowEpochMs) {
                    if (earliest == null || startCandidate < earliest) earliest = startCandidate
                }

                val endDate = if (schedule.endMinuteOfDay <= schedule.startMinuteOfDay) date.plusDays(1) else date
                val endCandidate = endDate.atTime(schedule.endMinuteOfDay / 60, schedule.endMinuteOfDay % 60)
                    .atZone(zoneId).toInstant().toEpochMilli()
                if (endCandidate > nowEpochMs) {
                    if (earliest == null || endCandidate < earliest) earliest = endCandidate
                }
            }
        }
        return earliest
    }

    private fun isDaySelected(mask: Int, dayOfWeek: DayOfWeek): Boolean {
        val bit = DateTimeUtils.dayBit(dayOfWeek)
        return (mask and bit) != 0
    }
}
