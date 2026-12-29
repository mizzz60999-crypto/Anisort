package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.parser.FolderStructure
import com.example.parser.NamingTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.animeSortDataStore: DataStore<Preferences> by preferencesDataStore(name = "animesort_prefs")

enum class ConflictPolicy(val label: String) {
    SKIP("Skip existing"),
    RENAME_SUFFIX("Add (1) suffix"),
    REPLACE_BETTER("Upgrade quality")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Obsidian Dark"),
    LIGHT("Daylight")
}

enum class AutoWatchMode(val title: String, val subtitle: String) {
    CONFIRM_AND_SORT(
        title = "Confirm & Auto-Sort",
        subtitle = "Sends a notification with a Sort Now button before moving detected anime in the background."
    ),
    SILENT_AUTO_SORT(
        title = "Silent Auto-Sort",
        subtitle = "Automatically sorts high-confidence matches the moment they finish and shows a summary with Undo."
    ),
    LIST_ONLY(
        title = "Scan & List Only",
        subtitle = "Detects incoming anime in the background and lists them here for you to review yourself."
    )
}

data class UserSettings(
    val sourceTreeUri: String? = null,
    val destTreeUri: String? = null,
    val sourceLabel: String = "",
    val destLabel: String = "",
    val namingTemplate: NamingTemplate = NamingTemplate.SERIES_SXXEXX_QUALITY,
    val folderStructure: FolderStructure = FolderStructure.SERIES_SEASON,
    val moveMode: Boolean = true,
    val includeSubfolders: Boolean = false,
    val sortSubtitles: Boolean = true,
    val translateFolderNames: Boolean = true,
    val onlineMalLookup: Boolean = true,
    val conflictPolicy: ConflictPolicy = ConflictPolicy.SKIP,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val autoWatchEnabled: Boolean = false,
    val autoWatchMode: AutoWatchMode = AutoWatchMode.CONFIRM_AND_SORT,
    val autoWatchIntervalMinutes: Int = 60,
    val lastAutoWatchScanMs: Long = 0L,
    val lastAutoWatchSummary: String = "",
    val autoWatchStopAtMs: Long = 0L,
    val onlineTitleFolderOnly: Boolean = true,
    val lastPickedSourceUri: String? = null,
    val lastPickedBatchUri: String? = null,
    val lastPickedDestUri: String? = null,
    val wallpaperPath: String? = null,
    val wallpaperMatchColors: Boolean = true,
    val wallpaperDimAlpha: Float = 0.58f,
    val wallpaperBlurDp: Float = 0f,
    val wallpaperUpdatedAt: Long = 0L,
    val subtitleStyle: SubtitleStyleSettings = SubtitleStyleSettings(),
    val playerSkipOpSeconds: Int = 85,
    val playerAutoPlayNext: Boolean = true,
    val accentPreset: AccentPreset = AccentPreset.SAKURA,
    val oledPureBlack: Boolean = false,
    val cardOpacity: Float = 0.80f,
    val cardCornerRadiusDp: Int = 16,
    val libraryDensity: LibraryDensity = LibraryDensity.COZY,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val startupTab: StartupTab = StartupTab.SORT,
    val uiFontStyle: UiFontStyle = UiFontStyle.DEFAULT,
    val appIconStyle: AppIconStyle = AppIconStyle.DEFAULT,
    val autoMatchIconToWallpaper: Boolean = true,
    val wallpaperSlotsJson: String = "[]",
    val wallpaperRotationMode: WallpaperRotationMode = WallpaperRotationMode.OFF,
    val wallpaperLastRotatedAt: Long = 0L,
    val vaultLockType: VaultLockType = VaultLockType.NONE,
    val vaultSaltBase64: String = "",
    val vaultHashBase64: String = ""
) {
    val wallpaperSlots: List<WallpaperSlot>
        get() = WallpaperSlot.parseList(wallpaperSlotsJson)

    val hasVaultLock: Boolean
        get() = vaultLockType != VaultLockType.NONE && vaultSaltBase64.isNotBlank() && vaultHashBase64.isNotBlank()
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SOURCE_URI = stringPreferencesKey("source_tree_uri")
        val DEST_URI = stringPreferencesKey("dest_tree_uri")
        val SOURCE_LABEL = stringPreferencesKey("source_label")
        val DEST_LABEL = stringPreferencesKey("dest_label")
        val NAMING_TEMPLATE = stringPreferencesKey("naming_template")
        val FOLDER_STRUCTURE = stringPreferencesKey("folder_structure")
        val MOVE_MODE = booleanPreferencesKey("move_mode")
        val INCLUDE_SUBFOLDERS = booleanPreferencesKey("include_subfolders")
        val SORT_SUBTITLES = booleanPreferencesKey("sort_subtitles")
        val TRANSLATE_FOLDER_NAMES = booleanPreferencesKey("translate_folder_names")
        val ONLINE_MAL_LOOKUP = booleanPreferencesKey("online_mal_lookup")
        val ONLINE_TITLE_FOLDER_ONLY = booleanPreferencesKey("online_title_folder_only")
        val CONFLICT_POLICY = stringPreferencesKey("conflict_policy")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTO_WATCH_ENABLED = booleanPreferencesKey("auto_watch_enabled")
        val AUTO_WATCH_MODE = stringPreferencesKey("auto_watch_mode")
        val AUTO_WATCH_INTERVAL_MIN = intPreferencesKey("auto_watch_interval_min")
        val LAST_AUTO_WATCH_SCAN_MS = longPreferencesKey("last_auto_watch_scan_ms")
        val LAST_AUTO_WATCH_SUMMARY = stringPreferencesKey("last_auto_watch_summary")
        val AUTO_WATCH_STOP_AT_MS = longPreferencesKey("auto_watch_stop_at_ms")
        val LAST_PICKED_SOURCE_URI = stringPreferencesKey("last_picked_source_uri")
        val LAST_PICKED_BATCH_URI = stringPreferencesKey("last_picked_batch_uri")
        val LAST_PICKED_DEST_URI = stringPreferencesKey("last_picked_dest_uri")
        val WALLPAPER_PATH = stringPreferencesKey("wallpaper_path")
        val WALLPAPER_MATCH_COLORS = booleanPreferencesKey("wallpaper_match_colors")
        val WALLPAPER_DIM_ALPHA = floatPreferencesKey("wallpaper_dim_alpha")
        val WALLPAPER_BLUR_DP = floatPreferencesKey("wallpaper_blur_dp")
        val WALLPAPER_UPDATED_AT = longPreferencesKey("wallpaper_updated_at")
        val SUBTITLE_STYLE_JSON = stringPreferencesKey("subtitle_style_json")
        val PLAYER_SKIP_OP_SECONDS = intPreferencesKey("player_skip_op_seconds")
        val PLAYER_AUTO_PLAY_NEXT = booleanPreferencesKey("player_auto_play_next")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val OLED_PURE_BLACK = booleanPreferencesKey("oled_pure_black")
        val CARD_OPACITY = floatPreferencesKey("card_opacity")
        val CARD_CORNER_RADIUS_DP = intPreferencesKey("card_corner_radius_dp")
        val LIBRARY_DENSITY = stringPreferencesKey("library_density")
        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val STARTUP_TAB = stringPreferencesKey("startup_tab")
        val UI_FONT_STYLE = stringPreferencesKey("ui_font_style")
        val APP_ICON_STYLE = stringPreferencesKey("app_icon_style")
        val AUTO_MATCH_ICON_WALLPAPER = booleanPreferencesKey("auto_match_icon_wallpaper")
        val WALLPAPER_SLOTS_JSON = stringPreferencesKey("wallpaper_slots_json")
        val WALLPAPER_ROTATION_MODE = stringPreferencesKey("wallpaper_rotation_mode")
        val WALLPAPER_LAST_ROTATED_AT = longPreferencesKey("wallpaper_last_rotated_at")
        val VAULT_LOCK_TYPE = stringPreferencesKey("vault_lock_type")
        val VAULT_SALT_BASE64 = stringPreferencesKey("vault_salt_base64")
        val VAULT_HASH_BASE64 = stringPreferencesKey("vault_hash_base64")
    }

    val settings: Flow<UserSettings> = context.animeSortDataStore.data.map { prefs ->
        UserSettings(
            sourceTreeUri = prefs[Keys.SOURCE_URI],
            destTreeUri = prefs[Keys.DEST_URI],
            sourceLabel = prefs[Keys.SOURCE_LABEL] ?: "",
            destLabel = prefs[Keys.DEST_LABEL] ?: "",
            namingTemplate = prefs[Keys.NAMING_TEMPLATE]?.let {
                runCatching { NamingTemplate.valueOf(it) }.getOrNull()
            } ?: NamingTemplate.SERIES_SXXEXX_QUALITY,
            folderStructure = prefs[Keys.FOLDER_STRUCTURE]?.let {
                runCatching { FolderStructure.valueOf(it) }.getOrNull()
            } ?: FolderStructure.SERIES_SEASON,
            moveMode = prefs[Keys.MOVE_MODE] ?: true,
            includeSubfolders = prefs[Keys.INCLUDE_SUBFOLDERS] ?: false,
            sortSubtitles = prefs[Keys.SORT_SUBTITLES] ?: true,
            translateFolderNames = prefs[Keys.TRANSLATE_FOLDER_NAMES] ?: true,
            onlineMalLookup = prefs[Keys.ONLINE_MAL_LOOKUP] ?: true,
            onlineTitleFolderOnly = prefs[Keys.ONLINE_TITLE_FOLDER_ONLY] ?: true,
            conflictPolicy = prefs[Keys.CONFLICT_POLICY]?.let {
                runCatching { ConflictPolicy.valueOf(it) }.getOrNull()
            } ?: ConflictPolicy.SKIP,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.DARK,
            autoWatchEnabled = prefs[Keys.AUTO_WATCH_ENABLED] ?: false,
            autoWatchMode = prefs[Keys.AUTO_WATCH_MODE]?.let {
                runCatching { AutoWatchMode.valueOf(it) }.getOrNull()
            } ?: AutoWatchMode.CONFIRM_AND_SORT,
            autoWatchIntervalMinutes = (prefs[Keys.AUTO_WATCH_INTERVAL_MIN] ?: 60).coerceAtLeast(15),
            lastAutoWatchScanMs = prefs[Keys.LAST_AUTO_WATCH_SCAN_MS] ?: 0L,
            lastAutoWatchSummary = prefs[Keys.LAST_AUTO_WATCH_SUMMARY] ?: "",
            autoWatchStopAtMs = prefs[Keys.AUTO_WATCH_STOP_AT_MS] ?: 0L,
            lastPickedSourceUri = prefs[Keys.LAST_PICKED_SOURCE_URI],
            lastPickedBatchUri = prefs[Keys.LAST_PICKED_BATCH_URI],
            lastPickedDestUri = prefs[Keys.LAST_PICKED_DEST_URI],
            wallpaperPath = prefs[Keys.WALLPAPER_PATH],
            wallpaperMatchColors = prefs[Keys.WALLPAPER_MATCH_COLORS] ?: true,
            wallpaperDimAlpha = (prefs[Keys.WALLPAPER_DIM_ALPHA] ?: 0.58f).coerceIn(0.15f, 0.90f),
            wallpaperBlurDp = (prefs[Keys.WALLPAPER_BLUR_DP] ?: 0f).coerceIn(0f, 24f),
            wallpaperUpdatedAt = prefs[Keys.WALLPAPER_UPDATED_AT] ?: 0L,
            subtitleStyle = SubtitleStyleSettings.fromJson(prefs[Keys.SUBTITLE_STYLE_JSON]),
            playerSkipOpSeconds = (prefs[Keys.PLAYER_SKIP_OP_SECONDS] ?: 85).coerceIn(15, 180),
            playerAutoPlayNext = prefs[Keys.PLAYER_AUTO_PLAY_NEXT] ?: true,
            accentPreset = prefs[Keys.ACCENT_PRESET]?.let {
                runCatching { AccentPreset.valueOf(it) }.getOrNull()
            } ?: AccentPreset.SAKURA,
            oledPureBlack = prefs[Keys.OLED_PURE_BLACK] ?: false,
            cardOpacity = (prefs[Keys.CARD_OPACITY] ?: 0.80f).coerceIn(0.45f, 1.0f),
            cardCornerRadiusDp = (prefs[Keys.CARD_CORNER_RADIUS_DP] ?: 16).coerceIn(6, 26),
            libraryDensity = prefs[Keys.LIBRARY_DENSITY]?.let {
                runCatching { LibraryDensity.valueOf(it) }.getOrNull()
            } ?: LibraryDensity.COZY,
            libraryViewMode = prefs[Keys.LIBRARY_VIEW_MODE]?.let {
                runCatching { LibraryViewMode.valueOf(it) }.getOrNull()
            } ?: LibraryViewMode.LIST,
            startupTab = prefs[Keys.STARTUP_TAB]?.let {
                runCatching { StartupTab.valueOf(it) }.getOrNull()
            } ?: StartupTab.SORT,
            uiFontStyle = prefs[Keys.UI_FONT_STYLE]?.let {
                runCatching { UiFontStyle.valueOf(it) }.getOrNull()
            } ?: UiFontStyle.DEFAULT,
            appIconStyle = AppIconStyle.fromName(prefs[Keys.APP_ICON_STYLE]),
            autoMatchIconToWallpaper = prefs[Keys.AUTO_MATCH_ICON_WALLPAPER] ?: true,
            wallpaperSlotsJson = prefs[Keys.WALLPAPER_SLOTS_JSON] ?: "[]",
            wallpaperRotationMode = prefs[Keys.WALLPAPER_ROTATION_MODE]?.let {
                runCatching { WallpaperRotationMode.valueOf(it) }.getOrNull()
            } ?: WallpaperRotationMode.OFF,
            wallpaperLastRotatedAt = prefs[Keys.WALLPAPER_LAST_ROTATED_AT] ?: 0L,
            vaultLockType = VaultLockType.fromName(prefs[Keys.VAULT_LOCK_TYPE]),
            vaultSaltBase64 = prefs[Keys.VAULT_SALT_BASE64] ?: "",
            vaultHashBase64 = prefs[Keys.VAULT_HASH_BASE64] ?: ""
        )
    }

    suspend fun setSourceFolder(uri: String?, label: String) {
        context.animeSortDataStore.edit { prefs ->
            if (uri == null) {
                prefs.remove(Keys.SOURCE_URI)
                prefs.remove(Keys.SOURCE_LABEL)
            } else {
                prefs[Keys.SOURCE_URI] = uri
                prefs[Keys.SOURCE_LABEL] = label
            }
        }
    }

    suspend fun setDestFolder(uri: String?, label: String) {
        context.animeSortDataStore.edit { prefs ->
            if (uri == null) {
                prefs.remove(Keys.DEST_URI)
                prefs.remove(Keys.DEST_LABEL)
            } else {
                prefs[Keys.DEST_URI] = uri
                prefs[Keys.DEST_LABEL] = label
            }
        }
    }

    suspend fun setNamingTemplate(template: NamingTemplate) {
        context.animeSortDataStore.edit { it[Keys.NAMING_TEMPLATE] = template.name }
    }

    suspend fun setFolderStructure(structure: FolderStructure) {
        context.animeSortDataStore.edit { it[Keys.FOLDER_STRUCTURE] = structure.name }
    }

    suspend fun setMoveMode(move: Boolean) {
        context.animeSortDataStore.edit { it[Keys.MOVE_MODE] = move }
    }

    suspend fun setIncludeSubfolders(include: Boolean) {
        context.animeSortDataStore.edit { it[Keys.INCLUDE_SUBFOLDERS] = include }
    }

    suspend fun setSortSubtitles(sort: Boolean) {
        context.animeSortDataStore.edit { it[Keys.SORT_SUBTITLES] = sort }
    }

    suspend fun setTranslateFolderNames(translate: Boolean) {
        context.animeSortDataStore.edit { it[Keys.TRANSLATE_FOLDER_NAMES] = translate }
    }

    suspend fun setOnlineMalLookup(enabled: Boolean) {
        context.animeSortDataStore.edit { it[Keys.ONLINE_MAL_LOOKUP] = enabled }
    }

    suspend fun setOnlineTitleFolderOnly(folderOnly: Boolean) {
        context.animeSortDataStore.edit { it[Keys.ONLINE_TITLE_FOLDER_ONLY] = folderOnly }
    }

    suspend fun setLastPickedSourceUri(uri: String?) {
        context.animeSortDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) prefs.remove(Keys.LAST_PICKED_SOURCE_URI)
            else prefs[Keys.LAST_PICKED_SOURCE_URI] = uri
        }
    }

    suspend fun setLastPickedBatchUri(uri: String?) {
        context.animeSortDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) prefs.remove(Keys.LAST_PICKED_BATCH_URI)
            else prefs[Keys.LAST_PICKED_BATCH_URI] = uri
        }
    }

    suspend fun setLastPickedDestUri(uri: String?) {
        context.animeSortDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) prefs.remove(Keys.LAST_PICKED_DEST_URI)
            else prefs[Keys.LAST_PICKED_DEST_URI] = uri
        }
    }

    suspend fun setAutoWatchStopAtMs(stopAtMs: Long) {
        context.animeSortDataStore.edit { it[Keys.AUTO_WATCH_STOP_AT_MS] = stopAtMs.coerceAtLeast(0L) }
    }

    suspend fun setConflictPolicy(policy: ConflictPolicy) {
        context.animeSortDataStore.edit { it[Keys.CONFLICT_POLICY] = policy.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.animeSortDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoWatchEnabled(enabled: Boolean) {
        context.animeSortDataStore.edit { it[Keys.AUTO_WATCH_ENABLED] = enabled }
    }

    suspend fun setAutoWatchMode(mode: AutoWatchMode) {
        context.animeSortDataStore.edit { it[Keys.AUTO_WATCH_MODE] = mode.name }
    }

    suspend fun setAutoWatchIntervalMinutes(minutes: Int) {
        context.animeSortDataStore.edit { it[Keys.AUTO_WATCH_INTERVAL_MIN] = minutes.coerceAtLeast(15) }
    }

    suspend fun setLastAutoWatchStatus(timestampMs: Long, summary: String) {
        context.animeSortDataStore.edit {
            it[Keys.LAST_AUTO_WATCH_SCAN_MS] = timestampMs
            it[Keys.LAST_AUTO_WATCH_SUMMARY] = summary
        }
    }

    suspend fun setWallpaperPath(path: String?) {
        context.animeSortDataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.WALLPAPER_PATH)
                prefs[Keys.WALLPAPER_UPDATED_AT] = System.currentTimeMillis()
            } else {
                prefs[Keys.WALLPAPER_PATH] = path
                prefs[Keys.WALLPAPER_UPDATED_AT] = System.currentTimeMillis()
            }
        }
    }

    suspend fun setWallpaperMatchColors(match: Boolean) {
        context.animeSortDataStore.edit { it[Keys.WALLPAPER_MATCH_COLORS] = match }
    }

    suspend fun setWallpaperDimAlpha(alpha: Float) {
        context.animeSortDataStore.edit { it[Keys.WALLPAPER_DIM_ALPHA] = alpha.coerceIn(0.15f, 0.90f) }
    }

    suspend fun setWallpaperBlurDp(blurDp: Float) {
        context.animeSortDataStore.edit { it[Keys.WALLPAPER_BLUR_DP] = blurDp.coerceIn(0f, 24f) }
    }

    suspend fun setSubtitleStyle(style: SubtitleStyleSettings) {
        context.animeSortDataStore.edit { it[Keys.SUBTITLE_STYLE_JSON] = style.clamped().toJson() }
    }

    suspend fun setPlayerSkipOpSeconds(seconds: Int) {
        context.animeSortDataStore.edit { it[Keys.PLAYER_SKIP_OP_SECONDS] = seconds.coerceIn(15, 180) }
    }

    suspend fun setPlayerAutoPlayNext(enabled: Boolean) {
        context.animeSortDataStore.edit { it[Keys.PLAYER_AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.animeSortDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun setOledPureBlack(enabled: Boolean) {
        context.animeSortDataStore.edit { it[Keys.OLED_PURE_BLACK] = enabled }
    }

    suspend fun setCardOpacity(opacity: Float) {
        context.animeSortDataStore.edit { it[Keys.CARD_OPACITY] = opacity.coerceIn(0.45f, 1.0f) }
    }

    suspend fun setCardCornerRadiusDp(radiusDp: Int) {
        context.animeSortDataStore.edit { it[Keys.CARD_CORNER_RADIUS_DP] = radiusDp.coerceIn(6, 26) }
    }

    suspend fun setLibraryDensity(density: LibraryDensity) {
        context.animeSortDataStore.edit { it[Keys.LIBRARY_DENSITY] = density.name }
    }

    suspend fun setLibraryViewMode(mode: LibraryViewMode) {
        context.animeSortDataStore.edit { it[Keys.LIBRARY_VIEW_MODE] = mode.name }
    }

    suspend fun setStartupTab(tab: StartupTab) {
        context.animeSortDataStore.edit { it[Keys.STARTUP_TAB] = tab.name }
    }

    suspend fun setUiFontStyle(style: UiFontStyle) {
        context.animeSortDataStore.edit { it[Keys.UI_FONT_STYLE] = style.name }
    }

    suspend fun setAppIconStyle(style: AppIconStyle) {
        context.animeSortDataStore.edit { it[Keys.APP_ICON_STYLE] = style.name }
    }

    suspend fun setAutoMatchIconToWallpaper(enabled: Boolean) {
        context.animeSortDataStore.edit { it[Keys.AUTO_MATCH_ICON_WALLPAPER] = enabled }
    }

    suspend fun setWallpaperSlots(slots: List<WallpaperSlot>) {
        context.animeSortDataStore.edit {
            it[Keys.WALLPAPER_SLOTS_JSON] = WallpaperSlot.serializeList(slots)
        }
    }

    suspend fun setWallpaperRotationMode(mode: WallpaperRotationMode) {
        context.animeSortDataStore.edit { it[Keys.WALLPAPER_ROTATION_MODE] = mode.name }
    }

    suspend fun setWallpaperLastRotatedAt(timestampMs: Long) {
        context.animeSortDataStore.edit { it[Keys.WALLPAPER_LAST_ROTATED_AT] = timestampMs }
    }

    suspend fun setVaultLock(lockType: VaultLockType, saltBase64: String, hashBase64: String) {
        context.animeSortDataStore.edit {
            it[Keys.VAULT_LOCK_TYPE] = lockType.name
            it[Keys.VAULT_SALT_BASE64] = saltBase64
            it[Keys.VAULT_HASH_BASE64] = hashBase64
        }
    }

    suspend fun clearVaultLock() {
        context.animeSortDataStore.edit {
            it.remove(Keys.VAULT_LOCK_TYPE)
            it.remove(Keys.VAULT_SALT_BASE64)
            it.remove(Keys.VAULT_HASH_BASE64)
        }
    }
}
