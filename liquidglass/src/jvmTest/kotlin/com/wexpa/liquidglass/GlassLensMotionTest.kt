package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The web draws a tab bar's lens at half its resolution while it travels ([GlassLensMotion]). */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class GlassLensMotionTest {
    init { startTestGraphics(); glassDrawnOnce = true }

    @AfterTest fun reset() { glassDrawnOnce = skikoKeepsRecordings; glassLensShareInMotion = glassLensMotionShare; glassPiecesKept = glassKeepsPieces }

    /** Before a touch, in the middle of a drag, and held still at its end for two seconds. */
    private fun drag(share: Float): List<IntArray> {
        glassLensShareInMotion = share
        val frames = DrawnFrames()
        return ImageComposeScene(360, 180, Density(1f)) {
            Box(frames.modifier.fillMaxSize()) {
                LiquidGlassTheme(dark = true, background = Color.Black) {
                    Canvas(Modifier.fillMaxSize()) { for (y in 0 until 180 step 22) drawRect(if (y / 22 % 2 == 0) Color(0xFFE8A050) else Color(0xFF402010), Offset(0f, y.toFloat()), Size(360f, 22f)) }
                    GlassTabBar(3, 0, {}, Modifier.offset(20.dp, 90.dp).width(320.dp), GlassTabBarStyle.Calm(true)) { _, _ -> Box(Modifier.size(20.dp)) }
                }
            }
        }.use { scene ->
            var t = 0L
            fun step() = scene.render((t * 1_000_000L).also { t += 16 })
            fun shot(): IntArray { frames.on = true; return GlassLabScene.pixelsOf(step()).also { frames.on = false } }
            frames.on = false
            repeat(8) { step().close() }
            val before = shot()
            scene.sendPointerEvent(PointerEventType.Press, Offset(75f, 121f), timeMillis = t)
            repeat(38) { step().close() }
            var x = 75f
            fun move() { x += 5f; scene.sendPointerEvent(PointerEventType.Move, Offset(x, 121f), timeMillis = t) }
            repeat(15) { move(); step().close() }
            move()
            val moving = shot()
            repeat(125) { step().close() }
            listOf(before, moving, shot())
        }
    }

    private fun off(a: IntArray, b: IntArray) = a.indices.map { i -> (0..16 step 8).maxOf { abs((a[i] ushr it and 255) - (b[i] ushr it and 255)) } }
    private fun mean(a: IntArray) = a.sumOf { (0..16 step 8).sumOf { s -> it ushr s and 255 } } / (3.0 * a.size)

    /**
     * Glass of every kind and a page that moves in a layer of its own, while the lens travels from the first tab to the last: before the
     * touch, in four moments under way, a second after the lens is let go.
     */
    private fun kept(dark: Boolean, keeps: Boolean, rtl: Boolean): List<IntArray> {
        glassPiecesKept = keeps
        underWay = 0
        val frames = DrawnFrames(); val shift = mutableFloatStateOf(0f)
        return ImageComposeScene(400, 300, Density(1f)) {
            CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                Box(frames.modifier.fillMaxSize()) {
                    LiquidGlassTheme(dark = dark, background = if (dark) Color.Black else Color.White) {
                        Box(Modifier.fillMaxSize().graphicsLayer { translationY = shift.floatValue }) {
                            Canvas(Modifier.fillMaxSize()) { for (y in 0 until 300 step 11) drawRect(if (y / 11 % 2 == 0) Color(0xFFE8A050) else Color(0xFF402010), Offset(0f, y.toFloat()), Size(400f, 11f)) }
                        }
                        Box(Modifier.offset(20.dp, 20.dp).size(200.dp, 90.dp).glassEffect(Glass.Regular))
                        Box(Modifier.offset(20.dp, 124.dp).size(150.dp, 46.dp).glassEffect(Glass(TestGlass.inApp(dark).copy(backdropSigma = 9.5.dp))))
                        Box(Modifier.offset(260.5.dp, 30.25.dp).size(56.dp).glassEffect(Glass.Regular.interactive()))
                        val link = remember { GlassAccessoryLink() }
                        GlassTabBar(3, 0, {}, Modifier.offset(20.dp, 200.dp).width(290.dp), GlassTabBarStyle.Calm(dark), trailingAccessory = GlassTabBarAccessory(56.dp, 8.dp, link = link)) { _, _ -> Box(Modifier.size(20.dp)) }
                        Box(Modifier.offset(318.dp, 203.dp).size(56.dp).glassEffect(Glass.Regular.interactive(), link = link))
                    }
                }
            }
        }.use { scene ->
            var t = 0L
            fun step() = scene.render((t * 1_000_000L).also { t += 16 })
            fun shot(): IntArray { frames.on = true; return GlassLabScene.pixelsOf(step()).also { frames.on = false } }
            frames.on = false
            repeat(8) { step().close() }
            val shots = mutableListOf(shot())
            var x = if (rtl) 335f else 65f
            scene.sendPointerEvent(PointerEventType.Press, Offset(x, 231f), timeMillis = t)
            repeat(38) { step().close() }
            fun move() { x += if (rtl) -5f else 5f; scene.sendPointerEvent(PointerEventType.Move, Offset(x, 231f), timeMillis = t) }
            for (page in listOf(0f, -4f, 7f, 7f)) { repeat(9) { move(); step().close() }; move(); shift.floatValue = page; shots += shot(); underWay = GlassOnce.keptPieces }
            scene.sendPointerEvent(PointerEventType.Release, Offset(x, 231f), timeMillis = t)
            repeat(70) { step().close() }
            assertTrue(GlassTravel.lenses == 0, "a lens still counts as under way")
            shots.apply { add(shot()) }
        }
    }

    /** The kept pictures there were in the last moment under way of [kept]. */
    private var underWay = 0

    /**
     * The page, a card, a frosted card, a round button, the bar and the button beside it. Frosted glass was left out until 29 December: its shader ran in every frame of a drag, a third of an iPhone 13's time for one (#78, #262).
     */
    @Test fun everyPieceAtRestIsKeptWhileALensTravels() {
        for (dark in listOf(true, false)) { kept(dark, keeps = true, rtl = false); assertEquals(6, underWay, "kept pictures, dark $dark") }
        kept(dark = true, keeps = false, rtl = false)
        assertEquals(0, underWay, "pictures are kept where they should not be")
    }

    /** [a] with every pixel the mean of the [n] by [n] about it, a channel at a time. */
    private fun soft(a: IntArray, width: Int, n: Int = 5): IntArray = IntArray(a.size) { i ->
        val x = i % width; val y = i / width; val r = n / 2
        if (x < r || y < r || x >= width - r || y >= a.size / width - r) 0 else (0..16 step 8).fold(0) { out, s ->
            var sum = 0; for (v in y - r..y + r) for (u in x - r..x + r) sum += a[v * width + u] ushr s and 255
            out or (sum / (n * n) shl s)
        }
    }

    /**
     * At rest every pixel is the same. Under way a kept picture is sampled where the glass itself was evaluated, so a line of a pixel or two
     * is softer: nothing may lie elsewhere or be lighter or darker, which the means of five by five pixels show and softness does not.
     */
    @Test fun piecesDrawnFromKeptPicturesLookTheSame() {
        val wrong = mutableListOf<String>()
        for ((dark, rtl) in listOf(true to false, false to false, true to true)) {
            val drawn = kept(dark, false, rtl); val kept = kept(dark, true, rtl)
            assertTrue(off(soft(drawn[2], 400), soft(drawn[3], 400)).max() > 40, "a page that moved does not show")
            for (i in drawn.indices) {
                val off = off(drawn[i], kept[i]); val soft = off(soft(drawn[i], 400), soft(kept[i], 400)).max(); val mean = mean(kept[i]) - mean(drawn[i])
                val says = "${if (dark) "dark" else "light"}${if (rtl) ", right to left" else ""} $i: ${off.count { it > 0 }} differ, most ${off.max()}, softened $soft, mean $mean"
                println("KEPT $says")
                if (if (i == 0 || i == drawn.lastIndex) off.max() > 0 else soft > 8 || abs(mean) > 0.1) wrong += says
            }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("; "))
    }

    /** A sheet with two buttons on it over glass and a page, before it comes in, in four moments on its way up, and at rest. */
    private fun sheet(dark: Boolean, keeps: Boolean, share: Float = 1f, density: Int = 1): List<IntArray> {
        glassPiecesKept = keeps
        glassLensShareInMotion = share
        underWay = 0
        val frames = DrawnFrames(); val down = mutableFloatStateOf(260f)
        return ImageComposeScene(400 * density, 300 * density, Density(density.toFloat())) {
            Box(frames.modifier.fillMaxSize()) {
                LiquidGlassTheme(dark = dark, background = if (dark) Color.Black else Color.White) {
                    Canvas(Modifier.fillMaxSize()) { for (y in 0 until 300 step 11) drawRect(if (y / 11 % 2 == 0) Color(0xFFE8A050) else Color(0xFF402010), Offset(0f, y.toFloat()) * density.toFloat(), Size(400f, 11f) * density.toFloat()) }
                    Box(Modifier.offset(20.dp, 20.dp).size(200.dp, 90.dp).glassEffect(Glass.Regular))
                    GlassOverlay {
                        Canvas(Modifier.fillMaxSize()) { drawRect(Color.Black.copy(alpha = .3f * (1f - down.floatValue / 260f))) }
                        Box(Modifier.offset { IntOffset(10, 50 + down.floatValue.roundToInt()) * density.toFloat() }.size(380.dp, 240.dp).glassEffect(Glass(TestGlass.inApp(dark).copy(backdropSigma = 9.5.dp)))) {
                            Box(Modifier.offset(20.dp, 30.dp).size(150.dp, 46.dp).glassEffect(Glass.Regular))
                            Box(Modifier.offset(200.dp, 130.dp).size(56.dp).glassEffect(Glass.Regular))
                        }
                    }
                }
            }
        }.use { scene ->
            var t = 0L
            fun step() = scene.render((t * 1_000_000L).also { t += 16 })
            fun shot(): IntArray { frames.on = true; return GlassLabScene.pixelsOf(step()).also { frames.on = false } }
            frames.on = false
            // It counts as under way while it opens ([GlassPanelOpensMillis]): at rest only after that.
            repeat(40) { step().close() }
            val shots = mutableListOf(shot())
            repeat(4) { repeat(7) { down.floatValue -= 8f; step().close() }; down.floatValue -= 8f; shots += shot(); underWay = GlassTravel.lenses }
            down.floatValue = 0f
            repeat(30) { step().close() }
            assertEquals(0, GlassTravel.lenses, "the sheet still counts as under way")
            shots.apply { add(shot()) }
        }
    }

    /** What lies on a sheet goes with it as a picture. The sheet's glass changes on the way, so a button may show it as it was a tenth of a second ago:
     * over these stripes 16 levels in the mean of five by five pixels is the limit. */
    @Test fun aSlidingSheetTakesItsButtonsAlong() {
        val wrong = mutableListOf<String>()
        for (dark in listOf(true, false)) {
            val drawn = sheet(dark, false); assertEquals(0, underWay, "a sheet counts as under way where nothing is kept")
            val kept = sheet(dark, true); assertEquals(1, underWay, "the sheet does not count as under way")
            assertTrue(off(soft(drawn[2], 400), soft(drawn[3], 400)).max() > 40, "the sheet does not move")
            for (i in drawn.indices) {
                val off = off(drawn[i], kept[i]); val soft = off(soft(drawn[i], 400), soft(kept[i], 400)).max(); val mean = mean(kept[i]) - mean(drawn[i])
                val says = "${if (dark) "dark" else "light"} $i: ${off.count { it > 0 }} differ, most ${off.max()}, softened $soft, mean $mean"
                println("SHEET $says")
                if (if (i == 0 || i == drawn.lastIndex) off.max() > 0 else soft > 16 || abs(mean) > 0.3) wrong += says
            }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("; "))
    }

    /** Its glass is a blur, so half the resolution shows only at its rim: the means of five by five pixels stay within what
     * [aSlidingSheetTakesItsButtonsAlong] allows, and the whole as light as [onlyATravellingLensIsSofter] asks of a lens. */
    @Test fun aSlidingSheetIsSofterAndSharpOnceItIsThere() {
        val wrong = mutableListOf<String>()
        for (dark in listOf(true, false)) {
            val sharp = sheet(dark, true, density = 2); val half = sheet(dark, true, share = .5f, density = 2)
            for (i in sharp.indices) {
                val off = off(sharp[i], half[i]); val soft = off(soft(sharp[i], 800), soft(half[i], 800)).max(); val mean = mean(half[i]) - mean(sharp[i])
                // The sheet's middle, 40 px and more from its rim and beside its buttons: nothing there may be lighter or darker, or the sheet would change as it lands.
                val top = 50 + 260 - 64 * i + 40
                val inside = if (i !in 2..4) emptyList() else (top * 2 until minOf(top + 60, 300) * 2).flatMap { y -> (540 until 720).map { x -> y * 800 + x } }
                val even = if (inside.isEmpty()) 0.0 else mean(IntArray(inside.size) { half[i][inside[it]] }) - mean(IntArray(inside.size) { sharp[i][inside[it]] })
                val says = "dark $dark, $i: ${off.count { it > 0 }} differ, most ${off.max()}, softened $soft, mean $mean, inside $even"
                println("HALF $says")
                if (if (i == 0 || i == sharp.lastIndex) off.max() > 0 else off.max() == 0 || soft > 16 || abs(mean) >= 1.0 || abs(even) > .5) wrong += says
            }
        }
        // On a screen of one pixel to a dp it stays as it is.
        val sharp = sheet(true, true); val same = sheet(true, true, share = .5f)
        for (i in sharp.indices) assertEquals(0, off(sharp[i], same[i]).max(), "$i at one pixel to a dp")
        assertTrue(wrong.isEmpty(), wrong.joinToString("; "))
    }

    /** What a tap on a sheet sets off finds the page put aside already: the sheet counts as under way from the touch, for a while, and what is touched gets the touch. */
    @Test fun aTouchedSheetCountsAsUnderWayAtOnce() {
        glassPiecesKept = true
        val touched = mutableListOf<String>()
        fun Modifier.hears(name: String) = pointerInput(name) { awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Press) touched += name } }
        ImageComposeScene(400, 300, Density(1f)) {
            LiquidGlassTheme(dark = true, background = Color.Black) {
                Box(Modifier.fillMaxSize().hears("page"))
                GlassOverlay { Box(Modifier.offset(10.dp, 100.dp).size(380.dp, 200.dp).glassEffect(Glass.Regular)) { Box(Modifier.offset(20.dp, 30.dp).size(100.dp, 46.dp).hears("control")) } }
            }
        }.use { scene ->
            var t = 0L
            fun steps(n: Int) = repeat(n) { scene.render((t * 1_000_000L).also { t += 16 }).close() }
            fun touch(at: Offset) { scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = t); steps(2); scene.sendPointerEvent(PointerEventType.Release, at, timeMillis = t) }
            steps(45)
            assertEquals(0, GlassTravel.lenses, "at rest")
            touch(Offset(60f, 150f))
            assertEquals(1, GlassTravel.lenses, "touched"); assertEquals(1, GlassTravel.panels)
            steps(30)
            assertEquals(0, GlassTravel.lenses, "at rest again")
            touch(Offset(60f, 40f))
            steps(30)
        }
        assertEquals(listOf("control", "page"), touched)
    }

    /** One more under way, or one less, is no reason to record the page again: only the first and the last are. */
    @Test fun thePageIsNotRecordedForEachThatSetsOut() {
        glassPiecesKept = true
        var drawn = 0
        try {
            ImageComposeScene(200, 200, Density(1f)) {
                LiquidGlassTheme(dark = true, background = Color.Black) {
                    Box(Modifier.fillMaxSize()) { Box(Modifier.offset(20.dp, 20.dp).size(100.dp, 46.dp).glassEffect(Glass.Regular)) }
                }
            }.use { scene ->
                var t = 0L
                fun recorded(lenses: Int): Int { GlassTravel.lenses = lenses; val before = GlassOnce.recordings; repeat(3) { scene.render((t * 1_000_000L).also { t += 16 }).close() }; return GlassOnce.recordings - before }
                recorded(0); drawn = recorded(1)
                assertEquals(listOf(0, 0, 0), listOf(recorded(2), recorded(3), recorded(1)))
            }
        } finally { GlassTravel.lenses = 0 }
        assertTrue(drawn > 0, "nothing is kept once something sets out")
    }

    /** One piece, or many made at once, at 60 and at 20 frames a second: none grows older than the limit, and none is due the moment it is made. */
    @Test fun keptPicturesAreMadeAnewInTime() {
        for (pieces in listOf(1, 2, 3, 5, 30)) for (step in listOf(16L, 50L)) {
            var since = 1000L; var last = 0; var inARow = 0
            var ages = List(pieces) { 0L }; var most = 0; var made = 0
            assertTrue(keptGlassDue(ages.take(1), step) == 0, "one just made is due at $step ms")
            repeat(100) {
                val due = keptGlassDue(ages, step, since); most = maxOf(most, due); made += due
                if (it > 20 && due > 0 && last > 0) inARow++
                last = due; since = (if (due > 0) 0L else since) + step
                ages = (ages.drop(due) + List(due) { 0L }).map { it + step }
                assertTrue(ages.max() <= GlassKeptMillis, "$pieces pieces, $step ms: one is ${ages.max()} ms old")
            }
            val evenly = (pieces + 100 / step - 1) / (100 / step)
            assertTrue(most <= evenly, "$pieces pieces, $step ms: $most in one frame, $evenly would do")
            if (pieces <= 3 && step == 16L) assertTrue(inARow == 0, "$pieces pieces: $inARow times two frames in a row, none left for the bar")
            println("KEPT $pieces pieces at $step ms: $made made in 100 frames, at most $most in one")
        }
        assertTrue(keptGlassDue(emptyList(), 16L) == 0)
    }

    @Test fun onlyATravellingLensIsSofter() {
        val sharp = drag(1f); val soft = drag(.5f)
        val off = sharp.indices.map { off(sharp[it], soft[it]) }
        println("MOTION before ${off[0].max()}, moving ${off[1].count { it > 0 }} differ, most ${off[1].max()}, mean ${mean(sharp[1])} -> ${mean(soft[1])}, still ${off[2].max()}")
        assertTrue(off[0].max() == 0, "softer before a touch")
        assertTrue(off[1].max() > 0, "as sharp in motion as at rest")
        assertTrue(abs(mean(sharp[1]) - mean(soft[1])) < 1.0, "lighter or darker in motion: ${mean(sharp[1])} -> ${mean(soft[1])}")
        assertTrue(off[2].max() == 0, "not sharp again: ${off[2].count { it > 0 }} pixels, most ${off[2].max()}")
    }

    /** Two pieces that both could be made anew take a frame each, in turn; one that must does not wait. */
    @Test fun oneKeptPieceIsMadeAnewAtATime() {
        GlassTurn.none()
        val frames = List(4) { GlassTurn.begin(taken = false); listOf(GlassTurn.of("bar", false), GlassTurn.of("button", false)) }
        assertTrue(frames == listOf(listOf(true, false), listOf(false, true), listOf(true, false), listOf(false, true)), "$frames")
        GlassTurn.begin(taken = true)
        assertTrue(!GlassTurn.of("bar", false) && GlassTurn.of("button", true))
        // The bar waits and goes away: for one frame its turn is kept, then the button has it.
        val alone = List(3) { GlassTurn.begin(taken = false); GlassTurn.of("button", false) }
        assertTrue(alone == listOf(false, true, true), "$alone")
        GlassTurn.none()
    }
}
