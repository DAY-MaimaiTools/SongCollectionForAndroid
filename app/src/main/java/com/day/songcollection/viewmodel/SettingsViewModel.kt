package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.data.DataSourceRegistry
import com.day.songcollection.data.model.ScoreSource
import com.day.songcollection.model.DataSourceItem
import com.day.songcollection.preview.PreviewCache
import com.day.songcollection.preview.PreviewCacheUsage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val dataSources: List<DataSourceItem> = emptyList(),
    val scoreProviders: List<DataSourceItem> = emptyList(),
    val authDialogSource: String? = null,
    val syncingCatalog: Boolean = false,
    val syncingTags: Boolean = false,
    val syncingLxns: Boolean = false,
    val clearingScoreCredential: String? = null,
    val previewCacheUsage: PreviewCacheUsage? = null,
    val clearingPreviewCache: Boolean = false
)

class SettingsViewModel(
    application: Application = Application()
) : AndroidViewModel(application) {

    private fun app(): SongCollectionApp? = getApplication<Application>() as? SongCollectionApp

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        val app = app()
        if (app != null) {
            viewModelScope.launch {
                merge(
                    app.catalogStore.catalogVersion.drop(1),
                    app.catalogStore.scoreVersion.drop(1),
                    app.tagRepository.index.map { Unit }
                ).collect {
                    refreshSources()
                }
            }
        }
    }

    private fun buildInitialState(): SettingsUiState {
        val app = app()
        return SettingsUiState(
            dataSources = DataSourceRegistry.buildSongSources(app?.songRepository, app?.chartStatsRepository, app?.tagRepository),
            scoreProviders = DataSourceRegistry.buildScoreProviders(app?.scoreRepository, app?.prefs)
        )
    }

    fun showScoreAuth(sourceId: String?) {
        val state = _uiState.value
        if (sourceId != null && (state.clearingScoreCredential != null || state.syncingLxns)) return
        _uiState.update { it.copy(authDialogSource = sourceId) }
    }

    suspend fun refreshPreviewCache() {
        val app = app() ?: return
        if (_uiState.value.clearingPreviewCache) return
        val usage = PreviewCache.usage(app.cacheDir)
        _uiState.update { if (it.clearingPreviewCache) it else it.copy(previewCacheUsage = usage) }
    }

    fun clearPreviewCache(onMessage: (String) -> Unit) {
        val app = app() ?: return
        if (_uiState.value.clearingPreviewCache) return
        _uiState.update { it.copy(clearingPreviewCache = true) }
        viewModelScope.launch {
            try {
                val success = PreviewCache.clear(app.cacheDir)
                val usage = PreviewCache.usage(app.cacheDir)
                _uiState.update { it.copy(previewCacheUsage = usage) }
                onMessage(if (success) "已清理谱面预览缓存" else "未能完全清理谱面预览缓存，请重试")
            } finally {
                _uiState.update { it.copy(clearingPreviewCache = false) }
            }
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

    fun syncDataSource(item: DataSourceItem, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val app = app() ?: return@launch
            when (item.id) {
                "dxrating_tags" -> {
                    if (_uiState.value.syncingTags) return@launch
                    _uiState.update { it.copy(syncingTags = true) }
                    try {
                        val result = app.tagRepository.refresh()
                        onMessage(result.fold(
                            onSuccess = { if (it) "铺面标签已更新" else "铺面标签已是最新" },
                            onFailure = { "铺面标签更新失败，继续使用本地数据：${it.message}" }
                        ))
                    } finally {
                        _uiState.update { it.copy(syncingTags = false) }
                        refreshSources()
                    }
                }
                "usagi_meta" -> {
                    if (_uiState.value.syncingCatalog) return@launch
                    _uiState.update { it.copy(syncingCatalog = true) }
                    try {
                        val result = app.updateCatalog()
                        onMessage(
                            result.fold(
                                onSuccess = { update ->
                                    when {
                                        !update.changed -> "曲目数据已是最新，共 ${update.count} 首"
                                        update.countDelta > 0 -> "曲目数据已更新，净增 ${update.countDelta} 首，共 ${update.count} 首"
                                        update.countDelta < 0 -> "曲目数据已更新，净减 ${-update.countDelta} 首，共 ${update.count} 首"
                                        else -> "曲目数据已更新，共 ${update.count} 首"
                                    }
                                },
                                onFailure = { "更新失败：${it.message}" }
                            )
                        )
                        refreshSources()
                    } finally {
                        _uiState.update { it.copy(syncingCatalog = false) }
                    }
                }
                "usagi_fit" -> {
                    onMessage("正在同步拟合定数...")
                    val result = app.chartStatsRepository.updateFromApi()
                    onMessage(
                        result.fold(
                            onSuccess = { "拟合定数已更新，$it 条" },
                            onFailure = { "同步失败：${it.message}" }
                        )
                    )
                    if (result.isSuccess) {
                        withContext(Dispatchers.IO) { app.catalogStore.rebuildCatalogUi() }
                    }
                    refreshSources()
                }
                else -> onMessage("${item.name} 暂未实现")
            }
        }
    }

    fun syncScoreProvider(item: DataSourceItem, onMessage: (String) -> Unit) {
        val state = _uiState.value
        if (state.syncingLxns || state.clearingScoreCredential != null) return
        val app = app()
        if (item.id != "lxns" || app == null || app.prefs.lxnsOAuth.accessToken.isBlank()) {
            showScoreAuth(item.id)
            return
        }
        _uiState.update { it.copy(syncingLxns = true) }
        viewModelScope.launch {
            val result = try {
                syncLxnsOAuth(onMessage)
            } finally {
                _uiState.update { it.copy(syncingLxns = false) }
                refreshSources()
            }
            result.onFailure {
                onMessage("同步失败：${it.message}")
                if (app.prefs.lxnsOAuth.accessToken.isBlank()) showScoreAuth("lxns")
            }
        }
    }

    suspend fun beginLxnsOAuth(): String =
        (app() ?: error("应用未初始化")).lxnsOAuth.authorizationUrl()

    suspend fun completeLxnsOAuth(code: String, onMessage: (String) -> Unit): Result<Int> {
        val app = app() ?: return Result.failure(IllegalStateException("应用未初始化"))
        app.lxnsOAuth.exchange(code).getOrElse { return Result.failure(it) }
        return syncLxnsOAuth(onMessage).also { refreshSources() }
    }

    suspend fun syncScoreSource(
        sourceId: String,
        credential: String,
        remember: Boolean,
        onMessage: (String) -> Unit
    ): Result<Int> {
        val app = app() ?: return Result.failure(IllegalStateException("应用未初始化"))
        val trimmed = credential.trim()
        val source = DataSourceRegistry.scoreSourceOf(sourceId)
        if (source == ScoreSource.EMPTY) {
            return Result.failure(IllegalArgumentException("未知数据源"))
        }
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("请填写凭证"))
        }
        val creds = app.prefs.credentials
        val valueToSave = if (remember) trimmed else ""
        val next = when (source) {
            ScoreSource.USAGI -> creds.copy(usagi = valueToSave)
            ScoreSource.LXNS -> creds.copy(lxns = valueToSave)
            ScoreSource.DIVINGFISH -> creds.copy(divingfish = valueToSave)
            ScoreSource.EMPTY -> creds
        }
        app.prefs.setCredentials(next)
        val result = app.scoreRepository.fetch(source, trimmed)
        if (result.isSuccess && source == ScoreSource.LXNS) app.lxnsOAuth.usePersonalToken()
        onScoreSynced(source, result, onMessage)
        if (result.isFailure) refreshSources()
        return result
    }

    fun clearScoreCredential(sourceId: String, onMessage: (String) -> Unit) {
        val app = app() ?: return
        val source = DataSourceRegistry.scoreSourceOf(sourceId)
        val state = _uiState.value
        if (source == ScoreSource.EMPTY || state.syncingLxns || state.clearingScoreCredential != null) return
        _uiState.update { it.copy(clearingScoreCredential = sourceId) }
        viewModelScope.launch {
            try {
                when (source) {
                    ScoreSource.LXNS -> app.lxnsOAuth.clear()
                    ScoreSource.USAGI -> app.prefs.setCredentials(app.prefs.credentials.copy(usagi = ""))
                    ScoreSource.DIVINGFISH -> app.prefs.setCredentials(app.prefs.credentials.copy(divingfish = ""))
                    ScoreSource.EMPTY -> Unit
                }
                onMessage("已删除本机保存的${DataSourceRegistry.sourceLabel(source)}凭证")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onMessage("无法删除凭证，请重试")
            } finally {
                refreshSources()
                _uiState.update { it.copy(clearingScoreCredential = null) }
            }
        }
    }

    private suspend fun syncLxnsOAuth(onMessage: (String) -> Unit): Result<Int> {
        val app = app() ?: return Result.failure(IllegalStateException("应用未初始化"))
        val token = app.lxnsOAuth.validOrRefresh().getOrElse { return Result.failure(it) }
            ?: return Result.failure(IllegalStateException("落雪授权已失效，请重新授权"))
        val result = app.scoreRepository.fetchLxnsOAuth(token.accessToken)
        onScoreSynced(ScoreSource.LXNS, result, onMessage)
        return result
    }

    private fun onScoreSynced(source: ScoreSource, result: Result<Int>, onMessage: (String) -> Unit) {
        result.onSuccess { count ->
            app()?.catalogStore?.notifyScoresChanged()
            refreshSources()
            onMessage("${DataSourceRegistry.sourceLabel(source)} 同步成功，已更新 $count 条成绩")
        }
    }

    private fun refreshSources() {
        val app = app()
        _uiState.update {
            it.copy(
                dataSources = DataSourceRegistry.buildSongSources(app?.songRepository, app?.chartStatsRepository, app?.tagRepository),
                scoreProviders = DataSourceRegistry.buildScoreProviders(app?.scoreRepository, app?.prefs)
            )
        }
    }
}
