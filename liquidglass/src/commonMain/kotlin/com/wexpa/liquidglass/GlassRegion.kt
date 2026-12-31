package com.wexpa.liquidglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.Stable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeMeasureScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.modifier.modifierLocalProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.CoroutineScope
import kotlin.math.roundToInt

/**
 * The root of Liquid Glass: put it around the app once, as `MaterialTheme` is, and every
 * [glassEffect] below it refracts the screen behind it.
 *
 * ```kotlin
 * LiquidGlassTheme {
 *     App()
 * }
 * ```
 *
 * It records what is drawn below it once per frame. Glass inside it draws nothing in place: it is
 * drawn over the recording, with its own content on top, so no glass ever sees itself. A theme
 * nested inside another changes the defaults, appearance and accessibility settings for its
 * subtree; the outermost one records, and its [background] is the one used. What a nested theme is
 * not given it keeps from the one above: [glass], [containerSpacing], [renderScale],
 * [reduceTransparency], [increaseContrast] and [clarity]. A glass `Scaffold` is such a theme.
 *
 * @param dark the appearance glass variants use; follows the system by default.
 * @param background the colour behind the app wherever it draws nothing.
 * @param glass what [glassEffect] draws when it is given no [Glass].
 * @param containerSpacing [GlassEffectContainer]'s default merge distance.
 * @param renderScale the fraction of full resolution glass renders at, 0.25 to 1. 1 by default. This is the most the
 *   theme uses: on Android it lowers it by itself, down to 0.25, while the GPU falls behind, and raises it again
 *   afterwards. [LocalGlassAdaptiveQuality] says when, and turns that off.
 * @param reduceTransparency Reduce Transparency, 0 to 1: raises the material's opacity, and at 1 makes surfaces solid. On the web it
 *   follows `prefers-reduced-transparency` by default; Android and the desktop have no such setting, so
 *   drive it from an in-app control there (see the accessibility guide).
 * @param increaseContrast Increase Contrast, 0 to 1: high-contrast material and border. Follows the
 *   platform's setting by default.
 * @param clarity how clear the glass below is, as iOS 27's Liquid Glass slider sets it for a phone: 0 regular, the default, 1 clear, and down
 *   to -1 more solid than regular. Every bar, button, card, menu and sheet takes it, except glass with a [Glass.clarity] of its own
 *   and glass made from a [GlassStyle] or a [GlassTabBarStyle] you pass. Menus and sheets stay soft at every step, as iOS's do, and let more
 *   of the page's light through. A nested theme that does not say has its parent's. It can be animated: only
 *   the glass is composed again, and nothing is built anew. [reduceTransparency] and [increaseContrast] have the last word over it.
 */
@Composable
fun LiquidGlassTheme(
    dark: Boolean = isSystemInDarkTheme(),
    background: Color = if (dark) Color.Black else Color.White,
    glass: Glass = outerTheme()?.glass ?: Glass.Regular,
    containerSpacing: Dp = outerTheme()?.containerSpacing ?: 20.dp,
    renderScale: Float = outerTheme()?.renderScale ?: 1f,
    reduceTransparency: Float = outerTheme()?.reduceTransparency ?: if (rememberGlassSystemAccessibility().reduceTransparency) 1f else 0f,
    increaseContrast: Float = outerTheme()?.increaseContrast ?: if (rememberGlassSystemAccessibility().increaseContrast) 1f else 0f,
    clarity: Float = LocalGlassClarity.current,
    content: @Composable () -> Unit,
) {
    val clear = GlassMaterial.clarityOf(clarity)
    val parent = LocalGlassRegion.current
    // The outermost theme adapts (#118); a nested one takes the same factor onto its own renderScale.
    val adaptive = if (parent == null) rememberGlassAdaptiveScale(LocalGlassAdaptiveQuality.current) else null
    val defaults = GlassDefaults(dark, glass, containerSpacing, reduceTransparency, increaseContrast, renderScale)
    if (parent != null) {
        // A theme of its own round a bar changes nothing about whose bar it is.
        val outer = LocalGlassTopBars.current
        val bars = if (LocalGlassBar.current) outer else remember(outer) { GlassTopBars(outer) }
        // Before the content's own effects, so all in it comes after it on the count.
        if (bars !== outer && bars != null) DisposableEffect(parent, bars) { bars.order = parent.next(); onDispose { } }
        CompositionLocalProvider(LocalGlassDefaults provides defaults, LocalGlassClarity provides clear, LocalGlassTopBars provides bars, content = content)
        return
    }
    val state = rememberLiquidGlassState(background, 0f, reduceTransparency, increaseContrast, renderScale)
    state.adaptive = adaptive
    // The region outlives a changed setting (the render scale, dark mode, contrast): replacing it took every glass element
    // off the screen for a frame and laid the bars out from nothing again.
    val region = remember { GlassRegion(state) }
    region.adopt(state)
    // A nested theme's settings view was given the controller there was when it was made.
    region.views.values.forEach { it.adaptive = adaptive }
    region.reduceMotion = rememberGlassSystemAccessibility().reduceMotion
    val leavingIn = rememberCoroutineScope()
    DisposableEffect(region, leavingIn) { region.leavingIn = leavingIn; onDispose { region.leavingIn = null } }
    val bars = remember { GlassTopBars(null) }
    CompositionLocalProvider(LocalGlassRegion provides region, LocalGlassDefaults provides defaults, LocalGlassClarity provides clear, LocalGlassTopBars provides bars) {
        Box((if (glassPiecesKept) Modifier.countsTouches() else Modifier).onPlaced { region.root = it }.onGloballyPositioned { region.root = it }, propagateMinConstraints = true) {
            Box(Modifier.liquidGlassSource(state, { region.views.values }, keeps = true), propagateMinConstraints = true) { content() }
            GlassOverlay(region, Modifier.matchParentSize())
            // In a layer of its own: a step of the fade is not a new drawing of all the glass under it.
            Box(Modifier.matchParentSize().graphicsLayer().drawsLeaving(region))
        }
        GlassPageProbes(region)
    }
}

