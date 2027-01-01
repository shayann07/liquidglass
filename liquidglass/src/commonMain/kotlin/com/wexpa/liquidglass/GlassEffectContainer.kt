package com.wexpa.liquidglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.modifier.ModifierLocalModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * Groups glass so that nearby pieces merge, as SwiftUI's `GlassEffectContainer` does.
 *
 * Every [glassEffect] inside joins one body of glass: pieces within [spacing] of each other grow a
 * liquid neck and fuse, and part again as they move apart. Give pieces a [glassEffectID] in a shared
 * [GlassNamespace] and one that appears where another with the same id left morphs out of it.
 *
 * ```kotlin
 * val ns = rememberGlassNamespace()
 * GlassEffectContainer(spacing = 20.dp) {
 *     Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
 *         Icon(..., Modifier.size(44.dp).glassEffect().glassEffectID("edit", ns))
 *         if (expanded) Icon(..., Modifier.size(44.dp).glassEffect().glassEffectID("share", ns))
 *     }
 * }
 * ```
 *
 * The container draws all its pieces with one [glass]: the pieces' own variants are not mixed.
 * It is optional: glass outside a container works on its own. It needs a [LiquidGlassTheme] above it.
 *
 * @param spacing how close pieces must come to merge; [LiquidGlassTheme]'s default when unspecified.
 * @param glass what the merged body draws; [LiquidGlassTheme]'s default when null.
 */
@Composable
fun GlassEffectContainer(
    modifier: Modifier = Modifier,
    spacing: Dp = Dp.Unspecified,
    glass: Glass? = null,
    content: @Composable () -> Unit,
) {
    val defaults = LocalGlassDefaults.current
    val resolved = glass ?: defaults.glass
    val merge = if (spacing.isSpecified) spacing else defaults.containerSpacing
    GlassPortal(modifier) { state ->
        val style = resolved.styleInTheme(defaults.dark)
        if (style == null) {
            Box { content() }
        } else {
            LiquidGlassContainer(state, style = style, light = resolved.light(defaults.dark), mergeDistance = merge) {
                val scope = this
                CompositionLocalProvider(LocalGlassMembership provides GlassMembership(GlassInkGround(style, state, defaults.dark)) { shape, morph -> with(scope) { Modifier.glassMember(shape, morph) } }) {
                    content()
                }
            }
        }
    }
}

/**
 * Names this piece of glass for morphing, as SwiftUI's `glassEffectID(_:in:)` does: when a piece with
 * this [id] appears in [namespace] where another with the same id was, it grows out of the old one's
 * outline instead of popping in. Use it inside a [GlassEffectContainer], after [glassEffect].
 */
fun Modifier.glassEffectID(id: Any, namespace: GlassNamespace): Modifier = composed {
    val tracked = remember(id, namespace) { MorphTracker(id, namespace) }
    DisposableEffect(tracked) { onDispose { tracked.leave() } }
    LaunchedEffect(tracked) { tracked.run() }
    then(GlassIdElement(tracked)).onGloballyPositioned { tracked.arrive(it) }
}

/** Hands the morph to the [glassEffect] to its left, through the modifier local that one provides. */
private data class GlassIdElement(val tracker: MorphTracker) : ModifierNodeElement<GlassIdNode>() {
    override fun create() = GlassIdNode(tracker)
    override fun update(node: GlassIdNode) { node.tracker = tracker; node.link() }
}

private class GlassIdNode(var tracker: MorphTracker) : Modifier.Node(), ModifierLocalModifierNode {
    override fun onAttach() = link()
    fun link() { if (isAttached) ModifierLocalGlassMorph.current?.tracker = tracker }
}

/** Where pieces of glass with a [glassEffectID] were last seen, so that the next one morphs out of it. */
@Stable
class GlassNamespace internal constructor() {
    internal val lastSeen = mutableStateMapOf<Any, Rect>()
}

/** A namespace for [glassEffectID], remembered for this composition. */
@Composable
fun rememberGlassNamespace(): GlassNamespace = remember { GlassNamespace() }

// ---- Internals ------------------------------------------------------------------------------------

/** Inside a container, [glassEffect] registers a [member] of the merged body, made of [ground], instead of drawing its own glass. */
internal class GlassMembership(val ground: GlassInkGround, val member: (shape: Shape, morph: GlassMorphHandle) -> Modifier)
internal val LocalGlassMembership = staticCompositionLocalOf<GlassMembership?> { null }

/**
 * How a [glassEffect] is reached by what is to its right in the chain and by what it contains: by [glassEffectID], which
 * names it, and by a lens lying on it, which looks through it ([GlassWithin]).
 */
