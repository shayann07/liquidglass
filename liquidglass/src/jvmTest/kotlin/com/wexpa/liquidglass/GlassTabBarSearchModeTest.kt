package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.focusable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performTouchInput
import kotlin.math.abs
import androidx.compose.ui.test.onAllNodesWithTag
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Search mode (#112): the geometry end states and the state machine around them. */
@OptIn(ExperimentalTestApi::class)
class GlassTabBarSearchModeTest {
    init { startTestGraphics() }

    // The 390 dp reference screen's search row: field from 9.8 to 381.9 dp (ios_27_liquid_ui_sample_ref.MP4, 40.5 s).
    private val rowWidth = 372.1f

    @Test fun restIsTheBarAGapAndACircle() {
        val r = glassSearchRects(rowWidth, 62f, 8f, 0f)
        assertEquals(rowWidth - 62f - 8f, r.barWidth, 1e-3f)
        assertEquals(1f, r.barMaterial, 1e-6f)
        assertEquals(rowWidth - 62f, r.fieldLeft, 1e-3f)
        assertEquals(62f, r.fieldWidth, 1e-3f)
        assertEquals(62f, r.fieldHeight, 1e-3f)
        assertEquals(0f, r.closeDiameter, 1e-6f)
    }

    @Test fun openMatchesTheMeasuredEndState() {
        val r = glassSearchRects(rowWidth, 62f, 8f, 1f)
        // Measured (F-searchmode): field and close button 48 dp, 8 dp apart; the field takes the rest of the row.
        assertEquals(rowWidth - 56f, r.fieldWidth, 1e-3f)
        assertEquals(48f, r.fieldHeight, 1e-3f)
        assertEquals(48f, r.closeDiameter, 1e-3f)
        assertEquals(0f, r.barMaterial, 1e-6f)
        assertEquals(8f, (r.closeCentreX - r.closeDiameter / 2f) - r.fieldRight, 1e-3f)
        assertEquals(rowWidth, r.closeCentreX + r.closeDiameter / 2f, 1e-3f)
        assertEquals(31f, r.centreY, 1e-3f)
    }

    @Test fun progressIsMonotoneInEveryPiece() {
        var last = glassSearchRects(rowWidth, 62f, 8f, 0f)
        for (i in 1..100) {
            val r = glassSearchRects(rowWidth, 62f, 8f, i / 100f)
            assertTrue(r.fieldWidth >= last.fieldWidth - 1e-4f, "field width at $i")
            assertTrue(r.barWidth <= last.barWidth + 1e-4f, "bar width at $i")
            assertTrue(r.barMaterial <= last.barMaterial + 1e-6f, "bar material at $i")
            assertTrue(r.closeDiameter >= last.closeDiameter - 1e-4f, "close at $i")
            assertTrue(r.fieldHeight <= last.fieldHeight + 1e-4f, "field height at $i")
            last = r
        }
    }

    /** F-searchmode: opening and closing are one spring, 90 % of the way at 133 ms and within 1 % at about 270 ms. */
    @Test fun openingAndClosingFollowTheMeasuredSpring() {
        val spring = androidx.compose.animation.core.FloatSpringSpec(GlassSearchMotion.DampingRatio, GlassSearchMotion.Stiffness)
        fun at(ms: Int) = spring.getValueFromNanos(ms * 1_000_000L, 0f, 1f, 0f)
        assertEquals(0.9f, at(133), 0.02f)
        for (ms in 270..600 step 10) assertEquals(1f, at(ms), 0.015f, "at $ms ms")
    }

    private fun androidx.compose.ui.test.ComposeUiTest.scene(state: GlassSearchState, motion: Boolean = true,
                                                             onSelected: (Int) -> Unit = {}, selected: Int = 1) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f)) {
            LiquidGlassTheme(dark = true, background = Color(0xFF202020), renderScale = .25f) {
                Box(Modifier.size(400.dp, 160.dp).background(Color(0xFF202020)).testTag("scene")) {
                    GlassTabBar(3, selected, onSelected, state, { Box(Modifier.size(100.dp, 20.dp).focusable().testTag("field")) },
                        Modifier.width(372.dp).testTag("row"), style = GlassTabBarStyle.Calm().copy(height = 62.dp),
                        motionEnabled = motion) { _, _ -> Box(Modifier.size(18.dp).background(Color.White)) }
                }
            }
        }
    }

    /**
     * Steps the manual clock in 50 ms frames, so no test waits on idleness. Each frame renders the glass in software
     * (about half a second here), which is what made the first version of these tests time out.
     */
    private fun androidx.compose.ui.test.ComposeUiTest.step(ms: Int) = repeat(ms / 50 + 1) { mainClock.advanceTimeBy(50, ignoreFrameDuration = true) }

    @Test fun tappingTheButtonOpensAndTheCloseButtonClosesIt() = runComposeUiTest(testTimeout = 90.seconds) {
        val state = GlassSearchState()
        scene(state)
        mainClock.autoAdvance = false
        step(64)
        assertFalse(state.expanded)
        onNodeWithContentDescription("Search").performClick()
        step(400)
        assertTrue(state.expanded)
        assertEquals(1f, state.fraction, 1e-3f)
        onNodeWithTag("field").assertExists()
        onNodeWithContentDescription("Close search").performClick()
        step(300)
        assertFalse(state.expanded)
        assertEquals(0f, state.fraction, 1e-3f)
    }

    @Test fun escapeClosesAndSelectionSurvivesTheRoundTrip() = runComposeUiTest(testTimeout = 90.seconds) {
        val state = GlassSearchState()
        var calls = 0
        scene(state, onSelected = { calls++ }, selected = 2)
        mainClock.autoAdvance = false
        step(64)
        state.expand()
        step(400)
        assertTrue(state.expanded)
        onNodeWithTag("row").performKeyInput { pressKey(Key.Escape) }
        step(300)
        assertFalse(state.expanded)
        assertEquals(0, calls)
        assertEquals(0f, state.fraction, 1e-3f)
    }

    /** Open too, the field answers a finger, held and pulled, as iOS's does; so do the tab and the button beside it. */
    @Test fun theOpenRowAnswersAFinger() = runComposeUiTest(testTimeout = 4.minutes) {
        scene(GlassSearchState(initiallyExpanded = true))
        mainClock.autoAdvance = false
        step(400)
        val spots = listOf("field" to onNodeWithTag("field"), "button" to onNodeWithContentDescription("Close search"), "tab" to onNode(isSelectable()))
            .map { (name, node) -> name to node.fetchSemanticsNode().boundsInRoot.let { it.center } }
        fun light(at: Offset): Float {
            val map = onNodeWithTag("scene").captureToImage().toPixelMap()
            return (-3..3).flatMap { x -> (13..16).map { y -> map[at.x.toInt() + x, at.y.toInt() - y].red } }.average().toFloat()
        }
        for ((name, at) in spots) {
            val rest = light(at)
            onNodeWithTag("scene").performTouchInput { down(at) }
            step(600)
            val held = light(at)
            assertTrue(held > rest + .03f, "$name: $rest at rest, $held held")
            if (name == "field") {
                onNodeWithTag("scene").performTouchInput { moveBy(Offset(-30f, 0f)) }
                step(200)
                assertTrue(light(at) > rest + .03f, "pulled: ${light(at)}, $rest at rest")
            }
            // Lifted away from the button and the tab, so neither is clicked. A cancel() is no use here: Compose's desktop test input drops it and the finger stays down.
            onNodeWithTag("scene").performTouchInput { if (name != "field") moveTo(Offset(at.x, 150f)); up() }
            step(600)
            assertEquals(rest, light(at), .01f, "$name after the finger")
        }
    }

    @Test fun closingDuringTheOpeningReversesFromWhereItIs() = runComposeUiTest(testTimeout = 90.seconds) {
        val state = GlassSearchState()
        scene(state)
        mainClock.autoAdvance = false
        step(64)
        state.expand()
        var tries = 0
        while (state.fraction < 0.05f && tries++ < 30) mainClock.advanceTimeBy(16, ignoreFrameDuration = true)
        val mid = state.fraction
        assertTrue(mid > 0.05f && mid < 0.95f, "mid-flight at $mid after $tries frames")
        state.collapse()
        // The old animation runs on until the effect restarts, a frame or two, at up to 0.1 per frame; it never goes on to 1.
        var peak = mid
        repeat(8) { mainClock.advanceTimeBy(50, ignoreFrameDuration = true); peak = maxOf(peak, state.fraction) }
        assertTrue(peak < 0.95f && peak <= mid + 0.3f, "reversing from $mid, peaked at $peak")
        step(400)
        assertEquals(0f, state.fraction, 1e-3f)
    }

    @Test fun reducedMotionSwapsTheStatesWithoutTravel() = runComposeUiTest(testTimeout = 4.minutes) {
        val state = GlassSearchState()
        scene(state, motion = false)
        waitForIdle()
        mainClock.autoAdvance = false
        state.expand()
        mainClock.advanceTimeBy(32)
        assertEquals(1f, state.fraction, 1e-6f)
    }

    /**
     * The press on the search button outlives the tap that opens search: the glass stays interactive while the release
     * settles. Read off the drawn pixels: the glass's height in the column of its right end cap, over its laid-out height.
     */
    @Test fun thePressOnTheSearchButtonSettlesThroughTheTap() = runComposeUiTest(testTimeout = 6.minutes) {
        val state = GlassSearchState()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassSearchKeyboard provides 1f) {
                LiquidGlassTheme(dark = true, background = Color(0xFF00FF00), renderScale = .25f) {
                    Box(Modifier.size(400.dp, 160.dp).background(Color(0xFF00FF00)).testTag("scene")) {
                        GlassTabBar(3, 1, {}, state, {}, Modifier.offset(14.dp, 49.dp).width(372.dp),
                            style = GlassTabBarStyle.Calm().copy(height = 62.dp), motionEnabled = true) { _, _ -> }
                    }
                }
            }
        }
        mainClock.autoAdvance = false
        step(64)
        fun scale(): Float {
            val r = glassSearchRects(372f, 62f, 8f, state.fraction)
            val x = (14f + r.fieldRight - r.fieldHeight / 2f).toInt()
            val map = onNodeWithTag("scene").captureToImage().toPixelMap()
            // Any pixel that is not the pure green ground, the rim and the lit body included.
            val rows = (0 until map.height).count { val c = map[x, it]; c.red + (1f - c.green) + c.blue > .12f }
            return rows / r.fieldHeight
        }
        val rest = scale()
        onNodeWithContentDescription("Search").performTouchInput { down(center) }
        repeat(20) { mainClock.advanceTimeBy(16, ignoreFrameDuration = true) }
        val held = scale()
        assertTrue(held > rest + .12f, "held $held over rest $rest")
        onNodeWithContentDescription("Search").performTouchInput { up() }
        val trace = mutableListOf(held)
        repeat(24) { mainClock.advanceTimeBy(16, ignoreFrameDuration = true); trace += scale() }
        assertTrue(state.expanded)
        println("SEARCHPRESS rest $rest trace " + trace.joinToString { "%.3f".format(it) })
        // A snap drops the whole press in one frame; a release spring spreads it over several.
        val press = held - rest
        trace.zipWithNext().forEachIndexed { i, (a, b) -> assertTrue(abs(b - a) < press * .6f, "snap at frame $i: $a -> $b of $press") }
    }

    /** The collapsed circle carries the selected tab in its middle, for the first, a middle and the last tab. */
    @Test fun theSelectedTabSitsInTheMiddleOfTheCollapsingBar() = runComposeUiTest(testTimeout = 6.minutes) {
        val state = GlassSearchState()
        var selected by mutableIntStateOf(0)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassSearchKeyboard provides 1f) {
                LiquidGlassTheme(dark = true, background = Color(0xFF202020), renderScale = .25f) {
                    Box(Modifier.size(400.dp, 160.dp)) {
                        GlassTabBar(3, selected, {}, state, {}, Modifier.offset(14.dp, 49.dp).width(372.dp),
                            style = GlassTabBarStyle.Calm().copy(height = 62.dp), motionEnabled = true) { index, _ ->
                            Box(Modifier.size(23.dp).testTag("ink$index"))
                        }
                    }
                }
            }
        }
        mainClock.autoAdvance = false
        step(64)
        // Held part-way, with the bar already a circle and its material not yet gone.
        runBlocking { state.progress.snapTo(.62f) }
        step(100)
        val barWidth = glassSearchRects(372f, 62f, 8f, .62f).barWidth
        assertEquals(62f, barWidth, 1e-3f)
        for (tab in 0..2) {
            selected = tab
            step(1000)
            val ink = onAllNodesWithTag("ink$tab", useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
            assertEquals(14f + barWidth / 2f, ink.center.x, 1f, "tab $tab")
            assertEquals(23f, ink.width, 1f, "tab $tab keeps its size")
        }
    }

    /** The collapsed circle is the selected tab's own node, its name and role, and activating it goes back. */
    @Test fun theCollapsedCircleIsAnnouncedAsTheSelectedTab() = runComposeUiTest(testTimeout = 6.minutes) {
        val state = GlassSearchState()
        var calls = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassSearchKeyboard provides 1f) {
                LiquidGlassTheme(dark = true, background = Color(0xFF202020), renderScale = .25f) {
                    Box(Modifier.size(400.dp, 160.dp)) {
                        GlassTabBar(3, 2, { calls++ }, state, {}, Modifier.offset(14.dp, 49.dp).width(372.dp),
                            style = GlassTabBarStyle.Calm().copy(height = 62.dp), motionEnabled = true) { index, _ ->
                            Box(Modifier.size(23.dp).semantics { contentDescription = "Tab $index" })
                        }
                    }
                }
            }
        }
        mainClock.autoAdvance = false
        step(64)
        onAllNodes(isSelectable()).assertCountEquals(3)
        runBlocking { state.progress.snapTo(.62f) }
        step(100)
        onAllNodes(isSelectable()).assertCountEquals(1)
        onNodeWithContentDescription("Tab 2").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).assertIsSelected()
        onNodeWithContentDescription("Tab 0").assertDoesNotExist()
        // The close button has not come out yet, so nothing is announced as closing search but the circle itself.
        onAllNodesWithContentDescription("Close search").assertCountEquals(0)
        onNodeWithContentDescription("Tab 2").performClick()
        step(100)
        assertEquals(0, calls)
        assertFalse(state.expanded)
    }

    /** Closing search takes focus off the field at once, so the keyboard does not linger while the field shrinks. */
    @Test fun closingClearsTheFieldsFocus() = runComposeUiTest(testTimeout = 6.minutes) {
        val state = GlassSearchState()
        var focused = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                LiquidGlassTheme(dark = true, background = Color(0xFF202020), renderScale = .25f) {
                    Box(Modifier.size(400.dp, 160.dp)) {
                        GlassTabBar(3, 1, {}, state, {
                            Box(Modifier.size(100.dp, 20.dp).onFocusChanged { focused = it.isFocused }.focusable())
                        }, Modifier.offset(14.dp, 49.dp).width(372.dp),
                            style = GlassTabBarStyle.Calm().copy(height = 62.dp), motionEnabled = true) { _, _ -> }
                    }
                }
            }
        }
        mainClock.autoAdvance = false
        step(64)
        state.expand()
        step(400)
        assertTrue(focused, "the field takes focus on opening")
        state.collapse()
        mainClock.advanceTimeBy(32, ignoreFrameDuration = true)
        mainClock.advanceTimeBy(16, ignoreFrameDuration = true)
        assertTrue(state.fraction > 0.1f, "the field is still on screen at ${state.fraction}")
        assertFalse(focused)
    }

    @Test fun withTheKeyboardAwayTheCircleStaysBeforeTheField() {
        val docked = glassSearchRects(rowWidth, 62f, 8f, 1f, docked = 1f)
        assertEquals(48f, docked.circleDiameter, 1e-3f)
        assertEquals(48f + 12f, docked.fieldLeft, 1e-3f)
        assertEquals(rowWidth - 48f - 12f, docked.fieldRight, 1e-3f)
        assertEquals(48f, docked.closeDiameter, 1e-3f)
        assertEquals(0f, docked.barMaterial, 1e-6f)
        val up = glassSearchRects(rowWidth, 62f, 8f, 1f)
        assertEquals(0f, up.circleDiameter, 1e-6f)
        assertEquals(0f, up.fieldLeft, 1e-3f)
        // At rest the two layouts are the same bar and button.
        val rest = glassSearchRects(rowWidth, 62f, 8f, 0f, docked = 1f)
        assertEquals(1f, rest.barMaterial, 1e-6f)
        assertEquals(0f, rest.circleDiameter, 1e-6f)
        assertEquals(rowWidth - 62f, rest.fieldLeft, 1e-3f)
    }

    @Test fun dockingIsMonotoneAlongTheTransitionAndBetweenTheLayouts() {
        var last = glassSearchRects(rowWidth, 62f, 8f, 0f, 1f)
        for (i in 1..100) {
            val r = glassSearchRects(rowWidth, 62f, 8f, i / 100f, 1f)
            assertTrue(r.fieldWidth >= last.fieldWidth - 1e-4f, "field width at $i")
            assertTrue(r.barMaterial <= last.barMaterial + 1e-6f, "bar material at $i")
            if (last.circleDiameter > 0f) assertTrue(r.circleDiameter in 47.99f..last.circleDiameter + 1e-4f, "circle at $i")
            assertTrue(r.fieldLeft >= r.circleDiameter - 1e-4f, "field clear of the circle at $i")
            last = r
        }
        last = glassSearchRects(rowWidth, 62f, 8f, 1f, 0f)
        for (i in 1..100) {
            val r = glassSearchRects(rowWidth, 62f, 8f, 1f, i / 100f)
            assertTrue(r.circleDiameter >= last.circleDiameter, "circle grows at $i")
            assertTrue(r.fieldLeft >= last.fieldLeft, "field makes room at $i")
            // The gap before the close button widens from 8 to 12 dp.
            assertTrue(r.fieldRight <= last.fieldRight + 1e-4f, "field end at $i")
            last = r
        }
    }

    @Test fun theLayoutFollowsTheKeyboardsTravel() {
        assertEquals(0f, glassSearchDocked(hasSoftKeyboard = true, imeHeight = 0, fullHeight = 0), "still arriving")
        assertEquals(0f, glassSearchDocked(hasSoftKeyboard = true, imeHeight = 800, fullHeight = 800), "up")
        assertEquals(0.25f, glassSearchDocked(hasSoftKeyboard = true, imeHeight = 600, fullHeight = 800), "a quarter down")
        assertEquals(1f, glassSearchDocked(hasSoftKeyboard = true, imeHeight = 0, fullHeight = 800), "gone")
        assertEquals(1f, glassSearchDocked(hasSoftKeyboard = false, imeHeight = 0, fullHeight = 0), "desktop")
    }

    /**
     * Opened by a tap, the field is one unbroken piece of glass, and nothing is drawn between it and the bar on the way.
     * The ground is black, so ground seen inside the field is a hole in the glass, which reads 32 there. (It was pure green;
     * the measured glass keeps a pure colour pure, so there the two no longer differ.)
     */
    @Test fun theFieldOpenedByATapHasNoHoleAndLeavesNoGhost() = runComposeUiTest(testTimeout = 8.minutes) {
        val state = GlassSearchState()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassSearchKeyboard provides 1f) {
                LiquidGlassTheme(dark = true, background = Color.Black, renderScale = .25f) {
                    Box(Modifier.size(400.dp, 160.dp).background(Color.Black).testTag("scene")) {
                        GlassTabBar(3, 1, {}, state, {}, Modifier.offset(14.dp, 49.dp).width(372.dp),
                            style = GlassTabBarStyle.Calm().copy(height = 62.dp), motionEnabled = true) { _, _ -> }
                    }
                }
            }
        }
        mainClock.autoAdvance = false
        step(64)
        /** Columns from [from] to [to] (in the row) whose middle shows glass, and how many there are. */
        fun covered(from: Float, to: Float): Pair<Int, Int> {
            val map = onNodeWithTag("scene").captureToImage().toPixelMap()
            val columns = (14f + from).toInt()..(14f + to).toInt()
            return columns.count { x -> val c = map[x, 80]; maxOf(c.red, c.green, c.blue) > .06f } to columns.count()
        }
        onNodeWithContentDescription("Search").performTouchInput { down(center) }
        repeat(6) { mainClock.advanceTimeBy(16, ignoreFrameDuration = true) }
        onNodeWithContentDescription("Search").performTouchInput { up() }
        var between = 0
        var last = glassSearchRects(372f, 62f, 8f, 0f)
        repeat(30) {
            mainClock.advanceTimeBy(16, ignoreFrameDuration = true)
            val r = glassSearchRects(372f, 62f, 8f, state.fraction)
            // Either piece may be drawn where it was a frame ago.
            val from = maxOf(r.barWidth, last.barWidth) + 6f
            val to = minOf(r.fieldLeft, last.fieldLeft) - 6f
            last = r
            if (to - from > 8f) {
                between++
                assertEquals(0, covered(from, to).first, "glass between the bar and the field at ${state.fraction}")
            }
        }
        assertTrue(between > 0, "no frame had the bar and the field apart")
        step(300)
        assertEquals(1f, state.fraction, 1e-3f)
        val r = glassSearchRects(372f, 62f, 8f, 1f)
        val (glass, all) = covered(r.fieldLeft + 6f, r.fieldRight - 6f)
        assertEquals(all, glass, "columns of the open field that show glass")
    }

    /** Closed again, the row is drawn as it was before search opened: with the keyboard up, then with it away. */
    @Test fun closingGivesTheRowBackAsItWas() = runComposeUiTest(testTimeout = 8.minutes) {
        val state = GlassSearchState()
        var keyboard by mutableStateOf(1f)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassSearchKeyboard provides keyboard) {
                LiquidGlassTheme(dark = true, background = Color(0xFF202020), renderScale = .25f) {
                    Box(Modifier.size(400.dp, 160.dp).background(Color(0xFF405060)).testTag("scene")) {
                        GlassTabBar(3, 0, {}, state, {}, Modifier.offset(14.dp, 49.dp).width(372.dp),
                            style = GlassTabBarStyle.Calm().copy(height = 62.dp), motionEnabled = true) { _, on ->
                            Box(Modifier.size(18.dp).background(if (on) Color.Blue else Color.White))
                        }
                    }
                }
            }
        }
        mainClock.autoAdvance = false
        step(600)
        val before = onNodeWithTag("scene").captureToImage().toPixelMap()
        for (up in listOf(1f, 0f)) {
            keyboard = 1f
            state.expand(); step(800)
            keyboard = up; step(200)
            state.collapse(); step(1200)
            assertEquals(0f, state.fraction)
            val after = onNodeWithTag("scene").captureToImage().toPixelMap()
            var off = 0
            for (y in 0 until before.height) for (x in 0 until before.width) {
                val a = before[x, y]; val b = after[x, y]
                if (abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue) > .03f) off++
            }
            println("SEARCH_CLOSED keyboard $up differs in $off px")
            assertEquals(0, off, "pixels that did not come back (keyboard $up)")
        }
    }

    @Test fun droppingTheKeyboardBringsTheCircleInAndItClosesSearch() = runComposeUiTest(testTimeout = 8.minutes) {
        val state = GlassSearchState()
        var keyboard by mutableStateOf(1f)
        var calls = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassSearchKeyboard provides keyboard) {
                LiquidGlassTheme(dark = true, background = Color(0xFF202020), renderScale = .25f) {
                    Box(Modifier.size(400.dp, 160.dp)) {
                        GlassTabBar(3, 1, { calls++ }, state, { Box(Modifier.size(100.dp, 20.dp).testTag("field")) },
                            Modifier.offset(14.dp, 49.dp).width(372.dp), style = GlassTabBarStyle.Calm().copy(height = 62.dp),
                            motionEnabled = true) { index, _ ->
                            Box(Modifier.size(23.dp).semantics { contentDescription = "Tab $index" })
                        }
                    }
                }
            }
        }
        mainClock.autoAdvance = false
        step(64)
        state.expand()
        step(400)
        onNodeWithContentDescription("Tab 1").assertDoesNotExist()
        fun fieldLeft() = onNodeWithTag("field", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left
        val up = fieldLeft()
        val trace = mutableListOf(up)
        for (share in listOf(.75f, .5f, .25f, 0f)) { keyboard = share; step(50); trace += fieldLeft() }
        trace.zipWithNext().forEach { (a, b) -> assertTrue(b >= a - .5f, "field moved back: $trace") }
        assertEquals(48f + 12f, fieldLeft() - up, 1.5f)
        assertEquals((48f + 12f) / 2f, trace[2] - up, 1.5f, "half-way down the keyboard is half-way across: $trace")
        val circle = onNodeWithContentDescription("Tab 1").assertIsSelected().fetchSemanticsNode().boundsInRoot
        assertEquals(48f, circle.width, 1f)
        assertEquals(14f, circle.left, 1f)
        onNodeWithContentDescription("Tab 1").performClick()
        step(400)
        assertFalse(state.expanded)
        assertEquals(0, calls)
        onNodeWithContentDescription("Search").assertExists()
    }
}
