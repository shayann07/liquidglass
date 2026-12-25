package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Native output PTS and inspected cross-section centres, not recovered pointer times. */
class GlassPhoneTapTimingTest {
    private fun createBar(s: Float=1f)=GlassSelectorBar(834f*s,186f*s,21.75f*s,3,93f*s,
        139f*s,83.75f*s,90f*s,150f*s,150f*s,3f*s,800f*s)
    private val bar=createBar()

    private fun trace(spec: GlassPoseSpec, start: Int = 2, target: Int = 1): List<FloatArray> {
        val c = GlassPoseController(spec)
        c.attach(bar,null,null); c.snapToRest(start)
        c.pointerDown(bar.centreOf(target),bar.centreY,0.0,true); c.retarget(target)
        var released = false
        return (0..960).map { i ->
            val t = i/960f
            if (!released && t >= .04f) { c.advanceTo(.04f); c.pointerUp(target); released=true }
            c.advanceTo(t)
            assertFalse(c.solverFailed)
            val e = GlassPoseExtents().also(c::extents)
            floatArrayOf(t,c.centreX+62f,e.width,e.height)
        }
    }

    @Test fun consecutiveShortTripsFollowOneAlignedTrajectory() {
        // Both windows/failed probes and SHA/PTS provenance are retained in the short-tap
        // research packet. Fit ONE time offset per complete sequence; no per-frame rematch.
        // Finger timing is absent, and pinning the final optical edge exactly magnifies its
        // small spatial uncertainty earlier in the trip. Both candidate and old model get
        // the same one-parameter alignment, and the old response must still fail the gate.
        // 8px allows optical-centre, shared-bar transform and authored resting-origin error.
        val episodes = listOf(
            arrayOf(floatArrayOf(-.15f,735f),floatArrayOf(-.133333f,715.5f),
                floatArrayOf(-.116666f,690.5f),floatArrayOf(-.1f,662.5f),
                floatArrayOf(-.083333f,635f),floatArrayOf(-.066666f,608.5f),
                floatArrayOf(-.05f,584f),floatArrayOf(-.016666f,544f),floatArrayOf(0f,529.5f)),
            arrayOf(floatArrayOf(-.133333f,735.5f),floatArrayOf(-.116667f,718f),
                floatArrayOf(-.1f,693.5f),floatArrayOf(-.083333f,666.5f),
                floatArrayOf(-.066667f,639f),floatArrayOf(-.05f,613.5f),
                floatArrayOf(-.033333f,591f),floatArrayOf(-.016667f,570.5f),floatArrayOf(0f,555f)),
        )
        fun errors(model: List<FloatArray>, source: Array<FloatArray>): FloatArray {
            fun at(time: Float): Float {
                if(time<=0f) return model.first()[1]
                val i=(time*960f).toInt().coerceAtMost(model.lastIndex-1)
                val lo=model[i]; val hi=model[i+1]
                return lo[1]+(time-lo[0])/(hi[0]-lo[0])*(hi[1]-lo[1])
            }
            // 0.1ms search precision is much smaller than the native16.7/33.3ms samples.
            val shift=(0..3500).minBy { i ->
                source.sumOf { (relative,x) -> val d=at(i*.0001f+relative)-x; (d*d).toDouble() }
            }*.0001f
            return source.map { (relative,x) -> at(shift+relative)-x }.toFloatArray()
        }
        val model=trace(GlassPoseSpec.Calm)
        val old=trace(GlassPoseSpec.Calm.copy(tapShortTripRate=1f))
        for ((episode, source) in episodes.withIndex()) {
            val error=errors(model,source); val oldError=errors(old,source)
            val rms=sqrt(error.map { it*it }.average())
            val oldRms=sqrt(oldError.map { it*it }.average())
            println("PHONE_SHORT_TIMING episode=$episode rms=$rms max=${error.maxOf(::abs)} oldRms=$oldRms")
            assertTrue(error.all { abs(it)<=8f },"episode$episode error=${error.toList()}")
            assertTrue(rms<4.5,"episode$episode RMS$rms")
            assertTrue(oldRms>12,"the unchanged response should still fail this evidence gate")
        }
    }

    @Test fun longTripRunsAtItsOwnRate() {
        // The slot-rate law Calm ran until the trip-length law (tapDistanceLaw): one rate per trip length.
        val slotLaw=GlassPoseSpec.Calm.copy(tapDistanceLaw=false)
        val current=trace(slotLaw,0,2)
        // The one-slot rate does not reach a two-slot trip.
        val shortOnly=trace(slotLaw.copy(tapShortTripRate=1f),0,2)
        for(i in current.indices) for(axis in 1..3) {
            assertEquals(shortOnly[i][axis],current[i][axis],0f,"long trip sample$i axis$axis")
        }
        // The two-slot clock (#70): 120 ms in, the trip is clearly nearer its tab than at the historical clock.
        val historical=trace(slotLaw.copy(tapLongTripRate=1f),0,2)
        val destination=current.last()[1]; val k=115
        assertTrue(abs(current[k][1]-destination) < abs(historical[k][1]-destination)-5f,
            "two-slot trip at 120 ms: ${current[k][1]} against the historical ${historical[k][1]}, tab at $destination")
        assertTrue(current.last()[1] > current.first()[1])
    }

