package com.fulfillment.app.receiver

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fulfillment.app.FulfillmentApp
import com.fulfillment.app.data.local.CalendarPromptStatus
import com.fulfillment.app.data.preferences.FocusSource
import com.fulfillment.app.service.CalendarEventInfo
import com.fulfillment.app.service.CalendarSyncManager
import com.fulfillment.app.service.FocusScheduleManager
import com.fulfillment.app.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CalendarReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val eventKey = intent.getStringExtra(EXTRA_EVENT_KEY) ?: return
        val eventId = intent.getLongExtra(EXTRA_EVENT_ID, -1L)
        val title = intent.getStringExtra(EXTRA_EVENT_TITLE) ?: "Calendar Event"
        val startMs = intent.getLongExtra(EXTRA_START_MS, 0L)
        val endMs = intent.getLongExtra(EXTRA_END_MS, 0L)
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 0)

        val pendingResult = goAsync()
        val repo = (context.applicationContext as FulfillmentApp).repository

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_CALENDAR_REMINDER -> {
                        val stored = repo.getCalendarPrompt(eventKey)
                        if (stored?.status != CalendarPromptStatus.ACCEPTED &&
                            stored?.status != CalendarPromptStatus.DISMISSED
                        ) {
                            repo.updateCalendarPromptStatus(eventKey, CalendarPromptStatus.NOTIFIED)
                            NotificationHelper.showCalendarFocusPromptNotification(
                                context = context,
                                eventKey = eventKey,
                                eventId = eventId,
                                title = title,
                                startTimeMs = startMs,
                                endTimeMs = endMs
                            )
                        }
                    }

                    ACTION_ACCEPT_CALENDAR_FOCUS -> {
                        if (notifId != 0) NotificationHelper.cancelNotification(context, notifId)
                        repo.updateCalendarPromptStatus(eventKey, CalendarPromptStatus.ACCEPTED)
                        val targetEndMs = if (endMs > System.currentTimeMillis()) endMs else System.currentTimeMillis() + 30 * 60_000L
                        repo.startFocusUntil(
                            endTimeMs = targetEndMs,
                            label = title,
                            source = FocusSource.CALENDAR
                        )
                        FocusScheduleManager.scheduleSessionEnd(context, targetEndMs)
                    }

                    ACTION_SNOOZE_CALENDAR_FOCUS -> {
                        if (notifId != 0) NotificationHelper.cancelNotification(context, notifId)
                        repo.updateCalendarPromptStatus(eventKey, CalendarPromptStatus.SNOOZED)
                        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                        val snoozeAt = System.currentTimeMillis() + 5 * 60_000L
                        if (snoozeAt < endMs) {
                            CalendarSyncManager.scheduleReminderAlarm(
                                alarmManager = alarmManager,
                                context = context,
                                event = CalendarEventInfo(
                                    eventKey = eventKey,
                                    eventId = eventId,
                                    title = title,
                                    calendarName = "Calendar",
                                    startTimeMs = startMs,
                                    endTimeMs = endMs
                                ),
                                triggerAtMs = snoozeAt
                            )
                        }
                    }

                    ACTION_DISMISS_CALENDAR_FOCUS -> {
                        if (notifId != 0) NotificationHelper.cancelNotification(context, notifId)
                        repo.updateCalendarPromptStatus(eventKey, CalendarPromptStatus.DISMISSED)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CALENDAR_REMINDER = "com.fulfillment.app.ACTION_CALENDAR_REMINDER"
        const val ACTION_ACCEPT_CALENDAR_FOCUS = "com.fulfillment.app.ACTION_ACCEPT_CALENDAR_FOCUS"
        const val ACTION_SNOOZE_CALENDAR_FOCUS = "com.fulfillment.app.ACTION_SNOOZE_CALENDAR_FOCUS"
        const val ACTION_DISMISS_CALENDAR_FOCUS = "com.fulfillment.app.ACTION_DISMISS_CALENDAR_FOCUS"

        const val EXTRA_EVENT_KEY = "extra_event_key"
        const val EXTRA_EVENT_ID = "extra_event_id"
        const val EXTRA_EVENT_TITLE = "extra_event_title"
        const val EXTRA_START_MS = "extra_start_ms"
        const val EXTRA_END_MS = "extra_end_ms"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}
