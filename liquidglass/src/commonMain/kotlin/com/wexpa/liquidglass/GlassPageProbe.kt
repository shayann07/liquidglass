package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.ceil
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Reads the page under the glass for [LocalGlassAdaptiveForeground]: a very small copy, once for all the glass on it. There is
 * a probe only while some [GlassForeground] needs one. Every size and time here is authored.
 */

/** One pixel of the copy for this many of the page's, along each side: text blurs into its ground, as it does in the glass. */
private const val ProbeStep = 8f

/** Never two samples closer together than this. */
internal const val ProbeEveryMillis = 250L

/** The page has come to rest this long after it was last drawn: then it is read once more. */
internal const val ProbeSettleMillis = 120L

private const val ProbeRetryMillis = 20L

/** Where nothing tells of a draw: how often to look once [ProbeStillSamples] in a row were the same. */
internal const val ProbeStillMillis = 1000L
internal const val ProbeStillSamples = 4

/** When to read the page, on a platform that tells of every draw. Times in milliseconds from any origin; pure. */
internal class GlassProbePace {
    private var readAt = Never
    private var drawnAt = Never

    /** Something is about to be drawn at [now]. True to read the page as the last frame left it. */
    fun onDraw(now: Long): Boolean {
        drawnAt = now
        return readAt == Never || now - readAt >= ProbeEveryMillis
    }

    fun onRead(now: Long) { readAt = now }

    /** How long from [now] until the page must be read without a draw: 0 for at once, null when what was read is still true. */
    fun settlesIn(now: Long): Long? {
        if (drawnAt == Never || readAt != Never && readAt > drawnAt) return null
        val due = maxOf(drawnAt + ProbeSettleMillis, if (readAt == Never) Never else readAt + ProbeEveryMillis)
        return (due - now).coerceAtLeast(0L)
    }

    private companion object { const val Never = Long.MIN_VALUE }
}

/** How the platform tells of draws, the time and the thread for the pixels; replaced in tests. */
internal interface GlassDrawSignal {
    /** Milliseconds from any origin. */
    fun now(): Long
    /** Calls [onDraw] just before each frame is drawn while this stays in the composition; false where nothing can tell. */
    @Composable fun watch(onDraw: () -> Unit): Boolean
    /** Where the pixels are copied and judged. */
    val work: CoroutineDispatcher get() = Dispatchers.Default

    object Platform : GlassDrawSignal {
        override fun now(): Long = glassClockNanos() / 1_000_000L
        @Composable override fun watch(onDraw: () -> Unit): Boolean = glassTellsOfDraws(onDraw)
    }
}
internal val LocalGlassDrawSignal = staticCompositionLocalOf<GlassDrawSignal> { GlassDrawSignal.Platform }

/** [GlassDrawSignal.watch] on this platform. */
@Composable
internal expect fun glassTellsOfDraws(onDraw: () -> Unit): Boolean

/** The reader of one recording: the page, or what lies under [portal], an open dialog, sheet or menu. */
internal class GlassPageProbe(val portal: GlassPortalEntry?) {
    /** The glass whose content asks, each with how many [GlassForeground]s do. */
    val readers = LinkedHashMap<GlassMorphHandle, Int>()
    /** Copies made; for tests. */
    var reads = 0
}

/** Has the page under [host] read until the returned function is called. */
internal fun GlassRegion.probeFor(host: GlassMorphHandle): () -> Unit {
    val under = host.portal?.root
    val probe = probes.firstOrNull { it.portal === under } ?: GlassPageProbe(under).also { probes += it }
    probe.readers[host] = (probe.readers[host] ?: 0) + 1
    return {
        val left = probe.readers.getValue(host) - 1
        if (left > 0) probe.readers[host] = left else probe.readers -= host
        if (probe.readers.isEmpty()) probes -= probe
    }
}

/** Runs [region]'s probes; composes nothing while there is none. */
@Composable
internal fun GlassPageProbes(region: GlassRegion) {
    for (probe in region.probes) key(probe) { RunProbe(region, probe) }
}

