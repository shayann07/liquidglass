package com.wexpa.liquidglass

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.dp

/** A top bar lying over the content with no ground of its own, as iOS 26's: where it is in the theme's root. */
@Stable
internal class GlassTopBar {
    var bounds by mutableStateOf(Rect.Zero)
}

/** Authored: the height at the bar's lower edge over which what passes under it dissolves. The title of every bar is above it. */
private val DissolveDp = 16.dp

/** How far below its bounds the glass may draw, for the layer it is dissolved in. */
private val ShadowRoomDp = 64.dp

/**
 * The scroll edge of a [GlassTopBar] for the page's glass. The overlay draws that glass after the whole page, so it would lie over the
 * bar's title, which is on the page or on it: under the bar it dissolves into the page instead, gone [DissolveDp] above the bar's lower
 * edge. Glass that is not under a bar, as all of it is at rest, is drawn as it is. For a node placed at the root's origin; [at] is where
 * its glass is.
 */
internal fun Modifier.dissolvesUnderTopBars(region: GlassRegion, at: () -> Rect): Modifier = drawWithContent {
    var bars: ArrayList<Rect>? = null
    var bottom = 0f
    var end = 0f
    if (region.topBars.isNotEmpty()) {
        val glass = at()
        for (i in region.topBars.indices) {
            val bar = region.topBars[i].bounds
            // Glass wholly above a bar that is lower on the screen has not passed under it.
            if (!glass.overlaps(bar.deflate(.5f))) continue
            (bars ?: ArrayList<Rect>(1).also { bars = it }) += bar
            bottom = maxOf(bottom, bar.bottom)
        }
        end = glass.bottom
    }
    val under = bars
    if (under == null) { drawContent(); return@drawWithContent }
    // Root coordinates, with room for the shadow and rim the glass draws outside its bounds.
    val width = region.root?.size?.width?.toFloat() ?: size.width
    val drawn = Rect(0f, 0f, width, maxOf(bottom, end + ShadowRoomDp.toPx()))
    drawIntoCanvas { canvas ->
        canvas.saveLayer(drawn, Paint())
        drawContent()
        // Only what is within a bar's rectangle is multiplied: elsewhere the glass stays as it is drawn.
        for (bar in under) {
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = bar.bottom - DissolveDp.toPx(), endY = bar.bottom),
                topLeft = bar.topLeft, size = bar.size, blendMode = BlendMode.DstIn)
        }
        canvas.restore()
    }
}
