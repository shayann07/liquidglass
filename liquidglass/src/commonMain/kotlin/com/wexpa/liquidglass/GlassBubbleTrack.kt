package com.wexpa.liquidglass

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max

/** The rim's margin round a bubble on a control: the tab bar's `lensOverflow`. */
private val BubbleMargin = 4.dp

/**
 * The bubble on a control's own track: a plain [color] at [rest], iOS's glass bubble while a finger holds it.
 *
 * [under] is the track, drawn at its [track] size; the bubble looks through it. It rests at one of [stops] places, spread evenly from
 * one end to the other with the same margin all round, and a finger carries it between them. [onSelected] tells where one that was
 * carried comes to rest. A finger that lifts without having carried it says nothing: that is a click, and belongs to [control], the
 * control's own click and semantics. They go here and not on [modifier]: glass is laid out over the page, which gets no touch under it.
 *
 * For this library's own controls, which live in another module. It is not part of the public API: the annotation keeps it out of
 * the compatibility promise, and it may change in any release.
 */
@LiquidGlassDiagnosticApi
@Composable
fun GlassBubbleTrack(
    stops: Int,
    selected: Int,
    onSelected: (Int) -> Unit,
    track: DpSize,
    rest: DpSize,
    held: DpSize,
    /** How far a finger pulls it past its last place. */
    give: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    control: Modifier = Modifier,
    dark: Boolean = LocalGlassDefaults.current.dark,
    enabled: Boolean = true,
    motionEnabled: Boolean = !rememberGlassSystemAccessibility().reduceMotion,
    under: @Composable BoxScope.() -> Unit,
) {
    // Read by the portal as state, as [GlassTabBar]'s values are.
    val given = rememberUpdatedState(remember(stops, selected, onSelected, track, rest, held, give, color, control, dark, enabled, motionEnabled, under) {
        GlassBubbleTrackValues(stops, selected, onSelected, track, rest, held, give, color, control, dark, enabled, motionEnabled, under)
    })
    GlassPortal(modifier) { page -> BubbleOnTrack(page, given.value) }
}

private class GlassBubbleTrackValues(
    val stops: Int,
    val selected: Int,
    val onSelected: (Int) -> Unit,
    val track: DpSize,
    val rest: DpSize,
    val held: DpSize,
    val give: Dp,
    val color: Color,
    val control: Modifier,
    val dark: Boolean,
    val enabled: Boolean,
    val motionEnabled: Boolean,
    val under: @Composable BoxScope.() -> Unit,
)

@Composable
private fun BubbleOnTrack(page: LiquidGlassState, v: GlassBubbleTrackValues) {
    val density = LocalDensity.current
    val material = remember(v.dark, v.color) { GlassBubbleMaterial.of(v.dark, v.color) }
    val handle = rememberGlassBubbleHandle(Unit, GlassBubbleTravel(v.track.height, v.rest, v.held, v.give))
    val track = remember(density, v.track, v.rest, v.held, v.stops) { glassBubbleTrackOf(density, v.track, v.rest, v.held, v.stops) }
    val selected = v.selected.coerceIn(0, v.stops - 1)
    val at = rememberUpdatedState(selected)
    val press = rememberGlassPressSource().also { it.graded = false }
    if (!handle.controller.started) {
        handle.controller.attach(track, null, null, 0f)
        handle.controller.snapToRest(selected)
        handle.publish()
    }
    LaunchedEffect(handle, selected, track) { handle.controller.retarget(selected); handle.wake() }
    LaunchedEffect(handle, v.motionEnabled) { handle.wake() }
    // A host may decline what a finger carried: after the two frames it has to answer in, the bubble goes back to its selection.
    val carries = remember { mutableIntStateOf(0) }
    LaunchedEffect(handle, carries.intValue) {
        if (carries.intValue == 0) return@LaunchedEffect
        repeat(2) { withFrameNanos { } }
        handle.controller.retarget(at.value)
        handle.wake()
    }
    GlassPoseFrameLoop(handle, barProvider = { track }, itemBounds = null, itemCentres = null, inkHalfHeight = 0f, motionEnabled = v.motionEnabled)
    // Wider than the track where it must be: a held bubble is nearly as wide as a switch.
    val node = glassBubbleNode(density, handle, track, press, BubbleMargin, room = Float.POSITIVE_INFINITY)
    val through = rememberLiquidGlassState(page.background, page.inversion, page.frost, page.contrast)
    val select = rememberUpdatedState(v.onSelected)
    val holds = if (v.enabled && v.motionEnabled) {
        Modifier.holdsBubble(handle, track, press, at) { stop -> carries.intValue++; select.value(stop) }
    } else Modifier
    Box(Modifier.size(v.track).then(v.control).then(holds)) {
        Box(Modifier.matchParentSize().liquidGlassSource(through), content = v.under)
        GlassBubble(handle, node, GlassBubbleView(page, through, height = v.track.height), material, press, v.motionEnabled)
    }
}

