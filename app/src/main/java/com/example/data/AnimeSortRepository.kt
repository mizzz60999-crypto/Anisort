package com.example.data

import android.net.Uri
import com.example.parser.AnimeAliasDictionary
import com.example.parser.AnimeFilenameParser
import com.example.parser.ConfidenceLevel
import com.example.parser.FileCategory
import com.example.parser.FolderStructure
import com.example.parser.MatchSource
import com.example.parser.NamingTemplate
import com.example.parser.ParsedAnimeFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class PendingSortSummary(
    val succeeded: Int,
    val skipped: Int,
    val failed: Int,
    val lastFailureReason: String? = null,
    val batchId: String = ""
)

data class ScannedInboxItem(
    val id: String,
    val rawFile: RawFileEntry,
    val parsed: ParsedAnimeFile,
    val isSelected: Boolean
)

class AnimeSortRepository(
    val appContext: android.content.Context,
    private val historyDao: SortHistoryDao,
    private val aliasDao: AliasRuleDao,
    private val ignoreDao: IgnoreRuleDao,
    private val malCacheDao: MalCacheDao,
    private val pendingWatchDao: PendingWatchDao,
    private val watchedDao: WatchedEpisodeDao,
    private val seriesRuleDao: SeriesRuleDao,
    private val playbackPositionDao: PlaybackPositionDao,
    private val trashItemDao: TrashItemDao,
    private val videoPlaybackPrefsDao: VideoPlaybackPrefsDao,
    private val vaultItemDao: VaultItemDao,
    private val malLookupService: MalOnlineLookupService,
    private val aniSkipService: AniSkipService,
    private val animeDetailsService: AnimeDetailsService,
    val vaultCryptoManager: VaultCryptoManager,
    val trashManager: TrashManager,
    val preferences: PreferencesRepository,
    val safManager: SafFileManager,
    val zipExtractor: ZipExtractor,
    val backupRestoreManager: BackupRestoreManager
) {
    val historyFlow: Flow<List<SortHistoryEntity>> = historyDao.observeAll()
    val aliasRulesFlow: Flow<List<AliasRuleEntity>> = aliasDao.observeAll()
    val ignoreRulesFlow: Flow<List<IgnoreRuleEntity>> = ignoreDao.observeAll()
    val pendingWatchFlow: Flow<List<PendingWatchEntity>> = pendingWatchDao.observeActive()
    val watchedEpisodesFlow: Flow<List<WatchedEpisodeEntity>> = watchedDao.observeAll()
    val seriesRulesFlow: Flow<List<SeriesRuleEntity>> = seriesRuleDao.observeAll()
    val playbackPositionsFlow: Flow<Map<String, PlaybackPositionEntity>> =
        playbackPositionDao.observeAll().map { list -> list.associateBy { it.episodeKey } }
    val trashItemsFlow: Flow<List<TrashItemEntity>> = trashItemDao.observeAll()
    val vaultItemsFlow: Flow<List<VaultItemEntity>> = vaultItemDao.observeAll()
    val videoPlaybackPrefsFlow: Flow<Map<String, VideoPlaybackPrefsEntity>> =
        videoPlaybackPrefsDao.observeAll().map { list -> list.associateBy { it.episodeKey } }
    val settingsFlow: Flow<UserSettings> = preferences.settings

    /** Map of normalized series key -> cached MyAnimeList cover art URL for instant poster display. */
    val malPosterMapFlow: Flow<Map<String, String>> = malCacheDao.observeFound().map { list ->
        buildMap {
            for (entry in list) {
                val url = entry.imageUrl ?: continue
                put(entry.queryKey, url)
                entry.titleEnglish?.let { put(AnimeAliasDictionary.normalizeKey(it), url) }
                entry.titleRomaji?.let { put(AnimeAliasDictionary.normalizeKey(it), url) }
            }
        }
    }

    /** Map of normalized query/romaji/english keys -> canonical folder title from cached MAL/AniList entries. */
    val malAliasToCanonicalFlow: Flow<Map<String, String>> = malCacheDao.observeFound().map { list ->
        buildMap {
            for (entry in list) {
                val canonical = entry.titleEnglish?.takeIf { it.isNotBlank() }
                    ?: entry.titleRomaji?.takeIf { it.isNotBlank() }
                    ?: continue
                put(entry.queryKey, canonical)
                entry.titleEnglish?.let { put(AnimeAliasDictionary.normalizeKey(it), canonical) }
                entry.titleRomaji?.let { put(AnimeAliasDictionary.normalizeKey(it), canonical) }
            }
        }
    }

    suspend fun clearMalCache() = malCacheDao.clearAll()

    suspend fun getActivePendingWatch(): List<PendingWatchEntity> = pendingWatchDao.getActiveList()

    suspend fun getAllPendingWatchUris(): Set<String> = pendingWatchDao.getAllUris().toSet()

    suspend fun insertPendingWatchItems(items: List<PendingWatchEntity>) {
        if (items.isNotEmpty()) pendingWatchDao.insertAllIgnoreExisting(items)
    }

    suspend fun dismissPendingWatchItem(fileUri: String) = pendingWatchDao.markDismissed(fileUri)

    suspend fun dismissAllPendingWatchItems() = pendingWatchDao.markAllActiveDismissed()

    suspend fun deletePendingWatchItem(fileUri: String) = pendingWatchDao.deleteByUri(fileUri)

    suspend fun clearAllPendingWatchHistory() = pendingWatchDao.clearAll()

    suspend fun sortPendingWatchItems(targetUris: List<String>? = null): PendingSortSummary = transferMutex.withLock {
        val settings = preferences.settings.first()
        val destStr = settings.destTreeUri ?: return@withLock PendingSortSummary(0, 0, 0)
        if (!safManager.hasPersistedAccess(destStr)) return@withLock PendingSortSummary(0, 0, 0)
        val destUri = Uri.parse(destStr)

        val active = pendingWatchDao.getActiveList()
        val targets = if (targetUris.isNullOrEmpty()) active else active.filter { it.fileUri in targetUris }
        if (targets.isEmpty()) return@withLock PendingSortSummary(0, 0, 0)

        val aliasMap = aliasDao.observeAll().first().associate { it.pattern to it.canonicalTitle }
        val ignorePatterns = ignoreDao.observeAll().first().map { it.pattern }
        val existingFolders = safManager.scanLibrarySeries(
            destTreeUri = destUri,
            allowedExtensions = AnimeFilenameParser.VIDEO_EXTENSIONS + AnimeFilenameParser.SUBTITLE_EXTENSIONS
        ).getOrNull()?.map { it.name }.orEmpty()

        val seriesRuleMap = seriesRuleDao.getAll().associateBy { it.seriesKey }
        val sourceTreeUri = settings.sourceTreeUri?.takeIf { safManager.hasPersistedAccess(it) }?.let { Uri.parse(it) }
        val batchId = "watch_${System.currentTimeMillis()}"
        var succeeded = 0
        var skipped = 0
        var failed = 0
        var lastFailureReason: String? = null
        for (entity in targets) {
            var parsed = AnimeFilenameParser.parse(
                filename = entity.fileName,
                userAliases = aliasMap,
                existingFolders = existingFolders,
                ignorePatterns = ignorePatterns,
                translateFolderNames = settings.translateFolderNames
            )
            val seriesRule = findSeriesRule(parsed, seriesRuleMap)
            if (isIgnoredBySeriesRule(parsed, seriesRule)) {
                skipped++
                pendingWatchDao.deleteByUri(entity.fileUri)
                continue
            }
            if (settings.onlineMalLookup && seriesRule?.keepOriginalTitle != true) {
                val (enriched, outcome) = lookupMalOnline(
                    parsed = parsed,
                    existingLibraryFolders = existingFolders,
                    folderOnly = settings.onlineTitleFolderOnly
                )
                if (outcome is MalLookupOutcome.Found) parsed = enriched
            }
            parsed = applySeriesRule(parsed, seriesRule)
            val raw = RawFileEntry(
                uri = Uri.parse(entity.fileUri),
                parentUri = Uri.parse(entity.parentUri),
                name = entity.fileName,
                mimeType = entity.mimeType,
                sizeBytes = entity.sizeBytes,
                lastModified = entity.detectedAt,
                relativeSubdir = ""
            )
            var result = executeTransfer(
                item = ScannedInboxItem(entity.fileUri, raw, parsed, isSelected = true),
                destTreeUri = destUri,
                structure = settings.folderStructure,
                template = settings.namingTemplate,
                moveMode = settings.moveMode,
                conflictPolicy = settings.conflictPolicy,
                batchId = batchId,
                sourceTreeUri = sourceTreeUri
            )
            // Retry by re-scanning source folder for a fresh document entry (even if URI string matches)
            if (result is FileTransferResult.Failure && sourceTreeUri != null) {
                kotlinx.coroutines.delay(1000L)
                val liveMatch = safManager.scanSourceFiles(
                    sourceTreeUri = sourceTreeUri,
                    destTreeUri = destUri,
                    includeSubfolders = settings.includeSubfolders,
                    allowedExtensions = AnimeFilenameParser.VIDEO_EXTENSIONS + AnimeFilenameParser.SUBTITLE_EXTENSIONS
                ).getOrNull()?.firstOrNull { it.name.equals(entity.fileName, ignoreCase = true) }
                if (liveMatch != null) {
                    result = executeTransfer(
                        item = ScannedInboxItem(liveMatch.uri.toString(), liveMatch, parsed, isSelected = true),
                        destTreeUri = destUri,
                        structure = settings.folderStructure,
                        template = settings.namingTemplate,
                        moveMode = settings.moveMode,
                        conflictPolicy = settings.conflictPolicy,
                        batchId = batchId,
                        sourceTreeUri = sourceTreeUri
                    )
                } else {
                    val relFolder = parsed.formatRelativeFolder(settings.folderStructure)
                    val outName = parsed.formatOutputFilename(settings.namingTemplate)
                    val alreadyMoved = safManager.findExistingDestinationFile(
                        destTreeUri = destUri,
                        relativeFolderPath = relFolder,
                        targetFileName = outName,
                        originalName = entity.fileName
                    )
                    if (alreadyMoved != null) {
                        result = FileTransferResult.Success(alreadyMoved.first, alreadyMoved.second, "MOVED")
                    }
                }
            }
            when (result) {
                is FileTransferResult.Success -> {
                    succeeded++
                    pendingWatchDao.deleteByUri(entity.fileUri)
                }
                is FileTransferResult.Skipped -> {
                    skipped++
                    pendingWatchDao.deleteByUri(entity.fileUri)
                }
                is FileTransferResult.Failure -> {
                    failed++
                    lastFailureReason = result.errorMessage
                }
            }
        }
        PendingSortSummary(succeeded, skipped, failed, lastFailureReason, batchId)
    }

    suspend fun getAllSeriesRules(): List<SeriesRuleEntity> = seriesRuleDao.getAll()

    suspend fun saveSeriesRule(rule: SeriesRuleEntity) {
        val key = AnimeAliasDictionary.normalizeKey(rule.seriesName)
        if (key.isNotBlank()) {
            seriesRuleDao.upsert(rule.copy(seriesKey = key, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteSeriesRule(seriesKey: String) = seriesRuleDao.deleteByKey(seriesKey)

    suspend fun toggleEpisodeWatched(seriesName: String, fileName: String, currentlyWatched: Boolean) {
        val key = com.example.parser.LibraryStatsCalculator.buildWatchedKey(seriesName, fileName)
        if (currentlyWatched) {
            watchedDao.deleteByKey(key)
        } else {
            watchedDao.upsert(
                WatchedEpisodeEntity(
                    episodeKey = key,
                    seriesName = seriesName,
                    fileName = fileName,
                    watchedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun markEpisodeWatched(seriesName: String, fileName: String) {
        val key = com.example.parser.LibraryStatsCalculator.buildWatchedKey(seriesName, fileName)
        watchedDao.upsert(
            WatchedEpisodeEntity(
                episodeKey = key,
                seriesName = seriesName,
                fileName = fileName,
                watchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun savePlaybackPosition(seriesName: String, fileName: String, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        val key = com.example.parser.LibraryStatsCalculator.buildWatchedKey(seriesName, fileName)
        if (positionMs >= durationMs - 5_000L || positionMs < 3_000L) {
            playbackPositionDao.deleteByKey(key)
        } else {
            playbackPositionDao.upsert(
                PlaybackPositionEntity(
                    episodeKey = key,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun getPlaybackPosition(seriesName: String, fileName: String): PlaybackPositionEntity? {
        val key = com.example.parser.LibraryStatsCalculator.buildWatchedKey(seriesName, fileName)
        return playbackPositionDao.getByKey(key)
    }

    // -------------------------------------------------------------------------
    // Per-Video Playback Details
    // -------------------------------------------------------------------------
    suspend fun getVideoPlaybackPrefs(seriesName: String, fileName: String): VideoPlaybackPrefsEntity? {
        val key = com.example.parser.LibraryStatsCalculator.buildWatchedKey(seriesName, fileName)
        return videoPlaybackPrefsDao.getByKey(key)
    }

    suspend fun saveVideoPlaybackPrefs(prefs: VideoPlaybackPrefsEntity) {
        videoPlaybackPrefsDao.upsert(prefs.copy(updatedAt = System.currentTimeMillis()))
    }

    // -------------------------------------------------------------------------
    // Trash (24-hour retention)
    // -------------------------------------------------------------------------
    suspend fun moveEpisodeToTrash(seriesName: String, episode: LibraryEpisode): Result<TrashItemEntity> =
        trashManager.moveEpisodeToTrash(seriesName, episode)

    suspend fun restoreTrashItem(item: TrashItemEntity, destTreeUri: Uri): Result<Unit> =
        trashManager.restoreFromTrash(item, destTreeUri)

    suspend fun deleteTrashItemPermanently(item: TrashItemEntity) =
        trashManager.deletePermanently(item)

    suspend fun emptyTrash(): Int = trashManager.emptyTrash()

    suspend fun purgeExpiredTrash(): Int = trashManager.purgeExpired()

    // -------------------------------------------------------------------------
    // SortHide Encrypted Vault
    // -------------------------------------------------------------------------
    suspend fun hideEpisodeToVault(
        seriesName: String,
        episode: LibraryEpisode,
        secret: String
    ): Result<VaultItemEntity> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val input = appContext.contentResolver.openInputStream(episode.uri)
                ?: error("Could not read ${episode.name}")
            val encrypted = input.use { inp ->
                vaultCryptoManager.encryptStreamToVault(inp, secret).getOrThrow()
            }
            val relFolder = buildString {
                append(seriesName)
                if (episode.subfolderName.isNotBlank()) {
                    append('/')
                    append(episode.subfolderName)
                }
            }
            val entity = VaultItemEntity(
                seriesName = seriesName,
                fileName = episode.name,
                mimeType = episode.mimeType,
                sizeBytes = if (encrypted.sizeBytes > 0L) encrypted.sizeBytes else episode.sizeBytes,
                encryptedPath = encrypted.encryptedPath,
                saltBase64 = encrypted.saltBase64,
                ivBase64 = encrypted.ivBase64,
                originalRelativeFolder = relFolder
            )
            val id = vaultItemDao.insert(entity)
            safManager.deleteDocumentUri(episode.uri)
            entity.copy(id = id)
        }
    }

    suspend fun restoreVaultItemToLibrary(
        item: VaultItemEntity,
        secret: String,
        destTreeUri: Uri
    ): Result<Unit> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val tempFile = vaultCryptoManager.decryptToTempFile(item, secret).getOrThrow()
            try {
                val res = safManager.restoreFileToLibrary(
                    destTreeUri = destTreeUri,
                    relativeFolder = item.originalRelativeFolder,
                    fileName = item.fileName,
                    mimeType = item.mimeType,
                    sourceFile = tempFile
                )
                when (res) {
                    is FileTransferResult.Success -> {
                        vaultCryptoManager.deleteEncryptedFile(item.encryptedPath)
                        vaultItemDao.deleteById(item.id)
                    }
                    is FileTransferResult.Skipped -> error(res.reason)
                    is FileTransferResult.Failure -> error(res.errorMessage)
                }
            } finally {
                vaultCryptoManager.wipeTempFile(tempFile)
            }
        }
    }

    suspend fun deleteVaultItemPermanently(item: VaultItemEntity) =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            vaultCryptoManager.deleteEncryptedFile(item.encryptedPath)
            vaultItemDao.deleteById(item.id)
        }

    suspend fun clearAllVaultData() =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            vaultCryptoManager.wipeAllVaultFiles()
            vaultItemDao.clearAll()
            preferences.clearVaultLock()
        }

    // -------------------------------------------------------------------------
    // Online Anime Details + Offline Cache
    // -------------------------------------------------------------------------
    suspend fun getAnimeDetails(titleQuery: String, forceRefresh: Boolean = false): AnimeDetailsCacheEntity? =
        animeDetailsService.getDetails(titleQuery, forceRefresh)

    // -------------------------------------------------------------------------
    // AniSkip OP/ED Detection
    // -------------------------------------------------------------------------
    suspend fun getSkipTimesForEpisode(
        seriesName: String,
        fileName: String,
        episodeLengthSec: Double
    ): SkipInterval? {
        val parsed = AnimeFilenameParser.parse(fileName)
        val epNum = parsed.episode ?: return null
        val normalized = AnimeAliasDictionary.normalizeKey(seriesName)
        var malId = runCatching { malCacheDao.getByKey(normalized)?.malId }.getOrNull()
        if (malId == null || malId <= 0) {
            val lookup = malLookupService.lookup(rawQuery = seriesName, episodeNumber = epNum)
            if (lookup is MalLookupOutcome.Found && lookup.result.malId > 0) {
                malId = lookup.result.malId
            }
        }
        val resolvedId = malId ?: return null
        return aniSkipService.getSkipTimes(resolvedId, epNum, episodeLengthSec)
    }

    suspend fun undoBatchById(batchId: String): Pair<Int, Int> {
        if (batchId.isBlank()) return 0 to 0
        val settings = preferences.settings.first()
        val entries = historyDao.observeAll().first().filter {
            it.batchId == batchId && it.operation == "MOVED" && it.destinationFileUri.isNotBlank()
        }
        var restored = 0
        var failed = 0
        for (entry in entries) {
            val res = safManager.undoMove(
                destFileUriString = entry.destinationFileUri,
                originalParentUriString = entry.originalParentUri,
                originalName = entry.originalName,
                destTreeUriString = settings.destTreeUri
            )
            if (res.isSuccess) {
                historyDao.updateOperation(entry.id, "UNDONE")
                restored++
            } else {
                failed++
            }
        }
        return restored to failed
    }

    fun findSeriesRule(parsed: ParsedAnimeFile, rules: Map<String, SeriesRuleEntity>): SeriesRuleEntity? {
        val k1 = AnimeAliasDictionary.normalizeKey(parsed.seriesTitle)
        val k2 = AnimeAliasDictionary.normalizeKey(parsed.rawTitle)
        val k3 = parsed.onlineFolderTitle?.let { AnimeAliasDictionary.normalizeKey(it) }
        return rules[k1] ?: rules[k2] ?: k3?.let { rules[it] }
    }

    fun isIgnoredBySeriesRule(parsed: ParsedAnimeFile, rule: SeriesRuleEntity?): Boolean {
        val group = parsed.releaseGroup?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        val blocked = rule?.ignoredGroups
            ?.split(',')
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotEmpty() }
            ?: return false
        return blocked.any { group.contains(it) || it == group }
    }

    fun applySeriesRule(parsed: ParsedAnimeFile, rule: SeriesRuleEntity?): ParsedAnimeFile {
        if (rule == null) return parsed
        val title = if (rule.keepOriginalTitle && parsed.rawTitle.isNotBlank()) parsed.rawTitle else parsed.seriesTitle
        val folderTitle = if (rule.keepOriginalTitle) null else parsed.onlineFolderTitle
        val season = rule.forcedSeason ?: parsed.season
        return parsed.copy(
            seriesTitle = title,
            onlineFolderTitle = folderTitle,
            season = season,
            seasonDefaulted = if (rule.forcedSeason != null) false else parsed.seasonDefaulted
        )
    }

    suspend fun mergeLibraryFolders(
        destTreeUri: Uri,
        sourceFolderUri: Uri,
        targetFolderUri: Uri
    ): Result<Pair<Int, Int>> = safManager.mergeSeriesFolders(
        destTreeUri = destTreeUri,
        sourceFolderUri = sourceFolderUri,
        targetFolderUri = targetFolderUri
    )

    suspend fun lookupMalOnline(
        parsed: ParsedAnimeFile,
        existingLibraryFolders: List<String>,
        forceRefresh: Boolean = false,
        folderOnly: Boolean? = null
    ): Pair<ParsedAnimeFile, MalLookupOutcome> {
        val applyFolderOnly = folderOnly ?: preferences.settings.first().onlineTitleFolderOnly
        val kindExplicit = parsed.tokens.any { it.type == com.example.parser.TokenType.MEDIA_KIND }
        val isExplicitNumericSeason = !parsed.seasonDefaulted && parsed.tokens.any {
            it.type == com.example.parser.TokenType.SEASON &&
                !it.rawText.equals("default", ignoreCase = true) &&
                !it.rawText.startsWith("arc:", ignoreCase = true)
        }
        val explicitSeason = if (isExplicitNumericSeason) parsed.season else null

        // Query using full raw romaji title first when it differs, otherwise canonical seriesTitle
        val query = parsed.rawTitle.ifBlank { parsed.seriesTitle }
        var outcome = malLookupService.lookup(
            rawQuery = query,
            preferredKind = parsed.mediaKind,
            explicitSeason = explicitSeason,
            part = parsed.part,
            episodeNumber = parsed.episode,
            kindExplicit = kindExplicit,
            forceRefresh = forceRefresh
        )
        if (outcome is MalLookupOutcome.NotFound &&
            parsed.seriesTitle.isNotBlank() &&
            !parsed.seriesTitle.equals(query, ignoreCase = true)
        ) {
            outcome = malLookupService.lookup(
                rawQuery = parsed.seriesTitle,
                preferredKind = parsed.mediaKind,
                explicitSeason = explicitSeason,
                part = parsed.part,
                episodeNumber = parsed.episode,
                kindExplicit = kindExplicit,
                forceRefresh = forceRefresh
            )
        }
        return if (outcome is MalLookupOutcome.Found) {
            val mal = outcome.result
            val folderByKey = existingLibraryFolders.associateBy { AnimeAliasDictionary.normalizeKey(it) }
            val matchingExistingFolder = folderByKey[AnimeAliasDictionary.normalizeKey(mal.preferredFolderTitle)]
                ?: mal.rootTitle?.let { folderByKey[AnimeAliasDictionary.normalizeKey(it)] }
                ?: folderByKey[AnimeAliasDictionary.normalizeKey(mal.preferredTitle)]
                ?: folderByKey[AnimeAliasDictionary.normalizeKey(mal.titleRomaji)]
                ?: mal.titleEnglish?.let { folderByKey[AnimeAliasDictionary.normalizeKey(it)] }

            val preserveTitle = parsed.matchSource == MatchSource.MANUAL ||
                parsed.matchSource == MatchSource.USER_ALIAS

            val updatedTitle = when {
                preserveTitle -> parsed.seriesTitle
                matchingExistingFolder != null -> matchingExistingFolder
                else -> AnimeFilenameParser.sanitizePathSegment(mal.preferredFolderTitle)
            }
            val updatedSource = when {
                preserveTitle -> parsed.matchSource
                matchingExistingFolder != null -> MatchSource.EXISTING_FOLDER
                else -> MatchSource.MAL_ONLINE
            }

            // Adopt online media kind (OVA/OAD/ONA/Movie/Special) when filename didn't explicitly set one
            val onlineKind = mal.resolvedMediaKind
            val updatedMediaKind = when {
                !kindExplicit && onlineKind != null -> onlineKind
                else -> parsed.mediaKind
            }

            // Adopt online season number when filename had no explicit numeric season (e.g., defaulted S01 or arc-inferred S02)
            val updatedSeason: Int?
            val updatedSeasonDefaulted: Boolean
            when {
                updatedMediaKind in setOf(
                    com.example.parser.MediaKind.MOVIE,
                    com.example.parser.MediaKind.OVA,
                    com.example.parser.MediaKind.OAD,
                    com.example.parser.MediaKind.SPECIAL
                ) -> {
                    updatedSeason = null
                    updatedSeasonDefaulted = false
                }
                (!isExplicitNumericSeason || parsed.season == null) && mal.seasonNumber != null -> {
                    updatedSeason = mal.seasonNumber
                    updatedSeasonDefaulted = false
                }
                else -> {
                    updatedSeason = parsed.season
                    updatedSeasonDefaulted = parsed.seasonDefaulted
                }
            }

            // Keep extracted tokens in sync with updated series, season, and media kind
            val updatedTokens = parsed.tokens
                .filterNot {
                    it.type == com.example.parser.TokenType.TITLE ||
                        it.type == com.example.parser.TokenType.SEASON ||
                        (it.type == com.example.parser.TokenType.MEDIA_KIND && updatedMediaKind != parsed.mediaKind)
                }
                .toMutableList()
                .apply {
                    add(0, com.example.parser.ParsedToken(com.example.parser.TokenType.TITLE, parsed.rawTitle, updatedTitle))
                    updatedSeason?.let { s ->
                        val label = "S${s.toString().padStart(2, '0')}"
                        val rawTag = if (mal.seasonNumber == s && !isExplicitNumericSeason) mal.sourceProvider else "season"
                        add(com.example.parser.ParsedToken(com.example.parser.TokenType.SEASON, rawTag, label))
                    }
                    if (!kindExplicit && onlineKind != null && onlineKind != com.example.parser.MediaKind.EPISODE) {
                        add(com.example.parser.ParsedToken(com.example.parser.TokenType.MEDIA_KIND, mal.sourceProvider, onlineKind.displayLabel))
                    }
                }

            val boostScore = if (updatedSource == MatchSource.MAL_ONLINE || updatedSource == MatchSource.EXISTING_FOLDER) {
                parsed.confidenceScore.coerceAtLeast(94)
            } else {
                parsed.confidenceScore
            }
            val nextSeriesTitle = when {
                preserveTitle -> parsed.seriesTitle
                applyFolderOnly -> parsed.seriesTitle
                else -> updatedTitle
            }
            val nextFolderTitle = when {
                preserveTitle -> null
                else -> updatedTitle
            }
            val enriched = parsed.copy(
                seriesTitle = nextSeriesTitle,
                onlineFolderTitle = nextFolderTitle,
                translatedFrom = if (!preserveTitle && !updatedTitle.equals(parsed.rawTitle, ignoreCase = true)) {
                    parsed.translatedFrom ?: parsed.rawTitle
                } else {
                    parsed.translatedFrom
                },
                season = updatedSeason,
                seasonDefaulted = updatedSeasonDefaulted,
                mediaKind = updatedMediaKind,
                matchSource = updatedSource,
                confidenceScore = boostScore,
                confidenceLevel = ConfidenceLevel.HIGH,
                posterUrl = mal.imageUrl,
                malScore = mal.score,
                malEpisodes = mal.episodes,
                malType = mal.type,
                tokens = updatedTokens
            )
            enriched to outcome
        } else {
            parsed to outcome
        }
    }

    suspend fun addAliasRule(pattern: String, canonicalTitle: String) {
        val p = pattern.trim()
        val c = canonicalTitle.trim()
        if (p.isNotEmpty() && c.isNotEmpty()) {
            aliasDao.insert(AliasRuleEntity(pattern = p, canonicalTitle = c))
        }
    }

    suspend fun deleteAliasRule(id: Long) = aliasDao.deleteById(id)

    suspend fun addIgnoreRule(pattern: String) {
        val p = pattern.trim()
        if (p.isNotEmpty()) {
            ignoreDao.insert(IgnoreRuleEntity(pattern = p))
        }
    }

    suspend fun deleteIgnoreRule(id: Long) = ignoreDao.deleteById(id)

    suspend fun clearHistory() = historyDao.clearAll()

    suspend fun recordHistory(entry: SortHistoryEntity): Long = historyDao.insert(entry)

    suspend fun markHistoryUndone(id: Long) = historyDao.updateOperation(id, "UNDONE")

    suspend fun scanAndParseInbox(
        sourceUri: Uri,
        destUri: Uri?,
        includeSubfolders: Boolean,
        sortSubtitles: Boolean,
        translateFolderNames: Boolean,
        existingLibraryFolders: List<String>
    ): Result<List<ScannedInboxItem>> {
        val allowedExt = if (sortSubtitles) {
            AnimeFilenameParser.VIDEO_EXTENSIONS + AnimeFilenameParser.SUBTITLE_EXTENSIONS + AnimeFilenameParser.PARTIAL_EXTENSIONS
        } else {
            AnimeFilenameParser.VIDEO_EXTENSIONS + AnimeFilenameParser.PARTIAL_EXTENSIONS
        }

        val rawResult = safManager.scanSourceFiles(
            sourceTreeUri = sourceUri,
            destTreeUri = destUri,
            includeSubfolders = includeSubfolders,
            allowedExtensions = allowedExt
        )

        return rawResult.map { rawList ->
            val aliasMap = aliasDao.observeAll().first().associate { it.pattern to it.canonicalTitle }
            val ignorePatterns = ignoreDao.observeAll().first().map { it.pattern }

            rawList.map { raw ->
                val parsed = AnimeFilenameParser.parse(
                    filename = raw.name,
                    userAliases = aliasMap,
                    existingFolders = existingLibraryFolders,
                    ignorePatterns = ignorePatterns,
                    translateFolderNames = translateFolderNames
                )
                val autoSelected = parsed.category != FileCategory.IGNORED &&
                    parsed.confidenceScore >= 60
                ScannedInboxItem(
                    id = raw.uri.toString(),
                    rawFile = raw,
                    parsed = parsed,
                    isSelected = autoSelected
                )
            }
        }
    }

    suspend fun parsePickedFiles(
        uris: List<Uri>,
        translateFolderNames: Boolean,
        existingLibraryFolders: List<String>
    ): List<ScannedInboxItem> {
        val rawEntries = safManager.readPickedDocuments(uris)
        val aliasMap = aliasDao.observeAll().first().associate { it.pattern to it.canonicalTitle }
        val ignorePatterns = ignoreDao.observeAll().first().map { it.pattern }
        return rawEntries.map { raw ->
            val parsed = AnimeFilenameParser.parse(
                filename = raw.name,
                userAliases = aliasMap,
                existingFolders = existingLibraryFolders,
                ignorePatterns = ignorePatterns,
                translateFolderNames = translateFolderNames
            )
            val autoSelected = parsed.category != FileCategory.IGNORED &&
                parsed.confidenceScore >= 55
            ScannedInboxItem(
                id = raw.uri.toString(),
                rawFile = raw,
                parsed = parsed,
                isSelected = autoSelected
            )
        }
    }

    suspend fun executeTransfer(
        item: ScannedInboxItem,
        destTreeUri: Uri,
        structure: FolderStructure,
        template: NamingTemplate,
        moveMode: Boolean,
        conflictPolicy: ConflictPolicy,
        batchId: String = "",
        overrideOutputName: String? = null,
        replaceExistingUri: Uri? = null,
        sourceTreeUri: Uri? = null
    ): FileTransferResult {
        val relFolder = item.parsed.formatRelativeFolder(structure)
        val outName = overrideOutputName ?: item.parsed.formatOutputFilename(template)
        val result = safManager.transferFile(
            sourceFileUri = item.rawFile.uri,
            sourceParentUri = item.rawFile.parentUri,
            sourceSizeBytes = item.rawFile.sizeBytes,
            sourceMimeType = item.rawFile.mimeType,
            destTreeUri = destTreeUri,
            relativeFolderPath = relFolder,
            targetFileName = outName,
            moveMode = moveMode,
            conflictPolicy = conflictPolicy,
            replaceExistingUri = replaceExistingUri,
            sourceOriginalName = item.rawFile.name,
            sourceTreeUri = sourceTreeUri
        )
        val displaySeries = item.parsed.onlineFolderTitle?.takeIf { it.isNotBlank() } ?: item.parsed.seriesTitle
        when (result) {
            is FileTransferResult.Success -> {
                historyDao.insert(
                    SortHistoryEntity(
                        originalName = item.rawFile.name,
                        originalParentUri = item.rawFile.parentUri.toString(),
                        destinationRelativePath = "$relFolder/${result.finalFileName}",
                        destinationFileUri = result.destinationFileUri.toString(),
                        seriesTitle = displaySeries,
                        episodeBadge = item.parsed.episodeDisplay,
                        sizeBytes = item.rawFile.sizeBytes,
                        operation = result.operation,
                        batchId = batchId
                    )
                )
            }
            is FileTransferResult.Failure -> {
                historyDao.insert(
                    SortHistoryEntity(
                        originalName = item.rawFile.name,
                        originalParentUri = item.rawFile.parentUri.toString(),
                        destinationRelativePath = "$relFolder/$outName",
                        destinationFileUri = "",
                        seriesTitle = displaySeries,
                        episodeBadge = item.parsed.episodeDisplay,
                        sizeBytes = item.rawFile.sizeBytes,
                        operation = "FAILED",
                        errorMessage = result.errorMessage,
                        batchId = batchId
                    )
                )
            }
            is FileTransferResult.Skipped -> Unit
        }
        return result
    }

    companion object {
        /** Shared lock preventing concurrent Auto-Watch service, workers, and UI from racing on SAF moves. */
        val transferMutex = Mutex()
    }
}
