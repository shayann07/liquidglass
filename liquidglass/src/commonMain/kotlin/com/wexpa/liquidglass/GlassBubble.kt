package com.wexpa.liquidglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * What the bubble is made of: a fill at [rest], a [lens] while it is held, and how it passes from one to the other.
 *
 * iOS has one such bubble, in its tab bar, its segmented control, its switch and its slider, and so has this library. What it does
 * to the page, to the glass it lies on and to the ink inside it is decided here and by nothing that uses it. Only [rest], the colour
 * a control gives it while nobody holds it, is a control's own.
 *
 * A [GlassTabBarStyle] is public and may name another lens: the tab bar hands over what its style says ([bubbleMaterial]).
 */
@Immutable
internal data class GlassBubbleMaterial(
    val rest: GlassStyle,
    val lens: GlassStyle,
    /** The laws measured on light glass: a tap clears earlier, and the rim's split was not measured for a still hold. */
    val lightAppearance: Boolean,
    /** Where the light comes from. */
    val lit: GlassLight,
    /** How the lens answers the finger that holds it. */
    val interaction: GlassInteraction,
    /** Whether a touch lifts what the bubble lies on; the clear tap bubble was measured there ([GlassTabBarStyle.touchLift]). */
    val touchLift: Boolean,
    val selectedScale: Float,
    val tapTintFade: Float,
    val tapSelectedScale: Float,
    val tapOptics: Float,
    val tapOpticsFold: Float,
    val tapTransitFold: Float,
    /** Whether its shadow is the one measured under the light lens ([glassBubbleShadow]) and not a rounded rectangle's. */
    val ringShadow: Boolean = false,
    /** The rim of a bubble on a control; null is the tab bar's lens. */
    val rim: GlassLensRim? = null,
) {
    /** Whether it is a plain colour at rest, and is drawn as one: no picture of what lies under it has to be made for it. */
    val restsPlain: Boolean by lazy(LazyThreadSafetyMode.NONE) { rest.flatColor != null }

    companion object {
        /** The bubble with a control's [color] at rest. It keeps that colour where nothing can refract. */
        fun of(dark: Boolean, color: Color): GlassBubbleMaterial {
            val own = if (dark) OwnDark else OwnLight
            return own.copy(rest = flatFill(color).copy(fallbackSurface = color), lens = own.lens.onAControl(dark, lifts = true).copy(fallbackSurface = color),
                ringShadow = true, rim = if (dark) GlassLensRim.KnobDark else GlassLensRim.KnobLight)
        }

        // The numbers are written once, in the tab bar's style, where they were measured.
        private val OwnDark by lazy { GlassTabBarStyle.Calm(dark = true).bubbleMaterial() }
        private val OwnLight by lazy { GlassTabBarStyle.Calm(dark = false).bubbleMaterial() }
    }
}

/**
 * How strongly a bubble on a control is shaded and lit at its rim. The widths and the bend are one for all of them and are written in the
 * panel shader (`uHeldFree`). FITTED to lossless stills of held controls in iOS 27.4's Settings (30 December), both appearances: a segment's shade takes
 * 13 of 238 levels in light and 3 to 4 of 61 in the dark, a switch's 17 of 203 and 25 of 116; the shadow under them takes 12 of 242 and 2 of 28, 18 of 255 and 9 of 44.
 */
@Immutable
internal data class GlassLensRim(
    /** The darkest share its shadow takes from what is seen through its upper half. */
    val shade: Float,
    /** The light of the line along its top and bottom. */
    val crown: Float,
    /** The share the line at its ends takes away. */
    val side: Float,
    /** How strong the shadow under it is, as a gain of [glassBubbleShadow]'s ring. */
    val drop: Float,
) {
    companion object {
        /** A switch's and a slider's. */
        val KnobDark = GlassLensRim(shade = .21f, crown = .215f, side = .72f, drop = 8f)
        val KnobLight = GlassLensRim(shade = .084f, crown = .215f, side = .36f, drop = 2.9f)
        /** A segment's: larger, and its shadow is fainter. */
        val SegmentDark = GlassLensRim(shade = .065f, crown = .215f, side = .72f, drop = 2.5f)
        val SegmentLight = GlassLensRim(shade = .055f, crown = .215f, side = .36f, drop = 1.9f)
    }
}

/**
 * What a control decides about how the bubble moves on it. Everything else in its motion is the bubble's own ([GlassPoseSpec.Calm]).
 *
 * The [held] size is given and not derived: measured on iOS 27, the bubble stands 5.2 to 6.5 pt over what it lies on, and is 5 to 11 %
 * wider on a segmented control and a switch than the tab bar's own law makes it from their resting sizes.
 */
