package com.fulfillment.app

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import com.fulfillment.app.data.FulfillmentRepository
import com.fulfillment.app.service.CalendarSyncWorker
import com.fulfillment.app.service.FocusMonitorService
import com.fulfillment.app.service.FocusScheduleManager
import com.fulfillment.app.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FulfillmentApp : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var repository: FulfillmentRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = FulfillmentRepository(this)
        NotificationHelper.createNotificationChannels(this)
        CalendarSyncWorker.schedulePeriodicSync(this)

        applicationScope.launch {
            repository.ensureDatabaseSeeded()
            FocusScheduleManager.rescheduleAll(this@FulfillmentApp, repository)
        }

        // Start foreground unlock & focus monitor service if notifications are permitted or on older Android
        runCatching {
            val serviceIntent = Intent(this, FocusMonitorService::class.java)
            ContextCompat.startForegroundService(this, serviceIntent)
        }
    }
}
