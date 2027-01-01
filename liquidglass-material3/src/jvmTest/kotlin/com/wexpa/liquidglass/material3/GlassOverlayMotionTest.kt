package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import java.util.concurrent.Executor
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.asCoroutineDispatcher

/** Menus and dialogs come and go in motion: in every frame of 1/60 s over a white page, where dark glass is easy to see. */
@OptIn(ExperimentalComposeUiApi::class, LiquidGlassDiagnosticApi::class)
class GlassOverlayMotionTest {
    private val eventThread = Executor { SwingUtilities.invokeLater(it) }.asCoroutineDispatcher()

    private fun <T> onEventThread(block: () -> T): T {
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    /** What the system asks for, as the core reads it on the desktop: its hook is internal there. */
    @Suppress("UNCHECKED_CAST")
    private fun lessMotion(): ProvidedValue<*> {
        val hook = Class.forName("com.wexpa.liquidglass.GlassSystemAccessibility_jvmKt").getMethod("getLocalGlassSystemAccessibility").invoke(null) as ProvidableCompositionLocal<Any>
        val flag = Boolean::class.javaPrimitiveType
        return hook provides Class.forName("com.wexpa.liquidglass.GlassSystemAccessibility").getConstructor(flag, flag, flag).newInstance(true, false, false)
    }

    /** 360 x 420 dp at 1 px per dp. */
    private inner class Film(reduced: Boolean = false, content: @Composable () -> Unit) : AutoCloseable {
        private var nanos = 0L
        private val scene = onEventThread {
            ImageComposeScene(360, 420, Density(1f), LayoutDirection.Ltr, eventThread) {
                CompositionLocalProvider(*(if (reduced) arrayOf(lessMotion()) else emptyArray())) {
                    MaterialTheme(darkColorScheme(background = Color.White)) { Scaffold { _ -> Box(Modifier.fillMaxSize().background(Color.White)) { content() } } }
                }
            }
        }
        fun frame(): PixelMap = onEventThread { nanos += 16_666_667; scene.render(nanos).use { it.toComposeImageBitmap().toPixelMap() } }
        fun frames(count: Int) = List(count) { frame() }
        fun change(block: () -> Unit) = onEventThread(block)
        fun click(at: Offset) = onEventThread {
            scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = nanos / 1_000_000)
            scene.sendPointerEvent(PointerEventType.Release, at, timeMillis = nanos / 1_000_000 + 20)
        }
        override fun close() = onEventThread { scene.close() }
    }

    private fun PixelMap.dark(x: Int, y: Int) = 1f - this[x, y].let { (it.red + it.green + it.blue) / 3f }
    /** Where along row [y], or column [x], more than half of what the glass takes off in its middle is gone: its first and last pixel. */
    private fun PixelMap.across(y: Int, middle: Int): IntRange? = edges(width, dark(middle, y)) { dark(it, y) }
    private fun PixelMap.down(x: Int, middle: Int): IntRange? = edges(height, dark(x, middle)) { dark(x, it) }
    private fun edges(size: Int, most: Float, at: (Int) -> Float): IntRange? =
        if (most < .03f) null else (0 until size).filter { at(it) > most / 2f }.let { it.first()..it.last() }
    private val IntRange.length get() = last - first + 1

    private fun near(expected: Float, actual: Float, within: Float, what: String) =
        assertTrue(abs(expected - actual) <= within, "$what: $actual, expected $expected within $within")

    /** The pictures of the iPhone's menu, 754.2 x 815.6 px at rest: milliseconds, width, height, and how far the middle is below its place. */
    @Test fun theOpeningIsTheIPhones() {
        val pictures = listOf(
            listOf(13f, 394.4f, 313.5f), listOf(32f, 432.4f, 374.3f), listOf(62f, 525.3f, 503.6f), listOf(80f, 586.0f, 583.0f), listOf(98f, 637.6f, 653.1f),
            listOf(157f, 743.1f, 799.9f), listOf(182f, 762.2f, 824.9f), listOf(218f, 773.1f, 837.7f), listOf(270f, 769.0f, 833.3f), listOf(349f, 757.3f, 819.4f),
        )
        for ((millis, width, height) in pictures) {
            near(width / 754.2f, MenuOpening.width(millis), .006f, "width at $millis ms")
            near(height / 815.6f, MenuOpening.height(millis), .008f, "height at $millis ms")
        }
        near(1f, MenuOpening.width(MenuOpening.Millis.toFloat()), .003f, "the width it ends with")
    }