@Immutable
internal data class GlassBubbleTravel(
    /** The height of the track it lies on. */
    val track: Dp,
    val rest: DpSize,
    val held: DpSize,
    /** How far a finger pulls it past its last place. */
    val give: Dp,
    /** Whether it grows about the finger, above or below the track's middle, as in the tab bar. False keeps it on the middle. */
    val across: Boolean = false,
    /** How long after the press a hold brings the bubble up, in seconds; see [GlassHoldWaitSeconds], a switch's and a segment's. */
    val wait: Float = GlassHoldWaitSeconds,
)

/*
 * When a finger that stays brings the bubble up, counted from the press the control is told of. MEASURED on iOS 27.4, on pages that scroll (31 December
 * 2026): a switch's bubble about 195 ms after the touch, a slider's after 25 to 50 (also on a page that does not scroll). A segment was not measured and takes
 * the switch's wait. INFERRED from how iOS's scroll views hold touches back, not measured: a switch that does not scroll comes up sooner on iOS; here it
 * waits the same, for there is no reliable way to ask whether a control scrolls.
 *
 * A slider does not wait at all. Its bubble takes two frames to start (the press is heard of, then the first frame of its loop) and a third to be seen: 48 ms
 * at 60 frames a second. iOS's first change is 40 to 49 ms after the touch (the same day's pictures read again). The 30 ms it waited until 31 December made
 * ours the fifth frame. Not 0, which the controller takes for "no wait of its own".
 */
internal const val GlassHoldWaitSeconds = .175f
internal const val GlassSliderWaitSeconds = .001f

/**
 * The bubble's motion with a control's [travel]; null is the tab bar's, where it was measured.
 *
 * iOS has one bubble and two ways for it to come up, by its size. A small one passes its held size and comes back, and let go it passes its
 * resting size too; a large one does neither. Measured at 60 frames a second or by single pictures on iOS 27 (30 December), as damped springs:
 *
 * | held height | comes up | goes down |
 * | :-- | :-- | :-- |
 * | switch, 38 dp | 26.9/s, .56 | 14.2/s, .67 |
 * | slider, 38 dp | 23.9/s, .58 | 10.6/s, .69 |
 * | segment, 57 dp | 25.1/s, 1.00 | 20/s, 1 |
 * | tab bar, 73 dp | 28.5/s, 1.19 | 28.2/s, .96 |
 *
 * A small one comes up at the mean of the first two and goes down as the switch, filmed at 60 frames a second: the slider's, from single pictures, would have
 * begun 50 ms before the finger left, and fits the switch's from the lift on. A large one is the segment both ways. Between 38 and 57 dp nothing was measured, and what lies
 * there is taken from both. The segment's fall is read at 20 to 25/s, and the one of its rise serves for both. The trip is one for all, from 22 to 240 dp
 * long: 17.4/s at .92. A tap's bubble starts down with .08 (switch) or .18 (segment) of the way left, both fitted.
 */
internal fun glassBubbleSpec(travel: GlassBubbleTravel?): GlassPoseSpec {
    val own = GlassPoseSpec.Calm
    if (travel == null) return own
    val rest = travel.rest
    val held = travel.held
    // A held bubble keeps the straight run it has at rest and grows in radius. What that leaves short of its width goes to the run.
    val run = (held.width - held.height) / 2 - (rest.width - rest.height) / 2
    val large = ((held.height - 38.4.dp) / (57.dp - 38.4.dp)).coerceIn(0f, 1f)
    return own.copy(
        heldHeightRatio = held.height / travel.track,
        heldSpineGrow = run / travel.track,
        endTravelCapRatio = travel.give / travel.track,
        // The wall is behind the give: a bubble at its last place already stands past the track by half of what it grew.
        heldEndWallReach = max(own.heldEndWallReach, ((held.width - rest.width) / 2 + travel.give) / travel.track),
        graspFollowAcross = if (travel.across) 1f else 0f,
        hoverScale = 1f,
        restsBare = true,
        liftOmega = 25.4f + (25.1f - 25.4f) * large, liftZeta = .57f + .43f * large,
        dropOmega = 14.2f + (25.1f - 14.2f) * large, dropZeta = .67f + .33f * large,
        liftLanding = .08f + .10f * large,
        // A tap's bubble comes up as it sets off, within a frame of it (five filmed taps of the switch, the finger down for 60 ms). A hold waits:
        selectedPressSeconds = travel.wait,
        centreOmega = 17.4f, centreZeta = .92f,
        // The lift is all that a tap or a landing does to it. What the tab bar's pill does on its way was measured there and stays there.
        tapAreaGain = 0f, tapElongationSlots = 0f, tapRecoilArea = false, tapRecoilGain = 0f,
        releaseTravel = false, releaseImpactGain = 0f, releaseTrailingEdge = false, releaseEdgeAnchor = false,
        releaseSquash = 0f, releaseSquashHeld = 0f, releaseSquashMiddle = 0f,
    )
}

