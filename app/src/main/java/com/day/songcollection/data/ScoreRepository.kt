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

fun interface ScoreSourceApi {
    fun fetchScores(credential: String): Result<JSONArray>
}

typealias UsagiScoreApi = ScoreSourceApi

class HttpUsagiScoreApi(
    private val baseUrl: String = BuildConfig.API_BASE_URL
) : ScoreSourceApi {
    override fun fetchScores(credential: String): Result<JSONArray> {
        if (baseUrl.isBlank()) return Result.failure(IllegalStateException("API_BASE_URL empty"))
        if (credential.isBlank()) return Result.failure(IllegalArgumentException("请填写 Usagi UUID"))
        return try {
            val conn = URL("$baseUrl/maimai/usagi/scores?uuid=$credential").openConnection() as HttpURLConnection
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

class HttpLxnsScoreApi(
    private val baseUrl: String = "https://maimai.lxns.net",
    private val oauth: Boolean = false
) : ScoreSourceApi {
    override fun fetchScores(credential: String): Result<JSONArray> {
        if (credential.isBlank()) return Result.failure(IllegalArgumentException("请填写落雪 API 密钥"))
        val header = if (oauth) {
            "Authorization" to "Bearer ${credential.trim()}"
        } else {
            "X-User-Token" to credential.trim()
        }
        val body = httpGet("$baseUrl/api/v0/user/maimai/player/scores", mapOf(header))
            .getOrElse { return Result.failure(it) }
        return parseScoreArray(body, "data")
    }
}

class HttpDivingFishScoreApi(
    private val baseUrl: String = "https://www.diving-fish.com"
) : ScoreSourceApi {
    override fun fetchScores(credential: String): Result<JSONArray> {
        if (credential.isBlank()) return Result.failure(IllegalArgumentException("请填写水鱼导入 Token"))
        val body = httpGet("$baseUrl/api/maimaidxprober/player/records", mapOf("Import-Token" to credential.trim()))
            .getOrElse { return Result.failure(it) }
        return parseScoreArray(body, "records")
    }
}

private fun httpGet(url: String, headers: Map<String, String> = emptyMap(), readTimeoutMs: Int = 60000): Result<String> {
    return try {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = readTimeoutMs
        conn.requestMethod = "GET"
        conn.setRequestProperty("Accept", "application/json")
        headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()
        if (code !in 200..299) Result.failure(IllegalStateException(httpErrorMessage(code, body)))
        else Result.success(body)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private fun httpErrorMessage(code: Int, body: String): String {
    val parsed = runCatching { JSONObject(body) }.getOrNull()
    val msg = parsed?.optString("message")?.ifEmpty { null }
        ?: parsed?.optString("detail")?.ifEmpty { null }
        ?: parsed?.optString("msg")?.ifEmpty { null }
    return msg ?: body.trim().take(160).ifBlank { "HTTP $code" }
}

private fun parseScoreArray(body: String, vararg keys: String): Result<JSONArray> {
    val trimmed = body.trim()
    if (trimmed.startsWith("[")) return Result.success(JSONArray(trimmed))
    val obj = runCatching { JSONObject(trimmed) }.getOrElse {
        return Result.failure(IllegalStateException("invalid payload"))
    }
    if (obj.has("success") && !obj.optBoolean("success")) {
        val msg = obj.optString("message").ifEmpty { "请求失败 code:${obj.optInt("code")}" }
        return Result.failure(IllegalStateException(msg))
    }
    for (key in keys) {
        obj.optJSONArray(key)?.let { return Result.success(it) }
    }
    return Result.failure(IllegalStateException("invalid payload"))
}

class ScoreRepository(
    private val store: LocalJsonStore,
    private val songs: SongRepository,
    private val prefs: AppPreferences,
    private val usagiApi: ScoreSourceApi = HttpUsagiScoreApi(),
    private val lxnsApi: ScoreSourceApi = HttpLxnsScoreApi(),
    private val fishApi: ScoreSourceApi = HttpDivingFishScoreApi(),
    private val now: () -> Long = { System.currentTimeMillis() },
    private val lxnsOAuthApi: ScoreSourceApi = HttpLxnsScoreApi(oauth = true)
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

    fun scoresForSong(songId: Int): List<Score> =
        current().list.values.filter { it.id == songId }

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
        ScoreSource.LXNS -> fetchLxns(credential)
        ScoreSource.DIVINGFISH -> fetchDivingFish(credential)
        ScoreSource.EMPTY -> Result.failure(IllegalArgumentException("empty source"))
    }

    suspend fun fetchUsagi(uuid: String): Result<Int> = fetchInto(ScoreSource.USAGI, usagiApi, uuid)

    suspend fun fetchLxns(token: String): Result<Int> = fetchInto(ScoreSource.LXNS, lxnsApi, token)

    suspend fun fetchLxnsOAuth(accessToken: String): Result<Int> = fetchInto(ScoreSource.LXNS, lxnsOAuthApi, accessToken)

    suspend fun fetchDivingFish(token: String): Result<Int> = fetchInto(ScoreSource.DIVINGFISH, fishApi, token)

    private suspend fun fetchInto(source: ScoreSource, api: ScoreSourceApi, credential: String): Result<Int> =
        withContext(Dispatchers.IO) {
            val arr = api.fetchScores(credential).getOrElse { return@withContext Result.failure(it) }
            val converted = convertAny(arr, songs.getAllSongs().associateBy { it.id })
            buckets[source] = ScoreBucket(
                list = converted,
                updateTime = formatDate(Date(now())),
                version = CURRENT_SCORE_VERSION
            )
            if (selected == ScoreSource.EMPTY) selected = source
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
        fun convertAny(arr: JSONArray, songMap: Map<Int, Song>): Map<String, Score> {
            val out = LinkedHashMap<String, Score>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val rawId = if (item.has("song_id")) item.optInt("song_id") else item.optInt("id")
                val type = toLxnsType(item.optString("type"), item.optString("level_label"))
                val song = songMap[toLxnsStyleId(rawId)] ?: songMap[rawId] ?: continue
                val score = toUniverseScore(item, song)
                val keyId = if (score.type == "utage") rawId else toLxnsStyleId(rawId)
                out[scoreUniId(keyId, score.type, score.levelIndex)] = score
            }
            return out
        }

        fun convertUsagi(arr: JSONArray, songMap: Map<Int, Song>): Map<String, Score> = convertAny(arr, songMap)

        fun usagiToScore(item: JSONObject, song: Song): Score = toUniverseScore(item, song)

        fun toUniverseScore(item: JSONObject, song: Song): Score {
            val rawId = if (item.has("song_id")) item.optInt("song_id") else item.optInt("id")
            val type = toLxnsType(item.optString("type"), item.optString("level_label"))
            val levelIndex = item.optInt("level_index")
            val diff = song.difficulty(type, levelIndex)
            val playCount = if (item.has("play_count") && !item.isNull("play_count")) item.optInt("play_count") else null
            return Score(
                id = toLxnsStyleId(rawId),
                songName = item.optString("title").ifEmpty { item.optString("song_name").ifEmpty { song.title } },
                achievements = item.optDouble("achievements", 0.0),
                fc = fcFs(item, "fc", USAGI_FC),
                fs = fcFs(item, "fs", USAGI_FS),
                level = item.optString("level").ifEmpty { diff?.level ?: "0" },
                levelIndex = levelIndex,
                levelValue = when {
                    item.has("ds") && !item.isNull("ds") -> item.optDouble("ds")
                    item.has("level_value") && !item.isNull("level_value") -> item.optDouble("level_value")
                    else -> diff?.levelValue ?: 0.0
                },
                rateType = rateType(item),
                dxScore = if (item.has("dxScore")) item.optInt("dxScore") else item.optInt("dx_score"),
                dxRating = if (item.has("ra")) item.optInt("ra") else item.optInt("dx_rating"),
                type = type.ifEmpty { "dx" },
                isPlayed = item.playedFlag(),
                playCount = playCount,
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

        private fun rateType(item: JSONObject): String {
            if (item.has("rate") && !item.isNull("rate")) {
                val raw = item.opt("rate")
                if (raw is Number) return USAGI_RATE.getOrNull(raw.toInt()) ?: "d"
                val text = raw?.toString().orEmpty()
                if (text.isNotEmpty()) return text
            }
            return item.optString("rate_type").ifEmpty { "d" }
        }

        private fun fcFs(item: JSONObject, key: String, table: Array<String>): String? {
            if (!item.has(key) || item.isNull(key)) return null
            val raw = item.opt(key) ?: return null
            if (raw is Number) return table.getOrNull(raw.toInt())
            return raw.toString().ifEmpty { null }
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