    @Test fun twoSlotTripFollowsTheRecordedOne() {
        // Calm's trip-length law against iOS 27's two-tab tap on IMG_7321 (22 December 2026): the lens centre is
        // 305 / 432 / 540 / 661 / 686 / 715 px at 33 / 67 / 100 / 133 / 167 / 200 ms after the bar first reacts, on
        // a trip from 217 to 742 px, so 0.168 / 0.410 / 0.615 / 0.846 / 0.893 / 0.949 of the way. The bar reacts
        // one frame after the touch. Read by eye from frames at 0.6 scale, good to about 15 px (0.03); the
        // tolerance adds the model's own largest miss (0.06 at 100 ms). The 133 ms share was 0.846 by eye; both ends
        // tracked edge by edge on two other recordings give 0.788 (50 ms press) and 0.734 (17 ms press) there; the
        // first agrees with the eye within 0.05 at 67, 100, 167 and 200 ms (its trailing end could not be read at 33),
        // so its 0.788 replaces 0.846 (#247, 24 December 2026). The slot-rate law is 0.25 ahead at 33 ms.
        val calm=trace(GlassPoseSpec.Calm,0,2)
        val from=calm.first()[1]; val to=calm.last()[1]
        val recorded=listOf(.050f to .168f, .083f to .410f, .117f to .615f, .150f to .788f, .183f to .893f, .217f to .949f)
        for ((t,share) in recorded) {
            val got=(calm[(t*960f+.5f).toInt()][1]-from)/(to-from)
            assertEquals(share,got,.07f,"two-slot trip ${(t*1000).toInt()} ms after the touch")
        }
        val slotLaw=trace(GlassPoseSpec.Calm.copy(tapDistanceLaw=false),0,2)
        assertTrue((slotLaw[48][1]-from)/(to-from) > .168f+.2f,"the slot-rate law leaves the line too fast")
    }

    @Test fun shortTripCadenceScaleAndDirectionStayConsistent() {
        fun samples(hz:Int, scale:Float, reverse:Boolean):List<FloatArray> {
            val b=createBar(scale);val start=if(reverse)2 else 0
            val c=GlassPoseController(GlassPoseSpec.Calm)
            c.attach(b,null,null);c.snapToRest(start);c.retarget(1)
            val result=mutableListOf<FloatArray>()
            for(i in 0..hz*2) {
                c.advanceFrameTo(i.toFloat()/hz)
                assertFalse(c.solverFailed)
                if(i%(hz/30)==0) {
                    val e=GlassPoseExtents().also(c::extents)
                    result+=floatArrayOf(abs(c.centreX-b.centreOf(start))/scale,e.width/scale,e.height/scale)
                }
            }
            assertTrue(c.isIdle,"$hz Hz scale$scale reverse$reverse")
            return result
        }
        val reference=samples(120,1f,false)
        for(hz in listOf(30,60,90,120)) for(scale in listOf(.5f,1f,2f)) for(reverse in listOf(false,true)) {
            val current=samples(hz,scale,reverse)
            for(i in current.indices) for(axis in 0..2)
                assertEquals(reference[i][axis],current[i][axis],.8f,"$hz Hz scale$scale reverse$reverse at$i/$axis")
        }
    }

    @Test fun shortTripRegrabPreservesActualCentreVelocity() {
        for(t in listOf(.04f,.07f,.12f,.20f)) {
            val c=GlassPoseController(GlassPoseSpec.Calm)
            c.attach(bar,null,null);c.snapToRest(2);c.retarget(1)
            val h=1f/9600f
            c.advanceTo(t-h);val before=c.centreX
            c.advanceTo(t);val x=c.centreX;val velocity=c.centreVelocityX
            assertEquals((x-before)/h,velocity,8f,"physical-time derivative at$t")
            val shape=GlassPoseExtents().also(c::extents)
            c.pointerDown(x,bar.centreY,t.toDouble(),true)
            val after=GlassPoseExtents().also(c::extents)
            assertEquals(x,c.centreX,0f);assertEquals(velocity,c.centreVelocityX,0f)
            assertEquals(shape.width,after.width,0f);assertEquals(shape.height,after.height,0f)
            c.advanceTo(t+h);assertFalse(c.solverFailed)
            assertTrue(abs(c.centreX-x)<1f)
        }
    }

