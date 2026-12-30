package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What is drawn several times in a frame is worked out once on the web ([GlassOnce], turned on here). It has to look as if it had been drawn
 * each time, also while the page moves in a layer of its own, which none of the recordings round it hears of.
 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class GlassDrawOnceTest {
    init { startTestGraphics() }

    @AfterTest fun reset() { glassDrawnOnce = skikoKeepsRecordings }

    private val bands: (Offset, Size) -> Color = { p, _ -> if ((p.y / 22f).toInt() % 2 == 0) Color(0xFFE8A050) else Color(0xFF402010) }
    private val pages: List<Pair<String, (Offset, Size) -> Color>> = listOf(
        "blue card" to { p, _ -> if (p.y > 60f) Color(0xFF3CB5F6) else Color.Black }, "orange bands" to bands,
        "type on white" to { p, _ -> if ((p.y / 9f).toInt() % 3 == 0 && (p.x / 5f).toInt() % 2 == 0) Color.Black else Color.White },
    )

    /** The bar with a finger held on its middle for 600 ms; then, for each of [shifts], the page moved that far and drawn once. */
    private fun held(dark: Boolean, once: Boolean, page: (Offset, Size) -> Color, shifts: List<Float> = listOf(0f)): List<IntArray> {
        glassDrawnOnce = once
        // Only the frames that are compared are drawn: one of this lens takes the CPU seconds.
        val frames = DrawnFrames()
        val shift = mutableFloatStateOf(0f)
        return ImageComposeScene(360, 180, Density(1f)) {
            Box(frames.modifier.fillMaxSize()) {
                LiquidGlassTheme(dark = dark, background = if (dark) Color.Black else Color.White) {
                    Box(Modifier.fillMaxSize().graphicsLayer { translationY = shift.floatValue }) {
                        Canvas(Modifier.fillMaxSize()) { for (y in 0 until 180) for (x in 0 until 360 step 5) drawRect(page(Offset(x + .5f, y + .5f), size), Offset(x.toFloat(), y.toFloat()), Size(5f, 1f)) }
                    }
                    GlassTabBar(3, 1, {}, Modifier.offset(20.dp, 90.dp).width(320.dp), GlassTabBarStyle.Calm(dark)) { _, _ -> Box(Modifier.size(20.dp)) }
                }
            }
        }.use { scene ->
            var t = 0L
            fun step() = scene.render((t * 1_000_000L).also { t += 16 })
            repeat(4) { step().close() }
            scene.sendPointerEvent(PointerEventType.Press, Offset(180f, 121f), timeMillis = t)
            repeat(38) { step().close() }
            shifts.map { shift.floatValue = it; frames.on = false; step().close(); frames.on = true; GlassLabScene.pixelsOf(step()) }
        }
    }

    private fun assertSame(what: String, before: IntArray, after: IntArray, most: Int = 1) {
        val off = before.indices.map { i -> (0..16 step 8).maxOf { abs((before[i] ushr it and 255) - (after[i] ushr it and 255)) } }
        println("ONCE $what: ${off.count { it > 0 }} of ${off.size} differ, most ${off.max()}")
        assertTrue(off.max() <= most, "$what: ${off.count { it > most }} pixels, most ${off.max()}")
    }

    @Test fun aHeldLensLooksTheSame() {
        for ((name, page) in pages) assertSame("dark $name", held(true, false, page)[0], held(true, true, page)[0])
        assertSame("light bands", held(false, false, bands)[0], held(false, true, bands)[0])
    }

    /** The pill looks through the bar as well, and is not recorded again when the bar has found its size. */
    @Test fun aBarAtRestLooksTheSame() {
        fun rest(once: Boolean): IntArray {
            glassDrawnOnce = once
            val frames = DrawnFrames()
            return ImageComposeScene(360, 180, Density(1f)) {
                Box(frames.modifier.fillMaxSize()) {
                    LiquidGlassTheme(dark = true, background = Color.Black) {
                        Canvas(Modifier.fillMaxSize()) { for (y in 0 until 180) drawRect(bands(Offset(0f, y + .5f), size), Offset(0f, y.toFloat()), Size(360f, 1f)) }
                        val link = remember { GlassAccessoryLink() }
                        GlassTabBar(3, 1, {}, Modifier.offset(10.dp, 90.dp).width(270.dp), GlassTabBarStyle.Calm(true), trailingAccessory = GlassTabBarAccessory(56.dp, 8.dp, link = link)) { _, _ -> Box(Modifier.size(20.dp)) }
                        Box(Modifier.offset(288.dp, 93.dp).size(56.dp).glassEffect(Glass.Regular.interactive(), link = link))
                    }
                }
            }.use { scene ->
                repeat(8) { scene.render(it * 16_000_000L).close() }
                frames.on = true
                GlassLabScene.pixelsOf(scene.render(8 * 16_000_000L))
            }
        }
        assertSame("at rest", rest(false), rest(true))
    }

    /** A panel over a page with glass on it, with a row on the panel and a button on the row, as on a sheet; the picture, and the milliseconds a frame took. */
    private fun panel(once: Boolean, dark: Boolean): Pair<IntArray, Long> {
        glassDrawnOnce = once
        val frames = DrawnFrames()
        return ImageComposeScene(360, 300, Density(1f)) {
            Box(frames.modifier.fillMaxSize()) {
                LiquidGlassTheme(dark = dark, background = if (dark) Color.Black else Color.White) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Brush.verticalGradient(listOf(Color(0xFFE8A050), Color(0xFF402010))))
                    }
                    Box(Modifier.offset(20.dp, 230.dp).size(300.dp, 56.dp).glassEffect(Glass.Regular))
                    GlassOverlay {
                        Box(Modifier.offset(20.dp, 40.dp).size(320.dp, 220.dp).glassEffect(Glass.Regular, RoundedCornerShape(32.dp))) {
                            Box(Modifier.offset(24.dp, 30.dp).size(270.dp, 60.dp).glassEffect(Glass.Regular, RoundedCornerShape(30.dp))) {
                                Box(Modifier.offset(8.dp, 8.dp).size(120.dp, 44.dp).glassEffect(Glass.Regular))
                            }
                            Box(Modifier.offset(24.dp, 130.dp).size(160.dp, 48.dp).glassEffect(Glass.Regular))
                        }
                    }
                }
            }
        }.use { scene ->
            repeat(6) { scene.render(it * 16_000_000L).close() }
            frames.on = true
            // The least of four: other work on the machine only adds to it.
            var least = Long.MAX_VALUE
            val last = (6..9).map { i ->
                val start = System.nanoTime()
                GlassLabScene.pixelsOf(scene.render(i * 16_000_000L)).also { least = minOf(least, (System.nanoTime() - start) / 1_000_000) }
            }.last()
            last to least
        }
    }

    /** Glass on glass on a panel: each looks through the panel, whose own glass is worked out once for all of them. */
    @Test fun whatLiesOnAPanelDoesNotDrawThePanelAgain() {
        for (dark in listOf(true, false)) {
            val (before, often) = panel(false, dark); val (after, seldom) = panel(true, dark)
            println("ONCE panel dark=$dark: $often ms, now $seldom ms")
            // The page has no hard edges: a copy at a quarter of the size takes other rows of those from a picture than from the page itself.
            // A picture is rounded to whole levels, which is one level here, and two on the outline of the row's round ends: 41 pixels dark, 5 light.
            assertSame("a panel, dark=$dark", before, after, most = 2)
            val two = before.indices.count { i -> (0..16 step 8).any { abs((before[i] ushr it and 255) - (after[i] ushr it and 255)) > 1 } }
            assertTrue(two <= 60, "$two pixels are off by two levels")
            assertTrue(seldom * 2 <= often, "$seldom ms, $often without")
        }
    }

    /**
     * A panel with a button on it and a bar that gets another colour in every frame, then over a page that moves: the picture after the colours and after
     * the page, and how many pictures were recorded meanwhile for the colours.
     */
    private fun changes(once: Boolean): Triple<IntArray, IntArray, Int> {
        glassDrawnOnce = once
        val frames = DrawnFrames(); val share = mutableFloatStateOf(0f); val moved = mutableFloatStateOf(0f)
        return ImageComposeScene(360, 300, Density(1f)) {
            Box(frames.modifier.fillMaxSize()) {
                LiquidGlassTheme(dark = true, background = Color.Black) {
                    Canvas(Modifier.fillMaxSize()) { drawRect(Brush.verticalGradient(listOf(Color(0xFFE8A050), Color(0xFF402010)), startY = moved.floatValue, endY = 300f + moved.floatValue)) }
                    GlassOverlay {
                        Box(Modifier.offset(20.dp, 40.dp).size(320.dp, 220.dp).glassEffect(Glass.Regular, RoundedCornerShape(32.dp))) {
                            Box(Modifier.offset(24.dp, 130.dp).size(160.dp, 48.dp).glassEffect(Glass.Regular))
                            Canvas(Modifier.offset(24.dp, 30.dp).size(200.dp, 20.dp)) { drawRect(Color.White.copy(alpha = share.floatValue)) }
                        }
                    }
                }
            }
        }.use { scene ->
            var t = 0
            fun step() = scene.render(t++ * 16_000_000L)
            repeat(8) { step().close() }
            val before = GlassOnce.recordings
            repeat(5) { share.floatValue += .1f; step().close() }
            val recorded = GlassOnce.recordings - before
            frames.on = true; share.floatValue += .1f
            val coloured = GlassLabScene.pixelsOf(step())
            moved.floatValue = 120f
            Triple(coloured, GlassLabScene.pixelsOf(step()), recorded)
        }
    }

    /** What else is on a panel may change in every frame, as a text that fades does: the panel's glass, all its blurs, is not worked out again for that. */
    @Test fun whatChangesOnAPanelDoesNotRecordItsGlassAgain() {
        val before = changes(false); val after = changes(true)
        println("ONCE panel recorded ${after.third} pictures for five changes on it")
        assertEquals(0, after.third)
        assertSame("the colours", before.first, after.first, most = 2)
        assertTrue(before.first.indices.count { before.first[it] != before.second[it] } > 10_000, "the page does not show through")
        assertSame("the page under it", before.second, after.second, most = 2)
    }

    /** The page under a panel is drawn from a picture that is recorded once: the page moves in its own layer, and the panel's dimming changes. */
    @Test fun thePageUnderADimmedPanelIsFollowed() {
        fun film(once: Boolean, smooth: Boolean): List<IntArray> {
            glassDrawnOnce = once
            val frames = DrawnFrames()
            var shift by mutableStateOf(0f); var dim by mutableStateOf(.1f)
            return ImageComposeScene(300, 240, Density(1f)) {
                Box(frames.modifier.fillMaxSize()) {
                    LiquidGlassTheme(dark = true, background = Color.Black) {
                        Canvas(Modifier.fillMaxSize().graphicsLayer { translationY = shift }) {
                            if (smooth) drawRect(Brush.verticalGradient(listOf(Color(0xFFE8A050), Color(0xFF402010))))
                            else for (y in 0 until 240) drawRect(bands(Offset(0f, y + .5f), size), Offset(0f, y.toFloat()), Size(300f, 1f))
                        }
                        GlassOverlay {
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim }.background(Color.Black))
                            Box(Modifier.offset(20.dp, 60.dp).size(260.dp, 140.dp).glassEffect(Glass.Regular, RoundedCornerShape(32.dp)))
                        }
                    }
                }
            }.use { scene ->
                repeat(6) { scene.render(it * 16_000_000L).close() }
                frames.on = true
                listOf(0f to .1f, 0f to .5f, 23f to .5f, 23f to .1f).mapIndexed { i, (y, d) ->
                    shift = y; dim = d
                    GlassLabScene.pixelsOf(scene.render((6 + i) * 16_000_000L))
                }
            }
        }
        val before = film(false, true); val after = film(true, true)
        for (i in before.indices) assertSame("dimmed panel, picture $i", before[i], after[i])
        // With hard edges, of which a small copy takes other rows from a picture: far nearer than the last picture is.
        val bandsBefore = film(false, false); val bandsAfter = film(true, false)
        for (i in bandsBefore.indices) assertSame("dimmed panel over bands, picture $i", bandsBefore[i], bandsAfter[i], most = 3)
        for (i in 1 until before.size) for (pages in listOf(before, bandsBefore)) {
            assertTrue(pages[i].indices.maxOf { k -> (0..16 step 8).maxOf { abs((pages[i][k] ushr it and 255) - (pages[i - 1][k] ushr it and 255)) } } > 30, "hardly anything changed in picture $i")
        }
    }

    @Test fun aPageThatMovesInItsOwnLayerIsFollowed() {
        val shifts = listOf(0f, -11f, 7f)
        val before = held(true, false, bands, shifts); val after = held(true, true, bands, shifts)
        assertTrue(!before[0].contentEquals(before[1]), "the page did not move")
        for (i in shifts.indices) assertSame("moved by ${shifts[i]}", before[i], after[i])
    }
}
