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
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private fun BufferedImage.crop(): BufferedImage = getSubimage((cx - radius - 24).toInt(), (cy - radius - 24).toInt(),
        (2 * radius + 48).toInt(), (2 * radius + 48).toInt())

    @Composable private fun Scene(scale: Float, icon: Boolean = false, bar: Boolean = true) = CompositionLocalProvider(LocalDensity provides Density(px)) {
        LiquidGlassTheme(dark = false, renderScale = scale) {
            Box(Modifier.size(310.dp, 102.dp).background(page).testTag("scene")) {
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

    private fun render(scale: Float, name: String, icon: Boolean = false, bar: Boolean = true, hold: Boolean = false): BufferedImage {
        lateinit var image: BufferedImage
        runComposeUiTest(testTimeout = 20.minutes) {
            setContent { Scene(scale, icon, bar) }
            waitForIdle()
            if (hold) {
                onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true).performTouchInput {
                    // The first tab, two thirds of the bar away from the button.
                    down(Offset(width / 6f, height / 2f)); advanceEventTime(800); moveTo(Offset(width / 6f, height / 2f))
                }
                waitForIdle()
            }
            image = onNodeWithTag("scene").captureToImage().toAwtImage()
        }
        image.crop().save(name)
        return image
    }

    /** Darkening of the page (green, the channel the contour moves most) [r] px outside the button's outline, over [from]..[to] degrees. */
    private fun BufferedImage.darkening(r: Int, from: Int, to: Int): Double = (from..to step 2).map { a ->
        val t = Math.toRadians(a.toDouble())
        val x = (cx + (radius + r + .5) * cos(t)).toInt(); val y = (cy + (radius + r + .5) * sin(t)).toInt()
        (93 - rgb(x, y)[1]).toDouble()
    }.average()

    private fun BufferedImage.report(name: String) = println("LOWERED $name side " +
        (0..12).joinToString(" ") { "%.1f".format(darkening(it, -40, 40)) } + " | top " +
        (0..12).joinToString(" ") { "%.1f".format(darkening(it, -100, -80)) })

    @Test fun aLoweredScaleKeepsTheRimsWidth() {
        val scales = listOf(1f, .75f, .5625f, .42f, .32f, .25f)
        val images = scales.map { render(it, "alone-$it", bar = false) }
        images.forEachIndexed { i, image -> image.report("alone ${scales[i]}") }
        val full = (0..12).sumOf { images[0].darkening(it, -40, 40) }
        for (i in 1 until scales.size) {
            val sum = (0..12).sumOf { images[i].darkening(it, -40, 40) }
            println("LOWERED sum ${scales[i]} %.1f full %.1f".format(sum, full))
        }
    }

    @Test fun aLoweredScaleDrawsNoSecondLine() {
        for (scale in listOf(1f, .75f, .5625f, .42f, .32f, .25f)) {
            val alone = render(scale, "alone-b-$scale", bar = false)
            val beside = render(scale, "beside-$scale")
            alone.report("alone $scale"); beside.report("beside $scale")
            println("LOWERED worst beside-alone $scale ${worst(alone, beside)}")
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

    @Test fun aHeldLensElsewhereLeavesTheButtonAlone() {
        for (scale in listOf(1f, .42f)) {
            val rest = render(scale, "icon-rest-$scale", icon = true)
            val held = render(scale, "icon-held-$scale", icon = true, hold = true)
            println("LOWERED worst held-rest $scale ${worst(rest, held)}")
        }
    }
}
