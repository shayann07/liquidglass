@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalTestApi::class)

package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.LiquidGlassTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import androidx.compose.material3.TopAppBar as M3TopAppBar

/** Glass laid over a whole `Scaffold`, as an open drawer is, lies over its top bar too and is not blurred or faint there. */
class GlassOverScaffoldTest {
    @Test fun aDrawerIsWholeOverTheTopBar() {
        for (dark in listOf(true, false)) {
            val ours = screen(dark, ours = true)
            val plain = screen(dark, ours = false)
            // The coloured panel begins 12 dp from the top; the bar is 64 dp high.
            for (y in listOf(20, 40, 60, 70, 100)) for (x in listOf(60, 120, 180)) {
                val at = ours[x, y].green - plain[x, y].green
                assertTrue(abs(at) < .02f, "dark=$dark: the drawer differs by $at at $x, $y from one over a bar that does nothing to it")
            }
        }
    }

    /** The bar's button, its title and glass in the content, which is composed after the drawer, all lie under it. */
    @Test fun aDrawerHidesTheBarsButtonAndTitle() {
        for (dark in listOf(true, false)) {
            val full = screen(dark, ours = true, full = true)
            val empty = screen(dark, ours = true)
            // The opaque panel in the drawer reaches from 12 to 212 dp across; the button, the title and the card lie within that.
            for (y in listOf(24, 32, 40, 48, 100, 140)) for (x in 20..200 step 4) {
                val at = maxOf(abs(full[x, y].red - empty[x, y].red), abs(full[x, y].green - empty[x, y].green), abs(full[x, y].blue - empty[x, y].blue))
                assertTrue(at < .02f, "dark=$dark: what is under the drawer shows through it by $at at $x, $y")
            }
            // Beside the drawer the bar and the card are there.
            assertTrue((320..480 step 2).any { abs(full[it, 110].green - empty[it, 110].green) > .02f }, "dark=$dark: no card beside the drawer")
        }
    }

    private fun screen(dark: Boolean, ours: Boolean, full: Boolean = false): PixelMap {
        lateinit var pixels: PixelMap
        runDesktopComposeUiTest(500, 400, testTimeout = 4.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                        LiquidGlassTheme(dark = dark) {
                            val clear = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent)
                            Box(Modifier.fillMaxSize()) {
                                Scaffold(topBar = {
                                    if (full) TopAppBar({ Text("Library") }, navigationIcon = { IconButton({}) { Text("<") } })
                                    else if (ours) TopAppBar({ Text("") }) else M3TopAppBar({ Text("") }, colors = clear)
                                }) { inner ->
                                    if (full) LazyColumn(contentPadding = inner) { items(3) { Card(Modifier.fillMaxWidth().height(120.dp)) { Text("Card") } } }
                                }
                                ModalDrawerSheet(Modifier.width(300.dp)) {
                                    Box(Modifier.width(200.dp).height(300.dp).background(Color(0xFFE08040)))
                                }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            pixels = onRoot().captureToImage().toPixelMap()
        }
        return pixels
    }
}
