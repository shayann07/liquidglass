package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [glassContrastSolid]: which solid an element takes under Increase Contrast. The renders are in [GlassIncreaseContrastTest]. */
class GlassContrastSolidTest {
    private fun solid(style: GlassStyle, dark: Boolean, amount: Float = 1f, flip: Float = 0f, lens: Boolean = false, side: Boolean? = null) =
        glassContrastSolid(style, amount, dark, flip, lens, side)
    private val light = false
    private val dark = true
    private fun FloatArray.isDark() = maxOf(this[0], this[1], this[2]) < .1f
    private fun FloatArray.isLight() = minOf(this[0], this[1], this[2]) > .9f

    @Test fun offIsZeroInBothThemes() {
        for (theme in listOf(false, true)) for (style in listOf(GlassStyle.Regular, GlassStyle.inApp(true)))
            assertTrue(solid(style, theme, amount = 0f).all { it.toRawBits() == 0 })
    }

    @Test fun plainGlassTakesTheThemesSide() {
        for (style in listOf(GlassStyle.Regular, GlassStyle.Clear, GlassStyle.Thick, GlassStyle.Chrome, GlassStyle.coverSheet())) {
            assertTrue(solid(style, light).isLight(), "$style under a light theme")
            assertTrue(solid(style, dark).isDark(), "$style under a dark theme")
        }
        for (tint in listOf(0f, 50f, 100f)) for (d in listOf(false, true)) for (style in listOf(GlassStyle.inApp(d, tint), GlassStyle.toolbar(d, tint), GlassStyle.menu(d), GlassStyle.sheet(d))) {
            val got = solid(style, d)
            assertTrue(if (d) got.isDark() else got.isLight(), "dark=$d tint=$tint: ${got.toList()}")
        }
    }

    @Test fun glassMadeDarkStaysDarkInALightTheme() {
        for (style in listOf(GlassStyle.inApp(true), GlassStyle.DarkChrome, GlassStyle.menu(), GlassStyle.dock(), GlassStyle.shellIcon(), GlassStyle.controlCenterTile()))
            assertTrue(solid(style, light).isDark(), "$style")
        assertTrue(solid(GlassStyle.controlCenterTile(active = true), dark).isLight())
        // A thin black wash on light glass is not dark glass.
        assertTrue(solid(GlassStyle.Regular.copy(tint = Color.Black.copy(alpha = .1f)), light).isLight())
    }

    @Test fun aBarKeepsItsStylesSideAndALensIsNeverCovered() {
        for (bar in listOf(false, true)) assertEquals(bar, glassBarContrastSide(GlassTabBarStyle.Calm(bar).bar))
        assertEquals(null, glassBarContrastSide(GlassStyle.Clear))
        assertTrue(solid(GlassTabBarStyle.Calm(false).bar, dark, side = false).isLight())
        val lens = solid(GlassStyle.clearLens(), dark, lens = true)
        assertEquals(0f, lens[3])
        assertTrue(lens.isDark(), "its border still needs the side")
    }

    @Test fun halfTheSettingCoversMoreThanHalf() {
        assertEquals(.95f, solid(GlassStyle.Regular, light)[3], 1e-6f)
        assertEquals(.95f * .75f, solid(GlassStyle.Regular, light, .5f)[3], 1e-6f)
        assertEquals(.95f * .75f, solid(GlassStyle.Regular, dark, .5f)[3], 1e-6f)
    }

    @Test fun aTintIsKeptAndMovedOnlyAsFarAsItsContentNeeds() {
        for (base in listOf(GlassStyle.inApp(false), GlassStyle.inApp(true)))
        for (r in 0..4) for (g in 0..4) for (b in 0..4) for (alpha in listOf(.62f, 1f)) for (amount in listOf(.5f, 1f)) {
            val c = Color(r / 4f, g / 4f, b / 4f)
            val got = solid(base.copy(tint = c.copy(alpha = alpha)), light, amount)
            val white = 1.05f / (c.luminance() + .05f) >= 3f
            val page = if (white) 1f else 0f
            fun shown(s: Float, t: Float) = s * got[3] + (page + (t - page) * alpha.coerceAtMost(.95f) + base.tintLift).coerceIn(0f, 1f) * (1f - got[3])
            val l = Color(shown(got[0], c.red), shown(got[1], c.green), shown(got[2], c.blue)).luminance() + .05f
            val ratio = if (white) 1.05f / l else l / .05f
            assertTrue(ratio >= 4.5f, "$c alpha=$alpha amount=$amount lift=${base.tintLift}: $ratio")
        }
        // Material 3's light primary already carries white at 6:1, so it is not touched.
        val primary = Color(0xFF6750A4)
        val kept = solid(GlassStyle.Regular.copy(tint = primary.copy(alpha = .62f)), light)
        assertEquals(listOf(primary.red, primary.green, primary.blue), kept.take(3))
    }

    @Test fun invertedGlassTakesTheOtherSide() {
        assertTrue(solid(GlassStyle(), light, flip = 1f).isDark())
        assertTrue(solid(GlassStyle(), dark, flip = 1f).isLight())
    }

    @Test fun withoutTheSettingNeitherProgramReadsIt() {
        for ((name, source) in listOf("material" to GLASS_SHADER_SOURCE, "container" to GLASS_CONTAINER_SHADER_SOURCE)) {
            val code = source.lines().map { it.substringBefore("//") }.filterNot { it.startsWith("uniform") }.joinToString("\n")
            val start = code.indexOf("if (uContrast > 0.0) {")
            assertTrue(start >= 0, "$name: the block is gated on the setting")
            val end = code.indexOf("\n    }", start)
            assertFalse("uContrast" in code.removeRange(start, end), "$name reads the setting outside its block")
        }
    }
}
