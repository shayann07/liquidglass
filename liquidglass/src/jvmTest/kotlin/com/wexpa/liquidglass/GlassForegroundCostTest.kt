package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** What [LocalGlassAdaptiveForeground] does not work out twice, and that what is remembered is what would be worked out. */
@OptIn(ExperimentalTestApi::class)
class GlassForegroundCostTest {
    init { startTestGraphics() }

    private val accents = listOf(0xFF6750A4, 0xFF0088FF, 0xFFD0BCFF, 0xFFE53935, 0xFF43A047, 0xFFFDD835, 0xFF49454F, 0xFFCAC4D0).map { Color(it) }

    /** Asked in another order, after hundreds of others have taken the places of the first ones. */
    @Test fun aRememberedColourIsTheOneWorkedOut() {
        val asked = accents.flatMap { c -> (2..20).flatMap { reach -> listOf(true, false).flatMap { white -> listOf(3f, 4.6f).map { ratio -> { c.onGlass(white, ratio) { reach.toFloat() } } } } } }
        val once = asked.map { it() }
        assertEquals(once.reversed(), asked.reversed().map { it() })
        // At once again each comes from memory.
        for ((i, ask) in asked.withIndex()) { ask(); assertEquals(once[i], ask()) }
    }

    /** Labels of one accent on one piece of glass, in every frame of a fade: worked out once for light and once for dark, not once for each label. */
    @Test fun aFadeWorksOutAnAccentOnceAFrame() = runComposeUiTest {
        mainClock.autoAdvance = false
        lateinit var scope: CoroutineScope
        setContent { scope = rememberCoroutineScope() }
        val ink = GlassInk()
        fun labels() = List(5) { ink.readable(Color(0xFF6750A4), themeDark = true, ratio = GlassInkChoice.Aimed) }
        runOnIdle { ink.judge(GlassInkLevels(.01f, .02f), true, 0, scope, GlassMotion.Ink); labels() }
        runOnIdle { ink.judge(GlassInkLevels(.4f, .5f), true, 1000, scope, GlassMotion.Ink); ink.judge(GlassInkLevels(.4f, .5f), true, 1250, scope, GlassMotion.Ink) }
        val seen = HashSet<Color>()
        repeat(16) {
            mainClock.advanceTimeByFrame()
            runOnIdle {
                val before = inksMoved
                val shown = labels()
                assertEquals(1, shown.toSet().size)
                seen += shown
                assertTrue(inksMoved - before <= 2, "worked out ${inksMoved - before} times for five labels")
            }
        }
        assertTrue(seen.size > 4, "no fade was seen: $seen")
    }

    private class Clock(val test: ComposeUiTest) : GlassDrawSignal {
        override fun now(): Long = test.mainClock.currentTime
        override val work: CoroutineDispatcher get() = Dispatchers.Unconfined
        @Composable override fun watch(onDraw: () -> (() -> Unit)?): Boolean = false
    }

    private class Scene(val test: ComposeUiTest) {
        var page by mutableStateOf(Color.Black)
        var left by mutableStateOf(20)
        lateinit var region: GlassRegion
        val shown = HashMap<String, Color>()
        fun pass(millis: Long) { val end = test.mainClock.currentTime + millis; while (test.mainClock.currentTime < end) { test.mainClock.advanceTimeByFrame(); test.waitForIdle() } }
    }

    /** A page of 400 x 400 px with a piece of glass on it, and with [menu] another in a menu over that. Read on a timer, as on the desktop and the web. */
    private fun scene(menu: Boolean, block: Scene.() -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = false
        val scene = Scene(this)
        // Composed, laid out and recorded, but the glass is not drawn: the software renderer would take seconds over it.
        val undrawn = DrawnFrames()
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassAdaptiveForeground provides true, LocalGlassDrawSignal provides Clock(this)) {
                Box(undrawn.modifier) {
                    LiquidGlassTheme(dark = true) {
                        scene.region = LocalGlassRegion.current!!
                        Box(Modifier.size(400.dp)) {
                            Canvas(Modifier.fillMaxSize()) { drawRect(scene.page) }
                            Piece(scene, "page", Modifier.offset(scene.left.dp, 100.dp))
                            if (menu) GlassOverlay { Piece(scene, "menu", Modifier.offset(60.dp, 120.dp)) }
                        }
                    }
                }
            }
        }
        scene.pass(3000)
        scene.block()
    }

    @Composable private fun Piece(scene: Scene, name: String, modifier: Modifier) = Box(modifier.size(200.dp, 80.dp).glassEffect(Glass.Regular)) {
        GlassForeground { readable -> scene.shown[name] = readable(Color.White); Box(Modifier.size(20.dp)) }
    }

    /** At rest the page is still copied, since nothing tells of a change there; what the glass looks like is not worked out again. */
    @Test fun aPageAtRestIsJudgedOnce() = scene(menu = false) {
        val probe = region.probes.single()
        val before = probe.reads
        pass(3000)
        assertTrue(probe.reads > before, "the page was not read")
        assertEquals(0, probe.judged, "worked out again though nothing changed")
        // The glass moves over a page that stays as it is.
        left = 60
        val looked = ArrayList<Int>()
        while (looked.size < 4) { val read = probe.reads; pass(16); if (probe.reads > read) looked += probe.judged }
        assertEquals(1, looked.sum(), "glass that moved once is worked out once: $looked")
        page = Color.White
        pass(3000)
        assertTrue(shown.getValue("page").red < .2f, "white text over a page that turned white: ${shown["page"]}")
    }

    /** Four pictures of the page tell the glass on it from the glass above a dimming. A menu dims nothing: one is enough. */
    @Test fun aMenuHasThePageDrawnOnce() = scene(menu = true) {
        val under = region.probes.single { it.portal != null }
        assertEquals(IntSize(50, 50), under.copied!!.size)
        page = Color.White
        pass(3000)
        assertTrue(shown.getValue("menu").red < .2f, "${shown["menu"]}")
    }

    /** What those pictures are where nothing is dimmed, against the one: the same answer for glass over glass, to the bit. */
    @Test fun withoutADimmingOnePictureSaysTheSame() {
        val page = IntArray(50 * 50) { Color(it % 50 * 5, it / 50 * 5, 128).toArgb() }
        val one = GlassPagePixels(page, 50, 50, 8f)
        val four = GlassPagePixels(page + page + IntArray(2500) { Color.Black.toArgb() } + IntArray(2500) { Color.White.toArgb() }, 50, 50, 8f, layers = 2)
        for (dark in listOf(true, false)) for (style in listOf(GlassStyle.menu(dark), Glass.Regular.style(dark)!!)) {
            val ground = GlassInkGround(style, LiquidGlassState(Color.Black, 0f, 0f, 0f, 1f), dark)
            val below = GlassInkView(Rect(40f, 80f, 300f, 300f), GlassInkGround(Glass.Regular.style(dark)!!, ground.state, dark), 0f, 15.5f, layer = 0)
            val view = GlassInkView(Rect(80f, 60f, 360f, 340f), ground, 0f, 10f, under = listOf(below))
            assertEquals(four.levelsUnder(view), one.levelsUnder(view))
        }
    }
}
