package com.day.songcollection.data

import com.day.songcollection.data.model.Collection
import com.day.songcollection.data.model.MAX_COLLECTION_LABEL_LENGTH
import com.day.songcollection.model.CollectionImportFilter
import com.day.songcollection.model.ConstantRange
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
        } else {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                collections.add(
                    Collection(
                        label = obj.optString("label"),
                        list = obj.optJSONArray("list").toStringSet(),
                        isSystem = obj.optBoolean("isSystem") || defaultCollections().any { it.label == obj.optString("label") },
                        systemInitialized = obj.optBoolean("systemInitialized"),
                        importFilter = obj.optJSONObject("importFilter")?.let { filter ->
                            val diffs = filter.optJSONArray("difficulties") ?: JSONArray()
                            val ranges = filter.optJSONArray("ranges") ?: JSONArray()
                            CollectionImportFilter(
                                (0 until diffs.length()).map { diffs.getInt(it) }.toSet(),
                                (0 until ranges.length()).map { index ->
                                    val range = ranges.getJSONObject(index)
                                    ConstantRange(range.getDouble("min"), range.getDouble("max"))
                                }
                            )
                        } ?: defaultCollections().find { it.label == obj.optString("label") }?.importFilter
                    )
                )
            }
            defaultCollections().forEach { default ->
                if (collections.none { it.label == default.label }) collections.add(default)
            }
        }
        val defaultOrder = defaultCollections().map { it.label }
        val systemByName = collections.filter { it.isSystem }.associateBy { it.label }
        val customCollections = collections.filterNot { it.isSystem }
        collections.clear()
        collections.addAll(defaultOrder.mapNotNull(systemByName::get))
        collections.addAll(customCollections)
        persistCollections()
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
        collections.map { it.copy(list = it.list.toMutableSet()) }

    fun getCollection(label: String): Collection? =
        collections.find { it.label == label }?.let { it.copy(list = it.list.toMutableSet()) }

    fun createCollection(label: String): Result<Unit> {
        val error = validateLabel(label, ignoreIndex = -1) ?: run {
            collections.add(Collection(label, mutableSetOf()))
            persistCollections()
            return Result.success(Unit)
        }
        return Result.failure(IllegalArgumentException(error))
    }

    fun renameCollection(index: Int, label: String): Result<Unit> {
        if (index !in collections.indices) return Result.failure(IllegalArgumentException("合集不存在"))
        if (collections[index].isSystem) return Result.failure(IllegalArgumentException("系统内置合集不能重命名"))
        val error = validateLabel(label, ignoreIndex = index)
        if (error != null) return Result.failure(IllegalArgumentException(error))
        val old = collections[index]
        collections[index] = old.copy(label = label)
        persistCollections()
        return Result.success(Unit)
    }

    fun replaceList(label: String, ids: Iterable<String>, filter: CollectionImportFilter): Boolean {
        val index = collections.indexOfFirst { it.label == label }
        if (index < 0) return false
        val coll = collections[index]
        coll.list.clear()
        coll.list.addAll(ids.filter { it.isNotEmpty() })
        collections[index] = coll.copy(importFilter = filter)
        persistCollections()
        return true
    }

    fun deleteCollection(index: Int): Result<Unit> {
        if (index !in collections.indices) return Result.failure(IllegalArgumentException("合集不存在"))
        if (collections[index].isSystem) return Result.failure(IllegalArgumentException("系统内置合集不能删除"))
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

    fun appendMatches(label: String, ids: Iterable<String>): Int? {
        val coll = collections.find { it.label == label } ?: return null
        val before = coll.list.size
        coll.list.addAll(ids.filter { it.isNotEmpty() })
        val added = coll.list.size - before
        if (added > 0) persistCollections()
        return added
    }

    fun initializeSystemCollection(label: String, ids: Iterable<String>): Boolean {
        val index = collections.indexOfFirst { it.label == label && it.isSystem }
        if (index < 0 || collections[index].systemInitialized) return false
        val collection = collections[index]
        collection.list.addAll(ids.filter { it.isNotEmpty() })
        collections[index] = collection.copy(systemInitialized = true)
        persistCollections()
        return true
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
        if (label.isBlank()) return "合集名称不能为空"
        if (label.length >= MAX_COLLECTION_LABEL_LENGTH) return "合集名字过长"
        val dup = collections.withIndex().any { (i, c) -> i != ignoreIndex && c.label == label }
        return if (dup) "该合集已存在" else null
    }

    private fun persistCollections() {
        val arr = JSONArray()
        for (c in collections) {
            val ids = JSONArray()
            c.list.forEach { ids.put(it) }
            val obj = JSONObject().put("label", c.label).put("list", ids)
                .put("isSystem", c.isSystem).put("systemInitialized", c.systemInitialized)
            c.importFilter?.let { filter ->
                obj.put("importFilter", JSONObject()
                    .put("difficulties", JSONArray(filter.difficulties.toList()))
                    .put("ranges", JSONArray().apply {
                        filter.ranges.forEach { put(JSONObject().put("min", it.min).put("max", it.max)) }
                    }))
            }
            arr.put(obj)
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
        Collection("13分数列表", mutableSetOf(), isSystem = true,
            importFilter = CollectionImportFilter(setOf(3, 4), listOf(ConstantRange(13.0, 13.9)))),
        Collection("13+分数列表", mutableSetOf(), isSystem = true,
            importFilter = CollectionImportFilter(setOf(3, 4), listOf(ConstantRange(13.6, 13.9)))),
        Collection("14分数列表", mutableSetOf(), isSystem = true,
            importFilter = CollectionImportFilter(setOf(3, 4), listOf(ConstantRange(14.0, 14.5)))),
        Collection("14+分数列表", mutableSetOf(), isSystem = true,
            importFilter = CollectionImportFilter(setOf(3, 4), listOf(ConstantRange(14.6, 14.9))))
    )

    private fun JSONArray?.toStringSet(): MutableSet<String> {
        if (this == null) return mutableSetOf()
        return (0 until length()).map { optString(it) }.filter { it.isNotEmpty() }.toMutableSet()
    }
}
