package com.wexpa.liquidglass.sample

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.wexpa.liquidglass.material3.NavigationBar
import com.wexpa.liquidglass.material3.NavigationBarItem
import com.wexpa.liquidglass.material3.Scaffold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The planets app: what the Android sample and the web demo open on, and one tap from Atlas Studio on the
 * desktop. One huge planet per page under glass that comes only from `liquidglass-material3`, at its defaults.
 * [onSwitchScreen] opens Atlas Studio.
 *
 * @param startDark the theme to start in; null follows the system until the user chooses one.
 * @param startSheet start with the first planet's sheet open.
 * @param startScroll start on the list of moons scrolled this far, so its rows already pass under the glass.
 * @param startPlanet the planet the app opens on.
 * @param reduceMotion a swipe fades from planet to planet instead of moving them.
 * @param onThemeShown called with the theme on screen, for the host's system bars.
 */
@Composable
fun MaterialShowcase(
    onSwitchScreen: () -> Unit,
    startDark: Boolean? = null,
    startSheet: Boolean = false,
    startScroll: Dp = 0.dp,
    startPlanet: Planet = Planet.Jupiter,
    reduceMotion: Boolean = false,
    onThemeShown: (Boolean) -> Unit = {},
) {
    val state = rememberSaveable(saver = PlanetsState.Saver) {
        PlanetsState(if (startScroll > 0.dp) PlanetsTab.Moons else PlanetsTab.Planets, startSheet, startDark)
    }
    val pager = rememberPagerState(startPlanet.ordinal) { Planet.entries.size }
    PlanetsApp(state, pager, onSwitchScreen, startScroll, reduceMotion, onThemeShown)
}

/** How long a theme change waits for the other theme's picture before it goes ahead without it. */
private const val ThemeWaitMillis = 1500L

@Composable
internal fun PlanetsApp(state: PlanetsState, pager: PagerState, onSwitchScreen: () -> Unit, startScroll: Dp = 0.dp,
                        reduceMotion: Boolean = false, onThemeShown: (Boolean) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    // The settled page, not the current one: a new accent recomposes the whole theme, which must not fall into a swipe.
    val planet = Planet.entries[pager.settledPage]
    val dark = shownTheme(state.darkChoice ?: isSystemInDarkTheme(), planet)
    val themeShown by rememberUpdatedState(onThemeShown)
    LaunchedEffect(dark) { themeShown(dark) }
    PreloadPictures(planet, dark)

    /** Shows [target]'s page, with its sheet when [moons] says which half of it to open. */
    fun open(target: Planet, moons: Boolean? = null) {
        state.tab = PlanetsTab.Planets
        if (moons != null) { state.sheetMoons = moons; state.sheet = true }
        scope.launch { pager.scrollToPage(target.ordinal) }
    }

    // Glass lies in the order it was composed, and a pager or a list composes its glass during layout. A sheet or a search
    // that opens together with its page therefore waits a frame, or the page's card would lie on top of it.
    val page = state.tab to state.beside
    var under by remember { mutableStateOf<Pair<PlanetsTab, Boolean?>?>(null) }
    LaunchedEffect(page) { withFrameNanos { }; under = page }

    MaterialTheme(colorScheme = remember(planet, dark) { planetColors(planet, dark) }) {
        BackHandler(state.tab != PlanetsTab.Planets) { state.tab = PlanetsTab.Planets }
        Scaffold(bottomBar = {
            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                NavigationBar(Modifier.widthIn(max = TabBarWidth).testTag("tab-bar"), accessory = { Icon(PlanetIcons.Search, "Search") },
                    onAccessoryClick = { state.searching = true }) {
                    PlanetsTab.entries.forEach { tab ->
                        NavigationBarItem(selected = state.tab == tab, onClick = { state.tab = tab },
                            icon = { Icon(tab.icon, null) }, label = { Text(tab.name) })
                    }
                }
            }
        }) { padding ->
            // Glass over the page shows it as recorded, without the scrims laid over it, and dark panels over a bright planet
            // would turn mid grey under white text. So the page itself is dimmed: all of it for search, and under a dark
            // sheet only what the sheet covers, because the zoom slider needs the planet above it.
            val dim by animateFloatAsState(if (state.searching) .65f else 0f, tween(PictureFadeMillis))
            Box(Modifier.fillMaxSize().drawWithContent {
                drawContent()
                if (dim > 0f) drawRect(planetGround(dark), alpha = dim)
                if (state.sheet && dark) with(state.sheetBounds) {
                    // The sheet's outline: its content with the grabber above and the padding below.
                    drawRoundRect(planetGround(dark), Offset(left, top - 25.dp.toPx()), Size(width, height + 41.dp.toPx()), CornerRadius(38.dp.toPx()), alpha = .8f)
                }
            }) {
                when (state.tab) {
                    PlanetsTab.Planets -> PlanetsPage(state, pager, dark, reduceMotion, padding.calculateBottomPadding())
                    PlanetsTab.Moons -> MoonsScreen(state, dark, padding, startScroll, onSwitchScreen) { open(it, moons = true) }
                    PlanetsTab.Saved -> SavedScreen(state, dark, padding, onSwitchScreen) { open(it) }
                }
                if (state.sheet && under == page) PlanetSheet(state, planet, dark) {
                    state.sheet = false; state.moonsOf = planet; state.tab = PlanetsTab.Moons
                }
                if (state.searching && under == page) PlanetSearch(state, dark) { found, moon -> state.closeSearch(); open(found, if (moon == null) null else true) }
            }
        }
    }
}

