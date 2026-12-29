package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Regular glass for a component that is not in this module: made for what it is drawn as, at the clarity of the theme it is in, and with a [Glass.clarity]
 * of its own like [Glass.Regular]. `edge` puts another rim on the finished style and changes nothing else.
 *
 * For this library's own components. It is not part of the public API: the annotation keeps it out of the compatibility promise, and it may
 * change in any release.
 */
@LiquidGlassDiagnosticApi
object GlassForComponents {
    /** A button, a chip, a toolbar. */
    fun control(light: GlassLight, edge: (style: GlassStyle, dark: Boolean) -> GlassStyle): Glass = Glass.on(GlassSurface.Control, light, edge)

    /** A card, a dialog. */
    fun panel(light: GlassLight, edge: (style: GlassStyle, dark: Boolean) -> GlassStyle): Glass = Glass.on(GlassSurface.Panel, light, edge)

    fun menu(light: GlassLight, edge: (style: GlassStyle, dark: Boolean) -> GlassStyle): Glass = Glass.on(GlassSurface.Menu, light, edge)

    fun sheet(light: GlassLight, edge: (style: GlassStyle, dark: Boolean) -> GlassStyle): Glass = Glass.on(GlassSurface.Sheet, light, edge)

    /** [GlassTabBarStyle.Calm] in the theme it is composed in. */
    @Composable
    fun tabBar(dark: Boolean): GlassTabBarStyle = calmInTheme(dark)
}

/** What a tab bar, a search row and a segmented control's glass track are drawn as when the app gives no style: [GlassTabBarStyle.Calm] at the theme's clarity. */
@Composable
internal fun calmInTheme(dark: Boolean = LocalGlassDefaults.current.dark): GlassTabBarStyle {
    val clarity = GlassMaterial.clarityUnder(LocalGlassClarity.current, LocalGlassDefaults.current.reduceTransparency)
    return remember(dark, clarity) { GlassTabBarStyle.Calm(dark, clarity) }
}
