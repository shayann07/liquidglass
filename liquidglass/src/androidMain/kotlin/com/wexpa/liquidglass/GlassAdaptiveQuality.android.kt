package com.wexpa.liquidglass

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.ViewTreeObserver
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

@OptIn(LiquidGlassDiagnosticApi::class)
@Composable
internal actual fun GlassFrameTimes(enabled: Boolean, onDraw: () -> Unit, onFrame: (duration: Long, gpu: Long, age: Long) -> Unit) {
    val window = LocalContext.current.findActivity()?.window
    val latest = rememberUpdatedState(onFrame)
    val latestDraw = rememberUpdatedState(onDraw)
    DisposableEffect(enabled, window) {
        // Below API 33 the glass is a stand-in with no resolution to lower. A window without a view cannot be observed.
        val decor = window?.peekDecorView()
        if (!enabled || window == null || decor == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@DisposableEffect onDispose { }
        val handler = Handler(Looper.getMainLooper())
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (total <= 0) return@OnFrameMetricsAvailableListener
            val scale = LiquidGlassDiagnostics.adaptiveDeadlineScale ?: 1f
            // -1 where the driver reports none.
            val gpu = metrics.getMetric(FrameMetrics.GPU_DURATION).coerceAtLeast(0L)
            // Reports arrive when the main thread is free, on a slow device late and in bunches: date each frame by
            // its own finish (its intended vsync plus its duration), not by its arrival.
            val finished = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP) + total
            latest.value(total, (gpu / scale).toLong(), (System.nanoTime() - finished).coerceAtLeast(0L))
        }
        // Compose applies what this writes before it draws the same frame.
        val beforeDraw = ViewTreeObserver.OnPreDrawListener { latestDraw.value(); true }
        window.addOnFrameMetricsAvailableListener(listener, handler)
        decor.viewTreeObserver.addOnPreDrawListener(beforeDraw)
        onDispose {
            runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
            decor.viewTreeObserver.takeIf { it.isAlive }?.removeOnPreDrawListener(beforeDraw)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
