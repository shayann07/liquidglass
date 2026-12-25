package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Both ends of a tapped lens against iOS 27 (#247), in px of the recorded three-tab bar (834 x 186 px, tabs at 154,
 * 416.5 and 679), read on the row under the labels where no ink crosses the lens. Times are milliseconds from the first
 * frame the bar brightens, which is one 60 Hz frame after the touch. The two-tab readings are the mean of eight to ten taps, the
 * one-tab readings of the taps of the same recording; the taps repeat to 1-2 px.
 */
class GlassTapRecoilTest {
    private val phone = GlassSelectorBar(834f, 186f, 24f, 3, 93f, 142.5f, 81f, 90f, 150f, 112.5f, 3f, 700f)
    private val fiveTabs = GlassSelectorBar(1044f, 186f, 41f, 5, 93f, 125.55f, 81f, 90f, 150f, 112.5f, 3f, 700f)

    private val twoTabTrailing = listOf(0 to 27f, 17 to 65f, 50 to 179f, 67 to 215f, 83 to 263f, 100 to 303f, 117 to 337f, 183 to 422f, 200 to 436f,
        217 to 450f, 250 to 476f, 300 to 519f, 350 to 547f, 400 to 565f, 467 to 570f, 533 to 565f, 600 to 556f, 667 to 547f,
        800 to 537f)
    private val twoTabLeading = listOf(0 to 316f, 17 to 358f, 33 to 394f, 50 to 478f, 67 to 538f, 83 to 592f, 133 to 721f, 150 to 751f, 183 to 796f,
        200 to 810f, 217 to 824f, 250 to 826f, 300 to 827f, 350 to 822f, 400 to 823f, 467 to 822f, 533 to 821f, 667 to 820f,
        800 to 821f)
    private val oneTabTrailing = listOf(0 to 21f, 17 to 50f, 200 to 212f, 217 to 217f, 250 to 235f, 300 to 260f, 350 to 277f, 400 to 287f, 467 to 290f,
        533 to 288f, 600 to 285f, 667 to 280f, 800 to 275f)
    private val oneTabLeading = listOf(0 to 303f, 17 to 330f, 33 to 358f, 100 to 483f, 117 to 505f, 133 to 524f, 150 to 539f, 183 to 561f, 200 to 569f,
        217 to 573f, 250 to 572f, 300 to 568f, 350 to 563f, 400 to 560f, 600 to 559f, 800 to 559f)

    /** Left and right end each 1/960 s from the touch, the finger lifted after 17 ms. */
    private fun trace(spec: GlassPoseSpec, bar: GlassSelectorBar, from: Int, to: Int): List<FloatArray> {
        val c = GlassPoseController(spec)
        c.attach(bar, null, null); c.snapToRest(from)
        c.pointerDown(bar.centreOf(to), bar.centreY, 0.0, true); c.retarget(to)
        val e = GlassPoseExtents()
        return (0..960).map { i ->
            c.advanceTo(i / 960f)
            if (i == 16) c.pointerUp(to)
            assertFalse(c.solverFailed)
            c.extents(e)
            floatArrayOf(e.left, e.right)
        }
    }

    private fun misses(trace: List<FloatArray>, edge: Int, recorded: List<Pair<Int, Float>>, ms: IntRange) =
        recorded.filter { it.first in ms }.map { (t, x) -> trace[((t / 1000f + 1f / 60f) * 960f + .5f).toInt()][edge] - x }

    private fun rms(values: List<Float>) = sqrt(values.map { it * it }.average())

    @Test fun bothEndsFollowTheRecordedTaps() {
        for ((name, to, ends) in listOf(
            Triple("two-tab", 2, twoTabTrailing to twoTabLeading), Triple("one-tab", 1, oneTabTrailing to oneTabLeading))) {
            fun scores(spec: GlassPoseSpec) = trace(spec, phone, 0, to).let { run ->
                listOf(0..239, 240..399, 400..800).map { rms(misses(run, 0, ends.first, it) + misses(run, 1, ends.second, it)) }
            }
            val calm = scores(GlassPoseSpec.Calm)
            println("TAP_ENDS $name transit/settle/landing rms $calm")
            // One iOS one-tab tap lies 1-4 px from the median of the others (one of six 10), so ours has to stay close.
            assertTrue(calm[0] < if (to == 1) 9.0 else 18.0, "$name in transit $calm")
            assertTrue(calm[1] < 12.0, "$name settling $calm")
            assertTrue(calm[2] < 5.0, "$name landing $calm")
            // Without the recoil the trailing end stops at its rest: the landing gate must see that.
            assertTrue(scores(GlassPoseSpec.Calm.copy(tapRecoilGain = 0f))[2] > 8.0, "$name landing gate is blind")
        }
    }

