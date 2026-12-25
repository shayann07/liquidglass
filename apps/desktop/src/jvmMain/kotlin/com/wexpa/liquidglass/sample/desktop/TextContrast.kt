package com.wexpa.liquidglass.sample.desktop

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextPainter
import kotlin.math.abs
import kotlin.math.roundToInt

/** One text of a render: its contrast against the page or glass round its letters, and whether any of it is cut off. */
internal class TextOnRender(val text: String, val contrast: Float, val cut: Boolean, val bounds: Rect)

/**
 * Every text in [nodes] measured on [pixels], a render of them. The ink is the text's own colour, because a letter's
 * pixels are antialiased; the ground is the pixels one to four from a letter, and the contrast is that of the 2 %
 * least readable of them, so that one bright star beside a word is no loss.
 */
internal fun measureTexts(nodes: List<SemanticsNode>, pixels: PixelMap): List<TextOnRender> = nodes.mapNotNull { node ->
    val layouts = ArrayList<TextLayoutResult>()
    node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
    val layout = layouts.firstOrNull() ?: return@mapNotNull null
    val text = layout.layoutInput.text.text
    val (w, h) = layout.size.width to layout.size.height
    if (w < 1 || h < 1) return@mapNotNull null
    // The letters are looked for from the node's corner: padding inside the node would shift them onto their own ink.
    check(abs(node.size.width - w) <= 1 && abs(node.size.height - h) <= 1) { "'$text' does not fill its node: ${node.size} for ${layout.size}" }
    val mask = ImageBitmap(w, h).also { TextPainter.paint(Canvas(it), layout) }.toPixelMap()
    fun covered(x: Int, y: Int, reach: Int): Boolean {
        for (j in maxOf(0, y - reach)..minOf(h - 1, y + reach)) for (i in maxOf(0, x - reach)..minOf(w - 1, x + reach))
            if (mask[i, j].alpha > .02f) return true
        return false
    }
    val at = node.positionInRoot
    val ink: Color = layout.layoutInput.style.color
    val ratios = ArrayList<Float>()
    for (y in 0 until h) for (x in 0 until w) {
        val px = (at.x + x).roundToInt()
        val py = (at.y + y).roundToInt()
        if (px !in 0 until pixels.width || py !in 0 until pixels.height || covered(x, y, 1) || !covered(x, y, 4)) continue
        val ground = pixels[px, py]
        val a = ink.compositeOver(ground).luminance() + .05f
        val b = ground.luminance() + .05f
        ratios += maxOf(a, b) / minOf(a, b)
    }
    if (ratios.isEmpty()) return@mapNotNull null
    val whole = Rect(at.x, at.y, at.x + w, at.y + h)
    val cut = layout.hasVisualOverflow || whole.left < 0 || whole.top < 0 || whole.right > pixels.width || whole.bottom > pixels.height
    TextOnRender(text, ratios.sorted()[ratios.size / 50], cut, whole)
}
