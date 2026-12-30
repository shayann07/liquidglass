package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** How far the first start after an install has come. A graphics chip links the glass's programs then, which takes a weak phone seconds. */
internal enum class GlassFirstStart {
    /** The page is shown first, with the stand-in of a device without shaders where the glass will be. */
    Page,

    /** The glass that is on the screen, and nothing ahead of time. */
    Glass,

    /** Every other start: nothing is held back. */
    Done,
}

internal var glassFirstStart by mutableStateOf(GlassFirstStart.Done)

/** Whether a shader has drawn glass in this process. Read by nothing that draws. */
internal var glassHasDrawn = false

/** Called by every piece of glass before it looks at [glassDrawsWithShaders]. Android only; elsewhere it does nothing. */
@Composable
internal expect fun GlassAfterThePage()
