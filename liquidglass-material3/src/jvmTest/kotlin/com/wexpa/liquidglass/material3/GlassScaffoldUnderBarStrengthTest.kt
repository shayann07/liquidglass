@file:OptIn(ExperimentalMaterial3Api::class)

package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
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
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import androidx.compose.material3.TopAppBar as M3TopAppBar

/**
 * A card under a `Scaffold`'s top bar is drawn as iOS 27.4 leaves content there (measured on an iPhone 13): .25 of its strength in dark
 * and .17 in light, blurred with a sigma of 4.7 and 4 dp at the title's height, from the bar's lower edge on. Below that edge it is as it
 * is under a bar that does nothing to it.
 */
@OptIn(ExperimentalTestApi::class)
class GlassScaffoldUnderBarStrengthTest {
    @Test fun dark() = check(dark = true, kept = .25f, sigma = 4.7f)
    @Test fun light() = check(dark = false, kept = .17f, sigma = 4f)

    private fun check(dark: Boolean, kept: Float, sigma: Float) {
        val (ours, edge) = screen(dark, ours = true)
        val (full, _) = screen(dark, ours = false)
        // The card's two halves, black and white, meet at x = 360; the title is left of where it is read.
        fun strength(y: Int) = (ours[460, y].green - ours[260, y].green) / (full[460, y].green - full[260, y].green)
        for (y in intArrayOf(edge - 30, edge - 2)) {
            val at = strength(y)
            println("under-bar dark=$dark y=$y edge=$edge: strength $at")
            assertTrue(abs(at - kept) < .03f, "strength $at at $y, not $kept")
        }
        val from = ours[260, edge - 30].green
        val rise = ours[460, edge - 30].green - from
        fun crossing(part: Float): Float {
            var x = 260
            while (x < 460 && ours[x + 1, edge - 30].green - from < part * rise) x++
            val a = ours[x, edge - 30].green - from
            val b = ours[x + 1, edge - 30].green - from
            return x + if (b > a) (part * rise - a) / (b - a) else 0f
        }
        // 10 to 90 % of a blurred step is 2.563 sigma; the density is 2.
        val measured = (crossing(.9f) - crossing(.1f)) / 2.563f / 2f
        println("under-bar dark=$dark: sigma $measured dp")
        assertTrue(abs(measured - sigma) < .7f, "blurred with sigma $measured dp, not $sigma")
        for (y in intArrayOf(edge + 2, edge + 40)) for (x in 200..520) {
            assertTrue(abs(ours[x, y].green - full[x, y].green) < .02f, "below the bar the card changed at $x, $y")
        }
    }

    /** A card half black, half white, scrolled 40 dp under a small bar; and the bar's lower edge. */
    private fun screen(dark: Boolean, ours: Boolean): Pair<PixelMap, Int> {
        lateinit var pixels: PixelMap
        var edge = 0
        runDesktopComposeUiTest(720, 640, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                        val clear = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent)
                        Scaffold(topBar = { if (ours) TopAppBar({ Text("T") }) else M3TopAppBar({ Text("T") }, colors = clear) }) { padding ->
                            val density = LocalDensity.current
                            edge = with(density) { padding.calculateTopPadding().toPx().roundToInt() }
                            LazyColumn(Modifier.fillMaxSize(), LazyListState(1, 80), contentPadding = padding) {
                                items(6) {
                                    Card(Modifier.fillMaxWidth().height(200.dp)) {
                                        Row(Modifier.fillMaxSize()) {
                                            Box(Modifier.weight(1f).fillMaxHeight().background(Color.Black))
                                            Box(Modifier.weight(1f).fillMaxHeight().background(Color.White))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            pixels = onRoot().captureToImage().toPixelMap()
        }
        return pixels to edge
    }
}
