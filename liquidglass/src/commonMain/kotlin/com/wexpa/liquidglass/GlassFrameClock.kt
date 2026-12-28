package com.wexpa.liquidglass

import androidx.compose.runtime.withFrameNanos

/**
 * The time that has passed over a run of frames. A frame's own time is not enough for that: on Linux, Skiko 0.150 times its frames
 * by `System.nanoTime`, but one that it draws at once (`renderImmediately`, also when the window changes its size) by the time since the app
 * started, 1775 seconds behind in one run; the next frame is back on the first clock. A frame on another clock adds no time, and back on the first one the time counted is that clock's own.
 */
internal class GlassFrameClock {
    private var elapsed = 0L
    private var last = -1L
    /** The last frame before the times went back, and what had passed by then; -1 while they have not. */
    private var left = -1L
    private var leftElapsed = 0L

    /** The nanoseconds from the first frame to the one timed [now]. They never go back. */
    fun at(now: Long): Long {
        if (last >= 0L) {
            if (now < last) { if (left < 0L) { left = last; leftElapsed = elapsed } }
            else if (left in 0L..now) { elapsed = maxOf(elapsed, leftElapsed + now - left); left = -1L }
            else elapsed += now - last
        }
        last = now
        return elapsed
    }
}

/** Returns on the first frame, after the next one, that is [nanos] later than it. */
internal suspend fun awaitGlassFrames(nanos: Long) {
    val clock = GlassFrameClock()
    withFrameNanos { clock.at(it) }
    while (withFrameNanos { clock.at(it) } < nanos) Unit
}
