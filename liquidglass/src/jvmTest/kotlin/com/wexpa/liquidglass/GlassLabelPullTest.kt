package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toRect
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** What a long pull does to the content of a control: a wide one's label keeps its proportions, a round one's does not. */
@OptIn(ExperimentalTestApi::class)
class GlassLabelPullTest {
    private val density = 2.625f
    private val out = File("build/reports/atlas/label-pull").apply { mkdirs() }

    private class Pulled(val body: GlassPullDeformation, val pressX: Float, val pressY: Float, val content: GlassContentPull) {
        /** Scale across the screen and down it; the free control's pull is upright, so [GlassPullDeformation.along] is down. */
        val bodyX get() = body.across * pressX
        val bodyY get() = body.along * pressY
        val contentX get() = content.pull.across * content.pressX
        val contentY get() = content.pull.along * content.pressY
    }

    /** A held control of this size with the finger this far from where it went down, by `Modifier.liquidGlass`'s own steps. */
    private fun pulled(width: Float, height: Float, fingerX: Float, fingerY: Float): Pulled {
        val fluid = GlassInteraction.Fluid
        val free = fluid.pressGrowth.value * density
        val growth = free + (2f * density - free) * glassSizeMix(width, height, density)
        val pressX = glassPressScale(width, growth, fluid.pressScale)
        val pressY = glassPressScale(height, growth, fluid.pressScale)
        val limit = minOf(width * pressX, height * pressY) * fluid.pullLimit
        val share = glassPullCompliance(fingerX, fingerY, width, height, fluid.pullShape, fluid.pullFollow, limit, glassFreePullSoftStart(width, height, density))
        val x = fingerX * share; val y = fingerY * share
        val angle = atan2(y, x); val radius = minOf(width, height) / 2f
        val raw = glassMaterialPull(width, height, radius, density, pressX, pressY, x, y, limit, fluid)
        val landed = glassFreeLanding(raw, angle * (180f / kotlin.math.PI.toFloat()), hypot(width / 2f * cos(angle), height / 2f * sin(angle)))
        val body = glassFreeSizeBlend(glassUprightPull(landed), fluid, width, height, density, pressX, pressY, radius, x, y)
        return Pulled(body, pressX, pressY, glassContentPull(body, pressX, pressY, width, height))
    }

    /** The sample's "Shuffle" and its two chips, in px on a Pixel 7. */
    private val wide = listOf(242f to 116f, 335f to 84f, 286f to 84f)

    @Test fun aWideControlsContentKeepsItsProportionsAndStaysInsideTheBody() {
        for ((w, h) in wide) for (degrees in 0..345 step 15) for (distance in listOf(1f, 40f, 640f)) {
            val a = degrees * kotlin.math.PI.toFloat() / 180f
            val p = pulled(w, h, distance * cos(a), distance * sin(a))
            val at = "$w x $h pulled $distance px at $degrees degrees"
            assertEquals(1f, p.contentX / p.contentY, 1e-4f, at)
            assertTrue(p.contentX <= p.bodyX + 1e-4f && p.contentY <= p.bodyY + 1e-4f, "the content outgrows the body: $at")
            assertEquals(p.body.translationX, p.content.pull.translationX, 0f, at)
            assertEquals(p.body.translationY, p.content.pull.translationY, 0f, at)
        }
        // The body still stretches, by iOS 27's pull: "Shuffle" pressed is 1.26 times as tall, pulled 640 px 1.41 (1.63 with iOS 26's).
        val shuffle = pulled(242f, 116f, 0f, 640f)
        assertEquals(1.408f, shuffle.bodyY, .01f)
        assertEquals(1.094f, shuffle.contentY, .01f)
    }

    @Test fun aRoundControlsContentTakesTheBodysOwnTransform() {
        for (side in listOf(116f, 186f)) for ((x, y) in listOf(0f to 640f, 0f to -640f, 300f to 0f, -200f to 200f, 0f to 0f)) {
            val p = pulled(side, side, x, y)
            assertSame(p.body, p.content.pull)
            assertEquals(p.pressX.toRawBits(), p.content.pressX.toRawBits())
            assertEquals(p.pressY.toRawBits(), p.content.pressY.toRawBits())
        }
    }

    /** From round to 2:1 and past it in quarter pixels: no step at either end of the blend, nor between. */
    @Test fun theBlendFromRoundToWideHasNoStep() {
        for ((x, y) in listOf(0f to 640f, 640f to 0f, 300f to -300f)) for (tall in listOf(false, true)) {
            var last: Pulled? = null
            var w = 116f
            while (w <= 300f) {
                val p = if (tall) pulled(116f, w, x, y) else pulled(w, 116f, x, y)
                last?.let {
                    val at = "at $w px, pull $x $y, tall $tall"
                    assertTrue(abs(p.contentX - it.contentX) < .004f, "across: ${it.contentX} to ${p.contentX} $at")
                    assertTrue(abs(p.contentY - it.contentY) < .004f, "down: ${it.contentY} to ${p.contentY} $at")
                }
                last = p; w += .25f
            }
        }
    }

