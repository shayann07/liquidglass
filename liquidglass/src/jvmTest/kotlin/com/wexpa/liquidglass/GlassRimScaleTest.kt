package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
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
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The lit rim of a dark round button at lower render scales, at which glass is drawn while it moves on slow devices. Its outermost
 * line is two layer pixels wide at every scale; the rim's light still stays within 10 % at a half and 19 % at a quarter (29 December).
 */
@OptIn(ExperimentalTestApi::class)
class GlassRimScaleTest {
    private fun button(scale: Float): BufferedImage {
        lateinit var image: BufferedImage
        runComposeUiTest(testTimeout = 5.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    LiquidGlassTheme(dark = true, renderScale = scale) {
                        Box(Modifier.size(100.dp).testTag("scene").background(Color.Black)) {
                            Box(Modifier.offset(19.dp, 19.dp).size(62.dp).glassEffect(Glass.TabBar, CircleShape))
                        }
                    }
                }
            }
            waitForIdle()
            image = onNodeWithTag("scene").captureToImage().toAwtImage()
        }
        val out = File("build/reports/atlas/lens-crop").apply { mkdirs() }
        ImageIO.write(image, "png", File(out, "rim-scale-$scale.png"))
        return image
    }

    /** Green over the glass's own level, row by row from the button's top edge inward, over the middle 11 columns. */
    private fun BufferedImage.rim(): List<Double> {
        val rows = (0 until 40).map { row -> (145..155).map { getRGB(it, 57 + row) shr 8 and 255 }.average() }
        return rows.take(12).map { it - rows.last() }
    }

    @Test fun aLowerScaleKeepsTheRimsLight() {
        val full = button(1f).rim()
        println("RIM 1.0 " + full.joinToString(" ") { "%.1f".format(it) })
        val wrong = listOf(.5f, .25f).mapNotNull { scale ->
            val low = button(scale).rim()
            println("RIM $scale " + low.joinToString(" ") { "%.1f".format(it) })
            "scale $scale: ${"%.0f".format(low.sum())} against ${"%.0f".format(full.sum())}".takeIf { abs(low.sum() - full.sum()) > .25 * full.sum() }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("; "))
    }
}
