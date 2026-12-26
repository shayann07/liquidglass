package com.wexpa.liquidglass.material3

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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

/** The only part composed again while the colour changes, with whatever uses it. */
@Composable
private fun ReadableInk(color: Color, readable: (Color) -> Color, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalContentColor provides readable(color), content = content)

/** The same for a slot of one of Material's own components, which gives it its colour. */
@Composable
internal fun InkOnGlass(icon: Boolean = false, content: @Composable () -> Unit) {
    if (LocalGlassAdaptiveForeground.current) InkOnGlass(LocalContentColor.current, icon, content) else content()
}
