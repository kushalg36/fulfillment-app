package com.fulfillment.app

import com.fulfillment.app.data.local.FocusScheduleEntity
import com.fulfillment.app.domain.ScheduleEvaluator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class ScheduleEvaluatorTest {

    @Test
    fun `same-day schedule activates within time window on selected weekday`() {
        val schedule = FocusScheduleEntity(
            id = 1,
            name = "Morning Deep Work",
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 12 * 60,
            daysOfWeekMask = 0b0011111, // Mon-Fri
            isEnabled = true
        )
        // Monday 10:30 AM (2026-12-07 is Monday)
        val mondayMorning = LocalDateTime.of(2026, 12, 7, 10, 30)
        assertTrue(ScheduleEvaluator.isScheduleActiveAt(schedule, mondayMorning))

        // Monday 1:00 PM
        val mondayAfternoon = LocalDateTime.of(2026, 12, 7, 13, 0)
        assertFalse(ScheduleEvaluator.isScheduleActiveAt(schedule, mondayAfternoon))

        // Saturday 10:30 AM
        val saturdayMorning = LocalDateTime.of(2026, 12, 12, 10, 30)
        assertFalse(ScheduleEvaluator.isScheduleActiveAt(schedule, saturdayMorning))
    }

    @Test
    fun `overnight schedule handles midnight rollover`() {
        val nightSchedule = FocusScheduleEntity(
            id = 2,
            name = "Wind Down",
            startMinuteOfDay = 22 * 60,
            endMinuteOfDay = 7 * 60,
            daysOfWeekMask = 0b1111111, // Daily
            isEnabled = true
        )
        assertTrue(ScheduleEvaluator.isScheduleActiveAt(nightSchedule, LocalDateTime.of(2026, 12, 7, 23, 15)))
        assertTrue(ScheduleEvaluator.isScheduleActiveAt(nightSchedule, LocalDateTime.of(2026, 12, 8, 6, 45)))
        assertFalse(ScheduleEvaluator.isScheduleActiveAt(nightSchedule, LocalDateTime.of(2026, 12, 8, 12, 0)))
    }

    @Test
    fun `nextBoundaryEpochMs returns upcoming schedule boundary`() {
        val schedule = FocusScheduleEntity(
            id = 3,
            name = "Daily Sprint",
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 11 * 60,
            daysOfWeekMask = 0b1111111,
            isEnabled = true
        )
        val nowMs = LocalDateTime.of(2026, 12, 7, 8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val next = ScheduleEvaluator.nextBoundaryEpochMs(listOf(schedule), nowMs, ZoneOffset.UTC)
        val expected = LocalDateTime.of(2026, 12, 7, 9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertNotNull(next)
        assertTrue(next == expected)
    }
}
