package com.wexpa.liquidglass

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.modifier.ModifierLocalConsumer
import androidx.compose.ui.modifier.ModifierLocalReadScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The rim's margin round a bubble on a control: the tab bar's `lensOverflow`. */
private val BubbleMargin = 4.dp

/** How long a control has to answer a tap with a change for its bubble to go there lifted. Authored. */
private const val TapAnswerMillis = 500L

/*
 * A slider's bubble does not wait, so a finger that only begins a scroll on one has to be told apart before it is seen: one that has gone this far up or
 * down, and further so than along, in the first [ScrollSignMillis] is taken for the page's. If no scroll has taken it [ScrollLapseMillis] later, or it
 * lifts before one does, it was the slider's after all and the bubble comes. All authored; the travel is under the 8 dp at which Android starts to scroll.
 */
private val ScrollSignTravel = 3.dp
private const val ScrollSignMillis = 64L
private const val ScrollLapseMillis = 100L

/**
 * The bubble on a control's own track: a plain thumb at [rest], iOS's glass bubble while the control is held.
 *
 * It lies on [under], which has this element's size, and rests at [place], 0 at the left end and 1 at the right, with the same margin at
 * the ends as above and below. With [stops] of 2 and more it rests at that many places only and travels from one to the next; with 0 it
 * rests anywhere and is simply where [place] is, as a slider's thumb is.
 *
 * A press or a drag in [holds] holds it, whoever started it: the control keeps its own click, gesture and semantics (put them on
 * [modifier]). With stops and [onCarried] a finger also carries it along, and [onCarried] tells at which stop it was put down when
 * that is another one. Without stops the control moves [place] itself; [finger] then says where its finger is, for how far past an end.
 *
 * At rest there is no glass: [thumb] and [under] are drawn on the page and nothing runs. The bubble's body, its recordings and its glass
 * exist from the touch until it has settled, and only where glass can refract; elsewhere the thumb takes the bubble's size and stays plain.
 *
 * For this library's own controls, which live in another module. It is not part of the public API: the annotation keeps it out of
 * the compatibility promise, and it may change in any release.
 */
@LiquidGlassDiagnosticApi
@Composable
fun GlassBubbleTrack(
    place: () -> Float,
    stops: Int,
    rest: DpSize,
    held: DpSize,
    /** How far a finger pulls it past its last place. */
    give: Dp,
    /** The thumb's colour, which the glass has too as long as it is not formed. */
    color: Color,
    holds: InteractionSource,
    modifier: Modifier = Modifier,
    onCarried: ((stop: Int) -> Unit)? = null,
    /** The finger on a control without stops, px from this element's left; NaN for none. Read as state. */
    finger: () -> Float = { Float.NaN },
    dark: Boolean = LocalGlassDefaults.current.dark,
    enabled: Boolean = true,
    motionEnabled: Boolean = !rememberGlassSystemAccessibility().reduceMotion,
    /** What the thumb carries, seen in the bubble while there is one. */
    ink: (@Composable () -> Unit)? = null,
    /** The thumb, given the bubble's size at every moment. It draws itself and its ink while `plain` is 1; below that it is glass by so much. */
    thumb: @Composable (plain: () -> Float) -> Unit,
    /** `centre` is the bubble's middle, px from the left. */
    under: @Composable BoxScope.(centre: () -> Float) -> Unit,
) {
    GlassAfterThePage()
    val given = BubbleTravel(LocalDensity.current, rest, held, give, stops, place, finger, motionEnabled)
    val bubble = remember { TrackBubble(given) }
    bubble.given = given
    val glass = glassDrawsWithShaders && LocalGlassRegion.current != null
    val handle = bubble.handle

    LaunchedEffect(bubble, holds, enabled) { if (enabled) bubble.isHeldBy(holds) }
    if (stops > 0) {
        val stop = bubble.chosen
        LaunchedEffect(bubble, stop, stops) { bubble.goTo(stop) }
    }
    if (handle != null) {
        GlassPoseFrameLoop(handle, barProvider = { bubble.nextTrack(handle) }, itemBounds = null, itemCentres = null, inkHalfHeight = 0f, motionEnabled = motionEnabled)
        LaunchedEffect(handle, bubble.held) { if (!bubble.held) bubble.settle(handle) }
        // A still finger lets the frames sleep; the value may move without it.
        if (stops == 0) LaunchedEffect(handle) { snapshotFlow { bubble.wanted() }.collect { handle.wake() } }
    }
    val carried = rememberUpdatedState(onCarried)
    // A host may decline what a finger carried: after the two frames it has to answer in, the bubble goes back to where the host says.
    LaunchedEffect(bubble, bubble.carries) {
        if (bubble.carries == 0) return@LaunchedEffect
        repeat(2) { withFrameNanos { } }
        bubble.goTo(bubble.chosen)
    }

    // What changes long after a tap was not asked for by it.
    LaunchedEffect(bubble, bubble.taps) { if (bubble.taps > 0) { delay(TapAnswerMillis); bubble.forgetTap() } }

    Box(modifier.onSizeChanged { bubble.size = it }
        .then(if (enabled && stops > 0 && onCarried != null) Modifier.carries(bubble) { stop -> carried.value?.invoke(stop) } else Modifier)
        .then(if (enabled && stops == 0) Modifier.yieldsToScroll(bubble) else Modifier)) {
        Box(Modifier.matchParentSize().then(if (glass && handle != null) recordedFor(bubble) else Modifier)) { under(bubble.centre) }
        Box(
            Modifier.align(AbsoluteAlignment.TopLeft)
                .absoluteOffset { bubble.corner() }
                .layout { measurable, constraints ->
                    val body = bubble.body()
                    val placeable = measurable.measure(Constraints.fixed(body.width, body.height))
                    // A held one is taller than its track. Told a size over what it may have, Compose centres the element on what it may.
                    layout(constraints.constrainWidth(placeable.width), constraints.constrainHeight(placeable.height)) { placeable.place(0, 0) }
                },
            propagateMinConstraints = true,
        ) { thumb(bubble.plain) }
        if (glass && handle != null) key(handle) {
            GlassPortal(Modifier.matchParentSize().then(BubbleWithin(bubble)).onGloballyPositioned { bubble.cut = cutOf(it) }) { page ->
                BubbleGlass(page, bubble, handle, color, dark, ink)
            }
        }
    }
}

