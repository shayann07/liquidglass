package com.wexpa.liquidglass.material3

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** An open sheet while its content changes height, and while a button on it is pulled. */
@OptIn(ExperimentalTestApi::class)
class GlassSheetMotionTest {
    /** Only the places are looked at, and nearly all the time goes into drawing the glass. */
    @Composable private fun Undrawn(content: @Composable () -> Unit) = CompositionLocalProvider(LocalDensity provides Density(1f)) {
        Box(Modifier.drawWithContent { }) { MaterialTheme(colorScheme = lightColorScheme()) { Scaffold(Modifier.size(390.dp, 900.dp)) { _ -> content() } } }
    }

    /** The glass panel's own bounds: the semantics' are those of the content, which is laid out at its new height at once. */
    private var panel = Rect.Zero
    private val sheet = Modifier.testTag("sheet").onGloballyPositioned { panel = Rect(it.positionInRoot(), it.size.toSize()) }

    /** Where the sheet stands now that a finger may have moved it: [panel] is the place it was given. */
    private val ComposeUiTest.top get() = onNodeWithTag("sheet", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y

    /** The sheet's bounds in each of [frames] frames. */
    private fun ComposeUiTest.follow(frames: Int) = List(frames) { mainClock.advanceTimeByFrame(); waitForIdle(); panel }

    @Test fun aSheetGrowsAndShrinksToItsContentWithoutAJump() = runDesktopComposeUiTest(390, 900, testTimeout = 4.minutes) {
        var tall by mutableStateOf(false)
        setContent { Undrawn { ModalBottomSheet({}, sheet, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Box(Modifier.fillMaxWidth().height(if (tall) 430.dp else 300.dp))
        } } }
        waitForIdle()
        val before = panel
        mainClock.autoAdvance = false
        for (up in listOf(true, false)) {
            tall = up
            val seen = follow(60)
            val tops = listOf(if (up) before.top else before.top - 130f) + seen.map { it.top }
            val steps = tops.zipWithNext { a, b -> if (up) a - b else b - a }
            assertTrue(steps.max() < 26f, "tall $up: a step of ${steps.max()} px of 130: $tops")
            assertTrue(steps.min() >= -.5f, "tall $up: it turned back: $tops")
            assertTrue(steps.count { it > 0f } >= 10, "tall $up: only ${steps.count { it > 0f }} steps")
            assertEquals(if (up) before.top - 130f else before.top, seen.last().top, 1f)
            assertTrue(seen.all { abs(it.bottom - before.bottom) <= 1f }, "tall $up: its lower edge moved: ${seen.map { it.bottom }}")
        }
    }

    /** Rows that load while a half raised sheet is still coming up: it stops at the middle of the window all the same. */
    @Test fun aSheetWhoseContentGrowsWhileItOpensStopsAtTheMiddle() {
        for (after in listOf(3, 6, 12, 20)) runDesktopComposeUiTest(390, 900, testTimeout = 4.minutes) {
            var tall by mutableStateOf(false)
            mainClock.autoAdvance = false
            setContent { Undrawn { ModalBottomSheet({}, sheet) { Box(Modifier.fillMaxWidth().height(if (tall) 750.dp else 550.dp)) } } }
            follow(after)
            tall = true
            val tops = List(150) { mainClock.advanceTimeByFrame(); waitForIdle(); top }
            // Half the window over the 8 dp it stands off its lower edge.
            assertEquals(442f, tops.last(), 1.5f, "grown after $after frames: $tops")
            // What a spring passes its stop by, and not the content's 200 dp.
            assertTrue(tops.min() > 442f - 10f, "grown after $after frames: it rose ${442f - tops.min()} px past its stop: $tops")
            val down = tops.zipWithNext { a, b -> b - a }.max()
            assertTrue(down < 25f, "grown after $after frames: it dropped by $down px in one frame: $tops")
        }
    }

    private var hides by mutableStateOf(false)

    /**
     * The tops of a half raised sheet, a frame each, whose content goes from [from] to [to] dp in the third frame of its opening; [then] acts in every frame
     * after it. [fastest] is a little over what the opening itself moves it in one frame: 66 px to the middle, 83 to the top.
     */
    private fun opening(from: Int, to: Int, fastest: Float = 72f, then: ComposeUiTest.(frame: Int) -> Unit): List<Float> {
        val tops = ArrayList<Float>()
        runDesktopComposeUiTest(390, 900, testTimeout = 4.minutes) {
            var height by mutableStateOf(from)
            mainClock.autoAdvance = false
            setContent { Undrawn {
                val state = rememberModalBottomSheetState()
                ModalBottomSheet({}, sheet, state) { Box(Modifier.fillMaxWidth().height(height.dp)) }
                if (hides) LaunchedEffect(state) { state.hide() }
            } }
            follow(3)
            height = to
            repeat(150) { i -> then(i); mainClock.advanceTimeByFrame(); waitForIdle(); tops += top }
        }
        val step = tops.zipWithNext { a, b -> abs(b - a) }.max()
        assertTrue(step < fastest, "it jumped by $step px: $tops")
        return tops
    }

    @Test fun aFingerTakesASheetThatIsStillOpening() {
        val tops = opening(550, 750) { i ->
            val root = onRoot()
            if (i == 8) root.performTouchInput { down(Offset(195f, 700f)) }
            if (i in 9..28) root.performTouchInput { moveBy(Offset(0f, 5f)) }
            // Held still, so that nothing is thrown.
            if (i == 60) root.performTouchInput { up() }
        }
        // 100 px of finger, less the slop, under a sheet nobody touches.
        val alone = opening(550, 750) { }
        assertTrue(tops[58] - alone[58] in 60f..100f, "the finger took it ${tops[58] - alone[58]} px down: $tops")
        assertEquals(tops[45], tops[58], 1f, "it moved under a finger that rests: $tops")
        assertEquals(442f, tops.last(), 1.5f, "$tops")
    }

    @Test fun aSheetHiddenWhileItIsStillOpeningGoesDown() {
        val tops = opening(550, 750) { i -> if (i == 6) hides = true }
        assertTrue(tops.last() >= 892f, "it is still there: $tops")
    }

    /** From above half the window to under it: it ends where a sheet with the short content stands from the start. */
    @Test fun aSheetWhoseContentShrinksWhileItOpensStandsAtItsHeight() {
        val tops = opening(750, 200) { }
        // The panel's place has 8 dp of room on every side of it.
        assertEquals(892f - (panel.height - 16f), tops.last(), 1f, "$tops")
        assertEquals(opening(200, 200) { }.last(), tops.last(), 1f, "$tops")
    }

    /** A spinner first, then the rows: with no partial stop to begin with, the sheet goes to its expanded one and grows there, as it did before. */
    @Test fun aSheetThatGrowsPastTheMiddleWhileItOpensIsExpanded() {
        val tops = opening(200, 750, fastest = 90f) { }
        assertEquals(892f - (panel.height - 16f), tops.last(), 1f, "$tops")
    }

    /** The tops of a sheet that has been open for a while, a frame each, from the frame on in which its content goes from [from] to [to] dp. */
    private fun resized(from: Int, to: Int): List<Float> {
        val tops = ArrayList<Float>()
        runDesktopComposeUiTest(390, 900, testTimeout = 4.minutes) {
            var height by mutableStateOf(from)
            mainClock.autoAdvance = false
            setContent { Undrawn { ModalBottomSheet({}, sheet) { Box(Modifier.fillMaxWidth().height(height.dp)) } } }
            follow(120)
            tops += top
            height = to
            repeat(60) { mainClock.advanceTimeByFrame(); waitForIdle(); tops += top }
        }
        return tops
    }

    /** Half raised, its upper edge stays in the middle of the window whatever its content does. */
    @Test fun aHalfRaisedSheetAtRestKeepsItsUpperEdge() {
        for ((from, to) in listOf(550 to 750, 750 to 550)) {
            val tops = resized(from, to)
            assertTrue(tops.all { abs(it - 442f) <= 3f }, "$from to $to: $tops")
        }
    }

    /** One that is no taller than half the window grows and shrinks with its content, one way and without a jump. */
    @Test fun aShortSheetAtRestGrowsAndShrinksOneWay() {
        for ((from, to) in listOf(200 to 330, 330 to 200)) {
            val tops = resized(from, to)
            val steps = tops.zipWithNext { a, b -> if (to > from) a - b else b - a }
            assertEquals(130f, steps.sum(), 1f, "$from to $to: $tops")
            assertTrue(steps.min() >= -.5f && steps.max() < 26f, "$from to $to, steps of ${steps.min()} to ${steps.max()}: $tops")
        }
    }

    @Test fun aSheetKeepsUpWithContentThatAnimatesItself() = runDesktopComposeUiTest(390, 900, testTimeout = 4.minutes) {
        var content by mutableStateOf(300)
        setContent { Undrawn { ModalBottomSheet({}, sheet, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Box(Modifier.fillMaxWidth().height(content.dp))
        } } }
        waitForIdle()
        val rest = panel.height - 300f
        mainClock.autoAdvance = false
        repeat(20) {
            content += 6
            val height = follow(1).single().height
            assertTrue(abs(height - rest - content) <= 7f, "content $content, panel ${height - rest}")
        }
        // A line that wraps in the middle of it is not a step of that animation.
        content += 60
        val steps = (listOf(panel) + follow(40)).zipWithNext { a, b -> b.height - a.height }
        assertTrue(steps.max() < 26f, "a line wrapped and the panel jumped by ${steps.max()} px")
        assertEquals(content + rest, panel.height, 1f)
    }

    /** A page that draws 20 times a second: content that grows by 300 dp on a spring of its own takes 77 dp of them in one frame and 97 in the next. */
    @Test fun aSheetKeepsUpWithContentThatAnimatesItselfOnASlowPage() = runDesktopComposeUiTest(390, 900, testTimeout = 4.minutes) {
        var content by mutableStateOf(300)
        setContent { Undrawn { ModalBottomSheet({}, sheet, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Box(Modifier.fillMaxWidth().height(content.dp))
        } } }
        waitForIdle()
        val rest = panel.height - 300f
        mainClock.autoAdvance = false
        val behind = listOf(77, 97, 63, 34, 16, 8, 5).map { step -> content += step; content + rest - follow(1).single().height }
        // Only the first step can be taken for a jump, for nothing tells it from one.
        assertTrue(behind.all { it in -1f..78f } && behind.zipWithNext().all { (a, b) -> b <= a + 1f }, "the panel falls behind its content: $behind")
        follow(40)
        assertEquals(600f + rest, panel.height, 1f)
    }

    /** Two changes at once that are no animation, two frames apart: rows that load, then a picture under them. Neither may be seen as a jump of its whole height. */
    @Test fun aSecondJumpRightAfterTheFirstIsSmoothedToo() = runDesktopComposeUiTest(390, 900, testTimeout = 4.minutes) {
        var content by mutableStateOf(200)
        setContent { Undrawn { ModalBottomSheet({}, sheet, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Box(Modifier.fillMaxWidth().height(content.dp))
        } } }
        waitForIdle()
        mainClock.autoAdvance = false
        val heights = arrayListOf(panel.height)
        content += 200; heights += follow(2).map { it.height }
        content += 200; heights += follow(50).map { it.height }
        val steps = heights.zipWithNext { a, b -> b - a }
        println("SECOND_JUMP $steps")
        assertTrue(steps.max() < 60f, "it jumped by ${steps.max()} px: $steps")
        assertEquals(400f, heights.last() - heights.first(), 1f)
    }

    @Test fun aButtonOnARaisedSheetIsPulledUpAndTheSheetStillComesDown() = runDesktopComposeUiTest(390, 900, testTimeout = 4.minutes) {
        val source = MutableInteractionSource()
        var pressed = false
        setContent { Undrawn { ModalBottomSheet({}, sheet, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            val now by source.collectIsPressedAsState()
            pressed = now
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(300.dp))
                OutlinedButton({}, Modifier.testTag("button"), interactionSource = source) { Text("Open") }
            }
        } } }
        waitForIdle()
        val raised = top
        val button = onNodeWithTag("button", useUnmergedTree = true)
        button.performTouchInput { down(center); repeat(12) { moveBy(Offset(0f, -2f)) } }
        waitForIdle()
        assertEquals(raised, top, .5f)
        assertTrue(pressed, "a pull up let the button go")
        // Back to where it went down, and on: from there the sheet has the finger.
        button.performTouchInput { repeat(6) { moveBy(Offset(0f, 20f)) } }
        waitForIdle()
        assertFalse(pressed, "the sheet has the finger and the button is still pressed")
        assertTrue(top > raised + 40f, "the sheet did not come down: $top from $raised")
        button.performTouchInput { cancel() }
    }
}
