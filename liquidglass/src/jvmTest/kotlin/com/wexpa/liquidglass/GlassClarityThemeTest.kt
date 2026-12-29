package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The theme's clarity: who takes it, what it costs while it moves, and that it can be seen. */
class GlassClarityThemeTest {
    /**
     * What each piece of glass on a page is drawn as, and is known to the text on it as ([GlassMorphHandle.ground], which [GlassForeground] judges its
     * colour by), in the order it was composed.
     */
    private fun stylesOf(content: @Composable () -> Unit): List<GlassStyle?> {
        lateinit var region: GlassRegion
        return GlassFilm(400, 600) {
            LiquidGlassTheme(dark = true, clarity = 0.5f) {
                region = LocalGlassRegion.current!!
                Column(Modifier.fillMaxSize()) { content() }
            }
        }.use { film -> film.skip(3); region.glass.map { it.ground?.style } }
    }

    private fun control(dark: Boolean, clarity: Float) = GlassStyle.regular(GlassSurface.Control, dark, clarity)

    @Test fun allGlassTakesTheThemesClarityUnlessItHasItsOwn() {
        val styles = stylesOf {
            Box(Modifier.size(80.dp, 40.dp).glassEffect())
            Box(Modifier.size(80.dp, 40.dp).glassEffect(Glass.Regular.interactive()))
            Box(Modifier.size(80.dp, 40.dp).glassEffect(Glass.Toolbar))
            Box(Modifier.size(80.dp, 40.dp).glassEffect(Glass.Clear))
            Box(Modifier.size(80.dp, 40.dp).glassEffect(Glass.Regular.clarity(0f)))
            Box(Modifier.size(80.dp, 40.dp).glassEffect(Glass(GlassStyle.Thick)))
            GlassToolbarGroup { Box(Modifier.size(80.dp, 30.dp)) }
        }
        assertEquals(listOf<GlassStyle?>(control(true, 0.5f), control(true, 0.5f), control(true, 0.5f), GlassStyle.inApp(true, 0f), GlassStyle.inApp(true),
            GlassStyle.Thick, control(true, 0.5f)), styles)
    }

    @Test fun aNestedThemeThatDoesNotSayHasItsParents() {
        val styles = stylesOf {
            LiquidGlassTheme(dark = false) {
                Box(Modifier.size(80.dp, 40.dp).glassEffect())
                LiquidGlassTheme(dark = true, clarity = 1f) { Box(Modifier.size(80.dp, 40.dp).glassEffect()) }
            }
            LiquidGlassTheme(dark = true, clarity = 0f) { Box(Modifier.size(80.dp, 40.dp).glassEffect()) }
            LiquidGlassTheme(dark = true, glass = Glass.Clear) { Box(Modifier.size(80.dp, 40.dp).glassEffect()) }
        }
        assertEquals(listOf<GlassStyle?>(control(false, 0.5f), GlassStyle.inApp(true, 0f), GlassStyle.inApp(true), GlassStyle.inApp(true, 0f)), styles)
    }

    @Test fun aBarTakesItAndAStyleOfTheAppsOwnIsLeftAlone() {
        val own = GlassTabBarStyle.Calm()
        val styles = stylesOf {
            GlassTabBar(3, 0, {}, Modifier.width(300.dp)) { _, _ -> Box(Modifier.size(20.dp)) }
            GlassTabBar(3, 0, {}, Modifier.width(300.dp), style = own) { _, _ -> Box(Modifier.size(20.dp)) }
        }
        assertEquals(setOf<GlassStyle?>(GlassTabBarStyle.Calm(true, 0.5f).bar, own.bar), styles.toSet())
    }

    @Test fun reduceTransparencyKeepsAllGlassRegularAtLeast() {
        val styles = stylesOf {
            LiquidGlassTheme(dark = true, clarity = 1f, reduceTransparency = 1f) {
                Box(Modifier.size(80.dp, 40.dp).glassEffect())
                Box(Modifier.size(80.dp, 40.dp).glassEffect(Glass.Clear))
                GlassTabBar(3, 0, {}, Modifier.width(300.dp)) { _, _ -> Box(Modifier.size(20.dp)) }
            }
        }
        assertEquals(setOf<GlassStyle?>(GlassStyle.inApp(true), GlassTabBarStyle.Calm(true).bar), styles.toSet())
    }

    // ---- While it moves -------------------------------------------------------------------------------

    private class CountingContext(private val real: GraphicsContext) : GraphicsContext by real {
        var made = 0
        override fun createGraphicsLayer(): GraphicsLayer { made++; return real.createGraphicsLayer() }
    }

    private class Counts { var page = 0; var inGlass = 0; var left = 0 }

    @Composable private fun PlainPart(counts: Counts) {
        counts.page++
        Box(Modifier.size(40.dp).background(Color.Gray))
    }

    @Composable private fun Piece(counts: Counts) {
        Box(Modifier.size(120.dp, 50.dp).glassEffect()) {
            counts.inGlass++
            DisposableEffect(Unit) { onDispose { counts.left++ } }
        }
    }

