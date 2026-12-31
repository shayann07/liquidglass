package com.wexpa.liquidglass

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test

class ProbeSliderTest {
    private val density = 3f
    private fun run(wait: Float, place: Float, step: Double, advance: Boolean) {
        val track = DpSize(141.dp, 28.dp); val rest = DpSize(37.dp, 24.dp); val held = DpSize(57.7.dp, 38.4.dp)
        val c = GlassPoseController(glassBubbleSpec(GlassBubbleTravel(28.dp, rest, held, 9.dp, wait = wait)))
        val bar = glassBubbleTrackOf(Density(density), track, rest, held, 0)
        bar.restAt = bar.firstCentre + (bar.lastCentre - bar.firstCentre) * place
        val index = if (place <= 0f) 0 else if (place >= 1f) bar.count - 1 else 1
        c.attach(bar, null, null, 0f); c.snapToRest(index)
        c.pointerDown(c.centreX, bar.centreY, 0.0, eligible = true)
        val e = GlassPoseExtents()
        var t = 0.0; var first = -1.0; val h = ArrayList<String>()
        while (t < .2) {
            t += step
            if (advance) c.advanceFrameTo(t.toFloat()) else c.advanceTo(t.toFloat())
            c.extents(e)
            val d = e.height / density
            if (first < 0 && d > 24.5f) first = t
            if (step > .01) h += "%.2f".format(d)
        }
        println("PROBE ctl wait=$wait place=$place step=${"%.5f".format(step)} holdAfter=${c.holdAfterSeconds} firstOverHalfDp=${"%.4f".format(first)} $h")
    }

    @Test fun split() {
        for (wait in listOf(.030f, 0f)) for (place in listOf(.5f, 0f, 1f)) { run(wait, place, 1.0 / 960, false); run(wait, place, .016, true) }
    }
}
