@file:OptIn(ExperimentalTestApi::class, ExperimentalMaterial3Api::class)

package com.wexpa.liquidglass.material3

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassStyle
import com.wexpa.liquidglass.LiquidGlassTheme
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** The Material components follow the theme's clarity, and keep iOS 27's rim at every step. At clarity 0 they are what [GlassRegularKindMaterialTest] says. */
class GlassClarityMaterialTest {
    private val kinds = mapOf("control" to GlassMaterialDefaults.control, "toolbar" to GlassMaterialDefaults.toolbar, "panel" to GlassMaterialDefaults.panel,
        "menu" to GlassMaterialDefaults.menu, "sheet" to GlassMaterialDefaults.sheet)

    @Test fun clarityChangesTheInsideAndNotTheRim() {
        for ((name, glass) in kinds) for (dark in listOf(true, false)) for (c in listOf(-1f, -0.5f, 0.5f, 1f)) {
            val regular = glass.style(dark)!!; val style = glass.clarity(c).style(dark)!!
            assertEquals(glass.style(dark), glass.clarity(0f).style(dark), "$name, dark=$dark")
            assertNotEquals(regular, style, "$name, dark=$dark, $c")
            assertEquals(regular, style.copy(tint = regular.tint, toneCurve = regular.toneCurve, fineShare = regular.fineShare, detailLift = regular.detailLift,
                wideKernel = regular.wideKernel, backdropSigma = regular.backdropSigma), "$name, dark=$dark, $c")
        }
    }

    @Test fun aClearCardIsAClearButton() {
        for (dark in listOf(true, false)) {
            assertEquals(GlassMaterialDefaults.control.clarity(1f).style(dark), GlassMaterialDefaults.panel.clarity(1f).style(dark))
            assertEquals(GlassStyle.inApp(dark, 0f).tint, GlassMaterialDefaults.control.clarity(1f).style(dark)!!.tint)
        }
    }

    // ---- The components themselves, over stripes 16 dp wide -----------------------------------------

    /** How much of the stripes comes through the middle of what is tagged "glass", in levels of 255. */
    private fun shoot(dark: Boolean, clarity: Float, own: Glass? = null, content: @Composable (Glass?) -> Unit): Float {
        var seen = 0f
        runDesktopComposeUiTest(640, 800, testTimeout = 4.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        // The app's one line, round a Scaffold that does not know of it.
                        LiquidGlassTheme(dark = dark, clarity = clarity) {
                            Scaffold(Modifier.fillMaxSize()) { _ ->
                                Box(Modifier.fillMaxSize()) {
                                    Canvas(Modifier.fillMaxSize()) {
                                        drawRect(Color.White)
                                        var x = 0f
                                        while (x < size.width) { drawRect(Color.Black, Offset(x, 0f), Size(32f, size.height)); x += 64f }
                                    }
                                    content(own)
                                }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            val at = onNodeWithTag("glass", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val image = onRoot().captureToImage().toAwtImage()
            val y = at.center.y.roundToInt()
            val middle = at.center.x.roundToInt()
            val levels = (middle - 64 until middle + 64).map { x -> image.getRGB(x, y).let { p -> ((p shr 16 and 255) + (p shr 8 and 255) + (p and 255)) / 3f } }
            seen = levels.max() - levels.min()
        }
        return seen
    }

    private fun follows(name: String, content: @Composable (Glass?) -> Unit) {
        for (dark in listOf(true, false)) {
            val regular = shoot(dark, 0f, content = content); val clear = shoot(dark, 1f, content = content)
            println("CLARITY $name dark=$dark: stripes of 255 levels read $regular and $clear")
            assertTrue(clear > regular + 8f, "$name, dark=$dark: $regular, $clear")
        }
    }

    private val inside = Modifier.testTag("glass")

    @Test fun aCardFollows() = follows("card") { Card(Modifier.padding(20.dp).size(280.dp, 160.dp)) { Box(inside.fillMaxSize()) } }

    @Test fun aNavigationBarFollows() = follows("navigation bar") {
        NavigationBar(Modifier.padding(top = 100.dp).testTag("glass")) {
            // The middle of the bar is the second tab: the selection is on the first.
            for (i in 0..2) NavigationBarItem(selected = i == 0, onClick = {}, icon = { Box(Modifier.size(1.dp)) })
        }
    }

    @Test fun aMenuFollows() = follows("menu") {
        Box(Modifier.padding(start = 30.dp, top = 40.dp)) {
            DropdownMenu(expanded = true, onDismissRequest = {}) { Box(inside.size(220.dp, 160.dp)) }
        }
    }

    @Test fun aSheetFollows() = follows("sheet") {
        ModalBottomSheet({}, scrimColor = Color.Transparent) { Box(inside.fillMaxWidth().height(200.dp)) }
    }

    @Test fun aSegmentedControlsTrackFollows() = follows("segmented control") {
        SingleChoiceSegmentedButtonRow(Modifier.padding(20.dp).testTag("glass")) {
            // The middle of the track is the second segment.
            for (i in 0..2) SegmentedButton(i == 0, {}, SegmentedButtonDefaults.itemShape(i, 3)) { }
        }
    }

    /** A card that was given a clarity keeps it whatever the theme says. */
    @Test fun aComponentsOwnClarityWins() {
        val card: @Composable (Glass?) -> Unit = { Card(Modifier.padding(20.dp).size(280.dp, 160.dp), glass = it ?: GlassMaterialDefaults.panel) { Box(inside.fillMaxSize()) } }
        for (dark in listOf(true, false)) {
            val regular = shoot(dark, 0f, content = card)
            assertEquals(regular, shoot(dark, 1f, GlassMaterialDefaults.panel.clarity(0f), card), 0.01f, "dark=$dark")
            assertEquals(shoot(dark, 1f, content = card), shoot(dark, 0f, GlassMaterialDefaults.panel.clarity(1f), card), 0.01f, "dark=$dark")
        }
    }
}
