package com.example.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.data.AppIconStyle
import android.graphics.Color as AndroidColor

/**
 * Switches AnimeSort's launcher icon using manifest <activity-alias> entries
 * and maps a wallpaper's dominant color to the closest themed icon variant.
 */
object AppIconManager {

    /**
     * Maps any color to the closest pre-bundled icon style using HSV hue/saturation/value.
     */
    fun matchIconForColor(color: Color): AppIconStyle {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color.toArgb(), hsv)
        val hue = ((hsv[0] % 360f) + 360f) % 360f
        val sat = hsv[1]
        val value = hsv[2]

        if (value < 0.22f) return AppIconStyle.OBSIDIAN
        if (sat < 0.18f) return AppIconStyle.OBSIDIAN

        return when {
            hue < 18f || hue >= 344f -> AppIconStyle.CRIMSON
            hue < 56f -> AppIconStyle.GOLD
            hue < 166f -> AppIconStyle.EMERALD
            hue < 246f -> AppIconStyle.OCEAN
            hue < 294f -> AppIconStyle.VIOLET
            else -> AppIconStyle.SAKURA
        }
    }

    /**
     * Enables the requested launcher alias first, then disables all others so the app
     * never momentarily disappears from the home screen or launcher drawer.
     */
    fun applyIcon(context: Context, style: AppIconStyle): Boolean {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val target = ComponentName(pkg, style.aliasClassName)

            val alreadyActive = pm.getComponentEnabledSetting(target) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            val othersDisabled = AppIconStyle.entries
                .filter { it != style }
                .all { other ->
                    val comp = ComponentName(pkg, other.aliasClassName)
                    val state = pm.getComponentEnabledSetting(comp)
                    state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                        (other != AppIconStyle.DEFAULT && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
                }
            if (alreadyActive && othersDisabled) return@runCatching true

            pm.setComponentEnabledSetting(
                target,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )

            AppIconStyle.entries.forEach { entry ->
                if (entry != style) {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, entry.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            true
        }.getOrDefault(false)
    }

    fun getCurrentlyEnabledIcon(context: Context): AppIconStyle {
        val pm = context.packageManager
        val pkg = context.packageName
        for (style in AppIconStyle.entries) {
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, style.aliasClassName))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return style
        }
        return AppIconStyle.DEFAULT
    }
}
