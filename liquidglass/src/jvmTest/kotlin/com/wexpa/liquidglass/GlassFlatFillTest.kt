package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A segmented control at rest is two colours, drawn as those and not by the glass shader: no picture of the glass under it has to be made for it. */
@OptIn(ExperimentalTestApi::class)
class GlassFlatFillTest {
    init { startTestGraphics() }

    @Test fun onlyASegmentedControlAtRestIsFlat() {
        for (dark in listOf(true, false)) {
            val style = GlassTabBarStyle.Segmented(dark)
            assertNotNull(style.bar.flatColor, "track, dark $dark")
            assertEquals(style.pill.tint, glassSelectorMaterial(style, 0f, 0f).flatColor, "thumb at rest, dark $dark")
            assertNotNull(glassSelectorStandIn(style.pill, style.bar, dark, shaders = true).flatColor, "with a stand-in named, dark $dark")
            assertNull(glassSelectorMaterial(style, .02f, 0f).flatColor, "a thumb that is becoming a lens, dark $dark")
            val calm = GlassTabBarStyle.Calm(dark)
            assertNull(calm.bar.flatColor); assertNull(glassSelectorMaterial(calm, 0f, 0f).flatColor)
        }
    }

    /** Exact to a level: the shader's own rounding leaves it up to two away. */
    @Test fun itIsItsColourOverThePage() {
        for (dark in listOf(true, false)) runComposeUiTest {
            val page = if (dark) Color(0xFF2C2C2D) else Color(0xFFC8D0E0); val style = GlassTabBarStyle.Segmented(dark)
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    LiquidGlassTheme(dark = dark) {
                        Box(Modifier.size(360.dp, 120.dp).background(page), Alignment.Center) { GlassTabBar(3, 0, {}, Modifier.width(300.dp), style) { _, _ -> } }
                    }
                }
            }
            waitForIdle()
            val drawn = onRoot().captureToImage().toPixelMap(); val track = style.bar.tint.compositeOver(page); val thumb = style.pill.tint.compositeOver(track)
            for ((name, at, wanted) in listOf(Triple("thumb", 80, thumb), Triple("track", 280, track), Triple("page", 10, page))) {
                val got = drawn[at, 60]
                for ((a, b) in listOf(got.red to wanted.red, got.green to wanted.green, got.blue to wanted.blue)) assertEquals(b, a, 1.6f / 255f, "dark $dark, $name: $got for $wanted")
            }
        }
    }
}
