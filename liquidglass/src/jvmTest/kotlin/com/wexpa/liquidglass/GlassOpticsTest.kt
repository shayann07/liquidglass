package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Optics asserted on rendered pixels rather than on the shader's text.
 *
 * Every other test here checks that the shader compiles and declares what the host binds. These
 * check what it draws, which is the only way to catch a regression in the geometry that still
 * compiles perfectly.
 */
class GlassOpticsTest {
    init { startTestGraphics() }


    /** A hard horizontal boundary: white above [edgeY], black below. */
    private fun halfPlane(edgeY: Int): (Int, Int) -> Int =
        { _, y -> if (y < edgeY) 0xFFFFFF else 0x000000 }

    @Test
    fun testTheRimSamplesOutward() {
        // The claim this library differs from every other implementation on. A panel is placed
        // wholly inside the black half, its top edge 20px below a white/black boundary. Sampling
        // outward pulls what is beyond the rim inward, so white must appear inside a panel that
        // covers only black. Sampling inward could never bring it in.
        val pad = 40
        val w = 240
        val h = 120
        // The gap has to be smaller than the displacement or the test proves nothing either
        // way; 8px of black above the rim against 30px of displacement is comfortably outward.
        val boundary = pad - 8
        val px = GlassRender.render(
            width = w, height = h, pad = pad,
            refractBand = 30f, refractDepth = 30f,
            backdrop = halfPlane(boundary),
        )
        val lw = w + pad * 2
        val column = pad + w / 2
        // Rows strictly inside the panel, below its top edge.
        val inside = (pad + 1 until pad + 24).map { GlassRender.luma(px[it * lw + column]) }
        assertTrue(
            inside.any { it > 40.0 },
            "outward sampling must pull the white beyond the rim into the panel; got $inside",
        )
    }

    @Test
    fun testTheClosedFormNormalIsSymmetricInBothAxes() {
        // The closed form picks its quadrant with two sign branches and its axis with a step,
        // which is exactly where a gradient bug hides: get one branch wrong and the shape still
        // renders, just asymmetrically. A symmetric shape over a symmetric backdrop must produce
        // a symmetric image, so mirroring the render must reproduce it.
        val pad = 40
        val w = 260
        val h = 160
        val lw = w + pad * 2
        val lh = h + pad * 2
        // Symmetric about the panel's own centre lines, not the layer's pixel indices: pixel i
        // has its centre at i + 0.5, so the axis of symmetry falls between two pixels. Building
        // the pattern from the distance to that axis makes it exactly mirror-symmetric under
        // x -> lw - 1 - x, which is what the assertion below compares.
        val rings = { x: Int, y: Int ->
            val dx = abs(x + 0.5 - lw / 2.0)
            val dy = abs(y + 0.5 - lh / 2.0)
            val r = kotlin.math.sqrt(dx * dx + dy * dy)
            if ((r / 24.0).toInt() % 2 == 0) 0xFFFFFF else 0x101010
        }
        val px = GlassRender.render(
            width = w, height = h, pad = pad,
            refractBand = 20f, // inradius 80, so the closed form is taken
            refractDepth = 16f, radii = FloatArray(4) { 40f },
            backdrop = rings,
        )
        var worstX = 0.0
        var worstY = 0.0
        for (y in pad until pad + h) {
            for (x in pad until pad + w) {
                val here = GlassRender.luma(px[y * lw + x])
                val mirroredX = GlassRender.luma(px[y * lw + (lw - 1 - x)])
                val mirroredY = GlassRender.luma(px[(lh - 1 - y) * lw + x])
                worstX = maxOf(worstX, abs(here - mirroredX))
                worstY = maxOf(worstY, abs(here - mirroredY))
            }
        }
        assertTrue(worstX < 6.0, "left and right must mirror; worst difference $worstX")
        assertTrue(worstY < 6.0, "top and bottom must mirror; worst difference $worstY")
    }

