package com.wexpa.liquidglass.sample

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wexpa.liquidglass.material3.Card
import com.wexpa.liquidglass.material3.IconButton
import com.wexpa.liquidglass.material3.PlainTooltip
import com.wexpa.liquidglass.material3.TooltipBox
import kotlin.math.abs
import kotlinx.coroutines.launch

private val TextColumnWidth = 330.dp
private val ShortTextColumnWidth = 280.dp

/** The tab bar and its search button never grow wider than this. */
internal val TabBarWidth = 400.dp

/** One planet per page. The text and the card move with the swipe, the planet behind them more slowly. */
@Composable
internal fun PlanetsPage(state: PlanetsState, pager: PagerState, dark: Boolean, reduceMotion: Boolean, bottomBar: Dp) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val focus = remember { FocusRequester() }
    val layouts = remember { mutableStateMapOf<Planet, PageLayout>() }
    val still by rememberUpdatedState(reduceMotion)
    fun turnTo(page: Int) {
        val target = page.coerceIn(0, Planet.entries.lastIndex)
        scope.launch { if (still) pager.scrollToPage(target) else pager.animateScrollToPage(target) }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val beside = maxWidth > maxHeight && maxWidth >= 560.dp
        val large = minOf(maxWidth, maxHeight) >= 600.dp
        SideEffect { state.beside = beside }
        val nameSize = if (large) 92.sp else 44.sp
        val direction = LocalLayoutDirection.current
        val start = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues().calculateStartPadding(direction) +
            if (beside && large) 64.dp else if (beside) 24.dp else 0.dp
        PlanetStage(pager, dark, { state.zoom }, reduceMotion, beside, with(density) { bottomBar.toPx() },
            with(density) { TabBarWidth.toPx() }, Modifier.fillMaxSize().testTag("planet-stage")) { layouts[it] ?: PageLayout() }
        HorizontalPager(pager, Modifier.fillMaxSize().testTag("planets")
            .mousePaging(pager, ::turnTo)
            .onKeyEvent {
                val forward = if (direction == LayoutDirection.Rtl) Key.DirectionLeft else Key.DirectionRight
                val back = if (direction == LayoutDirection.Rtl) Key.DirectionRight else Key.DirectionLeft
                if (it.type != KeyEventType.KeyDown || it.key != forward && it.key != back) return@onKeyEvent false
                turnTo(pager.targetPage + if (it.key == forward) 1 else -1)
                true
            }
            .focusRequester(focus).focusable(),
        ) { index ->
            val planet = Planet.entries[index]
            val page = remember(direction) { PageCoordinates(direction == LayoutDirection.Rtl) }
            fun measured(change: PageLayout.() -> PageLayout) { layouts[planet] = (layouts[planet] ?: PageLayout()).change() }
            val name = Modifier.onGloballyPositioned { c -> page.boundsOf(c)?.let { measured { copy(name = it) } } }
            val place = Modifier.onGloballyPositioned { c -> page.boundsOf(c)?.let { measured { copy(place = it) } } }
            val card = Modifier.onGloballyPositioned { c -> page.boundsOf(c)?.let { measured { copy(card = it) } } }
            val openSheet = { state.sheetMoons = false; state.sheet = true }
            if (beside) BoxWithConstraints(Modifier.fillMaxSize().onPlaced { page.page = it }) {
                // One group in the middle of the height; it scrolls when a large font makes it taller than the window.
                Column(
                    Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        .padding(start = start, top = if (large) bottomBar + 8.dp else 16.dp, bottom = bottomBar + 8.dp)
                        .widthIn(max = if (large) TextColumnWidth else ShortTextColumnWidth),
                    verticalArrangement = Arrangement.Center,
                ) {
                    PlanetName(planet, nameSize, Modifier.goneInSearch(state).fillMaxWidth().padding(bottom = if (large) 40.dp else 16.dp), name, place)
                    HighlightCard(planet, card, openSheet)
                }
            } else Box(Modifier.fillMaxSize().onPlaced { page.page = it }) {
                PlanetName(planet, nameSize, Modifier.goneInSearch(state).fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(start = 24.dp, end = 80.dp, top = 24.dp), name, place)
                Box(Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = bottomBar + 8.dp).widthIn(max = 480.dp)) {
                    HighlightCard(planet, card, openSheet)
                }
            }
        }
        // In here, because the pager is composed during layout: beside the box this ran before there was anything to focus,
        // and the arrow keys did nothing until the first click.
        LaunchedEffect(state.sheet, state.searching) {
            if (state.sheet || state.searching) return@LaunchedEffect
            withFrameNanos { }
            runCatching { focus.requestFocus() }
        }
        val current = Planet.entries[pager.currentPage]
        if (!state.searching) SaveButton(current, current in state.saved, Modifier.align(Alignment.TopEnd)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))
            .padding(if (beside && large) 40.dp else 24.dp)) { state.toggleSaved(current) }
    }
}

