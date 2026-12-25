package com.wexpa.liquidglass

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.modifier.ModifierLocalConsumer
import androidx.compose.ui.modifier.ModifierLocalReadScope
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode

/** Something drawn away from where it is laid out, which must know whether its layout still places it. */
internal interface GlassPlaced {
    var placed: Boolean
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
    override fun onPlaced(coordinates: LayoutCoordinates) { target.placed = true }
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
        val host = with(scope) { ModifierLocalGlassMorph.current }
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