    @Test fun theRecoilMovesOnlyTheTrailingEndAndStopsGrowingPastTwoSlots() {
        // Past the trailing end's rest: 32 px on two tabs, 16 on one, and 27 on the four-slot trip of a five-tab bar.
        for ((bar, from, to, past) in listOf(Trip(phone, 0, 2, 32f), Trip(phone, 0, 1, 16f), Trip(fiveTabs, 4, 0, 27f))) {
            val run = trace(GlassPoseSpec.Calm, bar, from, to)
            val right = to > from
            val rest = bar.centreOf(to) + (if (right) -1f else 1f) * bar.baseHalfWidth
            val lead = bar.centreOf(to) + (if (right) 1f else -1f) * bar.baseHalfWidth
            val deepest = run.maxOf { if (right) it[0] - rest else rest - it[1] }
            assertEquals(past, deepest, 6f, "$from to $to: trailing end past its rest")
            // From .45 s: a one-tab leading end is still 6 px out at .417 s, where iOS's is 1. A faster spine fall mends that but
            // breaks the paired landing shape in GlassTapPhaseReferenceTest.
            for (i in 432..960) assertEquals(lead, run[i][if (right) 1 else 0], 5f, "$from to $to: leading end at ${i / 960f} s")
        }
    }

    @Test fun aQuickTapsBubbleStaysAtThePillsHeight() {
        // iOS: a finger lifted within a frame or two leaves the bubble 157-164 px tall, the resting pill's 162; a press of 50 ms or
        // more raises it to the bar's height, 180-190 px on a 186 px bar.
        fun tallest(press: Float): Float {
            val c = GlassPoseController(GlassPoseSpec.Calm)
            c.attach(phone, null, null); c.snapToRest(0)
            c.pointerDown(phone.centreOf(2), phone.centreY, 0.0, true); c.retarget(2)
            c.advanceTo(press); c.pointerUp(2)
            val e = GlassPoseExtents()
            return (0..960).maxOf { i -> c.advanceTo(press + i / 960f); c.extents(e); e.height }
        }
        assertTrue(tallest(.017f) <= 168f, "17 ms press: ${tallest(.017f)}")
        assertTrue(tallest(.05f) >= 180f, "50 ms press: ${tallest(.05f)}")
    }

    @Test fun aOneTabBubbleIsAsLongForAQuickTapAndNeverLongerThanATwoTabOne() {
        // iOS, 17 ms press on this bar: 359 px at its widest over one tab, 374 over two.
        fun widest(to: Int, press: Float): Float {
            val c = GlassPoseController(GlassPoseSpec.Calm)
            c.attach(phone, null, null); c.snapToRest(0)
            c.pointerDown(phone.centreOf(to), phone.centreY, 0.0, true); c.retarget(to)
            c.advanceTo(press); c.pointerUp(to)
            val e = GlassPoseExtents()
            return (0..960).maxOf { i -> c.advanceTo(press + i / 960f); c.extents(e); e.width }
        }
        for (press in listOf(.017f, .025f, .04f, .06f)) {
            val one = widest(1, press); val two = widest(2, press)
            println("TAP_WIDTH press=$press one=$one two=$two")
            assertTrue(one in 330f..359f, "press $press: one-tab bubble $one")
            assertTrue(two > one + 5f, "press $press: one-tab $one, two-tab $two")
        }
    }

    private data class Trip(val bar: GlassSelectorBar, val from: Int, val to: Int, val past: Float)

    @Test fun aFourSlotLensStaysNearTheRecordedWidth() {
        // iOS: 295 px early, 304 at its widest, on a 251 px pill. The law before #247 reached 437.
        val run = trace(GlassPoseSpec.Calm, fiveTabs, 4, 0)
        val widest = run.maxOf { it[1] - it[0] }
        assertTrue(widest in 290f..360f, "four-slot lens at its widest: $widest")
    }

    @Test fun anotherTouchDuringTheRecoilNeverJumps() {
        val e = GlassPoseExtents()
        for (at in listOf(.30f, .45f, .60f)) for (action in listOf("retarget", "hold", "drag")) {
            val c = GlassPoseController(GlassPoseSpec.Calm)
            c.attach(phone, null, null); c.snapToRest(0); c.retarget(2)
            c.advanceTo(at); c.extents(e)
            var left = e.left; var right = e.right
            when (action) {
                "retarget" -> c.retarget(1)
                "hold" -> c.pointerDown(phone.centreOf(2), phone.centreY, at.toDouble(), true)
                else -> { c.pointerDown(phone.centreOf(2), phone.centreY, at.toDouble(), true); c.beginDrag(phone.centreOf(2), phone.centreY) }
            }
            for (i in 1..480) {
                c.advanceTo(at + i / 960f); c.extents(e)
                assertTrue(abs(e.left - left) < 4f && abs(e.right - right) < 4f, "$action at $at s jumps in step $i")
                left = e.left; right = e.right
            }
            if (action != "retarget") c.pointerUp(2)
            c.advanceTo(at + 1f); c.advanceTo(at + 1.5f); c.advanceTo(at + 2f); c.advanceTo(at + 2.5f)
            val to = if (action == "retarget") 1 else 2
            assertEquals(phone.centreOf(to), c.centreX, .2f, "$action at $at s settles")
            assertTrue(c.isIdle, "$action at $at s goes idle")
        }
    }
}
