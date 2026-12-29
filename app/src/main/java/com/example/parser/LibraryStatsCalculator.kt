package com.example.parser

import com.example.data.LibraryEpisode
import com.example.data.LibrarySeriesFolder

data class QualityBucket(
    val label: String,
    val count: Int,
    val totalBytes: Long
)

data class LowQualityEpisode(
    val seriesName: String,
    val episode: LibraryEpisode,
    val detectedQuality: String
)

data class LibraryStatsReport(
    val totalSeries: Int,
    val totalFiles: Int,
    val totalBytes: Long,
    val watchedCount: Int,
    val qualityBuckets: List<QualityBucket>,
    val largestSeries: List<LibrarySeriesFolder>,
    val lowQualityEpisodes: List<LowQualityEpisode>
)

object LibraryStatsCalculator {

    private val res2160 = Regex("""\b(2160p|4k|uhd)\b""", RegexOption.IGNORE_CASE)
    private val res1080 = Regex("""\b(1080p|fhd|1920x1080)\b""", RegexOption.IGNORE_CASE)
    private val res720 = Regex("""\b(720p|hd|1280x720)\b""", RegexOption.IGNORE_CASE)
    private val res480 = Regex("""\b(480p|360p|sd|854x480)\b""", RegexOption.IGNORE_CASE)

    fun detectQualityBucket(fileName: String): String = when {
        res2160.containsMatchIn(fileName) -> "4K"
        res1080.containsMatchIn(fileName) -> "1080p"
        res720.containsMatchIn(fileName) -> "720p"
        res480.containsMatchIn(fileName) -> "480p"
        else -> "Other"
    }

    fun buildWatchedKey(seriesName: String, fileName: String): String =
        "${seriesName.trim().lowercase()}|${fileName.trim().lowercase()}"

    fun compute(
        folders: List<LibrarySeriesFolder>,
        watchedKeys: Set<String>
    ): LibraryStatsReport {
        val bucketOrder = listOf("4K", "1080p", "720p", "480p", "Other")
        val counts = mutableMapOf<String, Int>()
        val sizes = mutableMapOf<String, Long>()
        val lowQuality = mutableListOf<LowQualityEpisode>()
        var totalFiles = 0
        var totalBytes = 0L
        var watchedCount = 0

        for (folder in folders) {
            for (ep in folder.episodes) {
                totalFiles++
                totalBytes += ep.sizeBytes
                if (buildWatchedKey(folder.name, ep.name) in watchedKeys) watchedCount++
                val ext = ep.name.substringAfterLast('.', "").lowercase()
                if (ext in AnimeFilenameParser.VIDEO_EXTENSIONS) {
                    val q = detectQualityBucket(ep.name)
                    counts[q] = (counts[q] ?: 0) + 1
                    sizes[q] = (sizes[q] ?: 0L) + ep.sizeBytes
                    if (q == "480p") {
                        lowQuality += LowQualityEpisode(folder.name, ep, q)
                    }
                }
            }
        }

        val buckets = bucketOrder.mapNotNull { label ->
            val c = counts[label] ?: 0
            if (c == 0) null else QualityBucket(label, c, sizes[label] ?: 0L)
        }

        return LibraryStatsReport(
            totalSeries = folders.size,
            totalFiles = totalFiles,
            totalBytes = totalBytes,
            watchedCount = watchedCount,
            qualityBuckets = buckets,
            largestSeries = folders.sortedByDescending { it.totalSizeBytes }.take(5),
            lowQualityEpisodes = lowQuality
        )
    }
}
