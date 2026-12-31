package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.use
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher

/**
 * What is SEEN of text on glass on a new screen, frame by frame, from the drawn pixels: a dark theme over a white page, where
 * the theme's white is the wrong colour. One mark lies inside its [GlassForeground]; the other beside an empty one that only
 * hands the colour over, as the Material buttons do.
 *
 * A strength is how far a mark has gone from the glass under it towards white (above 0) or black (below 0), 1 being all the way.
 */
@OptIn(ExperimentalTestApi::class)
class GlassForegroundFirstColourTest {
    /** The pixel work waits while [held], as on a device that has not answered yet. */
    private class Work : CoroutineDispatcher() {
        var held = false
        private val waiting = ArrayList<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { if (held) waiting += block else block.run() }
        fun release() { held = false; waiting.toList().also { waiting.clear() }.forEach { it.run() } }
    }

    private class Signal(val clock: () -> Long, val tells: Boolean) : GlassDrawSignal {
        override fun now(): Long = clock()
        override val work = Work()
        @Composable override fun watch(onDraw: () -> (() -> Unit)?): Boolean = tells
    }

    private class Seen(val inside: Float, val beside: Float) {
        override fun toString() = "%.2f/%.2f".format(inside, beside)
    }

    private class Scene(val test: ComposeUiTest, val signal: Signal) {
        var second by mutableStateOf(false)
        var sheet by mutableStateOf(false)
        fun waitForScene() = test.waitForIdle()

        /** The first piece, or the second, as it is on screen now. */
        fun see(piece: Int = 0): Seen = seenIn(test.onNodeWithTag("scene").captureToImage().toPixelMap(), piece)

        /** What is on screen now and after each of the next [count] - 1 frames. */
        fun watch(count: Int, piece: Int = 0, between: (frame: Int) -> Unit = {}): List<Seen> = List(count) { frame ->
            if (frame > 0) { between(frame); test.mainClock.advanceTimeByFrame(); test.waitForIdle() }
            see(piece)
        }
    }

    @Composable private fun Screen(scene: Scene?) = LiquidGlassTheme(dark = true) {
        Box(Modifier.size(136.dp, 120.dp)) {
            Canvas(Modifier.fillMaxSize()) { drawRect(Color.White) }
            Piece(0)
            if (scene?.second == true) Piece(60)
            if (scene?.sheet == true) GlassOverlay { Piece(60) }
        }
    }

    @Composable private fun Mark(at: Int, readable: (Color) -> Color) =
        Box(Modifier.offset(at.dp, 12.dp).size(20.dp).drawBehind { drawRect(readable(Color.White)) })

    @Composable private fun Piece(top: Int) = Box(Modifier.offset(8.dp, (top + 8).dp).size(120.dp, 44.dp).glassEffect(Glass.Regular)) {
        GlassForeground(Modifier.size(52.dp, 44.dp)) { readable -> Mark(12, readable) }
        val found = remember { mutableStateOf<((Color) -> Color)?>(null) }
        GlassForeground { readable -> SideEffect { found.value = readable } }
        Mark(44) { found.value?.invoke(it) ?: it }
    }

