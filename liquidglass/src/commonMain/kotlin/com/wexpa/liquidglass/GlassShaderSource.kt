package com.wexpa.liquidglass

/**
 * The glass shader, in the SkSL dialect shared by AGSL (Android 13+) and Skia (Desktop).
 *
 * Apple publishes no numbers for Liquid Glass — no blur radius, no index of refraction, no
 * falloff exponent, no specular formula. What it publishes is architecture and
 * direction-of-effect. This implements that architecture; the numbers are ours.
 *
 * The material is **displacement-first, blur-second**. Apple's own framing is that inversion:
 * earlier materials scattered light, this one bends and concentrates it. That single property
 * is what separates it from glassmorphism, and the rest follows from it:
 *
 *  1. **The sample region is larger than the element.** Apple describes the material as
 *     sampling content from an area larger than itself, and only *outward* displacement needs
 *     that. The host records a padded backdrop and passes [uPad]; the panel occupies the inset
 *     rect, so the rim reaches real content instead of clamping against its own edge.
 *  2. **The rim is sharper than the middle.** The edge band shows a compressed, warped,
 *     *legible* image of what lies just outside; the interior is soft. A backdrop blurred
 *     before the shader sees it cannot do this — the detail the rim exists to bend is already
 *     gone — so the scatter lives here, keyed to distance from the edge.
 *  3. **Parameters are keyed to element size.** Larger glass reads more opaque with deeper
 *     shadow and stronger lensing; smaller glass reads clearer. [uScale] carries that.
 *  4. **Tint is a tone mapping, not an overlay**, and it is per-pixel, because coloured glass
 *     really does vary with what is behind each point. Light/dark inversion is the opposite:
 *     one decision for the whole element, because symbols drawn on top have to flip in lockstep
 *     with it and only a scalar the host also gives the content layer can do that. So [uFlip]
 *     arrives already decided rather than being derived per pixel here.
 *  5. **The edge is lit, not outlined.** A dark border is the fastest way to make a material
 *     like this read as a drawn rectangle rather than a solid.
 */
