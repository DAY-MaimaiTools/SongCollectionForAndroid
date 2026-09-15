package com.day.songcollection.model

data class SearchTag(
    val label: String,
    val value: String,
    val alias: String? = null,
    val needDs: Boolean = false
)

data class TagScore(
    val levelIndex: Int,
    val achievement: Double
)

data class TagPresetGroup(
    val group: String,
    val tags: List<SearchTag>
)

private val LEVEL_MATCH =
    Regex("^[绿黄红紫白](?:(?:1[0-5]|[1-9])\\+|(?:1[0-5]|[1-9])(?:\\.\\d)?)$")
private val LEVEL_RANGE =
    Regex("^(?:15(?:\\.0)?|1[0-4](?:\\.\\d)?|[1-9](?:\\.\\d)?)-(?:15(?:\\.0)?|1[0-4](?:\\.\\d)?|[1-9](?:\\.\\d)?)$")
private val RANKING_PREFIX = Regex("^[绿黄红紫白]_")
private val NUMBER_RANGE = Regex("^(\\d+(?:\\.\\d{1,4})?)-(\\d+(?:\\.\\d{1,4})?)$")

private val RANKING_BASE = listOf(
    SearchTag("SSS+", "SSSp", "鸟加"),
    SearchTag("SSS", "SSS", "鸟"),
    SearchTag("SS+", "SSp", "99.5"),
    SearchTag("SS", "SS", "99"),
    SearchTag("S+", "Sp", "98"),
    SearchTag("S", "S", "97"),
    SearchTag("AAA", "AAA", "94"),
    SearchTag("AA", "AA", "90"),
    SearchTag("Clean", "clean", "80")
)

private val RANK_RANGES = mapOf(
    "SSSp" to (100.5 to Double.POSITIVE_INFINITY),
    "SSS" to (100.0 to 100.5),
    "SSp" to (99.5 to 100.0),
    "SS" to (99.0 to 99.5),
    "Sp" to (98.0 to 99.0),
    "S" to (97.0 to 98.0),
    "AAA" to (94.0 to 97.0),
    "AA" to (90.0 to 94.0),
    "A" to (80.0 to 90.0),
    "BBB" to (75.0 to 80.0),
    "BB" to (70.0 to 75.0),
    "B" to (60.0 to 70.0),
    "C" to (40.0 to 60.0),
    "D" to (0.0 to 40.0),
    "clean" to (80.0 to Double.POSITIVE_INFINITY)
)

val SEARCH_TAG_PRESETS = listOf(
    TagPresetGroup(
        "常用定数",
        listOf(
            SearchTag("紫14+", "紫14+", "紫14+"),
            SearchTag("紫14", "紫14", "紫14"),
            SearchTag("紫13+", "紫13+", "紫13+"),
            SearchTag("紫13", "紫13", "紫13")
        )
    ),
    TagPresetGroup(
        "达成率评级",
        listOf(
            SearchTag("紫谱SSS+", "紫_SSSp", "鸟加", needDs = true),
            SearchTag("紫谱SSS", "紫_SSS", "鸟", needDs = true),
            SearchTag("红谱SSS+", "红_SSSp", "鸟加", needDs = true),
            SearchTag("白谱SSS+", "白_SSSp", "鸟加", needDs = true)
        )
    )
)

fun prefixIndex(prefix: Char): Int? = when (prefix) {
    '绿' -> 0
    '黄' -> 1
    '红' -> 2
    '紫' -> 3
    '白' -> 4
    else -> null
}

fun isLevelTag(text: String): Boolean = LEVEL_MATCH.matches(text)

fun isLevelRangeTag(text: String): Boolean = LEVEL_RANGE.matches(text)

fun isAchievementRangeTag(text: String): Boolean {
    val matched = NUMBER_RANGE.matchEntire(text) ?: return false
    val start = matched.groupValues[1].toDouble()
    val end = matched.groupValues[2].toDouble()
    return start >= 80 && end >= 80 && start < end
}

fun canCommitRawTag(text: String): Boolean =
    isLevelTag(text) || isLevelRangeTag(text) || isAchievementRangeTag(text)

fun rawSearchTag(text: String): SearchTag = SearchTag(
    label = text,
    value = text,
    alias = text,
    needDs = isAchievementRangeTag(text)
)

