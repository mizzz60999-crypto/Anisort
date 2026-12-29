package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sort_history")
data class SortHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalName: String,
    val originalParentUri: String,
    val destinationRelativePath: String,
    val destinationFileUri: String,
    val seriesTitle: String,
    val episodeBadge: String,
    val sizeBytes: Long,
    val operation: String, // "MOVED", "COPIED", "UNDONE", "FAILED"
    val errorMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val batchId: String = ""
)

@Entity(tableName = "alias_rules")
data class AliasRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pattern: String,
    val canonicalTitle: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ignore_rules")
data class IgnoreRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pattern: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mal_cache")
data class MalCacheEntity(
    @PrimaryKey val queryKey: String,
    val malId: Int? = null,
    val titleRomaji: String? = null,
    val titleEnglish: String? = null,
    val rootTitle: String? = null,
    val seasonNumber: Int? = null,
    val imageUrl: String? = null,
    val type: String? = null,
    val episodes: Int? = null,
    val score: Double? = null,
    val sourceProvider: String? = null,
    val notFound: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_watch_items")
data class PendingWatchEntity(
    @PrimaryKey val fileUri: String,
    val parentUri: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val seriesTitle: String,
    val rawTitle: String,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeBadge: String,
    val mediaKind: String,
    val resolution: String? = null,
    val sourceTag: String? = null,
    val destinationPreview: String,
    val confidenceScore: Int,
    val posterUrl: String? = null,
    val detectedAt: Long = System.currentTimeMillis(),
    val dismissed: Boolean = false
)

@Entity(tableName = "watched_episodes")
data class WatchedEpisodeEntity(
    @PrimaryKey val episodeKey: String,
    val seriesName: String,
    val fileName: String,
    val watchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "series_rules")
data class SeriesRuleEntity(
    @PrimaryKey val seriesKey: String,
    val seriesName: String,
    val keepOriginalTitle: Boolean = false,
    val forcedSeason: Int? = null,
    val ignoredGroups: String = "",
    val autoSortSilently: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playback_positions")
data class PlaybackPositionEntity(
    @PrimaryKey val episodeKey: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "trash_items")
data class TrashItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalFileUri: String,
    val originalSeriesName: String,
    val originalRelativeFolder: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localTrashPath: String,
    val deletedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = deletedAt + 24L * 60L * 60L * 1000L
)

@Entity(tableName = "video_playback_prefs")
data class VideoPlaybackPrefsEntity(
    @PrimaryKey val episodeKey: String,
    val volumeBoostPercent: Int = 100,
    val brightnessLevel: Float = -1f, // -1f means use system/default
    val playbackSpeed: Float = 1.0f,
    val aspectRatioMode: String = "FIT",
    val subtitleDelayMs: Long = 0L,
    val privacyFocusEnabled: Boolean = false,
    val spatial3dEnabled: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seriesName: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val encryptedPath: String,
    val saltBase64: String,
    val ivBase64: String,
    val originalRelativeFolder: String,
    val hiddenAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "anime_details_cache")
data class AnimeDetailsCacheEntity(
    @PrimaryKey val queryKey: String,
    val malId: Int? = null,
    val titleEnglish: String? = null,
    val titleRomaji: String? = null,
    val synopsis: String? = null,
    val score: Double? = null,
    val episodes: Int? = null,
    val status: String? = null,
    val year: Int? = null,
    val season: String? = null,
    val studios: String? = null,
    val genres: String? = null,
    val rating: String? = null,
    val imageUrl: String? = null,
    val durationMinutes: Int? = null,
    val mediaType: String? = null,
    val sourceProvider: String? = null,
    val fetchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "skip_times_cache")
data class SkipTimesCacheEntity(
    @PrimaryKey val cacheKey: String,
    val malId: Int,
    val episodeNumber: Int,
    val opStartSec: Double? = null,
    val opEndSec: Double? = null,
    val edStartSec: Double? = null,
    val edEndSec: Double? = null,
    val notFound: Boolean = false,
    val fetchedAt: Long = System.currentTimeMillis()
)
