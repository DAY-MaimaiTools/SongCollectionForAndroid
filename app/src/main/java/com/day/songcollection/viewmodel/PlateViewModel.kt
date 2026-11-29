package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.data.PlateGroupMode
import com.day.songcollection.data.PlateKind
import com.day.songcollection.data.PlateProgressCalculator
import com.day.songcollection.data.PlateProgressResult
import com.day.songcollection.data.PlateTableGroup
import com.day.songcollection.data.PlateVersionOption
import com.day.songcollection.data.toUserScore
import com.day.songcollection.model.ChartType
import com.day.songcollection.model.Difficulty
import com.day.songcollection.model.Song
import com.day.songcollection.model.toScoreType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

data class PlateUiState(
    val versionOptions: List<PlateVersionOption> = emptyList(),
    val selectedVersion: PlateVersionOption? = null,
    val selectedKind: PlateKind = PlateKind.JI,
    /** null 表示「全部难度」 */
    val selectedDifficulty: Difficulty? = Difficulty.MASTER,
    val groupMode: PlateGroupMode = PlateGroupMode.LEVEL,
    val hideCompleted: Boolean = false,
    val showVersionPicker: Boolean = false
)

class PlateViewModel(
    application: Application = Application()
) : AndroidViewModel(application) {

    private fun app(): SongCollectionApp? = getApplication<Application>() as? SongCollectionApp

    private val initialOptions = PlateProgressCalculator.buildVersionOptions(
        app()?.catalogStore?.metadata?.versions.orEmpty()
    )

    private val defaultVersion = initialOptions.lastOrNull { it.key != "舞" } ?: initialOptions.firstOrNull()

    private val _uiState = MutableStateFlow(
        PlateUiState(
            versionOptions = initialOptions,
            selectedVersion = defaultVersion,
            selectedKind = PlateKind.JI,
            selectedDifficulty = Difficulty.MASTER
        )
    )
    val uiState: StateFlow<PlateUiState> = _uiState.asStateFlow()

    private val catalogFlow = app()?.catalogStore?.catalogVersion ?: MutableStateFlow(0L)
    private val scoreFlow = app()?.catalogStore?.scoreVersion ?: MutableStateFlow(0L)

    val progress: StateFlow<PlateProgressResult?> = combine(
        _uiState,
        catalogFlow,
        scoreFlow
    ) { state, _, _ ->
        val app = app() ?: return@combine null
        val version = state.selectedVersion ?: return@combine null
        withContext(Dispatchers.Default) {
            PlateProgressCalculator.compute(
                songs = app.songRepository.getAllSongs(),
                scoreLookup = { songId, chartType, levelIndex ->
                    app.scoreRepository.getScore(songId, chartType.toScoreType(), levelIndex)
                },
                version = version,
                kind = state.selectedKind
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val tableGroups: StateFlow<List<PlateTableGroup>> = combine(
        progress,
        _uiState
    ) { prog, state ->
        if (prog == null) emptyList()
        else PlateProgressCalculator.groupTable(
            progress = prog,
            selectedDifficulty = state.selectedDifficulty,
            groupMode = state.groupMode,
            hideCompleted = state.hideCompleted
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectVersion(version: PlateVersionOption) {
        _uiState.update { state ->
            val validKinds = PlateKind.availableFor(version.key)
            val nextKind = if (state.selectedKind in validKinds) state.selectedKind else PlateKind.JI
            val nextDiff = if (state.selectedDifficulty == Difficulty.REMASTER && !version.withReMaster) {
                Difficulty.MASTER
            } else {
                state.selectedDifficulty
            }
            state.copy(
                selectedVersion = version,
                selectedKind = nextKind,
                selectedDifficulty = nextDiff,
                showVersionPicker = false
            )
        }
    }

    fun selectKind(kind: PlateKind) {
        _uiState.update { state ->
            val version = state.selectedVersion
            if (version != null && kind !in PlateKind.availableFor(version.key)) {
                state
            } else {
                state.copy(selectedKind = kind)
            }
        }
    }

    fun selectDifficulty(difficulty: Difficulty?) {
        _uiState.update { state ->
            val next = if (state.selectedDifficulty == difficulty && difficulty != null) null else difficulty
            state.copy(selectedDifficulty = next)
        }
    }

    fun setGroupMode(mode: PlateGroupMode) {
        _uiState.update { it.copy(groupMode = mode) }
    }

    fun toggleHideCompleted() {
        _uiState.update { it.copy(hideCompleted = !it.hideCompleted) }
    }

    fun showVersionPicker(show: Boolean) {
        _uiState.update { it.copy(showVersionPicker = show) }
    }

    fun resolveSongForDetail(songId: Int, chartType: ChartType, difficulty: Difficulty): Pair<Song, Difficulty>? {
        val app = app() ?: return null
        val uiSong = app.catalogStore.getUiSong(songId) ?: return null
        val score = app.scoreRepository.getScore(songId, chartType.toScoreType(), difficulty.ordinal)
        val bound = if (score != null) {
            val chart = uiSong.chart(chartType, difficulty)
            uiSong.copy(userScore = score.toUserScore(chart))
        } else {
            uiSong
        }
        return bound to difficulty
    }
}
