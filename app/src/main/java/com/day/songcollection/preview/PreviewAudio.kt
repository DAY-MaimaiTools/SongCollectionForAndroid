package com.day.songcollection.preview

import android.content.Context
import android.media.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** Seekable PCM WAV. The player decodes one timeline, so BGM and cues share its output latency. */
internal class PreviewAudio private constructor(private val pcm: RandomAccessFile, private val channels: Int,
    private val mixer: CueMixer) : MediaDataSource() {
    private val stride = channels * 2
    private val musicFrames = pcm.length() / stride
    // MediaPlayer expects a stable WAV size, even when the offsets change during playback.
    private val length = maxOf(musicFrames + mixer.rate*2, mixer.endFrame.toLong()+mixer.rate/5)*stride
    @Volatile var musicOffset = 0
    @Volatile var soundOffset = 0
    fun durationMs() = maxOf((musicFrames*1000/mixer.rate).toInt()+musicOffset,
        (mixer.endFrame*1000L/mixer.rate).toInt()+soundOffset,1)
    private val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray()); putInt((length+36).toInt()); put("WAVEfmt ".toByteArray()); putInt(16)
        putShort(1); putShort(channels.toShort()); putInt(mixer.rate); putInt(mixer.rate*stride)
        putShort(stride.toShort()); putShort(16); put("data".toByteArray()); putInt(length.toInt())
    }.array()
    private val block = ByteArray(2048*stride)
    private val shorts = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
    private val cues = FloatArray(2048)
    @Volatile var music = .8f
    @Volatile var answer = .6f
    @Volatile var hit = 1f
    override fun getSize() = length + header.size
    @Synchronized override fun close() = pcm.close()
    @Synchronized override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (size == 0) return 0
        if (position !in 0 until getSize()) return -1
        var pos = position; var dst = offset; val end = offset + minOf(size.toLong(), getSize()-position).toInt()
        if (pos < header.size) {
            val n = minOf(header.size-pos.toInt(), end-dst); header.copyInto(buffer,dst,pos.toInt(),pos.toInt()+n)
            dst += n; pos += n
        }
        val gain = music
        val musicDelay = (musicOffset*mixer.rate/1000.0).roundToInt()
        val soundDelay = (soundOffset*mixer.rate/1000.0).roundToInt()
        while (dst < end) {
            val byte = pos-header.size; val skip = (byte%stride).toInt(); val first = (byte/stride).toInt()
            val n = minOf(block.size-skip,end-dst); val frames = (skip+n+stride-1)/stride
            val start = first.toLong()-musicDelay
            val from = maxOf(0L,start); val until = minOf(musicFrames,start+frames)
            if (from != start || until != start+frames) block.fill(0,0,frames*stride)
            if (until > from) {
                pcm.seek(from*stride); pcm.readFully(block,((from-start)*stride).toInt(),((until-from)*stride).toInt())
            }
            mixer.mix(first-soundDelay,frames,cues,answer,hit)
            for (f in 0 until frames) for (c in 0 until channels) {
                val i = f*channels+c
                shorts.put(i,(shorts[i]*gain+cues[f]).roundToInt().coerceIn(-32768,32767).toShort())
            }
            block.copyInto(buffer,dst,skip,skip+n); dst += n; pos += n
        }
        return dst-offset
    }

    companion object {
        suspend fun open(context: Context, assets: PreviewAssets): PreviewAudio {
            // Cache only unmixed music: difficulties and volume settings share it.
            var handle: RandomAccessFile? = null
            try {
                val (rate, channels) = PreviewCache.withDirectory(context.cacheDir) { dir ->
                    val music = assets.music
                    val prefix = "pcm1-${music.nameWithoutExtension}-${music.length()}-${music.lastModified()}-"
                    val cached = dir.listFiles().orEmpty().filter { it.extension == "pcm" && it.name.startsWith("pcm1-") }
                    for (file in cached) {
                        if (!file.name.startsWith(prefix)) continue
                        val fields = file.nameWithoutExtension.removePrefix(prefix).split('-')
                        val hz = fields.getOrNull(0)?.toIntOrNull() ?: continue
                        val ch = fields.getOrNull(1)?.toIntOrNull() ?: continue
                        if (hz > 0 && ch in 1..2 && file.length() > 0 && file.length() == fields.getOrNull(2)?.toLongOrNull()) {
                            handle = RandomAccessFile(file, "r")
                            return@withDirectory hz to ch
                        }
                    }
                    val temp = File(dir, "music-pcm.part")
                    try {
                        val format = RandomAccessFile(temp, "rw").use { it.setLength(0); decode(music, it) }
                        val hz = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        val ch = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        require(hz > 0 && ch in 1..2 && temp.length() > 0 && temp.length() % (2 * ch) == 0L)
                        val dest = File(dir, "$prefix$hz-$ch-${temp.length()}.pcm")
                        check(temp.renameTo(dest)) { "无法保存解码音频" }
                        cached.filter { it != dest }.forEach { it.delete() }
                        handle = RandomAccessFile(dest, "r")
                        hz to ch
                    } finally { temp.delete() }
                }
                val samples = Cue.entries.associateWith { cue ->
                    currentCoroutineContext().ensureActive()
                    context.resources.openRawResource(cue.resource).use { wav(it.readBytes(),rate) }
                }
                return PreviewAudio(checkNotNull(handle),channels,CueMixer(assets.events,samples,rate))
            } catch (e: Throwable) { handle?.close(); throw e }
        }
        private suspend fun decode(file: File, pcm: RandomAccessFile): MediaFormat {
            val ex = MediaExtractor()
            try {
                ex.setDataSource(file.absolutePath)
                val index = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
                ex.selectTrack(index); val src = ex.getTrackFormat(index)
                val codec = MediaCodec.createDecoderByType(src.getString(MediaFormat.KEY_MIME)!!)
                try {
                    src.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT)
                    codec.configure(src,null,null,0); codec.start()
                    val info = MediaCodec.BufferInfo(); var inputDone = false
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        if (!inputDone) {
                            val i = codec.dequeueInputBuffer(0)
                            if (i >= 0) {
                                val n = ex.readSampleData(codec.getInputBuffer(i)!!,0); inputDone = n < 0
                                codec.queueInputBuffer(i,0,maxOf(n,0),if (inputDone) 0 else ex.sampleTime,if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                                if (!inputDone) ex.advance()
                            }
                        }
                        val i = codec.dequeueOutputBuffer(info,if (inputDone) 10000 else 1000)
                        if (i >= 0) {
                            if (info.size > 0) {
                                val buf = codec.getOutputBuffer(i)!!; buf.position(info.offset); buf.limit(info.offset+info.size)
                                while (buf.hasRemaining()) pcm.channel.write(buf)
                            }
                            codec.releaseOutputBuffer(i,false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                        }
                    }
                    return codec.outputFormat.also { require(it.getInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT) == AudioFormat.ENCODING_PCM_16BIT) }
                } finally { codec.release() }
            } finally { ex.release() }
        }
        internal fun wav(bytes: ByteArray, rate: Int): ShortArray {
            val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN); var p = 12; var sampleRate = 0
            while (p+8 <= bytes.size) {
                val len = b.getInt(p+4); require(len in 0..bytes.size-p-8)
                when (String(bytes,p,4,Charsets.US_ASCII)) {
                    "fmt " -> { require(b.getShort(p+8).toInt()==1 && b.getShort(p+10).toInt()==1 && b.getShort(p+22).toInt()==16); sampleRate = b.getInt(p+12) }
                    "data" -> { require(sampleRate>0 && len>=2)
                        var base = p+8; val end = base+len
                        while (base+2 < end && b.getShort(base).toInt() == 0) base += 2
                        val count = (end-base)/2
                        return ShortArray((count.toLong()*rate/sampleRate).toInt().coerceAtLeast(1)) { i ->
                            val at = i.toLong()*sampleRate; val j = (at/rate).toInt(); val frac = (at%rate).toFloat()/rate
                            val a = b.getShort(base+2*j); val z = b.getShort(base+2*minOf(j+1,count-1)); (a+(z-a)*frac).roundToInt().toShort()
                        }
                    }
                }; p += 8+len+(len and 1)
            }; error("无效的谱面音效")
        }
    }
}
