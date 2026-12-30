package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/** The theme's clarity may be animated while a finger holds the tab bar's lens: the drag goes on and selects where it ends. */
@OptIn(ExperimentalTestApi::class)
class GlassTabBarClarityDragTest {
    init { startTestGraphics() }

    /** Clarity is the only thing in which the two styles differ, and none of it is in what the gesture asks. */
    @Test fun clarityChangesNothingAGestureAsks() {
        fun feel(style: GlassTabBarStyle) = style.copy(bar = GlassTabBarStyle.DefaultBar, pill = GlassTabBarStyle.DefaultBar, lens = GlassTabBarStyle.DefaultBar)
        for (dark in listOf(true, false)) assertEquals(feel(GlassTabBarStyle.Calm(dark)), feel(GlassTabBarStyle.Calm(dark, clarity = 1f)), "dark $dark")
    }

    @Test fun aDragGoesOnWhileTheClarityChanges() = drag { GlassTabBarStyle.Calm(dark = true, clarity = it) }

    /** A segmented control whose track is glass: its thumb is the same bubble, carried by the same gesture. */
    @Test fun soDoesASegmentedControlsOnAGlassTrack() = drag { GlassTabBarStyle.Segmented(dark = true).copy(bar = GlassTabBarStyle.Calm(dark = true, clarity = it).bar) }

    private fun drag(style: (clarity: Float) -> GlassTabBarStyle) = runComposeUiTest(testTimeout = 4.minutes) {
        var clarity by mutableFloatStateOf(0f)
        var selected by mutableIntStateOf(0)
        val calls = ArrayList<Int>()
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                val state = rememberLiquidGlassState(background = Color.Black, renderScale = .25f)
                Box(Modifier.size(320.dp, 120.dp)) {
                    Box(Modifier.fillMaxSize().liquidGlassSource(state).background(Color.DarkGray))
                    GlassTabBar(state, 3, selected, { calls += it; selected = it }, Modifier.width(300.dp), style(clarity),
                        motionEnabled = true) { _, _ -> Box(Modifier.size(20.dp)) }
                }
            }
        }
        repeat(20) { mainClock.advanceTimeByFrame() }
        val bar = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
        bar.performTouchInput { down(Offset(50f, 22f)) }
        repeat(30) { mainClock.advanceTimeByFrame() }
        repeat(40) { i ->
            clarity = (i + 1) / 40f
            bar.performTouchInput { moveBy(Offset(5f, 0f)) }
            mainClock.advanceTimeByFrame()
        }
        // Held still at the end, so that nothing is thrown.
        repeat(20) { mainClock.advanceTimeByFrame() }
        bar.performTouchInput { up() }
        repeat(60) { mainClock.advanceTimeByFrame() }
        assertEquals(listOf(2), calls)
    }
}
