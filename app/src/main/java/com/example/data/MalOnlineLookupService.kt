package com.example.data

import com.example.parser.AnimeAliasDictionary
import com.example.parser.MediaKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException
import kotlin.math.max

data class MalLookupResult(
    val malId: Int,
    val titleRomaji: String,
    val titleEnglish: String?,
    val rootTitle: String? = null,
    val seasonNumber: Int? = null,
    val imageUrl: String?,
    val type: String?,
    val episodes: Int?,
    val score: Double?,
    val sourceProvider: String = "MyAnimeList",
    val fromCache: Boolean = false
) {
    /** Official English title when available, otherwise clean romaji title. */
    val preferredTitle: String
        get() = titleEnglish?.takeIf { it.isNotBlank() } ?: titleRomaji

    /** Clean franchise folder title (uses root series title for numbered sequels like "Season 2"). */
    val preferredFolderTitle: String
        get() {
            val base = rootTitle?.takeIf { it.isNotBlank() }
            if (base != null && (seasonNumber ?: 1) > 1 && isSequelSeasonTitle(preferredTitle)) {
                return base
            }
            return preferredTitle
        }

    val resolvedMediaKind: MediaKind?
        get() = MalOnlineLookupService.mapFormatToMediaKind(type)
}

private fun isSequelSeasonTitle(title: String): Boolean {
    val lower = title.lowercase(Locale.ROOT)
    return lower.contains("season") ||
        Regex("""\b\d+(?:st|nd|rd|th)\b""").containsMatchIn(lower) ||
        Regex("""\b(?:part|cour)\s*\d+\b""").containsMatchIn(lower) ||
        Regex("""\b(?:ii|iii|iv|v|vi|s\d{1,2})\b""").containsMatchIn(lower) ||
        title.contains(":") ||
        title.contains(" - ")
}

sealed class MalLookupOutcome {
    data class Found(val result: MalLookupResult) : MalLookupOutcome()
    data object NotFound : MalLookupOutcome()
    data class Error(val message: String) : MalLookupOutcome()
}

/**
 * Multi-provider online anime lookup service linking directly to MyAnimeList metadata:
 * 1. AniList GraphQL (fast global CDN, returns MAL idMal, format OVA/ONA/TV/Movie, cover art,
 *    and walks prequel relations to compute exact season numbers + root franchise folder name).
 * 2. Jikan v4 (direct MyAnimeList REST API fallback with /relations prequel season lookup).
 * 3. Kitsu JSON API (final fallback if AniList and Jikan are blocked/unreachable on mobile networks).
 */
