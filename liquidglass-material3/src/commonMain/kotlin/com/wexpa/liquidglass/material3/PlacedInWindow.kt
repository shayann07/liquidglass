package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round

/**
 * Fills the overlay and puts [content] where [place] says, kept inside the window. It does so in the pass that measures
 * it: a place that waits for the measured size comes a frame late, and the piece shows in the window's corner first.
 *
 * [place] gets the overlay's corner in the root, the window's size and the content's. It answers from the left in both
 * layout directions, or null while it cannot tell; the content is not shown then. Where there is room, [margin] stays free at every edge.
 * [placing] is told where the content will be in the window, just before it is put there.
 */
@Composable
internal fun PlacedInWindow(place: (origin: IntOffset, window: IntSize, size: IntSize) -> IntOffset?, margin: Dp = 0.dp,
                            placing: (at: IntOffset, size: IntSize) -> Unit = { _, _ -> }, content: @Composable () -> Unit) =
    Layout(content, Modifier.fillMaxSize()) { measurables, constraints ->
        val pieces = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val window = IntSize(
            if (constraints.hasBoundedWidth) constraints.maxWidth else pieces.maxOfOrNull { it.width } ?: 0,
            if (constraints.hasBoundedHeight) constraints.maxHeight else pieces.maxOfOrNull { it.height } ?: 0,
        )
        layout(window.width, window.height) {
            val origin = coordinates?.positionInRoot()?.round() ?: IntOffset.Zero
            // Too large for the margin on both sides, it is in the middle of what is left.
            fun Int.within(room: Int): Int { val free = minOf(margin.roundToPx(), room / 2); return coerceIn(free, room - free) }
            for (piece in pieces) {
                val at = place(origin, window, IntSize(piece.width, piece.height)) ?: continue
                val own = IntOffset(at.x.within(maxOf(0, window.width - piece.width)), at.y.within(maxOf(0, window.height - piece.height)))
                placing(own, IntSize(piece.width, piece.height))
                piece.place(own)
            }
        }
    }
