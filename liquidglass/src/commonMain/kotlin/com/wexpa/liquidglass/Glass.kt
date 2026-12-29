package com.wexpa.liquidglass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * A kind of Liquid Glass, as SwiftUI's `Glass` is: what [glassEffect] draws.
 *
 * Start from a variant and refine it, the way Apple's API reads:
 *
 * ```kotlin
 * Modifier.glassEffect(Glass.Regular.tint(Color.Blue).interactive(), CircleShape)
 * ```
 *
 * [Regular], [Clear] and [Identity] are Apple's three. Regular and clear glass are the two ends of one scale, and
 * [clarity] is any step of it. [Lens], [TabBar] and [Toolbar] are measured materials of particular iOS elements.
 * `Glass(style = GlassStyle(...))` exposes every optical parameter, for anything else.
 *
 * Variants that differ between dark and light appearances follow [LiquidGlassTheme]'s `dark`, and glass without a clarity of its own
 * follows the theme's `clarity`.
 */
@Immutable
class Glass private constructor(
    private val look: GlassLook?,
    internal val tintColor: Color?,
    internal val isInteractive: Boolean,
    internal val interaction: GlassInteraction,
    private val name: String,
    private val lightFor: (dark: Boolean) -> GlassLight = { GlassLight.Default },
    /** The side its solid takes under Increase Contrast, true for dark; the theme's when null ([glassContrastSolid]). */
    internal val contrastSide: Boolean? = null,
    /** The clarity it was given, null where it takes the theme's. */
    internal val ownClarity: Float? = null,
) {
    /** Colours the glass, as `.tint(_:)` does. Use it to carry meaning (a primary action), not as
     * decoration. Null removes a tint. */
    fun tint(color: Color?): Glass = Glass(look, color, isInteractive, interaction, name, lightFor, contrastSide, ownClarity)

    /**
     * How clear this glass is, on the scale iOS 27's own Liquid Glass slider has: 0 is regular glass, 1 is clear glass ([Clear]), which leaves
     * the page sharp behind it, and anything between is a step on the way. Below 0, down to -1, it gets more solid than regular, as at the
     * slider's tinted end. What is past an end counts as the end.
     *
     * ```kotlin
     * Modifier.glassEffect(Glass.Regular.clarity(0.5f))
     * ```
     *
     * Without it the glass takes [LiquidGlassTheme]'s `clarity`. A [Lens], a [ControlCenterTile] and glass made from a [GlassStyle] of your own have
     * none, so there it changes nothing, and neither does the theme's.
     *
     * Regular, clear and the tinted end are measured on iOS 27's bars and buttons; the steps between are a straight line (authored).
     */
    fun clarity(amount: Float): Glass = if (!followsTheme && ownClarity == null) this
        else Glass(look, tintColor, isInteractive, interaction, name, lightFor, contrastSide, GlassMaterial.clarityOf(amount))

    /**
     * Makes the glass respond to touch and pointer: it lifts, glows where it is pressed and, with
     * [GlassInteraction.Pullable], stretches toward the finger. Apply it only to elements that act on
     * a tap, as Apple advises. [response] chooses how it responds; the default is [GlassInteraction.Fluid], the
     * Phone search button's press and pull (surfaces of 160 dp and more keep the restrained [GlassInteraction.Calm] size).

     */
    fun interactive(enabled: Boolean = true, response: GlassInteraction = GlassInteraction.Fluid): Glass =
        Glass(look, tintColor, enabled, response, name, lightFor, contrastSide, ownClarity)

    /** For glass that shows a tab bar's item colours beside it: it turns solid on the bar's side ([glassBarContrastSide]). */
    internal fun onContrastSide(side: Boolean?): Glass = Glass(look, tintColor, isInteractive, interaction, name, lightFor, side, ownClarity)

    /** No glass at all: [glassEffect] draws only the content. For switching glass off without
     * changing the layout. */
    val isIdentity: Boolean get() = look == null

    /** Whether the theme's clarity changes it: it has the scale and no place on it of its own. */
    internal val followsTheme: Boolean get() = ownClarity == null && look?.hasClarity == true

    /** The optical parameters this glass draws with in the given appearance; null for [Identity]. Where it has no [clarity] of its own, those
     * under a theme that has none either. */
    fun style(dark: Boolean): GlassStyle? = style(dark, 0f)

    /** The same under a theme of [themeClarity] and of [reduceTransparency], which has the last word over any clarity ([GlassMaterial.clarityUnder]). */
    internal fun style(dark: Boolean, themeClarity: Float, reduceTransparency: Float = 0f): GlassStyle? = look?.style(dark, GlassMaterial.clarityUnder(ownClarity ?: themeClarity, reduceTransparency))?.let { s ->
        if (tintColor == null) s else s.copy(tint = tintColor)
    }

    /** Where the light comes from in the given appearance (see [GlassLight]). */
    fun light(dark: Boolean): GlassLight = lightFor(dark)

    override fun equals(other: Any?): Boolean = other is Glass && other.name == name &&
        other.tintColor == tintColor && other.isInteractive == isInteractive && other.interaction == interaction &&
        other.contrastSide == contrastSide && other.ownClarity == ownClarity
    override fun hashCode(): Int = ((((name.hashCode() * 31 + tintColor.hashCode()) * 31 +
        isInteractive.hashCode()) * 31 + interaction.hashCode()) * 31 + contrastSide.hashCode()) * 31 + ownClarity.hashCode()
    override fun toString(): String = (if (name == REGULAR && ownClarity == 1f) "Glass.Clear" else "Glass.$name" + (ownClarity?.let { ".clarity($it)" } ?: "")) +
        (tintColor?.let { ".tint($it)" } ?: "") +
        (if (isInteractive) ".interactive()" else "")

    companion object {
        private const val REGULAR = "Regular"

        /** Apple's regular glass: the measured in-app material (navigation pills, buttons, panels). It softens the page and keeps text on it easy to read. */
        val Regular: Glass = Glass(GlassLook(hasClarity = true) { dark, clarity -> GlassStyle.regular(GlassSurface.Control, dark, clarity) },
            null, false, GlassInteraction.Fluid, REGULAR)

        /**
         * Clear glass, the same as `Glass.Regular.clarity(1f)`: the page stays sharp behind it, for photos, video and maps. Measured at the clear end
         * of iOS 27's own Liquid Glass slider. Text on it lies on a page that is hardly softened, so keep it large, or give it a [GlassForeground].
         *
         * Before 2.0.0 this was a preset of its own, [GlassStyle.Clear], which is still there: `Glass(GlassStyle.Clear)`.
         */
        val Clear: Glass = Regular.clarity(1f)

        /** No glass: the element draws its content only. */
        val Identity: Glass = Glass(null, null, false, GlassInteraction.Fluid, "Identity")

        /** iOS 26's tab bar material, measured on recordings (`GlassTabBarStyle.Calm`). */
        val TabBar: Glass = Glass(GlassLook(hasClarity = true) { dark, clarity -> GlassTabBarStyle.Calm(dark, clarity).bar }, null, false, GlassInteraction.Fluid, "TabBar",
            { dark -> GlassTabBarStyle.Calm(dark).light })

        /** A toolbar's material, which iOS makes of the same glass as its buttons: it draws what [Regular] draws. */
        val Toolbar: Glass = Glass(GlassLook(hasClarity = true) { dark, clarity -> GlassStyle.regular(GlassSurface.Control, dark, clarity) },
            null, false, GlassInteraction.Fluid, "Toolbar")

        /**
         * A round quick-action button of iOS 27's Control Center (flashlight, timer, camera): the inactive
         * [GlassStyle.controlCenterTile] with [GlassInteraction.QuickAction], so it is interactive as it stands: pressed, it
         * grows to 1.60 times its size and its body lightens toward white, as the lock-screen and Control Center circles do.
         *
         * The look is measured in the dark appearance only (the light appearance is the same style, authored), and the
         * press on the lock-screen flashlight (see [GlassInteraction.QuickAction]); the host draws the geometry (a circle 58 dp
         * across on the lock screen, 67 dp in Control Center). For the active tile, or to change the press, build it from the
         * parts: `Glass(GlassStyle.controlCenterTile(active = true)).interactive(response = GlassInteraction.QuickAction)`.
         * Pass `.interactive(false)` for no press.
         */
        val ControlCenterTile: Glass = Glass(GlassLook { _, _ -> GlassStyle.controlCenterTile() }, null, true, GlassInteraction.QuickAction, "ControlCenterTile")

        /** A clear magnifier: [magnification] at the centre, easing back to none at the rim (1 to 2.5). */
        fun Lens(magnification: Float = 1.4f): Glass {
            val style = GlassStyle.clearLens(magnification)
            return Glass(GlassLook { _, _ -> style }, null, false, GlassInteraction.Fluid, "Lens($magnification)")
        }

        /** Glass with every optical parameter given: see [GlassStyle]. [dark] is used in a dark
         * appearance when given, [style] otherwise; [light] is where the light comes from. It is drawn as it is given: [clarity] and the
         * theme's change nothing on it. */
        operator fun invoke(style: GlassStyle, dark: GlassStyle? = null, light: GlassLight = GlassLight.Default): Glass =
            Glass(GlassLook { isDark, _ -> if (isDark && dark != null) dark else style }, null, false, GlassInteraction.Fluid,
                "Custom(${style.hashCode()},${dark.hashCode()},${light.hashCode()})", { light })

        /** Regular glass as [surface] is drawn, with a rim and light of its own: what [GlassForComponents] is made of. */
        internal fun on(surface: GlassSurface, light: GlassLight, edge: (style: GlassStyle, dark: Boolean) -> GlassStyle): Glass {
            val look = GlassLook(hasClarity = true) { dark, clarity -> edge(GlassStyle.regular(surface, dark, clarity), dark) }
            return Glass(look, null, false, GlassInteraction.Fluid,
                "$surface(${look.style(false, 0f).hashCode()},${look.style(true, 0f).hashCode()},${light.hashCode()})", { light })
        }
    }
}

