package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.LiquidGlassTheme
import com.wexpa.liquidglass.glassEffect
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * What an app sets on a theme around a [Scaffold] reaches the glass inside it: the `Scaffold` opens a theme of its own, and that one
 * keeps what it was not given. Each screen is compared with the same glass under the same theme without a `Scaffold`.
 * The page is red on the left and blue on the right, so that solid glass is the same colour over both.
 */
@OptIn(ExperimentalTestApi::class)
class GlassScaffoldSettingsTest {
    private class Setting(
        val name: String,
        val theme: @Composable (@Composable () -> Unit) -> Unit,
    )

    private val nothing = Setting("nothing set") { LiquidGlassTheme(dark = true, content = it) }
    private val transparency = Setting("Reduce Transparency") { LiquidGlassTheme(dark = true, reduceTransparency = 1f, content = it) }
    private val contrast = Setting("Increase Contrast") { LiquidGlassTheme(dark = true, increaseContrast = 1f, content = it) }
    private val tinted = Setting("the theme's glass") { LiquidGlassTheme(dark = true, glass = Glass.Regular.tint(Color.Green), content = it) }

    /** Pixels over the red and the blue half of a card, of the bottom bar and of a bare piece of glass. */
    private fun render(setting: Setting, scaffold: Boolean): List<Color> {
        var samples = emptyList<Color>()
        runDesktopComposeUiTest(360, 640, testTimeout = 4.minutes) {
            val page: @Composable () -> Unit = {
                Box(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color.Red))
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color.Blue))
                    }
                    Card(Modifier.align(Alignment.TopCenter).offset(y = 120.dp).size(280.dp, 120.dp).testTag("card")) {}
                    Box(Modifier.align(Alignment.TopCenter).offset(y = 320.dp).size(280.dp, 80.dp).testTag("bare").glassEffect())
                }
            }
            val bar: @Composable () -> Unit = {
                NavigationBar(Modifier.testTag("bar")) { for (i in 0..2) NavigationBarItem(i == 0, {}, {}) }
            }
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(darkColorScheme()) {
                        setting.theme {
                            if (scaffold) Scaffold(bottomBar = bar) { page() }
                            else Box(Modifier.fillMaxSize()) {
                                page()
                                Box(Modifier.align(Alignment.BottomCenter)) { bar() }
                            }
                        }
                    }
                }
            }
            waitForIdle()
            val screen = onRoot().captureToImage().toPixelMap()
            samples = listOf("card", "bar", "bare").flatMap { tag ->
                val at = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                // Either side of the middle: in the bar that is its middle item, which is not the selected one.
                listOf(at.center.x - 30f, at.center.x + 30f).map { x -> screen[x.toInt(), at.center.y.toInt()] }
            }
        }
        return samples
    }

    private fun far(a: Color, b: Color) = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue)) * 255f

    private fun same(a: List<Color>, b: List<Color>) = a.indices.all { far(a[it], b[it]) <= 3f }

    private fun keeps(setting: Setting) {
        val expected = render(setting, scaffold = false)
        assertTrue(!same(expected, render(nothing, scaffold = false)), "${setting.name} must change the glass for this to say anything: $expected")
        val inside = render(setting, scaffold = true)
        assertTrue(same(expected, inside), "${setting.name}: inside a Scaffold $inside, under the theme alone $expected")
    }

    @Test fun reduceTransparencyMakesACardAndABarInAScaffoldSolid() {
        val inside = render(transparency, scaffold = true)
        for ((what, i) in listOf("card" to 0, "bar" to 2)) {
            assertTrue(far(inside[i], inside[i + 1]) <= 3f, "the $what lets the page through: ${inside[i]} over red, ${inside[i + 1]} over blue")
        }
        keeps(transparency)
    }

    @Test fun increaseContrastReachesAScaffold() = keeps(contrast)

    @Test fun theThemesGlassReachesAScaffold() = keeps(tinted)

    @Test fun aScaffoldUnderAThemeWithNothingSetIsAsItWas() {
        val expected = render(nothing, scaffold = false)
        val inside = render(nothing, scaffold = true)
        assertTrue(same(expected, inside), "inside a Scaffold $inside, under the theme alone $expected")
        assertTrue(far(inside[0], inside[1]) > 3f, "regular glass lets the page through: $inside")
    }

    @Test fun aThemeInsideMayTurnIncreaseContrastOffAgain() {
        val expected = render(nothing, scaffold = true)
        assertTrue(!same(expected, render(contrast, scaffold = true)), "Increase Contrast must change the glass for this to say anything")
        val inside = render(Setting("contrast off again") { content ->
            LiquidGlassTheme(dark = true, increaseContrast = 1f) { LiquidGlassTheme(dark = true, increaseContrast = 0f, content = content) }
        }, scaffold = true)
        assertTrue(same(expected, inside), "off again $inside, never on $expected")
    }

    /** A theme that does say has its own way, also inside one that says otherwise. */
    @Test fun aThemeInsideMaySayNoAgain() {
        val expected = render(nothing, scaffold = true)
        val inside = render(Setting("off again") { content ->
            LiquidGlassTheme(dark = true, reduceTransparency = 1f) { LiquidGlassTheme(dark = true, reduceTransparency = 0f, content = content) }
        }, scaffold = true)
        assertTrue(same(expected, inside), "off again $inside, never on $expected")
    }
}
