package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.time.TimeSource

/**
 * Lets [LiquidGlassTheme] lower the glass's render resolution by itself while the GPU falls behind (#118, #250).
 * **On by default.** Provide `false` above the theme to keep its `renderScale` whatever the frame rate:
 *
 * ```kotlin
 * CompositionLocalProvider(LocalGlassAdaptiveQuality provides false) {
 *     LiquidGlassTheme { App() }
 * }
 * ```
 *
 * **Evidence** (authored): a frame is late when the GPU took longer over it than a 60 Hz frame lasts, 16.7 ms, whatever the
 * display's own rate, so a 90 or 120 Hz screen is not held to its shorter frame. Where Android reports no GPU time, a
 * frame counts as late when it held the screen up for more than one and a half of those. The platform's own deadline
 * is not used: it stretches with the backlog, so a device that is far behind reports most frames on time. The first
 * 300 ms after a rest are no evidence either: a GPU raises its clocks only then (a Pixel 7's frames take three to five
 * times as long until it has, at every scale), nor are the first 100 ms after a step.
 *
 * **The ladder** (authored): the theme's `renderScale` times 0.75, 0.5625, 0.42, 0.32, then 0.25, and never below
 * 0.25 of full resolution, the renderer's floor. A device that is still late there stays there.
 *
 * **Down** at once when three of the last five frames were late, by one or two rungs, as far as the late frames say is
 * needed; by one when more than a quarter of the last twenty were. One slow frame never does it. Below 0.5625 the glass's edge is drawn
 * in steps and its rim is gone, so it takes more to go there: three of the last five frames over eight 60 Hz frames long, or more than half
 * of the last twenty over three, and none of them with a menu or sheet open. It stays there only if twenty frames later the
 * load is down by a quarter; otherwise it goes back and tries again after ten seconds, twenty, and so on. One that opens is a few heavy frames, and a page that changes is twenty just late ones, which are the
 * page's own work: neither is a slow device.
 *
 * **Back up** one rung after five seconds of drawing without a late frame, and only if the GPU time measured there leaves room for the
 * larger one. Time at rest does not count. A climb that has to be taken back doubles the wait, up to 80 seconds.
 * What was learned holds for the life of the process, through pauses and new screens.
 *
 * **Only what moves**: glass that stays as it was while another piece moves keeps the theme's own `renderScale`. It is made once and costs
 * the next frames nothing; a small piece that moves, a pressed button, keeps it too; and a larger one is sharp again 150 ms after it stopped. When what lies under the glass moves, a list that scrolls, all of it takes the learned scale.
 *
 * **At rest**, 600 ms after the last frame, also under a finger that rests, the glass is drawn once more at the theme's own
 * `renderScale`. The first frame of whatever moves next is back at the learned scale. If something keeps ending those
 * rests without a touch, the pause grows to 4.8 seconds, and a device that needs more than 250 ms for that one frame is not asked again.
 *
 * The theme cannot tell what the GPU was busy with: an app whose own drawing is too heavy lowers the glass too.
 *
 * Android 13 and later only: the frame times come from the window's frame metrics, which cost nothing
 * while nothing redraws. Older versions draw a stand-in with no resolution to lower. The desktop and web do not
 * adapt: the theme keeps its `renderScale` there.
 */
val LocalGlassAdaptiveQuality = staticCompositionLocalOf { true }

/** The render-scale factors a step moves along, top first: x0.75 a rung down to the renderer's floor. Authored. */
internal val GlassQualityLadder = floatArrayOf(1f, 0.75f, 0.5625f, 0.42f, 0.32f, 0.25f)

/** What a process has learned about its device: kept through pauses and shared by every theme. Read and written on the main thread. */
internal class GlassQualityMemory {
    var rung = 0
    /** When [rung] last changed. */
    var steppedAt = Long.MIN_VALUE
    /** Climbs that had to be taken back; each doubles the wait before the next. */
    var failedClimbs = 0
    /** The full-scale frame at rest took too long once. */
    var refiningIsTooSlow = false
    /** The load that led below 0.5625, while it is not known yet whether that helped; 0 otherwise. */
    var coarseFrom = 0f
    /** How often it did not, and when it was last given up. */
    var coarseFailures = 0
    var coarseEndedAt = Long.MIN_VALUE

    companion object { val Process = GlassQualityMemory() }
}

/**
 * The pure decision behind [LocalGlassAdaptiveQuality]: a render-scale factor from a stream of frames. Times are nanoseconds
 * from any monotonic origin. Every threshold is authored.
 */
