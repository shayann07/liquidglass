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
import kotlin.math.sin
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
    /**
     * The hue stays within 2 degrees. Next to white or black, at [end], eight bits hold no hue exactly: there the colour may lie as
     * far from the right hue as half of what an eye can tell apart, .02 in Oklab.
     */
    private fun keepsHue(accent: Color, c: Color, end: Color) = turned(accent, c) <= 2.0 ||
        abs(c.lab().red - end.lab().red) < .15f && 2 * c.strength() * sin(turned(accent, c) / 2 * PI / 180) < .01

    private fun Color.strength() = lab().let { hypot(it.green, it.blue) }

    /**
     * How far the hue of [b] is from [a]'s, in degrees: that of the nearest colour that is stored as [b], since eight bits a channel
     * cannot hold the hue of a very dark or very pale colour.
     */
    private fun turned(a: Color, b: Color): Double {
        fun hue(c: Color) = c.lab().let { atan2(it.blue, it.green) }
        val from = hue(a)
        val near = listOf(0f, -.5f / 255f, .5f / 255f)
        fun Float.off(by: Float) = (this + by).coerceIn(0f, 1f)
        // Signed: with one on either side, a colour between them has the hue itself.
        val turns = near.flatMap { r -> near.flatMap { g -> near.map { bl ->
            val d = (hue(Color(b.red.off(r), b.green.off(g), b.blue.off(bl), 1f, ColorSpaces.ExtendedSrgb)) - from) * 180 / PI
            if (d > 180) d - 360 else if (d < -180) d + 360 else d
        } } }
        val low = turns.min(); val high = turns.max()
        return if (low <= 0 && high >= 0 && high - low < 180) 0.0 else min(abs(low), abs(high))
    }

    @Test fun itReadsAndKeepsItsHue() {
        for (accent in accents) for (v in 0..255 step 3) for (white in listOf(true, false)) for (target in listOf(3f, 4.5f)) {
            val end = if (white) Color.White else Color.Black
            val c = accent.on(v, white, target)
            val at = "$accent on $v, ${if (white) "light" else "dark"}, $target: $c"
            assertTrue(ratio(c, v) >= min(target, ratio(end, v)) * .999f, "$at reads ${ratio(c, v)}")
            if (c != end) assertTrue(keepsHue(accent, c, end), "$at turned ${turned(accent, c)} degrees")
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

    /** The colours worked out for levels 113, 132 and 139 behind Material's purple, with its colour kept as it darkens, and the share iOS's blue keeps. */
    @Test fun itIsTheDesignsTable() {
        fun close(expected: Long, c: Color) = Color(expected).let { e ->
            assertTrue(max(max(abs(e.red - c.red), abs(e.green - c.green)), abs(e.blue - c.blue)) <= 2.5f / 255f, "$c for ${expected.toString(16)}")
        }
        val purple = Color(0xFF6750A4)
        close(0xFF331565, purple.on(113, false, 3f)); close(0xFF442A7B, purple.on(132, false, 3f)); close(0xFF4A3182, purple.on(139, false, 3f))
        close(0xFF280457, purple.on(132, false, 4.5f)); close(0xFF2F1061, purple.on(139, false, 4.5f))
        val blue = Color(0xFF007AFF)
        assertEquals(.63f, blue.on(139, false, 3f).strength() / blue.strength(), .02f)
    }

    /** Dark ink on glass of luminance .23, from a separate model of the same rule (27 December): it stays colourful as it darkens. */
    @Test fun anAccentKeepsItsColour() {
        val glass = .230419f
        fun moved(c: Long, ratio: Float) = Color(c).onGlass(false, ratio) { (glass + .05f) / .05f }
        for ((colour, icon, text) in listOf(
            Triple(0xFF6750A4, 0xFF442A7B, 0xFF280457), Triple(0xFF007AFF, 0xFF00387D, 0xFF001B44), Triple(0xFFFF3B30, 0xFF7D0002, 0xFF440000),
            Triple(0xFF006A6A, 0xFF004242, 0xFF002222), Triple(0xFFFF9500, 0xFF5A3100, 0xFF2F1700),
        )) for ((ratio, expected) in listOf(3f to icon, 4.5f to text)) {
            val c = moved(colour, ratio)
            val e = Color(expected)
            val off = max(max(abs(e.red - c.red), abs(e.green - c.green)), abs(e.blue - c.blue)) * 255
            assertTrue(off <= 4f, "${colour.toString(16)} at $ratio: $c, not ${expected.toString(16)}: $off levels")
        }
    }

    /** Both sides: the ratio is met, the hue stays, and glass one level lighter or darker gives nearly the same colour. */
    @Test fun anAccentMovesSmoothlyOverTheGlass() {
        for (accent in accents + listOf(0xFF007AFF, 0xFF006A6A, 0xFFFF9500, 0xFFFF3B30).map { Color(it) }) for (white in listOf(true, false)) for (target in listOf(3f, 4.5f)) {
            val end = if (white) Color.White else Color.Black
            var before: Color? = null
            for (v in 0..255) {
                val c = accent.on(v, white, target)
                val at = "$accent on $v, ${if (white) "light" else "dark"}, $target: $c"
                assertTrue(ratio(c, v) >= min(target, ratio(end, v)) * .999f, "$at reads ${ratio(c, v)}")
                if (c != end) assertTrue(keepsHue(accent, c, end), "$at turned ${turned(accent, c)} degrees")
                before?.let { b ->
                    val step = abs(b.lab().red - c.lab().red)
                    // The target is met or not at one level: there the ink goes to the end of its side.
                    if (ratio(end, v) >= target * 1.06f && ratio(end, v - 1) >= target * 1.06f) assertTrue(step < .06f, "$at, one level before $b: a step of $step")
                }
                before = c
            }
        }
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
            // What is as good as black or white is left as it is: of a luminance of .001 or less, or .999 or more, which reads up to 2 % less.
            assertTrue(ratio(c, v) >= min(target, best) * .98f, "$grey on $v, $target: $c reads ${ratio(c, v)}")
            if (c.luminance() in 0.002f..0.998f) assertTrue(ratio(c, v) >= min(target, best) * .999f, "$grey on $v, $target: $c reads ${ratio(c, v)}")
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
