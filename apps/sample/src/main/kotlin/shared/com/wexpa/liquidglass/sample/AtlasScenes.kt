package com.wexpa.liquidglass.sample

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Motion of the Atlas screen, by name. */
internal object AtlasMotion {
    /** A planet arriving, or going back to its place after a short swipe. */
    val Arrive: AnimationSpec<Float> = spring(dampingRatio = 1f, stiffness = 160f)
    /** The same change with Reduce Motion: a fade in place. */
    val Fade: AnimationSpec<Float> = tween(180)
    /** The card catching up with the finger; the lag is what stretches its glass. */
    val Follow: AnimationSpec<Offset> = spring(dampingRatio = .8f, stiffness = 700f)
    /** Seconds between two steps of the drift. It moves a few pixels a second, so half the frames are enough. */
    const val DriftStep = 1f / 31f
}

/**
 * Which planet is on the page and how far it is from its place. [shift] is in pages and is read while
 * drawing, so neither a swipe nor an arrival recomposes. [selected] changes at once; [leaving] is the
 * planet it replaces, kept until the new one has arrived.
 */
@Stable
internal class PlanetCarousel(initial: Planet) {
    var selected by mutableStateOf(initial)
        private set
    var leaving by mutableStateOf<Planet?>(null)
        private set
    private var leavingSlot by mutableIntStateOf(0)
    var shift by mutableFloatStateOf(0f)
        private set
    /** The arriving planet's opacity: below 1 only with Reduce Motion, over the planet it replaces. */
    var fade by mutableFloatStateOf(1f)
        private set
    private var running: Job? = null

    /** The planets to have ready, with their page beside the selected one, the selected planet last (on top). */
    val shown: List<Pair<Planet, Int>> get() {
        val all = Planet.entries
        val gone = leaving
        val sides = listOf(-1, 1).mapNotNull { side ->
            if (gone != null && leavingSlot == side) gone to side else all.getOrNull(selected.ordinal + side)?.let { it to side }
        }
        val under = if (gone != null && leavingSlot == 0) listOf(gone to 0) else emptyList()
        return (sides + under).filter { it.first != selected }.distinctBy { it.first } + (selected to 0)
    }

    fun choose(planet: Planet, scope: CoroutineScope, moving: Boolean) {
        if (planet == selected) return
        running?.cancel()
        val towards = (planet.ordinal - selected.ordinal).sign
        leaving = selected
        leavingSlot = if (moving) -towards else 0
        selected = planet
        shift = if (moving) shift + towards else 0f
        fade = if (moving) 1f else 0f
        running = scope.launch {
            if (moving) animate(shift, 0f, animationSpec = AtlasMotion.Arrive) { v, _ -> shift = v }
            else animate(0f, 1f, animationSpec = AtlasMotion.Fade) { v, _ -> fade = v }
            leaving = null
        }
    }

    fun step(by: Int, scope: CoroutineScope, moving: Boolean) {
        Planet.entries.getOrNull(selected.ordinal + by)?.let { choose(it, scope, moving) }
    }

    fun drag(pages: Float) {
        running?.cancel()
        fade = 1f
        val beyond = Planet.entries.getOrNull(selected.ordinal - (shift + pages).sign.toInt()) == null
        shift += if (beyond) pages * .3f else pages
    }

    /** Ends a swipe: [projected] is where it would coast to, in pages. */
    fun release(projected: Float, scope: CoroutineScope, moving: Boolean) {
        val by = if (projected < -.12f) 1 else if (projected > .12f) -1 else 0
        if (Planet.entries.getOrNull(selected.ordinal + by) != null && by != 0) { step(by, scope, moving); return }
        running = scope.launch {
            if (moving) animate(shift, 0f, animationSpec = AtlasMotion.Arrive) { v, _ -> shift = v } else shift = 0f
            leaving = null
        }
    }
}

/** Seconds of drift, and where the Type and Lines scenes have been dragged to. Read only while drawing. */
@Stable
internal class AtlasDrift(typeAt: Float) {
    var seconds by mutableFloatStateOf(0f)
    /** The Type page's position in planets: 4.5 is half way through Jupiter's lines. */
    var typeAt by mutableFloatStateOf(typeAt)
    var linesPan by mutableStateOf(Offset.Zero)
}

/** What a scene is drawn in: the ground and the ink, which are the same in every scene. */
@Immutable
internal class AtlasInk(val dark: Boolean) {
    val ground = planetGround(dark)
    val ink = if (dark) Color.White else Color(0xFF0C2A2E)
    val quiet = ink.copy(alpha = .86f)
    /** Quieter than [ink] on glass, whose ground is never as plain as the page's. */
    val onGlass = ink.copy(alpha = .94f)

