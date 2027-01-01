package com.wexpa.liquidglass

import kotlin.test.*

/** #118, #250: the governor behind LocalGlassAdaptiveQuality, fed synthetic frame streams, 90 Hz unless a test says otherwise. */
class GlassQualityGovernorTest {
    private val ms = 1_000_000L
    private val frame = 11_111_111L

    /**
     * A movement: [count] frames back to back after the 300 ms that are no evidence, one every [everyMs], each with
     * [gpuMs] of GPU work (0: not reported; the opening frames ask for frame 0). Returns when the last finished.
     */
    private fun GlassQualityGovernor.draw(start: Long, count: Int, gpuMs: (Int) -> Float, everyMs: Long = 0, touches: Int = 0): Long {
        val interval = if (everyMs > 0) everyMs * ms else frame
        var t = start
        val opening = opening(interval)
        for (i in 0 until opening + count) {
            onDraw(t, touches)
            t += interval
            onFrame(t, interval, (gpuMs(maxOf(i - opening, 0)) * ms).toLong())
        }
        return t
    }

    private fun opening(interval: Long): Int = ((300 * ms + interval - 1) / interval).toInt()

    /** A device whose GPU needs [atFull] ms at full scale, and less with the pixels. The Pixel 7: about 38, and 9 at 0.5625. */
    private fun GlassQualityGovernor.device(atFull: Float): (Int) -> Float = { atFull * factor * factor }

    /** Rests for [restMs], polling as the theme does, the refined frame included; returns when it ended. */
    private fun GlassQualityGovernor.idle(start: Long, restMs: Long, touches: Int = 0): Long {
        var t = start
        while (t < start + restMs * ms) {
            t += 100 * ms
            if (rest(t, touches)) { onDraw(t + ms, touches); onFrame(t + 15 * ms, 14 * ms, 40 * ms) }
        }
        return t
    }

    @Test fun aDeviceThatKeepsUpKeepsFullScale() {
        // On a 60, 90 and 120 Hz screen: 16 ms of GPU work is on time for the first and is not held against the others.
        for (gpu in listOf(3f, 10f, 16f)) {
            val g = GlassQualityGovernor()
            var t = 0L
            repeat(20) { t = g.draw(t, 200, { gpu }); assertFalse(g.waitsForRest); t = g.idle(t, 3_000) }
            assertEquals(1f, g.factor, "$gpu ms")
        }
    }

    /** The Pixel 7's taps (#100): one late first frame per tap, ~70 frames each. Never a step. */
    @Test fun oneSlowFramePerTapNeverSteps() {
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(20) { t = g.idle(g.draw(t, 70, { i -> if (i == 0) 40f else 10f }), 800) }
        assertEquals(1f, g.factor)
    }

    /**
     * GPU times of a Pixel 7 at 0.25 for the first frames after a rest, in ms (26 December): the clocks go up only then. A device that
     * keeps up once warm must not be taken for a slow one.
     */
    @Test fun theClocksGoingUpAreNoEvidence() {
        val ramp = listOf(14f, 23f, 29f, 29f, 24f, 16f, 34f, 42f, 44f, 41f, 30f, 29f, 27f, 20f, 20f)
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(20) {
            for (i in 0 until 90) { g.onDraw(t); t += frame; g.onFrame(t, frame, ((ramp.getOrNull(i / 2) ?: 9f) * ms).toLong()) }
            t = g.idle(t, 1_000)
        }
        assertEquals(1f, g.factor)
    }

    /** The Pixel 7's planets app (26 December): 38 ms at full scale. It ran a whole tab change there; now three frames once warm. */
    @Test fun aClearMissIsAnsweredWithinFrames() {
        val g = GlassQualityGovernor()
        val factors = ArrayList<Float>()
        g.draw(0, 40, { factors += g.factor; 38f * g.factor * g.factor })
        val atFull = factors.takeWhile { it == 1f }.size
        assertEquals(opening(frame) + 3, atFull, "$factors")
        assertTrue(factors.drop(atFull).all { it == .5625f }, "$factors")
    }

    /** One frame in three late is a quarter and more of twenty, never three of five. */
    @Test fun aSteadyShareOfLateFramesStepsOnce() {
        for ((count, expected) in listOf(21 to 1f, 22 to .75f)) {
            val g = GlassQualityGovernor()
            g.draw(0, count, { i -> if (i % 3 == 0) 20f else 10f })
            assertEquals(expected, g.factor, "$count frames")
        }
    }

