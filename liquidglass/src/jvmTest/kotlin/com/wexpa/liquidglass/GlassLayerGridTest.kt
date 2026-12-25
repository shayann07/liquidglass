package com.wexpa.liquidglass

import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

/** A glass layer never fills its texture exactly: see [offGrid]. */
class GlassLayerGridTest {
    @Test
    fun aSideOnTheGridGrowsByOnePixel() {
        assertEquals(IntSize(897, 412), IntSize(896, 412).offGrid(64))
        assertEquals(IntSize(700, 513), IntSize(700, 512).offGrid(64))
        assertEquals(IntSize(769, 129), IntSize(768, 128).offGrid(64))
    }

    @Test
    fun otherSizesAndPlatformsWithoutAGridAreUntouched() {
        assertEquals(IntSize(895, 413), IntSize(895, 413).offGrid(64))
        assertEquals(IntSize(896, 512), IntSize(896, 512).offGrid(0))
        assertEquals(IntSize(896, 512), IntSize(896, 512).offGrid())
    }
}
