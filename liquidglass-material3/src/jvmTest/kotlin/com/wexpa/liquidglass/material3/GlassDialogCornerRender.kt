package com.wexpa.liquidglass.material3

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

/**
 * The pictures in `review/atlas/dialog-corner-seam-2026-12-26`: the default dialog, light, 312 dp wide at 3 px per dp, over a
 * cover that begins just below its top edge, as on the Pixel 7, and over dark lines. Opt-in: `-Pliquidglass.evidence=<dir>`,
 * or `=print` to write them to the test's output as base64, for a machine whose files do not come back.
 */
@OptIn(ExperimentalTestApi::class)
class GlassDialogCornerRender {
    private val target = System.getProperty("liquidglass.evidence")

    private fun shoot(name: String, page: DrawScope.() -> Unit) {
        val to = target ?: return
        runDesktopComposeUiTest(1080, 840, testTimeout = 6.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    MaterialTheme(colorScheme = lightColorScheme()) {
                        Scaffold(Modifier.size(360.dp, 280.dp)) { _ ->
                            Box(Modifier.fillMaxSize()) {
                                Canvas(Modifier.fillMaxSize(), page)
                                AlertDialog(onDismissRequest = {}, confirmButton = { TextButton(onClick = {}) { Text("Play next") } },
                                    dismissButton = { TextButton(onClick = {}) { Text("Cancel") } }, title = { Text("Play Glasshouse next?") },
                                    text = { Text("The glass behind this dialog refracts the app, drawn in the same window.") })
                            }
                        }
                    }
                }
            }
            waitForIdle()
            val image = onRoot().captureToImage().toAwtImage()
            if (to == "print") {
                val bytes = ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
                println("PNG $name ${Base64.getEncoder().encodeToString(bytes)}")
            } else ImageIO.write(image, "png", File(File(to).apply { mkdirs() }, "$name.png"))
        }
    }

    @Test fun overACover() = shoot("cover") {
        drawRect(Color(0xFFB8AED2))
        val top = 60.dp.toPx()
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF2D0F50), Color(0xFFA02850), Color(0xFFE66A5A)), startY = top, endY = top + 160.dp.toPx()),
            Offset(16.dp.toPx(), top), Size(size.width - 32.dp.toPx(), 190.dp.toPx()), CornerRadius(22.dp.toPx()))
        drawCircle(Color(0xFFF6D98A), 60.dp.toPx(), Offset(size.width / 2, top + 100.dp.toPx()))
    }

    @Test fun overLines() = shoot("lines") {
        drawRect(Color.White)
        var y = 6.dp.toPx()
        while (y < size.height) { drawRect(Color.Black, Offset(0f, y), Size(size.width, 4.dp.toPx())); y += 14.dp.toPx() }
    }
}