/** The settings of the theme above, null outside every theme: what a nested one that is not given them keeps. */
@Composable
@ReadOnlyComposable
private fun outerTheme(): GlassDefaults? = if (LocalGlassRegion.current != null) LocalGlassDefaults.current else null

/** Keeps the theme before `clarity` for code compiled against it. */
@Deprecated("Binary compatibility with the theme before clarity", level = DeprecationLevel.HIDDEN)
@Composable
fun LiquidGlassTheme(
    dark: Boolean = isSystemInDarkTheme(),
    background: Color = if (dark) Color.Black else Color.White,
    glass: Glass = outerTheme()?.glass ?: Glass.Regular,
    containerSpacing: Dp = outerTheme()?.containerSpacing ?: 20.dp,
    renderScale: Float = outerTheme()?.renderScale ?: 1f,
    reduceTransparency: Float = outerTheme()?.reduceTransparency ?: if (rememberGlassSystemAccessibility().reduceTransparency) 1f else 0f,
    increaseContrast: Float = outerTheme()?.increaseContrast ?: if (rememberGlassSystemAccessibility().increaseContrast) 1f else 0f,
    content: @Composable () -> Unit,
) = LiquidGlassTheme(dark, background, glass, containerSpacing, renderScale, reduceTransparency, increaseContrast, LocalGlassClarity.current, content)

/**
 * Draws this element as Liquid Glass, as SwiftUI's `glassEffect(_:in:)` does: the screen behind it
 * refracted through [shape], with the element's own content on top.
 *
 * ```kotlin
 * Icon(Icons.Default.Edit, null, Modifier.size(44.dp).glassEffect(Glass.Regular.interactive(), CircleShape))
 * ```
 *
 * Needs a [LiquidGlassTheme] (or a glass `Scaffold`) above it. Without one it draws a frosted,
 * rim-lit stand-in and logs one warning. Layout, hit targets and semantics stay the element's own.
 *
 * Limits of the current renderer: glass is drawn above content that is not glass, and it does not
 * take an ancestor's alpha. To take glass away, switch it to [Glass.Identity] rather than fading a parent.
 * Glass inside other glass samples the glass it lies on over the screen; a [Glass.Lens] shows that glass's content too.
 * Glass in a [GlassOverlay] samples everything under the overlay. Elsewhere glass does not see other glass it merely
 * covers, such as a card scrolled under a tab bar.
 *
 * @param glass what to draw; [LiquidGlassTheme]'s default when null.
 * @param shape the outline; a capsule by default, as in SwiftUI.
 * @param link publishes this glass's press and pull to a [GlassTabBar] beside it, whose
 *   [GlassTabBarAccessory] has the same link, so the bar's neck follows it.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun Modifier.glassEffect(glass: Glass? = null, shape: Shape = CapsuleShape, link: GlassAccessoryLink? = null): Modifier = composed {
    val defaults = LocalGlassDefaults.current
    val resolved = glass ?: defaults.glass
    val style = resolved.styleInTheme(defaults.dark) ?: return@composed this
    // Reduce Motion: no elasticity, whatever response was asked for ([GlassInteraction.ReducedMotion]).
    val reduceMotion = rememberGlassSystemAccessibility().reduceMotion
    val responseInUse = glassResponseFor(reduceMotion, resolved.interaction)
    val morph = remember { GlassMorphHandle() }
    val withMorph = modifierLocalProvider(ModifierLocalGlassMorph) { morph }
    val portal = LocalGlassPortal.current
    val inBar = LocalGlassBar.current
    KnowGlass(morph)
    LocalGlassMembership.current?.let {
        morph.portal = portal
        morph.madeOf(it.ground)
        val member = withMorph.then(it.member(shape, morph))
        return@composed member.onGloballyPositioned { at -> morph.place = at }
    }
    val region = LocalGlassRegion.current
    val inOverlay = region != null && portal != null
    val lens = style.profile == GlassProfile.Lens
    val state = region?.let { rememberStateOnGlass(it.rememberStateFor(defaults), portal) }
    // One element may turn from a lens into other glass and keeps its state.
    if (!lens) state?.lens = null
    morph.place = null
    morph.portal = portal
    morph.madeOf(state?.let { GlassInkGround(style, it, resolved.contrastSide ?: defaults.dark) })
    if (region != null && state != null && inOverlay && !lens) {
        morph.entry = null
        return@composed GlassLiesOn(state).then(GlassInside).then(withMorph).glassInPlace(state, shape, style, resolved.light(defaults.dark),
            if (resolved.isInteractive) responseInUse else null, link, morph, resolved.contrastSide)
    }
    if (region == null || state == null) {
        GlassWarnings.missingRoot()
        val standIn = GlassStandInSettings(defaults.dark, defaults.reduceTransparency, defaults.increaseContrast)
        return@composed drawWithContent {
            drawGlassFallback(style, resolved.light(defaults.dark), shape, standIn)
            drawContent()
        }
    }
    val foreground = rememberGraphicsLayer()
    val entry = remember(region, foreground) { GlassOverlayEntry(foreground).also { it.region = region } }
    entry.morph = morph
    morph.entry = entry
    entry.portal = portal
    entry.inBar = inBar
    entry.topBars = LocalGlassTopBars.current
    if (lens) state.lens = entry
    val changed = entry.show(shape, style, resolved.light(defaults.dark), if (resolved.isInteractive) responseInUse else null,
        state, defaults, link, resolved.contrastSide)
    if (changed) SideEffect { entry.changed() }
    // In the overlay only a lens lying on other glass is drawn from the registry, over that glass; the rest in place.
    val inPlace = inOverlay && entry.within == null
    DisposableEffect(region, entry, inPlace) {
        entry.disposed = false
        // Read again: a lens finds its glass between the composition above and this effect.
        if (!inOverlay || entry.within != null) region.add(entry)
        onDispose { entry.disposed = true; region.remove(entry) }
    }
    // A lens that comes and goes on a sheet must not change the lines the sheet is laid out by: that places the lens before the
    // sheet is, and it would miss its first frame. The glass under it has told the overlay already.
    var modifier = (if (lens) GlassWithin(entry) else GlassLiesOn(state)).then(withMorph)
        .tracksPlacement(entry).onGloballyPositioned { entry.place(region.root, it) }
    if (resolved.isInteractive && !inPlace) modifier = modifier.pointerInput(entry) { observePress(entry.press) }
    // The content is drawn over the glass by the overlay, so nothing is drawn here: what is recorded
    // as the backdrop holds neither this glass nor what sits on it.
    if (!inPlace) return@composed modifier.drawWithContent {
        if (inOverlay && entry.within == null) drawContent() else entry.foreground.record { this@drawWithContent.drawContent() }
    }
    // A lens learns what it lies on after it was composed, and is drawn once before it is composed again. In that frame the glass in
    // place would show the page under the glass the lens is on: it goes into a recording nobody draws, and only the content is kept.
    val unseen = rememberGraphicsLayer()
    modifier.drawWithContent {
        if (entry.within == null) drawContent() else unseen.record { this@drawWithContent.drawContent() }
    }.glassInPlace(state, shape, style, entry.light, entry.interaction, link, morph, resolved.contrastSide).drawWithContent {
        if (entry.within == null) drawContent() else entry.foreground.record { this@drawWithContent.drawContent() }
    }
}

/** Keeps [glass] in [GlassRegion.glass] while it is composed, also where [LocalGlassAdaptiveForeground] is off: a sheet over it may ask. */
@Composable
internal fun KnowGlass(glass: GlassMorphHandle) {
    val region = LocalGlassRegion.current
    if (region != null) DisposableEffect(region, glass) {
        region.glass += glass
        onDispose { region.glass -= glass }
    }
}

