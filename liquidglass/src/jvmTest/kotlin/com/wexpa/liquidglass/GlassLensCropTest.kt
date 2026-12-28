package com.wexpa.liquidglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** [GlassLensCrop]: the lens's two native-resolution passes draw their own part of the padded frame and the same picture. */
@OptIn(ExperimentalTestApi::class, LiquidGlassDiagnosticApi::class)
class GlassLensCropTest {
    init { startTestGraphics() }

    private val out = File("build/reports/atlas/lens-crop").apply { mkdirs() }
    private val scale = 2f

    /** Fine stripes both ways: a page or ink that is cut off, or moved by a pixel, shows anywhere. */
    private fun Modifier.ruled(ground: Color, line: Color, period: Float) = drawBehind {
        drawRect(ground)
        var x = 0f
        while (x < size.width) { drawRect(line, Offset(x, 0f), Size(2f, size.height)); x += period }
        var y = 0f
        while (y < size.height) { drawRect(line, Offset(0f, y), Size(size.width, 1f)); y += period * 1.7f }
    }

    /** The bar with its search button: held, dragged, past its end, pulled off its place, thrown and at rest again. */
    private fun film(style: GlassTabBarStyle, dark: Boolean, linked: Boolean, wholeFrame: Boolean): List<Pair<String, BufferedImage>> {
        val pictures = mutableListOf<Pair<String, BufferedImage>>()
        val drawn = DrawnFrames()
        LiquidGlassDiagnostics.wholeLensFrame = wholeFrame
        try {
            runComposeUiTest(testTimeout = 20.minutes) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(scale, 1f)) {
                        val ground = if (dark) Color(0xFF101014) else Color(0xFFF4F2F8)
                        val state = rememberLiquidGlassState(ground, renderScale = .5f)
                        val barStyle = style.copy(height = 62.dp)
                        val link = rememberGlassAccessoryLink()
                        Box(drawn.modifier) {
                            Box(Modifier.size(400.dp, 200.dp).testTag("scene")) {
                                Box(Modifier.fillMaxSize().liquidGlassSource(state)
                                    .ruled(ground, if (dark) Color(0xFF7088C0) else Color(0xFFC05070), 23f))
                                GlassTabBar(state, 4, 0, {}, Modifier.offset(16.dp, 80.dp).width(290.dp), style = barStyle,
                                    trailingAccessory = if (linked) GlassTabBarAccessory(62.dp, gap = 8.dp, yieldsToLens = true,
                                        lensFusion = 12.dp, link = link) else GlassTabBarAccessory(62.dp, gap = 8.dp)) { _, selected ->
                                    Box(Modifier.size(52.dp, 50.dp).ruled(Color.Transparent,
                                        if (selected) Color(0xFF0A84FF) else if (dark) Color.White else Color.Black, 9f))
                                }
                                Box(Modifier.offset(314.dp, 80.dp).size(62.dp).liquidGlass(state, CircleShape, barStyle.bar, link = if (linked) link else null))
                            }
                        }
                    }
                }
                waitForIdle()
                mainClock.autoAdvance = false
                fun shot(name: String) {
                    drawn.on = true
                    pictures += name to onNodeWithTag("scene").captureToImage().toAwtImage().checkedDrawn()
                    drawn.on = false
                }
                val bar = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
                shot("rest")
                bar.performTouchInput { down(Offset(72f, 62f)) }
                mainClock.advanceTimeBy(96); shot("forming")
                mainClock.advanceTimeBy(800); shot("held")
                fun drag(dx: Float, dy: Float, steps: Int) = repeat(steps) {
                    bar.performTouchInput { moveBy(Offset(dx / steps, dy / steps), 0L) }
                    mainClock.advanceTimeBy(16)
                }
                drag(260f, 0f, 8); shot("dragged")
                drag(260f, 0f, 6); shot("past-the-end")
                mainClock.advanceTimeBy(400); shot("joined")
                drag(-180f, -150f, 8); shot("pulled-up")
                drag(-200f, 260f, 5); shot("pulled-down")
                bar.performTouchInput { up() }
                mainClock.advanceTimeBy(48); shot("let-go")
                mainClock.advanceTimeBy(160); shot("landing")
                mainClock.advanceTimeBy(3000); shot("rest-again")
            }
        } finally {
            LiquidGlassDiagnostics.wholeLensFrame = false
        }
        return pictures
    }

    private fun samePictures(of: String, style: GlassTabBarStyle, dark: Boolean, linked: Boolean) {
        val whole = film(style, dark, linked, wholeFrame = true)
        val cropped = film(style, dark, linked, wholeFrame = false)
        var moved = 0
        val wrong = mutableListOf<String>()
        for ((a, b) in whole zip cropped) {
            val name = "$of-${a.first}"
            var worst = 0
            var off = 0
            var where = ""
            val rows = sortedMapOf<Int, Int>()
            for (y in 0 until a.second.height) for (x in 0 until a.second.width) {
                val p = a.second.getRGB(x, y)
                val q = b.second.getRGB(x, y)
                val difference = maxOf(abs((p shr 16 and 255) - (q shr 16 and 255)), abs((p shr 8 and 255) - (q shr 8 and 255)), abs((p and 255) - (q and 255)))
                if (difference > 1) { off++; rows[y] = (rows[y] ?: 0) + 1 }
                if (difference > worst) { worst = difference; where = "$x, $y" }
                if (p != whole[0].second.getRGB(x, y)) moved++
            }
            println("LENS_CROP $name worst=$worst at $where, off by more than 1: $off")
            ImageIO.write(b.second, "png", File(out, "$name.png"))
            if (worst > 1) ImageIO.write(a.second, "png", File(out, "$name-whole.png"))
            if (worst > 1) wrong += "$name differs by $worst at $where ($off px, by row $rows)"
        }
        assertTrue(wrong.isEmpty(), "the cropped lens is another picture: $wrong")
        assertTrue(moved > 20_000, "the lens never showed: $moved px differ from rest")
    }

    /** A bar whose held lens joins its search button, and one whose lens has nothing to join. */
    @Test fun aLensJoinedToItsButtonIsTheSamePicture() = samePictures("dark-linked", GlassTabBarStyle.Calm(true), dark = true, linked = true)

    @Test fun aLensByItselfIsTheSamePicture() = samePictures("light", GlassTabBarStyle.Calm(false), dark = false, linked = false)

    /** Without the packed ink strip, the only way Android draws the lens. */
    @Test fun anUnpackedLensIsTheSamePicture() = samePictures("unpacked", GlassTabBarStyle.V3(dark = true), dark = true, linked = false)

    @Test fun anUnpackedJoinedLensIsTheSamePicture() = samePictures("unpacked-linked", GlassTabBarStyle.V3(dark = true), dark = true, linked = true)

    /** The measured case: a phone's lens of 190 x 130 px in a frame of 644 x 471. */
    @Test fun theCropIsAFractionOfTheFrame() {
        val pad = 170f
        val panel = Size(304f, 131f)
        val frame = IntSize((panel.width + 2 * pad).toInt(), (panel.height + 2 * pad).toInt())
        val uniforms = GlassUniforms(
            width = panel.width, height = panel.height, pad = pad, scale = 0f, flip = 0f,
            radii = FloatArray(4) { 65f }, refractBand = 26f, refractDepth = 0f, aberration = 0f,
            ior = 1.5f, bevelPower = 2f, cornerPower = 2f, shapeKind = 0f,
            fieldRange = 1f, fieldScale = 1f, field = null,
            mirror = 0f, fresnel = 0f, highlightChroma = 0f, legibility = 0f, bevel = 0f,
            backdrop = floatArrayOf(0f, 0f, 644f, 471f), background = Color.Black,
            touchX = 0f, touchY = 0f, touchAmount = 0f, materialize = 1f, frost = 0f, contrast = 0f,
            lightX = 0f, lightY = -1f, specular = 0f, specularPower = 4f, tint = Color.Transparent,
            innerShadow = 0f, adaptivity = 0f, blurRadius = 0f, backdropBlur = 0f,
            counterLight = 0f, edgeLight = 0f, bevelPeak = 0f, edgeShadow = 0f, rimSoft = 0f, tintAbsorb = 0f,
        )
        val pose = GlassPoseRender(IDENTITY_POSE_A, IDENTITY_POSE_A, floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(30f, 65f, 1f, 26f))
        val crop = GlassLensCrop().apply { fit(panel, pad, frame, uniforms, pose) }
        println("LENS_CROP frame=$frame aperture=${crop.size} ink=${crop.inkSize}")
        fun area(size: IntSize) = size.width * size.height
        assertTrue(area(crop.size) * 6 < area(frame), "the aperture's layer is ${crop.size} of $frame")
        assertTrue(area(crop.inkSize) * 3 < area(frame), "the ink's layer is ${crop.inkSize} of $frame")
        // The whole lens is inside.
        assertTrue(crop.size.width >= 190 && crop.size.height >= 130)
        // A far pull enlarges it at once; it is small again half a second after.
        val small = crop.size
        val pulled = GlassPoseRender(IDENTITY_POSE_A, IDENTITY_POSE_A, floatArrayOf(120f, 90f, 0f, 0f), pose.d)
        crop.fit(panel, pad, frame, uniforms, pulled)
        assertTrue(crop.size.width >= 2 * (120 + 95) && crop.size.height >= 2 * (90 + 65), "cut off: ${crop.size}")
        crop.fit(panel, pad, frame, uniforms, pose)
        assertTrue(crop.size.width > small.width, "resized within a gesture")
        repeat(31) { crop.fit(panel, pad, frame, uniforms, pose) }
        assertTrue(crop.size == small, "still ${crop.size} after the pull, $small before it")
        // The search button 400 px away, linked to the held lens and drawing itself, takes no room; 10 px away it takes the neck's.
        val linked = uniforms.copy(fuse = floatArrayOf(400f, 0f, 62f, 62f), fuseRadius = 62f, fuseWidth = 24f, fuseAnchored = 1f)
        val apart = GlassLensCrop().apply { fit(panel, pad, frame, linked, pose) }
        assertTrue(apart.size == small, "a far neighbour widens the lens's layer from $small to ${apart.size}")
        val near = linked.copy(fuse = floatArrayOf(95f + 62f + 10f, 0f, 62f, 62f))
        val joined = GlassLensCrop().apply { fit(panel, pad, frame, near, pose) }
        assertTrue(joined.size.width >= 190 + 2 * 30, "no room for the neck: ${joined.size}")
        assertTrue(area(joined.size) * 3 < area(frame), "a near neighbour widens the lens's layer to ${joined.size} of $frame")
        // Glass without a pose body keeps the whole frame.
        crop.fit(panel, pad, frame, uniforms, null)
        assertTrue(crop.size == frame && crop.inkSize == frame && crop.x == 0 && crop.inkY == 0)
    }

    /** A lens of 190 x 130 px whose shadow is blurred by 9 dp, dragged along a bar's frame of 1100 x 470 px at half resolution. */
    @Test fun theShadowsLayerFollowsTheLens() {
        val frame = IntSize(550, 235)
        val crop = GlassShadowCrop()
        fun lens(x: Float, y: Float = 170f, w: Float = 190f, h: Float = 130f) = Rect(x, y, x + w, y + h)
        var size: IntSize? = null
        for (step in 0..60) {
            val caster = lens(130f + step * 10.3f)
            crop.fit(frame, caster, .5f, 0f, 18f, isLens = true)
            val was = size ?: crop.size.also { size = it }
            assertTrue(crop.size == was, "the layer is resized from $was to ${crop.size} at step $step")
            // All of the shadow is inside: three sigma round the lens, or up to the frame's edge.
            assertTrue(crop.x <= maxOf(0f, caster.left * .5f - 27f) && crop.y <= maxOf(0f, caster.top * .5f - 27f), "cut off at step $step")
            assertTrue(crop.x + crop.size.width >= minOf(550f, caster.right * .5f + 27f), "cut off on the right at step $step")
            assertTrue(crop.y + crop.size.height >= minOf(235f, caster.bottom * .5f + 27f), "cut off below at step $step")
            assertTrue(crop.x >= 0 && crop.y >= 0 && crop.x + crop.size.width <= 550 && crop.y + crop.size.height <= 235, "outside the frame at step $step")
        }
        println("SHADOW_CROP frame=$frame shadow=${crop.size}")
        assertTrue(crop.size.width * crop.size.height * 4 < 550 * 235, "the shadow's layer is ${crop.size} of $frame")
        // A lens as large as the frame takes the frame and no more.
        crop.fit(frame, lens(0f, 0f, 1100f, 470f), .5f, 0f, 18f, isLens = true)
        assertTrue(crop.size == frame && crop.x == 0 && crop.y == 0)
        // Glass that is no lens keeps the whole frame.
        crop.fit(frame, lens(300f), .5f, 0f, 18f, isLens = false)
        assertTrue(crop.size == frame && crop.x == 0 && crop.y == 0)
    }
}
