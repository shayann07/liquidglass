package com.wexpa.liquidglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.math.roundToInt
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

    private class Case(val style: GlassStyle, val page: Color, val frost: Float, val contrast: Float)

    /** Draws [cases] one after another at 1 px per dp and gives the interior's middle of each, 210 x 48 dp of glass. */
    private fun rendered(cases: List<Case>): List<Color> {
        var case by mutableStateOf(cases.first())
        val scene = ImageComposeScene(250, 100, Density(1f)) {
            val glass = rememberLiquidGlassState(frost = case.frost, contrast = case.contrast)
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().liquidGlassSource(glass).drawBehind { drawRect(case.page) })
                Box(Modifier.offset(20.dp, 26.dp).size(210.dp, 48.dp).liquidGlass(glass, RoundedCornerShape(50), case.style))
            }
        }
        var time = 0L
        return scene.use {
            cases.map { next ->
                case = next
                repeat(2) { scene.render(time); time += 16_000_000L }
                val image = scene.render(time); time += 16_000_000L
                val pixels = GlassLabScene.pixelsOf(image)
                val middle = (44 until 56).flatMap { y -> (100 until 150).map { x -> pixels[y * 250 + x] } }
                fun median(shift: Int) = middle.map { it shr shift and 255 }.sorted()[middle.size / 2]
                Color(median(16), median(8), median(0))
            }
        }
    }

    /** The largest difference of a channel, in levels of 255. */
    private fun distance(a: Color, b: Color): Float = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue)) * 255f

    @Test fun everyStyleOverEveryPageIsWithinSixLevels() {
        val report = StringBuilder()
        var worst = 0f
        val size = elementSizeFactor(Size(210f, 48f), Density(1f))
        for (dark in listOf(true, false)) for ((name, style) in styles(dark)) {
            val cases = (greys + colours).flatMap { page -> listOf(Case(style, page, 0f, 0f), Case(style, page, 1f, 0f), Case(style, page, 0f, .5f)) }
            val seen = rendered(cases)
            val off = cases.zip(seen) { c, drawn ->
                val said = glassLevel(style, c.page, size, c.frost, c.contrast, themeDark = false)
                Triple(distance(said, drawn), c, "${hex(said)} drawn ${hex(drawn)}")
            }
            val most = off.maxBy { it.first }
            if (most.first > Limit) {
                report.append("$name ${if (dark) "dark" else "light"}: ${most.first.roundToInt()} levels over ${hex(most.second.page)}, frost ${most.second.frost}, contrast ${most.second.contrast}: said ${most.third}; ${off.count { it.first > Limit }} of ${off.size} over\n")
            }
            worst = maxOf(worst, most.first)
        }
        assertTrue(report.isEmpty(), "styles that miss $Limit levels:\n$report")
        println("worst $worst")
    }

    private fun hex(c: Color) = (c.toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')

    private fun view(bounds: Rect, style: GlassStyle = GlassStyle.inApp(true), blur: Float = 0f, under: GlassInkView? = null, contrast: Float = 0f) =
        GlassInkView(bounds, GlassInkGround(style, LiquidGlassState(Color.Black, 0f, 0f, contrast, 1f), true), 0f, blur, under)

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

    @Test fun aButtonOnASheetIsJudgedOverTheSheet() {
        val sheet = GlassStyle.sheet(false)
        val under = view(Rect(0f, 0f, 800f, 400f), sheet)
        val levels = page { _, _ -> Color.Black }.levelsUnder(view(Rect(200f, 100f, 600f, 200f), under = under))!!
        assertEquals(level(glassLevel(sheet, Color.Black, 0f, 0f, 0f, true)), levels.low, .005f)
        // Beside the sheet it lies on the page itself.
        val beside = view(Rect(0f, 0f, 100f, 100f), sheet)
        assertEquals(level(Color.Black), page { _, _ -> Color.Black }.levelsUnder(view(Rect(200f, 100f, 600f, 200f), under = beside))!!.low, .005f)
    }

    @Test fun glassOffThePageHasNone() = assertNull(page { _, _ -> Color.Black }.levelsUnder(view(Rect(900f, 0f, 1000f, 100f))))

    private companion object {
        /** Authored: a third of what it takes to move black or white ink from 4.5:1 to 4:1. */
        const val Limit = 6f
    }
}
