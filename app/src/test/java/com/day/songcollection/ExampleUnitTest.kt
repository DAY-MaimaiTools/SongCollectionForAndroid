package com.day.songcollection

import com.day.songcollection.model.FilterState
import com.day.songcollection.model.Rank
import com.day.songcollection.model.Song
import com.day.songcollection.model.matchesSongVersion
import com.day.songcollection.viewmodel.MainTab
import com.day.songcollection.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testRankCalculation() {
        assertEquals(Rank.SSS_PLUS, Rank.fromAchievement(100.5204))
        assertEquals(Rank.SSS, Rank.fromAchievement(100.4150))
        assertEquals(Rank.SS_PLUS, Rank.fromAchievement(99.8200))
        assertEquals(Rank.S, Rank.fromAchievement(97.5500))
        assertEquals(Rank.SSS_PLUS, Rank.fromRateType("sssp"))
    }

    @Test
    fun testViewModelState() {
        val viewModel = MainViewModel()
        assertEquals(MainTab.SEARCH, viewModel.activeTab.value)

        viewModel.setTab(MainTab.COLLECTION)
        assertEquals(MainTab.COLLECTION, viewModel.activeTab.value)

        val song = Song(
            id = "8",
            title = "True Love Song",
            artist = "Kai",
            bpm = 150,
            genre = "maimai",
            version = "maimai",
            charts = listOf(
                com.day.songcollection.model.Chart("8", com.day.songcollection.model.Difficulty.BASIC, com.day.songcollection.model.ChartType.DX, "4", 4.0),
                com.day.songcollection.model.Chart("8", com.day.songcollection.model.Difficulty.MASTER, com.day.songcollection.model.ChartType.DX, "12", 12.4)
            )
        )
        viewModel.selectSong(song)
        assertEquals(song, viewModel.selectedSong.value)
        assertEquals(com.day.songcollection.model.Difficulty.MASTER, viewModel.detailSelectedDifficulty.value)
        assertEquals(com.day.songcollection.model.ChartType.DX, viewModel.detailSelectedChartType.value)

        viewModel.setDetailDifficulty(com.day.songcollection.model.Difficulty.REMASTER)
        assertEquals(com.day.songcollection.model.Difficulty.MASTER, viewModel.detailSelectedDifficulty.value)
        viewModel.setDetailDifficulty(com.day.songcollection.model.Difficulty.BASIC)
        assertEquals(com.day.songcollection.model.Difficulty.BASIC, viewModel.detailSelectedDifficulty.value)

        viewModel.clearSelectedSong()
        assertNull(viewModel.selectedSong.value)
    }

    @Test
    fun testMatchesSongVersion() {
        assertTrue(matchesSongVersion("maimai PLUS", "全部"))
        assertTrue(matchesSongVersion("maimai PLUS", null))
        assertTrue(matchesSongVersion("maimai PLUS", "maimai PLUS"))
        assertTrue(!matchesSongVersion("maimai GreeN PLUS", "maimai PLUS"))
        assertTrue(matchesSongVersion("maimai FiNALE", "ALL FiNALE"))
        assertTrue(!matchesSongVersion("maimai DX", "ALL FiNALE"))
        assertTrue(!matchesSongVersion("舞萌DX2021", "ALL FiNALE"))
        assertTrue(matchesSongVersion("maimai DX", "maimai DX"))
        assertTrue(matchesSongVersion("舞萌DX2021", "舞萌DX2021"))
        assertTrue(!matchesSongVersion("舞萌DX2021", "舞萌DX"))
    }

    @Test
    fun testFilterStateWithMapRegionAndDxScore() {
        val filter = FilterState(
            selectedMapRegions = setOf("CHUNITHM区域2"),
            selectedDxStars = setOf(5)
        )
        assertEquals(2, filter.activeCount)
    }

    @Test
    fun testParseSongDataDefault() {
        val candidates = listOf(
            java.io.File("src/main/asserts/data/song_data_default.json"),
            java.io.File("app/src/main/asserts/data/song_data_default.json")
        )
        val file = candidates.firstOrNull { it.exists() }
        assertNotNull(file)
        val json = file!!.readText()
        val charts = com.day.songcollection.data.AssetDataManager.parseSongDataJson(json)
        assertTrue(charts.isNotEmpty())
        assertEquals(4922, charts.size)

        val filtered = charts.filter { (it.diffIndex == 3 || it.diffIndex == 4) && it.levelValue in 12.0..15.0 }
        assertEquals(1254, filtered.size)
        assertEquals("True Love Song", filtered[0].title)
        assertEquals("MAS", filtered[0].diffLabel)
        assertEquals(12.4, filtered[0].levelValue, 0.01)
    }

    @Test
    fun testUsagiAuthDialogAndState() {
        val viewModel = MainViewModel()
        assertEquals(false, viewModel.showUsagiAuthDialog.value)

        viewModel.showUsagiAuth(true)
        assertEquals(true, viewModel.showUsagiAuthDialog.value)

        viewModel.showUsagiAuth(false)
        assertEquals(false, viewModel.showUsagiAuthDialog.value)

        // Triggering score provider sync for usagi should open dialog
        val usagiItem = com.day.songcollection.model.DataSourceItem(
            id = "usagi_card",
            icon = "🐰",
            name = "UsagiCard 兔卡查分器",
            status = com.day.songcollection.model.SourceStatus.SUPPORTED,
            description = "支持 PC",
            updateTime = "🕒 尚未同步",
            actionText = "绑定同步"
        )
        viewModel.syncScoreProvider(usagiItem)
        assertEquals(true, viewModel.showUsagiAuthDialog.value)
        assertEquals("usagi_card", viewModel.authDialogSource.value)

        val lxnsItem = usagiItem.copy(id = "lxns", name = "LXNS")
        viewModel.syncScoreProvider(lxnsItem)
        assertEquals("lxns", viewModel.authDialogSource.value)
    }
}
