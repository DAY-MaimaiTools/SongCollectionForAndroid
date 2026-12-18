package com.day.songcollection.data

import android.content.Context
import com.day.songcollection.model.*
import com.day.songcollection.data.model.ScoreSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StaticMetadata(
    val versions: List<VersionItem> = emptyList(),
    val genres: List<GenreItem> = emptyList(),
    val mapRegions: List<MapRegionItem> = emptyList()
)

/**
 * 负责曲库 UI 映射缓存、静态元数据与跨页面数据变更通知。
 * 替代原先堆叠在 MainViewModel 中的数据承载与同步逻辑。
 */
class SongCatalogStore(
    context: Context,
    private val songRepository: SongRepository,
    private val scoreRepository: ScoreRepository,
    private val chartStatsRepository: ChartStatsRepository
) {
    val metadata: StaticMetadata = StaticMetadata(
        versions = AssetDataManager.loadVersions(context),
        genres = AssetDataManager.loadGenres(context),
        mapRegions = AssetDataManager.loadMapRegions(context)
    )

    private val _catalogVersion = MutableStateFlow(0L)
    val catalogVersion: StateFlow<Long> = _catalogVersion.asStateFlow()

    private val _scoreVersion = MutableStateFlow(0L)
    val scoreVersion: StateFlow<Long> = _scoreVersion.asStateFlow()

    private val _collectionVersion = MutableStateFlow(0L)
    val collectionVersion: StateFlow<Long> = _collectionVersion.asStateFlow()

    @Volatile
    private var catalogUi: Map<Int, Song> = emptyMap()

    @Volatile
    private var ambiguousUtageIds: Set<Int> = emptySet()

    private val _allSongCharts = MutableStateFlow<List<BatchImportChartItem>>(emptyList())
    val allSongCharts: StateFlow<List<BatchImportChartItem>> = _allSongCharts.asStateFlow()

    fun rebuildCatalogUi() {
        val songs = songRepository.getAllSongs()
        ambiguousUtageIds = songs.asSequence().flatMap { it.difficulties.utage }
            .mapNotNull { it.diffId }.groupingBy { it }.eachCount()
            .filterValues { it > 1 }.keys
        catalogUi = songs.associate {
            it.id to it.toUiSong(fitOf = chartStatsRepository::get)
        }
        _allSongCharts.value = AssetDataManager.chartsFromCatalog(songs)
        _catalogVersion.value++
    }

    fun getUiSong(id: Int): Song? = catalogUi[id]

    fun isUniqueUtageId(id: Int): Boolean = id !in ambiguousUtageIds

    fun totalSongCount(): Int = catalogUi.size.takeIf { it > 0 } ?: songRepository.getAllSongs().size

    fun buildCollectionEntries(ids: Set<String>): List<Song> {
        val out = ArrayList<Song>(ids.size)
        for (scoreId in ids) {
            val catalog = songRepository.getSongByScoreId(scoreId) ?: continue
            val parts = parseScoreId(scoreId)
            val stored = scoreRepository.getScore(scoreId)
            val score = stored ?: parts?.let { ScoreRepository.unplayed(catalog, it) }
            out.add(catalog.toUiSong(score, scoreId, chartStatsRepository::get))
        }
        return out
    }

    fun scoreForChart(song: Song, type: ChartType, diff: Difficulty): UserScore? {
        val chart = song.chart(type, diff) ?: return null
        val lookupId = if (type == ChartType.UTAGE) chart.diffId ?: song.id.toIntOrNull() else song.id.toIntOrNull()
        lookupId ?: return null
        val stored = scoreRepository.getScore(lookupId, type.toScoreType(), chart.levelIndex)
        return stored?.toUserScore(chart)
    }

    fun scoresForSong(song: Song): List<TagScore> {
        val id = song.id.toIntOrNull() ?: return emptyList()
        return scoreRepository.scoresForSong(id).map { TagScore(it.levelIndex, it.achievements) }
    }

    fun hasScoreSource(): Boolean =
        scoreRepository.selected != ScoreSource.EMPTY && scoreRepository.current().list.isNotEmpty()

    fun notifyScoresChanged() {
        _scoreVersion.value++
    }

    fun notifyCollectionsChanged() {
        _collectionVersion.value++
    }
}
