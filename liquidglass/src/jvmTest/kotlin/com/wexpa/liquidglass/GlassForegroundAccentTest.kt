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
    private fun Color.on(v: Int, white: Boolean, ratio: Float) = onGlass(white, ratio) { GlassInkLevels(level(v), level(v)).reach(white) }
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

    /**
     * A selected tab's icon on light glass. Material's purple, from the pill of a light bar over a black page up. iOS's blue is
     * brighter and has farther to go: at the darkest it keeps less than half, as much as its hue has at that lightness.
     */
    @Test fun anIconKeepsMoreThanHalfItsColour() {
        for ((accent, from) in listOf(Color(0xFF6750A4) to 113, Color(0xFF007AFF) to 127)) for (v in from..255) {
            val c = accent.on(v, white = false, GlassInkChoice.ReadableIcon)
            assertTrue(c.strength() >= .55f * accent.strength(), "$accent on $v: $c keeps ${c.strength() / accent.strength()}")
        }
    }

    /** The colours the design works out for levels 113, 132 and 139 behind Material's purple, and its share for iOS's blue. */
    @Test fun itIsTheDesignsTable() {
        fun close(expected: Long, c: Color) = Color(expected).let { e ->
            assertTrue(max(max(abs(e.red - c.red), abs(e.green - c.green)), abs(e.blue - c.blue)) <= 2.5f / 255f, "$c for ${expected.toString(16)}")
        }
        val purple = Color(0xFF6750A4)
        close(0xFF2D214C, purple.on(113, false, 3f)); close(0xFF41316A, purple.on(132, false, 3f)); close(0xFF473674, purple.on(139, false, 3f))
        close(0xFF211739, purple.on(132, false, 4.5f)); close(0xFF291E46, purple.on(139, false, 4.5f))
        val blue = Color(0xFF007AFF)
        assertEquals(.63f, blue.on(139, false, 3f).strength() / blue.strength(), .02f)
    }

    /** Below level 116 no dark colour reads at 4.5:1; a label there is the best its side has. */
    @Test fun whereNothingReadsItIsTheEndOfItsSide() {
        assertEquals(Color.Black, Color(0xFF6750A4).on(110, white = false, GlassInkChoice.Readable))
        assertEquals(.5f, Color(0xFF6750A4).copy(alpha = .5f).on(110, white = false, GlassInkChoice.Readable).alpha, .01f)
    }

    /** A quiet grey, such as a dialog's body text, is brought to the ratio as an accent is, and no farther. */
    @Test fun aGreyReadsToo() {
        for (grey in listOf(0xFF49454F, 0xFFCAC4D0, 0xFFE6E0E9, 0xFF1D1B20, 0xFF808080).map { Color(it) }) for (v in 0..255 step 3) for (white in listOf(true, false)) for (target in listOf(3f, 4.5f)) {
            val best = ratio(if (white) Color.White else Color.Black, v)
            val c = grey.on(v, white, target)
            assertTrue(ratio(c, v) >= min(target, best) * .999f, "$grey on $v, $target: $c reads ${ratio(c, v)}")
            // Once more changes nothing that can be seen: a colour is not corrected twice.
            val again = c.on(v, white, target)
            assertTrue(max(max(abs(again.red - c.red), abs(again.green - c.green)), abs(again.blue - c.blue)) <= 3f / 255f, "$grey on $v, $target: $c, then $again")
        }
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
            Color(0xFF6750A4).onGlass(choice.white, 4.5f) { choice.blackReach }
        }
        assertEquals(1, seen.drop(8).toSet().size)
        assertTrue(ratio(seen.last(), 175) >= 4.45f)
    }
}
