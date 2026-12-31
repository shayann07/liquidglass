package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.exp
import kotlin.math.pow

/**
 * The measured Liquid Glass material, as formulas.
 *
 * Every number here was fitted from calibration captures of iOS 27 on an iPhone 13
 * (`docs/research/measured-model.md`; the raw record is `ios27-measurements-raw.md`). The
 * captures were made through a known test image, so each value is a measurement of the real
 * material rather than a tuning. Units are dp, which is pt on the device the numbers came from.
 *
 * Two families exist. **In-app glass** — a navigation pill, round buttons, a toolbar — follows
 * the app's colour scheme and the user's Tint Amount slider. **Shell glass** — icons, dock,
 * Control Center, App Library, cards — takes its tone from the wallpaper and ignores light/dark
 * entirely. The factories on [GlassStyle.Companion] build both.
 */
object GlassMaterial {

    /** The Tint Amount slider's default position. */
    const val DEFAULT_TINT_AMOUNT: Float = 50f

    /** A clarity as the library uses it: 0 regular, 1 clear, -1 the tinted end of iOS's slider. What is past an end is the end, and NaN is 0. */
    internal fun clarityOf(amount: Float): Float = if (amount.isNaN()) 0f else amount.coerceIn(-1f, 1f) + 0f

    /**
     * The Tint Amount of a clarity, `50 (1 - c)`: regular glass (0) is iOS's default 50, clear glass (1) its slider's clear end 0 and -1 its tinted
     * end 100. The material is measured at those three; the line between them is AUTHORED, as the tables below are.
     */
    internal fun tintAmountOf(clarity: Float): Float = DEFAULT_TINT_AMOUNT * (1f - clarityOf(clarity))

    /**
     * What is left of [clarity] under Reduce Transparency ([amount], 0 to 1): at full there is no glass clearer than regular, which the setting then
     * makes more solid as before. Glass that is already more solid than regular stays so. AUTHORED.
     */
    internal fun clarityUnder(clarity: Float, amount: Float): Float = if (clarity > 0f) clarity * (1f - amount.coerceIn(0f, 1f)) else clarity

    /** Bevel width as a fraction of the corner radius: 0.55 ± 0.11 from icons to the sheet. */
    const val BEVEL_RATIO: Float = 0.6f

    /**
     * Sigma of the fine kernel, the blur the detail seen through the glass actually gets, in
     * dp: 0.5 at Clear, 0.9 at the default, 1.6 at Tinted, from a pixel-level fit of the pill.
     */
    fun fineKernel(tintAmount: Float = DEFAULT_TINT_AMOUNT): Dp {
        val u = (tintAmount / 100f).coerceIn(0f, 1f)
        return (0.5f + 1.5f * u * u).dp
    }

    /**
     * Sigma of the wide kernel that decides the tone: 10 dp, from a pixel-level fit of the pill
     * over the test image at every tint (the earlier edge-spread estimate of 25 dp was window
     * limited and is superseded).
     */
    val wideKernel: Dp = 10.dp

    /**
     * The material measured at the ends of the slider (#208): Tint 0 and Tint 100, fitted on the Photos chrome over the
     * calibration target (iPhone 13, iOS 27, lossless stills, 3x) by the same forward model as Tint 50, `lin = B + k (D - B)
     * + c |D - B|` then `out = T0 + (T1 - T0) x + bow x (1 - x)`. **Measured**: the detail share k, the one-sided term
     * |c|, the dark bow and the tint opacity at 0 and 100, each node below; the wide sigma 46.5 px (15.5 dp) at every tint
     * (best of 36 to 58 px at all three) and the 1 px detail cross. **Inherited** from the Tint 50 fit: the lift (dark
     * 31.72, light 5.5 over 255, the fit at the ends gave 30 to 33), the one-pixel reach and, for the light side, a
     * white tint. **Authored**: the piecewise-linear interpolation between the nodes at 0, 50 and 100 (against the per-tint
     * fits at Tints 29 to 86 it is within 0.020 in k, 1 in the bow and 0.006 in opacity, by arithmetic on the fitted values,
     * not a held-out render), legibility 0 and softDetail 1 at every tint, and the colour transfer, which is measured at Tint
     * 50 only and follows |c|. Scored in Python on two elements pooled (the Today pill and the toolbar capsule), not by
     * a render: rms 1.40 / 2.20 / 1.29 / 2.07 levels (dark 0, light 0, dark 100, light 100) against 15.98 / 24.79 / 10.75 /
     * 5.63 for the earlier authored values on the same captures. The light white end is clipped (T1 about 253 at every
     * tint), so its slope is not identifiable: the light opacity assumes the lift and a white tint.
     */
    private fun measuredNodes(atEnds: FloatArray, atDefault: Float): FloatArray =
        floatArrayOf(0f, atEnds[0], DEFAULT_TINT_AMOUNT, atDefault, 100f, atEnds[1])

