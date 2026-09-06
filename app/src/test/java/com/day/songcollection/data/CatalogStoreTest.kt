package com.day.songcollection.data

import com.day.songcollection.data.model.CURRENT_SONG_VERSION
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CatalogStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun store() = LocalJsonStore(tmp.root)

    private fun defaultSongs() = """
        {"8":{"id":8,"title":"True Love Song","artist":"Kai","genre":"maimai","bpm":150,"map":null,"version":"maimai","rights":null,"aliases":["真爱歌"],"disabled":false,"difficulties":{"standard":[{"type":"standard","level":"12","level_value":12.4,"level_index":3,"note_designer":"ニャイン","version":10000,"tap_num":1,"hold_num":0,"slide_num":0,"touch_num":0,"break_num":0}],"dx":[],"utage":[]}}}
    """.trimIndent()

    private fun repo(prefs: AppPreferences = AppPreferences.create(File(tmp.root, "p.preferences_pb"))): SongRepository {
        val r = SongRepository(store(), { defaultSongs() }, prefs, api = SongApi { Result.failure(IllegalStateException("no net")) })
        r.ensureLoaded()
        return r
    }

    @Test
    fun jsonStoreAtomicWriteAndRead() {
        val store = store()
        store.write("songs.json", """{"ok":1}""")
        assertEquals(1, store.readObjectOrNull("songs.json")!!.getInt("ok"))
        assertFalse(File(tmp.root, "songs.json.tmp").exists())
    }

    @Test
    fun parseFailureKeepsOldFile() {
        val store = store()
        store.write("songs.json", "{broken")
        val r = SongRepository(store, { defaultSongs() }, AppPreferences.create(File(tmp.root, "p.preferences_pb")))
        r.ensureLoaded()
        assertEquals("{broken", File(tmp.root, "songs.json").readText())
        assertEquals("True Love Song", r.getSong(8)?.title)
    }

    @Test
    fun seedsAssetsAndLooksUpDifficulty() {
        val r = repo()
        assertEquals("True Love Song", r.getSong(8)?.title)
        assertEquals("ニャイン", r.getDifficulty("8_standard_3")?.noteDesigner)
        assertNull(r.getDifficulty("8_dx_0"))
        assertTrue(r.checkSongUpdate())
    }

    @Test
    fun updateFromApiRewritesWhenVersionChanges() = runBlocking {
        val prefs = AppPreferences.create(File(tmp.root, "p.preferences_pb"))
        runBlocking { prefs.load() }
        val payload = JSONObject(defaultSongs()).let { list ->
            JSONObject().put("version", CURRENT_SONG_VERSION + 1).put("list", JSONObject().put("8", list.getJSONObject("8").put("title", "Updated")))
        }
        val r = SongRepository(store(), { defaultSongs() }, prefs, api = SongApi { Result.success(payload) })
        r.ensureLoaded()
        assertTrue(r.updateSongFromApi().getOrThrow())
        assertEquals("Updated", r.getSong(8)?.title)
        assertEquals(CURRENT_SONG_VERSION + 1, r.version)
    }

    @Test
    fun collectionRules() {
        val c = CollectionRepository(store())
        c.ensureLoaded()
        assertEquals(2, c.getCollections().size)
        assertTrue(c.createCollection("新合集").isSuccess)
        assertTrue(c.createCollection("新合集").isFailure)
        assertTrue(c.createCollection("x".repeat(30)).isFailure)
        assertTrue(c.renameCollection(99, "a").isFailure)
        assertFalse(c.addScore("没有", "8_standard_3"))
        assertFalse(c.addScore("新合集", ""))
        assertTrue(c.addScore("新合集", "8_standard_3"))
        assertFalse(c.addScore("新合集", "8_standard_3"))
        assertTrue(c.removeScore("新合集", "8_standard_3"))
        c.setScoreMessage("8_standard_3", "备注")
        assertEquals("备注", c.getScoreMessage("8_standard_3"))
        assertTrue(c.deleteCollection(c.getCollections().indexOfFirst { it.label == "新合集" }).isSuccess)
    }
}
