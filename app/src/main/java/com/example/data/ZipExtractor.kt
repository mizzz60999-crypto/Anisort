package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.util.zip.ZipInputStream

data class ZipExtractResult(
    val extractedEntries: List<RawFileEntry>,
    val skippedCount: Int,
    val folderName: String
)

/**
 * Safely extracts video and subtitle files from a picked .zip archive into a dedicated subfolder
 * inside the user's connected SAF folder, preventing Zip-Slip path traversal and 0-byte leftovers.
 */
class ZipExtractor(private val context: Context) {

    private val resolver = context.contentResolver

    suspend fun extractToFolder(
        zipUri: Uri,
        zipDisplayName: String,
        targetTreeUri: Uri,
        allowedExtensions: Set<String>,
        onProgress: (extractedCount: Int, currentFile: String) -> Unit = { _, _ -> }
    ): Result<ZipExtractResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseName = zipDisplayName
                .substringBeforeLast('.')
                .replace(Regex("""[\\/:*?"<>|]"""), " ")
                .trim()
                .ifBlank { "Anime_ZIP" }
                .take(48)

            val rootDocId = DocumentsContract.getTreeDocumentId(targetTreeUri)
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(targetTreeUri, rootDocId)
            val folderDocUri = findOrCreateFolder(targetTreeUri, rootDocId, rootUri, baseName)
                ?: error("Could not create extraction folder inside your storage folder")
            val folderDocId = DocumentsContract.getDocumentId(folderDocUri)

            val extracted = mutableListOf<RawFileEntry>()
            val existingNames = listChildNames(targetTreeUri, folderDocId).toMutableSet()
            var skipped = 0
            var totalExtractedBytes = 0L

            val inputStream = resolver.openInputStream(zipUri)
                ?: error("Could not open the selected ZIP file")

            ZipInputStream(BufferedInputStream(inputStream, 64 * 1024)).use { zis ->
                var entryCount = 0
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > MAX_ENTRY_COUNT) break

                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }

                    val safeFileName = sanitizeEntryFileName(entry.name)
                    if (safeFileName == null) {
                        skipped++
                        zis.closeEntry()
                        continue
                    }

                    val ext = safeFileName.substringAfterLast('.', "").lowercase()
                    if (ext !in allowedExtensions) {
                        skipped++
                        zis.closeEntry()
                        continue
                    }

                    val finalName = makeUniqueName(safeFileName, existingNames)
                    val mime = inferMimeType(ext)
                    val createdUri = runCatching {
                        DocumentsContract.createDocument(resolver, folderDocUri, mime, finalName)
                    }.getOrNull()

                    if (createdUri == null) {
                        skipped++
                        zis.closeEntry()
                        continue
                    }

                    var writtenBytes = 0L
                    val ok = runCatching {
                        resolver.openOutputStream(createdUri, "w")?.use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val read = zis.read(buf)
                                if (read <= 0) break
                                writtenBytes += read
                                totalExtractedBytes += read
                                if (writtenBytes > MAX_SINGLE_FILE_BYTES || totalExtractedBytes > MAX_TOTAL_BYTES) {
                                    error("ZIP entry exceeded safety size limit")
                                }
                                out.write(buf, 0, read)
                            }
                            out.flush()
                        } ?: error("Output stream unavailable")
                        writtenBytes > 0L
                    }.getOrDefault(false)

                    if (ok) {
                        existingNames += finalName.lowercase()
                        extracted += RawFileEntry(
                            uri = createdUri,
                            parentUri = folderDocUri,
                            name = finalName,
                            mimeType = mime,
                            sizeBytes = writtenBytes,
                            lastModified = System.currentTimeMillis(),
                            relativeSubdir = baseName
                        )
                        onProgress(extracted.size, finalName)
                    } else {
                        runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
                        skipped++
                    }

                    zis.closeEntry()
                }
            }

            ZipExtractResult(
                extractedEntries = extracted,
                skippedCount = skipped,
                folderName = baseName
            )
        }
    }

    private fun sanitizeEntryFileName(rawName: String): String? {
        if (rawName.contains("__MACOSX/") || rawName.contains("..")) return null
        val leaf = rawName.replace('\\', '/').substringAfterLast('/').trim()
        if (leaf.isEmpty() || leaf.startsWith(".") || !leaf.contains('.')) return null
        return leaf.replace(Regex("""[\\/:*?"<>|]"""), "_")
    }

    private fun findOrCreateFolder(
        treeUri: Uri,
        parentDocId: String,
        parentUri: Uri,
        folderName: String
    ): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { c ->
                val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (c.moveToNext()) {
                    val mime = c.getString(mimeIdx) ?: continue
                    val name = c.getString(nameIdx) ?: continue
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR && name.equals(folderName, ignoreCase = true)) {
                        val docId = c.getString(idIdx) ?: continue
                        return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    }
                }
            }
        }
        return runCatching {
            DocumentsContract.createDocument(
                resolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                folderName
            )
        }.getOrNull()
    }

    private fun listChildNames(treeUri: Uri, folderDocId: String): Set<String> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderDocId)
        val names = mutableSetOf<String>()
        runCatching {
            resolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    c.getString(0)?.lowercase()?.let { names += it }
                }
            }
        }
        return names
    }

    private fun makeUniqueName(name: String, existingLower: Set<String>): String {
        if (name.lowercase() !in existingLower) return name
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (i < 200) {
            val candidate = "$stem ($i)$ext"
            if (candidate.lowercase() !in existingLower) return candidate
            i++
        }
        return "${stem}_${System.currentTimeMillis()}$ext"
    }

    private fun inferMimeType(ext: String): String = when (ext) {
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

    companion object {
        private const val MAX_ENTRY_COUNT = 500
        private const val MAX_SINGLE_FILE_BYTES = 4L * 1024 * 1024 * 1024 // 4 GB per episode
        private const val MAX_TOTAL_BYTES = 20L * 1024 * 1024 * 1024 // 20 GB per archive
    }
}
