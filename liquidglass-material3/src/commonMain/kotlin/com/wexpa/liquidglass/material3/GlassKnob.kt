package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.CapsuleShape

/**
 * The numbers behind [Switch], [Slider] and [RangeSlider]. Every line says where it comes from:
 * measured (read from a recording of iOS 27), fitted (our spring parameters, fitted to measured frame
 * times) or authored (not visible in any recording). What the held thumb is made of and how it moves is not here: it is the
 * library's one bubble (`GlassBubbleTrack`), the tab bar's own, which a control only gives sizes, a colour and a way to go.
 *
 * Switch: the native UIKit Bluetooth switch in `I-menus-dark` (iPhone, 3 px per point, 60 fps).
 * Slider: two native sliders in Settings (Brightness and Liquid Glass; lossless stills, iOS 27 build 24A5430a,
 * dark, at rest), which agree to the pixel, and the second one held and pulled past its end (iOS 27.4, dark and light).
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

    val Knob = DpSize(KnobWidth, KnobHeight)

    /**
     * Measured, settled hold (I-menus-dark, slow-drag holds 30.63-31.21 s and 32.83-33.43 s, n = 73): width 173.35 +- 0.27 px =
     * 57.7 dp (cap-arc circle fits, validated on the resting knob to 0.07 px), height 115.00 px = 38.3 dp. The slider's held thumb
     * is the same bubble: 174 x 114 px in iOS 27.4's Settings.
     */
    val Held = DpSize(57.7.dp, 38.3.dp)
    /** Measured on the slider: with the finger 59 pt past the end the bubble stands 28 px past its last place. One figure for all controls. */
    val Give = 9.3.dp

    /** Measured: the native switch's on track in the dark appearance, display sRGB (47, 210, 88). */
    val OnTrackDark = Color(47, 210, 88)
    /**
     * The native switch's off track in the dark appearance is see-through: white-ish (235, 235, 245) at 0.3. Measured on
     * iOS 27.4: (101, 101, 105) on a card of 44, and (90, 90, 94) on a page of 28.
     */
    val OffTrackDark = Color(235, 235, 245).copy(alpha = .30f)
    /**
     * Measured on Safari's switch on a light page (`Ctl-safari-controls-light`), opaque over black and white alike.
     * No native light switch is recorded. The two pairs match: the greens are iOS's light and dark system green, and
     * the dark off track is white-ish (235, 235, 245) at 0.3 where (60, 60, 67) at 0.3 over white gives (197, 197, 199),
     * so the web switch is taken as the light appearance's own.
     */
    val OnTrackLight = Color(51, 200, 89)
    val OffTrackLight = Color(197, 197, 199)
    /** Measured on Safari's switch: the track colour lags the knob and settles in about 420 ms. */
    const val TrackFadeMillis = 420
    /**
     * Measured on iOS 27.4's native switch, held and dragged across, dark and light (60 fps): the track starts to take the other
     * side's colour as the knob reaches the other end, not at the middle, and has it 13 to 15 frames later. The curve is authored.
     * No recording has a finger that goes back; that the colour returns when the knob reaches the first end again is authored.
     */
    const val TrackUnderFingerFadeMillis = 230
    /** How near the knob's middle must be to its place at an end to have reached it. Authored. */
    val TrackEndSlack = 1.dp

    /** Measured on the native slider: 18 px. (Safari's web slider, used before, has 4 dp.) */
    val SliderTrackHeight = 6.dp
    /**
     * Measured on the native slider: 111 x 72 px, opaque white, the switch knob's size exactly, flush with the
     * track's ends at 0 and 1. (Safari's web thumb, used before, is 24 x 16 dp.)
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

    /**
     * The dot under the track at each step of a stepped slider, MEASURED on iOS 27.4 (iPhone 13, dark): 3 pt wide, its middle 8.5 pt below
     * the track's, white at .12. The light theme's is authored: black at the same strength, as the track's own unfilled part is.
     */
    val SliderDot = 3.dp
    val SliderDotBelow = 8.5.dp
    const val SliderDotAlpha = .12f
    /**
     * Measured with the bubble 28 px past the end: the track's far end goes with it (26-27 px), its near end follows by 10 px, and it is
     * 9-10 px thick instead of 18. With it 19 px past: 20, 7 and 12 px. So it goes in proportion.
     */
    const val SliderStretchNear = .36f
    const val SliderStretchThin = .5f
    /** Authored: the disabled knob and thumb. */
    val DisabledKnob = Color(0xFFE5E5EA)
}

/** Test tag of the knob's own node, so tests read its real, current size and position: the bubble's, while there is one. */
internal const val GlassKnobTestTag = "liquidglass:knob"
internal const val SliderThumbTestTag = "liquidglass:sliderThumb"

/** The knob's colour, disabled an authored grey. */
internal fun knobColor(enabled: Boolean): Color = if (enabled) Color.White else KnobSpec.DisabledKnob

/**
 * The switch knob: an opaque pill, as large as it is given. [plain] is 1 while it is that; below it the bubble's glass has taken its
 * place, with the [content] in it. Where glass cannot refract the pill itself grows, and then it has the slider thumb's shadow: it
 * outgrows the track, onto a page that may be white.
 */
@Composable
internal fun SwitchKnob(enabled: Boolean, plain: () -> Float, content: (@Composable () -> Unit)?) {
    val track = with(LocalDensity.current) { KnobSpec.SwitchTrackHeight.roundToPx() }
    var outgrown by remember { mutableStateOf(false) }
    Box(
        Modifier.testTag(GlassKnobTestTag).onSizeChanged { outgrown = it.height > track }
            .then(if (outgrown) Modifier.knobShadow { if (plain() == 1f) 1f else 0f } else Modifier)
            .pill(enabled, plain),
        contentAlignment = Alignment.Center,
    ) { content?.invoke() }
}

/** The slider thumb: the same pill with a faint shadow, which goes as the glass comes. */
@Composable
internal fun SliderThumb(enabled: Boolean, plain: () -> Float) {
    Box(Modifier.testTag(SliderThumbTestTag).knobShadow(plain).pill(enabled, plain))
}

private fun Modifier.pill(enabled: Boolean, plain: () -> Float): Modifier = drawWithContent {
    if (plain() == 1f) {
        drawOutline(CapsuleShape.createOutline(size, layoutDirection, this), knobColor(enabled))
        drawContent()
    }
}

/** The slider thumb's shadow, [share] of it. */
private fun Modifier.knobShadow(share: () -> Float): Modifier = dropShadow(CapsuleShape) {
    radius = KnobSpec.SliderThumbShadowRadius.toPx()
    color = Color.Black
    offset = Offset(0f, KnobSpec.SliderThumbShadowOffset.toPx())
    alpha = KnobSpec.SliderThumbShadowAlpha * share()
}
