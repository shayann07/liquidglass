package com.wexpa.liquidglass.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.colorspace.ColorSpaces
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
import com.wexpa.liquidglass.LocalGlassAdaptiveForeground
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Text on a glass panel in the fixed colours, which is what [LocalGlassAdaptiveForeground] turned off gives, against the glass really drawn under it. Plain text reads 4.5:1; an action's text is the
 * scheme's accent first, and moves only as far as 3:1 over the showcase's pink cover (see [actionOnPanel]).
 * Each label is replaced by an empty box that notes its content colour, so the picture holds only glass in its place.
 */
@OptIn(ExperimentalTestApi::class)
class GlassInkContrastTest {
    /** Dark cover art, and the pink of the showcase's cover, whose dialog read 2.4 to 2.8:1 on the Pixel 7. */
    private val darkArt = Color(108, 29, 92)
    private val pinkArt = Color(208, 56, 104)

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
                CompositionLocalProvider(LocalDensity provides Density(1f), LocalGlassAdaptiveForeground provides false) {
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

    private fun check(name: String, ratios: Map<String, Float>, least: Float = 4.5f) {
        println("$name: " + ratios.entries.joinToString { "${it.key} ${"%.2f".format(it.value)}" })
        for ((tag, r) in ratios) assertTrue(r >= least, "$name, $tag: $r")
    }

    @Composable private fun Dialog(seen: MutableMap<String, Color>) = AlertDialog(onDismissRequest = {},
        confirmButton = { TextButton(onClick = {}) { Spot("confirm", seen) } },
        dismissButton = { TextButton(onClick = {}) { Spot("dismiss", seen) } },
        title = { Spot("title", seen) }, text = { Spot("text", seen) })

    private val text = listOf("title", "text")
    private val actions = listOf("dismiss", "confirm")

    @Test fun aLightDialogsTextOverAnyPage() {
        for ((name, page) in listOf("black" to Color.Black, "dark art" to darkArt, "grey" to Color.Gray, "white" to Color.White)) {
            check("light dialog over $name", onPage(page, false, text) { Dialog(it) })
        }
    }

    @Test fun aDarkDialogsTextOverDarkPages() {
        for ((name, page) in listOf("black" to Color.Black, "dark art" to darkArt)) {
            check("dark dialog over $name", onPage(page, true, text) { Dialog(it) })
        }
    }

    @Test fun aDialogsActionsReadOverArt() {
        for ((name, page) in listOf("pink art" to pinkArt, "grey" to Color.Gray, "white" to Color.White)) {
            check("light dialog over $name", onPage(page, false, actions) { Dialog(it) }, least = 3f)
        }
        for ((name, page) in listOf("black" to Color.Black, "dark art" to darkArt)) {
            check("dark dialog over $name", onPage(page, true, actions) { Dialog(it) }, least = 3f)
        }
    }

    /** A dark panel darkens with the scrim it lies on: over the bare bright page the same text read 3.4:1 (the planets app). */
    @Test fun aDarkSheetsTextReadsThroughItsScrim() {
        for ((name, page) in listOf("white" to Color.White)) {
            val shaded = onPage(page, true, listOf("text")) { seen -> ModalBottomSheet(onDismissRequest = {}) { Spot("text", seen) } }
            val bare = onPage(page, true, listOf("text")) { seen -> ModalBottomSheet(onDismissRequest = {}, scrimColor = Color.Transparent) { Spot("text", seen) } }
            println("dark sheet over $name: $shaded, without a scrim $bare")
            assertTrue(shaded.getValue("text") > bare.getValue("text") * 1.1f, "$name: the sheet does not see its scrim: $shaded, $bare")
        }
    }

    /** White on an accent that gives 7:1 by itself read 3.2:1 on the glass over the planets app's pale ground. */
    @Test fun aProminentButtonsTextReadsOverPalePages() {
        for ((name, page) in listOf("pale" to Color(0xFFDBE3E6), "white" to Color.White, "grey" to Color.Gray, "black" to Color.Black)) {
            check("light prominent over $name", onPage(page, false, listOf("button")) { seen ->
                Button(onClick = {}, glass = GlassMaterialDefaults.prominent(Color(0xFF1F5B66))) { CompositionLocalProvider(LocalContentColor provides Color.White) { Spot("button", seen) } }
            })
            check("light prominent, Material's purple, over $name", onPage(page, false, listOf("button")) { seen -> Button(onClick = {}) { Spot("button", seen) } })
        }
    }

    private fun chroma(c: Color) = c.convert(ColorSpaces.Oklab).let { hypot(it.green, it.blue) }

    /** The hue of an action reads at a glance: far from the title's colour, and nearly as strong as the accent's. */
    @Test fun aDialogsActionsKeepTheAccent() {
        for (dark in listOf(false, true)) {
            val scheme = if (dark) darkColorScheme() else lightColorScheme()
            val seen = mutableMapOf<String, Color>()
            onPage(pinkArt, dark, emptyList()) { Dialog(seen) }
            for (tag in actions) {
                val ink = seen.getValue(tag)
                println("dark $dark, $tag: $ink, ${oklabDistance(ink, scheme.onSurface)} from the title, chroma ${chroma(ink) / chroma(scheme.primary)}")
                // In a dark scheme the action is the scheme's primary, which Material itself puts .114 from the title.
                assertTrue(dark || oklabDistance(ink, scheme.onSurface) >= .15f, "$tag: $ink is too near the title's colour")
                assertTrue(chroma(ink) >= .8f * chroma(scheme.primary) - 1e-3f, "dark $dark, $tag: $ink lost its colour")
            }
            if (dark) assertEquals(scheme.primary, seen.getValue("confirm"), "a dark dialog's action is not moved")
        }
    }

    /** On the darkest panel measured under the Pixel's pink cover, level 156: the accent misses 3:1 and the action reaches it. */
    @Test fun anActionReachesThreeToOneWhereTheAccentDoesNot() {
        val scheme = lightColorScheme()
        val panel = Color(156, 156, 156)
        assertTrue(contrast(scheme.primary, panel) < 3f, "${contrast(scheme.primary, panel)}")
        val action = actionOnPanel(scheme.primary, scheme.onSurface)
        assertTrue(contrast(action, panel) >= 2.99f, "$action: ${contrast(action, panel)}")
    }

    /** When 3:1 would cost an accent its colour, the colour wins. */
    @Test fun anAccentThatCannotReachTheRatioIsLeftAlone() {
        val title = lightColorScheme().onSurface
        for (accent in listOf(Color(0xFF34C759), Color(0xFFFFCC00), Color(0xFF007AFF), Color(0xFF1D1B20))) assertEquals(accent, actionOnPanel(accent, title))
    }
}
