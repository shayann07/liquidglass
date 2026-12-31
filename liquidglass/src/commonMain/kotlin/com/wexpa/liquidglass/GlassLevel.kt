package com.wexpa.liquidglass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The colour of the interior of glass of [style] over a flat page of colour [page], as the material shader computes it from
 * the style's own fields (`GlassShaderSource`, from the tint to Increase Contrast): no edge, no light and no touch, and
 * nothing a flat page does not have. [shade] is what a [GlassTopShade] takes off there. Lenses are not covered.
 */
internal fun glassLevel(style: GlassStyle, page: Color, sizeFactor: Float, frost: Float, contrast: Float, themeDark: Boolean, shade: Float = 0f): Color {
    // Solid glass is one colour whatever lies under it, so that is what its ink is judged against.
    if (glassIsSolid(style, frost)) {
        val set = style.fallbackSurface
        return if (set.isSpecified && set.alpha >= .5f) set.copy(alpha = 1f)
            else glassStandInSurface(style, GlassStandInSettings(themeDark, frost, contrast)).copy(alpha = 1f)
    }
    val measured = style.profile != GlassProfile.Legacy
    // The shadow this glass casts is part of what it shows ([GlassStyle.contactShadow]), but not of the wide copy that most of
    // the tone comes from.
    val detail = if (measured && style.hasWideKernel) style.fineShare.coerceIn(0f, 1f) - style.detailLift.coerceIn(-1f, 1f) else 1f
    val lit = 1f - detail * glassShadow(sizeFactor).alpha * style.contactShadow.coerceIn(0f, 1f) * style.contactShadowInside.coerceIn(0f, 1f)
    val x = floatArrayOf(page.red * lit, page.green * lit, page.blue * lit)
    val y = luma(x)
    val tint = floatArrayOf(style.tint.red, style.tint.green, style.tint.blue)
    if (!measured) toneMap(tint, y, style.adaptivity)
    val strength = (style.tint.alpha * (if (measured) 1f else .9f + .35f * sizeFactor) +
        // At the full setting a lens, a selector and a film are looked through and take no frost ([glassIsSolid]); a thin surface of a style's own
        // keeps it.
        (if (frost >= 1f && (style.profile == GlassProfile.Held || style.profile == GlassProfile.Lens || style.flatColor != null)) 0f
        else frost.coerceIn(0f, 1f)) * .35f).coerceIn(0f, .95f)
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

/** How far this glass blurs the page where its tone is concerned; the frost does not reach the wide copy of the page. */
internal val GlassStyle.toneBlur: Dp get() =
    if (profile == GlassProfile.Legacy || !hasWideKernel) blurRadius else maxOf(wideKernel, blurRadius)

private val GlassStyle.hasWideKernel: Boolean get() = wideKernel.isSpecified && wideKernel > 0.dp

/**
 * The page's edge near a piece of glass, all in the page's pixels: there the glass blurs in the app's background. [margin] is how much
 * of the page round itself the glass records, so a side further away than that is not seen.
 */
@Immutable
internal class GlassPageEdge(private val glass: Rect, private val page: Size, private val margin: Float) {
    val seen: Boolean = glass.left < margin || glass.top < margin || page.width - glass.right < margin || page.height - glass.bottom < margin

    /** The share of the app's background in a blur of [blur] round one place. */
    fun beyond(x: Float, y: Float, blur: Float): Float {
        if (!seen || blur <= 0f) return 0f
        /** The normal distribution, to a hundredth. */
        fun within(side: Float, distance: Float) = if (side >= margin) 1f else 1f / (1f + exp(-1.702f * distance / blur))
        val across = within(glass.left, x) + within(page.width - glass.right, page.width - x) - 1f
        val down = within(glass.top, y) + within(page.height - glass.bottom, page.height - y) - 1f
        return (1f - across * down).coerceIn(0f, 1f)
    }
}

/** The weights of the shader's `luma`. */
private fun luma(c: FloatArray) = .2126f * c[0] + .7152f * c[1] + .0722f * c[2]

/** The shader's `toneMappedTint`: what the legacy profile's tint becomes over a page of luma [y]. */
private fun toneMap(tint: FloatArray, y: Float, adapt: Float) {
    val value = 1f + (1.10f + (.88f - 1.10f) * y - 1f) * adapt
    val saturation = 1f + (.88f + (1.06f - .88f) * y - 1f) * adapt
    val mean = (tint[0] + tint[1] + tint[2]) / 3f
    for (i in 0..2) tint[i] = ((mean + (tint[i] - mean) * saturation) * value).coerceIn(0f, 1f)
}

/**
 * The page as [GlassPageProbe] read it: [argb], row by row, one pixel for [step] of the page's. With glass on several of the open dialogs,
 * sheets and menus there are [layers] of them, and more pictures of the same size follow the first, which has every dimming on it;
 * the page counts as the lowest layer, without a dimming, where glass of its own lies under them. For each layer but the uppermost: the page with the dimming up to that layer, and the next layer's own dimming on black and on white.
 */
internal class GlassPagePixels(val argb: IntArray, val width: Int, val height: Int, val step: Float, val layers: Int = 1) {
    /** Which picture glass of [layer] lies on, where no other glass is under it. */
    fun pageUnder(layer: Int?): Int = if (layer == null || layer >= layers - 1) 0 else 1 + 3 * layer

    /** [seen] under the dimming of [layer], which is not the lowest. */
    fun dimmed(seen: Color, layer: Int, x: Int, y: Int): Color {
        val black = argb[((3 * layer - 1) * height + y) * width + x]
        val white = argb[(3 * layer * height + y) * width + x]
        fun through(c: Float, shift: Int): Float {
            val low = black shr shift and 255; val high = white shr shift and 255
            return ((low + c * (high - low)) / 255f).coerceIn(0f, 1f)
        }
        return Color(through(seen.red, 16), through(seen.green, 8), through(seen.blue, 0))
    }

    companion object {
        /** How many pictures there are for [layers]. */
        fun pictures(layers: Int): Int = 1 + 3 * (layers - 1)
    }
}

/** How many places under one piece of glass are looked at, and how many for a guess before it has a place. */
private const val MostSamples = 256
internal const val FewSamples = 64

/**
 * What the content of [view]'s glass lies on over this page, all along the glass wherever a pill on it is; null while none of it is on the page.
 * Glass so small, or so far off the page, that no pixel is under its [GlassInkView.content] is looked at whole.
 */
internal fun GlassPagePixels.levelsUnder(view: GlassInkView, most: Int = MostSamples): GlassInkLevels? = levelsIn(view, view.content, most) ?: levelsIn(view, view.bounds, most)

private fun GlassPagePixels.levelsIn(view: GlassInkView, b: Rect, most: Int): GlassInkLevels? {
    val left = (b.left / step).roundToInt().coerceIn(0, width); val right = (b.right / step).roundToInt().coerceIn(0, width)
    val top = (b.top / step).roundToInt().coerceIn(0, height); val bottom = (b.bottom / step).roundToInt().coerceIn(0, height)
    if (left >= right || top >= bottom) return null
    // Percentiles need no more than a few hundred of them.
    val every = sqrt((right - left) * (bottom - top) / most.toFloat()).toInt() + 1
    val levels = FloatArray(((right - left - 1) / every + 1) * ((bottom - top - 1) / every + 1))
    val ground = view.ground
    val beside = if (ground.alike != null) FloatArray(levels.size) else null
    var n = 0
    for (y in top until bottom step every) for (x in left until right step every) {
        val own = seenThrough(view, x, y, view.contentPlace((x + .5f) * step, (y + .5f) * step, b))
        // The thumb for the words beside it, and the track for the one on it.
        beside?.set(n, (if (ground.pill == null) ground.onPill(own, view.frost, ground.alike) ?: own else own).luminance())
        levels[n++] = (ground.onPill(own, view.frost) ?: own).luminance()
    }
    val under = levels.tenthAndNinetieth()
    // A typical level only for glass that blurs nothing, a Control Center tile: blurred glass keeps to the two ends.
    val other = beside?.tenthAndNinetieth() ?: return if (view.blur == 0f && ground.pill == null) under.copy(typical = typicalLevel(levels)) else under
    return ground.together(under, other)
}

private fun FloatArray.tenthAndNinetieth(): GlassInkLevels {
    sort()
    return GlassInkLevels(this[(lastIndex * .1f).roundToInt()], this[(lastIndex * .9f).roundToInt()])
}

/**
 * The colour of [view]'s glass over one pixel of the page, over the glass it lies on if there is any there. What depends on where the
 * content is and not on the page, the app's background at the page's edge and the shade along the top, is taken at [place].
 */
private fun GlassPagePixels.seenThrough(view: GlassInkView, x: Int, y: Int, place: Offset): Color {
    val under = view.under.lastOrNull { it.bounds.contains(Offset((x + .5f) * step, (y + .5f) * step)) }
    val behind = if (under != null) {
        var seen = seenThrough(under, x, y, place)
        // What the layers above that glass dim lies over it, not under it.
        for (layer in (under.layer ?: layers) + 1..minOf(view.layer ?: layers, layers - 1)) seen = dimmed(seen, layer, x, y)
        seen
    } else mean(x, y, view.blur / step, pageUnder(view.layer), view.ground, view.edge?.beyond(place.x, place.y, view.blur) ?: 0f)
    val shade = view.shade?.invoke(place.y - view.bounds.top) ?: 0f
    return glassLevel(view.ground.style, behind, view.sizeFactor, view.frost, view.contrast, view.ground.dark, shade)
}

/**
 * The page round one place under a blur of [sigma] pixels: the mean of a square that spreads as far as the blur does,
 * with a share of [beyond] of the app's background in the wide copy of [ground]'s glass. The detail it adds to that is of the page alone.
 */
private fun GlassPagePixels.mean(x: Int, y: Int, sigma: Float, picture: Int, ground: GlassInkGround, beyond: Float): Color {
    // A box of half-width r spreads by r / sqrt(3).
    val r = (sigma * 1.732f).roundToInt()
    // A few hundred pixels are enough for a mean.
    val every = r / 10 + 1
    var red = 0; var green = 0; var blue = 0; var n = 0
    for (j in maxOf(y - r, 0)..minOf(y + r, height - 1) step every) for (i in maxOf(x - r, 0)..minOf(x + r, width - 1) step every) {
        val c = argb[(picture * height + j) * width + i]
        red += c shr 16 and 255; green += c shr 8 and 255; blue += c and 255; n++
    }
    val whole = n * 255f
    val style = ground.style
    val detailed = style.profile != GlassProfile.Legacy && style.hasWideKernel
    val share = if (detailed) style.fineShare.coerceIn(0f, 1f) else 0f
    val lift = if (detailed) style.detailLift.coerceIn(-1f, 1f) else 0f
    // The shader's own: wide + detail * share + abs(detail) * lift.
    fun mixed(sum: Int, other: Float): Float {
        val shift = (other - sum / whole) * beyond
        return (sum / whole + shift * (1f - share) + abs(shift) * lift).coerceIn(0f, 1f)
    }
    val background = ground.state.background
    return Color(mixed(red, background.red), mixed(green, background.green), mixed(blue, background.blue))
}
