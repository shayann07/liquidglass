package com.wexpa.liquidglass

import kotlin.test.*

/** #250: a finger resting on glass holds back an adaptive step, whose rebuild would end its press. */
class GlassHeldPressesTest {
    private val second = 1_000_000_000L

    /** Lifts whatever an earlier test in this process left down. */
    @BeforeTest fun lift() { while (GlassHeldPresses.count > 0) GlassHeldPresses.up() }
    @AfterTest fun liftAgain() = lift()

    @Test fun aPressCountsOnceHoweverOftenItMoves() {
        val press = GlassPressSource()
        press.press(androidx.compose.ui.geometry.Offset(1f, 1f))
        press.press(androidx.compose.ui.geometry.Offset(2f, 1f))
        assertEquals(1, GlassHeldPresses.count)
        press.release()
        press.release()
        assertEquals(0, GlassHeldPresses.count)
    }

    @Test fun aCancelledPressIsLifted() {
        val press = GlassPressSource()
        press.press(androidx.compose.ui.geometry.Offset(1f, 1f))
        press.cancel()
        assertEquals(0, GlassHeldPresses.count)
    }

    @Test fun twoFingersHoldUntilBothLift() {
        GlassHeldPresses.down(0L); GlassHeldPresses.down(0L)
        GlassHeldPresses.up(second)
        assertTrue(GlassHeldPresses.any(2 * second))
        GlassHeldPresses.up(3 * second)
        assertFalse(GlassHeldPresses.any(3 * second))
    }

    @Test fun aPressWhoseLiftNeverArrivesStopsHolding() {
        GlassHeldPresses.down(0L)
        assertTrue(GlassHeldPresses.any(GlassHeldPresses.StaleNanos - 1))
        assertFalse(GlassHeldPresses.any(GlassHeldPresses.StaleNanos))
    }
}
