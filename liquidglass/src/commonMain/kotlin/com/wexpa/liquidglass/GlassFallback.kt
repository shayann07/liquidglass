package com.wexpa.liquidglass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/** False where glass is drawn by its stand-in: no shader on the device, [LiquidGlassDiagnostics.standIn] in a test, or [GlassFirstStart.Page]. */
@OptIn(LiquidGlassDiagnosticApi::class)
internal val glassDrawsWithShaders: Boolean get() =
    LiquidGlassSupport.hasShaders && !LiquidGlassDiagnostics.standIn && glassFirstStart != GlassFirstStart.Page

/** What the stand-in follows besides the style: the theme's appearance and the accessibility settings, 0 to 1. */
@Immutable
internal data class GlassStandInSettings(
    val dark: Boolean,
    val reduceTransparency: Float = 0f,
    val increaseContrast: Float = 0f,
)

// The stand-in's own numbers. All authored: iOS has no such surface to measure.
private val DarkGround = Color(0xFF141416)
private val LightGround = Color(0xFFF7F7F8)
private const val GroundAlpha = .95f
/** The luminance at which black and white text read equally well. */
private const val MidLuminance = .18f
/** From this opacity a grey tint is the material's own colour, and says which appearance it was made for. */
private const val OwnTintAlpha = .25f
/** From this opacity it says so even for a style that may invert: above every Tint Amount of the measured glass (.70). */
private const val FixedTintAlpha = .75f
private val LightEdge = Color.Black.copy(alpha = .14f)
private val LensFilm = Color.White.copy(alpha = .10f)
private val SelectorOnDark = Color.White.copy(alpha = .16f)
/** As dark as Material's primary colour allows: it is the weakest ink a selected label has, and still reads at 4.5:1. */
private val SelectorOnLight = Color.Black.copy(alpha = .07f)

private val Color.isGrey: Boolean get() = max(red, max(green, blue)) - min(red, min(green, blue)) <= .1f

/**
 * Whether [style]'s stand-in is a dark surface: by the app's own surface, else by the material's tint, else by the theme.
 *
 * A style that may invert ([GlassStyle.invertsWithBackdrop]: [DefaultGlassStyle] and its copies) is not tied to the
 * appearance of its tint, so the theme decides for it. The page shows through the real one; the text on it is the theme's.
 */
internal fun glassStandInIsDark(style: GlassStyle, themeDark: Boolean): Boolean {
    val set = style.fallbackSurface
    val own = if (style.invertsWithBackdrop) FixedTintAlpha else OwnTintAlpha
    return when {
        set.isSpecified && set.alpha >= .5f -> set.luminance() < MidLuminance
        style.tint.isGrey && style.tint.alpha >= own -> style.tint.luminance() < MidLuminance
        else -> themeDark
    }
}

/**
 * Reduce Transparency at its full setting makes a surface solid: a bar, button, panel, menu, dialog or sheet is painted as the stand-in paints it, and
 * nothing of the page shows through. MEASURED on iOS 27.4 (31 December 2026): 20 of 255 in dark and 255 in light over black, white and stripes; a held
 * switch, segment and tab bar lens stay clear and bend. So glass that is looked through keeps its glass: a lens, a selector with what lies on it, and a
 * control's flat film. So does a style whose own surface is a thin film (a cover sheet's edge): it is a mark on another surface. Below the full setting the
 * glass only gets more opaque, as before.
 */
internal fun glassIsSolid(style: GlassStyle, reduceTransparency: Float): Boolean =
    reduceTransparency >= 1f && style.profile != GlassProfile.Held && style.profile != GlassProfile.Lens && style.flatColor == null &&
        !(style.fallbackSurface.isSpecified && style.fallbackSurface.alpha < .5f)

/**
 * The surface of a style that sets no [GlassStyle.fallbackSurface]: the appearance's ground under the style's tint, one
 * colour from edge to edge, so that text made for the glass reads anywhere on it. A tint strong enough to be a button's
 * colour becomes solid, because its label is chosen for that colour and not for a mixture with the page.
 */
