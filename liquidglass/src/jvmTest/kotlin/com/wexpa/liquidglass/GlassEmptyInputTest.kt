package com.wexpa.liquidglass

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.DirectContext
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import org.jetbrains.skiko.SkiaLayer
import org.jetbrains.skiko.SkikoRenderDelegate
import java.awt.Dimension
import java.io.File
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Every glass program, each time with some of its inputs empty.
 *
 * A layer can record nothing where a panel is drawn: a tab bar lies outside the small backdrop of the lens that moves over it, for example.
 * On a GPU Skia then writes the constant `half4(0)` in place of that input's sample and compiles the program again. Any
 * expression that such a constant makes invalid, such as a division by its alpha, is a compile error there, and the
 * panel is not drawn (planets app on Direct3D, 25 December 2026). The CPU backend never compiles that text, so no
 * picture test sees it.
 */
class GlassEmptyInputTest {
    /** Every program this library compiles, by the name of its source. [GlassProgram] and the wide input each make more. */
    private val programs: Map<String, String> = linkedMapOf(
        "GLASS_SHADER_SOURCE" to GLASS_SHADER_SOURCE,
        "GLASS_RESTING_SHADER_SOURCE" to GLASS_RESTING_SHADER_SOURCE,
        "GLASS_LENS_SHADER_SOURCE" to GLASS_LENS_SHADER_SOURCE,
        "GLASS_BODILESS_SHADER_SOURCE" to GLASS_BODILESS_SHADER_SOURCE,
        "GLASS_CONTAINER_SHADER_SOURCE" to GLASS_CONTAINER_SHADER_SOURCE,
        "GLASS_CONTENT_SHADER_SOURCE" to GLASS_CONTENT_SHADER_SOURCE,
        "GLASS_ENDPOINT_SHADER_SOURCE" to GLASS_ENDPOINT_SHADER_SOURCE,
        "wide GLASS_SHADER_SOURCE" to glassShaderWithWideInput(GLASS_SHADER_SOURCE),
        "wide GLASS_BODILESS_SHADER_SOURCE" to glassShaderWithWideInput(GLASS_BODILESS_SHADER_SOURCE),
        "wide GLASS_CONTAINER_SHADER_SOURCE" to glassShaderWithWideInput(GLASS_CONTAINER_SHADER_SOURCE),
    )

    @Test
    fun everyShaderSourceIsListed() {
        val declared = Regex("""internal val (GLASS_\w*SHADER_SOURCE)\b""")
        val wide = Regex("""glassShaderWithWideInput\((GLASS_\w+)\)""")
        val sources = File("src").listFiles { dir -> dir.name.endsWith("Main") }!!.flatMap { it.walk().filter { f -> f.extension == "kt" } }.map { it.readText() }
        val found = sources.flatMap { text ->
            declared.findAll(text).map { it.groupValues[1] } + wide.findAll(text).map { "wide ${it.groupValues[1]}" }
        }
        assertTrue(found.isNotEmpty(), "No shader sources found under ${File("src").absolutePath}")
        assertEquals(found.toSortedSet(), programs.keys.toSortedSet(), "a program that is not checked here")
    }

    @Test
    fun everyProgramCompilesWithAnyOfItsInputsEmpty() {
        var cases = 0
        for ((name, source) in programs) for (empty in emptyInputs(source)) {
            val compiled = runCatching { RuntimeEffect.makeForShader(withEmptyInputs(source, empty)).close() }
            assertTrue(compiled.isSuccess, "$name with nothing in $empty: ${compiled.exceptionOrNull()?.message}")
            cases++
        }
        println("GlassEmptyInputTest: ${programs.size} programs, $cases cases compiled")
    }

    /** The check itself has to see the fault it is for: the expression as it was until 26 December 2026. */
    @Test
    fun theCheckSeesADivisionByAnEmptyInputsAlpha() {
        val now = "c.rgb / max(c.a, half(0.004))"
        for ((name, source) in programs) {
            if (now !in source) continue
            val before = source.replace(now, "c.rgb / c.a")
            val error = assertFailsWith<IllegalArgumentException>(name) { RuntimeEffect.makeForShader(withEmptyInputs(before, setOf("content"))).close() }
            assertTrue("division by zero" in error.message.orEmpty(), "$name: ${error.message}")
        }
    }

    /**
     * The same on this machine's own GPU through Skia's window backend (Direct3D on Windows), where the fault was: a program
     * that does not compile draws nothing. Opt-in, `-Pliquidglass.gpu=true`, because it needs a desktop session.
     */
    @Test
    fun everyProgramDrawsOnTheGpuWithAnyOfItsInputsEmpty() {
        if (System.getProperty("liquidglass.gpu") != "true") return println("GlassEmptyInputTest: GPU check not run (-Pliquidglass.gpu=true)")
        val failed = mutableListOf<String>()
        var cases = 0
        onGpu { canvas, read ->
            for ((name, source) in programs) RuntimeEffect.makeForShader(drawnSource(source)).use { effect ->
                for (empty in listOf(emptySet<String>()) + emptyInputs(source)) {
                    val builder = RuntimeShaderBuilder(effect)
                    for (input in inputs(source)) if (input !in empty) builder.child(input, Shader.makeLinearGradient(0f, 0f, 16f, 16f, intArrayOf(-0x1, -0xff8001)))
                    canvas.clear(0)
                    Paint().use { paint -> canvas.drawRect(Rect.makeWH(16f, 16f), paint.apply { shader = builder.makeShader() }) }
                    if (read() != 0xFF) failed += "$name, empty $empty"
                    cases++
                }
            }
        }
        println("GlassEmptyInputTest: $cases cases on the GPU, ${failed.size} not drawn")
        assertEquals(emptyList(), failed)
    }

