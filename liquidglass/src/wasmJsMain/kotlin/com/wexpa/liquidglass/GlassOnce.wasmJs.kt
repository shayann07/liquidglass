package com.wexpa.liquidglass

internal actual val skikoKeepsRecordings: Boolean = true

private val frameStart by lazy { GlassFrameStart() }

internal actual fun glassFrameStart(): org.jetbrains.skia.Drawable = frameStart

internal actual val glassKeepsPieces: Boolean = true
