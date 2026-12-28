package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A held lens under a moving finger ([GlassPoseSpec.heldRecoilGain]) against iOS 27.4 with a recorded finger (Clock app, iPhone
 * 13, 27 December 2026, clock-held-dark): px at 3 px/dp, x from the bar's left end. Every expected figure is iOS's.
 */
class GlassHeldRecoilTest {
    /** The Clock bar: 348 x 62 dp, four tabs, 13.8 dp item inset, 99.7 dp pill, 4 dp pill inset. */
    private val bar = run {
        val width = 1044f; val height = 186f; val inset = 41.4f; val density = 3f
        val rest = 149.5f; val half = height / 2f - 12f
        GlassSelectorBar(width, height, inset, 4, height / 2f, rest, half, max(half, height / 2f - density), half, rest, density, width)
    }

    private class Shape(val t: Double, val left: Float, val right: Float, val height: Float) { val width get() = right - left }

    /** Holds [from] for 0.7 s, drags to [to] in [seconds], and stays for [stay] seconds; time from the finger's stop. */
    private fun stroke(from: Float, to: Float, seconds: Double, hz: Int = 60, stay: Double = 1.0): List<Shape> {
        val c = GlassPoseController(GlassPoseSpec.Calm)
        c.attach(bar, null, null); c.snapToRest(bar.nearestTabTo(from))
        c.pointerDown(from, bar.centreY, 0.0, true)
        val out = mutableListOf<Shape>(); val e = GlassPoseExtents(); val start = .7; val stop = start + seconds
        var event = 1; var dragging = false
        for (frame in 1..((stop + stay) * hz).toInt()) {
            val now = frame / hz.toDouble()
            while (event / 120.0 <= now) {
                val t = event++ / 120.0
                if (t <= start || t > stop + 1 / 120.0) continue
                val x = from + (to - from) * ((t - start) / seconds).coerceAtMost(1.0).toFloat()
                if (!dragging) { dragging = true; c.beginDrag(from, bar.centreY) }
                c.pointerMove(x, bar.centreY, t)
            }
            c.advanceFrameTo(now.toFloat()); c.extents(e)
            out += Shape(now - stop, e.left, e.right, e.bottom - e.top)
        }
        return out
    }

    private fun GlassSelectorBar.nearestTabTo(x: Float) = (0 until count).minBy { abs(centreOf(it) - x) }

    @Test fun aFastStrokeThatStopsAtAnEndSquashesTheLens() {
        for ((a, b) in listOf(0 to 3, 3 to 0)) {
            val s = stroke(bar.centreOf(a), bar.centreOf(b), .3); val rest = s.last()
            val inner = { q: Shape -> if (b > a) q.left - rest.left else rest.right - q.right }
            val outer = { q: Shape -> if (b > a) q.right - rest.right else rest.left - q.left }
            val after = s.filter { it.t > 0 }; val deepest = after.maxBy(inner)
            assertTrue(inner(deepest) in 36f..52f, "$a to $b: the inner end runs ${inner(deepest)} px past its place; iOS 39-47")
            assertTrue(deepest.t in .22..42e-2, "$a to $b: deepest at ${deepest.t} s; iOS 0.30-0.35")
            assertTrue(after.filter { it.t > .15 }.all { abs(outer(it)) < 6f }, "$a to $b: the outer end stays; iOS within 4 px")
            assertTrue(after.maxOf { it.height } - rest.height in 10f..34f, "$a to $b: taller by ${after.maxOf { it.height } - rest.height}; iOS 13 to 34")
            assertTrue(s.filter { it.t in -.1..0.05 }.maxOf { it.width } - rest.width in 38f..62f, "$a to $b: wider in the stroke; iOS 45-57")
        }
    }

    @Test fun aLensHeldFarPastAnEndIsWholeAgainAndCoversItsTab() {
        // Clock-throws-dark, finger 145 px past either end: 356 px wide 0.8 s after the stop, the lens 15 px further out than on
        // the tab. 40 and 250 px are not in the recordings; they hold because the travel past the tab is bounded.
        for (end in listOf(0, 3)) for (past in listOf(40f, 110f, 250f)) {
            val out = if (end == 0) -1f else 1f; val tab = bar.centreOf(end)
            val on = stroke(bar.centreOf(1 + end / 3), tab, .3, stay = 2.0).last()
            val s = stroke(bar.centreOf(1 + end / 3), tab + out * past, .3, stay = 2.0); val rest = s.last()
            assertTrue(abs(rest.width - on.width) < 1f, "tab $end, $past px past: ${rest.width} px wide against ${on.width} on the tab")
            assertTrue(s.filter { it.t > 1.0 }.all { abs(it.width - on.width) < 3f }, "tab $end, $past px past: whole a second after the stop")
            val moved = out * ((rest.left + rest.right) - (on.left + on.right)) / 2f
            assertTrue(moved in 5f..17f, "tab $end, $past px past: the lens stands $moved px further out; iOS 15")
            // The resting pill holds the label with room to spare: iOS's lens leaves its inner 9 px bare at most.
            val pill = tab - out * 149.5f; val inner = if (out > 0) rest.left else rest.right
            assertTrue(out * (inner - pill) < 14f, "tab $end, $past px past: the inner end is ${out * (inner - pill)} px inside the pill")
        }
    }

