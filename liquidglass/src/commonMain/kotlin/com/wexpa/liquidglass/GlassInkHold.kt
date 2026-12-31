package com.wexpa.liquidglass

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import kotlinx.coroutines.flow.first

/*
 * A new screen's page can be read only once it was drawn, so the colour of the text on its glass is known a few frames late.
 * Until then that content is drawn unseen, so that no wrong colour is shown. It is only drawn so: it is laid out, takes touches
 * and is told to screen readers from the first frame. Once, for the first glass of a theme. Every number here is authored.
 */

/**
 * The longest wait for the first reading: this many frames after the first, or this long, whichever comes first. Where frames are this far apart, the
 * content is there with the next one and nothing is faded: a slow device or a tab in the background waits no longer.
 */
private const val HoldFrames = 5
private const val HoldNanos = 100_000_000L
private const val FadeNanos = 100_000_000L
/** The ink's own change of side has ended by then ([GlassMotion.Ink]). */
private const val SettledNanos = 200_000_000L

internal class GlassInkHold {
    private enum class Phase { Waiting, Answered, Late, Done }

    private var phase by mutableStateOf(Phase.Waiting)
    /** Whether any text has asked: the wait is counted from then. */
    var asked by mutableStateOf(false)
        private set
    private var fade by mutableFloatStateOf(0f)
    /** The glass that is held back. */
    private val held = HashSet<GlassMorphHandle>()

    val over: Boolean get() = phase == Phase.Done

    /** Text lies on [host]. With a reading of the page there already, that answers for it and it is not held back. */
    fun ask(host: GlassMorphHandle, pageWasRead: () -> Boolean) {
        if (phase != Phase.Waiting || pageWasRead()) return
        host.holdsInk = true
        held += host
        asked = true
    }

    /** Some glass was judged by the page. */
    fun answered() { if (phase == Phase.Waiting) phase = Phase.Answered }

    /** How much of the content on [host] is seen, 0 to 1. */
    fun shows(host: GlassMorphHandle, lessMotion: Boolean): Float {
        val now = phase
        if (now == Phase.Done || !host.holdsInk) return 1f
        if (now == Phase.Waiting) return 0f
        // What has to go over to the other side is seen only as it arrives there.
        val left = if (now == Phase.Answered) host.ink.unsettled else 0f
        if (lessMotion) return if (left < .01f) 1f else 0f
        return fade * (1f - left) * (1f - left)
    }

    /** From the first text that asked: the limit, then the short fade, then nothing more. All by the frames' own times. */
    suspend fun run() {
        var start = 0L
        var previous = 0L
        var fadeFrom = 0L
        var frames = -1
        while (phase != Phase.Done) {
            val now = withFrameNanos { it }
            if (++frames == 0) { start = now; previous = now }
            val slow = now - previous >= HoldNanos || phase == Phase.Waiting && now - start >= HoldNanos
            previous = now
            if (slow) {
                // No frames to spare for the ink's own change of side: it is there with the content.
                for (host in held) host.ink.arrive()
                phase = Phase.Done
                break
            }
            if (phase == Phase.Waiting) {
                if (frames < HoldFrames) continue
                phase = Phase.Late
            }
            if (fadeFrom == 0L) fadeFrom = now
            fade = FastOutSlowInEasing.transform(((now - fadeFrom).toFloat() / FadeNanos).coerceIn(0f, 1f))
            if (now - fadeFrom >= SettledNanos) phase = Phase.Done
        }
        held.clear()
    }
}

@Composable
internal fun RunInkHold(region: GlassRegion) {
    val hold = region.inkHold
    // Waiting for the first text from the start, so that the frames are counted from the one it is first drawn in.
    if (!hold.over) LaunchedEffect(hold) {
        snapshotFlow { hold.asked }.first { it }
        hold.run()
    }
}

/** Draws the content on [host] as much as [GlassInkHold] lets it be seen; innermost, so that the glass itself is not touched. */
internal fun Modifier.inkVeil(region: GlassRegion?, host: GlassMorphHandle): Modifier = if (region == null) this else drawWithContent {
    val shows = region.inkHold.shows(host, region.reduceMotion)
    if (shows >= 1f) return@drawWithContent drawContent()
    // Content may reach past its element, a badge or a shadow: the layer it is faded in is far larger than that.
    val out = size.maxDimension
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(-out, -out, size.width + out, size.height + out), Paint().apply { alpha = shows })
        drawContent()
        canvas.restore()
    }
}
