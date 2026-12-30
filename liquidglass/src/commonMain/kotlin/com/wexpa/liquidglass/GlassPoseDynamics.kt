package com.wexpa.liquidglass

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * The authored preset for the pose selector.
 *
 * **Every number here is a design constant.** None is a recovered Apple time constant, spring
 * frequency or damping ratio. What the recording `JGEY2190.MP4` does establish, frame by frame,
 * is written next to the constant it informed; the rest is authored inside the ranges the
 * iOS-parity brief's section 8.3 declares. Current corrections and original-frame provenance
 * are recorded in `docs/research/atlas-stabilization.md` and `review/ATLAS-STABILIZATION.md`.
 *
 * Frequencies are per second, damping dimensionless, lengths in design units (slots or the
 * reference body's own dimensions) unless a name says px.
 */
@Immutable
internal data class GlassPoseSpec(
    /**
     * Base centre response. Coupled taps may scale it with [tapShortTripRate]. That scaling
     * does not change held/released paths; at a fixed rate a longer trip develops more speed.
     *
     * Authored critical response, retained for stable navigation. JGEY2190 n176–182 was
     * previously cited as a tap fit, but its complete episode continues through Contacts to
     * Calls with a raised lens. It does not identify a single-target tap response.
     */
    val centreOmega: Float = 40f,
    val centreZeta: Float = 1f,
    /**
     * The spine: elongation along the motion. Fast, so it tracks the speed that drives it; the
     * pill in the recording is longest about 25 ms after the centre is fastest and has contracted
     * again two frames after the centre arrives.
     */
    val spineOmega: Float = 90f,
    val spineZeta: Float = 1f,
    /**
     * Resting-tap shape recovery, separate from held motion. The owner's 6690–6701 sequence
     * requires more deformation for longer travel and recovery on arrival, within the bar.
     * These are authored spring parameters: those untimed stills cannot identify a frequency.
     * Keep the centre critical; the shape can compress and recover without bodily overshoot.
     */
    val tapSpineOmega: Float = 36f,
    val tapSpineZeta: Float = 0.43f,
    val tapElongationSlots: Float = 0.36f,
    val tapReferenceSpeed: Float = 15f,
    /** Recover existing elongation gently, without exciting it from return velocity. */
    val spineReleaseOmega: Float = 32f,
    /** Strain follows an anchored off-axis pull. Taper remains zero. */
    val shapeOmega: Float = 32f,
    val shapeZeta: Float = 0.72f,
    /** Pressure and accommodation. Held growth takes ~130 ms in the recording (g7 n575–582). */
    val pressureOmega: Float = 45f,
    val pressureZeta: Float = 1f,
    /** Opt-in resting-transit geometry response, independent of optical formation. Zero keeps
     * the historical cascaded response. The untimed IMG_6698 midpoint constrains the visible
     * height at a travel phase, not an Apple frequency. Held/released pressure is unchanged. */
    val tapPressureOmega: Float = 0f,
    /**
     * How fast the pressure subsides once the finger is gone. The recording's released lens
     * shrinks steadily over ~250 ms (g14 n1333–1348); at 30/s the body was back inside the bar
     * 85 ms after UP on the phone, because the protrusion is only the excess over the bar and
     * needs a 40 % fall of the pressure to vanish. Held squeeze still uses [pressureOmega].
     */
    val pressureFallOmega: Float = 14f,
    /**
     * Formation: how far the material has become the held lens. It rises fast — the resting pill
     * shows a lens rim in the very next frame after a press (n2045) — and falls slowly: the
     * released lens takes about 250 ms to become the dark pill again (g14 n1333–1348).
     */
    val formRiseOmega: Float = 60f,
    /** Rise rate once a press is a hold or drag; zero uses [formRiseOmega]. Taps keep theirs. */
    val heldFormRiseOmega: Float = 0f,
    /**
     * Opt-in: the rate at which a held body's pressure follows its formation while the hold is still forming (its
     * formation below 0.98); zero keeps [pressureOmega], which lets the body grow only after the material has formed.
     * Measured: on iOS 27 the lens stands proud of its bar 3 / 5 / 6 / 8 / 9 / 10 / 11 px at 167 / 183 / 200 / 217 / 233 /
     * 250 / 300 ms after the touch on all three still holds of IMG_6756 (34.6, 37.0 and 39.4 s), while its fill is still
     * brightening; with [pressureOmega] 22 ours reached the same heights 133 ms later, at 300-433 ms. Authored: 120/s,
     * which with a formation rate of 40/s gives 0 / 2.5 / 5.7 / 7.8 / 9.3 / 10.4 / 11.7 px at those times.
     */
    val heldGrowthOmega: Float = 0f,
    val formOmega: Float = 18f,
    val formZeta: Float = 1f,
    /** How long an eligible press must last before it becomes a hold. */
    val holdThresholdSeconds: Float = 0.120f,

    /**
     * Reference speed, in slots per second, for the smooth speed term `sv = v² / (V² + v²)`.
     *
     * Authored to the recording's separation: the catalogue's held widths barely change below
     * about 800 px/s (three slots/s on that bar) and the one-slot tap peaks near 15 slots/s where
     * the pill has to reach its full elongation. 11.5 puts an ordinary 1.5 s traverse at
     * `sv ≈ 0.05` and the tap peak at `sv ≈ 0.62`.
     */
    val referenceSpeed: Float = 11.5f,
    /** Authored held-input scale. R10 reduces sensitivity after the owner's r9.1 rejection. */
    val heldReferenceSpeed: Float = 20f,
    /**
     * Gate speed, in slots per second, for the held lens's SHAPE (its travel strain and squeeze): the speed term of
     * [heldReferenceSpeed] is multiplied by `s^n / (V^n + s^n)`, with this as V and [heldShapeSpeedPower] as n, so a
     * slow drag barely reshapes the lens and a fling reshapes it as before. Zero is no gate. The lens's optics
     * (the controller's `heldTravel`) stay on the ungated term either way.
     */
    val heldShapeReferenceSpeed: Float = 0f,
    /** Exponent of the held lens's shape gate; used only with [heldShapeReferenceSpeed] above zero. */
    val heldShapeSpeedPower: Float = 2f,
    /**
     * The held lens's squeeze follows its gate alone, `s^n / (V^n + s^n)`, without the [heldReferenceSpeed] term, and its
     * elongation a curve of its own ([heldElongationSpeed]). iOS's lens is as flat at 4 slots/s as at 19.
     */
    val heldShapeGateOnly: Boolean = false,
    /**
     * Slots per second at which that lens has half its elongation, `s^2 / (V^2 + s^2)`. Over 22 iOS frames the
     * lens is 2.8 px longer for every px/ms (docs/2 19.4-21.9 s, correlation .66).
     */
    val heldElongationSpeed: Float = 0f,
    /**
     * Rate and damping of the held lens's height once the hold has grown it. Below critical it dips under a stroke and
     * stands a little proud after it, as iOS's does. Zero keeps [pressureOmega] and [heldTravelPressureOmega].
     */
    val heldHeightOmega: Float = 0f,
    val heldHeightZeta: Float = 1f,
    /** Time-domain filtering rejects packet jitter without delaying the grasp or selection. */
    val velocityTau: Float = 0.035f,
    /** Reference acceleration, slots per second squared, for the taper term. */
    val referenceAcceleration: Float = 26f,

    /**
     * Maximum added half-spine during held motion, in slots. Authored .50 replaces .85:
     * the owner found even extreme held drags too elastic. The old tap-based justification
     * cannot identify this held-input gain; resting taps have their own parameters above.
     */
    val elongationSlots: Float = 0.50f,
    /**
     * How much of the elongation a pull *across* the bar may keep, as a fraction. No reference
     * shows a vertical pull at all (gesture 60's "rise" is a page transition), so the 2D response
     * is authored by symmetry and bounded by the vertical envelope below rather than by evidence.
     */
    val acrossElongation: Float = 0f,

    /** Trace-free strain gain from *speed*. Zero: the recording's pills stretch at constant height. */
    val stretchGain: Float = 0f,
    /**
     * Opt-in: the strain a **held** lens builds while it travels, at full speed (`sv`) and
     * formation: the body widens by `e^u` along the bar and flattens by `e^-u` across it at
     * constant area, rather than lengthening its spine. It builds at [heldTravelStrainOmega],
     * so a sustained drag strains and a short flick releases nearly unstrained, and it relaxes
     * on the shape spring once the finger lifts. Zero (default) keeps every existing path. Calm
     * uses .6: video2's travelling lens at the 19.0 s reversal is 458 x 145 px from a held
     * 340 x 215 (2026-10-14 pass 12).
     */
    val heldTravelStrain: Float = 0f,
    /** Critical build-up rate of [heldTravelStrain], per second. Authored 10/s (pass 12). */
    val heldTravelStrainOmega: Float = 10f,
    val maxStrain: Float = 0.42f,
    /**
     * The stretch of a held body pulled **off** the bar, per dp of its centre's displacement from
     * the bar's centre line: trace-free strain along the pull (length x e^s, width x e^-s).
     *
     * From the owner's recording of pulled glass (`reference-6756`, iOS 26 Phone app): the search
     * button and every keypad key stretch **linearly with displacement and not at all with
     * speed** — a 5 s pull, a 1.2 s pull and a 7 s creep reach the same extreme at the same
     * displacement (S01/S04/S08; K01–K16) — as a symmetric ellipse (width profile
     * 0.61/0.87/1/0.87/0.61 at 10/25/50/75/90 % of the length) whose width thins hard. At a 37 pt
     * displacement the length is x1.27 and the width x0.69 of the held size (S01 n440), keys
     * x1.20 / x0.78 at 30 pt: (ln 1.27 + ln(1/0.69)) / 2 / 37 ≈ 0.0075 per pt of trace-free
     * strain and (ln 1.27 − ln(1/0.69)) / 2 / 37 ≈ −0.0015 per pt of area (pressure). The tab
     * bubble itself was never pulled off its bar in any recording; along the bar it travels
     * without stretching (T04), which the spine law already does at ordinary speeds. Applying
     * the free glass's law to the bubble's off-axis pull was an inference, not a tab measurement.
     * The owner rejected its strength. R10 uses a smaller authored gain and limit for this
     * anchored bubble; it does not change the independently measured free-button interaction.
     */
    val pullStrainPerDp: Float = 0.0038f,
    /** The matching area change per dp of off-axis pull, as log pressure (see above). */
    val pullPressurePerDp: Float = -0.0007f,
    /** Soft onset and saturation of inferred off-bar strain; no angular or distance dead zone. */
    val pullOnsetDp: Float = 12f,
    val pullMaxStrain: Float = 0.12f,
    /**
     * How much of the finger's off-axis travel the **centre** follows, and the most it may
     * follow, as a fraction of the bar's height. The owner, on the phone against the iPhone:
     * a swipe up or at an angle must not carry the bubble off the bar — it stays where it is
     * and squeezes toward the angle. So the body is anchored on its bar: the centre gives a
     * little (the free glass of reference-6756 has a lagging tail, not a fixed one) and the
     * shape does the reaching.
     */
    val pullFollow: Float = 0.2f,
    val pullFollowCapRatio: Float = 0.10f,
    /** Authored end-anchor compliance. Full-screen r11 drags otherwise lose half the lens.
     * This bounds visual travel, not selection intent or the free held contour. */
    val endTravelCapRatio: Float = 0.08f,
    /**
     * The tilt of the squeeze toward the swipe's angle: the along-bar speed times this many
     * seconds is the along-bar part of the pull vector, so a diagonal swipe stretches the body
     * diagonally and a finger that stops leaves it stretched straight off the bar.
     */
    val pullTiltSeconds: Float = 0.08f,
    /**
     * Calm held pressure, as a log expansion. See [poseHeldPressure].
     *
     * The inherited 1.28 still ratio used the inset selector as its bar and is rejected. The
     * recording's Phone bar reads (185.5 + 17 + 29) / 185.5 = 1.25 for the g7 hold. The r10
     * optics audit re-read every reference at matched scale: 6717 1.12, LOLL8185 n1380 1.22,
     * 6756 T01 1.21, T04 1.23, against 1.30-1.37 on the phone. 1.183 (220 px on an 186 px bar, #93)
     * matches iOS 27 crown top (row 436 instead of 434) and reduces bottom overhang h from
     * 13.7 px to 12.3 px (IMG_6756).
     */
    val heldHeightRatio: Float = 1.183f,
    /**
     * Maximum log contraction under a held drag. Original 6735 reads about .79 bar heights
     * (untimed, so no identifiable finger speed). With calm height 1.20, the inherited .55
     * allowed 1.20*exp(-.55)=.69 bar heights. Authored .40 gives an asymptote of .80: hard
     * pulls can still flatten below rest without the rejected collapse. Taps are not squeezed.
     */
    val squeeze: Float = 0.40f,
    /** Taper gains. Zero: the transit pill's ends read symmetric in every inspected frame. */
    val taperFromAcceleration: Float = 0f,
    val taperFromVelocity: Float = 0f,
    /** Invertibility guard: `length(k) <= maxTaper`, checked every substep. */
    val maxTaper: Float = 0f,
    /**
     * How far movement alone forms the material, for a tap that never becomes a hold. Small:
     * the transit pill stays dark inside with a rim (n183, n2050), it does not become the lens.
     */
    val formFromMovement: Float = 0.25f,
    /** The immediate formation of a press that has not yet become a hold: the rim of n2045. */
    val pressFormation: Float = 0.3f,

    /**
     * Accommodation: added half-spine, in px, is searched within this multiple of the slot.
     *
     * Read together with the pressure above: at 1.26 bar heights the calm held body is already
     * about 1.5x its resting width before a pixel of spine is added, and 0.20 puts a hold between
     * two items at about 1.9 slots, between the brief's 6721 (≈1.73) and the ledger's 6717 fit.
     */
    val maxAccommodationSlots: Float = 0.20f,
    /**
     * The finger speed, in slots per second, above which accommodation has faded to nothing.
     * Below it the demand scales with `1 - speed / fade`: an ordinary 1.5 s traverse (about 3.4
     * slots/s on Vitals) gets none, a finger creeping between two items still gets it.
     */
    val accommodationFadeSpeed: Float = 2.5f,
    /**
     * Accommodation needs a real stop. The owner, holding and swiping on the phone: the width
     * "keeps fluctuating" — the fit-to-item expansion faded in and out with every change of the
     * finger's speed. Now it engages only after the finger has been slower than
     * [accommodationEngageSpeed] (slots per second) for [accommodationDwellSeconds], lets go only
     * above [accommodationReleaseSpeed], and moves through its own gentler spring
     * ([accommodationOmega], critical) either way.
     */
    val accommodationEngageSpeed: Float = 0.35f,
    val accommodationReleaseSpeed: Float = 0.8f,
    val accommodationDwellSeconds: Float = 0.15f,
    val accommodationOmega: Float = 16f,
    /** Padding added beyond the admitted icon/label union, in dp. */
    val admitPaddingDp: Float = 6f,
    /** Admission hysteresis, in dp. */
    val admitInsetDp: Float = 2f,
    val admitReleaseDp: Float = 4f,

    /**
     * One vertical envelope for a held body, as a fraction of the bar's height: growth past the
     * bar, the centre's follow of the finger and the spine's reach across the bar all share it.
     *
     * The grasp constraint is solved in both axes (`c = g - e^p o`), which is what makes the
     * body sit where the finger is — the recording's g7 hold with a low finger protrudes 17 px
     * above and 29 px below its bar. What the envelope bounds is how far a finger dragged *off*
     * the bar can carry the body; and it is the node's allocation, so nothing here can be
     * clipped by its own layer. 0.30 was authored with no reference; `reference-6756` shows a
     * pulled free glass body's head following the finger 48 pt beyond its held edge with no
     * limit in sight (S01 n440, the screen was the limit); the bubble itself stays anchored on
     * its bar (the owner's call against the iPhone, [pullFollow]) and only its stretched head
     * reaches out, so 0.50 of the bar covers the capped follow plus a fully stretched body
     * ([maxStrain]) with room for the springs.
     */
    val heldExcursionRatio: Float = 0.50f,
    /** Calm growth is about the touched material point; off-axis travel is separately anchored. At 1 a finger above the middle leaves
     * the grown body below it; at 0 the body grows about the bar's centre line and never leaves it. */
    val graspFollowAcross: Float = 1f,

    /** Grasp tracking. Fast and critical: this is a response, not a smoothing filter. */
    val graspOmega: Float = 78f,
    /** Acceleration filter time constant, in seconds. Filtered in time, never in event count. */
    val accelerationTau: Float = 0.045f,
    /** A finger with no sample for this long has stopped driving. */
    val stopWindowSeconds: Float = 0.040f,
    /** The corrected navigation model ignores perpendicular input for selector shape. */
    val travelOnly: Boolean = false,
    /** Keep the released capsule responsive to travel while press formation subsides. */
    val releaseTravel: Boolean = false,
    /** Couple resting-tap spine compression to cap growth. Opt-in authored area response,
     * constrained by the paired IMG6694/6701 arrival dimensions; not an Apple fluid law. */
    val tapRecoilArea: Boolean = false,
    /** Opt-in faster geometry contraction during along-bar held travel, separate from ordinary
     * press growth/recovery. Zero preserves historical behavior. Rate is authored, not timed iOS data. */
    val heldTravelPressureOmega: Float = 0f,
    /** Tap spine safety envelope, independent of the held gain. Calm retains its previous
     * .45-slot allowance for spring overshoot while reducing held elongation. This also sizes
     * the render node; a held tuning change must not clip a resting tap or its recoil. */
    val tapSpineLimitSlots: Float = tapElongationSlots,
    /** Experimental opt-in coupled tap area. Authored from the owner's labelled Phone
     * recordings; spatial calibration is not identification of Apple's fluid or timing law.
     * Zero keeps the historical independent pressure/spine path. */
    val tapAreaGain: Float = 0f,
    val tapAreaOmega: Float = 42f,
    val tapAreaReferenceSpeed: Float = 2.4f,
    /** Body-width-relative spine demand and slower relaxation of that demand. */
    val tapBodyElongation: Float = 0.15f,
    val tapSpineFallOmega: Float = 12f,
    val tapAreaSpineOmega: Float = 40f,
    val tapAreaSpineZeta: Float = .38f,
    val tapAreaBodySpeed: Float = 10.2f,
    /** Endpoint landing: transfer lost centre speed into spine compression near the target.
     * Authored from video2's narrower landing silhouette; zero preserves the historical path. */
    val releaseImpactGain: Float = 0f,
    /** Experimental endpoint coordinate: recover the leading edge while the body changes
     * width. Authored from consecutive bilateral landings; not a measured Apple law. */
    val releaseEdgeAnchor: Boolean = false,
    /** Coupled landing recovery only; zero retains the preceding spine response. */
    val releaseRecoveryOmega: Float = 0f,
    val releaseRecoveryZeta: Float = 1f,
    /**
     * Opt-in endpoint landing with two edges: the leading edge recovers on the centre spring,
     * the trailing edge on its own [releaseRecoveryOmega] spring, each from its actual position
     * and velocity at release. The trailing edge carries its momentum toward the wall, so the
     * landing pill narrows from behind without area exchange (no height growth) and widens
     * back. Observed in six consecutive right-wall landings of video2 (2026-10-14): leading
     * edge held at the wall, trailing edge about 42 px past its rest, back in about 0.35 s.
     * The rate is authored; it replaces [releaseImpactGain] and its area exchange.
     */
    val releaseTrailingEdge: Boolean = false,
    /**
     * Opt-in, [releaseTrailingEdge] only: while the trailing edge still moves toward the wall it
     * follows this rate and damping instead of [releaseRecoveryOmega] / [releaseRecoveryZeta]; once
     * it turns, the recovery spring takes over. Zero keeps the single critically damped spring.
     * Observed in video2 (2026-10-14, ten right-wall landings): after the lift the trailing edge
     * keeps travelling for about 0.3 s, overshoots its rest by about 40 px, then returns without
     * a second overshoot. Authored rate, not a measured Apple constant.
     */
    val releaseTrailingInOmega: Float = 0f,
    val releaseTrailingInZeta: Float = 1f,
    /** With [releaseTrailingInOmega]: the in-spring's rate grows by this share per resting width
     * the trailing edge is still behind its rest, so a more stretched lens closes faster. Zero
     * keeps a constant rate. Authored (2026-10-14, left- and right-wall landings of video2). */
    val releaseTrailingStiffening: Float = 0f,
    /** Share of the trailing edge's own velocity it keeps once the leading edge meets the bar's end
     * (within 0.3 bar heights of it): the impact takes the rest ([releaseTrailingEdge]). One carries
     * all of it (the historical landing); authored. */
    val releaseTrailingCarry: Float = 1f,
    /** On an end tab, until the leading edge meets the bar's end ([RELEASE_IMPACT_REACH]): how much wider than the resting pill
     * the released lens is carried, in bar heights, by [centreOmega]. Only then does the trailing edge close in. 0 (default) is
     * off: it closes from the lift on. See [Calm]. */
    val releaseCarriedWidth: Float = 0f,
    /** How fast the trailing edge may pass its rest after the impact, in slots per second ([releaseTrailingInOmega] only);
     * it may go [RELEASE_TRAIL_CAP_RISE] faster per resting width it is still behind. A lens let go slowly is also
     * damped more. So a throw lands as far past its rest however stretched it was, and a slow one hardly passes it.
     * 0 (default) is off. See [Calm]. */
    val releaseTrailingCap: Float = 0f,
    /**
     * Opt-in, [releaseTrailingEdge] only: how far past the bar's end a still-formed released lens
     * may press, as a share of the bar height, scaled by its formation. The wall comes back in as
     * the lens turns into the pill and carries the leading edge with it. Zero keeps the hard wall.
     * Observed in video2 (2026-10-14): the clear lens of a wall throw protrudes about 60 px past
     * the bar's end (957-960 px at 9.92-9.95 s) and is back at the end as the pill forms. Authored.
     */
    val releaseWallGive: Float = 0f,
    /** Opt-in coupled-tap clock ratio for adjacent trips, blending back to the existing
     * rate by two slots. Authored output calibration; not an identified Apple spring. */
    val tapShortTripRate: Float = 1f,
    /** Opt-in coupled-tap clock ratio for trips of two slots or more, blending from [tapShortTripRate]'s
     * rate at one slot and back to the historical clock by three (#70). One keeps the historical clock. Calm: 1.2,
     * authored, chosen against the two-tab taps' arrival in docs/1 and JGEY2190 (scores in
     * review/atlas/two-tab-tap-2026-11-02). Not read under [tapDistanceLaw]. */
    val tapLongTripRate: Float = 1f,
    /** Opt-in, with [tapLongTripRate]: the clock ratio three slots and more settle to (#70). One is the historical clock. Not read under [tapDistanceLaw]. */
    val tapFarTripRate: Float = 1f,
    /** Opt-in: the tap clock's trip length is measured in slots of this many dp (the recorded phone bar's), not in the bar's own slots (#70). Zero uses the bar's slots. Not read under [tapDistanceLaw]. */
    val tapClockSlotDp: Float = 0f,
    /** End wall for a tap landing on the first or last tab (#70): the body's leading end is pushed back once it passes
     * this many bar heights past its resting end. At rest the leading end is the resting end, so the wall
     * holds nothing there and needs no fade. Negative (the default) disables it; on in Calm, at an authored 0.068
     * (with knee 0.015 and bulge 0.20) so docs/1 x 892 matches iOS at both 163 and 197 ms while x 900 stays <= 5
     * and the top rim stays above the tapprofile window. Evidence: review/atlas/tap-end-wall-2026-11-16, neon-70b. */
    val tapEndWallReach: Float = -1f,
    /** The wall's soft knee in bar heights: the excess over the reach is taken as `e^2 / (e + k)`, so the
     * landing compresses into the wall (C1 at the limit). Authored (.025 default, .015 in Calm). */
    val tapEndWallKnee: Float = .025f,
    /** The wall moves only the leading end (half the take from the spine, half from the centre) instead of
     * shortening the spine about an unmoved centre. Off in every preset: rejected for Calm (taps arrived 23 ms later than
     * iOS in the median, against 6 ms on main), kept for replay fitting. */
    val tapEndWallOneSided: Boolean = false,
    /** Extra vertical area bulge per bar height of wall-compressed spine (`(tapFreeDx - pose.dx) / bar.height`) while
     * the tap end wall is engaged (#70 row 70.2). Zero (default) preserves the historical constant-area wall; Calm uses
     * .20 (authored): .65 kept the lens top rim up but, with the #94 tap area (gain .60), collapsed the destination icon's
     * stretched ink at 167-183 ms (docs/1 top row +10/+11 px vs iOS); .20 keeps it (+3/0/-1/0) and the tap profile rms 2.7. */
    val tapEndWallBulge: Float = 0f,
    /**
     * The trailing end's landing recoil on a coupled tap (#247): as the trip closes, the trailing end runs on past its
     * rest and comes back while the leading end stays at its own, so the pill lands narrow and widens from behind. The
     * take is a spring ([tapRecoilOmega], [tapRecoilZeta]) driven by the centre's speed over the trip's last part
     * ([tapRecoilFrom] onward), and adds no height. Observed on iOS: about 32 px past rest on a two-tab trip of the
     * recorded three-tab bar and 16 px on a one-tab trip (6 % of the trip), deepest about 0.47 s after the touch and
     * back by 0.8 s, the same to 1-2 px over ten docs/1 taps and twelve of a second recording. A four-slot trip of a five-tab
     * bar goes 27 px past, no more than a two-slot one, so the drive stops growing at 1.9 pill widths of travel. The gain, the onset and
     * the spring are authored: a fit to those curves, not an Apple law. Zero (the default) is off;
     * [tapDistanceLaw] only.
     */
    val tapRecoilGain: Float = 0f,
    val tapRecoilFrom: Float = .81f,
    val tapRecoilOmega: Float = 7.4f,
    val tapRecoilZeta: Float = .9f,
    /** End wall for a held lens: how far past the bar's resting end the lens's own end may stand, in bar heights.
     * Past that the excess comes out of the lens's width through a soft knee ([heldEndWallKnee]) and its capsule
     * area is kept, so a lens dragged past an end tab narrows and rises against the bar's end; the end facing the
     * bar's middle keeps following the finger. Negative (default) is off. See [Calm]. */
    val heldEndWallReach: Float = -1f,
    /** The held end wall's soft knee in bar heights: the excess is taken as `e^2 / (e + k)` (C1 at the limit). */
    val heldEndWallKnee: Float = .02f,
    /** The held lens's trailing end answers the finger's change of speed: its offset along the bar is a spring
     * ([heldRecoilOmega], [heldRecoilZeta]) driven by this gain times the acceleration of the finger, itself smoothed by a
     * critical follower ([heldRecoilFollow], per second). Speeding up leaves the end behind, so the lens is wider; slowing
     * down carries it past its place, so the lens is narrower and taller for a moment. The leading end stays with the
     * finger. It adds to the length a steady speed gives ([elongationSlots]). A finger that turns round without stopping
     * calms it: a lens scrubbed to and fro keeps its shape. After a lift the end swings out on the same spring, on top of the
     * landing, which knows nothing of it. Zero (the default) is off. Fitted for [Calm], see there. */
    val heldRecoilGain: Float = 0f,
    val heldRecoilOmega: Float = 13.7f,
    val heldRecoilZeta: Float = .65f,
    val heldRecoilFollow: Float = 8.5f,
    /** A coupled tap whose movement formed the selector past half (#70: Calm's two-slot taps reach about 0.76, one-slot
     * taps about 0.29) keeps the formed lens's family in its transit fold until it settles, instead of switching to the
     * measured map in the frame its formation falls below half. A trip qualifies on its own formation: one started by a
     * retarget while the formation is still past half qualifies only after it falls below half and rises through it again.
     * The fold's own strength still follows the transit appearance. Off in the default spec; on in Calm (evidence:
     * review/atlas/tap-plateau-2026-11-17). */
    val tapKeepsFormedLens: Boolean = false,
    /** Opt-in distance-invariant tap physics (Phase 3): replaces the 3-tab piecewise tap clock with one clock for every
     * trip length (iOS's one-, two- and four-slot taps follow one curve, #247), spatial-progress
     * clearing with monotonic mid-flight retarget, proud flying-bubble meniscus, and zero-yank hold takeover. Off on
     * historical comparison presets; on in [Calm]. */
    val tapDistanceLaw: Boolean = false,
    /** Opt-in tap appearance from excess projected area; zero preserves historical optics.
     * This is separate from held formation and never grants pointer ownership. */
    val tapAppearanceArea: Float = 0f,
    /** Half-spine growth as a fraction of resting width that also clears tap pigment.
     * Width normalization remains finite for circular resting controls. Zero disables it. */
    val tapAppearanceSpine: Float = 0f,
    /** Critical recovery rate when tap pigment demand falls; zero follows demand directly. */
    val tapAppearanceFallOmega: Float = 0f,
    /**
     * How far a formed held lens's outline is a superellipse rather than a capsule, 0 to 1, scaled by
     * formation so the resting selector stays a capsule (#93). iOS's held lens fits n = 3 with a
     * continuous top (IMG_6756 35.5 s). Zero preserves every historical silhouette.
     */
    val heldSquircle: Float = 0f,
    /** How hard a thrown lens is squashed when its leading edge meets the bar's end: the speed, in log-radius per second,
     * its height loses there, on a lightly damped spring ([releaseSquashOmega], [releaseSquashZeta]) that swings it past the
     * pill's height and back. The two edges keep their own springs. 0 (default) is off. Measured on the dark pill after nine right-end
     * throws of docs/2: iOS's is 112-150 px tall 0.13 s after the lift, 176-187 at 0.3 s and 160 from 0.57 s on, one body
     * throughout. Our outline stood at about 186 px then, round a smaller dark patch, and sank to 162 without a bounce. Calm's
     * 15 (7.2 held), 12.6 and .55 are fitted to the drawn pill's height. */
    val releaseSquash: Float = 0f,
    /** A moving hold let go onto a middle tab lands with two edges as well ([releaseTrailingEdge]), in the direction it moves. There is no wall.
     * It also takes every release that is not still ([RELEASE_STILL_SLOTS]) as a landing: between that and .6 pill widths a second, the
     * others' limit, a lens had neither the still release's fall nor the landing's squash and stood over the bar for 0.35 s. */
    val releaseMiddleLanding: Boolean = false,
    /** [releaseSquash] for a [releaseMiddleLanding], given once as the leading edge comes within [RELEASE_IMPACT_REACH] of its place.
     * The trailing edge keeps its speed. 0 (default) is off. */
    val releaseSquashMiddle: Float = 0f,
    /** [releaseSquash] for a lens held longer than a flick ([RELEASE_FLICK_SECONDS] to [RELEASE_HOLD_SECONDS] from touch to lift). */
    val releaseSquashHeld: Float = 0f,
    val releaseSquashOmega: Float = 14f,
    val releaseSquashZeta: Float = .4f,
    /** How much longer a held lens's half-spine is than its pill's, in bar heights: with [heldSquircle]'s slightly bowed crown the
     * capsule alone stands a few pixels too narrow over the bar. 0 (default) keeps the pill's spine. See [Calm]. */
    val heldSpineGrow: Float = 0f,
    /** The superellipse exponent [heldSquircle] blends toward. */
    val squircleExponent: Float = 3f,
    /**
     * Opt-in: a lens released from a hold keeps its formation while it is still travelling, in
     * slots per second for the smooth speed term, and subsides with [formOmega] once it slows.
     * Zero keeps the historical release, whose formation target drops to zero at lift-off.
     * Observed in video2 (2026-10-13 side-by-side): formed throws stay clear glass through
     * travel and the wall impact and become the pill about 170 ms after landing. Authored rate.
     */
    val releaseFormationSpeed: Float = 0f,
    /**
     * Opt-in, with [releaseFormationSpeed]: a lens released still (under half a slot per second)
     * keeps its formation this long before subsiding. Zero subsides at once. Observed in video2
     * (2026-10-14): after the stationary hold the iOS bar starts returning about 240 ms before the
     * lens loses its glass; after a throw the travel keeps it formed anyway. Authored.
     */
    val releaseStillHoldSeconds: Float = 0f,
    /**
     * Opt-in: the bar's own press swell waits this long after touch-down (a drag presses at once), as
     * iOS 27's does. On IMG_6756's still holds iOS's bar starts to rise about 120 ms after touch-down
     * and reaches 448 px by 220 ms; on a tap (JGEY2190 4.60 s, 60 ms down) it does not swell at all.
     * Zero (off) presses the bar at touch-down. Onset measured; the delay is authored to land it there.
     */
    val barPressDelaySeconds: Float = 0f,
    /** With [barPressDelaySeconds]: the delayed press's critically damped stiffness (0 keeps the
     * interaction's own). iOS's bar rises in about 80 ms. Authored. */
    val barPressStiffness: Float = 0f,
    /**
     * A press on the tab that is already selected: the lens starts to form this long after the touch instead of after
     * [holdThresholdSeconds], and the bar's swell starts with the touch at [selectedPressStiffness]. iOS does not wait to
     * tell a tap from a hold there. Zero (the default) is off. See [Calm].
     */
    val selectedPressSeconds: Float = 0f,
    val selectedPressStiffness: Float = 0f,
    /** With [selectedPressSeconds]: a finger that lifts earlier than this, from the touch, lets the lens go only then, and
     * until then the lens forms to [selectedTapFormation]. */
    val selectedTapSeconds: Float = 0f,
    val selectedTapFormation: Float = 1f,
    /**
     * Opt-in, with [releaseStillHoldSeconds]: the rate at which a still-released lens's formation
     * falls once its hold expires. Zero uses [formOmega]. Authored against IMG_6756 (iOS 27).
     */
    val releaseStillFadeOmega: Float = 0f,
    /**
     * Opt-in, with [releaseFormationSpeed]: the rate at which a lens released while moving loses its formation once it slows
     * (#111 item 124). Zero uses [formOmega]. Calm used 12, read on one throw (docs/2 8.76 s) with a replay finger that ran
     * behind iOS's lens. On the refitted finger (#95) iOS's pill is fully dark 0.25 s after the lift and ours was at 0.45 s.
     * Calm uses 20 since 26 December: 2.1 levels rms over nine right-end throws of docs/2, was 4.1 (16 gives 2.6, 28 gives 2.5).
     */
    val releaseMovingFadeOmega: Float = 0f,
    /**
     * Opt-in: light added to the ink seen through a held lens (#105). iOS 27 brightens the selected
     * ink from (7,151,255) to about (26,174,255) under a held lens (IMG_6756 34.9-36.1 s; JGEY2190,
     * LOLL8185, docs/2 alike; light IMG_7048 (0,132,250) to (23,146,255)), +18-23 levels a channel,
     * and lets it go over about .35 s after the lift. Measured; one level for all channels is authored.
     */
    val heldInkLift: Float = 0f,
    /** How far a still held lens's rim split stands toward its travelling value, 0..1, once the hold has settled; it starts
     * at [HOLD_FRINGE_START] and settles from [HOLD_FRINGE_KEEP] to [HOLD_FRINGE_SETTLED] seconds ([GlassPoseController.holdFringe]).
     * 0 (default) keeps the still split throughout. See [Calm]. */
    val heldRimFringe: Float = 0f,
    /**
     * Opt-in: a selection haptic ([androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick])
     * when a finger marks a tab: on a tap, and each time a held lens crosses into another tab, as
     * iOS 27 ticks (#116). An app silences it through LocalHapticFeedback.
     */
    val selectionHaptics: Boolean = false,
    /**
     * Opt-in: how much a tab's content grows under a hovering mouse or trackpad pointer (#117 item 135); 1 is
     * off. Authored: iPadOS's glass responds to a pointer, but no recording here measures it. Touch never hovers.
     */
    val hoverScale: Float = 1f,
    /**
     * A resting body keeps nothing of the lens: a formation under [GlassPoseController.REST_FORMATION] goes to 0. For a control's thumb, which
     * rests as a plain colour. A tab bar's pill is glass at rest too and keeps the thousandth that is left, which is nothing to see there.
     */
    val restsBare: Boolean = false,
    /**
     * How a control's bubble comes up and goes down: ONE spring for all that grows, its height, its width and its glass, at [liftOmega] and
     * [liftZeta] from the moment it is held and at [dropOmega] and [dropZeta] from the moment it is let go. A tap that sends it elsewhere
     * keeps it up until it is nearly there ([GlassPoseController.liftsTrips]). 0 is the tab bar's own way, which rises without a bounce ([heldFormRiseOmega], [heldGrowthOmega])
     * and lands as [releaseSquash] says. See [glassBubbleSpec] for the numbers and where they were measured.
     */
    val liftOmega: Float = 0f,
    val liftZeta: Float = 1f,
    val dropOmega: Float = 0f,
    val dropZeta: Float = 1f,
    /** The share of a tapped trip that is left when the bubble starts down. */
    val liftLanding: Float = .18f,
) {
    internal val spineLimitSlots: Float get() = max(elongationSlots, tapSpineLimitSlots)

    companion object {
        /** Authored response constrained by IMG_6756 T04 and the 6690–6701 transit stills.
         * Off-axis free-button strain was never measured on a selector; keep it on the bar.
         * The held height stays below T04's approximately 1.23-bar-height sequence envelope.
         * Rates are deliberately not described as fitted Apple timing. */
        val CalmIndependent = GlassPoseSpec(
            centreOmega = 24f, spineOmega = 30f, spineZeta = 0.78f,
            // Loosen shape recovery without speeding up the centre or increasing peak stretch.
            // The original resting-tap stills include a compressed arrival before settling.
            // IMG_6698 spatial midpoint: about328px wide and172px high. A faster transit
            // pressure response adds cap width too; retain the earlier0.36 spine gain so
            // restoring height does not over-stretch the silhouette. This is a spatial fit,
            // not identification of the untimed original's spring frequency.
            tapSpineOmega = 26f, tapSpineZeta = 0.45f, tapElongationSlots = 0.36f,
            tapReferenceSpeed = 10f, spineReleaseOmega = 22f,
            pressureOmega = 22f, pressureFallOmega = 14f, formRiseOmega = 30f,
            tapPressureOmega = 45f,
            heldHeightRatio = 1.183f, heldReferenceSpeed = 12f,
            // IMG6735:314x142 selector inside186px bar. The old .10 contraction could
            // never reach its flattened shape; .45 spine gain simultaneously grew too wide.
            // These gains/rates define a spatial envelope, not measured finger timing.
            elongationSlots = 0.28f, squeeze = 0.47f,
            pullStrainPerDp = 0f, pullPressurePerDp = 0f, pullFollow = 0f,
            endTravelCapRatio = 0.025f, graspOmega = 40f,
            maxAccommodationSlots = 0.15f,
            travelOnly = true,
            releaseTravel = true,
            tapRecoilArea = true,
            heldTravelPressureOmega = 60f,
            tapSpineLimitSlots = 0.45f,
        )

        /** Coupled-area development preset; independent reference retained for comparison.
         * Spatial/cadence regressions are not proof of full iOS contour or timing parity. */
        val CalmVolume = CalmIndependent.copy(
            tapAreaGain = .51f,
        )
        val CalmEndpoint = CalmVolume.copy(releaseImpactGain = 2.25f)
        /** The 2026-10-12 Calm release: endpoint speed converted into cap growth. Retained for
         * comparison. The 2026-10-13 continuous side-by-side against video2 shows iOS landing
         * as a wide, flattened capsule against the wall, not the tall circle this produces. */
        val CalmImpact = CalmEndpoint.copy(releaseImpactGain = 4f, releaseEdgeAnchor = true,
            releaseRecoveryOmega = 14f, tapShortTripRate = .75f, tapAppearanceArea = .44f,
            tapAppearanceSpine = .13f, tapAppearanceFallOmega = 45f)
        /** The 2026-10-13 Calm, retained for comparison. Changes from [CalmImpact], each from the 2026-10-13 continuous
         * comparison with video2 (review/atlas/reference-replay-2026-10-13), all authored:
         * - no impact area exchange; thrown lenses stay formed while travelling;
         * - grasp 120/s (was 40): the lens stays under the finger through fast reversals;
         * - held formation rises at 50/s (taps keep 30/s): a hold forms in about 80 ms.
         * Held stretch and squeeze are unchanged: larger gains reproduced the reversals but broke
         * IMG6735's measured flattened pair (314 x 142 px) on the five-tab bar. */
        val CalmFreeLanding = CalmImpact.copy(releaseImpactGain = 0f, releaseEdgeAnchor = false,
            releaseRecoveryOmega = 0f, releaseFormationSpeed = 3f, graspOmega = 120f,
            heldFormRiseOmega = 50f)
        /** The first two-edge Calm (14 Oct 2026), retained for comparison: [CalmFreeLanding] with a wall at the bar's end and the two-edge landing
         * ([releaseTrailingEdge]). Trailing-edge rate 13/s, critically damped, authored against
         * the measured consecutive landing widths (241 -> 285 px; rms 3.4 / 3.2 px right / left on
         * the test throw; 12 and 14/s gave 4.0 / 7.3);
         * 2026-10-14 pass in review/atlas/reference-replay-2026-10-13. */
        val CalmCriticalLanding = CalmFreeLanding.copy(releaseTrailingEdge = true, releaseRecoveryOmega = 13f)
        /** The 14 Oct 2026 wall-landing Calm, retained for comparison: [CalmCriticalLanding] whose trailing edge travels on to the wall
         * underdamped (9/s, damping .3) and keeps a tenth of its speed once its leading edge meets the end, then
         * recovers on the 13/s critical spring. Authored against nine right-wall landings of
         * video2 (trailing edge on a clear row, 2026-10-14 pass, finger leading the ink by 33 ms):
         * rms 4.9 px against 15.4 for [CalmCriticalLanding]; the 9.9 s landing's trailing edge
         * passes its rest by 33 px against iOS's 41 (was 12). Its
         * formed lens presses up to .35 bar heights past the end ([releaseWallGive]), as iOS's clear
         * lens does, which also covers the bar/search fusion neck while the lens is there. */
        val CalmWallLanding = CalmCriticalLanding.copy(releaseTrailingInOmega = 9f, releaseTrailingInZeta = .3f,
            releaseTrailingCarry = .1f, releaseWallGive = .35f, releaseTrailingStiffening = .5f,
            releaseStillHoldSeconds = .18f)
        /** Current Calm: [CalmWallLanding] with the shape, height and landing of iOS's held lens.
         *
         * Travelling lens (26 December, supersedes the travel strain of 14 October): iOS's lens hardly changes when it
         * is dragged along the bar, however fast. Its outline fitted on 22 clean frames of a scrub at up to 5 px/ms
         * (docs/2 19.4-21.9 s): 364 x 189 px while it runs, 350 x 204 at each turn, 350 x 220 at rest. Ours was
         * 390-430 x 146-168 there. The 458 x 145 px that strain (.6, 10/s) was fitted to, at 19.0 s, is a lens whose
         * middle stands 6-12 px below the bar's (18.89-19.10 s; the bar itself does not move), and it is as flat at the turn, at under
         * 1 px/ms: six later turns as slow have it level and 201-206 px tall. So speed is not what flattens it, and the strain is off.
         * What lowers it cannot be read from the recordings (they do not show the finger), nor how a lens
         * should answer a finger below the bar. The squeeze, the elongation and
         * the spine's rate are fitted to those frames and to the slower drag below (width 58 -> 10, height 44 -> 7 px rms).
         *
         * Slower drags (26 December): iOS's light lens crosses its bar at 2.3-3.5 slots/s 361-363 px wide and 208-211 tall
         * (IMG_7049 37.2-37.5 s; 351 x 220 at rest, 339 x 231 against the end wall). Ours was 342 x 201-203 there: the squeeze, which
         * takes width as well, came in ahead of the elongation. Fitted together over both recordings: squeeze .14, half of it at 4 slots/s
         * with exponent 2 (was .11, 2 and 4); elongation .097 slots, half of it at 3.1 slots/s and no longer behind the squeeze's gate
         * (was .084, 3.4); spine 18/s (was 22.5). Over 63 frames of that drag 5.4 px rms wide and 2.7 tall (was 10.8 / 3.7).
         *
         * Height (26 December): 2 slots/s already take 10-13 px off iOS's lens, and it comes back past its height: 207 -> 225 ->
         * 219 px at LOLL8185 21.4-22.1 s, 209 -> 225 -> 221 at 23.4-23.9 s, well away from either end. So it is the
         * height's own spring (18/s, damping .4, authored: 2.9 px rms over 243 frames, was 3.5; a softer 14/s and .3 overshot to 1.24 of
         * the bar, iOS 1.21), not the end wall's.
         *
         * Landing (26 December): iOS's trailing edge passes its rest by 31-38 px over the throws of docs/2 at either end; ours
         * passed by 42-43 after nearly all of them, now 39-41 (36-38 is in reach, but then docs/2 2.22 and 4.26 s narrow too slowly by
         * up to 9 px). With the lens at its right width the edge arrived too early as well. The
         * cap, carry and rates were fitted to sixteen throws (2-6 px rms on all but three quick ones, which stay 9-16), the
         * squash to the pill's height after eight at the left end (4-8 px rms on seven of them). A lens let go while it moves onto a middle tab
         * now lands the same way: at docs/2 6.79 s iOS's trailing edge passes its rest by 17 px and is home after 0.6 s,
         * the leading one by 18 px at once; ours ran on a slow centred spring (18.7 / 14.2 -> 9.0 / 3.8 px rms).
         * There iOS's lens is 181 px tall at the lift, 164 at 0.12 s, 173 at 0.25-0.33 s and 157-159 from 0.6 s on, inside the 186 px bar
         * throughout: the same squash. Without it ours grew from 193 to 204 as the drag's squeeze ended and was over the bar for
         * 0.3 s. [releaseSquashMiddle] 4 is fitted to that one landing, let go
         * at 2.5 slots/s (18.5 -> 4.4 px rms); that slower and faster ones take the same is authored.
         *
         * The held lens's outline (#93, 2026-10-26): a squircle blend of .7 toward n = 3, authored
         * against IMG_6756 35.5 s. The lens's width at each depth below its crown (0-12 px) moves from
         * 27.5 to 7.1 px rms against iOS (4.5 px below the first 2 px); a full blend (1) gives
         * 9.2 / 8.9, n = 2.5 or 3.5 are worse. Replays: .local/sxs/sqfit.sh, sqscore.py.
         *
         * Tap lens formation (#120, 1 November): a moving unheld selector forms fully (formFromMovement 1,
         * rising at 75/s) so a tap rises toward iOS 27's lens. Scored by replay against JGEY2190 and docs/1:
         * tap arrival stays within 51 ms rms of iOS (main 39); the 44/s tap spring and full-rate short
         * trips of the first candidate arrived 30-135 ms early (104 ms rms) and were dropped.
         *
         * Hold growth (20 November): a hold's formation rises at 40/s (was 26) and its body grows with it
         * ([heldGrowthOmega] 120). Measured on IMG_6756's three still holds (34.6, 37.0, 39.4 s): iOS's lens stands
         * proud of its bar from 167 ms after the touch and is full by 250-300 ms, with its fill at 38 / 43 / 46 / 49
         * levels at 167 / 183 / 200 / 217 ms; at 26/s with the body following at [pressureOmega] 22 ours stood proud
         * from 300 ms and was full by 433, its fill at 37 / 39 / 43 / 44. Both rates are authored.
         *
         * Drag shape (24 November): the held lens's strain and squeeze take the speed term gated by
         * `s^4 / (2^4 + s^4)` (since 26 December `s^2 / (4^2 + s^2)`, see above), so a slow drag leaves the lens
         * its full height. Measured on LOLL8185 21.2-22.6 s with the finger taken from the lens's own rim
         * (`fb-s-drag2`; iOS's lens there moves at 1.1-1.3 slots/s after one stroke of about 3.8): its lens-plus-bar
         * height reads 214 / 208 / 212 / 216 / 222 / 226 / 226 / 223 / 220 at 21.3 ... 22.1 s, a dip on the stroke and
         * full height on the slow run, at a width of 347-352 px throughout. The controller's own height, replayed:
         * ungated 216 / 216 / 210 / 209 / 211 / 213 / 214 / 214 / 214 (the slow run stays squeezed by 5 px), gated
         * 218 / 219 / 213 / 213 / 215 / 217 / 218 / 219 / 219. The 19.0 s fling of docs/2 was unchanged then (.788 of the bar
         * against .786; iOS .755). iOS's rebound to 226 after the stroke is not modelled. Authored gate.
         *
         * Lens outline (24 November, supersedes #93's squircle): the held lens is close to the capsule again.
         * Its outline read all round on eleven frames of two recordings, still and dragged (LOLL8185 21.8-26.4 s,
         * IMG_6756 35-51 s: both ends row by row, top and bottom): a capsule fits iOS within 0.7-1.4 px rms with the
         * height the top and bottom rims give (216-229 px); the superellipse fits worse (1.1-1.9 px, n 2.6-2.8) and
         * needs a lens 4-5 px taller than it is. Ours at .7 toward n = 3 stood 6 px outside iOS's outline 45 degrees
         * round each end, and the bar's edge seen through it took a shoulder there. #93 scored the width of the first
         * 12 px under the crown on one frame of a hold on the last tab (IMG_6756 35.5 s), where iOS's lens is 20 px
         * wider than ours; the squircle made up that width, not the outline.
         *
         * Crown (25 December, #238): the capsule's crown was flat where iOS's is bowed. Column by column over 57 frames of three
         * still holds (LOLL8185 24.25-24.7 and 26.4-27.2 s, IMG_6756 47.0-47.6 s) iOS's top and bottom rims fall 0.2 / 0.6 / 1.1 /
         * 1.8 px by 24 / 48 / 60 / 72 px from the middle, where a capsule stays flat for 60: a flat run (within a pixel of the
         * crown) of 137 px, ours 163. A blend of .4 toward n = 2.7 gives 0 / 0.2 / 1.0 / 1.1 and 143. The ends move about a pixel. iOS's
         * lens is 350 px wide in those holds, ours was 343: [heldSpineGrow] adds the difference.
         * Those are the outline's own figures; rendered at LOLL8185 24.4 s the flat run is 148 px (was 163) and the width 347
         * (was 339), iOS's 137 and 349.
         *
         * End wall for a held lens (27 December): [endTravelCapRatio] .08, was .40. Measured with a recorded finger held 145 px
         * past either end tab of the Clock bar and 110 px past the Phone bar's last: iOS's lens stands about 15 px further out
         * than on the tab, .08 of the bar's height, and 0.7 s after the finger stops it is as wide as in any hold (356-359 px
         * of 357, 347 of 346). It is narrower only while it stops, 305-315 px, which is [heldRecoilGain]. The .40 and
         * a wall that took the excess off the width were fitted on 24 November to JGEY2190 11.4-12.5 s, whose finger is not
         * known: that clip shows the squeeze of a stop (333 x 246 px), and ours held it for as long as the finger stayed, cutting
         * the selected label. [heldEndWallReach] .20, [heldEndWallKnee] .02 stay as a limit; a resting lens does not reach it.
         *
         * No widening between tabs (25 December, #247 row of #95): [maxAccommodationSlots] 0, was .15. A finger that slows
         * between two tabs no longer widens the lens over both. Measured on LOLL8185 24.1-25.1, 26.5-27.0 and 31.0-32.1 s and
         * IMG_6756 42.5-43.0, 44.9-45.9 and 46.7-47.0 s: iOS's lens keeps one width there, the part standing over the bar
         * 199-207 px, where ours went to 280-288. The .15 came from two five-tab clips read as about 1.73 slots between
         * tabs, a width a lens of iOS's one size already has on five tabs.
         *
         * Width of a held lens under a moving finger (27 December, #247): [heldRecoilGain] 1.45, [heldRecoilOmega] 13.7,
         * [heldRecoilZeta] .65, [heldRecoilFollow] 8.5, [elongationSlots] .097 -> .053, [heldElongationSpeed] 3.1 -> 2.5. Fitted
         * together to two sets of recordings. Finger recorded (clock-held-dark, phone-drag-light, iOS 27.4): the width over seven
         * holds with strokes at 120 to 2500 px/s, 3 px rms (8 before); after a stop at 1700-2500 px/s the inner end runs 39-47 px
         * past its place. Finger inferred: video2's scrub (iOS 26), 7.5 px rms where the lens turns ten times and stays
         * 346-368 px wide, and IMG_7049's drag at 2.4-3.2 slots/s, 359-365 px (iOS 361-363). The height a stop adds is
         * [HELD_RECOIL_RISE]: iOS 13 to 34 px over five stops at an end, 20 on average; ours 19.
         *
         * A press on the selected tab (27 December, #247): [selectedPressSeconds] .045, [selectedPressStiffness] 900,
         * [selectedTapSeconds] .225, [selectedTapFormation] .8. Measured on clock-held-dark, its repeat, clock-short-dark, its repeat
         * and phone-drag-light: the bar is half swollen 78-107 ms after the touch (ours 162-170), the lens half as bright at
         * 78-103 (ours 125). A 61 ms tap gets a lens too: .75-.8 of a hold's brightness, 10-12 px over each edge of the bar
         * where a hold has 17, from about 0.1 to 0.27 s. How the phone's clock lies on the touch log is known to about 15 ms, and
         * a constant delay from touch to screen not at all.
         *
         * A lens let go far from an end tab is carried there whole (27 December): [releaseCarriedWidth] .35, was off. Authored
         * inside a measurement: iOS's held lens is 336-364 px wide as nine throws of docs/2 are let go (mean 353), its pill 285, so
         * .27-.42 bar heights wider. Of .20, .36 and .50, .36 suited 8.62 and 10.99 s best. After the lifts at 8.62,
         * 10.99, 14.86, 15.77 and 16.74 s iOS's lens stays 365-407 px wide for about 0.1 s; ours closed at once, to 280-350,
         * its trailing edge 20-80 px ahead. That it lasts until the leading edge meets the end is authored. */
        val Calm = CalmWallLanding.copy(maxAccommodationSlots = 0f,
            heldReferenceSpeed = 8f, heldShapeReferenceSpeed = 4f, heldShapeSpeedPower = 2f, heldShapeGateOnly = true,
            squeeze = .14f, elongationSlots = .053f, heldElongationSpeed = 2.5f, spineOmega = 18f, spineZeta = 1f,
            heldHeightOmega = 18f, heldHeightZeta = .4f,
            heldSquircle = .4f, squircleExponent = 2.7f, heldSpineGrow = .019f,
            endTravelCapRatio = .08f, heldEndWallReach = .20f, heldRecoilGain = 1.45f,
            releaseTrailingCap = 1.75f, releaseTrailingCarry = .67f, releaseCarriedWidth = .35f, releaseTrailingInOmega = 7.4f, releaseTrailingInZeta = .34f,
            releaseRecoveryOmega = 13.8f, releaseMiddleLanding = true, pressureFallOmega = 9.7f, heldRimFringe = .4f,
            releaseSquash = 15f, releaseSquashHeld = 7.2f, releaseSquashMiddle = 4f, releaseSquashOmega = 12.6f, releaseSquashZeta = .55f,
            formFromMovement = 1f, formRiseOmega = 75f,
            pressFormation = 0f, holdThresholdSeconds = .110f, heldFormRiseOmega = 40f, heldGrowthOmega = 120f,
            tapAreaGain = .60f, tapAppearanceArea = .53f, tapAppearanceFallOmega = 33f, tapDistanceLaw = true,
            releaseStillHoldSeconds = 0f, releaseStillFadeOmega = 36f, releaseMovingFadeOmega = 20f, tapLongTripRate = 1.2f, tapFarTripRate = 1.1f, tapClockSlotDp = 262f / 3f, tapEndWallReach = .068f, tapEndWallKnee = .015f, tapEndWallBulge = .20f, tapSpineFallOmega = 15f, tapRecoilGain = 1.9f, tapKeepsFormedLens = true, barPressDelaySeconds = .075f, barPressStiffness = 1700f, selectedPressSeconds = .045f, selectedPressStiffness = 900f, selectedTapSeconds = .225f, selectedTapFormation = .8f, heldInkLift = 22f / 255f, selectionHaptics = true, hoverScale = 1.06f)
    }
}

/**
 * Calm held pressure from a measured height ratio, section 8.3.
 *
 * The ratio is against the **bar's** height, and the reference body is not the bar, so the log
 * has to be taken on the ratio of the two actual heights. `log(1.13)` alone would only be right
 * if the resting body were exactly as tall as the bar, which it is not.
 */
internal fun poseHeldPressure(heldHeightRatio: Float, barHeight: Float, referenceHeight: Float): Float {
    if (referenceHeight <= 1e-4f || barHeight <= 1e-4f) return 0f
    return kotlin.math.ln((heldHeightRatio * barHeight) / referenceHeight)
}

/** Which of the controller's states owns the body right now. */
internal enum class GlassPoseMode { Rest, TapTransit, PressPending, Held, Released }

/**
 * A tapped control's bubble on its way: flatter while it brakes and taller while it gathers speed, by the square of how hard, and longer or shorter by a fifth
 * of that. One law fitted to iOS 27's segmented
 * control (30 single pictures of taps in Settings, 27.4, read against the share of the way, which needs no clock) and to five filmed taps of its switch
 * (30 December): 2.6 px rms of 171 in the segment's height all the way, 2.0 px of 115 in the switch's, whose lens stands
 * over its track for 303 ms (filmed 283 to 300). [LIFT_FLAT] is for a braking in held
 * heights a second squared; [LIFT_FLAT_MOST] is authored; a throw and a segment's first 35 ms come near it. When a tapped bubble starts down is [GlassPoseSpec.liftLanding].
 */
private const val LIFT_FLAT = 2.53e-5f
private const val LIFT_FLAT_MOST = .3f
private const val LIFT_FLAT_OMEGA = 46f
private const val LIFT_LONGER = .2f

/** Tolerance, in seconds, for a frame boundary to count as on the fine (1/960 s) substep grid. */
private const val FINE_GRID_NOISE = 2e-5f

/** Frames shorter than this (presentation above 66 Hz) carry their fine-substep remainder to the next frame. */
private const val FINE_CARRY_MAX_FRAME = 0.015f

/** Shorter intervals (above 250 Hz) are wake-up or catch-up slices, not a presentation cadence, and never carry. */
private const val FINE_CARRY_MIN_FRAME = 0.004f

/**
 * The pose selector controller: one persistent body, its pose states, and the rules that decide
 * what it is doing.
 *
 * It owns no Compose state and no pointer plumbing. The adapter feeds it timestamped pointer
 * facts in the bar's frame and reads [frame] back each displayed frame.
 *
 * ## The body
 *
 * A capsule whose **spine is a vector**: the rendered body is the hull of two discs of radius
 * `r e^p` at `c ± L(cos θ, sin θ)`. Motion lengthens the spine along the motion and the caps
 * keep their curvature — this is what the recording's tap-transit pill does (it spans origin and
 * destination at the same height, then contracts from the back), and what the previous
 * trace-free strain could not do (it had to lower the height to widen the body, and could reach
 * +17 % at most). Pressure `p` scales the whole body isotropically and is what a hold does;
 * a strong held pull subtracts from it, which is 6735's flattening.
 *
 * - **Held mode has no resting-bar contact at all.** A held body may protrude. It is not
 *   *required* to: 6717 and 6721 are taller than the bar while the hard-pulled 6735 is shorter.
 * - **Movement in any direction** orients the spine; there is no privileged axis, and the
 *   double-angle representation means no orientation flip at a reversal.
 * - **Accommodation, pressure and elongation are separate**, and are reported separately, so a
 *   total width is never clamped as a proxy for controlling one of them.
 */
/** Height of a Calm tap's bubble in flight over its bar's height (measured, see its use). */
internal const val GlassTapBubbleHeightShare = 1.013f

internal class GlassPoseController(
    var spec: GlassPoseSpec = GlassPoseSpec(),
) {
    // ------------------------------------------------------------------ pose state

    private val pose = GlassPose()
    private val velocity = GlassPose()
    private val equilibrium = GlassPose()

    /** The live pose map, rebuilt once per substep and shared by everything that reads geometry. */
    val frame = GlassPoseFrame()

    private var reference = GlassReference(1f, 1f)
    private lateinit var bar: GlassSelectorBar

    var mode: GlassPoseMode = GlassPoseMode.Rest
        private set
    var motionEnabled: Boolean = true
    var started: Boolean = false
        private set

    /** 0 the flat resting inset, 1 the fully formed held material. */
    private val form = GlassSpring()
    /** What a control's bubble has grown, as a share of what it grows by ([GlassPoseSpec.liftOmega]); past 1 and under 0 for a moment. */
    private val lift = GlassSpring()
    private val lifts: Boolean get() = spec.liftOmega > 0f
    /** The part of the pressure and of the half-spine that is [lift]'s, with their speeds. */
    private var liftP = 0f
    private var liftPVelocity = 0f
    private var liftDx = 0f
    private var liftDxVelocity = 0f
    /** How much flatter a bubble on its way is, as a share of its height ([LIFT_FLAT]); under 0 it is taller. */
    private val liftFlat = GlassSpring()
    /** The way of the trip that keeps it up, px; 0 for none. */
    private var liftTrip = 0f
    /** Whether the next trip is one a finger asked for. Only such a one lifts a control's bubble; a value the app sets moves a plain thumb. */
    var liftsTrips = true
    val formation: Float get() = form.value.coerceIn(0f, 1f)
    private val transit = GlassSpring()
    /** Tap pigment/ink response; not held formation, bar growth, band optics or pointer ownership. */
    val transitAppearance: Float get() = transit.value.coerceIn(0f,.95f)
    private var tapFormedLatch = false
    /** The current trip started below half formation or has fallen below it since: only then may it set the latch (#70). */
    private var tapFormedArmed = false
    /** [GlassPoseSpec.tapKeepsFormedLens]: the tap in transit formed the selector past half, and has not settled. Optics only. */
    val tapFormed: Boolean get() = tapFormedLatch && (transit.value > 1e-4f || form.value > 1e-3f)
    private var holdFormedLatch = false
    private var holdFormedAt = 0f
    /** #103: a hold formed the selector past half and has not yet let it go; keeps the lens's identity through release. Optics only. */
    val holdFormed: Boolean get() = holdFormedLatch
    /** #103: a formed hold is releasing back to rest, so its rim dispersion can taper smoothly with formation. Optics only. */
    val holdReleasing: Boolean get() = holdFormedLatch && mode == GlassPoseMode.Released && releasedFromHold
    /** A formed hold let go while it travelled, still landing: iOS draws the ink out to the lens's rim then, and never after a still release (#111 item 125). Optics only. */
    val flickLanding: Boolean get() = holdReleasing && !releasedStill
    /** #103: a held lens's fill, lean and reach, tracking [formation] while held and falling at [HOLD_LOOK_FALL_OMEGA] after release. */
    private val holdLookSpring = GlassSpring()
    /** #103: a released hold's chromatic rim decay, tracking [formation] while held and falling at [HOLD_RIM_FALL_OMEGA] after release. */
    private val holdRimSpring = GlassSpring()
    /** The formation a held lens's fill follows: [formation] or, after a hold release, the slower fall. */
    val holdLook: Float get() = max(formation, holdLookSpring.value.coerceIn(0f, 1f))
    /** The rim-dispersion scale for a released hold, falling at iOS's measured rim rate (64/s). */
    val holdRim: Float get() = holdRimSpring.value.coerceIn(0f, 1f)
    /** How far the held lens's rim split stands toward its travelling value without moving ([GlassPoseSpec.heldRimFringe], #107). */
    val holdFringe: Float get() {
        if (spec.heldRimFringe <= 0f || !holdFormedLatch) return 0f
        val settled = smoothstep(HOLD_FRINGE_KEEP, HOLD_FRINGE_SETTLED, now - holdFormedAt)
        return formation * (HOLD_FRINGE_START + (spec.heldRimFringe - HOLD_FRINGE_START) * settled)
    }
    private val holdFringeSettling: Boolean
        get() = spec.heldRimFringe > 0f && mode == GlassPoseMode.Held && holdFormedLatch && now - holdFormedAt < HOLD_FRINGE_SETTLED
    /** [holdLook] for accessory lean and reach: active while held or released, 0 for taps (#107, #103). */
    val holdLean: Float get() {
        val gate = mode == GlassPoseMode.Held || mode == GlassPoseMode.Released
        return max(if (gate) formation else 0f, holdLookSpring.value.coerceIn(0f, 1f))
    }
    private val travel = GlassSpring()
    /** How fast a held lens is travelling, 0 to 1 on the held speed curve; 0 when not held.
     * Optics only: drives the rim mirror of a moving held lens, never geometry or ownership. */
    val heldTravel: Float get() = travel.value.coerceIn(0f, 1f)
    private val tapArea = GlassSpring()
    /** The held travel that drives [GlassPoseSpec.heldTravelStrain], filtered at its own rate. */
    private val strainDrive = GlassSpring()
    /** Sign of the held lens's last horizontal travel, and the time since it last reversed (#119). */
    private var heldTravelDirection = 0f
    private var reversalInterval = 1f
    private var tapAreaActive = false
    private var tapStartX = 0f
    private var tapDistance = 0f
    /** Monotonic clear floor carried across a mid-flight retarget so a clear bubble never flashes dark. */
    private var tapClearFloor = 0f
    /** Initial horizontal catch-up distance when a remote-tab press becomes a hold; blends grasp stiffness smoothly. */
    private var holdCatchUpDist = 0f
    /** The spine this tap would have had without the end wall, read by the transit appearance once the wall
     * has engaged ([tapWallEngaged]); otherwise a copy of the real spine. */
    private var tapFreeDx = 0f
    private var tapFreeDxVelocity = 0f
    private var tapWallEngaged = false
    /** What [applyHeldEndWall] took from the free held pose in the last step; given back before the next one, so
     * the springs and the grasp only ever see the free pose. */
    private var heldWallCx = 0f
    private var heldWallDx = 0f
    private var heldWallP = 0f
    /** [GlassPoseSpec.heldRecoilGain]: the trailing end's offset along the bar, the smoothed finger that drives it, and the
     * way the lens moves (-1..1), which tells a wider lens from a narrower one. */
    private val heldRecoil = GlassSpring()
    private val heldFollow = GlassSpring()
    private var heldFollowing = false
    private var heldSide = 0f
    /** The recoil's part of the pose, in the last step; always given back before the next one. */
    private var recoilCx = 0f
    private var recoilDx = 0f
    private var recoilP = 0f
    /** The finger's last speed one way, slots per second, fading once it rests; and how far a turn has calmed the recoil, 0 to 1. */
    private var heldRun = 0f
    private var heldTurning = 0f
    /** The finger went down on the selected tab, with the lens at rest there ([GlassPoseSpec.selectedPressSeconds]). */
    private var selectedPress = false
    /** The tab a short tap on the selected tab lets go to once [GlassPoseSpec.selectedTapSeconds] is over; -1 for none. */
    private var lateRelease = -1
    /** How long a still finger waits here before it is a hold. */
    val holdAfterSeconds: Float
        get() = if (selectedPress && spec.selectedPressSeconds > 0f) spec.selectedPressSeconds else spec.holdThresholdSeconds
    /** [GlassPoseSpec.barPressDelaySeconds] and [GlassPoseSpec.barPressStiffness] for the press under way. */
    val barPressDelay: Float get() = if (selectedPress && spec.selectedPressSeconds > 0f) 0f else spec.barPressDelaySeconds
    val barPressRate: Float get() = if (selectedPress && spec.selectedPressSeconds > 0f) spec.selectedPressStiffness else spec.barPressStiffness
    /** [GlassPoseSpec.tapRecoilGain]'s spring, in px; what of it the last step applied to the pose, given back before the
     * next one so the tap's springs only see the free pose; and the direction of the trip it belongs to. */
    private val tapRecoil = GlassSpring()
    private var tapRecoilTake = 0f
    private var tapRecoilSide = 1f
    /** The running trip was started by a press, and how long that press lasted once it lifted: a quick tap's lens keeps
     * its pill's height ([GlassPoseSpec.tapDistanceLaw]). */
    private var tapPressed = false
    private var tapPressSeconds = 0f
    /** Wall-compression cushion (0 away from the end walls, rising toward 1 when compressed against one), driving a
     * non-oval superellipse crown on wall-compressed holds while keeping free drags/holds as a pure capsule. */
    private val wallCushion = GlassSpring()
    private var wallCushionLast = 0f
    /** Peak wall compression remembered for the return rebound (~4-5 px taller for ~0.15 s leaving the wall). */
    private var wallRebound = 0f
    /** Dimensionless wall compression from the last step, 0..1. */
    private var wallCompression = 0f
    internal val wallCompressionAmount: Float get() = wallCompression

    /** Superellipse blend for [frame]: [GlassPoseSpec.heldSquircle] away from the wall, rising toward 0.85 under wall compression. */
    val squircle: Float
        get() {
            val f = formation
            val base = spec.heldSquircle * f
            if (!(spec.heldEndWallReach >= 0f)) return base
            val cushion = wallCushion.value.coerceIn(0f, 1f) * f
            return base + (WALL_CUSHION_SQUIRCLE - base).coerceAtLeast(0f) * cushion
        }

    /** [GlassPoseFrame.wallShare] for [frame]: the wall cushion on a formed lens. */
    val wallShare: Float
        get() = if (spec.heldEndWallReach >= 0f) wallCushion.value.coerceIn(0f, 1f) * formation else 0f

    /** Superellipse exponent for [frame]: [GlassPoseSpec.squircleExponent] away from the wall, blending to 3.4 under wall compression. */
    val squircleExponent: Float
        get() {
            if (!(spec.heldEndWallReach >= 0f)) return spec.squircleExponent
            val c = wallCushion.value.coerceIn(0f, 1f)
            return spec.squircleExponent + (WALL_CUSHION_EXPONENT - spec.squircleExponent) * c
        }
    private var releaseImpactActive = false
    /** The side a two-edge landing leads with: the bar's end on an end tab, the way the lens moves on a middle one. */
    private var landingDirection = 1f
    /** The hold has grown the lens to its height, so [GlassPoseSpec.heldHeightOmega] owns it. */
    private var heldGrown = false
    private val releaseEdge = GlassSpring()
    private val releaseTrail = GlassSpring()
    /** The landing's impact has taken the trailing edge's speed ([GlassPoseSpec.releaseTrailingCarry]). */
    private var releaseTrailImpact = false
    private var releaseSquashed = false
    /** [GlassPoseSpec.releaseSquash]'s spring, in log-radius, and what of it [pose] carries since the last step. */
    private val releaseSquash = GlassSpring()
    private var releaseSquashP = 0f
    private var releaseSquashV = 0f
    /** How fast the lens was travelling when it was let go, in slots per second ([GlassPoseSpec.releaseTrailingCap]). */
    private var releaseLiftSlots = 0f
    private var releaseEdgeActive = false

    // ------------------------------------------------------------------- the clock

    /** Seconds since the controller's own origin. Only differences matter. */
    private var now: Float = 0f

    /** Presented-frame time not yet integrated: a frame ends on a whole fine substep and carries the rest, so the
     * coupled tap takes the same substep sequence at every presentation cadence. Always zero off that path. */
    private var stepDebt: Float = 0f
    private var lastFrameTime: Float = Float.NaN
    private var lastFrameInterval: Float = Float.NaN
    private var pressStart: Float = 0f
    /** Where the finger went down: the grasp a hold takes is of the material touched there. */
    private var downX: Float = 0f
    private var downY: Float = 0f
    /** Whether the DOWN landed on the body as it was then, before any press growth. */
    private var downOnBody: Boolean = false
    private var pressEligible: Boolean = false
    private var pointerDownActive: Boolean = false
    private var lastSampleAt: Float = 0f

    // -------------------------------------------------------------------- the grasp

    /**
     * The material point the pointer owns, as an offset from `c` in rendered px **at unit
     * pressure**: its rendered position is `c + e^p o`. Stationary growth therefore scales the
     * body around the finger and the touched point does not slide (the section 13 gate). Set at
     * real acquisition, never on a pending DOWN.
     */
    private var graspQx: Float = 0f
    private var graspQy: Float = 0f
    private var hasGrasp: Boolean = false
    /** The finger's y when the grasp was taken: the off-axis pull is measured from here. */
    private var graspY0: Float = 0f
    /** Accommodation dwell: how long the finger has been slow, and whether it has engaged. */
    private var slowFor: Float = 0f
    private var accommodating: Boolean = false
    /** Whether the current release came from a hold (a body outside the bar) or a mere press. */
    private var releasedFromHold: Boolean = false
    private var releasedAt = 0f
    private var releasedStill = false
    /** The rendered grasp position and its velocity: one fast response, not a chain of filters. */
    private val graspX = GlassSpring()
    private val graspY = GlassSpring()
    /** The raw pointer in the bar frame, and its measured velocity on the event clock. */
    private var pointerX: Float = 0f
    private var pointerY: Float = 0f
    private var pointerVx: Float = 0f
    private var pointerVy: Float = 0f
    private var lastPointerX: Float = 0f
    private var lastPointerY: Float = 0f
    private var lastPointerTime: Double = 0.0
    /** The newest pointer event's own timestamp, seconds, in the host's pointer clock. */
    internal val lastPointerSeconds: Double get() = lastPointerTime
    internal val hasPointerClock: Boolean get() = hasPointerTime
    private var hasPointerTime: Boolean = false
    private var pointerClockOrigin: Double = 0.0
    private var pointerSimulationOrigin: Float = 0f
    /** Filtered acceleration, in px/s^2, filtered in **seconds** and not in event count. */
    private var accelX: Float = 0f
    private var accelY: Float = 0f
    private var lastVx: Float = 0f
    private var lastVy: Float = 0f

    // -------------------------------------------------------------------- selection

    /** Navigation intent, kept separate from the visible geometry as section 5 requires. */
    var restIndex: Int = 0
    /**
     * The index the host asked for, unclamped. A selection can arrive before the bar that holds
     * it (a tab added and selected in one update): clamped against the old count it would rest on
     * the wrong tab once the new bar attaches, so the rebase clamps this against the new one.
     */
    private var requestedIndex: Int = 0
        private set
    var interactionId: Int = 0
        private set

    // ----------------------------------------------------------------- accommodation

    private var itemLeft: FloatArray = FloatArray(0)
    private var itemRight: FloatArray = FloatArray(0)
    private var itemCentre: FloatArray = FloatArray(0)
    private var inkHalfHeight: Float = 0f
    private var admitted: Int = -1
    private var admittedNeighbour: Int = -1

    /** Reported separately, never folded into one number: section 9. */
    var accommodationDemand: Float = 0f
        private set
    var pressureLog: Float = 0f
        private set
    /**
     * The elongation, dimensionless: how much the rendered half-spine exceeds the resting body's
     * own `a`, over the resting body's half width. Zero for a calm hold, however large it has
     * grown; positive in transit or under a moving finger.
     */
    var strainMagnitude: Float = 0f
        private set
    /** The same elongation in px, for the tests that compare against slots. */
    var elongationPx: Float = 0f
        private set
    /**
     * The end asymmetry along the travel axis, **in px**: the taper scaled by the body's own
     * reach, so it is the same kind of quantity the two-disk body reported as a radius
     * difference and one test can gate both paths.
     */
    val taperX: Float get() = pose.kx * frame.maxAbsZ

    // --------------------------------------------------------------------- contact

    /** Contour samples, allocated once. */
    private val contour = FloatArray(CONTOUR_SAMPLES * 2)
    /** True when the last contact solve could not find a feasible state. Disclosed, never hidden. */
    var contactFailures: Int = 0
        private set
    var solverFailed: Boolean = false
        private set

    private val scratchZ = FloatArray(2)
    private val scratch = FloatArray(2)
    private val query = GlassPoseQuery()

    // ------------------------------------------------------------------- lifecycle

    fun attach(
        bar: GlassSelectorBar,
        itemBounds: FloatArray?,
        itemCentres: FloatArray?,
        inkHalfHeight: Float = this.inkHalfHeight,
    ) {
        val first = !this::bar.isInitialized
        // A track without stops that gets longer or shorter in a hold, as a slider beside its own growing number does: the hold goes on, and
        // the next move takes the bubble to where its value is now.
        val goesOn = !first && !bar.restAt.isNaN() && this.bar.sameButForWidth(bar) &&
            (mode == GlassPoseMode.Held || mode == GlassPoseMode.PressPending)
        val relayout = first || !this.bar.sameFrameAs(bar) && !goesOn
        this.bar = bar
        if (this.inkHalfHeight != max(inkHalfHeight, 0f)) accommodationValid = false
        this.inkHalfHeight = max(inkHalfHeight, 0f)
        if (itemBounds != null && itemCentres != null && itemCentres.isNotEmpty()) {
            if (itemLeft.size != itemCentres.size) {
                itemLeft = FloatArray(itemCentres.size)
                itemRight = FloatArray(itemCentres.size)
                itemCentre = FloatArray(itemCentres.size)
            }
            for (i in itemCentres.indices) {
                if (itemLeft[i] != itemBounds[i * 2] || itemRight[i] != itemBounds[i * 2 + 1] ||
                    itemCentre[i] != itemCentres[i]
                ) {
                    accommodationValid = false
                }
                itemLeft[i] = itemBounds[i * 2]
                itemRight[i] = itemBounds[i * 2 + 1]
                itemCentre[i] = itemCentres[i]
            }
        }
        if (!relayout) return
        // The reference capsule is the resting selector: half-spine and radius from the bar's own
        // declared pill. A layout change rebuilds it and rebases the body onto the latest valid
        // item, clearing every piece of gesture ownership together.
        reference = referenceFor(bar)
        if (!first && started) {
            interactionId++
            clearOwnership()
            snapToRest(requestedIndex)
        }
    }

    private fun referenceFor(bar: GlassSelectorBar): GlassReference {
        val r = max(bar.baseHalfHeight, 1f)
        val a = max(bar.baseHalfWidth - r, 0f)
        return GlassReference(a = a, r = r)
    }

    /** Put the body at rest on [index] with no motion. */
    fun snapToRest(index: Int) {
        lateRelease = -1
        stepDebt = 0f
        releaseEdgeActive = false
        tapAreaActive = false
        tapWallEngaged = false
        tapFormedLatch = false
        tapFormedArmed = false
        holdFormedLatch = false
        holdLookSpring.snapTo(0f)
        holdRimSpring.snapTo(0f)
        heldWallCx = 0f
        heldWallDx = 0f
        heldWallP = 0f
        clearHeldRecoil()
        releaseSquash.snapTo(0f)
        releaseSquashP = 0f; releaseSquashV = 0f
        tapRecoil.snapTo(0f)
        tapRecoilTake = 0f
        tapPressed = false
        wallCushion.snapTo(0f)
        wallCushionLast = 0f
        wallRebound = 0f
        wallCompression = 0f
        tapDistance = 0f
        tapClearFloor = 0f
        holdCatchUpDist = 0f
        releaseImpactActive = false
        requestedIndex = index
        restIndex = index.coerceIn(0, max(bar.count - 1, 0))
        pose.reset()
        velocity.reset()
        pose.cx = bar.centreOf(restIndex)
        pose.cy = bar.centreY
        tapStartX = pose.cx
        // The resting spine, along the bar. Zero would also render it, but the state is what the
        // equilibrium is measured against, so it starts where the equilibrium is.
        pose.dx = reference.a
        pose.dy = 0f
        form.snapTo(0f)
        lift.snapTo(0f)
        liftFlat.snapTo(0f)
        liftTrip = 0f
        liftP = 0f; liftPVelocity = 0f
        liftDx = 0f; liftDxVelocity = 0f
        transit.snapTo(0f)
        graspX.snapTo(pose.cx)
        graspY.snapTo(pose.cy)
        hasGrasp = false
        admitted = -1
        admittedNeighbour = -1
        mode = GlassPoseMode.Rest
        started = true
        solverFailed = false
        frame.squircle = squircle
        frame.wallShare = wallShare
        frame.squircleExponent = squircleExponent
        frame.update(reference, pose)
        captureLastGood()
        lastPublished.set(pose)
        formLast = 0f
        quietSteps = QUIET_STEPS
    }

    /** Aim the resting body at [index] without disturbing what it is doing. */
    fun retarget(index: Int) {
        if (index != requestedIndex) {
            selectedPress = false
            finishLateRelease()
            // A hold of some length has shown its lens: let go, it falls on the way. After a tap it is still coming up.
            val held = mode == GlassPoseMode.Held || mode == GlassPoseMode.Released && releasedFromHold && tapPressSeconds >= spec.selectedTapSeconds
            liftTrip = if (lifts && liftsTrips && !held && motionEnabled) abs(bar.centreOf(index.coerceIn(0, max(bar.count - 1, 0))) - pose.cx) else 0f
        }
        if (index != requestedIndex && mode != GlassPoseMode.Held && mode != GlassPoseMode.Released) {
            val targetIdx = index.coerceIn(0, max(bar.count - 1, 0))
            absorbTapRecoil()
            tapPressed = pointerDownActive
            tapStartX = pose.cx
            tapDistance = abs(bar.centreOf(targetIdx) - tapStartX)
            tapClearFloor = if (spec.tapDistanceLaw) transit.value.coerceIn(0f, 0.95f) else 0f
            // A new trip keeps the formed lens only if its own formation rises through half, not on the formation it inherits.
            tapFormedLatch = false
            tapFormedArmed = formation < .5f
        }
        requestedIndex = index
        restIndex = index.coerceIn(0, max(bar.count - 1, 0))
        // Aiming where the body already is is not travel: it must not wake the frame loop.
        if (abs(pose.cx - bar.centreOf(restIndex)) >= 0.25f) {
            quietSteps = 0
            if (mode == GlassPoseMode.Rest) mode = GlassPoseMode.TapTransit
        }
    }

    private fun clearOwnership() {
        lateRelease = -1
        releaseEdgeActive = false
        releaseImpactActive = false
        accommodationValid = false
        pressEligible = false
        pointerDownActive = false
        hasGrasp = false
        clearHeldRecoil()
        holdCatchUpDist = 0f
        pointerVx = 0f; pointerVy = 0f
        accelX = 0f; accelY = 0f
        admitted = -1
        admittedNeighbour = -1
    }

    // --------------------------------------------------------------------- pointer

    /**
     * Touch down. **Absolute pointer time is a Double**, and only the elapsed difference is
     * narrowed to Float: at a real device's multi-week uptime, Float seconds quantise to 125 ms
     * and a smooth 8 ms event stream becomes a stepped one. That repair is kept from the
     * owner-repair pass and is the reason velocity here is worth measuring at all.
     */
    fun pointerDown(x: Float, y: Float, eventSeconds: Double, eligible: Boolean) {
        val tapLens = lateRelease >= 0
        finishLateRelease()
        takeOverHeldRecoil()
        val home = bar.centreOf(restIndex)
        selectedPress = eligible && abs(x - home) <= bar.slotWidth / 2f && abs(pose.cx - home) < bar.slotWidth * .1f
        releaseEdgeActive = false
        releaseImpactActive = false
        pressStart = now
        pressEligible = eligible
        pointerDownActive = true
        downX = x; downY = y
        frame.update(reference, pose)
        frame.query(x, y, query)
        downOnBody = query.valid && query.coverageDistance <= 0f
        pointerX = x; pointerY = y
        lastPointerX = x; lastPointerY = y
        lastPointerTime = eventSeconds
        pointerClockOrigin = eventSeconds
        pointerSimulationOrigin = now
        hasPointerTime = true
        pointerVx = 0f; pointerVy = 0f
        accelX = 0f; accelY = 0f
        lastVx = 0f; lastVy = 0f
        lastSampleAt = now
        quietSteps = 0
        val regrab = mode == GlassPoseMode.Released && eligible && motionEnabled &&
            form.value > REGRAB_FORMATION && (!tapLens || downOnBody)
        mode = GlassPoseMode.PressPending
        // A press clears the latch; like a retarget, it may set it again only on a fresh rise through half (#70).
        tapFormedLatch = false
        tapFormedArmed = formation < .5f
        // A pending DOWN records eligibility and pointer data. It does NOT take kinematic
        // ownership: the grasp is acquired at the moment the press actually becomes a hold, from
        // the body as it is then. The one exception is a re-grab: a finger landing on a body that
        // is still recovering from the last hold takes it back at once (section 5.1, "re-grab
        // replaces recovery ownership"). Sending it through the hold threshold again let the lens
        // fall to the pill and re-form - a blink 80 ms after the lift on the phone.
        if (regrab) {
            acquireGrasp(x, y, downOnBody)
            mode = GlassPoseMode.Held
        }
    }

    fun pointerMove(x: Float, y: Float, eventSeconds: Double) {
        if (spec.travelOnly && hasPointerTime && eventSeconds.isFinite()) {
            // Integrate the OLD target up to this input, then install the new one. Otherwise
            // several events between frames overwrite each other and the newest position is
            // incorrectly applied over the entire preceding frame interval.
            val eventTime = pointerSimulationOrigin + (eventSeconds - pointerClockOrigin).toFloat()
            if (eventTime.isFinite() && eventTime > now) advanceTo(eventTime)
        }
        pointerX = x
        pointerY = y
        lastSampleAt = now
        quietSteps = 0
        if (hasPointerTime) {
            val dt = (eventSeconds - lastPointerTime).toFloat()
            if (dt > 1e-5f) {
                // Calm travel shape must use the distance the end anchors permit. Raw pointer
                // speed keeps exciting a stationary selector when a drag continues outside the
                // bar. Use the same bounded target as grasp tracking, evaluating both samples
                // with the current material offset so shape changes cannot invent input speed.
                val vx = if (spec.travelOnly && mode == GlassPoseMode.Held && hasGrasp) {
                    frame.materialToRendered(graspQx, graspQy, scratch)
                    val offset = scratch[0] - pose.cx
                    (anchoredCentre(x - offset) - anchoredCentre(lastPointerX - offset)) / dt
                } else (x - lastPointerX) / dt
                val vy = (y - lastPointerY) / dt
                // Acceleration from the change in velocity over real elapsed time, low-passed in
                // seconds. Differentiating a single event pair unfiltered would be noise.
                val alpha = 1f - exp(-dt / max(spec.accelerationTau, 1e-4f))
                accelX += alpha * ((vx - lastVx) / dt - accelX)
                accelY += alpha * ((vy - lastVy) / dt - accelY)
                lastVx = vx; lastVy = vy
                val velocityAlpha = 1f - exp(-dt / max(spec.velocityTau, 1e-4f))
                pointerVx += velocityAlpha * (vx - pointerVx)
                pointerVy += velocityAlpha * (vy - pointerVy)
                lastPointerX = x
                lastPointerY = y
                lastPointerTime = eventSeconds
            }
        }
    }

    /** A recognized drag. If the threshold already made this a hold, the existing grasp stays. */
    fun beginDrag(x: Float, y: Float) {
        pointerX = x
        pointerY = y
        quietSteps = 0
        if (mode != GlassPoseMode.Held) {
            acquireGrasp(downX, downY, downOnBody)
            mode = GlassPoseMode.Held
        }
    }

    /**
     * The finger left. The pose and every velocity are **preserved**; only the equilibria move to
     * the resting body. Section 8.1: no coordinate is reset, so there is no release kick and the
     * body recovers translation and shape together from wherever it actually is.
     */
    fun pointerUp(restIndex: Int) {
        if (selectedPress && pointerDownActive && motionEnabled && restIndex == this.restIndex &&
            now - pressStart < spec.selectedTapSeconds &&
            (mode == GlassPoseMode.Held || mode == GlassPoseMode.PressPending)) {
            tapPressSeconds = now - pressStart
            lateRelease = restIndex
            return
        }
        release(restIndex)
    }

    /** The lens a short tap on the selected tab raised goes now. */
    private fun finishLateRelease() {
        if (lateRelease < 0) return
        val index = lateRelease; val pressed = tapPressSeconds
        lateRelease = -1
        release(index)
        tapPressSeconds = pressed
    }

    private fun release(restIndex: Int) {
        if (pointerDownActive) tapPressSeconds = now - pressStart
        quietSteps = 0
        interactionId++
        requestedIndex = restIndex
        this.restIndex = restIndex.coerceIn(0, max(bar.count - 1, 0))
        // A body released from a hold is outside the bar and regains contact later; a pill
        // released from a mere press never left it and keeps its contact throughout.
        letHeldRecoilSwingOut()
        releasedFromHold = mode == GlassPoseMode.Held
        releasedAt = now
        releasedStill = abs(velocity.cx) < RELEASE_STILL_SLOTS * max(bar.slotWidth, 1f)
        val endTab = this.restIndex == 0 || this.restIndex == bar.count - 1
        landingDirection = if (this.restIndex == 0) -1f else if (endTab || velocity.cx >= 0f) 1f else -1f
        releaseImpactActive = releasedFromHold && (spec.releaseImpactGain > 0f || spec.releaseTrailingEdge) &&
            (endTab || spec.releaseMiddleLanding) &&
            (abs(velocity.cx) > reference.width * .6f || (spec.releaseMiddleLanding && !releasedStill))
        mode = if (releasedFromHold) GlassPoseMode.Released else GlassPoseMode.TapTransit
        pressEligible = false
        pointerDownActive = false
        hasGrasp = false
        // The pointer's own speed stops driving new elongation the moment it is gone. The body
        // keeps the spine it already has and its own centre velocity, which is what carries the
        // stretch through the release.
        pointerVx = 0f; pointerVy = 0f
        accelX = 0f; accelY = 0f
    }

    /** Another gesture took the finger: the body goes back at once. A tap on the selected tab is a [pointerUp], which lets its lens form. */
    fun cancel(restIndex: Int) {
        lateRelease = -1
        release(restIndex)
    }

    /**
     * Take the grasp: store the touched point as an offset from the centre at unit pressure, so
     * stationary growth scales the body around the finger and nothing slides under it.
     *
     * For a pointer outside the current body the nearest point on the body is taken and the
     * rendered grasp starts there, approaching the pointer continuously. Nothing teleports and no
     * remote material point is fabricated.
     */
    private fun acquireGrasp(x: Float, y: Float, onBody: Boolean) {
        accommodationValid = false
        absorbTapRecoil()
        frame.update(reference, pose)
        frame.renderedToZ(x, y, scratchZ)
        frame.zToMaterial(scratchZ[0], scratchZ[1], scratch)
        // Clamp into the canonical body so an acquisition off the body owns a real point on it.
        val a = reference.a
        val r = max(reference.r, 1e-3f)
        var qx = scratch[0]
        var qy = scratch[1]
        val ex = qx - qx.coerceIn(-a, a)
        val len = sqrt(ex * ex + qy * qy)
        if (len > r) {
            val s = r / len
            qx = qx.coerceIn(-a, a) + ex * s
            qy *= s
        }
        // A press on another item travels to its centre; it does not grab a remote cap.
        if (!onBody) { qx = 0f; qy = (y - bar.centreY) / frame.expP }
        graspY0 = y
        slowFor = 0f
        accommodating = false
        graspQx = qx
        graspQy = qy
        hasGrasp = true
        // The rendered grasp starts where that material point currently is, then tracks the
        // pointer through one fast critical response.
        frame.materialToRendered(qx, qy, scratch)
        graspX.snapTo(scratch[0])
        graspY.snapTo(scratch[1])
        if (!onBody && spec.tapDistanceLaw) {
            // Preserve in-flight centre momentum on remote-tab hold takeover so there is no 1-frame yank at 110 ms.
            graspX.velocity = velocity.cx
            graspY.velocity = velocity.cy
            holdCatchUpDist = abs(x - scratch[0])
        } else {
            holdCatchUpDist = 0f
        }
        graspX.target = x
        graspY.target = y
    }

    // ---------------------------------------------------------------------- stepping

    /** Input can be slightly ahead of the next presentation timestamp. A stale presentation
     * is not a simulation clock reset. Explicit [advanceTo] still supports genuine rebasing. */
    fun advanceFrameTo(time: Float) {
        if (spec.travelOnly && time < now) return
        // Only steady presentation faster than 66 Hz (two short frames in a row: 90, 144 Hz) carries. 60 Hz and slower keep
        // their verified cadence, which a 60 Hz clock rounded to milliseconds (16 and 17 ms frames) or a short wake-up frame
        // would otherwise lose. A frame that is a whole number of fine substeps long (120 Hz) integrates as it always did,
        // even when input events split it.
        val interval = time - lastFrameTime
        val previousInterval = lastFrameInterval
        lastFrameTime = time
        if (interval > 0f) lastFrameInterval = interval
        val fine = interval / (1f / 960f)
        val onGrid = abs(fine - round(fine)) * (1f / 960f) <= FINE_GRID_NOISE
        advanceTo(time, carryFineRemainder = interval >= FINE_CARRY_MIN_FRAME && interval < FINE_CARRY_MAX_FRAME &&
            !(previousInterval >= FINE_CARRY_MAX_FRAME) && !onGrid)
    }

    /** The frame loop sleeps during a stationary hold. Input time can advance meanwhile;
     * resume from that simulation time instead of replaying the idle gap as frozen frames. */
    fun resumedFrameTime(previous: Float): Float = if (spec.travelOnly) max(previous, now) else previous

    /**
     * Advance to [time]. Backwards time is a **clock-origin change**, not a younger interaction:
     * the origin is rebased and every stored controller timestamp shifts with it, so no measured
     * duration is rewound. Pointer timestamps are on the event clock and are never shifted.
     */
    fun advanceTo(time: Float, maxCatchUpSeconds: Float = 0.5f, carryFineRemainder: Boolean = false) {
        if (time.isNaN()) return
        if (time < now) {
            val shift = time - now
            stepDebt = 0f
            now = time
            pressStart += shift
            lastSampleAt += shift
            pointerSimulationOrigin += shift
            return
        }
        var remaining = time - now
        if (remaining <= 0f) return
        if (!motionEnabled) {
            // Disabling motion mid-throw must also discard the material's stored energy.
            // Moving only its centre left the raised/compressed body recovering visibly.
            snapToRest(restIndex)
            stepDebt = 0f
            now = time
            return
        }
        if (remaining > maxCatchUpSeconds) {
            // A long gap with the finger still down is a suspended loop, not an abandoned
            // gesture. Only a gap with no pointer down is lifecycle interruption.
            if (!pointerDownActive && (mode == GlassPoseMode.Held || mode == GlassPoseMode.PressPending)) {
                pointerVx = 0f; pointerVy = 0f
                mode = GlassPoseMode.Released
            }
            remaining = maxCatchUpSeconds
        }
        // Coupled tap demand is nonlinear in centre speed and switches spine recovery
        // rate. Resolve that drive independently of 90Hz presentation partitions.
        // Keep the previously verified integration cadence for all other paths.
        val maxStep = if (releaseImpactActive || (spec.tapAreaGain > 0f && tapDistance > .25f &&
            (mode == GlassPoseMode.TapTransit || mode == GlassPoseMode.PressPending))) 1f / 960f else 1f / 240f
        remaining += stepDebt
        stepDebt = 0f
        // Only a frame boundary that falls clearly inside a fine substep (more than 20 us from either end) is carried;
        // frames on the substep grid (60 and 120 Hz) and float noise around it step exactly as before.
        val carry = carryFineRemainder && maxStep < 1f / 480f
        while (remaining > 1e-7f) {
            if (carry && remaining > FINE_GRID_NOISE && remaining < maxStep - FINE_GRID_NOISE) {
                stepDebt = remaining
                break
            }
            val dt = min(remaining, maxStep)
            substep(dt)
            remaining -= dt
            now += dt
        }
        now = time
    }

    private fun substep(dt: Float) {
        if (lateRelease >= 0 && now - pressStart >= spec.selectedTapSeconds) finishLateRelease()
        if (!motionEnabled && (mode == GlassPoseMode.Held || mode == GlassPoseMode.PressPending)) {
            interactionId++
            clearOwnership()
            mode = GlassPoseMode.Rest
        }

        if (recoilCx != 0f || recoilDx != 0f || recoilP != 0f) {
            pose.cx -= recoilCx; pose.dx -= recoilDx; pose.p -= recoilP
            recoilCx = 0f; recoilDx = 0f; recoilP = 0f
        }
        if (heldWallCx != 0f || heldWallDx != 0f || heldWallP != 0f) {
            // A release keeps the pressed pose and relaxes from it; a hold gets its free pose back.
            if (mode == GlassPoseMode.Held) {
                pose.cx -= heldWallCx; pose.dx -= heldWallDx; pose.p -= heldWallP
            }
            heldWallCx = 0f; heldWallDx = 0f; heldWallP = 0f
        }
        if (tapRecoilTake > 0f && (mode == GlassPoseMode.TapTransit || mode == GlassPoseMode.PressPending)) {
            pose.cx -= tapRecoilSide * .5f * tapRecoilTake; pose.dx += .5f * tapRecoilTake; tapRecoilTake = 0f
        } else if (tapRecoilTake > 0f) absorbTapRecoil()

        // ---- formation
        val heldNow = motionEnabled && (
            mode == GlassPoseMode.Held ||
                (mode == GlassPoseMode.PressPending && pressEligible &&
                    now - pressStart >= holdAfterSeconds)
            )
        val slot = max(bar.slotWidth, 1f)
        // The speed that drives deformation: the finger's while held, the body's own while a tap
        // is in transit or a released body is still travelling. One law, so a long tap develops
        // more of it than a short one.
        val vx: Float
        val vy: Float
        if (mode == GlassPoseMode.Held) {
            if (now - lastSampleAt > spec.stopWindowSeconds) {
                val decay = exp(-dt / 0.060f)
                pointerVx *= decay
                pointerVy *= decay
                accelX *= decay
                accelY *= decay
            }
            vx = pointerVx
            vy = pointerVy
        } else if (mode == GlassPoseMode.Released) {
            // Calm throws retain travel deformation. Press formation still subsides below;
            // movement must not re-press or re-inflate a released selector.
            vx = if (spec.releaseTravel) velocity.cx else 0f
            vy = 0f
        } else {
            vx = velocity.cx
            vy = velocity.cy
        }
        val nvx = vx / slot
        val nvy = if (spec.travelOnly) 0f else vy / slot
        val speed2 = nvx * nvx + nvy * nvy
        val speed = sqrt(speed2)
        val tapMotion = mode != GlassPoseMode.Held &&
            (mode != GlassPoseMode.Released || spec.releaseTravel)
        val maturingHold = !lifts && spec.tapDistanceLaw && mode == GlassPoseMode.PressPending && pressEligible &&
            pointerDownActive && (now - pressStart) >= 0.062f
        val coupleTapArea = motionEnabled && spec.tapAreaGain > 0f && tapDistance > .25f &&
            (mode == GlassPoseMode.TapTransit || (mode == GlassPoseMode.PressPending && !maturingHold))
        val tripProgress = if (tapDistance > 0.25f) {
            (1f - abs(bar.centreOf(restIndex) - pose.cx) / tapDistance).coerceIn(0f, 1f)
        } else 1f
        val tripBodies = tapDistance / max(reference.width, 1f)
        // One tap clock on Calm's coupled trips, whatever their length and whether the finger is still down: iOS's
        // one-, two- and four-slot taps and its remote holds follow one near-critical curve (fitted rate 16.9 rad/s,
        // damping .96, rms .8 % of the trip; ours is 24 x .75 x 1.03 = 18.5, critical, #247). Historical presets keep
        // their piecewise slot clock.
        val tapClock = if (coupleTapArea || maturingHold) {
            if (spec.tapDistanceLaw) {
                @OptIn(LiquidGlassDiagnosticApi::class)
                val diagLong = LiquidGlassDiagnostics.tapLongTripRate
                (diagLong ?: (spec.tapShortTripRate * 1.03f)).coerceIn(0.5f, 2f)
            } else {
                val clockSlot = if (spec.tapClockSlotDp > 0f) spec.tapClockSlotDp * max(bar.density, 1e-3f) else slot
                val phase = (tapDistance / clockSlot - 1f).coerceIn(0f, 1f)
                val blend = phase * phase * (3f - 2f * phase)
                val shortRate = spec.tapShortTripRate.coerceIn(.5f, 1f)
                @OptIn(LiquidGlassDiagnosticApi::class)
                val longRate = (LiquidGlassDiagnostics.tapLongTripRate ?: spec.tapLongTripRate).coerceIn(.5f, 2f)
                // Fitted on two-slot trips only (the recordings' bars have three tabs): longer ones blend back to the
                // historical clock by three slots.
                val far = (tapDistance / clockSlot - 2f).coerceIn(0f, 1f)
                val back = far * far * (3f - 2f * far)
                val farRate = spec.tapFarTripRate.coerceIn(.5f, 2f)
                shortRate + (longRate + (farRate - longRate) * back - shortRate) * blend
            }
        } else {
            1f
        }
        val tapShapeVx = vx / tapClock
        // The radius a coupled tap's bubble gains at this point of its trip, and the share of it this press gets.
        var tapRise = 0f
        var pressRise = 1f
        val coupleReleaseArea = motionEnabled && releaseImpactActive && mode == GlassPoseMode.Released
        // This coordinate is exact for the horizontal, unstrained Calm capsule. Historical
        // rotated/tapered/strain models keep their existing centre/contact law.
        val coupleReleaseEdge = coupleReleaseArea && (spec.releaseEdgeAnchor || spec.releaseTrailingEdge) && spec.travelOnly &&
            spec.stretchGain == 0f && spec.taperFromAcceleration == 0f && spec.taperFromVelocity == 0f &&
            reference.accommodation == GlassAccommodation.Spine
        val endpointDirection = landingDirection
        if (coupleReleaseEdge && !releaseEdgeActive) {
            releaseEdge.value = pose.cx + endpointDirection * landingHalfWidth()
            releaseEdge.velocity = velocity.cx + endpointDirection * landingHalfWidthVelocity()
            releaseEdge.target = bar.centreOf(restIndex) + endpointDirection * reference.width * .5f
            releaseTrail.value = pose.cx - endpointDirection * landingHalfWidth()
            releaseTrail.velocity = velocity.cx - endpointDirection * landingHalfWidthVelocity()
            releaseTrailImpact = false
            releaseSquashed = false
            releaseLiftSlots = abs(velocity.cx) / max(bar.slotWidth, 1f)
            releaseTrail.target = bar.centreOf(restIndex) - endpointDirection * reference.width * .5f
        }
        releaseEdgeActive = coupleReleaseEdge
        val edgeVx = releaseEdge.velocity
        val twoEdge = coupleReleaseEdge && spec.releaseTrailingEdge
        val coupleArea = coupleTapArea || (coupleReleaseArea && !spec.releaseTrailingEdge)
        if (coupleArea && !tapAreaActive) {
            // Seed from the actual material, including its velocity, at every ownership
            // transition. Never reset a moving body's area to the resting reference.
            val radius = reference.r * exp(pose.p)
            val rawSpine = kotlin.math.hypot(pose.dx, pose.dy)
            val spine = if (spec.tapDistanceLaw && coupleTapArea) min(rawSpine, reference.a) else rawSpine
            val spineVelocity = if (spec.tapDistanceLaw && coupleTapArea && rawSpine >= reference.a) 0f
            else if (spine > 1e-5f) (pose.dx * velocity.dx + pose.dy * velocity.dy) / spine else 0f
            tapArea.snapTo(kotlin.math.PI.toFloat() * radius * radius + 4f * spine * radius)
            tapArea.velocity = (2f * kotlin.math.PI.toFloat() * radius + 4f * spine) * radius * velocity.p +
                4f * radius * spineVelocity
        }
        tapAreaActive = coupleArea
        if (!coupleTapArea) tapWallEngaged = false
        // The older five-item reference crosses more than three resting body widths;
        // the new Phone long tap crosses fewer than two. A bounded, C1 extra drive keeps
        // those distances distinct without making ordinary adjacent taps more sensitive.
        val distanceExcess = if (coupleTapArea) (tapDistance / reference.width - 2f).coerceAtLeast(0f) else 0f
        val longTapDrive = 1f - exp(-distanceExcess * distanceExcess / (distanceExcess + .5f))
        val vRef = max(when {
            mode == GlassPoseMode.Held -> spec.heldReferenceSpeed
            tapMotion -> spec.tapReferenceSpeed
            else -> spec.referenceSpeed
        }, 1e-3f)
        val sv = speed2 / (vRef * vRef + speed2)
        // The held lens's shape answers a slow drag less than its optics do: iOS's lens keeps its height through an
        // ordinary drag and flattens only when it is flung.
        @OptIn(LiquidGlassDiagnosticApi::class)
        val shapeKnob = LiquidGlassDiagnostics.heldShapeSpeed
        val shapeV = shapeKnob?.getOrNull(0) ?: spec.heldShapeReferenceSpeed
        val shapeN = shapeKnob?.getOrNull(1) ?: spec.heldShapeSpeedPower
        val svShape = if (mode == GlassPoseMode.Held && shapeV > 0f) {
            val sn = if (speed2 > 1e-12f) exp(.5f * shapeN * kotlin.math.ln(speed2)) else 0f
            (if (spec.heldShapeGateOnly) 1f else sv) * sn / (exp(shapeN * kotlin.math.ln(shapeV)) + sn)
        } else sv
        // A lens thrown from a hold is still travelling: its caps keep the rim mirror until it
        // slows, as iOS's flying lens does, instead of losing it at the lift (2026-10-15 review).
        // heldTravel drives only the selector's optics and the idle test.
        travel.target = if (motionEnabled && (mode == GlassPoseMode.Held ||
                (mode == GlassPoseMode.Released && releasedFromHold))) sv else 0f
        travel.step(dt, 60f, 1f)
        if (abs(travel.value) < .0001f && abs(travel.velocity) < .002f && travel.target == 0f) travel.snapTo(0f)
        // A press that is not yet a hold already forms a little: the rim of n2045.
        // On a remote-tab hold, ramp pre-hold press response over mid-flight progress so a 1-tab hold reaches
        // proud lens height on time (+133 ms) without affecting quick <=60 ms taps.
        val pressElapsed = now - pressStart
        val pressResponse = when {
            heldNow -> if (lateRelease >= 0) spec.selectedTapFormation else 1f
            spec.tapDistanceLaw && mode == GlassPoseMode.PressPending && pressEligible && !downOnBody && tapDistance > 0.25f ->
                0.95f * smoothstep(0.035f, 0.090f, pressElapsed)
            pointerDownActive && pressEligible -> spec.pressFormation
            else -> 0f
        }
        val formGate = if (spec.tapDistanceLaw && coupleTapArea && !heldNow) {
            smoothstep(0.06f, 0.28f, tripProgress)
        } else 1f
        val svForm = if (spec.tapDistanceLaw && coupleTapArea && !heldNow) {
            val fnvx = nvx * 1.32f
            val fspeed2 = fnvx * fnvx + nvy * nvy
            fspeed2 / (vRef * vRef + fspeed2)
        } else sv
        val formTarget = if (!motionEnabled) {
            0f
        } else if (mode == GlassPoseMode.Released) {
            // A thrown lens stays formed while it travels; it only ever subsides here, so
            // landing speed cannot re-inflate it.
            val v = spec.releaseFormationSpeed
            if (v > 0f && releasedFromHold) {
                val rs = velocity.cx / slot
                if (releasedStill && now - releasedAt < spec.releaseStillHoldSeconds) form.value
                else min(form.value, rs * rs / (v * v + rs * rs))
            } else 0f
        } else {
            1f - (1f - pressResponse) * (1f - spec.formFromMovement * svForm * formGate)
        }
        form.target = formTarget
        val riseOmega = if (heldNow && spec.heldFormRiseOmega > 0f) spec.heldFormRiseOmega else spec.formRiseOmega
        val fallOmega = if (mode == GlassPoseMode.Released && releasedStill && spec.releaseStillFadeOmega > 0f) {
            spec.releaseStillFadeOmega
        } else if (mode == GlassPoseMode.Released && !releasedStill && spec.releaseMovingFadeOmega > 0f) {
            spec.releaseMovingFadeOmega
        } else spec.formOmega
        if (lifts) {
            // The glass is formed by as much as the body has grown: one movement, not two that must agree.
            if (abs(bar.centreOf(restIndex) - pose.cx) <= spec.liftLanding * liftTrip) liftTrip = 0f
            val up = heldNow || liftTrip > 0f
            lift.target = if (up) 1f else 0f
            if (motionEnabled) lift.step(dt, if (up) spec.liftOmega else spec.dropOmega, if (up) spec.liftZeta else spec.dropZeta)
            else lift.snapTo(0f)
            // What slows it down on its trip, held heights a second squared; negative while it gathers speed.
            val brake = if (heldNow) 0f else -sign(velocity.cx) * spec.centreOmega *
                (spec.centreOmega * (bar.centreOf(restIndex) - pose.cx) - 2f * spec.centreZeta * velocity.cx) / max(spec.heldHeightRatio * bar.height, 1f)
            liftFlat.target = LIFT_FLAT_MOST * tanh(LIFT_FLAT * brake * abs(brake) / LIFT_FLAT_MOST) * lift.value.coerceIn(0f, 1f)
            liftFlat.step(dt, LIFT_FLAT_OMEGA, 1f)
            form.target = lift.target
            form.value = lift.value.coerceIn(0f, 1f)
            form.velocity = if (lift.value in 0f..1f) lift.velocity else 0f
        } else form.step(dt, if (formTarget > form.value) riseOmega else fallOmega, spec.formZeta)
        // At rest nothing of the lens is left: a formation that only nears nothing would keep a control's plain thumb a glass one.
        if (spec.restsBare && mode == GlassPoseMode.Rest && formTarget < 1e-4f && form.value < REST_FORMATION && abs(form.velocity) < .05f) {
            form.snapTo(0f)
            lift.snapTo(0f)
        }
        // A tap that formed the selector past half keeps the formed lens's family until it settles (#70).
        @OptIn(LiquidGlassDiagnosticApi::class)
        val keepFormed = LiquidGlassDiagnostics.tapKeepsFormedLens ?: spec.tapKeepsFormedLens
        if (!keepFormed || !motionEnabled || mode == GlassPoseMode.Held || mode == GlassPoseMode.Released ||
            (transit.value <= .04f && form.value <= .02f)) { // the fold it shapes has gone; only the pill still settles
            tapFormedLatch = false
        } else if (coupleTapArea && tapFormedArmed && formation >= .5f) {
            tapFormedLatch = true
        }
        if (formation < .5f) tapFormedArmed = true // this trip's formation has been below half
        // #103: keep the formed hold's lens identity through release and let fill/lean decay on iOS's slower curve.
        val holdMode = mode == GlassPoseMode.Held || (mode == GlassPoseMode.Released && releasedFromHold)
        if (!motionEnabled || !holdMode || (mode == GlassPoseMode.Released && form.value <= 1e-3f)) {
            holdFormedLatch = false
        } else if (mode == GlassPoseMode.Held && formation >= .5f) {
            if (!holdFormedLatch) holdFormedAt = now
            holdFormedLatch = true
        }
        if (motionEnabled && mode == GlassPoseMode.Held) {
            holdLookSpring.snapTo(formation)
            holdRimSpring.snapTo(formation)
        } else {
            holdLookSpring.target = 0f
            holdLookSpring.step(dt, HOLD_LOOK_FALL_OMEGA, 1f)
            if (holdLookSpring.value < 1e-3f && abs(holdLookSpring.velocity) < 1e-2f) holdLookSpring.snapTo(0f)
            // On a moving throw (!releasedStill), keep full rim dispersion while the thrown lens is still formed
            // above 0.5 (docs2 8.70 s landing label row 614, #103/#111); still-hold releases keep the 64/s decay.
            if (motionEnabled && mode == GlassPoseMode.Released && releasedFromHold && !releasedStill && formation >= 0.5f) {
                holdRimSpring.snapTo(1f)
            } else {
                holdRimSpring.target = 0f
                holdRimSpring.step(dt, HOLD_RIM_FALL_OMEGA, 1f)
                if (holdRimSpring.value < 1e-3f && abs(holdRimSpring.velocity) < 1e-2f) holdRimSpring.snapTo(0f)
            }
        }

        // ---- equilibria
        // Trace-free strain and taper: kept in the state for the shader contract, both zero.
        val gain = if (motionEnabled) 2f * spec.stretchGain * formation.coerceAtLeast(0.35f) else 0f
        val denom = vRef * vRef + speed2
        // A held body pulled off the bar stretches with its centre's displacement from the
        // centre line, along the pull and not with speed ([GlassPoseSpec.pullStrainPerDp]):
        // u < 0 is a stretch along y (exp(M) = diag(e^u, e^-u) with v = 0), which is the axis
        // the bar anchors. Along the bar the body is free and travels without stretching.
        val density = max(bar.density, 1e-3f)
        // The pull is the finger's travel off the bar since the grasp was taken: a finger that
        // presses off the centre line and stays there pulls nothing (the recording's presses
        // grow symmetrically, centroid within 1 px), a finger that then moves off the bar does.
        // Its direction leans with the along-bar speed ([GlassPoseSpec.pullTiltSeconds]) so a
        // diagonal swipe squeezes the body toward the swipe's angle; its size is the off-axis
        // travel alone, so a drag along the bar stretches nothing (reference-6756 T04).
        val pullY = if (mode == GlassPoseMode.Held && motionEnabled && hasGrasp) graspY.value - graspY0 else 0f
        val distanceDp = abs(pullY) / density
        val effectiveDp = distanceDp * distanceDp / (distanceDp + spec.pullOnsetDp).coerceAtLeast(1e-4f)
        val strainLimit = min(spec.pullMaxStrain, spec.maxStrain * 0.95f).coerceAtLeast(1e-4f)
        val pullStrain = strainLimit * tanh(spec.pullStrainPerDp * effectiveDp / strainLimit)
        var pullU = 0f
        var pullV = 0f
        if (pullStrain > 1e-5f) {
            val tiltX = vx * spec.pullTiltSeconds
            // The strain lives in the body's frame, before the spine's rotation.
            val psi = atan2(pullY, tiltX) - atan2(frame.sinTheta, frame.cosTheta)
            pullU = pullStrain * cos(2f * psi)
            pullV = pullStrain * sin(2f * psi)
        }
        if (spec.heldTravelStrain > 0f) {
            // Sustained held travel builds the strain; a short flick releases before it has.
            // A scrub that reverses quickly never builds it (#119): docs/2 18.7-22.0 s sweeps the bar
            // every ~0.3 s and iOS's lens stays near full height, while the first long swipe (19.0 s)
            // flattens to 458 x 145. Reversal within .28 s keeps .4 of the drive, a slower one .85, and
            // the target ramps back over .25 s (floor .15). All authored against that scrub, not measured.
            val scrubSuppression: Float
            if (mode == GlassPoseMode.Held && motionEnabled) {
                reversalInterval += dt
                val dir = if (abs(nvx) > 0.1f) (if (nvx > 0f) 1f else -1f) else 0f
                if (dir != 0f && heldTravelDirection != 0f && dir != heldTravelDirection) {
                    val rapid = reversalInterval < 0.28f
                    val decay = if (rapid) 0.40f else 0.85f
                    strainDrive.value *= decay
                    strainDrive.velocity = 0f
                    reversalInterval = 0f
                }
                if (dir != 0f) heldTravelDirection = dir
                scrubSuppression = (reversalInterval / 0.25f).coerceIn(0.15f, 1f)
            } else {
                heldTravelDirection = 0f
                reversalInterval = 1f
                scrubSuppression = 1f
            }
            val reboundRel = ((wallRebound - wallCompression) / WALL_REBOUND_RELEASE_SPAN).coerceIn(0f, 1f)
            val reboundCarry = if (mode == GlassPoseMode.Held) (wallRebound * reboundRel).coerceIn(0f, 1f) else 0f
            val deepWall = smoothstep(0.45f, 0.85f, wallCompression)
            val wallBrake = if (spec.tapDistanceLaw && mode == GlassPoseMode.Held) (1f - 0.92f * deepWall) * (1f - 0.82f * reboundCarry) else 1f
            val strainTarget = if (mode == GlassPoseMode.Held && motionEnabled) svShape * formation * scrubSuppression * wallBrake else 0f
            strainDrive.target = strainTarget
            val heldBraking = spec.tapDistanceLaw && mode == GlassPoseMode.Held && (speed < 3.5f || deepWall > 0.25f) && reversalInterval > 0.12f
            val strainRise = if (spec.tapDistanceLaw) max(spec.heldTravelStrainOmega * 1.4f, 14f) else spec.heldTravelStrainOmega
            val strainOmega = if (strainTarget < strainDrive.value) {
                if (heldBraking) max(spec.heldTravelStrainOmega * 3.8f, 38f) else spec.heldTravelStrainOmega
            } else strainRise
            strainDrive.step(dt, strainOmega, 1f)
            if (abs(strainDrive.value) < .0001f && abs(strainDrive.velocity) < .002f && strainDrive.target == 0f) strainDrive.snapTo(0f)
        }
        // Held travel alone never takes the strain past .8 of maxStrain, so the velocity term cannot
        // saturate the clamp with it (heldTravelStrain .6 commanded .6 against a .42 limit). Authored.
        val maxHeldStrain = min(spec.heldTravelStrain, spec.maxStrain * 0.80f)
        val heldTravelU = (spec.heldTravelStrain * strainDrive.value).coerceIn(0f, maxHeldStrain)
        equilibrium.u = gain * (nvx * nvx - 0.5f * speed2) / denom + pullU + heldTravelU
        equilibrium.v = gain * (nvx * nvy) / denom + pullV

        val heldPressure = poseHeldPressure(spec.heldHeightRatio, bar.height, reference.height)
        val reboundRelease = ((wallRebound - wallCompression) / WALL_REBOUND_RELEASE_SPAN).coerceIn(0f, 1f)
        val reboundGuard = if (spec.tapDistanceLaw && mode == GlassPoseMode.Held) (1f - 1.35f * wallRebound * reboundRelease).coerceIn(0.08f, 1f) else 1f
        // Squeeze belongs to a held pull only: the transit pill keeps its height (6698).
        val squeeze = if (mode == GlassPoseMode.Held) spec.squeeze * svShape * reboundGuard else 0f
        // The pulled body loses a little area as it stretches (reference-6756: -12 % at 37 pt).
        // Pressure shares the bounded deformation coordinate: it must not keep collapsing
        // after strain saturates, however far a pointer moves outside the bar.
        val pullPressure = spec.pullPressurePerDp * pullStrain / spec.pullStrainPerDp.coerceAtLeast(1e-4f)
        // Transit height must already deform halfway through a long trip (IMG_6698), not
        // wait for optical formation and then a second held-pressure spring. Keep one geometry
        // spring driven by the existing movement target. A held throw never enters this path:
        // its pressure continues to subside without travel re-inflating it.
        val transitPressure = mode == GlassPoseMode.TapTransit && spec.tapPressureOmega > 0f
        val stillReleasePressure = mode == GlassPoseMode.Released && releasedStill && spec.releaseStillFadeOmega > 0f
        val pressureFormation = if (transitPressure || stillReleasePressure) formTarget else formation
        // Travel contraction forms with held material. Applying its full amount to an
        // unformed press would collapse below the original's selected lower envelope.
        val formedSqueeze = if (spec.heldTravelPressureOmega > 0f) squeeze * pressureFormation else squeeze
        val reboundPressure = if (mode == GlassPoseMode.Held && wallRebound > 0f) {
            WALL_REBOUND_PRESSURE * wallRebound * reboundRelease * formation
        } else 0f
        val grownPressure = if (lifts) 0f else heldPressure * pressureFormation
        equilibrium.p = if (motionEnabled) grownPressure - formedSqueeze + pullPressure + reboundPressure else 0f
        val recoilPressure = !coupleTapArea && transitPressure && spec.tapRecoilArea && motionEnabled &&
            kotlin.math.hypot(pose.dx, pose.dy) < reference.a
        if (recoilPressure) {
            // A capsule's projected area is pi*r^2 +4*a*r. The underdamped spine may
            // recoil below its resting length; exchange that shortening for cap growth
            // instead of deleting area. Positive transit elongation remains independent.
            // The original stills constrain paired output, not this inferred mechanism.
            val radius = reference.r * exp(equilibrium.p)
            val restingSpine = reference.a
            val compressedSpine = kotlin.math.hypot(pose.dx, pose.dy)
            if (compressedSpine < restingSpine && radius > 0f) {
                val area = kotlin.math.PI.toFloat() * radius * radius + 4f * restingSpine * radius
                val recoveredRadius = area / (sqrt(4f * compressedSpine * compressedSpine +
                    kotlin.math.PI.toFloat() * area) + 2f * compressedSpine)
                equilibrium.p += kotlin.math.ln(recoveredRadius / radius)
            }
        }

        val ax = accelX / slot
        val ay = accelY / slot
        val aMag = sqrt(ax * ax + ay * ay)
        val aScale = max(spec.referenceAcceleration, 1e-3f)
        if (motionEnabled) {
            equilibrium.kx = spec.taperFromAcceleration * ax / (aScale + aMag) +
                spec.taperFromVelocity * nvx / (vRef + speed)
            equilibrium.ky = spec.taperFromAcceleration * ay / (aScale + aMag) +
                spec.taperFromVelocity * nvy / (vRef + speed)
        } else {
            equilibrium.kx = 0f
            equilibrium.ky = 0f
        }

        // Accommodation is a STATIONARY response (section 9, "stationary accommodation"): the
        // phone showed a held traverse breathing 30 px wider every time the finger passed between
        // two items, which no held drag in the recording does. It fades with speed and comes back
        // through its own spring when the finger stops.
        // A real stop, with hysteresis: engage after a dwell below the engage speed, let go
        // above the release speed (the owner's "keeps fluctuating" under a held swipe).
        if (mode == GlassPoseMode.Held && motionEnabled) {
            if (speed < spec.accommodationEngageSpeed) {
                slowFor += dt
            } else if (speed > spec.accommodationReleaseSpeed) {
                slowFor = 0f
                accommodating = false
            }
            if (!accommodating && slowFor >= spec.accommodationDwellSeconds) accommodating = true
        } else {
            slowFor = 0f
            accommodating = false
        }
        equilibrium.acc = if (accommodating) admittedSpine() else 0f

        // Motion adds a bounded horizontal spine; pressure only grows its rounded ends.
        // Pressure grows the capsule's rounded ends, not its straight middle. Phone T01
        // changes 284x162 -> roughly350x225; scaling the whole capsule predicts394px wide.
        // The rendered spine is already independent of pressure in GlassPoseFrame, and the
        // canonical grasp map accounts for its changing ratio to the expanded cap radius.
        val restSpine = reference.a
        var ex = restSpine
        var ey = 0f
        if (coupleTapArea) {
            // Bounded eighth-power response: shorter trips remain rounder, while a longer
            // trip puts more area into its spine. Normalize by body width, not item count.
            val effWidth = if (spec.tapDistanceLaw) min(reference.width, 1.38f * bar.height) else reference.width
            val speedFraction = abs(tapShapeVx) / (abs(tapShapeVx) + spec.tapAreaBodySpeed * reference.width).coerceAtLeast(1f)
            fun eighth(value: Float): Float { val square=value*value; val fourth=square*square; return fourth*fourth }
            val moving=eighth(speedFraction)
            val still=eighth(1f-speedFraction)
            val oneSlot = 1f - smoothstep(0.95f, 1.50f, tripBodies)
            val shortCompact = (0.33f + 0.14f * oneSlot) + 0.20f * (1f - oneSlot) * smoothstep(0.64f, 0.86f, tripProgress)
            if (spec.tapDistanceLaw) {
                // When the bubble stands up, as a share of its trip. Measured on IMG_7321 (22 December): a two-tab
                // tap's is 175.5 px tall 62 % along and 190.5 px by 85 %, still 188.5 px at 96 %; a one-tab tap's is
                // still its pill (169 px) 81 % along and 192 px at 95 %. So the rise is late, later on a short trip,
                // and the bubble lands tall. A four-slot trip is already 172 px tall at its midpoint (IMG_6698, the
                // reading GlassTapPhaseReferenceTest holds), so a long trip stands up earlier than those two alone
                // suggest. Authored: the ramps through the three readings; ours reads 170 px there, 181 px against
                // 175.5 at 62 % of the two-tab trip and 189 against 190.5 at 85 % (it stood up over the first
                // 22-40 % of the trip, which put a band along its rims 100 ms before iOS shows one).
                val longTrip = smoothstep(0.95f, 1.60f, tripBodies)
                val riseStart = 0.72f - 0.50f * longTrip
                val riseEnd = 0.84f - 0.36f * longTrip
                val fallStart = 0.975f - 0.057f * longTrip
                val fallEnd = 0.999f - 0.013f * longTrip
                val riseEnv = smoothstep(0.20f, 0.60f, tripBodies) * smoothstep(riseStart, riseEnd, tripProgress) *
                    smoothstep(fallEnd, fallStart, tripProgress)
                // How tall a tap's bubble stands in flight, as a share of its bar's height. Measured on IMG_7321
                // (22 December, the column through the bubble's centre): 190.5 and 191.5 px in a 189 px pressed bar
                // 133 and 167 ms into a two-tab trip, 192 px in 188.5 px 200 ms into a one-tab trip, so 1.008-1.018.
                // 1.074 stood the bubble 6-9 px proud at top and bottom, where iOS's is within 2.5 px of flush.
                tapRise = max(0.5f * bar.height * GlassTapBubbleHeightShare - reference.r, 0f) * riseEnv
                // How much of that rise a tap gets depends on how long the finger stayed (#247). On iOS a quick two-tab
                // tap's lens keeps its pill's height: its top is at row 467-468 on docs/1's shortest taps (the page changes
                // 17 ms after the bar brightens, the bar swells 7 px), 465 at 33 ms and 11 px, and 462-463 at 50 ms and
                // 15 px; its ink then reaches the lens's rims and flares there. The lens is as long either way, so what the
                // radius does not get goes to the spine. Authored ramp through those three (a lift is seen up to a frame
                // early here, on the last frame's clock); a selection without a press was never recorded and rises in full.
                if (tapPressed) {
                    pressRise = smoothstep(0.010f, 0.045f, if (pointerDownActive) now - pressStart else tapPressSeconds)
                }
                ex += tapRise * (1f - pressRise)
            }
            // Four slots: iOS's lens is about 304 px wide at mid-trip on a 251 px pill (a 3.1-body trip) and widens no
            // further, against 330 px on a 230 px pill 49 % into a 3.4-body one (IMG_6698). The gain ramps between those two
            // lengths and lets go after the first part of the trip. Authored (#247).
            val longGain = 0.9f - 0.8f * smoothstep(0.20f, 0.45f, tripProgress)
            val bodyGain = if (spec.tapDistanceLaw) shortCompact + (longGain - shortCompact) * smoothstep(2.8f, 3.44f, tripBodies) else 1f
            val moveDrive = moving / (moving + still).coerceAtLeast(1e-8f)
            // A one-tab trip is too slow for the speed term, so this arc stretches it. A quick tap's bubble does not get the
            // height (pressRise), and its trip is over before the spine gets the difference, so its arc is larger: on iOS it is
            // 353-360 px wide 200 ms in, on a 285 px pill, and ours was 321 (#247). .62 is inherited, the .38 authored, fitted.
            val shortArc = if (spec.tapDistanceLaw) (1f - 0.38f * pressRise) * oneSlot * smoothstep(0.03f, 0.24f, tripProgress) * smoothstep(0.85f, 0.48f, tripProgress) else 0f
            ex += spec.tapBodyElongation * effWidth * (1f + .3f * longTapDrive) * bodyGain * max(moveDrive, shortArc)
        } else if (!coupleReleaseArea && motionEnabled && speed2 > 1e-9f) {
            val horizontalSpeed2 = nvx * nvx
            val along = horizontalSpeed2 / (vRef * vRef + horizontalSpeed2)
            // The paired IMG6734/6735 states widen first, then flatten with little extra
            // width. An authored concave travel curve keeps that intermediate breadth
            // without raising the maximum spine extension. Tap/release curves stay separate.
            val travel = if (mode == GlassPoseMode.Held && spec.heldShapeGateOnly)
                speed2 / (spec.heldElongationSpeed * spec.heldElongationSpeed + speed2)
            else if (mode == GlassPoseMode.Held && spec.heldTravelPressureOmega > 0f) along * (2f - along) else along
            val holdBrake = if (spec.tapDistanceLaw && mode == GlassPoseMode.Held) {
                (1f - 0.65f * smoothstep(0.45f, 0.85f, wallCompression)) * (1f - 0.85f * wallRebound).coerceIn(0.25f, 1f)
            } else 1f
            ex += (if (maturingHold) 0.16f else if (tapMotion) spec.tapElongationSlots else spec.elongationSlots * holdBrake) * slot * travel
        }
        if (mode == GlassPoseMode.Held && motionEnabled && !lifts) ex += spec.heldSpineGrow * bar.height * formation
        equilibrium.dx = ex
        equilibrium.dy = ey

        // What grows with the hold is taken out of the states while the springs of everything else step them.
        if (lifts) {
            pose.p -= liftP; velocity.p -= liftPVelocity
            pose.dx -= liftDx; velocity.dx -= liftDxVelocity
        }
        // ---- step the shape states
        val so = spec.shapeOmega
        val sz = spec.shapeZeta
        val heldDecel = spec.tapDistanceLaw && mode == GlassPoseMode.Held && (speed < 3.5f || wallCompression > 0.55f) && reversalInterval > 0.12f
        val uFast = if (heldDecel && equilibrium.u < pose.u) max(so, 48f) else so
        val uZeta = if (heldDecel && equilibrium.u < pose.u) 1f else sz
        stepState(dt, pose.u, velocity.u, equilibrium.u, uFast, uZeta).let { pose.u = it[0]; velocity.u = it[1] }
        stepState(dt, pose.v, velocity.v, equilibrium.v, so, sz).let { pose.v = it[0]; velocity.v = it[1] }
        stepState(dt, pose.kx, velocity.kx, equilibrium.kx, so, sz).let { pose.kx = it[0]; velocity.kx = it[1] }
        stepState(dt, pose.ky, velocity.ky, equilibrium.ky, so, sz).let { pose.ky = it[0]; velocity.ky = it[1] }
        val po = spec.pressureOmega
        if (mode != GlassPoseMode.Held) heldGrown = false
        val heldHeight = heldGrown && spec.heldHeightOmega > 0f
        if (mode == GlassPoseMode.Held && form.value >= 0.98f && abs(equilibrium.p - pose.p) < 0.06f) heldGrown = true
        val pz = if (heldHeight) spec.heldHeightZeta else spec.pressureZeta
        // Subsiding after a release is slower than growing or being squeezed under a finger.
        val pressureRate = when {
            // Approximate a geometric area constraint faster than the spine's recovery;
            // this rate is authored, not a new touch/held response or measured Apple timing.
            recoilPressure -> max(spec.tapPressureOmega, 4f * spec.tapSpineOmega)
            heldHeight -> spec.heldHeightOmega
            mode == GlassPoseMode.Held && spec.heldTravelPressureOmega > 0f &&
                equilibrium.p < pose.p && speed2 > 1e-9f -> spec.heldTravelPressureOmega
            heldDecel && spec.heldTravelPressureOmega > 0f &&
                equilibrium.p > pose.p && pose.u > 0.02f -> max(po, 48f)
            transitPressure -> spec.tapPressureOmega
            stillReleasePressure && equilibrium.p < pose.p -> STILL_PRESSURE_FALL_OMEGA
            mode != GlassPoseMode.Held && equilibrium.p < pose.p -> spec.pressureFallOmega
            (heldNow || maturingHold) && spec.heldGrowthOmega > 0f && equilibrium.p > pose.p && form.value < 0.98f -> spec.heldGrowthOmega
            else -> po
        }
        takeReleaseSquash()
        if (!coupleArea) {
            stepState(dt, pose.p, velocity.p, equilibrium.p, pressureRate, pz).let { pose.p = it[0]; velocity.p = it[1] }
        }
        giveReleaseSquash(dt)
        stepState(dt, pose.acc, velocity.acc, equilibrium.acc, spec.accommodationOmega, 1f).let { pose.acc = it[0]; velocity.acc = it[1] }
        val twoSlotFall = if (spec.tapDistanceLaw) {
            1f - 0.18f * smoothstep(0.95f, 1.50f, tripBodies) * (1f - smoothstep(2.05f, 2.75f, tripBodies))
        } else 1f
        val spo = when {
            coupleReleaseArea && spec.releaseRecoveryOmega > 0f -> spec.releaseRecoveryOmega
            coupleTapArea && equilibrium.dx < pose.dx -> spec.tapSpineFallOmega * tapClock * twoSlotFall
            coupleTapArea -> spec.tapAreaSpineOmega * tapClock
            mode == GlassPoseMode.Released -> spec.spineReleaseOmega
            tapMotion -> spec.tapSpineOmega
            heldDecel && equilibrium.dx < pose.dx -> max(spec.spineOmega, 48f)
            else -> spec.spineOmega
        }
        val spz = when {
            coupleReleaseArea && spec.releaseRecoveryOmega > 0f -> spec.releaseRecoveryZeta
            coupleTapArea -> spec.tapAreaSpineZeta
            tapMotion -> spec.tapSpineZeta
            else -> spec.spineZeta
        }
        // The spring's last ring, under 2 % of the pill's width, is not worth a quarter second of frames.
        val spineFinishing = coupleTapArea && spec.tapDistanceLaw && tripProgress > .98f &&
            abs(pose.dx - equilibrium.dx) < .02f * reference.width
        stepState(dt, pose.dx, velocity.dx, equilibrium.dx, if (spineFinishing) 3f * spo else spo, if (spineFinishing) 1f else spz).let { pose.dx = it[0]; velocity.dx = it[1] }
        stepState(dt, pose.dy, velocity.dy, equilibrium.dy, spo, spz).let { pose.dy = it[0]; velocity.dy = it[1] }
        if (lifts) {
            // The height goes with the lift, the pressure is its logarithm.
            val grown = heldPressure.let { exp(it) } - 1f
            val height = max(1f + grown * lift.value, .5f)
            val flat = 1f - liftFlat.value
            liftP = kotlin.math.ln(height * flat)
            liftPVelocity = grown * lift.velocity / height - liftFlat.velocity / flat
            // What flattening takes off its two ends goes back on, and a little more: it is longer on its way than when it is held.
            val run = spec.heldSpineGrow * bar.height
            val longer = reference.r * (1f + grown) * (1f + LIFT_LONGER) + (reference.a + run) * LIFT_LONGER
            liftDx = run * lift.value + longer * liftFlat.value
            liftDxVelocity = run * lift.velocity + longer * liftFlat.velocity
            pose.p += liftP; velocity.p += liftPVelocity
            pose.dx += liftDx; velocity.dx += liftDxVelocity
        }
        if (tapWallEngaged) {
            // The shadow spine follows the same law as the real one, minus the wall's take.
            val fo = if (equilibrium.dx < tapFreeDx) spec.tapSpineFallOmega * tapClock * twoSlotFall else spec.tapAreaSpineOmega * tapClock
            stepState(dt, tapFreeDx, tapFreeDxVelocity, equilibrium.dx, fo, spz).let { tapFreeDx = it[0]; tapFreeDxVelocity = it[1] }
        }
        clampShape()
        if (tapWallEngaged) {
            val maxSpine = reference.a + spec.spineLimitSlots * max(bar.slotWidth, 1f)
            if (tapFreeDx > maxSpine) { tapFreeDxVelocity *= maxSpine / tapFreeDx; tapFreeDx = maxSpine }
            if (spec.tapDistanceLaw && tapFreeDx < reference.a && tapFreeDx < pose.dx) {
                // Eased, so a trip taken over in the middle of a recoil never steps.
                pose.dx += (tapFreeDx - pose.dx) * (1f - exp(-60f * dt))
                velocity.dx = min(velocity.dx, tapFreeDxVelocity)
            }
        } else {
            tapFreeDx = pose.dx
            tapFreeDxVelocity = velocity.dx
        }
        if (coupleReleaseArea && pose.dx < .002f) {
            // A zero spine is a circle. Negative doubled-angle length would rotate it
            // vertically. The legacy geometry uses exact zero as an unset reference spine,
            // so retain a subpixel positive length above that sentinel's epsilon.
            pose.dx = .002f
            if (velocity.dx < 0f) velocity.dx = 0f
        }
        if (coupleArea) {
            // Spring projected area, then derive radius from the ACTUAL spine. A second
            // independent radius spring would break the coupling and delay the flattening.
            val r0 = reference.r
            val restArea = kotlin.math.PI.toFloat() * r0 * r0 + 4f * reference.a * r0
            val phaseSpeed = abs(tapShapeVx) / max(tapDistance, reference.width * .9f)
            val q = phaseSpeed / (phaseSpeed + spec.tapAreaReferenceSpeed).coerceAtLeast(1e-5f)
            val excitation = q * q / (q * q + (1f - q) * (1f - q)).coerceAtLeast(1e-8f)
            val baseArea = restArea * (1f + spec.tapAreaGain * (1f + longTapDrive) * excitation)
            val areaTarget = if (coupleTapArea && spec.tapDistanceLaw) {
                val rTarget = r0 + tapRise * pressRise
                kotlin.math.PI.toFloat() * rTarget * rTarget + 4f * reference.a * rTarget
            } else baseArea
            tapArea.target = if (coupleReleaseArea) restArea else areaTarget
            val areaOmega = if (coupleReleaseArea) spec.pressureFallOmega
                else if (spec.tapDistanceLaw) (if (areaTarget > tapArea.value) 58f else 34f)
                else spec.tapAreaOmega * tapClock
            tapArea.step(dt, areaOmega, 1f)
            deriveTapRadius(coupleTapArea)
        }

        if (coupleTapArea && spec.tapAppearanceArea > 0f) {
            val restArea = kotlin.math.PI.toFloat()*reference.r*reference.r + 4f*reference.a*reference.r
            val extra = (tapArea.value/restArea - 1f).coerceAtLeast(0f)
            val q = extra/spec.tapAppearanceArea
            // The end wall shortens the real spine; the appearance reads the spine without it, so a landing
            // that meets the wall keeps the pigment of one that does not.
            val sdx = if (tapWallEngaged) tapFreeDx else pose.dx
            val svx = if (tapWallEngaged) tapFreeDxVelocity else velocity.dx
            val spine = kotlin.math.hypot(sdx, pose.dy)
            val spineScale = spec.tapAppearanceSpine * reference.width
            val axial = if (spineScale > 0f) (spine-reference.a).coerceAtLeast(0f)/spineScale else 0f
            val axialVelocity = if (spineScale > 0f && spine > reference.a && spine > 1e-5f)
                (sdx*svx + pose.dy*velocity.dy)/(spine*spineScale) else 0f
            val raw = q*q + axial*axial
            // C1 shoulder into a .95 ceiling: a moving inset never becomes the full held
            // material. Existing area/spine springs drive onset without a second lag.
            val shoulder = ((raw-.85f)/.2f).coerceIn(0f,1f)
            val rawDemand = if (raw<=.85f) raw else .85f+.2f*(shoulder-.5f*shoulder*shoulder)
            if (spec.tapDistanceLaw) {
                if (transit.value < 1e-3f) tapClearFloor = 0f
                val sig = smoothstep(0.20f, 0.60f, tripBodies)
                val clearStart = 0.04f + 0.15f * smoothstep(0.95f, 1.60f, tripBodies)
                val clearEnd = 0.28f + 0.22f * smoothstep(0.95f, 1.60f, tripBodies)
                val clearRamp = smoothstep(clearStart, clearEnd, tripProgress)
                // A two-tab bubble starts back to the pill from .82 of its trip, a one-tab one from .92; past that the
                // stretch alone no longer holds it clear, or the pill would still be glass 0.1 s after iOS's is dark (docs/1).
                val farTail = smoothstep(0.95f, 1.60f, tripBodies)
                val arrivalTail = smoothstep(0.990f, 0.920f - 0.10f * farTail, tripProgress)
                val floorCarry = tapClearFloor * smoothstep(0.96f, 0.72f, tripProgress)
                val spatialDemand = 0.95f * sig * max(clearRamp, floorCarry) * arrivalTail
                val demand = max(rawDemand * (1f - farTail * (1f - arrivalTail)) * max(clearRamp, floorCarry), spatialDemand).coerceIn(0f, 0.95f)
                transit.target = if (demand >= 0.94f && demand > transit.value) 0.965f else demand
                val omega = if (spec.tapAppearanceFallOmega > 0f && demand < transit.value) {
                    spec.tapAppearanceFallOmega
                } else 55f
                transit.step(dt, omega, 1f)
                if (transit.value > 0.95f) {
                    transit.value = 0.95f
                    if (transit.velocity > 0f) transit.velocity = 0f
                }
            } else {
                val slope = if(raw<=.85f) 1f else 1f-shoulder
                transit.target = rawDemand
                if (spec.tapAppearanceFallOmega > 0f && rawDemand < transit.value) {
                    // Long-trip pigment recovers after area and axial travel have subsided.
                    // Retain value/physical-time velocity instead of snapping to the lower demand.
                    transit.step(dt,spec.tapAppearanceFallOmega,1f)
                } else {
                    transit.value = rawDemand
                    transit.velocity = slope*2f*(q/spec.tapAppearanceArea*tapArea.velocity/restArea +
                        axial*axialVelocity)
                }
            }
        } else {
            // Carry value/real-time derivative through hold, release or cancellation; a
            // re-grab must not instantly recolour or resize the selected ink.
            tapClearFloor = 0f
            transit.target=0f
            val decayOmega = if (spec.tapDistanceLaw && mode == GlassPoseMode.Rest && spec.tapAppearanceFallOmega > 0f) {
                spec.tapAppearanceFallOmega
            } else spec.formOmega
            transit.step(dt,decayOmega,1f)
            if(abs(transit.value)<.0001f && abs(transit.velocity)<.002f)transit.snapTo(0f)
        }

        // ---- the centre
        if (mode == GlassPoseMode.Held && hasGrasp) {
            frame.update(reference, pose)
            frame.materialToRendered(graspQx, graspQy, scratch)
            val shapeX = scratch[0] - pose.cx
            val shapeY = scratch[1] - pose.cy
            // Preserve the grasp inside the anchor range. Beyond it, resist the target before
            // stepping, rather than clipping only the displayed centre and storing overshoot.
            // grabCentreFor still resolves raw intent, so the end tabs remain reachable.
            graspX.target = anchoredCentre(pointerX - shapeX) + shapeX
            graspY.target = pointerY
            val effectiveGraspOmega = if (holdCatchUpDist > 1f) {
                val rem = abs(graspX.target - graspX.value)
                val prog = (1f - rem / holdCatchUpDist).coerceIn(0f, 1f)
                val overSlots = (tapDistance / max(bar.slotWidth, 1f) - 1f).coerceAtLeast(0f)
                val startOmega = 58f - 36f * smoothstep(0.05f, 0.85f, overSlots)
                val midOmega = startOmega + (42f - startOmega) * smoothstep(0.22f, 0.85f, prog)
                if (rem <= 2.5f || prog >= 0.988f) {
                    holdCatchUpDist = 0f
                    spec.graspOmega
                } else {
                    midOmega + (spec.graspOmega - midOmega) * smoothstep(0.86f, 0.988f, prog)
                }
            } else spec.graspOmega
            graspX.step(dt, effectiveGraspOmega, 1f)
            graspY.step(dt, effectiveGraspOmega, 1f)
            val cap = (spec.pullFollowCapRatio * bar.height).coerceAtLeast(1e-4f)
            val pull = graspY.value - graspY0
            val response = tanh(spec.pullFollow * pull / cap)
            val follow = glassBoundedTravel(spec.pullFollow * pull, cap)
            pose.cx = graspX.value - shapeX
            pose.cy = across(graspY0 + follow - shapeY)
            updateShapeVelocity()
            velocity.cx = graspX.velocity - shapeVel[0]
            velocity.cy = (spec.pullFollow * (1f - response * response) * graspY.velocity - shapeVel[1]) * spec.graspFollowAcross
        } else if (coupleReleaseEdge) {
            val leadBefore = releaseEdge.value
            releaseEdge.step(dt, spec.centreOmega, spec.centreZeta)
            if (twoEdge) {
                // The bar's end is a wall: the leading edge stops at it instead of flying past.
                // A body already protruding at release holds where it is (no jump) until the
                // spring draws it back. Resolved after the step, so the stop does not depend
                // on the frame cadence.
                // A formed lens may press past the end ([GlassPoseSpec.releaseWallGive]); that give
                // recedes with the formation and brings the leading edge back with it.
                val give = spec.releaseWallGive * bar.height
                val wall = (if (endpointDirection > 0f) bar.width else 0f) +
                    endpointDirection * give * form.value.coerceIn(0f, 1f)
                val wallVelocity = if (form.value > 0f && form.value < 1f) endpointDirection * give * form.velocity else 0f
                if (give > 0f) {
                    if (endpointDirection * (releaseEdge.value - wall) > 0f) {
                        // Reaching the wall from inside stops there; a body already beyond it (the
                        // wall receding, or released past the give) is drawn back at a bounded
                        // rate, so it never jumps.
                        val from = if (endpointDirection * (leadBefore - wall) > 0f) leadBefore else wall
                        val pull = min(endpointDirection * (from - wall), WALL_PULL_HEIGHTS * bar.height * dt)
                        releaseEdge.value = from - endpointDirection * pull
                        releaseEdge.velocity = if (from == wall || pull < endpointDirection * (from - wall)) {
                            if (from == wall) wallVelocity else -endpointDirection * WALL_PULL_HEIGHTS * bar.height
                        } else wallVelocity
                    }
                } else if (endpointDirection * releaseEdge.velocity > 0f && endpointDirection * (releaseEdge.value - wall) > 0f) {
                    releaseEdge.value = if (endpointDirection * (leadBefore - wall) > 0f) leadBefore else wall
                    releaseEdge.velocity = 0f
                }
                // The leading edge meets the bar's end: the impact takes the trailing edge's speed,
                // once. Not at the lift: a lens released far from the end travels whole until then.
                val end = if (endpointDirection > 0f) bar.width else 0f
                if (!releaseTrailImpact && endpointDirection * (releaseEdge.value - end) >= -RELEASE_IMPACT_REACH * bar.height) {
                    releaseTrailImpact = true
                    if (!releaseSquashed) releaseSquash.velocity -= spec.releaseSquash + (spec.releaseSquashHeld - spec.releaseSquash) *
                        smoothstep(RELEASE_FLICK_SECONDS, RELEASE_HOLD_SECONDS, tapPressSeconds)
                    releaseSquashed = true
                    releaseTrail.velocity *= spec.releaseTrailingCarry
                }
                // A middle tab has no wall, but the lens is squashed there as well ([GlassPoseSpec.releaseSquashMiddle]).
                if (!releaseSquashed && spec.releaseSquashMiddle > 0f && restIndex > 0 && restIndex < bar.count - 1 &&
                    endpointDirection * (releaseEdge.value - releaseEdge.target) >= -RELEASE_IMPACT_REACH * bar.height) {
                    releaseSquashed = true
                    releaseSquash.velocity -= spec.releaseSquashMiddle
                }
                // Tabs far inside the bar never bring the edge to its end: nothing would take the width off again.
                val meetsEnd = (restIndex == 0 || restIndex == bar.count - 1) &&
                    endpointDirection * (releaseEdge.target - end) > -RELEASE_IMPACT_REACH * bar.height
                if (spec.releaseCarriedWidth > 0f && !releaseTrailImpact && meetsEnd) {
                    // Not at the end yet: the lens travels whole, so its trailing edge keeps the held width behind the pill's.
                    val rest = releaseTrail.target
                    releaseTrail.target = rest - endpointDirection * spec.releaseCarriedWidth * bar.height
                    releaseTrail.step(dt, spec.centreOmega, spec.centreZeta)
                    releaseTrail.target = rest
                } else if (spec.releaseTrailingInOmega > 0f && endpointDirection * releaseTrail.velocity > 0f) {
                    val behind = (-endpointDirection * (releaseTrail.value - releaseTrail.target)).coerceAtLeast(0f) /
                        max(reference.width, 1f)
                    val capped = spec.releaseTrailingCap > 0f
                    val zeta = if (!capped) spec.releaseTrailingInZeta else RELEASE_TRAIL_SLOW_ZETA +
                        (spec.releaseTrailingInZeta - RELEASE_TRAIL_SLOW_ZETA) *
                        smoothstep(RELEASE_TRAIL_SLOW_SLOTS, RELEASE_TRAIL_FAST_SLOTS, releaseLiftSlots)
                    releaseTrail.step(dt, spec.releaseTrailingInOmega * (1f + spec.releaseTrailingStiffening * behind), zeta)
                    if (capped && releaseTrailImpact) {
                        val most = (spec.releaseTrailingCap + RELEASE_TRAIL_CAP_RISE * behind) * max(bar.slotWidth, 1f)
                        if (endpointDirection * releaseTrail.velocity > most) releaseTrail.velocity = endpointDirection * most
                    }
                } else {
                    releaseTrail.step(dt, spec.releaseRecoveryOmega, spec.releaseRecoveryZeta)
                }
                // The spine is what the two edges leave beside the caps; never shorter than a
                // circle, which stops the trailing edge instead of inverting the capsule.
                val caps = reference.r * exp(pose.p) + max(pose.acc, 0f)
                val capsVelocity = reference.r * exp(pose.p) * velocity.p + if (pose.acc > 0f) velocity.acc else 0f
                val minimum = caps + .002f
                val eu = strainScale()
                if (endpointDirection * (releaseEdge.value - releaseTrail.value) < 2f * minimum * eu) {
                    releaseTrail.value = releaseEdge.value - endpointDirection * 2f * minimum * eu
                    releaseTrail.velocity = releaseEdge.velocity - endpointDirection * 2f * capsVelocity * eu
                }
                // The edges are rendered extents; the held travel strain scales the body by e^u.
                val half = endpointDirection * (releaseEdge.value - releaseTrail.value) * .5f
                pose.dx = half / eu - caps
                velocity.dx = (endpointDirection * (releaseEdge.velocity - releaseTrail.velocity) * .5f -
                    (if (eu != 1f) half * velocity.u else 0f)) / eu - capsVelocity
                pose.dy = 0f; velocity.dy = 0f
            }
            pose.cx = releaseEdge.value - endpointDirection * landingHalfWidth()
            velocity.cx = releaseEdge.velocity - endpointDirection * landingHalfWidthVelocity()
            stepState(dt, pose.cy, velocity.cy, bar.centreY, spec.centreOmega, spec.centreZeta)
                .let { pose.cy = it[0]; velocity.cy = it[1] }
        } else {
            val targetX = bar.centreOf(restIndex)
            val targetY = bar.centreY
            if (!motionEnabled) {
                pose.cx = targetX; pose.cy = targetY
                velocity.cx = 0f; velocity.cy = 0f
            } else {
                val co = spec.centreOmega * tapClock
                val cz = spec.centreZeta
                stepState(dt, pose.cx, velocity.cx, targetX, co, cz).let { pose.cx = it[0]; velocity.cx = it[1] }
                stepState(dt, pose.cy, velocity.cy, targetY, co, cz).let { pose.cy = it[0]; velocity.cy = it[1] }
                if (coupleTapArea) applyTapEndWall(targetX, dt)
            }
        }

        if (coupleReleaseArea && !twoEdge) {
            // Existing centre deceleration supplies a bounded shape impulse; no new
            // pointer force or off-axis squeeze is assigned to the selector.
            val driverBefore = if (coupleReleaseEdge) edgeVx else vx
            val driverAfter = if (coupleReleaseEdge) releaseEdge.velocity else velocity.cx
            val displacement = if (coupleReleaseEdge) releaseEdge.target - releaseEdge.value else
                bar.centreOf(restIndex) - pose.cx
            val towardEndpoint = driverBefore * displacement >= 0f
            val distance = abs(displacement) / (reference.width * .25f)
            val proximity = exp(-distance * distance)
            if (towardEndpoint) velocity.dx -= spec.releaseImpactGain * proximity *
                (abs(driverBefore) - abs(driverAfter)).coerceAtLeast(0f)
        }
        applyTapRecoil(dt, coupleTapArea)
        frame.update(reference, pose)

        // ---- contact
        // Held has NO resting-bar contact: a held body is permitted to protrude. A released body
        // regains it only once it is entirely back inside the margin.
        val wantsContact = if (lifts) false else when (mode) {
            // The new tap-only source protrudes on a short trip. Resting-bar contact is
            // therefore not a valid constraint on every travelling tap frame.
            GlassPoseMode.TapTransit, GlassPoseMode.PressPending -> !coupleTapArea && !maturingHold
            GlassPoseMode.Held -> false
            // Section 5.1: a released body regains resting contact only after the whole body is
            // back inside the margin AND its next predicted step is feasible. While the held
            // material is still subsiding its own pressure equilibrium is still larger than the
            // bar, so engaging contact there sets the pressure spring fighting the wall every
            // substep and reports a stream of failures for a body that has simply not finished
            // shrinking yet.
            GlassPoseMode.Released ->
                !coupleReleaseArea && (!releasedFromHold || (
                    form.value < CONTACT_REGAIN_FORMATION &&
                        pose.acc <= CONTACT_REGAIN_ACCOMMODATION &&
                        insideRestEnvelope(CONTACT_REGAIN_MARGIN)
                    ))
            else -> true
        }
        if (wantsContact) {
            applyContact(dt)
        } else {
            solverFailed = false
        }

        stepHeldRecoil(dt)
        wallCompression = applyHeldEndWall()
        wallCushion.target = wallCompression
        wallCushion.step(dt, WALL_CUSHION_OMEGA, 1f)
        if (wallCushion.value < 1e-3f && abs(wallCushion.velocity) < 1e-2f && wallCushion.target == 0f) {
            wallCushion.snapTo(0f)
        }
        if (wallCompression > 0.65f && wallCompression > wallRebound) {
            wallRebound = wallCompression
        } else if (wallRebound > 0f) {
            val pushingWall = mode == GlassPoseMode.Held && wallCompression > 0.92f &&
                (if (pose.cx < bar.width / 2f) pointerVx <= 0f else pointerVx >= 0f)
            val decay = if (pushingWall) 0f
                else if (mode == GlassPoseMode.Held) WALL_REBOUND_HELD_DECAY else WALL_REBOUND_DECAY
            if (decay > 0f) {
                wallRebound *= exp(-decay * dt)
                if (wallRebound < 1e-3f) wallRebound = 0f
            }
        }
        frame.squircle = squircle
        frame.wallShare = wallShare
        frame.squircleExponent = squircleExponent
        frame.update(reference, pose)
        pressureLog = pose.p
        // The spine state's own length, without the accommodation the frame folds into it: the
        // elongation is what motion added, reported apart from what content asked for.
        val restHalfSpine = reference.a
        val spineLength = sqrt(pose.dx * pose.dx + pose.dy * pose.dy)
        elongationPx = max(spineLength - restHalfSpine, 0f)
        strainMagnitude = elongationPx / max(restHalfSpine + reference.r * frame.expP, 1f)
        captureLastGood()
        recordQuiet()

        if (mode == GlassPoseMode.PressPending && heldNow) {
            // The material the hold owns is what the finger touched when it went DOWN, on the
            // body as it is now; the grasp then tracks wherever the finger has moved since. With
            // every pre-slop move now reported, taking the current pointer here made a press
            // beside the pill grasp the pill's own material once the finger had drifted onto it,
            // and the body then trailed the finger by that offset for the whole drag.
            acquireGrasp(downX, downY, downOnBody)
            mode = GlassPoseMode.Held
        }
        if (mode == GlassPoseMode.Released || mode == GlassPoseMode.TapTransit) {
            val settled = abs(pose.cx - bar.centreOf(restIndex)) < 0.25f &&
                abs(velocity.cx) < 1.5f && abs(velocity.cy) < 1.5f &&
                pose.rho < 0.005f && abs(pose.p) < 0.005f && form.value < 0.01f &&
                abs(spineLength - restHalfSpine) < 0.25f &&
                abs(velocity.dx) < 1.5f && abs(velocity.dy) < 1.5f
            // Radius and spine exchange area, so their errors can oppose each other.
            // Bound the actual horizontal/vertical contour offsets, not the sum of
            // absolute state errors. One eighth of a pixel is the authored finish threshold.
            val radiusError = reference.r * (exp(pose.p) - 1f)
            val visuallySettledArea = coupleArea && quietSteps >= QUIET_STEPS &&
                abs(pose.cx - bar.centreOf(restIndex)) < .125f &&
                abs(pose.cy - bar.centreY) < .125f && form.value < .01f &&
                abs(spineLength - restHalfSpine + radiusError) < .125f && abs(radiusError) < .125f
            // A slower short tap can have small velocity while its coupled radius/spine
            // still leave a visible contour error. Do not let the older separate-state
            // threshold snap this path early at small sizes or a different frame cadence.
            val radiusVelocity = reference.r * exp(pose.p) * velocity.p
            val slowTapQuiet = maxOf(abs(velocity.cx), abs(radiusVelocity),
                abs(velocity.dx + radiusVelocity)) < reference.width * .002f
            val recoilSettled = abs(tapRecoil.value) < .1f && abs(tapRecoil.velocity) < 1.5f
            val liftSettled = !lifts || abs(lift.value) < REST_FORMATION && abs(lift.velocity) < .05f
            val canFinish = liftSettled && recoilSettled && releaseSquash.value == 0f && if (coupleTapArea && tapClock < 1f && (!spec.tapDistanceLaw || tripBodies < 2.2f))
                visuallySettledArea && slowTapQuiet else settled || visuallySettledArea
            if (canFinish) {
                if (coupleArea) {
                    // Finish coupled motion at exact rest without discarding an in-progress transit refill,
                    // so transitAppearance never perturbs pose coordinates or held formation.
                    val savedTransit = transit.value
                    val savedTransitVel = transit.velocity
                    snapToRest(restIndex)
                    if (spec.tapDistanceLaw && savedTransit >= 1e-4f) {
                        transit.value = savedTransit
                        transit.velocity = savedTransitVel
                        transit.target = 0f
                    }
                } else {
                    mode = GlassPoseMode.Rest
                    tapDistance = 0f
                    tapAreaActive = false
                }
            }
        }
    }

    private val shapeVel = FloatArray(2)

    /** The rendered body's extra width from [GlassPoseSpec.heldTravelStrain]; exactly 1 without it. */
    private fun strainScale(): Float = if (spec.heldTravelStrain > 0f) exp(pose.u) else 1f

    /**
     * [GlassPoseSpec.tapEndWallReach]: a coupled tap landing on an end tab has its leading end pushed back once it passes the reach
     * past its resting end. The excess comes through a soft knee (`e^2 / (e + k)`, C1 at the limit) out of the
     * spine (or, one-sided, half from the spine and half from the centre), and the spine's outward growth is damped
     * in proportion. The transit appearance reads the spine without the wall ([tapFreeDx]). The take is per
     * 1/960 s step and scales with a shorter one, so a frame's remainder step does not count as a whole one.
     * Fitted on two-slot trips only (the recordings' bars have three tabs). Without [GlassPoseSpec.tapDistanceLaw] the
     * wall fades out by three slots, like the slot clock; under it the wall is the same for every trip.
     */
    private fun applyTapEndWall(targetX: Float, dt: Float) {
        @OptIn(LiquidGlassDiagnosticApi::class)
        val knob = LiquidGlassDiagnostics.tapEndWall
        val reach = knob?.getOrNull(0) ?: spec.tapEndWallReach
        if (!(reach >= 0f)) return
        val side = when {
            bar.count < 2 -> return
            restIndex == bar.count - 1 -> 1f
            restIndex == 0 -> -1f
            else -> return
        }
        val limit = targetX + side * (reference.r + reference.a + reach * bar.height)
        val excess = side * (pose.cx + side * landingHalfWidth() - limit)
        if (excess <= 0f) return
        val knee = ((knob?.getOrNull(1) ?: spec.tapEndWallKnee) * bar.height).coerceAtLeast(1e-3f)
        val oneSided = knob?.getOrNull(2)?.let { it >= .5f } ?: spec.tapEndWallOneSided
        val far = if (spec.tapDistanceLaw && knob == null) 0f else (tapDistance / max(bar.slotWidth, 1f) - 2f).coerceIn(0f, 1f)
        val share = (dt * 960f).coerceAtMost(1f) * (1f - far * far * (3f - 2f * far))
        if (share <= 0f) return
        tapWallEngaged = true
        val taken = share * excess * excess / (excess + knee)
        val eu = strainScale()
        if (oneSided) {
            pose.dx -= .5f * taken / eu
            pose.cx -= side * .5f * taken
        } else {
            pose.dx -= taken / eu
        }
        if (velocity.dx > 0f) velocity.dx *= 1f - share * excess / (excess + knee)
        // The tap's radius is derived from its area and its actual spine earlier in the step; derive it again from
        // the shortened spine, so the body a frame samples is the same however the frame was cut into steps.
        deriveTapRadius(coupleTapArea = true)
    }

    /**
     * [GlassPoseSpec.tapRecoilGain]: step the trailing end's landing recoil and apply it to the pose (half of the take
     * from the centre, half from the spine, so the leading end stays put). [driven] is false once a press starts to
     * mature into a hold: the recoil then only relaxes.
     */
    private fun applyTapRecoil(dt: Float, driven: Boolean) {
        if (!spec.tapDistanceLaw || !(spec.tapRecoilGain > 0f) || (mode != GlassPoseMode.TapTransit && mode != GlassPoseMode.PressPending)) return
        if (driven) {
            val target = bar.centreOf(restIndex)
            tapRecoilSide = if (target >= tapStartX) 1f else -1f
            val along = (1f - abs(target - pose.cx) / tapDistance).coerceIn(0f, 1f)
            tapRecoil.target = spec.tapRecoilGain / spec.tapRecoilOmega * smoothstep(spec.tapRecoilFrom, 1f, along) *
                max(tapRecoilSide * velocity.cx, 0f) * min(1f, 1.9f * reference.width / tapDistance)
        } else tapRecoil.target = 0f
        // iOS's trailing end is home 0.33 s after its deepest point; the spring's own tail would take twice that.
        val finishing = tapRecoil.target < tapRecoil.value && tapRecoil.value < .04f * reference.width
        tapRecoil.step(dt, if (finishing) 4f * spec.tapRecoilOmega else spec.tapRecoilOmega, if (finishing) 1f else spec.tapRecoilZeta)
        tapRecoilTake = tapRecoil.value.coerceIn(0f, max(2f * (pose.dx - .002f), 0f))
        pose.cx += tapRecoilSide * .5f * tapRecoilTake
        pose.dx -= .5f * tapRecoilTake
    }

    /** Another motion takes over: what the recoil took stays in the pose, and its speed joins the pose's own. */
    private fun absorbTapRecoil() {
        if (tapRecoilTake > 0f) {
            velocity.cx += tapRecoilSide * .5f * tapRecoil.velocity
            velocity.dx -= .5f * tapRecoil.velocity
            if (tapAreaActive) {
                // The area carries on from the shortened body, or the next step would swell it back.
                val r = reference.r * exp(pose.p)
                val spine = sqrt(pose.dx * pose.dx + pose.dy * pose.dy)
                tapArea.value = kotlin.math.PI.toFloat() * r * r + 4f * min(spine, reference.a) * r
                tapWallEngaged = false
                tapFreeDx = pose.dx
                tapFreeDxVelocity = velocity.dx
            }
        }
        tapRecoil.snapTo(0f)
        tapRecoilTake = 0f
    }

    /** Takes the squash out of the pose, so the pressure spring only sees its own state. A lens caught again keeps it. */
    private fun takeReleaseSquash() {
        if (mode == GlassPoseMode.Released) {
            pose.p -= releaseSquashP; velocity.p -= releaseSquashV
        } else releaseSquash.snapTo(0f)
        releaseSquashP = 0f; releaseSquashV = 0f
    }

    private fun giveReleaseSquash(dt: Float) {
        if (releaseSquash.value == 0f && releaseSquash.velocity == 0f) return
        releaseSquash.step(dt, spec.releaseSquashOmega, spec.releaseSquashZeta)
        if (abs(releaseSquash.value) < .001f && abs(releaseSquash.velocity) < .02f) releaseSquash.snapTo(0f)
        releaseSquashP = releaseSquash.value; releaseSquashV = releaseSquash.velocity
        pose.p += releaseSquashP; velocity.p += releaseSquashV
    }

    /** [GlassPoseSpec.heldRecoilGain], stepped on the finger as the lens may follow it (bounded past the end tabs). */
    private fun stepHeldRecoil(dt: Float) {
        if (mode != GlassPoseMode.Held && (heldRecoil.value != 0f || heldRecoil.velocity != 0f)) {
            heldRecoil.step(dt, HELD_RECOIL_RELEASED_OMEGA, spec.heldRecoilZeta)
            if (abs(heldRecoil.value) < .05f && abs(heldRecoil.velocity) < 1f) clearHeldRecoil()
            return
        }
        if (!(spec.heldRecoilGain > 0f) || mode != GlassPoseMode.Held || !hasGrasp || !motionEnabled) return
        val finger = anchoredCentre(pointerX - graspQx)
        if (!heldFollowing) { heldFollow.snapTo(finger); heldFollowing = true }
        calmHeldRecoil(dt)
        val before = heldFollow.velocity
        heldFollow.target = finger
        heldFollow.step(dt, spec.heldRecoilFollow, 1f)
        heldRecoil.velocity += spec.heldRecoilGain * (1f - heldTurning) * (heldFollow.velocity - before)
        heldRecoil.step(dt, spec.heldRecoilOmega, spec.heldRecoilZeta)
        // The side turns only while the finger moves, so a lens that has stopped still knows which end was behind.
        val speed = (heldFollow.velocity / max(bar.slotWidth, 1f) / HELD_SIDE_SLOTS).coerceIn(-1f, 1f)
        heldSide += ((if (speed > 0f) 1f else if (speed < 0f) -1f else 0f) - heldSide) *
            (1f - exp(-dt * HELD_SIDE_OMEGA * abs(speed)))
    }

    /** A finger that turns round without stopping: the recoil fades, and the next stroke starts little of it. */
    private fun calmHeldRecoil(dt: Float) {
        val run = pointerVx / max(bar.slotWidth, 1f)
        val turns = heldRun * run < 0f
        if (turns) heldTurning = max(heldTurning, (min(abs(run), abs(heldRun)) / HELD_TURN_SLOTS).coerceIn(0f, 1f))
        if (abs(run) >= abs(heldRun) || turns && abs(run) > .2f * HELD_TURN_SLOTS) heldRun = run
        else heldRun *= exp(-dt / HELD_RUN_SECONDS)
        heldTurning *= exp(-dt / HELD_TURN_SECONDS)
        val keep = exp(-dt * HELD_TURN_OMEGA * heldTurning)
        heldRecoil.value *= keep
        heldRecoil.velocity *= keep
    }

    /** The finger has left: nothing drives the recoil any more, and [stepHeldRecoil] lets it run down. */
    private fun letHeldRecoilSwingOut() {
        if (!motionEnabled) return clearHeldRecoil()
        heldFollow.snapTo(0f)
        heldFollowing = false
        heldRun = 0f
        heldTurning = 0f
    }

    /** A new touch finds the lens as it stands and moves: the recoil of the last hold becomes part of the pose. */
    private fun takeOverHeldRecoil() {
        if (mode == GlassPoseMode.Held || (heldRecoil.value == 0f && heldRecoil.velocity == 0f)) return
        velocity.cx -= .5f * heldRecoil.velocity
        velocity.dx += .5f * heldSide * heldRecoil.velocity
        clearHeldRecoil()
    }

    /** No recoil from here on. The pose keeps the place it has. */
    private fun clearHeldRecoil() {
        heldRecoil.snapTo(0f)
        heldFollow.snapTo(0f)
        heldFollowing = false
        heldSide = 0f
        heldRun = 0f
        heldTurning = 0f
        recoilCx = 0f
        recoilDx = 0f
        recoilP = 0f
    }

    /**
     * Takes [take] px off the lens's width. Its radius rises to keep the capsule's area (`pi r^2 + 4 s r`), or [rise] of
     * that. False if no lens would be left.
     */
    private fun narrow(take: Float, rise: Float): Boolean {
        val eu = strainScale()
        val r = reference.r * exp(pose.p)
        val acc = max(pose.acc, 0f)
        val s = pose.dx + acc
        val half = (r + s) - .5f * take / eu
        if (half <= 1f) return false
        val pi = kotlin.math.PI.toFloat()
        val wallGain = 0.42f + 0.36f * (take / (0.18f * max(bar.height, 1f))).coerceIn(0f, 1f)
        val takenSp = min(s, (1f - wallGain) * 0.5f * take / eu)
        val area = pi * r * r + 4f * (s - takenSp) * r
        val disc = 4f * half * half - (4f - pi) * area
        // No room left for a spine: the lens is a circle of the width it has.
        val kept = if (disc > 0f) min((2f * half - sqrt(disc)) / (4f - pi), half) else half
        val radius = if (rise == 1f) kept else r + rise * (kept - r)
        // Retain a subpixel positive spine above GlassPoseFrame.update's 1e-3f unset-spine sentinel so
        // releasing a wall-compressed throw never jumps from the sentinel back to reference.a.
        pose.dx = max(half - radius - acc, 0.002f)
        pose.p = kotlin.math.ln(radius / reference.r)
        return true
    }

    /**
     * What a held lens's shape gives to motion and to the bar's end, on top of its free pose: [GlassPoseSpec.heldRecoilGain]
     * (which outlives the hold), then [pressHeldEndWall]. A pure function of the free pose and the recoil: what it changes is stored and given back at
     * the start of the next step.
     */
    private fun applyHeldEndWall(): Float {
        val cx = pose.cx; val dx = pose.dx; val p = pose.p
        var recoil = 0f
        if (heldRecoil.value != 0f) {
            val wider = heldSide * heldRecoil.value
            if (wider >= 0f) {
                pose.dx += .5f * wider / strainScale()
                pose.cx -= .5f * heldRecoil.value
            } else if (narrow(-wider, HELD_RECOIL_RISE)) {
                pose.cx -= .5f * heldRecoil.value
                if (mode == GlassPoseMode.Held) recoil = -wider
            }
        }
        recoilCx = pose.cx - cx; recoilDx = pose.dx - dx; recoilP = pose.p - p
        // The outline of a pressed lens was measured on a stop at the end, so a stop gets it as well.
        val share = max(pressHeldEndWall(), (recoil / (WALL_CUSHION_SCALE * max(bar.height, 1f))).coerceIn(0f, 1f))
        heldWallCx = pose.cx - cx - recoilCx; heldWallDx = pose.dx - dx - recoilDx; heldWallP = pose.p - p - recoilP
        return share
    }

    /**
     * [GlassPoseSpec.heldEndWallReach]: a held lens whose end has passed the reach beyond the bar's resting end gives
     * the excess back through a soft knee (`e^2 / (e + k)`). The end facing the bar's middle stays where the finger
     * put it, so the lens narrows by the take and its centre moves in by half of it ([narrow]).
     */
    private fun pressHeldEndWall(): Float {
        @OptIn(LiquidGlassDiagnosticApi::class)
        val knob = LiquidGlassDiagnostics.heldEndWall
        val reach = knob?.getOrNull(1) ?: spec.heldEndWallReach
        if (!(reach >= 0f) || mode != GlassPoseMode.Held || !hasGrasp || !motionEnabled) return 0f
        val side = if (pose.cx > bar.width / 2f) 1f else -1f
        val eu = strainScale()
        val r = reference.r * exp(pose.p)
        val s = pose.dx + max(pose.acc, 0f)
        val wall = (if (side > 0f) bar.width else 0f) + side * reach * bar.height
        val excess = side * (pose.cx + side * (r + s) * eu - wall)
        if (excess <= 0f) return 0f
        val knee = ((knob?.getOrNull(2) ?: spec.heldEndWallKnee) * bar.height).coerceAtLeast(1e-3f)
        val take = excess * excess / (excess + knee)
        if (!narrow(take, 1f)) return 0f
        pose.cx -= side * .5f * take
        return (take / (WALL_CUSHION_SCALE * max(bar.height, 1f))).coerceIn(0f, 1f)
    }

    /** Derive [GlassPose.p] and its derivative from `tapArea` and the current spine, including [GlassPoseSpec.tapEndWallBulge] when wall-compressed. */
    private fun deriveTapRadius(coupleTapArea: Boolean) {
        val r0 = reference.r
        val pi = kotlin.math.PI.toFloat()
        val restArea = pi * r0 * r0 + 4f * reference.a * r0
        @OptIn(LiquidGlassDiagnosticApi::class)
        val bulge = LiquidGlassDiagnostics.tapEndWall?.getOrNull(3) ?: spec.tapEndWallBulge
        val barH = max(bar.height, 1f)
        val spine = kotlin.math.hypot(pose.dx, pose.dy)
        val spineVelocity = if (spine > 1e-5f) (pose.dx * velocity.dx + pose.dy * velocity.dy) / spine else 0f
        if (coupleTapArea && spec.tapDistanceLaw) {
            val coreArea = tapArea.value.coerceAtLeast(restArea * .5f)
            val rCore = coreArea / (sqrt(4f * reference.a * reference.a + pi * coreArea) + 2f * reference.a)
            val drCore = tapArea.velocity / ((2f * pi * rCore + 4f * reference.a) * rCore).coerceAtLeast(1e-5f) * rCore
            val freeSp = if (tapWallEngaged) min(max(tapFreeDx, 0f), reference.a) else min(spine, reference.a)
            val freeSpVel = if (tapWallEngaged) (if (tapFreeDx < reference.a) tapFreeDxVelocity else 0f) else (if (spine < reference.a) spineVelocity else 0f)
            val wallShort = if (tapWallEngaged) max(freeSp - spine, 0f) else 0f
            val wallShortVel = if (tapWallEngaged && freeSp > spine) (freeSpVel - spineVelocity) else 0f
            val effSp = freeSp - .22f * wallShort
            val effSpVel = freeSpVel - .22f * wallShortVel
            val wallLift = if (tapWallEngaged && bulge > 0f) bulge * (tapFreeDx - pose.dx).coerceAtLeast(0f) / barH else 0f
            val wallLiftVel = if (tapWallEngaged && bulge > 0f && tapFreeDx > pose.dx) bulge * (tapFreeDxVelocity - velocity.dx) / barH else 0f
            val area = coreArea * (1f + wallLift)
            val areaVelocity = tapArea.velocity * (1f + wallLift) + coreArea * wallLiftVel
            val radius = if (spine >= reference.a) {
                rCore * (1f + .35f * wallLift)
            } else {
                area / (sqrt(4f * effSp * effSp + pi * area) + 2f * effSp)
            }
            pose.p = kotlin.math.ln(radius / r0)
            velocity.p = if (spine >= reference.a) {
                (drCore * (1f + .35f * wallLift) + rCore * .35f * wallLiftVel) / radius.coerceAtLeast(1e-5f)
            } else {
                (areaVelocity - 4f * radius * effSpVel) / ((2f * pi * radius + 4f * effSp) * radius).coerceAtLeast(1e-5f)
            }
            return
        }
        val wallComp = if (coupleTapArea && tapWallEngaged && bulge > 0f) {
            (tapFreeDx - pose.dx).coerceAtLeast(0f) / barH
        } else 0f
        val areaScale = 1f + bulge * wallComp
        val area = (tapArea.value * areaScale).coerceAtLeast(restArea * .5f)
        val areaVelocity = if (wallComp > 0f) {
            tapArea.velocity * areaScale + tapArea.value * bulge * (tapFreeDxVelocity - velocity.dx) / barH
        } else tapArea.velocity
        val radius = area / (sqrt(4f * spine * spine + pi * area) + 2f * spine)
        pose.p = kotlin.math.ln(radius / r0)
        velocity.p = (areaVelocity - 4f * radius * spineVelocity) /
            ((2f * pi * radius + 4f * spine) * radius).coerceAtLeast(1e-5f)
    }

    private fun landingHalfWidth(): Float = (reference.r * exp(pose.p) +
        pose.dx + max(pose.acc, 0f)) * strainScale()

    private fun landingHalfWidthVelocity(): Float {
        val eu = strainScale()
        val base = reference.r * exp(pose.p) + pose.dx + max(pose.acc, 0f)
        return (reference.r * exp(pose.p) * velocity.p + velocity.dx + (if (pose.acc > 0f) velocity.acc else 0f)) * eu +
            if (eu != 1f) base * eu * velocity.u else 0f
    }

    private fun updateShapeVelocity() {
        val h = 1f / 4800f
        val out = scratchDeriv
        var loX = 0f; var loY = 0f; var hiX = 0f; var hiY = 0f
        for (side in 0..1) {
            val sign = if (side == 0) -1 else 1
            scratchPose.set(pose)
            scratchPose.u += sign * h * velocity.u
            scratchPose.v += sign * h * velocity.v
            scratchPose.kx += sign * h * velocity.kx
            scratchPose.ky += sign * h * velocity.ky
            scratchPose.p += sign * h * velocity.p
            scratchPose.acc += sign * h * velocity.acc
            scratchPose.dx += sign * h * velocity.dx
            scratchPose.dy += sign * h * velocity.dy
            scratchPose.cx = 0f
            scratchPose.cy = 0f
            derivFrame.update(reference, scratchPose)
            derivFrame.materialToZ(graspQx, graspQy, out)
            derivFrame.zToRendered(out[0], out[1], out)
            if (sign < 0) { loX = out[0]; loY = out[1] } else { hiX = out[0]; hiY = out[1] }
        }
        shapeVel[0] = (hiX - loX) / (2f * h)
        shapeVel[1] = (hiY - loY) / (2f * h)
    }

    private val scratchPose = GlassPose()
    private val scratchDeriv = FloatArray(2)
    private val derivFrame = GlassPoseFrame()

    // ------------------------------------------------------------------ containment

    /** Is the whole contour inside the resting bar, with [margin] to spare? */
    private fun insideRestEnvelope(margin: Float): Boolean {
        frame.contour(CONTOUR_SAMPLES, contour)
        for (i in 0 until CONTOUR_SAMPLES) {
            if (barSignedDistance(contour[i * 2], contour[i * 2 + 1]) > -margin) return false
        }
        return true
    }

    /**
     * Containment on the **actual 2D contour**, not its centre or its bounding box.
     *
     * The correction moves the states that can fix the violation - the centre first, then the
     * pressure - rather than only the centre, so a body that is genuinely too big shrinks instead
     * of sliding. Incoming normal velocity at contact is removed; tangential and unconstrained
     * mode velocities are preserved.
     */
    private fun applyContact(dt: Float) {
        var iterations = 0
        var worst: Float
        do {
            frame.update(reference, pose)
            frame.contour(CONTOUR_SAMPLES, contour)
            worst = -Float.MAX_VALUE
            var wx = 0f
            var wy = 0f
            for (i in 0 until CONTOUR_SAMPLES) {
                val x = contour[i * 2]
                val y = contour[i * 2 + 1]
                val d = barSignedDistance(x, y)
                if (d > worst) { worst = d; wx = x; wy = y }
            }
            if (worst <= 0f) break
            // The outward direction at the worst point, by the bar's own gradient.
            val e = 0.5f
            val gx = (barSignedDistance(wx + e, wy) - barSignedDistance(wx - e, wy)) / (2f * e)
            val gy = (barSignedDistance(wx, wy + e) - barSignedDistance(wx, wy - e)) / (2f * e)
            val gl = sqrt(gx * gx + gy * gy)
            if (gl < 1e-5f) break
            val nx = gx / gl
            val ny = gy / gl

            // How far the body also violates on the OPPOSITE side. This is what decides between
            // the two corrections, and getting it wrong is why a body that is simply too tall
            // used to oscillate: translating it down makes its bottom violate, translating it
            // back up makes its top violate, and it never converges. The bilateral part of the
            // violation can only be fixed by shrinking; the rest by moving.
            var opposite = -Float.MAX_VALUE
            for (i in 0 until CONTOUR_SAMPLES) {
                val x = contour[i * 2]
                val y = contour[i * 2 + 1]
                val along = (x - pose.cx) * nx + (y - pose.cy) * ny
                if (along >= 0f) continue
                opposite = max(opposite, barSignedDistance(x, y))
            }
            val bilateral = min(worst, max(opposite, 0f))
            val oneSided = worst - bilateral

            if (oneSided > 0f) {
                val translate = min(oneSided, MAX_CONTACT_STEP)
                pose.cx -= nx * translate
                pose.cy -= ny * translate
            }
            if (bilateral > 0f) {
                // A body too long for the bar loses spine first - that is the state that made
                // it long - and only then is the whole body shrunk through the pressure.
                val restHalfSpine = reference.a
                val spineLength = sqrt(pose.dx * pose.dx + pose.dy * pose.dy)
                val extra = spineLength - restHalfSpine
                if (extra > 0.5f && abs(nx) > abs(ny)) {
                    val take = min(bilateral, extra)
                    val s = max((spineLength - take) / spineLength, 0.5f)
                    pose.dx *= s
                    pose.dy *= s
                    velocity.dx *= s
                    velocity.dy *= s
                } else {
                    // Shrink by the log of the ratio the reach has to change by, which is the
                    // state the isotropic expansion is expressed in.
                    val reach = max(sqrt((wx - pose.cx) * (wx - pose.cx) + (wy - pose.cy) * (wy - pose.cy)), 1f)
                    val shrink = kotlin.math.ln(max((reach - bilateral) / reach, 0.5f))
                    pose.p += max(shrink, -MAX_CONTACT_PRESSURE_STEP)
                    // The pressure is no longer free to spring straight back into the wall it
                    // was just pushed out of, any more than the centre is.
                    if (velocity.p > 0f) velocity.p = 0f
                }
            }
            // Remove the incoming normal component of the centre velocity; keep the tangent and
            // every unconstrained mode.
            val vn = velocity.cx * nx + velocity.cy * ny
            if (vn > 0f) {
                velocity.cx -= vn * nx
                velocity.cy -= vn * ny
            }
            iterations++
        } while (worst > CONTACT_TOLERANCE && iterations < MAX_CONTACT_ITERATIONS)

        frame.update(reference, pose)
        frame.contour(CONTOUR_SAMPLES, contour)
        worst = (0 until CONTOUR_SAMPLES).maxOf { barSignedDistance(contour[it * 2], contour[it * 2 + 1]) }
        if (worst > CONTACT_TOLERANCE) {
            // The corrected state is the closest this solve could reach and it is finite, so it
            // is published and the shortfall is disclosed. Restoring an earlier state would be
            // wrong twice over: that state is no more feasible against the envelope the body is
            // in now, and swapping back to it every substep is a loop rather than a recovery. A
            // default capsule is never substituted for a frame.
            contactFailures++
            solverFailed = true
            if (!pose.cx.isFinite() || !pose.cy.isFinite() || !pose.p.isFinite()) restoreLastGood()
        } else {
            solverFailed = false
        }
        frame.update(reference, pose)
    }

    /** Signed distance from a point to the resting bar's rounded rect; negative inside. */
    private fun barSignedDistance(px: Float, py: Float): Float {
        val hw = bar.width / 2f
        val hh = bar.allowedHalfHeight
        val rad = min(bar.cornerRadius, hh)
        val qx = abs(px - bar.width / 2f) - hw + rad
        val qy = abs(py - bar.centreY) - hh + rad
        val outside = sqrt(max(qx, 0f) * max(qx, 0f) + max(qy, 0f) * max(qy, 0f))
        return min(max(qx, qy), 0f) + outside - rad
    }

    private val lastGood = GlassPose()
    private val lastGoodVelocity = GlassPose()
    private var hasLastGood = false

    private fun captureLastGood() {
        lastGood.set(pose)
        lastGoodVelocity.set(velocity)
        hasLastGood = true
    }

    private fun restoreLastGood() {
        if (!hasLastGood) return
        pose.set(lastGood)
        velocity.set(lastGoodVelocity)
    }

    // ---------------------------------------------------------------- accommodation

    /**
     * The added half-spine the admitted content asks for, section 9.
     *
     * Eligibility comes from the **unaccommodated** body and the logical grasp, never from the
     * already expanded contour, so the expand-discover-expand feedback that made a global width
     * clamp look necessary cannot start. At most the primary item and one adjacent item on the
     * entered side contribute, with hysteresis.
     */
    private fun admittedSpine(): Float {
        if (itemCentre.isEmpty()) { accommodationDemand = 0f; return 0f }
        val g = graspX.value
        // Section 12: solve only when the inputs change. Re-running the bisection every substep
        // is not just wasted work - the body it probes has moved a fraction of a pixel since the
        // last one, so the answer jitters, and a jittering equilibrium means the frame loop can
        // never report itself idle and a finger resting on the glass keeps a frame callback alive
        // for ever.
        if (accommodationValid &&
            abs(g - accommodationGrasp) <= ACCOMMODATION_RESOLVE_PX &&
            abs(graspY.value - accommodationGraspY) <= ACCOMMODATION_RESOLVE_PX &&
            abs(pose.p - accommodationPressure) <= ACCOMMODATION_RESOLVE_PRESSURE
        ) {
            return accommodationDemand
        }
        accommodationGrasp = g
        accommodationGraspY = graspY.value
        accommodationPressure = pose.p
        accommodationValid = true
        val d = bar.density
        var nearest = 0
        var nearestDistance = Float.MAX_VALUE
        for (i in itemCentre.indices) {
            val dist = abs(itemCentre[i] - g)
            if (dist < nearestDistance) { nearestDistance = dist; nearest = i }
        }
        admitted = nearest
        // Freeze eligibility at the unaccommodated CALM body, the same body used by the
        // coverage probe. Rest-pill eligibility could exclude both adjacent centres at their
        // midpoint even though the held body already reaches them. Accommodation itself must
        // never enlarge this aperture and discover a third item.
        val calmPressure = poseHeldPressure(spec.heldHeightRatio, bar.height, reference.height)
        val aperture = reference.a + reference.r * exp(calmPressure)
        val admitInside = aperture - spec.admitInsetDp * d
        val releaseOutside = aperture + spec.admitReleaseDp * d
        var neighbour = -1
        var neighbourDistance = Float.MAX_VALUE
        for (i in itemCentre.indices) {
            if (i == nearest || abs(i - nearest) != 1) continue
            val dist = abs(itemCentre[i] - g)
            val keep = if (admittedNeighbour == i) dist <= releaseOutside else dist <= admitInside
            if (keep && dist < neighbourDistance) { neighbourDistance = dist; neighbour = i }
        }
        admittedNeighbour = neighbour
        val pad = spec.admitPaddingDp * d
        var left = itemLeft[nearest] - pad
        var right = itemRight[nearest] + pad
        if (neighbour >= 0) {
            left = min(left, itemLeft[neighbour] - pad)
            right = max(right, itemRight[neighbour] + pad)
        }
        // A bounded one-dimensional search over the added half-spine, with eligibility frozen.
        // The smallest spine that covers the pair is taken, and unnecessary expansion is not.
        val ceiling = spec.maxAccommodationSlots * bar.slotWidth
        // The pair first; if adding the neighbour cannot be helped at all, the item the grasp is
        // actually on is what the body is for.
        var demand = bestSpineFor(left, right, ceiling)
        if (demand <= 0f && neighbour >= 0) {
            admittedNeighbour = -1
            demand = bestSpineFor(itemLeft[nearest] - pad, itemRight[nearest] + pad, ceiling)
        }
        accommodationDemand = demand
        return demand
    }

    /** Invalidated by anything that can change the answer: layout, ink, or a new gesture. */
    private var accommodationGrasp: Float = Float.NaN
    private var accommodationGraspY: Float = Float.NaN
    private var accommodationPressure: Float = Float.NaN
    private var accommodationValid: Boolean = false

    /**
     * The smallest added half-spine in `[0, ceiling]` that gives the **best coverage achievable**
     * of the padded pair, measured on the actual rendered contour.
     *
     * Section 9 asks for "the smallest bounded value improving the eligible pair's coverage",
     * which is not the same as the smallest that fully encloses it. Full padded raw-label
     * enclosure is a preference, not a requirement - Apple's own 6721 leaves a label refracted at
     * the rim - and there are ordinary situations where it is simply unreachable: a grasp on one
     * end cap anchors that cap, so added spine grows the body **away** from the far side of the
     * label rather than toward it.
     *
     * So: scan for the smallest deficit, then take the smallest spine that attains it. When the
     * deficit reaches zero this is exactly the old bisection; when it cannot, the body still
     * grows as far as growing helps and then stops, instead of either expanding to the ceiling
     * for nothing or refusing to grow at all. Neither of those is "keep the edge crossing".
     */
    private fun bestSpineFor(left: Float, right: Float, ceiling: Float): Float {
        if (ceiling <= 0f) return 0f
        var bestSpine = 0f
        var bestDeficit = coverageDeficit(0f, left, right)
        val steps = 16
        for (i in 1..steps) {
            val spine = ceiling * i / steps
            val deficit = coverageDeficit(spine, left, right)
            if (deficit < bestDeficit - COVERAGE_EPSILON) {
                bestDeficit = deficit
                bestSpine = spine
            }
        }
        if (bestSpine <= 0f) return 0f
        // Refine downward: the smallest spine within the scan's own step that still attains the
        // best deficit, so no expansion is kept that does not pay for itself.
        var lo = max(bestSpine - ceiling / steps, 0f)
        var hi = bestSpine
        repeat(8) {
            val mid = (lo + hi) / 2f
            if (coverageDeficit(mid, left, right) <= bestDeficit + COVERAGE_EPSILON) hi = mid else lo = mid
        }
        return hi
    }

    /** Total corner overhang of the padded rectangle outside the body, in px; 0 when covered. */
    private fun coverageDeficit(spineExtra: Float, left: Float, right: Float): Float {
        probePose.set(pose)
        probePose.acc = spineExtra
        // Probe the body the hold is BECOMING, not the pill it still is: the calm held pressure,
        // and the resting spine along the bar. Probing the unformed pill demanded spine that the
        // formed lens then released, a 50 px burst-and-shrink at the start of every hold on the
        // phone (r5 drag_horizontal f136-f156).
        probePose.p = max(pose.p, poseHeldPressure(spec.heldHeightRatio, bar.height, reference.height))
        probePose.dx = reference.a
        probePose.dy = 0f
        probeFrame.update(reference, probePose)
        if (hasGrasp) {
            probeFrame.materialToRendered(graspQx, graspQy, scratch)
            probePose.cx = graspX.value - (scratch[0] - probePose.cx)
            val cap = (spec.pullFollowCapRatio * bar.height).coerceAtLeast(1e-4f)
            val follow = glassBoundedTravel(spec.pullFollow * (graspY.value - graspY0), cap)
            probePose.cy = across(graspY0 + follow - (scratch[1] - probePose.cy))
            probeFrame.update(reference, probePose)
        }
        val halfH = inkHalfHeight
        var deficit = 0f
        for (xi in 0..1) {
            val px = if (xi == 0) left else right
            for (yi in 0..1) {
                val py = bar.centreY + if (yi == 0) -halfH else halfH
                probeFrame.query(px, py, query)
                if (query.coverageDistance > 0f) deficit += query.coverageDistance
            }
        }
        return deficit
    }

    private val probePose = GlassPose()
    private val probeFrame = GlassPoseFrame()

    // ------------------------------------------------------------------- reporting

    /** How far the contour protrudes past the resting bar, in px; 0 when contained. */
    fun protrusion(): Float {
        frame.contour(CONTOUR_SAMPLES, contour)
        var worst = 0f
        for (i in 0 until CONTOUR_SAMPLES) {
            worst = max(worst, barSignedDistance(contour[i * 2], contour[i * 2 + 1]))
        }
        return worst
    }

    fun extents(out: GlassPoseExtents): GlassPoseExtents =
        glassPoseExtents(frame, CONTOUR_SAMPLES, contour, out)

    /** The bar standing over and under a body [height] px tall, as a share of what stands round the resting pill: 1 at rest, 0 once
     * the body reaches the bar's edge. The pill's blur follows it ([glassPillBlur]). */
    fun pillRoom(height: Float): Float =
        ((bar.height - height) / (bar.height - 2f * bar.baseHalfHeight).coerceAtLeast(1e-3f)).coerceIn(0f, 1f)

    val isHeld: Boolean get() = mode == GlassPoseMode.Held
    val centreX: Float get() = pose.cx
    val centreY: Float get() = pose.cy
    /** The speed of the centre one sees: the recoils' share is part of it, before a lift as after. */
    val centreVelocityX: Float
        get() = velocity.cx + (if (tapRecoilTake > 0f) tapRecoilSide * .5f * tapRecoil.velocity else 0f) - .5f * heldRecoil.velocity
    val centreVelocityY: Float get() = velocity.cy

    /**
     * Where the body's centre will be for a pointer at [x], [y], **synchronously**.
     *
     * The host decides which tab a drag is previewing on the same frame the finger moved, and it
     * cannot wait for the frame loop to publish. This is the visible body's own centre, so the
     * preview follows the body rather than the raw finger - but it is **not** clamped by the
     * body's half width, because section 5 says navigation intent is never clamped by the
     * geometry. The caller clamps it to the item sequence, which is the only bound that belongs
     * to intent.
     */
    fun grabCentreFor(x: Float, y: Float): Float {
        if (!hasGrasp) return x
        frame.materialToRendered(graspQx, graspQy, scratch)
        return x - (scratch[0] - pose.cx)
    }

    /** The rendered position of the grasped material point; the attachment gate measures this. */
    fun graspRendered(out: FloatArray): FloatArray {
        if (!hasGrasp) { out[0] = pose.cx; out[1] = pose.cy; return out }
        frame.materialToRendered(graspQx, graspQy, out)
        return out
    }

    /**
     * Nothing has changed for long enough to stop asking for frames.
     *
     * Measured on what the body **did**, not on how far it is from a target and not on the mode:
     * a stationary held finger is idle, because the next pointer sample wakes the loop again, and
     * a held body that never reported itself idle would keep a frame callback alive for as long
     * as a finger rested on the glass. Contact regularly leaves a coordinate permanently short of
     * the target it is pulled toward, so a distance rule would never fire at all.
     *
     * A press whose hold timer has not expired is never idle: that threshold is the only thing
     * that will fire it. Nor is a formation still on its way to its target: a still press that
     * becomes a hold starts forming from rest, and its first steps move less than the quiet
     * threshold, so a perfectly still hold (a mouse, a replay) slept with its lens unformed.
     */
    val isIdle: Boolean
        get() = mode != GlassPoseMode.PressPending && !tapAreaActive && lateRelease < 0 &&
            transitAppearance < .0001f && heldTravel < .0001f && quietSteps >= QUIET_STEPS && !holdingStill &&
            !holdLookSettling && !holdFringeSettling && strainDrive.value == 0f && abs(form.target - form.value) < .001f &&
            abs(wallCushion.target - wallCushion.value) < .001f && abs(wallCushion.velocity) < .01f &&
            (!lifts || abs(lift.target - lift.value) < .001f && abs(lift.velocity) < .01f) &&
            (mode == GlassPoseMode.Held || heldRecoil.value == 0f && heldRecoil.velocity == 0f) &&
            (wallRebound == 0f || (mode == GlassPoseMode.Held && wallCompression > 0.25f))

    /** True only after a hold has been released and its release-only curves are still settling (stationary holds still sleep). */
    private val holdLookSettling: Boolean
        get() = mode != GlassPoseMode.Held && (holdLookSpring.value > 0f || holdRimSpring.value > 0f)

    /** A still release keeping its glass ([GlassPoseSpec.releaseStillHoldSeconds]): nothing moves
     * yet, but the formation still has to fall, so the frame loop must not sleep. */
    private val holdingStill: Boolean
        get() = mode == GlassPoseMode.Released && releasedFromHold && releasedStill && form.value > .01f &&
            now - releasedAt < spec.releaseStillHoldSeconds + .15f

    private var quietSteps: Int = 0
    private val lastPublished = GlassPose()

    /** How far any pose coordinate moved this substep, in comparable units. */
    private fun recordQuiet() {
        var moved = 0f
        moved = max(moved, abs(pose.cx - lastPublished.cx))
        moved = max(moved, abs(pose.cy - lastPublished.cy))
        moved = max(moved, abs(pose.acc - lastPublished.acc))
        moved = max(moved, abs(pose.dx - lastPublished.dx))
        moved = max(moved, abs(pose.dy - lastPublished.dy))
        // The dimensionless states are scaled by the body's own size so a quiet threshold in px
        // means the same thing for all of them.
        val span = max(reference.a + reference.r, 1f)
        moved = max(moved, abs(pose.p - lastPublished.p) * span)
        moved = max(moved, abs(pose.u - lastPublished.u) * span)
        moved = max(moved, abs(pose.v - lastPublished.v) * span)
        moved = max(moved, abs(pose.kx - lastPublished.kx) * span)
        moved = max(moved, abs(pose.ky - lastPublished.ky) * span)
        moved = max(moved, abs(form.value - formLast) * 100f)
        moved = max(moved, abs(wallCushion.value - wallCushionLast) * 100f)
        lastPublished.set(pose)
        formLast = form.value
        wallCushionLast = wallCushion.value
        quietSteps = if (moved <= QUIET_PX) quietSteps + 1 else 0
    }

    private var formLast: Float = 0f

    // --------------------------------------------------------------------- plumbing

    /**
     * Exact closed-form stepping for one scalar about a frozen target, shared by every state.
     *
     * Returns `(value, velocity)` in a reused pair so a substep allocates nothing. Velocities are
     * carried across every mode transition: nothing here resets a coordinate, which is what keeps
     * a release from kicking.
     */
    private fun stepState(
        dt: Float,
        value: Float,
        velocity: Float,
        target: Float,
        omega: Float,
        zeta: Float,
    ): FloatArray {
        scratchSpring.value = value
        scratchSpring.velocity = velocity
        scratchSpring.target = target
        scratchSpring.step(dt, omega, zeta)
        statePair[0] = scratchSpring.value
        statePair[1] = scratchSpring.velocity
        return statePair
    }

    private val scratchSpring = GlassSpring()
    private val statePair = FloatArray(2)

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val u = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return u * u * (3f - 2f * u)
    }

    /** Where the centre stands across the bar for a grasp that would put it at [y] ([GlassPoseSpec.graspFollowAcross]). */
    private fun across(y: Float): Float =
        if (spec.graspFollowAcross == 1f) y else bar.centreY + spec.graspFollowAcross * (y - bar.centreY)

    @OptIn(LiquidGlassDiagnosticApi::class)
    private fun anchoredCentre(x: Float): Float = glassAnchoredTravel(
        x, bar.firstCentre, bar.lastCentre,
        (LiquidGlassDiagnostics.heldEndWall?.getOrNull(0) ?: spec.endTravelCapRatio) * bar.height,
    )

    /** The declared safety limits, enforced every substep rather than assumed. */
    private fun clampShape() {
        val rho = pose.rho
        if (rho > spec.maxStrain) {
            val s = spec.maxStrain / rho
            pose.u *= s; pose.v *= s
            velocity.u *= s; velocity.v *= s
        }
        val taper = sqrt(pose.kx * pose.kx + pose.ky * pose.ky)
        if (taper > spec.maxTaper) {
            val s = spec.maxTaper / taper
            pose.kx *= s; pose.ky *= s
            velocity.kx *= s; velocity.ky *= s
        }
        if (pose.acc < 0f) { pose.acc = 0f; velocity.acc = 0f }
        // The spine may not exceed what the node is sized for, whatever the springs do on the way.
        val maxSpine = reference.a + spec.spineLimitSlots * max(bar.slotWidth, 1f)
        val length = sqrt(pose.dx * pose.dx + pose.dy * pose.dy)
        if (length > maxSpine && length > 1e-6f) {
            val s = maxSpine / length
            pose.dx *= s; pose.dy *= s
            velocity.dx *= s; velocity.dy *= s
        }
    }

    private companion object {
        const val CONTOUR_SAMPLES = 256
        /** Movement under this, for [QUIET_STEPS] substeps running, counts as settled. */
        const val QUIET_PX = 0.02f
        const val QUIET_STEPS = 8
        const val CONTACT_TOLERANCE = 0.05f
        const val MAX_CONTACT_ITERATIONS = 24
        const val MAX_CONTACT_STEP = 12f
        const val MAX_CONTACT_PRESSURE_STEP = 0.06f
        // Zero, not a positive margin: the resting body exactly fills the resting envelope,
        // so requiring clearance would make the regain condition unreachable by construction.
        const val CONTACT_REGAIN_MARGIN = 0.0f
        const val CONTACT_REGAIN_ACCOMMODATION = 1.0f
        /** How far the grasp must move before the accommodation solve is worth redoing. */
        const val ACCOMMODATION_RESOLVE_PX = 1.0f
        /** ...and how much the body's own expansion must change before it is worth redoing. */
        const val ACCOMMODATION_RESOLVE_PRESSURE = 0.01f
        /** Coverage improvements below this are not worth the expansion that buys them. */
        const val COVERAGE_EPSILON = 0.5f
        const val CONTACT_REGAIN_FORMATION = 0.02f
        /** How fast a receding wall give ([GlassPoseSpec.releaseWallGive]) may draw back a body
         * beyond it, in bar heights per second: a continuity bound, not a measured rate. */
        const val WALL_PULL_HEIGHTS = 20f
        /** From touch to lift: a flick at most, a held lens at least ([GlassPoseSpec.releaseSquash]). iOS's lens is squashed to
         * 97-128 px by five of six throws let go 0.20-0.36 s after the touch (docs/2 7.69, 8.62, 14.86, 15.77, 16.74 s; not the slower
         * 24.06 s) and to 135-161 by all thirteen let go after 0.47 s or more. The step between the two is authored. */
        const val RELEASE_FLICK_SECONDS = .36f
        const val RELEASE_HOLD_SECONDS = .47f
        /** How close to the bar's end, in bar heights, the leading edge counts as meeting it. */
        const val RELEASE_IMPACT_REACH = .3f
        /** The way a held lens moves ([GlassPoseSpec.heldRecoilGain]) is settled above this speed, in slots per second, at this
         * rate. Authored: iOS's narrowing shows at 0.6 slots per second, the slowest drag recorded. */
        const val HELD_SIDE_SLOTS = .2f
        const val HELD_SIDE_OMEGA = 40f
        /** How much of a kept area a stopping lens turns into height. iOS's grows by 18, 34, 20, 14 and 13 px
         * at five fast stops on an end tab, 20 on average, while it is 40-47 px narrower; the whole area gives about 46. Fitted. */
        const val HELD_RECOIL_RISE = .44f
        /** How fast the recoil runs down after the lift, per second (held: [GlassPoseSpec.heldRecoilOmega]). Scored on six throws of
         * iOS with inferred fingers: 5.1, 7.3, 5.5, 5.4 px rms on the trailing edge of four flicks (docs/2), 2.1 and 2.6 on the width
         * of two landings (video2). The sum is flat from 13 to 14.3 (4.8 to 5.0 px over all six); at the held 13.7 the flick at
         * 27.14 s is 6.06 px off, past the 6 it is held to, so the rate is at the upper end. */
        const val HELD_RECOIL_RELEASED_OMEGA = 14.3f
        /** A turn: the slower of its two speeds, slots per second, that calms a held lens's recoil in full; how long a finger may
         * rest between the two; how long the calm lasts; and how fast it takes the recoil away, per second. Fitted with it. */
        const val HELD_TURN_SLOTS = 2.6f
        const val HELD_RUN_SECONDS = .19f
        const val HELD_TURN_SECONDS = .27f
        const val HELD_TURN_OMEGA = 7f
        /** Below this centre speed, in slots per second, a release counts as still. */
        const val RELEASE_STILL_SLOTS = .5f
        /** A body still this formed when a finger lands on it is re-grabbed, not pressed anew. */
        const val REGRAB_FORMATION = 0.15f
        /** Critical fall rate, per second, of a released hold's fill, lean and reach (#103). Measured: IMG_6756's iOS lens fill
         * falls at 21/s and its lens X return at 30/s from release; 23/s matches fill closely while keeping X return smooth. */
        const val HOLD_LOOK_FALL_OMEGA = 23f
        /** Critical fall rate, per second, of a released hold's chromatic rim (#103). Measured: IMG_6756's iOS rim E falls at 64/s. */
        const val HOLD_RIM_FALL_OMEGA = 64f
        /** Critical fall rate, per second, of a still-released hold's outline pressure (#103). Measured: IMG_6756's iOS outline env falls at 46/s. */
        const val STILL_PRESSURE_FALL_OMEGA = 46f
        /** A resting body's formation below this is none: under one level of 255 in any part of the glass. Authored. */
        const val REST_FORMATION = 2e-3f
        /** Wall compression cushion constants: JGEY2190 11.62 s wall-compressed droplet flattens its crown (~120 px)
         * and holds ~4-5 px extra height for ~0.15 s leaving the wall. */
        const val WALL_CUSHION_SCALE = 0.18f
        const val WALL_CUSHION_OMEGA = 32f
        const val WALL_CUSHION_SQUIRCLE = 0.85f
        const val WALL_CUSHION_EXPONENT = 3.4f
        const val WALL_REBOUND_HELD_DECAY = 2.6f
        const val WALL_REBOUND_DECAY = 14f
        const val WALL_REBOUND_PRESSURE = 0.020f
        const val WALL_REBOUND_RELEASE_SPAN = 0.35f
        /** The landing of a throw ([GlassPoseSpec.releaseTrailingCap], #95, 25 December), read on docs/2 with the replay's lens
         * running along iOS's up to the lift. iOS's trailing edge passes its rest at 570-580 px/s (2.2 slots) after throws
         * let go at 7-17 slots/s from 60 to 180 px behind, and swings 37-42 px past it each time; let go at 4 slots/s
         * (7.69 s) it swings 10 px past. The rise, the two speeds and the slow damping are fitted to ten landings (5.6 px mean rms). */
        const val RELEASE_TRAIL_CAP_RISE = 6f
        const val RELEASE_TRAIL_SLOW_SLOTS = 4.2f
        const val RELEASE_TRAIL_FAST_SLOTS = 7f
        const val RELEASE_TRAIL_SLOW_ZETA = .7f
        /** The colours of a hold's rim as it starts (#107, 25 December). Measured on IMG_6756 34.8-36.0 s: about 600 pixels with red
         * 30 levels over blue for 0.1-0.2 s from the moment the lens forms, 330-380 from 0.35 s on. */
        const val HOLD_FRINGE_START = .6f
        const val HOLD_FRINGE_KEEP = .17f
        const val HOLD_FRINGE_SETTLED = .38f
    }
}