internal val GLASS_SHADER_SOURCE = """
uniform shader content;        // padded backdrop, opaque by construction, unblurred
uniform shader field;          // sampled distance field, used only when uShapeKind is 1

uniform float2  uSize;         // panel size, px (not counting padding)
uniform float   uPad;          // px of backdrop recorded beyond each edge
uniform float4  uBackdrop;     // l, t, r, b of the region that actually holds recorded pixels
uniform float3  uBase;         // opaque ground the backdrop is painted on
uniform float4  uRadii;        // corner radii: top-left, top-right, bottom-right, bottom-left
uniform float4  uFuse;         // a rounded rect this shape fuses with: centre x, y, half width, half height
uniform float2  uFuseShape;    // that rect's corner radius, and the fusion width; width 0 disables it; a negative
                               // width joins that neighbour's neck on this shape's side while muting its joined rim (or
                               // marks an unfused accessory beside a pose lens so rim copies stay clear of the waist)

uniform float   uRefractBand;  // px from the rim over which refraction acts
uniform float   uRefractDepth; // px of displacement at the rim
uniform float   uIor;          // index of refraction; shapes the falloff, not its magnitude
uniform float   uBevelPower;   // bevel profile exponent: 2 a circular arc, 4 squircle-matched
uniform float   uCornerPower;  // OUTLINE corner exponent: 2 a circular arc, 4 an Apple squircle
uniform float   uShapeKind;    // 0 analytic rounded rect, 1 sampled field
uniform float   uFieldRange;   // px the sampled field's 0..1 range spans, centred on zero
uniform float   uFieldScale;   // layer px -> field texel; the field is stored downscaled
uniform float   uAberration;   // per-channel split as a fraction of the displacement
uniform float   uMirror;       // amplitude of the mirrored edge band (legacy profile only)
uniform float   uBlur;         // px radius of the fine interior scatter, tapering to 0 at the rim

uniform float   uProfile;      // 0 the legacy Snell bevel, 1 the measured fold lens (MODEL.md section 5)
uniform float   uFormation;    // measured lens: 0 a committed pull (small inward offset), 1 the fully formed fold
uniform float   uHeldLens;     // GlassProfile.Held: how far the tab-bar lens has formed, 0 to 1
uniform float   uBandBottom;   // the held lens's band where its rim faces down, as a share of uRefractBand; 0 keeps it (GlassStyle.bodyBandScale > 1)
uniform float   uHeldMagnification; // interior zoom of the held lens at full formation (GlassStyle.heldMagnification)
uniform float   uHeldGlow;     // share of the held lens inward rim glow that is drawn (GlassStyle.heldGlow)
uniform float   uFoldCorners;  // 0 folds every edge, 1 only corner arcs (GlassStyle.foldAtCorners); 1 + c also lenses the arcs at rest by c (GlassStyle.capFold)
uniform float   uRimMirror;    // reflective rim band fraction for the measured family; 0 the fold (GlassStyle.rimMirror)
uniform float   uRimMirrorGain; // mirrored depth per unit of band; 0 or 1 the plain mirror (GlassStyle.rimMirrorGain)
uniform float   uHeldGlowFloor; // 0 adds the held glow, 1 lays it as a floor under darker glass (GlassStyle.heldGlowFloor)
uniform float   uSoftDetail;   // 0 a dithered (rotated) fine scatter, 1 an unrotated one (GlassStyle.softDetail)
uniform float   uHeldEdgeTone; // grey of the held lens's outermost pixels, drawn as a line; 0 off (GlassStyle.heldEdgeTone)
uniform float   uHeldGlowReach; // px the held glow reaches inward; 0 uses the bevel (GlassStyle.heldGlowReach)
uniform float   uHeldEdgeRecovery; // layer-pixel recovery length; 0 preserves the narrow side contour
uniform float4  uHeldFree;     // a control's held bubble (GlassLensRim): px per dp, shade, crown, side; 0 the tab bar's lens
uniform float   uRestMap;      // resting-corner source map: 0 legacy, 1 the measured table (GlassRestMap)
uniform float   uWideStrip;    // layer row where a quarter-scale blurred copy of the backdrop starts; 0 disables it
uniform float   uWideScale;    // scale of that copy (0.25)
uniform float   uFineShare;    // the detail share k in lin = B + k (D - B) + c |D - B| (GlassStyle.fineShare)
uniform float   uDetailLift;   // the one-sided term c: + light glass, - dark glass (GlassStyle.detailLift)
uniform float   uToneCurve;    // the tone curve's bow: col += uToneCurve x (1 - x) per channel (GlassStyle.toneCurve)
uniform float   uDetailCross;  // 1 the measured four-tap detail copy, 0 the scatter; the host sets it from the reach (at most 1/3 dp)
uniform float3  uChromaGain;   // the measured colour transfer: chroma gain per channel at luma 0 (host, from GlassStyle.detailLift)
uniform float3  uChromaSlope;  // its change per unit of luma, per channel
uniform float   uChromaWeight; // how much of it applies; 0 the per-channel tone alone
uniform float   uWideKernel;   // px sigma of the wide kernel; also the fine term's spread across the element
uniform float   uLift;         // fixed luminance lift after the tint (the dark material's 35/255)
uniform float   uLiftAdapt;    // how far the lift falls with the wide-kernel luma (system backdrops: 0.864)

uniform float   uBevel;        // px width of the lit bevel (uRefractBand is 4-7x this)
uniform float2  uLight;        // unit vector toward the key light
uniform float   uSpecular;     // rim highlight intensity, 0..1
uniform float   uSpecularPow;  // rim highlight tightness
uniform float   uCounterLight; // how much of the key light reaches the side facing away, 0..1
uniform float   uEdgeLight;    // brightness of the outermost line relative to the bevel lobe
uniform float   uBevelPeak;    // where in the bevel the highlight peaks: 0 at the edge (chamfer), 0.4 inside (bead)
uniform float   uEdgeShadow;   // dark separating contour at the outermost pixel, 0..1
uniform float2  uTopShade;     // strength, reach px: a shade along the top (GlassTopShade, #128)
uniform float2  uFingerLight;  // strength, reach px: the light round the finger on a held bar (GlassFingerLight)
uniform float   uCapEdgeShadow; // the contour times 1 + this x nx^2: darker where it faces sideways (GlassStyle.capEdgeShadow)
uniform float2  uOuterContour;  // x: the dark contour outside the outline at the unlit sides, y: its share at the lit poles (GlassStyle.outerContour)
uniform float2  uLayer;        // x: layer pixels per screen pixel, 0 reads as 1; y: 1 when the body uFuse names draws itself, so only the neck to it is ours
uniform float   uRimSoft;      // px the compressed rim image is smeared along the normal
uniform float   uTintAbsorb;   // 0 tint as a blend, 1 tint as an absorbing medium
uniform float   uFresnel;      // Schlick rim reflectance gain
uniform float   uHiChroma;     // how much of the highlight is lightness rather than white
uniform float   uInnerShadow;  // strength of the inner thickness line

uniform float4  uTint;         // rgb + strength
uniform float4  uTintMaskX;   // inverse map from local pixels to native footprint: m00,m01,tx,enabled
uniform float4  uTintMaskY;   // m10,m11,ty,unused; footprint reuses field for pose bodies
uniform float   uAdaptive;     // how far the tint tone-maps against backdrop brightness
uniform float   uLegibility;   // how far local backdrop contrast raises tint strength
uniform float   uScale;        // element-size factor: 0 small and clear, 1 large and opaque
uniform float   uFlip;         // whole-element light/dark inversion, 0..1, decided by the host

uniform float2  uTouch;        // touch point in panel-local px
uniform float   uTouchAmt;     // press amount, 0..1
uniform float   uPressGrade;   // directional grade of a still press, share of full scale at the half short side (#114)
uniform float   uPressWhite;   // a quick-action press mixes the body toward white by this share (0 for every other glass)
uniform float   uMaterialize;  // 0 the shader is a pass-through of the backdrop, 1 full material
uniform float   uFrost;        // Reduce Transparency, 0..1
uniform float   uContrast;     // Increase Contrast, 0..1
uniform float4  uContrastSolid; // what it turns the glass into: rgb, and the share covered (glassContrastSolid); 0 on a lens
uniform float   uDebugCoverage;// diagnostic only: 1 = constant magenta times the production coverage, no material

uniform float4  uBody;         // V3 body: left centre x, right centre x, left radius, right radius, in the centred frame
uniform float   uBodyY;        // that body's shared centre y, same frame
uniform float   uBodyKind;     // 1 = V3 two-disk body, 2 = the pose body, 0 = uRadii
uniform float4  uPoseA;        // the 2x2 pose matrix A, row major
uniform float4  uPoseAInv;     // its inverse
uniform float4  uPoseC;        // (cx, cy) reference centre, (bx, by) = k / R
uniform float4  uPoseD;        // (spine, radius, scaleX, band)
uniform float4  uPoseE;        // (squircle, exponent, wall, reach): the superellipse blend (#93), the end wall's press (#238), beyondLens
uniform float   uEndpointAlpha;// 1 emits the opaque endpoint B1 instead of B1 premultiplied by coverage
uniform float   uEdgeFold;     // straight-run fold strength a in f(u) = u + a (1-u)^3; 0 keeps the shallow rest offset

$GLASS_ANALYTIC_NORMAL_SKSL

$GLASS_BODY_SKSL

$GLASS_POSE_SKSL

// A rounded rectangle whose corners are Lame curves rather than circular arcs.
//
// Apple's shapes are squircles, and Compose's RoundedCornerShape is a circular arc, so a
// panel drawn with the platform shape and lit by a circular-corner field is subtly wrong at
// exactly the place the eye checks. Swapping the corner's L2 norm for an Ln one fixes the
// outline without changing anything else; the field is no longer a true Euclidean distance in
// the corner, but its zero set is exact and its gradient points the right way, which is all
// the refraction and the lighting read from it.
float sdRoundRect(float2 p, float2 halfSize, float4 r) {
    float2 rr = (p.x > 0.0) ? r.yz : r.xw;
    float radius = (p.y > 0.0) ? rr.y : rr.x;
    radius = min(radius, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - halfSize + radius;
    return min(max(q.x, q.y), 0.0) + lnNorm(max(q, float2(0.0)), uCornerPower) - radius;
}

// Two shapes fused rather than merely overlapped: the polynomial smooth minimum, which pulls
// the surface out by up to k/4 where the two outlines cross and leaves each alone beyond k.
//
// This is what a tab bar does under a finger on iOS 27. The selection lens is proud of the bar,
// and where its outline crosses the bar's the silhouette does not make a crease: it bows out to
// meet it. Measured on the reference at the settled lens, the bar's top edge is 12 px above both
// outlines at the crossing and rejoins the flat run about 40 px away, which is k = 48 px, 16 pt
// (FINDINGS 23).
float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

$GLASS_OKLAB_SOURCE

// One backdrop sample, bounded by the region that actually holds recorded pixels.
//
// The layer is filled with the ground before the backdrop is drawn into it, so it is opaque by
// construction and any alpha shortfall here is filtering error at its own boundary rather than
// real transparency. Dividing it out reconstructs the colour; compositing toward the ground
// instead paints a halo of the ground colour around every panel.
// The shape, as a signed distance in px: negative inside, zero on the outline.
//
// Rectangles, rounded rectangles, capsules, circles and squircles all have a closed form and
// are evaluated directly. Anything else - a star, a blob, a hand-drawn GenericShape - has no
// closed form, so the host rasterises it once and measures it, and this reads the measurement.
// The two paths are interchangeable from here on: everything downstream asks the same two
// questions of whichever one is in play.
//
// The resting bar's outline eases from its straight runs into its round ends instead of meeting them at a circular
// arc's hard start. MEASURED on IMG_6756 5.0 and 34.2 s (bar 834 x 186 px at rest, half-level crossing, the same at
// all four corners): the top edge lies 0.4 / 1.2 / 1.7 / 1.5 / 1.0 / 0.5 / 0.2 px inside the capsule's at x = 57 / 67 /
// 77 / 87 / 97 / 107 / 117 px from the bar's end, and on it elsewhere. A bump through those readings: 0.0183 of the
// radius high, centred 0.12 of it past the arc's start, 0.40 wide (within 0.2 px; a fit). AUTHORED: that lengths
// scale with the radius, and the fade toward the centre line. Only the long capsule of a style that folds its caps
// (GlassStyle.capFold, the Calm bars), so every other outline is untouched.
float capEase(float2 p, float2 halfSize) {
    float r = halfSize.y;
    if (uFoldCorners <= 1.0 || halfSize.x <= 2.0 * r) return 0.0;
    float u = ((abs(p.x) - halfSize.x) / r + 0.88) / 0.40;
    if (abs(u) >= 1.0 || min(min(uRadii.x, uRadii.y), min(uRadii.z, uRadii.w)) < 0.95 * r) return 0.0;
    float v = 1.0 - u * u;
    return 0.0183 * r * v * v * smoothstep(0.0, 0.6, abs(p.y) / r);
}

float sdShape(float2 p, float2 halfSize) {
    if (uBodyKind > 0.5) {
        // A selector body joins a neighbour through the same neck (GlassTabBarAccessory.lensFusion).
        float b = (uBodyKind > 1.5) ? poseQuery(p, uPoseA, uPoseAInv, uPoseC, uPoseD).x : bodyQuery(p, uBody, uBodyY).x;
        if (uFuseShape.y > 0.0) {
            b = smin(b, sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x)), uFuseShape.y);
        }
        return b;
    }
    if (uShapeKind < 0.5) {
        float d = sdRoundRect(p, halfSize, uRadii) + capEase(p, halfSize);
        if (uFuseShape.y > 0.0) {
            d = smin(d, sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x)), uFuseShape.y);
        } else if (uFuseShape.y < 0.0 && uFuseShape.y > -1000.0) {
            float gap = abs(uFuse.x) - halfSize.x - uFuse.z;
            float k = -uFuseShape.y;
            if (k > gap) {
                float other = sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x));
                d = smin(d, other, k);
            }
        }
        return d;
    }
    // Field coordinates are the padded layer's, so undo the centring the caller applied — and
    // then scale into the field's own resolution, which is lower than the layer's because a
    // distance field is smooth and bilinear sampling puts back more than the halving takes out.
    float2 layerCoord = (p + halfSize + float2(uPad)) * uFieldScale;
    float stored = float(field.eval(layerCoord).r);
    return (stored - 0.5) * 2.0 * uFieldRange;
}

half3 backdropAt(float2 p) {
    float2 q = clamp(p, uBackdrop.xy, uBackdrop.zw);
    // The max changes no pixel, the test beside it already holds the alpha above it. It is for Skia on a GPU: where a layer
    // records nothing in reach, its shader compiler puts the constant half4(0) here, and a constant alpha as the divisor
    // is a compile error ("division by zero"), which loses the whole panel. See GlassEmptyInputTest.
    half4 c = content.eval(q);
    return (c.a > half(0.004)) ? c.rgb / max(c.a, half(0.004)) : half3(uBase);
}

float2 rotate(float2 v, float2 rot) {
    return float2(v.x * rot.x - v.y * rot.y, v.x * rot.y + v.y * rot.x);
}

// A cheap per-pixel angle; any hash with no visible structure will do.
float2 tapRotation(float2 coord) {
    float3 q = fract(float3(coord.x, coord.y, coord.x) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    float a = fract((q.x + q.y) * q.z) * 6.2831853;
    return float2(cos(a), sin(a));
}

// Nineteen taps: three rings of six at staggered angles plus the centre. Too few to blur
// legible text on their own, so the whole pattern is rotated per pixel and the ghosts break up
// into noise, which the eye integrates as blur. Only ever called with a radius that falls to
// zero at the rim, so the expensive case never coincides with the case that needs detail.
half3 blurredAt(float2 p, float radius, float2 rot) {
    if (radius < 0.5) {
        return backdropAt(p);
    }
    if (radius < 4.0) {
        // The measured fine kernel is under a point, and a sub-point Gaussian needs no nineteen
        // taps: a rotated square at 0.8 of the radius plus a double-weighted centre is within
        // noise of it and costs a quarter as much. Measured on a Pixel 7 with six panels: the
        // frame time this saves is the difference between the material and the budget.
        float r = radius * 0.8;
        half3 sum = backdropAt(p) * half(2.0);
        sum += backdropAt(p + r * rotate(float2( 1.0,  0.0), rot));
        sum += backdropAt(p + r * rotate(float2( 0.0,  1.0), rot));
        sum += backdropAt(p + r * rotate(float2(-1.0,  0.0), rot));
        sum += backdropAt(p + r * rotate(float2( 0.0, -1.0), rot));
        return sum * half(1.0 / 6.0);
    }
    float inner = radius * 0.55;
    float mid = radius * 0.8;
    half3 sum = backdropAt(p);
    sum += backdropAt(p + inner * rotate(float2( 1.000,  0.000), rot));
    sum += backdropAt(p + inner * rotate(float2( 0.500,  0.866), rot));
    sum += backdropAt(p + inner * rotate(float2(-0.500,  0.866), rot));
    sum += backdropAt(p + inner * rotate(float2(-1.000,  0.000), rot));
    sum += backdropAt(p + inner * rotate(float2(-0.500, -0.866), rot));
    sum += backdropAt(p + inner * rotate(float2( 0.500, -0.866), rot));
    sum += backdropAt(p + radius * rotate(float2( 0.866,  0.500), rot));
    sum += backdropAt(p + radius * rotate(float2( 0.000,  1.000), rot));
    sum += backdropAt(p + radius * rotate(float2(-0.866,  0.500), rot));
    sum += backdropAt(p + radius * rotate(float2(-0.866, -0.500), rot));
    sum += backdropAt(p + radius * rotate(float2( 0.000, -1.000), rot));
    sum += backdropAt(p + radius * rotate(float2( 0.866, -0.500), rot));
    sum += backdropAt(p + mid * rotate(float2( 0.966,  0.259), rot));
    sum += backdropAt(p + mid * rotate(float2( 0.259,  0.966), rot));
    sum += backdropAt(p + mid * rotate(float2(-0.707,  0.707), rot));
    sum += backdropAt(p + mid * rotate(float2(-0.966, -0.259), rot));
    sum += backdropAt(p + mid * rotate(float2(-0.259, -0.966), rot));
    sum += backdropAt(p + mid * rotate(float2( 0.707, -0.707), rot));
    return sum * half(1.0 / 19.0);
}

// The detail copy D of the measured material (#200): four taps at +-r along both axes, no centre. Its
// response to stripes is (1 + cos(2 pi r / P)) / 2: at r = 1 px (3x) 2 px stripes vanish and 4, 6 and 8 px
// keep 50, 75 and 85 %, where iOS keeps 0, 49, 73 and about 100 % (the lab stills, #199).
half3 detailAt(float2 p, float r) {
    if (r < 0.25) return backdropAt(p);
    return (backdropAt(p + float2(r, 0.0)) + backdropAt(p - float2(r, 0.0))
        + backdropAt(p + float2(0.0, r)) + backdropAt(p - float2(0.0, r))) * half(0.25);
}

// The resting pill's blur (#247): the centre and one ring of six at two thirds of the radius, seven samples where the scatter
// takes nineteen. On our own page text at 3 px/dp it stays 9 to 10 levels rms from a Gaussian of 8.5 px (nineteen 6, the
// five of the fine scatter at any radius 12 to 17), and the bar has already taken most of the text's contrast by then.
half3 pillBlurAt(float2 p, float radius) {
    float r = radius * 0.667;
    float2 a = float2(r, 0.0);
    float2 b = float2(0.5, 0.866) * r;
    float2 c = float2(-0.5, 0.866) * r;
    return (backdropAt(p) + backdropAt(p + a) + backdropAt(p - a) + backdropAt(p + b) + backdropAt(p - b)
        + backdropAt(p + c) + backdropAt(p - c)) * half(1.0 / 7.0);
}

float luma(half3 c) {
    return dot(float3(c), float3(0.2126, 0.7152, 0.0722));
}

// Superellipse bevel height h(e) = T * (1 - (1-e)^p)^(1/p), for e = depth/band in [0,1].
// This returns dh/ds, the surface slope: p = 2 is a true circular arc, p = 4 the
// squircle-matched profile. The slope is 0 at the inner edge of the band and diverges at the
// rim, so e is clamped a hair inside both ends.
float bevelSlope(float e, float p) {
    float u = 1.0 - clamp(e, 0.002, 0.998);
    float up = pow(u, p);
    return pow(u, p - 1.0) / pow(max(1.0 - up, 1e-4), 1.0 - 1.0 / p);
}

// Exact Snell deviation for a surface of that slope, returned as tan(theta - theta_t) via the
// tangent difference identity, so it contains no transcendental at all.
//
// The usual shortcut is slope * (1 - 1/n), which overestimates by about a fifth at this
// profile's own peak and diverges at the rim, which is why every shader that uses it also
// carries an ad-hoc clamp. The exact form is self-bounding: as the slope goes vertical it
// tends to sqrt(n^2 - 1), so no clamp is needed and the index of refraction becomes a knob on
// the shape of the falloff rather than on its magnitude.
float snellShift(float slope, float ior) {
    float inv = inversesqrt(1.0 + slope * slope);
    float si = slope * inv;
    float ci = inv;
    float st = si / max(ior, 1.0001);
    float ct = sqrt(max(1.0 - st * st, 0.0));
    return (si * ct - ci * st) / max(ci * ct + si * st, 1e-4);
}

$GLASS_SOURCE_MAP_SKSL

// GlassStyle.rimMirrorGain: how much deeper content the mirrored rim reaches per unit of band.
// 1 (or unset) is the plain mirror; below 1 the cap content is drawn out radially toward the rim.
float rimGain() { return (uRimMirrorGain > 0.0) ? clamp(uRimMirrorGain, 0.05, 1.0) : 1.0; }

// The measured family's source map, or the reflective rim (GlassStyle.rimMirror): within b of
// the band a pixel at depth u shows depth 2b - u, mirrored about b; inside it, identity.
// A moving held lens (GlassStyle.rimMirror with the held family): blend the held map toward the
// reflective rim at its caps by uFormation, here the lens's travel. Still lenses keep the map.
float heldMirror(float u, float map, float corner) {
    if (uRimMirror <= 0.0) return map;
    float b = clamp(uRimMirror, 0.0, 1.0);
    float mirrored = (u < b) ? (b + (b - u) * rimGain()) : u;
    float k = clamp(uFormation, 0.0, 1.0) * mix(1.0, corner, clamp(uFoldCorners, 0.0, 1.0));
    return mix(map, mirrored, k);
}

// The dark held lens's source depth, levelled off 3 % of the band inside the rim (see its use in main).
float heldLevel(float src) {
    return 0.03 + 0.1 * log(1.0 + exp((src - 0.03) / 0.1));
}

// The colour-split zone of the measured family: the fold's measured outer 0.28, or the
// reflective rim's own mirrored band when GlassStyle.rimMirror is set.
float rimZone(float u) {
    if (uRimMirror <= 0.0) return 1.0 - smoothstep(0.24, 0.32, u);
    float b = clamp(uRimMirror, 0.0, 1.0);
    return 1.0 - smoothstep(b * 0.8, b * 1.1, u);
}

float measuredSource(float u, float formation, float corner) {
    if (uRimMirror <= 0.0) return foldSource(u, formation, corner);
    float b = clamp(uRimMirror, 0.0, 1.0);
    float mirrored = (u < b) ? (b + (b - u) * rimGain()) : u;
    return mix(u, mirrored, clamp(formation, 0.0, 1.0));
}

// The wide tone kernel. The host records a quarter-scale copy of the padded backdrop under a
// real Gaussian blur into a strip below the sharp copy; sampling it is one bilinear tap. It only
// ever decides the material's tone, never its detail.
half3 wideAt(float2 p) {
    float2 q = clamp(p, uBackdrop.xy, uBackdrop.zw);
    float2 c = float2(q.x * uWideScale, uWideStrip + q.y * uWideScale);
    half4 s = content.eval(c);
    return (s.a > half(0.004)) ? s.rgb / max(s.a, half(0.004)) : half3(uBase);
}

// Tone-map one tint colour across the backdrop's brightness, the way a pane of coloured glass
// does: it darkens and saturates over bright ground, lifts and desaturates over dark ground,
// and stays recognisably the same colour throughout. At uAdaptive 0 it does nothing at all,
// which is what Apple's clear variant requires — it "does not have adaptive behaviours".
half3 toneMappedTint(half3 tint, float bgLuma, float adapt) {
    float g = clamp(bgLuma, 0.0, 1.0);
    float value = mix(1.0, mix(1.10, 0.88, g), adapt);
    float sat   = mix(1.0, mix(0.88, 1.06, g), adapt);
    half mean = half(dot(float3(tint), float3(1.0 / 3.0)));
    half3 shifted = half3(mean) + (tint - half3(mean)) * half(sat);
    return clamp(shifted * half(value), half3(0.0), half3(1.0));
}

// The outer contour's strength at a pixel [band] deep in its profile, for an outline normal [n]: zero at the lit
// poles (or uOuterContour.y of the side value), full at the unlit sides. uOuterContour.x > 0 is the opacity of a
// black layer (the dark appearance, multiplicative); x < 0 is the share of full scale a plus-darker blend removes
// from the backdrop (the light appearance, additive: iOS 27 removes 76 levels at 128 and at 255, m202d).
float outerContourAlpha(float2 n, float band) {
    float side = pow(max(1.0 - abs(dot(n, uLight)), 0.0), 0.75);
    // Authored, and only for the style it was measured on: the Control Center toggle (side strength 1, i.e.
    // GlassStyle.controlCenterTile) shows no contour within 20 degrees of the lit poles (flat to the page level there,
    // #206), which the 2.5 px band's wider reach would otherwise tint by up to 4 levels. Its gate closes below the 20
    // degree value (0.122) and is open by 35 degrees, so the diagonals and sides are unchanged. The navigation buttons
    // (0.61) are measured to keep a faint contour there (5.7% of the side value at 20 degrees) and are not gated.
    side *= mix(1.0, smoothstep(0.12, 0.28, side), step(0.995, uOuterContour.x));
    return clamp(band * abs(uOuterContour.x) * mix(uOuterContour.y, 1.0, side), 0.0, 1.0);
}

// The contour's profile at full scale, [d] px outside the outline. MEASURED on two lossless iOS 27 stills, the 144 px back button of
// Safari's bar over white in both appearances: least squares over every pixel of its upper half give the same profile in both,
// 0.66 / 1.02 / 1.20 / 1.15 / 0.85 / 0.55 / 0.34 / 0.15 / 0 at 0 / 0.5 / 0.75 / 1 / 1.25 / 1.5 / 1.75 / 2 / 2.25 px. Three straight
// runs through it that keep the exact 1 : 0.5 : 0 of an outline on the pixel grid (d = 0.5, 1.5, 2.5). The straight fall to 2.5 px
// it replaced fits those three rows as well, but drew a wider, paler line round a curve.
float outerContourLine(float d) {
    // The Control Center toggle (strength 1) keeps the straight fall: its own contour was measured apart (#206).
    if (uOuterContour.x >= 0.995) return clamp((2.5 - d) / 2.0, 0.0, 1.0);
    return max(min(0.67 + 0.66 * d, max(2.3 - 1.2 * d, 1.35 - 0.6 * d)), 0.0);
}

// The contour's profile in one layer pixel, [d] layer pixels outside the outline. Below full scale it is outerContourLine in SCREEN px,
// averaged over the part of the layer pixel that lies outside: at a lowered render scale the contour keeps its darkness instead of
// growing with the pixels. This is that line's integral from the outline to [t].
float outerContourArea(float t) {
    float v = clamp(t - 0.5, 0.0, 2.0);
    if (uOuterContour.x >= 0.995) return min(t, 0.5) + v - 0.25 * v * v;
    float u = clamp(t, 0.0, 2.25);
    if (u < 0.8763) return u * (0.67 + 0.33 * u);
    if (u < 1.5833) return u * (2.3 - 0.6 * u) - 0.7142;
    return u * (1.35 - 0.3 * u) + 0.0379;
}
float outerContourBand(float d) {
    if (uLayer.x <= 0.0 || uLayer.x >= 1.0) return outerContourLine(d);
    float a = max(d - 0.5, 0.0);
    float b = d + 0.5;
    if (b - a < 0.001) return 0.0;
    return clamp((outerContourArea(b / uLayer.x) - outerContourArea(a / uLayer.x)) * uLayer.x / (b - a), 0.0, 1.25);
}

// What this body draws of its joined outline when the neighbour draws itself (uLayer.y): its own body and the neck, never
// a second copy of the neighbour. The neck is where the join bulges past the neighbour's own outline, other - d; it ends
// where the bulge does. It is whole at half the bulge the rim's mute takes, or a neck one layer pixel wide loses its joint.
float fusedOwnKeep(float2 p, float2 halfSize, float d) {
    if (uLayer.y < 0.5 || uFuseShape.y <= 0.0 || uShapeKind > 0.5) return 1.0;
    float own = (uBodyKind > 1.5) ? poseQuery(p, uPoseA, uPoseAInv, uPoseC, uPoseD).x
        : ((uBodyKind > 0.5) ? bodyQuery(p, uBody, uBodyY).x : sdRoundRect(p, halfSize, uRadii) + capEase(p, halfSize));
    float other = sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x));
    float k = uFuseShape.y;
    return max(clamp(0.5 - own, 0.0, 1.0), smoothstep(0.015 * k + 0.01, 0.05 * k + 0.02, other - d));
}

half4 main(float2 coord) {
    // The panel is inset inside the padded backdrop.
    float2 local = coord - float2(uPad);
    float2 halfSize = uSize * 0.5;
    float2 p = local - halfSize;
    if (uBodyKind > 1.5 && beyondLens(p, uPoseA, uPoseC, uPoseD, uPoseE.w)) return half4(0.0);

    float d = sdShape(p, halfSize);
    // A one-pixel box ramp across the outline: iOS 27 covers its outermost pixel fully and its AA spans 1.00 px
    // (Safari lab circles and capsules, m202c, 0.017 rms). The earlier 1.5 px smoothstep let 2/27 of the backdrop
    // into the outermost pixel, dimming the rim there and tying it to the backdrop.
    float coverage = clamp(0.5 - d, 0.0, 1.0);
    // The contour outside the outline (GlassStyle.outerContour): its first three pixel centres outside weigh 1 : 0.5 : 0
    // and the outermost wholly covered pixel is untouched. iOS 27 measured 1 : 0.5 : 0 in both appearances, at the sides and the poles
    // (Safari lab pill, unlit side and top pole, m202c; fitted by m202d, worst row error 1.1 levels).
    float outerBand = (uOuterContour.x != 0.0) ? outerContourBand(d) : 0.0;
    // Two bodies joined through a neck (a tab bar and its search button, uFuseShape.y != 0): once the smoothing
    // spans the gap (k > gap), both sides evaluate the same smin silhouette, mute their own contour, bevel, specular,
    // inner line and cap fold across the entire joined throat (including the centreline y = 0 so no 51-grey cap rim
    // flashes inside the neck), and hand over tone along a soft curved ramp around the bar's own rounded cap
    // (d_bar in -7..+3 px) instead of a straight vertical bisector (#235). Resting frames (k <= gap) are untouched.
    // The mute's ramp starts a hundredth of a pixel up: as the join's width k runs out to nothing while the two bodies
    // still overlap, rawD - d is rounding noise and a ramp scaled by k alone switched the rim on and off pixel by pixel.
    float fuseMute = 0.0;
    float fuseKeep = 1.0;
    float fuseSideKeep = 1.0;
    float activeFuse = uFuseShape.y;
    if (uFuseShape.y != 0.0 && uBodyKind < 0.5 && uShapeKind < 0.5) {
        float gap = abs(uFuse.x) - halfSize.x - uFuse.z;
        float k = abs(uFuseShape.y);
        if (uFuseShape.y < 0.0) {
            activeFuse = max(k - gap, 0.0);
            if (k > gap) {
                float rawD = sdRoundRect(p, halfSize, uRadii) + capEase(p, halfSize);
                float other = sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x));
                float throat = smoothstep(k * 1.10, max(gap * 0.5, 0.0), other) * (1.0 - smoothstep(k, k * 1.20, rawD));
                fuseMute = max(smoothstep(0.015 * k + 0.01, 0.10 * k + 0.02, rawD - d), throat);
                fuseKeep = (uSpecular < 0.001)
                    ? smoothstep(-2.0, 0.0, other - rawD)
                    : smoothstep(-0.75, 0.75, other - rawD);
                fuseSideKeep = fuseKeep;
                if (uSpecular >= 0.001) outerBand *= (1.0 - fuseMute);
            }
        } else if (abs(uFuse.x) > halfSize.x && k > gap) {
            float rawD = sdRoundRect(p, halfSize, uRadii) + capEase(p, halfSize);
            float other = sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x));
            float throat = smoothstep(k * 1.10, max(gap * 0.5, 0.0), other) * (1.0 - smoothstep(k, k * 1.20, rawD));
            fuseMute = max(smoothstep(0.015 * k + 0.01, 0.10 * k + 0.02, rawD - d), throat);
            // On light glass (#239), each side owns coverage up to and including the bisector (other == rawD -> 1.0)
            // and yields past 2 px into the peer, so the accessory never overwrites the bar's saddle arm with white.
            if (uSpecular < 0.001) {
                fuseKeep = smoothstep(-2.0, 0.0, other - rawD);
            } else {
                outerBand *= (1.0 - fuseMute);
            }
        }
    }
    // The endpoint's material stays opaque: its aperture pass leaves the neighbour out instead.
    if (uEndpointAlpha < 0.5) fuseKeep *= fusedOwnKeep(p, halfSize, d);
    if (fuseKeep <= 0.0) return half4(0.0);
    // The outline's gradient over one pixel, taken once for the two places that read it: the contour drawn wholly
    // outside the shape, and the edge of light fused chrome (#239). Direct3D's compiler inlines sdShape at every
    // call and runs out of stack past nine of them (the Unity check and Qt Quick on Direct3D both crashed with
    // thirteen), so the two share these four.
    float lightFused = (uSpecular < 0.001 && uFuseShape.y != 0.0 && uBodyKind < 0.5 && uShapeKind < 0.5) ? 1.0 : 0.0;
    // Inside, that edge is the outermost 3 px (rimDark below) and nothing further in reads it: on a weak GPU these four took
    // a third of a joined bar's time (#250). A held lens's edge reaches further, so there it is taken everywhere.
    bool joinedEdge = lightFused > 0.5 && (d > -3.0 || uHeldLens > 0.0);
    float2 outline1 = float2(0.0);
    if ((coverage <= 0.0 && outerBand > 0.0) || joinedEdge) {
        outline1 = float2(sdShape(p + float2(1.0, 0.0), halfSize) - sdShape(p - float2(1.0, 0.0), halfSize),
            sdShape(p + float2(0.0, 1.0), halfSize) - sdShape(p - float2(0.0, 1.0), halfSize));
    }
    if (coverage <= 0.0) {
        if (outerBand <= 0.0) return half4(0.0);
        // Wholly outside: only the contour. Black at its opacity darkens what is behind it; the light appearance
        // plus-darkens the backdrop instead, so this pixel is the backdrop minus a fixed amount, opaque.
        float2 on = outline1 / max(length(outline1), 1e-5);
        float s = outerContourAlpha(on, outerBand);
        // Across a join's throat the smooth minimum falls more slowly than a true distance, so the line is wider there, and it is
        // paler for it: iOS's darkest pixel is 238 with 63 levels over the line's rows, where the full strength gave 228 and 110
        // (#239; IMG_7049, 12 held frames 36.9-39.9 s). FITTED: the root of the slope gives 238 and 62; the arms keep theirs.
        if (lightFused > 0.5) s *= sqrt(clamp(0.5 * length(outline1), 0.0, 1.0));
        if (uOuterContour.x < 0.0) return half4(max(backdropAt(coord) - half3(half(s)), half3(0.0)), 1.0) * half(fuseKeep);
        return half4(0.0, 0.0, 0.0, half(s * fuseKeep));
    }
    if (uDebugCoverage > 0.5) {
        // Padding/coordinate diagnostic (Astra round 7): the geometry, field, recording and draw-back path
        // exactly as in production, with the material replaced by a flat colour, so a silhouette can be read
        // from coverage alone.
        return half4(1.0, 0.0, 1.0, 1.0) * half(coverage);
    }

    float scale = clamp(uScale, 0.0, 1.0);

    // Geometry. A one-pixel epsilon collapses the gradient magnitude from 1 to 0 to 1 across
    // the medial axis of a pill and leaves a one-pixel seam of zero refraction down its middle.
    // Widening the epsilon to the scale of the band lets the two sides cancel gradually, and
    // the gradient magnitude that falls out doubles as a confidence term that fades the lens
    // toward the axis instead of letting its direction flip.
    //
    // When the shape is analytic and its band stops short of the axis, none of that applies and
    // the normal has a closed form: four fewer field evaluations per pixel, and no fade.
    float inradius = min(halfSize.x, halfSize.y);
    float2 n;
    float axisFade;
    if (uBodyKind > 1.5) {
        // The pose body carries its own transformed normal from the same shared query that
        // produced d, so a deforming outline never falls back to a differenced estimate.
        float4 pq = poseQuery(p, uPoseA, uPoseAInv, uPoseC, uPoseD);
        n = float2(pq.y, pq.z);
        axisFade = 1.0;
    } else if (uBodyKind > 0.5) {
        // The V3 body carries its own exact normal from the same shared query that produced d,
        // so a deforming outline never falls back to a differenced estimate of itself.
        float4 bq = bodyQuery(p, uBody, uBodyY);
        n = float2(bq.y, bq.z);
        axisFade = 1.0;
    } else if (analyticNormalEligible(uShapeKind, uRefractBand, halfSize, activeFuse) > 0.5) {
        // The shared closed-form normal (GlassNormalSource.kt); the content and container shaders take
        // the same decision for equivalent geometry, so the three paths bend alike.
        n = analyticNormal(p, halfSize, uRadii, uCornerPower, uProfile);
        axisFade = 1.0;
    } else {
        float eps = clamp(uRefractBand * 0.3, 1.0, 16.0);
        float2 ex = float2(eps, 0.0);
        float2 ey = float2(0.0, eps);
        float2 g = float2(
            sdShape(p + ex, halfSize) - sdShape(p - ex, halfSize),
            sdShape(p + ey, halfSize) - sdShape(p - ey, halfSize));
        float gLen = length(g);
        n = g / max(gLen, 1e-5);
        axisFade = smoothstep(0.15, 0.80, gLen / (2.0 * eps));
    }

    float depth = max(-d, 0.0);

    // A dome field for wide shapes whose band reaches their own centre line.
    //
    // Distance-to-edge collapses along the medial axis of a long pill: the two sides cancel, the
    // gradient has no direction, and the fade above gives up refraction exactly down the spine.
    // Past an aspect ratio of 1.5, and once the band approaches the inradius, blend the distance
    // field into a dome instead — a smooth rectangular radius that is zero at the centre and one
    // on every edge, with a closed-form gradient everywhere and no axis to collapse on. The idea
    // is chrisbanes/haze's; the blend into our own field and profile is ours.
    //
    // Only the refraction reads this. The lighting keeps the true distance, because the lit edge
    // belongs to the outline and not to the dome.
    float aspect = max(halfSize.x, halfSize.y) / max(min(halfSize.x, halfSize.y), 1e-4);
    float domeWeight = (uBodyKind > 0.5) ? 0.0 :
        smoothstep(1.5, 3.0, aspect) *
        smoothstep(0.75, 1.0, uRefractBand / max(inradius, 1e-4));
    float opticalDepth = depth;
    // The refraction normal. Lighting reads n and the true-distance slope; only the bend reads the dome (#214).
    float2 nRefract = n;
    if (domeWeight > 0.001) {
        float2 q = p / max(halfSize, float2(1e-4));
        float2 q2 = q * q;
        float domeRadius = sqrt(clamp(q2.x + q2.y - q2.x * q2.y, 0.0, 1.0));
        opticalDepth = mix(depth, (1.0 - domeRadius) * uRefractBand, domeWeight);
        float2 domeGrad = float2(q.x * (1.0 - q2.y), q.y * (1.0 - q2.x));
        float domeLen = length(domeGrad);
        if (domeLen > 1e-4) {
            nRefract = normalize(mix(n, domeGrad / domeLen, domeWeight));
        }
        axisFade = mix(axisFade, 1.0, domeWeight);
    }

    float e = clamp(opticalDepth / max(uRefractBand, 0.001), 0.0, 1.0);
    float pw = max(uBevelPower, 1.5);
    // Skipped wherever the result is multiplied by zero, which on a card is nearly every pixel (#250): the bend past the band and
    // on the measured family, which replaces it below; the slope for the light where the bevel is not lit.
    bool bends = uProfile < 0.5 && e < 1.0;
    bool lit = depth < uBevel;
    float slope = (bends || lit) ? bevelSlope(e, pw) : 0.0;
    // Lighting's slope comes from the true distance, so the dome never changes the Fresnel term (#214).
    float slopeLight = (lit && domeWeight > 0.001) ? bevelSlope(clamp(depth / max(uRefractBand, 0.001), 0.0, 1.0), pw) : slope;

    // Refraction, normalised by the shift at the rim so uRefractDepth is literally the peak
    // displacement in px. Faded over the inner quarter of the band so the warp field is C1
    // where it meets the flat interior; a kink there resamples as a visible ring. The 1.5px
    // guard stops the outermost antialiased pixel fetching from beyond coverage.
    float bend = 0.0;
    if (bends) bend = snellShift(slope, uIor) / max(snellShift(bevelSlope(0.0, pw), uIor), 1e-4);
    bend *= smoothstep(1.0, 0.75, e) * axisFade * smoothstep(0.0, 1.5, depth);
    // The dome has no rim of its own, so its bend must still die at the real outline.
    bend *= mix(1.0, smoothstep(0.0, 2.0, depth), domeWeight);
    bend = clamp(bend, 0.0, 1.0);

    float mat = clamp(uMaterialize, 0.0, 1.0);
    float lens = uRefractDepth * mix(0.85, 1.25, scale) * mat;

    // The touch magnifier. Apple describes the material moving in tandem with the interaction
    // and illuminating from within, starting under the fingertip; this is the optical half of
    // that — the backdrop swells slightly toward the finger. A Gaussian of sigma = the panel's
    // short edge, so a press near one end still lifts the far end a little, which is what lets
    // a press on one member of a container light its neighbours with no extra term.
    float2 touchDelta = local - uTouch;
    float touchSigma = max(min(uSize.x, uSize.y), 1.0);
    float touchFall = exp(-dot(touchDelta, touchDelta) / (touchSigma * touchSigma))
        * clamp(uTouchAmt, 0.0, 1.0);
    float2 base = coord - touchDelta * (touchFall * 0.17);
    // Interior magnification of the held lens ([GlassStyle.heldMagnification]): the aperture
    // zooms about the body's centre, so the held item reads larger and the bar's own edge is
    // carried outward inside the lens, which is what the calm held references show. Zero for
    // every other profile, and it rises and falls with the lens itself.
    // The held magnification belongs to the INK pass only. Magnifying the material here carried
    // the bar's own edge outward inside the lens, and the strip between that edge and the rim
    // read as a grey haze over the page (FABLE r10 optics audit, items 2 and 13); in every
    // reference the bar's hairline lands 11-12 px INSIDE the rim and the overhang shows the
    // page. uHeldMagnification stays declared for the shared uniform contract.
    float magUnused = uHeldMagnification * 0.0;
    base += float2(magUnused, 0.0);

    // Sampling outward pulls the surroundings inward and compresses them into the rim band.
    // That is the only direction consistent with sampling "an area larger than itself", and it
    // is why the host has to record uPad beyond the edge.
    float measured = step(0.5, uProfile);
    float2 push = nRefract * bend * lens;
    // Dispersion. Legacy: blue carries the higher index and lands furthest out, as a fraction
    // of the displacement. Measured: red shows content 0.07 W deeper than blue, and only in the
    // mirrored zone; the stretched zone has no colour split at all (FINDINGS 1b).
    float split = uAberration * bend;
    float2 pushR = push * (1.0 - split);
    float2 pushB = push * (1.0 + split);
    // A formed tab-bar lens's mirrored rim copies of the fan (red or blue, by the sign of rimCopy) and of green (set in
    // the held branch below); zero elsewhere.
    float2 rimCopyFan = float2(0.0);
    float2 rimCopyStep = float2(0.0);
    float rimCopyGreen = 0.0;
    float rimCopyRise = 1.0;
    float2 rimCopyG = float2(0.0);
    float rimCopy = 0.0;
    // Its colours' second images through the map itself: red's deeper one where capSplit is positive, blue's where negative.
    float capSplit = 0.0;
    float2 capSplitDeep = float2(0.0);
    float2 capSplitShallow = float2(0.0);
    // Past the band resting glass shows what is under it, unmoved: the map gives exactly no shift there. The Control Center
    // tile's band is its own (0.175 of the inradius, below).
    float foldReach = max(max(uRefractBand, 0.001), (uOuterContour.x >= 0.995) ? 0.175 * inradius : 0.0);
    bool pastBand = uProfile < 1.5 && depth >= foldReach;
    if (measured > 0.5 && pastBand) {
        push = float2(0.0);
        pushR = float2(0.0);
        pushB = float2(0.0);
        bend = 0.0;
    } else if (measured > 0.5 && uProfile < 2.5) {
        // Inward only. A pixel at depth d shows content from depth s inside the same edge.
        // A held lens whose band its style widened (GlassStyle.bodyBandScale > 1, Calm's GlassCalmLensBand) keeps a
        // narrower band where its rim faces down (#94): a label sitting in a wide bottom band was swapped for mirrored
        // content and cut, where iOS keeps it and bends its ends along the rim (docs/2 8.6 s). uBandBottom 0 is off,
        // so every other style keeps its band. Authored.
        float heldBottom = step(1.5, uProfile) * (1.0 - step(2.5, uProfile)) * clamp(uHeldLens, 0.0, 1.0)
            * smoothstep(0.2, 0.8, nRefract.y);
        // The lens a hold, a drag or a throw formed on a pose selector (the tab bar's held material: a rim mirror with
        // uFoldCorners exactly 1) keeps its whole band where its rim faces down, and the flat-run depth of the top (#108)
        // there too: its ink no longer goes through this map (GlassContentShaderSource heldInkLens), so the label the
        // narrow band was protecting (#94) is not at stake, and iOS's lens is as dark and as deep under the bar's
        // lower edge as over its upper one (IMG_6756 43.79 s: a 22 px band top and bottom, the bar's edge 21-22 px
        // inside the rim on both; ours had 9 px at the bottom). A tap in transit and every other held lens keep #94's.
        float heldLensBody = step(1.5, uBodyKind) * step(0.0001, uRimMirror) * step(0.999, uFoldCorners) * (1.0 - step(1.001, uFoldCorners));
        float W = max(uRefractBand * mix(1.0, (uBandBottom > 0.0) ? uBandBottom : 1.0, heldBottom * (1.0 - heldLensBody)), 0.001);
        float u = clamp(depth / W, 0.0, 1.0);
        // Chrome at rest lenses at its corner arcs only; a field shape has no runs to exempt.
        float corner = (uBodyKind > 1.5)
            ? poseCorner(p, uPoseAInv, uPoseC, uPoseD)
            : ((uBodyKind > 0.5)
                ? bodyCorner(p, uBody, uBodyY)
                : ((uShapeKind < 0.5) ? cornerWeight(p, halfSize, uRadii) : 1.0));
        // The fold family, or the held-lens family blended from identity (GlassProfile.Held).
        float heldFamily = step(1.5, uProfile);
        float held = heldFamily * clamp(uHeldLens, 0.0, 1.0);
        // Held lens (#108): over the top run measure depth from the lens's flat top rather than the
        // squircle's curving contour so the bar's refracted edge stays level across the straight run,
        // and ease the outward pull near the crown ends (|x|/A in 0.52..0.74) so the edge curves up
        // into the rim as iOS's does instead of sagging (bottom keeps #94 uBandBottom untouched).
        // Authored against IMG_6756 44.0/46.5/47.5 s.
        float heldFlat = 0.0;
        // Which way round the lens a formed tab-bar lens's colours lead (below): +1 at its upper left and lower right
        // ends, -1 at the other two, 0 along its straight runs.
        float turn = 0.0;
        float dMap = depth;
        if (heldFamily > 0.5 && uBodyKind > 1.5) {
            float3 zi = poseInverse(p, uPoseAInv, uPoseC);
            if (zi.z > 0.5) {
                float2 z = zi.xy;
                float scX = (uPoseD.z == 1.0) ? 1.0 : max(uPoseD.z, 1e-6);
                float halfSp = uPoseD.x / scX;
                float rad = uPoseD.y;
                float yScale = length(float2(uPoseA.y, uPoseA.w));
                float flatDepth = max(rad - abs(z.y), 0.0) * yScale;
                // Straight-run membership in canonical z: flatDepth only matches the straight horizontal run,
                // so fade it out before the curved end-cap instead of mid-arc where flatDepth diverges from depth.
                float capPos = (abs(z.x / scX) - halfSp) / max(rad, 1e-4);
                float onRun = 1.0 - smoothstep(-0.15, 0.20, capPos);
                turn = heldLensBody * smoothstep(-0.20, 0.05, capPos) * ((nRefract.x * nRefract.y >= 0.0) ? 1.0 : -1.0)
                    * smoothstep(0.0, 0.25, abs(nRefract.y)) * smoothstep(0.01, 0.13, abs(nRefract.x));
                heldFlat = smoothstep(0.35, 0.80, mix(-nRefract.y, abs(nRefract.y), heldLensBody)) * onRun * held;
                dMap = mix(depth, flatDepth, heldFlat);
            }
        }
        float uHeld = clamp(dMap / W, 0.0, 1.0);
        // The resting map's weight: corner arcs, plus a capsule's straight runs on the measured map (#216).
        float restW = (uBodyKind < 0.5 && uShapeKind < 0.5) ? restCorner(corner, p, halfSize, uRadii) : corner;
        // Weight cap-mirror handoff by nRefract.x^2 on pose capsules so top/bottom meniscus arcs never step at |z.x| == halfSp (#236).
        float capMirrorW = (uBodyKind > 1.5 && heldFamily > 0.5) ? (corner * nRefract.x * nRefract.x) : corner;
        float src = mix(measuredSource(u, uFormation * mix(1.0, corner, clamp(uFoldCorners, 0.0, 1.0)), restW), mix(uHeld, heldMirror(uHeld, heldSourceSmooth(uHeld), capMirrorW), held), heldFamily);
        // GlassStyle.capFold (uFoldCorners above 1): the rounded ends of a resting bar lens what lies
        // beyond them, as the held lens does, while its straight runs keep the rest offset. The measured rest map
        // (uRestMap 1) already shows the ends as iOS does, all the way round, so it keeps its own map there.
        float capLens = clamp(uFoldCorners - 1.0, 0.0, 1.0) * corner * (1.0 - heldFamily) * (1.0 - fuseMute)
            * (1.0 - step(0.5, uRestMap));
        src = mix(src, heldSource(u), capLens);
        // All the way round a formed dark tab-bar lens the source depth levels off 3 % of the band (2.2 px)
        // inside the rim instead of running on outside the outline. Measured twice on iOS: over page text the twelve rows
        // under the crown all show the page row 2 px inside the rim (JGEY2190 24.33 s), and over black the image of the
        // bar's edge leaves its level run, curls up and meets the rim where the outline crosses that edge, closing the
        // dark crescent (LOLL8185 24.38 s). The softness was fitted to that line in a model of this map: 1.1 px rms over
        // 234 columns. Without it the crescent ran on and ended in a straight cut. On the sides it closes the crescent on
        // the rim while the lens reaches the bar's end, as iOS's does (LOLL8185 22.61 s); levelled along the top and
        // bottom alone, a second dark patch opened there.
        // The outline's tone over the formation tells the appearances apart, since both grow from 0 together: .36 on the
        // dark lens at every formation, .97 and more on the light one, which keeps the plain map.
        float darkLens = heldLensBody * held * step(0.0001, uBandBottom) * step(0.001, uHeldEdgeTone)
            * (1.0 - smoothstep(0.55, 0.85, uHeldEdgeTone / max(held, 0.0001)));
        if (darkLens > 0.0) {
            src = mix(src, heldLevel(src), darkLens);
            // Red and blue each show a second, fainter image through the same map read a little deeper or shallower: red
            // deeper at the upper right and lower left of the lens and blue at the other two. Where the map runs
            // inward it shows past the bar's own end (IMG_6756 35.50 s, rays into the far cap 75 / 60 / 45 degrees above and
            // below the axis: 16-20 levels of red above and 13-22 of blue below over the bar's 49, reaching 6 / 11 / 13 px
            // beyond the bar's edge; the other colour is 5-10 levels short for as far inside it). In the folded outer
            // band the map runs the other way, so the colours change ends there: the fan of the rim copies below.
            float swirl = 0.35 * W * abs(nRefract.x * nRefract.y);
            float2 uSplit = clamp(float2(depth + swirl, depth - swirl) / W, 0.0, 1.0);
            float deeper = mix(uSplit.x, heldMirror(uSplit.x, heldSourceSmooth(uSplit.x), capMirrorW), held);
            float shallower = mix(uSplit.y, heldMirror(uSplit.y, heldSourceSmooth(uSplit.y), capMirrorW), held);
            deeper = mix(deeper, heldLevel(deeper), darkLens) * W;
            shallower = mix(shallower, heldLevel(shallower), darkLens) * W;
            capSplit = -turn * darkLens * mat * axisFade * (1.0 - smoothstep(0.85 * W, W, depth + swirl))
                * smoothstep(0.12 * W, 0.24 * W, depth);
            capSplitDeep = -nRefract * (deeper - depth);
            capSplitShallow = -nRefract * (shallower - depth);
        }
        float dShift = mix(depth, dMap, heldFamily);
        float shift = (dShift < W) ? (src * W - dShift) : 0.0;
        // The Control Center tile's rim band (the style with outer contour 1, GlassStyle.controlCenterTile): iOS 27
        // shows the tile's whole interior, compressed, in the outer 0.17 of its inradius, with the centre at the rim.
        // Read on six inactive toggles of PUSM9766 (inradius 100.4 px) against their own interiors: along the unlit
        // flanks a pixel 16 / 14 / 12 / 10 px inside the rim shows the interior 75 / 71 / 66 / 60 px from the centre
        // (rms 0.9-1.3 levels), and on the colour tile's rays a pixel 6.4 px in shows it about 36 px from the centre
        // and one 3.4 px in about 15; from 17 px in the tile shows what is under it. Two straight runs through those
        // readings; lengths scale with the inradius (authored: one tile size was measured).
        if (uOuterContour.x >= 0.995 && uBodyKind < 0.5 && uProfile < 1.5) {
            float rin = min(halfSize.x, halfSize.y);
            float fromCentre = (depth <= 0.10 * rin) ? 5.8 * depth : 0.578 * rin + 2.8 * (depth - 0.10 * rin);
            shift = max(rin - fromCentre - depth, 0.0) * (1.0 - smoothstep(0.160 * rin, 0.175 * rin, depth));
        }
        // The fold samples inward only; the held lens pulls the exterior in, so its shift may
        // point outward, into the margin the host recorded for it. Along the held lens's dark
        // side step (#92 row 92.3), ramp the outward pull over 2.5 px so the outermost dark
        // contour does not pull bright exterior icons into the side line.
        float sideGuard = mix(1.5, 2.5, held * step(0.001, uHeldEdgeRecovery) * nRefract.x * nRefract.x);
        shift = mix(max(shift, 0.0), shift, max(heldFamily, capLens)) * mat * axisFade * smoothstep(0.0, sideGuard, depth);
        if (heldFamily > 0.5 && uBodyKind > 1.5 && shift < 0.0) {
            // Keep top/bottom straight-run refraction inward on flat resting pills (exp(p) <= 1.12), while proud flying tap
            // bubbles (exp(p) ~ 1.23, #236) and held lenses (exp(p) ~ 1.36) pull their full exterior meniscus band.
            // A tap's bubble in flight stands 1.16 of its pill (GlassTapBubbleHeightShare) and already shows the dark
            // trough and the bar's edge inside its top and bottom rims (IMG_7321 one-tab tap, 200 ms in: black 5 px
            // wide 6 px inside the rim, the edge's image 12 px inside), so the pull is whole by that size.
            float overBarY = smoothstep(1.10, 1.16, sqrt(abs(uPoseA.x * uPoseA.w - uPoseA.y * uPoseA.z)));
            shift *= mix(overBarY, 1.0, nRefract.x * nRefract.x);
        }
        // Dispersion lives in the fold's mirrored zone, and in the held lens's whole outer band.
        // The colour split lives where the fold does: at the caps when uFoldCorners confines it.
        float foldMask = mix(1.0, capMirrorW, clamp(uFoldCorners, 0.0, 1.0));
        float mirrorZone = mix(rimZone(u) * clamp(uFormation, 0.0, 1.0) * foldMask,
            (1.0 - smoothstep(0.45, 0.55, uHeld)) * held, heldFamily);
        float delta = mix(uAberration * 4.0 * abs(shift) * mirrorZone * mat,
            uAberration * 4.0 * abs(shift) * held * mat, heldFamily);
        push = -nRefract * shift;
        // The fold shows red the deeper content; the held lens shows blue the deeper content,
        // so blue's copy of the pulled-in edge lands outermost (FINDINGS 19). Inside the top run
        // (uHeld >= 0.25) damp the inward blue split to 0.48 so the growing outward shift does
        // not stretch blue five rows ahead of green into a navy band (#108), while keeping full
        // rim dispersion (uHeld <= 0.08), bottom rim fringe, and the outer shoulder's true-depth
        // red dispersion intact. Authored.
        float heldOrder = heldFamily * (1.0 - ((uRimMirror > 0.0) ? clamp(uFormation, 0.0, 1.0) * foldMask : 0.0));
        float heldSplitB = mix(0.48, 1.0, 1.0 - smoothstep(0.08, 0.25, uHeld));
        float heldSrcOrig = mix(u, heldMirror(u, heldSourceSmooth(u), capMirrorW), held);
        float heldShiftOrig = ((depth < W) ? (heldSrcOrig * W - depth) : 0.0) * mat * axisFade * smoothstep(0.0, 1.5, depth);
        float deltaR = mix(delta, uAberration * 4.0 * abs(heldShiftOrig) * held * mat, heldFamily * heldFlat);
        float dR = mix(deltaR, -deltaR, heldOrder);
        // Along a formed tab-bar lens's straight runs iOS's red and green images of the bar's edge fall on the same
        // row and only blue leads them (LOLL8185 21.82 s, the column through the crown: the edge's bright line peaks
        // at 69 / 75 / 71 on one row, blue already at 62 the row before); ours set red a full step behind green, which
        // drew a cyan line over a red one. A third of red's split stays (authored).
        float accWaistGate = 1.0;
        if (heldLensBody > 0.5 && uFuseShape.y != 0.0) {
            // Mute the secondary red/green rim copy and horizontal cap split inside the accessory body so prism
            // dispersion at the pinch notches stays intact while never pulling the accessory's foreground icon (#235).
            float accD = sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x));
            accWaistGate = smoothstep(-2.0, 6.0, accD);
        }
        float accCapSplit = mix(1.0, accWaistGate, nRefract.x * nRefract.x);
        // A bubble about its bar's height (a tap in flight) keeps a quarter of the split along its straight runs:
        // iOS's images of the bar's edge fall together there (IMG_7321 one-tab tap, 200 ms in: one neutral line,
        // 65 / 78 / 74 on three rows; the two-tab tap's crescent is edged by single lines), where the whole split
        // drew a navy band four rows deep with a green and a red line under it. The lens a hold has grown proud
        // keeps its own (the same ramp as the rim copies below). Authored: the quarter.
        float runSplit = mix(1.0, mix(0.25, 1.0, smoothstep(1.24, 1.32, sqrt(abs(uPoseA.x * uPoseA.w - uPoseA.y * uPoseA.z)))),
            heldFlat * heldLensBody);
        dR *= mix(1.0, 0.35, heldFlat * heldLensBody) * accCapSplit * runSplit;
        float dB = mix(delta, -delta * mix(1.0, heldSplitB, heldFlat), heldOrder) * accCapSplit * runSplit;
        // iOS's colours part ALONG the lens's rim, not across it: red looks a little anticlockwise of where green
        // does and blue a little clockwise. Along a straight run that changes nothing; at the round ends the image of
        // the bar's edge has blue leading green by 3-4 px at the upper left and lower right and by nothing at the
        // other two, with red on green's row at all four (LOLL8185 21.82 s, rays 20 degrees into each arc: 40 levels
        // of blue at 16 px where green reads 5, against 23-24 of both). Measured directions; the shares are authored.
        if (turn != 0.0) {
            dR *= mix(1.0, 0.1, abs(turn));
            dB *= mix(1.0, (turn > 0.0) ? 0.4 : 0.2, abs(turn));
        }
        float maxOutward = mix(0.0, max(uPad, W), heldOrder);
        float shiftR = max(shift + dR, -maxOutward);
        float shiftB = max(shift - dB, -maxOutward);
        pushR = -nRefract * shiftR;
        pushB = -nRefract * shiftB;
        bend = clamp(abs(shift) / W, 0.0, 1.0);
        // iOS 27's formed tab-bar lens shows a second, fainter copy of what lies deeper inside it just within its
        // rim: where the bar's bright edge enters the lens a coloured fan hugs the rim, with a narrower green one
        // outside it. The fan is RED at the lens's upper left and lower right and BLUE at its upper right and lower
        // left, the same turn as above; green is alike at all four, and along the straight runs there is none. Read
        // along rays 6-22 degrees into the four arcs of LOLL8185 21.82 s (lens 349 x 224 px, band W 74 px): the fan
        // shows the bar wherever `20 - 0.69 d` px exceeds the edge's depth on that ray (d the pixel's own depth: it
        // ends 8.7 / 10.2 / 12.5 / 15.2 px in where the edge is 14 / 13 / 11.5 / 9.5 px deep), green wherever
        // `18.5 - 0.95 d` does (5 / 6 / 7.2 / 9.7 px). The fan reads 22-38 levels over the bar's 48 and is striated:
        // a second, fainter line of the edge runs about 3.5 px outside the first (rays at 14 / 18 / 22 degrees: ridges
        // at 7 and 11, 9 and 13, 7 and 11 px), so it is drawn from two copies that far apart, 0.3 and 0.2 of the
        // image; green's falls from about 23 at 3 px to nothing at 13 px in (0.7 at the rim),
        // so the outermost pixels read green and the fan grows inside them (rays at 18 and 22 degrees: 13-19 at 3 px, 35-41
        // at 9-11 px; 0.45 of it at the rim). The brighter of the two images is kept, so over a lit backdrop, where the
        // main image is already the brighter, nothing changes. Authored: the fade-out by a third of the band, past
        // where the two images of the edge have met. (Until 22 December red alone was copied, at all four ends and
        // along the runs, as one flat band.)
        if (heldLensBody > 0.5) {
            // The copies belong to a lens a hold has grown well proud of its bar (LOLL8185: 223 px in a 186 px bar,
            // 1.38 of its resting pill). A tap's bubble in flight is about its bar's height (1.17 of the pill) and
            // shows none: on IMG_7321 the band under a two-tab tap's bubble reads red 0-8 over 15 rows 133 and 167 ms
            // in, where a copy of the bar would read 27-45. Authored: the ramp between the two sizes.
            float proudCopy = (uBodyKind > 1.5)
                ? smoothstep(1.24, 1.32, sqrt(abs(uPoseA.x * uPoseA.w - uPoseA.y * uPoseA.z)))
                : 1.0;
            capSplit *= accWaistGate * proudCopy;
            rimCopy = turn * held * mat * axisFade * accWaistGate * proudCopy
                * (1.0 - smoothstep(0.25 * W, 0.33 * W, depth));
            rimCopyFan = -nRefract * (max(0.27 * W - 0.69 * depth, 0.0) - depth);
            rimCopyG = -nRefract * (max(0.25 * W - 0.95 * depth, 0.0) - depth);
            rimCopyStep = nRefract * (0.033 * W);
            rimCopyGreen = 0.7 * (1.0 - depth / (0.175 * W));
            rimCopyRise = mix(0.45, 1.0, smoothstep(0.02 * W, 0.11 * W, depth));
        }
    }
    // The bubble a finger holds on a switch, a slider or a segment. Its rim is as wide as on a large lens, about 20 dp, where the tab
    // bar's map above is a share of the radius: on a small bubble that left the track's edge almost where it is. MEASURED on held
    // switches of iOS 27.4 (lossless stills at 3 px per pt, the track's edge followed along 40 rays): at 0.5 / 1 / 2 / 4.5 / 6 / 8.5 /
    // 12 pt inside the rim it shows what lies 4.7 pt deeper, 2.7 deeper, the same, 3.1 / 3.4 / 3.1 / 2.5 pt shallower; a segment's
    // bubble, half as large again, shows its track's edge moved by the same 3.1 pt. The two terms are a FIT, 0.2 pt.
    // From 16 pt inside nothing moves: a slider's 6 pt line, 1.5 pt off the middle line of its bubble, keeps its height (its stills, both
    // appearances), so the inward bend is gone by 0.86 of its reach. Where it starts to fade, 0.62, is AUTHORED. Under the round ends,
    // where the bend is radial, our line is still 1 pt thinner than the iPhone's.
    float seenDepth = depth;
    bool freeLens = uHeldFree.x > 0.0 && uHeldLens > 0.0 && uProfile > 1.5 && uProfile < 2.5;
    if (freeLens) {
        float k = uHeldFree.x;
        float radius = (uBodyKind > 1.5) ? uPoseD.y * length(float2(uPoseA.y, uPoseA.w)) : inradius;
        float reach = max(min(radius, 20.0 * k), 0.001);
        float held = clamp(uHeldLens, 0.0, 1.0) * mat * axisFade;
        float inward = sin(1.5707963 * clamp((reach - depth) / (0.74 * reach), 0.0, 1.0)) * (1.0 - smoothstep(0.62 * reach, 0.86 * reach, depth));
        float shift = (11.0 * k * exp(-depth / (1.65 * k)) - 3.45 * k * inward) * held;
        seenDepth = depth + shift;
        push = -nRefract * shift;
        pushR = push;
        pushB = push;
        rimCopy = 0.0;
        capSplit = 0.0;
        bend = clamp(abs(shift) / max(uRefractBand, 0.001), 0.0, 1.0);
    }
    if (uProfile >= 2.5) {
        // Do not layer a tab fold or fingertip-centred warp over a free magnifier.
        base = coord + clearLensDelta(p, halfSize, uHeldMagnification * mat);
        push = float2(0.0);
        pushR = float2(0.0);
        pushB = float2(0.0);
        bend = 0.0;
    }
    half3 sharp;
    float soften = uRimSoft * bend;
    // Without a colour split the three channels come from one place, and one sample is all of them.
    bool whole = soften <= 0.05 && pushR == push && pushB == push;
    if (soften > 0.05) {
        // Smear each channel along the normal, by an amount that grows with the bend.
        //
        // Where the rim compresses a hard boundary it lands as a single bright line, which reads
        // as a drawn stroke rather than as compressed image. Averaging three taps across the
        // direction the compression runs turns that line into the short gradient the reference
        // actually shows. After QWEA0/Liquid-Glass-Android, which calls it rimSoft.
        float2 sm = nRefract * soften;
        float2 cr = base + pushR;
        float2 cg = base + push;
        float2 cb = base + pushB;
        sharp = half3(
            (backdropAt(cr).r + backdropAt(cr - sm).r + backdropAt(cr + sm).r) / 3.0,
            (backdropAt(cg).g + backdropAt(cg - sm).g + backdropAt(cg + sm).g) / 3.0,
            (backdropAt(cb).b + backdropAt(cb - sm).b + backdropAt(cb + sm).b) / 3.0);
    } else if (whole) {
        sharp = backdropAt(base + push);
    } else {
        sharp = half3(
            backdropAt(base + pushR).r,
            backdropAt(base + push).g,
            backdropAt(base + pushB).b);
    }

    if (abs(rimCopy) > 0.001) {
        // From the pixel itself, not the magnified interior: the copies were read against the lens's own rim.
        half3 fan = backdropAt(coord + rimCopyFan) * half(0.3) + backdropAt(coord + rimCopyFan + rimCopyStep) * half(0.2);
        fan *= half(rimCopyRise * abs(rimCopy));
        if (rimCopy > 0.0) sharp.r = max(sharp.r, fan.r); else sharp.b = max(sharp.b, fan.b);
        if (rimCopyGreen > 0.0) sharp.g = max(sharp.g, half(rimCopyGreen * abs(rimCopy)) * backdropAt(coord + rimCopyG).g);
    }

    // Scatter, keyed to distance from the edge. Squared, so the crisp compressed image stays
    // tight against the rim while the displacement itself still spans the whole band.
    // A soft copy ([GlassStyle.softDetail]) samples its scatter unrotated: the rotation is what
    // turns a sparse kernel's ghosts into grain.
    float2 rot = (uSoftDetail >= 0.5) ? float2(1.0, 0.0) : tapRotation(coord);
    // The softened copy is read by the share k, by the one-sided term c |D - B| and by the legibility contrast below.
    // Toward Tinted k and c both approach 0 and the copy would be thrown away, so it fades out (authored): its weight
    // rises from 0 to 1 as the larger of k and |c| goes from 0.02 to 0.10, and at weight 0 the sharp copy stands in and
    // the kernel is skipped. The legibility contrast it feeds fades with the same weight. A hard switch at 0.02 turned
    // both off in one tint step (12.8 dark, 14.4 light levels rms over 6 px stripes at Tint 97 to 98). Without the
    // wide kernel the copy is always drawn at full weight.
    float detailWeight = (uWideStrip >= 1.0) ? smoothstep(0.02, 0.10, max(uFineShare, abs(uDetailLift))) : 1.0;
    // On the measured rest map a soft copy stays soft up to the outline: iOS's bar shows the text it mirrors along its
    // bottom edge at about half the contrast of the text inside (#247), where a scatter that narrows to nothing at the
    // rim drew it crisp. So does a scatter wide enough to be a blur, on any map: the resting pill's, a third of its band (#247).
    // The ramp is authored; it lets the pill's blur go smoothly as the pill turns into the lens.
    float softRim = (uSoftDetail >= 0.5) ? max(step(0.5, uRestMap), smoothstep(0.05, 0.2, uBlur / max(uRefractBand, 1.0))) : 0.0;
    half3 soft = sharp;
    float contrast = 0.0;
    if (detailWeight > 0.0) {
        half3 detailCopy = (uDetailCross >= 0.5) ? detailAt(base + push, uBlur * mat) : ((softRim > 0.0 && uRestMap < 0.5) ? pillBlurAt(base + push, uBlur * mat * mix(e, 1.0, softRim)) : blurredAt(base + push, uBlur * mat * mix(e, 1.0, softRim), rot));
        soft = (detailWeight < 1.0) ? mix(sharp, detailCopy, half(detailWeight)) : detailCopy;
        // Local contrast, free: the rim sample and the interior sample already bracket the backdrop's high
        // frequencies, so their luma difference stands in for text scrolling underneath. Apple raises tint and
        // dynamic range exactly then, to keep controls legible. Scaled by the weight rather than read from the
        // faded copy: the clamp would otherwise saturate midway and steepen the fade.
        contrast = detailWeight * clamp(abs(luma(sharp) - luma(detailCopy)) * 4.0, 0.0, 1.0);
    }
    float rimSharp = (1.0 - e) * (1.0 - e);
    half3 bg;
    if (uWideKernel * mat >= 2.0 || softRim > 0.0) {
        // Within about 5-8 pt of the outline iOS shows content from further inside (the rim band,
        // #202; the 16 November lab stills): a boundary crossing a bar leaves no step at its true
        // row there, which is what FINDINGS 22 saw and once read as a detail filter along the bar.
        // So the rim's crisp copy may only contribute its colour fringe; mixing it back in whole
        // drew a step the phone has not got, 23 levels against 9 over the target's black band.
        bg = soft;
        if (!whole || rimCopy != 0.0) bg += (sharp - backdropAt(base + push)) * half(rimSharp);
        if (uWideKernel * mat < 2.0 && softRim < 1.0) bg = mix(mix(soft, sharp, half(rimSharp)), bg, half(softRim));
    } else {
        bg = mix(soft, sharp, half(rimSharp));
    }
    if (abs(capSplit) > 0.001) {
        // On the finished image, not on its crisp copy: that one fades out toward the middle, and with it went two thirds of the colour.
        // The other colour's loss inside the edge falls off over 12-15 px on iOS (17, 13, 8, 5, 1 levels of 49 in 3 px
        // steps at 45 degrees), so it is two copies, one half as shallow; a single one drew a tinted patch with an edge.
        half2 share = half2(0.37, 0.3) * half(abs(capSplit));
        half3 deep = backdropAt(coord + capSplitDeep);
        half3 shallow = mix(backdropAt(coord + capSplitShallow), backdropAt(coord + mix(push, capSplitShallow, 0.5)), 0.5);
        if (capSplit > 0.0) {
            bg.r = mix(bg.r, deep.r, share.x);
            bg.b = mix(bg.b, shallow.b, share.y);
        } else {
            bg.b = mix(bg.b, deep.b, share.x);
            bg.r = mix(bg.r, shallow.r, share.y);
        }
    }

    if (measured < 0.5) {
        // The mirrored edge band of the legacy profile: a broad, soft, upside-down echo of
        // nearby content over roughly the outer third of the surface. The measured profile
        // needs none: its fold IS the mirror.
        float mirrorWidth = max(14.0, min(halfSize.x, halfSize.y) * 0.7);
        float mirrorBand = 1.0 - clamp(depth / mirrorWidth, 0.0, 1.0);
        float mirrorMask = mirrorBand * mirrorBand * axisFade * smoothstep(0.0, 1.5, depth);
        half3 echo = backdropAt(base - nRefract * (mirrorMask * lens * 3.0));
        bg = mix(bg, echo, half(clamp(mirrorMask * uMirror * mat, 0.0, 1.0)));
    }

    // The measured material (#199, #200; tools/glass_model.py), fitted on lossless iOS 27 stills at
    // Tint 50: a wide Gaussian B sets the tone, a sharp copy of the backdrop D is laid over it at the
    // detail share k, and detail on the glass's own side is favoured by c (positive on light glass,
    // negative on dark): lin = B + k (D - B) + c |D - B|. Isotropic: iOS keeps the same detail along
    // and across a bar, and large text shows as one soft copy, never stepped ghosts (#190).
    half3 wide = bg;
    if (uWideStrip >= 1.0 && mat > 0.001) {
        // On the lab material B and D are two filterings of the one refracted image (#97): B is read where D is,
        // at the refracted point, not under the glass's own pixel. Over the 8 px chart the unshifted B put the
        // wide tone of the rim's own neighbourhood under content shown from 40 px inside, and the row level
        // ran left to right where iOS's is flat (d = 8: 114 to 130 against 120 to 124). The styles without the
        // detail terms (menu, sheet) and the scatter profiles keep the unshifted B.
        // iOS reads B at the refracted point along the top and the sides and at the glass's own pixel along the
        // bottom: k = 0 of the top shift, fitted to the bottom bands of C1a_r50 (dark and light, d = 0..12, k swept
        // 0 to 1 in 0.1 steps; rms of the mean level 1.3 at k 0 to 9.1 at k 1).
        float wideShift = (uDetailCross >= 0.5 && detailWeight > 0.0) ? 1.0 - smoothstep(0.0, 0.5, nRefract.y) : 0.0;
        wide = wideAt(base + push * wideShift);
        half3 detail = bg - wide;
        bg = wide + detail * half(clamp(uFineShare, 0.0, 1.0)) + abs(detail) * half(clamp(uDetailLift, -1.0, 1.0));
    }

    float bgLuma = luma(bg);

    half3 tinted = (measured > 0.5)
        ? half3(uTint.rgb)
        : toneMappedTint(half3(uTint.rgb), bgLuma, uAdaptive);
    tinted = mix(tinted, half3(1.0) - tinted, half(clamp(uFlip, 0.0, 1.0)));

    // Larger elements sit a little more opaque. Kept gentle: the material has to stay
    // transparent enough that the refracted detail survives, which is the whole point.
    // Reduce Transparency has no Android setting behind it, so uFrost is whatever in-app
    // control the app exposes. It raises opacity rather than disabling the material, which
    // keeps the shape and the lighting intact for anyone who still wants to see the edges.
    // The measured opacity is per role and already includes the element's size, so it is not
    // scaled by size again; the legacy path keeps its gentle size term.
    // Navigation's dark inset is a treatment of the bar substrate. A still-compressed
    // recovering body must not paint that inset onto the page above/below the bar.
    // Refraction, highlights and the geometric coverage stay independent of this tint mask.
    // A held lens tints what it shows, so its mask is read where the refracted view comes
    // from: read at the pixel, the bar's footprint tinted the black band the lens pulls in
    // beyond the bar's image (pass 14). Every other profile keeps the pixel's own mask.
    float heldMask = step(1.5, uProfile) * (1.0 - step(2.5, uProfile)) * step(0.001, uHeldLens);
    float2 maskLocal = local + (base + push - coord) * heldMask;
    float2 maskPoint = float2(dot(uTintMaskX.xy, maskLocal) + uTintMaskX.z,
        dot(uTintMaskY.xy, maskLocal) + uTintMaskY.z);
    float tintCoverage = (uTintMaskX.w > 0.5)
        ? clamp(float(field.eval(maskPoint).a), 0.0, 1.0) : 1.0;
    // The light held lens, where it shows what lies beyond its bar.
    float beyond = (uHeldEdgeTone >= 0.5 && uTintMaskX.w > 0.5) ? (1.0 - tintCoverage) * heldMask * clamp(uHeldLens, 0.0, 1.0) * mat : 0.0;
    float besideButton = (uHeldEdgeTone >= 0.5 && uTintMaskX.w > 0.5 && uFuseShape.y != 0.0) ? heldMask * clamp(uHeldLens, 0.0, 1.0) * mat : 0.0;
    if (beyond > 0.001) {
        // A line of the page is five to six rows deep there on iOS, blue at its outer edge and red at its inner one; the
        // compressed image alone drew it in two (IMG_7049 37.6-39.64 s, the separator above the bar). Five taps along the
        // normal, three to a channel. Measured rows; the tap distance, 0.02 of the band, is authored.
        float2 tap = nRefract * (0.02 * uRefractBand);
        half3 mid = backdropAt(base + push);
        half3 outer = backdropAt(base + push + tap);
        half3 inner = backdropAt(base + push - tap);
        half3 smear = half3((mid.r + outer.r + backdropAt(base + push + 2.0 * tap).r) / 3.0,
                            (mid.g + outer.g + inner.g) / 3.0,
                            (mid.b + inner.b + backdropAt(base + push - 2.0 * tap).b) / 3.0);
        bg = mix(bg, smear, half(beyond));
    }
    float strength = uTint.a * tintCoverage * mix(mix(0.9, 1.25, scale), 1.0, measured)
        + contrast * uLegibility * 0.25
        + clamp(uFrost, 0.0, 1.0) * 0.35;
    strength = clamp(strength * mat, 0.0, 0.95);
    // Two ways to apply a tint, and they differ over textured ground.
    //
    // A blend pulls every pixel the same distance toward one colour, which flattens the
    // backdrop's own light and shade. Multiplying by the tint instead scales what is there, so
    // the structure survives; a small additive term, strongest where the backdrop is darkest,
    // keeps the hue readable over black. That is how a coloured transparent medium behaves.
    // After QWEA0/Liquid-Glass-Android.
    //
    // The blend is the default because its strength is fitted to measurement: the value that
    // lifts pure black by 20 and passes 64% of white text is what pins this material.
    half3 blended = mix(bg, tinted, half(strength));
    half3 col;
    float absorb = clamp(uTintAbsorb, 0.0, 1.0);
    if (absorb > 0.001) {
        half3 absorbed = bg * mix(half3(1.0), tinted, half(0.85));
        half3 scattered = tinted * half(0.38 * (1.0 - clamp(bgLuma, 0.0, 1.0)));
        half3 medium = mix(bg, clamp(absorbed + scattered, half3(0.0), half3(1.0)), half(strength));
        col = mix(blended, medium, half(absorb));
    } else {
        col = blended;
    }
    // The measured dark tone curve is concave (#200): the tint blend and the lift give its straight
    // part, this its bow, uToneCurve x (1 - x) per channel of the material before the tint.
    if (uToneCurve != 0.0) {
        half3 x = clamp(bg, half3(0.0), half3(1.0));
        col += half(uToneCurve * mat * tintCoverage) * x * (half3(1.0) - x);
    }
    // The measured colour transfer (#201): over flat colour iOS keeps and boosts saturation. The glass is
    // tone(y) + (g0 + g1 y) (x - y) per channel about the luma y of the material, where the tone path above
    // runs each channel through the grey curve. So the difference is added here: the blend's chroma gain
    // (1 - strength) becomes the measured one and the bow is taken on the luma, not per channel. It is zero
    // over grey.
    if (uChromaWeight > 0.0) {
        half3 x = clamp(bg, half3(0.0), half3(1.0));
        float y = luma(x);
        half3 d = x - half3(half(y));
        float bow = uToneCurve * mat * tintCoverage;
        half3 gain = half3(uChromaGain + uChromaSlope * y) - half3(half(1.0 - strength));
        half3 chroma = d * gain - half(bow) * d * (half3(half(1.0 - y)) - x);
        col += half(uChromaWeight * mat * tintCoverage) * chroma;
    }
    // The measured lift: the dark in-app material is black at its opacity plus a fixed 35/255;
    // the system backdrops lift by 142/255 minus 0.864 of the mean luma behind them, which is
    // what makes Control Center read light over dark content and dark over light.
    float lift = (uLift - uLiftAdapt * luma(wide)) * tintCoverage;
    // Clamped only when it adapts: a fixed lift may be negative (the resting tab-bar indicator).
    lift = ((uLiftAdapt > 0.0) ? max(lift, 0.0) : lift) * mat;
    col += half3(half(lift));
    // Pressed and still, the body is brighter toward the light and darker away from it (#114). Zero adds nothing.
    // Gated, not just scaled: normalize() of a zero light is NaN, and 0 * NaN would poison every pixel.
    if (uPressGrade != 0.0 && dot(uLight, uLight) > 0.0) {
        float2 gradePos = (local - 0.5 * uSize) / max(0.5 * min(uSize.x, uSize.y), 1.0);
        // The grade leans 18.7 degrees toward the left of the light (sin 0.32, cos 0.947), an internal constant, not a
        // style parameter. MEASURED: iOS's held search button over black (IMG_6756) reads +2.5 to +3 levels brighter at
        // the top left than at the top right (patches 100 px apart), so the plane is not purely along an overhead light;
        // FITTED: sin = 2.75 / (100 px x 0.0858 levels/px) so TL - TR lands mid-range, the amplitude (GlassPressGrade)
        // untouched. AUTHORED: that the same tilt applies to every light, size and shape. Rotating the light, not
        // replacing it, keeps a custom light steering the grade and a zero light gating it off (above).
        float2 gl = normalize(uLight);
        float2 gradeDir = float2(0.947 * gl.x + 0.32 * gl.y, -0.32 * gl.x + 0.947 * gl.y);
        col += half3(half(uPressGrade * dot(gradePos, gradeDir) * tintCoverage * mat));
    }
    // A pressed quick-action button (GlassInteraction.QuickAction) mixes its whole body toward white, as iOS's does. The branch
    // is skipped, so nothing is read or written, whenever the uniform is 0, which it is for every glass but a quick action.
    if (uPressWhite > 0.0) {
        col = mix(col, half3(1.0), half(clamp(uPressWhite, 0.0, 1.0) * mat));
    }

    // Over the join to the search button, and over the button, iOS's shade goes on as it does over the page (IMG_7049 37.6 s,
    // IMG_7048 43.7 s): there the lens looks past the bar's own end, whatever the join joins.
    if (besideButton > 0.0) {
        float2 seen = p + base + push - coord;
        beyond = max(beyond, besideButton * (1.0 - smoothstep(4.0, 14.0, sdRoundRect(seen - uFuse.xy, uFuse.zw, float4(uFuseShape.x)))));
    }
    if (beyond > 0.001) {
        // What a light lens shows from beyond its bar is not the page's white on iOS but a faint grey with a rainbow in it.
        // MEASURED on IMG_7049 37.6 and 39.64 s and IMG_7048 38.6-44.4 s over a white page, by angle off the crown and depth
        // inside the outline: along the straight top 255 to 5 px, falling evenly to 246 at 15; round the upper caps about 244
        // from 5 to 25 px; at the end 238 rising to 251; round the lower caps 240-248 near the rim and white from 20; nothing
        // along the straight bottom. In it red leads green by 10 levels at 27 px round the upper caps, by 10-16 the other way
        // at 10 px round the lower ones, and blue leads near the rim of both; the very end is pink at 4 px and yellow at 7.
        // FITTED: the curves below, in the 73 px band of those frames. AUTHORED: that it scales what is seen, so a black page
        // stays black.
        float q = depth * 73.0 / max(uRefractBand, 1.0);
        float up = clamp(-n.y, 0.0, 1.0);
        float down = clamp(n.y, 0.0, 1.0);
        float straight = smoothstep(0.96, 1.0, up);
        float shade = clamp((q - mix(1.0, 3.0, straight)) / mix(4.0, 13.0, straight), 0.0, 1.0)
            * (1.0 - smoothstep(0.2, 0.95, down))
            * mix(1.0, 1.0 - smoothstep(8.0, 26.0, q), smoothstep(-0.4, 0.2, n.y));
        float upperCap = smoothstep(0.0, 0.5, up) * (1.0 - smoothstep(0.985, 1.0, up));
        float lowerCap = smoothstep(0.0, 0.4, down) * (1.0 - smoothstep(0.75, 1.0, down));
        float end = 1.0 - smoothstep(0.0, 0.25, abs(n.y));
        float3 at = (q - float3(27.0, 13.0, 10.0)) / float3(6.0, 4.0, 4.5);
        at = exp(-at * at);
        float3 atBlue = (q - float3(6.0, 14.5, 19.5)) / float3(3.0, 2.5, 2.5);
        atBlue = exp(-atBlue * atBlue);
        float red = upperCap * (10.0 * at.x - 5.0 * at.y) - 18.0 * lowerCap * at.z + 20.0 * end * exp(-0.25 * (q - 4.5) * (q - 4.5));
        float blue = (upperCap + lowerCap) * 8.0 * atBlue.x + upperCap * (4.0 * atBlue.z - 6.0 * atBlue.y) - 15.0 * end * exp(-0.25 * (q - 7.0) * (q - 7.0));
        float3 grey = float3(-mix(12.0, 10.0, straight) * shade) + float3(red, 0.0, blue);
        col *= half3(1.0 + beyond * grey / 255.0);
    }

    float facing = dot(n, uLight);
    float heldAmt = step(1.5, uProfile) * (1.0 - step(2.5, uProfile)) * clamp(uHeldLens, 0.0, 1.0);
    // Two rim geometries. At uBevelPeak 0 the bevel is a chamfer: brightest at the very edge,
    // fading inward, which is what a hairline-edged bar wants. Above 0 it is a bead: dark at
    // the edge, brightest a fraction of the bevel's width inside it, fading again toward the
    // interior — the profile the reference lens shows, rising over about three points from a
    // dark outermost pixel to its peak and falling over three more.
    float peakAt = clamp(uBevelPeak, 0.0, 0.9) * uBevel;
    // The measured resting chamfer (#202): iOS 27 lights every resting control with one rim curve, steeper than a
    // full-bevel smoothstep. Its band ends at 0.835 of the bevel and starts 0.2 of it outside the outline, so the first
    // pixels keep their level while 1-3 px inside fall to the measured +46 / +31 / +12 (Safari lab pill and Photos
    // circles, m202; fitted with the resting glow, overhead light, on the iOS 27 rim: bevel 1.6 dp, specular 0.27,
    // power 2.6). It applies only to resting glass that draws the 2026 outer contour, the styles it was fitted on;
    // the recorded Calm bar, whose rim was fitted on its own recording, the held lens and the legacy profile keep theirs.
    float measuredRest = measured * (1.0 - step(1.5, uProfile));
    float chamfer = measuredRest * step(0.0001, abs(uOuterContour.x));
    float bevelBand = (peakAt < 0.5)
        ? smoothstep(mix(1.0, 0.835, chamfer) * uBevel, -0.201 * chamfer * uBevel, depth)
        : smoothstep(0.0, peakAt, depth) * smoothstep(uBevel, peakAt, depth);

    // The faint dark line that reads as thickness, sitting just inside the bevel rather than on
    // the rim. Deliberately weak — see note 5 about outlines.
    float innerLine = max(smoothstep(uBevel * 2.2, 0.0, depth) - bevelBand, 0.0) * (1.0 - fuseMute);
    col -= half3(half(innerLine * uInnerShadow * mix(0.9, 1.15, scale) * mat));
    // The top shade (GlassTopShade, #128): even over the first half of its reach below the top
    // edge, easing out by its end, and kept off the lit rim (the bevel, by the outline's depth, so the curved caps' rim too). Long shapes only (wider than twice their
    // height), so a round button sharing the material stays even, as iOS's search button does. Zero is off.
    if (uTopShade.x > 0.0 && halfSize.x > 2.0 * halfSize.y) {
        float fromTop = p.y + halfSize.y;
        col -= half3(half(uTopShade.x * (1.0 - smoothstep(uTopShade.y * 0.5, uTopShade.y, fromTop))
            * smoothstep(0.0, uBevel, depth) * (1.0 - fuseMute) * mat));
    }

    // Schlick, using the true-distance bevel slope (not the dome's), so the rim brightens where it
    // turns away from the viewer. It stands in for an environment we do not have.
    float cosI = inversesqrt(1.0 + slopeLight * slopeLight);
    float f0 = (uIor - 1.0) / (uIor + 1.0);
    f0 = f0 * f0;
    float fresnel = f0 + (1.0 - f0) * pow(max(1.0 - cosI, 0.0), 5.0);

    // The bevel is lit where its normal faces the light, with a counter-lobe opposite: a bead
    // lit from one side only reads as a gradient rather than as a solid. How much reaches the
    // far side is the style's call — a free-standing lens is lit from above and wants a little,
    // while a bar measured against the reference is lit identically top and bottom and wants
    // all of it. The counter-lobe tightens as it weakens, so the historical 0.35 keeps the
    // narrower lobe it was tuned with.
    //
    // The edge line is the outermost two pixels, and it is *entirely* directional: where the
    // normal is perpendicular to the light there is no line at all. A floor here reads as a
    // stroke drawn round the shape, and the reference has none — its lens is a bright line top
    // and bottom and a one-pixel dark step at the sides. What defines the shape where nothing
    // is lit is uEdgeShadow, below. Its brightness is set apart from the
    // bevel lobe's: the reference bar is a hairline with almost no lobe behind it, and the
    // reference lens is a broad lobe whose peak sits inside an edge that stays dark.
    float counterLight = clamp(uCounterLight, 0.0, 1.0);
    float counterPow = uSpecularPow * mix(1.6, 1.0, smoothstep(0.35, 1.0, counterLight));
    // The resting bar's rim round its caps and its round button (#109): iOS lights them with a sharp glint at the
    // poles on a broad tail, 0.47 f^41 + 0.53 f^1.8 of the facing f (IMG_6756 34.2 s, search button, 18 angles;
    // a fit to a measured profile). Only resting glass that folds its caps and draws a lit rim (the dark Calm bar
    // and the button drawn with its style); f = 1 keeps 1, so straight runs are unchanged. The bar's caps keep the
    // lobe (#230): read round the left cap of IMG_6756 at 5.0 s every 15 degrees from its top to its bottom, iOS's rim
    // is 84 72 59 47 42 34 32 34 45 47 63 72 84 and ours with the lobe 91 69 55 47 42 36 32 36 43 47 58 69 90 (within
    // 5 but for the two poles); without it 91 78 56 43 37 35 32 35 38 43 58 78 91.
    float minRadius = min(min(uRadii.x, uRadii.y), min(uRadii.z, uRadii.w));
    float rimLobeGate = clamp(uFoldCorners - 1.0, 0.0, 1.0) * (1.0 - step(1.5, uProfile)) * step(0.0001, uSpecular);
    float faceUp = max(facing, 0.0);
    float faceDown = max(-facing, 0.0);
    float key = lit ? pow(faceUp, uSpecularPow) : 0.0;
    float counter = lit ? pow(faceDown, counterPow) : 0.0;
    // The gate is a uniform, so the four lobe pow calls are skipped wherever it is 0 and those pixels keep the
    // plain powers above unchanged (#100).
    if (rimLobeGate > 0.0 && (lit || depth < 2.0)) {
        float lobeUp = 0.47 * pow(faceUp, 41.0) + 0.53 * pow(faceUp, 1.8);
        float lobeDown = 0.47 * pow(faceDown, 41.0) + 0.53 * pow(faceDown, 1.8);
        key = mix(key, lobeUp, rimLobeGate);
        counter = mix(counter, lobeDown, rimLobeGate);
        faceUp = mix(faceUp, lobeUp, rimLobeGate);
        faceDown = mix(faceDown, lobeDown, rimLobeGate);
    }
    key = key * bevelBand;
    counter = counter * bevelBand * counterLight;
    float edge = smoothstep(2.0, 0.0, depth);
    float edgeLine = edge * 0.5 * (faceUp + counterLight * faceDown);

    // The measured rim line trails a faint glow inward, decaying over about a bevel width: on
    // the pill +10 at 4 px falling to +3 at 8 (rim fit, 2026-09-12); on the held tab-bar lens
    // 16 -> 1 over 15 px (FINDINGS 19). Top and bottom alike, nothing at the sides.
    float glowAmt = ((uProfile >= 0.5 && uProfile < 2.5) ? mix(0.05, 0.063, heldAmt) : 0.0)
        * mix(1.0, clamp(uHeldGlow, 0.0, 2.0), heldAmt);
    float glowReach = (uHeldGlowReach > 0.0) ? mix(max(uBevel, 1.0), uHeldGlowReach, heldAmt) : max(uBevel, 1.0);
    // The lit resting bar and its button (#230): iOS's glow runs on further inside the rim than one bevel. Over the
    // glass's 32 it reads 10 9 7 6 5 4 4 3 2 2 2 1 from 5 px in, on the bar's run and the button's top alike (IMG_6756
    // 34.2 s); one bevel gave 8 6 5 4 3 2 2 1 1 1 1 0. A fit: 1.5 bevels.
    glowReach *= 1.0 + 0.5 * rimLobeGate;
    float heldGlow = glowAmt * exp(-max(depth - 0.67 * uBevel, 0.0) / glowReach)
        * (max(facing, 0.0) + counterLight * max(-facing, 0.0));
    float glowFloor = clamp(uHeldGlowFloor, 0.0, 1.0);
    // GlassStyle.capFold's resting bar (#109): iOS's top and bottom rim dims from about 2 cap radii before the
    // bar's end, through the cap, to about 0.8 at its tip (IMG_6756 5 and 8 s: 99 on the run, 88 / 84 / 59 at
    // 137 / 97 / 57 px from the end of a 93 px cap). Long capsules only, so a round button keeps its rim and a rounded
    // rectangle (corners under half its height) its ends. Only where the style draws a specular rim, so a glass without
    // one (light Calm, uSpecular 0) keeps its held glow at the caps. Authored fit.
    float capRimGate = clamp(uFoldCorners - 1.0, 0.0, 1.0) * (1.0 - step(1.5, uProfile)) * step(2.0 * halfSize.y, halfSize.x)
        * step(0.95 * halfSize.y, minRadius) * step(0.0001, uSpecular);
    float capRim = 1.0 - 0.2 * capRimGate * clamp((2.0 * halfSize.y - (halfSize.x - abs(p.x))) / (1.6 * halfSize.y), 0.0, 1.0);
    // The round button drawn with that bar's style peaks at 96 where its bar's runs reach 100 (IMG_6756 34.2 s); ours
    // reached 104 with the same rim (98 after the bar's specular came down), so a round piece under the lobe gate
    // draws 0.97 of it. Authored fit. A piece is round when it is at most 1.05 times as wide as tall with a full
    // corner radius (#230; it was anything narrower than 2:1, which took in a 3:2 pill or a rounded card).
    capRim *= 1.0 - 0.03 * rimLobeGate * step(halfSize.x, 1.05 * halfSize.y) * step(0.95 * halfSize.y, minRadius);
    float highlight = ((key + counter) * uSpecular
        + edgeLine * uSpecular * uEdgeLight
        + fresnel * uFresnel * bevelBand
        + heldGlow * (1.0 - glowFloor)) * mat * capRim * (1.0 - fuseMute);
    col = applyHighlight(col, highlight, uHiChroma);
    // The floor share of the glow lifts only glass darker than it (GlassStyle.heldGlowFloor).
    if (glowFloor > 0.0) col = max(col, half3(half(heldGlow * glowFloor * mat)));

    // The dark contour that separates glass from its backdrop. Apple's 2026 revision pairs it
    // with a brighter specular; the 2025 material has none, so this is 0 on every preset here.
    // It occupies the outermost pixel only, inside of which the lit edge line begins, so
    // raising it darkens the boundary without eating the highlight.
    // Centred 1.5px inside the edge, not on it: coverage only reaches 1 at 0.75px, so a contour
    // drawn on the outermost pixel is multiplied by a partial alpha and composited against
    // whatever is outside — invisible when that is dark. The reference's step is one solid
    // pixel just inside the boundary.
    float rimDark = clamp(1.0 - abs(depth - 1.5) / 1.5, 0.0, 1.0);
    float heldSide = heldAmt * step(0.001, uHeldEdgeRecovery);
    if (heldSide > 0.0) {
        // Original IMG_6756 settled side profiles (#92 row 92.3) drop steeply just inside the
        // one-pixel AA edge (peaking at 1.35 px) and recover over several pixels inward.
        // Explicit opt-in via uHeldEdgeRecovery leaves historical presets unchanged; never blur
        // the source ink.
        float sideDark;
        if (depth <= 1.35) {
            float t = clamp((depth - 0.40) / 0.95, 0.0, 1.0);
            sideDark = (t > 0.0) ? pow(t, 0.40) : 0.0;
        } else {
            float q = (depth - 1.35) / max(uHeldEdgeRecovery * 0.90, 0.001);
            sideDark = (q < 8.0)
                ? 0.75 * exp(-0.5 * q * q / (0.42 * 0.42)) + 0.25 * exp(-q)
                : 0.0;
        }
        rimDark = mix(rimDark, sideDark, heldAmt);
    }
    // On the held lens the step belongs to the sides only; the lit line owns the top and bottom.
    float2 edgeN = n;
    float edgeFade = axisFade;
    if (rimDark > 0.0 && lightFused > 0.5) {
        // Light fused chrome (#239): the 1 px true-outline normal (outline1 above), so the resting bar end beside a
        // nearby accessory and the concave smin neck saddle arches keep a symmetric separating contour across the saddle.
        float egLen = length(outline1);
        edgeN = outline1 / max(egLen, 1e-5);
        edgeFade = smoothstep(0.12, 0.35, egLen * 0.5);
    }
    float sideKeep = mix(1.0 - abs(facing), 0.68 * edgeN.x * edgeN.x, step(0.5, uHeldEdgeTone));
    rimDark *= mix(1.0, sideKeep, heldAmt);
    float edgeFuseKeep = mix(edgeFade, 1.0 - fuseMute, step(0.001, uSpecular));
    float edgeAmt = rimDark * uEdgeShadow * (1.0 + uCapEdgeShadow * edgeN.x * edgeN.x) * mat * edgeFuseKeep;
    half3 edgeSub = half3(half(edgeAmt));
    if (heldSide > 0.0) {
        // On dark backdrops the held side step attenuates proportionally to the ground (~68% at
        // uEdgeShadow 0.12, matching iOS over both the 48-level bar and 30-level search button)
        // while capping at uEdgeShadow so bright/light grounds keep their existing step.
        half3 edgeMul = col * half(clamp(edgeAmt * 5.67, 0.0, 1.0));
        edgeSub = mix(edgeSub, min(edgeMul, edgeSub), half(heldAmt));
    }
    col -= edgeSub;
    // The held lens's outline as a line of a fixed grey (GlassStyle.heldEdgeTone): it reads dark
    // over the bar and light over a black page, as the reference's does, never a white ring.
    float capGlint = 1.0;
    if (uHeldEdgeTone > 0.0 && heldAmt > 0.0) {
        // Two pixels wide, as the reference's: the outermost one is partly covered.
        // A dark outline (tone below 0.5, the dark Calm lens) is one pixel wider: iOS's line over the black page peaks ~95 with
        // 40-60 in the two rows inside it, where two pixels left 22-35 there (IMG_6756 35.5 / 43.8 s, #92). Authored.
        // The extra pixel lifts brightness toward the tone but keeps the colour under it: painting it grey erased the lens's
        // colour split there and cut IMG_6756's rim fringe from 0.88 to 0.71 of iOS's (#92).
        float lineWide = 1.0 - step(0.5, uHeldEdgeTone);
        // The dark lens's line is 0.3 px narrower than the light one's (#238): summed over its rows iOS's crown reads 215-298,
        // 253 on average (IMG_6756 35.5 / 35.9 s, LOLL8185 21.82 s), ours read 308-344.
        float line = smoothstep(3.0 - 0.3 * lineWide, 1.5 - 0.3 * lineWide, depth) * heldAmt * mat;
        float lineExtra = max(smoothstep(3.7, 1.7, depth) * heldAmt * mat - line, 0.0) * lineWide;
        float capOuter = 0.0;
        if (lineWide > 0.5 && uTintMaskX.w > 0.5) {
            float2 capPoint = float2(dot(uTintMaskX.xy, local) + uTintMaskX.z, dot(uTintMaskY.xy, local) + uTintMaskY.z);
            capOuter = 1.0 - clamp(float(field.eval(capPoint).a), 0.0, 1.0);
            if (uFuseShape.y != 0.0) {
                float onAcc = 1.0 - smoothstep(-2.0, 3.0, sdRoundRect(p - uFuse.xy, uFuse.zw, float4(uFuseShape.x)));
                capOuter *= (1.0 - onAcc);
            }
        }
        // Top and bottom over the bar (#92, ~83 luma on dark glass, easing to ~55 under end-wall squeeze on #238);
        // on light glass (lineWide == 0), tighten n.y^4 so 248/255 stays on the crowns without washing out 45-deg caps (#107.5).
        float wallSq = (uBodyKind > 1.5) ? clamp(uPoseE.z, 0.0, 1.0) : 0.0;
        float crown = (lineWide > 0.5) ? (n.y * n.y) : (n.y * n.y * n.y * n.y);
        float lineDir = crown;
        if (capOuter > 0.0) {
            // Where the dark lens hangs over the page its line is a sharp glint on the flat top and bottom and a faint
            // tail round the end (#238). MEASURED on IMG_6756 35.5 and 35.9 s over black, peak at 0 / 10 / 20 / 30 / 40 /
            // 50 degrees off the crown: iOS 85 / 49 / 38 / 31 / 22 / 17, neutral; ours was 93 / 87 / 81 / 71 / 58 / 49,
            // yellowish. A fit: 0.47 f^120 + 0.53 f^2.2 of the facing f. Against an end wall iOS's tail stays and the
            // glint goes (JGEY2190 11.62 s: 57 / 46 / 30 / 20 at about 0 / 20 / 34 / 48 degrees). Authored: the glint
            // there at 0.3 of itself.
            float f = abs(n.y);
            float glint = pow(f, 120.0);
            lineDir = mix(crown, 0.47 * mix(1.0, 0.3, wallSq) * glint + 0.53 * pow(f, 2.2), capOuter);
            capGlint = mix(1.0, glint, capOuter);
        }
        // Over the page iOS's crown peaks at 63-92 (85 on average), ours at 93: 0.92 of the style's tone on dark glass.
        float lineTone = uHeldEdgeTone * mix(1.0, 0.92, lineWide) * mix(1.0, 0.62, lineWide * wallSq * (1.0 - capOuter));
        line *= lineDir;
        lineExtra *= lineDir;
        half lineLuma = dot(col, half3(0.299, 0.587, 0.114));
        col += half3((half(lineTone) - lineLuma) * half(0.9 * lineExtra));
        col = mix(col, half3(half(lineTone)), half(0.9 * line));
    }
    // The held lens's spectral rim (#73): iOS's lens rim carries a thin rainbow whose hue sweeps
    // along the outline (green, red, orange, yellow, then green, cyan, blue across a lens; chroma
    // 40-80 in the outermost 2-4 px, top and bottom, IMG_6756 35.5 / 43.8 s). Authored as a hue
    // ramp over position, scaled by the split (uAberration) so it grows with motion as the
    // colour split does. Across the middle of the lens iOS's outermost rim reads warm on both
    // edges (hue 30-100, IMG_6756 35.5 / 43.79 s, hue108.py); the ramp is centred there with the
    // same hue top and bottom (#108 item 112; was 0.35 + 0.55 x + 0.15 sign(y), bottom cyan).
    if (heldAmt > 0.0 && uAberration > 0.0) {
        float rimBand = smoothstep(0.5, 1.5, depth) * (1.0 - smoothstep(3.0, 5.0, depth));
        // Only where the rim stands clear of the glass the lens rides on (its tint footprint, the tab bar's own
        // silhouette): iOS's rainbow sits on the arcs that hang over the bar, against the page. A selector travelling
        // inside its bar after a tap shows no coloured line on iOS (docs/1 0.95-1.05 s and 1.90-2.00 s), where this ramp
        // drew a yellow-green ring all round it once the tap had formed the lens. A lens with no footprint keeps the ramp.
        float rimClear = 1.0;
        if (depth < 5.0 && uTintMaskX.w > 0.5) { // as deep as rimBand and rimLine reach
            float2 rimPoint = float2(dot(uTintMaskX.xy, local) + uTintMaskX.z, dot(uTintMaskY.xy, local) + uTintMaskY.z);
            rimClear = 1.0 - clamp(float(field.eval(rimPoint).a), 0.0, 1.0);
        }
        // Wall-compressed dark Calm crowns (#238) mute to neutral silver (wallSq -> 1), while free dark drags/taps
        // and light Calm lenses retain iOS's vivid spectral sheen (#73, #236).
        float wallSqRim = (uBodyKind > 1.5) ? clamp(uPoseE.z, 0.0, 1.0) : 0.0;
        float calmRim = step(0.001, uHeldEdgeTone);
        float darkRim = calmRim * (1.0 - step(0.5, uHeldEdgeTone));
        // On the dark lens the hue also falls with depth, green or yellow at the outline and red 3-4 px in: about 0.065 of a
        // turn a px (IMG_6756 35.45-35.9 s, top and bottom at three places, four frames). It was one yellow all through (#238).
        // Along the lens, from its own centre and in its own half widths: the node is the room the lens moves in, and its
        // size differs with the bar and the port (Compose's follows the lens, the ports' is the whole bar). 0.431 is the
        // scored lens's half width in its node, 180 of 417 px (IMG_6756's bar), which the two gains below were fitted in.
        float lensX = p.x / max(halfSize.x, 1.0);
        if (uBodyKind > 1.5) {
            lensX = 0.431 * (p.x - uPoseC.x) / max(uPoseA.x * (uPoseD.x + uPoseD.y * uPoseD.z), 1.0);
        }
        float hue = fract(0.17 + 0.25 * lensX - 0.065 * darkRim * clamp(depth - 1.5, 0.0, 3.0));
        half3 spectrum = half3(clamp(abs(hue * 6.0 - 3.0) - 1.0, 0.0, 1.0),
                               clamp(2.0 - abs(hue * 6.0 - 2.0), 0.0, 1.0),
                               clamp(2.0 - abs(hue * 6.0 - 4.0), 0.0, 1.0));
        float darkCap = mix(0.28, 0.035, wallSqRim);
        float darkGain = mix(1.35, 0.28, wallSqRim);
        // The light lens takes its colours from what it shows beyond the bar (above): its own rim is neutral on iOS, where this
        // ramp drew a yellow line along the crown (red over blue by 13 levels; IMG_7049 37.6 and 39.64 s: 0).
        float rimCap = mix(0.35, darkCap * darkRim, calmRim);
        float rimGain = mix(1.6, mix(1.15, darkGain, darkRim), calmRim);
        float amount = clamp(uAberration * rimGain, 0.0, rimCap) * rimBand * n.y * n.y * heldAmt * mat * rimClear * capGlint;
        half3 mean = half3(dot(col, half3(1.0 / 3.0)));
        // Red has one channel lit where yellow has two: on the dark lens the ramp keeps yellow's brightness at every hue.
        half3 spectrumMid = mix(half3(0.5), half3(dot(spectrum, half3(1.0 / 3.0)) - 1.0 / 6.0), half(darkRim));
        col = mix(col, mean + (spectrum - spectrumMid) * half(0.9), half(amount));
        // The dark lens's rim is lit along one diagonal, lower left and upper right (#92 item 7): iOS's peak there is 1.2-1.45
        // times the other diagonal's in five holds at two places (IMG_6756 35.5-43.79 s, rim92.py), so it is the light's
        // direction and not the phone's tilt. Ours was even all round. By position and not by the normal alone: iOS's is at
        // its brightest half way out along the straight run, where the normal is still upright.
        float rimDiagonal = clamp(-2.0 * lensX * n.y, 0.0, 1.0);
        float rimLine = 1.0 - smoothstep(3.0, 5.0, depth); // rimBand without its ramp: the line's crest is the outermost pixel
        col *= half(1.0 + 0.45 * rimDiagonal * darkRim * rimLine * rimClear * heldAmt * mat);
    }

    if (freeLens) {
        // Its light, MEASURED on the same stills. The shade in its upper half is its own shadow, a soft ring 6 pt below the outline, seen
        // through the bend: deepest 6 pt inside the top as that ring is deepest 6 pt below the bottom. Over it a line of light 1.2 pt wide
        // along the top and the bottom with a faint glow behind it (10 / 6 / 3 levels at 2 / 3 / 4 pt under a switch, a slider and a segment
        // alike), and at the ends a dark line of the same width; neither has a colour. The curves are FITS to those readings.
        float k = uHeldFree.x;
        float share = heldAmt * mat;
        float ring = (seenDepth + n.y * 6.0 * k) / (4.3 * k);
        col *= half(1.0 - uHeldFree.y * share * exp(-0.5 * ring * ring));
        float pole = n.y * n.y * share;
        col += half3(half(pole * (0.078 * exp(-depth / (2.1 * k)) + uHeldFree.z * clamp(1.0 - depth / (1.25 * k), 0.0, 1.0))));
        col *= half(1.0 - uHeldFree.w * share * n.x * n.x * (1.0 - smoothstep(0.0, 1.2 * k, depth)));
    }

    // Illumination from within, under the fingertip. A sixth of a stop at the peak: measured
    // against a device, where anything near 0.2 reads as a camera flash rather than as glass
    // responding to a touch.
    // A held dark tab bar has a wider light of its own round the finger (GlassFingerLight), which takes this one's place
    // where it is the stronger. It only lights: the pull toward the finger above stays the touch's.
    // Guarded and bounded, both: with the light off its reach is 1, the exponent reaches minus hundreds of thousands, where the
    // raster backend's exp can return NaN, and 0 x NaN drew every plain panel black. That backend runs both sides of the if.
    float fingerFall = 0.0;
    if (uFingerLight.x > 0.0) { fingerFall = uFingerLight.x * exp(-min(dot(touchDelta, touchDelta) / max(uFingerLight.y * uFingerLight.y, 1.0), 40.0)); }
    col += half3(half(max(touchFall * 0.06, fingerFall) * mat));

    // Increase Contrast: Apple's guidance is that the material becomes predominantly black or
    // white with a contrasting border, rather than losing the effect entirely. One colour for the whole
    // element, chosen by the host for the content on it; a choice per pixel from the backdrop put black
    // glass under black text and broke into blotches over a mixed page.
    if (uContrast > 0.0) {
        half3 solid = half3(uContrastSolid.rgb);
        col = mix(col, solid, half(uContrastSolid.a * mat));
        float border = clamp(uContrast, 0.0, 1.0) * edge * mat * (1.0 - fuseMute);
        col += half3(half(border * ((luma(solid) > 0.5) ? -0.85 : 0.85)));
    }

    // Endpoint mode emits the opaque material B1 so semantic ink can be composited over it once
    // and the complete endpoint then replaced under one aperture coverage
    // (V3-MODEL section 8). Production mode is unchanged: B1 premultiplied by coverage.
    float outAlpha = (uEndpointAlpha > 0.5) ? 1.0 : coverage;
    half4 result = half4(clamp(col, half3(0.0), half3(1.0)), 1.0) * half(outAlpha);
    // Where the outline is partly covered, the contour fills the uncovered share (black, so only
    // the alpha grows).
    if (outerBand > 0.0 && uEndpointAlpha <= 0.5) {
        float s = outerContourAlpha(n, outerBand);
        if (uOuterContour.x < 0.0) {
            // Plus-darker: the uncovered share shows the backdrop minus s, so the pixel is opaque.
            result = half4(result.rgb + half(1.0 - coverage) * max(backdropAt(coord) - half3(half(s)), half3(0.0)), 1.0);
        } else {
            result.a += half(s * (1.0 - coverage));
        }
    }
    return result * half(fuseKeep);
}
"""

