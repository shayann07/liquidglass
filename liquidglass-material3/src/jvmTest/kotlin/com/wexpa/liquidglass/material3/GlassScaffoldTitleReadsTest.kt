@file:OptIn(ExperimentalMaterial3Api::class)

package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassEffectContainer
import com.wexpa.liquidglass.GlassScrollEdgeStyle
import com.wexpa.liquidglass.glassScrollEdge
import com.wexpa.liquidglass.glassEffect
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import androidx.compose.material3.Card as M3Card
import androidx.compose.material3.LargeTopAppBar as M3LargeTopAppBar
import androidx.compose.material3.MediumTopAppBar as M3MediumTopAppBar
import androidx.compose.material3.TopAppBar as M3TopAppBar

/**
 * A glass card scrolled under a `Scaffold`'s top bar leaves the bar's title readable: around the title the screen differs from the one
 * with no card there by no more than the strength iOS 27 leaves a card under a bar (.25 dark, .17 light) of what the full card changes. At rest, and with no glass in the content, the bar changes nothing: the screen is what Material's own bar draws.
 */
@OptIn(ExperimentalTestApi::class)
class GlassScaffoldTitleReadsTest {
    private enum class Bar { Small, Medium, Large }
    private enum class Content { GlassCards, GlassPieces, OpaqueCards, Nothing }

    @Test fun smallDark() = reads(Bar.Small, dark = true)
    @Test fun smallLight() = reads(Bar.Small, dark = false)
    @Test fun mediumDark() = reads(Bar.Medium, dark = true)
    @Test fun mediumLight() = reads(Bar.Medium, dark = false)
    @Test fun largeDark() = reads(Bar.Large, dark = true)
    @Test fun largeLight() = reads(Bar.Large, dark = false)
    @Test fun glassInAContainerDark() = reads(Bar.Small, dark = true, Content.GlassPieces)

    @Test fun atRestNothingChanges() {
        for (bar in Bar.entries) for (dark in listOf(true, false)) {
            val ours = screen(bar, dark, Content.GlassCards, scrolled = false, ours = true)
            val material = screen(bar, dark, Content.GlassCards, scrolled = false, ours = false)
            same(ours, material, "$bar dark=$dark at rest")
        }
    }

    @Test fun withoutGlassNothingChanges() {
        for (bar in Bar.entries) for (dark in listOf(true, false)) {
            val ours = screen(bar, dark, Content.OpaqueCards, scrolled = true, ours = true)
            val material = screen(bar, dark, Content.OpaqueCards, scrolled = true, ours = false)
            same(ours, material, "$bar dark=$dark scrolled, opaque cards")
        }
    }

    /** A bar that is not at the window's top, as in a panel's own `Scaffold`: glass wholly above it has not passed under it. */
    @Test fun glassAboveALowerBarStays() = same(lower(ours = true), lower(ours = false), "glass above a lower bar")