/**
 * This lens on a control's own track. Its rim is [GlassLensRim]'s, so the tab bar's outline, glow and contour are off. On a tab bar it also shows some of the page behind the bar's glass, blurred far ([GlassStyle.rawShare]); a control lies on
 * a card, a sheet or the page itself, and what is behind those is not to be seen in it. Measured in the dark on iOS 27.4's Settings (30 December, lossless
 * stills of held controls): a segment's lens leaves the track under it at its 61 levels; a switch's makes a card of 44 levels 21 lighter, a track of
 * 101 by 15 and a green one by 9 ([lifts]). In light it lifts a blue line by 9, a green track by 8, a grey one by 6 and a pale one by 2, on every control.
 */
internal fun GlassStyle.onAControl(dark: Boolean, lifts: Boolean): GlassStyle = copy(
    rawShare = 0f, rawBlur = 0.dp,
    tintLift = if (!dark) 18f / 255f else if (lifts) 26f / 255f else 0f, liftAdaptivity = if (!dark) .07f else if (lifts) .11f else 0f,
    heldEdgeTone = 0f, heldGlow = 0f, heldEdgeRecovery = 0.dp, specular = 0f, edgeShadow = 0f, outerContour = 0f, outerContourFloor = 0f,
    contactShadow = .35f, contactShadowInside = 0f,
)

/** The bubble's body and its motion, kept for as long as [key] is the same. */
@Composable
internal fun rememberGlassBubbleHandle(key: Any?, travel: GlassBubbleTravel? = null): GlassPoseHandle =
    remember(key, travel) { GlassPoseHandle(GlassPoseController(glassBubbleSpec(travel))) }

/**
 * The bubble's glass for a formation and tap transit appearance. Optics may form further
 * than geometry: a moving resting selector shows the lens's refraction and rim at its resting
 * size ([GlassTabBarStyle.tapOptics]) while its pigment fades ([GlassTabBarStyle.tapTintFade]).
 */
