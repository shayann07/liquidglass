package com.wexpa.liquidglass.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
class AtlasDesktopTest {
    @Test fun boundsRemainValidAtEdgesAndInTinyWindows() {
        for (viewport in listOf(IntSize(1000, 700), IntSize(320, 600), IntSize(40, 20))) {
            for (point in listOf(Offset(-1e6f, -1e6f), Offset(1e6f, 1e6f), Offset(-1e6f, 1e6f))) {
                val bounded = boundedLens(point, viewport, 104f, 10f)
                assertTrue(bounded.x in 0f..viewport.width.toFloat())
                assertTrue(bounded.y in 0f..viewport.height.toFloat())
            }
        }
        assertEquals(Offset(114f, 114f), boundedLens(Offset.Zero, IntSize(1000, 700), 104f, 10f))
    }

    // Software rendering, so the limits only catch a hang: on GitHub runners 482 to 752 s on 22 December and over 20 minutes on
    // the slowest on the 25th, the drag test 118 to 384 s. On one PC that day's code took as long as the code before it.
    @Test fun actualAtlasSceneSwitchingAndControlsRecover() = runComposeUiTest(testTimeout = 40.minutes) {
        val report = File("build/reports/atlas").apply { mkdirs() }
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(.75f)) {
                // Reduced motion: switching is checked without rendering every transition frame on the
                // CPU test raster (an animated tap costs minutes there); motion is covered by the replay.
                // 640 x 420 is the small landscape layout: control rail, navigation, magnifier, name and chooser.
                Box(Modifier.size(640.dp, 420.dp)) { Atlas { LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true) } }
            }
        }
        waitForIdle()
        fun capture(name: String) {
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(report, "$name.png"))
        }
        // The navigation bar is the only scene switcher: tap each third of it.
        for (scene in 0..2) {
            onNodeWithTag("atlas-navigation").performTouchInput {
                click(Offset(width * (scene + .5f) / 3f, height / 2f))
            }
            waitForIdle()
            capture("scene-$scene")
        }
        onNodeWithTag("zoom-in").performClick()
        onNodeWithTag("atlas-lens").assertContentDescriptionEquals("Magnifier, 190 percent")
        onNodeWithTag("lens-toggle").performClick()
        onNodeWithTag("atlas-lens").assertDoesNotExist()
        onNodeWithTag("lens-toggle").performClick()
        onNodeWithTag("atlas-lens").assertExists()
        onNodeWithTag("motion").performClick()
        // The system's Reduce Motion wins over the app's own switch.
        onNodeWithTag("motion").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Reduced"))
        capture("recovered")
    }
    @Test fun theMagnifierFollowsTheFingerRightToLeft() = runComposeUiTest(testTimeout = 20.minutes) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(.75f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(Modifier.size(640.dp, 420.dp)) { Atlas { LoupeScreen(initialScene = 2, reduceMotion = true, animateBackdrop = false, startDark = true) } }
            }
        }
        waitForIdle()
        val lens = onNodeWithTag("atlas-lens")
        val before = lens.fetchSemanticsNode().boundsInRoot
        lens.performTouchInput { down(center); moveBy(Offset(-90f, 0f)); up() }
        waitForIdle()
        val moved = lens.fetchSemanticsNode().boundsInRoot.center.x - before.center.x
        println("RTL_PLACE magnifier moved $moved")
        assertTrue(moved < -40f, "dragged left, the magnifier moved by $moved")
    }

    @Test fun actualAtlasExtremeDragsRemainAnchoredAndRecover() = runComposeUiTest(testTimeout = 20.minutes) {
        val report = File("build/reports/atlas").apply { mkdirs() }
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(.75f)) {
                // Small and without elastic motion: every frame is shaded on the CPU test raster.
                Box(Modifier.size(640.dp, 420.dp)) { Atlas { LoupeScreen(initialScene = 2, reduceMotion = true, animateBackdrop = false, startDark = true) } }
            }
        }
        waitForIdle()
        fun capture(name: String) {
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(report, "$name.png"))
        }
        val canvas = onNodeWithTag("atlas-canvas").fetchSemanticsNode().boundsInRoot
        val lens = onNodeWithTag("atlas-lens")
        lens.performTouchInput { down(center) }
        for ((direction, point) in listOf("right" to Offset(3000f, 0f), "left" to Offset(-3000f, 0f),
            "top" to Offset(0f, -3000f), "bottom" to Offset(0f, 3000f), "diagonal" to Offset(3000f, 3000f))) {
            lens.performTouchInput { moveTo(point) }
            waitForIdle()
            val bounds = lens.fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.left >= canvas.left && bounds.right <= canvas.right, "$direction horizontal escape")
            assertTrue(bounds.top >= canvas.top && bounds.bottom <= canvas.bottom, "$direction vertical escape")
        }
        lens.performTouchInput { up() }
        waitForIdle()
        val recovered = lens.fetchSemanticsNode().boundsInRoot
        assertTrue(recovered.left >= canvas.left && recovered.right <= canvas.right)
        assertTrue(recovered.top >= canvas.top && recovered.bottom <= canvas.bottom)
        capture("extreme-recovered")
    }

}
