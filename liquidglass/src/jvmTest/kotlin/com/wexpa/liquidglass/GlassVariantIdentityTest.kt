package com.wexpa.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The resting program (#100) against the full one: the uniforms the production modifier builds for a
 * style, bound to both by the production binding, must give equal pixels, byte for byte. The suite's
 * optics tests score within tolerances, so only this one says the two programs are the same material.
 *
 * Both are compiled as Android compiles them (one `content` holding the sharp copy and the wide strip),
 * on this machine's CPU backend. A phone's GPU rounds in its own precision; that is checked on a device.
 */
class GlassVariantIdentityTest {
    private val full: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_SHADER_SOURCE) }
    private val resting: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_RESTING_SHADER_SOURCE) }
    private val joined: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_JOINED_SHADER_SOURCE) }

    /** The full program with the tests that skip work forced open. */
    private val every: RuntimeEffect by lazy {
        var open = GLASS_SHADER_SOURCE
        for ((name, always) in listOf("bends" to "true", "lit" to "true", "beyond" to "false", "whole" to "false", "joinedEdge" to "lightFused > 0.5")) {
            val test = Regex("""bool $name = [^;]+;""")
            assertEquals(1, test.findAll(open).count(), "the shader's test '$name'")
            open = test.replace(open, "bool $name = $always;")
        }
        RuntimeEffect.makeForShader(open)
    }

    @Test
    fun theRestingProgramDrawsTheFullProgramsPixels() {
        val surfaces = buildList {
            add("Regular" to GlassStyle.Regular)
            for (dark in listOf(false, true)) {
                val appearance = if (dark) "dark" else "light"
                for (tint in listOf(0f, 50f, 90f, 100f)) {
                    add("inApp $appearance tint $tint" to GlassStyle.inApp(dark, tint))
                    add("toolbar $appearance tint $tint" to GlassStyle.toolbar(dark, tint))
                }
                add("menu $appearance" to GlassStyle.menu(dark))
                add("sheet $appearance" to GlassStyle.sheet(dark))
            }
        }
        // Styles that share one material (the toolbar is in-app glass) give equal uniforms: each distinct set is drawn once.
        val distinct = uniformsOf(surfaces) { name, program -> assertEquals(GlassProgram.Resting, program, "$name at rest must take the resting program") }
        assertTrue(distinct.size >= 10, "light and dark at four tints must differ: ${distinct.values}")

        for ((atRest, label) in distinct) {
            for ((state, uniforms) in statesOf(atRest)) for (scale in listOf(1f, 0.5f)) {
                val case = "$label, $state, scale $scale"
                assertEquals(GlassProgram.Resting, glassProgramFor(uniforms, canFuse = false), case)
                val a = render(full, uniforms, scale, emptySet())
                val b = render(resting, uniforms, scale, GLASS_RESTING_CONSTANT_NAMES)
                assertTrue(a.any { it ushr 24 == 0xFF } && a.any { it ushr 24 == 0 }, "$case: the panel and its surround must both be drawn")
                assertContentEquals(a, b, "$case: the resting program must draw the full program's pixels")
                assertNothingInTheCorner(a, uniforms.scaledBy(scale), case)
            }
        }
        println("GlassVariantIdentityTest: ${distinct.size} distinct uniform sets x 3 states x 2 scales, equal bytes")
    }

    /** On Android the full program is compiled by drawing these pixels over the first panels: they must stay invisible (#250). */
    private fun assertNothingInTheCorner(pixels: IntArray, u: GlassUniforms, case: String) {
        val w = ceil(u.width + u.pad * 2f).toInt()
        // Four on a scaled layer cover up to four by four on the screen.
        for (y in 0 until 4) for (x in 0 until 4) assertEquals(0, pixels[y * w + x], "$case: the margin's corner must be empty")
    }

    /** A bar and its search button, apart, at the gap's edge, and joined, from both sides (#250). */
    @Test
    fun theJoinedProgramDrawsTheFullProgramsPixels() {
        val surfaces = buildList {
            for ((dark, tint) in listOf(false to 0f, true to 100f)) add("${if (dark) "dark" else "light"} tint $tint" to GlassStyle.inApp(dark, tint))
        }
        var drawn = 0
        for ((atRest, label) in uniformsOf(surfaces)) for ((state, uniforms) in statesOf(atRest) + ("light edge" to atRest.copy(specular = 0f, edgeShadow = 0.12f))) {
            for (gap in listOf(12f, 4f, -3f)) for (side in listOf("bar", "button")) {
                val u = if (side == "bar") uniforms.copy(fuse = floatArrayOf(uniforms.width / 2f + gap + 42f, 0f, 42f, 42f), fuseRadius = 42f, fuseWidth = 12f, fuseAnchored = 1f)
                else uniforms.copy(width = uniforms.height, fuse = floatArrayOf(-uniforms.height / 2f - gap - 130f, 0f, 130f, 42f), fuseRadius = 42f, fuseWidth = -12f)
                val case = "$label, $state, $side, gap $gap"
                assertEquals(GlassProgram.Joined, glassProgramFor(u, canFuse = true, joins = true), case)
                val wanted = render(full, u, 1f, emptySet())
                assertContentEquals(wanted, render(joined, u, 1f, GLASS_JOINED_CONSTANT_NAMES), case)
                assertNothingInTheCorner(wanted, u, case)
                drawn++
            }
        }
        println("theJoinedProgramDrawsTheFullProgramsPixels: $drawn states, equal bytes")
    }

    /**
     * What the material skips where its result would be multiplied by nothing (#250): the bevel's powers, the fold map past the
     * band, the second and third sample of a colour that is not split. With those tests forced open, every pixel is the same.
     */
    @Test
    fun theSkippedWorkChangesNoPixel() {
        val surfaces = buildList {
            add("Regular" to GlassStyle.Regular)
            for (dark in listOf(false, true)) {
                val appearance = if (dark) "dark" else "light"
                for (tint in listOf(0f, 100f)) add("inApp $appearance tint $tint" to GlassStyle.inApp(dark, tint))
                add("menu $appearance" to GlassStyle.menu(dark))
                add("sheet $appearance" to GlassStyle.sheet(dark))
                add("tile $appearance" to GlassStyle.controlCenterTile(active = !dark))
            }
            for ((name, style) in listOf("legacy" to GlassStyle(), "lens" to GlassStyle.clearLens(), "chrome" to GlassStyle.Chrome,
                "dark chrome" to GlassStyle.DarkChrome, "clear" to GlassStyle.Clear, "thick" to GlassStyle.Thick, "dock" to GlassStyle.dock(), "cover" to GlassStyle.coverSheet())) add(name to style)
        }
        val distinct = uniformsOf(surfaces)
        for ((atRest, label) in distinct) {
            val also = listOf(
                "split" to atRest.copy(aberration = 0.4f), "smeared" to atRest.copy(aberration = 0.4f, rimSoft = 3f),
                "round" to atRest.copy(width = atRest.height), "held" to atRest.copy(profile = 2f, heldLens = 1f, aberration = 0.3f),
                "joined" to atRest.copy(fuse = floatArrayOf(atRest.width / 2f + 34f, 0f, 30f, 30f), fuseRadius = 30f, fuseWidth = 12f),
                // The light bar's own case (#239): no specular, and an edge shade that reads the outline's gradient.
                "joined, light edge" to atRest.copy(fuse = floatArrayOf(atRest.width / 2f + 34f, 0f, 30f, 30f), fuseRadius = 30f, fuseWidth = 12f, specular = 0f, edgeShadow = 0.12f),
                "joined, held" to atRest.copy(fuse = floatArrayOf(atRest.width / 2f + 34f, 0f, 30f, 30f), fuseRadius = 30f, fuseWidth = 12f, profile = 2f, heldLens = 1f),
                "its neighbour" to atRest.copy(width = atRest.height, fuse = floatArrayOf(-atRest.height / 2f - 134f, 0f, 130f, 42f), fuseRadius = 42f, fuseWidth = -12f),
                "wide band" to atRest.copy(refractBand = atRest.height),
                "legacy" to atRest.copy(profile = 0f, refractDepth = 12f, fresnel = 0.2f, mirror = 0.3f),
            )
            // Every surface at rest; what a press or another shape changes, on one surface of each appearance.
            val states = if ("tint 0.0" in label) statesOf(atRest) + also else listOf("rest" to atRest)
            for ((state, uniforms) in states) {
                assertContentEquals(render(every, uniforms, 1f, emptySet()), render(full, uniforms, 1f, emptySet()), "$label, $state")
            }
        }
        println("theSkippedWorkChangesNoPixel: ${distinct.size} distinct uniform sets, equal bytes")
    }

    /**
     * The same for what a finger does to a bar beside its search button, light and dark (#250). The bar itself builds these
     * uniforms, with the held lens and its light in them, so a change of the held look is compared without a change here.
     */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun aHeldBarLooksTheSameWithEveryProgram() {
        for (dark in listOf(false, true)) {
            val seen = LinkedHashMap<String, Pair<GlassProgram, GlassUniforms>>()
            var moment = ""
            glassProgramProbe = { u, program ->
                val part = if (u.heldLens > 0f) "lens" else if (u.width > u.height * 1.5f) "bar" else "button"
                seen["$moment, $part, $program"] = program to u
            }
            try {
                runComposeUiTest(testTimeout = 6.minutes) {
                    mainClock.autoAdvance = false
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(1f)) {
                            LiquidGlassTheme(dark = dark) {
                                Box(Modifier.size(270.dp, 90.dp).background(if (dark) Color(0xFF2858B0) else Color(0xFFE0AC8C)).testTag("scene")) {
                                    Row(Modifier.offset(10.dp, 14.dp), Arrangement.spacedBy(8.dp)) {
                                        val link = rememberGlassAccessoryLink()
                                        GlassTabBar(3, 0, {}, Modifier.width(180.dp), style = GlassTabBarStyle.Calm(dark).copy(height = 62.dp),
                                            trailingAccessory = GlassTabBarAccessory(62.dp, gap = 8.dp, yieldsToLens = true, lensFusion = 12.dp, link = link)) { _, _ -> }
                                        Box(Modifier.size(62.dp).glassEffect(Glass.TabBar.interactive(), CircleShape, link = link))
                                    }
                                }
                            }
                        }
                    }
                    val bar = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
                    fun draw(name: String, ms: Long) { moment = name; mainClock.advanceTimeBy(ms); onNodeWithTag("scene").captureToImage() }
                    draw("rest", 32)
                    bar.performTouchInput { down(Offset(30f, height / 2f)) }
                    draw("pressed", 64); draw("held", 300)
                    bar.performTouchInput { moveTo(Offset(90f, height / 2f + 8f)) }
                    draw("dragged", 48)
                    bar.performTouchInput { moveTo(Offset(168f, height / 2f)) }
                    draw("beside the button", 200)
                    bar.performTouchInput { up() }
                    draw("released", 64)
                }
            } finally { glassProgramProbe = null }
            val appearance = if (dark) "dark" else "light"
            for ((name, state) in seen) {
                val (program, u) = state
                val wanted = render(full, u, 1f, emptySet())
                assertContentEquals(render(every, u, 1f, emptySet()), wanted, "$appearance, $name: skipped work")
                when (program) {
                    GlassProgram.Joined -> assertContentEquals(wanted, render(joined, u, 1f, GLASS_JOINED_CONSTANT_NAMES), "$appearance, $name")
                    GlassProgram.Resting -> assertContentEquals(wanted, render(resting, u, 1f, GLASS_RESTING_CONSTANT_NAMES), "$appearance, $name")
                    else -> Unit
                }
            }
            println("aHeldBarLooksTheSameWithEveryProgram: $appearance, ${seen.keys}")
            for (part in listOf("bar", "button")) assertTrue("held, $part, ${GlassProgram.Joined}" in seen || "dragged, $part, ${GlassProgram.Joined}" in seen,
                "$appearance: the $part of a held bar must take the joined program: ${seen.keys}")
            assertTrue(seen.keys.any { "lens" in it }, "$appearance: no held lens was drawn: ${seen.keys}")
        }
    }

    private fun statesOf(atRest: GlassUniforms): List<Pair<String, GlassUniforms>> {
        val pressed = atRest.copy(
            touchX = atRest.width * 0.3f, touchY = atRest.height * 0.6f, touchAmount = 0.7f,
            pressGrade = 0.04f, tintLift = atRest.tintLift + 0.03f,
        )
        // Everything else a press, a quick action, an appearing panel or a backdrop flip can move.
        val moving = pressed.copy(formation = 1f, pressWhite = 0.3f, materialize = 0.5f, flip = 1f)
        return listOf("rest" to atRest, "pressed" to pressed, "moving" to moving)
    }

    /** The distinct uniform sets the production modifier builds for [surfaces], each with the names of its styles. */
    private fun uniformsOf(surfaces: List<Pair<String, GlassStyle>>, check: (String, GlassProgram) -> Unit = { _, _ -> }): Map<GlassUniforms, String> {
        val captured = ArrayList<Pair<String, GlassUniforms>>()
        var name = ""
        glassProgramProbe = { uniforms, program ->
            check(name, program)
            captured += name to uniforms
        }
        try {
            GlassLabScene(surfaces.first().second, width = 420, height = 260, pillX = 80, pillY = 90, pillW = 260, pillH = 84).use { scene ->
                for ((label, style) in surfaces) {
                    name = label
                    scene.style = style
                    scene.render(IntArray(scene.width * scene.height) { i -> if ((i % scene.width) / 30 % 2 == 0) 0xFF203050.toInt() else 0xFFE8D8C0.toInt() })
                    // A style whose uniforms equal the last one's reuses that effect, so nothing is built: it draws with the same set.
                    if (captured.lastOrNull()?.first != label) captured += label to captured.last().second
                }
            }
        } finally {
            glassProgramProbe = null
        }
        val distinct = LinkedHashMap<GlassUniforms, String>()
        for ((label, uniforms) in captured) distinct[uniforms] = distinct[uniforms]?.let { "$it = $label" } ?: label
        assertEquals(surfaces.size, captured.size, "every surface has a uniform set")
        return distinct
    }

    /** [uniforms] at [scale] over a fixed, busy backdrop with its quarter-scale strip, as premultiplied ARGB. */
    private fun render(effect: RuntimeEffect, uniforms: GlassUniforms, scale: Float, constants: Set<String>): IntArray {
        val scaled = uniforms.scaledBy(scale)
        val w = ceil(scaled.width + scaled.pad * 2f).toInt()
        val h = ceil(scaled.height + scaled.pad * 2f).toInt()
        val stripH = ceil(h * scaled.wideScale).toInt()
        val u = scaled.copy(wideStrip = h.toFloat(), backdrop = floatArrayOf(0f, 0f, w.toFloat(), h.toFloat()))
        val bytes = ByteArray(w * (h + stripH) * 4)
        for (y in 0 until h + stripH) for (x in 0 until w) {
            val i = (y * w + x) * 4
            // Stripes, a diagonal ramp and blocks: detail at every scale the material samples.
            bytes[i] = (if ((x / 3 + y / 7) % 2 == 0) 230 else 25).toByte()
            bytes[i + 1] = ((x * 5 + y * 3) and 0xFF).toByte()
            bytes[i + 2] = (if ((x / 16 + y / 16) % 2 == 0) 200 else 60).toByte()
            bytes[i + 3] = 0xFF.toByte()
        }
        val content = Image.makeRaster(ImageInfo(w, h + stripH, ColorType.BGRA_8888, ColorAlphaType.PREMUL), bytes, w * 4)
            .makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
        val builder = glassShaderBuilder(effect, u, wideInput = false, constants = constants)
        builder.child("content", content)
        val surface = Surface.makeRasterN32Premul(w, h)
        surface.canvas.clear(0)
        surface.canvas.drawPaint(Paint().apply { shader = builder.makeShader() })
        val out = Bitmap()
        out.allocPixels(ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.PREMUL))
        check(surface.readPixels(out, 0, 0)) { "readPixels failed" }
        val raw = out.readPixels()!!
        return IntArray(w * h) { i ->
            (raw[i * 4 + 3].toInt() and 0xFF shl 24) or (raw[i * 4 + 2].toInt() and 0xFF shl 16) or
                (raw[i * 4 + 1].toInt() and 0xFF shl 8) or (raw[i * 4].toInt() and 0xFF)
        }
    }
}