    /** The recoil runs on after the lift, on top of the landing. A finger that comes back meanwhile, on the lens or on another tab,
     * finds the lens where it is: neither edge may hop in the frame of the touch (up to 32 px in 1/120 s while the recoil was only
     * taken off). */
    @Test fun aTouchRightAfterAThrowFindsTheLensWhereItIs() {
        for (wait in listOf(1, 4, 12)) for (regrab in listOf(true, false)) {
            val c = GlassPoseController(GlassPoseSpec.Calm); val e = GlassPoseExtents()
            c.attach(bar, null, null); c.snapToRest(0)
            val from = bar.centreOf(0); val to = bar.centreOf(3)
            c.pointerDown(from, bar.centreY, 0.0, true)
            var left = 0f; var right = 0f
            for (frame in 1..68 + wait) {
                val t = frame / 120.0
                if (frame in 49..68) c.pointerMove(from + (to - from) * (frame - 48) / 20f, bar.centreY, t)
                if (frame == 68) c.pointerUp(3)
                if (frame == 68 + wait) {
                    c.extents(e); left = e.left; right = e.right
                    c.pointerDown(if (regrab) c.centreX else from, bar.centreY, t, true)
                    if (!regrab) c.retarget(0)
                    c.extents(e)
                    assertTrue(abs(e.left - left) < .5f && abs(e.right - right) < .5f, "$wait frames, regrab $regrab: the touch itself moves the lens")
                }
                c.advanceFrameTo(t.toFloat())
            }
            c.extents(e)
            if (regrab) assertTrue(abs(e.left - left) < 8f && abs(e.right - right) < 8f,
                "$wait frames after the lift: ${e.left - left} and ${e.right - right} px in one frame")
        }
    }

    @Test fun aSlowStopGivesALittleBetweenTabsToo() {
        // 344 to 584 px of the screen in 0.78 s, between tabs: iOS's inner end 7 px past its place.
        val s = stroke(281f, 521f, .78); val rest = s.last()
        val inner = s.filter { it.t > 0 }.maxOf { it.left - rest.left }
        assertTrue(inner in 3f..11f, "$inner px")
    }

    @Test fun aTurnDoesNotJumpAndTheFrameRateDoesNotMatter() {
        val c = GlassPoseController(GlassPoseSpec.Calm)
        c.attach(bar, null, null); c.snapToRest(0); c.pointerDown(bar.centreOf(0), bar.centreY, 0.0, true)
        val e = GlassPoseExtents(); var last = Float.NaN; var worst = 0f
        for (i in 1..960) {
            val t = i / 480.0
            // 0.5 s there and back at up to about 2000 px/s, from 0.6 s on.
            if (t > .6) { if (i % 4 == 0) {
                val x = bar.centreOf(0) + 330f * (1f - kotlin.math.cos((t - .6) * 2 * Math.PI / .5).toFloat())
                if (t < .6 + 1.1 * 4 / 480) c.beginDrag(bar.centreOf(0), bar.centreY)
                c.pointerMove(x, bar.centreY, t)
            } }
            c.advanceFrameTo(t.toFloat()); c.extents(e); val w = e.right - e.left
            if (t > .7 && !last.isNaN()) worst = max(worst, abs(w - last)); last = w
        }
        assertTrue(worst < 4f, "the width moves at most $worst px in 1/480 s")
        val slow = stroke(bar.centreOf(0), bar.centreOf(3), .3, 60); val fast = stroke(bar.centreOf(0), bar.centreOf(3), .3, 120)
        for (q in slow) { val p = fast.minBy { abs(it.t - q.t) }; if (abs(p.t - q.t) < 1e-6) assertTrue(abs(p.width - q.width) < 2.5f, "${q.t}: ${p.width} against ${q.width}") }
    }
}
