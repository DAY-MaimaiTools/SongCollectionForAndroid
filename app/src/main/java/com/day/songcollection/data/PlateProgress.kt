package com.day.songcollection.data

import com.day.songcollection.data.model.Score
import com.day.songcollection.data.model.Song
import com.day.songcollection.data.model.SongDifficulty
import com.day.songcollection.model.ChartType
import com.day.songcollection.model.ComboMedal
import com.day.songcollection.model.Difficulty
import com.day.songcollection.model.Rank
import com.day.songcollection.model.SyncMedal
import com.day.songcollection.model.VersionItem
import kotlin.math.floor

enum class PlateKind(val label: String, val hint: String) {
    JI("极", "FC"),
    JIANG("将", "SSS"),
    SHEN("神", "AP"),
    WUWU("舞舞", "FDX");

    companion object {
        fun availableFor(versionKey: String): List<PlateKind> =
            if (versionKey == "真") listOf(JI, SHEN, WUWU) else entries
    }
}

enum class PlateGroupMode(val label: String) {
    LEVEL("按 Level"),
    CONSTANT("按定数")
}

data class PlateVersionOption(
    val key: String,
    val label: String,
    val subtitle: String,
    val startVersion: Int,
    val endVersion: Int,
    val isDx: Boolean,
    val withReMaster: Boolean
) {
    val displayTitle: String
        get() = if (subtitle.isNotBlank()) "$key · $subtitle" else key
}

data class PlateChartEntry(
    val song: Song,
    val diff: SongDifficulty,
    val chartType: ChartType,
    val difficulty: Difficulty,
    val score: Score?,
    val qualified: Boolean
)

data class PlateSongEntry(
    val song: Song,
    val charts: List<PlateChartEntry>,
    val topChart: PlateChartEntry,
    val allQualified: Boolean
)

data class PlateLevelStat(
    val difficulty: Difficulty,
    val done: Int,
    val total: Int
) {
    val percent: Float get() = if (total > 0) done.toFloat() / total else 0f
}

data class PlateTableItem(
    val songEntry: PlateSongEntry,
    val chart: PlateChartEntry,
    val done: Boolean
)

data class PlateTableGroup(
    val label: String,
    val sortKey: Double,
    val items: List<PlateTableItem>,
    val doneCount: Int,
    val totalCount: Int
)

data class PlateProgressResult(
    val version: PlateVersionOption,
    val kind: PlateKind,
    val songs: List<PlateSongEntry>,
    val levels: List<PlateLevelStat>,
    val allDoneCount: Int,
    val totalSongCount: Int
)

object PlateProgressCalculator {

    private val levelOrder = listOf(
        Difficulty.REMASTER,
        Difficulty.MASTER,
        Difficulty.EXPERT,
        Difficulty.ADVANCED,
        Difficulty.BASIC
    )

    fun buildVersionOptions(versions: List<VersionItem>): List<PlateVersionOption> {
        if (versions.isEmpty()) return defaultVersionOptions()

        val sorted = versions.sortedBy { it.versionId }
        val options = mutableListOf<PlateVersionOption>()
        var i = 0
        while (i < sorted.size) {
            val item = sorted[i]
            when {
                item.id == "ALL FiNALE" || item.versionId == 0 -> {
                    options += PlateVersionOption(
                        key = "舞",
                        label = "舞代",
                        subtitle = "maimai ~ FiNALE",
                        startVersion = 10000,
                        endVersion = 20000,
                        isDx = false,
                        withReMaster = true
                    )
                    i++
                }
                item.versionId == 10000 -> {
                    // maimai + maimai PLUS 合并为「真」（初代无将牌）
                    val hasPlus = sorted.getOrNull(i + 1)?.versionId == 11000
                    options += PlateVersionOption(
                        key = "真",
                        label = "真",
                        subtitle = if (hasPlus) "maimai / PLUS" else item.labelFull,
                        startVersion = 10000,
                        endVersion = 12000,
                        isDx = false,
                        withReMaster = false
                    )
                    i += if (hasPlus) 2 else 1
                }
                item.versionId == 11000 -> {
                    options += PlateVersionOption(
                        key = "真",
                        label = "真",
                        subtitle = item.labelFull,
                        startVersion = 10000,
                        endVersion = 12000,
                        isDx = false,
                        withReMaster = false
                    )
                    i++
                }
                else -> {
                    val key = extractVersionKey(item)
                    val endVersion = nextVersionBoundary(sorted, i, item.versionId)
                    options += PlateVersionOption(
                        key = key,
                        label = item.labelFull.ifBlank { item.id },
                        subtitle = item.labelFull.ifBlank { item.id },
                        startVersion = item.versionId,
                        endVersion = endVersion,
                        isDx = item.versionId >= 20000,
                        withReMaster = false
                    )
                    i++
                }
            }
        }
        return options.sortedWith(compareBy({ if (it.key == "舞") 1 else 0 }, { it.startVersion }))
    }

