package com.wexpa.liquidglass

import kotlin.test.*

/** #118, #250: the governor behind LocalGlassAdaptiveQuality, fed synthetic frame streams, 90 Hz unless a test says otherwise. */
class GlassQualityGovernorTest {
    private val frame = 11_111_111L

    /**
     * Feeds [count] frames from [start], missing every [missEvery]th (0: none), then lets the glass rest long
     * enough for a pending step to land; returns the time after that rest.
     */
    private fun GlassQualityGovernor.feed(start: Long, count: Int, missEvery: Int): Long {
        var t = start
        repeat(count) { i -> onFrame(t, missEvery > 0 && i % missEvery == 0); t += frame }
        apply(t + 300_000_000L)
        return t + 300_000_000L
    }

    @Test fun onTimeFramesKeepFullScale() {
        val g = GlassQualityGovernor()
        g.feed(0, 900, 0)
        assertEquals(1f, g.factor)
    }

    /** The Pixel 7's taps (#100): one late first frame per tap, ~70 frames each. Never a step. */
    @Test fun oneSlowFramePerTapNeverSteps() {
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(20) { t = g.feed(t, 70, 70) + 800_000_000L }
        assertEquals(1f, g.factor)
    }

    @Test fun sustainedMissesStepDownToTheFloorOneStepPerWindow() {
        val g = GlassQualityGovernor()
        // A step needs 20 frames in the window, half of them late here.
        var t = g.feed(0, 20, 2)
        assertEquals(0.75f, g.factor)
        // The frames before a step are discarded: the next step needs its own 20.
        t = g.feed(t, 19, 2)
        assertEquals(0.75f, g.factor)
        t = g.feed(t, 1, 2)
        assertEquals(0.5625f, g.factor, 1e-6f)
        t = g.feed(t, 20, 2)
        assertEquals(0.42f, g.factor)
        t = g.feed(t, 20, 2)
        assertEquals(0.32f, g.factor)
        t = g.feed(t, 20, 2)
        assertEquals(0.25f, g.factor)
        // The renderer's floor: a device that still misses frames stays there.
        g.feed(t, 300, 2)
        assertEquals(0.25f, g.factor)
    }

    @Test fun aFifthMissedDoesNotStep() {
        val g = GlassQualityGovernor()
        g.feed(0, 400, 5)
        assertEquals(1f, g.factor)
    }

    @Test fun recoversOneStepAfterThreeQuietSeconds() {
        val g = GlassQualityGovernor()
        var t = g.feed(0, 20, 2)
        t = g.feed(t, 20, 2)
        assertEquals(0.5625f, g.factor, 1e-6f)
        assertFalse(g.recover(t + 2_900_000_000L))
        assertTrue(g.recover(t + 3_000_000_000L)); assertTrue(g.apply(t + 3_000_000_000L))
        assertEquals(0.75f, g.factor, 1e-6f)
        assertFalse(g.recover(t + 4_000_000_000L))
        assertTrue(g.recover(t + 6_000_000_000L)); assertTrue(g.apply(t + 6_000_000_000L))
        assertEquals(1f, g.factor)
        assertFalse(g.recover(t + 60_000_000_000L))
    }

    @Test fun recoveryRetracesTheStepsFromTheFloor() {
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(5) { t = g.feed(t, 20, 2) }
        assertEquals(0.25f, g.factor)
        val levels = (1..5).map { k -> val now = t + k * 3_000_000_000L; g.recover(now); g.apply(now); g.factor }
        assertEquals(listOf(0.32f, 0.42f, 0.5625f, 0.75f, 1f), levels)
    }

    /** A step decided mid-gesture waits for the glass to rest: a rebuild under a finger would cancel its gesture. */
    @Test fun aStepWaitsForTheGlassToRest() {
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(20) { i -> g.onFrame(t, i % 2 == 0); t += frame }
        assertEquals(0.75f, g.target); assertEquals(1f, g.factor)
        // Frames keep coming (the finger is still down): the step stays pending, and does not compound.
        repeat(200) { g.onFrame(t, true); t += frame }
        assertFalse(g.apply(t))
        assertEquals(0.75f, g.target); assertEquals(1f, g.factor)
        val last = t - frame
        assertFalse(g.apply(last + 299_000_000L))
        assertTrue(g.apply(last + 300_000_000L))
        assertEquals(0.75f, g.factor)
    }

    /** A step back up that has not landed yet is cancelled by a miss, and the next recovery starts over. */
    @Test fun aMissCancelsAPendingStepUp() {
        val g = GlassQualityGovernor()
        val t = g.feed(0, 20, 2)
        assertEquals(0.75f, g.factor)
        assertTrue(g.recover(t + 3_000_000_000L))
        assertEquals(1f, g.target)
        assertTrue(g.onFrame(t + 3_100_000_000L, true))
        assertEquals(0.75f, g.target)
        assertFalse(g.apply(t + 4_000_000_000L))
        assertEquals(0.75f, g.factor)
        assertFalse(g.recover(t + 5_000_000_000L))
        assertTrue(g.recover(t + 6_100_000_000L)); assertTrue(g.apply(t + 6_100_000_000L))
        assertEquals(1f, g.factor)
    }