/**
 * Glass drawn where it is laid out: in the theme's overlay (a dialog, a sheet, a tab bar's portal) nothing is recorded as
 * the backdrop. While a lens looks through it ([GlassMorphHandle.lenses]) it is drawn from a recording of itself.
 */
@Composable
private fun Modifier.glassInPlace(state: LiquidGlassState, shape: Shape, style: GlassStyle, light: GlassLight,
                                  interaction: GlassInteraction?, link: GlassAccessoryLink?, morph: GlassMorphHandle,
                                  contrastSide: Boolean?): Modifier {
    val captureLayer = rememberGraphicsLayer()
    PublishDrawn(morph, captureLayer)
    return onGloballyPositioned { morph.drawn.sourceCoordinates = it }
        .drawWithContent {
            if (morph.lenses > 0 && !captureLayer.isReleased) {
                captureLayer.record { this@drawWithContent.drawContent() }
                drawLayer(captureLayer)
            } else drawContent()
        }
        .liquidGlass(state, shape, style, light, interaction = interaction, link = link, contrastSide = contrastSide, picture = morph)
}

/** Names [layer] as the recording of [morph]'s element before anything is in it, so a lens's first frame already has it. */
@Composable
private fun PublishDrawn(morph: GlassMorphHandle?, layer: GraphicsLayer) = DisposableEffect(morph, layer) {
    morph?.drawn?.layer = layer
    onDispose { if (morph != null && morph.drawn.layer === layer) morph.drawn.layer = null }
}

// ---- Internals ------------------------------------------------------------------------------------

internal val LocalGlassRegion = staticCompositionLocalOf<GlassRegion?> { null }

/** True in a slot that lies over a screen's content, a `Scaffold`'s bars: its glass is drawn over the glass of the content ([GlassRegion.drawOrder]). */
internal val LocalGlassBar = staticCompositionLocalOf { false }
internal val LocalGlassDefaults = staticCompositionLocalOf {
    GlassDefaults(dark = true, glass = Glass.Regular, containerSpacing = 20.dp)
}

/**
 * The theme's clarity, 0 without one. Apart from [LocalGlassDefaults] and not static: while it moves, what reads it is composed again and the
 * rest of the app is not.
 */
internal val LocalGlassClarity = compositionLocalOf { 0f }

/** What this glass is drawn with here: at its own clarity, else the theme's. Glass that does not follow the theme does not read it. */
@Composable
@ReadOnlyComposable
internal fun Glass.styleInTheme(dark: Boolean): GlassStyle? =
    style(dark, if (followsTheme) LocalGlassClarity.current else 0f, LocalGlassDefaults.current.reduceTransparency)

/** One recording of the screen and the glass drawn over it. */
@Stable
internal class GlassRegion(state: LiquidGlassState) {
    /** The theme's own settings and the recording; replaced when a setting changes ([adopt]). */
    var state by mutableStateOf(state)
        private set

