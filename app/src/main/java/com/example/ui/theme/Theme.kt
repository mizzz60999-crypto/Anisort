package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AccentPreset
import com.example.data.LibraryDensity
import com.example.data.LibraryViewMode
import com.example.data.ThemeMode
import com.example.data.UiFontStyle
import android.graphics.Color as AndroidColor

data class CustomizationUiConfig(
    val cardOpacity: Float = 1f,
    val cardCornerRadiusDp: Dp = 16.dp,
    val libraryDensity: LibraryDensity = LibraryDensity.COZY,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val oledPureBlack: Boolean = false,
    val isDark: Boolean = true,
    val hasWallpaper: Boolean = false,
    val solidBackground: Color = ObsidianBg,
    val solidSurfaceLow: Color = ObsidianSurfaceLow,
    val solidSurface: Color = ObsidianSurfaceContainer,
    val solidSurfaceHigh: Color = ObsidianSurfaceHigh
)

val LocalCustomizationConfig = compositionLocalOf { CustomizationUiConfig() }

private val DarkColorScheme = darkColorScheme(
    primary = SakuraCoral,
    onPrimary = SakuraOnPrimary,
    primaryContainer = SakuraContainer,
    onPrimaryContainer = SakuraOnContainer,
    secondary = ElectricCyan,
    onSecondary = CyanOnSecondary,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanOnContainer,
    tertiary = MatchaMint,
    onTertiary = MatchaOnTertiary,
    tertiaryContainer = MatchaContainer,
    onTertiaryContainer = MatchaOnContainer,
    error = ErrorCoral,
    onError = Color(0xFF420606),
    errorContainer = ErrorCoralContainer,
    onErrorContainer = Color(0xFFFFD8D8),
    background = ObsidianBg,
    onBackground = ObsidianOnSurface,
    surface = ObsidianSurface,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianOnSurfaceVariant,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = DeepSakura,
    onPrimary = Color.White,
    primaryContainer = LightSakuraContainer,
    onPrimaryContainer = LightSakuraOnContainer,
    secondary = DeepTeal,
    onSecondary = Color.White,
    secondaryContainer = LightTealContainer,
    onSecondaryContainer = LightTealOnContainer,
    tertiary = ForestMatcha,
    onTertiary = Color.White,
    tertiaryContainer = LightMatchaContainer,
    onTertiaryContainer = LightMatchaOnContainer,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = DaylightBg,
    onBackground = DaylightOnSurface,
    surface = DaylightBg,
    onSurface = DaylightOnSurface,
    surfaceVariant = DaylightSurfaceHigh,
    onSurfaceVariant = DaylightOnSurfaceVariant,
    surfaceContainerLowest = DaylightSurfaceContainer,
    surfaceContainerLow = DaylightSurfaceLow,
    surfaceContainer = DaylightSurfaceContainer,
    surfaceContainerHigh = DaylightSurfaceHigh,
    surfaceContainerHighest = DaylightSurfaceHighest,
    outline = DaylightOutline,
    outlineVariant = DaylightOutlineVariant
)

fun buildShapes(cornerRadiusDp: Int): Shapes {
    val r = cornerRadiusDp.coerceIn(6, 26)
    return Shapes(
        extraSmall = RoundedCornerShape((r * 0.38f).dp),
        small = RoundedCornerShape((r * 0.65f).dp),
        medium = RoundedCornerShape(r.dp),
        large = RoundedCornerShape((r + 6).coerceAtMost(28).dp),
        extraLarge = RoundedCornerShape((r + 12).coerceAtMost(32).dp)
    )
}

val AnimeSortShapes = buildShapes(16)

private fun tintColorValue(base: Color, satScale: Float, value: Float): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(base.toArgb(), hsv)
    hsv[1] = (hsv[1] * satScale).coerceIn(0f, 1f)
    hsv[2] = value.coerceIn(0f, 1f)
    return Color(AndroidColor.HSVToColor(hsv))
}

private fun buildAccentPresetScheme(useDark: Boolean, preset: AccentPreset): ColorScheme {
    if (preset == AccentPreset.SAKURA) return if (useDark) DarkColorScheme else LightColorScheme
    val p = Color(preset.primaryHex)
    val s = Color(preset.secondaryHex)
    val t = Color(preset.tertiaryHex)
    return if (useDark) {
        DarkColorScheme.copy(
            primary = p,
            onPrimary = tintColorValue(p, 0.9f, 0.16f),
            primaryContainer = tintColorValue(p, 0.72f, 0.28f),
            onPrimaryContainer = tintColorValue(p, 0.22f, 0.98f),
            secondary = s,
            onSecondary = tintColorValue(s, 0.9f, 0.16f),
            secondaryContainer = tintColorValue(s, 0.68f, 0.26f),
            onSecondaryContainer = tintColorValue(s, 0.20f, 0.97f),
            tertiary = t,
            onTertiary = tintColorValue(t, 0.9f, 0.16f),
            tertiaryContainer = tintColorValue(t, 0.65f, 0.26f),
            onTertiaryContainer = tintColorValue(t, 0.20f, 0.96f)
        )
    } else {
        val dp = tintColorValue(p, 1.0f, 0.56f)
        val ds = tintColorValue(s, 1.0f, 0.50f)
        val dt = tintColorValue(t, 0.95f, 0.46f)
        LightColorScheme.copy(
            primary = dp,
            onPrimary = Color.White,
            primaryContainer = tintColorValue(p, 0.22f, 0.95f),
            onPrimaryContainer = tintColorValue(p, 0.85f, 0.24f),
            secondary = ds,
            onSecondary = Color.White,
            secondaryContainer = tintColorValue(s, 0.22f, 0.94f),
            onSecondaryContainer = tintColorValue(s, 0.85f, 0.22f),
            tertiary = dt,
            onTertiary = Color.White,
            tertiaryContainer = tintColorValue(t, 0.20f, 0.94f),
            onTertiaryContainer = tintColorValue(t, 0.82f, 0.20f)
        )
    }
}

