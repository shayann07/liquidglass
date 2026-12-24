package com.wexpa.liquidglass

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import kotlin.test.*

/** #250: a finger resting on glass holds back an adaptive step, whose rebuild would end its press. */
@OptIn(ExperimentalTestApi::class)
class GlassHeldPressesTest {
    /** Lifts whatever an earlier test in this process left down. */
    @BeforeTest fun lift() { while (GlassHeldPresses.any) GlassHeldPresses.up() }
    @AfterTest fun liftAgain() = lift()

    @Test fun aPressCountsOnceHoweverOftenItMoves() {
        val press = GlassPressSource()
        press.press(Offset(1f, 1f))
        press.press(Offset(2f, 1f))
        assertEquals(1, GlassHeldPresses.count)
        press.release()
        press.release()
        assertEquals(0, GlassHeldPresses.count)
    }

    @Test fun aCancelledPressIsLifted() {
        val press = GlassPressSource()
        press.press(Offset(1f, 1f))
        press.cancel()
        assertFalse(GlassHeldPresses.any)
    }

    @Test fun twoFingersHoldUntilBothLift() {
        GlassHeldPresses.down(); GlassHeldPresses.down()
        GlassHeldPresses.up()
        assertTrue(GlassHeldPresses.any)
        GlassHeldPresses.up()
        assertFalse(GlassHeldPresses.any)
    }

    /** The owner of the gesture leaves the screen under the finger, so nothing ever calls release. */
    @Test fun aPressWhoseElementLeavesTheScreenIsLifted() = runComposeUiTest {
        var shown by mutableStateOf(true)
        lateinit var press: GlassPressSource
        setContent { if (shown) press = rememberGlassPressSource() }
        runOnIdle { press.press(Offset(1f, 1f)) }
        assertTrue(GlassHeldPresses.any)
        shown = false
        waitForIdle()
        assertFalse(GlassHeldPresses.any)
    }
}
