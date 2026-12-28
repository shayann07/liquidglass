package com.wexpa.liquidglass

import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.math.abs

/** Consecutive reference series, not another independently selected best frame. */
class GlassPhoneLandingSequenceTest {
    private val bar = GlassSelectorBar(834f,186f,21.75f,3,93f,142.5f,80f,90f,150f,150f,3f,800f)

    @Test fun exportEdgeRecoveryExperiments() {
        val output=File("build/reports/atlas/phone-edge-candidates.csv")
        output.parentFile.mkdirs()
        output.bufferedWriter().use { out ->
            out.appendLine("gain,recoveryOmega,recoveryZeta,hold,dragDuration,time,cx,width,height,formation")
            for(gain in listOf(1f,2f,3f,4f,6f)) for(omega in listOf(10f,14f,18f,22f)) {
                val c=GlassPoseController(GlassPoseSpec.CalmImpact.copy(releaseEdgeAnchor=true,
                    releaseImpactGain=gain,releaseRecoveryOmega=omega))
                c.attach(bar,null,null);c.snapToRest(0)
                c.pointerDown(bar.firstCentre,bar.centreY,0.0,true)
                c.advanceTo(.8f,.9f);c.beginDrag(bar.firstCentre,bar.centreY)
                for(i in 1..48) {
                    val t=.8f+.1f*i/48
                    c.pointerMove(bar.firstCentre+2f*bar.slotWidth*i/48,bar.centreY,t.toDouble())
                    c.advanceFrameTo(t)
                }
                val before=GlassPoseExtents().also(c::extents)
                val vx=c.centreVelocityX
                c.pointerUp(2)
                val e=GlassPoseExtents().also(c::extents)
                assertEquals(before.width,e.width,0f)
                assertEquals(vx,c.centreVelocityX,0f)
                for(i in 0..1440) {
                    val t=i/480f
                    c.advanceTo(.9f+t,.5f);c.extents(e)
                    assertFalse(c.solverFailed,"gain=$gain omega=$omega t=$t")
                    assertTrue(e.width.isFinite() && e.height.isFinite())
                    out.appendLine("$gain,$omega,1.0,0.8,0.1,$t,${c.centreX},${e.width},${e.height},${c.formation}")
                }
                assertTrue(c.isIdle,"gain=$gain omega=$omega does not settle")
                assertEquals(285f,e.width,.1f)
                assertEquals(160f,e.height,.1f)
            }
        }
    }

    /** The measured post-landing narrowing (241 -> 285 px), reproduced by the retained impact
     * model here and by current Calm's two-edge landing in calmLandsAgainstTheWall... below. */
    private fun throwing(reverse: Boolean = false, hold: Float = .8f, duration: Float = .1f,
                         spec: GlassPoseSpec = GlassPoseSpec.CalmImpact): GlassPoseController {
        val start=if(reverse)2 else 0
        val target=2-start
        val c=GlassPoseController(spec)
        c.attach(bar,null,null);c.snapToRest(start)
        c.pointerDown(bar.centreOf(start),bar.centreY,0.0,true)
        c.advanceTo(hold,.9f);c.beginDrag(bar.centreOf(start),bar.centreY)
        val steps=maxOf(2,(duration*480).toInt())
        for(i in 1..steps) {
            val t=hold+duration*i/steps
            c.pointerMove(bar.centreOf(start)+(bar.centreOf(target)-bar.centreOf(start))*i/steps,
                bar.centreY,t.toDouble())
            c.advanceFrameTo(t)
        }
        c.pointerUp(target)
        return c
    }