    /** t, left, right, transit appearance, centre: a tap from [start] to [target] released after 40 ms. */
    private fun edges(spec: GlassPoseSpec, start: Int, target: Int): List<FloatArray> {
        val c = GlassPoseController(spec)
        c.attach(bar,null,null); c.snapToRest(start)
        c.pointerDown(bar.centreOf(target),bar.centreY,0.0,true); c.retarget(target)
        var released = false
        return (0..1440).map { i ->
            val t = i/960f
            if (!released && t >= .04f) { c.advanceTo(.04f); c.pointerUp(target); released=true }
            c.advanceTo(t)
            assertFalse(c.solverFailed)
            val e = GlassPoseExtents().also(c::extents)
            floatArrayOf(t,e.left,e.right,c.transitAppearance,c.centreX)
        }
    }

    @Test fun tapLandingOnAnEndTabStopsAtTheEndWall() {
        // #70: a two-slot tap's leading end ran about 10 px past the bar's end for three or four frames; iOS's does not.
        val calm=GlassPoseSpec.Calm; val free=calm.copy(tapEndWallReach=-1f)
        assertTrue(calm.tapEndWallReach >= 0f,"the wall is on in Calm")
        val allowed=(calm.tapEndWallReach+calm.tapEndWallKnee)*bar.height+.5f
        // Last tab: the right end; first tab: the mirror.
        val on=edges(calm,0,2); val off=edges(free,0,2)
        val rest=on.last()[2]
        assertEquals(off.last()[2],rest,.5f,"the resting body is the same with and without the wall")
        assertTrue(on.maxOf { it[2] } <= rest+allowed,"leading end ${on.maxOf { it[2] }} against rest $rest + $allowed")
        val onBack=edges(calm,2,0); val offBack=edges(free,2,0)
        val restBack=onBack.last()[1]
        assertTrue(onBack.minOf { it[1] } >= restBack-allowed,"leading end ${onBack.minOf { it[1] }} against rest $restBack - $allowed")
        // Under Calm's trip-length law the body arrives slowly and the wall has little to take: the end passes it
        // by 1.7 px less with the wall than without (22 December 2026). The 10 px of #70 belong to the slot-rate
        // law, where the wall is still scored.
        assertTrue(off.maxOf { it[2] } <= on.maxOf { it[2] }+3f,"Calm's own trip barely meets the wall: ${off.maxOf { it[2] }}")
        assertTrue(offBack.minOf { it[1] } >= onBack.minOf { it[1] }-3f)
        val slot=calm.copy(tapDistanceLaw=false,tapSpineFallOmega=12f) /* the slot law's own fall rate */; val slotFree=slot.copy(tapEndWallReach=-1f)
        val slotOn=edges(slot,0,2); val slotOff=edges(slotFree,0,2)
        assertTrue(slotOn.maxOf { it[2] } <= slotOn.last()[2]+allowed)
        assertTrue(slotOff.maxOf { it[2] } > slotOn.maxOf { it[2] }+2f,"without the wall the end overshoots further: ${slotOff.maxOf { it[2] }}")
        val slotOnBack=edges(slot,2,0); val slotOffBack=edges(slotFree,2,0)
        assertTrue(slotOffBack.minOf { it[1] } < slotOnBack.minOf { it[1] }-2f)
        // The wall shortens the body, not its pigment: the transit appearance is the free tap's at every step.
        for(i in on.indices) {
            // .005: the walled tap settles, and snaps to rest, a few samples before the free one's last .002.
            assertEquals(off[i][3],on[i][3],5e-3f,"transit appearance at sample $i (0->2)")
            assertEquals(offBack[i][3],onBack[i][3],5e-3f,"transit appearance at sample $i (2->0)")
        }
    }

    @Test fun endWallIsTheSameAtEveryFrameRate() {
        // The wall takes per simulation step; a frame's short remainder step must not count as a whole one.
        fun peak(hz: Int): Float {
            val c = GlassPoseController(GlassPoseSpec.Calm)
            c.attach(bar,null,null); c.snapToRest(0); c.retarget(2)
            var most = 0f
            for(i in 0..hz) { c.advanceFrameTo(i.toFloat()/hz); assertFalse(c.solverFailed)
                if(i%(hz/30)==0) most = maxOf(most, GlassPoseExtents().also(c::extents).right) }
            return most
        }
        val reference=peak(120)
        for(hz in listOf(30,60,90,240)) assertEquals(reference,peak(hz),.5f,"leading end peak at $hz Hz")
    }

    @Test fun tapLandingOnAMiddleTabNeverMeetsTheWall() {
        val on=edges(GlassPoseSpec.Calm,0,1); val off=edges(GlassPoseSpec.Calm.copy(tapEndWallReach=-1f),0,1)
        for(i in on.indices) for(axis in 1..4) assertEquals(off[i][axis],on[i][axis],0f,"sample $i axis $axis")
    }
}
