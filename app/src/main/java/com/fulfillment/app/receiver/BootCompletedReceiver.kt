package com.fulfillment.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.fulfillment.app.FulfillmentApp
import com.fulfillment.app.service.CalendarSyncManager
import com.fulfillment.app.service.CalendarSyncWorker
import com.fulfillment.app.service.FocusMonitorService
import com.fulfillment.app.service.FocusScheduleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FocusMonitorService::class.java)
            )
        }

        CalendarSyncWorker.schedulePeriodicSync(context)

        val pendingResult = goAsync()
        val repo = (context.applicationContext as FulfillmentApp).repository
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FocusScheduleManager.rescheduleAll(context, repo)
                CalendarSyncManager.syncUpcomingEventsAndSchedulePrompts(context, repo)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
