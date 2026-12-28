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
import androidx.compose.ui.test.ExperimentalTestApi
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
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.test.Test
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
    init { startTestGraphics() }

    private val full: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_SHADER_SOURCE) }
    private val resting: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_RESTING_SHADER_SOURCE) }
    private val joined: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_JOINED_SHADER_SOURCE) }
    private val bodiless: RuntimeEffect by lazy { RuntimeEffect.makeForShader(GLASS_BODILESS_SHADER_SOURCE) }
    private val bodyNames = GLASS_BODY_CONSTANTS.mapTo(HashSet()) { it.name }

    /** The full program with the tests that skip work forced open. */
    private val every: RuntimeEffect by lazy {
        var open = GLASS_SHADER_SOURCE
        for ((name, always) in listOf("bends" to "true", "lit" to "true", "pastBand" to "false", "whole" to "false", "joinedEdge" to "lightFused > 0.5")) {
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

        val cases = distinct.flatMap { (atRest, label) ->
            statesOf(atRest).flatMap { (state, uniforms) -> listOf(1f, 0.5f).map { Triple("$label, $state, scale $it", uniforms, it) } }
        }
        inEveryCase(cases) { (case, uniforms, scale) ->
            assertEquals(GlassProgram.Resting, glassProgramFor(uniforms, canFuse = false), case)
            val a = render(full, uniforms, scale, emptySet())
            val b = render(resting, uniforms, scale, GLASS_RESTING_CONSTANT_NAMES)
            assertTrue(a.any { it ushr 24 == 0xFF } && a.any { it ushr 24 == 0 }, "$case: the panel and its surround must both be drawn")
            assertSamePixels(a, b, "$case: the resting program must draw the full program's pixels")
            assertNothingInTheCorner(a, uniforms.scaledBy(scale), case)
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
        val cases = ArrayList<Pair<String, GlassUniforms>>()
        for ((atRest, label) in uniformsOf(surfaces)) for ((state, uniforms) in statesOf(atRest) + ("light edge" to atRest.copy(specular = 0f, edgeShadow = 0.12f))) {
            for (gap in listOf(12f, 4f, -3f)) for (side in listOf("bar", "button")) {
                val u = if (side == "bar") uniforms.copy(fuse = floatArrayOf(uniforms.width / 2f + gap + 42f, 0f, 42f, 42f), fuseRadius = 42f, fuseWidth = 12f, fuseAnchored = 1f)
                else uniforms.copy(width = uniforms.height, fuse = floatArrayOf(-uniforms.height / 2f - gap - 130f, 0f, 130f, 42f), fuseRadius = 42f, fuseWidth = -12f)
                cases += "$label, $state, $side, gap $gap" to u
            }
        }
        inEveryCase(cases) { (case, u) ->
            assertEquals(GlassProgram.Joined, glassProgramFor(u, canFuse = true, joins = true), case)
            val wanted = render(full, u, 1f, emptySet())
            assertSamePixels(wanted, render(joined, u, 1f, GLASS_JOINED_CONSTANT_NAMES), case)
            assertNothingInTheCorner(wanted, u, case)
        }
        println("theJoinedProgramDrawsTheFullProgramsPixels: ${cases.size} states, equal bytes")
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
        val cases = distinct.flatMap { (atRest, label) ->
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
            states.map { (state, uniforms) -> "$label, $state" to uniforms }
        }
        inEveryCase(cases) { (case, u) -> assertSamePixels(render(every, u, 1f, emptySet()), render(full, u, 1f, emptySet()), case) }
        println("theSkippedWorkChangesNoPixel: ${distinct.size} distinct uniform sets, equal bytes")
    }

    /**
     * The same for what a finger does to a bar beside its search button, light and dark (#250). The bar itself builds these
     * uniforms, with the held lens and its light in them, so a change of the held look is compared without a change here.
     */
    @Test
    fun aHeldBarLooksTheSameWithEveryProgram() {
        val cases = ArrayList<Pair<String, Frame>>()
        val open = ArrayList<Pair<String, GlassUniforms>>()
        for (dark in listOf(false, true)) {
            val appearance = if (dark) "dark" else "light"
            val frames = framesOfABar(dark, button = true, held = true)
            // In every frame of the gesture, not only in those drawn below.
            for (f in frames) assertEquals(if (f.part in listOf("bar", "button")) GlassProgram.Joined else GlassProgram.Full, f.program, "$appearance, ${f.moment}, ${f.part}")
            val last = frames.associateBy { "${it.moment}, ${it.part}" }
            // The finger is on the selected tab, whose press swells the bar at once ([GlassPoseSpec.selectedPressSeconds], 27
            // December), so the button beside it is built again in every moment.
            val parts = listOf("rest", "pressed", "held", "dragged", "beside the button", "released").flatMap { moment ->
                listOf("bar", "button", "selector").map { "$moment, $it" }
            }
            assertEquals(parts.toSet(), last.keys, appearance)
            for (moment in listOf("held", "dragged", "beside the button")) {
                val lens = last.getValue("$moment, selector").uniforms
                assertTrue(lens.heldLens > 0.99f && lens.aberration > 0f, "$appearance, $moment: a whole lens that splits its colours: ${lens.heldLens}, ${lens.aberration}")
            }
            assertEquals(dark, last.getValue("held, bar").uniforms.specular > 0f, "only the light bar is drawn without a specular")

            cases += last.map { (name, frame) -> "$appearance, $name" to frame }

            // The join: apart at rest, open while held, and on light glass under the lens too.
            assertTrue(!joins(last.getValue("rest, bar").uniforms), "$appearance: the bar and its button must be apart at rest")
            for (moment in if (dark) listOf("held") else listOf("held", "beside the button")) for (part in listOf("bar", "button")) {
                val u = last.getValue("$moment, $part").uniforms
                assertTrue(joins(u), "$appearance, $moment, $part: no open join")
                open += "$appearance, $moment, $part" to u
            }
            println("aHeldBarLooksTheSameWithEveryProgram: $appearance, ${frames.size} frames, ${last.keys}")
        }
        inEveryCase(cases) { (case, frame) -> assertSameWithEveryProgram(frame, case) }
        inEveryCase(open) { (case, u) ->
            assertTrue(!render(full, u, 1f, emptySet()).contentEquals(render(full, u.copy(fuseWidth = 0f), 1f, emptySet())), "$case: the join must show")
        }
    }

    /** Lines of text under a bar at rest and the pill on its selected tab: with a search button beside it (joined program) and alone (resting program). */
    @Test
    fun textUnderTheRestingPillLooksTheSameWithEveryProgram() {
        val cases = ArrayList<Triple<String, Frame, Page>>()
        for (dark in listOf(false, true)) for (button in listOf(true, false)) {
            val case = "${if (dark) "dark" else "light"}, ${if (button) "beside a button" else "alone"}"
            val (text, blank) = if (dark) Page.LightText to Page.Dark else Page.DarkText to Page.Light
            val last = framesOfABar(dark, button, held = false).associateBy { it.part }
            assertEquals(if (button) setOf("bar", "button", "selector") else setOf("bar", "selector"), last.keys, case)
            assertEquals(if (button) GlassProgram.Joined else GlassProgram.Resting, last.getValue("bar").program, case)
            val pill = last.getValue("selector").uniforms
            // The pill's own way to a soft copy of what is under it, which no other surface of the bar takes.
            assertTrue(pill.heldLens == 0f && pill.softDetail >= 0.5f && pill.restMap < 0.5f && pill.blurRadius > 0.05f * pill.refractBand,
                "$case: the pill must blur the text: ${pill.softDetail}, ${pill.restMap}, ${pill.blurRadius} of ${pill.refractBand}")

            cases += last.values.map { Triple("$case, ${it.part} over text", it, text) }

            val w = ceil(pill.width + pill.pad * 2f).toInt()
            val (over, plain) = listOf(text, blank).map { render(full, pill, 1f, emptySet(), it, wide = false) }
            val x = (pill.pad + pill.width / 2f + pill.poseC[0]).roundToInt()
            val y = (pill.pad + pill.height / 2f + pill.poseC[1]).roundToInt()
            val touched = (-8..8).sumOf { dy -> (-12..12).count { dx -> over[(y + dy) * w + x + dx] != plain[(y + dy) * w + x + dx] } }
            assertTrue(touched > 200, "$case: the text must show in the middle of the pill: $touched of 425 pixels")
        }
        inEveryCase(cases) { (case, frame, page) -> assertSameWithEveryProgram(frame, case, page) }
        println("textUnderTheRestingPillLooksTheSameWithEveryProgram: ${cases.map { it.first }}")
    }

    /** One surface of a bar as the library drew it in one frame, with the program it chose. */
    private class Frame(val moment: String, val part: String, val program: GlassProgram, val uniforms: GlassUniforms)

    /**
     * Every surface a bar draws at rest and, if [held], while a finger presses it, holds it, drags its lens to the far end and lets go.
     * The frames are [recordedOnly]: their pixels took nearly all of the time, over ten minutes for one appearance on a busy cloud machine.
     */
    @OptIn(ExperimentalTestApi::class)
    private fun framesOfABar(dark: Boolean, button: Boolean, held: Boolean): List<Frame> {
        val frames = ArrayList<Frame>()
        var moment = "rest"
        glassProgramProbe = { u, program ->
            val part = if (u.bodyKind > 0f) "selector" else if (u.width > u.height * 1.5f) "bar" else "button"
            frames += Frame(moment, part, program, u)
        }
        try {
            runComposeUiTest(testTimeout = 6.minutes) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f)) {
                        Box(Modifier.recordedOnly()) {
                            LiquidGlassTheme(dark = dark) {
                                Box(Modifier.size(270.dp, 90.dp).background(if (dark) Color(0xFF2858B0) else Color(0xFFE0AC8C))) {
                                    Row(Modifier.offset(10.dp, 14.dp), Arrangement.spacedBy(8.dp)) {
                                        val link = rememberGlassAccessoryLink()
                                        GlassTabBar(3, 0, {}, Modifier.width(180.dp), style = GlassTabBarStyle.Calm(dark).copy(height = 62.dp),
                                            trailingAccessory = if (button) GlassTabBarAccessory(62.dp, gap = 8.dp, yieldsToLens = true, lensFusion = 12.dp, link = link) else null) { _, _ -> }
                                        if (button) Box(Modifier.size(62.dp).glassEffect(Glass.TabBar.interactive(), CircleShape, link = link))
                                    }
                                }
                            }
                        }
                    }
                }
                val bar = onNodeWithTag(GlassTabBarSemantics.TAG, useUnmergedTree = true)
                fun draw(name: String, ms: Long) { moment = name; mainClock.advanceTimeBy(ms); waitForIdle() }
                draw("rest", 32)
                if (held) {
                    bar.performTouchInput { down(Offset(30f, height / 2f)) }
                    draw("pressed", 64); draw("held", 300)
                    bar.performTouchInput { moveTo(Offset(90f, height / 2f + 8f)) }
                    draw("dragged", 48)
                    bar.performTouchInput { moveTo(Offset(168f, height / 2f)) }
                    draw("beside the button", 200)
                    bar.performTouchInput { up() }
                    draw("released", 64)
                }
            }
        } finally { glassProgramProbe = null }
        return frames
    }

    /** [frame] with the full program, with the work it skips done, and with each smaller program that takes it: Android's, and the
     *  bodiless one of desktop and web, here with one input (`GlassBodilessProgramTest` draws it through its own filters). */
    private fun assertSameWithEveryProgram(frame: Frame, case: String, page: Page = Page.Busy) {
        val u = frame.uniforms
        val wide = u.wideStrip >= 1f
        assertEquals(frame.part != "selector", wide, "$case: the selector alone takes no wide tone")
        val wanted = render(full, u, 1f, emptySet(), page, wide)
        assertTrue(wanted.any { it ushr 24 == 0xFF }, "$case: nothing was drawn")
        assertSamePixels(render(every, u, 1f, emptySet(), page, wide), wanted, "$case: skipped work")
        when (frame.program) {
            GlassProgram.Joined -> assertSamePixels(wanted, render(joined, u, 1f, GLASS_JOINED_CONSTANT_NAMES, page, wide), "$case: joined program")
            GlassProgram.Resting -> assertSamePixels(wanted, render(resting, u, 1f, GLASS_RESTING_CONSTANT_NAMES, page, wide), "$case: resting program")
            else -> Unit
        }
        assertEquals(frame.part in listOf("bar", "button"), glassIsBodiless(u), "$case: only the selector has a body")
        if (glassIsBodiless(u)) assertSamePixels(wanted, render(bodiless, u, 1f, bodyNames, page, wide), "$case: bodiless program")
    }

    /** Whether the shader joins this surface to its neighbour: the smoothing spans the gap between them. */
    private fun joins(u: GlassUniforms): Boolean = u.fuseWidth != 0f && abs(u.fuseWidth) > abs(u.fuse[0]) - u.width / 2f - u.fuse[2]

    /** [check] on each of [cases], on every processor: each draws on a surface of its own. All failures are named, not the first alone. */
    private fun <T> inEveryCase(cases: List<T>, check: (T) -> Unit) {
        val failures = cases.parallelStream().map { runCatching { check(it) }.exceptionOrNull() }.toList().filterNotNull()
        if (failures.isNotEmpty()) throw AssertionError("${failures.size} of ${cases.size} cases:\n" + failures.joinToString("\n") { it.message ?: "$it" }, failures.first())
    }

    /** Byte for byte, with a message shorter than the picture. */
    private fun assertSamePixels(wanted: IntArray, drawn: IntArray, case: String) {
        assertEquals(wanted.size, drawn.size, case)
        val other = wanted.indices.filter { wanted[it] != drawn[it] }
        val worst = other.maxOfOrNull { i -> (0..24 step 8).maxOf { abs((wanted[i] ushr it and 0xFF) - (drawn[i] ushr it and 0xFF)) } }
        assertTrue(other.isEmpty(), "$case: ${other.size} of ${wanted.size} pixels differ, by up to $worst levels")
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
            GlassLabScene(surfaces.first().second, width = 420, height = 260, pillX = 80, pillY = 90, pillW = 260, pillH = 84, recordOnly = true).use { scene ->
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

    /** What lies under the glass: a busy pattern, or lines of text and the same page without them. */
    private enum class Page { Busy, DarkText, Light, LightText, Dark }

    /** [page] at [w] x [h] with its strip of [stripH] rows at [stripScale] below it, as BGRA bytes. */
    private fun pageOf(page: Page, w: Int, h: Int, stripH: Int, stripScale: Float): ByteArray {
        val bytes = ByteArray(w * (h + stripH) * 4)
        if (page == Page.Busy) {
            for (y in 0 until h + stripH) for (x in 0 until w) {
                val i = (y * w + x) * 4
                // Stripes, a diagonal ramp and blocks: detail at every scale the material samples.
                bytes[i] = (if ((x / 3 + y / 7) % 2 == 0) 230 else 25).toByte()
                bytes[i + 1] = ((x * 5 + y * 3) and 0xFF).toByte()
                bytes[i + 2] = (if ((x / 16 + y / 16) % 2 == 0) 200 else 60).toByte()
                bytes[i + 3] = 0xFF.toByte()
            }
            return bytes
        }
        val light = page == Page.DarkText || page == Page.Light
        val picture = BufferedImage(w, h + stripH, BufferedImage.TYPE_INT_RGB)
        val g = picture.createGraphics()
        g.color = if (light) java.awt.Color(0xF3F0E8) else java.awt.Color(0x101418)
        g.fillRect(0, 0, w, h + stripH)
        if (page == Page.DarkText || page == Page.LightText) {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.color = if (light) java.awt.Color.BLACK else java.awt.Color.WHITE
            g.font = Font(Font.SANS_SERIF, Font.BOLD, 13)
            fun lines() { for (y in 10..h step 14) g.drawString("Recents Favourites Contacts Keypad Voicemail Recents Favourites", 1 - y % 5, y) }
            g.clipRect(0, 0, w, h); lines()
            g.setClip(0, h, w, stripH); g.translate(0, h); g.scale(stripScale.toDouble(), stripScale.toDouble()); lines()
        }
        g.dispose()
        for (y in 0 until h + stripH) for (x in 0 until w) {
            val i = (y * w + x) * 4
            val p = picture.getRGB(x, y)
            for (c in 0..3) bytes[i + c] = (p ushr (8 * c)).toByte()
        }
        return bytes
    }

    /** [uniforms] at [scale] over [page], as premultiplied ARGB; with its quarter-scale strip if [wide]. */
    private fun render(effect: RuntimeEffect, uniforms: GlassUniforms, scale: Float, constants: Set<String>, page: Page = Page.Busy, wide: Boolean = true): IntArray {
        val scaled = uniforms.scaledBy(scale)
        val w = ceil(scaled.width + scaled.pad * 2f).toInt()
        val h = ceil(scaled.height + scaled.pad * 2f).toInt()
        val stripH = ceil(h * scaled.wideScale).toInt()
        val u = scaled.copy(wideStrip = if (wide) h.toFloat() else 0f, backdrop = floatArrayOf(0f, 0f, w.toFloat(), h.toFloat()))
        val content = Image.makeRaster(ImageInfo(w, h + stripH, ColorType.BGRA_8888, ColorAlphaType.PREMUL), pageOf(page, w, h, stripH, scaled.wideScale), w * 4)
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