/**
 * The widest body a pose selector can produce in this layout, for sizing its render node.
 *
 * A finite texture allocation is a **safety limit, not a material wall** (parity brief section
 * 5.1): the node is sized so the body never has to be shrunk to hide missing pixels. The bound
 * adds the accommodation ceiling, the peak elongation and the calm held expansion to the resting
 * body, all at their declared maxima, so it is conservative by construction rather than a guess
 * with a margin.
 */
internal fun glassPoseWidest(bar: GlassSelectorBar, pose: GlassPoseSpec): Float {
    val r = max(bar.baseHalfHeight, 1f)
    val a = max(bar.baseHalfWidth - r, 0f)
    val held = exp(max(poseHeldPressure(pose.heldHeightRatio, bar.height, 2f * r), 0f))
    val slot = max(bar.slotWidth, 1f)
    val halfSpine = a + pose.spineLimitSlots * slot + pose.maxAccommodationSlots * slot
    return 2f * (halfSpine + r * held) * exp(pose.maxStrain) * (1f + pose.maxTaper) + 4f
}

/**
 * How far above and below the bar a pose selector's node must reach, in px.
 *
 * The same safety-limit rule as [glassPoseWidest], for the vertical axis. Growth past the
 * bar, the centre's follow of the finger and the spine's reach across the bar all share the one
 * envelope [GlassPoseSpec.heldExcursionRatio] declares, so that envelope — or the calm growth,
 * if a layout makes that larger — is what the node needs, plus a little for spring overshoot.
 */
internal fun glassPoseOverflow(bar: GlassSelectorBar, pose: GlassPoseSpec): Float {
    val r = max(bar.baseHalfHeight, 1f)
    val held = exp(max(poseHeldPressure(pose.heldHeightRatio, bar.height, 2f * r), 0f))
    val growth = r * held * (1f + pose.maxTaper) - bar.height / 2f
    val a = max(bar.baseHalfWidth - r, 0f)
    val halfSpine = a + (pose.spineLimitSlots + pose.maxAccommodationSlots) * max(bar.slotWidth, 1f)
    val support = (halfSpine * kotlin.math.sinh(pose.maxStrain) + r * held * exp(pose.maxStrain)) * (1f + pose.maxTaper)
    return max(support - bar.height / 2f, growth) + 8f
}

/** [glassPoseOverflow] with the pose model's own numbers; the selector's are the older controller's and count for nothing here. */
@Suppress("UnusedReceiverParameter")
internal fun GlassSelectorSpec.maxAccommodationOverflow(bar: GlassSelectorBar, pose: GlassPoseSpec = GlassPoseSpec()): Float =
    glassPoseOverflow(bar, pose)
