package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A tab bar that leaves takes back what it told the button beside it ([GlassAccessoryLink.release]). */
@OptIn(ExperimentalTestApi::class)
class GlassAccessoryLinkTest {
    private val link = GlassAccessoryLink()
    /** Which bar is shown; 0 is none. */
    private var bar by mutableIntStateOf(0)
    private var wide by mutableStateOf(false)

    @Composable private fun Scene() = CompositionLocalProvider(LocalDensity provides Density(1f)) {
        LiquidGlassTheme(dark = true, background = Color(0xFF00FF00), renderScale = .25f) {
            Box(Modifier.size(400.dp, 160.dp).background(Color(0xFF00FF00)).testTag("scene")) {
                key(bar) {
                    // A fusion this wide joins the two at rest, so no press is needed.
                    if (bar != 0) GlassTabBar(3, 0, {}, Modifier.offset(20.dp, 49.dp).width(278.dp),
                        style = GlassTabBarStyle.Calm().copy(height = 62.dp), motionEnabled = true,
                        trailingAccessory = GlassTabBarAccessory(62.dp, gap = 8.dp, fusion = 20.dp, link = link)) { _, _ -> }
                }
                Box(Modifier.offset(if (wide) 20.dp else 306.dp, 49.dp).size(if (wide) 348.dp else 62.dp, 62.dp)
                    .glassEffect(Glass(GlassTabBarStyle.Calm().bar), CircleShape, link = link))
            }
        }
    }

    private fun ComposeUiTest.shot(): BufferedImage { waitForIdle(); return onNodeWithTag("scene").captureToImage().toAwtImage() }

    private fun differing(a: BufferedImage, b: BufferedImage): Int {
        var n = 0
        for (y in 0 until a.height) for (x in 0 until a.width) if (a.getRGB(x, y) != b.getRGB(x, y)) n++
        return n
    }

    @Test fun aButtonWhoseBarHasLeftIsDrawnAsOneThatNeverHadABar() = runComposeUiTest(testTimeout = 6.minutes) {
        setContent { Scene() }
        val alone = shot()
        wide = true
        val aloneWide = shot()
        wide = false
        bar = 1
        val joined = shot()
        assertNotNull(link.neck)
        assertTrue(differing(alone, joined) > 1000, "the bar was not drawn")
        bar = 0
        val left = shot()
        wide = true
        val leftWide = shot()
        println("ACCESSORY_LINK left ${differing(alone, left)} wide ${differing(aloneWide, leftWide)}")
        assertNull(link.neck); assertNull(link.neckBar); assertNull(link.barState)
        assertEquals(false, link.captured)
        assertEquals(0, differing(alone, left), "the button still reaches for a bar that has left")
        assertEquals(0, differing(aloneWide, leftWide), "a control grown over the bar's old place has a hole")
    }

    @Test fun aBarThatTakesTheLinkOverKeepsItsNeck() = runComposeUiTest(testTimeout = 6.minutes) {
        bar = 1
        setContent { Scene() }
        shot()
        // From here on every bar has come after the button, so all are drawn in the same order.
        bar = 2
        val first = shot()
        val owner = assertNotNull(link.barState)
        bar = 3
        val second = shot()
        assertNotSame(owner, link.barState)
        assertNotNull(link.neck)
        assertNotNull(link.barState)
        assertEquals(0, differing(first, second), "the second bar's neck was wiped with the first bar")
    }
}
