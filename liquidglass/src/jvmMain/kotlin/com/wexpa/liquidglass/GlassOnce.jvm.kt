package com.wexpa.liquidglass

internal actual val skikoKeepsRecordings: Boolean = false

private val frameStart = ThreadLocal.withInitial { GlassFrameStart() }

internal actual fun glassFrameStart(): org.jetbrains.skia.Drawable = frameStart.get()

internal actual val glassKeepsPieces: Boolean = false