    /** Takes a changed setting's state, already pointing at the recording there is, so no frame is without a backdrop. */
    fun adopt(next: LiquidGlassState) {
        // Unobserved: the theme calls this while composing and must not be composed again for its own write.
        val old = Snapshot.withoutReadObservation { state }
        if (next === old) return
        Snapshot.withoutReadObservation {
            next.layer = old.layer; next.sourceCoordinates = old.sourceCoordinates; next.sourceSize = old.sourceSize
        }
        state = next
    }

    /** The settings of one view, and the root state it was made from. */
    internal data class ViewKey(val root: LiquidGlassState, val frost: Float, val contrast: Float, val renderScale: Float)

    var root: LayoutCoordinates? = null
    /** Only settings with live consumers are mirrored into the shared recording. */
    val views = HashMap<ViewKey, LiquidGlassState>()
    /** All the glass there is, for the ink of what lies over it ([GlassPageProbe]). */
    val glass = LinkedHashSet<GlassMorphHandle>()
    private val consumers = HashMap<ViewKey, Int>()
    /** The dialogs, menus and tooltips on their way out, and where that runs; null while there is no theme to draw them. */
    val leaving = mutableStateListOf<GlassLeaving>()
    var leavingIn: CoroutineScope? = null
    var reduceMotion = false

    /** Holds one view reference for this consumer until its keys change or composition ends. */
    @Composable
    fun rememberStateFor(d: GlassDefaults): LiquidGlassState =
        remember(this, state, d.reduceTransparency, d.increaseContrast, d.renderScale) {
            GlassViewLease(this, d)
        }.state

    /** Shares an active settings view, or uses the root state when its settings already match. */
    internal fun acquire(d: GlassDefaults): LiquidGlassState {
        if (d.reduceTransparency == state.frost && d.increaseContrast == state.contrast && d.renderScale == state.renderScale) return state
        val key = ViewKey(state, d.reduceTransparency, d.increaseContrast, d.renderScale)
        val view = views.getOrPut(key) {
            LiquidGlassState(state.background, 0f, d.reduceTransparency, d.increaseContrast, d.renderScale).also {
                it.layer = state.layer; it.sourceCoordinates = state.sourceCoordinates; it.sourceSize = state.sourceSize
                it.adaptive = state.adaptive
            }
        }
        consumers[key] = (consumers[key] ?: 0) + 1
        return view
    }

    /** Drops one acquired reference and removes a settings view after its final consumer leaves. */
    internal fun release(view: LiquidGlassState) {
        // Null: a root state, present or replaced, which nobody leases.
        val key = views.entries.firstOrNull { it.value === view }?.key ?: return
        val remaining = consumers.getValue(key) - 1
        if (remaining == 0) {
            consumers.remove(key)
            views.remove(key)
        } else {
            consumers[key] = remaining
        }
    }
    /**
     * The glass elements ([GlassOverlayEntry]) and portals ([GlassPortalEntry]) in the order they
     * entered composition, which the overlay draws them in ([stackedOrder]): a later sibling draws over an earlier one,
     * as in an ordinary layout, and a dialog opened later draws over the ones before it.
     */
    val layers = mutableStateListOf<Any>()

    /** The readers of the page and of what lies under open portals, while the ink on some glass asks for them ([GlassForeground]). */
    val probes = mutableStateListOf<GlassPageProbe>()

    /** The overlay's own layout: it composes the layers while it is placed, after the page. */
    val overlay = GlassRelayout()


    private var count = 0

    /** The next place in the order of composition. */
    fun next(): Int = ++count

    fun add(layer: Any) { (layer as? GlassLayer)?.order = next(); layers += layer; overlay.placeAgain() }
    fun remove(layer: Any) { layers -= layer; overlay.placeAgain() }

    /** The glass under a finger or still springing back from one, the last pressed last ([liftedOrder]). */
    val lifted = mutableStateListOf<GlassOverlayEntry>()

    /**
     * [layers] in the order they draw: [stackedOrder] with pressed glass on top ([liftedOrder]), except that a portal with an [GlassPortalEntry.aboveLink]
     * draws right after the glass that publishes that link (#107: the tab bar over its own search button, so a held
     * lens leaning past the bar's end draws over the button), and one with a [GlassPortalEntry.belowLink] right before
     * it: the bar itself, which paints the button's outline too, also when it was composed after the button (search mode
     * closing). Everything else, a dialog opened later included, keeps its place over both. A lens never draws below the
     * glass it lies on, which may have entered composition later (glass switched on under a lens that was there), nor above
     * a portal opened over the one it is in.
     */
    fun drawOrder(): List<Any> {
        val order = linkedOrder()
        if (order.none { it is GlassOverlayEntry && it.within != null }) return order
        // What a lens has to follow at once, null where it is already in its place. Glass in a portal is drawn by the
        // portal, so a lens on it follows the portal; a lens goes with the lens it lies on when that one is moved.
        fun anchor(l: Any): Any? {
            if (l !is GlassOverlayEntry || l.within == null) return null
            val host = order.firstOrNull { it is GlassOverlayEntry && it.morph === l.within }
                ?: return l.portal?.takeIf { it in order }
            return host.takeIf { order.indexOf(it) > order.indexOf(l) || anchor(it) != null }
        }
        val anchored = order.groupBy(::anchor)
        val out = ArrayList<Any>(order.size)
        fun draw(l: Any) { out += l; anchored[l]?.forEach(::draw) }
        anchored[null]?.forEach(::draw)
        return out
    }

