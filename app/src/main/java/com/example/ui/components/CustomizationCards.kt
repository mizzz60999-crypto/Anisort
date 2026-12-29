package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AccentPreset
import com.example.data.AppIconStyle
import com.example.data.LibraryDensity
import com.example.data.LibraryViewMode
import com.example.data.StartupTab
import com.example.data.ThemeMode
import com.example.data.UiFontStyle
import com.example.data.UserSettings
import com.example.data.WallpaperRotationMode
import com.example.data.WallpaperSlot
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.fontFamilyForStyle
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceCustomizationCard(
    settings: UserSettings,
    hasWallpaper: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentPreset: (AccentPreset) -> Unit,
    onSetOledPureBlack: (Boolean) -> Unit,
    onSetCardOpacity: (Float) -> Unit,
    onSetCardCornerRadiusDp: (Int) -> Unit,
    onSetUiFontStyle: (UiFontStyle) -> Unit,
    onSetLibraryDensity: (LibraryDensity) -> Unit,
    onSetLibraryViewMode: (LibraryViewMode) -> Unit,
    onSetStartupTab: (StartupTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Appearance & Layout",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Theme Mode
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Theme mode",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("theme_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // OLED True Black
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSetOledPureBlack(!settings.oledPureBlack) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_oled_black_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_oled_black_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.oledPureBlack,
                    onCheckedChange = onSetOledPureBlack,
                    modifier = Modifier.testTag("oled_black_switch")
                )
            }

            // Accent Color Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (hasWallpaper && settings.wallpaperMatchColors) {
                        "${stringResource(R.string.settings_accent_preset_title)} (used when wallpaper match is off)"
                    } else {
                        stringResource(R.string.settings_accent_preset_title)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccentPreset.entries.forEach { preset ->
                        val selected = settings.accentPreset == preset
                        Surface(
                            onClick = { onSetAccentPreset(preset) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) Color(preset.primaryHex) else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .testTag("accent_preset_${preset.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.primaryHex))
                                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                )
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Glassiness / Card Opacity
            Column {
                var opacityDraft by remember { mutableFloatStateOf(settings.cardOpacity.coerceIn(0.68f, 1.0f)) }
                var isDraggingOpacity by remember { mutableStateOf(false) }
                LaunchedEffect(settings.cardOpacity) {
                    if (!isDraggingOpacity) opacityDraft = settings.cardOpacity.coerceIn(0.68f, 1.0f)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.settings_glass_opacity_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${(opacityDraft * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = opacityDraft,
                    onValueChange = {
                        isDraggingOpacity = true
                        opacityDraft = it
                    },
                    onValueChangeFinished = {
                        isDraggingOpacity = false
                        onSetCardOpacity(opacityDraft)
                    },
                    valueRange = 0.68f..1.0f,
                    modifier = Modifier.testTag("card_opacity_slider")
                )
            }

            // Card Corner Radius
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_corner_style_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6 to "Sharp", 16 to "Modern", 24 to "Rounded").forEach { (radius, label) ->
                        FilterChip(
                            selected = settings.cardCornerRadiusDp == radius,
                            onClick = { onSetCardCornerRadiusDp(radius) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("corner_style_${label.lowercase()}")
                        )
                    }
                }
            }

            // UI Font Style
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_font_style_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UiFontStyle.entries.forEach { font ->
                        FilterChip(
                            selected = settings.uiFontStyle == font,
                            onClick = { onSetUiFontStyle(font) },
                            label = {
                                Text(
                                    text = font.label,
                                    fontFamily = fontFamilyForStyle(font),
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier.testTag("font_style_${font.name.lowercase()}")
                        )
                    }
                }
            }

            // Library layout & density
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.settings_library_view_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LibraryViewMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.libraryViewMode == mode,
                                onClick = { onSetLibraryViewMode(mode) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (mode == LibraryViewMode.GRID) Icons.Filled.GridView else Icons.Filled.ViewAgenda,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("library_view_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.settings_library_density_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LibraryDensity.entries.forEach { density ->
                            FilterChip(
                                selected = settings.libraryDensity == density,
                                onClick = { onSetLibraryDensity(density) },
                                label = { Text(density.label) },
                                modifier = Modifier.testTag("library_density_${density.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Startup Tab
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_startup_tab_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StartupTab.entries.forEach { tab ->
                        FilterChip(
                            selected = settings.startupTab == tab,
                            onClick = { onSetStartupTab(tab) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("startup_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppIconCustomizationCard(
    selectedIcon: AppIconStyle,
    autoMatchIconToWallpaper: Boolean,
    onToggleAutoMatch: (Boolean) -> Unit,
    onSelectIcon: (AppIconStyle) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.settings_app_icon_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleAutoMatch(!autoMatchIconToWallpaper) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_auto_match_icon),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_auto_match_icon_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoMatchIconToWallpaper,
                    onCheckedChange = onToggleAutoMatch,
                    modifier = Modifier.testTag("auto_match_icon_switch")
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconStyle.entries.forEach { style ->
                    val isSelected = selectedIcon == style
                    val previewRes = when (style) {
                        AppIconStyle.DEFAULT -> R.drawable.ic_animesort_fg_clean
                        AppIconStyle.OCEAN -> R.drawable.ic_icon_art_ocean
                        AppIconStyle.SAKURA -> R.drawable.ic_icon_art_sakura
                        AppIconStyle.VIOLET -> R.drawable.ic_icon_art_violet
                        AppIconStyle.EMERALD -> R.drawable.ic_icon_art_emerald
                        AppIconStyle.GOLD -> R.drawable.ic_icon_art_gold
                        AppIconStyle.CRIMSON -> R.drawable.ic_icon_art_crimson
                        AppIconStyle.OBSIDIAN -> R.drawable.ic_icon_art_obsidian
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .width(74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectIcon(style) }
                            .padding(vertical = 4.dp)
                            .testTag("app_icon_${style.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color(style.bgTopHex),
                                            Color(style.bgBottomHex)
                                        )
                                    )
                                )
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) Color(style.accentHex) else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (style == AppIconStyle.DEFAULT) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    Color(style.accentHex).copy(alpha = 0.28f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                                Image(
                                    painter = painterResource(previewRes),
                                    contentDescription = "${style.label} ${style.motif} app icon preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(48.dp)
                                )
                            } else {
                                Image(
                                    painter = painterResource(previewRes),
                                    contentDescription = "${style.label} ${style.motif} app icon preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(3.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(style.accentHex))
                                        .border(1.dp, Color(0xFF0A0D14), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected icon",
                                        tint = Color(0xFF0A0D14),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = style.motif,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WallpaperRotationControls(
    slots: List<WallpaperSlot>,
    activeWallpaperPath: String?,
    rotationMode: WallpaperRotationMode,
    onAddSlot: () -> Unit,
    onSelectSlot: (WallpaperSlot) -> Unit,
    onRemoveSlot: (WallpaperSlot) -> Unit,
    onSetRotationMode: (WallpaperRotationMode) -> Unit,
    onRotateNext: () -> Unit
) {
    val context = LocalContext.current
    val activeLength = activeWallpaperPath?.let { p ->
        runCatching { File(p).length() }.getOrDefault(-1L)
    } ?: -1L

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${stringResource(R.string.wallpaper_rotation_title)} (${slots.size}/${WallpaperSlot.MAX_SLOTS})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (slots.size >= 2) {
                OutlinedButton(
                    onClick = onRotateNext,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("wallpaper_rotate_next_button")
                ) {
                    Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.wallpaper_next_slot))
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(slots, key = { it.id }) { slot ->
                val isActive = File(slot.path).exists() && File(slot.path).length() == activeLength
                Box(modifier = Modifier.size(width = 62.dp, height = 84.dp)) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(slot.path))
                            .memoryCacheKey("slot_${slot.id}_${slot.addedAt}")
                            .crossfade(true)
                            .build(),
                        contentDescription = "Saved wallpaper slot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isActive) 2.dp else 1.dp,
                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectSlot(slot) }
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .minimumInteractiveComponentSize()
                            .size(22.dp)
                            .clickable { onRemoveSlot(slot) },
                        contentAlignment = Alignment.TopEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(2.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove wallpaper from rotation",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }

            if (slots.size < WallpaperSlot.MAX_SLOTS) {
                item(key = "add_slot") {
                    Surface(
                        onClick = onAddSlot,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .size(width = 62.dp, height = 84.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                            .testTag("wallpaper_add_slot_button")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add wallpaper to rotation",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.wallpaper_add_slot),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (slots.size >= 2) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WallpaperRotationMode.entries.forEach { mode ->
                    FilterChip(
                        selected = rotationMode == mode,
                        onClick = { onSetRotationMode(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("wallpaper_rotation_${mode.name.lowercase()}")
                    )
                }
            }
        }
    }
}
