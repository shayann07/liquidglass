package com.wexpa.liquidglass

import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntSize

/** Never reached: Android keeps no pieces ([glassKeepsPieces]). */
internal actual class GlassFlat {
    actual fun of(layer: GraphicsLayer, size: IntSize): Unit = error("One picture for several scales is for Skiko")
    actual fun record(into: GraphicsLayer, scale: Float): Unit = error("One picture for several scales is for Skiko")
}
