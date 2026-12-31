package com.wexpa.liquidglass.material3

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
class ProbeSliderFrameTest {
    private val scale = 3f

    /** A finger that rests [still] frames of 16 ms and then goes up [speed] dp a frame. */
    private fun probe(still: Int, speed: Float, control: String) = runDesktopComposeUiTest(600, 450, testTimeout = 8.minutes) {
        mainClock.autoAdvance = false
        val source = MutableInteractionSource()
        val seen = ArrayList<String>()
        var frame = 0
        val scroll = ScrollState(0)
        var value by mutableStateOf(.5f)
        setContent {
            LaunchedEffect(Unit) { source.interactions.collect { i: Interaction -> seen += "${i::class.simpleName}@$frame" } }
            CompositionLocalProvider(LocalDensity provides Density(scale)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Box(Modifier.size(200.dp, 150.dp)) {
                        Column(Modifier.verticalScroll(scroll)) {
                            Box(Modifier.size(200.dp, 90.dp))
                            if (control == "slider") Slider(value, { value = it }, Modifier.width(160.dp).testTag("c"), interactionSource = source)
                            else Switch(false, {}, Modifier.testTag("c"), interactionSource = source)
                            Box(Modifier.size(200.dp, 600.dp))
                        }
                    }
                }
            }
        }
        mainClock.advanceTimeBy(600)
        val tag = if (control == "slider") SliderThumbTestTag else GlassKnobTestTag
        val widths = ArrayList<String>()
        onNodeWithTag("c").performTouchInput { down(center) }
        repeat(24) { n ->
            frame = n + 1
            if (speed != 0f && n >= still) onNodeWithTag("c").performTouchInput { moveBy(Offset(0f, -speed * scale), delayMillis = 0) }
            mainClock.advanceTimeByFrame()
            val b = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            widths += "%.1f".format(b.width / scale)
        }
        println("PROBE $control still=$still speed=$speed max=${widths.maxOf { it.toFloat() }} interactions=$seen scrolled=${scroll.value} value=$value widths=$widths")
    }

    @Test fun slider() {
        probe(0, 0f, "slider")
        for (speed in listOf(1f, 2f, 4f, 8f, 16f)) probe(0, speed, "slider")
        for (still in 1..6) probe(still, 8f, "slider")
    }
    @Test fun switch() { probe(0, 0f, "switch"); probe(0, 4f, "switch") }
}
