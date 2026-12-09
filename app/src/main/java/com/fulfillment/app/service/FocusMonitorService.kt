package com.fulfillment.app.service

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.fulfillment.app.FulfillmentApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service responsible for:
 * 1) Counting phone unlocks reliably via ACTION_USER_PRESENT (which requires dynamic registration).
 * 2) Updating Focus minutes while Focus Mode is active.
 * 3) Auto-expiring timed Focus sessions when their end timestamp passes.
 */
class FocusMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var notificationJob: Job? = null
    private var tickerJob: Job? = null

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                val repo = (application as FulfillmentApp).repository
                serviceScope.launch {
                    repo.recordDeviceUnlock()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val repo = (application as FulfillmentApp).repository

        val initialNotif = NotificationHelper.buildMonitorNotification(
            context = this,
            isFocusActive = false,
            focusLabel = "",
            unlocksToday = 0,
            swipesToday = 0
        )
        startForeground(NotificationHelper.MONITOR_NOTIFICATION_ID, initialNotif)

        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        ContextCompat.registerReceiver(
            this,
            unlockReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        observeStateForNotification(repo)
        startFocusTicker(repo)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { unregisterReceiver(unlockReceiver) }
        notificationJob?.cancel()
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeStateForNotification(repo: com.fulfillment.app.data.FulfillmentRepository) {
        notificationJob?.cancel()
        notificationJob = serviceScope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            combine(
                repo.activeFocusStateFlow,
                repo.observeTodayStats()
            ) { focusState, stats ->
                focusState to stats
            }.collect { (focusState, stats) ->
                if (PermissionHelper.hasNotificationPermission(this@FocusMonitorService)) {
                    val notif = NotificationHelper.buildMonitorNotification(
                        context = this@FocusMonitorService,
                        isFocusActive = focusState.isFocusActive,
                        focusLabel = focusState.label,
                        unlocksToday = stats.unlockCount,
                        swipesToday = stats.totalShortFormSwipes
                    )
                    nm.notify(NotificationHelper.MONITOR_NOTIFICATION_ID, notif)
                }
            }
        }
    }

    private fun startFocusTicker(repo: com.fulfillment.app.data.FulfillmentRepository) {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                delay(60_000L)
                val (focusState, settings, _) = repo.getCurrentFocusSnapshot()
                if (settings.manualFocusActive &&
                    settings.manualFocusEndTimeMs > 0L &&
                    System.currentTimeMillis() >= settings.manualFocusEndTimeMs
                ) {
                    repo.stopFocus()
                    NotificationHelper.showScheduleNotification(
                        this@FocusMonitorService,
                        title = "Focus Session Complete",
                        message = "Great job staying focused during ${settings.activeFocusLabel.ifBlank { "your session" }}."
                    )
                } else if (focusState.isFocusActive) {
                    repo.addFocusMinutes(1)
                }
            }
        }
    }
}
