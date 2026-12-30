package com.wexpa.liquidglass.material3

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A panel whose content gets another height grows or shrinks to it instead of jumping there. The content is laid out at its new height at
 * once, from the panel's top; what does not fit yet is cut by [shape]. Content that animates its own height is followed as it is.
 */
internal fun Modifier.heightWithoutJumps(shape: Shape): Modifier = this then SteadyHeight(shape)

private data class SteadyHeight(val shape: Shape) : ModifierNodeElement<SteadyHeightNode>() {
    override fun create() = SteadyHeightNode(shape)
    override fun update(node: SteadyHeightNode) { node.shape = shape; node.invalidateDraw() }
}

private class SteadyHeightNode(var shape: Shape) : Modifier.Node(), LayoutModifierNode, DrawModifierNode {
    private var content = -1
    private var given: Constraints? = null
    /** What the panel is taller than its content, negative while it is still shorter. */
    private var ahead = 0f
    private var speed = 0f
    private var running: Job? = null
    /** Runs while the content's height changed within the last frames: its next change may belong to an animation of its own. */
    private var changing: Job? = null
    /** The content's last step in such an animation, and how many frames ago it was. */
    private var step = 0f
    private var since = 0
    private val outline = Path()

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        val before = content
        val room = given
        content = placeable.height
        given = constraints
        // Another window, or a keyboard: the panel is where it has to be at once.
        if (room != null && room != constraints) { running?.cancel(); ahead = 0f; speed = 0f }
        else if (before > 0 && content != before) {
            val by = (content - before).toFloat()
            // An animation's next step is about as long as its last; what goes beyond that (a line that wraps meanwhile) is a jump like any other.
            // On a page that draws 20 times a second its first two are a hundred dp each: a long first step counts whole in the very next frame, where hardly
            // anything but an animation changes the height again, and as [FirstStep] after that. What is not followed is smoothed anew in every frame, in
            // which the panel stands still.
            val active = changing?.isActive == true
            val last = if (since <= 1) abs(step) else minOf(abs(step), FirstStep.toPx())
            val followed = if (active) (last * 1.5f + StepRoom.toPx()).let { by.coerceIn(-it, it) } else 0f
            step = if (active) followed else by
            if (followed != by) { ahead -= by - followed; settle() }
            changing?.cancel()
            since = 0
            changing = coroutineScope.launch { repeat(3) { withFrameNanos { since++ } } }
        }
        return layout(placeable.width, (content + ahead).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)) { placeable.place(0, 0) }
    }

    private fun settle() {
        running?.cancel()
        running = coroutineScope.launch {
            animate(ahead, 0f, speed, SteadySpec(PanelHeightSpring)) { value, velocity -> ahead = value; speed = velocity; invalidateMeasurement() }
            speed = 0f
        }
    }

    override fun ContentDrawScope.draw() {
        if (ahead > -.5f) { drawContent(); return }
        outline.rewind()
        outline.addOutline(shape.createOutline(size, layoutDirection, this))
        clipPath(outline) { this@draw.drawContent() }
    }
}

/** What a step of the content's own animation may be longer than half as long again as the one before, and the longest it may have been a frame or two ago. */
private val StepRoom = 8.dp
private val FirstStep = 16.dp

/** A panel's change of height (authored: no overshoot, there in about a third of a second as the sheet's own rise). */
internal val PanelHeightSpring = spring(dampingRatio = 1f, stiffness = 380f, visibilityThreshold = .5f)

/**
 * A sheet's drag, up and down. A sheet that is all the way up leaves an upward drag to what is under the finger, so that a glass button on it
 * follows the finger as it does on a page; the sheet takes the finger once it is below where it went down.
 */
internal suspend fun PointerInputScope.sheetDrags(isUp: () -> Boolean, onDrag: (Float) -> Unit, onStop: (velocity: Float) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val slop = viewConfiguration.touchSlop
    val tracker = VelocityTracker()
    tracker.addPosition(down.uptimeMillis, Offset.Zero)
    var travel = 0f
    var taken = false
    try {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (change.isConsumed) break
            val step = change.positionChange().y
            travel += step
            // The sheet moves under the finger, so the finger's speed is its travel's.
            tracker.addPosition(change.uptimeMillis, Offset(0f, travel))
            if (!change.pressed) break
            if (taken) onDrag(step)
            else if (travel > slop || travel < -slop && !isUp()) { taken = true; onDrag(travel - if (travel > 0f) slop else -slop) }
            if (taken) change.consume()
        }
    } finally {
        if (taken) onStop(tracker.calculateVelocity().y)
    }
}