    private fun lower(ours: Boolean): Shot {
        lateinit var shot: Shot
        runDesktopComposeUiTest(360, 640, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(darkColorScheme()) {
                        Scaffold { _ ->
                            Column(Modifier.fillMaxSize()) {
                                Card(Modifier.fillMaxWidth().height(200.dp)) { Text("A card above the panel") }
                                Scaffold(Modifier.weight(1f), topBar = { Bar(Bar.Small, ours) }) { _ -> Box(Modifier.fillMaxSize()) }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            shot = Shot(onRoot().captureToImage().toPixelMap(), 0, 0, 0, 0)
        }
        return shot
    }

    /** For the eye, not asserted: a list with the app's own scroll edge, soft or hard, scrolled under a small bar. */
    @Test fun picturesWithTheAppsScrollEdge() {
        for (style in GlassScrollEdgeStyle.entries) for (dark in listOf(true, false)) runDesktopComposeUiTest(360, 260, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                        val ground = MaterialTheme.colorScheme.background
                        Scaffold(topBar = { TopAppBar({ Text("A title of the screen") }) }) { padding ->
                            val list = LazyListState(1, 40)
                            LazyColumn(Modifier.fillMaxSize().glassScrollEdge(list, ground, height = padding.calculateTopPadding(), style = style,
                                inverted = dark), list, contentPadding = padding) {
                                items(6) { n ->
                                    Box(Modifier.fillMaxWidth().background(if (n % 2 == 0) Color(0xFF9E9E9E) else Color(0xFFD03868)).padding(12.dp)) {
                                        Card(Modifier.fillMaxWidth()) {
                                            Column(Modifier.padding(12.dp)) { repeat(3) { Text("Card $n, a line of words under the title") } }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            val file = File("build/reports/atlas/material3/title-edge-$style-${if (dark) "dark" else "light"}.png").apply { parentFile.mkdirs() }
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", file)
        }
    }

    private class Shot(val pixels: PixelMap, val titleLeft: Int, val titleTop: Int, val titleRight: Int, val titleBottom: Int)

    private fun reads(bar: Bar, dark: Boolean, content: Content = Content.GlassCards) {
        val scrolled = screen(bar, dark, content, scrolled = true, ours = true, save = "$content-$bar-${if (dark) "dark" else "light"}")
        val bare = screen(bar, dark, Content.Nothing, scrolled = true, ours = true)
        // The same card drawn in full over the same title, as under a bar that does nothing to it.
        val full = screen(bar, dark, content, scrolled = true, ours = false)
        val kept = if (dark) .25f else .17f
        var total = 0f
        var strong = 0f
        var count = 0
        var low = 1f; var high = 0f
        var bareLow = 1f; var bareHigh = 0f
        for (x in bare.titleLeft until bare.titleRight) for (y in bare.titleTop until bare.titleBottom) {
            val b = bare.pixels[x, y]
            val s = scrolled.pixels[x, y]
            low = minOf(low, s.green); high = maxOf(high, s.green)
            bareLow = minOf(bareLow, b.green); bareHigh = maxOf(bareHigh, b.green)
            total += apart(s, b); strong += apart(full.pixels[x, y], b); count++
        }
        val mean = total / count
        val whole = strong / count
        println("title-reads $content $bar dark=$dark: under the title $mean, the full card $whole, title range ${high - low} of ${bareHigh - bareLow}")
        assertTrue(bareHigh - bareLow > .6f, "the title is not there: ${bareHigh - bareLow}")
        assertTrue(high - low > (1f - kept) * (bareHigh - bareLow) - .05f, "the title lost its contrast: ${high - low} of ${bareHigh - bareLow}")
        assertTrue(mean < kept * whole + .01f, "the card shows under the title: $mean, the full card $whole")
    }

    private fun apart(a: Color, b: Color) = max(abs(a.red - b.red), max(abs(a.green - b.green), abs(a.blue - b.blue)))

    private fun same(a: Shot, b: Shot, what: String) {
        var differ = 0
        for (x in 0 until a.pixels.width) for (y in 0 until a.pixels.height) if (apart(a.pixels[x, y], b.pixels[x, y]) > .02f) differ++
        assertTrue(differ == 0, "$what: $differ pixels differ from Material's own bar")
    }

    private fun screen(bar: Bar, dark: Boolean, content: Content, scrolled: Boolean, ours: Boolean, save: String? = null): Shot {
        lateinit var shot: Shot
        runDesktopComposeUiTest(360, 640, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                        Scaffold(topBar = { Bar(bar, ours) }) { padding -> Page(content, padding, scrolled) }
                    }
                }
            }
            waitForIdle()
            val image = onRoot().captureToImage()
            // A two-row bar has its title twice: the one shown while it is expanded is the lower.
            val title = onAllNodesWithTag("title", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.maxBy { it.top }
            shot = Shot(image.toPixelMap(), title.left.roundToInt(), title.top.roundToInt(), title.right.roundToInt(), title.bottom.roundToInt())
            if (save != null) {
                val file = File("build/reports/atlas/material3/title-reads-$save.png").apply { parentFile.mkdirs() }
                ImageIO.write(image.toAwtImage(), "png", file)
            }
        }
        return shot
    }

    @Composable private fun Bar(bar: Bar, ours: Boolean) {
        val title: @Composable () -> Unit = { Text("A title of the screen", Modifier.testTag("title")) }
        val clear = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent)
        when (bar) {
            Bar.Small -> if (ours) TopAppBar(title) else M3TopAppBar(title, colors = clear)
            Bar.Medium -> if (ours) MediumTopAppBar(title) else M3MediumTopAppBar(title, colors = clear)
            Bar.Large -> if (ours) LargeTopAppBar(title) else M3LargeTopAppBar(title, colors = clear)
        }
    }

    @Composable private fun Page(content: Content, padding: PaddingValues, scrolled: Boolean) {
        val words: @Composable () -> Unit = {
            Column(Modifier.padding(horizontal = 12.dp)) { repeat(8) { Text("WWWW MMMM words of a card WWWW MMMM", maxLines = 1) } }
        }
        LazyColumn(Modifier.fillMaxSize(), if (scrolled) LazyListState(1, 40) else LazyListState(), contentPadding = padding) {
            items(12) {
                val size = Modifier.fillMaxWidth().height(200.dp)
                when (content) {
                    Content.GlassCards -> Card(size) { words() }
                    Content.GlassPieces -> GlassEffectContainer(size) { Box(size.glassEffect(Glass.Regular, RoundedCornerShape(16.dp))) { words() } }
                    Content.OpaqueCards -> M3Card(size, colors = CardDefaults.cardColors()) { words() }
                    Content.Nothing -> Box(size)
                }
            }
        }
    }
}