/** Which compiled form of the material draws a panel. Chosen by [glassProgramFor]. */
internal enum class GlassProgram {
    /** [GLASS_SHADER_SOURCE] as written: every state. */
    Full,

    /** [GLASS_RESTING_SHADER_SOURCE]: the same text for glass whose uniforms all equal its [GLASS_RESTING_CONSTANTS]. */
    Resting,

    /** [GLASS_JOINED_SHADER_SOURCE]: the same for glass a neck may join to a neighbour ([GLASS_JOINED_CONSTANTS]). */
    Joined,

    /** [GLASS_LENS_SHADER_SOURCE]: the same text for a clear lens ([GLASS_LENS_CONSTANTS]). Desktop and web only (#78). */
    Lens,
}

/** A uniform of the material that a smaller program declares as the constant [value], zero unless said otherwise. */
internal class GlassShaderConstant(
    val name: String,
    /** Its SkSL type, as declared in [GLASS_SHADER_SOURCE]. */
    val type: String,
    val value: Float = 0f,
    /** True when [GlassUniforms] holds exactly [value] for it (positive zero for zero), so the constant and the uniform are the same. */
    val isConstant: (GlassUniforms) -> Boolean,
)

private fun zero(v: Float): Boolean = v.toRawBits() == 0
private fun zero(v: FloatArray): Boolean = v.all(::zero)

