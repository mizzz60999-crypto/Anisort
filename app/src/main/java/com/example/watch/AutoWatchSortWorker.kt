package com.example.watch

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.example.data.AppContainer

class AutoWatchSortWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = AutoWatchNotifications.buildForegroundWatcherNotification(
            context = applicationContext,
            folderLabel = "incoming anime",
            stopAtMs = 0L
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                AutoWatchNotifications.NOTIFICATION_ID_SERVICE,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(AutoWatchNotifications.NOTIFICATION_ID_SERVICE, notification)
        }
    }

    override suspend fun doWork(): Result {
        val repository = AppContainer(applicationContext).repository
        val outcome = repository.sortPendingWatchItems()
        val summary = buildString {
            append("Auto-sorted ${outcome.succeeded} file${if (outcome.succeeded == 1) "" else "s"}")
            if (outcome.skipped > 0) append(", ${outcome.skipped} skipped")
            if (outcome.failed > 0) append(", ${outcome.failed} failed")
        }
        repository.preferences.setLastAutoWatchStatus(System.currentTimeMillis(), summary)
        AutoWatchNotifications.cancelWatchNotification(applicationContext)
        AutoWatchNotifications.showSortCompleteNotification(
            context = applicationContext,
            succeeded = outcome.succeeded,
            skipped = outcome.skipped,
            failed = outcome.failed,
            failureReason = outcome.lastFailureReason
        )
        return Result.success()
    }
}
