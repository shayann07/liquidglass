package com.wexpa.liquidglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/** [GlassRegion.drawOrder] while glass is pressed ([GlassRegion.lifted]). */
@OptIn(ExperimentalTestApi::class)
class GlassLiftedOrderTest {
    @Test fun pressedGlassGoesOnTopAndTakesAlongWhatLiesOnIt() = runComposeUiTest(testTimeout = 4.minutes) {
        lateinit var region: GlassRegion
        lateinit var layers: List<GraphicsLayer>
        setContent {
            region = GlassRegion(rememberLiquidGlassState())
            layers = List(5) { rememberGraphicsLayer() }
        }
        waitForIdle()
        var next = 0
        fun glass(y: Float, height: Float = 40f, link: GlassAccessoryLink? = null) = GlassOverlayEntry(layers[next++ % 5]).also {
            it.morph = GlassMorphHandle(); it.bounds = Rect(Offset(0f, y), Size(80f, height)); it.link = link
        }
        fun portal(y: Int, above: GlassAccessoryLink? = null, below: GlassAccessoryLink? = null) = GlassPortalEntry().also {
            it.position = IntOffset(0, y); it.size = IntSize(80, 40); it.aboveLink = above; it.belowLink = below
        }
        fun order(vararg l: Any, lifted: List<GlassOverlayEntry>): List<Any> {
            region.layers.clear(); region.layers.addAll(l)
            region.lifted.clear(); region.lifted.addAll(lifted)
            return region.drawOrder()
        }
        val a = glass(0f); val b = glass(50f); val c = glass(100f)
        assertEquals(listOf<Any>(a, b, c), order(a, b, c, lifted = emptyList()))
        assertEquals(listOf<Any>(b, c, a), order(a, b, c, lifted = listOf(a)))
        assertEquals(listOf<Any>(c, a, b), order(a, b, c, lifted = listOf(a, b)), "two fingers: the last pressed is on top")
        assertEquals(listOf<Any>(c, b, a), order(a, b, c, lifted = listOf(b, a)))
        assertEquals(listOf<Any>(b, c), order(b, c, lifted = listOf(a)), "pressed glass that left")

        val card = glass(0f, 90f)
        val lens = glass(60f).also { it.within = b.morph }
        assertEquals(listOf<Any>(c, card, b), order(card, b, c, lifted = listOf(card)), "a button on the pressed card")
        assertEquals(listOf<Any>(c, card, b), order(card, b, c, lifted = listOf(card, b)))
        assertEquals(listOf<Any>(c, card, b), order(card, b, c, lifted = listOf(b, card)))
        assertEquals(listOf<Any>(a, c, b, lens), order(a, b, lens, c, lifted = listOf(b)), "a lens on the pressed glass")
        assertEquals(listOf<Any>(a, c, b, lens), order(a, lens, b, c, lifted = listOf(b)), "a lens composed before it")

        val dialog = GlassPortalEntry().also { it.fillRoot = true }
        assertEquals(listOf<Any>(b, c, a, dialog), order(a, b, dialog, c, lifted = listOf(a)), "a dialog lies over the page, whichever was composed first")
        val container = portal(50)
        assertEquals(listOf<Any>(c, container, a), order(a, c, container, lifted = listOf(a)), "a container below it")
        val touching = portal(20)
        assertEquals(listOf<Any>(c, a, touching), order(a, touching, c, lifted = listOf(a)), "a container lying on it")

        val link = GlassAccessoryLink()
        val search = glass(0f, link = link)
        val bar = portal(50, below = link); val lensOfBar = portal(50, above = link)
        val onBar = glass(70f)
        val far = glass(200f)
        assertEquals(listOf<Any>(far, bar, search, lensOfBar), order(bar, search, lensOfBar, far, lifted = listOf(search)),
            "a bar linked to the pressed button")
        assertEquals(listOf<Any>(far, bar, search, lensOfBar, onBar), order(bar, search, lensOfBar, onBar, far, lifted = listOf(search)),
            "what lies on that bar")
    }
}
