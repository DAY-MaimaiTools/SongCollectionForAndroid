package com.day.songcollection.preview

/** Map vsync time to audio time. Spread small player-position corrections over the next poll. */
internal class PreviewClock {
    private var anchor = 0.0
    private var nanos = 0L
    private var rate = 0.0
    private var correction = 0.0

    fun at(now: Long): Double {
        val elapsed = (now - nanos).coerceAtLeast(0) / 1_000_000.0
        return anchor + elapsed * rate + correction * (elapsed / 100).coerceAtMost(1.0)
    }

    fun reset(ms: Int, now: Long = System.nanoTime(), speed: Float = 0f) {
        anchor = ms.toDouble(); nanos = now; rate = speed.toDouble(); correction = 0.0
    }

    fun sync(ms: Int, now: Long, speed: Float) {
        val predicted = at(now)
        val error = ms - predicted
        if (speed <= 0 || rate == 0.0 || kotlin.math.abs(error) > 150) {
            reset(ms, now, speed)
        } else {
            anchor = predicted; nanos = now; rate = speed.toDouble()
            correction = error.coerceIn(-10.0 * rate, 10.0 * rate)
        }
    }
}