    @Test
    fun testRefractionIsContinuousAcrossTheMedialAxisOfAPill() {
        // The seam this library's wide-epsilon gradient exists to prevent. A capsule whose
        // refraction band reaches its own centre line is the worst case: the distance field's
        // gradient flips there, and a naive normal leaves a one-pixel stripe of unrefracted
        // backdrop down the middle. Over a vertical stripe pattern that stripe is plainly
        // visible as a row whose luminance departs from its neighbours.
        val pad = 30
        val w = 400
        val h = 80
        val px = GlassRender.render(
            width = w, height = h, pad = pad,
            refractBand = 40f, // inradius 40: the band reaches the axis exactly
            refractDepth = 18f,
            backdrop = { x, _ -> if ((x / 6) % 2 == 0) 0xFFFFFF else 0x000000 },
        )
        val lw = w + pad * 2
        val axis = pad + h / 2
        val rowMean = { y: Int ->
            (pad + 120 until pad + w - 120).map { GlassRender.luma(px[y * lw + it]) }.average()
        }
        val onAxis = rowMean(axis)
        val above = rowMean(axis - 6)
        val below = rowMean(axis + 6)
        val neighbourMean = (above + below) / 2.0
        assertTrue(
            abs(onAxis - neighbourMean) < 12.0,
            "no seam down the medial axis: axis $onAxis vs neighbours $neighbourMean",
        )
    }

    @Test
    fun testRimSofteningSpreadsTheCompressionLine() {
        // Where the rim compresses a hard boundary it lands as one bright line, which reads as a
        // drawn stroke. Softening averages across the direction the compression runs, so the
        // steepest step in the rim band must get shallower while the band still carries the
        // boundary. Measured as the largest single-pixel jump down a column through the rim.
        val pad = 40
        val w = 240
        val h = 140
        val lw = w + pad * 2
        val half = { _: Int, y: Int -> if (y < pad - 6) 0xFFFFFF else 0x000000 }
        fun steepest(soft: Float): Double {
            val px = GlassRender.render(
                width = w, height = h, pad = pad,
                refractBand = 30f, refractDepth = 26f, rimSoft = soft,
                backdrop = half,
            )
            val col = (pad + 1 until pad + 34).map { GlassRender.luma(px[it * lw + pad + w / 2]) }
            return col.zipWithNext { a, b -> abs(b - a) }.max()
        }
        val hard = steepest(0f)
        val soft = steepest(6f)
        assertTrue(soft < hard, "softening must reduce the steepest step; $soft against $hard")
    }

    @Test
    fun testTintAsAMediumKeepsMoreOfTheBackdropStructure() {
        // A blend pulls every pixel the same distance toward one colour, which flattens whatever
        // light and shade the backdrop had. A medium multiplies, so the structure survives. Over
        // a textured backdrop the medium must leave more variation behind than the blend does.
        val pad = 24
        val w = 220
        val h = 160
        val lw = w + pad * 2
        val texture = { x: Int, y: Int ->
            val v = ((x * 7 + y * 13) % 200) + 30
            (v shl 16) or (v shl 8) or v
        }
        fun spread(absorb: Float): Double {
            val px = GlassRender.render(
                width = w, height = h, pad = pad,
                refractBand = 20f, refractDepth = 8f,
                tintAbsorb = absorb, tintAlpha = 0.55f, tint = Triple(0.2f, 0.5f, 1f),
                backdrop = texture,
            )
            val vals = (pad + 40 until pad + h - 40).flatMap { y ->
                (pad + 40 until pad + w - 40).map { x -> GlassRender.luma(px[y * lw + x]) }
            }
            val mean = vals.average()
            return kotlin.math.sqrt(vals.sumOf { (it - mean) * (it - mean) } / vals.size)
        }
        val blended = spread(0f)
        val medium = spread(1f)
        assertTrue(medium > blended, "the medium must preserve more structure; $medium against $blended")
    }

    @Test
    fun testTheDomeFieldKeepsRefractionAtTheSpineOfAWidePill() {
        // In a long pill whose band reaches its own centre line, distance-to-edge collapses along
        // that line and the lens has no direction to bend in. The dome field replaces it there.
        // Over vertical stripes, a row on the axis must still differ from the raw backdrop; if
        // refraction had died it would be pixel-identical to what lies behind it.
        val pad = 30
        val w = 480
        val h = 80
        val lw = w + pad * 2
        val stripes = { x: Int, _: Int -> if ((x / 7) % 2 == 0) 0xFFFFFF else 0x000000 }
        val px = GlassRender.render(
            width = w, height = h, pad = pad,
            refractBand = 40f, // inradius is 40: the band reaches the axis
            refractDepth = 20f,
            backdrop = stripes,
        )
        val axis = pad + h / 2
        var differing = 0
        var total = 0
        for (x in pad + 40 until pad + w - 40) {
            val rendered = GlassRender.luma(px[axis * lw + x])
            val raw = GlassRender.luma(stripes(x, axis) or (0xFF shl 24))
            if (abs(rendered - raw) > 20.0) differing++
            total++
        }
        assertTrue(
            differing > total / 10,
            "refraction must survive on the spine; only $differing of $total pixels moved",
        )
    }

