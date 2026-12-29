package com.example.watch

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ROUTE_AUTO
import com.example.data.PendingWatchEntity

object AutoWatchNotifications {
    const val CHANNEL_CONFIRM_ID = "animesort_auto_confirm"
    const val CHANNEL_LIST_ID = "animesort_auto_list"
    const val CHANNEL_WATCHER_ID = "animesort_watcher_status"

    const val NOTIFICATION_ID_SERVICE = 4100
    const val NOTIFICATION_ID_WATCH = 4101
    const val NOTIFICATION_ID_RESULT = 4102

    const val ACTION_CONFIRM_SORT = "com.example.watch.ACTION_CONFIRM_SORT"
    const val ACTION_DISMISS = "com.example.watch.ACTION_DISMISS"
    const val ACTION_STOP_WATCH = "com.example.watch.ACTION_STOP_WATCH"
    const val ACTION_UNDO_BATCH = "com.example.watch.ACTION_UNDO_BATCH"
    const val EXTRA_OPEN_ROUTE = "extra_open_route"
    const val EXTRA_BATCH_ID = "extra_batch_id"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val confirmChannel = NotificationChannel(
            CHANNEL_CONFIRM_ID,
            context.getString(R.string.notif_channel_confirm),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_confirm_desc)
        }

        val listChannel = NotificationChannel(
            CHANNEL_LIST_ID,
            context.getString(R.string.notif_channel_list),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_list_desc)
        }

        val watcherChannel = NotificationChannel(
            CHANNEL_WATCHER_ID,
            context.getString(R.string.notif_channel_watcher),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_watcher_desc)
            setShowBadge(false)
        }

        manager.createNotificationChannel(confirmChannel)
        manager.createNotificationChannel(listChannel)
        manager.createNotificationChannel(watcherChannel)
    }

    private fun openAutoTabIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ROUTE, ROUTE_AUTO)
        }
        return PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionReceiverIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, AutoWatchActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showConfirmSortNotification(context: Context, items: List<PendingWatchEntity>) {
        if (items.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannels(context)

        val title = if (items.size == 1) {
            "1 new anime ready to sort"
        } else {
            "${items.size} new anime ready to sort"
        }
        val previewNames = items.take(3).joinToString(", ") {
            val badge = it.episodeBadge.takeIf { b -> b.isNotBlank() }?.let { b -> " $b" } ?: ""
            "${it.seriesTitle}$badge"
        } + if (items.size > 3) " +${items.size - 3} more" else ""

        val notification = NotificationCompat.Builder(context, CHANNEL_CONFIRM_ID)
            .setSmallIcon(R.drawable.ic_stat_animesort)
            .setContentTitle(title)
            .setContentText("Tap Sort Now to organize: $previewNames")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Incoming downloads detected:\n$previewNames\n\nConfirm to move/copy them to your Anime library automatically.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAutoTabIntent(context))
            .addAction(
                R.drawable.ic_stat_animesort,
                context.getString(R.string.notif_action_sort_now),
                actionReceiverIntent(context, ACTION_CONFIRM_SORT, 2001)
            )
            .addAction(
                0,
                context.getString(R.string.notif_action_review),
                openAutoTabIntent(context)
            )
            .addAction(
                0,
                context.getString(R.string.notif_action_dismiss),
                actionReceiverIntent(context, ACTION_DISMISS, 2002)
            )
            .build()

        safeNotify(context, NOTIFICATION_ID_WATCH, notification)
    }

    fun showListOnlyNotification(context: Context, items: List<PendingWatchEntity>) {
        if (items.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannels(context)

        val title = if (items.size == 1) {
            "1 new anime detected"
        } else {
            "${items.size} new anime detected"
        }
        val previewNames = items.take(3).joinToString(", ") { it.seriesTitle } +
            if (items.size > 3) " +${items.size - 3} more" else ""

        val notification = NotificationCompat.Builder(context, CHANNEL_LIST_ID)
            .setSmallIcon(R.drawable.ic_stat_animesort)
            .setContentTitle(title)
            .setContentText("Open AnimeSort to review: $previewNames")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Listed for your review in the Auto tab:\n$previewNames")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAutoTabIntent(context))
            .build()

        safeNotify(context, NOTIFICATION_ID_WATCH, notification)
    }

    fun showSortCompleteNotification(
        context: Context,
        succeeded: Int,
        skipped: Int,
        failed: Int,
        failureReason: String? = null,
        undoBatchId: String = ""
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val title = if (failed == 0) {
            "Auto-sorted $succeeded anime file${if (succeeded == 1) "" else "s"}"
        } else {
            "Sorted $succeeded, $failed failed"
        }
        val parts = buildList {
            if (succeeded > 0) add("$succeeded organized")
            if (skipped > 0) add("$skipped skipped")
            if (failed > 0) add("$failed failed")
        }.joinToString(" • ").ifBlank { "No files were moved" }
        val bigText = if (failed > 0 && !failureReason.isNullOrBlank()) {
            "$parts\n$failureReason"
        } else {
            parts
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_CONFIRM_ID)
            .setSmallIcon(R.drawable.ic_stat_animesort)
            .setContentTitle(title)
            .setContentText(parts)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAutoTabIntent(context))

        if (succeeded > 0 && undoBatchId.isNotBlank()) {
            val undoIntent = Intent(context, AutoWatchActionReceiver::class.java).apply {
                action = ACTION_UNDO_BATCH
                putExtra(EXTRA_BATCH_ID, undoBatchId)
            }
            val undoPending = PendingIntent.getBroadcast(
                context,
                2004,
                undoIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                context.getString(R.string.notif_action_undo),
                undoPending
            )
        }

        safeNotify(context, NOTIFICATION_ID_RESULT, builder.build())
    }

    fun buildForegroundWatcherNotification(
        context: Context,
        folderLabel: String,
        stopAtMs: Long
    ): android.app.Notification {
        ensureChannels(context)
        val remainingText = if (stopAtMs > 0L) {
            val diffMs = (stopAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
            val totalMin = (diffMs / 60_000L).toInt()
            val h = totalMin / 60
            val m = totalMin % 60
            when {
                diffMs <= 0L -> "Stopping shortly…"
                h > 0 && m > 0 -> "Auto-stops in ${h}h ${m}m"
                h > 0 -> "Auto-stops in ${h}h"
                m > 0 -> "Auto-stops in ${m}m"
                else -> "Auto-stops in <1m"
            }
        } else {
            "No auto-stop timer set"
        }
        val title = if (folderLabel.isNotBlank()) "Watching $folderLabel" else "Watching downloads"
        return NotificationCompat.Builder(context, CHANNEL_WATCHER_ID)
            .setSmallIcon(R.drawable.ic_stat_animesort)
            .setContentTitle(title)
            .setContentText(remainingText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAutoTabIntent(context))
            .addAction(
                0,
                context.getString(R.string.notif_action_stop),
                actionReceiverIntent(context, ACTION_STOP_WATCH, 2003)
            )
            .build()
    }

    fun showTimerStoppedNotification(context: Context) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_LIST_ID)
            .setSmallIcon(R.drawable.ic_stat_animesort)
            .setContentTitle("Auto-Watch stopped")
            .setContentText("Your background timer ended and monitoring was turned off.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAutoTabIntent(context))
            .build()
        safeNotify(context, NOTIFICATION_ID_RESULT, notification)
    }

    private fun safeNotify(context: Context, id: Int, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission may be revoked concurrently on Android 13+
        }
    }

    fun cancelWatchNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_WATCH)
    }
}
