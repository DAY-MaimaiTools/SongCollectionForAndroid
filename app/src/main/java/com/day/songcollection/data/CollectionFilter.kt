package com.day.songcollection.data

import com.day.songcollection.model.*
import kotlin.math.abs

fun filterCollection(
    songs: List<Song>,
    luceneIds: Set<Int>?,
    filter: FilterState,
    sort: SortState,
    fitConstant: Boolean
): List<Song> {
    var list = songs
    if (luceneIds != null) {
        list = list.filter { it.id.toIntOrNull() in luceneIds }
    }
    if (!filter.includeUnplayed) {
        list = list.filter { it.userScore?.isPlayed == true }
    }
    if (filter.selectedDifficulty != null) {
        list = list.filter { it.userScore?.difficulty == filter.selectedDifficulty }
    }
    if (filter.selectedGenre != null && filter.selectedGenre != "全部") {
        list = list.filter { it.genre.contains(filter.selectedGenre, ignoreCase = true) }
    }
    list = list.filter { matchesSongVersion(it.version, filter.selectedVersion) }
    if (filter.selectedMapRegions.isNotEmpty()) {
        list = list.filter { song ->
            filter.selectedMapRegions.any { region -> song.mapRegion.contains(region, ignoreCase = true) }
        }
    }
    if (filter.selectedDxStars.isNotEmpty()) {
        list = list.filter { song ->
            val stars = song.userScore?.dxStars ?: 0
            filter.selectedDxStars.contains(stars)
        }
    }
    if (filter.selectedComboMedals.isNotEmpty()) {
        list = list.filter { song ->
            val medal = song.userScore?.comboMedal ?: ComboMedal.NONE
            filter.selectedComboMedals.contains(medal)
        }
    }
    if (filter.selectedSyncMedals.isNotEmpty()) {
        list = list.filter { song ->
            val medal = song.userScore?.syncMedal ?: SyncMedal.NONE
            filter.selectedSyncMedals.contains(medal)
        }
    }
    if (filter.selectedChartTypes.isNotEmpty()) {
        list = list.filter { song ->
            val type = song.userScore?.chartType ?: ChartType.DX
            filter.selectedChartTypes.contains(type)
        }
    }
    list = list.filter { song ->
        val chart = chartOf(song)
        val constant = if (fitConstant) (chart?.fitConstant ?: 0.0) else (chart?.officialConstant ?: 0.0)
        constant in filter.minConstant.toDouble()..filter.maxConstant.toDouble()
    }
    fun <T : Comparable<T>> ordered(sel: (Song) -> T) =
        if (sort.direction == SortDirection.DESC) list.sortedByDescending(sel) else list.sortedBy(sel)
    return when (sort.field) {
        SortField.CONSTANT -> ordered { chartOf(it)?.officialConstant ?: 0.0 }
        SortField.FIT_CONSTANT -> ordered { chartOf(it)?.fitConstant ?: 0.0 }
        SortField.FIT_DELTA -> ordered { abs(chartOf(it)?.fitDelta ?: 0.0) }
        SortField.ACHIEVEMENT -> ordered { it.userScore?.achievement ?: 0.0 }
        SortField.DX_SCORE -> ordered { dxScoreRadioOf(it) }
        SortField.PLAY_COUNT -> {
            val knownFirst = compareBy<Song> { it.userScore?.playCount == null }
            list.sortedWith(
                if (sort.direction == SortDirection.DESC) knownFirst.thenByDescending { it.userScore?.playCount }
                else knownFirst.thenBy { it.userScore?.playCount }
            )
        }
        SortField.TITLE -> ordered { it.title }
    }
}

private fun chartOf(song: Song): Chart? {
    val score = song.userScore
    return if (score != null) song.chart(score.chartType, score.difficulty) else song.charts.firstOrNull()
}

private fun dxScoreRadioOf(song: Song): Double {
    val score = song.userScore ?: return 0.0
    return dxScoreRadio(score.dxScore, (chartOf(song)?.notes?.totalNotes ?: 0) * 3)
}
