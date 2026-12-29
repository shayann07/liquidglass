package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which side the content on a piece of glass takes ([GlassInkChoice]). Levels are those of the glass, 0 to 255. */
class GlassForegroundChoiceTest {
    private fun flat(level: Int) = Color(level, level, level).luminance().let { GlassInkLevels(it, it) }

    /** Feeds [levels] a quarter of a second apart and returns the levels at which the side changed. */
    private fun changes(choice: GlassInkChoice, levels: Iterable<Int>): List<Int> {
        var now = 0L
        var white = choice.white
        return levels.filter { level -> now += 250; choice.judge(flat(level), now).let { it != white }.also { white = choice.white } }
    }

    @Test fun aRampChangesSideOnceEachWay() {
        val choice = GlassInkChoice(themeDark = true)
        val up = changes(choice, 30..230)
        val down = changes(choice, 230 downTo 30)
        assertEquals(1, up.size, "$up"); assertEquals(1, down.size, "$down")
        // The band of the design, 112 to 122, plus the second sample a change waits for.
        assertTrue(up.single() in 121..125 && down.single() in 109..113, "up at $up, down at $down")
    }

    /** The price of the band: this is the least contrast plain ink ever has on flat glass. */
    @Test fun insideTheBandInkStillReadsAt4Point2() {
        for (dark in listOf(true, false)) for (level in 0..255) for (from in listOf(0, 255)) {
            val choice = GlassInkChoice(dark)
            repeat(4) { choice.judge(flat(from), it * 1000L) }
            repeat(4) { choice.judge(flat(level), 10_000 + it * 1000L) }
            assertTrue(flat(level).reach(choice.white) >= 4.2f, "level $level, from $from: ${flat(level).reach(choice.white)}")
        }
    }

    @Test fun noiseNeverChangesIt() {
        val random = Random(7)
        for (dark in listOf(true, false)) for (middle in 20..235) {
            val choice = GlassInkChoice(dark)
            choice.judge(flat(middle), 0)
            // It may settle on the other side once, where the first level was just inside its own.
            val settled = changes(choice, List(400) { middle + random.nextInt(-5, 6) })
            assertTrue(settled.size <= 1, "level $middle: changed ${settled.size} times")
        }
    }

    @Test fun theFirstSampleDecidesAtOnce() {
        assertFalse(GlassInkChoice(themeDark = true).judge(flat(200), 0))
        assertTrue(GlassInkChoice(themeDark = false).judge(flat(30), 0))
    }

    /** With nothing to flicker from, the first sample takes the better ink however little better it is; a later one does not. */
    @Test fun theFirstSampleTakesTheBetterInk() {
        for (dark in listOf(true, false)) for (level in 0..255) {
            val choice = GlassInkChoice(dark)
            val white = choice.judge(flat(level), 0)
            assertTrue(flat(level).reach(white) >= minOf(flat(level).reach(!white), 4.5f), "level $level, dark $dark")
        }
        val choice = GlassInkChoice(themeDark = false)
        choice.judge(flat(130), 0)
        repeat(4) { assertFalse(choice.judge(flat(115), 1000L * (it + 1)), "115 is inside the band") }
    }

    @Test fun laterItTakesTwoInARow() {
        val choice = GlassInkChoice(themeDark = true)
        assertTrue(choice.judge(flat(30), 0))
        assertTrue(choice.judge(flat(200), 1000), "one was enough")
        assertTrue(choice.judge(flat(30), 1250))
        assertTrue(choice.judge(flat(200), 1500), "two that were not in a row")
        assertFalse(choice.judge(flat(200), 1750), "two in a row were not enough")
    }

    @Test fun itHoldsFor600Milliseconds() {
        val choice = GlassInkChoice(themeDark = true)
        choice.judge(flat(30), 0)
        choice.judge(flat(200), 1000)
        assertFalse(choice.judge(flat(200), 1250))
        assertFalse(choice.judge(flat(30), 1500)); assertFalse(choice.judge(flat(30), 1750)); assertFalse(choice.judge(flat(30), 1849))
        assertTrue(choice.judge(flat(30), 1850))
    }

    /** Half over black and half over white: nothing reads everywhere, and the theme's side is as good as the other. */
    @Test fun aSplitPageKeepsTheTheme() {
        val split = GlassInkLevels(flat(32).low, flat(185).high)
        val choice = GlassInkChoice(themeDark = true)
        repeat(8) { choice.judge(split, it * 250L) }
        assertTrue(choice.white)
    }

    @Test fun greysTurnRoundAndFaintTextStaysFaint() {
        fun Color.on(white: Boolean) = onGlass(white, GlassInkChoice.Readable) { error("a grey needs no reach") }
        assertEquals(Color.Black, Color.White.on(white = false))
        assertEquals(Color.White, Color.Black.on(white = true))
        assertEquals(Color.White, Color.White.on(white = true))
        // What is made for a dark button in a light theme is light already.
        assertEquals(Color.Black, Color.Black.on(white = false))
        val faint = Color.White.copy(alpha = .4f).on(white = false)
        assertEquals(.4f, faint.alpha, .01f); assertEquals(0f, faint.red, .01f)
    }

    /** A tab bar's selection, which starts on the bar's side: a page where that reads 4.4 and the other 4.7 is no reason to leave it, one where it reads 3.6 is. */
    @Test fun aSelectionKeepsTheBarsSideUnlessTheOtherIsClearlyBetter() {
        assertTrue(GlassInkChoice(themeDark = false).judge(flat(115), 0), "without a bar the better side is taken")
        assertFalse(GlassInkChoice(themeDark = false, light = false, keeps = true).judge(flat(115), 0))
        assertTrue(GlassInkChoice(themeDark = true, light = false, keeps = true).judge(flat(102), 0))
    }
}