    /** A slider or an animation of it restyles the glass that is there: no element leaves, no layer is made, and what is not glass is not composed at all. */
    @Test fun movingItOnlyRestylesTheGlass() {
        val counts = Counts()
        var clarity by mutableFloatStateOf(0f)
        lateinit var counter: CountingContext
        lateinit var region: GlassRegion
        GlassFilm(400, 400) {
            val real = LocalGraphicsContext.current
            val context = remember { CountingContext(real).also { counter = it } }
            CompositionLocalProvider(LocalGraphicsContext provides context) {
                LiquidGlassTheme(dark = true, clarity = clarity) {
                    region = LocalGlassRegion.current!!
                    Column(Modifier.fillMaxSize()) {
                        PlainPart(counts)
                        Piece(counts)
                        GlassEffectContainer { Box(Modifier.size(60.dp).glassEffect()) { DisposableEffect(Unit) { onDispose { counts.left++ } } } }
                        GlassTabBar(3, 0, {}, Modifier.width(300.dp)) { _, _ ->
                            DisposableEffect(Unit) { onDispose { counts.left++ } }
                            Box(Modifier.size(20.dp))
                        }
                    }
                }
            }
        }.use { film ->
            film.skip(20)
            val made = counter.made; val page = counts.page; val inGlass = counts.inGlass
            val layers = region.layers.toList()
            for (i in 1..10) { clarity = i / 10f; film.skip(1) }
            film.skip(3)
            assertEquals(GlassStyle.inApp(true, 0f), region.layers.filterIsInstance<GlassOverlayEntry>().single().style, "the glass has arrived")
            assertEquals(made, counter.made, "layers made")
            assertEquals(layers, region.layers.toList(), "no glass leaves the screen")
            assertEquals(0, counts.left, "nothing in glass is composed again from nothing")
            assertEquals(page, counts.page, "what is not glass is not composed")
            assertTrue(counts.inGlass - inGlass <= 10, "what holds the glass is composed once a frame at most: ${counts.inGlass - inGlass} times in 10")
        }
    }

    // ---- What it looks like ---------------------------------------------------------------------------

    private fun stripes(period: Int) = Modifier.drawBehind {
        drawRect(Color.White)
        var x = 0f
        while (x < size.width) { drawRect(Color.Black, Offset(x, 0f), Size(period / 2f, size.height)); x += period }
    }

    /** How much of the page's stripes comes through there, in levels of 255: the mean difference between the lightest and the darkest of a [period]. */
    private fun BufferedImage.stripesAt(left: Int, top: Int, width: Int, height: Int, period: Int): Float {
        var sum = 0f; var n = 0
        for (y in top until top + height step 4) for (x in left..left + width - period step period) {
            val levels = (x until x + period).map { getRGB(it, y).let { p -> ((p shr 16 and 255) + (p shr 8 and 255) + (p and 255)) / 3f } }
            sum += levels.max() - levels.min(); n++
        }
        return sum / n
    }

    /** One piece of [surface] at 50..350 x 80..220 over stripes. */
    private fun shoot(surface: GlassSurface, dark: Boolean, clarity: Float, reduceTransparency: Float = 0f, period: Int = 16): Float = GlassFilm(400, 300) {
        LiquidGlassTheme(dark = dark, clarity = clarity, reduceTransparency = reduceTransparency) {
            Box(Modifier.fillMaxSize().then(stripes(period))) {
                Box(Modifier.offset(50.dp, 80.dp).size(300.dp, 140.dp).glassEffect(Glass.on(surface, GlassLight.Default) { style, _ -> style }, RoundedCornerShape(28.dp)))
            }
        }
    }.use { it.skip(4); it.frame().stripesAt(128, 130, 128, 40, period) }

    @Test fun thePageIsSharperBehindAClearButtonOrCard() {
        for (surface in listOf(GlassSurface.Control, GlassSurface.Panel)) for (dark in listOf(true, false)) {
            val regular = shoot(surface, dark, 0f); val half = shoot(surface, dark, 0.5f); val clear = shoot(surface, dark, 1f)
            println("CLARITY $surface dark=$dark: stripes of 255 levels read $regular, $half, $clear")
            assertTrue(half > regular + 5f && clear > half + 5f, "$surface, dark=$dark: $regular, $half, $clear")
        }
    }

    /** A menu and a sheet only blur the page less, as iOS's do: broad stripes come through more clearly, fine ones not at all. */
    @Test fun aClearMenuOrSheetIsLessBlurredAndStillSoft() {
        for (surface in listOf(GlassSurface.Menu, GlassSurface.Sheet)) for (dark in listOf(true, false)) {
            val regular = shoot(surface, dark, 0f, period = 32); val clear = shoot(surface, dark, 1f, period = 32); val fine = shoot(surface, dark, 1f, period = 8)
            println("CLARITY $surface dark=$dark: broad stripes of 255 levels read $regular, $clear, fine ones at the clear end $fine")
            assertTrue(clear > regular + 10f, "$surface, dark=$dark: $regular, $clear")
            assertTrue(fine < 8f, "$surface, dark=$dark shows the page's detail: $fine")
        }
    }

    @Test fun thePageIsSharperBehindAClearBar() {
        fun bar(dark: Boolean, clarity: Float): Float = GlassFilm(400, 200) {
            LiquidGlassTheme(dark = dark, clarity = clarity) {
                Box(Modifier.fillMaxSize().then(stripes(16))) {
                    GlassTabBar(3, 0, {}, Modifier.offset(20.dp, 60.dp).width(360.dp)) { _, _ -> Box(Modifier.size(20.dp)) }
                }
            }
        }.use { it.skip(4); it.frame().stripesAt(160, 85, 160, 16, 16) }
        for (dark in listOf(true, false)) {
            val regular = bar(dark, 0f); val clear = bar(dark, 1f)
            println("CLARITY bar dark=$dark: stripes of 255 levels read $regular, $clear")
            assertTrue(clear > regular + 5f, "dark=$dark: $regular, $clear")
        }
    }

    @Test fun reduceTransparencyTakesTheClearnessAway() {
        for (dark in listOf(true, false)) {
            val clear = shoot(GlassSurface.Control, dark, 1f, reduceTransparency = 1f); val regular = shoot(GlassSurface.Control, dark, 0f, reduceTransparency = 1f)
            assertEquals(regular, clear, 0.01f, "dark=$dark")
        }
    }
}
