package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** What a control may decide about the one bubble: its sizes and its limits, and nothing else. */
class GlassBubbleTest {
    /** Three segments on 300 dp: iOS 27's segmented control, whose held lens was measured at 137 x 58 pt and gives 9 pt for a finger 72 pt past the end. */
    private val segments = Sizes(DpSize(300.dp, 45.dp), DpSize(112.dp, 41.dp), DpSize(137.dp, 58.dp), stops = 3)
    /** iOS 27's switch: 57.7 x 38.3 pt held over a track of 63 x 28. */
    private val switch = Sizes(DpSize(63.dp, 28.dp), DpSize(37.dp, 24.dp), DpSize(57.7.dp, 38.3.dp), stops = 2)

    private class Sizes(val track: DpSize, val rest: DpSize, val held: DpSize, val stops: Int)

    private class Hold(sizes: Sizes, across: Boolean = false) {
        val density = 3f
        val track = glassBubbleTrackOf(Density(density), sizes.track, sizes.rest, sizes.held, sizes.stops)
        val controller = GlassPoseController(glassBubbleSpec(GlassBubbleTravel(sizes.track.height, sizes.rest, sizes.held, 9.dp, across)))
        private var time = 0f
        private val extents = GlassPoseExtents()

        init { controller.attach(track, null, null); controller.snapToRest(0) }

        fun run(seconds: Float) = repeat((seconds * 240).toInt()) { time += 1f / 240f; controller.advanceTo(time) }
        fun down(x: Float, y: Float) { controller.pointerDown(x, y, 1000.0 + time, eligible = true); run(.8f) }
        fun move(x: Float, y: Float) { controller.beginDrag(x, y); controller.pointerMove(x, y, 1000.0 + time); run(1f) }
        fun size(): DpSize { controller.extents(extents); return DpSize((extents.width / density).dp, (extents.height / density).dp) }
    }

    @Test fun theTabBarsMotionIsTheBubblesOwn() = assertSame(GlassPoseSpec.Calm, glassBubbleSpec(null))

    @Test fun itRestsAndIsHeldAtTheSizesItIsGiven() {
        for ((name, sizes) in listOf("segments" to segments, "switch" to switch)) {
            val hold = Hold(sizes)
            fun check(wanted: DpSize, what: String) {
                val got = hold.size()
                assertTrue(abs(got.width.value - wanted.width.value) < .6f && abs(got.height.value - wanted.height.value) < .6f, "$name $what: $got for $wanted")
            }
            check(sizes.rest, "at rest")
            hold.down(hold.track.centreOf(0), hold.track.centreY)
            check(sizes.held, "held")
        }
    }

    @Test fun aFingerPastTheEndPullsItTheGiveAndNoFurther() {
        for ((name, sizes) in listOf("segments" to segments, "switch" to switch)) {
            val hold = Hold(sizes)
            val home = hold.track.centreOf(0)
            hold.down(home, hold.track.centreY)
            for (past in listOf(72f, 300f)) {
                hold.move(home - past * hold.density, hold.track.centreY)
                assertEquals(9f, (home - hold.controller.centreX) / hold.density, .5f, "$name, the finger $past dp past the end")
            }
        }
    }

    @Test fun itStaysOnTheMiddleOfAControlAndGrowsAboutTheFingerOnlyWhereItMay() {
        val off = 8f * 3f
        for (across in listOf(false, true)) {
            val hold = Hold(segments, across)
            hold.down(hold.track.centreOf(0), hold.track.centreY - off)
            hold.move(hold.track.centreOf(0) + 30f, hold.track.centreY - 200f)
            val moved = hold.controller.centreY - hold.track.centreY
            if (across) assertTrue(moved > 1f, "grown about the finger: $moved px") else assertEquals(0f, moved, 1e-3f)
        }
    }

    @Test fun itsPlacesLeaveTheSameMarginAllRound() {
        val track = Hold(switch).track
        assertEquals(20.5f * 3f, track.centreOf(0), .01f)
        assertEquals(42.5f * 3f, track.centreOf(1), .01f)
    }

