package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** One number, [Glass.clarity], from regular glass (0) to clear glass (1) and to the tinted end (-1): what each surface is drawn as over it. */
class GlassClarityTest {
    private val appearances = listOf(true, false)
    private val steps = (-10..10).map { it / 10f }

    /** Regular glass's own numbers are written out in [GlassRegularKindTest]. */
    @Test fun atNoneEverySurfaceIsRegularGlassAsItWas() {
        for (dark in appearances) for (none in listOf(0f, -0f, Float.NaN)) {
            assertEquals(GlassStyle.inApp(dark), GlassStyle.regular(GlassSurface.Control, dark, none), "dark=$dark")
            assertEquals(GlassStyle.inApp(dark).copy(backdropSigma = 7.7.dp), GlassStyle.regular(GlassSurface.Panel, dark, none), "dark=$dark")
            assertEquals(GlassStyle.menu(dark), GlassStyle.regular(GlassSurface.Menu, dark, none), "dark=$dark")
            assertEquals(GlassStyle.sheet(dark), GlassStyle.regular(GlassSurface.Sheet, dark, none), "dark=$dark")
            assertEquals(GlassTabBarStyle.Calm(dark), GlassTabBarStyle.Calm(dark, none), "dark=$dark")
            assertEquals(GlassStyle.inApp(dark), Glass.Regular.clarity(none).style(dark), "dark=$dark")
        }
    }

    /** The two ends are measured on iOS's slider at Tint Amount 0 and 100 (#208); a clear panel has no frost and is a clear control. */
    @Test fun theEndsAreTheEndsOfIosSlider() {
        for (dark in appearances) {
            for (surface in listOf(GlassSurface.Control, GlassSurface.Panel)) for (c in listOf(1f, 3f, Float.POSITIVE_INFINITY))
                assertEquals(GlassStyle.inApp(dark, 0f), GlassStyle.regular(surface, dark, c), "$surface, dark=$dark, $c")
            assertEquals(GlassStyle.inApp(dark, 0f), Glass.Clear.style(dark))
            assertEquals(GlassStyle.inApp(dark, 0f), Glass.Toolbar.clarity(1f).style(dark))
            for (c in listOf(-1f, -3f)) assertEquals(GlassStyle.inApp(dark, 100f), GlassStyle.regular(GlassSurface.Control, dark, c), "dark=$dark, $c")
            assertEquals(GlassStyle.inApp(dark, 100f).copy(backdropSigma = 7.7.dp), GlassStyle.regular(GlassSurface.Panel, dark, -1f), "dark=$dark")
        }
    }

    /** With each step toward clear the page is less blurred, by more of its detail on a control and a panel and by a narrower blur on a menu and a sheet. */
    @Test fun everyStepIsClearerThanTheOneBefore() {
        for (surface in GlassSurface.entries) for (dark in appearances) steps.zipWithNext { less, more ->
            val a = GlassStyle.regular(surface, dark, less); val b = GlassStyle.regular(surface, dark, more)
            val which = "$surface, dark=$dark, $less to $more"
            if (surface == GlassSurface.Control || surface == GlassSurface.Panel) assertTrue(b.fineShare > a.fineShare, "detail, $which")
            else assertTrue(b.wideKernel < a.wideKernel, "blur, $which")
            // Dark glass is 0.0025 more opaque at Tint 0 than at 50 on iOS (0.401 and 0.3985): the same but for the measurement, and one 8-bit step at most.
            assertTrue(b.tint.alpha <= a.tint.alpha + 0.005f, "opacity, $which")
            assertTrue(frost(b) <= frost(a), "frost, $which")
        }
    }

    private fun frost(style: GlassStyle) = if (style.backdropSigma.isSpecified) style.backdropSigma.value else 0f

    /** What a menu or a sheet is at an end, as the figures were handed over: opacity, bow of 255, sigma in dp. */
    private class End(val opacity: Float, val bow: Float, val sigma: Float)

