package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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

/** Glass that is pressed or pulled off its place: what it is drawn over, and the contour round it. */
@OptIn(ExperimentalTestApi::class)
class GlassPressedOnTopTest {
    private val out = File("build/reports/atlas/pressed-on-top").apply { mkdirs() }
    private val pink = Color(0xFFE8B4D0)
    /** Material 3's buttons and chips are of this glass; in light appearance it has the contour outside its outline. */
    private val glass = Glass.TabBar.interactive()
    private val card = Color(0xFF06283A)

    private fun ComposeUiTest.shot(name: String): BufferedImage =
        onNodeWithTag("scene").captureToImage().toAwtImage().also { ImageIO.write(it, "png", File(out, "$name.png")) }

    private fun BufferedImage.rgb(x: Int, y: Int) = getRGB(x, y).let { intArrayOf(it shr 16 and 255, it shr 8 and 255, it and 255) }

    /** Largest channel difference of two frames over a rectangle. */
    private fun worst(a: BufferedImage, b: BufferedImage, xs: IntRange, ys: IntRange): Int =
        ys.maxOf { y -> xs.maxOf { x -> val p = a.rgb(x, y); val q = b.rgb(x, y); (0..2).maxOf { kotlin.math.abs(p[it] - q[it]) } } }

    @Composable private fun Scene(content: @Composable () -> Unit) = CompositionLocalProvider(LocalDensity provides Density(1f)) {
        LiquidGlassTheme(dark = false) { Box(Modifier.size(200.dp, 160.dp).background(pink).testTag("scene")) { content() } }
    }

    @Composable private fun Pill(tag: String, x: Int, y: Int, w: Int = 80, h: Int = 40, ink: Color = Color.Blue) =
        Box(Modifier.offset(x.dp, y.dp).size(w.dp, h.dp).glassEffect(glass, CapsuleShape).testTag(tag)) {
            Box(Modifier.align(Alignment.Center).size((w - 24).dp, 12.dp).background(ink))
        }

    private fun ComposeUiTest.pullDown(tag: String, by: Float = 200f) {
        onNodeWithTag(tag).performTouchInput { down(center); for (i in 1..8) moveBy(Offset(0f, by / 8)) }
        mainClock.advanceTimeBy(500)
    }

    /** The owner's Shuffle button (25 December): pulled over the chip below, it was cut off flat at the chip's top. */
    @Test fun aPulledButtonIsDrawnOverTheOneComposedAfterIt() = runComposeUiTest(testTimeout = 12.minutes) {
        var chip by mutableStateOf(false)
        setContent { Scene { Pill("button", 60, 30); if (chip) Pill("chip", 60, 78, h = 32, ink = Color.Red) } }
        waitForIdle()
        mainClock.autoAdvance = false
        pullDown("button")
        val alone = shot("pulled-alone")
        onNodeWithTag("button").performTouchInput { up() }
        mainClock.autoAdvance = true
        chip = true
        waitForIdle()
        val rest = shot("rest")
        mainClock.autoAdvance = false
        pullDown("button")
        val over = shot("pulled-over-chip")
        // The chip's top rows, across the middle of the button that covers them.
        assertTrue(worst(over, rest, 90..110, 80..86) > 20, "the button does not reach the chip")
        assertEquals(0, worst(over, alone, 90..110, 50..86), "the chip shows through the button pulled over it")
        // The release: still over the chip while it springs back, and the resting picture once it has ended.
        onNodeWithTag("button").performTouchInput { up() }
        mainClock.advanceTimeBy(32)
        assertEquals(0, worst(shot("release"), alone, 97..103, 50..55), "the button left the top as the finger lifted")
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(0, worst(shot("rest-again"), rest, 0..199, 0..159), "the picture at rest changed")
    }

