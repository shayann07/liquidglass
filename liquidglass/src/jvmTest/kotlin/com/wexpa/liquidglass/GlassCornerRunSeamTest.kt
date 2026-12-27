package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Where a straight edge meets a round corner on glass that is not a capsule: a dialog, a sheet, a menu, a card
 * (`review/atlas/dialog-corner-seam-2026-12-26`).
 *
 * Read as source coordinates ([GlassSourceField]: no light, contour, tint or blur), so a step here is a step in what the
 * glass bends and nothing else.
 */
class GlassCornerRunSeamTest {
    init { startTestGraphics() }

    private val pad = 8

    /** A 312 x 204 dp dialog with the default 34 dp corners at 3 px per dp, as on the Pixel 7 at 480 dpi. */
    private val width = 936
    private val height = 612
    private val radius = 102f

    private fun field(
        kind: GlassSourceField.Kind = GlassSourceField.Kind.PANEL, w: Int = width, h: Int = height,
        radii: FloatArray = FloatArray(4) { radius }, restMap: Float = 1f, lens: Float = radii.max(),
    ) = GlassSourceField.render(kind, w, h, pad, radii, GlassMaterial.BEVEL_RATIO * lens, restMap = restMap)

    /** Depths under the edge, in px: the rim band, where the corner looks deepest into the glass, and the rest of the lens. */
    private val depths = intArrayOf(2, 3, 5, 8, 12, 20, 30, 45)

    /** The most the sampled row moves from one px to the next along the top edge, up to where the corner begins. */
    private fun stepAlongTop(f: GlassSourceField.Field, cornerAt: Float): Float {
        var worst = 0f
        for (d in depths) for (x in pad + f.width / 2 until (pad + f.width - cornerAt).toInt() - 1) {
            worst = max(worst, abs(f.sy[f.index(x + 1, pad + d)] - f.sy[f.index(x, pad + d)]))
        }
        return worst
    }

    /** The same down the right edge, over its whole length between [top] and [bottom]. */
    private fun stepDownRight(f: GlassSourceField.Field, top: Float, bottom: Float): Float {
        var worst = 0f
        for (d in depths) for (y in (pad + top).toInt() + 1 until (pad + f.height - bottom).toInt() - 1) {
            val x = pad + f.width - 1 - d
            worst = max(worst, abs(f.sx[f.index(x, y + 1)] - f.sx[f.index(x, y)]))
        }
        return worst
    }

    /**
     * At the rim the corner shows content 1.41 W inside the edge and the straight edge shows what is under it: 0.8 radii
     * apart. Handed over in a fifth of a radius that is 5 px sideways per px, which is drawn as a line across the glass.
     * [gate] lets no line of the page tilt much past 45 degrees on its way between the two.
     */
    private val gate = 1.5f

    @Test fun aDialogsStraightEdgesRunIntoItsCornersWithoutAStep() {
        for (kind in listOf(GlassSourceField.Kind.PANEL, GlassSourceField.Kind.CONTENT, GlassSourceField.Kind.CONTAINER)) {
            val f = field(kind)
            val top = stepAlongTop(f, radius)
            val side = stepDownRight(f, radius, radius)
            println("$kind dialog: worst step ${"%.2f".format(top)} px/px along the top, ${"%.2f".format(side)} down the side")
            assertTrue(top <= gate && side <= gate, "$kind: the page shears by $top px per px along the top, $side down the side")
        }
    }

    /** Where the straight part is shorter than the blend, the two corners' blends overlap; they must still not step. */
    @Test fun aShortStraightEdgeBetweenTwoCornersHasNoStep() {
        for (run in intArrayOf(24, 60, 120)) {
            val f = field(w = 700, h = 2 * radius.toInt() + run)
            val side = stepDownRight(f, radius, radius)
            println("run of $run px: worst step ${"%.2f".format(side)} px/px")
            assertTrue(side <= gate, "a run of $run px: $side px per px")
        }
    }

    /** A sheet against the bottom of the window: round above, square below. */
    @Test fun roundAndSquareCornersOnOneSideDoNotStepWhereTheyMeet() {
        val f = field(w = 700, h = 260, radii = floatArrayOf(radius, radius, 0f, 0f))
        // The last rows belong to the square corner, where the nearest edge turns from the side to the bottom from one px to the next.
        val own = depths.max() + 1
        val side = stepDownRight(f, radius, own.toFloat())
        println("round above, square below: worst step ${"%.2f".format(side)} px/px")
        assertTrue(side <= gate, "$side px per px")
        // They are as in a shape that is square all round: the round corners above add nothing there.
        val square = field(w = 700, h = 260, radii = FloatArray(4), lens = radius)
        println("square corner alone: worst step ${"%.2f".format(stepDownRight(square, 260f - own, 4f))} px/px")
        for (d in depths) for (y in pad + 260 - own until pad + 260) {
            val i = f.index(pad + f.width - 1 - d, y)
            assertTrue(abs(f.sx[i] - square.sx[i]) <= .1f && abs(f.sy[i] - square.sy[i]) <= .1f, "$d px in, ${pad + 260 - y} px up")
        }
    }

    /** What the change must leave alone: the corner's own arc, a capsule, and every shape on the legacy map. */
    @Test fun theArcTheCapsuleAndTheLegacyMapKeepTheirMaps() {
        fun smooth(a: Float, b: Float, t: Float): Float { val x = ((t - a) / (b - a)).coerceIn(0f, 1f); return x * x * (3 - 2 * x) }
        val w = GlassMaterial.BEVEL_RATIO * radius
        // The arc, just past where it begins, at the top right.
        val dialog = field()
        val x = pad + width - radius.toInt()
        for (d in depths) {
            val u = (d + .5f) / w
            val shown = dialog.sy[dialog.index(x, pad + d)] - pad
            assertTrue(abs(shown - GlassRestMapTable.source(u) * w) <= .5f, "arc at $d px: shows $shown px in")
        }
        // A capsule on the measured map: the same map along its straight edge as round its ends (#216).
        val capsule = field(w = 700, h = 2 * radius.toInt())
        for (d in depths) for (px in intArrayOf(350, 500, 595)) {
            val shown = capsule.sy[capsule.index(pad + px, pad + d)] - pad
            assertTrue(abs(shown - GlassRestMapTable.source((d + .5f) / w) * w) <= .5f, "capsule at $px, $d px: shows $shown px in")
        }
        // The legacy map: its own 0.2 radius blend.
        fun legacy(u: Float) = when {
            u >= .76f -> u
            u >= .62f -> .64f + .857f * (u - .62f)
            u >= .38f -> .55f + .375f * (u - .38f)
            u >= .14f -> .55f
            else -> .55f + .93f * (.14f - u)
        }
        val old = field(restMap = 0f)
        for (d in depths) for (back in intArrayOf(1, 5, 10, 15, 19, 40, 80)) {
            val px = pad + width - radius.toInt() - back
            val u = (d + .5f) / w
            val corner = smooth(-.2f * radius, 0f, -(back - .5f))
            val straight = u + .06f * (1 - u) * (1 - u)
            val expected = max((straight + (legacy(u) - straight) * corner) * w, d + .5f)
            val shown = old.sy[old.index(px, pad + d)] - pad
            assertTrue(abs(shown - expected) <= .5f, "legacy map $back px before the corner, $d px in: shows $shown, was $expected")
        }
    }
}
