package com.example.parser

import com.example.data.LibraryEpisode
import com.example.data.LibrarySeriesFolder
import com.example.data.ScannedInboxItem

enum class DuplicateQualityComparison {
    UPGRADE,
    SAME,
    LOWER
}

data class DuplicateMatch(
    val existingEpisode: LibraryEpisode,
    val existingSeriesName: String,
    val existingResolution: String?,
    val incomingResolution: String?,
    val comparison: DuplicateQualityComparison
)

data class SeasonGapReport(
    val seasonLabel: String,
    val seasonNumber: Int?,
    val haveCount: Int,
    val maxEpisode: Int,
    val missingEpisodes: List<Int>
) {
    val missingRangesText: String
        get() = EpisodeAnalyzer.formatEpisodeRanges(missingEpisodes)
}

data class FolderMergeSuggestion(
    val sourceFolder: LibrarySeriesFolder,
    val targetFolder: LibrarySeriesFolder,
    val reason: String
) {
    val pairKey: String
        get() = listOf(sourceFolder.folderUri.toString(), targetFolder.folderUri.toString()).sorted().joinToString("|")
}

object EpisodeAnalyzer {

    private val RESOLUTION_REGEX = Regex("""\b(2160p|4k|uhd|1440p|1080p|720p|540p|480p|360p)\b""", RegexOption.IGNORE_CASE)

    fun extractResolution(name: String): String? {
        val raw = RESOLUTION_REGEX.find(name)?.value?.lowercase() ?: return null
        return when (raw) {
            "4k", "uhd", "2160p" -> "2160p"
            else -> raw
        }
    }

    fun resolutionRank(resolution: String?): Int = when (resolution?.lowercase()) {
        "2160p", "4k", "uhd" -> 5
        "1440p" -> 4
        "1080p" -> 3
        "720p" -> 2
        "540p", "480p" -> 1
        "360p" -> 0
        else -> -1
    }

    /**
     * Checks if an incoming queue item matches an already-sorted episode in the connected Anime library.
     */
    fun detectDuplicate(
        item: ScannedInboxItem,
        libraryFolders: List<LibrarySeriesFolder>
    ): DuplicateMatch? {
        val parsed = item.parsed
        if (parsed.category == FileCategory.IGNORED || parsed.category == FileCategory.SUBTITLE) return null
        if (libraryFolders.isEmpty()) return null

        val candidateKeys = buildSet {
            parsed.onlineFolderTitle?.takeIf { it.isNotBlank() }?.let { add(AnimeAliasDictionary.normalizeKey(it)) }
            add(AnimeAliasDictionary.normalizeKey(parsed.seriesTitle))
        }.filter { it.isNotBlank() }.toSet()
        val matchedFolder = libraryFolders.firstOrNull {
            AnimeAliasDictionary.normalizeKey(it.name) in candidateKeys
        } ?: return null

        val incomingSeason = parsed.season ?: 1
        val incomingEpisode = parsed.episode
        val incomingRes = parsed.resolution ?: extractResolution(item.rawFile.name)

        val matchedExisting = matchedFolder.episodes.firstOrNull { existing ->
            val ext = existing.name.substringAfterLast('.', "").lowercase()
            if (ext in AnimeFilenameParser.SUBTITLE_EXTENSIONS) return@firstOrNull false

            val existingParsed = AnimeFilenameParser.parse(existing.name)
            if (incomingEpisode != null && existingParsed.episode != null) {
                val existingSeason = existingParsed.season ?: inferSeasonFromSubfolder(existing.subfolderName) ?: 1
                existingSeason == incomingSeason &&
                    existingParsed.episode == incomingEpisode &&
                    existingParsed.mediaKind == parsed.mediaKind
            } else {
                val inStem = item.rawFile.name.substringBeforeLast('.').lowercase()
                val exStem = existing.name.substringBeforeLast('.').lowercase()
                inStem.isNotBlank() && inStem == exStem
            }
        } ?: return null

        val existingRes = extractResolution(matchedExisting.name)
        val inRank = resolutionRank(incomingRes)
        val exRank = resolutionRank(existingRes)
        val incomingBytes = item.rawFile.sizeBytes
        val existingBytes = matchedExisting.sizeBytes
        val significantSizeUpgrade = existingBytes > 0L &&
            incomingBytes >= (existingBytes * 1.20).toLong() &&
            (incomingBytes - existingBytes) >= 10_000_000L
        val significantSizeLower = incomingBytes > 0L &&
            existingBytes >= (incomingBytes * 1.20).toLong() &&
            (existingBytes - incomingBytes) >= 10_000_000L

        val comparison = when {
            existingBytes <= 0L && incomingBytes > 0L -> DuplicateQualityComparison.UPGRADE
            inRank > exRank && inRank >= 0 -> DuplicateQualityComparison.UPGRADE
            inRank < exRank && exRank >= 0 -> DuplicateQualityComparison.LOWER
            inRank == exRank && significantSizeUpgrade -> DuplicateQualityComparison.UPGRADE
            inRank == exRank && significantSizeLower -> DuplicateQualityComparison.LOWER
            else -> DuplicateQualityComparison.SAME
        }

        return DuplicateMatch(
            existingEpisode = matchedExisting,
            existingSeriesName = matchedFolder.name,
            existingResolution = existingRes,
            incomingResolution = incomingRes,
            comparison = comparison
        )
    }

