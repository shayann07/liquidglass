package com.wexpa.liquidglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlin.random.Random

/** A moon worth a row: its name and its mean diameter in kilometres. */
@Immutable
data class Moon(val name: String, val diameterKm: Int)

/**
 * One planet of the demo apps. The figures are real (NASA's planetary fact sheets); the pictures are
 * our own renders, not photographs. [discScale] is the picture's half-width in planet radii: 1 for a
 * bare disc, more where rings reach past it.
 */
@Immutable
enum class Planet(
    val title: String,
    val place: String,
    val highlight: String,
    val detail: String,
    val diameterKm: Int,
    val year: String,
    val day: String,
    val accentDark: Color,
    val accentLight: Color,
    val glow: Color,
    val moons: List<Moon> = emptyList(),
    val discScale: Float = 1f,
) {
    Mercury("Mercury", "First from the Sun", "Caloris Basin", "A crater 1,550 km across",
        4_879, "88 days", "176 days", Color(0xFFE6D3BF), Color(0xFF6B5542), Color(0xFFBFB6AC)),
    Venus("Venus", "Second from the Sun", "The hottest planet", "About 465 °C, day and night",
        12_104, "225 days", "117 days", Color(0xFFFFD27A), Color(0xFF855300), Color(0xFFF5D08A)),
    Earth("Earth", "Third from the Sun", "The blue one", "Water covers 71% of it",
        12_756, "365 days", "24 hours", Color(0xFF9BD4FF), Color(0xFF005E9C), Color(0xFF6FB8F2),
        listOf(Moon("Moon", 3_475))),
    Mars("Mars", "Fourth from the Sun", "Olympus Mons", "A volcano about 22 km high",
        6_792, "687 days", "24.7 hours", Color(0xFFFFB08A), Color(0xFF9A3B12), Color(0xFFE8945F),
        listOf(Moon("Phobos", 22), Moon("Deimos", 12))),
    Jupiter("Jupiter", "Fifth from the Sun", "Great Red Spot", "A storm wider than Earth",
        142_984, "11.9 years", "9.9 hours", Color(0xFFFFB574), Color(0xFF944300), Color(0xFFF3B577),
        listOf(Moon("Io", 3_643), Moon("Europa", 3_122), Moon("Ganymede", 5_268), Moon("Callisto", 4_821))),
    Saturn("Saturn", "Sixth from the Sun", "The rings", "Mostly ice, often 10 m thin",
        120_536, "29.4 years", "10.7 hours", Color(0xFFF7DDA6), Color(0xFF7A5710), Color(0xFFEBCF97),
        listOf(Moon("Titan", 5_150), Moon("Rhea", 1_527), Moon("Iapetus", 1_469), Moon("Enceladus", 504)), discScale = 2.36f),
    Uranus("Uranus", "Seventh from the Sun", "Rolls on its side", "Its axis leans 98 degrees",
        51_118, "84 years", "17.2 hours", Color(0xFF9BEFEA), Color(0xFF00707A), Color(0xFFA9EDE8),
        listOf(Moon("Titania", 1_578), Moon("Oberon", 1_523))),
    Neptune("Neptune", "Eighth from the Sun", "Great Dark Spot", "Seen by Voyager 2 in 1989",
        49_528, "165 years", "16.1 hours", Color(0xFF8FD0FF), Color(0xFF0B4FB3), Color(0xFF6DB6F5),
        listOf(Moon("Triton", 2_707)));

    fun accent(dark: Boolean): Color = if (dark) accentDark else accentLight

    /** The picture's file name in `assets/planets`, without its extension. */
    fun picture(dark: Boolean): String = "${name.lowercase()}-${if (dark) "dark" else "light"}"
}

/** Space, or the pale studio ground the light theme sets a planet on. */
fun planetGround(dark: Boolean): Color = if (dark) Color(0xFF020309) else Color(0xFFDBE3E6)

/**
 * Loads a picture from `assets/planets` by [Planet.picture]. Each app supplies its own, because a shared
 * Kotlin source folder carries no resources: Android reads its assets, the desktop its class path and
 * the web page fetches the file.
 */
fun interface PlanetPictures {
    suspend fun load(name: String): ImageBitmap
}

val LocalPlanetPictures = staticCompositionLocalOf<PlanetPictures> { error("Provide LocalPlanetPictures in the app's entry point") }

/**
 * A planet over its ground: stars and glow in the dark theme, a plain pale ground in the light one.
 * [place] gives the planet's centre and radius in px for the current size and is read while drawing, so
 * a drag, a pager or a drift moves the planet without recomposing. The ground shows while the picture loads.
 */
@Composable
fun PlanetScene(planet: Planet, dark: Boolean, modifier: Modifier = Modifier, place: (Size) -> Pair<Offset, Float>) {
    val pictures = LocalPlanetPictures.current
    val picture by produceState<ImageBitmap?>(null, planet, dark, pictures) { value = pictures.load(planet.picture(dark)) }
    val stars = remember(planet) { Random(planet.ordinal + 41).let { r -> List(150) { Star(r.nextFloat(), r.nextFloat(), r.nextFloat()) } } }
    Canvas(modifier) {
        drawRect(planetGround(dark))
        val (centre, radius) = place(size)
        if (dark) { drawStars(stars); drawGlow(planet, centre, radius) }
        picture?.let { image ->
            val half = radius * planet.discScale
            drawImage(image, dstOffset = IntOffset((centre.x - half).roundToInt(), (centre.y - half).roundToInt()),
                dstSize = IntSize((half * 2).roundToInt(), (half * 2).roundToInt()), filterQuality = FilterQuality.High)
        }
    }
}

private class Star(val x: Float, val y: Float, val weight: Float)

private fun DrawScope.drawStars(stars: List<Star>) = stars.forEach { s ->
    drawCircle(Color.White, (.35f + s.weight * s.weight * .75f) * density, Offset(s.x * size.width, s.y * size.height),
        alpha = .12f + .5f * s.weight * s.weight * s.weight)
}

/** The lit side's atmosphere: up and to the left, as every picture is lit (Neptune's is mirrored). */
private fun DrawScope.drawGlow(planet: Planet, centre: Offset, radius: Float) {
    val side = if (planet == Planet.Neptune) 1f else -1f
    val c = centre + Offset(side * radius * .035f, -radius * .035f)
    val reach = radius * 1.13f
    drawCircle(Brush.radialGradient(
        .86f to planet.glow.copy(alpha = .55f), .90f to planet.glow.copy(alpha = .20f), 1f to Color.Transparent,
        center = c, radius = reach), reach, c)
}
