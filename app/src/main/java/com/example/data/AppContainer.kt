package com.example.data

import android.content.Context

class AppContainer(context: Context) {
    private val database = AnimeSortDatabase.getInstance(context)
    private val preferencesRepository = PreferencesRepository(context)
    private val safFileManager = SafFileManager(context)
    private val malLookupService = MalOnlineLookupService(database.malCacheDao())
    private val aniSkipService = AniSkipService(database.skipTimesCacheDao())
    private val animeDetailsService = AnimeDetailsService(database.animeDetailsCacheDao())
    private val vaultCryptoManager = VaultCryptoManager(context.applicationContext)
    private val trashManager = TrashManager(
        context = context.applicationContext,
        trashDao = database.trashItemDao(),
        safManager = safFileManager
    )
    val zipExtractor = ZipExtractor(context)
    val backupRestoreManager = BackupRestoreManager(
        context = context.applicationContext,
        preferences = preferencesRepository,
        aliasDao = database.aliasRuleDao(),
        ignoreDao = database.ignoreRuleDao(),
        seriesRuleDao = database.seriesRuleDao(),
        watchedDao = database.watchedEpisodeDao(),
        historyDao = database.sortHistoryDao()
    )

    val repository = AnimeSortRepository(
        appContext = context.applicationContext,
        historyDao = database.sortHistoryDao(),
        aliasDao = database.aliasRuleDao(),
        ignoreDao = database.ignoreRuleDao(),
        malCacheDao = database.malCacheDao(),
        pendingWatchDao = database.pendingWatchDao(),
        watchedDao = database.watchedEpisodeDao(),
        seriesRuleDao = database.seriesRuleDao(),
        playbackPositionDao = database.playbackPositionDao(),
        trashItemDao = database.trashItemDao(),
        videoPlaybackPrefsDao = database.videoPlaybackPrefsDao(),
        vaultItemDao = database.vaultItemDao(),
        malLookupService = malLookupService,
        aniSkipService = aniSkipService,
        animeDetailsService = animeDetailsService,
        vaultCryptoManager = vaultCryptoManager,
        trashManager = trashManager,
        preferences = preferencesRepository,
        safManager = safFileManager,
        zipExtractor = zipExtractor,
        backupRestoreManager = backupRestoreManager
    )
}
