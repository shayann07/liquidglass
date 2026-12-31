package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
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

/**
 * When to read the page, on a platform that tells of every draw. Times in milliseconds from any origin; pure.
 *
 * A copy has to wait until the thread that renders is free, and holds up the main thread meanwhile. So while something moves it is
 * taken once a frame has been handed over, and only if the next one has not begun: a device that cannot keep up is not given
 * more to do, and is read as it comes to rest.
 */
internal class GlassProbePace(private val whileDrawing: Boolean = true) {
    private var readAt = Never
    private var drawnAt = Never
    private var frame = 0L

    private fun due(now: Long) = readAt == Never || now - readAt >= ProbeEveryMillis

    /** Something is about to be drawn at [now]. Returns its number for [onHandedOver] when the page should be read after it, else null. */
    fun onDraw(now: Long): Long? {
        drawnAt = now
        frame++
        return if (whileDrawing && due(now)) frame else null
    }

    /** The render thread is done with [number]. True to read the page now. */
    fun onHandedOver(number: Long, now: Long): Boolean = number == frame && due(now)

    fun onRead(now: Long) { readAt = now }

    /** How long from [now] until the page must be read without a draw: 0 for at once, null when what was read is still true. */
    fun settlesIn(now: Long): Long? {
        if (drawnAt == Never || readAt != Never && readAt > drawnAt) return null
        val due = maxOf(drawnAt + ProbeSettleMillis, if (readAt == Never) Never else readAt + ProbeEveryMillis)
        return (due - now).coerceAtLeast(0L)
    }

    private companion object { const val Never = Long.MIN_VALUE }
}

/** Reads a small layer into an array. One for each probe, used by one copy at a time and closed with the probe. */
internal interface GlassPageCopier {
    /** False where a copy holds up the main thread for too long to be made between two frames. */
    val whileDrawing: Boolean get() = true
    /**
     * False where the copy is drawn on the CPU, on the desktop and the web. The glass between the page and a dialog, sheet, menu or
     * search is then left out: Skia builds a glass shader for the CPU by nesting every call in it, which froze the web demo for minutes and
     * ran out of stack in Safari.
     */
    val drawsGlass: Boolean get() = true
    /** Called on the main thread, which it holds only while [layer] is handed over; the pixels are taken on [work]. */
    suspend fun copy(layer: GraphicsLayer, size: IntSize, into: IntArray, work: CoroutineDispatcher)
    fun close() {}
}

/** [GraphicsLayer.toImageBitmap]: on the main thread throughout, but for the pixels. */
internal open class GlassBitmapCopier : GlassPageCopier {
    override suspend fun copy(layer: GraphicsLayer, size: IntSize, into: IntArray, work: CoroutineDispatcher) {
        val image = layer.toImageBitmap()
        withContext(work) { image.toPixelMap(buffer = into) }
    }
}

/** The best way this platform has. */
internal expect fun glassPageCopier(): GlassPageCopier

/** How the platform tells of draws, the time and the thread for the pixels; replaced in tests. */
internal interface GlassDrawSignal {
    /** Milliseconds from any origin. */
    fun now(): Long
    /**
     * Calls [onDraw] just before each frame is drawn while this stays in the composition, and what it returns once the
     * render thread is done with that frame. False where nothing can tell.
     */
    @Composable fun watch(onDraw: () -> (() -> Unit)?): Boolean
    /** Where the pixels are copied and judged. */
    val work: CoroutineDispatcher get() = Dispatchers.Default
}

private object PlatformDrawSignal : GlassDrawSignal {
    override fun now(): Long = glassClockNanos() / 1_000_000L
    @Composable override fun watch(onDraw: () -> (() -> Unit)?): Boolean = glassTellsOfDraws(onDraw)
}

internal val LocalGlassDrawSignal = staticCompositionLocalOf<GlassDrawSignal> { PlatformDrawSignal }

/** [GlassDrawSignal.watch] on this platform. */
@Composable
internal expect fun glassTellsOfDraws(onDraw: () -> (() -> Unit)?): Boolean