@Stable
internal class GlassMorphHandle(
    /** A tab bar's: only the ink on it asks for it ([GlassForeground]); glass and lenses in its tabs find none. */
    val inkOnly: Boolean = false,
) {
    var tracker: MorphTracker? by mutableStateOf(null)
    /**
     * This element as it is drawn, its glass and the content on it: what a lens inside it looks through. A lens draws
     * nothing where it is laid out, so it is never in the recording of what it samples. Recorded only while [lenses] > 0.
     */
    val drawn = LiquidGlassState(Color.Transparent, 0f, 0f, 0f, 1f)
    /** How many lenses look through this element now. */
    var lenses by mutableIntStateOf(0)
    /**
     * The page with this element's glass on it, in the page's coordinates, without the content on the glass: what a control
     * lying on this glass bends at its rim ([LiquidGlassState.liesOn]). Recorded only while [glassOnIt] > 0; null until then.
     */
    var picture: androidx.compose.ui.graphics.layer.GraphicsLayer? by mutableStateOf(null)
    /** Whether this element is under way with the glass lying on it, as a sheet that slides in, and where it was drawn on the page. */
    var travels = false
    var at = Offset.Zero
    /** How many glass elements lie on this one now, lenses apart. */
    var glassOnIt by mutableIntStateOf(0)

    /** What the ink on this glass is judged by ([GlassForeground]); null on glass that is none, such as a lens in a container. */
    var ground: GlassInkGround? by mutableStateOf(null)
        private set
    /** The registered element that is drawn by the overlay; null for glass drawn in place. */
    var entry: GlassOverlayEntry? = null
    var portal: GlassPortalEntry? = null
    /** Where a member of a container or a tab bar is, which has neither [entry] nor a place in [drawn]; kept only for [LocalGlassAdaptiveForeground]. */
    var place: LayoutCoordinates? = null
    /** The colours of the content on it, one decision for all of it; made when the first [GlassForeground] asks. */
    val ink: GlassInk by lazy(LazyThreadSafetyMode.NONE) { GlassInk() }
    /** For the ink on a tab bar's selection: what it follows while the selection is raised. */
    var raise: GlassInkRaise? = null

    /** Unobserved: the element composes for its own reasons. */
    fun madeOf(next: GlassInkGround?) = Snapshot.withoutReadObservation { if (ground != next) ground = next }

    /** Where it is drawn, in the page's coordinates; null before it is laid out. */
    fun boundsOnPage(region: GlassRegion): Rect? {
        entry?.let { return if (it.laidOut && it.placed && !it.disposed) it.drawn else null }
        val root = region.root?.takeIf { it.isAttached } ?: return null
        val own = (place ?: drawn.sourceCoordinates)?.takeIf { it.isAttached } ?: return null
        return root.localBoundingBoxOf(own, clipBounds = false)
    }
}
internal val ModifierLocalGlassMorph = androidx.compose.ui.modifier.modifierLocalOf<GlassMorphHandle?> { null }

@Stable
internal class MorphTracker(private val id: Any, private val namespace: GlassNamespace) {
    /** The bounds to draw, in root coordinates: animated from where this id was last seen. */
    var shown: Rect? by mutableStateOf(null)
    private var target: Rect? by mutableStateOf(null)

    fun arrive(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        target = coordinates.boundsInRoot()
    }

    fun leave() { (target ?: shown)?.let { namespace.lastSeen[id] = it } }

    suspend fun run() {
        val start = namespace.lastSeen.remove(id)
        // Wait for the first placement, without spinning.
        val end = androidx.compose.runtime.snapshotFlow { target }.first { it != null }!!
        if (start == null || start == end) { shown = end; return }
        val anim = Animatable(start, Rect.VectorConverter)
        anim.animateTo(end, GlassSteadySpec(spring(dampingRatio = .8f, stiffness = Spring.StiffnessMediumLow))) { shown = value }
        shown = null
    }
}

/**
 * Composes [content] in the [LiquidGlassTheme]'s overlay, above the recorded screen, at the place this
 * call lays out: for glass that draws itself from the recording (a tab bar, a container), so that it
 * is never part of what it samples. Layout, size and composition locals are this call site's.
 * Without a theme the content is composed in place over an empty backdrop, so it draws its fallback.
 */
