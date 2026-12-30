package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.use
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** The ink of a [GlassTabBar]'s tabs, which are composed twice: on the bar and in the lens over it. */
@OptIn(ExperimentalTestApi::class)
class GlassForegroundTabBarTest {
    private class Signal(val test: ComposeUiTest) : GlassDrawSignal {
        var onDraw: () -> (() -> Unit)? = { null }
        override fun now(): Long = test.mainClock.currentTime
        override val work: CoroutineDispatcher get() = Dispatchers.Unconfined
        @Composable override fun watch(onDraw: () -> (() -> Unit)?): Boolean { this.onDraw = onDraw; return true }
    }

    private val purple = Color(0xFF6750A4)

    /** Black, white, pink and black pages, and another tab chosen on the way: the tabs on the bar show the same colours in every frame, and so do those in the lens. */
    @Test fun theTabsOfEachRowAreTheSameColourInEveryFrame() = runComposeUiTest {
        mainClock.autoAdvance = false
        val signal = Signal(this)
        val undrawn = DrawnFrames()
        var page by mutableStateOf(Color.Black)
        var selected by mutableIntStateOf(0)
        val shown = LinkedHashMap<String, MutableMap<Any, Color>>()
        @Composable fun Note(what: String, colour: Color, icon: Boolean) = GlassForeground(icon = icon) { readable ->
            shown.getOrPut(what) { LinkedHashMap() }[remember { Any() }] = readable(colour)
            Box(Modifier.size(20.dp, 10.dp))
        }
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassAdaptiveForeground provides true, LocalGlassDrawSignal provides signal) {
                Box(undrawn.modifier) { LiquidGlassTheme(dark = true) {
                    Box(Modifier.size(400.dp, 300.dp)) {
                        Canvas(Modifier.fillMaxSize()) { drawRect(page) }
                        GlassTabBar(3, selected, {}, Modifier.align(Alignment.BottomCenter).width(360.dp), GlassTabBarStyle.Calm(true)) { _, onPill ->
                            val on = if (onPill) "on the pill" else "on the bar"
                            Column { Note("white label $on", Color.White, false); Note("accent label $on", purple, false); Note("accent icon $on", purple, true) }
                        }
                    }
                } }
            }
        }
        val seen = HashMap<String, MutableSet<Color>>()
        for ((next, tab) in listOf(Color.Black to 0, Color.White to 0, Color(0xFFD03868) to 2, Color.Black to 1)) {
            page = next; selected = tab
            repeat(90) { frame ->
                runOnIdle { signal.onDraw()?.invoke() }
                mainClock.advanceTimeByFrame()
                runOnIdle {
                    for ((what, copies) in shown) {
                        assertEquals(3, copies.size, "$what: three tabs")
                        assertEquals(1, copies.values.toSet().size, "$what, frame $frame over $next: ${copies.values}")
                        seen.getOrPut(what) { HashSet() } += copies.values.first()
                    }
                }
            }
        }
        assertEquals(6, shown.size)
        for (on in listOf("on the bar", "on the pill")) {
            assertTrue(seen.getValue("white label $on").let { Color.White in it && Color.Black in it && it.size > 4 }, "the label did not fade both ways $on: ${seen["white label $on"]}")
            assertTrue(seen.getValue("accent label $on").size > 4, "$on: ${seen["accent label $on"]}")
            assertTrue(seen.getValue("accent icon $on").size > 4, "$on: ${seen["accent icon $on"]}")
        }
    }

    private fun contrast(a: Color, b: Color): Float { val (low, high) = listOf(a.luminance(), b.luminance()).sorted(); return (high + .05f) / (low + .05f) }

    /** A bar over one mid tone after the other, in a dark theme: black reads on the bar there, and white on the darker pill. */
    private class MidTones(val test: ComposeUiTest, val signal: Signal) {
        var page by mutableStateOf(Color.Gray)
        var chosen by mutableIntStateOf(1)
        /** What white became, on the bar (false) and on its selection (true). */
        val shown = HashMap<Boolean, Color>()
        private val centres = glassTabBarGeometry(Density(1f), 360f, GlassTabBarStyle.Calm(true), 3)
        fun at(tab: Int) = Offset(20f + centres.centreOf(tab), 300 - GlassTabBarStyle.Calm(true).height.value / 2)
        fun frames(count: Int, each: () -> Unit = {}) = with(test) {
            repeat(count) { runOnIdle { signal.onDraw()?.invoke() }; mainClock.advanceTimeByFrame(); runOnIdle(each) }
        }
        fun down(tab: Int) { test.onRoot().performTouchInput { down(at(tab)) } }
        fun up() { test.onRoot().performTouchInput { up() } }
    }

    /** [others]: whether the tabs that are not selected have a [GlassForeground] too. */
    private fun overMidTones(others: Boolean = true, look: MidTones.(name: String) -> Unit) = runComposeUiTest(testTimeout = 5.minutes) {
        mainClock.autoAdvance = false
        val signal = Signal(this)
        val scene = MidTones(this, signal)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassAdaptiveForeground provides true, LocalGlassDrawSignal provides signal) {
                LiquidGlassTheme(dark = true) {
                    Box(Modifier.size(400.dp, 300.dp)) {
                        Canvas(Modifier.fillMaxSize()) { drawRect(scene.page) }
                        GlassTabBar(3, scene.chosen, { scene.chosen = it }, Modifier.align(Alignment.BottomCenter).width(360.dp), GlassTabBarStyle.Calm(true)) { _, onPill ->
                            if (onPill || others) GlassForeground { readable -> scene.shown[onPill] = readable(Color.White); Box(Modifier.size(20.dp, 10.dp)) }
                            else Box(Modifier.size(20.dp, 10.dp))
                        }
                    }
                }
            }
        }
        for ((name, page) in listOf("grey" to Color.Gray, "pink" to Color(0xFFD03868))) {
            scene.page = page
            scene.frames(90)
            if (others) assertTrue(scene.shown[true] != scene.shown[false], "$name: one ink reads on both, so this shows nothing")
            scene.look(name)
        }
    }

    /** Each label on what it lies on as that is drawn: at rest, under a finger, where the lens is as light as the bar, and after it. At least 4.2:1, as elsewhere. */
    @Test fun aSelectedLabelReadsAtRestAndUnderAFinger() = selectedLabelReads(others = true)

    /** Under a finger it takes the bar's ink, which no other label asks for here. */
    @Test fun aSelectedLabelReadsWhereItIsTheOnlyOneThatAdapts() = selectedLabelReads(others = false)

    private fun selectedLabelReads(others: Boolean) {
        val report = StringBuilder()
        overMidTones(others) { name ->
            fun look(what: String) {
                val drawn = test.onRoot().captureToImage().toPixelMap()
                for ((on, tab) in listOf(false to 2, true to 1)) if (on || others) {
                    val glass = at(tab).let { drawn[it.x.roundToInt(), it.y.roundToInt()] }
                    val reads = contrast(shown.getValue(on), glass)
                    println("SELECTED $name $what, ${if (on) "selected" else "other"}: ${hex(shown.getValue(on))} on ${hex(glass)} reads $reads")
                    if (reads < 4.2f) report.append("$name $what, ${if (on) "selected" else "other"}: ${hex(shown.getValue(on))} on ${hex(glass)} reads $reads\n")
                }
            }
            look("at rest")
            down(1); frames(90); look("held")
            up(); frames(90); look("let go")
        }
        assertTrue(report.isEmpty(), "\n$report")
    }

    /** A tap on the next tab and one back: its lens is gone too soon for a label to change twice. */
    @Test fun aTapKeepsTheColoursInEveryFrame() = overMidTones { name ->
        for (tab in listOf(2, 1)) {
            val before = shown.toMap()
            val seen = LinkedHashSet<Map<Boolean, Color>>()
            down(tab); frames(5) { seen += shown.toMap() }
            up(); frames(90) { seen += shown.toMap() }
            assertEquals(tab, chosen, "$name: the tap chose nothing")
            assertEquals(setOf<Map<Boolean, Color>>(before), seen, "$name, a tap on tab $tab")
        }
    }

    private val pages = listOf(0xFF000000, 0xFF404040, 0xFF808080, 0xFFC0C0C0, 0xFFFFFFFF, 0xFFD03868, 0xFF1E3A8A).map { Color(it) }

    /** The bar and the pill at rest as the decision takes them, against both as they are drawn. */
    @Test fun theBarAndItsPillArePredictedWithinSixLevels() {
        val report = StringBuilder()
        for (dark in listOf(true, false)) for ((name, style) in listOf("Calm" to GlassTabBarStyle.Calm(dark), "CalmClear" to GlassTabBarStyle.CalmClear(dark))) {
            val centres = glassTabBarGeometry(Density(1f), 300f, style, 3)
            val band = 160
            val drawn = ImageComposeScene(400, band * pages.size, Density(1f)) {
                CompositionLocalProvider(LocalGlassDefaults provides GlassDefaults(dark, Glass.Regular, 20.dp)) {
                    val state = rememberLiquidGlassState()
                    Box(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().liquidGlassSource(state)) { for (page in pages) Box(Modifier.size(400.dp, band.dp).background(page)) }
                        for (i in pages.indices) GlassTabBar(state, 3, 0, {}, Modifier.offset(50.dp, (band * i + 48).dp).width(300.dp), style) { _, _ -> }
                    }
                }
            }.use { scene -> repeat(3) { scene.render(it * 16_000_000L) }; GlassLabScene.pixelsOf(scene.render(48_000_000L)) }
            fun at(page: Int, tab: Int): Color {
                val x0 = 50 + centres.centreOf(tab).roundToInt(); val y0 = band * page + 48 + (style.height.value / 2).roundToInt()
                val some = (-5..5).flatMap { y -> (-12..12).map { x -> drawn[(y0 + y) * 400 + x0 + x] } }
                fun median(shift: Int) = some.map { it shr shift and 255 }.sorted()[some.size / 2]
                return Color(median(16), median(8), median(0))
            }
            val ground = GlassInkGround(style.bar, LiquidGlassState(Color.Black, 0f, 0f, 0f, 1f), dark, style.pill)
            val size = elementSizeFactor(Size(300f, style.height.value), Density(1f))
            for ((i, page) in pages.withIndex()) {
                val bar = glassLevel(style.bar, page, size, 0f, 0f, dark)
                val pill = ground.onPill(bar, 0f)!!
                for ((what, said, seen) in listOf(Triple("bar", bar, at(i, 2)), Triple("pill", pill, at(i, 0)))) {
                    println("$name ${if (dark) "dark" else "light"} $what over ${hex(page)}: said ${hex(said)}, drawn ${hex(seen)}")
                    if (distance(said, seen) > 6f) report.append("$name, ${if (dark) "dark" else "light"}, $what over ${hex(page)}: said ${hex(said)}, drawn ${hex(seen)}\n")
                }
            }
        }
        assertTrue(report.isEmpty(), "misses 6 levels:\n$report")
    }

    private fun distance(a: Color, b: Color): Float = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue)) * 255f
    private fun hex(c: Color) = (c.toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')

    private enum class Tabs { Plain, Wrapped, Glass }

    private fun shoot(on: Boolean, tabs: Tabs): IntArray = GlassFilm(320, 200) {
        val scene = @Composable {
            LiquidGlassTheme(dark = true) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color.White, Color(0xFFFFD27A), Color(0xFF9BD4FF))))) {
                    GlassTabBar(3, 1, {}, Modifier.offset(10.dp, 90.dp).width(300.dp), GlassTabBarStyle.Calm(true)) { i, selected ->
                        val colour = if (selected) Color(0xFFD0BCFF) else Color.White
                        when (tabs) {
                            Tabs.Plain -> BasicText("Tab $i", style = TextStyle(colour, 14.sp))
                            Tabs.Wrapped -> GlassForeground { readable -> BasicText("Tab $i", style = TextStyle(readable(colour), 14.sp)) }
                            Tabs.Glass -> Box(Modifier.size(40.dp, 30.dp).glassEffect(Glass.Regular))
                        }
                    }
                }
            }
        }
        CompositionLocalProvider(LocalGlassAdaptiveForeground provides on) { scene() }
    }.use { film -> film.skip(20); film.frame().pixels() }

    private fun BufferedImage.pixels(): IntArray = getRGB(0, 0, width, height, null, 0, width)

    @Test fun offIsByteForByteWhatItWasWithoutIt() {
        val plain = shoot(false, Tabs.Plain)
        assertTrue(plain.contentEquals(shoot(false, Tabs.Wrapped)), "a GlassForeground that is off changed the bar")
        // The bar alone is not touched by the setting either: tabs that do not ask keep their colours.
        assertTrue(plain.contentEquals(shoot(true, Tabs.Plain)), "the setting changed a bar whose tabs do not ask")
    }

    /** Glass in a tab does not take the bar for glass it lies on, which it does not without the setting. */
    @Test fun glassInATabLooksTheSame() = assertTrue(shoot(false, Tabs.Glass).contentEquals(shoot(true, Tabs.Glass)))

    @Test fun anIconNeedsLessThanText() {
        val glass = GlassInkLevels(Color(139, 139, 139).luminance(), Color(139, 139, 139).luminance())
        fun contrast(ratio: Float): Float { val c = purple.onGlass(false, ratio) { glass.reach(false) }; return (glass.low + .05f) / (c.luminance() + .05f) }
        assertEquals(3f, contrast(GlassInkChoice.ReadableIcon), .05f)
        assertEquals(4.5f, contrast(GlassInkChoice.Readable), .05f)
    }
}