    /** The detail share k at a Tint Amount: 0.663 at 0, the lab value at 50, 0 at 100 (light 0.664 at 0). */
    internal fun measuredDetailShare(dark: Boolean, tintAmount: Float): Float =
        interpolate(measuredNodes(floatArrayOf(if (dark) 0.663f else 0.664f, 0f), labDetailShare(dark)), tintAmount)

    /** The one-sided term c at a Tint Amount: magnitude 0.336 (light 0.334) at 0, 0.22 at 50, 0 at 100; negative on dark glass. */
    internal fun measuredDetailLift(dark: Boolean, tintAmount: Float): Float {
        val magnitude = interpolate(measuredNodes(floatArrayOf(if (dark) 0.336f else 0.334f, 0f), kotlin.math.abs(labDetailLift(dark))), tintAmount)
        return if (dark) -magnitude else magnitude
    }

    /** The tone curve's bow at a Tint Amount: dark 101.6 at 0, 101.01 at 50, 49.8 at 100 (over 255); light none (its fits are within noise of 0). */
    internal fun measuredToneCurve(dark: Boolean, tintAmount: Float): Float =
        if (dark) interpolate(measuredNodes(floatArrayOf(101.6f / 255f, 49.8f / 255f), labToneCurve(true)), tintAmount) else 0f

    /** The tint's opacity at a Tint Amount: dark 0.401, 0.3985, 0.703 and light 0.382, 0.498, 0.682 at 0, 50 and 100. */
    internal fun measuredOpacity(dark: Boolean, tintAmount: Float): Float =
        interpolate(measuredNodes(if (dark) floatArrayOf(0.401f, 0.703f) else floatArrayOf(0.382f, 0.682f), labOpacity(dark)), tintAmount)

    /** The Tint Amount at which light glass shows [detailShare] of the page's detail: [measuredDetailShare] read the other way. */
    internal fun lightTintAmountAt(detailShare: Float): Float {
        val clear = measuredDetailShare(dark = false, 0f)
        val regular = labDetailShare(dark = false)
        return if (detailShare >= regular) DEFAULT_TINT_AMOUNT * ((clear - detailShare) / (clear - regular)).coerceIn(0f, 1f)
        else DEFAULT_TINT_AMOUNT * (2f - (detailShare / regular).coerceIn(0f, 1f))
    }

    /**
     * The frost under a panel (a card, a dialog). 7.7 dp is measured on iOS's system backdrops ([systemBackdropSigma]); putting it under an
     * in-app panel is AUTHORED, and so is the way it goes: evenly to none at the clear end, and unchanged on the tinted side.
     */
    internal fun panelFrost(tintAmount: Float): Dp = when {
        tintAmount >= DEFAULT_TINT_AMOUNT -> 7.7.dp
        tintAmount <= 0f -> Dp.Unspecified
        else -> 7.7.dp * (tintAmount / DEFAULT_TINT_AMOUNT)
    }

    /** Lab fit, Tint 50: sigma of the wide kernel B, 46.5 px at 3x (the fit is flat from 44 to 52 px). */
    internal val labWideKernel: Dp = 15.5.dp

    /**
     * Lab fit, Tint 50: the reach of the detail copy D, 1 px at 3x (measured at 3x only), drawn as four
     * taps at that reach (the shader's detailAt): 2 px stripes vanish, 4, 6 and 8 px keep 50, 75 and 85 %.
     */
    internal val labDetailReach: Dp = (1f / 3f).dp

    /**
     * Whether [reach] takes the four-tap detail kernel (`uDetailCross`): above zero and at most [labDetailReach],
     * with 0.1 % slack because a Dp lerp between two equal reaches can land one float step above (884 of 10,001
     * morph fractions at 1/3 dp), which would flip the kernel for those frames.
     */
    internal fun usesDetailCross(reach: Dp): Boolean = reach.value > 0f && reach.value <= labDetailReach.value * 1.001f

