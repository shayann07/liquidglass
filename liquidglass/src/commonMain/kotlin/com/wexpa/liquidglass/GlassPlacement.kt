package com.wexpa.liquidglass

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.modifier.ModifierLocalModifierNode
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
 * the left of the lens's own [ModifierLocalGlassMorph], so that a lens never finds itself.
 */
internal data class GlassWithinElement(val entry: GlassOverlayEntry) : ModifierNodeElement<GlassWithinNode>() {
    override fun create() = GlassWithinNode(entry)
    override fun update(node: GlassWithinNode) { node.look(null); node.entry = entry; node.find() }
}

internal class GlassWithinNode(var entry: GlassOverlayEntry) : Modifier.Node(), ModifierLocalModifierNode {
    override fun onAttach() = find()
    override fun onDetach() = look(null)

    /** Once the changes are applied: a child attaches before its parents have provided anything. */
    fun find() = sideEffect { if (isAttached) look(ModifierLocalGlassMorph.current) }

    fun look(host: GlassMorphHandle?) {
        val from = entry.within
        if (from === host) return
        if (from != null) from.lenses--
        if (host != null) host.lenses++
        entry.within = host
    }
}
