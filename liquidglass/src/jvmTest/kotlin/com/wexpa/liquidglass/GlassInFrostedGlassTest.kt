package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A control inside a glass sheet lies on the sheet, so its rim bends the sheet's frosted picture. Seen on a Pixel 7 in the
 * planets app (26 December, light): the segmented control in the sheet bent the sharp page behind the sheet instead, a
 * ragged dark streak all round it. The page here is stripes 8 px wide, which the sheet's frost flattens.
 */
class GlassInFrostedGlassTest {
    private val out = File("build/reports/atlas/in-frosted-glass").apply { mkdirs() }

    private enum class Control { None, Bar, Button, Container }

    @Composable private fun Page(dark: Boolean, sheet: Boolean = true, onPage: Boolean = false, control: Control) = LiquidGlassTheme(dark = dark) {
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0 until (size.width / 16).toInt() + 1) drawRect(Color(0xFF0A32C8), Offset(i * 16f, 0f), Size(8f, size.height))
            for (i in 0 until (size.width / 16).toInt() + 1) drawRect(Color(0xFFBEEBFF), Offset(i * 16f + 8f, 0f), Size(8f, size.height))
        }
        // The same on the page itself: a card.
        val place: @Composable (@Composable () -> Unit) -> Unit = { if (onPage) it() else GlassOverlay { it() } }
        if (sheet) place {
            Box(Modifier.offset(10.dp, 10.dp).size(300.dp, 140.dp).glassEffect(Glass(GlassStyle.sheet(dark)), RoundedCornerShape(30.dp))) {
                val at = Modifier.offset(30.dp, 50.dp)
                when (control) {
                    Control.None -> {}
                    Control.Bar -> GlassTabBar(2, 0, {}, at.width(240.dp), style = GlassTabBarStyle.Calm(dark).copy(height = 40.dp)) { _, _ -> }
                    Control.Button -> Box(at.size(240.dp, 40.dp).glassEffect(Glass.Regular.interactive()))
                    Control.Container -> GlassEffectContainer(at) { Box(Modifier.size(240.dp, 40.dp).glassEffect(Glass.Regular)) }
                }
            }
        }
    }

    private fun scene(content: @Composable () -> Unit, block: (frame: () -> BufferedImage) -> Unit) {
        val scene = ImageComposeScene(320, 160, Density(1f), content = content)
        var time = 0L
        try {
            block {
                time += 16_666_667L
                org.jetbrains.skia.Bitmap.makeFromImage(scene.render(time)).asComposeImageBitmap().toAwtImage()
            }
        } finally { scene.close() }
    }

    private fun settled(content: @Composable () -> Unit): BufferedImage {
        lateinit var image: BufferedImage
        scene(content) { frame -> repeat(40) { image = frame() } }
        return image
    }

    private fun BufferedImage.save(name: String) = apply {
        val file = File(out, "$name.png"); ImageIO.write(this, "png", file)
        println("PNG $name ${java.util.Base64.getEncoder().encodeToString(file.readBytes())}")
    }

    private fun BufferedImage.luma(x: Int, y: Int) = getRGB(x, y).let { .2126 * (it shr 16 and 255) + .7152 * (it shr 8 and 255) + .0722 * (it and 255) }

    /** How far the stripes still show along row [y]: the widest step between points half a stripe period apart, on the straight part of the
     *  control, right of where a bar's selector ends (160): that edge is a step of its own. Three periods and more. */
    private fun BufferedImage.stripes(y: Int): Double = (176..230).maxOf { kotlin.math.abs(luma(it, y) - luma(it + 8, y)) }

    @Test fun aControlInAGlassSheetBendsTheSheetAndNotThePageBehindIt() {
        val faults = ArrayList<String>()
        for (onPage in listOf(false, true)) for (dark in listOf(false, true)) {
            // The control covers rows 60 to 99.
            val rows = (60..66) + (93..99)
            val sheet = settled { Page(dark, onPage = onPage, control = Control.None) }.save("sheet-$onPage-$dark")
            val own = rows.maxOf { sheet.stripes(it) }
            for (control in Control.entries - Control.None) {
                val image = settled { Page(dark, onPage = onPage, control = control) }.save("$control-$onPage-$dark")
                val worst = rows.maxOf { image.stripes(it) }
                println("NESTED $control onPage=$onPage dark=$dark stripes %.1f, on the bare sheet %.1f".format(worst, own))
                if (worst > own + 4) faults += "$control, onPage=$onPage, dark=$dark: %.1f against %.1f".format(worst, own)
            }
        }
        assertTrue(faults.isEmpty(), "The page's stripes show in the rim of a control on a frosted sheet: $faults")
    }

    /** The sheet and its control arrive together: the control lies on the sheet from the first frame, and nothing moves after it. */
    @Test fun theSheetIsBehindItsControlOnTheFirstFrame() {
        for (onPage in listOf(false, true)) for (control in Control.entries - Control.None) {
            var sheet by mutableStateOf(false)
            scene({ Page(false, sheet, onPage, control) }) { frame ->
                repeat(5) { frame() }
                sheet = true
                val frames = List(4) { frame() }
                lateinit var last: BufferedImage
                repeat(40) { last = frame() }
                val worst = frames.map { f -> (60..99).maxOf { y -> (40..280).maxOf { x -> kotlin.math.abs(f.luma(x, y) - last.luma(x, y)) } } }
                println("NESTED first frames $control onPage=$onPage $worst")
                assertTrue(worst.all { it <= 2 }, "$control, onPage=$onPage: the first frames differ from the settled one by $worst")
            }
        }
    }
}
