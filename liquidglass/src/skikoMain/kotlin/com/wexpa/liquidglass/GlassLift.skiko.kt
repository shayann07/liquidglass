package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Drawable
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

/**
 * The colour filters and blend modes of the passes, step by step (GlassBroad… in LiquidGlass.kt): a pass of `Plus` ends at white,
 * `Lighten` and `Darken` at a share take that share of the difference.
 */
private const val GLASS_LIFT_SOURCE = """
uniform shader base;
uniform shader raw;
uniform shader local;
uniform shader page;
uniform float uRawScale;
uniform float uLocalScale;
uniform float3 uPage;
uniform float4 uBar;
uniform float4 uShares;
uniform float uMid;

float luma(float3 c) { return dot(c, float3(0.299, 0.587, 0.114)); }
float ramp(float y, float slope, float offset) { return clamp(y * slope + offset / 255.0, 0.0, 1.0); }

half4 main(float2 p) {
    float3 d = base.eval(p).rgb;
    float3 r = raw.eval(p * uRawScale).rgb;
    float y = luma(r);
    float3 vivid = clamp(r * 1.8 - 0.8 * y, 0.0, 1.0);
    float mids = ramp(y, -12.75, 918.0);
    d += r * uShares.x + r * mids * uShares.y;
    d += vivid * (ramp(y, 12.75, -663.0) * uShares.z + ramp(y, 2.629, -320.7) * uShares.y);
    d = min(d, 1.0);
    float2 h = uBar.zw * 0.5;
    float2 q = abs(p - uBar.xy - h) - h + h.y;
    float inBar = clamp(0.5 - (length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - h.y), 0.0, 1.0) * uShares.w;
    float floorTone = min(ramp(y, 1.93, 26.2), ramp(y, -5.02, 387.6));
    d += inBar * max(floorTone - d, 0.0);
    d = min(d + uMid * min(ramp(luma(local.eval(p * uLocalScale).rgb), 21.25, -871.25), mids), 1.0);
    float4 under = page.eval((p - uPage.xy) / uPage.z);
    float type = min(ramp(y, -2.0, 360.0) + ramp(luma(under.rgb), 0.33, 186.0) * under.a, 1.0);
    d -= inBar * max(d - type, 0.0);
    return half4(half3(d), 1.0);
}
"""

private val liftEffect: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_LIFT_SOURCE) }

internal actual class GlassLift {
    private val base = GlassOnce()
    private val raw = GlassOnce()
    private val local = GlassOnce()
    private var page: GlassOnce? = null
    private var pageLayer: GraphicsLayer? = null
    private var size = IntSize.Zero
    private var linking = false
    private var uniforms: (RuntimeShaderBuilder) -> Unit = {}

    private val drawable by lazy { object : Drawable() {
        override fun onGetBounds() = org.jetbrains.skia.Rect.makeWH(size.width.toFloat(), size.height.toFloat())
        override fun onDraw(canvas: Canvas?) {
            canvas ?: return
            // As in [GlassOnce]: Skiko has to be told which layers this is drawn from.
            if (linking) { for (once in listOf(base, raw, local)) once.link(canvas); pageLayer?.takeIf { !it.isReleased }?.let { glassDrawOn(canvas, it, size) }; return }
            val shaders = listOf("base" to base, "raw" to raw, "local" to local, "page" to (page ?: return)).map { (name, once) -> name to (once.shaderNow() ?: return) }
            val builder = RuntimeShaderBuilder(liftEffect)
            for ((name, shader) in shaders) builder.child(name, shader)
            uniforms(builder)
            builder.makeShader().closing { shader -> Paint().closing { paint -> paint.shader = shader; canvas.drawRect(onGetBounds(), paint) } }
        }
    } }

    actual fun record(
        into: GraphicsLayer, base: GraphicsLayer, size: IntSize,
        raw: GraphicsLayer, rawSize: IntSize, rawScale: Float,
        local: GraphicsLayer, localSize: IntSize, localScale: Float,
        page: GlassOnce, pageLayer: GraphicsLayer, pageAt: Offset, scale: Float,
        bar: Rect, weights: GlassLiftWeights,
    ) {
        this.base.of(base, size); this.raw.of(raw, rawSize); this.local.of(local, localSize)
        this.page = page; this.pageLayer = pageLayer; this.size = size
        uniforms = { b ->
            b.uniform("uRawScale", rawScale); b.uniform("uLocalScale", localScale); b.uniform("uPage", pageAt.x, pageAt.y, scale)
            b.uniform("uBar", bar.left, bar.top, bar.width, bar.height)
            b.uniform("uShares", weights.plain, weights.broad, weights.colour, weights.local); b.uniform("uMid", weights.mid)
        }
        drawable.notifyDrawingChanged()
        linking = true
        try {
            into.record(Density(1f), LayoutDirection.Ltr, size) { drawIntoCanvas { it.nativeCanvas.drawDrawable(drawable) } }
        } finally { linking = false }
    }
}
