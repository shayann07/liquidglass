package com.wexpa.liquidglass

import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/** Never reached: an effect has one input on Android, so a kept piece is recorded at each scale ([glassEffectsKeepOneArea]). */
internal actual class GlassFlat {
    actual fun of(layer: GraphicsLayer, size: IntSize): Unit = error("One picture for several scales is for Skiko")
    actual fun record(into: GraphicsLayer, scale: Float): Unit = error("One picture for several scales is for Skiko")
}

/** Never reached, as [GlassFlat]. */
internal actual class GlassPulled {
    actual fun record(into: GraphicsLayer, kept: GlassOnce, layer: GraphicsLayer, size: IntSize, at: IntOffset, room: IntSize, back: FloatArray): Unit =
        error("One picture for several scales is for Skiko")
}
