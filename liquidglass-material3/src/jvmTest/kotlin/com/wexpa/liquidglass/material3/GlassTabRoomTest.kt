package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** Room for a finger on a segmented control 45 dp high, as iOS's is, and room for a tab's label at a large text size. */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassTabRoomTest {
    @Test fun aFingerJustOverOrUnderASegmentedControlOnASheetPressesIt() = try {
        // Where a finger lands does not depend on what the glass looks like.
        LiquidGlassDiagnostics.standIn = true
        runDesktopComposeUiTest(390, 600, testTimeout = 6.minutes) { tapsOnASheet() }
    } finally { LiquidGlassDiagnostics.standIn = false }

    private fun DesktopComposeUiTest.tapsOnASheet() {
        var selected by mutableIntStateOf(0)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) { MaterialTheme(darkColorScheme()) {
                Scaffold(Modifier.size(390.dp, 600.dp)) { _ ->
                    ModalBottomSheet(onDismissRequest = {}) {
                        Column(Modifier.height(200.dp)) {
                            SingleChoiceSegmentedButtonRow(Modifier.testTag("row")) {
                                for (i in 0..1) SegmentedButton(selected == i, { selected = i }, SegmentedButtonDefaults.itemShape(i, 2)) { Text("Item $i") }
                            }
                        }
                    }
                }
            } }
        }
        waitForIdle()
        val row = onNodeWithTag("row", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(45f, row.height, .5f, "the control is as high as it is drawn")
        // 48 dp for a finger: 1.5 dp more on each side.
        for ((name, at, wanted) in listOf(
            Triple("1 dp over it", Offset(row.left + row.width * .75f, row.top - 1f), 1),
            Triple("1 dp under it", Offset(row.left + row.width * .25f, row.bottom + 1f), 0),
            Triple("on it", Offset(row.left + row.width * .75f, row.center.y), 1),
            Triple("3.5 dp under it, which is outside", Offset(row.left + row.width * .25f, row.bottom + 3.5f), 1),
        )) {
            onRoot().performTouchInput { click(at) }
            waitForIdle()
            assertEquals(wanted, selected, name)
        }
    }

    @Test fun aTabsLabelIsNotCutAtALargeTextSize() = runDesktopComposeUiTest(412, 200, testTimeout = 6.minutes) {
        val labels = listOf("Planets", "Moons", "Saved")
        for (fontScale in listOf(1f, 2f)) {
            val texts = HashMap<String, TextLayoutResult>()
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) { MaterialTheme(darkColorScheme()) {
                    Scaffold(Modifier.size(412.dp, 200.dp), bottomBar = {
                        NavigationBar(accessory = { Box(Modifier.size(24.dp)) }) {
                            labels.forEachIndexed { i, label ->
                                NavigationBarItem(i == 0, {}, icon = { Box(Modifier.size(24.dp).background(Color.White)) },
                                    label = { Text(label, Modifier.testTag(label), onTextLayout = { texts[label] = it }) })
                            }
                        }
                    }) { _ -> Box(Modifier.fillMaxSize()) }
                } }
            }
            waitForIdle()
            val file = File("build/held-colour/labels-$fontScale.png").apply { parentFile.mkdirs() }
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", file)
            for (label in labels) {
                val t = texts.getValue(label)
                println("LABEL $label at $fontScale: ${t.size}, ${t.lineCount} lines, cut ${t.hasVisualOverflow}")
                assertTrue(t.lineCount == 1 && !t.hasVisualOverflow, "$label at $fontScale: ${t.lineCount} lines, cut ${t.hasVisualOverflow}")
            }
        }
    }
}
