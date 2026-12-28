package com.wexpa.liquidglass

import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntOffset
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

/**
 * A kept picture of glass that is stretched or squeezed on the screen. That is done in the sampling as well: the picture is evaluated at the
 * scale at which a lens above it draws it, and once for both.
 */
internal expect class GlassPulled() {
    /**
     * Records [kept], which is drawn in [layer] and [size] large, into [into], whose corner lies at [at]; [back] takes a point of it to where
     * it was before: the six numbers of an affine map, x from x, y and 1, then y.
     */
    fun record(into: GraphicsLayer, kept: GlassOnce, layer: GraphicsLayer, size: IntSize, at: IntOffset, room: IntSize, back: FloatArray)
}