/** What a control says about its bubble, as [GlassBubbleTrack] was last given it. */
private data class BubbleTravel(
    val density: Density,
    val rest: DpSize,
    val held: DpSize,
    val give: Dp,
    val stops: Int,
    val place: () -> Float,
    val finger: () -> Float,
    val motionEnabled: Boolean,
)

/** The bubble of one control. While it rests it is a place on the track; [handle] is its body and its motion while there is more to it. */
@Stable
private class TrackBubble(given: BubbleTravel) {
    var given: BubbleTravel by mutableStateOf(given)
    var size: IntSize by mutableStateOf(IntSize.Zero)
    var handle: GlassPoseHandle? by mutableStateOf(null)
        private set
    /** A press, a drag or a finger that carries it holds it. */
    var held: Boolean by mutableStateOf(false)
        private set
    /** How often a finger has put it down at another stop. */
    var carries: Int by mutableIntStateOf(0)
        private set
    /** The stop it is at or on its way to. */
    private var stop: Int by mutableIntStateOf(chosenOf(given))
    /** How far a finger has it without a body to move: motion is off. */
    private var aside: Float by mutableFloatStateOf(0f)

    /** The glass has been on the screen; the thumb under it may go. */
    var drawn: Boolean by mutableStateOf(false)
    /** The glass the control lies on, which the bubble looks through with all that is on it; null on the page. */
    var within: GlassMorphHandle? by mutableStateOf(null)
    /** What the bubble's glass has under it. */
    var page: LiquidGlassState? by mutableStateOf(null)
    /** The track, where [page] is without it. */
    val recording: LiquidGlassState by lazy(LazyThreadSafetyMode.NONE) { LiquidGlassState(Color.Transparent, 0f, 0f, 0f, 1f) }
    /** What an ancestor leaves of the control, in its own px; null for all. */
    var cut: Rect? by mutableStateOf(null)

    private var bar: GlassSelectorBar? = null
    private var barOf: Any? = null

