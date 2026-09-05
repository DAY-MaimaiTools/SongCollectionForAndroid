package com.day.songcollection

import com.day.songcollection.data.MockDataProvider
import com.day.songcollection.model.Difficulty
import com.day.songcollection.model.Rank
import com.day.songcollection.viewmodel.MainTab
import com.day.songcollection.viewmodel.MainViewModel
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testRankCalculation() {
        assertEquals(Rank.SSS_PLUS, Rank.fromAchievement(100.5204))
        assertEquals(Rank.SSS, Rank.fromAchievement(100.4150))
        assertEquals(Rank.SS_PLUS, Rank.fromAchievement(99.8200))
        assertEquals(Rank.S, Rank.fromAchievement(97.5500))
    }

    @Test
    fun testMockDataIntegrity() {
        val songs = MockDataProvider.songList
        assertTrue(songs.isNotEmpty())

        val galatea = songs.firstOrNull { it.id == "1046" }
        assertNotNull(galatea)
        assertEquals("ガラテアの螺旋", galatea?.title)
        assertEquals(14.8, galatea?.charts?.get(Difficulty.MASTER)?.officialConstant)
        assertEquals(14.82, galatea?.charts?.get(Difficulty.MASTER)?.fitConstant)

        val collections = MockDataProvider.collections
        assertTrue(collections.isNotEmpty())
        assertEquals("14+ 推分单", collections.first().name)
    }

    @Test
    fun testViewModelState() {
        val viewModel = MainViewModel()
        assertEquals(MainTab.COLLECTION, viewModel.activeTab.value)

        viewModel.setTab(MainTab.SEARCH)
        assertEquals(MainTab.SEARCH, viewModel.activeTab.value)

        viewModel.setTab(MainTab.SETTINGS)
        assertEquals(MainTab.SETTINGS, viewModel.activeTab.value)

        val song = MockDataProvider.songList.first()
        viewModel.selectSong(song)
        assertEquals(song, viewModel.selectedSong.value)

        viewModel.clearSelectedSong()
        assertNull(viewModel.selectedSong.value)
    }

    @Test
    fun testCollectionSummaryMetrics() {
        val col = MockDataProvider.collections.first()
        assertEquals(52, col.sssPlusCount)
        assertEquals(86, col.sssCount)
    }

    @Test
    fun testFilterStateWithMapRegionAndDxScore() {
        val filter = com.day.songcollection.model.FilterState(
            selectedMapRegions = setOf("CHUNITHM区域2"),
            selectedDxStars = setOf(5)
        )
        assertEquals(2, filter.activeCount)

        val viewModel = MainViewModel()
        viewModel.setFilterState(filter)
        val filtered = viewModel.collectionSongs.value
        assertTrue(filtered.all { it.mapRegion.contains("CHUNITHM区域2") })
        assertTrue(filtered.all { it.userScore?.dxStars == 5 })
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

        // Filter MAS and Re:MAS in 12.0..15.0
        val filtered = charts.filter { (it.diffIndex == 3 || it.diffIndex == 4) && it.levelValue in 12.0..15.0 }
        assertEquals(1254, filtered.size)

        // Check first few preview items
        assertEquals("True Love Song", filtered[0].title)
        assertEquals("MAS", filtered[0].diffLabel)
        assertEquals(12.4, filtered[0].levelValue, 0.01)

        assertEquals("Color My World", filtered[1].title)
        assertEquals("MAS", filtered[1].diffLabel)
        assertEquals(12.4, filtered[1].levelValue, 0.01)

        assertEquals("Future", filtered[2].title)
        assertEquals("Re:MAS", filtered[2].diffLabel)
        assertEquals(12.7, filtered[2].levelValue, 0.01)
    }

    @Test
    fun testBatchImportFlow() {
        val viewModel = MainViewModel()
        assertFalse(viewModel.showBatchImportDialog.value)

        viewModel.showBatchImport(true)
        assertTrue(viewModel.showBatchImportDialog.value)

        val target = viewModel.currentCollection.value
        val originalCount = target.songCount
        val importedCount = 1254

        viewModel.batchImport(target, importedCount)

        assertFalse(viewModel.showBatchImportDialog.value)
        assertEquals(importedCount, viewModel.currentCollection.value.songCount)
        assertEquals("已导入 1254 首谱面至「${target.name}」", viewModel.snackbarMessage.value)

        val colInList = viewModel.collections.value.find { it.id == target.id }
        assertNotNull(colInList)
        assertEquals(importedCount, colInList?.songCount)
    }
}


