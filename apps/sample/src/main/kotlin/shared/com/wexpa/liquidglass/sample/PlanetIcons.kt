package com.wexpa.liquidglass.sample

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The planets app's icons, since the core Material set has no globe or moon. Sizes and lines as on iOS 27.4 (measured, Clock on an iPhone 13): a line of 2.1 dp in a
 * round button and 1.7 in a search field, and in a tab bar shapes of 22 to 26 dp, filled where they are not a net of lines.
 */
internal object PlanetIcons {
    private const val FindPath = "M4 10.5 A6.5 6.5 0 1 1 17 10.5 A6.5 6.5 0 1 1 4 10.5 Z M15.3 15.3 L20.5 20.5"
    private const val Heart = "M12 20 C5.5 15.6 3 12.3 3 8.9 C3 6.2 5.1 4.2 7.6 4.2 C9.4 4.2 11 5.1 12 6.7 " +
        "C13 5.1 14.6 4.2 16.4 4.2 C18.9 4.2 21 6.2 21 8.9 C21 12.3 18.5 15.6 12 20 Z"

    val Globe = tabIcon("Globe", "M3 12 A9 9 0 1 1 21 12 A9 9 0 1 1 3 12 Z M8 12 A4 9 0 1 1 16 12 A4 9 0 1 1 8 12 Z M3.6 9 H20.4 M3.6 15 H20.4")
    val Moon = tabIcon("Moon", "M20.5 14.2 A8.7 8.7 0 1 1 9.8 3.5 A7 7 0 0 0 20.5 14.2 Z", filled = true)
    val Star = tabIcon("Star", "M12 3.2 L14.7 8.8 L20.8 9.6 L16.4 13.9 L17.5 20 L12 17.1 L6.5 20 L7.6 13.9 L3.2 9.6 L9.3 8.8 Z", filled = true)
    val Unsaved = icon("Unsaved", Heart)
    val Saved = icon("Saved", Heart, filled = true)
    /** The search field's. */
    val Find = icon("Find", FindPath, line = 1.7f)
    val Search = icon("Search", FindPath)
    val Close = icon("Close", "M6 6 L18 18 M18 6 L6 18")
    val Forward = icon("Forward", "M9.5 5.5 L16 12 L9.5 18.5", mirrored = true, line = 1.6f)
    val Settings = icon("Settings", "M4 8 H11 M17 8 H20 M11 8 A3 3 0 1 1 17 8 A3 3 0 1 1 11 8 Z M4 16 H7 M13 16 H20 M7 16 A3 3 0 1 1 13 16 A3 3 0 1 1 7 16 Z")

    private fun icon(name: String, path: String, filled: Boolean = false, mirrored: Boolean = false, line: Float = 2.1f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirrored).addPath(
            addPathNodes(path), fill = if (filled) SolidColor(Color.Black) else null, stroke = SolidColor(Color.Black),
            strokeLineWidth = line, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        ).build()

    /** Drawn a fifth larger than its path. A tab bar shows an icon on the bar and in its lens at once, so it is the same selected or not. */
    private fun tabIcon(name: String, path: String, filled: Boolean = false): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 20f, 20f).addGroup(translationX = -2f, translationY = -2f).addPath(
            addPathNodes(path), fill = if (filled) SolidColor(Color.Black) else null, stroke = SolidColor(Color.Black),
            strokeLineWidth = if (filled) 1f else 1.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        ).clearGroup().build()
}
