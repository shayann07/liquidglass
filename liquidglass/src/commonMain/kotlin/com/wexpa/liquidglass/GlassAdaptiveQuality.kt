package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.delay
import kotlin.time.TimeSource

/**
 * Lets [LiquidGlassTheme] lower the glass's render resolution by itself while frames are missed (#118, #250).
 * **On by default.** Provide `false` above the theme to keep its `renderScale` whatever the frame rate:
 *
 * ```kotlin
 * CompositionLocalProvider(LocalGlassAdaptiveQuality provides false) {
 *     LiquidGlassTheme { App() }
 * }
 * ```
 *
 * **The ladder** (authored): the theme's `renderScale` times 0.75, 0.5625, 0.42, 0.32, then 0.25, and never below
 * 0.25 of full resolution, the renderer's floor. A device that still misses frames there stays there.
 *
 * **One step down** when more than a quarter of the recent frames missed their deadline, judged on whichever of
 * these fills first:
 * - 20 frames within the last second;
 * - one second of drawing, however few frames that is, with at least three of them late. This is what a device
 *   drawing a few frames a second reaches. It counts drawing time, not time at rest, over the last ten seconds, and
 *   leaves out the first frame after a rest, the first second of the app, and the four frames a step's own rebuild
 *   draws.
 *
 * So one slow frame, such as the first frame of a tap while the GPU clock rises, never triggers a step.
 *
 * **One step back up**, retracing the ladder, after three seconds without a missed frame; a screen at rest counts.
 * Each time a step up has to be taken back the wait doubles, up to 48 seconds, so a device that cannot hold the
 * higher resolution does not keep trying it.
 *
 * **Every step waits** until no frame has been drawn for 300 ms, or for twice as long as the last frame took if that
 * is longer, and until no finger is down on glass, so a step never
 * lands under one.
 *
 * **At rest it is always sharp.** Once nothing has been drawn for that long, the glass is drawn once more at the
 * theme's own `renderScale` and stays so; the lowered scale returns within the first few frames of the next
 * movement. A device on which that one frame takes longer than 250 ms does not repeat it, and climbs the ladder instead.
 *
 * The theme cannot tell why a frame was late: an app whose own work misses deadlines lowers the glass too.
 *
 * Android 13 and later only: each rendered frame's deadline comes from the window's frame metrics, which cost nothing
 * while nothing redraws. Older versions draw a stand-in with no resolution to lower. The desktop and web do not
 * adapt: the theme keeps its `renderScale` there.
 */
val LocalGlassAdaptiveQuality = staticCompositionLocalOf { true }

/** The render-scale factors a step moves along, top first: x0.75 a rung down to the renderer's floor. Authored. */
internal val GlassQualityLadder = floatArrayOf(1f, 0.75f, 0.5625f, 0.42f, 0.32f, 0.25f)

/**
 * The pure decision behind [LocalGlassAdaptiveQuality]: a render-scale factor from a stream of frames,
 * each either on time or missed. Times are nanoseconds from any monotonic origin. Every threshold is authored.
 */
