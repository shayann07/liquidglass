package com.wexpa.liquidglass

import androidx.compose.runtime.Composable

// The desktop and web have no per-frame deadline to read without requesting frames, so the glass
// never adapts here and renders stay deterministic (#118, #250).
@Composable
internal actual fun GlassFrameMisses(enabled: Boolean, onFrame: (missed: Boolean, duration: Long, age: Long) -> Unit) = Unit
