package com.wexpa.liquidglass

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.channels.Channel

internal class GlassFollowGoal(val target: Float, val spec: FiniteAnimationSpec<Float>)

/** The way from [value] to [goal], one frame at a time. */
internal class GlassFollowing(var value: Float, private var goal: GlassFollowGoal) {
    private val clock = GlassFrameClock()
    private var from = value
    private var fromVelocity = 0f
    private var velocity = 0f
    private var start = -1L
    private var last = -1L

    /** The frame timed [now], with the newest goal if there is one. False once the goal is reached. */
    fun frame(now: Long, next: GlassFollowGoal?, scale: Float): Boolean {
        val time = clock.at(now)
        if (next != null && next.target != goal.target) {
            goal = next
            from = value
            fromVelocity = velocity
            start = last
        }
        if (start < 0L) start = time
        last = time
        val spring = goal.spec.vectorize(Float.VectorConverter)
        val a = AnimationVector1D(from)
        val b = AnimationVector1D(goal.target)
        val v = AnimationVector1D(fromVelocity)
        val play = if (scale <= 0f) Long.MAX_VALUE else ((time - start) / scale.toDouble()).toLong()
        if (play >= spring.getDurationNanos(a, b, v)) {
            value = goal.target
            return false
        }
        value = spring.getValueFromNanos(play, a, b, v).value
        velocity = spring.getVelocityFromNanos(play, a, b, v).value
        return true
    }
}

/**
 * `animateFloatAsState` for a target that moves by itself, such as a finger. Compose starts a new animation for each new target,
 * and an animation stands still in its first frame, so with a new target in every frame its value never leaves its place. Here a
 * new target takes over the running value, velocity and clock. From rest both give the same curve.
 */
@Composable
internal fun glassFollowAsState(target: Float, spec: FiniteAnimationSpec<Float>): State<Float> {
    val value = remember { mutableFloatStateOf(target) }
    val goals = remember { Channel<GlassFollowGoal>(Channel.CONFLATED) }
    SideEffect { goals.trySend(GlassFollowGoal(target, spec)) }
    LaunchedEffect(goals) {
        for (first in goals) {
            if (first.target == value.floatValue) continue
            val way = GlassFollowing(value.floatValue, first)
            var running = true
            while (running) withFrameNanos { now ->
                running = way.frame(now, goals.tryReceive().getOrNull(), coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f)
                value.floatValue = way.value
            }
        }
    }
    return value
}
