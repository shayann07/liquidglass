package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Frames that are timed by two clocks, as on Linux when the window has to draw at once: the app stopped with "Cannot round NaN value". */
class GlassFrameClockTest {
    private val frame = 16_666_667L
    /** The two clocks of the run on 28 December 2026: at the same moment one read 1800.6 s and the other 25.3 s. */
    private val usual = 1_800_629_722_636L
    private val other = 25_325_270_316L

    /** The times of [count] frames, [forced] of them on the other clock. */
    private fun times(count: Int, forced: Set<Int>) = List(count) { (if (it in forced) other else usual) + it * frame }

    @Test fun framesOnOneClockAreCountedAsTheyAre() {
        val clock = GlassFrameClock()
        assertEquals(List(9) { it * frame }, times(9, emptySet()).map(clock::at))
    }

    @Test fun aFrameOnAnotherClockAddsNoTimeAndTheNextOneCatchesUp() {
        val clock = GlassFrameClock()
        assertEquals(listOf(0, 1, 2, 2, 4, 5, 5, 6, 8).map { it * frame }, times(9, setOf(3, 5 + 1, 7)).map(clock::at))
    }

    @Test fun aClockThatDoesNotComeBackIsGoneOnWith() {
        val clock = GlassFrameClock()
        assertEquals(listOf(0, 1, 2, 2, 3, 4).map { it * frame }, times(6, setOf(3, 4, 5)).map(clock::at))
    }

    /** A drag as in that run: a new goal, then a frame on the other clock. */
    @Test fun aFollowedFingerIsNotLostBetweenTwoClocks() {
        fun drawn(forced: Set<Int>): List<Float> {
            val way = GlassFollowing(0f, GlassFollowGoal(-16.7f, GlassMotion.CalmFollow))
            return times(40, forced).mapIndexed { i, now ->
                way.frame(now, if (i in 1..3) GlassFollowGoal(-16.7f * (i + 1), GlassMotion.CalmFollow) else null, 1f)
                way.value
            }
        }
        val calm = drawn(emptySet())
        for (forced in listOf(setOf(3), setOf(4), setOf(3, 9), setOf(5, 6, 7))) {
            val now = drawn(forced)
            assertTrue(now.all { it.isFinite() && it in -66.9f..0f }, "$forced: $now")
            assertEquals(calm.last(), now.last(), .5f)
            // Back on the usual clock it is where it would have been.
            for (i in forced.max() + 1 until 40) assertTrue(abs(calm[i] - now[i]) < .5f, "$forced, frame $i: ${now[i]} for ${calm[i]}")
        }
    }

    @Test fun theBarsLensGoesOnBetweenTwoClocks() {
        val handle = GlassPoseHandle(GlassPoseController(GlassPoseSpec.Calm))
        val steps = times(9, setOf(3, 4)).map(handle::frameStep)
        assertEquals(8 * frame / 1e9f, steps.sum(), 1e-4f)
        assertTrue(steps.all { it in 0f..4 * frame / 1e9f }, "$steps")
    }
}
