package com.wexpa.liquidglass

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Spatial envelope only: IMG6735 has no recorded input timestamps. The current Calm follows the
 * owner's timed video2 instead, whose lens keeps its shape while it travels
 * ([calmHeldLensKeepsItsShapeWhileItTravelsLikeVideo2]); the IMG6735 envelope is kept on the
 * retained [GlassPoseSpec.CalmWallLanding].
 */
class GlassHeldTravelReferenceTest {
    private fun referenceBar() = GlassSelectorBar(1044f, 186f, 27f, 5, 93f, 115f, 81f, 90f,
        150f, 112.5f, 3f, 700f)

    @Test fun tuningHeldTravelDoesNotChangeTheRestingTapCurve() {
        val bar = referenceBar()
        fun controller(spec: GlassPoseSpec) = GlassPoseController(spec).also {
            it.attach(bar, null, null); it.snapToRest(0); it.retarget(4)
        }
        val current = controller(GlassPoseSpec.Calm)
        val previous = controller(GlassPoseSpec.Calm.copy(
            heldTravelPressureOmega = 0f, squeeze = .10f, elongationSlots = .45f))
        for (i in 0..480) {
            current.advanceTo(i / 480f); previous.advanceTo(i / 480f)
            val a = GlassPoseExtents().also(current::extents)
            val b = GlassPoseExtents().also(previous::extents)
            assertEquals(b.width, a.width, .001f, "held gain clipped independent tap shape")
            assertEquals(b.height, a.height, .001f, "held gain changed tap recoil")
        }
    }

    @Test fun ordinaryHoldGrowthIsUnchangedAndEarlyFastTravelStaysBounded() {
        val bar = referenceBar()
        fun controller(spec: GlassPoseSpec) = GlassPoseController(spec).also {
            it.attach(bar, null, null); it.snapToRest(0)
            it.pointerDown(bar.centreOf(0), bar.centreY, 0.0, true)
        }
        val current = controller(GlassPoseSpec.Calm)
        val previous = controller(GlassPoseSpec.Calm.copy(
            heldTravelPressureOmega = 0f, squeeze = .10f, elongationSlots = .45f))
        for (i in 0..480) {
            current.advanceTo(i / 480f); previous.advanceTo(i / 480f)
            val a = GlassPoseExtents().also(current::extents)
            val b = GlassPoseExtents().also(previous::extents)
            assertEquals(b.width, a.width, .001f, "ordinary press width changed")
            assertEquals(b.height, a.height, .001f, "ordinary press height changed")
        }
        for (wait in listOf(0f, .06f, .12f, .8f)) {
            val c = controller(GlassPoseSpec.CalmWallLanding)
            c.advanceTo(wait); c.beginDrag(bar.centreOf(0), bar.centreY)
            for (i in 1..120) {
                val elapsed = i / 480f
                val progress = (elapsed / .06f).coerceAtMost(1f)
                c.pointerMove(bar.centreOf(0) + (bar.centreOf(4) - bar.centreOf(0)) * progress,
                    bar.centreY, (wait + elapsed).toDouble())
                c.advanceFrameTo(wait + elapsed)
                val e = GlassPoseExtents().also(c::extents)
                assertTrue(e.height >= 136f, "early travel collapsed below the original bound")
                assertTrue(e.height <= bar.height * 1.23f)
                assertFalse(c.solverFailed)
            }
        }
    }

