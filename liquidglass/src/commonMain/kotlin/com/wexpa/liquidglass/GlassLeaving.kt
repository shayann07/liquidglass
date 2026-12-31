package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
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
    private var millis by mutableFloatStateOf(0f)

    suspend fun run(reduced: Boolean) {
        look = if (reduced) ReducedExit else exit
        // Android would work out the glass in the picture anew for every step of its alpha and scale. As pixels it is drawn once.
        if (glassEffectsKeepOneArea) layer.compositingStrategy = CompositingStrategy.Offscreen
        glassExitClock(look.millis) { millis = it }
    }

    private var look = exit

    fun ContentDrawScope.draw() {
        if (layer.isReleased) return
        val now = millis
        layer.alpha = look.alpha(now).coerceIn(0f, 1f)
        val scale = look.scale(now)
        layer.scaleX = scale
        layer.scaleY = scale
        translate(at.x, at.y) { drawLayer(layer) }
    }
}

/**
 * Tells [at] how far an exit of [millis] is, in each frame. A slow phone takes long over the first picture of what leaves; by the clock alone the rest would be
 * skipped and the menu gone at once, so one frame counts for [LongestStep] at most, and the
 * first for [FirstStep]: a menu is a third smaller after two. As Compose's own animations it follows the system's animation scale.
 */
internal suspend fun glassExitClock(millis: Int, at: (Float) -> Unit) {
    val slower = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
    var now = 0f
    if (slower > 0f) {
        var last = withFrameNanos { it }
        while (now < millis) withFrameNanos { frame ->
            now = (now + ((frame - last) / 1e6f).coerceAtMost(if (now == 0f) FirstStep else LongestStep) / slower).coerceAtMost(millis.toFloat())
            last = frame
            at(now)
        }
    }
    at(millis.toFloat())
}

/** One frame at 60 Hz, and two. Authored. */
private const val FirstStep = 17f
private const val LongestStep = 34f

/**
 * Gives an overlay's [content] a graphics context that holds a layer back while pictures of what has left are drawn. The glass of a panel is drawn from layers it
 * keeps itself, and they are released with the panel, before its last picture is drawn for the first time: without this the picture had no page in its glass on
 * the web. Round the content itself: a portal's is composed under its call site, with the locals there.
 */
@Composable
internal fun KeepsLayersWhileLeaving(region: GlassRegion, content: @Composable () -> Unit) {
    // Elsewhere a layer that another one draws keeps what it holds after its release. A picture taken outside Compose ([GlassOnce]) is not counted.
    if (!glassDrawsOnce) return content()
    val real = LocalGraphicsContext.current
    CompositionLocalProvider(LocalGraphicsContext provides remember(region, real) { HeldLayers(region, real) }, content = content)
}

private class HeldLayers(private val region: GlassRegion, private val real: GraphicsContext) : GraphicsContext by real {
    private val held = ArrayList<GraphicsLayer>()

    override fun releaseGraphicsLayer(layer: GraphicsLayer) {
        val scope = region.leavingIn?.takeIf { it.isActive } ?: return real.releaseGraphicsLayer(layer)
        held += layer
        if (held.size > 1) return
        // Undispatched: a theme that goes in the same moment still releases them.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                // What leaves may say so only after its layers are gone.
                withFrameNanos { }
                snapshotFlow { region.leaving.isEmpty() }.first { it }
            } finally { held.forEach(real::releaseGraphicsLayer); held.clear() }
        }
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
