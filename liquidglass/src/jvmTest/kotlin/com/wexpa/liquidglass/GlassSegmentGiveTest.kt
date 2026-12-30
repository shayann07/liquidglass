package com.wexpa.liquidglass

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A segmented control [width] wide with [count] segments and nothing drawn: its bubble's sizes and motion, as [GlassTabBar] works them out from the style. */
internal class GlassSegmentHold(count: Int, width: Dp, private val density: Float = 3f) {
    private val style = GlassTabBarStyle.Segmented()
    private val units = Density(density)
    private val slot = (glassTabBarGeometry(units, width.value * density, style, count).slotWidth / density).dp
    val travel = glassControlTravel(style, slot)
    val track = glassSelectorBarOf(units, width.value * density, style.height.value * density, style, count, 0f, style.selector!!)
    val controller = GlassPoseController(glassBubbleSpec(travel))
    private val extents = GlassPoseExtents()
    private var time = 0f

    fun rest(index: Int) { controller.attach(track, null, null); controller.snapToRest(index) }
    fun run(seconds: Float) = repeat((seconds * 240).toInt()) { time += 1f / 240f; controller.advanceTo(time) }
    fun down(x: Float) { controller.pointerDown(x, track.centreY, 1000.0 + time, eligible = true); run(.8f) }
    fun move(x: Float) { controller.beginDrag(x, track.centreY); controller.pointerMove(x, track.centreY, 1000.0 + time); run(1f) }
    fun size(): DpSize { controller.extents(extents); return DpSize((extents.width / density).dp, (extents.height / density).dp) }
}

/** The sizes and the give of a segmented control's thumb, which is the one bubble of the library. */
class GlassSegmentGiveTest {
    /** iOS 27: about 9 pt with the finger 72 pt past the end, 9.3 on the slider at 59. No further however far it goes, and the same both ways at any density. */
    @Test fun aThumbPulledPastTheEndGivesALittle() {
        for (density in listOf(1f, 3f)) for ((end, way) in listOf(0 to -1f, 2 to 1f)) {
            val hold = GlassSegmentHold(3, 300.dp, density)
            hold.rest(end)
            val home = hold.track.centreOf(end)
            fun given() = way * (hold.controller.centreX - home) / density
            hold.down(home)
            assertEquals(0f, given(), .1f, "held where it lies, segment $end at density $density")
            hold.move(home + way * 72f * density)
            assertEquals(9f, given(), .5f, "72 dp past segment $end at density $density")
            hold.move(home + way * 2000f * density)
            assertEquals(9.3f, given(), .3f, "2000 dp past segment $end at density $density")
        }
    }

    /**
     * iOS 27: 2 pt round the thumb, and held 25 pt wider and 6.5 pt over the track above and below. A capsule is no narrower than it is high, so where
     * the segments are very narrow the held thumb is a disc and reaches over its neighbours.
     */
    @Test fun aHeldThumbIsTheMeasuredSizeInAnySegment() {
        for ((count, width, rest, held) in listOf(
            Case(2, 300f, DpSize(148.dp, 41.dp), DpSize(173.dp, 58.dp)),
            Case(3, 300f, DpSize(98.67.dp, 41.dp), DpSize(123.67.dp, 58.dp)),
            Case(5, 300f, DpSize(59.2.dp, 41.dp), DpSize(84.2.dp, 58.dp)),
            Case(3, 100f, DpSize(32.dp, 32.dp), DpSize(58.dp, 58.dp)),
            Case(5, 100f, DpSize(19.2.dp, 19.2.dp), DpSize(58.dp, 58.dp)),
        )) {
            val hold = GlassSegmentHold(count, width.dp)
            hold.rest(1)
            fun check(wanted: DpSize, got: DpSize, what: String) = assertTrue(
                abs(got.width.value - wanted.width.value) < .6f && abs(got.height.value - wanted.height.value) < .6f, "$count segments on $width dp, $what: $got for $wanted")
            check(rest, hold.travel.rest, "the rest it is given")
            check(held, hold.travel.held, "the held size it is given")
            check(rest, hold.size(), "at rest")
            hold.down(hold.track.centreOf(1))
            check(held, hold.size(), "held")
        }
    }

    private data class Case(val count: Int, val width: Float, val rest: DpSize, val held: DpSize)
}
