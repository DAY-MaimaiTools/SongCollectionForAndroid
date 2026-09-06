package com.day.songcollection.search

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.day.songcollection.data.model.Song
import com.day.songcollection.data.model.SongDifficulties
import com.day.songcollection.data.model.SongDifficulty
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LuceneIndexInstrumentedTest {
    @Test
    fun createWriteReadQuery() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.filesDir, "lucene-it")
        dir.deleteRecursively()
        val songs = listOf(
            Song(
                id = 8,
                title = "True Love Song",
                artist = "Kai",
                genre = "maimai",
                bpm = 150,
                map = null,
                version = "maimai",
                rights = null,
                aliases = listOf("真爱歌"),
                disabled = false,
                difficulties = SongDifficulties(
                    standard = listOf(SongDifficulty("standard", "12", 12.4, 3, "ニャイン", 10000))
                )
            )
        )
        val searcher = LuceneSongSearcher(dir, { songs }, { 6 })
        try {
            searcher.ensureReady(songs, 6)
            assertEquals(8, searcher.search("True Love").first().id)
            assertEquals(8, searcher.search("真爱歌").first().id)
            assertTrue(File(dir, "sc-meta.json").exists())
        } finally {
            searcher.close()
            dir.deleteRecursively()
        }
    }
}
