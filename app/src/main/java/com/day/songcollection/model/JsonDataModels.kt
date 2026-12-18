package com.day.songcollection.model

data class VersionItem(
    val id: String,
    val labelFull: String,
    val alias: String,
    val versionId: Int
)

fun matchesSongVersion(songVersion: String, selected: String?): Boolean {
    if (selected.isNullOrEmpty() || selected == "全部") return true
    if (selected == "ALL FiNALE") return "DX" !in songVersion
    return songVersion == selected
}

fun List<VersionItem>.splitVersionRows(): Pair<List<VersionItem>, List<VersionItem>> {
    val classic = filter { it.versionId < 20000 }
        .sortedWith(compareBy({ if (it.id == "ALL FiNALE") 0 else 1 }, { it.versionId }))
    val dx = filter { it.versionId >= 20000 }.sortedBy { it.versionId }
    return classic to dx
}

data class GenreItem(
    val label: String,
    val value: String
)

data class MapRegionItem(
    val label: String,
    val value: String
)

data class TagItem(
    val id: Int,
    val name: String,
    val groupId: Int,
    val description: String = ""
)

data class TagGroupItem(
    val id: Int,
    val name: String,
    val color: String = "#94A3B8"
)

data class TagChartKey(val internalId: Int, val type: String, val difficulty: String)

data class TagIndex(
    val groups: List<TagGroupItem> = emptyList(),
    private val tagsById: Map<Int, TagItem> = emptyMap(),
    private val chartTagIds: Map<String, List<Int>> = emptyMap(),
    private val publicChartTagIds: Map<TagChartKey, List<Int>>? = null,
    private val utageKeysById: Map<Int, TagChartKey> = emptyMap(),
    private val chartLevelHistory: Map<TagChartKey, Map<String, Double>> = emptyMap()
) {
    val isDxRatingSnapshot: Boolean get() = publicChartTagIds != null

    private fun typeKey(chart: Chart): String = when (chart.chartType) {
        ChartType.DX -> "dx"
        ChartType.STANDARD -> "std"
        ChartType.UTAGE -> "utage"
    }

    private fun diffKey(chart: Chart): String? = when (chart.difficulty) {
        Difficulty.BASIC -> "basic"
        Difficulty.ADVANCED -> "advanced"
        Difficulty.EXPERT -> "expert"
        Difficulty.MASTER -> "master"
        Difficulty.REMASTER -> "remaster"
        Difficulty.UTAGE -> null
    }

    private fun publicKey(chart: Chart, internalId: Int?): TagChartKey? {
        if (internalId == null) return null
        if (chart.chartType == ChartType.UTAGE) return utageKeysById[internalId]
        return TagChartKey(internalId, typeKey(chart), diffKey(chart) ?: return null)
    }

    fun levelHistoryFor(chart: Chart, internalId: Int?): Map<String, Double> =
        publicKey(chart, internalId)?.let { chartLevelHistory[it] }.orEmpty()

    fun groupsFor(title: String, chart: Chart, internalId: Int?): List<Pair<TagGroupItem, List<TagItem>>> {
        val ids = if (publicChartTagIds != null) {
            val key = publicKey(chart, internalId) ?: return emptyList()
            publicChartTagIds[key].orEmpty()
        } else {
            val typeKey = typeKey(chart)
            val diffKey = diffKey(chart) ?: return emptyList()
            chartTagIds["$title|$typeKey|$diffKey"]
                ?: if (diffKey == "advanced") chartTagIds["$title|$typeKey|advance"].orEmpty() else emptyList()
        }
        if (ids.isEmpty()) return emptyList()
        val items = ids.mapNotNull { tagsById[it] }
        return groups.map { g -> g to items.filter { it.groupId == g.id } }.filter { it.second.isNotEmpty() }
    }
}

data class BatchImportChartItem(
    val key: String,
    val songId: String,
    val title: String,
    val artist: String,
    val chartType: String,
    val diffIndex: Int,
    val diffLabel: String,
    val levelValue: Double,
    val levelDisplay: String
)

