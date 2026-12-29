package com.example.parser

enum class MediaKind(val displayLabel: String, val folderName: String) {
    EPISODE("Episode", "TV Series"),
    MOVIE("Movie", "Movies"),
    OVA("OVA", "OVA"),
    OAD("OAD", "OAD"),
    ONA("ONA", "ONA"),
    SPECIAL("Special", "Specials"),
    NCOP("NCOP", "Extras"),
    NCED("NCED", "Extras"),
    RECAP("Recap", "Specials"),
    TRAILER("PV / Trailer", "Extras"),
    UNKNOWN("Unclassified", "Unsorted")
}

enum class FileCategory(val label: String) {
    VIDEO("Video"),
    SUBTITLE("Subtitle"),
    IGNORED("Ignored")
}

enum class ConfidenceLevel(val label: String) {
    HIGH("High"),
    MEDIUM("Review"),
    LOW("Low")
}

enum class MatchSource(val label: String) {
    MANUAL("Manual Edit"),
    USER_ALIAS("Custom Rule"),
    EXISTING_FOLDER("Library Match"),
    MAL_ONLINE("MyAnimeList"),
    BUILTIN_ALIAS("Alias Match"),
    TRANSLATED("Translated"),
    PARSED("Auto-Parsed")
}

enum class TokenType(val label: String) {
    RELEASE_GROUP("Group"),
    TITLE("Series"),
    SEASON("Season"),
    EPISODE("Episode"),
    PART("Part"),
    MEDIA_KIND("Type"),
    RESOLUTION("Quality"),
    SOURCE("Source"),
    CODEC("Codec"),
    BIT_DEPTH("Bit Depth"),
    AUDIO("Audio"),
    SUBTITLE_LANG("Language"),
    YEAR("Year"),
    VERSION("Version"),
    CRC("CRC32"),
    FLAG("Flag"),
    TRANSLATED("Translated"),
    EXTENSION("Ext")
}

data class ParsedToken(
    val type: TokenType,
    val rawText: String,
    val value: String
)

enum class NamingTemplate(val label: String, val example: String) {
    SERIES_SXXEXX_QUALITY(
        label = "Plex / Jellyfin + Quality",
        example = "Frieren - S01E12 [1080p].mkv"
    ),
    SERIES_SXXEXX(
        label = "Clean Plex / Jellyfin",
        example = "Frieren - S01E12.mkv"
    ),
    SERIES_EXX_QUALITY(
        label = "Simple Episode + Quality",
        example = "Frieren - 12 [1080p].mkv"
    ),
    KEEP_ORIGINAL(
        label = "Keep Original Name",
        example = "[SubsPlease] Sousou no Frieren - 12.mkv"
    )
}

enum class FolderStructure(val label: String, val example: String) {
    SERIES_SEASON(
        label = "Series / Season XX",
        example = "Anime/Frieren/Season 01/"
    ),
    SERIES_FLAT(
        label = "Series Folder Only",
        example = "Anime/Frieren/"
    ),
    TYPE_SERIES_SEASON(
        label = "Type / Series / Season XX",
        example = "Anime/TV Series/Frieren/Season 01/"
    )
}

