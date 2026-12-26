package com.wexpa.liquidglass.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.sample.desktop.measureTexts
import org.jetbrains.skia.Image
import java.io.File
import javax.imageio.ImageIO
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
            // By hand: every frame costs seconds on the CPU raster, and a drifting scene is never idle. The tests of
            // behaviour also draw at a quarter of a pixel per dp, which leaves the layout as it is.
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(density, font)) {
                    Box(Modifier.size(width.dp, height.dp).testTag("app")) { Atlas(content) }
                }
            }
            settle()
            check()
        }

    /** Enough for a change to be composed, laid out, recorded and drawn: with Reduce Motion nothing has to be waited out. */
    private fun DesktopComposeUiTest.settle() = repeat(4) { mainClock.advanceTimeByFrame() }
    private fun DesktopComposeUiTest.name() = onNodeWithTag("planet-name").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }
    private fun DesktopComposeUiTest.lens(): Rect = onNodeWithTag("atlas-lens").fetchSemanticsNode().boundsInRoot

    @Test fun everyPlanetCanBeChosenByNameByStepAndByKey() = atlas(1000, 640, .25f, content = {
        LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true)
    }) {
        assertEquals("Jupiter", name())
        for (planet in Planet.entries) {
            onNodeWithTag("planet-${planet.name.lowercase()}").performClick()
            settle()
            assertEquals(planet.title, name())
        }
        onNodeWithTag("planet-next").assertIsNotEnabled()
        onNodeWithTag("planet-previous").performClick()
        settle()
        assertEquals("Uranus", name())
        onNodeWithTag("planet-uranus").performKeyInput { pressKey(Key.DirectionLeft); pressKey(Key.DirectionLeft); pressKey(Key.DirectionRight) }
        settle()
        assertEquals("Saturn", name())
    }

    @Test fun onlyTheKeyboardShowsARingRoundAControl() = atlas(390, 700, .5f, content = {
        LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true)
    }) {
        // Twice, so that everything but the ring is as it was.
        fun toggled(): List<Int> {
            repeat(2) { onNodeWithTag("lens-toggle").performClick(); settle() }
            return button()
        }
        settle()
        val untouched = button()
        assertEquals(untouched, toggled(), "a click leaves no ring")
        onNodeWithTag("lens-toggle").performKeyInput { pressKey(Key.ShiftLeft) }
        settle()
        assertNotEquals(untouched, button(), "a key shows it")
        assertEquals(untouched, toggled(), "and a click takes it away")
    }

    private fun DesktopComposeUiTest.button(): List<Int> = onNodeWithTag("lens-toggle").fetchSemanticsNode().boundsInRoot.let { b ->
        onNodeWithTag("app").captureToImage().toAwtImage().let { it.getRGB(b.left.toInt(), b.top.toInt(), b.width.toInt(), b.height.toInt(), null, 0, b.width.toInt()).toList() }
    }

    @Test fun aSwipeTurnsThePageAndAShortOneDoesNot() = atlas(390, 844, .25f, content = {
        LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true)
    }) {
        fun swipe(from: Float, to: Float) = onNodeWithTag("atlas-canvas").performTouchInput {
            swipe(Offset(width * from, height * .40f), Offset(width * to, height * .40f), 300)
        }
        onNodeWithTag("lens-toggle").performClick()
        swipe(.9f, .1f); settle()
        assertEquals("Saturn", name())
        swipe(.1f, .9f); settle()
        assertEquals("Jupiter", name())
        onNodeWithTag("atlas-canvas").performTouchInput {
            down(Offset(width * .5f, height * .4f)); moveBy(Offset(-width * .1f, 0f), 200); advanceEventTime(400); moveBy(Offset(width * .02f, 0f)); up()
        }
        settle()
        assertEquals("Jupiter", name())
        // The dots: the first is Mercury, and sliding along them reaches the last.
        onNodeWithTag("planet-index").performTouchInput { down(Offset(4f, height / 2f)) }
        settle(); assertEquals("Mercury", name())
        onNodeWithTag("planet-index").performTouchInput { moveTo(Offset(width - 4f, height / 2f)); up() }
        settle(); assertEquals("Neptune", name())
    }

    @Test fun theMagnifierStopsAtEveryEdgeAndComesBackToItsPlace() = atlas(1000, 640, .25f, content = {
        LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true)
    }) {
        val home = lens()
        val page = onNodeWithTag("atlas-canvas").fetchSemanticsNode().boundsInRoot
        val margin = 12 * .25f
        fun drag(by: Offset): Rect {
            onNodeWithTag("atlas-lens").performTouchInput { down(center); moveBy(by); moveBy(by); up() }
            settle()
            return lens()
        }
        assertEquals(page.right - margin, drag(Offset(2000f, 0f)).right, 1f)
        assertEquals(page.top + margin, drag(Offset(0f, -2000f)).top, 1f)
        // On the planet's name, from where it has to come away again: the text is under the magnifier.
        assertEquals(page.left + margin, drag(Offset(-2000f, 0f)).left, 1f)
        assertEquals(page.bottom - margin, drag(Offset(0f, 2000f)).bottom, 1f)
        onNodeWithTag("lens-toggle").performClick()
        settle()
        onNodeWithTag("atlas-lens").assertDoesNotExist()
        onNodeWithTag("lens-toggle").performClick()
        settle()
        assertEquals(home, lens())
    }

    @Test fun theThemeFollowsItsSwitchAndNotThePlanet() {
        val seen = ArrayList<Boolean>()
        atlas(1000, 640, .25f, content = {
            LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true, onDarkChange = { seen += it })
        }) {
            fun ground() = onNodeWithTag("app").captureToImage().toPixelMap()[3, 3]
            assertTrue(ground().luminance() < .05f)
            onNodeWithTag("theme").performClick()
            settle()
            assertTrue(ground().luminance() > .6f)
            onNodeWithTag("planet-mars").performClick()
            settle()
            assertTrue(ground().luminance() > .6f)
            assertEquals(listOf(true, false), seen)
        }
    }

    @Test fun reduceMotionStopsTheDriftAndTheSwitchDoesToo() {
        var reduce by mutableStateOf(false)
        atlas(640, 420, .25f, content = { LoupeScreen(reduceMotion = reduce, startDark = true, initialScene = 1) }) {
            // The Type page, whose large letters move a seventh of a pixel in four frames.
            fun frame(): List<Int> {
                settle()
                return onNodeWithTag("app").captureToImage().toAwtImage().let { it.getRGB(0, 0, it.width, it.height, null, 0, it.width).toList() }
            }
            // The drift starts from a coroutine on the real main thread, which a slow machine gets to later than the test clock.
            fun moves(): Boolean {
                val from = frame()
                return (1..40).any { Thread.sleep(25); frame() != from }
            }
            assertTrue(moves(), "the scene drifts")
            onNodeWithTag("motion").performClick(); settle()
            assertEquals(frame(), frame(), "the switch stops it")
            onNodeWithTag("motion").performClick(); settle()
            assertTrue(moves(), "and starts it again")
            reduce = true; settle()
            assertEquals(frame(), frame(), "Reduce Motion stops it")
            onNodeWithTag("motion").assertIsNotEnabled()
        }
    }

    @Test fun nothingOfThePictureLiesOnThePlanetsNames() {
        for (width in 720..2560 step 40) for (height in 600..1440 step 40) {
            val layout = AtlasLayout(width.dp, height.dp, 1f, PaddingValues())
            if (layout.shape != AtlasShape.Wide) continue
            for (planet in Planet.entries) {
                val (centre, radius) = layout.planet(planet)
                val reach = if (planet == Planet.Saturn) 2.1f else 1f
                assertTrue(centre.x - radius * reach >= layout.textEnd - .5.dp, "${planet.title} at $width x $height")
            }
        }
        // A tall tablet has no room beside the names, so there they stand above the planet.
        assertEquals(AtlasShape.Tall, AtlasLayout(800.dp, 1280.dp, 1f, PaddingValues()).shape)
    }

    @Test fun distancesFollowFromTheYears() {
        // Kepler's third law against the published mean distances, in Earth's distances.
        val published = listOf(.387f, .723f, 1f, 1.524f, 5.20f, 9.57f, 19.17f, 30.18f)
        for ((planet, distance) in Planet.entries zip published) assertEquals(distance, planet.distance, distance * .01f, planet.title)
    }

    /** The three renders that read worst over all planets, sizes and scenes of `:desktop:atlasStills`, which measures the rest. */
    @Test fun textReadsOnThePageAndOnTheGlass() {
        class Shot(val name: String, val width: Int, val height: Int, val scene: Int, val planet: Planet, val dark: Boolean)
        for (shot in listOf(Shot("light-uranus", 1000, 640, 0, Planet.Uranus, false), Shot("dark-jupiter", 390, 844, 0, Planet.Jupiter, true),
            Shot("light-lines", 390, 844, 2, Planet.Jupiter, false))) atlas(shot.width, shot.height, 1f, content = {
            LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = shot.dark, initialScene = shot.scene, initialPlanet = shot.planet)
        }) {
            val image = onNodeWithTag("app").captureToImage()
            ImageIO.write(image.toAwtImage(), "png", File(out, "${shot.name}.png"))
            val texts = measureTexts(onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                .fetchSemanticsNodes(), image.toPixelMap())
            assertTrue(texts.size >= 7, "only ${texts.map { it.text }}")
            for (text in texts) {
                assertTrue(text.contrast >= 4.5f, "${shot.name}: '${text.text}' has contrast ${text.contrast}")
                assertFalse(text.cut, "${shot.name}: '${text.text}' is cut off")
            }
        }
    }

    @Test fun theCardStaysReadableOverABrightPlanetAndTheMagnifier() = atlas(390, 700, 1f, content = {
        LoupeScreen(reduceMotion = true, animateBackdrop = false, startDark = true, initialPlanet = Planet.Uranus)
    }) {
        // Away and back first: glass that came back on top of the card would cut a hole in it.
        onNodeWithTag("lens-toggle").performClick(); settle()
        onNodeWithTag("lens-toggle").performClick(); settle()
        val from = onNodeWithTag("glass-note").fetchSemanticsNode().boundsInRoot
        val by = Offset(0f, lens().center.y - from.center.y)
        onNodeWithTag("glass-note").performTouchInput { down(center); moveBy(by / 2f); moveBy(by / 2f); up() }
        settle()
        val card = onNodeWithTag("glass-note").fetchSemanticsNode().boundsInRoot
        assertTrue(from.top - card.top > 60f && lens().contains(card.center), "the card is over the magnifier: $card, ${lens()}")
        val image = onNodeWithTag("app").captureToImage()
        ImageIO.write(image.toAwtImage(), "png", File(out, "card-over-lens.png"))
        val texts = measureTexts(onAllNodes(hasAnyAncestor(hasTestTag("glass-note")) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).fetchSemanticsNodes(), image.toPixelMap())
        assertEquals(3, texts.size)
        for (text in texts) assertTrue(text.contrast >= 4.5f, "'${text.text}' has contrast ${text.contrast}")
    }
}
