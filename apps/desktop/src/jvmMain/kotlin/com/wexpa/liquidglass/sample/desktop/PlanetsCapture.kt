@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.wexpa.liquidglass.sample.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.FrameRecomposer
import androidx.compose.ui.scene.ComposeScene
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.GlassStyle
import com.wexpa.liquidglass.LiquidGlassTheme
import com.wexpa.liquidglass.glassEffect
import com.wexpa.liquidglass.sample.LocalPlanetPictures
import com.wexpa.liquidglass.sample.Planet
import com.wexpa.liquidglass.sample.PlanetsApp
import com.wexpa.liquidglass.sample.PlanetsState
import com.wexpa.liquidglass.sample.PlanetsTab
import com.wexpa.liquidglass.sample.planetGround
import com.wexpa.liquidglass.sample.rememberPlanetPicture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.IRect
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.Surface
import org.jetbrains.skiko.SkiaLayer
import org.jetbrains.skiko.SkikoRenderDelegate
import java.awt.Dimension
import java.io.File
import javax.swing.JFrame
import javax.swing.SwingUtilities

/**
 * Pictures of the planets app drawn on the GPU outside the desktop, for review and for contrast measurement: a page
 * takes a fraction of a second here and minutes on the CPU raster of the UI tests. Each picture comes with the
 * bounds of its texts (`<name>.csv`), so contrast can be read at the text itself.
 *
 * `:desktop:planetsCapture -Patlas.planets.out=<dir> -Patlas.planets.set=stills,rtl,contrast,motion,readme,clarity,clips` (any of them, or one
 * clip of PlanetsClips.kt by its name, as `clip-menu`)
 */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    try {
        val stage = CaptureStage(out)
        for (set in args.getOrElse(1) { "stills" }.split(',')) when (set) {
            "contrast" -> contrast(stage)
            "motion" -> motion(stage)
            "stills" -> stills(stage)
            "rtl" -> rightToLeft(stage)
            "readme" -> readme(stage)
            "clarity" -> clarityPictures(stage)
            "clips" -> planetsClips.forEach { stage.play(it.key) }
            else -> stage.play(set.removePrefix("clip-"))
        }
        kotlin.system.exitProcess(0)
    } catch (e: Throwable) {
        e.printStackTrace()
        kotlin.system.exitProcess(1)
    }
}

/** Every page, sheet, menu and dialog, on a phone and in a wide window, in both themes. */
private fun screens(stage: CaptureStage, rtl: Boolean = false) {
    val side = if (rtl) "rtl-" else ""
    for (dark in listOf(true, false)) {
        val theme = if (dark) "dark" else "light"
        stage.app(390, 844, 2f, dark, rtl = rtl) {
            save("${side}phone-$theme")
            state.toggleSaved(Planet.Jupiter); state.toggleSaved(Planet.Saturn); state.toggleSaved(Planet.Neptune)
            state.sheet = true; run(60); save("${side}phone-$theme-sheet")
            state.sheetMoons = true; run(60); save("${side}phone-$theme-sheet-moons")
            state.sheet = false; state.tab = PlanetsTab.Moons; run(60); save("${side}phone-$theme-moons")
            tap("settings"); run(60); save("${side}phone-$theme-menu")
            tap(text = "Clear saved planets"); run(60); save("${side}phone-$theme-dialog")
            tap(text = "Cancel"); state.tab = PlanetsTab.Saved; run(60); save("${side}phone-$theme-saved")
            state.saved.clear(); run(30); save("${side}phone-$theme-saved-empty")
            state.tab = PlanetsTab.Planets; state.searching = true; state.query = "o"; run(60); save("${side}phone-$theme-search")
        }
        stage.app(1200, 750, 1.5f, dark, rtl = rtl) {
            save("${side}wide-$theme")
            state.tab = PlanetsTab.Moons; run(60); save("${side}wide-$theme-moons")
            tap(text = "Oberon"); run(60); save("${side}wide-$theme-sheet")
        }
    }
}

