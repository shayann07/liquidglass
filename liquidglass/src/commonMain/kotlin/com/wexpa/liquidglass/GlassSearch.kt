package com.wexpa.liquidglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Whether a [GlassTabBar]'s search button has expanded into its search field (#112), and how far.
 *
 * The app owns it: [expand] and [collapse] are the only writes. The bar's search button calls [expand]
 * when tapped and the close button calls [collapse]. Both can be called at any time, including
 * mid-transition: the progress reverses from where it is. Create one with [rememberGlassSearchState].
 */
@Stable
class GlassSearchState(initiallyExpanded: Boolean = false) {
    /** True from the moment search is asked to open until it is asked to close. */
    var expanded: Boolean by mutableStateOf(initiallyExpanded)
        private set

    internal val progress = Animatable(if (initiallyExpanded) 1f else 0f)

    /** The transition's progress, 0 (the bar and its search button) to 1 (the field and the close button). */
    val fraction: Float get() = progress.value.coerceIn(0f, 1f)

    fun expand() { expanded = true }

    fun collapse() { expanded = false }
}

/**
 * A [GlassSearchState] that survives recomposition and the activity being recreated, such as by a rotation: search that
 * was open comes back open. The text belongs to your search field, so keep that in `rememberSaveable` too.
 */
@Composable
fun rememberGlassSearchState(initiallyExpanded: Boolean = false): GlassSearchState =
    rememberSaveable(saver = GlassSearchStateSaver) { GlassSearchState(initiallyExpanded) }

/** Open or closed is all there is to keep; a transition that was under way is over when the state comes back. */
private val GlassSearchStateSaver = Saver<GlassSearchState, Boolean>(save = { it.expanded }, restore = { GlassSearchState(it) })

/**
 * The motion of the search transition. **Measured** (F-searchmode-dark and -light, iPhone takes at 60 Hz): opening and
 * both closes are one spring, fitted at damping 0.81-0.82 and response 0.27-0.28 s, 90 % of the way at about 133 ms and
 * within 1 % at about 270 ms. Closing is not faster than opening.
 */
internal object GlassSearchMotion {
    const val DampingRatio = 0.82f
    const val Stiffness = 530f
    // Ends within a fifth of a percent of the travel: the default would jump the last few px.
    val Morph = spring(DampingRatio, Stiffness, visibilityThreshold = 0.002f)
}

/**
 * How much of the software keyboard is away, 0 to 1: 0 while it is up, 1 once it is gone. The open row's layout
 * follows it, as iOS's does ([GlassSearchRects]). [imeHeight] is the inset now and [fullHeight] its settled height;
 * zero there means it has not arrived yet, which counts as up so that the wait does not flash the other layout. A
 * platform without a software keyboard never has one.
 */
internal fun glassSearchDocked(hasSoftKeyboard: Boolean, imeHeight: Int, fullHeight: Int): Float = when {
    !hasSoftKeyboard -> 1f
    fullHeight <= 0 -> 0f
    else -> (1f - imeHeight.toFloat() / fullHeight).coerceIn(0f, 1f)
}

/**
 * Set on a [GlassTabBar] that search mode has started to collapse: what is left of it is one button back to the
 * selected tab. Only that tab stays in the accessibility tree, under its own name and role, and a click on any
 * cell runs this instead of selecting.
 */
internal val LocalGlassTabBarCollapsed = compositionLocalOf<(() -> Unit)?> { null }

/** Test hook: how much of the software keyboard is up, 0 to 1; null reads it from the platform. */
internal val LocalGlassSearchKeyboard = compositionLocalOf<Float?> { null }

/**
 * Where the pieces of search mode are, in dp inside a row of a given width, at a transition progress.
 *
 * Rest (progress 0) is the bar, a gap and the search button, a circle as tall as the bar. Open (progress 1) has two
 * layouts, both **measured** (F-searchmode-dark and -light). With the keyboard up (`docked` 0): the field, 8 dp, the
 * close button, both 48 dp. With the keyboard away (`docked` 1): a 48 dp circle holding the selected tab, 12 dp, the
 * field, 12 dp, the close button. Between the two every x value is linear in the keyboard's travel. iOS also moves the
 * row's outer margins with the state (21 dp at rest, 8 with the keyboard, 28 docked); the row here keeps the width
 * its host gives it.
 *
 * In between rest and open, the field grows out of the button (same centre line, edges linear in progress), and the
 * bar narrows to a circle by progress [BarCircleBy], then gives up its material by [BarMaterialTo] or, docked, hands
 * over to the circle, which shrinks to its 48 dp. The close button comes out of the field's end from [CloseFrom]
 * (**authored**: on the takes it is first seen at about 115 ms and full at about 180 ms, judged by eye).
 */
