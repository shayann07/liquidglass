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
import org.jetbrains.skia.Shader

/**
 * True on the web. False draws the layer itself each time; the tests compare the two. On the desktop it stays false: Skiko's drawables call
 * back through the thread that made them, and a window is recorded on one thread and played on another, which can end the process.
 */
internal var glassDrawnOnce = skikoKeepsRecordings

internal actual val glassDrawsOnce: Boolean get() = glassDrawnOnce

internal actual val glassEffectsKeepOneArea: Boolean get() = false

/**
 * Whether Skiko keeps what a layer recorded as a picture and draws that until something in the layer changes. It does on the web and not on
 * the desktop. Where it does, a drawable in the layer is asked once per change; where it does not, at every drawing of the layer.
 */
internal expect val skikoKeepsRecordings: Boolean

/** The drawable that counts a frame; on the desktop one for each thread, see [glassDrawnOnce]. */
internal expect fun glassFrameStart(): Drawable

/** Counts the frames of all windows: one more only means a picture taken again. */
private var frame = 0

/**
 * A Skia drawable, because one of those is asked when the recording that holds it is played. A page that moves inside a layer of its own
 * changes nothing in the recordings round it, so a picture taken while recording would stand still.
 *
 * Skia keeps the texture of a picture's shader for as long as the same picture is drawn.
 */
