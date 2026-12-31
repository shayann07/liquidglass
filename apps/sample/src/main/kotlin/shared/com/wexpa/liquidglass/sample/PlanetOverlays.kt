package com.wexpa.liquidglass.sample

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassOverlay
import com.wexpa.liquidglass.material3.Button
import com.wexpa.liquidglass.material3.GlassMaterialDefaults
import com.wexpa.liquidglass.material3.ModalBottomSheet
import com.wexpa.liquidglass.material3.SearchBar
import com.wexpa.liquidglass.material3.SegmentedButton
import com.wexpa.liquidglass.material3.SegmentedButtonDefaults
import com.wexpa.liquidglass.material3.SingleChoiceSegmentedButtonRow
import com.wexpa.liquidglass.material3.Slider
import com.wexpa.liquidglass.material3.TextButton
import com.wexpa.liquidglass.material3.rememberModalBottomSheetState
import kotlinx.coroutines.delay

/**
 * The planet stays bright above the dark sheet for the zoom slider, and dark behind its text and its white labels. The page was dimmed under the sheet
 * for that, which had it and all the glass on it drawn anew in every frame of the slide. This is the sheet's material with that dimming in its own tint;
 * without the tone curve, which lifts the middle greys of a page that is not dimmed, and with less lift: a selected segment on it is a third white, and its
 * label stays white up to a grey of 119 there.
 */
private val DarkSheet: Glass = GlassMaterialDefaults.sheet.let { sheet ->
    Glass(checkNotNull(sheet.style(dark = true)).copy(tint = planetGround(dark = true).copy(alpha = .92f), tintLift = 38f / 255f, toneCurve = 0f), light = sheet.light(dark = true))
}

/** How far the sheet follows the menu's slider: it is full of words, and clearer than this they stand on whatever lies behind it. Authored. */
private const val SheetClarity = .4f

/** [DarkSheet] in regular glass, and by [clarity] on its way to the clear sheet the components draw by themselves. */
private fun darkSheet(clarity: Float): Glass {
    if (clarity <= 0f) return DarkSheet
    val clear = checkNotNull(GlassMaterialDefaults.sheet.clarity(clarity).style(dark = true))
    val own = checkNotNull(DarkSheet.style(dark = true))
    return Glass(clear.copy(tint = lerp(own.tint, clear.tint, clarity), tintLift = own.tintLift + (clear.tintLift - own.tintLift) * clarity,
        toneCurve = clear.toneCurve * clarity), light = DarkSheet.light(dark = true))
}

/** [planet]'s figures and moons. The planet stays in sight above the sheet, so the zoom slider shows what it does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanetSheet(state: PlanetsState, planet: Planet, dark: Boolean, onAllMoons: () -> Unit) =
    ModalBottomSheet(onDismissRequest = { state.sheet = false }, Modifier.statusBarsPadding().testTag("sheet"),
        // Half raised, a phone on its side would show the title and one row, with the buttons below the screen.
        rememberModalBottomSheetState(skipPartiallyExpanded = true),
        glass = remember(state.clarity, dark) {
            val clear = state.clarity * SheetClarity
            if (dark) darkSheet(clear) else GlassMaterialDefaults.sheet.clarity(clear)
        }) {
        val scroll = rememberScrollState()
        // Only while there is more to see: otherwise a drag anywhere on the sheet closes it.
        Column(Modifier.roomAround(PressRoom).verticalScroll(scroll, enabled = scroll.maxValue > 0).padding(horizontal = 24.dp, vertical = PressRoom),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // What stays is above what changes: the sheet grows and shrinks at its lower end, and nothing there has to move out of the way.
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Text(planet.title, Modifier.weight(1f).semantics { heading() }, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold)
                Button({ state.toggleSaved(planet) }, Modifier.semantics { contentDescription = if (planet in state.saved) "Unsave ${planet.title}" else "Save ${planet.title}" },
                    glass = GlassMaterialDefaults.prominent(), contentPadding = WordPadding) { ButtonWord(if (planet in state.saved) "Unsave" else "Save") }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(32.dp), Alignment.CenterVertically) {
                Text("Zoom")
                Slider(state.zoom, { state.zoom = it }, Modifier.weight(1f).semantics { contentDescription = "Zoom" }.testTag("zoom"),
                    valueRange = PlanetsState.ZoomRange)
            }
            SingleChoiceSegmentedButtonRow {
                listOf("Facts", "Moons").forEachIndexed { i, label ->
                    SegmentedButton(state.sheetMoons == (i == 1), { state.sheetMoons = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                }
            }
            Halves(state.sheetMoons, facts = {
                Figure("Diameter", kilometres(planet.diameterKm))
                Figure("Year", planet.year)
                Figure("Day", planet.day)
            }, moons = {
                if (planet.moons.isEmpty()) Text("${planet.title} has no moons.", Modifier.padding(vertical = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                planet.moons.forEach { moon -> ListRow({ MoonDisc(moon, dark) }, moon.name, kilometres(moon.diameterKm) + " across") }
                if (planet.moons.isNotEmpty()) TextButton(onAllMoons, Modifier.heightIn(min = 48.dp)) { Text("Open in Moons") }
            })
        }
    }

/**
 * The [facts] or the [moons]. The one fades out, then the other in, and the sheet goes to the height of those that are seen by itself. Both are composed
 * once the sheet stands: a list that is built at the tap is seen to come.
 */
