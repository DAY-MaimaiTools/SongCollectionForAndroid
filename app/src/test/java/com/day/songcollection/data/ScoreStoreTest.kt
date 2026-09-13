package com.day.songcollection.data

import com.day.songcollection.data.model.CURRENT_SCORE_VERSION
import com.day.songcollection.data.model.ScoreSource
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

class ScoreStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun defaultSongs() = """
        {"8":{"id":8,"title":"True Love Song","artist":"Kai","genre":"maimai","bpm":150,"map":null,"version":"maimai","rights":null,"aliases":["真爱歌"],"disabled":false,"difficulties":{"standard":[{"type":"standard","level":"12","level_value":12.4,"level_index":3,"note_designer":"ニャイン","version":10000,"tap_num":10,"hold_num":0,"slide_num":0,"touch_num":0,"break_num":0}],"dx":[],"utage":[]}}}
    """.trimIndent()

    private val prefs by lazy {
        AppPreferences.create(File(tmp.root, "p.preferences_pb")).also {
            runBlocking { it.load() }
        }
    }

    private fun songRepo(): SongRepository {
        val r = SongRepository(
            LocalJsonStore(tmp.root),
            { defaultSongs() },
            prefs,
            api = SongApi { Result.failure(IllegalStateException("no net")) }
        )
        r.ensureLoaded()
        return r
    }

    @Test
    fun coverIdsFollowWebMapping() {
        assertEquals("8.webp", coverAssetName("8"))
        assertEquals("834.webp", coverAssetName("834"))
        assertEquals("11046.webp", coverAssetName("1046"))
        assertEquals("11046.webp", coverAssetName("111046"))
    }

    @Test
    fun convertUsagiAndPersist() = runBlocking {
        val songs = songRepo()
        val payload = JSONArray().put(
            JSONObject()
                .put("id", 8)
                .put("title", "True Love Song")
                .put("level", "12")
                .put("level_index", 3)
                .put("achievements", 100.5)
                .put("fc", 1)
                .put("fs", JSONObject.NULL)
                .put("dx_score", 30)
                .put("dx_rating", 200)
                .put("play_count", 4)
                .put("rate", 0)
                .put("type", "standard")
                .put("level_value", 12.4)
        )
        val repo = ScoreRepository(
            LocalJsonStore(tmp.root),
            songs,
            prefs,
            usagiApi = UsagiScoreApi { Result.success(payload) }
        )
        repo.ensureLoaded()
        assertEquals(1, repo.fetchUsagi("uuid").getOrThrow())
        val score = repo.getScore("8_standard_3")!!
        assertEquals("sssp", score.rateType)
        assertEquals("ap", score.fc)
        assertNull(score.fs)
        assertEquals(4, score.playCount)
        assertEquals(ScoreSource.USAGI, repo.selected)

        val reloaded = ScoreRepository(
            LocalJsonStore(tmp.root),
            songs,
            prefs,
            usagiApi = UsagiScoreApi { Result.failure(IllegalStateException("no")) }
        )
        reloaded.ensureLoaded()
        assertEquals(100.5, reloaded.getScore("8_standard_3")!!.achievements, 0.0)
        assertEquals(CURRENT_SCORE_VERSION, reloaded.current().version)
    }

    @Test
    fun skipsMissingSongsAndBuildsUnplayed() {
        val songs = songRepo()
        val arr = JSONArray()
            .put(JSONObject().put("id", 9999).put("type", "dx").put("level_index", 3).put("title", "gone"))
            .put(JSONObject().put("id", 8).put("type", "standard").put("level_index", 3).put("title", "True Love Song").put("rate", 5).put("achievements", 97.0))
        val converted = ScoreRepository.convertUsagi(arr, songs.getAllSongs().associateBy { it.id })
        assertEquals(1, converted.size)
        assertTrue(converted.containsKey("8_standard_3"))
        val unplayed = ScoreRepository.unplayed(songs.getSong(8)!!, parseScoreId("8_standard_3")!!)
        assertFalse(unplayed.isPlayed)
        assertEquals(0.0, unplayed.achievements, 0.0)
    }

    @Test
    fun convertUsagiMarksZeroScoreUnplayed() {
        val songs = songRepo()
        val arr = JSONArray()
            .put(
                JSONObject()
                    .put("id", 8)
                    .put("type", "standard")
                    .put("level_index", 3)
                    .put("title", "True Love Song")
                    .put("achievements", 0)
                    .put("dx_score", 0)
                    .put("play_count", 0)
                    .put("rate", 13)
            )
            .put(
                JSONObject()
                    .put("id", 8)
                    .put("type", "standard")
                    .put("level_index", 2)
                    .put("title", "True Love Song")
                    .put("achievements", 0)
                    .put("dx_score", 0)
                    .put("is_played", true)
            )
        val converted = ScoreRepository.convertUsagi(arr, songs.getAllSongs().associateBy { it.id })
        assertFalse(converted["8_standard_3"]!!.isPlayed)
        assertFalse(converted["8_standard_2"]!!.isPlayed)
    }

    @Test
    fun collectionReplaceList() {
        val c = CollectionRepository(LocalJsonStore(tmp.root))
        c.ensureLoaded()
        assertTrue(c.replaceList("13分数列表", listOf("8_standard_3", "8_dx_3")))
        assertEquals(setOf("8_standard_3", "8_dx_3"), c.getCollection("13分数列表")!!.list)
        assertTrue(c.createCollection("自定义", "🎯").isSuccess)
        assertEquals("🎯", c.getCollection("自定义")!!.icon)
    }
}