/** The same in right-to-left, and what a hand does there: the lens held on the second tab from the right, and the menu in a wide window. */
private fun rightToLeft(stage: CaptureStage) {
    screens(stage, rtl = true)
    stage.app(390, 844, 2f, true, Planet.Neptune, rtl = true) {
        val bar = bounds("tab-bar"); val y = bar.center.y
        pointer(PointerEventType.Press, Offset(bar.right - bar.width * .12f, y), true); run(40)
        repeat(24) { i -> pointer(PointerEventType.Move, Offset(bar.right - bar.width * (.12f + .254f * (i + 1) / 24f), y), true); run(1) }
        run(40); save("rtl-phone-dark-held")
        pointer(PointerEventType.Release, Offset(bar.right - bar.width * .374f, y), false)
    }
    stage.app(1200, 750, 1.5f, true, rtl = true) {
        state.tab = PlanetsTab.Moons; run(60); tap("settings"); run(60); save("rtl-wide-dark-menu")
    }
    stage.app(844, 390, 2f, true, rtl = true) { save("rtl-landscape-dark") }
    stage.app(390, 844, 2f, false, Planet.Saturn, 1.3f, rtl = true) { save("rtl-phone-light-saturn-font13") }
}

private fun stills(stage: CaptureStage) {
    screens(stage)
    stage.app(844, 390, 2f, true) { save("landscape-dark") }
    stage.app(844, 390, 2f, false, Planet.Saturn, 1.3f) { save("landscape-light-saturn-font13") }
    stage.app(844, 390, 2f, true, fontScale = 2f) {
        save("landscape-dark-font20")
        pointer(PointerEventType.Press, Offset(120f, 600f), true)
        repeat(10) { i -> pointer(PointerEventType.Move, Offset(120f, 600f - 55f * (i + 1)), true); run(1) }
        pointer(PointerEventType.Release, Offset(120f, 50f), false)
        run(60); save("landscape-dark-font20-end")
    }
    stage.app(360, 640, 2f, true, Planet.Earth) { save("small-dark-earth") }
    stage.app(390, 844, 2f, false, Planet.Mercury, 1.3f) { save("phone-light-mercury-font13") }
    stage.app(360, 740, 2f, true, Planet.Mercury, 2f) {
        save("small-dark-mercury-font20")
        state.sheet = true; run(60); save("small-dark-sheet-font20")
        state.sheet = false; state.tab = PlanetsTab.Moons; run(60); save("small-dark-moons-font20")
    }
    stage.app(800, 1280, 1.5f, false, Planet.Neptune) { save("tablet-light-neptune") }
    stage.app(390, 844, 2f, true, Planet.Neptune) { save("phone-dark-neptune") }
    stage.app(390, 844, 2f, false, Planet.Uranus) { save("phone-light-uranus") }
    stage.app(1920, 1080, 1f, true, Planet.Saturn) { save("full-hd-dark-saturn") }
}

/** The pictures of the README, the social card and the frames of the tab bar's animation. */
private fun readme(stage: CaptureStage) {
    stage.app(1200, 750, 1.5f, true) { save("planets-wide") }
    stage.app(390, 844, 2f, true) { save("planets-jupiter-dark") }
    stage.app(390, 844, 2f, true, Planet.Neptune) {
        val bar = bounds("tab-bar")
        // Held on the second tab, whose icon and name the lens enlarges.
        val y = bar.center.y
        pointer(PointerEventType.Press, Offset(bar.left + bar.width * .12f, y), true); run(40)
        repeat(24) { i -> pointer(PointerEventType.Move, Offset(bar.left + bar.width * (.12f + .254f * (i + 1) / 24f), y), true); run(1) }
        run(40); save("planets-neptune-held")
        pointer(PointerEventType.Release, Offset(bar.left + bar.width * .374f, y), false)
    }
    stage.app(390, 844, 2f, false, Planet.Uranus) { save("planets-uranus-light") }
    stage.app(390, 844, 2f, true, Planet.Saturn) { state.sheet = true; run(60); save("planets-sheet-dark") }
    stage.app(390, 844, 2f, false) {
        state.tab = PlanetsTab.Moons; run(60); save("planets-moons-light")
    }
    stage.show(1280, 640, 1f, true, Planet.Jupiter, content = { SocialCard() }) { save("social-card") }
    stage.app(390, 844, 2f, true, Planet.Neptune) { barGestures() }
}

