package com.wexpa.liquidglass

/**
 * The content pass: an element's own content, seen through its glass.
 *
 * Some content is not *on* a panel but *in* it — the symbol a selection lens is crossing, what a
 * magnifier is held over. Apple's tab bar does this: as the indicator slides across a symbol,
 * the symbol is seen through the lens, bent and colour-split where the rim refracts it, and it
 * keeps its full colour while it is — the lens dims the list behind it, not the symbol inside it.
 *
 * So the content cannot simply be recorded into the backdrop: it would then be tinted, dimmed
 * and blurred with everything else the glass shows. It gets its own pass instead, through the
 * **same** distance field, bevel and Snell deviation as [GLASS_SHADER_SOURCE], with the same
 * dispersion and the same touch magnifier, and nothing else — no scatter, no tint, no lighting.
 * The result is premultiplied and clipped to the shape, and is drawn over the material.
 *
 * Kept in lockstep with the geometry half of the panel shader: any change to `sdShape`,
 * `bevelSlope`, `snellShift` or the `bend` construction there has to land here too, or the
 * content will bend differently from the backdrop it sits in.
 */
internal val GLASS_CONTENT_SHADER_SOURCE = """
uniform shader content;        // the element's content, transparent, recorded with uPad around it
uniform shader field;          // sampled distance field, used only when uShapeKind is 1

uniform float2  uSize;
uniform float   uPad;
uniform float2  uCrop;         // this layer's corner inside the padded frame, whole px; every length below is in the padded frame
uniform float4  uRadii;
uniform float4  uFuse;
uniform float2  uFuseShape;
uniform float   uCornerPower;
uniform float   uShapeKind;
uniform float   uFieldRange;
uniform float   uFieldScale;

uniform float   uRefractBand;
uniform float   uRefractDepth;
uniform float   uIor;
uniform float   uBevelPower;
uniform float   uAberration;
uniform float   uScale;
uniform float   uMaterialize;
uniform float   uProfile;
uniform float   uFormation;
uniform float   uFoldCorners;
uniform float   uRimMirror;
uniform float   uRimMirrorGain;
uniform float   uHeldLens;     // GlassProfile.Held: how far the tab-bar lens has formed, 0 to 1
uniform float   uBandBottom;   // the held lens's band where its rim faces down, as a share of uRefractBand; 0 keeps it (GlassStyle.bodyBandScale > 1)
uniform float   uHeldMagnification; // interior zoom of the held lens at full formation (GlassStyle.heldMagnification)
uniform float   uRestMap;      // resting-corner source map: 0 legacy, 1 the measured table (GlassRestMap)

uniform float2  uTouch;
uniform float   uTouchAmt;

uniform float4  uBody;         // V3 body: left centre x, right centre x, left radius, right radius, centred frame
uniform float   uBodyY;
uniform float   uBodyKind;     // 1 = V3 two-disk body, 2 = the pose body, 0 = uRadii
uniform float4  uPoseA;        // the 2x2 pose matrix A, row major
uniform float4  uPoseAInv;     // its inverse
uniform float4  uPoseC;        // (cx, cy) reference centre, (bx, by) = k / R
uniform float4  uPoseD;        // (spine, radius, scaleX, band)
uniform float4  uPoseE;        // (squircle, exponent, wall, reach): the superellipse blend (#93), the end wall's press (#238), beyondLens
uniform float   uEndpointAlpha;// 1 emits the ink premultiplied and unmasked, for endpoint composition
uniform float   uEdgeFold;     // straight-run fold strength, shared with the panel pass
uniform float   uInkSplit;     // per-channel split for semantic ink; 0 means one sharp sample
uniform float   uHeldInk;      // 1 uses the continuous held ink map instead of the seamed one; 0 to -1 the seamed one, by how far the lens is the dark bar's

$GLASS_ANALYTIC_NORMAL_SKSL

$GLASS_BODY_SKSL

$GLASS_POSE_SKSL

half4 inkAt(float2 p) { return content.eval(p - uCrop); }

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

float bevelSlope(float e, float p) {
    float u = 1.0 - clamp(e, 0.002, 0.998);
    float up = pow(u, p);
    return pow(u, p - 1.0) / pow(max(1.0 - up, 1e-4), 1.0 - 1.0 / p);
}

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
    if (uBodyKind > 1.5) {
        float blend = smoothstep(b + 0.08, b * 0.40, u);
        float mirrored = mix(u, b + max(b * 1.05 - u * 0.55, 0.0) * rimGain(), blend);
        return mix(u, mirrored, clamp(formation, 0.0, 1.0));
    }
    float mirrored = (u < b) ? (b + (b - u) * rimGain()) : u;
    return mix(u, mirrored, clamp(formation, 0.0, 1.0));
}

// The selected ink under a formed tab-bar lens: the source depth a pixel at depth u shows, both in units of the
// band. iOS 27 draws the ink it carries out to the rim: from 0.47 of the band inward the ink is shown where it is;
// outward of that every pixel shows the ink about 0.38 of the band in, so an icon the lens partly covers is drawn
// out into a tail that reaches the rim, and ink nearer the rim than that is not shown. Measured on a lens held
// still or dragged slowly between two tabs (LOLL8185, nine frames 23.9-26.7 and 31.3 s; the lens is 352 x 223 px
// there, its band 74 px): a least-squares fit of the displayed ink against each tab's own ink gives source depths
// 27.7, 27.7, 27.9, 28.3, 28.3, 29.0, 31.3, 35.5 and 41.7 px at displayed depths 4, 8, 12, 16, 20, 25, 30, 36 and
// 42 px, the same on both tab pairs. Authored: the power curve through those points, which meets the interior with
// slope 1. The map does not depend on the lens's speed: the still frames show it in full.
float heldInkLens(float u) {
    return (u >= 0.47) ? u : 0.38 + 0.09 * pow(u / 0.47, 5.2);
}

// How much deeper than blue the green of that ink is taken from at the rim, in units of the band (red twice as
// much): the same fit run on the green channel reads 4.0 px deeper at displayed depth 4 px, 0.9 px at 8 and nothing
// from 12 px inward. Measured for green against blue; red's share is authored (the ink is blue, so the recordings do
// not carry it).
float heldInkRimSplit(float u) {
    float t = max(1.0 - u / 0.34, 0.0);
    return 0.082 * t * sqrt(t);
}

// One channel's fetch of that drawn-out ink: a smooth nine-tap tent of radius r along, across, and diagonal to the normal.
half4 heldInkSoft(float2 q, float2 along, float2 across, float r) {
    float2 d1 = (along + across) * (0.65 * r);
    float2 d2 = (along - across) * (0.65 * r);
    return (inkAt(q) * half(4.0)
        + (inkAt(q + along * r) + inkAt(q - along * r)
            + inkAt(q + across * r) + inkAt(q - across * r)) * half(2.0)
        + inkAt(q + d1) + inkAt(q - d1)
        + inkAt(q + d2) + inkAt(q - d2)) * half(1.0 / 16.0);
}

half4 main(float2 at) {
    float2 coord = at + uCrop;
    float2 local = coord - float2(uPad);
    float2 halfSize = uSize * 0.5;
    float2 p = local - halfSize;
    if (uBodyKind > 1.5 && beyondLens(p, uPoseA, uPoseC, uPoseD, uPoseE.w)) return half4(0.0);

    float d = sdShape(p, halfSize);
    // A one-pixel box ramp across the outline: iOS 27 covers its outermost pixel fully and its AA spans 1.00 px
    // (Safari lab circles and capsules, m202c, 0.017 rms). The earlier 1.5 px smoothstep let 2/27 of the backdrop
    // into the outermost pixel, dimming the rim there and tying it to the backdrop.
    float coverage = clamp(0.5 - d, 0.0, 1.0);
    if (coverage <= 0.0) {
        return half4(0.0);
    }

    float scale = clamp(uScale, 0.0, 1.0);

    // The measured fold profile takes the panel's closed-form normal under the panel's own decision, so
    // the content bends exactly as the material it sits in (closeout Phase 3). The held lens and the
    // legacy profile keep the differenced field they shipped with; their output is unchanged.
    float2 n;
    float axisFade;
    if (uBodyKind > 1.5) {
        // The pose body's own transformed normal, from the same shared query as its distance.
        float4 pq = poseQuery(p, uPoseA, uPoseAInv, uPoseC, uPoseD);
        n = float2(pq.y, pq.z);
        axisFade = 1.0;
    } else if (uBodyKind > 0.5) {
        // The body's own exact normal, from the same shared query as its distance.
        float4 bq = bodyQuery(p, uBody, uBodyY);
        n = float2(bq.y, bq.z);
        axisFade = 1.0;
    } else if (abs(uProfile - 1.0) < 0.5 && analyticNormalEligible(uShapeKind, uRefractBand, halfSize, uFuseShape.y) > 0.5) {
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
    float e = clamp(depth / max(uRefractBand, 0.001), 0.0, 1.0);
    float pw = max(uBevelPower, 1.5);
    float slope = bevelSlope(e, pw);

    float bend = snellShift(slope, uIor) / max(snellShift(bevelSlope(0.0, pw), uIor), 1e-4);
    bend *= smoothstep(1.0, 0.75, e) * axisFade * smoothstep(0.0, 1.5, depth);
    bend = clamp(bend, 0.0, 1.0);

    float mat = clamp(uMaterialize, 0.0, 1.0);
    float lens = uRefractDepth * mix(0.85, 1.25, scale) * mat;

    float2 touchDelta = local - uTouch;
    float touchSigma = max(min(uSize.x, uSize.y), 1.0);
    float touchFall = exp(-dot(touchDelta, touchDelta) / (touchSigma * touchSigma))
        * clamp(uTouchAmt, 0.0, 1.0);
    float2 base = coord - touchDelta * (touchFall * 0.17);
    // Interior magnification of the held lens ([GlassStyle.heldMagnification]): the aperture
    // zooms about the body's centre, so the held item reads larger and the bar's own edge is
    // carried outward inside the lens, which is what the calm held references show. Zero for
    // every other profile, and it rises and falls with the lens itself.
    if (uHeldMagnification > 0.0 && uProfile >= 1.5 && uProfile < 2.5) {
        float2 magCentre = (uBodyKind > 1.5) ? uPoseC.xy
            : ((uBodyKind > 0.5) ? float2((uBody.x + uBody.y) * 0.5, uBodyY) : float2(0.0));
        base -= (p - magCentre) * (uHeldMagnification * clamp(uHeldLens, 0.0, 1.0) * mat);
    }

    float2 push = n * bend * lens;
    // The softness of the ink a formed tab-bar lens draws out to its rim, as a length in px; 0 everywhere else.
    float inkSoft = 0.0;
    // Share of the sharp blue glyph core kept over the soft spread (1 inside the icon, fading out across the stretched rim tail).
    float sharpCore = 1.0;
    // How much of that ink the lens's outermost pixels keep: its own outline is drawn over the ink there.
    float inkRim = 1.0;
    float split = uInkSplit * bend;
    float2 pushR = push * (1.0 - split);
    float2 pushB = push * (1.0 + split);
    float haloZone = 0.0;
    // The share of its blue the ink of a dark held lens keeps at two of its corners (below).
    float inkBlue = 1.0;
    if (uProfile >= 0.5 && uProfile < 2.5) {
        // The same inward fold the backdrop goes through; see the panel shader.
        // A held lens whose band its style widened (GlassStyle.bodyBandScale > 1, Calm's GlassCalmLensBand) keeps a
        // narrower band where its rim faces down (#94): a label sitting in a wide bottom band was swapped for mirrored
        // content and cut, where iOS keeps it and bends its ends along the rim (docs/2 8.6 s). uBandBottom 0 is off,
        // so every other style keeps its band. Authored.
        float heldBottom = step(1.5, uProfile) * (1.0 - step(2.5, uProfile)) * clamp(uHeldLens, 0.0, 1.0)
            * smoothstep(0.2, 0.8, n.y);
        // The lens a hold, a drag or a throw formed on a pose selector (the tab bar's held material: a rim mirror with
        // uFoldCorners exactly 1) shows its ink through heldInkLens over its whole band. A tap in transit
        // (uFoldCorners below 1) and every other held lens keep the maps they had.
        float inkLens = step(1.5, uProfile) * (1.0 - step(2.5, uProfile)) * step(1.5, uBodyKind)
            * step(0.0001, uRimMirror) * step(0.999, uFoldCorners) * (1.0 - step(1.001, uFoldCorners));
        // That ink is drawn out only where the rim faces along the bar, at the lens's two ends, which is where the
        // map was measured (a neighbour's icon and label crossing an end). Along the top and bottom runs the lens
        // keeps the map it had: iOS's lens flattened by a fast drag (docs/2 18.97-19.03 s, 458 x 145 px) cuts the
        // icon at its top rim and keeps the label whole, and its lens landing on a tab (IMG_7049 37.39 s) shows the
        // dots and the label clean, where drawing them out all round pulled both into vertical bars that reached the
        // rim for a quarter of a second. Authored ramp over the rim normal's along-bar share.
        float inkEnds = inkLens * smoothstep(0.24, 0.56, abs(n.x)) * (1.0 - smoothstep(0.88, 0.97, abs(n.y)));
        // A tap in transit (uFoldCorners between 0 and 1) draws its ink out to the rim all round (#94 item 23): on iOS the
        // icon's top runs up into the bubble's top edge and the label down into its bottom one (docs/1 1.00-1.10 s).
        float tapInk = step(1.5, uProfile) * (1.0 - step(2.5, uProfile)) * step(1.5, uBodyKind)
            * step(0.0001, uRimMirror) * step(0.0001, uFoldCorners) * (1.0 - step(0.999, uFoldCorners));
        inkLens = max(inkLens, tapInk);
        inkEnds = max(inkEnds, tapInk);
        float W = max(uRefractBand * mix(1.0, (uBandBottom > 0.0) ? uBandBottom : 1.0, heldBottom) * mix(1.0, 1.32, tapInk), 0.001);
        float u = clamp(depth / W, 0.0, 1.0);
        float uFull = clamp(depth / max(uRefractBand, 0.001), 0.0, 1.0);
        float corner = (uBodyKind > 1.5)
            ? poseCorner(p, uPoseAInv, uPoseC, uPoseD)
            : ((uBodyKind > 0.5)
                ? bodyCorner(p, uBody, uBodyY)
                : ((uShapeKind < 0.5) ? cornerWeight(p, halfSize, uRadii) : 1.0));
        float heldFamily = step(1.5, uProfile);
        float held = heldFamily * clamp(uHeldLens, 0.0, 1.0);
        float heldMap = (uHeldInk > 0.5) ? heldSourceContinuous(u) : heldSource(u);
        // The resting map's weight: corner arcs, plus a capsule's straight runs on the measured map (#216).
        float restW = (uBodyKind < 0.5 && uShapeKind < 0.5) ? restCorner(corner, p, halfSize, uRadii) : corner;
        float proudRun = (uBodyKind > 1.5) ? smoothstep(1.26, 1.36, length(float2(uPoseA.y, uPoseA.w))) : 1.0;
        float heldRunMap = (inkLens > 0.5) ? mix(u, heldMap, proudRun) : heldMap;
        // A tap's ink is taken from just inside the icon's edge: on iOS 27.4 (clock-short-dark 19.03-19.17 s) the tails run together
        // into one column of the ink's own colour, narrower toward the icon, and are gone as the lens reaches its full height, some
        // 250 ms after the finger. Taken deeper (.44, fitted on iOS 26) they were five red and green lines that stayed 100 ms longer.
        float pullPlateau = mix(mix(0.38, 0.24, clamp(uFormation, 0.0, 1.0)), 0.31, tapInk);
        float endInkMap = (u >= 0.47) ? u : pullPlateau + (0.47 - pullPlateau) * pow(u / 0.47, 4.4);
        float heldSrc = (inkLens > 0.5) ? mix(heldRunMap, endInkMap, inkEnds) : heldMirror(u, heldMap, corner);
        float src = mix(measuredSource(u, uFormation * mix(1.0, corner, clamp(uFoldCorners, 0.0, 1.0)), restW), mix(u, heldSrc, held), heldFamily);
        float capLens = clamp(uFoldCorners - 1.0, 0.0, 1.0) * corner * (1.0 - heldFamily) * (1.0 - step(0.5, uRestMap));
        src = mix(src, heldMap, capLens);
        float shift = (depth < W) ? (src * W - depth) : 0.0;
        shift = mix(max(shift, 0.0), shift, max(heldFamily, capLens)) * mat * axisFade * smoothstep(0.0, 1.5, depth);
        // The colour split lives where the fold does: at the caps when uFoldCorners confines it.
        float foldMask = mix(1.0, corner, clamp(uFoldCorners, 0.0, 1.0));
        float mirrorZone = mix(rimZone(u) * clamp(uFormation, 0.0, 1.0) * foldMask,
            (1.0 - smoothstep(0.45, 0.55, u)) * held, heldFamily);
        float delta = mix(uInkSplit * 4.0 * abs(shift) * mirrorZone * mat,
            uInkSplit * 4.0 * abs(shift) * held * mat, heldFamily);
        push = -n * shift;
        // The fold shows red the deeper content; the held lens shows blue the deeper content,
        // so blue's copy of the pulled-in edge lands outermost (FINDINGS 19).
        float heldOrder = heldFamily * (1.0 - ((uRimMirror > 0.0) ? clamp(uFormation, 0.0, 1.0) * foldMask : 0.0));
        float dR = mix(delta, -delta, heldOrder);
        float maxOutward = mix(0.0, max(uPad, W), heldOrder);
        float shiftR = max(shift + dR, -maxOutward);
        float shiftB = max(shift - dR, -maxOutward);
        pushR = -n * shiftR;
        pushB = -n * shiftB;
        if (inkEnds > 0.0) {
            // The measured rim split in place of the proportional one: blue follows the map, green and red are
            // taken from deeper inside at the rim.
            float rimSplit = step(0.0001, max(uAberration, uInkSplit)) * heldInkRimSplit(u) * mix(1.0, 0.35, tapInk) * W * held * mat * axisFade * smoothstep(0.0, 1.5, depth);
            float moveSym = clamp(uFormation, 0.0, 1.0);
            pushB = mix(pushB, -n * max(shift - 0.85 * rimSplit * moveSym, -maxOutward), inkEnds);
            push = mix(push, -n * (shift + rimSplit * (1.0 - 0.65 * moveSym)), inkEnds);
            pushR = mix(pushR, -n * (shift + rimSplit * (2.0 - 0.55 * moveSym)), inkEnds);
            // A tap's tails also fan out along the rim, blue one way and green the other: about 3 px at the rim, a thin fringe on
            // tails that keep the ink's colour (clock-short-dark, as above; the shares are authored).
            float fan = 0.04 * W * tapInk * step(0.0001, max(uAberration, uInkSplit)) * held * mat * axisFade
                * smoothstep(0.0, 1.0, 1.0 - u / 0.47);
            float2 rimAcross = float2(n.y, -n.x) * fan;
            pushB -= rimAcross;
            push += rimAcross;
            haloZone = step(0.0001, max(uAberration, uInkSplit)) * held * mat * axisFade * heldBottom * inkEnds
                * smoothstep(0.52, 0.85, u) * (1.0 - smoothstep(0.46, 0.72, uFull));
            inkSoft = max(
                W * held * mat * (1.0 - smoothstep(0.30, 0.47, u))
                    * mix(1.0, 1.30, 1.0 - smoothstep(0.05, 0.28, u)) * inkEnds,
                0.25 * uRefractBand * haloZone
            );
            sharpCore = mix(1.0, smoothstep(0.12, 0.32, u) * (1.0 - 0.55 * clamp(uFormation, 0.0, 1.0)), inkEnds * (1.0 - smoothstep(0.45, 0.60, u)));
            // At the upper right and lower left of iOS's dark lens the ink is green along the rim: its blue is short there by
            // about .45 over the outer 8 px and whole again 16 px in (LOLL8185 25.4-27.0 s, green against blue summed along
            // the rim: .57 / .68 / .58 / .78 / .96 of the ink's own ratio at 3 / 5 / 8 / 12 / 16 px, both corners), while the
            // upper left and lower right keep it. The same two corners as the panel's colour split. Its depth is a share of the lens's
            // whole band: of the narrower one the map has where the rim faces down, it ended at half iOS's depth at the lower left.
            inkBlue = 1.0 - 0.45 * clamp(-uHeldInk, 0.0, 1.0) * held * mat * inkEnds * (1.0 - tapInk) * step(n.x * n.y, 0.0)
                * smoothstep(0.0, 0.25, abs(n.y)) * smoothstep(0.01, 0.13, abs(n.x)) * (1.0 - smoothstep(0.11, 0.22, uFull));
            // iOS's lens keeps its dark outline over the ink it draws out (LOLL8185 26.445 s: the tails end about
            // 3 px inside the rim); ours ran the ink to the last pixel. Authored ramp.
            inkRim = mix(1.0, smoothstep(1.0, 4.2, depth) * mix(0.72, 1.0, smoothstep(0.03, 0.24, u)), held * mat * inkEnds);
        }
        float pillCap = (1.0 - heldFamily) * step(0.001, uRimMirror) * step(1.5, uBodyKind)
            * clamp(uFormation, 0.0, 1.0) * smoothstep(0.20, 0.60, abs(n.x));
        if (pillCap > 0.0) {
            float pillRim = pillCap * (1.0 - smoothstep(uRimMirror * 0.70, uRimMirror * 1.15, u));
            inkSoft = max(inkSoft, 0.85 * W * pillRim * mat);
            sharpCore = min(sharpCore, mix(1.0, smoothstep(0.08, 0.26, u), pillRim));
            inkRim *= mix(1.0, smoothstep(0.8, 3.2, depth), pillRim * mat);
        }
    }

    if (uProfile >= 2.5) {
        // Do not layer a tab fold or fingertip-centred warp over a free magnifier.
        base = coord + clearLensDelta(p, halfSize, uHeldMagnification * mat);
        push = float2(0.0);
        pushR = float2(0.0);
        pushB = float2(0.0);
        bend = 0.0;
    }
    // One sharp sample is the default for semantic ink: a maximum-of-three-alpha union is not
    // correct per-channel transmission over an arbitrary background, so bulk ink dispersion is
    // off unless a consumer asks for it (V3-MODEL section 8.3). uAberration still drives the
    // page material's split in the panel pass; uInkSplit is this pass's own, and 0 there means
    // the alpha below is exactly the glyph's own.
    half4 col;
    if (inkSoft > 0.05) {
        // iOS's drawn-out ink is soft, and its tails carry a blue-violet halo: blue spreads furthest, over a core
        // that keeps the ink's own colour inside the glyph while releasing smoothly across the outer stretched tail.
        // On dark unselected glyphs over a white light bar, lift missing per-channel coverage so R/G/B transmit warm
        // amber and cool cyan prism fringes instead of collapsing into a monochrome grey shadow (#236).
        float2 across = float2(-n.y, n.x);
        half4 r = heldInkSoft(base + pushR, n, across, 0.015 * inkSoft);
        half4 gg = heldInkSoft(base + push, n, across, 0.028 * inkSoft);
        half4 bSoft = heldInkSoft(base + pushB, n, across, 0.048 * inkSoft);
        half4 bSharp = inkAt(base + pushB);
        half aProbe = max(max(r.a, gg.a), max(bSoft.a, bSharp.a));
        half rgbProbe = max(max(r.r, gg.g), max(bSoft.b, bSharp.b));
        half darkInk = clamp(half(1.0) - rgbProbe / max(aProbe, half(1e-4)), half(0.0), half(1.0));
        half bCore = mix(half(sharpCore), half(0.85), darkInk);
        half4 b = mix(bSoft, max(bSoft, bSharp), bCore) * half(inkBlue);
        half a = max(max(r.a, gg.a), b.a);
        half3 bgLift = half3(a - r.a, a - gg.a, a - b.a) * (half(0.95) * darkInk);
        col = half4(min(half3(r.r, gg.g, b.b) + bgLift, half3(a)), a);
        if (haloZone > 0.001) {
            float dirX = (n.x < 0.0) ? -1.0 : 1.0;
            half4 bHalo = heldInkSoft(base - float2(dirX, 0.0) * (0.22 * uRefractBand * haloZone), n, across, 0.08 * uRefractBand);
            half cyanAmt = half(0.16 * haloZone) * bHalo.b;
            col = max(col, half4(half(0.0), cyanAmt * half(0.92), cyanAmt, cyanAmt));
        }
    } else if (uInkSplit > 0.0001) {
        half4 r = inkAt(base + pushR);
        half4 gg = inkAt(base + push);
        half4 b = inkAt(base + pushB) * half(inkBlue);
        half a = max(max(r.a, gg.a), b.a);
        col = half4(min(half3(r.r, gg.g, b.b), half3(a)), a);
    } else {
        col = inkAt(base + push);
        col.b *= half(inkBlue);
    }
    // Endpoint mode returns the ink premultiplied and unmasked, to be composited once over the
    // opaque endpoint material before one aperture coverage is applied to the whole endpoint.
    float outAlpha = (uEndpointAlpha > 0.5) ? 1.0 : coverage;
    return col * half(outAlpha * inkRim);
}
"""
