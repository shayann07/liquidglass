package com.wexpa.liquidglass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A pull keeps up with a finger that moves in every frame, as phones report it (28 December 2026: it stood still until the finger did). */
@OptIn(ExperimentalTestApi::class)
class GlassFollowTest {
    private val step = 18f // px a frame, 1125 px/s at 60 Hz

    private fun ramp(spec: androidx.compose.animation.core.FiniteAnimationSpec<Float>, frames: Int = 40): Pair<Float, Float> {
        var finger = 0f; var drawn = 0f
        runComposeUiTest {
            mainClock.autoAdvance = false
            val target = mutableFloatStateOf(0f)
            setContent { drawn = glassFollowAsState(target.floatValue, spec).value }
            mainClock.advanceTimeByFrame()
            repeat(frames) { target.floatValue += step; mainClock.advanceTimeByFrame() }
            finger = target.floatValue
        }
        return finger to drawn
    }

    /** A critically damped spring trails a steady finger by 2 / sqrt(stiffness) seconds; two frames more for reading and drawing. */
    @Test fun aMovingFingerIsFollowed() {
        for ((spec, stiffness) in listOf(GlassMotion.PullFollow to 2500f, GlassMotion.CalmFollow to 350f)) {
            val (finger, drawn) = ramp(spec)
            val lag = 2f / kotlin.math.sqrt(stiffness) * step * 60f
            assertTrue(finger - drawn in lag - step..lag + 2.5f * step, "finger $finger, drawn $drawn, a lag of $lag expected")
        }
    }

    /** The capsule bar's stretch, a share of the finger's speed: a drag that gains speed in every frame has to stretch the lens on its way. */
    @Test fun theCapsuleBarsStretchFollowsTheSpeed() = runComposeUiTest {
        mainClock.autoAdvance = false
        val style = GlassTabBarStyle()
        val target = mutableFloatStateOf(0f)
        var drawn = 0f
        setContent { drawn = glassFollowAsState(target.floatValue, style.gelSpring).value }
        mainClock.advanceTimeByFrame()
        repeat(15) { target.floatValue += style.gel / 15f; mainClock.advanceTimeByFrame() }
        assertTrue(drawn > style.gel * .5f, "a quarter of a second into the drag the stretch is $drawn of ${style.gel}")
    }

    @Test fun fromRestItIsComposesOwnCurve() = runComposeUiTest {
        mainClock.autoAdvance = false
        val target = mutableFloatStateOf(0f)
        var ours = 0f; var theirs = 0f; var widest = 0f
        setContent {
            ours = glassFollowAsState(target.floatValue, GlassMotion.FreeRelease).value
            theirs = animateFloatAsState(target.floatValue, GlassMotion.FreeRelease).value
        }
        mainClock.advanceTimeByFrame()
        target.floatValue = 100f
        repeat(90) { mainClock.advanceTimeByFrame(); widest = maxOf(widest, abs(ours - theirs)) }
        assertEquals(0f, widest, .01f)
        assertEquals(100f, ours, .05f)
    }
}