    /** The menu's changes over the scale are measured (30 December 2026), the sheet's are the menu's (authored). Both stay a pure blur, without the page's detail. */
    @Test fun aMenuAndASheetBlurLessAndLetMoreLightThrough() {
        val ends = mapOf(
            (GlassSurface.Menu to true) to (End(.614f, 74.3f, 5.25f) to End(.868f, 39.4f, 14.6f)),
            (GlassSurface.Menu to false) to (End(.392f, 40.3f, 8.7f) to End(.695f, 23.3f, 14.9f)),
            (GlassSurface.Sheet to true) to (End(.625f, 75.1f, 4.6f) to End(.880f, 39.8f, 12.8f)),
            (GlassSurface.Sheet to false) to (End(.444f, 37.4f, 6.4f) to End(.747f, 21.6f, 10.9f)),
        )
        for ((of, pair) in ends) {
            val (surface, dark) = of
            val regular = GlassStyle.regular(surface, dark)
            for ((c, end) in listOf(1f to pair.first, -1f to pair.second)) {
                val style = GlassStyle.regular(surface, dark, c)
                val which = "$surface, dark=$dark, $c"
                assertEquals(end.opacity, style.tint.alpha, 0.003f, "opacity, $which")
                assertEquals(end.bow / 255f, style.toneCurve, 1e-4f, "bow, $which")
                assertEquals(end.sigma, style.wideKernel.value, 1e-3f, "blur, $which")
                // Halfway between the measured steps is halfway in the numbers.
                val half = GlassStyle.regular(surface, dark, c / 2f)
                assertEquals((regular.wideKernel.value + end.sigma) / 2f, half.wideKernel.value, 1e-3f, "blur halfway, $which")
                assertEquals((regular.toneCurve + end.bow / 255f) / 2f, half.toneCurve, 1e-4f, "bow halfway, $which")
                // Nothing else moves: no detail, no one-sided term, the lift and the rim as they are.
                for (s in listOf(style, half)) assertEquals(regular, s.copy(tint = regular.tint, toneCurve = regular.toneCurve, wideKernel = regular.wideKernel), which)
            }
            for (c in steps) GlassStyle.regular(surface, dark, c).let {
                assertEquals(0f, it.fineShare, "$surface, dark=$dark, $c")
                assertEquals(0f, it.detailLift, "$surface, dark=$dark, $c")
            }
        }
    }

    /** On the bar alone: what the bubble is made of, the resting pill and all the sizes are the same at every clarity. */
    @Test fun aTabBarChangesItsBarsInsideOnly() {
        for (dark in appearances) for (c in steps) {
            val regular = GlassTabBarStyle.Calm(dark); val style = GlassTabBarStyle.Calm(dark, c); val glass = GlassStyle.inApp(dark, 50f * (1f - c))
            assertEquals(regular.copy(bar = style.bar), style, "dark=$dark, $c")
            assertEquals(regular.bar.copy(tint = glass.tint, toneCurve = glass.toneCurve, fineShare = glass.fineShare, detailLift = glass.detailLift).rounded(),
                style.bar.rounded(), "dark=$dark, $c")
            assertEquals(regular.bubbleMaterial(), style.bubbleMaterial(), "dark=$dark, $c")
        }
    }

    /** 50 (1 - c) is a rounding step off for most c, which is no difference in the glass. */
    private fun GlassStyle.rounded() = copy(tint = Color.Unspecified, toneCurve = round(toneCurve), fineShare = round(fineShare), detailLift = round(detailLift))
    private fun round(v: Float) = kotlin.math.round(v * 1e4f) / 1e4f

    /** The light bar's shade is no part of the glass and does not jump while the clarity moves; another bar of an app's own still has none. */
    @Test fun theLightBarKeepsItsShade() {
        for (c in steps) assertEquals(GlassTopShade(0.056f, 28.dp), glassBarTopShade(GlassTabBarStyle.Calm(dark = false, c)), "$c")
        for (c in steps) assertNull(glassBarTopShade(GlassTabBarStyle.Calm(dark = true, c)), "$c")
        val calm = GlassTabBarStyle.Calm(dark = false)
        assertNull(glassBarTopShade(calm.copy(bar = calm.bar.copy(tint = Color.White.copy(alpha = 0.6f)))))
        assertNull(glassBarTopShade(calm.copy(bar = calm.bar.copy(fineShare = 0.5f))))
        assertNull(glassBarTopShade(calm.copy(bar = calm.bar.copy(tint = Color.Red.copy(alpha = calm.bar.tint.alpha)))))
    }

    // ---- The Glass that carries it --------------------------------------------------------------------

