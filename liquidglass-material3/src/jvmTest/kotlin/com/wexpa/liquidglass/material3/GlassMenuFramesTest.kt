package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.util.concurrent.Executor
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.asCoroutineDispatcher
import com.wexpa.liquidglass.Glass

/**
 * An open [DropdownMenu] in every frame of 1/60 s, for faults that last one frame. The scene lives on the event thread and
 * its coroutines run there between the frames, as in a window: with [ImageComposeScene]'s own default they run at once, and
 * a pressed knob never showed the page.
 */
@OptIn(ExperimentalComposeUiApi::class)
class GlassMenuFramesTest {
    private val eventThread = Executor { SwingUtilities.invokeLater(it) }.asCoroutineDispatcher()

    private fun <T> onEventThread(block: () -> T): T {
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    /** 230 x 130 dp at 2 px per dp, settled: a menu takes half a second to open. */
    private inner class Film(content: @Composable () -> Unit) : AutoCloseable {
        private var nanos = 0L
        private val scene = onEventThread { ImageComposeScene(460, 260, Density(2f), LayoutDirection.Ltr, eventThread, content) }
        init { repeat(40) { frame() } }
        fun frame(): PixelMap = onEventThread { nanos += 16_666_667; scene.render(nanos).use { it.toComposeImageBitmap().toPixelMap() } }
        fun pointer(type: PointerEventType, at: Offset) = onEventThread { scene.sendPointerEvent(type, at, timeMillis = nanos / 1_000_000) }
        override fun close() = onEventThread { scene.close() }
    }

    private var switch = Rect.Zero

    /** A menu of 180 dp with one switch at its end. */
    @Composable private fun Menu(checked: Boolean, glass: Glass = GlassMaterialDefaults.menu, onChange: (Boolean) -> Unit) = Box(Modifier.size(20.dp)) {
        DropdownMenu(true, {}, glass = glass) {
            Row(Modifier.width(180.dp).padding(12.dp), Arrangement.End) { Switch(checked, onChange, Modifier.onGloballyPositioned { switch = it.boundsInRoot() }) }
        }
    }

    /** The page beside the menu, and the menu's glass with nothing on it. */
    private val page = Offset(450f, 250f)
    private val glass get() = Offset(switch.left / 2, switch.center.y)

    private fun PixelMap.rgb(at: Offset): List<Int> =
        this[at.x.roundToInt(), at.y.roundToInt()].let { c -> listOf(c.red, c.green, c.blue).map { (it * 255).roundToInt() } }
    private fun apart(a: List<Int>, b: List<Int>) = a.zip(b).maxOf { (x, y) -> abs(x - y) }

    /**
     * A colour scheme changes in one frame, the menu with the page. A colour between the menu's two is wrong as well: the old
     * glass over the new page is one. The [Scaffold] composes the page while it is measured, the menu after that.
     */
    @Test fun anOpenMenuChangesThemeWithThePage() {
        var dark by mutableStateOf(true)
        Film {
            // Read here and handed down, as an app does: a menu whose caller reads the state itself is not late.
            val shown = dark
            MaterialTheme(if (shown) darkColorScheme() else lightColorScheme()) {
                Scaffold { _ -> Box(Modifier.fillMaxSize()) { Menu(shown) { dark = it } } }
            }
        }.use { film ->
            val seen = ArrayList<Pair<List<Int>, List<Int>>>()
            fun look(count: Int) = repeat(count) { film.frame().let { seen += it.rgb(page) to it.rgb(glass) } }
            look(1)
            val rest = arrayListOf(seen.last())
            repeat(2) {
                film.pointer(PointerEventType.Press, switch.center); look(2)
                film.pointer(PointerEventType.Release, switch.center); look(6)
                rest += seen.last()
            }
            println("MENU_FRAMES page and menu at rest: $rest")
            assertTrue(apart(rest[0].first, rest[1].first) > 100 && apart(rest[0].second, rest[1].second) > 100, "the theme did not change: $rest")
            assertTrue(apart(rest[2].first, rest[0].first) <= 2 && apart(rest[2].second, rest[0].second) <= 2, "the menu did not come back with the page: $rest")
            // 2 levels for rounding.
            val wrong = seen.withIndex().filter { (_, s) -> rest.none { apart(it.first, s.first) <= 2 && apart(it.second, s.second) <= 2 } }
                .map { (i, s) -> "frame $i: page ${s.first}, menu ${s.second}" }
            assertTrue(wrong.isEmpty(), "the menu is at rest $rest, but in " + wrong.joinToString("; "))
        }
    }

    /**
     * The page is magenta, which no part of the switch is: its knob is white and its track green. So nothing in the knob may be
     * more magenta than the menu's own glass, which has the page behind it.
     *
     * The dark menu keeps 0.9 of the page's colour about its luma. Magenta's luma is 0.2848 x 255 = 72.6, the menu's grey there
     * `53.14 + 170.52 x - 95.22 x^2` = 94, so its glass is (255, 94 - 0.9 x 72.6 = 29, 255): 226 more red and blue than green,
     * against the page's 255.
     */
    @Test fun aPressedSwitchInAMenuNeverShowsThePage() = pressASwitchOverMagenta(null) { most, _ ->
        assertTrue(abs(most - 226) <= 6, "the menu's glass over magenta is $most magenta, not 226")
    }

    /**
     * The same on a menu that keeps no colour, whose glass is far from the page: a knob that showed only a part of the page
     * stands out against it, which it would not against glass nearly as magenta as the page.
     */
    @Test fun aPressedSwitchInAGreyMenuNeverShowsThePage() = pressASwitchOverMagenta(
        Glass(GlassMaterialDefaults.menu.style(false)!!.copy(chromaGain = Float.NaN), GlassMaterialDefaults.menu.style(true)!!.copy(chromaGain = Float.NaN))
    ) { most, bare -> assertTrue(bare > 2 * most, "the menu's glass is nearly as magenta as the page: $most and $bare") }

    private fun pressASwitchOverMagenta(glassOfMenu: Glass?, apartFromThePage: (most: Int, bare: Int) -> Unit) = Film {
        MaterialTheme(darkColorScheme()) {
            Scaffold { _ -> Box(Modifier.fillMaxSize().background(Color.Magenta)) { Menu(true, glassOfMenu ?: GlassMaterialDefaults.menu) {} } }
        }
    }.use { film ->
        fun magenta(c: List<Int>) = minOf(c[0], c[2]) - c[1]
        val rest = film.frame()
        val most = magenta(rest.rgb(glass)); val bare = magenta(rest.rgb(page))
        apartFromThePage(most, bare)
        // The middle half of the knob at rest: the held lens is larger, so its rim is outside.
        val middle = Offset(switch.left + (KnobSpec.KnobInset + KnobSpec.KnobTravel + KnobSpec.KnobWidth / 2).value * 2f, switch.center.y)
        val places = (-4..4).flatMap { i -> (-4..4).map { j -> middle + Offset(KnobSpec.KnobWidth.value * i / 8f, KnobSpec.KnobHeight.value * j / 8f) } }
        val wrong = ArrayList<String>()
        fun look(name: String, count: Int) = repeat(count) { i ->
            val c = film.frame().let { f -> places.map { f.rgb(it) } }.maxBy { magenta(it) }
            println("MENU_FRAMES $name $i: the knob's most magenta colour $c, ${magenta(c)} (menu $most, page $bare)")
            if (magenta(c) > most) wrong += "$name $i: $c"
        }
        film.pointer(PointerEventType.Press, switch.center); look("press", 6)
        film.pointer(PointerEventType.Release, switch.center); look("release", 6)
        assertTrue(wrong.isEmpty(), "the page shows through the knob: " + wrong.joinToString("; "))
    }
}
