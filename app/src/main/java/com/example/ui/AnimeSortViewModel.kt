package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AliasRuleEntity
import com.example.data.AnimeSortRepository
import com.example.data.AutoWatchMode
import com.example.data.ConflictPolicy
import com.example.data.FileTransferResult
import com.example.data.IgnoreRuleEntity
import com.example.data.LibrarySeriesFolder
import com.example.data.MalLookupOutcome
import com.example.data.PendingWatchEntity
import com.example.data.PlaybackPositionEntity
import com.example.data.RawFileEntry
import com.example.data.ScannedInboxItem
import com.example.data.SeriesRuleEntity
import com.example.data.SortHistoryEntity
import com.example.data.SubtitleStyleSettings
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.data.AnimeDetailsCacheEntity
import com.example.data.LibraryEpisode
import com.example.data.SkipInterval
import com.example.data.TrashItemEntity
import com.example.data.VaultItemEntity
import com.example.data.VaultLockType
import com.example.data.VideoPlaybackPrefsEntity
import com.example.data.WatchedEpisodeEntity
import com.example.watch.AutoWatchNotifications
import com.example.watch.AutoWatchScheduler
import java.io.File
import com.example.parser.AnimeAliasDictionary
import com.example.parser.AnimeFilenameParser
import com.example.parser.BatchRenamePlanItem
import com.example.parser.BatchRenamePlanner
import com.example.parser.ConfidenceLevel
import com.example.parser.DuplicateMatch
import com.example.parser.EpisodeAnalyzer
import com.example.parser.FileCategory
import com.example.parser.FolderMergeSuggestion
import com.example.parser.FolderStructure
import com.example.parser.LibraryStatsCalculator
import com.example.parser.LibraryStatsReport
import com.example.parser.MatchSource
import com.example.parser.MediaKind
import com.example.parser.NamingTemplate
import com.example.parser.ParsedAnimeFile
import com.example.parser.ParserSamples
import com.example.parser.SeasonGapReport
import androidx.compose.ui.graphics.toArgb
import com.example.data.AccentPreset
import com.example.data.AppIconStyle
import com.example.data.LibraryDensity
import com.example.data.LibraryViewMode
import com.example.data.StartupTab
import com.example.data.UiFontStyle
import com.example.data.WallpaperRotationMode
import com.example.data.WallpaperSlot
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.WallpaperPalette
import com.example.ui.theme.WallpaperThemeManager
import com.example.widget.AnimeSortWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch

enum class InboxFilter(val label: String) {
    ALL("All"),
    READY("Matched"),
    REVIEW("Review"),
    SPECIALS("Movie/OVA"),
    SUBTITLES("Subtitles")
}

enum class DuplicateAction(val label: String) {
    SKIP("Skip"),
    KEEP_BOTH("Keep Both"),
    REPLACE("Replace")
}

data class SortProgress(
    val isSorting: Boolean = false,
    val current: Int = 0,
    val total: Int = 0,
    val currentFileName: String = ""
)

data class LastPlayedTarget(
    val seriesName: String,
    val folder: LibrarySeriesFolder,
    val episode: LibraryEpisode,
    val position: PlaybackPositionEntity
)

private data class ParserUiBundle(
    val input: String = ParserSamples.samples.first(),
    val enriched: ParsedAnimeFile? = null,
    val enrichedForInput: String? = null,
    val isLookingUp: Boolean = false,
    val statusMessage: String? = null
)

data class MainUiState(
    val settings: UserSettings = UserSettings(),
    val hasSourceAccess: Boolean = false,
    val hasDestAccess: Boolean = false,
    val isScanningInbox: Boolean = false,
    val isScanningLibrary: Boolean = false,
    val isEnrichingQueue: Boolean = false,
    val inboxItems: List<ScannedInboxItem> = emptyList(),
    val filter: InboxFilter = InboxFilter.ALL,
    val libraryFolders: List<LibrarySeriesFolder> = emptyList(),
    val malPosterMap: Map<String, String> = emptyMap(),
    val aliasRules: List<AliasRuleEntity> = emptyList(),
    val ignoreRules: List<IgnoreRuleEntity> = emptyList(),
    val history: List<SortHistoryEntity> = emptyList(),
    val pendingWatchItems: List<PendingWatchEntity> = emptyList(),
    val isRunningWatchSort: Boolean = false,
    val sortProgress: SortProgress = SortProgress(),
    val parserInput: String = ParserSamples.samples.first(),
    val parserOutput: ParsedAnimeFile = AnimeFilenameParser.parse(ParserSamples.samples.first()),
    val isLookingUpMal: Boolean = false,
    val parserMalStatus: String? = null,
    val errorMessage: String? = null,
    val duplicateMap: Map<String, DuplicateMatch> = emptyMap(),
    val pairedSubtitlesMap: Map<String, List<String>> = emptyMap(),
    val missingEpisodesMap: Map<String, List<SeasonGapReport>> = emptyMap(),
    val folderMergeSuggestions: List<FolderMergeSuggestion> = emptyList(),
    val zeroByteScanCount: Int? = null,
    val isScanningZeroBytes: Boolean = false,
    val wallpaperPalette: WallpaperPalette? = null,
    val lastBatchFolderUri: String? = null,
    val watchedKeys: Set<String> = emptySet(),
    val seriesRules: List<SeriesRuleEntity> = emptyList(),
    val libraryStats: LibraryStatsReport? = null,
    val batchRenamePlan: List<BatchRenamePlanItem> = emptyList(),
    val isExtractingZip: Boolean = false,
    val zipExtractStatus: String = "",
    val isBatchRenaming: Boolean = false,
    val batchRenameProgress: Pair<Int, Int> = 0 to 0,
    val playbackPositions: Map<String, PlaybackPositionEntity> = emptyMap(),
    val trashItems: List<TrashItemEntity> = emptyList(),
    val vaultItems: List<VaultItemEntity> = emptyList(),
    val vaultUnlocked: Boolean = false,
    val isVaultBusy: Boolean = false,
    val isTrashBusy: Boolean = false,
    val videoPlaybackPrefs: Map<String, VideoPlaybackPrefsEntity> = emptyMap(),
    val selectedAnimeDetailsTitle: String? = null,
    val selectedAnimeDetails: AnimeDetailsCacheEntity? = null,
    val isLoadingAnimeDetails: Boolean = false
) {
    val lastPlayedTarget: LastPlayedTarget?
        get() {
            if (playbackPositions.isEmpty() || libraryFolders.isEmpty()) return null
            val sortedEntries = playbackPositions.values
                .filter { it.durationMs > 0L && it.positionMs >= 3_000L }
                .sortedByDescending { it.updatedAt }
            for (pos in sortedEntries) {
                for (folder in libraryFolders) {
                    val ep = folder.episodes.firstOrNull { candidate ->
                        val ext = candidate.name.substringAfterLast('.', "").lowercase()
                        ext in AnimeFilenameParser.VIDEO_EXTENSIONS &&
                            LibraryStatsCalculator.buildWatchedKey(folder.name, candidate.name) == pos.episodeKey
                    }
                    if (ep != null) {
                        return LastPlayedTarget(folder.name, folder, ep, pos)
                    }
                }
            }
            return null
        }

    val pendingWatchCount: Int
        get() = pendingWatchItems.size
    val totalMissingEpisodesCount: Int
        get() = missingEpisodesMap.values.sumOf { reports -> reports.sumOf { it.missingEpisodes.size } }
    val seriesWithMissingCount: Int
        get() = missingEpisodesMap.count { it.value.isNotEmpty() }
    val filteredInbox: List<ScannedInboxItem>
        get() = when (filter) {
            InboxFilter.ALL -> inboxItems
            InboxFilter.READY -> inboxItems.filter {
                it.parsed.category != FileCategory.IGNORED && it.parsed.confidenceLevel == ConfidenceLevel.HIGH
            }
            InboxFilter.REVIEW -> inboxItems.filter {
                it.parsed.category != FileCategory.IGNORED && it.parsed.confidenceLevel != ConfidenceLevel.HIGH
            }
            InboxFilter.SPECIALS -> inboxItems.filter {
                it.parsed.mediaKind != MediaKind.EPISODE && it.parsed.mediaKind != MediaKind.UNKNOWN
            }
            InboxFilter.SUBTITLES -> inboxItems.filter {
                it.parsed.category == FileCategory.SUBTITLE
            }
        }

    val selectedCount: Int
        get() = inboxItems.count { it.isSelected && it.parsed.category != FileCategory.IGNORED }

    val readyCount: Int
        get() = inboxItems.count {
            it.parsed.category != FileCategory.IGNORED && it.parsed.confidenceLevel == ConfidenceLevel.HIGH
        }

    val reviewCount: Int
        get() = inboxItems.count {
            it.parsed.category != FileCategory.IGNORED && it.parsed.confidenceLevel != ConfidenceLevel.HIGH
        }

    val totalSelectedBytes: Long
        get() = inboxItems.filter { it.isSelected && it.parsed.category != FileCategory.IGNORED }
            .sumOf { it.rawFile.sizeBytes }

    fun posterForTitle(title: String): String? =
        malPosterMap[AnimeAliasDictionary.normalizeKey(title)]
}

class AnimeSortViewModel(private val repository: AnimeSortRepository) : ViewModel() {

    private val _inboxItems = MutableStateFlow<List<ScannedInboxItem>>(emptyList())
    private val _filter = MutableStateFlow(InboxFilter.ALL)
    private val _isScanningInbox = MutableStateFlow(false)
    private val _isScanningLibrary = MutableStateFlow(false)
    private val _isEnrichingQueue = MutableStateFlow(false)
    private val _isRunningWatchSort = MutableStateFlow(false)
    private val _libraryFolders = MutableStateFlow<List<LibrarySeriesFolder>>(emptyList())
    private val _sortProgress = MutableStateFlow(SortProgress())
    private val _parserBundle = MutableStateFlow(ParserUiBundle())
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _wallpaperPalette = MutableStateFlow<WallpaperPalette?>(null)
    private val _lastBatchFolderUri = MutableStateFlow<String?>(null)
    private val _dismissedMergeKeys = MutableStateFlow<Set<String>>(emptySet())
    private val _zeroByteScanCount = MutableStateFlow<Int?>(null)
    private val _isScanningZeroBytes = MutableStateFlow(false)
    private val _batchRenamePlan = MutableStateFlow<List<BatchRenamePlanItem>>(emptyList())
    private val _isExtractingZip = MutableStateFlow(false)
    private val _zipExtractStatus = MutableStateFlow("")
    private val _isBatchRenaming = MutableStateFlow(false)
    private val _batchRenameProgress = MutableStateFlow(0 to 0)
    private val _vaultUnlocked = MutableStateFlow(false)
    private val _isVaultBusy = MutableStateFlow(false)
    private val _isTrashBusy = MutableStateFlow(false)
    private val _selectedDetailsTitle = MutableStateFlow<String?>(null)
    private val _selectedDetails = MutableStateFlow<AnimeDetailsCacheEntity?>(null)
    private val _isLoadingDetails = MutableStateFlow(false)
    private var activeVaultSecret: String? = null
    private var pendingHideTargets: List<Pair<String, LibraryEpisode>> = emptyList()
    private val _promptVaultSetup = MutableStateFlow(false)
    val promptVaultSetup: StateFlow<Boolean> = _promptVaultSetup

    private var lastClearedInboxSnapshot: List<ScannedInboxItem> = emptyList()

    private var parserLookupJob: Job? = null
    private var queueEnrichJob: Job? = null
    private var detailsFetchJob: Job? = null

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _undoClearEvents = MutableSharedFlow<Int>(extraBufferCapacity = 2)
    val undoClearEvents: SharedFlow<Int> = _undoClearEvents.asSharedFlow()

    private data class DetailsUiBundle(
        val title: String?,
        val details: AnimeDetailsCacheEntity?,
        val isLoading: Boolean
    )

    private val detailsFlow = combine(
        _selectedDetailsTitle,
        _selectedDetails,
        _isLoadingDetails
    ) { title, details, loading ->
        DetailsUiBundle(title, details, loading)
    }

