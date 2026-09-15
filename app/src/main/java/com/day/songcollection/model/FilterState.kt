package com.day.songcollection.model

enum class SortField(val label: String, val description: String, val icon: String, val shortLabel: String) {
    CONSTANT("谱面定数 (Constant)", "按官方定数高低排序", "🎯", "定数"),
    FIT_CONSTANT("拟合定数 (Fit)", "按水鱼拟合定数排序", "📐", "拟合"),
    FIT_DELTA("拟合定数差 (Fit Delta)", "按拟合定数与官方定数差值绝对值排序", "↕️", "拟合差"),
    ACHIEVEMENT("达成率 (Achievement)", "按历史个人最高达成率排序", "🏆", "达成率"),
    DX_SCORE("DX 分数 (DX Score)", "按 DX 分数占比 (成绩/理论满分) 排序", "⭐", "DX分"),
    PLAY_COUNT("游玩次数 (Play Count)", "按单曲练习游玩总次数 (PC) 排序", "🎮", "PC"),
    TITLE("曲名 (Title A-Z / 拼音)", "按曲目标题字母及假名排序", "🔤", "曲名")
}

enum class SortDirection(val label: String) {
    DESC("↓ 降序 (从高到低 / Z-A)"),
    ASC("↑ 升序 (从低到高 / A-Z)")
}

data class SortState(
    val field: SortField = SortField.CONSTANT,
    val direction: SortDirection = SortDirection.DESC
)

data class FilterState(
    val selectedDifficulty: Difficulty? = null,
    val minConstant: Float = 1.0f,
    val maxConstant: Float = 15.0f,
    val selectedGenre: String? = null,
    val selectedVersion: String? = null,
    val selectedMapRegions: Set<String> = emptySet(),
    val selectedComboMedals: Set<ComboMedal> = emptySet(),
    val selectedSyncMedals: Set<SyncMedal> = emptySet(),
    val selectedDxStars: Set<Int> = emptySet(),
    val selectedChartTypes: Set<ChartType> = setOf(ChartType.DX, ChartType.STANDARD, ChartType.UTAGE),
    val includeUnplayed: Boolean = true
) {
    val activeCount: Int
        get() {
            var count = 0
            if (selectedDifficulty != null) count++
            if (minConstant > 1.0f || maxConstant < 15.0f) count++
            if (selectedGenre != null) count++
            if (selectedVersion != null) count++
            if (selectedMapRegions.isNotEmpty()) count++
            if (selectedComboMedals.isNotEmpty()) count++
            if (selectedSyncMedals.isNotEmpty()) count++
            if (selectedDxStars.isNotEmpty()) count++
            if (selectedChartTypes.size != 3) count++
            return count
        }
}

data class AdvancedSearchState(
    val minBpm: Int = 50,
    val maxBpm: Int = 350,
    val tags: List<SearchTag> = emptyList(),
    val selectedGenre: String? = null,
    val matchAllTags: Boolean = true
)
