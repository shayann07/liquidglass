package com.wexpa.liquidglass

import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.modifier.modifierLocalProvider
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.lerp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

/**
 * A tab bar whose selection indicator is a piece of glass you can pick up.
 *
 * This is the component the material was measured against. Every number in its default style
 * is read off native screenshots of an iOS 26 tab bar in dark appearance, and the parts that
 * matter are the parts that are easy to get wrong:
 *
 *  - **At rest the indicator is not glass.** It is a flat dark inset cut into the bar, with an
 *    edge two or three pixels wide and no optics of any kind. Apple's rule for slider knobs
 *    applies to it: the knob "transforms into Liquid Glass during interaction". Give it a bend
 *    at rest and it grows a bright ring, which is the single most visible tell that an
 *    implementation is not the real thing.
 *  - **Touch-down makes it glass.** The inset swells into a lens a few points taller than the
 *    bar, standing proud by the same amount above and below, and about one item plus 16pt
 *    wide. It forms in about a tenth of a second and subsides in about a third.
 *  - **The lens looks through the bar, not past it.** On iOS the lens sits above the bar, so
 *    what reaches the eye has already been through the bar's frost. This component records the
 *    bar and hands it to the lens as the glass it looks [through][liquidGlass] — the lens's
 *    interior reads as the bar does, its rim pulls the bar's own hairline and the dark gap
 *    around the bar inward, and the content behind the bar is no more visible through the lens
 *    than it was through the bar.
 *  - **The tabs under the lens change colour because you are looking at them through it.** The
 *    row is drawn twice, once in its resting state on the bar and once in its selected state
 *    inside the lens as [refracted content][liquidGlass]. The lens shows only the part it is
 *    over, so a tab half under it is half one colour and half the other, and its edges fringe
 *    where the rim refracts them.
 *  - **The lens is the thing you drag.** It goes exactly where the finger goes, previews the
 *    tab it is over, and commits once, on release — a flick carries it to the next tab. A tap is
 *    the item's own click, once; a gesture another node takes over, a vertical scroll, a second
 *    finger or the node going away selects nothing and settles the lens back on the selection.
 *
 * With [LocalGlassAdaptiveForeground] on, colours an [item] takes from a [GlassForeground] stay readable over the page;
 * both copies of a tab always get the same answer.
 *
 * [item] is called for every tab twice on the shader path — `selected = false` for the copy on
 * the bar and `selected = true` for the copy inside the lens — and once, with the real
 * selection, where the shader is unavailable. Render the same geometry either way and change
 * only colour: the two copies have to line up to the pixel where the lens crosses them.
 *
 * Put a shadow on [modifier] with `clip = false`, so the lens can stand proud of the bar.
 */
@Composable
fun GlassTabBar(
    itemCount: Int,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** `Calm` at the theme's clarity by default ([LiquidGlassTheme]). A style given here is drawn as it is given, whatever that is. */
    style: GlassTabBarStyle = calmInTheme(),
    /** False when the user or the system has asked for less motion: no lens, no gel, no fling.
     * Follows the platform's Reduce Motion by default. */
    motionEnabled: Boolean = !rememberGlassSystemAccessibility().reduceMotion,
    /** 0 to 1, for the bar to materialize in and out. See [glassEffect]. */
    materialize: Float = 1f,
    /** A separate glass control beside the bar's trailing end that the bar fuses with while
     * pressed, such as a search button. See [GlassTabBarAccessory]. */
    trailingAccessory: GlassTabBarAccessory? = null,
    item: @Composable (index: Int, selected: Boolean) -> Unit,
) {
    // Read by the portal as state. The portal's content is composed elsewhere, and when that happens for the first time
    // in the same pass as an update of its lambda, Compose drops the update: search mode closing left the bar at the
    // faint material of its first frame.
    val values = rememberUpdatedState(remember(itemCount, selectedIndex, onSelected, style, motionEnabled, materialize, trailingAccessory, item) {
        GlassTabBarValues(itemCount, selectedIndex, onSelected, style, motionEnabled, materialize, trailingAccessory, item)
    })
    GlassPortal(modifier, belowLink = trailingAccessory?.link) { state ->
        val v = values.value
        GlassTabBar(state, v.itemCount, v.selectedIndex, v.onSelected, Modifier, v.style, v.motionEnabled, v.materialize,
            v.trailingAccessory, item = v.item)
    }
}

/** What a [GlassTabBar] call was given, for its portal to read. */
private class GlassTabBarValues(
    val itemCount: Int,
    val selectedIndex: Int,
    val onSelected: (Int) -> Unit,
    val style: GlassTabBarStyle,
    val motionEnabled: Boolean,
    val materialize: Float,
    val trailingAccessory: GlassTabBarAccessory?,
    val item: @Composable (index: Int, selected: Boolean) -> Unit,
)

/** The bar itself, drawn from [state]'s recording. The public [GlassTabBar] supplies the root's. */
@Composable
internal fun GlassTabBar(
    state: LiquidGlassState,
    itemCount: Int,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: GlassTabBarStyle = GlassTabBarStyle.Dark,
    /** False when the user or the system has asked for less motion: no lens, no gel, no fling. */
    motionEnabled: Boolean = true,
    /** 0 to 1, for the bar to materialize in and out. See [liquidGlass]. */
    materialize: Float = 1f,
    /** A separate glass control beside the bar's trailing end that the bar fuses with while
     * pressed, such as a search button. See [GlassTabBarAccessory]. */
    trailingAccessory: GlassTabBarAccessory? = null,
    /** Internal: set when an RTL bar with shared-width slots is drawn mirrored in LTR (#161). */
    mirrored: Boolean = false,
    item: @Composable (index: Int, selected: Boolean) -> Unit,
) {
    require(itemCount > 0) { "GlassTabBar needs at least one item" }
    // #161: shared-width slots are a Row, which mirrors in RTL, while the selector, press, drag and fling all count
    // slots from the left. So an RTL bar is drawn in LTR with its items in reverse order, the indices mapped at this
    // boundary, and each item still laid out in the app's own direction. Fixed slots are placed by x and need nothing.
    val outerDirection = LocalLayoutDirection.current
    if (!mirrored && outerDirection == LayoutDirection.Rtl && !style.slotWidth.isSpecified) {
        val last = itemCount - 1
        androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr,
            LocalGlassTabMirrorCount provides itemCount) {
            GlassTabBar(state, itemCount, last - selectedIndex, { onSelected(last - it) }, modifier, style, motionEnabled,
                materialize, trailingAccessory, mirrored = true) { index, selected ->
                // The app's own content gets its direction back and no mirror count, so a bar nested in it is not
                // treated as mirrored.
                androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides outerDirection,
                    LocalGlassTabMirrorCount provides -1) {
                    item(last - index, selected)
                }
            }
        }
        return
    }
    val barShape: Shape = style.shape
    // A true capsule at every size the selector passes through between inset and lens.
    val selectorShape = RoundedCornerShape(percent = 50)

    // The lens carries the selected ink only where the shader can refract it. Without the shader
    // the selector is a plain surface and the items colour themselves.
    val lensCarriesInk = glassDrawsWithShaders

    // What the lens looks through: the bar's own rendered output, plate and items together.
    val barState = rememberLiquidGlassState(
        background = state.background,
        inversion = state.inversion,
        frost = state.frost,
        contrast = state.contrast,
    )
    trailingAccessory?.link?.barState = barState
    androidx.compose.runtime.DisposableEffect(trailingAccessory?.link, barState) {
        val link = trailingAccessory?.link
        onDispose { link?.release(barState) }
    }

    // #107: a held lens that reaches over a yielding accessory looks through the bar and the accessory's own glass.
    val reachesAccessory = trailingAccessory?.yieldsToLens == true && trailingAccessory.link != null
    val accessoryLink = trailingAccessory?.link
    val lensThrough = if (reachesAccessory) remember(barState) {
        LiquidGlassState(barState.background, barState.inversion, barState.frost, barState.contrast, barState.renderScale)
    } else null
    val lensThroughLayer = if (reachesAccessory) androidx.compose.ui.graphics.rememberGraphicsLayer() else null
    val glassRegion = LocalGlassRegion.current

    // What a sheet or menu over the bar sees of it, and the ink of the tabs on it ([GlassForeground]).
    val known = remember { GlassMorphHandle(inkOnly = true) }
    val ink = known.takeIf { LocalGlassAdaptiveForeground.current }
    KnowGlass(known)
    known.portal = LocalGlassPortal.current
    // The bar at rest: its lift under a finger lasts too short to choose another ink for.
    val ground = GlassInkGround(style.bar, state, glassBarContrastSide(style.bar) ?: LocalGlassDefaults.current.dark, topShade = glassBarTopShade(style))
    // The words on a control's plain thumb and those beside it are chosen for together.
    val alike = style.pill.takeIf { it.flatColor != null }
    known.madeOf(ground.copy(alike = alike))
    // The selection has a tone of its own: over a mid-grey page no colour reads on both. It is not in [KnowGlass], where the bar would count twice.
    val selection = remember { GlassMorphHandle(inkOnly = true) }
    val selectionInk = selection.takeIf { ink != null }
    selection.portal = known.portal
    selection.madeOf(ground.copy(pill = style.pill, alike = alike))

    // The keyboard focus ring (#117) is drawn over everything the bar draws, the selector included:
    // drawn on the interactive row it sat under the pill or lens of the selected tab.
    val focusRing = remember { GlassFocusRingState() }
    val focusScope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.CompositionLocalProvider(LocalGlassFocusRing provides focusRing) {
    // Nothing here clips: the lens stands proud of the bar while it is held.
    BoxWithConstraints(
        modifier = modifier.height(style.height)
            .onGloballyPositioned { focusRing.bar = it; known.place = it; selection.place = it }
            // A pointer press anywhere on the bar hides the ring until the next key: the desktop stays in keyboard
            // input mode under touch and synthetic presses, which focus the tab they press (#143 regression in replays).
            .pointerInput(Unit) {
                // A cancelled gesture (another handler took the pointer, or the bar left) cancels this whole block and
                // its pending check: the gesture is over either way, so it must not keep blurs from counting (#218).
                try { kotlinx.coroutines.coroutineScope {
                    val watcher = this
                    var cleanup: kotlinx.coroutines.Job? = null
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            // A press, not a held pointer moving: a key pressed mid-hold must still bring the ring back.
                            if (e.changes.any { it.pressed && !it.previousPressed }) {
                                // A new press supersedes the last release's pending check.
                                cleanup?.cancel()
                                focusRing.pointerSinceKey = true
                                focusRing.pointerSinceBlur = true
                                focusRing.pointerGesture = true
                            }
                            // A press that ends with no tab focused (the row's padding) leaves nothing to suppress: clear
                            // it two frames on, after any tab the press clicked has taken focus.
                            if (e.changes.none { it.pressed } && e.changes.any { it.previousPressed }) cleanup = watcher.launch {
                                androidx.compose.runtime.withFrameNanos { }
                                androidx.compose.runtime.withFrameNanos { }
                                focusRing.pointerGesture = false
                                if (!focusRing.barFocused) {
                                    focusRing.pointerSinceKey = false
                                    focusRing.pointerSinceBlur = false
                                }
                            }
                        }
                    }
                } } finally { focusRing.pointerGesture = false }
            }
            .onPreviewKeyEvent { focusRing.pointerSinceKey = false; false }
            // Focus that comes back with no pointer press on the bar since it left came from the keyboard (a Tab from a
            // text field, whose key the bar never sees) or from code: show the ring again. A pointer's own press
            // reaches this bar (Initial pass) before the tab it presses takes focus.
            .onFocusChanged {
                focusRing.barFocused = it.hasFocus
                // A blur inside a pointer gesture is focus passing between two tabs, not focus leaving the bar (#218).
                if (!it.hasFocus) {
                    if (!focusRing.pointerGesture) focusRing.pointerSinceBlur = false
                    // Inside a gesture, wait a frame: focus passing between two tabs is back by then. Still gone, it was a
                    // real blur, and the gesture is over too (a cancelled press sends this bar no release to end it).
                    else focusScope.launch {
                        androidx.compose.runtime.withFrameNanos { }
                        if (!focusRing.barFocused) { focusRing.pointerSinceBlur = false; focusRing.pointerGesture = false }
                    }
                }
                else if (!focusRing.pointerSinceBlur) focusRing.pointerSinceKey = false
            }
            .drawWithContent {
                drawContent()
                // In the bar's own coordinates, so a scaled or rotated ancestor cannot misplace it.
                val target = focusRing.target.value
                val bar = focusRing.bar
                if (target != null && bar != null && bar.isAttached && target.cell.isAttached) {
                    drawGlassFocusRing(bar.localBoundingBoxOf(target.cell, clipBounds = false))
                }
            },
    ) {
        val inputs = GlassTabBarInputs(state, itemCount, style, motionEnabled, materialize, trailingAccessory, item, barShape,
            selectorShape, lensCarriesInk, barState, reachesAccessory, accessoryLink, lensThrough, lensThroughLayer, glassRegion, focusRing, ink, selectionInk)
        val layout = GlassTabBarLayout(LocalDensity.current,
            // The accessory's side follows the app's direction, also when the bar is drawn mirrored (#161).
            rtl = mirrored || LocalLayoutDirection.current == LayoutDirection.Rtl,
            maxWidth, maxHeight, style, itemCount, selectedIndex)
        val frame = glassTabBarFrame(inputs, layout, onSelected)
        GlassTabBarHaptics(frame)
        frame.attachSelector()
        val held = frame.poseHandle?.held ?: frame.handle?.held ?: frame.gesture.v2HeldState.value
        GlassTabBarLargeContent(frame, held)
        GlassTabBarPoseEffects(frame)
        GlassTabBarBodyEffects(frame)
        GlassTabBarCapsuleEffects(frame, held)
        val look = glassTabBarLook(frame, held)
        // The latest selection, for a gesture that outlives the composition it started in.
        val touch = GlassTabBarTouch(frame, look.selectorBox, rememberUpdatedState(layout.selected))
        GlassTabBarPreviewEffects(frame)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassTabBarSemantics(frame, look)
                .glassTabBarHover(frame)
                .glassTabBarGesture(frame, touch, held),
        ) {
            GlassTabBarTouchRoom(this@BoxWithConstraints.maxHeight)
            // The bar: plate and items, recorded so the lens can look through them. The lens is
            // a sibling of this box, not a child, or it would sample itself. While held the
            // whole bar grows about its centre and its material lifts (1.05 and +16/255 on the
            // iOS 27 reference), so the recording is laid out with a margin to grow into: the
            // plate is laid out at the grown size, so its backdrop stays 1:1, and the items
            // scale with it.
            val barScale = 1f + (style.heldScale - 1f) * look.lift
            val barFuse = glassTabBarFuse(frame, look, barScale)
            val accessoryFuse = glassTabBarAccessoryFuse(frame, look, barScale, barFuse)
            GlassTabBarPlate(frame, look, barScale, barFuse ?: accessoryFuse)
            if (frame.anyHandle) GlassTabBarBodySelector(frame, look, accessoryFuse)
            else GlassTabBarCapsuleSelector(frame, look, barScale)
            // Without a lens to carry the selected ink, the tabs are drawn over the selector.
            if (!frame.inputs.lensCarriesInk) {
                Box(Modifier.fillMaxSize().glassBarGrowthRoom(style.heldScale)) { GlassTabBarPlateItems(frame, look, barScale) }
            }
        }
    }
    }
}

/**
 * Room for a finger over and under a bar lower than 48 dp (a segmented control), without drawing or laying out anything
 * larger. Compose widens a small target by itself only where nothing else lies, and a bar on a sheet has the sheet under it.
 */
@Composable
private fun BoxScope.GlassTabBarTouchRoom(barHeight: Dp) {
    val room = (GlassMinimumTouchTarget - barHeight) / 2
    if (room <= 0.dp) return
    for (side in listOf(Alignment.TopCenter to -room, Alignment.BottomCenter to room))
        // It only has to be hit: the gesture is on its parent.
        Box(Modifier.align(side.first).offset(y = side.second).fillMaxWidth().height(room).pointerInput(Unit) { })
}

private val GlassMinimumTouchTarget = 48.dp

/** What the caller and the outer bar hand to one composition of the bar's body. */
private class GlassTabBarInputs(
    val state: LiquidGlassState,
    val itemCount: Int,
    val style: GlassTabBarStyle,
    val motionEnabled: Boolean,
    val materialize: Float,
    val trailingAccessory: GlassTabBarAccessory?,
    val item: @Composable (index: Int, selected: Boolean) -> Unit,
    val barShape: Shape,
    val selectorShape: Shape,
    val lensCarriesInk: Boolean,
    val barState: LiquidGlassState,
    val reachesAccessory: Boolean,
    val accessoryLink: GlassAccessoryLink?,
    val lensThrough: LiquidGlassState?,
    val lensThroughLayer: androidx.compose.ui.graphics.layer.GraphicsLayer?,
    val glassRegion: GlassRegion?,
    val focusRing: GlassFocusRingState,
    /** What a [GlassForeground] in a tab finds as its glass, on the bar and on its selection; null while [LocalGlassAdaptiveForeground] is off. */
    val ink: GlassMorphHandle?,
    val selectionInk: GlassMorphHandle?,
)

/** The bar's measured size and the item layout that follows from it. */
private class GlassTabBarLayout(
    val density: Density,
    val rtl: Boolean,
    barWidthDp: Dp,
    val barHeightDp: Dp,
    style: GlassTabBarStyle,
    itemCount: Int,
    selectedIndex: Int,
) {
    val barWidthPx = with(density) { barWidthDp.toPx() }
    val barHeightPx = with(density) { barHeightDp.toPx() }
    val geometry = glassTabBarGeometry(density, barWidthPx, style, itemCount)
    val slotWidthDp = with(density) { geometry.slotWidth.toDp() }
    val flingVelocity = with(density) { style.flingVelocity.toPx() }
    val gelReference = with(density) { style.gelReference.toPx() }
    val selected = selectedIndex.coerceIn(0, itemCount - 1)
    val restingAt = geometry.centreOf(selected)
}

/**
 * What the bar remembers about the finger and, for the capsule selector, its spring. The states are exposed
 * so each part of the bar can delegate to them by name.
 */
@Stable
private class GlassTabBarGestureState(val scope: CoroutineScope, restingAt: Float) {
    // Which tab the finger is over, or -1 when no finger is involved. A press or a drag
    // *shows* the tab it is over; it does not switch to it. Switching on every boundary
    // builds a screen per tab crossed, which can starve the gesture on a slow screen;
    // committing once on release is also what the gesture means.
    val dragIndexState = mutableIntStateOf(-1)
    // The item a finger is on without having brought the selection there ([glassTabBarMark]), or -1.
    val markedState = mutableIntStateOf(-1)
    // The marked item a finger has just lifted from, until the host has had time to answer; or -1.
    val chosenState = mutableIntStateOf(-1)
    // When that was, in the pointer's seconds, for [GlassPoseHandle.askedAt]; NaN once it has been used. Read when an answer comes, not in composition.
    var chosenAt = Double.NaN

    // True from the down of a finger that moves the selector to the end of its gesture, however that ends.
    val gestureDownState = mutableStateOf(false)

    // The selector's position. A plain float rather than an Animatable, because a drag
    // callback cannot suspend and the lens has to be where the finger is on the same frame.
    val offsetXState = mutableFloatStateOf(restingAt)
    val settleVelocityState = mutableFloatStateOf(0f)
    val settleTargetState = mutableFloatStateOf(restingAt)
    val motionState = mutableStateOf<Job?>(null)
    val barDownState = mutableStateOf(Offset.Zero)
    // GlassPoseSpec.barPressDelaySeconds: where the finger is while the bar's press waits.
    val pendingBarPressState = mutableStateOf<Offset?>(null)
    val v2HeldState = mutableStateOf(false)
    val draggingState = mutableStateOf(false)
    val liveVelocityState = mutableFloatStateOf(0f)
    val tapRimPulseEpochState = mutableIntStateOf(0)

    private var offsetX by offsetXState
    private var settleVelocity by settleVelocityState
    private var settleTarget by settleTargetState
    private var motion by motionState

    fun settleTo(target: Float, initialVelocity: Float, spec: AnimationSpec<Float>) {
        motion?.cancel()
        settleTarget = target
        motion = scope.launch {
            animate(
                initialValue = offsetX,
                targetValue = target,
                initialVelocity = initialVelocity,
                animationSpec = GlassSteadySpec(spec),
            ) { value, velocity ->
                offsetX = value
                settleVelocity = velocity
            }
            settleVelocity = 0f
        }
    }
}

/** One composition of the bar's body: its inputs, layout, gesture state and selector. */
private class GlassTabBarFrame(
    val inputs: GlassTabBarInputs,
    val layout: GlassTabBarLayout,
    val gesture: GlassTabBarGestureState,
    // The gesture coroutine outlives the composition that started it, so it must not keep
    // calling the callback it happened to be born with.
    val select: State<(Int) -> Unit>,
    val press: GlassPressSource,
    val barPress: GlassPressSource,
    val barDrawing: GlassMaterialDrawingState?,
    val handle: GlassSelectorHandle?,
    val poseHandle: GlassPoseHandle?,
    val selectorBar: GlassSelectorBar?,
    val itemInk: GlassItemBounds,
    /** What this bar's selector is made of where it is the bubble; null for the presets of before it. */
    val bubble: GlassBubbleMaterial?,
    /**
     * What a control decides about its bubble ([glassControlTravel]); null on a tab bar. The bubble is a control's where it rests as a plain colour. A
     * control's track does not answer a finger, its labels keep their size and colour, and a finger beside the bubble only marks ([glassTabBarMark]).
     */
    val travel: GlassBubbleTravel?,
) {
    val spec get() = inputs.style.selector
    val usePose get() = spec?.poseMotion == true
    val anyHandle get() = handle != null || poseHandle != null
    val activeIndex = if (gesture.dragIndexState.intValue >= 0) gesture.dragIndexState.intValue else layout.selected
    // One layout snapshot serves the body's admission, both paint variants and the semantics.
    private val formationNow = poseHandle?.formation ?: handle?.formation ?: 0f
    val transitAppearance = poseHandle?.transitAppearance ?: 0f
    private val emphasisNow = inkScale(formationNow,transitAppearance)
    // The ink's own vertical half extent, measured from the row the body has to make room
    // for. Horizontal span alone does not prove a label fits inside a rounded end.
    val inkHalfHeightPx = with(layout.density) {
        (layout.barHeightDp / 2f - inputs.style.pillInset).toPx().coerceAtLeast(0f) * INK_VERTICAL_SHARE
    } * emphasisNow

    /** How much larger the item under the selector is drawn: [GlassBubbleMaterial.inkScale], and nothing on a control. */
    fun inkScale(formation: Float, transit: Float): Float = when {
        travel != null -> 1f
        bubble != null -> bubble.inkScale(formation, transit)
        else -> glassTransitInkScale(inputs.style, formation, transit)
    }

    /** Gives the selector's controller its bar and the items' ink the first time, and refreshes the ink's bounds. */
    fun attachSelector() {
        val selected = layout.selected
        if (anyHandle && selectorBar != null) {
            itemInk.refresh(selectorBar, selected, emphasisNow)
            if (handle != null && !handle.controller.started) {
                handle.controller.attach(selectorBar, itemInk.bounds, itemInk.centres, inkHalfHeightPx)
                handle.controller.snapToRest(selected)
                handle.publish()
            }
            if (poseHandle != null && !poseHandle.controller.started) {
                poseHandle.controller.attach(selectorBar, itemInk.bounds, itemInk.centres, inkHalfHeightPx)
                poseHandle.controller.snapToRest(selected)
                poseHandle.publish()
            }
        }
    }
}

/** How the bar looks in this composition: the selector's formation and box, and the touch feedback. */
private class GlassTabBarLook(
    val held: Boolean,
    val lift: Float,
    val inkLiftState: State<Float>,
    val v2LiftState: State<Float>,
    val itemShare: (() -> Float)?,
    val touchAmount: Float,
    /** The glow round a tapping finger (#236), as a touch amount. */
    val tapGlow: Float,
    val barRimPulse: Animatable<Float, AnimationVector1D>,
    val selectorWidth: Dp,
    val selectorHeight: Dp,
    val selectorWidthPx: Float,
    val selectorHeightPx: Float,
    private val selectorRisePx: Float,
    val selectorX: Float,
    private val barHeightPx: Float,
    val gel: Float,
    val selectorBox: State<Rect>,
) {
    fun selectorLeft() = selectorX - selectorWidthPx / 2f
    fun selectorTop() = (barHeightPx - selectorHeightPx) / 2f - selectorRisePx
}

