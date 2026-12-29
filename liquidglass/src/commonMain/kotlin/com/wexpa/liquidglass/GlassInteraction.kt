package com.wexpa.liquidglass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Response families. Calm is authored and opt-in; Expressive preserves existing timing. */
enum class GlassResponse { Expressive, Calm }

/** Material-only drag geometry, independent of press expansion and animation timing. */
enum class GlassPullShape {
    /** Size-aware control/card feedback; large surfaces keep the existing 2dp extension cap. */
    Adaptive,
    /** Coupled stretch/narrowing for a navigation surface. At most 4.8% axis stretch before
     * viewport limiting, plus at most5.6% of the short side as a material-only directional bias.
     * These authored bounds fit selected Phone edges; finger gain is not identified.
     * Layout and ordinary labels stay fixed. Generic cards should keep Adaptive. A long horizontal bar uses only the
     * vertical component of a pull, for its resistance as well as its shape (a sideways drag leaves it alone, as
     * iOS 27's held Phone bar does); a round surface takes the whole pull. */
    AreaPreserving,
    /**
     * A free-standing button pulled toward the finger, as iOS 27's Phone search button is: the body
     * follows the finger by a little ([GlassInteraction.pullFollow], less over the first 60 dp, resisted by
     * [GlassInteraction.pullLimit]), stretching along the pull and thinning across it, and its content moves and stretches with
     * it; on a wide control the content moves but keeps its proportions (authored). Drawing only: layout, hit targets and pointer coordinates stay where they were. The
     * backdrop is still read at the button's layout position. Measured on iOS 27.3 with a known finger (28 December
     * 2026): pulled 300 pt the 62 pt button's centre goes 12 pt, 87 pt long and 69 pt wide. iOS 26 let it leave its place (38 pt).
     */
    Free,
}

/** Where the finger is on a panel and how far the press has come up, for the shader. */
@Immutable
internal data class GlassPress(
    val x: Float,
    val y: Float,
    val amount: Float,
    /** The finger's travel since it went down, in the panel's px, while it is still down. */
    val pullX: Float = 0f,
    val pullY: Float = 0f,
    /** Whether the finger is down and still owns the gesture (a scroll that takes it ends this). */
    val pulling: Boolean = false,
    /** Whether the press now drags something (the tab bar's selector); see [GlassInteraction.dragPressShare]. */
    val dragging: Boolean = false,
    val pressCount: Int = 0,
    /** The press ended because another node (a scroll) took the gesture, not because the finger lifted (#196). */
    val cancelled: Boolean = false,
    /**
     * 1 while the finger is down and has not moved past the drag threshold, 0 once it has moved, lifted or cancelled
     * (#114): the share of [GlassPressGrade] the shader grades the body by. It steps down with the glow, as the level does.
     */
    val still: Float = 0f,
) {
    companion object {
        /** Far enough off-panel that the Gaussian is zero, so an idle panel costs nothing. */
        val None = GlassPress(-1e5f, -1e5f, 0f)
    }
}

/**
 * How a piece of glass responds to being touched.
 *
 * Apple makes this opt-in — an element is `interactive` or it is not — because the response is
 * strong: the element "scales, bounces and shimmers", the material "illuminates from within"
 * starting under the fingertip and spreading to nearby glass, and it has "gel-like flexibility
 * as it moves in tandem with your interaction".
 *
 * Three channels move together and they are deliberately not one animation. The scale is a
 * springy overshoot, because that is the part the hand feels. The glow rises fast and falls
 * slowly, because a press should acknowledge instantly and let go gently. And the touch point
 * itself tracks continuously while down, then freezes where it was and fades, so lifting a
 * finger does not drag the highlight back to the middle of the panel.
 */
