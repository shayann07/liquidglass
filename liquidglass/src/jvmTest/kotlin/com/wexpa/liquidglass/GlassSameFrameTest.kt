package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * What the screen shows on the very frame something changes: a theme that turns dark, and glass that is new. Glass is drawn
 * by the theme's overlay, away from where it is composed, so a change can reach it one frame after the page round it.
 */
@OptIn(ExperimentalTestApi::class)
class GlassSameFrameTest {
    private val out = File("build/reports/atlas/same-frame").apply { mkdirs() }

    private fun BufferedImage.rgb(x: Int, y: Int) = getRGB(x, y).let { listOf(it shr 16 and 255, it shr 8 and 255, it and 255) }

    /** Frames of a scene, rendered one at a time as a window does: each call is one vsync. */
    private class Film(val scene: ImageComposeScene) {
        var time = 0L
        fun frame(): BufferedImage {
            time += 16_666_667L
            val image = scene.render(time)
            val bitmap = org.jetbrains.skia.Bitmap.makeFromImage(image)
            return bitmap.asComposeImageBitmap().toAwtImage()
        }
        fun settle(): BufferedImage { var last = frame(); repeat(40) { last = frame() }; return last }
    }

    private fun film(content: @Composable () -> Unit, block: Film.() -> Unit) {
        val scene = ImageComposeScene(300, 200, Density(1f), content = content)
        try { Film(scene).block() } finally { scene.close() }
    }

    private enum class Host { Direct, Subcomposed, List }

    @Composable private fun Hosted(host: Host, content: @Composable () -> Unit) = when (host) {
        Host.Direct -> Box(Modifier.fillMaxSize()) { content() }
        Host.Subcomposed -> BoxWithConstraints(Modifier.fillMaxSize()) { content() }
        Host.List -> LazyColumn(Modifier.fillMaxSize()) { item { Box(Modifier.size(300.dp, 200.dp)) { content() } } }
    }

    @Composable private fun Chip() = Box(Modifier.offset(100.dp, 60.dp).size(100.dp, 40.dp).glassEffect(Glass.Regular)) {
        Box(Modifier.offset(40.dp, 10.dp).size(20.dp).background(Color.Red))
    }

    private val spots = listOf(110 to 80, 150 to 80, 180 to 80, 150 to 65)

    private fun differ(a: BufferedImage, b: BufferedImage): Int {
        var worst = 0
        for (y in 0 until a.height) for (x in 0 until a.width) { val p = a.rgb(x, y); val q = b.rgb(x, y); for (i in 0..2) worst = maxOf(worst, kotlin.math.abs(p[i] - q[i])) }
        return worst
    }

    @Test fun aThemeChangeReachesTheGlassOnTheSameFrame() {
        for (host in Host.entries) {
            var dark by mutableStateOf(false)
            film({
                LiquidGlassTheme(dark = dark) {
                    Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF202020) else Color(0xFFE0E0E0))) { Hosted(host) { Chip() } }
                }
            }) {
                settle()
                dark = true
                val frames = List(5) { frame() }
                val last = settle()
                println("SAME_FRAME theme $host " + frames.mapIndexed { i, f -> "$i:${differ(f, last)} ${spots.map { (x, y) -> f.rgb(x, y) }}" } + " last ${spots.map { (x, y) -> last.rgb(x, y) }}")
                frames.forEachIndexed { i, f -> assertTrue(differ(f, last) <= 1, "Theme change, $host: frame $i still differs by ${differ(f, last)}") }
            }
        }
    }

    @Test fun newGlassIsThereOnItsFirstFrame() {
        for (host in Host.entries) for (first in listOf(true, false)) {
            var shown by mutableStateOf(first)
            film({
                LiquidGlassTheme(dark = false) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF80A0C0))) { Hosted(host) { if (shown) Chip() } }
                }
            }) {
                if (!first) { settle(); shown = true }
                val frames = List(5) { frame() }
                val last = settle()
                println("SAME_FRAME new $host start=$first " + frames.mapIndexed { i, f -> "$i:${differ(f, last)} ${spots.map { (x, y) -> f.rgb(x, y) }}" } + " last ${spots.map { (x, y) -> last.rgb(x, y) }}")
                frames.forEachIndexed { i, f -> assertTrue(differ(f, last) <= 1, "New glass, $host, start=$first: frame $i differs by ${differ(f, last)}") }
            }
        }
    }

    /** A page swapped for another, as a tab change does: one glass element leaves and a card, a bar and a merged group come. */
    @Test fun aNewPagesGlassComesWithIt() {
        for (host in Host.entries) {
            var page by mutableIntStateOf(0)
            film({
                LiquidGlassTheme(dark = false) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF80A0C0))) {
                        if (page == 0) Chip() else Hosted(host) {
                            Box(Modifier.offset(20.dp, 10.dp).size(120.dp, 50.dp).glassEffect(Glass.Regular)) { Box(Modifier.offset(40.dp, 10.dp).size(20.dp).background(Color.Red)) }
                            GlassTabBar(3, 1, {}, Modifier.offset(20.dp, 80.dp).width(200.dp), style = GlassTabBarStyle.Calm(false)) { _, _ -> }
                            GlassEffectContainer(Modifier.offset(160.dp, 10.dp)) {
                                Row { Box(Modifier.size(40.dp).glassEffect(Glass.Regular)); Box(Modifier.size(40.dp).glassEffect(Glass.Regular)) }
                            }
                        }
                    }
                }
            }) {
                settle(); page = 1
                val frames = List(5) { frame() }
                val last = settle()
                val worst = frames.map { differ(it, last) }
                println("SAME_FRAME page $host $worst")
                frames[0].also { ImageIO.write(it, "png", File(out, "page-$host-0.png")) }
                println("PNG page-$host-0 ${java.util.Base64.getEncoder().encodeToString(File(out, "page-$host-0.png").readBytes())}")
                worst.forEachIndexed { i, w -> assertTrue(w <= 2, "New page, $host: frame $i differs by $w") }
            }
        }
    }

    /** The same two changes under the test clock the rest of the suite uses. */
    @Test fun theTestClockSeesTheSameFrames() = runComposeUiTest(testTimeout = 10.minutes) {
        var dark by mutableStateOf(false)
        var shown by mutableStateOf(false)
        setContent {
            LiquidGlassTheme(dark = dark) {
                Box(Modifier.size(300.dp, 200.dp).background(if (dark) Color(0xFF202020) else Color(0xFFE0E0E0)).testTag("scene")) { if (shown) Chip() }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        fun shot() = onNodeWithTag("scene").captureToImage().toAwtImage()
        shown = true
        val news = List(4) { mainClock.advanceTimeByFrame(); shot() }
        dark = true
        val themes = List(4) { mainClock.advanceTimeByFrame(); shot() }
        println("SAME_FRAME clock new ${news.map { f -> spots.map { (x, y) -> f.rgb(x, y) } }}")
        println("SAME_FRAME clock theme ${themes.map { f -> spots.map { (x, y) -> f.rgb(x, y) } }}")
        assertEquals(List(4) { 0 }, news.map { differ(it, news.last()) }, "New glass")
        assertEquals(List(4) { 0 }, themes.map { differ(it, themes.last()) }, "Theme change")
    }
}
