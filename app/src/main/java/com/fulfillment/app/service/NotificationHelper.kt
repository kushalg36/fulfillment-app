package com.fulfillment.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.fulfillment.app.MainActivity
import com.fulfillment.app.domain.DateTimeUtils
import com.fulfillment.app.receiver.CalendarReminderReceiver
import com.fulfillment.app.ui.prompt.CalendarFocusPromptActivity

object NotificationHelper {

    const val CHANNEL_FOCUS_MONITOR = "fulfillment_focus_monitor"
    const val CHANNEL_CALENDAR_PROMPT = "fulfillment_calendar_prompt"
    const val CHANNEL_SCHEDULE_ALERTS = "fulfillment_schedule_alerts"

    const val MONITOR_NOTIFICATION_ID = 1001
    private const val SCHEDULE_ALERT_NOTIFICATION_ID = 1002

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val monitorChannel = NotificationChannel(
            CHANNEL_FOCUS_MONITOR,
            "Focus & Unlock Monitor",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps unlock counting and active Focus Mode running reliably."
            setShowBadge(false)
        }

        val calendarChannel = NotificationChannel(
            CHANNEL_CALENDAR_PROMPT,
            "Calendar Focus Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Asks 15 minutes before calendar events if you want to focus."
        }

        val scheduleChannel = NotificationChannel(
            CHANNEL_SCHEDULE_ALERTS,
            "Focus Schedule Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifies when scheduled Focus Mode begins or ends."
        }

        nm.createNotificationChannels(listOf(monitorChannel, calendarChannel, scheduleChannel))
    }

    fun buildMonitorNotification(
        context: Context,
        isFocusActive: Boolean,
        focusLabel: String,
        unlocksToday: Int,
        swipesToday: Int
    ): android.app.Notification {
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = if (isFocusActive) {
            "Focus Active • ${focusLabel.ifBlank { "Brainrot Blocked" }}"
        } else {
            "Fulfillment Mindful Monitor"
        }
        val text = "$unlocksToday unlocks • $swipesToday short-form swipes today"

        return NotificationCompat.Builder(context, CHANNEL_FOCUS_MONITOR)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .build()
    }

    fun showCalendarFocusPromptNotification(
        context: Context,
        eventKey: String,
        eventId: Long,
        title: String,
        startTimeMs: Long,
        endTimeMs: Long
    ) {
        if (!PermissionHelper.hasNotificationPermission(context)) return

        val notifId = ("cal_$eventKey").hashCode()
        val timeWindow = "${DateTimeUtils.formatEpochTime(startTimeMs)} – ${DateTimeUtils.formatEpochTime(endTimeMs)}"
        val minutesUntilStart = ((startTimeMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0)
        val subtitle = if (minutesUntilStart > 0) {
            "Starts in $minutesUntilStart min ($timeWindow). Focus during this event?"
        } else {
            "Starting now ($timeWindow). Enable Focus Mode?"
        }

        val promptActivityIntent = Intent(context, CalendarFocusPromptActivity::class.java).apply {
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_KEY, eventKey)
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_ID, eventId)
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_TITLE, title)
            putExtra(CalendarReminderReceiver.EXTRA_START_MS, startTimeMs)
            putExtra(CalendarReminderReceiver.EXTRA_END_MS, endTimeMs)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            promptActivityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val acceptIntent = Intent(context, CalendarReminderReceiver::class.java).apply {
            action = CalendarReminderReceiver.ACTION_ACCEPT_CALENDAR_FOCUS
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_KEY, eventKey)
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_TITLE, title)
            putExtra(CalendarReminderReceiver.EXTRA_START_MS, startTimeMs)
            putExtra(CalendarReminderReceiver.EXTRA_END_MS, endTimeMs)
            putExtra(CalendarReminderReceiver.EXTRA_NOTIF_ID, notifId)
        }
        val acceptPending = PendingIntent.getBroadcast(
            context,
            notifId + 1,
            acceptIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val snoozeIntent = Intent(context, CalendarReminderReceiver::class.java).apply {
            action = CalendarReminderReceiver.ACTION_SNOOZE_CALENDAR_FOCUS
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_KEY, eventKey)
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_ID, eventId)
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_TITLE, title)
            putExtra(CalendarReminderReceiver.EXTRA_START_MS, startTimeMs)
            putExtra(CalendarReminderReceiver.EXTRA_END_MS, endTimeMs)
            putExtra(CalendarReminderReceiver.EXTRA_NOTIF_ID, notifId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notifId + 2,
            snoozeIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val dismissIntent = Intent(context, CalendarReminderReceiver::class.java).apply {
            action = CalendarReminderReceiver.ACTION_DISMISS_CALENDAR_FOCUS
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_KEY, eventKey)
            putExtra(CalendarReminderReceiver.EXTRA_NOTIF_ID, notifId)
        }
        val dismissPending = PendingIntent.getBroadcast(
            context,
            notifId + 3,
            dismissIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_CALENDAR_PROMPT)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle("Upcoming: $title")
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "Yes, Focus", acceptPending)
            .addAction(0, "Snooze 5m", snoozePending)
            .addAction(0, "Skip", dismissPending)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    fun showScheduleNotification(context: Context, title: String, message: String) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        val openAppIntent = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_SCHEDULE_ALERTS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        NotificationManagerCompat.from(context).notify(SCHEDULE_ALERT_NOTIFICATION_ID, notification)
    }

    fun cancelNotification(context: Context, notifId: Int) {
        NotificationManagerCompat.from(context).cancel(notifId)
    }
}
