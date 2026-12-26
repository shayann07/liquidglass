package com.wexpa.liquidglass

import androidx.compose.runtime.Composable

// The desktop and web have no per-frame deadline to read without requesting frames, so the glass
// never adapts here and renders stay deterministic (#118, #250).
@Composable
internal actual fun GlassFrameTimes(enabled: Boolean, onDraw: () -> Unit, onFrame: (duration: Long, gpu: Long, age: Long) -> Unit) = Unit
