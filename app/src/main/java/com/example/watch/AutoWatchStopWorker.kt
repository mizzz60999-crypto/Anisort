package com.example.watch

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.AppContainer

class AutoWatchStopWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = AppContainer(applicationContext)
        val prefs = container.repository.preferences
        prefs.setAutoWatchEnabled(false)
        prefs.setAutoWatchStopAtMs(0L)
        prefs.setLastAutoWatchStatus(
            timestampMs = System.currentTimeMillis(),
            summary = "Auto-Watch stopped by timer"
        )
        AutoWatchScheduler.stopWatcherService(applicationContext)
        AutoWatchScheduler.syncPeriodicScan(applicationContext, enabled = false, intervalMinutes = 60)
        AutoWatchNotifications.showTimerStoppedNotification(applicationContext)
        return Result.success()
    }
}
