package com.example

import com.example.data.LibraryEpisode
import com.example.data.LibrarySeriesFolder
import com.example.parser.AnimeFilenameParser
import com.example.parser.EpisodeAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EpisodeAnalyzerTest {

    @Test
    fun formatsEpisodeRangesCompactly() {
        assertEquals("E02, E05–E07, E10", EpisodeAnalyzer.formatEpisodeRanges(listOf(2, 5, 6, 7, 10)))
        assertEquals("E01–E03", EpisodeAnalyzer.formatEpisodeRanges(listOf(3, 1, 2)))
        assertEquals("", EpisodeAnalyzer.formatEpisodeRanges(emptyList()))
    }

    @Test
    fun resolutionRankingOrdersProperly() {
        assertTrue(EpisodeAnalyzer.resolutionRank("2160p") > EpisodeAnalyzer.resolutionRank("1080p"))
        assertTrue(EpisodeAnalyzer.resolutionRank("1080p") > EpisodeAnalyzer.resolutionRank("720p"))
        assertTrue(EpisodeAnalyzer.resolutionRank("720p") > EpisodeAnalyzer.resolutionRank("480p"))
        assertEquals(-1, EpisodeAnalyzer.resolutionRank(null))
    }

    @Test
    fun matchesCompanionSubtitleByStemAndLanguageTag() {
        val videoName = "[SubsPlease] Frieren - 05 (1080p).mkv"
        val subName = "[SubsPlease] Frieren - 05 (1080p).en.ass"
        val otherSub = "[SubsPlease] Frieren - 06 (1080p).en.ass"

        val vParsed = AnimeFilenameParser.parse(videoName)
        val sParsed = AnimeFilenameParser.parse(subName)
        val oParsed = AnimeFilenameParser.parse(otherSub)

        assertTrue(EpisodeAnalyzer.isMatchingSubtitle(videoName, subName, vParsed, sParsed))
        assertFalse(EpisodeAnalyzer.isMatchingSubtitle(videoName, otherSub, vParsed, oParsed))

        val pairedOut = EpisodeAnalyzer.buildPairedSubtitleFilename(
            videoOutputName = "Frieren - S01E05 [1080p].mkv",
            subtitleParsed = sParsed,
            originalSubtitleName = subName
        )
        assertTrue(pairedOut.startsWith("Frieren - S01E05 [1080p]"))
        assertTrue(pairedOut.endsWith(".ass"))
    }

    @Test
    fun detectsMissingEpisodeGapsAcrossSeason() {
        val fakeUri = android.net.Uri.EMPTY
        val folder = LibrarySeriesFolder(
            name = "Frieren",
            folderUri = fakeUri,
            episodeCount = 4,
            totalSizeBytes = 1000L,
            seasonLabels = listOf("Season 01"),
            episodes = listOf(
                LibraryEpisode(fakeUri, "Frieren - S01E01 [1080p].mkv", "video/x-matroska", 250L, "Season 01"),
                LibraryEpisode(fakeUri, "Frieren - S01E02 [1080p].mkv", "video/x-matroska", 250L, "Season 01"),
                LibraryEpisode(fakeUri, "Frieren - S01E04 [1080p].mkv", "video/x-matroska", 250L, "Season 01"),
                LibraryEpisode(fakeUri, "Frieren - S01E06 [1080p].mkv", "video/x-matroska", 250L, "Season 01")
            )
        )
        val reports = EpisodeAnalyzer.detectMissingEpisodes(folder)
        assertEquals(1, reports.size)
        assertEquals(listOf(3, 5), reports.first().missingEpisodes)
        assertEquals("E03, E05", reports.first().missingRangesText)
    }

    @Test
    fun upgradeDetectionTightensSizeDeltaAndFlagsEmptyExistingFiles() {
        val fakeUri = android.net.Uri.EMPTY
        val folder = LibrarySeriesFolder(
            name = "Frieren",
            folderUri = fakeUri,
            episodeCount = 2,
            totalSizeBytes = 200_000_000L,
            seasonLabels = listOf("Season 01"),
            episodes = listOf(
                LibraryEpisode(fakeUri, "Frieren - S01E01 [1080p].mkv", "video/x-matroska", 200_000_000L, "Season 01"),
                LibraryEpisode(fakeUri, "Frieren - S01E02 [1080p].mkv", "video/x-matroska", 0L, "Season 01")
            )
        )
        fun itemFor(name: String, bytes: Long) = com.example.data.ScannedInboxItem(
            id = name,
            rawFile = com.example.data.RawFileEntry(fakeUri, fakeUri, name, "video/x-matroska", bytes, 0L, ""),
            parsed = AnimeFilenameParser.parse(name, existingFolders = listOf("Frieren")),
            isSelected = true
        )

        val slightDiff = EpisodeAnalyzer.detectDuplicate(itemFor("[SubsPlease] Frieren - 01 (1080p).mkv", 232_000_000L), listOf(folder))
        assertEquals(com.example.parser.DuplicateQualityComparison.SAME, slightDiff?.comparison)

        val bigUpgrade = EpisodeAnalyzer.detectDuplicate(itemFor("[SubsPlease] Frieren - 01 (1080p).mkv", 300_000_000L), listOf(folder))
        assertEquals(com.example.parser.DuplicateQualityComparison.UPGRADE, bigUpgrade?.comparison)

        val replacesEmpty = EpisodeAnalyzer.detectDuplicate(itemFor("[SubsPlease] Frieren - 02 (1080p).mkv", 150_000_000L), listOf(folder))
        assertEquals(com.example.parser.DuplicateQualityComparison.UPGRADE, replacesEmpty?.comparison)
    }

    @Test
    fun detectsDuplicateSeriesFoldersOnlyForDifferentNames() {
        val u1 = android.net.Uri.parse("content://doc/tree/1")
        val u2 = android.net.Uri.parse("content://doc/tree/2")
        val u3 = android.net.Uri.parse("content://doc/tree/3")
        val folders = listOf(
            LibrarySeriesFolder("Attack on Titan", u1, 12, 100L, emptyList(), emptyList()),
            LibrarySeriesFolder("Shingeki no Kyojin", u2, 3, 50L, emptyList(), emptyList()),
            LibrarySeriesFolder("Cowboy Bebop", u3, 5, 80L, emptyList(), emptyList())
        )
        val suggestions = EpisodeAnalyzer.detectDuplicateSeriesFolders(
            folders = folders,
            malAliasToCanonical = mapOf("shingekinokyojin" to "Attack on Titan", "attackontitan" to "Attack on Titan")
        )
        assertEquals(1, suggestions.size)
        assertEquals("Shingeki no Kyojin", suggestions.first().sourceFolder.name)
        assertEquals("Attack on Titan", suggestions.first().targetFolder.name)
    }

    @Test
    fun onlineFolderTitleRenamesFolderOnlyWhenLocalTitlePreserved() {
        val parsed = AnimeFilenameParser.parse("[SubsPlease] Sousou no Frieren - 05 (1080p).mkv")
            .copy(seriesTitle = "Sousou no Frieren", onlineFolderTitle = "Frieren Beyond Journey's End")
        val folder = parsed.formatRelativeFolder(com.example.parser.FolderStructure.SERIES_SEASON)
        val file = parsed.formatOutputFilename(com.example.parser.NamingTemplate.SERIES_SXXEXX_QUALITY)
        assertTrue(folder.startsWith("Frieren Beyond Journey's End"))
        assertTrue(file.startsWith("Sousou no Frieren"))
    }

    @Test
    fun detectsDuplicateFoldersMatchingBySharedCoverPoster() {
        val u1 = android.net.Uri.parse("content://doc/tree/chii")
        val u2 = android.net.Uri.parse("content://doc/tree/laidoff")
        val u3 = android.net.Uri.parse("content://doc/tree/ramparts")
        val sharedCover = "https://cdn.myanimelist.net/images/anime/99999.jpg"
        val folders = listOf(
            LibrarySeriesFolder("Chii Fuyo Eng", u1, 1, 97_500_000L, listOf("Season 01"), emptyList()),
            LibrarySeriesFolder("The Laid-Off Cheat-Granting Mage Enjoys a Second Lease on Life", u2, 9, 894_600_000L, emptyList(), emptyList()),
            LibrarySeriesFolder("The Ramparts of Ice", u3, 10, 820_900_000L, emptyList(), emptyList())
        )
        val suggestions = EpisodeAnalyzer.detectDuplicateSeriesFolders(
            folders = folders,
            malAliasToCanonical = mapOf("chiifuyo" to "The Laid-Off Cheat-Granting Mage Enjoys a Second Lease on Life"),
            malPosterMap = mapOf(
                "chiifuyoeng" to sharedCover,
                "thelaidoffcheatgrantingmageenjoysasecondleaseonlife" to sharedCover,
                "therampartsofice" to "https://cdn.myanimelist.net/images/anime/11111.jpg"
            )
        )
        assertEquals(1, suggestions.size)
        assertEquals("Chii Fuyo Eng", suggestions.first().sourceFolder.name)
        assertEquals("The Laid-Off Cheat-Granting Mage Enjoys a Second Lease on Life", suggestions.first().targetFolder.name)
    }
}
