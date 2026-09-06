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
    val groupId: Int
)

data class TagGroupItem(
    val id: Int,
    val name: String
)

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