    private fun nextVersionBoundary(sorted: List<VersionItem>, index: Int, currentId: Int): Int {
        for (j in index + 1 until sorted.size) {
            val nextId = sorted[j].versionId
            if (nextId > currentId) return nextId
        }
        return when {
            currentId < 20000 -> 20000
            else -> currentId + 500
        }
    }

    private fun extractVersionKey(item: VersionItem): String {
        val tokens = item.alias.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val first = tokens.firstOrNull()?.take(1)
        val normalized = when (first) {
            "激" -> "檄"
            "櫻" -> "樱"
            "菫" -> "堇"
            "華" -> "华"
            else -> first
        }
        if (!normalized.isNullOrBlank()) return normalized
        return item.id.take(2)
    }

    private fun defaultVersionOptions(): List<PlateVersionOption> = listOf(
        PlateVersionOption("真", "真", "maimai / PLUS", 10000, 12000, isDx = false, withReMaster = false),
        PlateVersionOption("超", "超", "maimai GreeN", 12000, 13000, isDx = false, withReMaster = false),
        PlateVersionOption("檄", "檄", "maimai GreeN PLUS", 13000, 14000, isDx = false, withReMaster = false),
        PlateVersionOption("橙", "橙", "maimai ORANGE", 14000, 15000, isDx = false, withReMaster = false),
        PlateVersionOption("晓", "晓", "maimai ORANGE PLUS", 15000, 16000, isDx = false, withReMaster = false),
        PlateVersionOption("桃", "桃", "maimai PiNK", 16000, 17000, isDx = false, withReMaster = false),
        PlateVersionOption("樱", "樱", "maimai PiNK PLUS", 17000, 18000, isDx = false, withReMaster = false),
        PlateVersionOption("紫", "紫", "maimai MURASAKi", 18000, 18500, isDx = false, withReMaster = false),
        PlateVersionOption("堇", "堇", "maimai MURASAKi PLUS", 18500, 19000, isDx = false, withReMaster = false),
        PlateVersionOption("白", "白", "maimai MiLK", 19000, 19500, isDx = false, withReMaster = false),
        PlateVersionOption("雪", "雪", "maimai MiLK PLUS", 19500, 19900, isDx = false, withReMaster = false),
        PlateVersionOption("辉", "辉", "maimai FiNALE", 19900, 20000, isDx = false, withReMaster = false),
        PlateVersionOption("熊", "熊/华", "舞萌DX", 20000, 21000, isDx = true, withReMaster = false),
        PlateVersionOption("爽", "爽/煌", "舞萌DX2021", 21000, 22000, isDx = true, withReMaster = false),
        PlateVersionOption("宙", "宙/星", "舞萌DX2022", 22000, 23000, isDx = true, withReMaster = false),
        PlateVersionOption("祭", "祭/祝", "舞萌DX2023", 23000, 24000, isDx = true, withReMaster = false),
        PlateVersionOption("双", "双/宴", "舞萌DX2024", 24000, 25000, isDx = true, withReMaster = false),
        PlateVersionOption("镜", "镜", "舞萌DX2025", 25000, 25500, isDx = true, withReMaster = false),
        PlateVersionOption("彩", "彩", "舞萌DX2026", 25500, 26000, isDx = true, withReMaster = false),
        PlateVersionOption("圆", "圆/丸", "舞萌DX2027", 26000, 26500, isDx = true, withReMaster = false),
        PlateVersionOption("舞", "舞代", "maimai ~ FiNALE", 10000, 20000, isDx = false, withReMaster = true)
    )

    fun isQualified(kind: PlateKind, score: Score?): Boolean {
        if (score == null || !score.isPlayed) return false
        return when (kind) {
            PlateKind.JIANG -> score.achievements >= 100.0 ||
                Rank.fromRateType(score.rateType)?.let { it == Rank.SSS || it == Rank.SSS_PLUS } == true
            PlateKind.JI -> comboOf(score.fc) != ComboMedal.NONE
            PlateKind.SHEN -> {
                val medal = comboOf(score.fc)
                medal == ComboMedal.AP || medal == ComboMedal.AP_PLUS
            }
            PlateKind.WUWU -> {
                val medal = syncOf(score.fs)
                medal == SyncMedal.FDX || medal == SyncMedal.FDX_PLUS
            }
        }
    }

    fun isChartInPlate(version: PlateVersionOption, song: Song, diff: SongDifficulty, chartType: ChartType): Boolean {
        if (song.disabled || diff.levelIndex < 0) return false
        if (chartType == ChartType.UTAGE) return false
        if (version.isDx && chartType != ChartType.DX) return false
        if (!version.isDx && chartType != ChartType.STANDARD) return false
        if (diff.levelIndex == 4 && !version.withReMaster) return false
        return diff.version in version.startVersion until version.endVersion
    }

