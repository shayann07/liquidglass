package com.wexpa.liquidglass

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntSize

/**
 * One picture of a layer for all that draw it. Skiko works a layer's effect out again wherever and whenever the layer is drawn, with all
 * the render targets that takes; Android's renderer keeps it by itself.
 *
 * On the web the picture also stays from frame to frame, for as long as nothing in the layer changes, however deep. On the desktop it is
 * made anew in every frame.
 */
internal expect class GlassOnce() {
    /**
     * Records the picture of [of], as far as [size] reaches from its corner, into [into], which is then drawn in the place of [of].
     * A change in [follows], [of] itself or a layer in it, is seen in the next frame. [ages]: it is made anew every [GlassKeptMillis] while a
     * lens travels. The button beside a pressed bar follows the page only: the bar's edge in its rim moves a pixel or two in that time.
     */
    fun record(into: GraphicsLayer, of: GraphicsLayer, size: IntSize, follows: GraphicsLayer, ages: Boolean = false)
}

/** Whether [GlassOnce] does more here than draw the layer. */
internal expect val glassDrawsOnce: Boolean

/** A frame begins here. Drawn on the screen before any glass. */
internal expect fun DrawScope.beginGlassFrame()

/** Whether the page and the glass at rest on it are drawn from one picture each while a tab bar's lens travels. */
internal expect val glassKeepsPieces: Boolean

/** What is in use; replaced in tests. */
internal var glassPiecesKept = glassKeepsPieces

/** The longest that a kept picture stands while a lens travels, whether anything in it is known to have changed or not. */
internal const val GlassKeptMillis = 100L

/** Makes those kept pictures anew that would otherwise get older than [GlassKeptMillis], one a frame where that is enough; forgets them when no lens travels. */
internal expect fun renewKeptGlass(frameMillis: Long)

/** The lenses under way. Read while drawing only. */
internal object GlassTravel { var lenses by mutableIntStateOf(0) }

/** Whether pieces are drawn from kept pictures now. At rest nothing is: a picture is a rounding away from what it is of. */
internal val glassPiecesStand: Boolean get() = glassPiecesKept && GlassTravel.lenses > 0
