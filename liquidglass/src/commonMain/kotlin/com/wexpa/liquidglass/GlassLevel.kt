package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The colour of the interior of glass of [style] over a flat page of colour [page], as the material shader computes it from
 * the style's own fields (`GlassShaderSource`, from the tint to Increase Contrast): no edge, no light and no touch, and
 * nothing a flat page does not have. [shade] is what a [GlassTopShade] takes off there. Lenses are not covered.
 */
internal fun glassLevel(style: GlassStyle, page: Color, sizeFactor: Float, frost: Float, contrast: Float, themeDark: Boolean, shade: Float = 0f): Color {
    val measured = style.profile != GlassProfile.Legacy
    // The shadow this glass casts is part of what it shows ([GlassStyle.contactShadow]), but not of the wide copy that most of
    // the tone comes from.
    val detail = if (measured && style.hasWideKernel) style.fineShare.coerceIn(0f, 1f) - style.detailLift.coerceIn(-1f, 1f) else 1f
    val lit = 1f - detail * glassShadow(sizeFactor).alpha * style.contactShadow.coerceIn(0f, 1f) * style.contactShadowInside.coerceIn(0f, 1f)
    val x = floatArrayOf(page.red * lit, page.green * lit, page.blue * lit)
    val y = luma(x)
    val tint = floatArrayOf(style.tint.red, style.tint.green, style.tint.blue)
    if (!measured) toneMap(tint, y, style.adaptivity)
    val strength = (style.tint.alpha * (if (measured) 1f else .9f + .35f * sizeFactor) + frost.coerceIn(0f, 1f) * .35f).coerceIn(0f, .95f)
    val absorb = style.tintAbsorption.coerceIn(0f, 1f)
    val chroma = GlassMaterial.chromaOf(style.detailLift.coerceIn(-1f, 1f), style.chromaGain)
    val lift = (style.tintLift - style.liftAdaptivity * y).let { if (style.liftAdaptivity > 0f) it.coerceAtLeast(0f) else it }
    val solid = glassContrastSolid(style, contrast, themeDark)
    val out = FloatArray(3) { i ->
        var c = x[i] + (tint[i] - x[i]) * strength
        if (absorb > .001f) {
            val medium = (x[i] * (1f + (tint[i] - 1f) * .85f) + tint[i] * .38f * (1f - y)).coerceIn(0f, 1f)
            c += (x[i] + (medium - x[i]) * strength - c) * absorb
        }
        c += style.toneCurve * x[i] * (1f - x[i])
        if (chroma[6] > 0f) {
            val d = x[i] - y
            c += chroma[6] * (d * (chroma[i] + chroma[3 + i] * y - (1f - strength)) - style.toneCurve * d * (1f - y - x[i]))
        }
        c += lift - shade
        // Even the faintest highlight takes the colour through Oklab, which folds a channel below black back and cuts one off at white.
        if (measured) c += (abs(c).coerceAtMost(1f) - c) * style.highlightChroma.coerceIn(0f, 1f)
        (c + (solid[i] - c) * solid[3]).coerceIn(0f, 1f)
    }
    return Color(out[0], out[1], out[2])
}

/** How far this glass blurs the page where its tone is concerned. */
internal val GlassStyle.toneBlur: Dp get() = if (profile != GlassProfile.Legacy && hasWideKernel) maxOf(wideKernel, blurRadius) else blurRadius

private val GlassStyle.hasWideKernel: Boolean get() = wideKernel.isSpecified && wideKernel > 0.dp

/** The weights of the shader's `luma`. */
private fun luma(c: FloatArray) = .2126f * c[0] + .7152f * c[1] + .0722f * c[2]

/** The shader's `toneMappedTint`: what the legacy profile's tint becomes over a page of luma [y]. */
private fun toneMap(tint: FloatArray, y: Float, adapt: Float) {
    val value = 1f + (1.10f + (.88f - 1.10f) * y - 1f) * adapt
    val saturation = 1f + (.88f + (1.06f - .88f) * y - 1f) * adapt
    val mean = (tint[0] + tint[1] + tint[2]) / 3f
    for (i in 0..2) tint[i] = ((mean + (tint[i] - mean) * saturation) * value).coerceIn(0f, 1f)
}

/** The page as [GlassPageProbe] read it: [argb], row by row, one pixel for [step] of the page's. */
internal class GlassPagePixels(val argb: IntArray, val width: Int, val height: Int, val step: Float)

/** How many places under one piece of glass are looked at. */
private const val MostSamples = 256

/** What [view]'s glass looks like over this page; null while none of it is on it. */
internal fun GlassPagePixels.levelsUnder(view: GlassInkView): GlassInkLevels? {
    val b = view.bounds
    val left = (b.left / step).roundToInt().coerceIn(0, width); val right = (b.right / step).roundToInt().coerceIn(0, width)
    val top = (b.top / step).roundToInt().coerceIn(0, height); val bottom = (b.bottom / step).roundToInt().coerceIn(0, height)
    if (left >= right || top >= bottom) return null
    // Percentiles need no more than a few hundred of them.
    val every = sqrt((right - left) * (bottom - top) / MostSamples.toFloat()).toInt() + 1
    val levels = FloatArray(((right - left - 1) / every + 1) * ((bottom - top - 1) / every + 1))
    val onPill = if (view.ground.pill != null) FloatArray(levels.size) else null
    var n = 0
    for (y in top until bottom step every) for (x in left until right step every) {
        val own = seenThrough(view, x, y)
        if (onPill != null) onPill[n] = (view.ground.onPill(own, view.frost) ?: own).luminance()
        levels[n++] = own.luminance()
    }
    val own = levels.tenthAndNinetieth()
    val pill = onPill?.tenthAndNinetieth() ?: return own
    return GlassInkLevels(minOf(own.low, pill.low), maxOf(own.high, pill.high))
}

private fun FloatArray.tenthAndNinetieth(): GlassInkLevels {
    sort()
    return GlassInkLevels(this[(lastIndex * .1f).roundToInt()], this[(lastIndex * .9f).roundToInt()])
}

/** The colour of [view]'s glass at one place, over the glass it lies on if there is any there. */
private fun GlassPagePixels.seenThrough(view: GlassInkView, x: Int, y: Int): Color {
    val under = view.under?.takeIf { it.bounds.contains(Offset((x + .5f) * step, (y + .5f) * step)) }
    val behind = if (under != null) seenThrough(under, x, y) else mean(x, y, view.blur / step)
    return glassLevel(view.ground.style, behind, view.sizeFactor, view.frost, view.contrast, view.ground.dark, view.shade)
}

/** The page round one place under a blur of [sigma] pixels: the mean of a square that spreads as far as the blur does. */
private fun GlassPagePixels.mean(x: Int, y: Int, sigma: Float): Color {
    // A box of half-width r spreads by r / sqrt(3).
    val r = (sigma * 1.732f).roundToInt()
    var red = 0; var green = 0; var blue = 0; var n = 0
    for (j in maxOf(y - r, 0)..minOf(y + r, height - 1)) for (i in maxOf(x - r, 0)..minOf(x + r, width - 1)) {
        val c = argb[j * width + i]
        red += c shr 16 and 255; green += c shr 8 and 255; blue += c and 255; n++
    }
    val whole = n * 255f
    return Color(red / whole, green / whole, blue / whole)
}