internal class GlassSearchRects(
    val barWidth: Float,
    /** 0 to 1: how much of the bar's material is left. */
    val barMaterial: Float,
    val fieldLeft: Float, val fieldRight: Float, val fieldHeight: Float,
    val closeDiameter: Float, val closeCentreX: Float,
    val centreY: Float,
    /** The docked circle's diameter, at the row's start; 0 where there is none. */
    val circleDiameter: Float = 0f,
) {
    val fieldWidth: Float get() = fieldRight - fieldLeft
}

/** Measured, see [GlassSearchRects]. */
internal const val GlassSearchFieldHeight = 48f
/** Measured: the close button, and the docked circle. */
internal const val GlassSearchCloseDiameter = 48f
internal const val GlassSearchDockDiameter = 48f
/** Measured: the space between the pieces with the keyboard up, and docked. */
internal const val GlassSearchCloseGap = 8f
internal const val GlassSearchDockGap = 12f
/** Authored. */
private const val BarCircleBy = 0.6f
private const val CloseFrom = 0.85f
private const val BarMaterialFrom = 0.45f
private const val BarMaterialTo = 0.85f

/** How long the keyboard's inset has to stay put before it counts as at rest. */
private const val KeyboardSettleMillis = 250L

internal fun glassSearchRects(width: Float, barHeight: Float, gap: Float, progress: Float, docked: Float = 0f): GlassSearchRects {
    val p = progress.coerceIn(0f, 1f)
    val d = docked.coerceIn(0f, 1f)
    fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    val restBar = width - barHeight - gap
    val barWidth = lerp(restBar, barHeight, (p / BarCircleBy).coerceIn(0f, 1f))
    val fading = 1f - ((p - BarMaterialFrom) / (BarMaterialTo - BarMaterialFrom)).coerceIn(0f, 1f)
    // Docked, the bar keeps its material until it is a circle, and the docked circle takes over from there.
    val handedOver = d > 0f && p >= BarCircleBy
    val material = if (handedOver) 0f else lerp(fading, 1f, d)
    val circle = if (handedOver) lerp(barHeight, GlassSearchDockDiameter, (p - BarCircleBy) / (1f - BarCircleBy)) * d else 0f
    val between = lerp(GlassSearchCloseGap, GlassSearchDockGap, d)
    val fieldRight = lerp(width, width - GlassSearchCloseDiameter - between, p)
    val closeScale = ((p - CloseFrom) / (1f - CloseFrom)).coerceIn(0f, 1f)
    return GlassSearchRects(
        barWidth = barWidth, barMaterial = material,
        fieldLeft = lerp(width - barHeight, d * (GlassSearchDockDiameter + between), p), fieldRight = fieldRight,
        fieldHeight = lerp(barHeight, GlassSearchFieldHeight, p),
        closeDiameter = GlassSearchCloseDiameter * closeScale,
        closeCentreX = lerp(fieldRight - GlassSearchCloseDiameter / 2f, width - GlassSearchCloseDiameter / 2f, closeScale),
        centreY = barHeight / 2f,
        circleDiameter = circle,
    )
}

/**
 * A [GlassTabBar] with a search button beside it that expands into a search field (#112), as the iOS 27
 * Phone app's does: tap the button and the bar gives way while the button widens to the left into
 * [searchField] and a round close button comes out of the field's end. The close button, Escape
 * or [GlassSearchState.collapse] reverses it, from wherever the transition is.
 *
 * While the software keyboard is up the open row is the field and the close button. With the keyboard away (dragged
 * down, or on desktop and web, which report none) the selected tab also stays, in a small circle before the field;
 * tapping it closes search. The bar reads the keyboard from [WindowInsets.ime], so on Android the window has to
 * receive insets.
 *
 * On by default for any bar given a [searchState]: there is no flag. A bar without one is the plain
 * [GlassTabBar], unchanged.
 *
 * Lay this out as the whole row: [modifier] sets the row's width. At rest the bar is
 * `width - height - gap` wide, then the [gap], then the search button; at the end the field spans the
 * row up to the close button, so give the row the width you want the field to have.
 *
 * [searchField] is yours, normally a text field. It is laid out at its open width at all times, clipped
 * while the button is still narrow, and takes focus once search has opened. The magnifier at the
 * field's leading end is drawn here. The keyboard is the system's, and keeping the row above it (the
 * IME inset) is the host's, as with any bottom bar.
 *
 * Selection is untouched: the bar is only hidden while search is open. With [motionEnabled] false
 * (Reduce Motion) the two states swap with no travel.
 *
 * @param searchLabel the button's accessibility label.
 * @param closeLabel the close button's accessibility label.
 */
