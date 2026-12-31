@file:OptIn(ExperimentalMaterial3Api::class, LiquidGlassDiagnosticApi::class)

package com.wexpa.liquidglass.material3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemColors
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.wexpa.liquidglass.CapsuleShape
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassForComponents.leavingAs
import com.wexpa.liquidglass.GlassOverlay
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.glassEffect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.material3.DropdownMenuItem as M3DropdownMenuItem

private val Scrim = Color.Black.copy(alpha = .2f)

/** A dialog dims the page more in dark: MEASURED on iOS 27.4's system alert, black at .48 there and .20 in light (31 December 2026). */
private val DarkDialogScrim = Color.Black.copy(alpha = .48f)

// ---- Dialogs ---------------------------------------------------------------------------------------

/**
 * Material 3's `AlertDialog` as an iOS alert: a glass panel over a scrim, drawn in the same
 * window as the app (in [GlassOverlay]) so the glass refracts the screen behind it. The same parameters.
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(34.dp),
    glass: Glass = GlassMaterialDefaults.panel,
    iconContentColor: Color = MaterialTheme.colorScheme.secondary,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = quietOnGlass,
    properties: DialogProperties = DialogProperties(),
) = BasicAlertDialog(onDismissRequest, modifier, properties) {
    Column(Modifier.widthIn(min = 270.dp, max = 400.dp).glassEffect(glass, shape).padding(24.dp)) { OnGlassPanel {
        icon?.let {
            Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp)) { InkOnGlass(iconContentColor, icon = true, content = it) }
        }
        title?.let {
            ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                Box(Modifier.align(if (icon != null) Alignment.CenterHorizontally else Alignment.Start).padding(bottom = 16.dp)) {
                    InkOnGlass(titleContentColor, content = it)
                }
            }
        }
        text?.let {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) { Box(Modifier.padding(bottom = 24.dp)) { InkOnGlass(textContentColor, content = it) } }
        }
        Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            dismissButton?.invoke()
            confirmButton()
        }
    } }
}

/** Material 3's `BasicAlertDialog`: [content] centred over a scrim, in the app's window. */
@Composable
fun BasicAlertDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) = GlassOverlay {
    val clock = rememberPanelClock()
    val scrim = if (MaterialTheme.colorScheme.isDark) DarkDialogScrim else Scrim
    DismissOnBack(properties.dismissOnBackPress) { onDismissRequest() }
    Box(Modifier.fillMaxSize().leavingAs(ScrimExit).graphicsLayer { alpha = PanelOpening.alpha(clock()) }.background(scrim).clickable(interactionSource = remember { MutableInteractionSource() },
        indication = null) { if (properties.dismissOnClickOutside) onDismissRequest() })
    Box(modifier.align(Alignment.Center).padding(24.dp).opensAsPanel(clock)
        // Swallow taps on the panel so they do not reach the scrim.
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) { content() }
}

// ---- Bottom sheet ----------------------------------------------------------------------------------

/**
 * The state of a glass [ModalBottomSheet], with Material 3's `SheetState` calls: [show], [hide],
 * [isVisible], [currentValue], [targetValue].
 */
