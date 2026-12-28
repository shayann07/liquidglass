package com.wexpa.liquidglass

import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Drawable
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import kotlin.math.ceil

/** Down to a half one linear sample is the mean of the pixels it stands for; below that four are. */
private const val GLASS_FLAT_SOURCE = """
uniform shader picture;
uniform float uScale;
half4 main(float2 p) {
    float2 c = p / uScale;
    float o = max(1.0 / uScale - 2.0, 0.0) * 0.5;
    if (o == 0.0) return picture.eval(c);
    return 0.25 * (picture.eval(c + float2(o, o)) + picture.eval(c + float2(-o, o)) + picture.eval(c + float2(o, -o)) + picture.eval(c - float2(o, o)));
}
"""

private val flatEffect: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_FLAT_SOURCE) }

internal actual class GlassFlat {
    private val once = GlassOnce()
    private var size = IntSize.Zero
    private val views = HashMap<GraphicsLayer, View>()

    private inner class View : Drawable() {
        var scale = 1f
        var linking = false
        val width get() = ceil(size.width * scale)
        val height get() = ceil(size.height * scale)
        override fun onGetBounds(): Rect = Rect.makeWH(width, height)
        override fun onDraw(canvas: Canvas?) {
            canvas ?: return
            // As in [GlassOnce]: Skiko has to be told which layer this is drawn from.
            if (linking) { once.link(canvas); return }
            val builder = RuntimeShaderBuilder(flatEffect)
            builder.child("picture", once.shaderThisFrame() ?: return)
            builder.uniform("uScale", scale)
            builder.makeShader().closing { shader -> Paint().closing { paint -> paint.shader = shader; canvas.drawRect(onGetBounds(), paint) } }
        }
    }

    actual fun of(layer: GraphicsLayer, size: IntSize) { this.size = size; once.of(layer, size, clear = true) }

    actual fun record(into: GraphicsLayer, scale: Float) {
        val view = views.getOrPut(into) { View() }
        view.scale = scale
        view.notifyDrawingChanged()
        view.linking = true
        try {
            into.record(Density(1f), LayoutDirection.Ltr, IntSize(view.width.toInt(), view.height.toInt())) { drawIntoCanvas { it.nativeCanvas.drawDrawable(view) } }
        } finally { view.linking = false }
    }
}

private const val GLASS_PULLED_SOURCE = """
uniform shader picture;
uniform float3 uX;
uniform float3 uY;
uniform float2 uAt;
half4 main(float2 p) {
    float3 q = float3(p + uAt, 1.0);
    return picture.eval(float2(dot(uX, q), dot(uY, q)));
}
"""

private val pulledEffect: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_PULLED_SOURCE) }

internal actual class GlassPulled {
    private var kept: GlassOnce? = null
    private var layer: GraphicsLayer? = null
    private var size = IntSize.Zero
    private var at = IntOffset.Zero
    private var room = IntSize.Zero
    private var back = FloatArray(6)
    private var linking = false

    private val drawable by lazy { object : Drawable() {
        override fun onGetBounds(): Rect = Rect.makeWH(room.width.toFloat(), room.height.toFloat())
        override fun onDraw(canvas: Canvas?) {
            canvas ?: return
            val from = layer?.takeIf { !it.isReleased } ?: return
            // As in [GlassOnce]: Skiko has to be told which layer this is drawn from.
            if (linking) { glassDrawOn(canvas, from, size); return }
            val builder = RuntimeShaderBuilder(pulledEffect)
            builder.child("picture", kept!!.shaderIn(from) ?: return)
            builder.uniform("uX", back[0], back[1], back[2])
            builder.uniform("uY", back[3], back[4], back[5])
            builder.uniform("uAt", at.x.toFloat(), at.y.toFloat())
            builder.makeShader().closing { shader -> Paint().closing { paint -> paint.shader = shader; canvas.drawRect(onGetBounds(), paint) } }
        }
    } }

    actual fun record(into: GraphicsLayer, kept: GlassOnce, layer: GraphicsLayer, size: IntSize, at: IntOffset, room: IntSize, back: FloatArray) {
        this.kept = kept; this.layer = layer; this.size = size; this.at = at; this.room = room; this.back = back
        drawable.notifyDrawingChanged()
        linking = true
        try {
            into.record(Density(1f), LayoutDirection.Ltr, room) { drawIntoCanvas { it.nativeCanvas.drawDrawable(drawable) } }
        } finally { linking = false }
    }
}
