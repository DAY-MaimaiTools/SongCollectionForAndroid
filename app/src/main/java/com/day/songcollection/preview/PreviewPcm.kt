package com.day.songcollection.preview

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.*
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** One sequential writer, with sample-accurate random reads from the published prefix. */
internal class PreviewPcm(
    file: File, val rate: Int, val channels: Int, val estimatedFrames: Long,
) : Closeable {
    private val reader = RandomAccessFile(file, "r")
    private val gate = Object()
    private var available = 0L
    private var finished = false
    private var closed = false
    val decoded = CompletableDeferred<Long>()
    val frames get() = synchronized(gate) { if (finished) available else maxOf(estimatedFrames, available) }
    val stride = channels * Short.SIZE_BYTES

    fun publish(frames: Long, complete: Boolean = false) = synchronized(gate) {
        available = frames
        finished = complete
        if (complete) decoded.complete(frames)
        gate.notifyAll()
    }

    /** Short reads mean real EOF. An unpublished segment must never be mixed as silence. */
    fun read(first: Long, count: Int, buffer: ByteArray, offset: Int): Int = synchronized(gate) {
        while (!closed && !finished && first + count > available) gate.wait()
        if (closed) throw IOException("预览音频已关闭")
        val n = (available - first).coerceIn(0, count.toLong()).toInt()
        if (n > 0) {
            reader.seek(first * stride)
            reader.readFully(buffer, offset, n * stride)
        }
        n
    }

    override fun close() = synchronized(gate) {
        if (!closed) {
            closed = true
            gate.notifyAll()
            reader.close()
        }
    }

    companion object {
        suspend fun useMusic(cacheDir: File, music: File, use: suspend (PreviewPcm) -> Unit) = coroutineScope {
            val ready = CompletableDeferred<PreviewPcm>()
            val worker = launch(Dispatchers.IO) {
                var pcm: PreviewPcm? = null
                try {
                    PreviewCache.withDirectory(cacheDir) { dir ->
                        check(dir.isDirectory || dir.mkdirs()) { "无法创建谱面预览缓存" }
                        val prefix = "pcm1-${music.nameWithoutExtension}-${music.length()}-${music.lastModified()}-"
                        val cached = dir.listFiles().orEmpty().filter { it.extension == "pcm" && it.name.startsWith("pcm1-") }
                        val existing = cached.firstNotNullOfOrNull { openCached(it, prefix) }
                        if (existing != null) {
                            pcm = existing
                            ready.complete(existing)
                        } else {
                            val temp = File.createTempFile("music-pcm-", ".part", dir)
                            try {
                                temp.outputStream().channel.use { output ->
                                    decodeMusic(music, output, onFormat = { rate, channels, durationUs ->
                                        PreviewPcm(temp, rate, channels, durationUs * rate / 1_000_000).also { pcm = it }
                                    }, onChunk = { source, frames, complete ->
                                        source.publish(frames, complete)
                                        // A WAV needs a stable size. Files without duration metadata use exact EOF.
                                        if (source.estimatedFrames > 0 || complete) ready.complete(source)
                                    })
                                }
                                currentCoroutineContext().ensureActive()
                                val source = checkNotNull(pcm)
                                val dest = File(dir, "$prefix${source.rate}-${source.channels}-${temp.length()}.pcm")
                                check(temp.renameTo(dest)) { "无法保存解码音频" }
                                cached.filter { it != dest }.forEach { it.delete() }
                            } finally { temp.delete() }
                        }
                    }
                    // The cache lock only covers building/publishing the file. The open descriptor
                    // remains readable if another preview replaces it or the user clears the cache.
                    awaitCancellation()
                } finally { pcm?.close() }
            }
            try { use(ready.await()) } finally { worker.cancel() }
        }

        private fun openCached(file: File, prefix: String): PreviewPcm? {
            if (!file.name.startsWith(prefix)) return null
            val fields = file.nameWithoutExtension.removePrefix(prefix).split('-')
            val rate = fields.getOrNull(0)?.toIntOrNull() ?: return null
            val channels = fields.getOrNull(1)?.toIntOrNull() ?: return null
            val bytes = file.length()
            if (rate <= 0 || channels !in 1..2 || bytes <= 0 || bytes != fields.getOrNull(2)?.toLongOrNull()) return null
            val frames = bytes / (2 * channels)
            return PreviewPcm(file, rate, channels, frames).apply { publish(frames, complete = true) }
        }
    }
}

private suspend fun decodeMusic(
    file: File, output: FileChannel, onFormat: (Int, Int, Long) -> PreviewPcm,
    onChunk: (PreviewPcm, Long, Boolean) -> Unit,
) {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(file.absolutePath)
        val index = (0 until extractor.trackCount).first { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
        extractor.selectTrack(index)
        val input = extractor.getTrackFormat(index)
        val durationUs = input.getLong(MediaFormat.KEY_DURATION, 0L).coerceAtLeast(0L)
        input.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
        val codec = MediaCodec.createDecoderByType(input.getString(MediaFormat.KEY_MIME)!!)
        try {
            codec.configure(input, null, null, 0)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var source: PreviewPcm? = null
            var chunk: ByteBuffer? = null
            var frames = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                while (!inputDone) {
                    val slot = codec.dequeueInputBuffer(0)
                    if (slot < 0) break
                    val size = extractor.readSampleData(codec.getInputBuffer(slot)!!, 0)
                    inputDone = size < 0
                    codec.queueInputBuffer(slot, 0, maxOf(size, 0), if (inputDone) 0 else extractor.sampleTime,
                        if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                    if (!inputDone) extractor.advance()
                }
                val slot = codec.dequeueOutputBuffer(info, 5_000)
                if (slot < 0) continue
                val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                if (info.size > 0) {
                    val pcm = source ?: codec.outputFormat.let { format ->
                        val rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        require(rate > 0 && channels in 1..2 && format.getInteger(MediaFormat.KEY_PCM_ENCODING,
                            AudioFormat.ENCODING_PCM_16BIT) == AudioFormat.ENCODING_PCM_16BIT) { "不支持的预览音频格式" }
                        onFormat(rate, channels, durationUs).also {
                            source = it
                            chunk = ByteBuffer.allocateDirect(maxOf(1, rate / 4) * it.stride)
                        }
                    }
                    val batch = checkNotNull(chunk)
                    val data = codec.getOutputBuffer(slot)!!
                    data.position(info.offset)
                    val end = info.offset + info.size
                    while (data.position() < end) {
                        data.limit(minOf(end, data.position() + batch.remaining()))
                        batch.put(data)
                        if (!batch.hasRemaining()) {
                            batch.flip()
                            while (batch.hasRemaining()) output.write(batch)
                            frames += batch.limit() / pcm.stride
                            batch.clear()
                            onChunk(pcm, frames, false)
                        }
                    }
                }
                codec.releaseOutputBuffer(slot, false)
                if (eos) {
                    val pcm = checkNotNull(source) { "预览音频为空" }
                    val batch = checkNotNull(chunk)
                    batch.flip()
                    require(batch.remaining() % pcm.stride == 0)
                    frames += batch.remaining() / pcm.stride
                    while (batch.hasRemaining()) output.write(batch)
                    onChunk(pcm, frames, true)
                    return
                }
            }
        } finally { codec.release() }
    } finally { extractor.release() }
}
