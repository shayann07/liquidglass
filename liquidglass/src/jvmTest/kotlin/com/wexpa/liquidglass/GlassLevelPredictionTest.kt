package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [glassLevel] against the glass as it is drawn, through the production modifier. */
class GlassLevelPredictionTest {
    /** Every public style, by what a guide would call it. Lenses are looked through and carry no ink. */
    private fun styles(dark: Boolean): Map<String, GlassStyle> = mapOf(
        "Regular" to GlassStyle.Regular, "inApp" to GlassStyle.inApp(dark), "inApp tint 0" to GlassStyle.inApp(dark, 0f),
        "inApp tint 1" to GlassStyle.inApp(dark, 1f), "toolbar" to GlassStyle.toolbar(dark), "systemBackdrop" to GlassStyle.systemBackdrop(),
        "menu(dark)" to GlassStyle.menu(dark), "sheet" to GlassStyle.sheet(dark), "menu()" to GlassStyle.menu(), "shellIcon" to GlassStyle.shellIcon(),
        "controlCenterTile" to GlassStyle.controlCenterTile(), "controlCenterTile active" to GlassStyle.controlCenterTile(true),
        "dock" to GlassStyle.dock(), "coverSheet" to GlassStyle.coverSheet(), "Chrome" to GlassStyle.Chrome, "DarkChrome" to GlassStyle.DarkChrome,
        "Clear" to GlassStyle.Clear, "Thick" to GlassStyle.Thick, "Calm bar" to GlassTabBarStyle.Calm(dark).bar,
        "CalmClear bar" to GlassTabBarStyle.CalmClear(dark).bar, "CalmRecordedSpace bar" to GlassTabBarStyle.CalmRecordedSpace(dark).bar,
        "Dark bar" to GlassTabBarStyle.Dark.bar, "Measured bar" to GlassTabBarStyle.Measured(dark).bar, "Ios27 bar" to GlassTabBarStyle.Ios27.bar,
        "tinted" to Glass.Regular.tint(Color(0xFF6750A4)).style(dark)!!,
    )

    private val greys = listOf(0, 64, 128, 192, 255).map { Color(it, it, it) }
    private val colours = listOf(0xFFE53935, 0xFF43A047, 0xFF1E3A8A, 0xFFFDD835, 0xFF00ACC1, 0xFFF48FB1).map { Color(it) }

    private class Setting(val frost: Float, val contrast: Float)

