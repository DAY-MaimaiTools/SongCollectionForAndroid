package com.day.songcollection.preview

import android.content.Context
import android.media.MediaDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** Seekable PCM WAV. The player decodes one timeline, so BGM and cues share its output latency. */
internal class PreviewAudio private constructor(private val pcm: PreviewPcm,
    private val mixer: CueMixer) : MediaDataSource() {
    private val channels = pcm.channels
    private val stride = pcm.stride
    val decoded get() = pcm.decoded
    // MediaPlayer expects a stable WAV size, even when the offsets change during playback.
    private val length = maxOf(pcm.frames + mixer.rate*2, mixer.endFrame.toLong()+mixer.rate/5)*stride
    @Volatile var musicOffset = 0
    @Volatile var soundOffset = 0
    fun durationMs() = maxOf((pcm.frames*1000/mixer.rate).toInt()+musicOffset,
        (mixer.endFrame*1000L/mixer.rate).toInt()+soundOffset,1).coerceAtMost((length/stride*1000/mixer.rate).toInt())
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
    override fun close() = pcm.close()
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
            val lead = (-start).coerceIn(0, frames.toLong()).toInt()
            if (lead > 0) block.fill(0, 0, lead * stride)
            val read = if (lead == frames) 0 else pcm.read(start + lead, frames - lead, block, lead * stride)
            if (lead + read < frames) block.fill(0, (lead + read) * stride, frames * stride)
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
        private val sampleLock = Mutex()
        private var sampleRate = 0
        private var samples = emptyMap<Cue, ShortArray>()

        suspend fun useAudio(context: Context, music: File, events: List<SoundEvent>, use: suspend (PreviewAudio) -> Unit) =
            PreviewPcm.useMusic(context.cacheDir, music) { pcm ->
                val mixer = withContext(Dispatchers.Default) {
                    val bank = sampleLock.withLock {
                        if (sampleRate != pcm.rate) {
                            samples = Cue.entries.associateWith { cue ->
                                currentCoroutineContext().ensureActive()
                                context.resources.openRawResource(cue.resource).use { wav(it.readBytes(), pcm.rate) }
                            }
                            sampleRate = pcm.rate
                        }
                        samples
                    }
                    CueMixer(events, bank, pcm.rate)
                }
                use(PreviewAudio(pcm, mixer))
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
                        if (sampleRate == rate) return ShortArray(count).also { out ->
                            b.position(base); b.asShortBuffer().get(out)
                        }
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
