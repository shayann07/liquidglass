package com.wexpa.liquidglass

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

internal actual class GlassOnce {
    actual fun record(into: GraphicsLayer, of: GraphicsLayer, size: IntSize, follows: GraphicsLayer?, ages: Boolean, onPanel: Boolean) {
        if (into.compositingStrategy != CompositingStrategy.Offscreen) into.compositingStrategy = CompositingStrategy.Offscreen
        into.record(Density(1f), LayoutDirection.Ltr, size) { drawLayer(of) }
    }

    actual val times = 0
}

internal actual val glassDrawsOnce: Boolean get() = false

internal actual val glassEffectsKeepOneArea: Boolean get() = true

internal actual val glassKeepsPieces: Boolean = false

internal actual fun renewKeptGlass(frameMillis: Long) = Unit

internal actual fun DrawScope.beginGlassFrame() = Unit