fun suggestSearchTags(
    query: String,
    selected: List<SearchTag>,
    versions: List<VersionItem>
): List<SearchTag> {
    val text = query.trim()
    if (text.isEmpty()) return emptyList()
    val labels = selected.map { it.label }.toSet()

    if (isLevelTag(text)) {
        return if (text in labels) emptyList() else listOf(SearchTag(text, text, text))
    }
    if (isLevelRangeTag(text)) {
        val parts = text.split("-")
        if (parts[0].toDouble() < parts[1].toDouble() && text !in labels) {
            return listOf(SearchTag(text, text, text))
        }
    }

    val result = mutableListOf<SearchTag>()
    val prefix = text.first()
    if (prefix in "绿黄红紫白") {
        val sub = text.drop(1).trim().lowercase()
        for (r in RANKING_BASE) {
            val tag = SearchTag("$prefix${r.label}", "${prefix}_${r.value}", r.alias, needDs = true)
            if (tag.label in labels) continue
            if (sub.isEmpty() ||
                tag.label.contains(text, ignoreCase = true) ||
                tag.alias?.contains(sub, ignoreCase = true) == true
            ) {
                result.add(tag)
            }
        }
    }
    if (isAchievementRangeTag(text) && text !in labels) {
        result.add(SearchTag(text, text, text, needDs = true))
    }
    for (v in versions) {
        if (v.labelFull in labels) continue
        if (v.labelFull.contains(text, ignoreCase = true) || v.alias.contains(text, ignoreCase = true)) {
            result.add(SearchTag(v.labelFull, v.id, v.alias))
        }
    }
    return result
}

fun songMatchesSearchTags(
    song: Song,
    tags: List<SearchTag>,
    matchAll: Boolean,
    scores: List<TagScore>
): Boolean {
    if (tags.isEmpty()) return true
    return if (matchAll) tags.all { songMatchesTag(song, it, scores) }
    else tags.any { songMatchesTag(song, it, scores) }
}

fun songMatchesTag(song: Song, tag: SearchTag, scores: List<TagScore>): Boolean {
    val value = tag.value
    parseLevelTag(value)?.let { (index, level) ->
        return song.charts.any { it.difficulty != Difficulty.UTAGE && chartMatchesLevel(it, index, level) }
    }
    if (isLevelRangeTag(value)) {
        val parts = value.split("-")
        val start = parts[0].toDouble()
        val end = parts[1].toDouble()
        return song.charts.any {
            it.difficulty != Difficulty.UTAGE && it.officialConstant in start..end
        }
    }
    if (RANKING_PREFIX.containsMatchIn(value)) {
        val parts = value.split("_", limit = 2)
        if (parts.size != 2) return false
        val index = prefixIndex(parts[0].firstOrNull() ?: return false) ?: return false
        val range = RANK_RANGES[parts[1]] ?: return false
        return scores.any { it.levelIndex == index && inRank(it.achievement, range) }
    }
    if (isAchievementRangeTag(value)) {
        val matched = NUMBER_RANGE.matchEntire(value) ?: return false
        val start = matched.groupValues[1].toDouble()
        val end = matched.groupValues[2].toDouble()
        return scores.any { it.achievement in start..end }
    }
    if (value == "ALL FiNALE") return matchesSongVersion(song.version, "ALL FiNALE")
    return song.version == value
}

private fun parseLevelTag(tag: String): Pair<Int, Any>? {
    if (!LEVEL_MATCH.matches(tag)) return null
    val index = prefixIndex(tag[0]) ?: return null
    val level = tag.substring(1)
    val parsed: Any = when {
        "." !in level && "+" !in level -> level.toInt().toString()
        level.toDoubleOrNull() != null -> level.toDouble()
        else -> level
    }
    return index to parsed
}

private fun chartMatchesLevel(chart: Chart, index: Int, value: Any): Boolean {
    if (chart.levelIndex != index) return false
    return when (value) {
        is Double -> kotlin.math.abs(chart.officialConstant - value) < 0.05
        is String -> chart.level == value
        else -> false
    }
}

private fun inRank(achievement: Double, range: Pair<Double, Double>): Boolean {
    val (min, max) = range
    return achievement >= min && achievement < max
}
