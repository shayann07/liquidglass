package com.wexpa.liquidglass

import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A press on the tab that is already selected ([GlassPoseSpec.selectedPressSeconds]) against iOS 27.4 with a recorded finger
 * (iPhone 13, 27 December 2026): clock-held-dark for the hold, clock-short-dark tap 18 for the 61 ms tap. Clock bar, 3 px/dp.
 */
class GlassSelectedPressTest {
    private val bar = run {
        val height = 186f; val density = 3f; val half = height / 2f - 12f
        GlassSelectorBar(1044f, height, 41.4f, 4, height / 2f, 149.5f, half, max(half, height / 2f - density), half, 149.5f, density, 1044f)
    }
    private fun controller(tab: Int) = GlassPoseController(GlassPoseSpec.Calm).also { it.attach(bar, null, null); it.snapToRest(tab) }
    private fun GlassPoseController.down(tab: Int, t: Double) { pointerDown(bar.centreOf(tab), bar.centreY, t, true); retarget(tab) }

    @Test fun aHoldOnTheSelectedTabFormsAtOnce() {
        val c = controller(0); c.down(0, 0.0)
        c.advanceFrameTo(.03f); assertEquals(0f, c.formation, .02f)
        // iOS's lens is half as bright as in the hold 78-103 ms after the touch, ours was at 125 and more.
        c.advanceFrameTo(.105f); assertTrue(c.formation > .5f, "formation ${c.formation} at 105 ms")
        c.advanceFrameTo(.3f); assertTrue(c.isHeld && c.formation > .97f)
    }

    @Test fun aShortTapOnTheSelectedTabShowsALensForAMoment() {
        val c = controller(3); val e = GlassPoseExtents(); c.down(3, 0.0)
        val lens = mutableListOf<Pair<Int, Float>>(); var lifted = false; var peak = 0f
        for (i in 1..60) {
            val t = i / 60.0
            if (!lifted && t > .061) { c.pointerUp(3); lifted = true }
            c.advanceFrameTo(t.toFloat()); c.extents(e); peak = max(peak, c.formation)
            if (e.bottom - e.top > 190f) lens += (t * 1000).toInt() to (e.bottom - e.top)
        }
        // iOS: past the bar's edges from 104 to 271 ms, 206-210 px tall, three quarters of a hold's light.
        assertTrue(lens.first().first in 85..135 && lens.last().first in 215..290, "a lens from ${lens.first().first} to ${lens.last().first} ms")
        assertTrue(lens.maxOf { it.second } in 200f..214f, "${lens.maxOf { it.second }} px tall")
        assertTrue(peak in .7f..(.82f), "formation $peak")
        assertEquals(GlassPoseMode.Rest, c.mode); assertFalse(c.isHeld)
    }

    @Test fun tapsAndHoldsOnOtherTabsWaitAsBefore() {
        val now = controller(0); val before = GlassPoseController(GlassPoseSpec.Calm.copy(selectedPressSeconds = 0f, selectedTapSeconds = 0f))
        before.attach(bar, null, null); before.snapToRest(0)
        for (c in listOf(now, before)) c.down(2, 0.0)
        for (i in 1..60) {
            val t = i / 60f
            if (i == 4) for (c in listOf(now, before)) c.pointerUp(2)
            for (c in listOf(now, before)) c.advanceFrameTo(t)
            assertEquals(before.centreX, now.centreX, 0f); assertEquals(before.formation, now.formation, 0f)
        }
    }

    @Test fun anotherTabTappedRightAfterDoesNotFindAHeldLens() {
        val c = controller(0); c.down(0, 0.0); c.advanceFrameTo(.06f); c.pointerUp(0); c.advanceFrameTo(.12f)
        assertTrue(c.isHeld)
        c.down(2, .13); assertFalse(c.isHeld)
        c.advanceFrameTo(.18f); c.pointerUp(2)
        for (i in 12..90) c.advanceFrameTo(i / 60f)
        assertEquals(bar.centreOf(2), c.centreX, .5f); assertEquals(GlassPoseMode.Rest, c.mode)
    }

    /**
     * A list under the bar took the finger just after it touched the selected tab: no lens may form after that. What the press had
     * begun does not stop dead: it moves on for one frame, only falls from there, and is below where it was after a tenth of a second.
     */
    @Test fun aCancelledPressRaisesNoLens() {
        for (cancelledAt in listOf(.02, .06, .1)) {
            val c = controller(0); c.down(0, 0.0); c.advanceFrameTo(cancelledAt.toFloat())
            c.cancel(0); assertFalse(c.isHeld); val left = c.formation
            var last = 0f
            for (i in 1..60) {
                c.advanceFrameTo((cancelledAt + i / 60.0).toFloat()); assertFalse(c.isHeld)
                if (i > 1) assertTrue(c.formation <= last, "cancelled at $cancelledAt s, frame $i: formation ${c.formation} after $last")
                if (i > 6) assertTrue(c.formation <= left, "cancelled at $cancelledAt s, frame $i: formation ${c.formation}, $left when it was cancelled")
                last = c.formation
            }
            assertEquals(GlassPoseMode.Rest, c.mode); assertTrue(c.isIdle)
        }
        // A tap's lens that waits to go is taken back as well.
        val c = controller(0); c.down(0, 0.0); c.advanceFrameTo(.06f); c.pointerUp(0); c.advanceFrameTo(.12f); assertTrue(c.isHeld)
        c.cancel(0); assertFalse(c.isHeld)
    }

    /** However long the tap's lens stays, the frame loop may not sleep before it has gone. */
    @Test fun aLensThatWaitsToGoKeepsTheFramesComing() {
        val c = GlassPoseController(GlassPoseSpec.Calm.copy(selectedTapSeconds = 1f)); c.attach(bar, null, null); c.snapToRest(0)
        c.down(0, 0.0); c.advanceFrameTo(.02f); c.pointerUp(0)
        for (i in 2..58) { c.advanceFrameTo(i / 60f); assertFalse(c.isIdle, "asleep at $i frames") }
        for (i in 59..150) c.advanceFrameTo(i / 60f)
        assertFalse(c.isHeld); assertTrue(c.isIdle)
    }

    @Test fun aSelectionFromOutsideEndsTheShortTapsLens() {
        val c = controller(0); c.down(0, 0.0); c.advanceFrameTo(.06f); c.pointerUp(0); c.advanceFrameTo(.12f)
        c.retarget(1); assertFalse(c.isHeld)
        for (i in 8..90) c.advanceFrameTo(i / 60f)
        assertEquals(bar.centreOf(1), c.centreX, .5f)
    }
}
