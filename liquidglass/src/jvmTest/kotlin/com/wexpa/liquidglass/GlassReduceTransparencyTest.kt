package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Reduce Transparency with the shaders, against iOS 27.4 (31 December 2026): at the full setting a surface is solid, about 20 of 255 in dark and 255 in
 * light, the same over black, white and stripes; what is looked through stays clear. One pixel here is one dp.
 */
class GlassReduceTransparencyTest {
    init { startTestGraphics() }

    private val pages = listOf("black", "white", "stripes")

    /** One element of 200 x 100 at (100, 50) over [page]. */
    private fun shoot(glass: Glass, dark: Boolean, page: String, reduceTransparency: Float): PixelMap {
        val scene = ImageComposeScene(400, 200, Density(1f)) {
            val ground = if (page == "white") Color.White else Color.Black
            CompositionLocalProvider(LocalGlassDefaults provides GlassDefaults(dark, Glass.Regular, 20.dp)) {
                val state = rememberLiquidGlassState(ground, frost = reduceTransparency)
                val style = requireNotNull(glass.style(dark, 0f, reduceTransparency))
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().liquidGlassSource(state).background(ground)) {
                        if (page == "stripes") repeat(25) { i -> Box(Modifier.fillMaxWidth().height(8.dp).background(if (i % 2 == 0) Color.White else Color.Black)) }
                    }
                    Box(Modifier.offset(100.dp, 50.dp).size(200.dp, 100.dp).liquidGlass(state, RoundedCornerShape(20.dp), style))
                }
            }
        }
        try {
            // A few frames: the recording is there from the second on, and each costs much on a machine without a GPU.
            repeat(3) { scene.render(it * 16_000_000L) }
            return scene.render(48_000_000L).toComposeImageBitmap().toPixelMap()
        } finally {
            scene.close()
        }
    }

    private fun difference(a: Color, b: Color): Float =
        255f * max(abs(a.red - b.red), max(abs(a.green - b.green), abs(a.blue - b.blue)))

    /** The most two pictures differ inside the panel, 8 px clear of its edge. */
    private fun apart(a: PixelMap, b: PixelMap): Float {
        var most = 0f
        for (y in 58..141) for (x in 130..270 step 3) most = max(most, difference(a[x, y], b[x, y]))
        return most
    }

    private fun spread(glass: Glass, dark: Boolean, amount: Float): Float {
        val over = pages.map { shoot(glass, dark, it, amount) }
        return maxOf(apart(over[0], over[1]), apart(over[0], over[2]), apart(over[1], over[2]))
    }

    private val surfaces = listOf("Regular" to Glass.Regular, "Clear" to Glass.Clear, "Sheet" to Glass(GlassStyle.sheet(false), GlassStyle.sheet(true)),
        "Menu" to Glass(GlassStyle.menu(false), GlassStyle.menu(true)))

    @Test fun atTheFullSettingNothingOfThePageShows() {
        for ((name, glass) in surfaces) for (dark in listOf(false, true)) {
            val over = pages.map { shoot(glass, dark, it, 1f) }
            for (other in over.drop(1)) assertEquals(0f, apart(over[0], other), .5f, "$name, dark=$dark")
            val middle = over[0][200, 100]
            if (dark) assertTrue(difference(middle, Color(20, 20, 20)) <= 3f, "$name dark: $middle")
            else assertTrue(difference(middle, Color.White) <= 1f, "$name light: $middle")
        }
    }

    @Test fun aTintTheAppGaveStaysAndIsSolid() {
        val tint = Color(0xFF6750A4).copy(alpha = .62f)
        for (dark in listOf(false, true)) {
            val over = pages.map { shoot(Glass.Regular.tint(tint), dark, it, 1f) }
            for (other in over.drop(1)) assertEquals(0f, apart(over[0], other), .5f, "dark=$dark")
            val middle = over[0][200, 100]
            assertTrue(middle.blue - middle.green > .2f, "dark=$dark: the tint is there, $middle")
        }
    }

    /** iOS leaves a held switch, segment and tab bar lens clear (measured the same day). */
    @Test fun aLensStaysClear() {
        val lens = Glass(GlassStyle.clearLens())
        for (dark in listOf(false, true)) for (page in pages) {
            assertEquals(0f, apart(shoot(lens, dark, page, 0f), shoot(lens, dark, page, 1f)), 1f, "dark=$dark over $page")
        }
    }

    @Test fun theWayThereOnlyEverHidesMore() {
        for ((name, glass) in surfaces.take(2)) for (dark in listOf(false, true)) {
            val spreads = listOf(0f, .5f, 1f).map { spread(glass, dark, it) }
            assertTrue(spreads.zipWithNext().all { (less, more) -> more <= less + 1f }, "$name, dark=$dark: $spreads")
        }
    }

    /** The ink is judged against [glassLevel]: it has to say what is drawn. */
    @Test fun theInkIsJudgedAgainstTheSolid() {
        for (dark in listOf(false, true)) {
            val style = GlassStyle.menu(dark)
            val said = glassLevel(style, if (dark) Color.White else Color.Black, 0f, 1f, 0f, dark)
            val drawn = shoot(Glass(GlassStyle.menu(false), GlassStyle.menu(true)), dark, "stripes", 1f)[200, 100]
            assertTrue(difference(said, drawn) <= 3f, "dark=$dark: said $said, drawn $drawn")
        }
    }
}
