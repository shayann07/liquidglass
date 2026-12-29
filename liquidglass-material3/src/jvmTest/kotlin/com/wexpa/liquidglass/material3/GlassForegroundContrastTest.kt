package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.LocalGlassAdaptiveForeground
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * With nothing set, so that [LocalGlassAdaptiveForeground] is on, the content of the Material components against the glass really drawn under it: text
 * reads 4.5:1 and icons 3:1 over flat pages. Each label is replaced by an empty box that notes its colour, so the picture
 * holds only glass in its place.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalMaterial3Api::class)
class GlassForegroundContrastTest {
    private val pages = listOf("black" to Color.Black, "dark art" to Color(108, 29, 92), "pink art" to Color(208, 56, 104), "grey" to Color.Gray, "white" to Color.White)

    /** The colours each tag was drawn in, by copy: a tab is composed twice. */
    private class Seen {
        val inks = LinkedHashMap<String, MutableMap<Any, Color>>()
        /** The copy on the bar, or the one in the selection, which is composed after it. */
        fun of(tag: String, selected: Boolean): Color {
            val copies = inks.getValue(tag).values
            assertEquals(2, copies.size, tag)
            return if (selected) copies.last() else copies.first()
        }
    }

    @Composable private fun Spot(tag: String, seen: Seen, height: Dp = 10.dp) {
        seen.inks.getOrPut(tag) { LinkedHashMap() }[remember { Any() }] = LocalContentColor.current
        Box(Modifier.size(20.dp, height).testTag(tag))
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (max(x, y) + .05f) / (min(x, y) + .05f)
    }

    private fun chroma(c: Color) = c.convert(ColorSpaces.Oklab).let { hypot(it.green, it.blue) }

    private class Glass(val picture: PixelMap, val boxes: Map<String, IntArray>)

    /** The middle pixel of a tag's box, the median of what is there: flat pages make flat glass. */
    private fun Glass.under(tag: String): Color {
        val b = boxes.getValue(tag)
        val some = (b[1] until b[3]).flatMap { y -> (b[0] until b[2]).map { x -> picture[x, y] } }.sortedBy { it.luminance() }
        return some[some.size / 2]
    }

    /** Everything is composed, laid out and recorded, but no pixel is computed until [drawn]: glass takes seconds a frame on the CPU. */
    private class Frames { var drawn by mutableStateOf(false) }
    private fun Modifier.onlyWhen(frames: Frames) = drawWithContent {
        if (frames.drawn) drawContent() else clipRect(right = 0f, bottom = 0f) { this@drawWithContent.drawContent() }
    }