@Composable
fun GlassTabBar(
    itemCount: Int,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    searchState: GlassSearchState,
    searchField: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    style: GlassTabBarStyle = GlassTabBarStyle.Calm(LocalGlassDefaults.current.dark),
    motionEnabled: Boolean = !rememberGlassSystemAccessibility().reduceMotion,
    gap: Dp = 8.dp,
    searchLabel: String = "Search",
    closeLabel: String = "Close search",
    item: @Composable (index: Int, selected: Boolean) -> Unit,
) {
    val expanded = searchState.expanded
    LaunchedEffect(searchState, expanded, motionEnabled) {
        val target = if (expanded) 1f else 0f
        if (!motionEnabled) searchState.progress.snapTo(target)
        else searchState.progress.animateTo(target, GlassSteadySpec(GlassSearchMotion.Morph))
    }
    val p = searchState.fraction
    // The open row's layout follows the keyboard's own travel, so it needs no animation of its own.
    val ime = WindowInsets.ime.getBottom(LocalDensity.current)
    var fullIme by remember { mutableIntStateOf(0) }
    LaunchedEffect(expanded, ime) {
        if (!expanded) fullIme = 0
        else {
            if (ime > fullIme) fullIme = ime
            // A keyboard that has come to rest lower (another layout of it) is the full one from then on.
            delay(KeyboardSettleMillis)
            if (ime > 0) fullIme = ime
        }
    }
    val keyboard = LocalGlassSearchKeyboard.current
    val live = if (keyboard != null) 1f - keyboard else glassSearchDocked(GlassHasSoftKeyboard, ime, maxOf(fullIme, ime.takeIf { expanded } ?: 0))
    // Closing keeps the layout it closes from: the keyboard leaving then is not a dismissal of it.
    val held = remember(searchState) { floatArrayOf(live) }
    if (expanded || p == 0f) held[0] = live
    val link = rememberGlassAccessoryLink()
    val focus = remember { FocusRequester() }
    var fieldFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(searchState, expanded) {
        if (expanded) {
            // The field is composed and laid out at its open width a frame or two after the tap; then it takes focus.
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            focus.requestFocus()
        } else if (fieldFocused) {
            // The field is still composed while it shrinks; without this the keyboard stays up over the bar.
            focusManager.clearFocus()
        }
    }
    // The bar's own side where it has one, as its items: a light bar in a dark app has dark glyphs beside it.
    val ink = if (glassBarContrastSide(style.bar) ?: LocalGlassDefaults.current.dark) Color.White else Color(0xFF1D1D1D)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(
        modifier.height(style.height).onPreviewKeyEvent {
            if (searchState.expanded && it.type == KeyEventType.KeyDown && it.key == Key.Escape) { searchState.collapse(); true } else false
        },
    ) {
        val docked = held[0]
        val rects = glassSearchRects(maxWidth.value, style.height.value, gap.value, p, docked)
        val h = style.height
        val rowWidth = maxWidth.value
        // The bar draws its neighbour's outline under it, to join with it. Once either moves that is a second circle
        // beside the button, so the bar lets go with the tap, before the first frame that moves, and takes hold again at rest.
        val joined = p == 0f && !expanded
        Box {
            if (rects.barMaterial > 0.001f) {
                Box(Modifier.width(rects.barWidth.dp).height(h)) {
                    val back: () -> Unit = remember(searchState) { { searchState.collapse() } }
                    CompositionLocalProvider(LocalGlassTabBarCollapsed provides if (p > 0.001f) back else null) {
                    GlassTabBar(itemCount, selectedIndex, onSelected, Modifier.fillMaxHeight(), style, motionEnabled,
                        materialize = rects.barMaterial,
                        trailingAccessory = if (joined) GlassTabBarAccessory(h, gap = gap,
                            yieldsToLens = true, link = link) else null,
                    ) { index, isSelected ->
                        // Every tab but the selected one leaves as the bar narrows to a circle, and the selected one
                        // travels from its slot to the middle of that circle.
                        val keep = index == selectedIndex.coerceIn(0, itemCount - 1)
                        val collapse = (p / BarCircleBy).coerceIn(0f, 1f)
                        val alpha = if (keep) 1f else 1f - collapse
                        // Past the start of the transition the slots are narrower than the tabs, so each keeps its own width.
                        val sizing = if (collapse > 0f) Modifier.wrapContentWidth(unbounded = true) else Modifier
                        Box(sizing.graphicsLayer {
                            this.alpha = alpha
                            translationX = if (keep) glassSearchSelectedShift(this, rects.barWidth, style, itemCount, index, rtl) * collapse else 0f
                        }) { item(index, isSelected && collapse == 0f) }
                    }
                    }
                }
            }
            // The search button, which becomes the field.
            val glass = remember(style) {
                Glass(style.bar, light = style.light).onContrastSide(glassBarContrastSide(style.bar)).interactive(
                    response = GlassInteraction.Pullable.copy(pullShape = GlassPullShape.Free, pullLiftShare = 0.65f))
            }
            // Its glyphs, field and tab are in the bar's own colours, so it turns solid on the bar's side.
            val openGlass = remember(style) { Glass(style.bar, light = style.light).onContrastSide(glassBarContrastSide(style.bar)) }
            Box(
                Modifier.offset(rects.fieldLeft.dp, (rects.centreY - rects.fieldHeight / 2f).dp)
                    .size(rects.fieldWidth.dp, rects.fieldHeight.dp)
                    .then(if (!expanded) Modifier.clickable(remember { MutableInteractionSource() }, null,
                        role = Role.Button, onClickLabel = searchLabel) { glassExpectTyping(); searchState.expand() } else Modifier)
                    // The press outlives the tap that opens search (the click lands on the lift, so the release is still
                    // to be drawn): the glass stays interactive until the field has arrived, and only then is it a plain field.
                    .glassEffect(if (expanded && p >= 1f && !searchState.progress.isRunning) openGlass else glass, CircleShape, link = link)
                    .semantics { if (!expanded) contentDescription = searchLabel }
                    .clipToBounds(),
            ) {
                val openWidth = glassSearchRects(rowWidth, style.height.value, gap.value, 1f, docked).fieldWidth.dp
                Canvas(Modifier.align(Alignment.CenterStart)
                    .offset(((rects.fieldHeight - 24.5f) / 2f).coerceAtLeast(0f).dp).size(24.5.dp)) { searchGlyph(ink) }
                if (p > 0.02f || expanded) {
                    val reveal = ((p - 0.5f) / 0.5f).coerceIn(0f, 1f)
                    Row(Modifier.requiredWidth(openWidth).fillMaxHeight().padding(start = 40.dp)
                        .graphicsLayer { alpha = reveal }.onFocusChanged { fieldFocused = it.hasFocus }
                        .focusRequester(focus).focusGroup(),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(openWidth - 48.dp)) { searchField() }
                    }
                }
            }
            if (rects.circleDiameter > 0.5f) {
                val index = selectedIndex.coerceIn(0, itemCount - 1)
                Box(
                    Modifier.offset(0.dp, (rects.centreY - rects.circleDiameter / 2f).dp).size(rects.circleDiameter.dp)
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { searchState.collapse() }
                        .glassEffect(openGlass, CircleShape)
                        // The tab's own content names it; this says it is the selected one.
                        .semantics { selected = true },
                    contentAlignment = Alignment.Center,
                ) {
                    // In the label ink, as an unselected tab: the circle is not tinted (measured).
                    Box(Modifier.wrapContentSize(unbounded = true)) { item(index, false) }
                }
            }
            if (rects.closeDiameter > 0.5f) {
                Box(
                    Modifier.offset((rects.closeCentreX - rects.closeDiameter / 2f).dp, (rects.centreY - rects.closeDiameter / 2f).dp)
                        .size(rects.closeDiameter.dp)
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClickLabel = closeLabel) { searchState.collapse() }
                        .glassEffect(openGlass, CircleShape)
                        .semantics { contentDescription = closeLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size((rects.closeDiameter * 0.34f).dp)) { closeGlyph(ink) }
                }
            }
        }
    }
}

/**
 * How far, in px, tab [index] is from the middle of a bar [barWidth] dp wide, positive to the right. A right-to-left
 * bar with shared-width slots is drawn mirrored (#161), so its slot is counted from the other end; fixed slots are not.
 */
private fun glassSearchSelectedShift(density: Density, barWidth: Float, style: GlassTabBarStyle, count: Int, index: Int, rtl: Boolean): Float {
    val width = with(density) { barWidth.dp.toPx() }
    val drawn = if (rtl && !style.slotWidth.isSpecified) count - 1 - index else index
    return width / 2f - glassTabBarGeometry(density, width, style, count).centreOf(drawn)
}

private fun DrawScope.searchGlyph(color: Color) {
    val r = size.minDimension * .32f
    val c = Offset(size.width * .42f, size.height * .42f)
    drawCircle(color, r, c, style = Stroke(size.minDimension * .089f))
    drawLine(color, Offset(c.x + r * .72f, c.y + r * .72f), Offset(size.width * .92f, size.height * .92f),
        size.minDimension * .098f, StrokeCap.Round)
}

private fun DrawScope.closeGlyph(color: Color) {
    val w = size.minDimension * .09f
    drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), w, StrokeCap.Round)
    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), w, StrokeCap.Round)
}