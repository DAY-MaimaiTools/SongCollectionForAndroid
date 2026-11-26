package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.data.scoreUniId
import com.day.songcollection.model.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class SongDetailUiState(
    val selectedDifficulty: Difficulty = Difficulty.MASTER,
    val selectedChartType: ChartType = ChartType.DX,
    val selectedSource: String = "empty"
)

class SongDetailViewModel(
    application: Application = Application()
) : AndroidViewModel(application) {

    private fun app(): SongCollectionApp? = getApplication<Application>() as? SongCollectionApp

    private val _uiState = MutableStateFlow(
        SongDetailUiState(selectedSource = app()?.scoreRepository?.selected?.key ?: "empty")
    )
    val uiState: StateFlow<SongDetailUiState> = _uiState.asStateFlow()

    init {
        val app = app()
        if (app != null) {
            viewModelScope.launch {
                app.catalogStore.scoreVersion.drop(1).collect {
                    _uiState.update { it.copy(selectedSource = app.scoreRepository.selected.key) }
                }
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

    fun chartTagGroups(title: String, type: ChartType, diff: Difficulty): List<Pair<TagGroupItem, List<TagItem>>> =
        app()?.catalogStore?.metadata?.tagIndex?.groupsFor(title, type, diff).orEmpty()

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
