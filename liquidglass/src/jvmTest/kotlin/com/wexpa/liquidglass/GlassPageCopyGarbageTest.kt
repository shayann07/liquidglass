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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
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
        val collecting = AtomicBoolean(true); val collections = AtomicInteger()
        val collector = thread(isDaemon = true) { while (collecting.get()) { System.gc(); Thread.sleep(collections.incrementAndGet() % 7L) } }
        try {
            // The canvas that nothing held was gone within the first few of them.
            repeat(40) { assertContentEquals(expected, copy(heavy), "copy $it") }
        } finally {
            collecting.set(false)
            collector.join(30_000)
        }
        assertFalse(collector.isAlive, "the collector is still running")
        println("PAGE_COPY collections ${collections.get()}")
        assertTrue(collections.get() > 20, "only ${collections.get()} collections during 40 copies")
    }

    @Test fun `the copy has the pixels of the layer's own bitmap`() = layers { _, heavy ->
        val own = IntArray(size.width * size.height)
        runBlocking { heavy.toImageBitmap() }.toPixelMap(buffer = own)
        assertContentEquals(own, copy(heavy))
    }
}
