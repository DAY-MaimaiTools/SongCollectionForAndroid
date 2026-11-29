package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.data.StaticMetadata
import com.day.songcollection.data.analyticsOf
import com.day.songcollection.data.filterCollection
import com.day.songcollection.data.model.SEARCH_DEBOUNCE_MS
import com.day.songcollection.data.summarizeCollection
import com.day.songcollection.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val DEFAULT_COLLECTION_SORT = SortState(SortField.ACHIEVEMENT, SortDirection.DESC)

data class CollectionUiState(
    val collections: List<CollectionSummary> = emptyList(),
    val currentCollection: CollectionSummary = EMPTY_COLLECTION,
    val searchQuery: String = "",
    val useFitConstant: Boolean = true,
    val filterState: FilterState = FilterState(),
    val sortState: SortState = DEFAULT_COLLECTION_SORT,
    val hasPlayCounts: Boolean = false,
    val showFilterSheet: Boolean = false,
    val showSortSheet: Boolean = false,
    val showAnalyticsSheet: Boolean = false,
    val showCollectionSelector: Boolean = false,
    val showBatchImportDialog: Boolean = false
)

@OptIn(FlowPreview::class)
class CollectionViewModel(
    application: Application = Application()
) : AndroidViewModel(application) {

    private fun app(): SongCollectionApp? = getApplication<Application>() as? SongCollectionApp

    val metadata: StaticMetadata = app()?.catalogStore?.metadata ?: StaticMetadata()

    val allSongCharts: StateFlow<List<BatchImportChartItem>> =
        app()?.catalogStore?.allSongCharts ?: MutableStateFlow(emptyList())

    private val _uiState = MutableStateFlow(CollectionUiState())
    val uiState: StateFlow<CollectionUiState> = _uiState.asStateFlow()

    private val _collectionEntries = MutableStateFlow<List<Song>>(emptyList())
    private val _collectionLuceneIds = MutableStateFlow<Set<Int>?>(null)

    val collectionSongs: StateFlow<List<Song>> = combine(
        _collectionEntries,
        _collectionLuceneIds,
        _uiState.map { Triple(it.filterState, it.sortState, it.useFitConstant) }.distinctUntilChanged()
    ) { songs, luceneIds, (filter, sort, fitConstant) ->
        filterCollection(songs, luceneIds, filter, sort, fitConstant)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collectionMetrics: StateFlow<CollectionSummary> = combine(
        collectionSongs,
        _uiState.map { it.currentCollection }.distinctUntilChanged()
    ) { songs, current ->
        summarizeCollection(current.name, songs).copy(id = current.id, isSystem = current.isSystem)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EMPTY_COLLECTION)

    val analytics: StateFlow<AnalyticsOverview> = combine(
        collectionSongs,
        _uiState.map { it.currentCollection }.distinctUntilChanged()
    ) { songs, current ->
        analyticsOf(current.name, songs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsOverview())

    init {
        val app = app()
        if (app != null) {
            refreshCollections()
            viewModelScope.launch {
                app.catalogStore.allSongCharts.filter { it.isNotEmpty() }.take(1).collect { charts ->
                    val repo = app.collectionRepository
                    var initialized = false
                    repo.getCollections().filter { it.isSystem && !it.systemInitialized }.forEach { collection ->
                        val filter = collection.importFilter ?: return@forEach
                        val matches = charts.asSequence().filter(filter::matches).map { it.key }.toList()
                        initialized = repo.initializeSystemCollection(collection.label, matches) || initialized
                    }
                    if (initialized) refreshCollections()
                }
            }
            viewModelScope.launch {
                merge(
                    app.catalogStore.catalogVersion.drop(1),
                    app.catalogStore.scoreVersion.drop(1),
                    app.catalogStore.collectionVersion.drop(1)
                ).collect {
                    refreshCollections()
                }
            }
            viewModelScope.launch {
                _uiState.map { it.searchQuery }
                    .distinctUntilChanged()
                    .debounce(SEARCH_DEBOUNCE_MS)
                    .collect { q ->
                        if (q.isBlank()) {
                            _collectionLuceneIds.value = null
                        } else {
                            _collectionLuceneIds.value = withContext(Dispatchers.Default) {
                                app.searcher.search(q).map { it.id }.toSet()
                            }
                        }
                    }
            }
        }
    }

    fun toggleFitConstant() {
        _uiState.update { it.copy(useFitConstant = !it.useFitConstant) }
    }

    fun setSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun setFilterState(state: FilterState) {
        _uiState.update { it.copy(filterState = state) }
    }

    fun resetFilterState() {
        _uiState.update { it.copy(filterState = FilterState()) }
    }

    fun setSortState(state: SortState) {
        _uiState.update { current ->
            val sort = if (state.field == SortField.PLAY_COUNT && !current.hasPlayCounts) {
                DEFAULT_COLLECTION_SORT
            } else state
            current.copy(sortState = sort)
        }
    }

    fun showFilter(show: Boolean) {
        _uiState.update { it.copy(showFilterSheet = show) }
    }

    fun showSort(show: Boolean) {
        _uiState.update { it.copy(showSortSheet = show) }
    }

    fun showAnalytics(show: Boolean) {
        _uiState.update { it.copy(showAnalyticsSheet = show) }
    }

    fun showCollectionSelector(show: Boolean) {
        _uiState.update { it.copy(showCollectionSelector = show) }
    }

    fun showBatchImport(show: Boolean) {
        _uiState.update { it.copy(showBatchImportDialog = show) }
    }

    fun selectCollection(collection: CollectionSummary) {
        _uiState.update { it.copy(currentCollection = collection, showCollectionSelector = false) }
        reloadCurrentEntries()
    }

    fun createCollection(name: String): String {
        val repo = app()?.collectionRepository ?: return "应用未初始化"
        val result = repo.createCollection(name)
        if (result.isFailure) {
            return result.exceptionOrNull()?.message ?: "创建失败"
        }
        refreshCollections(selectLabel = name)
        return "已创建合集「${name}」"
    }

    fun updateCollection(id: String, name: String): String {
        val repo = app()?.collectionRepository ?: return "应用未初始化"
        val index = repo.getCollections().indexOfFirst { it.label == id }
        val result = repo.renameCollection(index, name)
        if (result.isFailure) {
            return result.exceptionOrNull()?.message ?: "更新失败"
        }
        refreshCollections(selectLabel = name)
        return "合集已更新"
    }

    fun deleteCollection(id: String): String {
        val repo = app()?.collectionRepository ?: return "应用未初始化"
        val index = repo.getCollections().indexOfFirst { it.label == id }
        val result = repo.deleteCollection(index)
        if (result.isFailure) {
            return result.exceptionOrNull()?.message ?: "删除失败"
        }
        refreshCollections()
        return "已删除合集「${id}」"
    }

    fun batchImport(targetCollection: CollectionSummary, filter: CollectionImportFilter): String {
        val repo = app()?.collectionRepository ?: return "应用未初始化"
        val keys = allSongCharts.value.filter(filter::matches).map { it.key }
        if (!repo.replaceList(targetCollection.name, keys, filter)) {
            return "导入失败"
        }
        refreshCollections(selectLabel = targetCollection.name)
        _uiState.update { it.copy(showBatchImportDialog = false) }
        return "已导入 ${keys.size} 首谱面至「${targetCollection.name}」"
    }

    fun savedImportFilter(id: String): CollectionImportFilter? =
        app()?.collectionRepository?.getCollection(id)?.importFilter

    fun refreshCollectionSongs(id: String): String {
        val repo = app()?.collectionRepository ?: return "应用未初始化"
        val collection = repo.getCollection(id) ?: return "合集不存在"
        val filter = collection.importFilter ?: return "请先批量导入一次，以保存筛选条件"
        val keys = allSongCharts.value.filter(filter::matches).map { it.key }
        val added = repo.appendMatches(id, keys) ?: return "更新失败"
        refreshCollections()
        return if (added == 0) "暂无新的匹配谱面" else "已向「$id」新增 $added 首谱面"
    }

    private fun refreshCollections(selectLabel: String? = _uiState.value.currentCollection.name.ifEmpty { null }) {
        val app = app() ?: return
        val colls = app.collectionRepository.getCollections()
        val summaries = colls.map { coll ->
            val songs = app.catalogStore.buildCollectionEntries(coll.list)
            summarizeCollection(coll.label, songs).copy(isSystem = coll.isSystem)
        }
        val match = selectLabel?.let { label -> summaries.find { it.name == label } } ?: summaries.firstOrNull()
        val entries = if (match != null) {
            colls.find { it.label == match.name }?.let { app.catalogStore.buildCollectionEntries(it.list) }.orEmpty()
        } else {
            emptyList()
        }
        val hasPlayCounts = app.scoreRepository.current().list.values.any { it.playCount != null }
        _uiState.update {
            it.copy(
                collections = summaries,
                currentCollection = match ?: EMPTY_COLLECTION,
                hasPlayCounts = hasPlayCounts,
                sortState = if (!hasPlayCounts && it.sortState.field == SortField.PLAY_COUNT) {
                    DEFAULT_COLLECTION_SORT
                } else it.sortState
            )
        }
        _collectionEntries.value = entries
    }

    private fun reloadCurrentEntries() {
        val app = app() ?: return
        val coll = app.collectionRepository.getCollection(_uiState.value.currentCollection.name) ?: return
        _collectionEntries.value = app.catalogStore.buildCollectionEntries(coll.list)
    }
}
