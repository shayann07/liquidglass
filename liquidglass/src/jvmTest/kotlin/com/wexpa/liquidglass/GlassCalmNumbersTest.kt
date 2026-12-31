package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test

/**
 * The tab bar's style and the segmented control's in numbers. They were built by copies of older presets until 2.0.0, and a test proved that the written-out
 * ones are the same. A change of [GlassTabBarStyle.Calm] is a change of the look: it belongs here too, with its reason.
 */
class GlassCalmNumbersTest {
    /** What [Glass.clarity] changes on the bar. */
    private class Inside(val opacity: Float, val toneCurve: Float, val fineShare: Float, val detailLift: Float)

    private val dark = mapOf(
        -1f to Inside(0.703f, 49.8f / 255f, 0f, -0f), 0f to Inside(0.3985f, 101.01f / 255f, 0.277f, -0.22f),
        // Halfway between the regular numbers and the clear ones.
        0.5f to Inside(0.39975f, 0.3972745f, 0.47f, -0.278f), 1f to Inside(0.401f, 101.6f / 255f, 0.663f, -0.336f),
    )
    private val light = mapOf(
        -1f to Inside(0.682f, 0f, 0f, 0f), 0f to Inside(0.498f, 0f, 0.273f, 0.22f), 0.5f to Inside(0.44f, 0f, 0.4685f, 0.277f),
        1f to Inside(0.382f, 0f, 0.664f, 0.334f),
    )

    private fun darkBar(inside: Inside) = GlassStyle(
        restMap = GlassRestMap.Measured, capFold = 1f,
        tint = Color.Black.copy(alpha = inside.opacity), tintLift = 31.72f / 255f, toneCurve = inside.toneCurve,
        fineShare = inside.fineShare, detailLift = inside.detailLift, wideKernel = 15.5.dp, blurRadius = (1f / 3f).dp, softDetail = 1f, legibility = 0f,
        bevel = 1.33.dp, bevelPeak = 0.125f, specular = 0.226f, counterLight = 1f, edgeLight = 0f, highlightChroma = 0f, fresnel = 0f, innerShadow = 0f,
        contactShadow = 0f, invertsWithBackdrop = false,
    )

    private fun lightBar(inside: Inside) = GlassStyle(
        restMap = GlassRestMap.Measured, capFold = 1f,
        tint = Color.White.copy(alpha = inside.opacity), tintLift = 5.5f / 255f, toneCurve = inside.toneCurve,
        fineShare = inside.fineShare, detailLift = inside.detailLift, wideKernel = 15.5.dp, blurRadius = (1f / 3f).dp, softDetail = 1f, legibility = 0f,
        bevel = 1.33.dp, bevelPeak = 0f, specular = 0f, counterLight = 1f, edgeLight = 0f, highlightChroma = 0f, fresnel = 0f, innerShadow = 0f,
        outerContour = -0.3f, outerContourFloor = 0.13f, contactShadow = 0.06f, contactShadowBlur = 1.5.dp, contactShadowOffset = 6.5.dp,
        invertsWithBackdrop = false,
    )

    private fun pill(tint: Color, tintLift: Float) = GlassStyle(
        profile = GlassProfile.Held, tint = tint, tintLift = tintLift, blurRadius = 5.dp, softDetail = 1f, wideKernel = 0.dp, fineShare = 1f, legibility = 0f,
        dispersion = 0f, inkDispersion = 0f, edgeFold = 0.8f, bevel = 0.dp, specular = 0f, edgeLight = 0f, fresnel = 0f, innerShadow = 0f,
        contactShadow = 0f, invertsWithBackdrop = false,
    )

    private fun darkLens(tintLift: Float = -3f / 255f, rawShare: Float = 0.5f, rawBlur: Dp = 50.dp) = GlassStyle(
        profile = GlassProfile.Held, heldLens = 1f, heldMagnification = 0.12f, bodyBandScale = 1.1f,
        tint = Color.Transparent, tintLift = tintLift, rawShare = rawShare, rawBlur = rawBlur,
        blurRadius = 0.5.dp, softDetail = 1f, wideKernel = 0.dp, fineShare = 1f, legibility = 0f,
        heldEdgeTone = 92f / 255f, heldGlow = 0.4f, heldGlowReach = 2.dp, heldGlowFloor = 1f, heldEdgeRecovery = 1.dp,
        bevel = 2.dp, specular = 0.08f, specularPower = 1f, counterLight = 1f, edgeLight = 0f, fresnel = 0f, edgeShadow = 0.12f, innerShadow = 0f,
        contactShadow = 0f, dispersion = 0.05f, inkDispersion = 0.03f, edgeFold = 0.8f, invertsWithBackdrop = false,
    )

