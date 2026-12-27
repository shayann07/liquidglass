package com.wexpa.liquidglass

import androidx.compose.runtime.Composable

// Neither the desktop nor the web tells of a draw without asking for frames.
@Composable
internal actual fun glassTellsOfDraws(onDraw: () -> (() -> Unit)?): Boolean = false

internal actual fun glassPageCopier(): GlassPageCopier = CpuPageCopier

/** Skiko draws a layer into a bitmap on the CPU: there is no call for the GPU's copy of it. */
private object CpuPageCopier : GlassBitmapCopier() {
    override val drawsGlass: Boolean get() = cpuCopiesGlass
}

/** True copies glass as well, which is what this is compared with; for tests. */
internal var cpuCopiesGlass = false
