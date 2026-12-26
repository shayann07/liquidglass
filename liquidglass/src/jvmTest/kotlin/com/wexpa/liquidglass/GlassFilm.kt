package com.wexpa.liquidglass

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import java.awt.image.BufferedImage

/** Frames of a scene, rendered one at a time as a window does. Only the frames a test looks at have their pixels computed. */
internal class GlassFilm(width: Int, height: Int, content: @Composable () -> Unit) : AutoCloseable {
    private var time = 0L
    private val drawn = DrawnFrames()
    private val scene = ImageComposeScene(width, height, Density(1f)) { Box(drawn.modifier) { content() } }

    private fun next(): Image { time += 16_666_667L; return scene.render(time) }

    /** The next frame's picture. Before a change whose first frame is judged, take one: the switch from [skip] draws the scene again by itself. */
    fun frame(): BufferedImage {
        drawn.on = true
        return Bitmap.makeFromImage(next()).asComposeImageBitmap().toAwtImage().checkedDrawn()
    }

    /** The next [frames] frames, composed, laid out and recorded, but not drawn. */
    fun skip(frames: Int) {
        drawn.on = false
        repeat(frames) { next().close() }
    }

    override fun close() = scene.close()
}
