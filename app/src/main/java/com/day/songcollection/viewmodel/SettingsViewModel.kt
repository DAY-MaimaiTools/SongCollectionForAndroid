package com.day.songcollection.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.day.songcollection.SongCollectionApp
import com.day.songcollection.data.DataSourceRegistry
import com.day.songcollection.data.model.ScoreSource
import com.day.songcollection.model.DataSourceItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val dataSources: List<DataSourceItem> = emptyList(),
    val scoreProviders: List<DataSourceItem> = emptyList(),
    val authDialogSource: String? = null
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
                    app.catalogStore.scoreVersion.drop(1)
                ).collect {
                    refreshSources()
                }
            }
        }
    }

    private fun buildInitialState(): SettingsUiState {
        val app = app()
        return SettingsUiState(
            dataSources = DataSourceRegistry.buildSongSources(app?.songRepository, app?.chartStatsRepository),
            scoreProviders = DataSourceRegistry.buildScoreProviders(app?.scoreRepository)
        )
    }

    fun showScoreAuth(sourceId: String?) {
        _uiState.update { it.copy(authDialogSource = sourceId) }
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
                "usagi_meta" -> {
                    onMessage("正在检查曲目更新...")
                    val result = app.updateCatalog()
                    onMessage(
                        result.fold(
                            onSuccess = { if (it) "曲目数据已更新" else "曲目数据已是最新" },
                            onFailure = { "更新失败：${it.message}" }
                        )
                    )
                    refreshSources()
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
        val app = app()
        if (item.id != "lxns" || app == null || app.prefs.lxnsOAuth.accessToken.isBlank()) {
            showScoreAuth(item.id)
            return
        }
        viewModelScope.launch {
            val result = syncLxnsOAuth(onMessage)
            if (result.isFailure) {
                onMessage("同步失败：${result.exceptionOrNull()?.message}")
                if (app.prefs.lxnsOAuth.accessToken.isBlank()) showScoreAuth("lxns")
            }
        }
    }

    suspend fun beginLxnsOAuth(): String =
        (app() ?: error("应用未初始化")).lxnsOAuth.authorizationUrl()

    suspend fun completeLxnsOAuth(code: String, onMessage: (String) -> Unit): Result<Int> {
        val app = app() ?: return Result.failure(IllegalStateException("应用未初始化"))
        app.lxnsOAuth.exchange(code).getOrElse { return Result.failure(it) }
        return syncLxnsOAuth(onMessage)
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
        return result
    }

    fun clearScoreCredential(sourceId: String, onMessage: (String) -> Unit) {
        val app = app() ?: return
        val source = DataSourceRegistry.scoreSourceOf(sourceId)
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
            refreshSources()
            onMessage("已清除历史凭证")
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
                dataSources = DataSourceRegistry.buildSongSources(app?.songRepository, app?.chartStatsRepository),
                scoreProviders = DataSourceRegistry.buildScoreProviders(app?.scoreRepository)
            )
        }
    }
}