    /** iOS 27's slider, 259 dp wide as in Settings: the switch's thumb on a track it may rest on anywhere. */
    private val slider = Sizes(DpSize(263.dp, 28.dp), DpSize(37.dp, 24.dp), DpSize(57.7.dp, 38.3.dp), stops = 0)

    @Test fun aTrackWithoutStopsHasItsEndsAndAnyPlaceBetween() {
        val track = Hold(slider).track
        track.restAt = 300f
        assertEquals(20.5f * 3f, track.firstCentre, .01f)
        assertEquals((263f - 20.5f) * 3f, track.lastCentre, .01f)
        assertEquals(300f, track.centreOf(1), 0f)
        // A new value is not a new layout: the controller keeps its body and its grasp.
        val same = glassBubbleTrackOf(Density(3f), slider.track, slider.rest, slider.held, 0)
        assertTrue(track.sameFrameAs(same))
        assertTrue(Hold(switch).track.restAt.isNaN())
    }

    @Test fun aSlidersBubbleIsTheSwitchsAndRestsWhereItIsPutDown() {
        val hold = Hold(slider)
        fun check(wanted: DpSize, what: String) {
            val got = hold.size()
            assertTrue(abs(got.width.value - wanted.width.value) < .6f && abs(got.height.value - wanted.height.value) < .6f, "$what: $got for $wanted")
        }
        hold.track.restAt = 100f * 3f
        hold.controller.snapToRest(1)
        assertEquals(300f, hold.controller.centreX, .01f)
        hold.down(300f, hold.track.centreY)
        check(slider.held, "held")
        hold.move(480f, hold.track.centreY)
        assertEquals(480f, hold.controller.centreX, 1f, "the bubble stays under the finger")
        hold.track.restAt = 480f
        hold.controller.pointerUp(1)
        hold.run(2f)
        check(slider.rest, "put down")
        assertEquals(480f, hold.controller.centreX, .5f)
        assertTrue(hold.controller.isIdle, "it does not come to rest")
    }

    @Test fun aSlidersBubbleGivesAtItsEndsWhatTheSwitchsDoes() {
        val hold = Hold(slider)
        val last = hold.track.lastCentre
        hold.controller.snapToRest(2)
        hold.down(last, hold.track.centreY)
        hold.move(last + 72f * 3f, hold.track.centreY)
        assertEquals(9f, (hold.controller.centreX - last) / 3f, .5f)
    }

    /**
     * The motion and the lens's map are the tab bar's; the colour at rest and the rim are a control's own, after held switches and sliders of iOS 27.4
     * (decided 31 December): nothing of the page behind, none of the tab bar's outline, glow and contour, and a light that lifts dark surfaces more than
     * pale ones. The readings, in levels: in the dark a card of 44 by 21, a track of 101 by 15; in light a blue line by 9, a pale track by 2.
     */
    @Test fun aControlsBubbleIsTheTabBarsWithAnotherColourAtRest() {
        for (dark in listOf(true, false)) {
            val bar = GlassTabBarStyle.Calm(dark).bubbleMaterial()
            val own = GlassBubbleMaterial.of(dark, Color.White)
            assertTrue(own.restsPlain); assertEquals(Color.White, own.at(0f, 0f).flatColor)
            val lens = bar.lens.copy(
                rawShare = 0f, rawBlur = 0.dp, tintLift = (if (dark) 26f else 18f) / 255f, liftAdaptivity = if (dark) .11f else .07f,
                heldEdgeTone = 0f, heldGlow = 0f, heldEdgeRecovery = 0.dp, specular = 0f, edgeShadow = 0f, outerContour = 0f, outerContourFloor = 0f,
                contactShadow = .35f, contactShadowInside = 0f,
            )
            assertEquals(lens, own.lens.copy(fallbackSurface = bar.lens.fallbackSurface), "dark $dark")
            val rim = if (dark) GlassLensRim.KnobDark else GlassLensRim.KnobLight
            assertEquals(bar.copy(rest = own.rest, lens = own.lens, ringShadow = true, rim = rim), own, "dark $dark")
            assertNull(bar.rim)
            assertNull(bar.rest.flatColor)
        }
    }
}