internal actual class GlassOnce {
    private var into: GraphicsLayer? = null
    private var layer: GraphicsLayer? = null
    private var follows: GraphicsLayer? = null
    private var size = IntSize.Zero
    private var picture: Picture? = null
    private var paint: Paint? = null
    private var shader: Shader? = null
    private var taken = -1
    private var linking = false
    private var fresh = false
    private var clear = false
    private var takenAt = -1L
    private var madeAt = 0L
    private var onPanel = false
    private var recorded = 0
    actual val times: Int get() = recorded

    private val drawable by lazy { object : Drawable() {
        override fun onGetBounds(): Rect = tile()
        override fun onDraw(canvas: Canvas?) {
            val from = layer?.takeIf { !it.isReleased } ?: return
            // Skiko looks through a finished recording for the layers in it, whose changes then drop the kept picture of this one. It cannot
            // see into a shader: without this a change in the layer was never heard of, and an old picture stayed (#78).
            if (linking) { canvas?.let { link(it) }; return }
            // One that follows nothing is as it was when it was recorded. Taken again it would show the glass it lies on as it is now, from where it was then.
            if (taken < 0 || follows != null && (skikoKeepsRecordings || taken != frame)) take(from)
            canvas?.drawRect(tile(), paint!!)
        }
    } }

    actual fun record(into: GraphicsLayer, of: GraphicsLayer, size: IntSize, follows: GraphicsLayer?, ages: Boolean, onPanel: Boolean) {
        this.onPanel = onPanel; this.into = into; layer = of; this.follows = follows; this.size = size; taken = -1; recorded++; recordings++
        if (ages) { madeAt = now; if (this !in aging) aging += this } else aging -= this
        drawable.notifyDrawingChanged()
        linking = true
        try {
            into.record(Density(1f), LayoutDirection.Ltr, size) { drawIntoCanvas { it.nativeCanvas.drawDrawable(drawable) } }
        } finally { linking = false }
    }

    /**
     * For a drawable that samples the picture itself ([GlassLift]): the picture of [layer] from now on, recorded nowhere. [clear]: nothing lies beyond its edge, as
     * for a picture that is recorded; a blurred page goes on there.
     */
    fun of(layer: GraphicsLayer, size: IntSize, clear: Boolean = false) {
        this.layer = layer; follows = layer; this.size = size; taken = -1; takenAt = -1L; fresh = true; this.clear = clear
    }

    fun link(canvas: Canvas) { follows?.takeIf { !it.isReleased }?.let { glassDrawOn(canvas, it, size) } }

    /** The picture as a shader. One that is recorded somewhere has been taken there already, with the screen, if it had to be. */
    fun shaderNow(): Shader? {
        val from = layer?.takeIf { !it.isReleased } ?: return null
        if (paint == null || fresh || !skikoKeepsRecordings && taken != frame) take(from)
        return shader
    }

    /** [shaderNow] for several that draw from it in one frame ([GlassFlat]). */
    fun shaderThisFrame(): Shader? {
        val from = layer?.takeIf { !it.isReleased } ?: return null
        if (paint == null || (if (skikoKeepsRecordings) takenAt != now else taken != frame)) take(from)
        return shader
    }

    /** The shader of the picture recorded in [into], which is taken anew here if it would be when [into] was drawn now. */
    fun shaderIn(into: GraphicsLayer): Shader? {
        PictureRecorder().closing { recorder -> glassDrawOn(recorder.beginRecording(tile()), into, size); recorder.finishRecordingAsPicture(tile()).close() }
        return shader
    }

    private fun tile() = Rect.makeWH(size.width.toFloat(), size.height.toFloat())

    private fun take(from: GraphicsLayer) {
        PictureRecorder().closing { recorder ->
            glassDrawOn(recorder.beginRecording(tile()), from, size)
            // What was recorded with the last picture holds on to it by itself.
            paint?.close(); shader?.close(); picture?.close()
            picture = recorder.finishRecordingAsPicture(tile())
        }
        // Between the outer texels of a small copy and its edge there is nothing to fade to.
        val edge = if (fresh && !clear) FilterTileMode.CLAMP else FilterTileMode.DECAL
        shader = picture!!.makeShader(edge, edge, FilterMode.LINEAR, null, tile())
        paint = Paint().also { it.shader = shader }
        taken = frame; takenAt = now
    }

    internal companion object {
        private val aging = ArrayList<GlassOnce>()
        private var now = 0L
        private var renewed = 0L

        /** How many pictures have been recorded, for tests. */
        var recordings = 0
            private set

        /** The pieces that are drawn from a kept picture, the page among them. */
        val keptPieces: Int get() = aging.size

        fun renew(frameMillis: Long) {
            if (GlassTravel.lenses == 0) { aging.clear(); GlassTurn.none(); return }
            if (frameMillis == now) return // Another bar's loop asked in this frame already.
            val step = (frameMillis - now).coerceIn(1L, GlassKeptMillis)
            now = frameMillis
            aging.removeAll { it.into?.isReleased != false || it.layer?.isReleased != false }
            aging.sortBy { it.madeAt }
            // What a lens may lean to or shine on: all of it under a lens on the page, what lies on the panel under one on a panel, nothing under a panel.
            val near = when {
                GlassTravel.lenses > GlassTravel.panels + GlassTravel.onPanels -> aging.toList()
                GlassTravel.lenses > GlassTravel.panels -> aging.filter { it.onPanel }
                else -> emptyList()
            }
            val due = near.take(keptGlassDue(near.map { now - it.madeAt }, step, now - renewed))
                .ifEmpty { aging.filter { now - it.madeAt >= GlassPanelKeptMillis }.take(1) }
            if (due.isNotEmpty()) renewed = now
            GlassTurn.begin(taken = due.isNotEmpty(), frameMillis)
            for (piece in due) piece.record(piece.into!!, piece.layer!!, piece.size, piece.follows, ages = true, onPanel = piece.onPanel)
        }
    }
}

/**
 * Draws [layer] on a canvas of Skia's. A finished layer asks for neither density nor direction, and within `record` a DrawScope's density is
 * the scope itself: reading it there never ends.
 */
internal fun glassDrawOn(canvas: Canvas, layer: GraphicsLayer, size: IntSize) =
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas.asComposeCanvas(), Size(size.width.toFloat(), size.height.toFloat())) { drawLayer(layer) }

internal actual fun renewKeptGlass(frameMillis: Long) = GlassOnce.renew(frameMillis)

/** Everywhere, so that no clip leaves it out. */
internal class GlassFrameStart : Drawable() {
    override fun onGetBounds(): Rect = Rect.makeLTRB(-1e5f, -1e5f, 1e5f, 1e5f)
    override fun onDraw(canvas: Canvas?) { frame++ }
}

internal actual fun DrawScope.beginGlassFrame() { if (glassDrawnOnce) drawIntoCanvas { it.nativeCanvas.drawDrawable(glassFrameStart()) } }
