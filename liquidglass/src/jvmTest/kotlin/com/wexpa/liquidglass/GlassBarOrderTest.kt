package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** [GlassRegion.drawOrder] with glass in a bar that lies over the content: over the page's glass, under everything opened over the screen. */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassBarOrderTest {
    @Test fun barsLieOverThePageAndUnderWhatIsOpenedOverIt() = runComposeUiTest(testTimeout = 4.minutes) {
        lateinit var region: GlassRegion
        lateinit var layer: GraphicsLayer
        setContent {
            region = GlassRegion(rememberLiquidGlassState())
            layer = rememberGraphicsLayer()
        }
        waitForIdle()
        fun glass(y: Float, bar: Boolean = false) = GlassOverlayEntry(layer).also {
            it.morph = GlassMorphHandle(); it.bounds = Rect(Offset(0f, y), Size(80f, 40f)); it.inBar = bar
        }
        fun portal(y: Int, bar: Boolean = false) = GlassPortalEntry().also { it.position = IntOffset(0, y); it.size = IntSize(80, 40); it.inBar = bar }
        fun order(vararg l: Any, lifted: List<GlassOverlayEntry> = emptyList()): List<Any> {
            region.layers.clear(); region.layers.addAll(l)
            region.lifted.clear(); region.lifted.addAll(lifted)
            return region.drawOrder()
        }
        // A Scaffold composes its bars first.
        val button = glass(0f, bar = true); val container = portal(0, bar = true); val tabs = portal(500, bar = true)
        val card = glass(0f); val below = glass(500f)
        assertEquals(listOf<Any>(card, below, button, container, tabs), order(button, container, tabs, card, below))

        // A dialog, a sheet, a menu and a tooltip are each a portal that fills the root, opened from the page or from a bar.
        val over = portal(0).also { it.fillRoot = true }
        val fromBar = portal(0, bar = true).also { it.fillRoot = true }
        assertEquals(listOf<Any>(card, button, over, fromBar), order(button, over, card, fromBar))

        // A tab bar's held bubble is a portal of its own inside the bar's.
        val bubble = portal(500, bar = true).also { it.parent = tabs }
        assertEquals(listOf<Any>(card, tabs, bubble), order(tabs, bubble, card))

        assertEquals(listOf<Any>(below, card, button), order(button, card, below, lifted = listOf(card)), "a pressed card goes over the page's glass and stays under the bar")
        // Apart from the first: what overlaps pressed glass goes up with it.
        val second = glass(300f, bar = true)
        assertEquals(listOf<Any>(card, second, button), order(button, second, card, lifted = listOf(button)), "pressed glass of a bar still goes on top")
        // With no bar, composition order as before.
        assertEquals(listOf<Any>(card, below), order(card, below))
    }

    @Test fun aContainerInABarLooksAsItDoesAnywhere() = runComposeUiTest(testTimeout = 4.minutes) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                androidx.compose.foundation.layout.Column {
                    for (bar in listOf(false, true)) LiquidGlassTheme(dark = true) {
                        Box(Modifier.size(160.dp, 80.dp).testTag("bar=$bar").background(Color(0xFF3060A0))) {
                            val content = @androidx.compose.runtime.Composable {
                                GlassEffectContainer { Box(Modifier.size(100.dp, 40.dp).glassEffect()) }
                            }
                            if (bar) GlassForComponents.InBar(content) else content()
                        }
                    }
                }
            }
        }
        waitForIdle()
        val page = onNodeWithTag("bar=false").captureToImage().toPixelMap()
        val inBar = onNodeWithTag("bar=true").captureToImage().toPixelMap()
        var differ = 0
        for (x in 0 until page.width) for (y in 0 until page.height) if (page[x, y] != inBar[x, y]) differ++
        assertTrue(differ == 0, "$differ pixels differ")
    }
}
