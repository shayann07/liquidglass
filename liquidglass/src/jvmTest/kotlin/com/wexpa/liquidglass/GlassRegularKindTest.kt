package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Regular glass is one material: every style of it is [GlassStyle.inApp] with the fields listed here and no other. The
 * numbers are written out, so a change to how the styles are built cannot change what they are. Whether a number is measured
 * is said where it is defined ([GlassMaterial], [GlassStyle]).
 */
class GlassRegularKindTest {
    private fun ground(dark: Boolean) = if (dark) Color.Black else Color.White

    @Test fun inAppGlassIsTheseNumbers() {
        for (dark in listOf(true, false)) assertEquals(
            GlassStyle(
                restMap = GlassRestMap.Measured,
                tint = ground(dark).copy(alpha = if (dark) 0.3985f else 0.498f),
                tintLift = if (dark) 31.72f / 255f else 5.5f / 255f,
                toneCurve = if (dark) 101.01f / 255f else 0f,
                fineShare = if (dark) 0.277f else 0.273f, detailLift = if (dark) -0.22f else 0.22f,
                wideKernel = 15.5.dp, blurRadius = (1f / 3f).dp, softDetail = 1f, legibility = 0f,
                bevel = 1.33.dp, bevelPeak = 0.25f, specular = 0.25f, specularPower = 6f, counterLight = 1f, edgeLight = 0f,
                highlightChroma = 0f, fresnel = 0f, innerShadow = 0f, contactShadow = 0f, invertsWithBackdrop = false,
            ),
            GlassStyle.inApp(dark), "dark=$dark",
        )
    }

    @Test fun aTintAmountChangesTheToneAndTheDetailOnly() {
        for (dark in listOf(true, false)) for (t in listOf(-10f, 0f, 20f, 50f, 75f, 100f, 130f)) assertEquals(
            GlassStyle.inApp(dark).copy(
                tint = ground(dark).copy(alpha = GlassMaterial.measuredOpacity(dark, t)),
                toneCurve = GlassMaterial.measuredToneCurve(dark, t),
                fineShare = GlassMaterial.measuredDetailShare(dark, t), detailLift = GlassMaterial.measuredDetailLift(dark, t),
            ),
            GlassStyle.inApp(dark, t), "dark=$dark, tint $t",
        )
    }

    @Test fun aToolbarIsInAppGlass() {
        for (dark in listOf(true, false)) for (t in listOf(0f, 20f, 50f, 75f, 100f)) assertEquals(GlassStyle.inApp(dark, t), GlassStyle.toolbar(dark, t), "dark=$dark, tint $t")
    }

    @Test fun aMenuChangesTheToneTheBlurAndTheDetailOnly() {
        for (dark in listOf(true, false)) assertEquals(
            GlassStyle.inApp(dark).copy(
                tint = ground(dark).copy(alpha = if (dark) 0.7047f else 0.5143f),
                tintLift = if (dark) 53.14f / 255f else 3.91f / 255f, toneCurve = if (dark) 95.22f / 255f else 35.25f / 255f,
                wideKernel = if (dark) 8.17.dp else 11.8.dp, fineShare = 0f, detailLift = 0f,
            ),
            GlassStyle.menu(dark), "dark=$dark",
        )
    }

    @Test fun aSheetChangesTheToneTheBlurAndTheDetailOnly() {
        for (dark in listOf(true, false)) assertEquals(
            GlassStyle.inApp(dark).copy(
                tint = ground(dark).copy(alpha = if (dark) 0.7164f else 0.5664f),
                tintLift = if (dark) 54.10f / 255f else 0.64f / 255f, toneCurve = if (dark) 96.21f / 255f else 32.72f / 255f,
                wideKernel = if (dark) 7.17.dp else 8.67.dp, fineShare = 0f, detailLift = 0f,
            ),
            GlassStyle.sheet(dark), "dark=$dark",
        )
    }

    /** The tab bar's bar changes how it is lit and how its rounded ends bend the page, and nothing of the material. */
    @Test fun aTabBarChangesItsRimAndItsEndsOnly() {
        assertEquals(GlassStyle.inApp(true).copy(capFold = 1f, specular = 0.226f, bevelPeak = 0.125f), GlassTabBarStyle.Calm(true).bar)
        assertEquals(
            GlassStyle.inApp(false).copy(
                capFold = 1f, specular = 0f, bevelPeak = 0f, outerContour = -0.3f, outerContourFloor = 0.13f,
                contactShadow = 0.06f, contactShadowBlur = 1.5.dp, contactShadowOffset = 6.5.dp,
            ),
            GlassTabBarStyle.Calm(false).bar,
        )
    }

    /** [GlassStyle.Regular] is not [Glass.Regular], which draws [GlassStyle.inApp]: it has the same material on the rim of version 0.1. */
    @Test fun theStyleNamedRegularKeepsTheFirstRim() = assertEquals(
        GlassStyle.inApp(false).copy(
            restMap = GlassRestMap.Legacy, bevel = 1.5.dp, bevelPeak = 0f, specular = 0.55f, counterLight = 0.35f, edgeLight = 1f,
            highlightChroma = 0.7f, fresnel = 0.10f, innerShadow = 0.07f, contactShadow = 1f, invertsWithBackdrop = true,
        ),
        GlassStyle.Regular,
    )
}
