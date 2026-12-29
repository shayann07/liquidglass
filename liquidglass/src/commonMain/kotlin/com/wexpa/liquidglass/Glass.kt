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
 * [Regular], [Clear] and [Identity] are Apple's three. [Lens], [TabBar] and [Toolbar] are measured
 * materials of particular iOS 26 elements. `Glass(style = GlassStyle(...))` exposes every optical
 * parameter, for anything else.
 *
 * Variants that differ between dark and light appearances follow [LiquidGlassTheme]'s `dark`.
 */
@Immutable
class Glass private constructor(
    private val resolve: ((dark: Boolean) -> GlassStyle)?,
    internal val tintColor: Color?,
    internal val isInteractive: Boolean,
    internal val interaction: GlassInteraction,
    private val name: String,
    private val lightFor: (dark: Boolean) -> GlassLight = { GlassLight.Default },
    /** The side its solid takes under Increase Contrast, true for dark; the theme's when null ([glassContrastSolid]). */
    internal val contrastSide: Boolean? = null,
) {
    /** Colours the glass, as `.tint(_:)` does. Use it to carry meaning (a primary action), not as
     * decoration. Null removes a tint. */
    fun tint(color: Color?): Glass = Glass(resolve, color, isInteractive, interaction, name, lightFor, contrastSide)

    /**
     * Makes the glass respond to touch and pointer: it lifts, glows where it is pressed and, with
     * [GlassInteraction.Pullable], stretches toward the finger. Apply it only to elements that act on
     * a tap, as Apple advises. [response] chooses how it responds; the default is [GlassInteraction.Fluid], the
     * Phone search button's press and pull (surfaces of 160 dp and more keep the restrained [GlassInteraction.Calm] size).

     */
    fun interactive(enabled: Boolean = true, response: GlassInteraction = GlassInteraction.Fluid): Glass =
        Glass(resolve, tintColor, enabled, response, name, lightFor, contrastSide)

    /** For glass that shows a tab bar's item colours beside it: it turns solid on the bar's side ([glassBarContrastSide]). */
    internal fun onContrastSide(side: Boolean?): Glass = Glass(resolve, tintColor, isInteractive, interaction, name, lightFor, side)

    /** No glass at all: [glassEffect] draws only the content. For switching glass off without
     * changing the layout. */
    val isIdentity: Boolean get() = resolve == null

    /** The optical parameters this glass draws with in the given appearance; null for [Identity]. */
    fun style(dark: Boolean): GlassStyle? = resolve?.invoke(dark)?.let { s ->
        if (tintColor == null) s else s.copy(tint = tintColor)
    }

    /** Where the light comes from in the given appearance (see [GlassLight]). */
    fun light(dark: Boolean): GlassLight = lightFor(dark)

    override fun equals(other: Any?): Boolean = other is Glass && other.name == name &&
        other.tintColor == tintColor && other.isInteractive == isInteractive && other.interaction == interaction &&
        other.contrastSide == contrastSide
    override fun hashCode(): Int = (((name.hashCode() * 31 + tintColor.hashCode()) * 31 +
        isInteractive.hashCode()) * 31 + interaction.hashCode()) * 31 + contrastSide.hashCode()
    override fun toString(): String = "Glass.$name" + (tintColor?.let { ".tint($it)" } ?: "") +
        (if (isInteractive) ".interactive()" else "")

    companion object {
        /** Apple's regular glass: the measured in-app material (navigation pills, buttons, panels). */
        val Regular: Glass = Glass({ dark -> GlassStyle.inApp(dark) }, null, false, GlassInteraction.Fluid, "Regular")

        /** Apple's clear glass: permanently more transparent, no adaptive behaviour. Needs content
         * behind it that is dimmed or calm enough to stay legible. */
        val Clear: Glass = Glass({ GlassStyle.Clear }, null, false, GlassInteraction.Fluid, "Clear")

        /** No glass: the element draws its content only. */
        val Identity: Glass = Glass(null, null, false, GlassInteraction.Fluid, "Identity")

        /** iOS 26's tab bar material, measured on recordings (`GlassTabBarStyle.Calm`). */
        val TabBar: Glass = Glass({ dark -> GlassTabBarStyle.Calm(dark).bar }, null, false, GlassInteraction.Fluid, "TabBar",
            { dark -> GlassTabBarStyle.Calm(dark).light })

        /** A toolbar's material: the pill's, more opaque (measured on the Photos toolbar). */
        val Toolbar: Glass = Glass({ dark -> GlassStyle.toolbar(dark) }, null, false, GlassInteraction.Fluid, "Toolbar")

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
        val ControlCenterTile: Glass = Glass({ GlassStyle.controlCenterTile() }, null, true, GlassInteraction.QuickAction, "ControlCenterTile")

        /** A clear magnifier: [magnification] at the centre, easing back to none at the rim (1 to 2.5). */
        fun Lens(magnification: Float = 1.4f): Glass {
            val style = GlassStyle.clearLens(magnification)
            return Glass({ style }, null, false, GlassInteraction.Fluid, "Lens($magnification)")
        }

        /** Glass with every optical parameter given: see [GlassStyle]. [dark] is used in a dark
         * appearance when given, [style] otherwise; [light] is where the light comes from. */
        operator fun invoke(style: GlassStyle, dark: GlassStyle? = null, light: GlassLight = GlassLight.Default): Glass =
            Glass({ isDark -> if (isDark && dark != null) dark else style }, null, false, GlassInteraction.Fluid,
                "Custom(${style.hashCode()},${dark.hashCode()},${light.hashCode()})", { light })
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