    /**
     * Scans top-level Anime library folders and returns merge prompts ONLY when two differently-named
     * folders match the same canonical series (via filename parsing, built-in alias table, or MAL cache).
     */
    fun detectDuplicateSeriesFolders(
        folders: List<LibrarySeriesFolder>,
        malAliasToCanonical: Map<String, String> = emptyMap(),
        malPosterMap: Map<String, String> = emptyMap()
    ): List<FolderMergeSuggestion> {
        if (folders.size < 2) return emptyList()

        val trailingTagRegex = Regex(
            """\s+(?:eng|english|sub|subs|subbed|dub|dubbed|raw|dual|multi|720p|1080p|480p|360p|2160p)$""",
            RegexOption.IGNORE_CASE
        )

        fun stripTrailingTags(name: String): String {
            var cur = name.trim()
            while (trailingTagRegex.containsMatchIn(cur)) {
                val next = cur.replace(trailingTagRegex, "").trim()
                if (next.length < 3) break
                cur = next
            }
            return cur
        }

        val validFolders = folders.filter { it.name.isNotBlank() && it.episodeCount > 0 }
            .distinctBy { it.folderUri.toString() }
        if (validFolders.size < 2) return emptyList()

        // Collect all matching keys (with priority reason) for each folder
        val keysPerFolder = validFolders.map { folder ->
            val rawKey = AnimeAliasDictionary.normalizeKey(folder.name)
            val cleanedName = stripTrailingTags(folder.name)
            val cleanedKey = AnimeAliasDictionary.normalizeKey(cleanedName)
            val parsedTitle = AnimeFilenameParser.parse(cleanedName, translateFolderNames = true).seriesTitle
            val parsedKey = AnimeAliasDictionary.normalizeKey(parsedTitle)
            val strippedBase = parsedTitle
                .replace(Regex("""\s+(?:season|s)\s*0*\d+$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s+part\s*0*\d+$""", RegexOption.IGNORE_CASE), "")
                .trim()
            val baseKey = AnimeAliasDictionary.normalizeKey(strippedBase)

            buildList<Pair<String, String>> {
                listOf(rawKey, cleanedKey, parsedKey).distinct().filter { it.isNotBlank() }.forEach { k ->
                    malAliasToCanonical[k]?.let { malName ->
                        val mk = AnimeAliasDictionary.normalizeKey(malName)
                        if (mk.isNotBlank()) add("mal:$mk" to "MyAnimeList alias match")
                    }
                    malPosterMap[k]?.takeIf { it.isNotBlank() }?.let { url ->
                        add("poster:$url" to "Same anime cover match")
                    }
                }
                val builtinFolder = AnimeAliasDictionary.resolve(cleanedName, emptyMap(), emptyList())
                val builtinParsed = AnimeAliasDictionary.resolve(parsedTitle, emptyMap(), emptyList())
                val builtinTitle = when {
                    builtinFolder.matchSource == MatchSource.BUILTIN_ALIAS -> builtinFolder.title
                    builtinParsed.matchSource == MatchSource.BUILTIN_ALIAS -> builtinParsed.title
                    else -> null
                }
                if (!builtinTitle.isNullOrBlank()) {
                    val bk = AnimeAliasDictionary.normalizeKey(builtinTitle)
                    if (bk.isNotBlank()) add("alias:$bk" to "Known title alias")
                }
                if (baseKey.isNotBlank() && baseKey.length >= 4 && baseKey != rawKey) {
                    add("base:$baseKey" to "Same base series name")
                }
                val nameKey = parsedKey.ifBlank { cleanedKey }.ifBlank { rawKey }
                if (nameKey.isNotBlank()) add("name:$nameKey" to "Matching normalized name")
            }
        }

        // Union-Find so folders sharing ANY key (even if one matched via MAL title and one via cover URL) unite
        val parent = IntArray(validFolders.size) { it }
        fun find(x: Int): Int {
            var r = x
            while (parent[r] != r) r = parent[r]
            var cur = x
            while (parent[cur] != r) {
                val next = parent[cur]
                parent[cur] = r
                cur = next
            }
            return r
        }
        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        val keyOwner = mutableMapOf<String, Int>()
        val groupReason = mutableMapOf<Int, String>()
        keysPerFolder.forEachIndexed { idx, keyList ->
            for ((key, reason) in keyList) {
                val prev = keyOwner[key]
                if (prev == null) {
                    keyOwner[key] = idx
                } else if (find(prev) != find(idx)) {
                    union(prev, idx)
                    val root = find(idx)
                    if (groupReason[root] == null || groupReason[root] == "Matching normalized name") {
                        groupReason[root] = reason
                    }
                }
            }
        }

        val clusters = validFolders.indices.groupBy { find(it) }
        val suggestions = mutableListOf<FolderMergeSuggestion>()
        for ((root, indices) in clusters) {
            val distinctFolders = indices.map { validFolders[it] }
            if (distinctFolders.size < 2) continue
            val distinctNames = distinctFolders.map { it.name.trim().lowercase() }.distinct()
            if (distinctNames.size < 2) continue

            // Prefer the folder with the most files; break ties by cleaner/longer official title
            val sorted = distinctFolders.sortedWith(
                compareByDescending<LibrarySeriesFolder> { it.episodeCount }
                    .thenBy { it.name.length }
                    .thenBy { it.name.lowercase() }
            )
            val target = sorted.first()
            val reason = groupReason[root] ?: "Same anime series"
            for (source in sorted.drop(1)) {
                if (source.name.equals(target.name, ignoreCase = true)) continue
                suggestions += FolderMergeSuggestion(
                    sourceFolder = source,
                    targetFolder = target,
                    reason = reason
                )
            }
        }
        return suggestions
    }

