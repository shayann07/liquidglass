package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toRect
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The light tab bar and its search button at the render scales [LocalGlassAdaptiveQuality] steps through. Seen on a Pixel 7
 * (26 December): after a few holds the resting button had a wide soft rim and a broken second line outside it, and
 * during a hold a second rim and a pinched icon. The scene is the phone's: 2.625 px a dp, a 62 dp bar, an 8 dp gap.
 */
@OptIn(ExperimentalTestApi::class)
class GlassLoweredScaleTest {
    private val out = File("build/reports/atlas/lowered-scale").apply { mkdirs() }
    private val px = 2.625f
    private val page = Color(0xFFD45DA6)
    private val barWidth = 200
    // The button's centre and radius, px.
    private val cx = (16 + barWidth + 8 + 31) * px
    private val cy = (20 + 31) * px
    private val radius = 31 * px

    private fun BufferedImage.save(name: String) = apply {
        val file = File(out, "$name.png"); ImageIO.write(this, "png", file)
        println("PNG $name ${java.util.Base64.getEncoder().encodeToString(file.readBytes())}")
    }

    private fun BufferedImage.rgb(x: Int, y: Int) = getRGB(x, y).let { intArrayOf(it shr 16 and 255, it shr 8 and 255, it and 255) }

    /** The button with 24 px round it, all that is looked at here, and so all that is drawn. */
    private val looked = IntRect(IntOffset((cx - radius - 24).toInt(), (cy - radius - 24).toInt()),
        IntSize((2 * radius + 48).toInt(), (2 * radius + 48).toInt()))

    private fun BufferedImage.crop(): BufferedImage = getSubimage(looked.left, looked.top, looked.width, looked.height)

    @Composable private fun Scene(scale: Float, icon: Boolean = false, bar: Boolean = true, drawn: DrawnFrames) = CompositionLocalProvider(LocalDensity provides Density(px)) {
        Box(drawn.modifier) {
            LiquidGlassTheme(dark = false, renderScale = scale) {
                Box(Modifier.size(310.dp, 102.dp).testTag("scene").background(page)) {
                    Row(Modifier.offset(16.dp, 20.dp), Arrangement.spacedBy(8.dp)) {
                        val link = rememberGlassAccessoryLink()
                        if (bar) GlassTabBar(3, 1, {}, Modifier.width(barWidth.dp), style = GlassTabBarStyle.Calm(false).copy(height = 62.dp),
                            trailingAccessory = GlassTabBarAccessory(62.dp, gap = 8.dp, yieldsToLens = true, lensFusion = 12.dp, link = link)) { _, _ -> }
                        else Box(Modifier.size(barWidth.dp, 62.dp))
                        Box(Modifier.size(62.dp).glassEffect(Glass.TabBar.interactive(), CircleShape, link = if (bar) link else null), Alignment.Center) {
                            if (icon) Box(Modifier.size(20.dp, 3.dp).background(Color.Black))
                        }
                    }
                }
            }
        }
    }