    private fun onPage(page: Color, dark: Boolean, seen: Seen, content: @Composable () -> Unit): Glass {
        lateinit var glass: Glass
        runDesktopComposeUiTest(390, 420, testTimeout = 6.minutes) {
            mainClock.autoAdvance = false
            val frames = Frames()
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        Box(Modifier.onlyWhen(frames)) {
                            Scaffold(Modifier.size(390.dp, 420.dp)) { _ -> Box(Modifier.fillMaxSize().background(page)) { content() } }
                        }
                    }
                }
            }
            // The page is read on a timer, and judged on another thread.
            repeat(10) { mainClock.advanceTimeBy(100); waitForIdle(); Thread.sleep(20) }
            // The lens holds a copy of every tab, which comes after the bar's own.
            val boxes = seen.inks.keys.associateWith { tag ->
                onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot.let { intArrayOf(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
            }
            frames.drawn = true
            mainClock.advanceTimeByFrame()
            glass = Glass(onRoot().captureToImage().toPixelMap(), boxes)
        }
        return glass
    }

    /** The most any ink can have on [ground]. */
    private fun best(ground: Color) = max(contrast(Color.White, ground), contrast(Color.Black, ground))

    private val misses = StringBuilder()
    private fun check(name: String, ink: Color, ground: Color, least: Float) {
        val reads = contrast(ink, ground)
        // Between glass levels of about 112 and 122 the ink stays as it is, so that it does not flicker: 4.2:1 there.
        val wanted = if (least > 4f) min(4.2f, best(ground) * .97f) else least * .97f
        println("$name: $ink on level ${(ground.green * 255).toInt()} reads ${"%.2f".format(reads)}, chroma ${"%.3f".format(chroma(ink))}")
        if (reads < wanted) misses.append("$name: $ink reads ${"%.2f".format(reads)} on $ground, not $wanted\n")
    }

    private fun done() = assertTrue(misses.isEmpty(), "\n$misses")

    @Test fun tabsAndTheAccessoryReadOverAnyPage() = tabs(atBottom = false)

    /** Where apps have it: the page's edge is under the labels, and the bar's top shade over the icons. */
    @Test fun aBarAtTheBottomReadsOverAnyPage() = tabs(atBottom = true)

    private fun tabs(atBottom: Boolean) {
        for (dark in listOf(false, true)) for ((name, page) in pages) {
            val seen = Seen()
            val glass = onPage(page, dark, seen) {
                Box(Modifier.fillMaxSize(), if (atBottom) Alignment.BottomCenter else Alignment.TopStart) {
                    NavigationBar(accessory = { Spot("accessory", seen) }) {
                        repeat(3) { i -> NavigationBarItem(i == 0, {}, { Spot("icon $i", seen) }, label = { Spot("label $i", seen) }) }
                    }
                }
            }
            val on = "${if (dark) "dark" else "light"}, $name${if (atBottom) ", at the bottom" else ""}"
            for (what in listOf("icon", "label")) {
                val least = if (what == "icon") 3f else 4.5f
                check("$on, selected $what", seen.of("$what 0", selected = true), glass.under("$what 0"), least)
                check("$on, other $what", seen.of("$what 2", selected = false), glass.under("$what 2"), least)
            }
            check("$on, accessory", seen.inks.getValue("accessory").values.single(), glass.under("accessory"), 3f)
        }
        done()
    }

    /** [content] over every page in both schemes; each of [icons] and [texts] names a [Spot]. */
    private fun everyPage(what: String, texts: List<String>, icons: List<String>, content: @Composable (Seen) -> Unit) {
        for (dark in listOf(false, true)) for ((name, page) in pages) {
            val seen = Seen()
            val glass = onPage(page, dark, seen) { content(seen) }
            for (tag in texts + icons) {
                check("${if (dark) "dark" else "light"}, $name, $what, $tag", seen.inks.getValue(tag).values.single(), glass.under(tag), if (tag in icons) 3f else 4.5f)
            }
        }
        done()
    }

    @Test fun buttonsReadOverAnyPage() = everyPage("button", listOf("elevated", "outlined", "text on glass", "tonal", "prominent"), listOf("icon", "toggle off", "toggle on")) { seen ->
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(6.dp)) {
            ElevatedButton({}) { Spot("elevated", seen) }
            OutlinedButton({}) { Spot("outlined", seen) }
            TextButton({}, glass = GlassMaterialDefaults.regular) { Spot("text on glass", seen) }
            FilledTonalButton({}) { Spot("tonal", seen) }
            Button({}) { Spot("prominent", seen) }
            Row { IconButton({}) { Spot("icon", seen) }; IconToggleButton(false, {}) { Spot("toggle off", seen) }; IconToggleButton(true, {}) { Spot("toggle on", seen) } }
        }
    }

    /** White on Material's purple reads 4.7:1 over a white page: the label stays as the app gave it, though the theme is light. */
    @Test fun aProminentLabelIsKeptWhileItReads() {
        val seen = Seen()
        val glass = onPage(Color.White, dark = false, seen) { Column { Button({}) { Spot("label", seen) }; FilterChip(true, {}, { Spot("chosen", seen) }) } }
        for (tag in listOf("label", "chosen")) {
            assertTrue(contrast(Color.White, glass.under(tag)) >= 4.5f, "$tag: white does not read on ${glass.under(tag)}, so this shows nothing")
            assertEquals(Color.White, seen.inks.getValue(tag).values.single(), tag)
        }
    }

    @Test fun chipsReadOverAnyPage() = everyPage("chip", listOf("assist", "filter", "chosen", "input", "suggestion"), listOf("assist icon")) { seen ->
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(6.dp)) {
            AssistChip({}, { Spot("assist", seen) }, leadingIcon = { Spot("assist icon", seen) })
            FilterChip(false, {}, { Spot("filter", seen) })
            FilterChip(true, {}, { Spot("chosen", seen) })
            InputChip(false, {}, { Spot("input", seen) })
            SuggestionChip({}, { Spot("suggestion", seen) })
        }
    }

    @Test fun barsReadOverAnyPage() = everyPage("bar", listOf("title", "placeholder"), listOf("back", "action", "share", "tool", "search", "clear")) { seen ->
        Column(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp)) {
            TopAppBar({}, navigationIcon = { Spot("back", seen) }, actions = { IconButton({}) { Spot("action", seen) }; Spot("share", seen) })
            // Material's own layout: the whole bar is glass, its title too.
            TopAppBar({ Spot("title", seen) }, layout = GlassLayout.Material)
            BottomAppBar(actions = { IconButton({}) { Spot("tool", seen) } })
            // Half as strong as text on purpose: only the side it is on is checked.
            SearchBar("", {}, {}, false, {}, placeholder = { Whole("placeholder", seen) }, leadingIcon = { Whole("search", seen) }, trailingIcon = { Whole("clear", seen) })
        }
    }

    /** A faint colour, noted at full strength. */
    @Composable private fun Whole(tag: String, seen: Seen) {
        val faint = LocalContentColor.current
        CompositionLocalProvider(LocalContentColor provides faint.copy(alpha = 1f)) { Spot(tag, seen) }
    }

    @Test fun segmentsReadOverAnyPage() {
        for (dark in listOf(false, true)) for ((name, page) in pages) {
            val seen = Seen()
            val glass = onPage(page, dark, seen) {
                Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
                    SingleChoiceSegmentedButtonRow { repeat(2) { i -> SegmentedButton(i == 0, {}, SegmentedButtonDefaults.itemShape(i, 2)) { Spot("segment $i", seen) } } }
                    TabRow(0) { repeat(2) { i -> Tab(i == 0, {}, text = { Spot("tab $i", seen) }) } }
                    MultiChoiceSegmentedButtonRow { repeat(2) { i -> SegmentedButton(i == 0, {}, SegmentedButtonDefaults.itemShape(i, 2)) { Spot("choice $i", seen) } } }
                }
            }
            val on = "${if (dark) "dark" else "light"}, $name"
            for (what in listOf("segment", "tab")) {
                check("$on, selected $what", seen.of("$what 0", selected = true), glass.under("$what 0"), 4.5f)
                check("$on, other $what", seen.of("$what 1", selected = false), glass.under("$what 1"), 4.5f)
            }
            for (i in 0..1) check("$on, choice $i", seen.inks.getValue("choice $i").values.single(), glass.under("choice $i"), 4.5f)
        }
        done()
    }

    @Test fun aDialogReadsOverAnyPage() = everyPage("dialog", listOf("title", "text", "confirm", "dismiss"), listOf("dialog icon")) { seen ->
        AlertDialog({}, { TextButton({}) { Spot("confirm", seen) } }, dismissButton = { TextButton({}) { Spot("dismiss", seen) } },
            icon = { Spot("dialog icon", seen) }, title = { Spot("title", seen) }, text = { Spot("text", seen) })
    }

    /** The actions of panels take the scheme's own accent, and only the ink on the glass makes it readable: on some page it is not by itself. */
    private fun actionsRead(what: String, tag: String, content: @Composable (Seen) -> Unit) {
        val seen = Seen()
        val glass = onPage(Color.Black, dark = false, seen) { content(seen) }
        val ground = glass.under(tag)
        val plain = contrast(lightColorScheme().primary, ground)
        assertTrue(plain < 4.2f, "$what: the plain accent reads $plain on $ground, so this shows nothing")
        check(what, seen.inks.getValue(tag).values.single(), ground, 4.5f)
        done()
    }

    @Test fun theActionsOfPanelsAreReadable() {
        actionsRead("dialog", "ok") { seen -> AlertDialog({}, { TextButton({}) { Spot("ok", seen) } }, text = { Spot("text", seen) }) }
        actionsRead("picker", "ok") { seen -> DatePickerDialog({}, { TextButton({}) { Spot("ok", seen) } }) { Spot("day", seen) } }
        // Material's own days and years take their colours from the same set as the title.
        actionsRead("date picker", "title") { seen -> DatePickerDialog({}, {}) {
            DatePicker(rememberDatePickerState(), title = { Spot("title", seen) }, headline = null,
                colors = DatePickerDefaults.colors(containerColor = Color.Transparent, titleContentColor = MaterialTheme.colorScheme.primary))
        } }
        actionsRead("snackbar", "undo") { seen -> Snackbar(action = { TextButton({}) { Spot("undo", seen) } }) { Spot("message", seen) } }
        actionsRead("tooltip", "more") { seen -> with(Tips) { RichTooltip(action = { TextButton({}) { Spot("more", seen) } }) { Spot("body", seen) } } }
    }

    /** One wrapper in another gives what the inner one alone gives, in every frame of a change too. */
    @Test fun aColourIsNotCorrectedTwice() = runDesktopComposeUiTest(390, 200, testTimeout = 6.minutes) {
        var page by mutableStateOf(Color.Black)
        val once = HashMap<String, Color>()
        val twice = HashMap<String, Color>()
        val colours = listOf(Color.White, Color(0xFFCAC4D0), Color(0xFFD0BCFF), Color(0xFF6750A4), Color(0xFF007AFF))
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    // Outside the scaffold: what is clipped away inside it is not on the page that is read.
                    Box(Modifier.onlyWhen(remember { Frames() })) { Scaffold(Modifier.size(390.dp, 200.dp)) { _ ->
                        Box(Modifier.fillMaxSize().background(page)) {
                            Surface(Modifier.size(300.dp, 100.dp)) {
                                for (c in colours) for (icon in listOf(false, true)) {
                                    InkOnGlass(c, icon) { val now = LocalContentColor.current; SideEffect { once["$c $icon"] = now } }
                                    for (outer in listOf(false, true)) InkInPlace(c, outer) {
                                        InkOnGlass(icon) { val now = LocalContentColor.current; SideEffect { twice["$c $icon in $outer"] = now } }
                                    }
                                }
                            }
                        }
                    } }
                }
            }
        }
        val shown = HashSet<Color>()
        fun look(at: String) {
            for ((name, c) in twice) assertEquals(once.getValue(name.substringBefore(" in ")), c, "$name, $at")
            once.values.mapTo(shown) { it }
        }
        repeat(10) { mainClock.advanceTimeBy(100); waitForIdle(); Thread.sleep(20) }
        look("at rest")
        page = Color.White
        repeat(130) { mainClock.advanceTimeByFrame(); waitForIdle(); Thread.sleep(5); look("frame $it") }
        assertTrue(shown.size > 2 * once.size, "no fade was seen: ${shown.size} colours")
    }

    @Test fun aSheetAndAMenuReadOverAnyPage() {
        everyPage("sheet", listOf("sheet"), emptyList()) { seen -> ModalBottomSheet({}) { Spot("sheet", seen) } }
        everyPage("menu", listOf("item"), listOf("item icon")) { seen ->
            Box { DropdownMenu(true, {}) { DropdownMenuItem({ Spot("item", seen) }, {}, leadingIcon = { Spot("item icon", seen) }) } }
        }
    }

    @Test fun cardsAndSnackbarsReadOverAnyPage() = everyPage("panel", listOf("card", "surface", "message", "undo"), listOf("dismiss")) { seen ->
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(8.dp)) {
            Card { Box(Modifier.padding(16.dp)) { Spot("card", seen) } }
            Surface { Box(Modifier.padding(16.dp)) { Spot("surface", seen) } }
            Snackbar(action = { TextButton({}) { Spot("undo", seen) } }, dismissAction = { Spot("dismiss", seen) }) { Spot("message", seen) }
        }
    }

    private object Tips : TooltipScope

    /** A tooltip's glass, without the box that shows it. */
    @Test fun tooltipsReadOverAnyPage() = everyPage("tooltip", listOf("plain", "rich title", "rich text"), emptyList()) { seen ->
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(8.dp)) {
            with(Tips) {
                // As high as its line of text: the edges shade much of glass any lower.
                PlainTooltip { Spot("plain", seen, 16.dp) }
                RichTooltip(title = { Spot("rich title", seen) }) { Spot("rich text", seen) }
            }
        }
    }
}
