package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * A selector's node holds the widest body its bar can stretch it to; its three full-resolution passes run only over the body
 * it has now (#250). The pictures are the same as with the whole node drawn, at full and at lowered resolution.
 */
@OptIn(ExperimentalTestApi::class)
class GlassLensAreaTest {
    private fun pictures(dark: Boolean, scale: Float, area: (Rect, Rect) -> Rect): List<IntArray> {
        val out = ArrayList<IntArray>()
        glassLensAreaProbe = area
        try {
            runComposeUiTest(testTimeout = 6.minutes) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f)) {
                        val state = rememberLiquidGlassState(if (dark) Color.Black else Color.White, renderScale = scale)
                        Box(Modifier.size(320.dp, 130.dp).testTag("scene")) {
                            Row(Modifier.fillMaxSize().liquidGlassSource(state)) {
                                repeat(16) { i -> Box(Modifier.width(20.dp).fillMaxHeight()
                                    .background(if (i % 2 == 0) Color(0xff16334c) else Color(0xffd8b070))) }
                            }
                            GlassTabBar(state, 3, 0, {}, Modifier.align(Alignment.Center).width(270.dp),
                                style = GlassTabBarStyle.Calm(dark = dark)) { _, _ ->
                                Box(Modifier.offset(y = (-6).dp).size(22.dp).background(if (dark) Color.White else Color.Black))
                            }
                        }
                    }
                }
                val bar = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
                fun picture(ms: Long) {
                    mainClock.advanceTimeBy(ms)
                    out += onNodeWithTag("scene").captureToImage().toPixelMap().buffer.copyOf()
                }
                picture(100)
                bar.performTouchInput { down(Offset(45f, height / 2f)) }
                picture(80); picture(500)
                for (x in listOf(90f, 160f, 225f)) { bar.performTouchInput { moveTo(Offset(x, height / 2f + 6f)) }; picture(48) }
                bar.performTouchInput { up() }
                picture(64); picture(120)
            }
        } finally { glassLensAreaProbe = null }
        return out
    }

    @Test fun aLensDrawnOnlyWhereItIsLooksTheSame() {
        for (dark in listOf(false, true)) for (scale in listOf(1f, .4f)) {
            val shares = ArrayList<Float>()
            val cut = pictures(dark, scale) { reach, whole -> shares += reach.width * reach.height / (whole.width * whole.height); reach }
            val whole = pictures(dark, scale) { _, all -> all }
            for (i in whole.indices) assertContentEquals(whole[i], cut[i], "dark $dark, scale $scale, picture $i")
            println("LENS_AREA dark $dark scale $scale: ${"%.2f".format(shares.min())} to ${"%.2f".format(shares.max())} of the node, ${whole.size} pictures")
            assertTrue(shares.min() < .7f, "the lens still fills its node: $shares")
        }
    }
}
