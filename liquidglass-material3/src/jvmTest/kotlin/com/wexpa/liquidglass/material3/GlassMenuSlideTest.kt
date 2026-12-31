package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A finger on a [DropdownMenu]: it slides from item to item, the light goes with it, and lifting picks. */
@OptIn(ExperimentalTestApi::class)
class GlassMenuSlideTest {
    private val picks = mutableListOf<String>()
    private var slider by mutableStateOf(0f)

    private fun menu(dark: Boolean = true, names: List<String> = listOf("Mercury", "Venus", "Earth", "Mars"), withSlider: Boolean = false,
                     window: Int = 400, test: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(390, window, testTimeout = 4.minutes) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                    Scaffold { _ ->
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.size(40.dp)) {
                                DropdownMenu(true, {}) {
                                    for (name in names) DropdownMenuItem({ Text(name) }, { picks += name }, Modifier.testTag(name), enabled = name != "Earth")
                                    if (withSlider) Slider(slider, { slider = it }, Modifier.testTag("slider"))
                                }
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.middle(name: String) = onNodeWithTag(name).fetchSemanticsNode().boundsInRoot.center

    /** Down at the first place, over the others, and up at the last. */
    private fun ComposeUiTest.slide(places: List<Offset>) {
        onRoot().performTouchInput {
            down(places.first())
            for (place in places.drop(1)) { advanceEventTime(100); moveTo(place) }
            advanceEventTime(100)
            up()
        }
        waitForIdle()
    }

    @Test fun aTapPicksItsItemOnce() = menu {
        onNodeWithTag("Venus").performTouchInput { click() }
        assertEquals(listOf("Venus"), picks)
    }

    @Test fun liftingPicksTheItemTheFingerSlidTo() = menu {
        slide(listOf(middle("Mercury"), middle("Venus"), middle("Mars")))
        assertEquals(listOf("Mars"), picks)
    }

    @Test fun slidingBackPicksTheFirstItemOnce() = menu {
        slide(listOf(middle("Mercury"), middle("Venus"), middle("Mercury")))
        assertEquals(listOf("Mercury"), picks)
    }

    @Test fun aDisabledItemIsSlidOverAndNotPicked() = menu {
        slide(listOf(middle("Venus"), middle("Earth")))
        assertEquals(emptyList<String>(), picks)
        slide(listOf(middle("Earth"), middle("Mars")))
        assertEquals(listOf("Mars"), picks)
    }

    @Test fun aFingerThatLeavesTheMenuPicksNothing() = menu {
        slide(listOf(middle("Venus"), Offset(385f, 395f)))
        assertEquals(emptyList<String>(), picks)
    }

    @Test fun theKeyboardAndAScreenReaderStillClick() = menu {
        onNodeWithTag("Venus").performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithTag("Mars").requestFocus().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("Venus", "Mars"), picks)
    }

    @Test fun aMouseButtonHeldDownSlidesToo() = menu {
        val from = middle("Mercury"); val to = middle("Mars")
        onRoot().performMouseInput { moveTo(from); press(); moveTo(to); release() }
        waitForIdle()
        assertEquals(listOf("Mars"), picks)
    }

    @Test fun aSliderInTheMenuKeepsItsDrag() = menu(withSlider = true) {
        val bounds = onNodeWithTag("slider").fetchSemanticsNode().boundsInRoot
        slide(listOf(Offset(bounds.left + 20f, bounds.center.y), Offset(bounds.right - 20f, bounds.center.y - 2f)))
        assertTrue(slider > .7f, "the slider did not move: $slider")
        assertEquals(emptyList<String>(), picks)
    }

    @Test fun aMenuThatScrollsKeepsTheDragForScrolling() = menu(names = List(20) { "Item $it" }, window = 300) {
        val from = middle("Item 3")
        val before = onNodeWithTag("Item 0").fetchSemanticsNode().positionInRoot.y
        slide(listOf(from, from - Offset(0f, 40f), from - Offset(0f, 90f)))
        assertTrue(onNodeWithTag("Item 0").fetchSemanticsNode().positionInRoot.y < before - 30f, "the menu did not scroll")
        assertEquals(emptyList<String>(), picks)
    }

    /** The light in the pixels: brighter than the glass in the dark, darker in the light, on the row under the finger and no other. */
    @Test fun theRowUnderTheFingerIsLit() {
        for (dark in listOf(true, false)) menu(dark) {
            // Beside the words, inside the capsule.
            fun look(name: String): Int {
                val bounds = onNodeWithTag(name).fetchSemanticsNode().boundsInRoot
                val c = onRoot().captureToImage().toPixelMap()[(bounds.right - 30).roundToInt(), bounds.center.y.roundToInt()]
                return (c.red * 255).roundToInt()
            }
            val before = look("Mars") to look("Venus")
            val from = middle("Venus"); val to = middle("Mars")
            onRoot().performTouchInput { down(from) }
            waitForIdle()
            // The light alone: no shade of the item's own lies under it.
            val held = look("Venus") - before.second
            assertTrue(held * (if (dark) 1 else -1) in 24..42, "dark=$dark: the row the finger went down on changed $held")
            onRoot().performTouchInput { advanceEventTime(100); moveTo(to) }
            waitForIdle()
            val after = look("Mars") to look("Venus")
            val sign = if (dark) 1 else -1
            println("MENU_LIGHT dark=$dark before $before after $after")
            assertTrue((after.first - before.first) * sign in 24..42, "dark=$dark: the row under the finger changed ${after.first - before.first}")
            assertTrue(kotlin.math.abs(after.second - before.second) <= 3, "dark=$dark: the row it left is still lit: ${before.second} to ${after.second}")
            onRoot().performTouchInput { up() }
            waitForIdle()
            val left = look("Venus")
            assertTrue(kotlin.math.abs(left - before.second) <= 3, "dark=$dark: a shade stays on the row the finger left: ${before.second} to $left")
        }
    }

    /** A menu opens under the mouse. Its row has the capsule, and nothing square beside it: not at the menu's sides, not past its round corners. */
    @Test fun aRowUnderTheMouseHasTheCapsuleAndNothingBesideIt() {
        for (dark in listOf(true, false)) menu(dark) {
            val row = onNodeWithTag("Mercury").fetchSemanticsNode().boundsInRoot
            val before = onRoot().captureToImage().toPixelMap()
            onNodeWithTag("Mercury").performMouseInput { moveTo(center) }
            waitForIdle()
            val after = onRoot().captureToImage().toPixelMap()
            fun change(x: Int, y: Int) = ((after[x, y].red - before[x, y].red) * 255).roundToInt()
            val lit = change((row.right - 30).roundToInt(), row.center.y.roundToInt()) * (if (dark) 1 else -1)
            assertTrue(lit in 24..42, "dark=$dark: the row under the mouse changed $lit")
            for (y in row.top.roundToInt() until row.bottom.roundToInt()) for (x in listOf(0, 2, 5, 8)) for (at in listOf(row.left.roundToInt() + x, row.right.roundToInt() - 1 - x))
                assertTrue(kotlin.math.abs(change(at, y)) <= 3, "dark=$dark: a shade of ${change(at, y)} at $at, $y, beside the capsule in $row")
            onNodeWithTag("Mercury").performMouseInput { exit() }
            waitForIdle()
            val left = onRoot().captureToImage().toPixelMap()
            assertTrue(kotlin.math.abs(left[(row.right - 30).roundToInt(), row.center.y.roundToInt()].red - before[(row.right - 30).roundToInt(), row.center.y.roundToInt()].red) * 255 <= 3, "dark=$dark: the light stays when the mouse has gone")
        }
    }

    /** The focus goes to a row out of sight: the menu scrolls to it, and the light is on it, whole. */
    @Test fun theLightGoesWithAMenuThatScrollsToTheFocus() {
        for (dark in listOf(true, false)) menu(dark, List(20) { "Item $it" }, window = 300) {
            fun look(name: String): Int {
                val bounds = onNodeWithTag(name).fetchSemanticsNode().boundsInRoot
                return (onRoot().captureToImage().toPixelMap()[(bounds.right - 30).roundToInt(), bounds.center.y.roundToInt()].red * 255).roundToInt()
            }
            onNodeWithTag("Item 0").requestFocus()
            waitForIdle()
            repeat(12) { onNodeWithTag("Item $it").performKeyInput { pressKey(Key.Tab) }; waitForIdle() }
            val row = onNodeWithTag("Item 12").fetchSemanticsNode()
            assertTrue(row.boundsInRoot.height > row.size.height - 1, "the menu did not scroll to the row with the focus: ${row.boundsInRoot}")
            val change = (look("Item 12") - look("Item 11")) * (if (dark) 1 else -1)
            println("MENU_SCROLL dark=$dark $change")
            assertTrue(change in 24..42, "dark=$dark: the row with the focus differs from the one above by $change")
        }
    }

    /** The row with the light scrolls half out of sight: the light goes with it and does not show above the rows. */
    @Test fun theLightStaysWithinTheRowsInSight() {
        for (dark in listOf(true, false)) menu(dark, List(20) { "Item $it" }, window = 300) {
            val row = onNodeWithTag("Item 0").fetchSemanticsNode().boundsInRoot
            val x = row.center.x.roundToInt()
            val before = onRoot().captureToImage().toPixelMap()
            onNodeWithTag("Item 0").requestFocus()
            waitForIdle()
            onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 24f) }
            waitForIdle()
            val top = onNodeWithTag("Item 0").fetchSemanticsNode().positionInRoot.y
            assertTrue(top < row.top - 15f, "the menu did not scroll: ${row.top} to $top")
            val after = onRoot().captureToImage().toPixelMap()
            for (y in 1..7) {
                val at = row.top.roundToInt() - y
                val change = ((after[x, at].red - before[x, at].red) * 255).roundToInt()
                assertTrue(kotlin.math.abs(change) <= 3, "dark=$dark: the light shows $y px above the rows: $change")
            }
        }
    }

    /** Without a pointer the keyboard's focus is where the light is, and it goes on with the focus. */
    @Test fun theRowWithTheKeyboardsFocusHasTheLight() {
        for (dark in listOf(true, false)) menu(dark) {
            fun look(name: String): Int {
                val bounds = onNodeWithTag(name).fetchSemanticsNode().boundsInRoot
                return (onRoot().captureToImage().toPixelMap()[(bounds.right - 30).roundToInt(), bounds.center.y.roundToInt()].red * 255).roundToInt()
            }
            val sign = if (dark) 1 else -1
            val before = look("Mercury") to look("Venus")
            onNodeWithTag("Mercury").requestFocus()
            waitForIdle()
            assertTrue((look("Mercury") - before.first) * sign in 24..42, "dark=$dark: the row with the focus changed ${look("Mercury") - before.first}")
            onNodeWithTag("Mercury").performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            assertTrue((look("Venus") - before.second) * sign in 24..42, "dark=$dark: the next row changed ${look("Venus") - before.second}")
            assertTrue(kotlin.math.abs(look("Mercury") - before.first) <= 3, "dark=$dark: the row the focus left is still lit")
        }
    }
}