@Immutable
data class GlassInteraction(
    /** Legacy press response. Use [Pullable] for the reference-derived balloon/pull. */
    val pressScale: Float = 1.04f,
    val illumination: Float = 1f,
    val gel: Boolean = true,
    /** Zero preserves the Legacy proportional scale; opt-in uses absolute per-side growth. */
    val pressGrowth: Dp = 0.dp,
    val pressLift: Float = 0f,
    /**
     * Press-and-pull: the material deforms independently of its fixed layout. [pullFollow]
     * controls input resistance, not translation of the control. It lengthens by [pullElongation] of the pull's
     * length (relative to its own extent) and thins across it [pullWidthRatio] times as fast,
     * and springs back under-damped on release (`GlassMotion.PullRelease`). The input gains
     * are authored; the recording constrains body deformation ([glassPullDeformation]). A scroll or another node taking the gesture ends the
     * pull at once. Off by default: an element inside a list would squish for the first few
     * pixels of every scroll.
     */
    val pull: Boolean = false,
    val pullFollow: Float = 0.78f,
    /** Elongation as a share of the pull's length, in px of the element's extent (0.45). */
    val pullElongation: Float = 0.45f,
    /** How much faster the width thins than the length grows (1.1). */
    val pullWidthRatio: Float = 1.1f,
    /** Input resistance budget in pressed short-side lengths; layout remains anchored. */
    val pullLimit: Float = Float.POSITIVE_INFINITY,
    /** Timing of geometric feedback; illumination remains a separate acknowledgement. */
    val response: GlassResponse = GlassResponse.Expressive,
    /** Adaptive uses [pullElongation]/[pullWidthRatio] and the size policy. AreaPreserving uses
     * a bounded log-strain response instead; [pullFollow]/[pullLimit] still govern input resistance.
     * Choose the navigation preset normally; generic cards should keep Adaptive. */
    val pullShape: GlassPullShape = GlassPullShape.Adaptive,
    /**
     * While pressed, the side nearer the touch grows further, by this share of the width for a
     * touch at the very end (proportionally less nearer the centre); the far side keeps its
     * ordinary growth (requires [pull]). Zero, the default, grows symmetrically. Calm navigation
     * uses 0.03 in its dark appearance: the iOS 26 Phone bar held at its first tab grows about
     * 15 px more on that side while its far side grows as a plain 1.05 press (2026-10-14).
     */
    val pressReach: Float = 0f,
    /**
     * Release spring for the press, overriding [response]'s when positive: stiffness and damping
     * ratio of the return to rest after the finger lifts. Zero keeps the response's own release.
     * Dark Calm navigation uses 530 / 0.6: the iOS 26 Phone bar returns to rest about 0.12 s
     * after lift with about 10% overshoot (video2, three releases, 2026-10-14). The spring starts
     * one frame in: the finger lifted before the frame that observes it, and Compose shows an
     * animation's first change a frame after its target moves, so without it the return began
     * about 45 ms after the lift where iOS's begins at it.
     */
    val releaseStiffness: Float = 0f,
    val releaseDamping: Float = 1f,
    /**
     * Share of the press (its growth, [pressReach] and pull) that remains while the press drags
     * something, 0 to 1: a tab bar whose selector is being dragged. One keeps the whole press.
     * Calm navigation keeps the whole press: iOS 27's bar stays grown while its lens is dragged
     * (see `GlassTabBarStyle.Calm`).
     */
    val dragPressShare: Float = 1f,
    /**
     * Share of the press glow ([pressLift] and [illumination]) that remains once the finger has
     * moved more than 4 dp, reached over 0.35 s; one keeps it all. iOS 26's Phone search button
     * reads 95 pressed and still and settles at 70 once dragged, any distance, against 32 at rest
     * (IMG_6756 in display colours: 0.6 of the lift, 2026-10-15).
     */
    val pullLiftShare: Float = 1f,
    /**
     * [GlassPullShape.Free]'s release damping along x, when it differs from y's
     * ([GlassMotion.FreeRelease], 0.45). NaN, the default, uses the same spring on both axes;
     * [Pullable] uses 0.3, fitted on iOS's sideways releases.
     */
    val pullReleaseDampingX: Float = Float.NaN,
) {
    companion object {
        val Default = GlassInteraction()
        /** Recommended restrained feedback: at most 2dp press growth per edge, 3% press
         * scale and gradual resisted drag. Large surfaces retain the 2dp extension cap.
         * These input/timing choices are authored, not measured Apple finger trajectories. */
        val Calm = GlassInteraction(
            pressScale = 1.03f, pressGrowth = 2.dp, illumination = 0.35f,
            pressLift = 0.04f, pull = true, pullFollow = 0.2f,
            pullElongation = 0.03f, pullWidthRatio = 1f, pullLimit = 0.5f,
            response = GlassResponse.Calm,
        )
        /** Touch expansion is independent of drag. The modifier preserves small controls and
         * smoothly reduces drag strain on larger surfaces; see docs/generic-interaction.md. */
        val Pullable = GlassInteraction(
            // Original S01: 186 -> 238 peak -> 234 settled; independent K01: 234 -> 286
            // peak -> 282 settled. Eight points per side is the equilibrium, not 8.7.
            pressScale = 1.26f, pressGrowth = 8.dp, pressLift = 0.2f, pull = true,
            // iOS 27.3's Phone search button under a known finger, seven held pulls of 50 to 300 pt (28 December 2026):
            // it leans and stretches from its place, 0.74 of its travel longer and as much thinner. See
            // [GlassFreePullSoftStartDp]. It was 0.2 and 0.124, fitted on iOS 26, whose button left its place.
            pullFollow = 0.047f, pullElongation = 0.0348f, pullWidthRatio = 1f, pullLimit = 0.5f,
            // Released sideways, iOS's search button springs further past its place than upward (IMG_6756
            // 19-34 s, three releases: glyph +6 px against our +2 at 0.45; 18 October): x damping 0.3 scores
            // centre 2.3 px rms (2.6), half-width 2.2 (2.7) and its narrowest 83 px (86; iOS 78).
            pullReleaseDampingX = 0.3f,
        )
        /**
         * The default response of [Glass.interactive]: the Phone search button's press and pull, measured on iOS 26
         * (IMG_6756, seven presses) and applied to every small interactive glass. The body balloons 8 dp a side
         * on press (measured, S01 and the keypad's K01), leans and stretches toward the finger (measured on iOS 27.3), holds its far
         * edge on landing and rings on release ([GlassPullShape.Free]; measured on the search button and
         * inherited by other small controls), and settles to 0.65 of its glow once dragged (measured, 0.61 to
         * 0.65). Controls up to 80 dp answer in full. Surfaces of 160 dp and more press 2 dp a side (authored),
         * stretch toward the finger as an iOS 27.3 menu does (measured) and keep the opposite edge in place; 80 to 160 dp
         * blend between the two (authored). A scroll that takes the gesture returns it without a ring. Pass [Calm] for
         * the restrained response this replaced.
         */
        val Fluid = Pullable.copy(pullShape = GlassPullShape.Free, pullLiftShare = 0.65f)
        /**
         * What Apple's Reduce Motion asks for: "decreases the intensity of some effects and
         * disables any elastic properties". So the scale, the bounce, the gel and the pull go,
         * and the glow stays at half strength — the feedback survives, the elasticity does not.
         */
        val ReducedMotion = GlassInteraction(pressScale = 1f, illumination = 0.5f, pressLift = 0f, gel = false, pull = false)
        /**
         * The press of iOS's round quick-action buttons (the Control Center and lock-screen controls: flashlight, camera, timer).
         * Pressed, the body grows to 1.60 times its size, overshooting to about 1.69 on the way (a spring of damping 0.53 and
         * stiffness 300), and the glass mixes toward white by 0.51 of the way (rising linearly over 125 ms and dropping at the
         * lift, as iOS's does); released, it returns through 1.0 to about 0.90 and settles (damping 0.49, stiffness 490). It does
         * not follow the finger and has no touch glow: the white is the whole lightening.
         *
         * **Measured** on the lock-screen flashlight button, 58 pt across: `IMG_6667.MP4` (HDR decode, edge fit of the lit disc,
         * one tap and one 1.9 s hold; `review/atlas/flashlight-press-2026-11-18`, `review/atlas/quick-action-press-2026-11-19`).
         * The Control Center circles are the same control and take the same press, but their own press was not recorded.
         * **Authored**: the scale and the white share on other sizes (the 1.60 is a ratio; the measurement is one button size), the light
         * appearance, and a press that is moved or cancelled (the finger's travel is ignored). Pass it to [Glass.interactive], or
         * take [Glass.ControlCenterTile], which carries it.
         */
        val QuickAction = GlassInteraction(
            pressScale = GlassQuickActionScale, illumination = 0f, pressLift = 0f, gel = false, pull = false,
            releaseStiffness = GlassQuickActionReleaseStiffness, releaseDamping = GlassQuickActionReleaseDamping,
        )
    }
}

