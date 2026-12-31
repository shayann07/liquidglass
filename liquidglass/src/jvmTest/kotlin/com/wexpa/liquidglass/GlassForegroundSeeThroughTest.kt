package com.wexpa.liquidglass

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import java.io.File
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The side content takes on see-through glass, which blurs nothing: where a picture under it is dark in one part and bright in
 * another and neither colour reads on both, the one that reads on most of it, without flicker while the picture moves.
 */
class GlassForegroundSeeThroughTest {
    private fun places(bright: Int) = FloatArray(100) { if (it < 100 - bright) .086f else .555f }

    private fun levels(places: FloatArray, seeThrough: Boolean): GlassInkLevels {
        val sorted = places.sortedArray()
        val ends = GlassInkLevels(sorted[(sorted.lastIndex * .1f).roundToInt()], sorted[(sorted.lastIndex * .9f).roundToInt()])
        return if (seeThrough) ends.copy(typical = typicalLevel(sorted)) else ends
    }

    /** The "Focus" tile over Earth in the light appearance: dark sea with sand at one end. Black had 2.7 on the sea, white 7.7. */
    @Test fun aSmallBrightPartDoesNotKeepBlackOnADarkTile() {
        for (dark in listOf(true, false)) assertTrue(GlassInkChoice(dark).judge(levels(places(15), seeThrough = true), 0), "theme dark $dark")
        assertTrue(!GlassInkChoice(themeDark = false).judge(levels(places(15), seeThrough = false), 0), "blurred glass is as before")
        assertTrue(!GlassInkChoice(themeDark = true).judge(levels(places(80), seeThrough = true), 0), "mostly bright takes black")
    }

    /**
     * The "Music" tile over Earth in the light appearance: sea and forest, about as good for black as for white over the whole tile. A tile is dark in both
     * appearances and keeps white unless black is clearly better.
     */
    @Test fun whereNeitherIsClearlyBetterASeeThroughDarkTileKeepsWhite() {
        val ground = GlassInkGround(GlassStyle.controlCenterTile(), LiquidGlassState(Color.Black, 0f, 0f, 0f, 1f), false)
        assertTrue(ground.startsLight)
        assertTrue(GlassInkChoice(false, ground.startsLight).judge(GlassInkLevels(.13f, .30f, typical = .19f), 0))
        assertTrue(!GlassInkGround(GlassStyle.controlCenterTile(active = true), ground.state, false).startsLight)
    }

    /** Where a colour reads on the worst part, the typical level changes nothing: every pair of ends, every typical level between. */
    @Test fun whereOneColourReadsNothingChanges() {
        val grey = (0..255 step 5).map { Color(it, it, it).luminance() }
        for (low in grey) for (high in grey.filter { it >= low }) {
            val plain = GlassInkLevels(low, high)
            if (plain.reach(true) < GlassInkChoice.Readable && plain.reach(false) < GlassInkChoice.Readable) continue
            for (typical in grey.filter { it in low..high }) for (dark in listOf(true, false)) for (white in listOf(true, false)) {
                val with = GlassInkChoice(dark, white, keeps = true)
                val without = GlassInkChoice(dark, white, keeps = true)
                repeat(3) { assertEquals(without.judge(plain, it * 1000L), with.judge(plain.copy(typical = typical), it * 1000L), "$low $high $typical") }
            }
        }
    }

    /** One tone is its own typical level, and half dark, half bright takes the better of the two. */
    @Test fun theTypicalLevel() {
        assertEquals(.3f, typicalLevel(FloatArray(9) { .3f }), 1e-4f)
        val half = levels(places(50), seeThrough = true)
        assertTrue(half.score(false) > half.score(true), "black ${half.score(false)}, white ${half.score(true)}")
    }

    /** A bright part creeping over the tile and back, a place at a time and with noise: one change each way. */
    @Test fun aHardEdgeScrollingUnderATileChangesTheColourOnceEachWay() {
        val random = Random(3)
        for (dark in listOf(true, false)) {
            val choice = GlassInkChoice(dark)
            var now = 0L
            fun sweep(shares: IntProgression): Int {
                var changes = 0
                for (share in shares) repeat(3) {
                    now += 250
                    val was = choice.white
                    if (choice.judge(levels(places((share + random.nextInt(-2, 3)).coerceIn(0, 100)), seeThrough = true), now) != was) changes++
                }
                return changes
            }
            sweep(0..0)
            assertEquals(1, sweep(0..100), "theme dark $dark, brighter")
            assertEquals(1, sweep(100 downTo 0), "theme dark $dark, darker")
        }
    }

    /** The planet pictures scrolled under the "Focus" tile there and back: changes are counted, with and without the typical level, and none at rest. */
    @Test fun aScrolledPictureDoesNotMakeTheColourFlicker() {
        for (planet in listOf("earth", "saturn", "uranus")) for (dark in listOf(true, false)) {
            val tall = picture(planet, dark)
            val ground = GlassInkGround(GlassStyle.controlCenterTile(), LiquidGlassState(Color.Black, 0f, 0f, 0f, 1f), dark)
            val tile = ground.viewAt(Rect(600f, 96f, 1008f, 312f), Size(1080f, 720f), Density(3f))
            val seen = (0..90).map { row -> assertNotNull(GlassPagePixels(tall.copyOfRange(row * 135, (row + 90) * 135), 135, 90, 8f).levelsUnder(tile)) }
            /** How often the colour changes along [path], a step every quarter of a second; it must rest where the picture does. */
            fun changes(path: List<GlassInkLevels>): Int {
                val choice = GlassInkChoice(dark)
                choice.judge(path.first(), 0)
                var changes = 0
                path.forEachIndexed { i, levels -> val was = choice.white; if (choice.judge(levels, (i + 1) * 250L) != was) changes++ }
                repeat(8) { choice.judge(path.last(), 100_000 + it * 250L) }
                val settled = choice.white
                repeat(20) { assertEquals(settled, choice.judge(path.last(), 200_000 + it * 250L), "$planet: changes at rest") }
                return changes
            }
            val path = seen + seen.reversed()
            val before = changes(path.map { GlassInkLevels(it.low, it.high) })
            val after = changes(path)
            println("SCROLL $planet ${if (dark) "dark" else "light"}: $before changes before, $after after")
            assertTrue(after <= MostChanges, "$planet ${if (dark) "dark" else "light"}: $after changes, $before before")
        }
    }

    /** [planet]'s picture over two heights of a 1080 by 720 page, an eighth as large, as the page is read. */
    private fun picture(planet: String, dark: Boolean): IntArray {
        val file = File("../docs/assets/planets/$planet-${if (dark) "dark" else "light"}.webp")
        val image = org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
        val scene = ImageComposeScene(1080, 1440, Density(3f)) { Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        val full = try { GlassLabScene.pixelsOf(scene.render(0)) } finally { scene.close() }
        return IntArray(135 * 180) { at ->
            fun mean(shift: Int): Int {
                var sum = 0
                for (y in 0 until 8) for (x in 0 until 8) sum += full[(at / 135 * 8 + y) * 1080 + at % 135 * 8 + x] shr shift and 255
                return (sum / 64f).roundToInt()
            }
            (255 shl 24) or (mean(16) shl 16) or (mean(8) shl 8) or mean(0)
        }
    }

    private companion object {
        /** There and back past a planet: a change each way for its dark side and its bright side. A chosen bound, not a measured one. */
        const val MostChanges = 4
    }
}