@Composable
internal fun GlassPortal(modifier: Modifier, aboveLink: GlassAccessoryLink? = null, belowLink: GlassAccessoryLink? = null,
                         content: @Composable (LiquidGlassState) -> Unit) {
    val region = LocalGlassRegion.current
    if (region == null) {
        GlassWarnings.missingRoot()
        val orphan = rememberLiquidGlassState()
        Box(modifier) { content(orphan) }
        return
    }
    val entry = remember(region) { GlassPortalEntry().also { it.region = region } }
    entry.inBar = LocalGlassBar.current
    entry.topBars = LocalGlassTopBars.current
    entry.aboveLink = aboveLink
    entry.belowLink = belowLink
    val parent = LocalGlassPortal.current
    entry.parent = parent
    // It may lie on other glass: a segmented control on a sheet or a card.
    val state = rememberStateOnGlass(region.rememberStateFor(LocalGlassDefaults.current), parent)
    PublishPortal(region, entry, state, content)
    Layout(GlassLiesOn(state).then(if (parent != null) GlassInside else Modifier).then(modifier).tracksPlacement(entry).onGloballyPositioned { entry.place(region.root, it) }.relayoutBy(entry.site)) { _, constraints ->
        entry.offer(constraints)
        val s = entry.size
        layout(constraints.constrainWidth(s.width), constraints.constrainHeight(s.height)) {}
    }
}

/** Hands the overlay what [entry] shows, in the frame it is composed in, for as long as this call stays. */
@Composable
private fun PublishPortal(region: GlassRegion, entry: GlassPortalEntry, state: LiquidGlassState,
                          content: @Composable (LiquidGlassState) -> Unit) {
    entry.context = rememberCompositionContext()
    val changed = entry.show(state, currentCompositionLocalContext, content)
    if (changed) SideEffect { entry.changed() }
    DisposableEffect(region, entry) {
        region.add(entry)
        onDispose { region.remove(entry) }
    }
}

@Stable
internal class GlassPortalEntry : GlassLayer() {
    /** The call site's layout, which takes the size the overlay measures. */
    val site = GlassRelayout()
    var constraints by mutableStateOf(Constraints())
    var position by mutableStateOf(IntOffset.Zero)
    var size by mutableStateOf(IntSize.Zero)
    /** Only told apart: the content gets its locals through [context]. */
    var locals: CompositionLocalContext? by mutableStateOf(null)
    /**
     * The call site's composition, of which the content is a child wherever it is drawn. With the overlay for its parent, Compose composed it once more after
     * the call that shows it had gone, and `if (name != null) AlertDialog { Text(name!!) }` crashed as the app set `name` to null.
     */
    var context: CompositionContext? by mutableStateOf(null)
    var state: LiquidGlassState? by mutableStateOf(null)
    var content: @Composable (LiquidGlassState) -> Unit by mutableStateOf({})
    /** Draw just above the glass that publishes this link, instead of in composition order (#107). */
    var aboveLink: GlassAccessoryLink? by mutableStateOf(null)
    /** Draw just below the glass that publishes this link: a tab bar under its own button, whichever was composed first. */
    var belowLink: GlassAccessoryLink? by mutableStateOf(null)
    /** Fill the theme's root instead of taking the call site's place (dialogs, sheets, menus). */
    var fillRoot = false
    /** The portal this one is composed in, null on the page. */
    var parent: GlassPortalEntry? = null
    /** The dialog, sheet or menu this is or is in, null on the page. */
    val root: GlassPortalEntry? get() = if (fillRoot) this else parent?.root

    /** What the overlay draws under this one over the page: glass on the page, bars, a sheet this menu was opened on. */
    var under: List<GraphicsLayer> by mutableStateOf(emptyList())
        private set
    /** The page with [under] and the [GlassStack]'s own scrim on it: what this portal's glass looks through. Null while there is nothing on the page. */
    var ground: GraphicsLayer? by mutableStateOf(null)
    /** What glass in this portal looks through instead of the bare page. */
    val backdrop: GraphicsLayer? get() = root?.ground?.takeIf { !it.isReleased }

    /** What this portal draws before its first glass: its scrim. Empty while it draws none. */
    var ownScrims: () -> List<GraphicsLayer> = { emptyList() }
    /** The dialogs, sheets and menus below this one, lowest first. */
    var below: List<GlassPortalEntry> = emptyList()
    /** All that lies on the page under this portal's glass, but for other glass. */
    fun scrims(): List<GraphicsLayer> = root?.let { root -> (root.below + root).flatMap { it.scrimsNow() } }.orEmpty()
    /** This portal's own part of them. */
    fun scrimsNow(): List<GraphicsLayer> = ownScrims().filter { !it.isReleased }

    fun liesOver(layers: List<GraphicsLayer>) {
        if (Snapshot.withoutReadObservation { under } != layers) under = layers
    }

    /** Takes what the call site composes now; true when any of it is new. */
    fun show(state: LiquidGlassState, locals: CompositionLocalContext, content: @Composable (LiquidGlassState) -> Unit): Boolean {
        val same = Snapshot.withoutReadObservation { this.state === state && this.locals === locals && this.content === content }
        this.state = state; this.locals = locals; this.content = content
        return !same
    }

