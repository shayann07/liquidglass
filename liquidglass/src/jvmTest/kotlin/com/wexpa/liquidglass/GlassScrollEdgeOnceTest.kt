package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** Android draws an edge's strip into a layer of its own. The picture is the same as without one. */
@OptIn(ExperimentalTestApi::class)
class GlassScrollEdgeOnceTest {
    init { startTestGraphics() }

    private fun picture(once: Boolean, dark: Boolean, amount: Float, density: Float, edges: GlassScrollEdges): List<Color> {
        val before = glassMixesEdgeOnce
        glassMixesEdgeOnce = once
        try {
            var out = emptyList<Color>()
            runSkikoComposeUiTest(size = Size(330f, 401f), density = Density(density), testTimeout = 5.minutes) {
                val ground = if (dark) Color.Black else Color.White
                setContent {
                    Box(Modifier.fillMaxSize().background(ground)) {
                        Box(Modifier.fillMaxSize().glassScrollEdge(ground, edges, inverted = dark, topIntensity = { amount })) {
                            Column(Modifier.fillMaxSize()) {
                                for (i in 0 until 8) {
                                    BasicText("Row $i of the page", style = TextStyle(color = if (dark) Color.White else Color.Black, fontSize = 14.sp))
                                    Box(Modifier.fillMaxWidth(.7f).height(17.dp).background(Color(255, 40 * (i % 5), 85)))
                                }
                            }
                        }
                    }
                }
                waitForIdle()
                val map = onRoot().captureToImage().toPixelMap()
                out = List(map.width * map.height) { map[it % map.width, it / map.width] }
            }
            return out
        } finally { glassMixesEdgeOnce = before }
    }

    private fun same(dark: Boolean, amount: Float, density: Float, edges: GlassScrollEdges) {
        val direct = picture(false, dark, amount, density, edges)
        val once = picture(true, dark, amount, density, edges)
        val most = direct.zip(once).maxOf { (a, b) -> maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue)) * 255f }
        assertTrue(most <= 1.01f, "differs by $most of 255")
        assertTrue(direct != picture(false, dark, 0f, density, edges), "the edge draws something")
    }

    @Test fun darkFull() = same(dark = true, amount = 1f, density = 2f, GlassScrollEdges.Top)
    @Test fun darkHalfWay() = same(dark = true, amount = .5f, density = 2f, GlassScrollEdges.Top)
    @Test fun lightBothEdges() = same(dark = false, amount = 1f, density = 2f, GlassScrollEdges.Both)
    @Test fun aBandThatEndsBetweenPixels() = same(dark = false, amount = .7f, density = 2.625f, GlassScrollEdges.Both)
}
