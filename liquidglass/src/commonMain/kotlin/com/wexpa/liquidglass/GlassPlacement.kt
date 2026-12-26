package com.wexpa.liquidglass

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.modifier.ModifierLocalConsumer
import androidx.compose.ui.modifier.ModifierLocalReadScope
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.unit.Constraints

/** Something drawn away from where it is laid out, which must know whether its layout still places it. */
internal interface GlassPlaced {
    var placed: Boolean

    /** Its layout was placed at [coordinates], during the layout pass: everything above it already has its place. */
    fun placedAt(coordinates: LayoutCoordinates) = Unit
}

/**
 * A handle on one layout, to have it laid out again in the pass that is running. A state written during layout
 * reaches what reads it only on the next frame.
 */
internal class GlassRelayout {
    internal var node: GlassRelayoutNode? = null

    fun measureAgain() { node?.let { if (it.isAttached) it.invalidateMeasurement() } }
    fun placeAgain() { node?.let { if (it.isAttached) it.invalidatePlacement() } }
}

/** Lets [handle] reach this layout. */
internal fun Modifier.relayoutBy(handle: GlassRelayout): Modifier = this then GlassRelayoutElement(handle)

private data class GlassRelayoutElement(val handle: GlassRelayout) : ModifierNodeElement<GlassRelayoutNode>() {
    override fun create() = GlassRelayoutNode(handle)
    override fun update(node: GlassRelayoutNode) { node.release(); node.handle = handle; handle.node = node }
}

internal class GlassRelayoutNode(var handle: GlassRelayout) : Modifier.Node(), LayoutModifierNode {
    override fun onAttach() { handle.node = this }
    override fun onDetach() = release()
    fun release() { if (handle.node === this) handle.node = null }
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/**
 * Keeps [GlassPlaced.placed] true while this element, and everything above it, is placed. An ordinary element that is
 * composed but no longer placed is not drawn; glass drawn by the theme's overlay has to be told. A lazy list does this to
 * the items it keeps past its end.
 */
internal fun Modifier.tracksPlacement(target: GlassPlaced): Modifier = this then GlassPlacementElement(target)

private data class GlassPlacementElement(val target: GlassPlaced) : ModifierNodeElement<GlassPlacementNode>() {
    override fun create() = GlassPlacementNode(target)
    override fun update(node: GlassPlacementNode) { node.target = target }
}

private class GlassPlacementNode(var target: GlassPlaced) : Modifier.Node(), LayoutAwareModifierNode, UnplacedAwareModifierNode {
    override fun onPlaced(coordinates: LayoutCoordinates) { target.placed = true; target.placedAt(coordinates) }
    override fun onUnplaced() { target.placed = false }
}

/**
 * Finds the [glassEffect] a lens lies on, for the lens to look through it, and has it record itself meanwhile. It goes to
 * the left of the lens's own [ModifierLocalGlassMorph], so that a lens never finds itself. Compose calls it once the lens
 * is attached and everything above it has provided its values, again whenever that glass comes, goes or is replaced
 * while the lens stays, and with none as the lens leaves.
 */
internal data class GlassWithin(val entry: GlassOverlayEntry) : ModifierLocalConsumer {
    override fun onModifierLocalsUpdated(scope: ModifierLocalReadScope) {
        val host = with(scope) { ModifierLocalGlassMorph.current }?.takeIf { !it.inkOnly }
        // What it reads of its own state must not call it again.
        Snapshot.withoutReadObservation { look(host) }
    }

    private fun look(host: GlassMorphHandle?) {
        val from = entry.within
        if (from === host) return
        if (from != null) from.lenses--
        if (host != null) host.lenses++
        entry.within = host
    }
}

/**
 * Finds the [glassEffect] in the overlay that glass drawn from [state] lies on, for [state] to look through its picture
 * instead of the page behind it, and has it take that picture meanwhile. Placed and called as [GlassWithin] is.
 */
internal data class GlassLiesOn(val state: LiquidGlassState) : ModifierLocalConsumer {
    override fun onModifierLocalsUpdated(scope: ModifierLocalReadScope) {
        val host = with(scope) { ModifierLocalGlassMorph.current }?.takeIf { !it.inkOnly }
        Snapshot.withoutReadObservation {
            val from = state.liesOn
            if (from === host) return@withoutReadObservation
            if (from != null) from.glassOnIt--
            if (host != null) host.glassOnIt++
            state.liesOn = host
        }
    }
}
