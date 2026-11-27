package com.day.songcollection.preview

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

data class PreviewCacheUsage(val fileCount: Int, val bytes: Long)

internal object PreviewCache {
    private val mutex = Mutex()

    suspend fun <T> withDirectory(cacheDir: File, action: suspend (File) -> T): T =
        withContext(Dispatchers.IO) {
            mutex.withLock { action(File(cacheDir, "maimai-preview")) }
        }

    suspend fun usage(cacheDir: File): PreviewCacheUsage = withDirectory(cacheDir) { it.usage() }

    suspend fun clear(cacheDir: File): Boolean = withDirectory(cacheDir) { it.deleteRecursively() }

    private fun File.usage(): PreviewCacheUsage {
        var count = 0
        var bytes = 0L
        walkTopDown().filter { it.isFile }.forEach {
            count++
            bytes += it.length()
        }
        return PreviewCacheUsage(count, bytes)
    }
}