    fun compute(
        songs: List<Song>,
        scoreLookup: (songId: Int, chartType: ChartType, levelIndex: Int) -> Score?,
        version: PlateVersionOption,
        kind: PlateKind
    ): PlateProgressResult {
        val effectiveKind = if (kind in PlateKind.availableFor(version.key)) kind else PlateKind.JI

        val songEntries = mutableListOf<PlateSongEntry>()
        val levelDone = mutableMapOf<Difficulty, Int>()
        val levelTotal = mutableMapOf<Difficulty, Int>()

        val targetChartType = if (version.isDx) ChartType.DX else ChartType.STANDARD
        val scoreType = if (version.isDx) "dx" else "standard"

        for (song in songs) {
            if (song.disabled) continue
            val rawDiffs = if (version.isDx) song.difficulties.dx else song.difficulties.standard
            val matched = rawDiffs.mapNotNull { diff ->
                if (!isChartInPlate(version, song, diff, targetChartType)) return@mapNotNull null
                val difficulty = com.day.songcollection.model.difficultyOf(diff.levelIndex) ?: return@mapNotNull null
                val score = scoreLookup(song.id, targetChartType, diff.levelIndex)
                val qualified = isQualified(effectiveKind, score)
                PlateChartEntry(
                    song = song,
                    diff = diff,
                    chartType = targetChartType,
                    difficulty = difficulty,
                    score = score,
                    qualified = qualified
                )
            }.sortedBy { it.diff.levelIndex }

            if (matched.isEmpty()) continue

            for (chart in matched) {
                levelTotal[chart.difficulty] = (levelTotal[chart.difficulty] ?: 0) + 1
                if (chart.qualified) {
                    levelDone[chart.difficulty] = (levelDone[chart.difficulty] ?: 0) + 1
                }
            }

            songEntries += PlateSongEntry(
                song = song,
                charts = matched,
                topChart = matched.last(),
                allQualified = matched.all { it.qualified }
            )
        }

        val levels = levelOrder.mapNotNull { diff ->
            val total = levelTotal[diff] ?: 0
            if (total == 0) null else PlateLevelStat(diff, levelDone[diff] ?: 0, total)
        }

        return PlateProgressResult(
            version = version,
            kind = effectiveKind,
            songs = songEntries,
            levels = levels,
            allDoneCount = songEntries.count { it.allQualified },
            totalSongCount = songEntries.size
        )
    }

    fun groupTable(
        progress: PlateProgressResult,
        selectedDifficulty: Difficulty?,
        groupMode: PlateGroupMode,
        hideCompleted: Boolean
    ): List<PlateTableGroup> {
        data class MutableGroup(
            val label: String,
            val sortKey: Double,
            val items: MutableList<PlateTableItem> = mutableListOf(),
            var doneCount: Int = 0,
            var totalCount: Int = 0
        )

        val groups = linkedMapOf<String, MutableGroup>()

        for (songEntry in progress.songs) {
            val chart = if (selectedDifficulty == null) {
                songEntry.topChart
            } else {
                songEntry.charts.firstOrNull { it.difficulty == selectedDifficulty } ?: continue
            }

            val done = if (selectedDifficulty == null) songEntry.allQualified else chart.qualified
            val (label, sortKey) = when (groupMode) {
                PlateGroupMode.LEVEL -> {
                    val lvl = chart.diff.level.ifBlank { formatLevelFromConstant(chart.diff.levelValue) }
                    "Lv.$lvl" to levelLabelValue(lvl)
                }
                PlateGroupMode.CONSTANT -> {
                    val c = chart.diff.levelValue
                    String.format(java.util.Locale.US, "%.1f", c) to c
                }
            }

            val group = groups.getOrPut(label) { MutableGroup(label, sortKey) }
            group.totalCount++
            if (done) group.doneCount++
            if (!(hideCompleted && done)) {
                group.items += PlateTableItem(songEntry, chart, done)
            }
        }

        return groups.values
            .filter { it.items.isNotEmpty() }
            .sortedByDescending { it.sortKey }
            .map { group ->
                val sortedItems = group.items.sortedWith(
                    compareByDescending<PlateTableItem> { it.chart.diff.levelValue }
                        .thenBy { it.songEntry.song.id }
                )
                PlateTableGroup(
                    label = group.label,
                    sortKey = group.sortKey,
                    items = sortedItems,
                    doneCount = group.doneCount,
                    totalCount = group.totalCount
                )
            }
    }

    fun levelLabelValue(label: String): Double {
        val match = Regex("""^(\d+)(\+)?""").find(label.trim()) ?: return -1.0
        val base = match.groupValues[1].toDoubleOrNull() ?: return -1.0
        return if (match.groupValues[2].isNotEmpty()) base + 0.5 else base
    }

    private fun formatLevelFromConstant(constant: Double): String {
        val base = floor(constant).toInt()
        val decimal = constant - base
        return if (base >= 7 && decimal >= 0.6) "${base}+" else base.toString()
    }
}
