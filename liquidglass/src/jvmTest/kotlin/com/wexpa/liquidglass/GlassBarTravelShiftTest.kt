package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The pressed bar moves with the finger's travel, not toward where the finger is (#247): on iOS 27.4 a hold without travel left
 * the items where they were on every tab, and a stroke of 720 px moved them by 6.7 px ([GlassCalmBarPressTranslate]).
 */
@OptIn(ExperimentalTestApi::class)
class GlassBarTravelShiftTest {
    @Test fun aStillHoldLeavesTheBarInPlaceAndAStrokeMovesIt() = runComposeUiTest(testTimeout = 6.minutes) {
        // Only the pictures looked at are drawn: painting every frame of the holds took a quarter of an hour.
        val drawn = DrawnFrames()
        setContent {
            Box(drawn.modifier) { CompositionLocalProvider(LocalDensity provides Density(3f)) {
                val state = rememberLiquidGlassState(Color.Black, renderScale = .25f)
                Box(Modifier.size(390.dp, 160.dp).testTag("scene")) {
                    Box(Modifier.fillMaxSize().background(Color.Black).liquidGlassSource(state))
                    GlassTabBar(state, 3, 0, {}, Modifier.offset(21.dp, 49.dp).width(348.dp),
                        style = GlassTabBarStyle.Calm().copy(height = 62.dp)) { _, _ -> Box(Modifier.size(20.dp).background(Color.White)) }
                }
            } }
        }
        /** The middle item's centre; the bar's growth is about its own middle, so it does not move this one. */
        fun middle(): Float {
            drawn.on = true
            val image = onNodeWithTag("scene").captureToImage().toAwtImage()
            drawn.on = false
            val lit = (465..705).filter { x -> ((image.getRGB(x, 240) shr 8) and 0xFF) > 200 }
            return (lit.first() + lit.last()) / 2f
        }
        waitForIdle()
        val rest = middle()
        val bar = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
        val first = Offset(150f, 93f); val last = Offset(894f, 93f)
        fun hold(from: Offset, to: Offset): Float {
            bar.performTouchInput { down(from); advanceEventTime(300) }
            waitForIdle()
            if (to != from) bar.performTouchInput { for (i in 1..20) { advanceEventTime(10); moveTo(from + (to - from) * (i / 20f)) }; advanceEventTime(800) }
            waitForIdle()
            return (middle() - rest).also { bar.performTouchInput { up() }; waitForIdle() }
        }
        assertEquals(0f, hold(first, first), 1f)
        assertEquals(0f, hold(last, last), 1f)
        assertEquals(GlassCalmBarPressTranslate * 744f, hold(first, last), 1.5f)
        assertEquals(-GlassCalmBarPressTranslate * 744f, hold(last, first), 1.5f)
        // The stroke before is forgotten: while the bar swells under a still finger it stays where it is, in each frame.
        mainClock.autoAdvance = false
        bar.performTouchInput { down(first) }
        val swelling = List(6) { repeat(2) { mainClock.advanceTimeByFrame() }; middle() - rest }
        bar.performTouchInput { up() }
        mainClock.autoAdvance = true
        assertTrue(swelling.all { abs(it) <= 1f }, "$swelling")
    }
}
