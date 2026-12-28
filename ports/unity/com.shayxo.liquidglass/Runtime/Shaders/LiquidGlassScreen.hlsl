// Apache-2.0. Shared by the Built-in and URP shaders: maps the material's layer pixels onto a screen
// texture (the GrabPass copy or URP's opaque texture) through screen-space derivatives, so a refracted
// read lands where the glass's own pixel grid says, whatever the quad's scale or rotation.
#ifndef LIQUIDGLASS_SCREEN_INCLUDED
#define LIQUIDGLASS_SCREEN_INCLUDED

float2 _LayerSize;  // the padded glass in device pixels (GlassSurface.cs)

static float2 lgScreenUV;   // this fragment's screen-texture uv
static float2 lgLayerPx;    // this fragment's layer pixel
static float2x2 lgJacobian; // d(screen uv) / d(layer px)

// The layer pixel for a mesh uv: x right, y down (uv's v points up in Unity).
float2 LiquidGlassLayerPixel(float2 uv) { return float2(uv.x, 1.0 - uv.y) * _LayerSize; }

// Call once per fragment, outside any branch or loop (it takes derivatives).
void LiquidGlassBeginFragment(float2 layerPx, float2 screenUV)
{
    float2 dpx = ddx(layerPx), dpy = ddy(layerPx), dux = ddx(screenUV), duy = ddy(screenUV);
    float det = dpx.x * dpy.y - dpy.x * dpx.y;
    float2x2 inverseP = float2x2(dpy.y, -dpy.x, -dpx.y, dpx.x) / (abs(det) > 1e-12 ? det : 1e-12);
    float2x2 u = float2x2(dux.x, duy.x, dux.y, duy.y);
    lgJacobian = mul(u, inverseP);
    lgScreenUV = screenUV;
    lgLayerPx = layerPx;
}

// Where the layer pixel p falls on the screen texture.
float2 LiquidGlassScreenUV(float2 p) { return lgScreenUV + mul(lgJacobian, p - lgLayerPx); }

// The material's numbers are for sRGB values. In a Linear project the screen texture holds linear light, so
// it is encoded on the way in and the result is decoded on the way out; a Gamma project needs neither.
float3 LiquidGlassFromScreen(float3 rgb)
{
#ifdef UNITY_COLORSPACE_GAMMA
    return rgb;
#else
    rgb = max(rgb, 0.0);
    return lerp(1.055 * pow(rgb, 1.0 / 2.4) - 0.055, rgb * 12.92, step(rgb, 0.0031308));
#endif
}

// Takes and returns premultiplied colour; the curve applies to the colour without its alpha.
float4 LiquidGlassToScreen(float4 c)
{
#ifdef UNITY_COLORSPACE_GAMMA
    return c;
#else
    float a = max(c.a, 1e-4);
    float3 rgb = max(c.rgb / a, 0.0);
    return float4(lerp(pow((rgb + 0.055) / 1.055, 2.4), rgb / 12.92, step(rgb, 0.04045)) * a, c.a);
#endif
}

#endif // LIQUIDGLASS_SCREEN_INCLUDED
