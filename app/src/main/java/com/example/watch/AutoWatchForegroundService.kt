package com.example.watch

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.data.AppContainer
import com.example.data.AutoWatchMode
import com.example.data.MalLookupOutcome
import com.example.data.PendingWatchEntity
import com.example.parser.AnimeFilenameParser
import com.example.parser.FileCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Real-time foreground watcher that polls the connected SAF Downloads subfolder every 50 ms,
 * caches settings and library metadata between checks so idle ticks stay lightweight, waits
 * for incoming file sizes to stay unchanged for a brief 600 ms stability window (and verifies
 * readability) so alerts fire right as 1DM finishes and goes idle, runs notification Sort Now
 * immediately in-process, and stops itself when the user-configured timer expires.
 */
class AutoWatchForegroundService : Service() {

    private data class SeenFileState(val sizeBytes: Long, val firstSeenAtMs: Long)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var watchJob: Job? = null
    private val lastSeenStates = mutableMapOf<String, SeenFileState>()
    private var lastNotifKey: String? = null
    private var lastNotifUpdatedAtMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val initialNotif = AutoWatchNotifications.buildForegroundWatcherNotification(
            context = this,
            folderLabel = "",
            stopAtMs = 0L
        )
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(
                this,
                AutoWatchNotifications.NOTIFICATION_ID_SERVICE,
                initialNotif,
                serviceType
            )
        }.onFailure {
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_REFRESH_NOTIFICATION) {
            scope.launch { refreshNotificationOnly() }
        }
        if (intent?.action == ACTION_SORT_PENDING) {
            scope.launch { sortPendingInService() }
        }

        if (watchJob == null || watchJob?.isActive != true) {
            watchJob = scope.launch { runWatchLoop() }
        }
        return START_STICKY
    }

    private suspend fun sortPendingInService() {
        val repository = AppContainer(applicationContext).repository
        val outcome = repository.sortPendingWatchItems()
        val summary = buildString {
            append("Auto-sorted ${outcome.succeeded} file${if (outcome.succeeded == 1) "" else "s"}")
            if (outcome.skipped > 0) append(", ${outcome.skipped} skipped")
            if (outcome.failed > 0) append(", ${outcome.failed} failed")
        }
        repository.preferences.setLastAutoWatchStatus(System.currentTimeMillis(), summary)
        AutoWatchNotifications.cancelWatchNotification(applicationContext)
        AutoWatchNotifications.showSortCompleteNotification(
            context = applicationContext,
            succeeded = outcome.succeeded,
            skipped = outcome.skipped,
            failed = outcome.failed,
            failureReason = outcome.lastFailureReason,
            undoBatchId = outcome.batchId
        )
        val settings = repository.settingsFlow.first()
        if (!settings.autoWatchEnabled) {
            stopSelfCleanly()
        } else {
            updateStatusNotification(settings.sourceLabel, settings.autoWatchStopAtMs, force = true)
        }
    }

    private suspend fun refreshNotificationOnly() {
        val settings = AppContainer(applicationContext).repository.settingsFlow.first()
        if (!settings.autoWatchEnabled) {
            stopSelfCleanly()
            return
        }
        updateStatusNotification(settings.sourceLabel, settings.autoWatchStopAtMs, force = true)
    }

    private suspend fun runWatchLoop() {
        val container = AppContainer(applicationContext)
        val repository = container.repository
        val prefs = repository.preferences

        var settings = repository.settingsFlow.first()
        var lastSettingsRefreshMs = System.currentTimeMillis()
        var knownUris = repository.getAllPendingWatchUris()
        var lastKnownRefreshMs = lastSettingsRefreshMs
        var cachedExistingFolders = emptyList<String>()
        var lastLibraryRefreshMs = 0L

        while (scope.isActive) {
            val now = System.currentTimeMillis()
            if (now - lastSettingsRefreshMs >= SETTINGS_REFRESH_MS) {
                settings = repository.settingsFlow.first()
                lastSettingsRefreshMs = now
            }

            if (!settings.autoWatchEnabled) {
                stopSelfCleanly()
                return
            }

            if (settings.autoWatchStopAtMs > 0L && now >= settings.autoWatchStopAtMs) {
                prefs.setAutoWatchEnabled(false)
                prefs.setAutoWatchStopAtMs(0L)
                prefs.setLastAutoWatchStatus(now, "Auto-Watch stopped by timer")
                AutoWatchScheduler.syncPeriodicScan(applicationContext, false, settings.autoWatchIntervalMinutes)
                AutoWatchNotifications.showTimerStoppedNotification(applicationContext)
                stopSelfCleanly()
                return
            }

            updateStatusNotification(settings.sourceLabel, settings.autoWatchStopAtMs, force = false)

            val sourceStr = settings.sourceTreeUri
            if (!com.example.data.AnimeSortRepository.transferMutex.isLocked &&
                !sourceStr.isNullOrBlank() &&
                repository.safManager.hasPersistedAccess(sourceStr)
            ) {
                val sourceUri = Uri.parse(sourceStr)
                val destUri = settings.destTreeUri
                    ?.takeIf { repository.safManager.hasPersistedAccess(it) }
                    ?.let { Uri.parse(it) }

                val allowedExt = if (settings.sortSubtitles) {
                    AnimeFilenameParser.VIDEO_EXTENSIONS + AnimeFilenameParser.SUBTITLE_EXTENSIONS
                } else {
                    AnimeFilenameParser.VIDEO_EXTENSIONS
                }

                // Ultra-lightweight source check on each 50 ms tick (no recursive library scan or full parse when idle)
                val rawFiles = repository.safManager.scanSourceFiles(
                    sourceTreeUri = sourceUri,
                    destTreeUri = destUri,
                    includeSubfolders = settings.includeSubfolders,
                    allowedExtensions = allowedExt
                ).getOrNull().orEmpty()

                val currentIds = rawFiles.mapTo(HashSet()) { it.uri.toString() }
                lastSeenStates.keys.retainAll(currentIds)

                if (now - lastKnownRefreshMs >= KNOWN_URIS_REFRESH_MS) {
                    knownUris = repository.getAllPendingWatchUris()
                    lastKnownRefreshMs = now
                }

                val stabilizedRaw = rawFiles.filter { raw ->
                    val uriKey = raw.uri.toString()
                    val size = raw.sizeBytes
                    val prev = lastSeenStates[uriKey]
                    val state = if (prev != null && prev.sizeBytes == size) {
                        prev
                    } else {
                        SeenFileState(size, now).also { lastSeenStates[uriKey] = it }
                    }
                    uriKey !in knownUris &&
                        size > 0L &&
                        (now - state.firstSeenAtMs) >= STABILIZE_WINDOW_MS
                }

                if (stabilizedRaw.isNotEmpty()) {
                    // Refresh known URIs right before doing heavier parsing/IO
                    knownUris = repository.getAllPendingWatchUris()
                    lastKnownRefreshMs = now

                    if (destUri != null && (cachedExistingFolders.isEmpty() || now - lastLibraryRefreshMs >= LIBRARY_CACHE_MS)) {
                        cachedExistingFolders = repository.safManager.scanLibrarySeries(
                            destTreeUri = destUri,
                            allowedExtensions = AnimeFilenameParser.VIDEO_EXTENSIONS + AnimeFilenameParser.SUBTITLE_EXTENSIONS
                        ).getOrNull()?.map { it.name }.orEmpty()
                        lastLibraryRefreshMs = now
                    }

                    val freshCandidates = stabilizedRaw.filter { it.uri.toString() !in knownUris }
                    if (freshCandidates.isNotEmpty()) {
                        val scanned = repository.scanAndParseInbox(
                            sourceUri = sourceUri,
                            destUri = destUri,
                            includeSubfolders = settings.includeSubfolders,
                            sortSubtitles = settings.sortSubtitles,
                            translateFolderNames = settings.translateFolderNames,
                            existingLibraryFolders = cachedExistingFolders
                        ).getOrNull().orEmpty()

                        val freshIds = freshCandidates.mapTo(HashSet()) { it.uri.toString() }
                        val readyItems = scanned.filter { item ->
                            item.id in freshIds &&
                                item.parsed.category != FileCategory.IGNORED &&
                                item.parsed.confidenceScore >= 55 &&
                                repository.safManager.isFileReadable(item.rawFile.uri)
                        }

                        if (readyItems.isNotEmpty()) {
                            val seriesRules = repository.getAllSeriesRules().associateBy { it.seriesKey }
                            val entities = mutableListOf<PendingWatchEntity>()
                            val silentTargetUris = mutableListOf<String>()
                            for (item in readyItems) {
                                var parsed = item.parsed
                                val rule = repository.findSeriesRule(parsed, seriesRules)
                                if (repository.isIgnoredBySeriesRule(parsed, rule)) continue
                                if (settings.onlineMalLookup && rule?.keepOriginalTitle != true) {
                                    val (enriched, outcome) = repository.lookupMalOnline(
                                        parsed = parsed,
                                        existingLibraryFolders = cachedExistingFolders,
                                        folderOnly = settings.onlineTitleFolderOnly
                                    )
                                    if (outcome is MalLookupOutcome.Found) parsed = enriched
                                }
                                parsed = repository.applySeriesRule(parsed, rule)
                                entities += PendingWatchEntity(
                                    fileUri = item.id,
                                    parentUri = item.rawFile.parentUri.toString(),
                                    fileName = item.rawFile.name,
                                    mimeType = item.rawFile.mimeType,
                                    sizeBytes = item.rawFile.sizeBytes,
                                    seriesTitle = parsed.onlineFolderTitle ?: parsed.seriesTitle,
                                    rawTitle = parsed.rawTitle,
                                    season = parsed.season,
                                    episode = parsed.episode,
                                    episodeBadge = parsed.episodeDisplay,
                                    mediaKind = parsed.mediaKind.displayLabel,
                                    resolution = parsed.resolution,
                                    sourceTag = parsed.source,
                                    destinationPreview = parsed.formatDestinationPath(
                                        settings.folderStructure,
                                        settings.namingTemplate
                                    ),
                                    confidenceScore = parsed.confidenceScore,
                                    posterUrl = parsed.posterUrl,
                                    detectedAt = System.currentTimeMillis(),
                                    dismissed = false
                                )
                                val shouldSilentSort = destUri != null && (
                                    rule?.autoSortSilently == true ||
                                        (settings.autoWatchMode == AutoWatchMode.SILENT_AUTO_SORT && parsed.confidenceScore >= 75)
                                    )
                                if (shouldSilentSort) silentTargetUris += item.id
                            }

                            if (entities.isNotEmpty()) {
                                repository.insertPendingWatchItems(entities)
                                knownUris = repository.getAllPendingWatchUris()
                                lastKnownRefreshMs = System.currentTimeMillis()

                                if (silentTargetUris.isNotEmpty()) {
                                    val outcome = repository.sortPendingWatchItems(silentTargetUris)
                                    val summary = buildString {
                                        append("Auto-sorted ${outcome.succeeded} file${if (outcome.succeeded == 1) "" else "s"}")
                                        if (outcome.skipped > 0) append(", ${outcome.skipped} skipped")
                                        if (outcome.failed > 0) append(", ${outcome.failed} failed")
                                    }
                                    prefs.setLastAutoWatchStatus(System.currentTimeMillis(), summary)
                                    AutoWatchNotifications.showSortCompleteNotification(
                                        context = applicationContext,
                                        succeeded = outcome.succeeded,
                                        skipped = outcome.skipped,
                                        failed = outcome.failed,
                                        failureReason = outcome.lastFailureReason,
                                        undoBatchId = outcome.batchId
                                    )
                                }

                                val activeList = repository.getActivePendingWatch()
                                if (activeList.isNotEmpty()) {
                                    if (silentTargetUris.isEmpty()) {
                                        val summary = "Found ${entities.size} new anime file${if (entities.size == 1) "" else "s"}"
                                        prefs.setLastAutoWatchStatus(System.currentTimeMillis(), summary)
                                    }
                                    when (settings.autoWatchMode) {
                                        AutoWatchMode.CONFIRM_AND_SORT, AutoWatchMode.SILENT_AUTO_SORT ->
                                            AutoWatchNotifications.showConfirmSortNotification(applicationContext, activeList)
                                        AutoWatchMode.LIST_ONLY ->
                                            AutoWatchNotifications.showListOnlyNotification(applicationContext, activeList)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            delay(POLL_INTERVAL_MS)
        }
    }

    private fun updateStatusNotification(folderLabel: String, stopAtMs: Long, force: Boolean) {
        val now = System.currentTimeMillis()
        val minuteBucket = if (stopAtMs > 0L) ((stopAtMs - now).coerceAtLeast(0L) / 60_000L) else -1L
        val key = "$folderLabel|$minuteBucket"
        if (!force && key == lastNotifKey && (now - lastNotifUpdatedAtMs) < 30_000L) {
            return
        }
        lastNotifKey = key
        lastNotifUpdatedAtMs = now
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = AutoWatchNotifications.buildForegroundWatcherNotification(
            context = applicationContext,
            folderLabel = folderLabel,
            stopAtMs = stopAtMs
        )
        runCatching {
            manager.notify(AutoWatchNotifications.NOTIFICATION_ID_SERVICE, notif)
        }
    }

    private fun stopSelfCleanly() {
        watchJob?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.watch.SERVICE_START"
        const val ACTION_STOP = "com.example.watch.SERVICE_STOP"
        const val ACTION_REFRESH_NOTIFICATION = "com.example.watch.SERVICE_REFRESH_NOTIFICATION"
        const val ACTION_SORT_PENDING = "com.example.watch.SERVICE_SORT_PENDING"
        private const val POLL_INTERVAL_MS = 50L
        private const val STABILIZE_WINDOW_MS = 600L
        private const val SETTINGS_REFRESH_MS = 1_500L
        private const val KNOWN_URIS_REFRESH_MS = 1_500L
        private const val LIBRARY_CACHE_MS = 60_000L
    }
}