internal class GlassQualityGovernor(
    private val memory: GlassQualityMemory = GlassQualityMemory(),
    private val ladder: FloatArray = GlassQualityLadder,
) {
    /** The factor to draw at: the learned rung, the top while [refined]. */
    val factor: Float get() = if (refined) ladder[0] else ladder[memory.rung]

    /** The glass is at rest and was drawn once at full scale; the rung stays what it was. */
    var refined = false
        private set

    /** Starts the evidence over: something else than the scale has been changed for it. */
    fun forget(now: Long) { loads.clear(); drawnNanos = 0L; changedAt = now }

    /** Nothing has been drawn for as long as a rest takes. */
    fun isAtRest(now: Long): Boolean = now - lastDraw >= PauseNanos

    /** The full-scale frame at rest took too long once: nothing is drawn at full scale again. */
    val isTooSlowToRefine: Boolean get() = memory.refiningIsTooSlow

    /** Something to do at the next rest. */
    val waitsForRest: Boolean get() = climbDue || (memory.rung > 0 && !refined && !memory.refiningIsTooSlow)

    /** The scale last changed: a frame begun before it says nothing about the scale in force. */
    private var changedAt = memory.steppedAt
    /** The rung the evidence below belongs to. */
    private var judged = memory.rung
    private var lastFinish = Long.MIN_VALUE
    private var lastDraw = Long.MIN_VALUE
    /** When the movement now drawing began: the first frame after a rest. */
    private var movedAt = Long.MIN_VALUE

    /** GPU load of the frames at this rung, 1 being a whole 60 Hz frame. */
    private val loads = ArrayDeque<Float>()
    /** Time drawn at this rung since a frame was late. */
    private var drawnNanos = 0L
    private var climbDue = false
    private var climbed = false

    /** The refined frame has not been drawn yet. */
    private var refining = false
    private var pauseNanos = PauseNanos
    private var touchesAtRest = 0

    /**
     * Feeds one rendered frame: when it finished, how long it took from its vsync and how long the GPU worked on it (0
     * when unknown). The report comes at [now], with later frames already on their way. With a [panel] open, a menu or a sheet, nothing is
     * learned that leads below 0.5625: it has just come in, or changes for a moment. Returns true when [factor] changed.
     */
    fun onFrame(finished: Long, duration: Long, gpu: Long, now: Long = finished, panel: Boolean = false): Boolean {
        follow()
        val previous = lastFinish
        lastFinish = maxOf(previous, finished)
        lastDraw = maxOf(lastDraw, finished)
        val began = finished - duration
        // The GPU's own time where it is known: a frame can also be late for a program that is compiled, or for the frames before it.
        if (refined && !refining && (if (gpu > 0) gpu else duration) > TooSlowNanos) memory.refiningIsTooSlow = true
        if (previous == Long.MIN_VALUE || began - previous > RestNanos) movedAt = began
        // Frames on their way when the scale changed, and the queue they leave behind.
        if (refined || (changedAt != Long.MIN_VALUE && began < changedAt + StepSettles)) return false
        // The start of a movement pays for the rest before it (clocks, caches), not for the resolution.
        if (began - movedAt < WarmUp) return false
        if (panel && memory.rung >= Sharp) return false
        val held = minOf(duration, finished - previous)
        val load = if (gpu > 0) gpu / BudgetNanos else (held / (1.5f * BudgetNanos)).let { if (it > 1f) it else 0f }
        loads.addLast(load)
        if (loads.size > Window) loads.removeFirst()
        // A coarser edge is only worth it where the glass is what takes the time: a page that is heavy by itself is no faster for it.
        if (memory.rung > Sharp && memory.coarseFrom > 0f && loads.size == Window) {
            val helped = loads.sorted()[Window / 2] <= memory.coarseFrom * WorthIt
            memory.coarseFrom = 0f
            if (!helped) {
                memory.coarseFailures++
                memory.coarseEndedAt = now
                step(Sharp, now)
                return true
            }
        }
        if (load <= 1f) {
            drawnNanos += held
            if (memory.rung > 0 && drawnNanos >= ClimbNanos shl minOf(memory.failedClimbs, MaxDoublings) && hasRoomAbove()) climbDue = true
            return false
        }
        drawnNanos = 0L
        climbDue = false
        val coarse = memory.rung >= Sharp
        val late = loads.takeLast(Burst).filter { it > if (coarse) CoarseLoad else 1f }.sorted()
        val rungs = when {
            late.size >= BurstLate -> rungsFor(late[late.size / 2])
            loads.size == Window && (if (coarse) loads.count { it > SlowLoad } > Window / 2 else loads.count { it > 1f } > Window / 4) -> if (coarse) rungsFor(loads.sorted()[Window / 2]) else 1
            else -> return false
        }
        if (memory.rung == ladder.lastIndex) return false
        if (memory.rung == Sharp) {
            if (memory.coarseFailures > 0 && now - memory.coarseEndedAt < CoarseAgainNanos shl minOf(memory.coarseFailures - 1, MaxDoublings)) return false
            memory.coarseFrom = loads.sorted()[loads.size / 2]
        }
        if (climbed) memory.failedClimbs++
        climbed = false
        step(minOf(memory.rung + rungs, if (coarse) ladder.lastIndex else Sharp), now)
        return true
    }

    /** One rung, or two where [load] would still be over the budget at the next. */
    private fun rungsFor(load: Float): Int =
        if (memory.rung + 1 < ladder.lastIndex && load * pixels(memory.rung + 1) > 1f) 2 else 1

    /** The work at [rung] against the work now: it goes with the pixels, at most. */
    private fun pixels(rung: Int): Float = (ladder[rung] / ladder[memory.rung]).let { it * it }

    private fun hasRoomAbove(): Boolean = loads.max() * pixels(memory.rung - 1) <= 1f

    /**
     * A frame is about to be drawn at [now], for whatever reason; [touches] counts the presses so far. Returns true when
     * [factor] changed: that frame is already drawn at the learned scale.
     */
    fun onDraw(now: Long, touches: Int = 0): Boolean {
        lastDraw = now
        if (!refined) return false
        if (refining && now - changedAt < RestNanos) { refining = false; return false }
        val untouched = touches == touchesAtRest
        pauseNanos = if (untouched && now - changedAt < BriefNanos) minOf(pauseNanos * 2, PauseNanos * 8) else PauseNanos
        refined = false
        // The rung is the same: what was measured at it before the rest still holds.
        changedAt = now
        return true
    }

    /** Polled while [waitsForRest] and no finger is down. Returns true when [factor] changed. */
    fun rest(now: Long, touches: Int = 0): Boolean {
        follow()
        val pause = now - lastDraw
        if (!waitsForRest || refined || pause < PauseNanos) return false
        val before = factor
        if (climbDue) {
            step(memory.rung - 1, now)
            climbed = true
        }
        if (memory.rung > 0 && !memory.refiningIsTooSlow && pause >= pauseNanos) {
            refined = true
            refining = true
            touchesAtRest = touches
            changedAt = now
        }
        return factor != before
    }

    private fun step(rung: Int, now: Long) {
        memory.rung = rung
        memory.steppedAt = now
        follow()
    }

    /** Starts the evidence over when the rung changed, here or in another theme on the same screen, which sees the same frames. */
    private fun follow() {
        if (judged == memory.rung) return
        judged = memory.rung
        climbed = false
        changedAt = memory.steppedAt
        loads.clear()
        drawnNanos = 0L
        climbDue = false
    }

    private companion object {
        /** A 60 Hz frame. */
        const val BudgetNanos = 16_666_667f
        const val Burst = 5
        const val BurstLate = 3
        const val Window = 20
        /** The last rung (0.5625) at which the edge still looks drawn; judged on a 720 x 1600 phone, 1 January. */
        const val Sharp = 2
        /** How late a frame has to be there to call for a coarser one at once. */
        const val CoarseLoad = 8f
        /** How late, all the time, to call for one: under 20 frames a second. On a nubia Z2473 one picture swiped over another takes 2 to 3. */
        const val SlowLoad = 3f
        /** What is left of the load where a coarser scale is kept. */
        const val WorthIt = .75f
        /** How long it is not tried again after it did not help; doubles each time. */
        const val CoarseAgainNanos = 10_000_000_000L
        /** A gap longer than this between two frames is a rest. */
        const val RestNanos = 100_000_000L
        /** How long a GPU takes to raise its clocks after a rest: 250 to 300 ms on a Pixel 7 (26 December). */
        const val WarmUp = 300_000_000L
        const val StepSettles = 100_000_000L
        const val ClimbNanos = 5_000_000_000L
        /** 5 s doubles at most to 80 s. */
        const val MaxDoublings = 4
        /** Longer than a text cursor's blink, which must not count as a rest. */
        const val PauseNanos = 600_000_000L
        /** A rest shorter than this that no touch ended was not one. */
        const val BriefNanos = 2_000_000_000L
        /** A refined frame slower than this is not worth its wait: a touch would have to sit it out. */
        const val TooSlowNanos = 250_000_000L
    }
}

