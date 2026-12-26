package com.wexpa.liquidglass

import androidx.compose.runtime.Composable

// Neither the desktop nor the web tells of a draw without asking for frames.
@Composable
internal actual fun glassTellsOfDraws(onDraw: () -> (() -> Unit)?): Boolean = false

internal actual fun glassPageCopier(): GlassPageCopier = GlassBitmapCopier()
