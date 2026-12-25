package com.wexpa.liquidglass.sample.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.GlassSearchState
import com.wexpa.liquidglass.GlassTabBar
import com.wexpa.liquidglass.GlassTabBarStyle
import com.wexpa.liquidglass.LiquidGlassTheme
import com.wexpa.liquidglass.sample.PhoneScene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Open search stays above the keyboard in a window with little room left: a Pixel 7 on its side is 914 x 411 dp and its
 * keyboard 274 dp, which leaves 137. The inset stands in for `imePadding`; a desktop has no keyboard of its own.
 */
@OptIn(ExperimentalTestApi::class)
class SearchAboveKeyboardTest {
    private val width = 914
    private val height = 411

    private fun open(keyboard: Int, tags: List<String>, content: @Composable (GlassSearchState, Modifier) -> Unit): List<Rect> {
        val found = mutableListOf<Rect>()
        runDesktopComposeUiTest(width, height, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                        content(GlassSearchState(initiallyExpanded = true), Modifier.windowInsetsPadding(WindowInsets(bottom = keyboard.dp)))
                    }
                }
            }
            waitForIdle()
            for (tag in tags) {
                // Not clipped to the window or a parent: what is laid out below the keyboard's top has to show here.
                val node = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
                val at = node.positionInRoot
                found += Rect(at.x, at.y, at.x + node.size.width, at.y + node.size.height)
            }
        }
        return found
    }

    private fun assertAbove(keyboard: Int, places: List<Rect>) = places.forEach {
        assertTrue(it.top >= 0f && it.bottom <= height - keyboard, "at $it, the keyboard's top is at ${height - keyboard}")
    }

    @Test fun thePhoneScenesFieldIsAboveATallKeyboard() = assertAbove(274, open(274, listOf("phone-bar", "phone-search-field")) { state, place ->
        PhoneScene(0, {}, place, searchState = state)
    })

    @Test fun withoutAKeyboardTheSceneIsAsItWas() {
        val bar = open(0, listOf("phone-bar")) { state, place -> PhoneScene(0, {}, place, searchState = state) }.single()
        assertEquals(height - 234f + 151f, bar.top, 1f)
        assertEquals(62f, bar.height, 1f)
        assertEquals((width - 390) / 2f + 21f, bar.left, 1f)
    }

    /** All an app has to do: the bar at the bottom of the window, with the keyboard's inset as padding. */
    @Test fun aBarAtTheBottomOfTheWindowNeedsOnlyTheInset() = assertAbove(274, open(274, listOf("bar", "field")) { state, place ->
        LiquidGlassTheme(dark = true, background = Color.Black) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Box(place) {
                    GlassTabBar(3, 0, {}, state, { Box(Modifier.size(100.dp, 20.dp).testTag("field")) },
                        Modifier.padding(bottom = 21.dp).width(372.dp).testTag("bar"), style = GlassTabBarStyle.Calm()) { _, _ -> Box(Modifier.size(23.dp)) }
                }
            }
        }
    })
}
