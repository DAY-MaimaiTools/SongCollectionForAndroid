package com.day.songcollection.data

import com.day.songcollection.data.model.Collection
import com.day.songcollection.data.model.MAX_COLLECTION_LABEL_LENGTH
import org.json.JSONArray
import org.json.JSONObject

private const val COLLECTIONS_FILE = "collections.json"
private const val MESSAGES_FILE = "score_messages.json"

class CollectionRepository(
    private val store: LocalJsonStore
) {
    private val collections = mutableListOf<Collection>()
    private val messages = mutableMapOf<String, String>()

    fun ensureLoaded() {
        collections.clear()
        val arr = store.readArrayOrNull(COLLECTIONS_FILE)
        if (arr == null) {
            collections.addAll(defaultCollections())
            persistCollections()
        } else {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                collections.add(
                    Collection(
                        label = obj.optString("label"),
                        list = obj.optJSONArray("list").toStringSet(),
                        icon = obj.optString("icon").ifEmpty { "📑" }
                    )
                )
            }
        }
        messages.clear()
        val msgObj = store.readObjectOrNull(MESSAGES_FILE)
        if (msgObj == null) {
            persistMessages()
        } else {
            val keys = msgObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val entry = msgObj.optJSONObject(key)
                val text = entry?.optString("message") ?: continue
                messages[key] = text
            }
        }
    }

    fun getCollections(): List<Collection> =
        collections.map { Collection(it.label, it.list.toMutableSet(), it.icon) }

    fun getCollection(label: String): Collection? =
        collections.find { it.label == label }?.let { Collection(it.label, it.list.toMutableSet(), it.icon) }

    fun createCollection(label: String, icon: String = "📑"): Result<Unit> {
        val error = validateLabel(label, ignoreIndex = -1) ?: run {
            collections.add(Collection(label, mutableSetOf(), icon.ifEmpty { "📑" }))
            persistCollections()
            return Result.success(Unit)
        }
        return Result.failure(IllegalArgumentException(error))
    }

    fun renameCollection(index: Int, label: String, icon: String? = null): Result<Unit> {
        if (index !in collections.indices) return Result.failure(IllegalArgumentException("合集不存在"))
        val error = validateLabel(label, ignoreIndex = index)
        if (error != null) return Result.failure(IllegalArgumentException(error))
        val old = collections[index]
        collections[index] = Collection(label, old.list, icon?.ifEmpty { old.icon } ?: old.icon)
        persistCollections()
        return Result.success(Unit)
    }

    fun replaceList(label: String, ids: Iterable<String>): Boolean {
        val coll = collections.find { it.label == label } ?: return false
        coll.list.clear()
        coll.list.addAll(ids.filter { it.isNotEmpty() })
        persistCollections()
        return true
    }

    fun deleteCollection(index: Int): Result<Unit> {
        if (index !in collections.indices) return Result.failure(IllegalArgumentException("合集不存在"))
        collections.removeAt(index)
        persistCollections()
        return Result.success(Unit)
    }

    fun addScore(collection: String, scoreId: String): Boolean {
        if (scoreId.isEmpty()) return false
        val coll = collections.find { it.label == collection } ?: return false
        val added = coll.list.add(scoreId)
        if (added) persistCollections()
        return added
    }

    fun removeScore(collection: String, scoreId: String): Boolean {
        val coll = collections.find { it.label == collection } ?: return false
        val removed = coll.list.remove(scoreId)
        if (removed) persistCollections()
        return removed
    }

    fun getScoreMessage(scoreId: String): String? = messages[scoreId]

    fun setScoreMessage(scoreId: String, message: String) {
        if (message.isEmpty()) messages.remove(scoreId) else messages[scoreId] = message
        persistMessages()
    }

    private fun validateLabel(label: String, ignoreIndex: Int): String? {
        if (label.length >= MAX_COLLECTION_LABEL_LENGTH) return "合集名字过长"
        val dup = collections.withIndex().any { (i, c) -> i != ignoreIndex && c.label == label }
        return if (dup) "该合集已存在" else null
    }

    private fun persistCollections() {
        val arr = JSONArray()
        for (c in collections) {
            val ids = JSONArray()
            c.list.forEach { ids.put(it) }
            arr.put(JSONObject().put("label", c.label).put("list", ids).put("icon", c.icon))
        }
        store.write(COLLECTIONS_FILE, arr.toString())
    }

    private fun persistMessages() {
        val obj = JSONObject()
        for ((id, text) in messages) {
            obj.put(id, JSONObject().put("message", text))
        }
        store.write(MESSAGES_FILE, obj.toString())
    }

    private fun defaultCollections() = listOf(
        Collection("13分数列表", mutableSetOf()),
        Collection("14分数列表", mutableSetOf())
    )

    private fun JSONArray?.toStringSet(): MutableSet<String> {
        if (this == null) return mutableSetOf()
        return (0 until length()).map { optString(it) }.filter { it.isNotEmpty() }.toMutableSet()
    }
}