@OptIn(LiquidGlassDiagnosticApi::class)
internal fun GlassBubbleMaterial.at(formation: Float, transitAppearance: Float,
                                    heldTravel: Float = 0f,
                                    /** The held lens's own travel, without the tap's speed signal folded into [heldTravel] (#121). */
                                    heldLensTravel: Float = heldTravel,
                                    /** [GlassPoseController.tapFormed]: this tap formed the selector past half (#70). */
                                    formedTap: Boolean = false,
                                    /** [GlassPoseController.holdFormed]: a hold formed the lens past half and has not let go (#103). */
                                    formedHold: Boolean = false,
                                    /** [GlassPoseController.holdReleasing]: a formed hold is releasing back to rest (#103). */
                                    holdReleasing: Boolean = false,
                                    /** [GlassPoseController.holdLook]: the fill's formation, letting a released hold drain slower (#103). */
                                    holdLook: Float = formation,
                                    /** [GlassPoseController.holdRim]: the rim's faster release decay (64/s measured on iOS, #103). */
                                    holdRim: Float = formation,
                                    /** [GlassPoseController.holdFringe]: a still dark hold's own rim split (#107). */
                                    holdFringe: Float = 0f): GlassStyle {
    val pigment = glassTransitStyle(lerpGlassStyle(rest, this.lens, max(formation, holdLook)), transitAppearance, tapTintFade)
    if (tapOptics <= 0f) return pigment
    // Optics follow the transit appearance; tint keeps its own measured fade and recovery, so
    // adding refraction does not delay the pigment's return after landing.
    val opticalLift = max(formation, transitAppearance * tapOptics).coerceIn(0f, 1f)
    val material = lerpGlassStyle(rest, this.lens, opticalLift).copy(tint = pigment.tint, tintLift = pigment.tintLift)
    // A moving, unheld selector folds its band (see [GlassBubbleMaterial.fold]) instead of the held map.
    // The rim's colour split grows with motion, as iOS's does (#73): the still value on a resting
    // held lens, the moving value on a tap in transit (the shader scales it by the fold) and on a
    // held lens at full travel.
    val fringe = LiquidGlassDiagnostics.selectorFringe
    val still = fringe?.getOrNull(0) ?: GlassSelectorRimDispersion
    val moving = fringe?.getOrNull(1) ?: GlassSelectorRimFringeMoving
    val foldCorners = fringe?.getOrNull(2) ?: GlassSelectorTransitFoldCorners
    val rimMirror = fringe?.getOrNull(3) ?: GlassSelectorRimMirror
    val rimGain = fringe?.getOrNull(4) ?: GlassSelectorRimGain
    val transitSoft = fringe?.getOrNull(5) ?: GlassSelectorTransitRimSoft
    val heldMoving = fringe?.getOrNull(6) ?: GlassSelectorHeldFringeMoving
    val folded = fold(formation, transitAppearance, heldTravel)
    val transitClear = if (tapOpticsFold > 0f && touchLift) glassSmoothstep(0.35f, 0.75f, transitAppearance) else 0f
    val lightTapClear = if (lightAppearance && touchLift) glassSmoothstep(0.04f, 0.28f, transitAppearance) else 0f
    val anyClear = max(transitClear, lightTapClear)
    // The fold keeps the formed lens's family (the held map, whose band stretches the ink it carries into teardrops)
    // while the selector is formed past half, and for the rest of a tap that formed it (#70: switching to the measured
    // map as the formation fell through half dropped the teardrops in one frame, 35 ms before iOS's go); else the
    // measured map. Once a Calm tap bubble clears (#236), transition onto the full Held lens material with corner-gated
    // rim refraction, thick rim copies, and left/right cap ink bending + R/G/B fringes.
    return if (folded > 0f && !formedHold) {
        if (anyClear > 0f) {
            val lightCalm = lightAppearance
            material.copy(
                profile = this.lens.profile,
                heldLens = max(material.heldLens, 0.95f * anyClear),
                heldMagnification = material.heldMagnification * (1f - GlassSelectorTapZoomCut * anyClear),
                heldEdgeTone = if (lightCalm && lightTapClear > 0f) this.lens.heldEdgeTone else material.heldEdgeTone,
                edgeShadow = if (lightCalm) material.edgeShadow * (1f - 0.25f * lightTapClear) else material.edgeShadow,
                foldAtCorners = 1f,
                rimMirror = rimMirror,
                rimMirrorGain = rimGain,
                dispersion = moving,
                inkDispersion = moving * (fringe?.getOrNull(7) ?: GlassSelectorTransitInkSplitShare),
                rimSoftness = if (transitSoft > 0f) transitSoft.dp else material.rimSoftness,
            )
        } else {
            material.copy(profile = if (formation >= 0.5f || formedTap) material.profile else GlassProfile.Measured, foldAtCorners = foldCorners, rimMirror = rimMirror, rimMirrorGain = rimGain, dispersion = moving, inkDispersion = moving * (fringe?.getOrNull(7) ?: GlassSelectorTransitInkSplitShare),
                rimSoftness = if (transitSoft > 0f) transitSoft.dp else material.rimSoftness)
        }
    }
    // A held lens keeps the measured held map when still and blends toward the same rim mirror
    // at its caps as it travels ([lensFormation] carries the travel amount).
    else if (tapOpticsFold > 0f && (formation >= 0.5f || heldTravel > 0f || formedHold || anyClear > 0f)) {
        val motionDrive = if (formedHold) heldTravel.coerceIn(0f, 1f) else max(heldTravel, anyClear).coerceIn(0f, 1f)
        val split = still + (heldMoving - still) * motionDrive
        // The glass's rim only: iOS's ink stays clean inside a held lens. Dark glass; light holds were not measured for it.
        val rimSplit = if (lightAppearance) split
            else still + (heldMoving - still) * max(motionDrive, holdFringe.coerceIn(0f, 1f))
        // The held lens's own band only while it travels; a still held lens or clear tap keeps the tap's.
        val heldMirror = if (heldLensTravel > 0f) fringe?.getOrNull(8) ?: GlassSelectorHeldRimMirror else rimMirror
        // #103: a lens formed by a hold keeps its identity (profile, restMap) and outline tone (linear in heldAmt)
        // through release instead of snapping at 0.5, while its dispersion decays on iOS's faster rim rate (64/s).
        val rimScale = if (holdReleasing) max(holdRim.coerceIn(0f, 1f), heldTravel.coerceIn(0f, 1f)) else 1f
        val lightCalm = lightAppearance
        val lens = if (formedHold) material.copy(
            profile = this.lens.profile,
            restMap = this.lens.restMap,
            heldEdgeTone = if (holdReleasing) this.lens.heldEdgeTone else material.heldEdgeTone,
        ) else if (anyClear > 0f) material.copy(
            profile = this.lens.profile,
            heldLens = max(material.heldLens, 0.95f * anyClear),
            heldMagnification = material.heldMagnification * (1f - GlassSelectorTapZoomCut * anyClear),
            heldEdgeTone = if (lightCalm && lightTapClear > 0f) this.lens.heldEdgeTone else material.heldEdgeTone,
            edgeShadow = if (lightCalm) material.edgeShadow * (1f - 0.25f * lightTapClear) else material.edgeShadow,
        ) else material
        lens.copy(foldAtCorners = 1f, rimMirror = heldMirror, rimMirrorGain = rimGain,
            dispersion = rimSplit * rimScale, inkDispersion = split * rimScale * GlassSelectorInkSplitShare)
    }
    else material
}

