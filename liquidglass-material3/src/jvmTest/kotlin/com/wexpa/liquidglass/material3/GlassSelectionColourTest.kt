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
    /**
     * The least Oklab distance between a selected label and the others (authored). Material's own dark scheme has .114 between its
     * primary and onSurface, its light one .30; the darkened accents of 26 December, alike on the phone, had .04 in light and .07 in dark.
     */
    private val clear = .1f

    /** Two inks this close were not told apart on the phone, see [clear]. */
    private val alike = .04f

    private fun distance(a: Color, b: Color): Float {
        val p = a.convert(ColorSpaces.Oklab)
        val q = b.convert(ColorSpaces.Oklab)
        return sqrt((p.red - q.red) * (p.red - q.red) + (p.green - q.green) * (p.green - q.green) + (p.blue - q.blue) * (p.blue - q.blue))
    }

    /** Notes every content colour it is given, by name: a bar composes each tab twice, once as selected and once not. */
    @Composable private fun Ink(name: String, seen: MutableMap<String, Set<Color>>) {
        seen[name] = seen[name].orEmpty() + LocalContentColor.current
        Box(Modifier.size(20.dp, 10.dp))
    }

    private fun inks(dark: Boolean, content: @Composable (MutableMap<String, Set<Color>>) -> Unit): Map<String, Set<Color>> {
        val seen = mutableMapOf<String, Set<Color>>()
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

    /** The accent marks a tab of the bar and of the rail. In a segmented control the thumb alone does, as on iOS: every label has one colour (29 December 2026). */
    @Test fun aSelectedTabIsTheAccentAndASegmentIsNot() {
        for (dark in listOf(false, true)) {
            val scheme = if (dark) darkColorScheme() else lightColorScheme()
            val seen = inks(dark) { seen ->
                NavigationBar { repeat(2) { i -> NavigationBarItem(i == 0, {}, { Ink("bar icon", seen) }, label = { Ink("bar label", seen) }) } }
                SingleChoiceSegmentedButtonRow {
                    repeat(2) { i -> SegmentedButton(i == 0, {}, SegmentedButtonDefaults.itemShape(i, 2)) { Ink("segment", seen) } }
                }
                TabRow(0) { repeat(2) { i -> Tab(i == 0, {}, text = { Ink("tab", seen) }) } }
                NavigationRail(Modifier.size(80.dp, 200.dp)) {
                    repeat(2) { i -> NavigationRailItem(i == 0, {}, { Ink("rail icon", seen) }, label = { Ink("rail label", seen) }) }
                }
            }
            for ((name, inks) in seen) {
                println("dark $dark, $name: $inks")
                // On the thumb a label may be a little lighter or darker to stay readable; [alike] is what two inks may differ by.
                if (name == "segment" || name == "tab") { for (ink in inks) assertTrue(distance(ink, scheme.onSurface) < alike, "dark $dark, $name: $ink"); continue }
                assertEquals(2, inks.size, "dark $dark, $name: one colour for the selected and one for the others, not $inks")
                val apart = distance(inks.first(), inks.last())
                // A rail's other items are Material's own onSurfaceVariant, which is nearer (.08 in its dark scheme) and not ours to move.
                if (!name.startsWith("rail")) assertTrue(apart >= clear, "dark $dark, $name: only $apart between the selected colour and the others', $inks")
                assertTrue(scheme.primary in inks, "dark $dark, $name: the selected one is not the accent, $inks")
            }
            assertEquals(6, seen.size)
            for (name in listOf("bar icon", "bar label")) assertTrue(scheme.onSurface in seen.getValue(name), "dark $dark, $name")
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
            for ((name, ink) in seen) assertEquals(setOf(accent), ink, "dark $dark, $name")
        }
    }
}