    @Test fun consecutiveBilateralRecoveryMatchesWidthAndEndpointFacingEdge() {
        // Native consecutive optical cross-sections, not independently rematched stills.
        // Right2.523333..2.99s, left4.573333..4.94s; all raw RGB probes/PTS are in the
        // phone-landing-sequence-2026-10-09 packet. Same authored input in both directions.
        val right=floatArrayOf(241f,241f,242f,244f,247f,250f,253f,257f,261f,264f,267f,
            271f,274f,276f,278f,281f,282f,283f,284f,285f,285f,285f,285f,284f,284f,284f,284f,284f,285f)
        val left=floatArrayOf(239f,241f,242f,245f,248f,251f,255f,258f,262f,265f,269f,
            272f,274f,277f,278f,281f,282f,283f,284f,283f,283f,284f,284f)
        for(reverse in listOf(false,true)) {
            val c=throwing(reverse)
            val samples=mutableListOf<FloatArray>()
            repeat(481) { i ->
                c.advanceTo(.9f+i/480f)
                val e=GlassPoseExtents().also(c::extents)
                samples+=floatArrayOf(i/480f,e.width,c.centreX,e.height)
            }
            val peak=samples.indices.minBy { samples[it][1] }
            val expected=if(reverse)left else right
            val edgeRest=bar.centreOf(if(reverse)0 else 2)+(if(reverse)-1 else 1)*142.5f
            val leadingEdges=mutableListOf<Float>()
            for(i in expected.indices) {
                val sample=samples[peak+i*8] // Native late-window cadence60Hz, solver samples480Hz.
                assertEquals(expected[i],sample[1],6f,"reverse=$reverse sample=$i width")
                val edge=sample[2]+(if(reverse)-1 else 1)*sample[1]*.5f
                assertEquals(edgeRest,edge,2.5f,"reverse=$reverse sample=$i endpoint edge")
                leadingEdges+=edge
                // Curvature remains diagnostic: partial-arc fits depend on their row window.
                // Do not replace the measured width/edge trajectory with an isolated cap fit.
            }
            assertTrue(leadingEdges.max()-leadingEdges.min()<2.5f)
            val recovery=samples.drop(peak)
            assertTrue(recovery.maxOf { it[1] }<=285.5f,"unobserved broad width rebound")
        }
    }

    /** The first two-edge landing (2026-10-14, [GlassPoseSpec.CalmCriticalLanding]): the same
     * measured series on the authored test throw, without the impact model's area exchange. The leading edge stops at the bar's end; the trailing edge carries
     * on toward the wall and springs back, so the pill narrows from behind and never grows. */
    @Test fun criticalLandingNarrowsFromBehindOnTheTestThrow() {
        val right=floatArrayOf(241f,241f,242f,244f,247f,250f,253f,257f,261f,264f,267f,
            271f,274f,276f,278f,281f,282f,283f,284f,285f,285f,285f,285f,284f,284f,284f,284f,284f,285f)
        val left=floatArrayOf(239f,241f,242f,245f,248f,251f,255f,258f,262f,265f,269f,
            272f,274f,277f,278f,281f,282f,283f,284f,283f,283f,284f,284f)
        val held=bar.height*GlassPoseSpec.CalmCriticalLanding.heldHeightRatio
        for(reverse in listOf(false,true)) {
            val c=throwing(reverse, spec=GlassPoseSpec.CalmCriticalLanding)
            val samples=mutableListOf<FloatArray>()
            repeat(721) { i ->
                c.advanceTo(.9f+i/480f)
                assertFalse(c.solverFailed)
                val e=GlassPoseExtents().also(c::extents)
                samples+=floatArrayOf(i/480f,e.width,c.centreX,e.height)
            }
            val wall=if(reverse)0f else bar.width
            val sign=if(reverse)-1f else 1f
            for(s in samples) {
                // Leading edge: at most a few pixels past the bar's end, never flying beyond it.
                assertTrue(sign*(s[2]+sign*s[1]*.5f-wall)<4f,"reverse=$reverse t=${s[0]} leading edge past the wall")
                assertTrue(s[3]<=held+1f,"reverse=$reverse t=${s[0]} landing grew taller than held")
            }
            val peak=samples.indices.filter { samples[it][0]>.05f && samples[it][0]<.5f }.minBy { samples[it][1] }
            val expected=if(reverse)left else right
            for(i in expected.indices) assertEquals(expected[i],samples[peak+i*8][1],7f,"reverse=$reverse sample=$i width")
            assertTrue(samples.drop(peak).maxOf { it[1] }<=285.5f,"unobserved width rebound")
            assertTrue(c.isIdle)
        }
        // The previous Calm never narrowed: its minimum after landing stayed near rest.
        val free=throwing(spec=GlassPoseSpec.CalmFreeLanding)
        var narrowest=Float.MAX_VALUE
        repeat(240) { i -> free.advanceTo(1f+i/480f); narrowest=minOf(narrowest,GlassPoseExtents().also(free::extents).width) }
        assertTrue(narrowest>270f,"CalmFreeLanding changed: $narrowest")
    }

    /** The Phone bar as PhoneScene lays it out, in video px (3 px/dp): 8 dp item inset, 95 dp pill. */
    private val phoneBar: GlassSelectorBar = run {
        val width = 834f; val height = 186f; val inset = 24f; val density = 3f
        val slot = (width - inset * 2f) / 3f
        val rest = minOf(285f / 2f, (inset + slot / 2f - density).coerceAtLeast(density))
        val half = minOf(height / 2f - 12f, rest)
        GlassSelectorBar(width, height, inset, 3, height / 2f, rest, half,
            maxOf(half, height / 2f - density), half, rest, density, width)
    }