/**
 * The directional grade of a pressed, still body, as a share of full scale at the edge of the half short side: iOS 26's
 * Phone search button, held still, reads 96 at the top left and 80 at the bottom right, a plane of 0.085 levels per
 * px along (-0.49, -0.87) over a 113 px half short side, 0.038 (IMG_6756, three still readings, 2026-11-15; display
 * colours). **Measured** on the search button, whose illumination is 1; **authored** for every other size, shape and
 * preset (the same share of the half short side, scaled by [GlassInteraction.illumination]). The lighting model is
 * provisional until a still press over two different pages is scored (#114).
 */
internal const val GlassPressGrade = 0.038f

/**
 * [GlassInteraction.QuickAction]'s constants, from the lock-screen flashlight button (`IMG_6667`, 58 pt, display colours; scripts
 * `.local/sxs/cc206b/press.py`, `press2.py`). The held radius is 1.605 of rest and the hold's peak 1.694 (the tap's 1.648, lifted
 * 0.17 s in). The release is a spring from the held size to rest fitted on the lift of the hold and of the tap alike (0.49 and
 * 490, rms 0.003 and 0.003 of the radius; the tap, which starts from 1.648, returns by the same spring); the way down is fitted
 * on the hold (0.53 and 300, rms 0.015). The white share is the pressed body's rise over the rest body's room to white: 0.502
 * over the black band (18 to 137) and 0.525 over the stripe band (133 to 197), 0.51 for both within 2 levels.
 */
