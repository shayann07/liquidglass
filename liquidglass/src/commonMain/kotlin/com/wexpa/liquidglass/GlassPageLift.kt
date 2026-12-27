package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.IntSize

/** What a held lens adds to its bar from the blurred page, one layer each; see [GlassBroadContentLiftBlur] for what they are. */
internal enum class GlassLiftPart(val blend: BlendMode) {
    /** All the shares of the page, in one sum. */
    Shares(BlendMode.Plus),
    Floor(BlendMode.Lighten),
    Mid(BlendMode.Plus),
    /** The part of the type contrast that goes by the blurred page alone. Drawn into that pass's own layer. */
    TypeGuard(BlendMode.SrcOver),
}

/** The numbers a [GlassLiftPart] is made with: [rawSigma] and [localSigma] in the pixels of the small copy, which is [size]. */
internal data class GlassLiftKey(val rawSigma: Float, val localSigma: Float, val plain: Float, val broad: Float, val weight: Float, val size: IntSize)

/**
 * The effect that turns a small copy of the page into [part], or null where the platform keeps what a layer with a blur looks like
 * and draws it again for nothing (Android). Skiko blurs a layer anew each time it is drawn: a dragged lens drew the page ten times
 * over, with a blur and one or two layers of the lens's size each time.
 */
internal expect fun createGlassLiftEffect(part: GlassLiftPart, key: GlassLiftKey): RenderEffect?

/** How much smaller than the lens's layer the copy is that the parts are made of: the wide tone's quarter. */
internal const val GlassLiftScale = .25f

/** The layers of the parts, made when a lens first needs them. */
internal class GlassLiftLayers(private val context: GraphicsContext) {
    private val layers = arrayOfNulls<GraphicsLayer>(GlassLiftPart.entries.size)
    private val keys = arrayOfNulls<GlassLiftKey>(layers.size)

    /** The layer of [part] with its effect set, still to be recorded; null where the platform has none. */
    fun of(part: GlassLiftPart, key: GlassLiftKey, share: Float): GraphicsLayer? {
        val i = part.ordinal
        if (keys[i] != key) {
            val effect = createGlassLiftEffect(part, key) ?: return null
            (layers[i] ?: context.createGraphicsLayer().also { layers[i] = it }).renderEffect = effect
            keys[i] = key
        }
        return layers[i]!!.also { it.alpha = share.coerceIn(0f, 1f); it.blendMode = part.blend }
    }

    fun release() { for (i in layers.indices) { layers[i]?.let(context::releaseGraphicsLayer); layers[i] = null; keys[i] = null } }
}

@Composable
internal fun rememberGlassLiftLayers(): GlassLiftLayers {
    val context = LocalGraphicsContext.current
    val layers = remember(context) { GlassLiftLayers(context) }
    DisposableEffect(layers) { onDispose { layers.release() } }
    return layers
}