    @Test fun aMissDuringRecoveryRestartsTheWait() {
        val g = GlassQualityGovernor()
        val t = g.feed(0, 20, 2)
        g.onFrame(t + 2_000_000_000L, true)
        assertFalse(g.recover(t + 3_500_000_000L))
        assertTrue(g.recover(t + 5_000_000_000L))
    }

    // ---- Any frame rate (#250) -----------------------------------------------------------------------

    private val ms = 1_000_000L

    /** Draws [count] frames back to back, each taking [frameMs] and late or not; returns when the last finished. */
    private fun GlassQualityGovernor.draw(start: Long, count: Int, frameMs: Long, missed: Boolean): Long {
        var t = start
        repeat(count) { t += frameMs * ms; onFrame(t, missed, frameMs * ms); apply(t) }
        return t
    }

    /** Rests for [restMs], polling as the theme does. */
    private fun GlassQualityGovernor.rest(start: Long, restMs: Long): Long {
        var t = start
        while (t < start + restMs * ms) { t += 100 * ms; recover(t); apply(t) }
        return t
    }

    /** The G-Tab C30's gallery: 750 ms a frame. Swipes of eight frames, two seconds apart. */
    @Test fun aDeviceDrawingOneFrameASecondReachesTheFloor() {
        val g = GlassQualityGovernor()
        var t = g.draw(0, 6, 750, missed = true)
        t = g.rest(t, 1_500)
        assertEquals(0.75f, g.factor)
        assertTrue(t <= 6_100 * ms, "the first step lands within six seconds, at $t")
        val levels = ArrayList<Float>()
        repeat(5) { t = g.draw(t, 8, 750, missed = true); t = g.rest(t, 2_000); levels += g.factor }
        assertEquals(listOf(0.5625f, 0.42f, 0.32f, 0.25f, 0.25f), levels)
    }

    /** 18 frames a second, too few for the 20-frame window; and one frame in 2.5 s, where a second holds none. */
    @Test fun everySlowRateSteps() {
        for ((frameMs, frames) in listOf(100L to 25, 55L to 45, 2_500L to 5)) {
            val g = GlassQualityGovernor()
            g.draw(0, frames, frameMs, missed = true)
            assertEquals(0.75f, g.target, "$frameMs ms a frame")
        }
    }

    @Test fun oneHitchInAFastStreamDoesNotStep() {
        for (hitchMs in listOf(100L, 1_200L)) {
            val g = GlassQualityGovernor()
            var t = 0L
            repeat(5) {
                t = g.draw(t, 120, 16, missed = false)
                t = g.draw(t, 1, hitchMs, missed = true)
            }
            t = g.draw(t, 120, 16, missed = false)
            g.rest(t, 1_000)
            assertEquals(1f, g.factor, "a $hitchMs ms hitch every two seconds")
        }
    }

    /** The first frame after a rest is not evidence, however often it is late. */
    @Test fun lateOpeningFramesNeverStep() {
        val single = GlassQualityGovernor()
        var t = 0L
        repeat(20) { t = single.draw(t, 1, 750, missed = true); t = single.rest(t, 5_000) }
        assertEquals(1f, single.factor)
        val burst = GlassQualityGovernor()
        t = 0L
        repeat(20) {
            t = burst.draw(t, 1, 100, missed = true); t = burst.draw(t, 2, 16, missed = false); t = burst.rest(t, 2_000)
        }
        assertEquals(1f, burst.factor)
    }

    /** Between two 750 ms frames of one swipe nothing is drawn for 750 ms; that is not the glass at rest. */
    @Test fun aStepWaitsOutASlowGesture() {
        val g = GlassQualityGovernor()
        var t = g.draw(0, 5, 750, missed = true)
        assertEquals(0.75f, g.target)
        repeat(5) {
            assertFalse(g.apply(t + 740 * ms))
            t = g.draw(t, 1, 750, missed = true)
        }
        assertEquals(1f, g.factor); assertEquals(0.75f, g.target)
        assertFalse(g.apply(t + 1_499 * ms))
        assertTrue(g.apply(t + 1_500 * ms))
    }

    /** The rebuild a step causes is slow on a slow device; it must not cause the next step, or an idle screen cycles. */
    @Test fun theRebuildAfterAStepIsNotEvidence() {
        val g = GlassQualityGovernor()
        var t = g.draw(0, 5, 750, missed = true)
        t = g.rest(t, 1_500)
        assertEquals(0.75f, g.factor)
        t = g.draw(t, 4, 750, missed = true)
        g.rest(t, 2_000)
        assertEquals(0.75f, g.factor)
        assertEquals(0.75f, g.target)
    }

