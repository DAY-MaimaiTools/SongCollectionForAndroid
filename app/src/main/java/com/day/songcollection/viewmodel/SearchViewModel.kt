package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.data.StaticMetadata
import com.day.songcollection.data.model.SEARCH_DEBOUNCE_MS
import com.day.songcollection.data.sortSongs
import com.day.songcollection.model.*
import com.day.songcollection.search.QueryNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val DEFAULT_SEARCH_SORT = SortState(SortField.RECOMMENDED, SortDirection.DESC)

data class SearchUiState(
    val query: String = "",
    val selectedVersion: String = "全部",
    val advancedSearchState: AdvancedSearchState = AdvancedSearchState(),
    val showAdvancedSearchSheet: Boolean = false,
    val sortState: SortState = DEFAULT_SEARCH_SORT,
    val hasPlayCounts: Boolean = false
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
        _uiState.map { Triple(it.selectedVersion, it.advancedSearchState, it.sortState) }.distinctUntilChanged(),
        _luceneHits,
        app()?.catalogStore?.scoreVersion ?: flowOf(0L)
    ) { (version, adv, sort), luceneHits, _ ->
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
        when (sort.field) {
            SortField.CONSTANT, SortField.FIT_CONSTANT, SortField.FIT_DELTA ->
                sortSongs(list, sort, chartForSort = { searchSortChart(it) ?: it.charts.firstOrNull() })
            SortField.ACHIEVEMENT, SortField.DX_SCORE, SortField.PLAY_COUNT -> {
                val store = app()?.catalogStore
                val charts = list.associate { it.id to searchSortChart(it) }
                val scores = list.associate { song ->
                    val chart = charts[song.id]
                    val score = chart?.let { store?.scoreForChart(song, it.chartType, it.difficulty) }
                    song.id to score?.takeIf { it.isPlayed }
                }
                val (withScores, withoutScores) = list.partition { scores[it.id] != null }
                sortSongs(withScores, sort, chartForSort = { charts[it.id] }, scoreForSort = { scores[it.id] }) + withoutScores
            }
            else -> sortSongs(list, sort)
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
            viewModelScope.launch {
                app.catalogStore.scoreVersion.collect {
                    val hasPlayCounts = app.scoreRepository.current().list.values.any { it.playCount != null }
                    _uiState.update { state ->
                        val sort = if (!hasPlayCounts && state.sortState.field == SortField.PLAY_COUNT) {
                            DEFAULT_SEARCH_SORT
                        } else state.sortState
                        state.copy(hasPlayCounts = hasPlayCounts, sortState = sort)
                    }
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

    fun setSortState(sort: SortState) {
        _uiState.update { state ->
            if (sort.field == SortField.PLAY_COUNT && !state.hasPlayCounts) state
            else state.copy(sortState = sort)
        }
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
            val hits = app.searcher.search(q)
            val orderedHits = if (QueryNormalizer.normalize(q).isEmpty()) {
                hits.sortedByDescending { it.id }
            } else {
                hits
            }
            orderedHits.mapNotNull { app.catalogStore.getUiSong(it.id) }
        }
    }
}

private fun searchSortChart(song: Song): Chart? =
    song.chart(ChartType.DX, Difficulty.REMASTER) ?: song.chart(Difficulty.REMASTER)
        ?: song.chart(ChartType.DX, Difficulty.MASTER) ?: song.chart(Difficulty.MASTER)
