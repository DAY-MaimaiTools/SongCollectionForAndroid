package com.day.songcollection.data

import android.util.Log
import com.day.songcollection.model.TagIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class DxRatingTagRepository(private val store: LocalJsonStore, loadBundled: () -> TagIndex) {
    private data class Snapshot(val index: TagIndex, val etag: String?)

    private var snapshot = try {
        store.readObjectOrNull(CACHE_FILE)?.let { cached ->
            val etag = cached.optString("etag").ifBlank { null }
                ?.takeIf { cached.optInt("schemaVersion") == CACHE_SCHEMA_VERSION }
            Snapshot(parse(cached.getJSONObject("data")), etag)
        }
    } catch (error: Exception) {
        Log.w(LOG_TAG, "Could not read cached tags", error)
        null
    }
    private val _index = MutableStateFlow(snapshot?.index ?: loadBundled())
    val index = _index.asStateFlow()
    private val refreshMutex = Mutex()

    /** Returns true when a new snapshot was saved, false on HTTP 304. */
    suspend fun refresh(): Result<Boolean> = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            try {
                Result.success(download())
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(LOG_TAG, "Could not refresh tags", error)
                Result.failure(error)
            }
        }
    }

    private fun download(): Boolean {
        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Accept", "application/json")
            snapshot?.etag?.let { connection.setRequestProperty("If-None-Match", it) }
            when (val status = connection.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> {
                    check(snapshot?.etag != null) { "Received 304 without a cached ETag" }
                    return false
                }
                HttpURLConnection.HTTP_OK -> Unit
                else -> error("DXRating HTTP $status")
            }
            val payload = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
            val data = project(payload)
            val next = Snapshot(parse(data), connection.getHeaderField("ETag")?.takeIf { it.isNotBlank() })
            val cache = JSONObject().put("schemaVersion", CACHE_SCHEMA_VERSION).put("data", data)
            next.etag?.let { cache.put("etag", it) }
            store.write(CACHE_FILE, cache.toString())
            snapshot = next
            _index.value = next.index
            return true
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(data: JSONObject): TagIndex {
        require(data.getJSONArray("songs").length() > 0) { "Missing DXRating songs" }
        return AssetDataManager.parseTagSnapshot(data)
    }

    private fun project(payload: JSONObject): JSONObject = JSONObject()
        .put("songs", payload.getJSONArray("songs").project { song ->
            song.fields("id", "title").put("sheets", song.getJSONArray("sheets").project { sheet ->
                sheet.fields("id", "internalId", "type", "difficulty", "multiverInternalLevelValue")
            })
        })
        .put("tagGroups", payload.getJSONArray("tagGroups").project { it.fields("id", "localized_name", "color") })
        .put("tags", payload.getJSONArray("tags").project {
            it.fields("id", "localized_name", "localized_description", "group_id")
        })
        .put("tagSongs", payload.getJSONArray("tagSongs").project {
            it.fields("song_id", "sheet_id", "sheet_type", "sheet_difficulty", "tag_id")
        })

    private fun JSONArray.project(transform: (JSONObject) -> JSONObject): JSONArray = JSONArray().also { result ->
        objects().forEach { result.put(transform(it)) }
    }

    private fun JSONObject.fields(vararg names: String): JSONObject = JSONObject().also { result ->
        names.forEach { name -> if (has(name)) result.put(name, get(name)) }
    }

    private companion object {
        const val ENDPOINT = "https://miruku.dxrating.net/api/v1/dxdata"
        const val CACHE_FILE = "dxrating-tags.json"
        const val CACHE_SCHEMA_VERSION = 2
        const val LOG_TAG = "DxRatingTags"
    }
}
