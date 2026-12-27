package com.wexpa.liquidglass

import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.Surface
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What keeps the first press of a switch from linking the material again on the web (#78): the clear lens's own program,
 * and the pixel of margin a frosted panel's backdrop is sampled with. Both against what they replace, on the CPU backend.
 */
class GlassLensProgramTest {
    init { startTestGraphics() }

    private fun captured(style: GlassStyle, w: Int = 57, h: Int = 38): GlassUniforms {
        var found: GlassUniforms? = null
        glassProgramProbe = { uniforms, _ -> found = uniforms }
        try {
            GlassLabScene(style, width = w + 80, height = h + 80, pillX = 40, pillY = 40, pillW = w, pillH = h).use { scene ->
                scene.render(IntArray(scene.width * scene.height) { i -> if ((i % scene.width) / 9 % 2 == 0) 0xFF203050.toInt() else 0xFFE8D8C0.toInt() })
            }
        } finally {
            glassProgramProbe = null
        }
        return assertNotNull(found)
    }

    /** What a lens can go through while it is on the screen. None of it may change its program. */
    private val moves: List<Pair<String, (GlassUniforms) -> GlassUniforms>> = listOf(
        "rest" to { it },
        "pressed" to { it.copy(touchX = it.width * 0.3f, touchY = it.height * 0.6f, touchAmount = 0.7f, pressGrade = 0.04f, pressWhite = 0.3f, tintLift = it.tintLift + 0.03f) },
        "forming" to { it.copy(formation = 1f, materialize = 0.5f, flip = 1f) },
        "half lens" to { it.copy(heldLens = 0.5f) },
        "no lens" to { it.copy(heldLens = 0f, heldMagnification = 0f) },
        "less transparency" to { it.copy(frost = 1f) },
        "more contrast" to { it.copy(contrast = 1f) },
        // A lens takes the border alone, light or dark by the side its solid would have had.
        "more contrast, light side" to { it.copy(contrast = 1f, contrastSolid = floatArrayOf(0.97f, 0.96f, 0.95f, 0f)) },
        "more contrast, dark side" to { it.copy(contrast = 1f, contrastSolid = floatArrayOf(0.03f, 0.02f, 0.04f, 0f)) },
        "measured rest map, soft detail" to { it.copy(restMap = 1f, softDetail = 1f, foldCorners = 2f) },
        "end wall" to { it.copy(poseE = floatArrayOf(0.4f, 4f, 0.7f, 0f)) },
    )

    @Test
    fun aClearLensTakesTheLensProgramWhateverAPressMoves() {
        for (style in listOf(GlassStyle.clearLens(), GlassStyle.clearLens(1.4f).copy(specular = .55f, bevel = 2.dp))) {
            val lens = captured(style)
            for ((name, move) in moves) assertEquals(GlassProgram.Lens, glassProgramFor(move(lens), canFuse = false), name)
        }
    }

    @Test
    fun everythingElseKeepsItsProgram() {
        val lens = captured(GlassStyle.clearLens())
        assertEquals(GlassProgram.Full, glassProgramFor(lens, canFuse = true), "glass that may fuse")
        val excluded: Map<String, (GlassUniforms) -> GlassUniforms> = mapOf(
            "uBodyKind" to { it.copy(bodyKind = 2f) },
            "uBody" to { it.copy(body = floatArrayOf(-20f, 20f, 30f, 30f)) },
            "uBodyY" to { it.copy(bodyY = 1f) },
            "uTintMaskX" to { it.copy(tintMaskX = floatArrayOf(1f, 0f, 16f, 1f)) },
            "uTintMaskY" to { it.copy(tintMaskY = floatArrayOf(0f, 1f, 16f, 0f)) },
            "uEndpointAlpha" to { it.copy(endpointAlpha = 1f) },
            "uShapeKind" to { it.copy(shapeKind = 1f) },
            "uFuse" to { it.copy(fuse = floatArrayOf(200f, 32f, 32f, 32f)) },
            "uFuseShape" to { it.copy(fuseWidth = 12f) },
            "uProfile" to { it.copy(profile = 2f) },
            "uWideStrip" to { it.copy(wideStrip = 96f) },
            "uWideKernel" to { it.copy(wideKernel = 20f) },
            "uBlur" to { it.copy(blurRadius = 1f) },
            "uAberration" to { it.copy(aberration = 0.07f) },
        )
        assertEquals(GLASS_LENS_CONSTANT_NAMES, excluded.keys, "every constant needs its excluded state here")
        for ((name, state) in excluded) assertEquals(GlassProgram.Full, glassProgramFor(state(lens), canFuse = false), "$name must fall back")
    }

    @Test
    fun theLensProgramIsTheFullSourceWithOnlyThoseDeclarationsChanged() {
        val full = GLASS_SHADER_SOURCE.lines()
        val lens = GLASS_LENS_SHADER_SOURCE.lines()
        assertEquals(full.size, lens.size)
        val changed = full.indices.filter { full[it] != lens[it] }
        val declared = Regex("""uniform\s+\w+\s+(\w+)\s*;""")
        assertEquals(GLASS_LENS_CONSTANT_NAMES, changed.map { assertNotNull(declared.find(full[it])).groupValues[1] }.toSet())
        for (i in changed) assertTrue(lens[i].trimStart().startsWith("const "), lens[i])
        assertEquals(1, lens.count { it.startsWith("const float uProfile = 3.0;") })
    }

    @Test
    fun theLensProgramDrawsTheFullProgramsPixels() {
        var cases = 0
        for (style in listOf(GlassStyle.clearLens(), GlassStyle.clearLens(1.4f).copy(specular = .55f, bevel = 2.dp)))
            for ((sizeW, sizeH) in listOf(37 to 24, 46 to 30, 57 to 38, 58 to 39, 60 to 40, 200 to 200)) {
                val lens = captured(style, sizeW, sizeH)
                for ((move, change) in moves) for (scale in listOf(1f, 0.5f)) {
                    val case = "$sizeW x $sizeH, $move, scale $scale"
                    val uniforms = change(lens).scaledBy(scale)
                    val w = ceil(uniforms.width + uniforms.pad * 2f).toInt()
                    val h = ceil(uniforms.height + uniforms.pad * 2f).toInt()
                    val a = draw(assertNotNull(glassMaterialFilter(uniforms, bodiless = false)), w, h, h)
                    val b = draw(assertNotNull(glassMaterialFilter(uniforms, bodiless = true, lens = true)), w, h, h)
                    assertTrue(a.any { it.toInt() != 0 }, "$case: nothing was drawn")
                    assertContentEquals(a, b, case)
                    cases++
                }
            }
        println("GlassLensProgramTest: $cases lens cases, equal bytes")
    }

    /**
     * The margin asks Skia for one more pixel of blur; a whole panel may not change by it. The part of a panel that a lens's
     * small layer holds is compared on the GPU instead (review/atlas/web-switch-first-press-2026-12-25).
     */
    @Test
    fun theMarginOfAFrostedPanelKeepsItsPixels() {
        RuntimeEffect.makeForShader(glassShaderWithWideInput(GLASS_BODILESS_SHADER_SOURCE)).use { effect ->
            for (dark in listOf(false, true)) {
                val captured = captured(GlassStyle.inApp(dark, 50f).copy(backdropSigma = 7.7.dp), 300, 98)
                val w = ceil(captured.width + captured.pad * 2f).toInt()
                val h = ceil(captured.height + captured.pad * 2f).toInt()
                val uniforms = captured.copy(wideStrip = h.toFloat(), wideScale = 0.25f, backdrop = floatArrayOf(0f, 0f, w.toFloat(), h.toFloat()))
                val rows = h + ceil(h * 0.25f).toInt()
                fun filter(margin: Boolean) = ImageFilter.makeBlur(uniforms.backdropSigma, uniforms.backdropSigma, FilterTileMode.CLAMP).use { blur ->
                    val builder = glassShaderBuilder(effect, uniforms, wideInput = true, GLASS_BODY_CONSTANTS.mapTo(HashSet()) { it.name })
                    glassWideInputFilter(builder, uniforms.wideStrip, uniforms.wideScale, blur, blurred = margin)
                }
                val a = draw(filter(false), w, h, rows)
                val b = draw(filter(true), w, h, rows)
                assertTrue(a.any { it.toInt() != 0 }, "nothing was drawn, dark $dark")
                assertContentEquals(a, b, "whole panel, dark $dark")
            }
        }
    }

    private fun draw(filter: ImageFilter, w: Int, h: Int, rows: Int): ByteArray {
        val bytes = ByteArray(w * rows * 4)
        for (y in 0 until rows) for (x in 0 until w) {
            val i = (y * w + x) * 4
            bytes[i] = (if ((x / 3 + y / 7) % 2 == 0) 230 else 25).toByte()
            bytes[i + 1] = ((x * 5 + y * 3) and 0xFF).toByte()
            bytes[i + 2] = (if ((x / 16 + y / 16) % 2 == 0) 200 else 60).toByte()
            bytes[i + 3] = -1
        }
        val info = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
        val surface = Surface.makeRasterN32Premul(w, h)
        surface.canvas.clear(0)
        // A layer, as Compose draws a node with a render effect.
        surface.canvas.saveLayer(null, Paint().apply { imageFilter = filter })
        surface.canvas.drawImage(Image.makeRaster(info.withWidthHeight(w, rows), bytes, w * 4), 0f, 0f)
        surface.canvas.restore()
        val out = Bitmap()
        out.allocPixels(info)
        check(surface.readPixels(out, 0, 0)) { "readPixels failed" }
        return out.readPixels()!!
    }
}
