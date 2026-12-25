package com.wexpa.liquidglass.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextPainter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Image
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

/** Pictures that are there in the first frame: a test does not wait for a decoder on another thread. */
private object ReadyPictures : PlanetPictures {
    private val kept = HashMap<String, ImageBitmap>()
    override fun cached(name: String): ImageBitmap = kept.getOrPut(name) {
        Image.makeFromEncoded(checkNotNull(javaClass.getResourceAsStream("/planets/$name.webp")).use { it.readBytes() }).toComposeImageBitmap()
    }
    override suspend fun load(name: String): ImageBitmap = cached(name)
}

@Composable
internal fun Atlas(content: @Composable () -> Unit) = CompositionLocalProvider(LocalPlanetPictures provides ReadyPictures, content = content)

/** The planet screen's own behaviour, and renders of it for looking at and for measuring text contrast. */
@OptIn(ExperimentalTestApi::class)
class AtlasStudioTest {
    private val out = File("build/reports/atlas/studio").apply { mkdirs() }

    private fun atlas(width: Int, height: Int, density: Float = 1f, font: Float = 1f, content: @Composable () -> Unit,
                      check: DesktopComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest((width * density).roundToInt(), (height * density).roundToInt(), testTimeout = 20.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(density, font)) {
                    Box(Modifier.size(width.dp, height.dp).testTag("app")) { Atlas(content) }
                }
            }
            waitForIdle()
            check()
        }

    private fun DesktopComposeUiTest.name() = onNodeWithTag("planet-name").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }
    private fun DesktopComposeUiTest.lens(): Rect = onNodeWithTag("atlas-lens").fetchSemanticsNode().boundsInRoot

    @Test fun everyPlanetCanBeChosenByNameByStepAndByKey() = atlas(1000, 640, .5f, content = {
        LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true)
    }) {
        assertEquals("Jupiter", name())
        for (planet in Planet.entries) {
            onNodeWithTag("planet-${planet.name.lowercase()}").performClick()
            waitForIdle()
            assertEquals(planet.title, name())
        }
        onNodeWithTag("planet-next").assertIsNotEnabled()
        onNodeWithTag("planet-previous").performClick()
        waitForIdle()
        assertEquals("Uranus", name())
        onNodeWithTag("planet-uranus").performKeyInput { pressKey(Key.DirectionLeft); pressKey(Key.DirectionLeft); pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals("Saturn", name())
    }

    @Test fun aSwipeTurnsThePageAndAShortOneDoesNot() = atlas(390, 844, .5f, content = {
        LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true)
    }) {
        fun swipe(from: Float, to: Float) = onNodeWithTag("atlas-canvas").performTouchInput {
            swipe(Offset(width * from, height * .40f), Offset(width * to, height * .40f), 300)
        }
        onNodeWithTag("lens-toggle").performClick()
        swipe(.9f, .1f); waitForIdle()
        assertEquals("Saturn", name())
        swipe(.1f, .9f); waitForIdle()
        assertEquals("Jupiter", name())
        onNodeWithTag("atlas-canvas").performTouchInput {
            down(Offset(width * .5f, height * .4f)); moveBy(Offset(-width * .1f, 0f), 200); advanceEventTime(400); moveBy(Offset(width * .02f, 0f)); up()
        }
        waitForIdle()
        assertEquals("Jupiter", name())
        // The dots: the first is Mercury, and sliding along them reaches the last.
        onNodeWithTag("planet-index").performTouchInput { down(Offset(4f, height / 2f)) }
        waitForIdle(); assertEquals("Mercury", name())
        onNodeWithTag("planet-index").performTouchInput { moveTo(Offset(width - 4f, height / 2f)); up() }
        waitForIdle(); assertEquals("Neptune", name())
    }

    @Test fun theMagnifierStopsAtEveryEdgeAndComesBackToItsPlace() = atlas(1000, 640, .5f, content = {
        LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true)
    }) {
        val home = lens()
        val page = onNodeWithTag("atlas-canvas").fetchSemanticsNode().boundsInRoot
        val margin = 12 * .5f
        fun drag(by: Offset): Rect {
            onNodeWithTag("atlas-lens").performTouchInput { down(center); moveBy(by); moveBy(by); up() }
            waitForIdle()
            return lens()
        }
        assertEquals(page.right - margin, drag(Offset(2000f, 0f)).right, 1f)
        assertEquals(page.left + margin, drag(Offset(-2000f, 0f)).left, 1f)
        assertEquals(page.top + margin, drag(Offset(0f, -2000f)).top, 1f)
        assertEquals(page.bottom - margin, drag(Offset(0f, 2000f)).bottom, 1f)
        onNodeWithTag("lens-toggle").performClick()
        onNodeWithTag("atlas-lens").assertDoesNotExist()
        onNodeWithTag("lens-toggle").performClick()
        waitForIdle()
        assertEquals(home, lens())
    }

    @Test fun theThemeFollowsItsSwitchAndNotThePlanet() {
        val seen = ArrayList<Boolean>()
        atlas(1000, 640, .5f, content = {
            LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true, onDarkChange = { seen += it })
        }) {
            fun ground() = onNodeWithTag("app").captureToImage().toPixelMap()[3, 3]
            assertTrue(ground().luminance() < .05f)
            onNodeWithTag("theme").performClick()
            waitForIdle()
            assertTrue(ground().luminance() > .6f)
            onNodeWithTag("planet-mars").performClick()
            waitForIdle()
            assertTrue(ground().luminance() > .6f)
            assertEquals(listOf(true, false), seen)
        }
    }

    @Test fun reduceMotionStopsTheDriftAndTheSwitchDoesToo() {
        var reduce by mutableStateOf(false)
        atlas(640, 420, .5f, content = { LoupeScreen(reduceMotion = reduce, startDark = true, initialScene = 1) }) {
            mainClock.autoAdvance = false
            fun frame(): List<Int> { mainClock.advanceTimeBy(500); val b = onNodeWithTag("app").captureToImage().toAwtImage()
                return b.getRGB(0, 0, b.width, b.height, null, 0, b.width).toList() }
            assertNotEquals(frame(), frame(), "the scene drifts")
            onNodeWithTag("motion").performClick(); frame()
            assertEquals(frame(), frame(), "the switch stops it")
            onNodeWithTag("motion").performClick(); frame()
            assertNotEquals(frame(), frame(), "and starts it again")
            reduce = true; frame(); frame()
            assertEquals(frame(), frame(), "Reduce Motion stops it")
            onNodeWithTag("motion").assertIsNotEnabled()
        }
    }

    @Test fun distancesFollowFromTheYears() {
        // Kepler's third law against the published mean distances, in Earth's distances.
        val published = listOf(.387f, .723f, 1f, 1.524f, 5.20f, 9.57f, 19.17f, 30.18f)
        for ((planet, distance) in Planet.entries zip published) assertEquals(distance, planet.distance, distance * .01f, planet.title)
    }

    // ---- Renders and contrast -------------------------------------------------------------------------

    private class Shot(val name: String, val width: Int, val height: Int, val scene: Int, val planet: Planet, val dark: Boolean,
                       val density: Float = 1f, val font: Float = 1f)

    private val shots = buildList {
        for (dark in listOf(true, false)) {
            val t = if (dark) "dark" else "light"
            for (planet in Planet.entries) {
                add(Shot("wide-$t-${planet.name.lowercase()}", 1200, 750, 0, planet, dark))
                add(Shot("phone-$t-${planet.name.lowercase()}", 390, 844, 0, planet, dark))
            }
            for ((scene, name) in listOf(1 to "type", 2 to "lines")) {
                add(Shot("wide-$t-$name", 1200, 750, scene, Planet.Jupiter, dark))
                add(Shot("phone-$t-$name", 390, 844, scene, Planet.Jupiter, dark))
            }
            add(Shot("landscape-$t", 800, 360, 0, Planet.Jupiter, dark))
            add(Shot("window-$t", 640, 420, 0, Planet.Saturn, dark))
            add(Shot("360-$t", 360, 640, 0, Planet.Earth, dark))
            add(Shot("360-font13-$t", 360, 740, 0, Planet.Mercury, dark, font = 1.3f))
            add(Shot("360-font2-$t", 360, 740, 0, Planet.Neptune, dark, font = 2f))
            add(Shot("landscape-font2-$t", 800, 360, 2, Planet.Mars, dark, font = 2f))
            add(Shot("wide-font2-$t", 1200, 750, 0, Planet.Uranus, dark, font = 2f))
        }
    }

    /** `-Patlas.shots=<regex>` picks some; `-Patlas.shotDensity=2` draws them sharper. */
    @Test fun rendersAndTextContrast() {
        val pick = Regex(System.getProperty("atlas.shots") ?: "(wide|phone)-(dark|light)-(jupiter|uranus|type|lines)|360-font2-dark")
        val sharp = System.getProperty("atlas.shotDensity")?.toFloat()
        val report = StringBuilder("render,text,contrast\n")
        var worst = Float.MAX_VALUE to ""
        for (shot in shots.filter { pick.matches(it.name) }) atlas(shot.width, shot.height, sharp ?: shot.density, shot.font, content = {
            LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = shot.dark, initialScene = shot.scene, initialPlanet = shot.planet)
        }) {
            val image = onNodeWithTag("app").captureToImage()
            ImageIO.write(image.toAwtImage(), "png", File(out, "${shot.name}.png"))
            for ((text, contrast) in contrasts(image)) {
                report.append("${shot.name},\"$text\",$contrast\n")
                if (contrast < worst.first) worst = contrast to "${shot.name}: $text"
            }
        }
        report.append("worst,\"${worst.second}\",${worst.first}\n")
        File(out, "contrast.csv").writeText(report.toString())
        assertTrue(worst.first >= 4.5f, "Text contrast ${worst.first} at ${worst.second}")
    }

    /**
     * Every text on the screen against the pixels around its letters, the 2 % least readable of them: one bright
     * star beside a letter is no loss. The ink is the text's own colour, not a pixel, which would be antialiased.
     */
    private fun DesktopComposeUiTest.contrasts(image: ImageBitmap): List<Pair<String, Float>> {
        val pixels = image.toPixelMap()
        return onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
            val layouts = ArrayList<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.firstOrNull() ?: return@mapNotNull null
            val at = node.positionInRoot
            val w = ceil(layout.size.width.toFloat()).toInt(); val h = layout.size.height
            if (w < 1 || h < 1) return@mapNotNull null
            val mask = ImageBitmap(w, h).also { TextPainter.paint(Canvas(it), layout) }.toPixelMap()
            fun covered(x: Int, y: Int, reach: Int): Boolean {
                for (j in -reach..reach) for (i in -reach..reach) if (x + i in 0 until w && y + j in 0 until h && mask[x + i, y + j].alpha > .02f) return true
                return false
            }
            val ink = layout.layoutInput.style.color
            val ratios = ArrayList<Float>()
            for (y in 0 until h) for (x in 0 until w) {
                val px = (at.x + x).roundToInt(); val py = (at.y + y).roundToInt()
                if (px !in 0 until pixels.width || py !in 0 until pixels.height || covered(x, y, 1) || !covered(x, y, 4)) continue
                val back = pixels[px, py]
                val a = ink.compositeOver(back).luminance() + .05f; val b = back.luminance() + .05f
                ratios += maxOf(a, b) / minOf(a, b)
            }
            if (ratios.isEmpty()) null else layout.layoutInput.text.text to ratios.sorted()[ratios.size / 50]
        }
    }
}
