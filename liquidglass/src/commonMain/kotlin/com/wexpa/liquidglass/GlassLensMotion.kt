package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * The share of its resolution that a tab bar's lens, or a sheet's glass, is drawn at while it travels; 1 is all of it. A phone's browser spends most of a
 * drag's frame on the lens and most of an opening's on the sheet. Android has its adaptive render scale for that, and a desktop's graphics card does not need it.
 */
internal expect val glassLensMotionShare: Float

/** What is in use; replaced in tests. */
internal var glassLensShareInMotion = glassLensMotionShare

/**
 * The share of its resolution a sheet on its way is drawn with: the lens's, but never less than 1.5 px to a dp, under which its thin rim
 * goes visibly soft (21 to 26 of 255 at 1 px to a dp, over five by five pixels). So half on a phone of three, and all of it on a screen of one. Authored.
 */
internal fun glassSheetShareInMotion(density: Float): Float = max(glassLensShareInMotion, 1.5f / density).coerceAtMost(1f)

/** How long the lens has to stay in its place before it is sharp again. Authored. */
internal const val GlassLensRestMillis = 100L

/**
 * How long a panel over the page counts as under way from when it is touched. What a tap on it sets off begins within that time, and by then the page under it is put
 * aside as a picture: done at the first step of the movement, that was several slow frames in the middle of it on an iPhone 13. Authored.
 */
internal const val GlassPanelTouchedMillis = 300L

/** Counts each touch that begins here in [GlassTravel.touches], and takes none of them from anything, here or beside this. */
internal fun Modifier.countsTouches(): Modifier = this then GlassTouchCount

private data object GlassTouchCount : ModifierNodeElement<GlassTouchCountNode>() {
    override fun create() = GlassTouchCountNode()
    override fun update(node: GlassTouchCountNode) = Unit
}

private class GlassTouchCountNode : Modifier.Node(), PointerInputModifierNode, CompositionLocalConsumerModifierNode {
    private var from = Offset.Unspecified

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Initial && pointerEvent.type == PointerEventType.Press) GlassTravel.touches++
        if (pass != PointerEventPass.Final) return
        val finger = pointerEvent.changes.firstOrNull() ?: return
        // A finger that moves and is on no glass scrolls the page, or may.
        if (!finger.pressed) from = Offset.Unspecified
        else if (pointerEvent.type == PointerEventType.Press || !from.isSpecified) from = finger.position
        else if (!GlassHeldPresses.any && GlassTravel.open == 0 && (finger.position - from).getDistance() > currentValueOf(LocalViewConfiguration).touchSlop) {
            GlassTravel.pageDrags++
            from = finger.position
        }
    }
    override fun onCancelPointerInput() { from = Offset.Unspecified }
    override fun sharePointerInputWithSiblings() = true
}

/** How long a panel over the page counts as under way from when it is there: sheets slide in, menus and dialogs grow. Authored. */
internal const val GlassPanelOpensMillis = 500L

/** Read while drawing only: a change draws the lens again and composes nothing. */
@Stable
internal class GlassLensMotion { var scale by mutableFloatStateOf(1f) }

/** Follows [place], the lens's place in whole pixels. The ink in the lens keeps its resolution throughout. [onPanel]: it lies on glass over the page. */
@Composable
internal fun rememberGlassLensMotion(place: Int, onPanel: Boolean = false): GlassLensMotion {
    val motion = remember { GlassLensMotion() }
    val now by rememberUpdatedState(place)
    val share = glassLensShareInMotion
    val keeps = glassPiecesKept
    if (share < 1f || keeps) LaunchedEffect(motion, share, keeps, onPanel) { glassTravels(keeps, { now }, onPanel = onPanel) { motion.scale = if (it) share else 1f } }
    return motion
}

/**
 * Tells [moving] when [place] begins to change and when it has stayed the same for [GlassLensRestMillis]. Where that [keeps] glass, what does
 * not change meanwhile is drawn from kept pictures ([glassPiecesStand]). A [panel] over the page counts from when it is there, before it is first drawn,
 * and for [GlassPanelTouchedMillis] from each of its [touches].
 */
internal suspend fun glassTravels(keeps: Boolean, place: () -> Any?, panel: Boolean = false, onPanel: Boolean = false, touches: () -> Int = { 0 },
                                   moving: (Boolean) -> Unit) = coroutineScope {
    // Counted once however often its place changes under way.
    var counted = false
    var travels = panel
    var touched = false
    fun count() {
        val yes = travels || touched
        if (!keeps || yes == counted) return
        counted = yes
        val by = if (yes) 1 else -1
        if (panel) GlassTravel.panels += by else if (onPanel) GlassTravel.onPanels += by
        GlassTravel.lenses += by
        if (GlassTravel.lenses == 0) renewKeptGlass(0L)
    }
    fun travels(yes: Boolean) { moving(yes); travels = yes; count() }
    if (panel) GlassTravel.open++
    count()
    if (keeps && panel) launch {
        snapshotFlow(touches).drop(1).collectLatest {
            touched = true; count()
            awaitGlassFrames(GlassPanelTouchedMillis * 1_000_000L)
            touched = false; count()
        }
    }
    if (keeps) launch { while (true) { snapshotFlow { GlassTravel.any }.first { it }; withFrameMillis { renewKeptGlass(it) } } }
    try {
        snapshotFlow(place).drop(if (panel) 0 else 1).withIndex().collectLatest { (i, _) ->
            // The first place is where it is, not where it goes.
            val opens = panel && i == 0
            if (!opens) travels(true)
            awaitGlassFrames((if (opens) GlassPanelOpensMillis else GlassLensRestMillis) * 1_000_000L)
            travels(false)
        }
    } finally { touched = false; travels(false); if (panel) GlassTravel.open-- }
}
