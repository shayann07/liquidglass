package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * What is selected, or can be pressed, shows it by colour: on glass the scheme's accent stays the accent, light and dark.
 * Contrast is not a reason to darken it: that made a selected tab look like its neighbours (26 December 2026).
 */
@OptIn(ExperimentalTestApi::class)
class GlassSelectionColourTest {
    /** The least Oklab distance at which two small labels are told apart at a glance (authored). */
    private val clear = .15f

    private fun distance(a: Color, b: Color): Float {
        val p = a.convert(ColorSpaces.Oklab)
        val q = b.convert(ColorSpaces.Oklab)
        return sqrt((p.red - q.red) * (p.red - q.red) + (p.green - q.green) * (p.green - q.green) + (p.blue - q.blue) * (p.blue - q.blue))
    }

    /** Notes the content colour it is given, by name. */
    @Composable private fun Ink(name: String, seen: MutableMap<String, Color>) {
        seen[name] = LocalContentColor.current
        Box(Modifier.size(20.dp, 10.dp))
    }

    private fun inks(dark: Boolean, content: @Composable (MutableMap<String, Color>) -> Unit): Map<String, Color> {
        val seen = mutableMapOf<String, Color>()
        runDesktopComposeUiTest(420, 700, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        Scaffold(Modifier.size(420.dp, 700.dp)) { _ -> Column { content(seen) } }
                    }
                }
            }
            waitForIdle()
        }
        return seen
    }

    @Test fun aSelectedTabOrSegmentIsTheAccentAndTheOthersAreNot() {
        for (dark in listOf(false, true)) {
            val scheme = if (dark) darkColorScheme() else lightColorScheme()
            val seen = inks(dark) { seen ->
                NavigationBar {
                    repeat(2) { i -> NavigationBarItem(i == 0, {}, { Ink("bar icon $i", seen) }, label = { Ink("bar label $i", seen) }) }
                }
                SingleChoiceSegmentedButtonRow {
                    repeat(2) { i -> SegmentedButton(i == 0, {}, SegmentedButtonDefaults.itemShape(i, 2)) { Ink("segment $i", seen) } }
                }
                TabRow(0) { repeat(2) { i -> Tab(i == 0, {}, text = { Ink("tab $i", seen) }) } }
                NavigationRail(Modifier.size(80.dp, 200.dp)) {
                    repeat(2) { i -> NavigationRailItem(i == 0, {}, { Ink("rail icon $i", seen) }, label = { Ink("rail label $i", seen) }) }
                }
            }
            for (name in listOf("bar icon", "bar label", "segment", "tab", "rail icon", "rail label")) {
                val on = seen.getValue("$name 0")
                val off = seen.getValue("$name 1")
                val apart = distance(on, off)
                println("dark $dark, $name: selected $on, other $off, ${"%.3f".format(apart)} apart")
                assertTrue(apart >= clear, "dark $dark, $name: only $apart between the selected colour and the others'")
                assertEquals(scheme.primary, on, "dark $dark, $name, selected")
            }
            assertEquals(scheme.onSurface, seen.getValue("bar label 1"), "dark $dark, a tab that is not selected")
        }
    }

    @Test fun aGlassButtonsLabelIsTheAccent() {
        for (dark in listOf(false, true)) {
            val accent = (if (dark) darkColorScheme() else lightColorScheme()).primary
            val seen = inks(dark) { seen ->
                ElevatedButton(onClick = {}) { Ink("elevated", seen) }
                OutlinedButton(onClick = {}) { Ink("outlined", seen) }
                TextButton(onClick = {}) { Ink("text button on the page", seen) }
            }
            for ((name, ink) in seen) assertEquals(accent, ink, "dark $dark, $name")
        }
    }
}
