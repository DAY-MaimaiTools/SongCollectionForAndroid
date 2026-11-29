package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab(val index: Int, val title: String, val icon: String) {
    PLATE(0, "完成表", "🏆"),
    COLLECTION(1, "收藏", "📑"),
    SEARCH(2, "查歌", "🔍"),
    SETTINGS(3, "设置", "⚙")
}

data class MainUiState(
    val activeTab: MainTab = MainTab.SEARCH,
    val tabHistory: List<MainTab> = emptyList(),
    val selectedSong: Song? = null,
    val themeMode: String = "system",
    val snackbarMessage: String? = null
)

class MainViewModel(
    application: Application = Application()
) : AndroidViewModel(application) {

    private fun app(): SongCollectionApp? = getApplication<Application>() as? SongCollectionApp

    private val _uiState = MutableStateFlow(
        MainUiState(themeMode = app()?.prefs?.themeMode ?: "system")
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        val app = app()
        if (app != null) {
            viewModelScope.launch {
                if (!app.chartStatsRepository.checkNeedUpdate()) return@launch
                if (app.chartStatsRepository.updateFromApi().isSuccess) {
                    withContext(Dispatchers.IO) { app.catalogStore.rebuildCatalogUi() }
                }
            }
        }
    }

    fun setTab(tab: MainTab) {
        _uiState.update { state ->
            if (state.activeTab == tab) state else state.copy(
                activeTab = tab,
                tabHistory = (state.tabHistory + state.activeTab).filterNot { it == tab },
                selectedSong = null
            )
        }
    }

    fun goBack() {
        _uiState.update { state ->
            when {
                state.selectedSong != null -> state.copy(selectedSong = null)
                state.tabHistory.isNotEmpty() -> state.copy(
                    activeTab = state.tabHistory.last(),
                    tabHistory = state.tabHistory.dropLast(1)
                )
                else -> state
            }
        }
    }

    fun selectSong(song: Song) {
        _uiState.update { it.copy(selectedSong = song) }
    }

    fun setThemeMode(mode: String) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch(Dispatchers.IO) {
            app()?.prefs?.setThemeMode(mode)
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
