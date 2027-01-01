@file:OptIn(ExperimentalTestApi::class)

package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A stepped slider has a dot under its track at every step, as iOS 27.4 draws them: 3 dp wide, 8.5 dp below, .12 of white in the dark. */
class GlassSliderDotsTest {
    private val scale = 4f

    private fun shoot(dark: Boolean, steps: Int, colors: @Composable () -> SliderColors? = { null }): PixelMap {
        lateinit var pixels: PixelMap
        runDesktopComposeUiTest(1280, 400, testTimeout = 4.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(scale)) {
                    MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                        Scaffold { _ -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            val own = colors()
                            if (own == null) Slider(0f, {}, Modifier.width(260.dp), steps = steps) else Slider(0f, {}, Modifier.width(260.dp), steps = steps, colors = own)
                        } }
                    }
                }
            }
            waitForIdle()
            pixels = onRoot().captureToImage().toPixelMap()
        }
        return pixels
    }

    /** The places, across, where [with] differs from [without] at the dots' height. */
    private fun dots(with: PixelMap, without: PixelMap): List<IntRange> {
        val y = (with.height / 2f + 8.5f * scale).roundToInt()
        val out = mutableListOf<IntRange>()
        for (x in 0 until with.width) if (abs(with[x, y].green - without[x, y].green) > .04f) {
            val run = out.lastOrNull()
            if (run != null && run.last == x - 1) out[out.lastIndex] = run.first..x else out += x..x
        }
        return out
    }

    @Test fun aDotMarksEveryStep() {
        for (dark in listOf(true, false)) {
            val plain = shoot(dark, 0)
            val stepped = shoot(dark, 5)
            val dots = dots(stepped, plain)
            println("SLIDER_DOTS dark=$dark $dots")
            // Seven places; the thumb rests on the first and covers its dot.
            assertEquals(6, dots.size, "dark=$dark: $dots")
            for (dot in dots) assertTrue(dot.count() / scale in 2.4f..3.4f, "dark=$dark: a dot ${dot.count() / scale} dp wide")
            val gaps = dots.zipWithNext { a, b -> (b.first - a.first) / scale }
            for (gap in gaps) assertTrue(abs(gap - gaps.average()) < .6f, "dark=$dark: uneven gaps $gaps")
            val x = (dots[2].first + dots[2].last) / 2
            val y = (stepped.height / 2f + 8.5f * scale).roundToInt()
            val from = plain[x, y].green
            val strength = (stepped[x, y].green - from) / ((if (dark) 1f else 0f) - from)
            assertTrue(abs(strength - .12f) < .02f, "dark=$dark: strength $strength")
        }
    }

    /** Colours for the track alone leave the dots iOS's; a tick colour of the app's own is taken. */
    @Test fun anAppsOwnColours() {
        fun strength(tick: Color?): Float {
            val colors: @Composable () -> SliderColors = { if (tick == null) SliderDefaults.colors(activeTrackColor = Color.Red) else SliderDefaults.colors(inactiveTickColor = tick) }
            val plain = shoot(true, 0, colors)
            val stepped = shoot(true, 5, colors)
            val dot = dots(stepped, plain)[2]
            val x = (dot.first + dot.last) / 2
            val y = (stepped.height / 2f + 8.5f * scale).roundToInt()
            return (stepped[x, y].green - plain[x, y].green) / (1f - plain[x, y].green)
        }
        assertTrue(abs(strength(null) - .12f) < .02f, "with a track colour: ${strength(null)}")
        assertTrue(strength(Color.White) > .95f, "with a white tick colour: ${strength(Color.White)}")
    }

    @Test fun dotsThatWouldRunTogetherAreLeftOut() {
        assertEquals(emptyList<IntRange>(), dots(shoot(true, 99), shoot(true, 0)))
    }
}