    @Test fun aFifthMissedDoesNotStep() {
        val g = GlassQualityGovernor()
        g.draw(0, 400, { i -> if (i % 5 == 0) 40f else 10f })
        assertEquals(1f, g.factor)
    }

    /** A menu opening on a phone that is on time otherwise: eight heavy frames in forty, as often as it likes (nubia Z2473, 1 January). */
    @Test fun aHeavyMomentNeverMakesTheEdgeCoarse() {
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(20) {
            t = g.idle(g.draw(t, 80, { i -> if (i in 27 until 35) 45f else 9f }), 1_000)
            g.onDraw(t)
            assertEquals(.5625f, g.factor, "opening $it")
        }
    }

    /** The same phone's page changing, 20 ms a frame, and one picture swiped over another, up to 45, whatever the glass is drawn at. */
    @Test fun aPageThatIsJustLateNeverMakesTheEdgeCoarse() {
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(10) { t = g.idle(g.draw(t, 90, { 20f }), 1_000) }
        repeat(10) { t = g.idle(g.draw(t, 90, { 45f }), 1_000) }
        g.onDraw(t)
        assertEquals(.5625f, g.factor)
    }

    /** Under 20 frames a second all the time, 60 ms at 0.5625, and the glass is what takes it: it goes below 0.5625 once half of twenty frames say so. */
    @Test fun aDeviceThatStaysSlowGoesOnDown() {
        val g = GlassQualityGovernor()
        val factors = ArrayList<Float>()
        g.draw(0, 120, { factors += g.factor; 190f * g.factor * g.factor })
        assertTrue(factors.count { it == .5625f } in 20..40, "$factors")
        assertTrue(factors.last() < .5625f, "$factors")
    }

    @Test fun aHopelessDeviceEndsAtTheFloor() {
        val g = GlassQualityGovernor()
        val seen = LinkedHashSet<Float>()
        // Its work goes with the pixels: 4 s at full scale, 250 ms at the floor. One that no scale makes faster: aCoarseEdgeThatDoesNotHelpIsGivenUp.
        val t = g.draw(0, 60, { seen += g.factor; 4_000f * g.factor * g.factor })
        assertEquals(listOf(1f, .5625f, .32f, .25f), seen.toList())
        g.draw(t, 300, { 4_000f * g.factor * g.factor })
        assertEquals(.25f, g.factor)
    }

    /** Frames on their way when the scale changed were drawn at the old one and say nothing about the new. */
    @Test fun framesAlreadyInThePipelineAreNoEvidence() {
        val g = GlassQualityGovernor()
        var t = 0L
        fun frames(count: Int, gpu: Long) = repeat(count) { t += frame; g.onFrame(t, 80 * ms, gpu * ms, now = t + 5 * ms) }
        // 80 ms from vsync to finish: seven frames began before the step, and the next nine queue behind them.
        frames(opening(frame) + 3, 38); assertEquals(.5625f, g.factor)
        frames(16, 38); assertEquals(.5625f, g.factor)
        frames(20, 12); assertEquals(.5625f, g.factor)
    }

    // ---- No GPU time (#250) --------------------------------------------------------------------------

    @Test fun withoutAGpuTimeTheTimeAFrameHoldsTheScreenCounts() {
        for ((everyMs, expected) in listOf(11L to 1f, 17L to 1f, 34L to .75f, 750L to .5625f)) {
            val g = GlassQualityGovernor()
            g.draw(0, 3, { 0f }, everyMs)
            assertEquals(expected, g.factor, "a frame every $everyMs ms")
        }
        // A backlog of six frames at 90 Hz: each takes 66 ms from its vsync but holds the screen for 11.
        val g = GlassQualityGovernor()
        for (i in 1..100L) g.onFrame(i * frame, 66 * ms, 0)
        assertEquals(1f, g.factor)
    }

    /** The G-Tab C30's gallery: 750 ms a frame. Swipes of eight frames, two seconds apart. */
    @Test fun aDeviceDrawingOneFrameASecondReachesTheFloor() {
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(3) { t = g.idle(g.draw(t, 8, { 0f }, 750), 2_000) }
        g.onDraw(t)
        assertEquals(.25f, g.factor)
    }

    /** The first frame after a rest is not evidence, however often it is late; nor is a slow ticker. */
    @Test fun lateOpeningFramesNeverStep() {
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(40) { t += 5_000 * ms; g.onFrame(t, 750 * ms, 700 * ms) }
        repeat(100) { t += 250 * ms; g.onFrame(t, 60 * ms, 50 * ms) }
        assertEquals(1f, g.factor)
    }