/** A tap, a hold that travels, and a throw against the bar's end, every frame of 1/60 s. */
private fun Capture.barGestures() {
    val bar = bounds("tab-bar")
    val y = bar.center.y
    // The three tabs share the bar without its round button.
    val tabs = bar.width - bar.height * 1.13f
    fun x(tab: Float) = bar.left + tabs * (tab + .5f) / 3f
    var at = x(0f)
    fun press(tab: Float) { at = x(tab); pointer(PointerEventType.Press, Offset(at, y), true) }
    fun drag(to: Float, frames: Int) {
        val from = at
        repeat(frames) { i ->
            val t = (i + 1f) / frames
            at = from + (x(to) - from) * t * t * (3 - 2 * t)
            pointer(PointerEventType.Move, Offset(at, y), true); run(1, "bar")
        }
    }
    fun lift() = pointer(PointerEventType.Release, Offset(at, y), false)
    run(20, "bar")
    press(2f); run(5, "bar"); lift(); run(55, "bar")
    press(2f); run(40, "bar"); drag(0f, 70); run(20, "bar"); drag(1f, 40); run(16, "bar"); lift(); run(50, "bar")
    press(1f); run(20, "bar"); drag(.1f, 24); run(6, "bar")
    // A throw is let go at speed, so it does not slow down towards its end.
    val from = at
    repeat(8) { i -> at = from + (x(1.9f) - from) * (i + 1) / 8f; pointer(PointerEventType.Move, Offset(at, y), true); run(1, "bar") }
    lift(); run(75, "bar")
    press(0f); run(5, "bar"); lift(); run(50, "bar")
}

/** Every place with text of its own, for each planet in both themes: each brings another picture and accent behind the glass. */
private fun contrast(stage: CaptureStage) {
    for (dark in listOf(true, false)) for (planet in Planet.entries) {
        val name = "${planet.name.lowercase()}-${if (dark) "dark" else "light"}"
        stage.app(390, 844, 2f, dark, planet) {
            save("contrast-page-$name")
            state.sheet = true; run(60); save("contrast-sheet-$name", "sheet")
            state.sheetMoons = true; run(60); save("contrast-sheetmoons-$name", "sheet")
            state.sheet = false; state.query = "o"; state.searching = true; run(60); save("contrast-search-$name", "search-panel")
            state.closeSearch(); state.tab = PlanetsTab.Moons; run(60); save("contrast-moons-$name")
            state.tab = PlanetsTab.Saved; run(60); save("contrast-saved-$name")
        }
        stage.app(1200, 750, 2f, dark, planet) {
            save("contrast-wide-$name")
            state.sheet = true; run(60); save("contrast-widesheet-$name", "sheet")
        }
    }
}

/** Every frame of a swipe by finger, a fling and a theme change each way, on the page and on a list. */
private fun motion(stage: CaptureStage) {
    for ((name, w, h, rtl) in listOf(listOf("wide", 1200, 750, false), listOf("rtl", 390, 844, true), listOf("rtl-wide", 1200, 750, true)))
        stage.app(w as Int, h as Int, 1f, name != "rtl", rtl = rtl as Boolean) {
            save("rest-$name")
            val x = w / 2f
            pointer(PointerEventType.Press, Offset(x, 300f), true)
            repeat(20) { i -> pointer(PointerEventType.Move, Offset(x + (if (rtl) 1 else -1) * w * .02f * (i + 1), 300f), true); run(1, "h-$name") }
            pointer(PointerEventType.Release, Offset(x + (if (rtl) 1 else -1) * w * .4f, 300f), false)
            run(40, "h-$name")
        }
    motionPhone(stage)
}