/** The reader of one recording: the page, or what lies under [portal], an open dialog, sheet or menu. */
internal class GlassPageProbe(val portal: GlassPortalEntry?) {
    /** The glass whose content asks, each with how many [GlassForeground]s do. */
    val readers = LinkedHashMap<GlassMorphHandle, Int>()
    /** Told when a [GlassMorphHandle] joins the [readers]. */
    val arrivals = Channel<Unit>(Channel.CONFLATED)
    /** The page as it was last read; null before that. */
    var last: GlassLastPage? = null
    /** Copies made; for tests. */
    var reads = 0
    /** How often a piece of glass was looked at to find what lies on what, for the last copy; for tests. */
    var looks = 0
    /** How many pieces of glass were worked out for the last copy; the others were as they had been. For tests. */
    var judged = 0
    /** What was last copied; for tests. */
    var copied: GraphicsLayer? = null
}

/**
 * One reading of the page, for glass that has come since. [under] says what a piece of glass looks like over it, where that is known, and
 * [background] is the app's at that time: after a change of theme the page that was read is the old one.
 */
internal class GlassLastPage(val background: Color, val under: (GlassMorphHandle) -> GlassInkLevels?)

/** Whether there is a place to look at under this glass. A state, but for a tab bar and a member of a container, so that whoever asks before is told. */
private val GlassMorphHandle.isPlaced: Boolean get() = entry.let { if (it != null) it.placed else (place ?: drawn.sourceCoordinates) != null }

/**
 * What [host], which has not been judged yet, looks like over the page as that was last read; null before the first reading. For content that is
 * composed or drawn before the next one: worked out once for each reading, and again when the glass gets its place. A dialog or menu
 * that was never read under is taken to lie on the page.
 */
internal fun GlassRegion.lastLevels(host: GlassMorphHandle, ground: GlassInkGround): GlassInkLevels? {
    val placed = host.isPlaced
    // Nothing else is observed: the glass moves in every frame of a scroll.
    return Snapshot.withoutReadObservation {
        val under = host.portal?.root
        val page = probes.firstOrNull { it.portal === under }?.last ?: probes.firstOrNull { it.portal == null }?.last
        if (page == null || page.background != state.background) null else host.ink.early(page, ground, placed) { page.under(host) }
    }
}

