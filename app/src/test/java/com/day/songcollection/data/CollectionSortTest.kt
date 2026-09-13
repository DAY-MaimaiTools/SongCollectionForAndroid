package com.day.songcollection.data

import com.day.songcollection.model.Chart
import com.day.songcollection.model.ChartType
import com.day.songcollection.model.Difficulty
import com.day.songcollection.model.FilterState
import com.day.songcollection.model.NoteDistribution
import com.day.songcollection.model.Song
import com.day.songcollection.model.SortDirection
import com.day.songcollection.model.SortField
import com.day.songcollection.model.SortState
import com.day.songcollection.model.UserScore
import com.day.songcollection.viewmodel.filterCollection
import org.junit.Assert.assertEquals
import org.junit.Test

class CollectionSortTest {
    private fun song(
        id: String,
        official: Double,
        fit: Double,
        dxScore: Int,
        notes: Int
    ) = Song(
        id = id,
        title = id,
        artist = "a",
        bpm = 100,
        genre = "g",
        version = "v",
        charts = listOf(
            Chart(
                songId = id,
                difficulty = Difficulty.MASTER,
                chartType = ChartType.DX,
                level = official.toString(),
                officialConstant = official,
                fitConstant = fit,
                fitDelta = fit - official,
                notes = NoteDistribution(tap = notes)
            )
        ),
        userScore = UserScore(
            songId = id,
            difficulty = Difficulty.MASTER,
            chartType = ChartType.DX,
            achievement = 100.0,
            rating = 0,
            dxScore = dxScore,
            maxDxScore = notes * 3,
            dxStars = 0,
            playCount = 1
        )
    )

    private fun titles(field: SortField, vararg songs: Song) =
        filterCollection(songs.toList(), null, FilterState(), SortState(field, SortDirection.DESC), false)
            .map { it.title }

    @Test
    fun dxScoreRadioClampsOverOne() {
        assertEquals(0.5, dxScoreRadio(500, 1000), 0.0)
        assertEquals(0.0, dxScoreRadio(2000, 1000), 0.0)
        assertEquals(0.0, dxScoreRadio(0, 0), 0.0)
    }

    @Test
    fun sortsConstantFitAndDxRatioSeparately() {
        val lowOfficialHighFit = song("a", official = 12.0, fit = 14.0, dxScore = 900, notes = 1000 / 3)
        val highOfficialLowFit = song("b", official = 14.0, fit = 12.0, dxScore = 1500, notes = 2000 / 3)
        val midFitDelta = song("c", official = 13.0, fit = 13.2, dxScore = 1000, notes = 1000 / 3)
        val songs = arrayOf(lowOfficialHighFit, highOfficialLowFit, midFitDelta)

        assertEquals(listOf("b", "c", "a"), titles(SortField.CONSTANT, *songs))
        assertEquals(listOf("a", "c", "b"), titles(SortField.FIT_CONSTANT, *songs))
        assertEquals(listOf("a", "b", "c"), titles(SortField.FIT_DELTA, *songs))
        // a: 900/999 ≈ 0.90, b: 1500/1998 ≈ 0.75 → ratio desc is a then b, not raw 1500
        assertEquals("a", titles(SortField.DX_SCORE, *songs).first())
    }
}
