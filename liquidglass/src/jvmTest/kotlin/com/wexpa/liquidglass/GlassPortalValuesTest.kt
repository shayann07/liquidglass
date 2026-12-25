package com.wexpa.liquidglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A container's content is composed by the theme's overlay, a frame or more after the call. A value the content captured
 * that changes meanwhile, in any of those frames, must reach it, and so must every later one.
 */
@OptIn(ExperimentalTestApi::class)
class GlassPortalValuesTest {
    /** What the overlay shows after a value changed [frames] frames after the glass appeared, and after one more change. */
    private fun shown(frames: Int, glass: @Composable (value: Int) -> Unit): List<List<Int>> {
        val seen = ArrayList<List<Int>>()
        runDesktopComposeUiTest(300, 200) {
            mainClock.autoAdvance = false
            var present by mutableStateOf(false)
            var value by mutableIntStateOf(0)
            setContent {
                LiquidGlassTheme(dark = true) {
                    Box(Modifier.fillMaxSize()) { if (present) { val captured = value; glass(captured) } }
                }
            }
            fun look() = (0..2).filter { onAllNodesWithText("value $it").fetchSemanticsNodes().isNotEmpty() }
            repeat(3) { mainClock.advanceTimeByFrame() }
            present = true
            repeat(frames) { mainClock.advanceTimeByFrame() }
            value = 1
            repeat(6) { mainClock.advanceTimeByFrame() }
            seen += look()
            value = 2
            repeat(6) { mainClock.advanceTimeByFrame() }
            seen += look()
        }
        return seen
    }

    private fun check(name: String, glass: @Composable (value: Int) -> Unit) {
        val got = (0..4).associateWith { shown(it, glass) }
        println("PORTAL_VALUES $name $got")
        for ((frames, seen) in got) assertEquals(listOf(listOf(1), listOf(2)), seen, "$name, changed $frames frames in")
    }

    @Test fun aContainerFollowsWhatItsContentCaptured() = check("container") { value ->
        GlassEffectContainer { Box(Modifier.size(120.dp, 60.dp).glassEffect()) { BasicText("value $value") } }
    }

    @Test fun aTabBarFollowsWhatItsItemsCaptured() = check("tab bar") { value ->
        GlassTabBar(1, 0, {}, Modifier.size(200.dp, 62.dp)) { _, _ -> BasicText("value $value") }
    }
}
