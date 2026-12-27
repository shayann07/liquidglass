package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer

/**
 * One layer that is drawn several times in a frame and is the same each time: a bar that a lens and the button beside it look through, or
 * the blurred page a lens adds in several ways. Skiko works a layer's effect out again wherever the layer is drawn, with all the render
 * targets that takes; drawn by [drawOnce] it is worked out once a frame. Android's renderer keeps such a layer by itself.
 */
internal expect class GlassOnce()

/** Whether [drawOnce] does more here than draw the layer. */
internal expect val glassDrawsOnce: Boolean

/**
 * Draws [layer] at its own place from the one picture that [once] makes of it in this frame. [seen] is what can be seen of it here, in its own
 * pixels. It may reach past the layer's size: a bar's recording has its button's outline outside the bar.
 */
internal expect fun DrawScope.drawOnce(layer: GraphicsLayer, once: GlassOnce, seen: Rect)

/** A frame begins here: what [drawOnce] draws after this is worked out anew. Drawn on the screen before any glass. */
internal expect fun DrawScope.beginGlassFrame()