    /** The dark label's bounds in [part] of the picture, which has to hold all of it. */
    private fun BufferedImage.label(part: IntRect = IntRect(0, 0, width, height)): IntArray {
        var l = width; var t = height; var r = -1; var b = -1
        for (y in part.top until part.bottom) for (x in part.left until part.right) {
            val p = getRGB(x, y)
            if ((p shr 16 and 255) < 110 && (p shr 8 and 255) < 110 && (p and 255) < 110) {
                l = minOf(l, x); r = maxOf(r, x); t = minOf(t, y); b = maxOf(b, y)
            }
        }
        assertTrue(r > l && b > t, "no label in the picture")
        assertTrue(l > part.left && t > part.top && r < part.right - 1 && b < part.bottom - 1, "the label reaches out of $part: $l to $r, $t to $b")
        return intArrayOf(l, t, r + 1, b + 1)
    }

    private fun IntArray.aspect() = (this[2] - this[0]).toFloat() / (this[3] - this[1])

    /** Pulls a labelled button 640 px down, holds it and lets go, and follows the label through every frame. */
    private fun pullLabel(name: String, text: String, heightDp: Int, paddingDp: Int, direction: LayoutDirection, fontScale: Float) =
        runComposeUiTest(testTimeout = 20.minutes) {
            // Every picture looked at is drawn, and only those: the frames in between are recorded.
            val drawn = DrawnFrames()
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(this@GlassLabelPullTest.density, fontScale), LocalLayoutDirection provides direction) {
                    Box(drawn.modifier) {
                        LiquidGlassTheme(dark = false) {
                            Box(Modifier.size(260.dp, 150.dp).background(Color(0xFFE8B4D0)).testTag("scene"),
                                contentAlignment = AbsoluteAlignment.TopLeft) {
                                Box(Modifier.absoluteOffset(20.dp, 24.dp).height(heightDp.dp).glassEffect(Glass.TabBar.interactive(), CapsuleShape)
                                    .testTag("button").padding(horizontal = paddingDp.dp), contentAlignment = Alignment.Center) {
                                    BasicText(text, style = TextStyle(color = Color.Black, fontSize = 14.sp), maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            fun shot(s: String, part: IntRect? = null): BufferedImage {
                waitForIdle() // before the switch: what this still draws is not looked at
                drawn.part = part?.toRect()
                drawn.on = true
                val image = onNodeWithTag("scene").captureToImage().toAwtImage().also { ImageIO.write(it, "png", File(out, "$name-$s.png")) }
                drawn.on = false
                return image
            }
            val rest = shot("rest"); val still = rest.label(); val aspect = still.aspect()
            mainClock.autoAdvance = false
            onNodeWithTag("button").performTouchInput { down(center); for (i in 1..8) moveBy(Offset(0f, 80f)) }
            mainClock.advanceTimeBy(500)
            var last = shot("pulled").label()
            println("LABEL_PULL $name: label ${still.toList()} at rest, ${last.toList()} pulled, aspect $aspect to ${last.aspect()}")
            val size = onNodeWithTag("button").fetchSemanticsNode().size
            val far = pulled(size.width.toFloat(), size.height.toFloat(), 0f, 640f).content.pull.translationY
            assertTrue(far > 1f, "the button itself has to move")
            assertEquals(far, (last[1] + last[3] - still[1] - still[3]) / 2f, 1.5f, "the label did not move with the button")
            assertEquals(1f, last.aspect() / aspect, .1f, "the letters are squeezed")
            onNodeWithTag("button").performTouchInput { up() }
            for (frame in 1..24) {
                mainClock.advanceTimeByFrame()
                // Every sixth picture is whole, the others hold what is round the label's last place, further than it may move in a frame.
                val near = if (frame % 6 == 0) null else IntRect(last[0] - 24, last[1] - 24, last[2] + 24, last[3] + 24)
                val picture = shot("release", near)
                val now = if (near == null) picture.label() else picture.label(near)
                assertEquals(1f, now.aspect() / aspect, .1f, "the letters are squeezed $frame frames after the release")
                val height = (now[3] - now[1]) - (last[3] - last[1])
                val travel = ((now[1] + now[3]) - (last[1] + last[3])) / 2f
                assertTrue(abs(height) <= 3 && abs(travel) <= 16f, "frame $frame: the label jumps by $travel px and grows by $height")
                last = now
            }
            mainClock.autoAdvance = true
            waitForIdle()
            assertEquals(still.toList(), shot("rest-again").label().toList(), "the label did not come back to its place")
        }

    @Test fun shufflesLettersKeepTheirShape() = pullLabel("shuffle", "Shuffle", 44, 22, LayoutDirection.Ltr, 1f)
    @Test fun aChipsLettersKeepTheirShape() = pullLabel("chip", "Downloaded", 32, 16, LayoutDirection.Ltr, 1f)
    @Test fun lettersKeepTheirShapeRightToLeft() = pullLabel("rtl", "Shuffle", 44, 22, LayoutDirection.Rtl, 1f)
    @Test fun lettersKeepTheirShapeAtTwiceTheFontSize() = pullLabel("font2", "Shuffle", 44, 22, LayoutDirection.Ltr, 2f)
}
