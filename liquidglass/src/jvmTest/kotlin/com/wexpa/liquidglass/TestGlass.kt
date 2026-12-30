package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Glass the tests share. None of it is a preset of the library; an app can write each of them. */
internal object TestGlass {
    /** What [Glass.Regular] draws at a place of iOS's Tint Amount slider: 0 clear, 50 regular, 100 tinted. */
    fun inApp(dark: Boolean, tintAmount: Float = GlassMaterial.DEFAULT_TINT_AMOUNT): GlassStyle = GlassStyle.atTint(GlassSurface.Control, dark, tintAmount)

    // Three looks of version 0.1, on the model that is still there for apps ([GlassProfile.Legacy]). The migration guide gives their numbers.

    val clear = GlassStyle(
        profile = GlassProfile.Legacy, blurRadius = 4.dp, refractionBand = 28.dp, refractionDepth = 16.dp, dispersion = 0.030f, mirror = 0.22f, bevel = 4.dp,
        tint = Color.White.copy(alpha = 0.04f), adaptivity = 0f, legibility = 0f, specular = 0.70f, fresnel = 0.14f, innerShadow = 0.05f,
        invertsWithBackdrop = false, dimmingLayer = 0.35f,
    )

    val thick = GlassStyle(
        profile = GlassProfile.Legacy, blurRadius = 16.dp, refractionBand = 22.dp, refractionDepth = 12.dp, dispersion = 0.015f, mirror = 0.14f, bevel = 5.dp,
        tint = Color.White.copy(alpha = 0.13f), adaptivity = 0.80f, legibility = 0.5f, specular = 0.45f, specularPower = 7f, fresnel = 0.08f, innerShadow = 0.10f,
        invertsWithBackdrop = false,
    )

    val chrome = GlassStyle(
        profile = GlassProfile.Legacy, blurRadius = 0.dp, backdropBlur = 14.dp, refractionBand = 14.dp, refractionDepth = 9.dp, dispersion = 0.010f, mirror = 0.08f,
        bevel = 3.dp, tint = Color.White.copy(alpha = 0.11f), adaptivity = 0.90f, legibility = 0.9f, specular = 0.50f, fresnel = 0.08f, innerShadow = 0.06f,
    )
}

/** Tab bars for the selectors that [GlassTabBarStyle.Calm] does not have and an app's own style can. */
internal object TestBars {
    private fun bar(dark: Boolean, tintLift: Float, edgeFold: Float) = GlassStyle(
        tint = if (dark) Color.Black.copy(alpha = 0.408f) else Color.White.copy(alpha = 0.579f), tintLift = tintLift, edgeFold = edgeFold,
        fineShare = GlassMaterial.fineShare(), blurRadius = GlassMaterial.fineKernel() / 0.6f,
        bevel = 1.33.dp, bevelPeak = 0.25f, specular = 0.25f, counterLight = 1f, edgeLight = 0f, highlightChroma = 0f, fresnel = 0f, innerShadow = 0f,
        contactShadow = 0f, invertsWithBackdrop = false,
    )

    /** A scaled capsule for a selector ([GlassTabBarStyle.selector] null), on the measured material. */
    fun capsule(dark: Boolean = true) = GlassTabBarStyle(
        bar = bar(dark, tintLift = if (dark) 35f / 255f else 0f, edgeFold = 0f),
        pill = GlassStyle(
            profile = GlassProfile.Held, tint = Color.Black.copy(alpha = 0.143f), tintLift = -17.4f / 255f, blurRadius = 0.dp, wideKernel = 0.dp, fineShare = 1f,
            dispersion = 0f, bevel = 0.dp, specular = 0f, edgeLight = 0f, fresnel = 0f, innerShadow = 0f, contactShadow = 0f, invertsWithBackdrop = false,
        ),
        lens = GlassStyle(
            profile = GlassProfile.Held, heldLens = 1f, rawShare = 0.11f, blurRadius = 1.5.dp, wideKernel = 0.dp, fineShare = 1f, dispersion = 0.006f,
            tint = Color.White.copy(alpha = 0.01f), bevel = 2.dp, specular = 0.30f, specularPower = 1f, counterLight = 1f, edgeLight = 0f, edgeShadow = 0.12f,
            fresnel = 0f, innerShadow = 0f, contactShadow = 0f, invertsWithBackdrop = false,
        ),
        pillInset = 4.dp, pillWidth = 84.dp, lensOverflow = 5.dp, lensExtraWidth = 21.dp, heldScale = 1.05f, heldLift = 16f / 255f, selectedScale = 1.18f,
    )

    /** [GlassTabBarStyle.Calm], in light with WhatsApp's resting pill: 19/255 below the bar (iOS 236 over its white page, IMG_7048 108-140 s). */
    fun darkerPill(dark: Boolean) = GlassTabBarStyle.Calm(dark).let { calm -> if (dark) calm else calm.copy(pill = calm.pill.copy(tintLift = -19f / 255f)) }

    /** The V3 deforming body, with a selector whose response is not Calm's. */
    fun v3(dark: Boolean = true) = GlassTabBarStyle(
        bar = bar(dark, tintLift = if (dark) 32f / 255f else 0f, edgeFold = 0.8f),
        pill = GlassStyle(
            profile = GlassProfile.Held, tint = Color.Black.copy(alpha = 0.5f), tintLift = -10f / 255f, blurRadius = 0.dp, wideKernel = 0.dp, fineShare = 1f,
            legibility = 0f, dispersion = 0f, inkDispersion = 0f, edgeFold = 0.8f, bevel = 0.dp, specular = 0f, edgeLight = 0f, fresnel = 0f, innerShadow = 0f,
            contactShadow = 0f, invertsWithBackdrop = false,
        ),
        lens = GlassStyle(
            profile = GlassProfile.Held, heldLens = 1f, heldMagnification = 0.12f, heldGlow = 0.4f, heldEdgeRecovery = 1.dp, rawShare = 0.01f,
            tint = Color.White.copy(alpha = 0f), blurRadius = 0.5.dp, wideKernel = 0.dp, fineShare = 1f, legibility = 0f,
            dispersion = 0.05f, inkDispersion = 0.03f, edgeFold = 0.8f, bevel = 2.dp, specular = 0.49f, specularPower = 1f, counterLight = 1f, edgeLight = 0f,
            edgeShadow = 0.12f, fresnel = 0f, innerShadow = 0f, contactShadow = 0f, invertsWithBackdrop = false,
        ),
        pillInset = 4.dp, pillWidth = 84.dp, lensOverflow = 5.dp, lensExtraWidth = 21.dp, heldScale = 1.05f, heldLift = if (dark) 12f / 255f else 16f / 255f,
        lensInteraction = GlassInteraction(pressScale = 1f, illumination = 0.15f, gel = false), selector = GlassSelectorSpec(),
    )
}
