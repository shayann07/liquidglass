package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntSize

/** What a held lens adds to its backdrop from the blurred page: the weights of the separate passes in `liquidGlassCore`, in their order. */
internal class GlassLiftWeights(val plain: Float, val broad: Float, val colour: Float, val local: Float, val mid: Float) {
    override fun equals(other: Any?) = other is GlassLiftWeights && plain == other.plain && broad == other.broad && colour == other.colour && local == other.local && mid == other.mid
    override fun hashCode() = listOf(plain, broad, colour, local, mid).hashCode()
}

/**
 * All of a held lens's lifts in one draw. As passes over the backdrop each takes render targets of its own, some twenty in all, which is
 * most of what a dragged lens costs a phone's browser. Used while the lens travels; held still it is drawn by the passes.
 */
internal expect class GlassLift() {
    /**
     * Records into [into]: [base], of [size], with the lifts from [raw] and [local] on it, which may be smaller by a scale each. [page] is the kept picture of [pageLayer], whose
     * corner lies at [pageAt], at [scale]. [bar] is the round-ended bar that some of the lifts are kept to.
     */
    fun record(
        into: GraphicsLayer, base: GraphicsLayer, size: IntSize,
        raw: GraphicsLayer, rawSize: IntSize, rawScale: Float,
        local: GraphicsLayer, localSize: IntSize, localScale: Float,
        page: GlassOnce, pageLayer: GraphicsLayer, pageAt: Offset, scale: Float,
        bar: Rect, weights: GlassLiftWeights,
    )
}