/** A [track] with [stops] places on it, as the pose controller sees one. */
internal fun glassBubbleTrackOf(density: Density, track: DpSize, rest: DpSize, held: DpSize, stops: Int): GlassSelectorBar = with(density) {
    val width = track.width.toPx()
    val height = track.height.toPx()
    val halfWidth = rest.width.toPx() / 2f
    val halfHeight = rest.height.toPx() / 2f
    val end = halfWidth + (height / 2f - halfHeight)
    val slot = if (stops > 1) ((width - 2f * end) / (stops - 1)).coerceAtLeast(1f) else width
    GlassSelectorBar(
        width = width,
        height = height,
        inset = height / 2f - halfHeight,
        count = stops,
        cornerRadius = height / 2f,
        baseHalfWidth = halfWidth,
        baseHalfHeight = halfHeight,
        allowedHalfHeight = max(halfHeight, height / 2f - this.density),
        heldHalfHeight = held.height.toPx() / 2f,
        heldHalfWidth = held.width.toPx() / 2f,
        density = this.density,
        maxBodyWidth = 2f * held.width.toPx(),
        fixedSlot = slot,
        endReach = end,
    )
}

/**
 * A finger on the control holds the bubble where it is, wherever the finger is, and carries it from there: only in a tab bar does
 * it come to the finger, for there every place is a tab of its own.
 */
private fun Modifier.holdsBubble(handle: GlassPoseHandle, track: GlassSelectorBar, press: GlassPressSource, selected: State<Int>,
                                 onCarried: (Int) -> Unit): Modifier = pointerInput(handle, track) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val controller = handle.controller
        // The finger as the bubble feels it: on it, at the same distance for as long as it is down.
        val aside = if (down.position.x in handle.left..handle.right) 0f else handle.centreX - down.position.x
        fun felt(x: Float) { handle.barPointerX = x + aside; handle.barPointerY = track.centreY; handle.resolvePress() }
        controller.pointerDown(down.position.x + aside, track.centreY, down.uptimeMillis / 1000.0, eligible = true)
        felt(down.position.x)
        handle.wake()
        var lifted = false
        var carried = false
        try {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) { lifted = true; break }
                // A scroll took it.
                if (change.isConsumed) break
                val x = change.position.x + aside
                controller.pointerMove(x, track.centreY, change.uptimeMillis / 1000.0)
                if (!carried && abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
                    carried = true
                    controller.beginDrag(x, track.centreY)
                }
                if (carried) change.consume()
                felt(change.position.x)
                handle.wake()
            }
        } finally {
            handle.barPointerX = Float.NaN
            handle.barPointerY = Float.NaN
            press.release()
            val stop = if (lifted && carried) track.stopNearest(handle.centreX) else selected.value
            if (lifted) controller.pointerUp(stop) else controller.cancel(stop)
            handle.wake()
            if (stop != selected.value) onCarried(stop)
        }
    }
}

private fun GlassSelectorBar.stopNearest(x: Float): Int = (0 until count).minBy { abs(centreOf(it) - x) }
