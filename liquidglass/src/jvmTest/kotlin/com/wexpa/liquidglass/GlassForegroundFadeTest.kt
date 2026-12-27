package com.wexpa.liquidglass

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/** How the ink on a piece of glass changes ([GlassInk]). */
@OptIn(ExperimentalTestApi::class)
class GlassForegroundFadeTest {
    private val dark = GlassInkLevels(.01f, .02f)
    private val bright = GlassInkLevels(.5f, .6f)

    @Test fun theFirstSampleDoesNotFadeAndLaterOnesTakeTheirTime() = runComposeUiTest {
        mainClock.autoAdvance = false
        lateinit var scope: CoroutineScope
        setContent { scope = rememberCoroutineScope() }
        for ((fade, millis) in listOf(GlassMotion.Ink to 180, GlassMotion.MaterializeReduced to 160)) {
            val ink = GlassInk()
            fun shown() = ink.readable(Color.White, themeDark = true, ratio = GlassInkChoice.Readable)
            assertEquals(Color.White, shown(), "before the page was ever read")
            runOnIdle { ink.judge(bright, true, 0, scope, fade) }
            assertEquals(Color.Black, shown(), "the first sample faded")
            runOnIdle { ink.judge(dark, true, 1000, scope, fade) }
            assertEquals(Color.Black, shown(), "one sample was enough")
            runOnIdle { ink.judge(dark, true, 1250, scope, fade) }
            mainClock.advanceTimeByFrame()
            mainClock.advanceTimeBy(millis - 48L)
            runOnIdle { assertNotEquals(Color.White, shown(), "faster than $millis ms"); assertNotEquals(Color.Black, shown()) }
            mainClock.advanceTimeBy(80)
            runOnIdle { assertEquals(Color.White, shown(), "slower than $millis ms") }
        }
    }

    /** The probe that runs a fade goes with the last text that asked for it; the next probe must not leave the ink half way. */
    @Test fun aFadeThatWasStoppedIsTakenOn() = runComposeUiTest {
        mainClock.autoAdvance = false
        lateinit var scope: CoroutineScope
        setContent { scope = rememberCoroutineScope() }
        val ink = GlassInk()
        fun shown() = ink.readable(Color.White, themeDark = true, ratio = GlassInkChoice.Readable)
        val first = Job()
        val firstProbe = CoroutineScope(scope.coroutineContext + first)
        runOnIdle { ink.judge(bright, true, 0, firstProbe, GlassMotion.Ink) }
        runOnIdle { ink.judge(dark, true, 1000, firstProbe, GlassMotion.Ink); ink.judge(dark, true, 1250, firstProbe, GlassMotion.Ink) }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(80)
        runOnIdle { assertNotEquals(Color.White, shown()); assertNotEquals(Color.Black, shown()); first.cancel() }
        mainClock.advanceTimeBy(400)
        runOnIdle { assertNotEquals(Color.White, shown(), "the fade went on without its probe") }
        runOnIdle { ink.judge(dark, true, 1500, scope, GlassMotion.Ink) }
        mainClock.advanceTimeBy(400)
        runOnIdle { assertEquals(Color.White, shown(), "left between the two sides") }
    }

    /** In the other appearance the app hands over other colours: nothing is said about them until the page was read for it. */
    @Test fun theOtherAppearanceStartsAgain() = runComposeUiTest {
        lateinit var scope: CoroutineScope
        setContent { scope = rememberCoroutineScope() }
        val ink = GlassInk()
        runOnIdle { ink.judge(bright, true, 0, scope, GlassMotion.Ink) }
        assertEquals(Color.Black, ink.readable(Color.White, themeDark = true, ratio = 4.5f))
        assertEquals(Color.White, ink.readable(Color.White, themeDark = false, ratio = 4.5f))
    }
}