@Stable
class SheetState internal constructor(
    internal val skipPartiallyExpanded: Boolean,
    internal val confirmValueChange: (SheetValue) -> Boolean,
) {
    /** 0 hidden, 1 fully expanded; the partially expanded stop lies at [partialProgress]. Where the sheet is drawn is [shown]. */
    internal val progress = Animatable(0f)

    /** What the stop was when the way to it began; NaN while the sheet is not on that way. */
    private var stopAtStart by mutableFloatStateOf(Float.NaN)

    /**
     * [progress] as it is drawn. Content that changes height on the way to the partial stop moves that stop; measured in the present one the
     * sheet's upper edge goes on as if nothing had happened, for at a stop it is in the middle of the window whatever the height.
     */
    internal val shown: Float get() = if (stopAtStart.isNaN()) progress.value else (progress.value * partialProgress / stopAtStart).coerceIn(0f, 1f)

    /** Puts the sheet at [to], or where it is drawn now, and ends the way it was on. */
    internal suspend fun place(to: (shown: Float) -> Float = { it }) {
        // Only once the animation before it has let go: until then the sheet is where that one says.
        progress.snapTo(to(shown))
        stopAtStart = Float.NaN
    }

    /**
     * Where the partially expanded stop is, as [progress]: the sheet showing half the window, iOS's
     * medium detent. 1 when the sheet is no taller than that (as in Material, the stop is then the
     * expanded one). The sheet sets it once it has measured itself and the window.
     */
    internal var partialProgress by mutableFloatStateOf(1f)

    /** Whether this sheet has a partially expanded stop distinct from the expanded one. */
    val hasPartiallyExpandedState: Boolean get() = !skipPartiallyExpanded && partialProgress < .999f
    val hasExpandedState: Boolean get() = true

    var targetValue by mutableStateOf(SheetValue.Hidden); private set
    val currentValue: SheetValue get() = when {
        shown <= 0f -> SheetValue.Hidden
        hasPartiallyExpandedState && shown < (partialProgress + 1f) / 2f -> SheetValue.PartiallyExpanded
        else -> SheetValue.Expanded
    }
    val isVisible: Boolean get() = shown > 0f || targetValue != SheetValue.Hidden

    private suspend fun settle(value: SheetValue) {
        if (!confirmValueChange(value)) return
        targetValue = value
        val speed = progress.velocity * if (stopAtStart.isNaN()) 1f else partialProgress / stopAtStart
        place()
        val to = when (value) {
            SheetValue.Hidden -> 0f
            SheetValue.PartiallyExpanded -> partialProgress
            SheetValue.Expanded -> 1f
        }
        if (value == SheetValue.PartiallyExpanded) stopAtStart = to
        // A spring ends within its threshold of the target and is set there: a hundredth, the default, was a jump of 6 px on a sheet of 780 dp.
        progress.animateTo(to, SteadySpec(if (value == SheetValue.Hidden) spring(dampingRatio = 1f, stiffness = 500f, visibilityThreshold = .0005f)
        else spring(dampingRatio = .85f, stiffness = 380f, visibilityThreshold = .0005f)), initialVelocity = speed)
        place()
    }

    /** Shows the sheet at its partially expanded stop, or expanded when it has none. */
    suspend fun show() = settle(if (hasPartiallyExpandedState) SheetValue.PartiallyExpanded else SheetValue.Expanded)

    suspend fun hide() = settle(SheetValue.Hidden)

    suspend fun expand() = settle(SheetValue.Expanded)

    /** Moves to the partially expanded stop. As in Material, a sheet that skips it cannot. */
    suspend fun partialExpand() {
        check(!skipPartiallyExpanded) { "This sheet skips the partially expanded state" }
        settle(if (hasPartiallyExpandedState) SheetValue.PartiallyExpanded else SheetValue.Expanded)
    }

    /** Where a drag released at [velocity] (px/s, positive downward) comes to rest. */
    internal fun restingValue(velocity: Float): SheetValue {
        val p = shown
        val partial = hasPartiallyExpandedState
        return when {
            velocity > 1200f -> if (partial && p > partialProgress + .02f) SheetValue.PartiallyExpanded else SheetValue.Hidden
            velocity < -1200f -> SheetValue.Expanded
            partial && p < partialProgress * .6f -> SheetValue.Hidden
            !partial && p < .7f -> SheetValue.Hidden
            partial && p < (partialProgress + 1f) / 2f -> SheetValue.PartiallyExpanded
            else -> SheetValue.Expanded
        }
    }
}

/** A [SheetState] for a glass [ModalBottomSheet], as Material 3's `rememberModalBottomSheetState`. */
@Composable
fun rememberModalBottomSheetState(
    skipPartiallyExpanded: Boolean = false,
    confirmValueChange: (SheetValue) -> Boolean = { true },
): SheetState = remember { SheetState(skipPartiallyExpanded, confirmValueChange) }

/**
 * Material 3's `ModalBottomSheet` as an iOS sheet: a floating glass panel inset from the screen's
 * edges, over a light scrim, in the app's window. Drag it down or tap the scrim to dismiss. When its content gets another height
 * the panel grows or shrinks to it. Pressed glass is larger than its place: in a scrolling [content] keep some of the padding
 * inside the scroll, or its edge cuts a pressed button there. It draws
 * [GlassMaterialDefaults.sheet], measured on iOS 27's share sheet; pass [GlassMaterialDefaults.panel] for the
 * card-like look before 2.0.0. iOS draws no scrim behind the share sheet (measured); this one keeps its scrim.
 */