/** Remembers the bar's state and selector controller and gathers them for the rest of the body. */
@Composable
private fun glassTabBarFrame(inputs: GlassTabBarInputs, layout: GlassTabBarLayout, onSelected: (Int) -> Unit): GlassTabBarFrame {
    val style = inputs.style
    val density = layout.density
    val scope = rememberCoroutineScope()
    val gesture = remember { GlassTabBarGestureState(scope, layout.restingAt) }
    val select = rememberUpdatedState(onSelected)
    val press = rememberGlassPressSource().also { it.graded = false }
    val barPress = rememberGlassPressSource().also { it.graded = false }
    val barDrawing = remember(style.deformItemsWithBar) {
        if (style.deformItemsWithBar) GlassMaterialDrawingState() else null
    }

    // The V3 deforming body, when this style asks for one. Null leaves every line below on
    // the capsule path this component shipped with, which is what keeps the existing
    // behaviour, presets and tests exactly as they were.
    val spec = style.selector
    // Exactly one of these is non-null. `poseMotion` selects the 2D pose body this pass
    // introduced; the other path is the five-coordinate horizontal-only controller whose
    // motion the owner rejected, kept reachable so the two can be compared on one phone.
    val usePose = spec != null && spec.poseMotion
    val handle = if (spec != null && !usePose) {
        remember(spec) { GlassSelectorHandle(GlassSelectorController(spec)) }
    } else {
        null
    }
    // An app may have given the style another lens; the shadow under the light one was measured with its own.
    val bubble = remember(style, usePose) {
        if (usePose && spec?.response == GlassResponse.Calm) style.bubbleMaterial().copy(ringShadow = style.lens == CalmLightLens) else null
    }
    val travel = if (bubble?.restsPlain == true) remember(style, layout.slotWidthDp) { glassControlTravel(style, layout.slotWidthDp) } else null
    val poseHandle = if (spec != null && usePose) {
        if (spec.response == GlassResponse.Calm) rememberGlassBubbleHandle(spec, travel)
        else remember(spec) { GlassPoseHandle(GlassPoseController(GlassPoseSpec())) }
    } else {
        null
    }
    val anyHandle = handle != null || poseHandle != null
    // GlassPoseSpec.hoverScale: the tab under a hovering pointer lifts (Calm); other styles keep 1, and so does
    // reduced motion, which asks for no such animation.
    inputs.focusRing.hoverScale = if (inputs.motionEnabled) poseHandle?.controller?.spec?.hoverScale ?: 1f else 1f
    val barCache = handle?.barCache ?: poseHandle?.barCache
    val selectorBar = if (anyHandle && spec != null) {
        glassSelectorBarOf(
            density, layout.barWidthPx, layout.barHeightPx, style, inputs.itemCount, 0f, spec,
            cache = barCache,
        )
    } else {
        null
    }
    val itemInk = remember(inputs.itemCount) { GlassItemBounds(inputs.itemCount) }
    return GlassTabBarFrame(inputs, layout, gesture, select, press, barPress, barDrawing, handle, poseHandle, selectorBar, itemInk, bubble, travel)
}

/** One tick each time a finger marks another tab. */
@Composable
@NonRestartableComposable
private fun GlassTabBarHaptics(frame: GlassTabBarFrame) {
    val activeIndex = frame.activeIndex
    val poseHandle = frame.poseHandle
    val dragIndex by frame.gesture.dragIndexState
    // GlassPoseSpec.selectionHaptics: one tick each time a finger marks another tab (a tap, or
    // a held lens crossing a boundary); never for the host's own selection changes.
    val haptics = LocalHapticFeedback.current
    val selectionHaptics = poseHandle?.controller?.spec?.selectionHaptics == true
    var chosen by frame.gesture.chosenState
    var tickedIndex by remember { mutableIntStateOf(activeIndex) }
    LaunchedEffect(activeIndex) {
        if (activeIndex != tickedIndex) {
            if (selectionHaptics && (dragIndex >= 0 || chosen == activeIndex)) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            tickedIndex = activeIndex
        }
    }
    // A host that declined it may go there by itself later, without a tick.
    LaunchedEffect(chosen) {
        if (chosen < 0) return@LaunchedEffect
        delay(SELECTION_GRACE_MILLIS)
        chosen = -1
        frame.gesture.chosenAt = Double.NaN
    }
}

/** The magnified tab at accessibility text sizes. */
@Composable
@NonRestartableComposable
private fun GlassTabBarLargeContent(frame: GlassTabBarFrame, held: Boolean) {
    val itemCount = frame.inputs.itemCount
    val item = frame.inputs.item
    val activeIndex = frame.gesture.markedState.intValue.takeIf { it >= 0 } ?: frame.activeIndex
    val handle = frame.handle
    val poseHandle = frame.poseHandle
    // At accessibility text sizes a held tab shows itself magnified in the middle of the window (#145), once the
    // press has lasted GlassLargeContentHoldSeconds: some selector paths report `held` from touch-down, and a tap
    // must never flash the viewer. Counted in frame time, so a test or replay clock drives it.
    val wantsViewer = held && LocalDensity.current.fontScale >= GlassLargeContentFontScale
    var viewerReady by remember { mutableStateOf(false) }
    LaunchedEffect(wantsViewer) {
        viewerReady = false
        if (!wantsViewer) return@LaunchedEffect
        // Counted from the press: a controller raises `held` only after its own hold threshold.
        val threshold = poseHandle?.controller?.holdAfterSeconds ?: handle?.controller?.spec?.holdThresholdSeconds ?: 0f
        val wait = ((GlassLargeContentHoldSeconds - threshold).coerceAtLeast(0f) * 1e9f).toLong()
        awaitGlassFrames(wait)
        viewerReady = true
    }
    if (wantsViewer && viewerReady && activeIndex in 0 until itemCount) {
        GlassLargeContentViewer(LocalGlassDefaults.current.dark) { item(activeIndex, true) }
    }
}

/** Aims the pose selector at the selection, delays the bar's press and runs the selector's frame loop. */
@Composable
@NonRestartableComposable
private fun GlassTabBarPoseEffects(frame: GlassTabBarFrame) {
    val itemCount = frame.inputs.itemCount
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val density = frame.layout.density
    val barWidthPx = frame.layout.barWidthPx
    val barHeightPx = frame.layout.barHeightPx
    val geometry = frame.layout.geometry
    val selected = frame.layout.selected
    val barPress = frame.barPress
    val spec = frame.spec
    val itemInk = frame.itemInk
    val inkHalfHeightPx = frame.inkHalfHeightPx
    val barDown by frame.gesture.barDownState
    var pendingBarPress by frame.gesture.pendingBarPressState
    // Only follow the selection when the finger is not the one moving it. The retarget is
    // keyed on the geometry as well as the selection: the same selected index in a resized
    // bar is a **different pixel anchor**, and keeping the old target because the index did
    // not change is what left the body on the previous layout's centre.
    val poseHandle = frame.poseHandle ?: return
    LaunchedEffect(poseHandle, selected, geometry) {
        poseHandle.askedAt = frame.gesture.chosenAt
        // A control's bubble is lifted for what a finger has chosen; what the app sets moves the plain thumb.
        if (frame.travel != null) poseHandle.controller.liftsTrips = !frame.gesture.chosenAt.isNaN()
        frame.gesture.chosenAt = Double.NaN
        poseHandle.controller.retarget(selected)
        poseHandle.wake()
    }
    LaunchedEffect(poseHandle, geometry, motionEnabled) { poseHandle.wake() }
    barPress.downStiffness = poseHandle.controller.barPressRate
    // GlassPoseSpec.barPressDelaySeconds: a still press reaches the bar after the delay.
    val barPending = pendingBarPress != null
    LaunchedEffect(poseHandle, barPending) {
        if (!barPending) return@LaunchedEffect
        // On the frame clock, not wall time: a replay renders frames slower than real time.
        val wait = (poseHandle.controller.barPressDelay * 1e9f).toLong()
        if (wait > 0L) awaitGlassFrames(wait) else withFrameNanos { }
        pendingBarPress?.let { p ->
            pendingBarPress = null
            barPress.downStiffness = poseHandle.controller.barPressRate
            barPress.press(p, p - barDown)
        }
    }
    GlassPoseFrameLoop(
        handle = poseHandle,
        barProvider = {
            glassSelectorBarOf(
                density, barWidthPx, barHeightPx, style, itemCount, poseHandle.formation,
                spec!!, cache = poseHandle.barCache,
            )
        },
        itemBounds = itemInk.bounds,
        itemCentres = itemInk.centres,
        inkHalfHeight = inkHalfHeightPx,
        motionEnabled = motionEnabled,
    )
}

/** The same for the horizontal-only body selector. */
@Composable
@NonRestartableComposable
private fun GlassTabBarBodyEffects(frame: GlassTabBarFrame) {
    val itemCount = frame.inputs.itemCount
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val density = frame.layout.density
    val barWidthPx = frame.layout.barWidthPx
    val barHeightPx = frame.layout.barHeightPx
    val geometry = frame.layout.geometry
    val selected = frame.layout.selected
    val spec = frame.spec
    val itemInk = frame.itemInk
    val inkHalfHeightPx = frame.inkHalfHeightPx
    val handle = frame.handle ?: return
    LaunchedEffect(handle, selected, geometry) {
        handle.controller.retarget(selected)
        handle.wake()
    }
    // A layout or motion change no longer restarts the loop - the clock is retained with
    // the handle - so it has to wake it instead.
    LaunchedEffect(handle, geometry, motionEnabled) { handle.wake() }
    GlassSelectorFrameLoop(
        handle = handle,
        barProvider = {
            glassSelectorBarOf(
                density, barWidthPx, barHeightPx, style, itemCount, handle.formation, spec!!,
                cache = handle.barCache,
            )
        },
        itemBounds = itemInk.bounds,
        itemCentres = itemInk.centres,
        inkHalfHeight = inkHalfHeightPx,
        motionEnabled = motionEnabled,
    )
}

/** The capsule selector follows a selection the finger did not make. */
@Composable
@NonRestartableComposable
private fun GlassTabBarCapsuleEffects(frame: GlassTabBarFrame, held: Boolean) {
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val restingAt = frame.layout.restingAt
    val anyHandle = frame.anyHandle
    val dragIndex by frame.gesture.dragIndexState
    var offsetX by frame.gesture.offsetXState
    val settleVelocity by frame.gesture.settleVelocityState
    var settleTarget by frame.gesture.settleTargetState
    val motion by frame.gesture.motionState
    val dragging by frame.gesture.draggingState
    LaunchedEffect(restingAt, motionEnabled) {
        if (anyHandle) return@LaunchedEffect
        if (held || dragging || dragIndex >= 0) return@LaunchedEffect
        // A release has already aimed here and is carrying the fling velocity with it.
        if (settleTarget == restingAt) return@LaunchedEffect
        // Do not launch on the very first composition either: the lens is already at rest there.
        if (settleTarget.isNaN() && offsetX == restingAt) { settleTarget = restingAt; return@LaunchedEffect }
        if (!motionEnabled) {
            motion?.cancel()
            settleTarget = restingAt
            offsetX = restingAt
        } else {
            // From the spring's running velocity: a selection that changes while the lens is still
            // settling continues its motion rather than restarting from rest (Phase 2 audit).
            frame.gesture.settleTo(restingAt, settleVelocity, style.settle)
        }
    }
}

/** The selector's formation, its box and the bar's touch feedback for this composition. */
@Composable
private fun glassTabBarLook(frame: GlassTabBarFrame, held: Boolean): GlassTabBarLook {
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val reachesAccessory = frame.inputs.reachesAccessory
    val accessoryLink = frame.inputs.accessoryLink
    val density = frame.layout.density
    val barHeightDp = frame.layout.barHeightDp
    val barHeightPx = frame.layout.barHeightPx
    val slotWidthDp = frame.layout.slotWidthDp
    val gelReference = frame.layout.gelReference
    val handle = frame.handle
    val poseHandle = frame.poseHandle
    val anyHandle = frame.anyHandle
    val gestureDown by frame.gesture.gestureDownState
    val offsetX by frame.gesture.offsetXState
    val settleVelocity by frame.gesture.settleVelocityState
    val v2Held by frame.gesture.v2HeldState
    val dragging by frame.gesture.draggingState
    val liveVelocity by frame.gesture.liveVelocityState
    val tapRimPulseEpoch by frame.gesture.tapRimPulseEpochState
    // GlassPoseSpec.heldInkLift: rises within 80 ms of the hold, lets go over about .35 s after the lift.
    val heldInkLift = if (frame.travel != null) 0f else poseHandle?.controller?.spec?.heldInkLift ?: 0f
    val inkLiftState = animateFloatAsState(
        targetValue = if (held && heldInkLift > 0f) heldInkLift else 0f,
        animationSpec = if (held) tween(80) else tween(350),
        label = "glass_tab_bar_ink_lift",
    )

    // Inset to lens and back, size and material on one spring so the rim cannot arrive
    // after the shape.
    val v2LiftState = animateFloatAsState(
        targetValue = if (v2Held) 1f else 0f,
        animationSpec = GlassSteadySpec(when {
            !motionEnabled -> snap()
            held -> style.form
            else -> style.subside
        }),
        label = "glass_tab_bar_lift",
    )
    val v2Lift = v2LiftState.value
    // V3 drives formation from the controller, which is what makes a quick tap never start
    // the protruding held lens: only an eligible press that outlives the hold threshold, or
    // a recognized drag, forms it.
    val lift = poseHandle?.formation ?: handle?.formation ?: v2Lift
    val inks = frame.inputs
    val raise = remember(inks.ink, poseHandle, handle, v2LiftState) {
        inks.ink?.let { bar -> GlassInkRaise(bar, derivedStateOf {
            // Not for a tap, whose lens is gone sooner than a label can change twice; the older selector does not tell the two apart.
            glassInkRaiseShare(poseHandle?.holdLean ?: if (handle != null) handle.formation else v2LiftState.value)
        }) }
    }
    inks.selectionInk?.raise = raise
    // Capture the accessory button into a layer only while the selector is actually raised (#107),
    // keeping resting and search-button-only frames bit-for-bit identical to the direct draw path.
    androidx.compose.runtime.SideEffect { accessoryLink?.captured = reachesAccessory && lift > 0.005f }
    // [GlassTabBarStyle.itemsFollowBarPress]: false, the ink follows the bar's pressed drawing
    // only as far as the selector has formed (a hold), so a tap's press leaves it in place.
    val itemShare: (() -> Float)? = if (style.itemsFollowBarPress) null
        else ({
            // A tap's transit forms the selector part way; only a hold's formation counts.
            // On a released hold, holdLook lets the bar-press share subside smoothly with fill/lean (#103).
            val f = (((poseHandle?.holdLook ?: handle?.formation ?: lift) - 0.5f) / 0.5f).coerceIn(0f, 1f)
            f * f * (3f - 2f * f)
        })
    // [GlassTabBarStyle.touchLift]: the bar's material lift for any touch, not only a hold.
    val touchAmount by animateFloatAsState(
        targetValue = if (gestureDown && style.touchLift && motionEnabled) 1f else 0f,
        animationSpec = if (gestureDown) tween(50) else tween(260),
        label = "glass_tab_bar_touch",
    )
    // The dark bar glows round a tapping finger (#236): iOS's reads 54 near it against 43-44 at the far end (docs/1, six
    // taps, 0-67 ms after the ink leaves) and is even again 0.1 s later. A hold's lens covers the place, so it has none.
    val tapping = gestureDown && !held && motionEnabled && style.touchLift && style.bar.specular > 0f
    val tapGlow by animateFloatAsState(
        targetValue = if (tapping) GlassBarTapGlow else 0f,
        animationSpec = if (tapping) tween(50) else tween(durationMillis = 100, delayMillis = if (held) 0 else 50),
        label = "glass_tab_bar_tap_glow",
    )
    // #111: tap press-lighting dynamics on the bar's own rim — triggered ONLY on tap commit (pointer up
    // to another tab without holding), peaking briefly (+15%) and dipping below rest (-13) at ~200-300 ms
    // before settling back to 0, leaving holds bit-for-bit untouched.
    val barRimPulse = remember { Animatable(0f) }
    LaunchedEffect(tapRimPulseEpoch, motionEnabled, style.touchLift) {
        if (tapRimPulseEpoch == 0 || !motionEnabled || !style.touchLift) {
            barRimPulse.snapTo(0f)
            return@LaunchedEffect
        }
        barRimPulse.snapTo(1f)
        barRimPulse.animateTo(0f, GlassSteadySpec(spring(dampingRatio = 0.34f, stiffness = 240f)))
    }
    LaunchedEffect(held) {
        if (held && barRimPulse.value != 0f) barRimPulse.snapTo(0f)
    }
    val pillHeight: Dp = barHeightDp - style.pillInset * 2
    val lensHeight: Dp = barHeightDp + style.lensOverflow * 2
    val pillWidthDp: Dp = if (style.pillWidth.isSpecified) maxOf(style.pillWidth, slotWidthDp) else slotWidthDp
    val selectorWidth: Dp = lerp(pillWidthDp, pillWidthDp + style.lensExtraWidth, lift)
    val selectorHeight: Dp = lerp(pillHeight, lensHeight, lift)
    val selectorWidthPx = with(density) { selectorWidth.toPx() }
    val selectorHeightPx = with(density) { selectorHeight.toPx() }
    val selectorRisePx = with(density) { style.lensRise.toPx() } * lift
    // The V3 body owns its own centre; offsetX follows it so semantics, the press glow and
    // the diagnostics all read one number.
    val selectorX = poseHandle?.centreX ?: handle?.centreX ?: offsetX
    // The gesture coroutine is not restarted by recomposition, so it reads the capsule's box
    // through this rather than through values captured when the coroutine started.
    val selectorLeft = selectorX - selectorWidthPx / 2f
    val selectorTop = (barHeightPx - selectorHeightPx) / 2f - selectorRisePx
    val selectorBox = rememberUpdatedState(
        Rect(selectorLeft, selectorTop, selectorLeft + selectorWidthPx, selectorTop + selectorHeightPx),
    )

    // Apple's "gel-like flexibility as it moves in tandem with your interaction": a few
    // percent along the travel at speed, lagged by its own spring so the deformation trails
    // the movement. An unlagged stretch reads as a rendering artefact.
    val velocityNow = if (dragging) liveVelocity else settleVelocity
    val gelTarget = if (motionEnabled) {
        style.gel * (abs(velocityNow) / gelReference).coerceAtMost(1f)
    } else {
        0f
    }
    val gel by animateFloatAsState(
        // V3 has no global gel: the body's own length, radius and end asymmetry carry the
        // deformation, so nothing rasterised is ever scaled (V3-MODEL section 3's identity
        // invariant). The capsule path keeps the measured stretch it shipped with.
        targetValue = if (anyHandle) 0f else gelTarget,
        animationSpec = GlassSteadySpec(style.gelSpring),
        label = "glass_tab_bar_gel",
    )
    return GlassTabBarLook(held, lift, inkLiftState, v2LiftState, itemShare, touchAmount, tapGlow, barRimPulse, selectorWidth, selectorHeight,
        selectorWidthPx, selectorHeightPx, selectorRisePx, selectorX, barHeightPx, gel, selectorBox)
}

/**
 * How a pointer reaches the bar: every press, move and release goes through here. The gesture that holds one
 * outlives the composition that made it, so it reads the selection and the capsule's box through their states.
 */
private class GlassTabBarTouch(
    frame: GlassTabBarFrame,
    val selectorBox: State<Rect>,
    val currentSelected: State<Int>,
) {
    private val geometry = frame.layout.geometry
    private val style = frame.inputs.style
    private val motionEnabled = frame.inputs.motionEnabled
    private val handle = frame.handle
    private val poseHandle = frame.poseHandle
    private val press = frame.press
    private val barPress = frame.barPress
    private val gesture = frame.gesture
    private var dragIndex by gesture.dragIndexState
    private var offsetX by gesture.offsetXState
    private var settleVelocity by gesture.settleVelocityState
    private var settleTarget by gesture.settleTargetState
    private var motion by gesture.motionState
    private var barDown by gesture.barDownState
    private var pendingBarPress by gesture.pendingBarPressState
    private var v2Held by gesture.v2HeldState
    private var dragging by gesture.draggingState
    private var liveVelocity by gesture.liveVelocityState
    private val onControl = frame.travel != null
    private val middle = frame.layout.barHeightPx / 2f
    private var aside = 0f

    /** A finger has come down at [at]: what follows is felt from there ([felt]). */
    fun begin(at: Offset) {
        aside = if (onControl) geometry.centreOf(currentSelected.value) - at.x else 0f
    }

    /**
     * Where the selector feels a finger that is at [at]. A tab bar's comes to the finger. A control's feels it as if it had come down on its own middle, wherever in
     * the segment or over its edge that was: the bubble grows where it lies, and is carried along the track at the distance it has from the finger.
     */
    fun felt(at: Offset): Offset = if (onControl) Offset(at.x + aside, middle) else at

    // Clamped to the lens: a finger that grabbed away from it still lights the edge it is
    // pulling on, instead of aiming the glow off-panel where it simply vanishes.
    //
    // This is the **capsule** selector's box. The V3 node is a different node at a different
    // origin and a different size, and `uTouch` warps the sampled source, so feeding it a
    // point measured against this box is an optical defect and not merely a misplaced glow.
    // V3 therefore stores the pointer in the stable bar frame and resolves it against the
    // node origin the frame is actually using - see GlassSelectorHandle.resolvePress.
    private fun localPress(x: Float, y: Float): Offset {
        val box = selectorBox.value
        return Offset((x - box.left).coerceIn(0f, box.width), (y - box.top).coerceIn(0f, box.height))
    }

    /** One pointer entry point for both paths, each in its own declared frame. */
    fun pressAt(x: Float, y: Float) {
        if (onControl) {
            // The track does not answer a finger.
        } else if (poseHandle != null && poseHandle.controller.spec.barPressDelaySeconds > 0f &&
            !barPress.dragging && !barPress.isPressed) {
            pendingBarPress = Offset(x, y)
        } else barPress.press(Offset(x, y), Offset(x, y) - barDown)
        when {
            poseHandle != null -> {
                poseHandle.barPointerX = x
                poseHandle.barPointerY = if (onControl) middle else y
                poseHandle.resolvePress()
            }
            handle != null -> {
                handle.barPointerX = x
                handle.barPointerY = y
                handle.resolvePress()
            }
            else -> press.press(localPress(x, y))
        }
    }

    fun releasePress() {
        handle?.barPointerX = Float.NaN
        handle?.barPointerY = Float.NaN
        poseHandle?.barPointerX = Float.NaN
        poseHandle?.barPointerY = Float.NaN
        press.release()
        pendingBarPress = null
        barPress.release()
    }

    // Every way a gesture ends short of a committed drag: the finger lifts on a tap (the item's own
    // clickable is the one owner of that selection), another node takes the pointer, a vertical
    // scroll wins, a second finger replaces the first, or the node goes away. Nothing is selected
    // here; the preview ends and the lens settles from wherever it is to the selection the host
    // actually holds, carrying only the velocity a spring already has (a drag has none to carry).
    //
    // [tapped] is the tab a finger lifted on without dragging. The item's clickable selects it
    // after this runs, but the selection the host holds is still the old one here; aiming the
    // body at it would spend the frames until the new selection lands travelling backwards.
    // The tap's tab is kept as the preview instead, and the grace below recovers if the host
    // declines it.
    fun releaseToSelection(active: Boolean, tapped: Int = -1) {
        v2Held = false
        dragging = false
        liveVelocity = 0f
        releasePress()
        dragIndex = tapped
        val aim = if (tapped >= 0) tapped else currentSelected.value
        if (poseHandle != null) {
            // The same continuous recovery toward the latest legitimate selection, with no
            // new commit: a cancelled gesture is not a successful release, and waits for nothing.
            if (tapped >= 0) poseHandle.controller.pointerUp(aim) else poseHandle.controller.cancel(aim)
            poseHandle.wake()
            return
        }
        if (handle != null) {
            // The body recovers its geometry continuously from wherever it is, under the
            // release envelope, and commits nothing.
            handle.controller.cancel(aim)
            handle.wake()
            return
        }
        if (!active) {
            // The node is gone or restarting: launch nothing, and leave the target unset so the
            // effect that follows the selection re-aims the lens if it comes back.
            settleTarget = Float.NaN
            return
        }
        val target = geometry.centreOf(aim)
        if (!motionEnabled) {
            motion?.cancel()
            settleTarget = target
            offsetX = target
            settleVelocity = 0f
        } else if (settleTarget != target || motion?.isActive != true) {
            gesture.settleTo(target, settleVelocity, style.settle)
        }
    }
}

/** Ends the preview when the selection lands, or when the host declines it. */
@Composable
@NonRestartableComposable
private fun GlassTabBarPreviewEffects(frame: GlassTabBarFrame) {
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val selected = frame.layout.selected
    val restingAt = frame.layout.restingAt
    val handle = frame.handle
    val poseHandle = frame.poseHandle
    var dragIndex by frame.gesture.dragIndexState
    val gestureDown by frame.gesture.gestureDownState
    var offsetX by frame.gesture.offsetXState
    var settleVelocity by frame.gesture.settleVelocityState
    var settleTarget by frame.gesture.settleTargetState
    val motion by frame.gesture.motionState
    // Hold the preview until the real selection catches up, or the tab under the finger
    // would blink back to the old one for the frame before navigation lands. A host may also
    // decline the tab a release asked for (a tab behind sign-in, say): then the selection
    // never arrives, so once the finger is gone and the host has had a beat to answer, the
    // preview ends and the selector returns to the selection the host actually holds.
    LaunchedEffect(selected, dragIndex, gestureDown) {
        if (dragIndex >= 0 && dragIndex == selected) {
            dragIndex = -1
            return@LaunchedEffect
        }
        if (gestureDown || dragIndex < 0) return@LaunchedEffect
        delay(SELECTION_GRACE_MILLIS)
        dragIndex = -1
        when {
            poseHandle != null -> { poseHandle.controller.cancel(selected); poseHandle.wake() }
            handle != null -> { handle.controller.cancel(selected); handle.wake() }
            !motionEnabled -> {
                motion?.cancel()
                settleTarget = restingAt
                offsetX = restingAt
                settleVelocity = 0f
            }
            else -> frame.gesture.settleTo(restingAt, settleVelocity, style.settle)
        }
    }
}