/** A page's own coordinates, so that its texts are measured in it wherever a swipe has moved it. */
private class PageCoordinates(private val rtl: Boolean) {
    var page: LayoutCoordinates? = null

    /** [child]'s bounds from the page's start side, or null while either is off the screen. */
    fun boundsOf(child: LayoutCoordinates): Rect? {
        val page = page?.takeIf { it.isAttached && child.isAttached } ?: return null
        val b = page.localBoundingBoxOf(child, clipBounds = false)
        return if (rtl) Rect(page.size.width - b.right, b.top, page.size.width - b.left, b.bottom) else b
    }
}

@Composable
private fun PlanetName(planet: Planet, size: TextUnit, modifier: Modifier, name: Modifier, place: Modifier) = Column(modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    // The name shrinks rather than breaks: at a font scale of 2 "Mercury" is wider than a phone.
    BasicText(planet.title, name.semantics { heading() }.testTag("name-${planet.name}"),
        style = TextStyle(ink, fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = size, stepSize = 1.sp))
    Text(planet.place, place.testTag("place-${planet.name}"), color = ink.copy(alpha = .82f),
        fontSize = if (size > 60.sp) 20.sp else 16.sp)
}

/** The planet's highlight on glass; a tap opens its figures and moons. */
@Composable
private fun HighlightCard(planet: Planet, modifier: Modifier, onClick: () -> Unit) =
    Card(onClick, modifier.fillMaxWidth().testTag("card-${planet.name}"), shape = RoundedCornerShape(28.dp)) {
        Row(Modifier.heightIn(min = 84.dp).padding(horizontal = 24.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(planet.highlight, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(planet.detail, fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(PlanetIcons.Forward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

/** The heart, with its name in a glass tooltip on hover or a long press. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveButton(planet: Planet, saved: Boolean, modifier: Modifier, safe: WindowInsets = WindowInsets.safeDrawing, onClick: () -> Unit) = Box(modifier, Alignment.Center) {
    val label = if (saved) "Remove ${planet.title} from saved" else "Save ${planet.title}"
    val click by rememberUpdatedState(onClick)
    // A finger has 48 dp, the button is 44: over the pager, which takes every touch that is not on the button itself, the rest needs a place of its own.
    Box(Modifier.matchParentSize().requiredSize(48.dp).pointerInput(Unit) { detectTapGestures { click() } })
    TooltipBox(tooltipPosition(safe), { PlainTooltip { Text(label) } }, rememberTooltipState()) {
        IconButton(onClick, Modifier.testTag("save")) {
            Icon(if (saved) PlanetIcons.Saved else PlanetIcons.Unsaved, label,
                tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * Paging with a mouse, which a pager leaves to its host: drag a page, or turn one per notch of the wheel. A finger's
 * drag is taken by the pager inside before it reaches this one.
 */
@Composable
private fun Modifier.mousePaging(pager: PagerState, turnTo: (Int) -> Unit): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val drag = rememberDraggableState { pager.dispatchRawDelta(if (rtl) it else -it) }
    val origin = remember { intArrayOf(0) }
    val turn by rememberUpdatedState(turnTo)
    return draggable(drag, Orientation.Horizontal, onDragStarted = { origin[0] = pager.currentPage }, onDragStopped = { velocity ->
        val speed = if (rtl) velocity else -velocity
        turn(if (abs(speed) > 400f) origin[0] + (if (speed > 0) 1 else -1) else pager.currentPage)
    }).pointerInput(pager) {
        awaitPointerEventScope {
            var last = 0L
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull() ?: continue
                if (event.type != PointerEventType.Scroll || change.isConsumed) continue
                val delta = change.scrollDelta.y
                // A trackpad sends one swipe as many small events: the first turns the page, the rest are part of it.
                val fresh = change.uptimeMillis - last > 180
                last = change.uptimeMillis
                if (abs(delta) < .01f || abs(change.scrollDelta.x) > abs(delta)) continue
                change.consume()
                if (fresh && !pager.isScrollInProgress) turn(pager.currentPage + if (delta > 0) 1 else -1)
            }
        }
    }
}