    @Test fun clearIsRegularsClearEnd() {
        assertEquals(Glass.Regular.clarity(1f), Glass.Clear)
        assertEquals(Glass.Regular.clarity(1f).hashCode(), Glass.Clear.hashCode())
        assertEquals(Glass.Clear, Glass.Regular.clarity(7f), "past the end is the end")
        assertEquals(Glass.Regular.clarity(0f), Glass.Regular.clarity(-0f))
        assertEquals(Glass.Regular.clarity(0f), Glass.Regular.clarity(Float.NaN))
        assertEquals(Glass.Clear, Glass.Regular.clarity(-1f).clarity(1f), "the last one said counts")
        assertNotEquals(Glass.Regular, Glass.Regular.clarity(0f), "one takes the theme's, the other is regular whatever the theme says")
        assertNotEquals(Glass.Regular.clarity(0.4f), Glass.Regular.clarity(0.5f))
    }

    @Test fun itIsCalledWhatTheAppWrote() {
        assertEquals("Glass.Regular", Glass.Regular.toString())
        assertEquals("Glass.Clear", Glass.Clear.toString())
        assertEquals("Glass.Regular.clarity(0.5)", Glass.Regular.clarity(0.5f).toString())
        assertEquals("Glass.Clear.interactive()", Glass.Clear.interactive().toString())
    }

    @Test fun tintAndTouchKeepIt() {
        val red = Color.Red.copy(alpha = 0.5f)
        for (dark in appearances) {
            assertEquals(GlassStyle.inApp(dark, 0f).copy(tint = red), Glass.Clear.tint(red).interactive().onContrastSide(true).style(dark))
            assertEquals(Glass.Clear.tint(red).interactive(), Glass.Regular.interactive().tint(red).clarity(1f))
            assertEquals(GlassStyle.inApp(dark, 0f).copy(tint = red), Glass.Regular.tint(red).style(dark, themeClarity = 1f), "a tint leaves the theme's")
        }
    }

    @Test fun itsOwnBeatsTheThemes() {
        for (dark in appearances) for (theme in listOf(-1f, 0f, 0.5f, 1f)) {
            assertEquals(GlassStyle.inApp(dark), Glass.Regular.clarity(0f).style(dark, theme), "dark=$dark, theme $theme")
            assertEquals(GlassStyle.inApp(dark, 0f), Glass.Clear.style(dark, theme), "dark=$dark, theme $theme")
            assertEquals(GlassStyle.regular(GlassSurface.Control, dark, theme), Glass.Regular.style(dark, theme), "dark=$dark, theme $theme")
            assertEquals(GlassTabBarStyle.Calm(dark, theme).bar, Glass.TabBar.style(dark, theme), "dark=$dark, theme $theme")
        }
    }

    /** Glass that is one thing only has no place on the scale: a magnifier, a Control Center tile, a style of the app's own, none. */
    @Test fun glassWithoutTheScaleStaysAsItIs() {
        for (glass in listOf(Glass.Identity, Glass.Lens(1.4f), Glass.ControlCenterTile, Glass(GlassStyle.Thick), Glass(GlassStyle.inApp(true)))) {
            assertSame(glass, glass.clarity(1f), "$glass")
            for (dark in appearances) assertEquals(glass.style(dark), glass.style(dark, themeClarity = 1f), "$glass, dark=$dark")
        }
    }

    /** Under full Reduce Transparency no glass is clearer than regular, its own clarity or the theme's; more solid glass stays that. */
    @Test fun reduceTransparencyHasTheLastWord() {
        for (dark in appearances) {
            assertEquals(GlassStyle.inApp(dark), Glass.Clear.style(dark, 0f, reduceTransparency = 1f))
            assertEquals(GlassStyle.inApp(dark), Glass.Regular.style(dark, 1f, reduceTransparency = 1f))
            assertEquals(GlassStyle.regular(GlassSurface.Control, dark, 0.5f), Glass.Clear.style(dark, 0f, reduceTransparency = 0.5f))
            assertEquals(GlassStyle.inApp(dark, 100f), Glass.Regular.style(dark, -1f, reduceTransparency = 1f))
        }
    }

    /** All that shares a kind of glass shares the style it is drawn with, so a frame builds each once. */
    @Test fun aStyleIsMadeOnce() {
        assertSame(Glass.Regular.style(true, 0.3f), Glass.Regular.interactive().style(true, 0.3f))
        assertSame(Glass.Regular.style(false, 0.3f), Glass.Regular.style(false, 0.3f))
    }
}
