package com.fulfillment.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.fulfillment.app.data.FulfillmentRepository
import com.fulfillment.app.data.local.CalendarPromptEntity
import com.fulfillment.app.data.local.CalendarPromptStatus
import com.fulfillment.app.receiver.CalendarReminderReceiver
import kotlinx.coroutines.flow.first

data class CalendarEventInfo(
    val eventKey: String,
    val eventId: Long,
    val title: String,
    val calendarName: String,
    val startTimeMs: Long,
    val endTimeMs: Long
)

object CalendarSyncManager {

    /**
     * Reads upcoming calendar events in the next 24 hours and schedules a prompt
     * [leadMinutes] (default 15 mins) before each event's start time.
     */
    suspend fun syncUpcomingEventsAndSchedulePrompts(
        context: Context,
        repository: FulfillmentRepository
    ): List<CalendarEventInfo> {
        if (!PermissionHelper.hasCalendarPermission(context)) return emptyList()

        val settings = repository.settingsFlow.first()
        val nowMs = System.currentTimeMillis()
        val windowEndMs = nowMs + 24 * 60 * 60 * 1000L
        val events = queryUpcomingEvents(context, nowMs, windowEndMs)

        repository.pruneExpiredCalendarPrompts()

        val leadMs = settings.calendarLeadMinutes * 60_000L
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        for (event in events) {
            val promptEntity = CalendarPromptEntity(
                eventKey = event.eventKey,
                eventId = event.eventId,
                title = event.title,
                calendarName = event.calendarName,
                startTimeMs = event.startTimeMs,
                endTimeMs = event.endTimeMs,
                status = CalendarPromptStatus.PENDING
            )
            repository.saveCalendarPromptIfMissing(promptEntity)

            val stored = repository.getCalendarPrompt(event.eventKey)
            if (stored != null &&
                (stored.title != event.title ||
                    stored.startTimeMs != event.startTimeMs ||
                    stored.endTimeMs != event.endTimeMs)
            ) {
                repository.updateCalendarPromptDetails(
                    eventKey = event.eventKey,
                    title = event.title,
                    calendarName = event.calendarName,
                    startTimeMs = event.startTimeMs,
                    endTimeMs = event.endTimeMs
                )
            }

            if (!settings.calendarAutoPromptEnabled) continue

            if (stored != null &&
                (stored.status == CalendarPromptStatus.ACCEPTED ||
                    stored.status == CalendarPromptStatus.DISMISSED ||
                    stored.status == CalendarPromptStatus.NOTIFIED)
            ) {
                continue
            }

            val triggerAtMs = event.startTimeMs - leadMs
            when {
                // Already inside the 15-min pre-event window and event hasn't ended
                triggerAtMs <= nowMs && nowMs < event.startTimeMs -> {
                    repository.updateCalendarPromptStatus(event.eventKey, CalendarPromptStatus.NOTIFIED)
                    NotificationHelper.showCalendarFocusPromptNotification(
                        context = context,
                        eventKey = event.eventKey,
                        eventId = event.eventId,
                        title = event.title,
                        startTimeMs = event.startTimeMs,
                        endTimeMs = event.endTimeMs
                    )
                }
                // Future trigger -> schedule AlarmManager exact alarm
                triggerAtMs > nowMs -> {
                    scheduleReminderAlarm(alarmManager, context, event, triggerAtMs)
                }
            }
        }

        return events
    }

    fun scheduleReminderAlarm(
        alarmManager: AlarmManager,
        context: Context,
        event: CalendarEventInfo,
        triggerAtMs: Long
    ) {
        val intent = Intent(context, CalendarReminderReceiver::class.java).apply {
            action = CalendarReminderReceiver.ACTION_CALENDAR_REMINDER
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_KEY, event.eventKey)
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_ID, event.eventId)
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_TITLE, event.title)
            putExtra(CalendarReminderReceiver.EXTRA_START_MS, event.startTimeMs)
            putExtra(CalendarReminderReceiver.EXTRA_END_MS, event.endTimeMs)
        }
        val reqCode = ("cal_alarm_${event.eventKey}").hashCode()
        val pending = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        if (PermissionHelper.canScheduleExactAlarms(context)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
        }
    }

    fun queryUpcomingEvents(
        context: Context,
        startMs: Long,
        endMs: Long
    ): List<CalendarEventInfo> {
        val results = mutableListOf<CalendarEventInfo>()
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMs)
        ContentUris.appendId(builder, endMs)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS
        )

        val selection = "${CalendarContract.Instances.ALL_DAY} = 0"
        val sortOrder = "${CalendarContract.Instances.BEGIN} ASC"

        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idxEventId = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val idxTitle = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val idxBegin = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val idxEnd = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val idxCalName = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
                val idxStatus = cursor.getColumnIndexOrThrow(CalendarContract.Instances.SELF_ATTENDEE_STATUS)

                while (cursor.moveToNext()) {
                    val attendeeStatus = cursor.getInt(idxStatus)
                    if (attendeeStatus == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) {
                        continue
                    }
                    val eventId = cursor.getLong(idxEventId)
                    val title = cursor.getString(idxTitle)?.takeIf { it.isNotBlank() } ?: "Scheduled Event"
                    val begin = cursor.getLong(idxBegin)
                    val end = cursor.getLong(idxEnd)
                    val calName = cursor.getString(idxCalName) ?: "Calendar"
                    if (end > startMs) {
                        results.add(
                            CalendarEventInfo(
                                eventKey = "${eventId}_${begin}",
                                eventId = eventId,
                                title = title,
                                calendarName = calName,
                                startTimeMs = begin,
                                endTimeMs = end
                            )
                        )
                    }
                }
            }
        }
        return results
    }
}
