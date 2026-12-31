package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor

/** A top bar lying over the content with no ground of its own, as iOS 26's: where it is in the theme's root, and its appearance. */
@Stable
internal class GlassTopBar {
    var bounds by mutableStateOf(Rect.Zero)
    var dark by mutableStateOf(false)
}

/**
 * The top bars of one theme, and so of one `Scaffold`. Only glass inside that theme passes under them: a drawer or a panel laid over the
 * whole `Scaffold` is over its bar too. Glass in a theme inside this one passes under them as well, through [outer].
 */
@Stable
internal class GlassTopBars(val outer: GlassTopBars?) {
    val own = mutableStateListOf<GlassTopBar>()

    /** When the theme was composed, on the count of [GlassLayer.order]: where all that is in it lies among what is around it. */
    var order = 0

    val isEmpty: Boolean get() = own.isEmpty() && outer?.isEmpty != false

    inline fun forEach(block: (GlassTopBar) -> Unit) {
        var bars: GlassTopBars? = this
        while (bars != null) {
            for (i in bars.own.indices) block(bars.own[i])
            bars = bars.outer
        }
    }
}

internal val LocalGlassTopBars = staticCompositionLocalOf<GlassTopBars?> { null }

/**
 * Measured, iOS 27.4 (iPhone 13, a Settings list scrolled under its bar): what is left of the content under the bar, and the blur's sigma at
 * the height of the bar's title. It steps down at the bar's lower edge. iOS blurs less at the edge (1.3 to 1.7 pt) and more above the title
 * (6.7 and 4.7 pt); one strength here, the title's, since a blur that grows needs a second blurred copy of every card under the bar.
 */
private const val KeptDark = .25f
private const val KeptLight = .17f
private val SigmaDark = 4.7.dp
private val SigmaLight = 4.dp

/** Authored, where nothing can be blurred (Android before 12): the height at the bar's lower edge over which what passes under it dissolves. */
private val DissolveDp = 16.dp

/** How far outside its bounds the glass may draw its shadow and rim. */
private val ShadowRoomDp = 64.dp

/**
 * The scroll edge of a [GlassTopBar] for the page's glass. The overlay draws that glass after the whole page, so it would lie over the
 * bar's title, which is on the page or on it: within the bar's rectangle it is drawn blurred and faint, as iOS 27 leaves content under a bar.
 * Below the bar, and all of it at rest, the glass is drawn as it is. For a node placed at the root's origin; [at] is where its glass is.
 */
@Composable
internal fun Modifier.dissolvesUnderTopBars(region: GlassRegion, topBars: GlassTopBars?, at: () -> Rect): Modifier {
    if (topBars == null || topBars.isEmpty) return this
    val sharp = rememberGraphicsLayer()
    val soft = rememberGraphicsLayer()
    return drawWithContent {
        var bars: ArrayList<GlassTopBar>? = null
        val glass = at()
        topBars.forEach { bar ->
            // Glass wholly above a bar that is lower on the screen has not passed under it.
            if (glass.overlaps(bar.bounds.deflate(.5f))) (bars ?: ArrayList<GlassTopBar>(1).also { bars = it }) += bar
        }
        val under = bars
        if (under == null) { drawContent(); return@drawWithContent }
        // Root coordinates, with room for the shadow and rim the glass draws outside its bounds.
        val width = region.root?.size?.width?.toFloat() ?: size.width
        val bottom = maxOf(under.maxOf { it.bounds.bottom }, glass.bottom + ShadowRoomDp.toPx())
        if (LiquidGlassSupport.hasBackdropBlur) blurredUnder(under, glass, Rect(0f, 0f, width, bottom), sharp, soft)
        else fadedUnder(under, Rect(0f, 0f, width, bottom))
    }
}

/** The glass outside the [bars] as it is, and within each the same picture of it, blurred and at the strength left there. */
private fun ContentDrawScope.blurredUnder(bars: List<GlassTopBar>, glass: Rect, drawn: Rect, sharp: GraphicsLayer, soft: GraphicsLayer) {
    // Recorded once: the glass is made once, and the second drawing is of this recording.
    sharp.record(IntSize(ceil(drawn.width).toInt(), ceil(drawn.bottom).toInt())) { this@blurredUnder.drawContent() }
    outside(bars, 0) { drawLayer(sharp) }
    val room = ShadowRoomDp.toPx()
    for (bar in bars) {
        val sigma = (if (bar.dark) SigmaDark else SigmaLight).toPx()
        val band = bar.bounds.intersect(glass.inflate(room))
        // Room beside the band for what the blur brings into it, from below the edge too.
        val from = band.inflate(sigma * 3f)
        val left = floor(from.left)
        val top = floor(from.top)
        val radius = composeBlurRadius(sigma)
        soft.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
        soft.alpha = if (bar.dark) KeptDark else KeptLight
        soft.record(IntSize(ceil(from.right - left).toInt(), ceil(from.bottom - top).toInt())) { translate(-left, -top) { drawLayer(sharp) } }
        clipRect(band.left, band.top, band.right, band.bottom) { translate(left, top) { drawLayer(soft) } }
    }
}

/** [block] everywhere but within [bars]. */
private fun DrawScope.outside(bars: List<GlassTopBar>, from: Int, block: DrawScope.() -> Unit) {
    if (from == bars.size) return block()
    val bar = bars[from].bounds
    clipRect(bar.left, bar.top, bar.right, bar.bottom, ClipOp.Difference) { outside(bars, from + 1, block) }
}

/** Without blur: within a bar the glass dissolves into the page, gone [DissolveDp] above the bar's lower edge. */
private fun ContentDrawScope.fadedUnder(bars: List<GlassTopBar>, drawn: Rect) = drawIntoCanvas { canvas ->
    canvas.saveLayer(drawn, Paint())
    drawContent()
    // Only what is within a bar's rectangle is multiplied: elsewhere the glass stays as it is drawn.
    for (bar in bars) {
        val at = bar.bounds
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = at.bottom - DissolveDp.toPx(), endY = at.bottom),
            topLeft = at.topLeft, size = at.size, blendMode = BlendMode.DstIn)
    }
    canvas.restore()
}
