package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A dialog and a sheet still lie over a `Scaffold`'s bars: their scrim dims the bar's title. */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassScaffoldOverBarsTest {
    @Test fun aDialogLiesOverTheBars() = over { AlertDialog({}, { Text("OK") }, title = { Text("Title") }) }
    @Test fun aSheetLiesOverTheBars() = over { ModalBottomSheet({}) { Box(Modifier.fillMaxWidth().padding(40.dp)) { Text("Sheet") } } }

    private fun over(overlay: @Composable () -> Unit) = try {
        // What lies over what does not depend on what the glass looks like.
        LiquidGlassDiagnostics.standIn = true
        runDesktopComposeUiTest(360, 640, testTimeout = 6.minutes) {
            var open by mutableStateOf(false)
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) { MaterialTheme(darkColorScheme()) {
                    Scaffold(topBar = { TopAppBar({ Box(Modifier.size(20.dp).testTag("title").background(Color.Red)) }) }) { _ ->
                        Box(Modifier.fillMaxSize())
                        if (open) overlay()
                    }
                } }
            }
            fun red(): Float {
                waitForIdle()
                val at = onNodeWithTag("title", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center
                return onRoot().captureToImage().toPixelMap()[at.x.toInt(), at.y.toInt()].red
            }
            assertTrue(red() > .8f, "the title is not there")
            open = true
            val dimmed = red()
            // The scrim is black at .2: the red under it reads .8.
            assertTrue(dimmed < .9f, "the title is over what was opened: $dimmed")
        }
    } finally { LiquidGlassDiagnostics.standIn = false }

    /** The overlay draws the title from a recording made on the page: a change on the page has to reach it. */
    @Test fun aTitleThatChangesIsDrawnAnew() = try {
        LiquidGlassDiagnostics.standIn = true
        runDesktopComposeUiTest(360, 640, testTimeout = 6.minutes) {
            var color by mutableStateOf(Color.Red)
            var open by mutableStateOf(false)
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) { MaterialTheme(darkColorScheme()) {
                    Scaffold(topBar = { TopAppBar({ Box(Modifier.size(20.dp).testTag("title").background(color)) }) }) { _ ->
                        Box(Modifier.fillMaxSize())
                        if (open) AlertDialog({}, { Text("OK") })
                    }
                } }
            }
            fun seen(): Color {
                waitForIdle()
                val at = onNodeWithTag("title", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center
                return onRoot().captureToImage().toPixelMap()[at.x.toInt(), at.y.toInt()]
            }
            assertTrue(seen().red > .8f, "the title is not there")
            color = Color.Green
            seen().let { assertTrue(it.green > .8f && it.red < .2f, "the title kept its old picture: $it") }
            open = true
            waitForIdle()
            color = Color.Blue
            // Under a dialog's scrim in the dark, black at .48 (iOS's system alert): .52 of what is there.
            seen().let { assertTrue(it.blue in .47f.. .57f && it.green < .1f, "under a dialog the title kept its old picture: $it") }
        }
    } finally { LiquidGlassDiagnostics.standIn = false }

    @Test fun picturesOfAScrolledScreen() {
        for (dark in listOf(true, false)) runDesktopComposeUiTest(540, 960, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1.5f)) { MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                    Scaffold(
                        topBar = { TopAppBar({ Text("Busy") }, navigationIcon = { IconButton({}) { Text("<") } }, actions = { IconButton({}) { Text("+") } }) },
                        bottomBar = { NavigationBar { listOf("One", "Two", "Three", "Four").forEachIndexed { i, t -> NavigationBarItem(i == 0, {}, { Text("*") }, label = { Text(t) }) } } },
                    ) { padding ->
                        LazyColumn(Modifier.fillMaxSize(), LazyListState(2, 75), contentPadding = padding) {
                            items(20) { n ->
                                val band = listOf(Color(0xFFD03868), Color(0xFF6C1D5C), Color(0xFF9E9E9E))[n / 2 % 3]
                                Box(Modifier.fillMaxWidth().background(band).padding(horizontal = 12.dp, vertical = 6.dp)) {
                                    Card(Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Card $n")
                                            Text("A quieter line of text under the title")
                                        }
                                    }
                                }
                            }
                        }
                    }
                } }
            }
            waitForIdle()
            val file = File("build/reports/atlas/material3/bars-${if (dark) "dark" else "light"}.png").apply { parentFile.mkdirs() }
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", file)
        }
    }
}
