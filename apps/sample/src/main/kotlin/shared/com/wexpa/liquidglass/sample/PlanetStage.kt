package com.wexpa.liquidglass.sample

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Darkens the page behind the card and the bar, so their white text reads on the brightest planet. */
private val Dusk = Color(0xFF02040A)
private const val DuskAlpha = .74f

private const val VeilAlpha = .65f

/**
 * Fades what lies behind the tab bar towards the ground. The bar's glass is clear enough that its labels would sink into
 * a planet of their own hue, or into a pale row of a list.
 */
internal fun DrawScope.drawBarVeil(dark: Boolean, bottomBar: Float, ramp: Float) {
    val ground = planetGround(dark)
    val bar = size.height - bottomBar
    drawRect(Brush.verticalGradient(0f to ground.copy(alpha = 0f), 1f to ground.copy(alpha = VeilAlpha),
        startY = bar - ramp, endY = bar))
}

internal const val PictureFadeMillis = 200

/** Where a page's texts and card are, in px from the page's start side and top; empty until they are laid out. */
internal data class PageLayout(val name: Rect = Rect.Zero, val place: Rect = Rect.Zero, val card: Rect = Rect.Zero)

/**
 * Saturn's rings in planet radii, measured from its picture: the half-axes of their outer edge and the angle they
 * rise by towards the end side.
 */
private const val RingLength = 2.27f
private const val RingDepth = .635f
private const val RingRise = 20.5f * PI.toFloat() / 180f

/**
 * A planet's centre and radius in px, from the page's start side. [start] and [end] are how far it reaches with its
 * glow or rings; [startAt] and [endAt] are the edges of the solid planet and rings on one line of the screen.
 */
internal class PlanetPlace(val centre: Offset, val radius: Float, planet: Planet) {
    val rings = planet.discScale > 1f
    private val reach = radius * if (rings) planet.discScale else 1.17f
    val start = centre.x - reach
    val end = centre.x + reach

    /** The planet's first px on the line [y], or positive infinity where the line misses it. */
    fun startAt(y: Float): Float = centre.x - across(centre.y - y)

    /** The planet's last px on the line [y], or negative infinity where the line misses it. */
    fun endAt(y: Float): Float = centre.x + across(y - centre.y)

    /** From the centre to the end side's edge, [down] px below it. The shape is the same turned by half a circle. */
    private fun across(down: Float): Float {
        val y = down / radius
        val disc = if (abs(y) < 1f) sqrt(1f - y * y) else Float.NEGATIVE_INFINITY
        if (!rings) return disc * radius
        val along = cos(RingRise); val up = sin(RingRise)
        val a = 1f / (RingLength * RingLength); val b = 1f / (RingDepth * RingDepth)
        val xx = along * along * a + up * up * b
        val xy = along * up * (b - a)
        val yy = up * up * a + along * along * b
        val root = xy * y * (xy * y) - xx * (yy * y * y - 1f)
        val ring = if (root >= 0f) (-xy * y + sqrt(root)) / xx else Float.NEGATIVE_INFINITY
        return max(disc, ring) * radius
    }
}

/**
 * The planets behind the pager's pages, whole and in one scene. A swipe moves the two it is between together, by just
 * enough that the one leaves the screen as the other arrives and they never touch ([planetTravel]). All of it is read
 * while drawing: a swipe recomposes nothing. [beside] is the layout with the text at the planet's side.
 */
