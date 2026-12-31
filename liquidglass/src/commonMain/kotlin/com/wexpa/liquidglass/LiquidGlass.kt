package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sign

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.roundToIntSize

/** A page's recording, the picture that stands for it while a lens travels, and what makes that ([GlassOnce]). */
internal data class GlassKeptPage(val layer: GraphicsLayer, val picture: GraphicsLayer, val once: GlassOnce)

/**
 * Shared state linking a backdrop to the glass panels drawn over it.
 *
 * One state serves any number of panels: the backdrop is recorded once per frame and each
 * panel samples the region beneath itself out of that single recording.
 */
@Stable
internal class LiquidGlassState(
    /**
     * The opaque colour behind the recorded backdrop.
     *
     * A backdrop layer is transparent wherever the recorded subtree painted nothing, and the
     * glass has to reconstruct what a viewer actually sees there, which is this colour showing
     * through. Getting it wrong is visible: too dark and the panels grow a black halo, too
     * light and they bloom.
     */
    internal val background: Color,
    /**
     * How far elements that allow it should invert light/dark, 0 to 1.
     *
     * Apple treats this as one decision per element rather than a per-pixel one, because
     * symbols and labels drawn *on* the glass flip in lockstep with it, and a fragment shader
     * behind them cannot reach them. So the app decides — from whatever it knows about its own
     * backdrop — and hands the same number to the glass and to its content. A permanently dark
     * app leaves it at 0 and nothing ever flips.
     */
    val inversion: Float,
    /**
     * Reduce Transparency, 0 to 1.
     *
     * Android has no system setting for this — iOS does, and Apple's material honours it — so
     * it is whatever in-app control the app exposes. It raises the material's opacity rather
     * than switching it off, which keeps the shape and the edge lighting for anyone who wants
     * to keep seeing them.
     */
    val frost: Float,
    /**
     * Increase Contrast, 0 to 1.
     *
     * The material goes predominantly black or white with a contrasting border: the side the content on
     * the glass was coloured for, never the page's ([glassContrastSolid]).
     */
    val contrast: Float,
    /**
     * The fraction of full resolution the material is rendered at, 0.25 to 1.
     *
     * The shader is evaluated once per pixel of a padded layer per panel per frame, so this is
     * the one knob that changes the cost by a large factor rather than a small one: at 0.7 the
     * shader touches half as many pixels. The result is scaled back up, so geometry, position
     * and colour are unaffected; what is lost is fine detail in the rim, which is exactly the
     * part of this material worth having. Measure before lowering it.
     *
     * 1 renders at full resolution and is the default, because a library should not quietly
     * trade away its own signature.
     */
    val renderScale: Float,
    /** The page's own state, for glass that may lie on other glass ([rememberStateOnGlass]); null for a state that is recorded into. */
    private val page: LiquidGlassState? = null,
    /** The portal this state's glass is in, null on the page. */
    private val portal: GlassPortalEntry? = null,
) {
    /** The glass this state's glass lies on ([GlassLiesOn]): its picture stands in for the page's while there is one. */
    internal var liesOn: GlassMorphHandle? by mutableStateOf(null)

    /** The lens this state is for, if any. */
    internal var lens: GlassOverlayEntry? = null

    internal val inPortal: Boolean get() = portal != null

    /** Whether this state's glass is in a dialog, sheet, menu or tooltip, which lies over the whole page, and not in a bar on it. */
    internal val inOpenPanel: Boolean get() = portal?.root != null

    /** Whether this state's glass lies on glass over the page, as on a sheet. */
    internal val onPanel: Boolean get() = portal != null && liesOn != null

    /** What lies under [portal]. [GlassStack] does not know a lens that lies on no glass and may have recorded it there, so such a lens looks at the bare page. */
    private val ground: GraphicsLayer? get() = if (lens != null && lens?.within == null) null else portal?.backdrop

    private var ownLayer: GraphicsLayer? by mutableStateOf(null)
    private var ownCoordinates: LayoutCoordinates? by mutableStateOf(null)
    private var ownSize: Size by mutableStateOf(Size.Zero)
    private var ownAdaptive: GlassAdaptiveScale? by mutableStateOf(null)

    internal var layer: GraphicsLayer?
        get() = if (page == null) ownLayer else liesOn?.picture?.takeIf { !it.isReleased } ?: ground ?: page.layer
        set(value) { ownLayer = value }
    /** A picture and a portal's ground are recorded in the page's coordinates, so these are the page's either way. */
    internal var sourceCoordinates: LayoutCoordinates?
        get() = if (page == null) ownCoordinates else page.sourceCoordinates
        set(value) { ownCoordinates = value }
    internal var sourceSize: Size
        get() = if (page == null) ownSize else page.sourceSize
        set(value) { ownSize = value }

    private var ownKept: GlassKeptPage? by mutableStateOf(null)

    /**
     * The recording and the kept picture of it while a lens travels ([GlassOnce]). Set when the page is first drawn and left there: written when a lens
     * sets out or arrives, while the page is drawn, it had all the glass that reads it drawn a second time in the next frame.
     */
    internal var kept: GlassKeptPage?
        get() = if (!glassPiecesStand && !keepsPage) null else if (page == null) ownKept else page.kept
        set(value) { if (value != ownKept) ownKept = value }

    /** Whether the page is drawn from its picture at any time, not only while a lens travels ([GlassAdaptiveScale.slow]). */
    internal val keepsPage: Boolean get() = glassEffectsKeepOneArea && glassPiecesKept && adaptive?.slow == true

    /** The kept picture of [source], or [source] where there is none: it may be other glass, or what lies under a portal. */
    internal fun standsFor(source: GraphicsLayer): GraphicsLayer = keptOf(source)?.picture ?: source

    internal fun keptOf(source: GraphicsLayer): GlassKeptPage? = kept?.takeIf { it.layer === source && !it.picture.isReleased }

    /** What the theme adapts its render scale by; null for glass outside a theme, which never adapts. */
    internal var adaptive: GlassAdaptiveScale?
        get() = if (page == null) ownAdaptive else page.adaptive
        set(value) { ownAdaptive = value }

    /**
     * [renderScale] times the adaptive factor, never below the renderer's floor. Read while drawing: a step only draws the
     * glass again, where a new state would compose everything that holds one.
     */
    internal val drawScale: Float get() {
        val factor = adaptive?.factor ?: 1f
        return if (factor < 1f) (renderScale * factor).coerceIn(0.25f, 1f) else renderScale
    }

    /** [drawScale] for glass that has not changed since it was drawn last ([GlassAdaptiveScale.standing]). */
    internal val standScale: Float get() {
        val factor = adaptive?.standing ?: 1f
        return if (factor < 1f) (renderScale * factor).coerceIn(0.25f, 1f) else renderScale
    }

    /** True once a backdrop has been recorded and panels can sample it. */
    val isReady: Boolean get() = layer != null && sourceSize != Size.Zero
}

@Composable
internal fun rememberLiquidGlassState(
    background: Color = Color.Black,
    inversion: Float = 0f,
    frost: Float = 0f,
    contrast: Float = 0f,
    renderScale: Float = 1f,
): LiquidGlassState = remember(background, inversion, frost, contrast, renderScale) {
    LiquidGlassState(background, inversion, frost, contrast, renderScale)
}

/**
 * [page]'s settings and recording, for glass that may lie on other glass (a button on a card or a sheet) or in [portal].
 * It looks through that glass's picture once [GlassLiesOn] has found it, else through what lies under the portal
 * ([GlassPortalEntry.ground]), else at the bare page. All are read while drawing, so they are used on the first frame.
 */
@Composable
internal fun rememberStateOnGlass(page: LiquidGlassState, portal: GlassPortalEntry?): LiquidGlassState = remember(page, portal) {
    LiquidGlassState(page.background, page.inversion, page.frost, page.contrast, page.renderScale, page, portal)
}

/**
 * Marks this content as the backdrop that glass panels refract.
 *
 * The content is recorded into a layer and then drawn from it, so it is rasterised once and
 * read many times. Put this on the thing the glass floats over — usually the scrolling body —
 * and not on an ancestor that also contains the glass, or the panel would sample itself.
 */
internal fun Modifier.liquidGlassSource(
    state: LiquidGlassState,
    /** Other states that read this same recording (a [GlassRegion]'s per-setting views). */
    mirrors: () -> Iterable<LiquidGlassState> = { emptyList() },
    /** Drawn from a kept picture while a lens travels: for a page, which fills its place and is large. */
    keeps: Boolean = false,
): Modifier = composed {
    val layer = rememberGraphicsLayer()
    val keptLayer = rememberGraphicsLayer()
    val kept = remember { GlassOnce() }
    this
        .onGloballyPositioned { coords ->
            val size = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            state.sourceCoordinates = coords
            state.sourceSize = size
            for (m in mirrors()) { m.sourceCoordinates = coords; m.sourceSize = size }
        }
        // A page in a layer of its own is recorded when something on it has changed. In its parent's it was recorded with every step of whatever moved over
        // it, a sheet for one, and all the glass on it had to be worked out again.
        // The frame begins outside of it: within, one in which only the glass over the page changed would not count, and that glass would keep old pictures.
        .drawWithContent { beginGlassFrame(); drawContent() }
        .then(if (keeps && glassPiecesKept) Modifier.graphicsLayer() else Modifier)
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            state.layer = layer
            for (m in mirrors()) m.layer = layer
            val page = if (keeps && glassPiecesKept) GlassKeptPage(layer, keptLayer, kept) else null
            state.kept = page
            for (m in mirrors()) m.kept = page
            if (page != null && (glassPiecesStand || state.keepsPage)) {
                kept.record(keptLayer, layer, layer.size, follows = layer, ages = true)
                drawLayer(keptLayer)
                // What the page draws past its own edges is not in the picture.
                clipRect(clipOp = ClipOp.Difference) { drawLayer(layer) }
            } else drawLayer(layer)
        }
}

/**
 * The style of glass that is given none: light regular glass on the rim [GlassStyle] has by default. [Glass.Regular], which [glassEffect] draws, has the
 * measured rim instead.
 */
internal val DefaultGlassStyle: GlassStyle by lazy {
    GlassStyle().withInterior(GlassSurface.Control.interior(dark = false, GlassMaterial.DEFAULT_TINT_AMOUNT), dark = false)
}

/**
 * Draws this element as a piece of glass over the backdrop registered in [state].
 *
 * Where the platform can run the shader the panel is a real optical element: the backdrop is
 * blurred, bent through the bevel, tinted against its own brightness, and lit. Where it
 * cannot — see [LiquidGlassSupport] — it degrades to a plain surface with the tint and an
 * edge, which is a plainer material rather than a broken one.
 */
// Reads LiquidGlassDiagnostics, which is off by default: with no rig running, debugCoverage is 0 and the
// pad is the style's own, so this path is exactly the production one.
@OptIn(LiquidGlassDiagnosticApi::class)
internal fun Modifier.liquidGlass(
    state: LiquidGlassState,
    shape: Shape = RectangleShape,
    style: GlassStyle = DefaultGlassStyle,
    light: GlassLight = GlassLight.Default,
    /**
     * Whether the element responds to touch. Opt-in, as Apple makes it: the response is strong
     * enough that applying it to everything would be noise. See [GlassInteraction].
     */
    interaction: GlassInteraction? = null,
    /**
     * Whether the material is present, 0 to 1, for materialising in and out.
     *
     * Apple: "instead of fading, Liquid Glass objects materialize in and out by gradually
     * modulating the light bending and lensing", and the UIKit guidance is to prefer setting
     * the effect over setting alpha. Drive this instead of `alpha` and the element arrives by
     * becoming glass rather than by becoming opaque.
     */
    materialize: Float = 1f,
    /**
     * Drive the press from outside instead of letting this element watch its own pointer.
     *
     * For when another node owns the gesture — an indicator inside a bar that the bar drags.
     * See [GlassPressSource].
     */
    pressSource: GlassPressSource? = null,
    /**
     * Draw this element's content *inside* the glass rather than on top of it.
     *
     * Normally content sits on the material: labels on a button, icons on a bar. Some content
     * is the material's subject instead — what a magnifier is held over, the symbol a slider
     * knob carries, the tab a selection lens has slid across — and that content has to be
     * bent, colour-split and lit along with everything else the glass shows. Apple's tab bar
     * does exactly this: as the selection indicator crosses a symbol, the symbol is seen
     * through the lens, and its edges fringe where the rim refracts them.
     *
     * With this on, the content gets its own pass through the same distance field, bevel and
     * dispersion the backdrop goes through, and is drawn over the material: bent and
     * colour-split where the rim refracts it, clipped to the shape, and otherwise untouched —
     * the glass dims what is behind it, not what is printed inside it, which is what the
     * reference shows. Anything positioned outside the shape simply is not seen, which is what
     * lets a lens carry a copy of a whole row and show only the part it is over.
     *
     * Where the shader cannot run the content is drawn on top instead, as it always was.
     */
    refractContent: Boolean = false,
    /**
     * Glass this element looks *through*.
     *
     * A panel normally sees only the backdrop. A panel that sits on top of other glass — a
     * selection lens on a tab bar — sees that glass too, and on iOS what reaches the eye has
     * already been through it: the lens's interior reads as the bar does, and its rim bends the
     * bar's own edge. Record the intervening glass with [liquidGlassSource] into a second state
     * and pass it here, and it is composited over the backdrop before this panel's shader runs.
     *
     * The element must not be inside that source's subtree, or it would sample itself.
     */
    through: LiquidGlassState? = null,
    /**
     * Another rounded rect that this element's outline **fuses** with, in this element's own
     * coordinates.
     *
     * Not a union: where the two outlines cross, the silhouette bows out to meet the other
     * shape instead of making a crease, and it is one surface from there on — the bevel, the
     * rim and the refraction all follow the fused outline. iOS 27's tab bar does this with its
     * selection lens, which is proud of the bar; measured on the reference, the bar's edge sits
     * 12 px above both outlines where they cross and rejoins the flat run about 40 px away.
     *
     * Costs the closed-form normal, which cannot describe a fused outline, so the shader
     * differences the field instead. Null leaves the outline alone.
     */
    fuse: GlassFuse? = null,
    /**
     * How far the measured edge lens has formed, 0 to 1.
     *
     * On iOS 27 the fold at a cover sheet's edge is not a fixed property of the edge: it is
     * absent for the first ~117 dp of a tracked pull, fully formed after, and never shown on a
     * committed animation or on chrome at rest, which draw only a shallow ring at the edge. So
     * the default is 0. A host tracking a drag drives it from the pull
     * ([GlassMaterial.lensFormation]) and animates it back to 0 on release. Ignored by the
     * legacy profile.
     */
    lensFormation: Float = 0f,
    /**
     * Publishes this element's animated press and pull to a neighbour that fuses with it: pass the
     * same link to [GlassTabBarAccessory.link] and the bar's outline follows the button as it is
     * pressed and pulled away. Drawing only.
     */
    link: GlassAccessoryLink? = null,
    /** See [liquidGlassCore]. */
    contrastSide: Boolean? = null,
    /** The size it is about to be laid out at, where the caller knows: an outline drawn from a path has it on the first frame. */
    initialSize: IntSize = IntSize.Zero,
    /** Takes a picture of this glass on its page while other glass lies on it ([GlassMorphHandle.picture]). */
    picture: GlassMorphHandle? = null,
): Modifier = liquidGlassCore(
    state = state,
    shape = shape,
    style = style,
    light = light,
    interaction = interaction,
    materialize = materialize,
    pressSource = pressSource,
    refractContent = refractContent,
    through = through,
    fuse = fuse,
    lensFormation = lensFormation,
    body = null,
    endpointComposite = false,
    materialDrawing = link?.drawing,
    clipThroughToBounds = through != null && link?.barState === through,
    neckLink = link,
    contrastSide = contrastSide,
    initialSize = initialSize,
    picture = picture,
    lent = { link?.captured == true || (picture?.lenses ?: 0) > 0 },
)

/**
 * The material, with the two V3 controls the public modifier does not expose.
 *
 * [body] replaces the shape's outline with the deforming two-disk body of [GlassBody]: coverage,
 * normal, curvature and the optical band all come from it, so the aperture really changes rather
 * than a finished picture being stretched.
 *
 * [endpointComposite] turns the two passes into the exact endpoint compositor of `V3-MODEL.md`
 * section 8. The material emits the opaque endpoint `B1`, the content pass emits the selected ink
 * premultiplied and unmasked, the two are composed once in an offscreen layer, and the result is
 * multiplied by aperture coverage. That is `(m C1, m)`, whose ordinary source-over onto the `C0`
 * already on the canvas is `C = (1-m) C0 + m C1` exactly. The alternative, mixing ink alone and
 * alpha-overing it on separately mixed material, is off by `m (1-m) (a1 - a0) (B1 - B0)`, which
 * is largest precisely at a moving rim.
 *
 * Both are internal because they are one component's contract, not a general drawing API yet.
 */