    /**
     * Composition order, with what is on the page under every dialog, sheet and menu, and what is in one of those right
     * after it. Composition order alone is not enough: a pager or a lazy list composes its items while it is laid out,
     * after a sheet that was composed in the same frame, and gains items while a sheet is open.
     */
    private fun stackedOrder(): List<Any> {
        fun over(l: Any): GlassPortalEntry? = when (l) {
            is GlassPortalEntry -> if (l.fillRoot) l else l.parent?.root
            is GlassOverlayEntry -> l.portal?.root
            else -> null
        }
        val composed = themedOrder()
        if (composed.none { over(it) != null }) return composed
        val groups = composed.groupBy(::over)
        val out = ArrayList<Any>(layers.size)
        fun draw(portal: GlassPortalEntry?) {
            val group = groups[portal].orEmpty()
            if (portal != null) out += portal
            group.filterTo(out) { it !== portal }
            for (inner in layers) if (inner is GlassPortalEntry && inner.fillRoot && inner !== portal && inner.parent?.root === portal) draw(inner)
        }
        draw(null)
        // In a portal that is on its way out: it leaves with it.
        if (out.size < composed.size) composed.filterTo(out) { it !in out }
        return out
    }

    /**
     * Composition order is not the order on screen. A Scaffold composes its bars before the content they lie over, and both while it is laid
     * out: after a drawer that lies beside it in the code and over it on the screen. So what is in a theme keeps together, where the theme
     * itself was composed, and a bar comes after the rest of its own theme and before what lies over all of that.
     */
    private fun themedOrder(): List<Any> {
        fun themes(l: Any): List<GlassTopBars> = generateSequence((l as? GlassLayer)?.topBars) { it.outer }.filter { it.outer != null }.toList().asReversed()
        val paths = layers.associateWith(::themes)
        if (paths.values.all { it.isEmpty() }) return if (layers.none(::isBar)) layers else layers.sortedBy(::isBar)
        val out = ArrayList<Any>(layers.size)
        fun draw(within: List<Any>, depth: Int) {
            val parts = LinkedHashMap<Any, MutableList<Any>>()
            for (l in within) parts.getOrPut(paths.getValue(l).getOrNull(depth) ?: l) { ArrayList() } += l
            parts.entries.sortedWith(compareBy({ it.key !is GlassTopBars && isBar(it.key) }, { (it.key as? GlassTopBars)?.order ?: (it.key as? GlassLayer)?.order ?: 0 }))
                .forEach { (part, layers) -> if (part is GlassTopBars) draw(layers, depth + 1) else out += part }
        }
        draw(layers, 0)
        return out
    }

    private fun isBar(layer: Any) = (layer as? GlassLayer)?.inBar == true

    /**
     * [stackedOrder], with each of [lifted] moved over the glass that follows it, or a button pulled off its place would
     * go under its neighbours. It takes along what lies on it at rest, so the order of two pieces that overlap when nothing
     * is pressed never changes and the move itself shows nowhere. It stays under a dialog, sheet or menu opened later.
     */
    private fun liftedOrder(): List<Any> {
        val stacked = stackedOrder()
        if (lifted.isEmpty()) return stacked
        val out = ArrayList<Any>(stacked)
        for (entry in lifted) {
            val at = out.indexOf(entry)
            // Glass in a portal is ordered by the portal.
            if (at < 0 || entry.portal != null) continue
            // Nor over a bar: content that is pressed stays under it.
            val end = (at + 1 until out.size).firstOrNull { (out[it] as? GlassPortalEntry)?.fillRoot == true || isBar(out[it]) && !entry.inBar } ?: out.size
            // A linked bar moves with its button ([linkedOrder]), so what lies on the bar comes along too.
            val link = entry.link
            val covered = out.filterTo(ArrayList<Any>()) {
                it === entry || it is GlassPortalEntry && link != null && (it.aboveLink === link || it.belowLink === link)
            }.mapTo(ArrayList(), ::restingBounds)
            val group = arrayListOf<Any>(entry)
            for (i in at + 1 until end) {
                val bounds = restingBounds(out[i])
                if (covered.any { it.overlaps(bounds) }) { group += out[i]; covered += bounds }
            }
            out.removeAll(group.toSet())
            out.addAll(end - group.size, group)
        }
        return out
    }

    /** Where a layer is laid out. Unobserved: the overlay must not be composed again for every scrolled pixel. */
    private fun restingBounds(layer: Any): Rect = Snapshot.withoutReadObservation {
        when (layer) {
            is GlassOverlayEntry -> layer.bounds
            is GlassPortalEntry -> Rect(layer.position.toOffset(), layer.size.toSize())
            is GlassBarContentEntry -> layer.bounds
            else -> Rect.Zero
        }
    }

    private fun linkedOrder(): List<Any> {
        val layers = liftedOrder()
        val linked = layers.filter { l ->
            l is GlassPortalEntry && layers.any { it is GlassOverlayEntry && it.link != null && (it.link === l.aboveLink || it.link === l.belowLink) }
        }
        if (linked.isEmpty()) return layers.toList()
        val out = ArrayList<Any>(layers.size)
        for (l in layers) {
            if (l in linked) continue
            val link = (l as? GlassOverlayEntry)?.link
            if (link != null) for (p in linked) if ((p as GlassPortalEntry).belowLink === link) out += p
            out += l
            if (link != null) for (p in linked) if ((p as GlassPortalEntry).aboveLink === link) out += p
        }
        return out
    }
}

/**
 * Acquire during remember so siblings in the same composition share a view. RememberObserver
 * releases it both on normal disposal/key replacement and when a composition is abandoned before
 * its effects run. A DisposableEffect alone would leave the latter acquisition behind.
 */