private fun motionPhone(stage: CaptureStage) = stage.app(390, 844, 1f, true) {
    var y = 400f
    pointer(PointerEventType.Press, Offset(330f, y), true)
    repeat(24) { i -> pointer(PointerEventType.Move, Offset(330f - 11f * (i + 1), y), true); run(1, "a-swipe") }
    pointer(PointerEventType.Release, Offset(66f, y), false)
    run(40, "a-swipe")
    state.darkChoice = false; run(20, "b-to-light")
    state.darkChoice = true; run(20, "c-to-dark")
    state.tab = PlanetsTab.Moons; run(8, "d-moons")
    state.darkChoice = false; run(20, "e-moons-to-light")
    state.tab = PlanetsTab.Planets; run(8, "f-back")
    y = 420f
    pointer(PointerEventType.Press, Offset(80f, y), true)
    repeat(6) { i -> pointer(PointerEventType.Move, Offset(80f + 40f * (i + 1), y), true); run(1, "g-fling-back") }
    pointer(PointerEventType.Release, Offset(320f, y), false)
    run(40, "g-fling-back")
}

internal class Capture(private val stage: CaptureStage, private val scene: ImageComposeScene, val state: PlanetsState) {
    lateinit var pager: PagerState
    /** Where the finger of a clip is. */
    var at = Offset.Zero
    private var frame = 0

    /** Draws [count] frames of 1/60 s; with [record], writes each one. */
    fun run(count: Int, record: String? = null) = repeat(count) {
        val bitmap = stage.draw()
        if (record != null) stage.write(bitmap, "%s-%04d".format(java.util.Locale.ROOT, record, frame))
        bitmap.close()
        frame++
        // The pictures load on real threads while the frames run on a virtual clock.
        Thread.sleep(if (record == null) 4 else 1)
    }

    /** Writes the picture and the texts in it: those inside [within] when something lies over the page. */
    fun save(name: String, within: String? = null) {
        val bitmap = stage.draw()
        stage.write(bitmap, name)
        bitmap.close()
        val rows = onSwing { texts(within) }
        File(stage.out, "$name.csv").writeText("tag,text,left,top,right,bottom,ink,alpha\n" + rows.joinToString("\n"))
        println("PLANETS saved $name")
    }

    private fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }

    private fun nodes(): List<SemanticsNode> = scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.all() }

    private fun texts(within: String?): List<String> = nodes().let { all ->
        if (within == null) all else all.first { it.config.getOrNull(SemanticsProperties.TestTag) == within }.all()
    }.mapNotNull { node ->
        val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") ?: return@mapNotNull null
        val b = node.boundsInRoot
        "${node.config.getOrNull(SemanticsProperties.TestTag) ?: ""},\"${text.replace("\"", "'")}\",${b.left},${b.top},${b.right},${b.bottom},${ink(node)}"
    }

    /** The colour a text is written in, as `RRGGBB,alpha`; empty where the text does not say. */
    private fun ink(node: SemanticsNode): String {
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val color = layouts.firstOrNull()?.layoutInput?.style?.color?.takeIf { it.isSpecified } ?: return ","
        return "%06X,%.3f".format(java.util.Locale.ROOT, color.toArgb() and 0xFFFFFF, color.alpha)
    }

    fun bounds(tag: String) = onSwing { nodes().first { it.config.getOrNull(SemanticsProperties.TestTag) == tag }.boundsInRoot }

    fun text(text: String) = onSwing { nodes().first { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true }.boundsInRoot }

    fun tap(tag: String? = null, text: String? = null) {
        val at = onSwing {
            nodes().first { n ->
                if (tag != null) n.config.getOrNull(SemanticsProperties.TestTag) == tag
                else n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
            }.boundsInRoot.center
        }
        pointer(PointerEventType.Press, at, true); run(4)
        pointer(PointerEventType.Release, at, false); run(4)
    }

    fun pointer(type: PointerEventType, at: Offset, down: Boolean) = SwingUtilities.invokeAndWait {
        stage.finger(at, down)
        scene.sendPointerEvent(type, listOf(ComposeScenePointer(PointerId(1), at, down, PointerType.Touch)), timeMillis = stage.nanos / 1_000_000)
    }
}