/** Rim-mirror band of a moving Calm selector (authored, 2026-10-14; 26 October 0.3, was 1.0: iOS's
 * transit stretches content about 15 px into the rim, docs/1 0.95-1.12 s, where the full band mirrored the
 * label away). */
internal const val GlassSelectorRimMirror = 0.3f
/** Rim-mirror band of a held lens as it travels (#121, 1 November): iOS's moving held lens sweeps the icons it passes
 * round its caps (LOLL8185 21.38-21.50 s: Contacts curls along the left cap, the Keypad dots smear along the right).
 * At the tap's 0.3 ours kept the icon nearly unbent to a hard edge; 1.0 sweeps it as iOS's does, judged by eye on
 * that window against 0.3, 0.6 and 0.6 with gain 0.4. Taps keep [GlassSelectorRimMirror], which keeps their labels. Authored. */
internal const val GlassSelectorHeldRimMirror = 1.0f

/** Radial draw of the moving selector's mirrored caps (authored, 2026-10-14 second pass; 26 October 0.15,
 * was 0.4: near 0 the rim repeats the band's inner content, a stretch rather than a mirror, as iOS's is). */
internal const val GlassSelectorRimGain = 0.15f
/** The Calm held lens's rim band, as a share of the body's own 0.6 R (#77, 26 October; was 0.3). */
internal const val GlassCalmLensBand = 1.1f
/** The rim split of a still held lens (#73, 26 October 0.08, was 0.05): with the split proportional to the
 * shift (GlassShaderSource) and the spectral rim, against IMG_6756 35.5 / 43.8 s by eye. Authored. */
internal const val GlassSelectorRimDispersion = 0.08f
/** The selector speed at which the held rim split reaches its moving value (#94). Authored. */
internal val GlassSelectorFringeSpeed = 400.dp
/** A held lens's rim split at full travel (#94): a long held drag fringed 0.2-0.6x iOS's at the tap value. */
internal const val GlassSelectorHeldFringeMoving = 0.14f
/** Smear of a tap's stretched rim in transit, dp; 0 keeps the lens's own (#94). */
internal const val GlassSelectorTransitRimSoft = 0f
/** The share of the rim split the selected ink takes: iOS's ink stays clean inside a held lens; the full
 * split drew a dark ring round each icon (LOLL8185 22.2 s, 26 October). Authored. */
internal const val GlassSelectorInkSplitShare = 0.3f
/** Authored correction scored on all four #124 defect windows (29 October): independent
 * ink-channel sampling manufactures neon green from blue glyphs. Keep transit ink sharp;
 * the panel's material dispersion and the held ink share remain independent. */
internal const val GlassSelectorTransitInkSplitShare = 0f
/** The rim split at full motion: a tap in transit, a held lens at full travel (#73). */
internal const val GlassSelectorRimFringeMoving = 0.14f
/** How far the unheld transit fold is confined to the caps (1) rather than running along the
 * whole rim (0). iOS's tapped lens also folds a little along its straight runs, the Keypad dots
 * stretching up its top rim and the label bending along its bottom one as it lands (video1,
 * 0.95-1.03 s). Authored against that frame sequence (2026-10-14 pass 12): .5 folded the label
 * away and drew the dots into bars, .85 left the runs nearly clean. 26 October 0.2 (was 0.75), with the
 * narrow stretch above: the runs fold as iOS's do without losing the label. */
internal const val GlassSelectorTransitFoldCorners = 0.2f

/** How much of the held lens's ink zoom a clear tap bubble gives up. iOS's icon grows to 81/69 of its resting width in
 * transit on docs/1 (nine taps) and 79/69 on video1; this share lands between the two. */
internal const val GlassSelectorTapZoomCut = 0.85f

/** The held lens's own detail reach ([GlassTabBarStyle.lens]), under which [glassPillBlur] does not go. */
private val GlassLensBlur = 0.5.dp

/** A pill's [blur] with [room] ([GlassPoseController.pillRoom]) of the bar left round it. The blur is of the bar behind a pill lying
 * inside it: on a body standing nearer the bar's edge, or past it, its samples fell over that edge and drew copies of it as stripes
 * across the landing lens (docs/2 6.95 s). The resting pill keeps all of it. */
internal fun glassPillBlur(blur: Dp, room: Float): Dp =
    if (blur <= GlassLensBlur) blur else GlassLensBlur + (blur - GlassLensBlur) * room

private fun glassSmoothstep(e0: Float, e1: Float, x: Float): Float {
    val u = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return u * u * (3f - 2f * u)
}

/**
 * How the ink inside a clear tap bubble bends, apart from the glass round it: below 1 the content pass draws the icon and
 * the label out to the bubble's rim (#94 item 23), while the glass keeps the held lens's own rim. NaN follows the glass.
 */
