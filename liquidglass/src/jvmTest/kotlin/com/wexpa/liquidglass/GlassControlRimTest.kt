package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The bend at the rim of the bubble a finger holds on a control (`uHeldFree`). */
class GlassControlRimTest {
    /**
     * A held switch of iOS 27.4, 57.7 x 38.3 pt, over its track (lossless still at 3 px per pt, the edge followed along rays): what is seen 25 px inside the
     * bubble's edge lies 15.6 px inside it, so the track's edge 5.2 pt deep is moved 3.13 pt deeper. The same in points at any density. The tab bar's own
     * map, with the band the host gives a bubble of this size, moves it only about a third as far.
     */
    @Test fun aHeldSwitchShowsItsTracksEdgeDeeperByTheMeasuredAmount() {
        val edge = 15.6f / 3f
        val threeTimes = seenAt(3f, edge, control = true) - edge
        val twice = seenAt(2f, edge, control = true) - edge
        assertEquals(3.13f, threeTimes, .3f, "density 3: the edge moved by $threeTimes pt")
        assertEquals(threeTimes, twice, .25f, "the move is in points, not in pixels: $threeTimes pt at density 3, $twice at 2")
        val bar = seenAt(3f, edge, control = false) - edge
        assertTrue(bar < 2f, "without the control's rim the edge moved by $bar pt, as far as with it")
    }

    /**
     * A held slider's 6 pt line lies along the middle of its bubble and keeps its height there (stills of iOS 27.4 in both appearances: 17 to 18 px at 3 px per
     * pt, inside the bubble as outside it): the bend is gone before it reaches the line. Read under the straight run; under the rounded ends the radial bend
     * still takes about 3 px from ours, which the iPhone's does not, and no value is pinned for that.
     */
    @Test fun aLineAlongTheMiddleKeepsItsHeight() {
        val density = 3f
        val width = (57.7f * density).roundToInt()
        val height = (38.3f * density).roundToInt()
        val pad = 32
        val lens = GlassTabBarStyle.Calm(dark = true).lens
        val out = GlassRender.render(
            width = width, height = height, pad = pad, profile = 2f, heldLens = 1f, heldGlow = 0f, density = density,
            refractBand = GlassMaterial.BEVEL_RATIO * height / 2f * lens.bodyBandScale, refractDepth = lens.refractionDepth.value * density,
            heldFree = floatArrayOf(density, 0f, 0f, 0f),
        ) { _, y ->
            val inside = (9f - abs(y - pad + .5f - height / 2f) + .5f).coerceIn(0f, 1f)
            val grey = (40f + 160f * inside).roundToInt()
            (grey shl 16) or (grey shl 8) or grey
        }
        val w = width + pad * 2
        // The straight run, between the centres of the two rounded ends.
        for (x in height / 2 + 4..width - height / 2 - 4 step 4) {
            var rows = 0.0
            for (y in height / 2 - 20 until height / 2 + 20) rows += ((GlassRender.luma(out[(pad + y) * w + pad + x]) - 40.0) / 160.0).coerceIn(0.0, 1.0)
            assertEquals(18.0, rows, 1.0, "column $x: the line is $rows px high")
        }
    }

    /**
     * How deep inside the bubble's top, in points, an edge [edge] points deep is seen, on the middle column. The outermost 2.7 pt are passed over: there
     * the rim shows what lies deeper still. The rim's light is off, so that only its bend is read.
     */
    private fun seenAt(density: Float, edge: Float, control: Boolean): Float {
        val width = (57.7f * density).roundToInt()
        val height = (38.3f * density).roundToInt()
        val pad = 32
        val lens = GlassTabBarStyle.Calm(dark = true).lens
        val out = GlassRender.render(
            width = width, height = height, pad = pad, profile = 2f, heldLens = 1f, heldGlow = 0f, density = density,
            refractBand = GlassMaterial.BEVEL_RATIO * height / 2f * lens.bodyBandScale, refractDepth = lens.refractionDepth.value * density,
            heldFree = floatArrayOf(if (control) density else 0f, 0f, 0f, 0f),
        ) { _, y ->
            val light = (y - pad + 1f - edge * density).coerceIn(0f, 1f)
            val grey = (40f + 160f * light).roundToInt()
            (grey shl 16) or (grey shl 8) or grey
        }
        val w = width + pad * 2
        fun at(row: Int) = GlassRender.luma(out[(pad + row) * w + w / 2])
        var row = (2.7f * density).roundToInt()
        assertTrue(at(row) < 120.0, "density $density: the card is not seen ${row / density} pt inside the top")
        while (row < height / 2 && at(row) < 120.0) row++
        assertTrue(row < height / 2, "density $density: the track's edge is not seen")
        val above = at(row - 1)
        val crossing = row - 1 + (120.0 - above) / (at(row) - above)
        // A row's number is its top; its depth is that of its centre.
        return ((crossing + .5) / density).toFloat()
    }
}
