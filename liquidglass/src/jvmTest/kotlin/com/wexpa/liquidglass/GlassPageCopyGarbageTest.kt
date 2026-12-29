package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * The page is copied for readable text while an app runs, and a garbage collection can fall into the native draw. With
 * [GraphicsLayer.toImageBitmap] that freed the canvas in use, and the process ended with SIGSEGV in `SkCanvas::restore`.
 */
@OptIn(ExperimentalTestApi::class)
class GlassPageCopyGarbageTest {
    init { startTestGraphics() }

    private val size = IntSize(64, 64)

    /** [count] translucent circles: the more, the longer the native draw. */
    private fun DrawScope.circles(count: Int) = repeat(count) { i ->
        drawCircle(Color(0xFF000000.toInt() or (i * 2654435)).copy(alpha = .3f), 6f + i % 23, Offset((i * 7 % 64).toFloat(), (i * 13 % 64).toFloat()))
    }

    private fun layers(block: (light: GraphicsLayer, heavy: GraphicsLayer) -> Unit) = runComposeUiTest(testTimeout = 5.minutes) {
        lateinit var made: List<GraphicsLayer>
        setContent { made = List(2) { rememberGraphicsLayer() } }
        waitForIdle()
        runOnIdle {
            made.zip(listOf(1, 12_000)).forEach { (layer, count) -> layer.record(Density(1f), LayoutDirection.Ltr, size) { circles(count) } }
            block(made[0], made[1])
        }
    }

    private fun copy(layer: GraphicsLayer) = IntArray(size.width * size.height).also { into ->
        runBlocking { glassPageCopier().copy(layer, size, into, Dispatchers.Unconfined) }
    }

    @Test fun `a garbage collection during the copy leaves its canvas alone`() = layers { light, heavy ->
        // Only compiled code lets go of an object before the end of its call.
        repeat(20_000) { copy(light) }
        val expected = copy(heavy)
        var collecting = true; var collections = 0
        val collector = thread(isDaemon = true) { while (collecting) { System.gc(); collections++; Thread.sleep(collections % 7L) } }
        var copies = 0
        try {
            val end = System.nanoTime() + 12_000_000_000L
            while (System.nanoTime() < end) { assertContentEquals(expected, copy(heavy), "copy $copies"); copies++ }
        } finally {
            collecting = false
            collector.join()
        }
        println("PAGE_COPY copies $copies, collections $collections")
        assertTrue(copies > 100 && collections > 100, "$copies copies met $collections collections")
    }

    @Test fun `the copy has the pixels of the layer's own bitmap`() = layers { _, heavy ->
        val own = IntArray(size.width * size.height)
        runBlocking { heavy.toImageBitmap() }.toPixelMap(buffer = own)
        assertContentEquals(own, copy(heavy))
    }
}