    /** Lab fit, Tint 50: the detail share k (dark 0.277, light 0.273). */
    internal fun labDetailShare(dark: Boolean): Float = if (dark) 0.277f else 0.273f

    /** Lab fit, Tint 50: the one-sided term c, +0.22 on light glass, -0.22 on dark. */
    internal fun labDetailLift(dark: Boolean): Float = if (dark) -0.22f else 0.22f

    /**
     * Lab fit, Tint 50: the tone over flat grey as a blend toward the tint colour plus a lift and a bow.
     * Dark: 31.72 + 254.40 x - 101.01 x^2 (rms 0.22, at most 0.42 levels from the 17 measured points),
     * so black at 0.3985, lift 31.72/255, bow 101.01/255. Light: 132.5 + 0.502 in, so white at 0.498
     * and lift 5.5/255, clipping at 255 from about 242.
     */
    internal fun labOpacity(dark: Boolean): Float = if (dark) 0.3985f else 0.498f
    internal fun labLift(dark: Boolean): Float = if (dark) 31.72f / 255f else 5.5f / 255f
    internal fun labToneCurve(dark: Boolean): Float = if (dark) 101.01f / 255f else 0f

    /**
     * Menu panel. Dark (#102): iOS 27's pop-up menu, measured on the Quick Look title-pill menu (`menu-dark`,
     * cross-checked on a second take within 0.22 levels; video, HDR10 decoded, panel interior only, no rim, shadow
     * or corner). Light (#204): the Safari `<select>` popup (`M-select-light`), the only light menu recorded.
     * `lin = B`, then the tone: a pure blur with no detail term, where Regular has `lin = B + k (D - B) + c |D - B|`
     * with k 0.277. Sigma of B: dark 24.5 px = 8.17 dp (the step-edge fit the tone table was paired with; the edges
     * agree on 7.8 to 8.3 dp, and a wider tail near 11 dp is not modelled), light 35.4 px = 11.8 dp. The detail
     * residual is about 1 % dark and 2 % light, within noise, so `fineShare` and `detailLift` are exactly 0.
     * The dark `<select>` panel is darker in the shadows (black reads 32 there, 59 on the pop-up menu); it is a
     * different surface and is not used.
     */
    internal fun menuWideKernel(dark: Boolean, tintAmount: Float = DEFAULT_TINT_AMOUNT): Dp =
        interpolate(measuredNodes(if (dark) floatArrayOf(5.25f, 14.6f) else floatArrayOf(8.7f, 14.9f), if (dark) 8.17f else 11.8f), tintAmount).dp

    /**
     * Menu panel, the tone over flat grey in the same form as [labOpacity], [labLift] and [labToneCurve]: dark
     * (#102) `53.14 + 170.52 x - 95.22 x^2`, fitted on the 16 measured greys of the pop-up menu (the fit's own rms
     * 2.77 levels, worst 6.6 at grey 48; the table steps by 15 levels between 48 and 64, which no smooth tone
     * follows); light (#204) `135.06 + 159.10 x - 35.25 x^2` (the fit's own rms 1.38, clipping at 255 from about in
     * 232). Dark: black at 0.7047, lift 53.14/255, bow 95.22/255; output peaks near 129 at in 230. Light: white at
     * 0.5143, lift 3.91/255, bow 35.25/255. These are the fits' own residuals; the rendered style is scored against
     * the same tables in `GlassMenuModelTest`.
     *
     * Over the Tint Amount: how a menu CHANGES is measured (30 December 2026, iOS 27.4, Safari's `<select>` menu over our own test page, stills at Tint
     * 0, 50 and 100 in both appearances; the fits' rms 0.7 to 3.6 levels). It stays a pure blur, with no detail and no one-sided term at
     * any step: toward clear it blurs less and lets more of the page's light through. The nodes at 0 and 100 here are those changes, the
     * ratio of the sigma and of the bow and the difference of the opacity, put on the numbers at 50 above, which in the dark come from
     * another menu. The lift stays, and the line between the nodes is AUTHORED, as a control's is.
     */
    internal fun menuOpacity(dark: Boolean, tintAmount: Float = DEFAULT_TINT_AMOUNT): Float =
        interpolate(measuredNodes(if (dark) floatArrayOf(0.614f, 0.868f) else floatArrayOf(0.392f, 0.695f), if (dark) 0.7047f else 0.5143f), tintAmount)
    internal fun menuLift(dark: Boolean): Float = if (dark) 53.14f / 255f else 3.91f / 255f
    internal fun menuToneCurve(dark: Boolean, tintAmount: Float = DEFAULT_TINT_AMOUNT): Float = interpolate(measuredNodes(
        if (dark) floatArrayOf(74.3f / 255f, 39.4f / 255f) else floatArrayOf(40.3f / 255f, 23.3f / 255f), if (dark) 95.22f / 255f else 35.25f / 255f), tintAmount)

