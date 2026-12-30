package com.wexpa.liquidglass.material3

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.coroutines.CoroutineContext
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable

/**
 * A held [Switch] inside glass shows its own track and the glass around it through the knob's lens, not the page behind.
 * Frames go to `build/reports/atlas/nested-glass` (record: `review/atlas/nested-glass-2026-12-25/`): Skia software
 * renders at 2 px per dp from the desktop test host, not device captures.
 */
@OptIn(ExperimentalTestApi::class)
class GlassKnobInGlassTest {
    private val out = File("build/reports/atlas/nested-glass").apply { mkdirs() }
    private val label = System.getenv("ATLAS_LABEL") ?: "after"

    /** Red and white stripes, 4 dp each: no green, so green in the lens can only be the track. */
    @Composable private fun Page(width: Int, height: Int, content: @Composable BoxScope.() -> Unit) = CompositionLocalProvider(LocalDensity provides Density(2f)) {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Scaffold(Modifier.size(width.dp, height.dp)) { _ ->
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color.White)
                        var x = 0f
                        while (x < size.width) { drawRect(Color(0xFFD02030), Offset(x, 0f), Size(8f, size.height)); x += 16f }
                    }
                    content()
                }
            }
        }
    }

    @Composable private fun Setting() {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Bluetooth"); Switch(true, {}, Modifier.testTag("switch"))
        }
    }

    private fun hold(name: String, inGlass: Boolean = true, width: Int = 230, height: Int = 130, content: @Composable BoxScope.() -> Unit) = runDesktopComposeUiTest(width * 2, height * 2, testTimeout = 4.minutes) {
        mainClock.autoAdvance = false
        // Between the frames it looks at the scene is composed, laid out and recorded but not one pixel is computed: that is nearly all the time.
        var draws by mutableStateOf(false)
        setContent { Box(Modifier.drawWithContent { if (draws) drawContent() else clipRect(right = 0f, bottom = 0f) { this@drawWithContent.drawContent() } }) { Page(width, height, content) } }
        /** Lets [ms] pass, as many frames as [MainTestClock.advanceTimeBy] makes of them; the last one is drawn. */
        fun settle(ms: Long) {
            draws = false; Snapshot.sendApplyNotifications(); mainClock.advanceTimeBy(ms - 16)
            draws = true; Snapshot.sendApplyNotifications(); mainClock.advanceTimeByFrame()
        }
        settle(1000)
        fun shot(save: String? = null): BufferedImage {
            val img = onAllNodes(isRoot())[0].captureToImage().toAwtImage()
            if (save != null) ImageIO.write(img, "png", File(out, "$label-$name-$save.png"))
            return img
        }
        val rest = shot("rest")
        val b = onNodeWithTag("switch").fetchSemanticsNode().boundsInRoot
        // The knob's middle when on: 2 + 22 + 37 / 2 dp along the track.
        val x = (b.left + 42.5f * 2).toInt(); val y = b.center.y.toInt()
        /** The page's stripes over the lens's flat middle, 2 dp above the track and at its centre line. */
        fun BufferedImage.stripes(row: Int): Int {
            val l = (x - 16 until x + 16).map { val p = getRGB(it, row); ((p shr 8 and 255) + (p and 255)) / 2 }
            return (0 until l.size - 8).sumOf { abs(l[it] - l[it + 8]) } / (l.size - 8)
        }
        // Every frame is looked at before the test fails, so that the pictures of a failing run are complete.
        val wrong = ArrayList<String>()
        fun check(img: BufferedImage, frame: String, white: Boolean = true, green: Boolean = true) {
            val p = img.getRGB(x, y); val r = p shr 16 and 255; val g = p shr 8 and 255; val bl = p and 255
            val above = img.stripes((b.top - 4).toInt()); val mid = img.stripes(y)
            println("KNOB_IN_GLASS $label $name $frame: centre $r $g $bl, stripes above the track $above, on it $mid")
            if (!inGlass) return
            // White at rest, the green track through the lens while held, either as one turns into the other: never the page.
            if (maxOf(above, mid) >= 40) wrong += "$frame: the page's stripes show through the knob ($above above the track, $mid on it)"
            if (!(white && r > 230 && g > 230 && bl > 230) && !(green && g > r + 60 && g > bl + 40)) wrong += "$frame: the knob shows ($r, $g, $bl)"
        }
        /** Pixels over the track, around the knob's place at rest, that are neither the track's green nor near it: none without a knob. */
        fun BufferedImage.knob(): Int = (y - 26..y + 26).sumOf { row -> (x - 42..x).count { col ->
            val p = getRGB(col, row); abs((p shr 16 and 255) - 48) + abs((p shr 8 and 255) - 209) + abs((p and 255) - 88) > 24
        } }
        check(rest, "rest", green = false)
        onNodeWithTag("switch").performTouchInput { down(Offset(42.5f * 2, center.y)) }
        for (f in 1..3) {
            mainClock.advanceTimeByFrame()
            val img = shot(); check(img, "press $f")
            val seen = img.knob(); println("KNOB_IN_GLASS $label $name press $f: $seen knob pixels over the track")
            if (seen < 60) wrong += "press $f: no knob on the track ($seen pixels)"
        }
        settle(500)
        check(shot("held"), "held", white = false)
        onNodeWithTag("switch").performTouchInput { moveBy(Offset(-2f, 0f)) }; mainClock.advanceTimeByFrame(); check(shot(), "drag", white = false)
        // The switch's state is fixed, so the knob stays in its place.
        onNodeWithTag("switch").performTouchInput { up() }
        for (f in 1..2) { mainClock.advanceTimeByFrame(); check(shot(), "release $f") }
        settle(600)
        check(shot("released"), "released", green = false)
        assertTrue(wrong.isEmpty(), "$name: " + wrong.joinToString("; "))
    }

    @Test fun inAGlassCard() = hold("card") { Card(Modifier.align(Alignment.Center)) { Setting() } }

    @Test fun inAPlainCard() = hold("plain", inGlass = false) {
        Box(Modifier.align(Alignment.Center).background(Color(0xFF2C2C2E), RoundedCornerShape(24.dp))) { Setting() }
    }

    @Test fun inADialog() = hold("dialog", width = 320, height = 190) { AlertDialog({}, confirmButton = {}, text = { Setting() }) }

    @Test fun inAMenu() = hold("menu") { Box(Modifier.offset(20.dp, 20.dp).size(20.dp)) { DropdownMenu(true, {}) { Setting() } } }

    /**
     * The frames after a press, each composed, laid out and drawn once as on a screen. The test host above runs a frame of its own
     * before it takes a picture, and so never showed the first one, where the lens was the page under the menu: a hole in the switch.
     */
    @Test fun everyFrameOfAPressInAMenu() {
        var place = Rect.Zero
        // As in a window: what composition starts waits for its turn. Run at once, it composes the lens again before the frame is drawn.
        val waiting = ArrayDeque<Runnable>()
        val turns = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) { waiting += block }
        }
        ImageComposeScene(460, 260, Density(2f), coroutineContext = turns) {
            Page(230, 130) {
                Box(Modifier.offset(20.dp, 20.dp).size(20.dp)) {
                    DropdownMenu(true, {}) {
                        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Bluetooth"); Switch(true, {}, Modifier.onGloballyPositioned { place = it.boundsInRoot() })
                        }
                    }
                }
            }
        }.use { scene ->
            var t = 0L
            fun frame(ms: Long): BufferedImage {
                t += ms
                while (waiting.isNotEmpty()) waiting.removeFirst().run()
                return scene.render(t * 1_000_000).toComposeImageBitmap().toAwtImage()
            }
            repeat(10) { frame(100) }
            val at = Offset(place.left + 42.5f * 2, place.center.y)
            val wrong = ArrayList<String>()
            fun look(img: BufferedImage, frame: String) {
                val p = img.getRGB(at.x.toInt(), at.y.toInt()); val r = p shr 16 and 255; val g = p shr 8 and 255; val b = p and 255
                println("KNOB_IN_GLASS $label drawn once $frame: centre $r $g $b")
                ImageIO.write(img, "png", File(out, "$label-once-${frame.replace(' ', '-')}.png"))
                // White, the track's green, or on its way from one to the other, (52, 199, 89), within 6 levels; the page under the menu is none of them.
                val gone = (255 - r) / 203f
                val between = abs(255 - 56 * gone - g) <= 6 && abs(255 - 166 * gone - b) <= 6
                if (!(r > 230 && g > 230 && b > 230) && !(g > r + 60 && g > b + 40) && !between) wrong += "$frame: the knob shows ($r, $g, $b)"
            }
            look(frame(16), "rest")
            scene.sendPointerEvent(PointerEventType.Press, at, timeMillis = t)
            for (f in 1..4) look(frame(16), "press $f")
            assertTrue(wrong.isEmpty(), wrong.joinToString("; "))
        }
    }

    @Test fun inASheet() = hold("sheet") { ModalBottomSheet({}, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { Setting() } }
}