class MalOnlineLookupService(
    private val cacheDao: MalCacheDao
) {
    private val jikanMutex = Mutex()
    private var lastJikanMs = 0L

    private val aniListNodeCache = mutableMapOf<Int, AniListRelationNode?>()
    private val jikanRelationsCache = mutableMapOf<Int, JikanRelationsRef?>()
    private val jikanDetailCache = mutableMapOf<Int, JikanDetailRef?>()

    private data class AniListRelationNode(
        val id: Int,
        val idMal: Int = 0,
        val format: String?,
        val titleRomaji: String,
        val titleEnglish: String?,
        val episodes: Int? = null,
        val averageScore: Double? = null,
        val imageUrl: String? = null,
        val prequelId: Int? = null,
        val sequelId: Int? = null
    )

    private data class JikanPrequelRef(
        val malId: Int,
        val name: String
    )

    private data class JikanRelationsRef(
        val prequel: JikanPrequelRef?,
        val sequel: JikanPrequelRef?
    )

    private data class JikanDetailRef(
        val malId: Int,
        val titleRomaji: String,
        val titleEnglish: String?,
        val rawType: String?,
        val episodes: Int?,
        val score: Double?,
        val imageUrl: String?
    )

    companion object {
        private const val HIT_TTL_MS = 30L * 24 * 60 * 60 * 1000L
        private const val MISS_TTL_MS = 24L * 60 * 60 * 1000L
        private const val JIKAN_MIN_INTERVAL_MS = 450L
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 12_000
        private const val MIN_MATCH_SCORE = 0.40
        private const val MAX_PREQUEL_HOPS = 8
        private const val MAX_SEQUEL_HOPS = 6

        private val ANILIST_SEARCH_QUERY = """
            query (${'$'}search: String) {
              Page(page: 1, perPage: 8) {
                media(search: ${'$'}search, type: ANIME, sort: [SEARCH_MATCH, POPULARITY_DESC]) {
                  id
                  idMal
                  title { romaji english }
                  synonyms
                  format
                  episodes
                  averageScore
                  coverImage { extraLarge large }
                  relations {
                    edges {
                      relationType
                      node {
                        id
                        idMal
                        format
                        episodes
                        averageScore
                        coverImage { extraLarge large }
                        title { romaji english }
                      }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        private val ANILIST_NODE_QUERY = """
            query (${'$'}id: Int) {
              Media(id: ${'$'}id, type: ANIME) {
                id
                idMal
                format
                episodes
                averageScore
                coverImage { extraLarge large }
                title { romaji english }
                relations {
                  edges {
                    relationType
                    node {
                      id
                      idMal
                      format
                      episodes
                      averageScore
                      coverImage { extraLarge large }
                      title { romaji english }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        fun mapFormatToMediaKind(rawType: String?): MediaKind? {
            return when (rawType?.trim()?.uppercase(Locale.ROOT)) {
                "TV", "TV_SHORT" -> MediaKind.EPISODE
                "MOVIE" -> MediaKind.MOVIE
                "OVA" -> MediaKind.OVA
                "OAD" -> MediaKind.OAD
                "ONA" -> MediaKind.ONA
                "SPECIAL", "TV_SPECIAL" -> MediaKind.SPECIAL
                else -> null
            }
        }

        fun normalizeDisplayType(rawType: String?): String? {
            return when (rawType?.trim()?.uppercase(Locale.ROOT)) {
                "TV" -> "TV"
                "TV_SHORT" -> "TV Short"
                "MOVIE" -> "Movie"
                "OVA" -> "OVA"
                "OAD" -> "OAD"
                "ONA" -> "ONA"
                "SPECIAL", "TV_SPECIAL" -> "Special"
                "MUSIC" -> "Music"
                else -> rawType?.takeIf { it.isNotBlank() }
            }
        }

        fun extractSeasonFromTitle(title: String?): Int? {
            if (title.isNullOrBlank()) return null
            val patterns = listOf(
                Regex("""\bSeason\s+(\d{1,2})\b""", RegexOption.IGNORE_CASE),
                Regex("""\b(\d{1,2})(?:st|nd|rd|th)\s+Season\b""", RegexOption.IGNORE_CASE),
                Regex("""\bS(\d{1,2})\b""", RegexOption.IGNORE_CASE),
                Regex("""\b(?:Final\s+Season\s+)?Part\s+(\d{1,2})\b""", RegexOption.IGNORE_CASE)
            )
            patterns.forEachIndexed { idx, rx ->
                val m = rx.find(title)
                if (m != null) {
                    val num = m.groupValues[1].toIntOrNull()
                    if (num != null && num in 1..30) {
                        // Don't treat "Part 2" alone as Season 2 unless it's clearly the only marker
                        if (idx == 3 && !title.contains("Season", true)) {
                            return num
                        }
                        if (idx < 3) return num
                    }
                }
            }
            val romanMap = mapOf("II" to 2, "III" to 3, "IV" to 4, "V" to 5, "VI" to 6)
            Regex("""(?:^|[\s:–—-])(II|III|IV|V|VI)(?:$|[\s:–—-])""").findAll(title).lastOrNull()?.let { rm ->
                return romanMap[rm.groupValues[1]]
            }
            return null
        }

        fun buildCacheKey(
            rawQuery: String,
            explicitSeason: Int?,
            part: Int?,
            preferredKind: MediaKind,
            kindExplicit: Boolean
        ): String {
            val base = AnimeAliasDictionary.normalizeKey(rawQuery)
            val suffix = buildString {
                if (explicitSeason != null && explicitSeason > 1) append("_s$explicitSeason")
                if (part != null && part > 1) append("_p$part")
                if (kindExplicit && preferredKind != MediaKind.EPISODE) append("_${preferredKind.name.lowercase(Locale.ROOT)}")
            }
            return base + suffix
        }
    }

    suspend fun lookup(
        rawQuery: String,
        preferredKind: MediaKind = MediaKind.EPISODE,
        explicitSeason: Int? = null,
        part: Int? = null,
        episodeNumber: Int? = null,
        kindExplicit: Boolean = false,
        forceRefresh: Boolean = false
    ): MalLookupOutcome = withContext(Dispatchers.IO) {
        val cleanQuery = rawQuery
            .replace(Regex("""\s*[-–—]\s*"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val baseCacheKey = buildCacheKey(cleanQuery, explicitSeason, part, preferredKind, kindExplicit)
        if (AnimeAliasDictionary.normalizeKey(cleanQuery).length < 2) {
            return@withContext MalLookupOutcome.NotFound
        }

        val now = System.currentTimeMillis()
        var overflowCacheKey: String? = null
        if (!forceRefresh) {
            // Check episode-specific overflow cache first when episodeNumber is known
            val epSpecific = if (episodeNumber != null && episodeNumber > 0) {
                runCatching { cacheDao.getByKey("${baseCacheKey}_ep$episodeNumber") }.getOrNull()
            } else {
                null
            }
            if (epSpecific != null && !epSpecific.notFound && (now - epSpecific.updatedAt) < HIT_TTL_MS && !epSpecific.titleRomaji.isNullOrBlank()) {
                return@withContext MalLookupOutcome.Found(
                    MalLookupResult(
                        malId = epSpecific.malId ?: 0,
                        titleRomaji = epSpecific.titleRomaji,
                        titleEnglish = epSpecific.titleEnglish,
                        rootTitle = epSpecific.rootTitle,
                        seasonNumber = epSpecific.seasonNumber,
                        imageUrl = epSpecific.imageUrl,
                        type = epSpecific.type,
                        episodes = epSpecific.episodes,
                        score = epSpecific.score,
                        sourceProvider = epSpecific.sourceProvider ?: "MyAnimeList",
                        fromCache = true
                    )
                )
            }

            val cached = runCatching { cacheDao.getByKey(baseCacheKey) }.getOrNull()
            if (cached != null) {
                val age = now - cached.updatedAt
                val cachedKind = mapFormatToMediaKind(cached.type)
                val overflowsCachedEpisodes = episodeNumber != null &&
                    cached.episodes != null &&
                    cached.episodes > 0 &&
                    episodeNumber > cached.episodes &&
                    cachedKind in setOf(MediaKind.EPISODE, MediaKind.ONA) &&
                    !kindExplicit
                if (overflowsCachedEpisodes) {
                    overflowCacheKey = "${baseCacheKey}_ep$episodeNumber"
                } else if (!cached.notFound && age < HIT_TTL_MS && !cached.titleRomaji.isNullOrBlank()) {
                    return@withContext MalLookupOutcome.Found(
                        MalLookupResult(
                            malId = cached.malId ?: 0,
                            titleRomaji = cached.titleRomaji,
                            titleEnglish = cached.titleEnglish,
                            rootTitle = cached.rootTitle,
                            seasonNumber = cached.seasonNumber,
                            imageUrl = cached.imageUrl,
                            type = cached.type,
                            episodes = cached.episodes,
                            score = cached.score,
                            sourceProvider = cached.sourceProvider ?: "MyAnimeList",
                            fromCache = true
                        )
                    )
                } else if (cached.notFound && age < MISS_TTL_MS) {
                    return@withContext MalLookupOutcome.NotFound
                }
            }
        }

        val searchQueries = buildQueryVariants(cleanQuery, explicitSeason, part, preferredKind, kindExplicit)
        val errors = mutableListOf<String>()

        // Provider 1: AniList GraphQL (fast, links to MAL via idMal, walks prequel + sequel chains)
        var anyProviderResponded = false
        for (q in searchQueries) {
            when (val res = queryAniList(q, explicitSeason, part, episodeNumber, preferredKind, kindExplicit)) {
                is MalLookupOutcome.Found -> {
                    val targetKey = if (overflowCacheKey != null || (episodeNumber != null && res.result.episodes != null && res.result.seasonNumber != null && isOverflowMatch(episodeNumber, res.result))) {
                        overflowCacheKey ?: "${baseCacheKey}_ep$episodeNumber"
                    } else {
                        baseCacheKey
                    }
                    saveToCache(targetKey, res.result, now, isOverflow = targetKey != baseCacheKey)
                    return@withContext res
                }
                is MalLookupOutcome.NotFound -> anyProviderResponded = true
                is MalLookupOutcome.Error -> {
                    errors += "AniList: ${res.message}"
                    break
                }
            }
        }

        // Provider 2: Jikan v4 (direct MyAnimeList REST API)
        for (q in searchQueries) {
            when (val res = queryJikan(q, explicitSeason, part, episodeNumber, preferredKind, kindExplicit)) {
                is MalLookupOutcome.Found -> {
                    val targetKey = overflowCacheKey ?: if (episodeNumber != null && isOverflowMatch(episodeNumber, res.result)) {
                        "${baseCacheKey}_ep$episodeNumber"
                    } else {
                        baseCacheKey
                    }
                    saveToCache(targetKey, res.result, now, isOverflow = targetKey != baseCacheKey)
                    return@withContext res
                }
                is MalLookupOutcome.NotFound -> anyProviderResponded = true
                is MalLookupOutcome.Error -> {
                    errors += "MAL/Jikan: ${res.message}"
                    break
                }
            }
        }

        // Provider 3: Kitsu API (final resilient fallback)
        for (q in searchQueries) {
            when (val res = queryKitsu(q, explicitSeason, part, preferredKind, kindExplicit)) {
                is MalLookupOutcome.Found -> {
                    saveToCache(baseCacheKey, res.result, now, isOverflow = false)
                    return@withContext res
                }
                is MalLookupOutcome.NotFound -> anyProviderResponded = true
                is MalLookupOutcome.Error -> {
                    errors += "Kitsu: ${res.message}"
                    break
                }
            }
        }

        if (anyProviderResponded) {
            runCatching { cacheDao.upsert(MalCacheEntity(queryKey = baseCacheKey, notFound = true, updatedAt = now)) }
            return@withContext MalLookupOutcome.NotFound
        }

        val summary = errors.firstOrNull() ?: "Unable to reach anime database"
        MalLookupOutcome.Error(summary)
    }

    private fun isOverflowMatch(episodeNumber: Int, result: MalLookupResult): Boolean {
        val kind = result.resolvedMediaKind
        return (kind == MediaKind.EPISODE || kind == MediaKind.ONA) &&
            result.episodes != null && result.episodes > 0 && episodeNumber > result.episodes
    }

    private fun buildQueryVariants(
        cleanQuery: String,
        explicitSeason: Int?,
        part: Int?,
        preferredKind: MediaKind,
        kindExplicit: Boolean
    ): List<String> {
        val out = linkedSetOf<String>()
        val lower = cleanQuery.lowercase(Locale.ROOT)
        if (explicitSeason != null && explicitSeason > 1 && !lower.contains("season") && !Regex("""\bs\d{1,2}\b""").containsMatchIn(lower)) {
            out += "$cleanQuery Season $explicitSeason"
        }
        if (part != null && part > 1 && !lower.contains("part")) {
            out += "$cleanQuery Part $part"
        }
        if (kindExplicit && preferredKind in setOf(MediaKind.OVA, MediaKind.OAD, MediaKind.ONA, MediaKind.MOVIE, MediaKind.SPECIAL)) {
            if (!lower.contains(preferredKind.name.lowercase(Locale.ROOT))) {
                out += "$cleanQuery ${preferredKind.displayLabel}"
            }
        }
        out += cleanQuery
        return out.toList()
    }

    private suspend fun saveToCache(cacheKey: String, best: MalLookupResult, now: Long, isOverflow: Boolean) {
        val entity = MalCacheEntity(
            queryKey = cacheKey,
            malId = best.malId,
            titleRomaji = best.titleRomaji,
            titleEnglish = best.titleEnglish,
            rootTitle = best.rootTitle,
            seasonNumber = best.seasonNumber,
            imageUrl = best.imageUrl,
            type = best.type,
            episodes = best.episodes,
            score = best.score,
            sourceProvider = best.sourceProvider,
            notFound = false,
            updatedAt = now
        )
        runCatching {
            cacheDao.upsert(entity)
            if (isOverflow) return@runCatching
            // Cache base normalized titles too so Library cards show posters offline
            if ((best.seasonNumber ?: 1) <= 1) {
                best.titleEnglish?.let { eng ->
                    val ek = AnimeAliasDictionary.normalizeKey(eng)
                    if (ek.length >= 2 && ek != cacheKey) {
                        cacheDao.upsert(entity.copy(queryKey = ek))
                    }
                }
                val rk = AnimeAliasDictionary.normalizeKey(best.titleRomaji)
                if (rk.length >= 2 && rk != cacheKey) {
                    cacheDao.upsert(entity.copy(queryKey = rk))
                }
            } else {
                best.rootTitle?.let { rt ->
                    val rtk = AnimeAliasDictionary.normalizeKey(rt)
                    if (rtk.length >= 2 && cacheDao.getByKey(rtk) == null) {
                        cacheDao.upsert(entity.copy(queryKey = rtk))
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Provider 1: AniList GraphQL (fast, global CDN, idMal + prequel/sequel chain)
    // -------------------------------------------------------------------------
    private fun queryAniList(
        query: String,
        explicitSeason: Int?,
        part: Int?,
        episodeNumber: Int?,
        preferredKind: MediaKind,
        kindExplicit: Boolean
    ): MalLookupOutcome {
        var conn: HttpURLConnection? = null
        try {
            val payloadBytes = JSONObject().apply {
                put("query", ANILIST_SEARCH_QUERY)
                put("variables", JSONObject().put("search", query))
            }.toString().toByteArray(Charsets.UTF_8)

            conn = (URL("https://graphql.anilist.co").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setFixedLengthStreamingMode(payloadBytes.size)
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "AnimeSort-Android/2.0")
            }
            conn.outputStream.use { os ->
                os.write(payloadBytes)
                os.flush()
            }

            val code = conn.responseCode
            if (code == 429) return MalLookupOutcome.Error("Rate limited (HTTP 429)")
            if (code !in 200..299) return MalLookupOutcome.Error("HTTP $code")

            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val mediaArray = JSONObject(body)
                .optJSONObject("data")
                ?.optJSONObject("Page")
                ?.optJSONArray("media")
                ?: return MalLookupOutcome.NotFound

            if (mediaArray.length() == 0) return MalLookupOutcome.NotFound

            val queryKey = AnimeAliasDictionary.normalizeKey(query)
            val queryTokens = AnimeAliasDictionary.normalizeTokens(query)
            var bestObj: JSONObject? = null
            var bestScore = -1.0

            for (i in 0 until mediaArray.length()) {
                val obj = mediaArray.optJSONObject(i) ?: continue
                val titleObj = obj.optJSONObject("title") ?: continue
                val romaji = titleObj.optString("romaji").trim()
                if (romaji.isEmpty()) continue
                val english = titleObj.optString("english")
                    .takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?.trim()
                val rawFormat = obj.optString("format").takeIf { it.isNotBlank() && !it.equals("null", true) }
                val syns = obj.optJSONArray("synonyms")
                val titlesToCheck = buildList {
                    add(romaji)
                    english?.let { add(it) }
                    if (syns != null) {
                        for (j in 0 until syns.length()) {
                            syns.optString(j).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
                val sim = computeBestSimilarity(queryKey, queryTokens, titlesToCheck)
                val score = sim +
                    typeBonus(mapFormatToMediaKind(rawFormat), preferredKind, kindExplicit) +
                    seasonHintBonus(english ?: romaji, romaji, explicitSeason, part) +
                    ((mediaArray.length() - i) * 0.015)

                if (sim >= MIN_MATCH_SCORE && score > bestScore) {
                    bestScore = score
                    bestObj = obj
                }
            }

            val winner = bestObj ?: return MalLookupOutcome.NotFound
            val id = winner.optInt("id", 0)
            val idMal = if (winner.isNull("idMal")) 0 else winner.optInt("idMal", 0)
            val titleObj = winner.optJSONObject("title") ?: return MalLookupOutcome.NotFound
            val romaji = titleObj.optString("romaji").trim()
            val english = titleObj.optString("english")
                .takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?.trim()
            val rawFormat = winner.optString("format").takeIf { it.isNotBlank() && !it.equals("null", true) }
            val displayType = normalizeDisplayType(rawFormat)
            val episodes = if (winner.isNull("episodes")) null else winner.optInt("episodes")
            val avgScore = if (winner.isNull("averageScore")) null else winner.optDouble("averageScore") / 10.0
            val imageUrl = winner.optJSONObject("coverImage")?.let { img ->
                img.optString("extraLarge").takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?: img.optString("large").takeIf { it.isNotBlank() && !it.equals("null", true) }
            }

            val winnerRelations = winner.optJSONObject("relations")
            val baseKind = mapFormatToMediaKind(rawFormat)

            // Walk PREQUEL chain (if TV/ONA) to determine exact franchise season number + root title
            val firstPrequel = extractAniListRelation(winnerRelations, "PREQUEL")
            val (chainSeason, rootTitle) = if (
                firstPrequel != null &&
                baseKind in setOf(MediaKind.EPISODE, MediaKind.ONA)
            ) {
                walkAniListPrequels(firstPrequel, baseKind)
            } else {
                1 to null
            }

            // If episode exceeds this entry's episode count (e.g. TYBW ep 45 vs Part 1's 13 eps), walk SEQUEL edges
            val titleSeason = extractSeasonFromTitle(english) ?: extractSeasonFromTitle(romaji)
            val baseResolvedSeason = when {
                baseKind in setOf(MediaKind.MOVIE, MediaKind.OVA, MediaKind.OAD, MediaKind.SPECIAL) -> null
                titleSeason != null && chainSeason > 1 -> max(chainSeason, titleSeason)
                chainSeason > 1 -> chainSeason
                titleSeason != null -> titleSeason
                else -> 1
            }

            var finalId = id
            var finalIdMal = idMal
            var finalRomaji = romaji
            var finalEnglish = english
            var finalRawFormat = rawFormat
            var finalEpisodes = episodes
            var finalScore = avgScore
            var finalImageUrl = imageUrl
            var finalSeason = baseResolvedSeason

            if (
                episodeNumber != null &&
                episodes != null && episodes > 0 &&
                episodeNumber > episodes &&
                baseKind in setOf(MediaKind.EPISODE, MediaKind.ONA) &&
                !kindExplicit
            ) {
                val firstSequel = extractAniListRelation(winnerRelations, "SEQUEL")
                if (firstSequel != null) {
                    val (sequelOffset, targetNode) = walkAniListSequelsForEpisode(
                        initialEpisodes = episodes,
                        targetEpisode = episodeNumber,
                        firstSequel = firstSequel,
                        targetKind = baseKind
                    )
                    if (sequelOffset > 0 && targetNode != null) {
                        finalId = targetNode.id
                        if (targetNode.idMal > 0) finalIdMal = targetNode.idMal
                        if (targetNode.titleRomaji.isNotBlank()) finalRomaji = targetNode.titleRomaji
                        finalEnglish = targetNode.titleEnglish ?: finalEnglish
                        finalRawFormat = targetNode.format ?: finalRawFormat
                        finalEpisodes = targetNode.episodes
                        finalScore = targetNode.averageScore ?: finalScore
                        finalImageUrl = targetNode.imageUrl ?: finalImageUrl
                        finalSeason = (baseResolvedSeason ?: 1) + sequelOffset
                    }
                }
            }

            return MalLookupOutcome.Found(
                MalLookupResult(
                    malId = finalIdMal.takeIf { it > 0 } ?: finalId,
                    titleRomaji = finalRomaji,
                    titleEnglish = finalEnglish,
                    rootTitle = rootTitle ?: if ((finalSeason ?: 1) > 1 && baseKind in setOf(MediaKind.EPISODE, MediaKind.ONA)) (english ?: romaji) else null,
                    seasonNumber = finalSeason,
                    imageUrl = finalImageUrl,
                    type = normalizeDisplayType(finalRawFormat),
                    episodes = finalEpisodes,
                    score = finalScore,
                    sourceProvider = if (finalIdMal > 0) "MyAnimeList" else "AniList"
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return MalLookupOutcome.Error(describeNetworkError(e))
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractAniListRelation(relations: JSONObject?, relationType: String): AniListRelationNode? {
        val edges = relations?.optJSONArray("edges") ?: return null
        var fallback: AniListRelationNode? = null
        for (i in 0 until edges.length()) {
            val edge = edges.optJSONObject(i) ?: continue
            if (!edge.optString("relationType").equals(relationType, true)) continue
            val node = edge.optJSONObject("node") ?: continue
            val nodeId = node.optInt("id", 0)
            if (nodeId <= 0) continue
            val fmt = node.optString("format").takeIf { it.isNotBlank() && !it.equals("null", true) }
            val t = node.optJSONObject("title") ?: continue
            val cover = node.optJSONObject("coverImage")?.let { img ->
                img.optString("extraLarge").takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?: img.optString("large").takeIf { it.isNotBlank() && !it.equals("null", true) }
            }
            val candidate = AniListRelationNode(
                id = nodeId,
                idMal = if (node.isNull("idMal")) 0 else node.optInt("idMal", 0),
                format = fmt,
                titleRomaji = t.optString("romaji").trim(),
                titleEnglish = t.optString("english").takeIf { it.isNotBlank() && !it.equals("null", true) }?.trim(),
                episodes = if (node.isNull("episodes")) null else node.optInt("episodes"),
                averageScore = if (node.isNull("averageScore")) null else node.optDouble("averageScore") / 10.0,
                imageUrl = cover
            )
            if (mapFormatToMediaKind(fmt) in setOf(MediaKind.EPISODE, MediaKind.ONA)) {
                return candidate
            }
            if (fallback == null) fallback = candidate
        }
        return fallback
    }

    private fun walkAniListPrequels(
        first: AniListRelationNode,
        targetKind: MediaKind?
    ): Pair<Int, String?> {
        val visited = mutableSetOf<Int>()
        var count = 0
        var rootTitle: String? = null
        var current: AniListRelationNode? = first

        repeat(MAX_PREQUEL_HOPS) {
            val node = current ?: return@repeat
            if (!visited.add(node.id)) return@repeat
            val nodeKind = mapFormatToMediaKind(node.format)
            if (nodeKind == targetKind || nodeKind == MediaKind.EPISODE || nodeKind == MediaKind.ONA) {
                count++
                rootTitle = node.titleEnglish?.takeIf { it.isNotBlank() } ?: node.titleRomaji.takeIf { it.isNotBlank() }
            }
            val fetched = fetchAniListNode(node.id) ?: return@repeat
            val nextId = fetched.prequelId ?: return@repeat
            current = aniListNodeCache[nextId] ?: fetchAniListNode(nextId)
        }
        return (count + 1) to rootTitle
    }

    private fun walkAniListSequelsForEpisode(
        initialEpisodes: Int,
        targetEpisode: Int,
        firstSequel: AniListRelationNode,
        targetKind: MediaKind?
    ): Pair<Int, AniListRelationNode?> {
        var remaining = targetEpisode - initialEpisodes
        var offset = 0
        var lastNode: AniListRelationNode? = null
        val visited = mutableSetOf<Int>()
        var current: AniListRelationNode? = firstSequel

        repeat(MAX_SEQUEL_HOPS) {
            val node = current ?: return@repeat
            if (remaining <= 0 || !visited.add(node.id)) return@repeat
            val nodeKind = mapFormatToMediaKind(node.format)
            val isEpisodic = nodeKind == targetKind || nodeKind == MediaKind.EPISODE || nodeKind == MediaKind.ONA
            val fetched = fetchAniListNode(node.id) ?: node
            if (isEpisodic) {
                offset++
                lastNode = fetched
                val eps = fetched.episodes ?: node.episodes
                // Null/0 episodes means currently airing or upcoming part — stop here
                if (eps == null || eps <= 0) return offset to lastNode
                if (remaining <= eps) return offset to lastNode
                remaining -= eps
            }
            val nextId = fetched.sequelId ?: return offset to lastNode
            current = aniListNodeCache[nextId] ?: fetchAniListNode(nextId)
        }
        return offset to lastNode
    }

    private fun fetchAniListNode(id: Int): AniListRelationNode? {
        if (aniListNodeCache.containsKey(id)) return aniListNodeCache[id]
        var conn: HttpURLConnection? = null
        return try {
            val payloadBytes = JSONObject().apply {
                put("query", ANILIST_NODE_QUERY)
                put("variables", JSONObject().put("id", id))
            }.toString().toByteArray(Charsets.UTF_8)
            conn = (URL("https://graphql.anilist.co").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6_000
                readTimeout = 7_000
                doOutput = true
                setFixedLengthStreamingMode(payloadBytes.size)
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "AnimeSort-Android/2.0")
            }
            conn.outputStream.use { it.write(payloadBytes) }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val media = JSONObject(body).optJSONObject("data")?.optJSONObject("Media") ?: return null
            val t = media.optJSONObject("title") ?: return null
            val relations = media.optJSONObject("relations")
            val cover = media.optJSONObject("coverImage")?.let { img ->
                img.optString("extraLarge").takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?: img.optString("large").takeIf { it.isNotBlank() && !it.equals("null", true) }
            }
            val result = AniListRelationNode(
                id = media.optInt("id", id),
                idMal = if (media.isNull("idMal")) 0 else media.optInt("idMal", 0),
                format = media.optString("format").takeIf { it.isNotBlank() && !it.equals("null", true) },
                titleRomaji = t.optString("romaji").trim(),
                titleEnglish = t.optString("english").takeIf { it.isNotBlank() && !it.equals("null", true) }?.trim(),
                episodes = if (media.isNull("episodes")) null else media.optInt("episodes"),
                averageScore = if (media.isNull("averageScore")) null else media.optDouble("averageScore") / 10.0,
                imageUrl = cover,
                prequelId = extractAniListRelation(relations, "PREQUEL")?.id,
                sequelId = extractAniListRelation(relations, "SEQUEL")?.id
            )
            aniListNodeCache[id] = result
            result
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    // -------------------------------------------------------------------------
    // Provider 2: Jikan v4 (Direct MyAnimeList REST fallback)
    // -------------------------------------------------------------------------
    private suspend fun queryJikan(
        query: String,
        explicitSeason: Int?,
        part: Int?,
        episodeNumber: Int?,
        preferredKind: MediaKind,
        kindExplicit: Boolean
    ): MalLookupOutcome {
        jikanMutex.withLock {
            val elapsed = System.currentTimeMillis() - lastJikanMs
            if (elapsed < JIKAN_MIN_INTERVAL_MS) delay(JIKAN_MIN_INTERVAL_MS - elapsed)
            lastJikanMs = System.currentTimeMillis()
        }

        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrNull()
            ?: return MalLookupOutcome.NotFound
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("https://api.jikan.moe/v4/anime?q=$encoded&limit=8&sfw=true").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Mozilla/5.0 AnimeSort-Android/2.0")
            }
            val code = conn.responseCode
            if (code == 429) return MalLookupOutcome.Error("Rate limited (HTTP 429)")
            if (code !in 200..299) return MalLookupOutcome.Error("HTTP $code")

            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val data = JSONObject(body).optJSONArray("data") ?: return MalLookupOutcome.NotFound
            if (data.length() == 0) return MalLookupOutcome.NotFound

            val queryKey = AnimeAliasDictionary.normalizeKey(query)
            val queryTokens = AnimeAliasDictionary.normalizeTokens(query)
            var bestObj: JSONObject? = null
            var bestScore = -1.0

            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val romaji = obj.optString("title").trim()
                if (romaji.isEmpty()) continue
                val english = obj.optString("title_english")
                    .takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?.trim()
                val rawType = obj.optString("type").takeIf { it.isNotBlank() && !it.equals("null", true) }
                val syns = obj.optJSONArray("title_synonyms")
                val titlesToCheck = buildList {
                    add(romaji)
                    english?.let { add(it) }
                    if (syns != null) {
                        for (j in 0 until syns.length()) {
                            syns.optString(j).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
                val sim = computeBestSimilarity(queryKey, queryTokens, titlesToCheck)
                val score = sim +
                    typeBonus(mapFormatToMediaKind(rawType), preferredKind, kindExplicit) +
                    seasonHintBonus(english ?: romaji, romaji, explicitSeason, part) +
                    ((data.length() - i) * 0.015)

                if (sim >= MIN_MATCH_SCORE && score > bestScore) {
                    bestScore = score
                    bestObj = obj
                }
            }

            val winner = bestObj ?: return MalLookupOutcome.NotFound
            val malId = winner.optInt("mal_id", 0)
            val romaji = winner.optString("title").trim()
            val english = winner.optString("title_english")
                .takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?.trim()
            val rawType = winner.optString("type").takeIf { it.isNotBlank() && !it.equals("null", true) }
            val displayType = normalizeDisplayType(rawType)
            val episodes = if (winner.isNull("episodes")) null else winner.optInt("episodes")
            val score = if (winner.isNull("score")) null else winner.optDouble("score")
            val imageUrl = winner.optJSONObject("images")
                ?.optJSONObject("jpg")
                ?.let { jpg ->
                    jpg.optString("large_image_url").takeIf { it.isNotBlank() && !it.equals("null", true) }
                        ?: jpg.optString("image_url").takeIf { it.isNotBlank() && !it.equals("null", true) }
                }

            val kind = mapFormatToMediaKind(rawType)
            val (chainSeason, rootTitle) = if (malId > 0 && kind in setOf(MediaKind.EPISODE, MediaKind.ONA)) {
                walkJikanPrequels(malId)
            } else {
                1 to null
            }
            val titleSeason = extractSeasonFromTitle(english) ?: extractSeasonFromTitle(romaji)
            val baseResolvedSeason = when {
                kind in setOf(MediaKind.MOVIE, MediaKind.OVA, MediaKind.OAD, MediaKind.SPECIAL) -> null
                titleSeason != null && chainSeason > 1 -> max(chainSeason, titleSeason)
                chainSeason > 1 -> chainSeason
                titleSeason != null -> titleSeason
                else -> 1
            }

            var finalMalId = malId
            var finalRomaji = romaji
            var finalEnglish = english
            var finalRawType = rawType
            var finalEpisodes = episodes
            var finalScore = score
            var finalImageUrl = imageUrl
            var finalSeason = baseResolvedSeason

            if (
                malId > 0 &&
                episodeNumber != null &&
                episodes != null && episodes > 0 &&
                episodeNumber > episodes &&
                kind in setOf(MediaKind.EPISODE, MediaKind.ONA) &&
                !kindExplicit
            ) {
                val (sequelOffset, targetDetail) = walkJikanSequelsForEpisode(
                    startMalId = malId,
                    initialEpisodes = episodes,
                    targetEpisode = episodeNumber
                )
                if (sequelOffset > 0 && targetDetail != null) {
                    finalMalId = targetDetail.malId
                    if (targetDetail.titleRomaji.isNotBlank()) finalRomaji = targetDetail.titleRomaji
                    finalEnglish = targetDetail.titleEnglish ?: finalEnglish
                    finalRawType = targetDetail.rawType ?: finalRawType
                    finalEpisodes = targetDetail.episodes
                    finalScore = targetDetail.score ?: finalScore
                    finalImageUrl = targetDetail.imageUrl ?: finalImageUrl
                    finalSeason = (baseResolvedSeason ?: 1) + sequelOffset
                }
            }

            return MalLookupOutcome.Found(
                MalLookupResult(
                    malId = finalMalId,
                    titleRomaji = finalRomaji,
                    titleEnglish = finalEnglish,
                    rootTitle = rootTitle,
                    seasonNumber = finalSeason,
                    imageUrl = finalImageUrl,
                    type = normalizeDisplayType(finalRawType),
                    episodes = finalEpisodes,
                    score = finalScore,
                    sourceProvider = "MyAnimeList"
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return MalLookupOutcome.Error(describeNetworkError(e))
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun walkJikanPrequels(startMalId: Int): Pair<Int, String?> {
        val visited = mutableSetOf<Int>()
        var currentId = startMalId
        var count = 0
        var rootName: String? = null

        repeat(MAX_PREQUEL_HOPS) {
            if (!visited.add(currentId)) return@repeat
            val prequel = fetchJikanRelations(currentId)?.prequel ?: return@repeat
            count++
            rootName = prequel.name
            currentId = prequel.malId
        }
        return (count + 1) to rootName
    }

    private suspend fun walkJikanSequelsForEpisode(
        startMalId: Int,
        initialEpisodes: Int,
        targetEpisode: Int
    ): Pair<Int, JikanDetailRef?> {
        var remaining = targetEpisode - initialEpisodes
        var currentId = startMalId
        var offset = 0
        var lastDetail: JikanDetailRef? = null
        val visited = mutableSetOf(startMalId)

        repeat(MAX_SEQUEL_HOPS) {
            if (remaining <= 0) return@repeat
            val sequel = fetchJikanRelations(currentId)?.sequel ?: return@repeat
            if (!visited.add(sequel.malId)) return@repeat
            val detail = fetchJikanDetail(sequel.malId) ?: return@repeat
            val kind = mapFormatToMediaKind(detail.rawType)
            if (kind in setOf(MediaKind.EPISODE, MediaKind.ONA)) {
                offset++
                lastDetail = detail
                val eps = detail.episodes
                if (eps == null || eps <= 0) return offset to lastDetail
                if (remaining <= eps) return offset to lastDetail
                remaining -= eps
            }
            currentId = sequel.malId
        }
        return offset to lastDetail
    }

    private suspend fun fetchJikanRelations(malId: Int): JikanRelationsRef? {
        if (jikanRelationsCache.containsKey(malId)) return jikanRelationsCache[malId]
        jikanMutex.withLock {
            val elapsed = System.currentTimeMillis() - lastJikanMs
            if (elapsed < JIKAN_MIN_INTERVAL_MS) delay(JIKAN_MIN_INTERVAL_MS - elapsed)
            lastJikanMs = System.currentTimeMillis()
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("https://api.jikan.moe/v4/anime/$malId/relations").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Mozilla/5.0 AnimeSort-Android/2.0")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val data = JSONObject(body).optJSONArray("data") ?: return null
            var prequel: JikanPrequelRef? = null
            var sequel: JikanPrequelRef? = null
            for (i in 0 until data.length()) {
                val rel = data.optJSONObject(i) ?: continue
                val relName = rel.optString("relation")
                val isPrequel = relName.equals("Prequel", true)
                val isSequel = relName.equals("Sequel", true)
                if (!isPrequel && !isSequel) continue
                val entries = rel.optJSONArray("entry") ?: continue
                for (j in 0 until entries.length()) {
                    val e = entries.optJSONObject(j) ?: continue
                    if (e.optString("type").equals("anime", true)) {
                        val ref = JikanPrequelRef(e.optInt("mal_id", 0), e.optString("name").trim())
                        if (isPrequel && prequel == null) prequel = ref
                        if (isSequel && sequel == null) sequel = ref
                        break
                    }
                }
            }
            JikanRelationsRef(prequel, sequel).also { jikanRelationsCache[malId] = it }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun fetchJikanDetail(malId: Int): JikanDetailRef? {
        if (jikanDetailCache.containsKey(malId)) return jikanDetailCache[malId]
        jikanMutex.withLock {
            val elapsed = System.currentTimeMillis() - lastJikanMs
            if (elapsed < JIKAN_MIN_INTERVAL_MS) delay(JIKAN_MIN_INTERVAL_MS - elapsed)
            lastJikanMs = System.currentTimeMillis()
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("https://api.jikan.moe/v4/anime/$malId").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Mozilla/5.0 AnimeSort-Android/2.0")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = JSONObject(body).optJSONObject("data") ?: return null
            val img = obj.optJSONObject("images")?.optJSONObject("jpg")?.let { jpg ->
                jpg.optString("large_image_url").takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?: jpg.optString("image_url").takeIf { it.isNotBlank() && !it.equals("null", true) }
            }
            JikanDetailRef(
                malId = obj.optInt("mal_id", malId),
                titleRomaji = obj.optString("title").trim(),
                titleEnglish = obj.optString("title_english").takeIf { it.isNotBlank() && !it.equals("null", true) }?.trim(),
                rawType = obj.optString("type").takeIf { it.isNotBlank() && !it.equals("null", true) },
                episodes = if (obj.isNull("episodes")) null else obj.optInt("episodes"),
                score = if (obj.isNull("score")) null else obj.optDouble("score"),
                imageUrl = img
            ).also { jikanDetailCache[malId] = it }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    // -------------------------------------------------------------------------
    // Provider 3: Kitsu JSON API (final fallback)
    // -------------------------------------------------------------------------
    private fun queryKitsu(
        query: String,
        explicitSeason: Int?,
        part: Int?,
        preferredKind: MediaKind,
        kindExplicit: Boolean
    ): MalLookupOutcome {
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrNull()
            ?: return MalLookupOutcome.NotFound
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("https://kitsu.io/api/edge/anime?filter[text]=$encoded&page[limit]=8").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.api+json")
                setRequestProperty("User-Agent", "AnimeSort-Android/2.0")
            }
            val code = conn.responseCode
            if (code !in 200..299) return MalLookupOutcome.Error("HTTP $code")

            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val data = JSONObject(body).optJSONArray("data") ?: return MalLookupOutcome.NotFound
            if (data.length() == 0) return MalLookupOutcome.NotFound

            val queryKey = AnimeAliasDictionary.normalizeKey(query)
            val queryTokens = AnimeAliasDictionary.normalizeTokens(query)
            var bestAttrs: JSONObject? = null
            var bestId = 0
            var bestScore = -1.0

            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val attrs = item.optJSONObject("attributes") ?: continue
                val titlesObj = attrs.optJSONObject("titles") ?: continue
                val romaji = attrs.optString("canonicalTitle").ifBlank {
                    titlesObj.optString("en_jp")
                }.trim()
                if (romaji.isEmpty()) continue
                val english = titlesObj.optString("en")
                    .takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?.trim()
                val subtype = attrs.optString("subtype").takeIf { it.isNotBlank() && !it.equals("null", true) }
                val titlesToCheck = buildList {
                    add(romaji)
                    english?.let { add(it) }
                    titlesObj.optString("en_jp").takeIf { it.isNotBlank() }?.let { add(it) }
                    val abbrevs = attrs.optJSONArray("abbreviatedTitles")
                    if (abbrevs != null) {
                        for (j in 0 until abbrevs.length()) {
                            abbrevs.optString(j).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
                val sim = computeBestSimilarity(queryKey, queryTokens, titlesToCheck)
                val score = sim +
                    typeBonus(mapFormatToMediaKind(subtype), preferredKind, kindExplicit) +
                    seasonHintBonus(english ?: romaji, romaji, explicitSeason, part) +
                    ((data.length() - i) * 0.015)

                if (sim >= MIN_MATCH_SCORE && score > bestScore) {
                    bestScore = score
                    bestAttrs = attrs
                    bestId = item.optString("id").toIntOrNull() ?: 0
                }
            }

            val winner = bestAttrs ?: return MalLookupOutcome.NotFound
            val titlesObj = winner.optJSONObject("titles")
            val romaji = winner.optString("canonicalTitle").ifBlank {
                titlesObj?.optString("en_jp").orEmpty()
            }.trim()
            val english = titlesObj?.optString("en")
                ?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?.trim()
            val rawType = winner.optString("subtype").takeIf { it.isNotBlank() && !it.equals("null", true) }
            val displayType = normalizeDisplayType(rawType)
            val episodes = if (winner.isNull("episodeCount")) null else winner.optInt("episodeCount")
            val rating = winner.optString("averageRating").toDoubleOrNull()?.div(10.0)
            val imageUrl = winner.optJSONObject("posterImage")?.let { poster ->
                poster.optString("large").takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?: poster.optString("medium").takeIf { it.isNotBlank() && !it.equals("null", true) }
            }
            val kind = mapFormatToMediaKind(rawType)
            val seasonNum = if (kind in setOf(MediaKind.MOVIE, MediaKind.OVA, MediaKind.OAD, MediaKind.SPECIAL)) {
                null
            } else {
                extractSeasonFromTitle(english) ?: extractSeasonFromTitle(romaji) ?: 1
            }

            return MalLookupOutcome.Found(
                MalLookupResult(
                    malId = bestId,
                    titleRomaji = romaji,
                    titleEnglish = english,
                    seasonNumber = seasonNum,
                    imageUrl = imageUrl,
                    type = displayType,
                    episodes = episodes,
                    score = rating,
                    sourceProvider = "Kitsu"
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return MalLookupOutcome.Error(describeNetworkError(e))
        } finally {
            conn?.disconnect()
        }
    }

    // -------------------------------------------------------------------------
    // Scoring & Error Helpers
    // -------------------------------------------------------------------------
    private fun computeBestSimilarity(
        queryKey: String,
        queryTokens: Set<String>,
        titles: List<String>
    ): Double {
        var sim = 0.0
        for (t in titles) {
            val tk = AnimeAliasDictionary.normalizeKey(t)
            if (tk.isEmpty()) continue
            if (tk == queryKey) return 1.0
            val lev = AnimeAliasDictionary.levenshteinSimilarity(queryKey, tk)
            val tTokens = AnimeAliasDictionary.normalizeTokens(t)
            val jaccard = if (queryTokens.isNotEmpty() && tTokens.isNotEmpty()) {
                val inter = queryTokens.intersect(tTokens).size.toDouble()
                val union = queryTokens.union(tTokens).size.toDouble()
                inter / union
            } else 0.0
            val containsBonus = if (tk.startsWith(queryKey) || queryKey.startsWith(tk)) 0.12 else 0.0
            sim = max(sim, max(lev, jaccard * 0.96) + containsBonus)
        }
        return sim
    }

    private fun typeBonus(
        candidateKind: MediaKind?,
        preferredKind: MediaKind,
        kindExplicit: Boolean
    ): Double {
        if (candidateKind == null) return 0.0
        return when {
            kindExplicit && candidateKind == preferredKind -> 0.24
            kindExplicit && candidateKind != preferredKind -> -0.06
            preferredKind == MediaKind.EPISODE && candidateKind == MediaKind.EPISODE -> 0.08
            preferredKind == MediaKind.EPISODE && candidateKind == MediaKind.ONA -> 0.05
            preferredKind == MediaKind.MOVIE && candidateKind == MediaKind.MOVIE -> 0.14
            else -> 0.0
        }
    }

    private fun seasonHintBonus(
        primaryTitle: String,
        secondaryTitle: String,
        explicitSeason: Int?,
        part: Int?
    ): Double {
        val candidateSeason = extractSeasonFromTitle(primaryTitle) ?: extractSeasonFromTitle(secondaryTitle)
        var bonus = 0.0
        if (explicitSeason != null && explicitSeason > 1) {
            if (candidateSeason == explicitSeason) bonus += 0.28
            else if (candidateSeason == null && explicitSeason > 1) bonus -= 0.05
        }
        if (part != null && part > 1) {
            val lower = "$primaryTitle $secondaryTitle".lowercase(Locale.ROOT)
            if (lower.contains("part $part") || lower.contains("cour $part")) {
                bonus += 0.22
            }
        }
        return bonus
    }

    private fun describeNetworkError(e: Exception): String = when (e) {
        is UnknownHostException -> "No internet or DNS blocked"
        is SocketTimeoutException -> "Connection timed out (slow network)"
        is SSLException -> "Secure connection (SSL) failed"
        else -> e.localizedMessage?.take(48)?.takeIf { it.isNotBlank() } ?: "Unable to reach anime database"
    }
}
