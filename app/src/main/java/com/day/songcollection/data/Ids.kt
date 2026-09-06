package com.day.songcollection.data

import com.day.songcollection.data.model.ScoreIdParts

fun toLxnsStyleId(id: Int): Int = if (id > 10000) id % 10000 else id

fun toFishStyleId(id: Int, type: String): Int = if (type == "dx") id + 10000 else id

fun coverAssetName(songId: String): String {
    var id = songId.toIntOrNull() ?: return "$songId.webp"
    if (id > 1000) id += 10000
    if (id > 100000) id -= 110000
    return "$id.webp"
}

fun scoreUniId(id: Int, type: String, levelIndex: Int): String = "${id}_${type}_${levelIndex}"

fun parseScoreId(scoreId: String): ScoreIdParts? {
    val parts = scoreId.split("_")
    if (parts.size < 3) return null
    val type = parts[parts.size - 2]
    if (type != "standard" && type != "dx" && type != "utage") return null
    val levelIndex = parts.last().toIntOrNull() ?: return null
    val id = parts.dropLast(2).joinToString("_").toIntOrNull() ?: return null
    return ScoreIdParts(id, type, levelIndex)
}

fun dxStars(dxScore: Int, maxDxScore: Int): Int {
    if (maxDxScore <= 0) return 0
    val ratio = dxScore.toDouble() / maxDxScore
    return when {
        ratio >= 0.97 -> 5
        ratio >= 0.95 -> 4
        ratio >= 0.93 -> 3
        ratio >= 0.90 -> 2
        ratio >= 0.85 -> 1
        else -> 0
    }
}