    /**
     * Scans a series folder and reports missing episode gaps per season (e.g., E01-E04 & E06 -> Missing E05).
     */
    fun detectMissingEpisodes(folder: LibrarySeriesFolder): List<SeasonGapReport> {
        val videos = folder.episodes.filter { ep ->
            val ext = ep.name.substringAfterLast('.', "").lowercase()
            ext in AnimeFilenameParser.VIDEO_EXTENSIONS
        }
        if (videos.size < 2) return emptyList()

        val grouped = linkedMapOf<Int?, MutableSet<Int>>()
        for (ep in videos) {
            val parsed = AnimeFilenameParser.parse(ep.name)
            if (parsed.mediaKind == MediaKind.MOVIE || parsed.mediaKind == MediaKind.OVA || parsed.mediaKind == MediaKind.SPECIAL) {
                continue
            }
            val epNum = parsed.episode ?: continue
            if (epNum <= 0 || epNum > 2000) continue
            val seasonNum = parsed.season ?: inferSeasonFromSubfolder(ep.subfolderName) ?: 1
            grouped.getOrPut(seasonNum) { sortedSetOf() }.add(epNum)
        }

        val reports = mutableListOf<SeasonGapReport>()
        for ((seasonNum, epSet) in grouped.toSortedMap(compareBy { it ?: 0 })) {
            if (epSet.size < 2) continue
            val maxEp = epSet.maxOrNull() ?: continue
            val minEp = epSet.minOrNull() ?: continue
            // Detect gaps starting from 1 when minEp is close to 1 (<= 3), otherwise only internal gaps
            val start = if (minEp <= 3) 1 else minEp
            val missing = (start..maxEp).filter { it !in epSet }
            if (missing.isNotEmpty() && missing.size <= 150) {
                val label = seasonNum?.let { "S${it.toString().padStart(2, '0')}" } ?: "Episodes"
                reports += SeasonGapReport(
                    seasonLabel = label,
                    seasonNumber = seasonNum,
                    haveCount = epSet.size,
                    maxEpisode = maxEp,
                    missingEpisodes = missing
                )
            }
        }
        return reports
    }