    /** One thrown lens: the finger (video x, one sample a 60 Hz frame from [firstFrame] on) and iOS's trailing edge after the page change
     * ([atMs] after it; [past] px beyond its resting place, negative while it is still behind). */
    private class Flick(val name: String, val down: Double, val downX: Float, val firstFrame: Int, val xs: FloatArray,
                        val up: Double, val upX: Float, val target: Int, val page: Double, val atMs: FloatArray, val past: FloatArray,
                        val limit: Float)

    /** Fingers fitted to iOS's lens centre on frames before the lift only (27 December); the trailing edges are measured at the lens's
     * middle rows. iOS's own flicks from this far differ from each other by 10.5 px rms (median of the pairs), hence the limit of 12.5.
     * With the trailing edge closing from the lift on ([GlassPoseSpec.releaseCarriedWidth] 0) the three far flicks are 19-31 px off. */
    private val flicks = listOf(
        // docs/2 8.622 s, page change 8.639 s
        Flick("8.622", 8.368, 742f, 503, floatArrayOf(
            742f,715.6f,705.6f,723.5f,758f,754.8f,736.4f,706.1f,670.3f,642.6f,564.3f,466.2f,376.8f),
            8.5957, 310.4f, 0, 8.6387, floatArrayOf(
            116f,133f,150f,166f,183f,199f,216f,233f,249f,266f,283f,299f,316f,333f,349f,366f,383f,399f,416f,433f,
            449f,466f,483f,499f,516f,533f,549f,566f,583f,599f,616f), floatArrayOf(
            -45f,-39f,-22f,-7f,1f,11f,19f,23f,28f,31f,33f,35f,35f,35f,33f,32f,30f,27f,24f,21f,18f,15f,12f,10f,8f,6f,
            3f,3f,3f,2f,1f), 12.5f),
        // docs/2 10.989 s, page change 10.989 s
        Flick("10.989", 10.435, 742f, 627, floatArrayOf(
            750.2f,754.2f,758.4f,762.1f,765.5f,756.8f,751.5f,752.1f,752.8f,749.5f,743.8f,738.9f,735.2f,732.6f,
            730.9f,729.8f,729f,730f,731.8f,733.4f,734f,733.3f,733.6f,738.7f,728.2f,714.7f,687f,652.9f,620.2f,556.1f,
            479.8f,409f,338.2f),
            10.988, 318.4f, 0, 10.989, floatArrayOf(
            116f,133f,149f,166f,183f,199f,216f,233f,249f,266f,283f,299f,316f,333f,349f,366f,383f,399f,416f,433f,
            449f,466f,483f,499f,516f,533f,549f,566f,583f,599f,616f), floatArrayOf(
            -79f,-72f,-58f,-42f,-28f,-14f,-4f,9f,18f,24f,30f,33f,36f,37f,37f,36f,35f,33f,31f,29f,27f,25f,23f,20f,
            18f,15f,12f,10f,8f,7f,5f), 12.5f),
        // docs/2 16.737 s, page change 16.754 s
        Flick("16.737", 16.483, 217f, 990, floatArrayOf(
            217f,213.7f,208.8f,201.9f,195.5f,196.2f,213.6f,258.7f,279.3f,353.7f,440.9f,528.1f,615.4f),
            16.702, 625.8f, 2, 16.7537, floatArrayOf(
            116f,133f,149f,166f,183f,199f,216f,233f,249f,266f,283f,299f,333f,349f,366f,383f,399f,416f,433f,449f,
            466f,499f,516f,533f), floatArrayOf(
            -34f,-22f,-12f,-1f,7f,15f,21f,25f,30f,32f,35f,34f,33f,30f,30f,27f,24f,21f,19f,16f,13f,8f,6f,5f), 12.5f),
        // docs/2 27.139 s, page change 27.139 s
        Flick("27.139", 26.301, 742f, 1579, floatArrayOf(
            746.9f,749.3f,751.4f,753.5f,755.2f,745.8f,741.6f,740.3f,739.6f,733.7f,723.8f,713f,705.5f,701.4f,698.5f,
            695.9f,693.7f,692.1f,691.2f,691f,690.9f,691.1f,691.7f,692.5f,693.6f,694.9f,696.2f,697.3f,698.4f,699.8f,
            701.4f,703.6f,705.5f,706.9f,710.9f,716.8f,723.7f,731f,737.8f,743.2f,746.5f,746.6f,742.4f,730.7f,704.3f,
            654.5f,575.3f,473.6f,363.6f,253.6f),
            27.138, 222.8f, 0, 27.139, floatArrayOf(
            133f,149f,166f,183f,199f,216f,233f,249f,283f,299f,316f,333f,349f,366f,383f,399f,433f,449f,466f,483f,
            499f,516f,533f,549f,566f,583f,599f,616f), floatArrayOf(
            -17f,-8f,2f,11f,17f,26f,32f,37f,43f,44f,46f,43f,42f,41f,38f,34f,28f,24f,20f,16f,13f,11f,8f,7f,5f,4f,3f,
            2f), 6f))

