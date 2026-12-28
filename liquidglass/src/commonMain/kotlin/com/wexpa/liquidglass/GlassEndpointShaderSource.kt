package com.wexpa.liquidglass

/**
 * The aperture pass of the exact endpoint compositor.
 *
 * `V3-MODEL.md` section 8: with `B0` the page material without semantic ink, `B1` the same
 * material seen through the selector, `U0 = (c0, a0)` the ordinary ink and `U1 = (c1, a1)` the
 * selected ink at its refracted source position, the complete endpoint images are
 *
 * ```
 * C0 = c0 + (1 - a0) B0
 * C1 = c1 + (1 - a1) B1
 * C  = (1 - m) C0 + m C1
 * ```
 *
 * for aperture coverage `m`. The common shortcut — mix the ink alone and alpha-over it on
 * separately mixed material — differs from this by `m (1 - m) (a1 - a0) (B1 - B0)`, which is
 * largest exactly at a moving rim, where both glyph coverage and material are changing. That
 * cross term is the ghost.
 *
 * `C0` is already on the canvas. Legacy input contains a complete opaque `C1`; Calm packs
 * `(B1, 1)` and `(c1, a1)` into separate vertical strips and combines them here, avoiding the
 * intermediate 8-bit rounding of `C1`. Both return `(m C1, m)` for ordinary source-over on `C0`.
 * The packed strip offset is in native pixels; its storage half always returns transparent.
 *
 * It carries only the geometry it needs to recompute the same coverage the two passes used, so
 * no fourth transcription of the outline exists.
 */
