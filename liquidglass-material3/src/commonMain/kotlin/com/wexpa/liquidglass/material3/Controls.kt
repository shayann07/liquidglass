@file:OptIn(ExperimentalMaterial3Api::class, LiquidGlassDiagnosticApi::class)

package com.wexpa.liquidglass.material3

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import com.wexpa.liquidglass.CapsuleShape
import com.wexpa.liquidglass.GlassBubbleTrack
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import androidx.compose.material3.RangeSlider as M3RangeSlider
import androidx.compose.material3.Slider as M3Slider

/**
 * Material 3's `Switch`, iOS style: a 63 x 28 dp capsule track in [colors]' track colours (fading over
 * 420 ms; the measured iOS ones by default, see [defaultSwitchColors]) and a 37 x 24 dp white knob that becomes iOS's glass bubble,
 * 57.7 x 38.3 dp, while held. A tap switches it, and so does a finger that carries the knob to the other side: the track takes that side's
 * colour as the knob gets there, as iOS 27.4's does, and [onCheckedChange] is called when the finger lifts. Sizes and places are measured
 * on iOS 27's switch; the bubble is the library's one, the tab bar's own; the disabled look and [thumbContent] are authored. The same
 * parameters as Material's.
 */
@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = defaultSwitchColors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    // The bubble counts from the left: right to left, on is there.
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val finger = remember { CarriedSwitch() }
    // The side the track shows: under a finger that carries the knob, that of the end the knob last reached.
    val on = finger.end?.takeIf { enabled && onCheckedChange != null }?.let { (it == 1) != mirrored } ?: checked
    val target = when {
        !enabled -> if (checked) colors.disabledCheckedTrackColor else colors.disabledUncheckedTrackColor
        on -> colors.checkedTrackColor
        else -> colors.uncheckedTrackColor
    }
    val track by animateColorAsState(target, tween(if (finger.end != null) KnobSpec.TrackUnderFingerFadeMillis else KnobSpec.TrackFadeMillis), label = "switchTrack")
    val toggle = if (onCheckedChange != null) Modifier.toggleable(checked, source, null, enabled, Role.Switch, onCheckedChange) else Modifier
    val place = if (checked != mirrored) 1f else 0f
    val carried: ((Int) -> Unit)? = if (onCheckedChange == null) null else { { stop -> onCheckedChange((stop == 1) != mirrored) } }
    GlassBubbleTrack(
        place = { place }, stops = 2, rest = KnobSpec.Knob, held = KnobSpec.Held, give = KnobSpec.Give, color = knobColor(enabled),
        holds = source, modifier = modifier.then(toggle).size(KnobSpec.SwitchTrackWidth, KnobSpec.SwitchTrackHeight).watchesCarry(finger),
        onCarried = carried, enabled = enabled, ink = thumbContent,
        thumb = { plain -> SwitchKnob(enabled, plain, thumbContent) },
    ) { centre ->
        FollowsKnob(finger, centre)
        Box(Modifier.matchParentSize().onSizeChanged { finger.width = it.width }.background(track, CapsuleShape))
    }
}

/** What a switch knows of a finger that carries its knob. */
private class CarriedSwitch {
    var carrying by mutableStateOf(false)
    /** The end the carried knob last reached, 0 the left one and 1 the right one; null without a finger to show it for. */
    var end: Int? by mutableStateOf(null)
    var width = 0
}

/**
 * Notes a finger that goes along the switch, as the bubble's track takes one ([GlassBubbleTrack]): past the touch slop, and not to
 * a scroll around it. It takes nothing: the gesture is the track's.
 */
private fun Modifier.watchesCarry(switch: CarriedSwitch): Modifier = pointerInput(switch) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        try {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) switch.carrying = true
                if (!switch.carrying && awaitPointerEvent(PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) break
            }
        } finally {
            switch.carrying = false
        }
    }
}

/** Keeps [CarriedSwitch.end] at the end the carried knob, its middle at [centre] px, last reached. */
@Composable
private fun FollowsKnob(switch: CarriedSwitch, centre: () -> Float) {
    val density = LocalDensity.current
    LaunchedEffect(switch, switch.carrying, density) {
        if (!switch.carrying) {
            // The owner has as long to answer as the bubble gives it before the knob goes back.
            repeat(2) { withFrameNanos { } }
            switch.end = null
        } else with(density) {
            val first = (KnobSpec.KnobInset + KnobSpec.KnobWidth / 2).toPx()
            val slack = KnobSpec.TrackEndSlack.toPx()
            snapshotFlow(centre).collect { x ->
                if (x <= first + slack) switch.end = 0 else if (x >= switch.width - first - slack) switch.end = 1
            }
        }
    }
}

/**
 * The switch's default track colours. In a dark scheme they are the iOS 27 ones, measured on the native
 * Bluetooth switch (dark appearance): on (47, 210, 88), off see-through, (235, 235, 245) at 0.3. In a light scheme they are those of
 * Safari's switch on iOS 27: on (51, 200, 89), off (197, 197, 199); no native light switch is recorded.
 */
