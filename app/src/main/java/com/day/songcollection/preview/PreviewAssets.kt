package com.day.songcollection.preview

import android.content.Context
import com.day.songcollection.BuildConfig
import com.day.songcollection.model.ChartType
import com.day.songcollection.model.Difficulty
import kotlinx.coroutines.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal data class PreviewAssets(val notes: List<PreviewNote>, val lines: List<Simai.Line>, val music: File, val geometry: SlideGeometry, val events: List<SoundEvent>, val sensor: android.graphics.Bitmap)

internal suspend fun loadPreview(context: Context, id: String, type: ChartType, difficulty: Difficulty): PreviewAssets =
    PreviewCache.withDirectory(context.cacheDir) { cache ->
        val song = id.toIntOrNull()?.takeIf { it > 0 } ?: error("无效的歌曲 ID")
        val chart = if (type == ChartType.DX && song < 10000) song + 10000 else song
        check(cache.isDirectory || cache.mkdirs()) { "无法创建谱面预览缓存" }
        coroutineScope {
            val chartFile = async { cache.asset("chart", "$chart.txt") }
            val audioFile = async { cache.asset("music", "${chart % 10000}.mp3") }
            val file = chartFile.await()
            val parsed = Simai.parseChart(file.readText(), if (type == ChartType.UTAGE) null else difficulty.ordinal + 2)
            val geometry = SlideGeometry.load(context)
            parsed.notes.forEach { n -> n.tracks.forEach { track -> track.legs.forEach(geometry::bars) } }
            val sensor = context.resources.openRawResource(com.day.songcollection.R.raw.preview_sensor).use { android.graphics.BitmapFactory.decodeStream(it) }
            PreviewAssets(parsed.notes, parsed.lines, audioFile.await(), geometry, soundEvents(parsed.notes), sensor)
        }
    }

private suspend fun File.asset(kind: String, name: String): File {
    val file = File(this, name)
    if (file.length() > 0) return file
    val url = URL("${BuildConfig.MAIMAI_PREVIEW_ASSET_BASE_URL.trimEnd('/')}/$kind/$name")
    val connection = url.openConnection() as HttpURLConnection
    val temp = File.createTempFile(name, ".part", this)
    try {
        connection.connectTimeout = 12000; connection.readTimeout = 15000
        val label = if (kind == "chart") "谱面" else "音频"
        check(connection.responseCode == 200) { "$label 下载失败（HTTP ${connection.responseCode}）" }
        val size = connection.inputStream.use { input -> temp.outputStream().use { output ->
            val buffer = ByteArray(32768); var total = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buffer); if (n < 0) break
                output.write(buffer, 0, n); total += n
            }; total
        } }
        check(size > 0 && (connection.contentLengthLong < 0 || size == connection.contentLengthLong)) { "$label 下载不完整" }
        currentCoroutineContext().ensureActive()
        check(temp.renameTo(file) || file.length() > 0) { "无法保存$label" }
        return file
    } finally { connection.disconnect(); temp.delete() }
}
