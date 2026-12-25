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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** How far a planet moves while its text moves one page. */
private const val PlanetTravel = .55f

/** Darkens the page behind the card and the bar, so their white text reads on the brightest planet. */
private val Dusk = Color(0xFF02040A)
private const val DuskAlpha = .74f

private const val PictureFadeMillis = 200

/**
 * The planets behind the pager's pages. Each page is a window onto its own planet, which moves with the swipe at
 * [PlanetTravel] of the text's speed; where two windows meet both planets fade into the ground they share, so no edge
 * shows. All of it is read while drawing: a swipe recomposes nothing. [room] is the space the text leaves for a planet.
 */
@Composable
internal fun PlanetStage(pager: PagerState, dark: Boolean, zoom: () -> Float, reduceMotion: Boolean, modifier: Modifier, room: (Planet) -> StageRoom) {
    val current by remember(pager) { derivedStateOf { pager.currentPage } }
    val stars = remember { starField(41) }
    val shown = (current - 1..current + 1).filter { it in Planet.entries.indices }.map { page ->
        key(page) { page to arrivingPicture(Planet.entries[page].picture(dark)) }
    }
    Canvas(modifier) {
        drawRect(planetGround(dark))
        if (dark) drawStars(stars)
        val position = pager.currentPage + pager.currentPageOffsetFraction
        for ((page, arriving) in shown) {
            val (picture, alpha) = arriving
            val away = page - position
            if (picture == null || abs(away) >= 1f) continue
            val planet = Planet.entries[page]
            val (centre, radius) = planetPlace(planet, size, room(planet), zoom())
            if (reduceMotion) {
                drawPlanet(planet, picture, dark, centre, radius, alpha.value * (1f - 2f * abs(away)).coerceAtLeast(0f))
                continue
            }
            val step = (if (layoutDirection == LayoutDirection.Rtl) -away else away) * size.width
            clipRect(left = max(0f, step), right = min(size.width, step + size.width)) {
                drawPlanet(planet, picture, dark, centre + Offset(step * PlanetTravel, 0f), radius, alpha.value)
                if (step != 0f) drawSeam(planetGround(dark), step)
            }
        }
        if (dark) drawRect(Brush.verticalGradient(0f to Dusk.copy(alpha = 0f), 1f to Dusk.copy(alpha = DuskAlpha),
            startY = size.height * .66f, endY = size.height * .86f))
    }
}

/** What the page's text leaves free, in px: a planet starts below [top] and, beside the text, right of [left]. */
internal class StageRoom(val top: Float, val left: Float, val beside: Boolean)

/** [ground] over the edge where this page, moved by [step] px, meets the next one. It grows with the first 12% of a swipe. */
private fun DrawScope.drawSeam(ground: Color, step: Float) {
    val t = (min(abs(step), size.width - abs(step)) / (size.width * .12f)).coerceIn(0f, 1f)
    val clear = ground.copy(alpha = 0f)
    val shade = ground.copy(alpha = t * t * (3 - 2 * t))
    val edge = if (step > 0) step else step + size.width
    val end = edge + (if (step > 0) 1 else -1) * size.width * .42f
    drawRect(Brush.horizontalGradient(0f to shade, .12f to shade, 1f to clear, startX = edge, endX = end))
}

/** A planet's centre and radius: huge and cropped by the screen, lit side towards the text. */
internal fun planetPlace(planet: Planet, size: Size, room: StageRoom, zoom: Float): Pair<Offset, Float> {
    val (w, h) = size
    val rings = planet == Planet.Saturn
    if (room.beside) {
        val radius = h * .587f * zoom * if (rings) .56f else 1f
        val x = max(w * if (rings) .70f else .708f, room.left + h * .587f * if (rings) 1f else zoom)
        return Offset(x, h * if (rings) .46f else .627f) to radius
    }
    val full = min(w * .9f, h * .417f)
    val top = max(h * .2f, room.top)
    if (rings) return Offset(w * .5f, top + full * .8f) to full * .52f * zoom
    val x = when (planet) { Planet.Neptune -> .385f; Planet.Uranus -> .55f; else -> .64f }
    return Offset(w * x, top + full * zoom) to full * zoom
}

/** The picture called [name] and its opacity: whole at once from memory, faded in when it had to load. */
@Composable
private fun arrivingPicture(name: String): Pair<ImageBitmap?, Animatable<Float, *>> {
    val picture = rememberPlanetPicture(name)
    val alpha = remember(name) { Animatable(if (picture == null) 0f else 1f) }
    LaunchedEffect(alpha, picture != null) { if (picture != null) alpha.animateTo(1f, tween(PictureFadeMillis)) }
    return picture to alpha
}