    private data class VaultTrashBundle(
        val trashItems: List<TrashItemEntity>,
        val vaultItems: List<VaultItemEntity>,
        val vaultUnlocked: Boolean,
        val isVaultBusy: Boolean,
        val isTrashBusy: Boolean,
        val videoPrefs: Map<String, VideoPlaybackPrefsEntity>,
        val details: DetailsUiBundle
    )

    private val vaultTrashFlow = combine(
        repository.trashItemsFlow,
        repository.vaultItemsFlow,
        _vaultUnlocked,
        _isVaultBusy,
        combine(_isTrashBusy, repository.videoPlaybackPrefsFlow, detailsFlow) { trashBusy, videoPrefs, details ->
            Triple(trashBusy, videoPrefs, details)
        }
    ) { trash, vault, unlocked, vaultBusy, rest ->
        VaultTrashBundle(trash, vault, unlocked, vaultBusy, rest.first, rest.second, rest.third)
    }

    private data class FeatureOpsBundle(
        val batchRenamePlan: List<BatchRenamePlanItem>,
        val isExtractingZip: Boolean,
        val zipExtractStatus: String,
        val isBatchRenaming: Boolean,
        val batchRenameProgress: Pair<Int, Int>,
        val vt: VaultTrashBundle
    )

    private val featureOpsFlow = combine(
        _batchRenamePlan,
        _isExtractingZip,
        _zipExtractStatus,
        combine(_isBatchRenaming, _batchRenameProgress) { renaming, prog -> renaming to prog },
        vaultTrashFlow
    ) { plan, extracting, zipStatus, renamePair, vt ->
        FeatureOpsBundle(plan, extracting, zipStatus, renamePair.first, renamePair.second, vt)
    }

    private data class ExtraUiBundle(
        val palette: WallpaperPalette?,
        val lastBatchUri: String?,
        val dismissedMergeKeys: Set<String>,
        val zeroByteScanCount: Int?,
        val isScanningZeroBytes: Boolean,
        val ops: FeatureOpsBundle
    )

    private val extraUiFlow = combine(
        combine(
            _wallpaperPalette,
            _lastBatchFolderUri,
            _dismissedMergeKeys,
            _zeroByteScanCount,
            _isScanningZeroBytes
        ) { palette, batchUri, dismissedMerges, zeroCount, scanningZero ->
            ExtraBaseBundle(palette, batchUri, dismissedMerges, zeroCount, scanningZero)
        },
        featureOpsFlow
    ) { base, ops ->
        ExtraUiBundle(base.palette, base.lastBatchUri, base.dismissedMergeKeys, base.zeroByteScanCount, base.isScanningZeroBytes, ops)
    }

    private data class ExtraBaseBundle(
        val palette: WallpaperPalette?,
        val lastBatchUri: String?,
        val dismissedMergeKeys: Set<String>,
        val zeroByteScanCount: Int?,
        val isScanningZeroBytes: Boolean
    )

    private val statusFlow = combine(
        _isScanningInbox,
        _isScanningLibrary,
        _isEnrichingQueue,
        _sortProgress,
        _errorMessage
    ) { scanningInbox, scanningLib, enriching, progress, err ->
        StatusBundle(scanningInbox, scanningLib, enriching, progress, err)
    }

    private val malBundleFlow = combine(
        repository.malPosterMapFlow,
        repository.malAliasToCanonicalFlow
    ) { posters, aliasMap -> posters to aliasMap }

    private val userMetaFlow = combine(
        repository.watchedEpisodesFlow,
        repository.seriesRulesFlow,
        repository.playbackPositionsFlow
    ) { watched, seriesRules, positions -> Triple(watched, seriesRules, positions) }

    private val dataFlow = combine(
        combine(
            repository.settingsFlow,
            repository.aliasRulesFlow,
            repository.ignoreRulesFlow,
            repository.historyFlow,
            malBundleFlow
        ) { settings, aliases, ignores, history, malBundle ->
            DataBundle(settings, aliases, ignores, history, malBundle.first, malBundle.second, emptyList(), emptyList(), emptyMap())
        },
        userMetaFlow
    ) { base, meta ->
        base.copy(
            watchedEpisodes = meta.first,
            seriesRules = meta.second,
            playbackPositions = meta.third
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        dataFlow,
        statusFlow,
        _inboxItems,
        _filter,
        _libraryFolders,
        _parserBundle,
        repository.pendingWatchFlow,
        _isRunningWatchSort,
        extraUiFlow
    ) { values: Array<Any?> ->
        val data = values[0] as DataBundle
        val status = values[1] as StatusBundle
        @Suppress("UNCHECKED_CAST")
        val inbox = values[2] as List<ScannedInboxItem>
        val filter = values[3] as InboxFilter
        @Suppress("UNCHECKED_CAST")
        val libFolders = values[4] as List<LibrarySeriesFolder>
        val parserBundle = values[5] as ParserUiBundle
        @Suppress("UNCHECKED_CAST")
        val pendingWatch = values[6] as List<PendingWatchEntity>
        val runningWatchSort = values[7] as Boolean
        val extra = values[8] as ExtraUiBundle

        val aliasMap = data.aliases.associate { it.pattern to it.canonicalTitle }
        val existingNames = libFolders.map { it.name }
        val baseParsed = AnimeFilenameParser.parse(
            filename = parserBundle.input,
            userAliases = aliasMap,
            existingFolders = existingNames,
            ignorePatterns = data.ignores.map { it.pattern },
            translateFolderNames = data.settings.translateFolderNames
        )
        val parsedSample = if (parserBundle.enriched != null && parserBundle.enrichedForInput == parserBundle.input) {
            parserBundle.enriched
        } else {
            val cachedPoster = data.posters[AnimeAliasDictionary.normalizeKey(baseParsed.seriesTitle)]
                ?: data.posters[AnimeAliasDictionary.normalizeKey(baseParsed.rawTitle)]
            if (cachedPoster != null) baseParsed.copy(posterUrl = cachedPoster) else baseParsed
        }

        val dupMap = buildMap {
            if (libFolders.isNotEmpty()) {
                for (item in inbox) {
                    val match = EpisodeAnalyzer.detectDuplicate(item, libFolders)
                    if (match != null) put(item.id, match)
                }
            }
        }

        val pairedSubs = buildMap<String, List<String>> {
            if (data.settings.sortSubtitles) {
                val subtitles = inbox.filter { it.parsed.category == FileCategory.SUBTITLE }
                if (subtitles.isNotEmpty()) {
                    for (video in inbox) {
                        if (video.parsed.category != FileCategory.VIDEO) continue
                        val matches = subtitles.filter { sub ->
                            sub.rawFile.parentUri == video.rawFile.parentUri &&
                                EpisodeAnalyzer.isMatchingSubtitle(
                                    videoName = video.rawFile.name,
                                    subtitleName = sub.rawFile.name,
                                    videoParsed = video.parsed,
                                    subtitleParsed = sub.parsed
                                )
                        }.map { it.id }
                        if (matches.isNotEmpty()) put(video.id, matches)
                    }
                }
            }
        }

        val missingMap = buildMap {
            for (folder in libFolders) {
                val gaps = EpisodeAnalyzer.detectMissingEpisodes(folder)
                if (gaps.isNotEmpty()) put(folder.folderUri.toString(), gaps)
            }
        }

        val mergeSuggestions = EpisodeAnalyzer.detectDuplicateSeriesFolders(
            folders = libFolders,
            malAliasToCanonical = data.malAliasToCanonical,
            malPosterMap = data.posters
        ).filterNot { it.pairKey in extra.dismissedMergeKeys }

        val watchedKeys = data.watchedEpisodes.mapTo(HashSet()) { it.episodeKey }
        val libStats = if (libFolders.isNotEmpty()) {
            LibraryStatsCalculator.compute(libFolders, watchedKeys)
        } else {
            null
        }

        MainUiState(
            settings = data.settings,
            hasSourceAccess = repository.safManager.hasPersistedAccess(data.settings.sourceTreeUri),
            hasDestAccess = repository.safManager.hasPersistedAccess(data.settings.destTreeUri),
            isScanningInbox = status.scanningInbox,
            isScanningLibrary = status.scanningLib,
            isEnrichingQueue = status.enrichingQueue,
            inboxItems = inbox,
            filter = filter,
            libraryFolders = libFolders,
            malPosterMap = data.posters,
            aliasRules = data.aliases,
            ignoreRules = data.ignores,
            history = data.history,
            pendingWatchItems = pendingWatch,
            isRunningWatchSort = runningWatchSort,
            sortProgress = status.progress,
            parserInput = parserBundle.input,
            parserOutput = parsedSample,
            isLookingUpMal = parserBundle.isLookingUp,
            parserMalStatus = parserBundle.statusMessage,
            errorMessage = status.error,
            duplicateMap = dupMap,
            pairedSubtitlesMap = pairedSubs,
            missingEpisodesMap = missingMap,
            folderMergeSuggestions = mergeSuggestions,
            zeroByteScanCount = extra.zeroByteScanCount,
            isScanningZeroBytes = extra.isScanningZeroBytes,
            wallpaperPalette = extra.palette,
            lastBatchFolderUri = extra.lastBatchUri,
            watchedKeys = watchedKeys,
            seriesRules = data.seriesRules,
            libraryStats = libStats,
            batchRenamePlan = extra.ops.batchRenamePlan,
            isExtractingZip = extra.ops.isExtractingZip,
            zipExtractStatus = extra.ops.zipExtractStatus,
            isBatchRenaming = extra.ops.isBatchRenaming,
            batchRenameProgress = extra.ops.batchRenameProgress,
            playbackPositions = data.playbackPositions,
            trashItems = extra.ops.vt.trashItems,
            vaultItems = extra.ops.vt.vaultItems,
            vaultUnlocked = extra.ops.vt.vaultUnlocked,
            isVaultBusy = extra.ops.vt.isVaultBusy,
            isTrashBusy = extra.ops.vt.isTrashBusy,
            videoPlaybackPrefs = extra.ops.vt.videoPrefs,
            selectedAnimeDetailsTitle = extra.ops.vt.details.title,
            selectedAnimeDetails = extra.ops.vt.details.details,
            isLoadingAnimeDetails = extra.ops.vt.details.isLoading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    private data class DataBundle(
        val settings: UserSettings,
        val aliases: List<AliasRuleEntity>,
        val ignores: List<IgnoreRuleEntity>,
        val history: List<SortHistoryEntity>,
        val posters: Map<String, String>,
        val malAliasToCanonical: Map<String, String>,
        val watchedEpisodes: List<WatchedEpisodeEntity>,
        val seriesRules: List<SeriesRuleEntity>,
        val playbackPositions: Map<String, PlaybackPositionEntity>
    )

    private data class StatusBundle(
        val scanningInbox: Boolean,
        val scanningLib: Boolean,
        val enrichingQueue: Boolean,
        val progress: SortProgress,
        val error: String?
    )

    init {
        viewModelScope.launch {
            val s = repository.settingsFlow.first()
            // Handle wallpaper rotation on cold launch
            val slots = s.wallpaperSlots
            var activeWallpaperPath = s.wallpaperPath
            if (slots.size > 1 && s.wallpaperRotationMode != WallpaperRotationMode.OFF) {
                val now = System.currentTimeMillis()
                val shouldRotate = when (s.wallpaperRotationMode) {
                    WallpaperRotationMode.ON_LAUNCH -> true
                    WallpaperRotationMode.DAILY -> (now - s.wallpaperLastRotatedAt) >= 24L * 60L * 60L * 1000L
                    WallpaperRotationMode.OFF -> false
                }
                if (shouldRotate) {
                    val rotated = rotateToNextWallpaperInternal(s, silent = true)
                    if (rotated != null) activeWallpaperPath = rotated
                }
            }
            if (!activeWallpaperPath.isNullOrBlank()) {
                _wallpaperPalette.value = WallpaperThemeManager.extractPalette(activeWallpaperPath)
            }
            refreshHomeWidget()
            // Sweep expired 1-day trash items & leftover decrypted vault temp files on launch
            runCatching { repository.purgeExpiredTrash() }
            runCatching { repository.vaultCryptoManager.wipeAllTempPlaybackFiles() }
            if (repository.safManager.hasPersistedAccess(s.destTreeUri)) {
                scanLibrary()
            }
            if (repository.safManager.hasPersistedAccess(s.sourceTreeUri)) {
                scanInbox()
            }
            if (s.onlineMalLookup) {
                scheduleParserMalLookup(_parserBundle.value.input, debounceMs = 250L)
            }
            if (s.autoWatchEnabled) {
                val now = System.currentTimeMillis()
                if (s.autoWatchStopAtMs > 0L && now >= s.autoWatchStopAtMs) {
                    repository.preferences.setAutoWatchEnabled(false)
                    repository.preferences.setAutoWatchStopAtMs(0L)
                    repository.preferences.setLastAutoWatchStatus(now, "Auto-Watch stopped by timer")
                    AutoWatchScheduler.syncPeriodicScan(repository.appContext, false, s.autoWatchIntervalMinutes)
                } else {
                    AutoWatchScheduler.startWatcherService(repository.appContext)
                    if (s.autoWatchStopAtMs > now) {
                        AutoWatchScheduler.scheduleAutoStop(repository.appContext, s.autoWatchStopAtMs)
                    }
                }
            }
        }
    }

    fun onSourceFolderPicked(uri: Uri) {
        viewModelScope.launch {
            repository.safManager.takePersistablePermission(uri)
            val label = repository.safManager.extractDisplayFolderName(uri)
            repository.preferences.setSourceFolder(uri.toString(), label)
            repository.preferences.setLastPickedSourceUri(uri.toString())
            _errorMessage.value = null
            _toastEvents.emit("Source folder set to $label")
            scanInbox()
        }
    }

    fun onSourceFilesPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isScanningInbox.value = true
            _errorMessage.value = null
            val settings = repository.settingsFlow.first()
            val parsedItems = repository.parsePickedFiles(
                uris = uris,
                translateFolderNames = settings.translateFolderNames,
                existingLibraryFolders = _libraryFolders.value.map { it.name }
            )
            _isScanningInbox.value = false
            if (parsedItems.isEmpty()) {
                _toastEvents.emit("No readable anime files found in selection")
                return@launch
            }
            _inboxItems.update { existing ->
                val existingIds = existing.map { it.id }.toSet()
                val fresh = parsedItems.filterNot { it.id in existingIds }
                fresh + existing
            }
            val addedCount = parsedItems.count { it.parsed.category != FileCategory.IGNORED }
            _toastEvents.emit("Added $addedCount file${if (addedCount == 1) "" else "s"} from Downloads")
            if (settings.onlineMalLookup) {
                enrichQueueWithMal()
            }
        }
    }

    fun onSharedFilesReceived(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isScanningInbox.value = true
            _errorMessage.value = null
            val settings = repository.settingsFlow.first()
            val parsedItems = repository.parsePickedFiles(
                uris = uris,
                translateFolderNames = settings.translateFolderNames,
                existingLibraryFolders = _libraryFolders.value.map { it.name }
            )
            _isScanningInbox.value = false
            if (parsedItems.isEmpty()) {
                _toastEvents.emit("Shared file could not be read as an anime video or subtitle")
                return@launch
            }
            _inboxItems.update { existing ->
                val existingIds = existing.map { it.id }.toSet()
                val fresh = parsedItems.filterNot { it.id in existingIds }
                fresh + existing
            }
            val addedCount = parsedItems.count { it.parsed.category != FileCategory.IGNORED }
            _toastEvents.emit("Received $addedCount shared file${if (addedCount == 1) "" else "s"}")
            if (settings.onlineMalLookup) {
                enrichQueueWithMal()
            }
        }
    }