/**
 * The uniforms that gate whole blocks of the material and never change for ordinary resting glass: the measured fold profile
 * (1; worth 5 % of the frames of a card list on a Pixel 7, #250), and, all zero, the V3 and
 * pose bodies, the held lens, the footprint mask, the endpoint output, the coverage diagnostic, the sampled
 * shape, the fusion with a neighbour, and the two accessibility modes. Nothing a press moves is here
 * (touch, press grade, press white, formation, lift, materialize stay uniforms), so a press never changes
 * the program a surface draws with (#100, #71).
 */
internal val GLASS_RESTING_CONSTANTS: List<GlassShaderConstant> = listOf(
    GlassShaderConstant("uProfile", "float", GlassProfile.Measured.uniform) { it.profile == GlassProfile.Measured.uniform },
    GlassShaderConstant("uBodyKind", "float") { zero(it.bodyKind) },
    GlassShaderConstant("uBody", "float4") { zero(it.body) },
    GlassShaderConstant("uBodyY", "float") { zero(it.bodyY) },
    GlassShaderConstant("uHeldLens", "float") { zero(it.heldLens) },
    GlassShaderConstant("uTintMaskX", "float4") { zero(it.tintMaskX) },
    GlassShaderConstant("uTintMaskY", "float4") { zero(it.tintMaskY) },
    GlassShaderConstant("uEndpointAlpha", "float") { zero(it.endpointAlpha) },
    GlassShaderConstant("uDebugCoverage", "float") { zero(it.debugCoverage) },
    GlassShaderConstant("uBandBottom", "float") { zero(it.bandBottom) },
    GlassShaderConstant("uShapeKind", "float") { zero(it.shapeKind) },
    GlassShaderConstant("uFuse", "float4") { zero(it.fuse) },
    GlassShaderConstant("uFuseShape", "float2") { zero(it.fuseRadius) && zero(it.fuseWidth) },
    GlassShaderConstant("uFrost", "float") { zero(it.frost) },
    GlassShaderConstant("uContrast", "float") { zero(it.contrast) },
)

