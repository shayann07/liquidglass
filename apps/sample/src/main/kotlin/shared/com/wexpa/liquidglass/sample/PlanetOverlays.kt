package com.wexpa.liquidglass.sample

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.wexpa.liquidglass.GlassOverlay
import com.wexpa.liquidglass.material3.Button
import com.wexpa.liquidglass.material3.GlassMaterialDefaults
import com.wexpa.liquidglass.material3.ModalBottomSheet
import com.wexpa.liquidglass.material3.OutlinedButton
import com.wexpa.liquidglass.material3.SearchBar
import com.wexpa.liquidglass.material3.SegmentedButton
import com.wexpa.liquidglass.material3.SegmentedButtonDefaults
import com.wexpa.liquidglass.material3.SingleChoiceSegmentedButtonRow
import com.wexpa.liquidglass.material3.Slider
import com.wexpa.liquidglass.material3.rememberModalBottomSheetState

/** [planet]'s figures and moons. The planet stays in sight above the sheet, so the zoom slider shows what it does. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun PlanetSheet(state: PlanetsState, planet: Planet, dark: Boolean, onAllMoons: () -> Unit) =
    ModalBottomSheet(onDismissRequest = { state.sheet = false }, Modifier.statusBarsPadding().testTag("sheet"),
        // Half raised, a phone on its side would show the title and one row, with the buttons below the screen.
        rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        val scroll = rememberScrollState()
        // Only while there is more to see: otherwise a drag anywhere on the sheet closes it.
        DisposableEffect(state) { onDispose { state.sheetBounds = Rect.Zero } }
        Column(Modifier.onGloballyPositioned { state.sheetBounds = Rect(it.positionInRoot(), it.size.toSize()) }
            .verticalScroll(scroll, enabled = scroll.maxValue > 0).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(planet.title, Modifier.semantics { heading() }, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold)
            SingleChoiceSegmentedButtonRow {
                listOf("Facts", "Moons").forEachIndexed { i, label ->
                    SegmentedButton(state.sheetMoons == (i == 1), { state.sheetMoons = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                }
            }
            if (state.sheetMoons) Column {
                if (planet.moons.isEmpty()) Text("${planet.title} has no moons.", Modifier.padding(vertical = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                planet.moons.forEach { moon -> ListRow({ MoonDisc(moon, dark) }, moon.name, kilometres(moon.diameterKm) + " across") }
            } else Column {
                Figure("Diameter", kilometres(planet.diameterKm))
                Figure("Year", planet.year)
                Figure("Day", planet.day)
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(32.dp), Alignment.CenterVertically) {
                    Text("Zoom")
                    Slider(state.zoom, { state.zoom = it }, Modifier.weight(1f).semantics { contentDescription = "Zoom" }.testTag("zoom"),
                        valueRange = PlanetsState.ZoomRange)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ state.toggleSaved(planet) }, Modifier.heightIn(min = 48.dp), glass = GlassMaterialDefaults.prominent()) {
                    Text(if (planet in state.saved) "Unsave ${planet.title}" else "Save ${planet.title}")
                }
                if (state.sheetMoons && planet.moons.isNotEmpty())
                    OutlinedButton(onAllMoons, Modifier.heightIn(min = 48.dp)) { Text("Open in Moons") }
            }
        }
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
    val scrim by animateFloatAsState(if (open) .8f else 0f, tween(PictureFadeMillis))
    val ground = planetGround(dark)
    Box(Modifier.fillMaxSize().drawBehind { drawRect(ground, alpha = scrim) }
        .clickable(remember { MutableInteractionSource() }, null, onClick = state::closeSearch))
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On its side a phone has no height to spare, and the field stands between the status bar's icons.
        val sides = if (maxHeight < 480.dp) WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom else WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical
        BoxWithConstraints(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime).only(sides))
            .widthIn(max = 560.dp).testTag("search-panel")) {
            // Under the field, and what the bar and its results panel keep free around them. Where that is less than two
            // rows a row takes one line, and where not even one fits there is no panel.
            val room = maxHeight - 88.dp
            val line = with(LocalDensity.current) { 24.sp.toDp() }
            val short = room < 144.dp
            SearchBar(
                state.query, { state.query = it }, { found.firstOrNull()?.let { (planet, moon) -> onFound(planet, moon) } },
                active = room >= maxOf(48.dp, line), onActiveChange = { if (!it) state.closeSearch() }, modifier = Modifier.focusRequester(focus).testTag("search"),
                placeholder = { Text("Planets and moons") }, leadingIcon = { Icon(PlanetIcons.Search, null) },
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
    Row(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 8.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        if (moon == null) PlanetDisc(planet, dark, size = 32.dp) else MoonDisc(moon, dark, 32.dp)
        Text(name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(about, Modifier.weight(1f), fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
