package com.example.watch

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.AppContainer
import com.example.data.AutoWatchMode
import com.example.data.MalLookupOutcome
import com.example.data.PendingWatchEntity
import com.example.parser.AnimeFilenameParser
import com.example.parser.FileCategory
import kotlinx.coroutines.flow.first

class AutoWatchScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = AppContainer(applicationContext)
        val repository = container.repository
        val settings = repository.settingsFlow.first()
        if (settings.autoWatchStopAtMs > 0L && System.currentTimeMillis() >= settings.autoWatchStopAtMs) {
            repository.preferences.setAutoWatchEnabled(false)
            repository.preferences.setAutoWatchStopAtMs(0L)
            repository.preferences.setLastAutoWatchStatus(
                timestampMs = System.currentTimeMillis(),
                summary = "Auto-Watch stopped by timer"
            )
            AutoWatchScheduler.syncPeriodicScan(applicationContext, false, settings.autoWatchIntervalMinutes)
            AutoWatchNotifications.showTimerStoppedNotification(applicationContext)
            return Result.success()
        }

        val sourceStr = settings.sourceTreeUri
        if (sourceStr.isNullOrBlank() || !repository.safManager.hasPersistedAccess(sourceStr)) {
            repository.preferences.setLastAutoWatchStatus(
                timestampMs = System.currentTimeMillis(),
                summary = "Skipped: connect a Downloads subfolder first"
            )
            return Result.success()
        }

        val sourceUri = Uri.parse(sourceStr)
        val destUri = settings.destTreeUri
            ?.takeIf { repository.safManager.hasPersistedAccess(it) }
            ?.let { Uri.parse(it) }

        val existingFolders = if (destUri != null) {
            repository.safManager.scanLibrarySeries(
                destTreeUri = destUri,
                allowedExtensions = AnimeFilenameParser.VIDEO_EXTENSIONS + AnimeFilenameParser.SUBTITLE_EXTENSIONS
            ).getOrNull()?.map { it.name }.orEmpty()
        } else {
            emptyList()
        }

        val scanResult = repository.scanAndParseInbox(
            sourceUri = sourceUri,
            destUri = destUri,
            includeSubfolders = settings.includeSubfolders,
            sortSubtitles = settings.sortSubtitles,
            translateFolderNames = settings.translateFolderNames,
            existingLibraryFolders = existingFolders
        )

        val scanned = scanResult.getOrElse { err ->
            repository.preferences.setLastAutoWatchStatus(
                timestampMs = System.currentTimeMillis(),
                summary = "Scan failed: ${err.localizedMessage ?: "unable to read folder"}"
            )
            return Result.retry()
        }

        if (com.example.data.AnimeSortRepository.transferMutex.isLocked) {
            return Result.success()
        }

        val knownUris = repository.getAllPendingWatchUris()
        val now = System.currentTimeMillis()
        val newCandidates = scanned.filter { item ->
            val ageMs = now - item.rawFile.lastModified
            item.parsed.category != FileCategory.IGNORED &&
                item.parsed.confidenceScore >= 55 &&
                item.id !in knownUris &&
                item.rawFile.sizeBytes > 0L &&
                ageMs >= 10_000L &&
                repository.safManager.isFileReadable(item.rawFile.uri)
        }
        if (newCandidates.isNotEmpty()) {
            val seriesRules = repository.getAllSeriesRules().associateBy { it.seriesKey }
            val entities = mutableListOf<PendingWatchEntity>()
            val silentTargetUris = mutableListOf<String>()
            for (item in newCandidates) {
                var parsed = item.parsed
                val rule = repository.findSeriesRule(parsed, seriesRules)
                if (repository.isIgnoredBySeriesRule(parsed, rule)) continue
                if (settings.onlineMalLookup && rule?.keepOriginalTitle != true) {
                    val (enriched, outcome) = repository.lookupMalOnline(
                        parsed = parsed,
                        existingLibraryFolders = existingFolders,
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
                    detectedAt = now,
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
            }
            if (silentTargetUris.isNotEmpty()) {
                val outcome = repository.sortPendingWatchItems(silentTargetUris)
                val summary = buildString {
                    append("Auto-sorted ${outcome.succeeded} file${if (outcome.succeeded == 1) "" else "s"}")
                    if (outcome.skipped > 0) append(", ${outcome.skipped} skipped")
                    if (outcome.failed > 0) append(", ${outcome.failed} failed")
                }
                repository.preferences.setLastAutoWatchStatus(System.currentTimeMillis(), summary)
                AutoWatchNotifications.showSortCompleteNotification(
                    context = applicationContext,
                    succeeded = outcome.succeeded,
                    skipped = outcome.skipped,
                    failed = outcome.failed,
                    failureReason = outcome.lastFailureReason,
                    undoBatchId = outcome.batchId
                )
            }
        }

        val activeList = repository.getActivePendingWatch()
        val summary = when {
            newCandidates.isNotEmpty() -> "Found ${newCandidates.size} new anime file${if (newCandidates.size == 1) "" else "s"}"
            activeList.isNotEmpty() -> "${activeList.size} incoming anime waiting for review"
            else -> "No new anime downloads found"
        }
        repository.preferences.setLastAutoWatchStatus(now, summary)

        if (newCandidates.isNotEmpty() && activeList.isNotEmpty()) {
            when (settings.autoWatchMode) {
                AutoWatchMode.CONFIRM_AND_SORT, AutoWatchMode.SILENT_AUTO_SORT ->
                    AutoWatchNotifications.showConfirmSortNotification(applicationContext, activeList)
                AutoWatchMode.LIST_ONLY ->
                    AutoWatchNotifications.showListOnlyNotification(applicationContext, activeList)
            }
        }

        return Result.success()
    }
}