@OptIn(LiquidGlassDiagnosticApi::class)
internal fun Modifier.liquidGlassCore(
    state: LiquidGlassState,
    shape: Shape,
    style: GlassStyle,
    light: GlassLight,
    interaction: GlassInteraction?,
    materialize: Float,
    pressSource: GlassPressSource?,
    refractContent: Boolean,
    through: LiquidGlassState?,
    fuse: GlassFuse?,
    lensFormation: Float,
    /** The content pass's own [GlassStyle.foldAtCorners]; NaN follows the style (#94). */
    inkFoldCorners: Float = Float.NaN,
    initialSize: IntSize = IntSize.Zero,
    /** A touch amount the caller holds at [touchGlowAt], apart from the press (#236); the larger of the two is drawn. */
    touchGlow: Float = 0f,
    touchGlowAt: Offset = Offset.Zero,
    body: GlassBody?,
    /**
     * The pose body, when this selector uses the 2D deforming shape rather than the two-disk
     * one. It takes precedence over [body]: they are two descriptions of the same thing and
     * stacking them would be the competing-transform mistake the parity brief's section 12 warns
     * against.
     */
    poseBody: GlassPoseRender? = null,
    /** Where [poseBody] is while it is a plain capsule, in the element's px: a style that is only a colour is then drawn as one. */
    resting: Rect? = null,
    endpointComposite: Boolean,
    packedEndpoint: Boolean = false,
    /** Optional shared drawing state for navigation's ordinary/selected ink. */
    materialDrawing: GlassMaterialDrawingState? = null,
    /** Navigation inset tint is confined to this underlying material's actual shape. */
    tintWithinThrough: GlassMaterialDrawingState? = null,
    /** What `GlassTabBarStyle.Calm()`'s bars have over their material; null is none. */
    barLight: GlassBarLight? = null,
    /** The shadow's shape for light `GlassTabBarStyle.Calm()`'s held lens (#104); null keeps the offset rounded rectangle. */
    shadowRing: GlassShadowRing? = null,
    /** Exclude the linked accessory silhouette from its own sampled bar recording. */
    clipThroughToBounds: Boolean = false,
    /** The link of a bar that reaches for this glass through a neck ([GlassAccessoryLink.neck]); null is none. */
    neckLink: GlassAccessoryLink? = null,
    /** Broad mid-tone & light-page content lift for the dark Calm held lens (#72/#192), as a weight from 0 (off) to 1;
     * internal. The tab bar passes how far a hold has formed its selector, so a tap in transit, whose lens also takes
     * part of the held style, keeps the tone it had before the lift (docs/1 taps read 8-22 levels over iOS with it). */
    broadContentLift: Float = 0f,
    /** Share of the finger's horizontal travel since the touch by which a pressed bar's content moves with it, its
     * outline by half as much (#237, #247); internal, 0 (off) for every other glass. */
    pressTranslateShare: Float = 0f,
    /** A tab bar's lens: its resolution while it travels. */
    motion: GlassLensMotion? = null,
    /** Whether a lens draws this glass again, in its own picture. Read while drawing. */
    lent: () -> Boolean = { false },
    /** Under Increase Contrast, the side this element's content is coloured for, true for dark, where the caller knows
     * better than the theme ([glassBarContrastSide]); null asks the style and the theme. */
    contrastSide: Boolean? = null,
    /** Takes a picture of this glass on its page while other glass lies on it ([GlassMorphHandle.picture]). */
    picture: GlassMorphHandle? = null,
): Modifier = composed {
    val pictureLayers = if (picture != null) rememberGlassPicture(picture) else null
    val glassLayer = rememberGraphicsLayer()
    val endpointLayer = rememberGraphicsLayer()
    val contentLayer = rememberGraphicsLayer()
    // The wide tone kernel: a quarter-scale copy of the padded backdrop under a real Gaussian
    // blur, drawn into a strip beneath the sharp copy so the one input shader carries both.
    val wideLayer = rememberGraphicsLayer()
    // The panel's own contact shadow, blurred in its own layer so it can be drawn *into* the
    // recorded backdrop and therefore refracted along with it. See GlassStyle.contactShadow.
    val shadowLayer = rememberGraphicsLayer()
    val shadowOnceLayer = rememberGraphicsLayer()
    val shadowOnce = remember { GlassOnce() }
    // The raw backdrop that GlassStyle.rawShare adds, blurred by GlassStyle.rawBlur.
    val rawLayer = rememberGraphicsLayer()
    // The same picture, worked out once however often the lens adds it.
    val rawOnceLayer = rememberGraphicsLayer()
    val rawOnce = remember { GlassOnce() }
    // A travelling lens's backdrop without and with what it adds from them.
    val baseLayer = rememberGraphicsLayer()
    val liftedLayer = rememberGraphicsLayer()
    val lift = remember { GlassLift() }
    // What lies between the page and this glass, as this glass sees it, at the two scales it may be needed at.
    val throughFlatLayer = rememberGraphicsLayer()
    val throughBaseLayer = rememberGraphicsLayer()
    val throughStripLayer = rememberGraphicsLayer()
    val throughFlat = remember { GlassFlat() }
    val pulledLayer = rememberGraphicsLayer()
    val pulled = remember { GlassPulled() }
    // The material while it stands still under a travelling lens.
    val keptLayer = rememberGraphicsLayer()
    val kept = remember { GlassOnce() }
    val keptOf = remember { GlassKeptOf() }
    val pictureOf = remember { arrayOfNulls<List<Any?>>(1) }
    // What it was drawn from last, but for the scale.
    val shown = remember { arrayOfNulls<List<Any?>>(1) }
    val settles = rememberGlassSettle()
    // Medium-scale raw backdrop copy (18 dp sigma) for #72/#192 broad-content & light-page lift.
    val rawLocalLayer = rememberGraphicsLayer()
    // The backdrop composite, frosted.
    val frostLayer = rememberGraphicsLayer()
    // Effects are rebuilt only when their inputs change: building one binds some fifty
    // uniforms and allocates, per panel, and on a scrolling screen the inputs are the same
    // frame after frame (the backdrop changes, the uniforms do not).
    val effects = remember { GlassEffectCache() }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // The position, held separately as a value.
    //
    // `coordinates` is the same LayoutCoordinates instance on every placement, so assigning it
    // to snapshot state registers no change and never invalidates the draw below. A scroll
    // re-places this element's existing layer rather than redrawing it, so without a value that
    // actually changes, a panel inside a list keeps the refraction it was first drawn with and
    // carries it down the screen like a decal. Reading this in the draw is what ties the two
    // together.
    var panelPosition by remember { mutableStateOf(Offset.Unspecified) }
    // A sheet or a dialog that slides: the page under it stands still, and what lies on it goes with it.
    val keepsPieces = glassPiecesKept
    val flat = remember(style) { style.flatColor }
    if (keepsPieces && state.inOpenPanel) DisposableEffect(Unit) { GlassTravel.open++; onDispose { GlassTravel.open-- } }
    if (picture != null && keepsPieces && state.inPortal) LaunchedEffect(picture) {
        glassTravels(keeps = true, { if (state.liesOn == null) panelPosition else null }, panel = true, touches = { if (state.liesOn == null) GlassTravel.touches else 0 }) { picture.travels = it }
    }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    // The size, for the same reason: reading `coordinates.size` in composition never sees a
    // resize in place, so the field, the band, the pad and the drag policy kept the first size.
    var layoutSize by remember { mutableStateOf(initialSize) }
    val density = LocalDensity.current
    // A body's pad, held at its largest (see GlassPadFloor), per render scale and density.
    val padFloors = remember(density) { HashMap<Float, GlassPadFloor>() }
    val lensCrop = remember(density) { GlassLensCrop() }
    val (press, pressModifier) = rememberGlassPress(
        enabled = interaction != null,
        source = pressSource,
        pullLiftShare = interaction?.pullLiftShare ?: 1f,
        freeGlow = interaction?.pullShape == GlassPullShape.Free,
        moveThreshold = 4f * density.density,
        quickAction = interaction?.quickAction == true,
    )
    val direction = LocalLayoutDirection.current
    val themeDark = LocalGlassDefaults.current.dark
    val standIn = GlassStandInSettings(themeDark, state.frost, state.contrast)
    val measured = Size(layoutSize.width.toFloat(), layoutSize.height.toFloat())
    val footprint=rememberGlassFootprint(shape,measured,density,direction,materialDrawing!=null,easedCaps=style.capFold>0f)
    // The field is rasterised at the same origin the layer is recorded at: one pad, computed by
    // one function, so the shader's uPad addresses the field where it was drawn (a field built
    // with ceil(padPx) while the layer used ceil(pad * rs) / rs put the two on different origins:
    // 23 versus 24 full-resolution pixels for a 22.5 px pad at half scale).
    // Measured once per shape and size, never per frame. Null for every shape that has a closed
    // form, which is all of them until someone reaches for a path.
    GlassAfterThePage()
    val hasShaders = glassDrawsWithShaders
    val pathField = if (hasShaders && shape.needsSampledField(measured, direction, density)) {
        rememberGlassPathField(
            shape = shape,
            enabled = hasShaders,
            size = measured,
            pad = style.recordPad(
                radii = shape.glassRadii(measured, direction, density),
                size = measured,
                fuse = fuse,
                density = density,
                renderScale = state.drawScale,
                bandOverride = body?.let { glassBodyBand(it) },
            ),
            band = with(density) { if (style.refractionBand.isSpecified) style.refractionBand.toPx() else 0f },
            density = density,
            layoutDirection = direction,
        )
    } else {
        null
    }

    // The scale is a separate channel from the glow on purpose: it is the part the hand feels,
    // so it overshoots going down and settles calmly coming back. A single spring for both
    // makes the highlight bounce, which reads as a rendering glitch rather than as a press.
    // The balloon grows by a few dp a side whatever the element's size, per axis
    // (glassPressScale); one animated amount drives both axes so they rise and fall together.
    // How far a free control is toward the anchored surface response (authored; 0 up to 80 dp, 1 from 160 dp).
    val sizeMix = if (interaction?.pullShape == GlassPullShape.Free) glassSizeMix(measured.width, measured.height, density.density) else 0f
    val growthPx = with(density) { interaction?.pressGrowth?.toPx() ?: 0f }.let {
        if (sizeMix > 0f) it + (2f * density.density - it) * sizeMix else it
    }
    fun pressTarget(side: Float, origin: Float, viewport: Int): Float {
        val requested = if (interaction != null) {
            if (growthPx > 0f) glassPressScale(side, growthPx, interaction.pressScale) else interaction.pressScale
        } else 1f
        return if (interaction?.pull == true) glassPressScaleInViewport(requested, side, origin, viewport.toFloat()) else requested
    }
    val balloonX = pressTarget(measured.width, panelPosition.x, viewportSize.width)
    val balloonY = pressTarget(measured.height, panelPosition.y, viewportSize.height)
    val pressDown = glassPressIsDown(interaction, press)
    // A press that drags something keeps only its drag share ([GlassInteraction.dragPressShare]).
    val dragShare = if (press.dragging) (interaction?.dragPressShare ?: 1f).coerceIn(0f, 1f) else 1f
    val pressAmount by animateFloatAsState(
        targetValue = if (pressDown) dragShare else 0f,
        animationSpec = GlassSteadySpec(if (!pressDown && press.cancelled) {
            // A scroll took the gesture: return without a ring.
            GlassMotion.CalmUp
        } else if (!pressDown && (interaction?.releaseStiffness ?: 0f) > 0f) {
            GlassLeadingSpec(androidx.compose.animation.core.spring(dampingRatio = interaction!!.releaseDamping.coerceIn(.05f, 2f),
                stiffness = interaction.releaseStiffness), GLASS_RELEASE_LEAD_NANOS)
        } else if (interaction?.response == GlassResponse.Calm) {
            if (!pressDown) GlassMotion.CalmUp
            else pressSource?.downStiffness?.takeIf { it > 0f }?.let {
                androidx.compose.animation.core.spring<Float>(dampingRatio = 1f, stiffness = it)
            } ?: GlassMotion.CalmDown
        } else if (pressDown && interaction?.quickAction == true) {
            GlassMotion.QuickActionDown
        } else if (pressDown) {
            if (sizeMix >= 1f) GlassMotion.CalmDown else if (growthPx > 0f) GlassMotion.BalloonDown else GlassMotion.PressDown
        } else GlassMotion.PressUp),
        label = "glass_press_scale",
    )
    // Reach toward the finger ([GlassInteraction.pressReach]): signed extra width share, the far
    // side keeping its ordinary growth. Material drawing only; the touch is bounded to the panel.
    val reach = interaction?.takeIf { it.pull && it.pressReach > 0f && press.x > -1e4f && measured.width > 0f }
        // pressAmount already settles to the drag share; multiplying by it again squared the share
        // and stepped the reach up on the release frame, when `dragging` clears (2026-10-15 review).
        ?.let { it.pressReach * pressAmount * ((press.x - measured.width / 2f) / (measured.width / 2f)).coerceIn(-1f, 1f) } ?: 0f
    // #237, #247: a pressed Calm bar and its content move with the finger's horizontal travel, never vertically.
    // A finger that rests where it went down does not move them, wherever that is.
    val pressTranslate = if (interaction?.pull == true && pressTranslateShare > 0f) {
        val lastTravel = remember { FloatArray(1) }
        val gestures = remember { IntArray(1) }
        if (pressDown) lastTravel[0] = press.pullX.coerceIn(-measured.width.toFloat(), measured.width.toFloat())
        // Once the bar is at rest its travel is forgotten: the next press starts from none. A press during the release goes on from where the bar is.
        else if (pressAmount == 0f && lastTravel[0] != 0f) { lastTravel[0] = 0f; gestures[0]++ }
        pressTranslateShare * pressAmount * key(gestures[0]) { glassFollowAsState(lastTravel[0], GlassMotion.CalmFollow).value }
    } else 0f
    val animatedPressX = 1f + (balloonX - 1f) * pressAmount + abs(reach)
    val animatedPressY = 1f + (balloonY - 1f) * pressAmount
    val pressScaleX = if (interaction?.pull == true) glassPressScaleInViewport(
        animatedPressX, measured.width, panelPosition.x, viewportSize.width.toFloat()) else animatedPressX
    val pressScaleY = if (interaction?.pull == true) glassPressScaleInViewport(
        animatedPressY, measured.height, panelPosition.y, viewportSize.height.toFloat()) else animatedPressY
    // Press-and-pull ([GlassInteraction.pull]): the finger's travel is followed stiffly while
    // it is down and released through the recording's under-damped spring; the deformation is
    // one function of the animated travel, so the shape and the position ring together the way
    // the free search button does (reference-6756 S01 n440-476).
    val pullEnabled = interaction?.pull == true
    val pullCentreLimit = minOf(measured.width * balloonX, measured.height * balloonY) *
        (interaction?.pullLimit ?: Float.POSITIVE_INFINITY)
    val compliance = glassPullCompliance(press.pullX, press.pullY, measured.width, measured.height,
        interaction?.pullShape, interaction?.pullFollow ?: 0f, pullCentreLimit,
        softStart = if (interaction?.pullShape == GlassPullShape.Free) glassFreePullSoftStart(measured.width, measured.height, density.density) else 0f)
    val pullDown = pullEnabled && press.pulling
    // The finger can move in every frame: [glassFollowAsState] keeps the running velocity and clock through each move.
    val pullX by glassFollowAsState(
        target = if (pullDown) press.pullX * compliance * dragShare else 0f,
        spec = if (interaction?.response == GlassResponse.Calm) {
            if (pullDown) GlassMotion.CalmFollow else GlassMotion.CalmUp
        } else if (pullDown) GlassMotion.PullFollow
        else if (press.cancelled) GlassMotion.CalmUp
        else if (interaction?.pullShape == GlassPullShape.Free) {
            interaction.pullReleaseDampingX.takeIf { it.isFinite() }?.let {
                androidx.compose.animation.core.spring(dampingRatio = it.coerceIn(.05f, 2f), stiffness = 264f)
            } ?: GlassMotion.FreeRelease
        } else GlassMotion.PullRelease,
    )
    val pullY by glassFollowAsState(
        target = if (pullDown) press.pullY * compliance * dragShare else 0f,
        spec = if (interaction?.response == GlassResponse.Calm) {
            if (pullDown) GlassMotion.CalmFollow else GlassMotion.CalmUp
        } else if (pullDown) GlassMotion.PullFollow
        else if (press.cancelled) GlassMotion.CalmUp
        else if (interaction?.pullShape == GlassPullShape.Free) GlassMotion.FreeRelease else GlassMotion.PullRelease,
    )
    if (pressSource != null) {
        val moving = pressAmount != 0f || pullX != 0f || pullY != 0f
        SideEffect { pressSource.moving = moving }
        DisposableEffect(pressSource) { onDispose { pressSource.moving = false } }
    }
    // [GlassPullShape.Free]: the direction the body was last pulled in, which its landing squashes
    // against ([glassFreeLanding]). Kept after the lift for the whole ring-down.
    var freeAnchor by remember { mutableStateOf(Float.NaN) }
    if (pullDown && interaction?.pullShape == GlassPullShape.Free &&
        kotlin.math.hypot(press.pullX, press.pullY) > 4f * density.density) {
        val rawAnchor = kotlin.math.atan2(press.pullY, press.pullX) * (180f / kotlin.math.PI.toFloat())
        freeAnchor = rawAnchor
    }
    // A cancelled press (a scroll took it) plays no landing squash.
    if (press.cancelled) freeAnchor = Float.NaN
    val pullDeformation = if (pullEnabled && interaction != null) {
        // The element's extent along the pull, as it is while pressed.
        val px = pullX
        val py = pullY
        val radius = shape.glassRadii(measured, direction, density).minOrNull() ?: 0f
        val deformation = glassMaterialPull(measured.width, measured.height, radius,
            density.density, pressScaleX, pressScaleY, px, py, pullCentreLimit, interaction).let { raw ->
            if (interaction.pullShape != GlassPullShape.Free) raw else {
                // The resting half extent along the anchor (a round button: its radius).
                val a = freeAnchor * (kotlin.math.PI.toFloat() / 180f)
                glassFreeLanding(raw, freeAnchor, kotlin.math.hypot(measured.width / 2f * kotlin.math.cos(a),
                    measured.height / 2f * kotlin.math.sin(a))).let { landed -> if (interaction.uprightPull) glassUprightPull(landed) else landed }
                    .let { free -> glassFreeSizeBlend(free, interaction, measured.width, measured.height, density.density,
                        pressScaleX, pressScaleY, radius, px, py) }
            }
        }.let {

            // Scaling the extra reach about the centre, then moving it toward the finger by half
            // of it, leaves the far edge where the ordinary press puts it; pressTranslate shifts
            // the bar's glass outline by half as much as its content (#237: on iOS 27 JGEY2190,
            // mid-bar icons shift -5.6/+9.3 px while bar edges sit at 915 on 11.62 s and 48/922 on 12.45 s).
            val deltaX = reach * measured.width / 2f + pressTranslate * 0.5f
            if (deltaX == 0f) it else it.copy(translationX = it.translationX + deltaX)
        }
        if (panelPosition.x.isFinite() && panelPosition.y.isFinite()) glassPullInViewport(
            deformation, measured.width, measured.height, radius, pressScaleX, pressScaleY,
            panelPosition.x + measured.width / 2f, panelPosition.y + measured.height / 2f,
            viewportSize.width.toFloat(), viewportSize.height.toFloat(),
        ) else deformation
    } else {
        GlassPullDeformation.None
    }

    // Publish the already animated, viewport-bounded result once. Both ink variants read
    // it during drawing, so they do not run separate springs or transform pointer targets.
    // [GlassPullShape.Free]: the content travels with the body, and stretches with it where the control is round.
    val contentPull = if (pullEnabled && interaction?.pullShape == GlassPullShape.Free) {
        glassContentPull(pullDeformation, pressScaleX, pressScaleY, measured.width, measured.height)
    } else null

    val footprintFuse = if (materialDrawing != null && fuse != null && fuse.anchored && fuse.smoothing > 0.dp &&
        measured.width > 0f && measured.height > 0f) {
        fuse.toMaterialPx(measured, density, pullDeformation, pressScaleX, pressScaleY)
    } else null
    val (activeFootprint, footprintOrigin) = rememberFusedGlassFootprint(
        footprint, measured, footprintFuse, density, direction,
        darkAccessory = style.specular > 0f && style.tintLift > 0f,
        easedCaps = style.capFold > 0f,
    )

    SideEffect {
        materialDrawing?.drawing = GlassMaterialDrawing(pullDeformation, pressScaleX, pressScaleY,
            Offset(measured.width / 2f, measured.height / 2f), activeFootprint, footprintOrigin,
            // The content leaves out the reach (its extra width and shift toward the finger) while
            // carrying the full pressTranslate share (#237).
            contentPull = if (reach == 0f && pressTranslate == 0f) pullDeformation else
                pullDeformation.copy(translationX = pullDeformation.translationX - reach * measured.width / 2f + pressTranslate * 0.5f),
            contentPressX = pressScaleX - abs(reach))
    }

    this
        .onGloballyPositioned {
            coordinates = it
            layoutSize = it.size
            panelPosition = it.positionInRoot()
            viewportSize = it.findRootCoordinates().size
        }
        .then(pressModifier)
        // Preserve the Legacy press contract. Pullable transforms only material drawing;
        // layout, foreground content and pointer coordinates remain anchored.
        .graphicsLayer {
            scaleX = if (pullEnabled) 1f else pressScaleX
            scaleY = if (pullEnabled) 1f else pressScaleY
        }
        .drawWithContent {
            val materialPressX = if (pullEnabled) pressScaleX else 1f
            val materialPressY = if (pullEnabled) pressScaleY else 1f
            val source = state.layer
            val radii = shape.glassRadii(size, layoutDirection, this)

            // A colour and nothing else: drawn as that, with no picture of what lies under it to make. High contrast and Reduce Transparency turn it solid below.
            if (flat != null && glassDrawsWithShaders && fuse == null && body == null && (poseBody == null || resting != null) && materialize == 1f && state.frost == 0f && state.contrast == 0f &&
                press.amount * (interaction?.illumination ?: 0f) == 0f && touchGlow == 0f && (picture == null || picture.glassOnIt == 0)) {
                val outline = if (resting != null) Outline.Rounded(RoundRect(resting, CornerRadius(resting.height / 2f)))
                    else shape.createOutline(size, layoutDirection, this)
                withGlassMaterialPull(pullDeformation, materialPressX, materialPressY) { drawOutline(outline, flat) }
                // A lens's content is the whole row it lies over, of which it shows what is under it: the rest is the bar's own to draw.
                val drawn: DrawScope.() -> Unit = {
                    if (refractContent) clipPath(Path().apply { addOutline(outline) }) { this@drawWithContent.drawContent() } else this@drawWithContent.drawContent()
                }
                if (contentPull != null) withGlassMaterialPull(contentPull.pull, contentPull.pressX, contentPull.pressY, block = drawn) else drawn()
                return@drawWithContent
            }

            // Read the position so this draw depends on it; see the note where it is declared.
            @Suppress("UNUSED_EXPRESSION") panelPosition
            val delta = panelOffsetInSource(state.sourceCoordinates, coordinates)

            // Under Reduce Transparency at full, a surface is painted solid below ([glassIsSolid]); what is looked through keeps its glass, and
            // without the frost, which would cloud a bubble that iOS leaves clear.
            val lookedThrough = refractContent || body != null || poseBody != null || style.profile == GlassProfile.Held ||
                style.profile == GlassProfile.Lens || flat != null
            val solid = !lookedThrough && glassIsSolid(style, state.frost)
            if (source != null && delta != null && glassDrawsWithShaders && !solid) {
                glassHasDrawn = true
                // Apple's material samples "an area larger than itself" — that is what makes it
                // lens rather than merely blur. Record that margin, or displacement at the rim
                // clamps against the panel's own edge and the lensing has nothing to bend.
                // A body carries its own band: 0.6 of its smaller end radius, the same 0.6 R a
                // symmetric bar uses, which stops short of the medial axis whatever the body is
                // currently doing.
                // The optical band belongs to the BODY, not to the node it is drawn in. The
                // pose body carries its own - the canonical band under the smallest local
                // stretch - and falling through to the node's radii would give the band of a
                // rounded rect several times the body's size.
                val bandPx = (poseBody?.d?.get(3) ?: body?.let { glassBodyBand(it) })
                    ?.let { it * style.bodyBandScale.coerceIn(0.25f, 4f) }
                    ?: style.bandPx(radii, size, this)
                // Coordinate contract: the recorded layer, the shader's pad uniform, the sampled
                // field and the draw-back translate all use this one pad (see recordPad).
                // A sheet that slides is drawn like a lens that travels: on a phone's browser its glass is two thirds of all the pixels of such a frame.
                // Not on a screen of few pixels: half of them does not hold its rim, and there are not many to save.
                // It is known to travel a frame after it has set out, so one that lies elsewhere than it was drawn last does already.
                val setsOut = picture != null && delta != picture.at && state.inPortal && state.liesOn == null
                val inMotion = motion?.scale ?: if ((picture?.travels == true || setsOut) && glassPiecesStand) glassSheetShareInMotion(this.density) else 1f
                // The learned scale is for what is made anew in each frame. A piece that is drawn again as it was, because another moves or the
                // scale itself has changed, keeps the theme's, and so does one that is drawn from its picture while a lens travels.
                val shows = listOf(size, delta, shape, style, light, body, poseBody, fuse, neckLink?.drawnNeck()?.toList(), materialize, lensFormation, press.amount, press.still, press.x, press.y,
                    touchGlow, touchGlowAt, pullDeformation, materialPressX, materialPressY, barLight, shadowRing, contrastSide, broadContentLift, source, picture?.glassOnIt)
                val moves = shows != shown[0]
                shown[0] = shows
                val fromPicture = glassPiecesStand && !refractContent && picture?.travels != true && (picture?.glassOnIt ?: 0) == 0
                settles.read()
                val standScale = state.standScale
                val scaleNow = when {
                    pathField == null && (!moves || fromPicture) -> standScale
                    // A list that scrolls holds many pieces, and a lens has a sharp edge at any scale.
                    pathField != null || refractContent || state.adaptive?.scrolls == true -> state.drawScale
                    else -> movingGlassScale(state.drawScale, state.renderScale.coerceIn(.25f, 1f), size, 48.dp.toPx())
                }
                if (scaleNow < standScale) settles.drawnSoft()
                val renderScale = inMotion.takeIf { it < 1f }?.let { (scaleNow * it).coerceAtLeast(0.25f) } ?: scaleNow
                val rs = renderScale.coerceIn(0.25f, 1f)
                // A diagnostic pad override is taken as given, never raised by the held floor.
                // Only the body's own pad is held: a fuse's neck margin grows with the gap to the
                // neighbour, and holding it would keep a fused-size layer after the fuse lets go.
                val fusedPad = style.recordPad(radii, size, fuse, this, renderScale, bandPx)
                val pad = if ((poseBody != null || body != null) && LiquidGlassDiagnostics.recordPadOverridePx == null) {
                    val bodyPad = if (fuse == null || fuse.smoothing <= 0.dp) fusedPad else style.recordPad(radii, size, null, this, renderScale, bandPx)
                    padFloors.getOrPut(renderScale) { GlassPadFloor() }.hold(bodyPad, fusedPad)
                } else {
                    fusedPad
                }
                val useEndpoint = endpointComposite && refractContent && glassDrawsWithShaders
                val sizeFactor = elementSizeFactor(size, this)
                val tintDrawing=tintWithinThrough?.drawing
                val tintOrigin=through?.let { panelOffsetInSource(it.sourceCoordinates,coordinates) }
                val tintField=tintDrawing?.footprint?.takeIf { poseBody!=null && tintOrigin!=null }
                val tintMap=if(tintField!=null) tintDrawing!!.footprintMap(tintOrigin!!) else null
                val contactShadow = glassShadow(sizeFactor)
                val contactShadowAlpha = contactShadow.alpha * style.contactShadow.coerceIn(0f, 1f)
                val pullTrans = if (interaction?.pullShape == GlassPullShape.Free) {
                    Offset(pullDeformation.translationX, pullDeformation.translationY)
                } else Offset.Zero
                val effectiveDelta = delta + pullTrans
                picture?.at = delta
                val bounds = sampleBounds(pad, effectiveDelta, size, state.sourceSize)
                if (!hasSampleRegion(bounds)) {
                    withGlassMaterialPull(pullDeformation, materialPressX, materialPressY) {
                        drawGlassFallback(style, light, shape, standIn, body, poseBody, materialize)
                    }
                    if (contentPull != null) withGlassMaterialPull(contentPull.pull, contentPull.pressX, contentPull.pressY) {
                        this@drawWithContent.drawContent() } else drawContent()
                    return@drawWithContent
                }
                // A linked bar's neck arrives with a negative width: the shader keeps this glass's own outline and
                // only leaves its contour, rim light and edge shade out where the two bodies have joined.
                val fusePx = fuse?.toMaterialPx(size, this, pullDeformation, materialPressX, materialPressY)
                    ?: neckLink?.drawnNeck()?.also { it[5] = -it[5] }
                val pressLight = press.amount * (interaction?.illumination ?: 0f)
                val glowing = touchGlow > pressLight
                val fullUniforms = GlassUniforms(
                        width = size.width,
                        height = size.height,
                        pad = pad,
                        scale = sizeFactor,
                        flip = if (style.invertsWithBackdrop && sizeFactor < 0.5f) {
                            state.inversion
                        } else {
                            0f
                        },
                        radii = radii,
                        refractBand = bandPx,
                        // #94: only a band the style widened narrows at the bottom, to what it was before (0.3).
                        bandBottom = if (style.bodyBandScale > 1f) GlassHeldBandBottom else 0f,
                        refractDepth = style.refractionDepth.toPx(),
                        aberration = style.dispersion,
                        profile = style.profile.uniform,
                        formation = lensFormation.coerceIn(0f, 1f),
                        heldLens = style.heldLens.coerceIn(0f, 1f),
                        heldMagnification = style.heldMagnification.coerceIn(0f, 0.6f),
                        heldGlow = style.heldGlow.coerceIn(0f, 2f),
                        heldGlowReach = style.heldGlowReach.toPx().coerceAtLeast(0f),
                        // GlassStyle.capFold rides on the same uniform above 1: arcs only, folded at rest.
                        foldCorners = if (style.capFold > 0f) 1f + style.capFold.coerceIn(0f, 1f) else style.foldAtCorners.coerceIn(0f, 1f),
                        inkFoldCorners = inkFoldCorners,
                        rimMirror = style.rimMirror.coerceIn(0f, 1f),
                        rimMirrorGain = style.rimMirrorGain.coerceIn(.05f, 1f),
                        heldEdgeRecovery = style.heldEdgeRecovery.toPx().coerceAtLeast(0f),
                        heldEdgeTone = style.heldEdgeTone.coerceIn(0f, 1f),
                        heldFree = shadowRing?.lensRim?.let { floatArrayOf(1.dp.toPx(), it.shade, it.crown, it.side) } ?: NO_LENS_RIM,
                        heldGlowFloor = style.heldGlowFloor.coerceIn(0f, 1f),
                        softDetail = style.softDetail.coerceIn(0f, 1f),
                        detailLift = style.detailLift.coerceIn(-1f, 1f),
                        toneCurve = style.toneCurve,
                        // The four-tap cross is the measured detail kernel at the lab reach; at a wider reach it would draw
                        // four displaced copies, so it is chosen by the reach in dp, never by a pixel threshold.
                        detailCross = if (GlassMaterial.usesDetailCross(style.blurRadius)) 1f else 0f,
                        chroma = GlassMaterial.chromaOf(style.detailLift.coerceIn(-1f, 1f), style.chromaGain),
                        restMap = style.restMap.uniform,
                        body = body?.let {
                            floatArrayOf(
                                it.leftCentreX - size.width / 2f,
                                it.rightCentreX - size.width / 2f,
                                it.leftRadius,
                                it.rightRadius,
                            )
                        } ?: EMPTY_BODY,
                        bodyY = body?.let { it.cy - size.height / 2f } ?: 0f,
                        bodyKind = if (poseBody != null) 2f else if (body != null) 1f else 0f,
                        poseA = poseBody?.a ?: IDENTITY_POSE_A,
                        poseAInv = poseBody?.aInv ?: IDENTITY_POSE_A,
                        poseC = poseBody?.c ?: EMPTY_POSE_C,
                        poseD = poseBody?.d ?: EMPTY_POSE_D,
                        poseE = poseBody?.e ?: EMPTY_POSE_E,
                        endpointAlpha = if (useEndpoint) 1f else 0f,
                        edgeFold = style.edgeFold.coerceIn(0f, 2f),
                        inkSplit = if (style.inkDispersion.isNaN()) style.dispersion else style.inkDispersion,
                        heldInk = if (style.heldInkContinuous) 1f else 0f - style.darkLensShare(),
                        wideKernel = if (style.wideKernel.isSpecified) style.wideKernel.toPx() else 0f,
                        fuse = fusePx?.copyOf(4) ?: EMPTY_FUSE,
                        fuseRadius = fusePx?.get(4) ?: 0f,
                        fuseWidth = fusePx?.get(5) ?: 0f,
                        fuseAnchored = if (fuse != null && fuse.anchored) 1f else 0f,
                        fineShare = style.fineShare,
                        // The pressed interior lifts as a whole ([GlassInteraction.pressLift]).
                        tintLift = style.tintLift + press.amount * (interaction?.pressLift ?: 0f),
                        liftAdapt = style.liftAdaptivity,
                        backdropSigma = if (style.backdropSigma.isSpecified) style.backdropSigma.toPx() else 0f,
                        ior = style.indexOfRefraction,
                        bevelPower = style.bevelPower,
                        cornerPower = if (shape is GlassSquircleShape) {
                            shape.power
                        } else {
                            style.cornerPower
                        },
                        shapeKind = if (pathField != null) 1f else 0f,
                        fieldRange = pathField?.range ?: 1f,
                        fieldScale = pathField?.scale ?: 1f,
                        field = tintField ?: pathField?.bitmap,
                        tintMaskX = tintMap?.first ?: EMPTY_FUSE,
                        tintMaskY = tintMap?.second ?: EMPTY_FUSE,
                        mirror = style.mirror,
                        fresnel = style.fresnel,
                        highlightChroma = style.highlightChroma,
                        legibility = style.legibility,
                        bevel = style.bevel.toPx(),
                        backdrop = bounds,
                        background = state.background,
                        touchX = if (glowing) touchGlowAt.x else press.x,
                        touchY = if (glowing) touchGlowAt.y else press.y,
                        touchAmount = if (glowing) touchGlow else pressLight,
                        pressGrade = GlassPressGrade * press.still * (interaction?.illumination ?: 0f),
                        pressWhite = if (interaction?.quickAction == true) GlassQuickActionWhite * press.amount else 0f,
                        materialize = materialize.coerceIn(0f, 1f),
                        frost = if (lookedThrough && state.frost >= 1f) 0f else state.frost,
                        contrast = state.contrast,
                        contrastSolid = glassContrastSolid(style, state.contrast, themeDark,
                            flip = if (style.invertsWithBackdrop && sizeFactor < 0.5f) state.inversion else 0f,
                            lens = refractContent || style.profile == GlassProfile.Held || style.profile == GlassProfile.Lens,
                            side = contrastSide),
                        debugCoverage = if (LiquidGlassDiagnostics.coverageOnly) 1f else 0f,
                        lightX = light.x,
                        lightY = light.y,
                        specular = style.specular,
                        specularPower = style.specularPower,
                        tint = style.tint,
                        innerShadow = style.innerShadow,
                        adaptivity = style.adaptivity,
                        blurRadius = style.blurRadius.toPx(),
                        backdropBlur = style.backdropBlur.toPx(),
                        counterLight = style.counterLight,
                        edgeShadow = style.edgeShadow,
                        capEdgeShadow = style.capEdgeShadow,
                        topShade = barLight?.topShade?.strength?.coerceIn(0f, 1f) ?: 0f,
                        topShadeReach = barLight?.topShade?.reach?.toPx()?.coerceAtLeast(1f) ?: 1f,
                        fingerLight = barLight?.finger?.strength?.coerceIn(0f, 1f) ?: 0f,
                        fingerLightReach = barLight?.finger?.reach?.toPx()?.coerceAtLeast(1f) ?: 1f,
                        // The light contour writes the backdrop, minus its share, read where this pixel is laid out. Glass
                        // drawn away from there would carry a ring of that place's page: it darkens what is under it instead,
                        // by the same share.
                        outerContour = if (style.outerContour < 0f &&
                            glassOutlineShift(pullDeformation, pressScaleX, pressScaleY, pullTrans, size) > 1f
                        ) -style.outerContour else style.outerContour,
                        outerContourFloor = style.outerContourFloor,
                        rimSoft = style.rimSoftness.toPx(),
                        tintAbsorb = style.tintAbsorption,
                        edgeLight = style.edgeLight,
                        bevelPeak = style.bevelPeak,
                    ).let { if (useEndpoint) it.copy(poseE = it.poseE.copyOf(4).also { e -> e[3] = it.lensReach() }) else it }
                // Everything below happens in the reduced space if one is asked for: the layers
                // are recorded smaller, the shader is told smaller lengths, and the result is
                // drawn back up. See LiquidGlassState.renderScale.
                // The padded slice of backdrop beneath this panel, in the panel's own
                // coordinates offset by the pad.
                val paddedSize = IntSize(
                    ((size.width + pad * 2f) * rs).toInt().coerceAtLeast(1),
                    ((size.height + pad * 2f) * rs).toInt().coerceAtLeast(1),
                )
                val scaled = fullUniforms.scaledBy(rs)
                val useWide = style.profile != GlassProfile.Legacy && scaled.wideKernel >= 1f
                // A sheet on its way keeps the resolution of its wide tone: an eighth of the page's is too coarse for the lines on it, and the sheet
                // would change its tone when it is there and sharp again.
                val wideScale = if (motion == null && inMotion < 1f) (0.25f / inMotion).coerceAtMost(1f) else 0.25f
                val stripSize = if (useWide) {
                    IntSize(
                        kotlin.math.ceil(paddedSize.width * wideScale).toInt().coerceAtLeast(1),
                        kotlin.math.ceil(paddedSize.height * wideScale).toInt().coerceAtLeast(1),
                    )
                } else {
                    IntSize.Zero
                }
                val uniforms = scaled.copy(
                    wideStrip = if (useWide) paddedSize.height.toFloat() else 0f,
                    wideScale = wideScale,
                )
                // The frost (backdropSigma, or the legacy backdropBlur radius) is baked into the recording of
                // the page, and the panel's own effect carries no blur. Chained ahead of the shader it blurred
                // the strip of wide tone too, a quarter of the size, so there it reached four times as far (#262);
                // and Android evaluates such a blur only inside the window, so a panel whose strip lies off-screen
                // (a tall sheet at the bottom of the screen) lost the rows the shader samples there.
                val frostSigmaPx = if (style.backdropSigma.isSpecified && style.backdropSigma.value > 0f) style.backdropSigma.toPx() * rs else 0f
                val frostRadiusPx = style.backdropBlur.toPx() * rs
                val frostInRecording = frostSigmaPx > 0f || frostRadiusPx > 0f
                // A neighbour that is there before the press and after it (a bar's search button, and that button's bar).
                val joins = neckLink != null || fuse?.anchored == true
                val effect = effects.panel(
                    if (frostInRecording) uniforms.copy(backdropSigma = 0f, backdropBlur = 0f) else uniforms,
                    canFuse = fuse != null || neckLink != null,
                    joins = joins,
                )
                if (effect != null) {
                    val fullPadded = IntSize(
                        (size.width + pad * 2f).toInt().coerceAtLeast(1),
                        (size.height + pad * 2f).toInt().coerceAtLeast(1),
                    )
                    if (refractContent) {
                        if (useEndpoint) {
                            // Semantic ink is rasterised at native layer resolution whatever the
                            // backdrop's performance scale is: a label must not soften because the
                            // page behind it is being filtered cheaply.
                            lensCrop.fit(size, pad, fullPadded, fullUniforms, poseBody)
                            contentLayer.record(size = lensCrop.inkSize.offGrid()) {
                                translate(pad - lensCrop.inkX, pad - lensCrop.inkY) { this@drawWithContent.drawContent() }
                            }
                        } else {
                            // The content, alone and transparent, at the same padded size as the
                            // backdrop so the two passes share one coordinate frame.
                            contentLayer.record(size = paddedSize.offGrid()) {
                                scale(rs, rs, pivot = Offset.Zero) {
                                    translate(pad, pad) { this@drawWithContent.drawContent() }
                                }
                            }
                        }
                    }
                    // The contact shadow, sized and offset the way glassShadow() already says a
                    // panel of this size should sit off its background, recorded into its own
                    // layer so a real blur can be applied before it goes into the backdrop.
                    if (contactShadowAlpha > 0f) {
                        val shadowBlur = shadowRing?.blur?.toPx() ?: style.contactShadowBlur.takeIf { it.isSpecified }?.toPx()
                            ?: contactShadow.blurRadius.toPx()
                        val shadowOffset = shadowRing?.offset?.toPx() ?: style.contactShadowOffset.takeIf { it.isSpecified }?.toPx()
                            ?: contactShadow.offsetY.toPx()
                        // The shape that casts it: the panel, or the selector's body inside it. A
                        // selector's node spans the whole bar, so the panel's rect would shade the
                        // bar wherever the lens is not (inside record {} `size` is the padded layer's).
                        val rawCaster = glassShadowCaster(size, radii.getOrElse(0) { 0f }, body, poseBody)
                        val minHalfPx = shadowRing?.minHalfHeight?.toPx() ?: 0f
                        val caster = if (shadowRing != null && minHalfPx > 0f && rawCaster.rect.height / 2f < minHalfPx) {
                            val cy = rawCaster.rect.center.y
                            val halfW = rawCaster.rect.width / 2f
                            GlassShadowCaster(
                                Rect(rawCaster.rect.left, cy - minHalfPx, rawCaster.rect.right, cy + minHalfPx),
                                kotlin.math.min(halfW, minHalfPx),
                            )
                        } else rawCaster
                        val ringWidthPx = shadowRing?.width?.toPx() ?: 0f
                        // Recorded again only when it changes: a shadow keeps its picture while its glass moves over the page,
                        // and Android then keeps the blurred result too instead of blurring it in every frame (#250).
                        if (effects.shadowChanged(shadowLayer, paddedSize, rs, pad, shadowOffset, contactShadowAlpha, caster, shadowRing, ringWidthPx)) {
                        shadowLayer.record(size = paddedSize) {
                            scale(rs, rs, pivot = Offset.Zero) {
                            translate(pad, pad + shadowOffset) {
                                if (shadowRing != null) {
                                    drawPath(caster.lowerArc(), Color.Black.copy(alpha = (contactShadowAlpha * shadowRing.gain).coerceAtMost(1f)),
                                        style = Stroke(width = ringWidthPx))
                                } else drawRoundRect(
                                    color = Color.Black.copy(alpha = contactShadowAlpha),
                                    topLeft = caster.rect.topLeft,
                                    cornerRadius = CornerRadius(caster.radius),
                                    size = caster.rect.size,
                                )
                            }
                            }
                        }
                        // It is drawn into the backdrop and again on the page.
                        if (glassEffectsKeepOneArea) shadowOnce.record(shadowOnceLayer, shadowLayer, paddedSize, follows = shadowLayer)
                        }
                        shadowLayer.renderEffect = effects.shadow(shadowBlur * rs)
                    }
                    val shadow = if (glassEffectsKeepOneArea) shadowOnceLayer else shadowLayer
                    // A travelling lens takes the page from the picture the screen is drawn from. Glass at rest is itself kept, page and all.
                    val page = if (refractContent || state.keepsPage) state.standsFor(source) else source
                    val throughLayer = through?.layer
                    val throughDelta = through?.let { panelOffsetInSource(it.sourceCoordinates, coordinates) }
                    val effectiveThroughDelta = if (throughDelta != null && interaction?.pullShape == GlassPullShape.Free) {
                        throughDelta + pullTrans
                    } else throughDelta
                    val rawBlurPx = style.rawBlur.toPx()
                    val blurRaw = style.rawShare > 0.001f && rawBlurPx > 0.01f && throughLayer != null && effectiveThroughDelta != null
                    val blurRawLocal = blurRaw && broadContentLift > 0.001f
                    val localWeight = if (!blurRawLocal) 0f
                        else minOf((style.rawShare / 0.5f).coerceIn(0f, 1f), broadContentLift.coerceIn(0f, 1f))
                    val broadShare = minOf(0.5f * localWeight, style.rawShare)
                    // While the lens travels all it adds from the blurred page goes on in one draw ([GlassLift]).
                    val lifted = if (glassPiecesStand && blurRawLocal && !frostInRecording) state.keptOf(source) else null
                    if (blurRaw) {
                        rawLayer.record(size = paddedSize) {
                            drawRect(state.background)
                            scale(rs, rs, pivot = Offset.Zero) {
                                translate(-effectiveDelta.x + pad, -effectiveDelta.y + pad) { drawLayer(page) }
                            }
                        }
                        rawLayer.renderEffect = effects.raw(rawBlurPx * rs)
                        if (glassDrawsOnce && lifted == null) rawOnce.record(rawOnceLayer, rawLayer, paddedSize, follows = rawLayer)
                    }
                    if (blurRawLocal) {
                        rawLocalLayer.record(size = paddedSize) {
                            drawRect(state.background)
                            scale(rs, rs, pivot = Offset.Zero) {
                                translate(-effectiveDelta.x + pad, -effectiveDelta.y + pad) { drawLayer(page) }
                            }
                        }
                        rawLocalLayer.renderEffect = effects.rawLocal(GlassBroadContentLiftBlur.toPx() * rs)
                    }
                    val pictured = pictureLayers?.takeIf { picture!!.glassOnIt > 0 }
                    // All that the recordings below are made from, for glass that stands still under a travelling lens. A pressed bar leans
                    // to the finger and is drawn again in every frame; its picture is made anew once its neck has moved by half a pixel. Where the
                    // finger is only shifts the blurred page a little about it, and waits for the picture's age.
                    // A button on a sheet that slides goes with it, and what it shows of the sheet's glass hardly changes on the way.
                    val rides = state.liesOn?.takeIf { it.travels }
                    val place = if (rides == null) effectiveDelta else null
                    val onIt = if (rides == null) null else (effectiveDelta - rides.at).let { uniforms.backdrop + floatArrayOf(it.x, it.y, rides.at.x, rides.at.y) }
                    // Android keeps what an effect came to for as long as nothing in it is recorded anew, so there a piece that is as it was stands at any time.
                    val asItWas = glassEffectsKeepOneArea && glassPiecesKept && !moves
                    val made = if ((glassPiecesStand || asItWas) && !refractContent && pictured == null && !blurRaw && picture?.travels != true) listOf(
                        (if (glassPiecesStand) uniforms.withoutPlaces() else uniforms).let { if (rides == null) it else it.copy(backdrop = EMPTY_BODY) }, paddedSize, stripSize, place, pad, rs, state.background, page, contactShadowAlpha, style.contactShadowInside,
                        throughLayer, effectiveThroughDelta, through?.sourceSize, clipThroughToBounds, style.rawShare, frostSigmaPx, frostRadiusPx,
                    ) else null
                    val stands = made != null && keptOf.stands(made, uniforms, kept.times, onIt, GlassRiderMoves.toPx(), exact = !glassPiecesStand)
                    if (made == null) keptOf.drop()
                    // Glass with glass on it is drawn again whenever what else is on it changes, a text that fades for one. Its recordings stay as they are then:
                    // what changes in the page under it reaches them by itself, and recorded anew the whole of it, all its blurs too, was worked out again.
                    val ofNow = if ((glassDrawsOnce || asItWas) && pictured != null && !refractContent && !blurRaw) listOf(
                        uniforms, paddedSize, stripSize, effectiveDelta, pad, rs, state.background, page, state.sourceSize, contactShadowAlpha, style.contactShadowInside,
                        throughLayer, effectiveThroughDelta, through?.sourceSize, clipThroughToBounds, style.rawShare, frostSigmaPx, frostRadiusPx, style.dimmingLayer, pictured,
                    ) else null
                    val pictureStands = ofNow != null && ofNow == pictureOf[0]
                    pictureOf[0] = ofNow
                    val throughIsFlat = glassPiecesStand && !glassEffectsKeepOneArea && !stands && !frostInRecording && pictured == null && (useWide || rs != 1f) &&
                        throughLayer != null && effectiveThroughDelta != null
                    if (throughIsFlat) {
                        throughFlatLayer.record(size = fullPadded) {
                            translate(-effectiveThroughDelta!!.x + pad, -effectiveThroughDelta.y + pad) {
                                if (clipThroughToBounds) clipRect(0f, 0f, through!!.sourceSize.width.toFloat(), through.sourceSize.height.toFloat()) { drawLayer(throughLayer!!) }
                                else drawLayer(throughLayer!!)
                            }
                        }
                        throughFlat.of(throughFlatLayer, fullPadded)
                        throughFlat.record(throughBaseLayer, rs)
                        if (useWide) throughFlat.record(throughStripLayer, wideScale * rs)
                    }
                    if (useWide && !stands && !pictureStands) {
                        wideLayer.record(size = stripSize) {
                            drawRect(state.background)
                            scale(wideScale * rs, wideScale * rs, pivot = Offset.Zero) {
                                translate(-effectiveDelta.x + pad, -effectiveDelta.y + pad) { drawLayer(page) }
                                if (throughIsFlat) scale(1f / (wideScale * rs), 1f / (wideScale * rs), pivot = Offset.Zero) { drawLayer(throughStripLayer) }
                                else if (throughLayer != null && effectiveThroughDelta != null) {
                                    translate(-effectiveThroughDelta.x + pad, -effectiveThroughDelta.y + pad) {
                                        // The bar recording includes its fused accessory silhouette outside
                                        // its own bounds. Do not feed that copy back into the accessory.
                                        if (clipThroughToBounds && through != null) {
                                            clipRect(0f, 0f, through.sourceSize.width.toFloat(), through.sourceSize.height.toFloat()) {
                                                drawLayer(throughLayer)
                                            }
                                        } else drawLayer(throughLayer)
                                    }
                                }
                            }
                        }
                        wideLayer.renderEffect = effects.wide(uniforms.wideKernel * wideScale)
                    }
                    val rawPage = if (glassDrawsOnce) rawOnceLayer else rawLayer
                    // The backdrop composite: the ground, the slice under the panel, its shadow and
                    // whatever sits between. Drawn straight into the panel's layer, or into the frost
                    // layer first where the glass is frosted (frostInRecording).
                    val backdropComposite: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
                      scale(rs, rs, pivot = Offset.Zero) {
                    // Fill with the ground first. The padded slice reaches past the backdrop
                    // near a screen edge, and the backdrop is itself transparent wherever the
                    // app painted nothing; blurring either kind of hole drags transparency
                    // inward and the panel grows a halo of whatever it composites against.
                    // Baking the ground in once leaves an opaque image for the blur to work
                    // on, which is both correct and cheaper than compensating downstream.
                        drawRect(state.background)
                        translate(-effectiveDelta.x + pad, -effectiveDelta.y + pad) { drawLayer(page) }
                        // The panel's own shadow, on the backdrop rather than over it, so the
                        // rim bends it and the interior scatter defocuses it with everything
                        // else. Drawn before `through` for the same reason a real shadow is
                        // under what sits between: it belongs to the ground.
                        if (contactShadowAlpha > 0f) {
                            // Recorded at the padded size in device px, like rawLayer: undo this
                            // layer's scale, or a renderScale below 1 shrinks it toward the corner.
                            val inside = style.contactShadowInside.coerceIn(0f, 1f)
                            scale(1f / rs, 1f / rs, pivot = Offset.Zero) {
                                if (inside >= 1f) drawLayer(shadow) else drawShare(shadow, inside)
                            }
                        }
                        // Whatever sits between this panel and the backdrop goes on top of it,
                        // in this panel's frame, so the rim refracts that too.
                        if (throughLayer != null && effectiveThroughDelta != null) {
                            if (throughIsFlat) scale(1f / rs, 1f / rs, pivot = Offset.Zero) { drawLayer(throughBaseLayer) }
                            else translate(-effectiveThroughDelta.x + pad, -effectiveThroughDelta.y + pad) {
                                        // The bar recording includes its fused accessory silhouette outside
                                        // its own bounds. Do not feed that copy back into the accessory.
                                        if (clipThroughToBounds && through != null) {
                                            clipRect(0f, 0f, through.sourceSize.width.toFloat(), through.sourceSize.height.toFloat()) {
                                                drawLayer(throughLayer)
                                            }
                                        } else drawLayer(throughLayer)
                                    }
                            // And a share of the raw backdrop again, added on top (rawShare).
                            if (blurRaw && lifted == null) {
                                // Recorded at the padded size in device px: undo this layer's scale.
                                scale(1f / rs, 1f / rs, pivot = Offset.Zero) {
                                    if (style.rawShare > broadShare) drawAdded(rawPage, 0f, 0f, style.rawShare - broadShare)
                                    if (blurRawLocal) {
                                        drawPageShare(rawPage, null, GlassBroadLiftMidFadeFilter, broadShare)
                                        drawPageShare(rawPage, GlassBroadShareColourFilter, GlassBroadShareColourFadeFilter, GlassBroadShareColour * localWeight)
                                        drawPageShare(rawPage, GlassBroadShareColourFilter, GlassBroadShareRiseFilter, broadShare)
                                        val barClip = if (through != null) {
                                            val tl = (-effectiveThroughDelta.x + pad) * rs
                                            val tt = (-effectiveThroughDelta.y + pad) * rs
                                            val tw = through.sourceSize.width.toFloat() * rs
                                            val th = through.sourceSize.height.toFloat() * rs
                                            Path().apply {
                                                addRoundRect(RoundRect(tl, tt, tl + tw, tt + th, CornerRadius(th * 0.5f)))
                                            }.also { clip ->
                                                clipPath(clip) {
                                                    drawBroadLift(rawPage, GlassBroadLiftFloorFilter, rawPage, GlassBroadLiftFloorFadeFilter, localWeight, BlendMode.Lighten)
                                                }
                                            }
                                        } else null
                                        drawBroadLift(rawLocalLayer, GlassBroadLiftMidFilter, rawPage, GlassBroadLiftMidFadeFilter,
                                            GlassBroadContentLiftCeil * localWeight, BlendMode.Plus)
                                        if (barClip != null) {
                                            clipPath(barClip) {
                                                drawLightPageTypeContrast(
                                                    rawLayer = rawPage,
                                                    source = page,
                                                    rs = rs,
                                                    sourceDx = -effectiveDelta.x + pad,
                                                    sourceDy = -effectiveDelta.y + pad,
                                                    share = localWeight,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (!blurRaw && style.rawShare > 0.001f) {
                                drawAdded(page, -effectiveDelta.x + pad, -effectiveDelta.y + pad, style.rawShare)
                            }
                        }
                      }
                    }
                    if (frostInRecording && !stands && !pictureStands) {
                        frostLayer.record(size = paddedSize) { backdropComposite() }
                        frostLayer.renderEffect = effects.frost(frostSigmaPx, frostRadiusPx)
                    }
                    if (lifted != null) {
                        baseLayer.record(size = paddedSize) { backdropComposite() }
                        lift.record(liftedLayer, baseLayer, paddedSize, rawLayer, rawLocalLayer,
                            page = lifted.once, pageLayer = lifted.picture, pageAt = Offset(pad - effectiveDelta.x, pad - effectiveDelta.y) * rs, scale = rs,
                            bar = Rect(Offset(pad - effectiveThroughDelta!!.x, pad - effectiveThroughDelta.y) * rs, through!!.sourceSize * rs),
                            weights = GlassLiftWeights(style.rawShare - broadShare, broadShare, GlassBroadShareColour * localWeight, localWeight, GlassBroadContentLiftCeil * localWeight))
                    }
                    if (!stands && !pictureStands) glassLayer.record(size = IntSize(paddedSize.width, paddedSize.height + stripSize.height).offGrid()) {
                      if (frostInRecording) drawLayer(frostLayer) else if (lifted != null) drawLayer(liftedLayer) else backdropComposite()
                      // The strip goes in LAST: the ground fill and the backdrop above are drawn
                      // over the whole layer, strip rows included, and would paint over it.
                      if (useWide) {
                          translate(0f, paddedSize.height.toFloat()) { drawLayer(wideLayer) }
                      }
                    }
                    glassLayer.renderEffect = effect
                    // Glass lying on this glass looks through it: the material, evaluated once into a layer of its
                    // own and drawn here and in the picture, on the page as this panel sees it.
                    val material = pictured?.also { if (!pictureStands) with(it) { take(glassLayer, paddedSize) } }?.material
                        ?: if (made != null && glassPiecesStand) keptLayer.also { if (!stands || keptOf.pictureOf != paddedSize) { keptOf.pictureOf = paddedSize; kept.record(it, glassLayer, paddedSize, follows = source.takeIf { rides == null }, ages = rides == null, onPanel = state.onPanel); keptOf.times = kept.times } }
                        // A lens draws what lies under it several times over.
                        else if (glassEffectsKeepOneArea && !refractContent && lent()) keptLayer.also { kept.record(it, glassLayer, paddedSize, follows = glassLayer) }
                        else glassLayer
                    if (pictured != null) {
                        val panel = size
                        if (!pictureStands) recordOnce(pictured.page, pictured.whole, pictured.pageOnce, state.sourceSize.roundToIntSize()) {
                            drawLayer(source)
                            translate(effectiveDelta.x, effectiveDelta.y) {
                                if (style.dimmingLayer > 0f) drawRoundRect(Color.Black.copy(alpha = style.dimmingLayer), size = panel,
                                    cornerRadius = CornerRadius(radii.getOrElse(0) { 0f }))
                                scale(1f / rs, 1f / rs, pivot = Offset.Zero) { translate(-pad * rs, -pad * rs) { drawLayer(material) } }
                            }
                        }
                        if (picture!!.picture !== pictured.page) picture.picture = pictured.page
                    }
                    // The same shadow again, this time on the page, so the panel actually casts
                    // one. The copy inside the recording is what the rim bends; this is what a
                    // viewer sees around the panel. Drawn first, so the material lands on top of
                    // it and the two never show as separate shadows.
                    withGlassMaterialPull(pullDeformation, materialPressX, materialPressY) {
                        if (contactShadowAlpha > 0f) {
                            scale(1f / rs, 1f / rs, pivot = Offset.Zero) {
                                translate(-pad * rs, -pad * rs) { drawLayer(shadow) }
                            }
                        }
                        if (style.dimmingLayer > 0f) {
                            drawRoundRect(
                                color = Color.Black.copy(alpha = style.dimmingLayer),
                                cornerRadius = CornerRadius(radii.getOrElse(0) { 0f }),
                                size = size,
                            )
                        }
                    }
                    if (useEndpoint) {
                        val crop = lensCrop
                        val inkEffect = effects.content(fullUniforms.copy(cropX = crop.inkX.toFloat(), cropY = crop.inkY.toFloat()))
                        val inkStrip = if (packedEndpoint) crop.size.height.toFloat() else 0f
                        val apertureEffect = effects.endpoint(
                            fullUniforms.copy(inkStrip = inkStrip, cropX = crop.x.toFloat(), cropY = crop.y.toFloat()))
                        if (inkEffect != null && apertureEffect != null) {
                            contentLayer.renderEffect = inkEffect
                            // Calm keeps native-resolution B1 and ink in separate strips. The
                            // aperture composes them in float before the single output write.
                            // Legacy retains its original rounded C1 layer and pixels.
                            val endpointSize = if (packedEndpoint) {
                                IntSize(crop.size.width, crop.size.height * 2)
                            } else crop.size
                            endpointLayer.record(size = endpointSize.offGrid()) {
                                val b1: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
                                    translate(-crop.x.toFloat(), -crop.y.toFloat()) {
                                        scale(1f / rs, 1f / rs, pivot = Offset.Zero) { drawLayer(glassLayer) }
                                    }
                                }
                                val ink: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
                                    translate((crop.inkX - crop.x).toFloat(), (crop.inkY - crop.y).toFloat()) { drawLayer(contentLayer) }
                                }
                                if (!packedEndpoint) {
                                    b1()
                                    ink()
                                } else {
                                    clipRect(0f, 0f, crop.size.width.toFloat(), inkStrip) { b1() }
                                    translate(top = inkStrip) {
                                        clipRect(0f, 0f, crop.size.width.toFloat(), inkStrip) { ink() }
                                    }
                                }
                            }
                            // Times aperture coverage: (m C1, m), replaced over C0 in one draw.
                            endpointLayer.renderEffect = apertureEffect
                            withGlassMaterialPull(pullDeformation, materialPressX, materialPressY) {
                                translate(crop.x - pad, crop.y - pad) { drawLayer(endpointLayer) }
                            }
                            return@drawWithContent
                        }
                    }
                    if (made != null && !glassEffectsKeepOneArea && (pullDeformation != GlassPullDeformation.None || materialPressX != 1f || materialPressY != 1f)) {
                        drawGlassPulled(pulled, pulledLayer, kept, keptLayer, paddedSize, rs, pad, pullDeformation, materialPressX, materialPressY)
                    } else withGlassMaterialPull(pullDeformation, materialPressX, materialPressY) {
                        scale(1f / rs, 1f / rs, pivot = Offset.Zero) {
                            translate(-pad * rs, -pad * rs) {
                                // In a process's first few draws, a resting or joined panel also runs the full program on the four
                                // pixels at the corner of its margin, where the material is transparent: nothing
                                // is drawn, but the GPU pipeline is built now, in the frame that builds the resting
                                // one, and not about a second into the first screen that needs it (#100, #71).
                                // They go in the panel's middle, once that is on the screen: a draw outside it is dropped, and
                                // the margin of a bar near the edge lies there (a first tap of 1.03 s on a Galaxy S24+).
                                // More than one draw, because a panel that is still transparent drops it too. The clip is what keeps it
                                // to four pixels: the effect fills all of its clip, so without one it draws the whole panel here.
                                // The endpoint layer is idle here: a resting panel never composites an endpoint.
                                if (glassFullProgramWarmUps > 0 && glassFirstStart == GlassFirstStart.Done && coordinates.showsItsMiddle() &&
                                    glassProgramFor(uniforms, canFuse = fuse != null || neckLink != null, joins).let {
                                        it == GlassProgram.Resting || it == GlassProgram.Joined
                                    }
                                ) {
                                    glassFullProgramWarmUps--
                                    endpointLayer.record(size = IntSize(2, 2)) { drawRect(state.background) }
                                    endpointLayer.renderEffect = createGlassRenderEffect(uniforms, GlassProgram.Full)
                                    translate((pad + size.width / 2f) * rs, (pad + size.height / 2f) * rs) { clipRect(right = 2f, bottom = 2f) { drawLayer(endpointLayer) } }
                                }
                                drawLayer(material)
                            }
                        }
                    }
                    // The content pass: the same field and the same bend, over the material.
                    val contentEffect = if (refractContent) effects.content(uniforms) else null
                    if (contentEffect != null) {
                        contentLayer.renderEffect = contentEffect
                        withGlassMaterialPull(pullDeformation, materialPressX, materialPressY) {
                            scale(1f / rs, 1f / rs, pivot = Offset.Zero) {
                                translate(-pad * rs, -pad * rs) { drawLayer(contentLayer) }
                            }
                        }
                    } else {
                        if (contentPull != null) withGlassMaterialPull(contentPull.pull, contentPull.pressX, contentPull.pressY) {
                            this@drawWithContent.drawContent() } else drawContent()
                    }
                    return@drawWithContent
                }
            }

            withGlassMaterialPull(pullDeformation, materialPressX, materialPressY) {
                drawGlassFallback(style, light, shape, standIn, body, poseBody, materialize)
            }
            if (contentPull != null) withGlassMaterialPull(contentPull.pull, contentPull.pressX, contentPull.pressY) {
                this@drawWithContent.drawContent() } else drawContent()
        }
}

/** What a piece's kept picture was made from; null while it is drawn as it is. */
private class GlassKeptOf {
    private var value: List<Any?>? = null
    private var neck = EMPTY_FUSE
    private var madeAt = 0L
    private var madeIn = 0
    private var on: FloatArray? = null

    /** The size of the kept picture, null while there is none. */
    var pictureOf: IntSize? = null

    /** [GlassOnce.times] when it was last made from here; any more of them were its age, and took the neck as it was drawn then. */
    var times = 0

    /**
     * Whether the picture still stands for a piece made from [made] and [uniforms]; if not, it is taken to be made from them now. The bar and
     * the button draw a neck each and yield within two pixels past its middle: half a pixel off on both sides, they still meet.
     * From a fifth of a pixel on it is made anew in a frame in which no other piece is.
     * One that [rides] on moving glass was recorded for where it was then, so it is made anew from here as it ages, not by [GlassOnce].
     * [rides] is the part of that glass's picture it can see (four numbers), its place on the glass, which as the difference of two moving ones
     * flickers by a pixel, and the glass's place on the page: once that is [far] from where it was, the glass itself shows another part of the page.
     */
    fun stands(made: List<Any?>, uniforms: GlassUniforms, times: Int, rides: FloatArray?, far: Float, exact: Boolean = false): Boolean {
        val now = uniforms.fuse + floatArrayOf(uniforms.fuseRadius, uniforms.fuseWidth)
        val same = made == value; val renewed = same && times != this.times
        this.times = times
        if (!renewed) {
            val moved = if (same) now.indices.maxOf { abs(now[it] - neck[it]) } else Float.MAX_VALUE
            // Not under way: it is as it was or it is made anew.
            if (exact && moved == 0f) return true
            val age = if (rides != null) GlassTurn.millis - madeAt else 0L
            val stands = if (GlassTravel.lenses > GlassTravel.panels || rides != null && differ(rides, on, 6..7) > far) GlassKeptMillis else GlassRiderKeptMillis
            val elsewhere = rides != null && (differ(rides, on, 0..3) > .5f || differ(rides, on, 4..5) > 1.5f)
            // Never in two frames of three for its age alone: where frames are slow, making it in each of them is what keeps them slow.
            val rests = rides != null && same && GlassTurn.frame - madeIn < 3
            if (!exact && moved < .2f && (age < stands / 2 || rests) && !elsewhere ||
                !GlassTurn.of(this, must = exact || moved >= .5f || age >= stands && !rests || elsewhere)) return true
        }
        value = made; neck = now; madeAt = GlassTurn.millis; madeIn = GlassTurn.frame; on = rides
        return renewed
    }

    fun drop() { value = null }

    private fun differ(a: FloatArray, b: FloatArray?, of: IntRange) = if (b == null) Float.MAX_VALUE else of.maxOf { abs(a[it] - b[it]) }
}

/** What [withGlassMaterialPull] around the kept [layer] would show, with the pull in the sampling ([GlassPulled]). */
private fun DrawScope.drawGlassPulled(
    pulled: GlassPulled, into: GraphicsLayer, kept: GlassOnce, layer: GraphicsLayer, size: IntSize, rs: Float, pad: Float,
    pull: GlassPullDeformation, pressX: Float, pressY: Float,
) {
    // In the picture's own pixels: where the point that shows at [p] was before the pull.
    fun before(p: Offset) = (glassMaterialPullInverse(pull, pressX, pressY, center, p / rs - Offset(pad, pad)) + Offset(pad, pad)) * rs
    val o = before(Offset.Zero); val span = 1024f
    val x = (before(Offset(span, 0f)) - o) / span; val y = (before(Offset(0f, span)) - o) / span
    val area = x.x * y.y - x.y * y.x
    fun after(q: Offset): Offset { val d = q - o; return Offset((d.x * y.y - d.y * y.x) / area, (d.y * x.x - d.x * x.y) / area) }
    val corners = listOf(Offset.Zero, Offset(size.width.toFloat(), 0f), Offset(0f, size.height.toFloat()), Offset(size.width.toFloat(), size.height.toFloat())).map(::after)
    val at = IntOffset(floor(corners.minOf { it.x }).toInt(), floor(corners.minOf { it.y }).toInt())
    val room = IntSize(ceil(corners.maxOf { it.x }).toInt() - at.x, ceil(corners.maxOf { it.y }).toInt() - at.y)
    pulled.record(into, kept, layer, size, at, room, floatArrayOf(x.x, y.x, o.x, x.y, y.y, o.y))
    scale(1f / rs, 1f / rs, pivot = Offset.Zero) { translate(-pad * rs + at.x, -pad * rs + at.y) { drawLayer(into) } }
}

/** All but where the neck and the finger are; whether there is a neck, and whose, stays. */
private fun GlassUniforms.withoutPlaces(): GlassUniforms = copy(fuse = EMPTY_FUSE, fuseRadius = 0f, fuseWidth = sign(fuseWidth), touchX = 0f, touchY = 0f)

/** The layers [GlassMorphHandle.picture] is made of. Each is drawn from while its element is composed, never after. */
private class GlassPictureLayers(val material: GraphicsLayer, val page: GraphicsLayer, val whole: GraphicsLayer) {
    private val once = GlassOnce()
    val pageOnce = GlassOnce()

    init {
        // Kept as pixels: it is drawn on the screen and into every control on it, and the shader runs once for all of them.
        if (!glassDrawsOnce) material.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
    }

    /**
     * Has [material] stand for [glass]. Skiko keeps no layer as pixels, whatever its strategy: on the web each control on a sheet had the
     * sheet's shader and all its blurs run again, several times over, and a control on that control as often again.
     */
    fun DrawScope.take(glass: GraphicsLayer, size: IntSize) =
        if (glassDrawsOnce) once.record(material, glass, size, follows = glass) else material.record(size = size) { drawLayer(glass) }
}

@Composable
private fun rememberGlassPicture(of: GlassMorphHandle): GlassPictureLayers {
    val material = rememberGraphicsLayer()
    val page = rememberGraphicsLayer()
    val whole = rememberGraphicsLayer()
    val layers = remember(material, page, whole) { GlassPictureLayers(material, page, whole) }
    DisposableEffect(of, page) { onDispose { if (of.picture === page) of.picture = null } }
    return layers
}

/**
 * A rounded rect that an element's outline fuses with, given in that element's own coordinates.
 *
 * [bounds] is where it sits relative to the element's top-left corner, [cornerRadius] its corner,
 * and [smoothing] how wide the fusion is: the surface bows out by about a quarter of it where the
 * two outlines cross, and beyond it each shape is untouched. iOS 27's tab bar fuses at 16 dp.
 */
@Immutable
class GlassFuse(
    val bounds: DpRect,
    val cornerRadius: Dp,
    val smoothing: Dp = 16.dp,
    /**
     * Keep [bounds] fixed in layout while this element's material grows or strains under touch.
     * Use it for a separate neighbouring control the material should reach for, such as a tab
     * bar's search button: the press expansion closes the gap and the two join through a neck,
     * while the neighbour itself stays put. False moves the rect with the material.
     */
    val anchored: Boolean = false,
) {
    /**
     * The neighbour's own press and pull ([GlassTabBarAccessory.link]); [bounds] is then where it
     * is laid out. Read while drawing, after the neighbour has published this frame's value, so the
     * outline does not trail a fast-moving neighbour by a frame.
     */
    internal var follow: GlassAccessoryLink? = null

    /** centre x, centre y (relative to the element's centre), half width, half height, radius, smoothing. */
    internal fun toPx(size: Size, density: Density): FloatArray = with(density) {
        val l = bounds.left.toPx()
        val t = bounds.top.toPx()
        val r = bounds.right.toPx()
        val b = bounds.bottom.toPx()
        follow?.let { link ->
            val drawn = link.drawing.drawing.accessoryExtents((r - l) / 2f, (b - t) / 2f)
            // A stretched accessory is an ellipse; the outline reaches for the stadium inside it.
            val stadium = glassInscribedStadium(drawn[2], drawn[3])
            return floatArrayOf(
                (l + r) / 2f + drawn[0] - size.width / 2f,
                (t + b) / 2f + drawn[1] - size.height / 2f,
                stadium[0], stadium[1], stadium[2], smoothing.toPx(),
            )
        }
        floatArrayOf(
            (l + r) / 2f - size.width / 2f,
            (t + b) / 2f - size.height / 2f,
            (r - l) / 2f,
            (b - t) / 2f,
            cornerRadius.toPx(),
            smoothing.toPx(),
        )
    }

    /**
     * [toPx] in the material's own space: for an [anchored] fuse, undoes the press and pull
     * transform the material is drawn with, so the rect lands where it was laid out.
     */
    internal fun toMaterialPx(
        size: Size, density: Density, pull: GlassPullDeformation, pressX: Float, pressY: Float,
    ): FloatArray {
        val f = toPx(size, density)
        if (!anchored) return f
        val centre = glassMaterialPullInverse(pull, pressX, pressY, Offset(size.width / 2f, size.height / 2f),
            Offset(f[0] + size.width / 2f, f[1] + size.height / 2f))
        val a = pull.angleDegrees * kotlin.math.PI / 180.0
        val c2 = (kotlin.math.cos(a) * kotlin.math.cos(a)).toFloat()
        val s2 = 1f - c2
        val ex = (pressX * (pull.along * c2 + pull.across * s2)).coerceAtLeast(1e-3f)
        val ey = (pressY * (pull.along * s2 + pull.across * c2)).coerceAtLeast(1e-3f)
        val e = kotlin.math.sqrt(ex * ey)
        return floatArrayOf(centre.x - size.width / 2f, centre.y - size.height / 2f,
            f[2] / ex, f[3] / ey, f[4] / e, f[5] / e)
    }

    override fun equals(other: Any?): Boolean =
        other is GlassFuse && bounds == other.bounds && cornerRadius == other.cornerRadius &&
            smoothing == other.smoothing && anchored == other.anchored

    override fun hashCode(): Int =
        ((bounds.hashCode() * 31 + cornerRadius.hashCode()) * 31 + smoothing.hashCode()) * 31 + anchored.hashCode()
}

internal val EMPTY_FUSE = FloatArray(4)

internal val EMPTY_BODY = FloatArray(4)

/** The pose map at identity: A = I, no taper, no accommodation. */
internal val IDENTITY_POSE_A = floatArrayOf(1f, 0f, 0f, 1f)
internal val EMPTY_POSE_C = FloatArray(4)
internal val EMPTY_POSE_D = floatArrayOf(1f, 1f, 1f, 0f)
/** No squircle: the capsule (#93). */
internal val EMPTY_POSE_E = floatArrayOf(0f, 3f, 0f, 0f)

/**
 * A [share] of a layer added (not blended) on top of what is already drawn: how the measured
 * tab-bar lens shows the raw content behind the bar over the bar's own output
 * ([GlassStyle.rawShare]).
 */
/** The shape a panel's contact shadow is cast by, in the panel's own px frame. */
internal data class GlassShadowCaster(val rect: Rect, val radius: Float) {
    /**
     * The lower edge of the caster's outline: the bottom run and the lower 40 degrees of each rounded end, as a path
     * to stroke. The sides and top are left out, where the lens hides them or iOS draws no shadow (#104).
     */
    fun lowerArc(): Path {
        val r = radius.coerceAtMost(rect.height / 2f)
        val cy = rect.bottom - r
        val left = Rect(rect.left, cy - r, rect.left + 2f * r, cy + r)
        val right = Rect(rect.right - 2f * r, cy - r, rect.right, cy + r)
        return Path().apply {
            arcTo(left, 130f, -40f, true)
            lineTo(rect.right - r, rect.bottom)
            arcTo(right, 90f, -40f, false)
        }
    }
}

/**
 * The shadow under light `GlassTabBarStyle.Calm()`'s held lens: a blurred stroke of the lens's lower outline, [offset] below
 * it, instead of a blurred rounded rectangle (#104). iOS's shadow reads 251 at the lens's lower rim, darkens to 242 about
 * 5 dp below it and is gone by 13 dp (IMG_7049, rows 656-696); a rectangle's shadow can only fade away from the rim.
 * [gain] multiplies the style's shadow alpha (0.35 of 0.14).
 */
internal data class GlassShadowRing(
    val gain: Float,
    val offset: Dp,
    val width: Dp,
    val blur: Dp,
    val minHalfHeight: Dp = 0.dp,
    /**
     * The rim of a bubble on a control, which casts this shadow; null keeps the tab bar's lens. It travels here because one more parameter of
     * [liquidGlassCore] would pass 32, and the second mask of its defaults then shows in the public ABI dump.
     */
    val lensRim: GlassLensRim? = null,
)

/**
 * The contact shadow's caster: the panel ([size], corner [radius]) or, for a selector, the body
 * drawn inside its node: the two-disk [body], or the pose body's capsule mapped through its
 * matrix (its bend left out; the shadow is blurred well past it).
 */
internal fun glassShadowCaster(size: Size, radius: Float, body: GlassBody?, pose: GlassPoseRender?): GlassShadowCaster {
    val cx = size.width / 2f; val cy = size.height / 2f
    if (pose != null) {
        val a = pose.a; val spine = pose.d[0]; val r = pose.d[1]; val scaleX = pose.d[2]
        val hx = spine + r * scaleX; val hy = r
        val ex = abs(a[0]) * hx + abs(a[1]) * hy
        val ey = abs(a[2]) * hx + abs(a[3]) * hy
        val x = cx + pose.c[0]; val y = cy + pose.c[1]
        return GlassShadowCaster(Rect(x - ex, y - ey, x + ex, y + ey), kotlin.math.min(ex, ey))
    }
    if (body != null) {
        val half = kotlin.math.max(body.leftRadius, body.rightRadius)
        return GlassShadowCaster(Rect(body.leftCentreX - body.leftRadius, body.cy - half,
            body.rightCentreX + body.rightRadius, body.cy + half), half)
    }
    return GlassShadowCaster(Rect(Offset.Zero, size), radius)
}

/** [layer] at [share] of its opacity, composited normally. */
private fun DrawScope.drawShare(layer: GraphicsLayer, share: Float) {
    if (share <= 0f) return
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(-1e4f, -1e4f, 1e4f, 1e4f), Paint().apply { alpha = share })
        drawLayer(layer)
        canvas.restore()
    }
}

/**
 * #72/#192 broad-content & light-page lift for the dark Calm held lens (internal, no public API fields).
 * Pass 1 lifts dark bar-interior pixels over bright neighbours via BlendMode.Lighten against `26.2 + 1.93 * luma(B50)`
 * (the 50 dp blur already in [rawLayer], clipped to the bar capsule so the dark crescent above/below the bar is
 * untouched and applied identically at every tab position): inactive on pure black (`26.2 < held-bar 52`), matches
 * iOS 65-67 across docs/2 dark cards without over-lifting the bottom band.
 * Pass 2 adds a capped neutral lift (+31/255 across luma 41..53) from an 18 dp Gaussian of the raw page,
 * separating broad dark-page shapes (avatars/cards, #72 curve72) from thin text strokes (hazescore text p90).
 * Passes 1 and 2 are neutral and measured on dark pages only (`luma(B50) <= 52`). Over a brighter page they covered the
 * page's colour, and from a luma of about 119 the floor drew solid white. iOS keeps the colour: on a light blue card
 * (D-parked-dark, page 60/181/246) the bar reads 40/199/255 and the held lens over it 31/248/255. Both passes fade
 * out linearly from the last measured dark page level, 52, to 72 ([drawBroadLift]).
 * The share of the page added under them, half of it, was measured on the same dark pages and on white, and brightened a
 * coloured page by half on every channel. At the same spot without and with the lens iOS reads 31/200/255 -> 31/253/255,
 * 45/150/208 -> 44/168/237, 42/140/196 -> 43/161/240 and 42/148/208 -> 44/172/243 (bar to lens, D-parked-dark 30-36 s): red
 * stays, green and blue rise. The 50 dp blur these passes go by also takes in the black above the card, so its luma at those
 * four spots is only 97, 88, 65 and 78 (estimated from the frame): the lift of the dark pages is already over there. So the
 * share fades out over the same 52 to 72, and .14 of the page with its colours drawn 1.8 times apart takes its place, which
 * rises to half between luma 122 and 219 ([drawPageShare]). Authored against those pairs, in arithmetic green within 11
 * levels at the last three (32 short at the first, whose blue is full), blue within 11, red within 1 but for 14 at the spot
 * at 65. Greys between 52 and 219 have no reading; they follow the same luma law.
 * Pass 3 ([drawLightPageTypeContrast]) restores dark-type contrast on light pages (`luma(B50) >= 180`) via
 * BlendMode.Darken against `186 + 0.33 * luma(source)` while leaving dark pages (`luma(B50) <= 52`), plain white, and
 * flat-231 grounds untouched.
 */
private val GlassBroadContentLiftBlur = 18.dp
private const val GlassBroadContentLiftCeil = 31f / 255f
// The filters below are made on first use: Compose 1.13 refuses any before a window or a scene has registered its graphics.
private val GlassBroadLiftFloorFilter: ColorFilter by lazy {
    val s = 1.93f
    val o = 26.2f
    val r = 0.299f * s; val g = 0.587f * s; val b = 0.114f * s
    ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        r, g, b, 0f, o,
        r, g, b, 0f, o,
        r, g, b, 0f, o,
        0f, 0f, 0f, 1f, 0f,
    )))
}
/** 126.6 at luma 52, where the floor stops being measured, falling to the floor's own 26.2 at luma 72. */
private val GlassBroadLiftFloorFadeFilter: ColorFilter by lazy { glassLumaRamp(slope = -5.02f, offset = 387.6f) }
/** Full weight up to luma 52, none from 72. */
private val GlassBroadLiftMidFadeFilter: ColorFilter by lazy { glassLumaRamp(slope = -12.75f, offset = 918f) }
/** No weight up to luma 52, full from 72. */
private val GlassBroadShareColourFadeFilter: ColorFilter by lazy { glassLumaRamp(slope = 12.75f, offset = -663f) }
/** The share of a coloured page's light a held dark lens adds to its bar. */
private const val GlassBroadShareColour = 0.14f
/** No weight up to luma 122, full from 219. */
private val GlassBroadShareRiseFilter: ColorFilter by lazy { glassLumaRamp(slope = 2.629f, offset = -320.7f) }
/** The page with its colours 1.8 times as far from its luma. */
private val GlassBroadShareColourFilter: ColorFilter by lazy {
    val c = 1.8f
    val r = 0.299f * (1f - c); val g = 0.587f * (1f - c); val b = 0.114f * (1f - c)
    ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        r + c, g, b, 0f, 0f,
        r, g + c, b, 0f, 0f,
        r, g, b + c, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )))
}

