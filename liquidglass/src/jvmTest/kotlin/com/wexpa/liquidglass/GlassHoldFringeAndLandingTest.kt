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
}