    @Test fun strongTravelCanReachTheOriginalFlattenedPairWithoutIncreasingOffAxisPull() {
        val bar = referenceBar()
        val rows = arrayListOf("duration,time,width,height,phase")
        var best = Float.POSITIVE_INFINITY
        var pairedWidth = 0f
        var pairedHeight = 0f
        var bestDuration = 0f
        var minimumHeight = Float.POSITIVE_INFINITY
        var middleError = Float.POSITIVE_INFINITY
        var middleWidth = 0f
        var middleHeight = 0f
        for (duration in listOf(.06f, .08f, .10f, .14f, .20f, .30f, .50f, 1f, 1.5f)) {
            val controller = GlassPoseController(GlassPoseSpec.CalmWallLanding)
            controller.attach(bar, null, null); controller.snapToRest(0)
            controller.pointerDown(bar.centreOf(0), bar.centreY, 0.0, true)
            for (i in 1..384) controller.advanceTo(i / 480f)
            controller.beginDrag(bar.centreOf(0), bar.centreY)
            val extent = GlassPoseExtents()
            for (i in 1..960) {
                val elapsed = i / 480f
                if (elapsed <= duration) {
                    val x = bar.centreOf(0) + (bar.centreOf(4) - bar.centreOf(0)) * elapsed / duration
                    controller.pointerMove(x, bar.centreY, (.8f + elapsed).toDouble())
                }
                controller.advanceFrameTo(.8f + elapsed); controller.extents(extent)
                assertTrue(controller.isHeld)
                assertFalse(controller.solverFailed)
                val phase = (controller.centreX - bar.centreOf(0)) / (bar.centreOf(4) - bar.centreOf(0))
                rows += "$duration,$elapsed,${extent.width},${extent.height},$phase"
                val error = abs(extent.width - 314f) + abs(extent.height - 142f)
                if (error < best) {
                    best = error; pairedWidth = extent.width; pairedHeight = extent.height
                    bestDuration = duration
                }
                val intermediate = abs(extent.width - 326f) + abs(extent.height - 174f)
                if (intermediate < middleError) {
                    middleError = intermediate; middleWidth = extent.width; middleHeight = extent.height
                }
                minimumHeight = minOf(minimumHeight, extent.height)
            }
            assertEquals(bar.height * GlassPoseSpec.CalmWallLanding.heldHeightRatio, extent.height, .5f, "stationary hold failed to recover")
        }
        File("build/reports/atlas").apply { mkdirs() }.resolve("held-travel-reference.csv")
            .writeText(rows.joinToString("\n") + "\n")
        println("HELD_PAIR width=$pairedWidth height=$pairedHeight duration=$bestDuration minHeight=$minimumHeight")
        println("HELD_INTERMEDIATE width=$middleWidth height=$middleHeight")
        // Untimed strong-travel IMG6735: outer bar186px, selector314x142px; optical
        // edge ambiguity admits6px. Authored speed sweep tests reachability, not input timing.
        assertEquals(314f, pairedWidth, 6f, "strong travel width")
        assertEquals(142f, pairedHeight, 6f, "strong travel cannot flatten to the original")
        assertTrue(minimumHeight >= 136f, "travel exceeds the selected conservative compression bound")
        assertEquals(326f, middleWidth, 6f, "intermediate travel remains too narrow")
        assertEquals(174f, middleHeight, 6f, "intermediate travel height")
    }

    /**
     * iOS's lens during video2's scrub, `time, width, height` in px at 3 px/dp on its pressed bar: its outline fitted
     * on the frames where the fit is clean. It runs at up to 5 px/ms there and turns around ten times.
     *
     * All 22 lenses stand with their middle at row 544-546, the bar's own (545.5). Width 356.5 +- 7.2 px (346-368), height
     * 198.2 +- 7.0 (188-210): mean and standard deviation.
     *
     * Until 26 December the reference was one frame, 458 x 145 px at 19.0 s. That lens is not level with the bar: from 18.89 to
     * 19.10 s its crown is at row 481-489 (then 468-473) and its foot at 622-634, the middle at 551-557, while the bar stays at 448-643.
     * Nor is speed what flattens it: at the turn there (18.90-18.95 s, at most 1 px/ms) it is 131-146 px tall, at six
     * later turns as slow it is level and 201-206. Our lens is kept level by decision, and the script has one finger height, so that
     * frame and these 22 cannot both be met. What lowers iOS's lens is not in the recording; a finger below the bar is a guess.
     */
    private val video2Scrub = listOf(
        Triple(19.437, 352f, 205f), Triple(19.487, 364f, 193f), Triple(19.537, 363f, 194f),
        Triple(19.653, 367f, 188f), Triple(19.703, 357f, 197f), Triple(19.887, 351f, 204f),
        Triple(19.987, 368f, 188f), Triple(20.270, 365f, 189f), Triple(20.370, 352f, 201f),
        Triple(20.437, 364f, 190f), Triple(20.487, 350f, 204f), Triple(20.537, 359f, 195f),
        Triple(20.587, 365f, 190f), Triple(20.655, 349f, 204f), Triple(20.805, 350f, 204f),
        Triple(21.088, 346f, 210f), Triple(21.238, 352f, 204f), Triple(21.422, 350f, 204f),
        Triple(21.572, 350f, 203f), Triple(21.638, 357f, 197f), Triple(21.688, 348f, 206f),
        Triple(21.922, 363f, 191f),
    )

