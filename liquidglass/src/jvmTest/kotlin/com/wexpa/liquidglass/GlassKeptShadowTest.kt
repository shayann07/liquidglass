package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A panel's contact shadow keeps its recorded picture (#250) and is still the shadow of what the panel is now. */
@OptIn(ExperimentalTestApi::class)
class GlassKeptShadowTest {
    init { startTestGraphics() }

    private data class Card(val x: Int = 40, val y: Int = 50, val w: Int = 200, val h: Int = 90, val radius: Int = 30, val dark: Boolean = false,
                            val style: GlassStyle = GlassStyle.inApp(false), val scale: Float = 1f)

    @Test
    fun theShadowFollowsEveryChange() {
        val changes = listOf(
            "moved" to Card(x = 70, y = 110), "wider" to Card(w = 260), "lower" to Card(h = 60), "rounder" to Card(radius = 45),
            "dark" to Card(dark = true, style = GlassStyle.inApp(true)), "a deeper shadow" to Card(style = GlassStyle.inApp(false).copy(contactShadow = 1f)),
            "a softer shadow" to Card(style = GlassStyle.inApp(false).copy(contactShadow = 1f, contactShadowBlur = 30.dp)),
            "a lower shadow" to Card(style = GlassStyle.inApp(false).copy(contactShadow = 1f, contactShadowOffset = 20.dp)),
            "none" to Card(style = GlassStyle.inApp(false).copy(contactShadow = 0f)), "half the pixels" to Card(scale = 0.5f), "back" to Card(),
        )
        val walked = draw(changes.map { it.second })
        for ((i, change) in changes.withIndex()) {
            val fresh = draw(listOf(change.second)).single()
            val worst = fresh.indices.maxOf { k -> (0..16 step 8).maxOf { abs((fresh[k] ushr it and 255) - (walked[i][k] ushr it and 255)) } }
            println("KEPT ${change.first} $worst")
            assertTrue(worst <= 1, "${change.first}: $worst levels from a card drawn that way from the start")
        }
    }

    @Test
    fun theSamePictureIsRecordedOnce() {
        val effects = GlassEffectCache()
        assertTrue(effects.shadowChanged(1f, "a", null))
        assertFalse(effects.shadowChanged(1f, "a", null))
        assertTrue(effects.shadowChanged(1f, "b", null))
        assertFalse(effects.shadowChanged(1f, "b", null))
        assertEquals(GlassShadowCaster(androidx.compose.ui.geometry.Rect(0f, 0f, 1f, 2f), 1f), GlassShadowCaster(androidx.compose.ui.geometry.Rect(0f, 0f, 1f, 2f), 1f))
    }

    private fun draw(cards: List<Card>): List<IntArray> {
        val out = ArrayList<IntArray>()
        runDesktopComposeUiTest(360, 260, testTimeout = 6.minutes) {
            var card by mutableStateOf(cards.first())
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    LiquidGlassTheme(dark = card.dark, renderScale = card.scale) {
                        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF30508A), Color(0xFFE8C8A0))))) {
                            Box(Modifier.absoluteOffset(card.x.dp, card.y.dp).size(card.w.dp, card.h.dp).glassEffect(Glass(card.style), RoundedCornerShape(card.radius.dp)))
                        }
                    }
                }
            }
            for (next in cards) {
                card = next
                waitForIdle()
                val map = onRoot().captureToImage().toPixelMap()
                out += IntArray(map.width * map.height) { map.buffer[it] }
            }
        }
        return out
    }
}