internal class GlassViewLease(private val region: GlassRegion, defaults: GlassDefaults) : RememberObserver {
    val state = region.acquire(defaults)
    private var released = false
    /** Acquisition already happened during construction so same-composition siblings share it. */
    override fun onRemembered() = Unit
    /** Releases the reference on disposal or replacement of a remember key. */
    override fun onForgotten() = release()
    /** Releases acquisitions from compositions that never reached the effects phase. */
    override fun onAbandoned() = release()
    /** Makes repeated lifecycle notifications harmless to other consumers of the same view. */
    private fun release() {
        if (!released) {
            released = true
            region.release(state)
        }
    }
}

/** A [glassEffect] element: where it is, what it looks like, and its content to draw on top. */
@Stable
internal class GlassOverlayEntry(
    /** The element's content, recorded where it is laid out and drawn by the overlay over the glass. */
    val foreground: GraphicsLayer,
) : GlassLayer() {
    var bounds by mutableStateOf(Rect.Zero)
    /** The part of [bounds] its ancestors leave visible (a scrolled list clips it). */
    var visible by mutableStateOf(Rect.Zero)
    var shape: Shape by mutableStateOf(CapsuleShape)
    var style: GlassStyle by mutableStateOf(DefaultGlassStyle)
    var interaction: GlassInteraction? by mutableStateOf(null)
    var light: GlassLight by mutableStateOf(GlassLight.Default)
    var state: LiquidGlassState? by mutableStateOf(null)
    /** The settings where the element is composed, which a nested theme may have changed; the overlay is outside that theme. */
    var defaults: GlassDefaults? by mutableStateOf(null)
    var link: GlassAccessoryLink? by mutableStateOf(null)
    /** [Glass.contrastSide]. */
    var contrastSide: Boolean? by mutableStateOf(null)
    val press = GlassPressSource()
    /** The element left composition: its layers may already be released. */
    var disposed = false
    var morph: GlassMorphHandle? = null
    /** The portal the element is composed in, null on the page. */
    var portal: GlassPortalEntry? = null
    /** The glass this lens lies on and looks through ([GlassWithin]); null for a lens on none, and for any other glass. */
    var within: GlassMorphHandle? by mutableStateOf(null)
    private var root: LayoutCoordinates? = null

    /** Where to draw: a morph's animated bounds while one runs, the laid-out bounds otherwise. */
    val drawn: Rect get() {
        val m = morph?.tracker?.shown ?: return bounds
        val r = root
        val origin = if (r != null && r.isAttached) r.positionInRoot() else Offset.Zero
        return m.translate(-origin)
    }

    /** Takes what the element looks like now; true when any of it is new. Unobserved: the element composes for its own reasons. */
    fun show(shape: Shape, style: GlassStyle, light: GlassLight, interaction: GlassInteraction?, state: LiquidGlassState,
             defaults: GlassDefaults, link: GlassAccessoryLink?, contrastSide: Boolean? = null): Boolean {
        val same = Snapshot.withoutReadObservation {
            this.shape == shape && this.style == style && this.light == light && this.interaction == interaction &&
                this.state === state && this.defaults == defaults && this.link === link &&
                this.contrastSide == contrastSide
        }
        this.shape = shape; this.style = style; this.light = light; this.interaction = interaction
        this.state = state; this.defaults = defaults; this.link = link
        this.contrastSide = contrastSide
        return !same
    }

    override fun place(root: LayoutCoordinates?, coordinates: LayoutCoordinates) {
        if (root == null || !root.isAttached || !coordinates.isAttached) return
        this.root = root
        val origin = root.localPositionOf(coordinates, Offset.Zero)
        val now = Rect(origin, Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()))
        val before = Snapshot.withoutReadObservation { bounds }
        bounds = now
        visible = coordinates.boundsInRoot().translate(-root.positionInRoot())
        if (!laidOut) {
            laidOut = true
            region?.overlay?.placeAgain()
        } else if (now.size != before.size) layout.measureAgain()
        else if (now != before) layout.placeAgain()
    }
}

/**
 * What is not glass in a bar that lies over the content, a title. It is laid out on the page, records its drawing into [picture]
 * and leaves it to the overlay, which draws glass over the whole page and would otherwise draw the content's glass over it.
 */
internal class GlassBarContentEntry(val picture: GraphicsLayer) : GlassLayer() {
    var bounds = Rect.Zero
        private set

    override fun place(root: LayoutCoordinates?, coordinates: LayoutCoordinates) {
        if (root == null || !root.isAttached || !coordinates.isAttached) return
        val now = Rect(root.localPositionOf(coordinates, Offset.Zero), coordinates.size.toSize())
        val before = bounds
        bounds = now
        if (!laidOut) {
            laidOut = true
            region?.overlay?.placeAgain()
        } else if (now.size != before.size) layout.measureAgain()
        else if (now != before) layout.placeAgain()
    }
}

/** What the overlay draws for something laid out on the page: a [glassEffect] element, a portal or a bar's content. */
internal abstract class GlassLayer : GlassPlaced {
    private var placedNow by mutableStateOf(false)
    override var placed: Boolean
        get() = placedNow
        set(value) {
            if (Snapshot.withoutReadObservation { placedNow } == value) return
            placedNow = value
            layout.placeAgain()
        }
    /** The theme this belongs to; null in a test that builds one by itself. */
    var region: GlassRegion? = null
    /** In a bar that lies over the content ([LocalGlassBar]). */
    var inBar = false
    /** The top bars it dissolves under ([dissolvesUnderTopBars]): those of the themes it is in. */
    var topBars: GlassTopBars? = null
    /** When it joined the region ([GlassRegion.add]). */
    var order = 0
    /** Placed at least once, so there is somewhere to draw it. */
    var laidOut = false
        protected set
    /** The overlay's layout of it. */
    val layout = GlassRelayout()
    /** What the overlay draws for it, for a portal over it to look through ([GlassPortalEntry.under]); used while there is one. */
    var own: GraphicsLayer? = null
    /** Goes up with everything the overlay composes this from. */
    var version = 0
        private set
    /** What the overlay composed for [version], kept so that a pass in which nothing changed composes nothing. */
    var composed: Pair<Int, @Composable () -> Unit>? = null

