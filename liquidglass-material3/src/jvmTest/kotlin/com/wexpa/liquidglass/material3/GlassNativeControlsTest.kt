package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The resting slider and switch against iOS 27's own (#205, #247), rendered at iOS's 3 px per point on iOS's ground.
 *
 * Dark: two native sliders in Settings (lossless 1170 x 2532 stills, build 24A5430a, at rest on a (28, 28, 30) card). Both
 * read the same: a 111 x 72 px thumb (37 x 24 dp), an 18 px track (6 dp), thumb flush with the track's ends at 0 and 1.
 * Light: Safari's switch and slider on iOS 27 (`Ctl-safari-controls-light`), colours only, their sizes are web sizes.
 * Frames are Skia software renders from the desktop test host, not device captures.
 */
@OptIn(ExperimentalTestApi::class)
class GlassNativeControlsTest {
    private val out = File("build/reports/atlas/native-controls").apply { mkdirs() }
    private val label = System.getenv("ATLAS_LABEL") ?: "after"
    private val card = Color(28, 28, 30)

    /** [content] centred on [ground], 900 x 240 px at 3 px per dp. */
    private fun shoot(name: String, dark: Boolean, ground: Color, content: @Composable () -> Unit): PixelMap {
        lateinit var px: PixelMap
        runDesktopComposeUiTest(900, 240, testTimeout = 4.minutes) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        Box(Modifier.fillMaxSize().background(ground), contentAlignment = Alignment.Center) { content() }
                    }
                }
            }
            mainClock.advanceTimeBy(1000)
            val image = onRoot().captureToImage()
            ImageIO.write(image.toAwtImage(), "png", File(out, "$label-$name.png"))
            px = image.toPixelMap()
        }
        return px
    }

    private fun rgb(c: Color) = Triple((c.red * 255).roundToInt(), (c.green * 255).roundToInt(), (c.blue * 255).roundToInt())
    private fun Color.isWhite() = minOf(red, green, blue) > .97f
    private fun differs(a: Color, b: Color) = maxOf(kotlin.math.abs(a.red - b.red), kotlin.math.abs(a.green - b.green), kotlin.math.abs(a.blue - b.blue)) * 255 > 12

    private fun assertRgb(expected: Triple<Int, Int, Int>, actual: Color, tolerance: Int, what: String) {
        val a = rgb(actual)
        assertTrue(maxOf(kotlin.math.abs(a.first - expected.first), kotlin.math.abs(a.second - expected.second), kotlin.math.abs(a.third - expected.third)) <= tolerance,
            "$what: $a, measured $expected +-$tolerance")
    }

    @Test fun aDarkSliderHasTheNativeThumbAndTrack() {
        val px = shoot("slider-dark", dark = true, ground = card) { Slider(.5f, {}, Modifier.width((778f / 3f).dp)) }
        val y = px.height / 2
        val white = (0 until px.width).filter { px[it, y].isWhite() }
        val rows = (0 until px.height).filter { px[px.width / 2, it].isWhite() }
        val track = (0 until px.height).filter { differs(px[700, it], card) }
        val span = (0 until px.width).filter { differs(px[it, y], card) }
        val below = (1..30 step 3).map { k -> rgb(px[px.width / 2, rows.last() + k]).first }
        println("NATIVE thumb ${white.size} x ${rows.size} track ${track.size} span ${span.first()}..${span.last()} unfilled ${rgb(px[700, y])} below the thumb $below")
        assertEquals(111f, white.size.toFloat(), 2f, "thumb width in px (measured 111)")
        assertEquals(72f, rows.size.toFloat(), 2f, "thumb height in px (measured 72)")
        assertEquals(18f, track.size.toFloat(), 1f, "track thickness in px (measured 18)")
        assertEquals(778f, (span.last() - span.first() + 1).toFloat(), 3f, "track length in px (measured 778)")
        assertRgb(Triple(51, 51, 53), px[700, y], 2, "unfilled track on the (28, 28, 30) card")
    }

    /** iOS's thumb hardly shades the card: 28.7 -> 26.7 just under it, back within a level by 9 px. */
    @Test fun theDarkThumbsShadowIsAsFaintAsTheNativeOne() {
        val px = shoot("slider-dark-shadow", dark = true, ground = card) { Slider(.5f, {}, Modifier.width((778f / 3f).dp)) }
        val bottom = (0 until px.height).last { px[px.width / 2, it].isWhite() }
        for (k in 3..30 step 3) assertEquals(if (k <= 7) 26.7f else 28f, px[px.width / 2, bottom + k].red * 255f, 2f, "$k px under the thumb")
        // Beside it, on the filled track: percent darker than the fill far from the thumb. The earlier 2 dp elevation shadow
        // read 8.5, 3.4, 1.5, 0.5 and 0.
        val y = px.height / 2
        val left = (0 until px.width).first { px[it, y].isWhite() }
        fun fill(x: Int) = (y - 5..y + 5).sumOf { (px[x, it].red + px[x, it].green + px[x, it].blue).toDouble() }
        val far = fill(left - 60)
        val measured = listOf(5.0, 3.9, 3.3, 2.5, 1.9, 1.1, .8, .8, .6, .3)
        val ours = measured.indices.map { 100 * (1 - fill(left - 1 - 3 * it) / far) }
        println("NATIVE shadow beside the thumb $ours")
        for (i in measured.indices) assertEquals(measured[i], ours[i], 1.0, "percent darker ${1 + 3 * i} px beside the thumb: $ours")
    }

    @Test fun aLightSlidersUnfilledTrackIsTheMeasuredGrey() {
        val px = shoot("slider-light", dark = false, ground = Color.White) { Slider(.5f, {}, Modifier.width((778f / 3f).dp)) }
        assertRgb(Triple(229, 229, 229), px[700, px.height / 2], 2, "unfilled track on white")
    }

    @Test fun lightAndDarkSwitchesUseIosTrackColours() {
        val light = shoot("switches-light", dark = false, ground = Color.White) { Pair() }
        // Switches are 189 px wide with 90 px between them: off starts at 216, on at 495.
        assertRgb(Triple(197, 197, 199), light[395, 120], 2, "light off track")
        assertRgb(Triple(51, 200, 89), light[508, 120], 2, "light on track")
        val dark = shoot("switches-dark", dark = true, ground = card) { Pair() }
        assertRgb(Triple(90, 90, 94), dark[395, 120], 2, "dark off track")
        assertRgb(Triple(47, 210, 88), dark[508, 120], 2, "dark on track")
    }

    @Composable private fun Pair() = Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) { Switch(false, {}); Switch(true, {}) }
}