/**
 * The presses on glass that are down, anywhere in the app. A finger that rests on glass draws no frame, so it would
 * look like one that is gone: a finger that moves while none is down here moves the page ([GlassTravel.pageDrags]). Whoever
 * counts a press down also counts it up when its element leaves the screen (the pointer handlers in a `finally`, [rememberGlassPressSource] when it is disposed), so none is left behind.
 */
internal object GlassHeldPresses {
    /** Presses down now; never below zero, whatever order the calls arrive in. */
    var count = 0
        private set

    /** Presses ever; a change means there was a touch in between. */
    var downs = 0
        private set

    val any: Boolean get() = count > 0

    fun down() { count++; downs++ }

    fun up() { if (count > 0) count-- }
}

private val glassClockOrigin = TimeSource.Monotonic.markNow()

/** Nanoseconds on the governor's clock. */
internal fun glassClockNanos(): Long = glassClockOrigin.elapsedNow().inWholeNanoseconds

/**
 * Calls [onFrame] for each rendered frame, with how long it took, how long the GPU worked on it (0 when unknown) and how
 * long ago it finished, and [onDraw] just before each one is drawn, for as long as [enabled] and this stays in the
 * composition. Platforms that cannot tell never call either.
 */
@Composable
internal expect fun GlassFrameTimes(enabled: Boolean, onDraw: () -> Unit, onFrame: (duration: Long, gpu: Long, age: Long) -> Unit)