    /** Composed anew: the overlay follows in the frame that is being laid out, not the next. */
    fun changed() { version++; region?.overlay?.placeAgain() }

    /** [coordinates] of the element, in the theme's [root]. */
    abstract fun place(root: LayoutCoordinates?, coordinates: LayoutCoordinates)

    override fun placedAt(coordinates: LayoutCoordinates) = place(region?.root, coordinates)
}

/**
 * Draws the glass over the page. It composes and measures its layers while it is being placed, which is after the page:
 * what the page has just gained, moved or restyled is known by then, items a lazy list composed during its own layout
 * included, and is drawn on the same frame. What changes later in the pass reaches it through [GlassRegion.overlay].
 */
@Composable
private fun GlassOverlay(region: GlassRegion, modifier: Modifier) {
    SubcomposeLayout(modifier.relayoutBy(region.overlay)) { constraints ->
        layout(constraints.maxWidth, constraints.maxHeight) {
            val room = constraints.copy(minWidth = 0, minHeight = 0)
            val placeables = HashMap<Any, List<Placeable>>()
            // A portal may hold portals of its own, which join the order as it is composed.
            var order = region.drawOrder()
            while (true) {
                val waiting = order.filter { it !in placeables && isReady(it) }
                if (waiting.isEmpty()) break
                for (layer in waiting) placeables[layer] = compose(region, layer).map { it.measure(room) }
                order = region.drawOrder()
            }
            val top = order.indexOfLast { it is GlassPortalEntry && it.fillRoot }
            val drawn = ArrayList<GraphicsLayer>()
            order.forEachIndexed { i, layer ->
                if (layer is GlassPortalEntry && layer.fillRoot) {
                    layer.liesOver(drawn.toList())
                    layer.below = order.subList(0, i).mapNotNull { below -> (below as? GlassPortalEntry)?.takeIf { it.fillRoot } }
                }
                val placeable = placeables[layer]?.singleOrNull() ?: return@forEachIndexed
                val own = (layer as GlassLayer).own.takeIf { i < top }
                if (own != null) { placeable.placeWithLayer(0, 0, own); drawn += own } else placeable.place(0, 0)
            }
        }
    }
}

/** Glass in a portal is laid out by the overlay itself, so nothing can wait for its place. */
private fun isReady(layer: Any): Boolean = layer !is GlassOverlayEntry || layer.laidOut || layer.portal != null

private fun SubcomposeMeasureScope.compose(region: GlassRegion, layer: Any): List<androidx.compose.ui.layout.Measurable> {
    layer as GlassLayer
    val version = layer.version
    val content = layer.composed?.takeIf { it.first == version }?.second ?: composableOf(region, layer, version).also { layer.composed = version to it }
    return subcompose(layer, content)
}

private fun composableOf(region: GlassRegion, layer: GlassLayer, version: Int): @Composable () -> Unit = { KeepsLayersWhileLeaving(region) {
    layer.own = rememberGraphicsLayer()
    when (layer) {
        is GlassOverlayEntry -> CompositionLocalProvider(LocalGlassDefaults provides (layer.defaults ?: LocalGlassDefaults.current)) {
            OverlayGlass(region, layer, version)
        }
        is GlassPortalEntry -> PortalContent(region, layer, version)
        is GlassBarContentEntry -> BarContent(layer)
    }
} }

/** Draws what a bar recorded of its own content, where that is laid out. */
@Composable
private fun BarContent(entry: GlassBarContentEntry) = Box(
    Modifier.relayoutBy(entry.layout)
        .layout { measurable, _ ->
            val at = entry.bounds
            val w = at.width.roundToInt().coerceAtLeast(0)
            val h = at.height.roundToInt().coerceAtLeast(0)
            val placeable = measurable.measure(Constraints.fixed(w, h))
            layout(w, h) { entry.bounds.let { placeable.place(it.left.roundToInt(), it.top.roundToInt()) } }
        }
        .drawWithContent { if (entry.placed && !entry.picture.isReleased) drawLayer(entry.picture) },
)