    /** The call site was measured with [next]. */
    fun offer(next: Constraints) {
        if (Snapshot.withoutReadObservation { constraints } == next) return
        constraints = next
        layout.measureAgain()
    }

    /** The overlay measured the content at [next]. */
    fun measured(next: IntSize) {
        if (Snapshot.withoutReadObservation { size } == next) return
        size = next
        site.measureAgain()
    }

    override fun place(root: LayoutCoordinates?, coordinates: LayoutCoordinates) {
        if (root == null || !root.isAttached || !coordinates.isAttached) return
        val p = root.localPositionOf(coordinates, androidx.compose.ui.geometry.Offset.Zero)
        val next = IntOffset(p.x.roundToInt(), p.y.roundToInt())
        laidOut = true
        if (Snapshot.withoutReadObservation { position } == next) return
        position = next
        layout.placeAgain()
    }
}

/** The overlay's half of [GlassPortal]: measures the content with the placeholder's constraints. Composed only for a new [version],
 *  and then never skipped: Compose does not compare a parameter that is not used, and left an open menu in the old theme for a frame. */
@Suppress("UNUSED_PARAMETER")
@NonSkippableComposable
@Composable
internal fun PortalContent(region: GlassRegion, entry: GlassPortalEntry, version: Int) {
    val context = entry.context ?: return
    // The slot's own applier: what is composed under the call site becomes the slot's layout, here, where nothing else is emitted.
    val applier = currentComposer.applier
    val own = remember(context) { PortalComposition(Composition(applier, context)) }
    // As the slot is applied, so that its layout is there when the overlay measures it.
    SideEffect { own.composition.setContent { PortalLayout(region, entry) } }
}

/** Ends the content's composition with the slot it is in. */
private class PortalComposition(val composition: Composition) : RememberObserver {
    override fun onRemembered() {}
    override fun onAbandoned() = composition.dispose()
    override fun onForgotten() = composition.dispose()
}

@NonSkippableComposable
@Composable
private fun PortalLayout(region: GlassRegion, entry: GlassPortalEntry) {
    // The overlay is not recorded, so glass composed here draws in place (see glassEffect).
    CompositionLocalProvider(LocalGlassPortal provides entry) {
        // Laid out over the whole overlay and placed where the call site is, so that touches reach it.
        // A container or a segmented control on the page dissolves under a top bar as the page's other glass does.
        val ofThePage = !entry.inBar && entry.root == null
        Layout(content = { KeepsLayersWhileLeaving(region) { entry.content(entry.state ?: region.state) } }, modifier = Modifier.relayoutBy(entry.layout)
            .then(if (ofThePage) Modifier.dissolvesUnderTopBars(region, entry.topBars) { Rect(entry.position.toOffset(), entry.size.toSize()) } else Modifier)
        ) { measurables, overlay ->
            if (entry.fillRoot) {
                val all = measurables.map { it.measure(Constraints.fixed(overlay.maxWidth, overlay.maxHeight)) }
                return@Layout layout(overlay.maxWidth, overlay.maxHeight) { all.forEach { it.place(0, 0) } }
            }
            val placeables = measurables.map { it.measure(entry.constraints) }
            val w = placeables.maxOfOrNull { it.width } ?: 0
            val h = placeables.maxOfOrNull { it.height } ?: 0
            entry.measured(IntSize(w, h))
            layout(overlay.maxWidth, overlay.maxHeight) {
                val p = entry.position
                if (entry.placed) placeables.forEach { it.place(p.x, p.y) }
            }
        }
    }
}

/** The portal this is composed in, null on the page. Inside one, glass draws in place, since nothing there is recorded. */
internal val LocalGlassPortal = staticCompositionLocalOf<GlassPortalEntry?> { null }

/**
 * Composes [content] above everything under the [LiquidGlassTheme], filling its root: the place for a
 * dialog, a sheet or a menu. Glass in it refracts everything behind it, in the same window: the screen, the glass on
 * it, an overlay opened before this one, and what [content] lays out before its first glass. So put a scrim beside the
 * glass and before it; glass inside the scrim's own layout does not see the scrim. Without a theme the content is composed in place.
 */
@Composable
fun GlassOverlay(content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    val region = LocalGlassRegion.current
    if (region == null) {
        Box(Modifier.fillMaxSize(), content = content)
        return
    }
    val entry = remember(region) { GlassPortalEntry().also { it.region = region; it.fillRoot = true } }
    entry.parent = LocalGlassPortal.current
    PublishPortal(region, entry, region.rememberStateFor(LocalGlassDefaults.current)) { GlassStack(entry, it, content) }
}
