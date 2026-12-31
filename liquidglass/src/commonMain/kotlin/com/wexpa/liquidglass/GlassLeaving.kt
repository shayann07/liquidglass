package com.wexpa.liquidglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.RememberObserver
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * How a dialog, a menu or a tooltip goes once the app has taken it away: its last picture, about its own centre, at the [scale] and [alpha] it has so many
 * milliseconds later, for [millis]. With Reduce Motion it only fades.
 *
 * It is a picture, so nothing of the app runs in it: content that reads what the app has just set to null is not composed again. And it takes no touches.
 */
@LiquidGlassDiagnosticApi
class GlassExit(val millis: Int, val scale: (millis: Float) -> Float, val alpha: (millis: Float) -> Float)

@OptIn(LiquidGlassDiagnosticApi::class)
private val ReducedExit = GlassExit(160, { 1f }, { 1f - it / 160f })

/** Keeps the picture of an element as it was last drawn, with [room] round it for its shadow, and leaves it to the [region] when the element goes. */
@OptIn(LiquidGlassDiagnosticApi::class)
internal class GlassLastPicture(private val region: GlassRegion, private val context: GraphicsContext) : RememberObserver {
    val layer: GraphicsLayer = context.createGraphicsLayer()
    var exit: GlassExit? = null
    /** Where the element is in the theme. */
    private var at = Offset.Zero
    private var drawn = false

    fun place(coordinates: LayoutCoordinates) {
        val root = region.root ?: return
        if (root.isAttached && coordinates.isAttached) at = root.localPositionOf(coordinates, Offset.Zero)
    }

    fun ContentDrawScope.draw(room: Dp) {
        val pad = room.roundToPx()
        layer.topLeft = IntOffset(-pad, -pad)
        layer.record(size = IntSize(size.width.roundToInt() + 2 * pad, size.height.roundToInt() + 2 * pad)) {
            translate(pad.toFloat(), pad.toFloat()) { this@draw.drawContent() }
        }
        drawLayer(layer)
        drawn = true
    }

    override fun onRemembered() {}
    override fun onAbandoned() = release()
    override fun onForgotten() { val exit = exit; if (drawn && exit != null) region.leaves(GlassLeaving(layer, at, exit), ::release) else release() }
    private fun release() = context.releaseGraphicsLayer(layer)
}

/** One picture on its way out. */
@OptIn(LiquidGlassDiagnosticApi::class)
internal class GlassLeaving(val layer: GraphicsLayer, private val at: Offset, private val exit: GlassExit) {
    private val millis = Animatable(0f)

    suspend fun run(reduced: Boolean) {
        look = if (reduced) ReducedExit else exit
        // Android would work out the glass in the picture anew for every step of its alpha and scale. As pixels it is drawn once.
        if (glassEffectsKeepOneArea) layer.compositingStrategy = CompositingStrategy.Offscreen
        millis.animateTo(look.millis.toFloat(), tween(look.millis, easing = LinearEasing))
    }

    private var look = exit

    fun ContentDrawScope.draw() {
        if (layer.isReleased) return
        val now = millis.value
        layer.alpha = look.alpha(now).coerceIn(0f, 1f)
        val scale = look.scale(now)
        layer.scaleX = scale
        layer.scaleY = scale
        translate(at.x, at.y) { drawLayer(layer) }
    }
}

/** Runs [picture] out over everything else and calls [gone] after it; at once where the theme is on its way out itself. */
internal fun GlassRegion.leaves(picture: GlassLeaving, gone: () -> Unit) {
    val scope = leavingIn ?: return gone()
    leaving += picture
    // Undispatched: a theme that goes in the same moment still ends it.
    scope.launch(start = CoroutineStart.UNDISPATCHED) {
        try { picture.run(reduceMotion) } finally { leaving -= picture; gone() }
    }
}

/** Draws what is on its way out above the overlay. Read while drawing, so it is there in the very frame the element is gone. */
internal fun Modifier.drawsLeaving(region: GlassRegion): Modifier = drawWithContent {
    drawContent()
    for (picture in region.leaving) with(picture) { draw() }
}
