package com.wexpa.liquidglass.sample

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupPositionProvider
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassScrollEdge
import com.wexpa.liquidglass.material3.AlertDialog
import com.wexpa.liquidglass.material3.Button
import com.wexpa.liquidglass.material3.DropdownMenu
import com.wexpa.liquidglass.material3.DropdownMenuItem
import com.wexpa.liquidglass.material3.FilterChip
import com.wexpa.liquidglass.material3.GlassMaterialDefaults
import com.wexpa.liquidglass.material3.IconButton
import com.wexpa.liquidglass.material3.PlainTooltip
import com.wexpa.liquidglass.material3.Slider
import com.wexpa.liquidglass.material3.Switch
import com.wexpa.liquidglass.material3.TextButton
import com.wexpa.liquidglass.material3.TooltipBox
import com.wexpa.liquidglass.material3.opensMenu

/** Every moon, or one planet's. A row opens its planet with the moons on the sheet. */
@Composable
internal fun MoonsScreen(state: PlanetsState, dark: Boolean, padding: PaddingValues, startScroll: Dp, onSwitchScreen: () -> Unit,
                         onOpen: (Planet) -> Unit) {
    val rows = Planet.entries.filter { state.moonsOf == null || state.moonsOf == it }.flatMap { p -> p.moons.map { p to it } }
    val chips = rememberScrollState()
    ListPage("Moons", state, dark, padding, startScroll, onSwitchScreen) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            KeptInList()
            if (state.searching) Spacer(Modifier.height(56.dp)) else Row(Modifier.toEdges(ListMargin).horizontalScroll(chips).padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                Arrangement.spacedBy(8.dp)) {
                (listOf(null) + Planet.entries.filter { it.moons.isNotEmpty() }).forEach { planet ->
                    FilterChip(state.moonsOf == planet, { state.moonsOf = planet }, { ButtonWord(planet?.title ?: "All") },
                        Modifier.heightIn(min = ButtonHeight).testTag("chip-${planet?.name ?: "All"}"),
                        glass = if (state.moonsOf == planet) GlassMaterialDefaults.prominent() else GlassMaterialDefaults.regular)
                }
            }
        }
        items(rows, key = { (_, moon) -> moon.name }) { (planet, moon) ->
            ListRow({ MoonDisc(moon, dark) }, moon.name, "Moon of ${planet.title}", Modifier.testTag("moon-${moon.name}"), { onOpen(planet) }) {
                Text(kilometres(moon.diameterKm), fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The planets the user kept, or how to keep one. */
@Composable
internal fun SavedScreen(state: PlanetsState, dark: Boolean, padding: PaddingValues, onSwitchScreen: () -> Unit, onOpen: (Planet) -> Unit) =
    ListPage("Saved", state, dark, padding, 0.dp, onSwitchScreen) {
        if (state.saved.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth().padding(top = 96.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                Icon(PlanetIcons.Unsaved, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Nothing saved yet", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("Tap the heart on a planet and it is kept here.", Modifier.widthIn(max = 280.dp).padding(bottom = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.5.sp, textAlign = TextAlign.Center)
                Button({ state.tab = PlanetsTab.Planets }, glass = GlassMaterialDefaults.prominent(), contentPadding = WordPadding) { ButtonWord("Browse planets") }
            }
        }
        items(state.saved, key = { it.name }) { planet ->
            ListRow({ PlanetDisc(planet, dark) }, planet.title, planet.place, Modifier.testTag("saved-${planet.name}"), { onOpen(planet) }) {
                IconButton({ state.toggleSaved(planet) }, Modifier.size(48.dp), glass = Glass.Identity) {
                    Icon(PlanetIcons.Saved, "Remove ${planet.title} from saved", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

private val ListMargin = 16.dp

/** Keeps the list item it stands in while that is scrolled away. A row of glass chips takes several frames to build, and would be built each time it comes back. */
@Composable
private fun KeptInList() {
    val item = LocalPinnableContainer.current
    DisposableEffect(item) {
        val held = item?.pin()
        onDispose { held?.release() }
    }
}

/** Widens a scrolling row by the list's [margin] on both sides, so it runs to the screen's edges instead of being cut short of them. */
private fun Modifier.toEdges(margin: Dp) = layout { measurable, constraints ->
    val extra = margin.roundToPx()
    val width = constraints.maxWidth + extra * 2
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

/** A list under a large title and the settings button, over the app's ground. It scrolls under the bar's glass. */
@Composable
private fun ListPage(title: String, state: PlanetsState, dark: Boolean, padding: PaddingValues, startScroll: Dp,
                     onSwitchScreen: () -> Unit, content: LazyGridScope.() -> Unit) {
    val stars = remember { starField(41) }
    val density = LocalDensity.current
    val grid = rememberLazyGridState(initialFirstVisibleItemScrollOffset = with(density) { startScroll.roundToPx() })
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val ramp = with(density) { 24.dp.toPx() }
    if (dark) Canvas(Modifier.fillMaxSize()) { drawStars(stars) }
    LazyVerticalGrid(
        GridCells.Adaptive(300.dp),
        Modifier.fillMaxSize().testTag("list").drawWithContent {
            drawContent()
            // Short: the last row stops above it, or a list too short to scroll would keep a row washed out.
            drawBarVeil(dark, padding.calculateBottomPadding().toPx(), 16.dp.toPx())
        }.glassScrollEdge(planetGround(dark), height = safe.calculateTopPadding() + 24.dp, inverted = false,
            topIntensity = { if (grid.firstVisibleItemIndex > 0) 1f else (grid.firstVisibleItemScrollOffset / ramp).coerceAtMost(1f) },
            bottomIntensity = { 0f }),
        grid,
        contentPadding = PaddingValues(start = safe.calculateStartPadding(direction) + ListMargin, end = safe.calculateEndPadding(direction) + ListMargin,
            top = safe.calculateTopPadding() + 24.dp, bottom = padding.calculateBottomPadding() + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).goneInSearch(state).semantics { heading() }, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold)
                if (state.searching) Spacer(Modifier.size(ButtonHeight)) else SettingsMenu(state, dark, onSwitchScreen)
            }
        }
        content()
    }
}

/**
 * Fades a page's title out while the search lies over it: half of it would show between the field and the results.
 * Glass takes no alpha from its parent, so the glass beside the title is left out instead.
 */
@Composable
internal fun Modifier.goneInSearch(state: PlanetsState): Modifier {
    val alpha by animateFloatAsState(if (state.searching) 0f else 1f, tween(PictureFadeMillis))
    return graphicsLayer { this.alpha = alpha }
}

/**
 * Places a tooltip [gap] px above its button, or below it where that would leave the [safe] area. Material's own rule
 * knows the window's edges only, and put it on the status bar.
 */
internal class TooltipPosition(private val safe: IntRect, private val gap: Int, private val margin: Int) : PopupPositionProvider {
    /** [safe] holds the insets from the window's four edges. */
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val first = safe.left + margin
        val last = windowSize.width - safe.right - margin - popupContentSize.width
        val above = anchorBounds.top - gap - popupContentSize.height
        return IntOffset((anchorBounds.center.x - popupContentSize.width / 2).coerceIn(first, last.coerceAtLeast(first)),
            if (above >= safe.top) above else anchorBounds.bottom + gap)
    }
}

/** The app's one place for a tooltip. The gap is wide because a pressed glass button grows by about 8 dp. */
@Composable
internal fun tooltipPosition(insets: WindowInsets = WindowInsets.safeDrawing): PopupPositionProvider {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val safe = IntRect(insets.getLeft(density, direction), insets.getTop(density), insets.getRight(density, direction), insets.getBottom(density))
    return remember(safe, density) { with(density) { TooltipPosition(safe, 12.dp.roundToPx(), 8.dp.roundToPx()) } }
}

/** As high as iOS 27.4's buttons, round ones and those with a word. */
internal val ButtonHeight = 44.dp

/** Beside a button's word: iOS 27.4's 17 pt, measured. */
internal val WordPadding = PaddingValues(horizontal = 17.dp)

/** A button's word as iOS 27.4 sets it: 17 pt, from its capitals of 12.0 pt (measured). */
@Composable
internal fun ButtonWord(text: String) = Text(text, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 0.sp)

/** What a pressed row lights up in: round, as all that lies around it. */
internal val RowShape = RoundedCornerShape(24.dp)

/** A picture, two lines and what stands at the end: the row of every list in the app. */
@Composable
internal fun ListRow(picture: @Composable () -> Unit, title: String, subtitle: String, modifier: Modifier = Modifier,
                     onClick: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) =
    Row(modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(RowShape).clickable(role = Role.Button, onClick = onClick) else Modifier)
        .heightIn(min = 72.dp).padding(horizontal = 8.dp, vertical = 8.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        picture()
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }

@Composable
internal fun PlanetDisc(planet: Planet, dark: Boolean, tint: Color? = null, size: Dp = 48.dp) = Box(Modifier.size(size)) {
    rememberPlanetPicture(planet.smallPicture(dark))?.let { picture ->
        Image(picture, null, Modifier.fillMaxSize(), colorFilter = tint?.let { ColorFilter.tint(it, BlendMode.Modulate) })
    }
}

/** Mercury's cratered disc in [moon]'s colour: the moons have no pictures of their own. */
@Composable
internal fun MoonDisc(moon: Moon, dark: Boolean, size: Dp = 48.dp) = PlanetDisc(Planet.Mercury, dark, when (moon.name) {
    "Io" -> Color(0xFFFFE27A)
    "Titan" -> Color(0xFFFFC35C)
    "Phobos", "Deimos", "Callisto" -> Color(0xFFD2BDAB)
    "Triton", "Oberon", "Titania" -> Color(0xFFF6DCD4)
    "Europa", "Enceladus" -> Color(0xFFF4FAFF)
    else -> Color.White
}, size)

/** The settings button and its menu: the theme, how clear the glass is, the saved planets and the way to Atlas Studio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsMenu(state: PlanetsState, dark: Boolean, onSwitchScreen: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    Box {
        TooltipBox(tooltipPosition(), { PlainTooltip { Text("Settings") } }, rememberTooltipState()) {
            // The menu lies over its button and takes its place, as on iOS; its corner is rounder than the button, which would show past it.
            IconButton({ open = true }, Modifier.testTag("settings").opensMenu { open = true }, glass = if (open) Glass.Identity else GlassMaterialDefaults.regular) {
                Icon(PlanetIcons.Settings, "Settings", Modifier.alpha(if (open) 0f else 1f))
            }
        }
        DropdownMenu(open, { open = false }) {
            MenuSwitch("Dark theme", dark) { state.darkChoice = it }
            MenuSwitch("Match system", state.darkChoice == null) { state.darkChoice = if (it) null else dark }
            MenuSlider("Clear glass", state.clarity, "clarity") { state.clarity = it }
            DropdownMenuItem({ Text("Clear saved planets") }, { open = false; clearing = true }, enabled = state.saved.isNotEmpty())
            DropdownMenuItem({ Text("Atlas Studio") }, { open = false; onSwitchScreen() })
        }
    }
    if (clearing) AlertDialog(
        onDismissRequest = { clearing = false },
        confirmButton = { TextButton({ state.saved.clear(); clearing = false }) { Text("Clear") } },
        dismissButton = { TextButton({ clearing = false }) { Text("Cancel") } },
        title = { Text("Clear saved planets?") },
        text = { Text("The planets stay in the app. Only your saved list is emptied.") },
    )
}

/** A menu row with a slider from none to all of [label], far enough from it for the held bubble. The menu and all the glass behind it change while it moves. */
@Composable
private fun MenuSlider(label: String, value: Float, tag: String, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 28.dp, end = 20.dp, top = 4.dp, bottom = 4.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp))
        Slider(value, onChange, Modifier.weight(1f).semantics { contentDescription = label }.testTag(tag))
    }
}

/** A menu row that is one switch to a screen reader and to a tap anywhere on it; the press shows on the switch's glass knob, which a finger can also carry across. */
@Composable
private fun MenuSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth().toggleable(checked, touch, null, role = Role.Switch, onValueChange = onChange)
        .heightIn(min = 48.dp).padding(start = 28.dp, end = 20.dp, top = 4.dp, bottom = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp))
        Switch(checked, onChange, Modifier.clearAndSetSemantics { }, interactionSource = touch)
    }
}
