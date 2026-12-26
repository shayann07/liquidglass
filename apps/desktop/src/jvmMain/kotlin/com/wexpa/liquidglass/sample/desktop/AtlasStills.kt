@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.wexpa.liquidglass.sample.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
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
import androidx.compose.ui.unit.Density
import com.wexpa.liquidglass.sample.LocalPlanetPictures
import com.wexpa.liquidglass.sample.LoupeScreen
import com.wexpa.liquidglass.sample.Planet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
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
 * Pictures of Atlas Studio drawn on the GPU outside the desktop, with every text's contrast in `texts.csv` and every
 * control smaller than 48 dp in `targets.csv`. The same scene takes most of a minute on the CPU raster of the UI tests.
 *
 * `:desktop:atlasStills -Patlas.stills.out=<dir> -Patlas.stills.pick=<regex of names>`
 */
fun main(args: Array<String>) {
    try {
        AtlasStills(File(args[0]).apply { mkdirs() }, Regex(args.getOrElse(1) { ".*" })).all()
        kotlin.system.exitProcess(0)
    } catch (e: Throwable) {
        e.printStackTrace()
        kotlin.system.exitProcess(1)
    }
}

private class AtlasStills(private val out: File, private val pick: Regex) {
    private val pictures = resourcePlanetPictures()
    private val texts = StringBuilder("render,text,contrast,cut\n")
    private val targets = StringBuilder("render,control,width_dp,height_dp\n")
    private val layer = SkiaLayer()
    private var nanos = 0L
    private var draw: ((Surface) -> Unit)? = null
    private var width = 0
    private var height = 0
    private var captured: Bitmap? = null

    fun all() {
        for (dark in listOf(true, false)) {
            val t = if (dark) "dark" else "light"
            for (planet in Planet.entries) {
                val p = planet.name.lowercase()
                shot("wide-$t-$p", 1200, 750, 1.5f, dark, planet)
                shot("phone-$t-$p", 390, 844, 2f, dark, planet)
                // The card where a reader can drag it: over the planet.
                shot("wide-$t-$p-card", 1200, 750, 1.5f, dark, planet) { drag("glass-note", Offset(width * .48f, -height * .2f)) }
            }
            // The tab bar's selection held under a finger, over what each planet puts behind the bar.
            for (planet in Planet.entries) shot("held-$t-${planet.name.lowercase()}", 390, 844, 2f, dark, planet, moving = true) {
                val bar = bounds("atlas-navigation")
                press(PointerEventType.Press, Offset(bar.left + bar.width / 6f, bar.center.y), true); frames(50)
            }
            for ((scene, s) in listOf(1 to "type", 2 to "lines")) {
                shot("wide-$t-$s", 1200, 750, 1.5f, dark, scene = scene)
                shot("phone-$t-$s", 390, 844, 2f, dark, scene = scene)
                shot("landscape-$t-$s", 800, 360, 2f, dark, scene = scene)
                shot("360-font2-$t-$s", 360, 740, 2f, dark, scene = scene, font = 2f)
            }
            shot("landscape-$t", 800, 360, 2f, dark)
            shot("landscape-font13-$t", 800, 360, 2f, dark, Planet.Venus, font = 1.3f)
            shot("landscape-font2-$t", 800, 360, 2f, dark, Planet.Mars, font = 2f)
            shot("window-$t", 640, 420, 2f, dark, Planet.Saturn)
            shot("tablet-$t", 800, 1280, 1f, dark, Planet.Saturn)
            shot("360-$t", 360, 640, 2f, dark, Planet.Earth)
            shot("360-font13-$t", 360, 740, 2f, dark, Planet.Venus, font = 1.3f)
            shot("360-font2-$t", 360, 740, 2f, dark, Planet.Neptune, font = 2f)
            shot("wide-font13-$t", 1200, 750, 1.5f, dark, Planet.Neptune, font = 1.3f)
            shot("wide-font2-$t", 1200, 750, 1.5f, dark, Planet.Uranus, font = 2f)
            shot("full-hd-$t", 1920, 1080, 1f, dark, Planet.Mars)
            shot("lens-under-card-$t", 390, 844, 2f, dark) { drag("atlas-lens", Offset(0f, height * .2f)); tap("lens-toggle"); tap("lens-toggle"); drag("atlas-lens", Offset(0f, height * .2f)) }
            shot("lens-away-$t", 390, 844, 2f, dark) { tap("lens-toggle") }
        }
        // A swipe, an arrival and a chosen planet, a few frames of each.
        shot("motion", 390, 844, 1f, true, moving = true) {
            press(PointerEventType.Press, Offset(330f, 380f), true)
            repeat(16) { i -> press(PointerEventType.Move, Offset(330f - 14f * (i + 1), 380f), true); frames(1); if (i % 5 == 0) write("motion-a%02d".format(i)) }
            press(PointerEventType.Release, Offset(106f, 380f), false)
            repeat(30) { i -> frames(1); if (i % 5 == 0) write("motion-b%02d".format(i)) }
            tap("theme"); repeat(10) { i -> frames(1); if (i % 3 == 0) write("motion-c%02d".format(i)) }
        }
        File(out, "texts.csv").writeText(texts.toString())
        File(out, "targets.csv").writeText(targets.toString())
    }

    private lateinit var scene: ImageComposeScene

