package com.day.songcollection.preview

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import com.day.songcollection.R
import kotlin.math.roundToInt

internal enum class Cue(val resource: Int) {
    Answer(R.raw.preview_answer), Tap(R.raw.preview_tap), Ex(R.raw.preview_ex),
    Break(R.raw.preview_break), Cheer(R.raw.preview_cheer), Touch(R.raw.preview_touch),
    Hold(R.raw.preview_touch_hold), Firework(R.raw.preview_firework), Slide(R.raw.preview_slide),
    BreakSlide(R.raw.preview_break_slide), SlideCheer(R.raw.preview_break_slide_cheer)
}

internal data class SoundEvent(val time: Int, val cues: Set<Cue>, val holdUntil: Int)

internal fun soundEvents(notes: List<PreviewNote>): List<SoundEvent> {
    val events = sortedMapOf<Int, MutableSet<Cue>>()
    val holds = mutableMapOf<Int, Int>()
    fun add(time: Double, vararg cues: Cue) { events.getOrPut(time.roundToInt()) { mutableSetOf() }.addAll(cues) }
    for (note in notes) {
        val flags = note.flags
        if ('?' !in flags && '!' !in flags) {
            add(note.time, Cue.Answer)
            when {
                note.region != null && 'h' in flags -> {
                    add(note.time, Cue.Touch, Cue.Hold)
                    val start = note.time.roundToInt()
                    holds[start] = maxOf(holds[start] ?: Int.MIN_VALUE, note.end.roundToInt())
                }
                note.region != null -> add(note.time, if ('f' in flags) Cue.Firework else Cue.Touch)
                'b' in flags -> add(note.time, Cue.Break, Cue.Cheer)
                'x' in flags -> add(note.time, Cue.Ex)
                else -> add(note.time, Cue.Tap)
            }
        }
        if ('h' in flags && note.end > note.time) {
            val tail = when { note.region == null -> Cue.Tap; 'f' in flags -> Cue.Firework; else -> Cue.Touch }
            add(note.end, Cue.Answer, tail)
        }
        for (track in note.tracks) {
            if (track.launches) {
                add(track.start, Cue.Slide)
                if (track.isBreak) add(track.start, Cue.BreakSlide)
            }
            if (track.isBreak && track.arrives) add(track.end, Cue.SlideCheer)
        }
    }
    return events.map { (time, cues) -> SoundEvent(time, cues, holds[time] ?: time) }
}

internal class PreviewClock {
    private data class Anchor(val ms: Int, val nanos: Long, val rate: Float)
    @Volatile private var anchor = Anchor(0, 0, 0f)
    fun sync(ms: Int, rate: Float) { anchor = Anchor(ms, System.nanoTime(), rate) }
    fun now(): Int = anchor.let { it.ms + ((System.nanoTime()-it.nanos)/1e6*it.rate).toInt() }
}

internal class PreviewSounds(context: Context, private val events: List<SoundEvent>, private val clock: PreviewClock, onLoaded: (Boolean) -> Unit) {
    private val holds = events.filter { Cue.Hold in it.cues }
    private val pool = SoundPool.Builder().setMaxStreams(24).setAudioAttributes(AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val samples: Map<Cue, Int>
    private val thread = HandlerThread("Preview cues", Process.THREAD_PRIORITY_AUDIO).apply { start() }
    private val worker = Handler(thread.looper)
    private val voices = IntArray(24)
    private val answered = BooleanArray(24)
    private var slot = 0
    private var holdStream = 0
    private var rate = 0f
    private var answer = .6f
    private var hit = 1f
    private var next = 0
    private var holdUntil = 0
    init {
        var loaded = 0
        var failed = false
        pool.setOnLoadCompleteListener { _, _, status ->
            failed = failed || status != 0
            if (++loaded == Cue.entries.size) onLoaded(!failed)
        }
        samples = Cue.entries.associateWith { pool.load(context, it.resource, 1) }
    }
    private fun clear() {
        for (i in voices.indices) { if (voices[i] != 0) pool.stop(voices[i]); voices[i] = 0 }
        if (holdStream != 0) pool.stop(holdStream); holdStream = 0
    }
    fun transport(time: Int, speed: Float) { worker.post {
        worker.removeCallbacks(tick); rate = speed; clear()
        next = events.binarySearchBy(time) { it.time }.let { if (it < 0) -it-1 else it }
        holdUntil = holds.asSequence().takeWhile { it.time < time }.maxOfOrNull { it.holdUntil } ?: time
        if (rate > 0) tick.run()
    } }
    private val tick = object : Runnable { override fun run() {
        val time = clock.now()
        while (next < events.size && events[next].time <= time) {
            val event = events[next++]
            holdUntil = maxOf(holdUntil, event.holdUntil.takeIf { Cue.Hold in event.cues } ?: 0)
            if (time - event.time > 65) continue
            for (cue in event.cues) {
                if (cue == Cue.Hold) continue
                val volume = if (cue == Cue.Answer) answer else hit
                if (volume <= 0) continue
                if (voices[slot] != 0) pool.stop(voices[slot])
                voices[slot] = pool.play(samples.getValue(cue), volume, volume, 1, 0, 1f)
                answered[slot] = cue == Cue.Answer; slot = (slot+1)%voices.size
            }
        }
        if (time < holdUntil && hit > 0) {
            if (holdStream == 0) holdStream = pool.play(samples.getValue(Cue.Hold),hit,hit,2,-1,1f)
        } else if (holdStream != 0) { pool.stop(holdStream); holdStream = 0 }
        val deadline = minOf(events.getOrNull(next)?.time ?: Int.MAX_VALUE, if (time < holdUntil) holdUntil else Int.MAX_VALUE)
        if (deadline < Int.MAX_VALUE) worker.postDelayed(this, ((deadline-clock.now())/rate).toLong().coerceIn(1,100))
    } }
    fun volume(answer: Float, hit: Float) { worker.post {
        this.answer = answer; this.hit = hit
        for (i in voices.indices) if (voices[i] != 0) { val v = if (answered[i]) answer else hit; pool.setVolume(voices[i],v,v) }
        if (holdStream != 0) pool.setVolume(holdStream,hit,hit)
    } }
    fun release() {
        pool.setOnLoadCompleteListener(null)
        worker.post { worker.removeCallbacksAndMessages(null); pool.release(); thread.quit() }
    }
}
