package com.wexpa.liquidglass

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The bodiless program of desktop and web (#78) against the full one: which panels take it, and that both draw
 * equal bytes through the production filters, on this machine's CPU backend.
 */
class GlassBodilessProgramTest {
    init { startTestGraphics() }

    /** The uniforms the production modifier builds for [style] at rest. */
    private fun captured(style: GlassStyle): GlassUniforms {
        var found: GlassUniforms? = null
        glassProgramProbe = { uniforms, _ -> found = uniforms }
        try {
            GlassLabScene(style, width = 260, height = 160, pillX = 50, pillY = 50, pillW = 160, pillH = 60).use { scene ->
                scene.render(IntArray(scene.width * scene.height) { i -> if ((i % scene.width) / 30 % 2 == 0) 0xFF203050.toInt() else 0xFFE8D8C0.toInt() })
            }
        } finally {
            glassProgramProbe = null
        }
        return assertNotNull(found)
    }

    /** Paths of the shader that a style, a size or a setting opens. Each has to show in the picture, or its case proves nothing. */
    private val shaderPaths: List<Pair<String, (GlassUniforms) -> GlassUniforms>> get() = listOf(
        "more contrast, light solid" to { it.copy(contrast = 1f, contrastSolid = floatArrayOf(0.97f, 0.96f, 0.95f, 0.88f)) },
        "more contrast, dark solid" to { it.copy(contrast = 1f, contrastSolid = floatArrayOf(0.03f, 0.02f, 0.04f, 0.88f)) },
        "some contrast, light solid" to { it.copy(contrast = 0.5f, contrastSolid = floatArrayOf(0.97f, 0.96f, 0.95f, 0.66f)) },
        "measured rest map, soft to the rim" to { it.softRim(detailCross = 0f) },
        "measured rest map, soft to the rim, cross kernel" to { it.softRim(detailCross = 1f) },
        "legacy rest map, lensed caps" to { it.copy(restMap = 0f, foldCorners = 2f) },
    )

    private fun GlassUniforms.softRim(detailCross: Float) =
        copy(restMap = 1f, softDetail = 1f, detailCross = detailCross, blurRadius = maxOf(blurRadius, 4f), fineShare = maxOf(fineShare, 0.3f), foldCorners = 2f)

    /** What a panel without a body can go through while it is on the screen. None of it may change its program. */
    private val moves: List<Pair<String, (GlassUniforms) -> GlassUniforms>> = listOf<Pair<String, (GlassUniforms) -> GlassUniforms>>(
        "rest" to { it },
        "pressed" to { it.copy(touchX = it.width * 0.3f, touchY = it.height * 0.6f, touchAmount = 0.7f, pressGrade = 0.04f, pressWhite = 0.3f, tintLift = it.tintLift + 0.03f) },
        "forming" to { it.copy(formation = 1f, materialize = 0.5f, flip = 1f) },
        "fused" to { it.copy(fuse = floatArrayOf(it.width / 2f + 34f, 0f, 30f, 30f), fuseRadius = 30f, fuseWidth = 12f) },
        "linked" to { it.copy(fuse = floatArrayOf(it.width / 2f + 34f, 0f, 30f, 30f), fuseRadius = 30f, fuseWidth = -12f) },
        "held" to { it.copy(profile = 2f, heldLens = 1f, bandBottom = GlassHeldBandBottom, rimMirror = 1f) },
        "half held" to { it.copy(profile = 2f, heldLens = 0.5f) },
        "less transparency" to { it.copy(frost = 1f) },
        "more contrast" to { it.copy(contrast = 1f) },
        "sampled shape" to { it.copy(shapeKind = 1f) },
    ) + shaderPaths

    @Test
    fun onlyASelectorsBodyTakesTheFullProgram() {
        val panel = captured(GlassStyle.inApp(false, 50f))
        for ((name, move) in moves) assertTrue(glassIsBodiless(move(panel)), "$name must not change the program")
        val body: Map<String, (GlassUniforms) -> GlassUniforms> = mapOf(
            "uBodyKind" to { it.copy(bodyKind = 2f) },
            "uBody" to { it.copy(body = floatArrayOf(-20f, 20f, 30f, 30f)) },
            "uBodyY" to { it.copy(bodyY = 1f) },
            "uEndpointAlpha" to { it.copy(endpointAlpha = 1f) },
            "uTintMaskX" to { it.copy(tintMaskX = floatArrayOf(1f, 0f, 16f, 1f)) },
            "uTintMaskY" to { it.copy(tintMaskY = floatArrayOf(0f, 1f, 16f, 0f)) },
        )
        assertEquals(GLASS_BODY_CONSTANTS.map { it.name }.toSet(), body.keys, "every constant needs its state here")
        for ((name, state) in body) assertFalse(glassIsBodiless(state(panel)), "$name set needs the full program")
        assertFalse(glassIsBodiless(panel.copy(bodyY = -0f)), "negative zero is not the constant")
    }

    @Test
    fun theBodilessProgramIsTheFullSourceWithOnlyTheBodyDeclarationsChanged() {
        val full = GLASS_SHADER_SOURCE.lines()
        val bodiless = GLASS_BODILESS_SHADER_SOURCE.lines()
        assertEquals(full.size, bodiless.size)
        val changed = full.indices.filter { full[it] != bodiless[it] }
        val declared = Regex("""uniform\s+\w+\s+(\w+)\s*;""")
        assertEquals(GLASS_BODY_CONSTANTS.map { it.name }.toSet(), changed.map { assertNotNull(declared.find(full[it])).groupValues[1] }.toSet())
        for (i in changed) assertTrue(bodiless[i].trimStart().startsWith("const "), bodiless[i])
    }

    @Test
    fun theBodilessProgramDrawsTheFullProgramsPixels() {
        var cases = 0
        val shown = HashSet<String>()
        val styles = listOf(
            "Regular" to GlassStyle.Regular,
            "in-app light" to GlassStyle.inApp(false, 50f), "in-app dark" to GlassStyle.inApp(true, 50f),
            "menu dark" to GlassStyle.menu(true), "sheet light" to GlassStyle.sheet(false),
        )
        for ((label, style) in styles) {
            val panel = captured(style)
            val atRest = HashMap<String, ByteArray>()
            for ((move, change) in moves) for (wide in listOf(true, false)) for (scale in listOf(1f, 0.5f)) {
                val case = "$label, $move, wide input $wide, scale $scale"
                val scaled = change(panel).scaledBy(scale)
                val w = ceil(scaled.width + scaled.pad * 2f).toInt()
                val h = ceil(scaled.height + scaled.pad * 2f).toInt()
                val uniforms = scaled.copy(
                    wideStrip = if (wide) h.toFloat() else 0f, wideScale = 0.25f,
                    backdrop = floatArrayOf(0f, 0f, w.toFloat(), h.toFloat()),
                )
                val a = draw(assertNotNull(glassMaterialFilter(uniforms, bodiless = false)), w, h)
                val b = draw(assertNotNull(glassMaterialFilter(uniforms, bodiless = true)), w, h)
                assertTrue(a.any { it.toInt() != 0 }, "$case: nothing was drawn")
                assertContentEquals(a, b, case)
                val rest = atRest.getOrPut("$wide $scale") { a } // "rest" is the first move
                if (!a.contentEquals(rest)) shown += move
                cases++
            }
        }
        for ((path, _) in shaderPaths) assertTrue(path in shown, "$path never changed the picture")
        println("GlassBodilessProgramTest: $cases cases, equal bytes")
    }

    /** The resting program is Android's (#100), but its text is this shader's too, so its pixels are held here as well. */
    @Test
    fun theRestingProgramDrawsTheFullProgramsPixels() {
        var cases = 0
        val resting = moves.filter { (move, _) -> move in setOf("rest", "pressed", "forming") || "rest map" in move }
        RuntimeEffect.makeForShader(GLASS_SHADER_SOURCE).use { full -> RuntimeEffect.makeForShader(GLASS_RESTING_SHADER_SOURCE).use { small ->
            for (style in listOf(GlassStyle.Regular, GlassStyle.inApp(false, 50f), GlassStyle.inApp(true, 50f), GlassStyle.menu(true))) {
                val panel = captured(style)
                val w = ceil(panel.width + panel.pad * 2f).toInt()
                val h = ceil(panel.height + panel.pad * 2f).toInt()
                for ((move, change) in resting) {
                    val uniforms = change(panel).copy(wideStrip = h.toFloat(), wideScale = 0.25f, backdrop = floatArrayOf(0f, 0f, w.toFloat(), h.toFloat()))
                    assertEquals(GlassProgram.Resting, glassProgramFor(uniforms, canFuse = false), move)
                    val a = drawShader(glassShaderBuilder(full, uniforms, wideInput = false), w, h)
                    val b = drawShader(glassShaderBuilder(small, uniforms, wideInput = false, GLASS_RESTING_CONSTANT_NAMES), w, h)
                    assertTrue(a.any { it.toInt() != 0 }, "$move: nothing was drawn")
                    assertContentEquals(a, b, move)
                    cases++
                }
            }
        } }
        println("GlassBodilessProgramTest: $cases resting cases, equal bytes")
    }

    private fun drawShader(builder: RuntimeShaderBuilder, w: Int, h: Int): ByteArray {
        builder.child("content", page(w, h).makeShader())
        val surface = Surface.makeRasterN32Premul(w, h)
        surface.canvas.clear(0)
        surface.canvas.drawRect(Rect.makeWH(w.toFloat(), h.toFloat()), Paint().apply { shader = builder.makeShader() })
        return surface.bytes(w, h)
    }

    /** A busy page of [w] x [h] with its quarter-scale strip below. */
    private fun page(w: Int, h: Int): Image {
        val rows = h + ceil(h * 0.25f).toInt()
        val bytes = ByteArray(w * rows * 4)
        for (y in 0 until rows) for (x in 0 until w) {
            val i = (y * w + x) * 4
            bytes[i] = (if ((x / 3 + y / 7) % 2 == 0) 230 else 25).toByte()
            bytes[i + 1] = ((x * 5 + y * 3) and 0xFF).toByte()
            bytes[i + 2] = (if ((x / 16 + y / 16) % 2 == 0) 200 else 60).toByte()
            bytes[i + 3] = -1
        }
        return Image.makeRaster(ImageInfo(w, rows, ColorType.BGRA_8888, ColorAlphaType.PREMUL), bytes, w * 4)
    }

    /** The busy page drawn through [filter]. */
    private fun draw(filter: ImageFilter, w: Int, h: Int): ByteArray {
        val surface = Surface.makeRasterN32Premul(w, h)
        surface.canvas.clear(0)
        surface.canvas.drawImage(page(w, h), 0f, 0f, Paint().apply { imageFilter = filter })
        return surface.bytes(w, h)
    }

    private fun Surface.bytes(w: Int, h: Int): ByteArray {
        val out = Bitmap()
        out.allocPixels(ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.PREMUL))
        check(readPixels(out, 0, 0)) { "readPixels failed" }
        return out.readPixels()!!
    }
}
