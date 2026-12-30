package com.wexpa.liquidglass

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A control's bubble comes up, travels and goes down as iOS 27's do: a small one with a bounce, a large one without. */
class GlassBubbleLiftTest {
    private val density = 3f

    private inner class Control(track: DpSize, rest: DpSize, held: DpSize, stops: Int) {
        val controller = GlassPoseController(glassBubbleSpec(GlassBubbleTravel(track.height, rest, held, 9.dp)))
        val bar = glassBubbleTrackOf(Density(density), track, rest, held, stops)
        private val extents = GlassPoseExtents()
        var t = 0.0

        init { controller.attach(bar, null, null, 0f); controller.snapToRest(0) }

        fun frame(): Pair<Float, Float> {
            t += 1 / 60.0
            controller.advanceFrameTo(t.toFloat())
            controller.extents(extents)
            return extents.height / density to extents.width / density
        }

        fun frames(n: Int) = List(n) { frame() }
        fun down() = controller.pointerDown(controller.centreX, bar.centreY, t, eligible = true)
        fun trip() = (controller.centreX - bar.centreOf(0)) / (bar.centreOf(1) - bar.centreOf(0))
    }

    private fun switch() = Control(DpSize(63.dp, 28.dp), DpSize(37.dp, 24.dp), DpSize(57.7.dp, 38.4.dp), 2)
    private fun segments() = Control(DpSize(348.dp, 45.dp), DpSize(112.dp, 41.dp), DpSize(137.dp, 57.dp), 3)

    @Test fun aSmallOnePassesItsSizeAndComesBackBothWays() {
        val c = switch(); c.down()
        val up = c.frames(60).map { it.first }
        assertEquals(40f, up.max(), .4f, "the highest (measured 39.9 dp): $up")
        assertEquals(38.4f, up.last(), .2f, "held")
        c.controller.pointerUp(0)
        val fall = c.frames(60).map { it.first }
        assertEquals(23.3f, fall.min(), .3f, "the lowest (measured 23.3 dp): $fall")
        assertEquals(24f, fall.last(), .05f)
        assertTrue(c.controller.isIdle, "it sleeps once it is there")
    }

    @Test fun aLargeOnePassesNeither() {
        val c = segments(); c.down()
        val up = c.frames(60)
        assertEquals(57f, up.maxOf { it.first }, .15f, "height: $up")
        assertEquals(137f, up.last().second, .5f, "width")
        // Half of its growth 67 ms after it began (measured 60 to 75), however long it waited for the hold.
        val half = up.indexOfFirst { it.first > 49f } - up.indexOfFirst { it.first > 41.02f } + 1
        assertTrue(half in 4..5, "half grown $half frames after it began: ${up.map { it.first }}")
        c.controller.pointerUp(0)
        assertTrue(c.frames(60).minOf { it.first } > 40.9f, "it does not shrink under its size")
        assertTrue(c.controller.isIdle)
    }

    /** Settings > VPN > Proxy, 30 pictures of taps, read against the share of the way: its height all along, its width from the middle on. */
    @Test fun aTapKeepsALargeOneUpUntilItIsNearlyThere() {
        val c = segments(); c.controller.retarget(1)
        val seen = List(60) { val (h, w) = c.frame(); Triple(c.trip(), h, w) }
        println("LIFT ${seen.joinToString { "%.2f %.1f %.1f".format(it.first, it.second, it.third) }}")
        fun at(share: Float, of: (Triple<Float, Float, Float>) -> Float): Float {
            val i = seen.indexOfFirst { it.first >= share }; val a = seen[i - 1]; val b = seen[i]
            return of(a) + (of(b) - of(a)) * (share - a.first) / (b.first - a.first)
        }
        for ((share, height) in listOf(.16f to 47f, .37f to 49.7f, .47f to 50.3f, .63f to 49.7f, .69f to 49.2f, .74f to 48.7f, .90f to 46.3f, .93f to 45.7f, .95f to 44.3f))
            assertEquals(height, at(share) { it.second }, 1.6f, "height at $share of the way")
        for ((share, width) in listOf(.63f to 132f, .69f to 135f, .74f to 137.3f, .90f to 134f, .93f to 128f, .95f to 122f))
            assertEquals(width, at(share) { it.third }, 4f, "width at $share of the way")
        assertEquals(41f, seen.last().second, .1f); assertEquals(112f, seen.last().third, .3f); assertEquals(1f, seen.last().first, .003f)
    }

    @Test fun aSwitchTappedForSixtyMillisecondsShowsItsWholeLens() {
        val c = switch(); c.down(); val before = c.frames(4)
        c.controller.pointerUp(0); c.controller.retarget(1)
        val seen = before + c.frames(60)
        println("LIFT switch ${seen.joinToString { "%.1f".format(it.first) }}")
        assertEquals(39.4f, seen.maxOf { it.first }, .8f, "the highest (measured 39.4 dp)")
        assertEquals(24f, seen.last().first, .05f)
    }

    /** The app answers a tap a frame after the finger has lifted and the body moves in the next: that time is part of the trip, and only of a tap's. */
    @Test fun aTripBeginsWhereItsTapWas() {
        fun late(askedAt: Double, frame: Double, stepped: Float = 0f) = GlassPoseHandle(GlassPoseController()).run {
            this.askedAt = askedAt; catchUp((frame * 1e9).toLong(), stepped); assertTrue(this.askedAt.isNaN()); clock
        }
        assertEquals(.033f, late(10.0, 10.033), 1e-4f)
        assertEquals(.017f, late(10.0, 10.033, stepped = .016f), 1e-4f, "the frame's own step is not taken twice")
        assertEquals(.09f, late(10.0, 10.09), 1e-4f, "two frames of a slow phone")
        assertEquals(.1f, late(10.0, 10.25), 1e-4f, "a page that is busy answering: no more than a tenth of a second at once")
        for ((asked, frame) in listOf(Double.NaN to 10.0, 10.0 to 10.7, 10.0 to 9.9, 10.0 to 2.0)) assertEquals(0f, late(asked, frame), "asked at $asked, drawn at $frame")
    }

    /** What the app sets, no finger asked for: a plain thumb goes there. */
    @Test fun aValueTheAppSetsLiftsNothing() {
        val c = switch(); c.controller.liftsTrips = false; c.controller.retarget(1)
        assertTrue(c.frames(60).all { it.first < 24.05f && it.first > 23.95f })
        assertEquals(1f, c.trip(), .01f)
    }

    /** At the top of its bounce it stands still for a moment and must not fall asleep there. */
    @Test fun itStaysAwakeUntilItIsStill() {
        val c = switch(); c.down()
        val asleep = List(60) { val h = c.frame().first; h to c.controller.isIdle }.filter { it.second }
        assertTrue(asleep.all { kotlin.math.abs(it.first - 38.4f) < .1f }, "$asleep")
        c.controller.pointerUp(0)
        val after = List(90) { val h = c.frame().first; h to c.controller.isIdle }.filter { it.second }
        assertTrue(after.isNotEmpty() && after.all { kotlin.math.abs(it.first - 24f) < .05f }, "$after")
    }
}