    @Test
    fun testTheDarkContourSitsInsideTheCoverageRamp() {
        // edgeShadow drawn on the outermost pixel is multiplied by a partial alpha and
        // composited against whatever lies outside, so over a dark ground it does nothing. It
        // has to land where coverage is 1. Rendered over a mid grey, raising it must darken a
        // pixel just inside the edge, not merely the anti-aliased boundary.
        val pad = 24
        val w = 200
        val h = 100
        val grey = { _: Int, _: Int -> 0x808080 }
        val without = GlassRender.render(width = w, height = h, pad = pad, edgeShadow = 0f, backdrop = grey)
        val with = GlassRender.render(width = w, height = h, pad = pad, edgeShadow = 0.25f, backdrop = grey)
        val lw = w + pad * 2
        val y = pad + h / 2
        val x = pad + 2 // two pixels inside the left edge, clear of the coverage ramp
        val drop = GlassRender.luma(without[y * lw + x]) - GlassRender.luma(with[y * lw + x])
        assertTrue(drop > 8.0, "the contour must darken a fully covered pixel; drop was $drop")
    }

    @Test
    fun testTheHighlightKeepsChromaOverASaturatedBackdrop() {
        // Adding white to a colour moves it toward grey. Over a saturated backdrop that turns a
        // lit rim into a milky smear, which is the single most common complaint about this
        // material against the real thing. Raising lightness and chroma in Oklab instead has to
        // brighten the rim by a comparable amount while keeping more of the colour.
        //
        // A deep blue ground, a strong rim highlight, and the brightest lit pixel compared
        // between the two compositing paths.
        val pad = 40
        val w = 220
        val h = 140
        val lw = w + pad * 2
        val blue: (Int, Int) -> Int = { _, _ -> 0xFF1030C0.toInt() }

        fun brightestRim(chroma: Float): Int {
            val px = GlassRender.render(
                width = w, height = h, pad = pad,
                refractBand = 26f, refractDepth = 14f,
                specular = 0.35f, highlightChroma = chroma,
                backdrop = blue,
            )
            // Down the panel's vertical centre line, through the lit top rim.
            val column = pad + w / 2
            return (pad until pad + 20)
                .map { px[it * lw + column] }
                .maxBy { GlassRender.luma(it) }
        }

        fun saturation(argb: Int): Double {
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            val hi = maxOf(r, g, b)
            val lo = minOf(r, g, b)
            return if (hi == 0) 0.0 else (hi - lo).toDouble() / hi
        }

        val additive = brightestRim(0f)
        val perceptual = brightestRim(1f)

        // Both must actually be lit, or the comparison is between two unlit pixels.
        assertTrue(
            GlassRender.luma(additive) > GlassRender.luma(blue(0, 0)) + 10.0,
            "the additive path must brighten the rim at all",
        )
        assertTrue(
            GlassRender.luma(perceptual) > GlassRender.luma(blue(0, 0)) + 10.0,
            "the perceptual path must brighten the rim at all",
        )
        // The point of the change.
        assertTrue(
            saturation(perceptual) > saturation(additive) + 0.10,
            "the perceptual highlight must keep more colour than the additive one; " +
                "additive ${saturation(additive)}, perceptual ${saturation(perceptual)}",
        )
    }

    @Test
    fun testHalfScaleRendersTheSameMaterialAsFullScale() {
        // Rendering the material at a reduced resolution means every length the shader is given
        // has to move into that resolution with it. Miss one -- the bevel, the rim softening,
        // the sampled field's texel mapping -- and the optics come out subtly wrong rather than
        // obviously broken, which is the kind of bug that ships.
        //
        // So: the same panel described twice, once at full size and once at half, over a
        // backdrop that is itself scaled. If every length moved correctly the two must agree
        // once the small one is scaled back up.
        val w = 240
        val h = 160
        val pad = 32
        // A pattern defined in full-resolution coordinates, so the half-scale render is handed
        // the same image at half size rather than a different image.
        fun pattern(x: Float, y: Float): Int {
            val stripe = if (((x / 12f).toInt() + (y / 12f).toInt()) % 2 == 0) 235 else 25
            return (0xFF shl 24) or (stripe shl 16) or (stripe shl 8) or stripe
        }

        val full = GlassRender.render(
            width = w, height = h, pad = pad,
            refractBand = 28f, refractDepth = 14f, bevelPower = 2f,
            radii = FloatArray(4) { 40f },
            specular = 0.4f, rimSoft = 2f, blur = 4f,
            backdrop = { x, y -> pattern(x.toFloat(), y.toFloat()) },
        )
        val half = GlassRender.render(
            width = w / 2, height = h / 2, pad = pad / 2,
            refractBand = 14f, refractDepth = 7f, bevelPower = 2f,
            radii = FloatArray(4) { 20f },
            specular = 0.4f, rimSoft = 1f, blur = 2f,
            backdrop = { x, y -> pattern(x * 2f, y * 2f) },
        )

        val fullW = w + pad * 2
        val halfW = w / 2 + pad
        // Compare the panel's interior and rim, away from the outermost coverage ramp where a
        // half-pixel of sampling difference is expected and meaningless.
        var sum = 0.0
        var n = 0
        for (y in pad + 3 until pad + h - 3) {
            for (x in pad + 3 until pad + w - 3) {
                val a = GlassRender.luma(full[y * fullW + x])
                val b = GlassRender.luma(half[(y / 2) * halfW + (x / 2)])
                sum += kotlin.math.abs(a - b)
                n++
            }
        }
        val meanDifference = sum / n
        // A half-resolution render of a hard 12px stripe pattern cannot match pixel for pixel;
        // what it must not do is disagree about where the material is or how hard it bends.
        assertTrue(
            meanDifference < 22.0,
            "half-scale must render the same material as full scale; mean luma difference " +
                "was $meanDifference",
        )
    }

