package com.wexpa.liquidglass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.*

/** The footprint mask eases its ends exactly where the shader's `capEase` eases the drawn outline (#247). */
@OptIn(ExperimentalTestApi::class)
class GlassFootprintEaseTest {
    init { startTestGraphics() }

    private val size = Size(834f, 186f)
    private fun rounded(size: Size, corner: CornerRadius) = Outline.Rounded(RoundRect(Rect(Offset.Zero, size), corner))

    @Test fun onlyACircularEndedCapsuleIsEased() {
        assertNotNull(glassEasedCapsule(rounded(size, CornerRadius(93f)), size))
        assertNull(glassEasedCapsule(rounded(Size(300f, 100f), CornerRadius(20f, 50f)), Size(300f, 100f)), "elliptical ends")
        assertNull(glassEasedCapsule(rounded(Size(300f, 100f), CornerRadius(80f, 50f)), Size(300f, 100f)), "wide elliptical ends")
        assertNull(glassEasedCapsule(rounded(size, CornerRadius(40f)), size), "a rounded rectangle")
        assertNull(glassEasedCapsule(Outline.Rounded(RoundRect(Rect(50f, 0f, 784f, 186f), CornerRadius(93f))), size), "not filling its bounds")
    }

    /** Alpha summed down the column 77 px from the end, where the ease is deepest (1.7 px at each edge). */
    private fun column(mask: ImageBitmap): Float {
        val pixels = mask.toPixelMap()
        return (0 until mask.height).sumOf { pixels[78, it].alpha.toDouble() }.toFloat()
    }

    @Test fun aStyleThatDoesNotFoldItsCapsKeepsThePlainMask() = runComposeUiTest {
        var eased by mutableStateOf(true)
        var bare: ImageBitmap? = null
        var joined: ImageBitmap? = null
        // A round button 20 px past the bar's right end, joined by a 40 px neck: the left end is the bar's own.
        val fuse = floatArrayOf(417f + 20f + 93f, 0f, 93f, 93f, 93f, 40f)
        setContent {
            bare = rememberGlassFootprint(RoundedCornerShape(percent = 50), size, Density(1f), LayoutDirection.Ltr, true, eased)
            joined = rememberFusedGlassFootprint(bare, size, fuse, Density(1f), LayoutDirection.Ltr, easedCaps = eased).first
        }
        waitForIdle()
        val easedBare = column(bare!!); val easedJoined = column(joined!!)
        eased = false
        waitForIdle()
        assertEquals(3.4f, column(bare!!) - easedBare, 1f, "the bar's own mask")
        assertEquals(3.4f, column(joined!!) - easedJoined, 1.2f, "the joined mask, whose cache must notice the change")
    }
}
