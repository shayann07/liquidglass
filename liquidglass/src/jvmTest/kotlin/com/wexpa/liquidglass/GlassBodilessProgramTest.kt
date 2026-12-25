package com.wexpa.liquidglass

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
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

    /** What a panel without a body can go through while it is on the screen. None of it may change its program. */
    private val moves: List<Pair<String, (GlassUniforms) -> GlassUniforms>> = listOf(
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
    )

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
        val styles = listOf(
            "Regular" to GlassStyle.Regular,
            "in-app light" to GlassStyle.inApp(false, 50f), "in-app dark" to GlassStyle.inApp(true, 50f),
            "menu dark" to GlassStyle.menu(true), "sheet light" to GlassStyle.sheet(false),
        )
        for ((label, style) in styles) {
            val panel = captured(style)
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
                cases++
            }
        }
        println("GlassBodilessProgramTest: $cases cases, equal bytes")
    }

    /** A busy page of [w] x [h] with its quarter-scale strip below, drawn through [filter]. */
    private fun draw(filter: ImageFilter, w: Int, h: Int): ByteArray {
        val rows = h + ceil(h * 0.25f).toInt()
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
        surface.canvas.drawImage(Image.makeRaster(info.withWidthHeight(w, rows), bytes, w * 4), 0f, 0f, Paint().apply { imageFilter = filter })
        val out = Bitmap()
        out.allocPixels(info)
        check(surface.readPixels(out, 0, 0)) { "readPixels failed" }
        return out.readPixels()!!
    }
}