private val PlanetsTab.icon get() = when (this) {
    PlanetsTab.Planets -> PlanetIcons.Globe
    PlanetsTab.Moons -> PlanetIcons.Moon
    PlanetsTab.Saved -> PlanetIcons.Star
}

/** The app's colours: the ground, one ink and [planet]'s accent. */
internal fun planetColors(planet: Planet, dark: Boolean): ColorScheme {
    val ground = planetGround(dark)
    val ink = if (dark) Color.White else Color(0xFF0C2A2E)
    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = planet.accent(dark), onPrimary = if (dark) Color(0xFF020309) else Color.White,
        background = ground, onBackground = ink, surface = ground, onSurface = ink, onSurfaceVariant = ink.copy(alpha = .86f),
    )
}

/**
 * The theme on screen: [wanted], but only once [planet]'s picture for it is in memory. Ground, ink, glass and
 * planet then change in the same frame, and no frame shows one theme's planet on the other's ground.
 */
@Composable
internal fun shownTheme(wanted: Boolean, planet: Planet): Boolean {
    val pictures = LocalPlanetPictures.current
    var shown by remember { mutableStateOf(wanted) }
    LaunchedEffect(wanted) {
        if (shown == wanted) return@LaunchedEffect
        withTimeoutOrNull(ThemeWaitMillis) { pictures.preload(planet.picture(wanted)) }
        shown = wanted
    }
    return shown
}

/** Loads what the user can reach next: the neighbours, this planet in the other theme, then the lists' small pictures. */
@Composable
private fun PreloadPictures(planet: Planet, dark: Boolean) {
    val pictures = LocalPlanetPictures.current
    LaunchedEffect(planet, dark, pictures) {
        val near = listOf(planet.ordinal, planet.ordinal + 1, planet.ordinal - 1).mapNotNull { Planet.entries.getOrNull(it) }
        near.forEach { pictures.preload(it.picture(dark)) }
        pictures.preload(planet.picture(!dark))
        for (theme in listOf(dark, !dark)) Planet.entries.forEach { pictures.preload(it.smallPicture(theme)) }
    }
}

/** Loads [name] ahead of use. A failure is not reported here: the page that needs the picture asks again. */
private suspend fun PlanetPictures.preload(name: String) {
    try { load(name) } catch (e: CancellationException) { throw e } catch (_: Throwable) { }
}

/** The platform's back gesture or button (Escape on a keyboard) while [enabled]. A host without one gets nothing. */
@Composable
internal fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    if (LocalNavigationEventDispatcherOwner.current == null) return
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = enabled, onBackCompleted = onBack)
}
