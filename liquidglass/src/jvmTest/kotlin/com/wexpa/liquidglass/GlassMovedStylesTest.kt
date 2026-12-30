package com.wexpa.liquidglass

import androidx.compose.ui.graphics.Color
import kotlin.test.Test

/** Every style that got a plain name, and every one the tests now write themselves, is the preset it replaces. */
class GlassMovedStylesTest {
    @Test fun theDefaultsKeepTheirLook() {
        assertSameStyle(GlassStyle.Regular, DefaultGlassStyle, "glass that is given no style")
        assertSameStyle(GlassStyle.coverSheet(), CoverSheetGlass, "cover sheet")
        assertSameStyle(GlassStyle.DarkChrome, GlassTabBarStyle.DefaultBar, "bar")
        assertSameStyle(GlassTabBarStyle.RestingInset, GlassTabBarStyle.DefaultPill, "pill")
        assertSameStyle(GlassTabBarStyle.HeldLens, GlassTabBarStyle.DefaultLens, "lens")
        assertSameStyle(GlassTabBarStyle.Dark, GlassTabBarStyle(), "tab bar")
        val color = Color(118, 118, 128).copy(alpha = .24f)
        assertSameStyle(GlassTabBarStyle.RestingInsetMeasured.copy(tint = color, tintLift = 0f, softDetail = 0f), flatFill(color), "flat fill")
    }

    @Test fun theTestsOwnStylesAreThePresetsTheyReplace() {
        for (dark in listOf(true, false)) {
            for (tint in listOf(-10f, 0f, 1f, 20f, 29f, 50f, 75f, 100f, 130f)) assertSameStyle(GlassStyle.inApp(dark, tint), TestGlass.inApp(dark, tint), "$dark, $tint")
            assertSameStyle(GlassTabBarStyle.Measured(dark), TestBars.capsule(dark), "capsule, dark $dark")
            assertSameStyle(GlassTabBarStyle.V3(dark), TestBars.v3(dark), "V3, dark $dark")
        }
        assertSameStyle(GlassStyle.Clear, TestGlass.clear, "clear")
        assertSameStyle(GlassStyle.Thick, TestGlass.thick, "thick")
        assertSameStyle(GlassStyle.Chrome, TestGlass.chrome, "chrome")
    }
}