internal fun glassStandInSurface(style: GlassStyle, settings: GlassStandInSettings): Color {
    val contrast = settings.increaseContrast.coerceIn(0f, 1f)
    val darkest = lerp(DarkGround, Color.Black, contrast)
    // Reduce Transparency ends at white, as iOS 27.4 does (measured 255); the dark ground is its 20 already.
    val lightest = lerp(LightGround, Color.White, max(contrast, settings.reduceTransparency.coerceIn(0f, 1f)))
    val dark = glassStandInIsDark(style, settings.dark)
    // The tint of the other appearance would turn the surface into neither.
    val tint = style.tint.let { if (it.isGrey && it.alpha >= OwnTintAlpha && (it.luminance() < MidLuminance) != dark) Color.Transparent else it }
    val tinted = tint.copy(alpha = (tint.alpha * (1f + 1.8f * tint.alpha)).coerceAtMost(1f)).compositeOver(if (dark) darkest else lightest)
    val surface = if (!tint.isGrey) tinted else Color(
        red = tinted.red.coerceIn(darkest.red, lightest.red),
        green = tinted.green.coerceIn(darkest.green, lightest.green),
        blue = tinted.blue.coerceIn(darkest.blue, lightest.blue),
    )
    val solid = max(contrast, settings.reduceTransparency.coerceIn(0f, 1f))
    return surface.copy(alpha = GroundAlpha + (1f - GroundAlpha) * solid)
}

/**
 * The style of a tab bar's selector where glass may be drawn by the stand-in: a film over [bar], under the tabs' ink,
 * lighter than a dark bar and darker than a light one. A surface the app set on the selector's style is kept.
 *
 * With [shaders] only the surface is named, which the shaders do not read: the stand-in then shows only without a theme
 * and in a frame that has no backdrop yet.
 */
internal fun glassSelectorStandIn(style: GlassStyle, bar: GlassStyle, themeDark: Boolean, shaders: Boolean): GlassStyle {
    if (style.fallbackSurface.isSpecified) return style
    val film = if (glassStandInIsDark(bar, themeDark)) SelectorOnDark else SelectorOnLight
    return if (shaders) style.copy(fallbackSurface = film)
    else style.copy(fallbackSurface = film, tint = Color.Transparent, specular = 0f, innerShadow = 0f)
}

/**
 * The material without a backdrop.
 *
 * Android cannot sample what is behind a view before API 31, and cannot run the shader before
 * API 33. Those devices get a plain surface in the glass's own shape, with the parts of the material that do not
 * need the backdrop: the tint and the edge. Plainer than the real thing, but in the same appearance, and readable.
 *
 * A glass that draws a [body] or [pose] inside a larger element, a tab bar's selector, whose element is the room the
 * body may move and grow in, is painted over the body's own bounds and not over that room (#65).
 */
internal fun DrawScope.drawGlassFallback(
    style: GlassStyle,
    light: GlassLight,
    shape: Shape,
    settings: GlassStandInSettings,
    body: GlassBody? = null,
    pose: GlassPoseRender? = null,
    materialize: Float = 1f,
) {
    val alpha = materialize.coerceIn(0f, 1f)
    if (alpha <= .001f || size.minDimension <= 0f) return
    if (body == null && pose == null) {
        drawStandIn(style, light, shape.createOutline(size, layoutDirection, this), settings, alpha)
        return
    }
    val caster = glassShadowCaster(size, shape.glassRadii(size, layoutDirection, this)[0], body, pose)
    val bounds = caster.rect
    inset(bounds.left, bounds.top, size.width - bounds.right, size.height - bounds.bottom) {
        val radius = CornerRadius(caster.radius.coerceAtMost(bounds.height / 2f))
        drawStandIn(style, light, Outline.Rounded(RoundRect(size.toRect(), radius)), settings, alpha)
    }
}

private fun DrawScope.drawStandIn(style: GlassStyle, light: GlassLight, outline: Outline, settings: GlassStandInSettings, alpha: Float) {
    if (style.fallbackSurface.isSpecified) drawOnSetSurface(style, light, outline, settings, alpha)
    else {
        val lens = style.profile == GlassProfile.Lens
        val dark = glassStandInIsDark(style, settings.dark)
        // A lens is there to be looked through, so it hides nothing, whatever the settings.
        drawOutline(outline, if (lens) LensFilm else glassStandInSurface(style, settings), alpha)
        if (dark || lens) drawLitRim(style, light, outline, alpha)
        if (!dark || lens) drawOutline(outline, LightEdge, alpha, Stroke(max(style.bevel.toPx() * .34f, 1f)))
        drawContrastBorder(if (dark) Color.White else Color.Black, outline, settings, alpha)
    }
}