internal const val GlassQuickActionScale = 1.60f
internal const val GlassQuickActionReleaseStiffness = 490f
internal const val GlassQuickActionReleaseDamping = 0.49f
internal const val GlassQuickActionWhite = 0.51f

/** A quick-action press ([GlassInteraction.QuickAction]): recognised by its press scale and release spring, so a copy keeps it. */
internal val GlassInteraction.quickAction: Boolean
    get() = !pull && pressScale == GlassQuickActionScale && releaseStiffness == GlassQuickActionReleaseStiffness

/** Internal corrections for the existing free-button role; no constructor or copy ABI changes. */
internal val GlassInteraction.pressFlash: Boolean get() = pull && pullShape == GlassPullShape.Free
internal val GlassInteraction.uprightPull: Boolean get() = pull && pullShape == GlassPullShape.Free

/** Springs and timings for the press, kept together so the three channels cannot drift apart. */
internal object GlassMotion {
    val CalmDown = spring<Float>(dampingRatio = 1f, stiffness = 220f)
    val CalmUp = spring<Float>(dampingRatio = 1f, stiffness = 260f)
    val CalmFollow = spring<Float>(dampingRatio = 1f, stiffness = 350f)
    /**
     * The Legacy press is unchanged. The opt-in balloon is fitted to native-PTS S01 extent:
     * 0.62 damping, 644 stiffness, RMS 0.83 px. Independent K01 width gives 0.63 / 595 and
     * confirms the same 8 pt settled growth. The visible peak is about 8% above that growth,
     * not the equilibrium. Evidence: refinement-r6/press-fit-and-holdout.json.
     */
    val PressDown = spring<Float>(dampingRatio = 0.55f, stiffness = 900f)
    val BalloonDown = spring<Float>(dampingRatio = 0.62f, stiffness = 644f)
    /** Coming back is calmer than going down; a bouncy release reads as a bug. */
    val PressUp = spring<Float>(dampingRatio = 0.72f, stiffness = 700f)
    /** The pull tracks the finger stiffly while it is down. */
    val PullFollow = spring<Float>(dampingRatio = 1f, stiffness = 2500f)
    /**
     * Native-PTS centroid fit of IMG_6756 S01: decay 8.39/s, damped frequency 14.1 rad/s.
     * Stiffness is alpha^2 + omegaD^2, NOT omegaD^2. Display-threshold sensitivity gives
     * 268–286 and damping 0.49–0.51; use the two low-threshold fits (RMS 1.2–1.3 px).
     * Evidence: astra-independent/refinement-r6/original-release-fit.json.
     */
    val PullRelease = spring<Float>(dampingRatio = 0.51f, stiffness = 269f)

