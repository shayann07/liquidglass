package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A segmented control's thumb is the tab bar's bubble: only its sizes and colours are the control's, and only a finger on its own segment reaches it. */
@OptIn(ExperimentalTestApi::class)
class GlassSegmentBubbleTest {
    init { startTestGraphics() }

    private val calls = ArrayList<Int>()
    private var selected by mutableIntStateOf(0)
    /** A host that declines keeps its selection: what the Material control does for a disabled segment. */
    private var declines = false
    private val ticks = ArrayList<HapticFeedbackType>()
    private val haptics = object : HapticFeedback { override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { ticks += hapticFeedbackType } }

    /** What [GlassTabBar] tells of its bubble. */
    private data class Bubble(val x: Float?, val held: Boolean?, val formation: Float?, val transit: Float?, val width: Float?, val left: Float?, val top: Float?,
                              val touchX: Float?, val touchY: Float?, val index: Int?)

    private val SemanticsNodeInteraction.bubble: Bubble get() {
        val config = fetchSemanticsNode().config
        fun <T> of(key: SemanticsPropertyKey<T>): T? = if (config.contains(key)) config[key] else null
        return Bubble(of(GlassTabBarSemantics.SelectorX), of(GlassTabBarSemantics.Held), of(GlassTabBarSemantics.Formation), of(GlassTabBarSemantics.Transit),
            of(GlassTabBarSemantics.BodyWidth), of(GlassTabBarSemantics.NodeLeft), of(GlassTabBarSemantics.NodeTop), of(GlassTabBarSemantics.TouchLocalX),
            of(GlassTabBarSemantics.TouchLocalY), of(GlassTabBarSemantics.DragIndex))
    }