/**
 * How far a held lens is the dark tab bar's: its outline tone over its formation is .36 there at every formation and .97 and
 * more on the light one. 0 on every lens without that bar's wide band. The panel shader makes the same test (`darkLens` in
 * GlassShaderSource).
 */
internal fun GlassStyle.darkLensShare(): Float {
    if (heldEdgeTone < .001f || heldLens < .0001f || bodyBandScale <= 1f) return 0f
    val t = ((heldEdgeTone / heldLens - .55f) / .3f).coerceIn(0f, 1f)
    return 1f - t * t * (3f - 2f * t)
}

/** A grey of `offset + slope * luma`, 0-255. */
private fun glassLumaRamp(slope: Float, offset: Float): ColorFilter {
    val r = 0.299f * slope; val g = 0.587f * slope; val b = 0.114f * slope
    return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        r, g, b, 0f, offset,
        r, g, b, 0f, offset,
        r, g, b, 0f, offset,
        0f, 0f, 0f, 1f, 0f,
    )))
}
private val GlassBroadLiftDarkPageGuardFilter: ColorFilter by lazy {
    val s = -2.0f
    val o = 360f
    val r = 0.299f * s; val g = 0.587f * s; val b = 0.114f * s
    ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        r, g, b, 0f, o,
        r, g, b, 0f, o,
        r, g, b, 0f, o,
        0f, 0f, 0f, 1f, 0f,
    )))
}
private val GlassBroadLiftLightTypeFilter: ColorFilter by lazy {
    val s = 0.33f
    val o = 186f
    val r = 0.299f * s; val g = 0.587f * s; val b = 0.114f * s
    ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        r, g, b, 0f, o,
        r, g, b, 0f, o,
        r, g, b, 0f, o,
        0f, 0f, 0f, 1f, 0f,
    )))
}
private val GlassBroadLiftMidFilter: ColorFilter by lazy {
    val s = 255f / 12f
    val o = -41f * s
    val r = 0.299f * s; val g = 0.587f * s; val b = 0.114f * s
    ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        r, g, b, 0f, o,
        r, g, b, 0f, o,
        r, g, b, 0f, o,
        0f, 0f, 0f, 1f, 0f,
    )))
}