@OptIn(LiquidGlassDiagnosticApi::class)
internal fun GlassBubbleMaterial.inkFold(transitAppearance: Float, formedHold: Boolean,
                                         /** [GlassPoseController.flickLanding]: a lens let go in motion lands with its ink drawn out as well (#111). */
                                         flickLanding: Boolean = false): Float {
    if (tapOptics <= 0f || tapOpticsFold <= 0f || !touchLift) return Float.NaN
    val clearFrom = if (lightAppearance) 0.04f else 0.35f
    if (if (formedHold) !flickLanding else transitAppearance <= clearFrom) return Float.NaN
    return LiquidGlassDiagnostics.selectorFringe?.getOrNull(2)
        ?: if (formedHold) GlassSelectorFlickFoldCorners else GlassSelectorTransitFoldCorners
}

/** [inkFold] of a lens let go in motion; the content shader takes its tails from nearer the icon's edge (authored, docs/2 8.625-8.70 s). */
internal const val GlassSelectorFlickFoldCorners = 0.5f

/** `lensFormation` for the selector: the transit fold while unheld, the held lens's travel
 * (rim-mirror blend at its caps) while held. */
internal fun GlassBubbleMaterial.lensFormation(formation: Float, transitAppearance: Float, heldTravel: Float): Float =
    if (tapOpticsFold > 0f && heldTravel > 0f) (heldTravel * tapOpticsFold).coerceIn(0f, 1f)
    else fold(formation, transitAppearance, heldTravel)

/**
 * The fold strength of a moving, unheld selector's band, for `lensFormation`: 0 unless
 * [GlassTabBarStyle.tapOpticsFold] is on and transit optics lead held formation.
 *
 * Video1/video2 (2026-10-13): at the ends of a travelling lens iOS shows the lens's own nearby
 * content mirrored and wrapped along the rim, blue icon strokes following the cap. That is the
 * measured fold family's outer band (deeper content shown upside down), not the held map, which
 * pulls the exterior in and was measured on stationary held stills.
 */
internal fun GlassBubbleMaterial.fold(formation: Float, transitAppearance: Float, heldTravel: Float = 0f): Float {
    val fold = if (tapTransitFold.isNaN()) tapOpticsFold else tapTransitFold
    if (tapOptics <= 0f || fold <= 0f || (heldTravel > 0f && formation >= 0.5f)) return 0f
    val transit = (transitAppearance * tapOptics).coerceIn(0f, 1f)
    return if (transit > formation || (heldTravel == 0f && transit > 0f && formation < 0.5f)) transit * fold.coerceIn(0f, 1f) else 0f
}

/** Ink emphasis is around each item's own anchor and never changes its layout or hit target. */
internal fun GlassBubbleMaterial.inkScale(formation: Float, appearance: Float): Float {
    val f=formation.coerceIn(0f,1f)
    val scale=1f+(selectedScale-1f)*f+
        (tapSelectedScale-1f)*appearance.coerceIn(0f,.95f)*(1f-f*f)
    if (tapOptics<=0f) return scale
    // Transit optics magnify the ink themselves; keep the measured visible tap scale (video1
    // 79/69 px) instead of compounding it. Equal optical and held formation is unchanged.
    fun lensGain(x: Float): Float {
        val m=lerpGlassStyle(rest,lens,x)
        return 1f-m.heldMagnification*m.heldLens
    }
    val optical=maxOf(f,appearance*tapOptics).coerceIn(0f,1f)
    // A folding transit band has no interior zoom (the fold family ignores heldMagnification).
    val gain=if (fold(f,appearance)>0f) 1f else lensGain(optical)
    return if (optical<=f) scale else scale*gain/lensGain(f)
}

/** The bubble's element: the widest and tallest body it can have, plus the rim's margin. */
internal class GlassBubbleNode(
    val overflowTopPx: Int,
    val envelopePx: Float,
    val envelopeDp: Dp,
    val nodeHeightPx: Float,
    val nodeHeightDp: Dp,
)

/**
 * Sizes the bubble's element for the [track] it moves on, and tells [handle] about it.
 *
 * The bubble occupies a **stable** node: never resized and never re-placed for a change of shape. The body moves and deforms inside it
 * as continuous floating-point geometry, so the moving optical origin is never rounded to a whole pixel and the raster allocation
 * never churns. The node follows the body by whole pixels.
 *
 * It is just big enough for the widest body the motion allows. A finite allocation is a safety limit, not a material wall: the body
 * is never shrunk to hide missing pixels (parity brief section 5.1), so the height comes from the pose and not from the 4 dp a style
 * calls its overflow. Sizing it to a whole bar would be simpler and would put five times the pixels through three shader passes
 * every frame for no gain.
 *
 * [margin] is the rim's optical one, on each side; it does not follow the vertical excursion, which would add about 200 px of width
 * for nothing: the widest body already contains every horizontal term there is. [room] is the most the element may be wide.
 */
