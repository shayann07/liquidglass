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
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** The web draws a tab bar's lens at half its resolution while it travels ([GlassLensMotion]). */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class GlassLensMotionTest {
    init { startTestGraphics() }

    @AfterTest fun reset() { glassLensShareInMotion = glassLensMotionShare }

    /** Before a touch, in the middle of a drag, and held still at its end for two seconds. */
    private fun drag(share: Float): List<IntArray> {
        glassLensShareInMotion = share
        val frames = DrawnFrames()
        return ImageComposeScene(360, 180, Density(1f)) {
            LiquidGlassTheme(dark = true, background = Color.Black) {
                Box(frames.modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize()) { for (y in 0 until 180 step 22) drawRect(if (y / 22 % 2 == 0) Color(0xFFE8A050) else Color(0xFF402010), Offset(0f, y.toFloat()), Size(360f, 22f)) }
                    GlassTabBar(3, 0, {}, Modifier.offset(20.dp, 90.dp).width(320.dp), GlassTabBarStyle.Calm(true)) { _, _ -> Box(Modifier.size(20.dp)) }
                }
            }
        }.use { scene ->
            var t = 0L
            fun step() = scene.render((t * 1_000_000L).also { t += 16 })
            fun shot(): IntArray { frames.on = true; return GlassLabScene.pixelsOf(step()).also { frames.on = false } }
            frames.on = false
            repeat(8) { step().close() }
            val before = shot()
            scene.sendPointerEvent(PointerEventType.Press, Offset(75f, 121f), timeMillis = t)
            repeat(38) { step().close() }
            var x = 75f
            fun move() { x += 5f; scene.sendPointerEvent(PointerEventType.Move, Offset(x, 121f), timeMillis = t) }
            repeat(15) { move(); step().close() }
            move()
            val moving = shot()
            repeat(125) { step().close() }
            listOf(before, moving, shot())
        }
    }

    private fun off(a: IntArray, b: IntArray) = a.indices.map { i -> (0..16 step 8).maxOf { abs((a[i] ushr it and 255) - (b[i] ushr it and 255)) } }
    private fun mean(a: IntArray) = a.sumOf { (0..16 step 8).sumOf { s -> it ushr s and 255 } } / (3.0 * a.size)

    @Test fun onlyATravellingLensIsSofter() {
        val sharp = drag(1f); val soft = drag(.5f)
        val off = sharp.indices.map { off(sharp[it], soft[it]) }
        println("MOTION before ${off[0].max()}, moving ${off[1].count { it > 0 }} differ, most ${off[1].max()}, mean ${mean(sharp[1])} -> ${mean(soft[1])}, still ${off[2].max()}")
        assertTrue(off[0].max() == 0, "softer before a touch")
        assertTrue(off[1].max() > 0, "as sharp in motion as at rest")
        assertTrue(abs(mean(sharp[1]) - mean(soft[1])) < 1.0, "lighter or darker in motion: ${mean(sharp[1])} -> ${mean(soft[1])}")
        assertTrue(off[2].max() == 0, "not sharp again: ${off[2].count { it > 0 }} pixels, most ${off[2].max()}")
    }
}
