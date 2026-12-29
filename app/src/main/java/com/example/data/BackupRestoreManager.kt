package com.example.data

import android.content.Context
import android.net.Uri
import com.example.parser.FolderStructure
import com.example.parser.NamingTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportSummary(
    val aliasesRestored: Int,
    val ignoresRestored: Int,
    val seriesRulesRestored: Int,
    val watchedRestored: Int,
    val settingsRestored: Boolean
)

/**
 * Exports and imports AnimeSort preferences, alias rules, ignore patterns, per-series rules,
 * watched progress, and recent sort history as a human-readable JSON file via SAF.
 */
class BackupRestoreManager(
    private val context: Context,
    private val preferences: PreferencesRepository,
    private val aliasDao: AliasRuleDao,
    private val ignoreDao: IgnoreRuleDao,
    private val seriesRuleDao: SeriesRuleDao,
    private val watchedDao: WatchedEpisodeDao,
    private val historyDao: SortHistoryDao
) {
    suspend fun exportToUri(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = preferences.settings.first()
            val aliases = aliasDao.observeAll().first()
            val ignores = ignoreDao.observeAll().first()
            val seriesRules = seriesRuleDao.getAll()
            val watched = watchedDao.getAll()
            val history = historyDao.observeAll().first().take(200)

            val root = JSONObject().apply {
                put("app", "AnimeSort")
                put("schemaVersion", 1)
                put("exportedAt", System.currentTimeMillis())

                put(
                    "settings",
                    JSONObject().apply {
                        put("namingTemplate", settings.namingTemplate.name)
                        put("folderStructure", settings.folderStructure.name)
                        put("moveMode", settings.moveMode)
                        put("includeSubfolders", settings.includeSubfolders)
                        put("sortSubtitles", settings.sortSubtitles)
                        put("translateFolderNames", settings.translateFolderNames)
                        put("onlineMalLookup", settings.onlineMalLookup)
                        put("onlineTitleFolderOnly", settings.onlineTitleFolderOnly)
                        put("conflictPolicy", settings.conflictPolicy.name)
                        put("themeMode", settings.themeMode.name)
                        put("autoWatchMode", settings.autoWatchMode.name)
                        put("autoWatchIntervalMinutes", settings.autoWatchIntervalMinutes)
                        put("wallpaperMatchColors", settings.wallpaperMatchColors)
                        put("wallpaperDimAlpha", settings.wallpaperDimAlpha.toDouble())
                        put("wallpaperBlurDp", settings.wallpaperBlurDp.toDouble())
                        put("subtitleStyleJson", settings.subtitleStyle.toJson())
                        put("playerSkipOpSeconds", settings.playerSkipOpSeconds)
                        put("playerAutoPlayNext", settings.playerAutoPlayNext)
                        put("accentPreset", settings.accentPreset.name)
                        put("oledPureBlack", settings.oledPureBlack)
                        put("cardOpacity", settings.cardOpacity.toDouble())
                        put("cardCornerRadiusDp", settings.cardCornerRadiusDp)
                        put("libraryDensity", settings.libraryDensity.name)
                        put("libraryViewMode", settings.libraryViewMode.name)
                        put("startupTab", settings.startupTab.name)
                        put("uiFontStyle", settings.uiFontStyle.name)
                        put("appIconStyle", settings.appIconStyle.name)
                        put("autoMatchIconToWallpaper", settings.autoMatchIconToWallpaper)
                        put("wallpaperRotationMode", settings.wallpaperRotationMode.name)
                    }
                )

                put(
                    "aliasRules",
                    JSONArray().apply {
                        aliases.forEach { rule ->
                            put(
                                JSONObject().apply {
                                    put("pattern", rule.pattern)
                                    put("canonicalTitle", rule.canonicalTitle)
                                    put("createdAt", rule.createdAt)
                                }
                            )
                        }
                    }
                )

                put(
                    "ignoreRules",
                    JSONArray().apply {
                        ignores.forEach { rule ->
                            put(
                                JSONObject().apply {
                                    put("pattern", rule.pattern)
                                    put("createdAt", rule.createdAt)
                                }
                            )
                        }
                    }
                )

                put(
                    "seriesRules",
                    JSONArray().apply {
                        seriesRules.forEach { rule ->
                            put(
                                JSONObject().apply {
                                    put("seriesKey", rule.seriesKey)
                                    put("seriesName", rule.seriesName)
                                    put("keepOriginalTitle", rule.keepOriginalTitle)
                                    if (rule.forcedSeason != null) put("forcedSeason", rule.forcedSeason)
                                    put("ignoredGroups", rule.ignoredGroups)
                                    put("autoSortSilently", rule.autoSortSilently)
                                    put("updatedAt", rule.updatedAt)
                                }
                            )
                        }
                    }
                )

                put(
                    "watchedEpisodes",
                    JSONArray().apply {
                        watched.forEach { ep ->
                            put(
                                JSONObject().apply {
                                    put("episodeKey", ep.episodeKey)
                                    put("seriesName", ep.seriesName)
                                    put("fileName", ep.fileName)
                                    put("watchedAt", ep.watchedAt)
                                }
                            )
                        }
                    }
                )

                put(
                    "recentHistory",
                    JSONArray().apply {
                        history.forEach { h ->
                            put(
                                JSONObject().apply {
                                    put("originalName", h.originalName)
                                    put("destinationRelativePath", h.destinationRelativePath)
                                    put("seriesTitle", h.seriesTitle)
                                    put("episodeBadge", h.episodeBadge)
                                    put("sizeBytes", h.sizeBytes)
                                    put("operation", h.operation)
                                    put("timestamp", h.timestamp)
                                }
                            )
                        }
                    }
                )
            }

            val bytes = root.toString(2).toByteArray(Charsets.UTF_8)
            context.contentResolver.openOutputStream(targetUri, "w")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Could not open backup destination file")

            aliases.size + ignores.size + seriesRules.size + watched.size
        }
    }

    suspend fun importFromUri(sourceUri: Uri): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                val data = input.readBytes()
                if (data.size > MAX_BACKUP_BYTES) error("Backup file is too large")
                String(data, Charsets.UTF_8)
            } ?: error("Could not read backup file")

            val root = JSONObject(rawText)
            if (root.optString("app") != "AnimeSort") {
                error("This file is not a valid AnimeSort backup")
            }

            var settingsRestored = false
            root.optJSONObject("settings")?.let { s ->
                s.optString("namingTemplate").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { NamingTemplate.valueOf(raw) }.getOrNull()?.let {
                        preferences.setNamingTemplate(it)
                    }
                }
                s.optString("folderStructure").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { FolderStructure.valueOf(raw) }.getOrNull()?.let {
                        preferences.setFolderStructure(it)
                    }
                }
                if (s.has("moveMode")) preferences.setMoveMode(s.optBoolean("moveMode", true))
                if (s.has("includeSubfolders")) preferences.setIncludeSubfolders(s.optBoolean("includeSubfolders", false))
                if (s.has("sortSubtitles")) preferences.setSortSubtitles(s.optBoolean("sortSubtitles", true))
                if (s.has("translateFolderNames")) preferences.setTranslateFolderNames(s.optBoolean("translateFolderNames", true))
                if (s.has("onlineMalLookup")) preferences.setOnlineMalLookup(s.optBoolean("onlineMalLookup", true))
                if (s.has("onlineTitleFolderOnly")) preferences.setOnlineTitleFolderOnly(s.optBoolean("onlineTitleFolderOnly", true))
                s.optString("conflictPolicy").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { ConflictPolicy.valueOf(raw) }.getOrNull()?.let {
                        preferences.setConflictPolicy(it)
                    }
                }
                s.optString("themeMode").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { ThemeMode.valueOf(raw) }.getOrNull()?.let {
                        preferences.setThemeMode(it)
                    }
                }
                s.optString("autoWatchMode").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { AutoWatchMode.valueOf(raw) }.getOrNull()?.let {
                        preferences.setAutoWatchMode(it)
                    }
                }
                if (s.has("autoWatchIntervalMinutes")) {
                    preferences.setAutoWatchIntervalMinutes(s.optInt("autoWatchIntervalMinutes", 60))
                }
                if (s.has("wallpaperMatchColors")) {
                    preferences.setWallpaperMatchColors(s.optBoolean("wallpaperMatchColors", true))
                }
                if (s.has("wallpaperDimAlpha")) {
                    preferences.setWallpaperDimAlpha(s.optDouble("wallpaperDimAlpha", 0.58).toFloat())
                }
                if (s.has("wallpaperBlurDp")) {
                    preferences.setWallpaperBlurDp(s.optDouble("wallpaperBlurDp", 0.0).toFloat())
                }
                s.optString("subtitleStyleJson").takeIf { it.isNotBlank() }?.let { raw ->
                    preferences.setSubtitleStyle(SubtitleStyleSettings.fromJson(raw))
                }
                if (s.has("playerSkipOpSeconds")) {
                    preferences.setPlayerSkipOpSeconds(s.optInt("playerSkipOpSeconds", 85))
                }
                if (s.has("playerAutoPlayNext")) {
                    preferences.setPlayerAutoPlayNext(s.optBoolean("playerAutoPlayNext", true))
                }
                s.optString("accentPreset").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { AccentPreset.valueOf(raw) }.getOrNull()?.let {
                        preferences.setAccentPreset(it)
                    }
                }
                if (s.has("oledPureBlack")) {
                    preferences.setOledPureBlack(s.optBoolean("oledPureBlack", false))
                }
                if (s.has("cardOpacity")) {
                    preferences.setCardOpacity(s.optDouble("cardOpacity", 0.80).toFloat())
                }
                if (s.has("cardCornerRadiusDp")) {
                    preferences.setCardCornerRadiusDp(s.optInt("cardCornerRadiusDp", 16))
                }
                s.optString("libraryDensity").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { LibraryDensity.valueOf(raw) }.getOrNull()?.let {
                        preferences.setLibraryDensity(it)
                    }
                }
                s.optString("libraryViewMode").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { LibraryViewMode.valueOf(raw) }.getOrNull()?.let {
                        preferences.setLibraryViewMode(it)
                    }
                }
                s.optString("startupTab").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { StartupTab.valueOf(raw) }.getOrNull()?.let {
                        preferences.setStartupTab(it)
                    }
                }
                s.optString("uiFontStyle").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { UiFontStyle.valueOf(raw) }.getOrNull()?.let {
                        preferences.setUiFontStyle(it)
                    }
                }
                s.optString("appIconStyle").takeIf { it.isNotBlank() }?.let { raw ->
                    preferences.setAppIconStyle(AppIconStyle.fromName(raw))
                }
                if (s.has("autoMatchIconToWallpaper")) {
                    preferences.setAutoMatchIconToWallpaper(s.optBoolean("autoMatchIconToWallpaper", true))
                }
                s.optString("wallpaperRotationMode").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { WallpaperRotationMode.valueOf(raw) }.getOrNull()?.let {
                        preferences.setWallpaperRotationMode(it)
                    }
                }
                settingsRestored = true
            }

            var aliasesRestored = 0
            val existingAliases = aliasDao.observeAll().first().mapTo(HashSet()) {
                it.pattern.lowercase() to it.canonicalTitle.lowercase()
            }
            root.optJSONArray("aliasRules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pattern = obj.optString("pattern").trim()
                    val canonical = obj.optString("canonicalTitle").trim()
                    if (pattern.isNotEmpty() && canonical.isNotEmpty()) {
                        val key = pattern.lowercase() to canonical.lowercase()
                        if (existingAliases.add(key)) {
                            aliasDao.insert(
                                AliasRuleEntity(
                                    pattern = pattern,
                                    canonicalTitle = canonical,
                                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                                )
                            )
                            aliasesRestored++
                        }
                    }
                }
            }

            var ignoresRestored = 0
            val existingIgnores = ignoreDao.observeAll().first().mapTo(HashSet()) { it.pattern.lowercase() }
            root.optJSONArray("ignoreRules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pattern = obj.optString("pattern").trim()
                    if (pattern.isNotEmpty() && existingIgnores.add(pattern.lowercase())) {
                        ignoreDao.insert(
                            IgnoreRuleEntity(
                                pattern = pattern,
                                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        ignoresRestored++
                    }
                }
            }

            val seriesToInsert = mutableListOf<SeriesRuleEntity>()
            root.optJSONArray("seriesRules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = obj.optString("seriesKey").trim()
                    val name = obj.optString("seriesName").trim()
                    if (key.isEmpty() || name.isEmpty()) continue
                    seriesToInsert += SeriesRuleEntity(
                        seriesKey = key,
                        seriesName = name,
                        keepOriginalTitle = obj.optBoolean("keepOriginalTitle", false),
                        forcedSeason = if (obj.has("forcedSeason") && !obj.isNull("forcedSeason")) {
                            obj.optInt("forcedSeason").takeIf { it > 0 }
                        } else null,
                        ignoredGroups = obj.optString("ignoredGroups", ""),
                        autoSortSilently = obj.optBoolean("autoSortSilently", false),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                }
            }
            if (seriesToInsert.isNotEmpty()) seriesRuleDao.upsertAll(seriesToInsert)

            val watchedToInsert = mutableListOf<WatchedEpisodeEntity>()
            root.optJSONArray("watchedEpisodes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = obj.optString("episodeKey").trim()
                    val name = obj.optString("seriesName").trim()
                    val file = obj.optString("fileName").trim()
                    if (key.isEmpty() || file.isEmpty()) continue
                    watchedToInsert += WatchedEpisodeEntity(
                        episodeKey = key,
                        seriesName = name,
                        fileName = file,
                        watchedAt = obj.optLong("watchedAt", System.currentTimeMillis())
                    )
                }
            }
            if (watchedToInsert.isNotEmpty()) watchedDao.upsertAll(watchedToInsert)

            BackupImportSummary(
                aliasesRestored = aliasesRestored,
                ignoresRestored = ignoresRestored,
                seriesRulesRestored = seriesToInsert.size,
                watchedRestored = watchedToInsert.size,
                settingsRestored = settingsRestored
            )
        }
    }

    companion object {
        private const val MAX_BACKUP_BYTES = 10 * 1024 * 1024 // 10 MB safety cap
    }
}
