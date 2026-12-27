package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * What a held lens adds from the blurred page is worked out at once from a small copy on the desktop and the web. It has to look like the
 * passes at full size that it replaces there, and that Android still draws.
 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class GlassPageLiftTest {
    init { startTestGraphics() }

    @AfterTest fun reset() { glassLiftsAtOnce = true }

    private val pages: List<Pair<String, (Offset, Size) -> Color>> = listOf(
        "black" to { _, _ -> Color.Black }, "grey 40" to { _, _ -> Color(0xFF282828) }, "blue card" to { p, _ -> if (p.y > 60f) Color(0xFF3CB5F6) else Color.Black },
        "white" to { _, _ -> Color.White }, "orange bands" to { p, _ -> if ((p.y / 22f).toInt() % 2 == 0) Color(0xFFE8A050) else Color(0xFF402010) },
        "type on white" to { p, _ -> if ((p.y / 9f).toInt() % 3 == 0 && (p.x / 5f).toInt() % 2 == 0) Color.Black else Color.White },
        "half and half" to { p, s -> if (p.x > s.width / 2f) Color.White else Color(0xFF101418) },
    )

    /** The bar after 600 ms, with a finger held on its middle while [pressed]. */
    private fun bar(dark: Boolean, scale: Float, pressed: Boolean = true, page: (Offset, Size) -> Color): IntArray {
        // Only the last frames are drawn: a frame of this lens takes the CPU seconds.
        val frames = DrawnFrames()
        return ImageComposeScene((360 * scale).toInt(), (180 * scale).toInt(), Density(scale)) {
            LiquidGlassTheme(dark = dark, background = if (dark) Color.Black else Color.White) {
                Box(frames.modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize()) {
                        val whole = Size(size.width / scale, size.height / scale)
                        for (y in 0 until 180 step 1) { var x = 0; while (x < 360) { drawRect(page(Offset(x + .5f, y + .5f), whole), Offset(x * scale, y * scale), Size(5f * scale, scale)); x += 5 } }
                    }
                    GlassTabBar(3, 1, {}, Modifier.offset(20.dp, 90.dp).width(320.dp), GlassTabBarStyle.Calm(dark)) { _, _ -> Box(Modifier.size(20.dp)) }
                }
            }
        }.use { scene ->
            var t = 0L
            fun step() { t += 16; scene.render(t * 1_000_000L).close() }
            repeat(4) { step() }
            if (pressed) scene.sendPointerEvent(PointerEventType.Press, Offset(180f * scale, 121f * scale), timeMillis = t)
            repeat(36) { step() }
            frames.on = true; repeat(2) { step() }
            GlassLabScene.pixelsOf(scene.render((t + 16) * 1_000_000L))
        }
    }

    @Test fun nothingChangesAtRest() {
        for (dark in listOf(true, false)) for ((name, page) in pages) {
            glassLiftsAtOnce = false; val before = bar(dark, 2f, pressed = false, page)
            glassLiftsAtOnce = true; val after = bar(dark, 2f, pressed = false, page)
            assertTrue(before.contentEquals(after), "${if (dark) "dark" else "light"} $name")
        }
    }

    @Test fun theHeldLensLooksTheSame() {
        val out = File("build/page-lift").apply { mkdirs() }
        val wrong = mutableListOf<String>()
        for (dark in listOf(true, false)) for (scale in listOf(1f, 2f)) for ((name, page) in pages) {
            glassLiftsAtOnce = false; val before = bar(dark, scale, page = page)
            glassLiftsAtOnce = true; val after = bar(dark, scale, page = page)
            val off = before.indices.map { i -> (0..16 step 8).maxOf { abs((before[i] ushr it and 255) - (after[i] ushr it and 255)) } }
            val differ = off.filter { it > 0 }; val most = off.max()
            val high = differ.sorted().let { if (it.isEmpty()) 0 else it[(it.lastIndex * .99f).toInt()] }
            println("LIFT ${if (dark) "dark" else "light"} x$scale $name: ${differ.size} of ${off.size} differ, mean ${differ.average()}, p99 $high, most $most")
            val w = (360 * scale).toInt(); val h = before.size / w
            val picture = BufferedImage(w, h * 2, BufferedImage.TYPE_INT_RGB)
            picture.setRGB(0, 0, w, h, before, 0, w); picture.setRGB(0, h, w, h, after, 0, w)
            ImageIO.write(picture, "png", File(out, "${if (dark) "dark" else "light"}-$scale-${name.replace(' ', '-')}.png"))
            if (high > 2 || most > 4) wrong += "${if (dark) "dark" else "light"} x$scale $name: p99 $high, most $most"
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }
}
