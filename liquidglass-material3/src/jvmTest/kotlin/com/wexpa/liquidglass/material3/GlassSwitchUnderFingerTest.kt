package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The switch's track under a finger that carries its knob. Measured on iOS 27.4 (a held switch dragged to the other side, dark and
 * light): the track takes that side's colour as the knob reaches the other end, not at the middle, in about 0.23 s, before the finger
 * lifts. The way back is authored (no recording has one): the colour returns when the knob reaches the first end again.
 */
@OptIn(ExperimentalTestApi::class)
class GlassSwitchUnderFingerTest {
    private val scale = 4f
    private val calls = ArrayList<Boolean>()
    private var checked by mutableStateOf(true)
    private var rightToLeft = false

    /** The host accepts what it is asked unless [accepts] is false. */
    private fun ComposeUiTest.show(accepts: Boolean = true, enabled: Boolean = true) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(scale),
                LocalLayoutDirection provides if (rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(darkColorScheme()) {
                    Box(Modifier.background(Color(44, 44, 44)).padding(24.dp)) {
                        Switch(checked, { calls += it; if (accepts) checked = it }, Modifier.testTag("sw"), enabled = enabled)
                    }
                }
            }
        }
        mainClock.advanceTimeBy(600)
    }

    /** The track [fromLeft] dp from its left end, at mid height: a slice the held bubble leaves free when it is at the other end. */
    private fun ComposeUiTest.track(fromLeft: Float): Color {
        val px = onNodeWithTag("sw").captureToImage().toPixelMap()
        return px[(fromLeft * scale).toInt(), px.height / 2]
    }

    private fun isGreen(c: Color) = c.green - c.red > .3f
    private fun isGrey(c: Color) = c.green - c.red < .06f

    /** Holds the knob [fromLeft] dp from the track's left end until the bubble is up. */
    private fun ComposeUiTest.hold(fromLeft: Float) {
        onNodeWithTag("sw").performTouchInput { down(Offset(fromLeft * scale, height / 2f)) }
        mainClock.advanceTimeBy(600)
    }

    /** Carries the finger [dp] to the right, or to the left where negative, in small steps, and lets the knob arrive. */
    private fun ComposeUiTest.carry(dp: Float) {
        repeat(10) {
            onNodeWithTag("sw").performTouchInput { moveBy(Offset(dp * scale / 10, 0f)) }
            mainClock.advanceTimeByFrame()
        }
        mainClock.advanceTimeBy(700)
    }

    private fun ComposeUiTest.lift() {
        onNodeWithTag("sw").performTouchInput { up() }
        mainClock.advanceTimeBy(1200)
    }

    @Test fun theTrackTakesTheOtherSidesColourUnderTheFinger() = runDesktopComposeUiTest(480, 320, testTimeout = 3.minutes) {
        show()
        hold(42.5f)
        carry(-28f)
        val there = track(59f)
        assertTrue(isGrey(there), "the knob is at the off end and the track is not its grey: $there")
        assertEquals(emptyList(), calls, "told before the finger lifted")
        lift()
        assertEquals(listOf(false), calls, "told once, on release")
        assertTrue(isGrey(track(59f)), "off after the lift: ${track(59f)}")
    }

    @Test fun halfWayItKeepsItsColour() = runDesktopComposeUiTest(480, 320, testTimeout = 3.minutes) {
        show()
        hold(42.5f)
        carry(-13f)
        // The bubble leaves less free here: the very end of the track.
        val half = track(59f)
        assertTrue(isGreen(half), "changed before the knob reached the other end: $half")
        lift()
    }

    @Test fun aDragThatComesBackHasItsColourAgainAndTellsNothing() = runDesktopComposeUiTest(480, 320, testTimeout = 3.minutes) {
        show()
        hold(42.5f)
        carry(-28f)
        assertTrue(isGrey(track(59f)), "not at the other side: ${track(59f)}")
        carry(28f)
        val back = track(4f)
        assertTrue(isGreen(back), "back at its own end, the finger still down: $back")
        lift()
        assertEquals(emptyList(), calls, "a drag that came back")
        assertTrue(isGreen(track(4f)))
    }

    /** Measured: about 0.23 s from the first change to the last, shorter than the 420 ms of a change no finger carries. */
    @Test fun underTheFingerTheColourChangesInAboutAQuarterSecond() = runDesktopComposeUiTest(480, 320, testTimeout = 3.minutes) {
        show()
        hold(42.5f)
        val greens = ArrayList<Float>()
        onNodeWithTag("sw").performTouchInput { moveBy(Offset(-28f * scale, 0f)) }
        repeat(60) {
            mainClock.advanceTimeByFrame()
            greens += track(59f).green * 255f
        }
        // While the bubble is on its way it shades the sample, so the fade is read from its first fifth on.
        val last = greens.last()
        val first = greens.indexOfFirst { it < 210f - (210f - last) * .2f }
        val done = greens.indexOfFirst { it <= last + 3f }
        assertTrue(first >= 0 && done - first in 5..13, "from a fifth gone to the end ${done - first} frames: ${greens.map { it.toInt() }}")
        lift()
    }

    @Test fun anOwnerThatRefusesGetsItsColourBack() = runDesktopComposeUiTest(480, 320, testTimeout = 3.minutes) {
        show(accepts = false)
        hold(42.5f)
        carry(-28f)
        assertTrue(isGrey(track(59f)), "under the finger: ${track(59f)}")
        lift()
        assertEquals(listOf(false), calls)
        assertTrue(isGreen(track(4f)), "refused: ${track(4f)}")
    }

    @Test fun rightToLeft() {
        rightToLeft = true
        runDesktopComposeUiTest(480, 320, testTimeout = 3.minutes) {
            show()
            // On is at the left.
            hold(20.5f)
            carry(28f)
            val there = track(4f)
            assertTrue(isGrey(there), "the knob is at the off end, on the right: $there")
            assertEquals(emptyList(), calls)
            lift()
            assertEquals(listOf(false), calls)
        }
    }

    @Test fun aDisabledSwitchKeepsItsColour() = runDesktopComposeUiTest(480, 320, testTimeout = 3.minutes) {
        show(enabled = false)
        val before = track(4f)
        hold(42.5f)
        carry(-28f)
        assertEquals(before, track(4f), "a disabled track changed under a finger")
        lift()
        assertEquals(emptyList(), calls)
    }

    @Test fun aTapAndAnAccessibilityToggleTellOnceAndChangeTheTrack() = runDesktopComposeUiTest(480, 320, testTimeout = 3.minutes) {
        show()
        onNodeWithTag("sw").performClick()
        mainClock.advanceTimeBy(1200)
        assertEquals(listOf(false), calls)
        assertTrue(isGrey(track(59f)), "after a tap: ${track(59f)}")
        onNodeWithTag("sw").performSemanticsAction(SemanticsActions.OnClick)
        mainClock.advanceTimeBy(1200)
        assertEquals(listOf(false, true), calls)
        assertTrue(isGreen(track(4f)), "after the toggle: ${track(4f)}")
    }

    /** A finger that only rests on the knob does not hold the colour against its owner. */
    @Test fun anOwnersChangeUnderAStillFingerShows() = runDesktopComposeUiTest(480, 320, testTimeout = 3.minutes) {
        show()
        hold(42.5f)
        checked = false
        mainClock.advanceTimeBy(1000)
        val c = track(4f)
        assertTrue(!isGreen(c), "the owner's off: $c")
        lift()
    }
}
