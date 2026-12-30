@file:OptIn(LiquidGlassDiagnosticApi::class)

package com.wexpa.liquidglass.material3

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassForComponents
import com.wexpa.liquidglass.GlassLight
import com.wexpa.liquidglass.GlassStyle
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LocalGlassAdaptiveForeground
import kotlin.math.sqrt

/**
 * How a glass component is laid out. [Ios] (the default) uses iOS 26's shapes and placement: a floating
 * capsule tab bar with a lens, capsule buttons, bars without a container. [Material] keeps Material 3's
 * own layout and proportions and only turns the surfaces into glass.
 */
enum class GlassLayout { Ios, Material }

/** True inside a glass panel's content; [GlassMaterialDefaults.regular] reads it. */
internal val LocalOnGlassPanel = staticCompositionLocalOf { false }

/** This glass for a component that is pressed: a response the app has chosen stays, and glass without one gets the library's own. */
internal fun Glass.pressing(): Glass = if (this == interactive(false)) interactive() else this

/** Marks [content] as sitting on a glass panel. */
@Composable
internal fun OnGlassPanel(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalOnGlassPanel provides true, content = content)

/**
 * Glass for the app's colours: what the components draw by default. All of it is regular glass and follows the `clarity` of the
 * [com.wexpa.liquidglass.LiquidGlassTheme] it is in; [Glass.clarity] gives one component its own, as in `glass = GlassMaterialDefaults.panel.clarity(1f)`.
 */
object GlassMaterialDefaults {
    /**
     * Plain glass: secondary buttons, icon buttons, chips, bars. On a glass panel (a card, dialog,
     * sheet, menu or snackbar) it is [panel], so a control is as soft as the panel it lies on.
     */
    val regular: Glass @Composable @ReadOnlyComposable get() = if (LocalOnGlassPanel.current) panel else control

    /**
     * The in-app material ([GlassStyle.inApp], measured) with iOS 27's rim, also measured
     * (`docs/research/ios27-measurements-raw.md`): a chamfered edge highlight of +65 levels with a
     * broad lobe, the dark contour outside the outline ([GlassStyle.outerContour], 0.61 black in a dark
     * appearance, a plus-darker 0.30 with 0.13 left at the poles in a light one), light from straight
     * above (0.0 degrees), and no dispersion (iOS 27's glass has none to 0.002 px). Choosing iOS 27's rim for Material components is authored; the core's
     * [Glass.Regular] keeps the iOS 26 material.
     */
    internal val control: Glass = GlassForComponents.control(Overhead, ::Ios27Rim)

    /**
     * Prominent glass, as SwiftUI's `.glassProminent` button style: glass tinted with [color] (the
     * scheme's primary by default), for the main action on a screen.
     */
    @Composable @ReadOnlyComposable
    fun prominent(color: Color = MaterialTheme.colorScheme.primary): Glass = regular.tint(color.copy(alpha = tintStrength))

    /** Tinted glass for a container colour a component was given, or plain glass when it is transparent. */
    @Composable @ReadOnlyComposable
    fun forContainer(container: Color): Glass =
        if (container.alpha < .05f || container == Color.Unspecified) regular
        else regular.tint(container.copy(alpha = (container.alpha * tintStrength).coerceAtMost(tintStrength)))

    /**
     * A toolbar's or rail's material ([GlassStyle.toolbar]) with the same iOS 27 rim as [control]. The two are the same
     * glass: iOS's toolbar, address pill and buttons share one measured material (#200).
     */
    internal val toolbar: Glass = GlassForComponents.control(Overhead, ::Ios27Rim)

    /**
     * The frost under [panel] at the default clarity: 7.7 dp, measured on iOS's system backdrops (Control Center, App
     * Library, the Today view; [GlassStyle.backdropSigma]). Using it for in-app panels is authored.
     */
    val PanelBackdropSigma = 7.7.dp

