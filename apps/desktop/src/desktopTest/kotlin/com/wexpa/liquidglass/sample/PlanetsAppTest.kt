package com.wexpa.liquidglass.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics
import com.wexpa.liquidglass.LiquidGlassTheme
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

/**
 * What the planets app does. These check behaviour and layout, not pixels, so the glass is drawn by its stand-in and at
 * a low density: the CPU needs seconds for every frame of the real one.
 */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class PlanetsAppTest {
    private var state = PlanetsState(darkChoice = true)
    private lateinit var pager: PagerState
    private val themes = mutableListOf<Boolean>()
    private val requested = mutableListOf<String>()

    @BeforeTest fun cheapGlass() { LiquidGlassDiagnostics.standIn = true }
    @AfterTest fun realGlass() = LiquidGlassDiagnostics.reset()

    private fun app(start: PlanetsState = PlanetsState(darkChoice = true), pictures: PlanetPictures = pictures(), size: DpSize = DpSize(390.dp, 844.dp),
                    fontScale: Float = 1f,
                    block: ComposeUiTest.() -> Unit) = runComposeUiTest(testTimeout = 6.minutes) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(.5f, fontScale), LocalPlanetPictures provides pictures) {
                Box(Modifier.size(size)) {
                    state = rememberSaveable(saver = PlanetsState.Saver) { start }
                    pager = rememberPagerState(Planet.Jupiter.ordinal) { Planet.entries.size }
                    PlanetsApp(state, pager, onSwitchScreen = {}, reduceMotion = true, onThemeShown = { themes += it })
                }
            }
        }
        waitForIdle()
        block()
    }

    private fun pictures(fail: Boolean = false) = PlanetPictures { name ->
        requested += name
        if (fail) error("offline") else ImageBitmap(4, 4)
    }

    @Test fun swipeTurnsThePageAndTheHeartSavesWhatIsShown() = app {
        assertEquals(Planet.Jupiter.ordinal, pager.currentPage)
        onNodeWithTag("planets").performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(Planet.Saturn.ordinal, pager.settledPage)
        onNodeWithTag("save").performClick()
        waitForIdle()
        assertEquals(listOf(Planet.Saturn), state.saved.toList())
        onNodeWithTag("save").performClick()
        waitForIdle()
        assertTrue(state.saved.isEmpty())
    }

    @Test fun theCardOpensTheSheetWithFactsThenMoons() = app {
        onNodeWithTag("card-Jupiter").performClick()
        waitForIdle()
        onNodeWithText("142,984 km").assertExists()
        runOnIdle { state.sheetMoons = true }
        onNodeWithText("Ganymede").assertExists()
        onNodeWithText("Open in Moons").performClick()
        waitForIdle()
        assertEquals(PlanetsTab.Moons, state.tab)
        assertFalse(state.sheet)
        onNodeWithTag("moon-Io").assertExists()
        onNodeWithTag("moon-Titan").assertDoesNotExist()
    }

    /** Glass lies in the order it was composed: a sheet composed with its page would lie under that page's card. */
    @Test fun onAPhoneOnItsSideTheWholeSheetIsOnScreen() = app(size = DpSize(844.dp, 390.dp)) {
        onNodeWithTag("card-Jupiter").performClick()
        waitForIdle()
        val sheet = onNodeWithTag("sheet").getBoundsInRoot()
        assertTrue(sheet.top >= 0.dp && sheet.bottom <= 390.dp, "The sheet is at $sheet")
        // All of it at once, from the button beside the title to the last fact. The heart on the page is called "Save Jupiter" too.
        onNodeWithText("Save").assertIsDisplayed()
        onNodeWithText("9.9 hours").assertIsDisplayed()
    }

    /** The text at twice its size is taller than a phone on its side: a Pixel 7, the width of our pictures, a Huawei JKM-LX1. */
    @Test fun atTwiceTheFontSizeTheCardScrollsClearOfTheTabBar() {
        for (size in listOf(DpSize(914.dp, 411.dp), DpSize(844.dp, 390.dp), DpSize(780.dp, 360.dp))) app(size = size, fontScale = 2f) {
            for (planet in Planet.entries) {
                runOnIdle { pager.requestScrollToPage(planet.ordinal) }
                waitForIdle()
                val bar = onNodeWithTag("tab-bar").getUnclippedBoundsInRoot()
                fun card() = onNodeWithTag("card-${planet.name}").getUnclippedBoundsInRoot()
                repeat(3) { onNodeWithTag("planets").performTouchInput { swipe(percentOffset(.1f, .7f), percentOffset(.1f, .1f)) } }
                waitForIdle()
                val end = card()
                // A font can make the card taller than the room above the bar: its end then stands right above the bar.
                val whole = end.top >= 0.dp || end.bottom >= bar.top - 9.dp
                assertTrue(whole && end.bottom <= bar.top, "$planet at $size: the card ends at $end, the bar at $bar")
                assertEquals(planet.ordinal, pager.currentPage)
                onNodeWithTag("planets").performTouchInput { swipe(percentOffset(.1f, .2f), percentOffset(.1f, .95f)) }
                waitForIdle()
                assertTrue(card().bottom >= end.bottom, "$planet at $size does not scroll back")
            }
        }
    }

    // The heights a keyboard leaves of a phone on its side: 137 dp on a Pixel 7.
    @Test fun aLowSearchShowsAWholeRow() = app(PlanetsState(darkChoice = true).apply { searching = true }, size = DpSize(844.dp, 137.dp)) {
        val row = onNodeWithTag("found-Mercury").getBoundsInRoot()
        assertTrue(row.bottom - row.top >= 48.dp && row.bottom <= 137.dp, "The first result is at $row")
        onNodeWithTag("save").assertDoesNotExist()
    }

    @Test fun aSearchWithoutRoomForARowShowsNoResults() = app(PlanetsState(darkChoice = true).apply { searching = true }, size = DpSize(844.dp, 120.dp)) {
        onNodeWithTag("search").assertExists()
        onNodeWithTag("found-Mercury").assertDoesNotExist()
    }

    // The status bars of a Huawei JKM-LX1 and a Pixel 7, worked out from where the heart stands in their screenshots.
    @Test fun theHeartsTooltipStaysOffTheStatusBarAndTheHeart() {
        for ((phone, statusBar) in listOf(DpSize(360.dp, 780.dp) to 28.dp, DpSize(411.dp, 914.dp) to 52.dp)) runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(.5f), LocalPlanetPictures provides pictures()) {
                    LiquidGlassTheme(dark = true) {
                        Box(Modifier.size(phone)) {
                            SaveButton(Planet.Mercury, false, Modifier.align(Alignment.TopEnd).padding(top = statusBar + 24.dp, end = 24.dp),
                                WindowInsets(top = statusBar)) {}
                        }
                    }
                }
            }
            onNodeWithTag("save").performTouchInput { longClick() }
            waitForIdle()
            val heart = onNodeWithTag("save").fetchSemanticsNode().boundsInWindow
            val text = onNodeWithText("Save Mercury").fetchSemanticsNode().boundsInWindow
            val px = .5f
            assertTrue(text.top >= statusBar.value * px, "The tooltip's text at $text is on the ${statusBar.value} dp status bar")
            assertTrue(text.right <= phone.width.value * px, "The tooltip's text at $text leaves the screen")
            assertTrue(text.bottom <= heart.top - 8 * px || text.top >= heart.bottom + 8 * px, "The tooltip's text at $text is on the heart at $heart")
        }
    }

    @Test fun aTooltipStandsAboveItsButtonWhereThereIsRoom() {
        val place = TooltipPosition(IntRect(0, 84, 0, 0), gap = 36, margin = 24)
        fun at(top: Int) = place.calculatePosition(IntRect(864, top, 1008, top + 144), IntSize(1080, 2340), LayoutDirection.Ltr, IntSize(300, 86))
        assertEquals(IntOffset(756, 600 - 36 - 86), at(600))
        assertEquals(84, at(84 + 36 + 86).y)
        assertEquals(84 + 36 + 85 + 144 + 36, at(84 + 36 + 85).y)
    }

    @Test fun theWheelAndTheArrowKeysTurnThePage() = app {
        onNodeWithTag("planets").performMouseInput { moveTo(center); scroll(1f) }
        waitForIdle()
        assertEquals(Planet.Saturn.ordinal, pager.currentPage)
        onNodeWithTag("planets").performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertEquals(Planet.Jupiter.ordinal, pager.currentPage)
    }

    // They may come in the same frame: the library draws a sheet over a page composed after it (GlassOverWhatIsUnderItTest).
    @Test fun aMoonsRowOpensItsPlanetsPageUnderTheSheet() = app(PlanetsState(PlanetsTab.Moons, darkChoice = true)) {
        mainClock.autoAdvance = false
        onNodeWithTag("moon-Io").performClick()
        repeat(10) {
            mainClock.advanceTimeByFrame()
            val sheet = onAllNodesWithTag("sheet").fetchSemanticsNodes().isNotEmpty()
            assertTrue(!sheet || onAllNodesWithTag("card-Jupiter").fetchSemanticsNodes().isNotEmpty(), "the sheet came before its page")
        }
        onNodeWithTag("sheet").assertExists()
        assertTrue(state.sheetMoons)
    }

    @Test fun searchFindsAMoonAndOpensItsPlanet() = app(PlanetsState(darkChoice = true).apply { searching = true }) {
        onNode(hasSetTextAction()).performTextInput("titan")
        waitForIdle()
        onNodeWithTag("found-Titania").assertExists()
        onNodeWithTag("found-Titan").performClick()
        waitForIdle()
        assertEquals(Planet.Saturn.ordinal, pager.currentPage)
        assertFalse(state.searching)
        assertTrue(state.sheet && state.sheetMoons)
    }

    // The rule alone: the whole app draws its glass on the CPU for every frame a stopped clock is moved by.
    @Test fun aThemeChangeWaitsForItsPicture() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        var wanted by mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalPlanetPictures provides PlanetPictures { gate.await(); ImageBitmap(4, 4) }) {
                val shown = shownTheme(wanted, Planet.Jupiter)
                SideEffect { if (themes.lastOrNull() != shown) themes += shown }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        wanted = false
        mainClock.advanceTimeBy(500)
        assertEquals(listOf(true), themes, "the light theme showed before its planet was loaded")
        gate.complete(Unit)
        mainClock.advanceTimeBy(100)
        assertEquals(listOf(true, false), themes)
    }

    @Test fun aThemeChangeGoesAheadWithoutAPictureThatDoesNotCome() = runComposeUiTest {
        var wanted by mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalPlanetPictures provides PlanetPictures { awaitCancellation() }) {
                val shown = shownTheme(wanted, Planet.Jupiter)
                SideEffect { if (themes.lastOrNull() != shown) themes += shown }
            }
        }
        waitForIdle()
        wanted = false
        waitForIdle()
        assertEquals(listOf(true), themes)
        waitUntil(timeoutMillis = 10_000) { themes.last() == false } // the wait is in real time, which the test's clock does not move
    }

    @Test fun aFailedPictureLeavesTheAppUsable() = app(pictures = pictures(fail = true)) {
        onNodeWithTag("card-Jupiter").performClick()
        waitForIdle()
        onNodeWithText("142,984 km").assertExists()
        state.sheet = false
        state.darkChoice = false
        waitUntil(timeoutMillis = 10_000) { themes.last() == false }
    }

    @Test fun everythingTheUserSetSurvivesARotation() {
        val before = PlanetsState(PlanetsTab.Moons, sheet = true, darkChoice = false).apply {
            sheetMoons = true; searching = true; query = "io"; moonsOf = Planet.Jupiter; zoom = 1.1f; clarity = 0.6f
            saved += listOf(Planet.Mars, Planet.Earth)
        }
        val stored = with(PlanetsState.Saver) { androidx.compose.runtime.saveable.SaverScope { true }.save(before) }
        val after = assertNotNull(PlanetsState.Saver.restore(assertNotNull(stored)))
        assertEquals(PlanetsTab.Moons, after.tab)
        assertTrue(after.sheet && after.sheetMoons && after.searching)
        assertEquals("io", after.query)
        assertEquals(Planet.Jupiter, after.moonsOf)
        assertEquals(false, after.darkChoice)
        assertEquals(1.1f, after.zoom)
        assertEquals(0.6f, after.clarity)
        assertEquals(listOf(Planet.Mars, Planet.Earth), after.saved.toList())
        val untouched = with(PlanetsState.Saver) { androidx.compose.runtime.saveable.SaverScope { true }.save(PlanetsState()) }
        assertNull(assertNotNull(PlanetsState.Saver.restore(untouched!!)).darkChoice)
    }

    @Test fun thePictureCacheKeepsTheLastFiveAndLoadsEachOnce() = runBlocking {
        var loads = 0
        val gate = CompletableDeferred<Unit>()
        val cache = CachedPlanetPictures(limit = 5) { loads++; gate.await(); ImageBitmap(1, 1) }
        val first = async { cache.load("a") }
        val second = async { cache.load("a") }
        yield()
        gate.complete(Unit)
        assertSame(first.await(), second.await())
        assertEquals(1, loads)
        listOf("b", "c", "d", "e", "s-small").forEach { cache.load(it) }
        assertNotNull(cache.cached("a"))
        cache.load("f")
        assertNull(cache.cached("b"), "the one used longest ago leaves")
        assertNotNull(cache.cached("a"))
        assertNotNull(cache.cached("s-small"))
        Unit
    }

    @Test fun theAccentReadsOnTheGroundInBothThemes() {
        for (planet in Planet.entries) for (dark in listOf(true, false)) {
            val c = planetColors(planet, dark)
            assertTrue(contrast(c.primary, c.background) >= 4.5f, "$planet dark=$dark ${contrast(c.primary, c.background)}")
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + .05f) / (lo + .05f)
    }
}