    /** The planet's accent; a touch darker in the light theme, where Uranus's own is 4.49:1 on the ground. */
    fun accent(planet: Planet): Color = if (dark) planet.accentDark else lerp(planet.accentLight, ink, .06f)
}

/** One huge planet, cropped by the window, with room beside or above it for its name. */
@Composable
internal fun PlanetsBackdrop(carousel: PlanetCarousel, drift: AtlasDrift, ink: AtlasInk, place: (Planet, Size) -> Pair<Offset, Float>) {
    Sky(drift, ink)
    for ((planet, slot) in carousel.shown) key(planet) {
        val loaded = rememberPlanetPicture(planet.picture(ink.dark))
        // The other theme's picture stays until this one has loaded, or the planet would blink out.
        val last = remember { arrayOfNulls<Pair<ImageBitmap, Boolean>>(1) }
        if (loaded != null) last[0] = loaded to ink.dark
        val picture = last[0]
        Canvas(Modifier.fillMaxSize()) {
            val (image, dark) = picture ?: return@Canvas
            val page = carousel.shift + slot
            val alpha = if (slot == 0 && planet == carousel.selected) carousel.fade else 1f
            if (page <= -1f || page >= 1f || alpha == 0f) return@Canvas
            val (home, radius) = place(planet, size)
            val t = drift.seconds
            val centre = home + Offset(page * size.width * PageWidth + radius * .035f * sin(t * .13f), radius * .02f * sin(t * .09f))
            // drawPlanet places a picture on whole pixels, which a drift this slow would show as steps.
            val whole = Offset(floor(centre.x), floor(centre.y))
            translate(centre.x - whole.x, centre.y - whole.y) { drawPlanet(planet, image, dark, whole, radius, alpha) }
        }
    }
}

/** A page is wider than the window, so that a planet is out of sight before the next page's place. */
internal const val PageWidth = 1.5f

@Composable
private fun Sky(drift: AtlasDrift, ink: AtlasInk) {
    val stars = remember { starField(41) }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(ink.ground)
        if (ink.dark) drawStars(stars)
    }
}

/**
 * The bottom of the page fades to the ground between [from] and [to], so that what is written on the card
 * and the bar can be read over any planet.
 */
internal fun DrawScope.drawFade(ink: AtlasInk, strength: Float, from: Float, to: Float) {
    drawRect(Brush.verticalGradient(listOf(ink.ground.copy(alpha = 0f), ink.ground.copy(alpha = strength)), startY = from, endY = to))
}

/** Clears the Lines drawing from behind the page's text: up to [until] from the start, or from the top when [above]. */
internal fun DrawScope.drawClearing(ink: AtlasInk, until: Float, above: Boolean) {
    val colours = listOf(ink.ground.copy(alpha = .88f), ink.ground.copy(alpha = 0f))
    val end = until + 72.dp.toPx()
    drawRect(if (above) Brush.verticalGradient(colours, until, end) else Brush.horizontalGradient(colours, until, end))
}

/** "142,984" */
internal fun grouped(value: Int): String = value.toString().reversed().chunked(3).joinToString(",").reversed()

/** The Type scene's paragraph about a planet, all of it from [Planet]. */
internal fun Planet.sentence(): String =
    "$place, ${grouped(diameterKm)} km across. A day lasts $day and a year $year."

/** The planets' names in letters as wide as the page allows, each with its line, passing slowly upwards. */
@Composable
internal fun TypeBackdrop(selected: Planet, drift: AtlasDrift, ink: AtlasInk, width: Dp, margin: Dp, letters: Dp, top: Float, sentence: Dp) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val large = width >= 720.dp
    val stanzas = remember(measurer, density, width, letters, sentence) {
        with(density) {
            // Sized by the page, not by the reader's text size: these letters are the picture.
            val name = TextStyle(fontSize = letters.toSp(), fontWeight = FontWeight.SemiBold, letterSpacing = (-.03f).em)
            val line = TextStyle(fontSize = if (large) 28.sp else 19.sp, lineHeight = if (large) 38.sp else 27.sp)
            Planet.entries.map { planet ->
                Stanza(measurer.measure(planet.title, name, softWrap = false, maxLines = 1),
                    measurer.measure(planet.sentence(), line, constraints = Constraints(maxWidth = sentence.roundToPx().coerceAtLeast(1))),
                    (if (large) 72.dp else 48.dp).toPx())
            }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(ink.ground)
        val left = margin.toPx()
        val count = stanzas.size
        val first = floor(drift.typeAt).toInt()
        var index = first
        var y = size.height * top - (drift.typeAt - first) * stanzas[first.mod(count)].height
        while (y > 0f) { index--; y -= stanzas[index.mod(count)].height }
        while (y < size.height) {
            val planet = Planet.entries[index.mod(count)]
            val stanza = stanzas[index.mod(count)]
            drawText(stanza.name, if (planet == selected) ink.accent(planet) else ink.ink, Offset(left - stanza.name.size.height * .03f, y))
            drawText(stanza.line, ink.quiet, Offset(left, y + stanza.name.size.height))
            y += stanza.height
            index++
        }
    }
}

