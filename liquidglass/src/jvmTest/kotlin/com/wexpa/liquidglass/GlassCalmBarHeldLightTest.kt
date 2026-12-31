package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.down
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The light of the dark `Calm()` bar while it is held. Measured in iOS 27.4's Clock over black: the bar reads 32 at rest; held, it
 * reads 42 far from the finger (+10) and more toward it, the extra 14 falling off as exp(-(r / 90 pt)^2). Levels are of 255, read
 * on the bar's middle row at r dp from a finger held on the first tab.
 */
@OptIn(ExperimentalTestApi::class)
class GlassCalmBarHeldLightTest {
    /** The finger, on the first of four tabs of a 348 dp bar, in the scene's px at 3 per dp. */
    private val finger = Offset((21f + 43.5f) * 3f, (49f + 32f) * 3f)

    private fun BufferedImage.level(r: Float): Float {
        val x = (finger.x + r * 3f).roundToInt()
        val y = finger.y.roundToInt()
        val greens = (-3..3).flatMap { dx -> (-3..3).map { dy -> (getRGB(x + dx, y + dy) shr 8) and 0xFF } }.sorted()
        return greens[greens.size / 2].toFloat()
    }

    @Test fun theHeldDarkBarIsTenLighterAndFourteenMoreAtTheFinger() = runComposeUiTest(testTimeout = 8.minutes) {
        // Only the pictures looked at are drawn: painting every frame of a hold takes minutes in software.
        val drawn = DrawnFrames()
        setContent {
            Box(drawn.modifier) { CompositionLocalProvider(LocalDensity provides Density(3f)) {
                val state = rememberLiquidGlassState(Color.Black, renderScale = .25f)
                Box(Modifier.size(390.dp, 160.dp).testTag("scene")) {
                    Box(Modifier.fillMaxSize().background(Color.Black).liquidGlassSource(state))
                    GlassTabBar(state, 4, 0, {}, Modifier.offset(21.dp, 49.dp).width(348.dp), style = GlassTabBarStyle.Calm()) { _, _ -> }
                }
            } }
        }
        fun shot(name: String?): BufferedImage {
            drawn.on = true
            val image = onNodeWithTag("scene").captureToImage().toAwtImage()
            drawn.on = false
            if (name != null) File("build/held-colour").apply { mkdirs() }.let { ImageIO.write(image, "png", File(it, "$name.png")) }
            return image
        }
        waitForIdle()
        val places = listOf(0f, 60f, 90f, 140f, 200f, 270f)
        val rest = shot("barlight-rest")
        val bar = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
        bar.performTouchInput { down(finger - Offset(63f, 147f)); advanceEventTime(1500) }
        waitForIdle()
        val held = shot("barlight-held")
        bar.performTouchInput { up() }
        waitForIdle()
        println("BARLIGHT r dp ${places}; rest ${places.map { rest.level(it) }}; held ${places.map { held.level(it) }}")

        // The bar itself, past the resting pill and the held lens.
        for (r in listOf(90f, 140f, 200f, 270f)) {
            val extra = 10f + 14f * exp(-(r / 90f) * (r / 90f))
            assertEquals(extra, held.level(r) - rest.level(r), 2f, "$r dp from the finger")
        }

        // A tap lights the bar by the hold's lift and the tap's own glow, never by the held finger's light on top.
        mainClock.autoAdvance = false
        val down = Offset(finger.x + 174f * 3f, finger.y)
        val before = rest.level(174f)
        bar.performTouchInput { down(down - Offset(63f, 147f)) }
        val way = ArrayList<Float>()
        repeat(2) { mainClock.advanceTimeByFrame(); way += shot(null).level(174f) - before }
        bar.performTouchInput { up() }
        repeat(8) { mainClock.advanceTimeByFrame(); way += shot(null).level(174f) - before }
        println("BARLIGHT tap, extra at the tapped place per frame $way")
        assertTrue(way.all { it <= 10f + 0.7f * 0.06f * 255f + 2f }, "a tap flashed: $way")
    }
}
