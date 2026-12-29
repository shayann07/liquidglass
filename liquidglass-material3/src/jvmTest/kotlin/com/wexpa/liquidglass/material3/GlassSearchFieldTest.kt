package com.wexpa.liquidglass.material3

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** The search field answers a finger like the glass buttons do (29 December 2026), and is still a text field. */
@OptIn(ExperimentalTestApi::class)
class GlassSearchFieldTest {
    @Test fun theFieldPressesAndPullsAndStillTakesText() = runDesktopComposeUiTest(390, 400, testTimeout = 4.minutes) {
        var active by mutableStateOf(false); var query by mutableStateOf("")
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) { MaterialTheme(darkColorScheme()) {
                Scaffold(Modifier.size(390.dp, 400.dp)) { _ ->
                    Canvas(Modifier.fillMaxSize()) { for (i in 0..66) drawRect(if (i % 2 == 0) Color(0xFFE8A050) else Color(0xFF204060), Offset(0f, i * 6f), Size(size.width, 6f)) }
                    SearchBar(query, { query = it }, {}, active, { active = it }, Modifier.padding(top = 150.dp)) { Text("Result") }
                }
            } }
        }
        fun run(millis: Int) { repeat(millis / 50) { mainClock.advanceTimeBy(50); waitForIdle() } }
        fun picture(): PixelMap = onRoot().captureToImage().toPixelMap()
        /** How much a patch just outside the resting field has changed. */
        fun change(a: PixelMap, b: PixelMap, x: IntRange, y: IntRange): Float = x.flatMap { i -> y.map { j -> abs(a[i, j].red - b[i, j].red) } }.average().toFloat()
        /** The first row that is not as it was at rest, over the field's middle: how far up it reaches. */
        fun top(rest: PixelMap, now: PixelMap): Int = (120..200).first { j -> (150..250).any { i -> abs(rest[i, j].red - now[i, j].red) > .02f } }
        run(600)
        val field = onNode(hasSetTextAction()); val middle = 150f + 8f + 24f
        val rest = picture()
        onRoot().performTouchInput { down(Offset(200f, middle)) }; run(500)
        val held = picture()
        val wider = change(rest, held, 13..15, 172..192)
        assertTrue(wider > .04f, "held, the field does not reach past its edge: $wider")
        for (i in 1..10) { onRoot().performTouchInput { moveTo(Offset(200f, middle - 12f * i)) }; mainClock.advanceTimeBy(16) }
        run(500)
        val pulled = picture()
        // A surface this wide stretches as an iOS menu does: 120 dp up make it about 3 dp taller ([GlassFreePullSoftStartSurfaceDp]), not as much as a button.
        println("wider $wider, top held ${top(rest, held)}, pulled ${top(rest, pulled)}")
        assertTrue(top(rest, pulled) <= top(rest, held) - 1, "pulled up, the field does not reach up: from ${top(rest, held)} to ${top(rest, pulled)}")
        onRoot().performTouchInput { up() }; run(1500)
        field.performTouchInput { click() }; run(600)
        assertTrue(active, "a tap opens the search")
        field.performTextInput("Io"); run(100)
        assertEquals("Io", query)
    }
}