    private fun render(scale: Float, name: String, icon: Boolean = false, bar: Boolean = true, hold: Int? = null): BufferedImage {
        lateinit var image: BufferedImage
        runComposeUiTest(testTimeout = 20.minutes) {
            // The frames on the way to the picture are recorded only: drawing them took minutes, and the last one alone is looked at.
            val drawn = DrawnFrames()
            setContent { Scene(scale, icon, bar, drawn) }
            waitForIdle()
            if (hold != null) {
                onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true).performTouchInput {
                    val tab = Offset(width * (2 * hold + 1) / 6f, height / 2f)
                    down(tab); advanceEventTime(800); moveTo(tab)
                }
                waitForIdle()
            }
            drawn.part = looked.toRect()
            drawn.on = true
            image = onNodeWithTag("scene").captureToImage().toAwtImage()
        }
        image.crop().checkedDrawn().save(name)
        return image
    }

    /** The button without the bar: rendered once for both tests that need it, at some 60 s each. */
    private fun alone(scale: Float) = Alone.getOrPut(scale) { render(scale, "alone-$scale", bar = false) }

    /** Darkening of the page (green, the channel the contour moves most) [r] px outside the button's outline, over [from]..[to] degrees. */
    private fun BufferedImage.darkening(r: Int, from: Int, to: Int, centre: Float = cx, middle: Float = cy): Double = (from..to step 2).map { a ->
        val t = Math.toRadians(a.toDouble())
        val x = (centre + (radius + r + .5) * cos(t)).toInt(); val y = (middle + (radius + r + .5) * sin(t)).toInt()
        (93 - rgb(x, y)[1]).toDouble()
    }.average()

    private fun BufferedImage.report(name: String) = println("LOWERED $name side " +
        (0..12).joinToString(" ") { "%.1f".format(darkening(it, -40, 40)) } + " | top " +
        (0..12).joinToString(" ") { "%.1f".format(darkening(it, -100, -80)) })

    /**
     * This picture at [scale]: averaged into layer pixels and stretched back linearly, the first layer pixel starting [phase]
     * of itself before the picture does. No renderer can show more of the full-scale picture at that scale.
     */
    private fun BufferedImage.shrunkAndStretched(scale: Float, phase: Double): BufferedImage {
        // Per screen pixel: the screen pixels it is made of and their weights, the same for both axes of a square picture.
        val layer = List((width * scale).toInt() + 3) { i ->
            val from = (i - phase) / scale; val to = from + 1.0 / scale
            (maxOf(0, floor(from).toInt())..minOf(width - 1, ceil(to).toInt())).map { it to (minOf(to, it + 1.0) - maxOf(from, it.toDouble())) }
                .filter { it.second > 0 }.let { part -> val sum = part.sumOf { it.second }; part.map { it.first to it.second / sum } }
        }
        val taps = List(width) { x ->
            val at = (x + .5) * scale + phase - .5; val i = floor(at).toInt(); val f = at - i
            layer[maxOf(i, 0)].map { it.first to it.second * (1 - f) } + layer[i + 1].map { it.first to it.second * f }
        }
        val rows = Array(height) { y -> Array(width) { x -> DoubleArray(3) { c -> taps[x].sumOf { (sx, w) -> rgb(sx, y)[c] * w } } } }
        val result = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until height) for (x in 0 until width) {
            val p = IntArray(3) { c -> taps[y].sumOf { (sy, w) -> rows[sy][x][c] * w }.roundToInt().coerceIn(0, 255) }
            result.setRGB(x, y, (p[0] shl 16) or (p[1] shl 8) or p[2])
        }
        return result
    }

    /**
     * At a lowered scale the dark line round the glass gets fainter: the bright rim just inside it runs into it when the layer
     * is stretched to the screen. It must be the line the full-scale picture has when it is shrunk to that scale and stretched
     * back, not a wider or darker one. The tolerance, 15 % of the full-scale line, is authored; where the layer's pixels lie on
     * the picture is not known here, so the nearest of four positions counts.
     */
    @Test fun aLoweredScaleKeepsTheRimsWidth() {
        val scales = listOf(1f, .75f, .5625f, .42f, .32f, .25f)
        val images = scales.map { alone(it) }
        images.forEachIndexed { i, image -> image.report("alone ${scales[i]}") }
        fun BufferedImage.line(centre: Float = cx, middle: Float = cy) = (0..12).sumOf { darkening(it, -40, 40, centre, middle) }
        val full = images[0].line()
        val crop = images[0].crop()
        val faults = ArrayList<String>()
        for (i in 1 until scales.size) {
            val sum = images[i].line()
            val stretched = listOf(0.0, .25, .5, .75).map {
                crop.shrunkAndStretched(scales[i], it).line(cx - (cx - radius - 24).toInt(), cy - (cy - radius - 24).toInt())
            }
            val off = stretched.minOf { abs(sum - it) }
            val text = "scale ${scales[i]}: %.1f, the shrunk full-scale picture %s, off by %.1f of %.1f allowed"
                .format(sum, stretched.joinToString(" ") { "%.1f".format(it) }, off, full * .15)
            println("LOWERED sum $text")
            if (off > full * .15) faults += text
        }
        assertTrue(faults.isEmpty(), "The dark line round the glass, at full scale $full: $faults")
    }

    @Test fun aLoweredScaleDrawsNoSecondLine() {
        for (scale in listOf(1f, .75f, .5625f, .42f, .32f, .25f)) {
            val alone = alone(scale)
            val beside = render(scale, "beside-$scale")
            beside.report("beside $scale")
            val worst = worst(alone, beside)
            println("LOWERED worst beside-alone $scale $worst")
            assertTrue(worst.first <= 2, "The bar draws over the button beside it at scale $scale: $worst")
        }
    }

    /** Largest channel difference on the button's far side and over its top and bottom, where the bar has no business. */
    private fun worst(a: BufferedImage, b: BufferedImage): Triple<Int, Int, Int> {
        var worst = Triple(0, 0, 0)
        for (y in (cy - radius - 14).toInt()..(cy + radius + 14).toInt()) for (x in (cx - 0.3f * radius).toInt()..(cx + radius + 14).toInt()) {
            val p = a.rgb(x, y); val q = b.rgb(x, y)
            val d = (0..2).maxOf { abs(p[it] - q[it]) }
            if (d > worst.first) worst = Triple(d, x - cx.toInt(), y - cy.toInt())
        }
        return worst
    }

    /** The held lens is drawn above the button. On the first tab it is two thirds of the bar away from it, on the last beside it. */
    @Test fun aHeldLensLeavesTheButtonAlone() {
        for (scale in listOf(1f, .42f)) {
            val rest = render(scale, "icon-rest-$scale", icon = true)
            for (tab in listOf(0, 2)) {
                val held = render(scale, "icon-held$tab-$scale", icon = true, hold = tab)
                val worst = worst(rest, held)
                println("LOWERED worst held$tab-rest $scale $worst")
                assertTrue(worst.first <= 8, "Holding tab $tab changes the button at scale $scale: $worst")
            }
        }
    }

    private companion object { val Alone = HashMap<Float, BufferedImage>() }
}
