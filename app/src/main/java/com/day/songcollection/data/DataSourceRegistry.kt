package com.day.songcollection.data

import androidx.annotation.DrawableRes
import com.day.songcollection.R
import com.day.songcollection.data.model.ScoreSource
import com.day.songcollection.model.DataSourceItem
import com.day.songcollection.model.SourceStatus

private data class ScoreProviderSpec(
    val source: ScoreSource,
    val id: String,
    @field:DrawableRes val iconRes: Int,
    val name: String,
    val description: String,
    val emptyHint: String,
    val defaultStatus: SourceStatus
)

/**
 * 统一数据源卡片的定义与快照构建（单一来源，避免 default 与 refresh 两套硬编码）。
 */
object DataSourceRegistry {
    private val scoreProviderSpecs = listOf(
        ScoreProviderSpec(
            source = ScoreSource.LXNS,
            id = "lxns",
            iconRes = R.drawable.lxns_logo,
            name = "落雪查分器(LXNS)",
            description = "落雪查分器",
            emptyHint = "🕒 尚未同步 · 填写 API 密钥后同步",
            defaultStatus = SourceStatus.BINDING
        ),
        ScoreProviderSpec(
            source = ScoreSource.DIVINGFISH,
            id = "diving_fish",
            iconRes = R.drawable.divingfish_logo,
            name = "水鱼查分器 (DivingFish)",
            description = "水鱼查分器",
            emptyHint = "🕒 尚未同步 · 填写导入 Token 后同步",
            defaultStatus = SourceStatus.BINDING
        ),
        ScoreProviderSpec(
            source = ScoreSource.USAGI,
            id = "usagi_card",
            iconRes = R.drawable.usagi_logo,
            name = "UsagiCard 兔卡查分器",
            description = "兔卡查分器,该数据源支持游玩次数显示",
            emptyHint = "🕒 尚未同步 · 填写 UUID 后同步",
            defaultStatus = SourceStatus.BINDING
        )
    )

    fun buildSongSources(
        songRepository: SongRepository?,
        chartStatsRepository: ChartStatsRepository?,
        tagRepository: DxRatingTagRepository? = null
    ): List<DataSourceItem> {
        val catalog = songRepository?.catalogInfo
        val hasFit = chartStatsRepository?.hasData == true
        return listOf(
            DataSourceItem(
                id = "usagi_meta",
                name = "歌曲数据源",
                status = SourceStatus.UP_TO_DATE,
                description = "歌曲基础信息，从Usagi获取",
                updateTime = if (catalog != null) {
                    "🕒 更新时间：${catalog.updateTime} · ${catalog.count} 首"
                } else {
                    "🕒 曲库尚未加载"
                },
                actionText = "检查更新"
            ),
            DataSourceItem(
                id = "usagi_fit",
                name = "谱面拟合定数",
                status = if (hasFit) SourceStatus.UP_TO_DATE else SourceStatus.BINDING,
                description = "水鱼查分器的拟合数据",
                updateTime = if (hasFit) {
                    "🕒 上次同步: ${chartStatsRepository!!.updateTime} · ${chartStatsRepository.count} 条"
                } else {
                    "🕒 尚未同步"
                },
                actionText = "同步拟合"
            ),
            DataSourceItem(
                id = "dxrating_tags",
                name = "铺面标签、定数历史数据",
                iconRes = R.drawable.dxrating_logo,
                status = SourceStatus.UP_TO_DATE,
                description = "Data from DXRating (dxrating.net)",
                updateTime = if (tagRepository?.index?.value?.isDxRatingSnapshot == true) {
                    "已缓存 DXRating 标签"
                } else {
                    "使用内置标签"
                },
                actionText = "检查更新"
            )
        )
    }

    fun buildScoreProviders(scoreRepository: ScoreRepository?, prefs: AppPreferences?): List<DataSourceItem> =
        scoreProviderSpecs.map { spec ->
            val bucket = scoreRepository?.bucket(spec.source)
            val count = bucket?.list?.size ?: 0
            val hasSavedCredential = when (spec.source) {
                ScoreSource.LXNS -> !prefs?.credentials?.lxns.isNullOrBlank() ||
                    !prefs?.lxnsOAuth?.accessToken.isNullOrBlank() || !prefs?.lxnsOAuth?.refreshToken.isNullOrBlank()
                ScoreSource.DIVINGFISH -> !prefs?.credentials?.divingfish.isNullOrBlank()
                ScoreSource.USAGI -> !prefs?.credentials?.usagi.isNullOrBlank()
                ScoreSource.EMPTY -> false
            }
            DataSourceItem(
                id = spec.id,
                iconRes = spec.iconRes,
                name = spec.name,
                status = if (hasSavedCredential) SourceStatus.CONNECTED else spec.defaultStatus,
                description = spec.description,
                updateTime = when {
                    count > 0 -> "🕒 上次同步: ${bucket?.updateTime} · $count 条"
                    hasSavedCredential -> "🕒 暂无本地成绩"
                    else -> spec.emptyHint
                },
                actionText = "同步成绩",
                hasSavedCredential = hasSavedCredential
            )
        }

    fun scoreSourceOf(id: String): ScoreSource = when (id) {
        "lxns" -> ScoreSource.LXNS
        "diving_fish", "divingfish" -> ScoreSource.DIVINGFISH
        "usagi_card", "usagi" -> ScoreSource.USAGI
        else -> ScoreSource.EMPTY
    }

    fun sourceLabel(source: ScoreSource): String = when (source) {
        ScoreSource.LXNS -> "落雪"
        ScoreSource.DIVINGFISH -> "水鱼"
        ScoreSource.USAGI -> "Usagi"
        ScoreSource.EMPTY -> "数据源"
    }
}
