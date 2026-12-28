package com.wexpa.liquidglass

import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntSize

/**
 * One picture of a layer that is drawn at several scales. Skia keeps a texture for each scale a picture is drawn at, so glass seen from a
 * lens at half its resolution, or in the small strip beside a panel, was evaluated once more for each. Here the scaling is the sampling's.
 */
internal expect class GlassFlat() {
    /** What is drawn from now on: [layer], as far as [size] reaches from its corner. */
    fun of(layer: GraphicsLayer, size: IntSize)

    /** Records it into [into] at [scale], which has to be the scale it lands on the screen's or its layer's pixels with. */
    fun record(into: GraphicsLayer, scale: Float)
}