private class Stanza(val name: TextLayoutResult, val line: TextLayoutResult, gap: Float) {
    val height = name.size.height + line.size.height + gap
}

/** A planet's year in Earth years, read from [Planet.year]. */
internal val Planet.yearInYears: Float get() = year.substringBefore(' ').toFloat() / if (year.endsWith("days")) 365.25f else 1f

/** Mean distance from the Sun in Earth's distances, from the year by Kepler's third law. */
internal val Planet.distance: Float get() = yearInYears.pow(2f / 3f)

/** Where the Lines scene puts the Sun, and its scale in dp for one of Earth's distances. */
@Immutable
internal class OrbitPlan(val sunX: Float, val sunY: Float, val unit: Dp)

/**
 * The eight orbits as circles, their distances to one scale, on a ruled protractor. Each planet goes round
 * at its own rate, an Earth year in a minute. Where each one starts is composed, not a date. The page's own text
 * ends at [textEnd] (see [drawClearing]); a planet's name fades as it comes near, rather than half showing through.
 */
@Composable
internal fun LinesBackdrop(selected: Planet, drift: AtlasDrift, ink: AtlasInk, plan: OrbitPlan, textEnd: Dp, above: Boolean) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val names = remember(measurer, density) {
        // The drawing does not grow with the reader's text size, so its names stop where they would meet each other.
        val size = 13.sp * (minOf(density.fontScale, 1.3f) / density.fontScale)
        Planet.entries.map { measurer.measure(it.title, TextStyle(fontSize = size, fontWeight = FontWeight.Medium)) }
    }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(ink.ground)
        val sun = Offset(size.width * plan.sunX, size.height * plan.sunY) + drift.linesPan
        val unit = plan.unit.toPx()
        fun at(angle: Float, radius: Float) = sun + Offset(cos(angle), sin(angle)) * radius
        val hair = 1.dp.toPx()
        // The rules start outside the four inner orbits, where they would run together.
        val from = unit * 3.2f
        val to = size.width + size.height
        for (degree in 0 until 360 step 5) {
            val angle = degree * PI.toFloat() / 180f
            val strong = degree % 30 == 0
            drawLine(ink.ink.copy(alpha = if (strong) .30f else .12f), at(angle, from), at(angle, to), hair)
        }
        val ruled = Planet.Uranus.distance * unit
        for (degree in 0 until 360) {
            val angle = degree * PI.toFloat() / 180f
            val length = if (degree % 10 == 0) 12.dp else if (degree % 5 == 0) 8.dp else 4.dp
            drawLine(ink.ink.copy(alpha = .5f), at(angle, ruled), at(angle, ruled + length.toPx()), hair)
        }
        for (planet in Planet.entries) {
            val chosen = planet == selected
            drawCircle(if (chosen) ink.accent(planet) else ink.ink.copy(alpha = .55f), planet.distance * unit, sun,
                style = Stroke(if (chosen) 2.5.dp.toPx() else 1.25.dp.toPx()))
        }
        drawCircle(ink.ink, 2.5.dp.toPx(), sun)
        for (planet in Planet.entries) {
            val chosen = planet == selected
            val turn = drift.seconds / (60f * planet.yearInYears)
            val spot = at(-(planet.ordinal * .381966f + .06f + turn) * 2f * PI.toFloat(), planet.distance * unit)
            val outer = planet >= Planet.Jupiter
            val colour = if (chosen) ink.accent(planet) else ink.ink
            val r = (if (outer) 6.dp else 2.dp).toPx() * if (chosen) 1.3f else 1f
            drawCircle(ink.ground, r + 3.dp.toPx(), spot)
            drawCircle(colour, r, spot)
            // The inner planets' names would lie on top of one another; the chosen one is always named.
            val clear = (((if (above) spot.y else spot.x) - textEnd.toPx()) / 72.dp.toPx() * 2f - 1f).coerceIn(0f, 1f)
            if ((outer || chosen) && clear > 0f) {
                val name = names[planet.ordinal]
                val gap = r + 8.dp.toPx()
                // On the other side of its planet where the page would cut it off.
                val fits = spot.x + gap + name.size.width < size.width - 8.dp.toPx()
                val corner = spot + Offset(if (fits) gap else -gap - name.size.width, -name.size.height / 2f)
                drawRect(ink.ground, corner - Offset(3.dp.toPx(), 0f), Size(name.size.width + 6.dp.toPx(), name.size.height.toFloat()))
                drawText(name, colour, corner, alpha = clear)
            }
        }
    }
}
