package com.wexpa.liquidglass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.concurrent.Executor
import javax.swing.SwingUtilities
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.asCoroutineDispatcher

/**
 * Words on see-through tiles over a picture: no word keeps the colour that has the clearly worse contrast against what it
 * stands on. Measured on the picture as drawn, under each word's own box, with the same scene drawn without its content as
 * the ground. Where a tile is half dark and half light, its one colour is judged by the word.
 */
@OptIn(LiquidGlassDiagnosticApi::class)
class GlassForegroundTileContrastTest {
    private class Spot(val tile: String, val part: String) {
        var box = Rect.Zero
        var colour = Color.Unspecified
    }

    private val eventThread = Executor { SwingUtilities.invokeLater(it) }.asCoroutineDispatcher()
    private fun <T> onEventThread(block: () -> T): T { var r: Result<T>? = null; SwingUtilities.invokeAndWait { r = runCatching(block) }; return r!!.getOrThrow() }

    private fun shot(content: @Composable () -> Unit): IntArray {
        val scene = onEventThread { ImageComposeScene(Width, Height, Density(3f), coroutineContext = eventThread) { content() } }
        var n = 0L
        fun frame() = onEventThread { n += 100_000_000; scene.render(n) }
        // The page is read on a timer on the desktop; give it and the fade their time. A frame takes seconds without a graphics card, so they are few.
        repeat(8) { frame().close(); Thread.sleep(100) }
        val pixels = frame().use { GlassLabScene.pixelsOf(it) }
        onEventThread { scene.close() }
        return pixels
    }

    @Composable private fun Tile(spots: MutableMap<String, Spot>, name: String, glass: Glass, shape: Shape, w: Int, x: Int, y: Int, label: String?, ink: Color, drawn: Boolean) =
        Box(Modifier.offset(x.dp, y.dp).size(w.dp, 72.dp).glassEffect(glass, shape), Alignment.CenterStart) {
            GlassForeground { readable ->
                val colour = readable(ink)
                fun spot(part: String) = spots.getOrPut("$name $part") { Spot(name, part) }.also { it.colour = colour }
                val icon = spot("icon")
                Row(Modifier.padding(horizontal = 18.dp), Arrangement.Start, Alignment.CenterVertically) {
                    Canvas(Modifier.size(34.dp).onGloballyPositioned { icon.box = it.boundsInRoot() }) {
                        if (drawn) drawCircle(colour, size.width * .4f)
                    }
                    if (label != null) {
                        val word = spot(label)
                        BasicText(label, Modifier.padding(start = 14.dp).onGloballyPositioned { word.box = it.boundsInRoot() },
                            style = TextStyle(if (drawn) colour else Color.Transparent, 15.sp, FontWeight.SemiBold))
                    }
                }
            }
        }

    private fun tiles(planet: String, dark: Boolean): Pair<List<Spot>, IntArray> {
        val file = File("../docs/assets/planets/$planet-${if (dark) "dark" else "light"}.webp")
        val picture = org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
        val ground = if (dark) Color(0xFF05060A) else Color(0xFFDDE4E8)
        fun scene(spots: MutableMap<String, Spot>, drawn: Boolean) = shot {
            LiquidGlassTheme(dark, ground) {
                Box(Modifier.fillMaxSize().background(ground)) {
                    Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    val rest = Glass.ControlCenterTile
                    val lit = Glass(GlassStyle.controlCenterTile(active = true))
                    val black = Color(0xFF1C1C1E)
                    Tile(spots, "moon", rest, CircleShape, 72, 24, 32, null, Color.White, drawn)
                    Tile(spots, "sun", lit, CircleShape, 72, 112, 32, null, black, drawn)
                    Tile(spots, "Focus", rest, RoundedCornerShape(36.dp), 136, 200, 32, "Focus", Color.White, drawn)
                    Tile(spots, "Wi-Fi", lit, RoundedCornerShape(36.dp), 160, 24, 128, "Wi-Fi", black, drawn)
                    Tile(spots, "Music", rest, RoundedCornerShape(36.dp), 136, 200, 128, "Music", Color.White, drawn)
                }
            }
        }
        val spots = LinkedHashMap<String, Spot>()
        scene(spots, drawn = true)
        val bare = scene(LinkedHashMap(), drawn = false)
        return spots.values.toList() to bare
    }

    /** The middle one of the contrasts [ink] has against the pixels of [box]. */
    private fun contrast(ink: Color, pixels: IntArray, box: Rect): Float {
        val own = ink.luminance()
        val all = (box.top.roundToInt() until box.bottom.roundToInt()).flatMap { y ->
            (box.left.roundToInt() until box.right.roundToInt()).map { x ->
                val under = Color(pixels[y * Width + x]).luminance()
                (maxOf(own, under) + .05f) / (minOf(own, under) + .05f)
            }
        }.sorted()
        return all[all.size / 2]
    }

    @Test fun noWordKeepsTheClearlyWorseColour() {
        val wrong = ArrayList<String>()
        for (planet in listOf("earth", "saturn", "uranus")) for (dark in listOf(false, true)) {
            val (spots, bare) = tiles(planet, dark)
            val words = spots.filter { it.part != "icon" }.map { it.tile }.toSet()
            for (spot in spots) {
                val light = spot.colour.luminance() > .179f
                val chosen = contrast(spot.colour, bare, spot.box)
                val other = contrast(if (light) Color.Black else Color.White, bare, spot.box)
                val line = "$planet ${if (dark) "dark" else "light"} ${spot.tile} ${spot.part}: " +
                    "${if (light) "white" else "black"} %.2f, the other %.2f".format(chosen, other)
                println("TILE $line")
                // One colour a tile: an icon beside a word follows what is best for the word.
                if ((spot.part != "icon" || spot.tile !in words) && chosen < GlassInkChoice.Readable && other > chosen * GlassInkChoice.Margin) wrong += line
            }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    private companion object {
        const val Width = 1080
        const val Height = 720
    }
}
