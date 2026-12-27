package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Drawable
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Picture
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** False draws the layer itself each time, as before; the tests compare the two. */
internal var glassDrawnOnce = true

internal actual val glassDrawsOnce: Boolean get() = glassDrawnOnce

/** Counts the frames of all windows: one more only means a picture taken again. */
private var frame = 0

/**
 * A Skia drawable, because one of those is asked again whenever the recording that holds it is played. A page that moves inside a layer of
 * its own changes nothing in the recordings round it, so a picture taken while recording would stand still.
 *
 * Skia keeps the texture of a picture's shader for as long as the same picture is drawn.
 */
internal actual class GlassOnce {
    private var layer: GraphicsLayer? = null
    private var size = IntSize.Zero
    /**
     * All that its users see of it, on whole [GRID]s. It only grows: a user whose own recording is still good does not say again what it sees.
     * Not named `bounds`: inside the drawable that is Skia's own, which asks for this one.
     */
    private var area = Rect.makeWH(0f, 0f)
    private var picture: Picture? = null
    private var paint: Paint? = null
    private var taken = -1

    private val drawable by lazy { object : Drawable() {
        override fun onGetBounds(): Rect = area
        override fun onDraw(canvas: Canvas?) {
            val from = layer?.takeIf { !it.isReleased } ?: return
            if (taken != frame || paint == null) take(from)
            // The picture begins at 0, 0, where a shader puts the corner of its tile.
            canvas?.run { save(); translate(area.left, area.top); drawRect(Rect.makeWH(area.width, area.height), paint!!); restore() }
        }
    } }

    fun draw(scope: DrawScope, of: GraphicsLayer, seen: androidx.compose.ui.geometry.Rect) {
        if (of !== layer || of.size != size) taken = -1
        val l = floor(seen.left / GRID) * GRID; val t = floor(seen.top / GRID) * GRID
        val r = ceil(seen.right / GRID) * GRID; val b = ceil(seen.bottom / GRID) * GRID
        if (r <= l || b <= t) return
        val was = area
        val all = if (was.width <= 0f) Rect.makeLTRB(l, t, r, b) else Rect.makeLTRB(min(l, was.left), min(t, was.top), max(r, was.right), max(b, was.bottom))
        if (all != was) { area = all; taken = -1 }
        layer = of; size = of.size
        drawable.notifyDrawingChanged()
        scope.drawIntoCanvas { it.nativeCanvas.drawDrawable(drawable) }
    }

    private fun take(from: GraphicsLayer) {
        val own = Rect.makeWH(area.width, area.height)
        PictureRecorder().closing { recorder ->
            val canvas = recorder.beginRecording(own).also { it.translate(-area.left, -area.top) }.asComposeCanvas()
            // A finished layer asks for neither density nor direction, and within `record` a DrawScope's density is the scope itself:
            // reading it there never ends.
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(size.width.toFloat(), size.height.toFloat())) { drawLayer(from) }
            // What was recorded with the last picture holds on to it by itself.
            paint?.close(); picture?.close()
            picture = recorder.finishRecordingAsPicture(own)
        }
        paint = Paint().also { p -> picture!!.makeShader(FilterTileMode.DECAL, FilterTileMode.DECAL, FilterMode.LINEAR, null, own).closing { p.shader = it } }
        taken = frame
    }
}

internal actual fun DrawScope.drawOnce(layer: GraphicsLayer, once: GlassOnce, seen: androidx.compose.ui.geometry.Rect) {
    if (glassDrawnOnce) once.draw(this, layer, seen) else drawLayer(layer)
}

/** The wide strip draws at a quarter: a texture for that has whole pixels too, and no picture is stretched to fit. */
private const val GRID = 16f

/** Everywhere, so that no clip leaves it out. */
private object FrameStart : Drawable() {
    override fun onGetBounds(): Rect = Rect.makeLTRB(-1e5f, -1e5f, 1e5f, 1e5f)
    override fun onDraw(canvas: Canvas?) { frame++ }
}

internal actual fun DrawScope.beginGlassFrame() = drawIntoCanvas { it.nativeCanvas.drawDrawable(FrameStart); Unit }
