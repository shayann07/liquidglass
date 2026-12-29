package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.remember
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
    init { startTestGraphics() }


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

    /** The four pages side by side, 100 dp each: one panel across them meets every ground, where a scene for each cost four. */
    @Composable private fun AllPages() = Row(Modifier.fillMaxSize()) {
        for (page in Page.entries) PageContent(page, Modifier.width(100.dp).fillMaxHeight())
    }

    private fun capture(density: Float = 1f, hold: Offset? = null, content: @Composable () -> Unit): BufferedImage {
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

    /** The inside of the panel [index] places down in [Panels], clear of its rim and of the solid's border. */
    private fun inside(index: Int = 0) = Area(24, 14 + index * 64 + 10, 376, 14 + index * 64 + 38)

    /** The glasses one under another, 380 x 48 each, every one across all four pages. */
    @Composable private fun Panels(dark: Boolean, contrast: Float, glasses: List<Glass>) {
        LiquidGlassTheme(dark = dark, increaseContrast = contrast) {
            Box(Modifier.size(400.dp, (12 + glasses.size * 64).dp)) {
                AllPages()
                glasses.forEachIndexed { i, glass -> PanelAt(i, glass) }
            }
        }
    }

    @Composable private fun PanelAt(index: Int, glass: Glass) =
        Box(Modifier.offset(10.dp, (14 + index * 64).dp).size(380.dp, 48.dp).glassEffect(glass, RoundedCornerShape(18.dp)))

    /** The worst pixel under each page, so a miss names its ground. [join] leaves out that much either side of the middle. */
    private fun BufferedImage.missesOf(case: String, index: Int, ink: Color, join: Int = 0): List<String> {
        val a = inside(index)
        return Page.entries.mapIndexedNotNull { i, page ->
            val worst = worst(Area(maxOf(a.left, i * 100 + if (i == 2) join else 0), a.top,
                minOf(a.right, i * 100 + 100 - if (i == 1) join else 0), a.bottom), ink)
            println("INCREASE_CONTRAST $case ${page.name}: worst %.2f".format(worst))
            if (worst < 4.5) "$case ${page.name}: worst pixel %.2f:1".format(worst) else null
        }
    }

    private fun inkOf(dark: Boolean) = if (dark) Color.White else Color.Black

    /** Every case that misses, so one run shows them all. */
    private fun check(misses: List<String>) = assertTrue(misses.isEmpty(), misses.joinToString("\n", "\n"))

    @Test fun contentOnGlassKeepsItsContrastOverEveryPage() {
        val misses = ArrayList<String>()
        val glasses = listOf("Regular" to Glass.Regular, "Clear" to Glass.Clear, "Toolbar" to Glass.Toolbar,
            "one light style for both themes" to Glass(GlassStyle.Regular), "Thick" to Glass(GlassStyle.Thick))
        for (dark in listOf(false, true)) for (contrast in listOf(.5f, 1f)) {
            val img = capture { Panels(dark, contrast, glasses.map { it.second }) }
            glasses.forEachIndexed { i, (name, _) -> misses += img.missesOf("$name dark=$dark contrast=$contrast", i, inkOf(dark)) }
        }
        check(misses)
    }

    @Test fun theSolidIsOneToneOverStripesWithAContrastingBorder() {
        val misses = ArrayList<String>()
        val glasses = listOf("Regular" to Glass.Regular, "Clear" to Glass.Clear)
        for (dark in listOf(false, true)) {
            val img = capture { Panels(dark, 1f, glasses.map { it.second }) }
            glasses.forEachIndexed { i, (name, _) ->
                val a = inside(i)
                // Over the black and white pages and the stripes: the page's whole range.
                val levels = img.pixels(Area(a.left, a.top, 300, a.bottom)).map(::level)
                val spread = levels.max() - levels.min()
                val border = (230..270).minOf { ratio(img.getRGB(it, a.top - 10), img.getRGB(it, a.top + 14)) }
                println("INCREASE_CONTRAST tone $name dark=$dark: %.0f..%.0f, border %.2f".format(levels.min(), levels.max(), border))
                // 5 % of the page's 255 levels, and 3 for the rim light's tail and rounding.
                if (spread > 16.0) misses += "$name dark=$dark spans %.0f levels".format(spread)
                if (border < 3.0) misses += "$name dark=$dark border only %.2f:1".format(border)
            }
        }
        check(misses)
    }

    @Test fun tintedGlassKeepsItsTintUnderReadableContent() {
        val misses = ArrayList<String>()
        // The colour, the theme it belongs to and the content colour chosen for it: iOS's blue, Material 3's primary pair.
        val tints = listOf(Triple(Color(0xFF007AFF), false, Color.White), Triple(Color(0xFF0A84FF), true, Color.White),
            Triple(Color(0xFF6750A4).copy(alpha = .62f), false, Color.White),
            Triple(Color(0xFFD0BCFF).copy(alpha = .62f), true, Color(0xFF381E72)))
        for (dark in listOf(false, true)) for (contrast in listOf(.5f, 1f)) {
            val shown = tints.filter { it.second == dark }
            val img = capture { Panels(dark, contrast, shown.map { Glass.Regular.tint(it.first) }) }
            shown.forEachIndexed { i, (tint, _, ink) ->
                val case = "tint ${argb(tint).toUInt().toString(16)} dark=$dark contrast=$contrast"
                misses += img.missesOf(case, i, ink)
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
        for (dark in listOf(false, true)) {
            val shown = fixed.filter { it.third.first == dark }
            val img = capture { Panels(dark, 1f, shown.map { it.second }) }
            shown.forEachIndexed { i, (name, _, side) -> misses += img.missesOf("$name in a ${if (dark) "dark" else "light"} theme", i, side.second) }
        }
        check(misses)
    }

    @Test fun glassThatInvertedWithItsPageTurnsSolidOnTheInvertedSide() {
        val misses = ArrayList<String>()
        for (contrast in listOf(.5f, 1f)) {
            val img = capture {
                // The internal state: no public control inverts glass today.
                val state = rememberLiquidGlassState(Color.White, inversion = 1f, contrast = contrast)
                CompositionLocalProvider(LocalGlassDefaults provides GlassDefaults(dark = false, Glass.Regular, 20.dp)) {
                    Box(Modifier.size(400.dp, 76.dp)) {
                        Box(Modifier.fillMaxSize().liquidGlassSource(state)) { AllPages() }
                        Box(Modifier.offset(10.dp, 14.dp).size(380.dp, 48.dp).liquidGlass(state, RoundedCornerShape(18.dp), GlassStyle()))
                    }
                }
            }
            // A light theme's glass, inverted: its content turned white with it.
            misses += img.missesOf("inverted contrast=$contrast", 0, Color.White)
        }
        check(misses)
    }

    // ---- Merged glass, bars and lenses -------------------------------------------------------------

    @Test fun mergedGlassTurnsSolidToo() {
        val misses = ArrayList<String>()
        for (dark in listOf(false, true)) for (contrast in listOf(.5f, 1f)) {
            val img = capture {
                LiquidGlassTheme(dark = dark, increaseContrast = contrast) {
                    Box(Modifier.size(400.dp, 76.dp)) {
                        AllPages()
                        GlassEffectContainer(Modifier.offset(10.dp, 14.dp), spacing = 20.dp) {
                            Row { repeat(2) { Box(Modifier.size(190.dp, 48.dp).glassEffect(shape = RoundedCornerShape(18.dp))) } }
                        }
                    }
                }
            }
            // The outline runs in toward the join of the two bodies, over their corner radius and the border.
            misses += img.missesOf("merged dark=$dark contrast=$contrast", 0, inkOf(dark), join = 28)
        }
        check(misses)
    }

    @Composable private fun Bar(page: Page?, dark: Boolean, contrast: Float, style: GlassTabBarStyle?, tab: Int = 0, item: @Composable (Int, Boolean) -> Unit) {
        LiquidGlassTheme(dark = dark, increaseContrast = contrast) {
            Box(Modifier.size(400.dp, 150.dp)) {
                if (page == null) AllPages() else PageContent(page)
                val m = Modifier.offset(10.dp, 44.dp).width(380.dp)
                if (style == null) GlassTabBar(4, tab, {}, m, item = item) else GlassTabBar(4, tab, {}, m, style, item = item)
            }
        }
    }

    @Test fun aTabBarAndItsSelectionStayReadable() {
        val misses = ArrayList<String>()
        // The default bar in each theme, and a bar whose own style is the other appearance's.
        val bars = listOf(Triple("default", false, null), Triple("default", true, null),
            Triple("light Calm", true, GlassTabBarStyle.Calm(dark = false)), Triple("dark Calm", false, GlassTabBarStyle.Calm(dark = true)))
        for ((name, dark, style) in bars) {
            val ink = inkOf(if (style == null) dark else !dark)
            val height = (style ?: GlassTabBarStyle.Calm(dark)).height.value.toInt()
            // The selected tab over the white page, and over the stripes.
            for (tab in listOf(0, 2)) {
                val img = capture { Bar(null, dark, 1f, style, tab) { _, _ -> } }
                val centre = 10 + 95 * tab + 47
                val rest = if (tab == 0) Area(130, 54, 370, 34 + height) else Area(30, 54, 170, 34 + height)
                val bar = img.worst(rest, ink)
                val selected = img.worst(Area(centre - 14, 44 + height / 2 - 8, centre + 14, 44 + height / 2 + 8), ink)
                println("INCREASE_CONTRAST bar $name dark=$dark tab=$tab: bar %.2f, selected tab %.2f".format(bar, selected))
                if (bar < 4.5) misses += "$name dark=$dark tab=$tab: bar %.2f:1".format(bar)
                if (selected < 4.5) misses += "$name dark=$dark tab=$tab: selected tab %.2f:1".format(selected)
            }
        }
        check(misses)
    }

    /** The search button, and once open the close button and the selected tab's circle, turn solid on the bar's side with the bar. */
    @Test fun theSearchRowTakesItsBarsSide() {
        val misses = ArrayList<String>()
        for (barDark in listOf(false, true)) for (open in listOf(false, true)) {
            val style = GlassTabBarStyle.Calm(dark = barDark)
            val ink = inkOf(barDark)
            val img = capture {
                CompositionLocalProvider(LocalGlassSearchKeyboard provides 0f) {
                    LiquidGlassTheme(dark = !barDark, increaseContrast = 1f) {
                        Box(Modifier.size(400.dp, 150.dp)) {
                            AllPages()
                            GlassTabBar(3, 1, {}, remember { GlassSearchState(initiallyExpanded = open) }, {}, Modifier.offset(10.dp, 44.dp).width(380.dp),
                                style = style, motionEnabled = false) { _, _ -> }
                        }
                    }
                }
            }
            val r = glassSearchRects(380f, style.height.value, 8f, if (open) 1f else 0f, docked = 1f)
            val y = 44 + r.centreY.toInt()
            // Beside each circle's middle, clear of its glyph and of its rim.
            fun body(centre: Float, diameter: Float) = (10 + centre - diameter * .36f).toInt().let { Area(it, y - 5, it + 4, y + 5) }
            val parts = if (!open) listOf(Triple("search button", body(r.fieldLeft + r.fieldWidth / 2f, r.fieldWidth), 14))
                else listOf(Triple("close button", body(r.closeCentreX, r.closeDiameter), 10), Triple("tab circle", body(r.circleDiameter / 2f, r.circleDiameter), 0))
            for ((part, area, glyph) in parts) {
                val worst = img.worst(area, ink)
                println("INCREASE_CONTRAST search row, bar dark=$barDark, $part: worst %.2f".format(worst))
                if (worst < 4.5) misses += "bar dark=$barDark $part: %.2f:1".format(worst)
                if (glyph == 0) continue
                // The glyph is drawn in the ink that reads on that side.
                val centre = 10 + (if (open) r.closeCentreX else r.fieldLeft + r.fieldWidth / 2f).toInt()
                val ground = img.getRGB(area.left + 2, y)
                val best = img.pixels(Area(centre - glyph, y - glyph, centre + glyph, y + glyph)).maxOf { ratio(it, ground) }
                if (best < 4.5) misses += "bar dark=$barDark $part: its glyph %.2f:1".format(best)
            }
        }
        check(misses)
    }

    @Test fun aLensStaysALens() {
        for (dark in listOf(false, true)) {
            val lens = listOf(Glass.Lens(1.4f))
            val a = capture { Panels(dark, 0f, lens) }.pixels(inside())
            val b = capture { Panels(dark, 1f, lens) }.pixels(inside())
            val moved = a.indices.count { a[it] != b[it] }
            assertTrue(moved == 0, "dark=$dark: $moved of ${a.size} pixels inside the lens changed")
        }
    }

    @Test fun aNestedThemeOfTheOtherAppearanceKeepsItsOwnSide() {
        val misses = ArrayList<String>()
        for (outer in listOf(false, true)) {
            val img = capture {
                LiquidGlassTheme(dark = outer, increaseContrast = 1f) {
                    Box(Modifier.size(400.dp, 140.dp)) {
                        AllPages()
                        LiquidGlassTheme(dark = !outer, increaseContrast = 1f) { PanelAt(0, Glass.Clear) }
                        PanelAt(1, Glass.Clear)
                    }
                }
            }
            misses += img.missesOf("nested dark=${!outer}", 0, inkOf(!outer))
            misses += img.missesOf("outer dark=$outer", 1, inkOf(outer))
        }
        check(misses)
    }

    // ---- Evidence, and the pixels without the setting ------------------------------------------------

    @Composable private fun Label(text: String, ink: Color, size: Int = 15) =
        BasicText(text, style = TextStyle(color = ink, fontSize = size.sp, fontWeight = FontWeight.Medium))

    /** [bar] is left out at twice the size, where the test window has no height for it; the held pictures show it. */
    @Composable private fun Sheet(page: Page, dark: Boolean, contrast: Float, bar: Boolean = true) {
        val ink = inkOf(dark)
        LiquidGlassTheme(dark = dark, increaseContrast = contrast) {
            Box(Modifier.size(340.dp, 470.dp)) {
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
                    if (bar) GlassTabBar(4, 1, {}, Modifier.fillMaxWidth()) { i, _ ->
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

    /**
     * The pictures in `review/atlas/increase-contrast-2026-12-25`, and a checksum of each scene without the setting to compare
     * between revisions. Opt-in: `-Pliquidglass.evidence=<dir>`.
     */
    @Test fun writesTheEvidenceSheets() {
        val out = File(System.getProperty("liquidglass.evidence") ?: return).apply { mkdirs() }
        fun save(name: String, image: BufferedImage) { ImageIO.write(image, "png", File(out, "$name.png")) }
        // The gallery's upper part, above its own Reduce Transparency and Increase Contrast panels.
        println("INCREASE_CONTRAST_OFF gallery: ${crc(capture { Box(Modifier.size(400.dp, 800.dp)) { GlassGallery() } })}")
        for (dark in listOf(false, true)) {
            val theme = if (dark) "dark" else "light"
            for (page in listOf(Page.Stripes, Page.Photo)) {
                println("INCREASE_CONTRAST_OFF $theme ${page.name}: ${crc(capture { Sheet(page, dark, 0f) })}")
                save("sheet-$theme-${page.name.lowercase()}", capture(density = 2f) { Sheet(page, dark, 1f, bar = false) })
            }
            for (contrast in listOf(0f, 1f)) {
                val held = capture(hold = Offset(57f, 75f)) { Bar(Page.Photo, dark, contrast, null, item = barItem(dark)) }
                if (contrast == 0f) println("INCREASE_CONTRAST_OFF held $theme: ${crc(held)}") else save("held-$theme", held)
            }
        }
    }

    private fun barItem(dark: Boolean): @Composable (Int, Boolean) -> Unit = { i, _ ->
        Box(Modifier.fillMaxSize(), Alignment.Center) { Label(listOf("Home", "Search", "Saved", "You")[i], inkOf(dark), 12) }
    }
}