@Composable
fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    sheetMaxWidth: Dp = 640.dp,
    shape: Shape = RoundedCornerShape(38.dp),
    glass: Glass = GlassMaterialDefaults.sheet,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    scrimColor: Color = Scrim,
    dragHandle: @Composable (() -> Unit)? = { DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) },
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    var height by remember { mutableIntStateOf(0) }
    var window by remember { mutableIntStateOf(0) }
    var dragged by remember { mutableStateOf(false) }
    // The partial stop shows half the window: the sheet's top at the window's middle. Set as soon
    // as both are measured, before the sheet is first shown.
    fun measured() {
        if (height > 0 && window > 0) {
            val partialOffset = (height - window / 2f).coerceAtLeast(0f)
            sheetState.partialProgress = (1f - partialOffset / (height + 64f)).coerceIn(0f, 1f)
            // Half raised, it goes on showing half the window while its content changes height.
            if (sheetState.targetValue == SheetValue.PartiallyExpanded && sheetState.isVisible && !sheetState.progress.isRunning && !dragged)
                scope.launch { sheetState.place { sheetState.partialProgress } }
        }
    }
    LaunchedEffect(sheetState) {
        snapshotFlow { height > 0 && window > 0 }.first { it }
        sheetState.show()
    }
    val dismiss: () -> Unit = { scope.launch { sheetState.hide(); onDismissRequest() } }
    val currentDismiss by rememberUpdatedState(dismiss)
    GlassOverlay {
        DismissOnBack { dismiss() }
        Box(Modifier.fillMaxSize().onSizeChanged { window = it.height; measured() }.graphicsLayer { alpha = sheetState.shown }.background(scrimColor)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = dismiss))
        Column(
            modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = sheetMaxWidth)
                .fillMaxWidth()
                .windowInsetsPadding(contentWindowInsets())
                .padding(8.dp)
                .onSizeChanged { height = it.height.coerceAtLeast(1); measured() }
                .offset { IntOffset(0, ((1f - sheetState.shown) * (height + 64)).roundToInt()) }
                .pointerInput(sheetState) {
                    sheetDrags(isUp = { sheetState.shown > .999f }, onDrag = { delta ->
                        dragged = true
                        scope.launch { sheetState.place { (it - delta / (height + 64f)).coerceIn(0f, 1f) } }
                    }) { velocity ->
                        dragged = false
                        when (sheetState.restingValue(velocity)) {
                            SheetValue.Hidden -> currentDismiss()
                            SheetValue.PartiallyExpanded -> scope.launch { sheetState.partialExpand() }
                            SheetValue.Expanded -> scope.launch { sheetState.expand() }
                        }
                    }
                }
                .glassEffect(glass, shape)
                .heightWithoutJumps(shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(bottom = 16.dp),
        ) {
            dragHandle?.let { Box(Modifier.align(Alignment.CenterHorizontally)) { it() } }
            OnGlassPanel { InkInPlace(contentColor) { content() } }
        }
    }
}

/** The sheet's grabber, as iOS draws it. */
@Composable
fun DragHandle(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = .3f)) =
    Box(modifier.padding(vertical = 10.dp).size(36.dp, 5.dp).background(color, CapsuleShape))

// ---- Menus -----------------------------------------------------------------------------------------

/** Kept free at the window's edges: the iOS 27 menus in the recordings stand 36 px of 3x from the screen's edge or further in. */
private val MenuMargin = 12.dp

/** iOS's menus are as wide whatever they hold: 250 pt on every iPhone (375 to 440 pt), also on its side, and 224 pt on an iPad mini and a 13-inch iPad (iOS 26.4, 28 December). Where between 440 and 744 pt it changes was not measured. */
@Composable
private fun menuWidth(): Dp {
    val window = LocalWindowInfo.current.containerSize
    return if (with(LocalDensity.current) { minOf(window.width, window.height).toDp() } < 600.dp) 250.dp else 224.dp
}

/** Measured on the pull-down menu of iOS 27.4, twice: its corner reads 31.1 to 31.6 pt and 32 pt. (27.0's read about 33; we drew 34.) */
internal val GlassMenuCorner = 32.dp

/**
 * Material 3's `DropdownMenu` as an iOS menu: a glass panel that covers its anchor (the layout it is
 * placed in, as Material's), in the app's window. Its top is [offset]'s height below the anchor's top, starting at the anchor's start;
 * with no room downward its bottom is that far above the anchor's bottom instead. Before 2.0.0 it stood below the anchor, as
 * Material's does: an app that wants that, under a text field for one, passes the anchor's height in [offset].
 * A finger can go down on an item and slide to another: lifting picks it. Tap outside to dismiss. It is 250 dp wide in a phone's window, upright or on its side, and
 * 224 dp where the shorter side is 600 dp or more; a width in [modifier] replaces that. The panel is
 * [GlassMaterialDefaults.menu] (blurrier and more opaque than a card); pass [GlassMaterialDefaults.panel]
 * for the look before 2.0.0. It opens and closes as iOS 27's: out of its anchor, and away about its own middle.
 */