    /** Three segments on 300 dp in the middle of a plain card of 340 x 100. */
    private fun control(density: Float = 1f, first: Int = 0, motion: Boolean = true, direction: LayoutDirection = LayoutDirection.Ltr,
                        style: GlassTabBarStyle = GlassTabBarStyle.Segmented(), renderScale: Float = .25f, item: @Composable (Int) -> Unit = { Box(Modifier.size(20.dp)) },
                        body: ComposeUiTest.(SemanticsNodeInteraction) -> Unit) = runComposeUiTest(testTimeout = 6.minutes) {
        calls.clear(); ticks.clear(); selected = first
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density), LocalLayoutDirection provides direction, LocalHapticFeedback provides haptics) {
                val state = rememberLiquidGlassState(background = Card, renderScale = renderScale)
                Box(Modifier.testTag("scene").size(340.dp, 100.dp), Alignment.Center) {
                    Box(Modifier.fillMaxSize().liquidGlassSource(state).background(Card))
                    GlassTabBar(state, 3, selected, { calls += it; if (!declines) selected = it }, Modifier.width(300.dp), style, motionEnabled = motion) { index, _ -> item(index) }
                }
            }
        }
        wait(300)
        body(onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true))
    }

    private fun ComposeUiTest.wait(millis: Int) { repeat(millis / 16 + 1) { mainClock.advanceTimeBy(16) }; waitForIdle() }

    /** The middle of the segment drawn at place [i] from the left, in dp of the control. */
    private fun middle(i: Int): Float = GlassTabBarGeometry(300f, 2f, 3).centreOf(i)

    /** Takes a finger that is down from [from] to [to], both in dp of the control. */
    private fun ComposeUiTest.slide(node: SemanticsNodeInteraction, from: Offset, to: Offset, density: Float = 1f) {
        for (i in 1..10) { node.performTouchInput { moveTo((from + (to - from) * (i / 10f)) * density) }; mainClock.advanceTimeBy(16) }
        wait(600)
    }

    // ---- What the bubble is ----------------------------------------------------------------------------

    @Test fun itsMaterialIsTheTabBarsAndOnlyTheThumbIsItsOwn() {
        for (dark in listOf(true, false)) {
            val calm = GlassTabBarStyle.Calm(dark)
            val own = calm.bubbleMaterial()
            // Nothing of the page behind the panel it lies on: iOS's leaves its track as it is. Its rim is a control's own and not the tab bar's, and
            // it lifts nothing in the dark and 18 levels less 7 % of what is under it in light (held segments of iOS 27.4, decided 31 December).
            val lens = own.lens.copy(
                rawShare = 0f, rawBlur = 0.dp, tintLift = if (dark) 0f else 18f / 255f, liftAdaptivity = if (dark) 0f else .07f,
                heldEdgeTone = 0f, heldGlow = 0f, heldEdgeRecovery = 0.dp, specular = 0f, edgeShadow = 0f, outerContour = 0f, outerContourFloor = 0f,
                contactShadow = .35f, contactShadowInside = 0f,
            )
            val wanted = own.copy(rest = GlassTabBarStyle.Segmented(dark).pill, lens = lens, touchLift = false, tapSelectedScale = 1f,
                rim = if (dark) GlassLensRim.SegmentDark else GlassLensRim.SegmentLight)
            // On a panel the track is a plain colour, elsewhere it is the bar's glass: the bubble is the same on both.
            for (style in listOf(GlassTabBarStyle.Segmented(dark), GlassTabBarStyle.Segmented(dark).copy(bar = calm.bar))) assertEquals(wanted, style.bubbleMaterial(), "dark $dark")
            assertEquals(!dark, wanted.lightAppearance)
            // What cannot be half one and half the other is the same in the thumb and in the lens.
            for (field in listOf(GlassStyle::profile, GlassStyle::restMap, GlassStyle::heldInkContinuous, GlassStyle::invertsWithBackdrop, GlassStyle::fallbackSurface))
                assertEquals(field.get(wanted.rest), field.get(wanted.lens), "dark $dark, ${field.name}")
        }
    }

    /** A bar takes its bubble for a control's where it rests as a plain colour: that is so of no tab bar. */
    @Test fun onlyAControlsBubbleRestsAsAPlainColour() {
        for (dark in listOf(true, false)) {
            assertTrue(GlassTabBarStyle.Segmented(dark).bubbleMaterial().restsPlain)
            for ((name, style) in listOf("Calm" to GlassTabBarStyle.Calm(dark), "a darker pill" to TestBars.darkerPill(dark), "V3" to TestBars.v3(dark),
                "capsule" to TestBars.capsule(dark), "default" to GlassTabBarStyle())) assertFalse(style.bubbleMaterial().restsPlain, "$name, dark $dark")
        }
    }

    // ---- A finger beside it ----------------------------------------------------------------------------

    @Test fun aFingerOnAnotherSegmentDoesNotReachTheBubble() = control { node ->
        val rest = node.bubble
        assertEquals(middle(0), rest.x!!, .5f)
        val at = Offset(middle(2), 22.5f)
        node.performTouchInput { down(at) }
        repeat(8) { wait(64); assertEquals(rest, node.bubble, "pressed for ${(it + 1) * 64} ms") }
        slide(node, at, Offset(middle(1), 22.5f))
        assertEquals(rest, node.bubble, "slid to the next segment")
        slide(node, Offset(middle(1), 22.5f), at)
        assertEquals(rest, node.bubble, "and back")
        assertEquals(emptyList<Int>(), calls, "nothing is selected yet")
        node.performTouchInput { up() }
        wait(1500)
        assertEquals(listOf(2), calls)
        assertEquals(middle(2), node.bubble.x!!, .5f, "it comes with the selection")
        assertEquals(0f, node.bubble.formation!!, "and rests")
    }

    /** Neither a gesture something else takes nor one the host declines moves it, then or later. */
    @Test fun aMarkThatSelectsNothingLeavesTheBubbleWhereItIs() {
        control { node ->
            val rest = node.bubble
            node.performTouchInput { down(Offset(middle(1), 22.5f)) }; wait(200)
            node.performTouchInput { cancel() }; wait(600)
            assertEquals(rest, node.bubble); assertEquals(emptyList<Int>(), calls)
        }
        declines = true
        control { node ->
            val rest = node.bubble
            node.performTouchInput { down(Offset(middle(1), 22.5f)) }; wait(64)
            node.performTouchInput { up() }
            repeat(12) { wait(64); assertEquals(rest, node.bubble, "${(it + 1) * 64} ms after a tap on a segment that is declined") }
            assertEquals(listOf(1), calls)
        }
    }

    // ---- A finger on it --------------------------------------------------------------------------------

    /** Held near its corner it grows where it lies, and up and down it does not go at all. */
    /** A pager beside it has moved on. The same change after a finger's lift is a trip with the bubble up. */
    @Test fun whatTheAppSelectsMovesThePlainThumb() = control { node ->
        val rest = node.bubble.width!!
        fun widest(): Float = (1..45).maxOf { mainClock.advanceTimeBy(16); waitForIdle(); node.bubble.width!! }
        selected = 2
        val plain = widest()
        assertEquals(middle(2), node.bubble.x!!, .5f)
        assertEquals(rest, plain, 1f, "it was lifted for the app")
        node.performTouchInput { down(Offset(middle(0), 22.5f)) }; wait(60)
        node.performTouchInput { up() }
        assertTrue(widest() > rest + 5f, "it was not lifted for a finger: this test would not see it")
    }

    @Test fun aHeldBubbleStaysWhereItIsAndIsCarriedFromThere() = control(first = 1) { node ->
        val rest = node.bubble
        val at = Offset(middle(1) + 42f, 2f)
        node.performTouchInput { down(at) }
        wait(600)
        val held = node.bubble
        assertTrue(held.held!!); assertTrue(held.formation!! > .99f)
        assertEquals(middle(1), held.x!!, .5f, "held 42 dp off its middle")
        // The segment's (300 - 4) / 3 and the 25 dp it is wider while held.
        assertEquals(98.67f + 25f, held.width!!, 1f)
        slide(node, at, at + Offset(30f, 150f))
        val carried = node.bubble
        assertEquals(middle(1) + 30f, carried.x!!, 1f, "carried 30 dp")
        assertEquals(rest.top, held.top); assertEquals(rest.top, carried.top, "and not down the page")
    }

    @Test fun pulledPastItsLastPlaceItGivesALittle() = control { node ->
        val at = Offset(middle(0), 22.5f)
        node.performTouchInput { down(at) }
        wait(400)
        slide(node, at, at - Offset(72f, 0f))
        assertEquals(9f, middle(0) - node.bubble.x!!, .6f)
        node.performTouchInput { up() }; wait(1500)
        assertEquals(middle(0), node.bubble.x!!, .5f)
    }

    /** It was taken 42 dp to the right of its middle: the finger is over the next segment long before the bubble is. */
    @Test fun itLandsOnTheSegmentItIsNearestToItself() {
        for ((carried, wanted) in listOf(35f to 0, 60f to 1, 170f to 2)) control { node ->
            val at = Offset(middle(0) + 42f, 22.5f)
            node.performTouchInput { down(at) }; wait(400)
            slide(node, at, at + Offset(carried, 0f))
            node.performTouchInput { up() }; wait(1500)
            assertEquals(listOf(wanted), calls, "carried $carried dp")
            assertEquals(middle(wanted), node.bubble.x!!, .5f, "carried $carried dp")
        }
    }

    @Test fun aBubbleCarriedToASegmentThatIsDeclinedGoesBack() {
        declines = true
        control { node ->
            val at = Offset(middle(0), 22.5f)
            node.performTouchInput { down(at) }; wait(400)
            slide(node, at, Offset(middle(1), 22.5f))
            node.performTouchInput { up() }; wait(2500)
            assertEquals(listOf(1), calls)
            assertEquals(middle(0), node.bubble.x!!, .5f); assertEquals(0f, node.bubble.formation!!)
        }
    }

    // ---- Right to left, less motion, ticks --------------------------------------------------------------

    /** The first segment is the rightmost. */
    @Test fun rightToLeftIsTheSameMirrored() = control(direction = LayoutDirection.Rtl) { node ->
        val rest = node.bubble
        assertEquals(middle(2), rest.x!!, .5f)
        node.performTouchInput { down(Offset(middle(0), 22.5f)) }; wait(400)
        assertEquals(rest, node.bubble)
        node.performTouchInput { up() }; wait(1500)
        assertEquals(listOf(2), calls); assertEquals(middle(0), node.bubble.x!!, .5f)
        node.performTouchInput { down(Offset(middle(0), 22.5f)) }; wait(400)
        slide(node, Offset(middle(0), 22.5f), Offset(middle(1), 22.5f))
        node.performTouchInput { up() }; wait(1500)
        assertEquals(listOf(2, 1), calls); assertEquals(middle(1), node.bubble.x!!, .5f)
    }

    @Test fun withLessMotionItIsNeverALensAndIsThereAtOnce() = control(motion = false) { node ->
        node.performTouchInput { down(Offset(middle(0), 22.5f)) }; wait(600)
        assertEquals(0f, node.bubble.formation!!); assertFalse(node.bubble.held!!)
        node.performTouchInput { up() }; wait(100)
        node.performTouchInput { down(Offset(middle(2), 22.5f)) }; wait(64)
        node.performTouchInput { up() }; wait(100)
        assertEquals(middle(2), node.bubble.x!!, .5f); assertEquals(0f, node.bubble.formation!!); assertEquals(0f, node.bubble.transit!!)
    }

    /** The bubble's own rule: a tick for each segment a finger brings it to, by a tap or carrying it, and none for the host's own change. */
    @Test fun aFingerThatChangesTheSegmentTicks() = control { node ->
        node.performTouchInput { down(Offset(middle(1), 22.5f)) }; wait(200)
        assertEquals(0, ticks.size, "a segment that is only marked")
        node.performTouchInput { up() }; wait(1500)
        assertEquals(listOf(HapticFeedbackType.SegmentTick), ticks)
        node.performTouchInput { down(Offset(middle(1), 22.5f)) }; wait(400)
        slide(node, Offset(middle(1), 22.5f), Offset(middle(2), 22.5f))
        assertEquals(2, ticks.size, "carried to the next")
        node.performTouchInput { up() }; wait(1500)
        selected = 0; wait(1500)
        assertEquals(2, ticks.size, "the host's own change")
    }

    // ---- Pixels ----------------------------------------------------------------------------------------

    private fun ComposeUiTest.picture(): PixelMap = onNodeWithTag("scene").captureToImage().toPixelMap()

    /** iOS 27: the label under a held thumb keeps its size and its colour, where a held tab's grows and lightens. */
    @Test fun theLabelUnderAHeldBubbleKeepsItsSizeAndColour() = control(density = 2f, first = 1, renderScale = 1f, item = { Box(Modifier.size(12.dp).background(Grey)) }) { node ->
        // The control's middle segment is the card's middle.
        fun PixelMap.label(): Pair<Int, Float> = (60 until 140).count { this[340, it].red > .65f } to this[340, 100].red
        val (high, colour) = picture().label()
        assertEquals(24, high, "the label at rest")
        node.performTouchInput { down(Offset(middle(1), 22.5f) * 2f) }; wait(700)
        assertTrue(node.bubble.formation!! > .99f)
        val (heldHigh, heldColour) = picture().label()
        assertTrue(heldHigh in 23..25, "held it is $heldHigh px high")
        assertEquals(colour, heldColour, .02f)
    }

    /**
     * A letter at the held bubble's rim is not drawn twice, once in the bubble and once beside it ("F|Facts"). The letters are strokes of pure red, green and blue, 3 dp wide:
     * a colour stays itself where the rim parts red, green and blue. Twice means two pieces, each of them most of a stroke, so that a stroke the rim cuts in two
     * is not counted. The bubble stands at seven places round the middle between two segments, where its ends pass over both labels.
     *
     * The clear capsule this control had until 30 December did it, and is asked first: a test that cannot see the fault there proves nothing.
     */
    @Test fun aLetterAtTheRimIsShownOnce() {
        val now = GlassTabBarStyle.Segmented()
        val before = GlassTabBarStyle(bar = now.bar, pill = now.pill, lens = GlassTabBarStyle.DefaultLens.copy(tint = Color.Transparent), height = now.height,
            contentPadding = now.contentPadding, pillInset = now.pillInset, lensOverflow = now.lensOverflow, lensExtraWidth = now.lensExtraWidth,
            lensInteraction = GlassInteraction(pressScale = 1f, illumination = 0f, gel = false), flingVelocity = now.flingVelocity, gel = 0f)
        val twiceBefore = lettersShownTwice(before)
        val twice = lettersShownTwice(now)
        println("LETTERS twice in the old capsule: $twiceBefore, in the bubble: $twice")
        assertTrue(twiceBefore.isNotEmpty(), "the old capsule shows no letter twice: this test does not see the fault")
        assertEquals(emptyList<String>(), twice)
    }

    private fun lettersShownTwice(style: GlassTabBarStyle): List<String> {
        val found = ArrayList<String>()
        control(density = 2f, style = style, renderScale = 1f, item = { Letters() }) { node ->
            var at = Offset(middle(0), 22.5f)
            node.performTouchInput { down(at * 2f) }; wait(500)
            for (share in listOf(.35f, .4f, .45f, .5f, .55f, .6f, .65f)) {
                val next = Offset(middle(0) + (middle(1) - middle(0)) * share, 22.5f)
                slide(node, at, next, density = 2f); at = next
                val p = picture()
                for (segment in 0..1) for ((hue, name) in listOf("red", "green", "blue").withIndex()) for (y in listOf(92, 100, 108)) {
                    // The card is 20 dp wider than the control on each side; a segment is (300 - 4) / 3 dp.
                    val from = ((20f + 2f + segment * 98.67f) * 2f).roundToInt(); val to = from + 197
                    var run = 0; var pieces = 0
                    for (x in from..to) {
                        val c = p[x, y]; val rgb = listOf(c.red, c.green, c.blue)
                        if (x < to && rgb[hue] - rgb.filterIndexed { i, _ -> i != hue }.max() > .3f) run++
                        else { if (run >= 4) pieces++; run = 0 }
                    }
                    if (pieces > 1) found += "$name of segment $segment, bubble at $share, row $y"
                }
            }
            node.performTouchInput { cancel() }; wait(100)
        }
        return found
    }

    @Composable private fun Letters() = Box(Modifier.size(42.dp, 14.dp).drawBehind {
        for ((i, colour) in listOf(Color.Red, Color.Green, Color.Blue).withIndex()) drawRect(colour, Offset(i * (size.width - 3.dp.toPx()) / 2f, 0f), Size(3.dp.toPx(), size.height))
    })

    private companion object {
        val Card = Color(44, 44, 45)
        val Grey = Color(200, 200, 200)
    }
}