internal class GlassQualityGovernor(
    private val ladder: FloatArray = GlassQualityLadder,
    private val windowNanos: Long = 1_000_000_000L,
    private val missShare: Float = 0.25f,
    private val minFrames: Int = 20,
    private val recoverNanos: Long = 3_000_000_000L,
    private val idleNanos: Long = 300_000_000L,
) {
    private var rung = 0
    private var targetRung = 0

    /** The factor in force: [target] once the glass has been still for long enough ([apply]), the top while [sharp]. */
    val factor: Float get() = if (sharp) ladder[0] else ladder[rung]

    /** The glass is at rest and drawn at full scale, whatever the rung ([sharpen]). */
    var sharp = false
        private set
    private var sharpSince = Long.MIN_VALUE
    /** Frames still expected from the sharp redraw itself; they are not movement, or a still screen would cycle. */
    private var sharpRedraws = 0
    /** Frames drawn while [sharp] without a rest between them. */
    private var sharpFrames = 0
    private var sharpIsTooSlow = false

    /** There is something to wait for: a step to apply, a rest to draw sharply or a rung to climb back. */
    val busy: Boolean get() = rung > 0 || targetRung != rung

    /** What [busy] waits for lands at the next still moment, not after seconds. */
    val waitsForRest: Boolean get() = targetRung != rung || (rung > 0 && !sharp && !sharpIsTooSlow)

    /** The factor the frames call for; it takes effect at the next still moment ([apply]). */
    val target: Float get() = ladder[targetRung]

    private var firstFrame = Long.MIN_VALUE
    private var lastFrame = Long.MIN_VALUE
    private var lastDuration = 0L

    // The last second's frames: what a device that draws 20 of them in it is judged on.
    private val times = ArrayDeque<Long>()
    private val misses = ArrayDeque<Boolean>()
    private var missCount = 0

    /** A frame of the slow window: when it finished, the drawing time it stands for, and whether it was late. */
    private class Drawn(val at: Long, val busy: Long, val missed: Boolean)

    // The last second of drawing time: what a device too slow for 20 frames a second is judged on.
    private val drawn = ArrayDeque<Drawn>()
    /** Frames still to leave out of [drawn], because the last step's rebuild drew them. */
    private var rebuildFrames = 0
    /** Frames still to leave out altogether after [sharp] ended. */
    private var settlingFrames = 0

    private var lastMiss = Long.MIN_VALUE
    private var lastStep = Long.MIN_VALUE
    private var steppedUp = false
    /** Step-ups that had to be taken back; each doubles the wait before the next. */
    private var failedSteps = 0

    /**
     * Feeds one rendered frame that finished at [now] and took [duration] (0 when unknown, which leaves it out of
     * the slow window); returns true when [target] changed.
     */
    fun onFrame(now: Long, missed: Boolean, duration: Long = 0L): Boolean {
        val previous = lastFrame
        if (firstFrame == Long.MIN_VALUE) firstFrame = now
        lastFrame = now
        lastDuration = duration
        if (sharp) return blur(previous, now, duration)
        if (settlingFrames > 0) { settlingFrames--; return false }
        if (targetRung < rung && missed) {
            // A miss while a step back up waits cancels it: the scale it would leave is still needed.
            targetRung = rung
            forget(); lastMiss = now
            return true
        }
        // Frames drawn before a pending step down lands say nothing about the scale it moves to.
        if (targetRung != rung) return false
        times.addLast(now); misses.addLast(missed)
        if (missed) { missCount++; lastMiss = now }
        while (times.isNotEmpty() && now - times.first() > windowNanos) {
            times.removeFirst()
            if (misses.removeFirst()) missCount--
        }
        noteDrawn(previous, now, missed, duration)
        val late = (times.size >= minFrames && missCount > missShare * times.size) || drawingIsLate()
        if (!late || rung == ladder.lastIndex) return false
        if (steppedUp) { failedSteps++; steppedUp = false }
        targetRung = rung + 1
        lastStep = now
        // The frames that led here were drawn at the old scale; judge the new one on its own frames.
        forget()
        return true
    }

    /**
     * Draws the resting glass once at full scale; returns true when [factor] changed. The rung stays: movement returns to
     * it ([onFrame]), so a device that needs the lowered scale has it for all but the first frames of a gesture.
     */
    fun sharpen(now: Long): Boolean {
        if (sharp || rung == 0 || targetRung != rung || sharpIsTooSlow || now - lastFrame < stillNanos()) return false
        sharp = true
        sharpSince = now
        sharpRedraws = RebuildFrames
        sharpFrames = 0
        return true
    }

    /** A frame while [sharp]: one alone keeps it (the sharp frame, a clock's tick), more in a row are movement. */
    private fun blur(previous: Long, now: Long, duration: Long): Boolean {
        if (duration > SharpNanos) sharpIsTooSlow = true
        if (sharpRedraws > 0 && now - duration - sharpSince < RestNanos) { sharpRedraws--; return false }
        if (now - duration - previous > RestNanos) sharpFrames = 0
        if (++sharpFrames < MovingFrames) return false
        sharp = false
        // Frames already on their way were drawn at full scale: they say nothing about the rung.
        settlingFrames = RebuildFrames
        return rung > 0
    }

    private fun stillNanos(): Long = maxOf(idleNanos, 2 * lastDuration)

    private fun noteDrawn(previous: Long, now: Long, missed: Boolean, duration: Long) {
        if (rebuildFrames > 0) { rebuildFrames--; return }
        if (duration <= 0L || now - firstFrame < WarmUpNanos) return
        // The first frame after a rest pays for the rest (clocks, caches), not for the resolution.
        if (previous == Long.MIN_VALUE || now - duration - previous > RestNanos) return
        // Frames overlap in the pipeline: each stands only for the time since the one before it.
        drawn.addLast(Drawn(now, minOf(duration, now - previous), missed))
        while (now - drawn.first().at > DrawnAgeNanos) drawn.removeFirst()
        while (drawn.size > MinLate && drawn.sumOf { it.busy } - drawn.first().busy >= windowNanos) drawn.removeFirst()
    }

    private fun drawingIsLate(): Boolean {
        val late = drawn.count { it.missed }
        return late >= MinLate && late > missShare * drawn.size && drawn.sumOf { it.busy } >= windowNanos
    }

    /** Steps back up once nothing has missed for long enough; returns true when [target] changed. */
    fun recover(now: Long): Boolean {
        if (rung == 0 || targetRung != rung) return false
        val wait = recoverNanos shl minOf(failedSteps, MaxDoublings)
        if (now - maxOf(lastMiss, lastStep) < wait) return false
        targetRung = rung - 1
        lastStep = now
        forget()
        return true
    }

    /** Puts [target] in force if the glass is still; returns true when the rung changed. */
    fun apply(now: Long): Boolean {
        // A slow device is still drawing between two frames that finish 700 ms apart.
        if (targetRung == rung || now - lastFrame < stillNanos()) return false
        steppedUp = targetRung < rung
        rung = targetRung
        lastStep = now
        forget()
        rebuildFrames = RebuildFrames
        return true
    }

    private fun forget() {
        times.clear(); misses.clear(); missCount = 0
        drawn.clear()
    }

    private companion object {
        /** Late frames the slow window needs, so one or two long ones are never enough. */
        const val MinLate = 3
        /** Drawing older than this says nothing about now. */
        const val DrawnAgeNanos = 10_000_000_000L
        /** A gap longer than this between two frames is a rest. */
        const val RestNanos = 100_000_000L
        /** The slow window ignores an app's opening second: start-up is slow on every device. */
        const val WarmUpNanos = 1_000_000_000L
        /** Frames a step's own rebuild draws (counted on a Pixel 7, #118). */
        const val RebuildFrames = 4
        /** Frames in a row, at rest, that mean the glass is moving again. Authored. */
        const val MovingFrames = 2
        /** A sharp frame slower than this is not worth its wait: a touch would have to sit it out. Authored. */
        const val SharpNanos = 250_000_000L
        /** 3 s doubles at most to 48 s. */
        const val MaxDoublings = 4
    }
}