    /**
     * The held lens keeps its shape while it is dragged along the bar, however fast: [video2Scrub] against the same
     * scrub with the inferred finger of tools/reference-replay/v2-script.txt (bar-local x = video x - 63).
     */
    @Test fun calmHeldLensKeepsItsShapeWhileItTravelsLikeVideo2() {
        val bar = run {
            val width = 834f; val height = 186f; val inset = 24f; val density = 3f
            val slot = (width - inset * 2f) / 3f
            val rest = minOf(285f / 2f, (inset + slot / 2f - density).coerceAtLeast(density))
            val half = minOf(height / 2f - 12f, rest)
            GlassSelectorBar(width, height, inset, 3, height / 2f, rest, half,
                maxOf(half, height / 2f - density), half, rest, density, width)
        }
        val events = File("../tools/reference-replay/v2-script.txt").readLines().mapNotNull { line ->
            val w = line.trim().split(Regex("""\s+"""))
            if (w.size == 4 && w[1] in setOf("down", "move", "up")) Triple(w[0].toInt(), w[1], w[2].toFloat()) else null
        }
        fun run(spec: GlassPoseSpec, from: Int, until: Int, selected: Int, sample: (Double, GlassPoseController) -> Unit) {
            val c = GlassPoseController(spec)
            c.attach(bar, null, null); c.snapToRest(selected)
            val window = events.filter { it.first in from..until }
            var next = 0
            var frame = (from / 1000.0 * 60).toInt()
            while (frame / 60.0 <= until / 1000.0) {
                val t = frame / 60.0
                while (next < window.size && window[next].first / 1000.0 <= t) {
                    val (ms, op, x) = window[next++]
                    when (op) {
                        "down" -> c.pointerDown(x - 63f, bar.centreY, ms / 1000.0, true)
                        "move" -> c.pointerMove(x - 63f, bar.centreY, ms / 1000.0)
                        "up" -> c.pointerUp(selected)
                    }
                }
                c.advanceFrameTo(t.toFloat())
                assertFalse(c.solverFailed)
                sample(t, c)
                frame++
            }
        }
        fun errors(spec: GlassPoseSpec): Pair<Float, Float> {
            val times = ArrayList<Double>(); val sizes = ArrayList<Pair<Float, Float>>()
            val e = GlassPoseExtents()
            run(spec, 18580, 22000, 0) { t, c -> c.extents(e); times += t; sizes += e.width to e.height }
            var width = 0f; var height = 0f
            for ((t, w, h) in video2Scrub) {
                val i = times.indexOfFirst { it >= t }
                val k = ((t - times[i - 1]) / (times[i] - times[i - 1])).toFloat()
                val dw = sizes[i - 1].first + (sizes[i].first - sizes[i - 1].first) * k - w
                val dh = sizes[i - 1].second + (sizes[i].second - sizes[i - 1].second) * k - h
                width += dw * dw; height += dh * dh
            }
            return kotlin.math.sqrt(width / video2Scrub.size) to kotlin.math.sqrt(height / video2Scrub.size)
        }
        val (width, height) = errors(GlassPoseSpec.Calm)
        println("VIDEO2_SCRUB rms width=$width height=$height")
        // A lens of iOS's mean size throughout would score its spread, 7.2 / 7.0 px: 1.5 and 1.3 times that. October's scored 43 / 43.
        assertTrue(width <= 10.8f, "travelling lens width, px rms against iOS: $width")
        assertTrue(height <= 9f, "travelling lens height, px rms against iOS: $height")
    }

