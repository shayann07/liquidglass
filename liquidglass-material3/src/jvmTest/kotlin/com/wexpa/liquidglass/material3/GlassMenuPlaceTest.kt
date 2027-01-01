package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A [DropdownMenu] covers its button, as iOS 27.4's pull-down menu does: the two have their tops in one place. */
@OptIn(ExperimentalTestApi::class)
class GlassMenuPlaceTest {
    /** A button of 80 x 40 dp with its corner at ([left], [top]) in a window of 390 x 400; the menu's one item is 48 dp, the menu 64 dp. */
    private fun check(left: Int, top: Int, offset: DpOffset? = null, direction: LayoutDirection = LayoutDirection.Ltr, test: ComposeUiTest.(Rect) -> Unit) =
        runDesktopComposeUiTest(390, 400, testTimeout = 4.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f), LocalLayoutDirection provides direction) {
                    MaterialTheme(colorScheme = lightColorScheme()) {
                        Scaffold(Modifier.size(390.dp, 400.dp)) { _ ->
                            Box(Modifier.fillMaxSize()) {
                                Box(Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(left.dp, top.dp).size(80.dp, 40.dp)) {
                                    val item: @androidx.compose.runtime.Composable () -> Unit =
                                        { DropdownMenuItem({ Text("Copy", Modifier.testTag("words")) }, {}, Modifier.testTag("item")) }
                                    if (offset == null) DropdownMenu(true, {}) { item() } else DropdownMenu(true, {}, offset = offset) { item() }
                                }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            val item = onNodeWithTag("item", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            println("MENU_PLACE button ($left, $top) $direction $offset: item $item")
            // The menu is its item and 8 dp over and under it.
            test(Rect(item.left, item.top - 8f, item.right, item.bottom + 8f))
        }

    private fun near(expected: Float, actual: Float, what: String) = assertTrue(abs(expected - actual) <= 1f, "$what is at $actual, not $expected")

    @Test fun itsTopIsTheButtons() = check(40, 100) { near(100f, it.top, "the menu's top"); near(40f, it.left, "its left") }
    @Test fun anOffsetTheAppPassesMovesIt() = check(40, 100, DpOffset(6.dp, 40.dp)) { near(140f, it.top, "the menu's top"); near(46f, it.left, "its left") }
    @Test fun rightToLeftItCoversTheButtonToo() = check(280, 100, direction = LayoutDirection.Rtl) { near(100f, it.top, "the menu's top"); near(360f, it.right, "its right") }
    @Test fun withNoRoomDownwardItGrowsUpFromTheButtonsBottom() = check(40, 340) { near(380f - 64f, it.top, "the menu's top") }

    /** The light under a finger is a capsule from 10 dp in: the words stand clear of its round end, 28 dp in. */
    @Test fun itsWordsStandClearOfTheLitRow() = check(40, 100) { menu ->
        val words = onNodeWithTag("words", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        near(menu.left + 28f, words.left, "the words' start")
        assertTrue(words.left >= menu.left + MenuRowInset.value + 16f, "the words stand in the capsule's round end: $words in $menu")
    }
    @Test fun itStaysInsideTheWindow() = check(40, 2, DpOffset(0.dp, (-40).dp)) { near(12f, it.top, "the menu's top") }
}
