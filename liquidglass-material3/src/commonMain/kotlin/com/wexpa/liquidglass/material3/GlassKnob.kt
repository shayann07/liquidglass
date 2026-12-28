package com.wexpa.liquidglass.material3

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.wexpa.liquidglass.CapsuleShape
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassStyle
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics
import com.wexpa.liquidglass.LiquidGlassSupport
import com.wexpa.liquidglass.glassEffect

/**
 * The numbers behind [Switch], [Slider] and [RangeSlider]. Every line says where it comes from:
 * measured (read from a recording of iOS 27), fitted (our spring parameters, fitted to measured frame
 * times) or authored (not visible in any recording).
 *
 * Switch: the native UIKit Bluetooth switch in `I-menus-dark` (iPhone, 3 px per point, 60 fps).
 * Slider: two native sliders in Settings (Brightness and Liquid Glass; lossless stills, iOS 27 build 24A5430a,
 * dark, at rest), which agree to the pixel. No recording shows a native slider held or dragged.
 */
internal object KnobSpec {
    /** Measured: 189-190 x 84 px. */
    val SwitchTrackWidth = 63.dp
    val SwitchTrackHeight = 28.dp
    /** Measured: 111 x 72 px (off), 109 x 71 px (on) white core. */
    val KnobWidth = 37.dp
    val KnobHeight = 24.dp
    /** Measured: 6-7 px from the knob to the track edge, both ends. */
    val KnobInset = 2.dp
    /** Measured: 65-67 px rest to rest (63 - 37 - 2 x 2). */
    val KnobTravel = 22.dp

    /**
     * Measured, settled hold (I-menus-dark, slow-drag holds 30.63-31.21 s and 32.83-33.43 s, n = 73): width 173.35 +- 0.27 px =
     * 57.7 dp = 1.56 times the 37 dp knob (cap-arc circle fits, validated on the resting knob to 0.07 px), height 115.00 px =
     * 1.6 times. The earlier 1.75 was read off the soft-edged tap peak (193-200 px), which overshoots. The press spring's
     * overshoot takes the width to 1.63 times at the peak, as measured (1.62-1.64).
     */
    const val HeldScaleX = 1.56f
    const val HeldScaleY = 1.6f
    val HeldWidth: Dp get() = KnobWidth * HeldScaleX
    val HeldHeight: Dp get() = KnobHeight * HeldScaleY
    /** Authored: the lens strength. The recording shows outline and centre colour only, not the magnification. */
    const val LensStrength = 1.25f

    /**
     * Fitted to the lens outline height of a long hold in `I-menus-dark` (30.41-31.35 s, 60 fps): 85 px (the
     * track) -> 121 px in 6 frames (100 ms), settling at 115 px. The outline is only visible above the 84 px
     * track, so the growth is inferred to start about 40 ms before the first visible frame. Under-damped spring, rms
     * error 1.0 px over the visible frames (the earlier 1050 / 0.5 fit read the track as the knob's rest
     * height and left 2.2 px).
     */
    val PressSpring: FiniteAnimationSpec<Float> = spring(dampingRatio = .55f, stiffness = 625f)
    /**
     * Fitted to the same hold's release: 115 -> 84 px (the track) in 8 frames (133 ms), nearly linear after a
     * 2-frame ramp, no undershoot. Critically damped, rms error 0.9 px (the earlier 1900 fit counted the 133 ms
     * to the 24 dp knob size, which the track hides, and finished the visible part in 58 ms: 4.6 px).
     */
    val ReleaseSpring: FiniteAnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 361f)
    /**
     * Fitted to Safari's switch frames (timing class only, the web switch is larger): 90 percent in 7
     * frames, at rest in 10-11 frames (167-183 ms), no overshoot. The recording starts slowly and ends
     * abruptly, which no critically damped spring does; this one is a little faster at the 90 percent
     * mark (6 frames) and settles in 9.
     */
    val TravelSpring: FiniteAnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 1400f)
    /** Measured: the native switch's on track in the dark appearance, display sRGB (47, 210, 88). */
    val OnTrackDark = Color(47, 210, 88)
    /** Measured: the native switch's off track in the dark appearance, display sRGB (90, 90, 94). */
    val OffTrackDark = Color(90, 90, 94)
    /**
     * Measured on Safari's switch on a light page (`Ctl-safari-controls-light`), opaque over black and white alike.
     * No native light switch is recorded. The two pairs match: the greens are iOS's light and dark system green, and
     * white-ish (235, 235, 245) at 0.3 over the dark card gives (90, 90, 94) where (60, 60, 67) at 0.3 over white
     * gives (197, 197, 199), so the web switch is taken as the light appearance's own.
     */
    val OnTrackLight = Color(51, 200, 89)
    val OffTrackLight = Color(197, 197, 199)
    /** Measured on Safari's switch: the track colour lags the knob and settles in about 420 ms. */
    const val TrackFadeMillis = 420

    /** Measured on the native slider: 18 px. (Safari's web slider, used before, has 4 dp.) */
    val SliderTrackHeight = 6.dp
    /**
     * Measured on the native slider: 111 x 72 px, opaque white, the switch knob's size exactly, flush with the
     * track's ends at 0 and 1. (Safari's web thumb, used before, is 24 x 16 dp.) That it does not change while held
     * is still Safari's: the native one was only recorded at rest.
     */
    val SliderThumbWidth = KnobWidth
    val SliderThumbHeight = KnobHeight
    /**
     * Fitted to the native thumb's shadow, black: the filled track is 5.0 / 2.5 / 1.1 percent darker 1 / 10 / 16 px
     * from the thumb, and the (28, 28, 30) card about 2 levels darker below it and 1 above. Alpha 0.12, sigma 14 px,
     * 4 px down (rms 0.8 percent). [SliderThumbShadowRadius] is that sigma in Compose's radius (sigma = 0.577 r + 0.5 px).
     */
    const val SliderThumbShadowAlpha = .12f
    val SliderThumbShadowRadius = 8.dp
    val SliderThumbShadowOffset = 1.3.dp
    /**
     * Measured: the unfilled track reads (51, 51, 53) over the (28, 28, 30) card on the native slider, and (229, 229, 229)
     * on Safari's light one. Fitted: white at 0.10 in a dark scheme gives (51, 51, 52.5), black at 0.10 on white 229.5.
     * One ground each, so the split into colour and alpha is a choice, not a measurement.
     */
    const val SliderUnfilledAlpha = .10f
    /** Authored: the disabled knob and thumb. */
    val DisabledKnob = Color(0xFFE5E5EA)
}

