package com.wexpa.liquidglass.material3

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.GlassBubbleTrack
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The switch's and the slider's thumb as the library's one bubble: carried, put down, pulled past an end, and gone at rest. What a
 * finger may do is iOS's; that a disabled control, reduced motion and a host that declines leave it alone is authored.
 */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassHeldKnobTest {
    private val scale = 2f

    private class Thumb(val left: Float, val width: Float, val height: Float) { val centre get() = left + width / 2 }

    /** The thumb in dp, from the control's left. */
    private fun ComposeUiTest.thumb(control: String, tag: String = GlassKnobTestTag): Thumb {
        val on = onNodeWithTag(control).fetchSemanticsNode().boundsInRoot
        val b = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        return Thumb((b.left - on.left) / scale, b.width / scale, b.height / scale)
    }

    @Composable private fun Frame(direction: LayoutDirection = LayoutDirection.Ltr, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalDensity provides Density(scale), LocalLayoutDirection provides direction) {
            MaterialTheme(colorScheme = lightColorScheme()) { Box(Modifier.padding(20.dp)) { content() } }
        }
    }

    private fun run(test: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(600, 400, testTimeout = 4.minutes) { mainClock.autoAdvance = false; test() }

    /** A finger down at [x] dp of [control], then along by each of [ways] in steps of 2 dp, a frame each. */
    private fun ComposeUiTest.carry(control: String, x: Float, vararg ways: Float) {
        onNodeWithTag(control).performTouchInput { down(Offset(x * scale, center.y)) }
        mainClock.advanceTimeBy(200)
        for (way in ways) {
            val steps = (kotlin.math.abs(way) / 2f).toInt().coerceAtLeast(1)
            repeat(steps) {
                onNodeWithTag(control).performTouchInput { moveBy(Offset(way / steps * scale, 0f)) }
                mainClock.advanceTimeByFrame()
            }
        }
        // What a stop does to the bubble's width has run down by then.
        mainClock.advanceTimeBy(700)
    }

    private fun ComposeUiTest.lift(control: String) { onNodeWithTag(control).performTouchInput { up() }; mainClock.advanceTimeBy(2000) }

    // ---- switch ----

    @Test fun aFingerThatCarriesTheKnobAcrossSwitchesOnce() = run {
        var checked by mutableStateOf(false)
        val said = ArrayList<Boolean>()
        setContent { Frame { Switch(checked, { said += it; checked = it }, Modifier.testTag("sw")) } }
        mainClock.advanceTimeBy(100)
        carry("sw", 20.5f, 22f)
        val held = thumb("sw")
        assertEquals(42.5f, held.centre, 1f, "the knob is not under the finger")
        assertEquals(57.7f, held.width, 1.5f)
        assertEquals(emptyList(), said, "it switched before it was put down")
        lift("sw")
        assertEquals(listOf(true), said)
        assertEquals(24f, thumb("sw").left, .5f)
        assertEquals(37f, thumb("sw").width, .5f)
    }

    /** A list scrolls from under the finger that lies on a switch in it; what the finger does then is the list's. */
    @Test fun aFingerThatScrollsTheListSwitchesNothing() = run {
        val said = ArrayList<Boolean>()
        val scroll = ScrollState(0)
        setContent { Frame { Column(Modifier.height(120.dp).verticalScroll(scroll)) { Box(Modifier.size(80.dp)); Switch(false, { said += it }, Modifier.testTag("sw")); Box(Modifier.size(80.dp, 400.dp)) } } }
        mainClock.advanceTimeBy(100)
        val switch = onNodeWithTag("sw")
        switch.performTouchInput { down(Offset(20.5f * scale, center.y)) }
        repeat(15) { switch.performTouchInput { moveBy(Offset(0f, -4f * scale)) }; mainClock.advanceTimeByFrame() }
        assertTrue(scroll.value > 0, "the list did not scroll: this test would not see anything")
        repeat(20) { switch.performTouchInput { moveBy(Offset(2f * scale, 0f)) }; mainClock.advanceTimeByFrame() }
        val b = thumb("sw")
        assertEquals(2f, b.left, .5f, "it was carried"); assertEquals(37f, b.width, .5f)
        lift("sw")
        assertEquals(emptyList(), said)
    }

    /** Long after it was carried the app sets it back: a plain thumb travels. */
    @Test fun whatTheAppSetsAfterACarryIsNotLifted() = run {
        var checked by mutableStateOf(false)
        setContent { Frame { Switch(checked, { checked = it }, Modifier.testTag("sw")) } }
        mainClock.advanceTimeBy(100)
        carry("sw", 20.5f, 22f)
        lift("sw")
        assertTrue(checked)
        mainClock.advanceTimeBy(3000)
        checked = false
        val widths = List(40) { mainClock.advanceTimeByFrame(); thumb("sw").width }
        assertTrue(widths.max() < 38f, "it was lifted: $widths")
        assertEquals(2f, thumb("sw").left, .5f)
    }

    @Test fun aFingerThatComesBackSwitchesNothing() = run {
        val said = ArrayList<Boolean>()
        setContent { Frame { Switch(false, { said += it }, Modifier.testTag("sw")) } }
        mainClock.advanceTimeBy(100)
        carry("sw", 20.5f, 22f, -22f)
        lift("sw")
        assertEquals(emptyList(), said, "neither the carrying nor a click may switch it")
        assertEquals(2f, thumb("sw").left, .5f)
    }

    @Test fun aHostThatDeclinesGetsTheKnobBack() = run {
        var asked = 0
        setContent { Frame { Switch(false, { asked++ }, Modifier.testTag("sw")) } }
        mainClock.advanceTimeBy(100)
        carry("sw", 20.5f, 22f)
        lift("sw")
        assertEquals(1, asked)
        assertEquals(2f, thumb("sw").left, .5f)
    }

    /** Right to left, off is at the right end and on at the left. */
    @Test fun rightToLeftTheKnobIsCarriedTheOtherWay() = run {
        var checked by mutableStateOf(false)
        val said = ArrayList<Boolean>()
        setContent { Frame(LayoutDirection.Rtl) { Switch(checked, { said += it; checked = it }, Modifier.testTag("sw")) } }
        mainClock.advanceTimeBy(100)
        assertEquals(24f, thumb("sw").left, .5f, "off, right to left")
        carry("sw", 42.5f, -22f)
        lift("sw")
        assertEquals(listOf(true), said)
        assertEquals(2f, thumb("sw").left, .5f, "on, right to left")
    }

    @Test fun aDisabledSwitchIsNotCarried() = run {
        val said = ArrayList<Boolean>()
        setContent { Frame { Switch(false, { said += it }, Modifier.testTag("sw"), enabled = false) } }
        mainClock.advanceTimeBy(100)
        carry("sw", 20.5f, 22f)
        val b = thumb("sw")
        assertEquals(37f, b.width, .5f); assertEquals(2f, b.left, .5f)
        lift("sw")
        assertEquals(emptyList(), said)
    }

    /** What it carries is shown once, at rest and held. */
    @Test fun theKnobKeepsItsContent() = run {
        setContent { Frame { Switch(true, {}, Modifier.testTag("sw"), thumbContent = { Box(Modifier.testTag("content").size(10.dp)) }) } }
        mainClock.advanceTimeBy(100)
        fun middle() = onNodeWithTag("content", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.x
        val rest = middle()
        carry("sw", 42.5f)
        assertEquals(rest, middle(), 1f)
    }

    /** Reduced motion: nothing grows and nothing travels, and a finger still switches it. */
    @Test fun withReducedMotionTheKnobStaysPlainAndIsStillCarried() = run {
        var on by mutableStateOf(false)
        val source = MutableInteractionSource()
        setContent {
            Frame {
                GlassBubbleTrack(
                    place = { if (on) 1f else 0f }, stops = 2, rest = KnobSpec.Knob, held = KnobSpec.Held, give = KnobSpec.Give, color = Color.White,
                    holds = source, modifier = Modifier.testTag("sw").size(KnobSpec.SwitchTrackWidth, KnobSpec.SwitchTrackHeight), onCarried = { on = it == 1 },
                    motionEnabled = false, thumb = { plain -> SwitchKnob(true, plain, null) },
                ) { }
            }
        }
        mainClock.advanceTimeBy(100)
        carry("sw", 20.5f, 22f)
        assertEquals(37f, thumb("sw").width, .5f)
        assertEquals(24f, thumb("sw").left, .5f, "it is not where the finger has it")
        lift("sw")
        assertTrue(on)
        on = false
        mainClock.advanceTimeByFrame(); mainClock.advanceTimeByFrame()
        assertEquals(2f, thumb("sw").left, .5f, "it travelled")
    }

    // ---- slider ----

    /** The thumb's middle on a slider 200 dp wide. The tag is on a box of that width: a tag on the slider itself reads a box that begins 10 dp further left. */
    private fun at(value: Float) = 18.5f + value * 163f

    @Test fun aHeldSliderThumbFollowsTheValueAndRestsThere() = run {
        var value by mutableFloatStateOf(.25f)
        setContent { Frame { Box(Modifier.width(200.dp).testTag("sl")) { Slider(value, { value = it }, Modifier.width(200.dp)) } } }
        mainClock.advanceTimeBy(100)
        assertEquals(at(.25f), thumb("sl", SliderThumbTestTag).centre, .6f)
        carry("sl", at(.25f), 80f)
        assertTrue(value > .5f, "Material did not move the value: $value")
        val held = thumb("sl", SliderThumbTestTag)
        assertEquals(at(value), held.centre, 1f, "the bubble is not at the value")
        assertEquals(57.7f, held.width, 1.5f); assertEquals(38.3f, held.height, 1.5f)
        val left = value
        lift("sl")
        val rest = thumb("sl", SliderThumbTestTag)
        assertEquals(left, value, 1e-4f)
        assertEquals(at(value), rest.centre, .6f)
        assertEquals(37f, rest.width, .5f); assertEquals(24f, rest.height, .5f)
    }

    /** A slider that shares its row with its own number gets shorter while it is held. */
    @Test fun aSliderThatGetsShorterInAHoldKeepsItsBubble() = run {
        var value by mutableFloatStateOf(0f)
        val long = 200.dp; val short = 188.dp
        setContent { Frame { Box(Modifier.width(long).testTag("sl")) { Slider(value, { value = it }, Modifier.width(if (value > .3f) short else long)) } } }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("sl").performTouchInput { down(Offset(at(0f) * scale, center.y)) }
        mainClock.advanceTimeBy(400)
        val seen = List(45) { onNodeWithTag("sl").performTouchInput { moveBy(Offset(2f * scale, 0f)) }; mainClock.advanceTimeByFrame(); thumb("sl", SliderThumbTestTag) }
        assertTrue(value > .4f, "it never got shorter: $value")
        val steps = seen.zipWithNext { a, b -> b.centre - a.centre }
        assertTrue(steps.min() > -6f, "the thumb jumped back: $steps")
        assertTrue(seen.drop(5).minOf { it.width } > 45f, "the bubble went away: ${seen.map { it.width }}")
        mainClock.advanceTimeBy(700)
        val held = thumb("sl", SliderThumbTestTag)
        assertEquals(57.7f, held.width, 1.5f); assertEquals(18.5f + value * 151f, held.centre, 1f)
        lift("sl")
        assertEquals(37f, thumb("sl", SliderThumbTestTag).width, .5f)
    }

    /** A player's position moves a slider in every frame: the thumb is there at once and never becomes a bubble. */
    @Test fun aValueSetByTheAppMovesThePlainThumbAtOnce() = run {
        var value by mutableFloatStateOf(0f)
        setContent { Frame { Box(Modifier.width(200.dp).testTag("sl")) { Slider(value, {}, Modifier.width(200.dp)) } } }
        mainClock.advanceTimeBy(100)
        for (i in 1..20) {
            value = i / 20f
            mainClock.advanceTimeByFrame()
            val b = thumb("sl", SliderThumbTestTag)
            assertEquals(at(value), b.centre, .6f, "at $value")
            assertEquals(37f, b.width, .5f)
        }
    }

    @Test fun rightToLeftTheSliderThumbIsCountedFromTheRight() = run {
        var value by mutableFloatStateOf(.25f)
        setContent { Frame(LayoutDirection.Rtl) { Box(Modifier.width(200.dp).testTag("sl")) { Slider(value, { value = it }, Modifier.width(200.dp)) } } }
        mainClock.advanceTimeBy(100)
        assertEquals(200f - at(.25f), thumb("sl", SliderThumbTestTag).centre, .6f)
        carry("sl", 200f - at(.25f), -60f)
        assertTrue(value > .4f, "to the left is more: $value")
        assertEquals(200f - at(value), thumb("sl", SliderThumbTestTag).centre, 1f)
    }

    @Test fun aDisabledSliderStaysPlain() = run {
        setContent { Frame { Box(Modifier.width(200.dp).testTag("sl")) { Slider(.5f, {}, Modifier.width(200.dp), enabled = false) } } }
        mainClock.advanceTimeBy(100)
        carry("sl", 100f, 40f)
        val b = thumb("sl", SliderThumbTestTag)
        assertEquals(at(.5f), b.centre, .6f); assertEquals(37f, b.width, .5f)
    }

    /** 59 dp past the end: the bubble 9.3 dp past its place, its track half as thick (iOS 27.4). */
    @Test fun aFingerPastTheEndTakesTheBubbleAndThinsTheTrack() = run {
        var value by mutableFloatStateOf(1f)
        val colors = @Composable { SliderDefaults.colors(activeTrackColor = Color.Red, inactiveTrackColor = Color.Blue) }
        setContent {
            Frame { Box(Modifier.background(Color.Black).width(200.dp).testTag("sl")) { Slider(value, { value = it }, Modifier.width(200.dp), colors = colors()) } }
        }
        mainClock.advanceTimeBy(100)
        fun thickness() = onNodeWithTag("sl").captureToImage().toPixelMap().let { p -> (0 until p.height).count { p[p.width / 4, it].red > .8f } } / scale
        assertEquals(6f, thickness(), .5f)
        carry("sl", at(1f), 59f)
        assertEquals(1f, value)
        assertEquals(at(1f) + 9.3f, thumb("sl", SliderThumbTestTag).centre, .7f)
        assertEquals(3f, thickness(), .75f)
        lift("sl")
        assertEquals(at(1f), thumb("sl", SliderThumbTestTag).centre, .6f)
        assertEquals(6f, thickness(), .5f)
    }

    /** The outer half of a thumb that is at its end lies past its last place. Touched there and held still, it stays. */
    @Test fun aThumbTouchedOnItsOuterHalfStaysWhereItIs() = run {
        setContent { Frame { Box(Modifier.width(200.dp).testTag("sl")) { Slider(1f, {}, Modifier.width(200.dp)) } } }
        mainClock.advanceTimeBy(100)
        carry("sl", at(1f) + 14f, 0f)
        assertEquals(at(1f), thumb("sl", SliderThumbTestTag).centre, .6f)
    }

    // ---- what it costs ----

    private class Layers(private val real: GraphicsContext) : GraphicsContext by real {
        var made = 0
        var given = 0
        override fun createGraphicsLayer(): GraphicsLayer { made++; return real.createGraphicsLayer() }
        override fun releaseGraphicsLayer(layer: GraphicsLayer) { given++; real.releaseGraphicsLayer(layer) }
        val now get() = made - given
    }

    private fun layers(content: @Composable () -> Unit, look: ComposeUiTest.(Layers) -> Unit) = run {
        lateinit var layers: Layers
        setContent {
            val real = LocalGraphicsContext.current
            layers = remember { Layers(real) }
            CompositionLocalProvider(LocalGraphicsContext provides layers) {
                Frame { Scaffold { _ -> Column(Modifier.fillMaxSize()) { content() } } }
            }
        }
        mainClock.advanceTimeBy(500)
        look(layers)
    }

    /** Glass cannot be drawn without layers to record into: twenty resting switches have none, and a held one gives all of its own back. */
    @Test fun restingSwitchesHaveNoGlass() {
        var without = 0
        layers({}) { without = it.made }
        layers({ repeat(20) { i -> Switch(i % 2 == 0, {}, Modifier.testTag("sw$i")) } }) { layers ->
            assertEquals(without, layers.made, "a resting switch made a layer")
            val rest = layers.now
            onNodeWithTag("sw0").performTouchInput { down(center) }
            mainClock.advanceTimeBy(400)
            assertTrue(layers.now > rest, "a held switch has no glass: this test would not see any")
            onNodeWithTag("sw0").performTouchInput { up() }
            mainClock.advanceTimeBy(3000)
            assertEquals(rest, layers.now, "the bubble left something behind")
        }
    }

    @Test fun aSliderHasGlassOnlyWhileItIsHeld() {
        var value by mutableFloatStateOf(.5f)
        layers({ Box(Modifier.width(200.dp).testTag("sl")) { Slider(value, {}, Modifier.width(200.dp)) } }) { layers ->
            val rest = layers.made
            val held = layers.now
            repeat(10) { value += .02f; mainClock.advanceTimeByFrame() }
            assertEquals(rest, layers.made, "a value set by the app made a layer")
            onNodeWithTag("sl").performTouchInput { down(center) }
            mainClock.advanceTimeBy(400)
            assertTrue(layers.now > held, "a held slider has no glass: this test would not see any")
            onNodeWithTag("sl").performTouchInput { up() }
            mainClock.advanceTimeBy(3000)
            assertEquals(held, layers.now, "the bubble left something behind")
        }
    }
}
