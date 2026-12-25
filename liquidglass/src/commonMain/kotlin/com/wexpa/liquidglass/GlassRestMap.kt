package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Which source map the resting corner lens uses (the `rest` term of the measured profile's fold family:
 * chrome at rest, at the curved parts of an outline only).
 *
 * [Legacy] is the map that shipped in 0.2.0-SNAPSHOT: the ring 0.55 W inside mapped onto the outer band.
 * [Measured] is the resting-corner source map fitted on the Photos toolbar's 72 px ends (the closeout's E9
 * record, 190 measured display-to-source landmark pairs, both appearances, both calibration targets),
 * compiled as the table in [GlassRestMapTable]. It is a scoped candidate, not a global replacement:
 *
 *  - It changes only the resting contribution. Since 2.0.0, on a capsule (corners at its half-height) it holds
 *    along the straight runs too (the Safari lab pill's horizontal stripes, 16 November stills, show the run's
 *    outer band displaced as the round end's is, with no change where the end begins); shapes with smaller
 *    corners, and [Legacy], keep the corner-only lens and the straight-run formula; on [Measured] the lens fades out
 *    over one corner radius along the run (authored, since 2.0.0; 0.2 before and on [Legacy]). The fully formed
 *    sheet fold, the held-lens family, coverage, padding, normals, dispersion, blur and lighting are
 *    untouched, and the existing formation blend carries it toward the same full fold.
 *  - It was measured at one radius: 72 reference px on the iPhone 13's 3 px/pt screen, which the
 *    library carries as its 24 dp design unit by convention (a point is not a measured Android dp
 *    equivalence). At any other radius the shader evaluates the same normalised table, which is a scale
 *    extrapolation (`s_R(d) = (R/72) s_72(d 72/R)`). It was checked at one more, the dark tab bar's 93 px (31 dp)
 *    ends (docs/2 0.5 s, 25 December, #247): the four rows 0.5-3.5 px inside iOS's bottom edge show the page
 *    78.5 / 70.5 / 65.5 / 62.5 px inside, where the scaled table says 78.8 / 72.0 / 65.8 / 61.2.
 *  - Its rim band (d < 6 reference px, under the outline) is the Safari lab pill's measured source depth,
 *    which rises steeply toward the outline (1.41 W at d = 0.5 px, 0.91 W at 5.5 px; #202), not the constant
 *    the Photos table once extended; below 0.5 px it is a constant, under the displacement fade over the
 *    outermost 1.5 px. The knots of the rim are in the same normalisation as the rest, so at another radius
 *    they are the same scale extrapolation (a fixed-width rim effect would not scale: authored).
 *
 * The default is [Legacy], except [GlassStyle.inApp] and [GlassStyle.toolbar], which use [Measured] since
 * 26 October (#97), the role it was measured on, and the dark `GlassTabBarStyle.Calm` bar since 25 December (#247). Immutable per style.
 */
enum class GlassRestMap {
    Legacy,
    Measured,
}

/** The map as the shader reads it: 0 legacy, 1 measured. */
internal val GlassRestMap.uniform: Float
    get() = when (this) {
        GlassRestMap.Legacy -> 0f
        GlassRestMap.Measured -> 1f
    }

/**
 * The measured resting-corner table, in the shader's own normalisation: `u = d / W` in, `s / W` out,
 * with `W = BEVEL_RATIO * R` (0.6 R). Defined once at R = 72 reference px, W = 43.2; the values are
 * dimensionless so the same table serves every radius (as an extrapolation away from 72).
 *
 * Shape: constant [V0] below the first knot (d < 0.5 px, under the displacement fade), piecewise linear between
 * the knots, a cubic Hermite over the final interval whose slope runs from the incoming linear slope
 * [M0_END] to exactly 1 at the last knot, and identity at and above the last knot ([IDENTITY_U]). So the
 * map is continuous everywhere, its derivative is continuous into the identity join, and it has one
 * minimum (near u = 0.44, the ring 0.643 W inside) with the source depth decreasing before it and
 * increasing after — the orientation the measurement fixed.
 *
 * [source] is the reference implementation the shader text [sksl] is generated from and tested against;
 * the closeout's `exports/rest_source_map_reference_v2.py` is the same function in the analysis
 * toolchain. Compiled against the fitted curve the knots were chosen from, the table is within 0.146
 * reference px everywhere on 6..36 (gate 0.25); the rim knots below 6 are the lab pill's per-depth means, read at the
 * pixel centres, and the join at 6 px is the Photos knot, 37.8 against the lab's 38.4 (0.6 px).
 */
internal object GlassRestMapTable {
    /**
     * Knot inputs u = d / 43.2. The first six are the rim band (#202), d = 0.5, 1.5, 2.5, 3.5, 4.5, 5.5 reference px;
     * the next twelve are the Photos toolbar's knots, d = 6, 7, 8, 9.5, 11, 13, 15, 19, 23, 27, 31.5, 36.
     */
    val U = floatArrayOf(
        0.011574f, 0.034722f, 0.057870f, 0.081019f, 0.104167f, 0.127315f,
        0.138889f, 0.162037f, 0.185185f, 0.219907f, 0.254630f, 0.300926f,
        0.347222f, 0.439815f, 0.532407f, 0.625000f, 0.729167f, 0.833333f,
    )

    /**
     * Knot outputs s / 43.2. The last equals the last input: identity, exactly. The rim band's six are **measured** on
     * the Safari lab pill (R 72, W 43.2; 890 display-to-source correspondences from moving edge, line and vertical-edge
     * sweeps, both appearances, top and bottom, caps and round buttons; run mean 61.0, 53.1, 48.2, 44.3, 41.8, 39.4 px);
     * the rest are the Photos toolbar's fit, unchanged.
     */
    val V = floatArrayOf(
        1.412037f, 1.229167f, 1.115741f, 1.025463f, 0.967593f, 0.912037f,
        0.875903f, 0.823079f, 0.784259f, 0.741898f, 0.711296f, 0.681921f,
        0.661713f, 0.642755f, 0.649884f, 0.681898f, 0.745278f, 0.833333f,
    )

    /** The constant extension below the first knot (d < 0.5 reference px, under the displacement fade). */
    val V0: Float get() = V[0]

    /** Identity at and above this u (36 / 43.2). */
    val IDENTITY_U: Float get() = U[U.size - 1]

    /** Start of the Hermite interval (31.5 / 43.2). */
    val HERMITE_U: Float get() = U[U.size - 2]

    /** Slope entering the final interval: that of the preceding linear segment. */
    val M0_END: Float get() = (V[V.size - 2] - V[V.size - 3]) / (U[U.size - 2] - U[U.size - 3])

    /** Slope leaving the final interval: identity. */
    const val M1_END: Float = 1f

    /** The map, evaluated exactly as the shader evaluates it. */
    fun source(u: Float): Float {
        val n = U.size
        if (u >= U[n - 1]) return u
        if (u >= U[n - 2]) {
            val u0 = U[n - 2]; val u1 = U[n - 1]; val h = u1 - u0; val t = (u - u0) / h
            val t2 = t * t; val t3 = t2 * t
            return (2f * t3 - 3f * t2 + 1f) * V[n - 2] + (t3 - 2f * t2 + t) * h * M0_END +
                (-2f * t3 + 3f * t2) * V[n - 1] + (t3 - t2) * h * M1_END
        }
        for (i in n - 3 downTo 0) {
            if (u >= U[i]) {
                val m = (V[i + 1] - V[i]) / (U[i + 1] - U[i])
                return V[i] + m * (u - U[i])
            }
        }
        return V[0]
    }

    /** A float as a six-decimal SkSL literal, without touching the platform's locale. */
    private fun lit(x: Float): String {
        val n = (x.toDouble() * 1_000_000.0).roundToLong()
        val a = abs(n)
        val frac = (a % 1_000_000).toString().padStart(6, '0')
        return (if (n < 0) "-" else "") + (a / 1_000_000).toString() + "." + frac
    }

    /** `float restSourceMeasured(float u) { ... }`, generated from the table above. */
    val sksl: String by lazy {
        val n = U.size
        val sb = StringBuilder()
        sb.append("float restSourceMeasured(float u) {\n")
        sb.append("    if (u >= ${lit(U[n - 1])}) {\n        return u;\n    }\n")
        sb.append("    if (u >= ${lit(U[n - 2])}) {\n")
        sb.append("        float h = ${lit(U[n - 1] - U[n - 2])};\n")
        sb.append("        float t = (u - ${lit(U[n - 2])}) / h;\n")
        sb.append("        float t2 = t * t;\n        float t3 = t2 * t;\n")
        sb.append("        return (2.0 * t3 - 3.0 * t2 + 1.0) * ${lit(V[n - 2])} + (t3 - 2.0 * t2 + t) * h * ${lit(M0_END)}\n")
        sb.append("            + (-2.0 * t3 + 3.0 * t2) * ${lit(V[n - 1])} + (t3 - t2) * h * ${lit(M1_END)};\n    }\n")
        for (i in n - 3 downTo 0) {
            val m = (V[i + 1] - V[i]) / (U[i + 1] - U[i])
            sb.append("    if (u >= ${lit(U[i])}) {\n        return ${lit(V[i])} + ${lit(m)} * (u - ${lit(U[i])});\n    }\n")
        }
        sb.append("    return ${lit(V[0])};\n}")
        sb.toString()
    }
}

/**
 * The resting-corner source map as SkSL, shared verbatim by the panel, content and container shaders so
 * the three cannot disagree on where a corner pixel samples from. `uRestMap` selects the table; every
 * style defaults to the legacy one.
 */
internal val GLASS_REST_SOURCE_SKSL: String = """
// The lens of chrome at rest, at the curved parts of an outline only (FINDINGS 18): the shipping map. A
// pixel at depth u = d/W inside a rounded end shows the ring 0.55 W (0.33 R) inside, the same ring for the
// whole of 0.14-0.38 W, then eases to identity by 0.76 W; the outer 0.14 W shows slightly deeper content
// again. A straight run shows none of it (the dock's top edge leaves a boundary 30 px inside in place).
float restSourceLegacy(float u) {
    if (u >= 0.76) {
        return u;
    } else if (u >= 0.62) {
        return 0.64 + 0.857 * (u - 0.62);
    } else if (u >= 0.38) {
        return 0.55 + 0.375 * (u - 0.38);
    } else if (u >= 0.14) {
        return 0.55;
    }
    return 0.55 + 0.93 * (0.14 - u);
}

// The measured resting-corner map (GlassRestMap.Measured; GlassRestMapTable is the authority and this text
// is generated from it). From 0.139 W up, fitted on the Photos toolbar's 72 px ends over 190 measured landmark
// pairs: the source depth falls from 0.876 W at 0.139 W to a minimum of 0.643 W at 0.44 W, rises again and meets
// identity at 0.833 W with slope 1. Below 0.139 W it is the Safari lab pill's measured rim band (#202): 0.91 W at
// 0.127 W rising to 1.41 W at 0.012 W, a constant below that. At radii other than 72 reference px this is a scale
// extrapolation.
${GlassRestMapTable.sksl}

float restSource(float u) {
    return (uRestMap > 0.5) ? restSourceMeasured(u) : restSourceLegacy(u);
}

// How much of the measured map a point beside a corner that is not a capsule's end takes: all of it in the arc, none of it
// one radius along the straight run. The length is authored; no iOS panel has been measured there. At the rim the map shows
// what lies 1.41 W = 0.85 R inside the edge and the run what lies under it, so over the 0.2 R of the legacy blend the page
// sheared by 5 px per px and a dialog showed a line where its edge met its corner; over one radius the shear stays near 1.
// All four corners are weighed (r is top left, top right, bottom right, bottom left, as uRadii), so two blends that meet on
// a short run join smoothly, and a round corner above a square one does not step where the nearer corner changes.
float restRunIn(float2 p, float2 halfSize, float4 r) {
    float4 radius = min(r, float4(min(halfSize.x, halfSize.y)));
    float2 fromStart = halfSize + p;
    float2 fromEnd = halfSize - p;
    float4 along = radius - float4(max(fromStart.x, fromStart.y), max(fromEnd.x, fromStart.y),
        max(fromEnd.x, fromEnd.y), max(fromStart.x, fromEnd.y));
    float4 rest = float4(1.0) - smoothstep(-max(radius, float4(1.0)), float4(0.0), along);
    return 1.0 - rest.x * rest.y * rest.z * rest.w;
}
"""
