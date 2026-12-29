package com.example

import android.net.Uri
import com.example.data.LibraryEpisode
import com.example.data.LibrarySeriesFolder
import com.example.data.SeriesRuleEntity
import com.example.parser.AnimeAliasDictionary
import com.example.parser.BatchRenamePlanner
import com.example.parser.FolderStructure
import com.example.parser.NamingTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatchRenamePlannerTest {

    @Test
    fun buildsPlanForMismatchedFilesAndSkipsUpToDate() {
        val uri = Uri.EMPTY
        val folder = LibrarySeriesFolder(
            name = "Frieren",
            folderUri = uri,
            episodeCount = 2,
            totalSizeBytes = 500L,
            seasonLabels = listOf("Season 01"),
            episodes = listOf(
                LibraryEpisode(uri, "Frieren - S01E01 [1080p].mkv", "video/x-matroska", 250L, "Season 01"),
                LibraryEpisode(uri, "[SubsPlease] Frieren - 02 (1080p).mkv", "video/x-matroska", 250L, "")
            )
        )

        val plan = BatchRenamePlanner.buildPlan(
            folders = listOf(folder),
            structure = FolderStructure.SERIES_SEASON,
            template = NamingTemplate.SERIES_SXXEXX_QUALITY,
            translateFolderNames = true,
            userAliases = emptyMap(),
            seriesRules = emptyMap()
        )

        assertEquals(1, plan.size)
        assertEquals("Frieren/[SubsPlease] Frieren - 02 (1080p).mkv", plan.first().currentRelativePath)
        assertEquals("Frieren/Season 01/Frieren - S01E02 [1080p].mkv", plan.first().targetRelativePath)
    }

    @Test
    fun honorsForcedSeasonAndKeepOriginalTitleRules() {
        val uri = Uri.EMPTY
        val folder = LibrarySeriesFolder(
            name = "Attack on Titan",
            folderUri = uri,
            episodeCount = 1,
            totalSizeBytes = 300L,
            seasonLabels = listOf("Season 01"),
            episodes = listOf(
                LibraryEpisode(uri, "[SubsPlease] Shingeki no Kyojin - 03 (720p).mkv", "video/x-matroska", 300L, "Season 01")
            )
        )
        val ruleKey = AnimeAliasDictionary.normalizeKey("Attack on Titan")
        val rule = SeriesRuleEntity(
            seriesKey = ruleKey,
            seriesName = "Attack on Titan",
            keepOriginalTitle = true,
            forcedSeason = 4
        )

        val plan = BatchRenamePlanner.buildPlan(
            folders = listOf(folder),
            structure = FolderStructure.SERIES_SEASON,
            template = NamingTemplate.SERIES_SXXEXX_QUALITY,
            translateFolderNames = true,
            userAliases = emptyMap(),
            seriesRules = mapOf(ruleKey to rule)
        )

        assertEquals(1, plan.size)
        assertTrue(plan.first().targetRelativePath.contains("Season 04"))
        assertTrue(plan.first().targetFileName.contains("S04E03"))
        assertTrue(plan.first().targetRelativeFolder.contains("Shingeki no Kyojin"))
    }
}