    @Test fun fastScrubRetainsLensHeightAndDoesNotOvershoot() {
        val bar = run {
            val width = 834f; val height = 186f; val inset = 24f; val density = 3f
            val slot = (width - inset * 2f) / 3f
            val rest = minOf(285f / 2f, (inset + slot / 2f - density).coerceAtLeast(density))
            val half = minOf(height / 2f - 12f, rest)
            GlassSelectorBar(width, height, inset, 3, height / 2f, rest, half,
                maxOf(half, height / 2f - density), half, rest, density, width)
        }
        val events = File("../tools/reference-replay/v2-script.txt").readLines().mapNotNull { line ->
            val w = line.trim().split(Regex("""\s+"""))
            if (w.size == 4 && w[1] in setOf("down", "move", "up")) Triple(w[0].toInt(), w[1], w[2].toFloat()) else null
        }
        fun run(spec: GlassPoseSpec, from: Int, until: Int, selected: Int, sample: (Double, GlassPoseController) -> Unit) {
            val c = GlassPoseController(spec)
            c.attach(bar, null, null); c.snapToRest(selected)
            val window = events.filter { it.first in from..until }
            var next = 0
            var frame = (from / 1000.0 * 60).toInt()
            while (frame / 60.0 <= until / 1000.0) {
                val t = frame / 60.0
                while (next < window.size && window[next].first / 1000.0 <= t) {
                    val (ms, op, x) = window[next++]
                    when (op) {
                        "down" -> c.pointerDown(x - 63f, bar.centreY, ms / 1000.0, true)
                        "move" -> c.pointerMove(x - 63f, bar.centreY, ms / 1000.0)
                        "up" -> c.pointerUp(selected)
                    }
                }
                c.advanceFrameTo(t.toFloat())
                assertFalse(c.solverFailed)
                sample(t, c)
                frame++
            }
        }
        val e = GlassPoseExtents()
        var minH = Float.MAX_VALUE; var maxH = -Float.MAX_VALUE
        var minW = Float.MAX_VALUE; var maxW = -Float.MAX_VALUE
        var at19W = 0f; var at19H = 0f
        var at20W = 0f; var at20H = 0f
        var minHTime = 0.0
        var firstW = -Float.MAX_VALUE
        // Until the finger lifts: at 21.956 s since the fingers follow the lens's rim (22.288 s before), when the lens starts to close.
        run(GlassPoseSpec.Calm, 18580, 21950, 0) { t, c ->
            c.extents(e)
            if (t > 18.8 && e.height < minH) { minH = e.height; minHTime = t }
            if (e.height > maxH) maxH = e.height
            if (e.width < minW) minW = e.width
            if (t < 19.2) firstW = maxOf(firstW, e.width) else maxW = maxOf(maxW, e.width)
            if (abs(t - 19.0) < 1e-3) { at19W = e.width; at19H = e.height }
            if (abs(t - 20.0) < 1e-3) { at20W = e.width; at20H = e.height }
        }
        // iOS's 22 level lenses, mean -+ 3 standard deviations: at least 198.2 - 21 px high, at most 356.5 + 21.6 px wide.
        // The first reversal is held to them too (see video2Scrub for the 458 x 145 px frame it used to be held to).
        assertTrue(at19H >= 177f, "travelling lens height at 19.0s: $at19H")
        assertTrue(at19W <= 378f, "travelling lens width at 19.0s: $at19W")

        // Issue #119 / audit item 139: during docs/2 fast scrub (18.7-22.0s), main collapsed
        // down to 102.2 px height and ballooned to 588.6 px width (trace 590x103 at 20.0s).
        // iOS stays about 370x186 px.
        assertTrue(at20H >= 177f, "height at 20.0s should recover towards full height, was $at20H")
        assertTrue(at20W <= 378f, "width at 20.0s should not balloon to 590px, was $at20W")
        assertTrue(minH >= 177f, "minimum scrub height should remain bounded, was $minH at $minHTime")
        assertTrue(maxW <= 378f, "maximum scrub width should remain bounded, was $maxW")
        // The first stroke, from rest and before 19.2 s: 378 px until 27 December 2026, now 403. The lens stretches when a finger
        // sets off fast. iOS: 458 px in this stroke (video2, iOS 26), and 396 and 403 px in two strokes that start from rest
        // with a recorded finger and are still on the way between tabs (clock-throws-dark, iOS 27.4).
        assertTrue(firstW <= 403f, "width in the scrub's first stroke, was $firstW")
    }

