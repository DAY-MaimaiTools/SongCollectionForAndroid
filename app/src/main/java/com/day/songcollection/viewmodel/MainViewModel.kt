package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.data.AssetDataManager
import com.day.songcollection.data.analyticsOf
import com.day.songcollection.data.dxScoreRadio
import com.day.songcollection.data.model.SEARCH_DEBOUNCE_MS
import com.day.songcollection.data.model.ScoreSource
import com.day.songcollection.data.parseScoreId
import com.day.songcollection.data.scoreUniId
import com.day.songcollection.data.summarizeCollection
import com.day.songcollection.data.toUiSong
import com.day.songcollection.data.toUserScore
import com.day.songcollection.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab(val index: Int, val title: String, val icon: String) {
    COLLECTION(0, "收藏", "📑"),
    SEARCH(1, "查歌", "🔍"),
    SETTINGS(2, "设置", "⚙")
}

@OptIn(FlowPreview::class)
class MainViewModel(
    application: Application = Application()
) : AndroidViewModel(application) {

    private fun app(): SongCollectionApp? = getApplication<Application>() as? SongCollectionApp

    val versions: StateFlow<List<VersionItem>> = MutableStateFlow(
        application?.let { AssetDataManager.loadVersions(it) } ?: emptyList()
    ).asStateFlow()
    val genres: StateFlow<List<GenreItem>> = MutableStateFlow(
        application?.let { AssetDataManager.loadGenres(it) } ?: emptyList()
    ).asStateFlow()
    val mapRegions: StateFlow<List<MapRegionItem>> = MutableStateFlow(
        application?.let { AssetDataManager.loadMapRegions(it) } ?: emptyList()
    ).asStateFlow()
    private val tagIndex: TagIndex =
        application?.let { AssetDataManager.loadTagIndex(it) } ?: TagIndex()
    val allSongCharts: StateFlow<List<BatchImportChartItem>> = MutableStateFlow(
        app()?.songRepository?.getAllSongs()?.let(AssetDataManager::chartsFromCatalog)
            ?: application?.let { AssetDataManager.loadAllSongCharts(it) }
            ?: emptyList()
    ).asStateFlow()

    private val _activeTab = MutableStateFlow(MainTab.SEARCH)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _themeMode = MutableStateFlow(app()?.prefs?.themeMode ?: "system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        viewModelScope.launch(Dispatchers.IO) {
            app()?.prefs?.setThemeMode(mode)
        }
    }

    private val _selectedSong = MutableStateFlow<Song?>(null)
    val selectedSong: StateFlow<Song?> = _selectedSong.asStateFlow()

    private val _collections = MutableStateFlow<List<CollectionSummary>>(emptyList())
    val collections: StateFlow<List<CollectionSummary>> = _collections.asStateFlow()

    private val _currentCollection = MutableStateFlow(EMPTY_COLLECTION)
    val currentCollection: StateFlow<CollectionSummary> = _currentCollection.asStateFlow()

    private val _collectionEntries = MutableStateFlow<List<Song>>(emptyList())
    private val _collectionLuceneIds = MutableStateFlow<Set<Int>?>(null)

    private val _useFitConstant = MutableStateFlow(true)
    val useFitConstant: StateFlow<Boolean> = _useFitConstant.asStateFlow()

    private val _collectionSearchQuery = MutableStateFlow("")
    val collectionSearchQuery: StateFlow<String> = _collectionSearchQuery.asStateFlow()

    private val _filterState = MutableStateFlow(FilterState())
    val filterState: StateFlow<FilterState> = _filterState.asStateFlow()

    private val _sortState = MutableStateFlow(SortState(SortField.ACHIEVEMENT, SortDirection.DESC))
    val sortState: StateFlow<SortState> = _sortState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _luceneHits = MutableStateFlow<List<Song>?>(null)

    private val _selectedVersion = MutableStateFlow("全部")
    val selectedVersion: StateFlow<String> = _selectedVersion.asStateFlow()

    private val _searchSortField = MutableStateFlow(SortField.CONSTANT)
    val searchSortField: StateFlow<SortField> = _searchSortField.asStateFlow()

    private val _searchSortDirection = MutableStateFlow(SortDirection.DESC)
    val searchSortDirection: StateFlow<SortDirection> = _searchSortDirection.asStateFlow()

    private val _searchChartTypeFilter = MutableStateFlow("DX & 标准")
    val searchChartTypeFilter: StateFlow<String> = _searchChartTypeFilter.asStateFlow()

    private val _advancedSearchState = MutableStateFlow(AdvancedSearchState())
    val advancedSearchState: StateFlow<AdvancedSearchState> = _advancedSearchState.asStateFlow()

    private val _showFilterSheet = MutableStateFlow(false)
    val showFilterSheet: StateFlow<Boolean> = _showFilterSheet.asStateFlow()

    private val _showSortSheet = MutableStateFlow(false)
    val showSortSheet: StateFlow<Boolean> = _showSortSheet.asStateFlow()

    private val _showAdvancedSearchSheet = MutableStateFlow(false)
    val showAdvancedSearchSheet: StateFlow<Boolean> = _showAdvancedSearchSheet.asStateFlow()

    private val _showAnalyticsSheet = MutableStateFlow(false)
    val showAnalyticsSheet: StateFlow<Boolean> = _showAnalyticsSheet.asStateFlow()

    private val _showCollectionSelector = MutableStateFlow(false)
    val showCollectionSelector: StateFlow<Boolean> = _showCollectionSelector.asStateFlow()

    private val _showBatchImportDialog = MutableStateFlow(false)
    val showBatchImportDialog: StateFlow<Boolean> = _showBatchImportDialog.asStateFlow()

    private val _showUsagiAuthDialog = MutableStateFlow(false)
    val showUsagiAuthDialog: StateFlow<Boolean> = _showUsagiAuthDialog.asStateFlow()

    private val _authDialogSource = MutableStateFlow<String?>(null)
    val authDialogSource: StateFlow<String?> = _authDialogSource.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _dataSources = MutableStateFlow(defaultSongSources())
    val dataSources: StateFlow<List<DataSourceItem>> = _dataSources.asStateFlow()

    private val _scoreProviders = MutableStateFlow(defaultScoreProviders())
    val scoreProviders: StateFlow<List<DataSourceItem>> = _scoreProviders.asStateFlow()

    private val _cloudSyncState = MutableStateFlow(CloudSyncState())
    val cloudSyncState: StateFlow<CloudSyncState> = _cloudSyncState.asStateFlow()

    private val _usagiUuid = MutableStateFlow("")
    val usagiUuid: StateFlow<String> = _usagiUuid.asStateFlow()

    @Volatile private var catalogUi: Map<Int, Song> = emptyMap()

    private val _detailSelectedDifficulty = MutableStateFlow(Difficulty.MASTER)
    val detailSelectedDifficulty: StateFlow<Difficulty> = _detailSelectedDifficulty.asStateFlow()

    private val _detailSelectedChartType = MutableStateFlow(ChartType.DX)
    val detailSelectedChartType: StateFlow<ChartType> = _detailSelectedChartType.asStateFlow()

    private val _detailSelectedSource = MutableStateFlow("usagi")
    val detailSelectedSource: StateFlow<String> = _detailSelectedSource.asStateFlow()

    val collectionSongs: StateFlow<List<Song>> = combine(
        _collectionEntries,
        _collectionLuceneIds,
        _filterState,
        _sortState,
        _useFitConstant
    ) { songs, luceneIds, filter, sort, fitConstant ->
        filterCollection(songs, luceneIds, filter, sort, fitConstant)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collectionMetrics: StateFlow<CollectionSummary> = combine(
        collectionSongs,
        _currentCollection
    ) { songs, current ->
        summarizeCollection(current.name, current.icon, songs).copy(id = current.id, isSystem = current.isSystem)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EMPTY_COLLECTION)

    val analytics: StateFlow<AnalyticsOverview> = combine(collectionSongs, _currentCollection) { songs, current ->
        analyticsOf(current.name, songs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsOverview())

    private data class SearchFilterParams(
        val query: String,
        val version: String,
        val sortField: SortField,
        val sortDirection: SortDirection,
        val chartTypeFilter: String,
        val advancedSearchState: AdvancedSearchState
    )

    private val searchParamsFlow: Flow<SearchFilterParams> = combine(
        _searchQuery,
        _selectedVersion,
        _searchSortField,
        _searchSortDirection,
        _searchChartTypeFilter
    ) { query, version, sortField, sortDir, chartType ->
        SearchFilterParams(query, version, sortField, sortDir, chartType, _advancedSearchState.value)
    }.combine(_advancedSearchState) { params, advSearch ->
        params.copy(advancedSearchState = advSearch)
    }

    val searchResults: StateFlow<List<Song>> = combine(
        searchParamsFlow,
        _luceneHits
    ) { params: SearchFilterParams, luceneHits: List<Song>? ->
        var list = luceneHits ?: emptyList()
        list = list.filter { matchesSongVersion(it.version, params.version) }
        val adv = params.advancedSearchState
        if (adv.selectedGenre != null && adv.selectedGenre != "全部") {
            list = list.filter { it.genre.contains(adv.selectedGenre, ignoreCase = true) }
        }
        list = list.filter { it.bpm in adv.minBpm..adv.maxBpm }
        if (adv.tags.isNotEmpty()) {
            val repo = app()?.scoreRepository
            list = list.filter { song ->
                val scores = songScores(song, repo)
                songMatchesSearchTags(song, adv.tags, adv.matchAllTags, scores)
            }
        }
        list.sortedByDescending { it.id.toIntOrNull() ?: 0 }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        val app = app()
        if (app != null) {
            _usagiUuid.value = app.prefs.credentials.usagi
            _detailSelectedSource.value = app.scoreRepository.selected.key
            refreshCollections()
            refreshScoreProviders()
            viewModelScope.launch {
                withContext(Dispatchers.IO) { rebuildCatalogUi() }
                runSearch(_searchQuery.value)
                _searchQuery.debounce(SEARCH_DEBOUNCE_MS).collect { runSearch(it) }
            }
            viewModelScope.launch {
                if (!app.chartStatsRepository.checkNeedUpdate()) return@launch
                val ok = app.chartStatsRepository.updateFromApi().isSuccess
                if (!ok) return@launch
                withContext(Dispatchers.IO) { rebuildCatalogUi() }
                refreshCollections()
                refreshSongSources()
                runSearch(_searchQuery.value)
            }
            viewModelScope.launch {
                _collectionSearchQuery.debounce(SEARCH_DEBOUNCE_MS).collect { q ->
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

    fun setTab(tab: MainTab) {
        _activeTab.value = tab
        _selectedSong.value = null
    }

    fun selectSong(song: Song) {
        _selectedSong.value = song
        val score = song.userScore
        if (score != null) {
            _detailSelectedDifficulty.value = score.difficulty
            _detailSelectedChartType.value = score.chartType
            return
        }
        val type = when {
            song.hasChartType(ChartType.DX) -> ChartType.DX
            song.hasChartType(ChartType.STANDARD) -> ChartType.STANDARD
            else -> song.charts.firstOrNull()?.chartType ?: ChartType.DX
        }
        _detailSelectedChartType.value = type
        _detailSelectedDifficulty.value =
            song.chart(type, Difficulty.MASTER)?.difficulty
                ?: song.charts.firstOrNull { it.chartType == type }?.difficulty
                ?: Difficulty.MASTER
    }

    fun chartTagGroups(title: String, type: ChartType, diff: Difficulty): List<Pair<TagGroupItem, List<TagItem>>> =
        tagIndex.groupsFor(title, type, diff)

    fun clearSelectedSong() {
        _selectedSong.value = null
    }

    fun scoreForChart(song: Song, type: ChartType, diff: Difficulty): UserScore? {
        val chart = song.chart(type, diff) ?: return null
        val lookupId = if (type == ChartType.UTAGE) chart.diffId ?: song.id.toIntOrNull() else song.id.toIntOrNull()
        lookupId ?: return null
        val stored = app()?.scoreRepository?.getScore(lookupId, type.toScoreType(), chart.levelIndex)
        return stored?.toUserScore(chart)
    }

    fun toggleFitConstant() {
        _useFitConstant.value = !_useFitConstant.value
    }

    fun setCollectionSearchQuery(q: String) {
        _collectionSearchQuery.value = q
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setSelectedVersion(version: String) {
        _selectedVersion.value = version
    }

    fun setFilterState(state: FilterState) {
        _filterState.value = state
    }

    fun resetFilterState() {
        _filterState.value = FilterState()
    }

    fun setSortState(state: SortState) {
        _sortState.value = state
    }

    fun setAdvancedSearchState(state: AdvancedSearchState) {
        _advancedSearchState.value = state
    }

    fun resetAdvancedSearchState() {
        _advancedSearchState.value = AdvancedSearchState()
    }

    fun hasScoreSource(): Boolean {
        val repo = app()?.scoreRepository ?: return false
        return repo.selected != ScoreSource.EMPTY && repo.current().list.isNotEmpty()
    }

    fun notifyNeedScoreSource() {
        _snackbarMessage.value = "请在设置中添加成绩数据源后再使用成绩相关标签"
    }

    fun selectCollection(collection: CollectionSummary) {
        _currentCollection.value = collection
        _showCollectionSelector.value = false
        reloadCurrentEntries()
    }

    fun createCollection(name: String, icon: String) {
        val repo = app()?.collectionRepository ?: return
        val result = repo.createCollection(name, icon)
        if (result.isFailure) {
            _snackbarMessage.value = result.exceptionOrNull()?.message ?: "创建失败"
            return
        }
        refreshCollections(selectLabel = name)
        _snackbarMessage.value = "已创建合集「${name}」"
    }

    fun updateCollection(id: String, name: String, icon: String) {
        val repo = app()?.collectionRepository ?: return
        val index = repo.getCollections().indexOfFirst { it.label == id }
        val result = repo.renameCollection(index, name, icon)
        if (result.isFailure) {
            _snackbarMessage.value = result.exceptionOrNull()?.message ?: "更新失败"
            return
        }
        refreshCollections(selectLabel = name)
        _snackbarMessage.value = "合集已更新"
    }

    fun deleteCollection(id: String) {
        val repo = app()?.collectionRepository ?: return
        val index = repo.getCollections().indexOfFirst { it.label == id }
        val result = repo.deleteCollection(index)
        if (result.isFailure) {
            _snackbarMessage.value = result.exceptionOrNull()?.message ?: "删除失败"
            return
        }
        refreshCollections()
        _snackbarMessage.value = "已删除合集「${id}」"
    }

    fun showFilter(show: Boolean) {
        _showFilterSheet.value = show
    }

    fun showSort(show: Boolean) {
        _showSortSheet.value = show
    }

    fun showAdvancedSearch(show: Boolean) {
        _showAdvancedSearchSheet.value = show
    }

    fun showAnalytics(show: Boolean) {
        _showAnalyticsSheet.value = show
    }

    fun showCollectionSelector(show: Boolean) {
        _showCollectionSelector.value = show
    }

    fun showBatchImport(show: Boolean) {
        _showBatchImportDialog.value = show
    }

    fun batchImport(targetCollection: CollectionSummary, keys: List<String>) {
        val repo = app()?.collectionRepository ?: return
        if (!repo.replaceList(targetCollection.name, keys)) {
            _snackbarMessage.value = "导入失败"
            return
        }
        refreshCollections(selectLabel = targetCollection.name)
        _snackbarMessage.value = "已导入 ${keys.size} 首谱面至「${targetCollection.name}」"
        _showBatchImportDialog.value = false
    }

    fun showUsagiAuth(show: Boolean) {
        _showUsagiAuthDialog.value = show
        _authDialogSource.value = if (show) "usagi" else null
    }

    fun showScoreAuth(sourceId: String?) {
        _authDialogSource.value = sourceId
        _showUsagiAuthDialog.value = sourceId == "usagi" || sourceId == "usagi_card"
    }

    fun setDetailDifficulty(diff: Difficulty) {
        val song = _selectedSong.value ?: return
        if (song.chart(_detailSelectedChartType.value, diff) != null) {
            _detailSelectedDifficulty.value = diff
        }
    }

    fun setDetailChartType(type: ChartType) {
        _detailSelectedChartType.value = type
        val song = _selectedSong.value ?: return
        if (song.chart(type, _detailSelectedDifficulty.value) != null) return
        _detailSelectedDifficulty.value =
            song.charts.firstOrNull { it.chartType == type }?.difficulty
                ?: _detailSelectedDifficulty.value
    }

    fun addScoreToCollection(collectionName: String, song: Song, chart: Chart) {
        val repo = app()?.collectionRepository ?: return
        val id = if (chart.chartType == ChartType.UTAGE) {
            chart.diffId ?: song.id.toIntOrNull()
        } else {
            song.id.toIntOrNull()
        } ?: return
        val scoreId = scoreUniId(id, chart.chartType.toScoreType(), chart.levelIndex)
        if (!repo.addScore(collectionName, scoreId)) {
            _snackbarMessage.value = "添加失败，该曲目已在合集当中"
            return
        }
        refreshCollections()
        val played = scoreForChart(song, chart.chartType, chart.difficulty)?.isPlayed == true
        _snackbarMessage.value = if (played) {
            "已成功添加至合集「$collectionName」"
        } else {
            "已以未游玩状态添加至合集「$collectionName」"
        }
    }

    fun setDetailSource(source: String) {
        _detailSelectedSource.value = source
    }

    fun setUsagiUuid(value: String) {
        _usagiUuid.value = value
        val app = app() ?: return
        viewModelScope.launch {
            app.prefs.setCredentials(app.prefs.credentials.copy(usagi = value.trim()))
        }
    }

    fun credentialOf(sourceId: String): String {
        val creds = app()?.prefs?.credentials ?: return ""
        return when (sourceId) {
            "lxns" -> creds.lxns
            "divingfish", "diving_fish" -> creds.divingfish
            else -> creds.usagi
        }
    }

    fun syncDataSource(item: DataSourceItem) {
        viewModelScope.launch {
            when (item.id) {
                "usagi_meta" -> {
                    val app = app() ?: return@launch
                    _snackbarMessage.value = "正在检查曲目更新..."
                    val result = app.updateCatalog()
                    if (result.getOrNull() == true) {
                        withContext(Dispatchers.IO) { rebuildCatalogUi() }
                        refreshCollections()
                        runSearch(_searchQuery.value)
                    }
                    _snackbarMessage.value = result.fold(
                        onSuccess = { if (it) "曲目数据已更新" else "曲目数据已是最新" },
                        onFailure = { "更新失败：${it.message}" }
                    )
                    refreshSongSources()
                }
                "usagi_fit" -> {
                    val app = app() ?: return@launch
                    _snackbarMessage.value = "正在同步拟合定数..."
                    val result = app.chartStatsRepository.updateFromApi()
                    _snackbarMessage.value = result.fold(
                        onSuccess = { "拟合定数已更新，$it 条" },
                        onFailure = { "同步失败：${it.message}" }
                    )
                    if (result.isSuccess) {
                        withContext(Dispatchers.IO) { rebuildCatalogUi() }
                        refreshCollections()
                    }
                    refreshSongSources()
                }
                else -> _snackbarMessage.value = "${item.name} 暂未实现"
            }
        }
    }

    fun syncScoreProvider(item: DataSourceItem) {
        val application = app()
        if (item.id != "lxns" || application == null || application.prefs.lxnsOAuth.accessToken.isBlank()) {
            showScoreAuth(item.id)
            return
        }
        viewModelScope.launch {
            val result = syncLxnsOAuth()
            if (result.isFailure) {
                _snackbarMessage.value = "同步失败：${result.exceptionOrNull()?.message}"
                if (application.prefs.lxnsOAuth.accessToken.isBlank()) showScoreAuth("lxns")
            }
        }
    }

    suspend fun beginLxnsOAuth(): String =
        (app() ?: error("应用未初始化")).lxnsOAuth.authorizationUrl()

    suspend fun completeLxnsOAuth(code: String): Result<Int> {
        val application = app() ?: return Result.failure(IllegalStateException("应用未初始化"))
        application.lxnsOAuth.exchange(code).getOrElse { return Result.failure(it) }
        return syncLxnsOAuth()
    }

    private suspend fun syncLxnsOAuth(): Result<Int> {
        val application = app() ?: return Result.failure(IllegalStateException("应用未初始化"))
        val token = application.lxnsOAuth.validOrRefresh().getOrElse { return Result.failure(it) }
            ?: return Result.failure(IllegalStateException("落雪授权已失效，请重新授权"))
        val result = application.scoreRepository.fetchLxnsOAuth(token.accessToken)
        onScoreSynced(ScoreSource.LXNS, result)
        return result
    }

    private fun onScoreSynced(source: ScoreSource, result: Result<Int>) {
        result.onSuccess { count ->
            _detailSelectedSource.value = app()?.scoreRepository?.selected?.key ?: "empty"
            refreshScoreProviders()
            refreshCollections()
            _snackbarMessage.value = "${sourceLabel(source)} 同步成功，已更新 $count 条成绩"
        }
    }

    suspend fun syncUsagi(uuid: String, remember: Boolean): Result<Int> =
        syncScoreSource("usagi", uuid, remember)

    suspend fun syncScoreSource(sourceId: String, credential: String, remember: Boolean): Result<Int> {
        val app = app() ?: return Result.failure(IllegalStateException("应用未初始化"))
        val trimmed = credential.trim()
        val source = scoreSourceOf(sourceId)
        if (source == ScoreSource.EMPTY) {
            return Result.failure(IllegalArgumentException("未知数据源"))
        }
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("请填写凭证"))
        }
        val creds = app.prefs.credentials
        val next = if (!remember) when (source) {
            ScoreSource.USAGI -> creds.copy(usagi = "")
            ScoreSource.LXNS -> creds.copy(lxns = "")
            ScoreSource.DIVINGFISH -> creds.copy(divingfish = "")
            ScoreSource.EMPTY -> creds
        } else when (source) {
            ScoreSource.USAGI -> creds.copy(usagi = trimmed)
            ScoreSource.LXNS -> creds.copy(lxns = trimmed)
            ScoreSource.DIVINGFISH -> creds.copy(divingfish = trimmed)
            ScoreSource.EMPTY -> creds
        }
        if (source == ScoreSource.USAGI) _usagiUuid.value = if (remember) trimmed else ""
        app.prefs.setCredentials(next)
        val result = app.scoreRepository.fetch(source, trimmed)
        if (result.isSuccess && source == ScoreSource.LXNS) app.lxnsOAuth.usePersonalToken()
        onScoreSynced(source, result)
        return result
    }

    fun clearUsagiCredential() {
        clearScoreCredential("usagi")
    }

    fun clearScoreCredential(sourceId: String) {
        val app = app() ?: return
        val source = scoreSourceOf(sourceId)
        viewModelScope.launch {
            if (source == ScoreSource.LXNS) app.lxnsOAuth.clear()
            val creds = app.prefs.credentials
            app.prefs.setCredentials(
                when (source) {
                    ScoreSource.USAGI -> creds.copy(usagi = "")
                    ScoreSource.LXNS -> creds.copy(lxns = "")
                    ScoreSource.DIVINGFISH -> creds.copy(divingfish = "")
                    ScoreSource.EMPTY -> creds
                }
            )
            if (source == ScoreSource.USAGI) _usagiUuid.value = ""
            refreshScoreProviders()
            _snackbarMessage.value = "已清除历史凭证"
        }
    }

    fun syncCloud() {
        _snackbarMessage.value = "云端同步暂未实现"
    }

    fun uploadCloud() {
        _snackbarMessage.value = "云端上传暂未实现"
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private fun refreshCollections(selectLabel: String? = _currentCollection.value.name.ifEmpty { null }) {
        val app = app() ?: return
        val colls = app.collectionRepository.getCollections()
        val summaries = colls.map { coll ->
            val songs = buildEntries(coll.list, app)
            summarizeCollection(coll.label, coll.icon, songs)
        }
        _collections.value = summaries
        val match = selectLabel?.let { label -> summaries.find { it.name == label } } ?: summaries.firstOrNull()
        if (match != null) {
            _currentCollection.value = match
            val coll = colls.find { it.label == match.name }
            _collectionEntries.value = if (coll != null) buildEntries(coll.list, app) else emptyList()
        } else {
            _currentCollection.value = EMPTY_COLLECTION
            _collectionEntries.value = emptyList()
        }
        _cloudSyncState.value = CloudSyncState(
            userId = app.prefs.userName.ifEmpty { "未设置" },
            collectionCount = summaries.size,
            isLinked = false,
            lastSyncTime = "本地"
        )
    }

    private fun reloadCurrentEntries() {
        val app = app() ?: return
        val coll = app.collectionRepository.getCollection(_currentCollection.value.name) ?: return
        _collectionEntries.value = buildEntries(coll.list, app)
    }

    private fun buildEntries(ids: Set<String>, app: SongCollectionApp): List<Song> {
        val scores = app.scoreRepository
        val songs = app.songRepository
        val out = ArrayList<Song>(ids.size)
        for (scoreId in ids) {
            val catalog = songs.getSongByScoreId(scoreId) ?: continue
            val parts = parseScoreId(scoreId)
            val stored = scores.getScore(scoreId)
            val score = stored ?: parts?.let { com.day.songcollection.data.ScoreRepository.unplayed(catalog, it) }
            out.add(catalog.toUiSong(score, scoreId, app.chartStatsRepository::get))
        }
        return out
    }

    private fun rebuildCatalogUi() {
        val app = app() ?: return
        catalogUi = app.songRepository.getAllSongs().associate {
            it.id to it.toUiSong(fitOf = app.chartStatsRepository::get)
        }
    }

    private suspend fun runSearch(q: String) {
        val app = app() ?: return
        _luceneHits.value = withContext(Dispatchers.Default) {
            app.searcher.search(q).mapNotNull { catalogUi[it.id] }
        }
    }

    private fun refreshScoreProviders() {
        val repo = app()?.scoreRepository
        fun card(
            source: ScoreSource,
            id: String,
            icon: String,
            name: String,
            description: String,
            emptyHint: String,
            connectedStatus: SourceStatus
        ): DataSourceItem {
            val bucket = repo?.bucket(source)
            val count = bucket?.list?.size ?: 0
            return DataSourceItem(
                id = id,
                icon = icon,
                name = name,
                status = if (count > 0) SourceStatus.CONNECTED else connectedStatus,
                description = description,
                updateTime = if (count > 0) "🕒 上次同步: ${bucket?.updateTime} · $count 条" else emptyHint,
                actionText = "同步成绩"
            )
        }
        _scoreProviders.value = listOf(
            card(
                ScoreSource.LXNS, "lxns", "🌐", "舞萌查分器 (LXNS API)",
                "落雪查分器全曲目成绩同步", "🕒 尚未同步 · 填写 API 密钥后同步", SourceStatus.BINDING
            ),
            card(
                ScoreSource.DIVINGFISH, "diving_fish", "🐟", "水鱼查分器 (DivingFish)",
                "水鱼查分器全曲目成绩同步", "🕒 尚未同步 · 填写导入 Token 后同步", SourceStatus.BINDING
            ),
            card(
                ScoreSource.USAGI, "usagi_card", "🐰", "UsagiCard 兔卡查分器",
                "支持全量 PC 游玩次数统计及全曲目成绩同步",
                "🕒 尚未同步 · 填写 UUID 后同步", SourceStatus.SUPPORTED
            )
        )
        refreshSongSources()
    }

    private fun refreshSongSources() {
        val version = app()?.songRepository?.version
        val fit = app()?.chartStatsRepository
        _dataSources.value = listOf(
            DataSourceItem(
                id = "usagi_meta",
                icon = "📚",
                name = "曲目元数据库",
                status = SourceStatus.UP_TO_DATE,
                description = "官方曲目列表、物量、BPM 与别名索引",
                updateTime = "🕒 本地曲库版本 ${version ?: "-"}",
                actionText = "检查更新"
            ),
            DataSourceItem(
                id = "usagi_fit",
                icon = "✨",
                name = "谱面拟合定数",
                status = if (fit?.hasData == true) SourceStatus.UP_TO_DATE else SourceStatus.BINDING,
                description = "水鱼查分器全网拟合定数与方差",
                updateTime = if (fit?.hasData == true) "🕒 上次同步: ${fit.updateTime} · ${fit.count} 条" else "🕒 尚未同步",
                actionText = "同步拟合"
            )
        )
    }

    private fun defaultSongSources() = listOf(
        DataSourceItem("usagi_meta", "📚", "曲目元数据库", SourceStatus.UP_TO_DATE, "官方曲目列表", "🕒 —", "检查更新"),
        DataSourceItem("usagi_fit", "✨", "谱面拟合定数", SourceStatus.BINDING, "水鱼拟合", "🕒 尚未同步", "同步拟合")
    )

    private fun defaultScoreProviders() = listOf(
        DataSourceItem("lxns", "🌐", "落雪查分器 (LXNS API)", SourceStatus.BINDING, "落雪查分器", "🕒 尚未同步", "同步成绩"),
        DataSourceItem("diving_fish", "🐟", "水鱼查分器 (DivingFish)", SourceStatus.BINDING, "水鱼查分器", "🕒 尚未同步", "同步成绩"),
        DataSourceItem("usagi_card", "🐰", "UsagiCard 兔卡查分器", SourceStatus.SUPPORTED, "支持 PC", "🕒 尚未同步", "同步成绩")
    )
}

internal fun scoreSourceOf(id: String): ScoreSource = when (id) {
    "lxns" -> ScoreSource.LXNS
    "diving_fish", "divingfish" -> ScoreSource.DIVINGFISH
    "usagi_card", "usagi" -> ScoreSource.USAGI
    else -> ScoreSource.EMPTY
}

private fun sourceLabel(source: ScoreSource): String = when (source) {
    ScoreSource.LXNS -> "落雪"
    ScoreSource.DIVINGFISH -> "水鱼"
    ScoreSource.USAGI -> "Usagi"
    ScoreSource.EMPTY -> "数据源"
}

internal fun filterCollection(
    songs: List<Song>,
    luceneIds: Set<Int>?,
    filter: FilterState,
    sort: SortState,
    fitConstant: Boolean
): List<Song> {
    var list = songs
    if (luceneIds != null) {
        list = list.filter { it.id.toIntOrNull() in luceneIds }
    }
    if (!filter.includeUnplayed) {
        list = list.filter { it.userScore?.isPlayed == true }
    }
    if (filter.selectedDifficulty != null) {
        list = list.filter { it.userScore?.difficulty == filter.selectedDifficulty }
    }
    if (filter.selectedGenre != null && filter.selectedGenre != "全部") {
        list = list.filter { it.genre.contains(filter.selectedGenre, ignoreCase = true) }
    }
    list = list.filter { matchesSongVersion(it.version, filter.selectedVersion) }
    if (filter.selectedMapRegions.isNotEmpty()) {
        list = list.filter { song ->
            filter.selectedMapRegions.any { region -> song.mapRegion.contains(region, ignoreCase = true) }
        }
    }
    if (filter.selectedDxStars.isNotEmpty()) {
        list = list.filter { song ->
            val stars = song.userScore?.dxStars ?: 0
            filter.selectedDxStars.contains(stars)
        }
    }
    if (filter.selectedComboMedals.isNotEmpty()) {
        list = list.filter { song ->
            val medal = song.userScore?.comboMedal ?: ComboMedal.NONE
            filter.selectedComboMedals.contains(medal)
        }
    }
    if (filter.selectedSyncMedals.isNotEmpty()) {
        list = list.filter { song ->
            val medal = song.userScore?.syncMedal ?: SyncMedal.NONE
            filter.selectedSyncMedals.contains(medal)
        }
    }
    if (filter.selectedChartTypes.isNotEmpty()) {
        list = list.filter { song ->
            val type = song.userScore?.chartType ?: ChartType.DX
            filter.selectedChartTypes.contains(type)
        }
    }
    list = list.filter { song ->
        val chart = chartOf(song)
        val constant = if (fitConstant) (chart?.fitConstant ?: 0.0) else (chart?.officialConstant ?: 0.0)
        constant in filter.minConstant.toDouble()..filter.maxConstant.toDouble()
    }
    fun <T : Comparable<T>> ordered(sel: (Song) -> T) =
        if (sort.direction == SortDirection.DESC) list.sortedByDescending(sel) else list.sortedBy(sel)
    return when (sort.field) {
        SortField.CONSTANT -> ordered { chartOf(it)?.officialConstant ?: 0.0 }
        SortField.FIT_CONSTANT -> ordered { chartOf(it)?.fitConstant ?: 0.0 }
        SortField.FIT_DELTA -> ordered { kotlin.math.abs(chartOf(it)?.fitDelta ?: 0.0) }
        SortField.ACHIEVEMENT -> ordered { it.userScore?.achievement ?: 0.0 }
        SortField.DX_SCORE -> ordered { dxScoreRadioOf(it) }
        SortField.PLAY_COUNT -> ordered { it.userScore?.playCount ?: 0 }
        SortField.TITLE -> ordered { it.title }
    }
}

private fun songScores(song: Song, repo: com.day.songcollection.data.ScoreRepository?): List<TagScore> {
    val id = song.id.toIntOrNull() ?: return emptyList()
    return repo?.scoresForSong(id)?.map { TagScore(it.levelIndex, it.achievements) }.orEmpty()
}

private fun chartOf(song: Song): Chart? {
    val score = song.userScore
    return if (score != null) song.chart(score.chartType, score.difficulty) else song.charts.firstOrNull()
}

private fun dxScoreRadioOf(song: Song): Double {
    val score = song.userScore ?: return 0.0
    return dxScoreRadio(score.dxScore, (chartOf(song)?.notes?.totalNotes ?: 0) * 3)
}
