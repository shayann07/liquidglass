package com.wexpa.liquidglass

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * On the web, one picture of a layer for all that draw it. Skiko works a layer's effect out again wherever and whenever the layer is drawn,
 * with all the render targets that takes; Android's renderer keeps it by itself. The picture stays from frame to frame, for as long as
 * nothing in the layer changes, however deep.
 *
 * The desktop draws the layer itself. Only tests turn this on there, and then the picture is made anew in every frame.
 */
internal expect class GlassOnce() {
    /**
     * Records the picture of [of], as far as [size] reaches from its corner, into [into], which is then drawn in the place of [of].
     * A change in [follows], [of] itself or a layer in it, is seen in the next frame. [ages]: it is made anew every [GlassKeptMillis] while
     * glass travels, and what lies [onPanel], on glass over the page, while a lens on such glass does. Null [follows]: whoever records it says when it has changed. The button beside a pressed bar follows the page only: the bar's edge in its rim moves a pixel or two in that time.
     */
    fun record(into: GraphicsLayer, of: GraphicsLayer, size: IntSize, follows: GraphicsLayer?, ages: Boolean = false, onPanel: Boolean = false)

    /** How often it was recorded or renewed. */
    val times: Int
}

/** Whether [GlassOnce] does more here than draw the layer. */
internal expect val glassDrawsOnce: Boolean

/**
 * Whether the renderer keeps what a layer's effect came to for the last area it was drawn in only. Android's does (HWUI,
 * `RenderNode::updateSnapshotIfRequired`): a bar on the screen and again under a lens, each with a clip of its own, had its shader run anew for
 * every one of them, in every frame. There [GlassOnce] records into a layer that is kept as pixels, and all draw that.
 */
internal expect val glassEffectsKeepOneArea: Boolean

/** A frame begins here. Drawn on the screen before any glass. */
internal expect fun DrawScope.beginGlassFrame()

/** Whether the page and the glass at rest on it are drawn from one picture each while a tab bar's lens travels. */
internal expect val glassKeepsPieces: Boolean

/** What is in use; replaced in tests. */
internal var glassPiecesKept = glassKeepsPieces

/** The longest that a kept picture stands while a lens travels, whether anything in it is known to have changed or not. */
internal const val GlassKeptMillis = 100L

/**
 * The same while only sheets travel. Nothing on the page leans towards a sheet, and what is known to change reaches a kept picture at once. Made anew every
 * tenth of a second, the bar and the buttons under a sheet cost an iPhone more than the sheet itself. A sheet takes 0.7 s to come in: longer than that.
 */
internal const val GlassPanelKeptMillis = 1000L

/** The same for what lies on a sheet that hardly moves, as at the end of its way. */
internal const val GlassRiderKeptMillis = 500L

/** What lies on a sheet that has moved by more than this shows the sheet's glass as it was at most [GlassKeptMillis] ago: over another part of the page. */
internal val GlassRiderMoves = 8.dp

/** Makes those kept pictures anew that would otherwise get older than [GlassKeptMillis], one a frame where that is enough; forgets them when no lens travels. */
internal expect fun renewKeptGlass(frameMillis: Long)

/** The lenses, and the sheets, under way. */
internal object GlassTravel {
    var lenses = 0
        set(value) { field = value; any = value > 0 }
    /**
     * Whether there are [lenses]. Read while drawing: their number is not, or one more or one less had the page and all the glass on it recorded and worked out
     * again, in the middle of a movement.
     */
    var any by mutableStateOf(false)
        private set
    /** How many of [lenses] are sheets and other panels over the page. */
    var panels = 0
    /** How many of [lenses] lie on such a panel, as a segmented control's on a sheet. Nothing on the page leans towards those either. */
    var onPanels = 0
    /** How many touches there have been, for a panel to know that something is about to happen on it. */
    var touches by mutableIntStateOf(0)
    /** How often a finger that is on no glass has moved, for the theme to know that what lies under the glass may be under way ([GlassAdaptiveScale]). */
    var pageDrags = 0
    /** How many pieces of glass lie in an open sheet, menu or dialog, at rest or not: with one open a finger moves nothing on the page. */
    var open = 0
    /** When one of them came last, on [glassClockNanos]. */
    var openedAt = Long.MIN_VALUE / 2
}

/**
 * Whose turn it is to be made anew. A frame that renews one piece keeps its time and one that renews two may not, so a piece that can wait
 * does while another is renewed, and the one that has waited goes first.
 */
internal object GlassTurn {
    private var taken = false
    private var waiting: Any? = null
    /** Whether [waiting] has asked in this frame. */
    private var asked = false

    /** The time of this frame, in milliseconds. */
    var millis = 0L
        private set

    /** How many frames there have been. */
    var frame = 0
        private set

    /** A piece that did not ask again in the last frame waits no longer: it is gone, or stands as it is. */
    fun begin(taken: Boolean, millis: Long = 0L) { this.millis = millis; frame++; this.taken = taken; if (!asked) waiting = null; asked = false }
    fun none() { taken = false; waiting = null; asked = false }

    /** Whether [piece], which would like to be made anew or [must] be, is to be now. */
    fun of(piece: Any, must: Boolean): Boolean {
        if (!must && (taken || waiting != null && waiting !== piece)) {
            if (waiting == null) waiting = piece
            if (waiting === piece) asked = true
            return false
        }
        taken = true
        if (waiting === piece) waiting = null
        return true
    }
}

/** Whether pieces are drawn from kept pictures now. At rest nothing is: a picture is a rounding away from what it is of. */
internal val glassPiecesStand: Boolean get() = glassPiecesKept && GlassTravel.any

/**
 * How many of the kept pictures to make anew in this frame, the oldest first, so that none passes [GlassKeptMillis] and they are spread
 * evenly over the frames there are until then. [ages] fall, in milliseconds, and a frame takes [step]. Where there is time for it, every other
 * frame is left to the pieces whose neck moves ([GlassTurn]): the last one here was made anew [since] milliseconds ago.
 */
internal fun keptGlassDue(ages: List<Long>, step: Long, since: Long = 0L): Int {
    val inTime = (GlassKeptMillis / step).toInt().coerceAtLeast(1)
    val aFrame = (ages.size + inTime - 1) / inTime
    // The one in place i has to be made anew within so many frames, and the ones before it as well.
    val must = ages.indices.maxOfOrNull { i -> i + 1 - aFrame * ((GlassKeptMillis - ages[i]) / step).toInt() }?.coerceIn(0, ages.size) ?: 0
    if (must > 0 || since * 2 < step * 3) return must
    val old = ages.count { it >= 2 * step }
    return if ((0 until old).any { ages[it] + (2 * it + 1) * step >= GlassKeptMillis }) 1 else 0
}

/**
 * Records [block] in [into]. On the web by way of [whole] and [once]: what glass looks through is drawn for every blur of every piece that
 * looks through it, and all the glass in it would be worked out again each time. Skia takes a picture once for every scale it is drawn at. A quarter of
 * a picture whose sides are no multiple of four is rounded up, and within another picture once more: that was two takes for one scale.
 */
internal fun DrawScope.recordOnce(into: GraphicsLayer, whole: GraphicsLayer, once: GlassOnce, size: IntSize, block: DrawScope.() -> Unit) {
    if (!glassDrawsOnce) return into.record(size = size, block = block)
    val even = IntSize((size.width + 3) / 4 * 4, (size.height + 3) / 4 * 4)
    whole.record(size = even, block = block)
    once.record(into, whole, even, follows = whole)
}