    // ---- Back up -------------------------------------------------------------------------------------

    /** Learned at 38 ms, then the work gets light: up a rung for every five seconds of drawing, landing at the next rest. */
    @Test fun itClimbsOnDrawnTimeAndNeverOnIdleTime() {
        val g = GlassQualityGovernor()
        var t = g.draw(0, 12, g.device(38f))
        assertEquals(.5625f, g.factor)
        t = g.idle(t, 600_000)
        t = g.draw(t, 440, { 3f })
        assertEquals(.5625f, g.factor, "after ten minutes of rest and 4.9 s of drawing")
        t = g.idle(t, 1_000); t = g.draw(t, 20, { 3f })
        assertEquals(.5625f, g.factor, "it never climbs under a movement")
        t = g.idle(t, 1_000); t = g.draw(t, 449, { 3f })
        assertEquals(.75f, g.factor)
        t = g.idle(t, 1_000); t = g.draw(t, 20, { 3f })
        t = g.idle(t, 1_000); t = g.draw(t, 1, { 3f })
        assertEquals(1f, g.factor)
    }

    /** 12 ms at 0.5625 would be 21 at 0.75: a device that is only just on time stays where it is. */
    @Test fun itDoesNotClimbIntoAMissItCanForesee() {
        val g = GlassQualityGovernor()
        var t = g.draw(0, 12, g.device(38f))
        repeat(10) { t = g.idle(g.draw(t, 900, { 12f }), 1_000) }
        t = g.draw(t, 1, { 12f })
        assertEquals(.5625f, g.factor)
    }

    /** A climb that fails doubles the drawing time before the next: 5 s, 10, 20, 40 and at most 80. */
    @Test fun aClimbThatFailsDoublesTheWait() {
        val memory = GlassQualityMemory().apply { rung = 1 }
        val g = GlassQualityGovernor(memory)
        var t = 0L
        for (seconds in listOf(5, 10, 20, 40, 80, 80)) {
            t = g.idle(g.draw(t, 90 * seconds - 2, { 5f }), 1_000)
            assertEquals(1, memory.rung, "$seconds s, just before")
            t = g.idle(g.draw(t, 4, { 5f }), 1_000)
            assertEquals(0, memory.rung, "$seconds s")
            // The share is judged on a late frame with twenty behind it: the 22nd here.
            t = g.idle(g.draw(t, 22, { i -> if (i % 3 == 0) 20f else 10f }), 1_000)
            assertEquals(1, memory.rung, "taken back after $seconds s")
        }
    }

    // ---- Rests and new screens -----------------------------------------------------------------------

    /** The learned scale is there from a movement's first frame, after any pause and in the next screen's theme. */
    @Test fun whatWasLearnedHoldsForTheProcess() {
        val memory = GlassQualityMemory()
        val g = GlassQualityGovernor(memory)
        var t = g.draw(0, 12, g.device(38f))
        for (pause in listOf(1_000L, 60_000L, 3_600_000L)) {
            t = g.idle(t, pause)
            assertEquals(1f, g.factor, "at rest")
            assertTrue(g.onDraw(t))
            assertEquals(.5625f, g.factor, "first frame after $pause ms")
        }
        assertEquals(.5625f, GlassQualityGovernor(memory).factor)
    }

    /** Two themes on one screen see the same frames: together they step as one would, down and up. */
    @Test fun twoThemesOnOneScreenStepOnce() {
        val memory = GlassQualityMemory()
        val a = GlassQualityGovernor(memory)
        val b = GlassQualityGovernor(memory)
        var t = 0L
        fun frames(count: Int, gpu: Long) = repeat(count) { t += frame; for (g in listOf(a, b)) { g.onDraw(t - frame); g.onFrame(t, frame, gpu * ms) } }
        frames(opening(frame) + 3, 38)
        assertEquals(.5625f, a.factor)
        assertEquals(.5625f, b.factor)
        frames(500, 3)
        t += 700 * ms
        a.rest(t); b.rest(t)
        assertEquals(1, memory.rung)
        frames(500, 3)
        t += 700 * ms
        a.rest(t); b.rest(t)
        assertEquals(0, memory.rung)
    }

