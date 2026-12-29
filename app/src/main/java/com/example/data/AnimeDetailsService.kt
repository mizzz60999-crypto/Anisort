package com.example.data

import com.example.parser.AnimeAliasDictionary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Fetches rich anime metadata (synopsis, score, studios, genres, status, year, poster)
 * from AniList GraphQL with Jikan v4 (MyAnimeList) fallback, cached offline in Room.
 */
class AnimeDetailsService(
    private val detailsDao: AnimeDetailsCacheDao
) {
    suspend fun getDetails(
        titleQuery: String,
        forceRefresh: Boolean = false
    ): AnimeDetailsCacheEntity? = withContext(Dispatchers.IO) {
        val clean = titleQuery.trim()
        if (clean.length < 2) return@withContext null
        val key = AnimeAliasDictionary.normalizeKey(clean)
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
            val cached = runCatching { detailsDao.getByKey(key) }.getOrNull()
            if (cached != null && (now - cached.fetchedAt) < CACHE_TTL_MS) {
                return@withContext cached
            }
        }

        val fetched = fetchFromAniList(key, clean, now)
            ?: fetchFromJikan(key, clean, now)

        if (fetched != null) {
            runCatching {
                detailsDao.upsert(fetched)
                fetched.titleEnglish?.let { eng ->
                    val ek = AnimeAliasDictionary.normalizeKey(eng)
                    if (ek.length >= 2 && ek != key) detailsDao.upsert(fetched.copy(queryKey = ek))
                }
                fetched.titleRomaji?.let { rom ->
                    val rk = AnimeAliasDictionary.normalizeKey(rom)
                    if (rk.length >= 2 && rk != key) detailsDao.upsert(fetched.copy(queryKey = rk))
                }
            }
            return@withContext fetched
        }

        // Fall back to stale cache if offline
        runCatching { detailsDao.getByKey(key) }.getOrNull()
    }

    private fun fetchFromAniList(key: String, query: String, now: Long): AnimeDetailsCacheEntity? {
        var conn: HttpURLConnection? = null
        return try {
            val payload = JSONObject().apply {
                put("query", ANILIST_DETAIL_QUERY)
                put("variables", JSONObject().put("search", query))
            }.toString().toByteArray(Charsets.UTF_8)

            conn = (URL("https://graphql.anilist.co").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = 10_000
                doOutput = true
                setFixedLengthStreamingMode(payload.size)
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "AnimeSort-Android/13.0")
            }
            conn.outputStream.use { it.write(payload) }
            if (conn.responseCode !in 200..299) return null

            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val media = JSONObject(body)
                .optJSONObject("data")
                ?.optJSONObject("Media")
                ?: return null

            val titleObj = media.optJSONObject("title")
            val romaji = titleObj?.optString("romaji")?.takeIf { it.isNotBlank() && !it.equals("null", true) }
            val english = titleObj?.optString("english")?.takeIf { it.isNotBlank() && !it.equals("null", true) }
            val rawDesc = media.optString("description")
                .takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?.let(::stripHtml)
            val score = if (media.isNull("averageScore")) null else media.optDouble("averageScore") / 10.0
            val episodes = if (media.isNull("episodes")) null else media.optInt("episodes")
            val status = media.optString("status")
                .takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?.replace('_', ' ')
                ?.lowercase(Locale.ROOT)
                ?.replaceFirstChar { it.uppercase() }
            val year = if (media.isNull("seasonYear")) null else media.optInt("seasonYear")
            val season = media.optString("season")
                .takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?.lowercase(Locale.ROOT)
                ?.replaceFirstChar { it.uppercase() }
            val duration = if (media.isNull("duration")) null else media.optInt("duration")
            val format = MalOnlineLookupService.normalizeDisplayType(
                media.optString("format").takeIf { it.isNotBlank() && !it.equals("null", true) }
            )
            val imageUrl = media.optJSONObject("coverImage")?.let { img ->
                img.optString("extraLarge").takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?: img.optString("large").takeIf { it.isNotBlank() && !it.equals("null", true) }
            }
            val genresArr = media.optJSONArray("genres")
            val genres = buildList {
                if (genresArr != null) {
                    for (i in 0 until genresArr.length()) {
                        genresArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }.joinToString(", ").takeIf { it.isNotBlank() }
            val studioNodes = media.optJSONObject("studios")?.optJSONArray("nodes")
            val studios = buildList {
                if (studioNodes != null) {
                    for (i in 0 until studioNodes.length()) {
                        studioNodes.optJSONObject(i)?.optString("name")
                            ?.takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }.joinToString(", ").takeIf { it.isNotBlank() }
            val malId = if (media.isNull("idMal")) null else media.optInt("idMal").takeIf { it > 0 }

            AnimeDetailsCacheEntity(
                queryKey = key,
                malId = malId,
                titleEnglish = english,
                titleRomaji = romaji,
                synopsis = rawDesc,
                score = score,
                episodes = episodes,
                status = status,
                year = year,
                season = season,
                studios = studios,
                genres = genres,
                rating = null,
                imageUrl = imageUrl,
                durationMinutes = duration,
                mediaType = format,
                sourceProvider = if (malId != null) "MyAnimeList / AniList" else "AniList",
                fetchedAt = now
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchFromJikan(key: String, query: String, now: Long): AnimeDetailsCacheEntity? {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            conn = (URL("https://api.jikan.moe/v4/anime?q=$encoded&limit=1&sfw=true").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Mozilla/5.0 AnimeSort-Android/13.0")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = JSONObject(body).optJSONArray("data")?.optJSONObject(0) ?: return null

            val malId = obj.optInt("mal_id", 0).takeIf { it > 0 }
            val romaji = obj.optString("title").takeIf { it.isNotBlank() && !it.equals("null", true) }
            val english = obj.optString("title_english").takeIf { it.isNotBlank() && !it.equals("null", true) }
            val synopsis = obj.optString("synopsis").takeIf { it.isNotBlank() && !it.equals("null", true) }
            val score = if (obj.isNull("score")) null else obj.optDouble("score")
            val episodes = if (obj.isNull("episodes")) null else obj.optInt("episodes")
            val status = obj.optString("status").takeIf { it.isNotBlank() && !it.equals("null", true) }
            val year = if (obj.isNull("year")) null else obj.optInt("year")
            val season = obj.optString("season")
                .takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?.replaceFirstChar { it.uppercase() }
            val rating = obj.optString("rating").takeIf { it.isNotBlank() && !it.equals("null", true) }
            val mediaType = MalOnlineLookupService.normalizeDisplayType(
                obj.optString("type").takeIf { it.isNotBlank() && !it.equals("null", true) }
            )
            val imageUrl = obj.optJSONObject("images")?.optJSONObject("jpg")?.let { jpg ->
                jpg.optString("large_image_url").takeIf { it.isNotBlank() && !it.equals("null", true) }
                    ?: jpg.optString("image_url").takeIf { it.isNotBlank() && !it.equals("null", true) }
            }
            val genres = obj.optJSONArray("genres")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name")?.takeIf(String::isNotBlank) }
                    .joinToString(", ").takeIf(String::isNotBlank)
            }
            val studios = obj.optJSONArray("studios")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name")?.takeIf(String::isNotBlank) }
                    .joinToString(", ").takeIf(String::isNotBlank)
            }
            val durationMin = Regex("""(\d+)\s*min""").find(obj.optString("duration"))?.groupValues?.getOrNull(1)?.toIntOrNull()

            AnimeDetailsCacheEntity(
                queryKey = key,
                malId = malId,
                titleEnglish = english,
                titleRomaji = romaji,
                synopsis = synopsis,
                score = score,
                episodes = episodes,
                status = status,
                year = year,
                season = season,
                studios = studios,
                genres = genres,
                rating = rating,
                imageUrl = imageUrl,
                durationMinutes = durationMin,
                mediaType = mediaType,
                sourceProvider = "MyAnimeList",
                fetchedAt = now
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private const val CACHE_TTL_MS = 14L * 24 * 60 * 60 * 1000L

        private val ANILIST_DETAIL_QUERY = """
            query (${'$'}search: String) {
              Media(search: ${'$'}search, type: ANIME, sort: [SEARCH_MATCH, POPULARITY_DESC]) {
                idMal
                title { romaji english }
                description(asHtml: false)
                averageScore
                episodes
                status
                seasonYear
                season
                duration
                format
                genres
                studios(isMain: true) { nodes { name } }
                coverImage { extraLarge large }
              }
            }
        """.trimIndent()

        private fun stripHtml(raw: String): String {
            return raw
                .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""<[^>]+>"""), "")
                .replace("&quot;", "\"")
                .replace("&amp;", "&")
                .replace("&#039;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace(Regex("""\n{3,}"""), "\n\n")
                .trim()
        }
    }
}
