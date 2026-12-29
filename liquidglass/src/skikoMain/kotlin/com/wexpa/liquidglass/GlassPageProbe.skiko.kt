package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

// Neither the desktop nor the web tells of a draw without asking for frames.
@Composable
internal actual fun glassTellsOfDraws(onDraw: () -> (() -> Unit)?): Boolean = false

internal actual fun glassPageCopier(): GlassPageCopier = CpuPageCopier

/**
 * Skiko draws a layer into a bitmap on the CPU: there is no call for the GPU's copy of it.
 *
 * Not [GraphicsLayer.toImageBitmap]: nothing holds the canvas that makes once its native draw has begun (Skiko's `RenderNode.drawInto`),
 * so a garbage collection at that moment frees it and the whole process dies in Skia. Here the canvas is used again after the draw:
 * [CanvasDrawScope] restores it.
 */
private object CpuPageCopier : GlassPageCopier {
    override val drawsGlass: Boolean get() = cpuCopiesGlass

    override suspend fun copy(layer: GraphicsLayer, size: IntSize, into: IntArray, work: CoroutineDispatcher) {
        val image = ImageBitmap(size.width, size.height)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(size.width.toFloat(), size.height.toFloat())) { drawLayer(layer) }
        withContext(work) { image.toPixelMap(buffer = into) }
    }
}

/** True copies glass as well, which is what this is compared with; for tests. */
internal var cpuCopiesGlass = false
