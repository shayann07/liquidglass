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

internal actual val glassKeepsPieces: Boolean = true

/**
 * Nothing ages here: HWUI hears of every change in a layer that a kept one draws and renews its pixels then, so only the turns are counted.
 */
internal actual fun renewKeptGlass(frameMillis: Long) {
    if (GlassTravel.lenses == 0) GlassTurn.none()
    else if (frameMillis != GlassTurn.millis) GlassTurn.begin(taken = false, millis = frameMillis)
}

internal actual fun DrawScope.beginGlassFrame() = Unit
