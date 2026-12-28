package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect as SkiaRect

/**
 * On the desktop and the web the page under an open dialog, sheet, menu or search is copied on the CPU for readable text. No glass may be in
 * that copy: running a glass shader there froze the web demo for minutes when its sheet opened, and stopped it for good in Safari.
 */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassProbeOnCpuTest {
    init { startTestGraphics() }

    @AfterTest fun reset() { cpuCopiesGlass = false; LiquidGlassDiagnostics.reset() }

    private class Clock(val test: ComposeUiTest) : GlassDrawSignal {
        override fun now(): Long = test.mainClock.currentTime
        override val work: CoroutineDispatcher get() = Dispatchers.Unconfined
        @Composable override fun watch(onDraw: () -> (() -> Unit)?): Boolean = false
    }

    private enum class Over(val scrim: Float) { Sheet(.32f), Dialog(.32f), Menu(0f), Search(.8f), MenuOnSheet(.32f), DialogOnSheet(.32f) }

    private val inks = LinkedHashMap<String, Color>()
    /** How many pieces of glass lie on each other on the page, under what is open. */
    private var pile = 0
    /** A glass card on the sheet, under the dialog. */
    private var cardOnSheet = false
    /** Whether the page itself asks for readable text; what is open over it always does. */
    private var pageAsks = true

    @Composable private fun Ink(name: String, colour: Color) = GlassForeground { readable ->
        inks[name] = readable(colour)
        Box(Modifier.size(20.dp, 10.dp))
    }

    @Composable private fun Piece(name: String, glass: Glass, modifier: Modifier, dark: Boolean, inside: @Composable () -> Unit = {}) =
        Box(modifier.glassEffect(glass, RoundedCornerShape(24.dp)), Alignment.Center) {
            Ink("$name, text", if (dark) Color.White else Color.Black)
            Ink("$name, accent", if (dark) Color(0xFFFFB574) else Color(0xFF944300))
            inside()
        }

    /** A page of 400 x 400 with a card and a tab bar, and [over] open on top of both. Composed and recorded, never drawn: only the probe draws. */
    private fun scene(over: Over, dark: Boolean, page: Color, look: (ComposeUiTest.(DrawnFrames) -> Unit)? = null, block: (GlassRegion) -> Unit) = runComposeUiTest(testTimeout = 20.minutes) {
        inks.clear()
        mainClock.autoAdvance = false
        lateinit var region: GlassRegion
        val undrawn = DrawnFrames()
        val sheet = Glass(GlassStyle.sheet(false), GlassStyle.sheet(true)); val menu = Glass(GlassStyle.menu(false), GlassStyle.menu(true))
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassAdaptiveForeground provides true, LocalGlassDrawSignal provides Clock(this)) {
                Box(undrawn.modifier) {
                    LiquidGlassTheme(dark = dark, background = page) {
                        region = LocalGlassRegion.current!!
                        Box(Modifier.size(400.dp)) {
                            Canvas(Modifier.fillMaxSize()) { drawRect(page) }
                            CompositionLocalProvider(LocalGlassAdaptiveForeground provides pageAsks) {
                                Box(Modifier.offset(50.dp, 200.dp).size(300.dp, 80.dp).glassEffect(Glass.Regular))
                                repeat(pile) { Box(Modifier.offset((40 + it).dp, (220 + it).dp).size(300.dp, 100.dp).glassEffect(Glass.Regular)) }
                                GlassTabBar(3, 0, {}, Modifier.align(Alignment.BottomCenter).width(300.dp), GlassTabBarStyle.Calm(dark)) { _, _ -> Box(Modifier.size(20.dp)) }
                            }
                            GlassOverlay {
                                if (over.scrim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = over.scrim)))
                                when (over) {
                                    Over.Sheet, Over.MenuOnSheet, Over.DialogOnSheet -> Piece("sheet", sheet, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(240.dp), dark) {
                                        if (cardOnSheet) Box(Modifier.size(340.dp, 180.dp).glassEffect(Glass.Regular))
                                    }
                                    Over.Dialog -> Piece("dialog", Glass.Regular, Modifier.align(Alignment.Center).size(280.dp, 200.dp), dark)
                                    Over.Menu -> Piece("menu", menu, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).size(200.dp, 180.dp), dark)
                                    Over.Search -> {
                                        Piece("search field", Glass.Regular, Modifier.align(Alignment.TopCenter).size(360.dp, 48.dp), dark)
                                        Piece("search results", Glass.Regular, Modifier.align(Alignment.BottomCenter).size(360.dp, 330.dp), dark)
                                    }
                                }
                                if (over == Over.DialogOnSheet) GlassOverlay {
                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = over.scrim)))
                                    Piece("dialog", Glass.Regular, Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).size(280.dp, 120.dp), dark)
                                }
                                if (over == Over.MenuOnSheet) GlassOverlay { Piece("menu", menu, Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).size(200.dp, 120.dp), dark) }
                            }
                        }
                    }
                }
            }
        }
        val end = mainClock.currentTime + 3000
        while (mainClock.currentTime < end) { mainClock.advanceTimeByFrame(); waitForIdle() }
        runOnIdle { block(region) }
        look?.invoke(this, undrawn)
    }

    /** All that [layer] draws, as Skia writes it down: shaders with their text. */
    private fun written(layer: GraphicsLayer): String {
        val recorder = PictureRecorder()
        val canvas = recorder.beginRecording(SkiaRect.makeWH(50f, 50f)).asComposeCanvas()
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(50f, 50f)) { drawLayer(layer) }
        return recorder.finishRecordingAsPicture().use { it.serializeToData().bytes.toString(Charsets.ISO_8859_1) }
    }

    private fun shaderInTheCopy(over: Over): Boolean {
        var found = false
        scene(over, dark = true, Color.Black) { region ->
            val probes = region.probes.filter { it.portal != null }
            assertTrue(probes.isNotEmpty() && probes.all { it.reads > 0 }, "$over: what lies under it was never read")
            found = probes.any { "half4 main" in written(it.copied!!) }
        }
        return found
    }

    @Test fun noGlassShaderIsRunForTheCopy() {
        val with = Over.entries.filter { shaderInTheCopy(it) }
        assertTrue(with.isEmpty(), "a glass shader is in the copy under $with")
    }

    /** The search above sees a shader when there is one. */
    @Test fun aCopyWithGlassIsRecognized() {
        cpuCopiesGlass = true
        assertTrue(shaderInTheCopy(Over.Sheet), "the glass under the sheet was not found in the copy")
    }

    /** Text over other glass, judged without that glass against with it: black or white must stay so. Accents may shift; they are printed. */
    @Test fun leavingTheGlassOutKeepsTextBlackOrWhite() {
        // The glass on the CPU takes about 10 s a scene. 28 December: 404040 and C0C0C0 were run once as well, and left out here for time.
        val pages = listOf(0xFF000000, 0xFF808080, 0xFFFFFFFF, 0xFFD03868).map { Color(it) }
        val changed = mutableListOf<String>(); val sides = mutableListOf<String>()
        var compared = 0
        for (over in Over.entries) for (dark in listOf(true, false)) for (page in pages) {
            cpuCopiesGlass = true
            lateinit var with: Map<String, Color>
            scene(over, dark, page) { with = inks.toMap() }
            cpuCopiesGlass = false
            scene(over, dark, page) {
                for ((name, before) in with) {
                    compared++
                    val now = inks.getValue(name)
                    val far = maxOf(abs(before.red - now.red), abs(before.green - now.green), abs(before.blue - now.blue)) * 255f
                    if (far > 0f) {
                        val apart = (maxOf(before.luminance(), now.luminance()) + .05f) / (minOf(before.luminance(), now.luminance()) + .05f)
                        val line = "$over, ${if (dark) "dark" else "light"}, page ${hex(page)}, $name: ${hex(before)} -> ${hex(now)}, $apart apart"
                        changed += line
                        if (name.endsWith("text")) sides += line
                    }
                }
            }
        }
        println("INK $compared compared, ${changed.size} changed")
        changed.forEach { println("INK $it") }
        assertTrue(sides.isEmpty(), sides.joinToString("\n"))
    }

    /** Each piece may lie on all below it. Found anew for each above it, 25 of them are tens of millions, and the page stops. */
    @Test fun aPileOfGlassUnderASheetIsFoundOnce() {
        pile = 25
        scene(Over.Sheet, dark = true, Color.White) { region ->
            val probe = region.probes.single { it.portal != null }
            println("PILE of $pile: ${probe.looks} looks")
            assertTrue(probe.reads > 0 && probe.looks in pile..probe.readers.size + region.glass.size, "${probe.looks} looks at ${region.glass.size} pieces")
        }
    }

    /** Glass that lies on other glass of the same sheet: the sheet counts once, as where it is drawn. Counted twice, the accents were 1.045 and 1.068 apart. */
    /** A page that turned readable text off still lies under what is open over it, glass and all. */
    @Test fun glassThatDoesNotAskIsStillUnderTheSheet() {
        val missed = mutableListOf<String>()
        for (over in listOf(Over.Sheet, Over.Menu)) for ((dark, page) in listOf(true to Color.White, false to Color.Black)) {
            pile = 3
            var under = 0
            pageAsks = true
            scene(over, dark, page) { under = it.glass.count { glass -> glass.portal == null } }
            val asked = inks.toMap()
            pageAsks = false
            var still = 0
            scene(over, dark, page) { still = it.glass.count { glass -> glass.portal == null } }
            println("NOT ASKED $over ${if (dark) "dark" else "light"}: $under -> $still pieces, ${asked.values.map(::hex)} -> ${inks.values.map(::hex)}")
            if (under < pile + 2 || still != under) missed += "$over: $still pieces of $under"
            for ((name, colour) in asked) if (inks[name] != colour) missed += "$over $name: ${hex(colour)} -> ${hex(inks.getValue(name))}"
        }
        assertTrue(missed.isEmpty(), missed.joinToString())
    }

    @Test fun aCardOnASheetLiesOnTheSheetOnce() {
        cardOnSheet = true
        for ((dark, page) in listOf(true to Color.White, false to Color.Black)) {
            cpuCopiesGlass = true
            lateinit var drawn: Map<String, Color>
            scene(Over.DialogOnSheet, dark, page) { drawn = inks.toMap() }
            cpuCopiesGlass = false
            scene(Over.DialogOnSheet, dark, page) {
                for (name in listOf("dialog, text", "dialog, accent")) {
                    val a = drawn.getValue(name).luminance(); val b = inks.getValue(name).luminance()
                    val apart = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
                    println("CARD ${if (dark) "dark" else "light"} $name: ${hex(drawn.getValue(name))} -> ${hex(inks.getValue(name))}, $apart apart")
                    assertTrue(apart <= if (name.endsWith("text")) 1f else 1.025f, "$name: $apart apart")
                }
            }
        }
    }

    /** The ink is worked out without that glass. Here it is held against the glass as it is drawn: text and accents have to be readable there. */
    @Test fun textIsReadableOnTheGlassAsDrawn() {
        val black = Color.Black; val white = Color.White
        // Over the page, and where the piece's middle is in the scene.
        val cases = listOf(
            Triple(Over.MenuOnSheet, true to white, 300), Triple(Over.MenuOnSheet, false to black, 300), Triple(Over.DialogOnSheet, true to white, 300),
            Triple(Over.DialogOnSheet, false to black, 300), Triple(Over.Dialog, true to white, 200), Triple(Over.Dialog, false to black, 200),
            Triple(Over.Menu, true to white, 300), Triple(Over.Sheet, true to white, 280), Triple(Over.Sheet, false to black, 280),
            Triple(Over.Search, true to white, 235), Triple(Over.Search, false to black, 235),
        )
        val unread = mutableListOf<String>()
        for ((over, look, y) in cases) {
            val (dark, page) = look
            var ground = Color.Unspecified
            scene(over, dark, page, look = { frames ->
                frames.on = true
                repeat(2) { mainClock.advanceTimeByFrame(); waitForIdle() }
                val pixels = onAllNodes(isRoot())[0].captureToImage().toPixelMap()
                val near = (-3..3).flatMap { dy -> (-3..3).map { dx -> pixels[200 + dx, y + dy] } }
                assertTrue(near.all { it.alpha == 1f }, "$over was not drawn")
                ground = Color(near.map { it.red }.average().toFloat(), near.map { it.green }.average().toFloat(), near.map { it.blue }.average().toFloat())
            }) { }
            for ((name, ink) in inks.filterKeys { (over == Over.Sheet || !it.startsWith("sheet")) && !it.startsWith("search field") }) {
                val contrast = (maxOf(ink.luminance(), ground.luminance()) + .05f) / (minOf(ink.luminance(), ground.luminance()) + .05f)
                val line = "$over, ${if (dark) "dark" else "light"}, page ${hex(page)}, $name: ${hex(ink)} on ${hex(ground)}, $contrast to 1"
                println("DRAWN $line")
                if (contrast < 4.5f) unread += line
            }
        }
        assertTrue(unread.isEmpty(), unread.joinToString("\n"))
    }

    private fun hex(c: Color) = (c.toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')
}
