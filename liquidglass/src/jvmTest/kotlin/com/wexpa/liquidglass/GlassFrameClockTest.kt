package com.wexpa.liquidglass

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.MonotonicFrameClock
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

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

    @Test fun aFirstFrameOnTheOtherClockDoesNotEndWhatJustBegan() {
        val clock = GlassFrameClock()
        assertEquals(listOf(0, 0, 1, 2, 2, 4).map { it * frame }, times(6, setOf(0, 4)).map(clock::at))
        val way = GlassFollowing(0f, GlassFollowGoal(-50f, GlassMotion.CalmFollow))
        times(3, setOf(0)).forEach { way.frame(it, null, 1f) }
        assertTrue(way.value in -25f..-.1f, "${way.value}")
        val handle = GlassPoseHandle(GlassPoseController(GlassPoseSpec.Calm))
        assertEquals(frame / 1e9f, times(3, setOf(0)).map(handle::frameStep).sum(), 1e-5f)
    }

    @Test fun waitsLastAsLongOnTwoClocks() = runBlocking {
        for (forced in listOf(emptySet(), setOf(0), setOf(4), setOf(2, 3, 7))) {
            val frames = Frames(times(200, forced))
            withContext(frames) { awaitGlassFrames(20 * frame) }
            assertTrue(frames.drawn in 21..23, "$forced: ${frames.drawn} frames")
        }
    }

    /** Compose's own animations with the library's springs: a frame on the other clock leaves the value in its place. */
    @Test fun aSpringOfComposeStandsStillInAFrameOnAnotherClock() = runBlocking {
        for (base in listOf<AnimationSpec<Float>>(spring(1f, 400f), spring(.34f, 240f), GlassLeadingSpec(spring(.6f, 500f), GLASS_RELEASE_LEAD_NANOS))) {
            suspend fun drawn(forced: Set<Int>) = mutableListOf<Float>().also { seen ->
                withContext(Frames(times(400, forced))) { animate(0f, 1f, animationSpec = GlassSteadySpec(base)) { value, velocity -> seen += value; assertTrue(velocity.isFinite()) } }
            }
            val calm = drawn(emptySet())
            val mixed = drawn(setOf(3, 8))
            assertEquals(calm[2], mixed[3]); assertEquals(calm[7], mixed[8])
            for (i in calm.indices) if (i != 3 && i != 8) assertEquals(calm[i], mixed[i], "$base, frame $i")
        }
    }

    private class Frames(private val times: List<Long>) : MonotonicFrameClock {
        var drawn = 0
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(times[drawn++])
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

    /** The computer slept for 11 s in a drag: the frames count none of it and the finger's own times all of it, whichever of them comes first. */
    @Test fun aLetGoLensLandsAfterTheComputerSleptInADrag() {
        val bar = GlassSelectorBar(834f, 186f, 21.75f, 3, 93f, 142.5f, 80f, 90f, 150f, 150f, 3f, 800f)
        for (frameFirst in listOf(false, true)) {
            val c = GlassPoseController(GlassPoseSpec.Calm)
            c.attach(bar, null, null); c.snapToRest(0)
            val handle = GlassPoseHandle(c)
            var at = 0L
            fun draw(frames: Int) = repeat(frames) { at += frame; handle.countFrame(at); c.advanceFrameTo(handle.clock) }
            handle.countFrame(at)
            c.pointerDown(bar.centreOf(0), bar.centreY, 0.0, true)
            draw(24); c.beginDrag(bar.centreOf(0), bar.centreY); draw(6)
            assertTrue(c.isHeld)
            at += 11_000_000_000L
            if (frameFirst) draw(1)
            c.pointerMove(bar.centreOf(1), bar.centreY, at / 1e9 + .002)
            c.pointerUp(1)
            draw(90)
            assertTrue(c.isIdle && c.formation < .05f, "frame first: $frameFirst, 1.5 s later still ${c.formation} formed")
        }
    }
}