/** The bar's test and diagnostic semantics. */
@Composable
private fun Modifier.glassTabBarSemantics(frame: GlassTabBarFrame, look: GlassTabBarLook): Modifier {
    val focusRing = frame.inputs.focusRing
    val press = frame.press
    val handle = frame.handle
    val poseHandle = frame.poseHandle
    val transitAppearance = frame.transitAppearance
    val dragIndex by frame.gesture.dragIndexState
    val dragging by frame.gesture.draggingState
    val held = look.held
    val lift = look.lift
    val selectorWidthPx = look.selectorWidthPx
    val selectorX = look.selectorX
    return this.semantics {
        testTag = GlassTabBarSemantics.TAG
        this[GlassTabBarSemantics.SelectorX] = selectorX
        this[GlassTabBarSemantics.Held] = held
        this[GlassTabBarSemantics.Formation] = lift
        this[GlassTabBarSemantics.Transit] = transitAppearance
        this[GlassTabBarSemantics.HeldTravel] = poseHandle?.heldTravel ?: 0f
        this[GlassTabBarSemantics.BodyWidth] = poseHandle?.let { it.right - it.left }
            ?: handle?.body?.let { it.length + 2f * it.radius } ?: selectorWidthPx
        // The pose body's end asymmetry is its taper, not a radius difference;
        // it is reported through the same key so one test covers both paths.
        this[GlassTabBarSemantics.BodySkew] =
            poseHandle?.taper ?: handle?.body?.skew ?: 0f
        this[GlassTabBarSemantics.Protrusion] =
            poseHandle?.controller?.protrusion() ?: handle?.controller?.protrusion() ?: 0f
        this[GlassTabBarSemantics.Dragging] = dragging
        this[GlassTabBarSemantics.DragIndex] = dragIndex
        this[GlassTabBarSemantics.HoverIndex] = focusRing.hovered.intValue
        this[GlassTabBarSemantics.HoverScale] = focusRing.hoverScale
        if (handle != null) {
            this[GlassTabBarSemantics.NodeLeft] = handle.nodeLeft().toFloat()
            this[GlassTabBarSemantics.NodeTop] = -handle.overflowTop
            this[GlassTabBarSemantics.TouchLocalX] = press.localPosition.x
            this[GlassTabBarSemantics.TouchLocalY] = press.localPosition.y
            this[GlassTabBarSemantics.SelectorValid] = handle.controller.selectorValid
        }
        if (poseHandle != null) {
            this[GlassTabBarSemantics.NodeLeft] = poseHandle.nodeLeft().toFloat()
            this[GlassTabBarSemantics.NodeTop] = poseHandle.nodeTop().toFloat()
            this[GlassTabBarSemantics.TouchLocalX] = press.localPosition.x
            this[GlassTabBarSemantics.TouchLocalY] = press.localPosition.y
            this[GlassTabBarSemantics.SelectorValid] = !poseHandle.controller.solverFailed
        }
    }
}

/** Marks the tab under a hovering mouse or trackpad. */
@Composable
private fun Modifier.glassTabBarHover(frame: GlassTabBarFrame): Modifier {
    val itemCount = frame.inputs.itemCount
    val focusRing = frame.inputs.focusRing
    val rtl = frame.layout.rtl
    val geometry = frame.layout.geometry
    // #117 item 135: a hovering mouse or trackpad marks the tab under it. This node lies over the
    // items, so they never see the pointer themselves; it watches without consuming anything.
    return this.pointerInput(geometry, rtl, itemCount) {
        // A restarted handler (resize, direction, item count) starts with no hovered tab.
        try { awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val c = e.changes.firstOrNull() ?: continue
                if (c.type != androidx.compose.ui.input.pointer.PointerType.Mouse) continue
                focusRing.hovered.intValue =
                    if (e.type == androidx.compose.ui.input.pointer.PointerEventType.Exit || c.pressed ||
                        c.position.x !in 0f..size.width.toFloat() || c.position.y !in 0f..size.height.toFloat()) -1
                    else geometry.nearestIndex(c.position.x).let {
                        // Shared-width slots are a Row, which mirrors in RTL; fixed slots are placed by x.
                        if (rtl && !geometry.fixed) itemCount - 1 - it else it
                    }
            }
        } } finally { focusRing.hovered.intValue = -1 }
    }
}

/** The finger on the bar: a press marks a tab, a drag carries the lens, a lift commits once. */
@Composable
private fun Modifier.glassTabBarGesture(frame: GlassTabBarFrame, touch: GlassTabBarTouch, held: Boolean): Modifier {
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val geometry = frame.layout.geometry
    val flingVelocity = frame.layout.flingVelocity
    val handle = frame.handle
    val poseHandle = frame.poseHandle
    val anyHandle = frame.anyHandle
    var dragIndex by frame.gesture.dragIndexState
    var gestureDown by frame.gesture.gestureDownState
    var offsetX by frame.gesture.offsetXState
    var settleVelocity by frame.gesture.settleVelocityState
    var settleTarget by frame.gesture.settleTargetState
    val motion by frame.gesture.motionState
    var barDown by frame.gesture.barDownState
    var v2Held by frame.gesture.v2HeldState
    var dragging by frame.gesture.draggingState
    var liveVelocity by frame.gesture.liveVelocityState
    var tapRimPulseEpoch by frame.gesture.tapRimPulseEpochState
    // The gesture lives on an ancestor of both the lens and the items, not on a sibling
    // between them. Compose hit-tests overlapping siblings from the top down and stops at
    // the first that takes the touch, so a gesture node under the item buttons would never
    // see a finger at all. An ancestor is on every hit path, and it is offered the main
    // pass after its children have had theirs — exactly when a drag should be allowed to
    // take a gesture off a button.
    //
    // Touch-down is already a press: the lens forms and goes to the tab under the finger.
    // Nothing is *claimed* until the pointer crosses the horizontal slop, so a tap still
    // reaches the item beneath and stays a tap.
    // The gesture asks a style how it moves and never what it is made of. The theme's clarity changes the glass, in every frame where an app
    // animates it, and a new key would take the lens out of the finger's hold.
    val feel = remember(style) { style.copy(bar = GlassStyle.DarkChrome, pill = GlassStyle.DarkChrome, lens = GlassStyle.DarkChrome) }
    return this.pointerInput(geometry, motionEnabled, handle, poseHandle, feel, flingVelocity) {
        // Read here, outside the restricted gesture scope: whether this pointer-input job is still
        // alive when a gesture ends decides whether anything may be launched from its release.
        val gestureJob = currentCoroutineContext()[Job]
        awaitEachGesture {
            // The item under the finger consumes the down, so this must not
            // require an unconsumed one.
            val down = awaitFirstDown(requireUnconsumed = false)
            // A control's bubble is only carried by a finger that comes down on its own segment.
            if (frame.travel != null && geometry.nearestIndex(down.position.x) != touch.currentSelected.value) {
                glassTabBarMark(frame, down)
                return@awaitEachGesture
            }
            touch.begin(down.position)
            barDown = down.position
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)

            var lastIndex = geometry.nearestIndex(down.position.x)
            val downSelected = touch.currentSelected.value
            var committed = false
            var tapped = -1
            gestureDown = true
            try {
                motion?.cancel()
                dragIndex = lastIndex
                touch.pressAt(down.position.x, down.position.y)
                if (poseHandle != null) {
                    // Down is a press indication and a travel target. It is not the
                    // held material: that needs the hold threshold or a real drag.
                    val felt = touch.felt(down.position)
                    poseHandle.controller.pointerDown(
                        x = felt.x,
                        y = felt.y,
                        eventSeconds = down.uptimeMillis / 1000.0,
                        eligible = motionEnabled,
                    )
                    poseHandle.controller.retarget(lastIndex)
                    poseHandle.wake()
                } else if (handle != null) {
                    handle.controller.pointerDown(
                        x = down.position.x,
                        y = down.position.y,
                        eventSeconds = down.uptimeMillis / 1000.0,
                        eligible = motionEnabled,
                    )
                    handle.controller.retarget(lastIndex)
                    handle.wake()
                } else {
                    v2Held = true
                }
                if (anyHandle) {
                    // no capsule spring to aim; the controller owns the centre
                } else if (motionEnabled) {
                    // Carry whatever velocity the lens still has: a press during a release
                    // retargets the spring in place instead of snapping its velocity to zero.
                    frame.gesture.settleTo(geometry.centreOf(lastIndex), settleVelocity, style.arrive)
                } else {
                    settleTarget = geometry.centreOf(lastIndex)
                    offsetX = settleTarget
                    settleVelocity = 0f
                }

                if (!motionEnabled) {
                    // No lens to drag: the item's clickable owns the tap; this only waits for
                    // the finger to leave, however it leaves.
                    awaitHorizontalTouchSlopOrCancellation(down.id) { _, _ -> }
                    if (liftedWithoutDrag(down.id)) tapped = lastIndex
                    return@awaitEachGesture
                }
                val grabbed = if (poseHandle != null) {
                    awaitPoseTouchSlopOrCancellation(
                        down, (poseHandle.controller.spec.holdThresholdSeconds * 1000).toLong(),
                        onMove = { change ->
                            val felt = touch.felt(change.position)
                            poseHandle.controller.pointerMove(felt.x, felt.y, change.uptimeMillis / 1000.0)
                            poseHandle.wake()
                            touch.pressAt(change.position.x, change.position.y)
                        },
                    )
                } else {
                    awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                }
                if (grabbed == null) {
                    // Lifted without dragging (a tap: the item's clickable selects, once),
                    // or taken by another node / a vertical scroll (a cancel: nobody
                    // selects). Both end in releaseToSelection below.
                    if (liftedWithoutDrag(down.id)) tapped = lastIndex
                    return@awaitEachGesture
                }

                committed = glassTabBarDrag(frame, touch, down, grabbed, tracker, lastIndex, flingVelocity)
            } finally {
                // However the gesture ends — lift, cancel, or the node going away —
                // the finger is no longer on the glass.
                gestureDown = false
                if (committed) {
                    v2Held = false
                    dragging = false
                    liveVelocity = 0f
                    touch.releasePress()
                } else {
                    if (tapped >= 0 && tapped != downSelected && !held &&
                        !(poseHandle?.holdFormed ?: false) && (poseHandle?.controller?.holdLean ?: 0f) < 0.01f &&
                        style.touchLift && motionEnabled) {
                        tapRimPulseEpoch++
                    }
                    touch.releaseToSelection(active = gestureJob?.isActive == true, tapped = tapped)
                    // Over or under the bar ([GlassTabBarTouchRoom]) there is no item to be clicked.
                    if (tapped >= 0 && down.position.y !in 0f..size.height.toFloat()) frame.select.value(tapped)
                }
            }
        }
    }
}

/**
 * A finger on another segment of a control than the selected one marks it: its label dims ([ItemCell]), and then that of each segment the finger comes to.
 * The bubble feels nothing of it, and comes only with the selection, which changes when the finger lifts. iOS's segmented control does the same (iOS 27.3).
 *
 * As with a tab, a finger that lifts without having crossed the slop is the item's own click, and one that another node takes selects nothing. There is no lens
 * in it, so it is the same with less motion.
 */
private suspend fun AwaitPointerEventScope.glassTabBarMark(frame: GlassTabBarFrame, down: PointerInputChange) {
    val geometry = frame.layout.geometry
    val gesture = frame.gesture
    var index = geometry.nearestIndex(down.position.x)
    var chosen = -1
    var clicks = false
    gesture.markedState.intValue = index
    try {
        val grabbed = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
        if (grabbed == null) {
            if (liftedWithoutDrag(down.id)) {
                chosen = index
                // Over or under the control ([GlassTabBarTouchRoom]) there is no item to be clicked.
                clicks = down.position.y in 0f..size.height.toFloat()
            }
        } else {
            var handoff = false
            fun mark(x: Float) {
                index = geometry.nearestIndex(x)
                gesture.markedState.intValue = index
            }
            mark(grabbed.position.x)
            val completed = horizontalDrag(grabbed.id) { change ->
                if (change.id != grabbed.id) handoff = true
                else {
                    mark(change.position.x)
                    change.consume()
                }
            }
            // It chooses what it lifts from, however fast it was: nothing was thrown.
            chosen = decideDragEnd(completed, liftedWithoutDrag(grabbed.id), handoff, index, 0f, Float.POSITIVE_INFINITY, geometry) ?: -1
        }
    } finally {
        gesture.markedState.intValue = -1
    }
    if (chosen < 0) return
    gesture.chosenAt = (currentEvent.changes.firstOrNull { it.id == down.id } ?: down).uptimeMillis / 1000.0
    gesture.chosenState.intValue = chosen
    if (!clicks) frame.select.value(chosen)
}

/** The part of the gesture after the pointer has crossed the slop: true when a drag ended in a selection. */
private suspend fun AwaitPointerEventScope.glassTabBarDrag(
    frame: GlassTabBarFrame,
    touch: GlassTabBarTouch,
    down: PointerInputChange,
    grabbed: PointerInputChange,
    tracker: VelocityTracker,
    firstIndex: Int,
    flingVelocity: Float,
): Boolean {
    val style = frame.inputs.style
    val geometry = frame.layout.geometry
    val barPress = frame.barPress
    val handle = frame.handle
    val poseHandle = frame.poseHandle
    val anyHandle = frame.anyHandle
    val select by frame.select
    var dragIndex by frame.gesture.dragIndexState
    var offsetX by frame.gesture.offsetXState
    val motion by frame.gesture.motionState
    var dragging by frame.gesture.draggingState
    var liveVelocity by frame.gesture.liveVelocityState
    var lastIndex = firstIndex
    motion?.cancel()
    dragging = true
    handle?.controller?.beginDrag(down.position.x)
    handle?.wake()
    touch.felt(down.position).let { poseHandle?.controller?.beginDrag(it.x, it.y) }
    poseHandle?.wake()

    // The lens keeps whatever offset from the finger it had when the drag
    // began, capped at half its own width: grabbing the lens tracks
    // exactly, grabbing anywhere else brings it to the finger. Measured
    // from the DOWN, not from where slop was crossed — slop can be tens
    // of dp, and a drag that loses it cannot reach the outermost tab.
    val halfSelector = touch.selectorBox.value.width / 2f
    val grabOffset = (offsetX - down.position.x).coerceIn(-halfSelector, halfSelector)

    fun moveTo(x: Float, y: Float) {
        // Navigation intent, kept separate from the visible geometry:
        // the body may protrude, taper or rise while the tab a drag is
        // previewing stays inside the item sequence.
        val centre = when {
            // Intent is the finger, bounded only by the item sequence.
            // Section 5: never clamp it by the body's half width, and do
            // not make it follow a silhouette that is free to protrude,
            // taper or rise away from the tab being chosen.
            poseHandle != null && frame.travel == null ->
                x.coerceIn(geometry.firstCentre, geometry.lastCentre)
            // A control's bubble lands on the segment it is nearest to itself.
            poseHandle != null -> touch.felt(Offset(x, y)).let { poseHandle.controller.grabCentreFor(it.x, it.y) }
                .coerceIn(geometry.firstCentre, geometry.lastCentre)
            handle != null -> handle.controller.grabCentreFor(x)
            else -> (x + grabOffset).coerceIn(geometry.firstCentre, geometry.lastCentre)
        }
        if (!anyHandle) offsetX = centre
        touch.pressAt(x, y)
        val index = geometry.nearestIndex(centre)
        if (index != lastIndex) {
            lastIndex = index
            dragIndex = index
        }
    }

    tracker.addPosition(grabbed.uptimeMillis, grabbed.position)
    handle?.controller?.pointerMove(grabbed.position.x, grabbed.uptimeMillis / 1000.0)
    touch.felt(grabbed.position).let { poseHandle?.controller?.pointerMove(it.x, it.y, grabbed.uptimeMillis / 1000.0) }
    moveTo(grabbed.position.x, grabbed.position.y)

    // Only the pointer that crossed slop drives the lens. If Compose hands the
    // drag to another finger, that interaction is cancelled rather than followed
    // with a tracker full of positions from two fingers (the simpler policy).
    var handoff = false
    val onDrag: (PointerInputChange) -> Unit = move@ { change ->
        if (change.id != grabbed.id) {
            handoff = true
            return@move
        }
        tracker.addPosition(change.uptimeMillis, change.position)
        liveVelocity = tracker.calculateVelocity().x
        // The press now drags the lens (a hold alone does not): the bar keeps
        // only its drag share ([GlassInteraction.dragPressShare]).
        if (!barPress.dragging && abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
            barPress.dragging = true
        }
        handle?.controller?.pointerMove(change.position.x, change.uptimeMillis / 1000.0)
        handle?.wake()
        touch.felt(change.position).let { poseHandle?.controller?.pointerMove(it.x, it.y, change.uptimeMillis / 1000.0) }
        poseHandle?.wake()
        moveTo(change.position.x, change.position.y)
        change.consume()
    }
    val completed = if (poseHandle != null) drag(grabbed.id, onDrag)
        else horizontalDrag(grabbed.id, onDrag)

    // The terminal sample of the active pointer: its lift. It is part of the
    // gesture the tracker judges: without it a finger that stops, holds and then
    // lifts is released with the velocity it had before it stopped (the tracker
    // only assumes a stop between two samples 40 ms apart) and the lens flings
    // to the next tab from a standstill (Phase 2 audit trace 1).
    val terminal = currentEvent.changes.firstOrNull { it.id == grabbed.id }
    val terminalUp = terminal != null && !terminal.pressed
    if (terminalUp) tracker.addPosition(terminal!!.uptimeMillis, terminal.position)
    val released = tracker.calculateVelocity().x
    dragging = false
    liveVelocity = 0f

    val projected = decideDragEnd(completed, terminalUp, handoff, lastIndex, released, flingVelocity, geometry)
        ?: return false   // cancelled: no selection, the caller releases to the selection
    if (poseHandle != null) {
        // The lift is the gesture's last sample: integrate up to it and
        // install its position, or the travel between the last move and
        // the lift is lost to the release (2026-10-15 review).
        if (terminalUp) touch.felt(terminal!!.position).let { poseHandle.controller.pointerMove(it.x, it.y, terminal.uptimeMillis / 1000.0) }
        // Every pose coordinate and velocity is preserved; only the
        // equilibria move to the resting body, so translation and shape
        // recover together from the shape the body actually has.
        poseHandle.controller.pointerUp(projected)
        poseHandle.wake()
    } else if (handle != null) {
        // The body keeps its own centre velocity, which is not the
        // finger's whenever it is also changing size, and recovers its
        // shape under the release envelope.
        handle.controller.pointerUp(projected)
        handle.wake()
    } else {
        // Settle first, so the effect watching the selection sees a spring
        // already aimed at the right place and leaves its velocity alone.
        frame.gesture.settleTo(geometry.centreOf(projected), released, style.settle)
    }
    dragIndex = projected
    select(projected)
    return true
}

/** The capsule selector's outline, which the bar's bows out to meet; null when there is none to join. */
private fun glassTabBarFuse(frame: GlassTabBarFrame, look: GlassTabBarLook, barScale: Float): GlassFuse? {
    val style = frame.inputs.style
    val density = frame.layout.density
    val barWidthPx = frame.layout.barWidthPx
    val barHeightPx = frame.layout.barHeightPx
    val anyHandle = frame.anyHandle
    val lift = look.lift
    val selectorWidthPx = look.selectorWidthPx
    val selectorHeightPx = look.selectorHeightPx
    val gel = look.gel
    // The lens's outline, in the plate's own coordinates: the plate is laid out at the
    // grown size and centred, so the outer origin sits (1 - barScale) / 2 inside it.
    return if (!anyHandle && lift > 0.01f && style.lensFuse > 0.dp) {
        val lw = selectorWidthPx * (1f + gel)
        val lh = selectorHeightPx * (1f - gel)
        val cx = look.selectorLeft() + selectorWidthPx / 2f - barWidthPx * (1f - barScale) / 2f
        val cy = look.selectorTop() + selectorHeightPx / 2f - barHeightPx * (1f - barScale) / 2f
        with(density) {
            GlassFuse(
                bounds = DpRect(
                    left = (cx - lw / 2f).toDp(),
                    top = (cy - lh / 2f).toDp(),
                    right = (cx + lw / 2f).toDp(),
                    bottom = (cy + lh / 2f).toDp(),
                ),
                cornerRadius = (minOf(lw, lh) / 2f).toDp(),
                smoothing = style.lensFuse * lift,
            )
        }
    } else {
        null
    }
}

/** A neighbouring control the bar's material reaches for, and the same neck from the control's side. */
private fun glassTabBarAccessoryFuse(frame: GlassTabBarFrame, look: GlassTabBarLook, barScale: Float, barFuse: GlassFuse?): GlassFuse? {
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val trailingAccessory = frame.inputs.trailingAccessory
    val density = frame.layout.density
    val rtl = frame.layout.rtl
    val barWidthPx = frame.layout.barWidthPx
    val barHeightPx = frame.layout.barHeightPx
    val barDrawing = frame.barDrawing
    val poseHandle = frame.poseHandle
    val touchAmount = look.touchAmount
    // A neighbouring control the bar's material reaches for (iOS 26 Phone: the search
    // button). Anchored, so the bar's own press growth closes the gap, not the rect.
    return if (trailingAccessory != null && motionEnabled && barFuse == null) {
        with(density) {
            val sizePx = trailingAccessory.size.toPx()
            val gapPx = trailingAccessory.gap.toPx()
            val plateOffset = barWidthPx * (barScale - 1f) / 2f
            val left = (if (rtl) -gapPx - sizePx else barWidthPx + gapPx) + plateOffset
            val top = (barHeightPx - sizePx) / 2f + barHeightPx * (barScale - 1f) / 2f
            GlassFuse(
                bounds = DpRect(left.toDp(), top.toDp(), (left + sizePx).toDp(), (top + sizePx).toDp()),
                cornerRadius = (sizePx / 2f).toDp(),
                smoothing = if (trailingAccessory.yieldsToLens && poseHandle != null) {
                    if (style.bar.specular == 0f) {
                        // The light join does not yield to the lens: iOS keeps it open under the lens through the whole hold and
                        // the first 66 ms after the lift, and shows it parted by 116 ms (IMG_7048 41.7-44.6 s). Yielding here closed
                        // it while the lens was held and opened it for three frames as the lens went.
                        val pressMix = max(poseHandle.formation, touchAmount).coerceIn(0f, 1f)
                        // Light Calm (#239): at least this wide while pressed. Fitted on iOS's outline (IMG_7049 36.9-39.6 s, five
                        // frames, two circles joined by this smin): 18.4-19.0 px. It was 9.4 dp, fitted against a line drawn inside
                        // the glass; with the line outside, as on iOS, that read 71 px at the throat against iOS's 55.
                        trailingAccessory.fusion + (6.dp - trailingAccessory.fusion).coerceAtLeast(0.dp) * pressMix
                    } else {
                        val endEdge = if (rtl) barWidthPx - poseHandle.left else poseHandle.right
                        trailingAccessory.fusion * (1f - glassAccessoryYield(poseHandle.formation, endEdge, barWidthPx, barHeightPx))
                    }
                } else trailingAccessory.fusion,
                anchored = true,
            ).apply {
                // Where the accessory is drawn ([GlassTabBarAccessory.link]): its press growth
                // and pull move and reshape the rect the outline reaches for.
                follow = trailingAccessory.link
            }.also { fuse ->
                // The same neck from the accessory's side: where the bar's grown plate lies about the
                // accessory's centre, so the accessory can leave its own outline out of the join.
                val k = fuse.smoothing.toPx()
                val halfW = barWidthPx * barScale / 2f
                val halfH = barHeightPx * barScale / 2f
                if (k > 0.01f) {
                    trailingAccessory.link?.neck = listOf(
                        halfW - (left + sizePx / 2f), halfH - (top + sizePx / 2f), halfW, halfH, halfH, k,
                    )
                    trailingAccessory.link?.neckBar = barDrawing
                } else {
                    trailingAccessory.link?.neck = null
                    trailingAccessory.link?.neckBar = null
                }
            }
        }
    } else {
        trailingAccessory?.link?.neck = null
        null
    }
}

