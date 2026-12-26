package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** How often [LocalGlassAdaptiveForeground] has the page read. Every number is the design's, authored. */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassForegroundProbeTest {
    @AfterTest fun reset() = LiquidGlassDiagnostics.reset()

    /** The test's clock, and draws that are told of only when the test says so; [tells] false is a platform that cannot. */
    private class Signal(val test: ComposeUiTest, val tells: Boolean) : GlassDrawSignal {
        var onDraw: () -> (() -> Unit)? = { null }
        override fun now(): Long = test.mainClock.currentTime
        override val work: CoroutineDispatcher get() = Dispatchers.Unconfined
        @Composable override fun watch(onDraw: () -> (() -> Unit)?): Boolean { this.onDraw = onDraw; return tells }
    }

    private class Scene(val test: ComposeUiTest, val signal: Signal) {
        var page by mutableStateOf(Color.Black)
        var pieces by mutableIntStateOf(1)
        var dialog by mutableStateOf(false)
        var container by mutableStateOf(false)
        var contrast by mutableStateOf(0f)
        lateinit var region: GlassRegion
        val shown = HashMap<Int, Color>()
        val reads get() = region.probes.sumOf { it.reads }

        fun pass(millis: Long, drawing: Boolean = false) {
            val end = test.mainClock.currentTime + millis
            while (test.mainClock.currentTime < end) { if (drawing) draw(); test.mainClock.advanceTimeByFrame() }
        }

        /** One frame that is handed over at once. */
        fun draw() = test.runOnIdle { signal.onDraw()?.invoke() }
    }

    private fun scene(tells: Boolean, block: Scene.() -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = false
        val scene = Scene(this, Signal(this, tells))
        // Composed, laid out and recorded, but the glass is not drawn: the software renderer would take seconds over it.
        val undrawn = DrawnFrames()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassAdaptiveForeground provides true, LocalGlassDrawSignal provides scene.signal) {
                Box(undrawn.modifier) {
                LiquidGlassTheme(dark = true, increaseContrast = scene.contrast) {
                    scene.region = LocalGlassRegion.current!!
                    Box(Modifier.size(200.dp, 640.dp)) {
                        Canvas(Modifier.fillMaxSize()) { drawRect(scene.page) }
                        Column { repeat(scene.pieces) { Piece(scene, it) } }
                        if (scene.container) GlassEffectContainer(Modifier.padding(top = 300.dp)) { Piece(scene, 200) }
                        if (scene.dialog) GlassOverlay { Piece(scene, 100) }
                    }
                }
                }
            }
        }
        scene.pass(300)
        scene.block()
    }

    @Composable private fun Piece(scene: Scene, n: Int) = Box(Modifier.padding(8.dp).size(120.dp, 44.dp).glassEffect(Glass.Regular)) {
        GlassForeground { readable -> val c = readable(Color.White); scene.shown[n] = c; Box(Modifier.size(20.dp)) }
    }

    @Test fun nothingIsReadAtRest() = scene(tells = true) {
        val before = reads
        assertTrue(before >= 1, "the page was never read")
        pass(10_000)
        assertEquals(before, reads, "the page was read at rest")
    }

    @Test fun atMostFourASecondWhileDrawingAndOnceAfter() = scene(tells = true) {
        pass(1000)
        val before = reads
        pass(5000, drawing = true)
        val drawing = reads - before
        assertTrue(drawing in 18..21, "$drawing reads in 5 s of drawing")
        pass(ProbeEveryMillis + ProbeSettleMillis + 40)
        assertEquals(1, reads - before - drawing, "the page as it came to rest is read once")
        pass(5000)
        assertEquals(1, reads - before - drawing, "and then no more")
    }

    /** One frame by itself, such as a jump to another page. The read just before it saw the old page; the one after sees the new. */
    @Test fun aSingleDrawIsFollowedByARead() = scene(tells = true) {
        pass(1000)
        page = Color.White
        draw()
        pass(ProbeEveryMillis + ProbeSettleMillis + 1000)
        assertTrue(shown.getValue(0).red < .2f, "white text over a page that turned white: ${shown[0]}")
    }

    /** Every frame begins before the last one is handed over: a device that cannot keep up is not given more to do. */
    @Test fun aBusyRenderThreadIsLeftAlone() = scene(tells = true) {
        pass(1000)
        val before = reads
        var last: (() -> Unit)? = null
        repeat(60) { test.runOnIdle { val next = signal.onDraw(); last?.invoke(); last = next }; test.mainClock.advanceTimeByFrame() }
        assertEquals(before, reads, "read while the render thread was busy")
        test.runOnIdle { last?.invoke() }
        assertEquals(before + 1, reads, "not read after the last frame was handed over")
    }

    /** A device that cannot keep up reads the page once, as it comes to rest. That is enough for text to change side. */
    @Test fun oneReadAtRestIsEnoughToChangeSide() = scene(tells = true) {
        pass(1000)
        val before = reads
        page = Color.White
        // Handed over only after the next frame has begun, or never.
        repeat(30) { test.runOnIdle { signal.onDraw() }; test.mainClock.advanceTimeByFrame() }
        pass(2000)
        assertEquals(before + 1, reads, "the page was read once")
        assertTrue(shown.getValue(0).red < .2f, "white text over a page that came to rest white: ${shown[0]}")
    }

    /** Glass that comes later has its colour from the page as last read, long before the next read. */
    @Test fun newGlassIsJudgedAtOnce() = scene(tells = true) {
        page = Color.White
        draw()
        pass(2000)
        val before = reads
        pieces++
        repeat(4) { test.mainClock.advanceTimeByFrame(); test.waitForIdle() }
        assertEquals(before, reads)
        assertTrue(shown.getValue(pieces - 1).red < .2f, "new white text over a white page: ${shown[pieces - 1]}")
    }

    @Test fun withoutASignalTheTimerSlowsDown() = scene(tells = false) {
        pass(3000)
        val before = reads
        pass(10_000)
        assertTrue(reads - before in 9..11, "${reads - before} reads in 10 s at rest")
        page = Color.White
        // It takes up to a second to notice, then looks four times a second again.
        pass(1100)
        val noticed = reads
        pass(1000)
        assertTrue(reads - noticed in 3..4, "${reads - noticed} reads in the second after a change")
        assertTrue(shown.getValue(0).red < .2f, "${shown[0]}")
    }

    @Test fun tenPiecesShareOne() = scene(tells = true) {
        pieces = 10
        pass(1000)
        assertEquals(10, shown.size)
        assertEquals(1, region.probes.size)
        val before = reads
        pass(1000, drawing = true)
        assertTrue(reads - before in 3..5, "${reads - before}")
        pieces = 0
        pass(200)
        assertEquals(0, region.probes.size, "nobody asks, and there is still a probe")
    }

    /** What lies under a dialog is another recording: one more probe, while it is open. */
    @Test fun aDialogHasItsOwn() = scene(tells = true) {
        dialog = true
        pass(500)
        assertEquals(2, region.probes.size)
        dialog = false
        pass(500)
        assertNull(region.probes.single().portal)
    }

    /** A member of a container has no glass of its own, and is read with the rest of the page. */
    @Test fun aContainersMembersAreFollowedToo() = scene(tells = true) {
        page = Color.White
        container = true
        pass(1500, drawing = true)
        assertTrue(shown.getValue(200).red < .2f, "${shown[200]}")
        assertEquals(1, region.probes.size)
    }

    @Test fun noneAtFullIncreaseContrast() = scene(tells = true) {
        page = Color.White
        pass(2000, drawing = true)
        assertTrue(shown.getValue(0).red < .2f, "${shown[0]}")
        contrast = 1f
        pass(1000, drawing = true)
        assertEquals(0, region.probes.size)
        assertEquals(Color.White, shown[0], "on the theme's solid the theme's ink is right")
    }

    @Test fun noneWithTheStandIn() {
        LiquidGlassDiagnostics.standIn = true
        scene(tells = true) {
            pass(1000, drawing = true)
            assertEquals(0, region.probes.size)
            assertEquals(Color.White, shown[0])
        }
    }

    /** The pace alone, at three frame rates: no two reads closer than a quarter of a second, and the last one after the last draw. */
    @Test fun thePaceHoldsAtAnyFrameRate() {
        for (frame in listOf(8L, 11L, 16L)) for (length in listOf(1L, 90L, 251L, 777L, 5000L)) {
            val pace = GlassProbePace()
            val reads = ArrayList<Long>()
            var now = 1000L
            val stop = now + length
            var last = 0L
            while (now < stop + 2000) {
                if (now < stop && (now - 1000) % frame == 0L) { last = now; pace.onDraw(now)?.let { if (pace.onHandedOver(it, now)) { pace.onRead(now); reads += now } } }
                if (pace.settlesIn(now) == 0L) { pace.onRead(now); reads += now }
                now++
            }
            assertTrue(reads.zipWithNext().all { (a, b) -> b - a >= ProbeEveryMillis }, "$frame ms frames for $length ms: $reads")
            assertTrue(reads.last() - last in ProbeSettleMillis..ProbeEveryMillis + ProbeSettleMillis, "$frame ms frames for $length ms: last draw $last, $reads")
            assertEquals(1, reads.count { it > last }, "$frame ms frames for $length ms: last draw $last, $reads")
        }
    }
}
