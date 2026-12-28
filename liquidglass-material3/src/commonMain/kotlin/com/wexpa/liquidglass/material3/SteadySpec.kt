package com.wexpa.liquidglass.material3

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorizedAnimationSpec

/**
 * [base], which stays where it is in a frame that is timed before the animation began (the library's `GlassFrameClock` says when that happens). A spring of Compose's is
 * infinite there: the glass left the screen, and what rounds or measures it stopped the app.
 */
internal class SteadySpec<T>(private val base: AnimationSpec<T>) : AnimationSpec<T> {
    override fun <V : AnimationVector> vectorize(converter: TwoWayConverter<T, V>): VectorizedAnimationSpec<V> {
        val spec = base.vectorize(converter)
        return object : VectorizedAnimationSpec<V> {
            private var last = 0L
            private fun steady(play: Long): Long { if (play >= 0L) last = play; return last }
            override val isInfinite get() = spec.isInfinite
            override fun getDurationNanos(initialValue: V, targetValue: V, initialVelocity: V) = spec.getDurationNanos(initialValue, targetValue, initialVelocity)
            override fun getValueFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V) =
                spec.getValueFromNanos(steady(playTimeNanos), initialValue, targetValue, initialVelocity)
            override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V) =
                spec.getVelocityFromNanos(steady(playTimeNanos), initialValue, targetValue, initialVelocity)
            // Asked for before the animation runs, at its end: not a frame of it.
            override fun getEndVelocity(initialValue: V, targetValue: V, initialVelocity: V) = spec.getEndVelocity(initialValue, targetValue, initialVelocity)
        }
    }

    override fun equals(other: Any?) = other is SteadySpec<*> && other.base == base
    override fun hashCode() = base.hashCode()
}