    private val lightLens = GlassStyle(
        profile = GlassProfile.Held, heldLens = 1f, heldMagnification = 0.12f, bodyBandScale = 1.1f, tint = Color.Transparent,
        blurRadius = 0.5.dp, softDetail = 1f, wideKernel = 0.dp, fineShare = 1f, legibility = 0f,
        heldEdgeTone = 1f, heldGlow = 1.5f, heldGlowReach = 5.dp, heldGlowFloor = 1f, heldEdgeRecovery = 1.dp,
        bevel = 2.dp, specular = 0.08f, specularPower = 1f, counterLight = 1f, edgeLight = 0f, fresnel = 0f, innerShadow = 0f,
        outerContour = -0.27f, outerContourFloor = 0.08f,
        contactShadow = 0.35f, contactShadowInside = 0f, contactShadowBlur = 9.dp, contactShadowOffset = 11.dp,
        dispersion = 0.05f, inkDispersion = 0.03f, edgeFold = 0.8f, invertsWithBackdrop = false,
    )

    @Test fun calmIsTheseNumbers() {
        for (appearance in listOf(true, false)) for ((clarity, inside) in if (appearance) dark else light) assertSameStyle(
            GlassTabBarStyle(
                bar = if (appearance) darkBar(inside) else lightBar(inside),
                pill = if (appearance) pill(Color.Black.copy(alpha = 0.13f), -18f / 255f) else pill(Color.Transparent, -10f / 255f),
                lens = if (appearance) darkLens() else lightLens,
                pillInset = 4.dp, pillWidth = 84.dp, lensOverflow = 5.dp, lensExtraWidth = 21.dp, height = 62.dp,
                lensInteraction = GlassInteraction(pressScale = 1f, illumination = 0.15f, gel = false),
                heldLift = if (appearance) 10f / 255f else 16f / 255f, touchLift = true,
                selector = GlassSelectorSpec(response = GlassResponse.Calm), lensInkAll = true,
                barInteraction = GlassInteraction(
                    pressScale = 1.05f, illumination = 0.35f, pull = true, pullFollow = 0.06f, pullElongation = 0.03f, pullWidthRatio = 1f, pullLimit = 0.5f,
                    response = GlassResponse.Calm, pullShape = GlassPullShape.AreaPreserving, releaseStiffness = 530f, releaseDamping = 0.6f,
                ),
                deformItemsWithBar = true, itemsFollowBarPress = false,
                tapTintFade = 1f, tapSelectedScale = 1.15f, tapOptics = 1f, tapOpticsFold = 1f,
            ),
            GlassTabBarStyle.Calm(appearance, clarity), "dark=$appearance, clarity $clarity",
        )
    }

    private fun plain(color: Color) = GlassStyle(
        profile = GlassProfile.Held, tint = color, blurRadius = 0.dp, wideKernel = 0.dp, fineShare = 1f, dispersion = 0f, bevel = 0.dp, specular = 0f,
        edgeLight = 0f, fresnel = 0f, innerShadow = 0f, contactShadow = 0f, invertsWithBackdrop = false,
    )

    @Test fun segmentedIsTheseNumbers() {
        for (appearance in listOf(true, false)) assertSameStyle(
            GlassTabBarStyle(
                bar = plain(Color(118, 118, 128).copy(alpha = if (appearance) 0.24f else 0.12f)),
                pill = plain(if (appearance) Color(235, 235, 245).copy(alpha = 0.30f) else Color.White),
                // The tab bar's lens without its outline, glow and contour: the held segment's rim is its own (decided 31 December).
                lens = (if (appearance) darkLens(rawShare = 0f, rawBlur = 0.dp) else lightLens).copy(
                    tintLift = if (appearance) 0f else 18f / 255f, liftAdaptivity = if (appearance) 0f else .07f,
                    heldEdgeTone = 0f, heldGlow = 0f, heldEdgeRecovery = 0.dp, specular = 0f, edgeShadow = 0f, outerContour = 0f, outerContourFloor = 0f,
                    contactShadow = .35f, contactShadowInside = 0f,
                ),
                height = 45.dp, contentPadding = 2.dp, pillInset = 2.dp, lensOverflow = 6.5.dp, lensExtraWidth = 25.dp,
                lensInteraction = GlassInteraction(pressScale = 1f, illumination = 0.15f, gel = false), flingVelocity = Dp.Infinity,
                selector = GlassSelectorSpec(response = GlassResponse.Calm), lensInkAll = true,
                tapTintFade = 1f, tapOptics = 1f, tapOpticsFold = 1f,
            ),
            GlassTabBarStyle.Segmented(appearance), "dark=$appearance",
        )
    }
}
