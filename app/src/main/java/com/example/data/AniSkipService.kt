package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class SkipInterval(
    val opStartSec: Double? = null,
    val opEndSec: Double? = null,
    val edStartSec: Double? = null,
    val edEndSec: Double? = null
) {
    val hasOp: Boolean get() = opStartSec != null && opEndSec != null && opEndSec > opStartSec
    val hasEd: Boolean get() = edStartSec != null && edEndSec != null && edEndSec > edStartSec
}

/**
 * Fetches anime opening/ending skip timestamps from the public AniSkip v2 API
 * and caches them offline in Room. Gracefully degrades to null when offline.
 */
class AniSkipService(
    private val skipDao: SkipTimesCacheDao
) {
    suspend fun getSkipTimes(
        malId: Int,
        episodeNumber: Int,
        episodeLengthSec: Double = 0.0
    ): SkipInterval? = withContext(Dispatchers.IO) {
        if (malId <= 0 || episodeNumber <= 0) return@withContext null
        val cacheKey = "${malId}_ep$episodeNumber"
        val now = System.currentTimeMillis()
        val cached = runCatching { skipDao.getByKey(cacheKey) }.getOrNull()
        if (cached != null) {
            val ttl = if (cached.notFound) MISS_TTL_MS else HIT_TTL_MS
            if ((now - cached.fetchedAt) < ttl) {
                return@withContext if (cached.notFound) null else SkipInterval(
                    opStartSec = cached.opStartSec,
                    opEndSec = cached.opEndSec,
                    edStartSec = cached.edStartSec,
                    edEndSec = cached.edEndSec
                )
            }
        }

        var conn: HttpURLConnection? = null
        try {
            val lengthParam = if (episodeLengthSec > 30.0) "&episodeLength=${episodeLengthSec.toInt()}" else ""
            val url = "https://api.aniskip.com/v2/skip-times/$malId/$episodeNumber?types[]=op&types[]=ed$lengthParam"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "AnimeSort-Android/13.0")
            }
            val code = conn.responseCode
            if (code == 404) {
                runCatching {
                    skipDao.upsert(
                        SkipTimesCacheEntity(
                            cacheKey = cacheKey,
                            malId = malId,
                            episodeNumber = episodeNumber,
                            notFound = true,
                            fetchedAt = now
                        )
                    )
                }
                return@withContext null
            }
            if (code !in 200..299) return@withContext null

            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = parseAniSkipJson(body)
            runCatching {
                skipDao.upsert(
                    SkipTimesCacheEntity(
                        cacheKey = cacheKey,
                        malId = malId,
                        episodeNumber = episodeNumber,
                        opStartSec = parsed?.opStartSec,
                        opEndSec = parsed?.opEndSec,
                        edStartSec = parsed?.edStartSec,
                        edEndSec = parsed?.edEndSec,
                        notFound = parsed == null,
                        fetchedAt = now
                    )
                )
            }
            parsed
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private const val HIT_TTL_MS = 30L * 24 * 60 * 60 * 1000L
        private const val MISS_TTL_MS = 3L * 24 * 60 * 60 * 1000L

        fun parseAniSkipJson(jsonText: String): SkipInterval? {
            return runCatching {
                val root = JSONObject(jsonText)
                if (!root.optBoolean("found", false)) return@runCatching null
                val results = root.optJSONArray("results") ?: return@runCatching null
                var opStart: Double? = null
                var opEnd: Double? = null
                var edStart: Double? = null
                var edEnd: Double? = null
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val type = obj.optString("skipType").lowercase()
                    val interval = obj.optJSONObject("interval") ?: continue
                    val start = interval.optDouble("startTime", -1.0)
                    val end = interval.optDouble("endTime", -1.0)
                    if (start < 0.0 || end <= start) continue
                    when (type) {
                        "op" -> {
                            opStart = start
                            opEnd = end
                        }
                        "ed" -> {
                            edStart = start
                            edEnd = end
                        }
                    }
                }
                if (opStart == null && edStart == null) null
                else SkipInterval(opStart, opEnd, edStart, edEnd)
            }.getOrNull()
        }
    }
}
