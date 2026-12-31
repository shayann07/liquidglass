@file:OptIn(ExperimentalTestApi::class, ExperimentalMaterial3Api::class)

package com.wexpa.liquidglass.material3

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipState
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** [opensMenu]: held, the button opens its menu, and the same finger slides on to an item and picks it. */
class GlassMenuPressTest {
    private var open by mutableStateOf(false)
    private var clicks = 0
    private var opened = 0
    private val picks = mutableListOf<String>()

    private fun button(scrolls: Boolean = false, enabled: Boolean = true, whileOpen: Boolean = false, taken: Boolean = false, test: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(390, 500, testTimeout = 4.minutes) {
        open = false; clicks = 0; opened = 0; picks.clear()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                MaterialTheme(darkColorScheme()) {
                    Scaffold { _ ->
                        Column(if (scrolls) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier.fillMaxSize()) {
                            // [taken]: something outside takes the finger's down, as a list on the move does.
                            Box(if (taken) Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(pass = PointerEventPass.Initial).consume() } } else Modifier) {
                                IconButton({ clicks++; open = !open }, Modifier.testTag("button").opensMenu(enabled) { opened++; open = true }) { Box(Modifier.size(24.dp)) }
                                if (open || !whileOpen) DropdownMenu(open, { open = false }) {
                                    for (name in listOf("Mercury", "Venus", "Earth", "Mars"))
                                        DropdownMenuItem({ Text(name) }, { picks += name; open = false }, Modifier.testTag(name), enabled = name != "Earth")
                                }
                            }
                            Spacer(Modifier.height(900.dp))
                        }
                    }
                }
            }
        }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.middle(name: String) = onNodeWithTag(name).fetchSemanticsNode().boundsInRoot.center

    private fun ComposeUiTest.hold(): Offset {
        val from = middle("button")
        onRoot().performTouchInput { down(from) }
        mainClock.advanceTimeBy(400)
        waitForIdle()
        return from
    }

    @Test fun oneMovementOpensAndPicks() = button {
        hold()
        assertTrue(open, "holding did not open the menu")
        val to = middle("Venus")
        onRoot().performTouchInput { advanceEventTime(50); moveTo(to) }
        waitForIdle()
        onRoot().performTouchInput { advanceEventTime(50); up() }
        waitForIdle()
        assertEquals(listOf("Venus"), picks)
        assertEquals(0, clicks, "the button was clicked too")
        assertEquals(1, opened)
        assertFalse(open)
    }

    @Test fun liftedWhereItWentDownTheMenuStays() = button {
        hold()
        onRoot().performTouchInput { up() }
        waitForIdle()
        assertTrue(open, "the menu closed")
        assertEquals(emptyList<String>(), picks)
        assertEquals(0, clicks)
        // The menu is then an ordinary one.
        onNodeWithTag("Mars").performTouchInput { click() }
        waitForIdle()
        assertEquals(listOf("Mars"), picks)
    }

    @Test fun aDisabledItemAndAPlaceBesideTheMenuPickNothing() {
        for (beside in listOf(true, false)) button {
            hold()
            val to = if (beside) Offset(380f, 490f) else middle("Earth")
            onRoot().performTouchInput { advanceEventTime(50); moveTo(to); advanceEventTime(50); up() }
            waitForIdle()
            assertEquals(emptyList<String>(), picks)
            assertTrue(open)
        }
    }

    @Test fun aTapIsTheButtonsOwn() = button {
        onNodeWithTag("button").performTouchInput { click() }
        waitForIdle()
        assertEquals(1, clicks)
        assertEquals(0, opened)
        assertTrue(open)
    }

    @Test fun aScreenReaderStillClicks() = button {
        onNodeWithTag("button").performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(1, clicks)
        assertTrue(open)
    }

    @Test fun aScrollThatBeginsOnTheButtonOpensNothing() = button(scrolls = true) {
        val from = middle("button")
        onRoot().performTouchInput { down(from); advanceEventTime(30); moveTo(from + Offset(0f, 200f)); advanceEventTime(30); moveTo(from + Offset(0f, 220f)) }
        mainClock.advanceTimeBy(400)
        onRoot().performTouchInput { up() }
        waitForIdle()
        assertFalse(open)
        assertEquals(0, opened)
    }

    /** The button of a menu often has a tooltip, which waits for a long press too. */
    @Test fun aTooltipStaysAwayFromTheOpenMenu() = runDesktopComposeUiTest(390, 500, testTimeout = 4.minutes) {
        open = false
        lateinit var tooltip: TooltipState
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                MaterialTheme(darkColorScheme()) {
                    Scaffold { _ ->
                        tooltip = rememberTooltipState()
                        Box {
                            TooltipBox(TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below), { PlainTooltip { Text("More") } }, tooltip) {
                                IconButton({ open = true }, Modifier.testTag("button").opensMenu { open = true }) { Box(Modifier.size(24.dp)) }
                            }
                            DropdownMenu(open, { open = false }) { DropdownMenuItem({ Text("Mars") }, {}) }
                        }
                    }
                }
            }
        }
        waitForIdle()
        val from = middle("button")
        onRoot().performTouchInput { down(from) }
        mainClock.advanceTimeBy(1500)
        waitForIdle()
        assertTrue(open)
        assertFalse(tooltip.isVisible, "the tooltip came up over the menu")
        onRoot().performTouchInput { up() }
        mainClock.advanceTimeBy(500)
        waitForIdle()
        assertFalse(tooltip.isVisible, "the tooltip came up after the finger had lifted")
    }

    @Test fun aGestureTheSystemTakesAwayPicksNothing() = button {
        hold()
        val to = middle("Venus")
        onRoot().performTouchInput { advanceEventTime(50); moveTo(to) }
        waitForIdle()
        onRoot().performTouchInput { advanceEventTime(50); cancel() }
        waitForIdle()
        assertEquals(emptyList<String>(), picks)
        assertEquals(0, clicks)
    }

    @Test fun aMenuComposedOnlyWhileOpenTakesTheFingerToo() = button(whileOpen = true) {
        hold()
        val to = middle("Venus")
        onRoot().performTouchInput { advanceEventTime(50); moveTo(to) }
        waitForIdle()
        onRoot().performTouchInput { advanceEventTime(50); up() }
        waitForIdle()
        assertEquals(listOf("Venus"), picks)
    }

    @Test fun aFingerThatStopsAListOpensNothing() = button(taken = true) {
        hold()
        assertFalse(open)
        assertEquals(0, opened)
        onRoot().performTouchInput { up() }
    }

    @Test fun switchedOffItChangesNothing() = button(enabled = false) {
        hold()
        assertFalse(open)
        onRoot().performTouchInput { up() }
        waitForIdle()
        assertEquals(1, clicks)
    }

    @Test fun aMenuThatGoesAwayUnderTheFingerPicksNothing() = button {
        hold()
        val to = middle("Venus")
        open = false
        mainClock.advanceTimeBy(1000)
        waitForIdle()
        onRoot().performTouchInput { advanceEventTime(50); moveTo(to); advanceEventTime(50); up() }
        waitForIdle()
        assertEquals(emptyList<String>(), picks)
    }
}