@Composable
private fun defaultSwitchColors(): SwitchColors {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.isDark) {
        SwitchDefaults.colors(checkedTrackColor = KnobSpec.OnTrackDark, uncheckedTrackColor = KnobSpec.OffTrackDark)
    } else {
        SwitchDefaults.colors(checkedTrackColor = KnobSpec.OnTrackLight, uncheckedTrackColor = KnobSpec.OffTrackLight)
    }
}

/**
 * The sliders' default track colours: the scheme's primary, and iOS 27's unfilled grey, white (in a dark scheme) or
 * black (in a light one) at 0.10. iOS's own fill reads (1, 145, 253) dark and (0, 136, 255) light, the system's
 * default tint; an app's tint is its primary.
 */
@Composable
private fun defaultSliderColors(): SliderColors {
    val scheme = MaterialTheme.colorScheme
    val unfilled = if (scheme.isDark) Color.White else Color.Black
    return SliderDefaults.colors(activeTrackColor = scheme.primary, inactiveTrackColor = unfilled.copy(alpha = KnobSpec.SliderUnfilledAlpha))
}

/**
 * Material 3's `Slider`, iOS style: a 6 dp track running under the thumb's whole travel, filled in the
 * scheme's primary (as iOS fills it in the app's tint), and a 37 x 24 dp opaque white thumb, both measured on
 * iOS 27's native slider. Held, the thumb is iOS's glass bubble, the switch's, and shows the track through itself; pulled past an end it takes
 * the track with it. With [steps] a dot under the track marks every place the thumb can rest, as on iOS; an
 * `inactiveTickColor` of your own colours it, and dots that would run together are left out. The gesture, the steps, the keys and what a screen reader is told are Material's, and so are the parameters.
 */
@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = defaultSliderColors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    // As Material's own value overload does it: only the state overload takes a thumb and a track since Material 3 1.13.
    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    state.value = value
    val finger = remember { mutableFloatStateOf(Float.NaN) }
    M3Slider(
        state = state, onValueChange = onValueChange, modifier = if (enabled) modifier.watchesFinger(finger) else modifier, enabled = enabled,
        onValueChangeFinished = onValueChangeFinished, colors = colors, interactionSource = source,
        thumb = { ThumbRoom() },
        track = { GlassSliderTrack(it, valueRange, steps, colors, enabled, source, finger) },
    )
}

/**
 * Material 3's `RangeSlider`, iOS style: the same thin track, filled between the two thumbs, and
 * two thumbs like [Slider]'s. The second thumb is authored (only one thumb was recorded). The same
 * parameters as Material's.
 */
@Composable
fun RangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = defaultSliderColors(),
) {
    val start = remember { MutableInteractionSource() }
    val end = remember { MutableInteractionSource() }
    val state = remember(steps, valueRange) { RangeSliderState(value.start, value.endInclusive, steps, valueRange) }
    state.startValue = value.start
    state.endValue = value.endInclusive
    val finger = remember { mutableFloatStateOf(Float.NaN) }
    M3RangeSlider(
        state = state, onValueChange = onValueChange, modifier = if (enabled) modifier.watchesFinger(finger) else modifier, enabled = enabled,
        onValueChangeFinished = onValueChangeFinished, colors = colors,
        startThumbInteractionSource = start, endThumbInteractionSource = end,
        startThumb = { ThumbRoom() },
        endThumb = { ThumbRoom() },
        track = { GlassRangeTrack(it, steps, colors, enabled, start, end, finger) },
    )
}

/** Where Material lays the thumb out: its size there decides the track's, so it keeps the resting one. The thumb is drawn on the track. */
@Composable
private fun ThumbRoom() = Spacer(Modifier.size(KnobSpec.SliderThumbWidth, KnobSpec.SliderThumbHeight))

/** Keeps [x] at the finger, px from this element's left, NaN without one. It takes nothing: the gesture is Material's. */
private fun Modifier.watchesFinger(x: MutableFloatState): Modifier = pointerInput(x) {
    try {
        awaitPointerEventScope {
            while (true) x.floatValue = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed }?.position?.x ?: Float.NaN
        }
    } finally {
        x.floatValue = Float.NaN
    }
}

/**
 * Material lays the track out between the places of the thumb's middle, half a thumb in from each end. The bubble's track runs under
 * the whole thumb and [KnobSpec.KnobInset] past it on all sides, as a switch's does, so that both have the same bubble.
 */
private fun Modifier.roundTheThumb(): Modifier = layout { measurable, constraints ->
    val inset = KnobSpec.KnobInset.roundToPx()
    val thumb = KnobSpec.SliderThumbWidth.roundToPx()
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val height = KnobSpec.SliderTrackHeight.roundToPx()
    val room = KnobSpec.SwitchTrackHeight.roundToPx()
    val placeable = measurable.measure(Constraints.fixed(width + thumb + 2 * inset, room))
    layout(width, height) { placeable.place(-(thumb / 2 + inset), (height - room) / 2) }
}

