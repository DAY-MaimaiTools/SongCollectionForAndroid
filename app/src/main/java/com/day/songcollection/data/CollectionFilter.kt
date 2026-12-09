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
    return sortSongs(list, sort)
}

internal fun sortSongs(
    songs: List<Song>,
    sort: SortState,
    chartForSort: (Song) -> Chart? = ::chartOf,
    scoreForSort: (Song) -> UserScore? = Song::userScore
): List<Song> {
    val descending = sort.direction == SortDirection.DESC
    fun <T : Comparable<T>> ordered(sel: (Song) -> T) =
        if (descending) songs.sortedByDescending(sel) else songs.sortedBy(sel)
    return when (sort.field) {
        SortField.RECOMMENDED -> if (descending) songs else songs.reversed()
        SortField.ID -> ordered { it.id.toIntOrNull() ?: 0 }
        SortField.CONSTANT -> ordered { chartForSort(it)?.officialConstant ?: 0.0 }
        SortField.FIT_CONSTANT -> ordered { chartForSort(it)?.fitConstant ?: 0.0 }
        SortField.FIT_DELTA -> ordered { abs(chartForSort(it)?.fitDelta ?: 0.0) }
        SortField.ACHIEVEMENT -> ordered { scoreForSort(it)?.achievement ?: 0.0 }
        SortField.DX_SCORE -> ordered { song ->
            val score = scoreForSort(song)
            dxScoreRadio(score?.dxScore ?: 0, (chartForSort(song)?.notes?.totalNotes ?: 0) * 3)
        }
        SortField.PLAY_COUNT -> {
            val knownFirst = compareBy<Song> { scoreForSort(it)?.playCount == null }
            songs.sortedWith(
                if (descending) knownFirst.thenByDescending { scoreForSort(it)?.playCount }
                else knownFirst.thenBy { scoreForSort(it)?.playCount }
            )
        }
        SortField.TITLE -> ordered { it.title }
    }
}

private fun chartOf(song: Song): Chart? {
    val score = song.userScore
    return if (score != null) song.chart(score.chartType, score.difficulty) else song.charts.firstOrNull()
}
