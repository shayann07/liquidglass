package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.LocalGlassAdaptiveForeground
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import androidx.compose.material3.Card as M3Card

/**
 * A `Scaffold`'s bars lie over its content, as Material's do: a list that scrolls under them stays under their titles, icons
 * and labels, whether its cards are glass or not. Each mark is a plain square of one colour, read at its middle.
 */
@OptIn(ExperimentalTestApi::class)
class GlassScaffoldBarsOnTopTest {
    @Test fun glassCards() = scrolled(glass = true, readable = true)
    @Test fun glassCardsWithoutReadableText() = scrolled(glass = true, readable = false)
    @Test fun opaqueCards() = scrolled(glass = false, readable = true)

    private val marks = listOf("title" to Color.Red, "navigation" to Color.Green, "label" to Color.Yellow, "fab" to Color.Magenta)

    @Composable private fun Mark(name: String, size: Int = 16) =
        Box(Modifier.size(size.dp).testTag(name).background(marks.first { it.first == name }.second))

    private fun scrolled(glass: Boolean, readable: Boolean) = runDesktopComposeUiTest(360, 640, testTimeout = 6.minutes) {
        val state = LazyListState()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassAdaptiveForeground provides readable) {
                MaterialTheme(darkColorScheme()) {
                    Scaffold(
                        topBar = { TopAppBar({ Mark("title", 20) }, navigationIcon = { IconButton({}) { Mark("navigation") } }) },
                        bottomBar = { NavigationBar { for (i in 0..3) NavigationBarItem(i == 0, {}, { if (i == 2) Mark("label") }) } },
                        floatingActionButton = { FloatingActionButton({}) { Mark("fab") } },
                    ) { padding ->
                        LazyColumn(Modifier.fillMaxSize().testTag("list"), state, contentPadding = padding) {
                            items(30) {
                                // Opaque content, so that a card over a mark hides it whatever its glass looks like.
                                val card: @Composable () -> Unit = { Box(Modifier.fillMaxWidth().height(150.dp).background(Color.Cyan)) }
                                if (glass) Card(Modifier.fillMaxWidth()) { card() }
                                else M3Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.Blue)) { card() }
                            }
                        }
                    }
                }
            }
        }
        val wrong = ArrayList<String>()
        check("at rest", wrong)
        val list = onNodeWithTag("list")
        list.performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, -30f)) } }
        check("during the scroll", wrong)
        list.performTouchInput { advanceEventTime(300); up() }
        waitForIdle()
        assertTrue(state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 100, "the list did not scroll")
        check("after the scroll", wrong)
        assertTrue(wrong.isEmpty(), "the list is over the bars:\n" + wrong.joinToString("\n"))
    }

    private fun DesktopComposeUiTest.check(at: String, wrong: MutableList<String>) {
        waitForIdle()
        val pixels = onRoot().captureToImage().toPixelMap()
        for ((name, color) in marks) {
            // A tab bar has its icons twice, for the ink of either side of the selection.
            val middle = onAllNodesWithTag(name, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot.center
            val seen = pixels[middle.x.toInt(), middle.y.toInt()]
            if (abs(seen.red - color.red) > .2f || abs(seen.green - color.green) > .2f || abs(seen.blue - color.blue) > .2f)
                wrong += "$at: $name at $middle is $seen"
        }
    }
}
