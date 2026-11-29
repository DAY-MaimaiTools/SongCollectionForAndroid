package com.day.songcollection.data.model

const val CURRENT_SONG_VERSION = 6
const val CURRENT_SCORE_VERSION = 7
const val CURRENT_CHART_STATS_VERSION = 1
const val DEFAULT_SONG_UPDATE_TIME = "2026-11-27 09:16:56"
const val DEFAULT_SCORE_UPDATE_TIME = "从未获取"
const val INDEX_SCHEMA_VERSION = 3
const val ANALYZER_VERSION = 1
const val MAX_COLLECTION_LABEL_LENGTH = 30
const val SEARCH_DEBOUNCE_MS = 150L

enum class ScoreSource(val key: String) {
    USAGI("usagi"),
    LXNS("lxns"),
    DIVINGFISH("divingfish"),
    EMPTY("empty");

    companion object {
        fun from(raw: String): ScoreSource = entries.find { it.key == raw } ?: EMPTY
        val buckets = listOf(USAGI, LXNS, DIVINGFISH)
    }
}

data class Score(
    val id: Int,
    val songName: String,
    val achievements: Double,
    val fc: String?,
    val fs: String?,
    val level: String,
    val levelIndex: Int,
    val levelValue: Double,
    val rateType: String,
    val dxScore: Int,
    val dxRating: Int,
    val type: String,
    val isPlayed: Boolean = true,
    val playCount: Int? = null,
    val diffId: Int? = null
)

data class ScoreBucket(
    val list: Map<String, Score> = emptyMap(),
    val updateTime: String = DEFAULT_SCORE_UPDATE_TIME,
    val version: Int = CURRENT_SCORE_VERSION
)

data class ScoreIdParts(
    val id: Int,
    val type: String,
    val levelIndex: Int
)

data class Song(
    val id: Int,
    val title: String,
    val artist: String,
    val genre: String,
    val bpm: Int,
    val map: String?,
    val version: String,
    val rights: String?,
    val aliases: List<String>,
    val disabled: Boolean,
    val difficulties: SongDifficulties
) {
    fun noteDesigners(): List<String> =
        (difficulties.standard + difficulties.dx)
            .map { it.noteDesigner }
            .filter { it.isNotBlank() && it != "-" }
            .distinct()
}

data class SongDifficulties(
    val standard: List<SongDifficulty> = emptyList(),
    val dx: List<SongDifficulty> = emptyList(),
    val utage: List<SongDifficulty> = emptyList()
)

data class SongDifficulty(
    val type: String,
    val level: String,
    val levelValue: Double,
    val levelIndex: Int,
    val noteDesigner: String,
    val version: Int,
    val tapNum: Int = 0,
    val holdNum: Int = 0,
    val slideNum: Int = 0,
    val touchNum: Int = 0,
    val breakNum: Int = 0,
    val description: String? = null,
    val isBuddy: Boolean = false,
    val kanji: String? = null,
    val diffId: Int? = null
)

data class SongDataFile(
    val list: Map<Int, Song>,
    val updateTime: String,
    val version: Int,
    val order: List<Int> = list.keys.toList()
)

data class Collection(
    val label: String,
    val list: MutableSet<String>,
    val isSystem: Boolean = false,
    val systemInitialized: Boolean = false,
    val importFilter: com.day.songcollection.model.CollectionImportFilter? = null
)

data class SearchIndexConfig(
    val minGramSize: Int = 2,
    val maxGramSize: Int = 15,
    val titleExactBoost: Float = 100f,
    val titleBoost: Float = 80f,
    val titlePrefixBoost: Float = 70f,
    val aliasesBoost: Float = 60f,
    val aliasesPrefixBoost: Float = 55f,
    val artistBoost: Float = 40f,
    val noteDesignersBoost: Float = 25f,
    val titlePinyinBoost: Float = 75f,
    val aliasesPinyinBoost: Float = 55f
)

data class SearchOptions(
    val limit: Int = 100,
    val enableFuzzy: Boolean = true
)

data class IndexMeta(
    val songDataVersion: Int,
    val indexSchemaVersion: Int = INDEX_SCHEMA_VERSION,
    val analyzerVersion: Int = ANALYZER_VERSION
)

data class Credentials(
    val divingfish: String = "",
    val lxns: String = "",
    val usagi: String = ""
)

data class LxnsOAuth(
    val accessToken: String = "",
    val accessTokenExpired: Long = 0,
    val refreshToken: String = "",
    val refreshTokenExpired: Long = 0,
    val version: Int = 0
)

data class LxnsPendingAuthorization(
    val verifier: String = "",
    val state: String = "",
    val createdAt: Long = 0
)

interface QueryConverter {
    fun convertToPinyin(input: String): String?
}

class DisabledQueryConverter : QueryConverter {
    override fun convertToPinyin(input: String): String? = null
}

interface SongSearcher {
    suspend fun rebuild(songs: Iterable<Song>)
    suspend fun search(query: String, options: SearchOptions = SearchOptions()): List<Song>
}
