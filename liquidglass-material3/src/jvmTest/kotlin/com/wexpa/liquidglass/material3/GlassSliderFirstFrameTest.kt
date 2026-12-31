package com.wexpa.liquidglass.material3

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The first frame in which a touched slider's bubble is seen, and what a scroll that only begins on a slider shows. "Seen" is the first
 * drawn frame whose thumb's size differs from the resting one, counted from the touch. The test clock's frame is 16 ms. On iOS 27.4 a slider's
 * thumb first changes 40 to 49 ms after the touch reaches the phone and is plainly glass at 56 to 77.
 */
@OptIn(ExperimentalTestApi::class)
class GlassSliderFirstFrameTest {
    private val scale = 3f

    private fun ComposeUiTest.thumb() = onNodeWithTag(SliderThumbTestTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun ComposeUiTest.page(scroll: ScrollState?, range: Boolean = false) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(scale)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Scaffold(Modifier.size(200.dp, 160.dp)) { _ ->
                        val ground = Brush.horizontalGradient(listOf(Color(0xFFE35D6A), Color(0xFF3CC47C), Color(0xFF4C8DF6)))
                        Column((if (scroll != null) Modifier.verticalScroll(scroll) else Modifier).fillMaxWidth().background(ground)) {
                            Box(Modifier.size(200.dp, 70.dp))
                            var value by remember { mutableStateOf(.5f) }
                            var span by remember { mutableStateOf(.5f..1f) }
                            val at = Modifier.padding(horizontal = 20.dp).width(160.dp).testTag("sl")
                            if (range) RangeSlider(span, { span = it }, at) else Slider(value, { value = it }, at)
                            Box(Modifier.size(200.dp, if (scroll != null) 600.dp else 40.dp))
                        }
                    }
                }
            }
        }
        mainClock.advanceTimeBy(600)
    }

    private fun run(test: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(600, 480, testTimeout = 8.minutes) { mainClock.autoAdvance = false; test() }

    private fun ComposeUiTest.firstSeen(): Int {
        val rest = thumb().size
        onNodeWithTag("sl").performTouchInput { down(center) }
        repeat(20) { i ->
            mainClock.advanceTimeByFrame()
            if (thumb().size != rest) return i + 1
        }
        error("the bubble never came")
    }

    @Test fun theBubbleIsSeenWithin50MsOfTheTouch() = run {
        page(null)
        assertEquals(3, firstSeen(), "frames of 16 ms from the touch: 48 ms")
    }

    @Test fun onAScrollingPageItComesAsSoon() = run {
        page(ScrollState(0))
        assertEquals(3, firstSeen(), "frames of 16 ms from the touch: 48 ms")
    }

    /** A finger on the slider [from] dp off its middle rests [still] frames and then goes up [speed] dp a frame: the widest the thumb gets. */
    private fun widestInAScroll(speed: Float, still: Int = 0, from: Float = 0f): Float {
        var widest = 0f
        run {
            val scroll = ScrollState(0)
            page(scroll)
            onNodeWithTag("sl").performTouchInput { down(center + Offset(0f, from * scale)) }
            repeat(16) { i ->
                // One event every 16 ms: its delay is what takes both clocks on, so no frame is asked for besides.
                val up = if (i >= still) speed * scale else 0f
                onNodeWithTag("sl").performTouchInput { moveBy(Offset(0f, -up), delayMillis = 16) }
                // Its width: the height is cut where the page has carried it off.
                widest = maxOf(widest, thumb().width / scale)
            }
            assertTrue(scroll.value > 0, "the page did not scroll: this test would not see anything")
        }
        return widest
    }

    @Test fun aScrollThatOnlyBeginsOnItLiftsNothing() {
        for (speed in listOf(2f, 4f, 8f, 16f)) assertEquals(37f, widestInAScroll(speed), .5f, "from the first frame, $speed dp a frame")
        assertEquals(37f, widestInAScroll(8f, 1), .5f, "after a frame at rest")
        // What the old 30 ms wait showed after the same rests: 37 and 43.3 dp.
        for ((still, before) in listOf(2 to 37.7f, 3 to 43.3f)) {
            val widest = widestInAScroll(8f, still)
            println("SLIDER after $still frames at rest, then 8 dp a frame: $widest dp wide")
            assertTrue(widest <= before + .5f, "after $still frames at rest the thumb got $widest dp wide")
        }
        // Longer at rest the bubble is there when the page takes the finger: printed, not held to.
        for (still in listOf(4, 6)) println("SLIDER after $still frames at rest, then 8 dp a frame: ${widestInAScroll(8f, still)} dp wide")
        println("SLIDER 1 dp a frame: ${widestInAScroll(1f)} dp wide")
    }

    @Test fun norOneThatBeginsBesideItsTrack() {
        for (from in listOf(-20f, 20f)) assertEquals(37f, widestInAScroll(2f, from = from), .5f, "$from dp off the middle")
    }

    /** It slips on landing and then stays: no scroll comes for it, so it is the slider's. */
    @Test fun aFingerThatSlipsAndStaysStillLiftsIt() {
        for (scroll in listOf(null, ScrollState(0))) run {
            page(scroll)
            onNodeWithTag("sl").performTouchInput { down(center) }
            onNodeWithTag("sl").performTouchInput { moveBy(Offset(0f, 5f * scale), delayMillis = 16) }
            mainClock.advanceTimeBy(600)
            assertTrue(thumb().width / scale > 55f, "scrolling page ${scroll != null}: the bubble is ${thumb().width / scale} dp wide")
        }
    }

    @Test fun aRangeSlidersThumbIsSeenAsSoonAndYieldsToAScroll() {
        run {
            page(null, range = true)
            val thumbs = { onAllNodesWithTag(SliderThumbTestTag, useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot.size } }
            val rest = thumbs()
            onNodeWithTag("sl").performTouchInput { down(center) }
            var frames = 0
            while (thumbs() == rest && frames < 20) { mainClock.advanceTimeByFrame(); frames++ }
            assertEquals(3, frames, "frames of 16 ms from the touch: $rest -> ${thumbs()}")
        }
        run {
            val scroll = ScrollState(0)
            page(scroll, range = true)
            val widths = { onAllNodesWithTag(SliderThumbTestTag, useUnmergedTree = true).fetchSemanticsNodes().maxOf { it.boundsInRoot.width } / scale }
            var widest = 0f
            onNodeWithTag("sl").performTouchInput { down(center) }
            repeat(16) { onNodeWithTag("sl").performTouchInput { moveBy(Offset(0f, -2f * scale), delayMillis = 16) }; widest = maxOf(widest, widths()) }
            assertTrue(scroll.value > 0, "the page did not scroll")
            assertEquals(37f, widest, .5f, "a scroll that begins on a range slider")
        }
    }

    /** A finger that only lies there is not quite still. */
    @Test fun aFingerThatWobblesStillLiftsIt() = run {
        page(ScrollState(0))
        onNodeWithTag("sl").performTouchInput { down(center); moveBy(Offset(0f, 2f * scale)) }
        mainClock.advanceTimeBy(600)
        assertTrue(thumb().width / scale > 55f, "the bubble is ${thumb().width / scale} dp wide")
    }

    /** The first eight frames after the touch, top to bottom, for the eye. */
    @Test fun picturesOfTheFirstFrames() = run {
        page(null)
        val at = thumb()
        val strip = ArrayList<BufferedImage>()
        fun shoot() {
            val x = (at.center.x - 45 * scale).toInt()
            val y = (at.center.y - 25 * scale).toInt()
            strip += onRoot().captureToImage().toAwtImage().getSubimage(x, y, (90 * scale).toInt(), (50 * scale).toInt())
        }
        shoot()
        onNodeWithTag("sl").performTouchInput { down(center) }
        repeat(8) { mainClock.advanceTimeByFrame(); shoot() }
        val sheet = BufferedImage(strip[0].width, strip.size * (strip[0].height + 4), BufferedImage.TYPE_INT_RGB)
        sheet.createGraphics().let { g -> strip.forEachIndexed { i, image -> g.drawImage(image, 0, i * (image.height + 4), null) }; g.dispose() }
        ImageIO.write(sheet, "png", File("build/reports/atlas/material3").apply { mkdirs() }.resolve("slider-first-frames.png"))
    }
}
