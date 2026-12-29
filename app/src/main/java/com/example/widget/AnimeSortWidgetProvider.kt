package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.watch.AutoWatchNotifications
import java.io.File
import kotlin.math.max

/**
 * Home screen widget showing the user's real AnimeSort wallpaper artwork,
 * next unwatched episode (or pending Auto-Watch queue count), and quick-open shortcut.
 */
class AnimeSortWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        private const val PREFS_NAME = "animesort_widget_cache"
        private const val KEY_TITLE = "next_title"
        private const val KEY_SUBTITLE = "next_subtitle"
        private const val KEY_BADGE = "badge_text"
        private const val KEY_ROUTE = "open_route"
        private const val KEY_WALLPAPER_PATH = "wallpaper_path"
        private const val KEY_ACCENT_COLOR = "accent_color"
        private const val DEFAULT_ACCENT = 0xFFFF6B8B.toInt()
        private const val MAX_WALLPAPER_PX = 520

        fun saveSnapshotAndRefresh(
            context: Context,
            title: String,
            subtitle: String,
            badge: String,
            openRoute: String,
            wallpaperPath: String?,
            accentColorArgb: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_TITLE, title)
                .putString(KEY_SUBTITLE, subtitle)
                .putString(KEY_BADGE, badge)
                .putString(KEY_ROUTE, openRoute)
                .putString(KEY_WALLPAPER_PATH, wallpaperPath.orEmpty())
                .putInt(KEY_ACCENT_COLOR, accentColorArgb)
                .apply()
            refreshAllWidgets(context)
        }

        fun refreshAllWidgets(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, AnimeSortWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    for (id in ids) {
                        updateSingleWidget(context, manager, id)
                    }
                }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val title = prefs.getString(KEY_TITLE, null)?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.widget_empty_title)
            val subtitle = prefs.getString(KEY_SUBTITLE, null)?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.widget_empty_subtitle)
            val badge = prefs.getString(KEY_BADGE, null)?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.widget_badge_default)
            val openRoute = prefs.getString(KEY_ROUTE, "library") ?: "library"
            val wallpaperPath = prefs.getString(KEY_WALLPAPER_PATH, null)
            val accentColor = prefs.getInt(KEY_ACCENT_COLOR, DEFAULT_ACCENT)

            val views = RemoteViews(context.packageName, R.layout.widget_animesort)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_subtitle, subtitle)
            views.setTextViewText(R.id.widget_badge, badge)
            views.setTextColor(R.id.widget_header_label, accentColor)
            views.setTextViewText(
                R.id.widget_header_label,
                if (openRoute == "sort" || openRoute == "auto") "ANIMESORT • QUICK SORT" else "ANIMESORT • NEXT UP"
            )

            val wallpaperBitmap = loadRoundedWallpaperBitmap(wallpaperPath)
            if (wallpaperBitmap != null) {
                views.setImageViewBitmap(R.id.widget_wallpaper_image, wallpaperBitmap)
                views.setViewVisibility(R.id.widget_wallpaper_image, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_wallpaper_image, View.GONE)
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AutoWatchNotifications.EXTRA_OPEN_ROUTE, openRoute)
            }
            val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                pendingFlags
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun loadRoundedWallpaperBitmap(path: String?): Bitmap? {
            if (path.isNullOrBlank()) return null
            val file = File(path)
            if (!file.exists()) return null
            return runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sample = 1
                val longest = max(bounds.outWidth, bounds.outHeight)
                if (longest > 0) {
                    while (longest / sample > MAX_WALLPAPER_PX) sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@runCatching null
                val targetW = 480
                val targetH = 220
                val scaled = centerCropBitmap(raw, targetW, targetH)
                if (scaled !== raw) raw.recycle()
                val rounded = roundCorners(scaled, 36f)
                if (rounded !== scaled) scaled.recycle()
                rounded
            }.getOrNull()
        }

        private fun centerCropBitmap(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
            val scale = max(targetW.toFloat() / src.width, targetH.toFloat() / src.height)
            val scaledW = (src.width * scale).toInt().coerceAtLeast(targetW)
            val scaledH = (src.height * scale).toInt().coerceAtLeast(targetH)
            val resized = Bitmap.createScaledBitmap(src, scaledW, scaledH, true)
            val x = ((scaledW - targetW) / 2).coerceAtLeast(0)
            val y = ((scaledH - targetH) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(resized, x, y, targetW, targetH)
            if (cropped !== resized) resized.recycle()
            return cropped
        }

        private fun roundCorners(src: Bitmap, radiusPx: Float): Bitmap {
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, src.width, src.height)
            val rectF = RectF(rect)
            canvas.drawRoundRect(rectF, radiusPx, radiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(src, rect, rect, paint)
            return out
        }
    }
}
