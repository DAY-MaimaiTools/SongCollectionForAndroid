package com.day.songcollection.data

import com.day.songcollection.BuildConfig
import com.day.songcollection.data.model.CURRENT_SONG_VERSION
import com.day.songcollection.data.model.DEFAULT_SONG_UPDATE_TIME
import com.day.songcollection.data.model.Song
import com.day.songcollection.data.model.SongDataFile
import com.day.songcollection.data.model.SongDifficulties
import com.day.songcollection.data.model.SongDifficulty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SONGS_FILE = "songs.json"
private const val UPDATE_INTERVAL_MS = 1000L * 3600 * 24 * 7

data class SongCatalogInfo(val updateTime: String, val count: Int)

data class SongCatalogUpdate(val changed: Boolean, val count: Int, val countDelta: Int = 0)

fun interface SongApi {
    fun fetchSongs(): Result<JSONObject>
}

class HttpSongApi(
    baseUrl: String = BuildConfig.USAGI_API_BASE_URL,
    developerToken: String = BuildConfig.USAGI_DEV_TOKEN,
    private val client: UsagiApiClient = UsagiApiClient(baseUrl, developerToken)
) : SongApi {
    override fun fetchSongs(): Result<JSONObject> {
        return client.getArray("maimai/songs", mapOf("page_size" to "2000")).mapCatching { songs ->
            check(songs.length() > 0) { "invalid song payload: empty catalog" }
            JSONObject()
                .put("list", UsagiSongProcessor.process(songs))
        }
    }
}

