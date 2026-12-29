package com.example.ui.screens

import android.os.Build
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.data.AccentPreset
import com.example.data.AppIconStyle
import com.example.data.ConflictPolicy
import com.example.data.LibraryDensity
import com.example.data.LibraryViewMode
import com.example.data.SortHistoryEntity
import com.example.data.StartupTab
import com.example.data.SubtitleStyleSettings
import com.example.data.ThemeMode
import com.example.data.UiFontStyle
import com.example.data.WallpaperRotationMode
import com.example.data.WallpaperSlot
import com.example.parser.FolderStructure
import com.example.parser.NamingTemplate
import com.example.ui.MainUiState
import com.example.ui.components.AppIconCustomizationCard
import com.example.ui.components.AppearanceCustomizationCard
import com.example.ui.components.MetadataPill
import com.example.ui.components.SubtitleCueBox
import com.example.ui.components.SubtitleStudioSheet
import com.example.ui.components.WallpaperRotationControls
import com.example.ui.components.formatBytes
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMono
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistorySettingsScreen(
    uiState: MainUiState,
    hasWallpaper: Boolean = false,
    onPickSource: () -> Unit,
    onPickSourceFiles: () -> Unit,
    onResetSourceFolder: () -> Unit,
    onPickDest: () -> Unit,
    onUndoHistory: (SortHistoryEntity) -> Unit,
    onUndoBatch: (String) -> Unit,
    onClearHistory: () -> Unit,
    onCleanEmptyFolders: () -> Unit,
    onScanZeroByteFiles: () -> Unit = {},
    onConfirmCleanZeroBytes: () -> Unit = {},
    onDismissZeroByteDialog: () -> Unit = {},
    onSetNamingTemplate: (NamingTemplate) -> Unit,
    onSetFolderStructure: (FolderStructure) -> Unit,
    onSetMoveMode: (Boolean) -> Unit,
    onSetIncludeSubfolders: (Boolean) -> Unit,
    onSetSortSubtitles: (Boolean) -> Unit,
    onSetTranslateFolderNames: (Boolean) -> Unit,
    onSetOnlineMalLookup: (Boolean) -> Unit,
    onSetOnlineTitleFolderOnly: (Boolean) -> Unit = {},
    onClearMalCache: () -> Unit,
    onSetConflictPolicy: (ConflictPolicy) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onPickWallpaper: () -> Unit,
    onRemoveWallpaper: () -> Unit,
    onSetWallpaperMatchColors: (Boolean) -> Unit,
    onSetWallpaperDimAlpha: (Float) -> Unit,
    onSetWallpaperBlurDp: (Float) -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onUpdateSubtitleStyle: (SubtitleStyleSettings) -> Unit = {},
    onSetPlayerSkipOpSeconds: (Int) -> Unit = {},
    onSetPlayerAutoPlayNext: (Boolean) -> Unit = {},
    onSetAccentPreset: (AccentPreset) -> Unit = {},
    onSetOledPureBlack: (Boolean) -> Unit = {},
    onSetCardOpacity: (Float) -> Unit = {},
    onSetCardCornerRadiusDp: (Int) -> Unit = {},
    onSetUiFontStyle: (UiFontStyle) -> Unit = {},
    onSetLibraryDensity: (LibraryDensity) -> Unit = {},
    onSetLibraryViewMode: (LibraryViewMode) -> Unit = {},
    onSetStartupTab: (StartupTab) -> Unit = {},
    onSetAutoMatchIconToWallpaper: (Boolean) -> Unit = {},
    onSelectAppIcon: (AppIconStyle) -> Unit = {},
    onSelectWallpaperSlot: (WallpaperSlot) -> Unit = {},
    onRemoveWallpaperSlot: (WallpaperSlot) -> Unit = {},
    onSetWallpaperRotationMode: (WallpaperRotationMode) -> Unit = {},
    onRotateNextWallpaper: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onClearAllVaultData: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = History, 1 = Settings
    var showCleanFoldersConfirm by remember { mutableStateOf(false) }
    var showSubtitleStudio by remember { mutableStateOf(false) }
    var clearVaultConfirmStep by remember { mutableIntStateOf(0) } // 0 = closed, 1 = warn, 2 = final confirm
    val context = LocalContext.current
    val movableBatchCounts = remember(uiState.history) {
        uiState.history
            .filter { it.batchId.isNotBlank() && it.operation == "MOVED" && it.destinationFileUri.isNotBlank() }
            .groupingBy { it.batchId }
            .eachCount()
    }
    val batchFirstIds = remember(uiState.history) {
        val seen = mutableSetOf<String>()
        uiState.history.mapNotNull { entry ->
            if (entry.batchId.isNotBlank() &&
                (movableBatchCounts[entry.batchId] ?: 0) > 1 &&
                seen.add(entry.batchId)
            ) {
                entry.id
            } else null
        }.toSet()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (selectedTab == 0) "Sort History" else "Settings",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (selectedTab == 0) {
                                "Review or undo recent file moves"
                            } else {
                                "Customize folder layout & renaming templates"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (selectedTab == 0 && uiState.history.isNotEmpty()) {
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(
                                Icons.Filled.DeleteSweep,
                                contentDescription = "Clear history",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "segment") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("segment_history")
                    ) {
                        Text("History (${uiState.history.size})")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("segment_settings")
                    ) {
                        Text("Settings")
                    }
                }
            }

            if (selectedTab == 0) {
                if (uiState.history.isEmpty()) {
                    item(key = "history_empty") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = "No moves recorded yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Every sorted episode is logged here so you can trace paths or undo any move with one tap.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.history, key = { it.id }) { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (entry.id in batchFirstIds) {
                                val count = movableBatchCounts[entry.batchId] ?: 0
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
                                            RoundedCornerShape(12.dp)
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Sort batch • $count movable files",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        TextButton(
                                            onClick = { onUndoBatch(entry.batchId) },
                                            modifier = Modifier.testTag("undo_batch_${entry.batchId}")
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Undo,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.undo_batch))
                                        }
                                    }
                                }
                            }
                            HistoryCard(entry = entry, onUndo = { onUndoHistory(entry) })
                        }
                    }
                }
            } else {
                // Folders
                item(key = "settings_folders") {
                    SettingsSectionCard(title = "Linked folders") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Source (Downloads / Subfolder)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = if (uiState.hasSourceAccess) uiState.settings.sourceLabel else "Default (pick files or subfolder)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (uiState.hasSourceAccess) {
                                TextButton(
                                    onClick = onResetSourceFolder,
                                    modifier = Modifier.testTag("settings_reset_source_button")
                                ) {
                                    Text(
                                        text = "Reset",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            OutlinedButton(onClick = onPickSource) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Folder")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Root Downloads blocked by Android? Pick files directly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onPickSourceFiles,
                                modifier = Modifier.testTag("settings_pick_files_button")
                            ) {
                                Text("Pick Files")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Destination (Anime)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = if (uiState.hasDestAccess) uiState.settings.destLabel else "Not selected",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            OutlinedButton(onClick = onPickDest) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Change")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Empty leftover folders", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "Clean empty subfolders left after sorting extracted ZIPs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { showCleanFoldersConfirm = true },
                                enabled = uiState.hasSourceAccess || !uiState.lastBatchFolderUri.isNullOrBlank(),
                                modifier = Modifier.testTag("clean_empty_folders_button")
                            ) {
                                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clean")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Empty 0-byte files", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "Scan Watch, ZIP & Anime folders for broken 0-byte files and delete them",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onScanZeroByteFiles,
                                enabled = !uiState.isScanningZeroBytes && (
                                    uiState.hasSourceAccess || uiState.hasDestAccess || !uiState.lastBatchFolderUri.isNullOrBlank()
                                ),
                                modifier = Modifier.testTag("clean_zero_bytes_button")
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (uiState.isScanningZeroBytes) "Scanning…" else "Scan")
                            }
                        }
                    }
                }

                // Folder structure
                item(key = "settings_structure") {
                    SettingsSectionCard(title = "Folder structure") {
                        FolderStructure.entries.forEach { option ->
                            RadioOptionRow(
                                label = option.label,
                                subtext = option.example,
                                selected = uiState.settings.folderStructure == option,
                                onClick = { onSetFolderStructure(option) }
                            )
                        }
                    }
                }

                // Naming template
                item(key = "settings_naming") {
                    SettingsSectionCard(title = "Filename template") {
                        NamingTemplate.entries.forEach { template ->
                            RadioOptionRow(
                                label = template.label,
                                subtext = template.example,
                                selected = uiState.settings.namingTemplate == template,
                                onClick = { onSetNamingTemplate(template) }
                            )
                        }
                    }
                }

                // Behavior toggles
                item(key = "settings_behavior") {
                    SettingsSectionCard(title = "Sorting behavior") {
                        ToggleRow(
                            title = "Move files (free space)",
                            subtitle = if (uiState.settings.moveMode) "Moves out of Downloads into Anime" else "Copies and keeps original in Downloads",
                            checked = uiState.settings.moveMode,
                            onCheckedChange = onSetMoveMode
                        )
                        ToggleRow(
                            title = "Sort matching subtitles",
                            subtitle = "Include .ass, .ssa, .srt, .vtt files",
                            checked = uiState.settings.sortSubtitles,
                            onCheckedChange = onSetSortSubtitles
                        )
                        ToggleRow(
                            title = "Translate romaji folder terms",
                            subtitle = "Converts words like isekai → Another World",
                            checked = uiState.settings.translateFolderNames,
                            onCheckedChange = onSetTranslateFolderNames
                        )
                        ToggleRow(
                            title = "Online MyAnimeList lookup",
                            subtitle = "Fetches official English titles & cover art (cached offline)",
                            checked = uiState.settings.onlineMalLookup,
                            onCheckedChange = onSetOnlineMalLookup
                        )
                        ToggleRow(
                            title = "Apply online title to folder only",
                            subtitle = "Keeps the locally parsed name inside filenames while naming folders from MAL/AniList",
                            checked = uiState.settings.onlineTitleFolderOnly,
                            onCheckedChange = onSetOnlineTitleFolderOnly
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Refresh cached titles & artwork",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onClearMalCache,
                                modifier = Modifier.testTag("clear_mal_cache_button")
                            ) {
                                Text("Clear MAL Cache")
                            }
                        }
                        ToggleRow(
                            title = "Scan nested subfolders",
                            subtitle = "Look inside subfolders inside Downloads",
                            checked = uiState.settings.includeSubfolders,
                            onCheckedChange = onSetIncludeSubfolders
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "If destination file already exists",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ConflictPolicy.entries.forEach { policy ->
                                FilterChip(
                                    selected = uiState.settings.conflictPolicy == policy,
                                    onClick = { onSetConflictPolicy(policy) },
                                    label = { Text(policy.label) }
                                )
                            }
                        }
                    }
                }

                // Appearance & Layout
                item(key = "settings_theme") {
                    AppearanceCustomizationCard(
                        settings = uiState.settings,
                        hasWallpaper = hasWallpaper,
                        onSetThemeMode = onSetThemeMode,
                        onSetAccentPreset = onSetAccentPreset,
                        onSetOledPureBlack = onSetOledPureBlack,
                        onSetCardOpacity = onSetCardOpacity,
                        onSetCardCornerRadiusDp = onSetCardCornerRadiusDp,
                        onSetUiFontStyle = onSetUiFontStyle,
                        onSetLibraryDensity = onSetLibraryDensity,
                        onSetLibraryViewMode = onSetLibraryViewMode,
                        onSetStartupTab = onSetStartupTab
                    )
                }

                // Dynamic App Icon & Wallpaper Auto-Match
                item(key = "settings_app_icon") {
                    AppIconCustomizationCard(
                        selectedIcon = uiState.settings.appIconStyle,
                        autoMatchIconToWallpaper = uiState.settings.autoMatchIconToWallpaper,
                        onToggleAutoMatch = onSetAutoMatchIconToWallpaper,
                        onSelectIcon = onSelectAppIcon
                    )
                }

                item(key = "settings_wallpaper") {
                    SettingsSectionCard(title = stringResource(R.string.wallpaper_section_title)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 88.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                    .clickable(onClick = onPickWallpaper),
                                contentAlignment = Alignment.Center
                            ) {
                                if (hasWallpaper && !uiState.settings.wallpaperPath.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(File(uiState.settings.wallpaperPath))
                                            .memoryCacheKey("thumb_${uiState.settings.wallpaperPath}_${uiState.settings.wallpaperUpdatedAt}")
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Selected wallpaper preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Image,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (hasWallpaper) "Custom wallpaper active" else "Use any image as your live background and auto-match UI colors.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasWallpaper && uiState.wallpaperPalette != null) {
                                    val pal = uiState.wallpaperPalette
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(pal.primarySeed, pal.secondarySeed, pal.tertiarySeed).forEach { swatch ->
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch)
                                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                            )
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Button(
                                        onClick = onPickWallpaper,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("pick_wallpaper_button")
                                    ) {
                                        Icon(Icons.Filled.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (hasWallpaper) "Change" else stringResource(R.string.wallpaper_pick))
                                    }
                                    if (hasWallpaper) {
                                        OutlinedButton(
                                            onClick = onRemoveWallpaper,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("remove_wallpaper_button")
                                        ) {
                                            Text(stringResource(R.string.wallpaper_remove))
                                        }
                                    }
                                }
                            }
                        }

                        if (hasWallpaper) {
                            Spacer(Modifier.height(6.dp))
                            ToggleRow(
                                title = stringResource(R.string.wallpaper_match_colors),
                                subtitle = stringResource(R.string.wallpaper_match_colors_desc),
                                checked = uiState.settings.wallpaperMatchColors,
                                onCheckedChange = onSetWallpaperMatchColors
                            )
                            Column {
                                var dimDraft by remember { mutableFloatStateOf(uiState.settings.wallpaperDimAlpha) }
                                var isDraggingDim by remember { mutableStateOf(false) }
                                LaunchedEffect(uiState.settings.wallpaperDimAlpha) {
                                    if (!isDraggingDim) dimDraft = uiState.settings.wallpaperDimAlpha
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.wallpaper_dim_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${(dimDraft * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Slider(
                                    value = dimDraft,
                                    onValueChange = {
                                        isDraggingDim = true
                                        dimDraft = it
                                    },
                                    onValueChangeFinished = {
                                        isDraggingDim = false
                                        onSetWallpaperDimAlpha(dimDraft)
                                    },
                                    valueRange = 0.15f..0.90f,
                                    modifier = Modifier.testTag("wallpaper_dim_slider")
                                )
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Column {
                                    var blurDraft by remember { mutableFloatStateOf(uiState.settings.wallpaperBlurDp) }
                                    var isDraggingBlur by remember { mutableStateOf(false) }
                                    LaunchedEffect(uiState.settings.wallpaperBlurDp) {
                                        if (!isDraggingBlur) blurDraft = uiState.settings.wallpaperBlurDp
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(R.string.wallpaper_blur_label),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${blurDraft.roundToInt()} dp",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Slider(
                                        value = blurDraft,
                                        onValueChange = {
                                            isDraggingBlur = true
                                            blurDraft = it
                                        },
                                        onValueChangeFinished = {
                                            isDraggingBlur = false
                                            onSetWallpaperBlurDp(blurDraft)
                                        },
                                        valueRange = 0f..24f,
                                        modifier = Modifier.testTag("wallpaper_blur_slider")
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            WallpaperRotationControls(
                                slots = uiState.settings.wallpaperSlots,
                                activeWallpaperPath = uiState.settings.wallpaperPath,
                                rotationMode = uiState.settings.wallpaperRotationMode,
                                onAddSlot = onPickWallpaper,
                                onSelectSlot = onSelectWallpaperSlot,
                                onRemoveSlot = onRemoveWallpaperSlot,
                                onSetRotationMode = onSetWallpaperRotationMode,
                                onRotateNext = onRotateNextWallpaper
                            )
                        }
                    }
                }

                item(key = "settings_player_subtitles") {
                    SettingsSectionCard(title = stringResource(R.string.settings_player_section_title)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF0E1B3A),
                                            Color(0xFF2B214A),
                                            Color(0xFF1A1826)
                                        )
                                    )
                                )
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { showSubtitleStudio = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Text(
                                text = "SUBTITLE PREVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.align(Alignment.TopStart)
                            )
                            SubtitleCueBox(
                                lines = listOf("Let's finish this fight together!"),
                                style = uiState.settings.subtitleStyle,
                                scaleFactor = 0.72f
                            )
                        }

                        Button(
                            onClick = { showSubtitleStudio = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_customize_subtitles_button")
                        ) {
                            Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_customize_subtitles))
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Skip OP jump length",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(30, 60, 85, 90, 120).forEach { sec ->
                                    FilterChip(
                                        selected = uiState.settings.playerSkipOpSeconds == sec,
                                        onClick = { onSetPlayerSkipOpSeconds(sec) },
                                        label = { Text("+${sec}s") }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetPlayerAutoPlayNext(!uiState.settings.playerAutoPlayNext) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.player_auto_play_next),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Automatically start the next episode after a 5s countdown",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.settings.playerAutoPlayNext,
                                onCheckedChange = onSetPlayerAutoPlayNext,
                                modifier = Modifier.testTag("settings_autoplay_next_switch")
                            )
                        }
                    }
                }

                item(key = "settings_backup") {
                    SettingsSectionCard(title = stringResource(R.string.backup_section_title)) {
                        Text(
                            text = "Save or restore your settings, alias rules, ignore patterns, per-series rules, watched progress, and recent history as a JSON file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onExportBackup,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_backup_button")
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.backup_export),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onImportBackup,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("import_backup_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.backup_import),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                item(key = "settings_vault") {
                    SettingsSectionCard(title = stringResource(R.string.vault_title)) {
                        Text(
                            text = buildString {
                                append("AES-256-GCM encrypted folder. ")
                                if (uiState.settings.hasVaultLock) {
                                    append("Lock: ${uiState.settings.vaultLockType.label} • ")
                                    append("${uiState.vaultItems.size} hidden file${if (uiState.vaultItems.size == 1) "" else "s"}")
                                    append(if (uiState.vaultUnlocked) " (Unlocked)." else " (Locked).")
                                } else {
                                    append("No lock configured yet.")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "There is no Forgot Password recovery. Clearing all Vault data permanently destroys every encrypted file inside it.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarning
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenVault,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_open_vault_button")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Vault", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { clearVaultConfirmStep = 1 },
                                enabled = uiState.settings.hasVaultLock || uiState.vaultItems.isNotEmpty(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_clear_vault_button")
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clear All", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCleanFoldersConfirm) {
        AlertDialog(
            onDismissRequest = { showCleanFoldersConfirm = false },
            title = { Text("Clean empty folders?") },
            text = {
                Text("AnimeSort will remove only completely empty nested subfolders inside your Watch or last picked ZIP folder. No videos, subtitles, or non-empty folders will be touched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCleanFoldersConfirm = false
                        onCleanEmptyFolders()
                    },
                    modifier = Modifier.testTag("confirm_clean_folders_button")
                ) {
                    Text("Clean Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCleanFoldersConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val zeroCount = uiState.zeroByteScanCount
    if (zeroCount != null && zeroCount > 0) {
        AlertDialog(
            onDismissRequest = onDismissZeroByteDialog,
            title = { Text("Delete $zeroCount empty file${if (zeroCount == 1) "" else "s"}?") },
            text = {
                Text("AnimeSort found $zeroCount file${if (zeroCount == 1) "" else "s"} with a size of 0 bytes across your connected folders. Deleting them removes broken empty placeholders only.")
            },
            confirmButton = {
                Button(
                    onClick = onConfirmCleanZeroBytes,
                    modifier = Modifier.testTag("confirm_clean_zero_bytes_button")
                ) {
                    Text("Delete $zeroCount")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissZeroByteDialog) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSubtitleStudio) {
        SubtitleStudioSheet(
            style = uiState.settings.subtitleStyle,
            showSyncControls = true,
            onStyleChange = onUpdateSubtitleStyle,
            onDismiss = { showSubtitleStudio = false }
        )
    }

    if (clearVaultConfirmStep == 1) {
        AlertDialog(
            onDismissRequest = { clearVaultConfirmStep = 0 },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = AmberWarning
                )
            },
            title = { Text(stringResource(R.string.vault_clear_all_title) + "?") },
            text = {
                Text("This permanently erases all ${uiState.vaultItems.size} encrypted file${if (uiState.vaultItems.size == 1) "" else "s"} in SortHide Vault and removes your PIN/pattern lock. This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = { clearVaultConfirmStep = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("vault_clear_step1_continue")
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { clearVaultConfirmStep = 0 }) {
                    Text("Cancel")
                }
            }
        )
    } else if (clearVaultConfirmStep == 2) {
        AlertDialog(
            onDismissRequest = { clearVaultConfirmStep = 0 },
            title = { Text("Final confirmation") },
            text = {
                Text("Confirm permanent wipe of SortHide Vault. Every hidden video and lock credential will be deleted immediately.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        clearVaultConfirmStep = 0
                        onClearAllVaultData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("vault_clear_step2_confirm")
                ) {
                    Text("Wipe Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { clearVaultConfirmStep = 0 }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HistoryCard(
    entry: SortHistoryEntity,
    onUndo: () -> Unit
) {
    val (badgeColor, badgeTextColor) = when (entry.operation) {
        "MOVED" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        "COPIED" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        "UNDONE" -> AmberWarning.copy(alpha = 0.18f) to AmberWarning
        else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetadataPill(
                    text = entry.operation,
                    containerColor = badgeColor,
                    contentColor = badgeTextColor
                )
                MetadataPill(text = entry.episodeBadge)
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatRelativeTimestamp(entry.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = entry.seriesTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "From: ${entry.originalName}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "To: ${entry.destinationRelativePath}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            entry.errorMessage?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatBytes(entry.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.operation == "MOVED" && entry.destinationFileUri.isNotBlank()) {
                    TextButton(
                        onClick = onUndo,
                        modifier = Modifier.testTag("undo_history_${entry.id}")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.cd_undo_move),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Undo Move")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun RadioOptionRow(
    label: String,
    subtext: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
