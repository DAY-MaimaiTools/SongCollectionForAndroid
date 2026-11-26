package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.data.StaticMetadata
import com.day.songcollection.data.model.SEARCH_DEBOUNCE_MS
import com.day.songcollection.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SearchUiState(
    val query: String = "",
    val selectedVersion: String = "全部",
    val advancedSearchState: AdvancedSearchState = AdvancedSearchState(),
    val showAdvancedSearchSheet: Boolean = false
)

@OptIn(FlowPreview::class)
class SearchViewModel(
    application: Application = Application()
) : AndroidViewModel(application) {

    private fun app(): SongCollectionApp? = getApplication<Application>() as? SongCollectionApp

    val metadata: StaticMetadata = app()?.catalogStore?.metadata ?: StaticMetadata()

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _luceneHits = MutableStateFlow<List<Song>>(emptyList())

    val searchResults: StateFlow<List<Song>> = combine(
        _uiState.map { it.selectedVersion to it.advancedSearchState }.distinctUntilChanged(),
        _luceneHits
    ) { (version, adv), luceneHits ->
        var list = luceneHits.filter { matchesSongVersion(it.version, version) }
        if (adv.selectedGenre != null && adv.selectedGenre != "全部") {
            list = list.filter { it.genre.contains(adv.selectedGenre, ignoreCase = true) }
        }
        list = list.filter { it.bpm in adv.minBpm..adv.maxBpm }
        if (adv.tags.isNotEmpty()) {
            val store = app()?.catalogStore
            list = list.filter { song ->
                val scores = store?.scoresForSong(song).orEmpty()
                songMatchesSearchTags(song, adv.tags, adv.matchAllTags, scores)
            }
        }
        list.sortedByDescending { it.id.toIntOrNull() ?: 0 }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        val app = app()
        if (app != null) {
            viewModelScope.launch {
                runSearch(_uiState.value.query)
                _uiState.map { it.query }
                    .distinctUntilChanged()
                    .drop(1)
                    .debounce(SEARCH_DEBOUNCE_MS)
                    .collect { runSearch(it) }
            }
            viewModelScope.launch {
                app.catalogStore.catalogVersion.drop(1).collect {
                    runSearch(_uiState.value.query)
                }
            }
        }
    }

    fun setQuery(q: String) {
        _uiState.update { it.copy(query = q) }
    }

    fun setSelectedVersion(version: String) {
        _uiState.update { it.copy(selectedVersion = version) }
    }

    fun setAdvancedSearchState(state: AdvancedSearchState) {
        _uiState.update { it.copy(advancedSearchState = state) }
    }

    fun resetAdvancedSearchState() {
        _uiState.update { it.copy(advancedSearchState = AdvancedSearchState()) }
    }

    fun showAdvancedSearch(show: Boolean) {
        _uiState.update { it.copy(showAdvancedSearchSheet = show) }
    }

    fun hasScoreSource(): Boolean = app()?.catalogStore?.hasScoreSource() == true

    private suspend fun runSearch(q: String) {
        val app = app() ?: return
        _luceneHits.value = withContext(Dispatchers.Default) {
            app.searcher.search(q).mapNotNull { app.catalogStore.getUiSong(it.id) }
        }
    }
}
