package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What glass looks like where there is no shader (Android 12 and older), drawn through the same calls as on such a phone:
 * [LiquidGlassDiagnostics.standIn] turns the shaders off. The faults were seen on a Huawei JKM-LX1 with Android 9
 * (review/atlas/android-stand-in-2026-12-25). One pixel here is one dp.
 */
@OptIn(LiquidGlassDiagnosticApi::class)
class GlassStandInTest {
    init { startTestGraphics() }

    @BeforeTest fun withoutShaders() { LiquidGlassDiagnostics.standIn = true }
    @AfterTest fun reset() = LiquidGlassDiagnostics.reset()

    private fun shoot(dark: Boolean, page: Color, reduceTransparency: Float = 0f, increaseContrast: Float = 0f,
                      content: @Composable () -> Unit): PixelMap {
        val scene = ImageComposeScene(400, 200, Density(1f)) {
            LiquidGlassTheme(dark = dark, background = page, reduceTransparency = reduceTransparency, increaseContrast = increaseContrast) {
                Box(Modifier.fillMaxSize().background(page)) { content() }
            }
        }
        try {
            repeat(60) { scene.render(it * 16_000_000L) }
            return scene.render(960_000_000L).toComposeImageBitmap().toPixelMap()
        } finally {
            scene.close()
        }
    }