/** The bar's material for this composition: its touch lift and its rim's answer to a tap. */
private fun glassTabBarMaterial(frame: GlassTabBarFrame, look: GlassTabBarLook): GlassStyle {
    val style = frame.inputs.style
    val poseHandle = frame.poseHandle
    val held = look.held
    val lift = look.lift
    val touchAmount = look.touchAmount
    val barRimPulse = look.barRimPulse
    val barBaseStyle = if (style.heldLift != 0f) {
        style.bar.copy(tintLift = style.bar.tintLift + style.heldLift * max(lift, touchAmount))
    } else {
        style.bar
    }
    val rimPulseValue = barRimPulse.value
    return if (!held && !(poseHandle?.holdFormed ?: false) && (poseHandle?.controller?.holdLean ?: 0f) < 0.01f &&
        style.touchLift && style.bar.specular > 0f && abs(rimPulseValue) > 1e-3f) {
        val rimDelta = if (rimPulseValue > 0f) 0.15f * rimPulseValue * rimPulseValue * rimPulseValue else 0.75f * rimPulseValue
        barBaseStyle.copy(specular = (barBaseStyle.specular * (1f + rimDelta)).coerceAtLeast(0f))
    } else {
        barBaseStyle
    }
}

/** The bar itself: its plate and the ordinary row of items. */
@Composable
@NonRestartableComposable
private fun BoxScope.GlassTabBarPlate(frame: GlassTabBarFrame, look: GlassTabBarLook, barScale: Float, fuse: GlassFuse?) {
    val state = frame.inputs.state
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val materialize = frame.inputs.materialize
    val trailingAccessory = frame.inputs.trailingAccessory
    val barShape = frame.inputs.barShape
    val lensCarriesInk = frame.inputs.lensCarriesInk
    val barState = frame.inputs.barState
    val rtl = frame.layout.rtl
    val barPress = frame.barPress
    val barDrawing = frame.barDrawing
    val spec = frame.spec
    val anyHandle = frame.anyHandle
    val margin = (style.heldScale - 1f).coerceAtLeast(0f)
    val barStyle = glassTabBarMaterial(frame, look)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .glassBarGrowthRoom(style.heldScale)
            .then(if (!anyHandle) Modifier.liquidGlassSource(barState) else Modifier),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize(fraction = barScale / (1f + margin))
                // V3 records the bar's **material alone** as what the selector looks
                // through: no icon and no label is in that source, so no filtered copy of
                // the ordinary ink can survive underneath the selected ink
                // (V3-MODEL section 8.2).
                .then(if (anyHandle) Modifier.liquidGlassSource(barState) else Modifier)
                .liquidGlassCore(
                    state = state,
                    shape = barShape,
                    style = barStyle,
                    light = style.light,
                    // Whole-surface feedback is independent of selector travel.
                    interaction = if (motionEnabled) style.barInteraction else GlassInteraction.ReducedMotion,
                    pressSource = barPress,
                    materialize = materialize,
                    // The lens is proud of the bar, and on the reference the bar's own
                    // outline does not simply end under it: it bows out to meet it, one
                    // liquid silhouette with no crease (measured model, section 2d).
                    fuse = fuse,
                    refractContent = false,
                    through = null,
                    lensFormation = 0f,
                    body = null,
                    endpointComposite = false,
                    materialDrawing = barDrawing,
                    lent = { true },
                    topShade = glassBarTopShade(style),
                    contrastSide = glassBarContrastSide(style.bar),
                    touchGlow = look.tapGlow,
                    // Not the press's own point: a quick tap ends before the bar's delayed press begins.
                    touchGlowAt = frame.gesture.barDownState.value,
                    pressTranslateShare = if (spec?.response == GlassResponse.Calm) GlassCalmBarPressTranslate else 0f,
                ),
        )
        if (lensCarriesInk) GlassTabBarPlateItems(frame, look, barScale)
    }
}

/** Room round the bar for the size it grows to while held ([GlassTabBarStyle.heldScale]), without taking any in layout. */
private fun Modifier.glassBarGrowthRoom(heldScale: Float): Modifier = layout { measurable, constraints ->
    val grown = 1f + (heldScale - 1f).coerceAtLeast(0f)
    val w = constraints.maxWidth
    val h = constraints.maxHeight
    val gw = (w * grown).roundToInt()
    val gh = (h * grown).roundToInt()
    val placeable = measurable.measure(Constraints.fixed(gw, gh))
    layout(w, h) { placeable.place((w - gw) / 2, (h - gh) / 2) }
}

/** The bar's own row of tabs, in a box with [glassBarGrowthRoom]. */
@Composable
@NonRestartableComposable
private fun BoxScope.GlassTabBarPlateItems(frame: GlassTabBarFrame, look: GlassTabBarLook, barScale: Float) {
    val itemCount = frame.inputs.itemCount
    val style = frame.inputs.style
    val item = frame.inputs.item
    val lensCarriesInk = frame.inputs.lensCarriesInk
    val geometry = frame.layout.geometry
    val selected = frame.layout.selected
    val activeIndex = frame.activeIndex
    val barDrawing = frame.barDrawing
    val anyHandle = frame.anyHandle
    val itemInk = frame.itemInk
    val transitAppearance = frame.transitAppearance
    val select by frame.select
    val lift = look.lift
    val itemShare = look.itemShare
    val margin = (style.heldScale - 1f).coerceAtLeast(0f)
    Box(
        modifier = Modifier
            .align(Alignment.Center)
            .fillMaxSize(fraction = 1f / (1f + margin))
            .graphicsLayer {
                scaleX = barScale
                scaleY = barScale
            }
            .glassMaterialForeground(barDrawing, share = itemShare),
    ) {
        ItemRow(
            count = itemCount,
            inset = style.contentPadding,
            geometry = geometry,
            selectedFor = { index -> !lensCarriesInk && index == activeIndex },
            onClick = { index -> select(index) },
            semanticSelected = selected,
            item = item,
            emphasisIndex = activeIndex,
            emphasis = frame.inkScale(lift,transitAppearance),
            onMeasured = if (anyHandle) { index, width -> itemInk.widths[index] = width } else null,
            marked = frame.gesture.markedState.intValue,
            // Without a lens to carry its own copy, the selected tab is drawn here, on the pill.
            inkOf = { index -> if (!lensCarriesInk && index == activeIndex) frame.inputs.selectionInk else frame.inputs.ink },
        )
    }
}

/** [style], and what stands in for it where the shaders do not draw it. */
@Composable
private fun glassTabBarSelectorStyle(frame: GlassTabBarFrame, style: GlassStyle): GlassStyle =
    glassSelectorStandIn(style, frame.inputs.style.bar, LocalGlassDefaults.current.dark, shaders = frame.inputs.lensCarriesInk)

/** Sizes the selector's stable node and tells the handle about it. */
@Composable
private fun glassSelectorNodeSize(frame: GlassTabBarFrame): GlassBubbleNode {
    val style = frame.inputs.style
    val density = frame.layout.density
    val barWidthPx = frame.layout.barWidthPx
    val barHeightPx = frame.layout.barHeightPx
    val press = frame.press
    val poseHandle = frame.poseHandle
    val selectorBar = frame.selectorBar
    if (poseHandle != null) return glassBubbleNode(density, poseHandle, selectorBar!!, press, margin = style.lensOverflow,
        // A control may be narrower than its held bubble.
        room = if (frame.travel != null) Float.POSITIVE_INFINITY else barWidthPx)
    // The older body: as wide as its own controller lets it grow, and no higher than the style says.
    val handle = frame.handle!!
    val overflowPx = with(density) { style.lensOverflow.toPx() }
    val overflowTopPx = overflowPx.roundToInt()
    val widest = remember(selectorBar, frame.spec, barWidthPx) { handle.controller.maxBodyWidth() }
    val envelopePx = min(barWidthPx, widest.coerceAtLeast(2f * (selectorBar?.baseHalfWidth ?: 0f)) + 4f * overflowPx + 8f)
    val nodeHeightPx = (barHeightPx + 2f * overflowPx).roundToInt().toFloat()
    handle.envelopeWidth = envelopePx
    handle.nodeHeight = nodeHeightPx
    handle.overflowTop = overflowTopPx.toFloat()
    handle.barWidth = barWidthPx
    handle.pressSource = press
    return with(density) { GlassBubbleNode(overflowTopPx, envelopePx, envelopePx.toDp(), nodeHeightPx, nodeHeightPx.toDp()) }
}

/** The drawn body follows the bar's pressed content. */
@Composable
@NonRestartableComposable
private fun GlassTabBarBodyFollowsPress(frame: GlassTabBarFrame, look: GlassTabBarLook) {
    val itemCount = frame.inputs.itemCount
    val style = frame.inputs.style
    val trailingAccessory = frame.inputs.trailingAccessory
    val rtl = frame.layout.rtl
    val barHeightPx = frame.layout.barHeightPx
    val geometry = frame.layout.geometry
    val barDrawing = frame.barDrawing
    val itemShare = look.itemShare
    // The drawn body follows the bar's pressed content, as its tab does (barShift);
    // republish when the bar's press moves while the pose loop may be asleep.
    val poseHandle = frame.poseHandle ?: return
    val barFrame = barDrawing
    val firstCentre = geometry.centreOf(0)
    val lastCentre = geometry.centreOf(itemCount - 1)
    val wallSpan = (0.15f * barHeightPx).coerceAtLeast(1e-3f)
    val pressShift: ((Float) -> Float)? = barFrame?.let { state ->
        { x: Float ->
            val k = itemShare?.invoke() ?: 1f
            val d = state.drawing
            val total = d.contentPoint(x, barHeightPx / 2f).x - x
            val trans = d.contentPull.translationX
            // Past either end tab the bar's press translation hands over to the lens's end wall (#237),
            // so the wall-stopped lens stays where the wall put it while the bar's label clears its rim;
            // on the accessory side keep 45% so the right lens rim reaches iOS's x=954-955 on 12.45 s.
            val pastWall = maxOf(firstCentre - x, x - lastCentre, 0f)
            val onAccSide = trailingAccessory != null && style.bar.specular > 0f && (if (rtl) x < firstCentre else x > lastCentre)
            val keepTrans = (1f - pastWall / wallSpan).coerceIn(if (onAccSide) 0.25f else 0f, 1f)
            (total - trans * (1f - keepTrans)) * k
        }
    }
    poseHandle.barShift = pressShift
    LaunchedEffect(poseHandle, barFrame) {
        if (barFrame != null) snapshotFlow { barFrame.drawing }.collect { poseHandle.publish() }
    }
}

/** The deforming selector: a stable node the body moves inside, over the bar. */
@Composable
@NonRestartableComposable
private fun BoxScope.GlassTabBarBodySelector(frame: GlassTabBarFrame, look: GlassTabBarLook, accessoryFuse: GlassFuse?) {
    val reachesAccessory = frame.inputs.reachesAccessory
    val accessoryLink = frame.inputs.accessoryLink
    val glassRegion = frame.inputs.glassRegion
    val node = glassSelectorNodeSize(frame)
    GlassTabBarBodyFollowsPress(frame, look)
    // #107 continuity: read poseHandle/animation state directly inside poseSelector so when it is hosted
    // in its own GlassPortal (aboveLink), Compose invalidates the selector portal in the SAME frame N as
    // the bar portal instead of waiting for barPortal to push a new content lambda on frame N+1.
    val poseSelector: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {
        if (frame.bubble != null) GlassTabBarBubble(frame, look, node, frame.bubble, accessoryFuse)
        else GlassTabBarLens(frame, look, node, accessoryFuse)
    }
    // #107: keep the tab bar under its yielding accessory so the accessory glass and icon stay intact,
    // and lift only the selector lens into a portal drawn immediately above the accessory.
    if (reachesAccessory && glassRegion != null) {
        GlassPortal(Modifier.fillMaxSize(), aboveLink = accessoryLink) {
            Box(Modifier.fillMaxSize()) { poseSelector() }
        }
    } else {
        poseSelector()
    }
}

/** The bubble on this bar: what it looks through, and the selected row of tabs as the ink inside it. */
@Composable
@NonRestartableComposable
private fun BoxScope.GlassTabBarBubble(frame: GlassTabBarFrame, look: GlassTabBarLook, node: GlassBubbleNode, material: GlassBubbleMaterial,
                                       accessoryFuse: GlassFuse?) {
    val style = frame.inputs.style
    val barState = frame.inputs.barState
    val accessoryLink = frame.inputs.accessoryLink
    val lensThrough = frame.inputs.lensThrough
    val lensThroughLayer = frame.inputs.lensThroughLayer
    val glassRegion = frame.inputs.glassRegion
    val barDrawing = frame.barDrawing
    val dragIndex by frame.gesture.dragIndexState
    val activeIndex = if (dragIndex >= 0) dragIndex else frame.layout.selected
    val view = GlassBubbleView(
        page = frame.inputs.state,
        through = lensThrough ?: barState,
        throughDrawing = barDrawing,
        // The bar with the accessory's own glass beside it, for a lens that reaches over both.
        record = if (lensThrough != null && lensThroughLayer != null && accessoryLink != null) {
            {
                recordLensThrough(lensThrough, lensThroughLayer, barState, barDrawing, accessoryLink,
                    glassRegion?.root, darkenAccessory = style.lens.tintLift < 0f)
            }
        } else null,
        surface = style.bar,
        height = style.height,
        neck = { formation, left, top -> glassLensAccessoryFuse(frame, accessoryFuse, formation, left, top) },
    )
    GlassBubble(frame.poseHandle!!, node, view, material, frame.press, motionEnabled = frame.inputs.motionEnabled,
        inkGrows = frame.travel == null, materialize = frame.inputs.materialize, refracts = frame.inputs.lensCarriesInk) { ink ->
        GlassTabBarLensInk(frame, look, node, ink.left, ink.top, 1f + (style.heldScale - 1f) * ink.formation, activeIndex, ink.zoom,
            frame.inkScale(ink.formation, ink.transit))
    }
}

/** The lens of the presets of before the bubble: the body's material, looking through the bar, with the selected ink inside it. */
@Composable
@NonRestartableComposable
private fun BoxScope.GlassTabBarLens(frame: GlassTabBarFrame, look: GlassTabBarLook, node: GlassBubbleNode, accessoryFuse: GlassFuse?) {
    val state = frame.inputs.state
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val materialize = frame.inputs.materialize
    val selectorShape = frame.inputs.selectorShape
    val lensCarriesInk = frame.inputs.lensCarriesInk
    val barState = frame.inputs.barState
    val accessoryLink = frame.inputs.accessoryLink
    val lensThrough = frame.inputs.lensThrough
    val lensThroughLayer = frame.inputs.lensThroughLayer
    val glassRegion = frame.inputs.glassRegion
    val density = frame.layout.density
    val selected = frame.layout.selected
    val press = frame.press
    val barDrawing = frame.barDrawing
    val spec = frame.spec
    val handle = frame.handle
    val poseHandle = frame.poseHandle
    val dragIndex by frame.gesture.dragIndexState
    val settleVelocity by frame.gesture.settleVelocityState
    val dragging by frame.gesture.draggingState
    val liveVelocity by frame.gesture.liveVelocityState
    val v2LiftState = look.v2LiftState
    val overflowTopPx = node.overflowTopPx
    val envelopeDp = node.envelopeDp
    val nodeHeightDp = node.nodeHeightDp
    val selLift = poseHandle?.formation ?: handle?.formation ?: v2LiftState.value
    val selTransit = poseHandle?.transitAppearance ?: 0f
    val selHeldTravel = poseHandle?.heldTravel ?: 0f
    val selFringeSpeed = (abs(if (dragging) liveVelocity else settleVelocity) /
        with(density) { GlassSelectorFringeSpeed.toPx() }).coerceIn(0f, 1f)
    val selTravel = if (poseHandle != null) selHeldTravel else max(selHeldTravel, selFringeSpeed)
    val selStyle = glassSelectorMaterial(style, selLift, selTransit, selTravel,
        heldLensTravel = selHeldTravel, formedTap = poseHandle?.tapFormed ?: false,
        formedHold = poseHandle?.holdFormed ?: false, holdReleasing = poseHandle?.holdReleasing ?: false,
        holdLook = poseHandle?.holdLook ?: selLift, holdRim = poseHandle?.holdRim ?: selLift,
        holdFringe = poseHandle?.holdFringe ?: 0f)
        .let { it.copy(blurRadius = glassPillBlur(it.blurRadius, poseHandle?.pillRoom ?: 1f)) }
    val selBarScale = 1f + (style.heldScale - 1f) * selLift
    // The older body with the Calm response: the ink takes the lens's zoom as in [GlassBubble].
    val selInkZoom = if (spec?.response == GlassResponse.Calm && selStyle.profile == GlassProfile.Held) {
        (selStyle.heldMagnification * selStyle.heldLens).coerceIn(0f, 0.6f)
    } else 0f
    val selGlassStyle = glassTabBarSelectorStyle(frame, if (selInkZoom > 0f) selStyle.copy(heldMagnification = 0f) else selStyle)
    val selActiveIndex = if (dragIndex >= 0) dragIndex else selected
    val selNodeLeftPx = handle?.nodeLeft() ?: poseHandle!!.nodeLeft()
    val selNodeTopPx = poseHandle?.nodeTop() ?: -overflowTopPx
    val motion = rememberGlassLensMotion(selNodeLeftPx)
    val selLensAccessoryFuse = glassLensAccessoryFuse(frame, accessoryFuse, selLift, selNodeLeftPx, selNodeTopPx)
    Box(
        modifier = Modifier
            .align(AbsoluteAlignment.TopLeft)
            .absoluteOffset { IntOffset(selNodeLeftPx, selNodeTopPx) }
            // Unbounded, or the node is measured at the bar's height ([GlassBubble]).
            .wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)
            .size(width = envelopeDp, height = nodeHeightDp)
            .then(if (lensThrough != null && lensThroughLayer != null && accessoryLink != null) {
                Modifier.drawBehind {
                    recordLensThrough(lensThrough, lensThroughLayer, barState, barDrawing, accessoryLink,
                        glassRegion?.root, darkenAccessory = style.lens.tintLift < 0f)
                }
            } else Modifier)
            .liquidGlassCore(
                state = state,
                shape = selectorShape,
                style = selGlassStyle,
                light = style.light,
                interaction = if (motionEnabled) {
                    style.lensInteraction
                } else {
                    GlassInteraction.ReducedMotion
                },
                materialize = materialize,
                pressSource = press,
                refractContent = lensCarriesInk,
                through = lensThrough ?: barState,
                // The bar keeps its own outline. The node's declared envelope
                // accommodates held growth and Calm's rounded moving taps.
                fuse = selLensAccessoryFuse,
                lensFormation = glassSelectorFormation(style, selLift, selTransit, selTravel),
                inkFoldCorners = glassSelectorInkFold(style, selTransit, poseHandle?.holdFormed ?: false, poseHandle?.flickLanding ?: false),
                body = handle?.body?.movedInto(selNodeLeftPx.toFloat(), overflowTopPx.toFloat()),
                poseBody = poseHandle?.render,
                motion = motion,
                endpointComposite = lensCarriesInk,
                packedEndpoint = supportsGlassEndpointInputs && spec?.response == GlassResponse.Calm,
                tintWithinThrough = if (spec?.response == GlassResponse.Calm) barDrawing else null,
                shadowRing = if (style.lens == CalmLightLens) glassBubbleShadow(style.height) else null,
                contrastSide = glassBarContrastSide(style.bar),
                // The page-driven lift belongs to a lens a hold formed (#72): a tap's transit, which forms the
                // selector part way, keeps the tone it had before the lift.
                broadContentLift = if (style.lens.rawShare > 0.001f && style.lens.rawBlur >= 40.dp) {
                    poseHandle?.holdLean ?: 1f
                } else 0f,
            ),
    ) {
        if (lensCarriesInk) {
            GlassTabBarLensInk(frame, look, node, selNodeLeftPx, selNodeTopPx, selBarScale, selActiveIndex, selInkZoom,
                glassTransitInkScale(style, selLift, selTransit))
        }
    }
}

/** The held lens's own neck to the accessory. */
private fun glassLensAccessoryFuse(
    frame: GlassTabBarFrame,
    accessoryFuse: GlassFuse?,
    selLift: Float,
    selNodeLeftPx: Int,
    selNodeTopPx: Int,
): GlassFuse? {
    val motionEnabled = frame.inputs.motionEnabled
    val trailingAccessory = frame.inputs.trailingAccessory
    val reachesAccessory = frame.inputs.reachesAccessory
    val density = frame.layout.density
    val rtl = frame.layout.rtl
    val barWidthPx = frame.layout.barWidthPx
    val barHeightPx = frame.layout.barHeightPx
    val poseHandle = frame.poseHandle
    // [GlassTabBarAccessory.lensFusion]: a held lens at the accessory's end takes the neck
    // the bar gives up, in the lens node's own frame. When lensFusion is 0 on a linked accessory
    // that stays fused to the bar (#235), pass a negative-smoothing reference fuse while the lens
    // is raised so the material shader keeps its red/green rim copy off the fused waist without
    // altering the lens outline or resting frames.
    return if (trailingAccessory != null && motionEnabled && poseHandle != null &&
        trailingAccessory.lensFusion > 0.dp) {
        // A formed (held) lens only: the neck bridges just the last few px, so it shows only
        // once the lens has reached the end; a tap's partial formation never draws it.
        val f = ((selLift - 0.5f) / 0.5f).coerceIn(0f, 1f)
        val taken = f * f * (3f - 2f * f)
        if (taken <= 0.01f) null else with(density) {
            val sizePx = trailingAccessory.size.toPx()
            val gapPx = trailingAccessory.gap.toPx()
            val left = (if (rtl) -gapPx - sizePx else barWidthPx + gapPx) - selNodeLeftPx
            val top = (barHeightPx - sizePx) / 2f - selNodeTopPx
            GlassFuse(
                bounds = DpRect(left.toDp(), top.toDp(), (left + sizePx).toDp(), (top + sizePx).toDp()),
                cornerRadius = (sizePx / 2f).toDp(),
                smoothing = trailingAccessory.lensFusion * taken,
                anchored = true,
            ).apply { follow = trailingAccessory.link }
        }
    } else if (reachesAccessory && motionEnabled && poseHandle != null && accessoryFuse != null && selLift > 0.01f) {
        with(density) {
            val sizePx = trailingAccessory!!.size.toPx()
            val gapPx = trailingAccessory.gap.toPx()
            val left = (if (rtl) -gapPx - sizePx else barWidthPx + gapPx) - selNodeLeftPx
            val top = (barHeightPx - sizePx) / 2f - selNodeTopPx
            GlassFuse(
                bounds = DpRect(left.toDp(), top.toDp(), (left + sizePx).toDp(), (top + sizePx).toDp()),
                cornerRadius = (sizePx / 2f).toDp(),
                smoothing = -(accessoryFuse.smoothing.coerceAtLeast(1.dp)),
                anchored = true,
            ).apply { follow = trailingAccessory.link }
        }
    } else null
}

/** The selected row, at the bar's own size and origin whatever the lens does. */
@Composable
@NonRestartableComposable
private fun GlassTabBarLensInk(
    frame: GlassTabBarFrame,
    look: GlassTabBarLook,
    node: GlassBubbleNode,
    selNodeLeftPx: Int,
    selNodeTopPx: Int,
    selBarScale: Float,
    selActiveIndex: Int,
    selInkZoom: Float,
    emphasis: Float,
) {
    val itemCount = frame.inputs.itemCount
    val style = frame.inputs.style
    val item = frame.inputs.item
    val barWidthPx = frame.layout.barWidthPx
    val barHeightPx = frame.layout.barHeightPx
    val geometry = frame.layout.geometry
    val barDrawing = frame.barDrawing
    val usePose = frame.usePose
    val inkLiftState = look.inkLiftState
    val itemShare = look.itemShare
    val envelopePx = node.envelopePx
    val nodeHeightPx = node.nodeHeightPx
    // The selected variant of the same one layout, at the bar's own size and
    // origin and at native resolution. It is the C1 ink of the endpoint
    // compositor; nothing here is scaled by the body's deformation.
    Box(
        // Measured at the **bar's** size whatever the node's constraints are,
        // and placed at the bar's origin: the selected row is one layout of
        // the same items at the same coordinates as the ordinary row, and the
        // node only decides how much of it the aperture can show.
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints.fixed(
                        barWidthPx.roundToInt(),
                        barHeightPx.roundToInt(),
                    ),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    // The same rounded origin the node and the body use, and
                    // at scale 1: native ink never borrows the material's
                    // render scale.
                    placeable.place(-selNodeLeftPx, -selNodeTopPx)
                }
            }
            .graphicsLayer {
                // This layer has the selector node's size, but both ink
                // endpoints scale about the BAR centre. A default .5 pivot
                // shifted the selected source by (scale-1)*(barCentre-nodeCentre).
                transformOrigin = TransformOrigin(
                    (barWidthPx / 2f - selNodeLeftPx) / envelopePx,
                    (barHeightPx / 2f - selNodeTopPx) / nodeHeightPx,
                )
                scaleX = selBarScale
                scaleY = selBarScale
            }
            // In the bar-sized child's own frame (the layout above measures
            // everything after it at the bar's size), so the press pivots on
            // the bar centre: passing the node origin moved the held ink about
            // 17 px left and 10 up of the bar's own icons (video2, 1.8 s).
            .glassMaterialForeground(barDrawing, share = itemShare)
            .glassInkLift(inkLiftState.value),
    ) {
        ItemRow(
            count = itemCount,
            inset = style.contentPadding,
            geometry = geometry,
            selectedFor = { index -> !usePose || style.lensInkAll || index == selActiveIndex },
            onClick = null,
            item = item,
            emphasisIndex = selActiveIndex,
            emphasis = emphasis,
            allScale = 1f / (1f - selInkZoom),
            inkOf = { frame.inputs.selectionInk },
        )
    }
}

