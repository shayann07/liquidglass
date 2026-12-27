package com.wexpa.liquidglass

import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** A glass layer never fills its texture exactly: see [offGrid]. */
class GlassLayerGridTest {
    init { startTestGraphics() }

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

    /** Skia's textures on desktop and web (#78): two pixels of margin, then a power of two, or halfway to the next above 1024. */
    @Test
    fun aSideThatFillsASkiaTextureGrowsByOnePixel() {
        assertEquals(IntSize(63, 31), IntSize(62, 30).offGrid())
        assertEquals(IntSize(1023, 1535), IntSize(1022, 1534).offGrid())
        assertEquals(IntSize(61, 42), IntSize(61, 42).offGrid())
        assertEquals(IntSize(64, 766), IntSize(64, 766).offGrid())
        assertEquals(IntSize(1, 2), IntSize(1, 2).offGrid())
        for (side in 1..3000) assertFalse(glassSideFillsTexture(IntSize(side, side).offGrid().width), "$side")
    }
}
