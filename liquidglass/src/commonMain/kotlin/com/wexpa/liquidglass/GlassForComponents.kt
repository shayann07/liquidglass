package com.wexpa.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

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

    /** Whether the system asks for less motion. */
    @Composable
    fun reducesMotion(): Boolean = rememberGlassSystemAccessibility().reduceMotion

    /** [content] lies over a screen's content, as a `Scaffold`'s bars do: its glass is drawn over the content's glass. Adds no layout. */
    @Composable
    fun InBar(content: @Composable () -> Unit) = CompositionLocalProvider(LocalGlassBar provides true, content = content)

    /**
     * In a slot made by [InBar], this element's own drawing, which is not glass, is drawn over the content's glass too. It does not take
     * the alpha of what it is in, as glass does not. Elsewhere it changes nothing.
     */
    @Composable
    fun Modifier.overContent(): Modifier {
        val region = LocalGlassRegion.current
        if (region == null || !LocalGlassBar.current || LocalGlassPortal.current != null) return this
        val picture = rememberGraphicsLayer()
        val entry = remember(region, picture) { GlassBarContentEntry(picture).also { it.region = region; it.inBar = true } }
        entry.topBars = LocalGlassTopBars.current
        DisposableEffect(region, entry) {
            region.add(entry)
            onDispose { region.remove(entry) }
        }
        return tracksPlacement(entry).onGloballyPositioned { entry.place(region.root, it) }
            .drawWithContent { picture.record { this@drawWithContent.drawContent() } }
    }

    /**
     * On a top bar in a slot made by [InBar] that has no ground of its own: the content's glass is blurred and faint under it, as at
     * iOS 27's scroll edge (where nothing can be blurred, it fades out), so the bar's title stays readable. Elsewhere it changes nothing.
     */
    @Composable
    fun Modifier.dissolvesContentGlass(): Modifier {
        val region = LocalGlassRegion.current
        if (region == null || !LocalGlassBar.current || LocalGlassPortal.current != null) return this
        val bar = remember(region) { GlassTopBar() }
        bar.dark = LocalGlassDefaults.current.dark
        val bars = LocalGlassTopBars.current
        DisposableEffect(bars, bar) {
            bars?.own?.add(bar)
            onDispose { bars?.own?.remove(bar) }
        }
        return onGloballyPositioned {
            val root = region.root
            if (root != null && root.isAttached && it.isAttached) bar.bounds = Rect(root.localPositionOf(it, Offset.Zero), it.size.toSize())
        }
    }

    /** Gives an element of a [GlassOverlay] a way out: see [GlassExit]. [room] is how far it draws outside its bounds, a shadow or a rim. */
    @Composable
    fun Modifier.leavingAs(exit: GlassExit, room: Dp = 0.dp): Modifier {
        val region = LocalGlassRegion.current
        if (region == null || LocalGlassPortal.current == null) return this
        val context = LocalGraphicsContext.current
        val picture = remember(region, context) { GlassLastPicture(region, context) }
        picture.exit = exit
        return onGloballyPositioned(picture::place).drawWithContent { with(picture) { draw(room) } }
    }
}

/** What a tab bar, a search row and a segmented control's glass track are drawn as when the app gives no style: [GlassTabBarStyle.Calm] at the theme's clarity. */
@Composable
internal fun calmInTheme(dark: Boolean = LocalGlassDefaults.current.dark): GlassTabBarStyle {
    val clarity = GlassMaterial.clarityUnder(LocalGlassClarity.current, LocalGlassDefaults.current.reduceTransparency)
    return remember(dark, clarity) { GlassTabBarStyle.Calm(dark, clarity) }
}