class SongRepository(
    private val store: LocalJsonStore,
    private val defaultJson: () -> String,
    private val prefs: AppPreferences,
    private val api: SongApi = HttpSongApi(),
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    @Volatile
    private var data: SongDataFile = SongDataFile(emptyMap(), DEFAULT_SONG_UPDATE_TIME, CURRENT_SONG_VERSION)
    private val updateMutex = Mutex()

    val version: Int get() = data.version
    val catalogInfo: SongCatalogInfo get() = data.let { SongCatalogInfo(it.updateTime, it.list.size) }

    fun ensureLoaded() {
        val parsed = store.readObjectOrNull(SONGS_FILE)
        if (parsed != null && parsed.has("list")) {
            data = parseFile(parsed)
            return
        }
        if (store.exists(SONGS_FILE) && parsed == null) {
            data = seedFromAssets(write = false)
            return
        }
        data = seedFromAssets(write = true)
    }

    fun getSong(id: Int): Song? = data.list[id]

    fun getAllSongs(): List<Song> = data.order.mapNotNull { data.list[it] }

    fun getSongByScoreId(scoreId: String): Song? {
        val parts = parseScoreId(scoreId) ?: return null
        if (parts.type == "utage") {
            for (song in data.list.values) {
                if (song.difficulties.utage.any { it.diffId == parts.id }) return song
            }
            return getSong(toLxnsStyleId(parts.id))
        }
        return getSong(parts.id) ?: getSong(toLxnsStyleId(parts.id))
    }

    fun getDifficulty(scoreId: String): SongDifficulty? {
        val parts = scoreId.split("_")
        if (parts.size < 3) return null
        val type = parts[parts.size - 2]
        val levelIndex = parts.last().toIntOrNull() ?: return null
        val key = parts.dropLast(2).joinToString("_")
        if (type == "utage") {
            val diffId = key.toIntOrNull()
            for (song in data.list.values) {
                val hit = song.difficulties.utage.find { d ->
                    d.diffId == diffId || d.diffId?.toString() == key
                }
                if (hit != null) return hit
            }
            return null
        }
        val song = key.toIntOrNull()?.let { data.list[it] } ?: return null
        val list = when (type) {
            "standard" -> song.difficulties.standard
            "dx" -> song.difficulties.dx
            else -> return null
        }
        return list.find { it.levelIndex == levelIndex }
    }

    fun checkSongUpdate(): Boolean {
        if (data.version != CURRENT_SONG_VERSION) return true
        return now() - prefs.lastSongUpdate >= UPDATE_INTERVAL_MS
    }

    suspend fun updateSongFromApi(): Result<SongCatalogUpdate> = withContext(Dispatchers.IO) {
        updateMutex.withLock {
            try {
                val payload = api.fetchSongs().getOrThrow()
                val previous = data
                val checkedAt = now()
                val wrapped = JSONObject()
                    .put("list", payload.getJSONObject("list"))
                    .put("update_time", formatDate(Date(checkedAt)))
                    .put("version", CURRENT_SONG_VERSION)
                val updated = parseFile(wrapped)
                check(updated.list.isNotEmpty()) { "invalid song payload: empty catalog" }
                val changed = updated.list != previous.list
                if (changed || previous.version != CURRENT_SONG_VERSION) {
                    if (!changed) wrapped.put("update_time", previous.updateTime)
                    store.write(SONGS_FILE, wrapped.toString())
                    data = if (changed) updated else previous.copy(version = CURRENT_SONG_VERSION)
                }
                prefs.setLastSongUpdate(checkedAt)
                Result.success(SongCatalogUpdate(changed, updated.list.size, updated.list.size - previous.list.size))
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(e)
            }
        }
    }

    private fun seedFromAssets(write: Boolean): SongDataFile {
        val raw = JSONObject(defaultJson())
        val file = if (raw.has("list") && raw.has("version")) {
            raw
        } else {
            JSONObject()
                .put("list", raw)
                .put("update_time", DEFAULT_SONG_UPDATE_TIME)
                .put("version", CURRENT_SONG_VERSION)
        }
        if (write) store.write(SONGS_FILE, file.toString())
        return parseFile(file)
    }

    companion object {
        fun parseFile(obj: JSONObject): SongDataFile {
            val listObj = obj.getJSONObject("list")
            val map = LinkedHashMap<Int, Song>()
            val keys = listObj.keys().asSequence().toList()
            for (key in keys) {
                val songObj = listObj.optJSONObject(key) ?: continue
                val song = parseSong(songObj) ?: continue
                map[song.id] = song
            }
            return SongDataFile(
                list = map,
                updateTime = obj.optString("update_time", DEFAULT_SONG_UPDATE_TIME),
                version = obj.optInt("version", CURRENT_SONG_VERSION),
                order = map.keys.toList()
            )
        }

        fun parseSong(obj: JSONObject): Song? {
            val id = obj.optInt("id", Int.MIN_VALUE)
            if (id == Int.MIN_VALUE) return null
            val diffs = obj.optJSONObject("difficulties")
            return Song(
                id = id,
                title = obj.optString("title"),
                artist = obj.optString("artist"),
                genre = obj.optString("genre"),
                bpm = obj.optInt("bpm"),
                map = obj.optNullableString("map"),
                version = obj.optString("version"),
                rights = obj.optNullableString("rights"),
                aliases = obj.optStringList("aliases"),
                disabled = obj.optBoolean("disabled", false),
                difficulties = SongDifficulties(
                    standard = diffs.parseDiffs("standard"),
                    dx = diffs.parseDiffs("dx"),
                    utage = diffs.parseDiffs("utage", utage = true)
                )
            )
        }

        private fun JSONObject?.parseDiffs(key: String, utage: Boolean = false): List<SongDifficulty> {
            val arr = this?.optJSONArray(key) ?: return emptyList()
            val out = ArrayList<SongDifficulty>(arr.length())
            for (i in 0 until arr.length()) {
                val d = arr.optJSONObject(i) ?: continue
                out.add(
                    SongDifficulty(
                        type = d.optString("type", key),
                        level = d.optString("level"),
                        levelValue = d.optDouble("level_value", 0.0),
                        levelIndex = d.optInt("level_index", if (utage) -1 else i),
                        noteDesigner = d.optString("note_designer"),
                        version = d.optInt("version"),
                        tapNum = d.optInt("tap_num"),
                        holdNum = d.optInt("hold_num"),
                        slideNum = d.optInt("slide_num"),
                        touchNum = d.optInt("touch_num"),
                        breakNum = d.optInt("break_num"),
                        description = if (utage) d.optString("description") else null,
                        isBuddy = utage && d.optBoolean("is_buddy", false),
                        kanji = if (utage) d.optNullableString("kanji") else null,
                        diffId = if (utage) d.optInt("diff_id") else null
                    )
                )
            }
            return out
        }

        private fun JSONObject.optStringList(key: String): List<String> {
            val arr = optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotEmpty() }
        }

        private fun JSONObject.optNullableString(key: String): String? {
            if (!has(key) || isNull(key)) return null
            val value = optString(key)
            return value.ifEmpty { null }
        }

        private fun formatDate(date: Date): String =
            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA).format(date)
    }
}
