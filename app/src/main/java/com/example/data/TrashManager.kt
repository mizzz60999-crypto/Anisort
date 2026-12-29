package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Manages the 24-hour Trash bin in app-private storage so deleted SAF files can always
 * be restored cleanly back to their original Anime library folder or auto-purged after 1 day.
 */
class TrashManager(
    private val context: Context,
    private val trashDao: TrashItemDao,
    private val safManager: SafFileManager
) {
    private val trashDir: File
        get() = File(context.filesDir, "trash").apply { mkdirs() }

    suspend fun moveEpisodeToTrash(
        seriesName: String,
        episode: LibraryEpisode
    ): Result<TrashItemEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = episode.name.replace(Regex("""[^a-zA-Z0-9._\-() ]"""), "_").takeLast(90)
            val localFile = File(trashDir, "${UUID.randomUUID()}_$safeName")
            var copiedBytes = 0L
            try {
                val input = context.contentResolver.openInputStream(episode.uri)
                    ?: error("Could not read ${episode.name}")
                input.use { inp ->
                    FileOutputStream(localFile).use { out ->
                        copiedBytes = inp.copyTo(out, 64 * 1024)
                        out.flush()
                    }
                }
            } catch (e: Exception) {
                localFile.delete()
                throw e
            }

            if (copiedBytes <= 0L && episode.sizeBytes > 0L) {
                localFile.delete()
                error("Trash copy was empty for ${episode.name}")
            }

            // Delete the original SAF document now that it's safely copied to Trash
            safManager.deleteDocumentUri(episode.uri)

            val relativeFolder = buildString {
                append(seriesName)
                if (episode.subfolderName.isNotBlank()) {
                    append('/')
                    append(episode.subfolderName)
                }
            }
            val now = System.currentTimeMillis()
            val entity = TrashItemEntity(
                originalFileUri = episode.uri.toString(),
                originalSeriesName = seriesName,
                originalRelativeFolder = relativeFolder,
                fileName = episode.name,
                mimeType = episode.mimeType,
                sizeBytes = if (copiedBytes > 0L) copiedBytes else episode.sizeBytes,
                localTrashPath = localFile.absolutePath,
                deletedAt = now,
                expiresAt = now + TRASH_RETENTION_MS
            )
            val id = trashDao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun restoreFromTrash(
        item: TrashItemEntity,
        destTreeUri: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val localFile = File(item.localTrashPath)
            if (!localFile.exists()) {
                trashDao.deleteById(item.id)
                error("Trashed file no longer exists on device")
            }
            val res = safManager.restoreFileToLibrary(
                destTreeUri = destTreeUri,
                relativeFolder = item.originalRelativeFolder,
                fileName = item.fileName,
                mimeType = item.mimeType,
                sourceFile = localFile
            )
            when (res) {
                is FileTransferResult.Success -> {
                    runCatching { localFile.delete() }
                    trashDao.deleteById(item.id)
                }
                is FileTransferResult.Skipped -> error(res.reason)
                is FileTransferResult.Failure -> error(res.errorMessage)
            }
        }
    }

    suspend fun deletePermanently(item: TrashItemEntity) = withContext(Dispatchers.IO) {
        runCatching { File(item.localTrashPath).delete() }
        trashDao.deleteById(item.id)
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val all = trashDao.getAll()
        all.forEach { runCatching { File(it.localTrashPath).delete() } }
        trashDao.clearAll()
        all.size
    }

    suspend fun purgeExpired(nowMs: Long = System.currentTimeMillis()): Int = withContext(Dispatchers.IO) {
        val expired = trashDao.getExpired(nowMs)
        expired.forEach { item ->
            runCatching { File(item.localTrashPath).delete() }
            trashDao.deleteById(item.id)
        }
        expired.size
    }

    companion object {
        const val TRASH_RETENTION_MS = 24L * 60L * 60L * 1000L

        fun formatCountdown(expiresAt: Long, nowMs: Long = System.currentTimeMillis()): String {
            val remMs = (expiresAt - nowMs).coerceAtLeast(0L)
            if (remMs <= 0L) return "Expiring…"
            val totalSec = remMs / 1000L
            val hours = totalSec / 3600L
            val mins = (totalSec % 3600L) / 60L
            val secs = totalSec % 60L
            return when {
                hours > 0L -> "${hours}h ${mins}m left"
                mins > 0L -> "${mins}m ${secs}s left"
                else -> "${secs}s left"
            }
        }
    }
}
