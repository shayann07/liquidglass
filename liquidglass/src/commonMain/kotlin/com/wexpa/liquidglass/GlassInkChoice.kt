package com.wexpa.liquidglass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs
import kotlin.math.hypot

/** The darkest and the brightest the glass is under its content, as relative luminance: the 10th and the 90th percentile. */
@Immutable
internal data class GlassInkLevels(val low: Float, val high: Float) {
    /** The contrast white, or black, has on the worse of the two: the most any ink of that side can have. */
    fun reach(white: Boolean): Float = if (white) 1.05f / (high + .05f) else (low + .05f) / .05f
}

/**
 * Whether the content on a piece of glass is light or dark: at first as the theme has it, or as [light] says, and then whichever can be read.
 * With [keeps] the first sample needs as good a reason as every later one to leave that side. Pure: the same levels at the same times
 * give the same answers. Every threshold is authored.
 */
internal class GlassInkChoice(val themeDark: Boolean, light: Boolean = themeDark, private val keeps: Boolean = false) {
    /** Light content. */
    var white = light
        private set
    /** What colours of either side are moved for ([onGlass]): the contrast black and white have here. */
    val blackReach: Float get() = black.value
    val whiteReach: Float get() = pale.value
    private val black = Held()
    private val pale = Held()
    private var changedAt = Never
    private var wanted = 0
    private var judged = false

    /** Whether the last sample asked for a change that needs another one like it. */
    val undecided: Boolean get() = wanted > 0 || black.undecided || pale.undecided

    /** Feeds one sample taken at [now], in milliseconds; returns [white]. The first one decides at once. */
    fun judge(levels: GlassInkLevels, now: Long): Boolean {
        val mine = levels.reach(white)
        val wants = mine < Readable && levels.reach(!white) > mine * (if (judged || keeps) Margin else 1f)
        wanted = if (wants) wanted + 1 else 0
        if (wants && (!judged || wanted >= Samples && (changedAt == Never || now - changedAt >= HoldMillis))) {
            white = !white
            if (judged) changedAt = now
            wanted = 0
        }
        judged = true
        black.take(levels.reach(white = false))
        pale.take(levels.reach(white = true))
        return white
    }

    /** Follows a worse contrast at once and a better one only when it is [Margin] better in [Samples] in a row, so that an accent rests. */
    private class Held {
        var value = 0f
            private set
        private var better = 0
        val undecided: Boolean get() = better > 0

        fun take(next: Float) {
            better = if (next >= value * Margin) better + 1 else 0
            if (value == 0f || next < value * Noise || better >= Samples) { value = next; better = 0 }
        }
    }

    companion object {
        /** WCAG AA for body text. */
        const val Readable = 4.5f
        /** What a [GlassForeground]'s text is brought to: the glass's tone is a prediction, up to a twentieth of the ratio too good at the worst pixel. */
        const val Aimed = 4.6f
        /** WCAG AA for icons and other graphics. */
        const val ReadableIcon = 3f
        /** How much better the other ink must be once there is one. Asking 4.5 of both leaves a band two grey levels wide, too narrow to stop flicker. */
        const val Margin = 1.15f
        const val Samples = 2
        const val HoldMillis = 600L
        /** A contrast this little worse is the same. */
        private const val Noise = .99f
        private const val Never = Long.MIN_VALUE
    }
}

/** From this Oklab chroma a colour begins to be an accent, and from the next one it is one: between them it is some of both. Authored. */
private const val GreyChroma = .02f
private const val AccentChroma = .06f

/**
 * This colour as light ([white]) or dark content on glass where white, or black, has a contrast of [reach], which is asked for
 * only where the colour can still move. Its hue and alpha stay, so see-through text stays faint.
 *
 * A grey is first turned round where it is of the other side: black for white. Then any colour moves towards white or black by
 * as little as brings it to [ratio], all the way where even that is not enough. A grey fades there. An accent changes only its
 * lightness and stays as colourful as a screen can show it there, or a dark purple would turn grey.
 */
internal fun Color.onGlass(white: Boolean, ratio: Float, reach: () -> Float): Color {
    val lab = convert(ColorSpaces.Oklab)
    val accent = ((hypot(lab.green, lab.blue) - GreyChroma) / (AccentChroma - GreyChroma)).coerceIn(0f, 1f)
    val grey = if (accent == 1f || (lab.red >= .5f) == white) this
        else Color(.5f + abs(lab.red - .5f) * (if (white) 1f else -1f), lab.green, lab.blue, alpha, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
    if (accent == 0f) return if (grey.isTheEndOf(white)) grey else grey.movedTo(white, reach(), ratio)
    val moved = movedTo(white, reach(), ratio, colourful = true)
    return if (accent == 1f) moved else lerp(grey.movedTo(white, reach(), ratio), moved, accent)
}

private fun Color.isTheEndOf(white: Boolean) = luminance().let { if (white) it > .999f else it < .001f }

private fun Color.movedTo(white: Boolean, reach: Float, ratio: Float, colourful: Boolean = false): Color {
    // 1.05 / (level + .05) is the reach of white and (level + .05) / .05 that of black.
    fun reads(c: Color) = if (white) (c.luminance() + .05f) * reach >= ratio * 1.05f else (c.luminance() + .05f) * ratio <= reach * .05f
    if (reads(this)) return this
    val end = (if (white) Color.White else Color.Black).copy(alpha = alpha)
    if (!reads(end)) return end
    val lab = convert(ColorSpaces.Oklab)
    // Compose mixes in Oklab, where the straight way to white or black keeps the hue.
    fun at(way: Float) = if (!colourful) lerp(this, end, way) else shown(lab.red + ((if (white) 1f else 0f) - lab.red) * way, lab.green, lab.blue, alpha)
    var short = 0f
    var enough = 1f
    repeat(10) { val half = (short + enough) / 2f; if (reads(at(half))) enough = half else short = half }
    return at(enough)
}

/** The Oklab colour of lightness [l] with the hue of [a] and [b], and as much of their chroma as sRGB has there. */
private fun shown(l: Float, a: Float, b: Float, alpha: Float): Color {
    var red = 0f; var green = 0f; var blue = 0f
    /** Whether [share] of the chroma fits. Björn Ottosson's Oklab to linear sRGB. */
    fun fits(share: Float): Boolean {
        val x = l + share * (.3963377774f * a + .2158037573f * b)
        val y = l - share * (.1055613458f * a + .0638541728f * b)
        val z = l - share * (.0894841775f * a + 1.2914855480f * b)
        val p = x * x * x; val q = y * y * y; val r = z * z * z
        red = 4.0767416621f * p - 3.3077115913f * q + .2309699292f * r
        green = -1.2684380046f * p + 2.6097574011f * q - .3413193965f * r
        blue = -.0041960863f * p - .7034186147f * q + 1.7076147010f * r
        return minOf(red, green, blue) >= -Rounding && maxOf(red, green, blue) <= 1f + Rounding
    }
    if (!fits(1f)) {
        var most = 0f
        var over = 1f
        repeat(12) { val half = (most + over) / 2f; if (fits(half)) most = half else over = half }
        fits(most)
    }
    return Color(red.coerceIn(0f, 1f), green.coerceIn(0f, 1f), blue.coerceIn(0f, 1f), alpha, ColorSpaces.LinearSrgb).convert(ColorSpaces.Srgb)
}

/** A linear colour this far out of range is still shown as it is. */
private const val Rounding = 1e-4f
