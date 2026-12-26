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
 * Whether the content on a piece of glass is light or dark: at first as the theme has it, and then whichever can be read.
 * Pure: the same levels at the same times give the same answers. Every threshold is authored.
 */
internal class GlassInkChoice(val themeDark: Boolean) {
    /** Light content. */
    var white = themeDark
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
        val wants = mine < Readable && levels.reach(!white) >= mine * Margin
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
        /** WCAG AA for body text; what a [GlassForeground]'s colours are brought to. */
        const val Readable = 4.5f
        /** WCAG AA for icons and other graphics. */
        const val ReadableIcon = 3f
        /** How much better the other ink must be. Asking 4.5 of both leaves a band two grey levels wide, too narrow to stop flicker. */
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
 * as little as brings it to [ratio], all the way where even that is not enough.
 */
internal fun Color.onGlass(white: Boolean, ratio: Float, reach: () -> Float): Color {
    val lab = convert(ColorSpaces.Oklab)
    val accent = ((hypot(lab.green, lab.blue) - GreyChroma) / (AccentChroma - GreyChroma)).coerceIn(0f, 1f)
    val grey = if (accent == 1f || (lab.red >= .5f) == white) this
        else Color(.5f + abs(lab.red - .5f) * (if (white) 1f else -1f), lab.green, lab.blue, alpha, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
    if (accent == 0f) return if (grey.isTheEndOf(white)) grey else grey.movedTo(white, reach(), ratio)
    return lerp(grey.movedTo(white, reach(), ratio), movedTo(white, reach(), ratio), accent)
}

private fun Color.isTheEndOf(white: Boolean) = luminance().let { if (white) it > .999f else it < .001f }

private fun Color.movedTo(white: Boolean, reach: Float, ratio: Float): Color {
    // 1.05 / (level + .05) is the reach of white and (level + .05) / .05 that of black.
    fun reads(c: Color) = if (white) (c.luminance() + .05f) * reach >= ratio * 1.05f else (c.luminance() + .05f) * ratio <= reach * .05f
    if (reads(this)) return this
    // Compose mixes in Oklab, where the straight way to white or black keeps the hue.
    val end = (if (white) Color.White else Color.Black).copy(alpha = alpha)
    if (!reads(end)) return end
    var short = 0f
    var enough = 1f
    repeat(10) { val half = (short + enough) / 2f; if (reads(lerp(this, end, half))) enough = half else short = half }
    return lerp(this, end, enough)
}
