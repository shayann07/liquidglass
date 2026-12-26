package com.wexpa.liquidglass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces

/** The darkest and the brightest the glass is under its content, as relative luminance: the 10th and the 90th percentile. */
@Immutable
internal data class GlassInkLevels(val low: Float, val high: Float)

/**
 * Whether the content on a piece of glass keeps the theme's ink (white in a dark theme, black in a light one) or takes the
 * other. Pure: the same levels at the same times give the same answers. Every threshold is authored.
 */
internal class GlassInkChoice(val themeDark: Boolean) {
    /** True for the ink of the other theme. */
    var other = false
        private set
    private var changedAt = Long.MIN_VALUE
    private var wanted = 0
    private var judged = false

    /** Feeds one sample taken at [now], in milliseconds; returns [other]. The first one decides at once. */
    fun judge(levels: GlassInkLevels, now: Long): Boolean {
        val white = themeDark != other
        val mine = worst(levels, white)
        val wants = mine < Readable && worst(levels, !white) >= mine * Margin
        wanted = if (wants) wanted + 1 else 0
        val first = !judged
        judged = true
        if (wants && (first || wanted >= Samples && (changedAt == Long.MIN_VALUE || now - changedAt >= HoldMillis))) {
            other = !other
            if (!first) changedAt = now
            wanted = 0
        }
        return other
    }

    companion object {
        /** WCAG AA for body text. */
        const val Readable = 4.5f
        /** How much better the other ink must be. Asking 4.5 of both leaves a band two grey levels wide, too narrow to stop flicker. */
        const val Margin = 1.15f
        const val Samples = 2
        const val HoldMillis = 600L

        /** The lower contrast of white, or black, ink over the two [levels]. */
        fun worst(levels: GlassInkLevels, white: Boolean): Float =
            if (white) 1.05f / (levels.high + .05f) else (levels.low + .05f) / .05f
    }
}

/** This colour with its lightness turned round and its hue kept: white for black, a pale grey for a dark one. */
internal fun Color.mirrored(): Color {
    val lab = convert(ColorSpaces.Oklab)
    return Color(1f - lab.red, lab.green, lab.blue, alpha, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
}