@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    shape: Shape = RoundedCornerShape(GlassMenuCorner),
    glass: Glass = GlassMaterialDefaults.menu,
    content: @Composable ColumnScope.() -> Unit,
) {
    var anchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val place = remember { ButtonPlace() }
    // Where the anchor (this call's parent) is, in the window.
    Layout(Modifier.onGloballyPositioned { c -> place.at = c; c.parentLayoutCoordinates?.let { anchor = it.boundsInRoot() } }) { _, _ -> layout(0, 0) {} }
    if (!expanded) return
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    GlassOverlay {
        val motion = rememberMenuMotion()
        val body = remember(motion, shape) { motion.shape(shape) }
        val rows = remember { MenuRows() }
        TakesFinger(rows, { anchor }, { place.at })
        val scroll = rememberScrollState()
        val dark = MaterialTheme.colorScheme.isDark
        DismissOnBack { onDismissRequest() }
        Box(Modifier.fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismissRequest))
        PlacedInWindow({ origin, window, size ->
            anchor?.let { anchor ->
                with(density) {
                    // Over the anchor, as iOS 27.4's pull-down menu (its top is the button's), starting at its start; where that
                    // would leave the window, ending at its end, and growing upward from its bottom, then kept inside.
                    val dx = offset.x.toPx(); val dy = offset.y.toPx()
                    val left = anchor.left - origin.x; val right = anchor.right - origin.x
                    // Measured from the window's start, as `offset` is.
                    val start = if (rtl) window.width - right else left
                    val end = if (rtl) window.width - left else right
                    var x = start + dx
                    if (x + size.width > window.width) x = end - size.width - dx
                    var y = anchor.top - origin.y + dy
                    val above = y + size.height > window.height
                    if (above) y = anchor.bottom - origin.y - size.height - dy
                    motion.comesFrom(anchor.center.x - origin.x, above)
                    IntOffset((if (rtl) window.width - x - size.width else x).roundToInt(), y.roundToInt())
                }
            }
        }, margin = MenuMargin, placing = { at, size -> motion.standsAt(at.x + size.width / 2f) }) {
            Column(
                modifier
                    .width(menuWidth())
                    .leavingAs(MenuExit, ShadowRoom)
                    .then(with(motion) { Modifier.body() })
                    .glassEffect(glass, body)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .then(with(motion) { Modifier.content(body) })
                    .slidesOverItems(rows, scroll)
                    .rowLight(rows, scroll, dark)
                    .padding(vertical = MenuEndPadding)
                    // A menu with nothing to scroll leaves the drag to the finger that slides over its items.
                    .verticalScroll(scroll, enabled = scroll.maxValue > 0),
            ) { CompositionLocalProvider(LocalMenuRows provides rows) { OnGlassPanel { InkInPlace { content() } } } }
        }
    }
}

/** The room an item's words have in the menu. The row under a finger is lit from 10 dp in, a capsule: at Material's 12 dp the words would stand in its round end. */
private val GlassMenuItemPadding = PaddingValues(start = 28.dp, end = 20.dp)

/**
 * Material 3's `DropdownMenuItem`, inside a glass [DropdownMenu]. Its words are `bodyLarge` without its extra letter spacing, about as large as an iOS menu's, and stand further in than
 * Material's, clear of the light under a finger; [contentPadding] moves them.
 */
@Composable
fun DropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    colors: MenuItemColors = MenuDefaults.itemColors(),
    contentPadding: PaddingValues = GlassMenuItemPadding,
    interactionSource: MutableInteractionSource? = null,
) {
    val rows = LocalMenuRows.current
    var placed = modifier
    val source = interactionSource ?: remember { MutableInteractionSource() }
    if (rows != null) {
        val row = remember { MenuRow() }
        // Read here, not in the effect: only what the composition reads composes it again.
        val hovered = source.collectIsHoveredAsState().value
        val focused = source.collectIsFocusedAsState().value
        SideEffect { row.enabled = enabled; row.onClick = onClick; row.hovered = hovered; row.focused = focused }
        DisposableEffect(rows) { rows.rows += row; onDispose { rows.rows -= row } }
        placed = modifier.onGloballyPositioned { row.at = it }.focusProperties { if (rows.touching) canFocus = false }
    }
    val item: @Composable () -> Unit = {
        M3DropdownMenuItem(text = { ProvideTextStyle(MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp)) { InkOnGlass(content = text) } }, onClick = onClick, modifier = placed, leadingIcon = inkOnGlass(true, leadingIcon),
            trailingIcon = inkOnGlass(true, trailingIcon), enabled = enabled, colors = colors, contentPadding = contentPadding,
            interactionSource = source)
    }
    if (rows != null) WithoutOwnShade(item) else item()
}
