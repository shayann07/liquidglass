package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * An app that opens on the stand-in and gets its glass while it runs, as the web demo does on a first visit (#78): what it shows then is what an app
 * shows that had its glass from the start.
 */
@OptIn(LiquidGlassDiagnosticApi::class)
class GlassStandInLiveTest {
    @AfterTest fun reset() { LiquidGlassDiagnostics.reset(); glassFirstStart = GlassFirstStart.Done; glassDrawnOnce = skikoKeepsRecordings }

    @Composable private fun App(dark: Boolean) = LiquidGlassTheme(dark = dark) {
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0..15) drawRect(if (i % 2 == 0) Color(0xFF3060C0) else Color(0xFFF0D0A0), Offset(i * 20f, 0f), Size(20f, size.height))
        }
        Box(Modifier.offset(20.dp, 10.dp).size(120.dp, 50.dp).glassEffect(Glass.Regular)) {
            GlassForeground { readable -> Box(Modifier.offset(50.dp, 15.dp).size(20.dp).background(readable(if (dark) Color.White else Color.Black))) }
        }
        GlassEffectContainer(Modifier.offset(160.dp, 10.dp)) {
            Row { Box(Modifier.size(40.dp).glassEffect(Glass.Regular)); Box(Modifier.size(40.dp).glassEffect(Glass.Regular)) }
        }
        GlassTabBar(3, 1, {}, Modifier.offset(20.dp, 100.dp).width(240.dp), style = GlassTabBarStyle.Calm(dark)) { _, _ -> Box(Modifier.size(20.dp).background(Color.Red)) }
    }

    /** The page is read for the ink on another thread, however long that takes: the picture counts once it has stayed the same. */
    private fun GlassFilm.settled(): BufferedImage {
        var last = frame(); var same = 0
        repeat(400) { i ->
            skip(5); Thread.sleep(20)
            val next = frame()
            same = if (differ(last, next) == 0) same + 1 else 0
            last = next
            if (i >= 12 && same >= 12) return last
        }
        fail("the picture is still changing after 400 frames")
    }

    private fun differ(a: BufferedImage, b: BufferedImage): Int {
        var worst = 0
        for (y in 0 until a.height) for (x in 0 until a.width) for (shift in listOf(0, 8, 16))
            worst = maxOf(worst, abs((a.getRGB(x, y) shr shift and 255) - (b.getRGB(x, y) shr shift and 255)))
        return worst
    }

    /** The first start after an install on Android: the page with the stand-in, then the same glass as on every other start. */
    @Test fun aFirstStartShowsThePageThenTheGlass() {
        for (dark in listOf(false, true)) {
            val whole = GlassFilm(300, 200) { App(dark) }.use { it.settled() }
            LiquidGlassDiagnostics.standIn = true
            val standIn = GlassFilm(300, 200) { App(dark) }.use { it.settled() }
            LiquidGlassDiagnostics.standIn = false
            glassFirstStart = GlassFirstStart.Page
            GlassFilm(300, 200) { App(dark) }.use { film ->
                assertTrue(differ(film.settled(), standIn) <= 1, "dark=$dark: the page comes first, without glass")
                glassFirstStart = GlassFirstStart.Glass
                assertTrue(differ(film.settled(), whole) <= 1, "dark=$dark: then its glass")
            }
            assertTrue(differ(whole, standIn) > 8, "dark=$dark: the two look different, or this proves nothing")
            glassFirstStart = GlassFirstStart.Done
        }
    }

    /** Also as the web draws, from one picture for each layer ([glassDrawnOnce]). */
    @Test fun glassThatComesLaterLooksLikeGlassFromTheStart() {
        for (once in listOf(skikoKeepsRecordings, true).distinct()) for (dark in listOf(false, true)) {
            glassDrawnOnce = once
            LiquidGlassDiagnostics.standIn = false
            val whole = GlassFilm(300, 200) { App(dark) }.use { it.settled() }
            LiquidGlassDiagnostics.standIn = true
            GlassFilm(300, 200) { App(dark) }.use { film ->
                val plain = film.settled()
                assertTrue(differ(plain, whole) > 30, "the stand-in looks like glass, so this shows nothing")
                LiquidGlassDiagnostics.standIn = false
                val later = film.settled()
                assertTrue(differ(later, whole) <= 2, "dark $dark, once $once: ${differ(later, whole)} levels from glass that was there from the start")
            }
        }
    }
}