    private fun nodes(): List<SemanticsNode> = scene.semanticsOwners.flatMap { owner ->
        fun under(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::under)
        under(owner.unmergedRootSemanticsNode)
    }

    private fun bounds(tag: String): Rect = onSwing { nodes().first { it.config.getOrNull(SemanticsProperties.TestTag) == tag }.boundsInRoot }

    private fun press(type: PointerEventType, at: Offset, down: Boolean) = SwingUtilities.invokeAndWait {
        scene.sendPointerEvent(type, listOf(ComposeScenePointer(PointerId(1), at, down, PointerType.Touch)), timeMillis = nanos / 1_000_000)
    }

    private fun tap(tag: String) = bounds(tag).center.let { at -> press(PointerEventType.Press, at, true); frames(3); press(PointerEventType.Release, at, false); frames(3) }

    private fun drag(tag: String, by: Offset) {
        val at = bounds(tag).center
        press(PointerEventType.Press, at, true)
        for (i in 1..10) { press(PointerEventType.Move, at + by * (i / 10f), true); frames(1) }
        press(PointerEventType.Release, at + by, false)
        frames(60)
    }

    private fun frames(count: Int) = repeat(count) { frame().close(); Thread.sleep(2) }

    private fun frame(): Bitmap {
        SwingUtilities.invokeAndWait { nanos += 16_666_667; layer.renderImmediately() }
        return checkNotNull(captured) { "No frame" }.also { captured = null }
    }

    private fun write(name: String): Bitmap = frame().also { bitmap ->
        Image.makeFromBitmap(bitmap).use { File(out, "$name.png").writeBytes(it.encodeToData(EncodedImageFormat.PNG)!!.bytes) }
    }

    private fun shot(name: String, w: Int, h: Int, density: Float, dark: Boolean, planet: Planet = Planet.Jupiter, scene: Int = 0,
                     font: Float = 1f, moving: Boolean = false, act: () -> Unit = {}) {
        if (!pick.matches(name)) return
        width = (w * density).toInt(); height = (h * density).toInt()
        SwingUtilities.invokeAndWait {
            this.scene = ImageComposeScene(width, height, Density(density, font), Dispatchers.Swing) {
                CompositionLocalProvider(LocalPlanetPictures provides pictures) {
                    LoupeScreen(reduceMotion = !moving, animateBackdrop = moving, initialScene = scene, startDark = dark, initialPlanet = planet, onSwitchScreen = {})
                }
            }
            // ImageComposeScene draws into a CPU raster. Reuse its scene and frame clock on the GPU canvas.
            val inner = ImageComposeScene::class.java.getDeclaredField("scene").apply { isAccessible = true }.get(this.scene) as ComposeScene
            val recomposer = ImageComposeScene::class.java.getDeclaredField("frameRecomposer").apply { isAccessible = true }.get(this.scene) as FrameRecomposer
            draw = { surface -> recomposer.performFrame(nanos); inner.measureAndLayout(); inner.draw(surface.canvas.asComposeCanvas()) }
        }
        frames(2)
        val until = System.nanoTime() + 20_000_000_000
        while (scene == 0 && onSwing { pictures.cached(planet.picture(dark)) == null } && System.nanoTime() < until) frames(1)
        frames(20)
        act()
        write(name).use { bitmap ->
            val pixels = bitmap.asComposeImageBitmap().toPixelMap()
            onSwing {
                for (t in measureTexts(nodes(), pixels)) texts.append("$name,\"${t.text}\",${t.contrast},${t.cut}\n")
                for (n in nodes()) if (n.config.getOrNull(SemanticsActions.OnClick) != null) {
                    val s = n.touchBoundsInRoot.size / density
                    if (minOf(s.width, s.height) < 47.9f) targets.append("$name,${n.config.getOrNull(SemanticsProperties.TestTag)},${s.width},${s.height}\n")
                }
            }
        }
        SwingUtilities.invokeAndWait { draw = null; this.scene.close() }
        println("ATLAS_STILL $name")
    }

    init {
        SwingUtilities.invokeAndWait {
            layer.renderDelegate = object : SkikoRenderDelegate {
                override fun onRender(canvas: Canvas, width: Int, height: Int, nanoTime: Long) {
                    val content = draw ?: return
                    val info = ImageInfo.makeN32Premul(this@AtlasStills.width, this@AtlasStills.height)
                    Surface.makeRenderTarget(checkNotNull(gpu()) { "No GPU context" }, false, info).use { surface ->
                        content(surface)
                        captured = Bitmap().apply { allocPixels(info); check(surface.readPixels(this, 0, 0)) { "GPU readback failed" } }
                    }
                }
            }
            JFrame("Atlas stills").apply {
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
        println("ATLAS_STILLS renderer ${layer.renderApi}")
    }

    /** The DirectContext behind the layer's current redrawer. Skiko does not expose it publicly. */
    private fun gpu(): DirectContext? {
        val redrawer = checkNotNull(layer.javaClass.getMethod("getRedrawer\$skiko").invoke(layer)) { "No redrawer" }
        val handler = redrawer.javaClass.getDeclaredField("contextHandler").apply { isAccessible = true }.get(redrawer)
        return generateSequence<Class<*>>(handler.javaClass) { it.superclass }.flatMap { it.declaredFields.asSequence() }
            .first { it.name == "context" }.apply { isAccessible = true }.get(handler) as DirectContext?
    }

    private fun <T> onSwing(block: () -> T): T {
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }
}
