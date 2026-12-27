package com.wexpa.liquidglass

import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.HardwareBufferRenderer
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.os.Build
import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

@Composable
internal actual fun glassTellsOfDraws(onDraw: () -> (() -> Unit)?): Boolean {
    val view = LocalView.current
    val latest = rememberUpdatedState(onDraw)
    DisposableEffect(view) {
        val beforeDraw = DrawWatch(view) { latest.value() }
        view.addOnAttachStateChangeListener(beforeDraw)
        beforeDraw.listen()
        onDispose {
            view.removeOnAttachStateChangeListener(beforeDraw)
            beforeDraw.stop()
        }
    }
    return true
}

/**
 * Listens to the window [view] is in, for as long as it is in it. A ComposeView that leaves a window detaches this view before it
 * disposes its composition, and by then [View.getViewTreeObserver] is another, empty one: the window's own is kept from the start, and let go
 * of while this view still knows it.
 */
private class DrawWatch(private val view: View, private val onDraw: () -> (() -> Unit)?) : ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
    private var window: ViewTreeObserver? = null

    fun listen() {
        if (window != null || !view.isAttachedToWindow) return
        window = view.viewTreeObserver.also { it.addOnPreDrawListener(this) }
    }

    fun stop() {
        window?.takeIf { it.isAlive }?.removeOnPreDrawListener(this)
        window = null
    }

    override fun onPreDraw(): Boolean {
        val from = window ?: return true
        val after = onDraw()
        // API 29; the page is not read below 33. It is called on the main thread, before anything else waiting there.
        if (after != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) from.registerFrameCommitCallback { if (window === from) after() }
        return true
    }

    override fun onViewAttachedToWindow(v: View) = listen()
    override fun onViewDetachedFromWindow(v: View) = stop()
}

internal actual fun glassPageCopier(): GlassPageCopier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) GlassHardwareCopier() else GlassRestCopier()

/**
 * Android 13: reading a layer back makes a renderer of its own each time and holds the main thread until it has drawn, 5 to 20 ms on a
 * Pixel 7 (27 December). That is made only when nothing moves.
 */
private class GlassRestCopier : GlassBitmapCopier() {
    override val whileDrawing: Boolean get() = false
}

/** Android 14: one renderer for all copies, and the main thread waits only until the render thread has taken the layer over. */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
private class GlassHardwareCopier : GlassPageCopier {
    private val node = RenderNode("liquidglass-page")
    private var buffer: HardwareBuffer? = null
    private var renderer: HardwareBufferRenderer? = null

    override suspend fun copy(layer: GraphicsLayer, size: IntSize, into: IntArray, work: CoroutineDispatcher) {
        if (buffer?.width != size.width || buffer?.height != size.height) {
            close()
            val made = HardwareBuffer.create(size.width, size.height, HardwareBuffer.RGBA_8888, 1,
                HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE)
            buffer = made
            renderer = HardwareBufferRenderer(made).also { it.setContentRoot(node) }
            node.setPosition(0, 0, size.width, size.height)
        }
        val target = buffer!!
        val canvas = node.beginRecording(size.width, size.height)
        try {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(canvas), Size(size.width.toFloat(), size.height.toFloat())) { drawLayer(layer) }
        } finally {
            node.endRecording()
        }
        val result = suspendCancellableCoroutine { waiting ->
            renderer!!.obtainRenderRequest().draw(Runnable::run) { waiting.resume(it) { _, unread, _ -> unread.fence.close() } }
        }
        withContext(work) {
            val done = result.fence
            done.awaitForever()
            done.close()
            check(result.status == HardwareBufferRenderer.RenderResult.SUCCESS) { "The page could not be read: ${result.status}" }
            val image = checkNotNull(Bitmap.wrapHardwareBuffer(target, ColorSpace.get(ColorSpace.Named.SRGB)))
            val pixels = image.copy(Bitmap.Config.ARGB_8888, false)
            pixels.getPixels(into, 0, size.width, 0, 0, size.width, size.height)
            pixels.recycle()
            image.recycle()
        }
    }

    override fun close() {
        renderer?.close(); renderer = null
        buffer?.close(); buffer = null
    }
}
