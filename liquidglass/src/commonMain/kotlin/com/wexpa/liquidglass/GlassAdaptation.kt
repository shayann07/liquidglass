package com.wexpa.liquidglass

/**
 * How opaque a glass element's drop shadow should be over the given backdrop.
 *
 * Apple: as content scrolls under a glass element its shadows become more prominent. The
 * direction is theirs, the numbers are ours — a solid light ground needs almost no shadow to
 * separate the element from it, and text underneath needs noticeably more or the element stops
 * reading as a separate layer.
 *
 * [contrast] is the same local-contrast signal the shader derives for free; pass 0 if the app
 * has no better estimate and the shadow simply sits at its floor.
 */
fun glassShadowAlpha(contrast: Float): Float = 0.14f + 0.16f * contrast.coerceIn(0f, 1f)
