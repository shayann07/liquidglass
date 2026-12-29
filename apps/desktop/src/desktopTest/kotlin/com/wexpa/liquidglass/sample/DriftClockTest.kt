package com.wexpa.liquidglass.sample

import kotlin.test.Test
import kotlin.test.assertEquals

class DriftClockTest {
    private fun drifted(vararg seconds: Double): Float {
        val times = seconds.map { (it * 1e9).toLong() }
        val clock = DriftClock(times.first())
        return times.drop(1).map(clock::step).sum()
    }

    @Test fun aFrameOfAnotherClockAddsNothing() {
        assertEquals(.04f, drifted(1.0, .016, 1.04), 1e-4f)
        assertEquals(.04f, drifted(1.0, 2.0, 1.04), 1e-4f)
        assertEquals(.04f, drifted(1.0, 1001.0, 1.04), 1e-4f)
        assertEquals(.08f, drifted(1.0, .016, 1.04, .056, 1.08), 1e-4f)
    }

    @Test fun aClockThatStaysIsFollowed() {
        assertEquals(.04f, drifted(1000.0, 1.0, 1.04, 1.08), 1e-4f)
        assertEquals(.04f, drifted(1.0, 1000.0, 1000.04, 1000.08), 1e-4f)
    }

    @Test fun aSlowFrameDriftsATenthAtMost() = assertEquals(.1f, drifted(1.0, 1.3), 1e-4f)
}
