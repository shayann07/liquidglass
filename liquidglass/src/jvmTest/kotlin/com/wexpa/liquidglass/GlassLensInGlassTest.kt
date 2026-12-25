package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * A lens inside a glass card shows what is under it: the card's frosted glass and the content on it. It showed the sharp
 * page behind the card, a hole, because the theme's overlay drew every glass from the page's recording, which leaves out
 * all glass and what sits on it.
 */
@OptIn(ExperimentalTestApi::class)
class GlassLensInGlassTest {
    private val out = File("build/reports/lens-in-glass").apply { mkdirs() }
    private val label = System.getenv("ATLAS_LABEL") ?: "after"
    private val green = Color(0, 200, 80)
    private val blue = Color(20, 60, 230)

    // The scene is 200 x 160 dp at 2 px per dp: the card at (20, 20), 160 x 120, the track on it at (68, 66), 64 x 28,
    // the lens over the track at (71, 61), 58 x 38, so 5 dp of the card show above and below the track.
    @Composable private fun Page(content: @Composable () -> Unit) = CompositionLocalProvider(LocalDensity provides Density(2f)) {
        Box(Modifier.size(200.dp, 160.dp).testTag("scene")) {
            LiquidGlassTheme(dark = true) {
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color.Black)
                        var x = 0f
                        while (x < size.width) { drawRect(Color.White, Offset(x, 0f), Size(4f, size.height)); x += 8f }
                    }
                    content()
                }
            }
        }
    }

    @Composable private fun Card(card: Modifier, track: () -> Color, lens: Modifier?) = Box(Modifier.offset(20.dp, 20.dp).size(160.dp, 120.dp).then(card)) {
        Box(Modifier.offset(48.dp, 46.dp).size(64.dp, 28.dp).background(track(), CapsuleShape))
        if (lens != null) Box(Modifier.offset(51.dp, 41.dp).size(58.dp, 38.dp).then(lens))
    }

    private val glassCard @Composable get() = Modifier.glassEffect(Glass.Regular, RoundedCornerShape(24.dp))
    private val lens @Composable get() = Modifier.glassEffect(Glass.Lens(1.25f), CapsuleShape)

    private fun ComposeUiTest.shot(name: String? = null): BufferedImage {
        val img = onNodeWithTag("scene").captureToImage().toAwtImage()
        if (name != null) ImageIO.write(img, "png", File(out, "$label-$name.png"))
        return img
    }

    private fun render(name: String, content: @Composable () -> Unit): BufferedImage {
        lateinit var img: BufferedImage
        runComposeUiTest(testTimeout = 4.minutes) { setContent { Page(content) }; waitForIdle(); img = shot(name) }
        return img
    }

    private fun BufferedImage.at(x: Int, y: Int): Triple<Int, Int, Int> = getRGB(x, y).let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }

    /** How strongly the page's 8 px stripes show in a 40 px run around the lens's middle: 255 on the page itself. */
    private fun BufferedImage.stripes(y: Int): Int {
        val row = (180 until 220).map { at(it, y).let { (r, g, b) -> (r + g + b) / 3 } }
        return (0 until row.size - 4).sumOf { abs(row[it] - row[it + 4]) } / (row.size - 4)
    }

    private fun showsTheCard(where: String, lensed: BufferedImage, bare: BufferedImage) {
        val (r, g, b) = lensed.at(200, 160)
        // 3 dp inside the lens's top and bottom, clear of its rim: the card, above and below the track.
        val top = lensed.stripes(128); val bottom = lensed.stripes(192)
        println("LENS_IN_GLASS $where: centre $r $g $b, stripes through the lens $top / $bottom, card ${bare.stripes(128)}, page ${bare.stripes(10)}")
        assertTrue(g > 140 && g > r + 80 && g > b + 50, "$where: the lens shows ($r, $g, $b), not the green track under it")
        assertTrue(maxOf(top, bottom) <= bare.stripes(128) + 12, "$where: the page's stripes show through the lens at $top / $bottom, the card's own at ${bare.stripes(128)}")
        // The host is drawn from a recording of itself while a lens looks at it; nothing else about it may change.
        var changed = 0
        for (y in 0 until bare.height) for (x in 0 until bare.width) {
            if (x in 120 until 280 && y in 100 until 220) continue
            if (bare.getRGB(x, y) != lensed.getRGB(x, y)) changed++
        }
        assertEquals(0, changed, "$where: the card changed away from the lens")
    }

    @Test fun onThePage() = showsTheCard("page", render("card-lens") { Card(glassCard, { green }, lens) }, render("card") { Card(glassCard, { green }, null) })

    @Test fun inTheOverlay() = showsTheCard("overlay",
        render("overlay-card-lens") { GlassOverlay { Card(glassCard, { green }, lens) } },
        render("overlay-card") { GlassOverlay { Card(glassCard, { green }, null) } })

    /** A lens that comes and goes, as a switch's does, over content that changes while it is held. No frame shows the page. */
    private fun comesAndGoes(where: String, wrap: @Composable (@Composable () -> Unit) -> Unit) = runComposeUiTest(testTimeout = 4.minutes) {
        mainClock.autoAdvance = false
        var held by mutableStateOf(false)
        var track by mutableStateOf(green)
        setContent { Page { wrap { Card(glassCard, { track }, if (held) lens else null) } } }
        mainClock.advanceTimeBy(200)
        val before = shot()
        val card = before.stripes(128)
        fun step(what: String): BufferedImage {
            mainClock.advanceTimeByFrame()
            return shot().also { println("LENS_IN_GLASS $where $what: centre ${it.at(200, 160)} stripes ${it.stripes(128)} / ${it.stripes(160)} (card $card)")
                assertTrue(it.stripes(128) <= card + 12 && it.stripes(160) <= card + 12, "$where: the page shows through on a frame of the $what") }
        }
        held = true
        repeat(3) { step("press") }
        track = blue
        step("change")
        val (r, g, b) = step("change").at(200, 160)
        assertTrue(b > g + 80 && b > r + 80, "$where: the lens still shows the old track ($r, $g, $b)")
        track = green
        held = false
        step("release")
        val last = step("release")
        var changed = 0
        for (y in 0 until last.height) for (x in 0 until last.width) if (last.getRGB(x, y) != before.getRGB(x, y)) changed++
        assertEquals(0, changed, "$where: the card is not as it was before the lens")
    }

    @Test fun comesAndGoesOnThePage() = comesAndGoes("page") { it() }

    @Test fun comesAndGoesInTheOverlay() = comesAndGoes("overlay") { c -> GlassOverlay { c() } }

    private fun differs(a: BufferedImage, b: BufferedImage): Int =
        (0 until a.height).sumOf { y -> (0 until a.width).count { x -> a.getRGB(x, y) != b.getRGB(x, y) } }

    /** The card's glass goes on and off under a lens that is there all along and does not change itself. */
    private fun cardSwitched(where: String, wrap: @Composable (@Composable () -> Unit) -> Unit) {
        val bare = render("$where-switched-card") { wrap { Card(glassCard, { green }, null) } }
        val fromTheStart = render("$where-switched-lens") { wrap { Card(glassCard, { green }, lens) } }
        runComposeUiTest(testTimeout = 4.minutes) {
            var glass: Glass by mutableStateOf(Glass.Identity)
            setContent { Page { wrap { Card(Modifier.glassEffect(glass, RoundedCornerShape(24.dp)), { green }, lens) } } }
            waitForIdle()
            val without = shot()
            for (round in 1..2) {
                glass = Glass.Regular
                waitForIdle()
                val on = shot("$where-switched-on-$round")
                showsTheCard("$where, glass on $round", on, bare)
                // Also drawn over the card, not under it: a covered lens would show the card, and pass the check above.
                assertEquals(0, differs(on, fromTheStart), "$where: not the lens of a card that always had glass, round $round")
                glass = Glass.Identity
                waitForIdle()
                assertEquals(0, differs(shot(), without), "$where: the lens is not as it was before the card had glass, round $round")
            }
        }
    }

    @Test fun theCardsGlassGoesOnAndOffOnThePage() = cardSwitched("page") { it() }

    @Test fun theCardsGlassGoesOnAndOffInTheOverlay() = cardSwitched("overlay") { c -> GlassOverlay { c() } }

    /** A lens that appears in a lower overlay stays below the one opened over it. */
    @Test fun aLensStaysBelowALaterOverlay() = runComposeUiTest(testTimeout = 4.minutes) {
        var held by mutableStateOf(false)
        setContent { Page {
            GlassOverlay { Card(glassCard, { green }, if (held) lens else null) }
            GlassOverlay { Box(Modifier.offset(40.dp, 40.dp).size(120.dp, 80.dp).background(blue)) }
        } }
        waitForIdle()
        val before = shot()
        held = true
        waitForIdle()
        assertEquals(0, differs(shot("later-overlay"), before), "the lens shows over the overlay above its own")
    }

    /** The order itself, where a lens lies on a lens or on glass that came later. */
    @Test fun lensesFollowWhatTheyLieOn() = runComposeUiTest(testTimeout = 4.minutes) {
        lateinit var region: GlassRegion
        lateinit var layers: List<androidx.compose.ui.graphics.layer.GraphicsLayer>
        setContent {
            val state = rememberLiquidGlassState()
            region = GlassRegion(state)
            layers = List(4) { androidx.compose.ui.graphics.rememberGraphicsLayer() }
        }
        waitForIdle()
        fun glass(i: Int, on: GlassOverlayEntry? = null, portal: GlassPortalEntry? = null) =
            GlassOverlayEntry(layers[i]).also { it.morph = GlassMorphHandle(); it.within = on?.morph; it.portal = portal }
        fun order(vararg l: Any): List<Any> { region.layers.clear(); region.layers.addAll(l); return region.drawOrder() }
        val card = glass(0); val outer = glass(1, card); val inner = glass(2, outer); val other = glass(3)
        assertEquals(listOf<Any>(card, outer, inner, other), order(outer, inner, card, other), "the card came last")
        assertEquals(listOf<Any>(card, outer, inner, other), order(inner, outer, card, other), "each came before what it lies on")
        assertEquals(listOf<Any>(card, other, outer, inner), order(card, other, outer, inner), "nothing to move")
        val low = GlassPortalEntry(); val high = GlassPortalEntry()
        // The panel in the lower portal is drawn by the portal: it is in no list.
        val panel = glass(0); val knob = glass(1, panel, low); val onKnob = glass(2, knob, low)
        assertEquals(listOf<Any>(low, knob, onKnob, high), order(low, high, knob, onKnob), "a lens over a later portal")
        assertEquals(listOf<Any>(low, knob, onKnob, high), order(low, high, onKnob, knob), "a lens on a lens in a portal")
    }

    /** Not inside glass: nothing to look through. Rendered for the byte comparison of the record's README. */
    @Test fun aLensOutsideGlass() {
        val page = render("page-lens") { Card(Modifier, { green }, lens) }
        val overlay = render("overlay-lens") { GlassOverlay { Card(Modifier, { green }, lens) } }
        println("LENS_IN_GLASS outside: page ${page.at(200, 160)}, overlay ${overlay.at(200, 160)}")
        assertTrue(page.at(200, 160).second > 140, "a lens on a plain card shows the card's content")
    }

    /** Other glass in glass keeps drawing from the page: only a lens looks through. Printed, for the record. */
    @Test fun plainGlassInGlass() {
        val img = render("card-regular") { Card(glassCard, { green }, Modifier.glassEffect(Glass.Regular, CapsuleShape)) }
        println("LENS_IN_GLASS plain glass in glass: centre ${img.at(200, 160)}, stripes ${img.stripes(160)}")
    }
}
