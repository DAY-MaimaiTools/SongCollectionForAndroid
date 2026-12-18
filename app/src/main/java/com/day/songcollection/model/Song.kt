package com.day.songcollection.model

import androidx.compose.ui.graphics.Color
import com.day.songcollection.theme.*

enum class Difficulty(val shortName: String, val fullName: String, val color: Color) {
    BASIC("BS", "Basic", DiffBasic),
    ADVANCED("ADV", "Advanced", DiffAdvanced),
    EXPERT("EXP", "Expert", DiffExpert),
    MASTER("MAS", "Master", DiffMaster),
    REMASTER("Re:M", "Re:Master", DiffReMaster),
    UTAGE("宴", "Utage", DiffUtage)
}

enum class ChartType(val label: String) {
    DX("DX"),
    STANDARD("标准"),
    UTAGE("宴会场")
}

enum class ComboMedal(val label: String, val color: Color) {
    NONE("", Color.Transparent),
    FC("FC", MedalFc),
    FC_PLUS("FC+", MedalFcPlus),
    AP("AP", MedalAp),
    AP_PLUS("AP+", MedalApPlus)
}

enum class SyncMedal(val label: String, val color: Color) {
    NONE("", Color.Transparent),
    SYNC("SYNC", MedalSync),
    FS("FS", MedalSync),
    FS_PLUS("FS+", MedalSync),
    FDX("FDX", MedalFdx),
    FDX_PLUS("FDX+", MedalFdx)
}

enum class Rank(val label: String, val color: Color) {
    SSS_PLUS("SSS+", RankSssPlus),
    SSS("SSS", RankSss),
    SS_PLUS("SS+", RankSsPlus),
    SS("SS", RankSs),
    S_PLUS("S+", RankS),
    S("S", RankS),
    A("A", RankBelowS),
    B("B", RankBelowS),
    C("C", RankBelowS),
    D("D", RankBelowS);

    companion object {
        fun fromAchievement(achievement: Double): Rank {
            return when {
                achievement >= 100.5 -> SSS_PLUS
                achievement >= 100.0 -> SSS
                achievement >= 99.5 -> SS_PLUS
                achievement >= 99.0 -> SS
                achievement >= 98.0 -> S_PLUS
                achievement >= 97.0 -> S
                achievement >= 94.0 -> A
                achievement >= 90.0 -> B
                achievement >= 80.0 -> C
                else -> D
            }
        }

        fun fromRateType(rate: String): Rank? = when (rate) {
            "sssp" -> SSS_PLUS
            "sss" -> SSS
            "ssp" -> SS_PLUS
            "ss" -> SS
            "sp" -> S_PLUS
            "s" -> S
            "aaa", "aa", "a" -> A
            "bbb", "bb", "b" -> B
            "c" -> C
            "d" -> D
            else -> null
        }
    }
}

data class NoteDistribution(
    val tap: Int = 0,
    val hold: Int = 0,
    val slide: Int = 0,
    val touch: Int = 0,
    val breakCount: Int = 0
) {
    val totalNotes: Int
        get() = tap + hold + slide + touch + breakCount
}

data class Chart(
    val songId: String,
    val difficulty: Difficulty,
    val chartType: ChartType,
    val level: String,
    val officialConstant: Double,
    val fitConstant: Double = officialConstant,
    val fitDelta: Double = 0.0,
    val charter: String = "",
    val avgAchievement: Double = 0.0,
    val notes: NoteDistribution = NoteDistribution(),
    val toleranceLossText: String = "",
    val levelIndex: Int = difficulty.levelIndex,
    val diffId: Int? = null
)

data class UserScore(
    val songId: String,
    val difficulty: Difficulty,
    val chartType: ChartType,
    val achievement: Double,
    val rating: Int,
    val dxScore: Int,
    val maxDxScore: Int,
    val dxStars: Int,
    val playCount: Int?,
    val comboMedal: ComboMedal = ComboMedal.NONE,
    val syncMedal: SyncMedal = SyncMedal.NONE,
    val rank: Rank = Rank.fromAchievement(achievement),
    val lastPlayedTime: String = "",
    val isPlayed: Boolean = true
)

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val bpm: Int,
    val genre: String,
    val version: String,
    val jacketBgColor: Color = DiffMaster,
    val aliases: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val mapRegion: String = "",
    val charts: List<Chart> = emptyList(),
    val userScore: UserScore? = null,
    val scoreId: String? = null,
    val disabled: Boolean = false
) {
    fun chart(type: ChartType, diff: Difficulty): Chart? =
        charts.firstOrNull { it.chartType == type && it.difficulty == diff }

    fun chart(diff: Difficulty): Chart? = charts.firstOrNull { it.difficulty == diff }

    fun hasChartType(type: ChartType): Boolean = charts.any { it.chartType == type }
}

val Difficulty.levelIndex: Int
    get() = when (this) {
        Difficulty.BASIC -> 0
        Difficulty.ADVANCED -> 1
        Difficulty.EXPERT -> 2
        Difficulty.MASTER -> 3
        Difficulty.REMASTER -> 4
        Difficulty.UTAGE -> 0
    }

fun ChartType.toScoreType(): String = when (this) {
    ChartType.DX -> "dx"
    ChartType.STANDARD -> "standard"
    ChartType.UTAGE -> "utage"
}

fun chartTypeOf(type: String): ChartType = when (type) {
    "dx" -> ChartType.DX
    "standard" -> ChartType.STANDARD
    "utage" -> ChartType.UTAGE
    else -> ChartType.DX
}

fun difficultyOf(index: Int): Difficulty? = when (index) {
    0 -> Difficulty.BASIC
    1 -> Difficulty.ADVANCED
    2 -> Difficulty.EXPERT
    3 -> Difficulty.MASTER
    4 -> Difficulty.REMASTER
    -1 -> Difficulty.UTAGE
    else -> null
}