private fun <T> onSwing(block: () -> T): T {
    var result: Result<T>? = null
    SwingUtilities.invokeAndWait { result = runCatching(block) }
    return result!!.getOrThrow()
}

/** An off-screen GPU surface that never takes focus, as the phone replay's. */
internal class CaptureStage(val out: File) {
    var nanos = 0L
    private val pictures = resourcePlanetPictures()
    private var draw: ((Surface) -> Unit)? = null
    private var width = 0
    private var height = 0
    private var captured: Bitmap? = null
    /** Draws the finger as a soft disc, so that a clip shows what the glass answers to; its diameter in px, 0 for none. */
    var fingerSize = 0f
    /** The part of the picture that [write] keeps, in px; all of it when null. */
    var crop: IRect? = null
    private var fingerAt = Offset.Zero
    private var fingerDown = false
    private var fingerShown = 0f

    fun finger(at: Offset, down: Boolean) { fingerAt = at; fingerDown = down }

    private fun drawFinger(canvas: Canvas) {
        fingerShown = (fingerShown + if (fingerDown) .25f else -.1f).coerceIn(0f, 1f)
        if (fingerSize <= 0f || fingerShown <= 0f) return
        val radius = fingerSize / 2f * (1.25f - .25f * fingerShown)
        Paint().use { paint ->
            paint.isAntiAlias = true
            paint.color = org.jetbrains.skia.Color.makeARGB((92 * fingerShown).toInt(), 255, 255, 255)
            canvas.drawCircle(fingerAt.x, fingerAt.y, radius, paint)
            paint.mode = PaintMode.STROKE; paint.strokeWidth = fingerSize * .035f
            paint.color = org.jetbrains.skia.Color.makeARGB((110 * fingerShown).toInt(), 0, 0, 0)
            canvas.drawCircle(fingerAt.x, fingerAt.y, radius, paint)
        }
    }
    private val layer = SkiaLayer()

    init {
        SwingUtilities.invokeAndWait {
            layer.renderDelegate = object : SkikoRenderDelegate {
                override fun onRender(canvas: Canvas, width: Int, height: Int, nanoTime: Long) {
                    val content = draw ?: return
                    val info = ImageInfo.makeN32Premul(this@CaptureStage.width, this@CaptureStage.height)
                    Surface.makeRenderTarget(checkNotNull(gpuContext(layer)) { "No GPU context" }, false, info).use { surface ->
                        surface.canvas.clear(org.jetbrains.skia.Color.BLACK)
                        content(surface)
                        drawFinger(surface.canvas)
                        captured = Bitmap().apply { allocPixels(info); check(surface.readPixels(this, 0, 0)) { "GPU readback failed" } }
                    }
                }
            }
            JFrame("Planets capture").apply {
                contentPane.add(layer)
                isUndecorated = true
                focusableWindowState = false
                isAutoRequestFocus = false
                type = java.awt.Window.Type.UTILITY
                layer.preferredSize = Dimension(200, 200)
                pack()
                setLocation(-8000, -8000)
                isVisible = true
            }
        }
        Thread.sleep(500)
        println("PLANETS renderer ${layer.renderApi}")
    }

    fun draw(): Bitmap {
        SwingUtilities.invokeAndWait { nanos += 16_666_667; layer.renderImmediately() }
        return checkNotNull(captured) { "No frame" }.also { captured = null }
    }