/** Has the page under [host] read until the returned function is called. */
internal fun GlassRegion.probeFor(host: GlassMorphHandle): () -> Unit {
    val under = host.portal?.root
    val probe = probes.firstOrNull { it.portal === under } ?: GlassPageProbe(under).also { probes += it }
    if (host !in probe.readers) probe.arrivals.trySend(Unit)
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
    // A preview has no renderer to read the page back from.
    if (LocalInspectionMode.current) return
    for (probe in region.probes) key(probe) { RunProbe(region, probe) }
    RunInkHold(region)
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
    DisposableEffect(reader) { onDispose { reader.close() } }
    val pace = remember(reader) { GlassProbePace(reader.whileDrawing) }
    val draws = remember(reader) { Channel<Unit>(Channel.CONFLATED) }
    val told = signal.watch {
        val number = pace.onDraw(signal.now())
        draws.trySend(Unit)
        if (number == null) null else { ->
            val now = signal.now()
            if (pace.onHandedOver(number, now) && reader.read()) pace.onRead(now)
        }
    }
    LaunchedEffect(reader) {
        // It has its place by the next frame.
        for (arrival in probe.arrivals) { withFrameNanos { }; reader.guess() }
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
            // A change of side takes two samples. A page at rest is read only once, and then looks the same in the next one.
            while (reader.busy || reader.undecided) {
                delay(if (reader.busy) ProbeRetryMillis else ProbeEveryMillis)
                if (pace.settlesIn(signal.now()) != null) break
                if (!reader.busy) reader.judgeAgain()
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
    private val copier = glassPageCopier()
    val whileDrawing: Boolean get() = copier.whileDrawing
    private var closed = false
    private var last: IntArray? = null
    private var lastSize = IntSize.Zero
    private var lastLayers = 1
    private var spare: IntArray? = null
    /** Whether the last sample had the same pixels as the one before. */
    private var same = false
    /** Where the page is read on a timer: what each reader's glass was found to look like last time, and by which views of the glass. */
    private var timed = false
    private var lastFull = Size.Zero
    private var lastViews: List<GlassInkView> = emptyList()
    private var lastLevels: List<GlassInkLevels?> = emptyList()

    fun close() { closed = true; probe.last = null; if (!busy) copier.close() }

    private fun lastPixels() = last?.let { GlassPagePixels(it, lastSize.width, lastSize.height, ProbeStep, lastLayers) }

    /** [GlassLastPage.under]. Main thread: once for each piece of glass that comes, and a quarter of that before it has its place. */
    private fun lastUnder(host: GlassMorphHandle): GlassInkLevels? {
        val pixels = lastPixels() ?: return null
        GlassInkViews(region, density, beneath()).of(host)?.let { return pixels.levelsUnder(it) }
        return everywhere(host)?.let { pixels.levelsUnder(it, FewSamples) }
    }

    /**
     * [host] as if it lay all over the page. A lazy list composes its next row before there is a place for it: over a page of one tone its text is then right
     * from the first frame it is seen in, and over any other it is no worse a guess than the app's background.
     */
    private fun everywhere(host: GlassMorphHandle): GlassInkView? {
        val ground = host.ground ?: return null
        val liesOn = ground.state.liesOn?.takeIf { it !== host }?.let { everywhere(it) }
        return GlassInkView(Rect(Offset.Zero, region.state.sourceSize), ground, 0f, with(density) { ground.style.toneBlur.toPx() }, listOfNotNull(liesOn))
    }

    /** Starts a copy; false when there is nothing to copy yet or one is still on its way. */
    fun read(): Boolean {
        val page = source() ?: return false
        if (busy) return false
        // Undispatched: the copy is taken now, while the render thread is free.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { copy(page) }
        return true
    }

    /** Where nothing tells of a draw. */
    suspend fun poll() {
        var still = 0
        timed = true
        while (true) {
            val page = source()
            if (page != null) { copy(page); still = if (same) still + 1 else 0 }
            delay(if (still >= ProbeStillSamples) ProbeStillMillis else ProbeEveryMillis)
        }
    }

    /** Has the glass without an answer judge the page as it was last read. On the main thread: a few pieces, and once each. */
    fun guess() {
        if (last == null) return
        for (host in probe.readers.keys) {
            val ground = host.ground ?: continue
            if (host.ink.isMadeFor(ground.dark) || host.boundsOnPage(region)?.isEmpty != false) continue
            region.lastLevels(host, ground)?.let { host.ink.guess(it, ground, scope, host.raise?.bar) }
        }
    }

    val undecided: Boolean get() = probe.readers.keys.any { it.ink.undecided }

    /** The page as it was last read counts as another sample for the glass that waits for one. */
    fun judgeAgain() {
        val pixels = lastPixels() ?: return
        val views = GlassInkViews(region, density, beneath())
        for (host in probe.readers.keys) if (host.ink.undecided) {
            val view = views.of(host)
            val levels = view?.let { pixels.levelsUnder(it) }
            if (view == null || levels == null) host.ink.drop() else host.ink.judge(levels, view.ground.dark, signal.now(), scope, fade(), view.ground.startsLight, host.raise?.bar)
        }
    }

    private fun fade() = if (reduceMotion()) GlassMotion.MaterializeReduced else GlassMotion.Ink

    private fun source(): GraphicsLayer? =
        (probe.portal?.backdrop?.takeIf { copier.drawsGlass } ?: region.state.layer)?.takeIf { !closed && !it.isReleased && !layer.isReleased && region.state.sourceSize.minDimension >= 1f }

    /** The glass of the page and of the dialogs, sheets and menus below this one, lowest first, where the copy leaves it out: it is worked out instead. */
    private fun beneath(): List<GlassBeneath> {
        if (copier.drawsGlass || probe.portal == null) return emptyList()
        val own = probe.readers.keys.mapNotNull { it.boundsOnPage(region) }
        fun glassIn(portal: GlassPortalEntry?, layer: Int) = region.glass.filter { glass ->
            glass.portal?.root === portal && glass.ground.let { it != null && it.style.profile != GlassProfile.Lens } &&
                glass.boundsOnPage(region)?.let { at -> own.any(at::overlaps) } == true
        }.map { GlassBeneath(it, layer) }
        val onPage = glassIn(null, 0)
        val first = if (onPage.isEmpty()) 0 else 1
        return onPage + probe.portal.root?.below.orEmpty().flatMapIndexed { layer, below -> glassIn(below, first + layer) }
    }

    private suspend fun copy(page: GraphicsLayer) {
        busy = true
        try { read(page) } finally {
            busy = false
            if (closed) copier.close()
        }
    }

    private suspend fun read(page: GraphicsLayer) {
        val at = signal.now()
        val full = region.state.sourceSize
        // Whole pixels of the page only: a last row that is half page is half app background, which a bar at the bottom would take for light.
        val small = IntSize((full.width / ProbeStep).toInt().coerceAtLeast(1), (full.height / ProbeStep).toInt().coerceAtLeast(1))
        val background = region.state.background
        val beneath = beneath()
        val inkViews = GlassInkViews(region, density, beneath)
        val views = probe.readers.keys.mapNotNull { host -> inkViews.of(host)?.let { host to it } }
        // Under a menu, which dims nothing, all the pictures would be of the bare page: then there is one.
        val open = if (beneath.isEmpty()) emptyList() else probe.portal!!.root!!.let { it.below + it }.map { it.scrimsNow() }.let {
            // The page's own glass lies under all the dimming.
            if (beneath.first().host.portal?.root == null) listOf(emptyList<GraphicsLayer>()) + it else it
        }.takeIf { all -> all.any { it.isNotEmpty() } }.orEmpty()
        val layers = open.size.coerceAtLeast(1)
        val all = IntSize(small.width, small.height * GlassPagePixels.pictures(layers))
        layer.record(density, direction, all) {
            fun picture(at: Int, ground: Color, drawn: List<GraphicsLayer>) = translate(0f, (at * small.height).toFloat()) {
                clipRect(0f, 0f, small.width.toFloat(), small.height.toFloat()) {
                    drawRect(ground)
                    scale(1f / ProbeStep, Offset.Zero) { drawn.forEach { drawLayer(it) } }
                }
            }
            if (layers == 1) {
                drawRect(background)
                scale(1f / ProbeStep, Offset.Zero) {
                    drawLayer(page)
                    if (!copier.drawsGlass) probe.portal?.scrims()?.forEach { drawLayer(it) }
                }
            } else {
                picture(0, background, listOf(page) + open.flatten())
                for (i in 0 until layers - 1) {
                    picture(1 + 3 * i, background, listOf(page) + open.subList(0, i + 1).flatten())
                    picture(2 + 3 * i, Color.Black, open[i + 1])
                    picture(3 + 3 * i, Color.White, open[i + 1])
                }
            }
        }
        probe.reads++
        probe.looks = inkViews.looks
        probe.copied = layer
        val levels = try {
            val buffer = spare?.takeIf { it.size == all.width * all.height } ?: IntArray(all.width * all.height)
            copier.copy(layer, all, buffer, signal.work)
            withContext(signal.work) {
                same = last?.contentEquals(buffer) == true
                val pixels = GlassPagePixels(buffer, small.width, small.height, ProbeStep, layers)
                // Read on a timer the page and the glass on it are mostly as they were, and so is the answer.
                val known = lastLevels.takeIf { same && it.size == views.size && lastFull == full && lastSize == small && lastLayers == layers && inkViews.areAs(lastViews) }
                probe.judged = if (known == null) views.size else 0
                views.mapIndexed { i, (host, view) -> Triple(host, view.ground, if (known != null) known[i] else pixels.levelsUnder(view)) }
            }.also { found ->
                // Not where the page rests unread: glass that has gone would be held on to.
                if (timed) { lastFull = full; lastViews = inkViews.made; lastLevels = found.map { it.third } }
                spare = last
                last = buffer
                lastSize = small
                lastLayers = layers
                if (!closed) probe.last = GlassLastPage(background, ::lastUnder)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A platform that refuses to read a layer back: the ink stays as it is.
            return
        }
        for ((host, ground, level) in levels) if (level != null) host.ink.judge(level, ground.dark, at, scope, fade(), ground.startsLight, host.raise?.bar)
        if (levels.any { it.third != null }) region.inkHold.answered()
    }
}

/** Glass below, and which of [GlassPagePixels.layers] it is in. */
private class GlassBeneath(val host: GlassMorphHandle, val layer: Int)

/**
 * Where glass is and what it is made of now, for one reading of the page. [beneath] is the glass of the layers below, lowest first, where
 * the page is read without it: at each place a glass lies on the uppermost of it. In one layer, glass lies on other glass only where that
 * is under its middle. What each of [beneath] lies on is found once and shared: found anew for each glass above, it doubles with every piece.
 */
private class GlassInkViews(private val region: GlassRegion, private val density: Density, private val beneath: List<GlassBeneath>) {
    private val places = beneath.map { it.host.boundsOnPage(region) }
    private val views = ArrayList<GlassInkView?>()
    /** All the views there are, in the order they were made. */
    val made = ArrayList<GlassInkView>()
    var looks = 0
        private set

    /** The view of [host], above all of [beneath]; null while it is nowhere on the page. */
    fun of(host: GlassMorphHandle): GlassInkView? = viewOf(host, beneath.size, null)

    /** Of [beneath], by its place in it. The lower ones come first, so none is found inside another. */
    private fun at(index: Int): GlassInkView? {
        while (views.size <= index) views.add(viewOf(beneath[views.size].host, views.size, beneath[views.size].layer))
        return views[index]
    }

    /** [host] in [layer], over the first [below] of [beneath]. */
    private fun viewOf(host: GlassMorphHandle, below: Int, layer: Int?): GlassInkView? {
        looks++
        val ground = host.ground ?: return null
        val bounds = host.boundsOnPage(region) ?: return null
        if (bounds.isEmpty) return null
        val liesOn = ground.state.liesOn?.takeIf { it !== host }
        val under = if (liesOn != null) {
            // Glass that is in [beneath] itself lies on what is below it there, not on itself.
            val known = beneath.indexOfFirst { it.host === liesOn }
            listOfNotNull(if (known in 0 until below) at(known) else viewOf(liesOn, below, layer))
        } else (0 until below).mapNotNull { i ->
            val place = places[i]
            if (place == null || !(if (beneath[i].layer == layer) place.contains(bounds.center) else place.overlaps(bounds))) null else at(i)
        }
        return ground.viewAt(bounds, region.state.sourceSize, density, under, layer).also { made += it }
    }

    /**
     * Whether every view is as the one in its place in [others], over the same page at the same density. What each lies on is in the list itself, so it is
     * only named here: gone through for each view, it would double with every piece of a pile.
     */
    fun areAs(others: List<GlassInkView>): Boolean {
        fun GlassInkView.isAs(other: GlassInkView) = bounds == other.bounds && ground == other.ground && layer == other.layer
        return made.size == others.size && made.indices.all { i ->
            val one = made[i]; val other = others[i]
            one.isAs(other) && one.under.size == other.under.size && one.under.indices.all { one.under[it].isAs(other.under[it]) }
        }
    }
}

/** What the ink on glass of this ground is judged by, where the glass is at [bounds] of a page of the size [page]. */
internal fun GlassInkGround.viewAt(bounds: Rect, page: Size, density: Density, under: List<GlassInkView> = emptyList(), layer: Int? = null): GlassInkView = with(density) {
    GlassInkView(bounds, this@viewAt, elementSizeFactor(bounds.size, density), style.toneBlur.toPx(), under = under,
        shade = topShade?.let { shade -> { fromTop -> with(density) { shade.at(fromTop.toDp(), bounds.width.toDp(), bounds.height.toDp()) } } },
        edge = GlassPageEdge(bounds, page, style.padPx(density)),
        inset = Size(minOf(InkInset.toPx(), bounds.minDimension / 2f), minOf(InkInset.toPx(), bounds.minDimension / 3f)),
        layer = layer)
}

/**
 * How far the middle of a line of text or of an icon is from the edge of its glass at least: 12 dp of padding and half a line of 16 dp.
 * A tab bar's labels are 18 dp from its bottom, a level or so nearer the page's edge than this says. On small glass
 * it is half the smaller side from the round ends and a third of it from the top and bottom. Authored.
 */
private val InkInset = 20.dp