/**
 * Preserve dark type legibility under the dark Calm held lens over light pages (#192):
 * [rawLayer] through [GlassBroadLiftDarkPageGuardFilter] (`360 - 2 * luma(B50)`) fills the Darken layer with 255 on
 * every dark page (`luma(B50) <= 52`, making the Darken pass a 100% no-op) and 0 on light pages (`luma(B50) >= 180`).
 * Adding [source] through [GlassBroadLiftLightTypeFilter] (`186 + 0.33 * luma(source)`) keeps white/231 grounds at 255
 * and sets how light dark type reads under the lens. The offset is measured on real type (iOS recording T192-dark,
 * black ink on white, the regular dark bar): stroke cores read 185-190 and the patch p10 196-206; this renderer reads
 * 189-190 and 196-200 (desktop). The slope is authored and was rendered at 0.33 only; at least 0.30 keeps a 231 ground
 * at 255. The earlier `114 + 0.65` was fitted on the 1 dp stripes of GlassCalmBarRenderTest to a patch percentile that is
 * mostly paper, and read real type at 121-123. The higher offset also moves where the pass begins to act on black ink up
 * the page-brightness range (by arithmetic, from about `luma(B50)` 120 to 155); mid-tone pages are not measured.
 */
private fun DrawScope.drawLightPageTypeContrast(
    rawLayer: GraphicsLayer,
    source: GraphicsLayer,
    rs: Float,
    sourceDx: Float,
    sourceDy: Float,
    share: Float,
) {
    drawIntoCanvas { canvas ->
        val outerPaint = Paint().apply {
            alpha = share.coerceIn(0f, 1f)
            blendMode = BlendMode.Darken
        }
        val bounds = Rect(-1e4f, -1e4f, 1e4f, 1e4f)
        canvas.saveLayer(bounds, outerPaint)
        drawAdded(rawLayer, 0f, 0f, 1f, GlassBroadLiftDarkPageGuardFilter, BlendMode.SrcOver)
        scale(rs, rs, pivot = Offset.Zero) {
            drawAdded(source, sourceDx, sourceDy, 1f, GlassBroadLiftLightTypeFilter, BlendMode.Plus)
        }
        canvas.restore()
    }
}