    /**
     * Glass for large surfaces: cards, dialogs, sheets, menus, snackbars and the search panel. The
     * same material as [regular] over a frosted backdrop, as iOS draws its sheets and alerts: without
     * it, a panel's wide rim band compresses the text beside it into a sharp, smeared copy along the
     * edge. The blur is the measured system-backdrop sigma ([PanelBackdropSigma]). Toward clear glass it goes, evenly (authored), and clear
     * panels have none.
     */
    val panel: Glass = GlassForComponents.panel(Overhead, ::Ios27Rim)

    /**
     * A menu's material ([GlassStyle.menu]): in the dark appearance iOS 27's pop-up menu (#102), in the light one the
     * Safari `<select>` panel (#204). A pure blur, then a compressed tone, with no detail term; more frosted and more
     * opaque than [regular]. The rim is iOS 27's, as [regular]'s, and no scrim is added: iOS dims the page behind the
     * Photos long-press menu (0.52, measured) but not behind the title-pill menu, and dimming is the host's job.
     * [DropdownMenu] draws it by default; pass [panel] for the earlier look. It stays a pure blur at every clarity, as iOS's does (measured): toward
     * clear it blurs less and lets more of the page's light through.
     */
    val menu: Glass = GlassForComponents.menu(Overhead, ::Ios27Rim)

    /**
     * A sheet's material ([GlassStyle.sheet], measured on iOS 27's share sheet, #102): a pure blur, then a compressed
     * tone, with no detail term, in both appearances. The rim is iOS 27's, as [regular]'s. [ModalBottomSheet] draws it
     * by default; pass [panel] for the earlier look. Its clarity changes it as it changes a [menu] (authored).
     */
    val sheet: Glass = GlassForComponents.sheet(Overhead, ::Ios27Rim)

    /** How strongly prominent glass carries its tint in a dark appearance; stronger in a light one. Authored, not measured. */
    const val ProminentAlpha = 0.62f

    /**
     * Light glass lifts what is behind it, so over a pale page [ProminentAlpha] left white text on an accent that gives 7:1 by
     * itself at 3.2:1. At this strength it reads 4.5:1 there. Authored.
     */
    private const val LightProminentAlpha = 0.9f

    private val tintStrength: Float @Composable @ReadOnlyComposable get() =
        if (MaterialTheme.colorScheme.isDark) ProminentAlpha else LightProminentAlpha
}

/** iOS 27's measured light: parallel, straight up the screen (0.0 +- 0.3 degrees). */
private val Overhead = GlassLight(0f, -1f)

/**
 * [style] with iOS 27's measured rim (`docs/research/ios27-measurements-raw.md` 4.5 and 5, on 44 pt
 * buttons at 3x):
 * - a chamfer, brightest in the outermost device pixel, so `bevelPeak` 0;
 * - +65 levels there (0.255), halving 2.34-2.41 px in, so `bevel` 1.6 dp (smoothstep half point
 *   at 2.4 px at 3x) and `specular` 0.27 (0.255 after the chamfer's 0.957 in the first pixel);
 * - a lobe whose best single cosine power is 2.3-2.8 (half width 30-45 degrees, 0.26 at 60), so
 *   `specularPower` 2.6;
 * - a counter-lobe roughly equal to the key lobe ([GlassStyle.inApp] already has `counterLight` 1);
 * - the dark contour outside the outline ([GlassStyle.outerContour]) and no dispersion.
 *
 * It was read on regular glass and is the same at every clarity (authored).
 */
@Suppress("FunctionName")
private fun Ios27Rim(style: GlassStyle, dark: Boolean): GlassStyle = style.copy(
    bevel = 1.6.dp,
    bevelPeak = 0f,
    specular = 0.27f,
    specularPower = 2.6f,
    outerContour = if (dark) 0.61f else -0.30f,
    outerContourFloor = if (dark) 0f else 0.13f,
    dispersion = 0f,
)

/**
 * The text of an action on a glass panel (a dialog's, a snackbar's or a tooltip's button): the scheme's primary, moved in
 * lightness as far as [actionOnPanel] allows. Tabs, segments, chips and glass buttons keep the primary colour as it is.
 */