    /** What lies on pressed glass stays on it: a button on an interactive card, inside it or merely over it. */
    @Test fun aPressedCardStaysUnderWhatLiesOnIt() = runComposeUiTest(testTimeout = 12.minutes) {
        var onCard by mutableStateOf(true)
        setContent {
            Scene {
                Box(Modifier.offset(10.dp, 10.dp).size(180.dp, 140.dp)
                    .glassEffect(glass, RoundedCornerShape(24.dp)).testTag("card")) {
                    if (onCard) Pill("inside", 20, 20, ink = Color.Red)
                }
                if (onCard) Pill("over", 60, 90, ink = Color.Red)
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        onNodeWithTag("card").performTouchInput { down(Offset(10f, 100f)) }
        mainClock.advanceTimeBy(500)
        val held = shot("card-held")
        for ((x, y) in listOf(70 to 50, 100 to 110)) {
            val p = held.rgb(x, y)
            assertTrue(p[0] > 200 && p[1] < 60, "the pressed card covers the button on it at $x, $y: ${p.toList()}")
        }
    }

    /** A scroll that takes the press, and an element that leaves while pressed, both end the lift. */
    @Test fun aLostPressPutsTheOrderBack() = runComposeUiTest(testTimeout = 12.minutes) {
        var shown by mutableStateOf(true)
        lateinit var region: GlassRegion
        setContent {
            Scene {
                region = LocalGlassRegion.current!!
                Column(Modifier.size(200.dp, 160.dp).verticalScroll(rememberScrollState())) {
                    Box(Modifier.fillMaxWidth().height(60.dp)) { if (shown) Pill("button", 60, 10) }
                    Box(Modifier.fillMaxWidth().height(60.dp)) { Pill("next", 60, 10, ink = Color.Red) }
                    Spacer(Modifier.height(400.dp))
                }
            }
        }
        waitForIdle()
        fun order() = region.drawOrder().map { region.layers.indexOf(it) }
        assertEquals(listOf(0, 1), order())
        mainClock.autoAdvance = false
        onNodeWithTag("button").performTouchInput { down(center) }
        mainClock.advanceTimeBy(100)
        assertEquals(listOf(1, 0), order(), "a pressed button is not on top")
        onNodeWithTag("button").performTouchInput { for (i in 1..10) moveBy(Offset(0f, -8f)) }
        mainClock.advanceTimeBy(32)
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(listOf(0, 1), order(), "the scroll took the press and the button stayed on top")
        onNodeWithTag("button").performTouchInput { up() }
        waitForIdle()

        mainClock.autoAdvance = false
        onNodeWithTag("button").performTouchInput { down(center) }
        mainClock.advanceTimeBy(100)
        assertEquals(listOf(1, 0), order())
        shown = false
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(listOf(0), order())
        shown = true
        waitForIdle()
        assertEquals(listOf(0, 1), order(), "the button that came back is still lifted")
    }

    /** The owner's "+" (25 December): pulled over a dark card it carried a ring of the pink page it was laid out on. */
    @Test fun aPulledButtonsContourIsMadeOfWhatIsUnderIt() = runComposeUiTest(testTimeout = 12.minutes) {
        setContent {
            Scene {
                Box(Modifier.offset(0.dp, 100.dp).size(200.dp, 60.dp).background(card))
                Box(Modifier.offset(78.dp, 26.dp).size(44.dp).glassEffect(glass, CircleShape).testTag("plus"))
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        pullDown("plus")
        val img = shot("plus-over-card")
        // Down the column through its middle: the first row below the body that is darker than half way to the card,
        // then every row under it is the card or the card made darker.
        val column = (80 until 150).map { img.rgb(100, it) }
        val edge = column.indexOfFirst { it[1] < 140 }
        println("PRESSED_ON_TOP plus: edge at row ${80 + edge}, below ${column.subList(edge, edge + 8).map { it.toList() }}")
        assertTrue(edge > 0 && column.first()[1] > 200, "the button does not reach over the card")
        val limit = intArrayOf(6, 40, 58)
        for (i in edge + 2 until edge + 20) for (c in 0..2)
            assertTrue(column[i][c] <= limit[c] + 3, "row ${80 + i} is not the card: ${column[i].toList()}")
    }

    /** The contour itself stays while the glass is pressed: over a white page the unlit sides are as dark as at rest. */
    @Test fun aPressedButtonKeepsItsContour() = runComposeUiTest(testTimeout = 12.minutes) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                LiquidGlassTheme(dark = false) {
                    Box(Modifier.size(200.dp, 160.dp).background(Color.White).testTag("scene")) {
                        Box(Modifier.offset(78.dp, 58.dp).size(44.dp).glassEffect(glass, CircleShape).testTag("plus"))
                    }
                }
            }
        }
        waitForIdle()
        fun side(img: BufferedImage) = (50..100).minOf { img.rgb(it, 80)[1] }
        val rest = side(shot("contour-rest"))
        mainClock.autoAdvance = false
        onNodeWithTag("plus").performTouchInput { down(center) }
        mainClock.advanceTimeBy(500)
        val held = side(shot("contour-held"))
        println("PRESSED_ON_TOP contour on white: rest $rest, held $held")
        assertTrue(rest < 230, "no contour at rest: $rest")
        assertEquals(rest.toDouble(), held.toDouble(), 12.0, "the contour changed with the press")
    }
}
