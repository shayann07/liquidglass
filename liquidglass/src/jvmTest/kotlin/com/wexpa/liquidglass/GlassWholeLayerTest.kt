package com.wexpa.liquidglass

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A panel's layer is recorded whole however the panel is clipped (#78), so its size, and with it the program Skia links for
 * it, cannot change while a selector slides over the bar it draws again. Uses the production filter with a shader that looks
 * for the layer's own corners: a corner that was not recorded reads as transparent.
 */
class GlassWholeLayerTest {
    private val w = 120
    private val h = 40
    private val strip = 10

    private fun cornersSeen(clip: Rect, extent: Float): Boolean {
        val source = """
            uniform shader content;
            uniform shader wideContent;
            uniform shader wholeLayer;
            half4 main(float2 p) {
                half a = min(min(content.eval(float2(0.5, 0.5)).a, content.eval(float2($w.0 - 0.5, 0.5)).a),
                    min(content.eval(float2(0.5, ${h + strip}.0 - 0.5)).a, content.eval(float2($w.0 - 0.5, ${h + strip}.0 - 0.5)).a));
                return half4(a, wideContent.eval(p).a, 1.0, 1.0);
            }
        """.trimIndent()
        return RuntimeEffect.makeForShader(source).use { effect ->
            glassWideInputFilter(RuntimeShaderBuilder(effect), h.toFloat(), 0.25f, null, extent = extent).use { filter ->
                Surface.makeRasterN32Premul(w, h).use { surface ->
                    val canvas = surface.canvas
                    canvas.clear(0)
                    canvas.clipRect(clip)
                    Paint().use { paint ->
                        paint.imageFilter = filter
                        // With bounds, as Compose saves the layer of a node that has a render effect.
                        canvas.saveLayer(0f, 0f, w.toFloat(), (h + strip).toFloat(), paint)
                    }
                    Paint().use { it.color = -1; canvas.drawRect(Rect.makeWH(w.toFloat(), (h + strip).toFloat()), it) }
                    canvas.restore()
                    Bitmap().use { bitmap ->
                        bitmap.allocPixels(ImageInfo.makeN32Premul(w, h))
                        check(surface.readPixels(bitmap, 0, 0))
                        val color = bitmap.getColor(((clip.left + clip.right) / 2f).toInt(), ((clip.top + clip.bottom) / 2f).toInt())
                        assertEquals(0xFF, color and 0xFF, "nothing was drawn in $clip")
                        color ushr 16 and 0xFF == 0xFF
                    }
                }
            }
        }
    }

    /** Every width and height a clip can leave of it, from each side. */
    private val clips: List<Rect> =
        (1 until w).flatMap { listOf(Rect.makeLTRB(0f, 0f, it.toFloat(), h.toFloat()), Rect.makeLTRB(it.toFloat(), 0f, w.toFloat(), h.toFloat())) } +
            (1 until h).flatMap { listOf(Rect.makeLTRB(0f, 0f, w.toFloat(), it.toFloat()), Rect.makeLTRB(0f, it.toFloat(), w.toFloat(), h.toFloat())) }

    @Test
    fun theWholeLayerIsRecordedUnderEveryClip() {
        val cut = clips.filterNot { cornersSeen(it, extent = 128f) }
        assertEquals(emptyList(), cut, "${cut.size} of ${clips.size} clips cut the recorded layer")
    }

    /** The check has to see a cut layer: without the request Skia records what the clip needs. */
    @Test
    fun withoutTheRequestAClipCutsTheLayer() {
        assertEquals(false, cornersSeen(Rect.makeLTRB(40f, 0f, 80f, h.toFloat()), extent = 0f))
    }

    /** A panel longer than a texture may be keeps to what shows. */
    @Test
    fun aPanelOverTheTextureLimitIsNotRecordedWhole() {
        assertEquals(false, cornersSeen(Rect.makeLTRB(40f, 0f, 80f, h.toFloat()), extent = WHOLE_LAYER_LIMIT + 1f))
    }
}