    fun write(bitmap: Bitmap, name: String) {
        val part = crop?.let { Bitmap().apply { check(bitmap.extractSubset(this, it)) { "Crop outside the picture" } } }
        org.jetbrains.skia.Image.makeFromBitmap(part ?: bitmap).use { image ->
            File(out, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
        part?.close()
    }

    /** The app at [w] x [h] dp, settled and with its pictures loaded, for [block] to drive. */
    fun app(w: Int, h: Int, density: Float, dark: Boolean, planet: Planet = Planet.Jupiter, fontScale: Float = 1f, rtl: Boolean = false, block: Capture.() -> Unit) {
        val state = PlanetsState(darkChoice = dark)
        lateinit var pager: PagerState
        show(w, h, density, dark, planet, fontScale, rtl, state, {
            pager = rememberPagerState(planet.ordinal) { Planet.entries.size }
            PlanetsApp(state, pager, onSwitchScreen = {})
        }) {
            this.pager = pager
            block()
        }
    }

    /** [content] at [w] x [h] dp, settled and with [planet]'s pictures loaded, for [block] to drive. */
    fun show(w: Int, h: Int, density: Float, dark: Boolean, planet: Planet, fontScale: Float = 1f, rtl: Boolean = false,
             state: PlanetsState = PlanetsState(darkChoice = dark), content: @Composable () -> Unit, block: Capture.() -> Unit) {
        width = (w * density).toInt(); height = (h * density).toInt()
        lateinit var scene: ImageComposeScene
        val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        SwingUtilities.invokeAndWait {
            scene = ImageComposeScene(width, height, Density(density, fontScale), direction, Dispatchers.Swing) {
                CompositionLocalProvider(LocalPlanetPictures provides pictures, content = content)
            }
            // ImageComposeScene draws into a CPU raster. Reuse its scene and frame clock on the GPU canvas.
            val inner = ImageComposeScene::class.java.getDeclaredField("scene").apply { isAccessible = true }.get(scene) as ComposeScene
            val recomposer = ImageComposeScene::class.java.getDeclaredField("frameRecomposer").apply { isAccessible = true }.get(scene) as FrameRecomposer
            draw = { surface ->
                recomposer.performFrame(nanos)
                inner.measureAndLayout()
                inner.draw(surface.canvas.asComposeCanvas())
            }
        }
        val capture = Capture(this, scene, state)
        capture.run(1)
        val needed = listOf(planet.picture(dark), planet.smallPicture(!dark))
        val until = System.nanoTime() + 20_000_000_000
        while (onSwing { needed.any { pictures.cached(it) == null } } && System.nanoTime() < until) capture.run(1)
        capture.run(40)
        capture.block()
        SwingUtilities.invokeAndWait { draw = null; scene.close() }
    }
}

/** The repository's social preview, 1280 x 640. */
@Composable
private fun SocialCard() {
    val ground = planetGround(true)
    LiquidGlassTheme(dark = true, background = ground) {
        Box(Modifier.fillMaxSize().background(ground).clipToBounds()) {
            val picture = rememberPlanetPicture(Planet.Jupiter.picture(true))
            if (picture != null) Image(picture, null, Modifier.requiredSize(860.dp).align(Alignment.Center).offset(x = 380.dp, y = 60.dp))
            // Atlas Studio's magnifier at 1.8 times, over the planet's edge.
            val lens = GlassStyle.clearLens(1.4f).copy(specular = .55f, bevel = 2.dp, heldMagnification = 1f - 1f / 1.8f)
            Box(Modifier.offset(560.dp, 150.dp).size(300.dp).glassEffect(Glass(lens), CircleShape))
            Column(Modifier.align(Alignment.CenterStart).padding(start = 72.dp)) {
                val white = TextStyle(Color.White)
                BasicText("LiquidGlass", style = white.copy(fontSize = 88.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp))
                BasicText("Liquid Glass for every stack,\nmeasured against iOS.", Modifier.padding(top = 12.dp), style = white.copy(fontSize = 36.sp, lineHeight = 48.sp))
                BasicText("liquidglass.shayxo.dev", Modifier.padding(top = 40.dp), style = white.copy(color = Planet.Jupiter.accent(true), fontSize = 26.sp, fontWeight = FontWeight.SemiBold))
            }
        }
    }
}
