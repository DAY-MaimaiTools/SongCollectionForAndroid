package com.day.songcollection.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTagTest {
    private fun chart(index: Int, level: String, constant: Double) = Chart(
        songId = "1",
        difficulty = difficultyOf(index) ?: Difficulty.MASTER,
        chartType = ChartType.DX,
        level = level,
        officialConstant = constant,
        levelIndex = index
    )

    private fun song(vararg charts: Chart, version: String = "PRiSM") = Song(
        id = "1",
        title = "t",
        artist = "a",
        bpm = 180,
        genre = "g",
        version = version,
        charts = charts.toList()
    )

    @Test
    fun levelAndRange() {
        val s = song(chart(3, "14+", 14.8), chart(2, "13", 13.0))
        assertTrue(songMatchesTag(s, SearchTag("紫14.8", "紫14.8"), emptyList()))
        assertTrue(songMatchesTag(s, SearchTag("紫14+", "紫14+"), emptyList()))
        assertFalse(songMatchesTag(s, SearchTag("紫14", "紫14"), emptyList()))
        assertTrue(songMatchesTag(s, SearchTag("14.0-14.9", "14.0-14.9"), emptyList()))
        assertFalse(songMatchesTag(s, SearchTag("12.0-12.9", "12.0-12.9"), emptyList()))
    }

    @Test
    fun rankingAndVersion() {
        val s = song(chart(3, "14+", 14.8), version = "BUDDiES")
        assertTrue(songMatchesTag(s, SearchTag("紫谱SSS+", "紫_SSSp", needDs = true), listOf(TagScore(3, 100.8))))
        assertFalse(songMatchesTag(s, SearchTag("紫谱SSS+", "紫_SSSp", needDs = true), listOf(TagScore(2, 100.8))))
        assertTrue(songMatchesTag(s, SearchTag("BUDDiES", "BUDDiES"), emptyList()))
        assertTrue(songMatchesTag(s, SearchTag("100.5-101", "100.5-101", needDs = true), listOf(TagScore(3, 100.8))))
        assertTrue(songMatchesSearchTags(s, listOf(SearchTag("紫14+", "紫14+"), SearchTag("BUDDiES", "BUDDiES")), true, emptyList()))
        assertFalse(songMatchesSearchTags(s, listOf(SearchTag("紫14+", "紫14+"), SearchTag("PRiSM", "PRiSM")), true, emptyList()))
    }

    @Test
    fun suggestions() {
        val versions = listOf(VersionItem("BUDDiES", "BUDDiES", "bd", 24000))
        val hits = suggestSearchTags("紫", emptyList(), versions)
        assertTrue(hits.any { it.value == "紫_SSSp" })
        assertEquals("紫14.8", suggestSearchTags("紫14.8", emptyList(), versions).single().label)
        assertTrue(suggestSearchTags("bud", emptyList(), versions).any { it.value == "BUDDiES" })
    }
}
