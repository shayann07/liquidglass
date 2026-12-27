package com.wexpa.liquidglass.material3

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.wexpa.liquidglass.GlassForeground
import com.wexpa.liquidglass.LocalGlassAdaptiveForeground

/**
 * [content] in [color], or in a readable version of it for the glass under it while [LocalGlassAdaptiveForeground] is on:
 * 3:1 for an [icon], 4.5:1 for text. Off, it is only the content colour, with nothing added to the layout.
 */
@Composable
internal fun InkOnGlass(color: Color, icon: Boolean = false, content: @Composable () -> Unit) {
    if (!LocalGlassAdaptiveForeground.current) CompositionLocalProvider(LocalContentColor provides color, content = content)
    else GlassForeground(icon = icon) { readable -> ReadableInk(color, readable, content) }
}

/** The same for a slot that may be left out. */
internal fun inkOnGlass(icon: Boolean = false, slot: (@Composable () -> Unit)?): (@Composable () -> Unit)? =
    if (slot == null) null else { { InkOnGlass(icon, slot) } }

/**
 * The same for a slot whose [content] is laid out by the row or column around it, with its weights and alignments: the glass is
 * found by an empty element beside the content. Not for a row or column that spaces its children apart.
 */
@Composable
internal fun InkInPlace(color: Color = LocalContentColor.current, icon: Boolean = false, content: @Composable () -> Unit) {
    if (!LocalGlassAdaptiveForeground.current) return CompositionLocalProvider(LocalContentColor provides color, content = content)
    var found by remember { mutableStateOf<((Color) -> Color)?>(null) }
    GlassForeground(icon = icon) { readable -> SideEffect { found = readable } }
    ReadableInk(color, found ?: { it }, content)
}

/** A colour as it was given and as it is shown. */
private class Ink(val given: Color, val shown: Color)
private val LocalInk = compositionLocalOf<Ink?> { null }

/**
 * The only part composed again while the colour changes, with whatever uses it. A button in a snackbar or an icon in a bar can
 * be handed a colour made readable already: it starts again from the one that was given, so that nothing is corrected twice.
 */
@Composable
private fun ReadableInk(color: Color, readable: (Color) -> Color, content: @Composable () -> Unit) {
    val given = LocalInk.current?.takeIf { it.shown == color }?.given ?: color
    // The glass changes more often than what is shown on it does.
    val shown by remember(given, readable) { derivedStateOf { readable(given) } }
    CompositionLocalProvider(LocalContentColor provides shown, LocalInk provides Ink(given, shown), content = content)
}

/** The same for a slot of one of Material's own components, which gives it its colour. */
@Composable
internal fun InkOnGlass(icon: Boolean = false, content: @Composable () -> Unit) {
    if (LocalGlassAdaptiveForeground.current) InkOnGlass(LocalContentColor.current, icon, content) else content()
}
