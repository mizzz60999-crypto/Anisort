package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.IntentCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.SafFileManager
import java.io.File
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AppContainer
import com.example.data.LibraryEpisode
import com.example.parser.AnimeFilenameParser
import com.example.ui.AnimeSortViewModel
import com.example.ui.components.AnimeDetailsSheet
import com.example.ui.screens.AnimePlayerScreen
import com.example.ui.screens.AutoWatchScreen
import com.example.ui.screens.HistorySettingsScreen
import com.example.ui.screens.LibraryRulesScreen
import com.example.ui.screens.ParserLabScreen
import com.example.ui.screens.PlayerLaunchRequest
import com.example.ui.screens.SortScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AnimeSortTheme
import com.example.watch.AutoWatchNotifications

const val ROUTE_SORT = "sort"
const val ROUTE_AUTO = "auto"
const val ROUTE_PARSER = "parser"
const val ROUTE_LIBRARY = "library"
const val ROUTE_HISTORY = "history"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val destinations = listOf(
    NavDestinationItem(
        route = ROUTE_SORT,
        labelRes = R.string.nav_inbox,
        selectedIcon = Icons.AutoMirrored.Filled.DriveFileMove,
        unselectedIcon = Icons.AutoMirrored.Outlined.DriveFileMove
    ),
    NavDestinationItem(
        route = ROUTE_AUTO,
        labelRes = R.string.nav_auto,
        selectedIcon = Icons.Filled.AutoMode,
        unselectedIcon = Icons.Outlined.AutoMode
    ),
    NavDestinationItem(
        route = ROUTE_PARSER,
        labelRes = R.string.nav_parser,
        selectedIcon = Icons.Filled.Science,
        unselectedIcon = Icons.Outlined.Science
    ),
    NavDestinationItem(
        route = ROUTE_LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Filled.FolderCopy,
        unselectedIcon = Icons.Outlined.FolderCopy
    ),
    NavDestinationItem(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History
    )
)

class MainActivity : ComponentActivity() {
    private val notificationRouteState = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val sharedUrisState = androidx.compose.runtime.mutableStateOf<List<Uri>>(emptyList())
    private val startupRouteState = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AutoWatchNotifications.ensureChannels(applicationContext)
        val appContainer = AppContainer(applicationContext)
        val factory = AnimeSortViewModel.Factory(appContainer.repository)
        handleIncomingIntent(intent)
        if (savedInstanceState == null && notificationRouteState.value == null && sharedUrisState.value.isEmpty()) {
            lifecycleScope.launch {
                val savedRoute = appContainer.repository.settingsFlow.first().startupTab.route
                if (notificationRouteState.value == null && sharedUrisState.value.isEmpty()) {
                    startupRouteState.value = savedRoute
                }
            }
        }

        setContent {
            val viewModel: AnimeSortViewModel = viewModel(factory = factory)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val pendingRoute by notificationRouteState
            val pendingSharedUris by sharedUrisState
            val resolvedStartupRoute by startupRouteState

            val hasWallpaper = remember(uiState.settings.wallpaperPath, uiState.settings.wallpaperUpdatedAt) {
                !uiState.settings.wallpaperPath.isNullOrBlank() && File(uiState.settings.wallpaperPath).exists()
            }

            AnimeSortTheme(
                themeMode = uiState.settings.themeMode,
                accentPreset = uiState.settings.accentPreset,
                oledPureBlack = uiState.settings.oledPureBlack,
                cardOpacity = uiState.settings.cardOpacity,
                cardCornerRadiusDp = uiState.settings.cardCornerRadiusDp,
                libraryDensity = uiState.settings.libraryDensity,
                libraryViewMode = uiState.settings.libraryViewMode,
                uiFontStyle = uiState.settings.uiFontStyle,
                wallpaperPalette = uiState.wallpaperPalette,
                hasWallpaper = hasWallpaper,
                wallpaperMatchColors = uiState.settings.wallpaperMatchColors
            ) {
                AnimeSortApp(
                    viewModel = viewModel,
                    uiState = uiState,
                    hasWallpaper = hasWallpaper,
                    initialRoute = pendingRoute,
                    onInitialRouteConsumed = { notificationRouteState.value = null },
                    startupRoute = resolvedStartupRoute,
                    onStartupRouteConsumed = { startupRouteState.value = null },
                    sharedUris = pendingSharedUris,
                    onSharedUrisConsumed = { sharedUrisState.value = emptyList() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        intent.getStringExtra(AutoWatchNotifications.EXTRA_OPEN_ROUTE)?.let {
            notificationRouteState.value = it
        }
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uris = linkedSetOf<Uri>()
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { uris += it }
                intent.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let { uris += it }
                }
                if (uris.isEmpty()) {
                    intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.let { raw ->
                        if (raw.startsWith("content://") || raw.startsWith("file://")) {
                            runCatching { Uri.parse(raw) }.getOrNull()?.let { uris += it }
                        }
                    }
                }
                if (uris.isNotEmpty()) {
                    sharedUrisState.value = uris.toList()
                    notificationRouteState.value = ROUTE_SORT
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = linkedSetOf<Uri>()
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let {
                    uris.addAll(it)
                }
                intent.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let { uris += it }
                }
                if (uris.isNotEmpty()) {
                    sharedUrisState.value = uris.toList()
                    notificationRouteState.value = ROUTE_SORT
                }
            }
        }
    }
}

