package com.wexpa.liquidglass

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation

/**
 * Compose 1.13 draws only once a window or a scene has registered its graphics. A test that draws without either
 * calls this first, from its class's `init`; calling it again changes nothing.
 */
@OptIn(InternalComposeUiApi::class)
internal fun startTestGraphics() = registerSkikoComposeImplementation()