    /** A Pixel 7 after a few holds: at full scale whenever it rests, however many there were. */
    @Test fun aRestingGlassIsSharpAfterAnyNumberOfHolds() {
        val g = GlassQualityGovernor()
        var t = 0L
        repeat(8) {
            t = g.draw(t, 60, g.device(38f), touches = it)
            assertEquals(.5625f, g.factor, "hold $it")
            t = g.idle(t, 900, touches = it)
            assertEquals(1f, g.factor, "rest $it")
        }
    }

    @Test fun theRestIsAClearPause() {
        val g = GlassQualityGovernor()
        val t = g.draw(0, 12, g.device(38f))
        assertTrue(g.waitsForRest)
        assertFalse(g.rest(t + 599 * ms))
        assertTrue(g.rest(t + 600 * ms))
        assertFalse(g.waitsForRest)
        assertFalse(GlassQualityGovernor().rest(5_000 * ms), "nothing to refine at full scale")
    }

    /** A text cursor (every 500 ms) never lets it refine; something that ends every rest is asked less and less often. */
    @Test fun aStillScreenDoesNotCycle() {
        val cursor = GlassQualityGovernor()
        var t = cursor.draw(0, 12, cursor.device(38f))
        repeat(100) { t += 500 * ms; assertFalse(cursor.rest(t - ms)); cursor.onDraw(t) }
        assertEquals(.5625f, cursor.factor)
        val ticker = GlassQualityGovernor()
        t = ticker.draw(0, 12, ticker.device(38f))
        var refined = 0
        repeat(600) {
            t += 100 * ms
            if (ticker.rest(t)) { refined++; ticker.onDraw(t + ms); ticker.onDraw(t + 17 * ms) }
        }
        assertTrue(refined in 10..16, "$refined times in a minute")
    }

    /** A tablet that needs 700 ms for a full-scale frame shows one, then keeps to the learned scale. */
    @Test fun aDeviceTooSlowForTheRefinedFrameDrawsItOnce() {
        val g = GlassQualityGovernor()
        var t = g.draw(0, 12, g.device(38f))
        assertTrue(g.rest(t + 600 * ms))
        g.onDraw(t + 601 * ms)
        g.onFrame(t + 1_301 * ms, 700 * ms, 690 * ms)
        t += 5_000 * ms
        g.onDraw(t)
        assertEquals(.5625f, g.factor)
        assertFalse(g.rest(t + 60_000 * ms))
    }

    /** The refined frame came 400 ms after its vsync, behind a program that was compiled; the GPU took 50 over it. */
    @Test fun aStallDoesNotEndTheRefining() {
        val g = GlassQualityGovernor()
        val t = g.draw(0, 12, g.device(38f))
        assertTrue(g.rest(t + 600 * ms))
        g.onDraw(t + 601 * ms)
        g.onFrame(t + 1_001 * ms, 400 * ms, 50 * ms)
        assertFalse(g.isTooSlowToRefine)
        g.onDraw(t + 5_000 * ms)
        assertTrue(g.rest(t + 5_700 * ms))
    }

    /** A sheet that comes in on a phone at 0.5625, seven budgets a frame as long as it takes. */
    @Test fun anOpenPanelNeverMakesTheEdgeCoarse() {
        val g = GlassQualityGovernor()
        var t = g.draw(0, 12, g.device(38f))
        assertEquals(.5625f, g.factor)
        repeat(100) { t += frame; g.onFrame(t, frame, 117 * ms, panel = true) }
        assertEquals(.5625f, g.factor)
    }

    /** 55 ms a frame whatever the glass is drawn at: the page's own work. */
    @Test fun aCoarseEdgeThatDoesNotHelpIsGivenUp() {
        val g = GlassQualityGovernor()
        val factors = ArrayList<Float>()
        val t = g.draw(0, 300, { factors += g.factor; 55f })
        assertTrue(factors.any { it < .5625f }, "it is tried")
        assertEquals(.5625f, factors.last(), "$factors")
        assertTrue(factors.count { it < .5625f } < 40, "${factors.count { it < .5625f }} of 300")
        val glass = GlassQualityGovernor()
        glass.draw(t, 300, { 200f * glass.factor * glass.factor })
        assertTrue(glass.factor < .5625f, "where the glass takes the time it stays: ${glass.factor}")
    }

    @Test fun theLadderEndsAtTheRenderersFloor() {
        assertEquals(1f, GlassQualityLadder.first())
        assertEquals(0.25f, GlassQualityLadder.last())
        GlassQualityLadder.toList().zipWithNext { a, b -> assertTrue(b / a in 0.74f..0.79f, "$a to $b") }
    }
}