/** The stand-in over a surface the app chose: the surface, the style's tint falling away from the light, the rim. */
private fun DrawScope.drawOnSetSurface(style: GlassStyle, light: GlassLight, outline: Outline, settings: GlassStandInSettings, alpha: Float) {
    val set = style.fallbackSurface
    // A thin film (a selector's) is a mark on another surface, not the surface, and stays thin.
    val isSurface = set.alpha >= .5f
    val solid = if (isSurface) max(settings.reduceTransparency, settings.increaseContrast).coerceIn(0f, 1f) else 0f
    drawOutline(outline, set.copy(alpha = set.alpha + (1f - set.alpha) * solid), alpha)
    val tint = style.tint
    drawOutline(
        outline,
        Brush.linearGradient(
            colors = listOf(tint.copy(alpha = (tint.alpha * 1.9f).coerceAtMost(1f)), tint.copy(alpha = tint.alpha * 0.85f)),
            start = litSide(light), end = shadedSide(light),
        ),
        alpha,
    )
    drawLitRim(style, light, outline, alpha)
    drawInnerLine(style, outline, alpha)
    val darkUnder = set.luminance() < MidLuminance
    drawContrastBorder(if (darkUnder == isSurface) Color.White else Color.Black, outline, settings, alpha)
}

private fun DrawScope.litSide(light: GlassLight) = Offset(size.width * (0.5f + light.x * 0.5f), size.height * (0.5f + light.y * 0.5f))
private fun DrawScope.shadedSide(light: GlassLight) = Offset(size.width * (0.5f - light.x * 0.5f), size.height * (0.5f - light.y * 0.5f))

/** The edge that catches the light: brightest where it faces the light, fading around the corners. */
private fun DrawScope.drawLitRim(style: GlassStyle, light: GlassLight, outline: Outline, alpha: Float) {
    val width = style.bevel.toPx() * 0.34f
    if (width <= 0f || style.specular <= 0f) return
    drawOutline(
        outline,
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (style.specular * 0.55f).coerceAtMost(1f)),
                Color.White.copy(alpha = (style.specular * 0.06f).coerceAtMost(1f)),
                Color.White.copy(alpha = (style.specular * 0.18f).coerceAtMost(1f)),
            ),
            start = litSide(light), end = shadedSide(light),
        ),
        alpha,
        Stroke(width),
    )
}

/** The dark line just inside the rim that reads as thickness. */
private fun DrawScope.drawInnerLine(style: GlassStyle, outline: Outline, alpha: Float) {
    val bevel = style.bevel.toPx()
    if (style.innerShadow <= 0f || bevel <= 0f) return
    val color = Color.Black.copy(alpha = (style.innerShadow * 0.55f).coerceAtMost(1f))
    if (outline is Outline.Generic) {
        // A path has no inset: a stroke along its edge, cut to its inside, reaches as far in.
        clipPath(outline.path) { drawOutline(outline, color, alpha, Stroke(bevel * 1.22f)) }
        return
    }
    val edge = if (outline is Outline.Rounded) outline.roundRect else RoundRect(outline.bounds)
    val d = bevel * 0.5f
    if (edge.width <= bevel || edge.height <= bevel) return
    fun CornerRadius.inside() = CornerRadius((x - d).coerceAtLeast(0f), (y - d).coerceAtLeast(0f))
    drawOutline(
        Outline.Rounded(RoundRect(edge.left + d, edge.top + d, edge.right - d, edge.bottom - d,
            edge.topLeftCornerRadius.inside(), edge.topRightCornerRadius.inside(),
            edge.bottomRightCornerRadius.inside(), edge.bottomLeftCornerRadius.inside())),
        color, alpha, Stroke(bevel * 0.22f),
    )
}

/** Increase Contrast's border, against the surface it bounds. */
private fun DrawScope.drawContrastBorder(color: Color, outline: Outline, settings: GlassStandInSettings, alpha: Float) {
    val contrast = settings.increaseContrast.coerceIn(0f, 1f)
    if (contrast > 0f) drawOutline(outline, color.copy(alpha = contrast), alpha, Stroke(max(1.dp.toPx(), 2f)))
}