    /** A lens let go far from an end tab is carried there whole and closes only once it is there; a fast throw from as far (27.14 s) is as it was. */
    @Test fun calmCarriesAFarFlickToTheEndBeforeItCloses() {
        fun rmsOf(flick: Flick, spec: GlassPoseSpec): Double {
            val c = GlassPoseController(spec)
            val start = (0..2).minByOrNull { abs(phoneBar.centreOf(it) - (flick.downX - 63f)) }!!
            c.attach(phoneBar, null, null); c.snapToRest(start)
            // The knots are a frame apart; the panel reports twice a frame, along the line between them.
            val moves = mutableListOf<Pair<Double, Float>>()
            var at = flick.down; var x = flick.downX
            for (i in flick.xs.indices) {
                val t = (flick.firstFrame + i) / 60.0
                moves += (at + t) / 2 to (x + flick.xs[i]) / 2; moves += t to flick.xs[i]
                at = t; x = flick.xs[i]
            }
            val e = GlassPoseExtents()
            val edge = mutableListOf<Pair<Double, Float>>()
            var next = 0; var downSent = false; var dragging = false; var upSent = false
            var frame = (flick.down * 60).toInt()
            while (frame / 60.0 < flick.page + .7) {
                val t = frame / 60.0 + 5e-4
                if (!downSent && flick.down <= t) {
                    c.pointerDown(flick.downX - 63f, phoneBar.centreY, flick.down, true); c.retarget(start); downSent = true
                }
                while (downSent && next < moves.size && moves[next].first <= minOf(t, flick.up)) {
                    val (ms, px) = moves[next++]; c.pointerMove(px - 63f, phoneBar.centreY, ms)
                    // As GlassTabBar: past the touch slop (8 dp) the drag begins from the down, and the crossing move is applied again.
                    if (!dragging && abs(px - flick.downX) > 24f) {
                        dragging = true; c.beginDrag(flick.downX - 63f, phoneBar.centreY); c.pointerMove(px - 63f, phoneBar.centreY, ms)
                    }
                }
                if (!upSent && flick.up <= t) {
                    c.pointerMove(flick.upX - 63f, phoneBar.centreY, flick.up); c.pointerUp(flick.target); upSent = true
                }
                c.advanceFrameTo((frame / 60.0).toFloat())
                assertFalse(c.solverFailed, flick.name)
                c.extents(e)
                edge += frame / 60.0 to if (flick.target == 2) e.left + 63f - 600.5f else 359.5f - (e.right + 63f)
                frame++
            }
            assertTrue(upSent && next > 0, flick.name)
            val squares = flick.atMs.indices.sumOf { i ->
                val t = flick.page + flick.atMs[i] / 1000.0
                val k = edge.indexOfFirst { it.first >= t }
                val (t0, v0) = edge[k - 1]; val (t1, v1) = edge[k]
                ((v0 + (v1 - v0) * ((t - t0) / (t1 - t0)) - flick.past[i])).let { it * it }
            }
            return kotlin.math.sqrt(squares / flick.atMs.size)
        }
        for (flick in flicks) {
            val now = rmsOf(flick, GlassPoseSpec.Calm)
            println("CARRIED_FLICK ${flick.name} rms=$now closing from the lift=${rmsOf(flick, GlassPoseSpec.Calm.copy(releaseCarriedWidth = 0f))}")
            assertTrue(now < flick.limit, "docs/2 ${flick.name}: trailing edge $now px rms from iOS's, limit ${flick.limit}")
        }
    }

