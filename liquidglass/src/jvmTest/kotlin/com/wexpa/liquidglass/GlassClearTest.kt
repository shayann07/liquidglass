package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** [Glass.Clear] is the clear end of regular glass, and the preset [GlassStyle.Clear] is as it was. */
class GlassClearTest {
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
        }
    }
}