    private var pressed = false
    private var carrying = false
    /** Without stops: the finger is taken for a scroll's, so its press holds nothing. */
    private var scrolling = false
    /** The finger on a control with stops: whether it is down, how far it has come and when. */
    private var touching = false
    /** A finger has been on the control since it last changed: what changes it now is a tap, and the bubble goes there lifted. */
    private var tapped = false
    /** When it lifted, in the pointer's seconds. */
    var liftedAt = Double.NaN
    private var travelled = 0f
    private var touchedAt = 0.0
    /** The hold under way: the bubble's middle and the finger's way when it began, and whether the finger drives it. */
    private var from = 0f
    private var fromTravelled = 0f
    private var byFinger = false
    /** How far past the end of the way the finger went down: a thumb at its end may be touched there. */
    private var fromPast = 0f
    /** Without stops: the last place the controller was told, and the time of the frame before this one. */
    private var toldX = 0f
    private var frameBefore = 0.0

    /** The stop the control is set to. */
    val chosen: Int get() = chosenOf(given)

    private fun chosenOf(given: BubbleTravel): Int =
        if (given.stops > 0) (given.place() * (given.stops - 1)).roundToInt().coerceIn(0, given.stops - 1) else 0

    /** The track as the controller sees it. */
    fun track(): GlassSelectorBar {
        val g = given
        val of = listOf(size, g.density, g.rest, g.held, g.stops)
        bar?.takeIf { barOf == of }?.let { return it }
        return with(g.density) { glassBubbleTrackOf(this, DpSize(size.width.toDp(), size.height.toDp()), g.rest, g.held, g.stops) }
            .also { bar = it; barOf = of }
    }

    /** Where it rests now, px from the left. */
    private fun resting(): Float {
        val track = track()
        return if (given.stops > 0) track.centreOf(stop)
        else track.firstCentre + (track.lastCentre - track.firstCentre) * given.place().coerceIn(0f, 1f)
    }

    private fun centreNow(): Float = handle?.centreX ?: track().let { track ->
        val rests = resting()
        if (aside == 0f) rests else track.clampCentre(rests + aside)
    }
    val centre: () -> Float = { centreNow() }

    /** The thumb's or the bubble's own size. */
    fun body(): IntSize {
        val h = handle ?: return with(given.density) { IntSize(given.rest.width.roundToPx(), given.rest.height.roundToPx()) }
        return IntSize((h.right - h.left).roundToInt().coerceAtLeast(0), (h.bottom - h.top).roundToInt().coerceAtLeast(0))
    }

    /** The left and upper end of it. */
    fun corner(): IntOffset {
        handle?.let { return IntOffset(it.left.roundToInt(), it.top.roundToInt()) }
        val track = track()
        return IntOffset((centreNow() - track.baseHalfWidth).roundToInt(), (track.centreY - track.baseHalfHeight).roundToInt())
    }

    val plain: () -> Float = {
        val h = handle
        if (h == null || !drawn) 1f else 1f - max(h.formation, h.transitAppearance)
    }

    /** Gives it a body where it rests, unless it has one; null while there is none to give. */
    private fun wake(): GlassPoseHandle? {
        handle?.let { return it }
        val g = given
        if (!g.motionEnabled || size.width == 0 || size.height == 0) return null
        val wait = if (g.stops == 0) GlassSliderWaitSeconds else GlassHoldWaitSeconds
        val spec = glassBubbleSpec(GlassBubbleTravel(with(g.density) { size.height.toDp() }, g.rest, g.held, g.give, wait = wait))
        val next = GlassPoseHandle(GlassPoseController(spec))
        next.controller.attach(aimed(), null, null, 0f)
        next.controller.snapToRest(index())
        next.publish()
        drawn = false
        handle = next
        return next
    }

    /** [track] with the present resting place. */
    private fun aimed(): GlassSelectorBar = track().also { if (given.stops == 0) it.restAt = resting() }

    /** The controller's name for where it rests: a stop, or on a free track an end of it or the place between. */
    private fun index(): Int {
        if (given.stops > 0) return stop
        val track = track()
        val at = resting()
        return if (at <= track.firstCentre + .25f) 0 else if (at >= track.lastCentre - .25f) track.count - 1 else 1
    }

    /** Where a held bubble without stops is wanted: at the control's value, and past an end by as much as the finger is. */
    fun wanted(): Float {
        val track = track()
        val at = resting()
        val now = pastEnd()
        val past = if (now > 0f) max(now - max(fromPast, 0f), 0f) else min(now - min(fromPast, 0f), 0f)
        val there = if (past > 0f) at >= track.lastCentre - .5f else at <= track.firstCentre + .5f
        return if (there) at + past else at
    }

    private fun pastEnd(): Float = given.finger().let { if (it.isNaN()) 0f else it - track().clampCentre(it) }

