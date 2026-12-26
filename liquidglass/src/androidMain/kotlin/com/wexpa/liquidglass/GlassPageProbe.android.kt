package com.wexpa.liquidglass

import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView

@Composable
internal actual fun glassTellsOfDraws(onDraw: () -> Unit): Boolean {
    val view = LocalView.current
    val latest = rememberUpdatedState(onDraw)
    DisposableEffect(view) {
        // After layout and before this frame is recorded: the render thread is done with the last frame by then.
        val beforeDraw = ViewTreeObserver.OnPreDrawListener { latest.value(); true }
        view.viewTreeObserver.addOnPreDrawListener(beforeDraw)
        onDispose { view.viewTreeObserver.takeIf { it.isAlive }?.removeOnPreDrawListener(beforeDraw) }
    }
    return true
}
