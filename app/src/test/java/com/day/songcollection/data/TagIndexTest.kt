package com.day.songcollection.data

import com.day.songcollection.model.ChartType
import com.day.songcollection.model.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagIndexTest {
    private val json = """
        {"tags":[{"id":1,"localized_name":{"zh-Hans":"错位"},"localized_description":{"zh-Hans":"星星错位"},"group_id":1}],
         "tagGroups":[{"id":1,"localized_name":{"zh-Hans":"配置"},"color":"#7dd3fc"}],
         "tagSongs":[
           {"song_id":"ウミユリ海底譚","sheet_type":"std","sheet_difficulty":"master","tag_id":1},
           {"song_id":"Test","sheet_type":"dx","sheet_difficulty":"advanced","tag_id":1}
         ]}
    """.trimIndent()

    @Test
    fun lookupByTitleTypeDiff() {
        val index = AssetDataManager.parseTagData(json)
        val groups = index.groupsFor("ウミユリ海底譚", ChartType.STANDARD, Difficulty.MASTER)
        assertEquals("配置", groups.single().first.name)
        assertEquals("错位", groups.single().second.single().name)
        assertEquals("星星错位", groups.single().second.single().description)
        assertTrue(index.groupsFor("ウミユリ海底譚", ChartType.DX, Difficulty.MASTER).isEmpty())
        assertEquals(1, index.groupsFor("Test", ChartType.DX, Difficulty.ADVANCED).single().second.size)
    }

    @Test
    fun parseBundledTagData() {
        val file = listOf(
            java.io.File("src/main/asserts/data/tag_data.json"),
            java.io.File("app/src/main/asserts/data/tag_data.json")
        ).first { it.exists() }
        val index = AssetDataManager.parseTagData(file.readText())
        val groups = index.groupsFor("ウミユリ海底譚", ChartType.STANDARD, Difficulty.MASTER)
        assertTrue(groups.any { it.second.any { tag -> tag.name == "错位" } })
    }

    @Test
    fun extractUsagiUuidFromUrlAndRaw() {
        assertEquals(
            "12345678-1234-1234-1234-123456789abc",
            extractUsagiUuid("https://uc.turou.fun/12345678-1234-1234-1234-123456789abc/")
        )
        assertEquals(
            "12345678-1234-1234-1234-123456789abc",
            extractUsagiUuid("12345678-1234-1234-1234-123456789abc")
        )
        assertEquals(null, extractUsagiUuid("not-a-card"))
    }
}
