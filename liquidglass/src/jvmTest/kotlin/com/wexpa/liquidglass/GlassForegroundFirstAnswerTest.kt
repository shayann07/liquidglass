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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** What text on glass is drawn in before that glass was judged, frame by frame, in a dark theme over a white page: white is wrong there. */
@OptIn(ExperimentalTestApi::class)
class GlassForegroundFirstAnswerTest {
    private class Signal(val test: ComposeUiTest) : GlassDrawSignal {
        var onDraw: () -> (() -> Unit)? = { null }
        override fun now(): Long = test.mainClock.currentTime
        override val work: CoroutineDispatcher get() = Dispatchers.Unconfined
        @Composable override fun watch(onDraw: () -> (() -> Unit)?): Boolean { this.onDraw = onDraw; return true }
    }

    private class Scene(val test: ComposeUiTest, val signal: Signal) {
        var page by mutableStateOf(Color.White)
        var dark by mutableStateOf(true)
        var pieces by mutableIntStateOf(1)
        /** A piece that is composed and measured, as a lazy list has its next row ready, and laid out only when told. */
        var ready by mutableStateOf(false)
        var placed by mutableStateOf(false)
        /** Every colour a piece was composed in and drawn in, one after the other. */
        val composed = HashMap<Int, MutableList<Color>>()
        val drawn = HashMap<Int, MutableList<Color>>()

        fun frames(count: Int) = repeat(count) { test.mainClock.advanceTimeByFrame(); test.waitForIdle() }
        /** One frame that is handed over at once. */
        fun draw() = test.runOnIdle { signal.onDraw()?.invoke() }
    }

    private fun Scene.given() = if (dark) Color.White else Color.Black

    @Composable private fun Piece(scene: Scene, n: Int) = Box(Modifier.padding(8.dp).size(120.dp, 44.dp).glassEffect(Glass.Regular)) {
        GlassForeground { readable -> scene.composed.getOrPut(n) { ArrayList() } += readable(scene.given()); Box(Modifier.size(20.dp)) }
        GlassForeground { readable -> Box(Modifier.size(20.dp).drawBehind { val c = readable(scene.given()); scene.drawn.getOrPut(n) { ArrayList() } += c; drawCircle(c) }) }
    }

    private fun scene(dark: Boolean = true, block: Scene.() -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = false
        val scene = Scene(this, Signal(this)).also { it.dark = dark }
        // Composed, laid out and recorded, but the glass is not drawn: the software renderer would take seconds over it.
        val undrawn = DrawnFrames()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassAdaptiveForeground provides true, LocalGlassDrawSignal provides scene.signal) {
                Box(undrawn.modifier) {
                    LiquidGlassTheme(dark = scene.dark) {
                        Box(Modifier.size(200.dp, 640.dp)) {
                            Canvas(Modifier.fillMaxSize()) { drawRect(scene.page) }
                            Column {
                                repeat(scene.pieces) { Piece(scene, it) }
                                if (scene.ready) Layout({ Piece(scene, Ready) }) { measurables, constraints ->
                                    val row = measurables.single().measure(constraints)
                                    layout(row.width, row.height) { if (scene.placed) row.place(0, 0) }
                                }
                            }
                        }
                    }
                }
            }
        }
        scene.block()
    }

    private fun Color.isDark() = luminance() < .05f
    private fun Color.lightness() = convert(ColorSpaces.Oklab).red

    /** The largest change from one of these colours to the next, 1 for white to black. */
    private fun List<Color>.leap() = zipWithNext { a, b -> abs(a.lightness() - b.lightness()) }.maxOrNull() ?: 0f

    /** A row that scrolls in: the page under it was read long before. Text composed in its colour cannot know its glass while it is first composed. */
    @Test fun newGlassOnAPageThatWasReadIsRightFromItsFirstFrame() = scene {
        frames(60)
        pieces++
        frames(12)
        val drawn = drawn.getValue(1)
        assertTrue(drawn.isNotEmpty() && drawn.all { it.isDark() }, "drawn in $drawn")
        val composed = composed.getValue(1)
        assertTrue(composed.last().isDark() && composed.count { !it.isDark() } <= 1, "composed in $composed")
    }

    /** What a lazy list has ready is right before it is there. */
    @Test fun aRowThatIsComposedAheadIsRightWhenItComes() = scene {
        frames(60)
        ready = true
        frames(12)
        assertTrue(composed.getValue(Ready).last().isDark(), "composed ahead in ${composed[Ready]}")
        val before = composed.getValue(Ready).size
        placed = true
        frames(12)
        assertTrue(composed.getValue(Ready).drop(before).all { it.isDark() }, "composed in ${composed[Ready]}")
        val drawn = drawn.getValue(Ready)
        assertTrue(drawn.isNotEmpty() && drawn.all { it.isDark() }, "drawn in $drawn")
    }

    /** Nobody can read a page before it was drawn once. The text of a new screen starts as the theme has it, and what is wrong of that fades. */
    @Test fun aNewScreenDoesNotFlash() = scene {
        frames(60)
        for (colours in listOf(composed.getValue(0), drawn.getValue(0))) {
            assertEquals(Color.White, colours.first())
            assertTrue(colours.last().isDark(), "$colours")
            assertTrue(colours.leap() < .35f, "a leap of ${colours.leap()} in $colours")
        }
    }

    /** The page turned black after it was read, and nothing told of it: new text is wrong until the next reading, and then fades as all other text does. */
    @Test fun aWrongGuessFadesToo() = scene {
        frames(60)
        page = Color.Black
        frames(2)
        pieces++
        frames(12)
        assertTrue(composed.getValue(1).last().isDark(), "the page was read again already: ${composed[1]}")
        val before = composed.getValue(1).size - 1
        draw()
        frames(60)
        val colours = composed.getValue(1).drop(before)
        assertEquals(Color.White, colours.last())
        assertTrue(colours.leap() < .35f, "a leap of ${colours.leap()} in $colours")
    }

    /** The other appearance: the page that was read is the old one, and the app's new background says more than it does. */
    @Test fun aNewThemeIsNotJudgedByTheOldPage() = scene(dark = false) {
        frames(60)
        val before = drawn.getValue(0).size
        dark = true
        page = Color.Black
        frames(12)
        val colours = drawn.getValue(0).drop(before)
        assertTrue(colours.isNotEmpty() && colours.all { it == Color.White }, "$colours")
    }

    private companion object { const val Ready = 100 }
}
