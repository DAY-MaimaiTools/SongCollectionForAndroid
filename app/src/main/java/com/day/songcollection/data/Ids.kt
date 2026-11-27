package com.day.songcollection.data

import com.day.songcollection.data.model.ScoreIdParts

fun toLxnsStyleId(id: Int): Int = if (id > 10000) id % 10000 else id

fun toFishStyleId(id: Int, type: String): Int = if (type == "dx") id + 10000 else id

fun toLxnsType(rawType: String, levelLabel: String = ""): String {
    val type = if (levelLabel == "Utage") "UTAGE" else rawType
    return when (type) {
        "DX" -> "dx"
        "SD" -> "standard"
        "UTAGE" -> "utage"
        else -> type.ifEmpty { "dx" }
    }
}

fun coverAssetName(songId: String): String {
    var id = songId.toIntOrNull() ?: return "$songId.webp"
    if (id > 1000) id += 10000
    if (id > 100000) id -= 110000
    return "$id.webp"
}

internal fun songCoverAssetPaths(songId: String): List<String> =
    listOf("cover/${coverAssetName(songId)}", "cover/0.webp")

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

private val USAGI_UUID_IN_URL =
    Regex("""/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})/?$""")
private val USAGI_UUID_ANY =
    Regex("""[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}""")

fun extractUsagiUuid(raw: String): String? =
    USAGI_UUID_IN_URL.find(raw.trim())?.groupValues?.get(1) ?: USAGI_UUID_ANY.find(raw)?.value

fun dxScoreRadio(dxScore: Int, maxDxScore: Int): Double {
    val total = if (maxDxScore > 0) maxDxScore else 1
    val radio = dxScore.toDouble() / total
    return if (radio > 1.0) 0.0 else radio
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
