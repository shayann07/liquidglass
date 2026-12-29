package com.wexpa.liquidglass

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.roundToIntSize

/** Provided by every glass element in the overlay. A layout passes its children's lines on, so [GlassStack] sees which child holds glass. */
private val GlassInsideLine = HorizontalAlignmentLine(::minOf)

internal val GlassInside: Modifier = Modifier.layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height, mapOf(GlassInsideLine to 0)) { placeable.place(0, 0) }
}

/**
 * [GlassOverlay]'s `Box`. What it lays out before its first child with glass in it (a scrim) is drawn through layers of
 * this layout, so that [entry]'s glass can look through them: they are drawn on the page and what else lies under the
 * overlay, in [GlassPortalEntry.ground]. The glass itself is in a later child, so it never sees itself.
 */
@Composable
internal fun GlassStack(entry: GlassPortalEntry, page: LiquidGlassState, content: @Composable BoxScope.() -> Unit) {
    val whole = rememberGraphicsLayer()
    val behind = rememberGraphicsLayer()
    val ground = rememberGraphicsLayer()
    val once = remember(behind) { GlassGroundOnce() }
    val context = LocalGraphicsContext.current
    val plain = remember(context) { GlassStackLayers(context) }
    DisposableEffect(entry, ground) {
        entry.ownScrims = { List(plain.used) { plain[it] } }
        onDispose {
            if (entry.ground === ground) entry.ground = null
            entry.ownScrims = { emptyList() }
        }
    }
    Layout(
        content = { GlassStackScope.content() },
        modifier = Modifier.drawWithContent {
            val source = page.layer
            val under = entry.under
            val used = plain.used
            val needed = source != null && (used > 0 || under.isNotEmpty())
            if (needed) {
                val size = page.sourceSize.roundToIntSize()
                val lies = listOf(source!!) + under.filterNot { it.isReleased }
                // The picture is made without the dimming, which changes in every frame of a sheet that slides while the page stands still.
                if (glassDrawsOnce && once.isNew(lies, size)) recordOnce(behind, whole, once.picture, size) { lies.forEach { drawLayer(it) } }
                ground.record(size = size) {
                    if (glassDrawsOnce) drawLayer(behind) else lies.forEach { drawLayer(it) }
                    for (i in 0 until used) drawLayer(plain[i])
                }
            }
            val next = if (needed) ground else null
            if (Snapshot.withoutReadObservation { entry.ground } !== next) entry.ground = next
            drawContent()
        },
    ) { measurables, constraints ->
        val all = IntSize(constraints.maxWidth, constraints.maxHeight)
        val children = measurables.map { it.parentData as? GlassStackChild }
        val placeables = measurables.mapIndexed { i, child ->
            child.measure(if (children[i]?.fills == true) Constraints.fixed(all.width, all.height) else constraints.copy(minWidth = 0, minHeight = 0))
        }
        layout(all.width, all.height) {
            val first = placeables.indexOfFirst { it[GlassInsideLine] != AlignmentLine.Unspecified }
            plain.used = first.coerceAtLeast(0)
            placeables.forEachIndexed { i, child ->
                val at = (children[i]?.alignment ?: Alignment.TopStart).align(IntSize(child.width, child.height), all, layoutDirection)
                if (i < first) child.placeWithLayer(at, plain[i]) else child.place(at)
            }
        }
    }
}

/** The picture of what lies under a [GlassStack], and of what it was made. A change inside those layers reaches it by itself ([GlassOnce]). */
private class GlassGroundOnce {
    val picture = GlassOnce()
    private var of: List<GraphicsLayer> = emptyList()
    private var size = IntSize.Zero

    fun isNew(layers: List<GraphicsLayer>, size: IntSize): Boolean {
        if (layers == of && size == this.size) return false
        of = layers; this.size = size
        return true
    }
}

/** The layers of the children before the first glass, made as they are needed. */
private class GlassStackLayers(private val context: GraphicsContext) : RememberObserver {
    private val layers = ArrayList<GraphicsLayer>()
    var used by mutableIntStateOf(0)

    operator fun get(i: Int): GraphicsLayer {
        while (layers.size <= i) layers += context.createGraphicsLayer()
        return layers[i]
    }

    private fun release() { layers.forEach(context::releaseGraphicsLayer); layers.clear() }
    override fun onRemembered() = Unit
    override fun onForgotten() = release()
    override fun onAbandoned() = release()
}

private data class GlassStackChild(val alignment: Alignment, val fills: Boolean) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = this@GlassStackChild
}

private object GlassStackScope : BoxScope {
    override fun Modifier.align(alignment: Alignment): Modifier = then(GlassStackChild(alignment, false))
    override fun Modifier.matchParentSize(): Modifier = then(GlassStackChild(Alignment.Center, true))
}
