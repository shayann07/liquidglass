package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** With [LocalGlassAdaptiveForeground] off, [GlassForeground] is as if it were not there: the same bytes, and nothing made to read the page. */
class GlassForegroundOffTest {
    private class CountingContext(private val real: GraphicsContext) : GraphicsContext by real {
        var made = 0
        override fun createGraphicsLayer(): GraphicsLayer { made++; return real.createGraphicsLayer() }
    }

    private class Run(val picture: BufferedImage, val layers: Int, val probes: Int)

    /** Two labels on glass over a bright page, where white is hard to read; [wrap] puts them in a [GlassForeground]. */
    private fun shoot(on: Boolean?, wrap: Boolean): Run {
        lateinit var counter: CountingContext
        lateinit var region: GlassRegion
        val film = GlassFilm(300, 200) {
            val real = LocalGraphicsContext.current
            val count = androidx.compose.runtime.remember { CountingContext(real).also { counter = it } }
            CompositionLocalProvider(LocalGraphicsContext provides count) {
                if (on == null) Scene(wrap) { region = it } else CompositionLocalProvider(LocalGlassAdaptiveForeground provides on) { Scene(wrap) { region = it } }
            }
        }
        return film.use { it.skip(20); val picture = it.frame(); Run(picture, counter.made, region.probes.size) }
    }

    @Composable private fun Scene(wrap: Boolean, region: (GlassRegion) -> Unit) = LiquidGlassTheme(dark = true) {
        region(LocalGlassRegion.current!!)
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color.White, Color(0xFFFFD27A), Color(0xFF9BD4FF))))) {
            Row(Modifier.offset(30.dp, 60.dp).glassEffect(Glass.Regular).padding(20.dp, 12.dp)) {
                if (wrap) GlassForeground(Modifier.alignByBaseline()) { readable -> Label("Edit", 18, readable(Color.White)) }
                else Label("Edit", 18, Color.White, Modifier.alignByBaseline())
                if (wrap) GlassForeground(Modifier.alignByBaseline().size(90.dp, 40.dp)) { readable -> Label("All of it", 26, readable(Color(0xFFD0BCFF))) }
                else Label("All of it", 26, Color(0xFFD0BCFF), Modifier.alignByBaseline().size(90.dp, 40.dp))
            }
        }
    }

    @Composable private fun Label(text: String, size: Int, color: Color, modifier: Modifier = Modifier) =
        BasicText(text, modifier, TextStyle(color, size.sp))

    private fun BufferedImage.pixels(): IntArray = getRGB(0, 0, width, height, null, 0, width)

    @Test fun offIsByteForByteWhatItWasWithoutIt() {
        val without = shoot(false, wrap = false)
        val off = shoot(false, wrap = true)
        assertTrue(without.picture.pixels().contentEquals(off.picture.pixels()), "a GlassForeground that is off changed the picture")
        assertEquals(without.layers, off.layers, "a GlassForeground that is off made a layer")
        assertEquals(0, off.probes, "a GlassForeground that is off has the page read")
    }

    /** Nothing set is on, since 2.0.0. Glass without a [GlassForeground] on it has nothing read and looks the same either way. */
    @Test fun itIsOnUnlessTurnedOff() {
        assertEquals(1, shoot(null, wrap = true).probes)
        val plain = shoot(null, wrap = false)
        val off = shoot(false, wrap = false)
        assertEquals(0, plain.probes)
        assertEquals(off.layers, plain.layers)
        assertTrue(off.picture.pixels().contentEquals(plain.picture.pixels()))
    }

    /** The counter does see a probe: on, there is one more layer, and only one for two labels. */
    @Test fun onMakesOneLayer() {
        val off = shoot(false, wrap = true)
        val on = shoot(true, wrap = true)
        assertEquals(1, on.probes)
        assertEquals(off.layers + 1, on.layers)
    }
}
