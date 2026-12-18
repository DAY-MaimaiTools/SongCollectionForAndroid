package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.data.DxRatingLevelHistory
import com.day.songcollection.data.HistoricalLevel
import com.day.songcollection.data.model.ScoreSource
import com.day.songcollection.data.scoreUniId
import com.day.songcollection.data.toFishStyleId
import com.day.songcollection.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class SongDetailUiState(
    val selectedDifficulty: Difficulty = Difficulty.MASTER,
    val selectedChartType: ChartType = ChartType.DX,
    val selectedSource: ScoreSource = ScoreSource.EMPTY,
    val selectableSources: List<ScoreSource> = emptyList(),
    val scoreVersion: Long = 0,
    val switchingSource: Boolean = false
)

class SongDetailViewModel(
    application: Application = Application()
) : AndroidViewModel(application) {

    private fun app(): SongCollectionApp? = getApplication<Application>() as? SongCollectionApp

    private val _uiState = MutableStateFlow(SongDetailUiState())
    val uiState: StateFlow<SongDetailUiState> = _uiState.asStateFlow()
    val tagIndex: StateFlow<TagIndex> = app()?.tagRepository?.index ?: MutableStateFlow(TagIndex())

    init {
        val app = app()
        if (app != null) {
            viewModelScope.launch {
                app.catalogStore.scoreVersion.collect { version ->
                    _uiState.update {
                        it.copy(
                            selectedSource = app.scoreRepository.selected,
                            selectableSources = app.scoreRepository.selectableSources(),
                            scoreVersion = version
                        )
                    }
                }
            }
        }
    }

    fun selectSource(source: ScoreSource, onMessage: (String) -> Unit) {
        val app = app() ?: return
        val state = _uiState.value
        if (state.switchingSource || source == state.selectedSource || source !in state.selectableSources) return
        _uiState.update { it.copy(switchingSource = true) }
        viewModelScope.launch {
            try {
                app.scoreRepository.setSelected(source)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onMessage("无法保存成绩数据源，请重试")
            } finally {
                app.catalogStore.notifyScoresChanged()
                _uiState.update { it.copy(switchingSource = false) }
            }
        }
    }

    fun bindSong(song: Song) {
        val score = song.userScore
        if (score != null) {
            _uiState.update {
                it.copy(selectedDifficulty = score.difficulty, selectedChartType = score.chartType)
            }
            return
        }
        val type = when {
            song.hasChartType(ChartType.DX) -> ChartType.DX
            song.hasChartType(ChartType.STANDARD) -> ChartType.STANDARD
            else -> song.charts.firstOrNull()?.chartType ?: ChartType.DX
        }
        val diff = song.chart(type, Difficulty.MASTER)?.difficulty
            ?: song.charts.firstOrNull { it.chartType == type }?.difficulty
            ?: Difficulty.MASTER
        _uiState.update { it.copy(selectedChartType = type, selectedDifficulty = diff) }
    }

    fun setDifficulty(song: Song, diff: Difficulty) {
        if (song.chart(_uiState.value.selectedChartType, diff) != null) {
            _uiState.update { it.copy(selectedDifficulty = diff) }
        }
    }

    fun setChartType(song: Song, type: ChartType) {
        val currentDiff = _uiState.value.selectedDifficulty
        val nextDiff = if (song.chart(type, currentDiff) != null) {
            currentDiff
        } else {
            song.charts.firstOrNull { it.chartType == type }?.difficulty ?: currentDiff
        }
        _uiState.update { it.copy(selectedChartType = type, selectedDifficulty = nextDiff) }
    }

    fun scoreForChart(song: Song, type: ChartType, diff: Difficulty): UserScore? =
        app()?.catalogStore?.scoreForChart(song, type, diff)

    fun chartTagGroups(index: TagIndex, song: Song, chart: Chart?): List<Pair<TagGroupItem, List<TagItem>>> {
        if (chart == null) return emptyList()
        return index.groupsFor(song.title, chart, dxRatingInternalId(song, chart))
    }

    fun chartLevelHistory(index: TagIndex, song: Song, chart: Chart?): List<HistoricalLevel> {
        if (chart == null) return emptyList()
        val values = index.levelHistoryFor(chart, dxRatingInternalId(song, chart))
        return DxRatingLevelHistory.entries(values, app()?.catalogStore?.metadata?.versions.orEmpty())
    }

    private fun dxRatingInternalId(song: Song, chart: Chart): Int? =
        if (chart.chartType == ChartType.UTAGE) {
            chart.diffId?.takeIf { app()?.catalogStore?.isUniqueUtageId(it) == true }
        } else {
            song.id.toIntOrNull()?.let { toFishStyleId(it, chart.chartType.toScoreType()) }
        }

    fun addScoreToCollection(collectionName: String, song: Song, chart: Chart): String? {
        val app = app() ?: return null
        val id = if (chart.chartType == ChartType.UTAGE) {
            chart.diffId ?: song.id.toIntOrNull()
        } else {
            song.id.toIntOrNull()
        } ?: return null
        val scoreId = scoreUniId(id, chart.chartType.toScoreType(), chart.levelIndex)
        if (!app.collectionRepository.addScore(collectionName, scoreId)) {
            return "添加失败，该曲目已在合集当中"
        }
        app.catalogStore.notifyCollectionsChanged()
        val played = scoreForChart(song, chart.chartType, chart.difficulty)?.isPlayed == true
        return if (played) {
            "已成功添加至合集「$collectionName」"
        } else {
            "已以未游玩状态添加至合集「$collectionName」"
        }
    }
}