    /** The track for the frame that is about to be stepped. Without stops it also tells the controller where the control's value has gone. */
    fun nextTrack(handle: GlassPoseHandle): GlassSelectorBar {
        val track = aimed()
        if (given.stops > 0) return track
        val controller = handle.controller
        when (controller.mode) {
            GlassPoseMode.Held, GlassPoseMode.PressPending -> {
                val x = wanted()
                if (x != toldX) {
                    // As of the last frame, so that this one already goes there.
                    controller.pointerMove(x, track.centreY, frameBefore)
                    toldX = x
                    feel(handle, x)
                }
            }
            GlassPoseMode.Rest -> if (abs(controller.centreX - resting()) > .25f) controller.retarget(index())
            else -> controller.retarget(index())
        }
        frameBefore = secondsOf(handle)
        return track
    }

    /** The time of a hold no pointer event drives: the frames' own, set far from any pointer clock so that the two are never compared. */
    private fun secondsOf(handle: GlassPoseHandle): Double = handle.clock.toDouble() - 1e6

    private fun feel(handle: GlassPoseHandle, x: Float) {
        handle.barPointerX = x
        handle.barPointerY = track().centreY
        handle.resolvePress()
    }

    /** Holds it for as long as [source] has a press or a drag. */
    suspend fun isHeldBy(source: InteractionSource) {
        val open = ArrayList<Interaction>()
        try {
            source.interactions.collectLatest { now ->
                when (now) {
                    is PressInteraction.Press -> open += now
                    // Along the track after all.
                    is DragInteraction.Start -> { open += now; scrolling = false }
                    is PressInteraction.Release -> open -= now.press
                    is PressInteraction.Cancel -> open -= now.press
                    is DragInteraction.Stop -> open -= now.start
                    is DragInteraction.Cancel -> open -= now.start
                }
                val cancelled = now is PressInteraction.Cancel || now is DragInteraction.Cancel
                // A press that turns into a drag is cancelled first.
                if (open.isEmpty() && cancelled) withFrameNanos { }
                pressed = open.isNotEmpty()
                follow(cancelled)
            }
        } finally {
            pressed = false
            follow(cancelled = true)
        }
    }

    private fun follow(cancelled: Boolean) {
        val now = pressed && !scrolling || carrying
        if (now == held) return
        held = now
        if (now) return hold()
        aside = 0f
        val h = handle ?: return
        h.barPointerX = Float.NaN
        h.barPointerY = Float.NaN
        h.pressSource?.release()
        aimed()
        // A scroll's finger never asked for a lift: nothing of it is left to coast, as a cancelled lift's speed would.
        if (scrolling) { h.controller.snapToRest(index()); h.publish() }
        else if (cancelled) h.controller.cancel(index()) else h.controller.pointerUp(index())
        h.wake()
    }

    fun scrolls(away: Boolean) {
        scrolling = away
        follow(cancelled = away)
    }

    /**
     * The hold is of the bubble's middle, wherever the finger is: only in a tab bar does it come to the finger or grow about it, for
     * there every place is a tab of its own. So it keeps the finger's distance for as long as it is carried.
     */
    private fun hold() {
        val h = wake() ?: return
        val controller = h.controller
        val track = aimed()
        from = controller.centreX
        fromTravelled = travelled
        byFinger = touching
        fromPast = pastEnd()
        toldX = from
        frameBefore = secondsOf(h)
        controller.pointerDown(from, track.centreY, if (byFinger) touchedAt else frameBefore, eligible = true)
        feel(h, from)
        h.wake()
    }

    fun touch(seconds: Double) { touching = true; tapped = true; travelled = 0f; touchedAt = seconds }

    fun move(by: Float, seconds: Double) {
        travelled = by
        touchedAt = seconds
        if (!held) return
        val h = handle
        if (h == null) { if (carrying) aside = by } else if (byFinger) {
            val x = from + by - fromTravelled
            h.controller.pointerMove(x, track().centreY, seconds)
            feel(h, x)
            h.wake()
        }
    }

    /** The finger has gone far enough to carry it. */
    fun carry() {
        carrying = true
        follow(cancelled = false)
        val h = handle
        if (h != null && byFinger) { h.controller.beginDrag(from + travelled - fromTravelled, track().centreY); h.wake() }
    }

    /** Touches that ended without a carry; each is a tap the control may answer with a change ([forgetTap]). */
    var taps: Int by mutableIntStateOf(0)
        private set