/** The names of [GLASS_RESTING_CONSTANTS]: the resting program declares no uniform of these names, so binding skips them. */
internal val GLASS_RESTING_CONSTANT_NAMES: Set<String> = GLASS_RESTING_CONSTANTS.mapTo(HashSet()) { it.name }

/** [source] with each of [constants] declared as a constant instead of a uniform. Fails if a declaration is not found once. */
internal fun glassShaderWithConstants(source: String, constants: List<GlassShaderConstant>): String {
    var out = source
    for (c in constants) {
        val declaration = Regex("""uniform\s+${c.type}\s+${c.name};""")
        check(declaration.findAll(out).count() == 1) { "Glass shader contract changed: ${c.name}" }
        val number = "${c.value.toInt()}.0".also { check(c.value == c.value.toInt().toFloat()) { "Not a whole number: ${c.name}" } }
        val value = if (c.type == "float") number else "${c.type}($number)"
        out = declaration.replace(out, "const ${c.type} ${c.name} = $value;")
    }
    return out
}

/**
 * The resting program (#100): [GLASS_SHADER_SOURCE] with [GLASS_RESTING_CONSTANTS] as constants, so the compiler
 * drops the body, held, mask, field and fusion code a resting panel never runs. Generated, never edited: the two
 * programs cannot drift apart, and `GlassVariantIdentityTest` holds them to equal pixels.
 */
