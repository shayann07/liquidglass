package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Glass in a [GlassOverlay] looks through everything under it: the scrim, glass on the page with what is on it, and an
 * overlay opened before. Each case is compared with the same glass over a page that is painted as it should be seen.
 * Found in the planets app (26 December): text on the search panel read 1.9:1 because the panel showed the page undimmed.
 */
class GlassOverWhatIsUnderItTest {
    init { startTestGraphics() }

    private val out = File("build/held-colour/under").apply { mkdirs() }
    private val pale = Color(0xFFE8D8A0)
    private val red = Color(0xFFB02020)
    private val scrim = Color.Black.copy(alpha = .6f)
    private val dimmed = Color(0xFF5D5640)

    private fun scene(content: @Composable () -> Unit, block: (frame: () -> BufferedImage) -> Unit) {
        val scene = ImageComposeScene(320, 200, Density(1f), content = content)
        var time = 0L
        try {
            block {
                time += 16_666_667L
                org.jetbrains.skia.Bitmap.makeFromImage(scene.render(time)).asComposeImageBitmap().toAwtImage()
            }
        } finally { scene.close() }
    }

    private fun settled(name: String, content: @Composable () -> Unit): BufferedImage {
        lateinit var image: BufferedImage
        scene(content) { frame -> repeat(20) { image = frame() } }
        ImageIO.write(image, "png", File(out, "$name.png"))
        return image
    }

    /** The widest difference in any channel over the panel, 100..220 by 80..120, away from its edge; [whole]: over the picture. */
    private fun BufferedImage.off(other: BufferedImage, whole: Boolean = false): Int = (if (whole) 0 until 200 else 80 until 120).maxOf { y -> (if (whole) 0 until 320 else 100 until 220).maxOf { x ->
        val a = getRGB(x, y); val b = other.getRGB(x, y)
        listOf(16, 8, 0).maxOf { abs((a shr it and 255) - (b shr it and 255)) }
    } }

    @Composable private fun Theme(page: Color, content: @Composable () -> Unit) = LiquidGlassTheme(dark = true) {
        Box(Modifier.fillMaxSize().background(page)) { content() }
    }

    private val glass = Glass(GlassStyle.sheet(true))
    private val shape = RoundedCornerShape(20.dp)

    @Composable private fun Panel(modifier: Modifier = Modifier) = Box(modifier.size(200.dp, 100.dp).glassEffect(glass, shape))
    @Composable private fun Sheet() = GlassOverlay { Panel(Modifier.align(Alignment.Center)) }

    @Composable private fun Cards(count: Int) = LazyColumn(Modifier.fillMaxSize()) { items(count) {
        Box(Modifier.size(320.dp, (200 / count).dp).glassEffect(glass, RoundedCornerShape(0.dp)).background(red))
    } }

    private fun check(faults: MutableList<String>, name: String, seen: BufferedImage, wanted: BufferedImage, limit: Int = 2, whole: Boolean = false) {
        val off = seen.off(wanted, whole)
        println("UNDER $name $off")
        if (off > limit) faults += "$name: $off levels off"
    }

    @Test fun glassInAnOverlaySeesWhatLiesUnderIt() {
        val faults = ArrayList<String>()
        val overDimmed = settled("want-dimmed") { Theme(dimmed) { Sheet() } }
        val overRed = settled("want-red") { Theme(red) { Sheet() } }
        check(faults, "scrim", settled("scrim") { Theme(pale) { GlassOverlay {
            Box(Modifier.fillMaxSize().background(scrim)); Panel(Modifier.align(Alignment.Center))
        } } }, overDimmed, whole = true)
        check(faults, "scrim, the panel in layers of its own", settled("scrim-layers") { Theme(pale) { GlassOverlay {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = .6f }.background(Color.Black))
            BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { }, Alignment.Center) { Box(Modifier.graphicsLayer { translationX = 0f }) { Panel() } }
        } } }, overDimmed)
        check(faults, "glass on the page", settled("page-glass") { Theme(pale) {
            Box(Modifier.size(320.dp, 200.dp).glassEffect(glass, RoundedCornerShape(0.dp)).background(red)); Sheet()
        } }, overRed)
        check(faults, "a menu over a sheet", settled("menu") { Theme(pale) {
            GlassOverlay { Box(Modifier.fillMaxSize().glassEffect(glass, RoundedCornerShape(0.dp)).background(red)) }; Sheet()
        } }, overRed)
        check(faults, "a menu opened in a sheet", settled("menu-in") { Theme(pale) {
            GlassOverlay { Box(Modifier.fillMaxSize().glassEffect(glass, RoundedCornerShape(0.dp)).background(red)) { Sheet() } }
        } }, overRed)
        assertTrue(faults.isEmpty(), "Glass in an overlay does not show what lies under it: $faults")
    }

    /** The scrim is there from the glass's first frame, and the glass follows a scrim that fades by itself. */
    @Test fun theGlassFollowsItsScrimFrameByFrame() {
        val wanted = settled("want-dimmed") { Theme(dimmed) { Sheet() } }
        var open by mutableStateOf(false)
        var alpha by mutableFloatStateOf(.6f)
        val faults = ArrayList<String>()
        scene({ Theme(pale) { if (open) GlassOverlay {
            Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }.background(Color.Black)); Panel(Modifier.align(Alignment.Center))
        } } }) { frame ->
            repeat(3) { frame() }
            open = true
            check(faults, "first frame", frame(), wanted)
            repeat(5) { frame() }
            alpha = 0f; frame(); val clear = frame()
            check(faults, "scrim gone", clear, settled("want-pale") { Theme(pale) { Sheet() } })
            alpha = .6f
            check(faults, "scrim back", frame(), wanted)
        }
        assertTrue(faults.isEmpty(), "$faults")
    }

    /** An element that was a lens, which looks at the bare page, sees the scrim once it is ordinary glass. */
    @Test fun aLensThatTurnsIntoGlassSeesItsScrim() {
        val wanted = settled("want-dimmed") { Theme(dimmed) { Sheet() } }
        var lens by mutableStateOf(true)
        val faults = ArrayList<String>()
        scene({ Theme(pale) { GlassOverlay {
            Box(Modifier.fillMaxSize().background(scrim))
            Box(Modifier.align(Alignment.Center).size(200.dp, 100.dp).glassEffect(if (lens) Glass.Lens() else glass, shape))
        } } }) { frame ->
            repeat(10) { frame() }
            lens = false
            repeat(20) { frame() }
            check(faults, "a lens turned into glass", frame(), wanted)
        }
        assertTrue(faults.isEmpty(), "$faults")
    }

    /** What a list composes while it is laid out, or gains later, stays under an open sheet. */
    @Test fun aSheetLiesOverGlassThatIsComposedAfterIt() {
        val wanted = settled("want-red") { Theme(red) { Sheet() } }
        val faults = ArrayList<String>()
        var items by mutableIntStateOf(1)
        scene({ Theme(pale) {
            Cards(items)
            Sheet()
        } }) { frame ->
            val first = frame()
            ImageIO.write(first, "png", File(out, "list-first.png"))
            check(faults, "composed in the same frame", first, wanted)
            repeat(5) { frame() }
            items = 2; frame()
            // The second card's shadow darkens the first one's edge, so two cards are compared with two cards.
            val both = settled("want-two") { Theme(pale) { Cards(2); GlassOverlay { Panel(Modifier.align(Alignment.Center)) } } }
            check(faults, "two cards from the start", both, wanted, limit = 6)
            check(faults, "an item that came later", frame(), both)
        }
        assertTrue(faults.isEmpty(), "Glass on the page lies over the sheet: $faults")
    }
}