/**
 * How much of the way the ink in the selector is from the pill's to the bar's at [lift]: around the middle of it, where the pill's
 * fill gives way to the lens, and in a third of it, for black that becomes white is grey on grey in between. Authored.
 */
internal fun glassInkRaiseShare(lift: Float): Float = ((lift - .35f) / .3f).coerceIn(0f, 1f)

/** The capsule selector. */
@Composable
@NonRestartableComposable
private fun BoxScope.GlassTabBarCapsuleSelector(frame: GlassTabBarFrame, look: GlassTabBarLook, barScale: Float) {
    val state = frame.inputs.state
    val itemCount = frame.inputs.itemCount
    val style = frame.inputs.style
    val motionEnabled = frame.inputs.motionEnabled
    val item = frame.inputs.item
    val selectorShape = frame.inputs.selectorShape
    val lensCarriesInk = frame.inputs.lensCarriesInk
    val barState = frame.inputs.barState
    val density = frame.layout.density
    val barWidthPx = frame.layout.barWidthPx
    val barHeightPx = frame.layout.barHeightPx
    val geometry = frame.layout.geometry
    val activeIndex = frame.activeIndex
    val press = frame.press
    val barDrawing = frame.barDrawing
    val usePose = frame.usePose
    val poseHandle = frame.poseHandle
    val transitAppearance = frame.transitAppearance
    val settleVelocity by frame.gesture.settleVelocityState
    val dragging by frame.gesture.draggingState
    val liveVelocity by frame.gesture.liveVelocityState
    val lift = look.lift
    val itemShare = look.itemShare
    val selectorWidth = look.selectorWidth
    val selectorHeight = look.selectorHeight
    val gel = look.gel
    // The rim split follows how fast the lens moves (#73/#94): iOS's fringe energy rises 5-30x from a
    // still lens to one at 400-1500 px/s (3x). heldTravel is filtered for the strain and stayed under
    // 0.04 through IMG_6756's drag, so the lens's own speed, over 400 dp/s, drives it as well.
    val fringeSpeed = (abs(if (dragging) liveVelocity else settleVelocity) /
        with(density) { GlassSelectorFringeSpeed.toPx() }).coerceIn(0f, 1f)
    val selectorStyle = glassTabBarSelectorStyle(frame, glassSelectorMaterial(style, lift, transitAppearance, max(poseHandle?.heldTravel ?: 0f, fringeSpeed),
        heldLensTravel = poseHandle?.heldTravel ?: 0f, formedTap = poseHandle?.tapFormed ?: false,
        formedHold = poseHandle?.holdFormed ?: false, holdReleasing = poseHandle?.holdReleasing ?: false,
        holdLook = poseHandle?.holdLook ?: lift, holdRim = poseHandle?.holdRim ?: lift,
        holdFringe = poseHandle?.holdFringe ?: 0f))

    // The selector. Positioned explicitly with unbounded constraints: it is taller than
    // the bar while held, and both `size` (coerced to the parent) and `requiredSize`
    // (centred within it) would place it wrongly.
    Box(
        modifier = Modifier
            .align(AbsoluteAlignment.TopLeft)
            .absoluteOffset { IntOffset(look.selectorLeft().roundToInt(), look.selectorTop().roundToInt()) }
            .wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true),
    ) {
        Box(
            modifier = Modifier
                .size(width = selectorWidth, height = selectorHeight)
                .graphicsLayer {
                    // Volume-preserving: what it gains along the travel it loses across.
                    scaleX = 1f + gel
                    scaleY = 1f - gel
                }
                .liquidGlass(
                    state = state,
                    shape = selectorShape,
                    style = selectorStyle,
                    light = style.light,
                    interaction = if (motionEnabled) style.lensInteraction else GlassInteraction.ReducedMotion,
                    pressSource = press,
                    refractContent = lensCarriesInk,
                    through = barState,
                    contrastSide = glassBarContrastSide(style.bar),
                ),
        ) {
            if (lensCarriesInk) {
                // The same row again, selected, laid out at the bar's size and pinned to
                // the bar's origin so it does not move with the lens. The lens shows
                // whatever part of it it happens to be over, refracted.
                Box(
                    modifier = Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            Constraints.fixed(barWidthPx.roundToInt(), barHeightPx.roundToInt()),
                        )
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(-look.selectorLeft().roundToInt(), -look.selectorTop().roundToInt())
                        }
                    },
                ) {
                    // Grown with the bar, about the bar's centre, and the tab under the
                    // lens grown again about its own centre, exactly as the copy on the
                    // bar is, so the two copies stay on top of each other.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = barScale
                                scaleY = barScale
                            }
                            .glassMaterialForeground(barDrawing, share = itemShare),
                    ) {
                        ItemRow(
                            count = itemCount,
                            inset = style.contentPadding,
                            geometry = geometry,
                            selectedFor = { index -> !usePose || style.lensInkAll || index == activeIndex },
                            onClick = null,
                            item = item,
                            emphasisIndex = activeIndex,
                            emphasis = glassTransitInkScale(style,lift,transitAppearance),
                            inkOf = { frame.inputs.selectionInk },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(
    count: Int,
    inset: Dp,
    selectedFor: (Int) -> Boolean,
    onClick: ((Int) -> Unit)?,
    item: @Composable (index: Int, selected: Boolean) -> Unit,
    /** The tab under the lens, grown by [emphasis] about its own centre; the rest stay at 1. */
    emphasisIndex: Int = -1,
    emphasis: Float = 1f,
    /**
     * Reports each item's measured icon-and-label width, so the V3 body can make room for the
     * content it is over from layout rather than from a guess. Each item's content is centred on
     * its slot's centre, so a width plus that centre is the whole bound.
     */
    onMeasured: ((index: Int, width: Float) -> Unit)? = null,
    /** The tab the host has selected, for accessibility; only the interactive row reports it. */
    semanticSelected: Int = -1,
    /** The bar's item layout, in px; with fixed slots the items sit at its centres. */
    geometry: GlassTabBarGeometry? = null,
    /** Every item grown by this about its own centre, on top of [emphasis]: the lens's ink zoom, taken per tab. */
    allScale: Float = 1f,
    /** The item a finger is on without having moved the selection there: a segmented control dims it. */
    marked: Int = -1,
    /** The glass the ink of each tab lies on: the bar, or its selection. */
    inkOf: (Int) -> GlassMorphHandle? = { null },
) {
    // The interactive row is the one accessibility sees: a group of tabs. Every other copy
    // (the lens's refracted row, the V3 selected ink) is decoration and is hidden, or a
    // screen reader would read each label two or three times.
    // A mirrored RTL bar (#161) orders its tabs with traversal indices; the group keeps those indices to its own tabs.
    val mirrorCount = LocalGlassTabMirrorCount.current
    val group = Modifier
        .fillMaxSize()
        .then(if (onClick != null) Modifier.selectableGroup() else Modifier.clearAndSetSemantics {})
        .then(if (onClick != null && mirrorCount > 0) Modifier.semantics { isTraversalGroup = true } else Modifier)
    val fixed = geometry?.takeIf { it.fixed }
    if (fixed != null) {
        // Fixed slots (GlassTabBarStyle.slotWidth): each item centred on its slot centre, its
        // target half the gap to the nearer neighbour, so a closed-up end never overlaps the next.
        Layout(
            modifier = group,
            content = { repeat(count) { index -> ItemCell(index, Modifier.inkOn(inkOf(index)), true, selectedFor, onClick, item, emphasisIndex, emphasis, onMeasured, semanticSelected, allScale, index == marked) } },
        ) { measurables, constraints ->
            val h = constraints.maxHeight
            val placeables = measurables.mapIndexed { index, m ->
                val w = (fixed.itemHalfWidth(index) * 2f).roundToInt().coerceAtLeast(0)
                m.measure(Constraints.fixed(w, h))
            }
            layout(constraints.maxWidth, h) {
                placeables.forEachIndexed { index, p -> p.place((fixed.centreOf(index) - p.width / 2f).roundToInt(), 0) }
            }
        }
        return
    }
    Row(
        modifier = group.padding(horizontal = inset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        repeat(count) { index ->
            // Keyed by the app's own tab, so a mirrored bar (#161) whose item count changes keeps each tab's state
            // and focus with that tab, not with the slot it was drawn in.
            androidx.compose.runtime.key(if (mirrorCount > 0) mirrorCount - 1 - index else index) {
                ItemCell(index, Modifier.inkOn(inkOf(index)).weight(1f), false, selectedFor, onClick, item, emphasisIndex, emphasis, onMeasured, semanticSelected, allScale, index == marked)
            }
        }
    }
}

private fun Modifier.inkOn(glass: GlassMorphHandle?): Modifier =
    if (glass != null) modifierLocalProvider(ModifierLocalGlassMorph) { glass } else this

@Composable
private fun ItemCell(
    index: Int,
    sizing: Modifier,
    unboundedWidth: Boolean,
    selectedFor: (Int) -> Boolean,
    onClick: ((Int) -> Unit)?,
    item: @Composable (index: Int, selected: Boolean) -> Unit,
    emphasisIndex: Int,
    emphasis: Float,
    onMeasured: ((index: Int, width: Float) -> Unit)?,
    semanticSelected: Int,
    allScale: Float = 1f,
    marked: Boolean = false,
) {
    // Search mode (#112) collapsing the bar: see LocalGlassTabBarCollapsed.
    val collapsed = if (onClick != null) LocalGlassTabBarCollapsed.current else null
    Box(
        modifier = sizing
            .fillMaxHeight()
            .then(if (collapsed != null && index != semanticSelected) Modifier.clearAndSetSemantics {} else Modifier)
            .then(
                if (onClick != null) {
                    val interactions = remember { MutableInteractionSource() }
                    // A keyboard user has to see which tab has focus (#117). The lens is the
                    // touch indication, so nothing else is drawn for a press.
                    val focused by interactions.collectIsFocusedAsState()
                    // Only for keyboard navigation: a pointer that focuses a tab shows the lens.
                    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
                    val ring = LocalGlassFocusRing.current
                    var cell by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                    val showRing = focused && keyboard && ring?.pointerSinceKey != true
                    androidx.compose.runtime.SideEffect {
                        val target = ring?.target ?: return@SideEffect
                        val at = cell
                        if (showRing && at != null) target.value = GlassFocusRingTarget(index, at)
                        else if (target.value?.index == index) target.value = null
                    }
                    // A focused tab removed from the bar (a smaller itemCount) takes its ring with it.
                    androidx.compose.runtime.DisposableEffect(ring) {
                        onDispose { if (ring?.target?.value?.index == index) ring.target.value = null }
                    }
                    // A mirrored RTL bar (#161) keeps screen readers on the logical order, not the drawn one.
                    val mirrorCount = LocalGlassTabMirrorCount.current
                    Modifier
                        .onGloballyPositioned { cell = it }
                        .then(if (mirrorCount > 0) Modifier.semantics { traversalIndex = (mirrorCount - 1 - index).toFloat() } else Modifier)
                        .selectable(
                            selected = index == semanticSelected,
                            interactionSource = interactions,
                            indication = null,
                            role = Role.Tab,
                        ) { if (collapsed != null) collapsed() else onClick(index) }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Sprung per item, so the growth walks from tab to tab under a drag instead of
        // jumping; both copies of the row animate the same targets on the same clock. The spring carries which tab it is, not
        // how much it grows: the amount moves on its own in every frame of a tap, and a spring given a new target in every
        // frame starts anew each time and stands still (the tapped icon stayed at 71 px of 69 where iOS 27's is 80).
        val itemShare by animateFloatAsState(
            targetValue = if (index == emphasisIndex) 1f else 0f,
            animationSpec = GlassSteadySpec(spring(dampingRatio = 0.85f, stiffness = 900f)),
            label = "glass_tab_bar_item_scale",
        )
        // A hovered tab's content lifts by GlassPoseSpec.hoverScale, in every copy of the row alike (the lens's
        // refracted row reads the same bar state), so the ink under the lens never disagrees with the bar's. Applied
        // at draw time, not as a layer property: the bar's material records this row, and only a draw-phase read
        // invalidates that recording (a layer's scale alone left the shader sampling the unscaled row).
        val ring = LocalGlassFocusRing.current
        val hoverTarget = if (ring != null && ring.hovered.intValue == index) ring.hoverScale else 1f
        val hoverScale by animateFloatAsState(
            targetValue = hoverTarget,
            animationSpec = GlassSteadySpec(spring(dampingRatio = 0.85f, stiffness = 900f)),
            label = "glass_tab_bar_item_hover",
        )
        // AUTHORED timing; the half is read off one still.
        val markedAlpha by animateFloatAsState(if (marked) .5f else 1f, GlassSteadySpec(tween(if (marked) 80 else 200)), label = "glass_tab_bar_item_marked")
        val measured = if (onMeasured != null) {
            Modifier.onGloballyPositioned { onMeasured(index, it.size.width.toFloat()) }
        } else {
            Modifier
        }
        // One call site whatever the scale: a branch on it made two different call sites,
        // so the item's whole subtree, with its remembered state and running animations,
        // was discarded each time emphasis began and again when it settled to exactly 1.
        Box(
            modifier = (if (unboundedWidth) Modifier.wrapContentWidth(unbounded = true) else Modifier)
                .then(measured)
                .drawWithContent {
                    if (hoverScale == 1f) drawContent()
                    else scale(hoverScale) { this@drawWithContent.drawContent() }
                }
                .graphicsLayer {
                    val itemScale = 1f + (emphasis - 1f) * itemShare
                    scaleX = itemScale * allScale
                    scaleY = itemScale * allScale
                    alpha = markedAlpha
                },
        ) {
            item(index, selectedFor(index))
        }
    }
}

/**
 * The item layout a [GlassTabBar] uses, kept free of Compose so it can be tested on the JVM.
 * Items are equal slots across the bar inside a horizontal [inset]; the selector's centre is
 * clamped to the first and last slot centres.
 */
@Immutable
internal data class GlassTabBarGeometry(
    val barWidth: Float,
    val inset: Float,
    val count: Int,
    /** [GlassTabBarStyle.slotWidth] in px; NaN shares the bar out. */
    val fixedSlot: Float = Float.NaN,
    /** With [fixedSlot], the nearest an item's centre comes to a bar end: its pill's half plus inset. */
    val endReach: Float = 0f,
) {
    val fixed: Boolean get() = fixedSlot.isFinite() && fixedSlot > 0f

    // Never negative: a bar narrower than its two insets (an expand-in, a zero-width first
    // frame) would otherwise put firstCentre past lastCentre, and every coerceIn between them throws.
    val slotWidth: Float get() = if (fixed) fixedSlot else ((barWidth - inset * 2f) / count).coerceAtLeast(0f)
    val firstCentre: Float get() = centreOf(0)
    val lastCentre: Float get() = centreOf(count - 1)

    fun centreOf(index: Int): Float = if (fixed) {
        glassFixedSlotCentre(barWidth, count, fixedSlot, endReach, index)
    } else inset + (index + 0.5f) * slotWidth

    fun nearestIndex(x: Float): Int = if (fixed) {
        var i = 0
        while (i < count - 1 && x > (centreOf(i) + centreOf(i + 1)) / 2f) i++
        i
    } else ((x - inset) / slotWidth).toInt().coerceIn(0, count - 1)

    /**
     * Each item's hit and layout half-width about its centre: half the gap to the nearer
     * neighbour, so the clamped end items never overlap the next one's target.
     */
    fun itemHalfWidth(index: Int): Float {
        if (!fixed) return slotWidth / 2f
        val c = centreOf(index)
        val left = if (index > 0) (c - centreOf(index - 1)) / 2f else Float.MAX_VALUE
        val right = if (index < count - 1) (centreOf(index + 1) - c) / 2f else Float.MAX_VALUE
        return min(min(left, right), slotWidth / 2f).coerceAtLeast(0f)
    }

    /** A flick carries to the next item even if the finger never got it there. */
    fun projected(lastIndex: Int, releasedVelocity: Float, flingVelocity: Float): Int = when {
        releasedVelocity > flingVelocity -> lastIndex + 1
        releasedVelocity < -flingVelocity -> lastIndex - 1
        else -> lastIndex
    }.coerceIn(0, count - 1)
}

/** The item layout [style] asks for on a [barWidthPx] bar. */
internal fun glassTabBarGeometry(density: Density, barWidthPx: Float, style: GlassTabBarStyle, count: Int): GlassTabBarGeometry =
    with(density) {
        if (!style.slotWidth.isSpecified) {
            return GlassTabBarGeometry(barWidthPx, style.contentPadding.toPx(), count)
        }
        val slot = style.slotWidth.toPx()
        val pill = if (style.pillWidth.isSpecified) max(style.pillWidth.toPx(), slot) else slot
        GlassTabBarGeometry(barWidthPx, style.contentPadding.toPx(), count, slot, pill / 2f + style.pillInset.toPx())
    }

/**
 * The centre of item [index] on equal [slot]-wide slots centred in a [barWidth] bar, held at least
 * [endReach] from either end ([GlassTabBarStyle.slotWidth]). One function for the tab bar's
 * geometry and the V3 selector's, so the two can never disagree about where a tab is.
 */
internal fun glassFixedSlotCentre(barWidth: Float, count: Int, slot: Float, endReach: Float, index: Int): Float {
    val mid = barWidth / 2f
    val free = mid + (index - (count - 1) / 2f) * slot
    val lo = min(endReach, mid)
    return free.coerceIn(lo, barWidth - lo)
}

/**
 * The pose path's slop wait: horizontal slop before the hold threshold, any direction after it,
 * and a vertical move before the hold leaves the pointer to a page gesture. Null on a lift or when
 * another node consumes the pointer.
 */
private suspend fun AwaitPointerEventScope.awaitPoseTouchSlopOrCancellation(
    down: PointerInputChange,
    holdMillis: Long,
    onMove: (PointerInputChange) -> Unit,
): PointerInputChange? {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return null
        if (!change.pressed || change.isConsumed) return null
        onMove(change)
        val delta = change.position - down.position
        val held = change.uptimeMillis - down.uptimeMillis >= holdMillis
        val crossed = if (held) delta.getDistance() > viewConfiguration.touchSlop
            else kotlin.math.abs(delta.x) > viewConfiguration.touchSlop
        if (crossed) {
            change.consume()
            return change
        }
        // Before ownership matures, let a vertical page gesture take over as before.
        if (!held && kotlin.math.abs(delta.y) > viewConfiguration.touchSlop) return null
    }
}

/**
 * What a drag commits, from what the gesture actually delivered: the tab the released velocity projects
 * to, or nothing. Nothing is committed when [horizontalDrag] reported a cancellation (another node
 * consumed the pointer), when the pointer that drove the lens did not end with a lift ([terminalUp]
 * false: it vanished, or was still down while something else ended the drag), or when Compose handed
 * the drag to a second finger ([handoff]). The production handler and the replay diagnostics both call
 * this, so there is one decision, not two transcriptions of it.
 */
internal fun decideDragEnd(
    completed: Boolean,
    terminalUp: Boolean,
    handoff: Boolean,
    lastIndex: Int,
    releasedVelocity: Float,
    flingVelocity: Float,
    geometry: GlassTabBarGeometry,
): Int? = if (!completed || !terminalUp || handoff) null else geometry.projected(lastIndex, releasedVelocity, flingVelocity)

/** Selector state exposed through semantics, for the component's own tests; nothing reads it otherwise. */
/** The test tag of a [GlassTabBar]'s gesture node, for UI tests that tap or drag the bar. */
const val GlassTabBarTestTag: String = "GlassTabBarGestureNode"

internal object GlassTabBarSemantics {
    const val TAG = GlassTabBarTestTag
    val SelectorX = SemanticsPropertyKey<Float>("GlassTabBarSelectorX")
    val Held = SemanticsPropertyKey<Boolean>("GlassTabBarHeld")
    val Dragging = SemanticsPropertyKey<Boolean>("GlassTabBarDragging")
    val DragIndex = SemanticsPropertyKey<Int>("GlassTabBarDragIndex")
    /** The tab under a hovering pointer, or -1, and the scale it lifts to (#117). */
    val HoverIndex = SemanticsPropertyKey<Int>("GlassTabBarHoverIndex")
    val HoverScale = SemanticsPropertyKey<Float>("GlassTabBarHoverScale")
    /** V3 only: how far the held lens has formed, the body's width and end asymmetry, in px. */
    val Formation = SemanticsPropertyKey<Float>("GlassTabBarFormation")
    val BodyWidth = SemanticsPropertyKey<Float>("GlassTabBarBodyWidth")
    val BodySkew = SemanticsPropertyKey<Float>("GlassTabBarBodySkew")
    /** How far the body's contour is outside the resting bar, in px; Calm taps may protrude. */
    val Protrusion = SemanticsPropertyKey<Float>("GlassTabBarProtrusion")
    /** A tap's transit appearance and a held lens's travel, 0 to 1: the drivers of the transit fold and the rim split (#101). */
    val Transit = SemanticsPropertyKey<Float>("GlassTabBarTransit")
    val HeldTravel = SemanticsPropertyKey<Float>("GlassTabBarHeldTravel")

    /**
     * V3 only: the selector node's rounded left edge in bar px, and the touch point in that
     * node's own local px — the exact pair the body, the aperture and the native ink are drawn
     * with. `NodeLeft + TouchLocalX` must return the bar-local point the finger is at, which is
     * what makes the optical frame checkable from outside the library and on a device.
     */
    val NodeLeft = SemanticsPropertyKey<Float>("GlassTabBarNodeLeft")
    val NodeTop = SemanticsPropertyKey<Float>("GlassTabBarNodeTop")
    val TouchLocalX = SemanticsPropertyKey<Float>("GlassTabBarTouchLocalX")
    val TouchLocalY = SemanticsPropertyKey<Float>("GlassTabBarTouchLocalY")
    /** V3 only: false when no feasible body exists and the selector is suppressed. */
    val SelectorValid = SemanticsPropertyKey<Boolean>("GlassTabBarSelectorValid")
}

/**
 * Everything a [GlassTabBar] looks and moves like. Start from [Calm]; with nothing given it is iOS 26's dark bar, see
 * `docs/research/reference-measurements.md` for every number's source.
 */
@Immutable
data class GlassTabBarStyle(
    /** The bar's material. */
    val bar: GlassStyle = GlassStyle.DarkChrome,
    /** The indicator at rest: a flat dark inset, no optics. */
    val pill: GlassStyle = RestingInset,
    /** The indicator while held: clear glass with a thin lit edge and a strong rim. */
    val lens: GlassStyle = HeldLens,
    /** Straight above: the reference bar's top and bottom edges are lit identically, its sides not at all. */
    val light: GlassLight = GlassLight(0f, -1f),
    /** The bar's outline. A capsule, as the reference is. */
    val shape: Shape = RoundedCornerShape(percent = 50),
    /** The reference bar is 64pt tall. */
    val height: Dp = 64.dp,
    /** Horizontal inset of the item row inside the bar. */
    val contentPadding: Dp = 6.dp,
    /** Bar showing above and below the resting inset: about 3pt on a 64pt bar. */
    val pillInset: Dp = 3.dp,
    /** How far the held lens stands proud of the bar, above and below alike: 4.3pt measured. */
    val lensOverflow: Dp = 4.dp,
    /** How much wider than the resting inset the held lens is: 16pt on the iOS 26 reference, 21pt on iOS 27. */
    val lensExtraWidth: Dp = 16.dp,
    /** Vertical offset of the held lens. The native reference is centred; the earlier video read 5pt high. */
    val lensRise: Dp = 0.dp,
    /** How the lens responds under the finger. No scale — the reference does not bounce — and a faint centre glow. */
    val lensInteraction: GlassInteraction = GlassInteraction(pressScale = 1f, illumination = 0.5f, gel = false),
    /** The lens forms in about a tenth of a second: two frames at 30fps in the reference. */
    val form: AnimationSpec<Float> = spring(dampingRatio = 0.80f, stiffness = 1400f),
    /**
     * Authored slow recovery retained for compatibility with the historical selector.
     *
     * The former attribution to a measured LOLL8185 release at CFR1944 is withdrawn:
     * native-PTS crops still show a refracting lens over Calls in the assumed trailing-rest
     * frames1968/1980. A vanishing raised-area signal there does not establish settled rest
     * or finger-up timing. Neither the inherited314ms area duration nor its367ms fitted
     * first-order equivalent identifies this spring. See the release-provenance audit in
     * review/ATLAS-STABILIZATION.md. This documentation correction does not retune motion.
     */
    val subside: AnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 60f),
    /** Touch-down sends the selector to the finger's tab: stiff, so it is there before the drag. */
    val arrive: AnimationSpec<Float> = spring(dampingRatio = 0.85f, stiffness = 1400f),
    /** Release settles it onto a tab carrying whatever velocity the finger left it with. */
    val settle: AnimationSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 520f),
    /** Release speed past which the selector carries on to the next tab. */
    val flingVelocity: Dp = 420.dp,
    /**
     * Peak stretch along the travel, as a fraction, reached at [gelReference] per second.
     *
     * Measured on the iOS 27 recording, which is what set both numbers: the lens stands 13 px
     * proud of the bar at rest and 7 to 8 px proud above 300 pt a second, so it loses about 5%
     * of its height at that speed and gains it back when it stops. The reference was 1200 dp a
     * second before, four times too fast to show at any speed a finger actually drags at.
     */
    val gel: Float = 0.05f,
    val gelReference: Dp = 300.dp,
    val gelSpring: AnimationSpec<Float> = spring(dampingRatio = 0.6f, stiffness = 500f),
    /**
     * The resting inset's width; the wider of this and one item's slot is used. iOS 27 sizes
     * its indicator to the item's label plus about 57pt, which on a five-tab bar is 84pt, wider
     * than the slot (measured model, section 2c). Unspecified means the slot, which is what the
     * iOS 26 reference showed.
     */
    val pillWidth: Dp = Dp.Unspecified,
    /** How much the whole bar, plate and items, grows about its centre while held: 1.05 on iOS 27. */
    val heldScale: Float = 1f,
    /** Additive lift of the bar's material while held, as a fraction of white: 16/255 on iOS 27. */
    val heldLift: Float = 0f,
    /**
     * Whether [heldLift] also lifts the bar for any touch, a tap included, rising within 50 ms of
     * the press and falling over 260 ms after the lift. iOS's whole bar lifts on every touch:
     * +13 grey levels at the tab a tap never visits, back to rest ~350 ms after the ink leaves
     * (docs/1, 2026-10-15). False lifts only a formed (held) selector's bar, as before.
     */
    val touchLift: Boolean = false,
    /** How much the tab under the lens grows about its own centre while held: 1.18 on iOS 27. */
    val selectedScale: Float = 1f,
    /**
     * How wide the fusion between the bar's outline and the lens's is.
     *
     * The lens is proud of the bar and on iOS 27 the two are one silhouette: where the outlines
     * cross, the bar's edge bows out by about a quarter of this to meet the lens instead of
     * making a crease. Measured at 16pt on the reference; 0 leaves the lens sitting on top of
     * the bar as a separate shape.
     */
    val lensFuse: Dp = 0.dp,
    /**
     * The V3 deforming selector, or null for the capsule this component shipped with.
     *
     * Non-null replaces the scaled capsule with the constrained two-disk body of
     * [GlassSelectorSpec]: the selector's outline, normal, optical band and coverage all come
     * from that body, the bar's material alone is what the selector looks through, and the
     * selected ink is composited as a complete endpoint under one aperture coverage. Nothing
     * rasterised is scaled to fake the deformation.
     *
     * Null keeps every existing consumer, preset and measurement on the path they were verified
     * on; this is opt-in for exactly that reason.
     */
    val selector: GlassSelectorSpec? = null,
    /** Whole-bar material deformation; ordinary labels retain their layout positions. */
    val barInteraction: GlassInteraction? = null,
    /** Let visible ordinary/selected ink share the bar's bounded drawing response.
     * Layout, hit targets and selector travel remain independent. Enabled by [Calm]. */
    val deformItemsWithBar: Boolean = false,
    /**
     * With [deformItemsWithBar], whether the tabs' ink and the selector's anchor follow the bar's
     * press growth for any touch (true, the default) or only as far as the selector has formed, so
     * a tap's press leaves them where they are laid out (false). [Calm] uses false since 18 October:
     * on a tap iOS 26's tab icons do not move (IMG_7048 light taps: an icon the lens does not cross
     * holds within 0.1 px; ours slid 7 px and back, and the owner's device check saw them jump),
     * while on a hold they follow the bar (Calls moves 14 px out and grows 4%, 38.1-38.3 s).
     */
    val itemsFollowBarPress: Boolean = true,
    /** Fade the resting selector pigment during coupled tap travel; held optics stay separate. */
    val tapTintFade: Float = 0f,
    /** Transient selected-ink emphasis around its own anchor, fading as held zoom takes over. */
    val tapSelectedScale: Float = 1f,
    /**
     * How much of the held lens's optics a resting selector shows while it travels after a tap,
     * scaled by its transit appearance. Geometry is unaffected: the body keeps its tap size.
     * 0 keeps the historical dark inset whose pigment fades. Calm uses 1: in video1 the moving
     * selector refracts and magnifies the icons it crosses (2026-10-13 side-by-side).
     */
    val tapOptics: Float = 0f,
    /**
     * With [tapOptics], how strongly a moving, unheld selector folds its band (the lens's own
     * nearby content mirrored along the rim) instead of using the held map. 0 keeps the held
     * map. Calm dark uses 1, from the 2026-10-13 comparison with video1 and video2.
     */
    val tapOpticsFold: Float = 0f,
    /**
     * The fold of a tapped (unheld) selector while it travels; unspecified (NaN, the default)
     * follows [tapOpticsFold]. Zero shows the held lens's own optics on the travelling selector,
     * as a hold or a throw does, while a held lens's travel keeps [tapOpticsFold]'s rim.
     */
    val tapTransitFold: Float = Float.NaN,
    /**
     * The pose selector draws every item's selected ink inside its aperture, not only the
     * active item's. Video1/video2 (2026-10-13): every icon under a travelling or held iOS lens
     * shows its selected colour. False keeps the r13 behaviour.
     */
    val lensInkAll: Boolean = false,
    /**
     * Equal item slots of this width, centred in the bar, in place of the bar's width shared out
     * inside [contentPadding]. Where the slots are wider than the bar allows, the end items move
     * in to where their resting indicator ([pillWidth]) sits [pillInset] inside the bar's end, so
     * the inner spacing stays the slot and the ends close up. Measured on WhatsApp's iOS bar
     * (JGEY2190 50-74 s, 17 October): a 348pt bar, tab centres 193/370/584.5/799/976 px at 3x, a
     * 78pt pill 4pt inside the end; the inner spacing is 71.5pt (its widest item, 63.3pt, plus
     * 8pt), wider than a fifth of the bar. This rule puts every centre within 2 px; slots sized
     * per item miss by 13. Unspecified keeps the shared-out slots.
     */
    val slotWidth: Dp = Dp.Unspecified,
) {
    companion object {
        /** Recommended navigation preset. Material responds gently; the selector deforms
         * along travel only. Existing V3/Measured presets remain available for comparison.
         *
         * The bar is the measured in-app material of [Glass.Regular] in both appearances since 29 December (#203). The
         * earlier toolbar fit was scored over black and pale pages only, where both read the same; over the App Store's coloured
         * cards on iOS 27 it was off by 26 / 13 / 30 levels a channel in dark and 10 / 4 / 20 in light, the measured material
         * by 13 / 9 / 13 and 7 / 7 / 8. A held bar answers only the vertical part of a pull (it rises toward an upward drag, the
         * IMG_6756 T04 law); a drag along it leaves its edges where they are and moves the lens instead. */
        fun Calm(dark: Boolean = true): GlassTabBarStyle = Calm(dark, clarity = 0f)

        /** [Calm] whose bar is at [clarity] ([Glass.clarity]). The selection's bubble, clear glass already, and its resting pill are the same at every one. */
        internal fun Calm(dark: Boolean, clarity: Float): GlassTabBarStyle = CalmRecordedSpace(dark).let { recorded ->
            if (!dark) calmLight(recorded, clarity) else recorded.copy(
                // Re-fitted in display colours (2026-10-15): the recordings are HDR10 and had been
                // decoded as if sRGB, which raised every dark level. Measured over five recordings
                // decoded correctly (docs/1, docs/2, IMG_6756, JGEY2190, LOLL8185; 117 rest moments,
                // .local/sxs/levels.py): iOS's bar at rest 33 (ours read 46 at lift 45/255), its
                // resting pill 15 (ours 27 at .42 black), its held bar 43.5 (ours 53).
                // Page text under the bar reads as one soft copy, as iOS's does ([GlassStyle.softDetail]).
                // Its rounded ends lens what lies beyond them (GlassStyle.capFold, 18 October; IMG_7049).
                // Its rim line in display colours (#96, 26 October, IMG_6756 34.3 s): 99, 79, 63, 45 inward over an
                // interior of 37, top and bottom alike; the recorded-space halving read 70, 66, 55, 44. Specular 0.25
                // (was 0.125 after the halving) read 98, 88, 65, 45; with the one-pixel outline ramp (#202, 18 November) its
                // first row read 106, so it is 0.226: 100, 84, 63, 45. The bar's line inside a held lens is iOS's too.
                // It rests on the measured map (#247, 25 December): within ~10 px of its bottom edge, and round its ends,
                // iOS shows the page text ~79 px further in, upside down and soft (docs/2 0.5 s, IMG_7049 5.0 s).
                bar = recorded.bar.copy(softDetail = 1f, capFold = 1f, specular = 0.226f, restMap = GlassRestMap.Measured)
                    .onLabMaterial(dark = true, clarity),
                // Pass 16 (all five recordings, catalogued from the touches the bar shows): iOS's held
                // bar 45-47 (ours 42-43 at 10/255), its held lens on a black page only ~2 above its
                // bar (ours +12: 55 against 48-49), its resting pill 10 on black pages and 15 on
                // docs/2's Calls page (ours 14-15 and 15 at .55 black). The lens's grey falls from
                // 0x3A to 0x2B; the pill's black rises to .58, between the two pages (30 Calls-page
                // moments at 0, 14 black-page moments at +4).
                heldLift = 13f / 255f,
                touchLift = true,
                // The icons stay put when the bar is touched; only the glass grows (18 October).
                itemsFollowBarPress = false,
                // 26 October (#94): the tapped selector folds again in transit. iOS stretches the ink
                // it carries into the rim (dots into teardrops along the top, the label streaked
                // along the bottom, docs/1 0.95-1.12 s); held optics instead cut the label at the
                // bottom rim. The 18 October smear came from the full-band mirror (1.0, gain 0.4);
                // the narrow stretch (0.3, gain 0.15) clears before landing.
                // Pass 18: both are clear glass with an offset, not a tint. Over a black page that
                // reads the same as a tint; over content it does not. The resting pill shows the bar
                // less 22/255, as the inset was first measured ("0.857 of the bar minus 17/255", in
                // the sRGB-decoded space): docs/2's Calls page under it p10/50/75 12/29/47 against
                // iOS's 15/25/51 (14/21/29 at .58 black), black 10 against 10. The held lens shows
                // the bar less 3/255: IMG_6756's black page 48/49 against 48/49. (Pass 18 added 0.30 of
                // the raw page to reach docs/2's percentiles; scored by region on 17 October that drew the
                // page's text under the lens sharp and white, p90 155 against iOS's 102, where iOS's lens
                // veils it as the bar does: without it 91, black page unchanged.) The share returns
                // blurred ([GlassStyle.rawBlur], 17 October): iOS's lens reads ~10 above ours wherever
                // the page has content and the same over black, which a blurred page term does and a
                // tint or glow cannot. Scored by region (.local/sxs/hazescore.py, docs/2 5.75 s and
                // IMG_6756 35.47 s), iOS / ours: text p50 82/83, p90 102/99, bottom band 75/70, black
                // interior 47/48, top band 64/53; five regions 5.6 rms (9.7 without the share).
                // #192 (T192-dark.MP4): iOS resting pill reads 143 white, 131-133 text (231), 10-15 black (~0.51*bg + 10).
                // Black at 0.13 over the 0.59*bg+32 bar less 18/255 gives 0.513*bg + 9.8: 10 black, 128 text, 141 white.
                // It also blurs what it lies on (#247): the bar's text keeps 0.21 of its contrast under it, and an avatar's edge takes 24 px
                // from a tenth to nine tenths (docs/2 0.4 s). FITTED with the light pill's, below.
                pill = recorded.pill.copy(tint = Color.Black.copy(alpha = 0.13f), tintLift = -18f / 255f,
                    blurRadius = GlassCalmPillBlur, softDetail = 1f),
                // The held lens's rim band at 0.3 of the body's own (18 October): with the full band the
                // bar's straight edges and rounded end showed through as a second capsule inside the
                // lens ("two glasses", the owner's device check); iOS's lens fills with the bar nearly
                // to its rim and bends what lies beyond into a thin crescent (IMG_6756 35.47 s, docs/2
                // 5.75 s). Region levels move by 2 at most (top band 53 -> 51). Its raw page then wider and
                // stronger (0.5 at 50 dp, was 0.22 at 20 dp; 18 October): top band 60 against iOS's 64 (51),
                // bottom 73/75, text p90 / p50 101/102 and 86/82, black 48/47; five regions 2.8 rms (6.6).
                // 26 October (#77, owner: "check which one looks visually more close to the ios
                // references"): the band is back to 1.1 of the body's own. Measured on the bar's straight
                // edge under a held lens, iOS pulls it +10.9 px toward the lens centre on every recording
                // and 0.3 gave -2.2; 1.0 gives +9.8 and ~1.1 matches. Side by side with IMG_6756 35.5 /
                // 43.8 s and LOLL8185 24.3 s, 1.1 reproduces iOS's dark band inside the lens's top and
                // bottom rims, which 0.3 lacks (review/atlas/refraction-band-2026-10-26).
                // Its rim (#92, 26 October, IMG_6756 43.8 s in display colours): over the black page the
                // outline peaks 62-76 and the glow inside falls to 13 within 3 px and 5 by 8 px (ours
                // 63, 47, 13, 9, 8 ... with the glow at 0.4 over 2 dp; it was 1.5 over 5 dp, still 14 at
                // 15 px); at the sides the outline is a dark step, 14 over the bar's 48 (ours 21).
                lens = recorded.lens.copy(tint = Color.Transparent, rawShare = 0.5f, rawBlur = 50.dp,
                    tintLift = -3f / 255f, softDetail = 1f, bodyBandScale = GlassCalmLensBand,
                    heldGlow = 0.4f, heldGlowReach = 2.dp, heldEdgeTone = 92f / 255f),
            )
        }

        /** [Calm] with every number written out. */
        internal fun CalmWritten(dark: Boolean, clarity: Float): GlassTabBarStyle = if (dark) calmDark(clarity) else calmLight(clarity)

        /**
         * Dark [Calm]. Levels are out of 255 in display colours, read on five recordings (docs/1, docs/2, IMG_6756, JGEY2190, LOLL8185): iOS's bar rests
         * at 33 over black and is held at 45-47.
         */
        private fun calmDark(clarity: Float): GlassTabBarStyle = GlassTabBarStyle(
            bar = GlassStyle.regular(GlassSurface.Control, dark = true, clarity).copy(
                // Its rounded ends bend what lies beyond them (IMG_7049).
                capFold = 1f,
                // Its rim line reads 100, 84, 63, 45 inward, iOS's 99, 79, 63, 45 (#96, IMG_6756 34.3 s).
                specular = 0.226f, bevelPeak = 0.125f,
            ),
            // The resting pill is clear glass 18/255 below the bar: 10 over black, 128 over text and 141 over white; iOS's reads 10-15, 131-133 and
            // 143 (#192). It blurs the bar under it (#247).
            pill = GlassStyle(
                profile = GlassProfile.Held, tint = Color.Black.copy(alpha = 0.13f), tintLift = -18f / 255f,
                blurRadius = GlassCalmPillBlur, softDetail = 1f, wideKernel = 0.dp, fineShare = 1f, legibility = 0f,
                dispersion = 0f, inkDispersion = 0f, edgeFold = 0.8f,
                bevel = 0.dp, specular = 0f, edgeLight = 0f, fresnel = 0f, innerShadow = 0f, contactShadow = 0f, invertsWithBackdrop = false,
            ),
            lens = GlassStyle(
                profile = GlassProfile.Held, heldLens = 1f,
                // The held item reads 1.18 to 1.20 times its neighbours (stills 6717, 6727); with the bar's own 1.05 that is 0.12.
                heldMagnification = 0.12f,
                // It shows the bar less 3/255 (48 over black) and a far-blurred share of the page: iOS's reads about 10 more over content and the same
                // over black. Five regions of docs/2 5.75 s and IMG_6756 35.47 s: 2.8 levels rms.
                tint = Color.Transparent, tintLift = -3f / 255f, rawShare = 0.5f, rawBlur = 50.dp,
                blurRadius = 0.5.dp, softDetail = 1f, wideKernel = 0.dp, fineShare = 1f, legibility = 0f,
                // The bar's straight edge under it goes 10.9 px toward its middle on every recording (#77).
                bodyBandScale = GlassCalmLensBand,
                // Over the black page its outline peaks at 62-76 and the glow inside it falls to 13 within 3 px (#92, IMG_6756 43.8 s). The glow adds
                // nothing over the bar: a travelling lens shows no bright line there.
                heldEdgeTone = 92f / 255f, heldGlow = 0.4f, heldGlowReach = 2.dp, heldGlowFloor = 1f,
                bevel = 2.dp, specular = 0.08f, specularPower = 1f, counterLight = 1f, edgeLight = 0f, fresnel = 0f,
                // At the sides the outline is a dark step that recovers over about 6 px.
                edgeShadow = 0.12f, heldEdgeRecovery = 1.dp, innerShadow = 0f, contactShadow = 0f,
                // Ink that crosses its rim parts into pale fringes of a few px (stills 6721, 6727).
                dispersion = 0.05f, inkDispersion = 0.03f, edgeFold = 0.8f, invertsWithBackdrop = false,
            ),
            // iOS 27, from the Phone and App Store tab bars: the pill lies 4 pt inside the bar and is 84 pt wide on a five-tab bar; the lens stands 5.3 pt
            // proud of the bar and is 21 pt wider than the pill.
            pillInset = 4.dp, pillWidth = 84.dp, lensOverflow = 5.dp, lensExtraWidth = 21.dp,
            lensInteraction = GlassInteraction(pressScale = 1f, illumination = 0.15f, gel = false),
            heldLift = 13f / 255f, touchLift = true,
            selector = GlassSelectorSpec(response = GlassResponse.Calm), lensInkAll = true,
            // On a tap only the glass grows; the icons stay where they are (IMG_7048).
            barInteraction = CalmBarPress, deformItemsWithBar = true, itemsFollowBarPress = false,
            // A tapped selector is clear glass on its way and folds the ink it carries into its rim (#94, docs/1 0.95-1.12 s).
            tapTintFade = 1f, tapSelectedScale = 1.15f, tapOptics = 1f, tapOpticsFold = 1f,
        )

        /** Light [Calm]. Levels are out of 255 in display colours, read on the light recordings IMG_7048 and IMG_7049. How it moves is dark [Calm]'s. */
        private fun calmLight(clarity: Float): GlassTabBarStyle = GlassTabBarStyle(
            bar = GlassStyle.regular(GlassSurface.Control, dark = false, clarity).copy(
                capFold = 1f,
                // No highlight: over white it only clips.
                specular = 0f, bevelPeak = 0f,
                // iOS 27's light contour, outside the glass (measured on the navigation buttons; #239): the first two pixels past the bar's ends read 179
                // and 217 over white, iOS's 178-180 and 215-219.
                outerContour = -0.3f, outerContourFloor = 0.13f,
                // Its shadow is a faint band of its own shape straight below it (#128, IMG_7049 48.9-49.5 s): 253 from under the rim to about 7 dp down,
                // and white above and beside it. Read from the frames, not fitted.
                contactShadow = 0.06f, contactShadowBlur = 1.5.dp, contactShadowOffset = 6.5.dp,
            ),
            // The resting pill is clear glass 10/255 below the bar: iOS's reads 245 on the white keypad page (IMG_7048 36-37 s). It blurs the bar under
            // it (#247).
            pill = GlassStyle(
                profile = GlassProfile.Held, tint = Color.Transparent, tintLift = -10f / 255f,
                blurRadius = GlassCalmPillBlur, softDetail = 1f, wideKernel = 0.dp, fineShare = 1f, legibility = 0f,
                dispersion = 0f, inkDispersion = 0f, edgeFold = 0.8f,
                bevel = 0.dp, specular = 0f, edgeLight = 0f, fresnel = 0f, innerShadow = 0f, contactShadow = 0f, invertsWithBackdrop = false,
            ),
            lens = GlassStyle(
                profile = GlassProfile.Held, heldLens = 1f, heldMagnification = 0.12f,
                tint = Color.Transparent,
                blurRadius = 0.5.dp, softDetail = 1f, wideKernel = 0.dp, fineShare = 1f, legibility = 0f,
                bodyBandScale = GlassCalmLensBand,
                // Its crown is white inside the outline (#104).
                heldEdgeTone = 1f, heldGlow = 1.5f, heldGlowReach = 5.dp, heldGlowFloor = 1f, heldEdgeRecovery = 1.dp,
                bevel = 2.dp, specular = 0.08f, specularPower = 1f, counterLight = 1f, edgeLight = 0f, fresnel = 0f,
                // Its outline is the bar's kind, a little weaker. FITTED: iOS reads 218-240 over the page 10 to 40 degrees off the crown and 187-215 at the
                // ends (IMG_7049 37.6 and 39.64 s). There is no line inside the glass.
                outerContour = -0.27f, outerContourFloor = 0.08f, innerShadow = 0f,
                // Its shadow lies outside the lens only, deepest about 20 px below it. FITTED to IMG_7049 39.41-39.87 s: rows 640-684 at 3.43 levels rms.
                contactShadow = 0.35f, contactShadowInside = 0f, contactShadowBlur = 9.dp, contactShadowOffset = 11.dp,
                dispersion = 0.05f, inkDispersion = 0.03f, edgeFold = 0.8f, invertsWithBackdrop = false,
            ),
            pillInset = 4.dp, pillWidth = 84.dp, lensOverflow = 5.dp, lensExtraWidth = 21.dp,
            lensInteraction = GlassInteraction(pressScale = 1f, illumination = 0.15f, gel = false),
            heldLift = 16f / 255f, touchLift = true,
            selector = GlassSelectorSpec(response = GlassResponse.Calm), lensInkAll = true,
            barInteraction = CalmBarPress, deformItemsWithBar = true, itemsFollowBarPress = false,
            tapTintFade = 1f, tapSelectedScale = 1.15f, tapOptics = 1f, tapOpticsFold = 1f,
        )

        /**
         * Light [Calm], measured on the owner's light recording (IMG_7048, display colours, 17 October;
         * Phone keypad page 36-60 s, App Store 64-100 s, WhatsApp 108-140 s). The bar is the measured light in-app
         * material ([Glass.Regular], 29 December); until then white at 0.41 plus 10/255, fitted to seven grey levels of
         * the page (171-245), left coloured pages up to 20 levels off in blue. Its rim is iOS 27's
         * light contour just outside the glass ([GlassStyle.outerContour] -0.30, floor 0.13, both measured; 25 December):
         * over white the ends read 178-180 and 215-219 in the first two pixels, ours 179 and 217, the straight runs
         * 246 above and 242 below, ours 245 and 243. The highlight is off: over white it only clips. It casts a faint
         * shadow (253). The resting pill is clear glass 10/255 below the bar: iOS's
         * Phone pill reads 245 on the white keypad page (36-37 s, 58 s; 18 October, was 13/255 = 242 as a
         * compromise with WhatsApp's 236; the App Store's is invisible over
         * white, 255, and its scene sets that).
         * The held lens is clear glass over the bar; its edge is a thin line outside
         * the glass ([GlassStyle.outerContour]) round a white crown, where dark Calm's is a 65-level line (the 226-227
         * once read along its top is the page's separator refracted into the lens, not its outline). It adds no raw page and, since 1 November,
         * no inner band ([GlassStyle.innerShadow] 0): the 18 October .08 drew a dark line along the lower
         * rim (IMG_7049 row 648: 238, iOS 254; #104). It casts a shadow under itself, outside the lens only:
         * [GlassStyle.contactShadow] .35 at 9 dp blur, 11 dp down (1 November, IMG_7049 39.41-39.87 s held on
         * Contacts: rows 640-684 3.43 levels rms, was 7.18; iOS stays clear to the lower rim and darkens
         * gradually below it, deepest ~20 px down). It replaced .45 at 6 dp blur, 5 dp down, half inside the
         * lens (18 October, IMG_7048 38.5 / 42 s: profile rms 2.6 levels). The bar lifts for any touch, page text under
         * bar and lens is one soft copy, and tap optics follow dark Calm (behaviour, not levels).
         */
        private fun calmLight(recorded: GlassTabBarStyle, clarity: Float): GlassTabBarStyle = recorded.copy(
            bar = recorded.bar.copy(softDetail = 1f, edgeShadow = 0f, specular = 0f, bevelPeak = 0f, capFold = 1f,
                // At rest it lies on the measured map, as dark Calm does: iOS's light bar mirrors the page's text along its lower
                // edge (IMG_7048 75 s) and keeps a page line near its top edge out of the glass (IMG_7049 48.85 s: 255 on every row
                // of the bar at x 250, where the old map drew a 251 veil).
                restMap = GlassRestMap.Measured,
                // Its shadow is a faint band of its own shape straight below it (#128): iOS reads 253 from
                // just under the rim to a sharp end ~20 px (7 dp) down, and 255 above and beside it, so the
                // gap to the search button stays white (IMG_7049 48.9-49.5 s). The default soft shadow
                // (0.2, 11-22 dp blur, 4 dp down) read 251 in that gap and 252-254 beside the bar's ends.
                // Read from the frames, not fitted.
                contactShadow = 0.06f, contactShadowBlur = 1.5.dp, contactShadowOffset = 6.5.dp,
                // Its outline is iOS 27's light contour, outside the glass (GlassStyle.outerContour, measured on the
                // navigation buttons; #239, #104 items 51-53, 25 December). iOS's bar removes 75-82 and 36-40 levels in the
                // first two pixels outside its ends, over white and over a coloured page alike, and 9-13 and 4-8 along its
                // straight runs (IMG_7049 36.0 and 48.9 s). Until then a line 1.5 px inside the edge (edgeShadow 0.12,
                // capEdgeShadow 2) stood in for it: too thin, and pale over the lifted held bar.
                outerContour = -0.3f, outerContourFloor = 0.13f).onLabMaterial(dark = false, clarity),
            barInteraction = recorded.barInteraction?.copy(releaseStiffness = 530f, releaseDamping = 0.6f),
            touchLift = true,
            itemsFollowBarPress = false,
            // It blurs what it lies on (#247): the page's text keeps 0.28-0.30 of the contrast it has in the bar beside it
            // (IMG_7048 75 and 90 s).
            pill = recorded.pill.copy(tint = Color.Transparent, tintLift = -10f / 255f, blurRadius = GlassCalmPillBlur, softDetail = 1f),
            // The held lens's crown is white inside its outline, as iOS's is over a white page (#104; it was 248/255 while the
            // outline was drawn inside the glass).
            lens = recorded.lens.copy(tint = Color.Transparent, rawShare = 0f, rawBlur = 0.dp, tintLift = 0f,
                softDetail = 1f, heldEdgeTone = 1f, innerShadow = 0f,
                // Its outline is the bar's kind, a thin line outside the glass, a little weaker: iOS reads 218-240 over the page 10
                // to 40 degrees off the crown, 187-215 at the ends and nothing at the crown's top (IMG_7049 37.6 and 39.64 s).
                // FITTED to those, against the bar's measured -0.30 and 0.13. Until 26 December a line inside the edge stood in
                // for it at the ends only (edgeShadow with capEdgeShadow 1.82).
                outerContour = -0.27f, outerContourFloor = 0.08f, edgeShadow = 0f, contactShadow = 0.35f, bodyBandScale = GlassCalmLensBand,
                // No inner thickness line (#104): it drew a dark line along the lens's lower rim (row 648: 238, iOS 254;
                // with none 248), and the outline (heldEdgeTone) already draws the top rim.
                // Its shadow lower, lighter and outside the lens only, against the previous light Calm values (0.45, half of it
                // inside, 6 dp blur, 5 dp down; #104 item 50). Measured: iOS's light held lens stays clear to its lower rim (rows
                // 644-648: 255) and its shadow darkens gradually below it, deepest ~20 px down (247 at row 660, 242 at 672; IMG_7049
                // 39.41-39.87 s, held on Contacts). Authored: 0.35, none inside, 9 dp of blur, 11 dp down, fitted to those
                // frames; the replay then reads rows 640-684 at 3.43 levels rms (main 7.18).
                contactShadowInside = 0f, contactShadowBlur = 9.dp, contactShadowOffset = 11.dp),
            tapTintFade = 1f, tapSelectedScale = 1.15f, tapOptics = 1f, tapOpticsFold = 1f,
        )

        /**
         * [Calm] as WhatsApp's and the App Store's tab bars show it. Since 29 December [Calm] carries the measured in-app
         * material itself, so in dark appearance the two are the same bar; before, only this preset had it.
         *
         * Measured against these bars in display colours on the owner's recordings (#203): 32 over black, 43-47
         * over WhatsApp's chats page (10), 54 over its grey card (23), 57-60 over the App Store's card (28), and over the App
         * Store's bright cards 157.6 (blue, 116/167/219) and 166.6 (orange, 209/162/79); the real bar reads 32, 42, 54, 59,
         * 163 (122/170/220) and 169 (211/164/85) over the same flat pages (`tools/tab_bar_tone.py`). The earlier fit (black
         * at 0.10, `legibility` 2 and a 7 dp blur, fitted on the four points up to 28) read 30-45 levels too bright over the
         * cards.
         *
         * In light appearance the bar is [Calm]'s and the resting pill is WhatsApp's,
         * 19/255 below the bar (iOS 236 over its white page, IMG_7048 108-140 s; 18 October). The App Store's light pill
         * is invisible over white: give it a `tintLift` of 0.
         */
        internal fun CalmClear(dark: Boolean = true): GlassTabBarStyle = Calm(dark).let { calm ->
            if (dark) calm else calm.copy(pill = calm.pill.copy(tintLift = -19f / 255f))
        }

        /**
         * This bar on the measured in-app material ([GlassStyle.toolbar], #200) at [clarity], keeping the fields that belong to the tab
         * bar rather than to the material: the rest map, cap lens, rim, edge fold and soft detail copy (#203), and in light
         * appearance its outline and shadow.
         */
        private fun GlassStyle.onLabMaterial(dark: Boolean, clarity: Float): GlassStyle = GlassStyle.regular(GlassSurface.Control, dark, clarity).copy(
            restMap = restMap, capFold = capFold, specular = specular, bevelPeak = bevelPeak, edgeFold = edgeFold,
            softDetail = softDetail,
        ).let { lab ->
            if (dark) lab else lab.copy(edgeShadow = edgeShadow, contactShadow = contactShadow, contactShadowBlur = contactShadowBlur,
                contactShadowOffset = contactShadowOffset, outerContour = outerContour, outerContourFloor = outerContourFloor)
        }

        /**
         * [Calm] as calibrated before 15 October 2026, against the owner's recordings decoded as
         * if they were sRGB (they are HDR10): every dark level about 10-13 grey levels too light
         * on a real display. Kept to reproduce the earlier passes and their evidence.
         */
        internal fun CalmRecordedSpace(dark: Boolean = true): GlassTabBarStyle = V3(
            dark = dark, spec = GlassSelectorSpec(response = GlassResponse.Calm),
        ).let { v3 -> v3.copy(
            // The held lens's rim over black in video2 (x 190, 1.7 s): an outer edge line of 62,
            // then a glow fading inward 29, 21, 17, 14, 11, 9 across the band; V3 read 88 and
            // then black (specular .49 at .2 read 27). Now 63, then 29, 16, 13, 11, 10, 8. The
            // bright inner line the owner saw was the bar's own rim seen through the lens.
            // Inside the lens the page shows through crisply: text +27 to +37 over the interior
            // (p95/p99 at 1.7 s) from 133-level page text, about 0.28 of the raw page; V3's .01
            // left it as the bar's frost.
            // The outline is a ~65-level line over any ground (video2 held/moving lens, 14 October):
            // drawn as such (heldEdgeTone) with the additive lobe lowered, so it is no white ring.
            // The inward glow is a floor (heldGlowFloor): over the black page it is the measured
            // 36, 22, 20 ... 9 band (ours 26, 25, 22 ... 10 at 1.5, 5 dp), over the bar it adds
            // nothing (pass 13; pass 12 had turned it off because added over the bar it drew
            // bright lines on a travelling lens). Raw page share .05, re-scored in pass 13 on the
            // page text under the held lens at 1.8 s: p95/p99 82/105 against iOS's 84/109 (.28
            // read 108/112 once the lens looked through the bar, which already shows the page).
            lens = v3.lens.copy(specular = 0.08f, heldGlow = 1.5f, heldGlowReach = 5.dp, rawShare = 0.22f,
                // A grey veil over what the lens shows (tint .55 of 0x3A): iOS's held lens pulls the
                // page under it toward a mid grey, so the avatar under it reads 80 where a clear lens
                // read 98; with the raw share at .22 the text keeps its edge (p95/p99 80/105 against
                // 84/109) and the plain interior is 62 against 64 (video2 1.8 s, pass 14).
                tint = Color(0xFF3A3A3A).copy(alpha = 0.55f),
                heldEdgeTone = 65f / 255f, heldGlowFloor = 1f),
            // Measured over the black page of the owner's primary references (docs/1.MP4,
            // docs/2.MP4, recorded brightness space, 2026-10-13): bar 45 at rest and 53 held,
            // resting selector 24-30 (about .58 of the bar). V3's 32/44 and "0.5 x bar - 10"
            // came from older stills and left the resting selector nearly black (6-8).
            // No straight-run fold on the bar: on a 62 pt bar the folds from both edges cover
            // most of its height and doubled, reversed page text into a garbled smear. Both
            // recordings show one soft, legible copy of the text beneath (13 October).
            // The bar's rim: video2 at rest peaks +37 over its interior at the outermost pixel and
            // fades over ~4 px (82, 72, 64, 53 on 45); the measured in-app bead gave +72 one
            // pixel in, which the held lens also shows through itself as a bright inner line.
            bar = (if (dark) v3.bar.copy(tintLift = 45f / 255f) else v3.bar).let {
                it.copy(edgeFold = 0f, bevelPeak = it.bevelPeak * .5f, specular = it.specular * .5f)
            },
            heldLift = if (dark) 8f / 255f else v3.heldLift,
            pill = if (dark) v3.pill.copy(tint = Color.Black.copy(alpha = 0.42f), tintLift = 0f) else v3.pill,
            // Original Phone ordinary hold: bar186 ->196px. Reuse the rounded 1.05 press
            // from Measured(), shared with visible ink using Calm timing. Generic 3%/2dp
            // feedback undershot it; weakening press is not a correction to drag strain.
            heldScale = 1f,
            deformItemsWithBar = true,
            // New dark Phone tap patch/icon evidence. Light and historical presets are unchanged.
            tapTintFade = if (dark) 1f else 0f,
            tapSelectedScale = if (dark) 1.15f else 1f,
            tapOptics = if (dark) 1f else 0f,
            tapOpticsFold = if (dark) 1f else 0f,
            lensInkAll = true,
            barInteraction = GlassInteraction.Calm.copy(
                pressScale = 1.05f, pressGrowth = 0.dp,
                pullShape = GlassPullShape.AreaPreserving,
                // How soon a finger that leaves the bar draws it up. A 360 px pull on an iPhone (18 November take, finger
                // known) raises the pressed bar's top edge 3 px and its lower one 1 px and takes 6 px off its width; IMG_6756
                // 42-52 s, whose finger is not known, ends at 14, 7 and 36, which is the shape's own limit. At .2 (authored)
                // 360 px gave 9.6, 3.6 and 26 px; .06 gives 3.3, 1.2 and 9, and 13, 5 and 36 over the whole screen.
                pullFollow = .06f,
                // V3 already applies its measured heldLift to the bar's material. Adding
                // the generic control lift again changed the44-level Phone plateau to54.
                pressLift = 0f,
                // No reach toward the finger: iOS's held bar grows evenly (its far end +24-28 px,
                // its finger end about the same under the lens), and its lens, centred on the
                // pressed tab, is what extends toward the finger (video2 1.8 s; pass 13). The
                // .03 reach of pass 7 pushed our bar 13 px past the lens's cap.
                pressReach = 0f,
                // iOS's bar snaps back after lift (0.12 s, ~10% overshoot) and parts from the button.
                releaseStiffness = if (dark) 530f else 0f, releaseDamping = if (dark) .6f else 1f,
                // iOS 27's bar keeps its growth while its lens is dragged: its far end stands 19-26 px out through
                // LOLL8185's twelve-second drag (21-33 s; mean 22), 18-21 through docs/2's scrub (19-22 s) and 12-21
                // through JGEY2190's (15.6-22.2 s), against 21 px for the full press. The .7 of 14 October was read
                // on the end under the lens. Only IMG_6756's long drag lets go of it (21 px at 42 s, 7 by 45 s).
                dragPressShare = 1f,
            ),
        ) }
        /**
         * iOS 27's segmented control: a flat track and a solid thumb, which is the tab bar's own glass bubble while it is held.
         *
         * Sizes and colours are MEASURED on one native control (Settings, a proxy switch of three segments on an opaque dark card,
         * lossless stills at 3 px per pt, 29 December): the track is 45 pt high and reads (61, 61, 65) over (44, 44, 45), the
         * thumb fills its segment less 2 pt on every side and reads (113, 113, 120), and the held lens is 25 pt wider and
         * 17 pt higher than the thumb, so it stands 6.5 pt over the track. The label under it keeps its size and its colour.
         * The two dark fills are Apple's published system colours to within a level: (118, 118, 128) at 0.24 and
         * (235, 235, 245) at 0.30; the light ones are those colours' light versions, not measured. INHERITED from [Calm], whose
         * bubble this is: all it does to what lies under it, how it forms, moves and lands, and that it turns clear on its way to a
         * segment that is tapped, which was not recorded on iOS for this control.
         *
         * A held thumb follows the finger along the track only, and gives a little past the ends. A finger on
         * another segment dims that segment's label and moves nothing until it lifts. The track answers no finger.
         */
        fun Segmented(dark: Boolean = true): GlassTabBarStyle = Calm(dark).let { calm -> calm.copy(
            lens = calm.lens.onAControl(0f),
            bar = flatFill(if (dark) Color(118, 118, 128).copy(alpha = .24f) else Color(118, 118, 128).copy(alpha = .12f)),
            pill = if (dark) SegmentThumbDark else SegmentThumbLight,
            height = 45.dp, contentPadding = 2.dp, pillInset = 2.dp, pillWidth = Dp.Unspecified, lensOverflow = 6.5.dp, lensExtraWidth = 25.dp,
            heldLift = 0f, touchLift = false, barInteraction = null, deformItemsWithBar = false, itemsFollowBarPress = true,
            tapSelectedScale = 1f, flingVelocity = Dp.Infinity,
        ) }

        // Declaration order matters here: the constructor's defaults read RestingInset and
        // HeldLens, so Dark has to come after them or it is built while they are still null.

        /**
         * The indicator at rest — which is to say, not glass at all.
         *
         * Profiled down a column of the reference, the resting indicator's body is a flat 6 where
         * the bar around it reads 20, and its edge steps between the two in two or three pixels.
         * No refraction band, no mirrored echo, no colour fringe, no lit bevel. It looks through
         * the bar like the lens does, so this is a dark tint over the bar's own output and every
         * optical term at zero; what makes it read as glass is what happens when you touch it.
         */
        internal val RestingInset: GlassStyle = GlassStyle.DarkChrome.copy(
            blurRadius = 0.dp,
            backdropBlur = 0.dp,
            refractionBand = 8.dp,
            refractionDepth = 0.dp,
            dispersion = 0f,
            mirror = 0f,
            bevelPeak = 0f,
            tint = Color(0xFF040404).copy(alpha = 0.80f),
            adaptivity = 0f,
            legibility = 0f,
            specular = 0f,
            edgeLight = 0f,
            fresnel = 0f,
            innerShadow = 0f,
            invertsWithBackdrop = false,
        )

        /**
         * The indicator while held.
         *
         * Read off native screenshots at 3px/pt, this is clear glass with a thin lit edge and a
         * strong rim, and nothing softer than that:
         *
         *  - Its interior reads as the bar does (52 against 47 beside it, the difference a faint
         *    glow peaking in the middle), because it looks *through* the bar.
         *  - Its edge is a one-to-two-pixel line at about +85 on top and +70 below, and nothing
         *    but a one-pixel dark step at the sides — the same overhead light as the bar.
         *  - Its rim pulls what is outside it inward: the bar's hairline appears 11px in from
         *    where it is, and the black around the bar becomes a dark band inside the lens's
         *    edge. That is outward refraction, deep enough to move the hairline a third of the
         *    band, with a colour split strong enough to swirl the symbols it crosses.
         *  - There is no bead, no mirrored echo and no inner shadow. The "bead" an earlier pass
         *    fitted from a video was this edge-line, band and hairline blurred together.
         */
        internal val HeldLens: GlassStyle = GlassStyle.DarkChrome.copy(
            blurRadius = 0.dp,
            backdropBlur = 0.dp,
            refractionBand = 13.dp,
            // The reference's displacement is nearly uniform across its rim band: a ~20px dark
            // band of pulled-in exterior, and the bar's hairline moved 11px at 24px inside the
            // edge. A circular bevel (power 2) concentrates the bend at the very edge and moved
            // the hairline only 6px here; the flattest profile the shader allows spreads it
            // across the band, which is what the screenshots show.
            refractionDepth = 10.dp,
            bevelPower = 1.5f,
            dispersion = 0.60f,
            mirror = 0f,
            bevel = 1.5.dp,
            bevelPeak = 0f,
            tint = Color.White.copy(alpha = 0.02f),
            adaptivity = 0f,
            legibility = 0f,
            specular = 0.06f,
            specularPower = 4f,
            counterLight = 0.8f,
            edgeLight = 10.8f,
            // The reference's sides are a one-pixel dark step against an interior of about 44,
            // dipping to about 24. The edge line is directional and lands nothing there, so
            // this is what draws them.
            edgeShadow = 0.08f,
            fresnel = 0f,
            innerShadow = 0f,
            invertsWithBackdrop = false,
        )

        /**
         * The resting indicator on the measured material, from the iOS 27 tab-bar recordings
         * (measured model, section 2c). It looks through the bar and shows the bar's output at
         * 0.857 minus 17/255: 10 over black where the bar reads 32, 40 over the App Store's
         * content where the bar reads 67. No optics ([GlassProfile.Held] at 0 is identity), no
         * rim, a soft edge of about a point. Dark appearance; the light one was not captured.
         */
        internal val RestingInsetMeasured: GlassStyle = GlassStyle(
            profile = GlassProfile.Held,
            heldLens = 0f,
            blurRadius = 0.dp,
            wideKernel = 0.dp,
            fineShare = 1f,
            dispersion = 0f,
            mirror = 0f,
            tint = Color.Black.copy(alpha = 0.143f),
            tintLift = -17.4f / 255f,
            bevel = 0.dp,
            specular = 0f,
            edgeLight = 0f,
            fresnel = 0f,
            innerShadow = 0f,
            contactShadow = 0f,
            invertsWithBackdrop = false,
        )

        /**
         * The held lens on the measured material, from the same recordings.
         *
         *  - Its interior is the bar's output plus 0.11 of the raw content behind the bar and a
         *    1% white: +2 over the held bar over black, +12 over the App Store's content.
         *  - Its band, the outer half of 0.6 R, pulls the exterior in and compresses it 1.3x;
         *    the bar's own edge line lands 10 px inside the lens's rim, and a seam at half the
         *    band hides what lies between it and the interior, which is shown as it is
         *    ([GlassStyle.heldLens]).
         *  - A 3 px edge line of +68 over black at the top and bottom, none at the sides, where
         *    a two-pixel dark step of about -30 marks the outline; the line trails a glow that
         *    decays over about 5 pt inward.
         *  - Colour fringes along the band, blue outermost, about 2-3 px at the runs.
         */
        internal val HeldLensMeasured: GlassStyle = GlassStyle(
            profile = GlassProfile.Held,
            heldLens = 1f,
            rawShare = 0.11f,
            // A little scatter, so the raw share reads as through the bar's frost rather than
            // as a sharp print of the content behind it.
            blurRadius = 1.5.dp,
            wideKernel = 0.dp,
            fineShare = 1f,
            // Measured at the rim rather than fitted on the band: over the reference's black
            // keypad the lens's edge line peaks at 67 and its channels never separate by more
            // than 16 levels, blue just outside the line and red just inside. At 0.07 the
            // library split them by 98 and drew a saturated blue stroke (FINDINGS 24).
            dispersion = 0.006f,
            mirror = 0f,
            tint = Color.White.copy(alpha = 0.01f),
            tintLift = 0f,
            // The rim: a chamfer two points wide at 0.30, falling with the cosine to the light
            // (68, 57, 37 over black at 3x), the same at the bottom; no two-pixel edge line.
            bevel = 2.dp,
            bevelPeak = 0f,
            specular = 0.30f,
            specularPower = 1f,
            counterLight = 1f,
            edgeLight = 0f,
            edgeShadow = 0.12f,
            fresnel = 0f,
            innerShadow = 0f,
            contactShadow = 0f,
            invertsWithBackdrop = false,
        )

        /** A dark-appearance bar, every number measured off the reference. */
        internal val Dark = GlassTabBarStyle()

        /**
         * The bar on the measured material.
         *
         * The bar of an iOS 27 tab bar is the same role as the Photos toolbar, which was
         * measured through the calibration target at every Tint Amount in both appearances
         * (`docs/research/measured-model.md`, section 2), so the bar is the toolbar. Until #203 it uses the
         * toolbar's earlier style values (the internal `GlassStyle.toolbarEarlier`), not the #200 lab
         * material [GlassStyle.toolbar] now carries; like every wide-kernel style it has no along-axis term. The
         * resting inset and the held lens keep the 0.1 numbers, which were read off native
         * screenshots of an iOS 26 tab bar rather than through the target; they look through the
         * bar and are independent of its material. A tab bar over the target has not been
         * captured yet, so the indicator is the one part of this preset that is not measured
         * the same way.
         */
        internal fun Measured(dark: Boolean = true, tintAmount: Float = GlassMaterial.DEFAULT_TINT_AMOUNT): GlassTabBarStyle =
            Dark.copy(
                // The legacy resting-corner map: the tab bar's caps were scored against the recordings with it
                // and carry their own cap lens (capFold); toolbar() itself moved to the measured map (#97). The bar keeps
                // the toolbar's earlier style values (tint, detail share, detail reach), not the #200 lab material, until
                // #203; like every wide-kernel style it no longer has the along-axis detail term (#190).
                bar = GlassStyle.toolbarEarlier(dark = dark, tintAmount = tintAmount).copy(restMap = GlassRestMap.Legacy),
                pill = RestingInsetMeasured,
                lens = HeldLensMeasured,
                // iOS 27, from the Phone and App Store tab bars in the screen recording: the
                // inset 4pt inside the bar and 84pt wide on a five-tab bar; the lens 5.3pt proud
                // of the bar and 21pt wider than the inset; the bar grown 1.05 and lifted 16/255
                // while held; the tab under the lens grown 1.18 about its own centre.
                pillInset = 4.dp,
                pillWidth = 84.dp,
                lensOverflow = 5.dp,
                lensExtraWidth = 21.dp,
                heldScale = 1.05f,
                heldLift = 16f / 255f,
                selectedScale = 1.18f,
            )

        /**
         * The measured material with the V3 deforming selector, the exact ink compositor and the
         * straight-edge fold.
         *
         * Everything optical that was measured is unchanged: the bar is still the measured
         * toolbar, the resting indicator and held lens keep their measured numbers, and the
         * resting-corner source table is still the authority at a corner. What is new is
         * authored and says so - the body's dynamics ([GlassSelectorSpec]), the straight-run fold
         * strength, and the continuous connection through the held ink map's middle band.
         *
         * [edgeFold] is applied to the **bar**, which is where a straight run is long enough to
         * show page structure, and to the selector's own material for consistency. The lens's
         * semantic ink takes one sharp sample: a maximum over three channels' alphas is not
         * correct coloured transmission, so bulk ink dispersion is off and only the page material
         * splits (V3-MODEL section 8.3).
         */
        internal fun V3(
            dark: Boolean = true,
            tintAmount: Float = GlassMaterial.DEFAULT_TINT_AMOUNT,
            spec: GlassSelectorSpec = GlassSelectorSpec(),
            edgeFold: Float = 0.8f,
        ): GlassTabBarStyle {
            val measured = Measured(dark = dark, tintAmount = tintAmount)
            return measured.copy(
                // Original Phone T01's unchanged black backdrop:32 at rest,44 while held.
                // These plateaus differ from the general calibration target's35+16; keep
                // that older preset intact and make this correction explicit in dark V3.
                bar = measured.bar.copy(
                    edgeFold = edgeFold,
                    tintLift = if (dark) 32f / 255f else measured.bar.tintLift,
                ),
                heldLift = if (dark) 12f / 255f else measured.heldLift,
                // Both ends of the pill-to-lens morph must agree on every field that snaps at the
                // midpoint, or the ink's source map changes shape halfway through the morph.
                pill = measured.pill.copy(
                    edgeFold = edgeFold,
                    inkDispersion = 0f,
                    heldInkContinuous = false,
                    // The resting indicator against the owner's stills (r10 optics audit, item 4):
                    // iOS reads 0.28-0.32 of its bar on a dark page (6730: 10-12 over 40; the
                    // iOS 27 Phone rest: 10 over 32) where the measured affine law gave 0.55 of
                    // Vitals' lighter bar. A darker, more multiplicative tint: 0.5 x bar - 10.
                    // Authored against the stills; the iOS 27 App Store data point (0.6 of a
                    // bright bar) is not matched by it.
                    tint = Color.Black.copy(alpha = 0.5f),
                    tintLift = -10f / 255f,
                    legibility = 0f,
                ),
                lens = measured.lens.copy(
                    edgeFold = edgeFold,
                    // Ink crossing the lens's band splits into colour fringes of a few px in
                    // every held reference (6721 "Communities", 6727 "Calls"); the split is
                    // scaled by the bend, so the interior stays one sharp sample.
                    // 0.06 read as a saturated ghost of a neighbour's icon at the rim on the r16
                    // phone (review/r16_rim_zoom.png); the stills' fringes are a few px and pale.
                    inkDispersion = 0.03f,
                    // The stepped held map: ink between 0.36 W and 0.5 W is swallowed and what
                    // crosses the rim arrives as a compressed sliver, which is what 6727's
                    // "Calls" and 6721's "Communities" show (r10 audit, item 5: the continuous
                    // map compressed a crossing glyph to 0.73x and hid nothing; iOS 0.2x with
                    // ~30 px hidden).
                    heldInkContinuous = false,
                    // The held item reads 1.18-1.20x its neighbours (6717 Chats 1.19, iOS 27
                    // Calls 1.18; r10 audit item 7); with the bar's own 1.05 that is 0.12 here.
                    // The magnification is of the INK only: the panel pass no longer zooms the
                    // material, which carried the bar's edge outward inside the lens.
                    heldMagnification = 0.12f,
                    // The interior reads as the bar does (+2..+8 in every reference; r10 audit
                    // item 1): no contrast-driven tint, no white, a trace of the raw page.
                    legibility = 0f,
                    tint = Color.White.copy(alpha = 0f),
                    rawShare = 0.01f,
                    // IMG_6756 T01 has a thin lit top/bottom over black and a dark side step.
                    // Astra's zero-lit preset lost that raised boundary. Reassess Fable's
                    // retained directional lighting against the original profiles; these
                    // gains are authored, not recovered Apple optical constants. The direct
                    // fixture must pass edgeLight0/highlightChroma.7: r9's omitted parameters
                    // overstated brightness. Its physical peak46 versus original~94 motivates
                    // this .49 candidate; chromatic rim parity is verified separately.
                    bevel = 2.dp,
                    bevelPeak = 0f,
                    specular = 0.49f,
                    specularPower = 1f,
                    counterLight = 1f,
                    edgeShadow = 0.12f,
                    heldGlow = 0.4f,
                    // Original settled Phone side: dark minimum followed by ~6px recovery
                    // at 3px/pt. This opt-in authored tail preserves the old contour elsewhere.
                    heldEdgeRecovery = 1.dp,
                    dispersion = 0.05f,
                    blurRadius = 0.5.dp,
                ),
                // The body's own outline is what stands proud of the bar; there is no second
                // silhouette to fuse with.
                lensFuse = 0.dp,
                lensInteraction = GlassInteraction(pressScale = 1f, illumination = 0.15f, gel = false),
                // The optical map already enlarges native ink by 1/(1 - 0.12). With the
                // bar's 1.05 expansion that is 1.19x; another 1.18 item scale made it 1.41x.
                selectedScale = 1f,
                // Settled6701: ~160px pill inside184px bar at3x (~4pt per side).
                // 6730 belongs to held release; it cannot establish the resting inset.
                pillInset = 4.dp,
                selector = spec,
            )
        }

        /**
         * [Dark] with iOS 27's rim, measured (`docs/research/ios27-measurements-raw.md`, 4.5 and
         * section 5, on iOS 27's 44 pt navigation buttons at 3x):
         * - the dark contour outside the outline ([GlassStyle.outerContour]): 0.61 of the backdrop at
         *   the unlit sides in a dark appearance, zero at the lit poles;
         * - the lit edge: [Dark]'s bar ([GlassStyle.DarkChrome]) evaluates to a peak of 0.213 in the
         *   outermost pixel and halves 1.8 px in, where iOS 27 measures 0.256 and 2.34-2.41 px, so the
         *   bar's specular and bevel are scaled by those ratios;
         * - no dispersion (iOS 27's glass measures none to 0.002 px).
         *
         * The light was already straight overhead ([light]), as measured. The lens keeps [Dark]'s
         * measured held optics and takes the contour and the zero dispersion. Until 19 October this
         * preset held guessed numbers; these replace them.
         *
         * Note also that the 2026 release replaces the earlier Clear/Tinted toggle with a
         * continuous transparency slider whose default is its midpoint, so there is no longer
         * one correct opacity to match. Treat [GlassStyle.tint] as the host's to set.
         */
        internal val Ios27: GlassTabBarStyle = Dark.copy(
            bar = Dark.bar.copy(
                specular = Dark.bar.specular * (0.256f / 0.213f),
                bevel = Dark.bar.bevel * (2.37f / 1.8f),
                outerContour = 0.61f,
                dispersion = 0f,
            ),
            lens = Dark.lens.copy(outerContour = 0.61f, dispersion = 0f),
        )
    }
}

/**
 * The share of the resting pill's half height that an item's icon-over-label block occupies.
 *
 * An authored layout constant, not a measured optic: it is what the body's accommodation uses to
 * decide how far a rounded end has to be pushed out before the **corners** of the padded label
 * rectangle are inside it. Horizontal span alone does not prove a label fits between two round
 * caps, which is what the final-polish pass measured at up to 9.6 px of overhang.
 */
private const val INK_VERTICAL_SHARE = 0.62f

/**
 * How long a released gesture's preview waits for the host to apply the selection it asked for
 * before treating it as declined. Authored, not measured: long enough to cover a navigation that
 * lands a few frames late, short enough that a refused tab does not look selected.
 */
private const val SELECTION_GRACE_MILLIS = 400L

/**
 * A separate glass control beside a [GlassTabBar]'s trailing end, such as a search button.
 *
 * The bar does not draw it. It reaches for it: the bar's outline is a smooth union with the
 * accessory's circle, [fusion] wide, so the bar's own press growth closes [gap] and the two
 * join through a liquid neck, then part again on release. This is what the iOS 26 Phone tab bar
 * does with its search button (measured 2026-10-13: an 8 pt gap and a neck about 17 pt tall at
 * full press; the neck carries the bar's material up to the button's edge).
 *
 * Lay the accessory out yourself, vertically centred on the bar, [gap] beyond its trailing end,
 * [size] square, and compose it after the bar so its own glass draws on top. A [fusion] below
 * twice the [gap] keeps the two apart at rest.
 *
 * [yieldsToLens] (opt-in): a formed pose selector pressing into the accessory's end takes the
 * neck's place, so the bar and the button part as the lens arrives rather than when the finger
 * lifts. Observed in video2 (2026-10-14): on every throw into the search-button end the neck
 * disappears as the lens reaches the end (12.43 s, before the 12.455 s lift). Authored ramp.
 * Light `GlassTabBarStyle.Calm()` keeps the neck under the lens, as iOS does (IMG_7048, 41.7-44.6 s).
 */
@Immutable
class GlassTabBarAccessory(
    val size: Dp,
    val gap: Dp = 8.dp,
    val fusion: Dp = 6.dp,
    val yieldsToLens: Boolean = false,
    /**
     * With [yieldsToLens], how far a held lens at the accessory's end reaches for it through a neck of
     * its own, taking the place of the bar's: 0 (the default) leaves a gap. iOS 26's Phone bar held at
     * its search-button end shows the lens pinched into the button top and bottom (IMG_7048 light,
     * 38.5 and 42 s, 18 October). Authored strength.
     */
    val lensFusion: Dp = 0.dp,
    /**
     * The accessory's own press and pull, published by its [liquidGlass] (same link): the bar's
     * outline reaches for where the accessory is drawn, so pressing it closes the gap through a
     * neck and pulling it away breaks the neck, as on iOS. Null keeps the accessory's laid-out circle.
     */
    val link: GlassAccessoryLink? = null,
) {
    override fun equals(other: Any?): Boolean =
        other is GlassTabBarAccessory && size == other.size && gap == other.gap && fusion == other.fusion &&
            yieldsToLens == other.yieldsToLens && lensFusion == other.lensFusion && link === other.link

    override fun hashCode(): Int = ((((size.hashCode() * 31 + gap.hashCode()) * 31 + fusion.hashCode()) * 31 +
        yieldsToLens.hashCode()) * 31 + lensFusion.hashCode()) * 31 + (link?.hashCode() ?: 0)
}

/**
 * How much of the accessory's neck a formed pose selector has taken over, 0 to 1: its formation
 * times how far its trailing-end edge has reached the bar's end, ramped over a tenth of the bar
 * height either side. Zero for every other selector.
 */
internal fun glassAccessoryYield(formation: Float, endEdge: Float, barWidth: Float, barHeight: Float): Float {
    val span = (.1f * barHeight).coerceAtLeast(1e-3f)
    val reach = ((endEdge - (barWidth - span)) / (2f * span)).coerceIn(0f, 1f)
    return formation.coerceIn(0f, 1f) * reach * reach * (3f - 2f * reach)
}

/** What this style's selector is made of, for the bubble's laws. The V3 presets of before [Calm][GlassTabBarStyle.Companion.Calm] follow the same ones. */
internal fun GlassTabBarStyle.bubbleMaterial(): GlassBubbleMaterial = GlassBubbleMaterial(
    rest = pill, lens = lens,
    // A bar without a lit rim is a light one. A plain track has no rim in either appearance: there the lens tells.
    lightAppearance = bar.specular == 0f && (bar.flatColor == null || lens == CalmLightLens),
    lit = light, interaction = lensInteraction, touchLift = touchLift,
    selectedScale = selectedScale, tapTintFade = tapTintFade, tapSelectedScale = tapSelectedScale, tapOptics = tapOptics,
    tapOpticsFold = tapOpticsFold, tapTransitFold = tapTransitFold,
)

/** [GlassBubbleMaterial.at] of a bar's style. */
internal fun glassSelectorMaterial(style: GlassTabBarStyle, formation: Float, transitAppearance: Float, heldTravel: Float = 0f,
                                   heldLensTravel: Float = heldTravel, formedTap: Boolean = false, formedHold: Boolean = false,
                                   holdReleasing: Boolean = false, holdLook: Float = formation, holdRim: Float = formation,
                                   holdFringe: Float = 0f): GlassStyle =
    style.bubbleMaterial().at(formation, transitAppearance, heldTravel, heldLensTravel, formedTap, formedHold, holdReleasing,
        holdLook, holdRim, holdFringe)

/** [GlassBubbleMaterial.inkFold] of a bar's style. */
internal fun glassSelectorInkFold(style: GlassTabBarStyle, transitAppearance: Float, formedHold: Boolean, flickLanding: Boolean = false): Float =
    style.bubbleMaterial().inkFold(transitAppearance, formedHold, flickLanding)

/** [GlassBubbleMaterial.lensFormation] of a bar's style. */
internal fun glassSelectorFormation(style: GlassTabBarStyle, formation: Float, transitAppearance: Float, heldTravel: Float): Float =
    style.bubbleMaterial().lensFormation(formation, transitAppearance, heldTravel)

/** [GlassBubbleMaterial.inkScale] of a bar's style. */
internal fun glassTransitInkScale(style: GlassTabBarStyle, formation: Float, appearance: Float): Float =
    style.bubbleMaterial().inkScale(formation, appearance)

/** Share of the finger's horizontal travel since the touch by which a pressed Calm bar's items move with it (#237, #247). Fitted on
 * 27 December takes with a recorded finger (iOS 27.4, 3 px/dp): a hold without travel moves them by 0 px wherever the finger is
 * (263 to 360 px off the bar's middle), travels of 119, 480, 635, 720 and 865 px by 1.3, 4.4-6.5, 5.4, 6.7 and 8-10 px. It was
 * .018 of the finger's distance from the middle, .030 beside an accessory, fitted where the finger was not known. */
internal const val GlassCalmBarPressTranslate = 0.0092f

/** The resting Calm pill's blur of the bar under it (#247), both appearances. Fitted: a Gaussian of about 8.5 px at 3 px/dp
 * leaves the bar's text the share of its contrast that iOS's does; the shader's seven samples for it lie within 10 px. */
internal val GlassCalmPillBlur = 5.dp

/** How [GlassTabBarStyle.Calm]'s bar answers a finger, in both appearances. */
private val CalmBarPress by lazy {
    GlassInteraction.Calm.copy(
        // The Phone bar grows from 186 to 196 px when it is held.
        pressScale = 1.05f, pressGrowth = 0.dp,
        pullShape = GlassPullShape.AreaPreserving,
        // A finger 360 px off the bar raises its top edge 3 px and its lower one 1 px and takes 6 px off its width on an iPhone; .06 gives 3.3, 1.2 and 9.
        pullFollow = .06f,
        // heldLift already brightens the bar.
        pressLift = 0f,
        // iOS's held bar grows evenly; its lens is what reaches for the finger (video2 1.8 s).
        pressReach = 0f,
        // It snaps back within 0.12 s of the lift, about 10 % past its place.
        releaseStiffness = 530f, releaseDamping = .6f,
        // It stays grown while its lens is dragged (LOLL8185 21-33 s, docs/2 19-22 s).
        dragPressShare = 1f,
    )
}

/** [color] over what lies under it, with no optics at all. */
internal fun flatFill(color: Color): GlassStyle = GlassTabBarStyle.RestingInsetMeasured.copy(tint = color, tintLift = 0f, softDetail = 0f)

/** The colour of a [flatFill], null for any other style. What stands in for it where there is no glass does not count. */
internal val GlassStyle.flatColor: Color? get() = tint.takeIf { this == flatFill(it).copy(fallbackSurface = fallbackSurface) }

private val SegmentThumbDark by lazy { flatFill(Color(235, 235, 245).copy(alpha = .30f)) }
private val SegmentThumbLight by lazy { flatFill(Color.White) }

/**
 * How far a finger pulls a control's bubble past its last place. MEASURED on iOS 27.4: 9.3 pt on the slider with the finger 59 pt past the end, and about 9 pt on the
 * segmented control at 72. One give for every control.
 */
private val GlassControlGive = 9.3.dp

/**
 * What a control in this [style] decides about its bubble, on segments [slot] wide. All of it is the style's own sizes: at rest the thumb fills its segment less the
 * insets, and [GlassTabBarStyle.lensOverflow] and [GlassTabBarStyle.lensExtraWidth] make the held size of it. A capsule is never narrower than it is high:
 * on a very narrow control the thumb is a disc, and held a larger one.
 */
internal fun glassControlTravel(style: GlassTabBarStyle, slot: Dp): GlassBubbleTravel {
    val width = if (style.pillWidth.isSpecified) maxOf(style.pillWidth, slot) else slot
    val height = style.height + style.lensOverflow * 2
    return GlassBubbleTravel(
        track = style.height,
        rest = DpSize(width, minOf(style.height - style.pillInset * 2, width)),
        held = DpSize(maxOf(width + style.lensExtraWidth, height), height),
        give = GlassControlGive,
    )
}

/** Light `Calm()`'s bar as the preset builds it: the top shade is for exactly this bar (#128). */
private val CalmLightBar by lazy { GlassTabBarStyle.Calm(dark = false).bar }
private val CalmLightLens by lazy { GlassTabBarStyle.Calm(dark = false).lens }

/**
 * The bar's top shade (#128), for light `Calm()`'s own bar only, at every clarity the same (authored; it was read on regular glass); a style whose
 * bar differs keeps an even bar.
 * Measured: iOS's light tab bar reads 240-241 across its top ~45 px and eases to 245 by ~55 px down, where an even bar
 * reads 245 throughout (IMG_7049 48.85 and 49.2 s, beside the Keypad pill). Authored: the curve, and 0.056 over 28 dp,
 * fitted to those two frames (0.85 levels rms down the bar, was 3.15).
 */
internal fun glassBarTopShade(style: GlassTabBarStyle): GlassTopShade? =
    if (isCalmLightBar(style.bar)) GlassTopShade(0.056f, 28.dp) else null

private fun isCalmLightBar(bar: GlassStyle): Boolean {
    val calm = CalmLightBar
    if (bar == calm) return true
    // The same bar at another clarity: it differs in what clarity changes on light glass and in nothing else, and those three belong together.
    if (bar.copy(tint = calm.tint, fineShare = calm.fineShare, detailLift = calm.detailLift) != calm) return false
    val tint = GlassMaterial.lightTintAmountAt(bar.fineShare)
    return bar.tint.copy(alpha = 1f) == Color.White && abs(bar.tint.alpha - GlassMaterial.measuredOpacity(dark = false, tint)) < 0.005f &&
        abs(bar.detailLift - GlassMaterial.measuredDetailLift(dark = false, tint)) < 0.001f
}
/** The touch amount of the glow round a finger tapping a dark Calm bar (#236): the shader adds 0.06 of full scale per unit,
 * so .7 is the 10-11 levels iOS's bar gains there over its far end. */
internal const val GlassBarTapGlow = 0.7f

/** The gesture's own pointer has lifted: a tap, as opposed to a pointer taken by another node. */
private fun AwaitPointerEventScope.liftedWithoutDrag(id: PointerId): Boolean =
    currentEvent.changes.firstOrNull { it.id == id }?.pressed == false

/** The keyboard-focused tab and its layout (#117). */
internal class GlassFocusRingTarget(val index: Int, val cell: androidx.compose.ui.layout.LayoutCoordinates)

/** The bar's layout, its keyboard-focused tab, if any, and the tab under a hovering pointer, or -1 (#117). */
internal class GlassFocusRingState {
    var bar: androidx.compose.ui.layout.LayoutCoordinates? = null
    /** A pointer pressed the bar since the last key event: the ring stays hidden until the keyboard is used again. */
    var pointerSinceKey by mutableStateOf(false)
    /** A pointer pressed the bar since focus last left it: focus that returns without one is not the pointer's. */
    var pointerSinceBlur = false
    /** A pointer gesture on the bar is under way, from its press until two frames after its release (or until a blur that
     * outlasts a frame, since a cancelled press sends no release). Focus moving from
     * one tab to another passes through a moment with no tab focused; inside a gesture that is the pointer's own focus
     * move, not focus leaving the bar (#218). */
    var pointerGesture = false
    /** Whether a tab of the bar has focus. */
    var barFocused = false
    val target = mutableStateOf<GlassFocusRingTarget?>(null)
    val hovered = androidx.compose.runtime.mutableIntStateOf(-1)
    /** [GlassPoseSpec.hoverScale] of the bar's selector; 1 (off) for every style without it. */
    var hoverScale by androidx.compose.runtime.mutableFloatStateOf(1f)
}

/** The item count of an RTL bar drawn mirrored in LTR (#161), or -1. */
internal val LocalGlassTabMirrorCount = androidx.compose.runtime.staticCompositionLocalOf { -1 }

/** Set by [GlassTabBar] so its interactive tabs can report keyboard focus to the bar, which draws the ring. */
internal val LocalGlassFocusRing = androidx.compose.runtime.staticCompositionLocalOf<GlassFocusRingState?> { null }

/** The focus ring for a keyboard-focused tab (#117), around [cell]: a 2 dp capsule, inset 3 dp, in the system
 * accent blue with a dark hairline outside it, so it reads over a light or a dark bar. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGlassFocusRing(cell: androidx.compose.ui.geometry.Rect) {
    val inset = 3.dp.toPx()
    val stroke = 2.dp.toPx()
    val w = cell.width - 2f * inset
    val h = cell.height - 2f * inset
    if (w <= 0f || h <= 0f) return
    val r = androidx.compose.ui.geometry.CornerRadius(h / 2f)
    drawRoundRect(Color.Black.copy(alpha = .45f), androidx.compose.ui.geometry.Offset(cell.left + inset - 1f, cell.top + inset - 1f),
        androidx.compose.ui.geometry.Size(w + 2f, h + 2f), r, style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
    drawRoundRect(GlassFocusRingColor, androidx.compose.ui.geometry.Offset(cell.left + inset + stroke / 2f, cell.top + inset + stroke / 2f),
        androidx.compose.ui.geometry.Size(w - stroke, h - stroke), r, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
}

/** iOS's keyboard focus ring colour (system blue, dark appearance). */
internal val GlassFocusRingColor = Color(0xFF0A84FF)
/** [GlassPoseSpec.heldInkLift]: adds [amount] of light to every channel of the ink drawn here. A
 * colour filter leaves transparent pixels transparent, so only the ink brightens. */
private fun Modifier.glassInkLift(amount: Float): Modifier = if (amount <= 0f) this else drawWithContent {
    drawIntoCanvas { canvas ->
        val paint = androidx.compose.ui.graphics.Paint().apply {
            colorFilter = androidx.compose.ui.graphics.ColorFilter.lighting(Color.White, Color(amount, amount, amount))
        }
        canvas.saveLayer(androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset.Zero, size), paint)
        drawContent()
        canvas.restore()
    }
}

/**
 * The recording a held lens beside a yielding accessory looks through (#107): the bar's own rendering, and over it the
 * accessory glass's, so the lens over the button refracts the button. Same frame as the bar's source.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.recordLensThrough(
    into: LiquidGlassState,
    layer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    bar: LiquidGlassState,
    barDrawing: GlassMaterialDrawingState?,
    link: GlassAccessoryLink,
    root: androidx.compose.ui.layout.LayoutCoordinates?,
    darkenAccessory: Boolean = false,
) {
    val barLayer = bar.layer ?: return
    val coords = bar.sourceCoordinates ?: return
    if (barLayer.isReleased) return
    val button = link.capture?.takeIf { !it.isReleased }
    val origin = if (button != null && root != null && root.isAttached && coords.isAttached) {
        link.captureOrigin - root.localPositionOf(coords, Offset.Zero)
    } else null
    val recordSize = if (button != null && origin != null) {
        androidx.compose.ui.unit.IntSize(
            maxOf(barLayer.size.width, (origin.x + button.size.width).roundToInt()),
            maxOf(barLayer.size.height, (origin.y + button.size.height).roundToInt()),
        )
    } else barLayer.size
    val barW = barLayer.size.width.toFloat()
    val barH = barLayer.size.height.toFloat()
    val d = barDrawing?.drawing
    val barRight = if (d != null && d.centre.x > 0f) {
        d.centre.x + (barW - d.centre.x) * d.pressX + d.pull.translationX
    } else barW
    val overlapPx = 0.85.dp.toPx()
    val waistHalfH = 11.5.dp.toPx()
    val waistPadPx = 12.dp.toPx()
    val waistCornerPx = 5.dp.toPx()
    val gapLtr = if (button != null && origin != null) origin.x - barRight else -100f
    val bridgeDark = darkenAccessory && button != null && origin != null && barRight > 0f &&
        gapLtr in -6.dp.toPx()..4.dp.toPx()
    val bridgeLight = !darkenAccessory && button != null && origin != null && barRight > 0f &&
        gapLtr in 0f..3.dp.toPx()
    layer.record(size = recordSize) {
        if (bridgeDark) {
            // Fill the narrow inter-cap cusp across the joined waist (|y - cy| <= 13.5 dp -> rows 506..586) so
            // (918, 515/575) reads ~33-34 instead of 0-luma black, while leaving outer V-notches (482/610) and
            // Search's own shoulder rim (500/590) intact for refraction (#235).
            val waistLeft = minOf(barRight, origin!!.x) - waistPadPx
            val waistRight = maxOf(barRight, origin.x) + waistPadPx
            val cy = barH * 0.5f + (d?.pull?.translationY ?: 0f)
            drawRoundRect(
                color = Color(34f / 255f, 34f / 255f, 34f / 255f, 1f),
                topLeft = Offset(waistLeft, cy - waistHalfH),
                size = androidx.compose.ui.geometry.Size((waistRight - waistLeft).coerceAtLeast(1f), waistHalfH * 2f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(waistCornerPx),
            )
            drawButtonLayer(button!!, origin, darkenAccessory)
            val clipRight = maxOf(barRight, origin.x + overlapPx)
            val sx = clipRight / barRight
            clipRect(-barW, -barH, clipRight, recordSize.height.toFloat() + barH) {
                scale(sx, 1f, pivot = Offset.Zero) { drawLayer(barLayer) }
            }
        } else if (bridgeLight) {
            drawButtonLayer(button!!, origin!!, darkenAccessory)
            val clipRight = origin.x + overlapPx
            val sx = clipRight / barRight
            clipRect(-barW, -barH, clipRight, recordSize.height.toFloat() + barH) {
                scale(sx, 1f, pivot = Offset.Zero) { drawLayer(barLayer) }
            }
        } else {
            drawLayer(barLayer)
            if (button != null && origin != null) {
                drawButtonLayer(button, origin, darkenAccessory)
            }
        }
    }
    into.layer = layer
    into.sourceCoordinates = coords
    into.sourceSize = bar.sourceSize
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawButtonLayer(
    button: androidx.compose.ui.graphics.layer.GraphicsLayer,
    origin: Offset,
    darkenAccessory: Boolean,
) {
    translate(origin.x, origin.y) {
        if (darkenAccessory) {
            // Over a dark bar whose negative lens lift is masked by bar footprint, attenuate the captured
            // accessory in the lens's backdrop copy so the lens's touch glow lands on iOS's 30-31 (#107, #235). Authored.
            drawIntoCanvas { canvas ->
                val paint = androidx.compose.ui.graphics.Paint().apply {
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.lighting(
                        Color(0.88f, 0.88f, 0.88f),
                        Color.Black,
                    )
                }
                val rect = androidx.compose.ui.geometry.Rect(
                    Offset.Zero,
                    androidx.compose.ui.geometry.Size(button.size.width.toFloat(), button.size.height.toFloat()),
                )
                canvas.saveLayer(rect, paint)
                drawLayer(button)
                canvas.restore()
            }
        } else {
            drawLayer(button)
        }
    }
}
