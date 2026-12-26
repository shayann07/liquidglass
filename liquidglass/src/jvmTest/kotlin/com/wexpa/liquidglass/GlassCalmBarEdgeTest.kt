package com.wexpa.liquidglass

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The dark Calm bar's edge (#247). On iOS the page text under the bar is bent away in the last ten pixels above its bottom
 * edge: rows 0.5 / 1.5 / 2.5 / 3.5 px inside show the page 78.5 / 70.5 / 65.5 / 62.5 px inside (docs/2 0.5 s, by correlating
 * those rows with the page), softly, and the round ends follow the same map.
 */
class GlassCalmBarEdgeTest {
    init { startTestGraphics() }

    private val pad = 40
    private val r = 93f // the bar's 31 dp ends at 3x
    private val w = 834
    private val h = 186

    private fun bar(softDetail: Float, blur: Float, backdrop: (Int, Int) -> Int) = GlassRender.render(
        width = w, height = h, pad = pad, refractBand = GlassMaterial.BEVEL_RATIO * r,
        radii = FloatArray(4) { r }, profile = 1f, formation = 0f, restMap = 1f, foldCorners = 2f,
        edgeLight = 0f, counterLight = 0f, bevel = 0f, softDetail = softDetail, blur = blur, detailCross = 0f,
        backdrop = backdrop,
    )

    private fun grey(v: Int) = v.coerceIn(0, 255).let { (it shl 16) or (it shl 8) or it }

    @Test
    fun onlyTodaysDarkCalmBarRestsOnTheMeasuredMap() {
        assertEquals(GlassRestMap.Measured, GlassTabBarStyle.Calm(dark = true).bar.restMap)
        assertEquals(GlassRestMap.Measured, GlassTabBarStyle.CalmClear(dark = true).bar.restMap)
        for (kept in listOf(GlassTabBarStyle.CalmRecordedSpace(dark = true), GlassTabBarStyle.V3(dark = true),
            GlassTabBarStyle.Measured(dark = true))) assertEquals(GlassRestMap.Legacy, kept.bar.restMap)
    }

    @Test
    fun itsBottomEdgeShowsThePageFromFurtherInside() {
        val lh = h + 2 * pad
        val px = bar(softDetail = 1f, blur = 0f) { _, y -> grey(y * 255 / (lh - 1)) }
        val lw = w + 2 * pad
        // iOS's rows 1.5, 2.5 and 3.5 px inside the edge; the outermost is under the displacement fade.
        for ((d, inside) in listOf(1 to 70.5f, 2 to 65.5f, 3 to 62.5f)) {
            val y = pad + h - 1 - d
            val shown = GlassRender.luma(px[y * lw + pad + w / 2]) * (lh - 1) / 255f
            val depth = pad + h - shown - .5f
            assertTrue(abs(depth - inside) <= 5f, "row $d px in shows the page $depth px inside, iOS $inside")
        }
    }

    @Test
    fun theTextItMirrorsThereIsSoft() {
        fun contrast(softDetail: Float): Float {
            val px = bar(softDetail, blur = 12f) { x, _ -> if (x / 5 % 2 == 0) 0xFFFFFF else 0 }
            val lw = w + 2 * pad
            val row = FloatArray(200) { GlassRender.luma(px[(pad + h - 4) * lw + pad + w / 2 - 100 + it]).toFloat() }
            val mean = row.average().toFloat()
            return sqrt(row.map { (it - mean) * (it - mean) }.average()).toFloat()
        }
        val soft = contrast(1f)
        val crisp = contrast(0f)
        println("CALM_BAR_EDGE contrast soft=$soft crisp=$crisp")
        assertTrue(soft < .6f * crisp, "the edge's copy is as crisp ($soft) as an unsoftened one ($crisp)")
    }
}
