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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The share of its resolution that a tab bar's lens, and a sheet's glass, is drawn at while it travels; 1 is all of it. A phone's browser spends most of a
 * drag's frame on the lens. Android has its adaptive render scale for that, and a desktop's graphics card does not need it.
 */
internal expect val glassLensMotionShare: Float

/** What is in use; replaced in tests. */
internal var glassLensShareInMotion = glassLensMotionShare

/** How long the lens has to stay in its place before it is sharp again. Authored. */
internal const val GlassLensRestMillis = 100L

/** Read while drawing only: a change draws the lens again and composes nothing. */
@Stable
internal class GlassLensMotion { var scale by mutableFloatStateOf(1f) }

/** Follows [place], the lens's place in whole pixels. The ink in the lens keeps its resolution throughout. */
@Composable
internal fun rememberGlassLensMotion(place: Int): GlassLensMotion {
    val motion = remember { GlassLensMotion() }
    val now by rememberUpdatedState(place)
    val share = glassLensShareInMotion
    val keeps = glassPiecesKept
    if (share < 1f || keeps) LaunchedEffect(motion, share, keeps) { glassTravels(keeps, { now }) { motion.scale = if (it) share else 1f } }
    return motion
}

/**
 * Tells [moving] when [place] begins to change and when it has stayed the same for [GlassLensRestMillis]. Where that [keeps] glass, what does
 * not change meanwhile is drawn from kept pictures ([glassPiecesStand]).
 */
internal suspend fun glassTravels(keeps: Boolean, place: () -> Any?, moving: (Boolean) -> Unit) = coroutineScope {
    // Counted once however often its place changes under way.
    var counted = false
    fun travels(yes: Boolean) {
        moving(yes)
        if (keeps && yes != counted) { counted = yes; GlassTravel.lenses += if (yes) 1 else -1; if (GlassTravel.lenses == 0) renewKeptGlass(0L) }
    }
    if (keeps) launch { while (true) { snapshotFlow { GlassTravel.lenses }.first { it > 0 }; withFrameMillis { renewKeptGlass(it) } } }
    try {
        snapshotFlow(place).drop(1).collectLatest {
            travels(true)
            awaitGlassFrames(GlassLensRestMillis * 1_000_000L)
            travels(false)
        }
    } finally { travels(false) }
}
