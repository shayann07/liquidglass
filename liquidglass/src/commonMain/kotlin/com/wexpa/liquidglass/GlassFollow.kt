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

private class GlassFollowGoal(val target: Float, val spec: FiniteAnimationSpec<Float>)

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
            var goal = first
            var from = value.floatValue
            var fromVelocity = 0f
            var velocity = 0f
            var startNanos = -1L
            var lastNanos = -1L
            var running = true
            while (running) withFrameNanos { now ->
                val next = goals.tryReceive().getOrNull()
                if (next != null && next.target != goal.target) {
                    goal = next
                    from = value.floatValue
                    fromVelocity = velocity
                    startNanos = lastNanos
                }
                if (startNanos < 0L) startNanos = now
                lastNanos = now
                val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
                val spring = goal.spec.vectorize(Float.VectorConverter)
                val a = AnimationVector1D(from)
                val b = AnimationVector1D(goal.target)
                val v = AnimationVector1D(fromVelocity)
                val play = if (scale <= 0f) Long.MAX_VALUE else ((now - startNanos) / scale.toDouble()).toLong()
                if (play >= spring.getDurationNanos(a, b, v)) {
                    value.floatValue = goal.target
                    running = false
                } else {
                    value.floatValue = spring.getValueFromNanos(play, a, b, v).value
                    velocity = spring.getVelocityFromNanos(play, a, b, v).value
                }
            }
        }
    }
    return value
}
