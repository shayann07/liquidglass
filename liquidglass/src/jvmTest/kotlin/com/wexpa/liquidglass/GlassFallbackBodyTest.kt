package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The stand-in drawn where there is no shader (Android 12 and older). A tab bar's selector is a body inside a larger
 * element, the room it may move and grow in; its stand-in must cover the body, not that room. Until 22 December 2026
 * it covered the room, which drew a capsule several times the selector's size over the bar (seen on a Huawei
 * JKM-LX1, Android 9).
 */
class GlassFallbackBodyTest {
    init { startTestGraphics() }

    private fun paint(body: GlassBody?): PixelMap {
        val image = ImageBitmap(600, 200)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(600f, 200f)) {
            drawGlassFallback(GlassTabBarStyle.Calm().pill, GlassLight.Default, CapsuleShape, GlassStandInSettings(dark = true), body)
        }
        return image.toPixelMap()
    }

    @Test fun aBodysStandInCoversTheBodyAndNotItsElement() {
        // A capsule 180 x 80 centred at (150, 100) in a 600 x 200 element.
        val pixels = paint(GlassBody(cx = 150f, cy = 100f, length = 100f, radius = 40f, skew = 0f))
        assertTrue(pixels[150, 100].alpha > 0.1f, "the body is painted")
        assertTrue(pixels[70, 100].alpha > 0.1f, "to its left end")
        assertEquals(0f, pixels[450, 100].alpha, 0f, "the element beyond the body is left alone")
        assertEquals(0f, pixels[150, 30].alpha, 0f, "and above it")
        assertEquals(0f, pixels[150, 170].alpha, 0f, "and below it")
    }

    @Test fun withoutABodyTheStandInCoversTheElement() {
        val pixels = paint(null)
        assertTrue(pixels[450, 100].alpha > 0.1f)
        assertTrue(pixels[150, 100].alpha > 0.1f)
    }
}