/** One thumb on a slider's track, at [value] of [range]: Material moves the value, the bubble goes where it is. */
@Composable
private fun SliderBubble(value: () -> Float, range: ClosedFloatingPointRange<Float>, enabled: Boolean, source: InteractionSource, finger: FloatState,
                         modifier: Modifier, under: @Composable BoxScope.(centre: () -> Float) -> Unit) {
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val inset = with(LocalDensity.current) { KnobSpec.KnobInset.roundToPx() }
    GlassBubbleTrack(
        place = {
            val along = if (range.endInclusive > range.start) ((value() - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f) else 0f
            if (mirrored) 1f - along else along
        },
        stops = 0, rest = KnobSpec.Knob, held = KnobSpec.Held, give = KnobSpec.Give, color = knobColor(enabled),
        holds = source, modifier = modifier, finger = { finger.floatValue + inset }, enabled = enabled,
        thumb = { plain -> SliderThumb(enabled, plain) }, under = under,
    )
}

/** [GlassSliderTrack] for a range: filled between the two thumbs' centres. */
@Composable
private fun GlassRangeTrack(state: RangeSliderState, steps: Int, colors: SliderColors, enabled: Boolean, start: InteractionSource, end: InteractionSource, finger: FloatState) {
    SliderBubble({ state.endValue }, state.trackRange, enabled, end, finger, Modifier.roundTheThumb()) { endCentre ->
        SliderBubble({ state.startValue }, state.trackRange, enabled, start, finger, Modifier.matchParentSize()) { startCentre ->
            TrackLine(colors, enabled, steps, startCentre, endCentre)
        }
    }
}

/**
 * iOS's slider track: one thin capsule, filled from the start to the thumb's centre, with no gap
 * around the thumb (Material's track breaks there). 6 dp tall (measured on the native slider).
 */
@Composable
private fun GlassSliderTrack(state: SliderState, range: ClosedFloatingPointRange<Float>, steps: Int, colors: SliderColors, enabled: Boolean, source: InteractionSource, finger: FloatState) {
    SliderBubble({ state.value }, range, enabled, source, finger, Modifier.roundTheThumb()) { centre -> TrackLine(colors, enabled, steps, null, centre) }
}

/** The dots' colour: iOS's, unless the app gave a tick colour that is not Material's own. */
@Composable
private fun dotColor(colors: SliderColors, enabled: Boolean): Color {
    val material = SliderDefaults.colors()
    val given = if (enabled) colors.inactiveTickColor else colors.disabledInactiveTickColor
    if (given != if (enabled) material.inactiveTickColor else material.disabledInactiveTickColor) return given
    return (if (MaterialTheme.colorScheme.isDark) Color.White else Color.Black).copy(alpha = if (enabled) KnobSpec.SliderDotAlpha else KnobSpec.SliderDotAlpha / 2f)
}

/**
 * The track's line, filled from [from], or from its start where that is null, to [to]: the middles of the thumbs, px from the left. A thumb past
 * its last place draws the line out and thin ([KnobSpec.SliderStretchNear], [KnobSpec.SliderStretchThin]).
 */
@Composable
private fun BoxScope.TrackLine(colors: SliderColors, enabled: Boolean, steps: Int, from: (() -> Float)?, to: () -> Float) {
    val active = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    val inactive = if (enabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor
    val dot = dotColor(colors, enabled)
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.matchParentSize()) {
        val inset = KnobSpec.KnobInset.roundToPx().toFloat()
        val first = inset + KnobSpec.SliderThumbWidth.toPx() / 2f
        val last = size.width - first
        val one = to()
        val other = from?.invoke()
        val low = if (other == null) one else min(one, other)
        val high = if (other == null) one else max(one, other)
        val past = if (high > last) high - last else if (low < first) low - first else 0f
        val left = inset + if (past < 0f) past else past * KnobSpec.SliderStretchNear
        val right = size.width - inset + if (past > 0f) past else past * KnobSpec.SliderStretchNear
        val thick = KnobSpec.SliderTrackHeight.toPx() * (1f - KnobSpec.SliderStretchThin * min(abs(past) / KnobSpec.Give.toPx(), 1f))
        fun line(color: Color, start: Float, end: Float) =
            drawRoundRect(color, Offset(start, (size.height - thick) / 2f), Size(max(end - start, 0f), thick), CornerRadius(thick / 2f))
        val wide = KnobSpec.SliderDot.toPx()
        if (steps > 0 && (last - first) / (steps + 1) >= 2f * wide) {
            // They go along where the line is drawn out.
            val drawnOut = (right - left) / (size.width - 2f * inset)
            for (i in 0..steps + 1) {
                val x = first + (last - first) * i / (steps + 1)
                drawCircle(dot, wide / 2f, Offset(left + (x - inset) * drawnOut, size.height / 2f + KnobSpec.SliderDotBelow.toPx()))
            }
        }
        line(inactive, left, right)
        line(active, if (other != null) low else if (mirrored) one else left, if (other != null) high else if (mirrored) right else one)
    }
}
