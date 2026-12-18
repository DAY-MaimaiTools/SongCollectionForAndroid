package com.day.songcollection

import android.app.Application
import com.day.songcollection.data.AppPreferences
import com.day.songcollection.data.AssetDataManager
import com.day.songcollection.data.ChartStatsRepository
import com.day.songcollection.data.CollectionRepository
import com.day.songcollection.data.DxRatingTagRepository
import com.day.songcollection.data.LocalJsonStore
import com.day.songcollection.data.LxnsOAuthService
import com.day.songcollection.data.ScoreRepository
import com.day.songcollection.data.SongCatalogStore
import com.day.songcollection.data.SongCatalogUpdate
import com.day.songcollection.data.SongRepository
import com.day.songcollection.search.LuceneSongSearcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File

class SongCollectionApp : Application() {
    lateinit var jsonStore: LocalJsonStore
        private set
    lateinit var prefs: AppPreferences
        private set
    lateinit var lxnsOAuth: LxnsOAuthService
        private set
    lateinit var songRepository: SongRepository
        private set
    lateinit var collectionRepository: CollectionRepository
        private set
    lateinit var scoreRepository: ScoreRepository
        private set
    lateinit var chartStatsRepository: ChartStatsRepository
        private set
    lateinit var searcher: LuceneSongSearcher
        private set
    lateinit var catalogStore: SongCatalogStore
        private set
    lateinit var tagRepository: DxRatingTagRepository
        private set

    override fun onCreate() {
        super.onCreate()
        jsonStore = LocalJsonStore(filesDir)
        prefs = AppPreferences.create(this)
        lxnsOAuth = LxnsOAuthService(prefs)
        // ponytail: blocking seed on first launch; splash/async if startup jank shows up
        runBlocking(Dispatchers.IO) {
            prefs.load()
            songRepository = SongRepository(
                store = jsonStore,
                defaultJson = {
                    assets.open("data/song_data_default.json").bufferedReader().use { it.readText() }
                },
                prefs = prefs
            )
            songRepository.ensureLoaded()
            collectionRepository = CollectionRepository(jsonStore)
            collectionRepository.ensureLoaded()
            scoreRepository = ScoreRepository(jsonStore, songRepository, prefs)
            scoreRepository.ensureLoaded()
            chartStatsRepository = ChartStatsRepository(jsonStore)
            chartStatsRepository.ensureLoaded()
            searcher = LuceneSongSearcher(
                indexDir = File(filesDir, "search-index"),
                loadSongs = { songRepository.getAllSongs() },
                songDataVersion = { songRepository.version }
            )
            searcher.ensureReady(songRepository.getAllSongs(), songRepository.version)
            tagRepository = DxRatingTagRepository(jsonStore) { AssetDataManager.loadTagIndex(this@SongCollectionApp) }
            catalogStore = SongCatalogStore(
                context = this@SongCollectionApp,
                songRepository = songRepository,
                scoreRepository = scoreRepository,
                chartStatsRepository = chartStatsRepository
            )
            catalogStore.rebuildCatalogUi()
        }
        CoroutineScope(Dispatchers.IO).launch { tagRepository.refresh() }
    }

    suspend fun updateCatalog(): Result<SongCatalogUpdate> {
        val updated = songRepository.updateSongFromApi()
        if (updated.getOrNull()?.changed == true) {
            searcher.rebuild(songRepository.getAllSongs())
            catalogStore.rebuildCatalogUi()
        }
        return updated
    }

    override fun onTerminate() {
        if (this::searcher.isInitialized) searcher.close()
        super.onTerminate()
    }
}