    /** A device that cannot hold the higher scale waits 3 s, then 6, 12, 24 and at most 48 before trying again. */
    @Test fun aStepUpThatFailsDoublesTheWait() {
        val g = GlassQualityGovernor()
        var t = g.feed(0, 20, 2)
        for (wait in listOf(3L, 6L, 12L, 24L, 48L, 48L)) {
            assertEquals(0.75f, g.factor)
            assertFalse(g.recover(t + wait * 1_000 * ms - ms), "$wait s")
            t += wait * 1_000 * ms
            assertTrue(g.recover(t), "$wait s"); assertTrue(g.apply(t))
            assertEquals(1f, g.factor)
            t = g.feed(t + 400 * ms, 20, 2)
        }
    }

    // ---- Sharp at rest ---------------------------------------------------------------------------------

    /** Polls a rest as the theme does, the sharp redraw included, which takes [redrawMs]; returns when it ended. */
    private fun GlassQualityGovernor.restSharply(start: Long, restMs: Long, redraws: Int = 1, redrawMs: Long = 14): Long {
        var t = start
        while (t < start + restMs * ms) {
            t += 100 * ms
            recover(t); apply(t)
            if (sharpen(t)) t = draw(t, redraws, redrawMs, missed = true)
        }
        return t
    }

    /** A Pixel 7 after a few holds: down the ladder while it moves, at full scale whenever it rests. */
    @Test fun aRestingGlassIsSharpAfterAnyNumberOfHolds() {
        val g = GlassQualityGovernor()
        var t = 0L
        val moving = ArrayList<Float>()
        repeat(8) {
            // Late while the scale is high; on time from 0.5625 down.
            repeat(60) { t += 14 * ms; g.onFrame(t, g.factor > 0.6f, 14 * ms) }
            moving += g.factor
            t = g.restSharply(t, 900)
            assertEquals(1f, g.factor, "rest $it")
        }
        assertEquals(1f, moving.first())
        assertEquals(0.5625f, moving.last(), 1e-6f, "$moving")
    }

    /** The sharp redraw, and a lone frame now and then (a clock), are not movement: a still screen must not cycle. */
    @Test fun aStillScreenStaysSharp() {
        for (redraws in 1..4) {
            val g = GlassQualityGovernor()
            var t = g.feed(0, 20, 2)
            assertEquals(0.75f, g.factor)
            assertTrue(g.sharpen(t))
            t = g.draw(t, redraws, 14, missed = true)
            repeat(20) {
                t += 1_000 * ms
                assertFalse(g.onFrame(t, true, 14 * ms), "$redraws redraws, tick $it")
                assertFalse(g.sharpen(t + 400 * ms))
                assertEquals(1f, g.factor)
            }
        }
    }

    @Test fun movementReturnsToTheRungWithinTwoFrames() {
        for (frameMs in listOf(11L, 100L)) {
            val g = GlassQualityGovernor()
            var t = g.feed(0, 20, 2)
            assertTrue(g.sharpen(t + 1_000 * ms))
            t = g.draw(t + 1_000 * ms, 1, frameMs, missed = true) + 2_000 * ms
            assertFalse(g.onFrame(t + frameMs * ms, true, frameMs * ms))
            assertTrue(g.onFrame(t + 2 * frameMs * ms, true, frameMs * ms), "$frameMs ms a frame")
            assertEquals(0.75f, g.factor)
            // The full-scale frames of that start are no evidence against the rung.
            assertEquals(0.75f, g.target)
        }
    }

    /** A tablet that needs 700 ms for a full-scale frame shows one, then keeps to the ladder. */
    @Test fun aDeviceTooSlowForTheSharpFrameDrawsItOnce() {
        val g = GlassQualityGovernor()
        var t = g.feed(0, 20, 2)
        assertTrue(g.sharpen(t))
        t = g.draw(t, 1, 700, missed = true) + 2_000 * ms
        t = g.draw(t, 6, 200, missed = false)
        assertEquals(0.75f, g.factor)
        assertFalse(g.sharpen(t + 5_000 * ms))
        assertTrue(g.recover(t + 5_000 * ms)); assertTrue(g.apply(t + 5_000 * ms))
        assertEquals(1f, g.factor)
    }

    @Test fun nothingIsSharpenedAtFullScaleOrWhileDrawing() {
        val g = GlassQualityGovernor()
        assertFalse(g.sharpen(5_000 * ms))
        val t = g.feed(10_000 * ms, 20, 2)
        g.onFrame(t, false)
        assertFalse(g.sharpen(t + 299 * ms))
        assertTrue(g.sharpen(t + 300 * ms))
    }

    @Test fun theLadderEndsAtTheRenderersFloor() {
        assertEquals(1f, GlassQualityLadder.first())
        assertEquals(0.25f, GlassQualityLadder.last())
        GlassQualityLadder.toList().zipWithNext { a, b -> assertTrue(b / a in 0.74f..0.79f, "$a to $b") }
    }
}
