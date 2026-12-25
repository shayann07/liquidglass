package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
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
import com.wexpa.liquidglass.GlassTabBarTestTag
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The coloured text the components draw on glass by default, against the glass really drawn under it: at least 4.5:1.
 * Each label is replaced by an empty box that notes its content colour, so the picture holds only glass in its place.
 */
@OptIn(ExperimentalTestApi::class)
class GlassInkContrastTest {
    /** The page that turns the light tab bar's glass into the 170, 123, 160 read on the Pixel 7 (1.86:1 for `primary`). */
    private val darkArt = Color(108, 29, 92)

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (max(x, y) + .05f) / (min(x, y) + .05f)
    }

    /** Lowest contrast of [ink] against the pixels of a box. */
    private fun PixelMap.worst(ink: Color, left: Int, top: Int, right: Int, bottom: Int): Float {
        var low = 99f
        for (y in top until bottom) for (x in left until right) low = min(low, contrast(ink, this[x, y]))
        return low
    }

    @Composable private fun Spot(tag: String, seen: MutableMap<String, Color>) {
        seen[tag] = LocalContentColor.current
        Box(Modifier.size(48.dp, 16.dp).testTag(tag))
    }

    private fun onPage(page: Color, dark: Boolean, tags: List<String>, content: @Composable (MutableMap<String, Color>) -> Unit): Map<String, Float> {
        val seen = mutableMapOf<String, Color>()
        val out = mutableMapOf<String, Float>()
        runDesktopComposeUiTest(390, 420, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        Scaffold(Modifier.size(390.dp, 420.dp)) { _ ->
                            Box(Modifier.fillMaxSize().background(page)) { content(seen) }
                        }
                    }
                }
            }
            waitForIdle()
            val picture = onRoot().captureToImage().toPixelMap()
            for (tag in tags) {
                val b = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                out[tag] = picture.worst(seen.getValue(tag), b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
            }
        }
        return out
    }

    private fun check(name: String, ratios: Map<String, Float>) {
        println("$name: " + ratios.entries.joinToString { "${it.key} ${"%.2f".format(it.value)}" })
        for ((tag, r) in ratios) assertTrue(r >= 4.5f, "$name, $tag: $r")
    }

    @Composable private fun Dialog(seen: MutableMap<String, Color>) = AlertDialog(onDismissRequest = {},
        confirmButton = { TextButton(onClick = {}) { Spot("confirm", seen) } },
        dismissButton = { TextButton(onClick = {}) { Spot("dismiss", seen) } },
        title = { Spot("title", seen) }, text = { Spot("text", seen) })

    private val dialogTags = listOf("title", "text", "dismiss", "confirm")

    @Test fun aLightDialogsButtonsOverAnyPage() {
        for ((name, page) in listOf("black" to Color.Black, "dark art" to darkArt, "grey" to Color.Gray, "white" to Color.White)) {
            check("light dialog over $name", onPage(page, false, dialogTags) { Dialog(it) })
        }
    }

    @Test fun aDarkDialogsButtonsOverDarkPages() {
        for ((name, page) in listOf("black" to Color.Black, "dark art" to darkArt)) {
            check("dark dialog over $name", onPage(page, true, dialogTags) { Dialog(it) })
        }
    }

    @Test fun plainGlassButtonsOverADarkPage() = check("light buttons over black", onPage(Color.Black, false, listOf("elevated", "outlined")) { seen ->
        Column(Modifier.padding(20.dp)) {
            ElevatedButton(onClick = {}) { Spot("elevated", seen) }
            OutlinedButton(onClick = {}) { Spot("outlined", seen) }
        }
    })

    /** The selected tab: its label is drawn by the bar, so the glass is read across the selected third, between rim and rim. */
    @Test fun theSelectedTabOverDarkArt() {
        for ((name, page) in listOf("dark art" to darkArt, "grey" to Color.Gray, "white" to Color.White)) {
            val inks = mutableSetOf<Color>()
            runDesktopComposeUiTest(390, 200, testTimeout = 6.minutes) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f)) {
                        MaterialTheme(colorScheme = lightColorScheme()) {
                            Scaffold(Modifier.size(390.dp, 200.dp)) { _ ->
                                Box(Modifier.fillMaxSize().background(page)) {
                                    NavigationBar(Modifier.align(Alignment.BottomCenter)) {
                                        repeat(3) { i ->
                                            NavigationBarItem(selected = i == 0, onClick = {}, icon = { inks += LocalContentColor.current },
                                                label = { inks += LocalContentColor.current })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                waitForIdle()
                val picture = onRoot().captureToImage().toPixelMap()
                val b = onNodeWithTag(GlassTabBarTestTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                val third = b.width / 3
                val ratios = inks.associate { ink ->
                    ink.toString() to picture.worst(ink, (b.left + third * .3f).toInt(), (b.top + b.height * .3f).toInt(),
                        (b.left + third * .7f).toInt(), (b.top + b.height * .7f).toInt())
                }
                assertEquals(2, ratios.size, "one colour for the selected tab, one for the rest")
                check("light tab bar over $name", ratios)
            }
        }
    }

    /** Off glass a text button is Material's own. */
    @Test fun aTextButtonOnThePageKeepsThePrimaryColour() {
        val seen = mutableMapOf<String, Color>()
        runDesktopComposeUiTest(390, 200, testTimeout = 4.minutes) {
            setContent { MaterialTheme(colorScheme = lightColorScheme()) {
                Scaffold { _ -> Box(Modifier.fillMaxWidth()) { TextButton(onClick = {}) { Spot("plain", seen) } } }
            } }
            waitForIdle()
        }
        assertEquals(lightColorScheme().primary, seen.getValue("plain"))
    }
}