    fun formatEpisodeRanges(episodes: List<Int>): String {
        if (episodes.isEmpty()) return ""
        val sorted = episodes.distinct().sorted()
        val parts = mutableListOf<String>()
        var rangeStart = sorted.first()
        var prev = sorted.first()
        for (i in 1 until sorted.size) {
            val cur = sorted[i]
            if (cur == prev + 1) {
                prev = cur
            } else {
                parts += formatSingleOrRange(rangeStart, prev)
                rangeStart = cur
                prev = cur
            }
        }
        parts += formatSingleOrRange(rangeStart, prev)
        return parts.joinToString(", ")
    }

    private fun formatSingleOrRange(start: Int, end: Int): String {
        val s = "E${start.toString().padStart(2, '0')}"
        return if (start == end) s else "$s–E${end.toString().padStart(2, '0')}"
    }

    private fun inferSeasonFromSubfolder(subfolderName: String): Int? {
        if (subfolderName.isBlank()) return null
        val match = Regex("""(?:season|s)\s*0*(\d{1,2})""", RegexOption.IGNORE_CASE).find(subfolderName)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    /**
     * Checks whether a subtitle filename pairs with a given video filename in the same folder.
     * Supports exact stem matches ("Show - 01.srt", "Show - 01.en.ass") and matching parsed (series, season, episode).
     */
    fun isMatchingSubtitle(
        videoName: String,
        subtitleName: String,
        videoParsed: ParsedAnimeFile,
        subtitleParsed: ParsedAnimeFile
    ): Boolean {
        val subExt = subtitleName.substringAfterLast('.', "").lowercase()
        if (subExt !in AnimeFilenameParser.SUBTITLE_EXTENSIONS) return false
        val vidExt = videoName.substringAfterLast('.', "").lowercase()
        if (vidExt !in AnimeFilenameParser.VIDEO_EXTENSIONS) return false

        val vidStem = videoName.substringBeforeLast('.').trim().lowercase()
        val subStem = subtitleName.substringBeforeLast('.').trim().lowercase()
        if (subStem == vidStem) return true
        // Handle language tag suffix like "Episode 01.en.ass" or "Episode 01.eng.srt"
        if (subStem.startsWith("$vidStem.") || subStem.startsWith("${vidStem}_") || subStem.startsWith("$vidStem-")) {
            val suffix = subStem.removePrefix(vidStem).trimStart('.', '_', '-')
            if (suffix.length in 2..6 && suffix.all { it.isLetter() }) return true
        }

        val vKey = AnimeAliasDictionary.normalizeKey(videoParsed.seriesTitle)
        val sKey = AnimeAliasDictionary.normalizeKey(subtitleParsed.seriesTitle)
        if (vKey.isNotBlank() && vKey == sKey && videoParsed.episode != null && videoParsed.episode == subtitleParsed.episode) {
            val vs = videoParsed.season ?: 1
            val ss = subtitleParsed.season ?: 1
            return vs == ss
        }
        return false
    }

    /**
     * Builds the paired subtitle target filename from the video's renamed output filename,
     * preserving optional language tag (e.g. ".en") and original subtitle extension.
     */
    fun buildPairedSubtitleFilename(
        videoOutputName: String,
        subtitleParsed: ParsedAnimeFile,
        originalSubtitleName: String
    ): String {
        val videoStem = videoOutputName.substringBeforeLast('.')
        val subExt = originalSubtitleName.substringAfterLast('.', "srt").lowercase()
        val langTag = subtitleParsed.subtitleLanguage?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        return if (langTag != null) "$videoStem.$langTag.$subExt" else "$videoStem.$subExt"
    }
}