/** Composed only for a new [version], and then never skipped, as [PortalContent]. */
@Suppress("UNUSED_PARAMETER")
@NonSkippableComposable
@Composable
private fun OverlayGlass(region: GlassRegion, entry: GlassOverlayEntry, version: Int) {
    val captureLayer = rememberGraphicsLayer()
    val initialSize = remember { Snapshot.withoutReadObservation { entry.drawn.size.roundToIntSize() } }
    PublishDrawn(entry.morph, captureLayer)
    val flashAlpha = remember { Animatable(1f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // The press flash is the small free control's; a surface of 160 dp and more has none (authored).
    val flashes = entry.interaction?.pressFlash == true && glassSizeMix(entry.drawn.width, entry.drawn.height, density.density) < 1f
    var lastAnimatedPress by remember { mutableIntStateOf(0) }
    val isNewPress = entry.press.pressCount != lastAnimatedPress && entry.press.isPressed
    LaunchedEffect(entry.press.pressCount) {
        if (entry.press.pressCount > 0 && flashes) {
            lastAnimatedPress = entry.press.pressCount
            flashAlpha.snapTo(128f / 255f)
            flashAlpha.animateTo(1f, animationSpec = tween(durationMillis = 50, easing = LinearEasing))
        }
    }
    val lifted = entry.press.isPressed || entry.press.moving
    DisposableEffect(region, entry, lifted) {
        if (lifted) region.lifted += entry
        onDispose { region.lifted -= entry }
    }
    val currentFlashAlpha = if (isNewPress && flashes) (128f / 255f) else flashAlpha.value


    // The page's glass: not a bar's, nor a dialog's, sheet's or menu's.
    val ofThePage = !entry.inBar && entry.portal?.root == null

    Box(
        Modifier
            .relayoutBy(entry.layout)
            // Before [layout], so it draws in the root's coordinates.
            .then(if (ofThePage) Modifier.dissolvesUnderTopBars(region, entry.topBars) { entry.drawn } else Modifier)
            .layout { measurable, _ ->
                val b = entry.drawn
                val w = b.width.roundToInt().coerceAtLeast(0)
                val h = b.height.roundToInt().coerceAtLeast(0)
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { entry.drawn.let { placeable.place(it.left.roundToInt(), it.top.roundToInt()) } }
            }
            .onGloballyPositioned { entry.morph?.drawn?.sourceCoordinates = it }
            // #107: an accessory whose bar's lens reaches over it keeps its own rendering in a layer the lens reads. So does
            // glass a lens lies on ([GlassMorphHandle.lenses]).
            .drawWithContent {
                val link = entry.link
                val lens = (entry.morph?.lenses ?: 0) > 0
                val linked = link != null && link.captured
                val keep = (linked || lens) && !entry.disposed && entry.placed && !captureLayer.isReleased
                if (keep) {
                    captureLayer.record { this@drawWithContent.drawContent() }
                }
                if (keep && link != null && linked) {
                    if (link.capture !== captureLayer) link.capture = captureLayer
                    val b = entry.drawn
                    val origin = Offset(b.left.roundToInt().toFloat(), b.top.roundToInt().toFloat())
                    if (link.captureOrigin != origin) link.captureOrigin = origin
                } else if (link != null && link.capture === captureLayer) link.capture = null
                if (keep) drawLayer(captureLayer) else drawContent()
            }
            .drawWithContent {
                val b = entry.drawn
                val v = if (b == entry.bounds) entry.visible else b
                if (entry.disposed || !entry.placed || b.width <= 0f || v.isEmpty) return@drawWithContent
                // Clip only where an ancestor cuts the element (a scrolled list): the glass's own
                // shadow reaches past its bounds and must not be cut elsewhere.
                if (v.left > b.left + .5f || v.top > b.top + .5f || v.right < b.right - .5f || v.bottom < b.bottom - .5f) {
                    clipRect(v.left - b.left, v.top - b.top, v.right - b.left, v.bottom - b.top) { this@drawWithContent.drawContent() }
                } else drawContent()
            }
            .liquidGlass(entry.state ?: region.state, entry.shape, entry.style, entry.light, interaction = entry.interaction,
                pressSource = entry.press, link = entry.link, through = entry.link?.barState ?: entry.within?.drawn,
                contrastSide = entry.contrastSide, initialSize = initialSize, picture = entry.morph)
            // A released layer is recycled for other content: drawing it could draw anything, even
            // the recording this overlay sits over, so a departed element's layer is never drawn.
            .drawWithContent {
                drawContent()
                if (!entry.disposed && !entry.foreground.isReleased) {
                    entry.foreground.alpha = currentFlashAlpha
                    drawLayer(entry.foreground)
                }
            },
    )
}

/** Watches the pointer without consuming it, so the element keeps its own clicks and scrolls. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.observePress(press: GlassPressSource) {
    awaitPointerEventScope {
        var start = Offset.Unspecified
        var hold: GlassHold? = null
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: continue
                if (change.pressed) {
                    if (!start.isSpecified) { start = change.position; hold = GlassHold(change.uptimeMillis, viewConfiguration) }
                    hold?.moved(change.uptimeMillis, (change.position - start).getDistance())
                    press.press(change.position, change.position - start)
                    // What lies on this glass has had the event by now, what lies around it has not.
                    val within = hold?.rested == true && awaitPointerEvent(PointerEventPass.Main).changes.any { it.id == change.id && it.isConsumed }
                    // After every node has had the event: a move another node consumed (a scroll took the gesture)
                    // ends the press without a ring.
                    val final = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == change.id }
                    if (final != null && final.pressed && final.isConsumed && !within && final.position != final.previousPosition) {
                        start = Offset.Unspecified
                        press.cancel()
                    }
                } else {
                    start = Offset.Unspecified
                    press.release()
                }

            }
        } finally {
            press.release()
        }
    }
}

/** Reduce Motion replaces any response with [GlassInteraction.ReducedMotion]: glow only, no elasticity (#196). */
internal fun glassResponseFor(reduceMotion: Boolean, response: GlassInteraction): GlassInteraction =
    if (reduceMotion) GlassInteraction.ReducedMotion else response

private val Offset.isSpecified: Boolean get() = this != Offset.Unspecified

internal object GlassWarnings {
    private var warned = false
    fun missingRoot() {
        if (warned) return
        warned = true
        println("LiquidGlass: glassEffect has no LiquidGlassTheme above it, so it draws a frosted stand-in. " +
            "Wrap the app in LiquidGlassTheme { ... } for real glass.")
    }
}