    private fun inputs(source: String): List<String> =
        Regex("""uniform\s+shader\s+(\w+)\s*;""").findAll(source).map { it.groupValues[1] }.toList().also { assertTrue(it.isNotEmpty()) }

    /** Each input alone, then all of them. */
    private fun emptyInputs(source: String): List<Set<String>> = inputs(source).let { all -> (all.map { setOf(it) } + setOf(all.toSet())).distinct() }

    /**
     * [source] as Skia's GPU backend sees it where [empty] have nothing to sample: the sample is `half4(0)`, and a local that
     * holds one is that constant, which `const` says to the compiler here and inlining does there.
     */
    private fun withEmptyInputs(source: String, empty: Set<String>): String {
        var out = source
        for (input in empty) {
            val sample = Regex("""\b$input\.eval\(""")
            assertTrue(sample.containsMatchIn(out), "$input is never sampled")
            while (true) {
                val at = sample.find(out) ?: break
                var end = at.range.last + 1
                var depth = 1
                while (depth > 0) { when (out[end]) { '(' -> depth++; ')' -> depth-- }; end++ }
                out = out.substring(0, at.range.first) + "half4(0.0)" + out.substring(end)
            }
        }
        return out.replace(Regex("""(?m)^(\s*)(half4|float4|float) (\w+) = ((?:float4?\()?half4\(0\.0\)(?:\)|\.[rgba]\))?);"""), "$1const $2 $3 = $4;")
    }

    /** [source] drawn opaque whatever it returns, so a transparent pixel means it did not run. */
    private fun drawnSource(source: String): String {
        val main = Regex("""half4 main\(float2 \w+\)""")
        assertEquals(1, main.findAll(source).count())
        return source.replace(main) { it.value.replace("main", "glassMain") } +
            "\nhalf4 main(float2 at) { half4 g = glassMain(at); return half4(half3(1.0) - clamp(g.rgb, half3(0.0), half3(1.0)) * half(0.5), 1.0); }\n"
    }

    /** Runs [block] on a GPU surface of a window that is off the screen and never takes focus; `read` is the alpha of its centre pixel. */
    private fun onGpu(block: (Canvas, () -> Int) -> Unit) {
        var result: Result<Unit>? = null
        val layer = SkiaLayer()
        lateinit var frame: JFrame
        SwingUtilities.invokeAndWait {
            layer.renderDelegate = object : SkikoRenderDelegate {
                override fun onRender(canvas: Canvas, width: Int, height: Int, nanoTime: Long) {
                    if (result != null) return
                    result = runCatching {
                        val info = ImageInfo.makeN32Premul(16, 16)
                        Surface.makeRenderTarget(gpuContext(layer), false, info).use { surface ->
                            Bitmap().use { bitmap ->
                                bitmap.allocPixels(info)
                                block(surface.canvas) {
                                    check(surface.readPixels(bitmap, 0, 0)) { "GPU readback failed" }
                                    bitmap.getColor(8, 8) ushr 24
                                }
                            }
                        }
                    }
                }
            }
            frame = JFrame("Glass programs").apply {
                contentPane.add(layer)
                isUndecorated = true
                focusableWindowState = false
                isAutoRequestFocus = false
                type = java.awt.Window.Type.UTILITY
                layer.preferredSize = Dimension(64, 64)
                pack()
                setLocation(-8000, -8000)
                isVisible = true
            }
        }
        Thread.sleep(500)
        SwingUtilities.invokeAndWait { layer.renderImmediately() }
        println("GlassEmptyInputTest: ${layer.renderApi}, ${layer.renderInfo.lines().joinToString(" ").trim()}")
        SwingUtilities.invokeAndWait { layer.dispose(); frame.dispose() }
        assertNotNull(result, "nothing was rendered").getOrThrow()
    }

    /** The context behind [layer], which Skiko does not expose. */
    private fun gpuContext(layer: SkiaLayer): DirectContext {
        val redrawer = checkNotNull(layer.javaClass.getMethod("getRedrawer\$skiko").invoke(layer)) { "No redrawer" }
        val handler = redrawer.javaClass.getDeclaredField("contextHandler").apply { isAccessible = true }.get(redrawer)
        val field = generateSequence<Class<*>>(handler.javaClass) { it.superclass }.flatMap { it.declaredFields.asSequence() }.first { it.name == "context" }
        return assertNotNull(field.apply { isAccessible = true }.get(handler) as DirectContext?, "No GPU context")
    }
}
