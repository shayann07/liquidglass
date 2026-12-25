package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/*
 * Increase Contrast: which solid an element turns into.
 *
 * Apple's guidance is that the material goes predominantly black or white with a contrasting border. The colour is
 * decided here, once per element, and never from the page: the content on the glass had its colour chosen for the
 * theme, and no shader behind that content can change it. All numbers are authored.
 */

/** The share of the glass the solid covers at full Increase Contrast; the rest is the glass, 12 of 255 levels at most. */
internal const val GlassContrastCover = 0.95f

/** The light and the dark solid, as grey levels: off pure black and white, so the border still separates. */
private const val LightSolid = 0.97f
private const val DarkSolid = 0.02f

/** From this opacity a tint, not the page, sets the tone of the glass: the solid is the tint itself. */
private const val StrongTint = 0.6f

/** The same for a tint with a hue, which is there to carry meaning. Below it the hue washes the theme's solid. */
private const val StrongHue = 0.35f

/** The channel spread, 0 to 1, from which a tint has a hue; the neutral materials' own tints have none. */
private const val HueSpread = 0.1f

/** WCAG AA's 4.5:1 for body text, and a tenth for 8-bit rounding. */
private const val ReadableRatio = 4.6f

/** The most a tint covers of the page in the material shader. */
private const val TintCap = 0.95f

/**
 * How far the glass left under the solid can stray from its tint toward the content's colour, by its own detail and
 * colour gain: 0.11 to 0.15 of full scale in renders of iOS's dark blue over the striped and photographic test pages.
 */
private const val GlassStray = 0.15f

/**
 * The side of a tab bar made for one appearance, true for dark, or null when its tint is too thin to say. A bar's
 * style and its item colours are chosen together, so it keeps its side under a theme of the other appearance.
 */
internal fun glassBarContrastSide(bar: GlassStyle): Boolean? =
    if (bar.tint.alpha < StrongHue) null else bar.tint.luma < 0.5f

/**
 * `uContrastSolid`: the solid's colour, and the share of the glass it covers.
 *
 * - Tinted glass keeps its tint, opaque, moved toward black or white only as far as content on it needs.
 * - Glass made dark whatever the theme (dark in-app glass used on its own, a Control Center tile, the dock) goes dark.
 * - Everything else follows the theme it is composed in ([themeDark]). A light tint does not decide: one light style is often shared by both themes,
 *   with white content in the dark one.
 * - Glass that inverted with its page ([flip]) inverted its content as well, so its solid inverts too.
 *
 * [lens] is glass that is looked through (a magnifier, a switch's knob, a tab bar's selector). It is covered by nothing
 * and takes the border alone; a selector lies on a bar that is already solid.
 */
internal fun glassContrastSolid(style: GlassStyle, contrast: Float, themeDark: Boolean, flip: Float = 0f, lens: Boolean = false, side: Boolean? = null): FloatArray {
    val amount = contrast.coerceIn(0f, 1f)
    if (amount == 0f) return NoContrastSolid
    // Eased out, so half the setting already carries small text over any page.
    val cover = GlassContrastCover * amount * (2f - amount)
    val dark = side ?: (themeDark || style.isDarkGlass)
    val solid = solidOf(style.tint, style.tintLift, dark, cover)
    val f = flip.coerceIn(0f, 1f)
    if (f > 0f) {
        val t = style.tint
        val inverted = solidOf(Color(1f - t.red, 1f - t.green, 1f - t.blue, t.alpha), style.tintLift, !dark, cover)
        for (i in solid.indices) solid[i] += (inverted[i] - solid[i]) * f
    }
    return floatArrayOf(solid[0], solid[1], solid[2], if (lens) 0f else cover)
}

private val NoContrastSolid = FloatArray(4)

private val Color.luma: Float get() = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** A dark tint that is either strong or paired with the lift every dark material here has over black. */
private val GlassStyle.isDarkGlass: Boolean
    get() = tint.luma < 0.5f && tint.alpha > 0.05f && (tint.alpha >= StrongHue || tintLift >= 0.05f)

private fun solidOf(tint: Color, lift: Float, dark: Boolean, cover: Float): FloatArray {
    val hue = maxOf(tint.red, tint.green, tint.blue) - minOf(tint.red, tint.green, tint.blue) >= HueSpread
    if (tint.alpha >= if (hue) StrongHue else StrongTint) return readableTint(tint, lift, cover)
    val base = if (dark) DarkSolid else LightSolid
    val wash = if (hue) tint.alpha else 0f
    return floatArrayOf(base + (tint.red - base) * wash, base + (tint.green - base) * wash, base + (tint.blue - base) * wash)
}

/**
 * [tint] opaque, moved toward black or white by the least that gives content on it 4.5:1 over the worst page.
 * The content is taken to be white where white reaches 3:1 on the tint, as labels on saturated buttons are, and black
 * otherwise: the glass is not told its content's colour.
 */
private fun readableTint(tint: Color, lift: Float, cover: Float): FloatArray {
    val whiteContent = 1.05f / (tint.copy(alpha = 1f).luminance() + 0.05f) >= 3f
    val toward = if (whiteContent) 0f else 1f
    // What still shows through the solid, at worst: the tinted glass over a page of the content's own colour.
    val page = if (whiteContent) 1f else 0f
    val strength = tint.alpha.coerceAtMost(TintCap)
    // A lift only ever lightens, so it is counted where that takes contrast away.
    val stray = if (whiteContent) GlassStray + lift.coerceAtLeast(0f) else -GlassStray
    fun under(v: Float) = (page + (v - page) * strength + stray).coerceIn(0f, 1f)
    fun mixed(v: Float, k: Float) = (v + (toward - v) * k).coerceIn(DarkSolid, LightSolid)
    fun shown(v: Float, k: Float) = mixed(v, k) * cover + under(v) * (1f - cover)
    fun readable(k: Float): Boolean {
        val l = Color(shown(tint.red, k), shown(tint.green, k), shown(tint.blue, k)).luminance() + 0.05f
        return (if (whiteContent) 1.05f / l else l / 0.05f) >= ReadableRatio
    }
    var k = 0f
    if (!readable(0f)) {
        var low = 0f
        k = 1f
        repeat(8) { val m = (low + k) / 2f; if (readable(m)) k = m else low = m }
    }
    return floatArrayOf(mixed(tint.red, k), mixed(tint.green, k), mixed(tint.blue, k))
}
