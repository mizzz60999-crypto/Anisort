package com.example

import com.example.parser.AnimeFilenameParser
import com.example.parser.FileCategory
import com.example.parser.FolderStructure
import com.example.parser.MediaKind
import com.example.parser.NamingTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeFilenameParserTest {

    @Test
    fun parsesSubsPleaseStandardRelease() {
        val result = AnimeFilenameParser.parse("[SubsPlease] Sousou no Frieren - 12 (1080p) [A1B2C3D4].mkv")
        assertEquals("SubsPlease", result.releaseGroup)
        assertEquals("Frieren - Beyond Journey's End", result.seriesTitle)
        assertEquals(12, result.episode)
        assertEquals("1080p", result.resolution)
        assertEquals("A1B2C3D4", result.crcHash)
        assertTrue(result.confidenceScore >= 85)
    }

    @Test
    fun parsesJudasSxxExxMultiTagRelease() {
        val result = AnimeFilenameParser.parse("[Judas] Shingeki no Kyojin - S04E28 [1080p][HEVC x265 10bit][Dual-Audio].mkv")
        assertEquals("Judas", result.releaseGroup)
        assertEquals("Attack on Titan", result.seriesTitle)
        assertEquals(4, result.season)
        assertEquals(28, result.episode)
        assertEquals("1080p", result.resolution)
        assertEquals("HEVC", result.codec)
        assertEquals("10-bit", result.bitDepth)
        assertEquals("Dual-Audio", result.audio)
    }

    @Test
    fun parsesArcSuffixAndInfersSeason() {
        val result = AnimeFilenameParser.parse(
            "[Erai-raws] Kimetsu no Yaiba - Entertainment District Arc - 08 [1080p][Multiple Subtitle].mkv"
        )
        assertEquals("Demon Slayer", result.seriesTitle)
        assertEquals(2, result.season)
        assertEquals(8, result.episode)
    }

    @Test
    fun parsesUnderscoreLongRunningEpisode() {
        val result = AnimeFilenameParser.parse("One_Piece_1089_WEB-DL_720p_AAC.mp4")
        assertEquals("One Piece", result.seriesTitle)
        assertEquals(1089, result.episode)
        assertEquals("WEB-DL", result.source)
        assertEquals("720p", result.resolution)
        assertEquals("AAC", result.audio)
    }

    @Test
    fun parsesOrdinalSeasonAndEpisodeVersion() {
        val result = AnimeFilenameParser.parse("Jujutsu Kaisen 2nd Season - 17v2 [BD 1080p FLAC].mkv")
        assertEquals("Jujutsu Kaisen", result.seriesTitle)
        assertEquals(2, result.season)
        assertEquals(17, result.episode)
        assertEquals(2, result.episodeVersion)
        assertEquals("FLAC", result.audio)
    }

    @Test
    fun parsesDotSeparatedMovieWithYear() {
        val result = AnimeFilenameParser.parse("Kimi.no.Na.wa.2016.1080p.BluRay.x265.10bit.FLAC.mkv")
        assertEquals("Your Name", result.seriesTitle)
        assertEquals(MediaKind.MOVIE, result.mediaKind)
        assertEquals(2016, result.year)
        assertEquals("BluRay", result.source)
    }

    @Test
    fun protectsNumericTitle86() {
        val result = AnimeFilenameParser.parse("[HorribleSubs] 86 - 11 [720p].mkv")
        assertEquals("86 - Eighty-Six", result.seriesTitle)
        assertEquals(11, result.episode)
        assertEquals("720p", result.resolution)
    }

    @Test
    fun parsesRomanNumeralSeasonAndNumericTitleMobPsycho() {
        val result = AnimeFilenameParser.parse("Mob Psycho 100 III - 06 [1080p HEVC].mkv")
        assertEquals("Mob Psycho 100", result.seriesTitle)
        assertEquals(3, result.season)
        assertEquals(6, result.episode)
    }

    @Test
    fun parsesOvaAndDecimalSubtitle() {
        val ova = AnimeFilenameParser.parse("Chainsaw Man OVA 01 [1080p] [DEADBEEF].mkv")
        assertEquals("Chainsaw Man", ova.seriesTitle)
        assertEquals(MediaKind.OVA, ova.mediaKind)
        assertEquals(1, ova.episode)

        val sub = AnimeFilenameParser.parse("[SubsPlease] Steins;Gate - 01.5 (1080p).en.ass")
        assertEquals(FileCategory.SUBTITLE, sub.category)
        assertEquals("en", sub.subtitleLanguage)
        assertEquals(1, sub.episode)
        assertEquals("5", sub.episodeDecimal)
    }

    @Test
    fun prefersUserAliasAndFuzzyExistingLibraryFolder() {
        val custom = AnimeFilenameParser.parse(
            filename = "[ASW] WeirdShow - 04 [1080p].mkv",
            userAliases = mapOf("WeirdShow" to "My Canonical Anime")
        )
        assertEquals("My Canonical Anime", custom.seriesTitle)

        val fuzzy = AnimeFilenameParser.parse(
            filename = "[EMBER] Spy x Family S02 - 03 [1080p].mkv",
            existingFolders = listOf("Spy x Family")
        )
        assertEquals("Spy x Family", fuzzy.seriesTitle)
        assertEquals(2, fuzzy.season)
        assertEquals(3, fuzzy.episode)
    }

    @Test
    fun formatsCleanDestinationPath() {
        val parsed = AnimeFilenameParser.parse("[SubsPlease] Sousou no Frieren - 05 (1080p).mkv")
        val path = parsed.formatDestinationPath(
            structure = FolderStructure.SERIES_SEASON,
            template = NamingTemplate.SERIES_SXXEXX_QUALITY
        )
        assertEquals(
            "Frieren - Beyond Journey's End/Season 01/Frieren - Beyond Journey's End - S01E05 [1080p].mkv",
            path
        )
    }

    @Test
    fun ignoresPartialDownloadsAndSamples() {
        val partial = AnimeFilenameParser.parse("Frieren - 12.mkv.crdownload")
        assertEquals(FileCategory.IGNORED, partial.category)
        assertNotNull(partial.ignoreReason)

        val sample = AnimeFilenameParser.parse("anime.sample.1080p.mkv")
        assertEquals(FileCategory.IGNORED, sample.category)
    }

    @Test
    fun stripsUnbracketedAnimePahePrefixAndResolvesBlueBox() {
        val result = AnimeFilenameParser.parse("AnimePahe_Ao_no_Hako_-_37_360p_Netflix.mp4")
        assertEquals("AnimePahe", result.releaseGroup)
        assertEquals("Blue Box", result.seriesTitle)
        assertEquals(37, result.episode)
        assertEquals("360p", result.resolution)
        assertEquals("NF", result.source)
        assertEquals(
            "Blue Box/Season 01/Blue Box - S01E37 [360p].mp4",
            result.formatDestinationPath(FolderStructure.SERIES_SEASON, NamingTemplate.SERIES_SXXEXX_QUALITY)
        )
    }

    @Test
    fun stripsUnbracketedSiteAndDomainPrefixesAndSubtitlesArcs() {
        val gogo = AnimeFilenameParser.parse(
            "GogoAnime_Solo_Leveling_Season_2_-_Arise_from_the_Shadow_-_01_1080p_Crunchyroll.mp4"
        )
        assertEquals("GogoAnime", gogo.releaseGroup)
        assertEquals("Solo Leveling", gogo.seriesTitle)
        assertEquals(2, gogo.season)
        assertEquals(1, gogo.episode)
        assertEquals("CR", gogo.source)

        val domain = AnimeFilenameParser.parse("animepahe.ru_Jujutsu_Kaisen_-_14_720p_BD.mp4")
        assertEquals("animepahe", domain.releaseGroup)
        assertEquals("Jujutsu Kaisen", domain.seriesTitle)
        assertEquals(14, domain.episode)
        assertEquals("BluRay", domain.source)

        val genericDomain = AnimeFilenameParser.parse("www.example.to - Sousou_no_Frieren - 09 [1080p].mkv")
        assertEquals("example.to", genericDomain.releaseGroup)
        assertEquals("Frieren - Beyond Journey's End", genericDomain.seriesTitle)
        assertEquals(9, genericDomain.episode)

        val trailingSite = AnimeFilenameParser.parse("Dandadan_-_04_1080p_AnimePahe.mp4")
        assertEquals("AnimePahe", trailingSite.releaseGroup)
        assertEquals("DAN DA DAN", trailingSite.seriesTitle)
        assertEquals(4, trailingSite.episode)
    }

    @Test
    fun translatesIsekaiAndRomajiFolderTermsToEnglish() {
        val isekai = AnimeFilenameParser.parse("[SubsPlease] Isekai Tensei Slow Life - 03 [1080p].mkv")
        assertEquals("Another World Reincarnation Slow Life", isekai.seriesTitle)
        assertEquals("Isekai Tensei Slow Life", isekai.translatedFrom)
        assertEquals(1, isekai.season)
        assertTrue(isekai.seasonDefaulted)
        assertEquals("S01", isekai.seasonDisplay)

        val disabled = AnimeFilenameParser.parse(
            filename = "[SubsPlease] Isekai Tensei Slow Life - 03 [1080p].mkv",
            translateFolderNames = false
        )
        assertEquals("Isekai Tensei Slow Life", disabled.seriesTitle)
        assertEquals(1, disabled.season)

        val farming = AnimeFilenameParser.parse("AnimePahe_Isekai_Nonbiri_Nouka_-_07_720p.mp4")
        assertEquals("Farming Life in Another World", farming.seriesTitle)
        assertEquals(
            "Farming Life in Another World/Season 01/Farming Life in Another World - S01E07 [720p].mp4",
            farming.formatDestinationPath(FolderStructure.SERIES_SEASON, NamingTemplate.SERIES_SXXEXX_QUALITY)
        )

        val misfit = AnimeFilenameParser.parse("Maou_Gakuin_no_Futekigousha_-_02_1080p.mkv")
        assertEquals("The Misfit of Demon King Academy", misfit.seriesTitle)

        // Ensure English titles containing short words like "To" aren't corrupted
        val englishSafe = AnimeFilenameParser.parse("To Your Eternity - 05 [1080p].mkv")
        assertEquals("To Your Eternity", englishSafe.seriesTitle)
        assertEquals(1, englishSafe.season)
        assertTrue(englishSafe.seasonDefaulted)
    }

    @Test
    fun defaultsSeasonOneOnlyForEpisodicAnime() {
        val ep = AnimeFilenameParser.parse("AnimePahe_Ao_no_Hako_-_37_360p_Netflix.mp4")
        assertEquals(1, ep.season)
        assertTrue(ep.seasonDefaulted)
        assertEquals("S01", ep.seasonDisplay)

        val explicit = AnimeFilenameParser.parse("[EMBER] Spy x Family S02 - 03 [1080p].mkv")
        assertEquals(2, explicit.season)
        assertTrue(!explicit.seasonDefaulted)

        val movie = AnimeFilenameParser.parse("Kimi.no.Na.wa.2016.1080p.BluRay.x265.10bit.FLAC.mkv")
        assertEquals(null, movie.season)

        val ova = AnimeFilenameParser.parse("Chainsaw Man OVA 01 [1080p] [DEADBEEF].mkv")
        assertEquals(null, ova.season)
    }

    @Test
    fun extractsOnlineSeasonAndMediaKindAccurately() {
        assertEquals(5, com.example.data.MalOnlineLookupService.extractSeasonFromTitle("My Hero Academia Season 5"))
        assertEquals(5, com.example.data.MalOnlineLookupService.extractSeasonFromTitle("Boku no Hero Academia 5th Season"))
        assertEquals(4, com.example.data.MalOnlineLookupService.extractSeasonFromTitle("Overlord IV"))
        assertEquals(2, com.example.data.MalOnlineLookupService.extractSeasonFromTitle("Jujutsu Kaisen S2"))
        assertEquals(3, com.example.data.MalOnlineLookupService.extractSeasonFromTitle("Bleach: TYBW Part 3"))
        assertEquals(null, com.example.data.MalOnlineLookupService.extractSeasonFromTitle("Frieren: Beyond Journey's End"))

        assertEquals(MediaKind.ONA, com.example.data.MalOnlineLookupService.mapFormatToMediaKind("ONA"))
        assertEquals(MediaKind.OVA, com.example.data.MalOnlineLookupService.mapFormatToMediaKind("ova"))
        assertEquals(MediaKind.OAD, com.example.data.MalOnlineLookupService.mapFormatToMediaKind("OAD"))
        assertEquals(MediaKind.MOVIE, com.example.data.MalOnlineLookupService.mapFormatToMediaKind("MOVIE"))
        assertEquals(MediaKind.SPECIAL, com.example.data.MalOnlineLookupService.mapFormatToMediaKind("TV_SPECIAL"))
        assertEquals(MediaKind.EPISODE, com.example.data.MalOnlineLookupService.mapFormatToMediaKind("TV"))

        val s1Key = com.example.data.MalOnlineLookupService.buildCacheKey("Bleach", null, null, MediaKind.EPISODE, false)
        val s5Key = com.example.data.MalOnlineLookupService.buildCacheKey("Bleach", 5, null, MediaKind.EPISODE, false)
        val ovaKey = com.example.data.MalOnlineLookupService.buildCacheKey("Bleach", null, null, MediaKind.OVA, true)
        assertTrue(s1Key != s5Key)
        assertTrue(s1Key != ovaKey)
    }

    @Test
    fun parsesBleachTybwHyphenatedArcAndDisneyPlus() {
        val result = AnimeFilenameParser.parse("AnimePahe_Bleach_-_Sennen_Kessen-hen_-_45_720p_Disney_Plus.mp4")
        assertEquals("AnimePahe", result.releaseGroup)
        assertEquals("Bleach", result.seriesTitle)
        assertEquals("Bleach - Sennen Kessen-hen", result.rawTitle)
        assertEquals(45, result.episode)
        assertEquals("720p", result.resolution)
        assertEquals("DSNP", result.source)
        assertTrue((result.season ?: 1) >= 2)
        assertTrue(!result.seasonDefaulted)
        assertTrue(result.tokens.any { it.type == com.example.parser.TokenType.SEASON && it.rawText.startsWith("arc:") })
    }

    @Test
    fun parsesRealWorldTelegramAndSiteFilenamesFromScreenshots() {
        val lotm = AnimeFilenameParser.parse("[E07] Lord Of Mysteries [480p] [Dual] @Anime_Mortals.mkv")
        assertEquals("Lord Of Mysteries", lotm.seriesTitle)
        assertEquals(7, lotm.episode)
        assertEquals("480p", lotm.resolution)
        assertEquals("Anime_Mortals", lotm.releaseGroup)
        assertTrue(lotm.confidenceScore >= 78)

        val gs1 = AnimeFilenameParser.parse("S1 E12 Goblin Slayer  [720p] [@ANIMES_ZEN].mkv")
        assertEquals("Goblin Slayer", gs1.seriesTitle)
        assertEquals(1, gs1.season)
        assertEquals(12, gs1.episode)
        assertEquals("720p", gs1.resolution)
        assertEquals("ANIMES_ZEN", gs1.releaseGroup)
        assertTrue(gs1.confidenceScore >= 85)

        val gs2 = AnimeFilenameParser.parse("12. Goblin Slayer 2 [T4TSA.cc].mkv")
        assertEquals("Goblin Slayer", gs2.seriesTitle)
        assertEquals(2, gs2.season)
        assertEquals(12, gs2.episode)
        assertEquals("T4TSA.cc", gs2.releaseGroup)
        assertTrue(gs2.confidenceScore >= 80)

        val blood9 = AnimeFilenameParser.parse("09. Blood C [T4TSA.cc].mkv")
        assertEquals("Blood C", blood9.seriesTitle)
        assertEquals(1, blood9.season)
        assertEquals(9, blood9.episode)
        assertEquals("T4TSA.cc", blood9.releaseGroup)
        assertTrue(blood9.confidenceScore >= 78)

        val blood10 = AnimeFilenameParser.parse("10. Blood C [T4TSA.cc].mkv")
        assertEquals("Blood C", blood10.seriesTitle)
        assertEquals(1, blood10.season)
        assertEquals(10, blood10.episode)
        assertEquals("T4TSA.cc", blood10.releaseGroup)
    }
}