    /**
     * Scans an entire folder (including nested subfolders from extracted zips) and adds its anime
     * files to the Sort queue WITHOUT replacing the user's saved default Watch folder.
     */
    fun onBatchFolderPicked(folderUri: Uri) {
        viewModelScope.launch {
            _isScanningInbox.value = true
            _errorMessage.value = null
            repository.safManager.takeBestEffortReadWritePermission(folderUri)
            _lastBatchFolderUri.value = folderUri.toString()
            repository.preferences.setLastPickedBatchUri(folderUri.toString())
            val folderLabel = repository.safManager.extractDisplayFolderName(folderUri)
            val settings = repository.settingsFlow.first()
            val destUri = settings.destTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            val result = repository.scanAndParseInbox(
                sourceUri = folderUri,
                destUri = destUri,
                includeSubfolders = true,
                sortSubtitles = settings.sortSubtitles,
                translateFolderNames = settings.translateFolderNames,
                existingLibraryFolders = _libraryFolders.value.map { it.name }
            )
            _isScanningInbox.value = false
            result.onSuccess { scannedItems ->
                if (scannedItems.isEmpty()) {
                    _toastEvents.emit("No anime video or subtitle files found in \"$folderLabel\"")
                    return@onSuccess
                }
                _inboxItems.update { existing ->
                    val existingIds = existing.map { it.id }.toSet()
                    val fresh = scannedItems.filterNot { it.id in existingIds }
                    fresh + existing
                }
                val addedCount = scannedItems.count { it.parsed.category != FileCategory.IGNORED }
                _toastEvents.emit("Added $addedCount file${if (addedCount == 1) "" else "s"} from \"$folderLabel\"")
                if (settings.onlineMalLookup) {
                    enrichQueueWithMal()
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to read folder \"$folderLabel\""
            }
        }
    }

    /**
     * Removes the saved source/watch folder and returns it to the default unset state.
     */
    fun resetSourceFolder() {
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            repository.safManager.releasePersistablePermission(settings.sourceTreeUri)
            repository.preferences.setSourceFolder(null, "")
            if (settings.autoWatchEnabled) {
                repository.preferences.setAutoWatchEnabled(false)
                AutoWatchScheduler.syncPeriodicScan(repository.appContext, enabled = false, intervalMinutes = settings.autoWatchIntervalMinutes)
            }
            _errorMessage.value = null
            _toastEvents.emit("Search folder removed and reset to default")
        }
    }

    fun clearInboxQueue() {
        _inboxItems.value = emptyList()
    }

    fun onDestFolderPicked(uri: Uri) {
        viewModelScope.launch {
            repository.safManager.takePersistablePermission(uri)
            val label = repository.safManager.extractDisplayFolderName(uri)
            repository.preferences.setDestFolder(uri.toString(), label)
            repository.preferences.setLastPickedDestUri(uri.toString())
            _errorMessage.value = null
            _toastEvents.emit("Anime folder set to $label")
            scanLibrary()
            if (repository.safManager.hasPersistedAccess(repository.settingsFlow.first().sourceTreeUri)) {
                scanInbox()
            }
        }
    }

    fun scanInbox() {
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            val srcStr = settings.sourceTreeUri ?: return@launch
            if (!repository.safManager.hasPersistedAccess(srcStr)) {
                _errorMessage.value = "Permission to your source folder expired. Please pick it again."
                return@launch
            }
            _isScanningInbox.value = true
            _errorMessage.value = null
            val destUri = settings.destTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            val result = repository.scanAndParseInbox(
                sourceUri = Uri.parse(srcStr),
                destUri = destUri,
                includeSubfolders = settings.includeSubfolders,
                sortSubtitles = settings.sortSubtitles,
                translateFolderNames = settings.translateFolderNames,
                existingLibraryFolders = _libraryFolders.value.map { it.name }
            )
            _isScanningInbox.value = false
            result.onSuccess { items ->
                _inboxItems.value = items
                if (settings.onlineMalLookup && items.isNotEmpty()) {
                    enrichQueueWithMal()
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to scan Downloads folder"
            }
        }
    }