@Composable
private fun RunProbe(region: GlassRegion, probe: GlassPageProbe) {
    val signal = LocalGlassDrawSignal.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val reduceMotion = rememberUpdatedState(rememberGlassSystemAccessibility().reduceMotion)
    val reader = remember(probe, layer, density, direction, signal) {
        GlassPageReader(region, probe, layer, density, direction, signal, scope) { reduceMotion.value }
    }
    val pace = remember(reader) { GlassProbePace() }
    val draws = remember(reader) { Channel<Unit>(Channel.CONFLATED) }
    val told = signal.watch {
        val now = signal.now()
        if (pace.onDraw(now) && reader.read()) pace.onRead(now)
        draws.trySend(Unit)
    }
    LaunchedEffect(reader, told) {
        if (!told) return@LaunchedEffect reader.poll()
        // What is on the screen already, which may never be drawn again.
        if (reader.read()) pace.onRead(signal.now())
        while (true) {
            draws.receive()
            // A delay requests no frame, so an idle screen stays idle.
            while (true) {
                val wait = pace.settlesIn(signal.now()) ?: break
                if (wait > 0) delay(wait)
                else if (reader.read()) pace.onRead(signal.now())
                // The last copy is still on its way; with nothing to copy, the next draw brings something.
                else if (reader.busy) delay(ProbeRetryMillis) else break
            }
        }
    }
}

/** Makes the copy and has each piece of glass judge its own part of it. Main thread, but for the pixels. */
private class GlassPageReader(
    private val region: GlassRegion, private val probe: GlassPageProbe, private val layer: GraphicsLayer,
    private val density: Density, private val direction: LayoutDirection, private val signal: GlassDrawSignal,
    private val scope: CoroutineScope, private val reduceMotion: () -> Boolean,
) {
    var busy = false
        private set
    private var last: IntArray? = null
    private var spare: IntArray? = null
    /** Whether the last sample had the same pixels as the one before. */
    private var same = false

    /** Starts a copy; false when there is nothing to copy yet or one is still on its way. */
    fun read(): Boolean {
        val page = source() ?: return false
        if (busy) return false
        busy = true
        // Undispatched: the copy is taken now, before the frame about to be drawn takes the render thread.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { try { copy(page) } finally { busy = false } }
        return true
    }

    /** Where nothing tells of a draw. */
    suspend fun poll() {
        var still = 0
        while (true) {
            val page = source()
            if (page != null) { copy(page); still = if (same) still + 1 else 0 }
            delay(if (still >= ProbeStillSamples) ProbeStillMillis else ProbeEveryMillis)
        }
    }

    private fun source(): GraphicsLayer? =
        (probe.portal?.backdrop ?: region.state.layer)?.takeIf { !it.isReleased && !layer.isReleased && region.state.sourceSize.minDimension >= 1f }

    private suspend fun copy(page: GraphicsLayer) {
        val at = signal.now()
        val full = region.state.sourceSize
        val small = IntSize(ceil(full.width / ProbeStep).toInt(), ceil(full.height / ProbeStep).toInt())
        val background = region.state.background
        val views = probe.readers.keys.mapNotNull { host -> host.inkView(region, density)?.let { host to it } }
        layer.record(density, direction, small) {
            drawRect(background)
            scale(1f / ProbeStep, Offset.Zero) { drawLayer(page) }
        }
        probe.reads++
        val levels = try {
            val image = layer.toImageBitmap()
            withContext(signal.work) {
                val buffer = spare?.takeIf { it.size == small.width * small.height } ?: IntArray(small.width * small.height)
                image.toPixelMap(buffer = buffer)
                same = last?.contentEquals(buffer) == true
                spare = last
                last = buffer
                val pixels = GlassPagePixels(buffer, small.width, small.height, ProbeStep)
                views.map { (host, view) -> Triple(host, view.ground.dark, pixels.levelsUnder(view)) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A platform that refuses to read a layer back: the ink stays as it is.
            return
        }
        val fade = if (reduceMotion()) GlassMotion.MaterializeReduced else GlassMotion.Ink
        for ((host, dark, level) in levels) if (level != null) host.ink.judge(level, dark, at, scope, fade)
    }
}

/** Where this glass is and what it is made of now; null while it is nowhere on the page. */
private fun GlassMorphHandle.inkView(region: GlassRegion, density: Density): GlassInkView? {
    val ground = ground ?: return null
    val bounds = boundsOnPage(region) ?: return null
    if (bounds.isEmpty) return null
    return GlassInkView(bounds, ground, ground.state.frost, ground.state.contrast, elementSizeFactor(Size(bounds.width, bounds.height), density))
}
