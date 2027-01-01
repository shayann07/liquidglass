package com.wexpa.liquidglass

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.MotionDurationScale
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** What leaves goes by the clock, but a slow frame does not make it skip its fade. */
class GlassExitClockTest {
    private fun steps(vararg frames: Long, scale: Float? = null): List<Float> = runBlocking {
        val clock = BroadcastFrameClock()
        val seen = mutableListOf<Float>()
        val slower: CoroutineContext = scale?.let { object : MotionDurationScale { override val scaleFactor = it } } ?: EmptyCoroutineContext
        val job = launch(clock + Dispatchers.Unconfined + slower, CoroutineStart.UNDISPATCHED) { glassExitClock(100) { seen += it } }
        for (frame in frames) clock.sendFrame(frame * 1_000_000)
        job.cancel()
        seen
    }

    @Test fun framesInTimeFollowTheClock() = assertEquals(listOf(16f, 32f, 48f), steps(1_000, 1_016, 1_032, 1_048))

    @Test fun aSlowFirstPictureDoesNotEatTheFade() = assertEquals(listOf(17f, 33f), steps(1_000, 1_120, 1_136))

    @Test fun itEndsAtItsEnd() = assertEquals(listOf(17f, 51f, 85f, 100f, 100f), steps(0, 40, 80, 120, 160))

    @Test fun animationsSwitchedOffEndItAtOnce() = assertEquals(listOf(100f), steps(scale = 0f))

    @Test fun aSlowerScaleTakesLonger() = assertEquals(listOf(8f, 16f), steps(0, 16, 32, scale = 2f))
}
