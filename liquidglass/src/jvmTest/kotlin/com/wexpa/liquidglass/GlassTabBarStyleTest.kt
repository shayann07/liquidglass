package com.wexpa.liquidglass

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The style that names nothing, instantiated, and [GlassTabBarStyle.Calm].
 *
 * The first build of [GlassTabBarStyle] crashed the app on launch with an NPE from its own
 * companion: a preset was declared before the two materials its constructor defaults read, so it
 * was built while they were still null. No test touched the class, so the JVM never saw it.
 * Constructing the style here is the whole point.
 */
class GlassTabBarStyleTest {

    @Test
    fun testAStyleThatNamesNothingHasItsMaterialsInPlace() {
        val style = GlassTabBarStyle()
        assertNotNull(style.pill)
        assertNotNull(style.lens)
        assertEquals(GlassTabBarStyle.DefaultPill, style.pill)
        assertEquals(GlassTabBarStyle.DefaultLens, style.lens)
        assertEquals(GlassTabBarStyle.DefaultBar, style.bar)
    }

    @Test
    fun calmsPillAndLensAgreeOnEveryFieldThatSnapsAtTheMorphsMidpoint() {
        // lerpGlassStyle interpolates quantities and snaps identities at the midpoint (a half
        // inverted element, or a half-applied source map, is not a state anything wants to be in).
        // The tab bar morphs its indicator from `pill` to `lens`, so those two must agree on every
        // field that snaps, or the ink's source map changes shape halfway through the morph.
        for (dark in listOf(true, false)) {
            val calm = GlassTabBarStyle.Calm(dark)
            assertEquals(calm.pill.profile, calm.lens.profile, "profile snaps at the midpoint")
            assertEquals(calm.pill.restMap, calm.lens.restMap, "restMap snaps at the midpoint")
            assertEquals(calm.pill.heldInkContinuous, calm.lens.heldInkContinuous, "heldInkContinuous snaps")
            assertEquals(calm.pill.invertsWithBackdrop, calm.lens.invertsWithBackdrop, "inversion snaps")
            assertEquals(calm.pill.fallbackSurface, calm.lens.fallbackSurface, "the fallback surface snaps")
            assertEquals(
                calm.pill.inkDispersion.isNaN(),
                calm.lens.inkDispersion.isNaN(),
                "an unspecified ink split snaps rather than interpolating into NaN",
            )
            // And the midpoint really is continuous in everything that matters to the source map.
            val mid = lerpGlassStyle(calm.pill, calm.lens, 0.5f)
            assertEquals(calm.lens.profile, mid.profile)
            assertEquals(calm.lens.heldInkContinuous, mid.heldInkContinuous)
            assertEquals(calm.pill.edgeFold, mid.edgeFold, 1e-6f, "both ends carry the same fold strength")
            assertNotNull(calm.selector, "Calm must select the deforming body")
        }
    }

    @Test
    fun testTheRestingInsetHasNoOptics() {
        // Measured: a flat dark inset with a two-pixel edge and nothing else. A bend here grows a
        // bright ring at the rim, which is the most visible tell of a recreation.
        val pill = GlassTabBarStyle.DefaultPill
        assertEquals(0f, pill.refractionDepth.value)
        assertEquals(0f, pill.dispersion)
        assertEquals(0f, pill.mirror)
        assertEquals(0f, pill.specular)
        assertEquals(0f, pill.edgeLight)
        assertEquals(0f, pill.fresnel)
        assertEquals(0f, pill.innerShadow)
        assertEquals(0f, pill.backdropBlur.value, "the pill looks through the bar, which has already frosted")
    }

    @Test
    fun testTheHeldLensIsClearWithALitEdgeAndNoBead() {
        val lens = GlassTabBarStyle.DefaultLens
        assertTrue(lens.tint.alpha < 0.05f, "the lens interior reads as the bar does; it adds almost nothing")
        assertTrue(lens.refractionDepth.value > 0f && lens.dispersion > 0.3f, "strong outward refraction with a visible colour split")
        assertEquals(0f, lens.bevelPeak, "an edge line, not a bead")
        assertEquals(0f, lens.mirror)
        assertEquals(0f, lens.innerShadow)
        assertTrue(lens.edgeLight > 1f, "the outermost line carries the light, not the bevel lobe")
        assertEquals(1f, GlassTabBarStyle().lensInteraction.pressScale, "the reference does not scale-bounce")
    }

    @Test
    fun testTheLensSidesAreDarkBecauseTheEdgeLineIsDirectional() {
        // The reference lens is lit from overhead: a bright line top and bottom, and at the
        // sides, where the normal is perpendicular to the light, a one-pixel dark step reading
        // 24 against an interior of 41. Nothing omnidirectional may light those sides, so the
        // dark contour is the only thing that defines the shape there.
        val lens = GlassTabBarStyle.DefaultLens
        assertTrue(lens.edgeShadow > 0f, "the sides are a dark step, not an unlit ramp")
        assertEquals(0f, lens.fresnel, "fresnel is omnidirectional and would light the sides")
    }

    @Test
    fun testTheLensStandsProudByTheSameAmountAboveAndBelow() {
        val style = GlassTabBarStyle()
        assertEquals(0f, style.lensRise.value, "the native reference is centred on the bar")
        assertTrue(style.lensOverflow.value > 0f)
    }

    @Test
    fun onlyTheLightCalmBarShadesItsTop() {
        // #128: internal and opt-in by preset; no public style carries it, and every other bar stays even.
        assertEquals(GlassTopShade(0.056f, 28.dp), glassBarTopShade(GlassTabBarStyle.Calm(dark = false)))
        assertEquals(null, glassBarTopShade(GlassTabBarStyle.Calm(dark = true)))
        assertEquals(null, glassBarTopShade(GlassTabBarStyle()))
        // An app's own variation of the light bar keeps an even bar.
        val custom = GlassTabBarStyle.Calm(dark = false).let { it.copy(bar = it.bar.copy(edgeShadow = .2f)) }
        assertEquals(null, glassBarTopShade(custom))
    }
}
