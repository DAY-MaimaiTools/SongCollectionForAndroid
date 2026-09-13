package com.day.songcollection.data

import com.day.songcollection.model.ChartType
import com.day.songcollection.model.ComboMedal
import com.day.songcollection.model.Difficulty
import com.day.songcollection.model.Rank
import com.day.songcollection.model.Song
import com.day.songcollection.model.SyncMedal
import com.day.songcollection.model.UserScore
import org.junit.Assert.assertEquals
import org.junit.Test

class CollectionStatsTest {
    private fun song(rank: Rank, combo: ComboMedal, sync: SyncMedal = SyncMedal.NONE, stars: Int = 0) = Song(
        id = "1",
        title = "t",
        artist = "a",
        bpm = 100,
        genre = "g",
        version = "v",
        userScore = UserScore(
            songId = "1",
            difficulty = Difficulty.MASTER,
            chartType = ChartType.DX,
            achievement = 100.0,
            rating = 0,
            dxScore = 0,
            maxDxScore = 0,
            dxStars = stars,
            playCount = 1,
            comboMedal = combo,
            syncMedal = sync,
            rank = rank
        )
    )

    @Test
    fun analyticsCountsLowerTiersAsOrBetter() {
        val songs = listOf(
            song(Rank.SSS_PLUS, ComboMedal.AP_PLUS, SyncMedal.FDX_PLUS, 5),
            song(Rank.SSS, ComboMedal.AP, SyncMedal.FDX, 4),
            song(Rank.SS, ComboMedal.FC, SyncMedal.FS, 2)
        )
        val a = analyticsOf("t", songs)
        assertEquals(1, a.rankDistribution.single { it.rank == "SSS+" }.count)
        assertEquals(2, a.rankDistribution.single { it.rank == "SSS" }.count)
        assertEquals(3, a.rankDistribution.single { it.rank == "SS" }.count)
        assertEquals(1, a.apFcStats.single { it.tag == "AP+" }.count)
        assertEquals(2, a.apFcStats.single { it.tag == "AP" }.count)
        assertEquals(3, a.apFcStats.single { it.tag == "FC" }.count)
        assertEquals(2, a.syncStats.single { it.tag == "FDX" }.count)
        assertEquals(3, a.dxStarStats.single { it.tag == "2★" }.count)
        val summary = summarizeCollection("t", "📑", songs)
        assertEquals(2, summary.sssCount)
        assertEquals(2, summary.apCount)
        assertEquals(3, summary.fcCount)
    }
}