@Composable
private fun Halves(showsMoons: Boolean, facts: @Composable ColumnScope.() -> Unit, moons: @Composable ColumnScope.() -> Unit) {
    val way = remember { Animatable(if (showsMoons) 1f else 0f) }
    var both by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(SheetRiseMillis); both = true }
    LaunchedEffect(showsMoons) { way.animateTo(if (showsMoons) 1f else 0f, tween(HalvesMillis, easing = LinearEasing)) }
    // Asked for whether a half is seen, not how much: the content is not composed again on the way.
    val seesFacts by remember { derivedStateOf { way.value < 1f } }
    val seesMoons by remember { derivedStateOf { way.value > 0f } }
    // How far the change is, whichever way it goes. Words over words cannot be read: the one is nearly gone when the other begins.
    fun on() = if (showsMoons) way.value else 1f - way.value
    val leaves by remember(showsMoons) { derivedStateOf { on() < .3f } }
    // Read by the layers only: nothing is laid out for a step of the fade, and the sheet is not drawn again under it.
    fun fades(moons: Boolean) = Modifier.fillMaxWidth().graphicsLayer { alpha = (if (moons == showsMoons) (on() - .2f) / .8f else 1f - on() / .3f).coerceIn(0f, 1f) }
    Layout({
        Column(fades(moons = false)) { if (both || seesFacts || !showsMoons) facts() }
        Column(fades(moons = true)) { if (both || seesMoons || showsMoons) moons() }
    }) { halves, constraints ->
        val (one, other) = halves.map { it.measure(constraints.copy(minHeight = 0)) }
        val (goes, comes) = if (showsMoons) one to other else other to one
        layout(constraints.maxWidth, if (leaves) maxOf(goes.height, comes.height) else comes.height) {
            if (leaves) goes.place(0, 0)
            comes.place(0, 0)
        }
    }
}

private const val HalvesMillis = 280
private const val SheetRiseMillis = 600L

/** What a pressed button needs above and below it, inside the scroll: it grows, and the scroll's edge would cut it. */
private val PressRoom = 16.dp

/** Lets the content reach [room] further up and down than it reports, into what the sheet keeps free there. */
private fun Modifier.roomAround(room: Dp) = layout { measurable, constraints ->
    val extra = room.roundToPx()
    val placeable = measurable.measure(constraints.offset(vertical = 2 * extra))
    layout(placeable.width, (placeable.height - 2 * extra).coerceAtLeast(0)) { placeable.place(0, -extra) }
}

