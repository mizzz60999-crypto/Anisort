package com.example.watch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AutoWatchActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AutoWatchNotifications.ACTION_CONFIRM_SORT -> {
                AutoWatchNotifications.cancelWatchNotification(context)
                AutoWatchScheduler.triggerSortPending(context)
            }
            AutoWatchNotifications.ACTION_DISMISS -> {
                AutoWatchNotifications.cancelWatchNotification(context)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        AppContainer(context.applicationContext).repository.dismissAllPendingWatchItems()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            AutoWatchNotifications.ACTION_STOP_WATCH -> {
                AutoWatchScheduler.stopWatcherService(context)
                AutoWatchScheduler.cancelAutoStop(context)
                AutoWatchScheduler.syncPeriodicScan(context, enabled = false, intervalMinutes = 60)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val prefs = AppContainer(context.applicationContext).repository.preferences
                        prefs.setAutoWatchEnabled(false)
                        prefs.setAutoWatchStopAtMs(0L)
                        prefs.setLastAutoWatchStatus(
                            System.currentTimeMillis(),
                            "Auto-Watch stopped from notification"
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            AutoWatchNotifications.ACTION_UNDO_BATCH -> {
                val batchId = intent.getStringExtra(AutoWatchNotifications.EXTRA_BATCH_ID).orEmpty()
                if (batchId.isBlank()) return
                androidx.core.app.NotificationManagerCompat.from(context)
                    .cancel(AutoWatchNotifications.NOTIFICATION_ID_RESULT)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val repo = AppContainer(context.applicationContext).repository
                        val (restored, failed) = repo.undoBatchById(batchId)
                        val msg = if (failed == 0) {
                            "Undid auto-sort ($restored restored)"
                        } else {
                            "Restored $restored, $failed failed"
                        }
                        repo.preferences.setLastAutoWatchStatus(System.currentTimeMillis(), msg)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
