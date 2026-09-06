package com.day.songcollection.search

import com.day.songcollection.data.model.Song
import com.day.songcollection.data.model.SongDifficulties
import com.day.songcollection.data.model.SongDifficulty
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SongSearchTest {
    @get:Rule val tmp = TemporaryFolder()

    private lateinit var searcher: LuceneSongSearcher
    private lateinit var songs: List<Song>

    @Before
    fun setup() {
        songs = listOf(
            song(8, "True Love Song", "Kai", aliases = listOf("真爱歌", "true love song"), designer = "ニャイン"),
            song(9, "Color My World", "GOSH", aliases = listOf("上色")),
            song(100, "爱情裁判", "t+pazolite", designer = "譜面-100号"),
            song(101, "Pandora's Box!", "artist-x")
        )
        searcher = LuceneSongSearcher(
            indexDir = tmp.newFolder("search-index"),
            loadSongs = { songs },
            songDataVersion = { 6 }
        )
        runBlocking { searcher.ensureReady(songs, 6) }
    }

    @After
    fun tearDown() {
        searcher.close()
    }

    @Test
    fun luceneUsesClassValuePolyfill() {
        val type = Class.forName("org.apache.lucene.util.AttributeSource")
            .declaredFields
            .first { it.type.name.endsWith("ClassValue") }
            .type
        assertEquals("com.day.c.ClassValue", type.name)
    }

    @Test
    fun emptySearchReturnsReversed() = runBlocking {
        assertEquals(listOf(101, 100, 9, 8), searcher.search("").map { it.id })
        assertEquals(listOf(101, 100, 9, 8), searcher.search("   ").map { it.id })
    }

    @Test
    fun numericId() = runBlocking {
        assertEquals(8, searcher.search("8").single().id)
        assertEquals(8, searcher.search("10008").single().id)
    }

    @Test
    fun titleExactAndFragment() = runBlocking {
        assertEquals(8, searcher.search("True Love Song").first().id)
        assertEquals(8, searcher.search("true love").first().id)
        assertEquals(8, searcher.search("Love").first().id)
    }

    @Test
    fun chineseNgram() = runBlocking {
        assertEquals(100, searcher.search("爱情裁判").first().id)
        assertEquals(100, searcher.search("情裁").first().id)
        assertEquals(100, searcher.search("裁判").first().id)
    }

    @Test
    fun aliasArtistDesigner() = runBlocking {
        assertEquals(8, searcher.search("真爱歌").first().id)
        assertEquals(8, searcher.search("Kai").first().id)
        assertEquals(8, searcher.search("ニャイン").first().id)
        assertEquals(100, searcher.search("譜面-100号").first().id)
    }

    @Test
    fun multiWordCaseAndPunctuation() = runBlocking {
        assertEquals(8, searcher.search("true love").first().id)
        assertEquals(8, searcher.search("TrUe LoVe").first().id)
        assertEquals(8, searcher.search("True Love!").first().id)
        assertEquals(101, searcher.search("Pandora").first().id)
    }

    @Test
    fun fuzzyWhenFewResults() = runBlocking {
        val ids = searcher.search("truelove").map { it.id }
        assertTrue(ids.contains(8))
        val lov = searcher.search("lov").map { it.id }
        assertTrue(lov.contains(8))
    }

    @Test
    fun rebuildAndCorruptRecover() = runBlocking {
        val extra = songs + song(200, "Brand New Title", "nobody")
        songs = extra
        searcher.rebuild(extra)
        assertEquals(200, searcher.search("Brand New").first().id)

        searcher.close()
        tmp.root.resolve("search-index").listFiles()?.forEach { it.writeText("junk") }
        searcher.ensureReady(extra, 6)
        assertEquals(200, searcher.search("Brand New").first().id)
    }

    private fun song(
        id: Int,
        title: String,
        artist: String,
        aliases: List<String> = emptyList(),
        designer: String = "-"
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        genre = "maimai",
        bpm = 150,
        map = null,
        version = "maimai",
        rights = null,
        aliases = aliases,
        disabled = false,
        difficulties = SongDifficulties(
            standard = listOf(
                SongDifficulty("standard", "12", 12.0, 3, designer, 10000)
            )
        )
    )
}