internal val actionOnGlass: Color
    @Composable get() {
        val scheme = MaterialTheme.colorScheme
        // The glass under it decides then, not the worst case ([InkOnGlass]).
        if (LocalGlassAdaptiveForeground.current) return scheme.primary
        val (primary, title, dark) = Triple(scheme.primary, scheme.onSurface, scheme.isDark)
        return remember(primary, title, dark) { if (dark) primary else actionOnPanel(primary, title) }
    }

/** Quieter text on a glass panel, such as a dialog's body: the scheme's onSurfaceVariant, moved until [quietOnPanel]. */
internal val quietOnGlass: Color
    @Composable get() {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        if (LocalGlassAdaptiveForeground.current) return color
        val dark = MaterialTheme.colorScheme.isDark
        return remember(color, dark) { quietOnPanel(color, dark) }
    }

// The limits below are authored. The grey levels of glass are what the measured material renders; none of it is changed.

/** The light panel under a dialog's buttons over the showcase's pink cover, at its darkest (Pixel 7, 26 December 2026). */
private val PinkPanel = Color(156, 156, 156)

/** Least contrast of an action's text there: WCAG's figure for large text and controls. */
private const val ActionContrast = 3f

/** An action keeps at least this share of the accent's chroma, and this distance from the title's colour (Oklab), or it is left alone. */
private const val ActionChroma = .8f
private const val ActionDistance = .15f

/**
 * [accent] darkened until it reads [ActionContrast] on light glass, or as it is when that would cost it its colour: a pale
 * accent, or one close to [title], is worth more as a colour than as a ratio.
 */
internal fun actionOnPanel(accent: Color, title: Color): Color {
    val most = (PinkPanel.luminance() + .05f) / ActionContrast - .05f
    val now = accent.luminance()
    if (now <= most) return accent
    val share = most / now
    // One share of all three linear channels keeps the hue and scales Oklab's lightness and chroma by its cube root.
    if (share < ActionChroma * ActionChroma * ActionChroma) return accent
    val moved = accent.toward(0f, share)
    return if (oklabDistance(moved, title) < ActionDistance) accent else moved
}

/** Least contrast of quiet text on a panel: WCAG AA for text of ordinary size. */
private const val QuietContrast = 4.5f

/** A light panel over a black page (it reads 132.5) and a dark one over dark art (108, 29, 92; it reads 91), rounded away from the text. */
private val DarkestLightPanel = Color(130, 130, 130)
private val BrightestDarkPanel = Color(92, 92, 92)

/** [color] darkened on light glass, or paled on dark glass, until it reads [QuietContrast] on the panels above. */
internal fun quietOnPanel(color: Color, dark: Boolean): Color {
    val now = color.luminance()
    if (dark) {
        val least = (BrightestDarkPanel.luminance() + .05f) * QuietContrast - .05f
        return if (now >= least) color else color.toward(1f, (1f - least) / (1f - now))
    }
    val most = (DarkestLightPanel.luminance() + .05f) / QuietContrast - .05f
    return if (now <= most) color else color.toward(0f, most / now)
}

/** What is left of the way from black (0) or white (1) to this colour, in linear light, where luminance is linear too. */
private fun Color.toward(end: Float, share: Float): Color {
    val c = convert(ColorSpaces.LinearSrgb)
    fun part(v: Float) = end + (v - end) * share
    return Color(part(c.red), part(c.green), part(c.blue), alpha, ColorSpaces.LinearSrgb).convert(ColorSpaces.Srgb)
}

internal fun oklabDistance(a: Color, b: Color): Float {
    val p = a.convert(ColorSpaces.Oklab)
    val q = b.convert(ColorSpaces.Oklab)
    val (dl, da, db) = Triple(p.red - q.red, p.green - q.green, p.blue - q.blue)
    return sqrt(dl * dl + da * da + db * db)
}

/** True when the scheme is a dark one (its surface is dark). */
internal val ColorScheme.isDark: Boolean get() = surface.luminance() < .5f
