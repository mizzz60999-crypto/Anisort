package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LibraryDensity
import com.example.data.LibraryEpisode
import com.example.data.LibrarySeriesFolder
import com.example.data.LibraryViewMode
import com.example.data.PlaybackPositionEntity
import com.example.data.SeriesRuleEntity
import com.example.parser.AnimeAliasDictionary
import com.example.parser.AnimeFilenameParser
import com.example.parser.FolderMergeSuggestion
import com.example.parser.LibraryStatsCalculator
import com.example.parser.SeasonGapReport
import com.example.ui.MainUiState
import com.example.ui.components.AnimePosterThumbnail
import com.example.ui.components.BatchRenameDialog
import com.example.ui.components.LibraryStatsSheet
import com.example.ui.components.MetadataPill
import com.example.ui.components.SeriesRuleDialog
import com.example.ui.components.formatBytes
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalCustomizationConfig

private enum class LibraryFilter(val label: String) {
    ALL("All"),
    MISSING("Missing"),
    UNWATCHED("Unwatched"),
    SUB("Sub"),
    DUB("Dub")
}

private enum class LibrarySort(val label: String) {
    NAME("Name"),
    LARGEST("Largest"),
    MOST_FILES("Most Files")
}

private val dubRegex = Regex("""\b(dub|dual[\s._-]?audio|eng[\s._-]?dub)\b""", RegexOption.IGNORE_CASE)
private val subRegex = Regex("""\b(sub|eng[\s._-]?sub|multi[\s._-]?sub|subbed)\b""", RegexOption.IGNORE_CASE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryRulesScreen(
    uiState: MainUiState,
    onPickDest: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onMergeFolders: (FolderMergeSuggestion) -> Unit = {},
    onDismissMerge: (String) -> Unit = {},
    onAddAlias: (String, String) -> Unit,
    onDeleteAlias: (Long) -> Unit,
    onAddIgnore: (String) -> Unit,
    onDeleteIgnore: (Long) -> Unit,
    onToggleWatched: (String, String) -> Unit = { _, _ -> },
    onSaveSeriesRule: (SeriesRuleEntity) -> Unit = {},
    onDeleteSeriesRule: (String) -> Unit = {},
    onPrepareBatchRename: () -> Unit = {},
    onConfirmBatchRename: () -> Unit = {},
    onDismissBatchRename: () -> Unit = {},
    onPlayInApp: (seriesName: String, folder: LibrarySeriesFolder, episode: LibraryEpisode) -> Unit = { _, _, _ -> },
    onSetLibraryViewMode: (LibraryViewMode) -> Unit = {},
    onOpenEpisodeError: (String) -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onOpenAnimeDetails: (String) -> Unit = {},
    onDeleteEpisodesToTrash: (List<Pair<String, LibraryEpisode>>) -> Unit = {},
    onDeleteFolderToTrash: (LibrarySeriesFolder) -> Unit = {},
    onHideEpisodesToVault: (List<Pair<String, LibraryEpisode>>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Library, 1 = Rules
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    var activeSort by remember { mutableStateOf(LibrarySort.NAME) }
    var expandedFolder by remember { mutableStateOf<String?>(null) }
    var showAddAliasDialog by remember { mutableStateOf(false) }
    var showAddIgnoreDialog by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var editingRuleSeries by remember { mutableStateOf<Pair<String, SeriesRuleEntity?>?>(null) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedEpisodeUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDeleteFolder by remember { mutableStateOf<LibrarySeriesFolder?>(null) }
    var confirmDeleteSelection by remember { mutableStateOf<List<Pair<String, LibraryEpisode>>?>(null) }
    val context = LocalContext.current

    fun resolveSelectedPairs(): List<Pair<String, LibraryEpisode>> {
        val result = mutableListOf<Pair<String, LibraryEpisode>>()
        for (folder in uiState.libraryFolders) {
            for (ep in folder.episodes) {
                if (ep.uri.toString() in selectedEpisodeUris) {
                    result += folder.name to ep
                }
            }
        }
        return result
    }

    val seriesRuleByKey = remember(uiState.seriesRules) {
        uiState.seriesRules.associateBy { it.seriesKey }
    }

    val displayedFolders = remember(
        uiState.libraryFolders,
        uiState.missingEpisodesMap,
        uiState.watchedKeys,
        searchQuery,
        activeFilter,
        activeSort
    ) {
        val q = searchQuery.trim().lowercase()
        val filtered = uiState.libraryFolders.filter { folder ->
            val matchesQuery = q.isEmpty() ||
                folder.name.lowercase().contains(q) ||
                folder.episodes.any { it.name.lowercase().contains(q) }
            if (!matchesQuery) return@filter false
            when (activeFilter) {
                LibraryFilter.ALL -> true
                LibraryFilter.MISSING -> uiState.missingEpisodesMap[folder.folderUri.toString()].orEmpty().isNotEmpty()
                LibraryFilter.UNWATCHED -> folder.episodes.any {
                    LibraryStatsCalculator.buildWatchedKey(folder.name, it.name) !in uiState.watchedKeys
                }
                LibraryFilter.SUB -> folder.episodes.any { ep ->
                    val ext = ep.name.substringAfterLast('.', "").lowercase()
                    ext in AnimeFilenameParser.SUBTITLE_EXTENSIONS || subRegex.containsMatchIn(ep.name)
                }
                LibraryFilter.DUB -> folder.episodes.any { ep -> dubRegex.containsMatchIn(ep.name) }
            }
        }
        when (activeSort) {
            LibrarySort.NAME -> filtered.sortedBy { it.name.lowercase() }
            LibrarySort.LARGEST -> filtered.sortedByDescending { it.totalSizeBytes }
            LibrarySort.MOST_FILES -> filtered.sortedByDescending { it.episodeCount }
        }
    }

    val customConfig = LocalCustomizationConfig.current
    val isCompact = customConfig.libraryDensity == LibraryDensity.COMPACT
    val itemSpacing = if (isCompact) 8.dp else 12.dp

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(itemSpacing)
        ) {
            item(key = "header") {
                val headerContainerColor = if (customConfig.hasWallpaper) {
                    customConfig.solidSurfaceLow.copy(alpha = 0.88f)
                } else {
                    androidx.compose.ui.graphics.Color.Transparent
                }
                Surface(
                    color = headerContainerColor,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (customConfig.hasWallpaper) 12.dp else 0.dp,
                            vertical = if (customConfig.hasWallpaper) 8.dp else 0.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedTab == 0) "Anime Library" else "Custom Rules",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (selectedTab == 0) {
                                if (uiState.hasDestAccess) uiState.settings.destLabel else "No folder linked yet"
                            } else {
                                "Aliases, ignore patterns & per-series rules"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selectedTab == 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenTrash,
                                modifier = Modifier.testTag("library_open_trash_button")
                            ) {
                                if (uiState.trashItems.isNotEmpty()) {
                                    BadgedBox(badge = { Badge { Text("${uiState.trashItems.size}") } }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteSweep,
                                            contentDescription = stringResource(R.string.cd_open_trash),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteSweep,
                                        contentDescription = stringResource(R.string.cd_open_trash),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onOpenVault,
                                modifier = Modifier.testTag("library_open_vault_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = stringResource(R.string.cd_open_vault),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (uiState.hasDestAccess) {
                                var showHeaderMenu by remember { mutableStateOf(false) }
                                IconButton(
                                    onClick = {
                                        multiSelectMode = !multiSelectMode
                                        if (!multiSelectMode) selectedEpisodeUris = emptySet()
                                    },
                                    modifier = Modifier.testTag("library_multiselect_button")
                                ) {
                                    Icon(
                                        imageVector = if (multiSelectMode) Icons.Filled.Close else Icons.Filled.Checklist,
                                        contentDescription = stringResource(R.string.cd_toggle_multiselect),
                                        tint = if (multiSelectMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { showHeaderMenu = true },
                                        modifier = Modifier.testTag("library_more_actions_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.MoreVert,
                                            contentDescription = "More library actions",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showHeaderMenu,
                                        onDismissRequest = { showHeaderMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.stats_title)) },
                                            leadingIcon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                                            enabled = uiState.libraryStats != null,
                                            onClick = {
                                                showHeaderMenu = false
                                                showStatsSheet = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.batch_rename_title)) },
                                            leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                                            enabled = uiState.libraryFolders.isNotEmpty() && !uiState.isBatchRenaming,
                                            onClick = {
                                                showHeaderMenu = false
                                                onPrepareBatchRename()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (customConfig.libraryViewMode == LibraryViewMode.LIST) {
                                                        "Poster grid view"
                                                    } else {
                                                        "List view"
                                                    }
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    if (customConfig.libraryViewMode == LibraryViewMode.LIST) {
                                                        Icons.Filled.GridView
                                                    } else {
                                                        Icons.Filled.ViewAgenda
                                                    },
                                                    contentDescription = null
                                                )
                                            },
                                            onClick = {
                                                showHeaderMenu = false
                                                val next = if (customConfig.libraryViewMode == LibraryViewMode.LIST) {
                                                    LibraryViewMode.GRID
                                                } else {
                                                    LibraryViewMode.LIST
                                                }
                                                onSetLibraryViewMode(next)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Refresh library") },
                                            leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                                            enabled = !uiState.isScanningLibrary,
                                            onClick = {
                                                showHeaderMenu = false
                                                onRefreshLibrary()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }

            item(key = "segment") {
                val segColors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.96f),
                    inactiveContainerColor = if (customConfig.hasWallpaper) {
                        customConfig.solidSurface.copy(alpha = 0.90f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        colors = segColors,
                        modifier = Modifier.testTag("segment_library")
                    ) {
                        Text("Series (${uiState.libraryFolders.size})")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        colors = segColors,
                        modifier = Modifier.testTag("segment_rules")
                    ) {
                        val ruleCount = uiState.aliasRules.size + uiState.ignoreRules.size + uiState.seriesRules.size
                        Text("Rules ($ruleCount)")
                    }
                }
            }

            if (selectedTab == 0) {
                uiState.lastPlayedTarget?.let { target ->
                    item(key = "resume_playback_card") {
                        val progress = if (target.position.durationMs > 0L) {
                            (target.position.positionMs.toFloat() / target.position.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val remainingText = formatRemainingTime((target.position.durationMs - target.position.positionMs).coerceAtLeast(0L))
                        Surface(
                            color = if (customConfig.hasWallpaper) {
                                customConfig.solidSurface.copy(alpha = 0.94f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.2.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                    MaterialTheme.shapes.medium
                                )
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onPlayInApp(target.seriesName, target.folder, target.episode) }
                                .testTag("resume_playback_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onOpenAnimeDetails(target.seriesName) }
                                ) {
                                    AnimePosterThumbnail(
                                        imageUrl = uiState.posterForTitle(target.seriesName),
                                        contentDescription = "${target.seriesName} cover art",
                                        width = 44.dp,
                                        height = 60.dp
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.resume_playback_title),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = target.seriesName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = target.episode.name,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .basicMarquee()
                                    )
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .padding(top = 2.dp)
                                    )
                                    Text(
                                        text = remainingText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Button(
                                    onClick = { onPlayInApp(target.seriesName, target.folder, target.episode) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("resume_playback_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.resume_playback_action))
                                }
                            }
                        }
                    }
                }
                if (!uiState.hasDestAccess) {
                    item(key = "no_dest") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Connect your Anime folder",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Once linked, AnimeSort scans existing series folders to avoid duplicates and lets you track and watch episodes here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onPickDest,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(stringResource(R.string.action_pick_dest))
                                }
                            }
                        }
                    }
                } else if (uiState.isScanningLibrary) {
                    item(key = "lib_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                } else if (uiState.libraryFolders.isEmpty()) {
                    item(key = "lib_empty") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Your library is empty",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Sort episodes from your Downloads tab and series folders will appear here automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    if (uiState.folderMergeSuggestions.isNotEmpty()) {
                        items(
                            items = uiState.folderMergeSuggestions,
                            key = { "merge_${it.pairKey}" }
                        ) { suggestion ->
                            FolderMergePromptCard(
                                suggestion = suggestion,
                                onMerge = { onMergeFolders(suggestion) },
                                onDismiss = { onDismissMerge(suggestion.pairKey) }
                            )
                        }
                    }

                    item(key = "library_search") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search series or episodes…") },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.testTag("clear_library_search_button")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = if (customConfig.hasWallpaper) {
                                    customConfig.solidSurface.copy(alpha = 0.92f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                focusedContainerColor = if (customConfig.hasWallpaper) {
                                    customConfig.solidSurfaceHigh.copy(alpha = 0.96f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("library_search_input")
                        )
                    }

                    item(key = "library_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(LibraryFilter.entries) { filter ->
                                    val labelText = when (filter) {
                                        LibraryFilter.ALL -> "All (${uiState.libraryFolders.size})"
                                        LibraryFilter.MISSING -> "Missing (${uiState.seriesWithMissingCount})"
                                        else -> filter.label
                                    }
                                    FilterChip(
                                        selected = activeFilter == filter,
                                        onClick = { activeFilter = filter },
                                        label = { Text(labelText) },
                                        leadingIcon = if (filter == LibraryFilter.MISSING && uiState.seriesWithMissingCount > 0) {
                                            {
                                                Icon(
                                                    Icons.Filled.WarningAmber,
                                                    contentDescription = null,
                                                    tint = AmberWarning,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = if (filter == LibraryFilter.MISSING) {
                                            FilterChipDefaults.filterChipColors(
                                                containerColor = customConfig.solidSurface.copy(alpha = 0.90f),
                                                selectedContainerColor = AmberWarning.copy(alpha = 0.28f),
                                                selectedLabelColor = AmberWarning
                                            )
                                        } else {
                                            FilterChipDefaults.filterChipColors(
                                                containerColor = customConfig.solidSurface.copy(alpha = 0.90f),
                                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.96f)
                                            )
                                        },
                                        modifier = Modifier.testTag("lib_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item(key = "sort_label") {
                                    Surface(
                                        color = if (customConfig.hasWallpaper) customConfig.solidSurfaceLow.copy(alpha = 0.85f)
                                        else androidx.compose.ui.graphics.Color.Transparent,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Sort:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                items(LibrarySort.entries) { sort ->
                                    FilterChip(
                                        selected = activeSort == sort,
                                        onClick = { activeSort = sort },
                                        label = { Text(sort.label) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = customConfig.solidSurface.copy(alpha = 0.90f),
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.96f),
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        modifier = Modifier.testTag("lib_sort_${sort.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    if (displayedFolders.isEmpty()) {
                        item(key = "lib_no_matches") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "No series match your search or filter",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    TextButton(
                                        onClick = {
                                            searchQuery = ""
                                            activeFilter = LibraryFilter.ALL
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Reset filters")
                                    }
                                }
                            }
                        }
                    } else if (customConfig.libraryViewMode == LibraryViewMode.GRID) {
                        val rows = displayedFolders.chunked(2)
                        items(rows, key = { row -> row.joinToString("_") { it.folderUri.toString() } }) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { folder ->
                                    val gaps = uiState.missingEpisodesMap[folder.folderUri.toString()].orEmpty()
                                    val totalMissing = gaps.sumOf { it.missingEpisodes.size }
                                    val watchedCount = folder.episodes.count { ep ->
                                        LibraryStatsCalculator.buildWatchedKey(folder.name, ep.name) in uiState.watchedKeys
                                    }
                                    val nextEp = folder.episodes.firstOrNull { ep ->
                                        val ext = ep.name.substringAfterLast('.', "").lowercase()
                                        ext in AnimeFilenameParser.VIDEO_EXTENSIONS &&
                                            LibraryStatsCalculator.buildWatchedKey(folder.name, ep.name) !in uiState.watchedKeys
                                    } ?: folder.episodes.firstOrNull { ep ->
                                        ep.name.substringAfterLast('.', "").lowercase() in AnimeFilenameParser.VIDEO_EXTENSIONS
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(
                                                1.dp,
                                                if (totalMissing > 0) AmberWarning.copy(alpha = 0.5f)
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                                MaterialTheme.shapes.medium
                                            )
                                            .clickable {
                                                if (nextEp != null) {
                                                    onPlayInApp(folder.name, folder, nextEp)
                                                } else {
                                                    onSetLibraryViewMode(LibraryViewMode.LIST)
                                                    expandedFolder = folder.folderUri.toString()
                                                }
                                            }
                                            .testTag("lib_grid_card_${folder.name}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(if (isCompact) 8.dp else 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 7.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onOpenAnimeDetails(folder.name) }
                                                    .testTag("grid_poster_details_${folder.name.hashCode()}")
                                            ) {
                                                AnimePosterThumbnail(
                                                    imageUrl = uiState.posterForTitle(folder.name),
                                                    contentDescription = stringResource(R.string.cd_open_anime_details),
                                                    width = 160.dp,
                                                    height = if (isCompact) 140.dp else 168.dp,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            Text(
                                                text = folder.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append("${folder.episodeCount} ep${if (folder.episodeCount == 1) "" else "s"}")
                                                    if (watchedCount > 0) append(" • $watchedCount watched")
                                                    if (totalMissing > 0) append(" • $totalMissing gap")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (totalMissing > 0) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(displayedFolders, key = { it.folderUri.toString() }) { folder ->
                            val gaps = uiState.missingEpisodesMap[folder.folderUri.toString()].orEmpty()
                            val existingRule = seriesRuleByKey[AnimeAliasDictionary.normalizeKey(folder.name)]
                            LibrarySeriesCard(
                                folder = folder,
                                missingReports = gaps,
                                watchedKeys = uiState.watchedKeys,
                                playbackPositions = uiState.playbackPositions,
                                hasCustomRule = existingRule != null,
                                posterUrl = uiState.posterForTitle(folder.name),
                                expanded = expandedFolder == folder.folderUri.toString(),
                                onToggle = {
                                    val key = folder.folderUri.toString()
                                    expandedFolder = if (expandedFolder == key) null else key
                                },
                                onEditRule = { editingRuleSeries = folder.name to existingRule },
                                onToggleWatched = { ep -> onToggleWatched(folder.name, ep.name) },
                                onPlayEpisode = { ep ->
                                    val ext = ep.name.substringAfterLast('.', "").lowercase()
                                    if (ext in AnimeFilenameParser.VIDEO_EXTENSIONS) {
                                        onPlayInApp(folder.name, folder, ep)
                                    } else {
                                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(ep.uri, ep.mimeType)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        val chooser = Intent.createChooser(viewIntent, "Open with…")
                                        runCatching { context.startActivity(chooser) }.onFailure {
                                            onOpenEpisodeError("No app found to open ${ep.name}")
                                        }
                                    }
                                },
                                onOpenEpisodeExternally = { ep ->
                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(ep.uri, ep.mimeType)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    val chooser = Intent.createChooser(viewIntent, "Open with…")
                                    runCatching { context.startActivity(chooser) }.onFailure {
                                        onOpenEpisodeError("No video player app found to open ${ep.name}")
                                    }
                                },
                                multiSelectMode = multiSelectMode,
                                selectedEpisodeUris = selectedEpisodeUris,
                                onToggleSelectEpisode = { ep ->
                                    val key = ep.uri.toString()
                                    selectedEpisodeUris = if (key in selectedEpisodeUris) {
                                        selectedEpisodeUris - key
                                    } else {
                                        selectedEpisodeUris + key
                                    }
                                },
                                onSelectAllInFolder = {
                                    val folderKeys = folder.episodes.map { it.uri.toString() }.toSet()
                                    selectedEpisodeUris = if (folderKeys.all { it in selectedEpisodeUris }) {
                                        selectedEpisodeUris - folderKeys
                                    } else {
                                        selectedEpisodeUris + folderKeys
                                    }
                                },
                                onOpenDetails = { onOpenAnimeDetails(folder.name) },
                                onDeleteEpisode = { ep ->
                                    confirmDeleteSelection = listOf(folder.name to ep)
                                },
                                onHideEpisode = { ep ->
                                    onHideEpisodesToVault(listOf(folder.name to ep))
                                },
                                onDeleteFolder = { confirmDeleteFolder = folder },
                                onHideFolder = {
                                    onHideEpisodesToVault(folder.episodes.map { folder.name to it })
                                }
                            )
                        }
                    }
                }
            } else {
                // Rules tab
                item(key = "series_rules_header") {
                    Text(
                        text = "Per-series rules (${uiState.seriesRules.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (uiState.seriesRules.isEmpty()) {
                    item(key = "series_rules_empty") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Tap the Tune icon on any series in your Library to pin custom rules like keeping the original title, forcing a season number, blocking a release group, or enabling silent auto-sort.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(uiState.seriesRules, key = { "series_rule_${it.seriesKey}" }) { rule ->
                        SeriesRuleSummaryCard(
                            rule = rule,
                            onEdit = { editingRuleSeries = rule.seriesName to rule },
                            onDelete = { onDeleteSeriesRule(rule.seriesKey) }
                        )
                    }
                }

                item(key = "alias_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Series alias rules",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedButton(
                            onClick = { showAddAliasDialog = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_alias_rule_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Alias")
                        }
                    }
                }

                if (uiState.aliasRules.isEmpty()) {
                    item(key = "alias_empty") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Built-in romaji/English aliases are already active (e.g. Shingeki no Kyojin → Attack on Titan, Sousou no Frieren → Frieren). Add custom rules anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(uiState.aliasRules, key = { "alias_${it.id}" }) { rule ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Rule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rule.pattern,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "→ ${rule.canonicalTitle}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteAlias(rule.id) },
                                    modifier = Modifier.testTag("delete_alias_${rule.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.cd_delete_rule),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "ignore_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Ignore patterns",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedButton(
                            onClick = { showAddIgnoreDialog = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_ignore_rule_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ignore")
                        }
                    }
                }

                if (uiState.ignoreRules.isEmpty()) {
                    item(key = "ignore_empty") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Partial downloads (.part, .crdownload, .tmp) and sample clips are skipped automatically. Add keywords like \"NCOP\" or \"Trailer\" to skip them too.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(uiState.ignoreRules, key = { "ignore_${it.id}" }) { rule ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = rule.pattern,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteIgnore(rule.id) },
                                    modifier = Modifier.testTag("delete_ignore_${rule.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.cd_delete_rule),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedTab == 0 && multiSelectMode) {
            val selectedPairs = resolveSelectedPairs()
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        RoundedCornerShape(18.dp)
                    )
                    .testTag("library_multiselect_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            multiSelectMode = false
                            selectedEpisodeUris = emptySet()
                        },
                        modifier = Modifier.testTag("library_multiselect_cancel")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                    }
                    Text(
                        text = "${selectedPairs.size} selected",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            onHideEpisodesToVault(selectedPairs)
                            multiSelectMode = false
                            selectedEpisodeUris = emptySet()
                        },
                        enabled = selectedPairs.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("library_multiselect_hide")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.vault_hide_action))
                    }
                    Button(
                        onClick = { confirmDeleteSelection = selectedPairs },
                        enabled = selectedPairs.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("library_multiselect_delete")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Trash")
                    }
                }
            }
        }

        if (selectedTab == 1) {
            FloatingActionButton(
                onClick = { showAddAliasDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("fab_add_rule")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add alias rule")
            }
        }
    }

    if (showStatsSheet && uiState.libraryStats != null) {
        LibraryStatsSheet(
            stats = uiState.libraryStats,
            onDismiss = { showStatsSheet = false }
        )
    }

    editingRuleSeries?.let { (seriesName, existingRule) ->
        SeriesRuleDialog(
            seriesName = seriesName,
            existingRule = existingRule,
            onSave = onSaveSeriesRule,
            onDelete = onDeleteSeriesRule,
            onDismiss = { editingRuleSeries = null }
        )
    }

    if (uiState.batchRenamePlan.isNotEmpty() || uiState.isBatchRenaming) {
        BatchRenameDialog(
            plan = uiState.batchRenamePlan,
            isRenaming = uiState.isBatchRenaming,
            progress = uiState.batchRenameProgress,
            onConfirm = onConfirmBatchRename,
            onDismiss = onDismissBatchRename
        )
    }

    confirmDeleteFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { confirmDeleteFolder = null },
            title = { Text("Move folder to Trash?") },
            text = {
                Text("\"${folder.name}\" (${folder.episodeCount} file${if (folder.episodeCount == 1) "" else "s"}) will move to Trash with a 24-hour countdown before permanent deletion.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteFolder = null
                        onDeleteFolderToTrash(folder)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_folder_button")
                ) {
                    Text("Move to Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteFolder = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    confirmDeleteSelection?.let { items ->
        AlertDialog(
            onDismissRequest = { confirmDeleteSelection = null },
            title = { Text("Move ${items.size} file${if (items.size == 1) "" else "s"} to Trash?") },
            text = {
                Text("Items stay in Trash for 1 day so you can restore them anytime before automatic deletion.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteSelection = null
                        onDeleteEpisodesToTrash(items)
                        multiSelectMode = false
                        selectedEpisodeUris = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_episodes_button")
                ) {
                    Text("Move to Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSelection = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddAliasDialog) {
        var pattern by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAliasDialog = false },
            title = { Text("New alias rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pattern,
                        onValueChange = { pattern = it },
                        label = { Text("Messy / romaji name") },
                        placeholder = { Text("e.g. SnK") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it },
                        label = { Text("Folder name") },
                        placeholder = { Text("e.g. Attack on Titan") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddAlias(pattern, target)
                        showAddAliasDialog = false
                    },
                    enabled = pattern.isNotBlank() && target.isNotBlank(),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Add Rule")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddAliasDialog = false },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }

    if (showAddIgnoreDialog) {
        var pattern by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddIgnoreDialog = false },
            title = { Text("New ignore pattern") },
            text = {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Skip files containing") },
                    placeholder = { Text("e.g. NCED, Trailer, Raw") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddIgnore(pattern)
                        showAddIgnoreDialog = false
                    },
                    enabled = pattern.isNotBlank(),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddIgnoreDialog = false },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesRuleSummaryCard(
    rule: SeriesRuleEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), MaterialTheme.shapes.medium)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = rule.seriesName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (rule.keepOriginalTitle) {
                        MetadataPill(
                            text = "Keep Title",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    rule.forcedSeason?.let { s ->
                        MetadataPill(
                            text = "Force S${s.toString().padStart(2, '0')}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    if (rule.autoSortSilently) {
                        MetadataPill(
                            text = "Silent Sort",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    if (rule.ignoredGroups.isNotBlank()) {
                        MetadataPill(
                            text = "Skip: ${rule.ignoredGroups}",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("edit_series_rule_${rule.seriesKey}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Edit series rule",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_series_rule_${rule.seriesKey}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.cd_delete_rule),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibrarySeriesCard(
    folder: LibrarySeriesFolder,
    missingReports: List<SeasonGapReport>,
    watchedKeys: Set<String>,
    playbackPositions: Map<String, PlaybackPositionEntity>,
    hasCustomRule: Boolean,
    posterUrl: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEditRule: () -> Unit,
    onToggleWatched: (LibraryEpisode) -> Unit,
    onPlayEpisode: (LibraryEpisode) -> Unit,
    onOpenEpisodeExternally: (LibraryEpisode) -> Unit,
    multiSelectMode: Boolean = false,
    selectedEpisodeUris: Set<String> = emptySet(),
    onToggleSelectEpisode: (LibraryEpisode) -> Unit = {},
    onSelectAllInFolder: () -> Unit = {},
    onOpenDetails: () -> Unit = {},
    onDeleteEpisode: (LibraryEpisode) -> Unit = {},
    onHideEpisode: (LibraryEpisode) -> Unit = {},
    onDeleteFolder: () -> Unit = {},
    onHideFolder: () -> Unit = {}
) {
    val totalMissing = missingReports.sumOf { it.missingEpisodes.size }
    val watchedCount = remember(folder.episodes, watchedKeys) {
        folder.episodes.count { ep ->
            LibraryStatsCalculator.buildWatchedKey(folder.name, ep.name) in watchedKeys
        }
    }
    val nextUpUri = remember(folder.episodes, watchedKeys) {
        folder.episodes.firstOrNull { ep ->
            val ext = ep.name.substringAfterLast('.', "").lowercase()
            ext in AnimeFilenameParser.VIDEO_EXTENSIONS &&
                LibraryStatsCalculator.buildWatchedKey(folder.name, ep.name) !in watchedKeys
        }?.uri
    }

    val customConfig = LocalCustomizationConfig.current
    val isCompact = customConfig.libraryDensity == LibraryDensity.COMPACT
    val cardShape = MaterialTheme.shapes.medium

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = cardShape,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (totalMissing > 0) AmberWarning.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                cardShape
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(
                        start = if (isCompact) 10.dp else 12.dp,
                        end = 6.dp,
                        top = if (isCompact) 6.dp else 10.dp,
                        bottom = if (isCompact) 6.dp else 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenDetails)
                        .testTag("series_poster_details_${folder.name.hashCode()}")
                ) {
                    AnimePosterThumbnail(
                        imageUrl = posterUrl,
                        contentDescription = stringResource(R.string.cd_open_anime_details),
                        width = if (isCompact) 38.dp else 46.dp,
                        height = if (isCompact) 52.dp else 64.dp
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MetadataPill(
                            text = "${folder.episodeCount} file${if (folder.episodeCount == 1) "" else "s"}",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (watchedCount > 0) {
                            MetadataPill(
                                text = "$watchedCount/${folder.episodeCount} watched",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (totalMissing > 0) {
                            MetadataPill(
                                text = "$totalMissing missing",
                                containerColor = AmberWarning.copy(alpha = 0.22f),
                                contentColor = AmberWarning
                            )
                        }
                        MetadataPill(text = formatBytes(folder.totalSizeBytes))
                        folder.seasonLabels.take(2).forEach { MetadataPill(text = it) }
                    }
                }
                IconButton(
                    onClick = onOpenDetails,
                    modifier = Modifier.testTag("series_info_button_${folder.name.hashCode()}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = stringResource(R.string.cd_open_anime_details),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onEditRule,
                    modifier = Modifier.testTag("series_rule_button_${folder.name.hashCode()}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = stringResource(R.string.cd_series_rule),
                        tint = if (hasCustomRule) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (missingReports.isNotEmpty()) {
                        Surface(
                            color = AmberWarning.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AmberWarning.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.WarningAmber,
                                        contentDescription = null,
                                        tint = AmberWarning,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Missing episodes detected",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AmberWarning
                                    )
                                }
                                missingReports.forEach { report ->
                                    Text(
                                        text = "${report.seasonLabel}: missing ${report.missingRangesText}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    if (folder.episodes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (multiSelectMode) {
                                TextButton(
                                    onClick = onSelectAllInFolder,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Toggle Folder")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onHideFolder,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("hide_folder_${folder.name.hashCode()}")
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Hide Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onDeleteFolder,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("delete_folder_${folder.name.hashCode()}")
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    folder.episodes.forEach { ep ->
                        val epKey = LibraryStatsCalculator.buildWatchedKey(folder.name, ep.name)
                        val isWatched = epKey in watchedKeys
                        val savedPos = playbackPositions[epKey]
                        val isVideo = ep.name.substringAfterLast('.', "").lowercase() in AnimeFilenameParser.VIDEO_EXTENSIONS
                        val isSelected = ep.uri.toString() in selectedEpisodeUris
                        var showEpMenu by remember(ep.uri) { mutableStateOf(false) }
                        val showResumeBar = !isWatched && isVideo && savedPos != null &&
                            savedPos.durationMs > 0L && savedPos.positionMs >= 3_000L
                        val resumeProgress = if (showResumeBar && savedPos != null) {
                            (savedPos.positionMs.toFloat() / savedPos.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val isNextUp = nextUpUri != null && ep.uri == nextUpUri && watchedCount > 0
                        Surface(
                            color = if (isNextUp) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isNextUp) 1.dp else 0.dp,
                                    color = if (isNextUp) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (multiSelectMode) onToggleSelectEpisode(ep) else onPlayEpisode(ep)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (multiSelectMode) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { onToggleSelectEpisode(ep) },
                                        modifier = Modifier.testTag("select_ep_${ep.name.hashCode()}")
                                    )
                                } else {
                                    IconButton(
                                        onClick = { onToggleWatched(ep) },
                                        modifier = Modifier.testTag("toggle_watched_${ep.name.hashCode()}")
                                    ) {
                                        Icon(
                                            imageVector = if (isWatched) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                                            contentDescription = stringResource(R.string.cd_toggle_watched),
                                            tint = if (isWatched) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isNextUp) {
                                            MetadataPill(
                                                text = stringResource(R.string.next_up_badge),
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                        Text(
                                            text = ep.name,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                            color = if (isWatched) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            modifier = Modifier
                                                .weight(1f)
                                                .basicMarquee()
                                        )
                                    }
                                    val remainingText = if (showResumeBar && savedPos != null) {
                                        formatRemainingTime((savedPos.durationMs - savedPos.positionMs).coerceAtLeast(0L))
                                    } else null
                                    val meta = listOfNotNull(
                                        ep.subfolderName.takeIf { it.isNotBlank() },
                                        formatBytes(ep.sizeBytes),
                                        remainingText
                                    ).joinToString(" • ")
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (remainingText != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (showResumeBar) {
                                        LinearProgressIndicator(
                                            progress = { resumeProgress },
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 2.dp, end = 4.dp)
                                                .height(3.dp)
                                        )
                                    }
                                }
                                if (!multiSelectMode) {
                                    Box {
                                        IconButton(
                                            onClick = { showEpMenu = true },
                                            modifier = Modifier.testTag("ep_menu_${ep.name.hashCode()}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MoreVert,
                                                contentDescription = "Episode actions",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showEpMenu,
                                            onDismissRequest = { showEpMenu = false }
                                        ) {
                                            if (isVideo) {
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.player_open_external)) },
                                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
                                                    onClick = {
                                                        showEpMenu = false
                                                        onOpenEpisodeExternally(ep)
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Hide to Vault") },
                                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                                onClick = {
                                                    showEpMenu = false
                                                    onHideEpisode(ep)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Move to Trash", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    showEpMenu = false
                                                    onDeleteEpisode(ep)
                                                }
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onPlayEpisode(ep) },
                                        modifier = Modifier.testTag("open_episode_${ep.name.hashCode()}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(R.string.cd_open_with_player),
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (folder.episodes.isEmpty()) {
                        Text(
                            text = "No episode files inside this folder yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderMergePromptCard(
    suggestion: FolderMergeSuggestion,
    onMerge: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                RoundedCornerShape(16.dp)
            )
            .testTag("folder_merge_prompt_${suggestion.pairKey.hashCode()}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MergeType,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Same anime in 2 folders",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = suggestion.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Text(
                text = "Move ${suggestion.sourceFolder.episodeCount} file${if (suggestion.sourceFolder.episodeCount == 1) "" else "s"} from \"${suggestion.sourceFolder.name}\" into \"${suggestion.targetFolder.name}\" (${suggestion.targetFolder.episodeCount} files)?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("merge_dismiss_${suggestion.pairKey.hashCode()}")
                ) {
                    Text("Not Now")
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = onMerge,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("merge_confirm_${suggestion.pairKey.hashCode()}")
                ) {
                    Text(stringResource(R.string.merge_folders_action))
                }
            }
        }
    }
}

private fun formatRemainingTime(remainingMs: Long): String {
    val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m left"
        minutes > 0L -> "${minutes}m left"
        else -> "${seconds}s left"
    }
}