    /**
     * [GlassPullShape.Free]'s release. The same S01-family recordings fitted on the body's NEAR edge
     * (the one leading the pull), which is what the travel drives once the far edge holds at rest
     * ([glassFreeLanding]): four upward releases of IMG_6756 in display colours, 4.8 px rms, damping
     * 0.45, 16.25 rad/s (2026-10-15). The centroid fit above reads more damped because the floored
     * far edge halves the centroid's overshoot.
     */
    val FreeRelease = spring<Float>(dampingRatio = 0.45f, stiffness = 264f)

    /** Geometry during a morph: no visible overshoot on a large surface. */
    val Morph = spring<Float>(dampingRatio = 0.82f, stiffness = 380f)

    /** [GlassInteraction.QuickAction]'s way down: the hold of IMG_6667, fitted 0.53 and 300 (peak 1.69 at 0.2 s, held 1.60). */
    val QuickActionDown = spring<Float>(dampingRatio = 0.53f, stiffness = 300f)

    /**
     * [GlassInteraction.QuickAction]'s white: the body level of IMG_6667's two presses rises from 18 to 137 in a straight
     * line over 125 ms (21 frames, rms 3.7 of 119 levels; ease-out and ease-in-out curves score worse, 3.9 and 5.1), and is
     * back at rest on the first frame after the lift, at the release's full size, so it drops at once.
     */
    val QuickActionGlowIn = tween<Float>(durationMillis = 125, easing = androidx.compose.animation.core.LinearEasing)
    val QuickActionGlowOut = snap<Float>()

    /** The glow rises fast enough to feel instant. */
    val GlowIn = tween<Float>(durationMillis = 90)

    /** And falls slowly enough that lifting off is not a snap. */
    val GlowOut = tween<Float>(durationMillis = 260)

    /**
     * [GlassPullShape.Free]'s glow after the lift, and its settling to [GlassInteraction.pullLiftShare]
     * once dragged: IMG_6756's search button fades from 69 to 33 in 0.35 s with this curve, within
     * 5% of the remaining lift at every frame of four releases (display colours, 2026-10-15).
     */
    val FreeGlow = tween<Float>(durationMillis = 350)

    /**
     * Materialising in and out. Apple: "instead of fading, Liquid Glass objects materialize in
     * and out by gradually modulating the light bending and lensing", and the UIKit guidance is
     * to prefer setting the effect over setting alpha. So this drives `uMaterialize`, which
     * scales displacement, scatter, tint, mirror, specular and shadow together; at 0 the shader
     * returns the backdrop untouched and the element is gone without alpha being involved.
     */
    val MaterializeIn = tween<Float>(durationMillis = 320, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))
    val MaterializeOut = tween<Float>(durationMillis = 240, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f))

    /** Reduce Motion: no spring, no scale, just a short honest fade of the material itself. */
    val MaterializeReduced = tween<Float>(durationMillis = 160)

    /**
     * The ink on glass changing side ([GlassForeground]). Authored. It passes through grey on its way and is hard to read
     * there, so it must not take longer.
     */
    val Ink = tween<Float>(durationMillis = 180)

    const val DEFAULT_STIFFNESS = Spring.StiffnessMedium
}

/**
 * Lets a caller that already owns the gesture drive a panel's press response.
 *
 * `Modifier.liquidGlass` normally tracks its own pointer, which is right for a panel that is
 * also the thing you touch. It is wrong whenever some *other* node owns the gesture — a
 * selection indicator inside a tab bar is the case that forced this: the indicator sits beneath
 * the tab buttons, so it never sees a touch, and the bar has to drag it. Without a way in, such
 * an element can be moved but can never light up, which is exactly the half-finished feel of an
 * indicator that animates but does not respond.
 *
 * Positions are in the **panel's** local pixels, not the gesture owner's.
 */
