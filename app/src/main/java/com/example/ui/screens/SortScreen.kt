package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ScannedInboxItem
import com.example.parser.DuplicateMatch
import com.example.parser.DuplicateQualityComparison
import com.example.parser.FileCategory
import com.example.parser.FolderStructure
import com.example.parser.MediaKind
import com.example.parser.NamingTemplate
import com.example.ui.DuplicateAction
import com.example.ui.InboxFilter
import com.example.ui.MainUiState
import com.example.ui.components.AnimePosterThumbnail
import com.example.ui.components.ConfidenceBadge
import com.example.ui.components.DuplicateResolutionDialog
import com.example.ui.components.EditParsedSheet
import com.example.ui.components.HeroBannerHeader
import com.example.ui.components.MatchSourceBadge
import com.example.ui.components.MetadataPill
import com.example.ui.components.formatBytes
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMono

@Composable
fun SortScreen(
    uiState: MainUiState,
    onPickSource: () -> Unit,
    onPickSourceFiles: () -> Unit,
    onPickBatchFolder: () -> Unit,
    onPickDest: () -> Unit,
    onRescan: () -> Unit,
    onFilterChange: (InboxFilter) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAllVisible: (Boolean) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearQueue: () -> Unit,
    onEditParsed: (String, String, Int?, Int?, MediaKind, Boolean) -> Unit,
    onSortSelected: (Map<String, DuplicateAction>) -> Unit,
    onOpenParserLab: () -> Unit,
    onExtractZip: () -> Unit = {},
    onOpenAnimeDetails: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var editingItem by remember { mutableStateOf<ScannedInboxItem?>(null) }
    var pendingDuplicateDialog by remember { mutableStateOf<List<Pair<ScannedInboxItem, DuplicateMatch>>?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (uiState.selectedCount > 0) 112.dp else 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero") {
                HeroBannerHeader(
                    sourceLabel = uiState.settings.sourceLabel,
                    destLabel = uiState.settings.destLabel,
                    hasSourceAccess = uiState.hasSourceAccess || uiState.inboxItems.isNotEmpty(),
                    hasDestAccess = uiState.hasDestAccess,
                    onPickSource = if (uiState.hasSourceAccess) onPickSource else onPickSourceFiles,
                    onPickDest = onPickDest
                )
            }

            item(key = "quick_pick_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onPickSourceFiles,
                        enabled = !uiState.isScanningInbox,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_pick_files_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideoFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_pick_files),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onPickBatchFolder,
                        enabled = !uiState.isScanningInbox,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_pick_batch_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_pick_batch_folder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item(key = "quick_zip_bar") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExtractZip,
                        enabled = !uiState.isExtractingZip && !uiState.isScanningInbox,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("quick_extract_zip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderZip,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isExtractingZip) "Extracting ZIP…" else stringResource(R.string.action_extract_zip),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AnimatedVisibility(visible = uiState.isExtractingZip) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = uiState.zipExtractStatus.ifBlank { "Extracting episodes…" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            uiState.errorMessage?.let { err ->
                item(key = "error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            val hasQueuedFiles = uiState.inboxItems.isNotEmpty()
            val showQueue = uiState.hasDestAccess && (uiState.hasSourceAccess || hasQueuedFiles)

            if (!showQueue) {
                item(key = "onboarding") {
                    SetupOnboardingCard(
                        hasSource = uiState.hasSourceAccess || hasQueuedFiles,
                        hasDest = uiState.hasDestAccess,
                        onPickSourceFiles = onPickSourceFiles,
                        onPickSourceFolder = onPickSource,
                        onPickDest = onPickDest,
                        onOpenParserLab = onOpenParserLab
                    )
                }
            } else {
                item(key = "stats") {
                    StatsStrip(
                        totalScanned = uiState.inboxItems.count { it.parsed.category != FileCategory.IGNORED },
                        readyCount = uiState.readyCount,
                        reviewCount = uiState.reviewCount,
                        isScanning = uiState.isScanningInbox,
                        isEnrichingMal = uiState.isEnrichingQueue,
                        showRescan = uiState.hasSourceAccess,
                        showClearAll = uiState.inboxItems.isNotEmpty(),
                        onRescan = onRescan,
                        onClearAll = onClearQueue
                    )
                }

                item(key = "filters") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(InboxFilter.entries) { filter ->
                                val selected = uiState.filter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { onFilterChange(filter) },
                                    label = { Text(filter.label) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                        val allVisibleSelected = uiState.filteredInbox
                            .filter { it.parsed.category != FileCategory.IGNORED }
                            .let { list -> list.isNotEmpty() && list.all { it.isSelected } }
                        IconButton(
                            onClick = { onSelectAllVisible(!allVisibleSelected) },
                            modifier = Modifier.testTag("toggle_select_all_button")
                        ) {
                            Icon(
                                imageVector = if (allVisibleSelected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                contentDescription = if (allVisibleSelected) "Deselect all" else "Select all",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                if (uiState.isScanningInbox) {
                    item(key = "scanning") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Scanning and parsing anime filenames…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                } else if (uiState.filteredInbox.isEmpty()) {
                    item(key = "empty_queue") {
                        EmptyInboxCard(
                            hasAnyFiles = uiState.inboxItems.isNotEmpty(),
                            onRescan = onRescan,
                            onOpenParserLab = onOpenParserLab
                        )
                    }
                } else {
                    items(uiState.filteredInbox, key = { it.id }) { item ->
                        InboxFileCard(
                            item = item,
                            fallbackPosterUrl = uiState.posterForTitle(item.parsed.seriesTitle)
                                ?: uiState.posterForTitle(item.parsed.rawTitle),
                            structure = uiState.settings.folderStructure,
                            template = uiState.settings.namingTemplate,
                            duplicateMatch = uiState.duplicateMap[item.id],
                            pairedSubCount = uiState.pairedSubtitlesMap[item.id]?.size ?: 0,
                            onToggleSelect = { onToggleSelect(item.id) },
                            onEdit = { editingItem = item },
                            onRemove = { onRemoveItem(item.id) },
                            onOpenDetails = {
                                val query = item.parsed.onlineFolderTitle?.takeIf { it.isNotBlank() }
                                    ?: item.parsed.seriesTitle
                                onOpenAnimeDetails(query)
                            }
                        )
                    }
                }
            }
        }

        // Bottom sticky sort bar when files are selected
        AnimatedVisibility(
            visible = uiState.selectedCount > 0 && uiState.hasDestAccess && !uiState.sortProgress.isSorting,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 720.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 10.dp,
                shadowElevation = 12.dp,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onClearQueue,
                        modifier = Modifier.testTag("clear_queue_bottom_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_clear_all),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${uiState.selectedCount} ready to ${if (uiState.settings.moveMode) "move" else "copy"}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatBytes(uiState.totalSelectedBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            val selectedDuplicates = uiState.inboxItems
                                .filter { it.isSelected && it.parsed.category != FileCategory.IGNORED }
                                .mapNotNull { item ->
                                    uiState.duplicateMap[item.id]?.let { dup -> item to dup }
                                }
                            if (selectedDuplicates.isNotEmpty()) {
                                pendingDuplicateDialog = selectedDuplicates
                            } else {
                                onSortSelected(emptyMap())
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sort_selected_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_sort_all))
                    }
                }
            }
        }

        // Sorting progress overlay
        if (uiState.sortProgress.isSorting) {
            val progress = uiState.sortProgress
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.82f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "Sorting ${progress.current} of ${progress.total}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = progress.currentFileName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            progress = {
                                if (progress.total > 0) progress.current.toFloat() / progress.total else 0f
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        EditParsedSheet(
            parsed = item.parsed,
            onDismiss = { editingItem = null },
            onSave = { title, season, ep, kind, saveAlias ->
                onEditParsed(item.id, title, season, ep, kind, saveAlias)
                editingItem = null
            }
        )
    }

    pendingDuplicateDialog?.let { dupes ->
        DuplicateResolutionDialog(
            duplicates = dupes,
            onConfirm = { actions ->
                pendingDuplicateDialog = null
                onSortSelected(actions)
            },
            onDismiss = { pendingDuplicateDialog = null }
        )
    }
}

@Composable
private fun StatsStrip(
    totalScanned: Int,
    readyCount: Int,
    reviewCount: Int,
    isScanning: Boolean,
    isEnrichingMal: Boolean,
    showRescan: Boolean,
    showClearAll: Boolean,
    onRescan: () -> Unit,
    onClearAll: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StatValue(label = "Found", value = "$totalScanned", color = MaterialTheme.colorScheme.onSurface)
                StatValue(label = "Matched", value = "$readyCount", color = MaterialTheme.colorScheme.tertiary)
                StatValue(label = "Review", value = "$reviewCount", color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.weight(1f))
                if (showClearAll) {
                    IconButton(
                        onClick = onClearAll,
                        enabled = !isScanning,
                        modifier = Modifier.testTag("clear_all_files_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_clear_all),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (showRescan) {
                    IconButton(
                        onClick = onRescan,
                        enabled = !isScanning,
                        modifier = Modifier.testTag("rescan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_rescan),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
            AnimatedVisibility(visible = isEnrichingMal) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f))
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Matching English titles & cover art via MyAnimeList…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun StatValue(label: String, value: String, color: Color) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InboxFileCard(
    item: ScannedInboxItem,
    fallbackPosterUrl: String?,
    structure: FolderStructure,
    template: NamingTemplate,
    duplicateMatch: DuplicateMatch? = null,
    pairedSubCount: Int = 0,
    onToggleSelect: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onOpenDetails: () -> Unit = {}
) {
    val parsed = item.parsed
    val isIgnored = parsed.category == FileCategory.IGNORED
    val borderColor = when {
        duplicateMatch?.comparison == DuplicateQualityComparison.UPGRADE && item.isSelected ->
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.72f)
        duplicateMatch != null && item.isSelected ->
            AmberWarning.copy(alpha = 0.65f)
        item.isSelected && !isIgnored -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val posterUrl = parsed.posterUrl ?: fallbackPosterUrl

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !isIgnored, onClick = onToggleSelect)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isIgnored) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenDetails)
                            .testTag("sort_poster_details_${item.id.hashCode()}")
                    ) {
                        AnimePosterThumbnail(
                            imageUrl = posterUrl,
                            contentDescription = stringResource(R.string.cd_open_anime_details),
                            width = 56.dp,
                            height = 78.dp,
                            score = parsed.malScore
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideoFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!isIgnored) {
                            MatchSourceBadge(source = parsed.matchSource)
                            Spacer(Modifier.weight(1f))
                            ConfidenceBadge(level = parsed.confidenceLevel, score = parsed.confidenceScore)
                        }
                    }

                    Text(
                        text = parsed.seriesTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isIgnored) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = parsed.originalFilename,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (isIgnored) {
                        MetadataPill(
                            text = parsed.ignoreReason ?: "Ignored",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.outline
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val epPair = listOfNotNull(parsed.seasonDisplay, parsed.episodeDisplay).joinToString(" • ")
                            MetadataPill(
                                text = epPair,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            parsed.resolution?.let { MetadataPill(it) }
                            parsed.source?.let { MetadataPill(it) }
                            parsed.codec?.let { MetadataPill(it) }
                            if (parsed.category == FileCategory.SUBTITLE) {
                                MetadataPill(
                                    text = parsed.subtitleLanguage?.uppercase()?.let { "SUB $it" } ?: "SUB",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            if (pairedSubCount > 0) {
                                MetadataPill(
                                    text = "+$pairedSubCount SUB",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            duplicateMatch?.let { dup ->
                                when (dup.comparison) {
                                    DuplicateQualityComparison.UPGRADE -> MetadataPill(
                                        text = "UPGRADE ${dup.incomingResolution ?: ""} > ${dup.existingResolution ?: "old"}".trim(),
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    DuplicateQualityComparison.LOWER -> MetadataPill(
                                        text = "DUP • ${dup.existingResolution ?: "better"} exists",
                                        containerColor = AmberWarning.copy(alpha = 0.22f),
                                        contentColor = AmberWarning
                                    )
                                    DuplicateQualityComparison.SAME -> MetadataPill(
                                        text = "EXISTS IN LIBRARY",
                                        containerColor = AmberWarning.copy(alpha = 0.20f),
                                        contentColor = AmberWarning
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isIgnored) {
                        Checkbox(
                            checked = item.isSelected,
                            onCheckedChange = { onToggleSelect() },
                            modifier = Modifier.testTag("select_file_${item.rawFile.name.hashCode()}")
                        )
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.cd_edit_parse),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.testTag("remove_file_${item.rawFile.name.hashCode()}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_remove_item),
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!isIgnored) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (parsed.category == FileCategory.SUBTITLE) Icons.Filled.Subtitles else Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = parsed.formatDestinationPath(structure, template),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatBytes(item.rawFile.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupOnboardingCard(
    hasSource: Boolean,
    hasDest: Boolean,
    onPickSourceFiles: () -> Unit,
    onPickSourceFolder: () -> Unit,
    onPickDest: () -> Unit,
    onOpenParserLab: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_inbox_1798362724889)
    } else {
        null
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = R.drawable.img_empty_inbox_1798362724889,
                contentDescription = stringResource(R.string.cd_empty_inbox),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = stringResource(R.string.setup_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.setup_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Android blocks picking the root Downloads folder itself. Pick anime files directly from Downloads, or choose a subfolder like Download/Anime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPickSourceFiles,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("onboarding_pick_files_button")
                ) {
                    Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (hasSource) "Add More Files from Downloads" else "1. Pick Files from Downloads")
                }
                OutlinedButton(
                    onClick = onPickDest,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("onboarding_pick_dest_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (hasDest) "Anime Folder Connected" else "2. Select Collective Anime Folder")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(
                        onClick = onPickSourceFolder,
                        modifier = Modifier.testTag("onboarding_pick_source_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Subfolder")
                    }
                    TextButton(
                        onClick = onOpenParserLab,
                        modifier = Modifier.testTag("open_parser_lab_button")
                    ) {
                        Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Parser Lab")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyInboxCard(
    hasAnyFiles: Boolean,
    onRescan: () -> Unit,
    onOpenParserLab: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = if (hasAnyFiles) "No files match this filter" else "Downloads folder is tidy",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasAnyFiles) {
                    "Switch filters above to review other detected files."
                } else {
                    "No unsorted anime episodes or subtitles were found. Drop new downloads in and tap Rescan."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRescan) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rescan")
                }
                TextButton(onClick = onOpenParserLab) {
                    Text("Parser Lab")
                }
            }
        }
    }
}
