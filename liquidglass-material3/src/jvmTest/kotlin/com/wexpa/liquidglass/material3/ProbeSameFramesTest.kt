package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

/** Temporary: a number for every frame of a held and a tapped switch and segment, to compare two sources. */
@OptIn(ExperimentalTestApi::class)
class ProbeSameFramesTest {
    private fun trace(control: String, upAt: Int) = runDesktopComposeUiTest(600, 300, testTimeout = 8.minutes) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Scaffold(Modifier.size(300.dp, 150.dp)) { _ ->
                        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xFFE35D6A), Color(0xFF3CC47C), Color(0xFF4C8DF6)))), contentAlignment = Alignment.Center) {
                            var on by remember { mutableStateOf(false) }
                            var at by remember { mutableStateOf(0) }
                            if (control == "switch") Switch(on, { on = it }, Modifier.testTag("c"))
                            else SingleChoiceSegmentedButtonRow(Modifier.width(240.dp).testTag("c")) {
                                repeat(3) { i -> SegmentedButton(at == i, { at = i }, SegmentedButtonDefaults.itemShape(i, 3)) { Text("Item $i") } }
                            }
                        }
                    }
                }
            }
        }
        mainClock.advanceTimeBy(600)
        val frames = ArrayList<Int>()
        fun shoot() { val i = onRoot().captureToImage().toAwtImage(); frames += i.getRGB(0, 0, i.width, i.height, null, 0, i.width).contentHashCode() }
        onNodeWithTag("c").performTouchInput { down(center + androidx.compose.ui.geometry.Offset(if (control == "segment") -160f else 0f, 0f)) }
        repeat(40) { n ->
            if (n == upAt) onNodeWithTag("c").performTouchInput { up() }
            mainClock.advanceTimeByFrame(); shoot()
        }
        println("FRAMES $control upAt=$upAt different=${frames.toSet().size} $frames")
    }

    @Test fun switchHeld() = trace("switch", 30)
    @Test fun switchTapped() = trace("switch", 4)
    @Test fun segmentHeld() = trace("segment", 30)
    @Test fun segmentTapped() = trace("segment", 4)
}