    fun forgetTap() { if (!touching) tapped = false }

    /** The finger is off it; a [lifted] one that carried it leaves it at the nearest stop. True when that is another one than before. */
    fun leave(lifted: Boolean): Boolean {
        touching = false
        if (!lifted) liftedAt = Double.NaN
        if (!lifted) tapped = false
        if (!carrying) { if (lifted) taps++; return false }
        // What the app sets after this is no answer to a tap.
        tapped = false
        val before = stop
        if (lifted) stop = track().stopNearest(centreNow())
        carrying = false
        follow(cancelled = !lifted)
        if (stop == before) return false
        carries++
        return true
    }

    /** The stop it was left at. */
    val left: Int get() = stop

    /** The control is set to stop [next]. */
    fun goTo(next: Int) {
        if (next == stop) return
        val h = wake() // Where it still is.
        stop = next
        h?.controller?.liftsTrips = tapped
        h?.askedAt = if (tapped) liftedAt else Double.NaN
        tapped = false
        h?.controller?.retarget(next)
        h?.wake()
    }

    /** Waits until [awake] has come to rest and takes it away. */
    suspend fun settle(awake: GlassPoseHandle) {
        do { withFrameNanos { } } while (!awake.controller.isIdle)
        if (handle === awake) { handle = null; drawn = false }
    }
}

/** A finger that goes along the control carries [bubble]; one that does not is the control's own click. It is told of the stop it [onPutDown] the bubble at. */
private fun Modifier.carries(bubble: TrackBubble, onPutDown: (Int) -> Unit): Modifier = pointerInput(bubble) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        bubble.touch(down.uptimeMillis / 1000.0)
        var lifted = false
        var carrying = false
        try {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) { lifted = true; bubble.liftedAt = change.uptimeMillis / 1000.0; if (carrying) change.consume(); break }
                // A scroll took it.
                if (change.isConsumed) break
                val by = change.position.x - down.position.x
                bubble.move(by, change.uptimeMillis / 1000.0)
                if (!carrying && abs(by) > viewConfiguration.touchSlop) {
                    carrying = true
                    bubble.carry()
                }
                if (carrying) change.consume()
                // A scroll around the control takes the finger after the control has seen the event, so that shows only now.
                else if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) break
            }
        } finally {
            if (bubble.leave(lifted)) onPutDown(bubble.left)
        }
    }
}

/** Tells [bubble], which has no stops, of a finger that sets out up or down the page. It takes nothing. */
private fun Modifier.yieldsToScroll(bubble: TrackBubble): Modifier = pointerInput(bubble) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        bubble.scrolls(false)
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if (!change.pressed || change.uptimeMillis - down.uptimeMillis > ScrollSignMillis) return@awaitEachGesture
            val by = change.position - down.position
            if (abs(by.y) > ScrollSignTravel.toPx() && abs(by.y) > abs(by.x)) break
        }
        bubble.scrolls(true)
        val taken = withTimeoutOrNull(ScrollLapseMillis) {
            // Only a scroll consumes a move here; the slider's own tap detector consumes the lift.
            var change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
            while (change != null && change.pressed && !change.isConsumed) {
                change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
            }
            change == null || change.pressed
        }
        if (taken != true) bubble.scrolls(false)
    }
}

/**
 * Records the track for [bubble] to look through and draws it as ever. On the page the recording stays empty: the bubble looks through the
 * page, which has the track on it. It reaches past the track on all sides, for what the bubble adds to it ends where the recording does.
 */
@Composable
private fun recordedFor(bubble: TrackBubble): Modifier {
    val layer = rememberGraphicsLayer()
    DisposableEffect(bubble, layer) {
        bubble.recording.layer = layer
        onDispose { if (bubble.recording.layer === layer) bubble.recording.layer = null }
    }
    val room = with(LocalDensity.current) { bubble.given.held.height.roundToPx() }
    return Modifier.roomier(room)
        .onGloballyPositioned { bubble.recording.sourceCoordinates = it; bubble.recording.sourceSize = it.size.toSize() }
        .drawWithContent {
            val absent = bubble.within != null || bubble.page?.inPortal == true
            layer.record { if (absent) this@drawWithContent.drawContent() }
            drawContent()
        }
        .roomier(-room)
}

