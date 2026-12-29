package com.example.watch

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object AutoWatchScheduler {
    private const val UNIQUE_PERIODIC_SCAN = "animesort_auto_watch_periodic"
    private const val UNIQUE_IMMEDIATE_SCAN = "animesort_auto_watch_scan_now"
    private const val UNIQUE_CONFIRM_SORT = "animesort_auto_watch_confirm_sort"
    private const val UNIQUE_AUTO_STOP = "animesort_auto_watch_stop_timer"

    fun syncPeriodicScan(context: Context, enabled: Boolean, intervalMinutes: Int) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(UNIQUE_PERIODIC_SCAN)
            stopWatcherService(context)
            return
        }
        val clamped = intervalMinutes.coerceAtLeast(15).toLong()
        val request = PeriodicWorkRequestBuilder<AutoWatchScanWorker>(clamped, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(false)
                    .build()
            )
            .build()
        wm.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_SCAN,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun startWatcherService(context: Context): Boolean {
        val appContext = context.applicationContext
        val intent = Intent(appContext, AutoWatchForegroundService::class.java).apply {
            action = AutoWatchForegroundService.ACTION_START
        }
        return runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }.isSuccess
    }

    fun refreshWatcherNotification(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, AutoWatchForegroundService::class.java).apply {
            action = AutoWatchForegroundService.ACTION_REFRESH_NOTIFICATION
        }
        runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    fun stopWatcherService(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, AutoWatchForegroundService::class.java)
        runCatching { appContext.stopService(intent) }
    }

    fun scheduleAutoStop(context: Context, stopAtMs: Long) {
        val wm = WorkManager.getInstance(context.applicationContext)
        val delayMs = (stopAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
        if (stopAtMs <= 0L) {
            wm.cancelUniqueWork(UNIQUE_AUTO_STOP)
            return
        }
        val request = OneTimeWorkRequestBuilder<AutoWatchStopWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniqueWork(
            UNIQUE_AUTO_STOP,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelAutoStop(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_AUTO_STOP)
    }

    fun enqueueScanNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<AutoWatchScanWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_IMMEDIATE_SCAN,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun triggerSortPending(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, AutoWatchForegroundService::class.java).apply {
            action = AutoWatchForegroundService.ACTION_SORT_PENDING
        }
        val dispatchedToService = runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }.isSuccess
        if (!dispatchedToService) {
            enqueueSortConfirmed(appContext)
        }
    }

    fun enqueueSortConfirmed(context: Context) {
        val request = OneTimeWorkRequestBuilder<AutoWatchSortWorker>()
            .setExpedited(androidx.work.OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_CONFIRM_SORT,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
