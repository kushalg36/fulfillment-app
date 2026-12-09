package com.fulfillment.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.fulfillment.app.data.FulfillmentRepository
import com.fulfillment.app.domain.ScheduleEvaluator
import com.fulfillment.app.receiver.FocusScheduleReceiver
import kotlinx.coroutines.flow.first

object FocusScheduleManager {

    private const val REQ_CODE_BOUNDARY = 4001
    private const val REQ_CODE_SESSION_END = 4002

    suspend fun rescheduleAll(context: Context, repository: FulfillmentRepository) {
        val schedules = repository.schedulesFlow.first()
        val nextBoundaryMs = ScheduleEvaluator.nextBoundaryEpochMs(
            schedules = schedules,
            nowEpochMs = System.currentTimeMillis()
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(context, FocusScheduleReceiver::class.java).apply {
            action = FocusScheduleReceiver.ACTION_SCHEDULE_BOUNDARY
        }
        val pending = PendingIntent.getBroadcast(
            context,
            REQ_CODE_BOUNDARY,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        if (nextBoundaryMs == null) {
            alarmManager.cancel(pending)
            return
        }

        scheduleAlarm(alarmManager, nextBoundaryMs, pending, context)
    }

    fun scheduleSessionEnd(context: Context, endTimeMs: Long) {
        if (endTimeMs <= System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FocusScheduleReceiver::class.java).apply {
            action = FocusScheduleReceiver.ACTION_FOCUS_SESSION_END
        }
        val pending = PendingIntent.getBroadcast(
            context,
            REQ_CODE_SESSION_END,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        scheduleAlarm(alarmManager, endTimeMs, pending, context)
    }

    fun cancelSessionEnd(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FocusScheduleReceiver::class.java).apply {
            action = FocusScheduleReceiver.ACTION_FOCUS_SESSION_END
        }
        val pending = PendingIntent.getBroadcast(
            context,
            REQ_CODE_SESSION_END,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        )
        if (pending != null) alarmManager.cancel(pending)
    }

    private fun scheduleAlarm(
        alarmManager: AlarmManager,
        triggerAtMs: Long,
        pendingIntent: PendingIntent,
        context: Context
    ) {
        if (PermissionHelper.canScheduleExactAlarms(context)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        }
    }
}
