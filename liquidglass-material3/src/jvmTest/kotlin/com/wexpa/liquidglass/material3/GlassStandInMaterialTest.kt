@file:OptIn(ExperimentalMaterial3Api::class)

package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics
import kotlin.math.max
import kotlin.math.min
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The Material components where there is no shader (Android 12 and older): each one's content colour reads on what is
 * drawn under it, in both schemes, over a white and over a black page. The shaders are turned off with
 * [LiquidGlassDiagnostics.standIn].
 */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassStandInMaterialTest {
    @BeforeTest fun withoutShaders() { LiquidGlassDiagnostics.standIn = true }
    @AfterTest fun reset() = LiquidGlassDiagnostics.reset()

    private val probes = HashMap<String, Pair<Rect, Color>>()

    /** An empty place where a component's label goes: remembers where it is and the colour a label would have. */
    @Composable private fun Probe(name: String) {
        val ink = LocalContentColor.current
        Box(Modifier.size(24.dp, 12.dp).onGloballyPositioned { probes[name] = it.boundsInRoot() to ink })
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (max(x, y) + .05f) / (min(x, y) + .05f)
    }

    private fun check(dark: Boolean, page: Color, content: @Composable () -> Unit): List<String> {
        probes.clear()
        lateinit var p: PixelMap
        runDesktopComposeUiTest(420, 900, testTimeout = 4.minutes) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        Scaffold(Modifier.size(420.dp, 900.dp)) { _ ->
                            Box(Modifier.fillMaxSize().background(page)) { content() }
                        }
                    }
                }
            }
            mainClock.advanceTimeBy(1500)
            p = onRoot().captureToImage().toPixelMap()
        }
        assertTrue(probes.isNotEmpty(), "nothing was measured")
        return probes.mapNotNull { (name, at) ->
            val (r, ink) = at
            var least = Float.MAX_VALUE
            for (y in r.top.toInt() until r.bottom.toInt() step 3) for (x in r.left.toInt() until r.right.toInt() step 4)
                if (x in 0 until p.width && y in 0 until p.height) least = min(least, contrast(p[x, y], ink))
            if (least >= 4.5f) null else "$name, ${if (dark) "dark" else "light"} over $page: $ink reads $least"
        }
    }

    private fun everywhere(content: @Composable () -> Unit) {
        val failures = listOf(false, true).flatMap { dark -> listOf(Color.White, Color.Black).flatMap { check(dark, it, content) } }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test fun buttonsChipsAndCards() = everywhere {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button({}) { Probe("Button") }
            FilledTonalButton({}) { Probe("FilledTonalButton") }
            ElevatedButton({}) { Probe("ElevatedButton") }
            OutlinedButton({}) { Probe("OutlinedButton") }
            IconButton({}) { Probe("IconButton") }
            FilledIconButton({}) { Probe("FilledIconButton") }
            FloatingActionButton({}) { Probe("FloatingActionButton") }
            AssistChip({}, { Probe("AssistChip") })
            FilterChip(true, {}, { Probe("FilterChip selected") })
            FilterChip(false, {}, { Probe("FilterChip") })
            Snackbar { Probe("Snackbar") }
            Card { Box(Modifier.padding(16.dp)) { Probe("Card") }; Button({}, Modifier.padding(8.dp)) { Probe("Button on a card") } }
            Card { OutlinedButton({}, Modifier.padding(8.dp)) { Probe("OutlinedButton on a card") } }
        }
    }

    @Test fun barsAndSegments() = everywhere {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(true, {}, CircleShape) { Probe("segment selected") }
                SegmentedButton(false, {}, CircleShape) { Probe("segment") }
            }
            MultiChoiceSegmentedButtonRow {
                SegmentedButton(true, {}, CircleShape) { Probe("toggle checked") }
                SegmentedButton(false, {}, CircleShape) { Probe("toggle") }
            }
            NavigationBar(accessory = { Probe("accessory") }) {
                NavigationBarItem(true, {}, { Probe("tab icon selected") }, label = { Probe("tab label selected") })
                NavigationBarItem(false, {}, { Probe("tab icon") }, label = { Probe("tab label") })
            }
        }
    }

    @Test fun menu() = everywhere {
        Box(Modifier.padding(100.dp)) {
            DropdownMenu(expanded = true, onDismissRequest = {}) { DropdownMenuItem(text = { Probe("menu item") }, onClick = {}) }
        }
    }

    @Test fun dialog() = everywhere {
        AlertDialog(onDismissRequest = {}, confirmButton = { TextButton({}) { Probe("dialog confirm") } },
            dismissButton = { TextButton({}) { Probe("dialog dismiss") } }, title = { Probe("dialog title") }, text = { Probe("dialog text") })
    }

    @Test fun sheet() = everywhere {
        ModalBottomSheet(onDismissRequest = {}) {
            Column(Modifier.padding(24.dp)) { Probe("sheet text"); Button({}) { Probe("sheet button") } }
        }
    }

    /** A switch at the centre of a 300 x 200 px [page], held. */
    private fun heldSwitch(dark: Boolean, checked: Boolean, page: Color): PixelMap {
        lateinit var p: PixelMap
        runDesktopComposeUiTest(300, 200, testTimeout = 4.minutes) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        Scaffold(Modifier.size(150.dp, 100.dp)) { _ ->
                            Box(Modifier.fillMaxSize().background(page), Alignment.Center) { Switch(checked, {}, Modifier.testTag("switch")) }
                        }
                    }
                }
            }
            mainClock.advanceTimeBy(500)
            onNodeWithTag("switch").performTouchInput { down(center) }
            mainClock.advanceTimeBy(600)
            p = onRoot().captureToImage().toPixelMap()
        }
        return p
    }

    /** The knob outgrows the track, so on a white page only its shadow shows where it ends. */
    @Test fun aHeldSwitchKnobHasAnEdgeOnAWhitePage() {
        for (checked in listOf(false, true)) {
            val p = heldSwitch(dark = false, checked, Color.White)
            val x = 150 + (if (checked) 22 else -22)
            val below = (100 until 200).minOf { y -> p[x, y].red }
            assertTrue(below < .97f, "checked=$checked: nothing between the knob and the page, darkest $below")
            assertTrue(p[x, 198].red > .99f, "checked=$checked: the page itself is ${p[x, 198]}")
        }
    }

    @Test fun aHeldSwitchKnobStaysWhite() {
        for (dark in listOf(false, true)) for (checked in listOf(false, true)) {
            val p = heldSwitch(dark, checked, if (dark) Color.Black else Color.White)
            // The knob lies 11 dp either side of the switch's centre; its middle is well inside it.
            val knob = p[150 + (if (checked) 22 else -22), 100]
            assertTrue(knob.luminance() > .9f, "dark=$dark checked=$checked: the held knob is $knob")
        }
    }
}
