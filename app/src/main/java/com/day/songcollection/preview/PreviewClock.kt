package com.day.songcollection.preview

/** Interpolate between advancing playback-head samples in the vsync time domain. */
internal class PreviewClock {
    private data class Segment(val ms: Double, val nanos: Long, val rate: Double, val ceilingMs: Double) {
        fun at(now: Long): Double {
            val elapsedMs = (now - nanos).coerceAtLeast(0L) / 1_000_000.0
            return minOf(ms + elapsedMs * rate, ceilingMs)
        }
    }

    private var current = Segment(0.0, 0L, 0.0, 0.0)
    private var previous = current
    private var lastHeadMs = 0
    private var playbackSpeed = 0f
    private var driftDirection = 0
    private var driftSamples = 0
    private var repeatedHead = false

    fun at(now: Long): Double {
        // A frame delivered after a poll can have a vsync timestamp just before it.
        return if (now < current.nanos) previous.at(now) else current.at(now)
    }

    fun reset(ms: Int, now: Long = System.nanoTime(), speed: Float = 0f) {
        current = Segment(ms.toDouble(), now, speed.toDouble(), Double.POSITIVE_INFINITY)
        previous = current
        lastHeadMs = ms
        playbackSpeed = speed
        driftDirection = 0
        driftSamples = 0
        repeatedHead = false
    }

    fun changeSpeed(now: Long, speed: Float) {
        if (playbackSpeed == 0f || speed == playbackSpeed) return
        previous = current
        current = Segment(previous.at(now), now, speed.toDouble(), previous.ceilingMs)
        playbackSpeed = speed
        driftDirection = 0
        driftSamples = 0
    }

    fun sync(ms: Int, now: Long, speed: Float) {
        if (ms <= lastHeadMs) {
            if (playbackSpeed == 0f || current.ceilingMs.isFinite()) return
            driftSamples = 0
            if (!repeatedHead) {
                repeatedHead = true
                return
            }
            // Only limit extrapolation when the head itself has stopped advancing.
            // A delayed poll while audio is healthy must not freeze the renderer.
            val anchor = current.at(now)
            previous = current
            current = Segment(anchor, now, playbackSpeed.toDouble(), maxOf(anchor, lastHeadMs + MAX_COAST_MS * playbackSpeed))
            return
        }
        repeatedHead = false
        lastHeadMs = ms
        val predicted = current.at(now)
        val anchor = if (playbackSpeed == 0f || predicted >= current.ceilingMs) maxOf(predicted, ms.toDouble()) else predicted
        val error = ms - anchor
        val tolerance = DRIFT_TOLERANCE_MS * speed
        val direction = when {
            error > tolerance -> 1
            error < -tolerance -> -1
            else -> 0
        }
        driftSamples = when {
            direction == 0 -> 0
            direction != driftDirection -> 1
            else -> minOf(driftSamples + 1, REQUIRED_SAMPLES)
        }
        driftDirection = direction
        val limit = MAX_RATE_ADJUSTMENT * speed
        val correction = if (driftSamples == REQUIRED_SAMPLES) (error / CORRECTION_WINDOW_MS).coerceIn(-limit, limit) else 0.0
        val rate = speed + correction
        if (current.ceilingMs.isInfinite() && current.rate == rate && playbackSpeed == speed) return
        previous = current
        current = Segment(anchor, now, rate, Double.POSITIVE_INFINITY)
        playbackSpeed = speed
    }

    private companion object {
        const val MAX_COAST_MS = 250.0
        const val DRIFT_TOLERANCE_MS = 40.0
        const val REQUIRED_SAMPLES = 3
        const val CORRECTION_WINDOW_MS = 400.0
        const val MAX_RATE_ADJUSTMENT = 0.06
    }
}
