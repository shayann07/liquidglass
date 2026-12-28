package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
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

    private fun assertSame(what: String, before: IntArray, after: IntArray) {
        val off = before.indices.map { i -> (0..16 step 8).maxOf { abs((before[i] ushr it and 255) - (after[i] ushr it and 255)) } }
        println("ONCE $what: ${off.count { it > 0 }} of ${off.size} differ, most ${off.max()}")
        assertTrue(off.max() <= 1, "$what: ${off.count { it > 1 }} pixels, most ${off.max()}")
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

    @Test fun aPageThatMovesInItsOwnLayerIsFollowed() {
        val shifts = listOf(0f, -11f, 7f)
        val before = held(true, false, bands, shifts); val after = held(true, true, bands, shifts)
        assertTrue(!before[0].contentEquals(before[1]), "the page did not move")
        for (i in shifts.indices) assertSame("moved by ${shifts[i]}", before[i], after[i])
    }
}