    @Test fun theClosingIsTheIPhones() {
        // One picture's frame after another, 16.7 ms apart, from the first that shows it moving.
        listOf(1f, .84f, .675f, .535f, .415f, .315f).forEachIndexed { i, size -> near(size, MenuExit.scale(i * 16.67f), .05f, "size $i frames on") }
        assertTrue(MenuExit.alpha(MenuExit.millis.toFloat()) < .01f, "it is still seen when its picture goes")
    }

    private val inMenu = Offset(150f, 150f)

    @Composable private fun Menu(open: Boolean) = Box(Modifier.offset(40.dp, 40.dp).size(60.dp, 30.dp)) {
        DropdownMenu(open, {}) { Box(Modifier.size(250.dp, 200.dp)) }
    }

    @Test fun aMenuGrowsOutOfItsButtonAndShrinksAway() {
        var open by mutableStateOf(false)
        Film { Menu(open) }.use { film ->
            film.frames(3)
            film.change { open = true }
            val opening = film.frames(40)
            val x = 150; val y = 170
            val rest = opening.last()
            val wide = rest.across(y, x)!!.length; val high = rest.down(x, y)!!.length
            // 250 x 216 dp; at the sides, where no light falls on the rim, its outline of 2 px outside the glass counts as dark too.
            near(254f, wide.toFloat(), 2f, "the menu's width"); near(216f, high.toFloat(), 2f, "the menu's height")
            val widths = opening.map { it.across(y, x)?.length ?: 0 }
            println("MENU_MOTION opening $widths")
            // The button's middle is at 70 and the menu's at 165: the drop hangs about half way between them, from the first frame that shows it.
            val middles = opening.mapNotNull { frame -> frame.across(y, x)?.let { (it.first + it.last) / 2 } }
            println("MENU_MOTION middles $middles")
            assertTrue(middles.first() in 110..130 && middles.zipWithNext().all { (a, b) -> b >= a - 2 }, "it does not come from the button: $middles")
            assertTrue(widths[2] in 100..190, "it does not begin as a drop: $widths")
            assertTrue(widths.max() in wide + 3..wide + 10, "it does not swing past its size and back: $widths")
            assertTrue(widths.zipWithNext().all { (a, b) -> abs(a - b) <= 30 }, "it jumps: $widths")

            film.change { open = false }
            val closing = film.frames(14)
            val sizes = closing.map { it.across(y, x)?.length ?: 0 }
            println("MENU_MOTION closing $sizes")
            assertTrue(sizes[0] > wide * .7f, "it is gone in one frame: $sizes")
            assertTrue(sizes.takeWhile { it > 0 }.size in 3..9, "it takes another time than 50 to 150 ms: $sizes")
            assertTrue(sizes.zipWithNext().all { (a, b) -> b <= a }, "it grows as it goes: $sizes")
            assertEquals(0f, closing.last().dark(x, y), .004f, "something of the menu stays")
        }
    }

    /** With less motion a menu and a dialog are at their size and place in every frame that shows them, and only fade. */
    @Test fun withLessMotionTheyOnlyFade() {
        var menu by mutableStateOf(false); var dialog by mutableStateOf(false)
        Film(reduced = true) { Menu(menu); if (dialog) AlertDialog({}, { Text("OK") }, title = { Text("Io") }, text = { Text("A moon of Jupiter") }) }.use { film ->
            fun look(what: String, x: Int, y: Int, open: () -> Unit, close: () -> Unit) {
                // Against what is beside it: a dialog's scrim lies over the whole page and fades in with it.
                fun PixelMap.own(at: Int) = dark(at, y) - dark(4, y)
                fun PixelMap.panel() = edges(width, own(x)) { own(it) }
                film.frames(3)
                film.change(open)
                val opening = film.frames(30)
                film.change(close)
                val closing = film.frames(16)
                val rest = opening.last().panel()!!
                val seen = (opening + closing).mapNotNull { it.panel() }
                val shades = opening.map { it.own(x) }; val going = closing.map { it.own(x) }
                println("LESS_MOTION $what $rest, ${seen.toSet()}; $shades; $going")
                assertTrue(seen.all { abs(it.first - rest.first) <= 2 && abs(it.last - rest.last) <= 2 }, "$what moves: $seen")
                assertTrue(shades.count { it > .03f && it < shades.last() * .9f } >= 2, "$what does not fade in: $shades")
                assertTrue(going.count { it > .03f && it < shades.last() * .9f } >= 2, "$what does not fade out: $going")
                assertEquals(0f, going.last(), .004f, "something of the $what stays")
            }
            look("menu", 150, 170, { menu = true }, { menu = false })
            look("dialog", 180, 210, { dialog = true }, { dialog = false })
        }
    }