    /** One element of 200 x 100 at (100, 50). */
    private fun panel(glass: Glass, dark: Boolean, page: Color, shape: Shape = RoundedCornerShape(20.dp),
                      reduceTransparency: Float = 0f, increaseContrast: Float = 0f): PixelMap =
        shoot(dark, page, reduceTransparency, increaseContrast) {
            Box(Modifier.offset(100.dp, 50.dp).size(200.dp, 100.dp).glassEffect(glass, shape))
        }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (max(x, y) + .05f) / (min(x, y) + .05f)
    }

    private fun difference(a: Color, b: Color): Float =
        255f * max(abs(a.red - b.red), max(abs(a.green - b.green), abs(a.blue - b.blue)))

    /** The worst contrast of [ink] over the panel's interior, 8 px clear of its edge. */
    private fun worst(p: PixelMap, ink: Color): Float {
        var least = Float.MAX_VALUE
        for (y in 58..141 step 3) for (x in 130..270 step 5) least = min(least, contrast(p[x, y], ink))
        return least
    }

    private val pages = listOf(Color.White, Color.Black, Color(0xFF808080), Color(0xFFE0408A))

    @Test fun textReadsOnEveryMaterialInBothAppearances() {
        val glasses = mapOf("Regular" to Glass.Regular, "Clear" to Glass.Clear, "TabBar" to Glass.TabBar, "Toolbar" to Glass.Toolbar,
            "Thick" to Glass(GlassStyle.Thick), "Chrome" to Glass(GlassStyle.Chrome), "Plain" to Glass(GlassStyle()),
            "Regular style" to Glass(GlassStyle.Regular),
            "Menu" to Glass(GlassStyle.menu(false), GlassStyle.menu(true)), "Sheet" to Glass(GlassStyle.sheet(false), GlassStyle.sheet(true)))
        val failures = mutableListOf<String>()
        for ((name, glass) in glasses) for (dark in listOf(false, true)) for (page in pages) {
            // The second ink is the weakest one Material puts on a surface: its primary colour.
            for (ink in if (dark) listOf(Color.White, Color(0xFFD0BCFF)) else listOf(Color.Black, Color(0xFF6750A4))) {
                val c = worst(panel(glass, dark, page), ink)
                if (c < 4.5f) failures += "$name ${if (dark) "dark" else "light"} over $page, ink $ink: $c"
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /** A style tied to one appearance keeps it in both themes: one that does not invert, or whose tint is nearly solid. */
    @Test fun aStyleMadeForOneAppearanceKeepsIt() {
        val light = listOf(GlassStyle().copy(invertsWithBackdrop = false), GlassStyle.Regular.copy(tint = Color.White.copy(alpha = .9f)))
        val darkOnes = listOf(GlassStyle.menu(true), GlassStyle.Regular.copy(tint = Color.Black.copy(alpha = .9f)))
        for (dark in listOf(false, true)) for (page in pages) {
            for ((i, style) in light.withIndex()) worst(panel(Glass(style), dark, page), Color.Black).let {
                assertTrue(it >= 4.5f, "light style $i, dark=$dark over $page: $it")
            }
            for ((i, style) in darkOnes.withIndex()) worst(panel(Glass(style), dark, page), Color.White).let {
                assertTrue(it >= 4.5f, "dark style $i, dark=$dark over $page: $it")
            }
        }
    }

    @Test fun aTintedButtonCarriesTheTintFromEdgeToEdge() {
        val light = panel(Glass.Regular.tint(Color(0xFF6750A4).copy(alpha = .62f)), false, Color.White)
        assertTrue(worst(light, Color.White) >= 4.5f, "white on the light scheme's primary: ${worst(light, Color.White)}")
        val dark = panel(Glass.Regular.tint(Color(0xFFD0BCFF).copy(alpha = .62f)), true, Color.Black)
        assertTrue(worst(dark, Color(0xFF381E72)) >= 4.5f, "onPrimary on the dark scheme's primary: ${worst(dark, Color(0xFF381E72))}")
    }

    @Test fun aNestedThemeKeepsItsOwnAppearance() {
        val p = shoot(dark = false, page = Color.White) {
            LiquidGlassTheme(dark = true) {
                Box(Modifier.offset(100.dp, 50.dp).size(200.dp, 100.dp).glassEffect(Glass.Clear, RoundedCornerShape(20.dp)))
            }
        }
        assertTrue(worst(p, Color.White) >= 4.5f, "white text in a dark section of a light app: ${worst(p, Color.White)}")
    }

    @Test fun lightGlassHasAnEdgeOnAWhitePage() {
        val p = panel(Glass.Regular, false, Color.White)
        val edge = (45..55).maxOf { difference(p[200, it], p[200, 100]) }
        assertTrue(edge >= 12f, "the outline stands $edge levels off the surface")
    }

    @Test fun aLensShowsWhatItLiesOn() {
        for (dark in listOf(false, true)) for (page in pages) {
            val p = panel(Glass.Lens(1.4f), dark, page)
            assertTrue(difference(p[200, 100], page) <= 40f, "dark=$dark over $page: the lens hides it, ${p[200, 100]}")
        }
    }

    @Test fun aCoverSheetsEdgeLeavesTheSheetVisible() {
        val p = shoot(dark = false, page = Color.White) {
            Box(Modifier.offset(100.dp, 50.dp).size(200.dp, 100.dp)
                .glassEffect(Glass(GlassStyle.coverSheet()), RoundedCornerShape(20.dp)))
        }
        assertTrue(difference(p[200, 100], Color.White) <= 25f, "the sheet's content is covered: ${p[200, 100]}")
    }

    private object Star : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = Outline.Generic(Path().apply {
            // A diamond: its box's corners are far outside it.
            moveTo(size.width / 2f, 0f); lineTo(size.width, size.height / 2f)
            lineTo(size.width / 2f, size.height); lineTo(0f, size.height / 2f); close()
        })
    }

    @Test fun aPathShapeIsDrawnAsThatShape() {
        val p = panel(Glass.Regular, false, Color.Black, Star)
        assertTrue(difference(p[200, 100], Color.Black) > 100f, "the shape is painted")
        for ((x, y) in listOf(108 to 58, 292 to 58, 108 to 142, 292 to 142)) {
            assertEquals(Color.Black, p[x, y], "($x, $y) is inside the shape's box but outside the shape")
        }
    }

    @Test fun eachCornerKeepsItsOwnRadius() {
        // A bottom sheet: round at the top, square at the bottom.
        val p = panel(Glass.Regular, false, Color.Black, RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp))
        assertEquals(Color.Black, p[103, 53], "the round corner is cut")
        assertTrue(difference(p[103, 146], Color.Black) > 100f, "the square corner is filled")
    }

    @Test fun aSurfaceTheAppSetsIsPaintedAsBefore() {
        val surface = Color(0xFF2060A0)
        val style = GlassStyle.Regular.copy(fallbackSurface = surface)
        val p = panel(Glass(style), dark = false, page = Color.Black, shape = RectangleShape)
        // The tint runs from 1.9 times its opacity at the lit top to 0.85 at the bottom, over the app's surface.
        val top = (style.tint.alpha * 1.9f).coerceAtMost(1f)
        val expected = style.tint.copy(alpha = top + (style.tint.alpha * .85f - top) * .895f).compositeOver(surface)
        assertTrue(difference(p[200, 139], expected) <= 3f, "${p[200, 139]} for $expected")
        // The old default, set by an app, is a value like any other.
        val old = panel(Glass(GlassStyle.Clear.copy(fallbackSurface = Color(0xF2141416))), dark = false, page = Color.White)
        assertTrue(old[200, 100].luminance() < .05f, "a dark surface an app asked for stays dark: ${old[200, 100]}")
    }

    @Test fun reduceTransparencyLeavesNothingOfThePage() {
        for (dark in listOf(false, true)) for (style in listOf(Glass.Regular, Glass.Clear, Glass(GlassStyle.Clear.copy(fallbackSurface = Color(0xE02060A0))))) {
            val over = pages.map { panel(style, dark, it, reduceTransparency = 1f)[200, 100] }
            assertTrue(over.all { it == over[0] }, "dark=$dark $style: $over")
        }
    }

    @Test fun increaseContrastGivesASolidSurfaceAndAClearBorder() {
        for (dark in listOf(false, true)) for (page in listOf(Color.White, Color.Black)) {
            val ink = if (dark) Color.White else Color.Black
            val p = panel(Glass.Regular, dark, page, increaseContrast = 1f)
            assertTrue(worst(p, ink) >= 18f, "dark=$dark over $page: text ${worst(p, ink)}")
            val border = (47..53).maxOf { contrast(p[200, it], p[200, 100]) }
            assertTrue(border >= 4.5f, "dark=$dark over $page: border $border")
        }
        val lens = panel(Glass.Lens(1.4f), false, Color(0xFF808080), increaseContrast = 1f)
        assertTrue(difference(lens[200, 100], Color(0xFF808080)) <= 40f, "a lens stays see-through: ${lens[200, 100]}")
    }

    @Test fun membersOfAContainerAreEachPainted() {
        for (dark in listOf(false, true)) {
            val page = if (dark) Color.White else Color.Black
            val p = shoot(dark, page) {
                GlassEffectContainer(Modifier.offset(50.dp, 50.dp).size(300.dp, 100.dp), spacing = 10.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(60.dp)) {
                        Box(Modifier.size(100.dp).glassEffect(shape = CircleShape))
                        Box(Modifier.width(100.dp).height(80.dp).glassEffect(shape = RoundedCornerShape(20.dp)))
                    }
                }
            }
            assertTrue(difference(p[100, 100], page) > 100f, "dark=$dark: the circle is drawn, ${p[100, 100]}")
            assertTrue(difference(p[260, 90], page) > 100f, "dark=$dark: the card is drawn, ${p[260, 90]}")
            assertEquals(page, p[180, 100], "nothing between them")
            assertEquals(page, p[55, 55], "nor in the circle's box corner")
        }
    }

    /** A bar of three tabs, each item a 20 x 20 block of its ink, over the middle of the page. */
    private fun bar(dark: Boolean, style: GlassTabBarStyle, selected: Color, other: Color, page: Color = if (dark) Color.Black else Color.White,
                    materialize: Float = 1f, increaseContrast: Float = 0f): PixelMap = shoot(dark, page, increaseContrast = increaseContrast) {
        Box(Modifier.offset(50.dp, 60.dp).size(300.dp, 64.dp)) {
            GlassTabBar(3, 0, {}, Modifier.fillMaxSize(), style, materialize = materialize) { _, isSelected ->
                Box(Modifier.size(20.dp).background(if (isSelected) selected else other))
            }
        }
    }

    private val barStyles: Map<String, (Boolean) -> GlassTabBarStyle> = mapOf("Calm" to { GlassTabBarStyle.Calm(it) },
        "CalmClear" to { GlassTabBarStyle.CalmClear(it) }, "V3" to { GlassTabBarStyle.V3(it) }, "Measured" to { GlassTabBarStyle.Measured(it) })

    private fun PixelMap.blocks(ink: Color): Pair<Int, List<Int>> {
        val xs = (50 until 350).filter { x -> (62 until 122).any { y -> difference(this[x, y], ink) <= 1f } }
        val count = (50 until 350).sumOf { x -> (62 until 122).count { y -> difference(this[x, y], ink) <= 1f } }
        return count to xs
    }

    @Test fun theSelectedTabsInkIsDrawnOverItsSelector() {
        for ((name, style) in barStyles) for (dark in listOf(false, true)) {
            val ink = if (dark) Color(0xFFD0BCFF) else Color(0xFF6750A4)
            val p = bar(dark, style(dark), selected = ink, other = Color(0xFF00A000))
            val (count, xs) = p.blocks(ink)
            assertTrue(count >= 300, "$name dark=$dark: the selected tab's own colour is on $count of 400 pixels")
            val mid = xs.average().toInt()
            val beside = p[xs.min() - 3, 92]
            assertTrue(contrast(beside, ink) >= 4.5f, "$name dark=$dark: $ink on its selector $beside: ${contrast(beside, ink)}")
            // The selector is there to be seen: it stands off the bar around the third tab.
            val bar = p[mid + 200 + 20, 92]
            assertTrue(difference(beside, bar) >= 10f, "$name dark=$dark: selector $beside on bar $bar")
        }
    }

    @Test fun aBarThatHasNotMaterializedIsNotDrawn() {
        for (dark in listOf(false, true)) {
            val page = if (dark) Color.White else Color.Black
            fun at(m: Float) = difference(bar(dark, GlassTabBarStyle.Calm(dark), Color.Red, Color.Red, page, materialize = m)[165, 92], page)
            assertTrue(at(0f) <= 1f, "dark=$dark: nothing at 0, ${at(0f)}")
            assertTrue(at(.5f) in 60f..180f, "dark=$dark: half at 0.5, ${at(.5f)}")
            assertTrue(at(1f) > 180f, "dark=$dark: all of it at 1, ${at(1f)}")
        }
    }
}
