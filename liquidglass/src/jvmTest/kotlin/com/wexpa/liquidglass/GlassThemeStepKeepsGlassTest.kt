package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

/**
 * A theme setting that changes (the adaptive render scale's step (#250), dark mode, Reduce Transparency) must restyle the
 * glass that is there. It used to replace the theme's region, so every glass element left the screen for a frame and a tab
 * bar was laid out from a height of 0 again: seen on a Pixel 7 as the glass blinking off and the page jumping.
 */
@OptIn(ExperimentalTestApi::class)
class GlassThemeStepKeepsGlassTest {
    private class Seen {
        var scale by mutableFloatStateOf(1f)
        var dark by mutableStateOf(true)
        var frost by mutableFloatStateOf(0f)
        var left = 0
        val barHeights = ArrayList<Int>()
        lateinit var region: GlassRegion
    }

    private fun check(change: Seen.() -> Unit) = runComposeUiTest(testTimeout = 4.minutes) {
        val seen = Seen()
        setContent {
            LiquidGlassTheme(dark = seen.dark, renderScale = seen.scale, reduceTransparency = seen.frost) {
                seen.region = LocalGlassRegion.current!!
                Column(Modifier.size(500.dp, 300.dp).background(Color.Gray)) {
                    GlassTabBar(3, 0, {}, Modifier.width(500.dp).onSizeChanged { seen.barHeights += it.height },
                        style = GlassTabBarStyle.Calm()) { _, _ ->
                        DisposableEffect(Unit) { onDispose { seen.left++ } }
                        Box(Modifier.size(20.dp))
                    }
                    GlassPortal(Modifier.size(40.dp)) {
                        DisposableEffect(Unit) { onDispose { seen.left++ } }
                        Box(Modifier.size(40.dp).glassEffect())
                    }
                    Box(Modifier.size(40.dp).glassEffect())
                }
            }
        }
        waitForIdle()
        val region = seen.region
        val layers = region.layers.toList()
        assertTrue(layers.size >= 3, "the bar, the portal and the button are glass here: ${layers.size}")
        val heights = seen.barHeights.toList()
        runOnIdle { seen.change() }
        waitForIdle()
        assertSame(region, seen.region, "the theme keeps its region")
        assertEquals(layers, region.layers.toList(), "no glass leaves the screen")
        assertEquals(0, seen.left, "nothing in glass is composed again from nothing")
        assertEquals(heights, seen.barHeights, "the bar keeps its height")
        assertEquals(seen.scale, region.state.renderScale)
        assertEquals(seen.frost, region.state.frost)
        assertTrue(region.state.isReady, "the glass has a backdrop to sample")
    }

    @Test fun anAdaptiveStepKeepsTheGlass() = check { scale = 0.75f }

    @Test fun switchingToLightKeepsTheGlass() = check { dark = false }

    @Test fun reduceTransparencyKeepsTheGlass() = check { frost = 1f }
}