@Composable
internal fun glassBubbleNode(density: Density, handle: GlassPoseHandle, track: GlassSelectorBar, press: GlassPressSource,
                             margin: Dp, room: Float): GlassBubbleNode {
    val pose = handle.controller.spec
    val marginPx = with(density) { margin.toPx() }
    // **One** rounded overflow for the node, the ink in it and the body. With two, at a fractional density, the contour stood in a
    // different vertical frame from the aperture and the ink it is supposed to be registered with.
    val overflowPx = remember(track, pose, marginPx) { max(marginPx, glassPoseOverflow(track, pose)) }
    val overflowTopPx = overflowPx.roundToInt()
    val widest = remember(track, pose) { glassPoseWidest(track, pose) }
    val envelopePx = min(room, widest.coerceAtLeast(2f * track.baseHalfWidth) + 4f * marginPx + 8f)
    val nodeHeightPx = (track.height + 2f * overflowPx).roundToInt().toFloat()
    // The frame this displayed frame uses, published to the handle so the body, the aperture, the native ink and the touch point all
    // read the same origin instead of each resolving a moving centre for itself.
    val changed = handle.envelopeWidth != envelopePx || handle.nodeHeight != nodeHeightPx
    handle.envelopeWidth = envelopePx
    handle.nodeHeight = nodeHeightPx
    handle.overflowTop = overflowTopPx.toFloat()
    handle.barWidth = track.width
    handle.pressSource = press
    // The first composition seeds the body before this has told the handle how big its node is, so that first snapshot carries a
    // translation built from zeros. Republish now that the frame is known, or one frame renders from it.
    if (changed || handle.render == null) handle.publish()
    return with(density) { GlassBubbleNode(overflowTopPx, envelopePx, envelopePx.toDp(), nodeHeightPx, nodeHeightPx.toDp()) }
}

/**
 * The shadow's shape under the held lens on light glass (#104), [height] being that of what the bubble lies on.
 * Derived from IMG_7049's rows 650-696 across hold and drag frames: a blurred band 4 dp wide, 5.6 dp below the lens's
 * lower edge, blur 4.8 dp, gain 1.75, with its vertical half-height floored at `height / 2 + 4.5.dp` so fast
 * horizontal drag squash does not pull the ring trough up into rows 650-668 while keeping the tail (rows 678-694)
 * populated. Measured profile, authored form, parameters fitted on the IMG_7049 replay.
 */
internal fun glassBubbleShadow(height: Dp): GlassShadowRing = GlassShadowRing(
    gain = 1.75f,
    offset = 5.6.dp,
    width = 4.dp,
    blur = 4.8.dp,
    minHalfHeight = height / 2 + 4.5.dp,
)

/** What a bubble looks through, and what it lies on. */
internal class GlassBubbleView(
    val page: LiquidGlassState,
    /** The recording of what it lies on, or of that and what lies beside it. */
    val through: LiquidGlassState,
    /** The shape the glass in [through] is drawn in under a finger: the resting fill stays inside it. */
    val throughDrawing: GlassMaterialDrawingState? = null,
    /** Makes [through] before the bubble is drawn, where nothing else does. */
    val record: (DrawScope.() -> Unit)? = null,
    /** The glass it lies on, where it lies on glass; what stands in for the bubble without shaders is chosen for it. */
    val surface: GlassStyle? = null,
    /** The height of what it lies on. */
    val height: Dp,
    /** The bubble's own neck to other glass, for how far it has formed and its element's left and top. */
    val neck: ((formation: Float, left: Int, top: Int) -> GlassFuse?)? = null,
)

/** Where the ink inside a bubble is drawn: its element's [left] and [top] on the track in px, and how far the bubble has come. */
internal class GlassBubbleInk(
    val left: Int,
    val top: Int,
    val formation: Float,
    val transit: Float,
    /** How much smaller the lens leaves the ink than it draws it: each piece of it grows by this about its own centre. */
    val zoom: Float,
)

/**
 * The bubble: iOS's one held lens, for whatever is held.
 *
 * It moves over a track as [handle] says ([GlassPoseController]), in the element [node] sizes for it, and looks through [view]. What
 * it does to all of that is [material]'s, the same wherever the bubble is; a control decides the resting fill, the sizes
 * and how far it may go, and draws [ink].
 *
 * The ink is one layout of the same things at the same coordinates as on the track, seen where the bubble is. Track, bubble and ink
 * are composed once, so what lies under the ink never shows beside it. With [inkGrows] the lens magnifies it ([GlassBubbleInk.zoom]).
 */
