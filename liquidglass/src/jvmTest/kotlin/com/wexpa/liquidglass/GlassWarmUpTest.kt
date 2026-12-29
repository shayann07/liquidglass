package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * On Android the first panels of a process also draw the full program, so that it is compiled before a finger needs it (#100, #250).
 * That draw must not be spent where the GPU drops it, and must not be seen where it is made.
 */
@OptIn(ExperimentalTestApi::class)
class GlassWarmUpTest {
    init { startTestGraphics() }

    private val before = glassFullProgramWarmUps

    @AfterTest fun putBack() { glassFullProgramWarmUps = before; glassFirstStart = GlassFirstStart.Done }

    @Test
    fun aPanelThatIsNotOnTheScreenKeepsItForLater() = runDesktopComposeUiTest(240, 160, testTimeout = 2.minutes) {
        glassFullProgramWarmUps = 8
        var x by mutableStateOf(400)
        setContent { Page(dark = false, scale = 1f) { Panel(x, 40) } }
        waitForIdle(); onRoot().captureToImage()
        assertEquals(8, glassFullProgramWarmUps, "a panel beside the window")
        x = 190
        waitForIdle(); onRoot().captureToImage()
        assertEquals(8, glassFullProgramWarmUps, "a panel with its middle beyond the window's edge")
        x = 40
        waitForIdle(); onRoot().captureToImage()
        assertTrue(glassFullProgramWarmUps in 0..7, "a panel on the screen runs it, $glassFullProgramWarmUps draws are left")
    }

    @Test
    fun aPanelScrolledOutOfItsContainerKeepsItForLater() = runDesktopComposeUiTest(240, 160, testTimeout = 2.minutes) {
        glassFullProgramWarmUps = 8
        var y by mutableStateOf(90)
        setContent { Page(dark = false, scale = 1f) { Box(Modifier.size(240.dp, 80.dp).clipToBounds()) { Panel(40, y) } } }
        waitForIdle(); onRoot().captureToImage()
        assertEquals(8, glassFullProgramWarmUps, "a panel scrolled out below its container's edge")
        y = 10
        waitForIdle(); onRoot().captureToImage()
        assertTrue(glassFullProgramWarmUps in 0..7, "a panel in its container runs it, $glassFullProgramWarmUps draws are left")
    }

    @Test
    fun aFirstStartShowsItsGlassBeforeIt() = runDesktopComposeUiTest(240, 160, testTimeout = 2.minutes) {
        glassFullProgramWarmUps = 8
        glassFirstStart = GlassFirstStart.Glass
        setContent { Page(dark = false, scale = 1f) { Panel(40, 40) } }
        waitForIdle(); onRoot().captureToImage()
        assertEquals(8, glassFullProgramWarmUps, "the glass in view comes first")
        glassFirstStart = GlassFirstStart.Done
        waitForIdle(); onRoot().captureToImage()
        assertTrue(glassFullProgramWarmUps in 0..7, "then what a touch needs, $glassFullProgramWarmUps draws are left")
    }

    @Test
    fun itIsNeverSeen() {
        for (dark in listOf(false, true)) for (scale in listOf(1f, 0.75f, 0.25f)) {
            val without = picture(0, dark, scale)
            assertContentEquals(without, picture(1000, dark, scale), "dark $dark, scale $scale")
            assertTrue(glassFullProgramWarmUps < 1000, "dark $dark, scale $scale: it was not drawn")
        }
    }

    private fun picture(warmUps: Int, dark: Boolean, scale: Float): IntArray {
        glassFullProgramWarmUps = warmUps
        lateinit var out: IntArray
        runDesktopComposeUiTest(240, 160, testTimeout = 2.minutes) {
            setContent { Page(dark, scale) { Panel(40, 40) } }
            waitForIdle()
            val map = onRoot().captureToImage().toPixelMap()
            out = IntArray(map.width * map.height) { map.buffer[it] }
        }
        return out
    }

    @Composable
    private fun Page(dark: Boolean, scale: Float, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalDensity provides Density(1f)) {
            LiquidGlassTheme(dark = dark, renderScale = scale) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF30508A), Color(0xFFE8C8A0))))) { content() }
            }
        }
    }

    @Composable
    private fun Panel(x: Int, y: Int) {
        Box(Modifier.absoluteOffset(x.dp, y.dp).size(160.dp, 70.dp).glassEffect(Glass.Regular, RoundedCornerShape(30.dp)))
    }
}