/** The factor a theme's glass draws its render scale by ([LiquidGlassState.drawScale]): 1 unless frames are late. */
@Stable
internal class GlassAdaptiveScale(initial: Float = 1f) {
    var factor by mutableFloatStateOf(initial)
    /**
     * What lies under the glass moves, so every piece is made anew in each frame. Glass that itself stays as it is ([standing]) is drawn at the
     * learned scale only then: it is made once and kept otherwise, and costs a frame nothing at any scale.
     */
    var pageMoves by mutableStateOf(false)
    /** [pageMoves], and a finger scrolls it: the pieces on it move too, and are many. */
    var scrolls by mutableStateOf(false)
    /** The factor for glass that has not changed since it was drawn last. */
    val standing: Float get() = if (pageMoves) factor else 1f
    /** There is a rest to wait for. Read by the polling only, never while composing. */
    var waiting by mutableStateOf(false)
}

/**
 * The pixels that a piece which moves by itself is given at least: about those of a phone's tab bar at 0.5625. A pressed button has fewer at full scale, where
 * a lowered one shows steps at its edge and saves nothing. Authored. Replaced in tests.
 */
internal var glassMovingPixels = 50_000f

/** The scale for a piece of [size] with [room] around it that moves: [learned], or more of [full] where the piece is small. In sixteenths, so that few differ. */
internal fun movingGlassScale(learned: Float, full: Float, size: Size, room: Float): Float {
    if (learned >= full) return learned
    val fits = sqrt(glassMovingPixels / ((size.width + room) * (size.height + room)).coerceAtLeast(1f))
    return (floor(fits * 16f) / 16f).coerceIn(learned, full)
}

/** Has a piece of glass drawn once more, sharp, when it has stopped changing: other glass and a finger may go on moving for long. */
internal class GlassSettle(private val scope: CoroutineScope, private val clock: () -> Long = ::glassClockNanos) {
    private var again by mutableIntStateOf(0)
    private var softAt = 0L
    private var waits = false

    /** While drawing: what [drawnSoft] asks for draws this piece again. */
    fun read() = again

    /** It was drawn at the learned scale now. */
    fun drawnSoft() {
        softAt = clock()
        if (waits) return
        waits = true
        scope.launch {
            try {
                while (clock() - softAt < SettleMillis * 1_000_000L) delay(SettleMillis / 3)
                again++
            } finally { waits = false }
        }
    }

    private companion object {
        /** Authored. */
        const val SettleMillis = 150L
    }
}

@Composable
internal fun rememberGlassSettle(): GlassSettle {
    val scope = rememberCoroutineScope()
    return remember(scope) { GlassSettle(scope) }
}

/**
 * Tells when what lies under the glass moves. A finger that drags on no glass says so, until all rests. Otherwise only late frames do: a page that a tab has
 * changed has all the glass on it made anew, and that glass is the first to be lowered, before what moves is drawn any coarser. That ends once frames have
 * been in time for [InTimeNanos].
 */