data class ParsedAnimeFile(
    val originalFilename: String,
    val extension: String,
    val category: FileCategory,
    val releaseGroup: String? = null,
    val rawTitle: String,
    val seriesTitle: String,
    val onlineFolderTitle: String? = null,
    val translatedFrom: String? = null,
    val translatedTerms: List<Pair<String, String>> = emptyList(),
    val season: Int? = null,
    val seasonDefaulted: Boolean = false,
    val part: Int? = null,
    val episode: Int? = null,
    val episodeEnd: Int? = null,
    val episodeDecimal: String? = null,
    val episodeVersion: Int? = null,
    val mediaKind: MediaKind = MediaKind.EPISODE,
    val resolution: String? = null,
    val source: String? = null,
    val codec: String? = null,
    val bitDepth: String? = null,
    val audio: String? = null,
    val subtitleLanguage: String? = null,
    val year: Int? = null,
    val crcHash: String? = null,
    val flags: List<String> = emptyList(),
    val confidenceScore: Int,
    val confidenceLevel: ConfidenceLevel,
    val matchSource: MatchSource = MatchSource.PARSED,
    val posterUrl: String? = null,
    val malScore: Double? = null,
    val malEpisodes: Int? = null,
    val malType: String? = null,
    val tokens: List<ParsedToken> = emptyList(),
    val ignoreReason: String? = null
) {
    val episodeDisplay: String
        get() = when {
            mediaKind == MediaKind.MOVIE -> "Movie"
            episode != null && episodeEnd != null -> {
                val start = padEpisode(episode)
                val end = padEpisode(episodeEnd)
                if (mediaKind == MediaKind.EPISODE) "E$start–E$end" else "${mediaKind.displayLabel} $start–$end"
            }
            episode != null && episodeDecimal != null -> {
                val ep = "${padEpisode(episode)}.$episodeDecimal"
                if (mediaKind == MediaKind.EPISODE) "E$ep" else "${mediaKind.displayLabel} $ep"
            }
            episode != null -> {
                val ep = padEpisode(episode)
                val ver = episodeVersion?.let { "v$it" } ?: ""
                when (mediaKind) {
                    MediaKind.EPISODE -> "E$ep$ver"
                    MediaKind.OVA -> "OVA $ep$ver"
                    MediaKind.OAD -> "OAD $ep$ver"
                    MediaKind.ONA -> "ONA $ep$ver"
                    MediaKind.SPECIAL -> "SP $ep$ver"
                    MediaKind.NCOP -> "NCOP $ep"
                    MediaKind.NCED -> "NCED $ep"
                    MediaKind.RECAP -> "Recap $ep"
                    MediaKind.TRAILER -> "PV $ep"
                    MediaKind.MOVIE -> "Movie"
                    MediaKind.UNKNOWN -> "E$ep$ver"
                }
            }
            mediaKind != MediaKind.EPISODE && mediaKind != MediaKind.UNKNOWN -> mediaKind.displayLabel
            else -> "Unnumbered"
        }

    val seasonDisplay: String?
        get() = season?.let { "S${it.toString().padStart(2, '0')}" }

    val shortTagSummary: String
        get() = buildList {
            resolution?.let { add(it) }
            source?.let { add(it) }
            codec?.let { add(it) }
            bitDepth?.let { add(it) }
            audio?.let { add(it) }
            subtitleLanguage?.let { add(it.uppercase()) }
        }.joinToString(" • ")

    fun formatRelativeFolder(structure: FolderStructure): String {
        val folderSeries = onlineFolderTitle?.takeIf { it.isNotBlank() } ?: seriesTitle
        val safeSeries = AnimeFilenameParser.sanitizePathSegment(folderSeries.ifBlank { "Unsorted" })
        val effectiveSeason = season ?: if (mediaKind == MediaKind.EPISODE) 1 else null
        return when (structure) {
            FolderStructure.SERIES_FLAT -> safeSeries
            FolderStructure.SERIES_SEASON -> when {
                mediaKind == MediaKind.MOVIE -> "$safeSeries/Movies"
                mediaKind == MediaKind.OVA || mediaKind == MediaKind.OAD -> "$safeSeries/OVAs"
                mediaKind == MediaKind.SPECIAL || mediaKind == MediaKind.RECAP -> "$safeSeries/Specials"
                mediaKind == MediaKind.NCOP || mediaKind == MediaKind.NCED || mediaKind == MediaKind.TRAILER -> "$safeSeries/Extras"
                effectiveSeason != null -> "$safeSeries/Season ${effectiveSeason.toString().padStart(2, '0')}"
                else -> safeSeries
            }
            FolderStructure.TYPE_SERIES_SEASON -> {
                val top = mediaKind.folderName
                when {
                    mediaKind == MediaKind.MOVIE -> "$top/$safeSeries"
                    effectiveSeason != null && mediaKind == MediaKind.EPISODE ->
                        "$top/$safeSeries/Season ${effectiveSeason.toString().padStart(2, '0')}"
                    else -> "$top/$safeSeries"
                }
            }
        }
    }

    fun formatOutputFilename(template: NamingTemplate): String {
        if (template == NamingTemplate.KEEP_ORIGINAL) {
            return AnimeFilenameParser.sanitizeFileName(originalFilename)
        }
        val safeSeries = AnimeFilenameParser.sanitizePathSegment(seriesTitle.ifBlank { "Unknown" })
        val extSuffix = if (extension.isNotBlank()) ".$extension" else ""
        val langSuffix = if (category == FileCategory.SUBTITLE && !subtitleLanguage.isNullOrBlank()) {
            ".${subtitleLanguage.lowercase()}"
        } else {
            ""
        }
        val qualitySuffix = resolution?.let { " [$it]" } ?: ""

        val epCode = when {
            mediaKind == MediaKind.MOVIE -> {
                val yearPart = year?.let { " ($it)" } ?: ""
                return AnimeFilenameParser.sanitizeFileName("$safeSeries$yearPart$qualitySuffix$langSuffix$extSuffix")
            }
            episode != null && episodeEnd != null -> {
                val s = (season ?: 1).toString().padStart(2, '0')
                val e1 = padEpisode(episode)
                val e2 = padEpisode(episodeEnd)
                if (template == NamingTemplate.SERIES_EXX_QUALITY) "$e1-$e2" else "S${s}E$e1-E$e2"
            }
            episode != null -> {
                val s = (season ?: 1).toString().padStart(2, '0')
                val e = padEpisode(episode) + (episodeDecimal?.let { ".$it" } ?: "")
                when (mediaKind) {
                    MediaKind.EPISODE, MediaKind.ONA -> {
                        if (template == NamingTemplate.SERIES_EXX_QUALITY) e else "S${s}E$e"
                    }
                    else -> "${mediaKind.displayLabel.uppercase()} $e"
                }
            }
            else -> return AnimeFilenameParser.sanitizeFileName(originalFilename)
        }

        val name = when (template) {
            NamingTemplate.SERIES_SXXEXX_QUALITY -> "$safeSeries - $epCode$qualitySuffix$langSuffix$extSuffix"
            NamingTemplate.SERIES_SXXEXX -> "$safeSeries - $epCode$langSuffix$extSuffix"
            NamingTemplate.SERIES_EXX_QUALITY -> "$safeSeries - $epCode$qualitySuffix$langSuffix$extSuffix"
            NamingTemplate.KEEP_ORIGINAL -> originalFilename
        }
        return AnimeFilenameParser.sanitizeFileName(name)
    }

    fun formatDestinationPath(structure: FolderStructure, template: NamingTemplate): String {
        val folder = formatRelativeFolder(structure)
        val file = formatOutputFilename(template)
        return "$folder/$file"
    }

    companion object {
        fun padEpisode(ep: Int): String = if (ep >= 100) ep.toString() else ep.toString().padStart(2, '0')
    }
}