@Composable
@NonRestartableComposable
internal fun BoxScope.GlassBubble(
    handle: GlassPoseHandle,
    node: GlassBubbleNode,
    view: GlassBubbleView,
    material: GlassBubbleMaterial,
    press: GlassPressSource,
    motionEnabled: Boolean,
    inkGrows: Boolean = true,
    materialize: Float = 1f,
    /** Whether shaders draw it; without them it is a plain fill and has no ink of its own. */
    refracts: Boolean = glassDrawsWithShaders,
    ink: @Composable (GlassBubbleInk) -> Unit = {},
) {
    val formation = handle.formation
    val transit = handle.transitAppearance
    val travel = handle.heldTravel
    val formed = material.at(formation, transit, travel, heldLensTravel = travel, formedTap = handle.tapFormed,
        formedHold = handle.holdFormed, holdReleasing = handle.holdReleasing, holdLook = handle.holdLook, holdRim = handle.holdRim,
        holdFringe = handle.holdFringe)
        .let { it.copy(blurRadius = glassPillBlur(it.blurRadius, handle.pillRoom)) }
        // The rim of a bubble on a control has no colours. At rest it is a plain fill and is left as it is: a change of any field would draw it by the shader.
        .let { if (material.rim == null || it.flatColor != null) it else it.copy(dispersion = 0f, inkDispersion = 0f) }
    // The held lens's ink zoom (GlassStyle.heldMagnification). The ink takes it piece by piece, each tab about its own centre, and not
    // the content pass about the lens's: on iOS 27 a lens resting between two tabs shows both icons grown in place (LOLL8185
    // 26.445 s: Keypad's dots sit within 1.4 px of where they are with the lens centred on Keypad, 133 px away; about the lens
    // centre they would be 18 px further out, as ours were). Same zoom, same result under a lens centred on its tab. Measured
    // positions; the pivot is the only change.
    val zoom = if (formed.profile == GlassProfile.Held) (formed.heldMagnification * formed.heldLens).coerceIn(0f, 0.6f) else 0f
    val own = if (zoom > 0f) formed.copy(heldMagnification = 0f) else formed
    val style = view.surface?.let { glassSelectorStandIn(own, it, LocalGlassDefaults.current.dark, shaders = refracts) } ?: own
    // The body moves in floats; its element by whole pixels.
    val left = handle.nodeLeft()
    val top = handle.nodeTop()
    val motion = rememberGlassLensMotion(left, onPanel = view.page.onPanel)
    Box(
        modifier = Modifier
            .align(AbsoluteAlignment.TopLeft)
            .absoluteOffset { IntOffset(left, top) }
            // `size` alone is COERCED to the parent's constraints, and the parent is the track: the node was silently measured at the
            // bar's height while the body's uniforms were computed for the taller frame it asked for, and the held body was drawn half
            // a bar too high with its own item's ordinary ink left showing underneath. Measure unbounded first, then take the
            // size that was asked for.
            .wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)
            .size(width = node.envelopeDp, height = node.nodeHeightDp)
            .then(if (view.record != null) Modifier.drawBehind(view.record) else Modifier)
            .liquidGlassCore(
                state = view.page,
                shape = CapsuleShape,
                style = style,
                light = material.lit,
                interaction = if (motionEnabled) material.interaction else GlassInteraction.ReducedMotion,
                materialize = materialize,
                pressSource = press,
                refractContent = refracts,
                through = view.through,
                // What it lies on keeps its own outline. The node accommodates held growth and rounded moving taps.
                fuse = view.neck?.invoke(formation, left, top),
                lensFormation = material.lensFormation(formation, transit, travel),
                inkFoldCorners = material.inkFold(transit, handle.holdFormed, handle.flickLanding),
                body = null,
                poseBody = handle.render,
                resting = if (material.restsPlain && formation == 0f && transit == 0f) {
                    Rect(handle.left - left, handle.top - top, handle.right - left, handle.bottom - top)
                } else null,
                motion = motion,
                endpointComposite = refracts,
                packedEndpoint = supportsGlassEndpointInputs,
                tintWithinThrough = view.throughDrawing,
                shadowRing = material.rim?.let { glassBubbleShadow(view.height).copy(gain = it.drop, lensRim = it) }
                    ?: if (material.ringShadow) glassBubbleShadow(view.height) else null,
                contrastSide = view.surface?.let { glassBarContrastSide(it) },
                // The page-driven lift belongs to a lens a hold formed (#72): a tap's transit, which forms the
                // selector part way, keeps the tone it had before the lift.
                broadContentLift = if (material.lens.rawShare > 0.001f && material.lens.rawBlur >= 40.dp) handle.holdLean else 0f,
            ),
    ) {
        if (refracts) ink(GlassBubbleInk(left, top, formation, transit, if (inkGrows) zoom else 0f))
    }
}