/**
 * The presses on glass that are down, anywhere in the app. A finger that rests on glass draws no frame, so a waiting
 * step would land under it: [rememberGlassAdaptiveScale] waits for the lift instead, however long the hold. Whoever
 * counts a press down also counts it up when its element leaves the screen (the pointer handlers in a `finally`, [rememberGlassPressSource] when it is disposed), so none is left behind.
 */
internal object GlassHeldPresses {
    /** Presses down now; never below zero, whatever order the calls arrive in. */
    var count = 0
        private set

    val any: Boolean get() = count > 0

    fun down() { count++ }

    fun up() { if (count > 0) count-- }
}

private val glassClockOrigin = TimeSource.Monotonic.markNow()

/** Nanoseconds on the governor's clock. */
internal fun glassClockNanos(): Long = glassClockOrigin.elapsedNow().inWholeNanoseconds

/**
 * Calls [onFrame] for each rendered frame, with whether it missed its deadline, how long it took and how long ago it
 * finished (nanoseconds), for as long as [enabled] and this stays in the composition. Platforms that cannot tell
 * never call it.
 */
@Composable
internal expect fun GlassFrameMisses(enabled: Boolean, onFrame: (missed: Boolean, duration: Long, age: Long) -> Unit)

/** The factor a theme's glass draws its render scale by ([LiquidGlassState.drawScale]): 1 unless frames are being missed. */
@Stable
internal class GlassAdaptiveScale {
    var factor by mutableFloatStateOf(1f)
}

/** The scale [LiquidGlassTheme] adapts, kept at 1 while not [enabled]. A change only draws the glass again. */
@OptIn(LiquidGlassDiagnosticApi::class)
@Composable
internal fun rememberGlassAdaptiveScale(enabled: Boolean): GlassAdaptiveScale {
    // A new enabled period starts from full scale: history from before adaptation was turned off says nothing now.
    val scale = remember(enabled) { GlassAdaptiveScale() }
    val governor = remember(enabled) { GlassQualityGovernor() }
    var busy by remember(enabled) { mutableStateOf(false) }
    fun publish() {
        if (scale.factor == governor.factor) return
        scale.factor = governor.factor
        LiquidGlassDiagnostics.adaptiveQualityListener?.invoke(governor.factor)
    }
    GlassFrameMisses(enabled) { missed, duration, age ->
        if (governor.onFrame(glassClockNanos() - age, missed, duration)) {
            publish()
            busy = governor.busy
        }
    }
    LaunchedEffect(governor, busy) {
        // Polls while a step is pending or the scale is lowered: a delay requests no frame, so an idle screen stays idle.
        while (enabled && governor.busy) {
            delay(if (governor.waitsForRest) 100 else 500)
            val now = glassClockNanos()
            governor.recover(now)
            if (!GlassHeldPresses.any) governor.apply(now)
            // After the step, so that a rest draws the glass once for both.
            governor.sharpen(now)
            publish()
        }
        busy = false
    }
    return scale
}
