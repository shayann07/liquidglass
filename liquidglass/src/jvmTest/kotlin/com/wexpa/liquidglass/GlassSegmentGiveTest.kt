package com.wexpa.liquidglass

import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How far a segmented control's thumb goes past its last segment. */
class GlassSegmentGiveTest {
    /** iOS 27: 9 pt with the finger 72 pt past the end, measured once. Never more than 12 dp (authored), and the same both ways at any density. */
    @Test fun aThumbPulledPastTheEndGivesALittle() {
        for (density in listOf(1f, 3f)) with(Density(density)) {
            assertEquals(0f, segmentGive(0f))
            assertEquals(9f, segmentGive(72f * density) / density, .5f)
            assertEquals(-segmentGive(72f * density), segmentGive(-72f * density))
            assertTrue(segmentGive(2000f * density) / density in 11f..12f)
        }
    }
}
