package com.day.songcollection.data

import android.content.Context
import com.day.songcollection.model.*
import org.json.JSONArray
import org.json.JSONObject
import com.day.songcollection.data.model.Song as CatalogSong

object AssetDataManager {

    fun loadVersions(context: Context): List<VersionItem> {
        return try {
            val jsonString = context.assets.open("data/versions.json").bufferedReader().use { it.readText() }
            val array = JSONArray(jsonString)
            val list = mutableListOf<VersionItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    VersionItem(
                        id = obj.optString("id"),
                        labelFull = obj.optString("label_full"),
                        alias = obj.optString("alias"),
                        versionId = obj.optInt("version_id")
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun loadGenres(context: Context): List<GenreItem> {
        return try {
            val jsonString = context.assets.open("data/song_genres.json").bufferedReader().use { it.readText() }
            val array = JSONArray(jsonString)
            val list = mutableListOf<GenreItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    GenreItem(
                        label = obj.optString("label"),
                        value = obj.optString("value")
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun loadMapRegions(context: Context): List<MapRegionItem> {
        return try {
            val jsonString = context.assets.open("data/song_maps.json").bufferedReader().use { it.readText() }
            val array = JSONArray(jsonString)
            val list = mutableListOf<MapRegionItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    MapRegionItem(
                        label = obj.optString("label"),
                        value = obj.optString("value")
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun loadTagIndex(context: Context): TagIndex = try {
        parseTagData(context.assets.open("data/tag_data.json").bufferedReader().use { it.readText() })
    } catch (_: Exception) {
        TagIndex()
    }

    fun parseTagData(jsonString: String): TagIndex {
        return try {
            parseTagSnapshot(JSONObject(jsonString))
        } catch (_: Exception) {
            TagIndex()
        }
    }

    internal fun parseTagSnapshot(root: JSONObject): TagIndex {
        val groups = root.getJSONArray("tagGroups").objects().map { group ->
            val id = group.getInt("id")
            val name = group.optJSONObject("localized_name")?.optString("zh-Hans")
                ?: group.optString("name", "分类$id")
            TagGroupItem(id = id, name = name, color = group.optString("color", "#94A3B8"))
        }.toList()
        val tagsById = root.getJSONArray("tags").objects().mapNotNull { tag ->
            val name = tag.optJSONObject("localized_name")?.optString("zh-Hans").orEmpty()
                .ifEmpty { tag.optString("name") }
            if (name.isEmpty()) return@mapNotNull null
            TagItem(
                id = tag.getInt("id"),
                name = name,
                groupId = tag.getInt("group_id"),
                description = tag.optJSONObject("localized_description")?.optString("zh-Hans").orEmpty()
            )
        }.associateBy { it.id }
        val associations = root.getJSONArray("tagSongs")
        if (root.has("songs")) {
            require(groups.isNotEmpty() && tagsById.isNotEmpty()) { "Missing tag definitions" }
            val mappings = DxRatingTagMappings.from(root.getJSONArray("songs"), associations)
            return TagIndex(
                groups, tagsById,
                publicChartTagIds = mappings.tags,
                utageKeysById = mappings.utageKeys,
                chartLevelHistory = mappings.history
            )
        }
        val chartTagIds = HashMap<String, MutableList<Int>>()
        associations.objects().forEach { row ->
            val key = "${row.optString("song_id")}|${row.optString("sheet_type")}|${row.optString("sheet_difficulty")}"
            chartTagIds.getOrPut(key) { mutableListOf() }.add(row.optInt("tag_id"))
        }
        return TagIndex(groups, tagsById, chartTagIds)
    }

    private var cachedCharts: List<BatchImportChartItem>? = null
    private val DIFF_LABELS = listOf("BAS", "ADV", "EXP", "MAS", "Re:MAS")

    fun chartsFromCatalog(songs: List<CatalogSong>): List<BatchImportChartItem> = buildList {
        songs.forEach { song ->
            val difficulties = song.difficulties
            fun appendCharts(type: String, charts: List<com.day.songcollection.data.model.SongDifficulty>) {
                charts.forEach { chart ->
                    val label = if (chart.levelIndex in DIFF_LABELS.indices) DIFF_LABELS[chart.levelIndex] else chart.levelIndex.toString()
                    val utage = type == "utage"
                    val id = if (utage) chart.diffId ?: song.id else song.id
                    add(BatchImportChartItem(
                        key = "${id}_${type}_${chart.levelIndex}", songId = song.id.toString(),
                        title = song.title, artist = song.artist, chartType = type,
                        diffIndex = if (utage) -1 else chart.levelIndex,
                        diffLabel = if (utage) "宴" else label,
                        levelValue = chart.levelValue, levelDisplay = chart.level
                    ))
                }
            }
            appendCharts("standard", difficulties.standard)
            appendCharts("dx", difficulties.dx)
            appendCharts("utage", difficulties.utage)
        }
    }

    fun parseSongDataJson(jsonString: String): List<BatchImportChartItem> {
        return try {
            val root = JSONObject(jsonString)
            val list = mutableListOf<BatchImportChartItem>()
            val sortedKeys = root.keys().asSequence().toList().sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
            for (songKey in sortedKeys) {
                val songObj = root.optJSONObject(songKey) ?: continue
                val songId = songObj.optString("id", songKey)
                val title = songObj.optString("title", "")
                val artist = songObj.optString("artist", "")
                val diffsObj = songObj.optJSONObject("difficulties") ?: continue

                // standard
                val standardArr = diffsObj.optJSONArray("standard")
                if (standardArr != null) {
                    for (i in 0 until standardArr.length()) {
                        val d = standardArr.getJSONObject(i)
                        val levelIndex = d.optInt("level_index", i)
                        val levelValue = d.optDouble("level_value", 0.0)
                        val levelStr = d.optString("level", "")
                        val label = if (levelIndex in DIFF_LABELS.indices) DIFF_LABELS[levelIndex] else levelIndex.toString()
                        list.add(
                            BatchImportChartItem(
                                key = "${songId}_standard_$levelIndex",
                                songId = songId,
                                title = title,
                                artist = artist,
                                chartType = "standard",
                                diffIndex = levelIndex,
                                diffLabel = label,
                                levelValue = levelValue,
                                levelDisplay = levelStr
                            )
                        )
                    }
                }

                // dx
                val dxArr = diffsObj.optJSONArray("dx")
                if (dxArr != null) {
                    for (i in 0 until dxArr.length()) {
                        val d = dxArr.getJSONObject(i)
                        val levelIndex = d.optInt("level_index", i)
                        val levelValue = d.optDouble("level_value", 0.0)
                        val levelStr = d.optString("level", "")
                        val label = if (levelIndex in DIFF_LABELS.indices) DIFF_LABELS[levelIndex] else levelIndex.toString()
                        list.add(
                            BatchImportChartItem(
                                key = "${songId}_dx_$levelIndex",
                                songId = songId,
                                title = title,
                                artist = artist,
                                chartType = "dx",
                                diffIndex = levelIndex,
                                diffLabel = label,
                                levelValue = levelValue,
                                levelDisplay = levelStr
                            )
                        )
                    }
                }

                // utage
                val utageArr = diffsObj.optJSONArray("utage")
                if (utageArr != null) {
                    for (i in 0 until utageArr.length()) {
                        val d = utageArr.getJSONObject(i)
                        val levelIndex = d.optInt("level_index", -1)
                        val levelValue = d.optDouble("level_value", 0.0)
                        val levelStr = d.optString("level", "")
                        val diffId = d.optString("diff_id", songId)
                        list.add(
                            BatchImportChartItem(
                                key = "${diffId}_utage_$levelIndex",
                                songId = songId,
                                title = title,
                                artist = artist,
                                chartType = "utage",
                                diffIndex = -1,
                                diffLabel = "宴",
                                levelValue = levelValue,
                                levelDisplay = levelStr
                            )
                        )
                    }
                }
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun loadAllSongCharts(context: Context): List<BatchImportChartItem> {
        cachedCharts?.let { return it }
        return try {
            val jsonString = context.assets.open("data/song_data_default.json").bufferedReader().use { it.readText() }
            val parsed = parseSongDataJson(jsonString)
            if (parsed.isNotEmpty()) {
                cachedCharts = parsed
                parsed
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