internal val GLASS_ENDPOINT_SHADER_SOURCE = """
uniform shader endpoint;       // composed C1, or opaque B1
uniform shader ink;            // separate premultiplied ink at matching coordinates when uInkStrip > 0
uniform shader field;          // sampled distance field, used only when uShapeKind is 1

uniform float2  uSize;
uniform float   uPad;
uniform float2  uCrop;         // this layer's corner inside the padded frame, whole px
uniform float   uInkStrip;     // 0 = composed C1; positive = B1 above a separate premultiplied ink strip
uniform float4  uRadii;
uniform float4  uFuse;
uniform float2  uFuseShape;
uniform float2  uLayer;        // y: 1 when the body uFuse names draws itself
uniform float   uCornerPower;
uniform float   uShapeKind;
uniform float   uFieldRange;
uniform float   uFieldScale;
uniform float4  uBody;
uniform float   uBodyY;
uniform float   uBodyKind;     // 1 = V3 two-disk body, 2 = the pose body, 0 = uRadii
uniform float4  uPoseA;        // the 2x2 pose matrix A, row major
uniform float4  uPoseAInv;     // its inverse
uniform float4  uPoseC;        // (cx, cy) reference centre, (bx, by) = k / R
uniform float4  uPoseD;        // (spine, radius, scaleX, band)
uniform float4  uPoseE;        // (squircle, exponent, wall, reach): the superellipse blend (#93), the end wall's press (#238), beyondLens
uniform float4  uContour;      // the pose body's light outer contour (GlassStyle.outerContour below 0): strength, share at the lit poles, light x, y

$GLASS_ANALYTIC_NORMAL_SKSL

$GLASS_BODY_SKSL

$GLASS_POSE_SKSL

float sdRoundRect(float2 p, float2 halfSize, float4 r) {
    float2 rr = (p.x > 0.0) ? r.yz : r.xw;
    float radius = (p.y > 0.0) ? rr.y : rr.x;
    radius = min(radius, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - halfSize + radius;
    return min(max(q.x, q.y), 0.0) + lnNorm(max(q, float2(0.0)), uCornerPower) - radius;
}

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float sdShape(float2 p, float2 halfSize) {
    if (uBodyKind > 0.5) {
        float b = (uBodyKind > 1.5) ? poseQuery(p, uPoseA, uPoseAInv, uPoseC, uPoseD).x : bodyQuery(p, uBody, uBodyY).x;
        if (uFuseShape.y > 0.0) {
            b = smin(b, sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x)), uFuseShape.y);
        }
        return b;
    }
    if (uShapeKind < 0.5) {
        float d = sdRoundRect(p, halfSize, uRadii);
        if (uFuseShape.y > 0.0) {
            d = smin(d, sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x)), uFuseShape.y);
        }
        return d;
    }
    float2 layerCoord = (p + halfSize + float2(uPad)) * uFieldScale;
    float stored = float(field.eval(layerCoord).r);
    return (stored - 0.5) * 2.0 * uFieldRange;
}

// What this body draws of its joined outline when the neighbour draws itself (uLayer.y): its own body and the neck, never
// a second copy of the neighbour. The neck is where the join bulges past the neighbour's own outline, other - d; it ends
// where the bulge does. It is whole at half the bulge the rim's mute takes, or a neck one layer pixel wide loses its joint.
float fusedOwnKeep(float2 p, float2 halfSize, float d) {
    if (uLayer.y < 0.5 || uFuseShape.y <= 0.0 || uShapeKind > 0.5) return 1.0;
    float own = (uBodyKind > 1.5) ? poseQuery(p, uPoseA, uPoseAInv, uPoseC, uPoseD).x
        : ((uBodyKind > 0.5) ? bodyQuery(p, uBody, uBodyY).x : sdRoundRect(p, halfSize, uRadii));
    float other = sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x));
    float k = uFuseShape.y;
    return max(clamp(0.5 - own, 0.0, 1.0), smoothstep(0.015 * k + 0.01, 0.05 * k + 0.02, other - d));
}

// GlassShaderSource's outerContourLine and outerContourAlpha for the pose body, as black: what lies outside the aperture is
// already on the canvas, so the light appearance's plus-darker blend is not available here. Over white the two are the same.
float poseContour(float2 p, float d) {
    float band = max(min(0.67 + 0.66 * d, max(2.3 - 1.2 * d, 1.35 - 0.6 * d)), 0.0);
    if (band <= 0.0) return 0.0;
    float2 n = poseQuery(p, uPoseA, uPoseAInv, uPoseC, uPoseD).yz;
    float side = pow(max(1.0 - abs(dot(n, uContour.zw)), 0.0), 0.75);
    return clamp(band * -uContour.x * mix(uContour.y, 1.0, side), 0.0, 1.0);
}

half4 main(float2 coord) {
    // A packed input stores ink below the visible material. Storage is never visible output.
    if (uInkStrip > 0.0 && coord.y >= uInkStrip) return half4(0.0);
    float2 local = coord + uCrop - float2(uPad);
    float2 halfSize = uSize * 0.5;
    float2 p = local - halfSize;
    if (uBodyKind > 1.5 && beyondLens(p, uPoseA, uPoseC, uPoseD, uPoseE.w)) return half4(0.0);
    float d = sdShape(p, halfSize);
    // A one-pixel box ramp across the outline: iOS 27 covers its outermost pixel fully and its AA spans 1.00 px
    // (Safari lab circles and capsules, m202c, 0.017 rms). The earlier 1.5 px smoothstep let 2/27 of the backdrop
    // into the outermost pixel, dimming the rim there and tying it to the backdrop.
    float keep = fusedOwnKeep(p, halfSize, d);
    float coverage = clamp(0.5 - d, 0.0, 1.0) * keep;
    // The line follows the joined outline as well: round the neighbour it is the neighbour's own.
    float contour = (uContour.x < 0.0 && uBodyKind > 1.5) ? poseContour(p, d) * keep * (1.0 - coverage) : 0.0;
    if (coverage <= 0.0) {
        return half4(0.0, 0.0, 0.0, half(contour));
    }
    // The endpoint layer is opaque wherever coverage is non-zero, so this is (m * C1, m): a
    // premultiplied colour whose ordinary source-over completes the coverage equation.
    if (uInkStrip > 0.0) {
        float4 material = float4(endpoint.eval(coord));
        float4 selected = float4(ink.eval(coord));
        // Compose and mask before the single output write, avoiding a rounded C1 intermediate.
        return half4((selected + (1.0 - selected.a) * material) * coverage + float4(0.0, 0.0, 0.0, contour));
    }
    half4 c = endpoint.eval(coord);
    return c * half(coverage) + half4(0.0, 0.0, 0.0, half(contour));
}
"""
