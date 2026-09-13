package com.day.songcollection.data

import com.day.songcollection.BuildConfig
import com.day.songcollection.data.model.CURRENT_SCORE_VERSION
import com.day.songcollection.data.model.DEFAULT_SCORE_UPDATE_TIME
import com.day.songcollection.data.model.Score
import com.day.songcollection.data.model.ScoreBucket
import com.day.songcollection.data.model.ScoreIdParts
import com.day.songcollection.data.model.ScoreSource
import com.day.songcollection.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SCORES_FILE = "scores.json"

val USAGI_RATE = arrayOf("sssp", "sss", "ssp", "ss", "sp", "s", "aaa", "aa", "a", "bbb", "bb", "b", "c", "d")
val USAGI_FC = arrayOf("app", "ap", "fcp", "fc")
val USAGI_FS = arrayOf("sync", "fs", "fsp", "fsd", "fsdp")

fun interface UsagiScoreApi {
    fun fetchScores(uuid: String): Result<JSONArray>
}

class HttpUsagiScoreApi(
    private val baseUrl: String = BuildConfig.API_BASE_URL
) : UsagiScoreApi {
    override fun fetchScores(uuid: String): Result<JSONArray> {
        if (baseUrl.isBlank()) return Result.failure(IllegalStateException("API_BASE_URL empty"))
        if (uuid.isBlank()) return Result.failure(IllegalArgumentException("请填写 Usagi UUID"))
        return try {
            val conn = URL("$baseUrl/maimai/usagi/scores?uuid=$uuid").openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/json")
            conn.inputStream.bufferedReader().use { reader ->
                val body = reader.readText().trim()
                val arr = when {
                    body.startsWith("[") -> JSONArray(body)
                    else -> {
                        val obj = JSONObject(body)
                        obj.optJSONArray("data") ?: obj.optJSONArray("list")
                            ?: return Result.failure(IllegalStateException("invalid usagi payload"))
                    }
                }
                Result.success(arr)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class ScoreRepository(
    private val store: LocalJsonStore,
    private val songs: SongRepository,
    private val prefs: AppPreferences,
    private val usagiApi: UsagiScoreApi = HttpUsagiScoreApi(),
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    private val buckets = linkedMapOf(
        ScoreSource.USAGI to ScoreBucket(),
        ScoreSource.LXNS to ScoreBucket(),
        ScoreSource.DIVINGFISH to ScoreBucket()
    )

    @Volatile
    var selected: ScoreSource = ScoreSource.EMPTY
        private set

    fun ensureLoaded() {
        val obj = store.readObjectOrNull(SCORES_FILE)
        if (obj == null) {
            selected = ScoreSource.from(prefs.selectedDatasource)
            persist()
            return
        }
        selected = ScoreSource.from(obj.optString("selected", prefs.selectedDatasource))
        val rawBuckets = obj.optJSONObject("buckets")
        for (source in ScoreSource.buckets) {
            buckets[source] = parseBucket(rawBuckets?.optJSONObject(source.key))
        }
        if (selected != ScoreSource.EMPTY && buckets[selected]?.list.isNullOrEmpty() &&
            buckets.values.any { it.list.isNotEmpty() }
        ) {
            selected = ScoreSource.buckets.firstOrNull { buckets[it]?.list?.isNotEmpty() == true } ?: ScoreSource.EMPTY
        }
    }

    fun current(): ScoreBucket = buckets[selected] ?: ScoreBucket()

    fun bucket(source: ScoreSource): ScoreBucket = buckets[source] ?: ScoreBucket()

    fun getScore(scoreId: String): Score? = current().list[scoreId]

    fun getScore(id: Int, type: String, levelIndex: Int): Score? =
        getScore(scoreUniId(id, type, levelIndex))

    fun switchSource(source: ScoreSource) {
        if (source != ScoreSource.EMPTY && buckets[source]?.list.isNullOrEmpty()) return
        selected = source
        persist()
    }

    suspend fun setSelected(source: ScoreSource) {
        switchSource(source)
        prefs.setSelectedDatasource(source.key)
    }

    suspend fun fetch(source: ScoreSource, credential: String): Result<Int> = when (source) {
        ScoreSource.USAGI -> fetchUsagi(credential)
        else -> Result.failure(UnsupportedOperationException("数据源 ${source.key} 暂未实现"))
    }

    suspend fun fetchUsagi(uuid: String): Result<Int> = withContext(Dispatchers.IO) {
        val arr = usagiApi.fetchScores(uuid).getOrElse { return@withContext Result.failure(it) }
        val converted = convertUsagi(arr, songs.getAllSongs().associateBy { it.id })
        buckets[ScoreSource.USAGI] = ScoreBucket(
            list = converted,
            updateTime = formatDate(Date(now())),
            version = CURRENT_SCORE_VERSION
        )
        if (selected == ScoreSource.EMPTY) selected = ScoreSource.USAGI
        persist()
        prefs.setSelectedDatasource(selected.key)
        Result.success(converted.size)
    }

    fun persist() {
        val bucketObj = JSONObject()
        for (source in ScoreSource.buckets) {
            bucketObj.put(source.key, bucketToJson(buckets[source] ?: ScoreBucket()))
        }
        store.write(
            SCORES_FILE,
            JSONObject()
                .put("selected", selected.key)
                .put("buckets", bucketObj)
                .toString()
        )
    }

    companion object {
        fun convertUsagi(arr: JSONArray, songMap: Map<Int, Song>): Map<String, Score> {
            val out = LinkedHashMap<String, Score>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val rawId = item.optInt("id")
                val type = item.optString("type")
                val song = songMap[toLxnsStyleId(rawId)] ?: songMap[rawId] ?: continue
                val score = usagiToScore(item, song)
                val keyId = if (type == "utage") rawId else toLxnsStyleId(rawId)
                out[scoreUniId(keyId, score.type, score.levelIndex)] = score
            }
            return out
        }

        fun usagiToScore(item: JSONObject, song: Song): Score {
            val rawId = item.optInt("id")
            val type = item.optString("type").ifEmpty { "dx" }
            val levelIndex = item.optInt("level_index")
            val diff = song.difficulty(type, levelIndex)
            return Score(
                id = toLxnsStyleId(rawId),
                songName = item.optString("title").ifEmpty { song.title },
                achievements = item.optDouble("achievements", 0.0),
                fc = usagiEnum(item, "fc", USAGI_FC),
                fs = usagiEnum(item, "fs", USAGI_FS),
                level = item.optString("level").ifEmpty { diff?.level ?: "0" },
                levelIndex = levelIndex,
                levelValue = item.optDouble("level_value", diff?.levelValue ?: 0.0),
                rateType = usagiRate(item),
                dxScore = item.optInt("dx_score"),
                dxRating = item.optInt("dx_rating"),
                type = type,
                isPlayed = item.playedFlag(),
                playCount = if (item.has("play_count")) item.optInt("play_count") else null,
                diffId = rawId
            )
        }

        fun unplayed(song: Song, parts: ScoreIdParts): Score {
            val diff = song.difficulty(parts.type, parts.levelIndex)
            return Score(
                id = song.id,
                songName = song.title,
                achievements = 0.0,
                fc = null,
                fs = null,
                level = diff?.level ?: "0",
                levelIndex = parts.levelIndex,
                levelValue = diff?.levelValue ?: 1.0,
                rateType = "",
                dxScore = 0,
                dxRating = 0,
                type = parts.type,
                isPlayed = false,
                playCount = 0,
                diffId = parts.id
            )
        }

        // ponytail: 0/0/0 rows were stored as played; re-sync not required
        private fun JSONObject.playedFlag(): Boolean {
            if (has("is_played") && !isNull("is_played") && !optBoolean("is_played")) return false
            return optDouble("achievements", 0.0) > 0.0 || optInt("dx_score") > 0 || optInt("play_count") > 0
        }

        private fun usagiRate(item: JSONObject): String {
            if (!item.has("rate") || item.isNull("rate")) return "d"
            val idx = item.optInt("rate", -1)
            return USAGI_RATE.getOrNull(idx) ?: "d"
        }

        private fun usagiEnum(item: JSONObject, key: String, table: Array<String>): String? {
            if (!item.has(key) || item.isNull(key)) return null
            val raw = item.opt(key) ?: return null
            if (raw is Number) return table.getOrNull(raw.toInt())
            val text = raw.toString()
            return text.ifEmpty { null }
        }

        private fun parseBucket(obj: JSONObject?): ScoreBucket {
            if (obj == null) return ScoreBucket()
            val version = obj.optInt("version", CURRENT_SCORE_VERSION)
            if (version != CURRENT_SCORE_VERSION) return ScoreBucket()
            val listObj = obj.optJSONObject("list") ?: return ScoreBucket(
                updateTime = obj.optString("update_time", DEFAULT_SCORE_UPDATE_TIME),
                version = version
            )
            val map = LinkedHashMap<String, Score>()
            val keys = listObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val s = listObj.optJSONObject(key) ?: continue
                map[key] = Score(
                    id = s.optInt("id"),
                    songName = s.optString("song_name"),
                    achievements = s.optDouble("achievements", 0.0),
                    fc = s.optNullableString("fc"),
                    fs = s.optNullableString("fs"),
                    level = s.optString("level"),
                    levelIndex = s.optInt("level_index"),
                    levelValue = s.optDouble("level_value", 0.0),
                    rateType = s.optString("rate_type"),
                    dxScore = s.optInt("dx_score"),
                    dxRating = s.optInt("dx_rating"),
                    type = s.optString("type"),
                    isPlayed = s.playedFlag(),
                    playCount = if (s.has("play_count") && !s.isNull("play_count")) s.optInt("play_count") else null,
                    diffId = if (s.has("diff_id") && !s.isNull("diff_id")) s.optInt("diff_id") else null
                )
            }
            return ScoreBucket(
                list = map,
                updateTime = obj.optString("update_time", DEFAULT_SCORE_UPDATE_TIME),
                version = version
            )
        }

        private fun bucketToJson(bucket: ScoreBucket): JSONObject {
            val list = JSONObject()
            for ((id, score) in bucket.list) {
                list.put(id, score.toJson())
            }
            return JSONObject()
                .put("list", list)
                .put("update_time", bucket.updateTime)
                .put("version", bucket.version)
        }

        private fun Score.toJson(): JSONObject = JSONObject()
            .put("id", id)
            .put("song_name", songName)
            .put("achievements", achievements)
            .put("fc", fc ?: JSONObject.NULL)
            .put("fs", fs ?: JSONObject.NULL)
            .put("level", level)
            .put("level_index", levelIndex)
            .put("level_value", levelValue)
            .put("rate_type", rateType)
            .put("dx_score", dxScore)
            .put("dx_rating", dxRating)
            .put("type", type)
            .put("is_played", isPlayed)
            .put("play_count", playCount ?: JSONObject.NULL)
            .put("diff_id", diffId ?: JSONObject.NULL)

        private fun JSONObject.optNullableString(key: String): String? {
            if (!has(key) || isNull(key)) return null
            return optString(key).ifEmpty { null }
        }

        private fun formatDate(date: Date): String =
            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA).format(date)
    }
}

fun Song.difficulty(type: String, levelIndex: Int) = when (type) {
    "standard" -> difficulties.standard.find { it.levelIndex == levelIndex }
    "dx" -> difficulties.dx.find { it.levelIndex == levelIndex }
    "utage" -> difficulties.utage.find { it.levelIndex == levelIndex || it.diffId == levelIndex }
        ?: difficulties.utage.firstOrNull()
    else -> null
}
