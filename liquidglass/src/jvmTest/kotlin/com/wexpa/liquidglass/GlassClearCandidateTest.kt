package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The clear glass that was to be looked at is regular glass with another interior, and the preset [GlassStyle.Clear] is as it was. */
class GlassClearCandidateTest {
    @Test fun itsRimItsBendAndItsLightAreRegularGlasss() {
        for (dark in listOf(true, false)) {
            val regular = GlassStyle.inApp(dark); val clear = GlassStyle.clearCandidate(dark)
            assertEquals(
                regular.copy(tint = clear.tint, tintLift = clear.tintLift, toneCurve = clear.toneCurve, wideKernel = 0.dp, fineShare = 1f, detailLift = 0f),
                clear, "dark=$dark",
            )
        }
    }

    /** Flat grey, computed as the shader does: the tint, the lift and the bow go together, or black would stay as light as under regular glass. */
    @Test fun itLiesAShareOfTheWayFromThePageToRegularGlass() {
        fun GlassStyle.over(x: Float) = x + (tint.red - x) * tint.alpha + tintLift + toneCurve * x * (1f - x)
        for (dark in listOf(true, false)) for (strength in listOf(0f, 0.1f, 0.5f, 1f)) for (x in listOf(0f, 0.25f, 0.5f, 0.75f)) assertEquals(
            x + (GlassStyle.inApp(dark).over(x) - x) * strength, GlassStyle.clearCandidate(dark, strength).over(x), 0.004f, "dark=$dark, strength $strength, grey $x",
        )
    }

    @Test fun thePresetIsUnchangedAndIsNoLongerWhatClearGlassDraws() {
        assertEquals(
            GlassStyle(
                profile = GlassProfile.Legacy, blurRadius = 4.dp, refractionBand = 28.dp, refractionDepth = 16.dp, dispersion = 0.030f, mirror = 0.22f,
                bevel = 4.dp, tint = Color.White.copy(alpha = 0.04f), adaptivity = 0f, legibility = 0f, specular = 0.70f, fresnel = 0.14f,
                innerShadow = 0.05f, invertsWithBackdrop = false, dimmingLayer = 0.35f,
            ),
            GlassStyle.Clear,
        )
        for (dark in listOf(true, false)) {
            assertEquals(GlassStyle.Clear, Glass(GlassStyle.Clear).style(dark))
            // Clear glass is regular glass at the clear end of iOS's own slider (the owner's decision of 30 December 2026); until then it drew the preset.
            assertEquals(GlassStyle.inApp(dark, 0f), Glass.Clear.style(dark))
            assertNotEquals(GlassStyle.clearCandidate(dark), Glass.Clear.style(dark))
        }
    }
}