    @Test fun aMenuOnItsWayOutTakesNoTouch() {
        var open by mutableStateOf(true)
        var clicks = 0
        Film { Box(Modifier.fillMaxSize().clickable { clicks++ }) { Menu(open) } }.use { film ->
            film.frames(40)
            film.change { open = false }
            film.frame()
            film.click(inMenu)
            film.frames(2)
            assertEquals(1, clicks, "the page under a closing menu did not get the click")
        }
    }

    /** The app sets what the dialog reads to null and closes it with that: nothing of it may be composed again. */
    @Test fun aDialogFadesWithoutReadingWhatIsGone() {
        var name by mutableStateOf<String?>("Io")
        Film {
            if (name != null) AlertDialog({}, { Text("OK") }, title = { Text(name!!) }, text = { Text(name!!.repeat(12)) })
        }.use { film ->
            val opening = film.frames(30)
            val x = 180; val y = 210
            val scrim = Offset(20f, 20f)
            fun PixelMap.scrim() = dark(scrim.x.roundToInt(), scrim.y.roundToInt())
            val rest = opening.last()
            assertTrue(rest.scrim() > .02f && opening[1].scrim() < rest.scrim() * .6f, "the scrim does not fade in: ${opening.map { it.scrim() }}")
            film.change { name = null }
            val closing = film.frames(23)
            val panel = closing.map { it.dark(x, y) }
            println("DIALOG_MOTION closing $panel")
            // The first frame an animation is given is its beginning.
            assertTrue(panel[0] > .1f && panel[3] > .1f && panel[3] < panel[0] - .05f, "it does not fade: $panel")
            assertEquals(0f, panel.last(), .004f, "something of the dialog stays")
            assertEquals(0f, closing.last().scrim(), .004f, "the scrim stays")
        }
    }

    /** iOS 27.4's system alert: down from 1.2 of its size as it fades in, gone by fading alone, the page dimmed by .48 in dark. */
    @Test fun aDialogComesDownToItsSizeAndOnlyFadesOut() {
        var dialog by mutableStateOf(false)
        Film { if (dialog) AlertDialog({}, { Text("OK") }, title = { Text("Io") }, text = { Text("A moon of Jupiter") }) }.use { film ->
            fun PixelMap.own(at: Int) = dark(at, 210) - dark(4, 210)
            fun PixelMap.panel() = edges(width, own(180)) { own(it) }
            film.frames(3)
            film.change { dialog = true }
            val opening = film.frames(30)
            film.change { dialog = false }
            val closing = film.frames(23)
            val rest = opening.last().panel()!!
            val widths = opening.mapNotNull { it.panel()?.length }
            val going = closing.mapNotNull { it.panel()?.length }
            println("DIALOG_MOTION rest ${rest.length}, opening $widths, closing $going")
            near(.48f, opening.last().dark(4, 4), .01f, "the dimming in dark")
            assertTrue(widths.first() > rest.length * 1.03f, "it does not come down to its size: $widths")
            assertTrue(widths.all { it >= rest.length - 2 }, "it is smaller than itself on the way: $widths")
            assertTrue(going.all { abs(it - rest.length) <= 2 }, "it moves as it goes: $going")
        }
    }

    /** Closed again while it still opens, and opened again while it still closes. */
    @Test fun aMenuCanBeTurnedRoundAtAnyMoment() {
        var open by mutableStateOf(false)
        Film { Menu(open) }.use { film ->
            repeat(5) { i ->
                film.change { open = !open }
                film.frames(2 + i)
            }
            film.frames(40)
            near(254f, film.frame().across(170, 150)!!.length.toFloat(), 2f, "the menu's width after all that")
            film.change { open = false }
            assertEquals(0f, film.frames(14).last().dark(150, 170), .004f, "something of the menu stays")
        }
    }
}