internal val GLASS_RESTING_SHADER_SOURCE: String by lazy { glassShaderWithConstants(GLASS_SHADER_SOURCE, GLASS_RESTING_CONSTANTS) }

/**
 * [GLASS_RESTING_CONSTANTS] without the neighbour: a tab bar beside its search button, and that button. Under a finger the
 * two are drawn anew in every frame, and on a weak GPU that was nine tenths of a lens drag (#250).
 */
internal val GLASS_JOINED_CONSTANTS: List<GlassShaderConstant> = GLASS_RESTING_CONSTANTS.filter { it.name != "uFuse" && it.name != "uFuseShape" }
    .also { check(it.size == GLASS_RESTING_CONSTANTS.size - 2) { "Glass resting uniforms changed" } }

/** The names of [GLASS_JOINED_CONSTANTS], which the joined program declares no uniform for. */
internal val GLASS_JOINED_CONSTANT_NAMES: Set<String> = GLASS_JOINED_CONSTANTS.mapTo(HashSet()) { it.name }

/** The joined program (#250): [GLASS_SHADER_SOURCE] with [GLASS_JOINED_CONSTANTS] as constants. `GlassVariantIdentityTest` holds the two to equal pixels. */
internal val GLASS_JOINED_SHADER_SOURCE: String by lazy { glassShaderWithConstants(GLASS_SHADER_SOURCE, GLASS_JOINED_CONSTANTS) }

