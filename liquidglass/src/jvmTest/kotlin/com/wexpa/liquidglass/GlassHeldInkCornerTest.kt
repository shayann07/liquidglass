package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

/**
 * The ink in the dark `Calm()` lens is green along the rim at its upper right and lower left, as iOS's is: against green its blue
 * is .57, .68 and .58 of the ink's own at 3, 5 and 8 px inside the rim and .96 at 16 (LOLL8185 25.4-27.0 s). The other two corners
 * keep it. The bar's own pointer path and material; white ink over the whole bar, so that every corner has some.
 */
@OptIn(ExperimentalTestApi::class)
class GlassHeldInkCornerTest {
    /** Blue over green along a ray into each corner of the held middle lens, averaged over 3-8 px and 16-24 px inside its rim. */
    private fun corners(dark: Boolean): Map<String, Pair<Float, Float>> {
        val read = LinkedHashMap<String, Pair<Float, Float>>()
        runComposeUiTest(testTimeout = 6.minutes) {
            val drawn = DrawnFrames() // the held lens alone: the frames on the way to it are recorded only
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    val state = rememberLiquidGlassState(Color.Black)
                    Box(Modifier.size(350.dp, 100.dp).testTag("ink-corner").then(drawn.modifier)) {
                        Box(Modifier.fillMaxSize().liquidGlassSource(state).background(Color.Black))
                        GlassTabBar(state, 3, 1, {}, Modifier.align(Alignment.Center).width(278.dp),
                            style = GlassTabBarStyle.Calm(dark)) { _, _ ->
                            Box(Modifier.requiredSize(90.dp, 60.dp).background(Color.White))
                        }
                    }
                }
            }
            onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
                .performTouchInput { down(Offset(417f, 93f)); advanceEventTime(500); moveTo(Offset(417f, 93f)) }
            waitForIdle()
            drawn.on = true
            val image: BufferedImage = onNodeWithTag("ink-corner").captureToImage().toAwtImage()
            val name = if (dark) "dark" else "light"
            ImageIO.write(image, "png", File("build/held-colour").apply { mkdirs() }.resolve("ink-$name.png"))
            // The lens is a capsule 220 px tall round the bar's middle, near enough at 40 degrees up its caps. The bar's middle is the
            // picture's, not the box's: the test window cuts the 1050 px box to 1024. Its ends are the first dark pixel each way on the middle row.
            val centre = image.width / 2
            fun end(step: Int) = generateSequence(centre) { it + step }.first { (image.getRGB(it, 150) shr 8 and 255) < 190 }
            val left = end(-1); val right = end(1)
            assertTrue(right - left in 310..360 && kotlin.math.abs(left + right - 2 * centre) <= 4, "$name: no held lens, ends $left $right")
            val radius = 110f; val spine = (right - left) / 2f + 1f - radius
            for ((corner, sx, sy) in listOf(Triple("upper left", -1, -1), Triple("upper right", 1, -1),
                Triple("lower left", -1, 1), Triple("lower right", 1, 1))) {
                fun share(depths: IntRange): Float {
                    var green = 0; var blue = 0
                    for (d in depths) for (degrees in 25..45 step 2) {
                        val a = Math.toRadians(degrees.toDouble())
                        val x = centre + sx * (spine + (radius - d) * cos(a)); val y = 150 + sy * (radius - d) * sin(a)
                        val c = image.getRGB(Math.round(x).toInt(), Math.round(y).toInt())
                        green += c shr 8 and 255; blue += c and 255
                    }
                    return blue / green.coerceAtLeast(1).toFloat()
                }
                println("INK_CORNER $name $corner " + (0..28 step 2).joinToString(" ") { "$it:%.2f".format(share(it..it)) })
                read[corner] = share(3..8) to share(18..24)
                // The blue only comes back going inward: a line of whole ink across the green is a depth where the shader missed it.
                for (degrees in 25..55) {
                    val a = Math.toRadians(degrees.toDouble())
                    val ray = (3..20).map { d ->
                        val c = image.getRGB(Math.round(centre + sx * (spine + (radius - d) * cos(a))).toInt(),
                            Math.round(150 + sy * (radius - d) * sin(a)).toInt())
                        (c and 255) / (c shr 8 and 255).coerceAtLeast(1).toFloat()
                    }
                    for (i in 0 until ray.lastIndex) assertTrue(ray[i] - ray.drop(i + 1).min() < .1f,
                        "$name $corner: a line across the ink ${i + 3} px in, $degrees degrees up")
                }
            }
        }
        println("INK_CORNER ${if (dark) "dark" else "light"} $read")
        return read
    }

    @Test fun theDarkLensInkLosesItsBlueAtTwoCorners() {
        val read = corners(dark = true)
        for (corner in listOf("upper right", "lower left")) {
            val (rim, inside) = read.getValue(corner)
            assertTrue(rim in .5f..0.75f, "$corner: blue $rim of green along the rim (iOS .57-.68)")
            assertTrue(inside > .9f, "$corner: blue $inside of green 18-24 px inside (iOS .96 at 16)")
        }
        for (corner in listOf("upper left", "lower right"))
            assertTrue(read.getValue(corner).first > .9f, "$corner: blue ${read.getValue(corner).first} of green, iOS keeps it")
    }

    @Test fun theLightLensKeepsItsInk() {
        for ((corner, share) in corners(dark = false)) assertTrue(share.first > .9f, "$corner: blue ${share.first} of green")
        assertEquals(0f, GlassTabBarStyle.Calm(dark = false).lens.darkLensShare())
        assertEquals(0f, GlassTabBarStyle.V3().lens.darkLensShare())
        assertEquals(0f, GlassTabBarStyle.CalmRecordedSpace().lens.darkLensShare())
        assertEquals(1f, GlassTabBarStyle.Calm().lens.darkLensShare(), .001f)
    }
}
