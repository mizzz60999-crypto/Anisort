package com.example.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class RawFileEntry(
    val uri: Uri,
    val parentUri: Uri,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val relativeSubdir: String
)

data class LibraryEpisode(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val subfolderName: String
)

data class LibrarySeriesFolder(
    val name: String,
    val folderUri: Uri,
    val episodeCount: Int,
    val totalSizeBytes: Long,
    val seasonLabels: List<String>,
    val episodes: List<LibraryEpisode>
)

sealed class FileTransferResult {
    data class Success(
        val destinationFileUri: Uri,
        val finalFileName: String,
        val operation: String // "MOVED" or "COPIED"
    ) : FileTransferResult()

    data class Skipped(val reason: String) : FileTransferResult()
    data class Failure(val errorMessage: String) : FileTransferResult()
}

/**
 * Zero-permission Storage Access Framework file engine backed by DocumentsContract.
 * Works cleanly on Android 7 through Android 17+ without broad storage permissions.
 */
class SafFileManager(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver

    fun takePersistablePermission(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            resolver.takePersistableUriPermission(treeUri, flags)
        }
    }

    fun takeBestEffortReadWritePermission(uri: Uri) {
        runCatching {
            resolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }.onFailure {
            runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun hasPersistedAccess(treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return resolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission && it.isWritePermission
        }
    }

    fun releasePersistablePermission(treeUriString: String?) {
        if (treeUriString.isNullOrBlank()) return
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            resolver.releasePersistableUriPermission(uri, flags)
        }
    }

    fun extractDisplayFolderName(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        if (docId.isBlank()) return treeUri.lastPathSegment ?: "Selected Folder"
        val afterColon = docId.substringAfter(':', docId)
        return afterColon.substringAfterLast('/').ifBlank { "Root Storage" }
    }

    /**
     * Reads metadata for individual files selected via ACTION_OPEN_DOCUMENT or shared from
     * browsers/ad-blockers/file managers. Handles content:// (DocumentsContract + OpenableColumns)
     * and file:// URIs reliably.
     */
    suspend fun readPickedDocuments(uris: List<Uri>): List<RawFileEntry> = withContext(Dispatchers.IO) {
        val docProjection = arrayOf(
            OpenableColumns.DISPLAY_NAME,
            OpenableColumns.SIZE,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        uris.mapNotNull { uri ->
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val path = uri.path ?: return@mapNotNull null
                val f = File(path)
                if (!f.exists() || !f.isFile) return@mapNotNull null
                val parentUri = f.parentFile?.let { Uri.fromFile(it) } ?: Uri.EMPTY
                return@mapNotNull RawFileEntry(
                    uri = uri,
                    parentUri = parentUri,
                    name = f.name,
                    mimeType = inferMimeType(f.name),
                    sizeBytes = f.length(),
                    lastModified = f.lastModified().takeIf { it > 0 } ?: System.currentTimeMillis(),
                    relativeSubdir = ""
                )
            }

            takeBestEffortReadWritePermission(uri)
            val queried = runCatching {
                resolver.query(uri, docProjection, null, null, null)?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx) else null
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val mime = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) cursor.getString(mimeIdx) else null
                    val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else System.currentTimeMillis()
                    Triple(name, size, mime to mod)
                }
            }.getOrNull() ?: runCatching {
                // Some browser/ad-blocker providers fail when DocumentsContract columns are requested
                val simpleProj = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
                resolver.query(uri, simpleProj, null, null, null)?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx) else null
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    Triple(name, size, resolver.getType(uri) to System.currentTimeMillis())
                }
            }.getOrNull()

            val fallbackName = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
                ?.takeIf { it.isNotBlank() }
                ?.let { raw ->
                    val decoded = runCatching { Uri.decode(raw) }.getOrDefault(raw)
                    if (decoded.contains('.')) decoded else {
                        val ext = extensionForMime(resolver.getType(uri))
                        if (ext != null) "$decoded.$ext" else decoded
                    }
                }
            val resolvedName = queried?.first?.takeIf { it.isNotBlank() } ?: fallbackName ?: return@mapNotNull null

            // Verify stream is actually readable for unknown/shared URIs
            val reportedSize = queried?.second ?: 0L
            val resolvedSize = if (reportedSize > 0L) reportedSize else {
                runCatching {
                    resolver.openAssetFileDescriptor(uri, "r")?.use { it.length.coerceAtLeast(0L) } ?: 0L
                }.getOrDefault(0L)
            }
            val mime = queried?.third?.first?.takeIf { it.isNotBlank() }
                ?: resolver.getType(uri)?.takeIf { it.isNotBlank() }
                ?: inferMimeType(resolvedName)
            val mod = queried?.third?.second ?: System.currentTimeMillis()
            val parentUri = deriveParentUri(uri)

            RawFileEntry(
                uri = uri,
                parentUri = parentUri,
                name = resolvedName,
                mimeType = mime,
                sizeBytes = resolvedSize,
                lastModified = mod,
                relativeSubdir = ""
            )
        }
    }

    private fun deriveParentUri(docUri: Uri): Uri {
        val docId = runCatching { DocumentsContract.getDocumentId(docUri) }.getOrNull() ?: return Uri.EMPTY
        if (docUri.authority == EXTERNAL_STORAGE_AUTHORITY && docId.contains(':')) {
            val volume = docId.substringBefore(':')
            val path = docId.substringAfter(':')
            val parentPath = path.substringBeforeLast('/', "")
            val parentDocId = if (parentPath.isEmpty()) "$volume:" else "$volume:$parentPath"
            return runCatching {
                DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, parentDocId)
            }.getOrDefault(Uri.EMPTY)
        }
        return Uri.EMPTY
    }

    companion object {
        const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

        fun downloadsInitialUri(): Uri =
            DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:Download")

        fun storageRootInitialUri(): Uri =
            DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:")

        /**
         * Converts a saved SAF tree URI or document URI into an EXTRA_INITIAL_URI suitable for
         * reopening the picker at the exact last-used folder.
         */
        fun initialUriFromSaved(savedUriString: String?, fallback: Uri): Uri {
            if (savedUriString.isNullOrBlank()) return fallback
            return runCatching {
                val parsed = Uri.parse(savedUriString)
                when {
                    DocumentsContract.isTreeUri(parsed) -> {
                        val docId = DocumentsContract.getTreeDocumentId(parsed)
                        DocumentsContract.buildDocumentUri(parsed.authority ?: EXTERNAL_STORAGE_AUTHORITY, docId)
                    }
                    else -> parsed
                }
            }.getOrDefault(fallback)
        }
    }

    suspend fun scanSourceFiles(
        sourceTreeUri: Uri,
        destTreeUri: Uri?,
        includeSubfolders: Boolean,
        allowedExtensions: Set<String>
    ): Result<List<RawFileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(sourceTreeUri)
            val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(sourceTreeUri, rootDocId)
            val destDocId = destTreeUri?.let {
                runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull()
            }
            val collected = mutableListOf<RawFileEntry>()
            val visited = mutableSetOf<String>()
            scanRecursive(
                treeUri = sourceTreeUri,
                parentDocId = rootDocId,
                parentDocUri = rootDocUri,
                destDocId = destDocId,
                relativePath = "",
                includeSubfolders = includeSubfolders,
                allowedExtensions = allowedExtensions,
                visited = visited,
                out = collected,
                depth = 0
            )
            collected.sortedByDescending { it.lastModified }
        }
    }

    private fun scanRecursive(
        treeUri: Uri,
        parentDocId: String,
        parentDocUri: Uri,
        destDocId: String?,
        relativePath: String,
        includeSubfolders: Boolean,
        allowedExtensions: Set<String>,
        visited: MutableSet<String>,
        out: MutableList<RawFileEntry>,
        depth: Int
    ) {
        if (depth > 5 || !visited.add(parentDocId)) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            while (cursor.moveToNext()) {
                val docId = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx) ?: continue
                val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    // Never scan inside the collective Anime destination folder if nested inside Downloads!
                    if (includeSubfolders && docId != destDocId && !name.startsWith(".")) {
                        val nextRel = if (relativePath.isEmpty()) name else "$relativePath/$name"
                        val childFolderUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        scanRecursive(
                            treeUri = treeUri,
                            parentDocId = docId,
                            parentDocUri = childFolderUri,
                            destDocId = destDocId,
                            relativePath = nextRel,
                            includeSubfolders = true,
                            allowedExtensions = allowedExtensions,
                            visited = visited,
                            out = out,
                            depth = depth + 1
                        )
                    }
                } else {
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext in allowedExtensions) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        out += RawFileEntry(
                            uri = docUri,
                            parentUri = parentDocUri,
                            name = name,
                            mimeType = mime,
                            sizeBytes = size,
                            lastModified = modified,
                            relativeSubdir = relativePath
                        )
                    }
                }
            }
        }
    }

    suspend fun scanLibrarySeries(
        destTreeUri: Uri,
        allowedExtensions: Set<String>
    ): Result<List<LibrarySeriesFolder>> = withContext(Dispatchers.IO) {
        runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(destTreeUri)
            val topChildren = listDirectChildren(destTreeUri, rootDocId)
            val seriesList = mutableListOf<LibrarySeriesFolder>()

            for (child in topChildren) {
                if (child.mimeType != DocumentsContract.Document.MIME_TYPE_DIR) continue
                if (child.name.startsWith(".")) continue
                val subEpisodes = mutableListOf<LibraryEpisode>()
                val seasonSet = linkedSetOf<String>()
                collectLibraryEpisodes(
                    treeUri = destTreeUri,
                    folderDocId = child.docId,
                    subfolderLabel = "",
                    allowedExtensions = allowedExtensions,
                    seasonSet = seasonSet,
                    out = subEpisodes,
                    depth = 0
                )
                seriesList += LibrarySeriesFolder(
                    name = child.name,
                    folderUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, child.docId),
                    episodeCount = subEpisodes.size,
                    totalSizeBytes = subEpisodes.sumOf { it.sizeBytes },
                    seasonLabels = seasonSet.toList().sorted(),
                    episodes = subEpisodes.sortedBy { it.name.lowercase() }
                )
            }
            seriesList.sortedBy { it.name.lowercase() }
        }
    }

    private fun collectLibraryEpisodes(
        treeUri: Uri,
        folderDocId: String,
        subfolderLabel: String,
        allowedExtensions: Set<String>,
        seasonSet: MutableSet<String>,
        out: MutableList<LibraryEpisode>,
        depth: Int
    ) {
        if (depth > 3) return
        val children = listDirectChildren(treeUri, folderDocId)
        for (item in children) {
            if (item.mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                if (item.name.startsWith(".")) continue
                seasonSet += item.name
                collectLibraryEpisodes(
                    treeUri = treeUri,
                    folderDocId = item.docId,
                    subfolderLabel = item.name,
                    allowedExtensions = allowedExtensions,
                    seasonSet = seasonSet,
                    out = out,
                    depth = depth + 1
                )
            } else {
                val ext = item.name.substringAfterLast('.', "").lowercase()
                if (ext in allowedExtensions) {
                    out += LibraryEpisode(
                        uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, item.docId),
                        name = item.name,
                        mimeType = item.mimeType,
                        sizeBytes = item.sizeBytes,
                        subfolderName = subfolderLabel
                    )
                }
            }
        }
    }

    suspend fun transferFile(
        sourceFileUri: Uri,
        sourceParentUri: Uri,
        sourceSizeBytes: Long,
        sourceMimeType: String,
        destTreeUri: Uri,
        relativeFolderPath: String,
        targetFileName: String,
        moveMode: Boolean,
        conflictPolicy: ConflictPolicy,
        replaceExistingUri: Uri? = null,
        sourceOriginalName: String? = null,
        sourceTreeUri: Uri? = null
    ): FileTransferResult = withContext(Dispatchers.IO) {
        var createdPlaceholderUri: Uri? = null
        try {
            if (replaceExistingUri != null && sourceFileUri == replaceExistingUri) {
                return@withContext FileTransferResult.Skipped("File is already in that location")
            }

            val segments = relativeFolderPath.split('/').map { it.trim() }.filter { it.isNotEmpty() }
            val destRootDocId = DocumentsContract.getTreeDocumentId(destTreeUri)
            var currentFolderDocId = destRootDocId

            for (segment in segments) {
                currentFolderDocId = findOrCreateSubdirectory(destTreeUri, currentFolderDocId, segment)
                    ?: return@withContext FileTransferResult.Failure("Could not create folder: $segment")
            }

            val existingChildren = listDirectChildren(destTreeUri, currentFolderDocId)
                .filter { it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR }
            val existingFiles = existingChildren.map { it.name.lowercase() }.toSet()

            val isReplacing = replaceExistingUri != null
            val resolvedName = if (!isReplacing && targetFileName.lowercase() in existingFiles) {
                when (conflictPolicy) {
                    ConflictPolicy.SKIP -> return@withContext FileTransferResult.Skipped("File already exists")
                    ConflictPolicy.RENAME_SUFFIX -> makeUniqueName(targetFileName, existingFiles)
                    ConflictPolicy.REPLACE_BETTER -> {
                        val existingMatch = existingChildren.firstOrNull { it.name.equals(targetFileName, ignoreCase = true) }
                        if (existingMatch != null && sourceSizeBytes > existingMatch.sizeBytes && existingMatch.sizeBytes >= 0L) {
                            targetFileName
                        } else {
                            return@withContext FileTransferResult.Skipped("Existing file is same or better quality")
                        }
                    }
                }
            } else {
                targetFileName
            }

            val autoReplaceDocUri = if (!isReplacing && conflictPolicy == ConflictPolicy.REPLACE_BETTER) {
                existingChildren.firstOrNull { it.name.equals(targetFileName, ignoreCase = true) }?.let {
                    DocumentsContract.buildDocumentUriUsingTree(destTreeUri, it.docId)
                }
            } else {
                null
            }
            val effectiveReplaceUri = replaceExistingUri ?: autoReplaceDocUri
            val targetFolderUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, currentFolderDocId)
            val originalName = sourceOriginalName ?: queryDisplayName(sourceFileUri)

            // Resolve a live, readable source URI with short retries to ride out 1DM/FUSE finalization lag
            var activeSourceUri = sourceFileUri
            var activeParentUri = sourceParentUri
            var actualSourceSize = if (sourceSizeBytes > 0L) sourceSizeBytes else queryFileSize(activeSourceUri)
            var sourceReadable = isUriReadableNonEmpty(activeSourceUri)

            if (!sourceReadable) {
                val retryDelays = longArrayOf(800L, 1500L)
                for (delayMs in retryDelays) {
                    val alreadyInTarget = findMatchingChild(destTreeUri, currentFolderDocId, originalName, resolvedName)
                    if (alreadyInTarget != null && alreadyInTarget.sizeBytes > 0L && !doesUriExist(activeSourceUri)) {
                        val uri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, alreadyInTarget.docId)
                        return@withContext FileTransferResult.Success(uri, alreadyInTarget.name, "MOVED")
                    }
                    kotlinx.coroutines.delay(delayMs)
                    if (sourceTreeUri != null && !originalName.isNullOrBlank()) {
                        val refreshed = findSourceEntryByName(sourceTreeUri, destTreeUri, originalName)
                        if (refreshed != null) {
                            activeSourceUri = refreshed.uri
                            activeParentUri = refreshed.parentUri
                            if (refreshed.sizeBytes > 0L) actualSourceSize = refreshed.sizeBytes
                        }
                    }
                    if (isUriReadableNonEmpty(activeSourceUri)) {
                        sourceReadable = true
                        val queriedSize = queryFileSize(activeSourceUri)
                        if (queriedSize > 0L) actualSourceSize = queriedSize
                        break
                    }
                }
            }

            if (!sourceReadable) {
                val alreadyInTarget = findMatchingChild(destTreeUri, currentFolderDocId, originalName, resolvedName)
                if (alreadyInTarget != null && alreadyInTarget.sizeBytes > 0L) {
                    val uri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, alreadyInTarget.docId)
                    return@withContext FileTransferResult.Success(uri, alreadyInTarget.name, "MOVED")
                }
                return@withContext FileTransferResult.Failure(
                    if (actualSourceSize == 0L) "Source file is empty (0 bytes) or no longer exists"
                    else "File is still being finalized by your downloader — try again in a moment"
                )
            }

            // Fast path: move inside same provider/authority using DocumentsContract.moveDocument
            if (moveMode && activeParentUri != Uri.EMPTY && activeSourceUri.authority == destTreeUri.authority) {
                val movedUri = runCatching {
                    DocumentsContract.moveDocument(resolver, activeSourceUri, activeParentUri, targetFolderUri)
                }.getOrNull()

                // Verify whether the OEM provider actually moved the file (even if moveDocument returned null!)
                val verifiedMovedUri = movedUri ?: run {
                    val movedChild = findMatchingChild(destTreeUri, currentFolderDocId, originalName, resolvedName)
                    val srcStillExists = doesUriExist(activeSourceUri)
                    if (movedChild != null && (!srcStillExists || movedChild.sizeBytes > 0L)) {
                        DocumentsContract.buildDocumentUriUsingTree(destTreeUri, movedChild.docId)
                    } else null
                }

                if (verifiedMovedUri != null) {
                    val movedSize = queryFileSize(verifiedMovedUri)
                    if (movedSize > 0L || actualSourceSize == 0L) {
                        if (effectiveReplaceUri != null && effectiveReplaceUri != verifiedMovedUri) {
                            runCatching { DocumentsContract.deleteDocument(resolver, effectiveReplaceUri) }
                        }
                        val currentName = queryDisplayName(verifiedMovedUri) ?: originalName ?: resolvedName
                        val (finalUri, finalName) = if (currentName != resolvedName) {
                            val existingNow = listDirectChildren(destTreeUri, currentFolderDocId)
                                .filter { it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR }
                                .map { it.name.lowercase() }
                                .toSet()
                            val renameTarget = if (resolvedName.lowercase() in existingNow && !currentName.equals(resolvedName, ignoreCase = true)) {
                                makeUniqueName(resolvedName, existingNow)
                            } else {
                                resolvedName
                            }
                            val renamed = runCatching {
                                DocumentsContract.renameDocument(resolver, verifiedMovedUri, renameTarget)
                            }.getOrNull()
                            if (renamed != null) renamed to renameTarget else verifiedMovedUri to currentName
                        } else {
                            verifiedMovedUri to currentName
                        }
                        return@withContext FileTransferResult.Success(finalUri, finalName, "MOVED")
                    }
                }
            }

            // Safe Copy path: open the source stream FIRST so we never create 0-byte ghosts on read errors
            var inputStream: java.io.InputStream? = null
            var lastOpenError: Throwable? = null
            val openAttempts = 2
            for (attempt in 0 until openAttempts) {
                if (attempt > 0) {
                    kotlinx.coroutines.delay(1000L)
                    if (sourceTreeUri != null && !originalName.isNullOrBlank()) {
                        findSourceEntryByName(sourceTreeUri, destTreeUri, originalName)?.let { refreshed ->
                            activeSourceUri = refreshed.uri
                            activeParentUri = refreshed.parentUri
                            if (refreshed.sizeBytes > 0L) actualSourceSize = refreshed.sizeBytes
                        }
                    }
                }
                val opened = runCatching { resolver.openInputStream(activeSourceUri) }
                if (opened.isSuccess && opened.getOrNull() != null) {
                    inputStream = opened.getOrNull()
                    break
                } else {
                    lastOpenError = opened.exceptionOrNull()
                }
            }

            if (inputStream == null) {
                // One more OEM check: did moveDocument already place the file in the target folder?
                val alreadyInTarget = findMatchingChild(destTreeUri, currentFolderDocId, originalName, resolvedName)
                if (alreadyInTarget != null && alreadyInTarget.sizeBytes > 0L) {
                    val uri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, alreadyInTarget.docId)
                    return@withContext FileTransferResult.Success(uri, alreadyInTarget.name, "MOVED")
                }
                return@withContext FileTransferResult.Failure(
                    formatTransferError(lastOpenError, "Failed to open source file")
                )
            }

            val writeName = if (resolvedName.lowercase() in existingFiles) {
                makeUniqueName(resolvedName, existingFiles)
            } else {
                resolvedName
            }
            val effectiveMime = if (sourceMimeType.isBlank() || sourceMimeType == "application/octet-stream") {
                inferMimeType(resolvedName)
            } else {
                sourceMimeType
            }

            var bytesCopied = 0L
            val createdUri: Uri
            try {
                createdUri = DocumentsContract.createDocument(resolver, targetFolderUri, effectiveMime, writeName)
                    ?: run {
                        inputStream.close()
                        return@withContext FileTransferResult.Failure("Unable to create target file")
                    }
                createdPlaceholderUri = createdUri

                inputStream.use { input ->
                    val outStream = resolver.openOutputStream(createdUri, "w")
                    if (outStream == null) {
                        runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
                        createdPlaceholderUri = null
                        return@withContext FileTransferResult.Failure("Failed to open output stream")
                    }
                    outStream.use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            bytesCopied += read
                        }
                        output.flush()
                    }
                }
            } catch (e: Exception) {
                runCatching { inputStream.close() }
                throw e
            }

            if (bytesCopied <= 0L || (actualSourceSize > 0L && bytesCopied != actualSourceSize)) {
                runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
                createdPlaceholderUri = null
                return@withContext FileTransferResult.Failure(
                    if (bytesCopied <= 0L) "Copied file was empty (0 bytes) — removed safely"
                    else "Copy size mismatch ($bytesCopied / $actualSourceSize)"
                )
            }

            // Copy verified! Clear placeholder tracking so catch won't delete the valid file
            createdPlaceholderUri = null

            var finalUri = createdUri
            var finalName = writeName
            if (effectiveReplaceUri != null && effectiveReplaceUri != createdUri) {
                val oldDeleted = runCatching { DocumentsContract.deleteDocument(resolver, effectiveReplaceUri) }.getOrDefault(false)
                if (oldDeleted && writeName != resolvedName) {
                    val renamed = runCatching {
                        DocumentsContract.renameDocument(resolver, createdUri, resolvedName)
                    }.getOrNull()
                    if (renamed != null) {
                        finalUri = renamed
                        finalName = resolvedName
                    }
                }
            }

            if (moveMode) {
                val deleted = runCatching { DocumentsContract.deleteDocument(resolver, activeSourceUri) }.getOrDefault(false)
                val op = if (deleted) "MOVED" else "COPIED"
                FileTransferResult.Success(finalUri, finalName, op)
            } else {
                FileTransferResult.Success(finalUri, finalName, "COPIED")
            }
        } catch (e: SecurityException) {
            createdPlaceholderUri?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
            FileTransferResult.Failure("Folder permission expired. Re-select folders.")
        } catch (e: Exception) {
            createdPlaceholderUri?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
            FileTransferResult.Failure(formatTransferError(e, "Transfer failed"))
        }
    }

    suspend fun isFileReadable(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        isUriReadableNonEmpty(uri)
    }

    suspend fun deleteDocumentUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)
    }

    suspend fun deleteFolderIfEmpty(destTreeUri: Uri, folderUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val docId = DocumentsContract.getDocumentId(folderUri)
            fun isEffectivelyEmpty(id: String, depth: Int): Boolean {
                if (depth > 3) return false
                val children = listDirectChildren(destTreeUri, id)
                for (c in children) {
                    if (c.mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (!isEffectivelyEmpty(c.docId, depth + 1)) return false
                    } else {
                        return false
                    }
                }
                return true
            }
            if (isEffectivelyEmpty(docId, 0)) {
                DocumentsContract.deleteDocument(resolver, folderUri)
            } else {
                false
            }
        }.getOrDefault(false)
    }

    suspend fun restoreFileToLibrary(
        destTreeUri: Uri,
        relativeFolder: String,
        fileName: String,
        mimeType: String,
        sourceFile: File
    ): FileTransferResult = withContext(Dispatchers.IO) {
        var createdUri: Uri? = null
        try {
            val segments = relativeFolder.split('/').map { it.trim() }.filter { it.isNotEmpty() }
            var currentFolderDocId = DocumentsContract.getTreeDocumentId(destTreeUri)
            for (seg in segments) {
                currentFolderDocId = findOrCreateSubdirectory(destTreeUri, currentFolderDocId, seg)
                    ?: return@withContext FileTransferResult.Failure("Could not create folder: $seg")
            }
            val existingNames = listDirectChildren(destTreeUri, currentFolderDocId)
                .filter { it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR }
                .map { it.name.lowercase() }
                .toSet()
            val targetName = if (fileName.lowercase() in existingNames) {
                makeUniqueName(fileName, existingNames)
            } else {
                fileName
            }
            val effectiveMime = if (mimeType.isBlank() || mimeType == "application/octet-stream") {
                inferMimeType(targetName)
            } else {
                mimeType
            }
            val targetFolderUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, currentFolderDocId)
            createdUri = DocumentsContract.createDocument(resolver, targetFolderUri, effectiveMime, targetName)
                ?: return@withContext FileTransferResult.Failure("Could not create restored file")
            var copied = 0L
            sourceFile.inputStream().use { inp ->
                resolver.openOutputStream(createdUri, "w")?.use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = inp.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        copied += read
                    }
                    out.flush()
                } ?: run {
                    runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
                    return@withContext FileTransferResult.Failure("Failed to write restored file")
                }
            }
            if (copied <= 0L && sourceFile.length() > 0L) {
                runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
                return@withContext FileTransferResult.Failure("Restored file was empty")
            }
            FileTransferResult.Success(createdUri, targetName, "MOVED")
        } catch (e: Exception) {
            createdUri?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
            FileTransferResult.Failure(formatTransferError(e, "Restore failed"))
        }
    }

    suspend fun findExistingDestinationFile(
        destTreeUri: Uri,
        relativeFolderPath: String,
        targetFileName: String,
        originalName: String? = null
    ): Pair<Uri, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val segments = relativeFolderPath.split('/').map { it.trim() }.filter { it.isNotEmpty() }
            var currentFolderDocId = DocumentsContract.getTreeDocumentId(destTreeUri)
            for (segment in segments) {
                val match = listDirectChildren(destTreeUri, currentFolderDocId).firstOrNull {
                    it.mimeType == DocumentsContract.Document.MIME_TYPE_DIR &&
                        it.name.equals(segment, ignoreCase = true)
                } ?: return@runCatching null
                currentFolderDocId = match.docId
            }
            val found = findMatchingChild(destTreeUri, currentFolderDocId, originalName, targetFileName)
                ?: return@runCatching null
            if (found.sizeBytes <= 0L) return@runCatching null
            DocumentsContract.buildDocumentUriUsingTree(destTreeUri, found.docId) to found.name
        }.getOrNull()
    }

    private fun findSourceEntryByName(
        sourceTreeUri: Uri,
        destTreeUri: Uri?,
        fileName: String
    ): RawFileEntry? = runCatching {
        val rootDocId = DocumentsContract.getTreeDocumentId(sourceTreeUri)
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(sourceTreeUri, rootDocId)
        val destDocId = destTreeUri?.let {
            runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull()
        }
        val collected = mutableListOf<RawFileEntry>()
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val allowed = if (ext.isNotBlank()) setOf(ext) else emptySet()
        scanRecursive(
            treeUri = sourceTreeUri,
            parentDocId = rootDocId,
            parentDocUri = rootDocUri,
            destDocId = destDocId,
            relativePath = "",
            includeSubfolders = true,
            allowedExtensions = allowed,
            visited = mutableSetOf(),
            out = collected,
            depth = 0
        )
        collected.firstOrNull { it.name.equals(fileName, ignoreCase = true) }
    }.getOrNull()

    private fun formatTransferError(err: Throwable?, fallback: String): String {
        val msg = err?.localizedMessage ?: err?.message ?: return fallback
        return when {
            msg.contains("Missing file", ignoreCase = true) ||
                msg.contains("is child of", ignoreCase = true) ||
                err is java.io.FileNotFoundException ->
                "Source file could not be read yet — it may still be finalizing or was moved."
            else -> msg
        }
    }

    /**
     * Scans all supplied SAF folder trees for 0-byte regular files (e.g. failed/empty leftovers).
     */
    suspend fun countZeroByteFiles(treeUris: List<Uri>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val seen = mutableSetOf<String>()
            var count = 0
            for (treeUri in treeUris) {
                val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
                fun walk(docId: String, depth: Int) {
                    if (depth > 5 || !seen.add("${treeUri.authority}|$docId")) return
                    for (child in listDirectChildren(treeUri, docId)) {
                        if (child.mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (!child.name.startsWith(".")) walk(child.docId, depth + 1)
                        } else if (child.sizeBytes == 0L) {
                            count++
                        }
                    }
                }
                walk(rootId, 0)
            }
            count
        }
    }

    /**
     * Deletes every 0-byte regular file found across all supplied SAF folder trees.
     * Returns Pair(foundCount, deletedCount).
     */
    suspend fun deleteZeroByteFiles(treeUris: List<Uri>): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val seen = mutableSetOf<String>()
            var found = 0
            var deleted = 0
            for (treeUri in treeUris) {
                val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
                fun walk(docId: String, depth: Int) {
                    if (depth > 5 || !seen.add("${treeUri.authority}|$docId")) return
                    for (child in listDirectChildren(treeUri, docId)) {
                        if (child.mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (!child.name.startsWith(".")) walk(child.docId, depth + 1)
                        } else if (child.sizeBytes == 0L) {
                            found++
                            val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, child.docId)
                            if (runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)) {
                                deleted++
                            }
                        }
                    }
                }
                walk(rootId, 0)
            }
            found to deleted
        }
    }

    /**
     * Moves all files and subfolders from [sourceFolderUri] into [targetFolderUri] inside the
     * same destination library tree, removing [sourceFolderUri] once empty.
     * Returns Pair(movedCount, failedCount).
     */
    suspend fun mergeSeriesFolders(
        destTreeUri: Uri,
        sourceFolderUri: Uri,
        targetFolderUri: Uri
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val srcDocId = DocumentsContract.getDocumentId(sourceFolderUri)
            val dstDocId = DocumentsContract.getDocumentId(targetFolderUri)
            if (srcDocId == dstDocId) return@runCatching 0 to 0

            var moved = 0
            var failed = 0

            fun moveContents(fromDocId: String, toDocId: String, depth: Int) {
                if (depth > 4) return
                val fromUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, fromDocId)
                val toUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, toDocId)
                val children = listDirectChildren(destTreeUri, fromDocId)
                val targetNames = listDirectChildren(destTreeUri, toDocId)
                    .filter { it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR }
                    .map { it.name.lowercase() }
                    .toMutableSet()

                for (child in children) {
                    if (child.mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val subTargetId = findOrCreateSubdirectory(destTreeUri, toDocId, child.name)
                        if (subTargetId != null) {
                            moveContents(child.docId, subTargetId, depth + 1)
                            val remaining = listDirectChildren(destTreeUri, child.docId)
                            if (remaining.isEmpty()) {
                                val childDirUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, child.docId)
                                runCatching { DocumentsContract.deleteDocument(resolver, childDirUri) }
                            }
                        } else {
                            failed++
                        }
                    } else {
                        val childUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, child.docId)
                        val movedUri = runCatching {
                            DocumentsContract.moveDocument(resolver, childUri, fromUri, toUri)
                        }.getOrNull()
                        if (movedUri != null) {
                            moved++
                            if (child.name.lowercase() in targetNames) {
                                // Provider may auto-rename; keep track cleanly
                            } else {
                                targetNames += child.name.lowercase()
                            }
                        } else {
                            // Copy fallback
                            val newName = if (child.name.lowercase() in targetNames) {
                                makeUniqueName(child.name, targetNames)
                            } else child.name
                            val copyUri = runCatching {
                                DocumentsContract.createDocument(resolver, toUri, child.mimeType.ifBlank { inferMimeType(newName) }, newName)
                            }.getOrNull()
                            if (copyUri != null) {
                                val copiedOk = runCatching {
                                    var bytes = 0L
                                    resolver.openInputStream(childUri)?.use { inp ->
                                        resolver.openOutputStream(copyUri, "w")?.use { out ->
                                            bytes = inp.copyTo(out, 64 * 1024)
                                        }
                                    }
                                    bytes > 0L || child.sizeBytes == 0L
                                }.getOrDefault(false)
                                if (copiedOk) {
                                    targetNames += newName.lowercase()
                                    runCatching { DocumentsContract.deleteDocument(resolver, childUri) }
                                    moved++
                                } else {
                                    runCatching { DocumentsContract.deleteDocument(resolver, copyUri) }
                                    failed++
                                }
                            } else {
                                failed++
                            }
                        }
                    }
                }
            }

            moveContents(srcDocId, dstDocId, 0)
            if (listDirectChildren(destTreeUri, srcDocId).isEmpty()) {
                runCatching { DocumentsContract.deleteDocument(resolver, sourceFolderUri) }
            }
            moved to failed
        }
    }

    /**
     * Safely removes empty nested subdirectories inside [treeUri] (for example leftover folders
     * after sorting an extracted ZIP batch). Never deletes [treeUri] itself or [protectTreeUri].
     */
    suspend fun deleteEmptySubfolders(
        treeUri: Uri,
        protectTreeUri: Uri? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val protectDocId = protectTreeUri?.let {
                runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull()
            }
            var removedCount = 0
            fun cleanDir(docId: String, depth: Int): Boolean {
                if (depth > 5) return false
                val children = listDirectChildren(treeUri, docId)
                var remainingItems = 0
                for (child in children) {
                    if (child.mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (child.docId == protectDocId || child.name.startsWith(".")) {
                            remainingItems++
                        } else {
                            val nowEmpty = cleanDir(child.docId, depth + 1)
                            if (nowEmpty) {
                                val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, child.docId)
                                val deleted = runCatching { DocumentsContract.deleteDocument(resolver, childUri) }.getOrDefault(false)
                                if (deleted) {
                                    removedCount++
                                } else {
                                    remainingItems++
                                }
                            } else {
                                remainingItems++
                            }
                        }
                    } else {
                        remainingItems++
                    }
                }
                return remainingItems == 0
            }
            cleanDir(rootDocId, 0)
            removedCount
        }
    }

    suspend fun undoMove(
        destFileUriString: String,
        originalParentUriString: String,
        originalName: String,
        destTreeUriString: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (originalParentUriString.isBlank()) {
                error("Original folder path was unavailable for this file.")
            }
            val destFileUri = Uri.parse(destFileUriString)
            val originalParentUri = Uri.parse(originalParentUriString)

            val movedBack = if (destFileUri.authority == originalParentUri.authority && !destTreeUriString.isNullOrBlank()) {
                val destTreeUri = Uri.parse(destTreeUriString)
                val currentParentId = findParentDocId(destTreeUri, destFileUri)
                if (currentParentId != null) {
                    val currentParentUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, currentParentId)
                    runCatching {
                        DocumentsContract.moveDocument(resolver, destFileUri, currentParentUri, originalParentUri)
                    }.getOrNull()
                } else null
            } else null

            if (movedBack != null) {
                val nameNow = queryDisplayName(movedBack)
                if (nameNow != null && nameNow != originalName) {
                    runCatching { DocumentsContract.renameDocument(resolver, movedBack, originalName) }
                }
            } else {
                // Fallback copy back + delete destination
                val mime = inferMimeType(originalName)
                val restoredUri = DocumentsContract.createDocument(resolver, originalParentUri, mime, originalName)
                    ?: error("Could not restore file to original folder")
                resolver.openInputStream(destFileUri)?.use { input ->
                    resolver.openOutputStream(restoredUri, "w")?.use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    } ?: error("Cannot write restored file")
                } ?: error("Moved file no longer exists")
                DocumentsContract.deleteDocument(resolver, destFileUri)
            }
            Unit
        }
    }

    private fun findOrCreateSubdirectory(treeUri: Uri, parentDocId: String, folderName: String): String? {
        val children = listDirectChildren(treeUri, parentDocId)
        val match = children.firstOrNull {
            it.mimeType == DocumentsContract.Document.MIME_TYPE_DIR &&
                it.name.equals(folderName, ignoreCase = true)
        }
        if (match != null) return match.docId

        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val createdUri = DocumentsContract.createDocument(
            resolver,
            parentUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            folderName
        ) ?: return null
        return runCatching { DocumentsContract.getDocumentId(createdUri) }.getOrNull()
    }

    private fun findParentDocId(treeUri: Uri, fileDocUri: Uri): String? {
        val fileDocId = runCatching { DocumentsContract.getDocumentId(fileDocUri) }.getOrNull() ?: return null
        val treeRootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        return searchParentRecursive(treeUri, treeRootId, fileDocId, 0)
    }

    private fun searchParentRecursive(treeUri: Uri, currentId: String, targetId: String, depth: Int): String? {
        if (depth > 5) return null
        val children = listDirectChildren(treeUri, currentId)
        if (children.any { it.docId == targetId }) return currentId
        for (c in children) {
            if (c.mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                val found = searchParentRecursive(treeUri, c.docId, targetId, depth + 1)
                if (found != null) return found
            }
        }
        return null
    }

    suspend fun relocateLibraryFile(
        destTreeUri: Uri,
        episodeUri: Uri,
        currentSeriesName: String,
        currentSubfolderName: String,
        targetRelativeFolder: String,
        targetFileName: String
    ): FileTransferResult = withContext(Dispatchers.IO) {
        try {
            val rootDocId = DocumentsContract.getTreeDocumentId(destTreeUri)
            var currentParentId = findParentDocId(destTreeUri, episodeUri)
            if (currentParentId == null) {
                // Fast path using known folder structure
                val topMatch = listDirectChildren(destTreeUri, rootDocId).firstOrNull {
                    it.mimeType == DocumentsContract.Document.MIME_TYPE_DIR &&
                        it.name.equals(currentSeriesName, ignoreCase = true)
                }
                currentParentId = if (topMatch != null && currentSubfolderName.isNotBlank()) {
                    listDirectChildren(destTreeUri, topMatch.docId).firstOrNull {
                        it.mimeType == DocumentsContract.Document.MIME_TYPE_DIR &&
                            it.name.equals(currentSubfolderName, ignoreCase = true)
                    }?.docId ?: topMatch.docId
                } else {
                    topMatch?.docId
                }
            }
            if (currentParentId == null) {
                return@withContext FileTransferResult.Failure("Could not locate original folder for $targetFileName")
            }

            val segments = targetRelativeFolder.split('/').map { it.trim() }.filter { it.isNotEmpty() }
            var targetFolderDocId = rootDocId
            for (segment in segments) {
                targetFolderDocId = findOrCreateSubdirectory(destTreeUri, targetFolderDocId, segment)
                    ?: return@withContext FileTransferResult.Failure("Could not create folder: $segment")
            }

            val targetNameNow = queryDisplayName(episodeUri) ?: ""
            if (currentParentId == targetFolderDocId && targetNameNow == targetFileName) {
                return@withContext FileTransferResult.Skipped("Already up to date")
            }

            val existingTargetNames = listDirectChildren(destTreeUri, targetFolderDocId)
                .filter { it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR }
                .map { it.name.lowercase() }
                .toSet()

            var activeUri = episodeUri
            if (currentParentId != targetFolderDocId) {
                val fromUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, currentParentId)
                val toUri = DocumentsContract.buildDocumentUriUsingTree(destTreeUri, targetFolderDocId)
                val moved = runCatching {
                    DocumentsContract.moveDocument(resolver, activeUri, fromUri, toUri)
                }.getOrNull()
                if (moved != null) {
                    activeUri = moved
                } else {
                    val mime = inferMimeType(targetFileName)
                    val safeName = if (targetFileName.lowercase() in existingTargetNames) {
                        makeUniqueName(targetFileName, existingTargetNames)
                    } else targetFileName
                    val created = DocumentsContract.createDocument(resolver, toUri, mime, safeName)
                        ?: return@withContext FileTransferResult.Failure("Could not create relocated file")
                    val copiedBytes = resolver.openInputStream(activeUri)?.use { inp ->
                        resolver.openOutputStream(created, "w")?.use { out ->
                            inp.copyTo(out, 64 * 1024)
                        } ?: 0L
                    } ?: 0L
                    if (copiedBytes <= 0L) {
                        runCatching { DocumentsContract.deleteDocument(resolver, created) }
                        return@withContext FileTransferResult.Failure("Copied file was empty")
                    }
                    runCatching { DocumentsContract.deleteDocument(resolver, activeUri) }
                    return@withContext FileTransferResult.Success(created, safeName, "MOVED")
                }
            }

            val nameAfterMove = queryDisplayName(activeUri) ?: targetNameNow
            if (nameAfterMove != targetFileName) {
                val existingAfter = listDirectChildren(destTreeUri, targetFolderDocId)
                    .filter { it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR }
                    .map { it.name.lowercase() }
                    .toSet()
                val renameTo = if (targetFileName.lowercase() in existingAfter &&
                    !nameAfterMove.equals(targetFileName, ignoreCase = true)
                ) {
                    makeUniqueName(targetFileName, existingAfter)
                } else targetFileName
                val renamed = runCatching {
                    DocumentsContract.renameDocument(resolver, activeUri, renameTo)
                }.getOrNull()
                if (renamed != null) {
                    return@withContext FileTransferResult.Success(renamed, renameTo, "MOVED")
                }
            }
            FileTransferResult.Success(activeUri, nameAfterMove.ifBlank { targetFileName }, "MOVED")
        } catch (e: Exception) {
            FileTransferResult.Failure(formatTransferError(e, "Relocate failed"))
        }
    }

    private data class ChildDoc(
        val docId: String,
        val name: String,
        val mimeType: String,
        val sizeBytes: Long
    )

    private fun listDirectChildren(treeUri: Uri, parentDocId: String): List<ChildDoc> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val list = mutableListOf<ChildDoc>()
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            while (cursor.moveToNext()) {
                val id = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx) ?: continue
                val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                list += ChildDoc(id, name, mime, size)
            }
        }
        return list
    }

    private fun queryDisplayName(uri: Uri): String? =
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
            }
        }.getOrNull()

    private fun queryFileSize(uri: Uri): Long =
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
            } ?: 0L
        }.getOrDefault(0L)

    private fun doesUriExist(uri: Uri): Boolean =
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                c.moveToFirst()
            } ?: false
        }.getOrDefault(false)

    private fun isUriReadableNonEmpty(uri: Uri): Boolean =
        runCatching {
            resolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(1)
                input.read(buf) > 0
            } ?: false
        }.getOrDefault(false)

    private fun findMatchingChild(
        treeUri: Uri,
        folderDocId: String,
        originalName: String?,
        resolvedName: String
    ): ChildDoc? {
        val children = listDirectChildren(treeUri, folderDocId)
            .filter { it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR }
        return children.firstOrNull { it.name.equals(resolvedName, ignoreCase = true) }
            ?: originalName?.let { orig -> children.firstOrNull { it.name.equals(orig, ignoreCase = true) } }
    }

    private fun extensionForMime(mime: String?): String? = when (mime?.lowercase()) {
        "video/x-matroska" -> "mkv"
        "video/mp4" -> "mp4"
        "video/x-msvideo" -> "avi"
        "video/webm" -> "webm"
        "video/quicktime" -> "mov"
        "video/mp2t" -> "ts"
        "application/x-subrip" -> "srt"
        "text/x-ssa" -> "ass"
        "text/vtt" -> "vtt"
        else -> null
    }

    private fun makeUniqueName(name: String, existingLower: Set<String>): String {
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (counter < 200) {
            val candidate = "$stem ($counter)$ext"
            if (candidate.lowercase() !in existingLower) return candidate
            counter++
        }
        return "${stem}_${System.currentTimeMillis()}$ext"
    }

    private fun inferMimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "mkv" -> "video/x-matroska"
        "mp4", "m4v" -> "video/mp4"
        "avi" -> "video/x-msvideo"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "ts" -> "video/mp2t"
        "srt" -> "application/x-subrip"
        "ass", "ssa" -> "text/x-ssa"
        "vtt" -> "text/vtt"
        else -> "application/octet-stream"
    }
}
