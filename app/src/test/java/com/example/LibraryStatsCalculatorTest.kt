package com.example

import android.net.Uri
import com.example.data.LibraryEpisode
import com.example.data.LibrarySeriesFolder
import com.example.parser.LibraryStatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibraryStatsCalculatorTest {

    @Test
    fun detectsQualityBucketsCorrectly() {
        assertEquals("4K", LibraryStatsCalculator.detectQualityBucket("Frieren - S01E01 [2160p].mkv"))
        assertEquals("1080p", LibraryStatsCalculator.detectQualityBucket("Frieren - S01E01 [1080p].mkv"))
        assertEquals("720p", LibraryStatsCalculator.detectQualityBucket("Frieren - S01E01 [720p].mp4"))
        assertEquals("480p", LibraryStatsCalculator.detectQualityBucket("Frieren - S01E01 [480p].mp4"))
        assertEquals("Other", LibraryStatsCalculator.detectQualityBucket("Frieren - S01E01.mkv"))
    }

    @Test
    fun computesTotalsWatchedBucketsLargestAndLowQuality() {
        val uri = Uri.EMPTY
        val frieren = LibrarySeriesFolder(
            name = "Frieren",
            folderUri = uri,
            episodeCount = 3,
            totalSizeBytes = 700L,
            seasonLabels = listOf("Season 01"),
            episodes = listOf(
                LibraryEpisode(uri, "Frieren - S01E01 [1080p].mkv", "video/x-matroska", 400L, "Season 01"),
                LibraryEpisode(uri, "Frieren - S01E02 [480p].mp4", "video/mp4", 100L, "Season 01"),
                LibraryEpisode(uri, "Frieren - S01E01 [1080p].ass", "text/x-ssa", 200L, "Season 01")
            )
        )
        val bleach = LibrarySeriesFolder(
            name = "Bleach",
            folderUri = uri,
            episodeCount = 1,
            totalSizeBytes = 1200L,
            seasonLabels = listOf("Season 01"),
            episodes = listOf(
                LibraryEpisode(uri, "Bleach - S01E01 [2160p].mkv", "video/x-matroska", 1200L, "Season 01")
            )
        )

        val watched = setOf(
            LibraryStatsCalculator.buildWatchedKey("Frieren", "Frieren - S01E01 [1080p].mkv")
        )
        val report = LibraryStatsCalculator.compute(listOf(frieren, bleach), watched)

        assertEquals(2, report.totalSeries)
        assertEquals(4, report.totalFiles)
        assertEquals(1900L, report.totalBytes)
        assertEquals(1, report.watchedCount)
        assertEquals("Bleach", report.largestSeries.first().name)
        assertEquals(1, report.lowQualityEpisodes.size)
        assertEquals("Frieren", report.lowQualityEpisodes.first().seriesName)
        assertEquals("480p", report.lowQualityEpisodes.first().detectedQuality)

        val bucketLabels = report.qualityBuckets.map { it.label }
        assertEquals(listOf("4K", "1080p", "480p"), bucketLabels)
    }
}
