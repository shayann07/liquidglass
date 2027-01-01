package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** [levelsUnder] against the glass as it is drawn, where the page under it is of more than one tone. */
class GlassLevelPredictionUnevenTest {
    /** The tone of a piece of glass as it was said to be, and the glass as it was drawn. */
    private class Look(val said: GlassInkLevels, private val pixels: IntArray, private val width: Int) {
        /** The 10th and the 90th percentile of the glass drawn in [place]. */
        fun drawn(place: Rect): GlassInkLevels {
            val levels = (place.top.roundToInt() until place.bottom.roundToInt()).flatMap { y ->
                (place.left.roundToInt() until place.right.roundToInt()).map { x -> Color(pixels[y * width + x]).luminance() }
            }.sorted()
            return GlassInkLevels(levels[levels.size / 10], levels[levels.size * 9 / 10])
        }
    }

    /**
     * Dark glass of [style] at [bounds] of a page of [width] x [height] px at [Px] px per dp. The page is drawn alone first and made as small as
     * [GlassPageProbe] reads it.
     */
    private fun look(style: GlassStyle, corner: Dp, bounds: Rect, width: Int, height: Int, background: Color, page: DrawScope.() -> Unit): Look {
        fun shoot(glazed: Boolean): IntArray = ImageComposeScene(width, height, Density(Px)) {
            CompositionLocalProvider(LocalGlassDefaults provides GlassDefaults(true, Glass.Regular, 20.dp)) {
                val glass = rememberLiquidGlassState(background = background)
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().liquidGlassSource(glass), page)
                    if (glazed) Box(Modifier.offset((bounds.left / Px).dp, (bounds.top / Px).dp).size((bounds.width / Px).dp, (bounds.height / Px).dp)
                        .liquidGlass(glass, RoundedCornerShape(corner), style))
                }
            }
        }.use { scene -> repeat(2) { scene.render(it * 16_000_000L) }; GlassLabScene.pixelsOf(scene.render(32_000_000L)) }
        val plain = shoot(glazed = false)
        val small = GlassPagePixels(IntArray((width / 8) * (height / 8)) { at ->
            fun mean(shift: Int): Int {
                var sum = 0
                for (y in 0 until 8) for (x in 0 until 8) sum += plain[(at / (width / 8) * 8 + y) * width + at % (width / 8) * 8 + x] shr shift and 255
                return (sum / 64f).roundToInt()
            }
            (255 shl 24) or (mean(16) shl 16) or (mean(8) shl 8) or mean(0)
        }, width / 8, height / 8, 8f)
        val ground = GlassInkGround(style, LiquidGlassState(background, 0f, 0f, 0f, 1f), true)
        val said = assertNotNull(small.levelsUnder(ground.viewAt(bounds, Size(width.toFloat(), height.toFloat()), Density(Px))))
        return Look(said, shoot(glazed = true), width)
    }

    /** A luminance as the level of the grey that has it. */
    private fun grey(luminance: Float) = 255f * Color(luminance, luminance, luminance, 1f, ColorSpaces.LinearSrgb).convert(ColorSpaces.Srgb).green

    private fun close(what: String, said: GlassInkLevels, drawn: GlassInkLevels) {
        val line = "$what: said ${grey(said.low)} to ${grey(said.high)}, drawn ${grey(drawn.low)} to ${grey(drawn.high)}"
        println("UNEVEN $line")
        assertTrue(abs(grey(said.low) - grey(drawn.low)) <= Limit && abs(grey(said.high) - grey(drawn.high)) <= Limit, line)
    }

    /** A pink card close under a black app bar: its upper edge is dark, and no text lies there. */
    @Test fun aCardUnderADarkBarIsJudgedWhereItsTextIs() {
        val card = GlassStyle.regular(GlassSurface.Panel, dark = true)
        for (gap in listOf(4, 8)) {
            val bounds = Rect(24f * Px, 40f * Px, 144f * Px, 140f * Px)
            val look = look(card, 12.dp, bounds, 336, 340, Pink) {
                drawRect(Pink)
                drawRect(Bar, size = Size(size.width, (40 - gap) * Px))
            }
            // Half a line of text reaches up to 10 dp from the edge.
            close("$gap dp under the bar", look.said, look.drawn(bounds.deflate(10f * Px)))
        }
    }

    /**
     * The first card of the test screen of 27 December, on a Pixel 7 (2.625 px per dp), from its picture: 7 dp under the app bar, with a black band
     * under the next card. On that phone white read 3.5:1 on it and black 5.2:1, and white stayed.
     */
    @Test fun whiteTextLeavesAPinkCardUnderABlackBar() {
        val page = GlassPagePixels(IntArray(135 * 138) { (when (it / 135) { in 0 until 38 -> Bar; in 38 until 122 -> Pink; else -> Color.Black }).toArgb() }, 135, 138, 8f)
        val card = GlassInkGround(GlassStyle.regular(GlassSurface.Panel, dark = true), LiquidGlassState(Color.Black, 0f, 0f, 0f, 1f), true)
        val levels = assertNotNull(page.levelsUnder(card.viewAt(Rect(31f, 322f, 1049f, 625f), Size(1080f, 1104f), Density(2.625f))))
        val choice = GlassInkChoice(themeDark = true)
        // The app bar's black was under the card before.
        assertTrue(choice.judge(GlassInkLevels(.01f, .02f), 0))
        choice.judge(levels, 1000)
        assertFalse(choice.judge(levels, 1250), "white stays at ${levels.reach(true)}, where black has ${levels.reach(false)}")
    }

    private companion object {
        const val Px = 2f
        /** As in [GlassLevelPredictionTest]. Authored. */
        const val Limit = 6f
        val Pink = Color(208, 56, 104)
        /** Material's dark background. */
        val Bar = Color(0xFF141218)
    }
}