    /**
     * Menu panel, colour: about its luma the menu keeps this share of the blurred page's colour ([GlassStyle.chromaGain]). The tone tables above were
     * measured on greys, so without it each channel went through the grey curve and a coloured page came through nearly grey. **Measured** on iOS 27.4's
     * pull-down menu over a coloured picture (31 December 2026, one clip in each appearance, the page known from the frame before the menu opened):
     * dark 0.895 (rms 19.1 levels before, 5.1 with it), light 0.818 (13.0 before, 6.2 with it); a second light still over red and green read 0.866.
     * Dark has no second ground. Over the Tint Amount it is AUTHORED: it goes as the share of the page the material lets through
     * ([menuOpacity]), so the tinted end shows less colour and the clear end more.
     */
    internal fun menuChromaGain(dark: Boolean, tintAmount: Float = DEFAULT_TINT_AMOUNT): Float =
        (if (dark) 0.9f else 0.82f) * (1f - menuOpacity(dark, tintAmount)) / (1f - menuOpacity(dark))

    /**
     * Sheet (#102), measured on iOS 27's share sheet over the calibration chart (`sheet-dark`, cross-checked on an
     * 18 s hold within 0.36 levels, and `sheet-light`; video, HDR10 decoded, interior at least 35 px inside the rim).
     * `lin = B`, then the tone, as the menu: no detail term (residual about 1 % dark, 2.5 % light). Sigma of B, the
     * step-edge fit each tone table was paired with: dark 21.5 px = 7.17 dp, light 26.0 px = 8.67 dp (a wider tail
     * near 11 to 12 dp is not modelled). The page behind the sheet is not dimmed (ratio 1.000 in both appearances).
     */
    internal fun sheetWideKernel(dark: Boolean, tintAmount: Float = DEFAULT_TINT_AMOUNT): Dp =
        interpolate(measuredNodes(if (dark) floatArrayOf(4.6f, 12.8f) else floatArrayOf(6.4f, 10.9f), if (dark) 7.17f else 8.67f), tintAmount).dp

    /**
     * Sheet (#102), the tone over flat grey, fitted on the 17 measured greys: dark `54.10 + 168.53 x - 96.21 x^2`
     * (rms 2.97 levels, worst 5.4), light `145.06 + 143.30 x - 32.72 x^2` (rms 2.20, worst 4.9). Dark: black at
     * 0.7164, lift 54.10/255, bow 96.21/255. Light: white at 0.5664, lift 0.64/255, bow 32.72/255. The dark sheet and
     * the dark pop-up menu are the same material within 3 levels up to grey 240; their blurs differ (7.17 against
     * 8.17 dp).
     *
     * Over the Tint Amount it is AUTHORED: the menu's measured changes ([menuOpacity]) on the sheet's own numbers at 50. No sheet was measured at 0 or 100.
     */
    internal fun sheetOpacity(dark: Boolean, tintAmount: Float = DEFAULT_TINT_AMOUNT): Float =
        interpolate(measuredNodes(if (dark) floatArrayOf(0.625f, 0.880f) else floatArrayOf(0.444f, 0.747f), if (dark) 0.7164f else 0.5664f), tintAmount)
    internal fun sheetLift(dark: Boolean): Float = if (dark) 54.10f / 255f else 0.64f / 255f
    internal fun sheetToneCurve(dark: Boolean, tintAmount: Float = DEFAULT_TINT_AMOUNT): Float = interpolate(measuredNodes(
        if (dark) floatArrayOf(75.1f / 255f, 39.8f / 255f) else floatArrayOf(37.4f / 255f, 21.6f / 255f), if (dark) 96.21f / 255f else 32.72f / 255f), tintAmount)

