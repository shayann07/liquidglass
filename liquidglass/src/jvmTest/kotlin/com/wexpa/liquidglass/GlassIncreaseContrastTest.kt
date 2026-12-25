package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.down
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.awt.image.BufferedImage
import java.io.File
import java.util.zip.CRC32
import javax.imageio.ImageIO
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Increase Contrast, rendered through the public theme: glass turns solid on the side its content's colour was chosen
 * for, in one tone, so black or white content on it keeps at least 4.5:1 (WCAG AA) at its worst pixel, whatever the page.
 *
 * Android's contrast level is read as on or off, so its 0.5 and 1.0 both arrive as 1. The 0.5 rendered here is the
 * parameter's own, which an app can pass to `LiquidGlassTheme(increaseContrast)`.
 */
@OptIn(ExperimentalTestApi::class)
class GlassIncreaseContrastTest {
    private val out = File("build/reports/atlas/increase-contrast").apply { mkdirs() }

    private enum class Page { Light, Dark, Stripes, Photo }

    @Composable private fun PageContent(page: Page, modifier: Modifier = Modifier.fillMaxSize()) = Canvas(modifier) {
        when (page) {
            Page.Light -> drawRect(Color.White)
            Page.Dark -> drawRect(Color.Black)
            Page.Stripes -> {
                drawRect(Color.Black)
                var x = 0f
                while (x < size.width) { drawRect(Color.White, Offset(x, 0f), Size(8f, size.height)); x += 16f }
            }
            Page.Photo -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFBFE3FF), Color(0xFFF7D9A8), Color(0xFF3E5B2C), Color(0xFF0B1208)), endY = size.height))
                drawCircle(Color(0xFFFFFBE8), size.width * .13f, Offset(size.width * .72f, size.height * .24f))
                drawCircle(Color(0xFF14202E), size.width * .22f, Offset(size.width * .22f, size.height * .52f))
                drawCircle(Color(0xFFC2321F), size.width * .10f, Offset(size.width * .52f, size.height * .62f))
                for (i in 0 until 40) {
                    val v = ((i * 73) % 97) / 97f
                    drawRect(Color(v, v * .9f, 1f - v), Offset(size.width * ((i * 37) % 101) / 101f, size.height * ((i * 53) % 89) / 89f), Size(9f, 5f))
                }
            }
        }
    }

    private fun capture(name: String?, density: Float = 1f, hold: Offset? = null, content: @Composable () -> Unit): BufferedImage {
        lateinit var image: BufferedImage
        runComposeUiTest(testTimeout = 4.minutes) {
            setContent { CompositionLocalProvider(LocalDensity provides Density(density)) { Box(Modifier.testTag("scene")) { content() } } }
            waitForIdle()
            if (hold != null) {
                onNodeWithTag("scene").performTouchInput { down(hold) }
                mainClock.autoAdvance = false
                repeat(24) { mainClock.advanceTimeByFrame() }
            }
            image = onNodeWithTag("scene").captureToImage().toAwtImage()
        }
        if (name != null) ImageIO.write(image, "png", File(out, "$name.png"))
        return image
    }

    // ---- WCAG contrast -----------------------------------------------------------------------------

    private fun linear(v: Int): Double = (v / 255.0).let { if (it <= .04045) it / 12.92 else ((it + .055) / 1.055).pow(2.4) }
    private fun luminance(p: Int) = .2126 * linear(p shr 16 and 255) + .7152 * linear(p shr 8 and 255) + .0722 * linear(p and 255)
    private fun ratio(a: Int, b: Int): Double {
        val x = luminance(a); val y = luminance(b)
        return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
    }
    private fun level(p: Int) = (.2126 * (p shr 16 and 255) + .7152 * (p shr 8 and 255) + .0722 * (p and 255))
    private fun argb(c: Color) = (0xFF shl 24) or ((c.red * 255 + .5f).toInt() shl 16) or ((c.green * 255 + .5f).toInt() shl 8) or (c.blue * 255 + .5f).toInt()

    private class Area(val left: Int, val top: Int, val right: Int, val bottom: Int)
    private fun BufferedImage.pixels(a: Area): List<Int> = buildList { for (y in a.top until a.bottom) for (x in a.left until a.right) add(getRGB(x, y)) }
    private fun BufferedImage.worst(a: Area, ink: Color) = pixels(a).minOf { ratio(it, argb(ink)) }

    // ---- One panel ---------------------------------------------------------------------------------

    /** The inside of the 180 x 72 panel at (30, 34), clear of its rim and of the solid's border. */
    private val inside = Area(30 + 14, 34 + 10, 30 + 180 - 14, 34 + 72 - 10)

    /** [inside] of the panel [index] places down in a scene of several. */
    private fun inside(index: Int) = Area(inside.left, inside.top + index * 100, inside.right, inside.bottom + index * 100)

    /** The glasses one under another on one page: a scene each would cost a program compilation each. */
    @Composable private fun Panel(page: Page, dark: Boolean, contrast: Float, vararg glasses: Glass) {
        LiquidGlassTheme(dark = dark, increaseContrast = contrast) {
            Box(Modifier.size(240.dp, (40 + glasses.size * 100).dp)) {
                PageContent(page)
                glasses.forEachIndexed { i, glass ->
                    Box(Modifier.offset(30.dp, (34 + i * 100).dp).size(180.dp, 72.dp).glassEffect(glass, RoundedCornerShape(24.dp)))
                }
            }
        }
    }

    private fun inkOf(dark: Boolean) = if (dark) Color.White else Color.Black

    /** Every case that misses, so one run shows them all. */
    private fun check(misses: List<String>) = assertTrue(misses.isEmpty(), misses.joinToString("\n", "\n"))

    @Test fun contentOnGlassKeepsItsContrastOverEveryPage() {
        val misses = ArrayList<String>()
        val glasses = listOf("Regular" to Glass.Regular, "Clear" to Glass.Clear, "Toolbar" to Glass.Toolbar,
            "one light style for both themes" to Glass(GlassStyle.Regular), "Thick" to Glass(GlassStyle.Thick))
        for (dark in listOf(false, true)) for (contrast in listOf(.5f, 1f)) for (page in Page.entries) {
            val img = capture(null) { Panel(page, dark, contrast, *glasses.map { it.second }.toTypedArray()) }
            glasses.forEachIndexed { i, (name, _) ->
                val worst = img.worst(inside(i), inkOf(dark))
                println("INCREASE_CONTRAST $name dark=$dark contrast=$contrast ${page.name}: worst %.2f".format(worst))
                if (worst < 4.5) misses += "$name dark=$dark contrast=$contrast ${page.name}: worst pixel %.2f:1".format(worst)
            }
        }
        check(misses)
    }

    @Test fun theSolidIsOneToneOverStripesWithAContrastingBorder() {
        val misses = ArrayList<String>()
        for ((name, glass) in listOf("Regular" to Glass.Regular, "Clear" to Glass.Clear)) for (dark in listOf(false, true)) {
            val img = capture(null) { Panel(Page.Stripes, dark, 1f, glass) }
            val levels = img.pixels(inside).map(::level)
            val spread = levels.max() - levels.min()
            val border = (110..130).minOf { ratio(img.getRGB(it, 34), img.getRGB(it, 70)) }
            println("INCREASE_CONTRAST tone $name dark=$dark: %.0f..%.0f, border %.2f".format(levels.min(), levels.max(), border))
            // 5 % of the page's 255 levels, and 3 for the rim light's tail and rounding.
            if (spread > 16.0) misses += "$name dark=$dark spans %.0f levels".format(spread)
            if (border < 3.0) misses += "$name dark=$dark border only %.2f:1".format(border)
        }
        check(misses)
    }

    @Test fun tintedGlassKeepsItsTintUnderReadableContent() {
        val misses = ArrayList<String>()
        // The colour, the theme it belongs to and the content colour chosen for it: iOS's blue, Material 3's primary pair.
        val tints = listOf(Triple(Color(0xFF007AFF), false, Color.White), Triple(Color(0xFF0A84FF), true, Color.White),
            Triple(Color(0xFF6750A4).copy(alpha = .62f), false, Color.White),
            Triple(Color(0xFFD0BCFF).copy(alpha = .62f), true, Color(0xFF381E72)))
        for (dark in listOf(false, true)) for (contrast in listOf(.5f, 1f)) for (page in Page.entries) {
            val shown = tints.filter { it.second == dark }
            val img = capture(null) { Panel(page, dark, contrast, *shown.map { Glass.Regular.tint(it.first) }.toTypedArray()) }
            shown.forEachIndexed { i, (tint, _, ink) ->
                val case = "tint ${argb(tint).toUInt().toString(16)} dark=$dark contrast=$contrast ${page.name}"
                val worst = img.worst(inside(i), ink)
                println("INCREASE_CONTRAST $case: worst %.2f".format(worst))
                if (worst < 4.5) misses += "$case: worst pixel %.2f:1".format(worst)
                // Every tint here has more blue than green, by 0.26 to 0.52 of full scale: a black or white solid has none.
                val least = img.pixels(inside(i)).minOf { (it and 255) - (it shr 8 and 255) }
                if (contrast == 1f && least < 30) misses += "$case: the tint is gone (blue - green down to $least)"
            }
        }
        check(misses)
    }

    @Test fun glassMadeForOneAppearanceKeepsItInTheOtherTheme() {
        val misses = ArrayList<String>()
        val fixed = listOf(
            Triple("Control Center tile", Glass.ControlCenterTile, false to Color.White),
            Triple("active Control Center tile", Glass(GlassStyle.controlCenterTile(active = true)), true to Color.Black),
            Triple("dark in-app glass", Glass(GlassStyle.inApp(dark = true)), false to Color.White),
            Triple("dock", Glass(GlassStyle.dock()), false to Color.White),
        )
        for ((name, glass, side) in fixed) for (page in Page.entries) {
            val worst = capture(null) { Panel(page, side.first, 1f, glass) }.worst(inside, side.second)
            if (worst < 4.5) misses += "$name in a ${if (side.first) "dark" else "light"} theme, ${page.name}: worst pixel %.2f:1".format(worst)
        }
        check(misses)
    }

    @Test fun glassThatInvertedWithItsPageTurnsSolidOnTheInvertedSide() {
        val misses = ArrayList<String>()
        for (contrast in listOf(.5f, 1f)) for (page in Page.entries) {
            val img = capture(null) {
                // The internal state: no public control inverts glass today.
                val state = rememberLiquidGlassState(Color.White, inversion = 1f, contrast = contrast)
                CompositionLocalProvider(LocalGlassDefaults provides GlassDefaults(dark = false, Glass.Regular, 20.dp)) {
                    Box(Modifier.size(240.dp, 140.dp)) {
                        Box(Modifier.fillMaxSize().liquidGlassSource(state)) { PageContent(page) }
                        Box(Modifier.offset(30.dp, 40.dp).size(120.dp, 44.dp).liquidGlass(state, CircleShape, GlassStyle()))
                    }
                }
            }
            // A light theme's glass, inverted: its content turned white with it.
            val worst = img.worst(Area(30 + 24, 40 + 10, 30 + 96, 40 + 34), Color.White)
            if (worst < 4.5) misses += "contrast=$contrast ${page.name}: worst pixel %.2f:1".format(worst)
        }
        check(misses)
    }

    // ---- Merged glass, bars and lenses -------------------------------------------------------------

    @Test fun mergedGlassTurnsSolidToo() {
        val misses = ArrayList<String>()
        for (dark in listOf(false, true)) for (contrast in listOf(.5f, 1f)) for (page in Page.entries) {
            val img = capture(null) {
                LiquidGlassTheme(dark = dark, increaseContrast = contrast) {
                    Box(Modifier.size(240.dp, 140.dp)) {
                        PageContent(page)
                        GlassEffectContainer(Modifier.offset(30.dp, 40.dp), spacing = 20.dp) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                repeat(2) { Box(Modifier.size(80.dp, 56.dp).glassEffect(shape = CircleShape)) }
                            }
                        }
                    }
                }
            }
            val worst = img.worst(Area(30 + 20, 40 + 14, 30 + 60, 40 + 42), inkOf(dark))
            if (worst < 4.5) misses += "dark=$dark contrast=$contrast ${page.name}: worst pixel %.2f:1".format(worst)
        }
        check(misses)
    }

    @Composable private fun Bar(page: Page, dark: Boolean, contrast: Float, style: GlassTabBarStyle?, item: @Composable (Int, Boolean) -> Unit) {
        LiquidGlassTheme(dark = dark, increaseContrast = contrast) {
            Box(Modifier.size(360.dp, 150.dp)) {
                PageContent(page)
                val m = Modifier.offset(20.dp, 44.dp).width(320.dp)
                if (style == null) GlassTabBar(4, 0, {}, m, item = item) else GlassTabBar(4, 0, {}, m, style, item = item)
            }
        }
    }

    @Test fun aTabBarAndItsSelectionStayReadable() {
        val misses = ArrayList<String>()
        // The default bar in each theme, and a bar whose own style is the other appearance's.
        val bars = listOf(Triple("default", false, null), Triple("default", true, null),
            Triple("light Calm", true, GlassTabBarStyle.Calm(dark = false)), Triple("dark Calm", false, GlassTabBarStyle.Calm(dark = true)))
        for ((name, dark, style) in bars) for (page in Page.entries) {
            val img = capture(null) { Bar(page, dark, 1f, style) { _, _ -> } }
            val ink = inkOf(if (style == null) dark else !dark)
            val height = (style ?: GlassTabBarStyle.Calm(dark)).height.value.toInt()
            val bar = img.worst(Area(200, 44 + 10, 320, 44 + height - 10), ink)
            val selected = img.worst(Area(48, 44 + height / 2 - 8, 72, 44 + height / 2 + 8), ink)
            println("INCREASE_CONTRAST bar $name dark=$dark ${page.name}: bar %.2f, selected tab %.2f".format(bar, selected))
            if (bar < 4.5) misses += "$name dark=$dark ${page.name}: bar %.2f:1".format(bar)
            if (selected < 4.5) misses += "$name dark=$dark ${page.name}: selected tab %.2f:1".format(selected)
        }
        check(misses)
    }

    @Test fun aLensStaysALens() {
        for (dark in listOf(false, true)) for (page in listOf(Page.Stripes, Page.Photo)) {
            val plain = capture(null) { Panel(page, dark, 0f, Glass.Lens(1.4f)) }
            val raised = capture(null) { Panel(page, dark, 1f, Glass.Lens(1.4f)) }
            val a = plain.pixels(inside); val b = raised.pixels(inside)
            val moved = a.indices.count { a[it] != b[it] }
            assertTrue(moved == 0, "dark=$dark ${page.name}: $moved of ${a.size} pixels inside the lens changed")
        }
    }

    @Test fun aNestedThemeOfTheOtherAppearanceKeepsItsOwnSide() {
        val misses = ArrayList<String>()
        for (outer in listOf(false, true)) for (page in Page.entries) {
            val img = capture(null) {
                LiquidGlassTheme(dark = outer, increaseContrast = 1f) {
                    Box(Modifier.size(240.dp, 220.dp)) {
                        PageContent(page)
                        LiquidGlassTheme(dark = !outer, increaseContrast = 1f) {
                            Box(Modifier.offset(30.dp, 34.dp).size(180.dp, 72.dp).glassEffect(Glass.Clear, RoundedCornerShape(24.dp)))
                        }
                        Box(Modifier.offset(30.dp, 124.dp).size(180.dp, 72.dp).glassEffect(Glass.Clear, RoundedCornerShape(24.dp)))
                    }
                }
            }
            val nested = img.worst(inside, inkOf(!outer))
            val own = img.worst(Area(inside.left, inside.top + 90, inside.right, inside.bottom + 90), inkOf(outer))
            if (nested < 4.5) misses += "nested dark=${!outer} ${page.name}: worst pixel %.2f:1".format(nested)
            if (own < 4.5) misses += "outer dark=$outer ${page.name}: worst pixel %.2f:1".format(own)
        }
        check(misses)
    }

    // ---- Evidence, and the pixels without the setting ------------------------------------------------

    @Composable private fun Label(text: String, ink: Color, size: Int = 15) =
        BasicText(text, style = TextStyle(color = ink, fontSize = size.sp, fontWeight = FontWeight.Medium))

    @Composable private fun Sheet(page: Page, dark: Boolean, contrast: Float) {
        val ink = inkOf(dark)
        LiquidGlassTheme(dark = dark, increaseContrast = contrast) {
            Box(Modifier.size(340.dp, 430.dp)) {
                PageContent(page)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.fillMaxWidth().glassEffect(shape = RoundedCornerShape(24.dp)).padding(16.dp)) {
                        Label("Regular card", ink, 18); Label("Body text over whatever the page holds.", ink, 13)
                    }
                    Box(Modifier.fillMaxWidth().height(48.dp).glassEffect(Glass.Clear), Alignment.Center) { Label("Clear", ink) }
                    Box(Modifier.fillMaxWidth().height(48.dp).glassEffect(Glass.Regular.tint(Color(0xFF007AFF).copy(alpha = .62f))), Alignment.Center) {
                        Label("Tinted button", Color.White)
                    }
                    GlassEffectContainer(spacing = 20.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (t in listOf("Cut", "Copy")) Box(Modifier.size(84.dp, 48.dp).glassEffect(), Alignment.Center) { Label(t, ink) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(90.dp, 56.dp).glassEffect(Glass.Lens(1.6f)))
                        Box(Modifier.size(56.dp).background(Color(0xFF34C759), CircleShape), Alignment.Center) {
                            Box(Modifier.size(40.dp, 28.dp).glassEffect(Glass.Lens(1.2f)))
                        }
                    }
                    GlassTabBar(4, 1, {}, Modifier.fillMaxWidth()) { i, _ ->
                        Box(Modifier.fillMaxSize(), Alignment.Center) { Label(listOf("Home", "Search", "Saved", "You")[i], ink, 12) }
                    }
                }
            }
        }
    }

    private fun crc(img: BufferedImage): String {
        val c = CRC32()
        for (y in 0 until img.height) for (x in 0 until img.width) img.getRGB(x, y).let { p -> repeat(4) { c.update(p ushr (it * 8)) } }
        return c.value.toString(16)
    }

    /** Draws the comparison sheets, and prints a checksum of each scene without the setting for comparison across revisions. */
    @Test fun writesTheEvidenceSheets() {
        // The gallery's upper part, above its own Reduce Transparency and Increase Contrast panels.
        println("INCREASE_CONTRAST_OFF gallery: ${crc(capture(null) { Box(Modifier.size(400.dp, 800.dp)) { GlassGallery() } })}")
        for (dark in listOf(false, true)) {
            val theme = if (dark) "dark" else "light"
            for (page in Page.entries) println("INCREASE_CONTRAST_OFF $theme ${page.name}: ${crc(capture(null) { Sheet(page, dark, 0f) })}")
            for (page in listOf(Page.Stripes, Page.Photo)) capture("sheet-$theme-${page.name}", density = 2f) { Sheet(page, dark, 1f) }
            for (contrast in listOf(0f, 1f)) {
                val held = capture(if (contrast > 0f) "held-$theme" else null, hold = Offset(60f, 75f)) { Bar(Page.Photo, dark, contrast, null, barItem(dark)) }
                if (contrast == 0f) println("INCREASE_CONTRAST_OFF held $theme: ${crc(held)}")
            }
        }
    }

    private fun barItem(dark: Boolean): @Composable (Int, Boolean) -> Unit = { i, _ ->
        Box(Modifier.fillMaxSize(), Alignment.Center) { Label(listOf("Home", "Search", "Saved", "You")[i], inkOf(dark), 12) }
    }
}
