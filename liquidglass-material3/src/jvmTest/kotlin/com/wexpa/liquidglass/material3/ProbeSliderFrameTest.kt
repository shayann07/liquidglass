package com.wexpa.liquidglass.material3

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.GlassBubbleTrack
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import kotlin.math.abs
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class ProbeSliderFrameTest {
    private val scale = 3f

    private fun ComposeUiTest.size(tag: String) = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.let { "%.1fx%.1f".format(it.width / scale, it.height / scale) }

    private fun ComposeUiTest.picture() = onRoot().captureToImage().toPixelMap().let { p -> FloatArray(p.width * p.height) { val c = p[it % p.width, it / p.width]; c.red * 255 + c.green * 255 + c.blue * 255 } }

    private fun differ(a: FloatArray, b: FloatArray) = a.indices.count { abs(a[it] - b[it]) > 9f }

    private fun name(i: Interaction) = i::class.simpleName

    private fun probe(case: String, glass: Boolean, control: String, scroll: ScrollState? = null, moveDp: Float = 0f, frames: Int = 14) =
        runDesktopComposeUiTest(900, 450, testTimeout = 8.minutes) {
            mainClock.autoAdvance = false
            val source = MutableInteractionSource()
            val seen = ArrayList<String>()
            var frame = 0
            var value by mutableStateOf(.5f)
            var checked by mutableStateOf(false)
            val tag = if (control == "switch") GlassKnobTestTag else SliderThumbTestTag
            @Composable fun it() {
                when (control) {
                    "slider" -> Slider(value, { v -> value = v }, Modifier.width(160.dp).testTag("c"), interactionSource = source)
                    "switch" -> Switch(checked, { v -> checked = v }, Modifier.testTag("c"), interactionSource = source)
                    else -> GlassBubbleTrack(
                        place = { .5f }, stops = if (control == "bare") 0 else 3, rest = if (control == "bare") KnobSpec.Knob else androidx.compose.ui.unit.DpSize(56.dp, 41.dp),
                        held = if (control == "bare") KnobSpec.Held else androidx.compose.ui.unit.DpSize(72.dp, 57.dp), give = KnobSpec.Give, color = Color.White, holds = source,
                        modifier = Modifier.size(if (control == "bare") 160.dp else 180.dp, if (control == "bare") 28.dp else 45.dp).testTag("c"),
                        thumb = { _ -> Box(Modifier.testTag(SliderThumbTestTag).background(Color.White)) }, under = { _ -> },
                    )
                }
            }
            setContent {
                LaunchedEffect(Unit) { source.interactions.collect { i -> seen += "${name(i)}@$frame" } }
                CompositionLocalProvider(LocalDensity provides Density(scale)) {
                    MaterialTheme(colorScheme = darkColorScheme()) {
                        val body: @Composable () -> Unit = {
                            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xFFE35D6A), Color(0xFF3CC47C), Color(0xFF4C8DF6)))), contentAlignment = Alignment.TopCenter) {
                                if (scroll == null) Box(Modifier.padding(top = 40.dp)) { it() }
                                else Column(Modifier.verticalScroll(scroll)) { Box(Modifier.size(200.dp, 40.dp)); it(); Box(Modifier.size(200.dp, 600.dp)) }
                            }
                        }
                        if (glass) Scaffold(Modifier.size(300.dp, 150.dp)) { _ -> body() } else Box(Modifier.size(300.dp, 150.dp)) { body() }
                    }
                }
            }
            mainClock.advanceTimeBy(600)
            val rest = size(tag)
            val before = if (glass) picture() else null
            val sizes = ArrayList<String>()
            val pixels = ArrayList<Int>()
            val start = mainClock.currentTime
            onNodeWithTag("c").performTouchInput { down(center) }
            sizes += size(tag)
            repeat(frames) { n ->
                frame = n + 1
                if (moveDp != 0f) onNodeWithTag("c").performTouchInput { moveBy(Offset(0f, moveDp * scale)) }
                mainClock.advanceTimeByFrame()
                sizes += size(tag)
                if (before != null) pixels += differ(before, picture())
            }
            println("PROBE $case glass=$glass rest=$rest start=$start frameMs=${(mainClock.currentTime - start) / frames.toFloat()} interactions=$seen value=$value scrolled=${scroll?.value}")
            println("PROBE $case glass=$glass sizes=$sizes")
            if (before != null) println("PROBE $case glass=$glass pixels=$pixels")
        }

    @Test fun slider() { probe("slider", false, "slider"); probe("slider", true, "slider") }
    @Test fun sliderInAScroll() { probe("sliderScrollStill", false, "slider", ScrollState(0)); probe("sliderScrollStill", true, "slider", ScrollState(0)) }
    @Test fun sliderScrollStarts() {
        for (move in listOf(-3f, -8f, -20f)) { probe("sliderScrollStarts$move", false, "slider", ScrollState(0), move, 24); probe("sliderScrollStarts$move", true, "slider", ScrollState(0), move, 24) }
    }
    @Test fun others() {
        probe("switch", false, "switch", frames = 30); probe("switch", true, "switch", frames = 30)
        probe("segment", false, "segment", frames = 30); probe("segment", true, "segment", frames = 30)
        probe("bare", false, "bare")
    }
    @Test fun emitted() {
        // A press handed straight to the track, without Material's detector.
        runDesktopComposeUiTest(600, 200, testTimeout = 4.minutes) {
            mainClock.autoAdvance = false
            val source = MutableInteractionSource()
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(scale)) {
                    Box(Modifier.padding(30.dp)) {
                        GlassBubbleTrack(place = { .5f }, stops = 0, rest = KnobSpec.Knob, held = KnobSpec.Held, give = KnobSpec.Give, color = Color.White, holds = source,
                            modifier = Modifier.size(160.dp, 28.dp), thumb = { _ -> Box(Modifier.testTag(SliderThumbTestTag)) }, under = { _ -> })
                    }
                }
            }
            mainClock.advanceTimeBy(600)
            check(source.tryEmit(PressInteraction.Press(Offset(10f, 10f))))
            val sizes = ArrayList<String>().also { it += size(SliderThumbTestTag) }
            repeat(14) { mainClock.advanceTimeByFrame(); sizes += size(SliderThumbTestTag) }
            println("PROBE emitted sizes=$sizes")
        }
    }
}
