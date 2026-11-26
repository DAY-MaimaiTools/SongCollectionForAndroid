package com.day.songcollection.data

import com.day.songcollection.data.model.ScoreSource
import com.day.songcollection.model.DataSourceItem
import com.day.songcollection.model.SourceStatus

private data class ScoreProviderSpec(
    val source: ScoreSource,
    val id: String,
    val icon: String,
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
            icon = "❄\uFE0F",
            name = "落雪查分器(LXNS)",
            description = "落雪查分器",
            emptyHint = "🕒 尚未同步 · 填写 API 密钥后同步",
            defaultStatus = SourceStatus.BINDING
        ),
        ScoreProviderSpec(
            source = ScoreSource.DIVINGFISH,
            id = "diving_fish",
            icon = "🐟",
            name = "水鱼查分器 (DivingFish)",
            description = "水鱼查分器",
            emptyHint = "🕒 尚未同步 · 填写导入 Token 后同步",
            defaultStatus = SourceStatus.BINDING
        ),
        ScoreProviderSpec(
            source = ScoreSource.USAGI,
            id = "usagi_card",
            icon = "🐰",
            name = "UsagiCard 兔卡查分器",
            description = "兔卡查分器,该数据源支持游玩次数显示",
            emptyHint = "🕒 尚未同步 · 填写 UUID 后同步",
            defaultStatus = SourceStatus.BINDING
        )
    )

    fun buildSongSources(
        songRepository: SongRepository?,
        chartStatsRepository: ChartStatsRepository?
    ): List<DataSourceItem> {
        val version = songRepository?.version
        val hasFit = chartStatsRepository?.hasData == true
        return listOf(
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
                status = if (hasFit) SourceStatus.UP_TO_DATE else SourceStatus.BINDING,
                description = "水鱼查分器全网拟合定数与方差",
                updateTime = if (hasFit) {
                    "🕒 上次同步: ${chartStatsRepository!!.updateTime} · ${chartStatsRepository.count} 条"
                } else {
                    "🕒 尚未同步"
                },
                actionText = "同步拟合"
            )
        )
    }

    fun buildScoreProviders(scoreRepository: ScoreRepository?): List<DataSourceItem> =
        scoreProviderSpecs.map { spec ->
            val bucket = scoreRepository?.bucket(spec.source)
            val count = bucket?.list?.size ?: 0
            DataSourceItem(
                id = spec.id,
                icon = spec.icon,
                name = spec.name,
                status = if (count > 0) SourceStatus.CONNECTED else spec.defaultStatus,
                description = spec.description,
                updateTime = if (count > 0) "🕒 上次同步: ${bucket?.updateTime} · $count 条" else spec.emptyHint,
                actionText = "同步成绩"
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
