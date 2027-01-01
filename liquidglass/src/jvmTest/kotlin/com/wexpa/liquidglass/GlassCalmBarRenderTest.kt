package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

/** Actual navigation pointer path and production material; no fitted iOS pixel target. */
@OptIn(ExperimentalTestApi::class)
class GlassCalmBarRenderTest {
    @Test fun wholeBarSurvivesFullScreenPullsWithoutMovingItsLayout() = runComposeUiTest(testTimeout = 6.minutes) {
        // Only the pictures looked at are drawn; the frames of the drags in between are recorded.
        val drawn = DrawnFrames()
        setContent {
            Box(drawn.modifier) { CompositionLocalProvider(LocalDensity provides Density(1f)) {
                // Match the gesture suite's source scale: full-size layout/coverage and actual
                // shader optics, with less CPU backdrop sampling per simulated input frame.
                val state = rememberLiquidGlassState(Color(0xff0a1829), renderScale = .25f)
                var selected by remember { mutableIntStateOf(1) }
                Box(Modifier.size(480.dp, 220.dp).testTag("scene")) {
                    Row(Modifier.fillMaxSize().liquidGlassSource(state)) {
                        repeat(24) { i -> Box(Modifier.width(20.dp).fillMaxHeight()
                            .background(if (i % 2 == 0) Color(0xff16334c) else Color(0xff28566d))) }
                    }
                    GlassTabBar(state, 3, selected, { selected = it },
                        Modifier.align(Alignment.Center).width(400.dp).testTag("bar-layout"),
                        style = GlassTabBarStyle.Calm()) { index, _ ->
                        Box(Modifier.size((32 + index * 4).dp).background(Color(0xffbbe5ee)))
                    }
                }
            } }
        }
        waitForIdle()
        val directory = File("build/reports/atlas").apply { mkdirs() }
        val node = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
        val initial = onNodeWithTag("bar-layout").fetchSemanticsNode().boundsInRoot
        fun capture(name: String): BufferedImage {
            drawn.on = true
            val image=onNodeWithTag("scene").captureToImage().toAwtImage()
            drawn.on = false
            ImageIO.write(image, "png", File(directory, "bar-$name.png"))
            assertEquals(initial, onNodeWithTag("bar-layout").fetchSemanticsNode().boundsInRoot,
                "drag moved the bar's layout or hit target")
            assertEquals(true, node.fetchSemanticsNode().config[GlassTabBarSemantics.SelectorValid])
            return image
        }
        fun ordinaryInkBounds(image: BufferedImage, region: IntRange): List<Int> {
            val pixels=buildList {
                for(y in 0 until image.height) for(x in region) {
                    val color=image.getRGB(x,y)
                    if((color ushr 16 and 255)>=180 && (color ushr 8 and 255)>=215 &&
                        (color and 255)>=225) add(x to y)
                }
            }
            assertTrue(pixels.isNotEmpty(),"ordinary ink was lost")
            return listOf(pixels.minOf {it.first},pixels.minOf {it.second},
                pixels.maxOf {it.first},pixels.maxOf {it.second})
        }
        capture("rest")
        node.performTouchInput { down(Offset(200f,31f)); advanceEventTime(800); moveTo(Offset(200f,31f)) }
        waitForIdle();val held=capture("held")
        for ((label, position) in listOf(
            "top" to Offset(200f,-2000f), "bottom" to Offset(200f,2000f),
            "left" to Offset(-2000f,31f), "right" to Offset(2000f,31f),
            "corner" to Offset(-2000f,-2000f),
        )) {
            node.performTouchInput { advanceEventTime(250);moveTo(position) }
            waitForIdle();val pulled=capture(label)
            if(label=="top") for(region in listOf(80..140,335..400)) {
                val h=ordinaryInkBounds(held,region)
                val p=ordinaryInkBounds(pulled,region)
                val heldCentre=(h[1]+h[3]+1)/2f
                val pulledCentre=(p[1]+p[3]+1)/2f
                // Original T04 Contacts ordinary hold -> extreme: centre262.5 ->251px
                // at density3. Same-gesture bar geometry independently predicts this motion.
                assertEquals(-11.5f/3f,pulledCentre-heldCentre,.8f,
                    "visible navigation ink must follow bounded bar drawing, not stay anchored")
                // Full-density glyph dimensions are checked separately below; a 32px
                // threshold box cannot resolve a ~1.5px height change as a precise ratio.
            }
        }
        val endWidth = node.fetchSemanticsNode().config[GlassTabBarSemantics.BodyWidth]
        mainClock.autoAdvance = false
        // Already at the left end, then keep dragging farther outside it. Observe in-flight
        // frames, not just a waitForIdle snapshot after the erroneous deformation has recovered.
        repeat(12) { i ->
            node.performTouchInput {
                advanceEventTime(16)
                moveTo(Offset(if (i % 2 == 0) -4000f else -2000f, -2000f))
            }
            mainClock.advanceTimeBy(16)
            waitForIdle()
            assertEquals(endWidth, node.fetchSemanticsNode().config[GlassTabBarSemantics.BodyWidth], .5f,
                "out-of-range pointer motion stretched the stationary selector")
        }
        capture("outward-motion")
        mainClock.autoAdvance = true
        node.performTouchInput { up() };waitForIdle();capture("released")
        assertEquals(false,node.fetchSemanticsNode().config[GlassTabBarSemantics.Held])
    }