/** The held knob's lens. Where glass cannot refract it stays the white knob: a clear film would leave nothing to see. */
private val HeldKnob = Glass(GlassStyle.clearLens(KnobSpec.LensStrength).copy(fallbackSurface = Color.White))

/** Whether the held knob is drawn as a lens; the diagnostic lets a desktop test draw it as a device without shaders does. */
@OptIn(LiquidGlassDiagnosticApi::class)
private val knobIsLens: Boolean get() = LiquidGlassSupport.hasShaders && !LiquidGlassDiagnostics.standIn

/** Test tag of the knob's own node, so tests read its real, current size and position. */
internal const val GlassKnobTestTag = "liquidglass:knob"
internal const val SliderThumbTestTag = "liquidglass:sliderThumb"

/**
 * The switch knob: an opaque white pill at rest, a clear glass lens 1.56 x 1.6 times larger while
 * [held]. Sized in layout, not scaled, so the lens samples and refracts at its true size; only this
 * node is measured again per frame.
 */
@Composable
internal fun GlassKnob(held: Boolean, enabled: Boolean) {
    val fraction by animateFloatAsState(if (held) 1f else 0f, SteadySpec(if (held) KnobSpec.PressSpring else KnobSpec.ReleaseSpring), label = "knob")
    // The wrapper keeps the rest size in the switch's layout and lets the knob grow around its centre.
    Box(Modifier.size(KnobSpec.KnobWidth, KnobSpec.KnobHeight).wrapContentSize(Alignment.Center, unbounded = true)) {
        val lens = held && enabled
        // The theme's overlay draws a new lens one frame after it is composed. The white knob stays for that frame.
        var lensDrawn by remember { mutableStateOf(false) }
        LaunchedEffect(lens) {
            if (lens) withFrameNanos {}
            lensDrawn = lens
        }
        val look = if (lens) {
            Modifier.drawBehind {
                if (!lensDrawn) drawOutline(CapsuleShape.createOutline(size, layoutDirection, this), Color.White)
            }.then(if (knobIsLens) Modifier else Modifier.knobShadow()).glassEffect(HeldKnob, CapsuleShape)
        } else {
            Modifier.background(if (enabled) Color.White else KnobSpec.DisabledKnob, CapsuleShape)
        }
        Box(
            Modifier.layout { measurable, _ ->
                val f = fraction
                val w = lerp(KnobSpec.KnobWidth.toPx(), KnobSpec.HeldWidth.toPx(), f).toInt().coerceAtLeast(0)
                val h = lerp(KnobSpec.KnobHeight.toPx(), KnobSpec.HeldHeight.toPx(), f).toInt().coerceAtLeast(0)
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { placeable.place(0, 0) }
            }.testTag(GlassKnobTestTag).then(look),
        )
    }
}

/** The slider thumb's shadow. The held switch knob has it too where it is a white pill: it outgrows the track, onto a page that may be white. */
private fun Modifier.knobShadow(): Modifier = dropShadow(
    CapsuleShape,
    Shadow(
        radius = KnobSpec.SliderThumbShadowRadius,
        color = Color.Black,
        offset = DpOffset(0.dp, KnobSpec.SliderThumbShadowOffset),
        alpha = KnobSpec.SliderThumbShadowAlpha,
    ),
)

/** The slider thumb: a 37 x 24 dp opaque white pill with a faint shadow. No lens and no press scale: none was measured. */
@Composable
internal fun SliderThumb(enabled: Boolean) {
    Box(
        Modifier.size(KnobSpec.SliderThumbWidth, KnobSpec.SliderThumbHeight).testTag(SliderThumbTestTag)
            .knobShadow()
            .background(if (enabled) Color.White else KnobSpec.DisabledKnob, CapsuleShape),
    )
}
