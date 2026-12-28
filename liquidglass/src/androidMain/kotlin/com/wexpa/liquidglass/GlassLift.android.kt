package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntSize

/** Never reached: Android keeps no pieces ([glassKeepsPieces]) and draws the passes. */
internal actual class GlassLift {
    actual fun record(
        into: GraphicsLayer, base: GraphicsLayer, size: IntSize,
        raw: GraphicsLayer, rawSize: IntSize, rawScale: Float,
        local: GraphicsLayer, localSize: IntSize, localScale: Float,
        page: GlassOnce, pageLayer: GraphicsLayer, pageAt: Offset, scale: Float,
        bar: Rect, weights: GlassLiftWeights,
    ): Unit = error("The lifts in one draw are for Skiko")
}
