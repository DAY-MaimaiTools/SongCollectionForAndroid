package com.day.songcollection.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class LocalJsonStore(private val dir: File) {

    init {
        dir.mkdirs()
    }

    fun read(name: String): String? {
        val file = File(dir, name)
        if (!file.exists()) return null
        return file.readText(Charsets.UTF_8)
    }

    fun exists(name: String): Boolean = File(dir, name).exists()

    fun write(name: String, content: String) {
        dir.mkdirs()
        val target = File(dir, name)
        val tmp = File(dir, "$name.tmp")
        tmp.outputStream().use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
            out.fd.sync()
        }
        try {
            Files.move(
                tmp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: Exception) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun readObjectOrNull(name: String): JSONObject? {
        val raw = read(name) ?: return null
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun readArrayOrNull(name: String): JSONArray? {
        val raw = read(name) ?: return null
        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            null
        }
    }
}
