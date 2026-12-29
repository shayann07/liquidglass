package com.wexpa.liquidglass

/** Whether this platform types on a software keyboard that can be on screen or away, as a phone does. */
internal expect val GlassHasSoftKeyboard: Boolean

/**
 * Called in the tap that will put a text field on the screen, which takes the focus a few frames later. Safari on an iPhone gives a field its caret and
 * keyboard only within a tap, or from another field that has them, so the page holds them until then. Nothing elsewhere.
 */
internal expect fun glassExpectTyping()
