package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/** Test hook: what the platform's settings read as; the desktop itself never provides one. */
internal val LocalGlassSystemAccessibility = compositionLocalOf { GlassSystemAccessibility() }

/** The desktop JVM has no portable accessibility setting to read; pass the values explicitly. */
@Composable
internal actual fun rememberGlassSystemAccessibility(): GlassSystemAccessibility = LocalGlassSystemAccessibility.current
