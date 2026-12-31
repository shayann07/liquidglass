package com.wexpa.liquidglass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

/** The program of GlassLift.skiko.kt. An effect has one input here, so the four pictures lie under each other in it. */
private const val GLASS_LIFT_SOURCE = """
uniform shader content;
uniform float uStrip;
uniform float4 uBar;
uniform float4 uShares;
uniform float uMid;

float luma(float3 c) { return dot(c, float3(0.299, 0.587, 0.114)); }
float ramp(float y, float slope, float offset) { return clamp(y * slope + offset / 255.0, 0.0, 1.0); }

float4 at(float2 p, float strip) { return float4(content.eval(p + float2(0.0, strip * uStrip))); }

half4 main(float2 p) {
    if (p.y >= uStrip) return half4(0.0);
    float3 d = at(p, 0.0).rgb;
    float3 r = at(p, 1.0).rgb;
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
    d = min(d + uMid * min(ramp(luma(at(p, 2.0).rgb), 21.25, -871.25), mids), 1.0);
    float4 under = at(p, 3.0);
    float type = min(ramp(y, -2.0, 360.0) + ramp(luma(under.rgb), 0.33, 186.0) * under.a, 1.0);
    d -= inBar * max(d - type, 0.0);
    return half4(half3(d), 1.0);
}
"""

private val liftShader: RuntimeShader? by lazy {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) null else RuntimeShader(GLASS_LIFT_SOURCE)
}

internal actual class GlassLift {
    actual fun record(
        into: GraphicsLayer, base: GraphicsLayer, size: IntSize,
        raw: GraphicsLayer, local: GraphicsLayer,
        page: GlassOnce, pageLayer: GraphicsLayer, pageAt: Offset, scale: Float,
        bar: Rect, weights: GlassLiftWeights,
    ) {
        val height = size.height.toFloat()
        into.record(Density(1f), LayoutDirection.Ltr, IntSize(size.width, size.height * 4)) {
            listOf(base, raw, local).forEachIndexed { i, layer ->
                translate(0f, i * height) { clipRect(0f, 0f, size.width.toFloat(), height) { drawLayer(layer) } }
            }
            translate(0f, 3 * height) {
                clipRect(0f, 0f, size.width.toFloat(), height) {
                    translate(pageAt.x, pageAt.y) { scale(scale, scale, pivot = Offset.Zero) { drawLayer(pageLayer) } }
                }
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val shader = liftShader ?: return
        shader.setFloatUniform("uStrip", height)
        shader.setFloatUniform("uBar", bar.left, bar.top, bar.width, bar.height)
        shader.setFloatUniform("uShares", weights.plain, weights.broad, weights.colour, weights.local)
        shader.setFloatUniform("uMid", weights.mid)
        into.renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
}
