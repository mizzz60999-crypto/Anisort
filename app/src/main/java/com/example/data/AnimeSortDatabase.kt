package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SortHistoryEntity::class,
        AliasRuleEntity::class,
        IgnoreRuleEntity::class,
        MalCacheEntity::class,
        PendingWatchEntity::class,
        WatchedEpisodeEntity::class,
        SeriesRuleEntity::class,
        PlaybackPositionEntity::class,
        TrashItemEntity::class,
        VideoPlaybackPrefsEntity::class,
        VaultItemEntity::class,
        AnimeDetailsCacheEntity::class,
        SkipTimesCacheEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class AnimeSortDatabase : RoomDatabase() {
    abstract fun sortHistoryDao(): SortHistoryDao
    abstract fun aliasRuleDao(): AliasRuleDao
    abstract fun ignoreRuleDao(): IgnoreRuleDao
    abstract fun malCacheDao(): MalCacheDao
    abstract fun pendingWatchDao(): PendingWatchDao
    abstract fun watchedEpisodeDao(): WatchedEpisodeDao
    abstract fun seriesRuleDao(): SeriesRuleDao
    abstract fun playbackPositionDao(): PlaybackPositionDao
    abstract fun trashItemDao(): TrashItemDao
    abstract fun videoPlaybackPrefsDao(): VideoPlaybackPrefsDao
    abstract fun vaultItemDao(): VaultItemDao
    abstract fun animeDetailsCacheDao(): AnimeDetailsCacheDao
    abstract fun skipTimesCacheDao(): SkipTimesCacheDao

    companion object {
        @Volatile
        private var instance: AnimeSortDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mal_cache` (
                        `queryKey` TEXT NOT NULL,
                        `malId` INTEGER,
                        `titleRomaji` TEXT,
                        `titleEnglish` TEXT,
                        `imageUrl` TEXT,
                        `type` TEXT,
                        `episodes` INTEGER,
                        `score` REAL,
                        `notFound` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`queryKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `mal_cache` ADD COLUMN `rootTitle` TEXT")
                db.execSQL("ALTER TABLE `mal_cache` ADD COLUMN `seasonNumber` INTEGER")
                db.execSQL("ALTER TABLE `mal_cache` ADD COLUMN `sourceProvider` TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_watch_items` (
                        `fileUri` TEXT NOT NULL,
                        `parentUri` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `seriesTitle` TEXT NOT NULL,
                        `rawTitle` TEXT NOT NULL,
                        `season` INTEGER,
                        `episode` INTEGER,
                        `episodeBadge` TEXT NOT NULL,
                        `mediaKind` TEXT NOT NULL,
                        `resolution` TEXT,
                        `sourceTag` TEXT,
                        `destinationPreview` TEXT NOT NULL,
                        `confidenceScore` INTEGER NOT NULL,
                        `posterUrl` TEXT,
                        `detectedAt` INTEGER NOT NULL,
                        `dismissed` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`fileUri`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sort_history` ADD COLUMN `batchId` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watched_episodes` (
                        `episodeKey` TEXT NOT NULL,
                        `seriesName` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `watchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`episodeKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `series_rules` (
                        `seriesKey` TEXT NOT NULL,
                        `seriesName` TEXT NOT NULL,
                        `keepOriginalTitle` INTEGER NOT NULL DEFAULT 0,
                        `forcedSeason` INTEGER,
                        `ignoredGroups` TEXT NOT NULL DEFAULT '',
                        `autoSortSilently` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`seriesKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playback_positions` (
                        `episodeKey` TEXT NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`episodeKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trash_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `originalFileUri` TEXT NOT NULL,
                        `originalSeriesName` TEXT NOT NULL,
                        `originalRelativeFolder` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `localTrashPath` TEXT NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `expiresAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `video_playback_prefs` (
                        `episodeKey` TEXT NOT NULL,
                        `volumeBoostPercent` INTEGER NOT NULL DEFAULT 100,
                        `brightnessLevel` REAL NOT NULL DEFAULT -1.0,
                        `playbackSpeed` REAL NOT NULL DEFAULT 1.0,
                        `aspectRatioMode` TEXT NOT NULL DEFAULT 'FIT',
                        `subtitleDelayMs` INTEGER NOT NULL DEFAULT 0,
                        `privacyFocusEnabled` INTEGER NOT NULL DEFAULT 0,
                        `spatial3dEnabled` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`episodeKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vault_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `seriesName` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `encryptedPath` TEXT NOT NULL,
                        `saltBase64` TEXT NOT NULL,
                        `ivBase64` TEXT NOT NULL,
                        `originalRelativeFolder` TEXT NOT NULL,
                        `hiddenAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `anime_details_cache` (
                        `queryKey` TEXT NOT NULL,
                        `malId` INTEGER,
                        `titleEnglish` TEXT,
                        `titleRomaji` TEXT,
                        `synopsis` TEXT,
                        `score` REAL,
                        `episodes` INTEGER,
                        `status` TEXT,
                        `year` INTEGER,
                        `season` TEXT,
                        `studios` TEXT,
                        `genres` TEXT,
                        `rating` TEXT,
                        `imageUrl` TEXT,
                        `durationMinutes` INTEGER,
                        `mediaType` TEXT,
                        `sourceProvider` TEXT,
                        `fetchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`queryKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `skip_times_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `malId` INTEGER NOT NULL,
                        `episodeNumber` INTEGER NOT NULL,
                        `opStartSec` REAL,
                        `opEndSec` REAL,
                        `edStartSec` REAL,
                        `edEndSec` REAL,
                        `notFound` INTEGER NOT NULL DEFAULT 0,
                        `fetchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AnimeSortDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AnimeSortDatabase::class.java,
                    "animesort.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .build()
                    .also { instance = it }
            }
        }
    }
}
