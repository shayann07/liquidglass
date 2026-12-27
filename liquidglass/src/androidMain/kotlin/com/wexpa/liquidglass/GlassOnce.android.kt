package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer

internal actual class GlassOnce

internal actual val glassDrawsOnce: Boolean get() = false

internal actual fun DrawScope.drawOnce(layer: GraphicsLayer, once: GlassOnce, seen: Rect) = drawLayer(layer)

internal actual fun DrawScope.beginGlassFrame() = Unit
