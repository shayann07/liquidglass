package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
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

/** Menus and tooltips open at their anchor in both layout directions. */
@OptIn(ExperimentalTestApi::class, ExperimentalMaterial3Api::class)
class GlassRightToLeftOverlayTest {
    /** Shows [content] in an anchor 50 dp wide whose left edge is at [left], and gives the bounds of the node tagged "shown". */
    private fun check(direction: LayoutDirection, left: Int, content: @Composable () -> Unit, test: (Rect) -> Unit) =
        runDesktopComposeUiTest(390, 400, testTimeout = 4.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f), LocalLayoutDirection provides direction) {
                    MaterialTheme(colorScheme = lightColorScheme()) {
                        Scaffold(Modifier.size(390.dp, 400.dp)) { _ ->
                            Box(Modifier.fillMaxSize()) {
                                Box(Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(left.dp, 100.dp).size(50.dp, 40.dp)) { content() }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            val b = onNodeWithTag("shown", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            println("RTL_PLACE $direction anchor $left..${left + 50}: $b")
            test(b)
        }

    // The item fills the menu's width, so its sides are the menu's.
    @Composable private fun Menu(offset: DpOffset = DpOffset(0.dp, 4.dp)) = DropdownMenu(expanded = true, onDismissRequest = {}, offset = offset) {
        DropdownMenuItem(text = { Text("Copy") }, onClick = {}, modifier = Modifier.testTag("shown"))
    }

    private fun near(expected: Float, actual: Float, what: String) = assertTrue(abs(expected - actual) <= 1f, "$what is at $actual, not $expected")

    @Test fun aMenuStartsAtItsAnchorsStart() = check(LayoutDirection.Rtl, 300, { Menu() }) { near(350f, it.right, "the menu's right edge") }
    @Test fun aMenuWithoutRoomEndsAtItsAnchorsEnd() = check(LayoutDirection.Rtl, 20, { Menu() }) { near(20f, it.left, "the menu's left edge") }
    @Test fun aMenusOffsetRunsFromTheStart() = check(LayoutDirection.Rtl, 300, { Menu(DpOffset(6.dp, 4.dp)) }) { near(344f, it.right, "the menu's right edge") }
    @Test fun leftToRightAMenuStartsAtItsAnchorsLeft() = check(LayoutDirection.Ltr, 40, { Menu() }) { near(40f, it.left, "the menu's left edge") }

    /** With no room on either side it does not touch the window's edge. */
    @Test fun aMenuKeptInsideLeavesAMargin() = check(LayoutDirection.Ltr, 150, { Menu() }) { near(12f, it.left, "the menu's left edge") }
    @Test fun rightToLeftAMenuKeptInsideLeavesAMargin() = check(LayoutDirection.Rtl, 190, { Menu() }) { near(378f, it.right, "the menu's right edge") }

    /** iOS's widths: one on a phone, a narrower one in a larger window, and the caller's own where it gives one. */
    @Test fun aMenusWidthIsThePhonesOrTheTablets() {
        for ((window, modifier, expected) in listOf(Triple(390, Modifier, 250f), Triple(800, Modifier, 224f), Triple(390, Modifier.width(300.dp), 300f)))
            runDesktopComposeUiTest(window, 700, testTimeout = 4.minutes) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f)) {
                        MaterialTheme(colorScheme = lightColorScheme()) {
                            Scaffold { _ -> Box(Modifier.size(40.dp)) {
                                DropdownMenu(true, {}, modifier.testTag("shown")) { DropdownMenuItem({ Text("An item so long that it does not fit on a single line") }, {}) }
                            } }
                        }
                    }
                }
                waitForIdle()
                near(expected, onNodeWithTag("shown", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width, "the width in a window of $window")
            }
    }

    @Composable private fun Tip() = TooltipBox(TooltipDefaults.rememberPlainTooltipPositionProvider(), { PlainTooltip { Text("Add", Modifier.testTag("shown")) } },
        rememberTooltipState(initialIsVisible = true, isPersistent = true)) { Box(Modifier.size(50.dp, 40.dp)) }

    @Test fun aTooltipIsOverItsAnchor() = check(LayoutDirection.Rtl, 80, { Tip() }) { near(105f, it.center.x, "the tooltip's middle") }
}
