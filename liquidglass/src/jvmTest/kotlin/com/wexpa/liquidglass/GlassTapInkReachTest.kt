package com.wexpa.liquidglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * A tapped Calm bubble draws the icon it lands on out to its rim (#94 item 23): on iOS the icon's top runs up into the
 * bubble's top edge about 0.13-0.2 s into the tap (docs/1, ten taps; again on iOS 27.4, clock-short-dark, 0.15-0.23 s). A later
 * change to the bubble's material once dropped this without failing anything, so the reach is read off a real tap here.
 */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassTapInkReachTest {

    private val scene = 100
    private val barHeight = 62
    private val barTop = (scene - barHeight) / 2

    /** The highest row the destination's blue ink reaches in its own column during a tap from the first tab to the last, for an [icon] dp square on top of a [cell] dp tall item. */
    private fun highestInk(icon: Int, cell: Int): Int {
        var highest = scene
        runComposeUiTest(testTimeout = 4.minutes) {
            setContent {
                val state = rememberLiquidGlassState(background = Color.Black)
                Box(Modifier.testTag("scene").size(300.dp, scene.dp)) {
                    Box(Modifier.fillMaxSize().liquidGlassSource(state).drawBehind { drawRect(Color.Black) })
                    Box(Modifier.align(Alignment.Center)) {
                        GlassTabBar(
                            state = state,
                            itemCount = 3,
                            selectedIndex = 0,
                            onSelected = {},
                            modifier = Modifier.width(276.dp).height(barHeight.dp),
                            style = GlassTabBarStyle.Calm(),
                        ) { _, selected ->
                            Box(Modifier.size(icon.dp, cell.dp).drawBehind {
                                drawRect(if (selected) Color(0xFF0897FF) else Color.White, size = size.copy(height = icon.dp.toPx()))
                            })
                        }
                    }
                }
            }
            waitForIdle()
            mainClock.autoAdvance = false
            val x = 300 - 12 - 276 / 6
            onNodeWithTag("scene").performTouchInput { down(Offset(x.toFloat(), scene / 2f)) }
            repeat(4) { mainClock.advanceTimeByFrame() }
            onNodeWithTag("scene").performTouchInput { up() }
            // The stretch stands from about 0.13 to 0.2 s into the tap; every other frame of that is enough.
            repeat(4) { mainClock.advanceTimeByFrame() }
            repeat(4) {
                repeat(2) { mainClock.advanceTimeByFrame() }
                val image = onNodeWithTag("scene").captureToImage().toAwtImage()
                val top = (0 until scene).firstOrNull { y ->
                    val p = image.getRGB(x, y)
                    (p and 255) - ((p ushr 16) and 255) > 80 && (p and 255) > 150
                }
                if (top != null) highest = minOf(highest, top)
            }
        }
        return highest
    }

    /** A 32 dp square in the middle of the bar. */
    @Test
    fun aTappedBubbleDrawsItsIconOutToItsTopEdge() = reaches(icon = 32, cell = 32, within = 9)

    /** The recorded tab: an icon 24 high, 12 below the bar's top, with its label under it. iOS's bubble top is 5 dp under the bar's there. */
    @Test
    fun aTappedBubbleDrawsTheRecordedTabsIconOut() = reaches(icon = 24, cell = 38, within = 7)

    private fun reaches(icon: Int, cell: Int, within: Int) {
        val glyphTop = (scene - cell) / 2
        val drawn = highestInk(icon, cell)
        LiquidGlassDiagnostics.selectorFringe = floatArrayOf(GlassSelectorRimDispersion, GlassSelectorRimFringeMoving, 1f)
        val whole = try { highestInk(icon, cell) } finally { LiquidGlassDiagnostics.selectorFringe = null }
        println("tap ink $icon: glyph top $glyphTop, bar top $barTop, drawn out to $drawn, without the reach $whole")
        assertTrue(whole >= glyphTop - 5, "control: without the reach the icon only grows (top $whole, glyph $glyphTop)")
        assertTrue(drawn <= barTop + within, "the icon must reach the bubble's top edge (top $drawn, bar $barTop)")
    }

    @Test
    fun onlyAClearTapBubbleDrawsItsInkOut() {
        val calm = GlassTabBarStyle.Calm()
        assertTrue(glassSelectorInkFold(calm, 0f, formedHold = false).isNaN(), "at rest the ink follows the glass")
        assertEquals(GlassSelectorTransitFoldCorners, glassSelectorInkFold(calm, 0.9f, formedHold = false))
        assertTrue(glassSelectorInkFold(calm, 0.9f, formedHold = true).isNaN(), "a held lens keeps its own ink map")
        assertEquals(GlassSelectorFlickFoldCorners, glassSelectorInkFold(calm, 0f, formedHold = true, flickLanding = true),
            "a lens let go in motion lands with its ink drawn out (#111)")
        assertTrue(glassSelectorInkFold(GlassTabBarStyle.V3(), 0.9f, formedHold = false).isNaN(), "V3 is unchanged")
    }
}
