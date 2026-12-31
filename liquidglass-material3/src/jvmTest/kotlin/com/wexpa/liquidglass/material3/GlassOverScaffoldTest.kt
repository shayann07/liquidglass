@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalTestApi::class)

package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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

    private fun screen(dark: Boolean, ours: Boolean): PixelMap {
        lateinit var pixels: PixelMap
        runDesktopComposeUiTest(500, 400, testTimeout = 4.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                        LiquidGlassTheme(dark = dark) {
                            val clear = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent)
                            Box(Modifier.fillMaxSize()) {
                                Scaffold(topBar = { if (ours) TopAppBar({ Text("") }) else M3TopAppBar({ Text("") }, colors = clear) }) { _ -> }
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