/** One figure; with a large font the value moves under its label. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Figure(label: String, value: String) =
    FlowRow(Modifier.fillMaxWidth().heightIn(min = 44.dp), Arrangement.SpaceBetween, Arrangement.Center, Alignment.CenterVertically) {
        Text(label, Modifier.padding(end = 16.dp))
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }

/** Search over the planets and their moons: a glass field at the top, where the keyboard cannot cover it. */
@Composable
internal fun PlanetSearch(state: PlanetsState, dark: Boolean, onFound: (Planet, Moon?) -> Unit) = GlassOverlay {
    BackHandler { state.closeSearch() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) {
        // The overlay places the field a frame after this effect; before that there is nothing to focus.
        withFrameNanos { }
        runCatching { focus.requestFocus() }
    }
    val found = searchPlanets(state.query)
    // The panel's glass shows the page through this scrim. It is deep because the text on the panel is white over a bright planet.
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { open = true }
    val shown by animateFloatAsState(if (open) 1f else 0f, tween(PictureFadeMillis))
    val ground = planetGround(dark)
    Box(Modifier.fillMaxSize().drawBehind { drawRect(ground, alpha = .8f * shown) }
        .clickable(remember { MutableInteractionSource() }, null, onClick = state::closeSearch))
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
        // On its side a phone has no height to spare, and the field stands between the status bar's icons.
        val sides = if (maxHeight < 480.dp) WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom else WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical
        BoxWithConstraints(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime).only(sides))
            .widthIn(max = 560.dp).testTag("search-panel")) {
            // Under the field, and what the bar and its results panel keep free around them. Where that is less than two
            // rows a row takes one line, and where not even one fits there is no panel.
            // The keyboard comes in over many frames. The panel takes its new height once, when that has stood, and its glass is not made anew for every step.
            val free = maxHeight - 88.dp
            var room by remember { mutableStateOf(free) }
            LaunchedEffect(free) { delay(60); room = free }
            val line = with(LocalDensity.current) { 24.sp.toDp() }
            val short = room < 144.dp
            SearchBar(
                state.query, { state.query = it }, { found.firstOrNull()?.let { (planet, moon) -> onFound(planet, moon) } },
                active = room >= maxOf(48.dp, line), onActiveChange = { if (!it) state.closeSearch() }, modifier = Modifier.focusRequester(focus).testTag("search"),
                placeholder = { Text("Planets and moons") }, leadingIcon = { Icon(PlanetIcons.Find, null) },
                trailingIcon = {
                    Box(Modifier.size(48.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                        if (state.query.isEmpty()) state.closeSearch() else state.query = ""
                    }, Alignment.Center) { Icon(PlanetIcons.Close, if (state.query.isEmpty()) "Close search" else "Clear search") }
                },
            ) {
                if (found.isEmpty()) Text("No planet or moon is called \"${state.query.trim()}\".", Modifier.padding(horizontal = 24.dp, vertical = if (short) 4.dp else 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.heightIn(max = room)) {
                    items(found, key = { (planet, moon) -> moon?.name ?: planet.name }) { (planet, moon) ->
                        val name = moon?.name ?: planet.title
                        val about = if (moon == null) planet.place else "Moon of ${planet.title}"
                        val row = Modifier.padding(horizontal = 8.dp).testTag("found-${moon?.name ?: planet.name}")
                        if (short) ShortRow(planet, moon, name, about, dark, row) { onFound(planet, moon) }
                        else ListRow({ if (moon == null) PlanetDisc(planet, dark) else MoonDisc(moon, dark) }, name, about, row, { onFound(planet, moon) })
                    }
                }
            }
        }
    }
}

/** A result on one line, for a phone on its side with the keyboard up. */
@Composable
private fun ShortRow(planet: Planet, moon: Moon?, name: String, about: String, dark: Boolean, modifier: Modifier, onClick: () -> Unit) =
    Row(modifier.fillMaxWidth().clip(RowShape).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 8.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        if (moon == null) PlanetDisc(planet, dark, size = 32.dp) else MoonDisc(moon, dark, 32.dp)
        Text(name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(about, Modifier.weight(1f), fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
