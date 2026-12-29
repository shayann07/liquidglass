package com.wexpa.liquidglass

import kotlin.math.pow

/** Fade only the inset pigment during coupled travel; held band/rim geometry is independent. */
internal fun glassTransitStyle(style: GlassStyle, appearance: Float, fade: Float): GlassStyle {
    val raw = (appearance * fade).coerceIn(0f, .95f)
    if (raw == 0f) return style
    // #111: hold a fuller pigment-recovery tail below 0.45 (docs1 1.20 s: transit 0.044, median 18 vs 14)
    // while leaving raw >= 0.45 unchanged so ios27N nprof plateau ends stay exact. Authored.
    val amount = if (raw < 0.45f) {
        val u = raw / 0.45f
        (raw + 0.45f * (u.pow(0.38f) - u) * (1f - u)).coerceIn(0f, .95f)
    } else raw
    return style.copy(tint = style.tint.copy(alpha = style.tint.alpha * (1f - amount)),
        tintLift = style.tintLift * (1f - amount))
}
