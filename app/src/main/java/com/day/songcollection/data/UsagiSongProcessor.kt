package com.day.songcollection.data

import org.json.JSONArray
import org.json.JSONObject

/** Local equivalent of ProcessSongData in song-collections-api/src/utils.ts. */
object UsagiSongProcessor {
    private val versions = listOf(
        10000 to "maimai",
        11000 to "maimai PLUS",
        12000 to "maimai GreeN",
        13000 to "maimai GreeN PLUS",
        14000 to "maimai ORANGE",
        15000 to "maimai ORANGE PLUS",
        16000 to "maimai PiNK",
        17000 to "maimai PiNK PLUS",
        18000 to "maimai MURASAKi",
        18500 to "maimai MURASAKi PLUS",
        19000 to "maimai MiLK",
        19500 to "maimai MiLK PLUS",
        19900 to "maimai FiNALE",
        20000 to "舞萌DX",
        21000 to "舞萌DX2021",
        22000 to "舞萌DX2022",
        23000 to "舞萌DX2023",
        24000 to "舞萌DX2024",
        25000 to "舞萌DX2025",
        25500 to "舞萌DX2026",
        26000 to "舞萌DX2027"
    )

    fun versionName(version: Int): String? = versions.lastOrNull { it.first <= version }?.second

    fun process(songs: JSONArray): JSONObject {
        val result = JSONObject()
        for (index in 0 until songs.length()) {
            val song = songs.getJSONObject(index)
            val id = song.getInt("id")
            val processed = JSONObject(song.toString())
            processed.put("version", versionName(song.getInt("version")))
            val difficulties = song.getJSONObject("difficulties")
            for (levelIndex in 0..4) {
                val levels = JSONArray()
                for (type in listOf("standard", "dx")) {
                    val charts = difficulties.optJSONArray(type) ?: continue
                    // Match level_index rather than array position, including sparse Re:MASTER charts.
                    for (chartIndex in 0 until charts.length()) {
                        val chart = charts.getJSONObject(chartIndex)
                        if (chart.getInt("level_index") == levelIndex) {
                            levels.put(chart.get("level_value"))
                            levels.put(chart.get("level"))
                            break
                        }
                    }
                }
                processed.put("level_$levelIndex", levels)
            }
            for (type in listOf("standard", "dx", "utage")) {
                val charts = difficulties.optJSONArray(type) ?: continue
                for (chartIndex in 0 until charts.length()) {
                    val chart = charts.getJSONObject(chartIndex)
                    val chartType = chart.optString("type", type)
                    val chartId = if (chartType == "utage") chart.getInt("diff_id") else id
                    processed.put("${chartId}_${chartType}_${chart.getInt("level_index")}", chart)
                }
            }
            result.put(id.toString(), processed)
        }
        return result
    }
}