    @Test fun rapidScrubJitterAndReversalsNeverGoNegativeOrExceedStrainLimit() {
        val bar = referenceBar()
        val c = GlassPoseController(GlassPoseSpec.Calm)
        c.attach(bar, null, null); c.snapToRest(2)
        c.pointerDown(bar.centreOf(2), bar.centreY, 0.0, true)
        for (i in 1..60) c.advanceFrameTo(i / 60f)
        c.beginDrag(bar.centreOf(2), bar.centreY)
        val ext = GlassPoseExtents()
        // Simulate high frequency reversals (10 Hz back-and-forth) with vertical jitter
        for (f in 61..240) {
            val t = f / 60.0
            val x = bar.centreOf(2) + 120f * kotlin.math.sin(20.0 * kotlin.math.PI * t).toFloat()
            val y = bar.centreY + 8f * kotlin.math.cos(30.0 * kotlin.math.PI * t).toFloat()
            c.pointerMove(x, y, t)
            c.advanceFrameTo(t.toFloat())
            assertFalse(c.solverFailed)
            c.extents(ext)
            assertTrue(ext.height >= 135f, "height collapsed during jitter: ${ext.height}")
            assertTrue(ext.width <= 480f, "width ballooned during jitter: ${ext.width}")
        }
    }

    /**
     * A drag along the bar at 2.4-3.2 slots/s: iOS's light lens is 361-363 px wide and 208-211 tall there (IMG_7049 37.2-37.5 s, the lens
     * measured, 351 x 220 at rest). Ours was 342-348 x 196-205: the squeeze came in ahead of the elongation.
     */
    @Test fun aDragAtTwoToThreeSlotsPerSecondKeepsIosLength() {
        val density = 3f; val inset = 24f; val rest = 285f / 2f; val half = 186f / 2f - 12f
        val bar = GlassSelectorBar(834f, 186f, inset, 3, 93f, rest, half, 90f, half, rest, density, 834f)
        val e = GlassPoseExtents()
        for (speed in listOf(2.4f, 2.8f, 3.2f)) {
            val c = GlassPoseController(GlassPoseSpec.Calm); c.attach(bar, null, null); c.snapToRest(0)
            var x = bar.centreOf(0); var t = 0f
            c.pointerDown(x, bar.centreY, 0.0, true)
            while (t < .8f) { t += 1f / 60f; c.advanceFrameTo(t) }
            val widths = ArrayList<Float>(); val heights = ArrayList<Float>()
            while (x < bar.centreOf(2)) {
                x += speed * bar.slotWidth / 60f; t += 1f / 60f
                c.pointerMove(x, bar.centreY, t.toDouble()); c.advanceFrameTo(t); c.extents(e)
                if (x in bar.centreOf(1)..bar.centreOf(2) - .1f * bar.slotWidth) { widths += e.width; heights += e.height }
            }
            println("DRAG $speed slots/s ${widths.average()} x ${heights.average()}")
            assertEquals(362.0, widths.average(), 4.0, "width at $speed slots/s")
            assertEquals(209.5, heights.average(), 4.0, "height at $speed slots/s")
        }
    }
}
