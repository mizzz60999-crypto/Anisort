package com.example.parser

import java.util.Locale

/**
 * Intelligent multi-stage anime filename parser supporting fansub brackets,
 * dot/underscore scene releases, multi-season arcs, Roman numerals, SxxExx,
 * OVAs, specials, movies, batch ranges, half-episodes, CRC32 hashes, and subtitles.
 */
object AnimeFilenameParser {

    val VIDEO_EXTENSIONS = setOf(
        "mkv", "mp4", "avi", "mov", "webm", "m4v", "ts", "wmv", "flv", "ogm", "rmvb"
    )
    val SUBTITLE_EXTENSIONS = setOf("ass", "ssa", "srt", "sub", "idx", "vtt")
    val PARTIAL_EXTENSIONS = setOf("part", "tmp", "crdownload", "aria2", "download", "partial")

    private val resolutionRegex = Regex(
        """(?<![a-zA-Z0-9])(2160p|4K|UHD|1440p|1080p|1080i|720p|576p|540p|480p|360p|3840x2160|1920x1080|1280x720|848x480)(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val sourceRegex = Regex(
        """(?<![a-zA-Z0-9])(Blu-?Ray|BDRemux|BDRip|BRRip|WEB-?DL|WEBRip|HDTV|DVDRip|DVD|TVRip|AT-X|BD|CR|Crunchyroll|NF|Netflix|AMZN|DSNP|Disney[\s._-]?Plus|Disney\+|HIDIVE|BILI|Bilibili|Funimation|Funi|REMUX)(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val codecRegex = Regex(
        """(?<![a-zA-Z0-9])(x265|H\.?265|HEVC|x264|H\.?264|AVC|AV1|VP9|XviD|DivX|MPEG2)(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val bitDepthRegex = Regex(
        """(?<![a-zA-Z0-9])(10-?bit|8-?bit|12-?bit|Hi10P|Hi10|Hi444PP|HDR10\+?|HDR|Dolby[\s.]?Vision|DV)(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val audioRegex = Regex(
        """(?<![a-zA-Z0-9])(FLAC(?:\s?\d\.\d)?|AAC(?:\s?\d\.\d)?|EAC3|E-AC-3|AC3|DDP\s?\d\.\d|DTS(?:-HD)?|TrueHD|Opus|MP3|PCM|Dual[\s._-]?Audio|Multi[\s._-]?Audio|2\.0|5\.1|7\.1)(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val flagRegex = Regex(
        """(?<![a-zA-Z0-9])(Multiple[\s._-]?Subtitles?|Multi[\s._-]?Subs?|Eng[\s._-]?Subs?|Soft[\s._-]?Subs?|Hard[\s._-]?Subs?|Dubbed|Dual|DUB|SUB|RAW|Uncensored|UNCUT|REPACK|PROPER|Batch|Complete|END|FIN|FINAL|V2|V3|Directors?[\s._-]?Cut|Extended|IMAX|BD|WEB)(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val crcRegex = Regex("""[\[(]([0-9A-Fa-f]{8})[\])]""")
    private val yearParenRegex = Regex("""[\[(](19[7-9]\d|20[0-3]\d)[\])]""")
    private val yearDotRegex = Regex("""(?<![a-zA-Z0-9])(19[7-9]\d|20[0-3]\d)(?![a-zA-Z0-9])""")
    private val bracketBlockRegex = Regex("""\[([^\[\]]+)]|\(([^()]+)\)""")
    private val leadingGroupRegex = Regex("""^\s*\[([^\[\]]{1,28})]\s*""")
    private val leadingParenGroupRegex = Regex("""^\s*\(([^()]{2,24})\)\s+""")
    // Unbracketed streaming/aggregator/fansub site prefixes commonly glued with '_' / '.' / '-'
    private val knownSiteGroupPattern =
        """AnimePahe|Pahe|GogoAnime|Gogo|HiAnime|Zoro|AniWave|9anime|KissAnime|AnimeHeaven|AnimeKisa|AnimeSuge|AnimeOwl|AnimeFreak|AnimeDao|AnimeFLV|AnimeFenix|AllAnime|Aniwatch|YugenAnime|KickAssAnime|AnimeSaturn|AnimeUnity|AnimeFox|AnimeKai|AnimeOut|AnimeRG|AnimeTime|AnimeBytes|KayoAnime|SubsPlease|Erai-?raws|HorribleSubs|Judas|EMBER|ASW|Yameii|DKB|VARYG|SubsMix|ToonsHub|Aniyomi|Dantotsu|CloudStream|Miru|Saikou|Nyaa"""
    private val leadingSitePrefixRegex = Regex(
        """^\s*(?:www\.)?($knownSiteGroupPattern)(?:\.[a-z]{2,6})?[\s._\-–—]+""",
        RegexOption.IGNORE_CASE
    )
    private val leadingDomainPrefixRegex = Regex(
        """^\s*(?:www\.)?([a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)*\.(?:com|net|org|to|ru|si|tv|me|io|co|cc|sx|ws|moe|ch|app|vip|gg|vc|bz|is|li|la|in|xyz|info))[\s._\-–—]+""",
        RegexOption.IGNORE_CASE
    )
    private val trailingSiteSuffixRegex = Regex(
        """[\s._\-–—]+($knownSiteGroupPattern)(?:\.[a-z]{2,6})?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val bracketDomainTagRegex = Regex(
        """^[a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)*\.(?:com|net|org|to|ru|si|tv|me|io|co|cc|sx|ws|moe|ch|app|vip|gg|vc|bz|is|li|la|in|xyz|info|pro|club|site|live|online|fun)$""",
        RegexOption.IGNORE_CASE
    )
    private val telegramHandleRegex = Regex(
        """(?:^|[\s._-])(@[A-Za-z0-9_]{3,32})(?=[\s._-]|$)"""
    )
    private val leadingEpisodeNumRegex = Regex(
        """^\s*(\d{1,4})(?:\.(\d))?(?:[vV](\d))?(?:[.)]|\s*[-–—])\s+"""
    )
    private val trailingBareSeasonRegex = Regex("""\s+([2-9])$""")
    private val subtitleLangRegex = Regex("""[._-](eng?|jpn?|ja|es|spa|fr|fra|de|deu|pt|por|br|it|ita|ru|rus|zh|chi|chs|cht|ko|kor|ar|ara|id|ind)$""", RegexOption.IGNORE_CASE)

    // Season extraction patterns
    private val sxxExxRegex = Regex(
        """(?<![a-zA-Z0-9])[Ss](\d{1,2})[\s._-]?[Ee](?:[Pp])?(\d{1,4})(?:\s?[-~&]\s?[Ee]?(\d{1,4}))?(?:\.(\d))?(?:[vV](\d))?(?![a-zA-Z0-9])"""
    )
    private val xFormatRegex = Regex("""(?<![a-zA-Z0-9])(\d{1,2})[xX](\d{2,3})(?:[vV](\d))?(?![a-zA-Z0-9])""")
    private val explicitSeasonRegex = Regex(
        """(?<![a-zA-Z0-9])(?:Season[\s._-]?(\d{1,2})|(\d{1,2})(?:st|nd|rd|th)[\s._-]+Season|S(\d{1,2}))(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val partCourRegex = Regex(
        """(?<![a-zA-Z0-9])(?:Part|Cour)[\s._-]?(\d{1,2})(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val trailingRomanRegex = Regex("""(?<=[\s._-])(II|III|IV|V|VI)(?=[\s._-]|$)""")

    // Episode extraction patterns (ordered from highest confidence to fallback)
    private val specialTypeWithNumRegex = Regex(
        """(?<![a-zA-Z0-9])(OVA|OAD|ONA|NCOP|NCED|SP|Special|Recap|PV|Trailer|Movie|Film)[\s._-]?(\d{1,3})?(?:[vV](\d))?(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val explicitEpisodeWordRegex = Regex(
        """(?<![a-zA-Z0-9])(?:Episode|Ep\.?|E)[\s._-]?(\d{1,4})(?:\.(\d))?(?:\s?[-~]\s?(?:E(?:p\.?)?)?(\d{1,4}))?(?:[vV](\d))?(?![a-zA-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val hashEpisodeRegex = Regex("""#(\d{1,4})(?:\.(\d))?(?:[vV](\d))?(?![a-zA-Z0-9])""")
    private val dashEpisodeRegex = Regex(
        """[\s_]+[-–—][\s_]+(\d{1,4})(?:\.(\d))?(?:\s?[-~]\s?(\d{1,4}))?(?:[vV](\d))?(?:\s*(?:END|FIN|FINAL))?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val trailingEpisodeRegex = Regex(
        """[\s._-]+(\d{1,4})(?:\.(\d))?(?:[vV](\d))?\s*$"""
    )
    private val inlineEpisodeRangeRegex = Regex(
        """[\s_]+[-–—][\s_]+(\d{1,4})(?:\.(\d))?(?:\s?[-~]\s?(\d{1,4}))?(?:[vV](\d))?(?=[\s._-]|$)"""
    )
    private val midStandaloneNumRegex = Regex(
        """(?:^|[\s._-])(\d{1,4})(?:\.(\d))?(?:[vV](\d))?(?=[\s._-]+(?:END|FIN|FINAL|v\d|$))""",
        RegexOption.IGNORE_CASE
    )

    private val trailingGroupRegex = Regex("""-([A-Za-z][A-Za-z0-9]{1,18})$""")

    private val romanToInt = mapOf(
        "II" to 2, "III" to 3, "IV" to 4, "V" to 5, "VI" to 6
    )

    fun parse(
        filename: String,
        userAliases: Map<String, String> = emptyMap(),
        existingFolders: List<String> = emptyList(),
        ignorePatterns: List<String> = emptyList(),
        translateFolderNames: Boolean = true
    ): ParsedAnimeFile {
        val trimmed = filename.trim()
        val lastDot = trimmed.lastIndexOf('.')
        val extension = if (lastDot in 1 until trimmed.lastIndex) {
            trimmed.substring(lastDot + 1).lowercase(Locale.ROOT)
        } else {
            ""
        }
        val stemOriginal = if (lastDot in 1 until trimmed.lastIndex) trimmed.substring(0, lastDot) else trimmed

        // Check ignore conditions
        val lowerName = trimmed.lowercase(Locale.ROOT)
        if (extension in PARTIAL_EXTENSIONS) {
            return ignoredResult(trimmed, extension, stemOriginal, "Incomplete download")
        }
        if (extension.isNotBlank() && extension !in VIDEO_EXTENSIONS && extension !in SUBTITLE_EXTENSIONS) {
            return ignoredResult(trimmed, extension, stemOriginal, "Unsupported file type")
        }
        if (lowerName.contains("sample") && (stemOriginal.length < 25 || Regex("""\bsample\b""", RegexOption.IGNORE_CASE).containsMatchIn(lowerName))) {
            return ignoredResult(trimmed, extension, stemOriginal, "Sample clip")
        }
        for (pattern in ignorePatterns) {
            val cleanPattern = pattern.trim()
            if (cleanPattern.isNotEmpty() && lowerName.contains(cleanPattern.lowercase(Locale.ROOT))) {
                return ignoredResult(trimmed, extension, stemOriginal, "Matched ignore rule: $cleanPattern")
            }
        }

        val category = if (extension in SUBTITLE_EXTENSIONS) FileCategory.SUBTITLE else FileCategory.VIDEO
        val tokens = mutableListOf<ParsedToken>()
        var working = stemOriginal

        // 1. Subtitle language tag at end of stem
        var subtitleLang: String? = null
        if (category == FileCategory.SUBTITLE) {
            subtitleLangRegex.find(working)?.let { match ->
                val lang = match.groupValues[1].lowercase(Locale.ROOT)
                subtitleLang = lang
                tokens += ParsedToken(TokenType.SUBTITLE_LANG, match.value, lang.uppercase(Locale.ROOT))
                working = working.removeRange(match.range)
            }
        }

        // 2. CRC32 hash
        var crcHash: String? = null
        crcRegex.find(working)?.let { match ->
            crcHash = match.groupValues[1].uppercase(Locale.ROOT)
            tokens += ParsedToken(TokenType.CRC, match.value, crcHash!!)
            working = working.removeRange(match.range)
        }

        // 3. Leading release group: [SubsPlease], (Group), AnimePahe_, animepahe.ru_, www.site.to -
        var releaseGroup: String? = null
        leadingGroupRegex.find(working)?.let { match ->
            val candidate = match.groupValues[1].trim()
            val isEpisodeOrSeasonMarker = sxxExxRegex.containsMatchIn(candidate) ||
                explicitEpisodeWordRegex.matches(candidate) ||
                xFormatRegex.matches(candidate)
            if (!isEpisodeOrSeasonMarker && !looksLikeTechOrDate(candidate)) {
                releaseGroup = candidate.removePrefix("@").trim()
                tokens += ParsedToken(TokenType.RELEASE_GROUP, match.value.trim(), releaseGroup!!)
                working = working.removeRange(match.range)
            }
        }
        if (releaseGroup == null) {
            leadingSitePrefixRegex.find(working)?.let { match ->
                val remaining = working.removeRange(match.range).trim()
                if (remaining.length >= 2) {
                    val candidate = match.groupValues[1].trim()
                    releaseGroup = candidate
                    tokens += ParsedToken(TokenType.RELEASE_GROUP, match.value.trim(), candidate)
                    working = remaining
                }
            }
        }
        if (releaseGroup == null) {
            leadingDomainPrefixRegex.find(working)?.let { match ->
                val remaining = working.removeRange(match.range).trim()
                if (remaining.length >= 2) {
                    val candidate = match.groupValues[1].trim()
                    releaseGroup = candidate
                    tokens += ParsedToken(TokenType.RELEASE_GROUP, match.value.trim(), candidate)
                    working = remaining
                }
            }
        }
        if (releaseGroup == null) {
            leadingParenGroupRegex.find(working)?.let { match ->
                val candidate = match.groupValues[1].trim()
                val isEpisodeOrSeasonMarker = sxxExxRegex.containsMatchIn(candidate) ||
                    explicitEpisodeWordRegex.matches(candidate) ||
                    xFormatRegex.matches(candidate)
                if (!isEpisodeOrSeasonMarker && !looksLikeTechOrDate(candidate) && candidate.length <= 20) {
                    val remaining = working.removeRange(match.range).trim()
                    if (remaining.length >= 2) {
                        releaseGroup = candidate.removePrefix("@").trim()
                        tokens += ParsedToken(TokenType.RELEASE_GROUP, match.value.trim(), releaseGroup!!)
                        working = remaining
                    }
                }
            }
        }
        // Also strip trailing unbracketed site watermarks like "..._1080p_AnimePahe"
        trailingSiteSuffixRegex.find(working)?.let { match ->
            val remaining = working.removeRange(match.range).trim()
            if (remaining.length >= 3) {
                val candidate = match.groupValues[1].trim()
                if (releaseGroup == null) {
                    releaseGroup = candidate
                    tokens += ParsedToken(TokenType.RELEASE_GROUP, match.value.trim(), candidate)
                }
                working = remaining
            }
        }

        // 4. Collect technical metadata
        var resolution: String? = null
        var source: String? = null
        var codec: String? = null
        var bitDepth: String? = null
        var audio: String? = null
        val flags = mutableListOf<String>()
        var year: Int? = null
        var mediaKind = MediaKind.EPISODE
        var specialNumFromBracket: Int? = null

        // Inspect bracketed/parenthesized blocks first — remove pure metadata blocks cleanly
        val bracketMatches = bracketBlockRegex.findAll(working).toList().reversed()
        for (bm in bracketMatches) {
            val inner = bm.groupValues[1].ifEmpty { bm.groupValues[2] }.trim()
            val innerLower = inner.lowercase(Locale.ROOT)
            var matchedSomething = false

            // Year inside parens/brackets
            val yrMatch = yearParenRegex.matchEntire(bm.value)
            if (yrMatch != null) {
                year = yrMatch.groupValues[1].toIntOrNull()
                tokens += ParsedToken(TokenType.YEAR, bm.value, year.toString())
                working = working.replaceRange(bm.range, " ")
                continue
            }

            // Skip CRC if somehow left
            if (Regex("""^[0-9a-f]{8}$""", RegexOption.IGNORE_CASE).matches(inner)) {
                working = working.replaceRange(bm.range, " ")
                continue
            }

            // Strip Telegram channel handles like [@ANIMES_ZEN]
            if (inner.startsWith("@") && inner.length >= 3) {
                val handle = inner.removePrefix("@").trim()
                if (releaseGroup == null && handle.isNotBlank()) {
                    releaseGroup = handle
                    tokens += ParsedToken(TokenType.RELEASE_GROUP, bm.value, handle)
                }
                working = working.replaceRange(bm.range, " ")
                continue
            }

            // Strip site/domain watermarks like [T4TSA.cc], [AnimePahe.ru]
            if (bracketDomainTagRegex.matches(inner)) {
                if (releaseGroup == null) {
                    releaseGroup = inner
                    tokens += ParsedToken(TokenType.RELEASE_GROUP, bm.value, inner)
                }
                working = working.replaceRange(bm.range, " ")
                continue
            }

            // Check special markers like [OVA 01] or (SP02)
            specialTypeWithNumRegex.find(inner)?.let { sm ->
                val kind = parseMediaKind(sm.groupValues[1])
                if (kind != null && (inner.length <= 16)) {
                    mediaKind = kind
                    specialNumFromBracket = sm.groupValues[2].toIntOrNull()
                    tokens += ParsedToken(TokenType.MEDIA_KIND, bm.value, kind.displayLabel)
                    matchedSomething = true
                }
            }

            // Check season/episode inside brackets like [S02E05] or [E05]
            if (sxxExxRegex.containsMatchIn(inner) || explicitEpisodeWordRegex.matches(inner)) {
                // Keep content unwrapped so episode cascade sees it
                working = working.replaceRange(bm.range, " $inner ")
                continue
            }

            resolutionRegex.find(inner)?.let {
                if (resolution == null) {
                    resolution = normalizeResolution(it.groupValues[1])
                    tokens += ParsedToken(TokenType.RESOLUTION, it.value, resolution!!)
                }
                matchedSomething = true
            }
            sourceRegex.find(inner)?.let {
                if (source == null) {
                    source = normalizeSource(it.groupValues[1])
                    tokens += ParsedToken(TokenType.SOURCE, it.value, source!!)
                }
                matchedSomething = true
            }
            codecRegex.find(inner)?.let {
                if (codec == null) {
                    codec = normalizeCodec(it.groupValues[1])
                    tokens += ParsedToken(TokenType.CODEC, it.value, codec!!)
                }
                matchedSomething = true
            }
            bitDepthRegex.find(inner)?.let {
                if (bitDepth == null) {
                    bitDepth = normalizeBitDepth(it.groupValues[1])
                    tokens += ParsedToken(TokenType.BIT_DEPTH, it.value, bitDepth!!)
                }
                matchedSomething = true
            }
            audioRegex.findAll(inner).forEach { am ->
                val norm = normalizeAudio(am.groupValues[1])
                if (audio == null) {
                    audio = norm
                    tokens += ParsedToken(TokenType.AUDIO, am.value, norm)
                } else if (!flags.contains(norm) && norm.contains("Audio", ignoreCase = true)) {
                    flags += norm
                    tokens += ParsedToken(TokenType.FLAG, am.value, norm)
                }
                matchedSomething = true
            }
            flagRegex.findAll(inner).forEach { fm ->
                val label = normalizeFlag(fm.groupValues[1])
                if (label !in flags) {
                    flags += label
                    tokens += ParsedToken(TokenType.FLAG, fm.value, label)
                }
                matchedSomething = true
            }

            if (matchedSomething || innerLower == "batch" || innerLower == "end" || innerLower == "multi") {
                working = working.replaceRange(bm.range, " ")
            }
        }

        // Strip unbracketed Telegram channel handles like "@Anime_Mortals" BEFORE underscore removal
        telegramHandleRegex.findAll(working).toList().reversed().forEach { hm ->
            val handle = hm.groupValues[1].removePrefix("@").trim()
            val candidateWithout = working.removeRange(hm.range).trim()
            if (candidateWithout.length >= 2) {
                if (releaseGroup == null && handle.isNotBlank()) {
                    releaseGroup = handle
                    tokens += ParsedToken(TokenType.RELEASE_GROUP, hm.groupValues[1], handle)
                }
                working = working.replaceRange(hm.range, " ")
            }
        }

        // Capture leading numbered episode prefix (e.g. "09. Blood C", "12. Goblin Slayer 2", "05 - Naruto")
        // BEFORE dot replacement strips the '.' separator
        var leadingEpisode: Int? = null
        var leadingEpisodeDec: String? = null
        var leadingEpisodeVer: Int? = null
        var leadingEpisodeRaw: String? = null
        leadingEpisodeNumRegex.find(working)?.let { lm ->
            val num = lm.groupValues[1].toIntOrNull()
            val after = working.substring(lm.range.last + 1).trim()
            val afterLooksLikeTitle = after.any { it.isLetter() } ||
                (lm.value.trim().endsWith(".") && isProtectedNumericTitle(after))
            if (
                num != null &&
                num in 0..2500 &&
                !isProtectedNumericTitle(num.toString()) &&
                !(num in 1970..2032 && lm.value.trim().endsWith("-")) &&
                after.length >= 2 &&
                afterLooksLikeTitle
            ) {
                leadingEpisode = num
                leadingEpisodeDec = lm.groupValues[2].takeIf { it.isNotEmpty() }
                leadingEpisodeVer = lm.groupValues[3].toIntOrNull()
                leadingEpisodeRaw = lm.value.trim()
                working = after
            }
        }

        // Convert dots/underscores to spaces carefully while preserving decimal numbers like 01.5 and v2
        working = working
            .replace('_', ' ')
            .replace(Regex("""(?<!\d)\.(?!\d)"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        // Trailing scene release group (e.g. "-SubsPlease" or "-EMBER") if no leading group
        if (releaseGroup == null) {
            trailingGroupRegex.find(working)?.let { gm ->
                val candidate = gm.groupValues[1]
                if (!looksLikeTechOrDate(candidate) && candidate.length >= 2 &&
                    !Regex("""^(?:END|FIN|RAW|DUB|SUB|OVA|OAD|ONA|Movie|Part|Season)$""", RegexOption.IGNORE_CASE).matches(candidate)
                ) {
                    releaseGroup = candidate
                    tokens += ParsedToken(TokenType.RELEASE_GROUP, gm.value, candidate)
                    working = working.removeRange(gm.range).trim()
                }
            }
        }

        // Extract unbracketed technical tokens from remaining string (scene releases like Foo.1080p.WEB-DL.x265.FLAC)
        var techCutIndex = working.length
        fun stripTech(regex: Regex, onMatch: (MatchResult) -> Unit) {
            val matches = regex.findAll(working).toList()
            for (m in matches.reversed()) {
                // Only strip if reasonably past the start of title (avoid eating words inside titles like "Web" unless clear)
                if (m.range.first >= 2) {
                    onMatch(m)
                    if (m.range.first < techCutIndex) techCutIndex = m.range.first
                    working = working.replaceRange(m.range, " ")
                }
            }
        }

        stripTech(resolutionRegex) { m ->
            if (resolution == null) {
                resolution = normalizeResolution(m.groupValues[1])
                tokens += ParsedToken(TokenType.RESOLUTION, m.value, resolution!!)
            }
        }
        stripTech(sourceRegex) { m ->
            val raw = m.groupValues[1]
            // Don't strip short abbreviations like "CR" or "NF" if they appear very early inside a title
            if (raw.length >= 3 || m.range.first > working.length / 2) {
                if (source == null) {
                    source = normalizeSource(raw)
                    tokens += ParsedToken(TokenType.SOURCE, m.value, source!!)
                }
            }
        }
        stripTech(codecRegex) { m ->
            if (codec == null) {
                codec = normalizeCodec(m.groupValues[1])
                tokens += ParsedToken(TokenType.CODEC, m.value, codec!!)
            }
        }
        stripTech(bitDepthRegex) { m ->
            if (bitDepth == null) {
                bitDepth = normalizeBitDepth(m.groupValues[1])
                tokens += ParsedToken(TokenType.BIT_DEPTH, m.value, bitDepth!!)
            }
        }
        stripTech(audioRegex) { m ->
            val norm = normalizeAudio(m.groupValues[1])
            if (audio == null) {
                audio = norm
                tokens += ParsedToken(TokenType.AUDIO, m.value, norm)
            }
        }
        // Strip END/FINAL/PROPER/REPACK/SUB/DUB/Multiple Subtitle flags when trailing or past midpoint
        flagRegex.findAll(working).toList().reversed().forEach { fm ->
            val raw = fm.groupValues[1]
            val isSafeFlag = Regex("""^(?:END|FIN|FINAL|REPACK|PROPER|Uncensored|UNCUT|Dual|DUB|SUB|Multiple[\s._-]?Subtitles?|Multi[\s._-]?Subs?|Eng[\s._-]?Subs?|Batch|Complete|V2|V3)$""", RegexOption.IGNORE_CASE).matches(raw)
            if (isSafeFlag && fm.range.first >= 4) {
                val label = normalizeFlag(raw)
                if (label !in flags) {
                    flags += label
                    tokens += ParsedToken(TokenType.FLAG, fm.value, label)
                }
                working = working.replaceRange(fm.range, " ")
            }
        }

        working = working.replace(Regex("""\s+"""), " ").trim()

        // 5. Extract unbracketed year if not found in parens and positioned after title
        if (year == null) {
            yearDotRegex.findAll(working).lastOrNull { it.range.first >= 3 }?.let { ym ->
                val y = ym.groupValues[1].toIntOrNull()
                if (y != null && y in 1970..2032) {
                    // Only treat as release year if title still has content before it
                    val prefix = working.substring(0, ym.range.first).trim()
                    if (prefix.length >= 3) {
                        year = y
                        tokens += ParsedToken(TokenType.YEAR, ym.value, y.toString())
                        working = working.removeRange(ym.range).trim()
                    }
                }
            }
        }

        // 6. Special / Media Kind detection from main body
        var season: Int? = null
        var part: Int? = null
        var episode: Int? = specialNumFromBracket
        var episodeEnd: Int? = null
        var episodeDecimal: String? = null
        var episodeVersion: Int? = null
        var episodeFromHighConfidence = false

        specialTypeWithNumRegex.findAll(working).lastOrNull()?.let { sm ->
            val keyword = sm.groupValues[1]
            val parsedKind = parseMediaKind(keyword)
            // Ensure "Movie"/"Film" doesn't fire inside a legitimate word like "Movie Theater" unless trailing/numbered
            if (parsedKind != null) {
                val num = sm.groupValues[2].toIntOrNull()
                val ver = sm.groupValues[3].toIntOrNull()
                val looksLikeSpecial = num != null ||
                    parsedKind != MediaKind.SPECIAL && parsedKind != MediaKind.MOVIE ||
                    sm.range.first > 3
                if (looksLikeSpecial) {
                    mediaKind = parsedKind
                    tokens += ParsedToken(TokenType.MEDIA_KIND, sm.value, parsedKind.displayLabel)
                    if (num != null && episode == null) {
                        episode = num
                        episodeFromHighConfidence = true
                        tokens += ParsedToken(TokenType.EPISODE, sm.groupValues[2], num.toString())
                    }
                    if (ver != null && episodeVersion == null) {
                        episodeVersion = ver
                        tokens += ParsedToken(TokenType.VERSION, "v$ver", "v$ver")
                    }
                    working = working.removeRange(sm.range).trim()
                }
            }
        }

        // 7. Priority Episode & Season Extraction Cascade
        // 7a. Explicit SxxExx (e.g., S04E28, S01E01-E02, S2E05v2, or leading "S1 E12 Goblin Slayer")
        sxxExxRegex.find(working)?.let { m ->
            season = m.groupValues[1].toIntOrNull()
            episode = m.groupValues[2].toIntOrNull()
            episodeEnd = m.groupValues[3].toIntOrNull()
            episodeDecimal = m.groupValues[4].takeIf { it.isNotEmpty() }
            episodeVersion = m.groupValues[5].toIntOrNull()
            episodeFromHighConfidence = true
            tokens += ParsedToken(TokenType.SEASON, "S${m.groupValues[1]}", "S${season?.toString()?.padStart(2, '0')}")
            tokens += ParsedToken(TokenType.EPISODE, m.value, formatTokenEp(episode, episodeEnd, episodeDecimal))
            episodeVersion?.let { tokens += ParsedToken(TokenType.VERSION, "v$it", "v$it") }
            val before = working.substring(0, m.range.first).trim()
            val after = working.substring(m.range.last + 1).trim()
            working = if (before.length <= 2 && after.length >= 2) after else before
        }

        // 7b. 1x05 format
        if (episode == null) {
            xFormatRegex.find(working)?.let { m ->
                season = m.groupValues[1].toIntOrNull()
                episode = m.groupValues[2].toIntOrNull()
                episodeVersion = m.groupValues[3].toIntOrNull()
                episodeFromHighConfidence = true
                tokens += ParsedToken(TokenType.SEASON, m.groupValues[1], "S${season?.toString()?.padStart(2, '0')}")
                tokens += ParsedToken(TokenType.EPISODE, m.value, episode.toString())
                val before = working.substring(0, m.range.first).trim()
                val after = working.substring(m.range.last + 1).trim()
                working = if (before.length <= 2 && after.length >= 2) after else before
            }
        }

        // 7c. Explicit Season X / Xnd Season / S2 (extract BEFORE episode so "S02 - 03" parses cleanly)
        if (season == null) {
            explicitSeasonRegex.find(working)?.let { sm ->
                val sNum = sm.groupValues[1].ifEmpty { sm.groupValues[2] }.ifEmpty { sm.groupValues[3] }.toIntOrNull()
                if (sNum != null && sNum in 1..30) {
                    season = sNum
                    tokens += ParsedToken(TokenType.SEASON, sm.value, "S${sNum.toString().padStart(2, '0')}")
                    working = working.replaceRange(sm.range, " ").replace(Regex("""\s+"""), " ").trim()
                }
            }
        }

        // 7d. Part / Cour marker
        partCourRegex.find(working)?.let { pm ->
            val pNum = pm.groupValues[1].toIntOrNull()
            if (pNum != null && pNum in 1..10) {
                part = pNum
                tokens += ParsedToken(TokenType.PART, pm.value, "Part $pNum")
                working = working.replaceRange(pm.range, " ").replace(Regex("""\s+"""), " ").trim()
            }
        }

        // 7e. Explicit Episode / Ep / E11 / leading [E07] / #12
        if (episode == null && mediaKind != MediaKind.MOVIE) {
            val epWord = explicitEpisodeWordRegex.find(working)
            if (epWord != null) {
                val before = working.substring(0, epWord.range.first).trim()
                val after = working.substring(epWord.range.last + 1).trim()
                val canExtract = before.length >= 2 || (epWord.range.first <= 2 && after.length >= 2)
                val epNum = epWord.groupValues[1].toIntOrNull()
                if (canExtract && epNum != null) {
                    episode = epNum
                    episodeDecimal = epWord.groupValues[2].takeIf { it.isNotEmpty() }
                    episodeEnd = epWord.groupValues[3].toIntOrNull()
                    episodeVersion = epWord.groupValues[4].toIntOrNull()
                    episodeFromHighConfidence = true
                    tokens += ParsedToken(TokenType.EPISODE, epWord.value, formatTokenEp(episode, episodeEnd, episodeDecimal))
                    episodeVersion?.let { tokens += ParsedToken(TokenType.VERSION, "v$it", "v$it") }
                    working = if (before.length <= 2 && after.length >= 2) after else before
                }
            }
        }

        // 7e2. Apply leading numbered episode prefix ("09. Blood C", "12. Goblin Slayer 2")
        if (episode == null && mediaKind != MediaKind.MOVIE && leadingEpisode != null) {
            episode = leadingEpisode
            episodeDecimal = leadingEpisodeDec
            episodeVersion = leadingEpisodeVer
            episodeFromHighConfidence = true
            tokens += ParsedToken(TokenType.EPISODE, leadingEpisodeRaw ?: leadingEpisode.toString(), formatTokenEp(episode, null, episodeDecimal))
            episodeVersion?.let { tokens += ParsedToken(TokenType.VERSION, "v$it", "v$it") }
        }

        if (episode == null && mediaKind != MediaKind.MOVIE) {
            hashEpisodeRegex.find(working)?.let { hm ->
                episode = hm.groupValues[1].toIntOrNull()
                episodeDecimal = hm.groupValues[2].takeIf { it.isNotEmpty() }
                episodeVersion = hm.groupValues[3].toIntOrNull()
                episodeFromHighConfidence = true
                tokens += ParsedToken(TokenType.EPISODE, hm.value, formatTokenEp(episode, null, episodeDecimal))
                working = working.substring(0, hm.range.first).trim()
            }
        }

        // 7f. Classic fansub dash episode ("Title - 12", "Title - 01.5", "Title - 01-12", "Title - 17v2")
        if (episode == null && mediaKind != MediaKind.MOVIE) {
            dashEpisodeRegex.find(working)?.let { dm ->
                val epNum = dm.groupValues[1].toIntOrNull()
                if (epNum != null && epNum <= 2500) {
                    episode = epNum
                    episodeDecimal = dm.groupValues[2].takeIf { it.isNotEmpty() }
                    episodeEnd = dm.groupValues[3].toIntOrNull()
                    episodeVersion = dm.groupValues[4].toIntOrNull()
                    episodeFromHighConfidence = true
                    tokens += ParsedToken(TokenType.EPISODE, dm.value.trim(), formatTokenEp(episode, episodeEnd, episodeDecimal))
                    episodeVersion?.let { tokens += ParsedToken(TokenType.VERSION, "v$it", "v$it") }
                    working = working.substring(0, dm.range.first).trim()
                }
            }
        }

        if (episode == null && mediaKind != MediaKind.MOVIE) {
            inlineEpisodeRangeRegex.findAll(working).lastOrNull()?.let { im ->
                val epNum = im.groupValues[1].toIntOrNull()
                val prefix = working.substring(0, im.range.first).trim()
                if (epNum != null && epNum <= 2500 && prefix.length >= 2) {
                    episode = epNum
                    episodeDecimal = im.groupValues[2].takeIf { it.isNotEmpty() }
                    episodeEnd = im.groupValues[3].toIntOrNull()
                    episodeVersion = im.groupValues[4].toIntOrNull()
                    episodeFromHighConfidence = true
                    tokens += ParsedToken(TokenType.EPISODE, im.value.trim(), formatTokenEp(episode, episodeEnd, episodeDecimal))
                    working = prefix
                }
            }
        }

        // 7g. Fallback trailing number (with numeric-title protection for "86", "Mob Psycho 100", "Steins;Gate 0", etc.)
        if (episode == null && mediaKind != MediaKind.MOVIE) {
            val midMatch = midStandaloneNumRegex.findAll(working).lastOrNull()
            val trailMatch = midMatch ?: trailingEpisodeRegex.find(working)
            if (trailMatch != null && !isProtectedNumericTitle(working)) {
                val epNum = trailMatch.groupValues[1].toIntOrNull()
                val prefix = working.substring(0, trailMatch.range.first).trim()
                // Guard: avoid stealing "0" from "Steins;Gate 0" or "8" from "Kaiju No 8"
                val safePrefix = cleanTitlePunctuation(prefix)
                if (epNum != null && epNum <= 2500 && safePrefix.length >= 2 && !isTrailingProtectedNumber(safePrefix, epNum)) {
                    episode = epNum
                    episodeDecimal = trailMatch.groupValues[2].takeIf { it.isNotEmpty() }
                    episodeVersion = trailMatch.groupValues[3].toIntOrNull()
                    tokens += ParsedToken(TokenType.EPISODE, trailMatch.value.trim(), formatTokenEp(episode, null, episodeDecimal))
                    episodeVersion?.let { tokens += ParsedToken(TokenType.VERSION, "v$it", "v$it") }
                    working = prefix
                }
            }
        }

        // Check trailing Roman numeral season marker (e.g., "Kaguya-sama II", "Overlord IV")
        if (season == null) {
            trailingRomanRegex.findAll(working).lastOrNull()?.let { rm ->
                val roman = rm.groupValues[1]
                val sNum = romanToInt[roman]
                val prefix = working.substring(0, rm.range.first).trim()
                if (sNum != null && prefix.length >= 3) {
                    season = sNum
                    tokens += ParsedToken(TokenType.SEASON, roman, "S${sNum.toString().padStart(2, '0')}")
                    working = working.removeRange(rm.range).trim()
                }
            }
        }

        // Check trailing bare season number when episode was already extracted cleanly (e.g. "12. Goblin Slayer 2 [T4TSA.cc]")
        if (season == null && episodeFromHighConfidence && mediaKind == MediaKind.EPISODE && !isProtectedNumericTitle(working)) {
            trailingBareSeasonRegex.find(working)?.let { sm ->
                val sNum = sm.groupValues[1].toIntOrNull()
                val prefix = cleanTitlePunctuation(working.substring(0, sm.range.first))
                val lastWord = prefix.substringAfterLast(' ').lowercase(Locale.ROOT)
                val isCounterWord = lastWord in setOf("no", "no.", "vol", "vol.", "part", "cour", "act", "chapter", "ep", "episode", "type", "unit", "room", "grade", "level", "phase", "ver")
                if (sNum != null && prefix.length >= 3 && !isCounterWord && !isTrailingProtectedNumber(prefix, sNum)) {
                    season = sNum
                    tokens += ParsedToken(TokenType.SEASON, sNum.toString(), "S${sNum.toString().padStart(2, '0')}")
                    working = prefix
                }
            }
        }

        // Check known arc subtitles for season inference (e.g. "Entertainment District Arc" -> S02)
        val rawBeforeArcCleanup = cleanTitlePunctuation(working)
        val normalizedTitleForArc = rawBeforeArcCleanup
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
        if (season == null) {
            for ((arcKey, arcSeason) in AnimeAliasDictionary.knownArcSeasons) {
                val normalizedArcKey = arcKey.lowercase(Locale.ROOT).replace(Regex("""[^a-z0-9]+"""), " ").trim()
                if (normalizedArcKey.isNotEmpty() && normalizedTitleForArc.contains(normalizedArcKey)) {
                    season = arcSeason
                    tokens += ParsedToken(TokenType.SEASON, "arc:$arcKey", "S${arcSeason.toString().padStart(2, '0')}")
                    break
                }
            }
        }

        // Strip trailing arc segment after " - " when the base series is well-known (e.g. "Demon Slayer - Entertainment District Arc")
        var candidateTitle = rawBeforeArcCleanup
        if (candidateTitle.contains(" - ")) {
            val basePart = candidateTitle.substringBeforeLast(" - ").trim()
            val tailPart = candidateTitle.substringAfterLast(" - ").trim().lowercase(Locale.ROOT)
            if (basePart.length >= 3 && (tailPart.endsWith("arc") || tailPart.endsWith("hen") || tailPart.contains("season"))) {
                candidateTitle = basePart
            }
        }
        candidateTitle = normalizeTitleCasing(candidateTitle)

        // If no episode and we have a year + BluRay/movie cues, classify as Movie
        if (episode == null && mediaKind == MediaKind.EPISODE && year != null &&
            (source?.contains("BluRay", true) == true || flags.any { it.equals("IMAX", true) })
        ) {
            mediaKind = MediaKind.MOVIE
            tokens += ParsedToken(TokenType.MEDIA_KIND, year.toString(), "Movie")
        }

        // Resolve via user aliases -> existing library folders -> built-in aliases
        val resolved = AnimeAliasDictionary.resolve(
            candidateTitle = candidateTitle,
            userAliases = userAliases,
            existingFolders = existingFolders
        )

        // Translate Japanese romaji terms (e.g., "isekai" -> "Another World") when not already mapped
        var finalTitle = resolved.title.ifBlank { stemOriginal.take(40) }
        var finalMatchSource = resolved.matchSource
        var translatedFrom: String? = null
        var translatedTerms: List<Pair<String, String>> = emptyList()
        if (translateFolderNames && resolved.matchSource == MatchSource.PARSED) {
            val tr = AnimeTitleTranslator.translate(finalTitle)
            if (tr.wasTranslated) {
                translatedFrom = finalTitle
                translatedTerms = tr.replacements
                // Check if translated title already matches an existing library folder
                val existingTranslated = AnimeAliasDictionary.resolve(
                    candidateTitle = tr.title,
                    userAliases = userAliases,
                    existingFolders = existingFolders
                )
                if (existingTranslated.matchSource == MatchSource.EXISTING_FOLDER ||
                    existingTranslated.matchSource == MatchSource.USER_ALIAS
                ) {
                    finalTitle = existingTranslated.title
                    finalMatchSource = existingTranslated.matchSource
                } else {
                    finalTitle = tr.title
                    finalMatchSource = MatchSource.TRANSLATED
                }
                tr.replacements.forEach { (src, dst) ->
                    tokens += ParsedToken(TokenType.TRANSLATED, src, "$src → $dst")
                }
            }
        }

        // Default missing season to Season 1 for episodic anime
        val explicitSeasonFound = season != null
        val seasonDefaulted = if (season == null && (mediaKind == MediaKind.EPISODE || mediaKind == MediaKind.ONA)) {
            season = 1
            tokens += ParsedToken(TokenType.SEASON, "default", "S01")
            true
        } else {
            false
        }

        tokens.add(0, ParsedToken(TokenType.TITLE, rawBeforeArcCleanup.ifBlank { finalTitle }, finalTitle))
        if (extension.isNotBlank()) {
            tokens += ParsedToken(TokenType.EXTENSION, ".$extension", extension.uppercase(Locale.ROOT))
        }

        // Compute transparent confidence score (0..100)
        var score = 40
        if (finalTitle.length >= 3 && !finalTitle.all { it.isDigit() }) score += 16
        if (episodeFromHighConfidence || mediaKind == MediaKind.MOVIE) score += 22
        else if (episode != null) score += 12
        if (explicitSeasonFound) score += 6
        if (releaseGroup != null) score += 5
        if (resolution != null || source != null || codec != null) score += 5
        if (crcHash != null) score += 4
        score += resolved.boostConfidence

        // Penalize ambiguous / incomplete parses
        if (episode == null && mediaKind == MediaKind.EPISODE) score -= 22
        if (finalTitle.length <= 2 && finalTitle != "86") score -= 18
        if (category == FileCategory.SUBTITLE && episode == null && mediaKind == MediaKind.EPISODE) score -= 10
        val clampedScore = score.coerceIn(12, 99)

        val confidenceLevel = when {
            clampedScore >= 78 -> ConfidenceLevel.HIGH
            clampedScore >= 52 -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.LOW
        }

        return ParsedAnimeFile(
            originalFilename = trimmed,
            extension = extension,
            category = category,
            releaseGroup = releaseGroup,
            rawTitle = rawBeforeArcCleanup.ifBlank { finalTitle },
            seriesTitle = finalTitle,
            translatedFrom = translatedFrom,
            translatedTerms = translatedTerms,
            season = season,
            seasonDefaulted = seasonDefaulted,
            part = part,
            episode = episode,
            episodeEnd = episodeEnd,
            episodeDecimal = episodeDecimal,
            episodeVersion = episodeVersion,
            mediaKind = mediaKind,
            resolution = resolution,
            source = source,
            codec = codec,
            bitDepth = bitDepth,
            audio = audio,
            subtitleLanguage = subtitleLang,
            year = year,
            crcHash = crcHash,
            flags = flags.distinct(),
            confidenceScore = clampedScore,
            confidenceLevel = confidenceLevel,
            matchSource = finalMatchSource,
            tokens = tokens.distinctBy { "${it.type}:${it.value}" }
        )
    }

    private fun ignoredResult(filename: String, ext: String, raw: String, reason: String) =
        ParsedAnimeFile(
            originalFilename = filename,
            extension = ext,
            category = FileCategory.IGNORED,
            rawTitle = raw,
            seriesTitle = raw,
            mediaKind = MediaKind.UNKNOWN,
            confidenceScore = 0,
            confidenceLevel = ConfidenceLevel.LOW,
            ignoreReason = reason
        )

    private fun cleanTitlePunctuation(raw: String): String =
        raw.replace(Regex("""[|]+"""), " ")
            .replace(Regex("""^[\s._\-–—,:;]+"""), "")
            .replace(Regex("""[\s._\-–—,:;]+$"""), "")
            .replace(Regex("""\s*[-–—]\s*[-–—]\s*"""), " - ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun normalizeTitleCasing(title: String): String {
        if (title.isBlank()) return title
        // If user has mixed case already, keep it crisp (don't flatten acronyms like SPY x FAMILY or Steins;Gate)
        val hasUpper = title.any { it.isUpperCase() }
        val hasLower = title.any { it.isLowerCase() }
        if (hasUpper && hasLower) return title
        val minorWords = setOf("of", "the", "a", "an", "in", "on", "to", "no", "wa", "ga", "ni", "de", "x", "and", "or")
        return title.split(" ").mapIndexed { idx, word ->
            if (word.isEmpty()) word
            else if (idx > 0 && word.lowercase(Locale.ROOT) in minorWords) word.lowercase(Locale.ROOT)
            else word.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
        }.joinToString(" ")
    }

    private fun isProtectedNumericTitle(raw: String): Boolean {
        val cleaned = cleanTitlePunctuation(raw).lowercase(Locale.ROOT)
        return cleaned in AnimeAliasDictionary.numericProtectedTitles
    }

    private fun isTrailingProtectedNumber(prefix: String, num: Int): Boolean {
        val combined = "${prefix.lowercase(Locale.ROOT)} $num"
        return combined in AnimeAliasDictionary.numericProtectedTitles
    }

    private fun looksLikeTechOrDate(candidate: String): Boolean {
        return resolutionRegex.matches(candidate) ||
            sourceRegex.matches(candidate) ||
            codecRegex.matches(candidate) ||
            bitDepthRegex.matches(candidate) ||
            Regex("""^(19|20)\d{2}$""").matches(candidate) ||
            Regex("""^[0-9A-Fa-f]{8}$""").matches(candidate)
    }

    private fun parseMediaKind(keyword: String): MediaKind? = when (keyword.lowercase(Locale.ROOT)) {
        "ova" -> MediaKind.OVA
        "oad" -> MediaKind.OAD
        "ona" -> MediaKind.ONA
        "ncop" -> MediaKind.NCOP
        "nced" -> MediaKind.NCED
        "sp", "special" -> MediaKind.SPECIAL
        "recap" -> MediaKind.RECAP
        "pv", "trailer" -> MediaKind.TRAILER
        "movie", "film" -> MediaKind.MOVIE
        else -> null
    }

    private fun normalizeResolution(raw: String): String = when (raw.lowercase(Locale.ROOT)) {
        "4k", "uhd", "2160p", "3840x2160" -> "2160p"
        "1920x1080", "1080p" -> "1080p"
        "1080i" -> "1080i"
        "1280x720", "720p" -> "720p"
        "848x480", "480p" -> "480p"
        else -> raw.lowercase(Locale.ROOT)
    }

    private fun normalizeSource(raw: String): String = when (raw.lowercase(Locale.ROOT)) {
        "bluray", "blu-ray", "bdremux", "bd" -> "BluRay"
        "bdrip", "brrip" -> "BDRip"
        "web-dl", "webdl" -> "WEB-DL"
        "webrip" -> "WEBRip"
        "hdtv" -> "HDTV"
        "dvdrip" -> "DVDRip"
        "dvd" -> "DVD"
        "cr", "crunchyroll" -> "CR"
        "nf", "netflix" -> "NF"
        "amzn" -> "AMZN"
        "dsnp", "disney plus", "disneyplus", "disney+" -> "DSNP"
        "bili", "bilibili" -> "Bilibili"
        "funi", "funimation" -> "Funimation"
        else -> {
            val normalized = raw.lowercase(Locale.ROOT).replace(Regex("""[\s._-]+"""), "")
            if (normalized == "disneyplus") "DSNP" else raw.uppercase(Locale.ROOT)
        }
    }

    private fun normalizeCodec(raw: String): String = when (raw.lowercase(Locale.ROOT)) {
        "hevc", "x265", "h265", "h.265" -> "HEVC"
        "avc", "x264", "h264", "h.264" -> "x264"
        "av1" -> "AV1"
        "vp9" -> "VP9"
        else -> raw.uppercase(Locale.ROOT)
    }

    private fun normalizeBitDepth(raw: String): String = when (raw.lowercase(Locale.ROOT)) {
        "10bit", "10-bit", "hi10p", "hi10" -> "10-bit"
        "8bit", "8-bit" -> "8-bit"
        "12bit", "12-bit" -> "12-bit"
        "hdr10+", "hdr10", "hdr" -> raw.uppercase(Locale.ROOT)
        "dv", "dolby vision", "dolby.vision" -> "DV"
        else -> raw
    }

    private fun normalizeAudio(raw: String): String = when {
        raw.contains("dual", true) -> "Dual-Audio"
        raw.contains("multi", true) -> "Multi-Audio"
        else -> raw.uppercase(Locale.ROOT).replace(" ", "")
    }

    private fun normalizeFlag(raw: String): String = when {
        raw.contains("multiple", true) || raw.contains("multi", true) -> "Multi-Sub"
        raw.contains("eng", true) -> "Eng-Sub"
        raw.equals("end", true) || raw.equals("fin", true) || raw.equals("final", true) -> "END"
        raw.equals("v2", true) || raw.equals("v3", true) -> raw.lowercase(Locale.ROOT)
        else -> raw.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

    private fun formatTokenEp(ep: Int?, end: Int?, decimal: String?): String = buildString {
        if (ep != null) {
            append(ParsedAnimeFile.padEpisode(ep))
            if (!decimal.isNullOrBlank()) append(".$decimal")
            if (end != null) append("–${ParsedAnimeFile.padEpisode(end)}")
        }
    }

    /** Strips filesystem-illegal characters for FAT32/exFAT/SAF folder names. */
    fun sanitizePathSegment(name: String): String =
        name.replace(Regex("""[\\/:*?"<>|]"""), " - ")
            .replace(Regex("""\s+-\s+-\s+"""), " - ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimEnd('.')
            .ifBlank { "Unsorted" }

    fun sanitizeFileName(name: String): String =
        name.replace(Regex("""[\\/:*?"<>|]"""), "-")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
