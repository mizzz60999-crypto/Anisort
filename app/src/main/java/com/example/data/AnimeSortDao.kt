package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SortHistoryDao {
    @Query("SELECT * FROM sort_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<SortHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SortHistoryEntity): Long

    @Query("UPDATE sort_history SET operation = :operation WHERE id = :id")
    suspend fun updateOperation(id: Long, operation: String)

    @Query("DELETE FROM sort_history")
    suspend fun clearAll()
}

@Dao
interface AliasRuleDao {
    @Query("SELECT * FROM alias_rules ORDER BY pattern ASC")
    fun observeAll(): Flow<List<AliasRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: AliasRuleEntity): Long

    @Query("DELETE FROM alias_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface IgnoreRuleDao {
    @Query("SELECT * FROM ignore_rules ORDER BY pattern ASC")
    fun observeAll(): Flow<List<IgnoreRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: IgnoreRuleEntity): Long

    @Query("DELETE FROM ignore_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MalCacheDao {
    @Query("SELECT * FROM mal_cache WHERE queryKey = :queryKey LIMIT 1")
    suspend fun getByKey(queryKey: String): MalCacheEntity?

    @Query("SELECT * FROM mal_cache WHERE notFound = 0 AND imageUrl IS NOT NULL")
    fun observeFound(): Flow<List<MalCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MalCacheEntity)

    @Query("DELETE FROM mal_cache")
    suspend fun clearAll()
}

@Dao
interface PendingWatchDao {
    @Query("SELECT * FROM pending_watch_items WHERE dismissed = 0 ORDER BY detectedAt DESC")
    fun observeActive(): Flow<List<PendingWatchEntity>>

    @Query("SELECT * FROM pending_watch_items WHERE dismissed = 0 ORDER BY detectedAt DESC")
    suspend fun getActiveList(): List<PendingWatchEntity>

    @Query("SELECT fileUri FROM pending_watch_items")
    suspend fun getAllUris(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoreExisting(items: List<PendingWatchEntity>)

    @Query("UPDATE pending_watch_items SET dismissed = 1 WHERE fileUri = :fileUri")
    suspend fun markDismissed(fileUri: String)

    @Query("UPDATE pending_watch_items SET dismissed = 1 WHERE dismissed = 0")
    suspend fun markAllActiveDismissed()

    @Query("DELETE FROM pending_watch_items WHERE fileUri = :fileUri")
    suspend fun deleteByUri(fileUri: String)

    @Query("DELETE FROM pending_watch_items WHERE dismissed = 0")
    suspend fun clearActive()

    @Query("DELETE FROM pending_watch_items")
    suspend fun clearAll()
}

@Dao
interface WatchedEpisodeDao {
    @Query("SELECT * FROM watched_episodes ORDER BY watchedAt DESC")
    fun observeAll(): Flow<List<WatchedEpisodeEntity>>

    @Query("SELECT * FROM watched_episodes")
    suspend fun getAll(): List<WatchedEpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchedEpisodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<WatchedEpisodeEntity>)

    @Query("DELETE FROM watched_episodes WHERE episodeKey = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM watched_episodes")
    suspend fun clearAll()
}

@Dao
interface SeriesRuleDao {
    @Query("SELECT * FROM series_rules ORDER BY seriesName ASC")
    fun observeAll(): Flow<List<SeriesRuleEntity>>

    @Query("SELECT * FROM series_rules")
    suspend fun getAll(): List<SeriesRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: SeriesRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<SeriesRuleEntity>)

    @Query("DELETE FROM series_rules WHERE seriesKey = :seriesKey")
    suspend fun deleteByKey(seriesKey: String)

    @Query("DELETE FROM series_rules")
    suspend fun clearAll()
}

@Dao
interface PlaybackPositionDao {
    @Query("SELECT * FROM playback_positions")
    fun observeAll(): Flow<List<PlaybackPositionEntity>>

    @Query("SELECT * FROM playback_positions WHERE episodeKey = :key LIMIT 1")
    suspend fun getByKey(key: String): PlaybackPositionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PlaybackPositionEntity)

    @Query("DELETE FROM playback_positions WHERE episodeKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface TrashItemDao {
    @Query("SELECT * FROM trash_items ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<TrashItemEntity>>

    @Query("SELECT * FROM trash_items ORDER BY deletedAt DESC")
    suspend fun getAll(): List<TrashItemEntity>

    @Query("SELECT * FROM trash_items WHERE expiresAt <= :nowMs")
    suspend fun getExpired(nowMs: Long): List<TrashItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TrashItemEntity): Long

    @Query("DELETE FROM trash_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trash_items")
    suspend fun clearAll()
}

@Dao
interface VideoPlaybackPrefsDao {
    @Query("SELECT * FROM video_playback_prefs")
    fun observeAll(): Flow<List<VideoPlaybackPrefsEntity>>

    @Query("SELECT * FROM video_playback_prefs WHERE episodeKey = :key LIMIT 1")
    suspend fun getByKey(key: String): VideoPlaybackPrefsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(prefs: VideoPlaybackPrefsEntity)

    @Query("DELETE FROM video_playback_prefs WHERE episodeKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface VaultItemDao {
    @Query("SELECT * FROM vault_items ORDER BY hiddenAt DESC")
    fun observeAll(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items ORDER BY hiddenAt DESC")
    suspend fun getAll(): List<VaultItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VaultItemEntity): Long

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM vault_items")
    suspend fun clearAll()
}

@Dao
interface AnimeDetailsCacheDao {
    @Query("SELECT * FROM anime_details_cache WHERE queryKey = :key LIMIT 1")
    suspend fun getByKey(key: String): AnimeDetailsCacheEntity?

    @Query("SELECT * FROM anime_details_cache ORDER BY fetchedAt DESC")
    fun observeAll(): Flow<List<AnimeDetailsCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: AnimeDetailsCacheEntity)

    @Query("DELETE FROM anime_details_cache")
    suspend fun clearAll()
}

@Dao
interface SkipTimesCacheDao {
    @Query("SELECT * FROM skip_times_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getByKey(key: String): SkipTimesCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SkipTimesCacheEntity)
}
