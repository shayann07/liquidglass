package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.GlassForComponents.leavingAs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** What leaves a [GlassOverlay] goes as its last picture ([GlassExit]). */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassLeavingTest {
    init { startTestGraphics() }

    /** A plain red square of 60 on white that halves its size in 100 ms and fades over them. */
    private val exit = GlassExit(100, scale = { 1f - it / 200f }, alpha = { 1f - it / 100f })

    private fun PixelMap.red(x: Int, y: Int) = this[x, y].let { it.red - it.green }

    private fun leaves(reduceMotion: Boolean, look: DesktopComposeUiTest.(frame: () -> PixelMap, close: () -> Unit) -> Unit) =
        runDesktopComposeUiTest(200, 200, testTimeout = 5.minutes) {
            mainClock.autoAdvance = false
            var shown by mutableStateOf(true)
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassSystemAccessibility provides GlassSystemAccessibility(reduceMotion = reduceMotion)) {
                    LiquidGlassTheme(dark = false, background = Color.White) {
                        Box(Modifier.fillMaxSize().background(Color.White)) {
                            if (shown) GlassOverlay { Box(Modifier.offset(70.dp, 70.dp).size(60.dp).leavingAs(exit).background(Color.Red)) }
                        }
                    }
                }
            }
            repeat(4) { mainClock.advanceTimeByFrame() }
            look({ mainClock.advanceTimeByFrame(); onRoot().captureToImage().toPixelMap() }, { shown = false })
        }

    @Test fun itShrinksAndFadesFromTheVeryFrameItIsGone() = leaves(reduceMotion = false) { frame, close ->
        assertEquals(1f, frame().red(100, 100), .01f, "it is not there")
        close()
        val going = List(12) { frame() }
        val middle = going.map { it.red(100, 100) }
        val corner = going.map { it.red(73, 73) }
        println("LEAVING $middle, corner $corner")
        assertTrue(middle[0] > .75f, "a frame without it: $middle")
        assertTrue(middle.zipWithNext().all { (a, b) -> b <= a }, "it does not fade evenly: $middle")
        assertTrue(corner[4] == 0f && middle[4] > .1f, "it does not shrink: $corner")
        assertEquals(0f, middle.last(), "something of it stays")
    }

    @Test fun withLessMotionItOnlyFades() = leaves(reduceMotion = true) { frame, close ->
        frame(); close()
        val going = List(16) { frame() }
        val middle = going.map { it.red(100, 100) }
        val corner = going.map { it.red(71, 71) }
        println("LEAVING reduced $middle, corner $corner")
        for (i in middle.indices) assertEquals(middle[i], corner[i], .02f, "frame $i: it moves")
        assertTrue(middle[4] in .3f..<.9f, "it does not fade: $middle")
        assertEquals(0f, middle.last(), "something of it stays")
    }
}
