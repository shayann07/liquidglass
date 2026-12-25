@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.wexpa.liquidglass.sample.desktop

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.wexpa.liquidglass.sample.LocalPlanetPictures
import com.wexpa.liquidglass.sample.Planet
import com.wexpa.liquidglass.sample.PlanetsApp
import com.wexpa.liquidglass.sample.PlanetsState
import com.wexpa.liquidglass.sample.PlanetsTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.DirectContext
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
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
 * `:desktop:planetsCapture -Patlas.planets.out=<dir> -Patlas.planets.set=stills,contrast,motion` (any of them)
 */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    try {
        val stage = CaptureStage(out)
        for (set in args.getOrElse(1) { "stills" }.split(',')) when (set) {
            "contrast" -> contrast(stage)
            "motion" -> motion(stage)
            "stills" -> stills(stage)
            "probe" -> stage.probe()
            else -> error("Unknown set $set")
        }
        kotlin.system.exitProcess(0)
    } catch (e: Throwable) {
        e.printStackTrace()
        kotlin.system.exitProcess(1)
    }
}

private fun stills(stage: CaptureStage) {
    for (dark in listOf(true, false)) {
        val theme = if (dark) "dark" else "light"
        stage.app(390, 844, 2f, dark) {
            save("phone-$theme")
            state.toggleSaved(Planet.Jupiter); state.toggleSaved(Planet.Saturn); state.toggleSaved(Planet.Neptune)
            state.sheet = true; run(60); save("phone-$theme-sheet")
            state.sheetMoons = true; run(60); save("phone-$theme-sheet-moons")
            state.sheet = false; state.tab = PlanetsTab.Moons; run(60); save("phone-$theme-moons")
            tap("settings"); run(60); save("phone-$theme-menu")
            tap(text = "Clear saved planets"); run(60); save("phone-$theme-dialog")
            tap(text = "Cancel"); state.tab = PlanetsTab.Saved; run(60); save("phone-$theme-saved")
            state.saved.clear(); run(30); save("phone-$theme-saved-empty")
            state.tab = PlanetsTab.Planets; state.searching = true; state.query = "o"; run(60); save("phone-$theme-search")
        }
        stage.app(1200, 750, 1.5f, dark) {
            save("wide-$theme")
            state.tab = PlanetsTab.Moons; run(60); save("wide-$theme-moons")
            tap(text = "Oberon"); run(60); save("wide-$theme-sheet")
        }
    }
    stage.app(844, 390, 2f, true) { save("landscape-dark") }
    stage.app(844, 390, 2f, false, Planet.Saturn, 1.3f) { save("landscape-light-saturn-font13") }
    stage.app(844, 390, 2f, true, fontScale = 2f) { save("landscape-dark-font20") }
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
    private var frame = 0

    /** Draws [count] frames of 1/60 s; with [record], writes each one. */
    fun run(count: Int, record: String? = null) = repeat(count) {
        val bitmap = stage.draw()
        if (record != null) stage.write(bitmap, "%s-%04d".format(record, frame))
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
    private val layer = SkiaLayer()

    init {
        SwingUtilities.invokeAndWait {
            layer.renderDelegate = object : SkikoRenderDelegate {
                override fun onRender(canvas: Canvas, width: Int, height: Int, nanoTime: Long) {
                    val content = draw ?: return
                    val info = ImageInfo.makeN32Premul(this@CaptureStage.width, this@CaptureStage.height)
                    Surface.makeRenderTarget(checkNotNull(gpuContext(layer)) { "No GPU context" }, false, info).use { surface ->
                        surface.canvas.clear(Color.BLACK)
                        content(surface)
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

    fun write(bitmap: Bitmap, name: String) = Image.makeFromBitmap(bitmap).use { image ->
        File(out, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    fun scene(w: Int, h: Int, dark: Boolean, content: @androidx.compose.runtime.Composable () -> Unit, block: ((Int) -> Unit) -> Unit) {
        width = w * 2; height = h * 2
        lateinit var scene: ImageComposeScene
        SwingUtilities.invokeAndWait {
            scene = ImageComposeScene(width, height, Density(2f), LayoutDirection.Ltr, Dispatchers.Swing) {
                androidx.compose.material3.MaterialTheme(if (dark) androidx.compose.material3.darkColorScheme() else androidx.compose.material3.lightColorScheme(), content = content)
            }
            val inner = ImageComposeScene::class.java.getDeclaredField("scene").apply { isAccessible = true }.get(scene) as ComposeScene
            val recomposer = ImageComposeScene::class.java.getDeclaredField("frameRecomposer").apply { isAccessible = true }.get(scene) as FrameRecomposer
            draw = { surface -> recomposer.performFrame(nanos); inner.measureAndLayout(); inner.draw(surface.canvas.asComposeCanvas()) }
        }
        block { n -> repeat(n) { draw().close(); Thread.sleep(2) } }
        SwingUtilities.invokeAndWait { draw = null; scene.close() }
    }

    /** The app at [w] x [h] dp, settled and with its pictures loaded, for [block] to drive. */
    fun app(w: Int, h: Int, density: Float, dark: Boolean, planet: Planet = Planet.Jupiter, fontScale: Float = 1f, rtl: Boolean = false, block: Capture.() -> Unit) {
        width = (w * density).toInt(); height = (h * density).toInt()
        lateinit var scene: ImageComposeScene
        val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        val state = PlanetsState(darkChoice = dark)
        lateinit var pager: PagerState
        SwingUtilities.invokeAndWait {
            scene = ImageComposeScene(width, height, Density(density, fontScale), direction, Dispatchers.Swing) {
                CompositionLocalProvider(LocalPlanetPictures provides pictures) {
                    pager = rememberPagerState(planet.ordinal) { Planet.entries.size }
                    PlanetsApp(state, pager, onSwitchScreen = {})
                }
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
        capture.pager = pager
        val needed = listOf(planet.picture(dark), planet.smallPicture(!dark))
        val until = System.nanoTime() + 20_000_000_000
        while (onSwing { needed.any { pictures.cached(it) == null } } && System.nanoTime() < until) capture.run(1)
        capture.run(40)
        capture.block()
        SwingUtilities.invokeAndWait { draw = null; scene.close() }
    }
}

/** The DirectContext behind [layer]'s current redrawer. Skiko does not expose it publicly. */
private fun gpuContext(layer: SkiaLayer): DirectContext? {
    val redrawer = checkNotNull(layer.javaClass.getMethod("getRedrawer\$skiko").invoke(layer)) { "No redrawer" }
    val handler = redrawer.javaClass.getDeclaredField("contextHandler").apply { isAccessible = true }.get(redrawer)
    return generateSequence<Class<*>>(handler.javaClass) { it.superclass }.flatMap { it.declaredFields.asSequence() }
        .first { it.name == "context" }.apply { isAccessible = true }.get(handler) as DirectContext?
}
