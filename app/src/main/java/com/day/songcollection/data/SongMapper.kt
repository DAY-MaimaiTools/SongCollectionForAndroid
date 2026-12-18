package com.day.songcollection.data

import com.day.songcollection.data.model.Score
import com.day.songcollection.data.model.Song as CatalogSong
import com.day.songcollection.data.model.SongDifficulty
import com.day.songcollection.model.Chart
import com.day.songcollection.model.ChartType
import com.day.songcollection.model.ComboMedal
import com.day.songcollection.model.Difficulty
import com.day.songcollection.model.NoteDistribution
import com.day.songcollection.model.Rank
import com.day.songcollection.model.Song
import com.day.songcollection.model.SyncMedal
import com.day.songcollection.model.UserScore
import com.day.songcollection.model.chartTypeOf
import com.day.songcollection.model.difficultyOf
import com.day.songcollection.model.toScoreType

fun CatalogSong.toUiSong(
    score: Score? = null,
    scoreId: String? = null,
    fitOf: ((Int, Int) -> ChartStat?)? = null
): Song {
    val charts = ArrayList<Chart>(difficulties.standard.size + difficulties.dx.size + difficulties.utage.size)
    fun add(diff: SongDifficulty, type: ChartType) {
        val difficulty = if (type == ChartType.UTAGE) Difficulty.UTAGE else (difficultyOf(diff.levelIndex) ?: return)
        val lookupId = if (type == ChartType.UTAGE) diff.diffId ?: id else id
        val stat = fitOf?.invoke(toFishStyleId(lookupId, type.toScoreType()), diff.levelIndex)
        val fit = stat?.fitDiff
        charts.add(
            Chart(
                songId = id.toString(),
                difficulty = difficulty,
                chartType = type,
                level = diff.level,
                officialConstant = diff.levelValue,
                fitConstant = fit ?: diff.levelValue,
                fitDelta = if (fit != null) fit - diff.levelValue else 0.0,
                charter = diff.noteDesigner,
                avgAchievement = stat?.avg ?: 0.0,
                notes = NoteDistribution(
                    tap = diff.tapNum,
                    hold = diff.holdNum,
                    slide = diff.slideNum,
                    touch = diff.touchNum,
                    breakCount = diff.breakNum
                ),
                levelIndex = diff.levelIndex,
                diffId = diff.diffId
            )
        )
    }
    difficulties.standard.forEach { add(it, ChartType.STANDARD) }
    difficulties.dx.forEach { add(it, ChartType.DX) }
    difficulties.utage.forEach { add(it, ChartType.UTAGE) }
    val ui = Song(
        id = id.toString(),
        title = title,
        artist = artist,
        bpm = bpm,
        genre = genre,
        version = version,
        aliases = aliases,
        mapRegion = map.orEmpty(),
        charts = charts,
        scoreId = scoreId,
        disabled = disabled
    )
    if (score == null) return ui
    val chartType = chartTypeOf(score.type)
    val diff = if (chartType == ChartType.UTAGE) Difficulty.UTAGE else (difficultyOf(score.levelIndex) ?: Difficulty.MASTER)
    val chart = ui.chart(chartType, diff) ?: ui.charts.firstOrNull { it.chartType == chartType }
    return ui.copy(userScore = score.toUserScore(chart), scoreId = scoreId)
}

fun Score.toUserScore(chart: Chart?): UserScore {
    val maxDx = (chart?.notes?.totalNotes ?: 0) * 3
    val type = chartTypeOf(type)
    val diff = if (type == ChartType.UTAGE) Difficulty.UTAGE else (difficultyOf(levelIndex) ?: Difficulty.MASTER)
    return UserScore(
        songId = id.toString(),
        difficulty = diff,
        chartType = type,
        achievement = achievements,
        rating = dxRating,
        dxScore = dxScore,
        maxDxScore = if (maxDx > 0) maxDx else dxScore,
        dxStars = dxStars(dxScore, maxDx),
        playCount = playCount,
        comboMedal = comboOf(fc),
        syncMedal = syncOf(fs),
        rank = Rank.fromRateType(rateType) ?: if (isPlayed) Rank.fromAchievement(achievements) else Rank.D,
        isPlayed = isPlayed
    )
}

fun comboOf(fc: String?): ComboMedal = when (fc) {
    "app" -> ComboMedal.AP_PLUS
    "ap" -> ComboMedal.AP
    "fcp" -> ComboMedal.FC_PLUS
    "fc" -> ComboMedal.FC
    else -> ComboMedal.NONE
}

fun syncOf(fs: String?): SyncMedal = when (fs) {
    "fsdp" -> SyncMedal.FDX_PLUS
    "fsd" -> SyncMedal.FDX
    "fsp" -> SyncMedal.FS_PLUS
    "fs" -> SyncMedal.FS
    "sync" -> SyncMedal.SYNC
    else -> SyncMedal.NONE
}
