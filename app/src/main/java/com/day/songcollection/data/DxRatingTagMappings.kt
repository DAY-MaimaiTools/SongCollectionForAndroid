package com.day.songcollection.data

import com.day.songcollection.model.TagChartKey
import org.json.JSONArray
import org.json.JSONObject

internal data class DxRatingTagMappings(
    val tags: Map<TagChartKey, List<Int>>,
    val utageKeys: Map<Int, TagChartKey>,
    val history: Map<TagChartKey, Map<String, Double>>
) {
    companion object {
        private data class Sheet(val songId: String, val internalId: Int?)

        fun from(songs: JSONArray, tagSongs: JSONArray): DxRatingTagMappings {
            val sheets = mutableMapOf<String, MutableList<Sheet>>()
            val sheetsByInternalId = mutableMapOf<Int, MutableSet<String>>()
            val historyCandidates = mutableMapOf<TagChartKey, MutableMap<String, Map<String, Double>>>()
            songs.objects().forEach { song ->
                val songId = song.getString("id")
                song.getJSONArray("sheets").objects().forEach { sheet ->
                    val sheetId = sheet.getString("id")
                    val internalId = sheet.optString("internalId").toIntOrNull()
                    sheets.getOrPut(sheetId) { mutableListOf() }.add(Sheet(songId, internalId))
                    if (internalId != null) {
                        sheetsByInternalId.getOrPut(internalId) { mutableSetOf() }.add(sheetId)
                        val type = sheet.optString("type")
                        val difficulty = sheet.optString("difficulty")
                        if (type.isNotBlank() && difficulty.isNotBlank()) {
                            val key = TagChartKey(internalId, type, difficulty)
                            val values = sheet.optJSONObject("multiverInternalLevelValue")
                            val history = values?.keys()?.asSequence()?.mapNotNull { version ->
                                val value = values.opt(version) as? Number ?: return@mapNotNull null
                                value.toDouble().takeIf { it.isFinite() }?.let { version to it }
                            }?.toMap().orEmpty()
                            historyCandidates.getOrPut(key) { mutableMapOf() }[sheetId] = history
                        }
                    }
                }
            }
            val associations = mutableMapOf<TagChartKey, MutableMap<String, MutableSet<Int>>>()
            var skipped = 0
            tagSongs.objects().forEach { row ->
                val sheetId = row.getString("sheet_id")
                val sheet = sheets[sheetId]?.singleOrNull()
                val internalId = sheet?.internalId
                if (internalId == null || sheet.songId != row.getString("song_id")) {
                    skipped++
                    return@forEach
                }
                val key = TagChartKey(internalId, row.getString("sheet_type"), row.getString("sheet_difficulty"))
                associations.getOrPut(key) { mutableMapOf() }
                    .getOrPut(sheetId) { mutableSetOf() }.add(row.getInt("tag_id"))
            }
            val tags = associations.mapNotNull { (key, candidates) ->
                val ids = candidates.values.singleOrNull() ?: return@mapNotNull null
                key to ids.toList()
            }.toMap()
            // The local chart supplies only diffId. Resolve it to one original DXRating key.
            val history = historyCandidates.mapNotNull { (key, candidates) ->
                val (sheetId, values) = candidates.entries.singleOrNull() ?: return@mapNotNull null
                if (sheets[sheetId]?.size != 1 || values.isEmpty()) return@mapNotNull null
                key to values
            }.toMap()
            val utageKeys = (tags.keys + historyCandidates.keys).filter {
                (it.type == "utage" || it.type == "utage2p") && sheetsByInternalId[it.internalId]?.size == 1
            }.groupBy { it.internalId }.mapNotNull { (id, keys) ->
                keys.singleOrNull()?.let { id to it }
            }.toMap()
            if (skipped > 0 || associations.size != tags.size) {
                android.util.Log.d(
                    "DxRatingTags",
                    "Skipped $skipped unresolved associations and ${associations.size - tags.size} ambiguous keys"
                )
            }
            return DxRatingTagMappings(tags, utageKeys, history)
        }
    }
}

internal fun JSONArray.objects(): Sequence<JSONObject> = sequence {
    for (i in 0 until length()) yield(getJSONObject(i))
}
