package com.wexpa.liquidglass

import kotlin.test.Test
import kotlin.test.assertTrue

/** What `Calm()`'s dark hold does as it starts (#107) and how its thrown lens lands (#95). */
class GlassHoldFringeAndLandingTest {
    private val bar = GlassSelectorBar(834f, 186f, 21.75f, 3, 93f, 142.5f, 80f, 90f, 150f, 150f, 3f, 800f)

    /** #107: the rim's colours of a hold stand widest as the lens forms (iOS 34.83-35.05 s of IMG_6756) and settle by 0.4 s. */
    @Test
    fun aHoldStartsWithAWiderFringe() {
        fun fringes(spec: GlassPoseSpec): List<Float> {
            val c = GlassPoseController(spec)
            c.attach(bar, null, null); c.snapToRest(1)
            c.pointerDown(bar.centreOf(1), bar.centreY, 0.0, true)
            return List(120) { i -> c.advanceFrameTo((i + 1) / 60f); c.holdFringe }
        }
        val now = fringes(GlassPoseSpec.Calm)
        val settled = now.last()
        val peak = now.indexOf(now.max())
        println("HOLD_FRINGE peak=${now.max()} at=${peak / 60f} settled=$settled")
        assertTrue(settled > 0f, "a settled hold lost its warm rim")
        assertTrue(now.max() > settled * 1.2f, "no overshoot: ${now.max()} then $settled")
        assertTrue(now.drop(peak + 30).all { it in settled - .02f..settled + .02f }, "still settling half a second after its peak")
        assertTrue(fringes(GlassPoseSpec.CalmWallLanding).all { it == 0f }, "the older spec changed")
    }

    /** #95: a throw's trailing edge lands as far past its rest from any stretch, and one let go slowly hardly passes it. */
    @Test
    fun theTrailingEdgeLandsByTheThrowsSpeed() {
        fun past(from: Float, speed: Float): Float {
            val c = GlassPoseController(GlassPoseSpec.Calm)
            c.attach(bar, null, null); c.snapToRest(1)
            c.pointerDown(bar.centreOf(1), bar.centreY, 0.0, true)
            c.advanceTo(.8f, .9f); c.beginDrag(bar.centreOf(1), bar.centreY)
            val end = bar.centreOf(2) - from
            val start = bar.centreOf(1)
            val steps = ((end - start) / speed * 120).toInt().coerceAtLeast(2)
            for (i in 1..steps) {
                val t = .8f + i / 120f
                c.pointerMove(start + (end - start) * i / steps, bar.centreY, t.toDouble()); c.advanceFrameTo(t)
            }
            c.pointerUp(2)
            val e = GlassPoseExtents()
            val left = List(180) { i -> c.advanceFrameTo(.8f + steps / 120f + i / 120f); c.extents(e); e.left }
            c.advanceTo(6f); c.extents(e)
            return left.max() - e.left
        }
        val slow = past(100f, 1050f)
        val fast = listOf(20f, 60f, 100f).map { past(it, 3600f) }
        println("THROW_LANDING slow=$slow fast=$fast")
        assertTrue(slow < 20f, "a slow release bounces $slow px past its rest (iOS 10)")
        assertTrue(fast.all { it in 25f..50f }, "fast throws land $fast px past their rest (iOS 37-42)")
    }

    /**
     * A lens thrown against the bar's end is squashed there and springs back (docs/2, nine right-end throws, 26 December): iOS's
     * pill is 176-187 px at its tallest near 0.3 s, 160 again from 0.57 s, and dark by 0.25 s. A flick (0.20-0.36 s from touch to lift)
     * leaves it 97-128 px at its lowest, but for one slower one; after a longer hold it is 141-165 px at 0.13 s. One let go still is not squashed.
     */
    @Test
    fun aThrowIsSquashedAtTheEndAndSpringsBack() {
        fun heights(spec: GlassPoseSpec, thrown: Boolean, hold: Float = .8f): Pair<List<Float>, List<Float>> {
            val c = GlassPoseController(spec)
            c.attach(bar, null, null); c.snapToRest(1)
            c.pointerDown(bar.centreOf(1), bar.centreY, 0.0, true)
            c.advanceTo(hold, .9f); c.beginDrag(bar.centreOf(1), bar.centreY)
            val steps = if (thrown) 8 else 120
            for (i in 1..steps) {
                val t = hold + i / 120f
                c.pointerMove(bar.centreOf(1) + (bar.slotWidth - 40f) * (i.toFloat() / steps).coerceAtMost(1f), bar.centreY, t.toDouble())
                c.advanceFrameTo(t)
            }
            val up = hold + steps / 120f + if (thrown) 0f else .5f
            c.advanceFrameTo(up); c.pointerUp(2)
            val e = GlassPoseExtents()
            val looks = ArrayList<Float>()
            val out = List(150) { i -> c.advanceFrameTo(up + (i + 1) / 120f); c.extents(e); looks += c.holdLook; e.height }
            c.advanceTo(up + 4f)
            assertTrue(c.isIdle, "a landed lens keeps asking for frames")
            return out to looks
        }
        val (h, look) = heights(GlassPoseSpec.Calm, true, .2f)
        val rest = h.last()
        val low = h.min(); val lowAt = h.indexOf(low)
        val high = h.drop(lowAt).max(); val highAt = lowAt + h.drop(lowAt).indexOf(high)
        println("THROW_SQUASH flick rest=$rest low=$low at=${lowAt / 120f} high=$high at=${highAt / 120f} look.25=${look[30]}")
        assertTrue(low - DRAWN_GAP in 97f..128f, "a flick is squashed to ${low - DRAWN_GAP} px (iOS 97-128)")
        assertTrue(lowAt / 120f in .05f..0.17f, "squashed at ${lowAt / 120f} s")
        assertTrue(high in rest + 6f..rest + 27f, "springs back to $high px, resting $rest (iOS 16-27 over)")
        assertTrue(highAt / 120f in .25f..0.42f, "tallest at ${highAt / 120f} s")
        assertTrue(look[30] < .15f, "the fill is still ${look[30]} glass 0.25 s after the lift")

        val held = heights(GlassPoseSpec.Calm, true).first
        val unsquashed = heights(GlassPoseSpec.Calm.copy(releaseSquash = 0f, releaseSquashHeld = 0f), true).first
        println("THROW_SQUASH held .13=${held[15]} .3=${held[35]} without .13=${unsquashed[15]} .3=${unsquashed[35]}")
        assertTrue(held[15] - DRAWN_GAP in 141f..165f, "a held throw is ${held[15] - DRAWN_GAP} px at 0.13 s (iOS 141-165)")
        assertTrue(held[15] < unsquashed[15] - 5f, "a held throw is not squashed")
        assertTrue(heights(GlassPoseSpec.Calm, false).first.let { it.min() > it.last() - 2f }, "a still release is squashed")
        assertTrue(heights(GlassPoseSpec.CalmWallLanding, true).first.let { it.min() > it.last() - 2f }, "the older spec changed")
    }

    private companion object {
        /** How much shorter the drawn pill is than the outline 0.1-0.15 s after the lift, px (replay of docs/2, 26 December). */
        const val DRAWN_GAP = 10f
    }
}
