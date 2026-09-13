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

data class TagIndex(
    val groups: List<TagGroupItem> = emptyList(),
    private val tagsById: Map<Int, TagItem> = emptyMap(),
    private val chartTagIds: Map<String, List<Int>> = emptyMap()
) {
    fun groupsFor(title: String, type: ChartType, diff: Difficulty): List<Pair<TagGroupItem, List<TagItem>>> {
        val typeKey = when (type) {
            ChartType.DX -> "dx"
            ChartType.STANDARD -> "std"
            ChartType.UTAGE -> "utage"
        }
        val diffKey = when (diff) {
            Difficulty.BASIC -> "basic"
            Difficulty.ADVANCED -> "advanced"
            Difficulty.EXPERT -> "expert"
            Difficulty.MASTER -> "master"
            Difficulty.REMASTER -> "remaster"
            Difficulty.UTAGE -> return emptyList()
        }
        val ids = chartTagIds["$title|$typeKey|$diffKey"]
            ?: if (diff == Difficulty.ADVANCED) chartTagIds["$title|$typeKey|advance"].orEmpty() else emptyList()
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

