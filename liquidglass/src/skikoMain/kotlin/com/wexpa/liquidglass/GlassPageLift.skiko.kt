package com.wexpa.liquidglass

import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.IRect
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

/** False draws the lifts layer by layer, as Android does; the tests compare the two. */
internal var glassLiftsAtOnce = true

/** The arithmetic of the colour filters beside [GlassBroadContentLiftBlur], in 0-1 instead of 0-255, one program for all four parts. */
private val liftEffect: RuntimeEffect by lazy {
    RuntimeEffect.makeForShader("""
        uniform shader raw;
        uniform shader local;
        uniform float uPart;
        uniform float3 uShares; // the plain share, the broad share, the weight of the coloured one
        const float3 kLuma = float3(0.299, 0.587, 0.114);
        float ramp(float y, float slope, float offset) { return clamp(slope * y + offset / 255.0, 0.0, 1.0); }
        half4 main(float2 p) {
            float3 page = raw.eval(p).rgb;
            float y = dot(page, kLuma);
            if (uPart < 0.5) {
                float3 apart = clamp(1.8 * page - 0.8 * y, 0.0, 1.0);
                float3 sum = page * (uShares.x + uShares.y * ramp(y, -12.75, 918.0))
                    + apart * (0.14 * uShares.z * ramp(y, 12.75, -663.0) + uShares.y * ramp(y, 2.629, -320.7));
                return half4(half3(min(sum, 1.0)), 1.0);
            }
            if (uPart < 1.5) return half4(half3(min(ramp(y, 1.93, 26.2), ramp(y, -5.02, 387.6))), 1.0);
            if (uPart < 2.5) {
                float near = dot(local.eval(p).rgb, kLuma);
                return half4(half3(min(ramp(near, 21.25, -871.25), ramp(y, -12.75, 918.0))), 1.0);
            }
            return half4(half3(ramp(y, -2.0, 360.0)), 1.0);
        }
    """.trimIndent())
}

internal actual fun createGlassLiftEffect(part: GlassLiftPart, key: GlassLiftKey): RenderEffect? {
    if (!glassLiftsAtOnce) return null
    val builder = RuntimeShaderBuilder(liftEffect)
    builder.uniform("uPart", part.ordinal.toFloat())
    builder.uniform("uShares", key.plain, key.broad, key.weight)
    // The layer's own rectangle, said outright: under a shader Skia widens the layer to all that the clip shows, and the blurs would
    // mix in the emptiness round it instead of repeating its edge.
    val layer = IRect.makeWH(key.size.width, key.size.height)
    fun blurred(sigma: Float) = ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP, null, layer)
    return blurred(key.rawSigma).closing { raw ->
        // The same filter twice is blurred once.
        if (part != GlassLiftPart.Mid) ImageFilter.makeRuntimeShader(builder, arrayOf("raw", "local"), arrayOf(raw, raw))
        else blurred(key.localSigma).closing { local ->
            ImageFilter.makeRuntimeShader(builder, arrayOf("raw", "local"), arrayOf(raw, local))
        }
    }.keptToLayer(layer.width.toFloat(), layer.height.toFloat(), 0f, strip = false).asComposeRenderEffect()
}
