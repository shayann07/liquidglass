package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** While a phone's GPU falls behind, only glass that moves is drawn at the lowered resolution ([GlassAdaptiveScale]). */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class GlassStillSharpTest {
    // The pieces here are small enough to stay sharp: most tests take that away.
    init { startTestGraphics(); glassMovingPixels = 0f }

    @AfterTest fun reset() { glassPiecesKept = glassKeepsPieces; GlassTravel.open = 0; glassMovingPixels = 50_000f }

    private inner class Page(val scene: ImageComposeScene, val move: (Int) -> Unit, private val region: () -> GlassRegion) {
        private var t = 0L
        val scale = GlassAdaptiveScale(1f)

        fun step(): IntArray = GlassLabScene.pixelsOf(scene.render((t * 1_000_000L).also { t += 16 }))

        fun settled(): IntArray { repeat(6) { step() }; return step() }

        fun lower(factor: Float) { region().state.adaptive = scale; scale.factor = factor; Snapshot.sendApplyNotifications() }

        fun press(type: PointerEventType, x: Float, y: Float) { scene.sendPointerEvent(type, Offset(x, y), timeMillis = t); step() }
    }

    /** Two round pieces over stripes: one stands at 20, 20, the other at 120 and 20 or a little further. */
    private fun page(shape: Shape = CircleShape, block: Page.() -> Unit) {
        var at by mutableIntStateOf(120)
        lateinit var region: GlassRegion
        ImageComposeScene(220, 110, Density(1f)) {
            LiquidGlassTheme(dark = true, background = Color.Black) {
                region = LocalGlassRegion.current!!
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize()) { for (x in 0 until 220 step 10) if (x / 10 % 2 == 0) drawRect(Color(0xFFE8A050), Offset(x.toFloat(), 0f), Size(10f, 110f)) }
                    Box(Modifier.offset(20.dp, 20.dp).size(70.dp).glassEffect(Glass.Regular, shape))
                    Box(Modifier.offset { IntOffset(at, 20) }.size(70.dp).glassEffect(Glass.Regular, shape))
                }
            }
        }.use { scene -> Page(scene, { at = it; Snapshot.sendApplyNotifications() }, { region }).block() }
    }

    /** The most that [a] and [b] differ in the columns [x]. */
    private fun off(a: IntArray, b: IntArray, x: IntRange): Int =
        a.indices.filter { it % 220 in x }.maxOf { i -> (0..16 step 8).maxOf { abs((a[i] ushr it and 255) - (b[i] ushr it and 255)) } }

    @Test fun glassThatStandsKeepsItsResolution() {
        lateinit var moved: IntArray
        page { settled(); move(124); moved = settled() }
        page {
            val before = settled()
            lower(.25f)
            assertEquals(0, off(before, step(), 0..219), "a lower scale alone changes no glass that stands")
            move(124)
            val now = step()
            assertEquals(0, off(before, now, 0..105), "nor does another piece that moves")
            assertTrue(off(moved, now, 110..219) > 8, "the piece that moves is drawn at the lower scale")
        }
    }

    @Test fun aPieceIsSharpAgainWhenItHasStopped() {
        lateinit var moved: IntArray
        page { settled(); move(124); moved = settled() }
        page {
            settled(); lower(.25f); move(124)
            val soft = step()
            assertTrue(off(moved, soft, 110..219) > 8)
            // Drawn again for any reason, it has not changed: what [GlassSettle] asks for.
            lower(.3f)
            assertEquals(0, off(moved, step(), 0..219), "the piece is drawn once more, sharp")
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun aPieceAsksToBeDrawnAgain150MsAfterItWasLastSoft() = runTest {
        val settle = GlassSettle(this) { currentTime * 1_000_000L }
        repeat(20) { settle.drawnSoft(); advanceTimeBy(16) }
        assertEquals(0, settle.read(), "while it moves")
        advanceTimeBy(100)
        assertEquals(0, settle.read())
        advanceTimeBy(150)
        assertEquals(1, settle.read(), "once, when it has stopped")
        advanceTimeBy(5_000)
        assertEquals(1, settle.read())
        settle.drawnSoft(); advanceTimeBy(300)
        assertEquals(2, settle.read(), "and again after the next movement")
    }

    /** A piece whose shape is a path has no sharper picture to ask for: asking all the same kept an idle screen drawing. */
    @Test fun aScreenAtRestStopsDrawingWhateverTheShape() {
        for (shape in listOf(CircleShape, CutCornerShape(12.dp))) page(shape) {
            settled(); lower(.25f); move(124); step()
            fun asksAgain(): Boolean {
                Thread.sleep(400)
                Snapshot.sendApplyNotifications()
                return scene.hasInvalidations().also { step() }
            }
            // A round piece asks once, to be sharp again.
            repeat(2) { asksAgain() }
            repeat(3) { assertFalse(asksAgain(), "$shape draws on a screen that rests") }
        }
    }

    @Test fun aSmallPieceThatMovesStaysSharp() {
        glassMovingPixels = 50_000f
        lateinit var moved: IntArray
        page { settled(); move(124); moved = settled() }
        page { settled(); lower(.25f); move(124); assertEquals(0, off(moved, step(), 0..219)) }
        // Also over a page that is taken to move, where glass that stands is lowered.
        page { settled(); lower(.25f); scale.pageMoves = true; Snapshot.sendApplyNotifications(); step(); move(124); assertEquals(0, off(moved, step(), 110..219)) }
        // A pressed button and a menu on a 720 x 1600 phone at 2 px a dp.
        assertEquals(1f, movingGlassScale(.5625f, 1f, Size(160f, 96f), 96f))
        assertEquals(.5625f, movingGlassScale(.5625f, 1f, Size(500f, 530f), 96f))
        assertEquals(.3125f, movingGlassScale(.25f, 1f, Size(500f, 530f), 96f))
    }

    @Test fun allGlassIsLoweredWhileThePageMovesUnderIt() = page {
        val before = settled()
        lower(.25f)
        scale.pageMoves = true
        Snapshot.sendApplyNotifications()
        val now = step()
        assertTrue(off(before, now, 0..105) > 8 && off(before, now, 110..219) > 8)
        scale.pageMoves = false
        Snapshot.sendApplyNotifications()
        assertEquals(0, off(before, step(), 0..219))
    }

    @Test fun aFingerThatDragsOnNoGlassMovesThePage() {
        glassPiecesKept = true
        page {
            settled()
            fun drag(from: Float): Int {
                val before = GlassTravel.pageDrags
                press(PointerEventType.Press, from, 100f)
                for (i in 1..6) press(PointerEventType.Move, from, 100f - i * 10f)
                press(PointerEventType.Release, from, 40f)
                return GlassTravel.pageDrags - before
            }
            assertTrue(drag(105f) > 0, "a finger on the page")
            GlassTravel.open = 1
            assertEquals(0, drag(105f), "a finger while a menu is open")
        }
    }

    @Test fun lateFramesLowerTheStillGlassUntilFramesAreInTime() {
        val ms = 1_000_000L
        val watch = GlassPageWatch()
        var t = 1_000L
        var moves = false
        fun frame(gpu: Long, panel: Boolean = false): Boolean { t += 16; moves = watch.moves(moves, t * ms, 20 * ms, gpu * ms, panel); return moves }
        assertFalse(frame(40)); assertFalse(frame(40)); assertFalse(frame(9)); assertFalse(frame(40)); assertFalse(frame(40))
        assertTrue(frame(40), "three late frames in a row")
        repeat(18) { assertTrue(frame(9), "in time for ${(it + 1) * 16} ms") }
        repeat(2) { frame(9) }
        assertFalse(moves, "in time for 300 ms")
        repeat(2) { assertFalse(frame(40, panel = true)) }
        assertTrue(frame(40, panel = true), "a panel that opens over a page that still changes")
    }

    @Test fun aPanelIsLoweredOnlyWhileItOpens() {
        val ms = 1_000_000L
        val watch = GlassPageWatch()
        var moves = false
        fun late(at: Long, panel: Boolean = true): Boolean { moves = watch.moves(moves, at * ms, 40 * ms, 40 * ms, panel); return moves }
        for (t in 5_000L..6_000L step 40) late(t)
        assertTrue(moves, "while it opens")
        // A segment tapped on the sheet, or a menu over it, brings more glass: the page underneath stands all the same.
        for (t in 6_040L..9_000L step 40) assertFalse(late(t), "open since 5000, at $t")
        late(9_040, panel = false)
        for (t in 9_080L..9_160L step 40) late(t)
        assertTrue(moves, "the next panel opens")
    }

    @Test fun aDraggedPageMovesUntilAllRests() {
        val ms = 1_000_000L
        val watch = GlassPageWatch()
        assertFalse(watch.dragged())
        GlassTravel.pageDrags++
        assertTrue(watch.dragged()); assertFalse(watch.dragged())
        for (i in 1..100L) assertTrue(watch.moves(true, i * 16 * ms, 16 * ms, 9 * ms, panel = false), "frame $i")
        watch.moves(true, 2_000 * ms, 16 * ms, 9 * ms, panel = true)
        assertFalse(watch.moves(true, 3_100 * ms, 16 * ms, 9 * ms, panel = true), "a menu that stands open over it: the page is still")
    }
}
