package com.day.songcollection.preview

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

/** Half-open sample intervals make mixing independent of buffer boundaries and seeks. */
internal class CueMixer(events: List<SoundEvent>, samples: Map<Cue, ShortArray>, val rate: Int) {
    private data class Voice(val start: Int, val end: Int, val pcm: ShortArray, val answer: Boolean)
    private fun frame(ms: Int) = (ms * rate.toLong() / 1000).toInt()
    private val voices = events.flatMap { event -> event.cues.map { cue ->
        val start = frame(event.time); val pcm = samples.getValue(cue)
        Voice(start, if (cue == Cue.Hold) frame(event.holdUntil) else start + pcm.size, pcm, cue == Cue.Answer)
    } }
    private val ends = IntArray(voices.size).also { a -> for (i in a.indices) a[i] = maxOf(voices[i].end, if (i == 0) Int.MIN_VALUE else a[i-1]) }
    val endFrame get() = ends.lastOrNull() ?: 0
    fun mix(first: Int, count: Int, mono: FloatArray, answer: Float, hit: Float) {
        mono.fill(0f, 0, count)
        var lo = 0; var hi = voices.size
        while (lo < hi) { val mid = (lo+hi) ushr 1; if (ends[mid] <= first) lo = mid+1 else hi = mid }
        for (i in lo until voices.size) {
            val v = voices[i]; if (v.start >= first+count) break
            val gain = if (v.answer) answer else hit
            val from = maxOf(first,v.start); val until = minOf(first+count,v.end)
            if (from >= until || gain == 0f) continue
            var sample = (from-v.start)%v.pcm.size
            for (f in from until until) { mono[f-first] += v.pcm[sample++]*gain; if (sample == v.pcm.size) sample = 0 }
        }
    }
}