/** Composite [layer] through [lift] with [blendMode] at [share], held under [fade] of the broad page blur [page]. */
private fun DrawScope.drawBroadLift(
    layer: GraphicsLayer,
    lift: ColorFilter,
    page: GraphicsLayer,
    fade: ColorFilter,
    share: Float,
    blendMode: BlendMode,
) {
    drawIntoCanvas { canvas ->
        val paint = Paint().apply {
            alpha = share.coerceIn(0f, 1f)
            this.blendMode = blendMode
        }
        canvas.saveLayer(Rect(-1e4f, -1e4f, 1e4f, 1e4f), paint)
        drawAdded(layer, 0f, 0f, 1f, lift, BlendMode.SrcOver)
        drawAdded(page, 0f, 0f, 1f, fade, BlendMode.Darken)
        canvas.restore()
    }
}

/** Add [share] of the broad page blur [page], seen through [colour], weighted by [weight] of that same blur. */
private fun DrawScope.drawPageShare(page: GraphicsLayer, colour: ColorFilter?, weight: ColorFilter, share: Float) {
    if (share <= 0f) return
    drawIntoCanvas { canvas ->
        val paint = Paint().apply {
            alpha = share.coerceIn(0f, 1f)
            blendMode = BlendMode.Plus
        }
        canvas.saveLayer(Rect(-1e4f, -1e4f, 1e4f, 1e4f), paint)
        drawAdded(page, 0f, 0f, 1f, colour, BlendMode.SrcOver)
        drawAdded(page, 0f, 0f, 1f, weight, BlendMode.Modulate)
        canvas.restore()
    }
}