@Composable
internal fun PlanetStage(pager: PagerState, dark: Boolean, zoom: () -> Float, reduceMotion: Boolean, beside: Boolean, bottomBar: Float,
                         barWidth: Float, modifier: Modifier, layout: (Planet) -> PageLayout) {
    val current by remember(pager) { derivedStateOf { pager.currentPage } }
    val stars = remember { starField(41) }
    val shown = (current - 1..current + 1).filter { it in Planet.entries.indices }.map { page ->
        key(page) { page to arrivingPicture(Planet.entries[page].picture(dark)) }
    }
    Canvas(modifier) {
        drawRect(planetGround(dark))
        if (dark) drawStars(stars)
        val position = pager.currentPage + pager.currentPageOffsetFraction
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun placeOf(planet: Planet) = planetPlace(planet, size, layout(planet), beside, bottomBar, barWidth, zoom())
        for ((page, arriving) in shown) {
            val (picture, alpha) = arriving
            val away = page - position
            if (picture == null || abs(away) >= 1f) continue
            val planet = Planet.entries[page]
            val place = placeOf(planet)
            var shift = 0f
            var opacity = alpha.value
            if (reduceMotion) opacity *= (1f - 2f * abs(away)).coerceAtLeast(0f)
            else if (away != 0f) {
                val first = floor(position).toInt()
                val other = Planet.entries.getOrNull(if (page == first) first + 1 else first)?.let(::placeOf)
                shift = away * if (other == null) size.width
                    else if (page == first) planetTravel(place, other, size.width) else planetTravel(other, place, size.width)
            }
            val x = place.centre.x + shift
            val centre = Offset(if (rtl) size.width - x else x, place.centre.y)
            // Neptune is lit from the end side. Beside the text its night side would lie under the bar and leave the glass nothing to bend.
            val mirrored = rtl != (beside && planet == Planet.Neptune)
            scale(if (mirrored) -1f else 1f, 1f, centre) { drawPlanet(planet, picture, dark, centre, place.radius, opacity) }
        }
        if (dark) drawRect(Brush.verticalGradient(0f to Dusk.copy(alpha = 0f), 1f to Dusk.copy(alpha = DuskAlpha),
            startY = size.height * .66f, endY = size.height * .86f))
        else drawBarVeil(dark, bottomBar, size.height * .16f)
    }
}

/**
 * How far two neighbours move in one page: [leaving] has then left a screen [width] px wide and [arriving] starts just
 * outside it. As both move alike, the space between them stays as it is; it is kept small, or they would race the text.
 */
internal fun planetTravel(leaving: PlanetPlace, arriving: PlanetPlace, width: Float): Float {
    var apart = maxOf(leaving.end, width - arriving.start)
    val top = min(leaving.centre.y - leaving.radius, arriving.centre.y - arriving.radius)
    val bottom = max(leaving.centre.y + leaving.radius, arriving.centre.y + arriving.radius)
    val space = max(leaving.radius, arriving.radius) * .07f
    for (line in 0..TravelLines) {
        val y = top + (bottom - top) * line / TravelLines
        val both = leaving.endAt(y) - arriving.startAt(y) + space
        if (both > apart) apart = both
    }
    return apart
}

private const val TravelLines = 64

/**
 * Where [planet] stands on a page, huge and clear of the texts. On a phone it runs behind the card and the top of the
 * tab bar; [beside] the text it leaves the card on the sky and runs behind the bar, which is [barWidth] px wide.
 */
internal fun planetPlace(planet: Planet, size: Size, layout: PageLayout, beside: Boolean, bottomBar: Float, barWidth: Float, zoom: Float): PlanetPlace {
    val (w, h) = size
    val rings = planet.discScale > 1f
    if (beside) {
        val radius = h * (if (rings) .36f else .587f)
        val y = h * (if (rings) .6f else .627f)
        // In a very wide window the planet stays over the bar instead of keeping its share of the width.
        val down = h - bottomBar - y
        val overBar = (w - barWidth) / 2f + barWidth * .15f + sqrt(max(0f, radius * radius - down * down))
        val x = max(layout.card.right + h * .021f + radius, if (rings) w * .72f else min(w * .708f, overBar))
        // The edge beside the text stays where it is at every zoom, and Saturn, zoomed out, does not lift off the bar.
        return PlanetPlace(Offset(x + radius * (zoom - 1f), y + if (rings) radius * max(0f, 1f - zoom) else 0f), radius * zoom, planet)
    }
    // The lowest line a planet has to reach: a third into the tab bar.
    val bar = h - bottomBar * .67f
    val full = min(w * .9f, h * .417f)
    val top = max(h * .2f, layout.place.bottom + h * .025f)
    if (rings) {
        val radius = full * .75f * zoom
        return PlanetPlace(Offset(w * .5f, max(top + radius, bar - radius)), radius, planet)
    }
    val x = when (planet) { Planet.Neptune -> .385f; Planet.Uranus -> .55f; else -> .64f }
    // Zoomed in, the top stays under the name; zoomed out, the centre stays, so the disc still reaches the glass.
    return PlanetPlace(Offset(w * x, top + full * max(1f, zoom)), full * zoom, planet)
}

/** The picture called [name] and its opacity: whole at once from memory, faded in when it had to load. */
@Composable
private fun arrivingPicture(name: String): Pair<ImageBitmap?, Animatable<Float, *>> {
    val picture = rememberPlanetPicture(name)
    val alpha = remember(name) { Animatable(if (picture == null) 0f else 1f) }
    LaunchedEffect(alpha, picture != null) { if (picture != null) alpha.animateTo(1f, tween(PictureFadeMillis)) }
    return picture to alpha
}
