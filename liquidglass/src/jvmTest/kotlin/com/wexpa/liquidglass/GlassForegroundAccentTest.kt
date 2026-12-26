package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What becomes of an accent on glass ([onGlass]). Levels are those of the glass right behind it, 0 to 255; every limit is authored. */
class GlassForegroundAccentTest {
    private val accents = listOf(0xFF6750A4, 0xFF0088FF, 0xFFD0BCFF, 0xFFE53935, 0xFF43A047, 0xFFFDD835, 0xFF00ACC1, 0xFFF48FB1).map { Color(it) }

    private fun level(v: Int) = Color(v, v, v).luminance()
    private fun ratio(c: Color, v: Int) = (max(c.luminance(), level(v)) + .05f) / (min(c.luminance(), level(v)) + .05f)
    private fun Color.on(v: Int, white: Boolean, ratio: Float) = onGlass(white, GlassInkLevels(level(v), level(v)).reach(white), ratio)
    private fun Color.lab() = convert(ColorSpaces.Oklab)
    private fun Color.strength() = lab().let { hypot(it.green, it.blue) }

    /** How far apart two hues are, in degrees; 0 where one has hardly any colour left to tell a hue by. */
    private fun turned(a: Color, b: Color): Double {
        if (min(a.strength(), b.strength()) < .03f) return 0.0
        val d = abs(atan2(a.lab().blue, a.lab().green) - atan2(b.lab().blue, b.lab().green)) * 180 / PI
        return min(d, 360 - d)
    }

    @Test fun itReadsAndKeepsItsHue() {
        for (accent in accents) for (v in 0..255 step 3) for (white in listOf(true, false)) for (target in listOf(3f, 4.5f)) {
            val end = if (white) Color.White else Color.Black
            val c = accent.on(v, white, target)
            val at = "$accent on $v, ${if (white) "light" else "dark"}, $target: $c"
            assertTrue(ratio(c, v) >= min(target, ratio(end, v)) * .999f, "$at reads ${ratio(c, v)}")
            assertTrue(turned(accent, c) <= 5.0, "$at turned ${turned(accent, c)} degrees")
        }
    }

    /** One that reads is left as it is; one that had to move just reaches the ratio. */
    @Test fun itMovesNoMoreThanItMust() {
        for (accent in accents) for (v in 0..255 step 3) for (white in listOf(true, false)) for (target in listOf(3f, 4.5f)) {
            val c = accent.on(v, white, target)
            val onItsSide = (accent.luminance() > level(v)) == white
            if (onItsSide && ratio(accent, v) >= target * 1.001f) assertEquals(accent, c, "on $v")
            else if (ratio(if (white) Color.White else Color.Black, v) > target * 1.05f) {
                assertTrue(ratio(c, v) <= target * 1.04f, "$accent on $v, $target: $c reads ${ratio(c, v)}")
            }
        }
    }

    /** Material's purple and iOS's blue as a selected tab's icon on light glass, from the pill of a light bar over a black page up. */
    @Test fun anIconKeepsMoreThanHalfItsColour() {
        for (accent in listOf(Color(0xFF6750A4), Color(0xFF0088FF))) for (v in 113..255) {
            val c = accent.on(v, white = false, GlassInkChoice.ReadableIcon)
            assertTrue(c.strength() >= .55f * accent.strength(), "$accent on $v: $c keeps ${c.strength() / accent.strength()}")
        }
    }

    /** Below level 116 no dark colour reads at 4.5:1; a label there is the best its side has. */
    @Test fun whereNothingReadsItIsTheEndOfItsSide() {
        assertEquals(Color.Black, Color(0xFF6750A4).on(110, white = false, GlassInkChoice.Readable))
        assertEquals(.5f, Color(0xFF6750A4).copy(alpha = .5f).on(110, white = false, GlassInkChoice.Readable).alpha, .01f)
    }

    /** Between a grey and an accent there is no step: a colour that fades from one to the other fades here too. */
    @Test fun aFadeIntoAnAccentHasNoStep() {
        for (white in listOf(true, false)) for (accent in accents) {
            val steps = (0..200).map { androidx.compose.ui.graphics.lerp(Color.White, accent, it / 200f).on(if (white) 60 else 180, white, 4.5f).lab().red }
            val most = steps.zipWithNext { a, b -> abs(a - b) }.max()
            assertTrue(most < .08f, "$accent, ${if (white) "light" else "dark"}: a step of $most")
        }
    }

    /** The glass moves a little all the time while a page scrolls; the accent on it does not. */
    @Test fun anAccentRestsWhileTheGlassMovesALittle() {
        val choice = GlassInkChoice(themeDark = false)
        val seen = List(400) { i ->
            choice.judge(level(180 + listOf(0, 3, -4, 2, 5, -5, 1)[i % 7]).let { GlassInkLevels(it, it) }, i * 250L)
            Color(0xFF6750A4).onGlass(choice.white, choice.blackReach, 4.5f)
        }
        assertEquals(1, seen.drop(8).toSet().size)
        assertTrue(ratio(seen.last(), 175) >= 4.45f)
    }
}