/** Composite a layer with [blendMode] (default BlendMode.Plus) at [share] alpha, optionally through [colorFilter]. */
private fun DrawScope.drawAdded(
    layer: GraphicsLayer,
    dx: Float,
    dy: Float,
    share: Float,
    colorFilter: ColorFilter? = null,
    blendMode: BlendMode = BlendMode.Plus,
) {
    drawIntoCanvas { canvas ->
        val paint = Paint().apply {
            alpha = share.coerceIn(0f, 1f)
            this.blendMode = blendMode
            this.colorFilter = colorFilter
        }
        // Bounds are a hint; Skia intersects them with the clip.
        canvas.saveLayer(Rect(-1e4f, -1e4f, 1e4f, 1e4f), paint)
        translate(dx, dy) { drawLayer(layer) }
        canvas.restore()
    }
}

/**
 * The largest pad a selector body has needed so far. A body's optical band follows its deformation,
 * so the pad derived from it ([recordPad]) changed on most frames of a gesture, and every new padded
 * size reallocated the node's layers. On Android the first frame at a new size also compiled a new GPU
 * pipeline for the glass shader: one 265 ms frame on the first tap after install on a Pixel 7 (#71,
 * review/atlas/first-tap-fix-2026-10-20). Held at its largest, the allocation stays put; a larger pad only
 * records more margin, and the recording, the shader's `uPad` and the draw-back all use the held value.
 */
internal class GlassPadFloor {
    private var pad = 0f

    /**
     * The pad to record with: the largest body pad held so far ([needed] raises it), or [fused] when
     * a fuse needs more. [fused] is never held, so the layer returns to the body's size once the
     * fuse lets go.
     */
    fun hold(needed: Float, fused: Float = needed): Float {
        if (needed > pad) pad = needed
        return maxOf(pad, fused)
    }
}

/**
 * The part of the padded frame a pose lens's two native-resolution passes draw in: its ink ([GLASS_CONTENT_SHADER_SOURCE])
 * and its aperture ([GLASS_ENDPOINT_SHADER_SOURCE]). The frame's margin is there for the material's wide kernel, which
 * neither of the two reads, and it is most of the frame: 644 x 471 px round a 190 x 130 px lens on a 720 px phone, where
 * the two cost 17 ms a frame whatever resolution the material ran at. Outside the outline and its contour both passes
 * return nothing, so the crop changes no pixel.
 *
 * The corners are whole pixels and the sizes go in steps of [Step] about the node's centre. A size is held at its largest,
 * so that the layers are not allocated anew on every frame of a gesture, until it was over twice the need for [Patience]
 * frames: one far pull does not leave the lens slow.
 */
internal class GlassLensCrop {
    var x = 0; private set
    var y = 0; private set
    var size = IntSize.Zero; private set
    var inkX = 0; private set
    var inkY = 0; private set
    var inkSize = IntSize.Zero; private set
    private val aperture = Held()
    private val ink = Held()

    @OptIn(LiquidGlassDiagnosticApi::class)
    fun fit(panel: Size, pad: Float, frame: IntSize, uniforms: GlassUniforms, pose: GlassPoseRender?) {
        if (pose == null || uniforms.shapeKind >= 0.5f || LiquidGlassDiagnostics.wholeLensFrame) {
            x = 0; y = 0; size = frame; inkX = 0; inkY = 0; inkSize = frame
            return
        }
        val lens = lensHalf(pose.a, pose.c, pose.d)
        var halfX = abs(pose.c[0]) + lens.width
        var halfY = abs(pose.c[1]) + lens.height
        if (uniforms.fuseWidth > 0f && uniforms.fuseAnchored < 0.5f) {
            halfX = maxOf(halfX, abs(uniforms.fuse[0]) + uniforms.fuse[2])
            halfY = maxOf(halfY, abs(uniforms.fuse[1]) + uniforms.fuse[3])
        }
        // The rim shows the page from .29 of the band outside the lens, and Skia gives a layer's shader only what lies under the layer.
        val neck = uniforms.lensNeck(lens, pose.c)
        val room = maxOf(neck, uniforms.refractBand * 0.5f)
        val centreX = pad + panel.width / 2f
        val centreY = pad + panel.height / 2f
        aperture.need(halfX + room + Contour, halfY + room + Contour)
        x = corner(centreX, aperture.x)
        y = corner(centreY, aperture.y)
        size = IntSize(frame.width - 2 * x, frame.height - 2 * y)
        // The ink a rim pixel shows can lie outside the lens: the held map reaches out by a share of the band, the older one
        // by the refraction depth, and a touch draws everything toward the finger.
        val reach = maxOf(uniforms.refractBand * 1.5f, uniforms.refractDepth * 1.25f) * (1f + abs(uniforms.inkSplit)) +
            0.08f * minOf(panel.width, panel.height) + neck + Contour
        ink.need(halfX + reach, halfY + reach)
        inkX = corner(centreX, ink.x)
        inkY = corner(centreY, ink.y)
        inkSize = IntSize(frame.width - 2 * inkX, frame.height - 2 * inkY)
    }

    private fun corner(centre: Float, half: Float): Int = (centre - half).toInt().coerceAtLeast(0)

    /** The half extents in use, in steps. */
    private class Held {
        var x = 0f; private set
        var y = 0f; private set
        private var loose = 0

        fun need(halfX: Float, halfY: Float) {
            val nx = ceil(halfX / Step) * Step
            val ny = ceil(halfY / Step) * Step
            loose = if (nx * ny * 2f < x * y) loose + 1 else 0
            if (loose > Patience) { x = nx; y = ny; loose = 0 } else { x = maxOf(x, nx); y = maxOf(y, ny) }
        }
    }

    private companion object {
        const val Step = 16f
        const val Patience = 30
    }
}

/** The light contour ends 2.3 px outside the outline; the frame's own size is cut to whole pixels. */
private const val Contour = 4f

/** Half the box round the pose body: the capsule's half extents through the map (GlassPoseFrame.verticalHalfExtent, made conservative for the taper). */
private fun lensHalf(a: FloatArray, c: FloatArray, d: FloatArray): Size {
    val radius = d[1]
    val along = d[0] + radius * maxOf(d[2], 1f)
    val taper = 1f + hypot(c[2], c[3]) * hypot(along, radius)
    return Size((abs(a[0]) * along + abs(a[1]) * radius) * taper, (abs(a[2]) * along + abs(a[3]) * radius) * taper)
}

/**
 * How far past its own outline a lens of half size [lens] about [c] draws its neck to the body it is joined to. The join changes a point
 * where the two distances lie within one smoothing width and bulges a quarter of that width, so a body farther than 1.25 widths
 * changes nothing: a held lens stays linked to the bar's search button however far away that is. A body that draws itself
 * ([GlassUniforms.fuseAnchored]) takes no room of its own.
 */
private fun GlassUniforms.lensNeck(lens: Size, c: FloatArray): Float {
    if (fuseWidth <= 0f) return 0f
    val apart = maxOf(abs(fuse[0] - c[0]) - lens.width - fuse[2], abs(fuse[1] - c[1]) - lens.height - fuse[3])
    return if (apart > fuseWidth * 1.25f) 0f else fuseWidth * 1.5f
}

/** What the three passes of a lens draw past the box round it, for beyondLens in [GLASS_POSE_SKSL]; 0 where they must look everywhere. */
@OptIn(LiquidGlassDiagnosticApi::class)
private fun GlassUniforms.lensReach(): Float =
    if (bodyKind < 1.5f || shapeKind >= 0.5f || LiquidGlassDiagnostics.wholeLensFrame || (fuseWidth > 0f && fuseAnchored < 0.5f)) 0f
    else lensNeck(lensHalf(poseA, poseC, poseD), poseC) + Contour

/**
 * This size for a layer that carries a glass shader, one pixel larger where it would fill its texture exactly.
 *
 * Android gives a layer a texture rounded up to [grid] pixels a side, and Skia builds a different GPU pipeline for an
 * image that fills its texture than for one that covers part of it. Glass changes size as it moves, so the first frame
 * to land on a multiple of the grid compiled the whole glass shader again: a 500 ms frame in the middle of the first
 * tap on a Pixel 7 (review/atlas/first-tap-layer-grid-2026-12-25). The extra pixel is margin past the pad.
 * Desktop and web textures follow another rule, [glassSideFillsTexture] (#78).
 */
internal fun IntSize.offGrid(grid: Int = glassLayerGrid): IntSize {
    fun fills(side: Int) = if (grid > 0) side % grid == 0 else glassSideFillsTexture(side)
    return IntSize(if (fills(width)) width + 1 else width, if (fills(height)) height + 1 else height)
}

/**
 * The render effects of one panel, rebuilt only when their inputs change. [GlassUniforms]
 * compares every field, so a frame whose backdrop moved but whose panel did not reuses the
 * effect it already has.
 */
internal class GlassEffectCache {
    private var panelUniforms: GlassUniforms? = null
    private var panelProgram: GlassProgram = GlassProgram.Full
    private var panelEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var contentUniforms: GlassUniforms? = null
    private var contentEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var endpointUniforms: GlassUniforms? = null
    private var endpointEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var wideSigma: Float = Float.NaN
    private var wideEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var shadowSigma: Float = Float.NaN
    private var rawSigma: Float = Float.NaN
    private var rawEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var rawLocalSigma: Float = Float.NaN
    private var rawLocalEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var shadowEffect: androidx.compose.ui.graphics.RenderEffect? = null

    /** [canFuse]: this surface was given a fuse or an accessory link, so it may join a neighbour at any frame. */
    fun panel(uniforms: GlassUniforms, canFuse: Boolean = true, joins: Boolean = false): androidx.compose.ui.graphics.RenderEffect? {
        val program = glassProgramFor(uniforms, canFuse, joins)
        if (uniforms != panelUniforms || program != panelProgram) {
            panelEffect = createGlassRenderEffect(uniforms, program)
            panelUniforms = uniforms
            panelProgram = program
            glassProgramProbe?.invoke(uniforms, program)
        }
        return panelEffect
    }

    fun content(uniforms: GlassUniforms): androidx.compose.ui.graphics.RenderEffect? {
        if (uniforms != contentUniforms) {
            contentEffect = createGlassContentRenderEffect(uniforms)
            contentUniforms = uniforms
        }
        return contentEffect
    }

    fun endpoint(uniforms: GlassUniforms): androidx.compose.ui.graphics.RenderEffect? {
        if (uniforms != endpointUniforms) {
            endpointEffect = createGlassEndpointRenderEffect(uniforms)
            endpointUniforms = uniforms
        }
        return endpointEffect
    }

    fun wide(sigmaPx: Float): androidx.compose.ui.graphics.RenderEffect? {
        if (sigmaPx != wideSigma) {
            wideEffect = createWideKernelEffect(sigmaPx)
            wideSigma = sigmaPx
        }
        return wideEffect
    }

    private var frostKey: Pair<Float, Float>? = null
    private var frostEffect: androidx.compose.ui.graphics.RenderEffect? = null

    /** The frost baked into the recording: a [sigmaPx] (backdropSigma) or else a legacy [radiusPx]. */
    fun frost(sigmaPx: Float, radiusPx: Float): androidx.compose.ui.graphics.RenderEffect {
        val key = sigmaPx to radiusPx
        if (key != frostKey) {
            val r = if (sigmaPx > 0f) platformBlurRadiusForSigma(sigmaPx) else radiusPx
            frostEffect = BlurEffect(r, r, TileMode.Clamp)
            frostKey = key
        }
        return frostEffect!!
    }

    /**
     * The raw page of [GlassStyle.rawShare], blurred by a Gaussian of [blurPx] sigma. Android's blur takes a radius
     * (sigma = 0.57735 * radius + 0.5), the desktop's takes the sigma itself, so the value goes through
     * [platformBlurRadiusForSigma] like the frost's: passed straight, Android blurred about 1.7x less than the fit.
     */
    fun raw(blurPx: Float): androidx.compose.ui.graphics.RenderEffect {
        if (blurPx != rawSigma) {
            val r = platformBlurRadiusForSigma(blurPx)
            rawEffect = BlurEffect(r, r, TileMode.Clamp)
            rawSigma = blurPx
        }
        return rawEffect!!
    }

    fun rawLocal(blurPx: Float): androidx.compose.ui.graphics.RenderEffect {
        if (blurPx != rawLocalSigma) {
            val r = platformBlurRadiusForSigma(blurPx)
            rawLocalEffect = BlurEffect(r, r, TileMode.Clamp)
            rawLocalSigma = blurPx
        }
        return rawLocalEffect!!
    }

    private var shadowPicture: List<Any?>? = null

    /** Whether the shadow's layer has to be recorded: true the first time and whenever one of the values it is drawn from changed. */
    fun shadowChanged(vararg drawnFrom: Any?): Boolean {
        val picture = drawnFrom.asList()
        return (picture != shadowPicture).also { if (it) shadowPicture = picture }
    }

    fun shadow(blurPx: Float): androidx.compose.ui.graphics.RenderEffect {
        if (blurPx != shadowSigma) {
            // A sigma, like the raw page's: see [raw].
            val r = platformBlurRadiusForSigma(blurPx)
            shadowEffect = BlurEffect(r, r, TileMode.Decal)
            shadowSigma = blurPx
        }
        return shadowEffect!!
    }
}

/** The profile as the shader reads it: 0 legacy, 1 measured fold, 2 the held-lens family. */
internal val GlassProfile.uniform: Float
    get() = when (this) {
        GlassProfile.Legacy -> 0f
        GlassProfile.Measured -> 1f
        GlassProfile.Held -> 2f
        GlassProfile.Lens -> 3f
    }

/** What the current platform can do, so callers can choose a design that survives the gap. */
expect object LiquidGlassSupport {
    /** True when the full optical path — refraction, specular, adaptive tint — can run. */
    val hasShaders: Boolean

    /** True when at least the backdrop can be blurred. */
    val hasBackdropBlur: Boolean
}

/** The host can bind separately transformed material and ink inputs to one aperture effect. */
internal expect val supportsGlassEndpointInputs: Boolean

/** The step, in pixels, the platform rounds a layer's texture up to; 0 where [glassSideFillsTexture] decides. See [offGrid]. */
internal expect val glassLayerGrid: Int

/** Whether a layer [side] pixels long fills its texture exactly, where textures do not follow a [glassLayerGrid]. */
internal expect fun glassSideFillsTexture(side: Int): Boolean

