package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** In a right-to-left layout glass, and what lies on it, is drawn where the element is laid out. */
@OptIn(ExperimentalTestApi::class)
class GlassRightToLeftPlacementTest {
    private val out = File("build/reports/atlas/right-to-left").apply { mkdirs() }

    private fun ComposeUiTest.shot(name: String): BufferedImage =
        onNodeWithTag("scene").captureToImage().toAwtImage().also { ImageIO.write(it, "png", File(out, "$name.png")) }

    private fun BufferedImage.rgb(x: Int, y: Int) = getRGB(x, y).let { intArrayOf(it shr 16 and 255, it shr 8 and 255, it and 255) }

    private fun ComposeUiTest.bounds(tag: String): Rect = onAllNodesWithTag(tag, useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot

    @Composable private fun Pill(tag: String, w: Int, ink: Color) =
        Box(Modifier.size(w.dp, 40.dp).glassEffect(Glass.TabBar, CapsuleShape).testTag(tag), contentAlignment = Alignment.Center) {
            Box(Modifier.size((w - 24).dp, 12.dp).background(ink))
        }

    @Test fun elementsAtRestAreDrawnWhereTheyAreLaidOut() = runComposeUiTest(testTimeout = 20.minutes) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                LiquidGlassTheme(dark = false) {
                    Column(Modifier.size(240.dp, 130.dp).background(Color(0xFFE8B4D0)).testTag("scene").padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Pill("button", 90, Color.Red); Pill("round", 40, Color.Blue) }
                        GlassEffectContainer(glass = Glass.TabBar) { Pill("member", 70, Color.Black) }
                    }
                }
            }
        }
        waitForIdle()
        val img = shot("elements")
        val wrong = ArrayList<String>()
        for ((tag, right, ink) in listOf(Triple("button", 224f, intArrayOf(255, 0, 0)), Triple("round", 118f, intArrayOf(0, 0, 255)), Triple("member", 224f, intArrayOf(0, 0, 0)))) {
            val b = bounds(tag)
            if (abs(b.right - right) > 1f) wrong += "$tag is laid out at $b, not with its right edge at $right"
            val content = img.rgb(b.center.x.toInt(), b.center.y.toInt()); val body = img.rgb(b.center.x.toInt(), b.top.toInt() + 8)
            println("RTL_PLACE $tag $b content ${content.toList()} body ${body.toList()}")
            if ((0..2).any { abs(content[it] - ink[it]) > 40 }) wrong += "$tag: its content is not in its place, ${content.toList()} there"
            if (body[1] < 200) wrong += "$tag: its glass is not in its place, ${body.toList()} there"
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("; "))
    }

    /** Fixed slots do not mirror, so the selector has to stay on the slot counted from the left as well. */
    private fun fixedSlots(name: String, style: GlassTabBarStyle) = runComposeUiTest(testTimeout = 20.minutes) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                val state = rememberLiquidGlassState(Color.Black)
                Box(Modifier.size(360.dp, 120.dp).testTag("scene"), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxSize().background(Color.DarkGray).liquidGlassSource(state))
                    GlassTabBar(state, 3, 0, {}, Modifier.width(340.dp), style = style.copy(slotWidth = 90.dp)) { index, selected ->
                        Box(Modifier.size(20.dp).background(if (selected) Color.Red else Color.White).testTag("item$index"))
                    }
                }
            }
        }
        waitForIdle()
        val img = shot("fixed-slots-$name")
        val item = bounds("item0")
        val xs = ArrayList<Int>()
        for (y in 0 until img.height) for (x in 0 until img.width) { val p = img.rgb(x, y); if (p[0] > 150 && p[1] < 90 && p[2] < 90) xs += x }
        println("RTL_PLACE $name item 0 at $item, ${xs.size} selected pixels, mean x ${xs.average()}")
        assertTrue(item.center.x < 120f, "fixed slots count from the left; item 0 is at $item")
        assertTrue(xs.size > 100 && abs(xs.average() - item.center.x) < 3.0, "$name: the selected item is drawn at ${xs.average()} (${xs.size} pixels), its slot is at ${item.center.x}")
    }

    @Test fun theLensStaysOnItsFixedSlot() = fixedSlots("lens", GlassTabBarStyle.Calm())
    @Test fun thePlainSelectorStaysOnItsFixedSlot() = fixedSlots("plain", GlassTabBarStyle.Calm().copy(selector = null))
}