internal class GlassPageWatch {
    private var drags = GlassTravel.pageDrags
    private var late = 0
    private var byLateness = false
    private var inTimeSince = Long.MIN_VALUE
    /** When the first of the panels that are open came. One more piece of glass on it, or a second panel over it, opens nothing anew. */
    private var openedAt = Long.MIN_VALUE

    /** Before a frame is drawn: whether a finger has moved the page since the last one. */
    fun dragged(): Boolean = (GlassTravel.pageDrags != drags).also { drags = GlassTravel.pageDrags; if (it) byLateness = false }

    /** After one: whether the page is taken to move from now on, given that it [moves] so far. With a [panel] open for [OpensNanos] it is still, and
     * late frames are the panel's. */
    fun moves(moves: Boolean, finished: Long, duration: Long, gpu: Long, panel: Boolean): Boolean {
        if (!panel) openedAt = Long.MIN_VALUE else if (openedAt == Long.MIN_VALUE) openedAt = finished
        if (panel && finished - openedAt > OpensNanos) { late = 0; byLateness = false; return false }
        val isLate = if (gpu > 0) gpu > FrameNanos else duration > FrameNanos * 3 / 2
        late = if (isLate) late + 1 else 0
        if (isLate) inTimeSince = Long.MIN_VALUE else if (inTimeSince == Long.MIN_VALUE) inTimeSince = finished
        if (!moves) { byLateness = late >= 3; return byLateness }
        return !(byLateness && inTimeSince != Long.MIN_VALUE && finished - inTimeSince >= InTimeNanos)
    }

    private companion object {
        const val FrameNanos = 16_666_667L
        /** Authored: about as long as a page takes to fade over another. */
        const val InTimeNanos = 300_000_000L
        /**
         * How long a panel opens. What lies under it changes meanwhile (a button swings back, a title fades), and a large one is made anew in each frame: late
         * frames lower it like any glass on a page that moves. Authored.
         */
        const val OpensNanos = 1_000_000_000L
    }
}

/** The scale [LiquidGlassTheme] adapts, kept at 1 while not [enabled]. A change only draws the glass again. */
@OptIn(LiquidGlassDiagnosticApi::class)
@Composable
internal fun rememberGlassAdaptiveScale(enabled: Boolean): GlassAdaptiveScale {
    val governor = remember(enabled) { GlassQualityGovernor(GlassQualityMemory.Process) }
    val scale = remember(enabled) { GlassAdaptiveScale(if (enabled) governor.factor else 1f) }
    fun publish() {
        if (governor.isTooSlowToRefine) scale.pageMoves = true
        scale.waiting = governor.waitsForRest || scale.pageMoves && !governor.isTooSlowToRefine
        if (scale.factor == governor.factor) return
        scale.factor = governor.factor
        LiquidGlassDiagnostics.adaptiveQualityListener?.invoke(governor.factor)
    }
    val page = remember(governor) { GlassPageWatch() }
    GlassFrameTimes(enabled, onDraw = {
        val changed = governor.onDraw(glassClockNanos(), GlassHeldPresses.downs)
        if (page.dragged()) { scale.pageMoves = true; scale.scrolls = true }
        if (changed) publish()
    }) { duration, gpu, age ->
        val now = glassClockNanos()
        // At full scale all glass is alike, and a phone that cannot refine keeps all of it lowered.
        if (scale.factor < 1f && !governor.isTooSlowToRefine) {
            val moves = page.moves(scale.pageMoves, now - age, duration, gpu, panel = GlassTravel.open > 0)
            // What was late was so with the still glass sharp: it says nothing about the scale in force.
            if (moves && !scale.pageMoves) governor.forget(now)
            scale.pageMoves = moves
            if (!moves) scale.scrolls = false
        }
        governor.onFrame(now - age, duration, gpu, now, panel = GlassTravel.open > 0)
        publish()
    }
    LaunchedEffect(governor, scale) {
        while (enabled) {
            snapshotFlow { scale.waiting }.first { it }
            // A delay requests no frame, so an idle screen stays idle.
            delay(200)
            val now = glassClockNanos()
            // Also under a finger that rests: what it holds is sharp until it moves on.
            if (governor.isAtRest(now) && !governor.isTooSlowToRefine) { scale.pageMoves = false; scale.scrolls = false }
            governor.rest(now, GlassHeldPresses.downs)
            publish()
        }
    }
    return scale
}
