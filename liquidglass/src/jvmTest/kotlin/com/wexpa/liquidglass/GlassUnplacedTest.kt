package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Glass that is composed but not placed is not drawn. The theme's overlay draws glass from a registry that follows
 * composition, and a layout may keep an element composed after it stops placing it: a lazy list whose content padding
 * grows as the window insets arrive left its last card on the screen, over the one above it.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalFoundationApi::class)
class GlassUnplacedTest {
    private val shape = RoundedCornerShape(12.dp)

    @Composable private fun Page(content: @Composable () -> Unit) = CompositionLocalProvider(LocalDensity provides Density(1f)) {
        Box(Modifier.size(200.dp, 300.dp).testTag("scene")) {
            LiquidGlassTheme(dark = true) {
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize()) {
                        var y = 0f
                        while (y < size.height) { drawRect(Color.Gray, Offset(0f, y), Size(size.width, 8f)); y += 16f }
                    }
                    content()
                }
            }
        }
    }

    private fun ComposeUiTest.shot(): BufferedImage { waitForIdle(); return onNodeWithTag("scene").captureToImage().toAwtImage() }

    private fun differing(a: BufferedImage, b: BufferedImage): Int {
        assertEquals(a.width to a.height, b.width to b.height)
        var n = 0
        for (y in 0 until a.height) for (x in 0 until a.width) if (a.getRGB(x, y) != b.getRGB(x, y)) n++
        return n
    }

    /** Composes and measures its child whatever [placed] is. */
    @Composable private fun MaybePlaced(placed: () -> Boolean, content: @Composable () -> Unit) = Layout(content) { measurables, constraints ->
        val p = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        layout(constraints.maxWidth, constraints.maxHeight) { if (placed()) p.forEach { it.place(40, 80) } }
    }

    private fun unplaces(name: String, glass: @Composable () -> Unit) = runComposeUiTest(testTimeout = 4.minutes) {
        var composed by mutableStateOf(false)
        var there by mutableStateOf(false)
        setContent { Page { if (composed) MaybePlaced({ there }, glass) } }
        val empty = shot()
        composed = true
        val never = shot()
        assertEquals(0, differing(empty, never), "$name: drawn before its layout ever placed it")
        there = true
        val shown = shot()
        there = false
        val gone = shot()
        there = true
        val back = shot()
        println("GLASS_UNPLACED $name: shown ${differing(never, shown)} gone ${differing(never, gone)} back ${differing(shown, back)}")
        assertTrue(differing(never, shown) > 1000, "$name: placed glass is not drawn, or glass never placed is")
        assertEquals(0, differing(never, gone), "$name: still drawn after its layout stopped placing it")
        assertEquals(0, differing(shown, back), "$name: not drawn as before when it is placed again")
    }

    @Test fun anElement() = unplaces("element") { Box(Modifier.size(120.dp, 90.dp).glassEffect(Glass.Regular, shape)) }

    /** Only the outer element is placed again: nothing lays the glass itself out a second time. */
    @Test fun anElementDeepInside() = unplaces("nested") {
        Box(Modifier.size(140.dp, 110.dp)) { Box { Box(Modifier.size(120.dp, 90.dp).glassEffect(Glass.Regular, shape)) } }
    }

    @Test fun aContainer() = unplaces("container") {
        GlassEffectContainer { Box(Modifier.size(120.dp, 90.dp).glassEffect(Glass.Regular, shape)) }
    }

    @Test fun aPieceInAContainer() = runComposeUiTest(testTimeout = 4.minutes) {
        var there by mutableStateOf(false)
        setContent { Page { GlassEffectContainer(Modifier.fillMaxSize()) {
            MaybePlaced({ there }) { Box(Modifier.size(120.dp, 90.dp).glassEffect(Glass.Regular, shape)) }
        } } }
        val never = shot()
        there = true
        val shown = shot()
        there = false
        val gone = shot()
        assertTrue(differing(never, shown) > 1000, "placed glass is not drawn")
        assertEquals(0, differing(never, gone), "still drawn after its layout stopped placing it")
    }

    /** The list opens without insets, then gets them, as an activity does; it must look as if it had opened with them. */
    private fun insetsArrive(state: () -> LazyListState, item: @Composable (Int) -> Unit) {
        var top by mutableStateOf(0.dp)
        val list = @Composable { padding: PaddingValues, s: LazyListState ->
            LazyColumn(Modifier.fillMaxSize(), s, padding) { items(8) { item(it) } }
        }
        lateinit var arrived: BufferedImage
        lateinit var fresh: BufferedImage
        runComposeUiTest(testTimeout = 4.minutes) {
            val s = state()
            setContent { Page { list(PaddingValues(top = top), s) } }
            shot(); top = 40.dp; arrived = shot()
        }
        runComposeUiTest(testTimeout = 4.minutes) {
            val s = state()
            setContent { Page { list(PaddingValues(top = 40.dp), s) } }
            fresh = shot()
        }
        println("GLASS_UNPLACED insets: ${differing(arrived, fresh)}")
        assertEquals(0, differing(arrived, fresh), "the list differs from one that opened with its insets")
    }

    // Items of 90 dp in 300 dp: the fourth starts at 270 without the inset and past the end with it.
    @Test fun aListWhoseInsetsArriveLate() = insetsArrive({ LazyListState() }) {
        Box(Modifier.fillMaxWidth().height(90.dp).glassEffect(Glass.Regular, shape))
    }

    @Test fun aListThatKeepsItemsPastItsEnd() = insetsArrive({ LazyListState(LazyLayoutCacheWindow(ahead = 200.dp, behind = 200.dp)) }) {
        Box(Modifier.fillMaxWidth().height(90.dp).glassEffect(Glass.Regular, shape))
    }

    @Test fun aListOfContainersThatKeepsItemsPastItsEnd() = insetsArrive({ LazyListState(LazyLayoutCacheWindow(ahead = 200.dp, behind = 200.dp)) }) {
        GlassEffectContainer { Box(Modifier.fillMaxWidth().height(90.dp).glassEffect(Glass.Regular, shape)) }
    }
}