    /**
     * Draws glass of [style] over each of [pages], one under another, with each of [settings], at 1 px per dp and 210 x 48 dp; gives
     * the middle of each piece. Only that and what its blur reaches is drawn: Skia gives a clipped shader black beyond the clip.
     */
    private fun rendered(style: GlassStyle, dark: Boolean, pages: List<Color>, settings: List<Setting>): List<List<Color>> {
        var setting by mutableStateOf(settings.first())
        val scene = ImageComposeScene(250, Band * pages.size, Density(1f)) {
            CompositionLocalProvider(LocalGlassDefaults provides GlassDefaults(dark, Glass.Regular, 20.dp)) {
                val glass = rememberLiquidGlassState(frost = setting.frost, contrast = setting.contrast)
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().liquidGlassSource(glass)) { for (page in pages) Box(Modifier.size(250.dp, Band.dp).background(page)) }
                    for (i in pages.indices) Box(Modifier.offset(20.dp, (Band * i + Band / 2 - 24).dp).size(210.dp, 48.dp)
                        .drawWithContent { clipRect(62f, 0f, 148f, 48f) { this@drawWithContent.drawContent() } }
                        .liquidGlass(glass, RoundedCornerShape(50), style))
                }
            }
        }
        var time = 0L
        return scene.use {
            settings.map { next ->
                setting = next
                repeat(2) { scene.render(time); time += 16_000_000L }
                val pixels = GlassLabScene.pixelsOf(scene.render(time)); time += 16_000_000L
                pages.indices.map { i ->
                    val middle = (-5..4).flatMap { y -> (102 until 148).map { x -> pixels[(Band * i + Band / 2 + y) * 250 + x] } }
                    fun median(shift: Int) = middle.map { it shr shift and 255 }.sorted()[middle.size / 2]
                    Color(median(16), median(8), median(0))
                }
            }
        }
    }

    /** The largest difference of a channel, in levels of 255. */
    private fun distance(a: Color, b: Color): Float = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue)) * 255f

    @Test fun everyStyleOverEveryPageIsWithinSixLevels() {
        val report = StringBuilder()
        val pages = greys + colours
        val settings = listOf(Setting(0f, 0f), Setting(1f, 0f), Setting(0f, .5f))
        val size = elementSizeFactor(Size(210f, 48f), Density(1f))
        for (dark in listOf(true, false)) for ((name, style) in styles(dark)) {
            rendered(style, dark, pages, settings).forEachIndexed { i, row ->
                val s = settings[i]
                val said = pages.map { glassLevel(style, it, size, s.frost, s.contrast, dark) }
                val off = pages.indices.filter { distance(said[it], row[it]) > Limit }
                if (off.isNotEmpty()) report.append("$name, ${if (dark) "dark" else "light"}, frost ${s.frost}, contrast ${s.contrast}: ")
                    .append(off.joinToString { "over ${hex(pages[it])} said ${hex(said[it])}, drawn ${hex(row[it])}" }).append('\n')
            }
        }
        assertTrue(report.isEmpty(), "styles that miss $Limit levels:\n$report")
    }

    private fun hex(c: Color) = (c.toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')

    private fun view(bounds: Rect, style: GlassStyle = GlassStyle.inApp(true), blur: Float = 0f, under: GlassInkView? = null, contrast: Float = 0f) =
        GlassInkView(bounds, GlassInkGround(style, LiquidGlassState(Color.Black, 0f, 0f, contrast, 1f), true), 0f, blur, listOfNotNull(under))

    private fun page(at: (x: Int, y: Int) -> Color) = GlassPagePixels(IntArray(100 * 50) { at(it % 100, it / 100).toArgb() }, 100, 50, 8f)

    private fun level(page: Color, style: GlassStyle = GlassStyle.inApp(true)) = glassLevel(style, page, 0f, 0f, 0f, true).luminance()

    @Test fun halfBlackAndHalfWhiteGivesBoth() {
        val levels = assertNotNull(page { x, _ -> if (x < 50) Color.Black else Color.White }.levelsUnder(view(Rect(200f, 100f, 600f, 200f))))
        assertEquals(level(Color.Black), levels.low, .005f)
        assertEquals(level(Color.White), levels.high, .005f)
    }

    /** Stripes narrower than the glass's blur are one grey under it. */
    @Test fun whatTheGlassBlursIsNotCounted() {
        val stripes = page { x, _ -> if (x % 4 < 2) Color.Black else Color.White }
        val sharp = stripes.levelsUnder(view(Rect(200f, 100f, 600f, 200f)))!!
        val blurred = stripes.levelsUnder(view(Rect(200f, 100f, 600f, 200f), blur = 46f))!!
        assertTrue(sharp.high - sharp.low > .3f, "$sharp")
        assertTrue(blurred.high - blurred.low < .1f, "$blurred")
    }

    /** The words of a segmented control share one colour wherever that costs none of them its contrast; elsewhere each is judged on what it lies on. */
    @Test fun aControlsWordsAreJudgedTogetherWhereThatCostsNothing() {
        val style = GlassTabBarStyle.Segmented(dark = true)
        var together = 0; var apart = 0
        for (grey in 0..255 step 5) {
            fun levels(pill: GlassStyle?, alike: GlassStyle?) = page { _, _ -> Color(grey, grey, grey) }.levelsUnder(
                GlassInkView(Rect(200f, 100f, 600f, 200f), GlassInkGround(style.bar, LiquidGlassState(Color.Black, 0f, 0f, 0f, 1f), true, pill = pill, alike = alike), 0f))!!
            val beside = levels(null, null); val on = levels(style.pill, null)
            val both = GlassInkLevels(minOf(beside.low, on.low), maxOf(beside.high, on.high))
            fun GlassInkLevels.best() = maxOf(reach(true), reach(false))
            val one = both.best() >= 4.5f || both.best() >= minOf(beside.best(), on.best())
            assertEquals(if (one) both else beside, levels(null, style.pill), "beside the thumb, grey $grey")
            assertEquals(if (one) both else on, levels(style.pill, style.pill), "on the thumb, grey $grey")
            if (one) together++ else apart++
        }
        assertTrue(together > 25 && apart > 0, "$together together, $apart apart")
    }

    @Test fun aButtonOnASheetIsJudgedOverTheSheet() {
        val sheet = GlassStyle.sheet(false)
        val under = view(Rect(0f, 0f, 800f, 400f), sheet)
        val levels = page { _, _ -> Color.Black }.levelsUnder(view(Rect(200f, 100f, 600f, 200f), under = under))!!
        assertEquals(level(glassLevel(sheet, Color.Black, 0f, 0f, 0f, true)), levels.low, .005f)
        // Beside the sheet it lies on the page itself.
        val beside = view(Rect(0f, 0f, 100f, 100f), sheet)
        assertEquals(level(Color.Black), page { _, _ -> Color.Black }.levelsUnder(view(Rect(200f, 100f, 600f, 200f), under = beside))!!.low, .005f)
    }

    /** The light bar's shade ends 28 dp below its top: on a segmented control, 40 dp high, it reaches the labels; on a tab bar only the icons. */
    @Test fun aLowLightBarIsAsDarkAsItsShadeMakesIt() {
        val shade = assertNotNull(glassBarTopShade(GlassTabBarStyle.Calm(false)))
        assertEquals(8.7f, shade.at(20.dp, 360.dp, 40.dp) * 255f, .1f)
        assertEquals(7.1f, shade.at(21.dp, 360.dp, 62.dp) * 255f, .1f)
        assertEquals(0f, shade.at(31.dp, 360.dp, 62.dp))
        assertEquals(0f, shade.at(20.dp, 40.dp, 40.dp), "a round button has none")
        val bar = GlassTabBarStyle.Calm(false).bar
        val plain = glassLevel(bar, Color.Gray, 0f, 0f, 0f, false)
        assertEquals(8.7f, (plain.green - glassLevel(bar, Color.Gray, 0f, 0f, 0f, false, shade.at(20.dp, 360.dp, 40.dp)).green) * 255f, .6f)
        val bounds = Rect(20f, 100f, 780f, 162f)
        val ground = GlassInkGround(bar, LiquidGlassState(Color.Gray, 0f, 0f, 0f, 1f), false)
        val seen = page { _, _ -> Color.Gray }.levelsUnder(GlassInkView(bounds, ground, 0f, shade = { shade.at(it.dp, 760.dp, 62.dp) }, inset = Size(20f, 20f)))!!
        assertEquals(plain.luminance(), seen.high, .005f)
        assertTrue(seen.low < seen.high - .01f, "the icons' row is in the shade: $seen")
    }

    /** At the edge of the page a frosted panel shows the app's background, black here, in its middle too. */
    @Test fun frostedGlassAtTheEdgeIsPredictedAsItIsDrawn() {
        for (dark in listOf(true, false)) {
            val panel = GlassStyle.inApp(dark).copy(backdropSigma = 7.7.dp)
            val blur = panel.toneBlur.value
            for ((w, h) in listOf(44 to 28, 200 to 28, 44 to 44, 200 to 60, 200 to 120)) for (top in listOf(12, 80)) {
                val bounds = Rect(30f, top.toFloat(), 30f + w, top.toFloat() + h)
                val factor = elementSizeFactor(bounds.size, Density(1f))
                val ground = GlassInkGround(panel, LiquidGlassState(Color.Black, 0f, 0f, 0f, 1f), dark)
                val grey = GlassPagePixels(IntArray(140 * 132) { Color.Gray.toArgb() }, 140, 132, 2f)
                // Its middle alone, which is where the picture is looked at.
                val edge = GlassPageEdge(bounds, Size(280f, 264f), panel.padPx(Density(1f)))
                val said = grey.levelsUnder(GlassInkView(bounds, ground, factor, blur, edge = edge, inset = Size(100f, 100f)))!!.low
                val drawn = ImageComposeScene(280, 264, Density(1f)) {
                    CompositionLocalProvider(LocalGlassDefaults provides GlassDefaults(dark, Glass.Regular, 20.dp)) {
                        val glass = rememberLiquidGlassState(background = Color.Black)
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize().liquidGlassSource(glass).background(Color.Gray))
                            Box(Modifier.offset(30.dp, top.dp).size(w.dp, h.dp).liquidGlass(glass, RoundedCornerShape(minOf(h / 2, 20).dp), panel))
                        }
                    }
                }.use { scene ->
                    repeat(3) { scene.render(it * 16_000_000L) }
                    Color(GlassLabScene.pixelsOf(scene.render(48_000_000L))[(top + h / 2) * 280 + 30 + w / 2])
                }
                fun grey(luminance: Float) = 255f * Color(luminance, luminance, luminance, 1f, ColorSpaces.LinearSrgb).convert(ColorSpaces.Srgb).green
                val off = abs(grey(said) - grey(drawn.luminance()))
                println("EDGE dark=$dark $w x $h at $top: said ${grey(said)}, drawn ${grey(drawn.luminance())}")
                assertTrue(off <= Limit, "dark=$dark $w x $h at $top: said ${grey(said)}, drawn ${grey(drawn.luminance())}")
            }
        }
    }

    /** A bar by the bottom of the page is judged by what is under all of it, its labels' low places too. */
    @Test fun aBandUnderABarAtTheEdgeCounts() {
        val bounds = Rect(20f, 330f, 780f, 392f)
        val glass = view(bounds)
        val edge = GlassPageEdge(bounds, Size(800f, 400f), margin = 23f)
        val nearTheEdge = GlassInkView(bounds, glass.ground, 0f, edge = edge, inset = Size(20f, 20f))
        val page = page { _, y -> if (y >= 47) Color.Black else Color.White }
        assertEquals(page.levelsUnder(glass)!!.low, page.levelsUnder(nearTheEdge)!!.low, .005f)
        assertEquals(level(Color.Black), page.levelsUnder(nearTheEdge)!!.low, .005f)
    }

    @Test fun glassOffThePageHasNone() = assertNull(page { _, _ -> Color.Black }.levelsUnder(view(Rect(900f, 0f, 1000f, 100f))))

    private companion object {
        /** Authored: a third of what it takes to move black or white ink from 4.5:1 to 4:1. */
        const val Limit = 6f
        const val Band = 120
    }
}
