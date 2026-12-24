package com.wexpa.liquidglass

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

@OptIn(LiquidGlassDiagnosticApi::class)
@Composable
internal actual fun GlassFrameMisses(enabled: Boolean, onFrame: (missed: Boolean, duration: Long, age: Long) -> Unit) {
    val window = LocalContext.current.findActivity()?.window
    val latest = rememberUpdatedState(onFrame)
    DisposableEffect(enabled, window) {
        // Below API 33 the glass is a stand-in with no resolution to lower. A window without a view cannot be observed.
        if (!enabled || window?.peekDecorView() == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@DisposableEffect onDispose { }
        val handler = Handler(Looper.getMainLooper())
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            // A frame that finishes after its own deadline is a frame the display shows late. When a frame
            // reports none (-1), twice the display's interval stands in for it.
            val reported = metrics.getMetric(FrameMetrics.DEADLINE)
            val deadline = if (reported > 0) reported
            else (2_000_000_000.0 / (window.decorView.display?.refreshRate ?: 60f)).toLong()
            if (total <= 0) return@OnFrameMetricsAvailableListener
            val scale = LiquidGlassDiagnostics.adaptiveDeadlineScale ?: 1f
            // Reports arrive when the main thread is free, on a slow device late and in bunches: date each frame by
            // its own finish (its intended vsync plus its duration), not by its arrival.
            val finished = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP) + total
            latest.value(total > deadline * scale, total, (System.nanoTime() - finished).coerceAtLeast(0L))
        }
        window.addOnFrameMetricsAvailableListener(listener, handler)
        onDispose { runCatching { window.removeOnFrameMetricsAvailableListener(listener) } }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