    @Test fun ordinaryGlyphMatchesOriginalHeldAndExtremeEnvelope() = runComposeUiTest(testTimeout = 6.minutes) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                val state = rememberLiquidGlassState(Color.Black, renderScale = .25f)
                Box(Modifier.size(350.dp,140.dp).testTag("reference-scene")) {
                    Box(Modifier.fillMaxSize().background(Color.Black).liquidGlassSource(state))
                    GlassTabBar(state,3,0,{},Modifier.align(Alignment.Center).width(278.dp),
                        style=GlassTabBarStyle.Calm()) { _, _ ->
                        Box(Modifier.offset(y=(-20.5f/3f).dp).size(23.dp).background(Color.White))
                    }
                }
            }
        }
        waitForIdle()
        val node=onNodeWithTag(GlassTabBarSemantics.TAG,useUnmergedTree=true)
        fun glyph(label: String): Pair<Float,Int> {
            val image=onNodeWithTag("reference-scene").captureToImage().toAwtImage()
            val directory=File("build/reports/atlas").apply {mkdirs()}
            ImageIO.write(image,"png",File(directory,"nav-ink-$label.png"))
            val ys=buildList {
                for(y in 0 until image.height) for(x in 475..575) {
                    val c=image.getRGB(x,y)
                    if((c ushr 16 and 255)>=200 && (c ushr 8 and 255)>=200 && (c and 255)>=200) add(y)
                }
            }
            assertTrue(ys.isNotEmpty())
            return (ys.min()+ys.max()+1)/2f to (ys.max()-ys.min()+1)
        }
        val rest=glyph("rest")
        node.performTouchInput {down(Offset(139f,93f));advanceEventTime(800);moveTo(Offset(139f,93f))}
        waitForIdle();val held=glyph("held")
        node.performTouchInput {advanceEventTime(250);moveTo(Offset(139f,-6000f))}
        waitForIdle();val extreme=glyph("extreme")
        println("NAV_INK rest=$rest held=$held extreme=$extreme")
        // Full-density originals:69px rest,73px ordinary hold,76px extreme.
        // 1.5px covers the independently recorded 1.29px threshold/edge residual.
        assertEquals(69f,rest.second.toFloat(),1.5f)
        assertEquals(73f,held.second.toFloat(),1.5f)
        assertEquals(76f,extreme.second.toFloat(),1.5f)
        assertEquals(-11.5f,extreme.first-held.first,1.5f)
        node.performTouchInput {up()};waitForIdle()
        assertEquals(rest,glyph("released"),"visible ink must recover exactly after release")
    }

    /**
     * A dark bar over the lower half of a page that is black above it, as in the iOS recording D-parked-dark (App Store,
     * a light blue card, 60/181/246): the bar reads 40/199/255 and the held lens 31/248/255. The lens keeps the hue.
     */
    @Test fun aHeldDarkLensKeepsTheColourOfABrightPage() = runComposeUiTest(testTimeout = 6.minutes) {
        var page by mutableStateOf(Color(60, 181, 246))
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                // Flat pages: a quarter scale reads the same colours in a fraction of the time.
                val state = rememberLiquidGlassState(Color.Black, renderScale = 0.25f)
                Box(Modifier.size(350.dp, 140.dp).testTag("bright-page")) {
                    Box(Modifier.fillMaxSize().liquidGlassSource(state).background(Color.Black)) {
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(101.dp).background(page))
                    }
                    GlassTabBar(
                        state, 3, 0, {},
                        Modifier.align(Alignment.Center).width(278.dp),
                        style = GlassTabBarStyle.Calm(dark = true),
                    ) { _, _ -> Box(Modifier.size(1.dp)) }
                }
            }
        }
        val out = File("build/held-colour").apply { mkdirs() }
        fun median(image: BufferedImage, xs: IntRange, ys: IntRange): List<Int> = listOf(16, 8, 0).map { shift ->
            buildList { for (y in ys) for (x in xs) add(image.getRGB(x, y) ushr shift and 255) }.sorted().let { it[it.size / 2] }
        }
        val node = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
        // One hold for every page: pressing anew for each took most of the test's time.
        node.performTouchInput { down(Offset(139f, 93f)); advanceEventTime(500); moveTo(Offset(139f, 93f)) }
        waitForIdle()
        val read = listOf("blue" to Color(60, 181, 246), "swirl" to Color(40, 110, 190), "grey" to Color(120, 120, 120),
            "skin" to Color(190, 160, 135)).associate { (name, colour) ->
            page = colour; waitForIdle()
            val held = onNodeWithTag("bright-page").captureToImage().toAwtImage()
            ImageIO.write(held, "png", File(out, "$name.png"))
            val lens = median(held, 200..310, 185..245); val bar = median(held, 520..600, 185..245)
            println("HELD-COLOUR $name bar=$bar lens=$lens")
            name to (bar to lens)
        }
        node.performTouchInput { up() }
        val (bar, lens) = read.getValue("blue")
        assertTrue(lens[0] <= 90, "red under the held lens on a blue page: $lens (iOS 31, bar $bar)")
        // iOS's blue goes up by 1.14 to 1.22 times where the bar leaves it room (208 -> 237, 208 -> 243, 196 -> 240).
        assertTrue(lens[1] >= bar[1] && lens[2] >= minOf(1.14f * bar[2], 254f), "the held lens brightens a blue page: $lens, bar $bar")
        // iOS's lens is 1.12 to 1.23 times as bright as its bar over the blue card, its darker parts included.
        fun luma(c: List<Int>) = .299 * c[0] + .587 * c[1] + .114 * c[2]
        for (name in listOf("blue", "swirl", "grey", "skin")) {
            val (under, over) = read.getValue(name)
            assertTrue(luma(over) / luma(under) in 1.02..1.3, "the held lens over $name: $over, bar $under")
        }
        for ((name, seen) in read) if (name != "grey") {
            assertTrue(seen.second.max() - seen.second.min() >= 25, "the held lens keeps the hue of $name: ${seen.second}")
        }
    }

    @Test fun darkCalmBarAndLensMatchSpec192OverLightAndDarkPages() = runComposeUiTest(testTimeout = 6.minutes) {
        var pageMode by mutableIntStateOf(0) // 0 = white, 1 = light text (~231 mean w/ black bars), 2 = black
        // The held lens over type is captured at full scale, as the recordings are. At a quarter scale a 1 dp stripe is
        // under a pixel wide, and the lens's p10 moves between 224 and 248 with a one-pixel shift of the page.
        var fullScale by mutableStateOf(false)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                val bg = if (pageMode == 2) Color.Black else Color.White
                val state = rememberLiquidGlassState(bg, renderScale = if (fullScale) 1f else 0.25f)
                Box(Modifier.size(350.dp, 140.dp).testTag("spec192-scene")) {
                    Box(Modifier.fillMaxSize().liquidGlassSource(state).background(bg)) {
                        if (pageMode == 1) {
                            // Dense black text stripes on white (~11% black -> mean ~228) simulating dark type under the bar.
                            // The lines are laid from the bar's top edge, 38 dp down under the 64 dp bar these gates were first read with: a lower bar
                            // starts lower, and its page with it. What a patch reads depends on where the 1 dp lines fall under the glass (the pill
                            // 134 to 138, the held lens's p10 204 to 225 at either height), not on the height itself.
                            Column(Modifier.fillMaxSize().offset(y = (64.dp - GlassTabBarStyle.Calm(dark = true).height) / 2)) {
                                repeat(18) {
                                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black))
                                    Box(Modifier.fillMaxWidth().height(7.dp).background(Color.White))
                                }
                            }
                        }
                    }
                    GlassTabBar(
                        state, 3, 0, {},
                        Modifier.align(Alignment.Center).width(278.dp),
                        style = GlassTabBarStyle.Calm(dark = true),
                    ) { _, _ -> Box(Modifier.size(1.dp)) }
                }
            }
        }
        fun luma(image: BufferedImage, x: Int, y: Int): Double {
            val c = image.getRGB(x, y)
            return .299 * (c ushr 16 and 255) + .587 * (c ushr 8 and 255) + .114 * (c and 255)
        }
        fun patch(image: BufferedImage, xs: IntRange, ys: IntRange): List<Double> =
            buildList { for (y in ys) for (x in xs) add(luma(image, x, y)) }.sorted()
        fun pct(vals: List<Double>, q: Double): Double = vals[((vals.size - 1) * q).toInt()]

        val node = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
        // Scene is 1050 x 420 px; bar is 834 x 186 px centred at x=108..942, y=117..303.
        // Tab 0 pill sits around x=126..396; untouched bar gap sits around x=520..600.
        val pillX = 200..310
        val barX = 520..600
        val midY = 175..245

        // 1) Plain white page (T192-dark: bar 183-185, pill 143, held bar +14, held lens 255).
        pageMode = 0; waitForIdle()
        val whiteRest = onNodeWithTag("spec192-scene").captureToImage().toAwtImage()
        val whiteBar = pct(patch(whiteRest, barX, midY), 0.5)
        val whitePill = pct(patch(whiteRest, pillX, midY), 0.5)
        node.performTouchInput { down(Offset(139f, 93f)); advanceEventTime(500); moveTo(Offset(139f, 93f)) }
        waitForIdle()
        val whiteHeld = onNodeWithTag("spec192-scene").captureToImage().toAwtImage()
        val whiteHeldBar = pct(patch(whiteHeld, barX, midY), 0.5)
        val whiteHeldLens = pct(patch(whiteHeld, pillX, midY), 0.5)
        node.performTouchInput { up() }; waitForIdle()

        // 2) Light page with black type (T192-dark: bar 174-177, pill ~131-133, held lens over black text p10 >= 205).
        pageMode = 1; waitForIdle()
        val textRest = onNodeWithTag("spec192-scene").captureToImage().toAwtImage()
        val textBar = pct(patch(textRest, barX, midY), 0.5)
        val textPill = pct(patch(textRest, pillX, midY), 0.5)
        node.performTouchInput { down(Offset(139f, 93f)); advanceEventTime(500); moveTo(Offset(139f, 93f)) }
        waitForIdle()
        fullScale = true; waitForIdle()
        val textHeld = onNodeWithTag("spec192-scene").captureToImage().toAwtImage()
        fullScale = false; waitForIdle()
        val textHeldPatch = patch(textHeld, pillX, midY)
        val textHeldLensP10 = pct(textHeldPatch, 0.1)
        val textHeldLensP25 = pct(textHeldPatch, 0.25)
        val textHeldLensP50 = pct(textHeldPatch, 0.5)
        val textHeldLensP75 = pct(textHeldPatch, 0.75)
        val textHeldLensP90 = pct(textHeldPatch, 0.9)
        node.performTouchInput { up() }; waitForIdle()

        // 3) Pure black page (bar 32, pill 10, held lens 53: the lens shows the bar less 3, and at the finger the held bar
        // is 32 + 10 + 14 (iOS 27.4; it was 48 with the 13 everywhere of iOS 26).
        pageMode = 2; waitForIdle()
        val blackRest = onNodeWithTag("spec192-scene").captureToImage().toAwtImage()
        val blackBar = pct(patch(blackRest, barX, midY), 0.5)
        val blackPill = pct(patch(blackRest, pillX, midY), 0.5)
        node.performTouchInput { down(Offset(139f, 93f)); advanceEventTime(500); moveTo(Offset(139f, 93f)) }
        waitForIdle()
        val blackHeld = onNodeWithTag("spec192-scene").captureToImage().toAwtImage()
        val blackHeldLens = pct(patch(blackHeld, pillX, midY), 0.5)
        node.performTouchInput { up() }; waitForIdle()

        println(
            "SPEC192 white(bar=$whiteBar pill=$whitePill heldBar=$whiteHeldBar heldLens=$whiteHeldLens) " +
                "text(bar=$textBar pill=$textPill heldLensP10=$textHeldLensP10 p25=$textHeldLensP25 p50=$textHeldLensP50 p75=$textHeldLensP75 p90=$textHeldLensP90) " +
                "black(bar=$blackBar pill=$blackPill heldLens=$blackHeldLens)"
        )
        assertEquals(183.0, whiteBar, 4.0, "white bar body")
        assertEquals(143.0, whitePill, 6.0, "white resting pill")
        assertTrue(whiteHeldBar - whiteBar in 11.0..17.0, "white held bar lift ${whiteHeldBar - whiteBar}")
        assertTrue(whiteHeldLens >= 250.0, "white held lens $whiteHeldLens")
        // iOS 174 to 177 on the bar alone, by the lines under it (169 with the selected tab's surroundings in the patch). Ours is 180 with
        // the measured material the owner chose for this bar (29 December; the earlier fit read 167).
        assertEquals(180.0, textBar, 3.0, "text bar body")
        assertEquals(131.0, textPill, 6.0, "text resting pill")
        assertTrue(
            textHeldLensP10 in 205.0..250.0,
            "black type under held lens p10=$textHeldLensP10 (gate 205..250, iOS 213)",
        )
        assertTrue(
            textHeldLensP50 - textHeldLensP10 >= 15.0,
            "black type under held lens must stay legible against light ground (p10=$textHeldLensP10, p50=$textHeldLensP50)",
        )
        assertEquals(32.0, blackBar, 2.0, "black bar body")
        assertEquals(10.0, blackPill, 2.0, "black resting pill")
        assertEquals(53.0, blackHeldLens, 2.5, "black held lens")
        assertEquals(false, GlassTabBarStyle.Calm(dark = true).bar.invertsWithBackdrop)
    }
}