@Stable
class GlassPressSource internal constructor() {
    internal var localPosition by mutableStateOf(Offset.Zero)
    internal var pullOffset by mutableStateOf(Offset.Zero)
    internal var isPressed by mutableStateOf(false)
    /** The press now drags something ([GlassInteraction.dragPressShare]); cleared on release. */
    internal var dragging by mutableStateOf(false)
    /** Whether a still press is lit directionally ([GlassPressGrade]); the tab bar's own sources are not (#114). */
    internal var graded: Boolean = true
    /** The last press ended because another node (a scroll) took the gesture; cleared by the next press. */
    internal var cancelled by mutableStateOf(false)
    /** Whether the glass is away from its resting shape or place: from the press until its release springs have ended. */
    internal var moving by mutableStateOf(false)
    /** A caller's critically damped press-down stiffness for a Calm response; zero keeps [GlassMotion.CalmDown]. */
    internal var downStiffness: Float = 0f
    internal var pressCount by mutableIntStateOf(0)
        internal set

    /** Call on every pointer move as well as on down, so the glow tracks rather than jumps. */
    fun press(localPosition: Offset, pullOffset: Offset = Offset.Zero) {
        require(localPosition.x.isFinite() && localPosition.y.isFinite() &&
            pullOffset.x.isFinite() && pullOffset.y.isFinite()) { "Press coordinates must be finite" }
        if (!isPressed) {
            pressCount++
            cancelled = false
            GlassHeldPresses.down()
        }
        this.localPosition = localPosition
        this.pullOffset = pullOffset
        isPressed = true
    }

    /**
     * The position is deliberately left where it was: the glow fades from where the finger
     * lifted rather than sliding back to the middle of the panel.
     */
    fun release() {
        if (isPressed) GlassHeldPresses.up()
        isPressed = false
        dragging = false
    }

    /** The press ended because a scroll took the gesture ([GlassPress.cancelled]); a real lift calls [release]. */
    internal fun cancel() {
        cancelled = true
        release()
    }
}

@Composable
fun rememberGlassPressSource(): GlassPressSource {
    val source = remember { GlassPressSource() }
    // A gesture owner that leaves the screen under the finger never calls release: lift its press here.
    DisposableEffect(source) { onDispose { source.release() } }
    return source
}

/**
 * Tracks a press for [Modifier.liquidGlass], returning the point and amount the shader wants.
 *
 * With no [source] it watches its own pointer, and observes rather than consumes, so an element
 * can be both interactive glass and a normal button without the two fighting over the gesture.
 * With one, the caller is driving and this only animates the amount.
 */
