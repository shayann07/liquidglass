package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface

/** A panel's shader runs for the panel's own layer, not for all of the window (#78), and that changes no pixel of it. */
class GlassKeptToLayerTest {
    init { startTestGraphics() }

    @AfterTest fun reset() { glassKeptToLayer = true }

    /** Pixels drawn outside a layer of 120 x 60 at 100, 80 by a shader that paints wherever it is run. */
    private fun outside(strip: Boolean): Int {
        val effect = RuntimeEffect.makeForShader("uniform shader content; half4 main(float2 p) { return half4(1.0, content.eval(p).a, 1.0, 1.0); }")
        return Surface.makeRasterN32Premul(500, 300).use { surface ->
            val canvas = surface.canvas
            canvas.clear(0); canvas.translate(100f, 80f)
            val filter = org.jetbrains.skia.ImageFilter.makeRuntimeShader(RuntimeShaderBuilder(effect), "content", null).keptToLayer(100f, 40f, 10f, strip)
            Paint().use { it.imageFilter = filter; canvas.saveLayer(0f, 0f, 120f, 60f, it) }
            Paint().use { it.color = -1; canvas.drawRect(Rect.makeWH(120f, 60f), it) }
            canvas.restore()
            Bitmap().use { bitmap ->
                bitmap.allocPixels(ImageInfo.makeN32Premul(500, 300)); check(surface.readPixels(bitmap, 0, 0))
                assertEquals(-1, bitmap.getColor(160, 110), "nothing was drawn in the layer")
                (0 until 300).sumOf { y -> (0 until 500).count { x -> !(x in 100 until 220 && y in 80 until 140) && bitmap.getColor(x, y) != 0 } }
            }
        }
    }

    @Test fun theShaderRunsForTheLayerAlone() {
        assertEquals(0, outside(strip = false)); assertEquals(0, outside(strip = true))
        glassKeptToLayer = false
        assertTrue(outside(strip = false) > 100_000, "the check does not see a shader that runs for all of the window")
    }

    private fun picture(dark: Boolean, scale: Float, content: @Composable () -> Unit): IntArray =
        ImageComposeScene((420 * scale).toInt(), (300 * scale).toInt(), Density(scale)) {
            LiquidGlassTheme(dark = dark, background = if (dark) Color.Black else Color.White) {
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(if (dark) Color(0xFF203050) else Color(0xFFE8D8C0))
                        for (i in 0..(size.width / 18f).toInt() step 2) drawRect(Color(0xFFD03868), Offset(i * 18f, 0f), Size(18f, size.height))
                        for (i in 0..(size.height / 25f).toInt() step 3) drawRect(Color(0xFF30A060), Offset(0f, i * 25f), Size(size.width, 9f))
                    }
                    content()
                }
            }
        }.use { scene -> repeat(4) { scene.render(it * 16_000_000L) }; GlassLabScene.pixelsOf(scene.render(64_000_000L)) }

    @Test fun noPixelOfAPanelChanges() {
        val frosted = { dark: Boolean -> Glass(GlassStyle.sheet(dark), GlassStyle.sheet(dark)) }
        val scenes: List<Pair<String, @Composable (Boolean) -> Unit>> = listOf(
            "panel" to { _ -> Box(Modifier.offset(40.dp, 60.dp).size(300.dp, 120.dp).glassEffect(Glass.Regular, RoundedCornerShape(28.dp))) },
            "round button" to { _ -> Box(Modifier.offset(40.dp, 60.dp).size(48.dp).glassEffect(Glass.Regular)) },
            "at the page's corner" to { _ -> Box(Modifier.offset((-20).dp, (-10).dp).size(120.dp, 60.dp).glassEffect(Glass.Regular)) },
            "sheet past the bottom" to { dark -> Box(Modifier.offset(20.dp, 200.dp).size(380.dp, 240.dp).glassEffect(frosted(dark), RoundedCornerShape(38.dp))) },
            "tab bar" to { dark -> GlassTabBar(3, 1, {}, Modifier.offset(40.dp, 200.dp).width(320.dp), GlassTabBarStyle.Calm(dark)) { _, _ -> Box(Modifier.size(20.dp)) } },
            "container" to { _ -> GlassEffectContainer(Modifier.offset(40.dp, 60.dp), spacing = 30.dp) { Row { repeat(2) { Box(Modifier.offset((it * 12).dp).size(60.dp).glassEffect(Glass.Regular)) } } } },
        )
        val wrong = mutableListOf<String>()
        for ((name, content) in scenes) for (dark in listOf(false, true)) for (scale in listOf(1f, 1.25f)) {
            glassKeptToLayer = false; val before = picture(dark, scale) { content(dark) }
            glassKeptToLayer = true; val after = picture(dark, scale) { content(dark) }
            val differ = before.indices.filter { before[it] != after[it] }
            val most = differ.maxOfOrNull { i -> (0..24 step 8).maxOf { abs((before[i] ushr it and 255) - (after[i] ushr it and 255)) } } ?: 0
            val w = (420 * scale).toInt()
            println("KEPT $name dark=$dark x$scale: ${differ.size} pixels differ, by $most at most" + (differ.firstOrNull()?.let { ", first at ${it % w},${it / w}" } ?: ""))
            if (differ.isNotEmpty()) wrong += "$name dark=$dark x$scale: ${differ.size} pixels, $most levels"
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }
}