/** Lays out what follows [by] px larger on every side, about the same middle. */
private fun Modifier.roomier(by: Int): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints.fixed((constraints.maxWidth + 2 * by).coerceAtLeast(0), (constraints.maxHeight + 2 * by).coerceAtLeast(0)))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-by, -by) }
}

/** The part of an element its ancestors leave, in its own px, with room on the sides nothing cuts: a bubble stands past its track there. */
private fun cutOf(at: LayoutCoordinates): Rect? {
    val origin = at.positionInRoot()
    val seen = at.boundsInRoot()
    if (seen.isEmpty) return Rect.Zero
    val far = 1e4f
    val left = seen.left > origin.x + .5f
    val top = seen.top > origin.y + .5f
    val right = seen.right < origin.x + at.size.width - .5f
    val bottom = seen.bottom < origin.y + at.size.height - .5f
    if (!left && !top && !right && !bottom) return null
    return Rect(if (left) seen.left - origin.x else -far, if (top) seen.top - origin.y else -far,
        if (right) seen.right - origin.x else far, if (bottom) seen.bottom - origin.y else far)
}

/** Finds the glass a control lies on and has it record itself for the bubble meanwhile, as [GlassWithin] does for a lens. */
private data class BubbleWithin(val bubble: TrackBubble) : ModifierLocalConsumer {
    override fun onModifierLocalsUpdated(scope: ModifierLocalReadScope) {
        val host = with(scope) { ModifierLocalGlassMorph.current }?.takeIf { !it.inkOnly }
        Snapshot.withoutReadObservation {
            val before = bubble.within
            if (before === host) return@withoutReadObservation
            if (before != null) before.lenses--
            if (host != null) host.lenses++
            bubble.within = host
        }
    }
}

/** The bubble itself, over the page. */
@Composable
private fun BubbleGlass(page: LiquidGlassState, bubble: TrackBubble, handle: GlassPoseHandle, color: Color, dark: Boolean, ink: (@Composable () -> Unit)?) {
    val density = LocalDensity.current
    val material = remember(dark, color) { GlassBubbleMaterial.of(dark, color) }
    val press = rememberGlassPressSource().also { it.graded = false }
    val track = bubble.track()
    // Wider than the track where it must be: a held bubble is nearly as wide as a switch.
    val node = glassBubbleNode(density, handle, track, press, BubbleMargin, room = Float.POSITIVE_INFINITY)
    bubble.page = page
    val through = bubble.within?.drawn?.takeIf { it.layer != null } ?: bubble.recording
    val height = with(density) { track.height.toDp() }
    val view = remember(page, through, height) { GlassBubbleView(page, through, height = height) }
    Box(Modifier.fillMaxSize().drawWithContent {
        val cut = bubble.cut
        if (cut == null) drawContent() else clipRect(cut.left, cut.top, cut.right, cut.bottom) { this@drawWithContent.drawContent() }
        if (!bubble.drawn) bubble.drawn = true
    }) {
        // What it carries keeps its size, as a segment's word does (measured); its element is centred on the bubble.
        GlassBubble(handle, node, view, material, press, bubble.given.motionEnabled, inkGrows = false) {
            if (ink != null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ink() }
        }
    }
}

/** A [track] with [stops] places on it, or with 0 one that may be rested on anywhere, as the pose controller sees one. */
internal fun glassBubbleTrackOf(density: Density, track: DpSize, rest: DpSize, held: DpSize, stops: Int): GlassSelectorBar = with(density) {
    val width = track.width.toPx()
    val height = track.height.toPx()
    val halfWidth = rest.width.toPx() / 2f
    val halfHeight = rest.height.toPx() / 2f
    val end = halfWidth + (height / 2f - halfHeight)
    // The bubble's speeds are in steps from one place to the next. Without such places a step is its own width, about what it is in the
    // tab bar, where the speeds were measured: a 95 dp pill on tabs of 87 dp. Authored.
    val slot = when {
        stops > 1 -> ((width - 2f * end) / (stops - 1)).coerceAtLeast(1f)
        stops == 1 -> width
        else -> 2f * halfWidth
    }
    GlassSelectorBar(
        width = width,
        height = height,
        inset = height / 2f - halfHeight,
        // The ends and the place between.
        count = if (stops > 0) stops else 3,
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
    ).also { if (stops == 0) it.restAt = width / 2f }
}

private fun GlassSelectorBar.stopNearest(x: Float): Int = (0 until count).minBy { abs(centreOf(it) - x) }