/**
 * Corner radii in px, in the order the shader expects: TL, TR, BR, BL.
 *
 * A [GlassSquircleShape] produces a generic path outline, so the platform reader cannot see its
 * radii; it is intercepted here because a squircle *is* analytic — it is exactly what
 * `uCornerPower` describes — and routing it through the sampled field would be slower and less
 * exact for no reason.
 */
internal fun Shape.glassRadii(size: Size, layoutDirection: LayoutDirection, density: Density): FloatArray {
    if (this is GlassSquircleShape) {
        val r = with(density) { cornerRadius.toPx() }
            .coerceAtMost(minOf(size.width, size.height) / 2f)
        return floatArrayOf(r, r, r, r)
    }
    return cornerRadiiPx(size, layoutDirection, density)
}

/** True when the shape has no closed form and the shader has to read a measured field. */
internal fun Shape.needsSampledField(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): Boolean {
    if (this is GlassSquircleShape) return false
    if (size.width <= 0f || size.height <= 0f) return false
    return createOutline(size, layoutDirection, density) is Outline.Generic
}

internal expect fun Shape.cornerRadiiPx(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): FloatArray

/** #94: a widened held-lens band ([GlassStyle.bodyBandScale] > 1) narrows to this share where its rim faces down.
 * docs/2 8.6 s label 724 px against 457 at the full band (iOS 854); 0.55 gave 532. Authored. */
internal const val GlassHeldBandBottom = 0.3f

/**
 * A light round the finger pressing the glass, `strength x exp(-(r / reach)^2)` of full scale at distance r. It is light only:
 * unlike the press's own touch light it pulls nothing toward the finger. Internal: the tab bar passes it for the dark
 * `GlassTabBarStyle.Calm()` bar while it is held.
 */
internal data class GlassFingerLight(val strength: Float, val reach: Dp)

/**
 * A tab bar's own lights over its material, one argument for both: the public ABI takes up the defaults of an internal
 * function with more than 32 of them.
 */
internal data class GlassBarLight(val topShade: GlassTopShade?, val finger: GlassFingerLight?)

/**
 * A shade along the top of the glass, below its lit rim (#128): the material darkens by [strength] of full scale,
 * evenly over the first half of [reach] and easing to nothing at its end, before the final clamp, so over bright ground
 * part of it is spent above white. Long shapes only (wider than twice their height). Internal: the tab bar passes it
 * for light `GlassTabBarStyle.Calm()`'s own bar, so no public style changes and every other glass stays even.
 */
internal data class GlassTopShade(val strength: Float, val reach: Dp) {
    /** What the shader takes off [fromTop] below the top of glass of this size. */
    fun at(fromTop: Dp, width: Dp, height: Dp): Float {
        if (width <= height * 2) return 0f
        val t = ((fromTop - reach / 2) / (reach / 2)).coerceIn(0f, 1f)
        return strength * (1f - t * t * (3f - 2f * t))
    }
}

/**
 * The same panel described in a smaller coordinate space.
 *
 * The shader runs on the pixels of the recorded layer, so rendering the material at a reduced
 * resolution means every length it is given has to move into that resolution with it. Anything
 * measured in pixels scales; anything dimensionless does not. `fieldScale` is the exception that
 * divides: it maps a layer pixel to a texel of a field bitmap that is still stored at full size,
 * so as layer pixels get larger it has to get smaller.
 *
 * Getting one of these wrong produces optics that are subtly off rather than obviously broken,
 * which is why a rendered test asserts that a half-scale render matches a full-scale one.
 */
internal fun GlassUniforms.scaledBy(s: Float): GlassUniforms =
    if (s >= 1f) {
        this
    } else {
        copy(
            width = width * s,
            height = height * s,
            pad = pad * s,
            inkStrip = inkStrip * s,
            tintMaskX = floatArrayOf(tintMaskX[0]/s,tintMaskX[1]/s,tintMaskX[2],tintMaskX[3]),
            tintMaskY = floatArrayOf(tintMaskY[0]/s,tintMaskY[1]/s,tintMaskY[2],tintMaskY[3]),
            radii = FloatArray(radii.size) { radii[it] * s },
            refractBand = refractBand * s,
            refractDepth = refractDepth * s,
            wideKernel = wideKernel * s,
            fuse = FloatArray(fuse.size) { fuse[it] * s },
            body = FloatArray(body.size) { body[it] * s },
            bodyY = bodyY * s,
            // A is dimensionless and does not move. `c` is a position and scales; `b = k / R`
            // has units of 1 / length and therefore scales the other way, exactly as fieldScale
            // does. `spine`, `radius` and `band` are lengths; `scaleX` is not.
            poseC = floatArrayOf(poseC[0] * s, poseC[1] * s, poseC[2] / s, poseC[3] / s),
            poseD = floatArrayOf(poseD[0] * s, poseD[1] * s, poseD[2], poseD[3] * s),
            // The lens's reach, and a pixel of this layer for the step back up to the screen's.
            poseE = if (poseE[3] > 0f) floatArrayOf(poseE[0], poseE[1], poseE[2], poseE[3] * s + 1f) else poseE,
            fuseRadius = fuseRadius * s,
            fuseWidth = fuseWidth * s,
            layerScale = layerScale * s,
            backdropSigma = backdropSigma * s,
            bevel = bevel * s,
            backdrop = FloatArray(backdrop.size) { backdrop[it] * s },
            touchX = touchX * s,
            touchY = touchY * s,
            blurRadius = blurRadius * s,
            backdropBlur = backdropBlur * s,
            rimSoft = rimSoft * s,
            // A recovery length in layer pixels, compared against the scaled layer's depth.
            heldEdgeRecovery = heldEdgeRecovery * s,
            heldGlowReach = heldGlowReach * s,
            heldFree = if (heldFree[0] == 0f) heldFree else floatArrayOf(heldFree[0] * s, heldFree[1], heldFree[2], heldFree[3]),
            topShadeReach = topShadeReach * s,
            fingerLightReach = fingerLightReach * s,
            fieldRange = fieldRange * s,
            fieldScale = fieldScale / s,
        )
    }

private val NO_LENS_RIM = FloatArray(4)

@Stable
internal data class GlassUniforms(
    val width: Float,
    val height: Float,
    /** Backdrop recorded beyond each edge, so displacement near the rim has content to reach. */
    val pad: Float,
    /** 0 for small chrome, 1 for a large surface. Keys opacity, lensing and shadow depth. */
    val scale: Float,
    /** 1 when this element may invert light/dark with its backdrop. */
    val flip: Float,
    val radii: FloatArray,
    val refractBand: Float,
    val refractDepth: Float,
    val aberration: Float,
    /** The held lens's band where its rim faces down, as a share of [refractBand]; 0 keeps it (#94). */
    val bandBottom: Float = 0f,
    /** 0 the legacy Snell bevel, 1 the measured fold lens. */
    val profile: Float = 0f,
    /** Measured lens formation, 0 committed to 1 fully formed. */
    val formation: Float = 1f,
    /** [GlassProfile.Held]: how far the tab-bar lens has formed, 0 to 1. */
    val heldLens: Float = 0f,
    /** [GlassStyle.heldMagnification], carried with the lens it belongs to. */
    val heldMagnification: Float = 0f,
    /** [GlassStyle.heldGlow]. */
    val heldGlow: Float = 1f,
    /** [GlassStyle.heldGlowReach], px; 0 uses the bevel. */
    val heldGlowReach: Float = 0f,
    /** [GlassStyle.foldAtCorners]. */
    val foldCorners: Float = 0f,
    /** [foldCorners] for the content pass alone; NaN follows it. */
    val inkFoldCorners: Float = Float.NaN,
    /** [GlassStyle.rimMirror]. */
    val rimMirror: Float = 0f,
    /** [GlassStyle.rimMirrorGain]. */
    val rimMirrorGain: Float = 1f,
    /** [GlassStyle.heldEdgeRecovery], in layer pixels. */
    val heldEdgeRecovery: Float = 0f,
    /** [GlassStyle.heldEdgeTone]. */
    val heldEdgeTone: Float = 0f,
    /** A control's bubble ([GlassLensRim]): layer pixels per dp, shade, crown, side. */
    val heldFree: FloatArray = NO_LENS_RIM,
    /** [GlassStyle.heldGlowFloor]. */
    val heldGlowFloor: Float = 0f,
    /** [GlassStyle.softDetail]. */
    val softDetail: Float = 0f,
    /** [GlassStyle.detailLift]. */
    val detailLift: Float = 0f,
    /** [GlassStyle.toneCurve]. */
    val toneCurve: Float = 0f,
    /** 1 the four-tap detail kernel, chosen from [GlassStyle.blurRadius] (see `uDetailCross`). */
    val detailCross: Float = 0f,
    /** The measured colour transfer: gain (R, G, B), slope (R, G, B), weight, from [GlassMaterial.chromaOf]. */
    val chroma: FloatArray = FloatArray(7),
    /** Resting-corner source map: 0 the legacy map, 1 the measured table ([GlassRestMap]). */
    val restMap: Float = 0f,
    /** V3 body: left centre x, right centre x, left radius, right radius, in the centred frame. */
    val body: FloatArray = EMPTY_BODY,
    /** That body's shared centre y, same frame. */
    val bodyY: Float = 0f,
    /** 1 when the outline is the V3 two-disk body, 2 when it is the pose body, 0 for [radii]. */
    val bodyKind: Float = 0f,
    /**
     * The pose body of `GlassPoseGeometry.kt`, already reduced on the CPU.
     *
     * [poseA] is the 2x2 matrix `A` row-major and [poseAInv] its inverse; both are dimensionless.
     * [poseC] is `(cx, cy, bx, by)` with the reference centre in px and `b = k / R` in 1/px.
     * [poseD] is `(spine, radius, scaleX, band)`: three lengths and one dimensionless scale.
     * Which of those scale with the render resolution is declared in [scaledBy].
     */
    val poseA: FloatArray = IDENTITY_POSE_A,
    val poseAInv: FloatArray = IDENTITY_POSE_A,
    val poseC: FloatArray = EMPTY_POSE_C,
    val poseD: FloatArray = EMPTY_POSE_D,
    /** `(squircle, exponent, 0, 0)`, both dimensionless (#93). */
    val poseE: FloatArray = EMPTY_POSE_E,
    /** 1 when this pass emits a complete endpoint instead of its coverage-premultiplied share. */
    val endpointAlpha: Float = 0f,
    /** Positive only for packed endpoints: native-pixel offset of the separate ink strip. */
    val inkStrip: Float = 0f,
    /** The lens passes' own layer inside the padded frame ([GlassLensCrop]): its corner in whole native px. 0 is the whole frame. */
    val cropX: Float = 0f,
    val cropY: Float = 0f,
    /** Optional inverse affine rows into an alpha footprint bound as field for pose bodies. */
    val tintMaskX: FloatArray = EMPTY_FUSE,
    val tintMaskY: FloatArray = EMPTY_FUSE,
    /** Straight-run fold strength on the measured profile ([GlassStyle.edgeFold]). */
    val edgeFold: Float = 0f,
    /** Per-channel split for semantic ink; 0 takes one sharp sample. */
    val inkSplit: Float = 0f,
    /** 1 uses the continuous held ink map ([GlassStyle.heldInkContinuous]); 0 to -1 the stepped one, by [darkLensShare]. */
    val heldInk: Float = 0f,
    /** Sigma of the wide tone kernel, px; 0 disables it. */
    val wideKernel: Float = 0f,
    /** A rounded rect the outline fuses with: centre x, centre y, half width, half height, px. */
    val fuse: FloatArray = EMPTY_FUSE,
    /** That rect's corner radius and the fusion width, px. Width 0 means no fusion. */
    val fuseRadius: Float = 0f,
    val fuseWidth: Float = 0f,
    /** 1 when the fused neighbour draws itself ([GlassFuse.anchored]): this panel then draws only its own body and the neck. */
    val fuseAnchored: Float = 0f,
    /** Layer pixels per screen pixel, for the lines the shader measures in screen pixels; set by [scaledBy]. */
    val layerScale: Float = 1f,
    /** Layer row where the quarter-scale blurred copy starts; 0 when there is none. */
    val wideStrip: Float = 0f,
    /** Scale of that copy relative to the layer. */
    val wideScale: Float = 0.25f,
    /** Share of the fine kernel in the backdrop term. */
    val fineShare: Float = 1f,
    /** Fixed luminance lift after the tint. */
    val tintLift: Float = 0f,
    /** How far the lift falls with the wide-kernel luma. */
    val liftAdapt: Float = 0f,
    /** Gaussian sigma of the pre-blur, px; 0 means use [backdropBlur] as the platform radius. */
    val backdropSigma: Float = 0f,
    val ior: Float,
    val bevelPower: Float,
    val cornerPower: Float,
    val shapeKind: Float,
    val fieldRange: Float,
    val fieldScale: Float,
    /** The measured field, when the shape has no closed form. */
    val field: androidx.compose.ui.graphics.ImageBitmap?,
    val mirror: Float,
    val fresnel: Float,
    /** Crossfade from an additive white highlight to an Oklab lightness lift. */
    val highlightChroma: Float,
    val legibility: Float,
    val bevel: Float,
    /** Where inside the padded layer real pixels exist; sampling past it would read nothing. */
    val backdrop: FloatArray,
    /** Opaque ground the recorded backdrop sits on, for the transparent parts of it. */
    val background: Color,
    val touchX: Float,
    val touchY: Float,
    val touchAmount: Float,
    /** [GlassPressGrade] times the still share and the illumination: the directional grade of a still press (#114). */
    val pressGrade: Float = 0f,
    /** The share the body is mixed toward white by: [GlassQuickActionWhite] times the glow of a quick-action press, else exactly 0. */
    val pressWhite: Float = 0f,
    val materialize: Float,
    val frost: Float,
    val contrast: Float,
    /** [glassContrastSolid]: the solid's colour and cover under [contrast]. */
    val contrastSolid: FloatArray = EMPTY_FUSE,
    /** Diagnostic only (see [LiquidGlassDiagnostics]): 1 renders flat colour times coverage. */
    val debugCoverage: Float = 0f,
    val lightX: Float,
    val lightY: Float,
    val specular: Float,
    val specularPower: Float,
    val tint: Color,
    val innerShadow: Float,
    val adaptivity: Float,
    val blurRadius: Float,
    val backdropBlur: Float,
    val counterLight: Float,
    val edgeLight: Float,
    val bevelPeak: Float,
    val edgeShadow: Float,
    /** [GlassStyle.capEdgeShadow]. */
    val capEdgeShadow: Float = 0f,
    /** [GlassTopShade.strength]. */
    val topShade: Float = 0f,
    /** [GlassTopShade.reach], px. */
    val topShadeReach: Float = 1f,
    /** [GlassFingerLight.strength]. */
    val fingerLight: Float = 0f,
    /** [GlassFingerLight.reach], px. */
    val fingerLightReach: Float = 1f,
    /** [GlassStyle.outerContour] and [GlassStyle.outerContourFloor]. */
    val outerContour: Float = 0f,
    val outerContourFloor: Float = 0f,
    val rimSoft: Float,
    val tintAbsorb: Float,
) {
    /** `uFoldCorners` of the content pass. */
    val contentFoldCorners: Float get() = if (inkFoldCorners.isNaN()) foldCorners else inkFoldCorners

    override fun equals(other: Any?): Boolean =
        other is GlassUniforms &&
            width == other.width && height == other.height &&
            pad == other.pad && scale == other.scale && flip == other.flip &&
            radii.contentEquals(other.radii) &&
            refractBand == other.refractBand && refractDepth == other.refractDepth && bandBottom == other.bandBottom &&
            aberration == other.aberration && backdrop.contentEquals(other.backdrop) &&
            ior == other.ior && bevelPower == other.bevelPower && mirror == other.mirror &&
            cornerPower == other.cornerPower && shapeKind == other.shapeKind &&
            fieldRange == other.fieldRange && fieldScale == other.fieldScale &&
            field === other.field &&
            touchX == other.touchX &&
            touchY == other.touchY && touchAmount == other.touchAmount && pressGrade == other.pressGrade && pressWhite == other.pressWhite &&
            materialize == other.materialize && frost == other.frost &&
            contrast == other.contrast && contrastSolid.contentEquals(other.contrastSolid) && debugCoverage == other.debugCoverage &&
            fresnel == other.fresnel && highlightChroma == other.highlightChroma &&
            legibility == other.legibility &&
            background == other.background &&
            bevel == other.bevel && lightX == other.lightX && lightY == other.lightY &&
            specular == other.specular && specularPower == other.specularPower &&
            tint == other.tint && innerShadow == other.innerShadow &&
            adaptivity == other.adaptivity && blurRadius == other.blurRadius &&
            backdropBlur == other.backdropBlur &&
            counterLight == other.counterLight && edgeLight == other.edgeLight &&
            bevelPeak == other.bevelPeak && edgeShadow == other.edgeShadow && capEdgeShadow == other.capEdgeShadow &&
            topShade == other.topShade && topShadeReach == other.topShadeReach &&
            fingerLight == other.fingerLight && fingerLightReach == other.fingerLightReach &&
            outerContour == other.outerContour && outerContourFloor == other.outerContourFloor &&
            rimSoft == other.rimSoft && tintAbsorb == other.tintAbsorb &&
            profile == other.profile && formation == other.formation && heldLens == other.heldLens &&
            heldMagnification == other.heldMagnification && heldGlow == other.heldGlow &&
            heldGlowReach == other.heldGlowReach && foldCorners == other.foldCorners && inkFoldCorners.compareTo(other.inkFoldCorners) == 0 &&
            rimMirror == other.rimMirror && rimMirrorGain == other.rimMirrorGain &&
            heldEdgeRecovery == other.heldEdgeRecovery && heldFree.contentEquals(other.heldFree) && heldEdgeTone == other.heldEdgeTone && softDetail == other.softDetail && detailLift == other.detailLift && toneCurve == other.toneCurve && detailCross == other.detailCross && chroma.contentEquals(other.chroma) && heldGlowFloor == other.heldGlowFloor &&
            restMap == other.restMap &&
            body.contentEquals(other.body) && bodyY == other.bodyY && bodyKind == other.bodyKind &&
            poseA.contentEquals(other.poseA) && poseAInv.contentEquals(other.poseAInv) &&
            poseC.contentEquals(other.poseC) && poseD.contentEquals(other.poseD) && poseE.contentEquals(other.poseE) &&
            endpointAlpha == other.endpointAlpha && inkStrip == other.inkStrip && cropX == other.cropX && cropY == other.cropY &&
            tintMaskX.contentEquals(other.tintMaskX) && tintMaskY.contentEquals(other.tintMaskY) &&
            edgeFold == other.edgeFold &&
            inkSplit == other.inkSplit && heldInk == other.heldInk &&
            wideKernel == other.wideKernel && fineShare == other.fineShare &&
            fuse.contentEquals(other.fuse) && fuseRadius == other.fuseRadius &&
            fuseWidth == other.fuseWidth && fuseAnchored == other.fuseAnchored && layerScale == other.layerScale &&
            wideStrip == other.wideStrip && wideScale == other.wideScale &&
            tintLift == other.tintLift && liftAdapt == other.liftAdapt &&
            backdropSigma == other.backdropSigma

    override fun hashCode(): Int = width.hashCode() * 31 + height.hashCode() + radii.contentHashCode()
}

/**
 * The program a panel is drawn with (#100). [GlassProgram.Resting] only for wide-kernel glass that cannot
 * fuse ([canFuse] false) and whose uniforms all equal the [GLASS_RESTING_CONSTANTS]; every other state takes
 * [GlassProgram.Full], but glass with a lasting neighbour to join ([joins]: a bar beside its search button, and the button)
 * takes [GlassProgram.Joined] where the rest of those uniforms are constant (#250). The answer does not depend on anything a
 * press moves: such glass stays on the joined program while apart, and any other that may fuse on the full one, so neither a
 * press nor a join compiles a program in mid-gesture (#71). What still changes it: the system's Reduce Transparency or Increase Contrast turning on, and a
 * style or shape swapped for one outside this set. [GlassProgram.Lens] is the same choice for a clear lens
 * ([GLASS_LENS_CONSTANTS]), and neither accessibility setting changes that one.
 */