    private fun scene(tells: Boolean = true, held: Boolean = false, reduceMotion: Boolean = false, adaptive: Boolean = true, running: Boolean = false, block: Scene.() -> Unit) =
        runComposeUiTest {
            mainClock.autoAdvance = running
            val scene = Scene(this, Signal({ mainClock.currentTime }, tells).also { it.work.held = held })
            val drawn = DrawnFrames().also { it.on = true }
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f), LocalGlassAdaptiveForeground provides adaptive, LocalGlassDrawSignal provides scene.signal,
                    LocalGlassSystemAccessibility provides GlassSystemAccessibility(reduceMotion = reduceMotion),
                ) {
                    Box(drawn.modifier.testTag("scene").size(136.dp, 120.dp)) {
                        Screen(scene)
                    }
                }
            }
            scene.block()
        }

    /** White is never to be seen, and black is there in full in the end. Returns the first frame it is. */
    private fun neverWrong(seen: List<Seen>): Int {
        println("strengths by frame: $seen")
        assertTrue(seen.all { it.inside <= Wrong && it.beside <= Wrong }, "white was to be seen: $seen")
        val right = seen.indexOfFirst { it.inside <= -Right && it.beside <= -Right }
        assertTrue(right >= 0 && seen.drop(right).all { it.inside <= -Right && it.beside <= -Right }, "not black to stay: $seen")
        println("right from frame $right")
        return right
    }

    @Test fun aNewScreenNeverShowsTheWrongColour() = scene { neverWrong(watch(30)) }

    /** The desktop and the web are not told of draws. */
    @Test fun noneWhereThePageIsReadOnATimer() = scene(tells = false) { neverWrong(watch(30)) }

    /** A device that takes two frames over the pixels. */
    @Test fun noneWhereTheAnswerTakesLonger() = scene(held = true) {
        neverWrong(watch(30) { if (it == 3) signal.work.release() })
    }

    /** After the limit the text is there in the theme's colour, answer or none. */
    @Test fun aPageThatNeverAnswersDoesNotKeepTheTextAway() = scene(held = true) {
        val seen = watch(30)
        println("never answered: $seen")
        assertTrue(seen.drop(Seen).all { it.inside >= Right && it.beside >= Right }, "no text after $Seen frames: $seen")
        signal.work.release()
    }

    /** With less motion the text is not faded in: it is not there, and then it is. */
    @Test fun withLessMotionItIsSimplyThere() = scene(reduceMotion = true) {
        val seen = watch(30)
        val right = neverWrong(seen)
        val full = seen.last()
        assertTrue(seen.take(right).all { kotlin.math.abs(it.inside) < Gone } && seen.drop(right).all { kotlin.math.abs(it.inside - full.inside) < Gone }, "faded: $seen")
    }

    /** Only the first screen waits: glass that comes later is there at once. */
    @Test fun laterGlassIsNotHeldBack() = scene {
        watch(30)
        second = true
        test.mainClock.advanceTimeByFrame(); test.waitForIdle()
        test.mainClock.advanceTimeByFrame(); test.waitForIdle()
        val seen = see(1)
        assertTrue(seen.inside <= -Right, "$seen")
    }

    /** A row or a sheet that comes while the first text is still fading in: the page was read, so it starts as it always did. */
    @Test fun aRowThatComesDuringTheFadeIsNotHeldBack() = comesDuringTheFade { second = true }

    @Test fun aSheetThatComesDuringTheFadeIsNotHeldBack() = comesDuringTheFade { sheet = true }

    private fun comesDuringTheFade(come: Scene.() -> Unit) = scene {
        var frames = 0
        while (see().inside > -Gone) { check(++frames < Seen + 4) { "no text" }; test.mainClock.advanceTimeByFrame(); test.waitForIdle() }
        come()
        test.mainClock.advanceTimeByFrame(); test.waitForIdle()
        val first = see(1)
        // The mark beside is handed its colour one frame late, as a button's text is: there at once, right from the next.
        assertTrue(first.inside <= -Right && kotlin.math.abs(first.beside) >= Right, "held back: $first")
        test.mainClock.advanceTimeByFrame(); test.waitForIdle()
        val next = see(1)
        assertTrue(next.inside <= -Right && next.beside <= -Right, "$next")
    }

    /** An app's screenshot test: its clock runs by itself, and idle means that the text is there, answer or none. */
    @Test fun withARunningClockIdleMeansSeen() {
        for (held in listOf(false, true)) scene(held = held, running = true) {
            waitForScene()
            val seen = see()
            assertTrue(kotlin.math.abs(seen.inside) >= Right && kotlin.math.abs(seen.beside) >= Right, "held=$held: $seen")
            signal.work.release()
        }
    }

    /** A browser's tab in the background, or a very slow phone: the text is there with the first frame after a tenth of a second. */
    @Test fun framesFarApartDoNotKeepTheTextAway() {
        for (held in listOf(false, true)) for (apart in listOf(120L, 1000L)) {
            var now = 0L
            val signal = Signal({ now }, tells = true).also { it.work.held = held }
            ImageComposeScene(136, 120, Density(1f)) {
                CompositionLocalProvider(LocalGlassAdaptiveForeground provides true, LocalGlassDrawSignal provides signal) { Screen(null) }
            }.use { scene ->
                fun see() = seenIn(scene.render(now * 1_000_000L).toComposeImageBitmap().toPixelMap())
                val first = see()
                now += apart
                val second = see()
                println("held=$held, $apart ms apart: $first then $second")
                assertTrue(kotlin.math.abs(first.inside) < Gone, "seen in the first frame: $first")
                // Frames this far apart end the wait before the page can be read: the theme's white, until it is.
                assertTrue(second.inside >= Right && second.beside >= Right, "held=$held, $apart ms: $second")
                if (held) return@use
                repeat(6) { now += apart; see() }
                val last = see()
                assertTrue(last.inside <= -Right && last.beside <= -Right, "the page was read and the text did not follow: $last")
            }
            signal.work.release()
        }
    }

    @Test fun nothingIsHeldBackWhereTextDoesNotFollowThePage() = scene(adaptive = false) {
        val first = see()
        assertTrue(first.inside >= Right && first.beside >= Right, "$first")
    }

    private companion object {
        fun seenIn(pixels: PixelMap, piece: Int = 0): Seen {
            fun light(x: Int) = pixels[x, piece * 60 + 30].convert(ColorSpaces.Oklab).red
            val glass = light(104)
            fun strength(x: Int) = (light(x) - glass).let { if (it > 0f) it / (1f - glass) else it / glass }
            return Seen(strength(30), strength(62))
        }

        /** How much of the wrong colour counts as seen, and of the right one as there. Authored. */
        const val Wrong = .2f
        const val Right = .4f
        const val Gone = .03f
        /** The library waits 5 frames; with the effect's start and the fade, its text is well there by this one. */
        const val Seen = 10
    }
}