    /**
     * Lab fit, Tint 50 (#201): the colour transfer over flat colour, `tone(y) + (g0 + g1 y) (x - y)` for each channel
     * x about the Rec. 709 luma y of the sRGB code values (0-1), then clipped; g0 and g1 per channel (R, G, B). Fitted
     * on the 125-point RGB cube of the lab stills, converted once from Display P3 to sRGB and clipped to the sRGB
     * gamut: dark 0.99 levels rms, at most 7.1; light 0.83 rms, at most 5.3. Greys are unchanged.
     */
    internal fun labChromaGain(dark: Boolean): FloatArray =
        if (dark) floatArrayOf(1.317f, 1.256f, 1.314f) else floatArrayOf(0.988f, 0.952f, 0.979f)
    internal fun labChromaSlope(dark: Boolean): FloatArray =
        if (dark) floatArrayOf(-0.427f, -0.351f, -0.429f) else floatArrayOf(-0.076f, 0.028f, -0.045f)

    /**
     * The colour transfer's uniforms for a style: g0 (R, G, B), g1 (R, G, B) and the weight (`uChromaGain`,
     * `uChromaSlope`, `uChromaWeight`). Derived from [GlassStyle.detailLift], so no new style field is needed: the
     * sign picks the appearance and |c| / 0.22 is the weight (at most 1; full from Tint 50 down to 0, where it is an authored extrapolation, and falling to none at 100), which regular glass
     * sets as `measuredDetailLift(dark, tint)`. Zero lift, as on every style without the lab material, leaves the
     * per-channel tone alone.
     */
    internal fun chromaOf(detailLift: Float): FloatArray {
        val dark = detailLift < 0f
        val weight = (kotlin.math.abs(detailLift) / kotlin.math.abs(labDetailLift(dark))).coerceIn(0f, 1f)
        if (weight <= 0f) return FloatArray(7)
        return labChromaGain(dark) + labChromaSlope(dark) + floatArrayOf(weight)
    }

    /**
     * The colour transfer a style asks for: [chromaOf] of its [GlassStyle.detailLift] when [GlassStyle.chromaGain] is
     * unset (NaN), else the flat output-referred gain g on all three channels with no slope and full weight, the shader
     * then leaving the finished colour at g times the backdrop's chroma about its luma.
     */
    internal fun chromaOf(detailLift: Float, chromaGain: Float): FloatArray {
        if (chromaGain.isNaN()) return chromaOf(detailLift)
        val g = chromaGain.coerceIn(0f, MAX_CHROMA_GAIN)
        return floatArrayOf(g, g, g, 0f, 0f, 0f, 1f)
    }

    /** The largest [GlassStyle.chromaGain] the host passes on, authored as a guard (the measured Control Center value is 1.58). */
    internal const val MAX_CHROMA_GAIN: Float = 4f

    /** The light in-app tint colour: a constant 241/255 at every slider position. */
    val lightTint: Color = Color(0xFFF1F1F1)

    /** The dark in-app material is black at [opacity] plus this fixed lift, 35/255. */
    const val DARK_LIFT: Float = 35f / 255f

    /**
     * Tint opacity `a(t)`, from the pill's flat-black and flat-white levels: `a = 1 - (white -
     * black) / 255`. Rises from ~0.43 at Clear to ~0.73 at Tinted; light rises early, dark late.
     * Interpolated between the measured slider positions rather than fitted, because a
     * quadratic overshoots the dark curve by 0.02 at the default, which is 5 levels over white.
     */
    fun opacity(dark: Boolean, tintAmount: Float = DEFAULT_TINT_AMOUNT): Float =
        interpolate(if (dark) DARK_OPACITY else LIGHT_OPACITY, tintAmount)

    /** Linear interpolation in a flat (tint, value, tint, value, ...) table, clamped at its ends. */
    private fun interpolate(table: FloatArray, tintAmount: Float): Float {
        val t = tintAmount.coerceIn(0f, 100f)
        var i = 0
        while (i < table.size - 4 && table[i + 2] <= t) i += 2
        val t0 = table[i]; val a0 = table[i + 1]; val t1 = table[i + 2]; val a1 = table[i + 3]
        val f = if (t1 > t0) ((t - t0) / (t1 - t0)).coerceIn(0f, 1f) else 0f
        return a0 + (a1 - a0) * f
    }

