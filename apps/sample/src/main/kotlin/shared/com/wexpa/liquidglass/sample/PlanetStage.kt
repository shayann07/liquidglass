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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Darkens the page behind the card and the bar, so their white text reads on the brightest planet. */
private val Dusk = Color(0xFF02040A)
private const val DuskAlpha = .74f

private const val PictureFadeMillis = 200

/** Where a page's texts and card are, in px from the page's start side and top; empty until they are laid out. */
internal data class PageLayout(val name: Rect = Rect.Zero, val place: Rect = Rect.Zero, val card: Rect = Rect.Zero)

/** A planet's centre and radius in px, from the page's start side. [start] and [end] are how far it reaches, with its glow or rings. */
internal class PlanetPlace(val centre: Offset, val radius: Float, planet: Planet) {
    private val reach = radius * if (planet.discScale > 1f) planet.discScale else 1.17f
    val start = centre.x - reach
    val end = centre.x + reach
}

/**
 * The planets behind the pager's pages, whole and in one scene. A swipe moves the two it is between together, by just
 * enough that the one leaves the screen as the other arrives and they never touch ([planetTravel]). All of it is read
 * while drawing: a swipe recomposes nothing. [beside] is the layout with the text at the planet's side.
 */
@Composable
internal fun PlanetStage(pager: PagerState, dark: Boolean, zoom: () -> Float, reduceMotion: Boolean, beside: Boolean, bottomBar: Float,
                         modifier: Modifier, layout: (Planet) -> PageLayout) {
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
        fun placeOf(planet: Planet) = planetPlace(planet, size, layout(planet), beside, bottomBar, zoom())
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
            // Every picture but Neptune's is lit from the left. Beside the text the lit side faces the card; right to left mirrors it all.
            val mirrored = rtl != (beside && planet == Planet.Neptune)
            scale(if (mirrored) -1f else 1f, 1f, centre) { drawPlanet(planet, picture, dark, centre, place.radius, opacity) }
        }
        if (dark) drawRect(Brush.verticalGradient(0f to Dusk.copy(alpha = 0f), 1f to Dusk.copy(alpha = DuskAlpha),
            startY = size.height * .66f, endY = size.height * .86f))
    }
}

/**
 * How far two neighbours move in one page: [leaving] has then left a screen [width] px wide, [arriving] starts just
 * outside it, and as both move alike the space between them never closes.
 */
internal fun planetTravel(leaving: PlanetPlace, arriving: PlanetPlace, width: Float): Float =
    maxOf(leaving.end, width - arriving.start, leaving.end - arriving.start)

/**
 * Where [planet] stands on a page: huge, clear of the name, and running behind the card and the top of the tab bar,
 * because the glass there needs something to bend.
 */
internal fun planetPlace(planet: Planet, size: Size, layout: PageLayout, beside: Boolean, bottomBar: Float, zoom: Float): PlanetPlace {
    val (w, h) = size
    val rings = planet.discScale > 1f
    val card = layout.card
    // The lowest line a planet has to reach: a third into the tab bar.
    val bar = h - bottomBar * .67f
    if (beside) {
        if (rings) {
            // The rings' near tip lies 2.12 radii towards the card and .87 below the centre: put it behind the card.
            val tip = card.left + card.width * .3f
            val radius = max(h * .36f, min((w - tip) / 4.3f, h * .42f)) * zoom
            return PlanetPlace(Offset(tip + radius * 2.12f, max(card.center.y - radius * .72f, bar - radius)), radius, planet)
        }
        // The disc's edge passes behind the last two fifths of the card.
        val edge = card.right - card.width * .4f
        val radius = max(h * .62f, min((w * .97f - edge) / 2f, h * .8f)) * zoom
        val x = edge + radius
        fun below(text: Rect): Float {
            val across = x - text.right - h * .02f
            return if (across >= radius) 0f else text.bottom + sqrt(radius * radius - max(across, 0f) * across)
        }
        return PlanetPlace(Offset(x, maxOf(card.center.y, below(layout.name), below(layout.place))), radius, planet)
    }
    val full = min(w * .9f, h * .417f)
    val top = max(h * .2f, layout.place.bottom + h * .025f)
    if (rings) {
        val radius = full * .75f * zoom
        return PlanetPlace(Offset(w * .5f, max(top + radius, bar - full * .75f)), radius, planet)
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