internal fun glassProgramFor(uniforms: GlassUniforms, canFuse: Boolean, joins: Boolean = false): GlassProgram = when {
    joins && uniforms.wideStrip >= 1f && uniforms.wideScale > 0f && GLASS_JOINED_CONSTANTS.all { it.isConstant(uniforms) } -> GlassProgram.Joined
    canFuse || joins -> GlassProgram.Full
    uniforms.wideStrip >= 1f && uniforms.wideScale > 0f && GLASS_RESTING_CONSTANTS.all { it.isConstant(uniforms) } -> GlassProgram.Resting
    GLASS_LENS_CONSTANTS.all { it.isConstant(uniforms) } -> GlassProgram.Lens
    else -> GlassProgram.Full
}

/** True where [createGlassRenderEffect] honours [GlassProgram.Resting], so the full program has to be warmed beside it. */
internal expect val glassHasRestingProgram: Boolean

/** How many more draws of a resting or joined panel this process adds the full program to. Tests set it. */
internal var glassFullProgramWarmUps = if (glassHasRestingProgram) 8 else 0

/** Whether the middle of this element is inside the window: a sheet still below the edge and a page of a pager beside the one in view are not.
 *  Glass that a list has scrolled away does not draw at all; glass that a list cuts through its middle passes here, and its draws are lost. */
private fun LayoutCoordinates?.showsItsMiddle(): Boolean = this != null && isAttached &&
    boundsInWindow().contains(localToWindow(Offset(size.width / 2f, size.height / 2f)))

/** Test hook: called with each panel's uniforms and chosen program when its effect is built. Null in production. */
internal var glassProgramProbe: ((GlassUniforms, GlassProgram) -> Unit)? = null

/** Android honours [GlassProgram.Resting] and [GlassProgram.Joined], and desktop and web [GlassProgram.Lens], where each is worth its compile; the full program draws the rest. */
internal expect fun createGlassRenderEffect(
    uniforms: GlassUniforms,
    program: GlassProgram = GlassProgram.Full,
): androidx.compose.ui.graphics.RenderEffect?

/**
 * The wide tone kernel's effect: a Gaussian blur of [sigmaPx] of the strip, in the layer's own
 * (sRGB) space. A linear-light blur was tried against the phone and rejected: it lifts the
 * material over dark content by 7-13 levels more than the phone does while gaining almost
 * nothing over light content (measured model, section 11).
 */
internal expect fun createWideKernelEffect(sigmaPx: Float): androidx.compose.ui.graphics.RenderEffect?

/**
 * The platform's blur radius for a Gaussian sigma in px. Android's blur takes a radius and turns
 * it into a sigma of `0.57735 * radius + 0.5`; Skia takes the sigma itself. Every blur that a
 * measurement names by its sigma goes through this so it means the same thing everywhere.
 */
internal expect fun platformBlurRadiusForSigma(sigma: Float): Float

/**
 * The content pass — see [GLASS_CONTENT_SHADER_SOURCE]. Takes the same uniforms as the material
 * so the two passes cannot disagree about the geometry.
 */
internal expect fun createGlassContentRenderEffect(
    uniforms: GlassUniforms,
): androidx.compose.ui.graphics.RenderEffect?

/**
 * The aperture pass of the endpoint compositor - see [GLASS_ENDPOINT_SHADER_SOURCE]. Same
 * uniforms again, so the coverage it applies is the coverage the other two passes used.
 */
internal expect fun createGlassEndpointRenderEffect(
    uniforms: GlassUniforms,
): androidx.compose.ui.graphics.RenderEffect?

/**
 * How "large" a panel reads, 0 to 1.
 *
 * Apple keys the material to element geometry rather than fixing it: bigger glass renders more
 * opaque, with deeper shadow and stronger lensing, while smaller glass renders clearer and is
 * allowed to invert light/dark to hold contrast. The scale below treats a 56dp control as
 * small and a 320dp surface as large, which puts a tab bar near the clear end and a sheet near
 * the opaque one.
 */
/**
 * The region of the padded layer the shader may read, in layer coordinates.
 *
 * Two different things go wrong outside it, which is why the bound is the intersection of two
 * rectangles rather than either one alone.
 *
 * The padded slice is deliberately larger than the panel so displacement near the rim has
 * somewhere to reach, and near a screen edge that slice hangs off the end of the backdrop.
 * Those pixels are not merely dark, they are a flat fill, and a panel that samples them grows
 * a band of solid colour at the rim. So the bound stops at the backdrop.
 *
 * The layer is also filled with the ground before the backdrop is drawn into it. That is what
 * keeps the blur honest: a blur over any transparent margin returns partly-transparent pixels,
 * and those composite as a halo whichever way they are unpacked. So the fill has to be there
 * even though nothing is allowed to sample it.
 *
 * Half a pixel of inset keeps bilinear filtering from reaching across either boundary.
 */
/**
 * Where this panel sits inside the backdrop recording, in the recording's own coordinates.
 *
 * Subtracting two `positionInRoot` values would be the obvious way to compute this and is
 * wrong as soon as anything between the two applies a transform: root positions come back with
 * that transform folded in, while the recorded layer is drawn in untransformed local space, so
 * the two disagree by the transform. An app that scales its content away behind a modal - a
 * 2.5% shrink is typical - would slide every panel's sample off by 2.5% of its distance from
 * the backdrop's origin, which is tens of pixels for chrome at the bottom of a screen.
 *
 * Asking the source for the panel's position in *its* space is both simpler and correct under
 * any transform. Returns null while either node is detached, which happens for a frame around
 * composition changes.
 */
internal fun panelOffsetInSource(
    source: LayoutCoordinates?,
    panel: LayoutCoordinates?,
): Offset? {
    if (source == null || panel == null) return null
    if (!source.isAttached || !panel.isAttached) return null
    // includeMotionFrameOfReference matters more than it looks. Compose tags scroll offsets as
    // a "motion frame of reference" and leaves them out by default, so without this the panel
    // reports where it would be if the list had never scrolled — and every glass element samples
    // a backdrop that slides out from under it as you scroll. It is invisible on a repetitive
    // backdrop and catastrophic past the recorded height, where the sample region inverts.
    return source.localPositionOf(panel, Offset.Zero, includeMotionFrameOfReference = true)
}

internal fun sampleBounds(
    pad: Float,
    delta: Offset,
    panelSize: Size,
    sourceSize: Size,
): FloatArray {
    val layerWidth = panelSize.width + pad * 2f
    val layerHeight = panelSize.height + pad * 2f
    val backdropLeft = pad - delta.x
    val backdropTop = pad - delta.y
    val left = maxOf(0f, backdropLeft) + 0.5f
    val top = maxOf(0f, backdropTop) + 0.5f
    val right = minOf(layerWidth, backdropLeft + sourceSize.width) - 0.5f
    val bottom = minOf(layerHeight, backdropTop + sourceSize.height) - 0.5f
    // An element can sit entirely outside the recorded backdrop — see the note on
    // `hasSampleRegion`. Returning an inverted rect would hand the shader a clamp whose min
    // exceeds its max, which is undefined and reads on screen as a solid block of nothing.
    return floatArrayOf(left, top, maxOf(left, right), maxOf(top, bottom))
}

/**
 * Whether there is any recorded backdrop under this element at all.
 *
 * There is one arrangement where the answer is no: a glass element *inside* a scrolling
 * container whose backdrop source is *outside* it. Compose applies that scroll offset when it
 * draws rather than when it lays out, so every layout API — `positionInRoot`, `positionOnScreen`,
 * `localPositionOf` with or without the motion frame of reference — reports the element's
 * unscrolled position. The offset between the panel and the backdrop is therefore unknowable
 * from public API, and once the element scrolls past the recorded height the sample region
 * collapses entirely.
 *
 * The supported arrangement is the one the material is for and the one Apple describes: glass
 * is chrome, and the backdrop is the content scrolling beneath it. Put `liquidGlassSource` on
 * the scrolling body and the glass outside the scroll, or put both inside it so they share the
 * frame. When neither holds, this returns false and the caller degrades to the flat fallback
 * surface rather than drawing a hole.
 */
internal fun hasSampleRegion(bounds: FloatArray): Boolean =
    bounds[2] - bounds[0] > 1f && bounds[3] - bounds[1] > 1f

/**
 * The refraction band in px: the style's own if it set one, else the measured 0.6 of the corner
 * radius, capped at the inradius. A sharp-cornered rectangle, or a path shape whose radii cannot
 * be read, gets no band unless the style names one.
 */
internal fun GlassStyle.bandPx(radii: FloatArray, size: Size, density: Density): Float = with(density) {
    if (refractionBand.isSpecified) return refractionBand.toPx()
    val r = radii.maxOrNull() ?: 0f
    val cap = minOf(size.width, size.height) / 2f
    GlassMaterial.BEVEL_RATIO * minOf(r, cap)
}

/**
 * The pad every consumer of the padded layer agrees on: the recording, the shader's `uPad`, the
 * sampled distance field and the draw-back translate. It is the blur/kernel reach ([padPx]),
 * enlarged for the held lens's outward sampling (0.3 of the band) and for a fused outline, then
 * rounded up to a whole number of layer pixels in the space the layer is recorded in
 * (`pad * renderScale`), so no consumer sits half a pixel from another.
 */
@OptIn(LiquidGlassDiagnosticApi::class)
internal fun GlassStyle.recordPad(
    radii: FloatArray,
    size: Size,
    fuse: GlassFuse?,
    density: Density,
    renderScale: Float,
    bandOverride: Float? = null,
): Float {
    val bandPx = bandOverride ?: bandPx(radii, size, density)
    var pad = maxOf(padPx(density), if (profile == GlassProfile.Held || capFold > 0f) bandPx * 0.3f else 0f)
    if (fuse != null && fuse.smoothing > 0.dp && fuse.anchored) {
        // Only the neck is ever this element's to draw; the neighbour covers its own body.
        val f = fuse.toPx(size, density)
        val gapX = maxOf((f[0] - f[2]) - size.width / 2f, -(f[0] + f[2]) - size.width / 2f, 0f)
        val gapY = maxOf((f[1] - f[3]) - size.height / 2f, -(f[1] + f[3]) - size.height / 2f, 0f)
        pad = maxOf(pad, maxOf(gapX, gapY) + f[5] + bandPx)
    } else if (fuse != null && fuse.smoothing > 0.dp) {
        val f = fuse.toPx(size, density)
        pad = maxOf(
            pad,
            maxOf(
                maxOf(-(f[0] - f[2]) + size.width / 2f, (f[0] + f[2]) - size.width / 2f),
                maxOf(-(f[1] - f[3]) + size.height / 2f, (f[1] + f[3]) - size.height / 2f),
            ) + f[5] * 0.25f + bandPx,
        )
    }
    val rs = renderScale.coerceIn(0.25f, 1f)
    LiquidGlassDiagnostics.recordPadOverridePx?.let { return kotlin.math.ceil(it * rs) / rs }
    return kotlin.math.ceil(pad * rs) / rs
}

/**
 * Opting in to [LiquidGlassDiagnostics], which exists for measurement rigs and instrumented tests and
 * changes what the material draws. Nothing in a normal app should need it.
 */
@RequiresOptIn(
    message = "LiquidGlassDiagnostics changes what the material renders. It is for measurement rigs and tests, not for production code.",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
annotation class LiquidGlassDiagnosticApi

/**
 * Switches for the padding/coordinate diagnostic (Astra round 7). Both default to off and the material
 * behaves exactly as it does in production until one is set: an override changes only the recorded pad,
 * leaving every material uniform (blur radius included) as the style defines it, and coverage-only
 * rendering replaces the material with a flat colour times coverage. Call [reset] when a measurement
 * finishes, so a rig cannot leak its settings into whatever renders next.
 */
@LiquidGlassDiagnosticApi
object LiquidGlassDiagnostics {
    /** When set, the recorded pad in px before render-scale rounding; null in production. */
    var recordPadOverridePx: Float? = null

    /** When true, a lens's ink and aperture passes draw its whole padded frame, as before [GlassLensCrop], to compare the two. */
    internal var wholeLensFrame: Boolean = false

    /** When true, the panel shader outputs flat magenta times its coverage. */
    var coverageOnly: Boolean = false

    /**
     * When set, the Calm selector's rim split and transit fold: still, moving, fold corners, rim mirror, rim gain, transit rim softness (dp),
     * held split at full travel, transit ink share; any prefix, in place of the production values, for
     * fitting it by replay against the recordings; null in production.
     */
    var selectorFringe: FloatArray? = null

    /** When set, the held lens's superellipse blend and exponent (#93), for fitting by replay; null in production. */
    var lensSquircle: FloatArray? = null

    /** When set, [GlassPoseSpec.tapLongTripRate] for fitting tap timing by replay (#70); null in production. */
    var tapLongTripRate: Float? = null

    /**
     * When set, the Calm tap's end wall (#70): reach past the resting end and knee, in bar heights, and mode
     * (0 takes the excess out of the spine about the centre, 1 moves only the leading end); any prefix, in place
     * of [GlassPoseSpec.tapEndWallReach], [GlassPoseSpec.tapEndWallKnee] and [GlassPoseSpec.tapEndWallOneSided],
     * for fitting by replay (diagnostic; not part of the public ABI). A negative reach turns the wall off. Null in production;
     * Calm's own values are authored (review/atlas/tap-end-wall-2026-11-16).
     */
    var tapEndWall: FloatArray? = null

    /**
     * When set, the held lens's shape gate: gate speed in slots per second, then exponent, in place of
     * [GlassPoseSpec.heldShapeReferenceSpeed] and [GlassPoseSpec.heldShapeSpeedPower], for fitting by replay
     * (diagnostic; not part of the public ABI). Null in production.
     */
    var heldShapeSpeed: FloatArray? = null

    /**
     * When set, the held lens's end wall: travel past an end tab, reach past the bar's end and knee, all in bar
     * heights, in place of [GlassPoseSpec.endTravelCapRatio], [GlassPoseSpec.heldEndWallReach] and
     * [GlassPoseSpec.heldEndWallKnee], for fitting by replay (diagnostic; not part of the public ABI). Null in
     * production.
     */
    var heldEndWall: FloatArray? = null

    /** When set, [GlassPoseSpec.tapKeepsFormedLens] in place of the spec's, for before/after replays (#70); null in production. */
    var tapKeepsFormedLens: Boolean? = null

    /**
     * When set, [LocalGlassAdaptiveQuality] counts a frame as late once its GPU time runs past this fraction of the usual
     * limit, so a rig can drive the governor's steps on a device that keeps up (#118); null in production.
     */
    var adaptiveDeadlineScale: Float? = null

    /** Called with the factor in force whenever [LocalGlassAdaptiveQuality] changes it (#118), at rest and back included; null in production. */
    var adaptiveQualityListener: ((Float) -> Unit)? = null

    /**
     * When true, glass draws the stand-in of a device without shaders (Android 12 and older), so it can be tested on one that has them. It can
     * change while the app runs: the web demo starts with it and turns it off when the browser has compiled the glass (#78).
     */
    var standIn: Boolean by mutableStateOf(false)

    /** Back to the production defaults: no pad override, no coverage-only rendering, no split override. */
    fun reset() {
        recordPadOverridePx = null
        coverageOnly = false
        selectorFringe = null
        lensSquircle = null
        tapLongTripRate = null
        tapEndWall = null
        heldShapeSpeed = null
        heldEndWall = null
        tapKeepsFormedLens = null
        adaptiveDeadlineScale = null
        adaptiveQualityListener = null
        standIn = false
        wholeLensFrame = false
    }

    /** Runs [block] with these settings and resets them afterwards, whatever [block] does. */
    fun <T> withDiagnostics(recordPadOverridePx: Float? = null, coverageOnly: Boolean = false, block: () -> T): T {
        this.recordPadOverridePx = recordPadOverridePx
        this.coverageOnly = coverageOnly
        try {
            return block()
        } finally {
            reset()
        }
    }
}

/**
 * How much backdrop to record beyond each edge. The legacy bevel samples outward by up to
 * 1.4x its depth; the measured lens samples inward only, so its pad is whatever the blurs and
 * the wide kernel reach.
 */
internal fun GlassStyle.padPx(density: Density): Float = with(density) {
    val sigma = if (backdropSigma.isSpecified) backdropSigma.toPx() * 2f else 0f
    val blur = maxOf(blurRadius.toPx(), backdropBlur.toPx(), sigma)
    if (profile == GlassProfile.Legacy) {
        refractionDepth.toPx() * 1.4f + blur
    } else {
        // 1.5 sigma of the wide kernel (0.75 before #200): with the measured 15.5 pt kernel a 0.75 sigma pad left
        // about 6 % of its weight outside the recording 38 px inside a toolbar, so content running along the bar
        // read 2-3 levels off against content running across it (GlassLabModelTest, 64 px stripes).
        val wide = if (wideKernel.isSpecified) wideKernel.toPx() * 1.5f else 0f
        maxOf(blur, wide, 2f)
    }
}

internal fun elementSizeFactor(size: Size, density: Density): Float {
    val minEdgeDp = with(density) { minOf(size.width, size.height).toDp().value }
    return ((minEdgeDp - 56f) / (320f - 56f)).coerceIn(0f, 1f)
}

/** Shared drawing operation. Generic foreground stays outside; navigation opts its ink in. */
/** The inverse of [withGlassMaterialPull] for one point: where in the material it was drawn from. */
internal fun glassMaterialPullInverse(
    pull: GlassPullDeformation, pressX: Float, pressY: Float, pivot: Offset, point: Offset,
): Offset {
    var x = point.x - pull.translationX - pivot.x
    var y = point.y - pull.translationY - pivot.y
    val a = pull.angleDegrees * kotlin.math.PI / 180.0
    val c = kotlin.math.cos(a).toFloat(); val s = kotlin.math.sin(a).toFloat()
    // R(-a), then S^-1, then R(a): undo the rotated strain.
    var u = c * x + s * y
    var v = -s * x + c * y
    u /= pull.along.coerceAtLeast(1e-3f); v /= pull.across.coerceAtLeast(1e-3f)
    x = c * u - s * v
    y = s * u + c * v
    return Offset(pivot.x + x / pressX.coerceAtLeast(1e-3f), pivot.y + y / pressY.coerceAtLeast(1e-3f))
}

/**
 * How far, in px, the press and the pull draw the outline of glass of this [size] from the place its backdrop is read at,
 * along the worse axis. [followed] is the part of the pull's travel the backdrop reading already follows.
 */
internal fun glassOutlineShift(pull: GlassPullDeformation, pressX: Float, pressY: Float, followed: Offset, size: Size): Float {
    val a = pull.angleDegrees * (kotlin.math.PI.toFloat() / 180f)
    val c = kotlin.math.cos(a); val s = kotlin.math.sin(a)
    val shear = (pull.along - pull.across) * c * s
    val xx = (pull.along * c * c + pull.across * s * s) * pressX
    val yy = (pull.along * s * s + pull.across * c * c) * pressY
    val x = abs(xx - 1f) * size.width / 2f + abs(shear * pressY) * size.height / 2f + abs(pull.translationX - followed.x)
    val y = abs(shear * pressX) * size.width / 2f + abs(yy - 1f) * size.height / 2f + abs(pull.translationY - followed.y)
    return maxOf(x, y)
}

internal inline fun DrawScope.withGlassMaterialPull(
    pull: GlassPullDeformation, pressX: Float, pressY: Float,
    pivot: Offset = center, block: DrawScope.() -> Unit,
) {
    withTransform({
        if (pull.translationX != 0f || pull.translationY != 0f) {
            translate(pull.translationX, pull.translationY)
        }
        rotate(pull.angleDegrees, pivot)
        scale(pull.along, pull.across, pivot)
        rotate(-pull.angleDegrees, pivot)
        scale(pressX, pressY, pivot)
    }, block)
}