@Composable
internal fun rememberGlassPress(
    enabled: Boolean,
    source: GlassPressSource?,
    /** [GlassInteraction.pullLiftShare]; with [freeGlow], [GlassMotion.FreeGlow] after the lift. */
    pullLiftShare: Float = 1f,
    freeGlow: Boolean = false,
    /** px past which the finger has moved for [pullLiftShare]. */
    moveThreshold: Float = Float.POSITIVE_INFINITY,
    /** [GlassInteraction.QuickAction]: the glow rises linearly over 125 ms and drops at the lift. */
    quickAction: Boolean = false,
): Pair<GlassPress, Modifier> {
    if (!enabled) return GlassPress.None to Modifier

    if (source != null) {
        // Whether the finger has moved past the threshold during this press (sticky until it lifts). Plain
        // storage: it is derived from the source's state, which this composition already reads.
        val travelled = remember(source) { BooleanArray(1) }
        if (!source.isPressed) travelled[0] = false
        else if (source.pullOffset.getDistance() > moveThreshold) travelled[0] = true
        val movedNow = travelled[0]
        // A glow share below one (the search button's) settles once dragged, as the own-pointer branch does;
        // a share of one (the tab bar's sources) keeps the whole glow.
        val shareMoved = pullLiftShare < 1f && movedNow
        val amount by animateFloatAsState(
            targetValue = if (!source.isPressed) 0f else if (shareMoved) pullLiftShare.coerceIn(0f, 1f) else 1f,
            animationSpec = GlassSteadySpec(when {
                source.isPressed && shareMoved -> GlassMotion.FreeGlow
                source.isPressed -> if (quickAction) GlassMotion.QuickActionGlowIn else GlassMotion.GlowIn
                quickAction -> GlassMotion.QuickActionGlowOut
                freeGlow -> GlassMotion.FreeGlow
                else -> GlassMotion.GlowOut
            }),
            label = "glass_press_amount_external",
        )
        val stillTarget = if (source.isPressed && !movedNow && !source.dragging && source.graded) 1f else 0f
        val still by animateFloatAsState(
            targetValue = stillTarget,
            animationSpec = GlassSteadySpec(if (stillTarget > 0f) GlassMotion.GlowIn else if (freeGlow) GlassMotion.FreeGlow else GlassMotion.GlowOut),
            label = "glass_press_still_external",
        )
        return GlassPress(source.localPosition.x, source.localPosition.y, amount,
            source.pullOffset.x, source.pullOffset.y, pulling = source.isPressed, dragging = source.dragging,
            pressCount = source.pressCount, cancelled = source.cancelled && !source.isPressed, still = still) to Modifier
    }

    var point by remember { mutableStateOf(Offset.Zero) }
    var down by remember { mutableStateOf(false) }
    var downPoint by remember { mutableStateOf(Offset.Zero) }
    var pull by remember { mutableStateOf(Offset.Zero) }
    var pulling by remember { mutableStateOf(false) }
    var moved by remember { mutableStateOf(false) }
    var cancelled by remember { mutableStateOf(false) }
    var pressCount by remember { mutableIntStateOf(0) }
    val amount by animateFloatAsState(
        targetValue = if (!down) 0f else if (moved) pullLiftShare.coerceIn(0f, 1f) else 1f,
        animationSpec = GlassSteadySpec(when {
            down && moved -> GlassMotion.FreeGlow
            down -> if (quickAction) GlassMotion.QuickActionGlowIn else GlassMotion.GlowIn
            quickAction -> GlassMotion.QuickActionGlowOut
            freeGlow -> GlassMotion.FreeGlow
            else -> GlassMotion.GlowOut
        }),
        label = "glass_press_amount",
    )

    val still by animateFloatAsState(
        targetValue = if (down && !moved) 1f else 0f,
        animationSpec = GlassSteadySpec(when {
            down && !moved -> GlassMotion.GlowIn
            freeGlow -> GlassMotion.FreeGlow
            else -> GlassMotion.GlowOut
        }),
        label = "glass_press_still",
    )

    val modifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            point = first.position
            downPoint = first.position
            pull = Offset.Zero
            moved = false
            cancelled = false
            down = true
            pulling = true
            pressCount++
            GlassHeldPresses.down()
            val hold = GlassHold(first.uptimeMillis, viewConfiguration)
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                    if (!change.pressed) break
                    hold.moved(change.uptimeMillis, (change.position - downPoint).getDistance())
                    val within = hold.rested && change.isConsumed
                    if (change.isConsumed && !within && change.position != change.previousPosition) { cancelled = true; break }
                    point = change.position
                    pull = change.position - downPoint
                    if (pull.getDistance() > moveThreshold) moved = true
                    // After every node has had the event: a scroll above this node takes the gesture on this move.
                    val settled = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                        .changes.firstOrNull { it.id == first.id }
                    if (settled != null && settled.pressed && settled.isConsumed && !within && settled.position != settled.previousPosition) {
                        cancelled = true; break
                    }
                }
            } finally {
                down = false
                pulling = false
                GlassHeldPresses.up()
            }
        }
    }

    return GlassPress(point.x, point.y, amount, pull.x, pull.y, pulling, pressCount = pressCount,
        cancelled = cancelled && !down, still = still) to modifier

}

/**
 * Whether a finger has rested on glass for as long as a long press takes. What takes its moves within the glass after that, a text field that
 * begins to select, is no scroll: the glass keeps following the finger, as the search field of iOS does. A scroll around the glass ends a press at any time.
 */
internal class GlassHold(private val since: Long, private val view: androidx.compose.ui.platform.ViewConfiguration) {
    var rested = false
        private set
    private var left = false

    /** The finger is [distance] px from where it went down, at [millis]. */
    fun moved(millis: Long, distance: Float) {
        if (!left && millis - since >= view.longPressTimeoutMillis) rested = true
        if (!rested && distance > view.touchSlop) left = true
    }
}