    /**
     * Calm (2026-10-14, second pass): video2's own first right- and left-wall throws, replayed
     * from a finger fitted so that our held lens runs along iOS's (bar-local x = video x - 63),
     * against the measured consecutive widths **at their own timestamps**, not re-aligned at the
     * narrowest frame. The trailing edge travels on underdamped toward the wall
     * ([GlassPoseSpec.releaseTrailingInOmega]) and keeps a share of its speed at the impact; the
     * earlier critical landing narrowed about 0.15 s early (rms 14.4 / 21.5 px on these series;
     * then 3.0 / 6.3; pass 12's held travel strain, 3.1 / 6.1).
     *
     * 25 December (#95): the first inferred finger (v2-script.txt) left our lens 110-145 px behind iOS's at 2.20 s and
     * 100-130 px at 4.20 s; the fitted one keeps it within about 25 px. On it the earlier landing
     * ([GlassPoseSpec.CalmWallLanding]) scores 5.8 / 8.8 px rms, today's 2.4 / 3.1, so both throws now have the right one's gates.
     */
    @Test fun calmLandsAgainstTheWallAndNarrowsFromBehind() {
        val right = floatArrayOf(241f,241f,242f,244f,247f,250f,253f,257f,261f,264f,267f,
            271f,274f,276f,278f,281f,282f,283f,284f,285f,285f,285f,285f,284f,284f,284f,284f,284f,285f)
        val left = floatArrayOf(239f,241f,242f,245f,248f,251f,255f,258f,262f,265f,269f,
            272f,274f,277f,278f,281f,282f,283f,284f,283f,283f,284f,284f)
        // Video x of the finger, one move a 60 Hz frame. The press is held (past the hold threshold) before it moves, so
        // the drag needs no separate beginDrag.
        fun throwOf(downMs: Int, downX: Float, firstFrame: Int, xs: FloatArray, upMs: Int) =
            listOf(Triple(downMs, "down", downX)) +
                xs.mapIndexed { i, x -> Triple(kotlin.math.round((firstFrame + i) * 1000f / 60f).toInt(), "move", x) } +
                Triple(upMs, "up", xs.last())
        val rightThrow = throwOf(1186, 217f, 72, floatArrayOf(
            207.9f,203.7f,199.3f,195.1f,191.2f,197.3f,202.7f,204.3f,204.2f,207.6f,213.5f,218.6f,222.4f,224.9f,
            226.2f,227.3f,228.0f,228.6f,228.6f,228.5f,228.2f,227.9f,227.6f,227.8f,227.8f,227.2f,227.0f,226.8f,
            226.9f,227.0f,226.8f,226.9f,227.0f,227.0f,227.1f,227.1f,227.2f,227.2f,227.2f,227.3f,227.3f,227.3f,
            227.5f,227.4f,227.4f,227.6f,227.7f,227.3f,225.1f,224.1f,226.2f,228.8f,234.9f,249.4f,272.5f,319.1f,
            398.9f,493.6f,583.7f,649.4f,691.1f,770.1f), 2224)
        val leftThrow = throwOf(3386, 742f, 204, floatArrayOf(
            751.3f,755.3f,759.3f,763.2f,766.9f,760.7f,754.8f,753.9f,754.0f,750.7f,744.8f,739.1f,734.5f,731.4f,
            729.8f,728.8f,728.0f,727.7f,728.1f,728.4f,728.7f,729.2f,729.5f,729.8f,730.3f,730.8f,731.1f,731.2f,
            731.4f,732.8f,737.5f,740.0f,737.3f,737.1f,740.3f,742.4f,743.9f,744.9f,745.1f,744.8f,741.4f,728.8f,
            718.6f,716.1f,693.3f,653.1f,588.4f,501.5f,414.4f,342.7f,292.2f,207.9f), 4257)
        val held = phoneBar.height * GlassPoseSpec.Calm.heldHeightRatio
        for ((events, series, start, tolerance) in listOf(
            Quad(rightThrow, right, 2.523333, 7f), Quad(leftThrow, left, 4.573333, 7f))) {
            val target = if (series === right) 2 else 0
            val c = GlassPoseController(GlassPoseSpec.Calm)
            c.attach(phoneBar, null, null); c.snapToRest(2 - target)
            val e = GlassPoseExtents()
            val widths = mutableListOf<Pair<Double, Float>>()
            var next = 0
            var frame = (events.first().first / 1000.0 * 60).toInt()
            while (frame / 60.0 < start + series.size / 60.0 + .4) {
                val t = frame / 60.0
                while (next < events.size && events[next].first / 1000.0 <= t) {
                    val (ms, op, x) = events[next++]
                    when (op) {
                        "down" -> { c.pointerDown(x - 63f, phoneBar.centreY, ms / 1000.0, true); c.retarget(2 - target) }
                        "move" -> c.pointerMove(x - 63f, phoneBar.centreY, ms / 1000.0)
                        "up" -> c.pointerUp(target)
                    }
                }
                c.advanceFrameTo(t.toFloat())
                assertFalse(c.solverFailed)
                c.extents(e)
                widths += t to e.width
                if (c.mode == GlassPoseMode.Released) {
                    val wall = if (target == 2) phoneBar.width else 0f
                    val lead = if (target == 2) e.right - wall else wall - e.left
                    // A formed lens presses past the wall by at most its formation's share of the
                    // give, and is back at the wall once it is the pill.
                    val give = GlassPoseSpec.Calm.releaseWallGive * phoneBar.height * c.formation
                    assertTrue(lead < give + 4f, "target=$target t=$t leading edge $lead px past the wall (give $give)")
                    assertTrue(e.height <= held + 1f, "target=$target t=$t landing grew taller than held")
                }
                frame++
            }
            var squares = 0.0
            for (i in series.indices) {
                val t = start + i / 60.0
                val k = widths.indexOfFirst { it.first >= t }
                val (t0, w0) = widths[k - 1]; val (t1, w1) = widths[k]
                val ours = w0 + (w1 - w0) * ((t - t0) / (t1 - t0)).toFloat()
                assertEquals(series[i], ours, tolerance, "target=$target t=$t width")
                squares += (ours - series[i]).toDouble().let { it * it }
            }
            val rms = kotlin.math.sqrt(squares / series.size)
            assertTrue(rms < 3.5, "target=$target width rms $rms")
            assertTrue(widths.filter { it.first > start }.maxOf { it.second } <= 285.5f, "unobserved width rebound")
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    /** A lens released still keeps its glass briefly ([GlassPoseSpec.releaseStillHoldSeconds]),
     * then loses it; the controller must not report idle in between, or a host's frame loop
     * sleeps with the lens formed (found in the GPU replay, 2026-10-14). */
    @Test fun aStillReleaseKeepsItsGlassBrieflyThenLosesIt() {
        val c = GlassPoseController(GlassPoseSpec.Calm)
        c.attach(phoneBar, null, null); c.snapToRest(0)
        c.pointerDown(phoneBar.centreOf(0), phoneBar.centreY, 0.0, true)
        c.advanceTo(.6f, .9f)
        assertTrue(c.isHeld && c.formation > .99f)
        c.pointerUp(0)
        var t = .6f
        while (t < .6f + GlassPoseSpec.Calm.releaseStillHoldSeconds - .02f) {
            t += 1f / 60f; c.advanceFrameTo(t)
            assertTrue(c.formation > .95f, "still release lost its glass early at $t")
            assertFalse(c.isIdle, "idle while holding its glass at $t")
        }
        while (c.formation > .01f && t < 2f) {
            assertFalse(c.isIdle, "idle with the lens still formed (${c.formation}) at $t")
            t += 1f / 60f; c.advanceFrameTo(t)
        }
        assertTrue(c.formation <= .01f, "the still-released lens never lost its glass")
        // The previous Calm loses it at once.
        val old = GlassPoseController(GlassPoseSpec.CalmCriticalLanding)
        old.attach(phoneBar, null, null); old.snapToRest(0)
        old.pointerDown(phoneBar.centreOf(0), phoneBar.centreY, 0.0, true); old.advanceTo(.6f, .9f)
        old.pointerUp(0); old.advanceTo(.7f)
        assertTrue(old.formation < .9f)
    }

    /** #103 (updating #106, audit item 104): IMG_6756's still-released lens (spec-103-holds.md,
     * three holds) begins decaying at release rather than freezing for 35 ms: rim E decays at ~64/s
     * (nearly gone by ~50-67 ms), outline env at ~46/s, fill at ~21/s. Formation falls smoothly at
     * releaseStillFadeOmega = 36/s from release while holdRim decays at 64/s. */
    @Test fun aStillReleaseLosesItsGlassAsQuicklyAsIos27() {
        val c = GlassPoseController(GlassPoseSpec.Calm)
        c.attach(phoneBar, null, null); c.snapToRest(0)
        c.pointerDown(phoneBar.centreOf(0), phoneBar.centreY, 0.0, true)
        c.advanceTo(.6f, .9f)
        assertTrue(c.isHeld && c.formation > .99f)
        c.pointerUp(0)
        c.advanceFrameTo(.625f)
        assertTrue(c.formation in .72f..0.84f, "unexpected formation 25 ms after lift: ${c.formation}")
        assertTrue(c.holdRim in .46f..0.60f, "unexpected rim weight 25 ms after lift: ${c.holdRim}")
        c.advanceFrameTo(.665f)
        assertTrue(c.formation in .26f..0.38f, "unexpected formation 65 ms after lift: ${c.formation}")
        assertTrue(c.holdRim < .12f, "rim still active 65 ms after lift: ${c.holdRim}")
        c.advanceFrameTo(.71f)
        assertTrue(c.formation < .12f, "still formed 110 ms after lift: ${c.formation}")
        assertTrue(c.holdRim < .02f, "rim still present 110 ms after lift: ${c.holdRim}")
        c.advanceFrameTo(.77f)
        assertTrue(c.formation < .02f, "still formed 170 ms after lift: ${c.formation}")
    }

    /** #106, audit item 107: a still press forms no lens before it becomes a hold (iOS shows none
     * before ~100 ms in IMG_6756), then rises at heldFormRiseOmega and the body grows with it.
     *
     * 20 November: the windows follow iOS's lens itself, not only its fill. On all three still holds of IMG_6756
     * (34.6, 37.0, 39.4 s) iOS's lens stands 5 px proud of its bar 183 ms after the touch, 6 px at 200 ms and 10 of
     * its final 11-12 px at 250 ms, with its fill at 43 of 49-52 levels at 183 ms. "About half formed by 180 ms"
     * (the earlier window, .4-.65) left ours growing 133 ms late: proud of the bar from 300 ms, full at 433. So the
     * formation is about three quarters at 182 ms, and the body has made about four fifths of its growth by 200 ms
     * (iOS 81 %: 210 of 221 px from a 162 px rest) and nearly all of it by 250 ms (iOS 95 %). */
    @Test fun aStillPressFormsOnlyOnceItIsAHold() {
        // The wait of a press that has to tell a tap from a hold. A press on the selected tab no longer waits (27 December,
        // [GlassPoseSpec.selectedPressSeconds], GlassSelectedPressTest); this one lies there so that nothing travels.
        val c = GlassPoseController(GlassPoseSpec.Calm.copy(selectedPressSeconds = 0f))
        c.attach(phoneBar, null, null); c.snapToRest(0)
        val e = GlassPoseExtents()
        c.extents(e)
        val rest = e.height
        c.pointerDown(phoneBar.centreOf(0), phoneBar.centreY, 0.0, true)
        c.advanceFrameTo(.09f)
        assertFalse(c.isHeld, "held before the threshold")
        assertEquals(0f, c.formation, 1e-4f, "formed before the hold")
        c.advanceFrameTo(.115f)
        assertTrue(c.isHeld, "not held at 115 ms")
        c.advanceFrameTo(.182f)
        assertTrue(c.formation in .65f..0.9f, "formation at 182 ms: ${c.formation}")
        c.advanceFrameTo(.2f)
        c.extents(e)
        val at200 = e.height
        c.advanceFrameTo(.25f)
        c.extents(e)
        val at250 = e.height
        c.advanceFrameTo(.3f)
        assertTrue(c.formation > .93f, "not formed by 300 ms: ${c.formation}")
        c.advanceFrameTo(.8f)
        c.extents(e)
        val held = e.height
        val grown200 = (at200 - rest) / (held - rest)
        val grown250 = (at250 - rest) / (held - rest)
        assertTrue(grown200 in .7f..0.95f, "body growth at 200 ms: $grown200 (iOS 0.81)")
        assertTrue(grown250 > .88f, "body growth at 250 ms: $grown250 (iOS 0.95)")
    }

    @Test fun regrabCarriesTheVelocityOfTheShapeAwareCentre() {
        for(reverse in listOf(false,true)) for(time in listOf(.96f,1.05f,1.14f,1.3f)) {
            val c=throwing(reverse)
            val h=1f/9600f
            c.advanceTo(time-h)
            val x0=c.centreX
            c.advanceTo(time)
            val x1=c.centreX
            val velocity=c.centreVelocityX
            assertEquals((x1-x0)/h,velocity,8f,"stored velocity differs from centre derivative")
            val before=GlassPoseExtents().also(c::extents)
            c.pointerDown(c.centreX,bar.centreY,time.toDouble(),true)
            val after=GlassPoseExtents().also(c::extents)
            assertEquals(x1,c.centreX,0f)
            assertEquals(velocity,c.centreVelocityX,0f)
            assertEquals(before.width,after.width,0f)
            c.advanceTo(time+h)
            assertTrue(abs(c.centreX-x1)<2f,"re-grab jumps after its first advance")
            assertFalse(c.solverFailed)
        }
    }

    /** Heights of the lens from the lift on, every 1/120 s for 0.8 s: dragged off its tab at [slotsPerSecond] and let go 0.4 slots before [target]. */
    private fun landingHeights(spec: GlassPoseSpec, slotsPerSecond: Float, target: Int): FloatArray {
        val c = GlassPoseController(spec); val e = GlassPoseExtents(); val dt = 1f / 120f
        c.attach(phoneBar, null, null); c.snapToRest(target - 1)
        var x = phoneBar.centreOf(target - 1); val stop = phoneBar.centreOf(target) - .4f * phoneBar.slotWidth
        c.pointerDown(x, phoneBar.centreY, 0.0, true)
        var t = 0f
        while (t < .5f) { t += dt; c.advanceFrameTo(t) }
        while (x < stop) {
            x = minOf(stop, x + slotsPerSecond * phoneBar.slotWidth * dt); t += dt
            c.pointerMove(x, phoneBar.centreY, t.toDouble()); c.advanceFrameTo(t)
        }
        c.pointerUp(target)
        return FloatArray(96) { t += dt; c.advanceFrameTo(t); assertFalse(c.solverFailed); c.extents(e); e.height }
    }

    /** Tabs 24 dp inside the bar never bring the lens near the bar's end: it closes to the resting pill all the same. */
    @Test fun aFlickClosesWhereTheTabsAreFarInsideTheBar() {
        val inset = 72f; val width = 1200f; val height = 186f; val slot = (width - inset * 2f) / 3f
        val bar = GlassSelectorBar(width, height, inset, 3, height / 2f, slot / 2f, height / 2f - 12f, height / 2f - 3f,
            height / 2f - 12f, slot / 2f, 3f, width)
        for (target in listOf(0, 2)) {
            val c = GlassPoseController(GlassPoseSpec.Calm); val e = GlassPoseExtents(); val dt = 1f / 120f
            c.attach(bar, null, null); c.snapToRest(target); c.extents(e)
            val rest = e.right - e.left
            c.snapToRest(1)
            var x = bar.centreOf(1); var t = 0f
            val stop = (x + bar.centreOf(target)) / 2f
            c.pointerDown(x, bar.centreY, 0.0, true)
            while (t < .5f) { t += dt; c.advanceFrameTo(t) }
            while (x != stop) {
                x = if (stop > x) minOf(stop, x + 4f * slot * dt) else maxOf(stop, x - 4f * slot * dt); t += dt
                c.pointerMove(x, bar.centreY, t.toDouble()); c.advanceFrameTo(t)
            }
            c.pointerUp(target)
            repeat(360) { t += dt; c.advanceFrameTo(t) }
            assertFalse(c.solverFailed); c.extents(e)
            assertEquals(rest, e.right - e.left, 1f, "tab $target: the pill 3 s after the flick")
        }
    }

    /**
     * iOS's lens let go at 2.5 slots/s onto the middle tab (docs/2 6.79 s, bar 186 px): 181 px tall at the lift, 164 at 0.12 s,
     * 173 at 0.25-0.33 s, 157-159 from 0.6 s on. Ours stood over the bar for 0.35 s, on an end tab too when it was let go at .5-.65
     * slots/s. The speeds other than 2.5 have no recording: they are held to the bar's height only.
     */
    @Test fun aMovingLensLandsInsideTheBarOnEveryTab() {
        for (target in 1..2) for (speed in listOf(.55f, .7f, 1f, 1.5f, 2.5f, 4f)) {
            val h = landingHeights(GlassPoseSpec.Calm, speed, target)
            val tallest = h.drop(12).max()
            assertTrue(tallest <= phoneBar.height, "tab $target at $speed slots/s: $tallest px tall after 0.1 s")
        }
        val h = landingHeights(GlassPoseSpec.Calm, 2.5f, 1)
        println("MIDDLE_LANDING " + h.filterIndexed { i, _ -> i % 6 == 5 }.joinToString(" ") { "%.0f".format(it) })
        assertTrue(h[14] in 164f..180f, "at 0.125 s: ${h[14]}")
        assertEquals(173f, h.slice(29..39).average().toFloat(), 6f, "the rebound, 0.25-0.33 s")
        val unsquashed = landingHeights(GlassPoseSpec.Calm.copy(releaseSquashMiddle = 0f), 2.5f, 1)
        assertTrue(unsquashed.drop(12).max() > phoneBar.height + 10f, "the squash is what keeps it inside")
    }

    /** The pill's blur is whole on the resting pill and gone, but for the lens's own .5 dp, where the body meets the bar's edge. */
    @Test fun theRestingPillsBlurEndsAtTheBarsEdge() {
        val c = GlassPoseController(GlassPoseSpec.Calm); c.attach(phoneBar, null, null); c.snapToRest(1)
        val rest = GlassPoseExtents().also(c::extents).height
        assertEquals(5f, glassPillBlur(GlassCalmPillBlur, c.pillRoom(rest)).value, .01f)
        assertEquals(2.75f, glassPillBlur(GlassCalmPillBlur, c.pillRoom((rest + phoneBar.height) / 2f)).value, .01f)
        for (height in listOf(phoneBar.height, 220f)) assertEquals(.5f, glassPillBlur(GlassCalmPillBlur, c.pillRoom(height)).value, 1e-4f)
        assertEquals(.5f, glassPillBlur(.5.dp, 1f).value, 0f)
    }
}