@Composable
private fun AnimeSortApp(
    viewModel: AnimeSortViewModel,
    uiState: com.example.ui.MainUiState,
    hasWallpaper: Boolean = false,
    initialRoute: String? = null,
    onInitialRouteConsumed: () -> Unit = {},
    startupRoute: String? = null,
    onStartupRouteConsumed: () -> Unit = {},
    sharedUris: List<Uri> = emptyList(),
    onSharedUrisConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_SORT
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var activePlayerRequest by remember { mutableStateOf<PlayerLaunchRequest?>(null) }
    var activeVaultTempFile by remember { mutableStateOf<File?>(null) }
    var showTrashScreen by remember { mutableStateOf(false) }
    var showVaultScreen by remember { mutableStateOf(false) }
    val promptVaultSetup by viewModel.promptVaultSetup.collectAsStateWithLifecycle()

    LaunchedEffect(promptVaultSetup) {
        if (promptVaultSetup) {
            showVaultScreen = true
        }
    }

    val sourcePickerLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentTreeAt()
    ) { uri ->
        uri?.let { viewModel.onSourceFolderPicked(it) }
    }

    val sourceFilesLauncher = rememberLauncherForActivityResult(
        contract = PickMultipleAnimeFiles()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.onSourceFilesPicked(uris)
    }

    val lastSourceInitial = SafFileManager.initialUriFromSaved(
        uiState.settings.lastPickedSourceUri ?: uiState.settings.sourceTreeUri,
        SafFileManager.downloadsInitialUri()
    )
    val lastBatchInitial = SafFileManager.initialUriFromSaved(
        uiState.settings.lastPickedBatchUri ?: uiState.settings.lastPickedSourceUri ?: uiState.settings.sourceTreeUri,
        SafFileManager.downloadsInitialUri()
    )
    val lastDestInitial = SafFileManager.initialUriFromSaved(
        uiState.settings.lastPickedDestUri ?: uiState.settings.destTreeUri,
        SafFileManager.storageRootInitialUri()
    )

    val batchFolderLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentTreeAt()
    ) { uri ->
        uri?.let { viewModel.onBatchFolderPicked(it) }
    }

    val destPickerLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentTreeAt()
    ) { uri ->
        uri?.let { viewModel.onDestFolderPicked(it) }
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.onWallpaperPicked(it) }
    }

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.onZipFilePicked(it) }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportBackup(it) }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importBackup(it) }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.undoClearEvents.collect { count ->
            val res = snackbarHostState.showSnackbar(
                message = "Cleared $count file${if (count == 1) "" else "s"} from queue",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                viewModel.restoreLastClearedInbox()
            }
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(startupRoute) {
        if (startupRoute != null && initialRoute == null && sharedUris.isEmpty()) {
            if (startupRoute != ROUTE_SORT && destinations.any { it.route == startupRoute }) {
                navigateTo(startupRoute)
            }
            onStartupRouteConsumed()
        }
    }

    LaunchedEffect(initialRoute) {
        if (initialRoute != null && destinations.any { it.route == initialRoute }) {
            onStartupRouteConsumed()
            navigateTo(initialRoute)
            onInitialRouteConsumed()
        }
    }

    LaunchedEffect(sharedUris) {
        if (sharedUris.isNotEmpty()) {
            viewModel.onSharedFilesReceived(sharedUris)
            navigateTo(ROUTE_SORT)
            onSharedUrisConsumed()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (hasWallpaper && !uiState.settings.wallpaperPath.isNullOrBlank()) {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && uiState.settings.wallpaperBlurDp > 0.5f) {
                Modifier.blur(uiState.settings.wallpaperBlurDp.dp)
            } else {
                Modifier
            }
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(uiState.settings.wallpaperPath))
                    .memoryCacheKey("${uiState.settings.wallpaperPath}_${uiState.settings.wallpaperUpdatedAt}")
                    .diskCacheKey("${uiState.settings.wallpaperPath}_${uiState.settings.wallpaperUpdatedAt}")
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier)
            )
            val scrimColor = when {
                uiState.settings.themeMode == com.example.data.ThemeMode.LIGHT -> Color.White
                uiState.settings.oledPureBlack -> Color.Black
                else -> Color(0xFF0A0D14)
            }
            val dim = uiState.settings.wallpaperDimAlpha.coerceIn(0.15f, 0.90f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                scrimColor.copy(alpha = (dim * 0.85f).coerceIn(0.1f, 0.95f)),
                                scrimColor.copy(alpha = dim),
                                scrimColor.copy(alpha = (dim * 1.1f).coerceIn(0.15f, 0.95f))
                            )
                        )
                    )
            )
        }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = if (hasWallpaper) Color.Transparent else MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(
                                alpha = if (hasWallpaper) 0.88f else 1f
                            ),
                            tonalElevation = 0.dp
                        ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val badgeCount = when (dest.route) {
                                ROUTE_SORT -> uiState.reviewCount
                                ROUTE_AUTO -> uiState.pendingWatchCount
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    if (badgeCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$badgeCount") } }) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(
                            alpha = if (hasWallpaper) 0.88f else 1f
                        )
                    ) {
                        Spacer(Modifier.weight(0.5f))
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val badgeCount = when (dest.route) {
                                ROUTE_SORT -> uiState.reviewCount
                                ROUTE_AUTO -> uiState.pendingWatchCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    if (badgeCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$badgeCount") } }) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_SORT
                    ) {
                        composable(ROUTE_SORT) {
                            SortScreen(
                                uiState = uiState,
                                onPickSource = { sourcePickerLauncher.launch(lastSourceInitial) },
                                onPickSourceFiles = { sourceFilesLauncher.launch(lastSourceInitial) },
                                onPickBatchFolder = { batchFolderLauncher.launch(lastBatchInitial) },
                                onPickDest = { destPickerLauncher.launch(lastDestInitial) },
                                onRescan = viewModel::scanInbox,
                                onFilterChange = viewModel::setFilter,
                                onToggleSelect = viewModel::toggleSelection,
                                onSelectAllVisible = viewModel::setAllVisibleSelected,
                                onRemoveItem = viewModel::removeInboxItem,
                                onClearQueue = viewModel::clearInbox,
                                onEditParsed = viewModel::updateParsedItem,
                                onSortSelected = { actions -> viewModel.sortSelectedFiles(actions) },
                                onOpenParserLab = { navigateTo(ROUTE_PARSER) },
                                onExtractZip = {
                                    zipPickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed"))
                                },
                                onOpenAnimeDetails = { title -> viewModel.openAnimeDetails(title) }
                            )
                        }
                        composable(ROUTE_AUTO) {
                            AutoWatchScreen(
                                uiState = uiState,
                                onPickSource = { sourcePickerLauncher.launch(lastSourceInitial) },
                                onResetSourceFolder = viewModel::resetSourceFolder,
                                onPickDest = { destPickerLauncher.launch(lastDestInitial) },
                                onToggleEnabled = viewModel::setAutoWatchEnabled,
                                onSelectMode = viewModel::setAutoWatchMode,
                                onSelectInterval = viewModel::setAutoWatchIntervalMinutes,
                                onSetAutoStopTimer = viewModel::setAutoWatchTimerMinutes,
                                onScanNow = viewModel::triggerAutoWatchScanNow,
                                onSortAllPending = { viewModel.sortPendingWatchNow() },
                                onSortOnePending = { uri -> viewModel.sortPendingWatchNow(uri) },
                                onDismissOnePending = viewModel::dismissPendingWatchItem,
                                onDismissAllPending = viewModel::dismissAllPendingWatch,
                                onSendToSortQueue = {
                                    viewModel.sendPendingWatchToSortQueue { navigateTo(ROUTE_SORT) }
                                },
                                onResetWatchHistory = viewModel::resetPendingWatchHistory
                            )
                        }
                        composable(ROUTE_PARSER) {
                            ParserLabScreen(
                                uiState = uiState,
                                onInputChange = viewModel::updateParserInput,
                                onLookupMal = { viewModel.lookupParserOnMal(forceRefresh = true) },
                                onSaveAliasRule = viewModel::addAliasRule
                            )
                        }
                        composable(ROUTE_LIBRARY) {
                            LibraryRulesScreen(
                                uiState = uiState,
                                onPickDest = { destPickerLauncher.launch(lastDestInitial) },
                                onRefreshLibrary = viewModel::scanLibrary,
                                onMergeFolders = viewModel::mergeDuplicateFolders,
                                onDismissMerge = viewModel::dismissFolderMerge,
                                onAddAlias = viewModel::addAliasRule,
                                onDeleteAlias = viewModel::deleteAliasRule,
                                onAddIgnore = viewModel::addIgnoreRule,
                                onDeleteIgnore = viewModel::deleteIgnoreRule,
                                onToggleWatched = viewModel::toggleEpisodeWatched,
                                onSaveSeriesRule = viewModel::saveSeriesRule,
                                onDeleteSeriesRule = viewModel::deleteSeriesRule,
                                onPrepareBatchRename = viewModel::prepareBatchRename,
                                onConfirmBatchRename = viewModel::executeBatchRename,
                                onDismissBatchRename = viewModel::dismissBatchRename,
                                onPlayInApp = { seriesName, folder, ep ->
                                    val videoPlaylist = folder.episodes.filter { candidate ->
                                        candidate.name.substringAfterLast('.', "").lowercase() in AnimeFilenameParser.VIDEO_EXTENSIONS
                                    }
                                    if (videoPlaylist.isNotEmpty()) {
                                        val startIdx = videoPlaylist.indexOfFirst { it.uri == ep.uri }.coerceAtLeast(0)
                                        activePlayerRequest = PlayerLaunchRequest(
                                            seriesName = seriesName,
                                            playlist = videoPlaylist,
                                            startIndex = startIdx,
                                            allFolderFiles = folder.episodes
                                        )
                                    }
                                },
                                onSetLibraryViewMode = viewModel::setLibraryViewMode,
                                onOpenEpisodeError = { msg -> viewModel.emitToast(msg) },
                                onOpenTrash = { showTrashScreen = true },
                                onOpenVault = { showVaultScreen = true },
                                onOpenAnimeDetails = { title -> viewModel.openAnimeDetails(title) },
                                onDeleteEpisodesToTrash = { items -> viewModel.deleteEpisodesToTrash(items) },
                                onDeleteFolderToTrash = viewModel::deleteFolderToTrash,
                                onHideEpisodesToVault = { items ->
                                    viewModel.hideEpisodesToVault(items) { showVaultScreen = true }
                                }
                            )
                        }
                        composable(ROUTE_HISTORY) {
                            HistorySettingsScreen(
                                uiState = uiState,
                                hasWallpaper = hasWallpaper,
                                onPickSource = { sourcePickerLauncher.launch(lastSourceInitial) },
                                onPickSourceFiles = { sourceFilesLauncher.launch(lastSourceInitial) },
                                onResetSourceFolder = viewModel::resetSourceFolder,
                                onPickDest = { destPickerLauncher.launch(lastDestInitial) },
                                onUndoHistory = viewModel::undoHistoryEntry,
                                onUndoBatch = viewModel::undoHistoryBatch,
                                onClearHistory = viewModel::clearHistory,
                                onCleanEmptyFolders = { viewModel.cleanEmptySubfolders() },
                                onScanZeroByteFiles = viewModel::scanZeroByteFiles,
                                onConfirmCleanZeroBytes = viewModel::cleanZeroByteFiles,
                                onDismissZeroByteDialog = viewModel::dismissZeroByteDialog,
                                onSetNamingTemplate = viewModel::setNamingTemplate,
                                onSetFolderStructure = viewModel::setFolderStructure,
                                onSetMoveMode = viewModel::setMoveMode,
                                onSetIncludeSubfolders = viewModel::setIncludeSubfolders,
                                onSetSortSubtitles = viewModel::setSortSubtitles,
                                onSetTranslateFolderNames = viewModel::setTranslateFolderNames,
                                onSetOnlineMalLookup = viewModel::setOnlineMalLookup,
                                onSetOnlineTitleFolderOnly = viewModel::setOnlineTitleFolderOnly,
                                onClearMalCache = viewModel::clearMalCache,
                                onSetConflictPolicy = viewModel::setConflictPolicy,
                                onSetThemeMode = viewModel::setThemeMode,
                                onPickWallpaper = {
                                    wallpaperPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onRemoveWallpaper = viewModel::removeWallpaper,
                                onSetWallpaperMatchColors = viewModel::setWallpaperMatchColors,
                                onSetWallpaperDimAlpha = viewModel::setWallpaperDimAlpha,
                                onSetWallpaperBlurDp = viewModel::setWallpaperBlurDp,
                                onExportBackup = {
                                    exportBackupLauncher.launch("animesort_backup.json")
                                },
                                onImportBackup = {
                                    importBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                                },
                                onUpdateSubtitleStyle = viewModel::setSubtitleStyle,
                                onSetPlayerSkipOpSeconds = viewModel::setPlayerSkipOpSeconds,
                                onSetPlayerAutoPlayNext = viewModel::setPlayerAutoPlayNext,
                                onSetAccentPreset = viewModel::setAccentPreset,
                                onSetOledPureBlack = viewModel::setOledPureBlack,
                                onSetCardOpacity = viewModel::setCardOpacity,
                                onSetCardCornerRadiusDp = viewModel::setCardCornerRadiusDp,
                                onSetUiFontStyle = viewModel::setUiFontStyle,
                                onSetLibraryDensity = viewModel::setLibraryDensity,
                                onSetLibraryViewMode = viewModel::setLibraryViewMode,
                                onSetStartupTab = viewModel::setStartupTab,
                                onSetAutoMatchIconToWallpaper = viewModel::setAutoMatchIconToWallpaper,
                                onSelectAppIcon = viewModel::setAppIconStyle,
                                onSelectWallpaperSlot = viewModel::selectWallpaperSlot,
                                onRemoveWallpaperSlot = viewModel::removeWallpaperSlot,
                                onSetWallpaperRotationMode = viewModel::setWallpaperRotationMode,
                                onRotateNextWallpaper = viewModel::rotateToNextWallpaper,
                                onOpenVault = { showVaultScreen = true },
                                onClearAllVaultData = viewModel::clearAllVaultData
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTrashScreen) {
        TrashScreen(
            items = uiState.trashItems,
            isBusy = uiState.isTrashBusy,
            onRestore = viewModel::restoreTrashItem,
            onDeletePermanently = viewModel::deleteTrashItemPermanently,
            onEmptyTrash = viewModel::emptyTrash,
            onPurgeExpired = viewModel::purgeExpiredTrashNow,
            onClose = { showTrashScreen = false }
        )
    }

    if (showVaultScreen) {
        VaultScreen(
            hasVaultLock = uiState.settings.hasVaultLock,
            vaultLockType = uiState.settings.vaultLockType,
            vaultUnlocked = uiState.vaultUnlocked,
            vaultItems = uiState.vaultItems,
            isBusy = uiState.isVaultBusy,
            onSetupLock = viewModel::setupVaultLock,
            onUnlock = viewModel::unlockVault,
            onLock = viewModel::lockVault,
            onPlayItem = { item ->
                viewModel.playVaultItem(item) { tempFile ->
                    activeVaultTempFile = tempFile
                    val ep = LibraryEpisode(
                        name = item.fileName,
                        uri = Uri.fromFile(tempFile),
                        sizeBytes = item.sizeBytes,
                        mimeType = item.mimeType,
                        subfolderName = ""
                    )
                    activePlayerRequest = PlayerLaunchRequest(
                        seriesName = item.seriesName,
                        playlist = listOf(ep),
                        startIndex = 0,
                        allFolderFiles = listOf(ep)
                    )
                }
            },
            onRestoreItem = viewModel::restoreVaultItem,
            onDeleteItem = viewModel::deleteVaultItemPermanently,
            onClose = {
                showVaultScreen = false
                if (promptVaultSetup) viewModel.dismissVaultSetupPrompt()
            }
        )
    }

    uiState.selectedAnimeDetailsTitle?.let { title ->
        AnimeDetailsSheet(
            titleQuery = title,
            details = uiState.selectedAnimeDetails,
            fallbackPosterUrl = uiState.posterForTitle(title),
            isLoading = uiState.isLoadingAnimeDetails,
            onRefresh = { viewModel.openAnimeDetails(title, forceRefresh = true) },
            onDismiss = viewModel::dismissAnimeDetails
        )
    }

    activePlayerRequest?.let { req ->
        AnimePlayerScreen(
            request = req,
            watchedKeys = uiState.watchedKeys,
            playbackPositions = uiState.playbackPositions,
            subtitleStyle = uiState.settings.subtitleStyle,
            skipOpSeconds = uiState.settings.playerSkipOpSeconds,
            autoPlayNext = uiState.settings.playerAutoPlayNext,
            onUpdateSubtitleStyle = viewModel::setSubtitleStyle,
            onUpdateSkipOpSeconds = viewModel::setPlayerSkipOpSeconds,
            onUpdateAutoPlayNext = viewModel::setPlayerAutoPlayNext,
            getSavedPositionMs = viewModel::getPlaybackPositionMs,
            getVideoPrefs = viewModel::getVideoPlaybackPrefs,
            onSaveVideoPrefs = viewModel::saveVideoPlaybackPrefs,
            getSkipTimes = viewModel::getSkipTimesForEpisode,
            onSavePosition = viewModel::savePlaybackPosition,
            onMarkWatched = viewModel::markEpisodeWatched,
            onToggleWatched = viewModel::toggleEpisodeWatched,
            onCleanupOnExit = {
                activeVaultTempFile?.let { viewModel.cleanupVaultTempFile(it) }
                activeVaultTempFile = null
            },
            onClose = {
                activePlayerRequest = null
                activeVaultTempFile?.let { viewModel.cleanupVaultTempFile(it) }
                activeVaultTempFile = null
            },
            onOpenExternally = { ep ->
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(ep.uri, ep.mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(Intent.createChooser(intent, "Open with…")) }
                    .onFailure { viewModel.emitToast("No video player app found to open ${ep.name}") }
            }
        )
    }
}

private class OpenDocumentTreeAt : ActivityResultContract<Uri?, Uri?>() {
    override fun createIntent(context: Context, input: Uri?): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && input != null) {
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, input)
            }
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}

private class PickMultipleAnimeFiles : ActivityResultContract<Uri?, List<Uri>>() {
    override fun createIntent(context: Context, input: Uri?): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("video/*", "application/octet-stream", "text/*", "application/x-subrip")
            )
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    input ?: SafFileManager.downloadsInitialUri()
                )
            }
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val result = linkedSetOf<Uri>()
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { result += it }
            }
        }
        intent.data?.let { result += it }
        return result.toList()
    }
}
