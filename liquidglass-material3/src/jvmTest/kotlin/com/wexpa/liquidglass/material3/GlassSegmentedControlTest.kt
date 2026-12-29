package com.wexpa.liquidglass.material3

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.LiquidGlassDiagnosticApi
import com.wexpa.liquidglass.LiquidGlassDiagnostics
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** The segmented control answers a finger as iOS's does: a held thumb is carried, a press elsewhere only marks its segment until it lifts. */
@OptIn(ExperimentalTestApi::class)
class GlassSegmentedControlTest {
    private var selected by mutableIntStateOf(0)
    private val clicks = mutableStateListOf<Int>()
    private var striped by mutableStateOf(false)
    private var disabled by mutableIntStateOf(-1)

    @OptIn(LiquidGlassDiagnosticApi::class)
    @AfterTest fun reset() = LiquidGlassDiagnostics.reset()

    /** A control of three on a card, over a page of black and white stripes, 6 dp each, once [striped]. */
    private fun onACard(dark: Boolean, body: DesktopComposeUiTest.(row: Rect) -> Unit) = runDesktopComposeUiTest(340, 110, testTimeout = 4.minutes) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) { MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                Scaffold(Modifier.size(340.dp, 110.dp)) { _ ->
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color.Gray)
                        if (striped) for (i in 0..32) drawRect(if (i % 2 == 0) Color.White else Color.Black, Offset(i * 12f, 0f), Size(12f, size.height))
                    }
                    Card(Modifier.padding(10.dp).size(320.dp, 90.dp)) {
                        SingleChoiceSegmentedButtonRow(Modifier.padding(10.dp, 22.dp).testTag("row")) {
                            for (i in 0..2) SegmentedButton(selected == i, { selected = i; clicks += i }, SegmentedButtonDefaults.itemShape(i, 3), enabled = i != disabled) { Text("Item") }
                        }
                    }
                }
            } }
        }
        run(400)
        body(onNodeWithTag("row", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot)
    }

    /** Every frame is drawn, and takes seconds on a processor while there is a held lens: no longer than it takes to settle. */
    private fun DesktopComposeUiTest.run(millis: Long) { repeat((millis / 50).toInt()) { mainClock.advanceTimeBy(50); waitForIdle() } }
    private fun DesktopComposeUiTest.picture(): PixelMap = onRoot().captureToImage().toPixelMap()
    private fun Rect.cell(i: Int) = Offset(left + width * (i + .5f) / 3f, center.y)
    /** The mean grey of a strip of the track or thumb beside a label. */
    private fun PixelMap.beside(at: Offset): Float { val y = at.y.roundToInt(); return (0 until 10).map { this[(at.x - 44f).roundToInt() + it, y].red }.average().toFloat() }
    /** The label's strongest difference from what it lies on. */
    private fun PixelMap.ink(at: Offset): Float { val on = beside(at); var most = 0f
        for (x in -16..16) for (y in -7..7) most = maxOf(most, abs(this[(at.x + x).roundToInt(), (at.y + y).roundToInt()].red - on)); return most }

    @Test fun aPressOnAnotherSegmentOnlyDimsItsLabelUntilTheFingerLifts() = onACard(dark = true) { row ->
        val rest = picture()
        val thumb = rest.beside(row.cell(0)); val track = rest.beside(row.cell(2))
        assertTrue(thumb - track > .08f, "a thumb at rest: $thumb on a track of $track")
        onRoot().performTouchInput { down(row.cell(2)) }; run(500)
        val held = picture()
        assertEquals(thumb, held.beside(row.cell(0)), .02f, "the thumb stays where it is")
        assertEquals(track, held.beside(row.cell(2)), .02f, "no thumb comes to the finger")
        assertEquals(.5f, held.ink(row.cell(2)) / rest.ink(row.cell(2)), .12f, "the pressed label is half as strong")
        assertEquals(1f, held.ink(row.cell(1)) / rest.ink(row.cell(1)), .05f, "and only that one")
        assertEquals(emptyList(), clicks.toList(), "nothing is selected yet")
        onRoot().performTouchInput { up() }; run(900)
        assertEquals(listOf(2), clicks.toList())
        val after = picture()
        assertEquals(thumb, after.beside(row.cell(2)), .02f, "the thumb has come")
        assertEquals(track, after.beside(row.cell(0)), .02f, "and has left")
        assertEquals(rest.ink(row.cell(0)), after.ink(row.cell(2)), .06f, "the label is itself again")
    }

    @Test fun aHeldThumbIsCarriedAndItsLabelsAreNotDimmed() = onACard(dark = true) { row ->
        val rest = picture()
        onRoot().performTouchInput { down(row.cell(0)) }; run(250)
        repeat(10) { i -> onRoot().performTouchInput { moveTo(row.cell(0) + (row.cell(1) - row.cell(0)) * ((i + 1) / 10f)) }; mainClock.advanceTimeBy(16) }
        run(250)
        val held = picture()
        assertTrue(held.ink(row.cell(1)) > rest.ink(row.cell(1)) * .85f, "the label under the lens: ${held.ink(row.cell(1))} of ${rest.ink(row.cell(1))}")
        // iOS's lens leaves the track as it is (61 levels of 61); ours showed the page behind the card in it, 74 levels brighter on a phone.
        assertEquals(rest.beside(row.cell(2)), held.beside(row.cell(1)), .04f, "the lens is as dark as the track under it")
        assertEquals(emptyList(), clicks.toList(), "nothing is selected before the finger lifts")
        onRoot().performTouchInput { up() }; run(100)
        assertEquals(listOf(1), clicks.toList())
    }

    /** Tapped it does nothing, and a thumb that is carried to it goes back to where it was. About where the thumb is and not how it looks: without shaders. */
    @OptIn(LiquidGlassDiagnosticApi::class)
    @Test fun aDisabledSegmentIsNotSelected() { LiquidGlassDiagnostics.standIn = true; disabled = 1; onACard(dark = true) { row ->
        val rest = picture()
        val thumb = rest.beside(row.cell(0)); val track = rest.beside(row.cell(2))
        onRoot().performTouchInput { down(row.cell(1)) }; run(100)
        onRoot().performTouchInput { up() }; run(1500)
        assertEquals(thumb, picture().beside(row.cell(0)), .02f, "tapped: the thumb has not moved")
        onRoot().performTouchInput { down(row.cell(0)) }; run(400)
        repeat(10) { i -> onRoot().performTouchInput { moveTo(row.cell(0) + (row.cell(1) - row.cell(0)) * ((i + 1) / 10f)) }; mainClock.advanceTimeBy(16) }
        run(300)
        onRoot().performTouchInput { up() }; run(2500)
        val after = picture()
        assertEquals(thumb, after.beside(row.cell(0)), .02f, "carried: the thumb is back")
        assertEquals(track, after.beside(row.cell(1)), .02f, "and not on the disabled segment")
        assertEquals(emptyList(), clicks.toList())
    } }

    @Test fun theTrackShowsTheCardAndNotThePageBehindIt() {
        for (dark in listOf(true, false)) { selected = 0; striped = true; onACard(dark) { row ->
            val p = picture()
            // How far the page's stripes come through, over three of them: on the card just over the row, and on the track.
            fun swing(y: Float): Float { val reds = (0 until 72).map { p[(row.left + row.width / 3f + 12f).roundToInt() + it / 2, y.roundToInt()].red }; return reds.max() - reds.min() }
            val card = swing(row.top - 8f); val track = swing(row.top + 6f)
            println("dark $dark: stripes $card on the card, $track on the track")
            assertTrue(track <= card + .02f, "dark $dark: the track is a hole in the card, $track against $card")
        } }
    }
}