/**
 * What a kind of glass looks like in each appearance and, where it [hasClarity], at each clarity. It keeps the last style of each appearance: all the
 * glass that shares it asks for the same one, frame after frame, also while the theme's clarity is under way.
 */
internal class GlassLook(val hasClarity: Boolean = false, private val make: (dark: Boolean, clarity: Float) -> GlassStyle) {
    private class Made(val clarity: Float, val style: GlassStyle)
    private var light: Made? = null
    private var dark: Made? = null

    fun style(dark: Boolean, clarity: Float): GlassStyle {
        val at = if (hasClarity) clarity else 0f
        (if (dark) this.dark else light)?.let { if (it.clarity == at) return it.style }
        val made = Made(at, make(dark, at))
        if (dark) this.dark = made else light = made
        return made.style
    }
}

/** A capsule: SwiftUI's default glass shape. */
val CapsuleShape: RoundedCornerShape = RoundedCornerShape(percent = 50)

/** Defaults [LiquidGlassTheme] hands to everything below it. */
@Immutable
internal data class GlassDefaults(
    val dark: Boolean,
    val glass: Glass,
    val containerSpacing: Dp,
    val reduceTransparency: Float = 0f,
    val increaseContrast: Float = 0f,
    val renderScale: Float = 1f,
)