    /** Measured (tint, opacity) pairs, light appearance, verified slider positions. */
    private val LIGHT_OPACITY = floatArrayOf(0f, 0.435f, 31f, 0.514f, 50f, 0.565f, 62f, 0.600f, 100f, 0.733f)

    /** Measured (tint, opacity) pairs, dark appearance. */
    private val DARK_OPACITY = floatArrayOf(0f, 0.416f, 29f, 0.439f, 50f, 0.451f, 62f, 0.510f, 86f, 0.655f, 100f, 0.737f)

    /** The light toolbar's tint colour: white, where the pill's is 241/255. */
    val toolbarLightTint: Color = Color.White

    /**
     * Tint opacity of the toolbar role, `a(t)`. The toolbar capsule of the reference stills sits
     * over 16 px stripes only, so its medians over black and over white stripes fix two numbers
     * per slider position; with the kernels held at the pill's they fix opacity and tint colour
     * (light) or opacity and lift (dark). Light: white at 0.55 rising to 0.67 — more opaque
     * than the pill at Clear, less at Tinted. Dark: black at 0.55 at Clear, 0.41 at the default
     * and 0.63 at Tinted over the same 35/255 lift as the pill; the dip is what the medians say
     * (the toolbar brightens toward the default while the pill does not). Both reproduce the
     * phone within 2 levels at every verified position; see `docs/research/measured-model.md`,
     * section 2.
     */
    fun toolbarOpacity(dark: Boolean, tintAmount: Float = DEFAULT_TINT_AMOUNT): Float =
        interpolate(if (dark) DARK_TOOLBAR_OPACITY else LIGHT_TOOLBAR_OPACITY, tintAmount)

    /** Solved (tint, opacity) pairs for the light toolbar, white tint. */
    private val LIGHT_TOOLBAR_OPACITY = floatArrayOf(0f, 0.552f, 31f, 0.570f, 50f, 0.579f, 62f, 0.595f, 100f, 0.667f)

    /** Solved (tint, opacity) pairs for the dark toolbar, black over the 35/255 lift. */
    private val DARK_TOOLBAR_OPACITY = floatArrayOf(0f, 0.550f, 29f, 0.469f, 35f, 0.452f, 50f, 0.408f, 62f, 0.452f, 86f, 0.567f, 100f, 0.626f)

    /**
     * Share of fine detail in the backdrop term, `w = 0.95 (1 - t/100)^1.5`: 0.95 at Clear, 0.34
     * at the default, 0 at Tinted. The pixel-level pill fit gives 0.75-0.85 at Clear and the
     * toolbar's stripes 0.8-1.0; the curve sits with the toolbar there and with both at the
     * default. Same in both appearances.
     */
    fun fineShare(tintAmount: Float = DEFAULT_TINT_AMOUNT): Float =
        (0.95f * (1f - (tintAmount / 100f).coerceIn(0f, 1f)).pow(1.5f)).coerceIn(0f, 1f)

    /**
     * Gaussian sigma of the system backdrop blur behind Control Center, App Library and the
     * Today view: 7.7 dp up to the default, rising to 11 dp at Tinted.
     */
    fun systemBackdropSigma(tintAmount: Float = DEFAULT_TINT_AMOUNT): Dp {
        val u = (tintAmount / 100f).coerceIn(0f, 1f)
        return (7.7f + 3.3f * u.pow(3)).dp
    }

    /**
     * The dim applied to app content below a cover sheet's edge as a function of how far the
     * sheet has been pulled, in dp: `1 - 0.311 (1 - e^(-pull / 150 dp))`, saturating at 0.706.
     * Identical at every Tint Amount. Multiply the content by it, or draw black at 1 minus it.
     */
    fun coverSheetDim(pull: Dp): Float {
        val x = pull.value.coerceAtLeast(0f)
        return 1f - 0.311f * (1f - exp(-x / 150f))
    }

    /**
     * The measured edge lens is not a fixed property of an edge: it forms while a finger drags
     * the surface past about 117 dp and is absent on a committed animation. This maps pull
     * distance to a formation amount for `lensFormation`; hosts that animate a release should
     * drive it back to 0 themselves.
     */
    fun lensFormation(trackedPull: Dp): Float =
        ((trackedPull.value - 80f) / 120f).coerceIn(0f, 1f)
}