    private fun enrichQueueWithMal() {
        queueEnrichJob?.cancel()
        queueEnrichJob = viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            if (!settings.onlineMalLookup) return@launch
            val snapshot = _inboxItems.value
                .filter { it.parsed.category != FileCategory.IGNORED && it.parsed.rawTitle.isNotBlank() }
            if (snapshot.isEmpty()) return@launch

            val existingFolders = _libraryFolders.value.map { it.name }
            val uniqueByKey = snapshot.distinctBy {
                "${AnimeAliasDictionary.normalizeKey(it.parsed.rawTitle)}_${it.parsed.season}_${it.parsed.part}_${it.parsed.mediaKind}"
            }

            _isEnrichingQueue.value = true
            val overflowItems = mutableListOf<ScannedInboxItem>()
            for (rep in uniqueByKey) {
                val repKey = "${AnimeAliasDictionary.normalizeKey(rep.parsed.rawTitle)}_${rep.parsed.season}_${rep.parsed.part}_${rep.parsed.mediaKind}"
                val (enriched, outcome) = repository.lookupMalOnline(
                    parsed = rep.parsed,
                    existingLibraryFolders = existingFolders
                )
                if (outcome is MalLookupOutcome.Found) {
                    val repEp = rep.parsed.episode
                    val matchedEps = enriched.malEpisodes
                    val currentSnapshot = _inboxItems.value
                    currentSnapshot.forEach { item ->
                        val itemKey = "${AnimeAliasDictionary.normalizeKey(item.parsed.rawTitle)}_${item.parsed.season}_${item.parsed.part}_${item.parsed.mediaKind}"
                        val itemEp = item.parsed.episode
                        val overflows = itemEp != null && matchedEps != null && matchedEps > 0 && itemEp > matchedEps && itemEp != repEp
                        if (itemKey == repKey && item.parsed.matchSource != MatchSource.MANUAL && overflows) {
                            overflowItems += item
                        }
                    }
                    _inboxItems.update { list ->
                        list.map { item ->
                            val itemKey = "${AnimeAliasDictionary.normalizeKey(item.parsed.rawTitle)}_${item.parsed.season}_${item.parsed.part}_${item.parsed.mediaKind}"
                            val itemEp = item.parsed.episode
                            val overflows = itemEp != null && matchedEps != null && matchedEps > 0 && itemEp > matchedEps && itemEp != repEp
                            if (itemKey == repKey && item.parsed.matchSource != MatchSource.MANUAL && !overflows) {
                                val preserveUserRule = item.parsed.matchSource == MatchSource.USER_ALIAS
                                item.copy(
                                    parsed = item.parsed.copy(
                                        seriesTitle = if (preserveUserRule) item.parsed.seriesTitle else enriched.seriesTitle,
                                        onlineFolderTitle = if (preserveUserRule) item.parsed.onlineFolderTitle else enriched.onlineFolderTitle,
                                        translatedFrom = if (preserveUserRule) item.parsed.translatedFrom else enriched.translatedFrom,
                                        season = if (preserveUserRule) item.parsed.season else enriched.season,
                                        seasonDefaulted = if (preserveUserRule) item.parsed.seasonDefaulted else enriched.seasonDefaulted,
                                        mediaKind = if (preserveUserRule) item.parsed.mediaKind else enriched.mediaKind,
                                        matchSource = if (preserveUserRule) item.parsed.matchSource else enriched.matchSource,
                                        confidenceScore = item.parsed.confidenceScore.coerceAtLeast(enriched.confidenceScore),
                                        confidenceLevel = ConfidenceLevel.HIGH,
                                        posterUrl = enriched.posterUrl,
                                        malScore = enriched.malScore,
                                        malEpisodes = enriched.malEpisodes,
                                        malType = enriched.malType
                                    ),
                                    isSelected = true
                                )
                            } else {
                                item
                            }
                        }
                    }
                }
            }
            for (item in overflowItems.distinctBy { it.id }) {
                val (enriched, outcome) = repository.lookupMalOnline(
                    parsed = item.parsed,
                    existingLibraryFolders = existingFolders
                )
                if (outcome is MalLookupOutcome.Found) {
                    _inboxItems.update { list ->
                        list.map { cur ->
                            if (cur.id == item.id && cur.parsed.matchSource != MatchSource.MANUAL) {
                                val preserveUserRule = cur.parsed.matchSource == MatchSource.USER_ALIAS
                                cur.copy(
                                    parsed = cur.parsed.copy(
                                        seriesTitle = if (preserveUserRule) cur.parsed.seriesTitle else enriched.seriesTitle,
                                        onlineFolderTitle = if (preserveUserRule) cur.parsed.onlineFolderTitle else enriched.onlineFolderTitle,
                                        translatedFrom = if (preserveUserRule) cur.parsed.translatedFrom else enriched.translatedFrom,
                                        season = if (preserveUserRule) cur.parsed.season else enriched.season,
                                        seasonDefaulted = if (preserveUserRule) cur.parsed.seasonDefaulted else enriched.seasonDefaulted,
                                        mediaKind = if (preserveUserRule) cur.parsed.mediaKind else enriched.mediaKind,
                                        matchSource = if (preserveUserRule) cur.parsed.matchSource else enriched.matchSource,
                                        confidenceScore = cur.parsed.confidenceScore.coerceAtLeast(enriched.confidenceScore),
                                        confidenceLevel = ConfidenceLevel.HIGH,
                                        posterUrl = enriched.posterUrl,
                                        malScore = enriched.malScore,
                                        malEpisodes = enriched.malEpisodes,
                                        malType = enriched.malType
                                    ),
                                    isSelected = true
                                )
                            } else {
                                cur
                            }
                        }
                    }
                }
            }
            _isEnrichingQueue.value = false
        }
    }

    fun scanLibrary() {
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            val destStr = settings.destTreeUri ?: return@launch
            if (!repository.safManager.hasPersistedAccess(destStr)) return@launch
            _isScanningLibrary.value = true
            val result = repository.safManager.scanLibrarySeries(
                destTreeUri = Uri.parse(destStr),
                allowedExtensions = AnimeFilenameParser.VIDEO_EXTENSIONS + AnimeFilenameParser.SUBTITLE_EXTENSIONS
            )
            _isScanningLibrary.value = false
            result.onSuccess { folders ->
                _libraryFolders.value = folders
                refreshHomeWidget()
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Could not refresh library")
            }
        }
    }

    fun setFilter(filter: InboxFilter) {
        _filter.value = filter
    }

    fun toggleSelection(id: String) {
        _inboxItems.update { list ->
            list.map { item ->
                if (item.id == id && item.parsed.category != FileCategory.IGNORED) {
                    item.copy(isSelected = !item.isSelected)
                } else {
                    item
                }
            }
        }
    }

    fun setAllVisibleSelected(selected: Boolean) {
        val visibleIds = uiState.value.filteredInbox
            .filter { it.parsed.category != FileCategory.IGNORED }
            .map { it.id }
            .toSet()
        _inboxItems.update { list ->
            list.map { item ->
                if (item.id in visibleIds) item.copy(isSelected = selected) else item
            }
        }
    }

    fun updateParsedItem(
        id: String,
        seriesTitle: String,
        season: Int?,
        episode: Int?,
        mediaKind: MediaKind,
        saveAsAlias: Boolean
    ) {
        viewModelScope.launch {
            val currentItem = _inboxItems.value.firstOrNull { it.id == id } ?: return@launch
            val cleanTitle = seriesTitle.trim().ifBlank { currentItem.parsed.seriesTitle }

            if (saveAsAlias && currentItem.parsed.rawTitle.isNotBlank()) {
                repository.addAliasRule(currentItem.parsed.rawTitle, cleanTitle)
                _toastEvents.emit("Saved rule: ${currentItem.parsed.rawTitle} → $cleanTitle")
            }

            _inboxItems.update { list ->
                list.map { item ->
                    if (item.id == id) {
                        val updated = item.parsed.copy(
                            seriesTitle = cleanTitle,
                            onlineFolderTitle = null,
                            season = season,
                            episode = episode,
                            mediaKind = mediaKind,
                            confidenceScore = 98,
                            confidenceLevel = ConfidenceLevel.HIGH,
                            matchSource = MatchSource.MANUAL
                        )
                        item.copy(parsed = updated, isSelected = true)
                    } else if (saveAsAlias && item.parsed.rawTitle.equals(currentItem.parsed.rawTitle, ignoreCase = true)) {
                        val updated = item.parsed.copy(
                            seriesTitle = cleanTitle,
                            confidenceScore = (item.parsed.confidenceScore + 16).coerceAtMost(98),
                            confidenceLevel = ConfidenceLevel.HIGH,
                            matchSource = MatchSource.USER_ALIAS
                        )
                        item.copy(parsed = updated, isSelected = true)
                    } else {
                        item
                    }
                }
            }
        }
    }

    fun sortSelectedFiles(duplicateActions: Map<String, DuplicateAction> = emptyMap()) {
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            val destStr = settings.destTreeUri
            if (destStr.isNullOrBlank() || !repository.safManager.hasPersistedAccess(destStr)) {
                _toastEvents.emit("Pick your collective Anime folder first")
                return@launch
            }
            val destUri = Uri.parse(destStr)
            val allInbox = _inboxItems.value
            val currentDuplicates = uiState.value.duplicateMap
            val currentPairedSubs = uiState.value.pairedSubtitlesMap
            val targets = allInbox.filter { it.isSelected && it.parsed.category != FileCategory.IGNORED }
            if (targets.isEmpty()) {
                _toastEvents.emit("Select at least one file to sort")
                return@launch
            }

            val sourceTreeUri = settings.sourceTreeUri
                ?.takeIf { repository.safManager.hasPersistedAccess(it) }
                ?.let { Uri.parse(it) }
            val batchId = "batch_${System.currentTimeMillis()}"
            _sortProgress.value = SortProgress(isSorting = true, current = 0, total = targets.size)
            var succeeded = 0
            var skipped = 0
            var failed = 0
            var pairedSubsMoved = 0
            val removedIds = mutableSetOf<String>()
            val handledSubIds = mutableSetOf<String>()

            val seriesRuleMap = repository.getAllSeriesRules().associateBy { it.seriesKey }
            AnimeSortRepository.transferMutex.withLock {
            targets.forEachIndexed { index, item ->
                if (item.id in handledSubIds) return@forEachIndexed
                val seriesRule = repository.findSeriesRule(item.parsed, seriesRuleMap)
                if (repository.isIgnoredBySeriesRule(item.parsed, seriesRule)) {
                    skipped++
                    return@forEachIndexed
                }
                val effectiveItem = item.copy(parsed = repository.applySeriesRule(item.parsed, seriesRule))
                _sortProgress.value = SortProgress(
                    isSorting = true,
                    current = index + 1,
                    total = targets.size,
                    currentFileName = effectiveItem.parsed.seriesTitle
                )

                val dupMatch = currentDuplicates[item.id]
                val explicitAction = duplicateActions[item.id]
                if (dupMatch != null && explicitAction == DuplicateAction.SKIP) {
                    skipped++
                    return@forEachIndexed
                }

                val effectiveConflictPolicy = when (explicitAction) {
                    DuplicateAction.KEEP_BOTH -> ConflictPolicy.RENAME_SUFFIX
                    DuplicateAction.REPLACE -> ConflictPolicy.REPLACE_BETTER
                    DuplicateAction.SKIP -> ConflictPolicy.SKIP
                    null -> settings.conflictPolicy
                }
                val replaceUri = if (dupMatch != null && explicitAction == DuplicateAction.REPLACE) {
                    dupMatch.existingEpisode.uri
                } else {
                    null
                }

                when (
                    val res = repository.executeTransfer(
                        item = effectiveItem,
                        destTreeUri = destUri,
                        structure = settings.folderStructure,
                        template = settings.namingTemplate,
                        moveMode = settings.moveMode,
                        conflictPolicy = effectiveConflictPolicy,
                        batchId = batchId,
                        replaceExistingUri = replaceUri,
                        sourceTreeUri = sourceTreeUri
                    )
                ) {
                    is FileTransferResult.Success -> {
                        succeeded++
                        if (res.operation == "MOVED") removedIds += item.id

                        // Automatically pair and move/rename companion subtitle files with the video
                        if (settings.sortSubtitles && item.parsed.category == FileCategory.VIDEO) {
                            val subIds = currentPairedSubs[item.id].orEmpty()
                            for (subId in subIds) {
                                if (subId in handledSubIds) continue
                                val subItem = allInbox.firstOrNull { it.id == subId } ?: continue
                                val subOutName = EpisodeAnalyzer.buildPairedSubtitleFilename(
                                    videoOutputName = res.finalFileName,
                                    subtitleParsed = subItem.parsed,
                                    originalSubtitleName = subItem.rawFile.name
                                )
                                val subAligned = subItem.copy(
                                    parsed = subItem.parsed.copy(
                                        seriesTitle = item.parsed.seriesTitle,
                                        onlineFolderTitle = item.parsed.onlineFolderTitle,
                                        season = item.parsed.season,
                                        episode = item.parsed.episode,
                                        mediaKind = item.parsed.mediaKind
                                    )
                                )
                                val subRes = repository.executeTransfer(
                                    item = subAligned,
                                    destTreeUri = destUri,
                                    structure = settings.folderStructure,
                                    template = settings.namingTemplate,
                                    moveMode = settings.moveMode,
                                    conflictPolicy = effectiveConflictPolicy,
                                    batchId = batchId,
                                    overrideOutputName = subOutName
                                )
                                handledSubIds += subId
                                if (subRes is FileTransferResult.Success) {
                                    pairedSubsMoved++
                                    if (subRes.operation == "MOVED") removedIds += subId
                                }
                            }
                        }
                    }
                    is FileTransferResult.Skipped -> skipped++
                    is FileTransferResult.Failure -> failed++
                }
            }
            }

            _sortProgress.value = SortProgress(isSorting = false)
            if (removedIds.isNotEmpty()) {
                _inboxItems.update { list -> list.filterNot { it.id in removedIds } }
            }
            val verb = if (settings.moveMode) "sorted" else "copied"
            val summary = buildString {
                append("$succeeded $verb")
                if (pairedSubsMoved > 0) append(" + $pairedSubsMoved sub${if (pairedSubsMoved == 1) "" else "s"}")
                if (skipped > 0) append(" • $skipped skipped")
                if (failed > 0) append(" • $failed failed")
            }
            _toastEvents.emit(summary)
            scanLibrary()
        }
    }

    fun undoHistoryEntry(entry: SortHistoryEntity) {
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            if (entry.operation != "MOVED" || entry.destinationFileUri.isBlank()) return@launch
            val result = repository.safManager.undoMove(
                destFileUriString = entry.destinationFileUri,
                originalParentUriString = entry.originalParentUri,
                originalName = entry.originalName,
                destTreeUriString = settings.destTreeUri
            )
            result.onSuccess {
                repository.markHistoryUndone(entry.id)
                _toastEvents.emit("Restored ${entry.originalName}")
                scanInbox()
                scanLibrary()
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Could not undo move")
            }
        }
    }

    fun undoHistoryBatch(batchId: String) {
        if (batchId.isBlank()) return
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            val entries = repository.historyFlow.first().filter {
                it.batchId == batchId && it.operation == "MOVED" && it.destinationFileUri.isNotBlank()
            }
            if (entries.isEmpty()) return@launch
            var restored = 0
            var failed = 0
            for (entry in entries) {
                val res = repository.safManager.undoMove(
                    destFileUriString = entry.destinationFileUri,
                    originalParentUriString = entry.originalParentUri,
                    originalName = entry.originalName,
                    destTreeUriString = settings.destTreeUri
                )
                if (res.isSuccess) {
                    repository.markHistoryUndone(entry.id)
                    restored++
                } else {
                    failed++
                }
            }
            val msg = buildString {
                append("Restored $restored file${if (restored == 1) "" else "s"}")
                if (failed > 0) append(" • $failed could not undo")
            }
            _toastEvents.emit(msg)
            scanInbox()
            scanLibrary()
        }
    }

    fun cleanEmptySubfolders(targetTreeUriString: String? = null) {
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            val chosen = targetTreeUriString
                ?: _lastBatchFolderUri.value
                ?: settings.sourceTreeUri
            if (chosen.isNullOrBlank()) {
                _toastEvents.emit("No Watch or ZIP folder selected to clean")
                return@launch
            }
            val treeUri = runCatching { Uri.parse(chosen) }.getOrNull() ?: return@launch
            val protectDest = settings.destTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            val result = repository.safManager.deleteEmptySubfolders(treeUri, protectDest)
            result.onSuccess { count ->
                _toastEvents.emit(
                    if (count == 0) "No empty leftover folders found"
                    else "Removed $count empty folder${if (count == 1) "" else "s"}"
                )
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Could not clean empty folders")
            }
        }
    }

    fun scanZeroByteFiles() {
        viewModelScope.launch {
            val trees = connectedTreeUris()
            if (trees.isEmpty()) {
                _toastEvents.emit("Connect a Watch, ZIP, or Anime folder first")
                return@launch
            }
            _isScanningZeroBytes.value = true
            val res = repository.safManager.countZeroByteFiles(trees)
            _isScanningZeroBytes.value = false
            res.onSuccess { count ->
                if (count == 0) {
                    _zeroByteScanCount.value = null
                    _toastEvents.emit("No 0-byte empty files found across your folders")
                } else {
                    _zeroByteScanCount.value = count
                }
            }.onFailure { err ->
                _zeroByteScanCount.value = null
                _toastEvents.emit(err.localizedMessage ?: "Could not scan for 0-byte files")
            }
        }
    }

    fun dismissZeroByteDialog() {
        _zeroByteScanCount.value = null
    }

    fun cleanZeroByteFiles() {
        viewModelScope.launch {
            _zeroByteScanCount.value = null
            val trees = connectedTreeUris()
            if (trees.isEmpty()) return@launch
            _isScanningZeroBytes.value = true
            val res = repository.safManager.deleteZeroByteFiles(trees)
            _isScanningZeroBytes.value = false
            res.onSuccess { (found, deleted) ->
                val msg = when {
                    found == 0 -> "No 0-byte files found"
                    deleted == found -> "Deleted $deleted empty (0-byte) file${if (deleted == 1) "" else "s"}"
                    else -> "Deleted $deleted of $found empty (0-byte) files"
                }
                _toastEvents.emit(msg)
                scanLibrary()
                if (uiState.value.hasSourceAccess) scanInbox()
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Could not delete 0-byte files")
            }
        }
    }

    private suspend fun connectedTreeUris(): List<Uri> {
        val settings = repository.settingsFlow.first()
        return listOfNotNull(
            settings.sourceTreeUri,
            _lastBatchFolderUri.value,
            settings.destTreeUri
        ).distinct()
            .filter { repository.safManager.hasPersistedAccess(it) }
            .mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
    }

    fun dismissFolderMerge(pairKey: String) {
        _dismissedMergeKeys.update { it + pairKey }
    }

    fun mergeDuplicateFolders(suggestion: FolderMergeSuggestion) {
        viewModelScope.launch {
            val destStr = repository.settingsFlow.first().destTreeUri
            if (destStr.isNullOrBlank() || !repository.safManager.hasPersistedAccess(destStr)) {
                _toastEvents.emit("Connect your Anime folder first")
                return@launch
            }
            val res = repository.mergeLibraryFolders(
                destTreeUri = Uri.parse(destStr),
                sourceFolderUri = suggestion.sourceFolder.folderUri,
                targetFolderUri = suggestion.targetFolder.folderUri
            )
            res.onSuccess { (moved, failed) ->
                _dismissedMergeKeys.update { it + suggestion.pairKey }
                val msg = buildString {
                    append("Merged $moved file${if (moved == 1) "" else "s"} into \"${suggestion.targetFolder.name}\"")
                    if (failed > 0) append(" • $failed could not move")
                }
                _toastEvents.emit(msg)
                scanLibrary()
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Could not merge folders")
            }
        }
    }

    fun emitToast(message: String) {
        viewModelScope.launch { _toastEvents.emit(message) }
    }

    fun updateParserInput(input: String) {
        _parserBundle.update {
            it.copy(
                input = input,
                enriched = null,
                enrichedForInput = null,
                statusMessage = null
            )
        }
        viewModelScope.launch {
            if (repository.settingsFlow.first().onlineMalLookup) {
                scheduleParserMalLookup(input, debounceMs = 600L)
            }
        }
    }

    fun lookupParserOnMal(forceRefresh: Boolean = true) {
        val current = _parserBundle.value.input
        if (current.isBlank()) return
        scheduleParserMalLookup(current, debounceMs = 0L, forceRefresh = forceRefresh)
    }

    private fun scheduleParserMalLookup(
        input: String,
        debounceMs: Long,
        forceRefresh: Boolean = false
    ) {
        parserLookupJob?.cancel()
        if (input.isBlank()) return
        parserLookupJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val settings = repository.settingsFlow.first()
            val aliases = repository.aliasRulesFlow.first().associate { it.pattern to it.canonicalTitle }
            val ignores = repository.ignoreRulesFlow.first().map { it.pattern }
            val existingFolders = _libraryFolders.value.map { it.name }
            val baseParsed = AnimeFilenameParser.parse(
                filename = input,
                userAliases = aliases,
                existingFolders = existingFolders,
                ignorePatterns = ignores,
                translateFolderNames = settings.translateFolderNames
            )
            if (baseParsed.category == FileCategory.IGNORED || baseParsed.rawTitle.length < 2) return@launch

            _parserBundle.update { it.copy(isLookingUp = true, statusMessage = null) }
            val (enriched, outcome) = repository.lookupMalOnline(
                parsed = baseParsed,
                existingLibraryFolders = existingFolders,
                forceRefresh = forceRefresh
            )
            _parserBundle.update { current ->
                if (current.input != input) {
                    current
                } else {
                    when (outcome) {
                        is MalLookupOutcome.Found -> {
                            val r = outcome.result
                            val extras = buildList {
                                r.type?.let { add(it) }
                                r.seasonNumber?.let { add("S${it.toString().padStart(2, '0')}") }
                            }.joinToString(" • ")
                            val srcLabel = if (r.fromCache) "${r.sourceProvider} cache" else r.sourceProvider
                            current.copy(
                                enriched = enriched,
                                enrichedForInput = input,
                                isLookingUp = false,
                                statusMessage = if (extras.isNotBlank()) {
                                    "Matched on $srcLabel ($extras)"
                                } else {
                                    "Matched on $srcLabel"
                                }
                            )
                        }
                        is MalLookupOutcome.NotFound -> current.copy(
                            isLookingUp = false,
                            statusMessage = "No exact online match — using offline parser"
                        )
                        is MalLookupOutcome.Error -> current.copy(
                            isLookingUp = false,
                            statusMessage = outcome.message
                        )
                    }
                }
            }
        }
    }

    fun addAliasRule(pattern: String, canonicalTitle: String) {
        viewModelScope.launch {
            repository.addAliasRule(pattern, canonicalTitle)
            _toastEvents.emit("Alias rule added")
            if (uiState.value.hasSourceAccess) scanInbox()
        }
    }

    fun deleteAliasRule(id: Long) {
        viewModelScope.launch { repository.deleteAliasRule(id) }
    }

    fun addIgnoreRule(pattern: String) {
        viewModelScope.launch {
            repository.addIgnoreRule(pattern)
            _toastEvents.emit("Ignore rule added")
            if (uiState.value.hasSourceAccess) scanInbox()
        }
    }

    fun deleteIgnoreRule(id: Long) {
        viewModelScope.launch { repository.deleteIgnoreRule(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _toastEvents.emit("Sort history cleared")
        }
    }

    fun clearMalCache() {
        viewModelScope.launch {
            repository.clearMalCache()
            _toastEvents.emit("MyAnimeList cache cleared")
        }
    }

    fun setNamingTemplate(template: NamingTemplate) = viewModelScope.launch {
        repository.preferences.setNamingTemplate(template)
    }

    fun setFolderStructure(structure: FolderStructure) = viewModelScope.launch {
        repository.preferences.setFolderStructure(structure)
    }

    fun setMoveMode(move: Boolean) = viewModelScope.launch {
        repository.preferences.setMoveMode(move)
    }

    fun setIncludeSubfolders(include: Boolean) = viewModelScope.launch {
        repository.preferences.setIncludeSubfolders(include)
        if (uiState.value.hasSourceAccess) scanInbox()
    }

    fun setSortSubtitles(sort: Boolean) = viewModelScope.launch {
        repository.preferences.setSortSubtitles(sort)
        if (uiState.value.hasSourceAccess) scanInbox()
    }

    fun setTranslateFolderNames(translate: Boolean) = viewModelScope.launch {
        repository.preferences.setTranslateFolderNames(translate)
        val currentQueue = _inboxItems.value
        if (currentQueue.isNotEmpty()) {
            val aliases = repository.aliasRulesFlow.first().associate { it.pattern to it.canonicalTitle }
            val ignores = repository.ignoreRulesFlow.first().map { it.pattern }
            val existingFolders = _libraryFolders.value.map { it.name }
            _inboxItems.value = currentQueue.map { item ->
                val reparsed = AnimeFilenameParser.parse(
                    filename = item.rawFile.name,
                    userAliases = aliases,
                    existingFolders = existingFolders,
                    ignorePatterns = ignores,
                    translateFolderNames = translate
                )
                item.copy(parsed = reparsed)
            }
            if (repository.settingsFlow.first().onlineMalLookup) {
                enrichQueueWithMal()
            }
        }
    }

    fun setOnlineMalLookup(enabled: Boolean) = viewModelScope.launch {
        repository.preferences.setOnlineMalLookup(enabled)
        if (enabled) {
            scheduleParserMalLookup(_parserBundle.value.input, debounceMs = 0L)
            enrichQueueWithMal()
        } else {
            parserLookupJob?.cancel()
            queueEnrichJob?.cancel()
            _parserBundle.update { it.copy(enriched = null, enrichedForInput = null, isLookingUp = false, statusMessage = null) }
            _isEnrichingQueue.value = false
        }
    }

    fun setOnlineTitleFolderOnly(folderOnly: Boolean) = viewModelScope.launch {
        repository.preferences.setOnlineTitleFolderOnly(folderOnly)
        if (repository.settingsFlow.first().onlineMalLookup) {
            scheduleParserMalLookup(_parserBundle.value.input, debounceMs = 0L, forceRefresh = false)
            if (_inboxItems.value.isNotEmpty()) enrichQueueWithMal()
        }
    }

    fun setConflictPolicy(policy: ConflictPolicy) = viewModelScope.launch {
        repository.preferences.setConflictPolicy(policy)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        repository.preferences.setThemeMode(mode)
    }

    fun onWallpaperPicked(uri: Uri) = viewModelScope.launch {
        val currentSettings = repository.settingsFlow.first()
        val slotId = System.currentTimeMillis().toString()
        val slotResult = WallpaperThemeManager.saveWallpaperSlotFromUri(repository.appContext, uri, slotId)
        slotResult.onSuccess { slotPath ->
            val newSlot = WallpaperSlot(id = slotId, path = slotPath, addedAt = System.currentTimeMillis())
            val existingSlots = currentSettings.wallpaperSlots.toMutableList()
            if (existingSlots.size >= WallpaperSlot.MAX_SLOTS) {
                val removed = existingSlots.removeAt(0)
                WallpaperThemeManager.deleteWallpaperSlot(removed.path)
            }
            existingSlots.add(newSlot)
            repository.preferences.setWallpaperSlots(existingSlots)
            repository.preferences.setWallpaperLastRotatedAt(System.currentTimeMillis())

            val activePath = WallpaperThemeManager.copySlotToActiveWallpaper(repository.appContext, slotPath)
                .getOrDefault(slotPath)
            val palette = WallpaperThemeManager.extractPalette(activePath)
            _wallpaperPalette.value = palette
            repository.preferences.setWallpaperPath(activePath)

            val iconMsg = maybeAutoMatchIcon(palette, currentSettings.autoMatchIconToWallpaper)
            refreshHomeWidget(overrideWallpaperPath = activePath, overridePalette = palette)
            _toastEvents.emit(
                if (iconMsg != null) "Wallpaper applied • $iconMsg"
                else "Wallpaper applied & UI colors updated"
            )
        }.onFailure { err ->
            _toastEvents.emit(err.localizedMessage ?: "Could not load wallpaper image")
        }
    }

    fun selectWallpaperSlot(slot: WallpaperSlot) = viewModelScope.launch {
        val currentSettings = repository.settingsFlow.first()
        val activeRes = WallpaperThemeManager.copySlotToActiveWallpaper(repository.appContext, slot.path)
        activeRes.onSuccess { activePath ->
            val palette = WallpaperThemeManager.extractPalette(activePath)
            _wallpaperPalette.value = palette
            repository.preferences.setWallpaperPath(activePath)
            repository.preferences.setWallpaperLastRotatedAt(System.currentTimeMillis())
            val iconMsg = maybeAutoMatchIcon(palette, currentSettings.autoMatchIconToWallpaper)
            refreshHomeWidget(overrideWallpaperPath = activePath, overridePalette = palette)
            _toastEvents.emit(
                if (iconMsg != null) "Switched wallpaper • $iconMsg"
                else "Wallpaper switched"
            )
        }.onFailure {
            _toastEvents.emit("Saved wallpaper image is missing")
        }
    }

    fun removeWallpaperSlot(slot: WallpaperSlot) = viewModelScope.launch {
        val currentSettings = repository.settingsFlow.first()
        WallpaperThemeManager.deleteWallpaperSlot(slot.path)
        val updated = currentSettings.wallpaperSlots.filterNot { it.id == slot.id }
        repository.preferences.setWallpaperSlots(updated)
        if (updated.isEmpty()) {
            removeWallpaper()
        } else {
            val next = updated.last()
            val activePath = WallpaperThemeManager.copySlotToActiveWallpaper(repository.appContext, next.path)
                .getOrDefault(next.path)
            val palette = WallpaperThemeManager.extractPalette(activePath)
            _wallpaperPalette.value = palette
            repository.preferences.setWallpaperPath(activePath)
            refreshHomeWidget(overrideWallpaperPath = activePath, overridePalette = palette)
            _toastEvents.emit("Removed wallpaper from rotation")
        }
    }

    fun rotateToNextWallpaper() = viewModelScope.launch {
        val settings = repository.settingsFlow.first()
        val rotated = rotateToNextWallpaperInternal(settings, silent = false)
        if (rotated == null) {
            _toastEvents.emit("Add at least 2 wallpapers to rotate")
        }
    }

    private suspend fun rotateToNextWallpaperInternal(settings: UserSettings, silent: Boolean): String? {
        val slots = settings.wallpaperSlots.filter { java.io.File(it.path).exists() }
        if (slots.size < 2) return null
        val currentBytes = settings.wallpaperPath?.let { p ->
            runCatching { java.io.File(p).length() }.getOrDefault(-1L)
        } ?: -1L
        val currentIdx = slots.indexOfFirst { java.io.File(it.path).length() == currentBytes }
        val nextSlot = slots[(currentIdx + 1) % slots.size]
        val activePath = WallpaperThemeManager.copySlotToActiveWallpaper(repository.appContext, nextSlot.path)
            .getOrNull() ?: return null
        val palette = WallpaperThemeManager.extractPalette(activePath)
        _wallpaperPalette.value = palette
        repository.preferences.setWallpaperPath(activePath)
        repository.preferences.setWallpaperLastRotatedAt(System.currentTimeMillis())
        val iconMsg = maybeAutoMatchIcon(palette, settings.autoMatchIconToWallpaper)
        refreshHomeWidget(overrideWallpaperPath = activePath, overridePalette = palette)
        if (!silent) {
            _toastEvents.emit(
                if (iconMsg != null) "Rotated wallpaper • $iconMsg"
                else "Rotated to next wallpaper"
            )
        }
        return activePath
    }

    private suspend fun maybeAutoMatchIcon(palette: WallpaperPalette?, enabled: Boolean): String? {
        if (!enabled || palette == null) return null
        val matched = AppIconManager.matchIconForColor(palette.primarySeed)
        repository.preferences.setAppIconStyle(matched)
        val ok = AppIconManager.applyIcon(repository.appContext, matched)
        return if (ok) "icon matched to ${matched.label}" else null
    }

    fun removeWallpaper() = viewModelScope.launch {
        val currentSettings = repository.settingsFlow.first()
        currentSettings.wallpaperSlots.forEach { WallpaperThemeManager.deleteWallpaperSlot(it.path) }
        repository.preferences.setWallpaperSlots(emptyList())
        WallpaperThemeManager.deleteWallpaper(repository.appContext)
        _wallpaperPalette.value = null
        repository.preferences.setWallpaperPath(null)
        refreshHomeWidget(overrideWallpaperPath = "", overridePalette = null)
        _toastEvents.emit("Wallpaper removed — default theme restored")
    }

    fun setWallpaperMatchColors(match: Boolean) = viewModelScope.launch {
        repository.preferences.setWallpaperMatchColors(match)
        refreshHomeWidget()
    }

    fun setWallpaperDimAlpha(alpha: Float) = viewModelScope.launch {
        repository.preferences.setWallpaperDimAlpha(alpha)
    }

    fun setWallpaperBlurDp(blurDp: Float) = viewModelScope.launch {
        repository.preferences.setWallpaperBlurDp(blurDp)
    }

    fun setWallpaperRotationMode(mode: WallpaperRotationMode) = viewModelScope.launch {
        repository.preferences.setWallpaperRotationMode(mode)
        _toastEvents.emit("Wallpaper rotation: ${mode.label}")
    }

    fun setAccentPreset(preset: AccentPreset) = viewModelScope.launch {
        repository.preferences.setAccentPreset(preset)
        refreshHomeWidget()
    }

    fun setOledPureBlack(enabled: Boolean) = viewModelScope.launch {
        repository.preferences.setOledPureBlack(enabled)
    }

    fun setCardOpacity(opacity: Float) = viewModelScope.launch {
        repository.preferences.setCardOpacity(opacity)
    }

    fun setCardCornerRadiusDp(radiusDp: Int) = viewModelScope.launch {
        repository.preferences.setCardCornerRadiusDp(radiusDp)
    }

    fun setLibraryDensity(density: LibraryDensity) = viewModelScope.launch {
        repository.preferences.setLibraryDensity(density)
    }

    fun setLibraryViewMode(mode: LibraryViewMode) = viewModelScope.launch {
        repository.preferences.setLibraryViewMode(mode)
    }

    fun setStartupTab(tab: StartupTab) = viewModelScope.launch {
        repository.preferences.setStartupTab(tab)
        _toastEvents.emit("Opens on ${tab.label} tab")
    }

    fun setUiFontStyle(style: UiFontStyle) = viewModelScope.launch {
        repository.preferences.setUiFontStyle(style)
    }

    fun setAutoMatchIconToWallpaper(enabled: Boolean) = viewModelScope.launch {
        repository.preferences.setAutoMatchIconToWallpaper(enabled)
        if (enabled && _wallpaperPalette.value != null) {
            val iconMsg = maybeAutoMatchIcon(_wallpaperPalette.value, true)
            _toastEvents.emit(iconMsg ?: "Icon auto-matching enabled")
        } else {
            _toastEvents.emit(
                if (enabled) "Icon will auto-match when you set a wallpaper"
                else "Manual app icon selection enabled"
            )
        }
    }

    fun setAppIconStyle(style: AppIconStyle) = viewModelScope.launch {
        repository.preferences.setAppIconStyle(style)
        val ok = AppIconManager.applyIcon(repository.appContext, style)
        _toastEvents.emit(
            if (ok) "App icon set to ${style.label} (launcher may briefly refresh)"
            else "Could not switch app icon"
        )
    }

    fun refreshHomeWidget(
        overrideWallpaperPath: String? = null,
        overridePalette: WallpaperPalette? = null
    ) = viewModelScope.launch {
        val settings = repository.settingsFlow.first()
        val folders = _libraryFolders.value
        val watchedKeys = repository.watchedEpisodesFlow.first().mapTo(HashSet()) { it.episodeKey }
        val pendingCount = repository.getActivePendingWatch().size
        val effectiveWallpaper = overrideWallpaperPath ?: settings.wallpaperPath
        val effectivePalette = overridePalette ?: _wallpaperPalette.value

        val accentArgb = if (!effectiveWallpaper.isNullOrBlank() && settings.wallpaperMatchColors && effectivePalette != null) {
            effectivePalette.primarySeed.toArgb()
        } else {
            settings.accentPreset.primaryHex.toInt()
        }

        // Prioritize pending Auto-Watch downloads if any, otherwise show Next Unwatched episode!
        val nextUpPair = folders.firstNotNullOfOrNull { folder ->
            val nextEp = folder.episodes.firstOrNull { ep ->
                val ext = ep.name.substringAfterLast('.', "").lowercase()
                ext in AnimeFilenameParser.VIDEO_EXTENSIONS &&
                    LibraryStatsCalculator.buildWatchedKey(folder.name, ep.name) !in watchedKeys
            }
            nextEp?.let { folder to it }
        }

        val (title, subtitle, badge, route) = when {
            pendingCount > 0 -> listOf(
                "$pendingCount episode${if (pendingCount == 1) "" else "s"} ready to sort",
                "Tap to review or auto-sort incoming downloads",
                "$pendingCount pending",
                "auto"
            )
            nextUpPair != null -> listOf(
                nextUpPair.first.name,
                nextUpPair.second.name.substringBeforeLast('.'),
                "${folders.size} series",
                "library"
            )
            folders.isNotEmpty() -> listOf(
                "All caught up!",
                "${folders.size} series organized in your library",
                "Library",
                "library"
            )
            else -> listOf(
                "Ready to sort",
                "Open AnimeSort to organize or watch episodes",
                "Sort",
                "sort"
            )
        }

        AnimeSortWidgetProvider.saveSnapshotAndRefresh(
            context = repository.appContext,
            title = title,
            subtitle = subtitle,
            badge = badge,
            openRoute = route,
            wallpaperPath = effectiveWallpaper,
            accentColorArgb = accentArgb
        )
    }

    fun setSubtitleStyle(style: SubtitleStyleSettings) = viewModelScope.launch {
        repository.preferences.setSubtitleStyle(style)
    }

    fun setPlayerSkipOpSeconds(seconds: Int) = viewModelScope.launch {
        repository.preferences.setPlayerSkipOpSeconds(seconds)
    }

    fun setPlayerAutoPlayNext(enabled: Boolean) = viewModelScope.launch {
        repository.preferences.setPlayerAutoPlayNext(enabled)
    }

    // -------------------------------------------------------------------------
    // Sort Queue Clear / Remove / Undo
    // -------------------------------------------------------------------------
    fun clearInbox() {
        val snapshot = _inboxItems.value
        if (snapshot.isEmpty()) return
        queueEnrichJob?.cancel()
        _isEnrichingQueue.value = false
        lastClearedInboxSnapshot = snapshot
        _inboxItems.value = emptyList()
        viewModelScope.launch {
            _undoClearEvents.emit(snapshot.size)
        }
    }

    fun restoreLastClearedInbox() {
        if (lastClearedInboxSnapshot.isNotEmpty()) {
            _inboxItems.value = lastClearedInboxSnapshot
            lastClearedInboxSnapshot = emptyList()
        }
    }

    fun removeInboxItem(id: String) {
        _inboxItems.update { list -> list.filterNot { it.id == id } }
    }

    // -------------------------------------------------------------------------
    // Auto-Watch Background Monitor Actions
    // -------------------------------------------------------------------------
    fun setAutoWatchEnabled(enabled: Boolean) = viewModelScope.launch {
        val settings = repository.settingsFlow.first()
        repository.preferences.setAutoWatchEnabled(enabled)
        if (!enabled) {
            repository.preferences.setAutoWatchStopAtMs(0L)
            AutoWatchScheduler.cancelAutoStop(repository.appContext)
            AutoWatchScheduler.syncPeriodicScan(
                context = repository.appContext,
                enabled = false,
                intervalMinutes = settings.autoWatchIntervalMinutes
            )
            _toastEvents.emit("Auto-Watch paused")
        } else {
            AutoWatchScheduler.syncPeriodicScan(
                context = repository.appContext,
                enabled = true,
                intervalMinutes = settings.autoWatchIntervalMinutes
            )
            val startedRealtime = AutoWatchScheduler.startWatcherService(repository.appContext)
            if (settings.autoWatchStopAtMs > System.currentTimeMillis()) {
                AutoWatchScheduler.scheduleAutoStop(repository.appContext, settings.autoWatchStopAtMs)
            }
            _toastEvents.emit(
                if (startedRealtime) "Live Auto-Watch active (notifies when downloads finish)"
                else "Auto-Watch scheduled (every ${formatInterval(settings.autoWatchIntervalMinutes)})"
            )
        }
    }

    fun setAutoWatchTimerMinutes(minutes: Int) = viewModelScope.launch {
        if (minutes <= 0) {
            repository.preferences.setAutoWatchStopAtMs(0L)
            AutoWatchScheduler.cancelAutoStop(repository.appContext)
            if (repository.settingsFlow.first().autoWatchEnabled) {
                AutoWatchScheduler.refreshWatcherNotification(repository.appContext)
            }
            _toastEvents.emit("Auto-stop timer cleared")
        } else {
            val stopAt = System.currentTimeMillis() + minutes * 60_000L
            repository.preferences.setAutoWatchStopAtMs(stopAt)
            AutoWatchScheduler.scheduleAutoStop(repository.appContext, stopAt)
            if (repository.settingsFlow.first().autoWatchEnabled) {
                AutoWatchScheduler.refreshWatcherNotification(repository.appContext)
            }
            _toastEvents.emit("Auto-Watch will stop in ${formatInterval(minutes)}")
        }
    }

    fun setAutoWatchMode(mode: AutoWatchMode) = viewModelScope.launch {
        repository.preferences.setAutoWatchMode(mode)
        _toastEvents.emit("Mode: ${mode.title}")
    }

    fun setAutoWatchIntervalMinutes(minutes: Int) = viewModelScope.launch {
        repository.preferences.setAutoWatchIntervalMinutes(minutes)
        val settings = repository.settingsFlow.first()
        if (settings.autoWatchEnabled) {
            AutoWatchScheduler.syncPeriodicScan(
                context = repository.appContext,
                enabled = true,
                intervalMinutes = minutes
            )
        }
    }

    fun triggerAutoWatchScanNow() {
        AutoWatchScheduler.enqueueScanNow(repository.appContext)
        viewModelScope.launch {
            _toastEvents.emit("Background scan started…")
        }
    }

    fun sortPendingWatchNow(fileUri: String? = null) {
        viewModelScope.launch {
            if (!uiState.value.hasDestAccess) {
                _toastEvents.emit("Connect your Anime folder first")
                return@launch
            }
            _isRunningWatchSort.value = true
            val (succeeded, skipped, failed) = repository.sortPendingWatchItems(
                targetUris = fileUri?.let { listOf(it) }
            )
            _isRunningWatchSort.value = false
            AutoWatchNotifications.cancelWatchNotification(repository.appContext)
            val msg = buildString {
                append("Sorted $succeeded file${if (succeeded == 1) "" else "s"}")
                if (skipped > 0) append(", $skipped skipped")
                if (failed > 0) append(", $failed failed")
            }
            repository.preferences.setLastAutoWatchStatus(System.currentTimeMillis(), msg)
            _toastEvents.emit(msg)
            if (succeeded > 0) scanLibrary()
        }
    }

    fun dismissPendingWatchItem(fileUri: String) = viewModelScope.launch {
        repository.dismissPendingWatchItem(fileUri)
    }

    fun dismissAllPendingWatch() = viewModelScope.launch {
        repository.dismissAllPendingWatchItems()
        AutoWatchNotifications.cancelWatchNotification(repository.appContext)
        _toastEvents.emit("Cleared incoming watchlist")
    }

    fun resetPendingWatchHistory() = viewModelScope.launch {
        repository.clearAllPendingWatchHistory()
        _toastEvents.emit("Watch history reset — next scan will re-check all files")
    }

    fun sendPendingWatchToSortQueue(onOpenSort: () -> Unit) = viewModelScope.launch {
        val pending = repository.getActivePendingWatch()
        if (pending.isEmpty()) return@launch
        val settings = repository.settingsFlow.first()
        val aliases = repository.aliasRulesFlow.first().associate { it.pattern to it.canonicalTitle }
        val ignores = repository.ignoreRulesFlow.first().map { it.pattern }
        val existingFolders = _libraryFolders.value.map { it.name }
        val queued = pending.map { entity ->
            val parsed = AnimeFilenameParser.parse(
                filename = entity.fileName,
                userAliases = aliases,
                existingFolders = existingFolders,
                ignorePatterns = ignores,
                translateFolderNames = settings.translateFolderNames
            ).let { p ->
                if (entity.posterUrl != null) p.copy(posterUrl = entity.posterUrl) else p
            }
            ScannedInboxItem(
                id = entity.fileUri,
                rawFile = RawFileEntry(
                    uri = Uri.parse(entity.fileUri),
                    parentUri = Uri.parse(entity.parentUri),
                    name = entity.fileName,
                    mimeType = entity.mimeType,
                    sizeBytes = entity.sizeBytes,
                    lastModified = entity.detectedAt,
                    relativeSubdir = ""
                ),
                parsed = parsed,
                isSelected = true
            )
        }
        _inboxItems.value = queued
        if (settings.onlineMalLookup) enrichQueueWithMal()
        onOpenSort()
    }

    // -------------------------------------------------------------------------
    // Watched Episode Tracker & Per-Series Rules
    // -------------------------------------------------------------------------
    fun toggleEpisodeWatched(seriesName: String, fileName: String) {
        viewModelScope.launch {
            val key = LibraryStatsCalculator.buildWatchedKey(seriesName, fileName)
            val currentlyWatched = key in uiState.value.watchedKeys
            repository.toggleEpisodeWatched(seriesName, fileName, currentlyWatched)
            refreshHomeWidget()
        }
    }

    fun markEpisodeWatched(seriesName: String, fileName: String) {
        viewModelScope.launch {
            repository.markEpisodeWatched(seriesName, fileName)
            refreshHomeWidget()
        }
    }

    fun savePlaybackPosition(seriesName: String, fileName: String, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            repository.savePlaybackPosition(seriesName, fileName, positionMs, durationMs)
        }
    }

    suspend fun getPlaybackPositionMs(seriesName: String, fileName: String): Long {
        return repository.getPlaybackPosition(seriesName, fileName)?.positionMs ?: 0L
    }

    fun saveSeriesRule(rule: SeriesRuleEntity) {
        viewModelScope.launch {
            repository.saveSeriesRule(rule)
            _toastEvents.emit("Saved rule for ${rule.seriesName}")
        }
    }

    fun deleteSeriesRule(seriesKey: String) {
        viewModelScope.launch {
            repository.deleteSeriesRule(seriesKey)
            _toastEvents.emit("Series rule removed")
        }
    }

    // -------------------------------------------------------------------------
    // ZIP Archive Auto-Extractor
    // -------------------------------------------------------------------------
    fun onZipFilePicked(zipUri: Uri) {
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            val targetStr = settings.sourceTreeUri?.takeIf { repository.safManager.hasPersistedAccess(it) }
                ?: settings.destTreeUri?.takeIf { repository.safManager.hasPersistedAccess(it) }
            if (targetStr == null) {
                _toastEvents.emit("Connect a Watch or Anime folder first before extracting ZIPs")
                return@launch
            }
            val targetTreeUri = Uri.parse(targetStr)
            val meta = repository.safManager.readPickedDocuments(listOf(zipUri)).firstOrNull()
            val zipName = meta?.name ?: "anime_batch.zip"
            val allowedExt = if (settings.sortSubtitles) {
                AnimeFilenameParser.VIDEO_EXTENSIONS + AnimeFilenameParser.SUBTITLE_EXTENSIONS
            } else {
                AnimeFilenameParser.VIDEO_EXTENSIONS
            }

            _isExtractingZip.value = true
            _zipExtractStatus.value = "Opening $zipName…"

            val res = repository.zipExtractor.extractToFolder(
                zipUri = zipUri,
                zipDisplayName = zipName,
                targetTreeUri = targetTreeUri,
                allowedExtensions = allowedExt,
                onProgress = { count, currentFile ->
                    _zipExtractStatus.value = "Extracted $count: $currentFile"
                }
            )
            _isExtractingZip.value = false
            _zipExtractStatus.value = ""

            res.onSuccess { extracted ->
                if (extracted.extractedEntries.isEmpty()) {
                    _toastEvents.emit("No anime videos or subtitles found inside $zipName")
                    return@onSuccess
                }
                val aliases = repository.aliasRulesFlow.first().associate { it.pattern to it.canonicalTitle }
                val ignores = repository.ignoreRulesFlow.first().map { it.pattern }
                val existingFolders = _libraryFolders.value.map { it.name }
                val newItems = extracted.extractedEntries.map { raw ->
                    val parsed = AnimeFilenameParser.parse(
                        filename = raw.name,
                        userAliases = aliases,
                        existingFolders = existingFolders,
                        ignorePatterns = ignores,
                        translateFolderNames = settings.translateFolderNames
                    )
                    val autoSelected = parsed.category != FileCategory.IGNORED && parsed.confidenceScore >= 55
                    ScannedInboxItem(
                        id = raw.uri.toString(),
                        rawFile = raw,
                        parsed = parsed,
                        isSelected = autoSelected
                    )
                }
                _inboxItems.update { existing ->
                    val existingIds = existing.map { it.id }.toSet()
                    newItems.filterNot { it.id in existingIds } + existing
                }
                val msg = buildString {
                    append("Extracted ${extracted.extractedEntries.size} file${if (extracted.extractedEntries.size == 1) "" else "s"} from $zipName")
                    if (extracted.skippedCount > 0) append(" (${extracted.skippedCount} skipped)")
                }
                _toastEvents.emit(msg)
                if (settings.onlineMalLookup) {
                    enrichQueueWithMal()
                }
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Failed to extract $zipName")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Batch Rename Existing Library
    // -------------------------------------------------------------------------
    fun prepareBatchRename() {
        viewModelScope.launch {
            val folders = _libraryFolders.value
            if (folders.isEmpty()) {
                _toastEvents.emit("No library folders to rename yet")
                return@launch
            }
            val settings = repository.settingsFlow.first()
            val aliases = repository.aliasRulesFlow.first().associate { it.pattern to it.canonicalTitle }
            val rulesMap = repository.getAllSeriesRules().associateBy { it.seriesKey }
            val plan = BatchRenamePlanner.buildPlan(
                folders = folders,
                structure = settings.folderStructure,
                template = settings.namingTemplate,
                translateFolderNames = settings.translateFolderNames,
                userAliases = aliases,
                seriesRules = rulesMap
            )
            if (plan.isEmpty()) {
                _toastEvents.emit("All library files already match your current naming rules")
            } else {
                _batchRenamePlan.value = plan
            }
        }
    }

    fun dismissBatchRename() {
        if (!_isBatchRenaming.value) {
            _batchRenamePlan.value = emptyList()
        }
    }

    fun executeBatchRename() {
        viewModelScope.launch {
            val plan = _batchRenamePlan.value
            if (plan.isEmpty()) return@launch
            val settings = repository.settingsFlow.first()
            val destStr = settings.destTreeUri
            if (destStr.isNullOrBlank() || !repository.safManager.hasPersistedAccess(destStr)) {
                _toastEvents.emit("Connect your Anime folder first")
                _batchRenamePlan.value = emptyList()
                return@launch
            }
            val destUri = Uri.parse(destStr)
            _isBatchRenaming.value = true
            _batchRenameProgress.value = 0 to plan.size
            var renamed = 0
            var skipped = 0
            var failed = 0

            AnimeSortRepository.transferMutex.withLock {
                plan.forEachIndexed { idx, item ->
                    _batchRenameProgress.value = (idx + 1) to plan.size
                    val res = repository.safManager.relocateLibraryFile(
                        destTreeUri = destUri,
                        episodeUri = item.episode.uri,
                        currentSeriesName = item.seriesFolderName,
                        currentSubfolderName = item.episode.subfolderName,
                        targetRelativeFolder = item.targetRelativeFolder,
                        targetFileName = item.targetFileName
                    )
                    when (res) {
                        is FileTransferResult.Success -> renamed++
                        is FileTransferResult.Skipped -> skipped++
                        is FileTransferResult.Failure -> failed++
                    }
                }
            }
            runCatching { repository.safManager.deleteEmptySubfolders(destUri, null) }

            _isBatchRenaming.value = false
            _batchRenamePlan.value = emptyList()
            val summary = buildString {
                append("Renamed $renamed file${if (renamed == 1) "" else "s"}")
                if (skipped > 0) append(" • $skipped unchanged")
                if (failed > 0) append(" • $failed failed")
            }
            _toastEvents.emit(summary)
            scanLibrary()
        }
    }

    // -------------------------------------------------------------------------
    // Backup & Restore Settings / Rules
    // -------------------------------------------------------------------------
    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val res = repository.backupRestoreManager.exportToUri(uri)
            res.onSuccess { count ->
                _toastEvents.emit("Backup saved ($count rules & watched entries)")
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Failed to export backup")
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val res = repository.backupRestoreManager.importFromUri(uri)
            res.onSuccess { summary ->
                val msg = "Restored ${summary.aliasesRestored} aliases, ${summary.ignoresRestored} ignores, ${summary.seriesRulesRestored} series rules, ${summary.watchedRestored} watched"
                _toastEvents.emit(msg)
                val s = repository.settingsFlow.first()
                if (repository.safManager.hasPersistedAccess(s.destTreeUri)) scanLibrary()
                if (repository.safManager.hasPersistedAccess(s.sourceTreeUri)) scanInbox()
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Failed to restore backup")
            }
        }
    }

    private fun formatInterval(minutes: Int): String = when {
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes}m"
    }

    // -------------------------------------------------------------------------
    // Per-Video Playback Prefs & AniSkip OP/ED Detection
    // -------------------------------------------------------------------------
    suspend fun getVideoPlaybackPrefs(seriesName: String, fileName: String): VideoPlaybackPrefsEntity? =
        repository.getVideoPlaybackPrefs(seriesName, fileName)

    fun saveVideoPlaybackPrefs(prefs: VideoPlaybackPrefsEntity) {
        viewModelScope.launch {
            repository.saveVideoPlaybackPrefs(prefs)
        }
    }

    suspend fun getSkipTimesForEpisode(
        seriesName: String,
        fileName: String,
        episodeLengthSec: Double
    ): SkipInterval? = repository.getSkipTimesForEpisode(seriesName, fileName, episodeLengthSec)

    // -------------------------------------------------------------------------
    // Trash (1-Day Countdown Bin)
    // -------------------------------------------------------------------------
    fun deleteEpisodesToTrash(items: List<Pair<String, LibraryEpisode>>, removeEmptyFolderUri: Uri? = null) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            _isTrashBusy.value = true
            var moved = 0
            var failed = 0
            for ((seriesName, ep) in items) {
                val res = repository.moveEpisodeToTrash(seriesName, ep)
                if (res.isSuccess) moved++ else failed++
            }
            if (removeEmptyFolderUri != null) {
                val destStr = repository.settingsFlow.first().destTreeUri
                if (!destStr.isNullOrBlank()) {
                    repository.safManager.deleteFolderIfEmpty(Uri.parse(destStr), removeEmptyFolderUri)
                }
            }
            _isTrashBusy.value = false
            val msg = buildString {
                append("Moved $moved item${if (moved == 1) "" else "s"} to Trash (24h)")
                if (failed > 0) append(" • $failed failed")
            }
            _toastEvents.emit(msg)
            scanLibrary()
        }
    }

    fun deleteFolderToTrash(folder: LibrarySeriesFolder) {
        val pairs = folder.episodes.map { folder.name to it }
        if (pairs.isEmpty()) {
            viewModelScope.launch {
                val destStr = repository.settingsFlow.first().destTreeUri
                if (!destStr.isNullOrBlank()) {
                    val ok = repository.safManager.deleteFolderIfEmpty(Uri.parse(destStr), folder.folderUri)
                    _toastEvents.emit(if (ok) "Removed empty folder \"${folder.name}\"" else "Could not remove folder")
                    scanLibrary()
                }
            }
            return
        }
        deleteEpisodesToTrash(pairs, removeEmptyFolderUri = folder.folderUri)
    }

    fun restoreTrashItem(item: TrashItemEntity) {
        viewModelScope.launch {
            val destStr = repository.settingsFlow.first().destTreeUri
            if (destStr.isNullOrBlank() || !repository.safManager.hasPersistedAccess(destStr)) {
                _toastEvents.emit("Connect your Anime folder before restoring")
                return@launch
            }
            _isTrashBusy.value = true
            val res = repository.restoreTrashItem(item, Uri.parse(destStr))
            _isTrashBusy.value = false
            res.onSuccess {
                _toastEvents.emit("Restored ${item.fileName}")
                scanLibrary()
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Restore failed")
            }
        }
    }

    fun deleteTrashItemPermanently(item: TrashItemEntity) {
        viewModelScope.launch {
            repository.deleteTrashItemPermanently(item)
            _toastEvents.emit("Permanently deleted ${item.fileName}")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val count = repository.emptyTrash()
            _toastEvents.emit(if (count > 0) "Emptied Trash ($count item${if (count == 1) "" else "s"})" else "Trash is already empty")
        }
    }

    fun purgeExpiredTrashNow() {
        viewModelScope.launch {
            repository.purgeExpiredTrash()
        }
    }

    // -------------------------------------------------------------------------
    // SortHide Encrypted Vault
    // -------------------------------------------------------------------------
    fun setupVaultLock(lockType: VaultLockType, secret: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            if (secret.length < 4 || lockType == VaultLockType.NONE) {
                onDone(false)
                return@launch
            }
            val salt = repository.vaultCryptoManager.generateSaltBase64()
            val hash = repository.vaultCryptoManager.computeVerifierHash(secret, salt)
            repository.preferences.setVaultLock(lockType, salt, hash)
            activeVaultSecret = secret
            _vaultUnlocked.value = true
            _promptVaultSetup.value = false
            _toastEvents.emit("SortHide Vault lock created (${lockType.label})")
            val pending = pendingHideTargets
            if (pending.isNotEmpty()) {
                pendingHideTargets = emptyList()
                hideEpisodesToVaultInternal(pending, secret)
            }
            onDone(true)
        }
    }

    fun unlockVault(secret: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val s = repository.settingsFlow.first()
            if (!s.hasVaultLock) {
                onResult(false)
                return@launch
            }
            val ok = repository.vaultCryptoManager.verifySecret(secret, s.vaultSaltBase64, s.vaultHashBase64)
            if (ok) {
                activeVaultSecret = secret
                _vaultUnlocked.value = true
                val pending = pendingHideTargets
                if (pending.isNotEmpty()) {
                    pendingHideTargets = emptyList()
                    hideEpisodesToVaultInternal(pending, secret)
                }
            }
            onResult(ok)
        }
    }

    fun lockVault() {
        activeVaultSecret = null
        _vaultUnlocked.value = false
        repository.vaultCryptoManager.wipeAllTempPlaybackFiles()
    }

    fun dismissVaultSetupPrompt() {
        pendingHideTargets = emptyList()
        _promptVaultSetup.value = false
    }

    fun hideEpisodesToVault(items: List<Pair<String, LibraryEpisode>>, onRequireUnlockOrSetup: () -> Unit = {}) {
        if (items.isEmpty()) return
        val secret = activeVaultSecret
        if (_vaultUnlocked.value && !secret.isNullOrBlank()) {
            viewModelScope.launch { hideEpisodesToVaultInternal(items, secret) }
        } else {
            pendingHideTargets = items
            _promptVaultSetup.value = true
            onRequireUnlockOrSetup()
        }
    }

    private suspend fun hideEpisodesToVaultInternal(items: List<Pair<String, LibraryEpisode>>, secret: String) {
        _isVaultBusy.value = true
        var hidden = 0
        var failed = 0
        for ((seriesName, ep) in items) {
            val res = repository.hideEpisodeToVault(seriesName, ep, secret)
            if (res.isSuccess) hidden++ else failed++
        }
        _isVaultBusy.value = false
        val msg = buildString {
            append("Encrypted & moved $hidden file${if (hidden == 1) "" else "s"} to SortHide Vault")
            if (failed > 0) append(" • $failed failed")
        }
        _toastEvents.emit(msg)
        scanLibrary()
    }

    fun playVaultItem(item: VaultItemEntity, onReady: (File) -> Unit) {
        val secret = activeVaultSecret
        if (secret.isNullOrBlank()) {
            viewModelScope.launch { _toastEvents.emit("Unlock Vault first") }
            return
        }
        viewModelScope.launch {
            _isVaultBusy.value = true
            val res = repository.vaultCryptoManager.decryptToTempFile(item, secret)
            _isVaultBusy.value = false
            res.onSuccess { tempFile ->
                onReady(tempFile)
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Failed to decrypt file")
            }
        }
    }

    fun cleanupVaultTempFile(file: File?) {
        repository.vaultCryptoManager.wipeTempFile(file)
    }

    fun restoreVaultItem(item: VaultItemEntity) {
        val secret = activeVaultSecret ?: return
        viewModelScope.launch {
            val destStr = repository.settingsFlow.first().destTreeUri
            if (destStr.isNullOrBlank() || !repository.safManager.hasPersistedAccess(destStr)) {
                _toastEvents.emit("Connect your Anime folder before restoring")
                return@launch
            }
            _isVaultBusy.value = true
            val res = repository.restoreVaultItemToLibrary(item, secret, Uri.parse(destStr))
            _isVaultBusy.value = false
            res.onSuccess {
                _toastEvents.emit("Restored ${item.fileName} to library")
                scanLibrary()
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Restore failed")
            }
        }
    }

    fun deleteVaultItemPermanently(item: VaultItemEntity) {
        viewModelScope.launch {
            repository.deleteVaultItemPermanently(item)
            _toastEvents.emit("Deleted ${item.fileName} from Vault")
        }
    }

    fun clearAllVaultData() {
        viewModelScope.launch {
            _isVaultBusy.value = true
            activeVaultSecret = null
            _vaultUnlocked.value = false
            pendingHideTargets = emptyList()
            repository.clearAllVaultData()
            _isVaultBusy.value = false
            _toastEvents.emit("SortHide Vault wiped & lock reset")
        }
    }

    // -------------------------------------------------------------------------
    // Online Anime Details + Offline Cache
    // -------------------------------------------------------------------------
    fun openAnimeDetails(title: String, forceRefresh: Boolean = false) {
        val clean = title.trim()
        if (clean.isBlank()) return
        detailsFetchJob?.cancel()
        _selectedDetailsTitle.value = clean
        _isLoadingDetails.value = true
        if (!forceRefresh) _selectedDetails.value = null
        detailsFetchJob = viewModelScope.launch {
            val result = repository.getAnimeDetails(clean, forceRefresh)
            _selectedDetails.value = result
            _isLoadingDetails.value = false
        }
    }

    fun dismissAnimeDetails() {
        detailsFetchJob?.cancel()
        _selectedDetailsTitle.value = null
        _selectedDetails.value = null
        _isLoadingDetails.value = false
    }

    class Factory(private val repository: AnimeSortRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AnimeSortViewModel(repository) as T
        }
    }
}
