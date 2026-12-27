package com.wexpa.liquidglass.material3

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A tab's label, which grows with the system's text size only as far as its tab has room and is never drawn smaller than at
 * the normal size. iOS keeps its tab titles at one size and shows a held tab enlarged; the glass bar does that too.
 */
@Composable
internal fun TabLabel(label: @Composable () -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    if (fontScale <= 1f) return label()
    Layout(label) { measurables, constraints ->
        val room = constraints.copy(minWidth = 0, minHeight = 0)
        val wide = measurables.maxOfOrNull { it.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
        val high = measurables.maxOfOrNull { it.maxIntrinsicHeight(wide) } ?: 0
        val fit = min(if (room.hasBoundedWidth && wide > 0) room.maxWidth.toFloat() / wide else 1f,
            if (room.hasBoundedHeight && high > 0) room.maxHeight.toFloat() / high else 1f)
        val scale = fit.coerceIn(1f / fontScale, 1f)
        fun grown(side: Int) = if (side == Constraints.Infinity) side else (side / scale).roundToInt()
        val placeables = measurables.map { it.measure(Constraints(maxWidth = grown(room.maxWidth), maxHeight = grown(room.maxHeight))) }
        val width = ((placeables.maxOfOrNull { it.width } ?: 0) * scale).roundToInt()
        val height = ((placeables.maxOfOrNull { it.height } ?: 0) * scale).roundToInt()
        layout(constraints.constrainWidth(width), constraints.constrainHeight(height)) {
            placeables.forEach {
                if (scale == 1f) it.place(0, 0)
                else it.placeWithLayer(0, 0) { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) }
            }
        }
    }
}
