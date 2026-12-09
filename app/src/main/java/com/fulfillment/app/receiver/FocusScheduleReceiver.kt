package com.fulfillment.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fulfillment.app.FulfillmentApp
import com.fulfillment.app.service.FocusScheduleManager
import com.fulfillment.app.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FocusScheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        val repo = (context.applicationContext as FulfillmentApp).repository

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_SCHEDULE_BOUNDARY -> {
                        val (focusState, _, _) = repo.getCurrentFocusSnapshot()
                        if (focusState.isFocusActive && focusState.activeSchedule != null) {
                            NotificationHelper.showScheduleNotification(
                                context,
                                title = "Focus Schedule Active",
                                message = "${focusState.label}: Short-form content is now restricted."
                            )
                        } else {
                            NotificationHelper.showScheduleNotification(
                                context,
                                title = "Focus Schedule Ended",
                                message = "Your scheduled focus window has finished."
                            )
                        }
                        FocusScheduleManager.rescheduleAll(context, repo)
                    }

                    ACTION_FOCUS_SESSION_END -> {
                        val (_, settings, _) = repo.getCurrentFocusSnapshot()
                        if (settings.manualFocusActive &&
                            settings.manualFocusEndTimeMs > 0L &&
                            System.currentTimeMillis() >= settings.manualFocusEndTimeMs
                        ) {
                            repo.stopFocus()
                            NotificationHelper.showScheduleNotification(
                                context,
                                title = "Focus Session Complete",
                                message = "Completed focus for ${settings.activeFocusLabel.ifBlank { "your session" }}."
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SCHEDULE_BOUNDARY = "com.fulfillment.app.ACTION_SCHEDULE_BOUNDARY"
        const val ACTION_FOCUS_SESSION_END = "com.fulfillment.app.ACTION_FOCUS_SESSION_END"
    }
}
