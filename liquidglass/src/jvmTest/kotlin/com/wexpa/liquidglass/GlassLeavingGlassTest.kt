package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.GlassForComponents.leavingAs
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A panel that leaves takes its glass with it: its last picture shows the page behind it as it did while it was there. */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassLeavingGlassTest {
    init { startTestGraphics() }

    @AfterTest fun reset() { glassDrawnOnce = skikoKeepsRecordings }

    /** Neither smaller nor fainter for ten frames, so that every one can be compared with the panel itself. */
    private val stays = GlassExit(170, scale = { 1f }, alpha = { 1f })

    private fun PixelMap.most(other: PixelMap): Float {
        var most = 0f
        for (y in 50 until 150) for (x in 40 until 160) {
            val a = this[x, y]; val b = other[x, y]
            most = maxOf(most, abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
        }
        return most * 255f
    }

    private fun leavesWhole(once: Boolean, glass: Glass) = runDesktopComposeUiTest(200, 200, testTimeout = 5.minutes) {
        glassDrawnOnce = once
        mainClock.autoAdvance = false
        var shown by mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassSystemAccessibility provides GlassSystemAccessibility()) {
                LiquidGlassTheme(dark = true, background = Color.Black) {
                    Column(Modifier.fillMaxSize().background(Color.Black)) {
                        for (i in 0 until 10) Box(Modifier.fillMaxWidth().height(20.dp).background(if (i % 2 == 0) Color(230, 120, 40) else Color(20, 40, 120)))
                    }
                    Box(Modifier.offset(150.dp, 10.dp).size(40.dp).glassEffect(Glass.Regular, RoundedCornerShape(20.dp)))
                    if (shown) GlassOverlay {
                        // As a menu's: what catches a tap beside it. With it, and with the page's glass, the panel looks through layers of the overlay's own.
                        Box(Modifier.fillMaxSize())
                        Box(Modifier.offset(40.dp, 50.dp).size(120.dp, 100.dp).leavingAs(stays).glassEffect(glass, RoundedCornerShape(24.dp)))
                    }
                }
            }
        }
        fun frame(): PixelMap { mainClock.advanceTimeByFrame(); return onRoot().captureToImage().toPixelMap() }
        repeat(6) { frame() }
        val there = frame()
        shown = false
        val apart = List(8) { frame().most(there) }
        println("LEAVING GLASS once=$once $apart")
        assertTrue(apart.all { it <= 2f }, "the glass changes as the panel leaves: $apart of 255")
        repeat(8) { frame() }
        assertTrue(frame().most(there) > 20f, "it is still there")
    }

    @Test fun drawnOnceAsOnTheWeb() = leavesWhole(once = true, Glass.Regular)
    @Test fun drawnEachTimeAsOnTheDesktop() = leavesWhole(once = false, Glass.Regular)
    @Test fun clearGlassToo() = leavesWhole(once = true, Glass.Clear)
}