    @Test
    fun testTheOuterContourSitsOutsideTheOutlineAndOnlyWhereTheRimIsUnlit() {
        // iOS 27's contour (ios27-measurements-raw.md, "The dark contour"), on its subject: a
        // 132 px circle (44 pt at 3x) over white, lit from straight above. It darkens the white
        // outside the outline at the sides, leaves the poles alone, and never touches the body.
        val pad = 8
        val size = 132
        val white = { _: Int, _: Int -> 0xFFFFFF }
        fun shot(contour: Float) = GlassRender.render(width = size, height = size, pad = pad, refractBand = 0f,
            outerContour = contour, backdrop = white)
        val lw = size + pad * 2
        // Composite the premultiplied layer over the white page, as the host does.
        fun over(px: Int): Double {
            val a = ((px ushr 24) and 0xFF) / 255.0
            return GlassRender.luma(px) + 255.0 * (1.0 - a)
        }
        val off = shot(0f)
        val on = shot(0.61f)
        val c = pad + size / 2
        val side = c * lw + pad + size // the first pixel wholly outside the right edge (d = 0.5)
        val pole = pad * lw - lw + c  // the first pixel wholly outside the top edge
        val inside = c * lw + pad + size - 2 // two pixels inside the right edge
        assertTrue(abs(over(off[side]) - 255.0) < 1.0, "off by default; read ${over(off[side])}")
        // The band is 1 at d = 0.5 (m202d), so 0.61 of the white is removed: 255 * 0.39 = 99.5, as iOS 27 measured.
        assertTrue(over(on[side]) in 95.0..105.0, "the side contour must darken the page; read ${over(on[side])}")
        assertTrue(abs(over(on[pole]) - 255.0) < 2.0, "nothing at the lit pole; read ${over(on[pole])}")
        assertTrue(abs(over(on[inside]) - over(off[inside])) < 1.0, "the body is untouched")
    }

    @Test
    fun testTheLightContourIsPlusDarkerWithAFloorAtThePoles() {
        // The light appearance (m202d): a plus-darker 0.30 of full scale at the sides, 0.13 of that at the poles.
        // Over white that is 255 * 0.70 = 178.5 at the first pixel outside and 255 * (1 - 0.039) = 245 at the pole;
        // the second pixel outside carries half the amount.
        val pad = 8
        val size = 132
        val white = { _: Int, _: Int -> 0xFFFFFF }
        val shot = GlassRender.render(width = size, height = size, pad = pad, refractBand = 0f,
            outerContour = -0.30f, outerContourFloor = 0.13f, backdrop = white)
        val lw = size + pad * 2
        val c = pad + size / 2
        fun level(i: Int) = GlassRender.luma(shot[i]) + 255.0 * (1.0 - ((shot[i] ushr 24) and 0xFF) / 255.0)
        val side = c * lw + pad + size
        val pole = pad * lw - lw + c
        assertTrue(level(side) in 176.0..181.0, "side first pixel; read ${level(side)}")
        assertTrue(level(side + 1) in 214.0..219.0, "side second pixel; read ${level(side + 1)}")
        assertTrue(level(side + 2) > 253.0, "nothing at the third pixel; read ${level(side + 2)}")
        assertTrue(level(pole) in 243.0..247.0, "pole first pixel; read ${level(pole)}")
    }
}
