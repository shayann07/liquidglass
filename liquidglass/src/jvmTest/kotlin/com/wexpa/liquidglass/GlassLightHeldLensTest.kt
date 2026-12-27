package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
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
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Light `Calm()`'s held lens over a white page, against iOS 27 (#104; IMG_7049 37.6 and 39.64 s, 3 px/dp): the page seen from
 * beyond the bar is a faint grey under the crown (255 at 7 px inside the outline, 247 at 16) and stays white at the bottom;
 * the crown is neutral; the outline is a dark line outside the glass, 178-200 at the ends. The margins are authored.
 */
@OptIn(ExperimentalTestApi::class)
class GlassLightHeldLensTest {
    @Test fun aHeldLightLensIsDrawnAsOnIos() = runComposeUiTest(testTimeout = 6.minutes) {
        // The held lens alone is looked at: the frames before and after it are recorded, not drawn.
        val drawn = DrawnFrames()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                val state = rememberLiquidGlassState(Color.White, renderScale = 1f)
                Box(Modifier.size(350.dp, 140.dp).testTag("white-page").then(drawn.modifier)) {
                    Box(Modifier.fillMaxSize().liquidGlassSource(state).background(Color.White))
                    GlassTabBar(
                        state, 3, 0, {},
                        Modifier.align(Alignment.Center).width(278.dp),
                        style = GlassTabBarStyle.Calm(dark = false),
                    ) { _, _ -> Box(Modifier.size(1.dp)) }
                }
            }
        }
        val node = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
        node.performTouchInput { down(Offset(139f, 93f)); advanceEventTime(500); moveTo(Offset(139f, 93f)) }
        waitForIdle()
        drawn.on = true
        val held = onNodeWithTag("white-page").captureToImage().toAwtImage()
        ImageIO.write(held, "png", File("build/held-colour").apply { mkdirs() }.resolve("light-lens.png"))
        drawn.on = false
        node.performTouchInput { up() }; waitForIdle()

        fun mean(row: Int, shift: Int) = (220..280).map { held.getRGB(it, row) ushr shift and 255 }.average()
        fun grey(row: Int) = (mean(row, 16) + mean(row, 8) + mean(row, 0)) / 3
        val centre = held.height / 2
        // The lens is taller than its 186 px bar: its outline is the first row that is not page, from outside at the crown (the line is
        // fainter there than the grey inside it) and from inside at the foot (outside it lies the lens's shadow, darker still).
        val top = (centre - 135..centre - 97).first { grey(it) < 253 }
        val bottom = (centre + 97..centre + 135).first { grey(it) < 252 }
        val crown = (top + 2..top + 8).maxOf { abs(mean(it, 16) - mean(it, 0)) }
        val above = grey(top + 17); val below = grey(bottom - 17)
        val row = (20..240).map { held.getRGB(it, centre) }.map { ((it ushr 16 and 255) + (it ushr 8 and 255) + (it and 255)) / 3 }
        println("LIGHT-LENS top $top bottom $bottom crown |R-B| $crown, 17 px in: above $above below $below, end ${row.min()}")
        assertTrue(crown <= 4.0, "the crown is neutral: red and blue $crown apart (iOS 0-4)")
        assertTrue(above in 242.0..251.0, "the page above the bar is a faint grey under the crown: $above (iOS 247)")
        assertTrue(below >= 252.0, "the page under the bar stays white: $below (iOS 253-255)")
        assertTrue(row.min() in 165..205, "the lens's end is a dark line: ${row.min()} (iOS 178-200)")
    }
}
