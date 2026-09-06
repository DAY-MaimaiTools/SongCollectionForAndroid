package com.day.songcollection.data

import com.day.songcollection.model.ChartType
import com.day.songcollection.model.Difficulty
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ChartStatsStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun payload(
        sdFit: Double = 12.7,
        dxFit: Double = 13.1,
        avg: Double = 98.5
    ): JSONObject {
        val stat = JSONObject()
            .put("cnt", 10)
            .put("diff", "12+")
            .put("fit_diff", sdFit)
            .put("avg", avg)
        val empty = JSONObject()
        val sd = JSONArray().put(empty).put(empty).put(empty).put(stat)
        val dx = JSONArray().put(empty).put(empty).put(empty).put(
            JSONObject().put("fit_diff", dxFit).put("avg", avg)
        )
        return JSONObject()
            .put("charts", JSONObject().put("8", sd).put("10008", dx))
            .put("diff_data", JSONObject().put("12+", JSONObject().put("achievements", 90.0)))
    }

    @Test
    fun fishIdsFollowWebMapping() {
        assertEquals(10008, toFishStyleId(8, "dx"))
        assertEquals(8, toFishStyleId(8, "standard"))
        assertEquals(8, toFishStyleId(8, "utage"))
    }

    @Test
    fun fetchPersistsAndLooksUpByFishId() = runBlocking {
        val repo = ChartStatsRepository(
            LocalJsonStore(tmp.root),
            api = ChartStatsApi { Result.success(payload()) }
        )
        repo.ensureLoaded()
        assertFalse(repo.hasData)
        assertTrue(repo.checkNeedUpdate())
        assertEquals(2, repo.updateFromApi().getOrThrow())
        assertEquals(12.7, repo.get(8, 3)!!.fitDiff, 0.0)
        assertEquals(13.1, repo.get(10008, 3)!!.fitDiff, 0.0)
        assertNull(repo.get(8, 0))
        assertNull(repo.get(999, 3))

        val reloaded = ChartStatsRepository(
            LocalJsonStore(tmp.root),
            api = ChartStatsApi { Result.failure(IllegalStateException("no")) }
        )
        reloaded.ensureLoaded()
        assertEquals(2, reloaded.count)
        assertEquals(12.7, reloaded.get(8, 3)!!.fitDiff, 0.0)
        assertFalse(File(tmp.root, "chart_stats.json").readText().contains("diff_data"))
    }

    @Test
    fun emptyPayloadFails() = runBlocking {
        val repo = ChartStatsRepository(
            LocalJsonStore(tmp.root),
            api = ChartStatsApi { Result.success(JSONObject().put("charts", JSONObject())) }
        )
        assertTrue(repo.updateFromApi().isFailure)
        assertFalse(repo.hasData)
    }

    @Test
    fun toUiSongAppliesFit() {
        val songs = SongRepository.parseFile(
            JSONObject().put("list", JSONObject(defaultSong())).put("update_time", "x").put("version", 1)
        )
        val song = songs.list.getValue(8)
        val mapped = song.toUiSong { fishId, idx ->
            if (fishId == 8 && idx == 3) ChartStat(12.7, 98.5) else null
        }
        val mas = mapped.chart(ChartType.STANDARD, Difficulty.MASTER)!!
        assertEquals(12.7, mas.fitConstant, 0.0)
        assertEquals(0.3, mas.fitDelta, 0.0001)
        assertEquals(98.5, mas.avgAchievement, 0.0)
    }

    private fun defaultSong() = """
        {"8":{"id":8,"title":"True Love Song","artist":"Kai","genre":"maimai","bpm":150,"map":null,"version":"maimai","rights":null,"aliases":[],"disabled":false,"difficulties":{"standard":[{"type":"standard","level":"12","level_value":12.4,"level_index":3,"note_designer":"-","version":10000}],"dx":[],"utage":[]}}}
    """.trimIndent()
}
