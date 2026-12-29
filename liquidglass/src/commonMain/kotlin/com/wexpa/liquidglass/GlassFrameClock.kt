package com.wexpa.liquidglass

import androidx.compose.runtime.withFrameNanos

/** A longer step between two frames is another clock, or a computer that slept: no motion went on in it. Authored. */
private const val GlassLongestStepNanos = 10_000_000_000L

/**
 * The time that has passed over a run of frames. A frame's own time is not enough for that: with OpenGL on Linux and Windows, Skiko 0.150
 * times its frames by `System.nanoTime`, but one that it draws at once (`renderImmediately`) by the time since the app started, 1775 seconds
 * behind in one run; the next frame is back on the first clock. A frame on another clock adds no time, and back on the first one the time
 * counted is that clock's own.
 */
internal class GlassFrameClock {
    private var elapsed = 0L
    private var started = false
    private var last = 0L
    /** The last frame before the times went back, and what had passed by then. */
    private var away = false
    private var left = 0L
    private var leftElapsed = 0L

    /** The nanoseconds from the first frame to the one timed [now]. They never go back. */
    fun at(now: Long): Long {
        if (started) {
            if (now < last) { if (!away) { away = true; left = last; leftElapsed = elapsed } }
            else if (away && now >= left) { elapsed = maxOf(elapsed, leftElapsed + step(now - left)); away = false }
            else elapsed += step(now - last)
        }
        started = true
        last = now
        return elapsed
    }

    private fun step(nanos: Long) = if (nanos > GlassLongestStepNanos) 0L else nanos
}

/** Returns on the first frame, after the next one, that is [nanos] later than it. */
internal suspend fun awaitGlassFrames(nanos: Long) {
    val clock = GlassFrameClock()
    withFrameNanos { clock.at(it) }
    while (withFrameNanos { clock.at(it) } < nanos) Unit
}