private fun applyOledPureBlack(base: ColorScheme, alpha: Float = 1f): ColorScheme = base.copy(
    background = Color.Black,
    surface = Color.Black.copy(alpha = alpha),
    surfaceContainerLowest = Color.Black.copy(alpha = alpha),
    surfaceContainerLow = Color(0xFF070708).copy(alpha = alpha),
    surfaceContainer = Color(0xFF0D0E11).copy(alpha = alpha),
    surfaceContainerHigh = Color(0xFF15161B).copy(alpha = (alpha + 0.08f).coerceAtMost(1f)),
    surfaceContainerHighest = Color(0xFF1E2027).copy(alpha = (alpha + 0.12f).coerceAtMost(1f)),
    outlineVariant = Color(0xFF262830)
)

@Composable
fun AnimeSortTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPreset: AccentPreset = AccentPreset.SAKURA,
    oledPureBlack: Boolean = false,
    cardOpacity: Float = 0.82f,
    cardCornerRadiusDp: Int = 16,
    libraryDensity: LibraryDensity = LibraryDensity.COZY,
    libraryViewMode: LibraryViewMode = LibraryViewMode.LIST,
    uiFontStyle: UiFontStyle = UiFontStyle.DEFAULT,
    wallpaperPalette: WallpaperPalette? = null,
    hasWallpaper: Boolean = false,
    wallpaperMatchColors: Boolean = true,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val effectiveOpacity = cardOpacity.coerceIn(0.68f, 1f)
    val baseScheme = buildAccentPresetScheme(useDark, accentPreset)
    val rawScheme = when {
        hasWallpaper && wallpaperMatchColors && wallpaperPalette != null ->
            WallpaperThemeManager.buildWallpaperColorScheme(useDark, wallpaperPalette, effectiveOpacity)
        hasWallpaper ->
            WallpaperThemeManager.withTranslucentSurfaces(baseScheme, effectiveOpacity)
        else -> baseScheme
    }
    val finalScheme = if (useDark && oledPureBlack) {
        val alpha = if (hasWallpaper) effectiveOpacity else 1f
        applyOledPureBlack(rawScheme, alpha).let { if (hasWallpaper) it.copy(background = Color.Transparent) else it }
    } else {
        rawScheme
    }
    val opaqueBg = when {
        useDark && oledPureBlack -> Color.Black
        useDark -> baseScheme.background.copy(alpha = 1f)
        else -> baseScheme.background.copy(alpha = 1f)
    }
    val opaqueLow = when {
        useDark && oledPureBlack -> Color(0xFF0A0B0F)
        else -> baseScheme.surfaceContainerLow.copy(alpha = 1f)
    }
    val opaqueCard = when {
        useDark && oledPureBlack -> Color(0xFF14161D)
        else -> baseScheme.surfaceContainer.copy(alpha = 1f)
    }
    val opaqueHigh = when {
        useDark && oledPureBlack -> Color(0xFF1D202A)
        else -> baseScheme.surfaceContainerHigh.copy(alpha = 1f)
    }
    val shapes = remember(cardCornerRadiusDp) { buildShapes(cardCornerRadiusDp) }
    val typography = remember(uiFontStyle) { buildAnimeSortTypography(uiFontStyle) }
    val config = remember(effectiveOpacity, cardCornerRadiusDp, libraryDensity, libraryViewMode, oledPureBlack, useDark, hasWallpaper, opaqueBg, opaqueLow, opaqueCard, opaqueHigh) {
        CustomizationUiConfig(
            cardOpacity = if (hasWallpaper) effectiveOpacity else 1f,
            cardCornerRadiusDp = cardCornerRadiusDp.coerceIn(6, 26).dp,
            libraryDensity = libraryDensity,
            libraryViewMode = libraryViewMode,
            oledPureBlack = useDark && oledPureBlack,
            isDark = useDark,
            hasWallpaper = hasWallpaper,
            solidBackground = opaqueBg,
            solidSurfaceLow = opaqueLow,
            solidSurface = opaqueCard,
            solidSurfaceHigh = opaqueHigh
        )
    }

    CompositionLocalProvider(LocalCustomizationConfig provides config) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
