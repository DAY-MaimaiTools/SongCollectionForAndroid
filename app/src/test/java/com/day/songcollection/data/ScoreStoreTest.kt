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
    fun convertFishAndLxnsToUniverseScore() = runBlocking {
        val songs = songRepo()
        val songMap = songs.getAllSongs().associateBy { it.id }
        val fish = JSONArray().put(
            JSONObject()
                .put("song_id", 10008)
                .put("title", "True Love Song")
                .put("level", "12")
                .put("level_index", 3)
                .put("level_label", "Master")
                .put("achievements", 100.5)
                .put("fc", "ap")
                .put("fs", "")
                .put("dxScore", 30)
                .put("ra", 200)
                .put("ds", 12.4)
                .put("rate", "sssp")
                .put("type", "DX")
        ).put(
            JSONObject()
                .put("song_id", 8)
                .put("title", "True Love Song")
                .put("level", "13")
                .put("level_index", 0)
                .put("level_label", "Utage")
                .put("achievements", 99.0)
                .put("fc", "fc")
                .put("fs", "fs")
                .put("dxScore", 10)
                .put("ra", 12)
                .put("ds", 13.0)
                .put("rate", "sss")
                .put("type", "DX")
        )
        val fishMap = ScoreRepository.convertAny(fish, songMap)
        val fishDx = fishMap["8_dx_3"]!!
        assertEquals("sssp", fishDx.rateType)
        assertEquals("ap", fishDx.fc)
        assertNull(fishDx.fs)
        assertEquals(30, fishDx.dxScore)
        assertEquals(200, fishDx.dxRating)
        assertEquals(12.4, fishDx.levelValue, 0.0)
        assertEquals("dx", fishDx.type)
        assertEquals(10008, fishDx.diffId)
        assertEquals("utage", fishMap["8_utage_0"]!!.type)

        val lxns = JSONArray().put(
            JSONObject()
                .put("id", 8)
                .put("song_name", "True Love Song")
                .put("level", "12")
                .put("level_index", 3)
                .put("achievements", 97.5)
                .put("fc", JSONObject.NULL)
                .put("fs", "fsd")
                .put("dx_score", 28)
                .put("dx_rating", 180)
                .put("rate_type", "sss")
                .put("type", "standard")
        )
        val lxnsMap = ScoreRepository.convertAny(lxns, songMap)
        val lxnsScore = lxnsMap["8_standard_3"]!!
        assertEquals("sss", lxnsScore.rateType)
        assertNull(lxnsScore.fc)
        assertEquals("fsd", lxnsScore.fs)
        assertEquals(28, lxnsScore.dxScore)
        assertEquals(180, lxnsScore.dxRating)
        assertNull(lxnsScore.playCount)
    }

    @Test
    fun fetchLxnsAndFishPersist() = runBlocking {
        val songs = songRepo()
        val lxnsPayload = JSONArray().put(
            JSONObject()
                .put("id", 8)
                .put("song_name", "True Love Song")
                .put("level", "12")
                .put("level_index", 3)
                .put("achievements", 98.0)
                .put("fc", "fc")
                .put("fs", JSONObject.NULL)
                .put("dx_score", 20)
                .put("dx_rating", 150)
                .put("rate_type", "ss")
                .put("type", "standard")
        )
        val fishPayload = JSONArray().put(
            JSONObject()
                .put("song_id", 8)
                .put("title", "True Love Song")
                .put("level", "12")
                .put("level_index", 3)
                .put("achievements", 99.0)
                .put("fc", "ap")
                .put("fs", "fs")
                .put("dxScore", 22)
                .put("ra", 160)
                .put("ds", 12.4)
                .put("rate", "sss")
                .put("type", "SD")
        )
        val repo = ScoreRepository(
            LocalJsonStore(tmp.root),
            songs,
            prefs,
            usagiApi = ScoreSourceApi { Result.failure(IllegalStateException("no")) },
            lxnsApi = ScoreSourceApi { Result.success(lxnsPayload) },
            fishApi = ScoreSourceApi { Result.success(fishPayload) }
        )
        repo.ensureLoaded()
        assertEquals(1, repo.fetchLxns("token").getOrThrow())
        assertEquals(ScoreSource.LXNS, repo.selected)
        assertEquals("ss", repo.getScore("8_standard_3")!!.rateType)
        assertEquals(1, repo.fetchDivingFish("token").getOrThrow())
        assertEquals("sss", repo.bucket(ScoreSource.DIVINGFISH).list["8_standard_3"]!!.rateType)
        assertEquals(ScoreSource.LXNS, repo.selected)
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
