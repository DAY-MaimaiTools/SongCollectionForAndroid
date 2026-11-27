package com.day.songcollection.preview

import android.content.Context
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** Decode ahead, but mix only the small buffer about to reach the output device. */
internal class PreviewAudio private constructor(private val pcm: PreviewPcm,
    private val mixer: CueMixer) {
    private val channels = pcm.channels
    private val stride = pcm.stride
    val decoded get() = pcm.decoded
    @Volatile var musicOffset = 0
    @Volatile var soundOffset = 0
    fun durationMs() = maxOf((pcm.frames*1000/mixer.rate).toInt()+musicOffset,
        (mixer.endFrame*1000L/mixer.rate).toInt()+soundOffset,1)
    @Volatile var music = .8f
    @Volatile var answer = .6f
    @Volatile var hit = 1f
    fun openTrack(): AudioTrack {
        val mask = if (channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minimum = AudioTrack.getMinBufferSize(mixer.rate, mask, encoding)
        require(minimum > 0) { "不支持的预览音频格式" }
        return AudioTrack.Builder().setAudioFormat(AudioFormat.Builder().setSampleRate(mixer.rate)
            .setChannelMask(mask).setEncoding(encoding).build()).setBufferSizeInBytes(minimum * 2).build()
    }

    fun elapsedMs(track: AudioTrack) = (track.playbackHeadPosition.toLong() * 1000 / mixer.rate).toInt()

    suspend fun stream(track: AudioTrack, startMs: Int) = withContext(Dispatchers.IO) {
        val capacity = maxOf(1, mixer.rate / 100)
        val block = ByteArray(capacity * stride)
        val shorts = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val cues = FloatArray(capacity)
        val base = (startMs.toLong() * mixer.rate / 1000).toInt()
        var first = base
        while (true) {
            ensureActive()
            val frames = minOf(capacity, (durationMs().toLong() * mixer.rate / 1000 - first).toInt())
            if (frames <= 0) break
            val musicDelay = (musicOffset*mixer.rate/1000.0).roundToInt()
            val soundDelay = (soundOffset*mixer.rate/1000.0).roundToInt()
            val start = first.toLong()-musicDelay
            val lead = (-start).coerceIn(0, frames.toLong()).toInt()
            if (lead > 0) block.fill(0, 0, lead * stride)
            val read = if (lead == frames) 0 else runInterruptible { pcm.read(start + lead, frames - lead, block, lead * stride) }
            if (lead + read < frames) block.fill(0, (lead + read) * stride, frames * stride)
            mixer.mix(first-soundDelay,frames,cues,answer,hit)
            val gain = music
            for (f in 0 until frames) for (c in 0 until channels) {
                val i = f*channels+c
                shorts.put(i,(shorts[i]*gain+cues[f]).roundToInt().coerceIn(-32768,32767).toShort())
            }
            var sent = 0
            while (sent < frames * stride) {
                ensureActive()
                val n = track.write(block, sent, frames * stride - sent, AudioTrack.WRITE_NON_BLOCKING)
                check(n >= 0) { "预览音频输出失败：$n" }
                if (n == 0) delay(3) else sent += n
            }
            first += frames
        }
        // A short tail (including a seek near EOF) may not reach the normal start threshold.
        block.fill(0)
        while (track.playbackHeadPosition < first - base) {
            check(track.write(block, 0, block.size, AudioTrack.WRITE_NON_BLOCKING) >= 0)
            delay(5)
        }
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