/**
 * What a clear lens ([GlassStyle.clearLens]) never uses: a selector's body and endpoint, a sampled shape, a fusion, the
 * wide tone strip, scatter and dispersion. All of it is fixed by the style and the shape, so nothing a press moves is here;
 * the lens strength, the touch light, formation and the accessibility modes stay uniforms.
 */
internal val GLASS_LENS_CONSTANTS: List<GlassShaderConstant> =
    setOf(
        "uBodyKind", "uBody", "uBodyY", "uTintMaskX", "uTintMaskY", "uEndpointAlpha", "uShapeKind", "uFuse", "uFuseShape",
    ).let { names ->
        GLASS_RESTING_CONSTANTS.filter { it.name in names }.also { check(it.size == names.size) { "Glass resting uniforms changed" } }
    } + listOf(
        GlassShaderConstant("uProfile", "float", GlassProfile.Lens.uniform) { it.profile == GlassProfile.Lens.uniform },
        GlassShaderConstant("uWideStrip", "float") { zero(it.wideStrip) },
        GlassShaderConstant("uWideKernel", "float") { zero(it.wideKernel) },
        GlassShaderConstant("uBlur", "float") { zero(it.blurRadius) },
        GlassShaderConstant("uAberration", "float") { zero(it.aberration) },
    )

/** The names of [GLASS_LENS_CONSTANTS], which the lens program declares no uniform for. */
internal val GLASS_LENS_CONSTANT_NAMES: Set<String> = GLASS_LENS_CONSTANTS.mapTo(HashSet()) { it.name }

/**
 * The lens program (#78): [GLASS_SHADER_SOURCE] with [GLASS_LENS_CONSTANTS] as constants. Direct3D links it in about a
 * tenth of the time the lens took before, and a switch's lens first appears under a finger. `GlassLensProgramTest` holds the two to equal pixels.
 */
internal val GLASS_LENS_SHADER_SOURCE: String by lazy { glassShaderWithConstants(GLASS_SHADER_SOURCE, GLASS_LENS_CONSTANTS) }
